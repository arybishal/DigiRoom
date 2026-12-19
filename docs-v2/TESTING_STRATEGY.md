# Testing Strategy — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · **Version:** 2.0 · **Status:** Step 1 (Blueprint V2) — documentation only
**Related:** [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) · [TRACEABILITY_MATRIX.md](TRACEABILITY_MATRIX.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)

> **CONFIRMED** principles: no live credentials in CI; no fake AI results or fabricated metrics anywhere, including tests presented as evidence; a publishing job is only "published" with a confirmed external ID. **PROPOSED** tooling choices are marked and finalised at each step gate.

---

## 1. Test pyramid by layer

| Layer | Scope | Runs | Gate |
|---|---|---|---|
| Unit | Rules engine, cost estimation, timezone/scheduling maths, capability matrix, validation, state machines | Every commit | Must pass to merge |
| Integration (API/DB) | FastAPI endpoints, migrations, workspace/brand isolation, vault encryption, job lifecycle, publishing engine | Every commit (ephemeral Postgres/Redis) | Must pass to merge |
| Connector contract | Each AI/social/WordPress adapter against recorded fixtures + schema assertions | Every commit; fixture refresh scheduled | Must pass; drift = failing test, not silent break |
| Client UI | Android Compose UI tests, web component/E2E (PROPOSED: Playwright) | PR + nightly | Smoke must pass; full nightly |
| E2E journeys | Register → brand → create → approve → schedule → publish (sandbox) → analytics | Nightly + release candidate | Release gate |
| Security | AuthZ matrix, cross-tenant access, upload abuse, token leakage scans, dependency audit | PR (fast) + scheduled deep | Release gate |
| Load/performance | API latency, queue throughput, scheduler burst, image pipeline, budget Android device | Step 5 + before major releases | Release gate |
| Fidelity/quality | Fashion try-on + image/content quality rubric on consented set | Step 3, then per provider/model change | Recorded results; no marketing claim without data |
| Accessibility | TalkBack/VoiceOver paths, contrast, touch targets, dynamic type, keyboard (web) | Per release | Release gate |

## 2. Documentation tests (Step 1)

- All 15 modules + shared features appear in requirements, architecture, database, API, security, roadmap — checked via [TRACEABILITY_MATRIX.md](TRACEABILITY_MATRIX.md).
- Internal markdown links resolve; no conflicting duplicate requirements; CONFIRMED vs PROPOSED labelled; unverified platform claims marked UNVERIFIED with a validation owner/step.

## 3. Unit testing focus areas

- **Writing Rules Engine:** inheritance order (global → workspace → brand → content-type → platform → language → campaign), priority, conflict detection (contradictions surfaced, never silently merged), compilation determinism, version pinning per generation.
- **Publishing/scheduling:** UTC storage + IANA timezone conversion incl. DST edges, idempotency keys, duplicate prevention, retry/backoff ceilings, quota accounting (e.g. Instagram 100/24h, Threads 250/24h, Facebook Reels 30/24h per research — queried, not hardcoded, where endpoints exist).
- **Cost/usage:** estimate vs actual labelling; X pay-per-post (URL posts cost materially more), FASHN credits, token-priced Gemini/OpenAI ranges; budget-cap enforcement.
- **Capability matrix:** UI actions derived from matrix; unsupported platform/action combinations are absent.
- **Validation:** media type/size/aspect per platform, category→task routing (garment try-on vs object editing), consent gates.

## 4. Integration testing

- Real PostgreSQL + Redis in CI (containers); migrations up/down; seed data per workspace/brand.
- **Tenant isolation suite:** every endpoint tested cross-workspace and cross-brand (read, write, media signed-URL, job, credential, publishing) — expect 404/403, never data.
- Vault: ciphertext at rest, no plaintext in DB/logs/responses, rotation, per-user/workspace isolation, deletion hard-deletes.
- Job engine: crash/restart resume without double-submit or double-charge (provider job ID persisted before polling), timeout, cancellation semantics per provider, result ingestion before provider expiry (Replicate ~1h, FASHN CDN ~3 days).
- Scheduler: missed-fire recovery, clock skew, approval expiry, automatic-publishing policy enforcement.

## 5. Connector contract testing (no live credentials in CI)

- Adapters (FASHN, Gemini, OpenAI, Replicate; WordPress; Instagram, Facebook, Threads, LinkedIn, Pinterest, TikTok, YouTube, X; Search Console) tested against **recorded request/response fixtures** captured from official docs/sandbox accounts, with secrets scrubbed.
- Fixtures versioned with capture date + source; a scheduled "fixture freshness" review re-checks official docs for drift (endpoints, quotas, pricing, review rules).
- Error mapping tests: auth failure, rate limit, quota exhausted, moderation rejection, invalid media, provider 5xx — each maps to a stable internal error code + user-safe message.
- Live smoke tests run **manually** with the operator's own BYOK/test accounts before releases; results recorded in the step report. CI never holds real keys/tokens.

## 6. Publishing sandbox strategy per platform

| Platform | Safe test mode | Notes |
|---|---|---|
| WordPress | Disposable self-hosted test sites (staging), draft/`future` status | Full CRUD safe; test Application Password revocation, SEO-meta detection |
| Instagram | Own/role accounts under Standard Access; media containers expire 24h | No customer accounts until App Review + Business Verification |
| Facebook | Own test Page; unpublished/scheduled posts, Reels DRAFT state | Same Meta review gate |
| Threads | Invited Threads Testers | Tester-only until App Review |
| LinkedIn | Personal profile posting; Page posting only after partner access | Analytics limited until Community Management access |
| Pinterest | **Trial access sandbox** — Pins/boards visible only to creator | Ideal CI-adjacent manual tests; respect trial daily caps |
| TikTok | **Draft upload** (`video.upload` → creator inbox); unaudited Direct Post = private-only | Never test public posting pre-audit; required-UX rules (privacy selector no default, disclosures) tested as UI requirements |
| YouTube | Own channel, private/unlisted uploads, `publishAt` scheduling | Quota is per-project (100 uploads/day default) — tests must budget quota |
| X | Own account with credits; delete test posts | Every test post costs money (URL posts ~13×) — minimise, no URL in routine tests |
| Search Console | Own verified property | Read-only; test property-not-owned errors |

Publishing tests assert: attempt history written, external ID recorded, duplicate-submit does not double-post, failure leaves a recoverable state with a clear retry path, approval mode blocks publish until approved, automatic mode only fires within configured policy.

## 7. AI quality / fidelity testing

- Consented, licensed test set: model + garment pairs across categories, skin tones, body types, patterns/logos/textures; content prompts across brands/languages; image prompts across aspect ratios.
- Rubric (1–5, ≥2 raters): identity preservation, garment colour/shape/pattern/logo, anatomy, fit, background, resolution; content: rule compliance, brand voice, factuality flags, SEO structure.
- Results recorded per provider/model/version in the step report; numeric targets set from Step 3 baselines (no invented targets in Step 1). Provider/model changes re-run the set before becoming defaults.
- Moderation behaviour probed for fashion categories (swimwear/lingerie) and recorded as capability data, not worked around.

## 8. Security testing

- AuthZ matrix per role × module × action; brand-level permission checks; approval authority checks.
- Token/key handling: log/response scanning for secrets, signed-URL expiry/tamper, OAuth state/PKCE, webhook signature verification, Application Password least-privilege (dedicated WP user) guidance verified.
- Upload abuse: oversized, wrong-type, polyglot, EXIF payloads, decompression bombs; malware-scan hook where deployed.
- Rate limiting, credential-stuffing resistance, session rotation/revocation, account-deletion completeness (assets, credentials, tokens, scheduled jobs cancelled).
- Dependency + container vulnerability scanning in CI; licence scan (see [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md)).

## 9. Performance & load

- Budgets (PROPOSED, set at Step 2/5 gates): API p95, job-submit latency, scheduler burst (many brands posting on the hour), media pipeline throughput, Android cold start + scroll on a budget device profile, web LCP on dashboard/calendar.
- Queue backpressure: per-credential provider concurrency (e.g. FASHN 6/org), per-platform publishing quotas, fair scheduling across workspaces.
- Soak: long-running generation/publishing queues, worker restart mid-job, Redis/Postgres failover behaviour documented honestly.

## 10. Accessibility & UX verification

- Android: TalkBack labels/order, 48dp targets, contrast (faint text never essential), dynamic type, reduced motion.
- Web: keyboard navigation, focus visibility, ARIA on calendar drag-and-drop with a non-drag alternative, compare-slider alternative control.
- Visual QA: screenshot review of every critical screen per release (overflow, cropping, typography) — compilation is not visual QA.

## 11. Release gates

A step/release ships only when: unit+integration+contract green; isolation suite green; E2E journeys green in sandbox modes; security fast-suite green with no criticals; accessibility smoke passed; step acceptance criteria ([ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md)) evidenced in the step report, including honest lists of what was **not** tested live and why (missing keys, pending platform review).
