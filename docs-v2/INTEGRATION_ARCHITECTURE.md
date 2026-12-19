# Integration Architecture — DigitalRoom

**Product:** DigitalRoom — AI Digital Marketing Operating System (Product Blueprint V2)
**Date:** 2026-12-19 · **Status:** Step 1 V2, documentation only
**Related:** [WordPress Integration](WORDPRESS_INTEGRATION.md) · [Social Media Integrations](SOCIAL_MEDIA_INTEGRATIONS.md) · [AI Engine](AI_ENGINE_ARCHITECTURE.md) · [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md) · [Security & Privacy](SECURITY_AND_PRIVACY.md) · [Database Design](DATABASE_DESIGN.md)

> **CONFIRMED** = user-approved decision · **PROPOSED** = recommendation awaiting approval · external facts carry Verified/UNVERIFIED labels from official-source research (2026-12-19): `../research/wordpress-searchconsole.md`, `meta-platforms.md`, `social-platforms-2.md`, `fashn-replicate.md`, `gemini-openai.md`.

---

## 1. Purpose

One connector framework for every external system DigitalRoom talks to: AI providers (BYOK keys), WordPress sites (Application Passwords / OAuth), social platforms (OAuth), Google Search Console (OAuth), and future analytics/ESP connectors. Product modules depend on connector **capabilities**, never on a platform's raw API.

## 2. Connector framework

Each connector implements a common lifecycle (**PROPOSED** interface):

```
describe()          -> metadata, auth type, capability matrix entry, review status
connect(credentials | oauth_code) -> connection (tested before saved as active)
test(connection)    -> healthy | degraded(reason) | broken(reason)
capabilities(connection) -> what THIS account may actually do (role/scope aware)
execute(action, payload, connection) -> result | mapped error
refresh(connection) -> token refresh where supported
disconnect(connection) -> revoke locally (+ provider revoke where supported)
```

- **Capability matrix pattern:** every connector declares a static matrix (publish text/image/video/carousel, native scheduling, analytics depth, quotas, account-type requirements, review gates) **and** a runtime capability check per connection (e.g. WordPress user capabilities via `users/me?context=edit`; Meta Page task `CREATE_CONTENT`; LinkedIn member vs Page scope). UI enables only actions both layers allow — unsupported functionality is never represented as implemented (**CONFIRMED**).
- Connectors are versioned; platform API version pinning is explicit (Meta Graph versions retire ~2 years after release; LinkedIn monthly `Linkedin-Version` sunsets — both verified), with an upgrade cadence task in the roadmap, not an afterthought.
- All connector traffic is server-side. Android/Web receive only DigitalRoom API responses; tokens/keys never reach clients.

## 3. Credential and token vault

- **Envelope encryption** for every secret class: AI API keys, WordPress Application Passwords, OAuth access/refresh tokens, Search Console tokens. Stored: ciphertext, wrapped data key, key ID, last-4/fingerprint for display, scopes granted, expiry, connection status. Plaintext exists only in worker memory during a call.
- **OAuth flows** run through DigitalRoom backend redirect endpoints with PKCE where the platform supports it, state/nonce CSRF protection, and minimal scopes per feature (least privilege — e.g. Search Console `webmasters.readonly` by default, write scope only if sitemap submission is enabled; verified scope split).
- **Token lifecycle:** proactive refresh jobs before expiry where refresh exists (Threads/Instagram 60-day long-lived tokens refreshable after 24h; Pinterest continuous refresh; TikTok/X short access + refresh); where it does not (LinkedIn self-serve 60-day tokens, no programmatic refresh for non-partners — verified), the UX schedules re-consent reminders before expiry and publishing queues degrade gracefully (jobs held, user notified — never silently failed).
- **Revocation/invalidation handling:** password changes, permission removal, or app deauthorisation surface as `broken` connections with a reconnect flow; queued jobs for a broken connection pause rather than error-loop.
- Secret rotation: platform encryption keys rotate via key-ID versioning; user credential replacement is a first-class flow (test new → swap → delete old).

## 4. Health checks and status

- Connection test on connect, on demand, and on a schedule (**PROPOSED** daily + before scheduled publish batches): cheap authenticated probe per platform (WordPress `users/me`, Meta token debug/account read, etc. — exact probes per connector doc).
- Health states shown in Integrations settings and Dashboard: `connected`, `expiring_soon`, `degraded` (partial scopes/quota), `broken` (auth), `review_pending` (platform access not yet approved for customer accounts).
- **Review-gate honesty:** several platforms work for own accounts immediately but require review/audit before serving customer accounts (Meta Advanced Access + Business Verification; Threads App Review; Pinterest Standard access; TikTok Direct Post audit; LinkedIn Community Management vetting; YouTube OAuth verification/quota audit — all verified). The connector registry records DigitalRoom's current access tier per platform, and onboarding copy reflects it truthfully.

## 5. Rate limits, quotas, and politeness

- Per-connection and per-app quota tracking where platforms publish limits (e.g. Instagram 100 posts/24h/account, Threads 250/24h, Facebook Reels 30/24h/Page, LinkedIn Share 150/member/day, Pinterest tier limits, YouTube 100 uploads/day/**project** shared across all users, X pay-per-use credits — verified figures in connector docs; X prices UNVERIFIED against live page).
- Quota-aware queues: publishing/generation jobs check remaining quota before firing; exhaustion defers with a visible reason instead of failing.
- Where no platform limit is documented (WordPress core REST has none documented — verified absence), DigitalRoom imposes its own conservative per-site concurrency + backoff on 429/5xx, respecting host/security-plugin limits defensively.
- Usage headers/error codes are parsed per platform; throttling triggers exponential backoff with jitter, never tight retry loops.

## 6. Webhooks and callbacks

- Inbound webhooks (provider job completion, platform events) are signature-verified where the platform supports signing, idempotent (event ID dedupe), and treated as accelerators — state is always reconciled by re-fetching from the platform.
- OAuth redirect and webhook endpoints are the only public unauthenticated surfaces besides auth; both are rate-limited and audit-logged.

## 7. Error mapping

Connector errors map to the shared taxonomy (auth invalid/expired, permission missing, quota, rate limit, input rejected/moderation, platform unavailable, review required, unknown) with user-actionable messages. Raw platform payloads are stored server-side for support, sanitised of secrets before any display.

## 8. Adding a connector (checklist)

1. Official-docs research note with Verified/UNVERIFIED labels (auth, scopes, account types, media limits, quotas, analytics, review gates, pricing).
2. Capability matrix entry + runtime capability probe.
3. Vault integration (secret class, refresh/re-consent behaviour).
4. Contract tests with recorded fixtures; sandbox/test-account verification where the platform offers one (e.g. Pinterest Trial, TikTok sandbox — noting their visibility limits).
5. UI metadata: honest capability labels, connection wizard copy, review-status disclosure.
6. Roadmap placement respecting review lead times (start long-pole applications early — see [Social Media Integrations](SOCIAL_MEDIA_INTEGRATIONS.md) sequencing).

## 9. Open questions

- DigitalRoom's own developer-app registrations per platform (business verification, privacy policy, demo videos) — operational prerequisite list for Step 4, owner TBD.
- X cost model: platform absorbs, passes through, or warns per post (link posts ≈13× plain — price UNVERIFIED live) — product decision required.
- Whether WordPress.com/Jetpack connector (separate OAuth2 API) is Step 4 or Step 5 — **PROPOSED** Step 5, self-hosted first.
