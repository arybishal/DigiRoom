# Backend Architecture — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Phase | Step 1 — documentation only; no production code |
| Status legend | **CONFIRMED** · **PROPOSED** (needs approval) · **UNVERIFIED** (provider fact) |

Related: [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md)

---

## 1. Role of the backend

One shared backend serves Android (CONFIRMED first) and the future Next.js web app
(CONFIRMED). It owns: authentication, user data, model/product libraries, the BYOK
credential vault, AI orchestration, generation jobs, gallery, usage/cost records,
and all communication with external AI providers.

**Non-negotiable rules**

1. Clients never call AI providers and never receive provider API keys.
2. No Android-specific or web-specific business logic in the backend; client
   differences are limited to auth-token transport and push-notification tokens.
3. Every user-owned row and storage object is ownership-checked on every access.
4. Generation is asynchronous for clients regardless of provider sync/async shape.
5. Provider result bytes are copied to our storage immediately (provider URLs
   expire: Replicate ~1 hour, FASHN CDN ~3 days — research, 2026-12-19).

## 2. Proposed stack (PROPOSED, validated in SYSTEM_ARCHITECTURE §7)

| Concern | Proposal | Notes / alternatives |
|---|---|---|
| Language/framework | Python 3.x + FastAPI | Async I/O for provider polling; Pydantic schemas; OpenAPI generated from code. Alternatives: NestJS, Go, Django — see system doc |
| Database | PostgreSQL | Relational ownership model, JSONB for provider parameters |
| Migrations | Alembic | See [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §8 |
| Queue/cache/limits | Redis + worker framework (ARQ or Celery — decide Step 2) | ARQ is asyncio-native and light; Celery is heavier but battle-tested. Either sits behind our job interface |
| Object storage | S3-compatible via presigned URLs | AWS S3 / Cloudflare R2 / MinIO (dev) |
| Image processing | Pillow (+ libvips if throughput demands) in workers | Validation, EXIF strip, derivatives |
| Crypto | Envelope encryption, KMS/secret-manager KEK | §6 |
| Observability | Structured logs, OpenTelemetry traces, metrics | §9 |
| Packaging | Containers; API and worker images from one codebase | §10 |

Exact versions are pinned in Step 2, not here — this document must not invent
dependency versions (Step 1 rule).

## 3. Process topology

```
                ┌─────────────┐      ┌──────────────────┐
   clients ────▶│ API process │─────▶│ PostgreSQL       │
   (REST /v1)   │ (stateless, │      └──────────────────┘
                │  N replicas)│─────▶┌──────────────────┐
                └─────────────┘      │ Redis            │
                       ▲             │ queue·cache·     │
                       │ webhooks    │ rate-limit·sem.  │
                ┌──────┴──────┐      └────────┬─────────┘
                │ Webhook     │               │ dequeue
                │ receiver    │      ┌────────▼─────────┐      ┌──────────────┐
                │ (API route) │      │ Worker processes │─────▶│ AI providers │
                └─────────────┘      │ generation ·     │      │ (user's key) │
                                     │ media · cleanup  │      └──────────────┘
                                     └────────┬─────────┘
                                              ▼
                                     ┌──────────────────┐
                                     │ S3-compatible    │
                                     │ object storage   │
                                     └──────────────────┘
```

- **API processes** are stateless; scale horizontally behind a load balancer.
- **Workers** are separated by queue: `generation` (provider calls, long-running),
  `media` (validation/derivatives), `maintenance` (cleanup, reaping, retention).
  A slow provider must never starve image validation, and vice versa.
- **Scheduler** (single instance, leader-elected or cron-style) enqueues periodic
  work: expired-job reaper, orphan-upload cleanup, retention/deletion jobs,
  credential re-test reminders. It does no work itself.
- Graceful shutdown: workers stop taking new jobs, finish or safely requeue
  in-flight ones (job state in PostgreSQL makes this recoverable, §5.3).

## 4. Code organisation (modular monolith, PROPOSED)

```
backend/
  api/            routers per resource; auth dependency; error mapping
  domain/
    identity/     accounts, tokens, preferences
    library/      human models, products, reference images, projects
    providers/    catalogue reads, credential vault service, connection tests
    generation/   job creation, state machine, cost estimation, results
    gallery/      search/filter/read models, home dashboard aggregates
  ai_engine/      registry, adapters, capability registry, task router
                  → AI_ENGINE_ARCHITECTURE.md / AI_PROVIDER_INTEGRATION.md
  media/          upload sessions, validation pipeline, derivatives, storage keys
  workers/        task definitions per queue
  platform/       config, db session, redis, crypto, logging, tracing,
                  rate limiting, error taxonomy, idempotency helpers
```

Dependency rules:

- `api → domain → platform`; `domain → ai_engine` (interface only);
  `ai_engine ↛ domain` (adapters receive plain inputs, return plain outputs).
- Domain modules call each other through service functions; no cross-module table
  writes. Read-only aggregate queries (Home/Gallery) live in `gallery/`.
- Only `platform/crypto` + `providers/` handle decrypted credentials.
- Only `media/` builds storage keys or signs URLs.
- Adding a provider = one new adapter + capability-registry entries + tests.
  No changes to API, domain, or clients (CONFIRMED extensibility requirement).

## 5. Generation job execution

Job states and transitions are defined once in
[SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §5. Backend responsibilities:

### 5.1 Creation (API, synchronous part)

1. Authenticate; validate payload against the capability registry (task type,
   provider, model, category support, parameter ranges).
2. Verify ownership + `ready` status of model/product assets; verify credential
   exists, is enabled, and belongs to the user.
3. Estimate cost (labelled estimate; exact only where provider pricing is fixed,
   e.g. FASHN credits; approximate for compute-billed Replicate models).
4. Persist job `queued` + `job_events` row in one transaction; enqueue worker task.
   `Idempotency-Key` (per user) makes client retries safe — same key + same payload
   returns the existing job; same key + different payload is a `409`.
5. Return `202` with the job resource. The API never waits for generation.

### 5.2 Execution (worker)

1. Claim job (row lock / compare-and-swap on status) → `validating`.
2. Re-check ownership, asset readiness, credential enabled (state may have changed
   since creation). Acquire **per-credential concurrency slot** (Redis semaphore;
   FASHN default cap 6 per organisation — research 2026-12-19). If no slot, requeue
   with delay without consuming an attempt.
3. Prepare provider inputs per adapter contract: short-lived signed URLs preferred
   (FASHN explicitly recommends short-lived signed URLs; base64 for sensitive
   photos is their suggested hybrid), respecting per-provider format/size limits
   from the capability registry (e.g. FASHN Try-On Max ≤30 MiB, aspect 1:16–16:1).
4. Decrypt credential in memory → submit via adapter → persist `provider_job_id`
   **before** polling (crash-safe resume, no double submission/charge).
5. Async providers: poll with backoff (respecting provider poll limits, e.g. FASHN
   status 50 req/10 s) and/or accept webhook acceleration; sync providers
   (Gemini/OpenAI): the call itself is the wait, with strict HTTP timeouts.
6. On result: `processing` → download immediately → validate (format, dimensions,
   decode) → store original result + derivatives → write `usage_records` →
   `succeeded`. On failure: map to error taxonomy, apply retry policy
   ([SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §8), else `failed`.
7. Zeroise credential buffers; log outcome with IDs only.

### 5.3 Crash recovery and reconciliation

- PostgreSQL is the job system of record; Redis is transport. A reconciler scans
  non-terminal jobs whose worker heartbeat is stale and re-enqueues them; execution
  resumes from persisted state (`provider_job_id` present ⇒ resume polling, never
  resubmit).
- Webhooks are hints, not truth: handler verifies authenticity where the provider
  supports it, records the event idempotently, and enqueues a status check; the
  worker re-fetches authoritative status/result from the provider.
- Deadline reaper moves overdue jobs to `expired`; late provider results for
  `cancelled`/`expired` jobs are discarded (and never billed to gallery/usage as
  successes — actual provider charges, if any, are still recorded in usage).

### 5.4 Cancellation

- `queued`/`validating`: cancel immediately, release slot.
- `running`/`provider_waiting`: attempt provider cancel where supported (Replicate:
  supported; FASHN: UNVERIFIED — assume abandon + discard late result; sync
  Gemini/OpenAI calls: abandon client-side, worker discards outcome).
- Cancellation never refunds provider credits by itself; UI copy must say so.

## 6. Credential vault implementation

Envelope encryption as specified in [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md)
§6.2. Backend specifics:

- Encrypt on receipt in the API process; plaintext lifetime is one request.
- Store: `ciphertext`, `wrapped_dek`, `kek_id`, `algorithm`, `key_last4`,
  `key_fingerprint` (salted hash for duplicate detection), status, timestamps.
  Schema: [DATABASE_DESIGN.md](DATABASE_DESIGN.md).
- Decrypt only in workers (generation, connection test, model discovery) and only
  after ownership + enabled checks. The API process never decrypts for reads.
- KEK lives in a managed KMS/secret manager (choice follows hosting decision);
  access limited to the backend service identity; rotation re-wraps DEKs in a
  background job; every decrypt is audit-logged (who/when/job, never the key).
- Log/error scrubbing: a platform-level filter redacts anything matching known key
  patterns and all `Authorization` headers before logs leave the process.
- Connection test: cheapest safe authenticated provider call, executed in a worker,
  result stored as status + sanitised error code. No test generation is performed
  (tests must not spend user credits on images) unless a provider offers no other
  authenticated check — then the UI must warn before spending (open question).

## 7. Media pipeline (summary; detail in IMAGE_PROCESSING.md)

1. Upload session created by API (quota, declared type/size checked).
2. Client uploads bytes directly to storage via presigned URL (API never proxies
   image bytes in the normal path; keeps API memory/bandwidth flat).
3. Completion call → worker validates: magic-byte format sniffing (never trust
   extension/`Content-Type`), full decode, dimension/size limits, malware scan
   (PROPOSED: ClamAV or cloud equivalent), EXIF/GPS stripping, colour-profile
   normalisation decision recorded in [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md).
4. Derivatives generated (thumbnail, preview, provider-ready variants); asset marked
   `ready` or `rejected` with reason.
5. Orphaned sessions/objects (never completed) are reaped by maintenance jobs.

Security note: presigned URLs are bearer capabilities — short expiry (PROPOSED
≤15 min), single object, single method, issued only after auth + ownership checks.

## 8. API layer conventions

Full contract: [API_SPECIFICATION.md](API_SPECIFICATION.md). Backend rules:

- Versioned REST under `/v1`; OpenAPI generated from FastAPI schemas is the
  contract source of truth; CI fails if generated OpenAPI drifts from the committed
  snapshot without a deliberate update.
- Uniform error envelope + `error_code` taxonomy; no stack traces, SQL, provider
  raw payloads, keys, or signed URLs in error responses.
- Cursor pagination for lists; explicit `limit` caps; filtering/sorting allow-lists.
- All mutating generation/provider endpoints accept `Idempotency-Key`.
- Request IDs generated/propagated (`X-Request-Id`) and echoed in responses/logs.
- Rate limiting in Redis (per user, per IP for auth) — defaults in
  [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §6.4.

## 9. Observability

- **Logs:** structured JSON; fields `ts, level, service, request_id, user_id,
  job_id, provider, model, error_code, duration_ms`. Scrubber (§6) runs before emit.
- **Traces:** OpenTelemetry across API → queue → worker → provider HTTP call.
  Provider spans carry status class and latency, never payloads or keys.
- **Metrics:** request rate/latency/errors per route; queue depth + oldest-job age
  per queue; job outcomes by provider/model/error_code; per-credential semaphore
  saturation; result-ingestion latency/failures; upload validation outcomes;
  storage bytes per user (quota/alerting).
- **Alerts (PROPOSED):** result-ingestion failures (expiring provider outputs),
  job failure-rate spike per provider, queue age beyond threshold, auth-failure
  spike, KMS/decrypt errors, disk/backup failures.
- **Health:** `/health/live` (process) and `/health/ready` (DB/Redis/storage).
  Provider availability never gates readiness — BYOK means provider health is
  per-user.

## 10. Deployment, environments, CI/CD (PROPOSED)

- One codebase, two images (API, worker) + scheduler role; configuration via
  environment + secret manager; no secrets in images or repo (CI secret scanning).
- Environments: local (containers: Postgres/Redis/MinIO), staging, production.
  Staging uses test accounts and, where available, provider test/sandbox keys;
  otherwise a fake provider adapter. **Production user keys are never used in
  staging.**
- CI gates: lint, type-check, unit tests, API contract tests, migration
  up/down check on a scratch DB, dependency + licence scan
  ([DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md)).
- CD: immutable images → staging → smoke tests (auth, upload, full job lifecycle
  against fake adapter) → manual approval → rolling production deploy; workers
  drain before termination; DB migrations run as a separate, backward-compatible
  step (expand → deploy → contract).
- Rollback: previous image + expand/contract migrations make rollback a redeploy,
  not a restore. Restore path (backups/PITR) is for data incidents only — see
  [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §9.2.

## 11. Scaling notes

- API: stateless, horizontal. Workers: scale by queue depth; generation workers are
  I/O-bound (waiting on providers), so high concurrency per process is expected —
  bounded by per-credential semaphores and provider rate limits, not CPU.
- PostgreSQL: connection pooling (PgBouncer or equivalent) before adding API
  replicas; read replica only when gallery/home reads measurably contend.
- Redis: single node acceptable at launch (state reconstructible from PostgreSQL);
  managed HA is a revenue-stage upgrade.
- The modular monolith splits along domain boundaries only if a module's scaling or
  deployment cadence demonstrably diverges; premature microservices are rejected.

## 12. Open questions

1. Hosting provider (drives KMS, storage, Redis/Postgres managed choices, cost).
2. Worker framework: ARQ vs Celery (decide Step 2 with a spike).
3. Auth: backend-owned vs managed (see system doc §6.1) — affects identity module.
4. Connection-test strategy per provider where no free authenticated endpoint exists.
5. Malware scanning: self-hosted ClamAV vs cloud service vs format-decode-only.
6. Push notifications (FCM) for job completion in v1?
7. Multi-region / data-residency requirements, if any, for human photos.
