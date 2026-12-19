"""Runtime configuration from environment variables.

Secrets are never hardcoded. For local development only, a credential master
key and JWT secret are generated into ``data/dev-secrets.json`` (gitignored)
when the corresponding env vars are absent, with a loud warning. Production
deployments MUST set CREDENTIAL_MASTER_KEY and JWT_SECRET via a secret manager.
"""
from __future__ import annotations

import json
import os
import secrets
import warnings
from dataclasses import dataclass
from pathlib import Path

from cryptography.fernet import Fernet

BASE_DIR = Path(__file__).resolve().parent.parent


@dataclass
class Settings:
    database_url: str
    jwt_secret: str
    credential_master_key: str  # Fernet key (urlsafe base64, 32 bytes)
    storage_dir: Path
    s3_bucket: str | None
    s3_endpoint_url: str | None
    s3_region: str | None
    worker_enabled: bool
    worker_poll_seconds: float
    job_timeout_seconds: float
    provider_poll_seconds: float
    media_token_ttl_seconds: int
    max_upload_bytes: int
    rate_limit_per_minute: int
    replicate_tryon_enabled: bool
    public_base_url: str  # optional prefix for media URLs, "" = relative

    @classmethod
    def from_env(cls) -> "Settings":
        data_dir = Path(os.environ.get("DATA_DIR", BASE_DIR / "data"))
        data_dir.mkdir(parents=True, exist_ok=True)
        dev_secrets = _load_dev_secrets(data_dir)

        master_key = os.environ.get("CREDENTIAL_MASTER_KEY") or dev_secrets.get("credential_master_key")
        if not master_key:
            master_key = Fernet.generate_key().decode()
            dev_secrets["credential_master_key"] = master_key
            _save_dev_secrets(data_dir, dev_secrets)
            warnings.warn(
                "CREDENTIAL_MASTER_KEY not set: generated a DEV key in data/dev-secrets.json. "
                "Set CREDENTIAL_MASTER_KEY from a secret manager in production; "
                "losing/rotating it makes stored BYOK credentials undecryptable.",
                stacklevel=2,
            )
        jwt_secret = os.environ.get("JWT_SECRET") or dev_secrets.get("jwt_secret")
        if not jwt_secret:
            jwt_secret = secrets.token_urlsafe(48)
            dev_secrets["jwt_secret"] = jwt_secret
            _save_dev_secrets(data_dir, dev_secrets)
            warnings.warn("JWT_SECRET not set: generated a DEV secret in data/dev-secrets.json.", stacklevel=2)

        default_db = f"sqlite:///{(data_dir / 'app.db').as_posix()}"
        return cls(
            database_url=os.environ.get("DATABASE_URL", default_db),
            jwt_secret=jwt_secret,
            credential_master_key=master_key,
            storage_dir=Path(os.environ.get("STORAGE_DIR", data_dir / "storage")),
            s3_bucket=os.environ.get("S3_BUCKET") or None,
            s3_endpoint_url=os.environ.get("S3_ENDPOINT_URL") or None,
            s3_region=os.environ.get("S3_REGION") or None,
            worker_enabled=os.environ.get("WORKER_ENABLED", "true").lower() not in ("0", "false", "no"),
            worker_poll_seconds=float(os.environ.get("WORKER_POLL_SECONDS", "2")),
            job_timeout_seconds=float(os.environ.get("JOB_TIMEOUT_SECONDS", "900")),
            provider_poll_seconds=float(os.environ.get("PROVIDER_POLL_SECONDS", "3")),
            media_token_ttl_seconds=int(os.environ.get("MEDIA_TOKEN_TTL_SECONDS", str(7 * 24 * 3600))),
            max_upload_bytes=int(os.environ.get("MAX_UPLOAD_BYTES", str(30 * 1024 * 1024))),
            rate_limit_per_minute=int(os.environ.get("RATE_LIMIT_PER_MINUTE", "300")),
            replicate_tryon_enabled=os.environ.get("REPLICATE_TRYON_ENABLED", "false").lower() in ("1", "true", "yes"),
            public_base_url=os.environ.get("PUBLIC_BASE_URL", "").rstrip("/"),
        )


def _load_dev_secrets(data_dir: Path) -> dict:
    path = data_dir / "dev-secrets.json"
    if path.exists():
        try:
            return json.loads(path.read_text())
        except (ValueError, OSError):
            return {}
    return {}


def _save_dev_secrets(data_dir: Path, values: dict) -> None:
    path = data_dir / "dev-secrets.json"
    path.write_text(json.dumps(values))
    try:
        path.chmod(0o600)
    except OSError:
        pass
