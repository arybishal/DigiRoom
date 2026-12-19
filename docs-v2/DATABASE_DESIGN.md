# DigitalRoom — Database Design (Blueprint V2)

- **Product:** DigitalRoom — AI Digital Marketing Operating System (expanding the AI Virtual Try-On Studio)
- **Date:** 2026-12-19
- **Status:** Blueprint V2, Step 1 (documentation only; no schema is created by this document)
- **Engine (CONFIRMED):** PostgreSQL with Alembic migrations; modular-monolith backend (FastAPI); Redis for queue/cache only — **never** as a system of record.
- **Sibling documents:** [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md) · [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)

> **CONFIRMED** = decided for Blueprint V2 and treated as a contract by later steps.
> **PROPOSED** = recommended in this document, awaiting owner approval; not yet a contract.
> V1 material lives in `../docs/` and `../research/`; V1 prototypes in `../backend`, `../web`, `../android` are absorbed in Steps 2–3 (see §12).

---

## 1. Scope and module map

DigitalRoom has 15 modules (CONFIRMED): dashboard, content studio, writing rules engine, image studio, fashion try-on, WordPress manager, social manager (Instagram, Facebook, LinkedIn, Pinterest, TikTok, YouTube, X, Threads), calendar, SEO, campaigns, analytics, research, brands, automation, assets.

The schema is organised by **domain group**, not by module, because modules share entities (e.g. assets serve content, campaigns and social). Module → primary groups:

| Module | Primary entity groups |
|---|---|
| Dashboard | reads across all; `analytics_snapshots`, `notifications`, `approval_requests` |
| Content studio | AI + CONTENT, CREATIVE (media), MARKETING (calendar) |
| Writing rules engine | BRANDS (`brand_writing_rules`), AI + CONTENT (`writing_rules*`) |
| Image studio | CREATIVE |
| Fashion try-on | CREATIVE (`human_models`, `products`, `fashion_tryon_jobs`) |
| WordPress manager | INTEGRATIONS (`wordpress_*`) |
| Social manager | INTEGRATIONS (`social_*`, `publishing_*`) |
| Calendar | MARKETING (`calendar_events`) |
| SEO | SEO + RESEARCH (`seo_*`, `keywords*`) |
| Campaigns | MARKETING (`campaigns*`, `tracking_links`, `campaign_metrics`) |
| Analytics | AUTOMATION (`analytics_snapshots`, `report_exports`), `usage_records` |
| Research | SEO + RESEARCH (`research_*`, `competitor_profiles`, `content_opportunities`) |
| Brands | BRANDS, IDENTITY (brand-level permissions) |
| Automation | AUTOMATION (`automation_workflows*`, `workflow_*`, `approval_requests`) |
| Assets | CREATIVE (`media_assets`, `media_variants`), BRANDS (`brand_assets`) |

## 2. Design principles (CONFIRMED unless marked)

1. **PostgreSQL is the only system of record.** Object storage holds bytes; the DB holds metadata, ownership, state and pointers (see [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)). Redis holds queues, locks, rate-limit counters and short-lived cache — anything in Redis must be reconstructable from PostgreSQL.
2. **Workspace is the tenancy boundary; brand is the isolation boundary inside it.** Every tenant-owned row carries `workspace_id`; every brand-scoped row additionally carries `brand_id`. Queries are always scoped by both where applicable (§13).
3. **Normalised core, JSONB at the edges.** Relational columns for anything filtered, joined, constrained or permissioned. `jsonb` only for genuinely schemaless payloads: provider request/response snapshots (redacted), workflow step configuration, metric dimensions, rule bodies where the shape is versioned by the application (see [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md)). JSONB never stores secrets, never stores the only copy of an ID that other rows reference.
4. **Append-only history where truth matters.** Versions (`content_versions`, `writing_rule_versions`, `workflow_versions`), attempts (`publishing_attempts`), audit (`audit_logs`) and usage (`usage_records`) are insert-only; corrections are new rows.
5. **No plaintext secrets, ever.** Credential/token columns hold ciphertext + wrapped data key + key id + last-4 + fingerprint only (§6.3, [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)). No column anywhere stores a raw API key, OAuth token, password or refresh token.
6. **External truth is confirmed, not assumed.** An external ID (WordPress post id, social post id) is stored only after the provider confirms it; until then the row records intent + attempts (see [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md)).
7. **UTC instants + IANA timezone names.** All timestamps are `timestamptz` stored in UTC. User-facing schedules additionally store the IANA `timezone` text (e.g. `Asia/Dubai`) that the user picked, so wall-clock intent survives DST and travel.
8. **Idempotency is a database constraint, not a hope.** Client- or worker-supplied idempotency keys have unique indexes scoped to workspace (+ operation type where needed); a replay collides with the constraint and returns the original row (§5).
9. **Soft-delete for user content, hard-delete for ephemeral/security data.** Content-like rows get `deleted_at`; sessions, refresh tokens and quarantine records are hard-deleted. Purge of soft-deleted content (and its objects) is a scheduled, verified job ([STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)).
10. **PROPOSED:** PostgreSQL Row-Level Security as defence-in-depth behind application query scoping (§13.3). Not required for Step 2; decision needed before multi-workspace production.

## 3. Schema rationalisation — final decisions

The brief listed ~75 candidate entities. Creating all of them literally would duplicate state and split job semantics. Final schema decisions (CONFIRMED as the Blueprint V2 contract):

| # | Candidate(s) | Final decision | Rationale |
|---|---|---|---|
| R1 | `content_generation_jobs`, `image_generation_jobs`, `fashion_tryon_jobs` | **One `generation_jobs` table** with `job_type` (`content`, `image`, `fashion_tryon`, `video` PROPOSED) + typed 1:1 detail tables only where fields truly diverge (`fashion_tryon_job_details`). | All three share lifecycle (queued/running/succeeded/failed/cancelled), provider/model/credential refs, cost/usage, idempotency, retry and polling. One table = one worker contract, one status API, one usage rollup. `fashion_tryon_jobs` as a separate table would re-implement all of it. The brief's names remain as API-level job types (see [API_SPECIFICATION.md](API_SPECIFICATION.md)). |
| R2 | `generated_images` / results | **No separate table.** A generated image is a `media_assets` row with `origin = 'generated'` and `generation_job_id` FK; job outputs are `generation_job_outputs` (job → asset/document, ordinal). | Generated images must behave like any asset (variants, campaigns, publishing, quotas). A parallel table would fork the asset pipeline. |
| R3 | `publishing_results` | **Merged into `publishing_jobs`** (terminal fields: `external_id`, `external_url`, `published_at`, `result_payload`) + append-only `publishing_attempts`. | A job has exactly one terminal result; a 1:1 results table adds a join and a second source of truth. Attempt history stays separate because it is 1:N and append-only. |
| R4 | `roles`, `permissions`, `role_permissions`, member assignments | Kept, but **system roles are seeded rows** (`is_system = true`, `workspace_id NULL`); custom roles are workspace rows. Permissions are a seeded catalogue, never user-created. Brand-level access is a separate grant table (`brand_member_access`). | RBAC needs to be data-driven for workspace custom roles later, without letting tenants invent permission strings the code doesn't enforce. |
| R5 | `brand_products` vs `products` | **One `products` table** with `brand_id` (nullable only during V1 migration, then NOT NULL); `brand_products` dropped. | A product belongs to exactly one brand in DigitalRoom; a join table would imply sharing that brand isolation forbids. |
| R6 | `brand_assets` vs `media_assets` | `brand_assets` kept as a **curated join** (brand ↔ media asset + role-in-brand: logo, palette swatch, font file, template…), while bytes/metadata live in `media_assets`. | The same asset can be a logo for one brand role and a campaign image elsewhere; curation is a relationship, not a copy. Cross-brand reuse is still blocked: join requires `media_assets.brand_id = brand_assets.brand_id` (enforced in service + trigger PROPOSED). |
| R7 | `campaign_assets`, `campaign_content` | Kept as two thin joins (campaign ↔ media asset; campaign ↔ content document) with `role`/`ordinal`. | Assets and documents are different entity kinds; a polymorphic join would lose FK integrity. |
| R8 | `keywords`, `keyword_groups` | Kept; group membership via `keyword_group_members` join (keyword can be in several groups). | Many-to-many is real here (intent group + topic cluster). |
| R9 | `analytics_snapshots` | Kept as **pre-aggregated, dimensioned** rows (`metric_key`, `dimensions jsonb`, `period_start/end`, `value numeric`), not per-module tables. | Dashboard/analytics read many sources; one snapshot shape keeps reporting uniform. Raw provider metrics that need drill-down stay in `campaign_metrics` / provider payloads. |
| R10 | `ai_capabilities` | Kept as a **join with attributes** (`ai_model_capabilities`: model ↔ capability, limits jsonb) over a seeded `ai_capabilities` catalogue. | Capability checks (vision, image-gen, try-on, long-context…) drive provider routing in [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md); they must be queryable, not buried in model JSON. |
| R11 | `model_reference_images`, `product_reference_images` | Kept as joins to `media_assets` with `role` (front/side/detail/…) + ordinal, not as image columns. | Reference photos need the full asset pipeline (variants, privacy class, purge). Human-model photos are private-class assets ([STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)). |
| R12 | `notifications` | Kept; **in-app only** in V2 core. Email/push delivery records PROPOSED as `notification_deliveries` when channels are added. | Avoids building a delivery subsystem before channels exist. |
| R13 | `usage_records` | Kept as append-only metering (AI tokens/images, storage bytes, publishing counts) keyed to workspace/brand/job. | BYOK means DigitalRoom doesn't pay provider bills, but quotas, cost estimates and abuse limits still need metering. |
| R14 | `calendar_events` vs scheduled publishing | Kept separate: a calendar event is a **plan**; a `publishing_job` is an **execution**. Link via `publishing_jobs.calendar_event_id` (nullable). | Users plan things that never publish (shoots, deadlines) and publish things never planned. Conflating them corrupts both. |
| R15 | `content_blocks` | Kept as ordered blocks under `content_versions` (not under the document), so every version is self-contained and diffable. | Version = immutable snapshot; blocks must freeze with it. |

**Net effect:** ~68 tables. Every entity named in the brief maps to a table, a job type, a merged field set, or a join — mapping is noted in each group below.

## 4. Global conventions (CONFIRMED)

### 4.1 Keys and identifiers
- Primary keys: `id uuid` (UUIDv7 PROPOSED for index locality; UUIDv4 acceptable), generated application-side so workers/clients can reference rows before insert where idempotency requires it. No sequential public IDs (enumeration risk across tenants).
- External/provider IDs: `text`, stored verbatim, never parsed into integers (platforms exceed int32 and change formats).
- Slugs (`brands.slug`, `workspaces.slug`): `citext`-equivalent via `lower()` unique index; human-facing, mutable with redirect responsibility on the app.

### 4.2 Ownership columns
- `workspace_id uuid NOT NULL` on every tenant-owned table (exceptions: seeded catalogues `permissions`, `ai_providers`, `ai_capabilities`, system `roles`; `users` itself).
- `brand_id uuid` on brand-scoped tables; `NOT NULL` except where a row legitimately spans brands inside a workspace (e.g. a workspace-level `automation_workflows` row, workspace-shared `prompt_templates`) — each such case is marked below. **NULL brand_id means workspace-level, never "unknown".**
- Composite FKs PROPOSED for the strongest isolation: e.g. `brands` has `UNIQUE (workspace_id, id)`; child tables FK `(workspace_id, brand_id) → brands (workspace_id, id)` so a row can never point at another workspace's brand even if application scoping has a bug. Adopt at Step 2 for brand-scoped tables; document any exception.

### 4.3 Timestamps, actors, soft delete
- `created_at timestamptz NOT NULL DEFAULT now()`, `updated_at timestamptz NOT NULL DEFAULT now()` (maintained by ORM + trigger backstop PROPOSED).
- `created_by uuid → users.id`, `updated_by uuid → users.id` on user-mutable tables; NULL for system/worker writes, with `actor_type` in audit where it matters.
- `deleted_at timestamptz NULL` + `deleted_by` on soft-deletable tables; all unique indexes on such tables are **partial** (`WHERE deleted_at IS NULL`) so a deleted slug/name can be reused.
- Scheduling: `scheduled_at timestamptz` (UTC instant) **plus** `timezone text` (IANA name) on calendar/publishing/workflow-trigger rows. Recurrence, if added, stores an RRULE text + timezone; expansion happens in the worker, never by storing local naive times.

### 4.4 Status enums
- Postgres `enum` types for closed, code-owned lifecycles (job status, publishing status, approval status); `text` + `CHECK` for open sets that providers extend (platform names, capability keys are seeded catalogue rows instead). Enum value additions via Alembic `ALTER TYPE ... ADD VALUE` in their own migration (non-transactional caveat noted in §11).
- Every status column has a documented transition set in its module doc; the DB enforces the value set, the service enforces transitions, workers enforce them again under row locks (`SELECT ... FOR UPDATE SKIP LOCKED`).

### 4.5 Money, metrics, text
- Money: `amount_minor bigint` + `currency char(3)` (ISO 4217). Never floats. Budgets additionally keep `period` fields.
- Metrics: `value numeric(20,6)`; counts that are integral still use numeric in snapshot tables for one shape.
- Long text: `text`. Markdown/HTML bodies live in `content_blocks.body`; no `varchar(n)` caps except where a provider imposes one (recorded as CHECK with comment).

### 4.6 Indexing baseline
Every tenant table gets, at minimum:
- `(workspace_id, created_at DESC)` or `(workspace_id, brand_id, created_at DESC)` for list screens;
- partial index `WHERE deleted_at IS NULL` variants where soft-delete exists (or include `deleted_at` handling in the composite);
- FK indexes on every FK column (Postgres does not create them automatically);
- status-queue partial indexes for workers, e.g. `generation_jobs (status, scheduled_at) WHERE status IN ('queued','retry_wait')`;
- `pg_trgm` GIN on searchable names/titles PROPOSED at Step 4 when search lands; not in Step 2 baseline.

## 5. Idempotency and concurrency (CONFIRMED)

- `idempotency_key text` on `generation_jobs`, `publishing_jobs`, and any create endpoint that accepts the `Idempotency-Key` header ([API_SPECIFICATION.md](API_SPECIFICATION.md)). Unique index: `(workspace_id, idempotency_key) WHERE idempotency_key IS NOT NULL`. For publishing, scope tightens to `(workspace_id, social_account_id/wordpress_site_id, idempotency_key)` PROPOSED if cross-target key reuse by clients proves common — default is workspace scope.
- A replayed request that collides returns the original row (HTTP 200/201 semantics in API spec); a replay with a **different payload fingerprint** (`request_fingerprint text`, SHA-256 of canonical payload) returns a conflict error. The fingerprint column sits beside the key on job tables.
- Optimistic concurrency: `version integer NOT NULL DEFAULT 1` on `content_documents`, `writing_rules`, `automation_workflows`, `brands`, `campaigns` (incremented on update; `WHERE id = ? AND version = ?`). Surfaced as ETag/`If-Match` in the API.
- Worker claiming: status transition + `locked_by text`, `locked_at timestamptz`, `attempt_count int`, `next_attempt_at timestamptz` on job tables; stale-lock reaper returns abandoned jobs to `queued` (see [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)).

## 6. Security-relevant schema rules (CONFIRMED)

Detail in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md); schema-level guarantees:

### 6.1 Passwords and sessions
- `users.password_hash text` — Argon2id hash only; NULL for OAuth-only users. No password history table in V2 core (PROPOSED if policy requires).
- Refresh tokens are stored **hashed** (`token_hash bytea`, SHA-256) with family/rotation fields; the raw token exists only in the client cookie/response. See `refresh_tokens` below.

### 6.2 Audit
- `audit_logs` is append-only (revoke UPDATE/DELETE from the app role PROPOSED), records actor, action, entity, before/after **redacted** diffs. Secrets, tokens and credential ciphertext are never written to audit payloads.

### 6.3 Credentials and tokens (BYOK + OAuth)
Tables: `ai_credentials`, `integration_connections` (holds OAuth/token material for WordPress/social). Columns, and **only** these secret-bearing columns:
- `ciphertext bytea` — secret encrypted with a per-row data-encryption key (DEK), AES-256-GCM (PROPOSED algorithm confirmation in security doc);
- `wrapped_dek bytea` — DEK wrapped by a key-encryption key (KEK) held outside the DB (KMS/env-managed);
- `kek_id text` — which KEK version wrapped it (rotation support);
- `last4 text` — last 4 characters for UI display ("…a91f");
- `fingerprint text` — HMAC/SHA-256 fingerprint for duplicate detection without decryption;
- `scopes text[]`, `expires_at timestamptz`, `refresh_expires_at timestamptz` where applicable.
No plaintext column, no reversible encoding, no secret in `jsonb`, logs, audit or API responses. Decryption happens only inside worker/service code paths that call the provider; plaintext never crosses to the frontend (Android/web) under any endpoint.

## 7. Entity catalogue

Reading guide: **PK** is `id uuid` unless stated. "Scope" = ownership columns. Delete behaviour: **C** cascade, **R** restrict, **SD** soft-delete (row), **SET NULL** where history must survive. FK delete behaviour refers to the parent being hard-deleted (purge), which for soft-deletable parents happens only via the purge job.

### 7.1 IDENTITY

#### `users`
- **Purpose:** a person who can sign in. Global (a user may join several workspaces); not tenant-owned.
- **Key fields:** `email citext UNIQUE NOT NULL`, `password_hash text NULL`, `display_name text`, `avatar_asset_id uuid NULL` (no FK to media — avatar may predate workspaces; PROPOSED store as URL/key text instead), `email_verified_at timestamptz`, `status enum(active, suspended, deleted)`, `last_login_at`, `created_at/updated_at`, `deleted_at`.
- **Indexes:** unique partial on `lower(email) WHERE deleted_at IS NULL`; `(status)`.
- **Delete:** SD; purge anonymises audit references (`audit_logs.actor_user_id` SET NULL + `actor_label` snapshot) rather than cascading history away.

#### `workspaces`
- **Purpose:** tenancy + billing/quota boundary.
- **Key fields:** `name text`, `slug text`, `owner_user_id uuid → users (R)`, `plan text` (catalogue in code until billing exists), `settings jsonb` (defaults: timezone, publishing approval policy default), `status enum(active, suspended, archived)`, timestamps, `deleted_at`.
- **Indexes:** unique partial `lower(slug)`; `(owner_user_id)`.
- **Delete:** SD → archive first; purge cascades tenant data only after export/retention window (§11, storage doc).

#### `workspace_members`
- **Purpose:** membership of a user in a workspace; the anchor for RBAC and brand grants.
- **Key fields:** `workspace_id → workspaces (C)`, `user_id → users (C)`, `status enum(invited, active, suspended, removed)`, `invited_by → users SET NULL`, `joined_at`, timestamps.
- **Constraints/indexes:** `UNIQUE (workspace_id, user_id)`; `(user_id, status)` for "my workspaces".
- **Delete:** hard delete on removal after audit; role/brand grants cascade from membership.

#### `roles`, `permissions`, `role_permissions`, `member_roles`
- **`permissions`:** seeded catalogue. `key text PK` (e.g. `content.publish`, `brands.manage`, `credentials.manage`), `description text`, `module text`. No tenant columns. Insert-only via migrations.
- **`roles`:** `id`, `workspace_id NULL` (NULL = system role: owner/admin/editor/author/viewer PROPOSED set), `key text`, `name text`, `is_system bool`, timestamps. Unique `(workspace_id, key)` + partial unique `(key) WHERE workspace_id IS NULL`.
- **`role_permissions`:** PK `(role_id, permission_key)`, FKs C. 
- **`member_roles`:** PK `(workspace_member_id, role_id)`, `granted_by`, `granted_at`. A member may hold multiple roles; effective permissions = union. Constraint (service-enforced + trigger PROPOSED): a workspace always retains ≥1 member with the owner role.
- **Brand-level permissions:** `brand_member_access`: `id`, `workspace_id`, `brand_id → brands (C)`, `workspace_member_id → workspace_members (C)`, `access_level enum(view, edit, publish, manage)` (or `role_id` if brand roles diverge later — PROPOSED decision), timestamps. `UNIQUE (brand_id, workspace_member_id)`. **Semantics (CONFIRMED):** workspace role grants capability; brand grant scopes *where* it applies. No brand grant = no access to that brand's data, except workspace owners/admins whose role includes `brands.access_all` (explicit permission, audited). This is the brand-isolation rule enforced in §13.

#### `user_preferences`
- **Purpose:** per-user (optionally per-workspace) UI/locale defaults.
- **Key fields:** `user_id → users (C)`, `workspace_id NULL → workspaces (C)`, `locale text`, `timezone text` (IANA), `theme text`, `notification_prefs jsonb`, timestamps.
- **Constraints:** `UNIQUE (user_id, workspace_id)` with NULLs-not-distinct semantics (Postgres 15+ `NULLS NOT DISTINCT` PROPOSED, else partial uniques).

#### `refresh_tokens` (sessions)
- **Purpose:** rotating refresh-token families for Android/web sessions.
- **Key fields:** `id`, `user_id → users (C)`, `token_hash bytea UNIQUE`, `family_id uuid`, `parent_token_id uuid NULL → refresh_tokens`, `device_label text`, `ip_hash text` (hashed, not raw IP, PROPOSED), `user_agent text`, `expires_at timestamptz`, `revoked_at timestamptz`, `revoke_reason text`, `created_at`.
- **Indexes:** `(user_id, revoked_at)`, `(family_id)`, `(expires_at)` for cleanup.
- **Delete:** hard delete after expiry + grace; reuse of a revoked token revokes the whole family (service rule).

#### `audit_logs`
- **Purpose:** append-only security/operations trail.
- **Key fields:** `id`, `workspace_id NULL` (NULL = platform-level), `brand_id NULL`, `actor_user_id NULL → users SET NULL`, `actor_type enum(user, system, worker, api_key)`, `action text` (e.g. `credential.created`, `publishing.approved`), `entity_type text`, `entity_id uuid`, `diff jsonb` (redacted), `ip_hash text`, `request_id text`, `created_at`.
- **Indexes:** `(workspace_id, created_at DESC)`, `(entity_type, entity_id, created_at DESC)`, `(actor_user_id, created_at DESC)`.
- **Delete:** never by app; retention archival per security doc.

### 7.2 BRANDS

#### `brands`
- **Purpose:** a brand identity inside a workspace; the isolation unit for content, assets, integrations, campaigns.
- **Scope:** `workspace_id NOT NULL`.
- **Key fields:** `name text`, `slug text`, `description text`, `industry text`, `primary_language text`, `default_timezone text` (IANA), `publishing_policy enum(manual, approval, automatic)` default for the brand (overridable per channel/account), `status enum(active, archived)`, `version int`, timestamps, `deleted_at`, `created_by`.
- **Indexes/constraints:** partial unique `(workspace_id, lower(slug)) WHERE deleted_at IS NULL`; `UNIQUE (workspace_id, id)` (composite-FK target, §4.2); `(workspace_id, status)`.
- **Delete:** SD; purge restricted while integrations/publishing history exist (R at purge time; archive is the normal path).

#### `brand_guidelines`
- **Purpose:** structured brand rules (colours, fonts, do/don't) consumed by content/image generation.
- **Key fields:** `workspace_id`, `brand_id → brands (C)`, `kind enum(colours, typography, imagery, tone, general)`, `title text`, `body text`, `data jsonb` (e.g. palette hex list — validated by schema in app), `is_active bool`, timestamps.
- **Indexes:** `(brand_id, kind, is_active)`.

#### `brand_voice_profiles`
- **Purpose:** voice/tone profile(s) per brand (a brand may have per-channel variants).
- **Key fields:** `workspace_id`, `brand_id (C)`, `name text`, `channel text NULL` (NULL = default), `tone_attributes text[]`, `vocabulary jsonb` (preferred/avoided terms), `example_text text`, `is_default bool`, timestamps.
- **Constraints:** partial unique `(brand_id) WHERE is_default AND deleted_at IS NULL`; partial unique `(brand_id, channel) WHERE channel IS NOT NULL AND deleted_at IS NULL`.

#### `brand_writing_rules` (join) and `writing_rules` (§7.3)
- `brand_writing_rules`: PK `(brand_id, writing_rule_id)`, `workspace_id`, `priority int`, `is_enabled bool`, `created_at`. Lets a workspace-shared rule apply to selected brands with per-brand priority; brand-owned rules set `writing_rules.brand_id` directly and need no join row. Service resolves effective rule set (see [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md)).

#### `brand_assets` (join, R6)
- **Key fields:** `id`, `workspace_id`, `brand_id (C)`, `media_asset_id → media_assets (C)`, `role enum(logo, logo_dark, icon, font, palette, template, other)`, `ordinal int`, timestamps.
- **Constraints:** `UNIQUE (brand_id, media_asset_id, role)`; partial unique one `logo` per brand PROPOSED (or allow variants — decision in module spec).

#### `brand_websites`
- **Purpose:** websites belonging to a brand (may or may not be WordPress-managed).
- **Key fields:** `workspace_id`, `brand_id (C)`, `url text`, `label text`, `is_primary bool`, `wordpress_site_id NULL → wordpress_sites SET NULL`, timestamps, `deleted_at`.
- **Constraints:** partial unique `(brand_id) WHERE is_primary AND deleted_at IS NULL`; URL normalised (scheme+host lowercase) in service; unique `(brand_id, url)` partial.

#### `products` (absorbs `brand_products`, R5)
- **Purpose:** sellable/photographable product; input to fashion try-on and content.
- **Scope:** `workspace_id`, `brand_id NOT NULL` (nullable only mid-migration, §12).
- **Key fields:** `name text`, `sku text NULL`, `description text`, `category text`, `attributes jsonb` (sizes/colours/material — display data, not filtered relationally in V2), `price_minor bigint NULL`, `currency char(3) NULL`, `status enum(draft, active, archived)`, timestamps, `deleted_at`, `created_by`.
- **Indexes:** partial unique `(brand_id, sku) WHERE sku IS NOT NULL AND deleted_at IS NULL`; `(workspace_id, brand_id, status, created_at DESC)`.
- **Delete:** SD; try-on history keeps product snapshot fields on the job detail so purge doesn't rewrite history.


### 7.3 AI + CONTENT

#### `ai_providers` (seeded catalogue)
- **Purpose:** BYOK provider definitions: FASHN, Gemini, OpenAI, Replicate (CONFIRMED initial set; see [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md)).
- **Key fields:** `key text PK` (`fashn`, `gemini`, `openai`, `replicate`), `name text`, `auth_kind enum(api_key, oauth)`, `docs_url text`, `is_active bool`. No tenant columns; changes via migration/seed.

#### `ai_credentials`
- **Purpose:** a workspace's (optionally brand-restricted) BYOK credential for one provider.
- **Scope:** `workspace_id NOT NULL`, `brand_id NULL` (NULL = usable by all brands in workspace subject to permission; set = restricted to that brand).
- **Key fields:** `provider_key → ai_providers (R)`, `label text`, secret columns per §6.3 (`ciphertext`, `wrapped_dek`, `kek_id`, `last4`, `fingerprint`), `scopes text[]`, `expires_at NULL`, `status enum(active, invalid, revoked, expired)`, `last_validated_at`, `validation_error text` (redacted), `created_by`, timestamps, `deleted_at`.
- **Indexes/constraints:** `(workspace_id, provider_key, status)`; partial unique `(workspace_id, provider_key, fingerprint) WHERE deleted_at IS NULL` (same key pasted twice); `(brand_id)` where set.
- **Delete:** SD then purge destroys ciphertext; jobs referencing it keep `credential_id` SET NULL on purge + snapshot `provider_key`/`model_key` so history stays readable.

#### `ai_models`, `ai_capabilities`, `ai_model_capabilities`
- **`ai_models`:** `id`, `provider_key → ai_providers (R)`, `model_key text` (provider's model id verbatim), `display_name text`, `kind enum(text, image, tryon, video, embedding, audio)`, `context_limits jsonb`, `pricing_hint jsonb` (for cost *estimates* only; BYOK billing is the provider's), `is_active bool`, `deprecated_at`. Unique `(provider_key, model_key)`. Seeded/curated, not tenant-created (PROPOSED: workspace custom model rows later with `workspace_id` nullable column added expand-first).
- **`ai_capabilities`:** seeded: `key text PK` (`text_generation`, `vision_input`, `image_generation`, `image_edit`, `virtual_tryon`, `structured_output`, …), `description`.
- **`ai_model_capabilities`:** PK `(ai_model_id, capability_key)`, `limits jsonb` (max resolution, max inputs…).

#### `writing_rules`, `writing_rule_versions`
- **`writing_rules`:** `id`, `workspace_id`, `brand_id NULL` (NULL = workspace-shared, applied via `brand_writing_rules`), `name text`, `description text`, `rule_kind enum(style, structure, vocabulary, compliance, formatting, seo)` PROPOSED set per [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md), `current_version_id uuid NULL → writing_rule_versions`, `is_enabled bool`, `priority int`, `version int` (optimistic concurrency), timestamps, `deleted_at`, `created_by`.
- **`writing_rule_versions`:** `id`, `workspace_id`, `writing_rule_id → writing_rules (C)`, `version_number int`, `body jsonb` (rule definition, schema-versioned inside payload: `{"schema":1,...}`), `change_note text`, `created_by`, `created_at`. Unique `(writing_rule_id, version_number)`. Insert-only.
- **Indexes:** `(workspace_id, brand_id, is_enabled, priority)`.

#### `prompt_templates`
- **Purpose:** reusable generation prompts with variables.
- **Key fields:** `workspace_id`, `brand_id NULL`, `name text`, `purpose enum(content, image, tryon, seo, research, other)`, `template_text text`, `variables jsonb` (declared variable schema), `default_model_id NULL → ai_models SET NULL`, `is_shared bool`, timestamps, `deleted_at`, `created_by`.
- **Indexes:** `(workspace_id, brand_id, purpose)`.

#### `content_documents`, `content_versions`, `content_blocks`
- **`content_documents`:** the durable identity of a piece of content. `id`, `workspace_id`, `brand_id NOT NULL`, `title text`, `content_type enum(article, social_post, caption, ad_copy, email, script, product_description, other)`, `status enum(draft, in_review, approved, scheduled, published, archived)` (editorial state; publishing execution state lives on `publishing_jobs`), `language text`, `current_version_id NULL → content_versions`, `campaign_id NULL → campaigns SET NULL`, `calendar_event_id NULL → calendar_events SET NULL`, `version int` (optimistic concurrency), timestamps, `deleted_at`, `created_by/updated_by`.
- **`content_versions`:** immutable snapshots. `id`, `workspace_id`, `brand_id`, `content_document_id → content_documents (C)`, `version_number int`, `title text`, `summary text`, `seo_metadata jsonb` (meta title/description/slug/keywords — shape owned by SEO module), `source enum(manual, ai_generated, ai_edited, imported)`, `generation_job_id NULL → generation_jobs SET NULL`, `created_by`, `created_at`. Unique `(content_document_id, version_number)`.
- **`content_blocks`:** ordered body of a version. `id`, `content_version_id → content_versions (C)`, `ordinal int`, `block_type enum(heading, paragraph, image, list, quote, embed, divider, html)` PROPOSED, `body text`, `media_asset_id NULL → media_assets SET NULL`, `data jsonb` (level, alt text, link…). Unique `(content_version_id, ordinal)`.
- **Indexes:** documents `(workspace_id, brand_id, status, updated_at DESC)`; versions `(content_document_id, version_number DESC)`; blocks `(content_version_id, ordinal)`.
- **Delete:** document SD; versions/blocks cascade only on purge. Publishing mappings reference the document (+ version published) so history survives edits.

#### `generation_jobs` (unified; absorbs `content_generation_jobs`, `image_generation_jobs`, `fashion_tryon_jobs` — R1)
- **Purpose:** every AI generation execution: content, image, fashion try-on (video PROPOSED).
- **Scope:** `workspace_id NOT NULL`, `brand_id NOT NULL` (generation is always for a brand; workspace-level experiments still pick a brand — CONFIRMED to keep isolation simple).
- **Key fields:**
  - Identity/type: `job_type enum(content, image, fashion_tryon)`, `purpose text` (finer-grained, e.g. `caption`, `product_shot`), `status enum(queued, running, succeeded, failed, cancelled, retry_wait)`.
  - Provider routing: `provider_key → ai_providers`, `ai_model_id NULL → ai_models SET NULL`, `model_key_snapshot text`, `ai_credential_id NULL → ai_credentials SET NULL`.
  - Inputs: `prompt_template_id NULL SET NULL`, `input_payload jsonb` (**redacted** request snapshot; no secrets, no signed URLs with long expiry), `input_asset_ids` via `generation_job_inputs` join (below) rather than array, for FK integrity.
  - Outputs: `output_payload jsonb` (redacted provider response summary), rows in `generation_job_outputs`.
  - Execution: `idempotency_key text`, `request_fingerprint text`, `attempt_count int`, `max_attempts int`, `next_attempt_at timestamptz`, `locked_by text`, `locked_at timestamptz`, `started_at`, `finished_at`, `error_code text`, `error_message text` (redacted), `provider_job_id text NULL` (async provider-side id, e.g. FASHN/Replicate prediction id).
  - Cost/usage: `usage_summary jsonb` (tokens/images/seconds as reported), `estimated_cost_minor bigint NULL`, `currency char(3) NULL` — estimates only under BYOK.
  - `created_by`, timestamps. No soft-delete: jobs are history (retention archival PROPOSED after N months, §11).
- **Indexes:** worker queue partial `(status, next_attempt_at) WHERE status IN ('queued','retry_wait')`; `(workspace_id, brand_id, job_type, created_at DESC)`; `(workspace_id, status, created_at DESC)`; unique idempotency (§5); `(provider_key, provider_job_id)` for webhook/poll reconciliation.
- **`generation_job_inputs`:** PK `(generation_job_id, ordinal)`, `media_asset_id → media_assets (R)` (restrict: input assets can't purge while job history retained), `role text` (`human_photo`, `garment`, `reference`, `mask`…).
- **`generation_job_outputs`:** PK `(generation_job_id, ordinal)`, `media_asset_id NULL → media_assets SET NULL`, `content_version_id NULL → content_versions SET NULL`, CHECK exactly one non-null. (R2: generated images are media assets.)
- **`fashion_tryon_job_details`** (1:1, PK = `generation_job_id`): `human_model_id NULL → human_models SET NULL`, `product_id NULL → products SET NULL`, `product_snapshot jsonb`, `garment_category text`, `pose/seed/params jsonb`. Exists because try-on has structured inputs other job types don't; content/image params stay in `input_payload`.

### 7.4 CREATIVE

#### `media_assets`
- **Purpose:** every file DigitalRoom manages: uploads, generated images, brand files, exports' sources. Bytes in object storage ([STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md)); this row is the truth about them.
- **Scope:** `workspace_id NOT NULL`, `brand_id NULL` (NULL only for workspace-level assets, e.g. workspace logo; brand content always sets it).
- **Key fields:** `kind enum(image, video, audio, document, font, other)`, `origin enum(upload, generated, imported, stock)` PROPOSED, `privacy_class enum(public, private, sensitive)` — `sensitive` = human-model photos & similar, never CDN, shortest signed-URL expiry; `storage_bucket text`, `storage_key text`, `original_filename text`, `mime_type text`, `byte_size bigint`, `width int`, `height int`, `duration_ms int NULL`, `checksum_sha256 text`, `alt_text text`, `title text`, `generation_job_id NULL → generation_jobs SET NULL`, `status enum(quarantine, processing, ready, rejected, purged)`, `scan_status enum(pending, clean, infected, skipped)`, `created_by`, timestamps, `deleted_at`.
- **Indexes/constraints:** unique `(storage_bucket, storage_key)`; `(workspace_id, brand_id, kind, created_at DESC)` partial `WHERE deleted_at IS NULL`; `(workspace_id, checksum_sha256)` for dedupe hints (not unique — same bytes may be legitimately re-uploaded per brand); `(status)` partial for processing workers.
- **Delete:** SD → purge job deletes objects + variants, then sets `status='purged'` tombstone or hard-deletes per retention (§11). FKs from content/brand joins SET NULL or cascade per table.

#### `media_variants`
- **Purpose:** derived renditions: thumbnails, social crops (1:1, 4:5, 9:16, 16:9…), WordPress sizes, WebP/AVIF conversions.
- **Key fields:** `id`, `workspace_id`, `media_asset_id → media_assets (C)`, `variant_key text` (`thumb_320`, `ig_portrait_1080x1350`, `wp_large`…), `storage_bucket/key`, `mime_type`, `byte_size`, `width`, `height`, `status enum(pending, ready, failed)`, `transform jsonb` (crop box, quality), timestamps.
- **Constraints:** unique `(media_asset_id, variant_key)`; index `(media_asset_id, status)`.
- **Delete:** cascade with asset purge; variants are always regenerable from the original (originals are never overwritten).

#### `human_models`
- **Purpose:** a person/model identity for try-on (V1 concept absorbed). **Not** a user account.
- **Scope:** `workspace_id`, `brand_id NULL` (a model may serve several brands in the workspace; reference *photos* still carry brand scope via asset — PROPOSED review at Step 3).
- **Key fields:** `name text`, `description text`, `attributes jsonb` (presentation attributes for prompting; minimise personal data), `consent_status enum(unknown, confirmed, withdrawn)` + `consent_recorded_at`, `consent_note text` (rights/consent tracking is mandatory before commercial use — see security doc), `status enum(active, archived)`, timestamps, `deleted_at`, `created_by`.
- **Delete:** SD; consent withdrawal triggers purge workflow for reference images + generated outputs review (flagged, not silent cascade).

#### `model_reference_images`, `product_reference_images` (joins, R11)
- Both: `id`, `workspace_id`, parent FK (`human_model_id`/`product_id`, C), `media_asset_id → media_assets (R)`, `role enum(front, side, back, detail, lifestyle, other)`, `ordinal int`, `is_primary bool`, timestamps.
- Constraints: unique `(parent_id, media_asset_id)`; partial unique primary per parent. Referenced assets must be `privacy_class='sensitive'` for human models (service rule + CHECK via trigger PROPOSED).

#### `products` — see §7.2 (brand-owned). `product_reference_images` above.

### 7.5 INTEGRATIONS

#### `integration_connections`
- **Purpose:** one authorised connection to an external system: a WordPress site login, a social OAuth grant, an analytics property, etc. Holds the secret material; channel tables hold the identity.
- **Scope:** `workspace_id NOT NULL`, `brand_id NULL` (set when the connection belongs to one brand — the normal case for social/WP; NULL only for workspace-level services).
- **Key fields:** `provider text` (`wordpress`, `instagram`, `facebook`, `linkedin`, `pinterest`, `tiktok`, `youtube`, `x`, `threads`, …; text+CHECK because platforms evolve), `auth_kind enum(oauth2, app_password, api_key, manual)`, secret columns per §6.3 (access token / app password ciphertext etc.), `refresh_ciphertext bytea NULL` + its wrapped DEK fields (or a second row kind — PROPOSED: separate columns `refresh_ciphertext`, `refresh_wrapped_dek`, same `kek_id`), `scopes text[]`, `expires_at`, `refresh_expires_at`, `external_account_id text` (platform user/page id), `external_account_label text`, `status enum(active, expired, revoked, error, disconnected)`, `last_checked_at`, `last_error text` (redacted), `connected_by → users SET NULL`, timestamps, `deleted_at`.
- **Indexes:** `(workspace_id, brand_id, provider, status)`; partial unique `(workspace_id, provider, external_account_id) WHERE deleted_at IS NULL AND external_account_id IS NOT NULL` (same account connected twice in one workspace — service decides if brand-split duplicates are allowed; PROPOSED allow per-brand by including `brand_id`).
- **Delete:** SD + immediate secret destruction on disconnect (ciphertext nulled, audit row); mappings keep history with connection SET NULL on purge.
- Detail: [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md), [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md), [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md).

#### `wordpress_sites`
- **Key fields:** `id`, `workspace_id`, `brand_id NOT NULL`, `integration_connection_id NULL → integration_connections SET NULL`, `site_url text`, `site_name text`, `wp_version text`, `default_post_status enum(draft, publish, pending, private)`, `default_category_external_id text`, `publishing_policy enum(manual, approval, automatic) NULL` (NULL = inherit brand), `status enum(active, unreachable, disconnected)`, `last_synced_at`, timestamps, `deleted_at`.
- **Constraints:** partial unique `(workspace_id, site_url) WHERE deleted_at IS NULL`; `(brand_id, status)`.

#### `wordpress_post_mappings`
- **Purpose:** DigitalRoom document ↔ WordPress post identity; prevents duplicate posts on retry/republish.
- **Key fields:** `id`, `workspace_id`, `brand_id`, `wordpress_site_id → wordpress_sites (C)`, `content_document_id → content_documents (C)`, `content_version_id NULL → content_versions SET NULL` (version last pushed), `external_post_id text NOT NULL` (confirmed only), `external_url text`, `external_status text` (publish/draft/… as last confirmed), `last_pushed_at`, `last_pulled_at`, `sync_state enum(in_sync, local_newer, remote_newer, conflict, remote_deleted)`, timestamps.
- **Constraints:** unique `(wordpress_site_id, content_document_id)`; unique `(wordpress_site_id, external_post_id)`.

#### `social_accounts`
- **Key fields:** `id`, `workspace_id`, `brand_id NOT NULL`, `platform text` (CHECK list §7.5 above), `integration_connection_id NULL SET NULL`, `external_account_id text` (page/channel/profile id, confirmed at connect), `handle text`, `display_name text`, `avatar_url text` (platform CDN URL, display only), `publishing_policy enum(manual, approval, automatic) NULL` (inherit brand), `default_timezone text`, `status enum(active, expired, disconnected, restricted)`, `capabilities jsonb` (what this account/platform allows: reels, stories, links… — refreshed from integration layer), timestamps, `deleted_at`.
- **Constraints:** partial unique `(workspace_id, platform, external_account_id) WHERE deleted_at IS NULL`; `(brand_id, platform, status)`.

#### `social_post_mappings`
- Mirror of WP mappings for social: `social_account_id (C)`, `content_document_id NULL SET NULL` (a post may be asset-only), `publishing_job_id NULL → publishing_jobs SET NULL`, `external_post_id text NOT NULL` (confirmed only), `external_url text`, `external_status text`, `published_at timestamptz`, timestamps.
- **Constraints:** unique `(social_account_id, external_post_id)`; index `(content_document_id)`.

#### `publishing_jobs` (+ merged result, R3) and `publishing_attempts`
- **Purpose:** one intent to publish one content item to one target (WP site or social account) at one time, under one policy. Fan-out to N channels = N jobs grouped by `publish_group_id uuid` (shared across siblings; no separate group table in V2 core — PROPOSED revisit if group-level approval UX needs it).
- **Scope:** `workspace_id`, `brand_id NOT NULL`.
- **Key fields:**
  - Target: `target_kind enum(wordpress, social)`, `wordpress_site_id NULL → wordpress_sites SET NULL`, `social_account_id NULL → social_accounts SET NULL`, CHECK exactly one target set (and matching `target_kind`).
  - Content: `content_document_id NULL → content_documents SET NULL`, `content_version_id NULL SET NULL`, `media_asset_ids` via `publishing_job_assets` join (ordinal, role: primary/carousel_item/cover), `payload_snapshot jsonb` (exact caption/title/body as approved — publishing must not silently pick up later edits), `calendar_event_id NULL SET NULL`, `campaign_id NULL SET NULL`.
  - Policy/approval: `publishing_policy enum(manual, approval, automatic)` (resolved at creation, snapshot), `approval_request_id NULL → approval_requests SET NULL`.
  - Schedule: `scheduled_at timestamptz NULL` (NULL = publish when approved/triggered), `timezone text` (IANA, the zone the user scheduled in), `status enum(draft, pending_approval, approved, queued, publishing, published, failed, cancelled, rejected)`.
  - Execution/result (merged `publishing_results`): `idempotency_key`, `request_fingerprint`, `attempt_count int`, `next_attempt_at`, `locked_by/at`, `external_id text NULL` (**set only on provider confirmation**), `external_url text NULL`, `published_at timestamptz NULL`, `result_payload jsonb` (redacted provider response), `error_code/message` (last error, redacted).
  - `created_by`, timestamps. No soft-delete (history); cancellation is a status.
- **Indexes:** scheduler partial `(status, scheduled_at) WHERE status IN ('approved','queued')`; `(workspace_id, brand_id, status, scheduled_at)`; `(publish_group_id)`; unique idempotency (§5); `(social_account_id, status)`, `(wordpress_site_id, status)`.
- **`publishing_attempts`** (append-only): `id`, `publishing_job_id → publishing_jobs (C)`, `attempt_number int`, `started_at`, `finished_at`, `outcome enum(succeeded, failed, timeout, rejected_by_provider, unknown)`, `http_status int NULL`, `provider_error_code text`, `error_message text` (redacted), `request_summary jsonb` (redacted; never tokens), `response_summary jsonb`. Unique `(publishing_job_id, attempt_number)`. `outcome='unknown'` (timeout after send) forces a reconcile step before any retry — duplicate-post prevention, see [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md).
- **`publishing_job_assets`:** PK `(publishing_job_id, ordinal)`, `media_asset_id → media_assets (R)`, `role text`.

### 7.6 MARKETING

#### `calendar_events`
- **Purpose:** planned moments (publish plans, shoots, deadlines, campaign milestones) — R14.
- **Key fields:** `workspace_id`, `brand_id NULL` (workspace-level events allowed), `title text`, `description text`, `event_type enum(publish_plan, campaign_milestone, content_deadline, shoot, meeting, other)`, `starts_at timestamptz`, `ends_at timestamptz NULL`, `all_day bool`, `timezone text` (IANA), `recurrence_rule text NULL` (RRULE; expansion in service), `status enum(planned, done, cancelled)`, `campaign_id NULL SET NULL`, `content_document_id NULL SET NULL`, `color text NULL`, `created_by`, timestamps, `deleted_at`.
- **Indexes:** `(workspace_id, brand_id, starts_at)`; CHECK `ends_at IS NULL OR ends_at >= starts_at`.

#### `campaigns`
- **Key fields:** `workspace_id`, `brand_id NOT NULL`, `name text`, `objective text`, `status enum(draft, active, paused, completed, archived)`, `starts_at timestamptz`, `ends_at timestamptz`, `timezone text`, `utm_defaults jsonb` (source/medium/campaign templates), `version int`, `created_by`, timestamps, `deleted_at`.
- **Indexes:** `(workspace_id, brand_id, status, starts_at DESC)`.

#### `campaign_channels`
- **Key fields:** `id`, `workspace_id`, `campaign_id → campaigns (C)`, `channel text` (`instagram`, `wordpress`, `email`, `ads_meta`, … text+CHECK), `social_account_id NULL SET NULL`, `wordpress_site_id NULL SET NULL`, `planned_posts int NULL`, `notes text`, timestamps. Unique `(campaign_id, channel, social_account_id, wordpress_site_id)` with NULLS NOT DISTINCT PROPOSED.

#### `campaign_assets`, `campaign_content` (joins, R7)
- `campaign_assets`: PK `(campaign_id, media_asset_id)`, `workspace_id`, `role text`, `ordinal int`.
- `campaign_content`: PK `(campaign_id, content_document_id)`, `workspace_id`, `role text`, `ordinal int`.
- (Documents also carry nullable `campaign_id` for the common single-campaign case; the join is authoritative when both exist — service keeps them consistent, or drop the column at Step 4 PROPOSED.)

#### `campaign_budgets`
- **Key fields:** `id`, `workspace_id`, `campaign_id (C)`, `channel text NULL` (NULL = whole campaign), `amount_minor bigint`, `currency char(3)`, `period_start date`, `period_end date`, `spent_minor bigint` (maintained from metrics/imports; source of truth for spend detail is provider data), timestamps. CHECK amounts ≥ 0, `period_end >= period_start`.

#### `tracking_links`
- **Purpose:** short/UTM links with click counting (redirect service itself is PROPOSED Step 4/5; schema ready now).
- **Key fields:** `id`, `workspace_id`, `brand_id`, `campaign_id NULL SET NULL`, `slug text`, `destination_url text`, `utm_source/medium/campaign/term/content text NULL`, `click_count bigint DEFAULT 0`, `last_clicked_at`, `is_active bool`, `expires_at NULL`, `created_by`, timestamps, `deleted_at`.
- **Constraints:** partial unique `(slug) WHERE deleted_at IS NULL` (global slug namespace if one redirect domain; per-workspace if custom domains — PROPOSED decision).

#### `campaign_metrics`
- **Purpose:** time-series performance per campaign/channel/external post.
- **Key fields:** `id`, `workspace_id`, `brand_id`, `campaign_id NULL SET NULL`, `channel text`, `social_account_id NULL SET NULL`, `external_post_id text NULL`, `metric_key text` (`impressions`, `clicks`, `spend_minor`, …), `value numeric(20,6)`, `currency char(3) NULL`, `period_start timestamptz`, `period_end timestamptz`, `source enum(provider_api, manual, import)`, `raw_payload jsonb NULL` (redacted), `collected_at timestamptz`.
- **Indexes:** `(campaign_id, metric_key, period_start)`, `(workspace_id, brand_id, channel, period_start)`. Unique `(campaign_id, channel, external_post_id, metric_key, period_start, period_end, source)` NULLS NOT DISTINCT PROPOSED for idempotent re-ingestion (upsert).


### 7.7 SEO + RESEARCH

#### `seo_projects`
- **Key fields:** `workspace_id`, `brand_id NOT NULL`, `brand_website_id NULL → brand_websites SET NULL`, `name text`, `domain text`, `target_country text` (ISO 3166-1 alpha-2), `target_language text`, `status enum(active, paused, archived)`, timestamps, `deleted_at`.
- **Indexes:** `(brand_id, status)`; partial unique `(brand_id, domain) WHERE deleted_at IS NULL`.

#### `keywords`, `keyword_groups`, `keyword_group_members`
- **`keywords`:** `id`, `workspace_id`, `brand_id`, `seo_project_id NULL → seo_projects SET NULL`, `term text`, `normalized_term text` (lower/trim; generated or service-maintained), `language text`, `country text`, `search_volume int NULL`, `difficulty numeric NULL`, `intent enum(informational, navigational, commercial, transactional) NULL`, `source enum(manual, provider, ai_suggested, import)`, `metrics_updated_at`, timestamps, `deleted_at`. Partial unique `(brand_id, normalized_term, language, country) WHERE deleted_at IS NULL`; index `(seo_project_id, search_volume DESC NULLS LAST)`.
- **`keyword_groups`:** `id`, `workspace_id`, `brand_id`, `name text`, `description text`, timestamps, `deleted_at`. Partial unique `(brand_id, lower(name))`.
- **`keyword_group_members`:** PK `(keyword_group_id, keyword_id)`, `workspace_id`, `added_at`.

#### `seo_audits`
- **Key fields:** `id`, `workspace_id`, `brand_id`, `seo_project_id → seo_projects (C)`, `audit_type enum(technical, on_page, content, full)`, `status enum(queued, running, succeeded, failed)` (runs as a worker job; `generation_job_id` not reused — audits are not AI generation; PROPOSED generic `background_jobs` if audit/automation/report job shapes converge), `score numeric NULL`, `findings jsonb` (structured issues list, schema-versioned), `started_at/finished_at`, `error_message`, `created_by`, timestamps.
- **Indexes:** `(seo_project_id, created_at DESC)`, worker partial on status.

#### `research_projects`, `research_sources`
- **`research_projects`:** `workspace_id`, `brand_id NULL` (workspace-level research allowed), `title text`, `objective text`, `status enum(active, completed, archived)`, `created_by`, timestamps, `deleted_at`.
- **`research_sources`:** `id`, `workspace_id`, `research_project_id → research_projects (C)`, `source_type enum(web, social, competitor_site, document, manual_note)`, `url text NULL`, `title text`, `excerpt text`, `captured_at timestamptz`, `media_asset_id NULL SET NULL` (screenshot/file), `reliability enum(high, medium, low) NULL`, timestamps. Index `(research_project_id, source_type)`.

#### `competitor_profiles`
- **Key fields:** `workspace_id`, `brand_id NOT NULL` (competitor *of* a brand), `name text`, `website_url text`, `social_handles jsonb` (platform → handle/url; display data), `notes text`, `last_checked_at`, timestamps, `deleted_at`.
- **Indexes:** `(brand_id, lower(name))`.

#### `content_opportunities`
- **Purpose:** research/SEO-derived ideas awaiting conversion into content/campaigns.
- **Key fields:** `workspace_id`, `brand_id`, `research_project_id NULL SET NULL`, `seo_project_id NULL SET NULL`, `keyword_id NULL → keywords SET NULL`, `competitor_profile_id NULL SET NULL`, `title text`, `rationale text`, `opportunity_type enum(article, social_series, video, product_page, other)`, `priority enum(low, medium, high)`, `status enum(new, accepted, rejected, converted)`, `converted_content_document_id NULL → content_documents SET NULL`, `converted_campaign_id NULL SET NULL`, `created_by`, timestamps, `deleted_at`.
- **Indexes:** `(brand_id, status, priority)`.

### 7.8 AUTOMATION

#### `automation_workflows`, `workflow_versions`, `workflow_triggers`, `workflow_steps`
- **`automation_workflows`:** `id`, `workspace_id`, `brand_id NULL` (NULL = workspace workflow; steps still act within brand grants of the executing identity), `name text`, `description text`, `status enum(draft, active, paused, archived)`, `current_version_id NULL → workflow_versions`, `version int` (optimistic concurrency), `created_by`, timestamps, `deleted_at`.
- **`workflow_versions`:** insert-only snapshots: `id`, `workspace_id`, `automation_workflow_id → automation_workflows (C)`, `version_number int`, `definition jsonb` (full graph, schema-versioned), `change_note text`, `created_by`, `created_at`. Unique `(automation_workflow_id, version_number)`.
- **`workflow_triggers`:** normalised out of the definition because the scheduler must query them: `id`, `workspace_id`, `automation_workflow_id (C)`, `trigger_type enum(schedule, event, webhook, manual)`, `cron_expression text NULL`, `timezone text NULL` (IANA; required for schedule), `event_key text NULL` (e.g. `content.approved`), `webhook_secret_fingerprint text NULL` + encrypted secret columns if inbound webhooks sign with a DigitalRoom-issued secret (§6.3 pattern), `is_enabled bool`, `next_run_at timestamptz NULL`, timestamps. Index partial `(next_run_at) WHERE is_enabled AND trigger_type='schedule'`.
- **`workflow_steps`:** normalised for execution tracking: `id`, `workflow_version_id → workflow_versions (C)`, `step_key text` (stable within version), `step_type enum(generate_content, generate_image, tryon, create_document, request_approval, publish, notify, wait, condition, http_request)` PROPOSED set, `config jsonb` (schema-versioned per type; references entities by ID, never embeds secrets), `ordinal int`, `on_failure enum(stop, continue, retry)`. Unique `(workflow_version_id, step_key)`.
- Rationale: definition JSON is the editable source; triggers/steps are projections written in the same transaction on version publish. If projection drift becomes a problem, drop `definition` and edit steps directly (PROPOSED review Step 5).

#### `workflow_executions` (+ step runs)
- **`workflow_executions`:** `id`, `workspace_id`, `brand_id NULL`, `automation_workflow_id → automation_workflows (R)`, `workflow_version_id → workflow_versions (R)`, `trigger_type text`, `trigger_payload jsonb` (redacted), `status enum(queued, running, waiting_approval, succeeded, failed, cancelled)`, `idempotency_key text` (unique per workspace, §5), `started_at/finished_at`, `error_message`, `created_by NULL` (NULL = system), timestamps.
- **`workflow_step_runs`:** `id`, `workflow_execution_id (C)`, `workflow_step_id → workflow_steps (R)`, `status enum(pending, running, succeeded, failed, skipped, waiting)`, `attempt_count int`, `input_summary jsonb`, `output_summary jsonb` (redacted; entity IDs produced), `generation_job_id NULL SET NULL`, `publishing_job_id NULL SET NULL`, `started_at/finished_at`, `error_message`. Unique `(workflow_execution_id, workflow_step_id, attempt_count)` or append attempts as rows PROPOSED.
- **Indexes:** `(automation_workflow_id, created_at DESC)`, worker partial on execution status.

#### `approval_requests`
- **Purpose:** human gate for approval-policy publishing and workflow steps.
- **Key fields:** `id`, `workspace_id`, `brand_id NOT NULL`, `subject_type enum(publishing_job, content_document, workflow_execution, campaign)`, `subject_id uuid` (polymorphic — integrity via service + subject tables' FK back-reference where critical, e.g. `publishing_jobs.approval_request_id`), `requested_by → users SET NULL`, `assigned_role_key text NULL` / `assigned_user_id NULL`, `status enum(pending, approved, rejected, expired, cancelled)`, `decision_note text`, `decided_by NULL`, `decided_at`, `expires_at`, `snapshot jsonb` (what was approved — payload hash at minimum: `payload_fingerprint text`), timestamps.
- **Indexes:** `(workspace_id, brand_id, status, created_at DESC)`, `(assigned_user_id, status)`, `(subject_type, subject_id)`.
- **Rule:** approval is bound to the payload fingerprint; editing the payload after approval invalidates it (new request required) — enforced in service, recorded here.

#### `notifications`
- **Key fields:** `id`, `workspace_id`, `user_id → users (C)` (recipient), `brand_id NULL`, `kind text` (`approval_requested`, `publishing_failed`, `generation_succeeded`, …), `title text`, `body text`, `entity_type text NULL`, `entity_id uuid NULL`, `read_at timestamptz NULL`, `created_at`.
- **Indexes:** `(user_id, read_at, created_at DESC)` partial `WHERE read_at IS NULL` for unread counts. Retention: hard-delete read notifications after PROPOSED 90 days.

#### `analytics_snapshots` (R9)
- **Key fields:** `id`, `workspace_id`, `brand_id NULL`, `metric_key text`, `dimensions jsonb` (channel/account/campaign ids as strings), `period_start timestamptz`, `period_end timestamptz`, `granularity enum(hour, day, week, month)`, `value numeric(20,6)`, `source enum(computed, provider_api, import)`, `computed_at timestamptz`.
- **Constraints:** unique `(workspace_id, brand_id, metric_key, dimensions, period_start, granularity)` NULLS NOT DISTINCT PROPOSED (upsert on recompute); index `(workspace_id, metric_key, period_start DESC)`.

#### `report_exports`
- **Key fields:** `id`, `workspace_id`, `brand_id NULL`, `report_type text`, `parameters jsonb`, `format enum(csv, xlsx, pdf)`, `status enum(queued, running, succeeded, failed, expired)`, `media_asset_id NULL → media_assets SET NULL` (export file in exports bucket, short retention), `requested_by`, `expires_at`, `error_message`, timestamps.
- **Indexes:** `(workspace_id, requested_by, created_at DESC)`, worker partial on status.

### 7.9 USAGE

#### `usage_records` (append-only)
- **Purpose:** metering for quotas, cost estimates, abuse limits (BYOK: not billing truth).
- **Key fields:** `id`, `workspace_id`, `brand_id NULL`, `usage_type enum(ai_tokens_input, ai_tokens_output, ai_images, ai_tryon_jobs, storage_bytes, publishing_posts, api_calls)` PROPOSED set, `quantity numeric(20,6)`, `unit text`, `provider_key NULL`, `ai_model_id NULL SET NULL`, `generation_job_id NULL SET NULL`, `publishing_job_id NULL SET NULL`, `estimated_cost_minor bigint NULL`, `currency char(3) NULL`, `recorded_at timestamptz`, `metadata jsonb` (redacted).
- **Indexes:** `(workspace_id, usage_type, recorded_at DESC)`, `(brand_id, recorded_at DESC)`, `(generation_job_id)`.
- **Delete:** never by app; monthly rollup into `analytics_snapshots` + archival PROPOSED.

## 8. Relationship summary (cardinalities)

- `users` N—N `workspaces` via `workspace_members`; member N—N `roles` via `member_roles`; role N—N `permissions`.
- `workspaces` 1—N `brands`; member N—N `brands` via `brand_member_access` (within one workspace).
- `brands` 1—N documents, assets (mostly), products, social accounts, WP sites, campaigns, SEO projects, competitors; 1—N voice profiles/guidelines/websites.
- `content_documents` 1—N `content_versions` 1—N `content_blocks`; document N—1 campaign (optional) + N—N via `campaign_content`.
- `generation_jobs` N—N assets in (`generation_job_inputs`), 1—N outputs (asset or content version); job N—1 credential/model/provider.
- `publishing_jobs` N—1 target (WP site XOR social account), 1—N attempts, N—N assets, N—1 approval request (optional), siblings share `publish_group_id`.
- `automation_workflows` 1—N versions 1—N steps; 1—N triggers; 1—N executions 1—N step runs; step runs reference generation/publishing jobs they spawned.
- `integration_connections` 1—N social accounts / WP sites (one OAuth grant may expose several pages/accounts).

## 9. Constraints catalogue (highlights, CONFIRMED)

1. Exactly-one-target CHECK on `publishing_jobs`; exactly-one-output CHECK on `generation_job_outputs`.
2. Partial uniques for slugs, SKUs, primary voice/website/asset, external IDs, idempotency keys (§5, §7).
3. `CHECK (byte_size >= 0)`, money `>= 0` where negative is meaningless, `ends_at >= starts_at`, `attempt_count >= 0`.
4. Status/kind CHECKs or enums per §4.4; platform/provider strings validated against catalogue/CHECK lists.
5. Composite `(workspace_id, brand_id)` FKs (§4.2) PROPOSED-adopt Step 2.
6. No `ON DELETE CASCADE` from `users`/`workspaces`/`brands` into history tables (jobs, attempts, audit, usage): SET NULL + snapshots, or RESTRICT at purge.

## 10. Deletion and retention summary

| Class | Behaviour |
|---|---|
| User content (documents, assets, brands, campaigns…) | Soft-delete → retention window (PROPOSED 30 days) → purge job: delete objects/variants, verify, hard-delete rows, audit |
| History (jobs, attempts, versions, audit, usage, metrics) | No soft-delete; archival/partitioning PROPOSED when volume demands; never cascade-deleted by content purge (SET NULL + snapshots) |
| Secrets (credentials, connections) | Disconnect/revoke destroys ciphertext immediately; row soft-deleted for audit, purged later |
| Sessions/tokens | Hard delete on expiry/revocation cleanup |
| Notifications, report exports | Time-based hard delete / expiry (exports bucket lifecycle, storage doc) |
| Human-model sensitive assets | Consent withdrawal → expedited purge path, verified, audited |

## 11. Migration strategy (CONFIRMED approach)

- **Alembic, expand → deploy → contract.** Every schema change ships as: (1) expand migration (additive: new tables/columns nullable, new indexes `CREATE INDEX CONCURRENTLY` where table is large), (2) application deploy that writes both / reads new with fallback, (3) backfill job (batched, idempotent, resumable), (4) contract migration (NOT NULL, drop old columns) in a later release. No migration mixes expand and contract for the same column.
- **Zero-downtime rules:** no long-lock DDL in peak path; `NOT NULL` only via `CHECK ... NOT VALID` → validate → set; enum additions isolated (cannot run inside a transaction block with other DDL in older Postgres — own migration, `autocommit`); renames are add-new + backfill + drop-old, never in-place while old code runs; every migration has a tested downgrade or an explicit "forward-only, restore from backup" note.
- **Seed data** (permissions, system roles, providers, capabilities, model catalogue) via idempotent seed migrations/scripts keyed on natural keys (`ON CONFLICT DO UPDATE`), never manual DB edits.
- **Environments:** same migration chain local → staging → production; production migration runs as a release step with backup taken first (see [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) backups), never from a developer laptop against prod.
- **Partitioning PROPOSED** (not Step 2): `audit_logs`, `usage_records`, `campaign_metrics`, `analytics_snapshots` by month when row counts justify; design keys (`recorded_at`/`created_at` in indexes) already anticipate it.

## 12. V1 → V2 absorption mapping (Steps 2–3)

V1 prototypes (`../backend`, `../web`, `../android`) and V1 docs (`../docs/`) are absorbed, not discarded (CONFIRMED direction; exact V1 table names to be verified against the V1 backend at Step 2 start — this mapping is by concept):

| V1 concept | V2 home | Migration notes |
|---|---|---|
| Users / auth | `users`, `refresh_tokens`, `user_preferences` | Password hashes carried if Argon2id/bcrypt-compatible, else forced reset; V1 sessions invalidated at cutover |
| (no workspaces/brands) | `workspaces`, `workspace_members`, `member_roles`, `brands`, `brand_member_access` | **Backfill:** create one default workspace per existing user (owner role) and one default brand per workspace ("My Brand", rename prompt in UI); assign all V1 rows to them; `brand_id` nullable during backfill, NOT NULL in contract migration |
| Human models + reference photos | `human_models`, `model_reference_images`, `media_assets` (`privacy_class='sensitive'`) | Local files → S3 migration per storage doc; consent status defaults `unknown` (must be confirmed before commercial publishing) |
| Products + images | `products`, `product_reference_images`, `media_assets` | SKU collisions resolved per-brand (dedupe suffix + report) |
| Try-on jobs + results | `generation_jobs` (`job_type='fashion_tryon'`) + `fashion_tryon_job_details` + outputs as `media_assets` | Provider job ids preserved; statuses mapped to V2 enum; unknown V1 statuses → `failed` with `error_code='v1_migration'` |
| Generated images | `media_assets` (`origin='generated'`, `generation_job_id` set where known) | Orphan files with no DB row: quarantine import, owner review, never auto-publish |
| Provider API keys (if any stored in V1) | `ai_credentials` | **Never migrate plaintext into plaintext:** re-encrypt into §6.3 columns during migration, or preferably require re-entry in V2 UI and delete V1 copies; decision at Step 2, default re-entry |
| Local file paths | `storage_bucket` + `storage_key` | Path column dropped in contract phase after checksum verification |

Cutover is a planned maintenance window (PROPOSED) rather than dual-write: V1 is a prototype with no production tenant load assumed — **open question Q3** below.

## 13. Multi-tenancy isolation enforcement

### 13.1 Application layer (CONFIRMED, primary)
- Every repository/query function takes an explicit tenant context (`workspace_id`, optional `brand_id`, actor + permissions) — no unscoped "get by id" helpers for tenant tables. Fetch-by-id always includes scope predicates; a cross-tenant id returns 404 (not 403) to avoid existence leaks (API spec).
- Brand scope: if the actor lacks `brands.access_all`, queries add `brand_id IN (granted brands)`; workspace-level rows (`brand_id IS NULL`) require the relevant workspace permission.
- Workers run with the job row's own `workspace_id`/`brand_id` as context; a job can never touch another tenant's assets/credentials (asserted before provider calls and publishing).
- Automated tests: cross-workspace and cross-brand access tests per resource are a Step 2 acceptance gate (see [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)).

### 13.2 Database layer (CONFIRMED)
- Composite FKs (§4.2), scope columns NOT NULL, partial uniques including scope — a bug in one query cannot create cross-tenant references.
- App DB role has no DDL rights; migrations run under a separate role. `audit_logs`/`usage_records` INSERT+SELECT only for app role PROPOSED.

### 13.3 Row-Level Security (PROPOSED)
- RLS policies `USING (workspace_id = current_setting('app.workspace_id')::uuid)` on tenant tables, set per-transaction by the backend; brand policy layered similarly.
- Pros: defence-in-depth against query bugs. Cons: connection-pooling/session-var pitfalls, worker/system contexts need bypass role, debugging cost, performance testing needed.
- Recommendation: implement application scoping + composite FKs in Step 2; prototype RLS in Step 5 hardening with load tests; enable before opening multi-workspace signups. **Decision needed (Q1).**

## 14. Open questions

- **Q1:** RLS in Step 2 or Step 5? (Recommendation: Step 5 prototype, §13.3.)
- **Q2:** Brand access model: `access_level` enum vs full brand roles (§7.1)? Affects permission checks everywhere.
- **Q3:** V1 cutover: maintenance window vs dual-write (§12)? Depends on whether V1 has real users/data by Step 2.
- **Q4:** UUIDv7 vs UUIDv4 (§4.1) — confirm Postgres/app support at Step 2.
- **Q5:** `human_models.brand_id` nullable (shared across brands) vs strict per-brand (§7.4)?
- **Q6:** Tracking-link slug namespace: global vs per-workspace/custom domain (§7.6)?
- **Q7:** Retention windows: soft-delete purge (30d?), job/audit/usage archival periods (§10) — owner/legal decision.
- **Q8:** Generic `background_jobs` for audits/exports/imports vs per-domain job tables (§7.7)? Revisit when third job shape appears.

## 15. Related documents

[SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md) · [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)
