# AI Provider Research

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only)
- **Related:** [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [RISK_REGISTER.md](RISK_REGISTER.md) · [DECISION_LOG.md](DECISION_LOG.md)

> **Evidence rule.** Every provider fact in this document comes from official
> provider documentation, pricing, or policy pages accessed **2026-12-19**
> (full source list in §7). Nothing here is invented. Items are labelled
> **Verified**, **Preview**, **Experimental**, **Unsupported**, or
> **Unverified** (not found on an official page — must be confirmed before
> reliance). Prices, limits, model names, and lifecycle stages change;
> re-verify at the start of Step 3 and record the re-check in
> [DECISION_LOG.md](DECISION_LOG.md).
>
> **Framing warning.** No provider guarantees human-identity, garment-design,
> colour, pattern, or logo preservation. Vendors document *intent* and
> marketing claims only. Fidelity is therefore a product quality requirement
> to be measured with our own test set in Step 3 (see
> [TESTING_STRATEGY.md](TESTING_STRATEGY.md)), not a verified capability of
> any API below.

**Confirmed product decisions** (from the Step 1 brief, not reopened here):
BYOK (users connect their own provider credentials); modular provider system;
FASHN AI, Google Gemini, OpenAI, and Replicate are the candidate providers;
not all providers support virtual try-on, and their capabilities are
documented separately below.

---

## 1. Executive summary

| Provider | Nature | Dedicated try-on? | BYOK fit | Headline risk |
|---|---|---|---|---|
| **FASHN AI** | Fashion-specific, own models | **Yes** — `tryon-v1.6` (Stable but legacy), `tryon-max` (Preview) | Yes — Bearer API key | Capable model is Preview; vendor-recommended Agent API is Experimental; 6 concurrent/org |
| **Google Gemini API** | General image generation/editing ("Nano Banana") | **No** — prompt-driven reference editing | Yes — API key | No identity/garment guarantee; unpaid-tier content used for improvement + human review |
| **Google Cloud `virtual-try-on-001`** | Dedicated try-on model on Google Cloud | **Yes** | **No** (simple BYOK) — needs GCP project, billing, region, OAuth/ADC | Deprecated 2026-09-14, retirement 2027-03-15 |
| **OpenAI** | General image generation/editing (GPT Image) | **No** — reference-image editing | Yes — Bearer API key | Token pricing = estimate-only cost; per-model rate limits unpublished |
| **Replicate** | Model marketplace; third-party hosted models | Per-model only | Yes — Bearer token | Licence/privacy vary per model; IDM-VTON non-commercial; p-image-try-on licence unverified |

**Recommendation (proposed, pending Step 3 validation):** FASHN AI is the
primary commercial try-on provider (`tryon-max` for quality and wearables,
`tryon-v1.6` for fast/cheap garment-only work). Gemini and OpenAI are
general-editing providers for model editing, background editing, object
editing, and enhancement — and experimental try-on only, clearly labelled.
Replicate is a secondary modular provider where each model is vetted
individually; `prunaai/p-image-try-on` is the candidate subject to licence
confirmation, and `cuuupid/idm-vton` is excluded from commercial paths.
Google Cloud `virtual-try-on-001` is not adopted as a BYOK provider (auth
model + deprecation), but is recorded as a possible future enterprise
provider type. Full per-task routing is in §6.

---

## 2. FASHN AI

FASHN is a fashion-specific provider with its own models. Lifecycle stages
are defined by FASHN: **Stable** = mature, backwards-compatible; **Preview**
= supported, approaching stable, output may change; **Experimental** =
supported but evolving, parameters/schema may change; **Deprecated** =
scheduled for discontinuation. [F5]

### 2.1 Capabilities

| Capability | `model_name` / endpoint | Lifecycle (2026-12-19) | Notes |
|---|---|---|---|
| Virtual Try-On v1.6 | `tryon-v1.6` | **Stable**, explicitly "Legacy… gets no new features" (released 2025-06-25) | Tops/bottoms/one-pieces only; processed at fixed **864×1296**; ~5–17 s by mode [F1][F5] |
| Try-On Max | `tryon-max` | **Preview** (2026-01-26) | Clothing **plus shoes, hats, jewelry, bags** and other wearables; 1k/2k/4k; optional small styling prompt [F2][F5] |
| Product to Model | `product-to-model` | **Preview** (2025-09-02) | Product photo → a *generated* person wearing it. **Not** identity-preserving try-on of an existing photo [F10] |
| Agent Images | `POST /v1/agent/images` (+ `/run`, status) | **Experimental** (2026-10-26) | Prompt + up to 6 images; agent chooses operations; max 8 ops/request; FASHN recommends it for new projects [F6] |
| Edit / Model Create / Model Swap / Face to Model / Reframe / Background Remove / Image to Video | `edit`, `model-create`, `model-swap`, `face-to-model`, `reframe`, `background-remove`, `image-to-video` | **Experimental** | [F5][F11] |
| Agent Videos | `POST /v1/agent/videos` | **Experimental** (2026-11-16) | Out of scope for v1 [F5] |

**Unsupported / not documented:**

- Arbitrary non-wearable object try-on — wearables only. [F2][F10]
- Shoes/bags/jewelry/hats on v1.6 — categories are only
  `auto | tops | bottoms | one-pieces`. [F1]
- Mask input on try-on endpoints (v1.6 has `segmentation_free` instead;
  the separate `edit` endpoint accepts an optional mask). [F1][F11]
- Multiple separate garment images in one single-task try-on call — one
  `product_image`/`garment_image`; FASHN advises one product image showing
  the whole outfit. Multi-image composition exists only via Agent Images
  (up to 6 input images). [F2][F6]
- Model-discovery / list-models API and usage/balance API: **Unverified** —
  not found on official pages reviewed. Provider Manager must not promise
  FASHN model discovery; the capability registry is hard-coded/configured.

**Recorded tension:** FASHN recommends the **Experimental** Agent API for new
projects including try-on, while its only Stable try-on model is legacy and
the capable single-task model is Preview. [F1][F2][F6] For a BYOK product
needing deterministic parameters, cost control, and reproducible behaviour,
the single-task endpoints are the architecturally cleaner fit. This is a
project decision to confirm in [DECISION_LOG.md](DECISION_LOG.md), not a
FASHN guarantee.

### 2.2 API workflow

- Auth: `Authorization: Bearer <API_KEY>`; key from the Developer API
  Dashboard. [F3]
- Single-task async: `POST https://api.fashn.ai/v1/run` with
  `{ "model_name": "...", "inputs": { ... } }` returns a prediction ID;
  poll `GET https://api.fashn.ai/v1/status/{id}`
  (`starting | in_queue | processing | completed | failed`). Completed
  returns output CDN URLs (or base64); response header
  `x-fashn-credits-used` reports credits consumed. [F3]
- Webhooks: append `?webhook_url=...` to `/v1/run`; FASHN POSTs on
  completion/failure, up to 5 attempts (~75 s apart, ~5 min window),
  headers `X-Request-ID`, `X-Retry-Count`. Handler must be idempotent. [F7]
- Agent Images: synchronous `POST /v1/agent/images` (connection held open;
  ~40 s typical, up to ~30 min worst case documented) or async
  `POST /v1/agent/images/run` + poll `GET /v1/agent/status/{id}`. Partial
  success is possible (≥1 image made = run succeeds even if a later step
  failed). [F6]
- Cancellation endpoint for single-task predictions: **Unverified** (none
  found). Design cancellation as client-side abandonment + ignore late
  results unless FASHN confirms otherwise.
- Errors: API-level HTTP errors (400/401/404/429 incl. `RateLimitExceeded`,
  `ConcurrencyLimitExceeded`, `OutOfCredits`; 500) vs runtime
  `status: "failed"`. **Failed predictions do not consume credits.** [F3][F8]
  v1.6 runtime error `PoseError` when no body pose is detected. [F1]

### 2.3 Inputs and outputs

**Try-On v1.6** [F1]: required `model_image`, `garment_image` (URL or base64
data URI); `category` `auto|tops|bottoms|one-pieces`; `garment_photo_type`
`auto|flat-lay|model`; `mode` `performance` (~5 s) / `balanced` (~8 s,
default) / `quality` (~12–17 s); `num_samples` 1–4; `seed`; 
`moderation_level` `conservative|permissive` (default) `|none` (misuse
still violates ToS); `output_format` `png|jpeg`; `return_base64`.
Processing resolution fixed at **864×1296** — this caps effective output
detail regardless of source size. Per-endpoint file-size/dimension limits
for v1.6 are **Unverified** (its page does not publish the limits table).

**Try-On Max** [F2]: required `product_image`, `model_image`; optional
`prompt` for small styling adjustments only (e.g. "tuck in shirt");
`resolution` `1k|2k|4k`; `generation_mode` `fast|balanced|quality` (omitted
= auto-selected, currently billed as `balanced`); `num_images` 1–4; `seed`;
`output_format`; `return_base64`. Input limits: **30 MiB per image,
minimum 15×15 px, aspect ratio 1:16 to 16:1** (`InputValidationError` on
violation). Typical times: fast+1k ~10 s; balanced+2k ~25 s; quality+4k
~55 s. Docs claim it "preserves the model's identity, pose, and styling" —
vendor claim, not a guarantee. Guidance: crop model image to the person;
crop product-on-model photos to the garment without the model's head.

**Agent Images** [F6]: required `prompt` (1–10,000 chars); up to 6 images
(public URL or base64); `aspect_ratio` enum; `resolution` `1k|2k|3k|4k`;
base64 ≤10 MB each; formats JPEG/PNG/WebP; max 8 operations/request.
Inconsistency: Agent `return_base64: true` still stores images on the CDN
for three days, unlike single-task base64 (60-minute availability). Privacy
copy must be endpoint-specific.

**General:** public URLs (signed URLs supported; must stay valid until the
prediction completes) or base64 data URIs; JPEG/PNG/WebP broadly supported.
[F9] Outputs are CDN URLs (`cdn.fashn.ai` / `media.fashn.ai`) with
scheduled expiry **3 days**, or base64 available **60 minutes**
(single-task). The backend must download and persist outputs immediately —
provider URLs are not storage. [F3][F4]

### 2.4 Pricing (official, accessed 2026-12-19)

API on-demand: **$0.075 per credit, minimum purchase $7.50 (100 credits)**;
no subscription; credits expire 12 months after purchase; unused API
credits non-refundable; **no free API credits**; failed requests never
charged; commercial use licence included. [F12]

- `tryon-v1.6`: **1 credit** per output image (× `num_samples`) → $0.075/image.
- `tryon-max` per output image by mode × resolution: `fast` 1/1/1,
  `balanced` 1/1/2, `quality` 2/2/3 (1k/2k/4k) → $0.075–$0.225/image.
- Agent Images: 1k=1, 2k=2, 3k=3, 4k=3 credits per generated image;
  upscale/background-remove 1 credit; request total = sum of operations
  including intermediates, max 24 credits. [F6]
- Background Remove: 1 credit/output.

App subscriptions ($19/$49/$99 per month; 10 complimentary app credits) are
**separate from the API** and must not be presented as BYOK API pricing.
[F12]

### 2.5 Rate limits (official)

- `POST /v1/run`: **100 requests / 60 s**; `GET /v1/status`:
  **50 requests / 10 s** (Agent start/status endpoints analogous).
- **Concurrency: 6 requests per organization** (across all its API keys)
  by default; each Agent operation counts while running. Higher limits via
  support. [F3][F6]

BYOK implication: limits are per end-user organization/key, so the backend
queues and throttles **per credential**, not globally, and handles
`429 ConcurrencyLimitExceeded` / `RateLimitExceeded` / `OutOfCredits`
distinctly. [F8]

### 2.6 Privacy, retention, training

- **No training** on Customer Content to train/fine-tune/improve FASHN or
  third-party models **unless the customer expressly opts in** via separate
  agreement (also in ToS). [F4][F12]
- **Request records** (timestamp, model, parameters, submitted input URLs,
  `<base64>` placeholders, output references, status/error) are **not
  deleted automatically**; there is **no deletion endpoint** — deletion via
  legal@fashn.ai with organization + prediction IDs. [F4]
- Input as URL: fetched only to process, but the URL string stays in the
  record → use **short-lived signed URLs** (FASHN's recommended strategy).
- Input as base64: temporary processing copy deleted when the request
  finishes, 1-day cleanup backstop; record shows only a placeholder.
  FASHN suggests hybrid: URLs for catalog, base64 for sensitive customer
  photos. [F4]
- Output CDN: scheduled deletion after **3 days** (CDN cache may briefly
  outlast). Base64 output: 60-minute availability (single-task). [F4]
- Processing by AI/infrastructure **subprocessors** only to run the
  request, under DPAs; subprocessor list and DPA published. [F4][F13]
- ToS: direct account users 18+ (or local age of majority); generating
  inappropriate imagery of individuals without consent violates ToS.
  [F1][F15]

---

## 3. Google Gemini

### 3.1 Nature of the offering

The Gemini API image models ("Nano Banana") are **general-purpose image
generation/editing**, not a dedicated virtual try-on API. Try-on behaviour
is prompt-driven editing with reference images, not a structured
person + garment contract. [G1] Imagen models are shut down in the Gemini
API; Google directs image generation to Nano Banana. **All generated images
include a SynthID watermark** — the product cannot promise watermark-free
Gemini output. [G1]

| Model ID | Positioning (official) | Output sizes |
|---|---|---|
| `gemini-nano-banana-3` | Latest high-efficiency generation/editing; native alpha, layer decomposition, segmentation, Search grounding | 1K, 2K, 4K, 8K |
| `gemini-nano-banana-2.1` | High-efficiency workhorse; multi-turn consistency, text rendering | 1K, 2K, 4K |
| `gemini-3.1-flash-lite-image` | Fastest/cheapest; **not optimised for multiple references or multi-turn editing** | 1K |
| `gemini-3.1-flash-image` | Previous workhorse; multi-reference consistency; adds 0.5K | 0.5K, 1K, 2K, 4K |
| `gemini-3-pro-image` | Premium/complex, reasoning ("Thinking"), brand consistency, high-fidelity text | 1K, 2K, 4K |
| `gemini-2.5-flash-image` | Legacy; **deprecated, shutdown 2027-03-15** | ~1K class |

Source: [G1][G2]. Do not design new flows on `gemini-2.5-flash-image`.

### 3.2 Capabilities relevant to try-on

Verified from [G1] unless noted:

- Text-to-image and text+image editing; multi-turn editing via
  `previous_interaction_id`.
- Up to **14 reference images**. Nano Banana 3 / 2.1 / 3.1 Flash Image: up
  to **10 object images** "with high-fidelity" + up to **4 character
  images** "to maintain character consistency". Gemini 3 Pro Image: up to
  6 object + 5 character + 3 style (limitations text phrases Pro as
  "5 images with high fidelity, up to 14 total" — cap conservatively and
  validate). `gemini-2.5-flash-image` works best with ≤3 input images.
- Identity: character-consistency/resemblance claims within those budgets;
  **no quantitative identity-preservation guarantee**; photorealistic
  try-on identity retention **Unverified**.
- Garment consistency: only via generic high-fidelity object reference and
  Pro "brand consistency" positioning; no garment fit/drape/logo/pattern
  claim. Try-on fidelity **Unverified**.
- Nano Banana 3 extras: hard mask-based editing (binary PNG mask, unmasked
  pixels preserved), native alpha transparency, layer decomposition,
  segmentation, upsampling, layered SVG — useful for product-cutout
  preprocessing, not core try-on. [G1]
- Stated limitations: exact output count not always followed; Search
  grounding does not support real-world images of people from web search;
  complex/4K/8K requests can take several minutes (client timeout ≥300 s
  advised); `max_output_tokens` does not cap billed image tokens. [G1]

### 3.3 Dedicated try-on exception: Google Cloud `virtual-try-on-001`

Google Cloud (not the Gemini Developer API) documents a dedicated
**`virtual-try-on-001`** model: person image + product image(s) in, image
of the person wearing the product out, **$0.06 per image**. [G6][G7][G8]
Image input/output only (no text), max 2 images per prompt, max 4 output
images, output aspect/resolution same as input, PNG/JPEG, GA 2026-01-20,
**deprecation 2026-09-14, retirement 2027-03-15**, listed regions across
US/Canada/Europe/APAC/Middle East. REST:
`POST https://{REGION}-aiplatform.googleapis.com/v1/projects/{PROJECT_ID}/locations/{REGION}/publishers/google/models/virtual-try-on-001:predict`
with `personImage` + `productImages[]`, `sampleCount` 1–4. [G6][G7]

It requires a Google Cloud project, billing, region selection, and
OAuth/ADC credentials — **not a simple BYOK API key**. Decision
(proposed): do not adopt as a BYOK provider in v1; record as a possible
future "cloud project" provider type, noting the deprecation window makes
it a risky primary dependency. Cloud quota, regional pricing variance,
data terms, and any successor model: **Unverified** in this research.

### 3.4 API, auth, inputs, outputs

- Endpoint: `POST https://generativelanguage.googleapis.com/v1beta/interactions`
  (Interactions API), header `x-goog-api-key: $GEMINI_API_KEY`. A legacy
  `generateContent` surface is referenced in Cloud docs; per-model parity
  is a Step 3 validation item (**Unverified**). [G1][G5]
- Auth: API key (BYOK-compatible). Paid status depends on the linked Cloud
  project having active billing. [G4] No official Kotlin/Android SDK was
  evidenced in the guide (**Unverified**) — backend-mediated calls fit the
  planned architecture.
- Synchronous request/response (long-running; ≥300 s timeout for heavy
  cases). Batch API exists at 50% of standard token prices; exact batch
  latency/SLA for image models **Unverified**. Output is base64 image data
  in the response. [G1][G2]
- Input MIME types (Cloud specs for the same models; Developer-API inline
  limits **Unverified**, treat as indicative): PNG, JPEG, WebP, HEIC, HEIF.
  Max 14 images/prompt (3 for 2.5 Flash Image; 2 for `virtual-try-on-001`).
  [G5][G7] The app imposes its own much smaller upload limits regardless
  (see [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md)).
- Output: PNG/JPEG (`response_format.mime_type`; Nano Banana 3 defaults to
  JPEG for opaque output; transparency requires PNG). Aspect ratios
  include 1:1, 2:3, 3:2, 3:4, 4:3, 4:5, 5:4, 9:16, 16:9, 21:9 (plus
  extreme ratios on newer models); default matches input size else 1:1.
  Resolutions 0.5K–8K depending on model, billed by fixed output-token
  counts per size. [G1][G5]

### 3.5 Pricing (official, accessed 2026-12-19)

All current Gemini image models are **paid-tier only** on the pricing page.
Standard synchronous rates; Batch 50% where listed. Input and
text/thinking output bill in addition to image output. [G2]

| Model | Input /1M tok | Text+thinking out /1M | Image out /1M | Official per-image equivalents |
|---|---|---|---|---|
| `gemini-nano-banana-3` | $1.50 | $7.50 | $30.00 | 1K $0.0336 · 2K $0.0504 · 4K $0.113 · 8K $0.3402 |
| `gemini-nano-banana-2.1` | $1.50 | $7.50 | $30.00 | 1K $0.0336 · 2K $0.0504 · 4K $0.113 |
| `gemini-3.1-flash-image` | $0.50 | $3.00 | $60.00 | 0.5K $0.045 · 1K $0.067 · 2K $0.101 · 4K $0.151 |
| `gemini-3.1-flash-lite-image` | $0.25 | $1.50 | $30.00 | 1K $0.0336 |
| `gemini-3-pro-image` | $2.00 | $12.00 | $120.00 | 1K/2K $0.134 · 4K $0.24 |
| `gemini-2.5-flash-image` (deprecated) | $0.30 | $2.50 text | $30.00 | $0.039/image |

Search grounding is not needed for try-on; keep off by default. Cloud
`virtual-try-on-001` is $0.06/image; Cloud Nano Banana token pricing may
differ from Developer-API pricing (**Unverified** in detail) — never mix
the two price lists. Paid pricing changes take effect 30 days after
posting. [G2][G4][G8]

### 3.6 Rate limits and tiers

Limits are **per project, not per API key** (RPM / input TPM / RPD; IPM for
image models; "specified rate limits are not guaranteed"). Tiers: Free →
Tier 1 (billing set up; billing cap $250) → Tier 2 (cap $2,000) → Tier 3
(cap $20,000–$100,000+). Spend-based limits (rolling 10 min): Tier 1 $10,
Tier 2 $200, Tier 3 $200 — this can throttle a BYOK user quickly at 2K/4K;
handle 429 `RESOURCE_EXHAUSTED` gracefully. Published per-model table
found only for `gemini-nano-banana-3` (Tier 1: 100 RPM / 500,000 TPM /
1,000 RPD; Tier 2: 1,000 / 1,000,000 / 15,000; Tier 3: 5,000 / 10,000,000 /
Unlimited); equivalent tables for other image models **Unverified** —
Google directs users to AI Studio for active limits. [G3]

### 3.7 Privacy, retention, training

- **Unpaid Services** (AI Studio / unpaid Gemini API quota): Google uses
  submitted content and generated responses to provide, improve, and
  develop Google products and ML technologies; human reviewers may
  read/annotate/process API input and output (disconnected from
  account/key/project first); explicit warning: *"Do not submit sensitive,
  confidential, or personal information to the Unpaid Services."* Human
  model photos are exactly that kind of content. [G4]
- **Paid Services** (Cloud project with active billing): Google does not
  use prompts (including image files) or responses to improve products;
  processing under the DPA; prompts/responses logged "for a limited
  period" solely for prohibited-use detection/prevention, safety/security,
  and legal disclosure; transient storage/caching may occur in any country
  where Google or its agents have facilities. **No numeric retention
  period stated — Unverified duration.** [G4]
- EEA/Switzerland/UK: paid-service data terms apply even to unpaid quota;
  API Clients may only be made available there using Paid Services. [G4]
- Age: API users must be 18+; API Clients must not be directed at or
  likely accessed by under-18s. The Gemini path needs an 18+ posture. [G4]
- Current image models being paid-tier only mitigates the unpaid risk, but
  the app must still warn users and must never silently route human photos
  through unpaid quota. Pricing-page tables showing "Used to improve our
  products: Yes" in the Free column for models whose free tier is "Not
  available" are a documentation inconsistency; the terms govern. [G2][G4]

### 3.8 Content policy

Subject to Google's Generative AI Prohibited Use Policy, including
prohibitions on non-consensual intimate imagery, sexually explicit
content, deceptive impersonation, misrepresenting generated content as
solely human-created, and infringing others' rights. [G4][G9] The guide
warns users to hold rights to uploaded images. [G1] Exact classifier
behaviour for legitimate fashion categories (swimwear, lingerie, fitted
clothing) is **Unverified** and must be tested with consented adult
imagery in Step 3.

---

## 4. OpenAI

### 4.1 Nature of the offering

OpenAI's Image API is **general image generation/editing**. There is **no
dedicated virtual try-on endpoint or model**. Try-on would be
reference-image editing with a prompt. [O1][O4]

| Model ID | Positioning (official) |
|---|---|
| `gpt-image-2.6-sunburst` | Latest; detailed visual work / editing precision; default for new edits |
| `gpt-image-2.6-flare` | Latest; fast, high-quality everyday generation / quick iterations |
| `gpt-image-2.5-sunburst` / `gpt-image-2.5-flare` (+ `-2026-09-08` snapshots) | Previous generation; still supported in edits reference |
| `gpt-image-2` | **Deprecated**; custom sizes until scheduled shutdown **2027-02-10** |
| `gpt-image-1` family / DALL·E | Shut down — do not design for these |

The guide's opening still names the 2.5 pair while later sections and
pricing name 2.6 as latest (documentation lag). Design against 2.6
Sunburst/Flare; keep model IDs configurable. [O1][O2][O3][O4]

### 4.2 Capabilities relevant to try-on

Verified from [O1][O4]:

- Text-to-image (`POST /v1/images/generations`, `n` for multiple images)
  and editing/reference generation (`POST /v1/images/edits`): edit
  existing images, generate from reference images, mask-guided regional
  edits (mask is prompt guidance; exact shape not guaranteed),
  markup-guided edits on 2.5/2.6.
- Edits accept **up to 16 images** (URLs, base64 data URLs, or File IDs).
  Responses API offers multi-turn conversational editing. [O1][O4]
- Identity/product consistency: "Stable multi-turn edits… can help preserve
  details like a person's face or a product's shape. Details can still
  change." Known limitation: may struggle to maintain visual consistency
  for recurring characters or brand elements across generations. No
  quantitative fidelity guarantee; try-on fidelity **Unverified**. [O1]
- Inputs on GPT Image 2+ are processed at high fidelity automatically
  (legacy `input_fidelity` omitted), increasing input-token cost.
  `complexity` low/medium/high on 2.5/2.6 (default high) trades latency
  and unwanted changes. Complex prompts may take up to 2 minutes;
  streaming partials (0–3) cost +100 output tokens each. [O1][O4]

### 4.3 API, auth, inputs, outputs

- Image API: `POST /v1/images/generations`, `POST /v1/images/edits`.
  Responses API: image generation as a built-in tool (adds mainline-model
  token cost; conversational iteration). For a single try-on job the edits
  endpoint is the direct fit. [O1][O4]
- Auth: `Authorization: Bearer $OPENAI_API_KEY` (BYOK-compatible).
  Optional `safety_identifier` (hashed end-user ID, ≤128 chars)
  recommended for multi-user apps — send a hashed app-user ID, never raw
  PII. [O1][O4]
- Synchronous calls (optional streaming). Responses background mode exists;
  whether Batch API supports image edits for these models is
  **Unverified** — do not assume batch pricing. [O1][O5]
- Edits input: 1–16 images; JSON `images[]` with `image_url` (HTTPS URL or
  base64 data URL, maxLength 20,971,520 chars) or `file_id`; multipart
  also supported. Mask: same format/size as edited image, <50 MB, alpha
  required. Markup PNG ≤50 MB, ≤16,777,216 px, same dimensions as first
  image. Prompt ≤32,000 chars. Documented raster formats: PNG, JPEG, WebP
  (in specific contexts); an exhaustive input format/size table was not
  found — **Unverified** beyond the above; plan to transcode HEIC etc. to
  JPEG/PNG in preprocessing. [O1][O4]
- Output: base64 (`b64_json`); URL output unsupported for GPT Image
  models. Formats `png` (default), `jpeg`, `webp` (+ `gif`/`svg` special
  outputs on supported models/access); `output_compression` 0–100 for
  jpeg/webp; transparency requires png/webp. Recommended sizes
  1024×1024, 1536×1024, 1024×1536, `auto`; 2.5/2.6 custom sizes: edges
  multiples of 16, max edge 3840 px, aspect 1:3–3:1, total pixels
  655,360–8,294,400 (≈4K max). Resolutions above 2560×1440 on
  GPT-Image-2.5 are "experimental". Quality low/medium/high/xhigh/max/auto
  on 2.5/2.6; `n` 1–10 on edits. [O1][O4]

### 4.4 Pricing (official, accessed 2026-12-19)

Token-based; no flat per-image price for current models. [O1][O2][O3]

| Model | Text input /1M | Image input /1M | Cached image input /1M | Image output /1M |
|---|---|---|---|---|
| `gpt-image-2.6-sunburst` | $5.00 (cached $1.25) | $8.00 | $2.00 | $30.00 |
| `gpt-image-2.6-flare` | $5.00 (cached $1.25) | $8.00 | $2.00 | $30.00 |
| GPT-Image-2.5 Sunburst/Flare | $5.00 (cached $1.25) | $8.00 | $2.00 | $30.00 |

Cached-input pricing applies only via the Responses API image tool.
Per-image cost varies with size/quality/token consumption (guide worked
example: 824 output tokens → $0.02472 image-output cost, excluding
inputs). Historical per-image tables cover `gpt-image-2`/`gpt-image-1`
only and must not be presented as current prices. Regional/data-residency
endpoints: +10% for models released on/after 2026-03-05. **Cost
estimation for OpenAI is range-only pre-generation; exact cost comes from
response `usage`** — record usage per job. [O1][O2][O4]

### 4.5 Rate limits and tiers

Metrics include RPM, RPD, TPM, TPD, and IPM (images per minute), per
organization and project, varying by model. Usage tiers: Free ($100/month
usage limit), Build ($5 → $500/month), Launch ($100 → $5,000/month), Grow
($500 → $200,000/month). Per-model IPM/TPM for gpt-image-2.6 is **not
published** in the pages checked — OpenAI directs users to their account
limits page (**Unverified** public values). The app must handle 429s and
surface "check your OpenAI limits" rather than hard-coding numbers. Model
access is separate from tier; BYOK onboarding must test the key against
the actual model. [O3][O6]

### 4.6 Privacy, retention, training

- **Training:** data sent to the OpenAI API is not used to train or improve
  models (since 2023-03-01) unless the customer explicitly opts in.
  `/v1/images/generations` and `/v1/images/edits` are marked "Data used
  for training: No". [O5]
- **Retention:** abuse-monitoring logs (may contain prompts/responses and
  classifier metadata) retained **up to 30 days** by default (longer if
  legally required). Images endpoints: application-state retention None;
  abuse-monitoring retention 30 days. [O5]
- Exceptions: Responses API stores response data 30 days by default /
  `store=true`; Files API objects retained until deleted/expired; stored
  image edits (`previous_request_id`) expire 30 days after first saved
  edit. Prefer direct edits with `store=false` where possible. [O1][O5]
- Zero Data Retention / Modified Abuse Monitoring require prior OpenAI
  approval — not a self-serve toggle a BYOK user can be assumed to have.
  2.6/2.5 image models are ZDR-eligible. Under ZDR use
  `encrypted_edit_state` for multi-turn. [O1][O5]
- Image/file inputs are scanned for potential CSAM on submission; flagged
  images are retained for manual review even under ZDR/MAM. Privacy copy
  must reflect this. [O5]

### 4.7 Content policy

Prompts and generated images are filtered; `moderation` parameter `auto`
(default) or `low` on GPT Image generation. Blocked requests may return
`error.code = "moderation_blocked"` with coarse categories and stage
(input/output) — map to user-friendly, non-retryable errors. Usage
Policies (effective 2026-12-17) prohibit non-consensual intimate content,
use of someone's likeness without consent in ways that could confuse
authenticity, sexualising anyone under 18, deceit/impersonation, IP
infringement, and circumventing safeguards. [O1][O7] Consent attestation,
adults-only try-on, and conservative handling of revealing garments are
product requirements. Exact moderation behaviour for swimwear/lingerie/
fitted clothing is **Unverified**; do not default to `moderation: "low"`
without a recorded policy decision.

---

## 5. Replicate

Replicate is a general model-hosting marketplace, **not** a virtual try-on
provider. Models are published by third-party owners and run on Replicate
infrastructure; Third-Party Terms apply per model, and Replicate disclaims
liability for Customer Data / Community Models. Every model must be vetted
individually for licence, inputs, pricing, and stability. There is no
platform-level "Replicate virtual try-on capability" or fidelity guarantee.
[R24] (Source IDs [R#] map to the Replicate list in §7.)

### 5.1 Verified try-on models (not an exhaustive catalogue)

**`prunaai/p-image-try-on`** (Pruna; appears in Replicate's official-models
collection) — person photo + garment image(s) → person wearing garments,
"keeping their face, pose, and body intact" (vendor claim). Inputs:
`person_image`, `garment_images` (array; **up to 6 recommended, up to 11
supported**), `reference_pose` (**Experimental**), `prompt`
(**Experimental**), `turbo`, `seed`, `preserve_input_size` (default true),
`output_format` (default `jpg`), `output_quality` (default 95). Pricing:
**$0.015 first garment + $0.008 per additional garment** (e.g. 4 garments
= $0.039). Licence/commercial terms and input format/size limits:
**Unverified — blocking before commercial use.** [R16][R17]

**`cuuupid/idm-vton`** (IDM-VTON, KAIST research model, community-published)
— **non-commercial use only; code and checkpoints under CC BY-NC-SA 4.0.**
Disqualified for a commercial product unless separately licensed; record
as a hard constraint. Inputs: `human_img` (3:4 guidance), `garm_img`,
`garment_des`, `category` (default `upper_body`; full enum **Unverified**),
optional `mask_img`, `crop`, `force_dc`, `steps` (default 30), `seed`.
Per-run cost approximate and version-dependent (~$0.023–$0.034 across
versions; exact current default-version price **Unverified**). No
maintenance/stability guarantees; some old versions are disabled for
failing setup — community-model fragility. [R18][R19][R20]

**`zsxkib/dream-o`** — unified image customization including virtual try-on
(tops, bottoms, glasses, hats, multiple garments); try-on/style stability
caveats noted; ~$0.42/run (varies); Apache-2.0 for the original project,
FLUX.1-dev backbone licensing **Unverified** for commercial output use.
Not recommended without vetting. Disabled try-on versions elsewhere on the
platform are cited only as platform-risk evidence. [R22]

### 5.2 API workflow

- Auth: `Authorization: Bearer <REPLICATE_API_TOKEN>`. [R21]
- `POST https://api.replicate.com/v1/predictions` with `version` + `input`
  (+ optional `webhook`, `webhook_events_filter`). Official models may use
  `{owner}/{model}`; **all other models require a pinned version**
  (`{owner}/{model}:{version_id}`). Files as HTTP URLs or data URLs (data
  URLs for small files ≤256 KB; URL for larger/reused). Official-model
  shortcut: `POST /v1/models/{owner}/{model}/predictions`. [R21]
- Optional sync: `Prefer: wait` (1–60 s); default async. Poll
  `GET /v1/predictions/{id}` (`starting | processing | succeeded | failed |
  canceled`; `aborted` for deadline-before-start). Cancel via
  `POST /v1/predictions/{id}/cancel`. `Cancel-After` header (min 5 s)
  sets a deadline: aborted (never started) = no charge; canceled (started)
  = pay for time run. Predictions time out after 30 minutes running.
  [R21][R25]
- Webhooks: HTTPS URL; events `start | output | logs | completed`;
  `output`/`logs` throttled to once per 500 ms; retries on network
  problems; no redirect following; must be idempotent. [R21]
- Model discovery: `GET https://api.replicate.com/v1/search` (**beta** —
  may change); version schema via API tab / `openapi_schema`. [R21]
- Outputs: model-defined file URL(s) on `replicate.delivery`. **API
  prediction inputs/outputs/logs are automatically removed after 1 hour**
  — download immediately. [R21][R26]

### 5.3 Pricing and rate limits (official)

Pay-as-you-go; no subscription required for API use. Public/official models
are commonly priced per output or by compute time; private/custom models
bill setup + idle + active time. Published hardware rates include CPU
$0.000100/s, Nvidia T4 $0.000225/s, L40S $0.000975/s, A100 80GB
$0.001400/s, H100/H200 $0.001525/s (multi-GPU and committed-spend variants
listed). Per-model approximate run costs vary with inputs — in-product
estimates for compute-billed models must be labelled approximate. The
end-user's token spends their own Replicate balance. [R27]

Rate limits: **600 prediction creates/minute; 3,000 other requests/minute**
(short bursts allowed; `429` with reset hint). Stronger limits as credit
approaches running out; accounts with granted credit but no payment
method: **1 request/second, max 6/minute**. No published per-model
concurrency guarantee for community models (**Unverified**) — handle
queueing/cold starts via async jobs + deadlines. [R28]

### 5.4 Privacy, retention, training

- **API predictions:** input parameters, output values/files, and logs
  **automatically removed after 1 hour** by default; output URL becomes
  `null` after removal. Save copies before removal. [R26][R21]
- **Web-interface predictions:** kept **indefinitely** (manual dashboard
  delete). The product must never route user photos through the web
  playground. [R26]
- Privacy Policy (last updated 2026-04-01): general personal-information
  policy; Replicate as processor/service provider; retention "as long as
  necessary" plus legal/abuse-prevention; residual backups for a limited
  period. It contains **no explicit "we never train on your content"
  commitment** in the text reviewed — training use **Unverified**; do not
  promise no-training for Replicate without written confirmation / DPA
  review. [R29]
- Inputs are processed by the third-party model under Third-Party Terms;
  licence violations (e.g. commercial use of a non-commercial model) are
  prohibited by the Acceptable Use Policy. Per-model data handling beyond
  platform retention: **Unverified** per model. [R24][R30]

---

## 6. Provider recommendation per task type (proposed)

Task types are defined in [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md).
"Primary" = default routing when the user has that provider connected;
users always choose provider/model explicitly in Try-On Studio, and the
router only offers models whose capability registry entry supports the task.

| Task type | Primary | Secondary / experimental | Not offered | Reasoning |
|---|---|---|---|---|
| **1. Garment Virtual Try-On** (tops/bottoms/one-pieces) | FASHN `tryon-max` (quality) / `tryon-v1.6` (fast, cheap, Stable) | Replicate `prunaai/p-image-try-on` **after licence confirmation** (multi-garment advantage); Gemini/OpenAI editing labelled *experimental try-on* | IDM-VTON (non-commercial); Google Cloud VTO (auth + deprecation) | Only FASHN is purpose-built with structured person+garment inputs, fixed credit pricing, and explicit no-training terms. v1.6 caps detail at 864×1296; tryon-max is Preview — lifecycle risk accepted and monitored |
| **2. Product-to-Model** (product → generated model) | FASHN `product-to-model` (Preview) | Gemini/OpenAI text-to-image with product reference | — | Purpose-built; clearly separated from identity-preserving try-on in UX copy |
| **3. Model Editing** (pose/background/styling changes to a model photo) | Gemini (character-reference budgets, mask editing on Nano Banana 3) or OpenAI (stable multi-turn edits) | FASHN `edit` / Agent Images (Experimental) | — | General editors are designed for this; identity still not guaranteed — label accordingly |
| **4. General Object Editing** (bags, jewelry, accessories, non-wearables placed/held) | FASHN `tryon-max` for wearables (shoes/hats/jewelry/bags); Gemini/OpenAI editing for non-wearables | Replicate vetted editing models (per-model vetting) | Any claim that arbitrary objects can be "worn" | Wearable vs non-wearable split is a confirmed product rule; non-wearables are editing, not try-on |
| **5. Image Enhancement** (upscale, cleanup) | Provider-native where verified (e.g. FASHN Agent upscale, Experimental; Gemini Nano Banana 3 upsampling) | OpenAI/Gemini editing at higher output size | Dedicated enhancer claims without verification | No dedicated enhancement API verified in this research; validate in Step 3/4 |
| **6. Background Editing** (replace/remove background) | FASHN `background-remove` (Experimental, 1 credit) for removal; Gemini/OpenAI editing for replacement scenes | FASHN Agent Images (Experimental) | — | Removal is a defined single-task; scene replacement is general editing |

Cross-cutting rules:

- Capability flags must distinguish `dedicated_try_on` from
  `reference_image_editing`; UX copy, cost display, and privacy notices
  differ per provider (and per Gemini paid/unpaid status).
- Cost estimation: exact for FASHN credits and Replicate per-output models;
  near-exact for Gemini fixed token-per-size (plus input/thinking tokens);
  range-only for OpenAI and Replicate compute-billed models.
- Model IDs, prices, and limits must be configurably updatable — all
  vendors show active deprecation churn (Gemini 2.5 Flash Image → 2027-03-15;
  gpt-image-2 → 2027-02-10; Cloud VTO → 2027-03-15; FASHN v1.6 legacy).
- Backend downloads outputs immediately for every provider (FASHN CDN
  3 days / base64 60 min; Replicate 1 hour; Gemini/OpenAI base64 in
  response). Provider URLs are never user-facing storage.

---

## 7. Sources (official domains only, accessed 2026-12-19)

### FASHN [F#]

- [F1] Virtual Try-On v1.6 — https://docs.fashn.ai/api-reference/tryon-v1-6
- [F2] Try-On Max — https://docs.fashn.ai/api-reference/tryon-max
- [F3] API Fundamentals — https://docs.fashn.ai/api-overview/api-fundamentals
- [F4] Data Retention & Privacy — https://docs.fashn.ai/api-overview/data-retention-privacy
- [F5] Model Lifecycle — https://docs.fashn.ai/api-overview/model-lifecycle
- [F6] Agent Images — https://docs.fashn.ai/api-reference/agent-images
- [F7] Webhooks — https://docs.fashn.ai/api-overview/webhooks
- [F8] Error Handling — https://docs.fashn.ai/api-overview/error-handling
- [F9] Image Preprocessing Best Practices — https://docs.fashn.ai/guides/image-preprocessing-best-practices
- [F10] Product to Model — https://docs.fashn.ai/api-reference/product-to-model
- [F11] Edit — https://docs.fashn.ai/api-reference/edit
- [F12] Pricing & Plans — https://fashn.ai/pricing
- [F13] Legal Center — https://fashn.ai/legal
- [F14] Privacy Policy — https://fashn.ai/legal/privacy-policy
- [F15] Terms of Service — https://fashn.ai/legal/terms-of-service
- Background Remove — https://docs.fashn.ai/api-reference/background-remove

### Google [G#]

- [G1] Nano Banana image generation — https://ai.google.dev/gemini-api/docs/image-generation
- [G2] Gemini Developer API pricing — https://ai.google.dev/gemini-api/docs/pricing
- [G3] Gemini API rate limits — https://ai.google.dev/gemini-api/docs/rate-limits
- [G4] Gemini API Additional Terms of Service — https://ai.google.dev/gemini-api/docs/terms
- [G5] Image understanding (Google Cloud) — https://docs.cloud.google.com/gemini/platform/models/capabilities/image-understanding
- [G6] Generate Virtual Try-On Images (Google Cloud) — https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/capabilities/generate-virtual-try-on-images
- [G7] Virtual Try-On model page — https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/vto/virtual-try-on-001
- [G8] Gemini platform pricing (Google Cloud) — https://cloud.google.com/model-garden/pricing
- [G9] Generative AI Prohibited Use Policy — https://policies.google.com/terms/generative-ai/use-policy

### OpenAI [O#]

- [O1] Image generation guide — https://platform.openai.com/docs/guides/image-generation
- [O2] Pricing — https://platform.openai.com/pricing
- [O3] GPT-Image-2.6 Sunburst model page — https://developers.openai.com/api/docs/models/gpt-image-2.6-sunburst
- [O4] Create image edit (API reference) — https://developers.openai.com/api/reference/resources/images/methods/edit
- [O5] Data controls — https://developers.openai.com/api/docs/guides/your-data
- [O6] Rate limits — https://developers.openai.com/api/docs/guides/rate-limits
- [O7] Usage policies — https://openai.com/policies/usage-policies/

### Replicate [R#]

- [R16] prunaai/p-image-try-on — https://replicate.com/prunaai/p-image-try-on
- [R17] p-image-try-on version API schema — https://replicate.com/prunaai/p-image-try-on/versions/19e37f4015a3d87bccfdffd47402da995482fd6065154f5db1324b53ab792589/api
- [R18] cuuupid/idm-vton + readme — https://replicate.com/cuuupid/idm-vton
- [R19] idm-vton version API schema — https://replicate.com/cuuupid/idm-vton/versions/5b497e82ddd8a147b41534a4875f8f72fd284cb9500a2cbb78f0448f53d0220a/api
- [R20] idm-vton version pages (approx. run cost) — https://replicate.com/cuuupid/idm-vton/versions/17fcdc4ce5364f40e0b9c12e8c2ea9379e5d6641b1603fbea16eaac57f50141b
- [R21] HTTP API reference — https://replicate.com/docs/reference/http
- [R22] zsxkib/dream-o; official models collection — https://replicate.com/zsxkib/dream-o · https://replicate.com/collections/official
- [R24] Terms of Service — https://replicate.com/terms
- [R25] Prediction lifecycle — https://replicate.com/docs/topics/predictions/lifecycle
- [R26] Data retention; output files — https://replicate.com/docs/topics/predictions/data-retention
- [R27] Pricing — https://replicate.com/pricing
- [R28] Rate limits — https://replicate.com/docs/topics/predictions/rate-limits
- [R29] Privacy policy — https://replicate.com/privacy
- [R30] Acceptable Use Policy — https://replicate.com/acceptable-use-policy

---

## 8. Open validation items (before / during Step 3)

1. FASHN lifecycle re-check: is `tryon-max` still Preview, Agent still
   Experimental, v1.6 still supported? Any model-discovery/balance API or
   cancellation endpoint? v1.6 input limits?
2. Replicate `prunaai/p-image-try-on` licence/commercial terms and input
   limits — **blocking** for commercial use.
3. Replicate no-training stance — written/DPA confirmation before any
   privacy claim.
4. Gemini Developer-API input size limits; paid-log retention duration;
   per-model rate limits for 2.1 / 3.1 Flash / Lite / Pro; Interactions vs
   `generateContent` parity per model.
5. OpenAI per-model IPM/TPM (account-specific); exhaustive edit input
   format/size table; Batch support for image edits.
6. Try-on fidelity (identity, garment pattern/logo/colour, fit/drape,
   hands, proportions) for every candidate — consented test set + rubric.
7. Moderation behaviour for legitimate fashion categories on all providers.
8. Google Cloud VTO successor (if any) after 2027-03-15 retirement — only
   if the enterprise provider type is ever adopted.
