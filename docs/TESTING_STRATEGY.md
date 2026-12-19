# Testing Strategy

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only)
- **Related:** [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md)

**Confirmed rules:** no fake AI results; no unsupported-capability
assumptions; measurable acceptance criteria; approval gate per step.
**Proposed** coverage targets and tooling categories below are finalised
in each step; no test results exist yet and none are claimed.

---

## 1. Principles

- Test the contract, not the vendor: provider behaviour is verified
  through adapter contract tests and a fidelity test set, never assumed
  from marketing claims.
- **No live provider keys in CI.** CI uses recorded fixtures and fake
  adapters. Live-provider smoke tests run manually/scheduled with
  dedicated test accounts and capped spend, outside the merge gate.
- Human imagery in tests is consented, adult, and licensed for testing;
  the fidelity set is governed like user data (access-controlled, never
  in public repos or crash reports).
- Every step has an exit gate (§8); failing gates block the next step,
  consistent with the roadmap approval model.

## 2. Unit tests

- Android: ViewModels/use cases (selection logic, validation, estimate
  display, error mapping to UI states), repositories with fakes,
  formatting (cost, dates), navigation state.
- Backend: task router validation matrix (task × provider × model ×
  category), capability-registry rules, cost estimation per pricing model
  (exact/near-exact/range), error taxonomy mapping, job state machine
  transitions, credential encryption/decryption round-trip and redaction
  helpers, image validation rules.
- Shared logic (if any) tested once, consumed by both clients later.

## 3. Integration tests

- API + database + object storage + queue in a test environment:
  auth/ownership enforcement on every resource, upload → derivative
  pipeline, job lifecycle with fake adapters (success, failure, timeout,
  partial success, cancellation, webhook + polling reconciliation),
  idempotent submission, per-credential concurrency queueing, deletion
  cascades, export/data-download flows.
- Worker recovery: kill worker mid-job; assert reconciliation without
  double provider submission.
- Migration tests: schema upgrades on representative data volumes;
  rollback/forward-fix procedure rehearsed (see
  [DATABASE_DESIGN.md](DATABASE_DESIGN.md)).

## 4. Provider adapter contract tests

For each adapter (FASHN, Gemini, OpenAI, Replicate, future):

- Recorded request/response fixtures from official documentation examples
  and from controlled live captures (sanitised: no keys, no personal
  images, no signed URLs). Fixtures are versioned with the adapter.
- Contract assertions: request shape per task type, auth header handling,
  status normalisation, webhook payload handling + idempotency, error
  mapping for every documented error class (auth, credit, rate/concurrency,
  moderation, input validation, 5xx), usage/cost extraction
  (`x-fashn-credits-used`, OpenAI `usage`, Gemini token usage, Replicate
  metrics), output download/expiry behaviour.
- Schema-drift detection: scheduled (non-CI) live smoke tests with test
  accounts detect vendor changes — especially Preview/Experimental
  surfaces (FASHN Try-On Max/Agent) and beta APIs (Replicate search).
  Drift opens a registry/adapter update task; it never auto-deploys.
- Replicate models: pinned version IDs in fixtures; a version bump is a
  deliberate change requiring licence/schema re-check.

## 5. Fidelity test set (try-on quality)

Purpose: measure identity/garment preservation empirically before any
quality claim, provider default, or marketing copy. Design (proposed):

- **Set composition:** consented adult models across gender presentation,
  skin tones, body types, ages (adult range), poses (full/half-body,
  portrait), and garment categories (tops, bottoms, one-pieces, dresses,
  jackets, shoes, hats, jewelry, bags), garment photo types (flat-lay,
  on-model, ghost mannequin), patterns/logos/text, colours (including
  hard cases: white-on-white, black-on-black, sheer, reflective).
  Product/object set mirrors Product Studio categories.
- **Rubric (human scoring, blinded where feasible):** identity
  preservation, garment design/pattern/logo fidelity, colour accuracy,
  fit/drape realism, body proportion/anatomy (hands, limbs), background/
  lighting coherence, overall fashion-photography quality. Each dimension
  scored on a defined scale with anchor examples; inter-rater agreement
  checked.
- **Automated signals (secondary):** face-similarity and garment-colour/
  region metrics as triage only, with bias/limitation notes — never as
  sole pass/fail (see [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md)).
- **Use:** per provider/model/task scorecards inform routing defaults,
  UX labels (dedicated vs experimental), resolution/mode guidance, and
  go/no-go for enabling a model. Re-run on model version/lifecycle
  changes and before Step 5 release. Results are internal evidence;
  public claims, if any, must match measured scope exactly.
- **Moderation behaviour tests:** legitimate fashion categories (swimwear,
  lingerie, fitted clothing, plus-size) with consented imagery to map
  false-positive rates per provider; results drive UX guidance, never
  evasion techniques.

## 6. UI / UX tests

- Compose UI tests for critical flows: onboarding, add/test provider,
  model/product upload, try-on configuration (valid/invalid combinations),
  generation progress states, result compare, gallery, settings, error
  and empty states.
- Screenshot/visual regression for design-system components and key
  screens (light/dark if supported), including large-font/accessibility
  scaling.
- Accessibility checks: TalkBack labels/order, touch targets, contrast,
  reduced-motion behaviour (see [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md)).
- Device matrix: budget floor device profile plus mid-range and flagship;
  small/large screens; foldable/tablet behaviour if in scope for the step.
- Manual exploratory passes per step on real devices, including
  interruption cases (call during upload, process death during
  generation, network loss mid-submit).

## 7. Security and load tests

Security:

- Ownership/IDOR tests on every resource endpoint; signed-URL expiry and
  scope tests; credential endpoints never return key material (response
  scanning in tests); log/crash-report redaction tests with canary secrets.
- Upload abuse: corrupt/polyglot files, decompression bombs, oversized
  payloads, content-type spoofing; SSRF probes on webhook/URL handling.
- Auth: brute-force throttling, token expiry/rotation/revocation,
  session invalidation on account deletion.
- Dependency vulnerability scanning in CI; periodic penetration test
  before public release (Step 5 gate); privacy-deletion verification
  (assets, derivatives, credentials, backups ageing procedure).

Load/performance:

- API load tests for upload initiation, job submission/status, gallery
  pagination at projected launch volumes (proposed volumes set in
  Step 2/5 planning).
- Worker queue saturation: many concurrent jobs across credentials;
  per-credential limits respected (e.g. FASHN 6/org) without starving
  other users; result-download urgency under load.
- Client performance gates on the budget-device profile (startup, scroll
  jank, memory) per [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md).

## 8. Acceptance gates per step

| Step | Testing gate (summary; full criteria in roadmap/acceptance docs) |
|---|---|
| 1 Planning & design | Documentation complete, internally consistent, links verified; mockup/wireframes reviewed; provider research sourced |
| 2 Android foundation | Unit/UI tests green; auth + asset flows integration-tested; budget-device performance pass; no provider keys on client (verified) |
| 3 AI engine & try-on | Adapter contract tests green; fidelity scorecards for launch models; cost-estimate accuracy checked; moderation mapping tested; live smoke with test accounts |
| 4 Advanced studio & web | Web parity tests on shared API; cross-client job/asset consistency; expanded fidelity set |
| 5 Hardening & release | Penetration test, load test, deletion/privacy verification, store-policy review, staged rollout with monitoring |

## 9. Test data and environments

- Environments: local, CI (fixtures/fakes), staging (fake adapters +
  optional test-account live smoke), production. Production user data is
  never copied to lower environments.
- Secrets: CI has no provider keys; staging live-smoke keys are dedicated
  test accounts with spend caps, stored in the secret manager, rotated
  on team changes.
- Fixture governance: sanitisation checklist before committing any
  recorded provider payload.

## 10. Open questions

- Coverage targets per layer (proposed: high coverage on router, job
  state machine, error mapping, credential handling; pragmatic elsewhere).
- Device lab vs emulator farm for the budget-device profile.
- Fidelity rubric scale anchors and rater pool (internal vs external).
- Push-notification delivery testing approach.
