# Dependencies and Licences

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only)
- **Related:** [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md) · [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [RISK_REGISTER.md](RISK_REGISTER.md)

**Rules (confirmed):** do not invent dependencies or versions. This
document lists **proposed dependency categories** and licence types only.
Every concrete library, version, and licence is pinned and verified from
its official source at implementation time (Step 2+), recorded in the
project's lockfiles and a generated licence inventory, and reviewed
before release. AI model licences are tracked separately in §5 — they
are as binding as software licences.

---

## 1. Dependency policy (proposed)

- Prefer first-party/platform libraries (AndroidX/Jetpack, Python standard
  library where sufficient, framework-native features) over third-party
  additions; each new dependency needs a stated purpose and an owner.
- Pin exact versions via lockfiles (Gradle version catalog + lockfile,
  Python lockfile, npm/pnpm lockfile for web). No floating "latest" in
  builds. Updates are deliberate PRs with changelog review, automated
  tests, and vulnerability-scan checks.
- Licence allowlist for shipped code (proposed): Apache-2.0, MIT, BSD
  (2/3-clause), MPL-2.0 (file-level copyleft, review usage), and
  platform SDK terms. Copyleft licences (GPL/AGPL) and
  source-available/non-commercial licences require explicit legal review
  and are excluded by default from distributed clients.
- Every dependency (including transitive) appears in a generated licence
  inventory shipped with release artefacts (Android: in-app open-source
  licences screen; backend/web: inventory file). Attribution notices are
  preserved as licences require.
- Supply-chain hygiene: official repositories only, checksum/signature
  verification where the ecosystem supports it, vulnerability scanning in
  CI, and a removal plan for abandoned dependencies.
- Fonts, icons, and stock assets are dependencies too: licence verified
  before inclusion, recorded in the inventory.

## 2. Android (Kotlin + Jetpack Compose) — proposed categories

| Category | Purpose | Typical licence type* |
|---|---|---|
| Android SDK / AndroidX / Jetpack Compose | Platform UI and lifecycle | Apache-2.0 (SDK terms apply) |
| Kotlin stdlib + coroutines | Language/async | Apache-2.0 |
| Navigation, ViewModel, Room (local cache), WorkManager (background upload) | App architecture | Apache-2.0 |
| Image loading/caching library | Thumbnails/previews, bounded caches | Apache-2.0 / MIT |
| HTTP client + JSON serialisation | Backend API only (never provider APIs from client) | Apache-2.0 |
| Camera capture (CameraX-class) | Model/product capture | Apache-2.0 |
| Dependency injection | Modular wiring | Apache-2.0 / MIT |
| Testing: unit, Compose UI, screenshot, mocking/fakes | § testing strategy | Apache-2.0 / MIT |
| Crash reporting / analytics (optional, privacy-reviewed) | Stability metrics without content/keys | Vendor terms — review data collection |

\* Licence types are indicative of the ecosystem, **not** verified for any
specific library/version. Verify at adoption.

Explicit non-dependencies: no provider SDKs on the client (all provider
calls are backend-mediated; no official Kotlin SDKs were evidenced for
Gemini/OpenAI in research, and keys must never reach the client anyway).

## 3. Backend (Python + FastAPI) — proposed categories

| Category | Purpose | Typical licence type* |
|---|---|---|
| FastAPI + ASGI server | REST API + OpenAPI | MIT / BSD |
| Validation/serialisation (framework-native) | Request/response schemas | MIT |
| ORM + migrations | PostgreSQL access, schema evolution | MIT |
| PostgreSQL driver | Database connectivity | LGPL/BSD-class — verify exact driver licence |
| Redis client + task queue/worker framework | Job queue, polling, webhooks processing | MIT / BSD |
| Object-storage SDK (S3-compatible) | Private asset storage, signed URLs | Apache-2.0 |
| HTTP client | Provider adapter calls | BSD / Apache-2.0 |
| Image processing library | Decode/validate/transcode/thumbnails | HPND/BSD-class — verify; codec licences reviewed separately |
| Cryptography library | Envelope encryption of credentials | Apache-2.0 / BSD |
| Auth/token libraries | Session tokens, password hashing | MIT / Apache-2.0 |
| Observability (logging/metrics/tracing) | Monitoring without secrets/content | Apache-2.0 / MIT |
| Testing: unit/integration/contract, fixture recording | Testing strategy | MIT / Apache-2.0 |

Codec/format note: image codecs (JPEG/PNG/WebP/HEIC) carry their own
patent/licence considerations depending on implementation; HEIC/HEIF
decode in particular must be licence-reviewed before server-side support
is promised.

## 4. Web (future Next.js + TypeScript) — proposed categories

| Category | Purpose | Typical licence type* |
|---|---|---|
| Next.js + React | Web client on shared APIs | MIT |
| TypeScript | Type safety | Apache-2.0 |
| Data-fetching/cache, forms, validation | API consumption | MIT |
| Image handling (framework-native optimisation) | Previews/thumbnails | MIT (underlying libs vary) |
| Testing: unit/component/e2e | Parity with Android flows | MIT / Apache-2.0 |

The web client shares backend APIs, auth, and design tokens; it introduces
no new provider integrations.

## 5. AI model and provider licence register

Source: [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) (official
sources, 2026-12-19). Status must be re-verified at Step 3 and on any
model/version change.

| Provider / model | Commercial use | Status | Action |
|---|---|---|---|
| FASHN API (`tryon-max`, `tryon-v1.6`, others) | Commercial use licence included with API credits | Verified (pricing page) | Record terms version at integration; monitor lifecycle (Preview/Experimental) |
| Google Gemini API image models | Paid API use under Gemini API terms; SynthID watermark on outputs | Verified (terms/pricing) | Disclose watermark; 18+ posture; unpaid-tier restrictions honoured |
| Google Cloud `virtual-try-on-001` | Cloud terms; deprecation 2026-09-14, retirement 2027-03-15 | Verified existence/deprecation; detailed terms unverified | Not adopted for BYOK v1 |
| OpenAI GPT Image models | API use under OpenAI terms/usage policies | Verified (policies) | Consent/likeness rules enforced in product |
| Replicate platform | Per-model Third-Party Terms; AUP prohibits licence violations | Verified (terms/AUP) | Vet every model individually |
| `prunaai/p-image-try-on` | **Unverified** | **Blocking** | Confirm licence/commercial terms in writing before enabling commercial paths |
| `cuuupid/idm-vton` (IDM-VTON) | **Non-commercial only — CC BY-NC-SA 4.0** (code + checkpoints) | Verified exclusion | **Excluded from commercial paths**; separate licence required for any commercial use; not offered in product |
| `zsxkib/dream-o` | Apache-2.0 original project; FLUX.1-dev backbone licence unverified for commercial outputs | Unverified | Not adopted without full licence review |

Additional register rules:

- Output rights: what users may do with generated images depends on
  provider terms plus rights in input photos/garments; product terms must
  not promise more than providers grant. Legal review in Step 5.
- Trademarks/logos in garment photos remain their owners' property;
  generation does not transfer rights.
- Any model whose licence status is `unverified_blocking` is disabled in
  the capability registry for commercial routing until cleared.

## 6. Content and asset licences

- Test-set imagery: consented/licensed for internal evaluation; licences
  recorded with the set; never redistributed in the app.
- In-app illustrations/icons/fonts: licence-verified, inventoried,
  attributed where required.
- User content: users retain their rights; platform licence limited to
  operating the service (storage, processing, provider submission at
  user direction) — drafted with legal review.

## 7. Verification workflow (each step)

1. New dependency/model proposed → purpose, alternatives, licence check
   from official source, security posture, maintenance health.
2. Pin version in lockfile; generate/update licence inventory; CI
   vulnerability + licence-policy checks pass.
3. Release checklist confirms inventory shipped (Android licences screen,
   backend/web inventory) and model register current.
4. Quarterly (proposed) dependency/model licence re-verification,
   aligned with provider pricing/lifecycle re-checks.

## 8. Open questions

- Final allowlist and copyleft policy with legal review.
- HEIC/HEIF codec licensing path (client vs server decode).
- Crash/analytics vendor data terms vs privacy posture.
- Whether any Replicate model beyond p-image-try-on is worth vetting for
  launch.
