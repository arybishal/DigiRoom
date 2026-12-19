# WordPress Integration — DigitalRoom

**Product:** DigitalRoom — AI Digital Marketing Operating System (Product Blueprint V2)
**Date:** 2026-12-19 · **Status:** Step 1 V2, documentation only · Module 06 (major integration priority, **CONFIRMED**)
**Related:** [Integration Architecture](INTEGRATION_ARCHITECTURE.md) · [Content Engine](CONTENT_ENGINE_ARCHITECTURE.md) · [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md) · [Security & Privacy](SECURITY_AND_PRIVACY.md)
**Evidence:** `../research/wordpress-searchconsole.md` — official sources only (developer.wordpress.org, developer.wordpress.com, developers.google.com), accessed 2026-12-19. UNVERIFIED items are labelled and must be confirmed at implementation.

---

## 1. Scope

Multiple WordPress websites per workspace/brand: connection management + testing, posts, pages, categories, tags, media library, create/edit/draft/publish/schedule, featured + in-article images with alt text/captions, SEO metadata where genuinely supported, preview, publishing history, failed-publish recovery, external post synchronisation.

Primary target: **self-hosted WordPress.org** sites via core REST API. **WordPress.com / Jetpack** sites use a different hosted API (`public-api.wordpress.com`, OAuth2 required for all authenticated requests, different endpoint shapes — Verified) and therefore a **separate connector** (**PROPOSED** Step 5), never a credential swap on the self-hosted connector. Multisite: each subsite is a separate connection; Application Password availability on multisite is **UNVERIFIED**.

## 2. API shape (Verified)

- Distributed API: each site is its own root, `https://example.com/wp-json/wp/v2/...` with pretty permalinks, or `?rest_route=/wp/v2/...` without. Discovery via index endpoint/`Link` headers; `OPTIONS` self-documents capabilities.
- Core resources used: `posts`, `pages`, `media`, `categories`, `tags`, `users` (+ `users/me`), `types`, `statuses`, `taxonomies`, `search`, post/page `revisions`. Custom post types/taxonomies appear only if registered `show_in_rest => true`.
- Posts: list/create/get/update/delete; writable `title`, `content`, `excerpt`, `slug`, `status` (`publish`/`future`/`draft`/`pending`/`private`), `date`/`date_gmt`, `featured_media` (media ID), `categories`/`tags` (term ID arrays), `meta` (restricted, §6), `author`, `sticky`, comment/ping status. Pages mirror posts (page-only fields partially UNVERIFIED).
- Pagination: `per_page` capped at 100, `X-WP-Total`/`X-WP-TotalPages` headers.
- **No core rate limiting is documented** (verified handbook absence); host/security-plugin limits vary per site — DigitalRoom applies conservative per-site concurrency and backoff (see [Integration Architecture](INTEGRATION_ARCHITECTURE.md)).

## 3. Authentication and least privilege (Verified)

**Default: Application Passwords** (WordPress ≥ 5.6): per-user, per-application, revocable, hashed at rest, shown once, cannot log into wp-admin; sent as HTTP Basic Auth; **HTTPS required by default**. No scopes, no expiry — the credential inherits **all capabilities of its user**, so least privilege is achieved by *which user* connects:

- **Dedicated connection user (CONFIRMED design rule):** onboarding instructs creating a dedicated WordPress user for DigitalRoom, never the owner's admin account.
- **Author** is the minimum viable role (publish/schedule own posts + `upload_files`). **Editor** is required to edit others' posts, manage categories/tags, or publish pages. **Administrator is discouraged** unless site-settings access is genuinely needed. Contributor cannot publish or upload — connection test must say so plainly.
- Cookie+nonce auth is same-site only and unusable for DigitalRoom's external backend. OAuth/JWT require per-site plugins — optional path only, not default (plugin landscape UNVERIFIED).

**Connection preflight (every connect + health check):** index discovery → `GET /wp/v2/users/me?context=edit` (verifies credentials, returns roles/capabilities) → capability report in UI ("can publish ✓, can upload ✓, cannot manage categories — Editor role needed") → detect failure modes distinctly: non-HTTPS, Application Passwords disabled by plugin/filter, Authorization header stripped by host, REST blocked by security plugin, plain-permalink fallback needed.

Credentials are vault-encrypted server-side (see [Integration Architecture](INTEGRATION_ARCHITECTURE.md)); never exposed to Android/Web.

## 4. Content conversion: blocks ⇄ Gutenberg (Verified constraints)

- Post `content` in `edit` context carries `raw` (serialized block markup) and `rendered` (HTML). DigitalRoom's block document model (see [Content Engine](CONTENT_ENGINE_ARCHITECTURE.md)) serialises to **core block markup** (paragraph, heading, image with media ID, list, quote, table) for a native editor experience; plain HTML without block delimiters renders but does not decompose into blocks.
- **Round-trip rule:** editing an existing post fetches `context=edit`, preserves unknown/third-party blocks verbatim as raw blocks, and never rewrites content from `rendered` HTML.
- Title/excerpt `raw` behaviour is **UNVERIFIED** in retrieved text — confirm at implementation before relying on it.

## 5. Media workflow (Verified + labelled gaps)

- Upload via `POST /wp/v2/media` (binary body with `Content-Disposition` filename + content type, or multipart `file` field — exact two-form behaviour **partially UNVERIFIED**, confirm against the Media reference at implementation).
- Set `alt_text`, `caption`, `description`, title on the media item after upload (schema fields Verified).
- Featured image: `featured_media` = attachment ID on post create/update. In-article images: uploaded media URL/ID embedded in block markup at the chosen position — there is no separate attach-to-position API.
- Media library browsing/sync uses paginated `GET /wp/v2/media`; DigitalRoom records the WordPress media ID ↔ asset mapping to avoid duplicate uploads of the same asset to the same site.

## 6. SEO metadata limitation (Verified core behaviour; plugin behaviour UNVERIFIED)

Core REST exposes post `meta` **only for keys registered with `show_in_rest => true`**; protected meta (keys starting `_`) is not exposed and defaults to denying REST writes. SEO plugins (Yoast/RankMath style) store data in protected meta; whether current versions register it for REST is **UNVERIFIED** and must be assumed **not writable via core REST by default**.

**Strategy (PROPOSED, in order):**

1. **Baseline that always works:** post title, slug, excerpt, categories/tags, image alt text — presented honestly as the SEO fields DigitalRoom controls.
2. **Detection:** at connection time, inspect the REST index/`OPTIONS` schema for plugin-registered fields; use SEO meta fields **only if actually present** on that site, labelled per-site ("Yoast fields detected on this site").
3. **Optional companion plugin:** a small DigitalRoom plugin the user installs to register SEO meta with `show_in_rest` + auth callback — offered, never required, with its own security review before release.
4. Per-plugin verification (Yoast, RankMath, others) is a Step 4 research task; marketing copy must not promise SEO-meta writing until verified per plugin/version.

## 7. Scheduling: WordPress `future` vs DigitalRoom scheduler (Verified caveat)

WordPress scheduling (`status=future` + future date) is published by **WP-Cron**, which is triggered by site visits/loopback requests, not a daemon — low-traffic or loopback-blocked sites suffer late/"missed schedule" posts (Verified).

**Design (PROPOSED):** DigitalRoom's scheduler is authoritative — at due time it publishes via REST `status=publish` and records the confirmed post ID/URL (see [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md)). WordPress-native `future` is offered as an explicit per-site option only with the WP-Cron caveat shown, plus post-time verification (re-fetch status) and missed-schedule recovery action. A job is never marked successful merely because the request was sent (**CONFIRMED**).

## 8. Article-to-WordPress workflow (CONFIRMED user journey)

1. Create/generate article in Content Studio (writing rules + brand context applied).
2. Generate/select featured + in-article images; insert at chosen block positions; set alt text/captions.
3. Configure metadata: slug, excerpt, categories/tags (fetched live from the chosen site; create terms only if capability allows), SEO fields per §6 capability.
4. Choose website (capability-checked), preview rendered result (DigitalRoom preview + optional WordPress draft preview link).
5. Publish now, save as WordPress draft, or schedule (DigitalRoom scheduler default) — under manual/approval/automatic policy.
6. Record mapping (DigitalRoom document version ↔ WordPress post ID/URL/status), publishing attempt history, and failure recovery (retry, edit-and-retry, publish-as-draft fallback).

## 9. Synchronisation and recovery

- **External changes:** periodic/on-demand sync compares WordPress `modified_gmt` + status against the mapping; external edits surface as conflicts (keep mine / take theirs / merge manually) — never silent overwrite in either direction.
- **Failed publishing:** attempt history with mapped error (auth, capability, media, validation, host block), one-tap retry after fixing cause, idempotency via mapping + slug check to prevent duplicate posts on retry-after-unknown-outcome (search by slug/mapping before re-creating).
- Revisions endpoints exist (`/posts/<id>/revisions`); restore semantics **UNVERIFIED** — DigitalRoom version history remains authoritative for its own documents.

## 10. Search Console companion (SEO Studio, Verified summary)

Google Search Console API: OAuth 2.0 only (API keys do not grant private data access); request `webmasters.readonly` by default, write scope only for sitemap submission. Search Analytics: clicks/impressions/CTR/position by query/page/country/device/date; final data lags **2–3 days**, top-rows-only, max 50,000 rows/day/search-type, free of charge with generous quotas. Design: daily incremental sync into DigitalRoom snapshots (history retention window **UNVERIFIED** — snapshotting protects against it), metrics labelled with data date and freshness. No indexing-request capability in this API (URL Inspection is read-only).

## 11. Open questions

- Yoast/RankMath REST meta registration per current version (Step 4 verification; companion-plugin decision).
- Media upload exact argument forms; settings endpoint fields/capability (site timezone); term-create capability check; title/excerpt raw behaviour.
- Multisite Application Password availability; WordPress.com connector timing.
- Custom post type support scope (products/events) — **PROPOSED** read/list first, write after core posts/pages prove out.

## 12. Sources (official, accessed 2026-12-19)

developer.wordpress.org/rest-api/reference · /reference/posts · /reference/media · /reference/users · /advanced-administration/security/application-passwords · /rest-api/using-the-rest-api/pagination · /reference/functions/check_and_publish_future_post · /advanced-administration/wordpress/loopback · developer.wordpress.com/docs/api/getting-started · developers.google.com/webmaster-tools (authorizing, searchanalytics/query, limits, pricing). Full numbered list in `../research/wordpress-searchconsole.md`.
