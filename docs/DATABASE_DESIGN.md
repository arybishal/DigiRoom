# Database Design — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Phase | Step 1 — documentation only; schema below is a specification, not DDL to run |
| Engine | PostgreSQL (PROPOSED, validated in [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §7) |
| Migrations | Alembic (PROPOSED) |

Related: [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md)

---

## 1. Conventions

- **Primary keys:** `uuid` (UUIDv7 preferred for index locality; generated in app or
  DB — decide Step 2), except small catalogue tables which may use text slugs as PK
  where the slug is the natural identity (`ai_providers.slug`).
- **Timestamps:** `created_at`, `updated_at` (`timestamptz`, UTC) on every table;
  `deleted_at` where soft-delete applies (§7).
- **Ownership:** every user-owned table carries `user_id` directly (denormalised
  where needed) so authorisation checks and account-deletion sweeps never require
  multi-hop joins. All queries are user-scoped.
- **Money/credits:** provider-native units stored as `numeric` + `unit` text
  (`credit`, `usd`, `token`, `second`); never float. Estimated vs actual are
  separate columns/records.
- **JSONB:** only for genuinely provider-shaped data (`params`, `provider_payload`
  sanitised, capability descriptors). Anything queried/filtered gets real columns.
- **Enums:** PostgreSQL enums or `text` + `CHECK` constraint. PROPOSED: `text` +
  CHECK for evolvability (adding a provider/status must not need enum surgery),
  validated in application schemas.
- **No plaintext secrets, ever.** Credentials table stores ciphertext only (§4.4).
- **Images are not in the database.** Rows store storage keys + metadata; bytes live
  in object storage ([STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)).

## 2. Entity relationship overview

```
users ──1:1── user_preferences
  │
  ├──1:N── ai_credentials ──N:1── ai_providers ──1:N── ai_models
  │              │                                        │
  ├──1:N── human_models ──1:N── model_reference_images    │
  ├──1:N── products ──────1:N── product_reference_images  │
  ├──1:N── projects ──────1:N── generation_jobs ──────────┘ (provider/model refs)
  │                                │  │
  │                                │  ├──1:N── generation_results
  │                                │  ├──1:N── job_events (audit)
  │                                │  └──1:N── usage_records
  ├──1:N── generation_settings (saved presets)
  ├──1:N── upload_sessions
  ├──1:N── refresh_tokens / identities
  └──1:N── audit_log, consent_records
```

`generation_jobs` references the model/product assets it used; results keep their
own rows so gallery history survives later edits to libraries (with FK behaviour in
§6 protecting history).

## 3. Identity & account tables

### 3.1 `users`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `email` | citext, unique (where not deleted) | login identity; case-insensitive |
| `email_verified_at` | timestamptz null | |
| `password_hash` | text null | Argon2id; null for social-only accounts |
| `display_name` | text | |
| `avatar_storage_key` | text null | |
| `status` | text CHECK (`active`,`suspended`,`pending_deletion`,`deleted`) | |
| `locale` | text | BCP-47 |
| `created_at` / `updated_at` / `deleted_at` | timestamptz | soft-delete §7 |

Indexes: unique partial index on `email` where `deleted_at IS NULL`.

### 3.2 `user_identities` (social sign-in, PROPOSED)

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `provider` | text CHECK (`google`,`apple`) | extensible |
| `provider_subject` | text | stable subject id from IdP |
| `email_at_link` | citext null | as asserted at link time |
| `created_at` | timestamptz | |

Unique: (`provider`, `provider_subject`). One user may link multiple identities.

### 3.3 `refresh_tokens`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `token_hash` | text, unique | hash only; raw token never stored |
| `device_label` | text null | e.g. Android model / browser |
| `expires_at` | timestamptz | |
| `revoked_at` | timestamptz null | rotation + reuse detection |
| `replaced_by_id` | uuid FK → refresh_tokens null | rotation chain |
| `created_at` / `last_used_at` | timestamptz | |

Indexes: (`user_id`, `revoked_at`), (`expires_at`) for cleanup.

### 3.4 `user_preferences`

| Column | Type | Notes |
|---|---|---|
| `user_id` | uuid PK, FK → users CASCADE | 1:1 |
| `default_provider_slug` | text null FK → ai_providers | |
| `default_model_key` | text null | validated against catalogue in app |
| `default_quality` | text | provider-neutral quality tier |
| `default_aspect_ratio` | text | e.g. `3:4` |
| `identity_check_enabled` | boolean | quality gate preference |
| `upload_on_wifi_only` | boolean | client-enforced, stored server-side for parity |
| `keep_originals` | boolean | storage preference |
| `notifications_enabled` | boolean | |
| `theme` | text CHECK (`system`,`light`,`dark`) | |
| `updated_at` | timestamptz | |

## 4. Provider catalogue & BYOK credentials

Catalogue tables are **seeded/curated by us** (from provider research), not created
by users. They are the DB mirror of the capability registry
([AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md)); code/config is the source
of truth, DB rows exist for FK integrity, UI listing, and usage reporting.

### 4.1 `ai_providers`

| Column | Type | Notes |
|---|---|---|
| `slug` | text PK | `fashn`, `gemini`, `openai`, `replicate`, … |
| `display_name` | text | |
| `description` | text | honest capability summary (e.g. "image editing, not dedicated try-on") |
| `auth_type` | text | e.g. `bearer_api_key` |
| `key_help_url` | text | where user obtains a key |
| `privacy_summary` | text | retention/training summary shown before key entry |
| `is_enabled` | boolean | platform kill-switch per provider |
| `sort_order` | int | |
| `created_at` / `updated_at` | timestamptz | |

### 4.2 `ai_models`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `provider_slug` | text FK → ai_providers | |
| `model_key` | text | provider's model identifier as documented (e.g. FASHN `tryon-max`; Replicate owner/model + pinned version) |
| `display_name` | text | |
| `task_types` | text[] | subset of the six task types |
| `lifecycle` | text CHECK (`stable`,`preview`,`experimental`,`legacy`,`deprecated`) | mirrors provider lifecycle where published |
| `capabilities` | jsonb | categories, resolutions, input limits, multi-image support, mask support |
| `pricing` | jsonb | structured pricing for estimation (unit, rates, source, verified_at) |
| `is_enabled` | boolean | |
| `verified_at` | date | last check against official docs |
| `created_at` / `updated_at` | timestamptz | |

Unique: (`provider_slug`, `model_key`). Non-commercial-licence models (e.g.
IDM-VTON on Replicate, CC BY-NC-SA) must not be seeded as enabled for commercial
use — licence status belongs in `capabilities`/catalogue review, see
[AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md).

### 4.3 `ai_credentials` — encrypted BYOK vault

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `provider_slug` | text FK → ai_providers | |
| `label` | text | user label, e.g. "My FASHN key" |
| `ciphertext` | bytea | encrypted API key — **never plaintext** |
| `wrapped_dek` | bytea | per-credential data key, wrapped by KEK |
| `kek_id` | text | KMS key identifier/version for rotation |
| `algorithm` | text | e.g. `AES-256-GCM` (final choice Step 2/3) |
| `key_last4` | text | display only, e.g. `••••8f2a` |
| `key_fingerprint` | text | salted hash; duplicate detection without decryption |
| `status` | text CHECK (`untested`,`valid`,`invalid`,`provider_error`,`disabled`) | |
| `is_enabled` | boolean | user toggle, independent of validity |
| `is_default` | boolean | per user+provider |
| `last_tested_at` | timestamptz null | |
| `last_test_error_code` | text null | normalised code only |
| `last_used_at` | timestamptz null | |
| `created_at` / `updated_at` / `deleted_at` | timestamptz | removal = hard-delete ciphertext (§7) |

Constraints/indexes: (`user_id`, `provider_slug`, `key_fingerprint`) unique where
not deleted; partial unique index enforcing one `is_default` per
(`user_id`, `provider_slug`); index (`user_id`, `provider_slug`).

**Hard rule:** no column, log, or backup may contain a plaintext key. Backups contain
ciphertext + wrapped DEKs only, useless without KMS access.

## 5. Library tables (Model Studio / Product Studio)

### 5.1 `human_models`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `name` | text | |
| `description` | text null | |
| `gender_presentation` | text null CHECK (`female`,`male`,`unspecified`) | user-declared metadata for organisation; never inferred by us |
| `primary_reference_image_id` | uuid FK → model_reference_images null | cover image |
| `created_at` / `updated_at` / `deleted_at` | timestamptz | soft-delete |

Index: (`user_id`, `deleted_at`, `updated_at DESC`) for library listing.

### 5.2 `model_reference_images`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | denormalised ownership |
| `human_model_id` | uuid FK → human_models, CASCADE | |
| `storage_key` | text, unique | original object key |
| `derivatives` | jsonb | map of derivative name → storage key |
| `framing` | text CHECK (`full_body`,`half_body`,`portrait`,`other`) | |
| `width` / `height` | int | px, post-validation |
| `format` | text | sniffed format (`jpeg`,`png`,`webp`,…) |
| `size_bytes` | bigint | |
| `checksum_sha256` | text | integrity + dedupe hint |
| `status` | text CHECK (`uploading`,`validating`,`ready`,`rejected`) | |
| `rejection_reason` | text null | normalised code |
| `sort_order` | int | |
| `created_at` / `updated_at` / `deleted_at` | timestamptz | |

Index: (`human_model_id`, `sort_order`), (`user_id`, `status`).

### 5.3 `products`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `name` | text | |
| `description` | text null | also used as garment description input where a provider needs one |
| `category` | text CHECK (see below) | |
| `colour` | text null | user metadata |
| `is_wearable` | boolean | derived from category; gates task routing |
| `primary_reference_image_id` | uuid FK → product_reference_images null | |
| `created_at` / `updated_at` / `deleted_at` | timestamptz | |

Category CHECK (CONFIRMED list): `t_shirt, shirt, jacket, sweater, hoodie, trousers,
jeans, shorts, skirt, dress, suit, shoes, bag, accessory, jewelry, other`.
Wearable categories route to Garment Virtual Try-On; `bag/accessory/jewelry/other`
route to Object Editing unless a specific model capability says otherwise
(e.g. FASHN Try-On Max lists shoes/hats/jewelry/bags as wearables — capability
registry decides per model, not category alone).

### 5.4 `product_reference_images`

Same shape as `model_reference_images`, with `product_id` FK and
`view` CHECK (`front`,`back`,`side`,`detail`,`other`) instead of `framing`.

### 5.5 `projects`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `name` | text | e.g. "Spring catalogue" |
| `description` | text null | |
| `cover_result_id` | uuid FK → generation_results null | |
| `created_at` / `updated_at` / `deleted_at` | timestamptz | |

Jobs optionally belong to a project (`generation_jobs.project_id`, nullable,
`ON DELETE SET NULL`).

### 5.6 `upload_sessions`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `purpose` | text CHECK (`model_reference`,`product_reference`,`avatar`) | |
| `target_id` | uuid null | parent model/product once attached |
| `storage_key` | text | quarantine/prefix key until validated |
| `declared_size_bytes` / `declared_format` | bigint / text | client-declared, verified later |
| `status` | text CHECK (`created`,`uploaded`,`validating`,`completed`,`rejected`,`expired`) | |
| `expires_at` | timestamptz | reaper cleans abandoned sessions/objects |
| `created_at` / `updated_at` | timestamptz | |

## 6. Generation tables

### 6.1 `generation_settings` (saved presets)

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `name` | text | preset name |
| `task_type` | text | |
| `provider_slug` / `model_key` | text | validated against catalogue |
| `params` | jsonb | provider-neutral parameters (quality, ratio, category, …) |
| `instruction` | text null | default optional instruction |
| `is_default` | boolean | |
| `created_at` / `updated_at` | timestamptz | |

### 6.2 `generation_jobs`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `project_id` | uuid FK → projects, SET NULL | optional |
| `task_type` | text CHECK (six task types) | |
| `provider_slug` | text FK → ai_providers | |
| `model_key` | text | snapshot of catalogue model used |
| `credential_id` | uuid FK → ai_credentials, SET NULL | null after credential removal; job history remains |
| `human_model_id` | uuid FK → human_models, SET NULL | snapshot fields below preserve history |
| `product_id` | uuid FK → products, SET NULL | |
| `input_snapshot` | jsonb | asset ids + storage keys + names at creation time (history survives library edits/deletes) |
| `params` | jsonb | normalised parameters actually used |
| `instruction` | text null | user instruction (treat as private content) |
| `status` | text CHECK (`queued`,`validating`,`running`,`provider_waiting`,`processing`,`succeeded`,`failed`,`cancelled`,`expired`) | state machine: system doc §5 |
| `status_detail` | text null | progress stage for UI |
| `error_code` | text null | normalised taxonomy |
| `error_detail_sanitised` | text null | never keys/URLs/base64 |
| `provider_job_id` | text null | provider prediction id; set before polling |
| `attempt_count` | int | provider submissions |
| `idempotency_key` | text | unique per user |
| `estimated_cost_amount` / `estimated_cost_unit` | numeric / text null | shown pre-generation |
| `deadline_at` | timestamptz | reaper → `expired` |
| `queued_at` / `started_at` / `finished_at` | timestamptz null | |
| `created_at` / `updated_at` | timestamptz | |

Indexes: unique (`user_id`, `idempotency_key`); (`user_id`, `created_at DESC`)
gallery/history; (`status`, `deadline_at`) reaper; (`credential_id`, `status`)
concurrency accounting; (`provider_slug`, `provider_job_id`) webhook lookup.

### 6.3 `generation_results`

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `job_id` | uuid FK → generation_jobs, CASCADE | |
| `storage_key` | text, unique | our stored copy — never a provider URL |
| `derivatives` | jsonb | thumbnail/preview keys |
| `width` / `height` / `format` / `size_bytes` | int/int/text/bigint | |
| `checksum_sha256` | text | |
| `is_favourite` | boolean | |
| `quality_flags` | jsonb null | identity/garment check outcomes when implemented |
| `created_at` / `deleted_at` | timestamptz | soft-delete, then object purge (§7) |

Indexes: (`user_id`, `created_at DESC`), (`job_id`), partial (`user_id`) where
`is_favourite`.

### 6.4 `usage_records`

One row per provider charge event (a job may have several: retries, multi-image).

| Column | Type | Notes |
|---|---|---|
| `id` | uuid PK | |
| `user_id` | uuid FK → users, CASCADE | |
| `job_id` | uuid FK → generation_jobs, SET NULL | |
| `credential_id` | uuid FK → ai_credentials, SET NULL | |
| `provider_slug` / `model_key` | text | |
| `quantity` | numeric | images / credits / tokens / seconds |
| `unit` | text CHECK (`image`,`credit`,`token`,`second`,`usd`) | |
| `cost_amount` / `cost_currency` | numeric / text null | actual if known; null if provider doesn't report |
| `cost_is_estimate` | boolean | honesty flag for UI |
| `provider_reference` | text null | provider-side id for reconciliation |
| `created_at` | timestamptz | |

Indexes: (`user_id`, `created_at DESC`), (`provider_slug`, `created_at`).

### 6.5 `job_events` (audit trail)

| Column | Type | Notes |
|---|---|---|
| `id` | bigint identity PK | append-only |
| `job_id` | uuid FK → generation_jobs, CASCADE | |
| `from_status` / `to_status` | text | |
| `actor` | text CHECK (`user`,`worker`,`webhook`,`system`) | |
| `detail` | jsonb null | sanitised; no keys/URLs/payloads |
| `created_at` | timestamptz | |

Index: (`job_id`, `created_at`). Retention: archive/partition when volume demands;
PROPOSED keep online 12 months.

## 7. Audit, consent, deletion semantics

### 7.1 `audit_log`

Security-relevant actions: login, credential added/tested/removed, decrypt-for-job
(job id only), account deletion requested/completed, data export.
Columns: `id`, `user_id` (nullable for system), `action`, `target_type`,
`target_id`, `ip_hash` (hashed, not raw IP, PROPOSED), `detail` jsonb sanitised,
`created_at`. Append-only; no updates/deletes except retention job.

### 7.2 `consent_records`

Justified because human photos + third-party AI processing require provable consent:
terms/privacy acceptance, per-provider data-sharing acknowledgement (retention/
training policies differ per provider), marketing opt-in if ever added.
Columns: `id`, `user_id` FK CASCADE, `consent_type`, `version` (document version),
`provider_slug` null, `granted_at`, `revoked_at` null, `created_at`.
Unique active consent per (`user_id`, `consent_type`, `version`, `provider_slug`).

### 7.3 Soft-delete vs hard-delete

| Data | Behaviour |
|---|---|
| Human models, products, reference images, projects, results | Soft-delete (`deleted_at`) → hidden immediately; storage objects purged by maintenance job after grace period (PROPOSED 30 days, owner decision) → row hard-deleted |
| AI credentials | **Hard-delete ciphertext immediately** on removal (no grace period for secrets); audit row remains without key material |
| Generation jobs/history | Kept while account exists (usage/cost history); user can delete results; job row deletion policy is an open question |
| Account deletion | `pending_deletion` → grace period (PROPOSED 14–30 days, owner decision) → cascade hard-delete of all user rows + storage prefix purge + credential ciphertext destruction; audit/consent minimal records retained only if legally required (legal review needed) |
| Refresh tokens | Hard-delete on expiry/revocation cleanup |

FK cascade summary: `users` CASCADE to all owned tables (account purge path);
library parents CASCADE to reference images; `generation_jobs` SET NULL for
library/credential/project references (history preservation via `input_snapshot`);
results/job_events CASCADE from jobs.

## 8. Migration strategy (Alembic, PROPOSED)

1. Every schema change is an Alembic migration, reviewed like code, with
   `upgrade` and `downgrade` (downgrade may be explicitly marked irreversible for
   data-destroying steps, with approval).
2. **Expand → deploy → contract:** additive changes first (new nullable columns/
   tables), backfill in batches, deploy code using both shapes, then contract
   (drop old) in a later release. No migration may require downtime.
3. CI runs migrations up/down against a scratch PostgreSQL and checks the model
   metadata matches (no drift).
4. Seed data (provider/model catalogue) is versioned separately from schema
   migrations and re-applied idempotently; catalogue changes record `verified_at`.
5. Large-table changes (index builds) use concurrent builds; long locks are a
   release blocker.
6. Backups/PITR before production migrations; restore drill per
   [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §9.2.

## 9. Data integrity rules worth restating

- A job can only reference assets owned by the same user (enforced in service layer
  + composite FK/trigger consideration in Step 2; plain FKs alone don't prove
  same-owner).
- `generation_results.storage_key` always points at our storage; provider URLs are
  transient worker state, never persisted as result location.
- `ai_credentials` contains no plaintext, no reversible-without-KMS material, and
  no full key in any column (including `label` — UI must warn users not to paste
  keys into labels; server rejects label values matching key patterns, PROPOSED).
- Cost figures carry `cost_is_estimate`; UI must not present estimates as exact.

## 10. Open questions

1. UUIDv7 generation point (app vs DB) and Postgres version/hosting.
2. Grace periods: soft-delete purge, account-deletion delay (owner + legal).
3. Job-history deletion rights vs usage-record retention (billing disputes).
4. Teams/workspaces later? Would add `workspace_id` scoping — schema currently
   individual-user only (CONFIRMED scope for v1 planning).
5. Full-text search for gallery (Postgres FTS vs external) — v1: indexed filters +
   `ILIKE` on names is PROPOSED sufficient.
6. Partitioning threshold for `job_events`/`audit_log`.
