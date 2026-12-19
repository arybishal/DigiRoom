# Android Architecture — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Phase | Step 1 — documentation only; no production code |
| Platform | Native Android, Kotlin, Jetpack Compose (CONFIRMED) |
| Architecture | Clean Architecture + MVVM, unidirectional data flow (CONFIRMED) |

Related: [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) · [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)

---

## 1. Principles

1. **The backend is the source of truth.** The app caches for speed/offline reading,
   but ownership, capability, cost, and job-state decisions are server-side.
2. **The app never holds provider API keys** beyond the entry field's lifetime, and
   never calls providers directly. Keys go once over TLS to our API and are then
   unrecoverable from any client (BYOK vault:
   [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) §6).
3. **Budget and mid-range devices first.** Heavy AI runs server-side; the app must
   stay smooth on low-RAM devices, slow networks, and metered data.
4. **Generation never blocks the UI.** Jobs are asynchronous; progress survives
   navigation, rotation, process death, and app restart.
5. **No fake functionality.** Every control maps to a real API capability; provider
   capabilities drive which options are shown (capability registry via API).

## 2. Module structure (PROPOSED Gradle modules)

```
app/                      composition root, navigation host, DI graph assembly
core/
  designsystem/           tokens, theme, shared Compose components
  ui/                     common UI state helpers, error/empty/loading patterns
  network/                API client, auth interceptor, error mapping, DTOs
  data/                   repositories, local DB (Room), cache policy
  domain/                 entities, use cases, repository interfaces (pure Kotlin)
  common/                 result types, dispatchers, logging facade
feature/
  onboarding/             splash, onboarding, auth screens
  home/                   dashboard
  models/                 Model Studio
  products/               Product Studio
  tryon/                  Try-On Studio + generation progress + result
  providers/              AI Provider Manager (BYOK)
  gallery/                gallery, projects, compare
  settings/               settings, preferences, privacy, account
```

Rules:

- `feature/*` depends on `core/domain` + `core/designsystem`/`core/ui`; features do
  not depend on each other (cross-feature navigation goes through `app` routes).
- `core/domain` has no Android, network, or DB dependencies (pure Kotlin, unit-test
  friendly). `core/data` implements domain repository interfaces.
- DTOs (network) and entities (domain) and UI models are separate types with
  explicit mappers; API changes surface at compile time in `core/network`/`data`,
  not in screens.
- Multi-module from the start is PROPOSED (build speed, boundary enforcement);
  exact module count may shrink in Step 2 if build tooling argues otherwise, but
  the dependency direction is fixed.

## 3. Presentation: MVVM + unidirectional data flow

- Each screen: one `ViewModel`, one immutable `UiState` (sealed/ data class with
  loading/content/error/empty variants), one-off `UiEvent`s (navigation, snackbar)
  via a buffered channel/flow.
- Compose screens are stateless renderers of `UiState` + callbacks; state hoisting
  everywhere; previews for every screen state (loading, empty, error, content).
- ViewModels call use cases (domain), never repositories or network directly.
- Long operations expose progress in state (upload %, job stage); cancellation is
  explicit user action, not screen disposal.
- Process death: navigation arguments + `SavedStateHandle` restore screen identity;
  job progress re-fetches from server; in-progress form selections (model/product/
  provider) persist in saved state, not just memory.

## 4. Navigation (PROPOSED: Compose Navigation, type-safe routes)

Bottom navigation (CONFIRMED modules): **Home · Models · Try-On · Gallery ·
Settings**. Provider Manager lives under Settings and is also reachable contextually
from Try-On Studio (e.g. "no provider connected" empty state deep-links there).

```
onboarding → auth → home
home ─▶ tryon (quick start) ─▶ generation progress ─▶ result ─▶ gallery detail
models ─▶ model detail ─▶ add/edit references (camera/gallery)
products ─▶ product detail ─▶ add/edit references   (reached from Home/Try-On picker)
tryon ─▶ model picker / product picker (reuse library lists in picker mode)
settings ─▶ providers ─▶ add provider / test connection
settings ─▶ preferences / privacy / account / about
gallery ─▶ result detail (compare) ─▶ regenerate (pre-filled tryon)
```

- Deep links: job/result links from notifications (if push adopted) open the
  corresponding detail; auth-gated links resume after login.
- Back behaviour: generation progress back = leave screen, job continues (with
  in-app indicator); cancel is a separate explicit action with confirmation.

## 5. Dependency injection (PROPOSED)

- Hilt (Dagger) as the default Android choice, **or** Koin for lower build
  complexity — decide in Step 2 spike; either way: constructor injection only,
  interfaces bound in `core/data`, dispatchers injected (testability), no service
  locators in feature code.
- Scopes: app-singletons (network, DB, repositories), ViewModel-scoped use cases
  where stateful.

## 6. Networking

- Retrofit + OkHttp + Kotlinx Serialization (PROPOSED standard stack), typed client
  generated/checked against the OpenAPI snapshot
  ([API_SPECIFICATION.md](API_SPECIFICATION.md) §1).
- Auth interceptor attaches access token; single-flight refresh on `401` (parallel
  requests queue behind one refresh; refresh failure → logout to auth flow).
  Refresh token stored in Android Keystore-backed encrypted storage; access token
  in memory where practical.
- Error mapping: API error envelope → domain `AppError` (code, user message,
  retryable flag). Raw HTTP/provider text never reaches UI.
- Timeouts: connect/read/write tuned for mobile (PROPOSED 15 s/30 s/30 s; uploads
  use WorkManager, not the UI client). Job polling with backoff 2 s→5 s→10 s,
  paused when app backgrounded, resumed on foreground; terminal states stop polling.
- Certificate pinning: PROPOSED evaluate in Step 2 (security vs rotation risk);
  cleartext traffic disabled; network security config reviewed before release.

## 7. Local storage, cache, offline behaviour

| Data | Store | Policy |
|---|---|---|
| Refresh token | Keystore-backed encrypted prefs | Cleared on logout/account deletion |
| Preferences (theme, wifi-only) | DataStore | Mirrored to server preferences where shared |
| Library/gallery metadata | Room | Cache-first reads, server refresh; stale-while-revalidate |
| Images | Coil disk+memory cache | Keyed by asset id + derivative (not signed URL); size-capped (PROPOSED 256 MB), LRU |
| Upload queue | WorkManager + Room records | Survives process death/reboot |
| Job progress | Server + Room snapshot | Reconciled on launch/foreground |

Offline rules:

- Browsing cached libraries/gallery works offline with a clear "offline" indicator.
- Generation, provider changes, and uploads require connectivity; actions attempted
  offline are queued only where safe (uploads) or blocked with explanation
  (generation — cost/consent must be current). No silent queueing of paid actions.
- Cache invalidation: server responses carry `updated_at`; mutations invalidate
  affected lists; signed image URLs are refreshed on `403`/expiry, never persisted.

## 8. Image handling on device

- **Picking/capture:** Android Photo Picker (no broad storage permission) +
  CameraX capture flow; runtime permissions requested in context with rationale.
- **Pre-upload preparation:** decode bounds first, downscale only if above product
  max dimension, compress to PROPOSED quality, strip EXIF/GPS client-side as
  defence-in-depth (server strips again). Original-resolution retention preference
  is honoured when user enables "keep originals" and network allows.
- **Uploads:** WorkManager expedited/regular work with network constraints
  (unmetered-only if user preference set), exponential backoff, progress
  notification for large uploads, direct-to-storage presigned PUT
  ([STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) §4).
- **Display:** Coil with explicit size requests (thumbnails in grids, preview in
  detail, original only on explicit zoom/download); placeholder/error drawables
  from design system; no full-resolution bitmaps in lists (memory safety).
- **Export/save:** MediaStore for gallery save; share sheet for sharing; download
  uses signed original URL with progress + cancellation.

## 9. Performance on budget devices (summary; detail PERFORMANCE_STRATEGY.md)

- Baseline profiles + R8/minification for release; startup budget measured on a
  low-end reference device (define device matrix in Step 2).
- Compose: stable parameters, lazy lists with keys, avoid recomposition hotspots;
  image grids paginate (cursor API) with prefetch limits.
- Memory: bitmap size discipline (§8), no holding multiple full-size images in
  Try-On Studio (preview derivatives only), leak checks in debug builds.
- Battery/data: polling pauses in background; uploads respect wifi-only setting;
  derivatives-first image loading; no background work beyond uploads/job checks.
- App size: WebP assets, no bundled ML models (inference is server-side), dynamic
  delivery only if size demands.

## 10. Security & privacy on device

- No provider keys at rest on device; entry field uses password-style input,
  disables autofill/screenshot capture on the add-key screen (PROPOSED
  `FLAG_SECURE` there), clears field after submit.
- Tokens in Keystore-backed storage; biometric app-lock is a possible later
  preference (open question).
- Logs/crash reports scrubbed: no keys, tokens, signed URLs, image paths with user
  ids beyond internal UUIDs, or user instructions. Crash reporting vendor choice
  needs privacy review ([SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)).
- Human photos: no third-party analytics SDKs receive image data or filenames;
  analytics events are coarse (screen, action, provider slug, success/failure code).

## 11. Testing (summary; detail TESTING_STRATEGY.md)

- Unit: domain use cases, ViewModel state transitions, error mapping, mappers.
- Compose UI tests: critical flows (auth, add provider, create job, progress,
  result, gallery) against fake repositories.
- Instrumented: upload worker, token refresh, process-death restoration.
- Contract: DTOs validated against OpenAPI snapshot in CI.
- Manual device matrix: low-end + mid-range + current flagship, slow-network
  throttling, rotation, font scaling, TalkBack pass.

## 12. Release outline (PROPOSED)

- Play Console tracks: internal → closed → production staged rollout; signing via
  Play App Signing; versioning `major.minor.patch` + versionCode discipline.
- Minimum SDK: decide Step 2 (PROPOSED API 26+ as balance of reach vs APIs;
  Photo Picker backport considered).
- Store listing must disclose BYOK (user's own provider account/costs) and AI
  generation clearly; content policy review for photorealistic people imagery
  before submission ([RISK_REGISTER.md](RISK_REGISTER.md)).

## 13. Open questions

1. DI: Hilt vs Koin; navigation library final pick; min SDK.
2. Push notifications (FCM) for job completion in v1?
3. Biometric app-lock, screenshot protection scope.
4. Crash/analytics vendors under privacy constraints.
5. Tablet/foldable layouts in v1 or phone-first only (design system is responsive;
   see [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md)).
