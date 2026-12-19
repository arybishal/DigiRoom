"""Generation job worker.

Dev/default: in-process asyncio loop polling the DB for queued jobs
(WORKER_ENABLED=true). The job table is the system of record, so the same
``process_job`` can be driven by Redis/arq or Celery in production without
changing provider logic — see README. Jobs survive restarts: queued jobs are
picked up again, and provider_waiting jobs with a provider_job_id resume
polling instead of resubmitting (no double charge).
"""
from __future__ import annotations

import asyncio
import logging
import time
import uuid

import httpx
from sqlalchemy import select

from .catalogue import estimate_cost_usd
from .images import EXTENSIONS, validate_result_image
from .models import GenerationJob, HumanModel, MediaAsset, Product, ProviderCredential, UsageRecord
from .providers import GenerationRequest, ProviderError, make_adapter

log = logging.getLogger("worker")
TERMINAL = {"succeeded", "failed", "cancelled", "expired"}


class JobWorker:
    def __init__(self, session_factory, settings, storage, cipher, transport: httpx.AsyncBaseTransport | None = None):
        self.session_factory = session_factory
        self.settings = settings
        self.storage = storage
        self.cipher = cipher
        self.transport = transport  # tests inject httpx.MockTransport
        self._task: asyncio.Task | None = None
        self._stopped = asyncio.Event()

    # -- lifecycle -----------------------------------------------------------
    def start(self) -> None:
        if self.settings.worker_enabled and self._task is None:
            self._task = asyncio.create_task(self._loop())

    async def stop(self) -> None:
        self._stopped.set()
        if self._task:
            self._task.cancel()
            try:
                await self._task
            except asyncio.CancelledError:
                pass
            self._task = None

    async def _loop(self) -> None:
        while not self._stopped.is_set():
            try:
                job_id = self._next_job_id()
                if job_id:
                    await self.process_job(job_id)
                    continue
            except Exception:  # keep the loop alive; job rows carry errors
                log.exception("worker loop error")
            try:
                await asyncio.wait_for(self._stopped.wait(), timeout=self.settings.worker_poll_seconds)
            except asyncio.TimeoutError:
                pass

    def _next_job_id(self) -> str | None:
        with self.session_factory() as db:
            job = db.scalar(
                select(GenerationJob)
                .where(GenerationJob.status.in_(["queued", "provider_waiting"]))
                .order_by(GenerationJob.created_at)
                .limit(1)
            )
            return job.id if job else None

    # -- execution -------------------------------------------------------------
    async def process_job(self, job_id: str) -> None:
        with self.session_factory() as db:
            job = db.get(GenerationJob, job_id)
            if not job or job.status in TERMINAL:
                return
            if job.cancel_requested:
                self._finish(db, job, "cancelled", "cancelled", "Cancelled by user.")
                return
            credential = db.scalar(
                select(ProviderCredential).where(
                    ProviderCredential.user_id == job.user_id,
                    ProviderCredential.provider_slug == job.provider_slug,
                )
            )
            if not credential or not credential.enabled:
                self._finish(db, job, "failed", "provider_not_connected",
                             f"No enabled {job.provider_slug} credential is configured.")
                return
            try:
                api_key = self.cipher.decrypt(credential.ciphertext)
            except ValueError as exc:
                self._finish(db, job, "failed", "credential_decrypt_failed", str(exc))
                return
            request, error = self._build_request(db, job)
            if error:
                self._finish(db, job, "failed", error[0], error[1])
                return
            adapter = make_adapter(job.provider_slug, transport=self.transport)
            provider_job_id = job.provider_job_id
            if not provider_job_id:
                job.status, job.progress_stage = "running", "submitting"
                db.commit()
                try:
                    result = await adapter.submit(api_key, request)
                except ProviderError as exc:
                    self._finish(db, job, "failed", exc.code, exc.message)
                    return
                except httpx.HTTPError as exc:
                    self._finish(db, job, "failed", "provider_unreachable", f"Could not reach provider: {exc}")
                    return
                if result.image_bytes is not None:
                    self._store_result(db, job, result.image_bytes)
                    return
                provider_job_id = result.provider_job_id
                job.provider_job_id = provider_job_id
                job.status, job.progress_stage = "provider_waiting", "provider_processing"
                db.commit()
            await self._poll_until_done(db, job, adapter, api_key, provider_job_id)

    async def _poll_until_done(self, db, job, adapter, api_key, provider_job_id) -> None:
        deadline = time.monotonic() + self.settings.job_timeout_seconds
        while time.monotonic() < deadline:
            db.refresh(job)
            if job.cancel_requested:
                cancelled = False
                if adapter.supports_cancel:
                    try:
                        cancelled = await adapter.cancel(api_key, provider_job_id)
                    except httpx.HTTPError:
                        cancelled = False
                self._finish(db, job, "cancelled", "cancelled",
                             "Cancelled." if cancelled else
                             "Cancelled locally; provider has no cancel endpoint, late result will be discarded.")
                return
            try:
                poll = await adapter.poll(api_key, provider_job_id)
            except ProviderError as exc:
                self._finish(db, job, "failed", exc.code, exc.message)
                return
            except httpx.HTTPError:
                poll = None  # transient network error: keep polling until deadline
            if poll is not None:
                if poll.status == "succeeded":
                    job.status, job.progress_stage = "processing", "downloading_result"
                    db.commit()
                    try:
                        data = poll.image_bytes or await adapter.download(poll.image_url)
                    except httpx.HTTPError as exc:
                        self._finish(db, job, "failed", "result_download_failed",
                                     f"Provider finished but result download failed: {exc}")
                        return
                    self._store_result(db, job, data)
                    return
                if poll.status == "failed":
                    self._finish(db, job, "failed", poll.error_code or "provider_generation_failed",
                                 poll.error_message or "Provider generation failed.")
                    return
            await asyncio.sleep(self.settings.provider_poll_seconds)
        self._finish(db, job, "expired", "job_timeout",
                     "Generation timed out waiting for the provider.")

    # -- helpers -----------------------------------------------------------------
    def _build_request(self, db, job):
        job.status, job.progress_stage = "validating", "validating_inputs"
        db.commit()
        model_bytes = product_bytes = None
        model_type = product_type = "image/jpeg"
        product_category = None
        if job.human_model_id:
            human = db.get(HumanModel, job.human_model_id)
            if not human or human.user_id != job.user_id or not human.images:
                return None, ("missing_input_image", "Selected human model has no reference image.")
            asset = human.images[0].asset
            model_bytes, model_type = self.storage.get(asset.storage_key), asset.content_type
        if job.product_id:
            product = db.get(Product, job.product_id)
            if not product or product.user_id != job.user_id or not product.images:
                return None, ("missing_input_image", "Selected product has no reference image.")
            product_category = product.category
            asset = product.images[0].asset
            product_bytes, product_type = self.storage.get(asset.storage_key), asset.content_type
        return GenerationRequest(
            task_type=job.task_type, model_id=job.model_id, instruction=job.instruction,
            quality=job.quality, aspect_ratio=job.aspect_ratio, product_category=product_category,
            model_image=model_bytes, model_image_type=model_type,
            product_image=product_bytes, product_image_type=product_type,
        ), None

    def _store_result(self, db, job, data: bytes) -> None:
        try:
            content_type, width, height = validate_result_image(data)
        except ValueError as exc:
            self._finish(db, job, "failed", "invalid_provider_result", str(exc))
            return
        asset_id = uuid.uuid4().hex
        key = f"{job.user_id}/results/{asset_id}.{EXTENSIONS[content_type]}"
        self.storage.put(key, data, content_type)
        db.add(MediaAsset(id=asset_id, user_id=job.user_id, storage_key=key,
                          content_type=content_type, size_bytes=len(data), width=width, height=height))
        job.result_asset_id = asset_id
        job.estimated_cost_usd = estimate_cost_usd(job.provider_slug, job.model_id, job.quality)
        job.cost_is_estimate = True
        self._finish(db, job, "succeeded", None, None)

    def _finish(self, db, job, status, error_code, error_message) -> None:
        job.status = status
        job.progress_stage = status
        job.error_code = error_code
        job.error_message = error_message
        if status == "succeeded" and job.estimated_cost_usd is None:
            job.estimated_cost_usd = estimate_cost_usd(job.provider_slug, job.model_id, job.quality)
        db.add(UsageRecord(
            user_id=job.user_id, job_id=job.id, provider_slug=job.provider_slug,
            model_id=job.model_id, status=status,
            estimated_cost_usd=job.estimated_cost_usd if status == "succeeded" else None,
            cost_is_estimate=True,
        ))
        db.commit()
