# Step 1 Completion Report — AI Virtual Try-On Studio

**Date:** 2026-12-19
**Version:** 1.0
**Status:** Step 1 complete. **Step 2 has not started and will not start without explicit user approval.**
**Scope honoured:** Documentation and design artifacts only. No application implementation, no production source code, no fake AI results, no invented provider endpoints/models/pricing/capabilities.

---

## 1. Executive summary

Step 1 produced a complete development blueprint for a specialised AI Virtual Try-On Studio: product definition, feature and flow specifications, a modern minimalist design system with a 10-screen visual mockup and ASCII wireframes for 21 screens, shared Android/Web/backend architecture, full database and API contracts, a provider-independent AI engine design, verified research on FASHN AI, Google Gemini, OpenAI and Replicate from official sources, security/privacy analysis, performance and testing strategies, a 37-item risk register, a five-step roadmap with approval gates, and measurable acceptance criteria.

The single most important research conclusion: **only FASHN AI is a dedicated virtual try-on provider among the four researched.** Gemini and OpenAI image models are general multi-reference image-editing systems with no official identity- or garment-preservation guarantee, and Replicate hosts third-party models that must be vetted one by one for licence and privacy. The architecture therefore treats FASHN as the primary try-on path and Gemini/OpenAI/Replicate as explicitly-labelled editing/alternative paths, so the product never promises fidelity a provider does not claim.

Documentation set: **27 documents, 7,663 lines**, plus the visual mockup (`mockup/index.html`). Internal-link and consistency checks pass (see §9).

## 2. Files created

All files are in this project folder (`D:\Webapp\Design` on the user's PC):

| Location | Contents |
|---|---|
| `docs/README.md` | Documentation map, terminology, confirmed direction |
| `docs/PRODUCT_VISION.md` | Vision, personas, positioning, principles, non-goals |
| `docs/PRODUCT_REQUIREMENTS.md` | Functional + non-functional requirements with priorities |
| `docs/FEATURE_SPECIFICATION.md` | Per-module behaviour, category→task mapping, states, errors |
| `docs/USER_FLOWS.md` | 14 user flows (UF-01…UF-14) |
| `docs/DESIGN_SYSTEM.md` | Tokens, typography, components, accessibility, motion |
| `docs/UI_UX_SPECIFICATION.md` | IA, global patterns, workflow rules, state rules |
| `docs/SCREEN_SPECIFICATIONS.md` | 21 screens, each with ASCII wireframe + states |
| `docs/SYSTEM_ARCHITECTURE.md` | System diagram, boundaries, job state machine, auth, vault |
| `docs/ANDROID_ARCHITECTURE.md` | Kotlin/Compose Clean Architecture + MVVM plan |
| `docs/WEB_ARCHITECTURE.md` | Future Next.js client on the same APIs |
| `docs/BACKEND_ARCHITECTURE.md` | FastAPI modular monolith, workers, observability |
| `docs/AI_ENGINE_ARCHITECTURE.md` | Registry, adapters, capability registry, router, jobs |
| `docs/AI_PROVIDER_RESEARCH.md` | Verified provider research with official sources |
| `docs/AI_PROVIDER_INTEGRATION.md` | BYOK lifecycle + per-provider integration notes |
| `docs/DATABASE_DESIGN.md` | Full schema: entities, keys, indexes, cascades, migrations |
| `docs/API_SPECIFICATION.md` | Versioned `/v1` REST contract, errors, pagination |
| `docs/IMAGE_PROCESSING.md` | Validation, preprocessing, derivatives, output QC |
| `docs/STORAGE_ARCHITECTURE.md` | S3-compatible storage, quarantine, lifecycle, deletion |
| `docs/SECURITY_AND_PRIVACY.md` | Threat model, encryption, consent, provider data table |
| `docs/PERFORMANCE_STRATEGY.md` | Budget-device, upload, caching, async strategy |
| `docs/TESTING_STRATEGY.md` | Unit/integration/contract/UI/security/fidelity testing |
| `docs/DEPENDENCY_AND_LICENSES.md` | Dependency categories + AI model licence register |
| `docs/RISK_REGISTER.md` | 37 risks with likelihood/impact/mitigation/owner step |
| `docs/DEVELOPMENT_ROADMAP.md` | 5 steps with deliverables and approval gates |
| `docs/ACCEPTANCE_CRITERIA.md` | Measurable criteria per step + fidelity test method |
| `docs/DECISION_LOG.md` | ADR-001…007 Confirmed, ADR-101…108 Proposed, open questions |
| `mockup/index.html` | Visual mockup v2 — 10 screens, modern minimalist |
| `STEP_1_COMPLETION_REPORT.md` | This report |

No Git commit was made: the project folder is not a Git repository. If the user initialises Git, Step 1 artifacts should be the first commit.

## 3. Product architecture decisions

**Confirmed (user decisions, ADR-001…007):** native Android first (Kotlin, Jetpack Compose, Clean Architecture + MVVM); future Next.js + TypeScript web sharing the same backend and AI infrastructure; bring-your-own-key modular providers; specialised try-on product, not a generic generator; modern minimalist monochrome design (Inter + Instrument Serif italic accents, approved direction after mockup v1 was rejected); five-step roadmap with approval gates; human reference photos are private assets requiring consent and an adults-only posture.

**Proposed (need approval, ADR-101…108):** Python/FastAPI + PostgreSQL + Redis/workers + S3-compatible storage backend (validated against alternatives in `SYSTEM_ARCHITECTURE.md`); FASHN single-task endpoints as primary try-on path; Gemini/OpenAI positioned as general editing only; Replicate enabled per-model after licence/privacy vetting with IDM-VTON excluded; Google Cloud Virtual Try-On excluded (not BYOK-compatible, deprecation dates); connection-test gate before a key is saved/used; backend-owned accounts with JWT + rotating refresh (alternatives documented); no public share links or watermarking in v1.

**Core architectural invariants:** clients never call providers and never see stored keys; generation is always asynchronous for clients with one job lifecycle (`queued → validating → running → provider_waiting → processing → succeeded/failed/cancelled/expired`) regardless of provider shape; image bytes bypass the API via presigned URLs into a quarantine bucket until validation passes; provider results are ingested immediately (Replicate removes API data after ~1 hour, FASHN CDN after ~3 days); PostgreSQL is the job system of record, Redis is transport; per-credential queueing respects FASHN's 6-concurrent-per-organisation limit; cost estimates are always labelled with basis and confidence, never shown as exact for token/compute-billed providers.

## 4. AI provider research findings

Full detail with official source URLs: `docs/AI_PROVIDER_RESEARCH.md` (accessed 2026-12-19). Summary:

- **FASHN AI — primary virtual try-on candidate.** `tryon-v1.6` is Stable but legacy (tops/bottoms/one-pieces only, fixed 864×1296, 1 credit/image). `tryon-max` is Preview and adds shoes/hats/jewelry/bags at 1k/2k/4k (1–3 credits). Agent Images API is Experimental yet recommended by FASHN for new projects — a lifecycle contradiction flagged as a Step 3 decision. API pricing $0.075/credit ($7.50 minimum), no free API credits, failed generations free. Async run + polling/webhooks; 6 concurrent per organisation. Explicit no-training without opt-in, but request records are not auto-deleted and there is no deletion endpoint.
- **Google Gemini — general image editing, not dedicated try-on.** Current Nano Banana / Gemini image models accept up to 14 references with character/object consistency budgets and up to 4K–8K output, all SynthID-watermarked; pricing is token-based (e.g. ≈$0.0336 at 1K for the current Flash-class image models, plus input/thinking tokens). Unpaid-tier content may be used to improve Google products and be human-reviewed — the BYOK UX must distinguish paid from unpaid projects. Google Cloud's separate `virtual-try-on-001` ($0.06/image) requires GCP project/IAM/OAuth rather than a simple API key and carries deprecation/retirement dates (2026-09-14 / 2027-03-15), so it is excluded as a primary dependency.
- **OpenAI — general image editing, not dedicated try-on.** GPT Image models accept up to 16 reference images with masks; OpenAI itself warns details can change and recurring character/brand consistency may struggle. Pricing is token-based ($8/1M image-input, $30/1M image-output tokens for current models), so exact per-try-on cost cannot be quoted in advance. API data is not used for training by default; abuse-monitoring logs may retain content up to 30 days; zero-retention requires prior approval and cannot be promised for arbitrary BYOK keys.
- **Replicate — third-party model marketplace.** `prunaai/p-image-try-on` looks capable and cheap (≈$0.015 first garment) but its licence is **unverified — blocking** before commercial use. `cuuupid/idm-vton` is **non-commercial (CC BY-NC-SA 4.0) and is excluded** from commercial paths. API inputs/outputs are auto-removed after ~1 hour, so results must be downloaded immediately; no explicit no-training commitment was found.
- **Task routing recommendation** (per task type, with reasoning in `AI_PROVIDER_RESEARCH.md` §6): Garment Virtual Try-On → FASHN; Product-to-Model → FASHN Preview path with validation; Model/General Object/Background Editing and Enhancement → Gemini/OpenAI as labelled editing; Replicate only for individually vetted models.

Anything not verified from official sources is marked **UNVERIFIED / requiring validation** in the docs — including FASHN model-discovery/balance/cancellation APIs, several rate limits, exact retention durations, and real-world identity/garment fidelity for every provider (to be measured with the Step 3 fidelity test set, not assumed).

## 5. UI/UX design summary

Modern, minimalist, monochrome: black `#0A0A0A`, white surfaces, soft grey `#F2F2F0`, hairline `#E9E9E7` dividers; Inter for all UI with tight display tracking, Instrument Serif italic for single-word editorial accents only; 20–24 radius cards, pill buttons, 1.7-stroke line icons, five-tab navigation (Home, Models, Try-On, Gallery, Settings). No decorative gradients, no generic AI-dashboard styling, no colour competing with garment photography.

Deliverables: 10-screen visual mockup (`mockup/index.html`, v2 after v1 rejection), design tokens/components/accessibility in `DESIGN_SYSTEM.md`, IA and interaction rules in `UI_UX_SPECIFICATION.md`, and 21 screens with ASCII wireframes plus empty/loading/error/offline variants in `SCREEN_SPECIFICATIONS.md`. Proposed items awaiting approval include the error red, dark mode timing (proposed Step 4/5), Products entry point (no dedicated tab in the mockup), and the consent checkbox on model creation.

## 6. Security considerations

BYOK keys are envelope-encrypted server-side (ciphertext + wrapped data key + key id + last-4 + fingerprint only — no plaintext anywhere in the database, logs, crash reports, or frontend); no API endpoint ever returns a stored key; credentials are isolated per authenticated user and hard-deleted on removal. Uploads go through presigned URLs into quarantine with format/size validation, EXIF stripping, and derivative generation before use. Human photos are private assets: consent/rights attestation on model creation, adults-only posture, per-provider data-sharing differences documented (training use, retention, deletion, watermarking), account/data deletion flows specified, and abuse prevention (rate limiting, moderation-error UX, non-consensual imagery policy alignment) covered in `SECURITY_AND_PRIVACY.md`.

## 7. Technical risks

Top risks from the 37-item register (`docs/RISK_REGISTER.md`):

1. **Provider lifecycle risk** — FASHN's stable model is legacy, its successor is Preview, and its recommended API is Experimental; defaults must be re-decided with Step 3 test data.
2. **Fidelity risk** — identity, logo, pattern and colour preservation are vendor claims, not guarantees, for every provider; measured fidelity gates are required before marketing claims.
3. **Licence risk** — IDM-VTON non-commercial (excluded); p-image-try-on licence unverified (blocking); HEIC codec licensing unresolved.
4. **Privacy risk** — Gemini unpaid-tier training/human review, FASHN non-deletable request records, OpenAI 30-day abuse logs, Replicate unconfirmed training stance.
5. **Cost-estimation risk** — token/compute pricing (Gemini, OpenAI, Replicate) makes exact pre-generation quotes impossible; estimates must stay labelled.
6. **Deprecation risk** — Google Cloud Virtual Try-On and older Gemini image models have published shutdown dates.
7. **Safety/moderation risk** — fashion categories (swimwear, lingerie) may trigger provider moderation false positives; consensual-imagery abuse must be prevented by design.

## 8. Unresolved questions

Recorded with owner steps in `DECISION_LOG.md` §3 (Q-01…Q-14) and per-document open-question sections. The decisions needed earliest:

- Approve or amend the Proposed ADRs (backend stack, FASHN primary path, auth approach, hosting/cloud choice — hosting drives KMS, storage region and cost).
- Monetisation model (BYOK-only vs platform fee) — affects quotas and abuse controls.
- FASHN default model strategy (Stable-legacy vs Preview vs Experimental Agent) — decide with Step 3 fidelity/cost data.
- Replicate p-image-try-on licence verification — blocking for that model only.
- Retention/grace periods and legal review; push notifications (FCM) in v1 or polling-only; minimum Android version/device floor; dark mode timing; Products navigation entry point.

## 9. Step 2 implementation readiness

**Ready, pending user approval of this report.** Consistency checks run on 2026-12-19:

- All 27 required documents present, no extras, 7,663 lines total.
- All internal markdown links resolve (0 broken), including the mockup link from `docs/README.md`.
- Terminology (six task types, job states, module names), design tokens, and Confirmed/Proposed labelling are consistent across product, design, architecture and AI documents.
- Provider claims trace to the two official-source research notes; unverified items are labelled, not asserted.

Step 2 (Android Application Foundation) scope, tasks, testing and acceptance criteria are specified in `DEVELOPMENT_ROADMAP.md` and `ACCEPTANCE_CRITERIA.md`. Known Step 2 spikes: dependency-injection choice (Hilt vs Koin), worker framework (ARQ vs Celery) for the backend skeleton, and auth/hosting decisions above.

## 10. Recommended next actions

1. **User reviews** the mockup v2 and this report; approve, or request changes to design direction / Proposed ADRs.
2. Decide the early questions in §8 that block Step 2 scaffolding (hosting, auth, monetisation, min Android version).
3. Optionally initialise Git in `D:\Webapp\Design` and commit Step 1 artifacts as the first commit.
4. On explicit approval, begin **Step 2: Android Application Foundation** per the roadmap — app shell, navigation, design system implementation, auth and library modules against the specified API contract (mock/fixture backend first), with its own approval gate before Step 3 AI integration.

**Step 2 will not begin until the user explicitly approves.**
