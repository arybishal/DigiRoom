# Social Media Integrations — DigitalRoom

**Product:** DigitalRoom — AI Digital Marketing Operating System (Product Blueprint V2)
**Date:** 2026-12-19 · **Status:** Step 1 V2, documentation only · Module 07
**Related:** [Integration Architecture](INTEGRATION_ARCHITECTURE.md) · [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md) · [Content Engine](CONTENT_ENGINE_ARCHITECTURE.md) · [Security & Privacy](SECURITY_AND_PRIVACY.md)
**Evidence:** `../research/meta-platforms.md` + `../research/social-platforms-2.md` — official developer documentation only, accessed 2026-12-19. UNVERIFIED items are labelled; conflicting official pages are noted as conflicts, not resolved by guesswork.

> **CONFIRMED:** plan integrations for Instagram, Facebook, LinkedIn, Pinterest, TikTok, YouTube, X and Threads; platforms do **not** support identical functionality; unsupported functionality is never represented as implemented. Manual, approval-based and configurable automatic publishing are all supported modes (policy in [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md)).

---

## 1. Cross-platform truths (Verified)

- **Scheduling is DigitalRoom's engine** for Instagram, Threads, LinkedIn, Pinterest, TikTok and X (no native schedule parameter documented). Native scheduling exists only for **Facebook** (feed/photo/Reels, with window caveats) and **YouTube** (`status.publishAt`). Even there, DigitalRoom confirms publication by read-back.
- **Media containers expire** (Instagram/Threads 24h): containers are created just-in-time near publish time, never at schedule-creation time.
- **Review/audit gates are the launch constraint**, not code: Meta Advanced Access + Business Verification, Threads App Review, Pinterest Standard access, TikTok Direct Post audit, LinkedIn Community Management vetting, YouTube OAuth verification + quota audit. Own-account/internal use works earlier under standard/tester/trial access — sequencing in §10.
- **Token lifetimes force re-consent UX:** Meta/Threads ~60-day long-lived tokens (refreshable), LinkedIn 60-day with no self-serve refresh, Pinterest ~30-day access + continuous refresh, TikTok/X ~2-hour access + refresh, Google testing-mode refresh tokens expire in 7 days.
- Only **X charges per post** (pay-per-use; prices UNVERIFIED against the live official page). Others are free APIs gated by review/quota.

## 2. Instagram (Instagram Platform)

- **Accounts:** professional (Business/Creator) only; personal accounts have no API access (Basic Display shut down 2024). Three login setups; **Unified Login recommended for new integrations** (Instagram or Facebook login, business portfolio required, system-user token, `graph.facebook.com`); Instagram Login and Facebook Login (Page-linked) also exist. Whether new apps may still choose Instagram Login is **UNVERIFIED** — plan on Unified.
- **Permissions:** `instagram_basic`, `instagram_content_publish`, `instagram_manage_insights` (+ comments/messages/shopping only if features ship); Instagram-Login equivalents are `instagram_business_*`.
- **Publishing:** media container flow — `POST /{ig-user-id}/media` with **publicly fetchable** `image_url`/`video_url` (no binary image upload), poll `status_code` until `FINISHED`, `POST /{ig-user-id}/media_publish`. Containers expire 24h; max 400 containers/24h.
- **Media:** single image JPEG only ≤8MB, 320–1440px wide, aspect 4:5–1.91:1; carousel cap 20 per Oct 2026 guide vs 10 in older docs (**conflict — verify at implementation**); Reels MOV/MP4 3s–15min ≤300MB, 9:16 recommended; Stories image/video, **no stickers/filters** via API. Caption ≤2,200 chars, ≤30 hashtags (verify-at-implementation).
- **Quota:** **100 API-published posts/rolling 24h/account** (carousel = 1); query `content_publishing_limit` rather than hardcoding (older materials cite 25/50). General call budget ≈4,800 × impressions/24h per app+account.
- **Analytics:** account + media insights (views, reach, interactions, saves/shares; demographics withheld below ~100 followers); metric sets vary by media type — request per type; label estimated metrics.
- **Gate:** Standard Access = own/role accounts, no review. Customer accounts need **Advanced Access: App Review per permission + Business Verification** + Live mode.
- **Never promise:** personal-account publishing, native scheduling, story stickers, drafts (containers expire).

## 3. Facebook (Pages API)

- **Accounts:** **Pages only** — personal profiles are not publishable via API; Groups API deprecated/removed, not a destination. Connecting user needs the `CREATE_CONTENT` Page task (`ANALYZE` for insights, `MODERATE` for comments).
- **Auth:** Facebook Login (for Business) → long-lived user token (~60 days) → `GET /me/accounts` yields per-Page **Page access tokens** (non-expiring when derived from long-lived user token, but invalidated by revocation/password/security changes — reconnection flow required). Publish calls use the Page token; posts appear as the Page.
- **Permissions:** `pages_show_list`, `pages_read_engagement`, `pages_manage_posts`; extras `pages_manage_engagement`, `pages_read_user_content`, `read_insights`; `publish_video` requirement varies by endpoint (**UNVERIFIED** per-endpoint matrix — request defensively).
- **Publishing:** `POST /{page-id}/feed` (text/link/multi-photo via `attached_media`), `/photos` (URL or upload ≤10MB), `/videos` (hosted URL or resumable), Reels three-phase `video_reels` (start → upload → finish `PUBLISHED|SCHEDULED|DRAFT`; 9:16, 3–90s), photo/video Stories (media already used in a post cannot be reused for a Story — re-upload). Edit/delete/read-back supported, incl. `scheduled_posts` queue.
- **Native scheduling:** `published=false` + `scheduled_publish_time`, minimum 10 minutes ahead; maximum **30 days vs 75 days in conflicting Meta pages (UNVERIFIED)** — DigitalRoom validates ≥10min, warns beyond 30 days. Reels scheduled ≤29 days. Confirm by reading `is_published`/`permalink_url`.
- **Limits:** no fixed daily post cap documented; **Reels 30 API-published/Page/rolling 24h** (self-enforce); Graph call budget formula per endpoint **UNVERIFIED** — handle throttling with backoff.
- **Analytics:** Page/post insights with `read_insights`; **Pages with <100 likes return no insights**; metrics deprecate across Graph versions — pin version, expect churn.
- **Gate:** same Standard vs Advanced Access + Business Verification as Instagram.

## 4. Threads (Threads API)

- **Accounts:** any authorizing Threads profile (professional-account requirement **UNVERIFIED**); separate Threads app credentials; hosts `graph.threads.net`/`.com` v1.0. Facebook/Instagram tokens do not work here.
- **Auth:** Threads OAuth; code single-use (1h) → short-lived (1h) → **long-lived 60 days**, refreshable after 24h, before expiry (expired cannot refresh — refresh jobs mandatory).
- **Permissions:** `threads_basic` (required), `threads_content_publish`, `threads_read_replies`, `threads_manage_replies`, `threads_manage_insights`; newer mentions/search/location/delete permissions **UNVERIFIED**.
- **Publishing:** container flow `POST /{threads-user-id}/threads` (`TEXT|IMAGE|VIDEO|CAROUSEL`, public media URL, `reply_to_id`, `is_made_with_ai` disclosure) → poll status (~30s average) → `threads_publish`. Containers expire 24h. **No native scheduling.**
- **Limits:** text ≤500 chars, ≤5 unique links; carousel 2–20 items; image JPEG/PNG ≤8MB; video specs **UNVERIFIED**. Quota per profile/rolling 24h: **250 posts, 1,000 replies, 100 deletions** (query `threads_publishing_limit`).
- **Analytics:** post + account insights (views/likes/replies/reposts/quotes/shares, follower demographics ≥100 followers); views/shares marked in-development by Meta.
- **Gate:** Threads Testers only until **App Review** per permission + app published; own-account development use works without review.

## 5. LinkedIn

- **Two very different tiers (Verified):**
  - **Personal profile (self-serve):** "Share on LinkedIn" product, `w_member_social`, no approval; OpenID Connect identity; tokens **60 days, no programmatic refresh for self-serve apps** (re-consent UX required); read-back of member posts is restricted (`r_member_social` closed) — DigitalRoom can write but not reliably read member posts/analytics.
  - **Company Page (vetted):** `w_organization_social` via **Community Management API** — registered legal organisations, commercial use cases only, two-stage vetting (Development tier 500 calls/app/24h → Standard after second review with screencasts), must be the only product on that developer app, rejection means a new app. Page roles: ADMINISTRATOR / CONTENT_ADMIN / DIRECT_SPONSORED_CONTENT_POSTER.
- **Publishing:** `POST https://api.linkedin.com/rest/posts`, author `urn:li:person:`/`urn:li:organization:`; text, article/link, single/multi-image, video, document, poll; organic carousel is **not** a regular post type (sponsored only); media uploaded first, referenced by URN. Text ~3,000 chars (**UNVERIFIED** on fetched official page). **No native scheduling.** Version headers (`Linkedin-Version: YYYYMM`) with rolling sunsets — pin + upgrade process required. Developer app must be associated with a verified Company Page.
- **Limits:** Share on LinkedIn **150 requests/member/day, 100,000/app/day**. No published API price.
- **Analytics:** Page statistics/follower/share/video analytics under Community Management (`rw_organization_admin`, ADMINISTRATOR); no self-serve member analytics.

## 6. Pinterest (API v5)

- **Auth:** OAuth 2.0; app registration requires a **Pinterest business account**; users connect their own accounts (business recommended, some analytics business-only). Access ~30 days, refresh 60 days, continuous refresh available (automatic for newer apps).
- **Scopes:** `boards:read`, `boards:write`, `pins:read`, `pins:write` (all four for Create Pin) + `user_accounts:read`; secret boards/pins and ads/catalog scopes need separate approval.
- **Publishing:** `POST /v5/pins` — every Pin belongs to a board; title ≤100, description ≤800, link, alt_text ≤500; media via `image_url`/`image_base64`, carousel 2–5 images, or registered video upload (poll until succeeded, cover required). **No text-only posts, no native scheduling.**
- **Access tiers (critical):** **Trial** (default after reviewed approval): Pins/boards are **sandbox entities visible only to the creator**; 1,000 req/day/app, `org_write` 300/day. **Standard** (reviewed upgrade, demo video of OAuth + live integration): public Pins; `org_write` 100/min/user/app. Trial must never be presented to users as real publishing.
- **Analytics:** account/Pin analytics, top-50 Pins, **90-day lookback** (snapshot monthly for longer history); some metrics business-only. No published per-call price.

## 7. TikTok (Content Posting API)

- **Auth:** Login Kit OAuth; scopes `video.publish` (Direct Post), `video.upload` (inbox draft), `user.info.basic` (+ profile/stats/video.list for Display API analytics). Token lifetimes ~2h access / ~180d refresh (**UNVERIFIED** on fetched page).
- **Publishing:** Direct Post video (chunked FILE_UPLOAD ≤64MB/chunk or PULL_FROM_URL from verified domain) and photo posts; **Query Creator Info before every post** (privacy options, interaction toggles, max duration). Draft mode (`video.upload`) sends to creator inbox to finish in-app.
- **Direct Post audit is a separate gate (Verified):** unaudited clients post **SELF_ONLY/private only**, accounts must be private, max 5 posting users/24h. Audited: per-creator cap typically ~15 posts/24h shared across clients. Required UX: privacy dropdown with **no default**, interaction toggles off by default, commercial-content disclosure, music-usage declaration, preview, no promotional watermarks. Internal/team-only or cross-platform-copy tools are explicitly **not acceptable** audit use cases — DigitalRoom's positioning and UX must be a genuine creator tool, and scheduled auto-posting vs per-post consent is a flagged audit design risk.
- **No native scheduling** documented; own scheduler + consent rules apply.
- **Analytics:** Display API basic counts only (followers/likes/video view/like/comment/share counts); no watch-time/audience data. Research API is academic-only. No published per-call price.

## 8. YouTube (Data API v3 + Analytics API)

- **Auth:** Google Cloud project + OAuth 2.0; upload scope `youtube.upload` (narrowest); API key cannot upload; Brand Accounts via channel selection at consent (detail **UNVERIFIED**). Testing-mode consent → refresh tokens expire in 7 days; unverified apps capped at 100 users; sensitive scopes need Google OAuth verification for public use.
- **Publishing:** resumable `videos.insert`, max **256 GiB**; title/description/tags/category, custom thumbnail, privacy public/unlisted/private. **Native scheduling verified:** `status.publishAt` with private-until-publish. Shorts are normal vertical uploads (exact current rules UNVERIFIED); Community posts have no public API found (**UNVERIFIED** absence). Unverified-project uploads are no longer private-restricted per current quota guide (older pages conflict — current guide wins).
- **Quota (per project, shared across ALL DigitalRoom users — Verified):** 100 `videos.insert`/day, 100 `search.list`/day, 10,000 units/day other endpoints; resets midnight Pacific. More requires **API Compliance Audit** + quota extension. No per-call fee.
- **Analytics:** YouTube Analytics API (views, watch time, engagement, subscribers, traffic, demographics; monetary needs Partner Program + extra scope); data lag ~48–72h (**UNVERIFIED** on fetched page).

## 9. X (X API)

- **Fetch caveat:** docs.x.com could not be fetched directly; figures are consistent across sources quoting official pages and are **UNVERIFIED against the live official page** — re-check in Developer Console before budgeting.
- **Auth:** developer account + app; OAuth 2.0 Authorization Code + PKCE (`tweet.read`, `tweet.write`, `users.read`, `media.write`, `offline.access`); access ~2h; app-only Bearer cannot post.
- **Publishing:** `POST /2/tweets` (280 chars, longer for Premium — account-dependent); media first via `/2/media/upload` (images ≤5MB; chunked for video/GIF); up to **4 images, 1 GIF, or 1 video**; no carousel beyond 4-image grid; **no native scheduling** documented.
- **Pricing (pay-per-use since 2026-02-06; subscriptions retired):** reported **$0.015/post, $0.20/post containing a URL** (~13×), reads billed per resource, owned reads cheaper, 3M post-reads/month cap then Enterprise. Prepaid credits on DigitalRoom's developer account — **no BYOK equivalent**; who pays is a product decision (§10).
- **Limits reported:** post 100/15min/user, 10,000/24h/app (docs internally disagree — read rate-limit headers). No app-review gate for posting scopes reported.
- **Analytics:** public/organic metrics on own posts; reads are billed — analytics sync must be budget-aware.

## 10. Capability matrix (summary)

| Platform | Publishable account | Text | Image | Video | Carousel | Native schedule | Analytics | Customer gate | Cost |
|---|---|---|---|---|---|---|---|---|---|
| Instagram | Professional only | ❌ media req. | ✅ JPEG ≤8MB | Reels/Stories | ✅ ≤20* | ❌ | ✅ (≥~100 fol. demo.) | Advanced Access + Biz Verification | No fee doc. |
| Facebook | Page only | ✅ | ✅ ≤10MB | ✅ + Reels | Multi-photo | ✅ 10min–30d* | ✅ (none <100 likes) | Advanced Access + Biz Verification | No fee doc. |
| Threads | Authorizing profile | ✅ ≤500 | ✅ ≤8MB | ✅ specs UNVER. | ✅ 2–20 | ❌ | ✅ | App Review (testers before) | No fee doc. |
| LinkedIn member | Personal profile | ✅ | ✅ multi | ✅ | ❌ sponsored | ❌ | ❌ self-serve | Self-serve, no review | No price pub. |
| LinkedIn Page | Company Page | ✅ | ✅ multi | ✅ | ❌ sponsored | ❌ | ✅ | Community Mgmt vetting (legal org) | No price pub. |
| Pinterest | Own accounts (biz app) | ❌ Pin=media | ✅ | ✅ | ✅ 2–5 | ❌ | ✅ 90-day | Trial sandbox → Standard review | No price pub. |
| TikTok | Creator account | ❌ caption | Photo posts | ✅ | Photo multi | ❌ | Basic counts | Review + Direct Post audit | No price pub. |
| YouTube | Channel | ❌ | Thumbnail | ✅ 256GiB | ❌ | ✅ publishAt | ✅ full | OAuth verification; quota audit | Quota-gated |
| X | User account | ✅ | ✅ ≤4 | ✅ 1 | 4-grid | ❌ | Billed reads | Account + credits | **Pay-per-use*** |

\* Conflicting or UNVERIFIED figure — see platform section; verify at implementation.

## 11. Launch sequencing recommendation (PROPOSED)

1. **Start own-account / standard access first** (internal + design-partner use): Meta Standard Access, Threads testers, LinkedIn member posting, Pinterest Trial (internal only — invisible Pins), TikTok draft-upload + private Direct Post, YouTube testing mode, X with credits. This proves the publishing engine without review dependency.
2. **Submit long-pole applications early, in parallel with Step 4 build:** Meta App Review + Business Verification (IG/FB/Threads permissions), Pinterest Standard (demo video), TikTok Direct Post audit (creator-tool positioning + required UX), LinkedIn Community Management (legal-organisation vetting, dedicated app), YouTube OAuth verification, then quota audit when volume justifies.
3. **Interim modes are product features, not failures:** LinkedIn personal-profile posting while Page vetting runs; TikTok inbox-draft mode pre-audit; Facebook native scheduling optional behind DigitalRoom queue.
4. **X decision before Step 4:** absorb / pass-through / per-post warning, with link-post cost surfaced in composer (price re-verified in console first).
5. Onboarding copy always states current access tier truthfully (e.g. "Pinterest publishing launches after platform review; connect now to prepare boards").

## 12. Sources (official, accessed 2026-12-19)

developers.facebook.com (Instagram Platform + Unified Login, Content Publishing, Pages API, Threads API, App Review) · learn.microsoft.com/en-us/linkedin/marketing (Posts API, Community Management review/overview, Page statistics) · developers.pinterest.com (access tiers, rate limits, organic reporting, connect app) · developers.tiktok.com (Content Posting get-started, Content Sharing Guidelines, photo post reference, scopes) · developers.google.com/youtube (videos.insert, quota & compliance audits, getting started, Analytics reference) · docs.x.com/x-api/getting-started/pricing (UNVERIFIED live fetch). Full lists in `../research/meta-platforms.md` and `../research/social-platforms-2.md`.
