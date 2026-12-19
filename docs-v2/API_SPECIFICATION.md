# DigitalRoom — API Specification (Blueprint V2)

- **Product:** DigitalRoom — AI Digital Marketing Operating System (expanding the AI Virtual Try-On Studio)
- **Date:** 2026-12-19
- **Status:** Blueprint V2, Step 1 (documentation only; contract-level — representative shapes, not every field)
- **Style (CONFIRMED):** Versioned REST over HTTPS, JSON, OpenAPI as the contract; shared FastAPI backend serving Android (Kotlin/Compose, first) and web (Next.js/TypeScript). See [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md), [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md), [DATABASE_DESIGN.md](DATABASE_DESIGN.md).
- **Sibling documents:** [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md) · [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)

> **CONFIRMED** = decided contract. **PROPOSED** = recommendation awaiting owner approval.

---

## 1. Non-negotiable rules (CONFIRMED)

1. **No endpoint ever returns a stored secret.** AI credentials and integration tokens are write-only: responses expose `last4`, `fingerprint`, `scopes`, `expires_at`, `status` — never ciphertext, wrapped keys, plaintext, or a "reveal" operation. There is no reveal endpoint, for any role, including workspace owner.
2. **Publishing requires permission + policy.** Every publishing endpoint checks the caller's permission (`content.publish` or stricter), brand access, and the resolved publishing policy (manual / approval / automatic). Approval-policy targets cannot be published by API call alone — they transition only via an approved `approval_request` bound to the payload fingerprint (see [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §7.8, [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md)).
3. **Tenant isolation in every response.** Cross-workspace or ungranted-brand resource IDs return `404 not_found`, never `403` (no existence leak). `403` is reserved for "you can see this scope but lack the permission".
4. **OpenAPI is the contract.** The FastAPI-generated OpenAPI document is versioned in-repo, reviewed in PRs, and used to generate the Android and web clients. Hand-written client models that drift from OpenAPI are a defect. Breaking changes follow §12.
5. **Idempotency where retry is expected.** Creates that start work (generation, publishing, workflow execution, exports) and all publishing calls accept `Idempotency-Key`; semantics in §7.
6. **External IDs are confirmed facts.** Responses expose `external_id`/`external_url` only after provider confirmation; before that they are `null` with a status explaining why.

## 2. Base, versioning, and context scoping

- Base path: `/v1/...` (CONFIRMED). Health/meta outside versioning: `GET /healthz`, `GET /readyz` (no auth, no tenant data).
- **Workspace/brand scoping decision (CONFIRMED): path scoping for workspace, explicit brand context per resource.**
  - Workspace-scoped resources live under `/v1/workspaces/{workspace_id}/...`.
  - Brand-owned resources are nested one level more where the brand is the natural parent: `/v1/workspaces/{workspace_id}/brands/{brand_id}/...` for brand settings, voice, guidelines, products, social accounts, WordPress sites.
  - High-volume cross-brand resources (content, assets, jobs, calendar, campaigns) live at workspace level with a **required** `brand_id` in create bodies and an optional `?brand_id=` filter on lists (still permission-filtered to granted brands). Rationale: dashboard/calendar/campaign views span brands; forcing brand into every path would make cross-brand lists N requests. The database scope columns and checks are identical either way ([DATABASE_DESIGN.md](DATABASE_DESIGN.md) §13).
  - No `X-Workspace-Id`/`X-Brand-Id` headers as authority: headers are too easy for clients to forget or spoof across screens. Path + body are explicit and appear in logs/audit. (PROPOSED exception: none.)
- IDs in paths are UUIDs. Slugs are accepted only where documented (public tracking-link redirect, §9.14).
- Content type `application/json; charset=utf-8`; timestamps RFC 3339 UTC (`2026-12-19T08:30:00Z`) plus a sibling `timezone` IANA field wherever wall-clock intent matters (scheduling). Dates `YYYY-MM-DD`.

## 3. Authentication (CONFIRMED shape; detail in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md))

- **Access token:** short-lived JWT (PROPOSED 15 min), `Authorization: Bearer <token>`. Claims: `sub` (user id), `exp`, `iat`, `jti`; workspace/brand permissions are **not** baked into the token (they change too often) — resolved server-side per request.
- **Refresh token:** rotating, hashed at rest (`refresh_tokens`), delivered as `HttpOnly; Secure; SameSite` cookie on web and via secure storage on Android (PROPOSED platform specifics in security doc). Reuse of a rotated token revokes the family.
- Auth endpoints:

| Method & path | Purpose | Auth |
|---|---|---|
| `POST /v1/auth/register` | Create account (email + password); sends verification | none |
| `POST /v1/auth/login` | Email/password login → access + refresh | none |
| `POST /v1/auth/refresh` | Rotate refresh → new access (+ new refresh) | refresh |
| `POST /v1/auth/logout` | Revoke current refresh family | bearer/refresh |
| `POST /v1/auth/logout-all` | Revoke all sessions | bearer |
| `POST /v1/auth/verify-email` | Confirm email token | none (token) |
| `POST /v1/auth/forgot-password` | Request reset email (always 202, no enumeration) | none |
| `POST /v1/auth/reset-password` | Reset with token; revokes all refresh families | none (token) |
| `GET /v1/auth/me` | Current user + workspace memberships summary | bearer |
| `PATCH /v1/auth/me` | Display name, preferences entry point | bearer |
| `GET /v1/auth/sessions` | List own sessions (device label, created, last used) | bearer |
| `DELETE /v1/auth/sessions/{id}` | Revoke one session | bearer |

- OAuth sign-in (Google etc.) PROPOSED as additional `/v1/auth/oauth/{provider}/start|callback`; not in Step 2 core unless owner prioritises.
- Login/registration/reset are rate-limited per IP + per account (§10) and return generic errors (no account enumeration).

## 4. Authorisation model in the API

- Permission keys (seeded catalogue, [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §7.1) are checked server-side per endpoint; the resource map (§9) lists the minimum permission per operation. Representative keys: `workspace.manage`, `members.manage`, `brands.manage`, `brands.access_all`, `content.create`, `content.edit`, `content.publish`, `content.approve`, `assets.manage`, `credentials.manage`, `integrations.manage`, `campaigns.manage`, `seo.manage`, `research.manage`, `automation.manage`, `analytics.view`, `billing.view` (PROPOSED final catalogue at Step 2).
- Brand access: caller must hold a `brand_member_access` grant for the brand (or `brands.access_all`) at the required level (view < edit < publish < manage) in addition to the workspace permission.
- `GET /v1/workspaces/{id}/me/permissions` returns the caller's effective permissions + brand grants so clients can hide UI — **UI hiding is never the enforcement**; the server re-checks everything.

## 5. Pagination, filtering, sorting (CONFIRMED)

- **Cursor pagination** on all list endpoints: `?limit=50&cursor=<opaque>`. Default `limit=50`, max `200`. Response envelope:

```json
{ "data": [ ... ], "page": { "next_cursor": "eyJ...", "has_more": true, "limit": 50 } }
```

- Cursors encode `(created_at, id)` (or the endpoint's sort key + id), are opaque, signed PROPOSED, and invalid cursors return `400 invalid_cursor`. Offset pagination is not offered (unstable under inserts, slow at depth).
- **Filtering:** explicit query params per resource (documented in OpenAPI), e.g. `?brand_id=&status=draft&content_type=article&created_after=&created_before=&q=` (name/title search). Unknown filter params → `400` (fail loud, don't silently ignore).
- **Sorting:** `?sort=-created_at` / `?sort=title` from a per-endpoint allowlist; default `-created_at`. Non-allowlisted sort → `400`.
- Single-resource responses return the resource object directly (no envelope); creates return `201` + `Location`.

## 6. Errors (CONFIRMED)

Uniform envelope; HTTP status carries the class, `code` carries the machine-readable reason:

```json
{
  "error": {
    "code": "validation_error",
    "message": "Human-readable summary safe to show in UI.",
    "details": [ { "field": "title", "issue": "required" } ],
    "request_id": "req_01J..."
  }
}
```

| HTTP | `code` examples | Meaning |
|---|---|---|
| 400 | `validation_error`, `invalid_cursor`, `invalid_filter` | Malformed/invalid input |
| 401 | `unauthenticated`, `token_expired` | Missing/expired access token (client refreshes once, then re-login) |
| 403 | `permission_denied`, `brand_access_denied`, `approval_required`, `policy_violation` | Authenticated but not allowed in this scope/policy |
| 404 | `not_found` | Missing **or** outside caller's tenant/brand scope |
| 409 | `conflict`, `version_conflict`, `idempotency_conflict`, `duplicate_external_account` | State/version/idempotency conflicts |
| 410 | `gone` | Purged/expired export or link |
| 422 | `unprocessable` | Semantically invalid (e.g. publish payload fails platform constraints) with `details` per field/rule |
| 429 | `rate_limited` | See §10; `Retry-After` header |
| 502/503 | `provider_error`, `provider_unavailable`, `integration_expired` | Upstream AI/social/WP failure; `details` carries redacted provider code, never tokens |
| 500 | `internal_error` | Bug; `request_id` is the support handle; no stack traces |

- `request_id` on every response (`X-Request-Id` header + error body), propagated to logs/audit.
- Provider errors are translated, never proxied raw (raw bodies may contain keys/URLs with tokens).

## 7. Idempotency and optimistic concurrency (CONFIRMED)

- `Idempotency-Key: <client-generated UUID>` header accepted (and **required** PROPOSED for publishing creates) on: generation job creation, publishing job creation/publish-now, workflow execution start, report export creation, asset upload session creation.
- Semantics: same workspace + same key + same payload fingerprint → original response/resource (no second job, no second post). Same key + different payload → `409 idempotency_conflict`. Keys retained ≥24 h (job rows retain them for the job's life).
- **Optimistic concurrency:** `content_documents`, `writing_rules`, `automation_workflows`, `brands`, `campaigns` return `ETag: "<version>"`; updates accept `If-Match: "<version>"`. Mismatch → `409 version_conflict` with current version in `details`. Clients (especially the content editor) must handle this; last-write-wins is not offered for documents/rules/workflows.

## 8. File upload and download flow (CONFIRMED; detail [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md))

Bytes never pass through the API server for large files:

1. `POST /v1/workspaces/{id}/assets/upload-sessions` — body: `brand_id`, `filename`, `mime_type`, `byte_size`, `checksum_sha256` (optional), `privacy_class`, `purpose`. Server validates type/size/quota, creates `media_assets` row in `quarantine`, returns `{ asset_id, upload_url (presigned PUT, short expiry), required_headers, expires_at }`.
2. Client `PUT`s bytes directly to object storage.
3. `POST /v1/workspaces/{id}/assets/{asset_id}/complete` — server verifies object exists, size/checksum match, runs validation/scan pipeline asynchronously; asset transitions `quarantine → processing → ready|rejected`.
4. `GET .../assets/{asset_id}` polls status; `ready` assets include variant list with **signed, expiring** URLs (never permanent public URLs for private/sensitive assets).
5. Downloads: `GET .../assets/{asset_id}/download` → `302` to short-lived signed URL after permission + brand check, or JSON `{ url, expires_at }` when `?format=json` (Android preference PROPOSED).

Multipart/resumable uploads for large video PROPOSED (presigned multipart) when video lands; Step 2/3 single-PUT with documented size caps.

## 9. Resource map by module

Conventions: `W = /v1/workspaces/{workspace_id}`, `B = {W}/brands/{brand_id}`. "Role" = minimum permission (+ brand grant where brand-scoped). CRUD shorthand: `GET list / POST create / GET one / PATCH / DELETE (soft)` unless noted. All lists use §5; all creates that start work use §7.

### 9.1 Identity, workspaces, members, brands (modules: brands, dashboard shell)
| Method & path | Purpose | Permission |
|---|---|---|
| `POST /v1/workspaces` · `GET /v1/workspaces` | Create / list my workspaces | bearer |
| `GET/PATCH/DELETE {W}` | Workspace detail/settings/archive | `workspace.manage` (PATCH/DELETE) |
| `GET {W}/me/permissions` | Effective permissions + brand grants | member |
| `GET/POST {W}/members` · `PATCH/DELETE {W}/members/{member_id}` | List, invite, change roles, remove | `members.manage` |
| `GET {W}/roles` · `POST/PATCH/DELETE {W}/roles/{id}` | System + custom roles (custom PROPOSED Step 4+) | `members.manage` |
| `GET {W}/permissions` | Permission catalogue | member |
| `POST/PATCH/DELETE {B}/access` (+ list) | Brand grants (`brand_member_access`) | `brands.manage` |
| `GET/POST {W}/brands` · `GET/PATCH/DELETE {B}` | Brands CRUD (ETag on PATCH) | `brands.manage` (write) |
| `CRUD {B}/guidelines` · `CRUD {B}/voice-profiles` · `CRUD {B}/websites` | Brand identity | `brands.manage` |
| `GET/POST/DELETE {B}/brand-assets` | Curated brand assets (logo etc.) | `brands.manage` |
| `CRUD {B}/products` · `POST/DELETE {B}/products/{id}/reference-images` | Products + reference images | `content.edit` |
| `GET {W}/audit-logs?entity_type=&entity_id=` | Audit trail (read-only) | `workspace.manage` |
| `GET/PATCH /v1/me/preferences` | Locale/timezone/theme/notification prefs | bearer |

### 9.2 AI providers, credentials, models (BYOK)
| Method & path | Purpose | Permission |
|---|---|---|
| `GET /v1/ai/providers` · `GET /v1/ai/models?provider=&capability=` | Catalogues (FASHN/Gemini/OpenAI/Replicate…) | bearer |
| `GET/POST {W}/ai/credentials` | List (masked) / add BYOK credential (write-only secret) | `credentials.manage` |
| `GET/PATCH/DELETE {W}/ai/credentials/{id}` | Masked detail, relabel/restrict brand, revoke+destroy | `credentials.manage` |
| `POST {W}/ai/credentials/{id}/validate` | Server-side test call; updates status (never returns secret) | `credentials.manage` |
| `POST {W}/ai/credentials/{id}/rotate` | Replace secret (new ciphertext, same row/history) | `credentials.manage` |

Credential create shape (representative):
```json
// POST {W}/ai/credentials
{ "provider_key": "gemini", "label": "Main Gemini key", "brand_id": null, "secret": "<write-only>" }
// 201 →
{ "id": "…", "provider_key": "gemini", "label": "Main Gemini key", "brand_id": null,
  "last4": "a91f", "fingerprint": "sha256:…", "status": "active",
  "scopes": [], "expires_at": null, "last_validated_at": null, "created_at": "…" }
```

### 9.3 Content studio + writing rules engine
| Method & path | Purpose | Permission |
|---|---|---|
| `GET/POST {W}/content/documents?brand_id=&status=&content_type=` | List/create documents | `content.create` |
| `GET/PATCH/DELETE {W}/content/documents/{id}` | Detail (current version+blocks), update (ETag), soft-delete | `content.edit` |
| `GET {W}/content/documents/{id}/versions` · `GET .../versions/{version_id}` | Version history / one snapshot | view |
| `POST {W}/content/documents/{id}/versions` | Save new version (blocks array) | `content.edit` |
| `POST {W}/content/documents/{id}/restore` | Restore old version as new version | `content.edit` |
| `POST {W}/content/documents/{id}/transition` | Editorial status change (submit/approve/archive) | per transition |
| `CRUD {W}/writing-rules` (+ `GET .../versions`, `POST .../versions`) | Rules + versioned bodies (ETag) | `content.edit` (`brands.manage` to attach) |
| `GET/PUT {B}/writing-rules` | Effective/attached rule set + priorities for brand | `brands.manage` |
| `POST {W}/writing-rules/evaluate` | Dry-run rules against sample text (no save) | `content.edit` |
| `CRUD {W}/prompt-templates` | Prompt templates | `content.edit` |

### 9.4 Generation jobs — content, image, fashion try-on (modules: content studio, image studio, fashion try-on)
Unified job resource (mirrors `generation_jobs`, [DATABASE_DESIGN.md](DATABASE_DESIGN.md) R1):

| Method & path | Purpose | Permission |
|---|---|---|
| `POST {W}/generation/jobs` | Create job (`job_type: content|image|fashion_tryon`) — `Idempotency-Key` | `content.create` |
| `GET {W}/generation/jobs?brand_id=&job_type=&status=` | List jobs | view |
| `GET {W}/generation/jobs/{id}` | Status, outputs, usage, error (polling target) | view |
| `POST {W}/generation/jobs/{id}/cancel` | Cancel queued/running (best-effort if provider started) | `content.edit` |
| `POST {W}/generation/jobs/{id}/retry` | New attempt lineage from failed job (new job, `retry_of_id`) | `content.create` |
| `CRUD {W}/human-models` · `POST/DELETE {W}/human-models/{id}/reference-images` | Try-on models + private reference photos | `content.edit` |

Representative create (try-on):
```json
// POST {W}/generation/jobs   Idempotency-Key: 9f2c…
{ "job_type": "fashion_tryon", "brand_id": "…", "provider_key": "fashn",
  "ai_credential_id": "…", "model_key": "…",
  "inputs": [ { "asset_id": "…", "role": "human_photo" }, { "asset_id": "…", "role": "garment" } ],
  "params": { "garment_category": "tops" }, "human_model_id": "…", "product_id": "…" }
// 202 Accepted → job object with status "queued"
```
Job object (representative): `{ id, job_type, brand_id, status, provider_key, model_key, attempt_count, outputs: [{asset_id|content_version_id, ordinal}], usage_summary, estimated_cost, error: {code,message}|null, created_at, started_at, finished_at }`. `202` for async creation; clients poll (§11).

### 9.5 Assets (module: assets)
| Method & path | Purpose | Permission |
|---|---|---|
| `POST {W}/assets/upload-sessions` · `POST {W}/assets/{id}/complete` | Presigned upload flow (§8) | `assets.manage` |
| `GET {W}/assets?brand_id=&kind=&origin=&q=` · `GET/PATCH/DELETE {W}/assets/{id}` | Browse, metadata edit (title/alt), soft-delete | view / `assets.manage` |
| `GET {W}/assets/{id}/variants` · `POST {W}/assets/{id}/variants` | List / request derivative (crop/size) | `assets.manage` |
| `GET {W}/assets/{id}/download` | Signed URL redirect/JSON | view (+ brand grant) |

### 9.6 Integrations — WordPress + social (modules: WordPress manager, social manager)
| Method & path | Purpose | Permission |
|---|---|---|
| `GET {W}/integrations/connections?brand_id=&provider=` | Connections (masked status only) | `integrations.manage` |
| `POST {W}/integrations/{provider}/connect/start` | Begin OAuth (returns provider auth URL + state) | `integrations.manage` |
| `GET /v1/integrations/{provider}/callback` | OAuth callback (browser redirect; state+PKCE verified) | public + state |
| `POST {W}/integrations/wordpress/connect` | Connect WP site (site URL + app password, write-only) | `integrations.manage` |
| `POST {W}/integrations/connections/{id}/validate` · `DELETE .../{id}` | Health-check / disconnect (destroys secret) | `integrations.manage` |
| `GET/POST {B}/wordpress-sites` · `GET/PATCH/DELETE {B}/wordpress-sites/{id}` | WP sites, default status/category, policy | `integrations.manage` |
| `POST {B}/wordpress-sites/{id}/sync` | Pull site info/categories/tags | `integrations.manage` |
| `GET {B}/wordpress-sites/{id}/post-mappings` | Document ↔ WP post mapping list | view |
| `GET {B}/social-accounts?platform=` · `GET/PATCH/DELETE {B}/social-accounts/{id}` | Connected IG/FB/LinkedIn/Pinterest/TikTok/YouTube/X/Threads accounts; policy/timezone | `integrations.manage` |
| `POST {B}/social-accounts/{id}/validate` | Token/account health check | `integrations.manage` |

Detail per platform: [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md), [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md), [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md).

### 9.7 Publishing + approvals + calendar (modules: social/WordPress publishing, calendar)
| Method & path | Purpose | Permission |
|---|---|---|
| `POST {W}/publishing/jobs` | Create publishing job(s) — one per target; `publish_group_id` returned; `Idempotency-Key` required | `content.publish` |
| `GET {W}/publishing/jobs?brand_id=&status=&scheduled_after=&scheduled_before=` | Queue/calendar feed | view |
| `GET {W}/publishing/jobs/{id}` | Job + attempts + confirmed external id/url | view |
| `POST {W}/publishing/jobs/{id}/publish-now` | Manual trigger (policy-checked; approval policy → `403 approval_required` unless approved) | `content.publish` |
| `POST {W}/publishing/jobs/{id}/schedule` | Set/reschedule `scheduled_at` + `timezone` | `content.publish` |
| `POST {W}/publishing/jobs/{id}/cancel` | Cancel before publishing starts | `content.publish` |
| `POST {W}/publishing/jobs/{id}/retry` | Retry failed (reconcile-first if attempt outcome unknown) | `content.publish` |
| `GET {W}/approvals?status=pending` · `GET {W}/approvals/{id}` | Approval inbox/detail (payload snapshot) | `content.approve` |
| `POST {W}/approvals/{id}/approve` · `POST {W}/approvals/{id}/reject` | Decide (note optional); approve releases job to queue | `content.approve` |
| `CRUD {W}/calendar/events?brand_id=&from=&to=` | Calendar events (plan layer) | `content.edit` |

Representative create:
```json
// POST {W}/publishing/jobs   Idempotency-Key: 51ab…
{ "brand_id": "…", "content_document_id": "…", "content_version_id": "…",
  "targets": [ { "kind": "social", "social_account_id": "…" },
               { "kind": "wordpress", "wordpress_site_id": "…" } ],
  "asset_ids": ["…"], "scheduled_at": "2026-12-20T14:30:00Z", "timezone": "Asia/Dubai",
  "campaign_id": null }
// 201 → { "publish_group_id": "…", "jobs": [ { "id": "…", "status": "pending_approval", "policy": "approval", … } ] }
```
Server resolves each target's policy (account/site → brand → workspace default), snapshots the exact payload, and creates approval requests where policy requires. Clients cannot override policy to `automatic` in the request — policy is configuration, not a request field (CONFIRMED).

### 9.8 Campaigns (module: campaigns)
| Method & path | Purpose | Permission |
|---|---|---|
| `CRUD {W}/campaigns?brand_id=&status=` (ETag) | Campaigns | `campaigns.manage` |
| `CRUD {W}/campaigns/{id}/channels` | Channel plan | `campaigns.manage` |
| `GET/PUT {W}/campaigns/{id}/assets` · `GET/PUT {W}/campaigns/{id}/content` | Attached assets/documents | `campaigns.manage` |
| `CRUD {W}/campaigns/{id}/budgets` | Budgets (minor units + currency) | `campaigns.manage` |
| `CRUD {W}/tracking-links?campaign_id=` | UTM/short links | `campaigns.manage` |
| `GET {W}/campaigns/{id}/metrics?metric=&from=&to=&granularity=` | Aggregated metrics | `analytics.view` |

### 9.9 SEO + research (modules: SEO, research)
| Method & path | Purpose | Permission |
|---|---|---|
| `CRUD {W}/seo/projects` | SEO projects | `seo.manage` |
| `CRUD {W}/seo/keywords?project_id=&q=` · `CRUD {W}/seo/keyword-groups` (+ members PUT) | Keywords/groups | `seo.manage` |
| `POST {W}/seo/projects/{id}/audits` · `GET {W}/seo/audits/{id}` | Run/poll audit job | `seo.manage` |
| `CRUD {W}/research/projects` · `CRUD {W}/research/projects/{id}/sources` | Research + sources | `research.manage` |
| `CRUD {B}/competitors` | Competitor profiles | `research.manage` |
| `CRUD {W}/content-opportunities?brand_id=&status=` · `POST .../{id}/convert` | Opportunities → document/campaign | `research.manage` |

### 9.10 Automation (module: automation)
| Method & path | Purpose | Permission |
|---|---|---|
| `CRUD {W}/automation/workflows` (ETag) | Workflows | `automation.manage` |
| `GET {W}/automation/workflows/{id}/versions` · `POST .../versions` | Publish new version (definition+triggers+steps) | `automation.manage` |
| `POST {W}/automation/workflows/{id}/activate|pause` | Lifecycle | `automation.manage` |
| `POST {W}/automation/workflows/{id}/execute` | Manual run (`Idempotency-Key`) | `automation.manage` |
| `GET {W}/automation/executions?workflow_id=&status=` · `GET .../executions/{id}` | Runs + step runs (poll) | view |
| `POST {W}/automation/executions/{id}/cancel` | Cancel run | `automation.manage` |

### 9.11 Analytics, dashboard, notifications, usage (modules: analytics, dashboard)
| Method & path | Purpose | Permission |
|---|---|---|
| `GET {W}/dashboard/summary?brand_id=` | Aggregated cards (counts, upcoming, failures, approvals) | view |
| `GET {W}/analytics/metrics?metric=&brand_id=&from=&to=&granularity=&group_by=` | Snapshot metrics | `analytics.view` |
| `POST {W}/analytics/exports` · `GET {W}/analytics/exports/{id}` · `GET .../download` | Report export job + signed download | `analytics.view` |
| `GET {W}/usage?brand_id=&from=&to=` | Usage/cost-estimate rollups | `analytics.view` |
| `GET /v1/me/notifications?unread=true` · `POST /v1/me/notifications/{id}/read` · `POST /v1/me/notifications/read-all` | In-app notifications | bearer |

### 9.12 Public / unauthenticated surface (minimal, CONFIRMED)
- `GET /healthz`, `GET /readyz`; OAuth callbacks (§9.6); tracking-link redirect `GET /r/{slug}` → `302` destination + click count (PROPOSED Step 4/5); webhook receivers (§10 of this doc is rate limits — webhooks are §11 below). No other public data endpoints in V2 core. Public brand-asset CDN URLs are storage-layer, not API ([STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)).

## 10. Rate limits (CONFIRMED shape)

- Limits per authenticated user + per workspace (stricter wins), plus per-IP for auth/public endpoints. Buckets: `auth` (strict), `read`, `write`, `generation_create`, `publishing_create`, `upload_session` (PROPOSED exact numbers at Step 2 load assumptions; generation/publishing also bounded by workspace quotas/usage).
- Response headers on every API response: `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset` (epoch seconds). `429` adds `Retry-After`.
- Rate limiting never silently drops a publishing/generation job that was accepted (`202`/`201` means persisted; workers pace provider calls themselves).

## 11. Async jobs, polling, and webhooks

### 11.1 Polling (CONFIRMED primary)
- Generation, publishing, audit, export and workflow-execution resources expose `status` + `updated_at`; clients poll `GET` with backoff (PROPOSED: 2s → 5s → 15s cap, stop on terminal status). Terminal statuses are documented per resource in OpenAPI enums.
- `GET {W}/generation/jobs/{id}` etc. support `ETag`/`If-None-Match` → `304` to make polling cheap.
- Push (FCM Android / web push) for job completion and approval requests PROPOSED Step 5; polling remains the fallback contract. Server-Sent Events PROPOSED for web dashboard only if polling proves insufficient.

### 11.2 Webhook receivers (inbound)
| Path | Source | Verification |
|---|---|---|
| `POST /v1/webhooks/ai/{provider_key}` | FASHN/Replicate/etc. async job completion | Provider signature scheme per [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md); if provider offers no signing, treat payload as a hint only and re-fetch status with the workspace credential before trusting it |
| `POST /v1/webhooks/integrations/{provider}` | Social/WP platform events (where offered) | Platform signature (e.g. HMAC) + timestamp tolerance; verify before any state change |
| `POST /v1/webhooks/automation/{workflow_id}` | User-triggered workflow webhook | DigitalRoom-issued secret (stored encrypted/fingerprinted), HMAC signature + replay window |

Rules (CONFIRMED): verify signature on raw body before JSON trust; respond `200` fast, process async via queue; deduplicate by provider event id (unique constraint/idempotency store); never accept tenant scope from payload alone — resolve workspace/brand from the stored job/connection the event references; log redacted summaries only.

### 11.3 Outbound webhooks (PROPOSED, Step 5)
Workspace-configured callback URLs for `publishing.published`, `generation.succeeded`, `approval.requested`, signed HMAC-SHA256 with a workspace secret (shown once at creation, stored encrypted). Not in Step 2–4 core.

## 12. Versioning and deprecation (CONFIRMED)

- URL major version (`/v1`). Within v1: additive changes only (new endpoints, new optional fields, new enum values — clients must tolerate unknown enum values/fields).
- Breaking change (remove/rename field, change semantics, tighten validation) requires `/v2` or a documented migration window: deprecation announced via `Deprecation` + `Sunset` headers and changelog, minimum PROPOSED 90 days, old behaviour kept until sunset.
- OpenAPI document is published per release (`/v1/openapi.json`, authenticated PROPOSED) and committed to the repo; client generation (Kotlin + TypeScript) runs in CI and fails on unreviewed contract diffs.
- Mobile reality: old Android versions keep working against v1 additive changes; server may return `426 upgrade_required` only for security-critical forced upgrades (PROPOSED policy, owner decision).

## 13. Representative resource shapes (contract-level)

```json
// Brand
{ "id": "…", "workspace_id": "…", "name": "…", "slug": "…", "industry": "…",
  "primary_language": "en", "default_timezone": "Asia/Dubai",
  "publishing_policy": "approval", "status": "active", "version": 3,
  "created_at": "…", "updated_at": "…" }

// Content document (detail)
{ "id": "…", "brand_id": "…", "title": "…", "content_type": "article",
  "status": "draft", "language": "en", "version": 7,
  "current_version": { "id": "…", "version_number": 4, "source": "ai_edited",
    "seo": { "meta_title": "…", "slug": "…" },
    "blocks": [ { "ordinal": 0, "block_type": "heading", "body": "…" } ] },
  "created_at": "…", "updated_at": "…" }

// Publishing job
{ "id": "…", "publish_group_id": "…", "brand_id": "…", "target": { "kind": "social",
  "social_account_id": "…", "platform": "instagram", "handle": "…" },
  "status": "published", "policy": "approval", "scheduled_at": "…", "timezone": "Asia/Dubai",
  "external_id": "…", "external_url": "https://…", "published_at": "…",
  "attempt_count": 1, "error": null, "created_at": "…", "updated_at": "…" }

// Media asset
{ "id": "…", "brand_id": "…", "kind": "image", "origin": "generated",
  "privacy_class": "private", "status": "ready", "mime_type": "image/webp",
  "byte_size": 482113, "width": 1080, "height": 1350, "alt_text": "…",
  "variants": [ { "variant_key": "thumb_320", "url": "<signed>", "expires_at": "…" } ],
  "created_at": "…" }
```

Field-level truth lives in OpenAPI at implementation time; shapes above fix naming conventions (`snake_case`, `*_at` UTC timestamps, `*_id` UUIDs, money as `{amount_minor, currency}` where nested).

## 14. Open questions

- **Q1:** Final permission catalogue + brand `access_level` vs brand roles (with [DATABASE_DESIGN.md](DATABASE_DESIGN.md) Q2).
- **Q2:** `Idempotency-Key` required vs optional on publishing/generation creates (recommendation: required for publishing, optional-but-encouraged for generation).
- **Q3:** OAuth social sign-in in Step 2 or later (§3)?
- **Q4:** Exact rate-limit numbers and workspace quotas per plan (§10) — needs plan definition.
- **Q5:** Push notifications (FCM) timing vs polling-only until Step 5 (§11.1)?
- **Q6:** Public OpenAPI docs endpoint authenticated or internal-only (§12)?

## 15. Related documents

[SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md) · [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)
