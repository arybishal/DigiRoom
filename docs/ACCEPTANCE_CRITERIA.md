# Acceptance Criteria — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 — Product Planning and Design Specification |

Related: [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) ·
[PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) ·
[USER_FLOWS.md](USER_FLOWS.md) ·
[TESTING_STRATEGY.md](TESTING_STRATEGY.md) ·
[DECISION_LOG.md](DECISION_LOG.md)

## 1. Rules for these criteria

- Criteria are **measurable**: each states what is checked, how, and the
  pass condition. "Works well" is never a criterion.
- **AC-** IDs are stable. A step is complete only when its criteria pass
  *and* the approval gate in [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)
  is granted. Step 2 additionally requires explicit user approval of Step 1
  (ADR-006).
- No benchmark results are invented in Step 1. Where a numeric quality
  target depends on provider behaviour not yet measured (fidelity, latency,
  cost accuracy), this document defines the **measurement method** and
  requires the target to be set from Step 3 test-set results and recorded
  in [DECISION_LOG.md](DECISION_LOG.md) before the combination is labelled
  production-ready.
- Provider facts referenced (expiry windows, limits, pricing) are as
  researched 2026-12-19 in [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md)
  and must be re-verified at Step 3 start.

## 2. Step 1 — Product Planning and Design Specification

| ID | Criterion | Pass condition |
|---|---|---|
| AC-S1-01 | Documentation set complete | All 27 documents listed in [README.md](README.md) exist in `docs/`, plus `STEP_1_COMPLETION_REPORT.md` at project root. |
| AC-S1-02 | No application code | Step 1 deliverables contain documentation and design artifacts only (mockup HTML is a design artifact); no Android/backend/web production source code. |
| AC-S1-03 | Internal consistency | Shared terminology (six task types, core entities) identical across docs; requirement/flow/decision IDs referenced consistently; no document contradicts a Confirmed decision (ADR-001…007). |
| AC-S1-04 | Internal links resolve | Automated link check over `docs/*.md` reports 0 broken relative links (including mockup link). |
| AC-S1-05 | Provider honesty | Every provider capability/pricing/limit claim traces to official-source research dated 2026-12-19; unverified items marked *requiring validation* and listed in [DECISION_LOG.md](DECISION_LOG.md) § 3. No invented endpoints, model names, or prices. |
| AC-S1-06 | Design artifacts | Mockup covers the 10 major screens (onboarding, home, model studio, product studio, try-on studio, provider manager, progress, result, gallery, settings) in the confirmed design direction; wireframes + screen specs in [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md). |
| AC-S1-07 | Roadmap + gates | Five steps each define objectives, features, dependencies, tasks, testing, acceptance criteria, risks, deliverables, and approval gate ([DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)). |
| AC-S1-08 | Completion report delivered; work stops | Report covers summary, files, decisions, provider findings, design summary, security, risks, unresolved questions, Step 2 readiness, next actions. No Step 2 work starts without explicit user approval. |

## 3. Step 2 — Android Application Foundation

Scope per [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) (app shell,
navigation, design system implementation, auth, libraries, backend
foundation as sequenced there).

| ID | Criterion | Pass condition |
|---|---|---|
| AC-S2-01 | App builds and runs | Release-variant build installs and launches on the agreed device matrix (Q-14) incl. one budget device; cold start to interactive Home ≤ target set in [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) measured on that budget device. |
| AC-S2-02 | Design system implemented | Components match [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) tokens (colour, type, spacing); visual comparison against mockup screens signed off; no placeholder/fake functionality visible. |
| AC-S2-03 | Auth + isolation | UF-01 account path works; automated tests prove user A cannot read/modify user B assets via API (FR-AUTH-01). |
| AC-S2-04 | Model/Product libraries | UF-03/UF-04 CRUD + upload validation + signed-URL access pass functional tests incl. failure paths (invalid image, interrupted upload, permission denied). |
| AC-S2-05 | Provider Manager (no generation yet) | UF-05 connect/test/enable/disable/remove works against at least one real provider test account; keys never returned readable, absent from logs/crash reports (verified by log inspection test). |
| AC-S2-06 | Accessibility baseline | NFR-UX-02 checks pass on implemented screens (target size, contrast, labels, text scaling) via automated + manual checklist. |
| AC-S2-07 | Test suite green | Unit/UI/API contract tests defined in [TESTING_STRATEGY.md](TESTING_STRATEGY.md) for Step 2 scope pass in CI. |

## 4. Step 3 — AI Engine and Virtual Try-On Integration

| ID | Criterion | Pass condition |
|---|---|---|
| AC-S3-01 | Provider research re-verified | [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) re-checked against official pages at Step 3 start; changes recorded in [DECISION_LOG.md](DECISION_LOG.md); registry updated. |
| AC-S3-02 | End-to-end try-on | UF-02 completes with the primary dedicated try-on provider (ADR-102) on a real BYOK test account: job lifecycle queued→generating→completed, result persisted to our storage, before/after + export work. |
| AC-S3-03 | Output persistence before expiry | For each integrated provider, result download/persist succeeds within the provider's verified expiry window (e.g. Replicate 1 hour, FASHN base64 60 min / CDN 3 days) in 100% of test jobs, including delayed-webhook simulation. |
| AC-S3-04 | Job reliability | 0 jobs stuck non-terminal beyond the timeout/escalation defined in [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) across the Step 3 test run (≥100 jobs across providers incl. failure injection: provider 429, 5xx, timeout, moderation block). |
| AC-S3-05 | No double-billing | Duplicate submission (double-tap, retry, reconnect) creates exactly 1 billed provider generation per user intent in tests (NFR-REL-03, NFR-COST-01). Auto-retry only under § 6.5 billing-safety rules of [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md). |
| AC-S3-06 | Error mapping | Each error category in [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) § 6.5 is reproduced or simulated and shows correct user copy + retry guidance (UF-06). |
| AC-S3-07 | Cost estimate + usage record | Fixed-credit provider: estimate equals actual credits charged in 100% of test jobs. Token-priced provider: estimate is labelled range/estimate and post-job usage record matches provider-reported usage where reported. |
| AC-S3-08 | Capability routing honesty | Studio offers only task/category combinations the selected model verifiably supports; non-commercial models excluded from commercial paths; Preview/Experimental labels visible (FR-TRY-02, FR-PROV-05). |
| AC-S3-09 | Fidelity gate | § 7 fidelity method executed for each provider/model/task combination proposed as production-ready; targets set from results and recorded; combinations failing target are labelled experimental or disabled, not marketed as ready. |
| AC-S3-10 | Per-credential throttling | Burst test beyond provider concurrency/rate limits queues without avoidable provider errors and without affecting a second user's jobs (NFR-REL-04). |

## 5. Step 4 — Advanced Studio and Web Platform

| ID | Criterion | Pass condition |
|---|---|---|
| AC-S4-01 | Web parity for core flows | UF-02, UF-03, UF-04, UF-05, UF-08 complete on web against the same backend/account data as Android (create on one client, visible on the other). |
| AC-S4-02 | Advanced studio features | Features scoped in Step 4 roadmap (e.g. projects bulk operations, additional task types/providers) pass their flow tests incl. failure paths. |
| AC-S4-03 | Design consistency | Web implements same design tokens; visual sign-off against [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md). |
| AC-S4-04 | API compatibility | No breaking API change for the shipped Android version during web rollout (contract tests, versioning per [API_SPECIFICATION.md](API_SPECIFICATION.md)). |

## 6. Step 5 — Production Hardening and Release

| ID | Criterion | Pass condition |
|---|---|---|
| AC-S5-01 | Security review | Credential handling, auth, authorization, upload validation, rate limiting reviewed against [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md); no critical/high findings open; keys absent from logs/analytics/crash reports in production-config test. |
| AC-S5-02 | Privacy/legal readiness | Terms, privacy policy, consent/age flow, per-provider privacy copy, deletion/export (UF-12) verified end-to-end incl. actual deletion of assets + credentials; legal review complete (Q-10). |
| AC-S5-03 | Reliability/load | Load test at agreed concurrency (set in Step 5 plan) with job terminal-state guarantee (AC-S3-04 method) and backup/restore drill passed ([SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md)). |
| AC-S5-04 | Store/release compliance | App-store policies for AI-generated people imagery, data-safety declarations, and provider licence constraints (incl. non-commercial model exclusion) verified; release checklist complete. |
| AC-S5-05 | Observability | Job/provider error dashboards and alerts operational without logging credentials or private image URLs. |

## 7. Product-level quality criteria and fidelity test-set method

These apply whenever a provider/model/task combination is considered for
production labelling, and at Step 5 release.

### 7.1 Test set construction

- **Consented imagery only:** adult model photos and garment/product photos
  with documented rights/consent for testing. No scraped celebrity/public
  figures. Stored as test assets with the same privacy handling as user
  assets.
- **Coverage matrix:** model variations (gender presentation, skin tone,
  body type, pose: full/half/portrait), garment categories (tops, bottoms,
  one-pieces/dresses, outerwear, shoes, bags, accessories/jewelry where
  claimed), garment challenges (logo/text, stripes/checks/pattern, solid
  colour accuracy, texture/knit/denim, sheer/fitted where policy allows),
  product photo types (flat-lay, on-model, front/back/side).
- **Size:** minimum cell counts per category defined in
  [TESTING_STRATEGY.md](TESTING_STRATEGY.md) before Step 3 evaluation;
  the set is versioned so provider/model changes are re-measured on the
  same inputs.
- **Fixed protocol:** same inputs, parameters, and instructions per
  combination; seeds recorded where supported; every output retained for
  scoring, including failures (moderation blocks and pose errors count as
  outcomes, not exclusions).

### 7.2 Scoring rubric (human rating, blinded where feasible)

Each result scored 1–5 (1 = fail, 5 = excellent) by ≥2 independent raters,
disagreements reconciled; inter-rater agreement reported:

| Dimension | What is judged |
|---|---|
| Identity preservation | Same person recognisable; face, hair, skin tone unchanged |
| Garment design preservation | Cut, details, closures, proportions of the item |
| Colour fidelity | Garment colour vs reference under comparable light |
| Pattern/logo/text fidelity | Pattern alignment, logo shape/legibility, no invented branding |
| Fit and drape realism | Garment sits on body naturally; no floating/clipping |
| Body proportions/anatomy | Hands, limbs, neck, posture plausible |
| Photographic quality | Lighting/shadow consistency, sharpness, artifacts |
| Background/scene integrity | Unintended changes outside the garment region |

Plus binary outcomes: job success/failure category, moderation block,
output resolution actually delivered, latency, actual cost/usage.

### 7.3 Pass/target rule

- Step 1 sets **no invented numeric fidelity target**. In Step 3, baseline
  results are measured first; the product owner then sets minimum mean
  scores / failure-rate ceilings per dimension for "production-ready"
  labelling, recorded as an ADR in [DECISION_LOG.md](DECISION_LOG.md).
- Until a combination meets its recorded target, it is labelled
  Preview/Experimental in-product or disabled for that task/category
  (AC-S3-09). Marketing/product copy must not claim preservation beyond
  measured results.
- Re-run the test set when a provider changes model version/lifecycle,
  pricing basis, or policy behaviour (UF-14), and before Step 5 release.

### 7.4 Other product-level criteria

| ID | Criterion | Pass condition |
|---|---|---|
| AC-P-01 | First-generation success | In moderated usability test (n defined in [TESTING_STRATEGY.md](TESTING_STRATEGY.md)), ≥ target % of new users complete UF-01 without assistance; target set before test, results recorded. |
| AC-P-02 | Billing trust | 0 confirmed cases of credits spent without explicit user generation/retry action in test + beta logs (NFR-COST-01). |
| AC-P-03 | Privacy trust | Deletion/export verification (AC-S5-02) passes; 0 credential exposures in logs/crash reports across audits. |
| AC-P-04 | Performance on budget device | Home/library/gallery interactions and generation monitoring meet [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) budgets on the agreed budget device; no UI freeze > threshold defined there during upload/generation. |
