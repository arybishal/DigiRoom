# Development Roadmap

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 in progress (documentation only)
- **Related:** [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) · [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [RISK_REGISTER.md](RISK_REGISTER.md) · [DECISION_LOG.md](DECISION_LOG.md) · [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md)

**Confirmed sequence:** Step 1 planning/design → Step 2 Android
foundation → Step 3 AI engine/try-on → Step 4 advanced studio + web →
Step 5 production hardening/release. **Each step ends at an approval
gate. Step 2 does not begin until the user explicitly approves the
Step 1 completion report.** No production code is written in Step 1.
Durations are intentionally not promised here; estimates are made at
each gate with the scope then approved.

---

## Step 1 — Product Planning and Design Specification

**Objectives:** Produce a complete development blueprint another developer
or coding agent can follow without guessing product/architecture
decisions; verify provider capabilities from official sources; separate
confirmed from proposed decisions.

**Features/scope:** Documentation only — product vision/requirements,
feature and screen specifications with wireframes, design system,
system/Android/web/backend/AI-engine architecture, provider research and
integration design, database/API/image/storage design, security/privacy,
performance, testing, dependencies/licences, risks, roadmap, acceptance
criteria, decision log; visual app mockup as a design artifact.

**Dependencies:** User decisions in the Step 1 brief; official provider
documentation (accessed 2026-12-19).

**Tasks:**

- Research FASHN, Gemini, OpenAI, Replicate (capabilities, APIs, pricing,
  limits, privacy) with Verified/Preview/Experimental/Unverified labels.
- Specify all modules: Home, Model Studio, Product Studio, Try-On
  Studio, Provider Manager, Gallery/History, Settings.
- Design shared backend (FastAPI/PostgreSQL/Redis/object storage),
  Android (Kotlin/Compose, Clean Architecture + MVVM), future web
  (Next.js/TypeScript) on the same APIs.
- Define BYOK credential lifecycle, AI engine (registry/adapters/router/
  jobs), database schema, API contracts, security/privacy posture.
- Produce wireframes + visual mockup; five-step roadmap with gates.

**Testing requirements:** Documentation consistency checks; all internal
links verified; provider claims traceable to official sources; mockup
screens match screen specifications.

**Acceptance criteria:** All required documents exist and are internally
consistent; major screens wireframed; architecture/database/API specified;
providers researched with sources; security risks documented; roadmap and
measurable acceptance criteria complete; `STEP_1_COMPLETION_REPORT.md`
delivered. (Detail: [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md).)

**Risks:** Provider facts ageing before Step 3 (mitigated by re-verification
task); design decisions needing user revision at gate.

**Deliverables:** `docs/` documentation set, mockup, completion report.
Git commit of Step 1 artifacts if the project folder is under Git.

**Approval gate:** ⛔ User reviews the completion report + mockup and
explicitly approves (or requests changes). **Step 2 is blocked until
then.**

---

## Step 2 — Android Application Foundation

**Objectives:** Build the Android app shell and shared backend foundation
with accounts, asset libraries, and provider-credential management —
without live AI generation yet (fake adapter only), proving performance
on budget devices.

**Features:**

- Android: onboarding/auth, Home dashboard, Model Studio, Product
  Studio, Gallery shell, Settings, design-system implementation.
- Backend: auth + user isolation, asset upload/derivatives/storage,
  model/product/project APIs, credential storage (envelope encryption)
  + Provider Manager APIs with connection-test plumbing, job model with
  fake adapter.
- Upload pipeline: client compression, background/resumable uploads,
  server validation, EXIF stripping, thumbnails/previews.

**Dependencies:** Step 1 approval; hosting/storage/KMS choices recorded in
decision log; dependency versions pinned + licence inventory started.

**Tasks:** Project scaffolding (Clean Architecture + MVVM); design tokens
→ Compose theme/components; API implementation per specification;
database migrations; credential encryption + redaction; CI with unit/UI/
integration tests; budget-device performance harness.

**Testing requirements:** Unit + Compose UI tests; API integration tests
incl. ownership/IDOR and deletion cascades; upload abuse cases;
budget-device performance pass; verification that no provider keys exist
on the client or in logs/crash reports.

**Acceptance criteria:** User can register/login, manage models/products
with photos, add/test/disable/remove provider credentials (test via fake
or agreed probe), browse gallery shell — all on the budget-device profile
within performance budgets; security checks in
[TESTING_STRATEGY.md](TESTING_STRATEGY.md) §8 Step 2 gate pass.

**Risks:** Auth/identity choice churn; HEIC handling; upload reliability
on poor networks; scope creep into generation (explicitly excluded).

**Deliverables:** Installable Android build (internal), backend deployed
to staging, updated docs/decision log, Step 2 report.

**Approval gate:** ⛔ User reviews build + report; approves Step 3 scope
(launch providers/models) before AI integration begins.

---

## Step 3 — AI Engine and Virtual Try-On Integration

**Objectives:** Ship real generation: provider adapters, task routing,
job lifecycle, cost estimation/usage, and Try-On Studio end-to-end, with
measured fidelity per provider/model.

**Features:**

- AI engine: provider + capability registries, adapters (FASHN primary;
  Gemini/OpenAI editing + experimental try-on; Replicate subject to
  licence), router validation, per-credential queues, polling/webhooks,
  result download/QC flags, error mapping, cost/usage tracking.
- Try-On Studio UX: model + product selection, provider/model choice
  with capability/privacy/cost notices, parameters, instructions,
  progress stages, cancel/retry, result compare, save/export, regenerate.
- Gallery/history with generation metadata; Provider Manager usage views.

**Dependencies:** Step 2 approval; provider test accounts with capped
spend; **blocking validations** — Replicate p-image-try-on licence,
FASHN test-probe/cancellation/lifecycle re-check, Gemini paid-tier
detection, OpenAI model-access probe (see
[AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) §3); consented
fidelity test set.

**Tasks:** Re-verify all provider pricing/limits/lifecycle; implement
adapters + contract fixtures; fidelity + moderation evaluation;
estimate-accuracy validation; privacy notices per provider; live smoke
tests outside CI.

**Testing requirements:** Adapter contract tests green; fidelity
scorecards for every launch model/task; moderation false-positive
mapping; idempotency/worker-crash recovery tests; cost estimate vs
actual variance within agreed tolerance; no live keys in CI.

**Acceptance criteria:** A user with their own FASHN key can complete
garment try-on end-to-end with estimate shown before spend, result saved
to gallery with metadata, errors mapped actionably; Gemini/OpenAI
editing paths labelled correctly (experimental try-on); non-commercial/
unverified-licence models cannot route commercially (tested); Step 3
gate in testing strategy passes.

**Risks:** Preview/Experimental provider changes (R-01/R-02); fidelity
shortfalls (R-26/R-27); moderation false positives (R-25); licence
blocking Replicate (R-11). See [RISK_REGISTER.md](RISK_REGISTER.md).

**Deliverables:** Android build with live generation (internal/beta),
fidelity scorecard report, updated registry/rates, Step 3 report.

**Approval gate:** ⛔ User reviews results + scorecards; approves Step 4
scope and any provider/model changes.

---

## Step 4 — Advanced Studio and Web Platform

**Objectives:** Deepen the studio (projects, batch/catalogue workflows,
advanced editing tasks) and launch the web client on the shared backend
without forking business logic.

**Features (proposed, prioritised at gate):**

- Projects/collections, batch try-on (one garment × many models and vice
  versa) with cost confirmation and queue management.
- Advanced tasks: product-to-model, background editing, enhancement,
  multi-garment flows where providers support them; quality-check flags
  in gallery.
- Web app (Next.js/TypeScript): auth, libraries, Try-On Studio, gallery,
  Provider Manager — same APIs, design system, and privacy notices.
- Notifications (push/email) for job completion; richer usage analytics
  for users.

**Dependencies:** Step 3 approval; web hosting/domain decisions; expanded
fidelity set for new tasks; push-notification provider choice.

**Tasks:** Batch job orchestration on existing engine; web implementation
against OpenAPI contracts; cross-client consistency (assets/jobs/defaults
identical on Android and web); accessibility pass on web.

**Testing requirements:** Web unit/component/e2e; cross-client integration
tests; batch cost/idempotency tests; expanded fidelity evaluation;
performance budgets on web (proposed Core Web Vitals targets set at gate).

**Acceptance criteria:** Same account works seamlessly on Android + web;
batch generation respects per-credential limits and cost confirmations;
advanced tasks labelled by capability/licence status; no Android-only
business logic in backend (verified by web parity).

**Risks:** Scope sprawl; batch spend surprises; web/Android UX divergence;
provider limit exhaustion under batch load.

**Deliverables:** Web app (staging/beta), advanced Android features,
updated docs, Step 4 report.

**Approval gate:** ⛔ User reviews; approves release scope for Step 5.

---

## Step 5 — Production Hardening and Release

**Objectives:** Make the product safe, compliant, supportable, and
releasable to the public on Android (and web if approved).

**Features/scope:** Security hardening, privacy/legal finalisation,
observability/support tooling, store release, staged rollout.

**Dependencies:** Step 4 approval; legal review (terms, privacy policy,
content policy, regional requirements); app-store accounts; production
hosting/backup infrastructure.

**Tasks:**

- Penetration test + remediation; dependency/model licence re-verification;
  deletion/export verification incl. backup ageing; incident playbooks
  (credential leak, provider outage, abuse surge).
- Load testing; backup/restore rehearsal; monitoring/alerting dashboards;
  support playbooks distinguishing our vs provider faults.
- Content-policy enforcement workflow live (report/review/sanctions);
  age/consent flows finalised; store listing accuracy (AI disclosure,
  BYOK costs, watermark/experimental labels).
- Staged rollout with error/cost/fidelity monitoring and rollback plan.

**Testing requirements:** Step 5 gate in
[TESTING_STRATEGY.md](TESTING_STRATEGY.md): pen test, load test,
privacy-deletion verification, store-policy review, release-candidate
regression on device matrix, fidelity re-run on launch models.

**Acceptance criteria:** No open High/High risks without written
acceptance; legal documents published; support + incident processes
staffed; staged rollout metrics within agreed thresholds before full
release.

**Risks:** Store rejection (R-36); legal/regional surprises (R-16);
provider changes during rollout (R-01/R-05/R-07).

**Deliverables:** Production release (Android; web if in scope), runbooks,
final documentation update, Step 5 / launch report.

**Approval gate:** ⛔ User approves public release after staged-rollout
review. Post-launch: quarterly provider/pricing/licence re-verification
and risk-register review.

---

## Cross-step rules

- Documentation is updated in the same step as any decision change;
  [DECISION_LOG.md](DECISION_LOG.md) records confirmed vs proposed.
- No step silently expands scope; additions go through the next gate.
- Provider facts are re-verified at Step 3 start and quarterly thereafter;
  registry rate/lifecycle data carries dates and sources.
- Existing project files are preserved; nothing is deleted or overwritten
  without explicit approval.
