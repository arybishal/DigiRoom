# Risk Register — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · **Version:** 2.0 · **Status:** Step 1 (Blueprint V2) — documentation only
**Related:** [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [AI_PROVIDER_RESEARCH.md](../docs/AI_PROVIDER_RESEARCH.md)

Likelihood/Impact: L/M/H. Owner phase = step that must mitigate or explicitly accept. Research basis: `../research/*.md` (official sources, 2026-12-19); unverified items stay labelled until tested.

---

## 1. Product & scope

| ID | Risk | L | I | Mitigation | Owner |
|---|---|---|---|---|---|
| R-01 | **Scope creep:** 15 modules + shared features becomes 25; nothing ships | H | H | Step gates; backlog scoring (value/complexity/dependency); optional features (email marketing, landing builder, video/voice, link-in-bio…) explicitly deferred; no dead buttons | 1–5 |
| R-02 | Blueprint asserts unverified platform/provider capability; build discovers it is false | M | H | UNVERIFIED labels + validation owner per claim; capability-matrix-driven UI; contract fixtures | 1,4 |
| R-03 | V1 prototype absorption: single-user schema/code resists workspace/brand tenancy | M | H | Audit before reuse; tenancy migration in Step 2; isolation suite as gate | 2 |
| R-04 | Android incomplete at expansion; restart-vs-continue churn | M | M | Decision recorded at Step 2 gate against V2 navigation; no parallel shells | 2 |
| R-24 | Naming/branding: DigitalRoom domain/trademark conflict discovered late | M | M | Verify domain + trademark search before public launch spend; name configurable in branding config | 1,5 |
| R-25 | Positioning blur: "does everything" reads as generic AI tool; fashion differentiator diluted | M | M | Fashion Studio kept first-class; module-level value props; onboarding by use-case | 3,5 |

## 2. Platform review & policy gates

| ID | Risk | L | I | Mitigation | Owner |
|---|---|---|---|---|---|
| R-05 | **Meta App Review / Business Verification** delays or rejects IG/FB/Threads customer publishing | H | H | Start in Step 2 (§7 roadmap); least-privilege scopes; screencasts; interim own-account mode | 2,4 |
| R-06 | **TikTok Direct Post audit** rejects (incl. "cross-platform copy tool" positioning) or scheduling conflicts with per-post consent UX | H | H | Draft-upload interim; required-UX built in; audit narrative as creator tool; flag scheduling design in application | 2,4 |
| R-07 | **LinkedIn partner access** for Page posting/analytics denied or slow | H | M | Personal-profile interim; apply early; analytics labelled unavailable until granted | 2,4 |
| R-08 | **Pinterest Standard access** review delay | M | M | Trial sandbox interim; demo video prepared Step 4 start | 4 |
| R-09 | **YouTube quota**: 100 uploads/day shared per project across all users; compliance audit for more | H | M | Quota budgeting/fair-use queue; audit application; per-user upload caps with honest UX | 4 |
| R-26 | Platform policy/API changes (quotas, pricing, deprecations) break connectors post-launch | H | M | Fixture-freshness reviews; capability registry versioning; graceful degradation per channel | 4,5 |
| R-27 | X pay-per-use cost: URL posts ~$0.20 vs $0.015 plain; runaway automation burns credits | M | M | Pre-publish cost display; URL warning; per-brand budget caps; automatic mode off by default | 4 |
| R-28 | WordPress SEO-plugin meta (Yoast/RankMath) not writable via core REST; users expect it | H | M | Never promise; detect registered fields; optional companion plugin; title/excerpt/slug baseline | 4 |
| R-29 | WordPress site variance: security plugins/hosts block REST or Application Passwords | M | M | Connection diagnostics with actionable errors; HTTPS required; dedicated least-privilege user guidance | 4 |

## 3. AI provider & quality

| ID | Risk | L | I | Mitigation | Owner |
|---|---|---|---|---|---|
| R-10 | FASHN lifecycle: stable model legacy, successor Preview, recommended API Experimental | H | H | Adapter isolates model choice; Step 3 fidelity/cost data decides default; no hard dependency on Experimental | 3 |
| R-11 | Identity/garment/logo drift — try-on output not usable for commerce | H | H | Fidelity test set + rubric; before/after compare; regeneration; honest claims only | 3 |
| R-12 | Gemini unpaid-tier content used for training/human review (human photos!) | M | H | Paid-project posture required/warned in BYOK UX; provider privacy table shown before connect | 3 |
| R-13 | Model licence breach (e.g. IDM-VTON non-commercial; p-image-try-on unverified) | M | H | Licence register; excluded/disabled-by-default; per-model vetting gate | 3 |
| R-14 | Token/compute pricing makes cost estimates wrong; user trust loss | H | M | Estimate labelling with basis/confidence; actuals reconciled from provider usage where exposed | 3 |
| R-15 | Provider moderation false positives on fashion categories | M | M | Probe + record behaviour; clear error UX; alternate-provider path | 3 |
| R-16 | Provider deprecation (e.g. dated Gemini/Cloud VTO shutdowns) strands defaults | M | M | Capability registry lifecycle fields; deprecation watch; migration path per model | 3,5 |
| R-30 | Writing-rules conflicts produce contradictory instructions / off-brand content at scale | M | H | Conflict detection surfaced to user; compile preview; version pinning; rule tests | 3 |
| R-31 | AI content factual/legal errors published under user brand (claims, prices, defamation) | M | H | Approval mode default for new channels; source preservation in Research; human-review prompts for sensitive categories | 4 |

## 4. Security, privacy & safety

| ID | Risk | L | I | Mitigation | Owner |
|---|---|---|---|---|---|
| R-17 | **Token/key compromise:** BYOK keys, OAuth tokens, WP Application Passwords (full user capabilities, no scopes/expiry) | M | H | Envelope-encrypted vault; never in clients/logs; rotation/revocation flows; dedicated WP user; audit log | 2,4 |
| R-18 | Cross-workspace/brand data leak (assets, credentials, scheduled posts) | L | H | Isolation suite as merge/release gate; signed-URL scoping; AuthZ matrix tests | 2 |
| R-19 | Non-consensual imagery abuse via Fashion Studio (real people's photos) | M | H | Consent attestation, adults-only posture, moderation, abuse reporting, account sanctions | 3 |
| R-20 | **Automatic publishing harm:** wrong brand/account, offensive AI content, spam bursts, account bans | M | H | Opt-in per channel; approval default; rate/quota caps; kill switch; attempt history; pre-publish checks | 4,5 |
| R-21 | Data retention/deletion gaps across providers (FASHN records not auto-deleted; OpenAI abuse logs; Replicate 1h removal; Meta deletion callbacks) | H | M | Per-provider retention table in privacy UX; deletion flows incl. scheduled-job cancellation; DPA review | 2,5 |
| R-22 | Upload abuse: malware/polyglot/oversized media into asset library or WP/social | M | M | Validation, EXIF strip, type/size/aspect gates, scan hook, quarantine bucket | 2 |
| R-32 | OAuth/token lifecycle bugs: expired refresh tokens silently break scheduling | H | M | Token health checks, reconnect prompts, publishing pre-flight, failure notifications | 4 |
| R-33 | Analytics misrepresentation: unavailable metrics shown as zero; estimated shown as verified | M | M | Verified/estimated/unavailable labelling enforced in API + UI | 5 |

## 5. Delivery & operations

| ID | Risk | L | I | Mitigation | Owner |
|---|---|---|---|---|---|
| R-23 | No live keys/accounts during development → integration proof deferred to user | H | M | Contract fixtures + sandbox modes; manual live-smoke checklist; honest step reports | 3,4 |
| R-34 | Scheduler/queue failure: missed, duplicated, or double-charged jobs | M | H | Idempotency, persisted provider IDs, duplicate prevention, recovery drills | 4 |
| R-35 | Cost of infrastructure (storage, egress, queues) outruns BYOK-only revenue | M | M | Monetisation decision at Step 2 gate; quotas; derivative/lifecycle policies | 2,5 |
| R-36 | Store/policy rejection (Android) over AI imagery, data safety, or automation claims | M | H | Data-safety accuracy; consent/age posture; no misleading claims; review notes prepared | 5 |
| R-37 | Key-person/continuity: single-operator project knowledge concentration | M | M | Docs-as-spec, step reports, runbooks, SBOM/lockfiles | 1–5 |

## 6. Risk review cadence

Register reviewed at every step gate: new risks added, likelihood/impact re-scored with evidence, accepted risks signed by the user in the step report. Review/audit risks (R-05…R-09) tracked as dated submissions, not vague intentions.
