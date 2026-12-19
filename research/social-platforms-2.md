# Social Platforms Research 2 — LinkedIn, Pinterest, TikTok, YouTube, X

**Project:** DigitalRoom (Product Blueprint V2) · **Accessed:** 2026-12-19
**Sources:** Official documentation only (learn.microsoft.com/linkedin, developers.pinterest.com, developers.tiktok.com, developers.google.com, docs.x.com). Where an official page could not be fetched directly (X), figures are marked accordingly. Anything not confirmed on an official page is marked **UNVERIFIED**.

**Cross-cutting scheduling finding:** Only YouTube offers native scheduled publishing via API (`status.publishAt`, private until publish time). LinkedIn, Pinterest, TikTok and X expose no documented native schedule parameter for organic posts — DigitalRoom must run its own scheduler/queue and publish at the scheduled time. **UNVERIFIED** for X (no schedule field found in create-post references checked).

---

## 1. LinkedIn API

### Auth / scopes
- OAuth 2.0 three-legged (authorization code). No 2-legged client-credentials flow for marketing use cases.
- **Personal profile posting (self-serve):** "Share on LinkedIn" product grants `w_member_social` (post/comment/like as authenticated member). Add via Developer Portal Products tab, no approval. Identity via Sign In with LinkedIn (OpenID Connect: `openid profile email`, `GET /v2/userinfo`). Access tokens last **60 days**; programmatic refresh tokens are restricted to approved partners, so plan re-consent ~every 60 days for self-serve apps.
- **Company Page posting (vetted):** `w_organization_social` via **Community Management API** (or Advertising API). Member must hold Page role ADMINISTRATOR, CONTENT_ADMIN or DIRECT_SPONSORED_CONTENT_POSTER. Read scopes: `r_organization_social`, `r_organization_admin` / `rw_organization_admin` (page/reporting data). `r_member_social` (read member posts) is restricted/closed — a self-serve app can write member posts but not read them back.
- Every `/rest/` call needs `Linkedin-Version: YYYYMM` + `X-Restli-Protocol-Version: 2.0.0` headers; monthly versions sunset on a rolling schedule (e.g. 202601 sunsets 2027-01-15) — version pinning + upgrade process required.
- Developer app must be associated with a LinkedIn Company Page, verified by a Page super admin.

### Publishing
- `POST https://api.linkedin.com/rest/posts` (Posts API, replaces ugcPosts). Author `urn:li:person:{id}` or `urn:li:organization:{id}`.
- Content types: text, article/link, single image, multi-image, video, document, poll. Organic carousel is **not** a regular post type (carousel = sponsored only). Media uploaded first via Images/Videos/Documents APIs, referenced by URN.
- Text limit ~3,000 characters (UNVERIFIED on official page fetched; widely documented). Image pixel limits UNVERIFIED.
- No native scheduling — own scheduler required.

### Analytics
- Page analytics via Community Management: organization page statistics (views/clicks, lifetime + time-bound DAY/MONTH), follower statistics, share statistics, social metadata (reactions/comments), video analytics. Requires `rw_organization_admin` (ADMINISTRATOR role) for statistics endpoints.
- Member post analytics only within Community Management use cases; no self-serve member analytics.

### Rate limits / review / pricing
- Share on LinkedIn: **150 requests/member/day, 100,000/app/day** (UTC reset).
- Community Management **Development tier: 500 calls/app/24h, 100/member/24h**, no BATCH_GET, build within 12 months. **Standard tier:** full access after second review incl. screencast of every use case; standard limits not published (per-app Analytics tab).
- Community Management is **only for registered legal organisations, commercial use cases**; two-stage vetting (Development → Standard); must be the only product on that developer app; rejection means starting over with a new app.
- No published API price for Share on LinkedIn / Community Management (partner-programme access, not pay-per-call).

### Sources
- https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api?view=li-lms-2026-11
- https://learn.microsoft.com/en-us/linkedin/marketing/community-management-app-review?view=li-lms-2026-10
- https://learn.microsoft.com/en-us/linkedin/marketing/community-management/community-management-overview?view=li-lms-2026-10
- https://learn.microsoft.com/en-us/linkedin/marketing/community-management/organizations/page-statistics?view=li-lms-2026-01

---

## 2. Pinterest API v5

### Auth / scopes
- OAuth 2.0 authorization code (`https://www.pinterest.com/oauth/`, token exchange `POST /v5/oauth/token` with HTTP Basic app id/secret). Access token ~30 days, refresh token 60 days; continuous refresh available (apps created on/after 2025-09-25 get it automatically) for long-lived scheduling.
- App registration requires a **Pinterest business account** (personal accounts cannot register apps). End users connect their own accounts (business recommended; some analytics business-only).
- Publishing scopes: `boards:read`, `boards:write`, `pins:read`, `pins:write` (all four required by Create Pin) + `user_accounts:read` to identify account. Secret boards/pins need separate `*_secret` scopes. Ads/catalog scopes (`ads:*`, `catalogs:*`) need separate approval.

### Publishing
- `POST https://api.pinterest.com/v5/pins` with `board_id` (every Pin belongs to a board), title (≤100 chars), description (≤800), link, alt_text (≤500), `media_source`: `image_url`, `image_base64`, `multiple_image_urls`/`multiple_image_base64` (carousel, 2–5 images), or `video_id` after registering media upload (`POST /v5/media`, poll until succeeded, cover image required).
- No native scheduling — own scheduler required. No text-only posts (Pin = media + link).

### Analytics
- Organic reporting: user account analytics, top 50 Pins / top 50 video Pins, single/multiple Pin analytics (up to 100 Pin IDs), `pin_metrics` param on Pin reads. **90-day lookback** for account/Pin analytics; lifetime metrics for most Pins. Some analytics business-account only. Snapshot monthly if longer history needed.

### Rate limits / review / pricing
- **Trial access** (default after app approval): Pins/boards created are **sandbox entities visible only to creator**; universal limit 1,000 requests/day/app; `org_write` (create Pins/boards) **300/day/app**, `org_read` 1,000/day, `org_analytics` 1,000/day.
- **Standard access** (reviewed upgrade; demo video showing OAuth flow + live integration required): Pins public; universal 100 req/sec/user/app; `org_write` **100/min/user/app**, `org_read` 1,000/min, `org_analytics` 60/min.
- Trial approval itself is reviewed (privacy policy + clear app description required).
- No published per-call API price (free API access, tier-gated).

### Sources
- https://developers.pinterest.com/docs/key-concepts/access-tiers/
- https://developers.pinterest.com/docs/reference/rate-limits/
- https://developers.pinterest.com/docs/analytics-and-reports/organic-reporting/
- https://developers.pinterest.com/docs/getting-started/connect-app.md

---

## 3. TikTok Content Posting API

### Auth / scopes
- Login Kit OAuth 2.0; scopes `video.publish` (Direct Post), `video.upload` (inbox draft), `user.info.basic` (+ `user.info.profile`, `user.info.stats`, `video.list` for Display API analytics). Access token ~2 hours, refresh token ~180 days (UNVERIFIED on official page fetched).
- App review approves scopes; **Direct Post audit is a separate gate** (see below). Sandbox exists but does not offer public posting.

### Publishing
- **Direct Post:** video via `POST /v2/post/publish/video/init/` (FILE_UPLOAD chunked, single chunk ≤64MB, or PULL_FROM_URL from a verified domain/prefix), photo posts via `POST /v2/post/publish/content/init/` (`post_mode=DIRECT_POST`, `media_type=PHOTO`). Must call Query Creator Info before every post (nickname display, privacy options, interaction toggles, max duration). Status via publish status fetch/webhooks.
- **Upload (draft):** `video.upload` sends content to creator inbox to finish in TikTok app; no audit restriction stated for Upload mode.
- **Unaudited client restrictions (official Content Sharing Guidelines):** all Direct Posts **SELF_ONLY** (private), posting accounts must be **private** at posting time, **max 5 users posting per 24h**. Public account attempt fails `unaudited_client_can_only_post_to_private_accounts` (403).
- **Audited:** privacy per creator_info options; 24h active-creator cap set from audit application estimates; per-creator posting cap typically ~15 posts/24h shared across all Direct Post clients. Branded content cannot be private.
- Required UX: privacy dropdown with **no default**, interaction toggles off by default, commercial-content disclosure, music-usage declaration, preview, no promotional watermarks. Intended use must be wide-audience creator tool — internal/team-only upload utilities and cross-platform copy tools are explicitly **not acceptable** for audit.
- No native scheduling parameter documented — own scheduler required, and scheduled auto-posting must still respect the required-UX/consent rules (design risk: pre-approved scheduling vs per-post manual privacy selection — flag for audit).
- Media specs beyond chunking/duration-from-creator_info: UNVERIFIED here.

### Analytics
- Display API (separate product/scopes): `user.info.stats` (follower/following/like/video counts), `video.list` (public videos with view/like/comment/share counts, max 20/page, ~600 req/min/endpoint). No watch-time/audience/traffic-source data (TikTok Studio only). Research API is academic/non-profit only — not usable commercially.

### Pricing
- No published per-call price for Content Posting/Display APIs.

### Sources
- https://developers.tiktok.com/docs/en/content-posting-api-get-started
- https://developers.tiktok.com/doc/content-sharing-guidelines
- https://developers.tiktok.com/docs/en/content-posting-api-reference-photo-post
- https://developers.tiktok.com/docs/en/tiktok-api-scopes
- https://developers.tiktok.com/products/content-posting-api

---

## 4. YouTube Data API v3 (+ Analytics API)

### Auth / scopes
- Google Cloud project + OAuth 2.0 (web client, consent screen). Upload scope `https://www.googleapis.com/auth/youtube.upload` (narrowest; `youtube`, `youtube.force-ssl`, `youtubepartner` also accepted). API key cannot upload. Channel owner authorises; Brand Accounts supported via channel selection at consent (UNVERIFIED detail).
- Consent screen in Testing → refresh tokens expire in 7 days; unverified apps capped at 100 users until Google OAuth verification. Sensitive scopes (youtube.upload) require verification for public use.

### Publishing
- `POST https://youtube.googleapis.com/upload/youtube/v3/videos` (resumable upload recommended). Max file **256 GiB**, `video/*`. Metadata: title, description, tags, category, thumbnail via `thumbnails.set`, privacy public/unlisted/private.
- **Native scheduling supported:** `status.publishAt` (ISO 8601) with privacyStatus=private until publish time.
- Shorts: uploaded as normal videos (vertical ≤3 min recognised as Shorts; exact current rules UNVERIFIED). Community posts: no public API (UNVERIFIED — none found in Data API reference).
- Uploads from unverified API projects are **no longer restricted to private** (current quota/audit guide; older pages still state the pre-2026 restriction — docs conflict, current guide wins).

### Analytics
- YouTube Analytics API `reports.query` (separate API): views, watch time, engagement, subscribers, traffic sources, demographics; monetary metrics need `yt-analytics-monetary.readonly` + Partner Program. Scopes `yt-analytics.readonly` + `youtube.readonly` (latter now required for reports.query). Data lags ~48–72h (UNVERIFIED on official page fetched).

### Quota / review / pricing
- Default quota per project/day: **100 `videos.insert` calls** (own bucket, 1 unit each, 100/min), **100 `search.list` calls**, **10,000 units** for all other endpoints combined (reads ~1, writes ~50). Resets midnight Pacific. Quota is per Google Cloud project — all connected channels share it.
- More quota requires **API Compliance Audit** + quota extension form; periodic audits apply.
- No per-call fee published; quota/audit-gated, not paid.

### Sources
- https://developers.google.com/youtube/data/reference/rest/v3/videos/insert
- https://developers.google.com/youtube/data/guides/quota_and_compliance_audits
- https://developers.google.com/youtube/data/getting-started
- https://developers.google.com/youtube/analytics/reference

---

## 5. X API

**Fetch note:** docs.x.com could not be fetched directly in this session (policy-blocked fetch). Figures below are consistent across multiple December-2026 sources quoting the official pricing/rate-limit pages; treat exact prices as **UNVERIFIED against the live official page** and re-check in the Developer Console before budgeting. Official pricing page: https://docs.x.com/x-api/getting-started/pricing

### Auth / scopes
- Developer account + app in Developer Console (console.x.com); describe use case. OAuth 2.0 Authorization Code with PKCE for user-context posting: scopes `tweet.read`, `tweet.write`, `users.read`, + `media.write` for media, + `offline.access` for refresh token. Access tokens ~2 hours. App-only Bearer = public reads only, cannot post. OAuth 1.0a legacy (disabled for new apps, retirement reported 2027-01-31 — UNVERIFIED).

### Publishing
- `POST https://api.x.com/2/tweets` text (280 chars; longer for Premium accounts — account-dependent), reply/quote/poll fields. Media first: `POST /2/media/upload` (images ≤5MB single-shot; chunked initialize/append/finalize for video/GIF). Post carries up to **4 images, 1 GIF, or 1 video**; video length/size caps depend on posting account (reported 20 min/8GB default, more for Premium — UNVERIFIED).
- No native scheduling documented — own scheduler required. No carousel beyond 4-image grid.

### Analytics
- Public metrics on post/user objects (impressions etc. via `public_metrics`/`organic_metrics` fields; organic/promoted metrics restricted to own posts and limited window — details UNVERIFIED). Analytics reads are billed per resource like other reads; "Owned Reads" (own posts/mentions/followers via own app) cheaper.

### Pricing / rate limits / review
- **Pay-per-use since 2026-02-06; Free/Basic/Pro subscriptions retired** (Basic/Pro migrated to pay-per-use during 2026). Prepaid credits, no subscription/minimum spend reported.
- Reported official rates: **create post $0.015/request; create post containing a URL $0.200/request**; summoned reply $0.010; read post $0.005/resource; read user $0.010/resource; owned reads $0.001/resource; media metadata $0.005; no separate media-upload charge listed. Cap: **3M post reads/monthly billing cycle**, above that Enterprise (custom pricing, unpublished). Promotional starter credits reported (up to $70) — do not budget on them.
- Rate limits reported: `POST /2/tweets` **100/15min/user, 10,000/24h/app**; media upload 500/15min/user, 50,000/24h/app. (One guide notes X docs internally disagree on post limits — read `x-rate-limit-*` headers.)
- No app-review gate for posting scopes reported; access is account + credits. **Cost risk for DigitalRoom:** link-containing marketing posts cost ~13× plain posts — budget/UX must surface this; who pays (platform vs user BYOK-style credits) is a product decision. X has no user-supplied-key model equivalent to AI BYOK; the developer account's credits are charged.

---

## Capability matrix rows

| Platform | Account types | Text | Image | Video | Carousel | Native scheduling | Analytics | Access gate | Cost model |
|---|---|---|---|---|---|---|---|---|---|
| LinkedIn (member) | Personal profile | Yes | Yes (multi) | Yes | No (sponsored only) | No — own scheduler | No (self-serve) | Self-serve product, no review | No published price |
| LinkedIn (Page) | Company Page (admin/content admin/DSC poster) | Yes | Yes (multi) | Yes | No (sponsored only) | No — own scheduler | Yes (page/follower/share/video stats) | Community Mgmt vetting, legal org only, Dev→Standard review | No published price |
| Pinterest | Business app owner; users connect own accounts | No (Pin needs media) | Yes | Yes (media upload) | Yes (2–5) | No — own scheduler | Yes, 90-day lookback, business for some | Trial (sandbox pins) → Standard review w/ demo video | No published price |
| TikTok | Creator account (personal/business as authorised) | No (caption only) | Photo posts | Yes | Photo post (multi) | No — own scheduler; audit UX consent rules apply | Basic counts via Display API only | App review + **Direct Post audit** for public posts | No published price |
| YouTube | Channel (incl. Brand Account) | No (title/description) | Thumbnail only | Yes (256GiB) | No | **Yes — publishAt** | Yes, full Analytics API | OAuth verification; quota audit for >100 uploads/day/project | No fee; quota-gated |
| X | User account (Premium affects length/video) | Yes | Yes (≤4) | Yes (1) | 4-image grid | No — own scheduler | Public/organic metrics, billed reads | Developer account + credits | **Pay-per-use: $0.015/post, $0.20/post with URL** (UNVERIFIED live) |

## Key risks for DigitalRoom
1. **LinkedIn Page + TikTok public posting are the long poles** — both need organisational vetting/audit with a working product and screencast; plan personal-profile LinkedIn + TikTok draft-upload as interim modes, and start applications early.
2. **Pinterest Trial pins are invisible** — Standard access review required before any user-facing launch.
3. **X is the only paid-per-post platform** and link posts are ~13× — pricing model decision needed (absorb, pass through, or warn).
4. **YouTube quota is per project, not per channel** — 100 uploads/day shared across all DigitalRoom users until audit/quota extension.
5. Token lifetimes force re-consent UX: LinkedIn 60 days (no self-serve refresh), TikTok/X short access + refresh handling, Pinterest continuous refresh, Google testing-mode 7-day refresh expiry.
6. Scheduling is DigitalRoom's own engine for 4 of 5 platforms; only YouTube publishAt can be delegated.
