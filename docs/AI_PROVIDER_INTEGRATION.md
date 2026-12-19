# AI Provider Integration (BYOK)

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only)
- **Related:** [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md)

**Confirmed:** Bring Your Own Key — users connect their own AI providers
with personal API credentials; modular provider system; never expose API
keys in frontend requests, application logs, or crash reports; credentials
encrypted and isolated by authenticated user. Provider facts below are
from [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) (official sources,
2026-12-19); anything else is labelled **Proposed** or **Unverified**.

---

## 1. BYOK lifecycle (all providers)

### 1.1 Add provider

1. User picks a provider from the registry-driven list (FASHN AI, Google
   Gemini, OpenAI, Replicate at launch; more later without app rewrite).
2. UI explains, before any key entry: what the provider is good for
   (dedicated try-on vs general editing), that usage is billed to the
   user's own provider account, where to create a key (official dashboard
   link), and the provider's privacy summary (training/retention) with a
   link to full detail.
3. User pastes the credential into a masked field. The client sends it
   once, over TLS, to our backend; it is encrypted at rest immediately
   (see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)) and never
   returned to any client again — only a masked hint (e.g. last 4
   characters) and metadata are ever shown.
4. Connection test runs (§1.2). On success the credential becomes
   `connected`; on failure the user sees a mapped, actionable error and
   may correct or discard. A credential that has never passed a test is
   not used for generation.

### 1.2 Test connection

- Purpose: prove the credential authenticates, and where possible that
  the intended models are accessible (model access can differ from
  account tier — explicitly true for OpenAI).
- Method per provider (§2): cheapest safe authenticated probe the
  provider supports. Where no zero/low-cost probe is verified, the test
  is honestly labelled: format check + authentication check if available,
  with full proof only on first generation. We never run a paid generation
  as a "test" without telling the user it may cost money.
- Test results record: timestamp, outcome, mapped error, and any
  account hints the provider returns (tier/limits) — never the key.
- Re-test is available manually and is triggered automatically after
  credential replacement; repeated auth failures mark the credential
  `invalid` and pause its queued jobs with a user notification.

### 1.3 Model discovery and defaults

- Where a real discovery API exists, models may be listed live
  (Replicate model search API is **beta**; treat results as advisory).
  Where it does not (FASHN discovery **Unverified**; Gemini/OpenAI model
  lists are documentation-driven for our purposes), the Model Capability
  Registry supplies the list. UX must not claim "live discovery" when the
  list is registry-driven.
- Only registry-approved models are selectable for generation, even if
  discovery shows more — capability, licence, pricing, and privacy must
  be vetted first (e.g. non-commercial Replicate models never appear as
  commercial options).
- Defaults: user selects a default provider + model per task type (or one
  global default); defaults are pre-selected in Try-On Studio but always
  visible and changeable before generating. Deprecated models are removed
  from defaults automatically when their registry lifecycle changes, with
  an in-app notice.

### 1.4 Enable / disable

- Per-credential enable/disable toggle. Disabled credentials are excluded
  from routing and defaults; existing history/metadata remain visible.
- Platform-side kill switch per provider/model in the registry (vendor
  outage, deprecation, licence issue) — affected users see a clear notice
  on the provider card and in Try-On Studio, not silent failures.

### 1.5 Replace / remove credentials

- Replace: new key → test → atomic swap; old key material destroyed.
  Queued jobs use the credential valid at submit time; in-flight provider
  jobs continue under the old key's provider account (they were already
  accepted there) and this is stated in UX copy.
- Remove: deletes encrypted key material and credential metadata
  (usage/history records are retained per
  [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) retention rules,
  without key material). Removal warns that queued jobs for that
  credential will be cancelled and defaults cleared.
- Account deletion removes all credentials (see security doc).

### 1.6 Usage tracking and cost estimation

- Per-credential usage view: generations by task/model, estimated vs
  actual cost where the provider reports actuals, failed/uncharged count
  where verifiable, last-used time. Where actuals are unavailable, the UI
  says so instead of estimating silently.
- Pre-generation estimate in Try-On Studio with confidence label:
  exact (FASHN credits, Replicate per-output), near-exact (Gemini),
  range-only (OpenAI tokens, Replicate compute). Rate tables are dated
  and sourced from the capability registry; stale-rate warnings appear if
  the registry entry is older than its review date (proposed: 90 days).
- Expensive configurations (4K/8K, multiple outputs, multi-garment)
  require explicit confirmation showing the estimate (proposed threshold
  configurable per user).

### 1.7 Provider-specific error reporting

- Provider Manager shows last test result and recent generation errors in
  plain language with the mapped category (invalid key, out of credit,
  rate/concurrency limit, content rejection, provider outage) plus a
  "details for support" view containing provider error code and job ID —
  never keys, signed URLs, or raw payloads.
- Deep links to the provider's official billing/limits/dashboard pages
  where the fix is on the provider side (top up FASHN credits, check
  OpenAI limits, enable Gemini billing).

---

## 2. Per-provider integration notes

### 2.1 FASHN AI — primary try-on provider

- Auth: `Authorization: Bearer <API_KEY>` (Developer API Dashboard key).
- Models at launch (registry): `tryon-max` (Preview; wearables incl.
  shoes/hats/jewelry/bags; 1k/2k/4k; 1–3 credits/image),
  `tryon-v1.6` (Stable-legacy; tops/bottoms/one-pieces; 864×1296;
  1 credit/image), `product-to-model` (Preview), `background-remove`
  (Experimental; 1 credit). Agent Images (Experimental) is **not** a
  launch default; adoption is a recorded decision (see research §2.1).
- Workflow: `POST /v1/run` → poll `GET /v1/status/{id}` and/or webhook
  (`?webhook_url=`, ≤5 attempts, idempotent handler). Cancellation
  endpoint **Unverified** → abandonment semantics.
- Test connection: no verified zero-cost probe or balance API
  (**Unverified**) — Step 3 validation task (§3). Until confirmed, test =
  authenticated request behaviour agreed with FASHN docs at integration
  time, honestly labelled; never a silent paid generation.
- Limits: 100 run req/60 s, 50 status/10 s, **6 concurrent per
  organization** → per-credential queue. Errors `OutOfCredits`,
  `RateLimitExceeded`, `ConcurrencyLimitExceeded` mapped distinctly.
  Failed predictions uncharged.
- Inputs: signed URLs (short-lived) preferred; base64 for sensitive
  photos per FASHN guidance. Outputs downloaded immediately (CDN 3 days;
  base64 60 min single-task).
- Pricing display: credits × $0.075 (on-demand; min purchase $7.50/100
  credits; no free API credits; 12-month expiry). App subscription pricing
  is never shown as API pricing.
- Privacy copy: no training without express opt-in; request records not
  auto-deleted, no deletion endpoint (legal@fashn.ai) — must be disclosed
  before first use.

### 2.2 Google Gemini — general editing provider

- Auth: API key via `x-goog-api-key` header to the Interactions API
  (`POST https://generativelanguage.googleapis.com/v1beta/interactions`).
- Models at launch (registry): `gemini-nano-banana-2.1` and/or
  `gemini-nano-banana-3` (workhorse/latest), `gemini-3-pro-image`
  (premium), `gemini-3.1-flash-lite-image` (cheap, weak multi-reference —
  restricted task types). `gemini-2.5-flash-image` excluded (deprecated,
  shutdown 2027-03-15). Final launch set decided after Step 3 fidelity
  tests.
- Role: model editing, background/object editing, enhancement;
  experimental try-on only, labelled. All outputs carry SynthID watermark
  — disclosed in UI and export metadata.
- Test connection: validate key + paid-tier readiness as far as the API
  allows; warn that unpaid quota content is used to improve Google
  products and may be human-reviewed, and that current image models are
  paid-tier only. Never route human photos through unpaid quota.
- Workflow: synchronous calls inside workers (≥300 s timeout for heavy
  requests); Batch API (50%) is a possible later optimisation for
  non-urgent jobs, latency **Unverified**.
- Limits: per project (RPM/TPM/RPD/IPM), spend-based throttling (Tier 1
  $10/10 min) → backoff on 429 `RESOURCE_EXHAUSTED`, queue per credential.
  Published per-model limits only for Nano Banana 3; others **Unverified**.
- Cost: near-exact estimates from fixed tokens-per-size plus input/
  thinking tokens; record actual token usage per job.
- Age posture: 18+ for the Gemini path (API terms).

### 2.3 OpenAI — general editing provider

- Auth: `Authorization: Bearer $OPENAI_API_KEY`. Send hashed
  `safety_identifier` per app user (never raw PII).
- Models at launch (registry): `gpt-image-2.6-sunburst` (precision),
  `gpt-image-2.6-flare` (fast). 2.5 pair optional fallback;
  `gpt-image-2` excluded (deprecated, shutdown 2027-02-10).
- Role: model/object/background editing, enhancement; experimental
  try-on only, labelled. Edits endpoint (`POST /v1/images/edits`, ≤16
  reference images) is the primary surface; Responses API only if
  conversational iteration is adopted (extra mainline-model cost).
- Test connection: must verify access to the actual image model, not just
  authentication (access ≠ tier). Per-model IPM unpublished → surface
  "check your OpenAI limits" guidance on 429.
- Workflow: synchronous in workers (complex prompts up to ~2 min);
  `store=false` preference; avoid stored-edit state unless needed
  (30-day expiry). Batch support for edits **Unverified**.
- Cost: range-only estimates (token pricing $30/1M image-output tokens
  plus inputs); exact cost from response `usage`, recorded per job.
- Moderation: default `moderation: "auto"`; `moderation_blocked` mapped
  to non-retryable user guidance. Any move to `"low"` needs a recorded
  policy decision.
- Privacy copy: API data not used for training by default; abuse logs up
  to 30 days; CSAM scanning exception disclosed.

### 2.4 Replicate — modular secondary provider

- Auth: `Authorization: Bearer <REPLICATE_API_TOKEN>`.
- Models: each is a separate vetted capability. Candidate:
  `prunaai/p-image-try-on` (multi-garment up to 11, 6 recommended;
  $0.015 + $0.008/additional garment) — **disabled for commercial paths
  until licence confirmed**. `cuuupid/idm-vton` **excluded**
  (CC BY-NC-SA 4.0, non-commercial only). Others only after individual
  vetting (licence, schema, pricing, stability).
- Workflow: `POST /v1/predictions` with **pinned version** for
  non-official models; poll or webhook (`start|output|logs|completed`);
  cancel supported; `Cancel-After` deadlines; optional `Prefer: wait`
  sync ≤60 s (workers still own the job).
- Test connection: authenticated probe per API docs at integration time;
  also surface credit/payment-method throttling risk (no payment method:
  1 req/s, 6/min).
- Limits: 600 creates/min, 3,000 other/min per account; per-model
  concurrency **Unverified** → async queue + deadlines, cold-start
  tolerant UX.
- Outputs downloaded immediately — **API inputs/outputs/logs auto-removed
  after 1 hour**. Never use the web playground for user photos (indefinite
  retention there).
- Privacy copy: no explicit no-training commitment found (**Unverified**)
  — UI must not promise no-training for Replicate; per-model terms apply.

### 2.5 Future providers

Google Cloud `virtual-try-on-001` would require a different credential
type (GCP project + region + OAuth/service account) and is deprecated
2026-09-14 / retired 2027-03-15; it is not a v1 BYOK provider. The
registry/adapter design (§1, engine doc §15) accommodates future
providers, including OAuth-based ones, without client rewrites.

---

## 3. Validation tasks before / during Step 3

Blocking or decision-required items (owner: Step 3 integration):

1. FASHN: confirm test-connection probe (any authenticated no-cost
   endpoint?), balance/usage API, cancellation, v1.6 input limits,
   `tryon-max` lifecycle status, Agent-vs-single-task decision.
2. Replicate: `prunaai/p-image-try-on` licence/commercial terms + input
   limits (**blocking**); no-training confirmation/DPA; pinned version
   selection and schema contract tests.
3. Gemini: Interactions vs `generateContent` parity per launch model;
   Developer-API input limits; paid-tier detection method; per-model rate
   limits; reference-budget behaviour (Pro phrasing conflict).
4. OpenAI: model-access probe method; edit input format/size limits
   (HEIC etc.); IPM behaviour under BYOK tiers; Batch-for-edits status.
5. All: fidelity test set scoring (identity, garment, logo/text, colour,
   fit) per task type; moderation behaviour for legitimate fashion
   categories with consented adult imagery; cost-estimate accuracy check
   against actuals.
6. Re-verify all pricing/limits/lifecycle data at Step 3 start; update
   registry rate tables and this document's version.

## 4. UX requirements summary

- Provider cards show: role (dedicated try-on / general editing /
  marketplace), connection state, masked key hint, default model,
  last test result, usage summary, privacy one-liner + detail link.
- Try-On Studio only offers provider/model combinations valid for the
  selected assets and task; invalid combinations explain why (category,
  multi-garment, licence, disabled credential).
- Every generation shows provider, model, estimate + confidence, and
  privacy-relevant notices (watermark, experimental label) **before**
  the user confirms spend.
- Error states are actionable (fix key, top up, wait, change image) —
  never raw provider payloads. See
  [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md).
