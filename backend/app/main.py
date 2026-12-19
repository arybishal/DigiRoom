"""FastAPI application implementing the shared /v1 API contract used by the
Android and Web clients. Error envelope: {error:{code,message,details?}}.
Provider API keys are accepted once, encrypted at rest, and never returned.
"""
from __future__ import annotations

import time
import uuid
from collections import defaultdict, deque
from contextlib import asynccontextmanager
from datetime import datetime, timedelta, timezone

import httpx
from fastapi import Depends, FastAPI, File, Form, Header, Request, UploadFile
from fastapi.exceptions import RequestValidationError
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse, Response
from pydantic import BaseModel, Field
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from . import catalogue
from .config import Settings
from .db import Base, make_engine, make_session_factory
from .images import EXTENSIONS, ImageValidationError, process_upload
from .models import (
    GenerationJob, HumanModel, MediaAsset, ModelImage, Product, ProductImage,
    Project, ProviderCredential, RefreshToken, UsageRecord, User,
)
from .providers import make_adapter
from .security import (
    CredentialCipher, create_access_token, decode_access_token, hash_password,
    hash_token, key_fingerprint, new_refresh_token, sign_media_token,
    verify_media_token, verify_password, REFRESH_TOKEN_DAYS,
)
from .storage import make_storage
from .worker import TERMINAL, JobWorker

MODEL_IMAGE_KINDS = {"full_body", "half_body", "portrait", "other"}
PRODUCT_IMAGE_KINDS = {"front", "back", "side", "detail", "other"}


class ApiError(Exception):
    def __init__(self, status: int, code: str, message: str, details=None):
        self.status, self.code, self.message, self.details = status, code, message, details


def err(status: int, code: str, message: str, details=None):
    raise ApiError(status, code, message, details)


# ------------------------------------------------------------------ schemas
class RegisterIn(BaseModel):
    email: str
    password: str = Field(min_length=8)
    display_name: str = ""


class LoginIn(BaseModel):
    email: str
    password: str


class RefreshIn(BaseModel):
    refresh_token: str


class ModelIn(BaseModel):
    name: str = Field(min_length=1)
    description: str = ""
    gender: str = "unspecified"
    consent_confirmed: bool = False


class ModelPatch(BaseModel):
    name: str | None = None
    description: str | None = None
    gender: str | None = None
    consent_confirmed: bool | None = None


class ProductIn(BaseModel):
    name: str = Field(min_length=1)
    description: str = ""
    category: str = "other"
    color: str = ""


class ProductPatch(BaseModel):
    name: str | None = None
    description: str | None = None
    category: str | None = None
    color: str | None = None


class ProjectIn(BaseModel):
    name: str = Field(min_length=1)
    description: str = ""


class ProjectPatch(BaseModel):
    name: str | None = None
    description: str | None = None


class CredentialIn(BaseModel):
    api_key: str = Field(min_length=1)


class DefaultModelIn(BaseModel):
    model_id: str


class ProviderPatch(BaseModel):
    enabled: bool


class JobIn(BaseModel):
    task_type: str
    human_model_id: str | None = None
    product_id: str | None = None
    provider_slug: str
    model_id: str | None = None
    instruction: str = ""
    quality: str = "standard"
    aspect_ratio: str = "3:4"
    project_id: str | None = None


class PreferencesPatch(BaseModel):
    default_provider_slug: str | None = None
    default_quality: str | None = None
    default_aspect_ratio: str | None = None


# ---------------------------------------------------------------------- app
def create_app(settings: Settings | None = None,
               provider_transport: httpx.AsyncBaseTransport | None = None) -> FastAPI:
    settings = settings or Settings.from_env()
    engine = make_engine(settings.database_url)
    Base.metadata.create_all(engine)
    session_factory = make_session_factory(engine)
    storage = make_storage(settings)
    cipher = CredentialCipher(settings.credential_master_key)
    worker = JobWorker(session_factory, settings, storage, cipher, transport=provider_transport)

    @asynccontextmanager
    async def lifespan(_app):
        worker.start()
        yield
        await worker.stop()

    app = FastAPI(title="AI Virtual Try-On Studio API", version="1.0.0", lifespan=lifespan)
    app.state.settings = settings
    app.state.session_factory = session_factory
    app.state.storage = storage
    app.state.worker = worker
    app.add_middleware(CORSMiddleware, allow_origins=["*"], allow_methods=["*"], allow_headers=["*"])

    # Simple in-memory per-IP rate limiting (documented limitation: use a
    # shared store / gateway limiter when running multiple replicas).
    hits: dict[str, deque] = defaultdict(deque)

    @app.middleware("http")
    async def rate_limit(request: Request, call_next):
        ip = request.client.host if request.client else "unknown"
        now = time.time()
        window = hits[ip]
        while window and window[0] < now - 60:
            window.popleft()
        if len(window) >= settings.rate_limit_per_minute:
            return JSONResponse(status_code=429, content={"error": {"code": "rate_limited",
                                "message": "Too many requests. Try again shortly."}})
        window.append(now)
        return await call_next(request)

    @app.exception_handler(ApiError)
    async def api_error_handler(_request, exc: ApiError):
        body = {"error": {"code": exc.code, "message": exc.message}}
        if exc.details is not None:
            body["error"]["details"] = exc.details
        return JSONResponse(status_code=exc.status, content=body)

    @app.exception_handler(RequestValidationError)
    async def validation_handler(_request, exc: RequestValidationError):
        return JSONResponse(status_code=422, content={"error": {
            "code": "validation_error", "message": "Request validation failed.",
            "details": [{"loc": list(e["loc"]), "msg": e["msg"]} for e in exc.errors()],
        }})

    # ------------------------------------------------------------- helpers
    def get_db():
        with session_factory() as db:
            yield db

    def current_user(authorization: str | None = Header(default=None), db: Session = Depends(get_db)) -> User:
        if not authorization or not authorization.lower().startswith("bearer "):
            err(401, "unauthorized", "Missing bearer token.")
        user_id = decode_access_token(settings.jwt_secret, authorization.split(" ", 1)[1].strip())
        user = db.get(User, user_id) if user_id else None
        if not user:
            err(401, "unauthorized", "Invalid or expired access token.")
        return user

    def media_url(asset_id: str) -> str:
        token = sign_media_token(settings.jwt_secret, asset_id, settings.media_token_ttl_seconds)
        return f"{settings.public_base_url}/v1/media/{asset_id}?token={token}"

    def user_out(user: User) -> dict:
        return {"id": user.id, "email": user.email, "display_name": user.display_name}

    def issue_tokens(db: Session, user: User) -> dict:
        refresh = new_refresh_token()
        db.add(RefreshToken(user_id=user.id, token_hash=hash_token(refresh),
                            expires_at=datetime.now(timezone.utc) + timedelta(days=REFRESH_TOKEN_DAYS)))
        db.commit()
        return {"access_token": create_access_token(settings.jwt_secret, user.id),
                "refresh_token": refresh, "user": user_out(user)}

    def model_out(m: HumanModel) -> dict:
        return {"id": m.id, "name": m.name, "description": m.description, "gender": m.gender,
                "consent_confirmed": m.consent_confirmed,
                "images": [{"id": i.id, "kind": i.kind, "image_url": media_url(i.asset_id)} for i in m.images],
                "created_at": m.created_at.isoformat()}

    def product_out(p: Product) -> dict:
        return {"id": p.id, "name": p.name, "description": p.description, "category": p.category,
                "color": p.color,
                "images": [{"id": i.id, "kind": i.kind, "image_url": media_url(i.asset_id)} for i in p.images],
                "created_at": p.created_at.isoformat()}

    def project_out(p: Project) -> dict:
        return {"id": p.id, "name": p.name, "description": p.description,
                "created_at": p.created_at.isoformat()}

    def job_out(j: GenerationJob) -> dict:
        return {"id": j.id, "status": j.status, "task_type": j.task_type,
                "provider_slug": j.provider_slug, "model_id": j.model_id,
                "human_model_id": j.human_model_id, "product_id": j.product_id,
                "project_id": j.project_id, "instruction": j.instruction,
                "quality": j.quality, "aspect_ratio": j.aspect_ratio,
                "progress_stage": j.progress_stage, "error_code": j.error_code,
                "error_message": j.error_message, "estimated_cost_usd": j.estimated_cost_usd,
                "cost_is_estimate": j.cost_is_estimate,
                "result_image_url": media_url(j.result_asset_id) if j.result_asset_id else None,
                "created_at": j.created_at.isoformat(), "updated_at": j.updated_at.isoformat()}

    def provider_status(db: Session, user: User, slug: str) -> dict:
        info = catalogue.PROVIDERS[slug]
        cred = db.scalar(select(ProviderCredential).where(
            ProviderCredential.user_id == user.id, ProviderCredential.provider_slug == slug))
        models = []
        for m in info["models"]:
            entry = dict(m)
            entry["enabled"] = catalogue.model_enabled(slug, m, settings)
            models.append(entry)
        return {"slug": slug, "name": info["name"], "description": info["description"],
                "connected": cred is not None,
                "enabled": bool(cred.enabled) if cred else False,
                "key_last4": cred.key_last4 if cred else None,
                "default_model_id": (cred.default_model_id if cred and cred.default_model_id
                                     else catalogue.DEFAULT_MODEL[slug]),
                "status": cred.status if cred else "not_connected",
                "status_message": cred.status_message if cred else "",
                "models": models}

    def owned(db: Session, model_cls, obj_id: str, user: User, label: str):
        obj = db.get(model_cls, obj_id)
        if not obj or obj.user_id != user.id:
            err(404, "not_found", f"{label} not found.")
        return obj

    async def store_upload(db: Session, user: User, file: UploadFile) -> MediaAsset:
        data = await file.read()
        try:
            processed = process_upload(data, settings.max_upload_bytes)
        except ImageValidationError as exc:
            err(422, "invalid_image", str(exc))
        asset_id = uuid.uuid4().hex
        ext = EXTENSIONS[processed["content_type"]]
        key = f"{user.id}/uploads/{asset_id}.{ext}"
        thumb_key = f"{user.id}/thumbnails/{asset_id}.jpg"
        storage.put(key, processed["data"], processed["content_type"])
        storage.put(thumb_key, processed["thumbnail_bytes"], "image/jpeg")
        asset = MediaAsset(id=asset_id, user_id=user.id, storage_key=key, thumbnail_key=thumb_key,
                           content_type=processed["content_type"], size_bytes=len(processed["data"]),
                           width=processed["width"], height=processed["height"])
        db.add(asset)
        db.flush()
        return asset

    def delete_asset(db: Session, asset: MediaAsset) -> None:
        storage.delete(asset.storage_key)
        if asset.thumbnail_key:
            storage.delete(asset.thumbnail_key)
        db.delete(asset)

    # ---------------------------------------------------------------- auth
    @app.post("/v1/auth/register", status_code=201)
    def register(body: RegisterIn, db: Session = Depends(get_db)):
        email = body.email.strip().lower()
        if "@" not in email:
            err(422, "validation_error", "Invalid email address.")
        if db.scalar(select(User).where(User.email == email)):
            err(409, "email_taken", "An account with this email already exists.")
        user = User(email=email, password_hash=hash_password(body.password),
                    display_name=body.display_name.strip())
        db.add(user)
        db.commit()
        return issue_tokens(db, user)

    @app.post("/v1/auth/login")
    def login(body: LoginIn, db: Session = Depends(get_db)):
        user = db.scalar(select(User).where(User.email == body.email.strip().lower()))
        if not user or not verify_password(body.password, user.password_hash):
            err(401, "invalid_credentials", "Email or password is incorrect.")
        return issue_tokens(db, user)

    @app.post("/v1/auth/refresh")
    def refresh(body: RefreshIn, db: Session = Depends(get_db)):
        record = db.scalar(select(RefreshToken).where(
            RefreshToken.token_hash == hash_token(body.refresh_token)))
        now = datetime.now(timezone.utc)
        expires = record.expires_at if record else None
        if expires is not None and expires.tzinfo is None:
            expires = expires.replace(tzinfo=timezone.utc)
        if not record or record.revoked or expires < now:
            err(401, "invalid_refresh_token", "Refresh token is invalid or expired.")
        record.revoked = True  # rotation: old token can never be reused
        user = db.get(User, record.user_id)
        if not user:
            err(401, "invalid_refresh_token", "Account no longer exists.")
        tokens = issue_tokens(db, user)
        return {"access_token": tokens["access_token"], "refresh_token": tokens["refresh_token"]}

    @app.get("/v1/me")
    def me(user: User = Depends(current_user)):
        return user_out(user)

    @app.delete("/v1/me")
    def delete_me(user: User = Depends(current_user), db: Session = Depends(get_db)):
        for asset in db.scalars(select(MediaAsset).where(MediaAsset.user_id == user.id)).all():
            storage.delete(asset.storage_key)
            if asset.thumbnail_key:
                storage.delete(asset.thumbnail_key)
        # FK cascades remove models/products/projects/credentials/jobs/tokens.
        db.delete(user)
        db.commit()
        return {"ok": True}

    # ---------------------------------------------------------------- home
    @app.get("/v1/home")
    def home(user: User = Depends(current_user), db: Session = Depends(get_db)):
        def count(cls, *where):
            return db.scalar(select(func.count()).select_from(cls).where(cls.user_id == user.id, *where)) or 0
        recent = db.scalars(select(GenerationJob).where(GenerationJob.user_id == user.id)
                            .order_by(GenerationJob.created_at.desc()).limit(10)).all()
        return {
            "stats": {"generations": count(GenerationJob), "models": count(HumanModel),
                      "products": count(Product)},
            "recent_jobs": [job_out(j) for j in recent],
            "providers": [provider_status(db, user, slug) for slug in catalogue.PROVIDERS],
        }

    # --------------------------------------------------------- human models
    @app.get("/v1/models")
    def list_models(user: User = Depends(current_user), db: Session = Depends(get_db)):
        rows = db.scalars(select(HumanModel).where(HumanModel.user_id == user.id)
                          .order_by(HumanModel.created_at.desc())).all()
        return [model_out(m) for m in rows]

    @app.post("/v1/models", status_code=201)
    def create_model(body: ModelIn, user: User = Depends(current_user), db: Session = Depends(get_db)):
        m = HumanModel(user_id=user.id, **body.model_dump())
        db.add(m)
        db.commit()
        return model_out(m)

    @app.get("/v1/models/{model_id}")
    def get_model(model_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        return model_out(owned(db, HumanModel, model_id, user, "Model"))

    @app.patch("/v1/models/{model_id}")
    def patch_model(model_id: str, body: ModelPatch, user: User = Depends(current_user),
                    db: Session = Depends(get_db)):
        m = owned(db, HumanModel, model_id, user, "Model")
        for key, value in body.model_dump(exclude_unset=True).items():
            setattr(m, key, value)
        db.commit()
        return model_out(m)

    @app.delete("/v1/models/{model_id}")
    def delete_model(model_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        m = owned(db, HumanModel, model_id, user, "Model")
        assets = [i.asset for i in m.images]
        db.delete(m)
        for asset in assets:
            delete_asset(db, asset)
        db.commit()
        return {"ok": True}

    @app.post("/v1/models/{model_id}/images", status_code=201)
    async def add_model_image(model_id: str, file: UploadFile = File(...), kind: str = Form("other"),
                              user: User = Depends(current_user), db: Session = Depends(get_db)):
        m = owned(db, HumanModel, model_id, user, "Model")
        if kind not in MODEL_IMAGE_KINDS:
            err(422, "validation_error", f"kind must be one of {sorted(MODEL_IMAGE_KINDS)}")
        asset = await store_upload(db, user, file)
        image = ModelImage(human_model_id=m.id, asset_id=asset.id, kind=kind)
        db.add(image)
        db.commit()
        return {"id": image.id, "kind": image.kind, "image_url": media_url(asset.id)}

    @app.delete("/v1/models/{model_id}/images/{image_id}")
    def delete_model_image(model_id: str, image_id: str, user: User = Depends(current_user),
                           db: Session = Depends(get_db)):
        m = owned(db, HumanModel, model_id, user, "Model")
        image = next((i for i in m.images if i.id == image_id), None)
        if not image:
            err(404, "not_found", "Image not found.")
        asset = image.asset
        db.delete(image)
        delete_asset(db, asset)
        db.commit()
        return {"ok": True}

    # ------------------------------------------------------------- products
    def check_category(category: str):
        if category not in catalogue.PRODUCT_CATEGORIES:
            err(422, "validation_error", f"category must be one of {catalogue.PRODUCT_CATEGORIES}")

    @app.get("/v1/products")
    def list_products(user: User = Depends(current_user), db: Session = Depends(get_db)):
        rows = db.scalars(select(Product).where(Product.user_id == user.id)
                          .order_by(Product.created_at.desc())).all()
        return [product_out(p) for p in rows]

    @app.post("/v1/products", status_code=201)
    def create_product(body: ProductIn, user: User = Depends(current_user), db: Session = Depends(get_db)):
        check_category(body.category)
        p = Product(user_id=user.id, **body.model_dump())
        db.add(p)
        db.commit()
        return product_out(p)

    @app.get("/v1/products/{product_id}")
    def get_product(product_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        return product_out(owned(db, Product, product_id, user, "Product"))

    @app.patch("/v1/products/{product_id}")
    def patch_product(product_id: str, body: ProductPatch, user: User = Depends(current_user),
                      db: Session = Depends(get_db)):
        p = owned(db, Product, product_id, user, "Product")
        updates = body.model_dump(exclude_unset=True)
        if "category" in updates:
            check_category(updates["category"])
        for key, value in updates.items():
            setattr(p, key, value)
        db.commit()
        return product_out(p)

    @app.delete("/v1/products/{product_id}")
    def delete_product(product_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        p = owned(db, Product, product_id, user, "Product")
        assets = [i.asset for i in p.images]
        db.delete(p)
        for asset in assets:
            delete_asset(db, asset)
        db.commit()
        return {"ok": True}

    @app.post("/v1/products/{product_id}/images", status_code=201)
    async def add_product_image(product_id: str, file: UploadFile = File(...), kind: str = Form("front"),
                                user: User = Depends(current_user), db: Session = Depends(get_db)):
        p = owned(db, Product, product_id, user, "Product")
        if kind not in PRODUCT_IMAGE_KINDS:
            err(422, "validation_error", f"kind must be one of {sorted(PRODUCT_IMAGE_KINDS)}")
        asset = await store_upload(db, user, file)
        image = ProductImage(product_id=p.id, asset_id=asset.id, kind=kind)
        db.add(image)
        db.commit()
        return {"id": image.id, "kind": image.kind, "image_url": media_url(asset.id)}

    @app.delete("/v1/products/{product_id}/images/{image_id}")
    def delete_product_image(product_id: str, image_id: str, user: User = Depends(current_user),
                             db: Session = Depends(get_db)):
        p = owned(db, Product, product_id, user, "Product")
        image = next((i for i in p.images if i.id == image_id), None)
        if not image:
            err(404, "not_found", "Image not found.")
        asset = image.asset
        db.delete(image)
        delete_asset(db, asset)
        db.commit()
        return {"ok": True}

    # ------------------------------------------------------------- projects
    @app.get("/v1/projects")
    def list_projects(user: User = Depends(current_user), db: Session = Depends(get_db)):
        rows = db.scalars(select(Project).where(Project.user_id == user.id)
                          .order_by(Project.created_at.desc())).all()
        return [project_out(p) for p in rows]

    @app.post("/v1/projects", status_code=201)
    def create_project(body: ProjectIn, user: User = Depends(current_user), db: Session = Depends(get_db)):
        p = Project(user_id=user.id, **body.model_dump())
        db.add(p)
        db.commit()
        return project_out(p)

    @app.get("/v1/projects/{project_id}")
    def get_project(project_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        return project_out(owned(db, Project, project_id, user, "Project"))

    @app.patch("/v1/projects/{project_id}")
    def patch_project(project_id: str, body: ProjectPatch, user: User = Depends(current_user),
                      db: Session = Depends(get_db)):
        p = owned(db, Project, project_id, user, "Project")
        for key, value in body.model_dump(exclude_unset=True).items():
            setattr(p, key, value)
        db.commit()
        return project_out(p)

    @app.delete("/v1/projects/{project_id}")
    def delete_project(project_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        p = owned(db, Project, project_id, user, "Project")
        db.delete(p)
        db.commit()
        return {"ok": True}

    # ------------------------------------------------------------ providers
    def check_slug(slug: str):
        if slug not in catalogue.PROVIDERS:
            err(404, "not_found", f"Unknown provider '{slug}'.")

    def get_credential(db: Session, user: User, slug: str) -> ProviderCredential | None:
        return db.scalar(select(ProviderCredential).where(
            ProviderCredential.user_id == user.id, ProviderCredential.provider_slug == slug))

    @app.get("/v1/providers")
    def list_providers(user: User = Depends(current_user), db: Session = Depends(get_db)):
        return [provider_status(db, user, slug) for slug in catalogue.PROVIDERS]

    @app.post("/v1/providers/{slug}/credentials")
    async def save_credential(slug: str, body: CredentialIn, user: User = Depends(current_user),
                              db: Session = Depends(get_db)):
        check_slug(slug)
        api_key = body.api_key.strip()
        adapter = make_adapter(slug, transport=provider_transport)
        try:
            result = await adapter.test_connection(api_key)
        except httpx.HTTPError as exc:
            err(502, "provider_unreachable", f"Could not reach {slug} to test the key: {exc}")
        if not result.ok:
            err(422, "provider_auth_failed", result.message)
        cred = get_credential(db, user, slug)
        if cred is None:
            cred = ProviderCredential(user_id=user.id, provider_slug=slug, ciphertext="",
                                      default_model_id=catalogue.DEFAULT_MODEL[slug])
            db.add(cred)
        cred.ciphertext = cipher.encrypt(api_key)
        cred.key_last4 = api_key[-4:]
        cred.fingerprint = key_fingerprint(api_key)
        cred.enabled = True
        cred.status = "verified" if result.conclusive else "unverified"
        cred.status_message = result.message
        db.commit()
        return provider_status(db, user, slug)

    @app.delete("/v1/providers/{slug}/credentials")
    def delete_credential(slug: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        check_slug(slug)
        cred = get_credential(db, user, slug)
        if cred:
            db.delete(cred)
            db.commit()
        return provider_status(db, user, slug)

    @app.post("/v1/providers/{slug}/test")
    async def test_credential(slug: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        check_slug(slug)
        cred = get_credential(db, user, slug)
        if not cred:
            err(422, "provider_not_connected", f"No {slug} credential is configured.")
        try:
            api_key = cipher.decrypt(cred.ciphertext)
        except ValueError as exc:
            err(500, "credential_decrypt_failed", str(exc))
        adapter = make_adapter(slug, transport=provider_transport)
        try:
            result = await adapter.test_connection(api_key)
        except httpx.HTTPError as exc:
            return {"ok": False, "message": f"Could not reach {slug}: {exc}"}
        cred.status = "verified" if (result.ok and result.conclusive) else (
            "unverified" if result.ok else "invalid")
        cred.status_message = result.message
        db.commit()
        return {"ok": result.ok, "message": result.message}

    @app.put("/v1/providers/{slug}/default-model")
    def set_default_model(slug: str, body: DefaultModelIn, user: User = Depends(current_user),
                          db: Session = Depends(get_db)):
        check_slug(slug)
        if not catalogue.get_model(slug, body.model_id):
            err(422, "unsupported_model", f"Model '{body.model_id}' is not in the {slug} catalogue.")
        cred = get_credential(db, user, slug)
        if not cred:
            err(422, "provider_not_connected", f"Connect {slug} before choosing a default model.")
        cred.default_model_id = body.model_id
        db.commit()
        return provider_status(db, user, slug)

    @app.patch("/v1/providers/{slug}")
    def patch_provider(slug: str, body: ProviderPatch, user: User = Depends(current_user),
                       db: Session = Depends(get_db)):
        check_slug(slug)
        cred = get_credential(db, user, slug)
        if not cred:
            err(422, "provider_not_connected", f"No {slug} credential is configured.")
        cred.enabled = body.enabled
        db.commit()
        return provider_status(db, user, slug)

    # -------------------------------------------------------- generation jobs
    @app.post("/v1/generation-jobs", status_code=201)
    def create_job(body: JobIn, user: User = Depends(current_user), db: Session = Depends(get_db)):
        check_slug(body.provider_slug)
        if body.task_type not in catalogue.TASK_TYPES:
            err(422, "validation_error", f"task_type must be one of {catalogue.TASK_TYPES}")
        cred = get_credential(db, user, body.provider_slug)
        if not cred or not cred.enabled:
            err(422, "provider_not_connected",
                f"Connect your {catalogue.PROVIDERS[body.provider_slug]['name']} API key in "
                "AI Provider Manager before generating.")
        model_id = body.model_id or cred.default_model_id or catalogue.DEFAULT_MODEL[body.provider_slug]
        model = catalogue.get_model(body.provider_slug, model_id)
        if not model:
            err(422, "unsupported_model", f"Model '{model_id}' is not in the {body.provider_slug} catalogue.")
        if not catalogue.model_enabled(body.provider_slug, model, settings):
            err(422, "model_disabled",
                f"{model['display_name']} is disabled: its licence/commercial terms are unverified. "
                "An operator must confirm terms and set REPLICATE_TRYON_ENABLED=true to enable it.")
        if body.task_type not in model["task_types"]:
            err(422, "unsupported_task",
                f"{model['display_name']} does not support {body.task_type}. "
                f"Supported: {', '.join(model['task_types'])}.")
        human = product = None
        if body.human_model_id:
            human = owned(db, HumanModel, body.human_model_id, user, "Model")
            if not human.images:
                err(422, "missing_input_image", "Selected human model has no reference image yet.")
            if not human.consent_confirmed:
                err(422, "consent_required",
                    "Confirm you have the right/consent to use this person's photo before generating.")
        if body.product_id:
            product = owned(db, Product, body.product_id, user, "Product")
            if not product.images:
                err(422, "missing_input_image", "Selected product has no reference image yet.")
        if body.project_id:
            owned(db, Project, body.project_id, user, "Project")
        needs_both = body.task_type in ("garment_try_on", "product_to_model", "object_editing")
        if needs_both and (not human or not product):
            err(422, "missing_input_image", f"{body.task_type} needs both a human model and a product.")
        if not needs_both and not human and not product:
            err(422, "missing_input_image", "Select a human model (or product) to edit.")
        if (body.provider_slug == "fashn" and model_id == "tryon-v1.6" and product
                and product.category in catalogue.FASHN_V16_UNSUPPORTED):
            err(422, "unsupported_category",
                "tryon-v1.6 supports tops/bottoms/one-pieces only. Use tryon-max for "
                "shoes, bags, accessories and jewelry.")
        job = GenerationJob(
            user_id=user.id, task_type=body.task_type, provider_slug=body.provider_slug,
            model_id=model_id, human_model_id=body.human_model_id, product_id=body.product_id,
            project_id=body.project_id, instruction=body.instruction, quality=body.quality,
            aspect_ratio=body.aspect_ratio, status="queued", progress_stage="queued",
            estimated_cost_usd=catalogue.estimate_cost_usd(body.provider_slug, model_id, body.quality),
            cost_is_estimate=True,
        )
        db.add(job)
        db.commit()
        return job_out(job)

    @app.get("/v1/generation-jobs")
    def list_jobs(status: str | None = None, project_id: str | None = None,
                  user: User = Depends(current_user), db: Session = Depends(get_db)):
        query = select(GenerationJob).where(GenerationJob.user_id == user.id)
        if status:
            query = query.where(GenerationJob.status == status)
        if project_id:
            query = query.where(GenerationJob.project_id == project_id)
        rows = db.scalars(query.order_by(GenerationJob.created_at.desc()).limit(200)).all()
        return [job_out(j) for j in rows]

    @app.get("/v1/generation-jobs/{job_id}")
    def get_job(job_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        return job_out(owned(db, GenerationJob, job_id, user, "Generation job"))

    @app.post("/v1/generation-jobs/{job_id}/cancel")
    def cancel_job(job_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        job = owned(db, GenerationJob, job_id, user, "Generation job")
        if job.status in TERMINAL:
            err(409, "job_already_finished", f"Job is already {job.status}.")
        job.cancel_requested = True
        if job.status == "queued":
            job.status, job.progress_stage = "cancelled", "cancelled"
        db.commit()
        return job_out(job)

    @app.post("/v1/generation-jobs/{job_id}/regenerate", status_code=201)
    def regenerate_job(job_id: str, user: User = Depends(current_user), db: Session = Depends(get_db)):
        old = owned(db, GenerationJob, job_id, user, "Generation job")
        return create_job(JobIn(
            task_type=old.task_type, human_model_id=old.human_model_id, product_id=old.product_id,
            provider_slug=old.provider_slug, model_id=old.model_id, instruction=old.instruction,
            quality=old.quality, aspect_ratio=old.aspect_ratio, project_id=old.project_id,
        ), user=user, db=db)

    # ------------------------------------------------------- gallery / usage
    @app.get("/v1/gallery")
    def gallery(user: User = Depends(current_user), db: Session = Depends(get_db)):
        rows = db.scalars(select(GenerationJob).where(
            GenerationJob.user_id == user.id, GenerationJob.status == "succeeded")
            .order_by(GenerationJob.created_at.desc()).limit(200)).all()
        return [job_out(j) for j in rows]

    @app.get("/v1/usage")
    def usage(user: User = Depends(current_user), db: Session = Depends(get_db)):
        rows = db.scalars(select(UsageRecord).where(UsageRecord.user_id == user.id)
                          .order_by(UsageRecord.created_at.desc()).limit(500)).all()
        records = [{"provider_slug": r.provider_slug, "model_id": r.model_id, "status": r.status,
                    "estimated_cost_usd": r.estimated_cost_usd, "cost_is_estimate": r.cost_is_estimate,
                    "created_at": r.created_at.isoformat()} for r in rows]
        totals: dict[str, dict] = {}
        for r in rows:
            bucket = totals.setdefault(r.provider_slug, {"generations": 0, "succeeded": 0,
                                                         "estimated_cost_usd": 0.0})
            bucket["generations"] += 1
            if r.status == "succeeded":
                bucket["succeeded"] += 1
                bucket["estimated_cost_usd"] = round(
                    bucket["estimated_cost_usd"] + (r.estimated_cost_usd or 0), 4)
        return {"records": records, "totals": totals}

    # -------------------------------------------------------------- settings
    @app.get("/v1/settings/preferences")
    def get_preferences(user: User = Depends(current_user)):
        return {"default_provider_slug": user.default_provider_slug,
                "default_quality": user.default_quality,
                "default_aspect_ratio": user.default_aspect_ratio}

    @app.patch("/v1/settings/preferences")
    def patch_preferences(body: PreferencesPatch, user: User = Depends(current_user),
                          db: Session = Depends(get_db)):
        updates = body.model_dump(exclude_unset=True)
        if updates.get("default_provider_slug") not in (None, *catalogue.PROVIDERS):
            err(422, "validation_error", "Unknown default_provider_slug.")
        for key, value in updates.items():
            setattr(user, key, value)
        db.commit()
        return get_preferences(user)

    # ----------------------------------------------------------------- media
    @app.get("/v1/media/{asset_id}")
    def media(asset_id: str, token: str = "", db: Session = Depends(get_db)):
        if not verify_media_token(settings.jwt_secret, asset_id, token):
            err(403, "invalid_media_token", "Media link is invalid or expired.")
        asset = db.get(MediaAsset, asset_id)
        if not asset:
            err(404, "not_found", "Media not found.")
        try:
            data = storage.get(asset.storage_key)
        except (FileNotFoundError, KeyError):
            err(404, "not_found", "Media file is missing.")
        return Response(content=data, media_type=asset.content_type,
                        headers={"Cache-Control": "private, max-age=3600"})

    @app.get("/health")
    def health():
        return {"ok": True}

    return app


app = create_app()
