# Gemini & OpenAI Image Generation/Editing — Official-Documentation Research Note

- **Project:** AI Virtual Try-On Studio (Android Kotlin/Compose first, FastAPI backend, BYOK)
- **Access date for all sources:** 2026-12-19
- **Scope rule:** Official documentation / pricing / privacy / policy pages only
  (`ai.google.dev`, `cloud.google.com` / `docs.cloud.google.com`,
  `platform.openai.com`, `developers.openai.com`, `openai.com`,
  `policies.google.com` as linked from the Gemini terms).
  No third-party figures are used. Anything not found on an official page is
  marked **UNVERIFIED**.
- **Citation style:** `[G#]` = Google source, `[O#]` = OpenAI source; full URLs
  in §5.

---

## 0. Headline verdict for virtual try-on

1. **Neither the Gemini API (Nano Banana) nor the OpenAI Image API is a
   dedicated virtual try-on API.** Both are general-purpose image
   generation/editing systems that accept reference images + a prompt. Any
   try-on behaviour is prompt-driven editing, not a structured
   person-image + garment-image contract. [G1][O1]
2. **Exception — Google Cloud (not the Gemini Developer API):** Google Cloud's
   Gemini platform documents a dedicated **`virtual-try-on-001`** model:
   person image + product image(s) in, image of the person wearing the
   product out, priced at **$0.06 per image** [G6][G7][G8]. It requires a
   Google Cloud project, billing, region selection and OAuth/ADC credentials —
   **not** a simple BYOK API key — and the model page lists
   **deprecation 2026-09-14 / retirement 2027-03-15** [G7]. The same Cloud
   page also lists the Nano Banana models as "supporting generating virtual
   try-on images" [G6], i.e. Google itself positions general editing models
   for this task on Cloud, while the Gemini Developer API guide makes no
   try-on-specific claim [G1].
3. **Identity/garment preservation is a soft claim on both sides.**
   Gemini documents character-consistency and high-fidelity object reference
   budgets (see §1.2) [G1]. OpenAI documents "stable multi-turn edits" that
   "can help preserve details like a person's face or a product's shape" but
   warns "Details can still change", and lists recurring-character/brand
   consistency as a known limitation [O1]. Neither guarantees identity,
   logo, pattern or colour fidelity. **Empirical validation is mandatory
   before promising try-on quality in the product.**
4. **BYOK fit:** Both Gemini API and OpenAI API authenticate with a
   user-supplied API key, so both fit the BYOK design [G1][O4]. The dedicated
   Google Cloud try-on model does **not** fit a simple API-key BYOK flow
   (OAuth/service-account + project + region) [G6] — treat it as a separate
   provider type if adopted.
5. **Privacy asymmetry to surface in UX:** Gemini **unpaid** quota content is
   used to improve Google products and may be human-reviewed; **paid** quota
   content is not used to improve products [G2][G4]. Current Gemini image
   models are **paid-tier only** on the pricing page [G2], which mitigates
   this, but the app must still warn users. OpenAI API data is **not used
   for training by default** (since 2023-03-01, unless explicit opt-in), with
   abuse-monitoring retention up to 30 days [O5].

---

## 1. Google Gemini

### 1.1 Current image models (Gemini API, "Nano Banana")

As listed in the official image-generation guide on 2026-12-19 [G1]:

| Model ID | Name | Official positioning | Output sizes |
|---|---|---|---|
| `gemini-nano-banana-3` | Nano Banana 3 | Latest high-efficiency generation/editing; native alpha transparency, layer decomposition, object segmentation, dense visual perception, Search grounding | 1K, 2K, 4K, 8K |
| `gemini-nano-banana-2.1` | Nano Banana 2.1 | High-efficiency workhorse; multi-turn consistency, text rendering, Search grounding | 1K, 2K, 4K |
| `gemini-3.1-flash-lite-image` | Nano Banana 2 Lite | Fastest/cheapest; **not optimised for multiple reference inputs or multi-turn sequential editing** | 1K (per Cloud specs [G5]) |
| `gemini-3.1-flash-image` | Nano Banana 2 | Previous-generation workhorse; multi-reference consistency; adds 512px (0.5K) | 0.5K, 1K, 2K, 4K |
| `gemini-3-pro-image` | Nano Banana Pro | Premium/complex tasks, reasoning ("Thinking"), brand consistency, high-fidelity text | 1K, 2K, 4K |
| `gemini-2.5-flash-image` | Nano Banana (legacy) | Legacy; **deprecated, shutdown 2027-03-15**, migrate to 3.1 Flash Lite Image [G2] | ~1K class (1290 tokens/image) |

- Imagen models are **shut down** in the Gemini API; Google directs all image
  generation to Nano Banana [G1].
- **All generated images include a SynthID watermark** [G1]. Product/legal
  must account for this (cannot promise watermark-free output).

### 1.2 Capabilities relevant to try-on

Verified from [G1] unless noted:

- **Text-to-image:** yes, conversational native generation.
- **Image editing (text + image → image):** yes; add/remove/modify elements,
  style and colour changes; multi-turn editing via `previous_interaction_id`.
- **Reference images:** up to **14** reference images can be mixed.
  - Nano Banana 3 / 2.1 / 3.1 Flash Image: up to **10 object images** "with
    high-fidelity" + up to **4 character images** "to maintain character
    consistency".
  - Gemini 3 Pro Image: up to **6 object** + **5 character** + **3 style**
    reference images (14 total; limitations section phrases Pro as "5 images
    with high fidelity, and up to 14 images in total" — see §4 gaps).
  - `gemini-2.5-flash-image` "works best with up to 3 images as input".
- **Identity/character consistency:** claimed as character-consistency /
  character-resemblance support within the budgets above. No quantitative
  identity-preservation guarantee is published. **UNVERIFIED** for
  photorealistic identity retention in try-on specifically.
- **Garment/product consistency:** only via the generic "objects with
  high-fidelity" reference claim and Pro's "brand consistency" positioning.
  No garment-specific (fit, drape, logo, pattern) claim in the Gemini API
  guide. **UNVERIFIED** for try-on fidelity.
- **Mask editing:** Nano Banana 3 supports hard mask-based editing (binary
  PNG mask; unmasked pixels preserved; base image 512×512 to 2K patch
  budget, max 8:1) [G1] — potentially useful for garment-region-constrained
  edits, but not a try-on feature per se.
- **Transparency/layers/segmentation/upsampling/SVG:** Nano Banana 3 only
  (alpha PNG, 3–6 layer decomposition, object segmentation, direct
  upsampling to 2K/4K/8K, layered SVG) [G1]. Relevant to product-cutout
  preprocessing, not core try-on.
- **Limitations stated by Google:** model won't always follow the exact
  number of outputs requested; Search grounding doesn't support real-world
  images of people from web search; complex/4K/8K high-thinking requests
  "can take several minutes" (client timeout ≥300s advised);
  `max_output_tokens` unsupported for image models and does not cap billed
  image tokens [G1].

**Dedicated try-on (Google Cloud only):** `virtual-try-on-001` — image input
and output only (no text), virtual try-on + person generation supported,
max 2 images per prompt, max 4 output images, output aspect/resolution same
as input, PNG/JPEG only, candidateCount 1–4, GA 2026-01-20, deprecation
2026-09-14, retirement 2027-03-15, listed regions in US/Canada/Europe/APAC/
Middle East [G7]. REST: `POST https://{REGION}-aiplatform.googleapis.com/v1/projects/{PROJECT_ID}/locations/{REGION}/publishers/google/models/virtual-try-on-001:predict`
with `personImage` + `productImages[]` and `sampleCount` 1–4 [G6].

### 1.3 API surface, auth, sync/async

- **Endpoint (Gemini API):** `POST https://generativelanguage.googleapis.com/v1beta/interactions`
  (Interactions API), header `x-goog-api-key: $GEMINI_API_KEY`,
  `Api-Revision: 2026-05-20` in examples [G1]. A legacy `generateContent`
  surface is referenced in Cloud docs [G5]; the current guide teaches
  Interactions. Which surface to standardise on for every model is a
  Step-2/3 validation item (**UNVERIFIED** per-model parity).
- **SDKs shown:** Python `google-genai` (`from google import genai`),
  JavaScript `@google/genai`, Java, Go, C#, REST, CLI [G1]. No official
  Kotlin/Android SDK is shown in the guide — backend-mediated calls fit the
  planned FastAPI architecture anyway. (Android SDK existence: **UNVERIFIED**
  in this research.)
- **Auth:** API key (BYOK-compatible). Paid status depends on the Cloud
  project linked to the key having an active billing account [G4].
- **Sync/async:** Interactions calls are synchronous request/response
  (long-running; ≥300s timeout advised for heavy cases [G1]). A **Batch API**
  exists at 50% of standard token prices [G2] — asynchronous bulk path;
  exact batch latency/SLA for image models **UNVERIFIED** here.
  `previous_interaction_id` provides stateful multi-turn editing [G1].
- **Output payload:** base64 image data in the interaction response
  (`interaction.output_image.data`) [G1].

### 1.4 Input requirements; output formats/resolutions

Input (Google Cloud image-understanding specs, which cover the same models
[G5]; Gemini-API-specific inline limits were not separately confirmed —
**treat Cloud numbers as indicative, UNVERIFIED for the Developer API**):

- MIME types: `image/png`, `image/jpeg`, `image/webp`, `image/heic`,
  `image/heif` for Nano Banana models [G5].
- Max images per prompt: 14 (3 for `gemini-2.5-flash-image`; 2 for
  `virtual-try-on-001`) [G5][G7].
- Cloud file-size ceilings are large (e.g. 256 MB inline part on
  GenerateContent for current models; 7 MB inline/console for
  `virtual-try-on-001` and 2.5 Flash Image) [G5]. The app should impose its
  own much smaller upload limits regardless.

Output [G1][G5]:

- Formats: PNG / JPEG via `response_format.mime_type` (Nano Banana 3
  defaults to JPEG for opaque output when unspecified; transparent requires
  PNG). Layered SVG only for the SVG task on Nano Banana 3.
- Aspect ratios (current models): 1:1, 2:3, 3:2, 3:4, 4:3, 4:5, 5:4, 9:16,
  16:9, 21:9, plus 1:4, 4:1, 1:8, 8:1 on Nano Banana 3 / 2.1 / 3.1 Flash
  Image. Pro and 2.5 Flash Image use the 10-ratio set. Default: match input
  image size, else 1:1.
- Resolutions: 1K = 1024×1024 at 1:1 (1120 output tokens); 2K = 2048×2048
  (1680 tokens on 3/2.1/3.1-Flash; 1120 on Pro); 4K = 4096×4096 (3780 tokens
  Nano Banana 3; 2520 on 2.1/3.1-Flash; 2000 on Pro); 8K = 8192×8192
  (11340 tokens, Nano Banana 3 only); 0.5K = 512×512 (747 tokens, 3.1 Flash
  Image only). Full per-ratio pixel tables are in [G1].

### 1.5 Pricing (official, accessed 2026-12-19)

All current Gemini image models are **paid-tier only** ("Not available" on
Free Tier) on the pricing page [G2]. Standard (synchronous) rates; Batch is
50% where listed. Input and text/thinking output are billed in addition to
image output.

| Model | Input /1M tok | Text+thinking out /1M | Image out /1M | Per-image equivalents (official) |
|---|---|---|---|---|
| `gemini-nano-banana-3` | $1.50 | $7.50 | $30.00 | 1K $0.0336 · 2K $0.0504 · 4K $0.113 · 8K $0.3402 (Batch: $0.0168/$0.0252/$0.0567/$0.1701) |
| `gemini-nano-banana-2.1` | $1.50 | $7.50 | $30.00 | 1K $0.0336 · 2K $0.0504 · 4K $0.113 (Batch half) |
| `gemini-3.1-flash-image` | $0.50 | $3.00 | $60.00 | 0.5K $0.045 · 1K $0.067 · 2K $0.101 · 4K $0.151 |
| `gemini-3.1-flash-lite-image` | $0.25 | $1.50 | $30.00 | 1K $0.0336 (Batch $0.0168) |
| `gemini-3-pro-image` | $2.00 (image input = 560 tok ≈ $0.0011/image) | $12.00 | $120.00 | 1K/2K $0.134 · 4K $0.24 |
| `gemini-2.5-flash-image` (deprecated) | $0.30 | $2.50 text | $30.00 | $0.039/image (Batch/Flex $0.0195; Priority $0.0702) |

- Search grounding (where used): 5,000 free requests/month shared across
  Gemini 3+ models, then $14 per 1,000, daily cap 1,500 [G2]. Not needed
  for try-on; keep off by default.
- **Google Cloud `virtual-try-on-001`: $0.06 per image** (1 person image +
  1 clothing image) [G8]. Cloud Nano Banana token pricing may differ from
  Developer-API pricing (regional uplifts etc.) — **UNVERIFIED** in detail
  here; do not mix the two price lists.
- Pricing-change notice: paid pricing changes take effect 30 days after
  posting (new services immediately) [G4]. Cost-estimation UI must be
  labelled as estimate and re-checked at integration time.

### 1.6 Rate limits / tiers

- Limits are **per project, not per API key**; dimensions RPM / input TPM /
  RPD (RPD resets midnight Pacific); IPM applies to image models;
  "specified rate limits are not guaranteed" [G3].
- Usage tiers: Free (active project/trial) → Tier 1 (billing set up;
  prepay usually $5 minimum; billing cap $250) → Tier 2 ($100 prepay, or
  $100 paid + 3 days postpay; cap $2,000) → Tier 3 ($1,000 prepay, or
  $1,000 paid + 30 days; cap $20,000–$100,000+) [G3].
- Spend-based limits (rolling 10 min, account-dependent): Tier 1 $10,
  Tier 2 $200, Tier 3 $200 [G3]. **This can throttle a BYOK user quickly at
  2K/4K; the app must handle 429 `RESOURCE_EXHAUSTED` gracefully.**
- Published per-model table found only for **`gemini-nano-banana-3`**:
  Free = not supported; Tier 1 = 100 RPM / 500,000 TPM / 1,000 RPD;
  Tier 2 = 1,000 / 1,000,000 / 15,000; Tier 3 = 5,000 / 10,000,000 /
  Unlimited [G3]. Equivalent published tables for the other image models
  were **not found** on the official page — Google directs users to AI
  Studio for active limits. **UNVERIFIED** for 2.1 / 3.1 Flash / Lite / Pro.

### 1.7 Data retention, training use, privacy

From the Gemini API Additional Terms (effective 2026-03-23) [G4] and pricing
page [G2]:

- **Unpaid Services** (AI Studio direct use, unpaid Gemini API quota):
  Google uses submitted content and generated responses "to provide,
  improve, and develop Google products and services and machine learning
  technologies"; human reviewers may read/annotate/process API input and
  output (disconnected from account/key/project first); explicit warning:
  **"Do not submit sensitive, confidential, or personal information to the
  Unpaid Services."** Human model photos are exactly the kind of personal
  content this warns about.
- **Paid Services** (Gemini API via a Cloud project with active billing):
  Google "doesn't use your prompts (including … files such as images …) or
  responses to improve our products"; processing under the Data Processing
  Addendum; prompts/responses logged "for a limited period" solely for
  prohibited-use detection/prevention, safety/security, and legal/regulatory
  disclosure; data may be stored transiently/cached in any country where
  Google or its agents have facilities. **No numeric retention period is
  stated** in the terms excerpt — **UNVERIFIED** duration.
- **EEA/Switzerland/UK:** paid-service data terms apply even to unpaid quota,
  and API Clients may only be made available to users there using Paid
  Services [G4].
- **Age:** API users must be 18+; API Clients must not be directed at or
  likely accessed by under-18s [G4]. The app needs an 18+ posture for the
  Gemini provider path.
- Pricing page summarises: Free = "Content used to improve our products";
  Paid = "Content **not** used to improve our products" [G2]. Note the
  per-model tables still print "Yes" in the Free column for models whose
  free tier is "Not available" — a documentation inconsistency (see §4).

### 1.8 Content policy (people / clothing)

- Use is subject to Google's Generative AI Prohibited Use Policy [G4][G9],
  including prohibitions relevant here: non-consensual intimate imagery,
  sexually explicit content, impersonating an individual without explicit
  disclosure in order to deceive, misrepresenting generated content as
  solely human-created, infringing others' rights (incl. privacy/IP), and
  circumventing safety filters.
- The image guide itself warns: have rights to uploaded images; don't
  generate content infringing others' rights or that deceives/harasses/
  harms [G1]. Safety features block harmful content; bypass attempts are
  prohibited; less-restrictive safety settings may require Google review
  [G4].
- Practical consequence: consent/likeness handling, minor exclusion, and
  swimwear/lingerie try-on prompts may be blocked or policy-sensitive.
  Exact classifier behaviour for fashion try-on is **UNVERIFIED** and must
  be tested with representative (consented, adult) imagery in Step 3.

---

## 2. OpenAI

### 2.1 Current image models

From the official image-generation guide, model page, edits reference and
pricing page on 2026-12-19 [O1][O2][O3][O4]:

| Model ID | Positioning (official) |
|---|---|
| `gpt-image-2.6-sunburst` | Latest; detailed visual work / editing precision; default model for new edits [O4] |
| `gpt-image-2.6-flare` | Latest; fast, high-quality everyday generation / quick iterations |
| `gpt-image-2.5-sunburst` (+ `-2026-09-08` snapshot) | Previous generation; still listed as supported in edits reference |
| `gpt-image-2.5-flare` (+ `-2026-09-08` snapshot) | Previous generation; still supported |
| `gpt-image-2` | **Deprecated**; custom sizes supported until scheduled shutdown **2027-02-10** [O4]; always processes image inputs at high fidelity [O1] |
| `gpt-image-1` family / DALL·E | Shut down (`gpt-image-1` shut down 2026-10-23 per guide) [O1] — do not design for these |

Note the guide's opening paragraph still names the 2.5 pair while later
sections and pricing name 2.6 as latest — documentation lag (see §4).
Design against **2.6 Sunburst/Flare**, keep model IDs configurable.

### 2.2 Capabilities relevant to try-on

Verified from [O1][O4]:

- **Text-to-image:** yes (`POST /v1/images/generations`, `n` for multiple
  images).
- **Image editing / reference-based generation:** yes
  (`POST /v1/images/edits`): edit existing images, generate new images using
  other images as reference, mask-guided regional edits (mask is prompt
  guidance; exact shape not guaranteed), markup-guided edits on 2.5/2.6
  (transparent PNG annotation layer over first image).
- **Reference images:** edits endpoint accepts **up to 16 images** (URLs,
  base64 data URLs, or File IDs) in JSON form [O4]. Responses API accepts
  input images by URL, base64 data URL, or file ID, with multi-turn
  conversational editing [O1].
- **Identity/product consistency:** "Stable multi-turn edits use the
  original image and the previous turn as context. This can help preserve
  details like a person's face or a product's shape. Details can still
  change." Continuation via stored edits (`previous_request_id`, request
  IDs expire 30 days after first saved edit) or, under ZDR, via
  `encrypted_edit_state` [O1]. Known limitation: "may occasionally struggle
  to maintain visual consistency for recurring characters or brand elements
  across multiple generations" [O1]. No quantitative identity/garment
  fidelity guarantee. **UNVERIFIED** for try-on specifically.
- **Input fidelity:** legacy `input_fidelity` parameter; omit for GPT Image
  2 and later (inputs processed at high fidelity automatically, increasing
  input-token cost) [O1][O4].
- **Complexity control:** `complexity` low/medium/high on 2.5/2.6 (default
  high); higher complexity may increase latency and unwanted changes; no
  separate fee [O1].
- **Latency:** complex prompts may take up to 2 minutes [O1]. Streaming with
  0–3 partial images is supported (each partial +100 output tokens) [O1].
- **No dedicated virtual try-on endpoint/model** is documented. Try-on =
  reference-image editing with a prompt.

### 2.3 API surface, auth, sync/async

- **Image API:** `POST /v1/images/generations`, `POST /v1/images/edits`
  [O1][O4]. **Responses API:** image generation as a built-in tool inside a
  conversation (mainline model at top level, image model in tool config;
  `action` auto/generate/edit) [O1]. For a single try-on job, the Image API
  edits endpoint is the direct fit; Responses adds conversational iteration
  and mainline-model token cost.
- **Auth:** `Authorization: Bearer $OPENAI_API_KEY` [O4] (BYOK-compatible).
  Optional `safety_identifier` (hashed end-user ID, ≤128 chars) recommended
  for multi-user apps [O1][O4] — the backend should send a hashed app-user
  ID, never raw PII.
- **SDKs:** official Python (`openai`) and TypeScript examples in guide
  [O1]; other official SDKs referenced in rate-limit docs [O6]. No Android/
  Kotlin SDK is presented — backend mediation assumed.
- **Sync/async:** Image API calls are synchronous (optional streaming of
  partials). Responses API has a background mode (data-control docs mention
  ~10-minute disk retention for polling; 2h/8h windows for ZDR projects)
  [O5]. Whether Batch API supports image edits for these models:
  **UNVERIFIED** in this research — do not assume async batch pricing.

### 2.4 Input requirements; output formats/resolutions

Input [O1][O4]:

- Edits: 1–16 images; JSON `images[]` with `image_url` (HTTPS URL or base64
  data URL, maxLength 20,971,520 chars) or `file_id`; multipart upload also
  supported by the endpoint family. Mask/markup constraints: mask same
  format/size as edited image, <50 MB, alpha channel required; markup PNG
  ≤50 MB, ≤16,777,216 pixels, same dimensions as first image.
- Explicitly documented raster input formats in the guide: PNG, JPEG, WebP
  (stated for SVG-output edits and ZDR edit-state turns). An exhaustive
  input-format/size table for standard edits was **not found** —
  **UNVERIFIED** beyond the above; validate HEIC etc. in Step 3 (plan to
  transcode to JPEG/PNG in preprocessing).
- Prompt max length 32,000 chars on edits [O4].

Output [O1][O4]:

- Base64-encoded image data (`b64_json`); URL output unsupported for GPT
  Image models.
- Formats: `png` (default), `jpeg`, `webp` (+ `gif`/`svg` special outputs
  on supported models/access). `output_compression` 0–100 for jpeg/webp.
  Transparent background requires png/webp.
- Sizes: recommended 1024×1024, 1536×1024, 1024×1536, `auto`; Sunburst/
  Flare (2.5/2.6) support custom `WIDTHxHEIGHT`: edges multiples of 16,
  max edge 3840px, aspect ratio 1:3–3:1, total pixels 655,360–8,294,400
  (≈4K max). **Resolutions above 2560×1440 on GPT-Image-2.5 are
  "experimental"** [O1][O4].
- Quality: low/medium/high/xhigh/max/auto on 2.5/2.6 (default auto);
  earlier models up to high. `n` 1–10 on edits.

### 2.5 Pricing (official, accessed 2026-12-19)

Token-based; no flat per-image price for current models. Pricing page
(crawled 2026-12-05) and guide agree [O1][O2][O3]:

| Model | Text input /1M | Image input /1M | Cached image input /1M | Image output /1M |
|---|---|---|---|---|
| `gpt-image-2.6-sunburst` | $5.00 (cached $1.25) | $8.00 | $2.00 | $30.00 |
| `gpt-image-2.6-flare` | $5.00 (cached $1.25) | $8.00 | $2.00 | $30.00 |
| GPT-Image-2.5 Sunburst/Flare | $5.00 (cached $1.25) | $8.00 | $2.00 | $30.00 |

- Cached-input pricing applies only via the Responses API image tool, not
  direct Images API requests [O1]. Responses requests also bill the
  mainline model's tokens [O1].
- Per-image cost therefore varies with size/quality/model token consumption;
  the guide provides a calculator and one worked example (2.6, 824 output
  tokens → $0.02472 image-output cost, excluding inputs) [O1]. Historical
  per-image tables in the guide cover `gpt-image-2` / `gpt-image-1` only
  (e.g. gpt-image-2 high 1024×1024 $0.211) and must **not** be presented as
  current 2.6 prices.
- Regional/data-residency endpoints: +10% uplift for models released on/after
  2026-03-05 [O2]. Partial images: +100 output tokens each [O1].
- **Cost-estimation implication:** the app can only estimate OpenAI cost
  ranges pre-generation; exact cost comes from response `usage` [O4].
  Record usage per job for the usage-tracking feature.

### 2.6 Rate limits / tiers

- Metrics include RPM, RPD, TPM, TPD and **IPM (images per minute)**;
  limits apply per organization and project, vary by model [O6].
- Usage tiers (auto-upgrade by total credit purchases): Free (allowed
  geography; $100/month usage limit), **Build** ($5 → $500/month),
  **Launch** ($100 → $5,000/month), **Grow** ($500 → $200,000/month) [O6].
- The public guide's standard-limits table lists only text-model families
  (Astra/Sol/Terra/Luna); **per-model IPM/TPM for gpt-image-2.6 is not
  published in the pages checked** — OpenAI directs users to
  Settings → Organization → Limits, and the 2.6 model page likewise defers
  to the account's limits page [O3][O6]. **UNVERIFIED** public IPM values;
  the app must read/handle 429s and surface "check your OpenAI limits"
  rather than hard-coding numbers. (Older Tier 1–5 IPM tables circulating
  in third-party write-ups are superseded by Build/Launch/Grow and were
  **not** used.)
- Model access is separate from tier: a rate-limit entry doesn't confirm
  access for an org/project/key [O6]. BYOK onboarding must test the key
  against the actual model.

### 2.7 Data retention, training use, privacy

From OpenAI data-controls documentation [O5]:

- **Training:** "As of March 1, 2023, data sent to the OpenAI API is not
  used to train or improve OpenAI models (unless you explicitly opt in to
  share data with us)." Endpoint table marks `/v1/images/generations` and
  `/v1/images/edits` as "Data used for training: No".
- **Retention:** abuse-monitoring logs (may contain prompts/responses and
  classifier metadata) generated for all API usage, retained **up to
  30 days** by default (longer if legally required / reasonably necessary).
  Images endpoints: application-state retention **None**; abuse-monitoring
  retention 30 days.
- **Application-state exceptions relevant to try-on flows:** Responses API
  stores response data 30 days by default / when `store=true`; Files API
  objects retained until deleted/expired; stored image edits
  (`previous_request_id`) expire 30 days after first saved edit [O1][O5].
  Prefer direct edits with `store=false` where possible.
- **Zero Data Retention / Modified Abuse Monitoring:** available only with
  prior OpenAI approval + additional requirements (sales contact); not a
  self-serve toggle a BYOK user can be assumed to have. ZDR-eligible image
  models include 2.6 Sunburst/Flare (generation + editing), 2.5 pair and
  gpt-image-2 [O5]. Under ZDR, `store`/`previous_request_id` are ignored;
  use `encrypted_edit_state` for multi-turn [O1].
- **CSAM scanning exception:** image/file inputs are scanned on submission;
  potential-CSAM images are retained for manual review even under ZDR/MAM
  [O5]. Must be reflected in the app's privacy copy.

### 2.8 Content policy (people / clothing)

- All prompts and generated images are filtered per OpenAI's content/usage
  policy; `moderation` parameter `auto` (default) or `low` (less
  restrictive) on GPT Image generation [O1]. Blocked requests can return
  `error.code = "moderation_blocked"` with coarse categories (e.g.
  harassment, self-harm, sexual, violence) and stage (input/output) [O1] —
  map these to user-friendly, non-retryable errors.
- Usage Policies (effective 2026-12-17) prohibit, relevantly [O7]:
  sexual violence / non-consensual intimate content; use of someone's
  likeness, including photorealistic image, without consent in ways that
  could confuse authenticity; facial-recognition databases without consent;
  sexualising anyone under 18 (CSAM reported); exposing minors to
  age-inappropriate (incl. sexual) content; deceit/fraud/impersonation;
  infringing IP; circumventing safeguards.
- Practical consequence: consent attestation for model photos, adults-only
  try-on, and conservative handling of revealing garments are product
  requirements, not optional. Exact moderation behaviour for swimwear/
  lingerie/fitted clothing is **UNVERIFIED** — test in Step 3; do not
  default to `moderation: "low"` without a policy decision.

---

## 3. Side-by-side for the provider-adapter design

| Dimension | Gemini API (Nano Banana) | OpenAI (GPT Image) | Google Cloud VTO (for reference) |
|---|---|---|---|
| Dedicated try-on | No — general editing | No — general editing | **Yes** `virtual-try-on-001` |
| Auth / BYOK | API key ✔ | API key ✔ | OAuth/ADC + project + region ✘ simple BYOK |
| Reference images | ≤14 (≤10 objects + ≤4 characters; Pro 6/5/3) | ≤16 (edits) | Person + product (≤2 images/prompt per model page) |
| Identity claim | Character consistency budgets | Stable multi-turn "can help preserve face"; details may change | Person generation supported; no fidelity metrics published |
| Max output | 8K (Nano Banana 3); 4K others | ≈4K (8,294,400 px cap), custom sizes | Same as input |
| Output formats | PNG/JPEG (+SVG task) | PNG/JPEG/WebP (+GIF/SVG) | PNG (example) / JPEG input |
| Watermark | SynthID on all outputs | None documented (**UNVERIFIED**) | C2PA Content Credentials supported |
| Price anchor | $0.0336–$0.113/image (1K–4K, 3/2.1) + inputs/thinking | Token-based; $30/1M image-output tokens + inputs | $0.06/image |
| Async | Batch API at 50% | Background (Responses); image batch **UNVERIFIED** | Batch inference not supported [G7] |
| Training on API data | Paid: no. Unpaid: yes + human review | No by default (opt-in only) | Cloud terms — **UNVERIFIED** here |
| Retention | Paid: logged "limited period" (no number) | Abuse logs ≤30 days; images app-state none | **UNVERIFIED** here |
| Published rate limits | Nano Banana 3 table only | Tiers only; per-model IPM in account | Quota **UNVERIFIED** here |
| Lifecycle risk | 2.5 Flash Image deprecated → 2027-03-15 | gpt-image-2 deprecated → 2027-02-10 | VTO deprecated 2026-09-14 → retire 2027-03-15 |

**Adapter implications (documentation-level, not implementation):**
capability flags must distinguish `dedicated_try_on` vs
`reference_image_editing`; cost estimation is exact-ish for Gemini
(fixed tokens per size) but range-only for OpenAI; privacy copy differs per
provider and per Gemini paid/unpaid status; model IDs, prices and limits
must be remotely/configurably updatable because all three vendors show
active deprecation churn.

---

## 4. Contradictions, gaps, and UNVERIFIED items

1. **OpenAI guide model lag:** opening names GPT-Image-2.5 pair as the
   offering; later sections, edits reference (default
   `gpt-image-2.6-sunburst`) and pricing name 2.6 as latest [O1][O2][O4].
   Resolved in favour of 2.6, but re-check at integration.
2. **Gemini pricing-table inconsistency:** models with Free Tier
   "Not available" still show "Used to improve our products: Yes" in the
   Free column [G2]. Read as template artefact; terms [G4] govern.
3. **Gemini Pro reference budget phrasing:** feature table (6 objects /
   5 characters / 3 style) vs limitations text ("5 images with high
   fidelity, up to 14 total") [G1]. Adapter should cap conservatively and
   validate empirically.
4. **Gemini Developer-API input size limits** not separately confirmed;
   Cloud specs [G5] used as indicative only. **UNVERIFIED.**
5. **Gemini paid-log retention duration:** "limited period" with no number
   [G4]. **UNVERIFIED.**
6. **Gemini per-model rate limits** for 2.1 / 3.1 Flash / Lite / Pro not
   published on the official page checked. **UNVERIFIED.**
7. **OpenAI per-model IPM/TPM** for gpt-image-2.6 not published in pages
   checked; account-specific. **UNVERIFIED.**
8. **OpenAI exhaustive input format/size table** for standard edits not
   found. **UNVERIFIED** (plan transcoding).
9. **OpenAI Batch support/pricing for image edits:** **UNVERIFIED.**
10. **Try-on fidelity** (identity, garment pattern/logo/colour, fit/drape,
    hands, body proportions) for both general editors: no official metrics.
    **UNVERIFIED** — requires a consented test set and scoring rubric.
11. **Moderation behaviour** for legitimate fashion categories (swimwear,
    lingerie, fitted clothing, plus-size, etc.) on both providers:
    **UNVERIFIED.**
12. **Google Cloud VTO** pricing beyond $0.06/image (regional variance,
    quota, data terms, successor model after 2027-03-15 retirement):
    **UNVERIFIED** in this note; its deprecation makes it a risky primary
    dependency despite being the only dedicated option found.
13. **Kotlin/Android official SDKs** for either provider: not evidenced in
    pages checked. **UNVERIFIED** (backend mediation assumed).

---

## 5. Sources (all accessed 2026-12-19)

### Google

- [G1] Nano Banana image generation — Gemini API docs:
  https://ai.google.dev/gemini-api/docs/image-generation
- [G2] Gemini Developer API pricing:
  https://ai.google.dev/gemini-api/docs/pricing
- [G3] Gemini API rate limits:
  https://ai.google.dev/gemini-api/docs/rate-limits
- [G4] Gemini API Additional Terms of Service (effective 2026-03-23):
  https://ai.google.dev/gemini-api/docs/terms
- [G5] Image understanding — Gemini platform (Google Cloud docs):
  https://docs.cloud.google.com/gemini/platform/models/capabilities/image-understanding
- [G6] Generate Virtual Try-On Images — Google Cloud docs:
  https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/capabilities/generate-virtual-try-on-images
- [G7] Virtual Try-On model page (`virtual-try-on-001`) — Google Cloud docs:
  https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/vto/virtual-try-on-001
- [G8] Gemini platform pricing — Google Cloud:
  https://cloud.google.com/model-garden/pricing
- [G9] Generative AI Prohibited Use Policy (linked from [G4]):
  https://policies.google.com/terms/generative-ai/use-policy

### OpenAI

- [O1] Image generation guide — OpenAI API docs:
  https://platform.openai.com/docs/guides/image-generation
- [O2] Pricing — OpenAI API:
  https://platform.openai.com/pricing
- [O3] GPT-Image-2.6 Sunburst model page:
  https://developers.openai.com/api/docs/models/gpt-image-2.6-sunburst
- [O4] Create image edit — API reference:
  https://developers.openai.com/api/reference/resources/images/methods/edit
- [O5] Data controls in the OpenAI platform:
  https://developers.openai.com/api/docs/guides/your-data
- [O6] Rate limits — OpenAI API docs:
  https://developers.openai.com/api/docs/guides/rate-limits
- [O7] Usage policies (effective 2026-12-17):
  https://openai.com/policies/usage-policies/
