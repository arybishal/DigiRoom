# AI Virtual Try-On Studio — Documentation

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 — Product Planning, Technical Architecture & Design Specification |
| Phase rule | **Documentation only.** No application or production source code is created in Step 1. Step 2 must not start without explicit user approval. |

## What this product is

AI Virtual Try-On Studio is a specialized fashion-photography and virtual
try-on platform. A user uploads (1) a photograph of a real human model and
(2) a photograph of clothing, a garment, an accessory, shoes, or another
object, chooses an AI provider and model connected with their own API key
(Bring Your Own Key, BYOK), and generates a photorealistic result showing the
human model wearing the uploaded item.

It is **not** a generic AI image generator. Product priorities, in order:

1. Human identity preservation.
2. Garment design preservation — colour, texture, pattern, and logo.
3. Natural body proportions and realistic garment fitting.
4. Professional fashion-photography quality.
5. High-resolution image output.

## Confirmed direction (summary)

These decisions are **CONFIRMED** and are not reopened in Step 1. Full records
are in [DECISION_LOG.md](DECISION_LOG.md).

- **First platform:** native Android, Kotlin, Jetpack Compose,
  Clean Architecture + MVVM.
- **Future platform:** web, Next.js + TypeScript, sharing the same backend
  and AI processing infrastructure as Android.
- **AI integration:** BYOK. Users connect their own AI providers with their
  personal API credentials through a modular provider system. Initial
  candidate providers: FASHN AI, Google Gemini, OpenAI, Replicate; more may
  be added later without rewriting the application.
- **Design:** modern, minimalist, monochrome (`#0A0A0A` / `#FFFFFF` /
  `#F2F2F0`), Inter for UI type, Instrument Serif italic for accents only.
  Visual mockup: [`../mockup/index.html`](../mockup/index.html).
- **Roadmap:** five steps with approval gates (see below). Step 2 requires
  explicit user approval after the Step 1 completion report.

The backend stack — Python, FastAPI, PostgreSQL, Redis with background
workers, S3-compatible object storage, REST API with OpenAPI documentation —
is **PROPOSED** and validated (with alternatives) in
[BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) and
[SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md). Throughout this
documentation set, **CONFIRMED** means a decision already made by the product
owner; **PROPOSED** means a recommendation from Step 1 that still needs
approval or validation before or during implementation.

## Five-step roadmap and approval gates

| Step | Name | Gate to enter |
|---|---|---|
| 1 | Product Planning and Design Specification | Current step |
| 2 | Android Application Foundation | Explicit user approval of Step 1 deliverables |
| 3 | AI Engine and Virtual Try-On Integration | Step 2 acceptance criteria met + approval |
| 4 | Advanced Studio and Web Platform | Step 3 acceptance criteria met + approval |
| 5 | Production Hardening and Release | Step 4 acceptance criteria met + approval |

Detail: [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md). Measurable exit
criteria per step: [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md).

## Documentation map

### Product

| Document | Contents |
|---|---|
| [PRODUCT_VISION.md](PRODUCT_VISION.md) | Vision, problem, target users, positioning, non-goals, success definition |
| [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) | Numbered functional and non-functional requirements (FR-/NFR- IDs) |
| [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) | Module-by-module feature behaviour, states, validation, edge cases |
| [USER_FLOWS.md](USER_FLOWS.md) | End-to-end user flows (UF- IDs), including failure and recovery paths |
| [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) | Measurable acceptance criteria per step and product-level quality method |
| [DECISION_LOG.md](DECISION_LOG.md) | ADR-style decision records (Confirmed/Proposed) and unresolved questions |

### Design

| Document | Contents |
|---|---|
| [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) | Colour, typography, spacing, components, tokens shared by Android and web |
| [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) | UX principles, navigation, interaction patterns, states, accessibility |
| [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) | Per-screen specification and wireframes for all major screens |

Visual mockup (design artifact, not application code):
[`../mockup/index.html`](../mockup/index.html).

### Architecture and engineering

| Document | Contents |
|---|---|
| [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) | Whole-system architecture, module boundaries, scalability, backup/recovery |
| [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) | Kotlin/Compose app architecture, Clean Architecture + MVVM layering |
| [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md) | Future Next.js + TypeScript client consuming the shared APIs |
| [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) | FastAPI service design, workers, job lifecycle, alternatives analysis |
| [DATABASE_DESIGN.md](DATABASE_DESIGN.md) | Entities, fields, keys, indexes, constraints, migrations |
| [API_SPECIFICATION.md](API_SPECIFICATION.md) | REST contracts between clients and backend (OpenAPI) |
| [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md) | Upload pipeline, validation, preprocessing, result processing |
| [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) | S3-compatible object storage, retention, signed URLs, deletion |
| [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) | Credential encryption, auth, data isolation, provider data-sharing |
| [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) | Budget/mid-range Android performance, caching, async generation |
| [TESTING_STRATEGY.md](TESTING_STRATEGY.md) | Test levels, provider test doubles, fidelity test set |
| [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md) | Dependency policy and licence constraints (incl. AI model licences) |
| [RISK_REGISTER.md](RISK_REGISTER.md) | Technical, product, legal, and provider risks with mitigations |

### AI engine and providers

| Document | Contents |
|---|---|
| [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) | Provider-independent orchestration: registry, adapters, task router, jobs |
| [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) | Verified provider capabilities, pricing, limits, privacy (official sources) |
| [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) | Per-provider integration contracts and task-to-provider mapping |
| [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) | Five-step plan: objectives, tasks, testing, gates, deliverables |

## Shared terminology

These terms are used identically in every document. Do not substitute
synonyms in implementation (database enums, API fields, and UI copy should
map to these names).

### AI task types

| Task type | Meaning |
|---|---|
| Garment Virtual Try-On | A specific human model photo + garment photo → the same person wearing that garment. Identity and garment preservation are the point. |
| Product-to-Model | A product photo → a generated person wearing/presenting the product. The person is generated, not a preserved identity. |
| Model Editing | Editing a human model reference (pose, background, styling) without a specific garment transfer. |
| General Object Editing | Placing/editing non-garment objects (bags, jewelry, accessories, other objects) with a model or scene. Not assumed to behave like garment try-on. |
| Image Enhancement | Upscaling, cleanup, quality improvement of an existing image. |
| Background Editing | Background replacement/removal for model, product, or result images. |

Wearable virtual try-on (Garment Virtual Try-On) is deliberately separated
from General Object Editing: not every arbitrary object can be realistically
"worn" by a human, and the product must never imply otherwise.

### Core entities

- **Human Model** — a named person reference owned by a user, with one or
  more Model Reference Images (full-body, half-body, portrait).
- **Product** — a named garment/object reference owned by a user, with one
  or more Product Reference Images (front, back, side) and category/colour
  metadata.
- **Project** — a user-defined grouping of generation jobs and results.
- **Generation Job** — one asynchronous AI generation request with a defined
  task type, provider, model, inputs, parameters, status lifecycle, and
  cost/usage record.
- **Generation Result** — an output image produced by a job, with metadata
  linking it to its model, product, provider, and settings.
- **AI Provider / AI Credential / AI Model** — a connected external service,
  the user's encrypted credential for it, and a specific model offered by
  that provider with registered capabilities.

### Provider capability honesty rule

Provider capabilities are labelled **Verified**, **Preview/Experimental**,
**Unsupported**, or **Requiring validation**, based only on official
provider documentation reviewed on 2026-12-19
([AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md)). No document in this set
invents API endpoints, model names, pricing, or capabilities. Where a fact
could not be verified from an official source, it is marked as requiring
validation and listed in [DECISION_LOG.md](DECISION_LOG.md) § Unresolved
questions.

Key provider facts that shape the whole design:

- **FASHN AI** is the dedicated virtual try-on candidate. Its
  `tryon-v1.6` model is Stable but legacy (no new features, garments only);
  `tryon-max` is Preview (wearables including shoes/bags/jewelry, up to
  4K); its Agent Images API is Experimental.
- **Google Gemini** and **OpenAI** image models are general
  multi-reference image-editing systems, **not** dedicated virtual try-on
  APIs. They offer no identity/garment preservation guarantee.
- **Replicate** is a marketplace of third-party models. Each model must be
  vetted individually for licence, pricing, and stability; at least one
  well-known try-on model on it (IDM-VTON) is **non-commercial only** and
  must be excluded from commercial paths.

## How to use this documentation

- A developer or coding agent implementing a step should start from
  [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) for that step, then the
  linked specifications. Requirements are traceable by ID:
  `FR-`/`NFR-` ([PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md)),
  `UF-` ([USER_FLOWS.md](USER_FLOWS.md)),
  `AC-` ([ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md)),
  `ADR-` ([DECISION_LOG.md](DECISION_LOG.md)).
- If implementation reality contradicts a document, update the document and
  record the decision in [DECISION_LOG.md](DECISION_LOG.md) in the same
  change. Documentation drift is treated as a defect.
- Provider facts (pricing, limits, model lifecycle) change. Re-verify
  [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) against official
  provider pages at the start of Step 3 and before Step 5 release.

## Step 1 completion

Step 1 is complete when all documents above exist, are internally
consistent, all internal links resolve, and the Step 1 completion report
(`STEP_1_COMPLETION_REPORT.md`, at the project root) is delivered. After
that, work stops until the user explicitly approves Step 2.
