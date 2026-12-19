# Performance Strategy

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only)
- **Related:** [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md)

**Confirmed:** the Android app must run smoothly on budget and mid-range
devices; heavy AI inference runs through external AI services/backend,
never requiring powerful local hardware; the app remains responsive while
generation runs. Targets below are **proposed** budgets to validate on
real budget hardware in Step 2 — they are goals, not measured results.
Provider timings cited are vendor-documented typicals from
[AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md), not our benchmarks.

---

## 1. Performance budgets (proposed)

| Surface | Budget |
|---|---|
| App cold start to interactive home (budget device) | ≤ 2.5 s |
| Screen transitions / list scrolling | 60 fps target; no main-thread image decode |
| Gallery grid (100+ results) | Smooth scroll with thumbnail-only loads; no full-size decode in grid |
| Try-On Studio selection → ready to generate | Instant from cache; estimate shown without blocking UI |
| Upload of a typical reference photo (compressed derivative) | Progress shown; resumable; background-capable |
| Job status reflection in UI | ≤ 5 s after backend state change (poll/push) |
| Memory: image-heavy screens | Bounded bitmap cache; no OOM on 2–3 GB RAM devices |

Budget device profile (proposed test floor): entry-level Android with
2–3 GB RAM, modest SoC, 720p-class display, Android version floor decided
in [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md). All performance
acceptance tests run on this profile, not only flagships.

## 2. Image compression before upload

- Client prepares an upload derivative: orientation applied, long edge
  capped (proposed 2048 px), JPEG quality tuned to preserve garment
  pattern/logo detail (see [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md)).
  Original upload is optional (Wi-Fi / user setting), never forced on
  mobile data.
- Compression runs off the main thread with progress and cancellation;
  repeated selection of the same asset reuses the prepared derivative.
- Server derives previews/thumbnails once; clients never download
  originals for lists, grids, or studio pickers.

## 3. Background uploads and generation

- Uploads use a background-capable, resumable mechanism (Android
  WorkManager-class scheduling): survive app backgrounding, respect
  network constraints (Wi-Fi-only setting), retry with backoff, and show
  persistent progress. Partial uploads resume rather than restart where
  the storage API supports it.
- Generation is fully asynchronous server-side: submitting a job returns
  immediately with a job ID; the user can leave Try-On Studio, browse,
  queue more jobs (subject to per-credential limits), or close the app.
  Completion is surfaced via in-app state refresh and, proposed, push
  notification.
- Provider latency expectations are set honestly in UX from documented
  typicals (FASHN v1.6 ~5–17 s; Try-On Max ~10–55 s by mode/resolution;
  Gemini heavy requests can take minutes; OpenAI complex prompts up to
  ~2 min; Replicate varies with queue/cold start). Progress UI shows
  stages, not invented percentages.

## 4. Caching

- Client image cache: memory + disk cache for thumbnails/previews with
  size bounds scaled to device RAM/storage; cache keys include asset
  version so replaced images never show stale. Signed URLs are refreshed
  transparently on expiry without user-visible errors.
- API response caching: model/product libraries, provider registry, and
  gallery metadata cached locally for instant navigation and offline
  viewing of already-downloaded results; stale-while-revalidate with
  clear freshness handling for job states (job state is never served
  stale as "current").
- Server-side: capability registry and provider configuration cached in
  workers; derivative generation memoised per asset version.

## 5. Pagination and lazy loading

- All list APIs are paginated (cursor-based proposed) with bounded page
  sizes; clients lazy-load as the user scrolls and prefetch the next page
  of thumbnails only.
- Gallery grids load thumbnails; preview loads on open; original/result
  full-size loads only on explicit view/export/zoom.
- Home dashboard loads summary counts and recent items only — never full
  libraries. Search/filter runs server-side for large libraries.

## 6. Network efficiency and interruption handling

- Requests are small JSON; image bytes move via storage signed URLs, not
  through the API servers.
- Retry policy: idempotent GETs retry with exponential backoff + jitter;
  generation submission uses idempotency keys so a retried submit never
  double-spends provider credits; upload chunks resume.
- Offline behaviour: cached libraries/gallery viewable; selections can be
  prepared offline; generation submission queues with a clear "waiting
  for connection" state and submits when connectivity returns (with
  estimate re-confirmation if settings changed meanwhile — proposed).
- Metered-connection awareness: defer original uploads, full-size result
  downloads, and prefetching on mobile data per user settings.

## 7. Job recovery

- Job state is server-persisted at every transition (engine doc §10);
  app restart, process death, or device change recovers in-flight jobs
  from the API — generation never depends on the phone staying alive.
- Backend worker restart mid-job: jobs reconcile against provider status
  (poll/webhook) before any retry that could re-charge; `unknown` state
  handling per engine architecture.
- Result download is urgent-path work (Replicate 1 h expiry; FASHN
  base64 60 min) prioritised ahead of derivative generation.

## 8. Memory and battery

- Bitmap discipline: decode at display size, recycle aggressively in
  grids, cap concurrent decodes, avoid holding originals in memory.
  Camera capture writes to file, not memory buffers.
- No polling loops on device: job updates via push (proposed) or bounded
  foreground polling with backoff; background work is batched and
  constraint-aware (network/charging) to respect battery and Android
  background limits.
- Provider polling happens server-side in workers (respecting provider
  status-endpoint limits), never from the phone.

## 9. Backend performance

- API servers are stateless and horizontally scalable; workers scale by
  queue depth; per-credential concurrency queues prevent one user's
  provider limits from blocking others (FASHN 6 concurrent/org is the
  binding constraint per credential, not a global bottleneck).
- Database indexes for gallery/history/job queries per
  [DATABASE_DESIGN.md](DATABASE_DESIGN.md); N+1 query discipline;
  connection pooling.
- Object storage serves image bytes via signed URLs/CDN where available;
  API servers never proxy large image payloads except base64 provider
  responses handled in workers.
- Load profile: generation throughput is provider-bound; our bottleneck
  risks are upload bandwidth, result download, derivative generation,
  and status polling fan-out — each monitored with queue-depth and
  latency dashboards (see [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)).

## 10. Measurement

- Client: startup time, frame rendering (jank), image load times, upload
  success/resume rates, crash-free sessions — aggregated without image
  content or prompts.
- Backend: API latency percentiles, job stage durations (queue, provider,
  download, QC), provider error/429 rates, estimate-vs-actual cost
  variance.
- Release gates: performance regression checks on the budget-device
  profile in CI/emulator farm where feasible, plus manual device passes
  per step (see [TESTING_STRATEGY.md](TESTING_STRATEGY.md)).

## 11. Open questions

- Push notification provider and permission UX timing.
- Minimum Android version / RAM floor finalised in Step 2.
- CDN choice for result delivery and its signed-URL integration.
- Offline draft sync scope (selections only vs full project drafts).
