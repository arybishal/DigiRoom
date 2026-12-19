# AI Virtual Try-On Studio — Backend + AI Engine

FastAPI backend implementing the shared `/v1` API contract for the Android and
Web clients, with real BYOK provider adapters (FASHN AI, Google Gemini,
OpenAI, Replicate). No fake results: generation is always a real provider
HTTP call with the user's own decrypted key, executed by a background worker.

Spec sources: `../docs/API_SPECIFICATION.md`, `DATABASE_DESIGN.md`,
`BACKEND_ARCHITECTURE.md`, `AI_ENGINE_ARCHITECTURE.md`,
`AI_PROVIDER_RESEARCH.md`, `SECURITY_AND_PRIVACY.md`.

## Run (local dev)

```bash
cd backend
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
.venv/bin/uvicorn app.main:app --reload --port 8000
# API docs: http://127.0.0.1:8000/docs   Health: /health
```

Defaults with no env vars: SQLite at `data/app.db`, local file storage at
`data/storage/`, in-process background worker enabled. Dev JWT/master keys
are generated into `data/dev-secrets.json` (gitignored, chmod 600) with a
warning — set real secrets in production (see `.env.example`).

Docker: `docker build -t tryon-backend . && docker run -p 8000:8000 -v tryon-data:/app/data tryon-backend`

## Tests

```bash
.venv/bin/python -m pytest -q
```

13 tests: auth + refresh rotation, cross-user isolation, upload validation,
signed media tokens, credential encryption (no plaintext in DB), provider
connection-test policy, FASHN async job lifecycle, Gemini sync job, Replicate
licence-disabled gate, cancel/preferences/account deletion, and adapter
request-shape/error-mapping tests. Provider HTTP is mocked with
`httpx.MockTransport`; no live keys are used or needed.

## Environment variables

See `.env.example`. Key ones:

| Variable | Purpose |
|---|---|
| `DATABASE_URL` | Default `sqlite:///./data/app.db`. PostgreSQL: `postgresql+psycopg://…` (install `psycopg[binary]`; same SQLAlchemy models). |
| `JWT_SECRET` | Access-token + media-token signing secret. |
| `CREDENTIAL_MASTER_KEY` | Fernet master key for BYOK encryption. Source from a KMS/secret manager in production; rotating/losing it makes stored keys undecryptable. |
| `DATA_DIR`, `STORAGE_DIR` | Local data/storage roots. |
| `S3_BUCKET`, `S3_ENDPOINT_URL`, `S3_REGION` | Switch storage to S3-compatible object storage (boto3; AWS credentials via standard env/instance-role chain). |
| `WORKER_ENABLED` | In-process job worker (default true). |
| `PUBLIC_BASE_URL` | Prefix for media URLs if clients need absolute URLs. |
| `RATE_LIMIT_PER_MINUTE` | Per-IP in-memory limit (default 300). |
| `REPLICATE_TRYON_ENABLED` | Enable `prunaai/p-image-try-on` **only after** confirming its commercial licence. Default false. |

## Architecture

- `app/main.py` — `/v1` routes, error envelope `{error:{code,message,details?}}`,
  auth dependency, per-IP rate limiting, signed media serving.
- `app/models.py` — SQLAlchemy models; every user-owned row has `user_id`
  and every query filters on it. Credentials store ciphertext + last4 +
  SHA-256 fingerprint only.
- `app/security.py` — PBKDF2-HMAC-SHA256 passwords (600k iterations), JWT
  access tokens (15 min), rotating refresh tokens stored hashed, Fernet
  credential encryption, HMAC media tokens.
- `app/catalogue.py` — provider/model catalogue from verified research,
  with honest lifecycle labels and cost estimates.
- `app/providers.py` — real adapters: FASHN `POST /v1/run` + poll
  `/v1/status/{id}`; Gemini `generateContent` inline-image editing; OpenAI
  `POST /v1/images/edits` multipart; Replicate predictions + poll/cancel.
- `app/worker.py` — job execution: queued → validating → running →
  provider_waiting → processing → succeeded/failed/cancelled/expired.
  Provider job IDs are persisted before polling, so restarts resume polling
  instead of resubmitting (no double charge). Results are downloaded
  immediately (Replicate deletes API outputs after ~1 h, FASHN CDN ~3 days).
- `app/storage.py` — local filesystem or S3-compatible storage behind one
  interface. `app/images.py` — Pillow validation (JPEG/PNG/WebP, 30 MB),
  EXIF stripping, thumbnails.

### Connection-test policy (per provider research)

- **FASHN**: no verified zero-cost probe and no free API credits → key is
  saved with `status="unverified"` and proven on first generation.
- **Gemini / OpenAI / Replicate**: authenticated probe (`GET models` /
  `GET models` / `GET account`); 401/403 rejects the key and nothing is
  saved. Unexpected probe responses save as `unverified` rather than
  falsely rejecting.

### Migrations (honest status)

Schema is created with SQLAlchemy `create_all` (`scripts/init_db.py`).
**Alembic is not yet set up** — adopt it before the first production schema
change: `alembic init`, point `target_metadata` at `app.db.Base.metadata`,
autogenerate the baseline from the current models, and stamp existing DBs.

### Scaling path

The job table is the system of record. For multi-replica production: run
PostgreSQL + S3 storage, set `WORKER_ENABLED=false` on API replicas, and
drive `JobWorker.process_job` from Redis/arq (or Celery) workers; move rate
limiting to a shared store/gateway. Provider concurrency (e.g. FASHN's
6-per-organisation) is per user credential by design.

## Known limitations

- No live provider keys were available in this environment, so adapters are
  verified against mocked transports shaped from the researched docs, not
  against live FASHN/Gemini/OpenAI/Replicate accounts. First live generation
  per provider is the real proof (especially FASHN `tryon-max`, which is
  Preview, and Gemini `generateContent` parity for the newest models).
- Gemini/OpenAI try-on is prompt-driven editing — labelled experimental in
  the catalogue; identity/garment preservation is not guaranteed by those
  providers.
- Replicate `prunaai/p-image-try-on` is disabled until its licence is
  confirmed; IDM-VTON is excluded (non-commercial licence).
- Cost figures are estimates (`cost_is_estimate: true`); OpenAI/Gemini are
  token-priced, so exact cost comes from provider usage/billing.
- FASHN has no verified cancel endpoint: cancelling a running FASHN job
  marks it cancelled locally and discards the late result. Replicate cancel
  is real. Sync providers (Gemini/OpenAI) cannot be cancelled mid-call.
- Single-image inputs per side (first model/product reference) in this
  iteration; multi-reference selection is a client/API extension point.
- In-memory rate limiting and SQLite defaults are dev-grade, as documented
  above.
