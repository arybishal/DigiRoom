# Feature Specification — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 — Product Planning and Design Specification |

Related: [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) ·
[USER_FLOWS.md](USER_FLOWS.md) ·
[SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) ·
[AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) ·
[AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md)

This document defines feature behaviour: inputs, validation, states, and
edge cases for each module. Requirement IDs (FR-/NFR-) refer to
[PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md). Screen layouts and
wireframes are in [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md);
visual design tokens in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md).

## 1. Global behaviour rules

1. **No fake functionality.** A control that cannot work in the current
   state is disabled with a visible reason or hidden by a recorded product
   decision — never a button that pretends to work.
2. **Every list has four states:** loading (skeleton, not spinner-only),
   content, empty (with next action), error (with retry). Every generation
   surface additionally has the job states in § 6.3.
3. **Destructive actions confirm** (delete model/product/result/project,
   remove credentials, delete account) and state consequences, including
   what is *not* deleted.
4. **Offline behaviour:** libraries and gallery show cached thumbnails with
   an offline indicator; uploads/generation queue or fail with retry;
   nothing is silently lost. Job status reconciles from backend on
   reconnect (FR-NOTIF-02).
5. **Private images** are always fetched via short-lived signed URLs;
   expired URL → transparent refresh, never a broken-image icon as final
   state.
6. **Errors are categorised** (validation, auth, credits, rate limit,
   moderation, provider, network, unknown) with human copy per category and
   a job/support ID where relevant (FR-TRY-07, FR-PROV-07).

## 2. Onboarding and account

- Onboarding: ≤3 screens (value, BYOK explanation, privacy/consent),
  skip available, shown once per account (FR-AUTH-02). Consent/age
  attestation (FR-AUTH-03) is a distinct, explicit checkbox/step — not
  pre-ticked, not bundled into generic terms acceptance.
- Sign-in/sign-up validation: inline field errors, no account-existence
  leakage in error copy, rate-limited attempts (NFR-SEC-04).
- First-run checklist on Home until complete: connect provider → add model
  → add product → first generation. Each item deep-links to the right
  screen. Checklist disappears when complete or dismissed after completion
  of at least the provider step (**PROPOSED** dismissal rule).

## 3. Home Dashboard

Features (FR-HOME-01…05):

- Header: greeting, account avatar → Settings.
- Quick-start card: "New try-on" → AI Try-On Studio. If no provider
  connected, card becomes provider-setup CTA (FR-HOME-03). If provider
  connected but no model/product exists, CTA routes to the missing library
  first with explanation.
- Statistics row: total generations, models, products (user's own data).
  Tapping a stat opens the corresponding library/gallery filter.
- Recent generations: horizontal thumbnail strip (latest ≤10), tap → result
  detail; "See all" → Gallery.
- Recent projects: latest projects with result counts; tap → project view.
- Connected providers: chips with status (connected/enabled/disabled/error);
  tap → Provider Manager. A provider in error state (e.g. last test failed,
  out of credits reported) is visually distinct.
- Edge cases: brand-new account (all empty states + checklist); provider
  disconnected after generations exist (history still visible); very large
  libraries (home never loads full libraries, only recents + counts).

## 4. Model Studio

### 4.1 Model list

- Grid of model cards: primary reference thumbnail, name, reference count,
  coverage tags present (full-body/half-body/portrait).
- Search by name; filter by coverage tag. Sort: recently used (default),
  name, recently added (**PROPOSED** default).
- Empty state: explanation + "Add model" (gallery/camera) + photo guidance
  summary.

### 4.2 Create / edit model

- Fields: name (required, 1–80 chars), description (optional, ≤500 chars).
- Reference images: add from gallery or camera; each image gets a coverage
  tag (full-body / half-body / portrait) chosen by user; one image is
  primary (used as card thumbnail and default generation reference).
- Upload pipeline: client-side validation + compression
  ([IMAGE_PROCESSING.md](IMAGE_PROCESSING.md)) → background upload with
  progress → server validation → ready. Failed upload shows reason + retry;
  a model can be saved as draft with zero ready images but cannot be used
  for generation until ≥1 ready reference exists.
- Replace image: new upload replaces reference; old image deleted per
  retention rules; past results unaffected.
- Delete image / delete model: confirmation; model deletion tombstones
  result references (FR-MODEL-03).
- Guidance panel (FR-MODEL-05): one person, full body visible for garment
  try-on, plain background, even light, no heavy filters, consent reminder.

### 4.3 Model detail

- All references with tags, primary selection, edit/delete, "Use in
  try-on" → Studio preselected, generation history for this model
  (filtered Gallery).

## 5. Product Studio

### 5.1 Product list

- Grid of product cards: primary image, name, category, view tags present
  (front/back/side).
- Search by name; filter by category (FR-PROD-01 list) and task-relevant
  grouping (wearable vs object). Sort as Model Studio.

### 5.2 Create / edit product

- Fields: name (required), description (optional), category (required,
  single-select from FR-PROD-01 list), colour metadata (optional,
  user-entered colour name(s); no automatic colour extraction promised in
  v1), garment photo type where relevant (flat-lay / on-model / auto —
  captured because some providers use it, FR-PROD-04).
- Reference images: front (expected), back, side; multiple images allowed;
  primary image selection; replace/delete as Model Studio.
- Category determines allowed task types (FR-PROD-03):
  - Garments (T-shirts, Shirts, Jackets, Sweaters, Hoodies, Trousers,
    Jeans, Shorts, Skirts, Dresses, Suits): Garment Virtual Try-On,
    Product-to-Model, Background Editing, Image Enhancement.
  - Shoes, Bags, Accessories, Jewelry: Garment Virtual Try-On **only** where
    the selected provider/model verifiably supports that wearable category
    (e.g. FASHN Try-On Max lists shoes/hats/jewelry/bags; v1.6 does not);
    otherwise General Object Editing, Product-to-Model where supported,
    Background Editing, Image Enhancement.
  - Other objects: General Object Editing, Background Editing, Image
    Enhancement. Never Garment Virtual Try-On.
  The authoritative mapping is data in the Model Capability Registry
  ([AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md)), not hard-coded
  UI logic; the table above is the product rule the registry encodes.
- Guidance panel: whole item in frame, logos/patterns unobstructed, plain
  background preferred, true colour lighting, front view first.

### 5.3 Product detail

- References, metadata, edit/delete, "Use in try-on", generation history
  for this product.

## 6. AI Try-On Studio

### 6.1 Setup state

Layout order (mobile): task type selector → model selector → product
selector → reference previews → provider/model selector → parameters →
optional instructions → cost estimate → Generate.

- **Task type** defaults to Garment Virtual Try-On. Changing task type
  re-validates inputs (e.g. Product-to-Model hides model requirement;
  Background Editing requires one source image). Inputs that become invalid
  are kept but marked, not silently discarded.
- **Model/product selectors** open library pickers with search; selected
  reference image can be changed (which reference photo to use) without
  leaving the studio.
- **Provider/model selector** lists connected+enabled providers and their
  registry models filtered by task type + product category capability
  (FR-TRY-02). Each option shows: capability label, lifecycle status
  (Verified / Preview / Experimental), licence restriction if any, and
  cost basis (credits/token estimate). Disabled options show reason
  (e.g. "Does not support shoes", "Non-commercial licence — excluded",
  "Provider disabled").
- **Parameters** are capability-driven (FR-TRY-03): quality/resolution,
  aspect ratio, number of images, seed (advanced, collapsed), and
  provider-specific options only where registered. Defaults come from
  Settings generation defaults (FR-SET-03), clamped to model capability.
- **Instructions** field only when model accepts prompt/instructions
  (FR-TRY-04), with placeholder guidance and character limit from registry.
- **Validation summary:** Generate is disabled until required inputs are
  present and compatible; tapping disabled Generate (or an inline checklist)
  explains exactly what is missing (model, product, provider, incompatible
  category, portrait-only reference warning FR-MODEL-08).
- **Cost estimate** (FR-TRY-05) updates with provider/model/parameters/
  image count. Fixed-credit: exact credits (+ currency equivalent only if
  registry pricing is current and labelled with date). Token-priced:
  labelled estimate range. Unknown: "Cost depends on provider usage;
  recorded after generation."

### 6.2 Submitting

- Tap Generate → client validation → job creation (idempotency key per
  submission intent, NFR-REL-03) → progress state. Double-tap cannot create
  two jobs.
- If submission fails before job creation (network/auth/validation), user
  stays in setup with inputs intact and a specific error.

### 6.3 Generation progress state

Job states (backend lifecycle in
[AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md); UI mapping):

| Job state | UI |
|---|---|
| Validating / uploading inputs | "Preparing images…" with upload progress where applicable |
| Queued (our queue or provider queue) | "Queued — waiting for provider capacity" + position/time hint only if known; never fabricate ETA |
| Generating (provider processing) | Progress indicator + stage text; percentage only if provider reports real progress, otherwise indeterminate with elapsed time |
| Completed | Result preview (§ 6.4) |
| Failed | Reason category + retry guidance (§ 6.5) |
| Cancelled | Cancelled confirmation; inputs preserved for re-run |

- User may leave; job continues; completion/failure notified (FR-NOTIF-01);
  returning to Studio/Gallery shows current state (job recovery).
- Cancel action per FR-TRY-09, with honest copy about provider-side
  billing where cancellation cannot be propagated.

### 6.4 Result state

- Before/after comparison slider (original model reference vs result),
  pinch zoom, full-screen view.
- Metadata chips: provider/model, task type, quality/aspect, cost/usage
  when known.
- Actions: Save/Export, Regenerate (same inputs, editable), Variation
  (same inputs, new seed where supported), Add to project, Favourite,
  Delete, New try-on.
- Multiple images (num_images > 1): swipeable results, each individually
  exportable/favouritable/deletable.
- Fidelity feedback (**PROPOSED**): optional "Identity preserved? Garment
  accurate?" thumbs feedback stored with job for quality monitoring; never
  blocks export.

### 6.5 Failure and retry

Error categories and retry policy:

| Category | Examples | Retry guidance |
|---|---|---|
| Input validation | Image too small, wrong format, aspect out of range | Fix input; no auto-retry |
| Pose/body not detected | Provider pose error | Suggest full-body reference; manual retry |
| Moderation blocked | Provider policy block | Explain plainly, no retry with same inputs, no policy-circumvention advice |
| Auth / credential | Invalid/revoked key | Route to Provider Manager; retry after fix |
| Credits / billing | Out of provider credits | Route to provider billing help; retry after top-up |
| Rate / concurrency limit | Provider 429 | Auto-requeue with backoff within job (no extra billing), or manual retry |
| Provider outage / timeout | 5xx, job timeout | Manual retry; auto-retry only if provider confirms no charge for failed attempt |
| Unknown | Unmapped provider error | Manual retry; job ID for support |

**Retry and billing safety (normative):** automatic retry is allowed only
when it cannot double-bill: (a) failure occurred before provider accepted
the job, (b) provider documents failed requests are not charged (verified
for FASHN; *requires validation* per other providers), or (c) the retry is
a status poll, not a new generation. Otherwise retry requires explicit
user action with cost estimate shown again (NFR-COST-01).

## 7. AI Provider Manager

- Provider list: all supported providers with status — Not connected /
  Connected (enabled) / Connected (disabled) / Error (last test or job
  failed auth/credits). Each shows capability summary and privacy summary
  link (FR-PROV-05).
- Add/connect flow: provider detail (what it is good for, task types,
  pricing basis, privacy summary, setup help FR-PROV-08) → credential entry
  (masked input, paste support, no autocomplete persistence) → save →
  connection test (FR-PROV-02) → model selection/defaults → done.
  Credential entry screens warn: keys are encrypted server-side, never
  shown again, revocable by removing here and rotating at provider.
- Connection test results: success (models available listed), or specific
  failure (invalid key / billing not set up / model access denied /
  network) with next action. Test must not spend credits silently
  (FR-PROV-02, NFR-COST-01).
- Model management per provider: registry models with capability/lifecycle/
  licence labels; set default per task type; models requiring validation
  are marked and excluded from defaults until validated.
- Enable/disable toggle; remove credentials (confirmation; explains past
  results remain, future jobs need reconnection).
- Usage section: per-provider job count and recorded credits/tokens/cost
  (FR-PROV-06), labelled actual vs estimate.
- Edge cases: key valid but no billing (Gemini paid-tier, FASHN credit
  purchase), key valid but model access denied (OpenAI org/project access),
  provider deprecated a model in user's defaults (prompt to choose
  replacement; never silently switch billed model).

## 8. Gallery and History

- Grid with thumbnails, newest first, paginated (FR-GAL-01); filters:
  project, model, product, provider, task type, favourites, date
  (FR-GAL-02). Active filters visible and clearable.
- Result detail as § 6.4 plus full metadata (FR-GAL-03) and job history
  link.
- Projects: list, create/rename/delete, project detail (results grid +
  counts), add/remove results (FR-GAL-05).
- History view: all jobs including failed/cancelled with reason and
  cost/usage (FR-GAL-07); tap failed job → setup prefilled for retry where
  sensible.
- Export: full-resolution download + share (FR-GAL-04); export progress for
  large files; exported filename includes date/task (no personal data).
- Delete result: confirmation, irreversible (FR-GAL-06); bulk delete
  (**PROPOSED**, Step 4).

## 9. Settings

Sections (FR-SET-01…04): Account & profile; AI Providers (→ Provider
Manager); Default provider/model per task type; Generation defaults
(quality, aspect ratio); Image quality & storage (upload compression,
Wi-Fi-only originals, cache size + clear); Privacy (provider privacy
summaries, data export, delete account/data); Notifications (opt-in
toggles); About (version, open-source licences, support contact, terms/
privacy policy links).

- Changing defaults never alters existing jobs/results.
- Delete account flow: explanation of what is deleted and retention
  exceptions → explicit confirmation (type-to-confirm or equivalent
  **PROPOSED**) → deletion → signed out. See
  [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).

## 10. Cross-cutting feature rules

- **Search** is name/metadata search in v1; no image-content search
  promised.
- **Sharing** is export/share-sheet of the user's own result; no public
  links to private assets in v1 (**PROPOSED**; public share links need a
  separate privacy decision in [DECISION_LOG.md](DECISION_LOG.md)).
- **Watermarks/provenance:** where a provider embeds provenance/watermark
  (e.g. Gemini SynthID), the app does not remove it and discloses it in
  provider info. The app adds no watermark of its own in v1 (**PROPOSED**).
- **Accessibility** per NFR-UX-02 on every feature above: labels, focus
  order, contrast, target size, text scaling, reduced motion.
