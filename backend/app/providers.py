"""Real provider adapters (httpx). No fake results: every generation is an
actual HTTP call to the provider with the user's own decrypted key.

Common interface per adapter:
  test_connection(api_key) -> TestResult(ok, conclusive, message)
  submit(api_key, request) -> SubmitResult(provider_job_id | image_bytes)
  poll(api_key, provider_job_id) -> PollResult(status, image_url|bytes, error)
  cancel(api_key, provider_job_id) -> bool  (only where provider supports it)

Connection-test policy (from AI_PROVIDER_RESEARCH.md / INTEGRATION doc):
- FASHN: no verified zero-cost authenticated probe or balance API, and no
  free API credits -> test is INCONCLUSIVE; the key is saved with
  status="unverified" and proven on first real generation. A malformed key
  format is still rejected locally.
- Gemini: GET /v1beta/models with x-goog-api-key verifies the key.
- OpenAI: GET /v1/models verifies the key (model access itself is proven on
  first generation; a 401/403 rejects the key).
- Replicate: GET /v1/account verifies the token; unexpected responses are
  inconclusive rather than a false rejection.
"""
from __future__ import annotations

import base64
from dataclasses import dataclass, field

import httpx

from .catalogue import FASHN_V16_CATEGORY


class ProviderError(Exception):
    def __init__(self, code: str, message: str, status_code: int | None = None):
        super().__init__(message)
        self.code = code
        self.message = message
        self.status_code = status_code


@dataclass
class TestResult:
    ok: bool
    conclusive: bool
    message: str


@dataclass
class GenerationRequest:
    task_type: str
    model_id: str
    instruction: str = ""
    quality: str = "standard"
    aspect_ratio: str = "3:4"
    product_category: str | None = None
    model_image: bytes | None = None
    model_image_type: str = "image/jpeg"
    product_image: bytes | None = None
    product_image_type: str = "image/jpeg"


@dataclass
class SubmitResult:
    provider_job_id: str | None = None
    image_bytes: bytes | None = None  # sync providers return the result directly
    usage: dict = field(default_factory=dict)


@dataclass
class PollResult:
    status: str  # running | succeeded | failed
    image_url: str | None = None
    image_bytes: bytes | None = None
    error_code: str | None = None
    error_message: str | None = None


def _data_uri(data: bytes, content_type: str) -> str:
    return f"data:{content_type};base64," + base64.b64encode(data).decode()


def _map_http_error(provider: str, resp: httpx.Response) -> ProviderError:
    body = ""
    try:
        payload = resp.json()
        body = str(payload.get("error", {}).get("message") or payload.get("message") or payload.get("detail") or "")[:300]
    except Exception:
        body = resp.text[:300]
    if resp.status_code in (401, 403):
        return ProviderError("provider_auth_failed", f"{provider} rejected the API key. {body}".strip(), resp.status_code)
    if resp.status_code == 429:
        code = "provider_rate_limited"
        if "OutOfCredits" in resp.text or "insufficient" in resp.text.lower():
            code = "provider_out_of_credits"
        return ProviderError(code, f"{provider} rate/credit limit. {body}".strip(), 429)
    if resp.status_code == 400:
        return ProviderError("provider_rejected_input", f"{provider} rejected the input. {body}".strip(), 400)
    return ProviderError("provider_error", f"{provider} error {resp.status_code}. {body}".strip(), resp.status_code)


def _prompt_for(req: GenerationRequest) -> str:
    base = {
        "garment_try_on": "Photorealistic virtual try-on: dress the person in the first image in the garment/product shown in the second image. Preserve the person's identity, face, body proportions and pose, and preserve the garment's exact design, colour, texture, pattern and any logo. Natural realistic fit, professional fashion photography.",
        "product_to_model": "Photorealistic fashion photograph of the person in the first image wearing/using the product in the second image. Preserve identity and exact product design, colour and logo.",
        "model_editing": "Edit the person photo as instructed while preserving identity, face and body proportions.",
        "object_editing": "Place/compose the object from the second image naturally with the person/scene in the first image, preserving both exactly. Do not distort the object.",
        "image_enhancement": "Enhance this photograph: improve sharpness, lighting and detail without changing identity, garment design or composition.",
        "background_editing": "Replace/edit the background of this photograph as instructed, keeping the person and garment unchanged and photorealistic.",
    }.get(req.task_type, "Edit the image as instructed, preserving identity and product detail.")
    if req.instruction.strip():
        base += f" Additional instruction: {req.instruction.strip()}"
    return base


class BaseAdapter:
    slug = "base"
    supports_cancel = False

    def __init__(self, transport: httpx.AsyncBaseTransport | None = None, timeout: float = 300.0):
        self.transport = transport
        self.timeout = timeout

    def client(self) -> httpx.AsyncClient:
        return httpx.AsyncClient(transport=self.transport, timeout=self.timeout, follow_redirects=True)

    async def test_connection(self, api_key: str) -> TestResult:  # pragma: no cover - overridden
        raise NotImplementedError

    async def submit(self, api_key: str, req: GenerationRequest) -> SubmitResult:  # pragma: no cover
        raise NotImplementedError

    async def poll(self, api_key: str, provider_job_id: str) -> PollResult:
        return PollResult(status="failed", error_code="provider_error", error_message="polling not supported")

    async def cancel(self, api_key: str, provider_job_id: str) -> bool:
        return False

    async def download(self, url: str) -> bytes:
        async with self.client() as client:
            resp = await client.get(url)
            resp.raise_for_status()
            return resp.content


# ---------------------------------------------------------------- FASHN ----
class FashnAdapter(BaseAdapter):
    slug = "fashn"
    BASE = "https://api.fashn.ai/v1"

    def _headers(self, api_key: str) -> dict:
        return {"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"}

    async def test_connection(self, api_key: str) -> TestResult:
        if not api_key or len(api_key.strip()) < 8:
            return TestResult(False, True, "API key looks too short.")
        return TestResult(
            True, False,
            "Saved unverified: FASHN has no verified zero-cost probe and no free API credits, "
            "so the key will be proven on the first generation.",
        )

    async def submit(self, api_key: str, req: GenerationRequest) -> SubmitResult:
        if not req.model_image or not req.product_image:
            raise ProviderError("missing_input_image", "FASHN try-on needs both a model image and a garment/product image.")
        q = (req.quality or "standard").lower()
        if req.model_id == "tryon-v1.6":
            inputs = {
                "model_image": _data_uri(req.model_image, req.model_image_type),
                "garment_image": _data_uri(req.product_image, req.product_image_type),
                "category": FASHN_V16_CATEGORY.get(req.product_category or "", "auto"),
                "mode": {"fast": "performance", "standard": "balanced", "balanced": "balanced",
                         "high": "quality", "quality": "quality", "ultra": "quality"}.get(q, "balanced"),
                "num_samples": 1,
                "output_format": "png",
            }
        else:  # tryon-max (Preview)
            inputs = {
                "model_image": _data_uri(req.model_image, req.model_image_type),
                "product_image": _data_uri(req.product_image, req.product_image_type),
                "resolution": {"fast": "1k", "standard": "1k", "balanced": "2k",
                               "high": "2k", "quality": "4k", "ultra": "4k"}.get(q, "1k"),
                "generation_mode": {"fast": "fast", "standard": "balanced", "balanced": "balanced",
                                    "high": "quality", "quality": "quality", "ultra": "quality"}.get(q, "balanced"),
                "num_images": 1,
                "output_format": "png",
            }
            if req.instruction.strip():
                inputs["prompt"] = req.instruction.strip()[:500]
        async with self.client() as client:
            resp = await client.post(f"{self.BASE}/run", headers=self._headers(api_key),
                                     json={"model_name": req.model_id, "inputs": inputs})
        if resp.status_code >= 400:
            raise _map_http_error("FASHN", resp)
        payload = resp.json()
        job_id = payload.get("id") or payload.get("prediction_id")
        if not job_id:
            raise ProviderError("provider_error", f"FASHN returned no prediction id: {str(payload)[:200]}")
        return SubmitResult(provider_job_id=str(job_id))

    async def poll(self, api_key: str, provider_job_id: str) -> PollResult:
        async with self.client() as client:
            resp = await client.get(f"{self.BASE}/status/{provider_job_id}", headers=self._headers(api_key))
        if resp.status_code >= 400:
            raise _map_http_error("FASHN", resp)
        payload = resp.json()
        status = str(payload.get("status", "")).lower()
        if status in ("starting", "in_queue", "processing", "queued", "running"):
            return PollResult(status="running")
        if status == "completed":
            output = payload.get("output")
            url = None
            if isinstance(output, list) and output:
                url = output[0] if isinstance(output[0], str) else output[0].get("url")
            elif isinstance(output, dict):
                url = output.get("url") or (output.get("images") or [None])[0]
            elif isinstance(output, str):
                url = output
            if not url:
                return PollResult("failed", error_code="provider_error",
                                  error_message="FASHN completed without an output image.")
            if url.startswith("data:"):
                return PollResult("succeeded", image_bytes=base64.b64decode(url.split(",", 1)[1]))
            return PollResult("succeeded", image_url=url)
        error = payload.get("error") or {}
        message = error.get("message") if isinstance(error, dict) else str(error)
        name = error.get("name") if isinstance(error, dict) else None
        return PollResult("failed", error_code="provider_generation_failed",
                          error_message=(f"{name}: {message}" if name else message) or "FASHN generation failed.")


# ---------------------------------------------------------------- Gemini ---
class GeminiAdapter(BaseAdapter):
    slug = "gemini"
    BASE = "https://generativelanguage.googleapis.com/v1beta"

    async def test_connection(self, api_key: str) -> TestResult:
        async with self.client() as client:
            resp = await client.get(f"{self.BASE}/models", headers={"x-goog-api-key": api_key})
        if resp.status_code in (400, 401, 403):
            return TestResult(False, True, "Gemini rejected this API key.")
        if resp.status_code >= 400:
            return TestResult(True, False, f"Saved unverified: Gemini probe returned {resp.status_code}.")
        return TestResult(True, True, "Gemini API key verified. Note: current image models need a paid-tier project.")

    async def submit(self, api_key: str, req: GenerationRequest) -> SubmitResult:
        parts: list[dict] = [{"text": _prompt_for(req)}]
        for data, ctype in ((req.model_image, req.model_image_type), (req.product_image, req.product_image_type)):
            if data:
                parts.append({"inline_data": {"mime_type": ctype, "data": base64.b64encode(data).decode()}})
        body = {
            "contents": [{"parts": parts}],
            "generationConfig": {"responseModalities": ["IMAGE"]},
        }
        url = f"{self.BASE}/models/{req.model_id}:generateContent"
        async with self.client() as client:
            resp = await client.post(url, headers={"x-goog-api-key": api_key, "Content-Type": "application/json"}, json=body)
        if resp.status_code >= 400:
            raise _map_http_error("Gemini", resp)
        payload = resp.json()
        for candidate in payload.get("candidates", []):
            for part in candidate.get("content", {}).get("parts", []):
                inline = part.get("inlineData") or part.get("inline_data") or {}
                if inline.get("data"):
                    return SubmitResult(image_bytes=base64.b64decode(inline["data"]),
                                        usage=payload.get("usageMetadata", {}))
        reason = ""
        feedback = payload.get("promptFeedback") or {}
        if feedback.get("blockReason"):
            reason = f" Blocked: {feedback['blockReason']}."
        raise ProviderError("provider_generation_failed", f"Gemini returned no image.{reason}")


# ---------------------------------------------------------------- OpenAI ---
class OpenAIAdapter(BaseAdapter):
    slug = "openai"
    BASE = "https://api.openai.com/v1"

    async def test_connection(self, api_key: str) -> TestResult:
        async with self.client() as client:
            resp = await client.get(f"{self.BASE}/models", headers={"Authorization": f"Bearer {api_key}"})
        if resp.status_code in (401, 403):
            return TestResult(False, True, "OpenAI rejected this API key.")
        if resp.status_code >= 400:
            return TestResult(True, False, f"Saved unverified: OpenAI probe returned {resp.status_code}.")
        return TestResult(True, True, "OpenAI API key verified (image-model access is proven on first generation).")

    async def submit(self, api_key: str, req: GenerationRequest) -> SubmitResult:
        files = []
        for idx, (data, ctype) in enumerate(
            ((req.model_image, req.model_image_type), (req.product_image, req.product_image_type))
        ):
            if data:
                ext = "png" if "png" in ctype else "webp" if "webp" in ctype else "jpg"
                files.append(("image[]", (f"input{idx}.{ext}", data, ctype)))
        if not files:
            raise ProviderError("missing_input_image", "OpenAI editing needs at least one input image.")
        size = {"1:1": "1024x1024", "3:4": "1024x1536", "2:3": "1024x1536", "4:5": "1024x1536",
                "9:16": "1024x1536", "4:3": "1536x1024", "3:2": "1536x1024", "16:9": "1536x1024"}.get(req.aspect_ratio, "auto")
        quality = {"fast": "low", "low": "low", "standard": "medium", "balanced": "medium",
                   "medium": "medium", "high": "high", "quality": "high", "ultra": "high"}.get(
                       (req.quality or "standard").lower(), "medium")
        data = {"model": req.model_id, "prompt": _prompt_for(req), "size": size, "quality": quality, "n": "1"}
        async with self.client() as client:
            resp = await client.post(f"{self.BASE}/images/edits",
                                     headers={"Authorization": f"Bearer {api_key}"},
                                     data=data, files=files)
        if resp.status_code >= 400:
            raise _map_http_error("OpenAI", resp)
        payload = resp.json()
        items = payload.get("data") or []
        if items and items[0].get("b64_json"):
            return SubmitResult(image_bytes=base64.b64decode(items[0]["b64_json"]),
                                usage=payload.get("usage", {}))
        raise ProviderError("provider_generation_failed", "OpenAI returned no image.")


# -------------------------------------------------------------- Replicate --
class ReplicateAdapter(BaseAdapter):
    slug = "replicate"
    BASE = "https://api.replicate.com/v1"
    supports_cancel = True

    def _headers(self, api_key: str) -> dict:
        return {"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"}

    async def test_connection(self, api_key: str) -> TestResult:
        async with self.client() as client:
            resp = await client.get(f"{self.BASE}/account", headers=self._headers(api_key))
        if resp.status_code in (401, 403):
            return TestResult(False, True, "Replicate rejected this API token.")
        if resp.status_code >= 400:
            return TestResult(True, False, f"Saved unverified: Replicate probe returned {resp.status_code}.")
        return TestResult(True, True, "Replicate API token verified.")

    async def submit(self, api_key: str, req: GenerationRequest) -> SubmitResult:
        if req.model_id != "prunaai/p-image-try-on":
            raise ProviderError("unsupported_model", f"Replicate model {req.model_id} is not in the vetted catalogue.")
        if not req.model_image or not req.product_image:
            raise ProviderError("missing_input_image", "P-Image Try-On needs a person image and a garment image.")
        inputs = {
            "person_image": _data_uri(req.model_image, req.model_image_type),
            "garment_images": [_data_uri(req.product_image, req.product_image_type)],
            "output_format": "png",
        }
        if req.instruction.strip():
            inputs["prompt"] = req.instruction.strip()[:500]
        url = f"{self.BASE}/models/prunaai/p-image-try-on/predictions"
        async with self.client() as client:
            resp = await client.post(url, headers=self._headers(api_key), json={"input": inputs})
        if resp.status_code >= 400:
            raise _map_http_error("Replicate", resp)
        payload = resp.json()
        if not payload.get("id"):
            raise ProviderError("provider_error", "Replicate returned no prediction id.")
        return SubmitResult(provider_job_id=str(payload["id"]))

    async def poll(self, api_key: str, provider_job_id: str) -> PollResult:
        async with self.client() as client:
            resp = await client.get(f"{self.BASE}/predictions/{provider_job_id}", headers=self._headers(api_key))
        if resp.status_code >= 400:
            raise _map_http_error("Replicate", resp)
        payload = resp.json()
        status = str(payload.get("status", "")).lower()
        if status in ("starting", "processing"):
            return PollResult(status="running")
        if status == "succeeded":
            output = payload.get("output")
            url = output[0] if isinstance(output, list) and output else output
            if isinstance(url, str) and url:
                return PollResult("succeeded", image_url=url)
            return PollResult("failed", error_code="provider_error",
                              error_message="Replicate succeeded without an output image.")
        return PollResult("failed", error_code="provider_generation_failed",
                          error_message=str(payload.get("error") or f"Replicate prediction {status}."))

    async def cancel(self, api_key: str, provider_job_id: str) -> bool:
        async with self.client() as client:
            resp = await client.post(f"{self.BASE}/predictions/{provider_job_id}/cancel",
                                     headers=self._headers(api_key))
        return resp.status_code < 400


ADAPTERS: dict[str, type[BaseAdapter]] = {
    "fashn": FashnAdapter,
    "gemini": GeminiAdapter,
    "openai": OpenAIAdapter,
    "replicate": ReplicateAdapter,
}


def make_adapter(slug: str, transport: httpx.AsyncBaseTransport | None = None) -> BaseAdapter:
    return ADAPTERS[slug](transport=transport)
