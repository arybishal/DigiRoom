# Acceptance Criteria — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · **Version:** 2.0 · **Status:** Step 1 (Blueprint V2) — documentation only
**Related:** [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [TRACEABILITY_MATRIX.md](TRACEABILITY_MATRIX.md)

Criteria are **measurable**: each is verifiable by a test, a demo on real accounts/devices, or an artifact. "Works" without evidence is not acceptance. Numeric quality targets are set from measured baselines at the relevant gate — none are invented in Step 1.

---

## 1. Product-level criteria (all steps)

- **AC-P1 Tenancy:** No API, media URL, job, credential, or scheduled post is accessible across workspaces/brands; isolation suite passes in CI.
- **AC-P2 Honesty:** Every visible control works or is absent/labelled with its real state (review-pending, licence-disabled, quota-exhausted). No fake AI results, metrics, or simulated publishing.
- **AC-P3 Secrets:** BYOK keys/OAuth tokens/WP passwords never appear in clients (beyond one-time entry), logs, crash reports, or API responses; vault ciphertext verified in DB.
- **AC-P4 Publishing truth:** A job is `published` only with a confirmed external platform ID recorded; attempt history exists for every try.
- **AC-P5 Cost honesty:** Every generation/post shows cost as exact or estimate with basis; budget caps block before spend, not after.
- **AC-P6 Accessibility:** Critical journeys completable with TalkBack (Android) and keyboard (web); essential text meets contrast; 48dp targets.
- **AC-P7 Data rights:** Account deletion removes assets, credentials, tokens, and cancels scheduled jobs; export of user content/assets available.

## 2. Step 1 — Blueprint V2

- **AC-S1-1** All 15 modules + shared features specified; each traceable requirement → feature → architecture → DB → API → test → phase in [TRACEABILITY_MATRIX.md](TRACEABILITY_MATRIX.md).
- **AC-S1-2** Integration research from official sources for WordPress, 8 social platforms, Search Console, 4 AI providers; unverified items labelled with validation owner.
- **AC-S1-3** Internal links resolve; CONFIRMED vs PROPOSED separated; V1 report preserved; pending user decisions listed in completion report.
- **AC-S1-4** No code/builds/publishing performed in Step 1.

## 3. Step 2 — Core Platform Foundation

- **AC-S2-1** Android app installs and runs on a real device + emulator; V2 navigation (Home/Create/Calendar/Assets/Workspace) with real backend data, empty/loading/error states.
- **AC-S2-2** Register/login/refresh/logout; session survives restart; revoked refresh token cannot be reused.
- **AC-S2-3** Workspace + brand CRUD; brand switch re-scopes all data; cross-brand isolation tests pass.
- **AC-S2-4** Asset upload (photo picker + camera) with validation, EXIF strip, thumbnails, tags/collections, signed-URL access, delete.
- **AC-S2-5** Migrations apply cleanly on empty DB and upgrade seeded DB; rollback path documented/tested.
- **AC-S2-6** Integration framework: connector interface + encrypted vault + connection-test harness demonstrated with one dummy/real connector; audit log records credential events.
- **AC-S2-7** CI: unit + integration + isolation suites green; dependency/licence scan clean of criticals.
- **AC-S2-8** Platform review track started: privacy policy live, Meta/TikTok/LinkedIn/Pinterest applications prepared or submitted as product readiness allows (dated evidence).

## 4. Step 3 — AI Creative & Content Engine

- **AC-S3-1** BYOK connect/test/default/enable/remove for FASHN, Gemini, OpenAI, Replicate; invalid key rejected without saving; keys never re-displayed.
- **AC-S3-2** Live generation with a real user key: at least FASHN garment try-on + one text provider + one image provider produce real stored results (no mocks in the demo path).
- **AC-S3-3** Writing Rules Engine: rule CRUD, inheritance/priority, conflict surfaced (test case), compile preview matches instruction actually sent (redacted log evidence), version pinning per generation.
- **AC-S3-4** Content Studio: generate/edit/autosave/version/restore/export for blog, product, social, ad, email types; brand context applied.
- **AC-S3-5** Image Studio + Fashion Studio: generation, variations, before/after compare, export; garment try-on separated from object editing in UI and routing.
- **AC-S3-6** Fidelity/quality rubric executed on consented test set; results per provider/model recorded; defaults chosen from data.
- **AC-S3-7** Cost estimates labelled; usage records reconcile with provider-reported usage where exposed; budget cap blocks generation.
- **AC-S3-8** Licence register enforced: IDM-VTON absent, licence-unverified models disabled by default with explanation.

## 5. Step 4 — Marketing Operations

- **AC-S4-1** WordPress: connect ≥2 sites (Application Passwords, HTTPS), create/edit/draft/schedule/publish post with featured + in-article images, alt text, categories/tags; external post ID + sync verified; failure recovery demonstrated.
- **AC-S4-2** Publishing engine: manual, approval, automatic modes each demonstrated; timezone-correct scheduling incl. a DST case; duplicate-submit produces one external post; retry after forced failure succeeds without duplication.
- **AC-S4-3** Social: publish image post to at least two platforms on real (own/tester/sandbox) accounts with confirmed IDs; remaining platforms either verified or explicitly gated by pending review with interim mode working (e.g. TikTok draft, Pinterest trial).
- **AC-S4-4** Capability matrix matches shipped UI exactly — unsupported actions absent.
- **AC-S4-5** Calendar: month/week/day, drag-and-drop reschedule, WordPress+social+campaign items, approval queue, timezone display correct.
- **AC-S4-6** SEO Studio: keyword/cluster/intent flow, meta generation, heading/internal-link analysis, Search Console data for an owned property (or honest unavailable state).
- **AC-S4-7** Campaigns: brief, assets/content association, UTM links generated and attached, schedule visible in calendar.
- **AC-S4-8** Quota/cost guards: platform quotas respected (queue, not errors), X URL-cost warning shown, token-expiry reconnect flow works.

## 6. Step 5 — Web, Automation & Production

- **AC-S5-1** Web app builds and deploys; same account/data as Android (create on Android, edit/publish on web, verified both directions).
- **AC-S5-2** Automation: example workflow (new product → description → image → captions → approval → publish → record) executes with logs; no publishing step fires without policy/approval; kill switch works.
- **AC-S5-3** Analytics: dashboards label verified/estimated/unavailable correctly; date ranges; PDF report exports.
- **AC-S5-4** Team: roles enforced per module/brand; comments/approvals by second user verified.
- **AC-S5-5** Hardening: security suite + dependency scan clean of criticals; load test at agreed profile; backup restore drill timed and documented; monitoring/alerts firing in staging.
- **AC-S5-6** Release artifacts: signed Android release build, web production build, backend image — each with commit + lockfile hashes; store/data-safety declarations accurate.
- **AC-S5-7** Final completion report distinguishes completed / partially completed / unimplemented, with known limitations and review-gate status per platform.

## 7. Gate rule

A step is accepted only when its criteria are evidenced in the step completion report and the user explicitly approves. Partial acceptance is recorded as partial, with carried-over criteria named in the next step's scope.
