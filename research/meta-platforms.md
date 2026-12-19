# Meta Platforms Research — Instagram, Facebook Pages, Threads

**Project:** DigitalRoom (Product Blueprint V2, documentation only)
**Accessed:** 2026-12-19
**Sources:** Meta for Developers official documentation (developers.facebook.com) only.
**Method note:** Meta's documentation pages are partly bot-gated; several pages returned HTTP 403 to direct fetch on 2026-12-19, so those facts were verified through the search index's rendering of the same official pages and cross-checked for consistency. Anything that could not be confirmed, or where Meta's own pages conflict, is marked **UNVERIFIED**. Do not treat UNVERIFIED items as confirmed capability in the blueprint.

---

## 1. Instagram — Instagram Platform (formerly Instagram Graph API)

### 1.1 Account types
- API serves **Instagram professional accounts only** (Business or Creator). Personal/consumer accounts cannot be published to or read; the old Basic Display API for consumer accounts was shut down (4 Dec 2024).
- Three login setups exist (as of Oct 2026 docs):
  | Setup | Login | Facebook Page required | Business portfolio | Token | API host |
  |---|---|---|---|---|---|
  | Instagram API with **Unified Login** (recommended for new integrations) | Instagram or Facebook | No | Required | Business Integration System User access token | `graph.facebook.com` |
  | Instagram API with **Instagram Login** | Instagram | No | Not required by flow | Instagram User access token | `graph.instagram.com` |
  | Instagram API with **Facebook Login** | Facebook | Yes — IG account linked to a Page; user needs `MANAGE`/`CREATE_CONTENT` Page task | Depends on configuration | Facebook User or Page access token | `graph.facebook.com` |
- New Meta apps may no longer be able to select Instagram Login setup (dashboard directs to Unified Login) — **UNVERIFIED** from official page text; plan new integration on Unified Login.

### 1.2 Auth / OAuth
- Meta app (Business type) + login configuration listing requested permissions/assets; user approves in Meta's dialog; server exchanges code for access token.
- Instagram Login tokens: short-lived (~1 hour) exchanged server-side for long-lived (~60 days), refreshable after 24 hours.
- Unified Login token belongs to the client's business portfolio (survives the individual leaving) — good for agency/client model.
- App secret and tokens must stay server-side.

### 1.3 Permissions
- Unified/Facebook Login: `instagram_basic` (profile/media read), `instagram_content_publish` (publish posts, reels, stories, carousels), `instagram_manage_comments`, `instagram_manage_insights` (account/media insights), `instagram_manage_messages`, `instagram_shopping_tag_products`; Facebook Login flow also typically needs `pages_read_engagement` (and `pages_show_list`); `ads_management`/`ads_read` only if Page access is via Business Manager / ads features.
- Instagram Login equivalents: `instagram_business_basic`, `instagram_business_content_publish`, `instagram_business_manage_comments`, `instagram_business_manage_insights`, `instagram_business_manage_messages`.

### 1.4 App Review / access levels
- **Standard Access** (default): only people with a role on the app / accounts you own or manage. No App Review.
- **Advanced Access**: required to serve accounts you don't own/manage (i.e. DigitalRoom customers). Requires **App Review per permission + Business Verification** + app in Live mode.
- Practical consequence: internal/own-brand use can ship without review; multi-customer SaaS cannot launch publishing until review passes.

### 1.5 Publishing flow (media containers)
1. Create container: `POST /{ig-user-id}/media` with public `image_url`/`video_url`, optional `caption`, `media_type` for REELS/STORIES/CAROUSEL. Meta fetches media from a **publicly accessible URL** (no direct binary upload for images; resumable upload exists for video in some flows — UNVERIFIED detail).
2. Poll `GET /{container-id}?fields=status_code` until `FINISHED` (values: `IN_PROGRESS`, `FINISHED`, `PUBLISHED`, `ERROR`, `EXPIRED`); Meta suggests checking ~once/minute for up to 5 minutes.
3. Publish: `POST /{ig-user-id}/media_publish` with `creation_id` → returns published media ID.
- Containers **expire after 24 hours** if unpublished. Max **400 containers per rolling 24 hours** per account.
- **No native scheduling parameter**: post goes live when `media_publish` is called. DigitalRoom's own scheduler must hold the queue and fire at publish time (create container shortly before, respecting 24h container expiry).

### 1.6 Media types & limits
- Single image: **JPEG only**, ≤8 MB, width 320–1440 px, aspect ratio 4:5 to 1.91:1.
- Carousel: images/videos mix, all cropped to first item's aspect ratio (default 1:1); Reels cannot be carousel items. Item cap: older docs 10, Content Publishing guide updated Oct 2026 says **20** — treat 20 as current, **verify at implementation** (conflicting official pages).
- Reels: MOV/MP4 (H.264/HEVC, AAC), 3 s–15 min, ≤300 MB, 23–60 fps, width ≤1920 px, 9:16 recommended. Cover image JPEG ≤8 MB.
- Stories: image JPEG ≤8 MB; video 3–60 s, ≤100 MB; 9:16 recommended. Story stickers (link/poll/location), filters and shopping tags are **not** supported via API (shopping tagging needs separate permission/flow).
- Caption: ≤2,200 characters, ≤30 hashtags, ≤20 @-tags (per IG User Media reference summaries — verify at implementation).

### 1.7 Publishing quota & rate limits
- **100 API-published posts per rolling 24 hours** per account (carousel = 1 post); check via `GET /{ig-user-id}/content_publishing_limit?fields=quota_usage,config`. Older Meta materials cite 25/50 — current guide value is 100; still, query the endpoint rather than hardcoding.
- General calls: Business Use Case limit ≈ **4,800 × impressions (last 24 h)** per app+account pair per rolling 24 h; low-reach accounts get small budgets. Business Discovery/Hashtag Search use platform limit 200 × daily active users/hour. Hashtag search: 30 unique hashtags / 7 days / account.

### 1.8 Analytics / insights
- `instagram_manage_insights` (or `instagram_business_manage_insights`): account insights (`/{ig-user-id}/insights`) and media insights (`/{ig-media-id}/insights`): views (replaced impressions/plays in 2025), reach/viewers, total_interactions, likes/comments/saves/shares, profile views, follower demographics (withheld below ~100 followers), etc. Metric availability varies by media type; one unsupported metric can fail the whole call — request per media type.
- Insights only for professional accounts; demographics/estimated metrics must be labelled as estimated in DigitalRoom analytics.

### 1.9 Restrictions
- Personal accounts: no access at all.
- No native scheduled publishing; no story stickers/filters; media must be publicly fetchable at container creation.
- Page Publishing Authorization may block Facebook-Login flow until completed on the linked Page.

---

## 2. Facebook — Pages API (Graph API)

### 2.1 Account types
- Publishing is to **Facebook Pages only**. Personal profiles are not publishable via API (`publish_actions` deprecated 2018; Share dialog is the consumer route). Groups API/`publish_to_groups` deprecated in Graph v19.0 and removed — Groups are **not** a supported destination.
- The connecting person must be able to perform the **`CREATE_CONTENT`** task on the Page (`MODERATE` for comments, `ANALYZE` for insights, `MANAGE` for admin).

### 2.2 Auth / tokens
- Facebook Login / Facebook Login for Business (OAuth): user grants permissions → short-lived user token → exchange server-side for long-lived user token (~60 days) → `GET /me/accounts` returns each Page with its **Page access token**. Page tokens derived from a long-lived user token do not expire on their own, but die if the user revokes, changes password/security state, or loses Page access — DigitalRoom must handle reconnection.
- All publish calls use the **Page access token** (posts appear as the Page). Never expose Page tokens to frontend/mobile clients; store encrypted server-side.

### 2.3 Permissions
- Core publishing set: `pages_manage_posts` (create/edit/delete Page posts, photos, videos; depends on the next two), `pages_read_engagement` (read Page content/engagement), `pages_show_list` (list Pages user manages).
- Extras as needed: `pages_manage_engagement` (reply/moderate comments), `pages_read_user_content` (visitor content), `read_insights` (Page/post insights), `publish_video` (video publishing in some flows — request defensively; exact requirement varies by endpoint, **UNVERIFIED** per-endpoint matrix).

### 2.4 App Review / access levels
- Standard Access: Pages managed by people with a role on the app only.
- Advanced Access for customer Pages: **App Review per permission + Business Verification**. Same launch gate as Instagram.

### 2.5 Publishing endpoints
- Text/link/multi-photo: `POST /{page-id}/feed` (`message`, `link`, `attached_media` for pre-uploaded unpublished photos).
- Photo: `POST /{page-id}/photos` (public `url` or file upload; ≤10 MB; JPEG/BMP/PNG/GIF/TIFF). Multi-photo = upload each unpublished, then one `/feed` post attaching them.
- Video: `POST /{page-id}/videos` (hosted `file_url` or resumable upload flow; large files via `graph-video.facebook.com` / resumable sessions).
- Reels: three-phase `POST /{page-id}/video_reels` (start → upload bytes to `rupload.facebook.com` → finish with `video_state` = `PUBLISHED`|`SCHEDULED`|`DRAFT`). Specs: 9:16, min 540×960 (1080×1920 recommended), 3–90 s, 24–60 fps, MP4 recommended.
- Stories: `/{page-id}/photo_stories` and `/{page-id}/video_stories` (photo ≤10 MB; media already used in a published post cannot be reused for a Story — re-upload).
- Edit/delete own posts: `POST`/`DELETE /{page-post-id}`. Read back: `GET /{page-id}/feed`, `/{page-id}/published_posts`, scheduled queue `GET /{page-id}/scheduled_posts`.

### 2.6 Scheduling (native support)
- Feed/photo posts: `published=false` + `scheduled_publish_time` (Unix/ISO/relative). Minimum **10 minutes** ahead. Maximum window conflicts across Meta pages: Posts guide says **30 days**, Page Feed reference says **75 days** — **UNVERIFIED**; design DigitalRoom to hard-validate ≥10 min, warn beyond 30 days, and let API arbitrate (or cap at 30 days for predictable UX).
- Reels: `video_state=SCHEDULED` + `scheduled_publish_time`, >10 min and **within 29 days**.
- Confirm actual publication by reading the post (`is_published`, `permalink_url`) — a scheduled request is not proof of publication.

### 2.7 Limits & rate limits
- No published fixed daily Page-post cap; constrained by call budget + spam protections.
- **Reels: 30 API-published Reels per Page per rolling 24 hours** (Meta asks apps to self-enforce, especially with scheduling).
- Graph call budget: Business Use Case style limits (commonly cited 4,800 × engaged users per 24 h for Pages; exact formula per endpoint **UNVERIFIED**). Handle throttling errors with backoff; read usage headers.

### 2.8 Analytics / insights
- `read_insights` + `pages_read_engagement` (+ `ANALYZE` task): `GET /{page-id}/insights?metric=...&period=day|week|days_28|lifetime`, `GET /{post-id}/insights` (impressions/views, reactions, clicks, etc.).
- Pages with **<100 likes return no insights**. Metrics are regularly deprecated across versions — pin Graph version, build metric list per version, expect churn.

### 2.9 Restrictions
- Pages only; no profiles, no Groups.
- Scheduling window conflict (above); duplicate-content/spam enforcement can reject posts.
- Graph API versions retire ~2 years after release — version pinning + upgrade cadence required.

---

## 3. Threads — Threads API

### 3.1 Account types
- Any Threads profile that authorizes the app (Threads accounts are linked to Instagram accounts, but API auth is Threads-specific; no professional-account requirement documented — **UNVERIFIED** whether business/creator status changes anything).
- Separate app credentials: Threads app ID/secret within the Meta app; Facebook/Instagram tokens do not work here.
- Hosts: `graph.threads.net` or `graph.threads.com`, version `v1.0`.

### 3.2 Auth / OAuth
- Authorization window: `https://threads.net/oauth/authorize` (also threads.com) with scopes; code is single-use, valid 1 hour.
- Exchange code at `POST graph.threads.net/oauth/access_token` → short-lived token (1 hour) → `GET /access_token?grant_type=th_exchange_token` → **long-lived token (60 days)** → refresh with `th_refresh_token` once ≥24 hours old, before expiry (expired tokens cannot refresh — schedule refresh jobs).

### 3.3 Permissions
- `threads_basic` — required for every call (own profile/posts).
- `threads_content_publish` — create/publish posts and replies.
- `threads_read_replies`, `threads_manage_replies` — read/hide/manage replies.
- `threads_manage_insights` — post/account insights.
- (Newer additions seen in docs: mentions, keyword search, location tagging, delete — permission names/scope **UNVERIFIED**, verify before promising.)

### 3.4 App Review / access
- Before App Review approval + app published: only invited **Threads Testers** (app roles) can authorize. Serving customer accounts requires **App Review** for each `threads_*` permission. Own-account use works in development mode without review.

### 3.5 Publishing flow (media containers)
1. Create container: `POST /{threads-user-id}/threads` with `media_type=TEXT|IMAGE|VIDEO|CAROUSEL`, `text`, public `image_url`/`video_url`; carousel = child containers with `is_carousel_item=true`, then parent `CAROUSEL` with `children`. Replies via `reply_to_id`; AI disclosure via `is_made_with_ai=true` on container creation.
2. Wait/poll `GET /{container-id}?fields=status,error_message` until `FINISHED` (Meta suggests ~30 s average; poll ≤once/minute, ≤5 minutes). Statuses: `IN_PROGRESS`, `FINISHED`, `ERROR`, `EXPIRED`, `PUBLISHED`. Containers expire after 24 hours.
3. Publish: `POST /{threads-user-id}/threads_publish` with `creation_id` → published post ID.
- Media fetched from public HTTPS URL (no multipart upload).

### 3.6 Media & content limits
- Text ≤**500 characters** (emoji count as UTF-8 bytes), ≤**5 unique links** per post.
- Carousel: **2–20 items** (images/videos mixed).
- Image: JPEG/PNG ≤8 MB, max width 1440 px recommended (per overview media specs — verify exact bounds at implementation).
- Video specs (duration/size/codec): **UNVERIFIED** from official text retrieved; verify before blueprint promises.

### 3.7 Scheduling
- **No native scheduling parameter** in Threads API; `threads_publish` publishes immediately. DigitalRoom scheduler must queue and fire container+publish at target time (mind ~30 s processing + 24 h container expiry — create container near publish time).

### 3.8 Publishing quota & rate limits
- Per profile, rolling 24 hours: **250 API-published posts** (carousel = 1), **1,000 replies**, **100 deletions**. Check via `GET /{threads-user-id}/threads_publishing_limit` (quota_usage/config, reply/delete quotas).
- General call cap: 4,800 × impressions per 24 hours per app+user (minimum impressions floor applies).

### 3.9 Analytics / insights
- `threads_manage_insights`: post insights `GET /{threads-media-id}/insights?metric=views,likes,replies,reposts,quotes,shares` (views/shares marked "in development" — values returned but spec may change); account insights `GET /{threads-user-id}/threads_insights` (views time series, likes, replies, reposts, quotes, clicks, followers_count, follower_demographics; demographics need ≥100 followers; data from 13 Apr 2024, account data reliable from 1 Jun 2024).

### 3.10 Restrictions
- No DM/messaging API documented. No native scheduling. Tester-only until App Review.
- Purpose is narrow per Meta: publish on user's behalf and show their own posts in-app — not a general public-data/search API (keyword search exists with tight quotas; scope **UNVERIFIED**).

---

## 4. Cross-platform capability matrix (Meta rows)

| Capability | Instagram | Facebook Page | Threads |
|---|---|---|---|
| Publishable account | Professional (Business/Creator) only | Facebook Page only (CREATE_CONTENT task) | Authorizing Threads profile |
| Personal profile publishing | ❌ | ❌ | N/A (profile is the account) |
| Text-only post | ❌ (media required) | ✅ `/feed` | ✅ TEXT container |
| Single image | ✅ JPEG ≤8MB | ✅ ≤10MB, more formats | ✅ JPEG/PNG ≤8MB |
| Carousel / multi-image | ✅ up to 20 (verify; older docs 10) | ✅ multi-photo via attached_media | ✅ 2–20 items |
| Video (feed) | ⚠️ via Reels format | ✅ `/videos` resumable | ✅ VIDEO container (specs UNVERIFIED) |
| Reels / short video | ✅ 3s–15min, ≤300MB | ✅ 3–90s, 9:16, 30/day/Page | ❌ no Reels concept |
| Stories | ✅ image/video, no stickers | ✅ photo/video stories | ❌ |
| Native scheduling | ❌ (own scheduler required) | ✅ 10min–30d (75d per one reference, UNVERIFIED); Reels ≤29d | ❌ (own scheduler required) |
| Drafts | ❌ (containers expire 24h) | ⚠️ unpublished/scheduled posts; Reels DRAFT state | ❌ (containers expire 24h) |
| Publishing quota | 100 posts/24h/account; 400 containers/24h | No fixed post cap; Reels 30/24h/Page | 250 posts, 1,000 replies, 100 deletes /24h/profile |
| Analytics | ✅ account+media insights, demographics ≥~100 followers | ✅ Page/post insights, none <100 likes | ✅ post+account insights, demographics ≥100 followers |
| Auth | Unified Login (recommended) / IG Login / FB Login; 60-day long-lived or system-user token | FB Login → Page access token (non-expiring if from long-lived user token) | Threads OAuth; 60-day long-lived, refreshable |
| Key permissions | `instagram_basic`, `instagram_content_publish`, `instagram_manage_insights` | `pages_show_list`, `pages_read_engagement`, `pages_manage_posts`, `read_insights` | `threads_basic`, `threads_content_publish`, `threads_manage_insights` |
| App Review for customers | ✅ Advanced Access + Business Verification | ✅ Advanced Access + Business Verification | ✅ App Review per permission (testers only before) |
| Media delivery | Public URL fetch | URL or direct/resumable upload | Public URL fetch |
| Pricing | No API fee documented | No API fee documented | No API fee documented |

## 5. Implications for DigitalRoom blueprint
1. **One Meta app, three surfaces, three token types** — Instagram (Unified Login system-user token preferred), Facebook Page tokens, Threads long-lived tokens. Credential vault must model token type, expiry, refresh job (IG/Threads 60-day; FB Page token invalidation handling).
2. **Scheduler is ours** for Instagram + Threads (no native scheduling); Facebook can use native scheduling but unified queue + confirm-by-readback is safer and consistent. Containers expire in 24h → create containers just-in-time, never at schedule-creation time.
3. **App Review is the launch gate** for multi-customer publishing on all three; own-brand/internal use works under Standard Access/testers. Roadmap must include review submission (screencasts per permission, privacy policy, Business Verification) well before public launch.
4. **Quota-aware queue**: IG 100/day, Threads 250/day, FB Reels 30/day per account/Page; query quota endpoints, self-enforce, surface remaining quota in UI.
5. **Media pipeline**: public signed URLs for IG/Threads fetch; JPEG conversion for Instagram (≤8MB, ratio crop 4:5–1.91:1); 9:16 renditions for Reels/Stories.
6. **Analytics honesty**: label estimated metrics, handle <100 follower/like gaps, metric deprecation churn, per-media-type metric sets.
7. **Never promise**: personal-profile publishing, Facebook Groups, IG story stickers, native IG/Threads scheduling.

## 6. Official sources (accessed 2026-12-19)
- Instagram Platform overview — developers.facebook.com/documentation/instagram-platform (updated 29 Oct 2026)
- Instagram API with Unified Login: overview, Get started, Authentication and access tokens, Permissions (updated 14 Oct 2026; directly fetched) — developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login/*
- Instagram Content Publishing guide; IG User Media reference; IG User content_publishing_limit reference; Insights guide + account/media insights references — developers.facebook.com/documentation/instagram-platform/*
- Facebook Pages API: overview, Get started, Posts guide, Page Feed/Photos/Videos references, Reels Publishing API, Stories, Insights references; Permissions reference (pages_manage_posts etc.); Access Levels; Business Verification — developers.facebook.com/documentation/pages-api/* and Graph API references
- Threads API: overview, Posts, Insights, Get access tokens / long-lived tokens, permissions — developers.facebook.com/documentation/threads/* (docs.threads paths redirect there)
- Meta App Review / Advanced Access documentation — developers.facebook.com/documentation/app-review (path UNVERIFIED)

## 7. UNVERIFIED / conflicts to resolve at implementation
- IG carousel cap 10 (older) vs 20 (Oct 2026 guide); IG publishing quota 25/50 (older) vs 100 (current).
- Whether new apps can still choose Instagram Login setup vs Unified-only.
- FB scheduled window max 30 vs 75 days; exact `publish_video` requirement per endpoint; exact Page call-budget formula.
- Threads video specs; newer Threads permissions (mentions/search/location/delete) exact names and review needs; Threads account-type requirements.
- Exact current Graph API version to pin (docs examples in late 2026 show v27.0).
