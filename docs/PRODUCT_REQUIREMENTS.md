# Product Requirements — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 — Product Planning and Design Specification |

Related: [PRODUCT_VISION.md](PRODUCT_VISION.md) ·
[FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) ·
[USER_FLOWS.md](USER_FLOWS.md) ·
[ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) ·
[DECISION_LOG.md](DECISION_LOG.md)

## 1. How to read this document

- **FR-** = functional requirement, **NFR-** = non-functional requirement.
  IDs are stable; reference them in issues, tests, and acceptance checks.
- Priority: **Must** (required for the step that introduces the feature),
  **Should** (expected unless a recorded decision defers it), **Could**
  (optional enhancement). Step mapping is indicative; the authoritative
  sequence is [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md).
- **CONFIRMED** requirements come from product-owner decisions.
  **PROPOSED** requirements are Step 1 recommendations needing approval.
  Where a requirement depends on an unverified provider fact, it says
  *requires validation* and links to
  [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md).
- Behaviour detail (states, validation messages, edge cases) lives in
  [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md); this document states
  *what* must be true, not pixel-level *how*.

## 2. Scope summary

In scope (v1 across Steps 2–5): Android app (Kotlin/Compose), shared
backend, BYOK provider system, Model Studio, Product Studio, AI Try-On
Studio, Provider Manager, Gallery/History, Settings, six AI task types
(Garment Virtual Try-On, Product-to-Model, Model Editing, General Object
Editing, Image Enhancement, Background Editing), future web client on the
same backend.

Out of scope (v1): see [PRODUCT_VISION.md](PRODUCT_VISION.md) § 7 Non-goals.

## 3. Functional requirements

### 3.1 Account, authentication, onboarding

| ID | Requirement | Priority |
|---|---|---|
| FR-AUTH-01 | Users can create an account and sign in; all user data (models, products, projects, jobs, results, credentials) is isolated per authenticated user. No user can access another user's assets by ID guessing or API manipulation. | Must |
| FR-AUTH-02 | Onboarding explains the product in ≤3 screens: what it does, BYOK (own provider keys, own provider billing), and privacy/consent expectations. Skippable after first screen; never blocks sign-in. | Must |
| FR-AUTH-03 | The user must attest they have the right/consent to use uploaded human photos and that depicted persons are adults (18+), before first model upload and in account terms. Provider terms require 18+ posture (FASHN, Gemini) and consent for likeness use (OpenAI) per [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md). | Must |
| FR-AUTH-04 | Users can sign out; signing out removes local cached private images/tokens from the device. | Must |
| FR-AUTH-05 | Users can delete their account, which deletes models, products, projects, jobs, results, and stored provider credentials, subject only to the retention rules in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md). Deletion is confirmed with explicit warning and is irreversible. | Must |
| FR-AUTH-06 | Session expiry mid-task (e.g. during generation monitoring) must not lose the job; after re-authentication the job and result are visible in Gallery/History. | Must |

Auth mechanism (email/password vs social vs passwordless) is **PROPOSED** in
[SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) /
[DECISION_LOG.md](DECISION_LOG.md); the requirements above hold regardless.

### 3.2 Home Dashboard

| ID | Requirement | Priority |
|---|---|---|
| FR-HOME-01 | Home shows: recent projects, recent generations, quick-start try-on entry, total generation statistics, connected AI providers, and quick access to Model and Product libraries. | Must |
| FR-HOME-02 | Quick-start try-on goes directly to AI Try-On Studio with the user's default provider/model preselected when available. | Must |
| FR-HOME-03 | If no provider is connected, Home shows a clear setup call-to-action to AI Provider Manager instead of a dead Generate path. | Must |
| FR-HOME-04 | Statistics reflect the user's own data only (generations total, models, products, providers connected) and update after each completed job. | Should |
| FR-HOME-05 | Empty states (no models/products/generations yet) explain the next action and link to it; no blank screens. | Must |

### 3.3 Model Studio (Human Models)

| ID | Requirement | Priority |
|---|---|---|
| FR-MODEL-01 | Users can create multiple Human Models, each with name and optional description. Male and female models are supported; gender presentation is user-supplied metadata, never inferred by the system for gating features. | Must |
| FR-MODEL-02 | Model reference images can be added from device gallery and camera capture. A model can hold multiple reference photos, each tagged full-body, half-body, or portrait. | Must |
| FR-MODEL-03 | Users can replace and delete individual reference images, and delete a whole model. Deleting a model does not delete past generation results, but results keep a tombstone reference ("model deleted") rather than a broken link. | Must |
| FR-MODEL-04 | Uploads are validated before acceptance (format, size, dimensions, decodability) with specific, actionable error messages. Validation rules: [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md). | Must |
| FR-MODEL-05 | Image quality guidance is shown at upload (full body visible, plain background preferred, good light, one person) because input quality drives identity preservation. Guidance is advisory except hard validation failures. | Should |
| FR-MODEL-06 | A model can be selected for generation from Model Studio and from within AI Try-On Studio. | Must |
| FR-MODEL-07 | Model images are private assets: served only to the owning user via short-lived signed URLs; never public by default. | Must |
| FR-MODEL-08 | The system warns (does not silently proceed) when a selected reference is portrait-only but the task/provider needs body visibility (e.g. full garment try-on), where that constraint is known. | Should |

### 3.4 Product Studio (Products)

| ID | Requirement | Priority |
|---|---|---|
| FR-PROD-01 | Users can create multiple Products with name, description, colour metadata, and category. Categories: T-shirts, Shirts, Jackets, Sweaters, Hoodies, Trousers, Jeans, Shorts, Skirts, Dresses, Suits, Shoes, Bags, Accessories, Jewelry, Other objects. | Must |
| FR-PROD-02 | A product can hold multiple reference images tagged front, back, or side. Users can replace/delete images and delete the product (results keep tombstone reference as in FR-MODEL-03). | Must |
| FR-PROD-03 | Each category maps to allowed task types. Wearable categories (garments, shoes, wearable accessories) may use Garment Virtual Try-On where the selected provider/model supports that category; non-wearable/other objects route to General Object Editing. The UI must not offer a task the selected provider/model cannot perform. Category→task→provider mapping: [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md). | Must |
| FR-PROD-04 | Product photo guidance is shown (whole item visible, flat-lay or on-model noted, avoid cropping logos/patterns). Where a provider distinguishes flat-lay vs on-model garment photos (e.g. FASHN v1.6 `garment_photo_type`), the product metadata captures it or defaults to provider auto-detection. | Should |
| FR-PROD-05 | Products can be organised/searched/filtered by category and name. | Should |
| FR-PROD-06 | Product images follow the same privacy rule as model images (FR-MODEL-07). | Must |

### 3.5 AI Try-On Studio (generation workspace)

| ID | Requirement | Priority |
|---|---|---|
| FR-TRY-01 | The studio workflow is: select human model → select product → preview both references → select AI provider → select supported AI model → configure parameters → optional instructions → generate → monitor progress → preview result → save/export. | Must |
| FR-TRY-02 | Only providers the user has connected and enabled, and only models whose registered capabilities support the chosen task type and product category, are selectable. Unsupported combinations are disabled with a reason, never silently substituted. | Must |
| FR-TRY-03 | Generation parameters exposed are those the selected provider/model actually supports (e.g. quality/resolution, aspect ratio, number of images, seed where supported), presented in product language. Provider-specific parameters are retained per adapter; the common UI must not invent parameters a provider does not have. See [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md). | Must |
| FR-TRY-04 | Optional free-text instructions are supported only where the provider/model accepts them, with guidance that instructions adjust styling/scene, not redesign the garment or change identity. | Must |
| FR-TRY-05 | Before generation, the user sees an estimated cost when the provider's pricing model permits estimation (fixed-credit providers: exact credits; token-priced providers: labelled estimate/range). If estimation is impossible, the UI says so instead of showing a fabricated number. | Must |
| FR-TRY-06 | Generation is asynchronous: submitting creates a Generation Job; the user can leave the screen, keep using the app, and be notified on completion/failure. Job states and UI states (validating, queued, generating, completed, failed, cancelled) are defined in [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md). | Must |
| FR-TRY-07 | Failed generations show a human-readable reason mapped from provider errors (validation, pose not detected, moderation blocked, out of credits, rate/concurrency limit, provider outage, timeout) and whether retry makes sense. Raw provider error payloads are never dumped on the user, but a job ID is available for support. | Must |
| FR-TRY-08 | Retry/regenerate reuses the same model+product+settings (editable before resubmitting) and creates a new job; it never overwrites the previous result. Automatic retries that could re-bill the user's provider account follow the policy in [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) § Retry and billing safety. | Must |
| FR-TRY-09 | Cancellation is offered while a job is queued/generating. Where the provider supports cancellation, it is propagated; where it does not (*requires validation* per provider — e.g. no FASHN single-task cancel endpoint was verified), cancellation is client-side abandonment: the job is marked cancelled, late results are ignored/discarded, and the UI does not promise the provider stopped billing. | Must |
| FR-TRY-10 | Results preview supports before/after comparison (original model photo vs result), zoom, and save/export (FR-GAL-04). | Must |
| FR-TRY-11 | The studio supports all six task types with task-appropriate inputs (e.g. Product-to-Model needs no human model; Background Editing needs one image + background choice/instruction). Task selection is explicit; the app never guesses a task that changes identity semantics. | Must |
| FR-TRY-12 | Multi-garment/outfit generation is offered only where the selected provider/model verifiably supports multiple garment inputs (e.g. certain Replicate models); otherwise the UI guides the user to a single whole-outfit product image or sequential generations. *Requires validation* per model. | Should |

### 3.6 AI Provider Manager (BYOK)

| ID | Requirement | Priority |
|---|---|---|
| FR-PROV-01 | Users can add a provider from the supported provider list, enter API credentials, and save them. Credentials are transmitted only to the backend over TLS, encrypted at rest, isolated per user, and never returned to any client in readable form (masked hint only, e.g. last 4 characters). | Must |
| FR-PROV-02 | Users can test a connection before relying on it. A test validates the credential against the provider with the cheapest safe call the provider supports, and reports success/failure with a specific reason (invalid key, no billing/credits, model access denied, network). The exact test call per provider is defined in [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md); where a provider has no free validation call, the test design must not silently spend user credits — *requires validation*. | Must |
| FR-PROV-03 | Supported models per provider come from the Model Capability Registry (curated, versioned), augmented by provider model-discovery APIs only where officially available (*requires validation* — e.g. no FASHN discovery API was verified; Replicate search API is beta). Discovered models are not auto-enabled for try-on without capability vetting. | Must |
| FR-PROV-04 | Users can select default provider/model per task type, enable/disable a provider, and remove credentials. Removing credentials does not delete past jobs/results; jobs that need the credential afterwards fail with a clear reason. | Must |
| FR-PROV-05 | Each provider/model shows capability labels (task types supported, Verified/Preview/Experimental status, licence restrictions such as non-commercial-only) and privacy summary (retention/training) before first use. Non-commercial-only models are excluded from commercial paths and labelled; they are never presented as equivalent to commercial models. | Must |
| FR-PROV-06 | Usage tracking: per-job provider, model, credits/tokens/cost where the provider reports them (e.g. FASHN credits-used header, OpenAI usage object), aggregated per provider in Provider Manager. Where the provider does not report usage, the app shows its own estimate labelled as estimate. | Should |
| FR-PROV-07 | Provider-specific errors (auth, credits, rate limit, concurrency, moderation) are mapped to consistent product error categories with provider detail available in job diagnostics. | Must |
| FR-PROV-08 | Guided setup help per provider: where to get a key, billing prerequisites (e.g. FASHN API has no free credits, minimum credit purchase; Gemini image models are paid-tier), and common pitfalls. Content must match [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) and be re-verified at Step 3. | Should |
| FR-PROV-09 | API keys never appear in frontend requests to providers (all provider calls are backend-mediated), application logs, analytics, or crash reports. | Must |

### 3.7 Gallery and History

| ID | Requirement | Priority |
|---|---|---|
| FR-GAL-01 | Gallery lists all generation results with thumbnails, newest first, with pagination/lazy loading. | Must |
| FR-GAL-02 | Results can be searched/filtered by project, model, product, provider, task type, and date; favourites can be marked and filtered. | Should |
| FR-GAL-03 | Result detail shows before/after comparison, full metadata (model, product, provider, model, task type, parameters, instructions, cost/usage, timestamps, job ID), and actions: regenerate, export, delete, add to project. | Must |
| FR-GAL-04 | Download/export saves the full-resolution result to the device (and share sheet). Export uses the persisted result in our storage, never an expiring provider URL. | Must |
| FR-GAL-05 | Users can organise results/jobs into Projects (create, rename, delete project; deleting a project does not delete results unless explicitly chosen). | Should |
| FR-GAL-06 | Deleting a result deletes the stored image and metadata per retention rules; deletion is confirmed and irreversible. | Must |
| FR-GAL-07 | History includes failed/cancelled jobs with reasons, so billing questions ("was I charged?") can be answered from job records. | Should |

### 3.8 Settings

| ID | Requirement | Priority |
|---|---|---|
| FR-SET-01 | Settings include: account/profile, AI providers (link to Provider Manager), default AI model per task type, image quality preferences, storage preferences, privacy controls, generation defaults, application information (version, licences, support). | Must |
| FR-SET-02 | Privacy controls include: data export request, account/data deletion (FR-AUTH-05), and per-provider privacy summaries. Retention defaults are defined in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md). | Must |
| FR-SET-03 | Generation defaults (quality, aspect ratio, provider/model) prefill the Try-On Studio and can be overridden per generation. | Should |
| FR-SET-04 | Storage preferences include upload behaviour (e.g. Wi-Fi-only original uploads) and local cache clearing. | Could |

### 3.9 Notifications and background behaviour

| ID | Requirement | Priority |
|---|---|---|
| FR-NOTIF-01 | The user is notified when a generation completes or fails while they are elsewhere in the app; push notification when the app is backgrounded is **PROPOSED** (permission-gated, opt-in). | Should |
| FR-NOTIF-02 | Uploads and generation monitoring survive network interruption: uploads resume or fail with retry; job status is recovered from the backend on reconnect (job recovery), never dependent on the client staying connected. | Must |

## 4. Non-functional requirements

### 4.1 Quality (fidelity)

| ID | Requirement | Priority |
|---|---|---|
| NFR-QUAL-01 | Identity preservation, garment preservation (colour/texture/pattern/logo), proportions, and fit are evaluated with the test-set method in [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) before any provider/model/task combination is labelled production-ready. No fidelity claim is made in-product beyond measured results. | Must |
| NFR-QUAL-02 | Output resolution options reflect real provider capability (e.g. FASHN Try-On Max up to 4K; v1.6 fixed 864×1296 processing; Gemini up to 4K/8K by model; OpenAI ≈4K cap). The UI must not offer resolutions the selected model cannot produce, nor upscale-and-label as native. Image Enhancement upscaling is labelled as enhancement. | Must |

### 4.2 Performance

| ID | Requirement | Priority |
|---|---|---|
| NFR-PERF-01 | The Android app remains responsive (no UI freezes) during upload, generation monitoring, and gallery browsing on budget/mid-range devices. Heavy inference is always remote. Targets and methods: [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md), measurable criteria in [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md). | Must |
| NFR-PERF-02 | Images are compressed/resized client-side before upload within quality floors defined in [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md); originals handling follows user storage preference. | Must |
| NFR-PERF-03 | Gallery and libraries use pagination, thumbnails, and caching; memory use is bounded when scrolling large libraries. | Must |

### 4.3 Reliability

| ID | Requirement | Priority |
|---|---|---|
| NFR-REL-01 | Every generation job reaches a terminal state (completed / failed / cancelled) or a visible stuck-state escalation; no job remains "generating" forever. Timeouts, polling/webhook reconciliation, and recovery are defined in [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md). | Must |
| NFR-REL-02 | Provider outputs are downloaded and persisted to our object storage immediately on completion, before provider expiry (verified windows include FASHN CDN 3 days / base64 60 minutes single-task; Replicate API outputs removed after 1 hour). Provider URLs are never treated as storage. | Must |
| NFR-REL-03 | Backend operations that spend user provider credits are idempotent from the client's perspective: double-taps, retries, and reconnects must not create duplicate billed generations. | Must |
| NFR-REL-04 | Per-credential queueing/throttling respects provider limits (e.g. FASHN 6 concurrent per organization; Gemini per-project tier limits; OpenAI per-organization/project limits) so one user's burst does not produce avoidable provider errors or affect other users. | Must |

### 4.4 Security and privacy

| ID | Requirement | Priority |
|---|---|---|
| NFR-SEC-01 | Credentials encrypted at rest with per-user isolation; decryption only in backend worker context at provider-call time; keys never in client, logs, analytics, crash reports, or error messages. Design: [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md). | Must |
| NFR-SEC-02 | All client↔backend and backend↔provider traffic over TLS; signed URLs short-lived; upload validation prevents malicious file abuse (type sniffing, size caps, decompression limits). | Must |
| NFR-SEC-03 | Authorization checked on every asset access (model/product/result/credential/job) against the authenticated user. | Must |
| NFR-SEC-04 | Rate limiting and abuse prevention on auth, upload, and generation endpoints; generation additionally bounded by the user's own provider limits/credits. | Must |
| NFR-SEC-05 | Provider data-sharing is disclosed per provider before first use, including training use and retention differences (e.g. Gemini unpaid vs paid; OpenAI no-training-by-default with abuse-log retention; FASHN no-training without opt-in but request records retained; Replicate 1-hour API data removal, no verified no-training commitment). Copy must match [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) and be re-verified before release. | Must |

### 4.5 Usability, accessibility, localisation readiness

| ID | Requirement | Priority |
|---|---|---|
| NFR-UX-01 | Design follows [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md): modern minimalist monochrome, Inter + Instrument Serif italic accents, consistent components across Android and future web. | Must |
| NFR-UX-02 | Accessibility: touch targets ≥48dp, text scaling support, sufficient contrast in monochrome palette, screen-reader labels for image actions and generation state, reduced-motion respect. Detail: [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md). | Must |
| NFR-UX-03 | All user-facing strings are externalised for future localisation; v1 language is English (**PROPOSED**, confirm in [DECISION_LOG.md](DECISION_LOG.md)). Dates/numbers/currency formatted per locale. | Should |

### 4.6 Maintainability and extensibility

| ID | Requirement | Priority |
|---|---|---|
| NFR-EXT-01 | Adding a new AI provider = new adapter + capability registry entries + Provider Manager metadata; no changes to studio UI flow, job lifecycle, or gallery. Verified by the adapter contract in [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md). | Must |
| NFR-EXT-02 | Provider model IDs, pricing tables, and capability flags are configuration/registry data that can be updated without an app release where feasible, because provider lifecycle churn is expected. | Should |
| NFR-EXT-03 | Backend APIs are versioned and documented via OpenAPI; Android and web consume the same contracts ([API_SPECIFICATION.md](API_SPECIFICATION.md)). | Must |

### 4.7 Cost and billing integrity

| ID | Requirement | Priority |
|---|---|---|
| NFR-COST-01 | The product never spends a user's provider credits without an explicit user generation action (or a user-confirmed retry). Connection tests, model discovery, and health checks must be free or explicitly consented if they cost. | Must |
| NFR-COST-02 | Per-job cost/usage records are retained for user billing questions and provider dispute support, per retention rules. | Should |

## 5. Constraints and assumptions

**CONFIRMED constraints**

- Android first (Kotlin, Jetpack Compose, Clean Architecture + MVVM); web
  later (Next.js + TypeScript) on the same backend.
- BYOK modular providers; initial candidates FASHN AI, Gemini, OpenAI,
  Replicate.
- Documentation-only Step 1; Step 2 gated on explicit user approval.
- Design direction: modern minimalist monochrome, Inter + Instrument Serif
  italic accents; mockup at [`../mockup/index.html`](../mockup/index.html).

**PROPOSED (validate/approve before or during implementation)**

- Backend stack: Python/FastAPI + PostgreSQL + Redis/workers +
  S3-compatible storage + REST/OpenAPI
  ([BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)).
- Auth mechanism, push notifications, v1 language, hosting/deployment
  target, and analytics approach — see
  [DECISION_LOG.md](DECISION_LOG.md).

**Assumptions requiring validation**

- Provider capabilities/pricing/limits as researched 2026-12-19 remain
  broadly valid at Step 3; re-verification is a Step 3 entry task.
- Users can obtain provider API keys and billing (BYOK friction is a known
  risk; guided setup FR-PROV-08 mitigates).
- Fidelity achievable with dedicated try-on models meets commercial
  expectations for at least the core garment categories; proven only by the
  Step 3 test set, not assumed.
