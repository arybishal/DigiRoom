# DigitalRoom — Performance Strategy

- **Product:** DigitalRoom — AI Digital Marketing Operating System (expansion of AI Virtual Try-On Studio)
- **Blueprint:** V2 · **Date:** 2026-12-19 · **Status:** Step 1 (S1) documentation only — no implementation authorised by this document
- **Roadmap context:** S1 Blueprint → S2 Foundation → S3 AI Creative/Content → S4 Marketing Ops → S5 Web/Automation/Production (see [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md))
- **Related:** [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [RISK_REGISTER.md](RISK_REGISTER.md)
- **Research basis:** `../research/` (wordpress-searchconsole, meta-platforms, social-platforms-2, fashn-replicate, gemini-openai), official sources accessed 2026-12-19. Provider limits below are research-verified unless marked UNVERIFIED.

> **All budgets in §2 are PROPOSED targets, not measured results.** Nothing in this document is a benchmark. Targets must be validated on the budget device profile (§3) and staging infrastructure at the step noted, then tightened or relaxed with evidence.

---

## 1. Confirmed vs proposed

### 1.1 CONFIRMED (product/architecture decisions carried into V2)

- Android (Kotlin/Compose) first, Next.js/TypeScript web later, one shared FastAPI backend, PostgreSQL + Alembic, Redis + workers, S3-compatible storage, REST/OpenAPI, modular monolith (see [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md)).
- Heavy AI inference runs through external providers (FASHN/Gemini/OpenAI/Replicate, BYOK); no feature may require powerful local hardware, and the app stays responsive while generation runs.
- Publishing/scheduling is DigitalRoom's own engine for most platforms (only YouTube `publishAt` and Facebook scheduled posts are native, with limits); scheduling stores UTC + IANA timezone and publish operations are idempotent (see [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md)).
- Workspaces + brands scope every query and job; brand isolation is a correctness and a performance-scoping rule (see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) §4).

### 1.2 PROPOSED

Every numeric budget, cache TTL, queue topology, and test threshold in this document. Provider-documented limits/quotas are facts from research, not proposals, and are labelled as such.

---

## 2. Proposed performance budgets (targets, not measured)

| Surface | PROPOSED budget | Validate at |
|---|---|---|
| API read endpoints (list/detail, warm) | p50 ≤ 150 ms, **p95 ≤ 400 ms**, p99 ≤ 800 ms server-side | S2 |
| API write endpoints (create/update, excl. provider calls) | p95 ≤ 600 ms server-side | S2 |
| Job submission (generation/publish enqueue) | p95 ≤ 500 ms to accepted + job ID; never waits on provider | S3/S4 |
| Android cold start to interactive dashboard (budget device) | ≤ 2.5 s | S2 |
| Android warm start / screen transition | ≤ 300 ms to first meaningful frame; 60 fps scroll target | S2 |
| List rendering (assets/gallery/calendar, 100+ items) | Smooth scroll, thumbnail-only decode, no main-thread image decode, no jank from pagination | S3/S4 |
| Editor open (cached draft) | ≤ 500 ms to editable; autosave never blocks typing | S3 |
| Calendar month view (one brand, cached) | ≤ 500 ms render; range fetch, not full history | S4 |
| Job status reflection in UI | ≤ 5 s after backend state change (poll/push) | S3 |
| Scheduled publish dispatch | Worker picks up due job ≤ 60 s after due time (p95), excluding provider processing | S4 |
| Web LCP (dashboard, mid-tier laptop, warm cache) | ≤ 2.5 s; route JS budget §11 | S5 |
| Memory (Android image-heavy screens) | No OOM on 2–3 GB RAM devices; bounded bitmap cache | S3 |

Provider latency is **not** ours to budget — set honest UX expectations instead: FASHN try-on is async with per-organisation concurrency 6; Gemini/OpenAI image calls are synchronous-but-long (heavy Gemini requests can take minutes; backend timeouts ≥300 s advised in research); Replicate predictions are async and outputs vanish after 1 hour, FASHN CDN outputs after ~3 days — download promptly, every time.

---

## 3. Budget Android device profile (PROPOSED test floor)

- Entry-level Android: **2–3 GB RAM**, modest SoC, 720p-class display, slow eMMC-class storage, Android version floor per the Android architecture doc. All performance acceptance tests run on this profile (real device or faithful emulator profile), not only flagships.
- Network profile for testing: throttled 4G and flaky Wi-Fi (packet loss, captive-portal-style drops), plus full offline (§12).
- Release builds only for measurement (no debug/profileable overhead), with baseline profiles / startup optimisation evaluated in S2.

---

## 4. Image and media pipeline

- **Compress before upload (client):** apply orientation, cap long edge (PROPOSED 2048 px for try-on inputs, tuned per provider), JPEG/WebP quality tuned to preserve garment pattern/logo detail. Original upload optional (Wi-Fi/user setting), never forced on mobile data. Compression off the main thread, with progress and cancellation; re-selecting the same asset reuses the prepared derivative.
- **Derivatives (server, once):** thumbnail / preview / publish-size variants generated once at ingest (async worker), stored alongside the original; clients and lists **never** download originals for grids, pickers, or calendar thumbnails. Per-platform publish derivatives respect verified limits (e.g. Instagram JPEG ≤8 MB, 320–1440 px wide, 4:5–1.91:1; Threads image ≤8 MB; Facebook photo ≤10 MB).
- **Caching:** Android via Coil (memory + disk cache, size-bounded, cache keys include derivative variant + version); web via Next.js image optimisation / CDN cache for derivatives. Signed URLs (§8.2 of [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)) must not defeat caching: cache by stable asset+variant key, refresh the signed URL, not the bytes.
- **Video:** no transcoding promises in early steps; store and forward platform-compliant files, generate poster frames server-side, chunked/resumable upload where platforms require it (TikTok chunks ≤64 MB, YouTube resumable). Revisit transcoding only with a costed S5 decision.
- Uploads are background-capable and resumable (WorkManager-class scheduling on Android): survive backgrounding, respect Wi-Fi-only setting, retry with backoff, persistent progress.

---

## 5. Lists, pagination, virtualisation

- **Cursor pagination** on all list APIs (assets, gallery, content, calendar entries, audit log, analytics rows); page sizes PROPOSED 30–50 for grids, hard server cap (WordPress-style `per_page` ≤100 is the external precedent). Offset pagination only where random access is truly needed (it degrades and duplicates under concurrent inserts).
- Android: LazyColumn/LazyGrid with stable keys, prefetch of the next page before the end, placeholder shimmer from cached thumbnails; calendar virtualised by visible range with range queries (`from`/`to`), never "load all scheduled posts".
- Web: virtualised tables/grids for asset library and analytics; server-side filtering/sorting/search — the client never downloads a brand's full library to filter locally.
- Search: PostgreSQL full-text/trigram indexes first (S2/S3); a dedicated search engine only if measured need appears (S5 decision).

---

## 6. Editor autosave and versioning cost

- **Debounced autosave:** PROPOSED save after 1.5–3 s idle or every ~15 s of continuous typing, whichever first; sends diff/patch where the content model allows, full document only for small drafts. Autosave is fire-and-forget with a visible saved/saving/offline state; typing never waits on the network.
- **Versioning:** named versions on submit/approve/publish (immutable, hash-identified — approval binds to a version, see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) §13); autosave history is a bounded ring (PROPOSED last 20 autosaves or 7 days) so storage and diff cost stay flat. WordPress revision sync is UNVERIFIED in research — do not promise it.
- Conflict handling: optimistic concurrency (version/ETag check) with a clear "changed by X" resolution path; real-time co-editing (OT/CRDT) is out of scope unless a later step funds it.

---

## 7. Async generation and publishing (never block the UI)

- Every generation, publish, sync, crawl, and export is a **job**: submit returns immediately with a job ID; state machine (`queued → running → succeeded/failed/cancelled`) persisted in PostgreSQL, executed by Redis-backed workers.
- UI reflects state via polling with backoff (PROPOSED 2 s → 10 s) or push/websocket where available; users can leave the screen, queue more work, or close the app. Completion notifications are best-effort, never the only record.
- Provider calls happen only in workers with per-provider timeouts, retries with jittered backoff on transient errors, and **no retry** on auth/credit/moderation errors. Webhooks accelerate state updates but polling reconciliation remains authoritative (see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) §12).
- Cancellation is honest: where a provider has no cancel endpoint (FASHN single-task: none found, UNVERIFIED), cancellation means abandon-and-ignore-late-result, and the UI says so.

---

## 8. Scheduler, workflow engine, and queue isolation

- **Separate queues by class** so bulk work cannot starve time-critical work: `publishing` (due-time, highest priority), `generation`, `sync/analytics`, `research/crawl`, `media-derivatives`, `notifications/export` (lowest). Workers scale per queue; publishing workers are never shared with generation.
- Scheduler: a lightweight ticker claims due jobs with row locking (`SELECT … FOR UPDATE SKIP LOCKED` or equivalent) into the publishing queue; claiming is idempotent so multiple scheduler instances are safe. Due-time accuracy budget in §2; missed-window policy (publish late vs hold for review) is a product rule in [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md), with a PROPOSED default of publish-late within a short grace window, then hold.
- Container-style platforms need lead time: Instagram/Threads containers expire 24 h after creation and processing takes ~30 s–5 min, so create containers shortly before due time, not at schedule time. Facebook native scheduling (≥10 min ahead; max window conflicting 30 vs 75 days in Meta docs, UNVERIFIED) and YouTube `publishAt` may be delegated, but DigitalRoom still verifies actual publication afterwards.
- Automation/workflow rules evaluate on events + schedule ticks with per-brand concurrency caps and loop protection (max actions per rule per hour, PROPOSED) so a misconfigured rule cannot flood a platform or a BYOK balance.

---

## 9. Provider rate-limit-aware queueing

Queue **per credential/account**, not just globally — BYOK limits belong to the user's provider account:

| Provider/platform | Verified limit shaping the queue | Queueing consequence |
|---|---|---|
| FASHN | 100 run req/60 s; **6 concurrent per organisation**; status 50/10 s | Per-credential concurrency semaphore (≤6), distinct handling of `RateLimitExceeded` / `ConcurrencyLimitExceeded` / `OutOfCredits` |
| Replicate | 600 create/min, 3,000 other/min; severe throttling at low credit (1/s, 6/min without payment method) | Per-token limiter; surface low-credit state instead of retrying |
| Gemini / OpenAI | Tier-based, per-project/key (exact numbers per model/tier in research) | Per-key limiter + 429 backoff honouring provider hints; long sync calls occupy workers, so generation pool sized for minutes-long jobs |
| Instagram | 100 API posts/rolling 24 h/account; 400 containers/24 h; call budget ≈4,800×impressions/24 h | Per-account daily publish budget checked before scheduling; query `content_publishing_limit`, don't hardcode |
| Facebook Pages | Reels 30 API-published/24 h/Page; Graph call budgets (exact formula UNVERIFIED) | Per-Page reel budget; read usage headers, backoff on throttling |
| Threads | 250 posts, 1,000 replies, 100 deletions/rolling 24 h/profile | Per-profile daily budgets; query `threads_publishing_limit` |
| LinkedIn | Share: 150/member/day, 100k/app/day; Community Mgmt Dev tier 500/app/24 h | Per-member daily cap; dev-tier scarcity during vetting |
| Pinterest | Trial `org_write` 300/day/app; Standard 100/min/user/app, analytics 60/min | App-level budget in Trial; per-user limiter in Standard |
| TikTok | Unaudited: max 5 posting users/24 h, private only; audited per-creator cap typically ~15/24 h shared across clients | Hard pre-checks; never queue public posts pre-audit |
| YouTube | **100 uploads/day per DigitalRoom project** (all channels share), 10k units/day other endpoints | Platform-level upload budget + per-workspace fairness quota; quota extension is an S4/S5 ops task |
| X | Pay-per-use; reported 100 posts/15 min/user (UNVERIFIED pricing/limits) | Per-user limiter + per-workspace spend cap; link posts reportedly ~13× cost |
| WordPress (self-hosted) | No core rate limit documented; host/plugin limits vary; `per_page` ≤100 | Self-imposed per-site politeness (PROPOSED ≤2 concurrent, backoff on 429/5xx) |
| Search Console | 1,200 QPM/site & user (Search Analytics); 50k rows/day/type; final data lags 2–3 days | Daily incremental sync is plenty; quota is not the constraint, delay/completeness is |

General rules: token-bucket limiters in Redis keyed by credential/account, `Retry-After`/reset headers honoured, jittered exponential backoff, circuit breakers per provider so an outage queues work instead of hammering, and user-visible queue position/ETA honesty ("waiting on provider limit") rather than fake progress.

---

## 10. Analytics, SEO, and research data paths

- **Snapshot, don't live-query:** scheduled sync jobs pull platform insights and Search Console data into local snapshot tables (daily, plus intraday only where a platform's data is fresh enough to matter); dashboards read snapshots. Live API calls from a page view are forbidden — they burn shared quotas (YouTube units, Meta call budgets, Pinterest analytics 60/min) and make page latency hostage to platforms.
- Respect data reality: Search Console final data lags 2–3 days and returns top rows only (50k/day/type cap); Pinterest analytics lookback is 90 days (snapshot monthly or lose history); Meta insights need ~100 followers/likes before some metrics exist; YouTube Analytics lags ~48–72 h (UNVERIFIED). UI labels data freshness and estimated metrics.
- Pre-aggregation: daily rollups per brand/platform/post at sync time; dashboard queries hit rollups, drill-downs hit snapshots. Retention/rollup granularity per [DATABASE_DESIGN.md](DATABASE_DESIGN.md).
- **Research/SEO crawl budgets:** per-workspace crawl budget (PROPOSED pages/day and concurrency caps), per-host politeness (PROPOSED ≤1 req/s/host, robots-respecting), response-size/time caps, and SSRF controls on every fetch (see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) §8.3). Crawls run in the low-priority queue and never delay publishing.

---

## 11. Database, caching, and web rendering

### 11.1 Database indexing and query patterns

- Every tenant query filters `workspace_id` (and `brand_id` where applicable) **first**; composite indexes lead with those columns, e.g. `(brand_id, status, scheduled_at)` for calendar/scheduler, `(workspace_id, created_at)` for audit, `(brand_id, platform, date)` for analytics snapshots. See [DATABASE_DESIGN.md](DATABASE_DESIGN.md).
- Scheduler claim query, job-state transitions, and idempotency-key lookups are indexed hot paths; `EXPLAIN` review is part of S2/S4 acceptance. N+1 queries are a review blocker; list endpoints batch-load relations.
- Connection pooling (PgBouncer-class or pool-per-process with caps) sized so API + workers + scheduler cannot exhaust PostgreSQL connections; statement timeouts on user-facing queries, longer budgets only in workers.

### 11.2 Redis caching rules

- Cache: session/permission lookups (short TTL, invalidated on role/grant change), brand/workspace metadata, dashboard rollups, provider capability/rate-limit state, idempotency records, rate-limiter buckets, job-status fan-out.
- **Never cache:** plaintext secrets or decrypted credentials (vault rules in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) §6), private-media signed URLs beyond their expiry, other tenants' data under shared keys, or anything whose staleness would break authorisation. Cache keys are tenant-scoped (`ws:{id}:brand:{id}:…`) by construction.
- TTLs are short and explicit (PROPOSED 30 s–15 min by class); cache is an optimisation, never the source of truth — cold-cache behaviour must still meet §2 budgets at reduced scale.

### 11.3 Web rendering and bundle budgets (S5, PROPOSED)

- Next.js: server-render/SSG marketing and shell, CSR for authenticated app surfaces with streaming where it helps LCP; route-level code splitting, no editor/chart library in the initial bundle of unrelated routes.
- PROPOSED budgets: initial route JS ≤ 250 KB gzipped (app shell), per-route lazy chunks ≤ 150 KB gzipped, images via responsive derivatives (§4). Bundle analysis in CI with budget failures blocking merge.

---

## 12. Offline, network interruption, memory, battery

- **Offline-first reads:** Android caches dashboard, calendar range, drafts, and asset thumbnails locally; queued actions (draft saves, schedule requests) sync on reconnect with conflict surfacing (§6). Publishing itself is server-side, so a phone going offline never misses a scheduled post.
- **Network interruption:** resumable uploads (§4), idempotent retries (§7), exponential backoff with jitter, and clear per-item sync state instead of global error banners.
- **Memory:** bounded Coil cache, downsampled decode to display size, no full-resolution bitmaps in lists, large-image editing via derivatives. Leak/OOM checks on the budget device in S3.
- **Battery/data:** no polling when backgrounded (push or on-open refresh), WorkManager constraints for uploads/sync (unmetered-network option), batched analytics sync server-side rather than on-device.

---

## 13. Backend scaling

- **Stateless API** processes behind a load balancer; all state in PostgreSQL/Redis/S3. Workers scale horizontally per queue (§8); scheduler is safe to run replicated via claim locking.
- Modular monolith first: scale the whole backend and worker pools before considering service extraction; extraction candidates only with measured pressure (media derivatives, crawl) and a decision record.
- Backpressure: bounded queues with per-workspace fairness (weighted round-robin or per-tenant concurrency caps) so one workspace's bulk generation cannot starve others' publishing; load-shed low-priority queues first (research, exports) with user-visible delay notices.
- Object storage + CDN for derivatives; egress-aware design (§14). Database read replicas only when snapshot/analytics read load measurably contends with writes (S5 evaluation).

---

## 14. Cost performance

- **AI usage:** BYOK means provider spend is the user's, but DigitalRoom must still protect it: pre-generation cost/credit estimate where pricing is known (label compute-billed Replicate models approximate), per-workspace daily caps, duplicate-submission protection, cheapest-capable-model defaults, and immediate stop on credit/auth errors. Platform-paid pools (X credits, YouTube quota) get hard caps and alerts.
- **Storage/egress:** derivatives instead of originals everywhere (§4), lifecycle rules for trash/autosaves/provider-output staging, CDN caching for publish-fetch URLs where platform rules allow, and per-workspace storage metering before any pricing decision.
- **Compute:** right-size worker pools by queue metrics; generation workers are I/O-bound (waiting on providers), derivative/crawl workers are CPU/network-bound — scale and price them separately.

---

## 15. Load and performance testing plan (per step)

Detailed tooling in [TESTING_STRATEGY.md](TESTING_STRATEGY.md); performance gates:

- **S2 Foundation:** API latency harness against §2 budgets with seeded multi-workspace data; Android startup/scroll measurement on the budget device; query-plan review for tenant-scoped hot paths.
- **S3 AI Creative/Content:** generation-queue soak with mocked providers (including 429/credit/moderation errors and minutes-long jobs), image-pipeline throughput, gallery scroll test with 1,000+ assets, autosave under flaky network.
- **S4 Marketing Ops:** scheduler accuracy test (hundreds of due posts across brands/timezones, DST transitions), publishing-queue isolation test (generation flood must not delay due posts), per-account quota enforcement tests, analytics sync + dashboard read load.
- **S5 Web/Automation/Production:** web bundle/LCP budgets in CI, full load test at PROPOSED launch scale (concurrent workspaces, publish burst at a popular hour), chaos checks (provider outage, Redis restart, worker kill mid-publish — idempotency must prevent duplicates), cost-per-workspace report from staging telemetry.
- Continuous: p50/p95/p99 dashboards per endpoint and queue, alerting on budget breaches, and a performance regression check in CI for startup and key API paths.

---

## 16. Open questions

1. Budget device exact model/Android floor, and who owns the physical test device?
2. Polling vs push/websocket for job status in S3 — push infrastructure cost vs simplicity?
3. Missed-schedule policy default: publish late within grace window, or hold for review (§8)?
4. YouTube/X shared-pool fairness quotas per workspace before quota extension/audit completes?
5. Search implementation: PostgreSQL FTS sufficient through S4, or earlier dedicated search?
6. Video transcoding: out of scope until S5, or needed earlier for TikTok/Reels compliance?
