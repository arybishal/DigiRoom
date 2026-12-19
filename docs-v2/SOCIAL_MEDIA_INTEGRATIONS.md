# Social Media Integrations — Research, Plan & How-To

**Product:** DigiRoom / DigitalRoom · **Updated:** 2026-12-19 (v0.4.0) ·
**Status:** Phase 1 shipped in app; direct API posting planned (backend OAuth)

This document is the researched plan behind Social Composer. The same
how-to content is inside the app: **Social Composer → How to connect
accounts** (one dropdown per platform).

## 1. Per-platform API requirements (researched Dec 2026)

| Platform | Account needed | Auth / permissions | Media rules | Review / audit gates | Limits |
|---|---|---|---|---|---|
| Instagram | Business/Creator (professional) only | Meta app, Instagram Login: `instagram_business_basic`, `instagram_business_content_publish`; container → `media_publish` | Public URL required; JPEG ≤8MB, 4:5–1.91:1; Reels = video | Standard Access = own accounts; Advanced Access (App Review + Business Verification) for others; 60-day long-lived tokens | Container publish flow; token refresh needed |
| Facebook Pages | Page you admin | Meta app: `pages_manage_posts`, `pages_read_engagement` (own knowledge, not sourced below) | Upload or public URL; native Page scheduling possible | Standard Access own Page; App Review + Business Verification for others | Page token management |
| TikTok | Creator account | Login Kit + Content Posting API: `video.publish` (Direct Post) / `video.upload` (inbox draft) | Video/photo; verified public URL or chunked direct upload | **Until TikTok audits the client, Direct Post is SELF_ONLY private, private accounts only, max 5 users/24h.** Audit checks the in-app posting screen: creator info, privacy dropdown with no default, interaction toggles off by default, commercial-content disclosure | Audit is the gate for public posting |
| YouTube | Channel owned by connecting Google account | OAuth `youtube.upload` (API key cannot upload); `videos.insert`; schedule via `privacyStatus=private` + `publishAt` | Direct resumable upload | Google OAuth verification for public use; Testing-mode refresh tokens expire in 7 days; since 2 Nov 2026 unverified projects are **not** locked to private | ~100 uploads/day default quota bucket |
| Threads | Threads profile (linked to Instagram) | Meta app, Threads API: `threads_basic`, `threads_content_publish`; container → publish | Public URL media | Standard Access own profile; App Review for others | Similar to Instagram |
| LinkedIn | Profile, or Company Page admin | `w_member_social` (personal); `w_organization_social` (Page, approval) | Upload media first, then Posts API | Personal self-serve; organization needs partner approval | — |
| Pinterest | Business account | `boards:read/write`, `pins:read/write` | Image/video + destination link | Trial access, then app review for standard access | — |
| X | Account + paid API tier | OAuth 2.0: `tweet.write`, `media.write`, `users.read`, `offline.access` | Media upload first, then post | Paid tier required for posting | Link posts cost more |

Sources (parent research, Dec 2026):

- Instagram: https://rizamo.com/guides/how-to-post-to-instagram-via-api/ ·
  https://ampost.io/blog/instagram-publishing-api-guide
- TikTok: https://rizamo.com/guides/tiktok-content-posting-api/ ·
  https://apiwings.com/blog/tiktok-content-posting-api
- YouTube: https://rizamo.com/guides/youtube-api-upload-video/
- Facebook Pages row is from platform knowledge, marked as such.

## 2. Architecture for direct posting (why a backend is required)

- **OAuth + token vault:** platform tokens (Meta 60-day, Google refresh,
  TikTok, X…) must be stored server-side, encrypted, refreshed on schedule.
  A phone-only app cannot safely hold client secrets or refresh reliably.
- **Public media hosting:** Meta (Instagram/Threads) fetches media from a
  **public URL** — the backend must host post media (e.g. S3 + signed/public
  URLs) at publish time. TikTok Direct Post by URL likewise needs a verified
  domain.
- **Scheduler worker:** scheduled posts must fire when the phone is off.
  A backend worker (queue + cron) publishes at the stored UTC time, with
  retry/backoff and per-platform status.
- **Status & errors:** poll container/publish status (Meta), handle TikTok
  audit states, YouTube quota; surface honest per-account results in-app.
- **Approvals:** the existing Approval publishing mode gates the worker:
  only approved posts are published.

## 3. Phased roadmap

- **Phase 1 — v0.4.0 (shipped):** Add account (Instagram, Facebook, TikTok,
  YouTube, Threads, LinkedIn, Pinterest, X), multi-select accounts, caption +
  media upload, Post now (Android share sheet into the platform app, saved as
  "Ready to post") vs Schedule (Calendar queue with accounts + media),
  Approvals respected, in-app How-to guides. Honest "Manual share" status —
  no fake OAuth.
- **Phase 2:** Backend OAuth connect for Meta (Instagram + Facebook Pages)
  and YouTube; token vault; public media hosting; scheduler worker;
  direct publish + status.
- **Phase 3:** TikTok audit (posting-screen UX rules) + Direct Post;
  Threads, LinkedIn, Pinterest, X direct posting.
- **Phase 4:** Analytics (post insights per platform), best-time suggestions,
  comment/reply management where APIs allow.

## 4. Review checklists

- **Meta App Review + Business Verification:** only needed to post for
  *other people's* accounts (Advanced Access). Own accounts work with
  Standard Access. Prepare: app icon, privacy policy URL, screencast of the
  publishing flow, business documents.
- **TikTok audit:** in-app posting screen must show creator info, privacy
  dropdown with **no default selected**, comment/duet/stitch toggles **off**
  by default, commercial-content disclosure toggle; until audited, posts are
  private (SELF_ONLY) and capped at 5 users/24h. Inbox-draft upload
  (`video.upload`) is the pre-audit fallback.
- **Google OAuth verification:** needed for public YouTube upload scope;
  Testing mode refresh tokens expire in 7 days, so verification matters for
  real scheduling.

## 5. How to connect (mirrors the in-app guides)

Current DigiRoom status for every platform: **Now: Add account + Post now via
share / Schedule queue. Direct API posting: coming with backend OAuth
connect.**

### Instagram
Account: Business/Creator. Create a Meta app at developers.facebook.com,
add Instagram product (Instagram Login), permissions
`instagram_business_basic` + `instagram_business_content_publish`, connect
your professional account. Own account = Standard Access; others = App
Review + Business Verification. Media: JPEG ≤8MB, 4:5–1.91:1, public URL.

### Facebook
Account: Page you admin. Meta app at developers.facebook.com, Facebook Login
+ Pages API, permissions `pages_manage_posts` + `pages_read_engagement`,
Page access token, post to `/{page-id}/feed`. Own Page = Standard Access;
others = App Review + Business Verification.

### TikTok
Account: creator account. App at developers.tiktok.com, Login Kit +
Content Posting API, scopes `video.publish` / `video.upload`. Until audited:
private-only Direct Post, 5 users/24h; audit checks the posting screen UX.

### YouTube
Account: your channel. Project at console.cloud.google.com, enable YouTube
Data API v3, OAuth scope `youtube.upload`, connect channel owner. ~100
uploads/day; Testing refresh tokens expire in 7 days; schedule with
`privacyStatus=private` + `publishAt`.

### Threads
Threads profile linked to Instagram. Meta app + Threads API,
`threads_basic` + `threads_content_publish`, container → publish, public-URL
media.

### LinkedIn
Profile or Company Page. App at developer.linkedin.com linked to your Page,
`w_member_social` (personal) / `w_organization_social` (Page, approval).

### Pinterest
Business account. App at developers.pinterest.com, scopes `boards:write`,
`pins:write`; trial access then review.

### X
Paid API tier. Project/app at developer.x.com, OAuth 2.0 scopes
`tweet.write`, `media.write`; upload media first; link posts cost more.
