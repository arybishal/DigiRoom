# API Specification — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 (API version `v1`) |
| Date | 2026-12-19 |
| Phase | Step 1 — contract specification only; no implementation |
| Style | REST + JSON over HTTPS; OpenAPI generated from backend schemas |

Related: [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)

> **Scope rule:** this document specifies **our** API only. Provider endpoints are
> documented in [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) /
> [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) and are never exposed to
> clients. No provider endpoint, model, or price is invented here.

---

## 1. Conventions

- **Base:** `https://api.<domain>/v1` (domain TBD). All paths below are relative to
  `/v1`. Breaking changes require `/v2`; additive changes stay in `/v1`.
- **Auth:** `Authorization: Bearer <access_token>` on every endpoint except
  register/login/refresh, health, and provider webhook receivers. Token model:
  [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §6.1 (PROPOSED JWT + rotating
  refresh). Web transport differences: [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md).
- **IDs:** UUIDs. **Timestamps:** RFC 3339 UTC. **Enums:** `snake_case` strings.
- **Request ID:** client may send `X-Request-Id`; server always returns one and
  includes it in error bodies for support.
- **Idempotency:** mutating job/provider endpoints accept `Idempotency-Key`
  (client-generated UUID). Same user + key + identical payload ⇒ original response;
  same key + different payload ⇒ `409 idempotency_conflict`. Keys retained ≥24 h.
- **Pagination:** cursor-based on all list endpoints:
  `?limit=20&cursor=<opaque>` (limit default 20, max 100). Response envelope:
  `{ "items": [...], "next_cursor": "…" | null }`. Cursors are opaque; clients must
  not parse them.
- **Filtering/sorting:** explicit allow-listed query params per endpoint; unknown
  params are ignored, invalid values return `422`.
- **Image bytes** never travel in JSON. Uploads/downloads use presigned storage URLs
  (§5). Base64 image payloads in API requests are **not supported** (mobile memory,
  log-safety, and retry cost all argue against it).
- **OpenAPI rule:** the backend generates OpenAPI from its schemas; the generated
  document is committed as a snapshot and CI fails on unreviewed drift. Android/web
  clients generate typed models from it. This markdown is the human contract; if
  they disagree, the reviewed OpenAPI snapshot wins and this file is corrected.

## 2. Error format

```json
{
  "error": {
    "code": "credential_invalid",
    "message": "The FASHN AI key was rejected. Check the key and try again.",
    "details": { "provider": "fashn" },
    "request_id": "req_01J…"
  }
}
```

| HTTP | `code` examples | Meaning |
|---|---|---|
| 400 | `validation_failed` | Malformed request |
| 401 | `unauthenticated`, `token_expired` | Missing/expired access token |
| 403 | `forbidden`, `quota_exceeded` | Authenticated but not allowed / quota |
| 404 | `not_found` | Missing **or owned by another user** (no existence leak) |
| 409 | `conflict`, `idempotency_conflict`, `job_not_cancellable` | State conflict |
| 413 | `file_too_large` | Declared upload exceeds limit |
| 415 | `unsupported_media_type` | Declared format not accepted |
| 422 | `validation_failed`, `capability_unsupported` | Semantically invalid (fields in `details.fields`) |
| 429 | `rate_limited` (+ `Retry-After` header) | Our rate limits |
| 500 | `internal_error` | Generic; `request_id` is the support reference |
| 503 | `service_unavailable` | Maintenance/dependency outage |

Generation failures after acceptance are **not** HTTP errors: the job resource
carries `status: "failed"` + `error_code` from the taxonomy in
[SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §8. Error messages never contain
API keys, signed URLs, stack traces, SQL, or raw provider payloads.

## 3. Endpoint catalogue

Auth column: **P** = public, **U** = user access token, **W** = webhook (provider
authenticity check, no user token).

### 3.1 Auth & account

| Method | Path | Purpose | Auth |
|---|---|---|---|
| POST | `/auth/register` | Create account (email+password) | P |
| POST | `/auth/login` | Email+password → access + refresh tokens | P |
| POST | `/auth/refresh` | Rotate refresh token → new token pair | P (refresh token) |
| POST | `/auth/logout` | Revoke refresh token (this device) | U |
| POST | `/auth/social` | Google/Apple identity token → session (PROPOSED) | P |
| POST | `/auth/password/forgot` | Request reset email | P |
| POST | `/auth/password/reset` | Reset with emailed token | P |
| GET | `/me` | Current user profile | U |
| PATCH | `/me` | Update display name, locale, avatar reference | U |
| GET | `/me/preferences` | Generation/storage/privacy preferences | U |
| PUT | `/me/preferences` | Replace preferences | U |
| POST | `/me/export` | Request data export (async; download link when ready) | U |
| DELETE | `/me` | Request account deletion (grace period, then purge) | U |
| GET | `/health/live` · `/health/ready` | Liveness/readiness (no user data) | P |

### 3.2 Home

| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/home` | Dashboard aggregate: recent projects, recent generations, stats, connected providers, library counts | U |

One aggregate call keeps the Android home screen to a single request on slow
networks; it contains summaries only (full resources via their own endpoints).

### 3.3 Model Studio

| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/human-models` | List (cursor; `?search=`, `?gender=`, `?framing=`) | U |
| POST | `/human-models` | Create model (metadata; images attached via uploads) | U |
| GET | `/human-models/{id}` | Model + reference images | U |
| PATCH | `/human-models/{id}` | Rename, description, metadata, primary image | U |
| DELETE | `/human-models/{id}` | Soft-delete model + references | U |
| POST | `/human-models/{id}/reference-images` | Attach completed upload as reference | U |
| PATCH | `/human-models/{id}/reference-images/{image_id}` | Framing, sort order | U |
| DELETE | `/human-models/{id}/reference-images/{image_id}` | Remove reference (soft-delete) | U |

### 3.4 Product Studio

| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/products` | List (cursor; `?search=`, `?category=`, `?wearable=`) | U |
| POST | `/products` | Create product (name, category, colour, description) | U |
| GET | `/products/{id}` | Product + reference images | U |
| PATCH | `/products/{id}` | Update metadata / primary image | U |
| DELETE | `/products/{id}` | Soft-delete | U |
| POST | `/products/{id}/reference-images` | Attach completed upload | U |
| PATCH | `/products/{id}/reference-images/{image_id}` | View (front/back/side), sort order | U |
| DELETE | `/products/{id}/reference-images/{image_id}` | Remove reference | U |

Categories are the CONFIRMED enum in [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §5.3.

### 3.5 Uploads

| Method | Path | Purpose | Auth |
|---|---|---|---|
| POST | `/uploads` | Create upload session → presigned PUT URL + constraints | U |
| POST | `/uploads/{id}/complete` | Confirm bytes uploaded → validation starts | U |
| GET | `/uploads/{id}` | Session/validation status | U |
| DELETE | `/uploads/{id}` | Abandon session (object reaped) | U |

Flow and rules: §5.

### 3.6 AI Provider Manager (BYOK)

| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/providers` | Catalogue: providers, honest capability summary, privacy summary, key help URL | U |
| GET | `/providers/{slug}/models` | Models + task types, lifecycle, capabilities, pricing-for-estimation | U |
| GET | `/credentials` | My credentials (metadata only: provider, label, last4, status, enabled, default) | U |
| POST | `/credentials` | Add credential (provider + API key, sent once, encrypted server-side) | U |
| PATCH | `/credentials/{id}` | Label, enabled, default flag | U |
| DELETE | `/credentials/{id}` | Remove credential (ciphertext destroyed immediately) | U |
| POST | `/credentials/{id}/test` | Test connection (async-safe; returns status) | U |
| GET | `/credentials/{id}/usage` | Usage summary for this credential (from `usage_records`) | U |

**There is no endpoint that returns a stored API key** — not masked-beyond-last4,
not to the owner, not to admins. Re-entry is the only recovery path.

### 3.7 Generation (Try-On Studio)

| Method | Path | Purpose | Auth |
|---|---|---|---|
| POST | `/generation-jobs/estimate` | Pre-flight: capability check + estimated cost, no job created | U |
| POST | `/generation-jobs` | Create job → `202` + job resource | U |
| GET | `/generation-jobs` | History (cursor; `?status=`, `?project_id=`, `?provider=`) | U |
| GET | `/generation-jobs/{id}` | Job status, progress stage, error, results when done | U |
| POST | `/generation-jobs/{id}/cancel` | Request cancellation | U |
| POST | `/generation-jobs/{id}/regenerate` | New job with same inputs/settings (new idempotency key) | U |
| GET | `/generation-settings` | Saved presets | U |
| POST | `/generation-settings` | Create preset | U |
| PATCH / DELETE | `/generation-settings/{id}` | Update / delete preset | U |

### 3.8 Gallery & projects

| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/gallery` | Results (cursor; `?search=`, `?project_id=`, `?human_model_id=`, `?product_id=`, `?favourite=`, `?provider=`) | U |
| GET | `/gallery/{result_id}` | Result detail + job metadata + compare inputs | U |
| PATCH | `/gallery/{result_id}` | Favourite flag, project assignment | U |
| DELETE | `/gallery/{result_id}` | Soft-delete result | U |
| POST | `/gallery/{result_id}/download-url` | Short-lived signed download URL (original) | U |
| GET | `/projects` | List projects | U |
| POST | `/projects` | Create project | U |
| GET / PATCH / DELETE | `/projects/{id}` | Project detail / update / soft-delete | U |

### 3.9 Webhooks (provider → us)

| Method | Path | Purpose | Auth |
|---|---|---|---|
| POST | `/webhooks/providers/{slug}` | Provider completion/failure notifications | W |

Rules: authenticity verified per provider mechanism where supported (shared secret
in URL path/header or signature — adapter-defined); unknown/duplicate events are
acknowledged idempotently; payload triggers a worker status re-fetch, never direct
state writes from payload contents; response is fast `200` with no user data.
Webhook URLs contain an unguessable per-deployment secret segment (PROPOSED) and
are never returned to clients.

## 4. Key resource shapes (specification-level)

### 4.1 Create generation job — request

```json
{
  "task_type": "garment_virtual_try_on",
  "provider": "fashn",
  "model_key": "tryon-max",
  "credential_id": "uuid",
  "human_model_id": "uuid",
  "product_id": "uuid",
  "project_id": "uuid | null",
  "human_reference_image_id": "uuid",
  "product_reference_image_ids": ["uuid"],
  "instruction": "tuck in the shirt, plain studio backdrop",
  "params": {
    "quality": "high",
    "aspect_ratio": "3:4",
    "num_images": 1,
    "category": "tops",
    "seed": null
  }
}
```

Rules:

- `params` are **provider-neutral**; adapters translate to provider parameters and
  reject/ignore nothing silently — unsupported combinations fail pre-flight with
  `capability_unsupported` and field detail (estimate endpoint shares this logic).
- Required inputs vary by `task_type` (e.g. Product-to-Model needs no human model;
  Background Editing needs one image + instruction). The capability registry is the
  authority; clients build forms from `GET /providers/{slug}/models` capabilities.
- Ownership of every referenced asset/credential is checked server-side; foreign
  IDs return `404`.

### 4.2 Generation job — response

```json
{
  "id": "uuid",
  "task_type": "garment_virtual_try_on",
  "provider": "fashn",
  "model_key": "tryon-max",
  "status": "provider_waiting",
  "status_detail": "Generating try-on",
  "human_model": { "id": "uuid", "name": "Aarushi" },
  "product": { "id": "uuid", "name": "Linen shirt" },
  "params": { "quality": "high", "aspect_ratio": "3:4", "num_images": 1 },
  "estimated_cost": { "amount": "0.15", "unit": "usd", "is_estimate": true },
  "actual_cost": null,
  "error": null,
  "results": [],
  "created_at": "2026-12-19T08:00:00Z",
  "finished_at": null
}
```

On `succeeded`, `results[]` contains result summaries with signed preview URLs
(short-lived; clients refresh via job/gallery GET, never persist URLs). On
`failed`, `error: { "code": "…", "message": "…" }` uses the normalised taxonomy.
Polling guidance: clients poll `GET /generation-jobs/{id}` with backoff
(PROPOSED 2 s → 5 s → 10 s cap) and stop on terminal states; `Retry-After` /
cache headers may tune this server-side later. Push notification, if adopted,
supplements — never replaces — polling correctness.

### 4.3 Credential — response (metadata only)

```json
{
  "id": "uuid",
  "provider": "fashn",
  "label": "My FASHN key",
  "key_last4": "8f2a",
  "status": "valid",
  "is_enabled": true,
  "is_default": true,
  "last_tested_at": "2026-12-19T08:00:00Z",
  "last_used_at": null,
  "created_at": "2026-12-19T07:59:00Z"
}
```

### 4.4 Estimate — response

```json
{
  "supported": true,
  "warnings": ["Garment category 'shoes' requires a model with wearable-accessory support"],
  "estimated_cost": { "amount": "0.15", "unit": "usd", "is_estimate": true,
                      "basis": "2 credits × $0.075 (FASHN on-demand, verified 2026-12-19)" },
  "estimated_duration_seconds": { "min": 10, "max": 60 }
}
```

Estimates must show their basis and verification date where pricing is
provider-published; compute-billed models return a range labelled approximate.

## 5. Upload flow contract

1. `POST /uploads` with `{ purpose, declared_format, declared_size_bytes }` →
   `201 { upload_id, put_url, expires_at, max_size_bytes, accepted_formats }`.
   Quota and declared constraints checked here (`413`/`415` early).
2. Client `PUT`s bytes directly to `put_url` (presigned, single object, ≤15 min).
   Android uses WorkManager for reliability
   ([ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md)).
3. `POST /uploads/{id}/complete` → server verifies object exists/size, enqueues
   validation (format sniffing, decode, EXIF strip, derivatives, malware scan).
4. Client polls `GET /uploads/{id}` or the parent resource until the attached
   reference image is `ready` or `rejected` (with reason code). Only `ready`
   assets are selectable for generation.
5. Abandoned sessions expire; objects are reaped
   ([STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)).

Accepted input formats/limits are product policy (PROPOSED: JPEG/PNG/WebP/HEIC
converted client- or server-side, ≤30 MiB original — aligned to the strictest
researched provider input limit) finalised in
[IMAGE_PROCESSING.md](IMAGE_PROCESSING.md). Provider-specific limits are enforced
again at job pre-flight against the chosen model.

## 6. Rate limits (PROPOSED defaults; `429` + `Retry-After`)

| Endpoint group | Limit |
|---|---|
| `/auth/*` | per-IP + per-account strict limits with backoff |
| `POST /uploads` | per-user concurrency + daily bytes |
| `POST /generation-jobs` | per-user concurrent active jobs (PROPOSED 3); provider concurrency handled server-side per credential |
| `POST /credentials/{id}/test` | PROPOSED 10/hour/credential |
| General reads | generous per-user bucket; polling endpoints tuned for §4.2 cadence |

## 7. Versioning and compatibility

- Additive fields/endpoints: allowed in `v1`; clients must ignore unknown fields.
- Removing/renaming fields, changing enum meanings, or tightening validation:
  breaking → `v2` with a deprecation window for `v1` (mobile clients update slowly;
  PROPOSED minimum 6 months overlap).
- Minimum supported app version is enforced via a response header / `426` with
  upgrade messaging only for security-critical breaks (PROPOSED).

## 8. Open questions

1. Final domain + whether API and web share an origin (affects cookie/CORS design).
2. Social sign-in in v1 (`/auth/social`) or email-only first?
3. Push notifications (FCM/APNs) alongside polling — needs device-token endpoints.
4. Export format for `/me/export` (ZIP of images + JSON metadata PROPOSED).
5. Public/share links for results — excluded from v1 (privacy); revisit with
   explicit consent design if demanded.
