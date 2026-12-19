# AI Engine Architecture

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only — no production code)
- **Related:** [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) · [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) · [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)

**Confirmed decisions** (Step 1 brief): provider-independent AI
orchestration; modular BYOK provider system; Android first, future web,
shared backend; heavy inference runs on external AI services, never
requiring powerful local hardware. **Proposed** items below are design
recommendations for approval, not implemented functionality.

Provider facts cited here are from [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md)
(official sources, accessed 2026-12-19). Interface sketches are
specification-level only.

---

## 1. Goals and non-goals

Goals:

- One internal job model for all providers; adding a provider = adding an
  adapter + capability-registry entries, **without rewriting** clients,
  job handling, gallery, or billing/usage code.
- Deterministic, auditable behaviour: every generation records provider,
  model, parameters, inputs, cost estimate, actual usage, and outcome.
- Honest capability separation: dedicated try-on vs general reference-image
  editing is a first-class flag that drives routing, UX copy, and privacy
  notices.
- Per-credential fairness and limits: BYOK means rate/concurrency limits
  belong to each user's provider account (e.g. FASHN 6 concurrent per
  organization), so throttling is per credential, not global.

Non-goals (v1): training/fine-tuning our own models; on-device inference;
automatic provider failover that silently spends a different provider's
credits (failover, if ever added, requires explicit user opt-in);
arbitrary-object "wearable" claims.

## 2. Task types

| # | Task type | Definition | Example providers (see research §6) |
|---|---|---|---|
| 1 | `garment_virtual_try_on` | Structured person image + garment image → person wearing garment | FASHN `tryon-max`/`tryon-v1.6`; Replicate p-image-try-on (post-licence) |
| 2 | `product_to_model` | Product photo → generated model wearing it (no identity preservation claim) | FASHN `product-to-model` (Preview) |
| 3 | `model_editing` | Edit a model photo (pose, styling, scene) with reference images | Gemini, OpenAI; FASHN `edit` (Experimental) |
| 4 | `general_object_editing` | Place/hold/wear accessories and non-wearable objects via editing | FASHN `tryon-max` (wearables); Gemini/OpenAI (non-wearables) |
| 5 | `image_enhancement` | Upscale/cleanup of an existing image | Provider-native options where verified |
| 6 | `background_editing` | Background removal or replacement | FASHN `background-remove` (Experimental); Gemini/OpenAI for scene replacement |

Experimental try-on via Gemini/OpenAI editing is task type 3/4 machinery
with try-on intent; it must be labelled experimental in UX and never
presented as dedicated try-on.

## 3. Component overview

```
Clients (Android / future Web)
        │  REST (OpenAPI) — no provider keys ever leave the backend
        ▼
┌──────────────────────────────────────────────────────────────┐
│ AI Engine (inside shared FastAPI backend)                    │
│                                                              │
│  Provider Registry ── Model Capability Registry              │
│          │                     │                             │
│  AI Task Router ── Image Validation ── Image Preprocessing   │
│          │                                                   │
│  Generation Job Manager ── Provider Adapters (one/provider)  │
│          │                     │                             │
│  Status Polling ── Webhook Handling ── Result Processing     │
│          │                                                   │
│  Error Mapping ── Cost & Usage Tracking                      │
└──────────────────────────────────────────────────────────────┘
        │                │                    │
   PostgreSQL         Redis/queues     Object storage (S3-compatible)
        │
   External AI providers (user's own credentials, decrypted in-memory only)
```

Module boundaries (proposed): the AI Engine depends on identity/auth,
model/product asset services, and storage through internal service
interfaces; provider adapters depend only on the common adapter interface
and an HTTP client abstraction. No Android- or web-specific logic inside
the engine (see [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md)).

## 4. Provider Registry

Responsibilities:

- Catalogue of known providers: stable internal ID (`fashn`, `gemini`,
  `openai`, `replicate`, future…), display name, auth type (API key /
  token / future OAuth project), credential fields required, help links,
  privacy-notice version, lifecycle status of the integration itself.
- Which adapter class implements it; whether it is enabled platform-wide
  (kill switch for a broken/deprecated provider without an app release).
- Per-provider operational policy: max concurrent jobs per credential,
  polling intervals, webhook support, output-download urgency (Replicate
  1 hour; FASHN CDN 3 days / base64 60 min), retry classes.

The registry is configuration/data, not client code: clients render
provider lists from the API so new providers appear without app updates
where possible.

## 5. Model Capability Registry

One entry per (provider, model) pair. This is the single source of truth
the Task Router and clients use; it is versioned and updatable without
redeploying clients because deprecation churn is constant (see research).

Proposed fields:

- Identity: provider ID, provider model ID (e.g. `tryon-max`,
  `gemini-nano-banana-2.1`, `gpt-image-2.6-sunburst`,
  `prunaai/p-image-try-on` + pinned version for non-official Replicate
  models), display name.
- Lifecycle: `stable | preview | experimental | deprecated` **as stated by
  the vendor** (e.g. FASHN `tryon-v1.6` stable-legacy, `tryon-max`
  preview, Agent experimental), plus our integration status
  (`enabled | hidden | disabled`) and deprecation/retirement dates when
  published (e.g. `gemini-2.5-flash-image` shutdown 2027-03-15;
  `gpt-image-2` shutdown 2027-02-10).
- Capabilities: task types supported; `dedicated_try_on` boolean;
  wearable categories (tops/bottoms/one-pieces/shoes/hats/jewelry/bags…);
  multi-garment support and max garment images (FASHN single-task: 1;
  p-image-try-on: up to 11, 6 recommended; Gemini ≤14 references with
  object/character budgets; OpenAI edits ≤16 images); mask support;
  prompt support and prompt role (styling-only vs freeform); seed support;
  number-of-outputs range.
- Input constraints: accepted formats, max bytes, min/max dimensions,
  aspect-ratio range (e.g. Try-On Max 30 MiB, ≥15×15, 1:16–16:1) — only
  where verified; unknown constraints are recorded as unknown, never
  copied from another model.
- Output options: formats, resolutions/sizes, aspect ratios, fixed
  processing resolution where applicable (v1.6: 864×1296), watermark
  behaviour (Gemini SynthID on all outputs).
- Pricing model: `credits` (FASHN $0.075/credit), `per_output`,
  `per_garment` (p-image-try-on $0.015 + $0.008/additional),
  `token_based` (OpenAI/Gemini), `compute_time` (Replicate) — with the
  rate table, currency, effective date, and source URL. Estimation method
  per model: `exact | near_exact | range_only`.
- Privacy profile: training use, retention, deletion mechanism — summary
  fields linking to [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
- Licence: commercial-use status (`allowed | non_commercial_only |
  unverified_blocking`). `cuuupid/idm-vton` is `non_commercial_only`
  (CC BY-NC-SA 4.0) and is excluded from commercial routing;
  `prunaai/p-image-try-on` stays disabled for commercial paths until its
  licence is confirmed.

## 6. Common internal adapter interface (specification level)

Every provider adapter implements the same contract; provider-specific
parameters travel in a validated, namespaced options bag so the common
path stays clean.

Proposed operations:

- `validate_credential(credential) -> CredentialCheck`
  Test-connection: cheapest safe authenticated call the provider supports;
  returns valid/invalid, account/tier hints where the provider exposes
  them, and a mapped error otherwise. (Per-provider reality differs — see
  [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md); where no cheap
  probe exists, validation is "format check + first real job", stated
  honestly in UX.)
- `list_models(credential) -> [ProviderModel]` *(optional capability)*
  Only where a real discovery API exists (Replicate search API is beta;
  FASHN discovery unverified → registry-driven list). Adapters declare
  `supports_model_discovery`; absence is normal, not an error.
- `estimate_cost(job_spec) -> CostEstimate`
  Amount or range, currency, basis (credits/tokens/per-output), and
  confidence label. Never a single fake-precise number for token/compute
  pricing.
- `submit(job_spec, prepared_inputs, credential) -> ProviderJobRef`
  Starts provider work (async where supported; synchronous providers are
  wrapped by a worker so the client-facing job is always async).
- `poll(provider_job_ref, credential) -> ProviderJobStatus`
  Normalised states: `queued | running | succeeded | failed | cancelled |
  unknown`, with progress hints only if the provider truly reports them
  (no invented percentages).
- `handle_webhook(payload, headers) -> ProviderJobEvent` *(optional)*
  Verifies authenticity as far as the provider supports, normalises the
  event, and is idempotent.
- `fetch_result(provider_job_ref, credential) -> [ResultImage]`
  Downloads outputs (or decodes base64) into our object storage
  immediately; returns stored asset references plus provider usage data.
- `cancel(provider_job_ref, credential) -> CancelOutcome` *(optional)*
  Only where the provider supports it (Replicate: yes; FASHN single-task:
  unverified → abandonment semantics). Outcome distinguishes
  `cancelled_before_start` (typically uncharged), `cancelled_after_start`
  (may be charged), and `not_supported`.
- `map_error(raw_error) -> EngineError`
  Into the shared taxonomy in §11, preserving provider code/message for
  support (redacted of secrets).

`job_spec` (internal, provider-neutral): task type, model reference,
input asset IDs with roles (`person`, `garment[]`, `product`, `reference[]`,
`mask`), common parameters (output count, aspect ratio, resolution tier,
seed if supported, instruction text), provider options bag, idempotency
key, and the requesting user + credential reference (never the raw key
outside the decryption boundary).

## 7. AI Task Router

- Input: user intent (task type + selected provider/model, or "auto"
  within a task type if the product later allows it) and the selected
  assets.
- Validates the (task, provider, model, assets) combination against the
  capability registry: e.g. shoes + `tryon-v1.6` is rejected with a
  helpful message (categories tops/bottoms/one-pieces only); multi-garment
  + FASHN single-task is rejected or guided to a whole-outfit image;
  non-wearable object + dedicated try-on is rerouted to object editing.
- Checks credential state (connected, enabled, not known-invalid),
  per-credential concurrency/rate budget, and cost-estimate availability.
- Produces a routed job spec for the Job Manager. The router never
  silently substitutes a different provider/model; any suggestion is
  presented to the user for confirmation (BYOK spend consent).

## 8. Image validation and preprocessing (engine side)

Detailed pipeline in [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md). Engine
responsibilities:

- Validate before spending user credits: decodable image, format,
  dimensions, aspect ratio, file size against both platform limits and
  the target model's verified constraints; person/garment presence checks
  where feasible (proposed methods, no fake accuracy claims).
- Prepare provider-ready derivatives: transcode (e.g. HEIC → JPEG/PNG
  where a provider's format support is unverified), resize/crop guidance
  (e.g. crop to person for Try-On Max; garment crop without head for
  product-on-model photos), strip EXIF/location metadata, colour-profile
  handling, and format/quality choices that preserve garment detail.
- Choose input transport per provider privacy profile: short-lived signed
  URLs vs base64 (FASHN recommends signed URLs generally, base64 for
  sensitive photos; Replicate data URLs only ≤256 KB guidance). Signed
  URLs must outlive the prediction and expire promptly after.

## 9. Generation Job Manager

- Owns the client-facing job lifecycle (see §10), persistence, queueing,
  and worker dispatch (Redis + background workers per confirmed stack).
- Per-credential concurrency control: e.g. FASHN max 6 concurrent per
  organization → queue excess jobs per credential with visible queue
  position/state; Replicate credit-based throttling and Gemini
  spend-based limits handled by backoff, not hammering.
- Idempotency: client-supplied idempotency key per generation request;
  duplicate submissions return the existing job instead of double-spending
  provider credits.
- Timeouts and deadlines: per-provider ceilings informed by documented
  behaviour (FASHN Agent up to ~30 min worst case; Gemini heavy requests
  several minutes, ≥300 s client timeout advised; OpenAI complex prompts
  up to ~2 min; Replicate 30 min prediction timeout, `Cancel-After`
  deadlines). Jobs exceeding ceilings move to a recoverable
  `timed_out`/`unknown` state with a defined reconciliation path (§10).
- Cancellation: user cancel → adapter cancel if supported, else
  abandonment (stop polling, ignore late results, still record any usage
  the provider reports). UX copy states whether a charge may still occur.
- Retry policy: automatic retry only for clearly transient, uncharged
  failures (network errors before provider acceptance, 429 with backoff).
  Never auto-retry a job that may have been accepted/charged without a
  provider-side status check first. User-initiated retry creates a new job
  linked to the original.

## 10. Job status lifecycle

Client-facing states (proposed, shared by Android and web):

```
draft → validating → queued → submitting → running → downloading_result
      → quality_check → completed
                     ↘ failed (mapped error, retryable?)
                     ↘ cancelled (by user / deadline)
                     ↘ timed_out / unknown → reconciling → completed|failed
```

- `draft`: selections made, not submitted (client-local or server draft).
- `validating`: asset + capability + credential + estimate checks.
- `queued`: waiting for per-credential concurrency slot or worker.
- `submitting`/`running`: provider accepted (provider job ID recorded);
  progress shown as stages, with percentages only if genuinely reported.
- `downloading_result`: outputs being copied into our storage before
  provider expiry (Replicate 1 h; FASHN 3 days/60 min).
- `quality_check`: proposed automated checks (decodable, dimensions,
  blank/corrupt detection; identity/garment checks as in
  [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md)) — failures flag the result
  for user review rather than silently deleting a paid output.
- Terminal: `completed`, `failed`, `cancelled`. `unknown` is non-terminal
  and must reconcile via provider status (poll/webhook replay) before any
  re-charge risk is taken.

Every transition is timestamped and persisted; the gallery/history reads
from the same job record (see [DATABASE_DESIGN.md](DATABASE_DESIGN.md)).

## 11. Status polling and webhook handling

- Polling is the baseline for every async provider (FASHN
  `GET /v1/status/{id}`; Replicate `GET /v1/predictions/{id}`), with
  provider-respecting intervals and jitter (FASHN status limit
  50 requests/10 s per organization; Replicate other-endpoints
  3,000/minute). Polling runs in workers, never from the phone.
- Webhooks where supported (FASHN `?webhook_url=`, up to 5 attempts;
  Replicate `webhook` + `webhook_events_filter`) accelerate completion;
  polling remains as reconciliation because webhooks can be missed.
  Handlers are idempotent, verify what the provider lets us verify, and
  never trust webhook payloads for billing without a status fetch where
  the provider's design requires it.
- Synchronous providers (Gemini Interactions, OpenAI Image API, FASHN
  Agent sync mode) are executed inside workers with appropriate HTTP
  timeouts; the client still sees the async job lifecycle. Streaming
  partials (OpenAI) are optional future UX, not v1 core.
- Client updates: clients poll our API (or receive push notifications —
  proposed) for job state; they never poll providers directly.

## 12. Result processing

- Download/decode outputs immediately into user-isolated object storage;
  record provider output references and expiry for support, but serve
  users only from our storage.
- Normalise: verify decodability, record dimensions/format/bytes, generate
  thumbnails/previews, preserve original output bytes (no silent
  recompression of the paid result).
- Attach metadata: job, model/product assets, provider/model, parameters,
  seed, estimate vs actual usage/cost, timestamps, quality-check flags.
- Partial success handling: multi-output jobs and FASHN Agent runs can
  partially succeed; store what succeeded, mark the job accordingly, and
  charge-record exactly what the provider reported (e.g.
  `x-fashn-credits-used`, OpenAI `usage`).

## 13. Error handling and mapping

Shared taxonomy (proposed); each error carries `retryable`, `user_action`,
and a safe user message plus provider detail for support:

| Engine error | Examples | Retryable | User action |
|---|---|---|---|
| `validation_failed` | Wrong category for model, image too small/large, bad aspect | No (fix input) | Change image/settings |
| `credential_invalid` | 401 from provider | No | Re-enter key |
| `credential_insufficient_credit` | FASHN `OutOfCredits`; Replicate low-credit throttling | No | Top up provider account |
| `rate_limited` / `concurrency_limited` | FASHN `RateLimitExceeded`/`ConcurrencyLimitExceeded`; Gemini 429 `RESOURCE_EXHAUSTED`; OpenAI 429 | Yes, backoff/queue | Wait; job stays queued |
| `provider_rejected_content` | OpenAI `moderation_blocked`; FASHN moderation; Gemini safety block | No | Change image/instruction; policy guidance |
| `provider_input_error` | FASHN `PoseError`, `InputValidationError` | No (fix input) | Use clearer full/half-body photo etc. |
| `provider_unavailable` | 5xx, network failure before acceptance | Yes | Automatic retry |
| `provider_timeout_unknown` | Accepted but status unknown past ceiling | Reconcile first | Wait for reconciliation |
| `result_download_failed` | Output URL expired before download | Provider-dependent | Regenerate (warn about cost) |
| `internal_error` | Our bug | Case-by-case | Support with job ID |

Rules: never expose raw provider payloads, keys, or signed URLs to
clients/logs; failed FASHN predictions are uncharged and copy may say so
only where verified per provider; moderation errors are non-retryable and
must not suggest evasion.

## 14. Cost and usage tracking

- Pre-generation estimate shown before submit, labelled by confidence:
  exact (FASHN credits × $0.075; p-image-try-on per-garment), near-exact
  (Gemini fixed tokens per size + input/thinking), range-only (OpenAI
  token pricing; Replicate compute-time). Estimates use the capability
  registry's dated rate tables.
- Actuals recorded from provider responses where available: FASHN
  `x-fashn-credits-used` / Agent `credits_used`; OpenAI `usage`; Gemini
  token usage; Replicate `metrics.predict_time` and per-output pricing.
  Where a provider gives no actuals, record `actual_unknown` — never
  fabricate.
- Usage records per user/credential/provider/model/task (see
  [DATABASE_DESIGN.md](DATABASE_DESIGN.md)) power Provider Manager usage
  views, history metadata, and abuse/rate controls. BYOK spend is the
  user's money: estimates, confirmations for expensive settings (e.g. 4K,
  multi-output), and no silent retries that re-charge are product rules.

## 15. Adding a new provider (checklist)

1. Research from official docs only; add findings to
   [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) with
   Verified/Preview/Experimental/Unverified labels and sources.
2. Licence + privacy review (commercial use, training, retention,
   deletion) → [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md),
   [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
3. Registry entries: provider + each model capability record with dated
   pricing and lifecycle.
4. Adapter implementing §6; contract tests with recorded fixtures (no
   live keys in CI — see [TESTING_STRATEGY.md](TESTING_STRATEGY.md)).
5. Error mapping, polling/webhook behaviour, output-download urgency,
   per-credential limits.
6. Fidelity evaluation on the Step 3 test set before enabling try-on
   routing; UX copy for capability/privacy/cost differences.
7. Rollout behind registry enable flag; monitor error/usage dashboards.

## 16. Open questions

- FASHN: Agent (Experimental) vs single-task (Preview/Stable-legacy)
  default for new integrations — decision needed before Step 3; model
  discovery/balance APIs and cancellation remain unverified.
- Replicate p-image-try-on licence (blocking) and no-training stance.
- Whether "auto" provider selection is ever offered, or selection is
  always explicit (proposed: always explicit in v1).
- Push notifications vs client polling for job completion on Android.
- Quality-check automation depth in v1 vs user visual review only.
