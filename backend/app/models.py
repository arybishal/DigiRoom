"""Database models. Every user-owned row carries ``user_id`` and every query
in the API layer filters on it (user isolation). Image bytes live in object
storage; the DB stores MediaAsset metadata only. BYOK credentials store
ciphertext + last4 + fingerprint only — never plaintext.
"""
from __future__ import annotations

import uuid
from datetime import datetime, timezone

from sqlalchemy import Boolean, DateTime, Float, ForeignKey, Index, Integer, String, Text, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column, relationship

from .db import Base


def _id() -> str:
    return uuid.uuid4().hex


def _now() -> datetime:
    return datetime.now(timezone.utc)


class TimestampMixin:
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=_now, onupdate=_now)


class User(Base, TimestampMixin):
    __tablename__ = "users"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    email: Mapped[str] = mapped_column(String(320), unique=True, index=True)
    password_hash: Mapped[str] = mapped_column(String(512))
    display_name: Mapped[str] = mapped_column(String(200), default="")
    # Preferences (GET/PATCH /settings/preferences)
    default_provider_slug: Mapped[str | None] = mapped_column(String(64), nullable=True)
    default_quality: Mapped[str] = mapped_column(String(32), default="standard")
    default_aspect_ratio: Mapped[str] = mapped_column(String(16), default="3:4")


class RefreshToken(Base):
    __tablename__ = "refresh_tokens"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    token_hash: Mapped[str] = mapped_column(String(128), unique=True, index=True)
    expires_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    revoked: Mapped[bool] = mapped_column(Boolean, default=False)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=_now)


class MediaAsset(Base, TimestampMixin):
    __tablename__ = "media_assets"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    storage_key: Mapped[str] = mapped_column(String(512))
    thumbnail_key: Mapped[str | None] = mapped_column(String(512), nullable=True)
    content_type: Mapped[str] = mapped_column(String(100))
    size_bytes: Mapped[int] = mapped_column(Integer, default=0)
    width: Mapped[int | None] = mapped_column(Integer, nullable=True)
    height: Mapped[int | None] = mapped_column(Integer, nullable=True)


class HumanModel(Base, TimestampMixin):
    __tablename__ = "human_models"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    name: Mapped[str] = mapped_column(String(200))
    description: Mapped[str] = mapped_column(Text, default="")
    gender: Mapped[str] = mapped_column(String(32), default="unspecified")
    consent_confirmed: Mapped[bool] = mapped_column(Boolean, default=False)
    images: Mapped[list["ModelImage"]] = relationship(cascade="all, delete-orphan", order_by="ModelImage.created_at")


class ModelImage(Base, TimestampMixin):
    __tablename__ = "model_images"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    human_model_id: Mapped[str] = mapped_column(ForeignKey("human_models.id", ondelete="CASCADE"), index=True)
    asset_id: Mapped[str] = mapped_column(ForeignKey("media_assets.id", ondelete="CASCADE"))
    kind: Mapped[str] = mapped_column(String(32), default="other")  # full_body|half_body|portrait|other
    asset: Mapped[MediaAsset] = relationship()


class Product(Base, TimestampMixin):
    __tablename__ = "products"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    name: Mapped[str] = mapped_column(String(200))
    description: Mapped[str] = mapped_column(Text, default="")
    category: Mapped[str] = mapped_column(String(32), default="other", index=True)
    color: Mapped[str] = mapped_column(String(100), default="")
    images: Mapped[list["ProductImage"]] = relationship(cascade="all, delete-orphan", order_by="ProductImage.created_at")


class ProductImage(Base, TimestampMixin):
    __tablename__ = "product_images"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    product_id: Mapped[str] = mapped_column(ForeignKey("products.id", ondelete="CASCADE"), index=True)
    asset_id: Mapped[str] = mapped_column(ForeignKey("media_assets.id", ondelete="CASCADE"))
    kind: Mapped[str] = mapped_column(String(32), default="front")  # front|back|side|detail|other
    asset: Mapped[MediaAsset] = relationship()


class Project(Base, TimestampMixin):
    __tablename__ = "projects"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    name: Mapped[str] = mapped_column(String(200))
    description: Mapped[str] = mapped_column(Text, default="")


class ProviderCredential(Base, TimestampMixin):
    __tablename__ = "provider_credentials"
    __table_args__ = (UniqueConstraint("user_id", "provider_slug", name="uq_credential_user_provider"),)
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    provider_slug: Mapped[str] = mapped_column(String(64), index=True)
    ciphertext: Mapped[str] = mapped_column(Text)  # Fernet token, never plaintext
    key_last4: Mapped[str] = mapped_column(String(8), default="")
    fingerprint: Mapped[str] = mapped_column(String(64), default="")  # sha256 hex of key
    enabled: Mapped[bool] = mapped_column(Boolean, default=True)
    default_model_id: Mapped[str | None] = mapped_column(String(200), nullable=True)
    # verified = authenticated probe succeeded; unverified = provider has no
    # verified zero-cost probe (FASHN), key saved but not yet proven.
    status: Mapped[str] = mapped_column(String(32), default="unverified")
    status_message: Mapped[str] = mapped_column(Text, default="")


class GenerationJob(Base, TimestampMixin):
    __tablename__ = "generation_jobs"
    __table_args__ = (Index("ix_jobs_user_status", "user_id", "status"),)
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    task_type: Mapped[str] = mapped_column(String(48))
    provider_slug: Mapped[str] = mapped_column(String(64))
    model_id: Mapped[str] = mapped_column(String(200))
    human_model_id: Mapped[str | None] = mapped_column(String(32), nullable=True)
    product_id: Mapped[str | None] = mapped_column(String(32), nullable=True)
    project_id: Mapped[str | None] = mapped_column(String(32), nullable=True, index=True)
    instruction: Mapped[str] = mapped_column(Text, default="")
    quality: Mapped[str] = mapped_column(String(32), default="standard")
    aspect_ratio: Mapped[str] = mapped_column(String(16), default="3:4")
    # queued|validating|running|provider_waiting|processing|succeeded|failed|cancelled|expired
    status: Mapped[str] = mapped_column(String(32), default="queued", index=True)
    progress_stage: Mapped[str] = mapped_column(String(64), default="queued")
    error_code: Mapped[str | None] = mapped_column(String(64), nullable=True)
    error_message: Mapped[str | None] = mapped_column(Text, nullable=True)
    estimated_cost_usd: Mapped[float | None] = mapped_column(Float, nullable=True)
    cost_is_estimate: Mapped[bool] = mapped_column(Boolean, default=True)
    provider_job_id: Mapped[str | None] = mapped_column(String(300), nullable=True)
    result_asset_id: Mapped[str | None] = mapped_column(String(32), nullable=True)
    cancel_requested: Mapped[bool] = mapped_column(Boolean, default=False)


class UsageRecord(Base):
    __tablename__ = "usage_records"
    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=_id)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    job_id: Mapped[str | None] = mapped_column(String(32), nullable=True, index=True)
    provider_slug: Mapped[str] = mapped_column(String(64))
    model_id: Mapped[str] = mapped_column(String(200))
    status: Mapped[str] = mapped_column(String(32))
    estimated_cost_usd: Mapped[float | None] = mapped_column(Float, nullable=True)
    cost_is_estimate: Mapped[bool] = mapped_column(Boolean, default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=_now)
