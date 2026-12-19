# Research Note — WordPress REST API + Application Passwords & Google Search Console API

**Project:** DigitalRoom (Product Blueprint V2) — documentation only
**Accessed:** 2026-12-19
**Sources:** Official documentation only — developer.wordpress.org, developer.wordpress.com, developers.google.com. Anything not confirmed from those sources is marked **UNVERIFIED**.

---

## Part 1 — WordPress REST API (self-hosted / WordPress.org)

### 1.1 Shape of the API

- The REST API is **distributed**: it lives on each individual site; there is no central API root. Discovery via the index endpoint and `Link` headers; `OPTIONS` on any endpoint self-documents capabilities. JSON only, HAL-style `_links`/`_embedded`. Public data is anonymous-readable; private data and writes require authentication. [1]
- Base route pattern: `https://example.com/wp-json/wp/v2/...` (pretty permalinks). Without pretty permalinks, routes are passed as `?rest_route=/wp/v2/...`. [2][3]
- Core resources relevant to DigitalRoom (base routes): [1]

  | Resource | Base route |
  |---|---|
  | Posts | `/wp/v2/posts` |
  | Post Revisions | `/wp/v2/posts/<id>/revisions` |
  | Pages | `/wp/v2/pages` |
  | Page Revisions | `/wp/v2/pages/<id>/revisions` |
  | Media | `/wp/v2/media` |
  | Categories | `/wp/v2/categories` |
  | Tags | `/wp/v2/tags` |
  | Users | `/wp/v2/users` (incl. `/wp/v2/users/me`) |
  | Post Types | `/wp/v2/types` |
  | Post Statuses | `/wp/v2/statuses` |
  | Settings | `/wp/v2/settings` |
  | Taxonomies | `/wp/v2/taxonomies` |
  | Search | `/wp/v2/search` |
  | Comments | `/wp/v2/comments` |
  | Block Types / Blocks / Block Renderer | `/wp/v2/block-types`, `/wp/v2/blocks`, `/wp/v2/block-renderer` |

- Custom post types/taxonomies appear only if registered with `show_in_rest => true`. [4]

### 1.2 Posts endpoint — fields and operations

Verified from the Posts reference [5]:

- `GET /wp/v2/posts` (list; default `status=publish`, `per_page=10`), `POST /wp/v2/posts` (create), `GET /wp/v2/posts/<id>`, `POST /wp/v2/posts/<id>` (update), `DELETE /wp/v2/posts/<id>` (`force` bypasses Trash).
- Key writable fields: `date` / `date_gmt`, `slug`, `status`, `password`, `title`, `content`, `author`, `excerpt`, `featured_media` (integer media ID), `comment_status`, `ping_status`, `format`, `meta`, `sticky`, `template`, `categories` (array of term IDs), `tags` (array of term IDs).
- Read-only: `id`, `link`, `guid`, `type`, `modified` / `modified_gmt`; edit-context only: `permalink_template`, `generated_slug`, `password`.
- **Statuses:** `publish`, `future`, `draft`, `pending`, `private`. [5]
- List filters include `search`, `after`/`before`, `modified_after`/`modified_before`, `author`, `categories`, `tags`, `slug`, `status`, `sticky`, `orderby`, `context` (`view`/`embed`/`edit`). [5]
- Pages mirror posts at `/wp/v2/pages` (plus page hierarchy fields — exact page-only fields **UNVERIFIED** in this pass). [1]

### 1.3 Scheduling (`future` status)

- Scheduling = create/update with `status=future` and a future `date`/`date_gmt`. Publication is triggered by WP-Cron: the `publish_future_post` cron event invokes `check_and_publish_future_post()`, which publishes only if the post is still `future` and its GMT time has passed; if fired early it reschedules itself. [6]
- **Reliability caveat (verified):** WP-Cron is triggered by site visits / loopback requests, not a system daemon. If loopbacks fail or the site gets no traffic, scheduled posts can be late or missed ("missed schedule"). Site Health tests scheduled events and warns scheduling posts may not work as intended when cron fails. [7][8]
- **Design implication:** DigitalRoom must not treat "sent to WordPress as future" as "will publish on time." Verify after the scheduled time by re-fetching the post status; surface missed-schedule recovery (re-publish action) in the publishing engine. Alternative: keep scheduling in DigitalRoom and publish at the due time via REST `status=publish`.

### 1.4 Media endpoint

- `GET/POST /wp/v2/media`, `GET/POST/DELETE /wp/v2/media/<id>`. [1][9]
- Upload: POST the binary as raw body with `Content-Disposition: attachment; filename="..."` and the file's `Content-Type`, or as multipart form field `file`. (Upload mechanics from reference examples; the exact two-form behaviour is **partially UNVERIFIED** from the official page text retrieved — confirm against the Media reference "Create a Media Item" arguments at implementation time.)
- Verified media schema fields: `alt_text` (string), `caption` (object), `description` (object), `media_type` (`image`/`file`, read-only), `mime_type` (read-only), `meta`, `template`. [9] Alt text/caption/title can be set on the media item via update after upload.
- **Featured image:** set `featured_media` = attachment ID on the post/page create or update call. [5]
- In-article images: embed the uploaded media URL/ID inside post `content` (see §1.6); there is no separate "attach to position" API.

### 1.5 Categories, tags, users, settings

- Categories `/wp/v2/categories` and tags `/wp/v2/tags`: standard term CRUD (create requires term-management capability — see §1.8). Assign to posts by term ID arrays. [1][5]
- Users `/wp/v2/users`, current user `/wp/v2/users/me`. `context=edit` exposes `username`, `email`, `roles`, `capabilities`, `extra_capabilities` (read-only). Listing users in edit context or filtering by role/capability requires `list_users`. [10][11]
  - **Connection-test pattern:** `GET /wp/v2/users/me?context=edit` verifies credentials and returns the user's roles/capabilities — use it to preflight whether the connected user can publish/upload before offering those actions.
- Settings `/wp/v2/settings`: site settings resource exists in core [1]; exact fields and the capability required (expected `manage_options`) are **UNVERIFIED** in this pass — confirm from the Settings reference before relying on it (e.g. for site title/timezone). Site timezone matters for interpreting `date` vs `date_gmt`.

### 1.6 Gutenberg block content in REST

- Post `content` is an object; in `edit` context it carries `raw` (the stored serialized block markup) and `rendered` (filtered HTML). The block editor itself parses `post.content.raw` into blocks and serializes back into `post_content` on save. [12]
- Block markup is HTML with block delimiter comments (e.g. `<!-- wp:paragraph -->...<!-- /wp:paragraph -->`); a block's `save` output is serialized into `post_content`. Plain HTML without block delimiters is valid content (renders as classic/freeform content) but will not decompose into native blocks in the editor. [13][14]
- **Design implication:** DigitalRoom's article→WordPress converter should emit serialized core-block markup (paragraph, heading, image with media ID, list, quote, table) for a native editing experience, and must round-trip safely: when editing an existing post, fetch `context=edit`, preserve unknown blocks verbatim, and never rewrite `content` from `rendered` HTML (that destroys block structure).
- `title`/`excerpt` are likewise objects with `raw`/`rendered` in edit context (pattern verified for content; title/excerpt raw behaviour **UNVERIFIED** in retrieved text — confirm at implementation).

### 1.7 SEO metadata limitations (Yoast / RankMath)

- Core REST exposes a post `meta` object, but **only meta keys registered with `show_in_rest => true`** (via `register_meta`/`register_post_meta`) are readable/writable through it; unregistered or protected meta (keys beginning with `_`) is not exposed, and protected meta defaults to an auth callback that denies REST writes. [15][16]
- SEO plugins store their data in protected post meta (e.g. Yoast/RankMath `_yoast_wpseo_*` / `rank_math_*` style keys). Whether current Yoast SEO / Rank Math versions register those keys with `show_in_rest` was **not verified from official WordPress documentation** (plugin behaviour is outside developer.wordpress.org core docs) — treat as **UNVERIFIED / assume NOT writable via core REST by default**.
- **Design implication:** Do not promise "set Yoast/RankMath meta title/description/focus keyword via REST" as a core capability. Options to document: (a) rely on post title/excerpt/slug (core fields) as the SEO baseline; (b) detect plugin-registered REST fields at connection time via the index/`OPTIONS` schema and use them only if present; (c) optional companion plugin on the user's site that registers the meta with `show_in_rest` + auth callback. Any of these needs per-plugin verification during Step 4 research.

### 1.8 Authentication options

**a) Application Passwords (recommended for DigitalRoom server-side connections)** [17]

- Introduced in **WordPress 5.6** (Dec 2020). Revocable, per-application, per-user credentials; stored hashed; shown once; cannot log into wp-admin.
- Used via HTTP Basic Auth: `Authorization: Basic base64(username:application_password)`.
- **HTTPS required by default:** available only when requests are served over HTTPS (local-environment exception exists in core; filters `wp_is_application_passwords_available` / `..._for_user` can disable or restrict). Security plugins may disable them.
- Created in wp-admin Users → Profile → Application Passwords, or via WP-CLI. Spaces in the displayed password are cosmetic.
- No scopes and no expiry: an Application Password inherits **all capabilities of its user**. Least-privilege therefore means connecting a dedicated user with only the needed role (see §1.9).
- Operational failure modes: Authorization header stripped by some CGI/FastCGI hosts; feature disabled by plugin/filter; non-HTTPS site. Connection test must distinguish these. [3][17]

**b) Cookie + nonce (same-site only)**

- Standard method for code running inside WordPress (themes/plugins/block editor): logged-in cookie plus `wp_rest` nonce sent as `X-WP-Nonce` header (or `_wpnonce` param). Without a nonce the request runs as user 0 (unauthenticated). Explicitly only applicable when the REST API is used inside WordPress with a logged-in user — **not usable for DigitalRoom's external backend**. [18]

**c) Plugin-based auth (OAuth 1.0a / JWT / Basic Auth plugins)**

- Core ships no OAuth/JWT for self-hosted sites; the handbook points to authentication plugins for remote-app alternatives. These require installing a plugin on every connected site, with plugin-specific security/maintenance risk — document as optional, not the default path. (Exact plugin names/status **UNVERIFIED** in retrieved official text.) [18]

### 1.9 Permissions / capabilities

Default roles: Super Admin (multisite), Administrator, Editor, Author, Contributor, Subscriber. [19] Capability semantics verified from core references: [20][21]

| Action | Capability needed | Default roles that have it |
|---|---|---|
| Create/edit own drafts & pending posts | `edit_posts` | Contributor, Author, Editor, Administrator |
| Publish / schedule own posts | `publish_posts` | Author, Editor, Administrator (Contributor cannot publish — posts go to `pending`) |
| Edit others' posts | `edit_others_posts` | Editor, Administrator |
| Edit published posts | `edit_published_posts` | Author (own), Editor, Administrator |
| Upload media | `upload_files` | Author, Editor, Administrator (**Contributor cannot upload**) |
| Manage categories/tags | `manage_categories` (terms) | Editor, Administrator (exact REST term-create check **UNVERIFIED**) |
| Pages | `edit_pages`, `publish_pages`, `edit_others_pages`, etc. | Editor, Administrator (Author/Contributor have no page caps by default) |
| Site settings | `manage_options` (expected) | Administrator — **UNVERIFIED** from retrieved text |

- **Minimum viable connection user:** Author (publish + upload own content) for single-author publishing; Editor if DigitalRoom must edit others' posts, manage categories, or publish pages. Administrator should be discouraged (least privilege) unless settings access is required.
- Capabilities are checked per request against the authenticated user; `GET /users/me?context=edit` returns the capability map for preflight. [10]

### 1.10 Revisions

- Post/page revisions are exposed at `/wp/v2/posts/<id>/revisions` and `/wp/v2/pages/<id>/revisions`. [1] Autosaves exist for blocks (`/wp/v2/blocks/<id>/autosaves/`). Revision restore semantics and retention limits (site-configured `WP_POST_REVISIONS`) are **UNVERIFIED** in this pass. Note REST updates create revisions like wp-admin edits (expected core behaviour — **UNVERIFIED** from retrieved text; confirm before promising version-history sync).

### 1.11 Pagination & rate limits

- Pagination: `page`, `per_page` (**1–100, capped at 100**; default 10 on posts), `offset`; responses carry `X-WP-Total` and `X-WP-TotalPages` headers. [22][5]
- **Rate limits: core WordPress REST API has no built-in rate limiting** — no official quota was found in the handbook; limits, if any, come from the host, security plugins, or reverse proxies. This is an absence-of-documentation finding: mark as "none documented in core (verified absence in handbook); per-site limits UNVERIFIED and must be handled defensively" (backoff on 429/5xx, conservative concurrency per site).
- Also handle: REST disabled/blocked by security plugins, plain-permalink `?rest_route=` fallback, and Authorization-header stripping. [3]

### 1.12 Self-hosted vs WordPress.com vs multisite

- **Self-hosted (WordPress.org):** per-site REST API as above; Application Passwords over HTTPS. This is DigitalRoom's primary target.
- **WordPress.com:** separate hosted REST API at `public-api.wordpress.com` (e.g. `/rest/v1.1/sites/{site}/posts/`). **All authenticated requests require an OAuth2 access token** obtained via WordPress.com OAuth2 (full authorization flow for third-party apps; application-password token exchange for own sites). The same API also reaches self-hosted sites connected via Jetpack. Different base URL, auth, and endpoint shapes from core `wp/v2` — requires a separate connector implementation, not just a different credential. [23]
- **Multisite (self-hosted network):** each subsite has its own REST root and its own users/capabilities per site; Super Admin spans the network. Application Password availability on multisite (historically restricted) is **UNVERIFIED** from official text retrieved — verify before promising multisite support. Treat each subsite as a separate connection.

---

## Part 2 — Google Search Console API

### 2.1 Services & endpoints

Base: `https://www.googleapis.com/webmasters/v3` (Search Analytics, Sitemaps, Sites); URL Inspection at `https://searchconsole.googleapis.com/v1`. [24]

| Service | Methods (verified) |
|---|---|
| Search Analytics | `POST /sites/{siteUrl}/searchAnalytics/query` |
| Sites | `GET /sites`, `GET /sites/{siteUrl}`, `PUT /sites/{siteUrl}` (add), `DELETE /sites/{siteUrl}` (remove) |
| Sitemaps | `GET /sites/{siteUrl}/sitemaps`, `GET .../sitemaps/{feedpath}`, `PUT .../sitemaps/{feedpath}` (submit), `DELETE .../sitemaps/{feedpath}` |
| URL Inspection | `POST /urlInspection/index:inspect` {inspectionUrl, siteUrl, languageCode} |

### 2.2 Authentication & scopes

- **OAuth 2.0 only** for user data; every request must be authorized by an authenticated user who has appropriate access (owner/full/read) to the property. API keys do not grant access to private Search Console data (keys are for the separate Testing Tools API). [25][26]
- Scopes: `https://www.googleapis.com/auth/webmasters.readonly` (read-only) and `https://www.googleapis.com/auth/webmasters` (read/write — needed for sitemap submit/delete and site add/remove). [25][27]
- **Design implication:** DigitalRoom should request `webmasters.readonly` by default; request the write scope only if/when sitemap submission is enabled. Service-account access requires adding the service account as a property user (mechanism **UNVERIFIED** from retrieved official text — confirm at implementation).

### 2.3 Property types

- `siteUrl` is the property identifier exactly as defined in Search Console; use the value returned by `sites.list`. Verified forms: URL-prefix property `http://www.example.com/`, Domain property `sc-domain:example.com`, and (new) platform property `sc-creator-profile:...`. URL-encode it in the path. [27]

### 2.4 Search Analytics query

Verified request fields [27]:

- `startDate`, `endDate` (required, `YYYY-MM-DD`, Pacific Time, inclusive).
- `dimensions[]`: group by `date`, `hour`, plus filterable dimensions `query`, `page`, `country` (ISO 3166-1 alpha-3), `device` (`DESKTOP`/`MOBILE`/`TABLET`), `searchAppearance`, `brandedClassification` (BRANDED/NON_BRANDED; data from 2026-02-21, top-level properties with sufficient volume; cannot combine with a `query` filter).
- `type`: `web` (default), `image`, `video`, `news`, `googleNews`, `discover`, `webMultimodal`. (`searchType` deprecated.)
- `scope`: `overall` (default) or `generativeAi` (AI Overviews/AI Mode/Discover GenAI; data from 2026-05-18; no position or query breakdown).
- `dimensionFilterGroups`: operators `equals`, `contains`, `notEquals`, `notContains`, `includingRegex`, `excludingRegex` (RE2); groupType `and` only.
- `aggregationType`: `auto` (default), `byPage`, `byProperty`, `byNewsShowcasePanel`. Grouping/filtering by page forces page-level aggregation; page/query grouping can drop some data.
- `rowLimit` 1–25,000 (default 1,000), `startRow` for paging.
- `dataState`: `final` (default, finalized data only), `all` (includes fresh/preliminary data), `hourly_all` (hourly partial data).
- Response rows: `keys[]` (dimension values in request order), `clicks`, `impressions`, `ctr` (0–1), `position` (average; absent for discover/googleNews and generativeAi scope). Sorted by clicks desc (date asc when grouping by date). API returns top rows only — not guaranteed complete. [27]

### 2.5 Data limits, delay, quotas, pricing

- **Row exposure cap:** maximum 50,000 rows per day per search type (sorted by clicks), in addition to quota. Page with `startRow` in 25,000-row batches. [28]
- **Data delay:** final data is typically available after **2–3 days**; use `dataState=all` for fresher preliminary data and detect the latest available date by querying grouped by `date`. Google recommends a daily query for one day of data to stay within quota. [28]
- **History window:** exact retention (commonly cited 16 months) **UNVERIFIED** from retrieved official API text — confirm before promising historical depth; plan to snapshot daily into DigitalRoom storage regardless.
- **Quotas (official, updated 2025-08-28):** [29]
  - Search Analytics: 1,200 QPM per-site, 1,200 QPM per-user; 40,000 QPM and 30,000,000 QPD per-project; plus short-term (10-min) and long-term (1-day) load quotas (exceeding load quota → wait ~15 min / simplify query).
  - URL Inspection: 600 QPM and 2,000 QPD per-site; 15,000 QPM and 10,000,000 QPD per-project.
  - All other resources (Sites/Sitemaps): 20 QPS / 200 QPM per-user; 100,000,000 QPD per-project.
- **Pricing:** all use of the Search Console API is **free of charge**, subject to usage limits. [30]
- No indexing-request capability in this API (URL Inspection is read-only status); requesting indexing is a separate Indexing API with its own restrictions — out of scope unless separately researched. (**UNVERIFIED** boundary; flag for SEO Studio spec.)

---

## Implications for DigitalRoom Blueprint V2 (summary)

1. WordPress connector = self-hosted core REST + Application Passwords (HTTPS, WP ≥ 5.6, dedicated Author/Editor user). WordPress.com/Jetpack = separate OAuth2 connector, later phase.
2. Preflight every connection: index discovery → `users/me?context=edit` capability check → warn on missing `publish_posts`/`upload_files`.
3. Scheduling: prefer DigitalRoom-side scheduling + publish-at-due-time, or WordPress `future` + post-time verification and missed-schedule recovery (WP-Cron unreliability).
4. Content conversion must emit/preserve serialized Gutenberg block markup via `content.raw`; never round-trip through `rendered`.
5. SEO plugin meta (Yoast/RankMath) must not be promised via core REST; detect-or-companion-plugin strategy, per-plugin verification required.
6. No core rate limit → DigitalRoom imposes its own per-site politeness limits + backoff; pagination cap 100/page with `X-WP-Total*` headers.
7. Search Console: OAuth2 readonly scope default; daily incremental sync (2–3 day final-data lag, 50K rows/day/type cap, top-rows-only) into local snapshots; free API, generous quotas — quota is not a design constraint, data completeness/delay is.

## UNVERIFIED list (needs implementation-phase confirmation)

- Yoast/RankMath (and other SEO plugin) meta registration with `show_in_rest` — per-plugin, per-version.
- Media upload exact argument forms; page-only fields; title/excerpt `raw` behaviour; settings endpoint fields/capability; term-create capability check; revision restore semantics.
- Application Passwords on multisite; OAuth/JWT plugin landscape for self-hosted.
- WordPress core rate limiting absence is a handbook-absence finding; host/plugin limits vary per site.
- Search Console: history retention window; service-account property-access mechanics; Indexing API boundary.

## Sources (all accessed 2026-12-19)

1. https://developer.wordpress.org/rest-api/reference
2. https://developer.wordpress.org/rest-api/glossary
3. https://developer.wordpress.org/rest-api/frequently-asked-questions/
4. https://developer.wordpress.org/block-editor/reference-guides/block-api/block-attributes/ (show_in_rest pattern) — custom post type show_in_rest: **UNVERIFIED** direct citation
5. https://developer.wordpress.org/rest-api/reference/posts
6. https://developer.wordpress.org/reference/functions/check_and_publish_future_post
7. https://developer.wordpress.org/reference/classes/wp_site_health/get_test_scheduled_events
8. https://developer.wordpress.org/advanced-administration/wordpress/loopback/
9. https://developer.wordpress.org/rest-api/reference/media
10. https://developer.wordpress.org/rest-api/reference/users/
11. https://developer.wordpress.org/reference/classes/wp_rest_users_controller/get_items_permissions_check/
12. https://developer.wordpress.org/block-editor/reference-guides/packages/packages-editor/
13. https://developer.wordpress.org/block-editor/reference-guides/block-api/block-edit-save
14. https://developer.wordpress.org/block-editor/reference-guides/packages/packages-blocks
15. https://developer.wordpress.org/rest-api/extending-the-rest-api/modifying-responses
16. https://developer.wordpress.org/reference/functions/register_meta/
17. https://developer.wordpress.org/advanced-administration/security/application-passwords
18. Authentication – REST API Handbook (cookie+nonce, plugin auth): https://developer.wordpress.org/rest-api/using-the-rest-api/authentication/ — URL as cited by official-adjacent sources; page text retrieved via search excerpt, treat fine details as **partially UNVERIFIED**
19. https://developer.wordpress.org/plugins/users/roles-and-capabilities/
20. https://developer.wordpress.org/reference/functions/get_post_type_capabilities/
21. https://developer.wordpress.org/reference/functions/populate_roles_160 and https://developer.wordpress.org/reference/functions/populate_roles_210
22. https://developer.wordpress.org/rest-api/using-the-rest-api/pagination
23. https://developer.wordpress.com/docs/api/getting-started/
24. https://developers.google.com/webmaster-tools/v1/api_reference_index
25. https://developers.google.com/webmaster-tools/v1/how-tos/authorizing
26. https://developers.google.com/webmaster-tools/about
27. https://developers.google.com/webmaster-tools/v1/searchanalytics/query
28. https://developers.google.com/webmaster-tools/v1/how-tos/all-your-data
29. https://developers.google.com/webmaster-tools/limits
30. https://developers.google.com/webmaster-tools/pricing
