# DigitalRoom — Backend Architecture

**Product:** DigitalRoom — AI Digital Marketing Operating System
**Version:** Blueprint V2 · **Date:** 2026-12-19 · **Status:** Step 1 documentation only (no implementation authorised by this file)
**Name note:** "DigitalRoom" is user-confirmed (2026-12-19), overriding any template-spec "name not selected" text. Branding stays configurable — see [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md).

**CONFIRMED vs PROPOSED.** CONFIRMED = user/brief decision; PROPOSED = this blueprint's recommendation, revisable at the implementing step with the change recorded in [DECISION_LOG.md](DECISION_LOG.md); UNVERIFIED = third-party capability not confirmed from official sources, never to be built upon as a promise.

Sibling documents: [README.md](README.md) · [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) · [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md) · [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md) · [MARKETING_AUTOMATION_ARCHITECTURE.md](MARKETING_AUTOMATION_ARCHITECTURE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) · [DECISION_LOG.md](DECISION_LOG.md)

---

## 1. Confirmed foundations

| # | Decision | Status |
|---|---|---|
| C1 | FastAPI backend, shared by Android (first) and Next.js web (Step 5); REST with OpenAPI as the client contract. | CONFIRMED |
| C2 | PostgreSQL + Alembic migrations; Redis + background workers; S3-compatible object storage. | CONFIRMED |
| C3 | Modular monolith with extractable boundaries; no premature microservices. | CONFIRMED |
| C4 | BYOK AI providers (FASHN, Gemini, OpenAI, Replicate) + OAuth integrations; encrypted credentials/tokens never exposed to any frontend. | CONFIRMED |
| C5 | Workspaces + multiple brands + RBAC + brand-level permissions; strict brand isolation. | CONFIRMED |
| C6 | Publishing manual / approval-based / configurable automatic under explicit permission; UTC storage + IANA timezone; idempotency; attempt history; success only on confirmed external post ID. | CONFIRMED |
| C7 | 15 modules (Dashboard, Content, Writing Rules, Image, Fashion, WordPress, Social, Calendar, SEO, Campaigns, Analytics, Research, Brands, Automation, Assets) + shared Provider Manager/prompt library/notifications/collaboration/approvals. Social: Instagram, Facebook, LinkedIn, Pinterest, TikTok, YouTube, X, Threads. | CONFIRMED |
| C8 | Fashion virtual try-on preserved, separate from general image/object editing. | CONFIRMED |
| C9 | V1 backend prototype absorbed/migrated in Step 2/3. | CONFIRMED |

Everything else is PROPOSED unless marked UNVERIFIED.

## 2. Internal module structure (PROPOSED)

One deployable codebase, internally partitioned by module. Each module is a Python package with a strict internal layering; cross-module calls go through published service interfaces only.

```
backend/
  app/
    main.py                  app factory, middleware, router mounting
    core/                    shared kernel (deliberately small)
      config.py              settings from environment (typed, validated)
      db.py                  engine/session, transaction helpers
      security.py            password hashing, JWT, token rotation,
                             credential cipher interface
      errors.py              error envelope, typed ApiError codes
      tenancy.py             request context: user/workspace/brand,
                             permission checks
      audit.py               append-only audit writer
      events.py              in-process domain-event dispatch (+ outbox)
      jobs.py                job framework: enqueue, claim, lease, retry
      storage.py             S3-compatible storage interface
      ratelimit.py           shared-store rate limiting
      observability.py       structured logging, metrics, tracing hooks
    modules/
      identity/              users, auth, sessions, invites
      workspaces/            workspaces, memberships, RBAC
      brands/                13 Brand Manager, brand kits, brand grants
      dashboard/             01 read-model queries only
      content/               02 content items, versions, variants
      writing_rules/         03 rule sets + evaluation engine
      image_studio/          04 image generation/editing records
      fashion/               05 human models, garments, try-on (ex-V1)
      wordpress/             06 sites, sync, mappings
      social/                07 accounts, mappings, quotas
      calendar/              08 entries, recurrence, due queries
      seo/                   09 projects, audits, Search Console sync
      campaigns/             10 campaigns, goals, membership
      analytics/             11 metric snapshots, reports
      research/              12 projects, sources, briefs
      automation/            14 workflow definitions, runs, steps
      assets/                15 asset metadata, renditions, tags
      providers/             AI Provider Manager, catalogue, BYOK vault
      ai_orchestration/      generation job lifecycle, provider routing
      publishing/            publishing engine, attempts, policy
      scheduler/             due-work claiming and dispatch
      prompts/               prompt library
      notifications/         inbox, dispatch, preferences
      approvals/             approval requests/decisions, comments
    connectors/
      ai/                    fashn, gemini, openai, replicate adapters
      wordpress/             self-hosted REST adapter (+ .com later)
      social/                instagram, facebook, linkedin, pinterest,
                             tiktok, youtube, x, threads adapters
      google/                Search Console (+ YouTube if shared auth)
    workers/                 worker entrypoints per queue class
    api/                     versioned routers (/v1/...), schemas
  alembic/                   migrations (see §11)
  tests/                     unit, integration, contract, connector fakes
```

Per-module internal layers (PROPOSED): `models.py` (SQLAlchemy, module-owned tables), `schemas.py` (Pydantic API contracts), `service.py` (business logic + state transitions, transaction boundary), `repository.py` (queries; the only place module tables are queried), `router.py` (thin HTTP layer: auth context, validation, service call, response shaping), `events.py` (domain events published/consumed), `jobs.py` (background handlers). Not every module needs every file on day one; the layering rule matters, not file count.

## 3. Dependency rules (PROPOSED, enforced in review + architecture tests)

1. **Routers → services → repositories.** Routers never query ORM models; services never build HTTP responses; repositories never enforce business policy.
2. **Modules call modules via service interfaces** (importing another module's `service` public functions or a defined interface), never via its `models`/`repository`. Shared read models (Dashboard, Analytics) use query services published by owning modules.
3. **Connectors depend on core + their own mapping tables only.** Adapters translate between internal contracts and external APIs; they contain no publishing policy, approval logic, or permission decisions. The publishing engine decides; adapters execute and report.
4. **`core/` depends on nothing in `modules/` or `connectors/`.** If core needs module behaviour, the dependency is inverted (event or registered handler).
5. **Domain events for side effects:** content approved → calendar/publishing notified; publish confirmed → analytics linkage + notification; credential expiring → notification. Events are dispatched in-process after commit, with a transactional outbox for anything that must not be lost (job enqueue, notifications) — PROPOSED outbox pattern, see §6.
6. **Tenancy is not optional:** every service function taking tenant data receives an explicit context (user, workspace, brand) and every repository query filters by it. A query without workspace/brand scoping on tenant tables is a defect, caught by tests (§12) — this generalises V1's "every row has `user_id`, every query filters on it" rule to workspace/brand.
7. **No provider/platform specifics leak upward:** provider model IDs, platform media constraints, and quota numbers live in catalogue/connector capability declarations; content/calendar/publishing tables store internal references + external IDs in mapping tables only.
8. Circular imports between modules are treated as a boundary design error to fix, not to work around with lazy imports.

## 4. Process topology (PROPOSED)

Same codebase/image, different entrypoints. API processes never execute long jobs; workers never serve HTTP.

| Process | Role | Scaling |
|---|---|---|
| `api` | FastAPI HTTP (uvicorn/gunicorn-class server), stateless | Horizontal replicas behind edge; CPU/request bound |
| `worker-generation` | AI generation jobs (text/image/fashion), provider polling | Concurrency limited per credential/provider quota; scale by queue age |
| `worker-media` | Renditions, thumbnails, format conversion, video prep | CPU bound; scale independently of generation |
| `worker-publishing` | WordPress/social publish attempts, read-back reconciliation | Latency-sensitive at due times; reserved capacity so generation backlogs cannot delay publishes |
| `worker-automation` | Workflow runs/steps, trigger evaluation | Scale by run backlog; step leases prevent double execution |
| `worker-analytics` | Platform/Search Console sync, report generation, exports | Batch-tolerant; off-peak friendly |
| `worker-maintenance` | Token refresh, connection health checks, quota snapshots, retention/purge, notification dispatch (or split out), dead-letter handling | Low concurrency, high reliability |
| `scheduler` | Claims due calendar entries/timers/refresh tasks from PostgreSQL, enqueues jobs | 1 active + standby, or multiple with DB row-claim locking; lag metric alerted |

Local dev may collapse workers into fewer processes (V1 ran an in-process worker); production topology above is the target from Step 2 foundation onward, even at one replica each. Process supervision, graceful shutdown (finish/lease-release in-flight jobs), and health endpoints per process are required, not optional polish.

## 5. Queue design on Redis (PROPOSED)

- **Library choice:** a Python Redis queue library (arq / Celery / RQ class) is a Step 2 decision vetted in [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md) for: async support matching FastAPI, delayed/scheduled jobs, retries with backoff, job uniqueness, and operational visibility. The architecture below is library-agnostic on purpose; business code enqueues through `core/jobs.py`, never library APIs directly, so the choice stays replaceable.
- **Queues by class** (generation, media, publishing, automation, analytics, maintenance, notifications) with per-queue concurrency and priority lanes (PROPOSED: publishing due-now > interactive generation > batch analytics). Priority must not starve batch work indefinitely — aging or reserved slots.
- **Payloads are references, not data:** job payload = job ID + minimal routing metadata. All state lives in PostgreSQL; a worker loads fresh state on claim, so payload staleness and Redis loss are survivable (§6).
- **Fairness:** per-workspace in-flight caps per queue class so one workspace's bulk generation cannot monopolise workers; provider-per-credential concurrency caps (research: e.g. FASHN organisation concurrency) enforced at claim time.
- **Redis roles:** queues, ephemeral cache (catalogue, quota snapshots, rate-limit counters), distributed locks/leases where DB locking is impractical. Redis persistence (AOF) enabled, but correctness never depends on it: PostgreSQL job/calendar state can rebuild queues.
- **Backpressure:** queue depth/age metrics + admission responses — when generation backlog exceeds a threshold, job creation still succeeds (durable) but the API returns queue position/ETA honesty rather than pretending immediacy; hard caps per workspace prevent unbounded backlog abuse.

## 6. Job lifecycle, crash recovery, idempotency (PROPOSED)

Canonical job states (generalising V1's generation lifecycle):

```
queued → claimed/validating → running → provider_waiting (async externals)
       → processing → succeeded | failed | cancelled | expired
       (+ blocked: waiting on approval/quota/connection, with reason)
```

- **Durable record first:** job row committed in PostgreSQL before enqueue (transactional outbox: state change + outbox row in one transaction; relay enqueues to Redis; relay crash → re-enqueue, consumers deduplicate). No job exists only in Redis.
- **Claiming with leases:** worker claims by atomic state transition + lease expiry + heartbeat for long jobs. Lease expiry → job becomes reclaimable; the previous worker's late completion is rejected by a fencing token/attempt check so two workers cannot both finalise one job.
- **External ID before polling:** provider/platform job or container IDs are persisted immediately on submission (V1 behaviour, preserved). Restart resumes polling/reconciliation; resubmission happens only when the external state is proven absent/failed — never on ambiguity (double charge / double post).
- **Ambiguous publish reconciliation:** timeout after submit → attempt marked `unknown`; reconciler reads back (external ID lookup/search per connector capability) before any retry. Retry policy per error class: transient (5xx, network, rate-limit with `Retry-After`) → exponential backoff + jitter, bounded attempts; permanent (validation, permission, revoked token, quota exhausted for the window) → terminal/blocked with user-visible reason, no retry loop.
- **Idempotency:** client `Idempotency-Key` on create/generate/publish/schedule endpoints, stored with request fingerprint + response reference, scoped to workspace+user, retained ≥24 h (PROPOSED). Internal job execution is idempotent by job ID + attempt fencing. Connector submissions carry platform idempotency keys where supported (UNVERIFIED per platform — check in Step 4; absence is handled by reconciliation, not hope).
- **Cancellation:** queued jobs cancel immediately; running jobs cancel cooperatively where the provider supports it (research: Replicate cancel is real; FASHN has no verified cancel — local cancel + discard late result; sync Gemini/OpenAI calls cannot be cancelled mid-call). UI copy reflects these truths per provider.
- **Attempt history:** every attempt row records worker, start/finish, external IDs, error code/message (sanitised), and cost/quota effects. Publishing and generation attempts are product-visible history, not just logs.
- **Dead letter:** jobs exhausting retries land in a dead-letter state with alerting and a manual replay path (admin/ops, audited); replay reuses idempotency protections.

## 7. Connector framework (PROPOSED)

One adapter contract per family; capabilities declared, not assumed. Detail: [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md), [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md), [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md), [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md).

**Common adapter obligations:** typed request/response contracts; capability declaration (media types/limits, native scheduling?, drafts?, analytics?, quota model, idempotency support, read-back support); error mapping to a shared taxonomy (`auth_expired`, `permission_denied`, `quota_exceeded`, `validation`, `transient`, `unknown_outcome`, …) with platform detail preserved for support; timeouts and bounded retries at the engine layer (adapters do not retry internally except safe idempotent reads); request/response logging with secret redaction; contract tests against recorded fixtures + sandbox/test accounts where platforms provide them.

- **AI adapters (FASHN, Gemini, OpenAI, Replicate):** catalogue-driven model registry (capability, lifecycle label — stable/preview/experimental/legacy, input constraints, cost-estimate basis). V1 adapters are the seed: FASHN `POST /v1/run` + status poll, Gemini `generateContent` inline-image editing, OpenAI image edits, Replicate predictions + poll/cancel. Connection-test policy per provider (verified zero-cost probe where one exists; otherwise save as `unverified` and prove on first generation — V1 policy preserved). Outputs downloaded immediately to our storage (provider URLs expire). Per-model licence vetting gates availability (Replicate `prunaai/p-image-try-on` licence UNVERIFIED/blocking; IDM-VTON excluded commercially; FASHN preview/experimental lifecycle risk labelled).
- **WordPress adapter:** self-hosted core REST + Application Passwords over HTTPS, dedicated Author/Editor user; preflight (index discovery, `users/me?context=edit` capability check); Gutenberg block markup via `content.raw` round-trip, never `rendered`; media upload then post create/update; DigitalRoom-side scheduling by default (WP `future` + WP-Cron is unreliable without verification/recovery); self-imposed per-site politeness rate limits; SEO-plugin meta UNVERIFIED per plugin/version (detect-or-companion strategy). WordPress.com/Jetpack OAuth connector is a separate later adapter.
- **Social adapters (8 platforms):** OAuth token models differ per platform (Meta system-user/Page/Threads long-lived tokens; LinkedIn 60-day without self-serve refresh; Pinterest continuous refresh; TikTok/X short access + refresh; Google verification-gated) — vault stores type/scopes/expiry/refreshability and maintenance workers refresh or prompt re-consent ahead of expiry. Publishing shapes differ (Meta media containers created just-in-time, ~24 h expiry; resumable uploads; YouTube `publishAt`; TikTok audit-mandated consent UX) — adapters expose these as capabilities/steps to the publishing engine, which owns scheduling, quota self-enforcement, approval/policy checks, and confirmed-ID success. App-review/vetting gates (Meta Advanced Access, LinkedIn Page vetting, TikTok Direct Post audit, Pinterest Standard review, Google OAuth verification, X pay-per-use) are roadmap items in [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md), not code surprises.
- **Research/SEO fetchers:** allow-listed outbound fetching with SSRF protections (no private IP ranges, redirect validation, size/time caps), robots/terms respect, and source attribution stored with briefs. Arbitrary URL fetching by user input is a security feature to design, not a utility to add casually.

## 8. Credential vault usage (PROPOSED; policy in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md))

- **Storage:** envelope encryption — per-credential data key encrypted by a master key from KMS/secret manager (production) with key version recorded per row for rotation. V1 used a single Fernet master key from environment; V2 generalises to versioned keys + rotation procedure. Stored: ciphertext, key version, masked metadata (last4/fingerprint for API keys; account identity/scopes/expiry for OAuth), status, owning workspace/brand, created/rotated timestamps. Never plaintext, never in logs, never in API responses.
- **Access path:** only worker/service code paths that need a credential decrypt it, in memory, at call time, scoped to the owning brand's job. No general "get credential" service for routers; credential management endpoints are write/test/enable/disable/delete + masked metadata reads.
- **Rotation/revocation:** user replace-key flow (new secret, re-probe, atomic swap, old ciphertext deleted); master-key rotation re-encrypts data keys without touching user secrets; disconnect deletes ciphertext and blocks dependent schedules with reason. Master-key loss = forced re-connect for all stored credentials (documented, rehearsed communication) — key custody/backup is a launch gate.
- **Audit:** connect, replace, test, enable/disable, delete, and every automatic-publishing use are audit-logged (who/what/brand/when, never the secret).

## 9. Rate limiting and abuse controls (PROPOSED)

- Edge + API: per-IP and per-user/workspace token buckets in Redis (V1's in-memory per-IP limiter is dev-grade and replaced), stricter buckets for auth endpoints, credential submission, generation creation, and publish actions. `429` responses carry `Retry-After` and machine-readable codes; clients back off accordingly.
- Outbound politeness: per-connection concurrency/rate caps toward WordPress sites and platforms, honouring platform `Retry-After`/quota headers; quota snapshots surfaced to UI before exhaustion.
- Resource quotas per workspace/brand: storage bytes, asset count, generation jobs/day, scheduled items, automation runs — plan-dependent values are product decisions; the enforcement mechanism (check at creation, honest error, usage visibility) is architectural.
- Upload controls: type/size validation (V1: JPEG/PNG/WebP, 30 MB, Pillow validation, EXIF stripping — extended per media type in Step 4 for video), decompression-bomb guards, malware-scan hook (PROPOSED), signed-URL issuance only after authorisation checks.

## 10. Observability (PROPOSED)

- Structured JSON logs (request/job IDs, workspace/brand IDs, module, outcome, duration; allow-listed fields, secret redaction at the logger), metrics (API RED by route group; queue depth/age; job outcomes by provider/platform/error code; scheduler lag; publish success/failure; token-expiry horizon), tracing with context propagated API → outbox → worker → external call.
- Error tracking (Sentry-class, PII-scrubbed) for unhandled exceptions in API and workers; alerting on publish failure rate, scheduler lag, dead-letter growth, queue age, and connection-expiry waves — thresholds tuned in Step 5, plumbing present from Step 2.
- Audit log as product data (see [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §10): permission/credential/approval/publishing-mode/automation changes and publish outcomes, append-only, queryable per workspace/brand.
- Health/readiness endpoints distinguishing liveness from dependency readiness (PostgreSQL, Redis, storage); worker heartbeat/last-claim visibility for ops.

## 11. Configuration, secrets, and migrations

- **Config (PROPOSED):** typed settings from environment variables, validated at startup (fail fast on missing/invalid), no secrets in code or repo, `.env` for local dev only. Feature flags (DB/config-backed, per workspace) gate module exposure. Provider/platform app credentials (OAuth client IDs/secrets for DigitalRoom's own platform apps) are server secrets in the secret manager, distinct from user BYOK/OAuth tokens in the vault.
- **Alembic (CONFIRMED tool; PROPOSED discipline):** every schema change is a reviewed migration; baseline migration generated from V1 models at Step 2 start, existing prototype DBs stamped (no production data exists yet — if that changes, a data-migration plan is added before Step 2). Migrations are backward-compatible within a deploy (expand → migrate → contract) so API/worker replicas can roll without downtime; destructive changes require a two-release plan. Migration runs are a deploy step with backup-before-migrate in production; autogenerate output is always hand-reviewed (indexes, constraints, defaults, data backfills).
- **Database design** (tenancy columns, indexes, partitioning/retention for analytics/audit/attempts): [DATABASE_DESIGN.md](DATABASE_DESIGN.md). PostgreSQL is the supported database; SQLite (V1 dev default) is PROPOSED to be dropped after Step 2 to avoid dialect drift, or confined to unit tests with explicit caveats.

## 12. Testing strategy hooks (PROPOSED; detail in [TESTING_STRATEGY.md](TESTING_STRATEGY.md))

- **Unit:** service/state-machine tests (approval invalidation, publishing policy, quota checks, writing-rules evaluation, timezone/DST scheduling), permission-matrix tests (every role × action × brand grant), error-mapping tests per connector.
- **Integration:** real PostgreSQL + Redis (test containers or CI services) for tenancy isolation (cross-workspace/brand access must 404/403, never leak), job lifecycle incl. crash/lease-expiry simulation, outbox relay, scheduler claiming under concurrency, Alembic upgrade/downgrade on a seeded database.
- **Connector contract:** mocked transports shaped from researched docs (V1 pattern: `httpx.MockTransport`, 13 tests) + recorded fixtures; sandbox/test-account smoke tests where platforms allow; live-key verification is an explicit Step 3/4 checklist item per provider/platform (V1 adapters were never verified against live accounts — that debt is named, not hidden).
- **API contract:** OpenAPI snapshot/diff in CI; generated Android/web clients must compile against the new contract; idempotency and error-envelope behaviour tested at HTTP level.
- **Load/soak (Step 5):** queue fairness under bulk generation, scheduler minute-boundary burst, publish-due storm, analytics sync volume — against [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) budgets.

## 13. Deployment and scaling (PROPOSED)

- One container image, multiple entrypoints (§4); deploys roll API then workers (or workers then API where contract requires — decided per change, default backward-compatible). Database migrations run before new code that requires them, per expand/contract discipline.
- Stateless API replicas behind the edge (TLS, request IDs, rate limiting); workers scale by queue age; scheduler single-active/standby or DB-claimed multi-replica. Managed PostgreSQL (backups + PITR), managed Redis, S3-compatible storage with versioning; CDN for public renditions, signed URLs for private media.
- Scaling order: vertical → API replicas → worker pool splits by class → read replica for analytics/dashboard → extract workflow/analytics/media only on measured need (boundaries in §2–§3 make this possible without a rewrite). No microservices, service mesh, or event-streaming platform in Steps 2–5.
- Environments: local / staging / production with synthetic or test-account data outside production; staging rehearses migrations, restores, and connector sandboxes. Backup/DR and failure-mode behaviour: [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §§12, 15.

## 14. V1 backend absorption (honest status)

Inspected 2026-12-19 (`../backend`): FastAPI `/v1` monolith in flat modules (`main.py` ~784 lines with routes/schemas, `models.py`, `providers.py`, `worker.py`, `security.py`, `storage.py`, `images.py`, `catalogue.py`, `config.py`); SQLAlchemy models user-scoped (`user_id` on every owned row); PBKDF2-HMAC-SHA256 passwords (600k iterations), 15-min JWT access, rotating hashed refresh tokens, Fernet credential encryption (ciphertext + last4 + fingerprint), HMAC signed media tokens; real BYOK adapters (FASHN run+poll, Gemini `generateContent`, OpenAI image edits, Replicate predictions+poll/cancel) with per-provider connection-test policy; in-process worker with persisted provider job IDs and immediate output download; local-or-S3 storage; Pillow validation/EXIF/thumbnails; per-IP in-memory rate limiting; SQLite + `create_all` defaults, **Alembic not yet set up**; dev-secrets file for local keys; 13 tests with mocked provider HTTP, **no live provider verification**.

Absorption plan (PROPOSED):

- **Step 2:** split flat modules into the §2 package structure (fashion/providers/ai_orchestration/assets/identity first); introduce workspace/brand tenancy + RBAC (migrate `user_id` ownership to workspace/brand with a default workspace+brand per user); Alembic baseline + PostgreSQL; Redis queues + worker processes replacing the in-process worker (job states/provider-ID behaviour preserved); vault generalisation (versioned envelope encryption, OAuth/WordPress credential types); Redis rate limiting; structured logging/metrics/audit plumbing; OpenAPI contract hardening for generated clients.
- **Step 3:** content/writing-rules/image modules built on the foundation; provider catalogue/registry extended from V1 `catalogue.py` lifecycle/cost labelling; live-key verification per AI provider; multi-reference generation inputs.
- **Step 4:** WordPress/social connectors, publishing engine, scheduler, calendar, SEO/analytics/research/campaigns — all new; no V1 equivalent to absorb.
- **Step 5:** automation workflow engine, production hardening (KMS-backed master keys, backup/restore rehearsal, alerting thresholds, load tests), platform app-review submissions.
- Dev secrets, test credentials, and prototype databases never migrate to staging/production. V1 limitations carried as named debt until their step: unverified live adapters, FASHN cancel absence, sync-provider cancel absence, single-reference inputs, cost estimates vs provider billing truth.

## 15. Open questions / proposed decisions needing confirmation

1. Queue library (arq/Celery/RQ class) — Step 2 decision against §5 criteria; architecture is deliberately library-agnostic.
2. Password hashing upgrade path (V1 PBKDF2-600k vs Argon2id) and JWT signing/key-rotation policy — PROPOSED Argon2id for new hashes with transparent rehash, decided in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
3. Outbox relay implementation (polling relay vs logical replication/CDC) — PROPOSED polling relay; CDC is over-engineering at this scale.
4. Hosting/KMS/secret-manager choices and region — Step 5 production decision; interfaces assume KMS-capable secret storage.
5. Workspace quota/plan model values (storage, jobs, schedules) — product decision; enforcement hooks built in Step 2.
6. Whether notification dispatch splits from maintenance workers at Step 4 (push volume) — PROPOSED split when approvals/publishing land.

## 16. API implementation conventions (PROPOSED; contract in [API_SPECIFICATION.md](API_SPECIFICATION.md))

- Versioned base path (`/v1`), resource-oriented routes, cursor pagination on every list, filtering/sorting parameters allow-listed per endpoint, and consistent timestamps (UTC ISO 8601) plus explicit timezone fields where scheduling intent matters.
- Error envelope `{error:{code,message,details?}}` carried from V1, with a stable machine-readable code catalogue; HTTP status semantics honest (401 unauthenticated, 403 permission, 404 for cross-tenant existence hiding where appropriate, 409 conflict/version, 422 validation, 429 rate/quota with `Retry-After`, 503 dependency unavailable).
- Request IDs generated at the edge/API and echoed in responses, logs, job records, and audit entries so a user-reported failure can be traced end to end.
- Long operations return the created job/publish resource with its state and polling URL semantics; no endpoint blocks on a provider/platform call except bounded connection probes and writing-rules evaluation.
- OpenAPI is generated from the implementation and snapshot-tested; breaking changes require a new API version or a deprecation window with client minimum-version enforcement (Android) / coordinated web deploy.
- Webhook receivers (provider/platform callbacks where verified) are separate, signature-verified, replay-protected endpoints that only record + enqueue reconciliation — never synchronous state finalisation without verification.

## 17. Data consistency and transaction rules (PROPOSED)

- One database transaction per service operation; state transitions that must agree (approval decision + content state, schedule creation + calendar entry, publish attempt + external ID recording, credential swap) commit atomically or not at all.
- Optimistic concurrency (version columns) on content, calendar entries, workflow definitions, and brand settings; stale writes return 409 with the current version so clients can offer conflict resolution instead of last-write-wins data loss.
- Outbox rows commit in the same transaction as the state change they announce (§6); relay delivery is at-least-once and consumers are idempotent — exactly-once is never assumed across Redis or external APIs.
- Object-storage writes follow write-bytes-then-commit-metadata (or metadata-pending → confirm) so the database never references missing bytes; orphaned objects from failed transactions are reaped by maintenance jobs.
- Soft-delete with retention windows for user content/brands/workspaces; hard purge is a maintenance workflow that also removes objects, credentials, and derived renditions, audited at each stage (policy in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)).
- Analytics/audit/attempt tables are append-only from application code; corrections are new rows, preserving the history users and support rely on.

## 18. Capacity and cost-awareness hooks (PROPOSED)

- Per-workspace usage ledger (generation jobs, provider cost estimates labelled as estimates, storage bytes, publish attempts, automation runs, API requests) updated by job completion paths — the same ledger powers quotas (§9), Dashboard warnings, and any future billing without re-instrumentation.
- Provider/platform quota headroom tracked per connection where the external API exposes it; where it does not, DigitalRoom self-counts attempts against researched limits and labels the figure as self-tracked.
- Expensive queries (analytics ranges, dashboard aggregation, calendar windows) are indexed, paginated, and time-bounded; report/export generation is always a background job with a downloadable artefact, never a long HTTP response.
- Storage lifecycle: originals and generated outputs retained per policy; renditions/thumbnails regenerable and lifecycle-expired; export artefacts short-lived signed downloads.

## 19. Operational runbook hooks (PROPOSED, Step 5 completion)

1. Dashboards/alerts: API error rate/latency, queue age by class, scheduler lag, publish failure rate by platform, dead-letter growth, token-expiry horizon, backup success, certificate expiry.
2. Incident playbooks: provider outage, platform API breaking change, Redis loss (rebuild queues from PostgreSQL), PostgreSQL failover/restore, master-key compromise/rotation, runaway automation (kill-switch + per-brand disable), abusive workspace (quota clamp + suspension path).
3. Deploy/rollback: migration compatibility check, worker drain procedure, feature-flag kill switches per module/connector, minimum-client-version lever for security fixes.
4. Support tooling: read-only admin views for job/publish attempt history, connection health, and audit trail per workspace — with its own RBAC and audit, never direct database access as the support path.
