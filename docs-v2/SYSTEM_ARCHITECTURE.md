# DigitalRoom — System Architecture

**Product:** DigitalRoom — AI Digital Marketing Operating System
**Version:** Blueprint V2 · **Date:** 2026-12-19 · **Status:** Step 1 documentation only (no implementation authorised by this file)
**Name note:** "DigitalRoom" is user-confirmed (2026-12-19). This overrides any template-spec text saying a name was "not selected". Branding stays configurable (name, logo, wordmark as configuration, not hard-coded strings scattered through clients) — see [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md).

**Reading guide — CONFIRMED vs PROPOSED.** Throughout this document:

- **CONFIRMED** = decided by the user / fixed in the Blueprint V2 brief. Changing it needs an explicit user decision, recorded in [DECISION_LOG.md](DECISION_LOG.md).
- **PROPOSED** = architecture recommendation by this blueprint. It is the intended build direction for Steps 2–5 but may be revised at the start of the step that implements it, provided the revision is recorded in [DECISION_LOG.md](DECISION_LOG.md).
- **UNVERIFIED** = a third-party capability, limit, or licence that research could not confirm from official sources. Never build a user-facing promise on an UNVERIFIED item; re-verify in the implementing step.

Sibling documents: [README.md](README.md) · [PRODUCT_VISION.md](PRODUCT_VISION.md) · [PRODUCT_BLUEPRINT_V2.md](PRODUCT_BLUEPRINT_V2.md) · [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) · [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [USER_FLOWS.md](USER_FLOWS.md) · [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) · [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) · [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) · [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md) · [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md) · [MARKETING_AUTOMATION_ARCHITECTURE.md](MARKETING_AUTOMATION_ARCHITECTURE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md) · [RISK_REGISTER.md](RISK_REGISTER.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) · [DECISION_LOG.md](DECISION_LOG.md) · [STEP_1_V2_COMPLETION_REPORT.md](STEP_1_V2_COMPLETION_REPORT.md)

---

## 1. Confirmed foundations

| # | Decision | Status |
|---|---|---|
| C1 | DigitalRoom expands the AI Virtual Try-On Studio into an AI Digital Marketing Operating System; Fashion Studio virtual try-on is preserved as its own module, separate from general object/image editing. | CONFIRMED |
| C2 | 15 modules: 01 Dashboard, 02 AI Content Studio, 03 Custom Writing Rules Engine, 04 AI Image Studio, 05 Fashion Studio, 06 WordPress Manager, 07 Social Media Manager, 08 Content Calendar, 09 SEO Studio, 10 Campaign Manager, 11 Analytics & Reporting, 12 Research Studio, 13 Brand Manager, 14 Automation Studio, 15 Asset Library. Shared: AI Provider Manager (BYOK), prompt library, notifications, team collaboration, approvals. | CONFIRMED |
| C3 | Social platforms: Instagram, Facebook, LinkedIn, Pinterest, TikTok, YouTube, X, Threads. | CONFIRMED |
| C4 | Android first (Kotlin / Jetpack Compose, Clean Architecture, MVVM, unidirectional data flow); Next.js / TypeScript web later; one shared backend for both. | CONFIRMED |
| C5 | Backend: FastAPI, PostgreSQL + Alembic, Redis + background workers, S3-compatible object storage, REST with OpenAPI contract. | CONFIRMED |
| C6 | Modular monolith with extractable boundaries. No premature microservices. | CONFIRMED |
| C7 | BYOK AI providers (FASHN, Gemini, OpenAI, Replicate) plus OAuth integrations. Encrypted credentials/tokens are never exposed to any frontend. | CONFIRMED |
| C8 | Workspaces contain multiple brands; RBAC plus brand-level permissions; strict brand isolation of data, assets, credentials, and integrations. | CONFIRMED |
| C9 | Publishing modes: manual, approval-based, and configurable automatic — automatic only under explicit permission. | CONFIRMED |
| C10 | All stored instants in UTC; scheduling/display in an explicit IANA timezone. Idempotent publish operations, full attempt history, and success only on a confirmed external post ID. | CONFIRMED |
| C11 | Design: modern minimalist monochrome (`#0A0A0A` / `#FFFFFF` / `#F2F2F0`), Inter with Instrument Serif italic accents. | CONFIRMED |
| C12 | Android primary navigation: Home, Create, Calendar, Assets, Workspace. Web navigation: Dashboard, Content, Image, Fashion, WordPress, Social, Calendar, SEO, Campaigns, Research, Automation, Analytics, Brands, Assets, Integrations, Settings. | CONFIRMED |
| C13 | Roadmap: Step 1 Blueprint V2 (docs only), Step 2 Core Platform Foundation, Step 3 AI Creative & Content Engine, Step 4 Marketing Operations, Step 5 Web / Automation / Production. | CONFIRMED |
| C14 | Existing V1 try-on backend/web/Android prototypes are absorbed/migrated in Step 2/3, not discarded and not treated as production-ready as-is. | CONFIRMED |

Everything else in this file is PROPOSED unless marked UNVERIFIED.

## 2. Architectural principles (PROPOSED)

1. **One backend, two clients, one contract.** Android and web are clients of the same versioned REST/OpenAPI API. No business rule, provider adapter, publishing logic, or credential handling lives in a client. If Android and web disagree, the backend is right.
2. **Brand is the isolation unit; workspace is the billing/team unit.** Every tenant-owned row carries `workspace_id` and, where brand-scoped, `brand_id`. Authorisation checks both, every time, in the backend — never trusting a client-supplied brand switch alone.
3. **Long work is a job, never a request.** Generation, media processing, publishing, automation runs, analytics sync, and research fetches are durable jobs with visible state. HTTP requests create and observe jobs; they do not wait on providers.
4. **External truth wins.** A post is "published" only when the external platform confirms it with an ID we can read back. A generation is "succeeded" only when output bytes are stored in our object storage. Optimistic success states are forbidden.
5. **Credentials are write-only from the client's perspective.** Clients can add, replace, test, enable/disable, and delete a credential; they can never read it back — only masked metadata (provider, last-4/fingerprint, status, expiry).
6. **Connectors are adapters behind capability contracts.** WordPress, each social platform, and each AI provider sit behind a narrow internal interface that declares capabilities (can schedule natively? media limits? quota?). Product logic asks about capabilities, never about platform names, except where the UI must name a platform.
7. **Idempotency everywhere a retry could double-charge or double-post.** Client-generated idempotency keys on create/publish/generate; provider job IDs persisted before polling; publish attempts deduplicated by (target, content version).
8. **Honest capability labelling.** Preview/experimental provider models, estimated costs, delayed analytics, and quota limits are labelled as such in API responses so clients cannot accidentally present them as guarantees.
9. **Extract later, bound now.** Modules communicate through in-process service interfaces and domain events, own their tables, and never reach into another module's tables. That discipline is what makes later extraction cheap; splitting processes now would only add failure modes.
10. **Offline-tolerant clients, authoritative server.** Clients cache reads and queue uploads/drafts; the server remains the source of truth for state transitions (approval, scheduling, publishing).

## 3. System diagram (PROPOSED topology)

```
┌─────────────────────────────┐        ┌─────────────────────────────┐
│  Android app (first)        │        │  Web app (Step 5)           │
│  Kotlin · Compose · MVVM    │        │  Next.js · TypeScript       │
│  Home/Create/Calendar/      │        │  16-area sidebar nav        │
│  Assets/Workspace           │        │                             │
└──────────────┬──────────────┘        └──────────────┬──────────────┘
               │  HTTPS · REST /v1 · OpenAPI contract │
               │  access token (short-lived)          │
               └──────────────────┬───────────────────┘
                                  ▼
                    ┌──────────────────────────────┐
                    │  API gateway / edge           │
                    │  TLS · rate limit · request   │
                    │  size caps · request IDs      │
                    └──────────────┬───────────────┘
                                   ▼
┌──────────────────────────────────────────────────────────────────────┐
│  FastAPI modular monolith (API process(es), stateless)               │
│                                                                      │
│  ┌────────────┐ ┌──────────────┐ ┌───────────────┐ ┌──────────────┐  │
│  │ Auth &     │ │ Workspace /  │ │ Brand Manager │ │ Approvals &  │  │
│  │ sessions   │ │ RBAC         │ │ (13)          │ │ collaboration│  │
│  └────────────┘ └──────────────┘ └───────────────┘ └──────────────┘  │
│  ┌────────────┐ ┌──────────────┐ ┌───────────────┐ ┌──────────────┐  │
│  │ Content    │ │ Writing      │ │ Calendar (08) │ │ Campaigns    │  │
│  │ Studio (02)│ │ Rules (03)   │ │               │ │ (10)         │  │
│  └────────────┘ └──────────────┘ └───────────────┘ └──────────────┘  │
│  ┌────────────┐ ┌──────────────┐ ┌───────────────┐ ┌──────────────┐  │
│  │ Image      │ │ Fashion      │ │ SEO Studio    │ │ Research     │  │
│  │ Studio (04)│ │ Studio (05)  │ │ (09)          │ │ Studio (12)  │  │
│  └────────────┘ └──────────────┘ └───────────────┘ └──────────────┘  │
│  ┌───────────────────────────────────────────────────────────────┐   │
│  │ AI orchestration + Provider Registry (BYOK vault)             │   │
│  │ prompt library · model catalogue · cost/usage ledger          │   │
│  └───────────────────────────────────────────────────────────────┘   │
│  ┌────────────┐ ┌──────────────┐ ┌───────────────┐ ┌──────────────┐  │
│  │ WordPress  │ │ Social       │ │ Publishing    │ │ Automation   │  │
│  │ connectors │ │ connectors   │ │ engine        │ │ workflow eng.│  │
│  │ (06)       │ │ (07)         │ │               │ │ (14)         │  │
│  └────────────┘ └──────────────┘ └───────────────┘ └──────────────┘  │
│  ┌────────────┐ ┌──────────────┐ ┌───────────────┐ ┌──────────────┐  │
│  │ Scheduler  │ │ Analytics    │ │ Notifications │ │ Asset Library│  │
│  │ (due-work) │ │ (11)         │ │               │ │ (15)         │  │
│  └────────────┘ └──────────────┘ └───────────────┘ └──────────────┘  │
│  Dashboard (01) = read-model aggregation over the modules above      │
└───────┬──────────────────┬───────────────────┬──────────────┬────────┘
        │                  │                   │              │
        ▼                  ▼                   ▼              ▼
┌──────────────┐  ┌──────────────┐  ┌────────────────┐  ┌────────────┐
│ PostgreSQL   │  │ Redis        │  │ S3-compatible  │  │ Audit /    │
│ system of    │  │ queues ·     │  │ object storage │  │ event log  │
│ record       │  │ cache · locks│  │ media + exports│  │ (in PG)    │
└──────────────┘  └──────┬───────┘  └────────────────┘  └────────────┘
                         │ job queues (by class)
        ┌────────────────┼─────────────────┬──────────────────┐
        ▼                ▼                 ▼                  ▼
┌──────────────┐ ┌──────────────┐ ┌───────────────┐ ┌────────────────┐
│ Generation   │ │ Media        │ │ Publishing    │ │ Automation /   │
│ workers      │ │ workers      │ │ workers       │ │ analytics /    │
│ (AI calls)   │ │ (renditions) │ │ (WP + social) │ │ maintenance    │
└──────┬───────┘ └──────────────┘ └───────┬───────┘ └────────────────┘
       │                                  │
       ▼                                  ▼
┌──────────────────────────────┐  ┌──────────────────────────────────┐
│ AI providers (user's BYOK)   │  │ External platforms               │
│ FASHN · Gemini · OpenAI ·    │  │ WordPress sites · Instagram ·    │
│ Replicate                    │  │ Facebook · LinkedIn · Pinterest ·│
└──────────────────────────────┘  │ TikTok · YouTube · X · Threads · │
                                  │ Google Search Console (SEO data) │
                                  └──────────────────────────────────┘
        Push: FCM (Android) · Web Push (later, PROPOSED)
        Email: transactional provider (PROPOSED, Step 5)
```

Notes on the diagram:

- The "API gateway" is a role, not necessarily a product: in early steps it may be a reverse proxy / platform edge providing TLS, rate limiting, and request IDs. A dedicated gateway product is PROPOSED only if multi-service extraction ever happens.
- Scheduler and workflow engine are modules inside the monolith with their own processes (see §7); they are drawn inside the box because they share its code and database, not because they run inside the API process.
- Dashboard (01) owns no primary data; it is a read model. Treating it as a module with tables would create a second source of truth.

## 4. Module boundaries

Rules (PROPOSED): a module owns its tables and its state transitions; other modules call its service interface or react to its domain events; cross-module reads of *published read models* (e.g. Dashboard, Analytics) are allowed through query services, never by joining another module's private tables in ad-hoc SQL scattered through the codebase. Shared kernel (identity, workspace/brand context, audit, notifications dispatch, asset references, job framework) is deliberately small.

| Module | Responsibility | Owns data (examples) | Depends on | Extract-later note |
|---|---|---|---|---|
| 01 Dashboard | Aggregated home: due today, pending approvals, recent generations, publish outcomes, quota warnings | None (read model; optional per-user layout prefs) | All modules' query services | Never extract; it is a view |
| 02 AI Content Studio | Drafts, versions, content items (article/post/caption/script), editorial state machine | Content items, versions, variants per channel | Writing Rules, AI orchestration, Assets, Brands, Approvals | Extractable with Content+Rules if editorial load grows |
| 03 Writing Rules Engine | Brand voice rules, banned/required phrases, tone/length/structure constraints, rule evaluation reports | Rule sets, rules, evaluation results | Brands, Content (as consumer) | Pure evaluation core is easily extractable; keep it side-effect-free |
| 04 AI Image Studio | General image generation/editing (object editing, backgrounds, product shots) | Image jobs' product-level records, edit history | AI orchestration, Assets, Media processing | Shares generation workers with 05; extract together if ever |
| 05 Fashion Studio | Virtual try-on: human models, garments/products, try-on jobs, compare/export. Preserved V1 capability | Human models, products/garments, try-on projects/jobs | AI orchestration (try-on capabilities), Assets, Media | First extraction candidate only if try-on volume dominates; keep separate from 04 logic even while co-located |
| 06 WordPress Manager | Connected sites, site health, post/media sync, categories/tags, publish targets | Site connections, remote post mappings, sync state | Credential vault, Publishing engine, Content, Assets | Connector adapters extractable per platform family |
| 07 Social Media Manager | Connected accounts/pages/channels, per-platform drafts/variants, quotas | Social connections, remote post mappings, quota snapshots | Credential vault, Publishing engine, Content, Assets | As 06; one adapter per platform behind one contract |
| 08 Content Calendar | Scheduled items, recurrence (PROPOSED), timezone-aware planning views, conflict/quota warnings | Calendar entries (references to content + targets + due instant) | Content, Publishing engine, Brands | Stays with Publishing; the calendar is its planning surface |
| 09 SEO Studio | Keyword/topic briefs, on-page checks, Search Console sync and insights | SEO projects, audits, Search Console snapshots | Research, Content, WordPress (read), external GSC | Analytics-style sync workers; extractable with 11 |
| 10 Campaign Manager | Campaign grouping of content/calendar items, goals, campaign timeline | Campaigns, campaign memberships, goals | Content, Calendar, Analytics | Thin grouping layer; keep in monolith |
| 11 Analytics & Reporting | Ingested platform metrics, normalised reporting, exports | Metric snapshots, report definitions/runs | Connectors (read APIs), Campaigns, Content | Extractable read/analytics service if query load grows |
| 12 Research Studio | Topic/competitor/trend research briefs feeding Content/SEO | Research projects, sources, briefs | AI orchestration, Assets (attachments) | Keep in monolith; external fetch must be allow-listed (SSRF rules) |
| 13 Brand Manager | Brand profiles: identity, voice pointers, visual kit, defaults, per-brand permissions | Brands, brand kits, brand memberships | Workspace/RBAC, Writing Rules, Assets | Core tenancy; never extract before identity |
| 14 Automation Studio | User workflows: triggers, conditions, actions, run history, guardrails | Workflow definitions/versions, runs, step attempts | Scheduler, Publishing, Content, AI orchestration, Notifications | Workflow engine is a clean extraction candidate (stateful, long-running) |
| 15 Asset Library | Uploaded/generated media, folders/tags, renditions, usage references, retention | Asset metadata, renditions, tags, references (bytes in object storage) | Object storage, Media workers, Brands | Metadata stays; byte serving already externalised to S3/CDN |
| Shared: AI Provider Manager | BYOK credentials, provider/model catalogue, defaults, connection tests, usage/cost ledger | Credential ciphertext + metadata, catalogue, usage records | Credential vault, AI orchestration | Vault boundary must survive any extraction unchanged |
| Shared: Prompt library | Reusable prompts/templates with variables, versioning | Prompts, versions | Brands, Content, Image/Fashion | — |
| Shared: Notifications | In-app inbox, push/email dispatch, preferences | Notifications, delivery attempts, prefs | All modules (as producers) | Dispatch worker extractable trivially |
| Shared: Team & approvals | Invites, roles, approval requests/decisions, comments | Memberships, approval records, comments | Workspace/RBAC, Content, Calendar | Approval state machine must stay transactional with Content |

Boundary anti-patterns to reject in review (PROPOSED): a module importing another module's ORM models directly; publishing logic inside a connector adapter (adapters translate, the engine decides); provider-specific fields leaking into Content/Calendar tables (they belong in connector mapping tables); clients computing quota/permission outcomes the server has not confirmed.

## 5. Identity, tenancy, and authorisation model

- **CONFIRMED:** workspaces + multiple brands + RBAC + brand-level permissions + brand isolation.
- **PROPOSED model:** a user belongs to one or more workspaces with a workspace role (e.g. owner, admin, editor, approver, viewer — exact role set in [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md)); within a workspace, brand-level grants further scope which brands that user can view/edit/publish for. Effective permission = workspace role ∩ brand grant ∩ action requirement. Publishing and credential management are distinct, explicitly grantable permissions; automatic publishing additionally requires a per-brand (and per-target, PROPOSED) opt-in recorded with who enabled it and when.
- Every API request resolves an explicit context: user, workspace, and (where relevant) brand. Cross-brand operations (e.g. copying an asset) are explicit copy actions creating a new brand-owned record, never shared mutable references — this keeps deletion, export, and audit per brand clean.
- Service-to-provider and service-to-platform calls always use the credential belonging to the owning brand/workspace. There is no global fallback key: if a brand has no BYOK key for a provider, generation for that brand fails with a clear "connect a provider" state. (A platform-funded key tier is not in the confirmed scope; adding one later is a product/billing decision, not an architecture shortcut.)
- Detail: [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md), [DATABASE_DESIGN.md](DATABASE_DESIGN.md).

## 6. Key flows

### 6.1 Content → approval → publish (WordPress / social)

1. Author creates/edits a content item in Content Studio for a brand; Writing Rules evaluation runs on save/request and attaches a report (warnings do not silently rewrite text; auto-fix, if offered, produces a new version — PROPOSED).
2. Channel variants are prepared (WordPress article form; per-platform caption/media variants). Variants reference asset renditions sized for the target platform.
3. Author submits for approval (if the brand's policy requires it) or schedules/publishes directly (only with the matching permission). Approval records approver, timestamp, and the exact content version approved; editing after approval invalidates approval for changed variants (PROPOSED, strongly recommended).
4. Scheduling creates calendar entries with due instant stored in UTC plus the IANA timezone the user planned in. At due time the scheduler enqueues a publish job per target.
5. Publishing worker: re-checks permission/policy at execution time (not only at schedule time), re-validates target connection health and quota, creates/updates the remote object via the connector adapter using an idempotency key, and records every attempt.
6. Success requires a confirmed external post ID, verified by read-back where the platform supports it. Only then do calendar/content states become "published", with the external ID and URL stored. Failures land in a visible failed state with a retry/manual path — never silent disappearance.
7. Notifications fire on approval requested/decided, publish succeeded/failed, and connection/quota problems. Analytics sync later attaches metrics to the confirmed external ID.

Publishing modes (CONFIRMED): **manual** (human presses publish per item), **approval-based** (scheduled/automatic only after recorded approval), **configurable automatic** (brand/target opt-in; still bounded by quota, policy checks, and kill-switch). The mode is a property of brand + target + content type (PROPOSED granularity), evaluated by the publishing engine at execution time. Full spec: [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md).

### 6.2 Generation job (image / fashion try-on / AI text)

1. Client submits a generation request with an idempotency key; API validates brand permission, provider connection, model capability, and input assets, then persists a job in `queued` state and enqueues it. Response is the job resource (202-style semantics), not the result.
2. Generation worker claims the job, decrypts the brand's BYOK credential in memory only, submits to the provider, and **persists the provider job ID before polling** so a crash resumes polling instead of resubmitting (no double charge — this behaviour exists in the V1 prototype and is preserved).
3. Sync providers (e.g. prompt-driven image editing) execute inside the worker call with strict timeouts; async providers are polled with backoff or completed via webhook where verified. Provider output is downloaded immediately into our object storage (research: some providers expire outputs quickly — Replicate ~1 hour, FASHN CDN ~3 days; treat provider URLs as transient).
4. Media worker produces renditions/thumbnails; asset record is created in the brand's Asset Library with provenance (provider, model, prompt/rules version, cost estimate labelled as estimate).
5. Job reaches a terminal state (`succeeded` / `failed` / `cancelled` / `expired`) with a machine-readable error code on failure. Clients poll or receive push; no client holds a long HTTP request open for generation.

### 6.3 Automation workflow execution

1. A workflow definition (trigger, conditions, actions) is versioned; enabling it requires the automation permission and, for actions that publish, the automatic-publishing opt-in for the affected targets.
2. Triggers (schedule, content state change, calendar event, metric threshold — exact set PROPOSED in [MARKETING_AUTOMATION_ARCHITECTURE.md](MARKETING_AUTOMATION_ARCHITECTURE.md)) create a workflow run pinned to the definition version.
3. Each step is a durable, idempotent unit with its own attempt history; a run can pause for approval (human-in-the-loop step) and resume. Guardrails: per-run and per-day action caps, dry-run mode, global/brand kill-switch, and full audit of what the workflow did on whose authority.
4. Workflow actions call the same module services a human would (create draft, request approval, schedule, publish via publishing engine). Automation never bypasses publishing policy, quota, or permission checks.

### 6.4 OAuth / credential connect

1. For OAuth platforms, the backend starts the flow (state + PKCE where supported), the user authorises on the platform, and the callback lands on the backend — never on a client holding tokens. Tokens are encrypted into the vault with type, scopes, expiry, and refresh metadata.
2. For BYOK API keys and WordPress Application Passwords, the client sends the secret once over TLS to a write-only endpoint; the backend validates/probes where a verified zero-cost probe exists, encrypts, stores ciphertext + masked metadata, and never returns the secret.
3. Connection health is a first-class state (`connected`, `unverified`, `expiring`, `expired`, `revoked`, `error`) surfaced in UI before it breaks a scheduled publish. Refresh jobs run ahead of expiry where the platform supports refresh; where it does not (research notes e.g. LinkedIn member tokens without self-serve refresh), the product must prompt re-consent in time — see [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) and [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md).
4. Disconnect deletes/revokes stored tokens and marks dependent schedules as blocked-with-reason rather than deleting user content.

### 6.5 Scheduling

- Due-work discovery is database-driven: the scheduler claims due calendar entries / workflow timers / token-refresh tasks using row locks (`SELECT … FOR UPDATE SKIP LOCKED` pattern, PROPOSED) so multiple scheduler replicas cannot double-fire. Redis queues carry execution; PostgreSQL remains the record of what is due and what happened.
- Time handling (CONFIRMED): store UTC instant + IANA timezone + the local wall-clock intent for recurring items (PROPOSED), so DST transitions re-derive the UTC instant instead of drifting. Display always names the timezone when it differs from the device's.
- Platform-native scheduling (where research verifies it, e.g. YouTube `publishAt`, Facebook scheduled posts, WordPress `future` status) is an adapter option, not the default: PROPOSED default is DigitalRoom-side scheduling + publish-at-due-time + read-back confirmation, because several platforms have no native scheduling (Instagram, Threads, LinkedIn, Pinterest, TikTok, X per research) and one consistent engine is easier to make correct. Native scheduling may be enabled per platform later only with missed-schedule recovery (notably WordPress WP-Cron unreliability).

## 7. Engine placement: scheduler, workflow, publishing

| Engine | Placement (PROPOSED) | Why |
|---|---|---|
| Scheduler | Module in monolith; runs as its own lightweight process (or leader-elected replica); writes due jobs to Redis queues | Must be exactly-once-ish and observable; must not compete with API request latency; DB-claim pattern makes replicas safe |
| Publishing engine | Module in monolith; execution in publishing workers; policy/state in PostgreSQL | Needs transactional consistency with Content/Calendar/Approvals; adapters do translation only |
| Workflow engine | Module in monolith; execution in automation workers; run/step state in PostgreSQL | Long-running, pausable, auditable; first extraction candidate if run volume or isolation needs grow |
| Generation orchestration | Module in monolith; execution in generation workers, concurrency-limited per credential/provider | Provider quotas are per user key (e.g. FASHN concurrency cap per organisation key per research); queue fairness per workspace |

All four share the job framework (claim, heartbeat/lease, retry with backoff + jitter, dead-letter handling, attempt history) described in [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md). They differ in policy, not in plumbing.

## 8. Synchronous vs asynchronous rules (PROPOSED)

**Synchronous (request/response):** authentication, CRUD reads/writes, permission checks, writing-rules evaluation of a single draft (bounded size), calendar reads, connection metadata, job creation/status reads, approval decisions. Target: p95 well under a second excluding network; see [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md).

**Asynchronous (durable job):** anything calling an AI provider; media rendition/transcode; publishing to any external platform; analytics/Search Console sync; research fetching; bulk import/export; notification dispatch; token refresh; workflow steps. Rule of thumb: if it touches a third party, takes >~2 s, or must survive a deploy, it is a job.

**Client updates:** polling job/status endpoints is the baseline (works everywhere, cache-friendly). Push notifications (FCM; Web Push later) are an accelerator for terminal states and approvals, never the only signal. Server-sent events / websockets are PROPOSED only if polling proves insufficient for editor collaboration — not in Steps 2–4 scope.

## 9. Integration constraints from research (summary; detail in sibling docs)

Research notes (2026-12-19, official sources) constrain the architecture; capabilities not confirmed there are UNVERIFIED and must not be promised:

- **Meta (Instagram/Facebook/Threads):** Instagram publishing needs a Professional account and media containers created just-in-time (containers expire ~24 h); no native Instagram/Threads scheduling, so our scheduler is mandatory; per-account daily quotas must be self-enforced and surfaced; App Review / Advanced Access + Business Verification gate multi-customer use. Media for Instagram/Threads is fetched by the platform from a public URL — hence short-lived signed public URLs for that fetch, JPEG conversion/ratio renditions for Instagram.
- **LinkedIn/Pinterest/TikTok/YouTube/X:** LinkedIn Page and TikTok public posting need organisational vetting/audit (long poles — start early, interim modes: LinkedIn personal profile, TikTok draft upload); Pinterest Trial pins are invisible until Standard review; X is pay-per-use per post (link posts materially more — pricing decision needed); YouTube quota is per Google project, shared across users until audit/extension, and native `publishAt` scheduling exists. Token lifetimes vary and force re-consent UX.
- **WordPress:** self-hosted core REST + Application Passwords (HTTPS) is the primary connector; WordPress.com/Jetpack is a separate OAuth connector, later. Gutenberg content must round-trip as serialized block markup (`content.raw`), never via `rendered`. SEO-plugin meta (Yoast/RankMath) via core REST is UNVERIFIED per plugin/version — detect-or-companion-plugin strategy, no promises. No core rate limit → we impose per-site politeness limits. Search Console: OAuth read-only, daily incremental sync, 2–3 day final-data lag, top-rows-only limits — analytics UI must label delay/completeness honestly.
- **AI providers:** FASHN is the primary commercial try-on candidate but its recommended paths are Preview/Experimental with a legacy stable model — lifecycle risk accepted explicitly and monitored; Replicate models are vetted per model (licence + pricing + pinned version), `prunaai/p-image-try-on` licence UNVERIFIED and blocking, IDM-VTON excluded from commercial paths (non-commercial licence). Gemini/OpenAI try-on is prompt-driven editing, labelled experimental; identity/garment preservation is not guaranteed. Costs are estimates until provider usage/billing confirms them.

Full treatment: [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md), [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md), [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md), [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md).

## 10. Observability and audit (PROPOSED)

- **Structured logging:** JSON logs with request ID, workspace/brand IDs (not names/emails), module, job ID, and outcome; secrets and tokens are never logged (allow-list of loggable fields, redaction at the logger). Log levels and retention per environment.
- **Metrics:** RED metrics per API route group; job queue depth/age per class; job success/failure by provider/platform and error code; publish attempt outcomes; scheduler lag (due vs fired); token-expiry horizon; quota headroom per connection. Dashboards/alerts on queue age, publish failure rate, and scheduler lag before vanity metrics.
- **Tracing:** OpenTelemetry-style trace context propagated API → job → provider/platform call (job records carry the originating trace/request ID). Sampling in production; full fidelity in staging.
- **Audit log (product-visible):** append-only records for permission changes, credential connect/disconnect, approval decisions, publishing mode changes, automatic-publishing opt-ins, workflow enable/disable, publishes, and deletions — who, what, which brand, when (UTC), and the before/after where safe. Audit is a product feature (team trust), not only an ops tool.
- **Health/readiness:** liveness vs readiness (DB, Redis, storage) endpoints; worker heartbeat visibility; a status surface for connection health per brand.

## 11. Scaling path (PROPOSED)

1. **Step 2–3 (single deployment):** one API process (or few replicas behind the edge), worker processes per queue class, managed PostgreSQL + Redis + S3-compatible storage. Vertical scaling first; stateless API replicas scale horizontally trivially.
2. **Growth:** split worker pools by class (generation vs publishing vs analytics) so a provider slowdown cannot starve publishing; read replicas for analytics/dashboard queries; CDN in front of public renditions; per-workspace fairness limits on queues.
3. **Extraction (only on evidence):** workflow engine, analytics ingestion, or media processing extracted behind their existing service interfaces when a measured bottleneck or isolation need exists. The credential vault and tenancy checks move with whichever service needs them — never duplicated ad hoc.
4. **Explicitly not planned:** per-module microservices, event-streaming platform, or multi-region active-active in Steps 2–5. Data residency/multi-region is an open question (§15), not an assumption.

Bottlenecks to watch first: provider/platform rate limits (per user key/account — largely outside our control, hence queueing + honest ETAs), media storage/egress, analytics table growth (partition/retention policy in [DATABASE_DESIGN.md](DATABASE_DESIGN.md)), and scheduler claim contention at minute boundaries (jitter + indexed due queries).

## 12. Backup, disaster recovery, and data safety (PROPOSED)

- PostgreSQL: automated backups + point-in-time recovery where the host supports it; backup success monitored, restore rehearsed in staging before production launch (Step 5) and periodically after. An untested backup is treated as no backup.
- Object storage: versioning enabled; lifecycle rules for renditions (regenerable) vs originals/generated outputs (not regenerable — a generated image whose provider copy expired exists only here). Cross-region replication is PROPOSED for production if cost allows; decision in Step 5.
- Redis is not a system of record: queues are reconstructible from PostgreSQL job/calendar state; cache loss is a performance event, not data loss. Design every queue consumer to tolerate redelivery.
- Secrets: master encryption key(s) backed up through the secret manager/KMS with a documented recovery procedure; losing the credential master key makes stored BYOK keys/tokens undecryptable (V1 already documents this) — key custody is a launch checklist item in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
- Deletion: brand/workspace deletion is a staged, auditable process (soft-delete → export window → purge rows + objects + credentials), respecting legal/retention needs in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md). External posts already published are not deleted by deleting DigitalRoom data; the UI must say so.

## 13. Environments (PROPOSED)

| Environment | Purpose | Data rules |
|---|---|---|
| Local dev | Developer machines; Dockerised Postgres/Redis/storage emulator or local equivalents | Synthetic data only; provider calls only with developer's own test keys |
| Staging | Integration, connector sandbox/test accounts, migration rehearsal, restore rehearsal | No production credentials or user content; platform test users/apps |
| Production | Live service | Real credentials only here; deploys gated by CI + migration checks |

Configuration is environment-injected (12-factor style); no environment-specific code branches. Feature flags (PROPOSED, simple DB/config-backed flags) gate unfinished modules per workspace so Android-first rollout can expose modules progressively without separate builds. Provider/platform sandbox limitations (e.g. Pinterest Trial invisibility, Meta testers-only before review) mean some flows can only be fully proven with the owner's own accounts — plan test accounts per platform in Step 4.

## 14. V1 → V2 migration / absorption path (honest status)

What exists today (inspected 2026-12-19, `../backend`, `../web`, `../android`; V1 docs in `../docs/`):

- **Backend prototype:** FastAPI `/v1` API with auth (PBKDF2 passwords, 15-min JWT access, rotating hashed refresh tokens), user-scoped models (users, human models, products, projects, media assets, provider credentials, generation jobs, usage), Fernet-encrypted BYOK credentials (ciphertext + last4 + fingerprint only), real provider adapters (FASHN run+poll, Gemini `generateContent`, OpenAI image edits, Replicate predictions+poll/cancel), an in-process background worker with persisted provider job IDs, local-or-S3 storage, Pillow image validation/EXIF stripping/thumbnails, per-IP in-memory rate limiting, 13 mocked-transport tests. Defaults are dev-grade: SQLite, `create_all` schema (**Alembic not yet set up**), dev secrets file, in-process worker. No live provider keys were available; adapters are verified against mocked transports shaped from researched docs, not live accounts.
- **Web prototype:** Next.js 15 App Router + TypeScript, monochrome design, routes for dashboard/models/products/try-on/gallery/providers/projects/settings; access token in memory but **refresh token in `localStorage`** (its own README flags the production move to httpOnly cookie + CSRF); no Tailwind (custom CSS); image optimiser disabled for private URLs.
- **Android prototype:** Kotlin/Compose/Material 3, single module (`com.tryonstudio.app`), MVVM + StateFlow UDF, 5 tabs (Home, Models, Try-On, Gallery, Settings — V1 navigation, not the V2 Home/Create/Calendar/Assets/Workspace), Retrofit + DataStore session, cleartext HTTP allowed for local dev, system-sans typography substitute, ViewModel unit tests with a fake API.

Absorption plan (PROPOSED, aligned to roadmap):

- **Step 2 (Core Platform Foundation):** introduce workspace/brand tenancy and RBAC around the V1 user model (every V1 user-owned row gains workspace/brand ownership via migration; a default workspace + brand is created per existing user); move schema management to Alembic with a baseline migration generated from V1 models, then evolve; PostgreSQL replaces SQLite as the supported database (SQLite may remain a local-dev convenience only if it does not fork behaviour — PROPOSED: drop it to avoid dialect drift); Redis-backed queues replace the in-process worker (job state machine and provider-ID-before-poll behaviour carried over); credential vault generalised from AI keys to AI keys + OAuth tokens + WordPress application passwords with envelope encryption/key versioning; API versioning and error envelope retained from V1 (`{error:{code,message,details?}}`) and extended.
- **Step 3 (AI Creative & Content Engine):** V1 try-on becomes Fashion Studio (05) unchanged in capability, beside new Content (02), Writing Rules (03), and Image Studio (04) sharing the same AI orchestration/provider registry; V1 provider catalogue lifecycle/cost-estimate labelling carried into the registry; multi-reference inputs and other V1 limitations addressed as extensions, not rewrites.
- **Step 4 (Marketing Operations):** WordPress/social connectors, calendar, publishing engine, SEO/analytics/research/campaigns built new on the Step 2 foundation; no V1 equivalent exists — do not pretend otherwise in estimates.
- **Step 5 (Web/Automation/Production):** V1 web prototype is the seed for the V2 web app (design tokens, API client patterns, try-on screens) but is restructured to the 16-area route map with production auth (httpOnly refresh cookie + in-memory access token + CSRF); Android prototype screens for models/products/try-on/gallery/providers are absorbed into the V2 module/package structure and 5-tab navigation (see [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md)); automation studio and production hardening (observability, backups/DR rehearsal, app-review submissions) complete the platform.
- **Data migration honesty:** there is no production user data to migrate yet (prototypes only). If that changes before Step 2, a data-migration plan with row counts, credential re-encryption, and rollback must be added to [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) before Step 2 starts. Prototype dev secrets and any test credentials are never carried into staging/production.

## 15. Failure modes and required behaviour (PROPOSED)

| Failure | Required behaviour |
|---|---|
| AI provider down / 5xx / timeout | Job retries with backoff within policy, then terminal `failed` with provider error code; no silent provider switching (different model = different output/cost) unless the user configured a fallback chain |
| Provider accepts job, then we crash | On restart, resume polling via persisted provider job ID; never resubmit blindly (double charge) |
| Platform publish ambiguous (timeout after submit) | Mark attempt `unknown`, reconcile by read-back/search for the external ID before any retry; retry only when absence is confirmed or the platform supports idempotency keys |
| OAuth token expired/revoked mid-schedule | Publish blocked with reason, owner notified, schedule preserved for re-connect + manual/auto resume per policy |
| Quota exhausted (platform or provider) | Queue holds with visible ETA/reason; scheduler does not hammer; UI shows remaining quota where the platform exposes it |
| Redis unavailable | API reads/writes continue; job creation persists in PostgreSQL and enqueues on recovery (outbox pattern, PROPOSED); workers drain backlog with fairness limits |
| PostgreSQL unavailable | API fails fast with 503 + request ID; no client-side fake success; workers pause claiming |
| Object storage unavailable | Uploads/generation completion fail visibly and retry; metadata never points at bytes that were not stored |
| Clock/timezone errors | All instants UTC; scheduler uses DB time as reference; DST handled by IANA re-derivation for recurring items |
| Duplicate client submit (double-tap, retry) | Idempotency key returns the original job/publish instead of creating a second |
| Malicious/oversized upload | Type/size validation, EXIF stripping, malware-scan hook (PROPOSED), per-workspace storage quotas |
| Connector API breaking change | Adapter version pinned; contract tests + canary connection health checks; feature-flag the affected platform action off rather than failing silently |
| Credential master key compromise/loss | Documented rotation (re-encrypt) and loss (forced re-connect) procedures; see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) |

## 16. Open questions / proposed decisions needing user confirmation

1. Role set and exact permission matrix (who may publish, approve, manage credentials, enable automation) — proposed in [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md); needs user sign-off before Step 2.
2. Automatic-publishing granularity and guardrails (per brand vs per target vs per content type; daily caps; mandatory approval for first N posts) — PROPOSED per brand+target with caps; confirm in Step 4 planning.
3. X pay-per-use pricing pass-through (absorb / pass through / warn-and-cap) and YouTube shared-quota policy — product/pricing decisions, not engineering defaults.
4. Hosting target and data-residency expectations (single region assumed; confirm before Step 5 production design).
5. Whether a platform-funded AI tier ever exists alongside BYOK — currently assumed no; BYOK-only keeps cost/licence exposure with the user's own provider accounts.
6. Recurring calendar items and workflow trigger set scope for first release vs later — proposed minimal set in sibling docs.
7. Email/push provider choices and notification defaults — Step 5 decision; architecture only assumes transactional email + FCM.

## 17. Traceability

- Product/module definitions: [PRODUCT_BLUEPRINT_V2.md](PRODUCT_BLUEPRINT_V2.md), [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md)
- Client architecture: [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md), [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md)
- Backend internals: [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)
- Data/API/storage: [DATABASE_DESIGN.md](DATABASE_DESIGN.md), [API_SPECIFICATION.md](API_SPECIFICATION.md), [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)
- AI/content/rules/automation: [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md), [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md), [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md), [MARKETING_AUTOMATION_ARCHITECTURE.md](MARKETING_AUTOMATION_ARCHITECTURE.md)
- Integrations/publishing: [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md), [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md), [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md), [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md)
- Security/performance/testing/roadmap: [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md), [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md), [TESTING_STRATEGY.md](TESTING_STRATEGY.md), [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md), [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md), [RISK_REGISTER.md](RISK_REGISTER.md)
