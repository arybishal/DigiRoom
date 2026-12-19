# Product Blueprint V2 — DigitalRoom

**Date:** 2026-12-19 · **Codename:** `MARKETING_OS_V2` · **Status:** Step 1 deliverable, awaiting user approval. No implementation has started under V2.

This is the master document. It summarises scope, modules, architecture direction, phases and decisions; detail lives in the linked documents. Where this summary and a detail document conflict, the detail document governs and the conflict must be logged in [DECISION_LOG.md](DECISION_LOG.md).

## 1. From V1 to V2

| Dimension | V1: AI Virtual Try-On Studio | V2: DigitalRoom |
|---|---|---|
| Product | Specialised fashion try-on | AI Digital Marketing & Creative OS |
| Core loop | Model + garment → generated photo | Research → create → publish → schedule → measure → automate |
| Modules | 7 (home, models, products, try-on, providers, gallery, settings) | 15 modules + shared platform capabilities |
| Tenancy | Single user | Workspaces → brands → members/roles; client isolation |
| Integrations | AI providers (BYOK) | AI providers + WordPress + 8 social platforms + Search Console/analytics |
| Publishing | Export/save only | Manual, approval-based, automatic publishing with scheduler |
| Content | Image generation only | Long-form/social/ad/email content + Writing Rules Engine |
| Platforms | Android first, web later | Same (CONFIRMED, unchanged) |
| Design | Modern minimalist monochrome, Inter | Same identity, expanded IA (Home/Create/Calendar/Assets/Workspace) |
| Roadmap | 5 steps (try-on centric) | 5 steps (platform → creative → operations → web/automation) |

Fashion Studio preserves V1 intact as Module 05. V1 docs (`../docs/`) and completion report are preserved; V1 backend/web prototypes exist (tests/build passing) and Android was stopped incomplete — V2 Steps 2–5 absorb/rework these assets under V2 architecture (see [README.md](README.md)).

## 2. Users and value

Marketers, freelancers, business owners, creators, agencies (personas in [PRODUCT_VISION.md](PRODUCT_VISION.md)). Value: one brand-aware room for the whole marketing operation, Android-first, BYOK so AI costs stay with the user's own provider accounts.

## 3. Module map

| # | Module | One-line purpose | Phase |
|---|---|---|---|
| 01 | Dashboard | Role/brand-aware overview, approvals, schedule, quick actions | 2 (shell) → 4/5 (full data) |
| 02 | AI Content Studio | Articles, descriptions, captions, ads, email, rewrite/translate/repurpose, rich editor, versions | 3 |
| 03 | Custom Writing Rules Engine | Layered rules compiled into AI instruction context, conflict-safe | 3 |
| 04 | AI Image Studio | Text/image-to-image, product/ad/social/blog images, bg remove/replace, upscale | 3 |
| 05 | Fashion Studio | Model/garment libraries, virtual try-on, fashion photography (V1 preserved) | 3 |
| 06 | WordPress Manager | Multi-site posts/pages/media, draft/publish/schedule, SEO meta where supported | 4 |
| 07 | Social Media Manager | 8 platforms, composer, queue, scheduling, analytics where supported | 4 |
| 08 | Content Calendar | Month/week/day, drag-drop, approvals, timezone-correct scheduling | 4 |
| 09 | SEO Studio | Keywords, optimisation, audits, internal links, Search Console | 4 |
| 10 | Campaign Manager | Objectives, briefs, budgets, assets, UTM, reporting | 4 |
| 11 | Analytics & Reporting | Website/social/campaign metrics, truth-labelled, PDF reports | 5 |
| 12 | Research Studio | Website/competitor/trend research with sources, research→article | 4 |
| 13 | Brand Manager | Multi-brand identity, voice, rules, accounts, isolation | 2 |
| 14 | Automation Studio | Trigger/condition/action workflows with approvals and logs | 5 |
| 15 | Asset Library | All media/documents, search, tags, collections, usage history | 2 |

Shared: AI Provider Manager (BYOK, Phase 3; framework Phase 2), prompt library (3), notifications (2/4), team collaboration + client management + approvals (2 foundation, 5 full). Optional later: email marketing, leads, landing pages, ad creative studio, video/subtitles/voiceover, influencer research, link-in-bio, QR. UTM builder ships inside Campaign Manager (Phase 4).

Detail: [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md), requirements: [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md), behaviour: [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md), flows: [USER_FLOWS.md](USER_FLOWS.md).

## 4. Platform and architecture direction

- **Clients:** Android Kotlin/Jetpack Compose first; Next.js/TypeScript web in Step 5. Identical business logic via backend APIs; no AI/publishing logic in clients.
- **Backend:** Python/FastAPI **modular monolith** (PROPOSED stack, validated in [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md)), PostgreSQL + Alembic, Redis + background workers, S3-compatible object storage, REST/OpenAPI, envelope-encrypted secrets, structured logging/monitoring. Module boundaries allow future service extraction; no premature microservices.
- **Engines:** AI orchestration (provider registry/adapters/capability registry/task router), Writing Rules Engine, Publishing Engine + Scheduler, Workflow Engine, connector framework for WordPress/social/analytics.
- **Tenancy:** User → Workspace → Brand → everything. Every entity carries workspace ownership; brand-scoped entities also carry brand ownership. Role-based access at workspace and brand level.
- **Publishing:** manual / approval-based / automatic; UTC storage + IANA timezone preservation; idempotency keys; attempt history; success only on external confirmation with post ID. Detail: [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md).
- **Design:** modern minimalist monochrome, Inter + Instrument Serif italic accents. Android nav: Home / Create / Calendar / Assets / Workspace. Web: full sidebar module nav. Detail: [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md), [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md), [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md).

## 5. Integration reality (researched, official sources)

Integration claims in this blueprint come from `../research/` notes (accessed 2026-12-19). Headlines that shape the product:

- **WordPress:** self-hosted core REST + Application Passwords (HTTPS, WP ≥5.6, dedicated Author/Editor user) is the primary connector; capability preflight required; Gutenberg block markup via `content.raw`; Yoast/RankMath SEO meta **cannot be promised** via core REST (detect-or-companion strategy); WP-Cron scheduling unreliable → DigitalRoom-side scheduling preferred. WordPress.com is a separate OAuth connector, later.
- **Meta (Instagram/Facebook/Threads):** one Meta app, three token types with refresh jobs; no native scheduling for Instagram/Threads (our scheduler; containers created just-in-time, 24h expiry); App Review + Business Verification gate multi-customer publishing; quota-aware queue (e.g. IG/Threads daily caps); never promise personal profiles, Groups, or story stickers.
- **LinkedIn/TikTok:** organisational vetting/audit are long poles — interim modes (personal-profile LinkedIn, TikTok draft upload) planned; applications start early.
- **Pinterest:** Trial-access pins are invisible; Standard access review required before user-facing launch.
- **X:** only paid-per-post platform (link posts cost far more) — pricing pass-through decision required.
- **YouTube:** upload quota is per Google project, shared across all users until audit/extension; `publishAt` scheduling can be delegated.
- **Search Console:** OAuth read-only, free, 2–3 day data lag, top-rows caps → daily snapshot sync; completeness/delay, not quota, is the constraint.
- **AI providers:** FASHN is the dedicated try-on provider (stable model legacy, Try-On Max Preview, Agent Experimental); Gemini/OpenAI are general image/text generation-editing with no try-on preservation guarantee; Replicate models vetted per-model (IDM-VTON non-commercial — excluded; p-image-try-on licence unverified — disabled by default).

Per-platform matrices: [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md), [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md), [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md).

## 6. Five-step roadmap (summary)

1. **Product Blueprint V2** — this documentation set. Gate: user approval.
2. **Core Platform Foundation** — Android shell + design system, backend, DB, auth, workspaces/brands/roles, asset library, integration framework, notifications skeleton.
3. **AI Creative & Content Engine** — BYOK provider manager, writing rules, content editor, image studio, Fashion Studio, prompt library, brand context.
4. **Marketing Operations** — WordPress, social (staged by review readiness), calendar, publishing engine, SEO, campaigns, research, approvals.
5. **Web, Automation & Production** — Next.js web, analytics/reporting, automation studio, team collaboration completion, hardening, testing, deployment, release.

Each step: objectives, scope, sequence, acceptance criteria, tests, deliverables, risks, gate — [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md), [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md).

## 7. Decisions and open items

Confirmed vs Proposed register: [DECISION_LOG.md](DECISION_LOG.md). Pending user decisions include: DigitalRoom domain/trademark verification, monetisation model (BYOK-only vs platform fee — affects X pass-through and quotas), hosting/cloud choice, auth approach confirmation, launch social-platform order given review gates, retention periods/legal review, minimum Android version. None of these block blueprint approval; several block Step 2 scaffolding choices and are flagged there.

## 8. Quality checks

Traceability (requirement → feature → architecture → entity → API → test → phase) is mandatory: [TRACEABILITY_MATRIX.md](TRACEABILITY_MATRIX.md). Risks: [RISK_REGISTER.md](RISK_REGISTER.md). Security: [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md). Final Step 1 report: [STEP_1_V2_COMPLETION_REPORT.md](STEP_1_V2_COMPLETION_REPORT.md).
