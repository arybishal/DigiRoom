# AI Provider Research — FASHN AI & Replicate

**Project:** AI Virtual Try-On Studio (Android Kotlin/Compose first, FastAPI backend, BYOK)
**Access date for all sources:** 2026-12-19
**Source rule:** Official documentation / pricing / privacy pages only — `fashn.ai`, `docs.fashn.ai`, `help.fashn.ai`, and `replicate.com`. No third-party blogs or aggregators were used for any claim below. Anything not confirmed on an official page is marked **UNVERIFIED**.

> ⚠️ Important framing: neither provider guarantees identity/garment/logo preservation. FASHN documents identity-preservation *intent* for some endpoints; Replicate model pages make marketing claims. Quality must be validated by the project's own Step 3 test set — it is not a verified capability of either API.

---

## 1. FASHN AI

FASHN is a fashion-specific provider with its own models (not a general model marketplace). As of 2026-12-19 its API has three layers: single-task endpoints via `POST /v1/run`, a newer **Agent API** (prompt + images), and app subscription plans separate from API credits.

### 1.1 What it offers — verified / preview / experimental / unsupported

Lifecycle stages are defined by FASHN itself: **Stable** = mature, backwards-compatible; **Preview** = supported, approaching stable, output may change; **Experimental** = supported but evolving, parameters/schema may change; **Deprecated** = scheduled for discontinuation. [S5]

| Capability | `model_name` / endpoint | Lifecycle (2026-12-19) | Released | Notes |
|---|---|---|---|---|
| Virtual Try-On v1.6 | `tryon-v1.6` | **Stable**, but explicitly "Legacy model… kept for existing integrations and gets no new features" | 2025-06-25 | Fast/lightweight, real-time e-commerce. Tops/bottoms/one-pieces only. [S1][S5] |
| Try-On Max | `tryon-max` | **Preview** | 2026-01-26 | "Most capable" try-on; clothing, **shoes, hats, jewelry, bags, other wearable fashion items**; up to 4K; optional prompt. [S2][S5] |
| Product to Model | `product-to-model` | **Preview** | 2025-09-02 | Product photo → a (generated) person wearing it; optional face/background/inspiration references. **Not** identity-preserving try-on of an existing photo — it generates a new image and does not keep pose/background of a reference photo. [S10] |
| Agent Images | `POST /v1/agent/images` (+ `/run`, `/v1/agent/status/{id}`) | **Experimental** | 2026-10-26 | Prompt + up to 6 images; agent decides operations (try-on, model swap, edit, background, packshot, upscale, background-remove); max 8 operations/request. FASHN currently recommends this for new projects. [S6] |
| Edit | `edit` | Experimental | 2025-12-01 | Freeform instruction editing, optional mask + context image. [S11] |
| Model Create / Model Swap / Face to Model / Reframe / Background Remove / Image to Video | `model-create`, `model-swap`, `face-to-model`, `reframe`, `background-remove`, `image-to-video` | Experimental | 2025-08/09/10 | Listed on lifecycle page. [S5] |
| Agent Videos | `POST /v1/agent/videos` | Experimental | 2026-11-16 | Video counterpart of Agent Images. [S5] |

**Contradiction / tension to record in DECISION_LOG:** FASHN's docs repeatedly recommend the **Experimental** Agent API "for new projects, including try-on in your app," while its only **Stable** try-on model (v1.6) is labelled legacy with no new features, and the capable single-task model (Try-On Max) is only **Preview**. [S1][S2][S6] For a BYOK product needing deterministic parameters, cost control, and reproducible behaviour, the single-task `tryon-max` / `tryon-v1.6` endpoints are the architecturally cleaner fit; the Agent API trades control for convenience and carries Experimental schema risk. This is a project decision, not a FASHN guarantee.

**Unsupported / not documented:**
- Arbitrary non-wearable object try-on: not offered. Wearables only (Try-On Max / Product to Model list clothing, shoes, hats, jewelry, bags, accessories). [S2][S10]
- Shoes/bags/jewelry/hats on **v1.6**: not supported — categories are only `auto | tops | bottoms | one-pieces`. [S1]
- Mask input on try-on endpoints: none documented. v1.6 instead has `segmentation_free` (default `true`) — direct garment fitting without explicit clothing segmentation; set `false` if original garments are not removed properly. [S1] (The separate `edit` endpoint does accept an optional mask.) [S11]
- Multiple separate garment images in one try-on call: not documented for `tryon-max`/`tryon-v1.6` (single `product_image`/`garment_image`); FASHN advises one product image showing the whole outfit. [S2] Multi-image composition is only via Agent Images (up to 6 input images). [S6]
- Model discovery / list-models API, usage/balance API: **UNVERIFIED** — not found in the official pages reviewed. Do not design Provider Manager "discover models" for FASHN until confirmed; hard-code the capability registry instead.

### 1.2 API endpoints & workflow

Auth: `Authorization: Bearer <API_KEY>` on every request; key from the Developer API Dashboard. [S3]

Single-task (async, polling or webhook):
- `POST https://api.fashn.ai/v1/run` — body `{ "model_name": "...", "inputs": { ... } }`; returns a prediction ID immediately. [S3]
- `GET https://api.fashn.ai/v1/status/{id}` — poll; `status` ∈ `starting | in_queue | processing | completed | failed`; completed returns `output` array of CDN URLs (or base64) and `error: null`. Response header `x-fashn-credits-used` reports credits consumed. [S3]
- Webhooks: append `?webhook_url=https://your-server.com/webhook` to `/v1/run`; FASHN POSTs the result on completion/failure, up to 5 attempts (1 + 4 retries, ~75 s apart, ~5 min window), headers include `X-Request-ID` and `X-Retry-Count`. Handler must be idempotent. [S7]
- No documented cancellation endpoint for single-task predictions: **UNVERIFIED** (none found in pages reviewed). Design job cancellation as client-side abandonment + ignore-late-result unless FASHN confirms otherwise.

Agent Images:
- `POST https://api.fashn.ai/v1/agent/images` — synchronous, connection held open (~40 s for one image at defaults, longer multi-step; up to ~30 min total worst case documented). [S6]
- `POST https://api.fashn.ai/v1/agent/images/run` (+ optional `webhook_url`) — async; poll `GET https://api.fashn.ai/v1/agent/status/{id}`. [S6]
- Response: `id`, `status` (`completed|failed`), `predictions[]` (each operation incl. intermediates, with `results`, `credits_used`), top-level `credits_used`. Partial success is possible: if ≥1 image was made, the run succeeds even if a later step failed. [S6]

Errors: API-level (HTTP error, no prediction ID — 400/401/404/429 incl. `RateLimitExceeded`, `ConcurrencyLimitExceeded`, `OutOfCredits`, 500) vs runtime (`status: "failed"` on poll/webhook). Failed predictions do not consume credits. [S3][S8]

### 1.3 Inputs & outputs

**Try-On v1.6** [S1]
- Required: `model_image`, `garment_image` — each an image URL or base64 data URI.
- `category`: `auto` (default) | `tops` | `bottoms` | `one-pieces`.
- `garment_photo_type`: `auto` (default) | `flat-lay` | `model`.
- `mode`: `performance` (~5 s) | `balanced` (default, ~8 s) | `quality` (~12–17 s).
- `num_samples`: 1–4 (default 1). `seed`: default 42, range 0…2³²−1.
- `moderation_level`: `conservative` | `permissive` (default) | `none` — garment-image content moderation; FASHN states misuse (e.g. inappropriate imagery without consent) violates ToS and may result in service denial even with `none`.
- `output_format`: `png` (default) | `jpeg`. `return_base64`: default `false`.
- Input images are processed at **864 × 1296 px** (fixed processing resolution — this caps effective output detail regardless of source size).
- Endpoint-specific runtime error: `PoseError` when no body pose is detected.

**Try-On Max** [S2]
- Required: `product_image`, `model_image` — URL or data URI. Docs state it "preserves the model's identity, pose, and styling" (vendor claim, not a guarantee).
- `prompt` (optional): small styling adjustments only, e.g. "tuck in shirt", "open jacket".
- `resolution`: `1k` (~1 MP, default) | `2k` (~4 MP) | `4k` (~16 MP); exact dimensions depend on aspect ratio.
- `generation_mode`: `fast` | `balanced` | `quality`; if omitted, FASHN auto-selects and currently bills as `balanced` at all resolutions.
- `num_images`: 1–4 (default 1). `seed`, `output_format` (`png` default | `jpeg`), `return_base64` as above.
- Input limits: **30 MiB per image, minimum 15 × 15 px, aspect ratio 1:16 to 16:1**; violations fail with `InputValidationError`.
- Typical times: `fast`+`1k` ~10 s; `balanced`+`2k` ~25 s; `quality`+`4k` ~55 s.
- Practical guidance in docs: crop model image to the person; crop product-on-model photos to the garment without the model's head to avoid face carry-over.

**Agent Images** [S6]
- Required `prompt` (1–10,000 chars); `images`: up to 6, each a public http(s) URL or base64 data URI; `aspect_ratio` enum; `resolution`: `1k|2k|3k|4k` (default `1k`); `return_base64`.
- Limits: base64 image ≤ 10 MB each; formats **JPEG, PNG, WebP**; max 8 operations/request; 15 min to start operations.
- Note inconsistency: for Agent Images, `return_base64: true` still stores images on the CDN for three days [S6], unlike single-task endpoints where base64 output is only available 60 minutes [S3][S4]. Do not assume base64 = no CDN retention across endpoints.

**General image handling** [S9]: public URLs (signed URLs supported, must stay valid until prediction completes) or base64 data URIs with media prefix (e.g. `data:image/jpeg;base64,...`). JPEG/PNG/WebP "broadly supported"; preserve original format/quality where possible. Per-endpoint technical-limitation sections govern file-size/dimension/aspect limits (v1.6's page does not publish the 30 MiB table — **UNVERIFIED** whether identical limits apply to v1.6).

**Outputs:** CDN URLs on `cdn.fashn.ai` or `media.fashn.ai` (either, may vary per request), scheduled expiry **3 days**; or base64 via status endpoint available **60 minutes**. Backend must download and persist outputs immediately — provider URLs are not storage. [S3][S4]

### 1.4 Pricing (officially published, accessed 2026-12-19)

API (the relevant pricing for BYOK): **On-Demand pay-per-credit, $0.075 / credit, minimum purchase $7.50 (100 credits)**; no subscription; credits expire 12 months after purchase; unused API credits non-refundable; **no free API credits**; failed requests never charged; commercial use license included. [S12]

Credit costs per output image:
- Try-On v1.6: **1 credit** per output image (× `num_samples`). [S1] → $0.075/image at on-demand rate.
- Try-On Max: by `generation_mode` × `resolution` — `fast`: 1/1/1 (1k/2k/4k); `balanced`: 1/1/2; `quality`: 2/2/3; × `num_images`. [S2] → $0.075–$0.225/image.
- Agent Images: 1k = 1, 2k = 2, 3k = 3, 4k = 3 credits per generated image; upscale/background-remove = 1 credit; request total = sum of operations incl. intermediates, max 24 credits. [S6]
- Background Remove: 1 credit/output. [S5-related endpoint page; see source list]

App subscriptions (separate from API; listed for completeness, not usable as BYOK API pricing): Basic $19/mo ($16/mo billed yearly, 250 monthly credits), Pro $49/mo ($41 yearly, 1,125 credits), Agency $99/mo ($83 yearly, 2,250 credits); top-ups $0.075/credit (100 min, valid 12 months); every new account starts with 10 complimentary credits (app, not API). [S12]
- ⚠️ Do not conflate: the 10 free credits do **not** apply to the API ("We do not offer free credits" for API; start with the $7.50 purchase). [S12]

### 1.5 Rate limits (officially published)

Default limits, all endpoints unless stated otherwise [S3]:
- `POST /v1/run`: **100 requests / 60 seconds**
- `GET /v1/status`: **50 requests / 10 seconds**
- Agent image/video start endpoints: 100 / 60 s; `/v1/agent/status`: 50 / 10 s
- **Concurrency: 6 requests per organization** (across all its API keys) by default; each Agent operation counts against concurrency while running. Higher limits by contacting support@fashn.ai. [S3][S6]

BYOK implication: limits are per FASHN organization (i.e. per end-user's key), so the backend must queue/throttle per credential, not globally — and must handle `429 ConcurrencyLimitExceeded` / `RateLimitExceeded` / `OutOfCredits` distinctly. [S8]

### 1.6 Privacy / retention / training (human photos)

From Data Retention & Privacy docs [S4] and pricing FAQ [S12]:
- **No training:** "FASHN does not use Customer Content to train, fine-tune, or improve its own or third-party AI models unless you expressly opt in through a separate agreement" (also in ToS).
- **Request record** (timestamp, model, parameters, submitted input URLs, `<base64>` placeholders, output references, status/error): **not deleted automatically**. There is **no deletion endpoint**; deletion via legal@fashn.ai with organization + prediction IDs.
- **Input as URL:** fetched only to process; the URL string stays in the request record (image viewable while URL stays public) → use short-lived signed URLs (FASHN's recommended strategy).
- **Input as base64:** temporary processing copy deleted when the request finishes, 1-day automatic cleanup backstop; record shows only `<base64>` placeholder. FASHN suggests hybrid: URLs for catalog, base64 for sensitive customer photos.
- **Output CDN URL:** scheduled deletion after **3 days** (CDN cache may briefly outlast deletion). **Base64 output:** 60-minute availability (single-task).
- Images/prompts are processed by FASHN's AI/infrastructure **subprocessors** only to run the request, under DPAs; a Subprocessor List and DPA are published in the Legal Center. [S4][S13]
- Privacy Policy (last updated 2026-08-07 per Legal Center) covers FASHN as Controller; business-customer processing is under the DPA. [S13][S14]
- Age/consent: ToS requires users 18+ (or local age of majority) for direct account use; generating inappropriate imagery of individuals without consent violates ToS. [S1][S15]

---

## 2. Replicate

Replicate is a general model-hosting platform/marketplace, **not** a virtual try-on provider per se. Models are published by third-party owners (community/marketplace/foundation models) and run on Replicate infrastructure; Replicate's Terms define "Foundation Model" as provided by a third party and disclaim liability for Customer Data / Community Models, with Third-Party Terms applying per model. [S24] Every model must be vetted individually for license, inputs, pricing, and stability. There is no single "Replicate virtual try-on capability."

### 2.1 Verified virtual try-on models on replicate.com

Only models actually verified on replicate.com pages are listed. This is **not** an exhaustive catalogue — Replicate hosts many models and the set changes; absence here ≠ absence on platform (**UNVERIFIED** completeness).

#### a) `prunaai/p-image-try-on` — Pruna (third-party; appears in Replicate's official-models collection)
- Claim: person photo + one or more garment images → person wearing garments, "keeping their face, pose, and body intact"; "optimized version of a virtual try-on model from Pruna." [S16]
- Inputs (version schema reviewed): `person_image` (file), `garment_images` (array; **up to 6 recommended, up to 11 supported**), `reference_pose` (**EXPERIMENTAL** — reposes person first, may fail per seed), `prompt` (**EXPERIMENTAL** — which garment to use from non-flatlay images), `turbo` (bool, faster, not recommended >4 garments), `seed`, `preserve_input_size` (default true — output at original input resolution), `output_format` (default `jpg`; quality param mentions jpg/webp), `output_quality` (default 95, max 100), `no_op` health-check. Output: single image URI. [S17]
- Pricing (model page, 2026-12-19): **$0.015 for the first garment image + $0.008 per additional garment** (e.g. 4 garments = $0.039). [S16]
- License/commercial terms: **UNVERIFIED** from the pages reviewed — must be confirmed from Pruna/Replicate model terms before any commercial reliance.
- Input format/size/resolution limits: **UNVERIFIED** (not stated on pages reviewed).

#### b) `cuuupid/idm-vton` — IDM-VTON (KAIST research model, community-published)
- **Non-commercial use only.** Readme: "Non-Commercial use only!"; code and checkpoints under **CC BY-NC-SA 4.0**. This disqualifies it for a commercial product unless a separate license is obtained — record as a hard constraint. [S18]
- Inputs (version schema reviewed): `human_img` (file; "if this is not 3:4 check crop"), `garm_img` (file; product image or photo of someone wearing it), `garment_des` (text description), `category` (default `upper_body`; `dresses` referenced via `force_dc` — full enum **UNVERIFIED** from schema excerpt), `mask_img` (optional, "but faster" — auto-masking otherwise, based on OOTDiffusion/DCI-VTON), `crop` (bool), `force_dc` (DressCode version; default false except dresses), `steps` (default 30, min 20, max 40 in reviewed version), `seed` (default 42). Output: single image URI. [S19]
- Pricing: per-run cost is approximate and version-dependent; replicate.com version pages showed "Each run costs approximately" **$0.023–$0.034** across versions in search-indexed pages accessed 2026-12-19 (e.g. $0.029, $0.034). Exact current default-version price: **UNVERIFIED** from the extracted model page (cost banner not present in fetched text) — verify in-browser/dashboard before quoting in product UI. [S20]
- Model created over 1 year ago (per page); maintenance/stability guarantees: none documented. Version pinning is required for non-official models (see §2.2), and some old versions are disabled for failing setup — evidence of community-model fragility. [S18][S21]

#### c) Other try-on-capable models (verified existence, not recommended without vetting)
- `zsxkib/dream-o` (DreamO, ByteDance research; community Cog implementation): unified image customization incl. virtual try-on (tops, bottoms, glasses, hats, multiple garments); page notes try-on/style stability caveats, A100 80GB, approx. **$0.42/run** (varies), Apache-2.0 for original project (FLUX.1-dev backbone licensing must be checked separately — **UNVERIFIED** for commercial output use). [S22]
- Disabled try-on versions exist (e.g. `growthmkt/virtualtryon` versions disabled for failing setup) — do not integrate; cited only as platform-risk evidence. [S22]

**Unsupported on Replicate as a platform:** no platform-level guarantee of identity/garment preservation, garment categories, output resolution, or commercial rights — all are per-model. General image-editing models exist on the platform but were out of scope for verification here (**UNVERIFIED** list).

### 2.2 API endpoints & workflow

Auth: `Authorization: Bearer <REPLICATE_API_TOKEN>` on all requests. [S21]

- `POST https://api.replicate.com/v1/predictions` — create prediction. Body: `version` + `input` (+ optional `webhook`, `webhook_events_filter`). For **official models**, `version` may be `{owner}/{model}`; for all other models the specific version is required (`{owner}/{model}:{64-char version_id}` or bare version ID). Files passed as HTTP URLs or data URLs (data URL guidance: small files ≤256 KB; URL for larger/reused files). [S21]
- `POST https://api.replicate.com/v1/models/{owner}/{model}/predictions` — create prediction for an official model. [S21]
- Sync option: `Prefer: wait` header (optionally `wait=n`, 1–60 s) holds the request open up to 60 s; if exceeded, prediction returns in `starting` state for polling. Default behaviour is async (immediate return). [S21]
- `GET https://api.replicate.com/v1/predictions/{prediction_id}` — poll; `status` ∈ `starting | processing | succeeded | failed | canceled` (lifecycle docs also describe `aborted` for deadline-before-start). Terminated predictions include `metrics.predict_time` / `total_time`. Output files are HTTPS URLs on `replicate.delivery`. [S21][S25]
- `POST https://api.replicate.com/v1/predictions/{prediction_id}/cancel` — cancel a running prediction. [S21]
- `GET https://api.replicate.com/v1/predictions` — list predictions (100/page). [S21]
- Webhooks: HTTPS URL in `webhook` field; POST body = get-prediction response; events `start | output | logs | completed` via `webhook_events_filter` (default: new output + finished); `output`/`logs` throttled to at most once per 500 ms; retries on network problems; no redirect following; must be idempotent. [S21]
- Deadline: `Cancel-After` header (min 5 s) auto-cancels; aborted (never started) = no charge, canceled (started) = pay for time run. Predictions time out after 30 minutes running. [S21][S25]
- Model discovery: `GET https://api.replicate.com/v1/search` (beta) searches public models/collections/docs; model version schema via API tab / `openapi_schema`. [S21] (Useful for Provider Manager, but beta = may change.)

### 2.3 Inputs & outputs (platform level)

- Inputs are model-defined JSON; file inputs as HTTP URLs or data URLs (see 256 KB guidance above). No platform-wide image format/size standard — per-model (**UNVERIFIED** for the try-on models above beyond their schemas). [S21]
- Outputs: model-defined; image models return file URL(s) on `replicate.delivery` (+ subdomains). Output files for API predictions are deleted after 1 hour (see §2.6) — backend must download immediately. [S21][S26]

### 2.4 Pricing model (officially published, accessed 2026-12-19)

- Pay-as-you-go; no subscription required for API use. Public/official models are commonly priced per output (as with `prunaai/p-image-try-on` above) or by compute time; private/custom models run on dedicated hardware and bill for setup + idle + active time (fast-booting fine-tunes excepted). [S27]
- Published hardware rates (pricing page): CPU $0.000100/sec ($0.36/hr); Nvidia T4 $0.000225/sec ($0.81/hr); L40S $0.000975/sec ($3.51/hr); A100 80GB $0.001400/sec ($5.04/hr); H100 $0.001525/sec ($5.49/hr); H200 $0.001525/sec ($5.49/hr); multi-GPU up to 8× listed (some capacity requires committed-spend contracts). [S27]
- Per-model approximate run costs are shown on model pages and vary with inputs — cost estimation in-product must be labelled approximate for compute-billed models.
- BYOK implication: the end-user's Replicate token spends their Replicate balance/credit; stronger rate limits apply as credit runs low (see §2.5).

### 2.5 Rate limits (officially published)

- Create predictions: **600 requests/minute**. All other endpoints: **3,000 requests/minute**. Short bursts above limits allowed before throttling; `429` with reset hint on limit. [S28]
- Stronger limits as credit approaches running out (auto-reload above $20 recommended); accounts with granted credit but no payment method: **1 request/second, max 6/minute**. Higher limits via contact. [S28]
- No published per-model concurrency guarantee for community models: **UNVERIFIED** — queueing/cold-start behaviour is model/hardware dependent and must be handled via async jobs + deadlines.

### 2.6 Privacy / retention / training (human photos)

- **API predictions:** all input parameters, output values, output files, and logs are **automatically removed after 1 hour** by default; save copies before removal. Output URL value becomes `null` after removal. [S26][S21]
- **Web-interface predictions:** data kept **indefinitely** (manual delete via dashboard prediction page). Product must never route user photos through the web playground. [S26]
- Privacy Policy (last updated 2026-04-01): general personal-information policy; Replicate designated processor/service provider for customer personal information; retention "as long as necessary" + legal/abuse-prevention; residual backup copies for a limited period; rights via privacy@replicate.com. It does **not** contain a FASHN-style explicit "we never train on your content" commitment in the text reviewed — training use of prediction inputs: **UNVERIFIED**; do not promise users no-training for Replicate without written confirmation / DPA review. [S29]
- Third-party model owners: inputs are processed by the model (community/marketplace/foundation) under Third-Party Terms; license violations (e.g. using a non-commercial model commercially) are prohibited by the Acceptable Use Policy. Per-model data handling beyond Replicate's retention policy: **UNVERIFIED** per model. [S24][S30]

---

## 3. Comparison for this product (evidence-based)

| Dimension | FASHN AI | Replicate |
|---|---|---|
| Nature | Fashion-specific, own models | General marketplace; third-party models |
| Try-on fit | Purpose-built: `tryon-v1.6` (Stable/legacy, garments only, 864×1296 processing), `tryon-max` (Preview, wearables incl. shoes/bags/jewelry, up to 4K) | Per-model: `prunaai/p-image-try-on` (multi-garment, per-garment pricing), `cuuupid/idm-vton` (**non-commercial license**) |
| Multi-garment in one call | No (single product image; whole-outfit image advised) — Agent API up to 6 images, Experimental | Yes for p-image-try-on (up to 11 garment images) |
| Workflow | Async `/v1/run` + poll/webhook; Agent sync or async | Async predictions + poll/webhook; optional sync wait ≤60 s; cancel + deadline supported |
| Auth | Bearer API key (per organization) | Bearer API token |
| Pricing clarity | Fixed credits; $0.075/credit on-demand; failed = free | Per-output (some models) or per-second compute (approx. run cost); deadline/cancel billing rules |
| Rate/concurrency | 100 run req/60 s; **6 concurrent/org** | 600 create/min; 3,000 other/min; credit-based throttling |
| Output retention | CDN 3 days; base64 60 min (single-task) | API outputs/inputs/logs removed after **1 hour** |
| Training commitment | Explicit: no training without express opt-in | No equivalent explicit commitment found (**UNVERIFIED**) |
| Request-record retention | Records kept, not auto-deleted; no deletion endpoint (email legal) | API prediction data auto-removed 1 h; web data indefinite |
| Key risks | Recommended path is Experimental; capable model is Preview; stable model is legacy; 6-concurrency cap per user key | License per model (IDM-VTON non-commercial); community-model fragility/version pinning; per-model privacy/license vetting |

**Implication for AI_ENGINE_ARCHITECTURE:** treat FASHN as the primary commercial try-on candidate (`tryon-max` for quality/wearables, `tryon-v1.6` for fast/cheap garment-only), with lifecycle risk explicitly accepted and monitored; treat Replicate as a modular secondary provider where each model is a separately vetted capability (license + pricing + schema pinned by version), starting with `prunaai/p-image-try-on` subject to license confirmation. Exclude `cuuupid/idm-vton` from commercial paths unless separately licensed. Backend must download outputs immediately for both (3 days / 1 hour), queue per-credential (FASHN concurrency 6), and never expose keys to the Android client.

---

## 4. Gaps, contradictions & items requiring validation

1. **FASHN guidance vs stability:** docs push Experimental Agent API for new apps while Stable v1.6 is legacy and Try-On Max is Preview. [S1][S2][S6] — Decision needed; re-check lifecycle before Step 3.
2. **FASHN base64 retention inconsistency:** single-task base64 output = 60 min, no CDN URL [S3]; Agent base64 still stored on CDN 3 days [S6]. Privacy copy must be endpoint-specific.
3. **FASHN v1.6 input limits** (file size/dimensions/aspect): not published on its page — **UNVERIFIED**; do not copy Try-On Max limits onto v1.6 without confirmation. [S1][S2]
4. **FASHN model-discovery / balance / usage APIs and prediction cancellation:** **UNVERIFIED** (not found in reviewed official pages).
5. **Replicate IDM-VTON exact current per-run price and full `category` enum:** **UNVERIFIED** from fetched pages; version pages showed approx. $0.023–$0.034. [S19][S20]
6. **Replicate p-image-try-on license/commercial terms and input limits:** **UNVERIFIED** — blocking item before commercial use. [S16][S17]
7. **Replicate no-training commitment:** none found in privacy policy reviewed — **UNVERIFIED**; needs DPA/terms confirmation before privacy claims. [S29]
8. **Quality claims** (identity, logo/text, color fidelity) for all models: vendor claims only; requires project test set in Step 3.
9. Prices, limits, lifecycle stages, and model availability change; re-verify at Step 3 start and pin model versions (Replicate) / record `model_name` + lifecycle (FASHN) in the capability registry.

---

## 5. Sources (all accessed 2026-12-19, official domains only)

**FASHN**
- [S1] Virtual Try-On v1.6 — https://docs.fashn.ai/api-reference/tryon-v1-6
- [S2] Try-On Max — https://docs.fashn.ai/api-reference/tryon-max
- [S3] API Fundamentals — https://docs.fashn.ai/api-overview/api-fundamentals
- [S4] Data Retention & Privacy — https://docs.fashn.ai/api-overview/data-retention-privacy
- [S5] Model Lifecycle — https://docs.fashn.ai/api-overview/model-lifecycle
- [S6] Agent Images — https://docs.fashn.ai/api-reference/agent-images
- [S7] Webhooks — https://docs.fashn.ai/api-overview/webhooks
- [S8] Error Handling — https://docs.fashn.ai/api-overview/error-handling
- [S9] Image Preprocessing Best Practices — https://docs.fashn.ai/guides/image-preprocessing-best-practices
- [S10] Product to Model — https://docs.fashn.ai/api-reference/product-to-model
- [S11] Edit — https://docs.fashn.ai/api-reference/edit
- [S12] Pricing & Plans — https://fashn.ai/pricing
- [S13] Legal Center — https://fashn.ai/legal
- [S14] Privacy Policy — https://fashn.ai/legal/privacy-policy
- [S15] Terms of Service — https://fashn.ai/legal/terms-of-service
- API product page (context) — https://fashn.ai/products/api
- Background Remove — https://docs.fashn.ai/api-reference/background-remove

**Replicate**
- [S16] prunaai/p-image-try-on — https://replicate.com/prunaai/p-image-try-on
- [S17] prunaai/p-image-try-on version API schema — https://replicate.com/prunaai/p-image-try-on/versions/19e37f4015a3d87bccfdffd47402da995482fd6065154f5db1324b53ab792589/api
- [S18] cuuupid/idm-vton — https://replicate.com/cuuupid/idm-vton and readme https://replicate.com/cuuupid/idm-vton/readme
- [S19] cuuupid/idm-vton version API schema — https://replicate.com/cuuupid/idm-vton/versions/5b497e82ddd8a147b41534a4875f8f72fd284cb9500a2cbb78f0448f53d0220a/api
- [S20] cuuupid/idm-vton version pages showing approx. run cost (examples) — https://replicate.com/cuuupid/idm-vton/versions/17fcdc4ce5364f40e0b9c12e8c2ea9379e5d6641b1603fbea16eaac57f50141b ; https://replicate.com/cuuupid/idm-vton/versions/c871bb9b046607b680449ecbae55fd8c6d945e0a1948644bf2361b3d021d3ff4
- [S21] HTTP API reference — https://replicate.com/docs/reference/http
- [S22] zsxkib/dream-o — https://replicate.com/zsxkib/dream-o ; official models collection — https://replicate.com/collections/official
- [S24] Terms of Service — https://replicate.com/terms
- [S25] Prediction lifecycle — https://replicate.com/docs/topics/predictions/lifecycle
- [S26] Data retention — https://replicate.com/docs/topics/predictions/data-retention ; output files — https://replicate.com/docs/topics/predictions/output-files
- [S27] Pricing — https://replicate.com/pricing
- [S28] Rate limits — https://replicate.com/docs/topics/predictions/rate-limits
- [S29] Privacy policy — https://replicate.com/privacy
- [S30] Acceptable Use Policy — https://replicate.com/acceptable-use-policy
