# DigitalRoom — Android Architecture

**Product:** DigitalRoom — AI Digital Marketing Operating System
**Version:** Blueprint V2 · **Date:** 2026-12-19 · **Status:** Step 1 documentation only (no implementation authorised by this file)
**Name note:** "DigitalRoom" is user-confirmed (2026-12-19), overriding any template-spec "name not selected" text. Branding stays configurable — see [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md).

**CONFIRMED vs PROPOSED.** CONFIRMED = user/brief decision; PROPOSED = this blueprint's recommendation, revisable at the implementing step with the change recorded in [DECISION_LOG.md](DECISION_LOG.md); UNVERIFIED = third-party capability not confirmed from official sources, never to be promised in UI copy.

Sibling documents: [README.md](README.md) · [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) · [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) · [USER_FLOWS.md](USER_FLOWS.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) · [DECISION_LOG.md](DECISION_LOG.md)

---

## 1. Confirmed foundations

| # | Decision | Status |
|---|---|---|
| C1 | Android is the first client: Kotlin + Jetpack Compose, Clean Architecture, MVVM, unidirectional data flow (UDF). | CONFIRMED |
| C2 | Primary navigation: Home, Create, Calendar, Assets, Workspace. | CONFIRMED |
| C3 | Shared FastAPI backend; REST/OpenAPI contract; the app holds no AI provider keys, OAuth tokens, or publishing logic. BYOK credentials are entered in-app, sent once to the backend, encrypted server-side, never returned. | CONFIRMED |
| C4 | Workspaces + multiple brands + RBAC + brand-level permissions; brand isolation enforced by the backend and reflected (not decided) by the UI. | CONFIRMED |
| C5 | Publishing modes manual / approval-based / configurable automatic under explicit permission; success only on confirmed external post ID — UI states must reflect backend-confirmed state. | CONFIRMED |
| C6 | UTC storage, IANA timezone display/scheduling. | CONFIRMED |
| C7 | Design: minimalist monochrome (`#0A0A0A` / `#FFFFFF` / `#F2F2F0`), Inter + Instrument Serif italic accents. | CONFIRMED |
| C8 | Fashion Studio virtual try-on preserved, separate from AI Image Studio object editing. | CONFIRMED |
| C9 | V1 Android prototype is absorbed/migrated in Step 2/3, not discarded. | CONFIRMED |

Everything else is PROPOSED unless marked UNVERIFIED.

## 2. Architecture shape (PROPOSED)

Single-activity Compose app, Clean Architecture layers per feature:

```
UI (Compose screens, stateless where practical)
  │  intents/events up, immutable UiState down (UDF)
ViewModel (MVVM; StateFlow<UiState>, one-off effects via Channel/SharedFlow)
  │
Use cases / interactors (only where logic is shared or non-trivial;
                        thin pass-through use cases are not required)
  │
Repository (single source of truth per data type:
            network + local cache + sync policy)
  ├── Remote data source (Retrofit/OkHttp → /v1 API)
  └── Local data source (Room cache, DataStore prefs, file cache)
```

Rules:

- Composables never call repositories or network directly; ViewModels never hold Android `Context` beyond application scope via DI; domain models are separate from DTOs and Room entities, mapped at the repository boundary.
- UDF is strict: user actions are events into the ViewModel; state is a single immutable `UiState` per screen (plus a separate effect stream for navigation/snackbars). No two-way binding, no mutable state shared between screens except through repositories.
- The backend is authoritative for permissions, quotas, job/publish state, and approval state. The app may hide/disable actions it knows will be denied (from server-provided permission flags), but must handle denial gracefully anyway — cached permissions go stale.
- No business rule that matters (publishing policy, quota, credential handling, cost) is implemented only in the app. Client-side validation is UX, never enforcement.

## 3. Module / package structure mapped to the 15 modules (PROPOSED)

Gradle multi-module is PROPOSED in stages: start Step 2 with a small set of modules (`:app`, `:core:*`, feature packages inside `:app` or grouped feature modules), and split feature modules only when build times or team parallelism justify it. Premature module-per-screen fragmentation slows a small team; package boundaries below are enforced by convention + architecture tests from day one so later splitting is mechanical.

```
:app                          entry, navigation graph, DI wiring, theme host
:core:designsystem            tokens, typography, shared components (monochrome)
:core:network                 Retrofit/OkHttp, auth interceptor, error envelope,
                              idempotency-key injection, DTOs
:core:data                    repositories, Room, DataStore, sync, WorkManager
:core:domain                  shared domain models, permission model, result types
:core:common                  timezone/date handling, formatting, logging facade
:feature:home                 01 Dashboard (Home tab)
:feature:create               Create tab hub → routes into 02/04/05/12 entry points
:feature:content              02 AI Content Studio (editor, versions, variants)
:feature:writingrules         03 Writing Rules (rule sets, evaluation report UI)
:feature:image                04 AI Image Studio
:feature:fashion              05 Fashion Studio (models, garments, try-on) ← V1
:feature:wordpress            06 WordPress Manager
:feature:social               07 Social Media Manager (8 platforms)
:feature:calendar             08 Content Calendar (Calendar tab)
:feature:seo                  09 SEO Studio
:feature:campaigns            10 Campaign Manager
:feature:analytics            11 Analytics & Reporting
:feature:research             12 Research Studio
:feature:brands               13 Brand Manager (brand switcher, brand kit)
:feature:automation           14 Automation Studio (list/detail/run history;
                              visual builder is web-first, see §10)
:feature:assets               15 Asset Library (Assets tab)
:feature:workspace            Workspace tab: members/roles, approvals inbox,
                              notifications, integrations, AI Provider Manager
                              (BYOK), prompt library, settings
:feature:auth                 onboarding, login/register, session restore
```

Mapping notes:

- The five tabs (CONFIRMED) are entry points, not module boundaries: Home→01, Create→02/04/05 (+12 briefs), Calendar→08 (+10 campaign timeline), Assets→15, Workspace→13/14/06/07 connections/approvals/notifications/settings. Modules 06, 07, 09, 11 are reached from Workspace and from contextual entry points (e.g. a calendar item opens its target's connection health). Every module must be reachable in ≤3 taps from a tab (PROPOSED usability budget; final IA in [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) / [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md)).
- Feature modules depend on `:core:*` only, never on each other. Cross-feature navigation goes through navigation routes/deep links with typed arguments (IDs, not objects). Shared UI (asset picker, brand switcher, approval banner, job progress) lives in `:core:designsystem` or a `:core:ui` module with callback interfaces, not feature imports.
- Brand context is app-level state (current workspace + current brand) provided by a session/tenancy repository; feature ViewModels observe it and reload on switch. Switching brand must clear brand-scoped caches/views so one brand's content never flashes inside another (isolation is a UI correctness issue as well as a security one).

## 4. Navigation (PROPOSED mechanics, CONFIRMED tabs)

- Jetpack Navigation Compose with a single `NavHost`; bottom bar for the five tabs, each tab with its own back stack (save/restore state), standard Material behaviour. Detail screens (editor, try-on compare, calendar day, asset detail) push within the current tab's stack; modal flows (create picker, brand switcher, approval decision) use bottom sheets/dialog destinations.
- Deep links: `digitalroom://` (scheme name follows configurable branding) plus verified App Links for web-shared URLs later. Deep-link targets: approval request, publish result, job completion, connection-expiry warning, calendar item. Every deep link re-checks auth + workspace/brand permission on arrival; a link into another brand prompts an explicit brand switch, never a silent one.
- Back behaviour: unsaved editor changes intercept back with a discard/keep-draft prompt; in-progress uploads/generations never block navigation (they continue as jobs with progress surfaces).
- State restoration: `SavedStateHandle` for filter/search/scroll-critical state; process-death restoration tested for editor and calendar (see §13).

## 5. Dependency injection (PROPOSED)

- Hilt (Dagger) as the DI framework — the conventional Compose pairing, compile-time checked, well understood. Koin is the fallback if build complexity becomes an issue; switching later is contained because injection points use constructor injection only (no service locators, no field injection outside Android entry points).
- Scopes: application singletons (network, database, repositories, session), ViewModel scope via Hilt ViewModel injection, no custom scopes unless a feature proves the need.
- Testability: interfaces for repositories/data sources bound in DI modules; fakes substituted in tests without touching production graphs.

## 6. Networking and auth token handling (PROPOSED)

- Retrofit + OkHttp + Kotlinx Serialization (PROPOSED; Moshi acceptable). DTOs generated or hand-written against the OpenAPI contract in [API_SPECIFICATION.md](API_SPECIFICATION.md) — PROPOSED: generate DTOs/client stubs from OpenAPI in CI and hand-write repositories over them, so contract drift fails the build instead of failing at runtime. (V1 hand-wrote its Retrofit API; absorption keeps the shape, adds generation.)
- Error envelope `{error:{code,message,details?}}` (carried from V1) mapped to a typed `ApiError` with machine-readable codes; UI copy is localised from codes, not raw server messages, except validation details.
- **Access token:** short-lived (V1: 15 min), held in memory + encrypted storage for process restart; attached by an OkHttp interceptor. **Refresh token:** rotating, stored only in encrypted storage (see §12), refreshed via a single-flight authenticator on 401 (concurrent 401s share one refresh; failure → session-expired flow, preserving unsaved drafts locally where possible). V1 already implements refresh-on-401; V2 keeps the pattern and hardens storage.
- Every mutating request that creates a job/publish/draft carries a client-generated idempotency key (UUID per user intent, reused across retries of that intent, never reused for a new intent).
- Timeouts: connect/read/write bounded (PROPOSED 10 s / 30 s / 60 s for uploads); generation/publish are job creations, so no long-poll HTTP. Job status via polling with backoff while the relevant screen is visible, plus push for terminal states (§11).
- Certificate handling: system trust store, HTTPS only in production builds; cleartext permitted only in debug builds pointed at a local backend (V1 allowed cleartext for LAN dev — V2 restricts this to debug/flavour configuration, never release). Certificate pinning is PROPOSED as a Step 5 decision (pinning without a rotation plan bricks old app versions).
- Backend base URL: build-flavour/configured for dev/staging/production; the V1 user-editable backend URL (emulator/LAN) remains a debug-only affordance, not a production setting.

## 7. Offline, cache, and sync (PROPOSED)

Offline stance: **read-mostly cache + queued writes for drafts/uploads; never offline publishing decisions.** The server decides approval/publish/quota outcomes; the app must not queue a "publish" intent offline and fire it blindly later without re-confirmation, because permissions, quotas, and content versions may have changed.

- **Room** caches: brand/workspace metadata, calendar entries (visible window), content drafts, asset metadata, connection health, notifications inbox, job states. Cache entries are brand-scoped and invalidated on brand switch/logout. Staleness is shown honestly ("Updated 09:41 · Offline") rather than pretending freshness.
- **Drafts** are local-first: editor autosaves to Room continuously; sync uploads when online with version/conflict handling (server version wins for published/approved content; conflict copy preserved for the author — exact policy PROPOSED in [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md)). Approved content edited offline becomes a new draft version requiring re-approval, matching server policy.
- **Uploads** (photos for Fashion/Image/Assets) go through WorkManager (§8) with resumable/chunked upload if the backend supports it (PROPOSED; V1 used single multipart uploads with 30 MB validation — chunking is an enhancement, not a Step 2 blocker). Local originals are kept until server confirmation, then eligible for cache eviction.
- **Pagination:** cursor-based lists (calendar, assets, content, notifications) with Paging 3 (PROPOSED) or explicit cursor state in ViewModels; no unbounded in-memory lists.
- **Sync triggers:** app foreground, pull-to-refresh, push-triggered silent refresh, WorkManager periodic sync for calendar/notifications/connection health (battery-aware constraints).

## 8. WorkManager: uploads and background sync (PROPOSED)

- Unique work per upload/job-watch with constraints (network connected; unmetered preferred for large uploads with user override; charging not required). Exponential backoff; expedited work only for user-waiting uploads within quota.
- Job watching: a lightweight worker polls non-terminal generation/publish jobs when the app is backgrounded and posts a notification on terminal state if push is unavailable/delayed. Push (§11) is primary; WorkManager polling is the safety net, with strict frequency caps to respect battery and API rate limits.
- Token/connection health refresh is server-side; the app only surfaces warnings. The app never refreshes OAuth platform tokens itself (it never holds them).
- All background work is brand-scoped and cancelled/re-scoped on logout or workspace removal; queued uploads for a removed brand fail visibly, not silently.

## 9. Image loading and media (PROPOSED)

- Coil (Compose-native) for image loading with memory + disk cache sized for budget devices (see §12 performance), thumbnail-first loading (server renditions), and placeholder/error states in the monochrome design language. Private/signed URLs are fetched with auth headers via the shared OkHttp client; signed-URL expiry triggers a metadata refresh, not a broken-image dead end.
- Camera/photo picker: Android Photo Picker by default (no broad storage permission), camera capture via Activity Result contracts; EXIF handling mirrors server policy (strip location on upload; the server re-strips regardless — client stripping is defence in depth, not the control).
- Before/after compare (Fashion), zoom/pan, and crop/adjust previews are client-side rendering of server assets; any edit that changes published output is a server-side rendition/generation job so web and Android see identical results.
- Video (social variants, YouTube/TikTok) is upload-and-preview only in early steps: no on-device transcoding; server media workers produce platform renditions. Playback via Media3/ExoPlayer (PROPOSED) with adaptive quality where the server provides it.

## 10. Editors, calendar, and automation on Android (PROPOSED)

- **Content editor:** block-lite editor (headings, paragraphs, lists, links, image blocks referencing assets) serialising to the backend's canonical content model — not raw HTML and not WordPress block markup on-device; conversion to Gutenberg markup is a backend connector concern ([WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md)). Writing-rules evaluation is requested from the backend (single rule engine, identical results on web) with debounced calls and inline report UI; a small subset of instant checks (length counters) may run locally but must be labelled as previews.
- **Image/Fashion editors:** prompt + reference-asset + parameter forms over generation jobs; history/version strip; compare view. No client-side AI inference in Steps 2–4 (on-device models are UNVERIFIED scope — not promised).
- **Calendar:** month/week/agenda views, timezone-explicit (device timezone by default, brand timezone selectable, always labelled when different), drag-to-reschedule with server confirmation and quota/conflict warnings returned by the API. Recurring items display their IANA timezone + wall-clock intent so DST behaviour is explainable.
- **Automation Studio on Android:** list, enable/disable (with permission + automatic-publishing warnings), run history, approval steps, kill-switch. The visual workflow builder is web-first (Step 5); Android offers template-based creation only if Step 4 scope allows — PROPOSED, confirm in [MARKETING_AUTOMATION_ARCHITECTURE.md](MARKETING_AUTOMATION_ARCHITECTURE.md). This is a deliberate scope line: a phone canvas builder would be poor UX and double the builder surface to maintain.
- **Analytics:** read-only dashboards with honest delay/completeness labels from the API (e.g. Search Console lag, <100-follower insight gaps); charts drawn with Compose Canvas or a lightweight chart library vetted in [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md); no client-side metric invention.

## 11. Push notifications (PROPOSED)

- Firebase Cloud Messaging for: approval requested/decided, publish succeeded/failed, generation completed/failed, connection expiring/expired, quota warnings, automation run failures. Notification payloads carry IDs and type only — no content bodies, captions, or credentials — and the app fetches details over the authenticated API after tap/foreground.
- Notification channels per category (approvals, publishing, generation, system) so users can mute generation without muting publish failures. Runtime notification permission requested contextually (after first schedule/approval), never on first launch.
- In-app inbox is the durable record; push is best-effort delivery. Badge counts derive from the inbox, not push receipts.
- FCM token registration is per user+device, revoked on logout; token refresh handled by the SDK callback re-registering with the backend.

## 12. Performance on budget devices (PROPOSED)

Target device class: low-end Android (2–3 GB RAM, modest SoC) on variable networks — the audience includes users for whom the phone is the primary computer. Budgets (PROPOSED, enforced in [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) / [TESTING_STRATEGY.md](TESTING_STRATEGY.md)):

- Cold start to interactive Home < 2.5 s on the reference budget device; tab switches and list scrolls at 60 fps with thumbnail-sized images only (never decode full-resolution assets into lists).
- APK/AAB size discipline: baseline profile, R8 full mode, resource shrinking, no bundled font binaries beyond Inter/Instrument Serif subsets actually used (V1 bundled none and substituted system sans — V2 bundles subset fonts properly or uses downloadable fonts with fallback; PROPOSED decision at Step 2 start).
- Memory: image cache caps scaled to device class, large-bitmap handling via Coil downsampling, editor state kept lean (asset references, not bitmaps, in UiState).
- Network: cursor pagination, rendition sizes matched to display, request coalescing, ETag/conditional requests where the API supports them, gzip/Brotli via OkHttp.
- Battery: WorkManager constraints, polling only while visible or for non-terminal jobs, no wakelocks beyond upload completion.
- Baseline Profiles + startup tracing in CI; Macrobenchmark on a budget-device profile before each release (Step 5 gate).

## 13. On-device security (PROPOSED; policy in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md))

- **No secrets at rest beyond session tokens:** no AI keys, no OAuth tokens, no WordPress passwords are stored on device — they exist in memory only long enough to send once over TLS, are never logged, never put in analytics/crash reports, and input fields use password semantics with autofill controlled appropriately.
- Session tokens in EncryptedSharedPreferences / DataStore backed by Android Keystore (AES-GCM); biometric app-lock is PROPOSED as an optional Step 5 feature, not a substitute for server auth.
- `android:allowBackup` excludes token storage and draft content from cloud backup (or backup is disabled for sensitive stores via data-extraction rules); screenshots/recents thumbnails: FLAG_SECURE is PROPOSED only for credential-entry screens, not app-wide (app-wide FLAG_SECURE harms legitimate sharing/support flows).
- Root/tamper detection is not a security control for this product and is not planned; server-side authorisation is the control. Play Integrity is PROPOSED only if abuse (fake accounts, quota farming) materialises.
- Logging: no tokens, captions, or personal data in logcat/release logs; crash reporting (PROPOSED: Firebase Crashlytics or Sentry — decision in [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md)) with PII scrubbing and user consent handling per policy.
- Deep links and exported components minimised; file sharing via FileProvider with scoped URIs (V1 already ships `file_paths.xml`).

## 14. Testing and release outline (PROPOSED; detail in [TESTING_STRATEGY.md](TESTING_STRATEGY.md))

- **Unit:** ViewModel UDF tests (state transitions, effect emission) with fake repositories; repository tests with fake data sources; timezone/DST calendar logic tests; permission-gating UI-state tests. (V1 ships ViewModel tests with a fake API — that pattern carries over.)
- **Contract:** generated DTOs + recorded API fixtures; a contract test job runs against the backend's OpenAPI/staging so drift breaks CI, not users.
- **UI:** Compose UI tests for critical flows (login, brand switch isolation, create→approve→schedule, try-on job lifecycle with fake backend, offline draft sync); screenshot tests for design-system components in monochrome tokens.
- **Device matrix:** emulator API levels from minSdk upward plus at least one physical budget device before release; process-death and rotation tests for editor/calendar.
- **Release:** Play App Signing, staged rollout (internal → closed → production percentage), release notes per module exposure, feature flags for module gating so a bad module can be dark-launched off without an emergency release. minSdk/targetSdk policy: PROPOSED minSdk 26 carried from V1 (revisit with audience device data), targetSdk kept current with Play requirements.
- **Versioning:** semantic version + build number; forced-upgrade path via backend minimum-version response for breaking API/security changes, used sparingly and messaged honestly.

## 15. V1 Android prototype absorption (honest status)

Inspected 2026-12-19 (`../android`): single-module app (`com.tryonstudio.app`), Kotlin/Compose/Material 3, MVVM + StateFlow UDF, five V1 tabs (Home, Models, Try-On, Gallery, Settings; Products reachable from Home/picker), Retrofit API + DataStore session with refresh-on-401, monochrome theme with system-sans Inter substitute (no bundled fonts), cleartext HTTP for local dev, debug-signed release for QA, ViewModel unit tests with a fake API. Known V1 limitations documented in its README: no job-delete control (API has no endpoint), no pre-submit cost estimate endpoint, tolerant list parsing (bare array or wrapped object).

Absorption plan (PROPOSED):

- **Step 2:** restructure into the package/module layout of §3; replace V1 tabs with Home/Create/Calendar/Assets/Workspace (Models/Products move under Fashion Studio inside Create; Gallery becomes part of Assets; Settings moves under Workspace); introduce workspace/brand context and permission-aware UI; harden token storage (Keystore-backed), restrict cleartext to debug, bundle/subset Inter + Instrument Serif; generate DTOs from OpenAPI; Room cache + WorkManager uploads introduced. V1 screens are refactored into feature packages, not rewritten from scratch where they already work (auth, home, library pickers).
- **Step 3:** Fashion Studio screens (try-on flow, compare/zoom/save/share, provider manager) absorbed as `:feature:fashion` + Workspace integrations; new Content/Image/Writing-Rules features built beside them sharing asset picker, job progress, and design system.
- **Step 4:** WordPress/Social/Calendar/SEO/Campaigns/Analytics/Research features added; push notifications and approvals inbox land with publishing.
- **Step 5:** Automation management, production release hardening (signing, staged rollout, baseline profiles, budget-device benchmarks), App Links with the web app.
- Nothing in the V1 prototype is production-signed or store-ready; estimates must include signing, store listing, privacy declarations (data safety form: photos, account data, BYOK credential handling disclosure), and platform app-review dependencies for social publishing (server-side, but store/review timelines interact).

## 16. Open questions / proposed decisions needing confirmation

1. Font delivery: bundled subsets vs downloadable fonts (size vs first-render fidelity) — PROPOSED bundled subsets.
2. Crash/analytics SDK choice and consent model — affects privacy declarations; decide before Step 4.
3. Automation creation on Android (templates only vs view/manage only) — PROPOSED manage + approvals; builder web-first.
4. Biometric app-lock and FLAG_SECURE scope — PROPOSED Step 5 optional.
5. minSdk floor vs audience devices — PROPOSED keep 26 until data says otherwise.
6. Chunked/resumable upload requirement for large video — depends on Step 4 video scope per platform; architecture allows either.

## 17. Screen state and error-handling contract (PROPOSED)

Every data screen models the same state vocabulary so users learn one language and tests cover one matrix:

| State | Meaning | Required UI |
|---|---|---|
| Loading (first) | No cached data yet | Skeleton in design tokens, no spinner-only screens for primary tabs |
| Content (fresh) | Server-confirmed data | Normal UI; freshness timestamp where staleness matters (calendar, analytics, quotas) |
| Content (stale/offline) | Cached data, refresh failed or offline | Content remains usable for reads/drafts; stale banner with retry; state-changing actions that need server confirmation are disabled with reason, not silently queued |
| Empty | Confirmed zero items | Module-specific empty state with the one primary next action (connect, create, invite), permission-aware |
| Error (retryable) | Network/5xx/rate-limit | Inline error with retry; `Retry-After` honoured for 429; cached content preserved behind the error where available |
| Error (permission) | Role/brand grant denies access | Explanation naming the missing permission and who can grant it; no dead-end blank screen |
| Error (connection) | Provider/platform connection expired/revoked/quota | Deep link to Integrations with the affected connection highlighted; dependent schedules shown as blocked-with-reason |
| Pending job | Generation/publish/sync in flight | Progress stage from server, cancel where supported, leave-and-notify affordance; terminal state replaces pending without user refresh |
| Conflict | Draft/version conflict on sync | Author chooses keep-mine (new version) / take-server; approved/published content is never overwritten by a stale client |

Rules: errors carry the backend machine-readable code into UI state (copy is mapped locally, support can ask for the code + request ID shown in a details affordance); no raw exception text, stack traces, provider error bodies, or tokens ever render in UI; retry actions reuse the original idempotency key for the same user intent.

## 18. Accessibility and localisation (PROPOSED)

- TalkBack-complete primary flows: content descriptions on icon actions, merged semantics for list rows, state announcements for job completion and publish outcomes, focus order matching visual order, minimum 48 dp touch targets.
- Font scaling to 200% without clipped primary actions; monochrome palette checked for contrast in both light surfaces (`#FFFFFF`, `#F2F2F0`) — secondary grey text is the known risk and must pass WCAG AA for body text or be darkened in tokens.
- All user-facing strings in resources from Step 2 (no hard-coded UI text), date/time/number formatting locale-aware with explicit timezone labels where §10 requires them, RTL layout support verified for calendar/editor before any RTL locale ships.
- Motion: respect system animator-duration/reduced-motion settings; no essential information conveyed by animation or colour alone (status always has text/icon).

## 19. Analytics, crash reporting, and privacy on device (PROPOSED)

- Product analytics events are allow-listed (screen views by module, funnel steps, job/publish outcomes by error code) with no content bodies, captions, prompts, asset URLs, emails, or credential metadata beyond provider/platform names.
- Crash reports scrubbed of tokens, request bodies, and file paths containing user identifiers; breadcrumbs limited to navigation + API route templates + error codes.
- Consent/privacy controls mirror [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md): analytics opt-out honoured on device, data-deletion entry point in Workspace settings that calls the backend deletion flow (device cache purged on completion/logout).
- Play Data Safety declarations prepared alongside Step 4 (photos/media, account info, app activity) — store compliance is part of the release checklist, not an afterthought.

## 20. Release checklist hooks (PROPOSED, Step 5 gate)

1. Signing: Play App Signing enrolled, upload key custody documented, debug-signed QA builds never promoted.
2. Store listing: screenshots from real module screens (no mock capabilities), privacy policy URL, data-safety form, content rating, target-audience declaration.
3. Compatibility: minSdk/targetSdk per §14, 64-bit, App Bundle, baseline profile verified on budget device, large-screen (tablet/foldable) layout sanity for calendar/editor.
4. Rollout: internal → closed (owner + test brands) → staged production with crash-free-rate and publish-success guardrails; feature flags ready to dark-launch any module.
5. Support readiness: in-app version + request-ID surfacing, connection-health self-diagnostics screen, status communication path for platform/provider outages.

## 21. Build variants and configuration (PROPOSED)

- Build types: `debug` (local/staging backend, cleartext to LAN/emulator only, verbose logging without secrets), `release` (production backend, HTTPS only, R8, no debug logging). Product flavours only if a genuine distribution difference appears (e.g. enterprise/self-hosted backend URL) — flavours multiply the test matrix and are not created speculatively.
- Configuration values (API base URL, FCM sender, feature-flag defaults) injected via build config / remote config with safe defaults; no secrets in `BuildConfig`, resources, or the APK — anything in the APK is public.
- Remote feature flags fetched from the backend per workspace (module exposure, connector availability) with cached last-known values and a conservative offline default (already-exposed modules stay visible; publishing/automation actions still require server confirmation).
- Version code/name discipline, mapping-file retention for crash deobfuscation, and reproducible release builds from CI tags only.
