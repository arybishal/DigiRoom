# Development Roadmap — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · **Version:** 2.0 · **Status:** Step 1 (Blueprint V2) — documentation only
**Product:** DigitalRoom — AI Digital Marketing Operating System (name **CONFIRMED** by user 2026-12-19; see [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md))
**Related:** [PRODUCT_BLUEPRINT_V2.md](PRODUCT_BLUEPRINT_V2.md) · [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) · [RISK_REGISTER.md](RISK_REGISTER.md) · [TRACEABILITY_MATRIX.md](TRACEABILITY_MATRIX.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md)

> **CONFIRMED** = decided by the user / Step 1 blueprint. **PROPOSED** = recommendation awaiting approval at the step gate. Durations are deliberately not promised; sequencing and gates are the commitment.

---

## 1. Roadmap at a glance

| Step | Name | Outcome | Gate |
|---|---|---|---|
| 1 | Product Blueprint V2 | This documentation set; integration research; traceability | User approves blueprint |
| 2 | Core Platform Foundation | Android shell + backend + auth/workspace/brands/assets + integration framework | Foundation demo + tests green |
| 3 | AI Creative & Content Engine | BYOK, writing rules, content editor, image studio, fashion try-on | End-to-end create flow on real keys |
| 4 | Marketing Operations | WordPress, social, calendar, publishing engine, SEO, campaigns, approvals | Publish to own accounts/sites verified |
| 5 | Web, Automation & Production | Next.js web, analytics, automation, team, hardening, release | Production readiness review |

**CONFIRMED sequencing rules**

1. Android first (Kotlin/Jetpack Compose); web (Next.js/TypeScript) in Step 5 on the same backend. No business logic duplicated in clients.
2. Modular monolith backend (FastAPI/PostgreSQL/Redis/S3-compatible storage). No premature microservices.
3. BYOK for all AI providers; no platform-owned AI keys for user generation.
4. Publishing supports manual, approval-based, and configurable automatic modes — automatic is opt-in per workspace/brand/channel, never a default.
5. **External review/audit applications start early** (see §7) — they are the longest-lead items in the whole programme and must not wait for Step 4 code.

## 2. Existing V1 assets to absorb (not discard)

V1 (AI Virtual Try-On Studio) produced, before the scope expansion:

- A working **backend prototype** (FastAPI: auth, models/products, BYOK credential encryption, provider adapters for FASHN/Gemini/OpenAI/Replicate, async generation jobs, signed media) with passing tests.
- A working **web prototype** (Next.js: dashboard, models/products, try-on, gallery, providers, settings) that builds.
- An **incomplete Android app** (foundation work started; not build-verified at expansion time).
- 27 V1 documents + mockup v2 (modern minimalist monochrome, Inter) — design language carries into V2.

**Absorption plan (PROPOSED, Step 2):** audit V1 backend/web code against V2 architecture; keep the provider-adapter layer, credential vault, job engine and media pipeline as the seed of the AI engine; add workspace/brand scoping as a migration, not a rewrite; treat V1 web as a reference implementation for Step 5, not as the Step 5 codebase by default; finish or restart Android on the V2 navigation (Home/Create/Calendar/Assets/Workspace) — decision recorded at Step 2 gate. V1 single-user data model must gain `workspace_id`/`brand_id` ownership before any multi-user release; no V1 prototype data is production data.

---

## 3. Step 1 — Product Blueprint V2 (this step)

- **Objectives:** one internally consistent blueprint for all 15 modules + shared features; verified integration research; traceability from requirement to phase.
- **Scope:** documentation only. No code, no builds, no external publishing, no credentials.
- **Dependencies:** V1 docs/research; official platform documentation.
- **Sequence:** product/modules → architecture/database/API → integration research (WordPress, 8 social platforms, Search Console, 4 AI providers) → design → security → roadmap/acceptance/traceability → completion report.
- **Acceptance criteria:** see [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) §2.
- **Tests:** documentation quality checks (module coverage, link check, conflict check) — [TESTING_STRATEGY.md](TESTING_STRATEGY.md) §2.
- **Deliverables:** `docs-v2/` set incl. [STEP_1_V2_COMPLETION_REPORT.md](STEP_1_V2_COMPLETION_REPORT.md); V1 report preserved.
- **Risks:** scope creep baked into the blueprint (R-01); unverified platform claims (R-02).
- **Approval gate:** user approves blueprint + pending decisions list. **Step 2 does not start without explicit approval.**

## 4. Step 2 — Core Platform Foundation

- **Objectives:** a real, multi-tenant-capable skeleton every later module plugs into.
- **Scope:**
  - Android foundation: app shell, V2 navigation (Home/Create/Calendar/Assets/Workspace), design system implementation, auth screens, offline-tolerant state.
  - Backend: FastAPI modular monolith, PostgreSQL + Alembic migrations, Redis queue, S3-compatible storage, structured logging, health/readiness.
  - Identity: registration/login, sessions/refresh rotation, workspace creation, roles (owner/admin/editor/viewer — PROPOSED set), invitations (basic).
  - Brands: brand CRUD, brand context switching, brand isolation enforced in every query.
  - Asset library core: upload (validated, EXIF-stripped), variants/thumbnails, tags/collections, signed URLs, search/filter.
  - Integration framework: connector interface, credential vault (envelope encryption), connection test harness, webhook receiver skeleton, audit log.
  - Absorb V1 backend seeds (adapters/vault/jobs/media) behind workspace/brand scoping.
- **Dependencies:** Step 1 approval; hosting decision (drives KMS/storage region); domain + privacy policy URL (needed for platform reviews, §7).
- **Sequence:** repo/CI → DB schema + migrations → auth/workspace/brand → asset pipeline → Android shell + auth + brand switch → integration framework + vault → dashboard skeleton with real data.
- **Acceptance criteria:** [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) §3.
- **Tests:** unit + API integration + cross-workspace isolation tests; Android UI smoke; migration up/down on empty and seeded DB.
- **Deliverables:** installable Android build (internal), deployed dev backend, migration set, Step 2 report.
- **Risks:** tenancy retrofit pain if V1 code is absorbed carelessly (R-03); auth scope creep (social login/2FA timing).
- **Approval gate:** foundation demo on a real device + isolation test evidence.

## 5. Step 3 — AI Creative & Content Engine

- **Objectives:** users can create real marketing content and imagery with their own keys, under brand + writing-rule control.
- **Scope:**
  - BYOK provider manager: FASHN, Gemini, OpenAI, Replicate (per-model vetting; IDM-VTON excluded, licence-unverified models disabled by default).
  - AI provider registry + capability registry + task router; cost estimation with honest labelling (exact vs estimate).
  - Writing Rules Engine: global/workspace/brand/content-type/platform/language rules, priority, inheritance, conflict detection, compile-to-instruction preview, versioning, rule testing.
  - Content Studio: editor with autosave + version history, blog/product/social/ad/email/landing generation, rewrite/grammar/summarise/translate/repurpose, export.
  - Image Studio: text-to-image, image-to-image, product/ad/social/blog imagery, background remove/replace, enhancement/upscale where provider-verified, brand styles.
  - Fashion Studio: full V1 try-on (model/product libraries, identity/garment preservation workflow, before/after, variations, batch where supported) as a first-class module.
  - Prompt library; brand context injection into every generation.
- **Dependencies:** Step 2 vault/assets/brands; user-supplied real API keys for live verification (BYOK — no keys, no live proof; mocked-transport tests only until then).
- **Sequence:** registry/adapters hardening → writing rules engine → content editor → image studio → fashion studio port → prompt library → fidelity/quality test set.
- **Acceptance criteria:** [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) §4.
- **Tests:** adapter contract tests (recorded fixtures, no live keys in CI), rules-engine conflict tests, fidelity rubric on consented test set, cost-estimate labelling tests.
- **Deliverables:** Android create flows end-to-end; Step 3 report with per-provider verified capability table.
- **Risks:** provider lifecycle (FASHN stable-legacy/Preview/Experimental), identity/logo drift, Gemini unpaid-tier training exposure, token-pricing cost surprises (R-10…R-16).
- **Approval gate:** live generation with a real user key for at least FASHN try-on + one text/image provider; fidelity results recorded, not promised.

## 6. Step 4 — Marketing Operations

- **Objectives:** content actually reaches WordPress and social channels, scheduled and approval-controlled.
- **Scope:**
  - Publishing engine: manual / approval-based / automatic modes; UTC storage + IANA timezone; idempotency, retries, attempt history, duplicate prevention, external-ID confirmation (a sent request is never "published").
  - WordPress Manager: multiple sites, Application Passwords over HTTPS (dedicated least-privilege user), posts/pages/categories/tags/media, drafts/schedule (`future`), featured/in-article images + alt text, preview, sync, failure recovery. SEO-plugin meta only where detected/companion-supported — never promised via core REST.
  - Social Media Manager: Instagram, Facebook, Threads, LinkedIn, Pinterest, TikTok, YouTube, X — capability-matrix-driven UI (unsupported actions absent, not dead buttons).
  - Content Calendar: month/week/day, drag-and-drop, WordPress + social + campaign timelines, approval queue, reminders, timezone handling.
  - SEO Studio: keyword research/clustering/intent, on-page optimisation, meta generation, internal linking, audits, Search Console integration.
  - Campaign Manager: objectives, audiences, briefs, budgets, assets/content association, UTM links, schedules.
  - Approval workflows across calendar/publishing.
- **Dependencies:** Step 3 content/assets; **platform review/audit approvals (§7)**; WordPress test sites; Search Console property access.
- **Sequence:** publishing engine core → WordPress connector → calendar + approvals → Meta (IG/FB/Threads) → Pinterest/YouTube/X → LinkedIn/TikTok (audit-gated; interim modes first) → SEO → campaigns.
- **Acceptance criteria:** [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) §5.
- **Tests:** connector contract tests; sandbox/draft-mode publishing tests per platform ([TESTING_STRATEGY.md](TESTING_STRATEGY.md) §6); scheduler timezone/idempotency/duplicate tests; failure-recovery drills.
- **Deliverables:** publish-to-own-accounts verified per platform; capability matrix as shipped; Step 4 report.
- **Risks:** review rejection/delay (R-05…R-09), X pay-per-post cost, YouTube shared quota, TikTok audit UX constraints vs scheduling, WordPress SEO-meta limits.
- **Approval gate:** end-to-end article→WordPress and post→at least two social platforms on real accounts, with attempt history and confirmed external IDs.

## 7. External review/audit track (starts in Step 2, parallel)

Research (`../research/`) shows customer-account publishing is gated almost everywhere. These are calendar-time risks, so applications start as soon as a demonstrable product + privacy policy exist (Step 2), not when Step 4 code is ready:

| Platform | Gate | Interim mode while waiting |
|---|---|---|
| Instagram / Facebook | Meta App Review per permission + Business Verification (Advanced Access) | Standard Access: own/role accounts only |
| Threads | App Review per `threads_*` permission | Invited Threads Testers only |
| LinkedIn | Partner/Community Management access for Page posting & analytics | Personal-profile posting (`w_member_social`) |
| Pinterest | Trial → Standard access review (demo video) | Trial sandbox Pins (creator-visible only), low daily caps |
| TikTok | App review + separate Direct Post audit for public posts | Draft upload to creator inbox; unaudited = private-only, ≤5 users/24h |
| YouTube | OAuth verification; Compliance Audit + quota extension beyond 100 uploads/day/project | Default quota (shared across all users) |
| X | Developer account + prepaid credits (pay-per-use: ~$0.015/post, ~$0.20/post with URL — verify live) | Own account with credits; cost controls in product |
| WordPress | None (self-hosted REST + Application Passwords) | Full function immediately |
| Search Console | OAuth + property ownership | Own properties |

Each submission needs: working demo/screencast per permission, privacy policy, data-deletion story, least-privilege scopes. Track submissions as roadmap deliverables with owners; a rejection loops back with fixes, it does not silently slip.

## 8. Step 5 — Web, Automation & Production

- **Objectives:** same product on web; automation; analytics; team; production hardening and release.
- **Scope:**
  - Next.js web app: full module parity per [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md), responsive, shared backend/auth/data.
  - Automation Studio: triggers/conditions/actions/delays/approvals, versioning, execution logs, permission-gated publishing steps.
  - Analytics & Reporting: website/WordPress/social/campaign metrics with verified vs estimated vs unavailable labelling, date ranges, AI summaries, PDF export.
  - Research Studio completion (sources preserved, fact vs suggestion separated) if not landed in Step 4.
  - Team collaboration: roles/permissions hardening, comments, client management basics.
  - Production: security review, load/performance, backup/restore drills, monitoring/alerting, deployment pipelines, store release (Android) + web launch.
- **Dependencies:** Steps 2–4 stable APIs; analytics API approvals (Meta/LinkedIn insights etc. ride the same review track).
- **Sequence:** web shell + parity → analytics ingestion → automation engine → team hardening → security/load → release candidate → launch.
- **Acceptance criteria:** [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) §6.
- **Tests:** cross-platform sync E2E, automation safety tests (no publish without policy), load, accessibility audit, restore drill.
- **Deliverables:** production Android + web, deployment/runbook docs, final completion report.
- **Risks:** automation auto-publish harm (R-20), analytics metric gaps misread as zeros, web parity scope creep.
- **Approval gate:** production readiness review — security, backups, monitoring, support/rollback plan signed off.

## 9. Cross-step rules

- Every step ends with a completion report + explicit user approval before the next step's implementation. Documentation updates land with the code they describe.
- No dead buttons: a feature gated by review/licence/capability is hidden or labelled with its real state, never simulated.
- No fake AI results, no fabricated metrics, no invented provider/platform capabilities — unverified items stay labelled UNVERIFIED until tested.
- Secrets never in clients, logs, or repos; BYOK keys and OAuth tokens only in the encrypted vault.
- Scope control: new module ideas go to the backlog with value/complexity/dependency scoring (see [PRODUCT_BLUEPRINT_V2.md](PRODUCT_BLUEPRINT_V2.md) shared-features prioritisation), not into the current step.
