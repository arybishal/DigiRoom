# Decision Log — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · ADR = architecture/product decision record. **CONFIRMED** = user-decided or verified; **PROPOSED** = blueprint recommendation awaiting approval/validation.

## Confirmed decisions

| ID | Decision | Context / consequences |
|---|---|---|
| ADR-201 | Product expands to AI Digital Marketing & Creative OS; Fashion Studio preserves V1 try-on as specialised module | User scope expansion 2026-12-19. V1 docs preserved; V2 governs conflicts |
| ADR-202 | Name = **DigitalRoom** (user-chosen 2026-12-19), codename `MARKETING_OS_V2`, branding configurable, availability unverified | Overrides template "name not selected". Verification checklist in [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md) |
| ADR-203 | Android Kotlin/Jetpack Compose first; Next.js/TypeScript web later; shared backend/DB/AI/business logic | Carried from V1, re-confirmed |
| ADR-204 | BYOK AI providers via modular adapters (FASHN, Gemini, OpenAI, Replicate, more later) | Keys encrypted server-side, never client-visible |
| ADR-205 | Social scope = IG, FB, LinkedIn, Pinterest, TikTok, YouTube, X, Threads, each per real official API | Capability matrix governs UI; unsupported never simulated |
| ADR-206 | Publishing modes: manual + approval-based + configurable automatic, explicit permissions | Success only on external confirmation |
| ADR-207 | Five-step roadmap with approval gates; Step 2 not started | Blueprint approval required first |
| ADR-208 | Design identity: modern minimalist monochrome, Inter + Instrument Serif italic accents; Android nav Home/Create/Calendar/Assets/Workspace | V1 mockup v2 direction extended |
| ADR-209 | Documentation-only Step 1; existing V1 backend/web prototypes absorbed/reworked in Steps 2–5, Android V1 incomplete | Honest asset status; no pretending prototypes are V2 |
| ADR-210 | Official APIs only; no scraping/terms-violating integrations | Review processes accepted as lead-time dependencies |

## Proposed decisions (awaiting approval)

| ID | Proposal | Rationale / alternative |
|---|---|---|
| ADR-301 | Backend Python/FastAPI modular monolith, PostgreSQL+Alembic, Redis+workers, S3-compatible storage | Continuity with V1 prototype; extract services later only if needed |
| ADR-302 | Backend-owned accounts, JWT access + rotating refresh; Google/Apple sign-in later | Alternatives: managed auth (faster, vendor lock) — decide before Step 2 |
| ADR-303 | Workspace→Brand tenancy with role-based access (Owner/Admin/Editor/Viewer + brand restriction) | Agency/client isolation requirement |
| ADR-304 | FASHN primary for try-on; Gemini/OpenAI labelled general generation/editing; Replicate per-model vetted, IDM-VTON excluded, p-image-try-on disabled pending licence | Research findings; revisit with Step 3 fidelity data |
| ADR-305 | WordPress connector = self-hosted REST + Application Passwords; WP.com OAuth later; DigitalRoom-side scheduling preferred | Research: capability preflight, Gutenberg raw markup, WP-Cron unreliability |
| ADR-306 | Social launch order staged by review readiness (Meta/YouTube/Pinterest-Standard first wave; LinkedIn Page/TikTok public when vetted) | Long-pole approvals started in Step 2/3, not Step 4 |
| ADR-307 | X cost pass-through/warning model (per-post pricing, link posts ~13×) | Monetisation decision needed (Q-02) |
| ADR-308 | Writing Rules compilation order + hard-constraint precedence + conflict blocking | [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md) |
| ADR-309 | Analytics truth labels (verified/estimated/unavailable) + snapshot storage | Platform metric gaps/deprecations |
| ADR-310 | Optional modules deferred (email, leads, landing pages, video, voiceover, influencer, link-in-bio) | Prioritisation in [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) §6 |

## Deviations from V1 (recorded)

- V1 single-user model → V2 workspace/brand tenancy (schema/API redesign, V1 prototype data not migrated as-is).
- V1 roadmap replaced by V2 five steps; V1 Step 2–5 implementation prompt superseded by Blueprint V2 before Android completion.
- V1 gallery/settings modules absorbed into Asset Library/Workspace; V1 provider manager becomes shared platform capability.
- Product name: V1 "AI Virtual Try-On Studio" → DigitalRoom (Fashion Studio retains try-on identity).

## Open questions

| ID | Question | Owner phase |
|---|---|---|
| Q-01 | DigitalRoom domain/trademark/store verification outcome; modifier or fallback if blocked | Before launch |
| Q-02 | Monetisation: BYOK-only free/paid tiers vs platform fee; X cost pass-through | Step 2 |
| Q-03 | Hosting/cloud provider (drives KMS, storage region, cost, data residency) | Step 2 |
| Q-04 | Auth: backend-owned vs managed; social sign-in timing; 2FA timing | Step 2 |
| Q-05 | Minimum Android version/device floor; push (FCM) in v1 or later | Step 2 |
| Q-06 | Keyword data source for SEO Studio (paid API vs estimates only) | Step 4 |
| Q-07 | GA4 integration scope for Analytics | Step 5 |
| Q-08 | Retention/grace periods + legal review (privacy, consent, client data) | Step 2/5 |
| Q-09 | FASHN default model strategy (legacy stable vs Preview Max vs Experimental Agent) with fidelity data | Step 3 |
| Q-10 | Replicate p-image-try-on licence verification | Step 3 |
| Q-11 | Social launch order + who owns platform app-review submissions/business verification | Step 2/4 |
| Q-12 | Client approval links (external approvers without accounts) yes/no | Step 5 |
| Q-13 | Real-time co-editing in Content Studio vs comments-only | Step 5 |
| Q-14 | Pricing-data update cadence for provider/platform cost estimates | Step 3 |
