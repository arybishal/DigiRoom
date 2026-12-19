# System Architecture — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Phase | Step 1 — Product planning & design specification (documentation only) |
| Status legend | **CONFIRMED** = decided by product owner · **PROPOSED** = architect recommendation, needs approval · **UNVERIFIED** = provider fact not confirmed from official docs |

Related: [PRODUCT_VISION.md](PRODUCT_VISION.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) · [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [DECISION_LOG.md](DECISION_LOG.md)

---

## 1. Purpose and scope

AI Virtual Try-On Studio lets a user upload (1) a photograph of a real human model and
(2) a photograph of clothing, garments, accessories, shoes, or other objects, choose an
AI provider and model using **their own API key (BYOK)**, and generate a photorealistic
result of the model wearing the uploaded item.

This is a specialised fashion-photography / virtual try-on platform, **not** a generic
AI image generator. Product priorities, in order:

1. Human identity preservation
2. Garment design preservation (colour, texture, pattern, logo)
3. Natural body proportions and realistic garment fitting
4. Professional fashion-photography quality
5. High-resolution output

> **Honesty constraint (CONFIRMED):** no provider researched guarantees identity,
> garment, or logo preservation. These are quality goals to be measured with the
> project's own test set in Step 3, not properties the architecture can promise.
> See [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md).

### 1.1 Confirmed product decisions

| Decision | Status |
|---|---|
| First platform: native Android, Kotlin, Jetpack Compose | CONFIRMED |
| Android architecture: Clean Architecture + MVVM | CONFIRMED |
| Future platform: Web, Next.js + TypeScript | CONFIRMED |
| Android and Web share one backend and AI processing infrastructure | CONFIRMED |
| BYOK: users connect their own AI provider credentials | CONFIRMED |
| Modular provider system; initial candidates FASHN AI, Google Gemini, OpenAI, Replicate | CONFIRMED |
| Not every provider supports virtual try-on; capabilities documented per provider | CONFIRMED |
| Wearable try-on is separate from general object editing; arbitrary objects are not assumed wearable | CONFIRMED |
| Backend stack Python/FastAPI + PostgreSQL + Redis/workers + S3-compatible storage + REST/OpenAPI | PROPOSED (validated in §7) |
| Authentication approach | PROPOSED (§6.1) |

### 1.2 Task types (CONFIRMED)

The AI engine is task-typed. A provider/model is only ever offered for task types its
capability record supports (see [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md)).

| # | Task type | Inputs | Typical provider fit (from research, 2026-12-19) |
|---|---|---|---|
| 1 | Garment Virtual Try-On | human model + wearable garment | FASHN try-on models; Replicate try-on models (per-model vetting); Google Cloud `virtual-try-on-001` is a separate Cloud product, not the Gemini API |
| 2 | Product-to-Model | product photo (± face/background reference) | FASHN `product-to-model` (Preview; generates a new person — not identity-preserving) |
| 3 | Model Editing | human model + instruction | Gemini / OpenAI image editing (general-purpose, reference-image based) |
| 4 | General Object Editing | object/product + instruction | Gemini / OpenAI image editing; Replicate editing models (per-model) |
| 5 | Image Enhancement | image + enhancement options | Provider-dependent; FASHN Agent upscale is Experimental |
| 6 | Background Editing | image + background instruction/reference | FASHN background-remove (Experimental) / edit; Gemini / OpenAI editing |

Gemini (Developer API) and OpenAI image models are **general-purpose image
generation/editing**, not dedicated virtual try-on APIs. The UI must label them as
image-editing providers, never as guaranteed try-on. Details and sources:
[AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md).

---

## 2. System context

```
                        ┌─────────────────────────────┐
                        │           USER              │
                        │  model photos, garment      │
                        │  photos, own API keys       │
                        └──────┬───────────────┬──────┘
                               │               │
                    ┌──────────▼──────┐ ┌──────▼───────────────┐
                    │ Android app     │ │ Web app (future)     │
                    │ Kotlin/Compose  │ │ Next.js + TypeScript │
                    │ CONFIRMED       │ │ CONFIRMED (Step 4)   │
                    └──────────┬──────┘ └──────┬───────────────┘
                               │  HTTPS, REST /v1, JSON
                               │  presigned URLs for image bytes
                    ┌──────────▼───────────────▼───────────────┐
                    │        SHARED BACKEND (PROPOSED)         │
                    │  FastAPI API · background workers        │
                    │  auth · users · models · products        │
                    │  provider manager (BYOK vault)           │
                    │  AI orchestration · generation jobs      │
                    │  gallery · usage/cost tracking           │
                    └──┬──────────┬──────────┬──────────┬──────┘
                       │          │          │          │
                ┌──────▼───┐ ┌────▼─────┐ ┌──▼────────┐ ┌▼──────────────────┐
                │PostgreSQL│ │  Redis   │ │ S3-compat │ │ External AI       │
                │ metadata │ │ queue/   │ │ object    │ │ providers (BYOK)  │
                │ + jobs   │ │ cache/   │ │ storage   │ │ FASHN · Gemini ·  │
                │          │ │ rate-lim │ │ images    │ │ OpenAI · Replicate│
                └──────────┘ └──────────┘ └───────────┘ └───────────────────┘
```

Key architectural consequences:

- **Clients never call AI providers directly** and never see provider API keys after
  entry. All provider traffic originates from backend workers. This is what makes
  BYOK safe on a mobile client and keeps Android/Web behaviour identical.
- **Image bytes do not flow through the API process** on upload/download in the
  normal path: clients use short-lived presigned URLs against object storage
  (see [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)). The API handles metadata,
  validation decisions, and authorisation.
- **Generation is always asynchronous from the client's point of view**, even when a
  provider is synchronous (Gemini/OpenAI image calls) or offers a sync mode. Clients
  create a job, then poll job status (push notification is a later enhancement).
  This gives one job lifecycle for every provider.
- **Provider outputs are copied into our storage immediately.** Provider result URLs
  expire: Replicate API outputs/inputs/logs are removed after ~1 hour; FASHN CDN
  outputs after ~3 days (base64 single-task output ~60 minutes). Provider URLs are
  never stored as the system of record. (Research notes, accessed 2026-12-19.)

---

## 3. Logical architecture and module boundaries

### 3.1 Product modules (CONFIRMED)

| Module | Responsibility | Owns data |
|---|---|---|
| Home Dashboard | Recent projects/generations, quick-start, stats, connected providers, library shortcuts | nothing (read model over other modules) |
| Model Studio | Human reference photos: upload/capture, multiple models, male/female, full/half/portrait, multiple references, replace/delete, selection | `human_models`, `model_reference_images` |
| Product Studio | Clothing/object references: categories (t-shirts … jewelry, other), multiple images, front/back/side, metadata, replace/delete | `products`, `product_reference_images` |
| AI Try-On Studio | Primary workspace: select model + product → preview → provider/model → parameters → instruction → generate → progress → result → save/export | creates `generation_jobs` |
| AI Provider Manager | BYOK: add/test/enable/disable/remove credentials, model discovery where available, defaults, usage + estimated cost, provider errors | `ai_credentials` (encrypted), provider/model catalogue reads |
| Gallery & History | Results, before/after compare, search/filter, projects, associations, regenerate, download/export, delete, metadata | `projects`, `generation_results` reads |
| Settings | Account/profile, providers, default model, quality/storage/privacy preferences, generation defaults, app info | `user_preferences` |

### 3.2 Backend module boundaries (PROPOSED)

The backend is a **modular monolith** first (one deployable API + worker processes
from the same codebase), with hard internal boundaries so modules can be split later
only if load or team size demands it. Microservices at this stage would add
operational cost without a matching benefit.

```
backend/
  api/            HTTP layer only: routing, auth guard, request/response mapping
  domain/
    identity/     users, preferences, sessions/tokens
    library/      human models, products, reference images, projects
    providers/    provider catalogue, credential vault, connection testing
    generation/   job creation, state machine, cost estimation, results
    gallery/      search/filter read models
  ai_engine/      provider registry, adapters, capability registry, task router
                  (specified in AI_ENGINE_ARCHITECTURE.md)
  media/          upload sessions, validation, derivatives, storage keys
  workers/        job execution, provider polling, result ingestion, cleanup
  platform/       config, logging, tracing, errors, rate limiting, crypto
```

Boundary rules:

1. `api/` contains no business logic; it calls domain services.
2. Domain modules communicate through service interfaces, not by reaching into each
   other's tables. Cross-module reads that are pure reporting (Home, Gallery) may use
   dedicated read queries.
3. Only `ai_engine/` knows provider-specific request/response shapes. Domain code
   speaks in task types and normalised parameters.
4. Only `providers/` + `platform/crypto` ever touch decrypted credentials, and only
   in worker memory at call time (see §6.2).
5. Only `media/` constructs storage keys; no other module invents paths.

### 3.3 Client module boundaries

Android: feature modules per product module over shared core modules — specified in
[ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md). Web mirrors the same feature
split — [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md). **No business rule may exist only
in a client**: validation that matters (ownership, capability support, cost limits,
credential handling) is enforced by the backend; clients validate early for UX only.

---

## 4. Core flows

### 4.1 Image upload flow (model/product reference)

```
Client                     API                      Object storage        Worker
  │  POST /v1/uploads        │                            │                  │
  │ ────────────────────────▶│  create upload session,    │                  │
  │                          │  check quota/type/size     │                  │
  │  presigned PUT URL       │                            │                  │
  │ ◀────────────────────────│                            │                  │
  │  PUT image bytes (direct, resumable where supported)  │                  │
  │ ─────────────────────────────────────────────────────▶│                  │
  │  POST /v1/uploads/{id}/complete                       │                  │
  │ ────────────────────────▶│  HEAD object, verify size  │                  │
  │                          │  enqueue validation ────────────────────────▶│
  │                          │                            │   sniff format,  │
  │                          │                            │   decode, strip  │
  │                          │                            │   EXIF/GPS, make │
  │                          │                            │   derivatives,   │
  │                          │                            │   malware scan   │
  │  poll / refresh asset    │◀──────── asset status: ready / rejected ─────│
```

Full pipeline, limits, and derivative set: [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md),
[STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md). An asset is not selectable for
generation until validation passes (`ready`).

### 4.2 Generation flow (the critical path)

```
Client            API              Queue/Worker            AI provider        Storage
  │ POST /v1/generation-jobs       │                        │                 │
  │ (model_id, product_id,         │                        │                 │
  │  provider, model, params,      │                        │                 │
  │  Idempotency-Key)              │                        │                 │
  │ ──────────────▶│ validate ownership, capability,      │                 │
  │                │ credential enabled, estimate cost    │                 │
  │                │ persist job (queued) + enqueue       │                 │
  │  202 + job     │ ─────────────▶│                        │                 │
  │ ◀──────────────│               │ decrypt credential     │                 │
  │                │               │ (memory only), prepare │                 │
  │                │               │ inputs (signed URL or  │                 │
  │                │               │ base64 per provider)   │                 │
  │                │               │ submit ───────────────▶│                 │
  │ GET job (poll) │               │ poll / webhook ◀───────│                 │
  │ ──────────────▶│ status        │ download result ───────┼────────────────▶│
  │ ◀──────────────│               │ validate, derivatives, │   store result  │
  │                │               │ usage record, succeed  │                 │
  │ GET result + signed download URL                        │                 │
```

Per-credential concurrency: FASHN allows **6 concurrent requests per organisation**
(i.e. per user's key) by default, so the worker pool must queue **per credential**,
not just globally, and treat provider `429`/concurrency errors as backpressure, not
failure. Gemini/OpenAI calls are synchronous HTTP from the worker; Replicate/FASHN
are submit-then-poll or webhook. The job state machine (§5) hides these differences.

### 4.3 Provider connection flow (BYOK)

1. User enters provider + API key in the app → sent once over TLS to the API.
2. API validates shape, encrypts immediately (envelope encryption, §6.2), stores
   ciphertext + `last4` + fingerprint only. Plaintext is never persisted or logged.
3. "Test connection" runs in a worker: cheapest safe authenticated call the provider
   supports; result stored as credential status (`untested | valid | invalid |
   provider_error`) with a sanitised error code.
4. Model discovery runs only where the provider officially supports it (e.g.
   Replicate model search is beta; FASHN model-discovery API is **UNVERIFIED** — the
   capability registry is curated in code/config instead). See
   [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md).
5. Credential can be disabled (kept, unused) or removed (ciphertext deleted).

---

## 5. Generation job lifecycle (state machine)

Single source of truth: `generation_jobs.status`. Clients render progress from this
plus `status_detail`/`progress_stage`; they never infer state from provider responses.

```
                 ┌────────────┐  validation fails   ┌────────┐
        create ─▶│   queued   │────────────────────▶│ failed │
                 └─────┬──────┘                     └────────┘
                       │ worker claims
                 ┌─────▼──────┐  invalid inputs     ┌────────┐
                 │ validating │────────────────────▶│ failed │
                 └─────┬──────┘                     └────────┘
                       │ inputs ready
                 ┌─────▼──────┐  provider rejects / ┌────────┐
                 │  running   │  hard error         │ failed │
                 └─────┬──────┘────────────────────▶└────────┘
                       │ submitted to async provider
                 ┌─────▼────────────┐  timeout / provider failure
                 │ provider_waiting │──────────────────▶ failed
                 └─────┬────────────┘
                       │ result available
                 ┌─────▼──────┐  result invalid     ┌────────┐
                 │ processing │────────────────────▶│ failed │
                 └─────┬──────┘                     └────────┘
                       │ stored + derivatives ready
                 ┌─────▼──────┐
                 │ succeeded  │
                 └────────────┘

   queued/validating/running/provider_waiting/processing
        ── user cancels ──▶ cancelled   (provider cancel attempted where supported;
                                          late results are discarded)
        ── deadline passes / result never retrieved ──▶ expired
```

| State | Meaning | Terminal? |
|---|---|---|
| `queued` | Persisted, waiting for a worker / per-credential slot | no |
| `validating` | Ownership, capability, input readiness re-checked in worker | no |
| `running` | Preparing inputs / synchronous provider call in flight | no |
| `provider_waiting` | Submitted to async provider; polling or awaiting webhook | no |
| `processing` | Result downloaded; validating, storing, making derivatives | no |
| `succeeded` | Result(s) stored and visible in Gallery | yes |
| `failed` | Terminal error with normalised `error_code` (§8) | yes |
| `cancelled` | User cancelled; provider cancellation attempted where supported (Replicate supports cancel; FASHN cancel is UNVERIFIED — treat as abandon + discard late result) | yes |
| `expired` | Job exceeded its deadline, or provider result window lapsed before retrieval | yes |

Rules:

- Transitions are guarded in one place (domain service); illegal transitions are
  rejected and logged. Every transition writes `job_events` (audit trail) with actor
  (`user | worker | webhook | system`), timestamp, and sanitised detail.
- `attempt_count` increments per provider submission. Automatic retry only for
  transient classes (§8.2), with exponential backoff + jitter, capped attempts, and
  **never** after a provider may have charged for a completed generation unless the
  provider confirms failure was free (e.g. FASHN failed predictions are not charged).
- Idempotency: job creation requires an `Idempotency-Key` header scoped to the user;
  replaying the same key + same payload returns the original job. Provider submission
  records `provider_job_id` before polling so a worker crash resumes polling instead
  of resubmitting (and double-charging the user's key).
- Deadlines: each job has `deadline_at` (PROPOSED default 30 min, provider-tuned).
  A reaper moves overdue non-terminal jobs to `expired` and releases queue slots.
- Webhook vs polling: **polling is the baseline for every async provider** (works
  behind any deployment topology); webhooks, where supported (FASHN, Replicate), are
  an accelerator that must be idempotent and signature/secret-checked where the
  provider supports it, with polling as reconciliation. Webhook payloads are never
  trusted for result bytes — the worker re-fetches status/result from the provider.

---

## 6. Cross-cutting architecture

### 6.1 Authentication (PROPOSED)

- **Primary:** email + password accounts owned by the backend, with short-lived JWT
  access tokens (PROPOSED 15 min) + rotating refresh tokens (PROPOSED 30 days,
  reuse-detection, revocable per device). Passwords hashed with Argon2id.
- **Social sign-in:** Sign in with Google and Sign in with Apple as additional
  identity providers linked to the same user record (Apple required by App Store
  rules if other social logins are offered on iOS; Android-first makes this a
  Step 4/web concern, but the identity model supports it from day one).
- **Alternatives considered:** (a) fully managed auth (e.g. Firebase Auth / Supabase
  Auth / Auth0) — faster start, vendor lock-in, BYOK vault still needs our backend;
  (b) session cookies only — natural for web, awkward for native Android;
  (c) passwordless email links — good UX, deliverability dependency.
  Recommendation: backend-owned accounts + JWT/refresh, because credential custody
  and user isolation are core product promises and must not depend on a third-party
  auth tenant's data model. Final choice is an open question for approval
  (see [DECISION_LOG.md](DECISION_LOG.md)).
- Web client differences (httpOnly cookie holding the refresh token, CSRF defence)
  are specified in [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md); the API contract is
  the same.

### 6.2 Credential vault (BYOK) — envelope encryption

```
user API key ──▶ API (TLS) ──▶ encrypt with per-credential data key (DEK)
                               DEK wrapped by key-encryption key (KEK)
                               in KMS / secret manager (never in DB or code)
DB stores: ciphertext, wrapped DEK, kek_id, algorithm, last4, fingerprint
Worker: unwrap DEK in memory ──▶ decrypt ──▶ call provider ──▶ zeroise buffers
```

- Plaintext keys exist only in API/worker memory for the duration of one operation.
  Never in the database, logs, crash reports, analytics, error messages, or client
  responses. API responses expose only `last4`, status, and metadata.
- Per-user isolation: a credential row is bound to `user_id`; every read path checks
  ownership before decryption is even requested. KEK access is restricted to the
  worker/API service identity; key rotation re-wraps DEKs without touching user data.
- Alternatives: (a) single application-level encryption key in env/secret manager —
  simpler, weaker blast radius; (b) client-side-only key storage (key never leaves
  phone) — breaks web parity, background jobs, and webhook handling, and puts keys
  in a less controlled environment; rejected. Envelope encryption with a managed
  KMS is PROPOSED; exact KMS depends on hosting choice (open question).
- Full threat model: [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).

### 6.3 Authorisation and user isolation

- Every domain row carries `user_id` (directly or via parent). Every query is
  user-scoped; object IDs are UUIDs (unguessable) **and** ownership-checked —
  UUIDs are not an authorisation mechanism.
- Signed storage URLs are issued only after ownership checks, are short-lived
  (PROPOSED ≤ 15 min), and are scoped to one object + one operation.
- Admin/support access: no standing access to user images or credentials in v1;
  any future admin tooling needs its own audited design (open question).
- Human reference images are private user assets: no public URLs, no sharing links
  in v1, EXIF/GPS stripped on ingest.

### 6.4 Rate limiting and abuse prevention (PROPOSED defaults)

| Surface | Limit | Notes |
|---|---|---|
| Auth endpoints | strict per-IP + per-account, lockout/backoff | credential-stuffing defence |
| Upload session creation | per-user concurrent + daily bytes quota | storage-cost abuse |
| Job creation | per-user concurrent jobs (PROPOSED 3) + per-credential provider concurrency (FASHN: 6/org) | protects user's own provider quota and our workers |
| Provider test connection | per-user, e.g. 10/hour/credential | prevents key-validity oracle abuse |
| General API | per-user token bucket | Redis-backed |

Because generation spends the **user's** provider credits, cost estimation is shown
before generation and the actual usage is recorded after (see
[DATABASE_DESIGN.md](DATABASE_DESIGN.md) `usage_records`). Estimates are labelled
estimates — compute-billed providers (Replicate) cannot be priced exactly in advance.

### 6.5 Logging, monitoring, tracing

- Structured JSON logs with `request_id`, `user_id` (internal UUID only), `job_id`,
  `provider`, `error_code`. **Never** log: API keys, signed URLs, image bytes,
  prompts containing personal data at info level, or provider raw payloads with
  embedded base64 images.
- Distributed tracing (OpenTelemetry, PROPOSED) across API → queue → worker →
  provider call, with provider latency and outcome as span attributes.
- Metrics/alerts: job success rate by provider/model, queue depth + oldest job age,
  per-credential concurrency saturation, provider error classes, result-ingestion
  failures (critical: expiring provider outputs), storage growth, auth failures.
- Health endpoints: liveness vs readiness (DB/Redis/storage connectivity) for the
  orchestrator; provider health is per-credential and never gates API readiness.

---

## 7. Stack validation and alternatives (PROPOSED stack)

| Layer | Proposed | Why it fits | Alternatives considered |
|---|---|---|---|
| Backend language/framework | Python + FastAPI | Async I/O suits many concurrent provider calls/polling; Pydantic validation; automatic OpenAPI; strong image-processing ecosystem | Node/NestJS (shares TS with web; weaker image libs), Go (great concurrency; slower feature velocity for this team size), Django (batteries included; heavier, sync-first) |
| Database | PostgreSQL | Relational integrity for ownership/FKs, JSONB for provider params, mature migrations | MySQL (fine, fewer features), MongoDB (weak fit for ownership/relational jobs) |
| Queue/cache | Redis + background workers (e.g. ARQ/Celery/RQ — pick in Step 2/3) | Job queue, rate limiting, per-credential semaphores, cache in one component | SQS/Cloud Tasks (managed, cloud lock-in), RabbitMQ (more ops), DB-only queue (viable at small scale; polling load) |
| Object storage | S3-compatible (AWS S3 / Cloudflare R2 / MinIO for dev) | Presigned URLs, lifecycle rules, cheap image storage, vendor portability | Local disk (does not scale, backup risk), provider CDN as storage (outputs expire — rejected) |
| API style | REST + OpenAPI, versioned `/v1` | Simple for Android + web, cacheable reads, generated clients | GraphQL (flexible; upload/job semantics still REST-like; more client complexity) |
| Android | Kotlin + Jetpack Compose, Clean Architecture + MVVM | CONFIRMED | — |
| Web | Next.js + TypeScript | CONFIRMED (future) | — |

Stack status: Android/Web/BYOK/modularity are CONFIRMED. The backend rows are
PROPOSED and validated above as fit-for-purpose; hosting provider, worker framework,
and KMS choice remain open questions (§10). Nothing in the client contracts depends
on these choices, so they can change before Step 3 without redesign.

---

## 8. Error taxonomy

One normalised error model across API, jobs, and clients. Provider errors are mapped
into it by adapters; raw provider messages are stored sanitised for support but never
shown verbatim if they could contain keys or URLs.

| `error_code` | Class | Retryable | User-facing meaning |
|---|---|---|---|
| `validation_failed` | client input | no | Fix the highlighted input |
| `unauthenticated` / `forbidden` | auth | no | Sign in again / not your resource |
| `not_found` | client | no | Item deleted or never existed |
| `quota_exceeded` | limits | no | Storage/job quota reached |
| `credential_missing` / `credential_invalid` | BYOK | no | Add / re-enter provider key |
| `credential_disabled` | BYOK | no | Enable the provider |
| `provider_insufficient_credit` | BYOK | no | Top up provider balance (e.g. FASHN `OutOfCredits`) |
| `capability_unsupported` | routing | no | This model can't do this task/category |
| `input_rejected_by_provider` | provider | no | e.g. no pose detected, moderation rejection |
| `provider_rate_limited` | transient | yes, backoff | Provider busy; job requeued |
| `provider_unavailable` | transient | yes, backoff | Provider 5xx / network |
| `provider_timeout` | transient | limited | Deadline handling per §5 |
| `result_ingestion_failed` | internal | yes, urgent | Downloading/storing result failed; retry before provider URL expires |
| `internal_error` | internal | maybe | Generic; support reference = `request_id`/`job_id` |

API error envelope and HTTP mapping: [API_SPECIFICATION.md](API_SPECIFICATION.md).

### 8.1 Retry policy (PROPOSED)

- Transient provider/network errors: exponential backoff (base 5 s, factor 2,
  jitter), max 3 submission attempts, respecting provider `Retry-After` where given.
- Rate-limit/concurrency errors: requeue without consuming an attempt, with
  per-credential delay.
- No retry for validation, auth, credit, capability, or moderation rejections.
- Result ingestion: aggressive short-interval retries (provider output expiry is the
  hard deadline — 1 hour Replicate, 3 days FASHN CDN, 60 min FASHN base64).

---

## 9. Scalability, backup, environments, delivery

### 9.1 Scalability path

1. **v1:** stateless API instances behind a load balancer; worker pool scaled by
   queue depth; PostgreSQL single primary + automated backups; Redis single node
   (managed HA when revenue justifies); object storage scales independently.
2. **Growth levers, in order:** more workers (generation is I/O-bound waiting on
   providers), read replicas for gallery/home reads, CDN in front of signed
   derivative downloads (private, signed), partition/archive old `job_events`.
3. **Hard ceilings to respect:** per-credential provider concurrency (FASHN 6/org)
   is a product constraint, not ours to scale past; queue UX must communicate
   waiting honestly instead of promising parallelism the provider won't allow.
4. No client-visible change is required for any of these steps; the modular monolith
   splits only along §3.2 boundaries if ever needed.

### 9.2 Backup and recovery (PROPOSED)

- PostgreSQL: automated daily backups + point-in-time recovery (WAL archiving),
  retention PROPOSED 30 days; restore drill before launch and quarterly.
- Object storage: versioning on originals/results buckets; lifecycle rules in
  [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md); cross-region replication is a
  post-launch cost decision.
- Secrets/KEK: KMS-managed with its own backup/rotation policy; loss of KEK =
  loss of all stored credentials (users re-enter keys) — document this honestly in
  the runbook; user images/jobs are unaffected.
- Redis: treated as reconstructible (queue jobs are also persisted in PostgreSQL;
  on Redis loss, non-terminal jobs are re-enqueued from DB state).
- RPO/RTO targets are an open question for the owner (cost vs risk).

### 9.3 Environments and CI/CD outline (PROPOSED)

| Environment | Purpose | Data |
|---|---|---|
| local | Developer machines; MinIO + local Postgres/Redis via containers | synthetic only |
| staging | Pre-release; provider sandbox/test keys where available | test accounts only |
| production | Live users | real user data |

- CI: lint, type-check, unit tests, contract tests against OpenAPI, DB migration
  check, dependency/license scan, secret scanning on every change.
- CD: build immutable images → deploy staging → smoke tests (auth, upload, job
  lifecycle with a fake provider adapter) → manual approval → production rolling
  deploy; workers drain in-flight jobs before shutdown.
- A **fake provider adapter** (deterministic, no network) is a first-class test
  double for CI and staging; it must never be selectable by real users in production.
- Android release train and web deployment are specified in their architecture docs.

---

## 10. Open questions (need owner decision)

1. Hosting/cloud provider (drives KMS, storage, queue choices and cost).
2. Auth: backend-owned accounts (recommended) vs managed auth provider; social
   sign-in in v1 or later?
3. Account model: individual users only in v1, or teams/workspaces later? (Schema
   assumes individual; see [DATABASE_DESIGN.md](DATABASE_DESIGN.md).)
4. Free tier / monetisation: does the platform charge, or is it BYOK-only with no
   platform fee? Affects quotas and abuse controls.
5. Data-retention defaults for results/originals and account deletion grace period.
6. Push notifications for job completion in v1 (FCM) or polling-only?
7. RPO/RTO targets and backup budget.
8. Which provider/model is the default recommendation at launch, given FASHN's
   lifecycle mix (Stable-but-legacy v1.6, Preview Try-On Max, Experimental Agent)?

Decisions, once made, are recorded in [DECISION_LOG.md](DECISION_LOG.md).
