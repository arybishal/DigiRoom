# Storage Architecture — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Phase | Step 1 — documentation only |
| Status legend | **CONFIRMED** · **PROPOSED** · **UNVERIFIED** |

Related: [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md)

---

## 1. Principles

1. **Object storage is the only home for image bytes.** PostgreSQL stores keys and
   metadata; the API never proxies bytes in the normal path (presigned URLs).
2. **Private by default.** No public buckets, no public URLs, no directory listing.
   Every read/write is a short-lived, single-object, single-method signed URL issued
   after authentication + ownership checks. Human reference photos are private user
   assets (CONFIRMED product rule).
3. **Provider storage is never our storage.** Provider result URLs expire
   (Replicate API outputs ~1 hour; FASHN CDN ~3 days; FASHN base64 ~60 min —
   research 2026-12-19). Workers download and persist results immediately.
4. **Originals are preserved** (post-validation, EXIF/GPS-stripped) so results can be
   regenerated and exports are full quality; derivatives are disposable and
   regenerable.
5. **Deletion actually deletes.** Soft-delete hides instantly; a purge job removes
   objects after the grace period; account deletion purges the user's whole prefix.

## 2. Technology choice (PROPOSED)

S3-compatible object storage: AWS S3, Cloudflare R2, or equivalent; MinIO for local
development. Selection criteria: presigned URL support, lifecycle rules, versioning,
egress pricing (image downloads dominate), region/data-residency, KMS integration
with the credential vault. Final vendor follows the hosting decision (open
question). Application code uses only the S3 API subset common to all three
(PUT/GET/HEAD/DELETE, presign, multipart) to stay portable.

Alternatives rejected: local disk on API servers (no horizontal scaling, backup
risk); database BLOBs (bloat, slow backups, no presigned direct upload); provider
CDNs as system of record (expiry, no ownership control).

## 3. Bucket and key layout (PROPOSED)

Two buckets (separation of trust and lifecycle):

| Bucket | Contents | Access |
|---|---|---|
| `…-quarantine` | Fresh uploads awaiting validation | Write via presigned PUT; read only by validation workers; short lifecycle |
| `…-media` | Validated originals, derivatives, results, exports | Signed GET/PUT only; versioning on |

Key layout inside `…-media` (keys are opaque; no user names/emails/filenames):

```
users/{user_id}/
  models/{human_model_id}/references/{image_id}/original.{ext}
  models/{human_model_id}/references/{image_id}/thumb.webp
  models/{human_model_id}/references/{image_id}/preview.webp
  products/{product_id}/references/{image_id}/original.{ext}
  products/{product_id}/references/{image_id}/thumb.webp
  products/{product_id}/references/{image_id}/preview.webp
  results/{job_id}/{result_id}/original.{ext}
  results/{job_id}/{result_id}/thumb.webp
  results/{job_id}/{result_id}/preview.webp
  avatar/original.{ext}
  exports/{export_id}.zip
quarantine bucket:
  uploads/{user_id}/{upload_session_id}/original.{ext}
```

Rules:

- `media/` module is the only code that builds keys
  ([BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) §4); keys stored in DB rows
  (`storage_key`, `derivatives` map) are authoritative — layout changes never break
  old rows.
- Original filename from the user's device is never used in a key (privacy +
  collision + path-injection safety); it may be kept as display metadata only if
  product decides, default: not stored.
- Extension reflects the **sniffed** format after validation, not the declared one.
- User prefix enables account-deletion purge and per-user storage accounting by
  prefix scan / inventory reports.

## 4. Upload pipeline (storage view)

Full flow: [API_SPECIFICATION.md](API_SPECIFICATION.md) §5. Storage-relevant steps:

1. API creates `upload_sessions` row + presigned PUT into **quarantine** bucket
   (PROPOSED expiry ≤15 min, content-length range condition where the vendor
   supports it, single key).
2. Client uploads directly (multipart for large files, PROPOSED threshold 8 MiB;
   Android WorkManager handles retries/resume).
3. Completion → validation worker reads from quarantine: format sniffing, full
   decode, dimension/size limits, malware scan, EXIF/GPS strip, checksum
   (SHA-256). Failure ⇒ asset `rejected` with reason; quarantine object deleted.
4. Success ⇒ copy validated original to `…-media` final key, generate derivatives,
   update DB row (`storage_key`, `derivatives`, dimensions, checksum), delete
   quarantine object, mark `ready`.
5. Abandoned sessions: lifecycle rule + reaper delete quarantine objects after
   PROPOSED 24 h; session row marked `expired`.

Why quarantine: unvalidated bytes never sit in the media bucket, never get signed
GET URLs for clients, and are invisible to every read path until proven safe.

## 5. Derivatives (PROPOSED set; detail in IMAGE_PROCESSING.md)

| Derivative | Purpose | PROPOSED spec |
|---|---|---|
| `thumb.webp` | Lists/grids (Home, Gallery, libraries) | ≤400 px long edge, WebP quality ~80 |
| `preview.webp` | Detail/compare views | ≤1280 px long edge, WebP quality ~85 |
| `original` | Generation input, export, download | validated original (EXIF-stripped), untouched pixels otherwise |

- Derivatives are generated by media workers, stored beside the original, and are
  **regenerable**: loss/corruption is fixed by re-running the derivative job from
  the original; they are excluded from backup-criticality.
- Provider-ready variants (resize/re-encode to a provider's input limits, e.g.
  FASHN Try-On Max ≤30 MiB / aspect bounds) are produced at job execution time,
  cached briefly if reused, and are not part of the permanent derivative set.
- Format policy: WebP derivatives for bandwidth on budget devices/networks;
  originals keep their validated format (JPEG/PNG/WebP; HEIC handling decided in
  [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md)).

## 6. Download / serving

- Clients receive signed GET URLs (PROPOSED ≤15 min) for thumbnails/previews in
  list/detail responses, and on-demand signed URLs for original download/export.
- URLs are capabilities: never logged, never embedded in analytics, never persisted
  by clients beyond the session (clients cache image bytes keyed by asset id, not
  by URL — see [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md)).
- Optional later: private CDN with signed cookies/URLs in front of derivatives if
  egress/latency demands; originals stay direct-from-storage. CDN must not cache
  beyond signed-URL expiry or across users.
- Provider input delivery: workers give providers short-lived signed GET URLs
  (FASHN recommends short-lived signed URLs; base64 for sensitive photos is their
  suggested hybrid) or base64 where the adapter requires it. Signed URL lifetime
  must cover provider queue+processing time (PROPOSED 2 h for provider inputs,
  single object, GET only) — longer than client URLs, still bounded, and recorded
  in the job audit detail (without the URL itself).

## 7. Lifecycle, retention, deletion

| Object class | Retention (PROPOSED, owner to confirm) |
|---|---|
| Quarantine uploads | Delete on validation outcome; hard-expire ≤24 h |
| Reference originals + derivatives | While parent model/product exists; soft-delete grace 30 days, then purge |
| Result originals + derivatives | While result exists; soft-delete grace 30 days, then purge |
| Exports (ZIP) | Auto-delete 7 days after creation |
| Provider-ready temp variants | ≤24 h |
| Account deletion | Entire `users/{user_id}/` prefix purged after grace period; purge verified by prefix listing = empty |
| Backups/versioning | Versioning on `…-media` protects against accidental overwrite/delete; noncurrent versions expire PROPOSED 30 days |

Deletion mechanics:

- Soft-delete (DB `deleted_at`) hides assets immediately from all APIs.
- Purge worker deletes objects + derivative keys, then hard-deletes rows; failures
  retry with alerting (a failed purge is a privacy incident, not a warning).
- Legal hold / retention exceptions, if ever required, need explicit design +
  legal review; none assumed in v1.
- Provider-side retention is outside our control and differs per provider
  (FASHN request records are not auto-deleted and have no deletion endpoint;
  Replicate API data auto-removes ~1 h; Gemini/OpenAI policies differ by tier).
  The app must disclose this per provider before key entry / first generation —
  see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) and consent records in
  [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §7.2. We never promise deletion we
  cannot perform.

## 8. Quotas and cost controls (PROPOSED)

- Per-user storage quota (bytes + asset count) enforced at upload-session creation;
  usage computed from DB `size_bytes` sums (originals + derivatives), reconciled
  periodically against storage inventory.
- Upload size cap PROPOSED 30 MiB per original (aligns with strictest researched
  provider input limit; product may lower it for cost).
- Egress awareness: derivatives-first serving, WebP, client caching; original
  downloads are explicit user actions.
- Orphan reconciliation job: DB keys vs bucket inventory — orphans older than
  grace are deleted; DB rows pointing at missing objects raise alerts.

## 9. Backup and recovery

- Versioning + lifecycle (above) guard against accidental deletion/overwrite.
- Cross-region replication: post-launch cost decision (open question); until then,
  bucket-level backup/export schedule PROPOSED weekly inventory + originals sync
  to a second bucket/region if budget allows.
- Restore priority: originals and results first; derivatives regenerated.
- Database backups and storage must be restorable to a consistent point: DB rows
  reference keys; versioning timestamps allow aligning restores. Restore drill
  before launch ([SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §9.2).
- KEK loss does not affect stored images (only BYOK credentials) — separate
  failure domains by design.

## 10. Security controls summary

- Buckets private; block-public-access on; bucket policies deny non-TLS and
  non-service identities; presigned URLs are the only client path.
- Server-side encryption at rest (vendor-managed keys minimum; customer-managed
  KMS if hosting choice supports it — PROPOSED).
- Signed URLs: short-lived, single-object, single-method; upload URLs also
  size-bounded where supported.
- Validation before visibility (quarantine), EXIF/GPS stripping, malware scanning,
  format sniffing — [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md).
- Access logging on buckets (without signed-URL query strings in our log pipeline).
- No user-identifying data in keys, object metadata, or derivative EXIF.

## 11. Open questions

1. Storage vendor + region (egress cost, residency, KMS) — follows hosting choice.
2. Grace periods (30-day purge, export 7-day) and per-user quotas / free-tier size.
3. HEIC/HEIF: accept + convert server-side, or require client conversion?
4. Private CDN for derivatives at launch or later?
5. Cross-region replication budget vs RPO target.
