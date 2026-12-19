# AI Engine Architecture — DigitalRoom

**Product:** DigitalRoom — AI Digital Marketing Operating System (Product Blueprint V2)
**Date:** 2026-12-19 · **Status:** Step 1 V2, documentation only
**Related:** [Content Engine](CONTENT_ENGINE_ARCHITECTURE.md) · [Writing Rules Engine](WRITING_RULES_ENGINE.md) · [Integration Architecture](INTEGRATION_ARCHITECTURE.md) · [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md) · [Database Design](DATABASE_DESIGN.md) · [API Specification](API_SPECIFICATION.md) · [Security & Privacy](SECURITY_AND_PRIVACY.md)

> **Labelling rule used throughout Blueprint V2:** statements marked **CONFIRMED** are user-approved product decisions; **PROPOSED** items are architecture recommendations awaiting approval; provider facts carry **Verified / Preview / Experimental / UNVERIFIED** labels from official-source research (accessed 2026-12-19). Nothing UNVERIFIED may be presented to users as a capability.

---

## 1. Purpose and scope

The AI Engine is the single backend subsystem through which every AI call in DigitalRoom flows: text generation (Content Studio, SEO, captions, research summaries), image generation/editing (Image Studio), fashion virtual try-on (Fashion Studio, preserved from V1 as a specialised module), and supporting tasks (enhancement, background editing, translation, summarisation). Android and Web clients never call a provider directly and never see a provider key.

**CONFIRMED decisions:**

- Bring Your Own Key (BYOK): each user/workspace connects personal provider credentials.
- Modular provider adapters; providers are added without rewriting product modules.
- Initial providers: FASHN AI, Google Gemini, OpenAI, Replicate; more may be added after verification.
- Virtual try-on remains a specialised capability, not a generic image prompt.
- Publishing/generation safety: no AI output is auto-published except under the explicit publishing policy in [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md).

## 2. Verified provider capability summary (2026-12-19)

Full evidence: `../research/fashn-replicate.md`, `../research/gemini-openai.md` (official sources only).

| Provider | Verified role in DigitalRoom | Lifecycle / caveats |
|---|---|---|
| **FASHN AI** | Primary dedicated virtual try-on. `tryon-v1.6`: tops/bottoms/one-pieces, fixed 864×1296, 1 credit/image. `tryon-max`: clothing + shoes/hats/jewelry/bags, 1k/2k/4k, 1–3 credits. Async `POST /v1/run` → poll `GET /v1/status/{id}` or webhook. $0.075/credit, $7.50 minimum, no free API credits, failed generations free. 6 concurrent per organisation. Explicit no-training without opt-in; CDN outputs deleted after 3 days; request records not auto-deleted, no deletion endpoint. | v1.6 **Stable but legacy** ("no new features"); tryon-max **Preview**; Agent Images API **Experimental** (prompt + up to 6 images) yet recommended by FASHN for new projects — recorded tension; DigitalRoom defaults to deterministic single-task endpoints (**PROPOSED**). Model-discovery/balance/cancellation APIs **UNVERIFIED** — catalogue is hard-coded in the capability registry, cancellation is client-side abandonment. |
| **Google Gemini** | Text generation + general multi-reference image generation/editing (Nano Banana family; up to 14 references on current models, up to 4K–8K depending on model, SynthID watermark on outputs). Token-based pricing (e.g. ≈$0.0336 at 1K for current Flash-class image models plus input/thinking tokens). | **Not a dedicated try-on API**; no identity/garment/logo preservation guarantee. Unpaid-tier content may be used to improve Google products and be human-reviewed — BYOK UX must distinguish paid vs unpaid projects and warn before sending private photos. Google Cloud `virtual-try-on-001` ($0.06/image) exists but needs GCP project/IAM/OAuth, not a simple BYOK key, and carries deprecation 2026-09-14 / retirement 2027-03-15 — excluded as primary dependency (**PROPOSED**). |
| **OpenAI** | Text generation + general image generation/editing (GPT Image family; edits accept up to 16 reference images, masks/markup, PNG/JPEG/WebP). Token pricing ($8/1M image-input, $30/1M image-output tokens on current models) — exact per-job cost cannot be quoted in advance. API data not used for training by default; abuse-monitoring logs may retain content up to 30 days; zero-retention requires prior approval. | **Not a dedicated try-on API**; OpenAI itself warns details can change and recurring character/brand consistency may struggle. Exact image rate limits by tier **UNVERIFIED** from official pages reviewed. |
| **Replicate** | Hosted third-party models, per-model vetting mandatory. `prunaai/p-image-try-on`: person + up to 11 garment images, ≈$0.015 first garment + $0.008/additional. Async predictions with polling/webhooks/cancel. API inputs/outputs/logs auto-removed after ~1 hour — download results immediately. | `prunaai/p-image-try-on` licence **UNVERIFIED — blocking** before commercial enablement. `cuuupid/idm-vton` is **non-commercial (CC BY-NC-SA 4.0) — excluded** from commercial paths. No explicit no-training commitment found (**UNVERIFIED**); never promise it. Version pinning required for non-official models. |

**Honesty rule (CONFIRMED):** the UI labels each model with its capability class — *Dedicated Try-On*, *General Image Editing*, *Text*, *Experimental*, *Preview* — and never claims identity/garment preservation for general editing models.

## 3. Architecture overview

```
Android / Web clients
        │  (DigitalRoom API only; no provider keys, no direct provider calls)
        ▼
┌──────────────────────────────────────────────────────────────┐
│ AI Orchestration Service (backend modular monolith module)   │
│  Provider Registry ── Capability Registry ── Task Router     │
│  Job Manager ── Cost/Usage Tracker ── Error Taxonomy         │
│  Input Validation ── Image/Text Preprocessing                │
│  Result Ingestion (immediate download → object storage)      │
├──────────────────────────────────────────────────────────────┤
│ Provider Adapters (one per provider, common interface)       │
│  FashnAdapter · GeminiAdapter · OpenAiAdapter · Replicate…   │
└──────────────────────────────────────────────────────────────┘
        │  server-side HTTPS, decrypted BYOK key per job
        ▼
External AI providers        PostgreSQL (jobs/usage) · Redis (queue)
                             Object storage (inputs/results, signed URLs)
```

**PROPOSED:** modular monolith module boundaries (not microservices), extractable later. PostgreSQL is the job system of record; Redis is transport/queue only.

## 4. Capability model

Every generation request is a **task** with a capability class. Adapters declare which classes/models they serve; the router refuses combinations the registry does not declare.

| Capability class | Example tasks | Eligible providers (initial) |
|---|---|---|
| `text.generate` | articles, captions, ad copy, newsletters | Gemini, OpenAI (Replicate text models only if vetted) |
| `text.transform` | rewrite, grammar, summarise, translate, repurpose | Gemini, OpenAI |
| `image.generate` | text-to-image, ad creatives, blog images | Gemini, OpenAI, vetted Replicate models |
| `image.edit` | image-to-image, background replace/remove, enhancement, upscale*, variations | Gemini, OpenAI, vetted Replicate models |
| `fashion.try_on` | garment virtual try-on, product-to-model | FASHN (primary); Replicate only per vetted model |
| `research.assist` | summarise sources, competitor notes (with citations preserved) | Gemini, OpenAI |

\* Upscaling/background-removal as dedicated operations are **UNVERIFIED** per provider until Step 3 validation; until then they are exposed only as general `image.edit` prompts or not at all.

Task types carried from V1 (`garment_try_on`, `product_to_model`, `model_editing`, `object_editing`, `image_enhancement`, `background_editing`) map onto these classes; garment try-on and general object editing stay separate (**CONFIRMED**).

## 5. Provider Registry and Capability Registry

**Provider Registry** (static, versioned in code/config — **PROPOSED**): slug, display name, auth type (API key), base URL, adapter class, lifecycle status, documentation/pricing source URLs, last-verified date. FASHN model discovery is UNVERIFIED, so no registry entry may depend on a provider list-models call; where a provider does offer discovery, results are reconciled against the registry, never auto-enabled.

**Capability Registry** (per model): model ID, provider, capability classes, lifecycle (`stable` / `stable_legacy` / `preview` / `experimental` / `deprecated`), input constraints (max references, formats, size, aspect), output constraints (resolutions, formats, watermark), pricing model (`per_credit` / `per_image` / `token` / `per_run` / `compute_second`) with rate + source + verified date, licence status (`commercial_ok` / `non_commercial_excluded` / `unverified_blocking`), privacy flags (training use, retention, deletion), rate/concurrency limits, enabled-by-default flag. A model with `unverified_blocking` licence (e.g. `prunaai/p-image-try-on` today) ships **disabled** until the licence is confirmed and the registry entry updated.

Registry changes are code-reviewed configuration changes with a changelog; pricing entries carry an expiry/review date so stale prices are flagged, not silently quoted.

## 6. Adapter interface

Each adapter implements one internal contract (**PROPOSED** shape; exact signatures are an implementation detail):

```
validate_credentials(key)        -> ok | invalid | inconclusive(reason)
test_connection(key)             -> ok | failed(error)        # cheapest safe probe
capabilities()                   -> registry entries served
submit(job, inputs, key)         -> provider_job_id | sync_result
poll(provider_job_id, key)       -> running | succeeded | failed(error)
retrieve(provider_job_id, key)   -> result bytes/URL (downloaded immediately)
cancel(provider_job_id, key)     -> supported | unsupported   # FASHN: unsupported (UNVERIFIED endpoint)
map_error(provider_error)        -> DigitalRoom error taxonomy (§9)
estimate_cost(job)               -> {amount, currency, basis, is_estimate}
```

Rules:

- Adapters translate DigitalRoom's normalised inputs into each provider's **actual** verified request shape; no provider is forced into another's contract, and no generic "OpenAI-compatible" assumption is made for image/try-on capability.
- Synchronous providers (Gemini/OpenAI image calls) are wrapped as jobs so clients see one lifecycle (§7).
- Webhooks (FASHN, Replicate) are accelerators only: signature-verified, idempotent, and always reconciled by re-fetching status; polling is the baseline truth.
- Keys are decrypted in worker memory only, for the duration of the call; never logged, never returned to clients, never placed in URLs.
- Signed input URLs given to providers are short-lived and scoped to the single asset.

## 7. Job lifecycle

```
queued → validating → running → provider_waiting → processing → succeeded
                     ↘ failed (taxonomy code)   ↘ cancelled   ↘ expired
```

- `provider_job_id` is persisted **before** polling begins, so a worker crash/restart resumes polling instead of resubmitting (no double charge).
- Per-credential concurrency queues respect provider limits (e.g. FASHN 6 concurrent per organisation — the BYOK key defines the organisation boundary).
- Timeouts per capability class; retry only for transient classes (§9) with exponential backoff + jitter, capped attempts, and **never** retry a submission whose outcome is unknown without first checking provider status (duplicate-charge prevention).
- Cancellation: real where the provider supports it (Replicate verified); elsewhere local abandonment — job marked `cancelled`, late results discarded and deleted.
- Results are downloaded immediately on completion (Replicate ~1 hour, FASHN CDN 3 days expiry) into DigitalRoom object storage; provider URLs are never stored as the asset location.
- Jobs survive app closure; clients poll DigitalRoom job status or receive notifications (**PROPOSED** push in Step 5).

## 8. Cost and usage tracking

- Every job records: workspace/brand, provider, model, capability, timestamps, status, input/output counts (images, tokens where returned), estimated cost with basis, actual cost where the provider reports it, and `cost_is_estimate` flag end-to-end.
- Estimates: FASHN credits × $0.075 (verified rate, dated); Gemini/OpenAI token estimates shown as **ranges**; Replicate per-run approximations labelled approximate. The UI always distinguishes *estimated* from *confirmed* charges, and links to the provider's own billing as source of truth.
- Usage views aggregate by workspace/brand/provider/model/period; budget alerts are **PROPOSED** (Step 5). BYOK means provider charges land on the user's provider account — DigitalRoom never resells credits in V2 scope (**PROPOSED**, pending monetisation decision).

## 9. Error taxonomy

Provider errors are mapped to stable DigitalRoom codes; raw provider messages are stored server-side for support but sanitised before display (no keys, no internal prompts):

| Code | Meaning | Retry? | User action |
|---|---|---|---|
| `provider_not_connected` | No credential for chosen provider | No | Connect key in Provider Manager |
| `credential_invalid` | Auth rejected (401/403) | No | Replace key |
| `credential_unverified` | Saved without conclusive probe (e.g. FASHN) | On first job | First generation proves key |
| `quota_exceeded` / `rate_limited` | Provider limit hit | Backoff | Wait / raise provider tier |
| `insufficient_credits` | Provider balance empty | No | Top up at provider |
| `input_rejected` | Format/size/category/moderation refusal | No (fix input) | Adjust image/text; moderation wording kept neutral |
| `model_unavailable` | Deprecated/preview withdrawn | No | Pick another model (registry updated) |
| `provider_timeout` | No completion within budget | Check status first | Retry manually |
| `provider_error` | 5xx / malformed response | Limited | Retry |
| `licence_blocked` | Model licence unverified/non-commercial | No | Choose vetted model |
| `consent_required` | Human-photo consent not confirmed | No | Confirm consent (Fashion Studio) |

## 10. Input validation and preprocessing

- Images: format sniffing (JPEG/PNG/WebP baseline), size/dimension/aspect checks **per target model** from the registry (e.g. Instagram-bound renditions are a publishing concern; FASHN tryon-max limits verified, v1.6 limits UNVERIFIED and therefore validated conservatively), EXIF stripping, colour-profile normalisation, derivative generation (thumbnails, provider-sized renditions). Originals are preserved untouched.
- Human model photos require recorded consent/rights attestation and adults-only handling before any provider submission (**CONFIRMED** from V1).
- Text inputs pass through the [Writing Rules Engine](WRITING_RULES_ENGINE.md) compilation step; internal system instructions are never exposed to users or logs.
- Private assets are sent to providers only as short-lived signed URLs or base64 where the provider requires it; the privacy flags in the registry (training/retention) are shown in the Provider Manager before first use of each provider, with the Gemini unpaid-tier warning explicit.

## 11. Adding a new provider (checklist)

1. Official-docs research note (capabilities, auth, pricing, limits, privacy, licence) with Verified/UNVERIFIED labels.
2. Registry + capability entries with lifecycle and licence status; disabled by default if anything is blocking.
3. Adapter implementing §6 with recorded-fixture contract tests (no live keys in CI).
4. Error mapping, cost estimation basis, quota/concurrency handling.
5. Provider Manager UI metadata (honest capability labels, privacy summary).
6. Fidelity/quality evaluation on the controlled test set before any marketing claim.

## 12. Open questions

- FASHN default: tryon-max (Preview) vs tryon-v1.6 (Stable-legacy) vs Agent (Experimental) — decide with Step 3 fidelity/cost data.
- Gemini paid-tier detection method for BYOK keys; exact paid-log retention (UNVERIFIED).
- OpenAI per-tier image rate limits (UNVERIFIED); Batch API suitability for image edits.
- Replicate `p-image-try-on` licence confirmation (blocking); no-training commitment (UNVERIFIED).
- Whether text providers beyond Gemini/OpenAI (e.g. Anthropic) enter V2 scope — **PROPOSED** as registry-ready, not committed.
