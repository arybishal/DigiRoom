# Decision Log — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 — Product Planning and Design Specification |

Related: [README.md](README.md) ·
[PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) ·
[AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) ·
[DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)

## How this log works

- Each record is ADR-style: **Status** (Confirmed / Proposed / Superseded),
  **Context**, **Decision**, **Consequences**.
- **Confirmed** = decided by the product owner; do not reopen without
  explicit instruction. **Proposed** = Step 1 recommendation; needs
  approval or validation at the step noted.
- New decisions append new ADR numbers; changed decisions supersede, never
  silently edit history. Unresolved questions are tracked in § 3 with an
  owner step.

## 1. Confirmed decisions

### ADR-001 — Android first, native Kotlin + Jetpack Compose

- **Status:** Confirmed
- **Context:** Primary users are mobile-first; camera/gallery, background
  upload, and budget-device performance matter.
- **Decision:** First platform is native Android: Kotlin, Jetpack Compose,
  Clean Architecture + MVVM.
- **Consequences:** [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md)
  defines layering; no cross-platform framework in v1; web is a separate
  later client (ADR-002).

### ADR-002 — Future web (Next.js + TypeScript) on shared backend

- **Status:** Confirmed
- **Context:** Desktop catalogue workflows will matter; duplicating AI
  infrastructure per client would fork behaviour and cost.
- **Decision:** Future web app uses Next.js + TypeScript and shares the same
  backend APIs, AI provider adapters, generation engine, database, object
  storage, and authentication as Android.
- **Consequences:** Backend must contain no Android-specific business logic;
  API contracts are client-agnostic and versioned
  ([API_SPECIFICATION.md](API_SPECIFICATION.md),
  [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md)).

### ADR-003 — BYOK modular AI providers

- **Status:** Confirmed
- **Context:** Users should pay provider prices directly and not be locked
  to one vendor; providers differ sharply in capability.
- **Decision:** Users connect their own AI providers with personal API
  credentials through a modular provider system (registry + adapters +
  capability registry + task router). Initial candidates: FASHN AI, Google
  Gemini, OpenAI, Replicate; more later.
- **Consequences:** Credential encryption/isolation is a core subsystem
  ([SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)); all provider calls
  are backend-mediated; cost transparency and billing-safety rules apply
  (NFR-COST-01/02).

### ADR-004 — Specialized try-on product, not generic image generator

- **Status:** Confirmed
- **Context:** Generic generators drift identity/garment; the product value
  is preservation.
- **Decision:** Product is a specialized fashion try-on studio with six
  defined task types; wearable Garment Virtual Try-On is separated from
  General Object Editing; arbitrary objects are never promised to be
  realistically wearable.
- **Consequences:** UI, defaults, capability routing, and quality criteria
  are preservation-first ([PRODUCT_VISION.md](PRODUCT_VISION.md),
  [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md)).

### ADR-005 — Design direction: modern minimalist monochrome

- **Status:** Confirmed
- **Context:** Premium fashion-studio feel; avoid generic AI-dashboard
  templates, excessive gradients, decorative clutter.
- **Decision:** Monochrome palette `#0A0A0A` / `#FFFFFF` / `#F2F2F0`, Inter
  for UI type, Instrument Serif italic for accents only, mobile-first.
  Mockup: [`../mockup/index.html`](../mockup/index.html).
- **Consequences:** [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) tokens are shared
  by Android and web; font licensing/loading handled per
  [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md).

### ADR-006 — Five-step roadmap with approval gates; Step 1 documentation only

- **Status:** Confirmed
- **Context:** Serious commercial product; blueprint before code.
- **Decision:** Steps: 1 Planning/Design, 2 Android Foundation, 3 AI
  Engine/Try-On Integration, 4 Advanced Studio + Web, 5 Hardening/Release.
  Step 1 creates documentation/design artifacts only — no application code,
  no fake AI results. Step 2 starts only on explicit user approval after
  the Step 1 completion report.
- **Consequences:** [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) gates;
  [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) exit criteria per step.

### ADR-007 — Human photos are private assets; consent and 18+ posture

- **Status:** Confirmed (product rule; legal review still required, § 3)
- **Context:** Provider terms require adult subjects and likeness consent;
  human references are sensitive personal assets.
- **Decision:** Explicit consent/age attestation before model upload;
  per-user isolation; signed-URL access; per-provider privacy disclosure;
  deletion actually deletes.
- **Consequences:** FR-AUTH-03/05, NFR-SEC-01…05;
  [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).

## 2. Proposed decisions (need approval/validation)

### ADR-101 — Backend stack: FastAPI + PostgreSQL + Redis/workers + S3 storage

- **Status:** Proposed (validate in Step 2 planning)
- **Context:** Shared backend for Android + web; async AI jobs; image
  storage; OpenAPI contracts.
- **Decision (proposed):** Python + FastAPI, PostgreSQL, Redis with
  background workers, S3-compatible object storage, REST + OpenAPI.
  Alternatives and trade-offs in
  [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md).
- **Consequences if accepted:** Python AI-ecosystem fit; worker-based job
  engine; managed Postgres/Redis/object storage deployment choices still
  open (§ 3).

### ADR-102 — FASHN AI as primary Garment Virtual Try-On provider

- **Status:** Proposed (validate in Step 3 with fidelity test set)
- **Context:** Research (2026-12-19, official docs): FASHN is purpose-built
  for try-on. `tryon-max` is Preview (wearables incl. shoes/bags/jewelry,
  up to 4K, 1–3 credits/image); `tryon-v1.6` is Stable but legacy (garments
  only, fixed 864×1296 processing, 1 credit/image); Agent Images is
  Experimental and recommended by FASHN for new projects despite schema
  risk. API credits $0.075/credit on-demand, no free API credits, failed
  requests not charged; 6 concurrent requests per organization.
- **Decision (proposed):** Primary try-on path = single-task endpoints
  (`tryon-max` for quality/wearables, `tryon-v1.6` for fast/cheap
  garment-only), because deterministic parameters and cost control fit
  BYOK. Agent Images is evaluated separately, not adopted by default.
- **Consequences:** Lifecycle risk (Preview/Legacy) explicitly accepted and
  monitored; per-credential queueing for concurrency cap; outputs persisted
  immediately (CDN 3-day / base64 60-min expiry); re-verify lifecycle and
  pricing at Step 3 start. See
  [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md),
  [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md).

### ADR-103 — Gemini/OpenAI positioned as general editing, not dedicated try-on

- **Status:** Proposed (product labelling rule; validate fidelity in Step 3)
- **Context:** Official docs: Gemini (Nano Banana) and OpenAI (GPT Image)
  are general multi-reference editing systems with no identity/garment
  preservation guarantee. Gemini outputs carry SynthID watermark; Gemini
  unpaid content may be used for product improvement/human review while
  paid content is not; OpenAI API data not used for training by default,
  abuse logs retained up to 30 days.
- **Decision (proposed):** Offer Gemini/OpenAI for Model Editing, General
  Object Editing, Background Editing, Image Enhancement, and clearly
  labelled experimental try-on attempts — never marketed as dedicated
  virtual try-on. Privacy copy differs per provider and Gemini paid/unpaid
  status.
- **Consequences:** Capability registry distinguishes `dedicated_try_on`
  vs `reference_image_editing`; cost estimation is range-based for
  token-priced OpenAI; moderation behaviour for fashion categories requires
  Step 3 validation.

### ADR-104 — Replicate as vetted-per-model secondary provider; exclude non-commercial models

- **Status:** Proposed (licence validation blocking for commercial use)
- **Context:** Replicate models are third-party. Verified examples:
  `prunaai/p-image-try-on` (multi-garment, per-garment pricing; licence
  **unverified**), `cuuupid/idm-vton` (**non-commercial only,
  CC BY-NC-SA 4.0**). API inputs/outputs/logs auto-removed after 1 hour; no
  verified explicit no-training commitment.
- **Decision (proposed):** Each Replicate model is a separately vetted
  capability (licence + pricing + pinned version + schema). IDM-VTON and
  any non-commercial model are excluded from commercial paths unless
  separately licensed. p-image-try-on adoption is blocked until licence is
  confirmed.
- **Consequences:** Registry stores licence class per model; UI labels
  restrictions; outputs downloaded immediately (1-hour window).

### ADR-105 — Google Cloud dedicated try-on model not in initial BYOK set

- **Status:** Proposed
- **Context:** Research found Google Cloud `virtual-try-on-001` (dedicated
  try-on, $0.06/image) but it needs Cloud project/billing/region/OAuth —
  not simple API-key BYOK — and lists deprecation 2026-09-14 / retirement
  2027-03-15.
- **Decision (proposed):** Exclude from initial provider set; revisit only
  if a successor model and BYOK-compatible auth appear.
- **Consequences:** Avoids building on a retiring, non-BYOK dependency;
  recorded so the option is not rediscovered as "missed".

### ADR-106 — Connection test must pass before provider is enabled

- **Status:** Proposed
- **Context:** Invalid keys/no billing discovered at generation time waste
  user trust; but tests must not silently spend credits (NFR-COST-01).
- **Decision (proposed):** Provider becomes selectable for generation only
  after a successful connection test using the cheapest safe provider call;
  where no free validation exists, test design needs explicit consent if it
  costs anything. Per-provider test method in
  [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md), *requires
  validation* where unverified.
- **Consequences:** Slight onboarding friction; far fewer first-generation
  failures (UF-01, UF-05).

### ADR-107 — Auth mechanism, notifications, language, hosting

- **Status:** Proposed (decide before/during Step 2)
- **Context:** Requirements are mechanism-agnostic (FR-AUTH-*).
- **Decision (proposed):** Decide and record: auth mechanism
  (email/password vs social vs passwordless), push notification provider
  and opt-in policy, v1 language = English with externalised strings,
  hosting/deployment target for backend + storage, analytics/crash
  reporting with credential/PII redaction.
- **Consequences:** Affects [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md),
  [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md),
  [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md).

### ADR-108 — No public share links or app watermark in v1

- **Status:** Proposed
- **Context:** Private human imagery; provenance watermarks are
  provider-side (e.g. SynthID) and must not be removed.
- **Decision (proposed):** Sharing = export/share-sheet only; no public
  URLs to private assets; app adds no watermark of its own in v1.
- **Consequences:** Simpler privacy model; revisit in Step 4 with explicit
  privacy review if sharing links are wanted.

## 3. Unresolved questions

Each item needs resolution by the owner step shown; until then, docs mark
the fact as *requiring validation* and implementation must not assume it.

| # | Question | Why it matters | Resolve by |
|---|---|---|---|
| Q-01 | FASHN: will `tryon-max` reach Stable, and what happens to legacy `tryon-v1.6`? Adopt Agent Images (Experimental) or not? | Primary try-on path stability/pricing | Step 3 start (re-verify official lifecycle) |
| Q-02 | FASHN model-discovery, balance/usage APIs, prediction cancellation, v1.6 input limits — verified? | Provider Manager features, cancel UX (FR-TRY-09), validation rules | Step 3 |
| Q-03 | Replicate `prunaai/p-image-try-on` licence/commercial terms and input limits? | Blocking for commercial use (ADR-104) | Before enabling model |
| Q-04 | Replicate no-training commitment / DPA position? Per-model data handling? | Privacy copy accuracy (NFR-SEC-05) | Step 3 / legal review |
| Q-05 | Gemini per-model rate limits (non-Nano-Banana-3), paid-log retention duration, Developer-API input size limits? | Queueing, privacy copy, validation | Step 3 |
| Q-06 | OpenAI per-model IPM/TPM for current image models, exhaustive input format/size table, Batch support for image edits? | Queueing, validation, async design | Step 3 |
| Q-07 | Moderation behaviour for legitimate fashion categories (swimwear, lingerie, fitted clothing) per provider? | Category availability, error UX | Step 3 test set |
| Q-08 | Identity/garment fidelity per provider/model/task on consented test set — which combinations are production-ready? | Core quality contract; no claims before measurement | Step 3 (method in [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md)) |
| Q-09 | Auth mechanism, hosting target, push provider, analytics/crash tooling? | Step 2 foundation choices (ADR-107) | Step 2 planning |
| Q-10 | Legal review: terms, privacy policy, consent/age posture, model-photo rights, generated-image rights per provider licence, app-store policy for AI/people imagery? | Release readiness | Before Step 5; draft earlier |
| Q-11 | Pricing/cost-estimate data source and update cadence for registry (manual curation vs provider APIs)? | Estimate accuracy (FR-TRY-05) | Step 3 |
| Q-12 | Data export mechanism/timeline and retention periods (jobs, results, deleted assets, backups)? | FR-AUTH-05, UF-12, [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) | Step 2–3 |
| Q-13 | Multi-garment outfit generation scope for v1 (single outfit image vs multi-input models)? | Studio UX, provider routing (FR-TRY-12) | Step 3 |
| Q-14 | Minimum Android version / device floor for budget-device target? | Performance testing matrix | Step 2 |
