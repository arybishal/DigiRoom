# DigitalRoom — Storage Architecture (Blueprint V2)

- **Product:** DigitalRoom — AI Digital Marketing Operating System (expanding the AI Virtual Try-On Studio)
- **Date:** 2026-12-19
- **Status:** Blueprint V2, Step 1 (documentation only; no buckets are created by this document)
- **Storage (CONFIRMED):** S3-compatible object storage for all file bytes; PostgreSQL for metadata/ownership/state ([DATABASE_DESIGN.md](DATABASE_DESIGN.md)); presigned upload/download via the API ([API_SPECIFICATION.md](API_SPECIFICATION.md) §8). No file bytes in PostgreSQL, no user files on the application server's disk in production.
- **Sibling documents:** [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)

> **CONFIRMED** = decided contract. **PROPOSED** = recommendation awaiting owner approval (including the concrete S3 provider choice — see Q1).

---

## 1. Principles (CONFIRMED)

1. **DB row is the truth, object is the bytes.** Every stored file has a `media_assets` (or `report_exports`→asset) row with workspace/brand scope, privacy class, checksum and status. An object with no row is an orphan to be reaped; a row with no object is an error state to be surfaced, never silently hidden.
2. **Private by default.** Buckets are private; access is via short-lived signed URLs issued after API permission + brand checks. Public exposure is an explicit, per-asset decision (`privacy_class='public'`) served through CDN (§8).
3. **Sensitive means sensitive.** Human-model reference photos and similar (`privacy_class='sensitive'`) never touch CDN, never get public URLs, get the shortest signed-URL expiry, and have an expedited purge path on consent withdrawal ([DATABASE_DESIGN.md](DATABASE_DESIGN.md) §7.4, [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)).
4. **Originals are immutable.** Uploads/generated originals are never overwritten or recompressed in place; all renditions are `media_variants` that can be deleted and regenerated.
5. **Quarantine before trust.** Nothing uploaded or fetched from a provider becomes usable until validation (type, size, checksum, scan) passes (§4).
6. **Deletion is verified, not assumed.** Purge deletes objects + variants, then verifies absence, then finalises DB state, with an audit record (§7).

## 2. Buckets (CONFIRMED set; names PROPOSED)

One bucket per purpose (not per workspace/brand — tenant separation is by key prefix + API authorisation, §3; bucket-per-tenant does not scale and complicates lifecycle):

| Bucket (logical) | Contents | Access | Lifecycle |
|---|---|---|---|
| `digitalroom-quarantine` | Fresh uploads + provider-fetched files awaiting validation | API/workers only; no signed URLs to clients | Auto-expire incomplete/rejected after PROPOSED 7 days |
| `digitalroom-media` | Validated originals + variants (private & sensitive; public originals too — CDN reads via origin access) | Signed URLs; CDN origin for public class only | Versioning ON (PROPOSED); retention per §7 |
| `digitalroom-exports` | Report exports, data-export archives | Signed URLs, short expiry | Auto-expire PROPOSED 7–30 days by type |
| `digitalroom-backups` | PostgreSQL backups, config snapshots | Ops role only; no app runtime access | Tiered retention §9; object lock / immutability PROPOSED |

- Separate buckets per environment (dev/staging/prod) with distinct credentials; production credentials never present in dev.
- Bucket policies: deny public access, enforce TLS, server-side encryption at rest (SSE-S3 minimum; SSE-KMS PROPOSED if provider supports — note this is storage-layer encryption, distinct from credential-envelope encryption in [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §6.3).
- The backend/workers use least-privilege credentials per bucket (e.g. API can presign quarantine+media, workers can move quarantine→media, only backup job writes backups).

## 3. Key layout (CONFIRMED)

Keys are opaque, tenant-prefixed, and never contain user-supplied filenames (kept in DB as `original_filename` for display/download naming):

```
quarantine:  q/{workspace_id}/{asset_id}/original
media:       w/{workspace_id}/b/{brand_id|_workspace}/a/{asset_id}/original.{ext}
             w/{workspace_id}/b/{brand_id|_workspace}/a/{asset_id}/v/{variant_key}.{ext}
exports:     w/{workspace_id}/exports/{export_id}/{filename}
backups:     db/{yyyy}/{mm}/{dd}/digitalroom-{timestamp}.dump[.gz]
             config/{yyyy}/{mm}/{dd}/...
```

Rules:
- `workspace_id`/`brand_id` prefixes enable per-tenant inventory, quota reconciliation, purge-by-prefix verification, and (if ever needed) tenant export/offboarding by prefix copy.
- `asset_id` is the `media_assets.id` UUID; one asset = one prefix; variants live under it. Extension is derived from validated MIME type, not the uploaded name.
- Keys are immutable: replacing a file creates a new asset (or new asset version PROPOSED if versioning UX is required); nothing overwrites `original`.
- No secrets, tokens, emails or personal names in keys (keys appear in logs and signed URLs).

## 4. Upload validation pipeline (CONFIRMED)

Flow per [API_SPECIFICATION.md](API_SPECIFICATION.md) §8; server/worker side:

1. **Session creation:** validate declared MIME against allowlist per purpose (images: jpeg/png/webp/avif PROPOSED; video/audio/document sets defined per module), declared size against per-file cap + workspace quota (§10), privacy class rules (human-model references forced `sensitive`). Create asset row `status='quarantine'`, presign PUT to quarantine key (PROPOSED expiry 15 min, content-length + content-type bound in signature where provider supports).
2. **Completion check:** on `complete`, HEAD the object: exists, size matches declaration, checksum (SHA-256, client-supplied or server-computed in worker) recorded. Mismatch → `rejected`, object lifecycle-expired.
3. **Content validation (worker):** magic-byte sniffing vs declared MIME (extension/content-type headers are not trusted), image decode + dimension extraction, decompression-bomb guards (pixel-count cap), EXIF handling: strip GPS/location EXIF from served variants by default PROPOSED, keep original untouched but private (privacy decision Q3).
4. **Malware scan:** ClamAV or provider scanning (PROPOSED mechanism) for document/archive types; images still scanned if pipeline cost allows. `scan_status` on the asset; `infected` → reject + delete + audit + notify uploader.
5. **Promotion:** copy/move quarantine → media key, `status='processing'` → generate baseline variants (§5) → `status='ready'`. Only `ready` assets can be attached to content/campaigns/publishing (service-enforced).
6. **Provider-fetched files** (AI generation outputs, imported media) enter the same pipeline at step 2 (worker downloads to quarantine first) — provider URLs are never stored as the asset location, because they expire and bypass validation.

Failure handling: every rejection records `error_code`/reason on the asset for UI display; quarantine objects auto-expire; stuck `processing` assets are reaped/retried by worker sweep.

## 5. Derivatives / variants (CONFIRMED set; exact sizes PROPOSED per module spec)

Stored as `media_variants` rows + objects under the asset prefix; generated by workers (image library choice in [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)); idempotent by `(asset_id, variant_key)`:

| Variant family | Examples | Trigger |
|---|---|---|
| Thumbnails | `thumb_160`, `thumb_320`, `thumb_640` (WebP) | On promotion (baseline) |
| Social crops | `ig_square_1080`, `ig_portrait_1080x1350`, `story_1080x1920`, `link_1200x627`, `yt_thumb_1280x720`, `pin_1000x1500` | On demand (publish/attach) + cached |
| WordPress sizes | `wp_thumbnail`, `wp_medium`, `wp_large`, `wp_full` mapping | On WP publish (or let WP generate from uploaded original — decision in [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md)) |
| Format conversions | `webp_q80`, `avif_q60` PROPOSED | Baseline for images above size threshold |
| Video (PROPOSED) | poster frame, preview clip, platform transcodes | When video module lands; heavy transcode via provider/queue |

Rules: variants inherit the asset's privacy class (a variant of a sensitive asset is sensitive); crop parameters stored in `media_variants.transform` so regeneration is deterministic; variant generation failure never blocks the original's `ready` state for baseline thumbs (retry async), but publishing to a platform requiring a specific crop waits for that variant.

## 6. Serving and signed URLs (CONFIRMED)

- Private/sensitive assets: API checks auth + workspace/brand grant + asset status, then issues presigned GET. Expiry: `sensitive` PROPOSED 5 min, `private` PROPOSED 60 min, exports PROPOSED 15 min. URLs are bearer artefacts — short expiry, never logged in full (log asset id), never embedded in stored content payloads (publishing workers fetch bytes server-side or mint fresh URLs at publish time; platforms that fetch by URL get a purpose-minted URL with expiry covering their fetch window, see [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md)).
- Download filename via `Content-Disposition` from sanitised `original_filename`.
- Range requests supported by storage for video/audio playback via signed URL.
- No directory listing, no predictable public keys for private content (UUID asset ids + private buckets).

## 7. Lifecycle, retention, deletion, purge verification (CONFIRMED behaviour; periods PROPOSED)

| Event | Behaviour |
|---|---|
| Asset soft-deleted | Hidden immediately; objects retained PROPOSED 30 days (restore window); then purge |
| Brand/workspace archived | Assets retained while archived; purge only on explicit delete + retention expiry + export offered |
| Consent withdrawn (human model) | Expedited purge of reference images PROPOSED ≤72 h; generated outputs flagged for owner review; audit each step |
| Export expired | Object deleted by lifecycle rule; `report_exports.status='expired'`; download returns `410` |
| Quarantine rejected/abandoned | Lifecycle-expire ≤7 days |
| Account/workspace deletion | Full prefix purge after retention/legal hold check |

**Purge procedure (worker, audited):** collect asset + variant keys → delete objects (all versions if versioning on) → verify with HEAD/list-by-prefix that prefix is empty → mark asset `purged`/hard-delete row per [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §10 → write audit + purge report (counts, bytes, failures). Failures retry with backoff and alert; a purge is not "done" until verification passes. Legal hold flag PROPOSED (`legal_hold bool` on workspace/asset) blocks purge when set.

**Orphan reaping:** scheduled reconciliation lists bucket prefixes vs DB rows (sampled/full by prefix): objects without rows older than grace period → report, then delete; rows `ready` without objects → mark error + alert. This also catches presigned uploads never completed.

## 8. CDN rules (CONFIRMED)

- CDN fronts **only** `privacy_class='public'` assets (e.g. published brand logos, public campaign media the owner explicitly made public), via a dedicated public prefix/origin behaviour: `pub/w/{workspace_id}/b/{brand_id}/a/{asset_id}/...` copies or origin rules that refuse non-public prefixes (mechanism depends on provider, Q1 — the rule, not the mechanism, is confirmed: **CDN must be incapable of serving private/sensitive objects**, not merely unlikely to).
- Making an asset public is an explicit permissioned action (`assets.manage` + brand manage PROPOSED), audited; reverting to private purges CDN cache and removes public copy.
- Cache: long TTL + immutable keys (new asset = new URL); no signed-URL content through shared CDN cache.
- Custom domains per brand PROPOSED later; not Step 2–4.

## 9. Backup and recovery (CONFIRMED approach; targets PROPOSED)

- **Database:** automated PostgreSQL backups (provider PITR if managed DB, else scheduled `pg_dump`/WAL archiving) into `digitalroom-backups` (separate credentials, ideally separate account/region PROPOSED). PROPOSED targets: RPO ≤1 h (WAL) or ≤24 h (daily dump minimum), RTO ≤4 h — owner to confirm by plan/cost (Q2).
- **Objects:** bucket versioning on media (protects against accidental delete/overwrite) + lifecycle to expire noncurrent versions PROPOSED 30–90 days; cross-region replication PROPOSED for production media+backups when revenue justifies.
- **Restore drills:** scheduled restore-to-staging test PROPOSED quarterly; a backup never restored is assumed broken. Migration releases take a pre-migration backup ([DATABASE_DESIGN.md](DATABASE_DESIGN.md) §11).
- **Consistency note:** DB and object backups are point-in-time independently; restore procedure reconciles (assets whose objects postdate DB backup → error state + orphan report; never fabricate rows).

## 10. Quotas and cost controls (CONFIRMED mechanism; numbers PROPOSED)

- Per-workspace quotas: total stored bytes (originals+variants), asset count, per-file size cap, monthly generation/publishing counts (metered via `usage_records`). Checked at upload-session creation and generation/publishing creation; over-quota → `403 quota_exceeded` with usage detail (error code added to API catalogue).
- Usage accounting: `media_assets.byte_size` + variant sizes rolled up per workspace/brand (maintained counters + nightly reconciliation against bucket inventory by prefix).
- Cost controls: lifecycle tiering to infrequent-access/archive for old originals PROPOSED (with restore-latency warning in UI), variant regeneration instead of storing every size forever, export/backup expiry (§2, §7), egress awareness: CDN for public, signed URLs direct-to-storage for private (no proxying bytes through API servers), image format optimisation (WebP/AVIF variants).
- Abuse: per-user upload rate limits, scan pipeline (§4), quota hard stops; BYOK means AI provider spend is the workspace's, but DigitalRoom storage/egress is metered regardless.

## 11. V1 local-storage migration to S3 (Steps 2–3)

V1 prototypes store files locally (`../backend` etc.); absorption plan (CONFIRMED direction, detail at Step 2):

1. Inventory V1 files + DB references; classify privacy (human-model photos → `sensitive`, generated → `private`, brand/public → owner decision).
2. Create default workspace/brand backfill first ([DATABASE_DESIGN.md](DATABASE_DESIGN.md) §12) so keys can be minted with tenant prefixes.
3. Copy (not move) files to quarantine keys, run the §4 validation pipeline (checksum recorded, type sniffed), promote to media keys, write `media_assets` rows, update references.
4. Verify: counts + checksums + spot-open in V2 UI; orphan V1 files (no DB row) imported to quarantine for owner review, never auto-published.
5. Cutover, then retain V1 directory read-only for a rollback window (PROPOSED 30 days), then delete with owner confirmation.
6. Any V1 stored provider keys are **not** migrated as files/plaintext — re-entry or re-encryption per [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §12.

## 12. Security summary (detail: [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md))

Private buckets, TLS-only, encryption at rest, least-privilege per-bucket credentials rotated on schedule, presigned URLs short-lived and purpose-bound, no secrets in keys/logs, scan-before-ready, EXIF location stripping for served variants PROPOSED, audit on public-making, purge and export actions, separate backup credentials with immutability PROPOSED.

## 13. Data classification and handling matrix

| Class | Examples | Bucket | Serving | CDN | Signed-URL expiry | Purge |
|---|---|---|---|---|---|---|
| `sensitive` | Human-model reference photos, consent documents | media (private prefix) | Signed URL after brand+permission check | Never | ~5 min PROPOSED | Expedited on consent withdrawal |
| `private` | Generated images, drafts, product photos, documents | media | Signed URL | Never | ~60 min PROPOSED | Standard soft-delete → purge |
| `public` | Owner-published logos/campaign media | media + public prefix copy | CDN URL | Yes, only class allowed | n/a (public) | Unpublish purges CDN + copy |
| Export | Report CSV/XLSX/PDF, workspace data export | exports | Signed URL | Never | ~15 min PROPOSED | Lifecycle expiry |
| Backup | DB dumps, WAL, config snapshots | backups | Ops only, no API path | Never | n/a | Retention tiers §9 |
| Quarantine | Unvalidated uploads, provider downloads | quarantine | No client URL | Never | n/a | Lifecycle ≤7 days |

Classification is set at upload-session creation or generation time, stored on `media_assets.privacy_class`, and can only move `sensitive → private → public` through explicit permissioned actions (never automatically, never as a side effect of publishing — publishing copies bytes to the platform; it does not reclassify the DigitalRoom asset).

## 14. Local development and testing storage

- Local/dev uses MinIO (S3-compatible) in Docker or a filesystem-backed fake behind the same storage interface (PROPOSED; interface defined in [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)) so presigned-URL flows are exercised identically in dev, CI and production.
- Seed fixtures (sample brand assets, try-on inputs) are generated/imported through the real upload pipeline, not copied into buckets by hand — this keeps quarantine/validation code paths honest.
- CI uses ephemeral buckets/prefixes per run with lifecycle cleanup; tests assert purge verification and signed-URL expiry behaviour, not just happy-path upload.
- No production objects, credentials or signed URLs in dev/staging; staging media is synthetic or owner-approved copies with sensitive assets excluded.

## 15. Provider evaluation criteria (for Q1 decision)

When the owner picks the concrete S3-compatible provider, score on:
1. **Egress cost** — image-heavy product; R2-style zero-egress vs S3 egress pricing changes unit economics materially.
2. **CDN integration** — can the CDN be structurally restricted to the public prefix (§8 rule)?
3. **Presigned URL features** — content-length/type binding, multipart, range requests.
4. **Versioning, object lock, lifecycle tiering** — needed for §7/§9 as designed.
5. **Encryption options** — SSE-KMS availability and key custody.
6. **Region/latency** — primary user geography (Android-first audience) and data-residency expectations.
7. **S3 API fidelity** — avoid provider-specific APIs in application code; storage access goes through one internal interface so provider swap = config + copy job.
8. **Backup separation** — backups in a different account/provider than media PROPOSED for blast-radius control.

## 16. Operational runbook hooks (PROPOSED, Step 5 hardening)

- Dashboards/alerts: quarantine backlog age, `processing` stuck count, purge failures, orphan-reconciliation findings, bucket growth vs quota, signed-URL issuance anomalies, backup success + last restore-drill date.
- Runbooks: accidental public exposure (unpublish → CDN purge → rotate keys if needed → audit review), credential leak (revoke storage keys, re-issue, review access logs), provider outage (queue uploads/publishing, serve cached public CDN, status page), restore from backup (§9).
- Access logging on buckets (provider logs to a log bucket/prefix, retained PROPOSED 90 days) reviewed after any security incident; application audit remains the primary record.

## 17. Storage interface contract (application-facing)

Application and worker code never call provider SDKs directly; they use one internal storage interface (implementation in [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)) with operations:

| Operation | Used by | Notes |
|---|---|---|
| `presign_put(bucket, key, mime, max_bytes, expiry)` | API upload sessions | Binds content-type/length where provider supports |
| `presign_get(bucket, key, expiry, download_name)` | API serving/downloads | Short expiry per class (§6) |
| `head(bucket, key)` / `exists` | Completion check, purge verification | Size/checksum metadata |
| `copy(src, dst)` / `delete(bucket, key)` | Promotion quarantine→media, purge | Delete covers all versions when versioning on |
| `list_prefix(bucket, prefix)` | Orphan reconciliation, tenant export, purge verify | Paginated; prefix is always tenant-scoped |
| `put_bytes` / `get_bytes` (streaming) | Workers: provider downloads, variant writes, publishing fetch | Streaming only; no whole-file memory loads for large media |
| `multipart_*` | Large video uploads PROPOSED | Presigned parts + completion via API |

Contract rules: every call carries workspace/brand context for logging and quota attribution; errors are translated to domain errors (not raw provider exceptions) before reaching API responses; retries with backoff only on idempotent operations; checksums (SHA-256) computed on worker-handled bytes and stored on the asset row. This interface is what makes the Q1 provider decision reversible.

## 18. Open questions

- **Q1:** Concrete S3-compatible provider + region (AWS S3 vs Cloudflare R2 vs Backblaze B2 vs MinIO self-host) — drives CDN mechanism, egress cost, KMS/object-lock availability. Recommendation needed before Step 2 infra.
- **Q2:** Backup RPO/RTO targets and cross-region replication budget (§9).
- **Q3:** EXIF policy: strip location from variants only, or from originals at promotion (§4)?
- **Q4:** Retention periods: soft-delete 30 d, exports, noncurrent versions, consent-withdrawal purge SLA (§7).
- **Q5:** Quota numbers per plan and per-file caps (image/video) (§10) — needs plan definition.
- **Q6:** Video storage/transcoding provider when video lands (§5).

## 19. Related documents

[SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)
