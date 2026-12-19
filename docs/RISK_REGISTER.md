# Risk Register

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only)
- **Related:** [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md)

Scoring: Likelihood (L) and Impact (I) as Low/Medium/High at Step 1,
before mitigation. **Owner-step** = roadmap step accountable for the
mitigation. Provider facts are from
[AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) (official sources,
2026-12-19). This register is reviewed at every step gate.

---

## 1. Provider and model risks

| ID | Risk | L | I | Mitigation | Owner-step |
|---|---|---|---|---|---|
| R-01 | FASHN `tryon-max` is **Preview**: output/behaviour/pricing may change; no stability guarantee | High | High | Capability registry lifecycle flags; contract + fidelity tests; `tryon-v1.6` (Stable) fallback for garment-only; re-verify lifecycle at Step 3 and quarterly; user-facing "Preview model" label | 3 |
| R-02 | FASHN vendor-recommended Agent API is **Experimental**: schema/parameter changes, partial-success semantics, base64 still CDN-stored 3 days | High | Medium | Single-task endpoints as launch default; Agent only behind recorded decision + adapter isolation; endpoint-specific privacy copy | 3 |
| R-03 | FASHN `tryon-v1.6` is Stable but **legacy** (no new features) and caps processing at 864×1296; eventual deprecation unknown | Medium | Medium | Position as fast/cheap tier with detail-cap disclosure; monitor lifecycle page; migration path to tryon-max | 3 |
| R-04 | Gemini/OpenAI are **general editors, not dedicated try-on**: identity/garment/logo drift, invented detail | High | High | Label experimental try-on; routing defaults to FASHN for try-on; fidelity scorecards before any quality claim; before/after compare UX | 3 |
| R-05 | Model **deprecations** strand integrations (`gemini-2.5-flash-image` → 2027-03-15; `gpt-image-2` → 2027-02-10; Cloud VTO → 2027-03-15) | High | Medium | Registry deprecation dates + automatic default removal; configurable model IDs; never design on deprecated models; quarterly re-verification | 3–5 |
| R-06 | Replicate **community-model fragility**: versions disabled, schema drift, cold starts, no concurrency guarantee | Medium | Medium | Pinned versions; contract fixtures; async jobs + deadlines; per-model vetting; disable switch | 3 |
| R-07 | Provider **pricing/limit changes** invalidate estimates and UX copy (Gemini 30-day notice; FASHN credit terms; OpenAI token rates) | Medium | Medium | Dated rate tables in registry; estimate confidence labels; stale-rate warnings; re-verify at Step 3 + quarterly | 3–5 |
| R-08 | **Rate/concurrency limits** throttle BYOK users unexpectedly (FASHN 6 concurrent/org; Gemini spend-based Tier 1 $10/10 min; OpenAI unpublished IPM; Replicate low-credit throttling) | High | Medium | Per-credential queues/backoff; mapped 429 UX with provider deep links; onboarding guidance on tiers/billing | 3 |
| R-09 | Output **expiry before download** (Replicate 1 h; FASHN base64 60 min; CDN 3 days) loses paid results | Medium | High | Immediate download in urgent worker path; expiry-aware retries; alerting on download failures | 3 |
| R-10 | Google Cloud `virtual-try-on-001` temptation: dedicated but OAuth/project auth + deprecation window | Low | Medium | Recorded non-adoption for BYOK v1; revisit only as enterprise provider type with successor clarity | 1 (decided) |

## 2. Licence and legal risks

| ID | Risk | L | I | Mitigation | Owner-step |
|---|---|---|---|---|---|
| R-11 | `prunaai/p-image-try-on` licence **unverified** — commercial use may be prohibited | Medium | High | **Blocking**: disabled for commercial paths until written confirmation; registry licence status enforced in routing | 3 |
| R-12 | IDM-VTON **non-commercial (CC BY-NC-SA 4.0)** accidentally enabled commercially | Low | High | Hard exclusion in registry + docs; contract test asserts non-commercial models never route commercially | 3 |
| R-13 | Output-rights overpromise: provider terms + input rights limit what users may do with results | Medium | Medium | Terms drafted to provider grants; no ownership guarantees beyond terms; legal review | 5 |
| R-14 | Garment logo/trademark IP complaints | Medium | Medium | User rights attestation; takedown channel; repeat-infringer policy | 5 |
| R-15 | Dependency/model licence drift (transitive copyleft, codec patents incl. HEIC) | Medium | Medium | Allowlist, lockfiles, generated inventory, CI licence checks (dependency doc) | 2–5 |
| R-16 | Regional law (privacy, consumer, AI disclosure, age) across launch markets; EEA Gemini paid-terms rule | Medium | High | Adults-only posture; GDPR-style rights by design; legal review before launch; region gating if needed | 5 |

## 3. Privacy and safety risks

| ID | Risk | L | I | Mitigation | Owner-step |
|---|---|---|---|---|---|
| R-17 | **Non-consensual imagery** abuse: third-party photos, sexualised edits, impersonation | Medium | High | Consent attestation, adults-only, content rules, provider moderation as defence-in-depth, report/enforcement workflow, audit records | 2–5 |
| R-18 | Minors in model photos (upload or generation) | Low | High | 18+ attestation, screening, block + enforcement, CSAM duties per legal advice | 2–5 |
| R-19 | Human photos sent to **Gemini unpaid quota** (training + human review) | Medium | High | Paid-tier warning/gating at credential setup; never route human photos unpaid; notice recorded | 3 |
| R-20 | Provider retention surprises: FASHN request records not auto-deleted; OpenAI 30-day abuse logs; Replicate training stance unverified | High | Medium | Per-provider pre-use privacy notice (§7 security doc); signed-URL/base64 transport choices; no false no-training promises | 3 |
| R-21 | **Credential theft** → attacker spends user provider balances | Low | High | Envelope encryption, KMS-held master key, keys never on client/logs, redaction tests, rotation/incident playbook | 2–3 |
| R-22 | Cross-user asset access (IDOR, signed-URL leakage) | Low | High | Ownership checks everywhere, private buckets, short-lived scoped URLs, IDOR test suite | 2 |
| R-23 | Upload attacks (malicious files, decompression bombs, SSRF) | Medium | Medium | Sandboxed decode, sniffing, ceilings, no arbitrary URL fetch, webhook validation | 2–3 |
| R-24 | Identity-QC face processing bias/privacy harm if shipped carelessly | Medium | Medium | Warning-only signals, transient embeddings, no identification/database, bias validation, explicit notice | 3–4 |
| R-25 | Moderation **false positives** block legitimate fashion (swimwear, lingerie, fitted, plus-size) | High | Medium | Step 3 moderation mapping with consented imagery; clear user guidance; provider choice; never evasion advice | 3 |

## 4. Product and quality risks

| ID | Risk | L | I | Mitigation | Owner-step |
|---|---|---|---|---|---|
| R-26 | Identity drift / garment distortion makes results unusable for commerce | High | High | Fidelity test set + rubric; provider/mode guidance; regeneration; honest labels; no quality guarantees in marketing | 3 |
| R-27 | Logo/text/pattern fidelity failures on branded garments | High | Medium | Garment-detail preprocessing (quality, chroma, crops); QC warning signals; test-set hard cases | 3 |
| R-28 | Cost-estimate inaccuracy (OpenAI tokens, Replicate compute) erodes trust / surprises spend | High | Medium | Range-only estimates where appropriate; actuals recorded; expensive-config confirmation; estimate-vs-actual monitoring | 3 |
| R-29 | Double-charging via retries/idempotency failures | Low | High | Idempotency keys; reconcile-before-retry; contract/integration tests for worker-crash paths | 3 |
| R-30 | Budget-device performance (OOM, jank, upload failure) excludes target users | Medium | High | Performance budgets + budget-device gates; compression, thumbnails, background uploads | 2 |
| R-31 | Scope creep: arbitrary-object "try-on", video, social features dilute core quality | Medium | Medium | Task-type boundaries in docs; step gates; wearable vs object-editing separation | 1–5 |
| R-32 | BYOK friction: users without provider accounts/credits cannot generate (FASHN no free API credits, $7.50 min) | High | Medium | Onboarding explains costs per provider; cheapest-path guidance; no fake free tier; future managed-credit option as separate decision | 2–3 |

## 5. Operational risks

| ID | Risk | L | I | Mitigation | Owner-step |
|---|---|---|---|---|---|
| R-33 | Provider outage/degradation with no fallback (BYOK spend consent prevents silent failover) | Medium | Medium | Clear status UX, queue-and-wait, user-chosen alternative provider; registry kill switches | 3–5 |
| R-34 | Webhook loss / polling gaps strand jobs in `unknown` | Medium | Medium | Polling reconciliation baseline; idempotent webhooks; unknown-state runbook | 3 |
| R-35 | Data loss (storage/DB) or failed restore; deletion not re-applied after restore | Low | High | Encrypted backups, restore rehearsals, deletion re-application procedure | 5 |
| R-36 | App-store policy rejection (AI imagery, user content, BYOK payments perception) | Medium | High | Early policy review, content rules + reporting in-app, accurate store listing, staged rollout | 5 |
| R-37 | Support burden from provider-side issues (billing, limits) we cannot fix | High | Low | Mapped errors + provider deep links; support playbooks distinguishing our vs provider faults | 3–5 |

## 6. Review cadence

- Re-score at each step gate; add risks from fidelity/moderation test
  results (Step 3) and penetration/load tests (Step 5).
- Any risk rated High/High after mitigation blocks the step gate until
  accepted in writing in [DECISION_LOG.md](DECISION_LOG.md) or mitigated.
- Provider lifecycle/pricing/licence re-verification (quarterly proposed)
  updates R-01…R-15 with dated evidence.
