# Product Vision — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 — Product Planning and Design Specification |

Related: [README.md](README.md) ·
[PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) ·
[FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) ·
[DECISION_LOG.md](DECISION_LOG.md)

## 1. Vision statement

> A professional virtual try-on studio in your pocket: photograph a real
> person and a real garment, and produce a fashion-photography-quality image
> of that person wearing that garment — with their identity, and the
> garment's design, colour, texture, pattern, and logo, preserved.

The product exists to remove the cost and logistics of a physical photo
shoot for the common case "show this item on this person", without removing
the trust that the image represents the real person and the real product.

## 2. Problem

Sellers, creators, and small fashion businesses repeatedly need images of a
specific garment on a specific person: catalogue shots, social content,
client previews, size/fit visualisation, and marketing variations. The
alternatives are all flawed:

- **Physical photo shoots** are slow and expensive: model, garment samples
  in every variant, studio, photographer, retouching — repeated for every
  new item.
- **Generic AI image generators** invent a person and approximate a
  garment. Faces drift, logos mutate, patterns and colours shift. The
  output may look impressive and still be commercially useless, because it
  does not show *this* product on *this* person.
- **Provider dashboards and raw APIs** expose model parameters, not a
  studio workflow: no model/product libraries, no project organisation, no
  comparison, no history, no cost control across providers.

The gap is a **specialized, workflow-first product** that treats identity
preservation and garment preservation as its core quality contract, and
hides provider complexity behind a clean studio interface while letting
users bring their own AI provider keys.

## 3. What the product does

1. The user maintains a library of **Human Models** (reference photos of
   real people, with consent) and **Products** (garments, accessories,
   shoes, and other objects, with front/back/side references and metadata).
2. In the **AI Try-On Studio**, the user selects a model and a product,
   chooses a connected AI provider and model, configures generation
   parameters, optionally adds instructions, and generates.
3. Generation runs asynchronously through a provider-independent AI engine
   (see [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md)). Progress is
   visible; the app stays responsive; results land in the **Gallery** with
   full metadata for comparison, regeneration, and export.
4. Users connect providers with their own API credentials (BYOK) in the
   **AI Provider Manager**. Keys are encrypted server-side and never exposed
   to the client, logs, or crash reports.

Task types beyond garment try-on — Product-to-Model, Model Editing, General
Object Editing, Image Enhancement, Background Editing — are first-class but
clearly separated, because their quality expectations and provider support
differ. See [README.md](README.md) § Shared terminology.

## 4. Target users

Primary personas (Step 1 definition; validate with real users before
Step 4):

| Persona | Need | Typical task |
|---|---|---|
| **Independent fashion seller** (marketplace/social commerce) | Catalogue and listing photos of their garments on a consistent model, without a shoot per item | Garment Virtual Try-On, Product-to-Model, Background Editing |
| **Content creator / influencer** | Outfit previews and content variations using their own photos | Garment Virtual Try-On, Model Editing |
| **Small brand / boutique team** | Campaign and lookbook variations across models and products, organised by project | All task types, projects, export |
| **Photographer / stylist** | Client previews before committing to a physical shoot | Garment Virtual Try-On, comparison, regeneration |

Common traits: mobile-first, cost-sensitive (hence BYOK — they pay provider
prices directly, no markup layer required), quality-sensitive about identity
and garment fidelity, and not necessarily technical. The interface must
therefore be a studio, not an API console: provider/model choice is present
but explained in product language (capability, quality, estimated cost),
not raw parameter dumps.

Out of scope as primary users in v1: enterprise catalogue pipelines
(bulk/API-first automation), and consumers wanting entertainment face-swap
or generic image generation. The architecture must not preclude them later,
but Step 1–3 design decisions optimise for the personas above.

## 5. Positioning and differentiation

- **Specialized, not generic.** Every screen, default, and quality check is
  built around "this person wearing this item". A generic prompt-to-image
  box is explicitly not the product.
- **Preservation-first quality contract.** Identity and garment fidelity are
  measured with a defined test-set method
  ([ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md)) rather than claimed.
  Where a provider cannot guarantee preservation, the product says so.
- **BYOK and provider independence.** No lock-in to one AI vendor; users
  bring keys for FASHN AI, Gemini, OpenAI, Replicate, and future providers.
  The engine routes each task type to providers actually capable of it —
  e.g. dedicated try-on models for Garment Virtual Try-On, general editing
  models only where editing is the task. See
  [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md).
- **Studio workflow.** Model/Product libraries, projects, before/after
  comparison, regeneration with the same inputs, cost estimation before
  generation, and export — the working tools a seller or creator needs
  daily.
- **Honest capability labelling.** Preview/Experimental provider models,
  non-commercial model licences, watermarking (e.g. Gemini outputs carry a
  SynthID watermark per official docs), and provider data-retention
  differences are surfaced in-product, not buried.

## 6. Product principles

1. **Identity is sacred.** If a result does not look like the same person,
   it is a failed result, however pretty. Never silently substitute a
   generated person for a preserved identity; Product-to-Model is labelled
   as generated-person output.
2. **The garment is the product.** Colour, pattern, texture, and logo
   fidelity outrank creative reinterpretation. Instructions may adjust
   styling (e.g. "tuck in shirt") but must not redesign the item.
3. **No fake functionality.** Every visible control works or is clearly
   marked unavailable with a reason. No placeholder results, no simulated
   AI output.
4. **Cost transparency.** Estimated cost is shown before generation where
   the provider's pricing allows estimation; actual usage/cost is recorded
   per job where the provider reports it. BYOK means the user's money —
   never spend it silently (no auto-retries that re-bill without policy,
   see [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md)).
5. **Private by default.** Human reference photos are private user assets:
   encrypted credentials, per-user data isolation, short-lived signed URLs,
   explicit retention/deletion controls, and per-provider privacy disclosure
   before first use of a provider.
   See [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
6. **Mobile-first, budget-device friendly.** Heavy inference runs on
   provider/backend infrastructure, never requiring powerful local hardware.
   The Android app must stay smooth on budget and mid-range devices.
   See [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md).
7. **Modern, minimalist, editorial.** Monochrome design system
   (`#0A0A0A` / `#FFFFFF` / `#F2F2F0`), Inter UI type, Instrument Serif
   italic accents only, generous whitespace, high-quality image previews,
   no decorative gradients or generic AI-dashboard templates.
   See [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) and the mockup at
   [`../mockup/index.html`](../mockup/index.html).

## 7. Non-goals (v1)

Explicitly **not** goals for the first release; listing them prevents scope
creep in Steps 2–3:

- Generic text-to-image generation as a headline feature.
- Video generation / animated try-on.
- Real-time camera AR try-on.
- 3D body scanning, size recommendation, or fit measurement.
- Marketplace, payments, or selling garments inside the app.
- Social network features (feeds, followers, public profiles).
- Training/fine-tuning custom models on user photos.
- Guaranteeing that arbitrary non-wearable objects can be "worn"
  realistically; General Object Editing is best-effort and labelled as such.
- Bypassing provider content policies (e.g. non-consensual imagery,
  under-18 subjects). Consent and adults-only posture are requirements, not
  options — see [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md).

## 8. Platform strategy (CONFIRMED)

- **Android first:** native Kotlin + Jetpack Compose, Clean Architecture +
  MVVM. Rationale: primary personas are mobile-first; native gives camera,
  gallery, background upload, and performance control on budget devices.
- **Web later:** Next.js + TypeScript, reusing the same backend APIs, AI
  provider adapters, generation engine, database, object storage, and
  authentication. No Android-specific business logic in the backend.
  See [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md).
- **Shared backend (PROPOSED stack):** Python + FastAPI, PostgreSQL, Redis
  + background workers, S3-compatible object storage, REST + OpenAPI.
  Validated in [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md).

## 9. AI strategy (summary)

- **Modular BYOK provider system:** Provider Registry, Provider Adapters,
  Model Capability Registry, AI Task Router. Adding a provider must not
  require rewriting the application.
  See [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md).
- **FASHN AI** is the primary Garment Virtual Try-On candidate: purpose-built
  try-on models (`tryon-max`, Preview, wearables incl. shoes/bags/jewelry,
  up to 4K; `tryon-v1.6`, Stable but legacy, garments only, fixed
  864×1296 processing). Its Agent Images API is Experimental and trades
  deterministic control for convenience; adopting it is a recorded decision,
  not a default. See [DECISION_LOG.md](DECISION_LOG.md).
- **Gemini / OpenAI** image models are general multi-reference editing
  systems — suitable for Model Editing, General Object Editing, Background
  Editing, and experimental try-on attempts, with **no preservation
  guarantee**. The product must label them accordingly and never present
  them as dedicated try-on.
- **Replicate** offers third-party hosted models that must be vetted one by
  one (licence, pricing, schema version pinning, stability). Non-commercial
  models (e.g. IDM-VTON, CC BY-NC-SA 4.0) are excluded from commercial
  paths.
- All provider facts are verified from official documentation only, dated
  2026-12-19, in [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md);
  unverified items are marked as requiring validation.

## 10. Definition of success

Step 1 succeeds when the documentation set is complete, consistent, and
implementable without guessing (criteria in
[ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) § Step 1).

Product-level success (measured after Step 3, targets set from the fidelity
test set — no benchmark numbers are invented in Step 1):

- **Fidelity:** results pass the identity/garment fidelity rubric at the
  rate defined in [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) on the
  consented test set, per provider/model/task type.
- **Task success:** a new user can connect a provider, add a model and a
  product, and complete a first generation without support help
  (flow UF-01 in [USER_FLOWS.md](USER_FLOWS.md)).
- **Reliability:** generation jobs reach a terminal state (completed,
  failed with a clear reason, or cancelled) — never silently stuck;
  results are persisted before provider output URLs expire.
- **Cost trust:** pre-generation estimates and post-generation usage records
  match provider billing within the tolerance defined in
  [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md).
- **Privacy trust:** zero credential exposure in client/logs; account/data
  deletion actually deletes models, products, results, and stored keys.

## 11. Risks to the vision (summary)

Full register: [RISK_REGISTER.md](RISK_REGISTER.md). Headlines:

- Provider model lifecycle churn (Preview/Experimental models, deprecations)
  can change quality, pricing, or availability under the product.
- Identity/garment fidelity may not meet commercial expectations on some
  provider/task combinations; honest labelling and test-set gating are the
  mitigation, not marketing claims.
- Content-policy moderation may block legitimate fashion categories
  (e.g. swimwear) differently per provider; behaviour requires validation.
- BYOK onboarding friction (obtaining keys, billing setup, tier limits) can
  block first-generation success; guided setup and connection testing are
  core features, not afterthoughts.
