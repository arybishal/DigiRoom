# Dependencies & Licences — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · **Version:** 2.0 · **Status:** Step 1 (Blueprint V2) — documentation only
**Related:** [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [AI_PROVIDER_RESEARCH.md](../docs/AI_PROVIDER_RESEARCH.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [RISK_REGISTER.md](RISK_REGISTER.md)

> **No version numbers are asserted in Step 1.** Versions are pinned and verified against official sources at implementation time (lockfiles committed). Licence types below are indicative categories to verify per package, not legal advice. **CONFIRMED** policy vs **PROPOSED** selections are labelled.

---

## 1. Licence policy (CONFIRMED)

1. **Allowlist:** permissive licences (MIT, Apache-2.0, BSD, ISC, PostgreSQL, PSF) by default. Weak-copyleft (LGPL/MPL/EPL) only with recorded review. Strong copyleft (GPL/AGPL) and source-available/non-commercial licences require explicit user approval with the obligation understood — default answer is no for shipped product code.
2. **Every dependency** is pinned in a lockfile, scanned for vulnerabilities + licence in CI, and listed in an SBOM generated per release.
3. **AI models and platform APIs are dependencies too** — model licence, training-data terms, output rights, and platform terms are registered in §5 before enablement. A model with an unverified or non-commercial licence is disabled by default.
4. Fonts/icons/assets must carry licences permitting commercial app + web embedding, recorded with source.
5. Transitive dependencies count: a permissive package pulling a copyleft transitive is treated as copyleft until resolved.

## 2. Android (Kotlin / Jetpack Compose) — PROPOSED categories

| Category | Purpose | Licence check |
|---|---|---|
| Jetpack Compose + Material 3, Navigation, Lifecycle/ViewModel | UI + UDF state | Apache-2.0 (AndroidX) |
| Kotlin + coroutines | Language/async | Apache-2.0 |
| Retrofit/OkHttp (or Ktor client) | API client | Apache-2.0 |
| kotlinx.serialization (or Moshi/Gson) | JSON | Apache-2.0 |
| Coil | Image loading/caching | Apache-2.0 |
| Room, DataStore | Local persistence/prefs | Apache-2.0 |
| WorkManager | Background uploads/sync | Apache-2.0 |
| CameraX + Photo Picker | Capture/import | Apache-2.0 |
| Hilt or Koin (Step 2 decision) | DI | Apache-2.0 / MIT |
| Inter font, Instrument Serif (accents) | Typography | OFL — verify embedding terms |
| Icon set (e.g. Lucide-style line icons) | Iconography | ISC/MIT — verify per set |

Google Play services / Firebase (FCM push, if adopted) carry proprietary terms — decision + data-processing review required before adoption; app must remain functional without push (polling fallback).

## 3. Backend (Python / FastAPI) — PROPOSED categories

| Category | Purpose | Licence check |
|---|---|---|
| FastAPI, Starlette, Pydantic, Uvicorn | API framework | MIT/BSD |
| SQLAlchemy + Alembic | ORM/migrations | MIT |
| PostgreSQL + driver (psycopg) | Database | PostgreSQL licence; driver LGPL — review |
| Redis + client; ARQ or Celery (Step 2 decision) | Queue/workers | Redis source-available terms — **review carefully**; client/worker MIT/BSD. Valkey (BSD) as alternative to evaluate |
| httpx | Provider/platform HTTP | BSD |
| Pillow | Image validation/derivatives | HPND-style permissive |
| cryptography / PyJWT | Vault encryption, tokens | Apache/BSD, MIT |
| boto3 (if S3) | Object storage | Apache-2.0 |
| pytest + fixtures tooling | Tests | MIT |

## 4. Web (Next.js / TypeScript) — PROPOSED categories

| Category | Purpose | Licence check |
|---|---|---|
| Next.js, React | Framework | MIT |
| TypeScript | Language | Apache-2.0 |
| Data-fetching/cache library | API state | MIT (verify) |
| Rich-text editor (content studio) | Editorial workflow | **Careful review** — several editors are GPL/commercial dual-licensed; choose MIT/Apache option or buy licence |
| Calendar/drag-and-drop, charts | Calendar/analytics UI | MIT (verify) |
| Playwright (tests) | E2E | Apache-2.0 |

## 5. AI model & provider licence register

From V1/V2 research (`../research/`, [AI_PROVIDER_RESEARCH.md](../docs/AI_PROVIDER_RESEARCH.md)); re-verify at Step 3 enablement:

| Provider / model | Status | Licence / terms position |
|---|---|---|
| FASHN try-on models (tryon-v1.6 stable-legacy; tryon-max Preview; Agent Experimental) | Primary try-on path | Commercial use per FASHN API terms; no-training without opt-in; request records not auto-deleted — disclose in privacy UX |
| Google Gemini image models | Editing/content | Paid-tier: content not used to improve products; unpaid: may be used + human-reviewed — product must warn/require paid project posture; SynthID watermark on outputs |
| OpenAI image models | Editing/content | API data not used for training by default; abuse logs ≤30 days; zero-retention only with prior approval — never promise it for BYOK keys |
| Replicate `cuuupid/idm-vton` | **Excluded** | CC BY-NC-SA 4.0 — non-commercial; must not ship in commercial paths |
| Replicate `prunaai/p-image-try-on` | **Disabled by default** | Licence UNVERIFIED — blocking until confirmed in writing from model page/terms |
| Other Replicate/hosted models | Per-model vetting | Each model: licence, output rights, training stance, retention recorded before enablement |
| Google Cloud `virtual-try-on-001` | Excluded as primary | Not BYOK-compatible (GCP IAM/OAuth); published deprecation/retirement dates |

Text/content models (blog/social/ad generation) follow the same register: provider terms, output ownership, training use, and retention recorded per model before it appears in the registry.

## 6. Platform integration terms register

| Integration | Terms gate |
|---|---|
| Instagram/Facebook/Threads (Meta) | App Review + Business Verification for customer accounts; platform policies on automated posting, data use/deletion callbacks |
| LinkedIn | Partner programme terms; Page/analytics access gated |
| Pinterest | Trial → Standard access; demo-video review |
| TikTok | App review + Direct Post audit; content-sharing UX requirements are contractual, not optional |
| YouTube | API Services Terms + quota/compliance audits; branding requirements |
| X | Pay-per-use credits; automation rules; per-post pricing incl. URL surcharge |
| WordPress (self-hosted) | GPL ecosystem — connecting via REST/Application Passwords imposes no licence on DigitalRoom; any companion plugin we ship must be GPL-compatible |
| Search Console | Google API terms; property-owner authorisation only |

## 7. Supply-chain rules

- Lockfiles committed for Android (Gradle), backend (pinned requirements/uv lock — PROPOSED), web (package-lock). No floating versions in release builds.
- CI: vulnerability + licence scan on every PR; critical vulnerabilities block release; SBOM archived per release.
- Updates: scheduled dependency review per step; major upgrades get their own change with tests, never silent auto-merge into release branches.
- Secrets scanning in CI; no credentials in repos, fixtures scrubbed (see [TESTING_STRATEGY.md](TESTING_STRATEGY.md) §5).
- Build provenance: release artifacts (APK/AAB, web build, backend image) recorded with commit + lockfile hashes in the step report.
