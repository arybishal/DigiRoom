# Publishing & Scheduling Architecture — DigitalRoom

**Product:** DigitalRoom — AI Digital Marketing Operating System (Product Blueprint V2)
**Date:** 2026-12-19 · **Status:** Step 1 V2, documentation only
**Related:** [Social Media Integrations](SOCIAL_MEDIA_INTEGRATIONS.md) · [WordPress Integration](WORDPRESS_INTEGRATION.md) · [Marketing Automation](MARKETING_AUTOMATION_ARCHITECTURE.md) · [Content Engine](CONTENT_ENGINE_ARCHITECTURE.md) · [Integration Architecture](INTEGRATION_ARCHITECTURE.md) · [Database Design](DATABASE_DESIGN.md)

> **CONFIRMED** = user-approved decision · **PROPOSED** = recommendation awaiting approval · platform facts carry Verified/UNVERIFIED labels from official-source research (2026-12-19).

---

## 1. Publishing modes (CONFIRMED)

DigitalRoom supports all three modes, selectable per workspace/brand/destination, with the most restrictive applicable policy winning:

1. **Manual publishing** — a human clicks Publish/Schedule for each item.
2. **Approval-based publishing** — content must be approved (recorded approver + version) before it can be scheduled/published; scheduling without approval is impossible in this mode.
3. **Configurable automatic publishing** — explicitly authorised workflows/policies may publish without per-item approval (see [Marketing Automation](MARKETING_AUTOMATION_ARCHITECTURE.md)); opt-in per workflow + destination, revocable, audit-logged with policy version.

**Non-negotiables (CONFIRMED):**

- A publishing job is **never** considered successful merely because the request was sent. Success requires the platform's confirmed post identifier (and URL where available), recorded from the actual response or read-back.
- No publishing without valid user authorization and configured policy — including automation, retries, and recovery paths.
- Unsupported platform functionality is never simulated (e.g. no fake "scheduled" state for a platform where DigitalRoom's own queue is the scheduler — the UI says "Scheduled in DigitalRoom").

## 2. Scheduling model

- **Timestamps stored in UTC; the user's IANA timezone is preserved** alongside every schedule (CONFIRMED) so calendar display, DST transitions, and "9am every Monday" recurrences behave correctly. Recurring schedules store the local-time rule + timezone, materialising UTC occurrences.
- **DigitalRoom scheduler is authoritative** for Instagram, Threads, LinkedIn, Pinterest, TikTok, X and (by default) WordPress — none of these offer reliable native scheduling (WordPress `future` depends on WP-Cron site visits — Verified caveat; see [WordPress Integration](WORDPRESS_INTEGRATION.md)).
- **Native scheduling delegation** only where verified and beneficial: Facebook (`scheduled_publish_time`, ≥10min ahead, max window 30 vs 75 days conflicting/UNVERIFIED — validate ≥10min, warn >30 days; Reels ≤29 days) and YouTube (`publishAt`, private until publish). Even then, DigitalRoom tracks the job and confirms by read-back at/after publish time; delegation is a per-destination setting, default **PROPOSED** off for uniform behaviour unless the user opts in.
- Calendar (Module 08) is a view over publishing jobs + campaign events: month/week/day, drag-and-drop rescheduling (re-validates platform constraints, e.g. Facebook 10-minute minimum), approval queue, timezone-aware display.

## 3. Publishing job lifecycle

```
draft → pending_approval → approved → scheduled → preparing → publishing
      → verifying → published (external ID + URL recorded)
      ↘ failed (mapped error, attempt history)  ↘ cancelled  ↘ expired
```

- **Preparing** does just-in-time work: media rendition per platform (e.g. Instagram JPEG ≤8MB aspect 4:5–1.91:1; Reels 9:16), public signed-URL minting for platforms that fetch media (Instagram/Threads), and **media-container creation** — containers expire after 24h (Verified, Instagram/Threads), so they are created minutes before publish time, never when the schedule is created. Container polling respects platform guidance (~once/minute, ≤5 minutes) before `media_publish`/`threads_publish`.
- **Publishing** executes the connector action with the vault-decrypted credential.
- **Verifying** reads back the external object where the platform allows (Facebook `is_published`/`permalink_url`, WordPress post status, YouTube video status, container status) and records external ID, URL, and actual publish timestamp. Platforms without read-back (e.g. LinkedIn member posts — read restricted, Verified) record the create-response ID and mark verification level honestly (`confirmed_by_response` vs `confirmed_by_readback`).

## 4. Idempotency and duplicate prevention

- Every publishing job carries a client-generated idempotency key; duplicate submissions (double-tap, API retry, automation re-trigger) collapse to one job.
- **Unknown-outcome rule:** if a publish request times out or the worker crashes after sending, the job enters `verifying` and reconciles against the platform (list recent posts / search by mapping / slug for WordPress) **before** any re-attempt. Blind re-publish is forbidden — duplicate public posts are treated as a severity-1 defect class.
- Content-hash + destination + scheduled-window dedupe warns on likely duplicates (same caption/media to same account within a short window) while allowing intentional reposts with explicit confirmation; platform spam/duplicate enforcement (e.g. Facebook) is surfaced via mapped errors, not pre-empted by silent suppression.
- Mapping records link DigitalRoom content version ↔ external post ID per destination, enabling sync, analytics attribution, and safe retries.

## 5. Retries, backoff, and failure recovery

- **Attempt history:** every attempt records timestamp, connector, request summary (secret-free), platform response/error mapped to the shared taxonomy, and next-retry decision. History is user-visible in the job detail.
- **Retry policy:** transient errors (5xx, throttling, network) retry with exponential backoff + jitter, capped attempts and total window; auth/permission/quota/moderation errors do **not** auto-retry — they pause the job, notify the user with the fix action (reconnect account, request review, edit content), and resume on user action or credential repair.
- **Quota-aware queues:** before firing, the scheduler checks per-account quotas (Instagram 100/24h, Threads 250/24h, Facebook Reels 30/24h/Page, LinkedIn 150/member/day, Pinterest tier limits, YouTube 100 uploads/day/project shared, TikTok audited per-creator caps — Verified figures in [Social Media Integrations](SOCIAL_MEDIA_INTEGRATIONS.md)) and defers with a visible reason rather than failing. X jobs check credit/cost policy (link-post cost warning) before firing.
- **Missed-schedule recovery:** jobs that miss their window (outage, broken connection, WP-Cron `future` misses) surface in a recovery queue with publish-now / reschedule / discard actions; nothing publishes late silently beyond a configurable grace window (**PROPOSED** default: hold for user decision if >60 minutes late for social, configurable per brand).
- Worker crashes are safe: job state is in PostgreSQL, provider/platform IDs persisted before polling, leases prevent double execution.

## 6. Approval records

- Approval requests record: content version, destinations, requested-by, approvers, decision, timestamps, comments. Editing approved content invalidates approval for the new version.
- Automatic-publishing policies record: scope (workflow/brand/destination), authorising user, policy version, created/revoked timestamps. Every automatic publish cites the policy version in its audit entry.
- Approval queue integrates with Dashboard pending-approvals and Calendar; notifications (§7) deep-link to the exact version awaiting decision.

## 7. Notifications

**PROPOSED** event set (in-app always; push/email per user preference, Step 5 push): approval requested/decided, publish succeeded (with external link), publish failed (with fix action), connection expiring/broken, quota deferral, missed schedule. Notifications never include credentials or internal prompts.

## 8. External status synchronisation

- Periodic sync (**PROPOSED** cadence per platform quota) refreshes external status (published/edited/deleted externally), engagement snapshots for Analytics, and WordPress post status/modified time.
- External deletion/edit is reflected in DigitalRoom mappings and analytics; DigitalRoom never resurrects externally deleted posts automatically.
- Analytics honesty: verified vs estimated vs unavailable metrics are labelled (e.g. Instagram demographics withheld <~100 followers, Facebook insights absent <100 likes, Pinterest 90-day lookback, TikTok basic counts only, Search Console 2–3 day lag) — see connector docs.

## 9. Timezone and calendar rules

- All stored instants UTC; all user-facing times rendered in the schedule's IANA timezone (falling back to workspace timezone), with timezone label shown when it differs from device timezone.
- DST: recurring local-time schedules keep wall-clock time across DST; one-off schedules keep the absolute instant. Ambiguous/nonexistent local times resolve by explicit rule shown in UI (**PROPOSED**: shift forward, notify).
- Platform-native scheduling inputs (Facebook Unix/ISO, YouTube RFC3339 `publishAt`, WordPress `date_gmt`) are always derived from the stored UTC instant — never from client-local strings.

## 10. Open questions

- Grace window defaults per destination class; whether Facebook/YouTube native delegation ships enabled or opt-in.
- TikTok scheduled Direct Post vs per-post consent UX — audit-risk design decision before Step 4 submission.
- X cost policy (absorb/pass-through/warn) and credit monitoring thresholds.
- Push notification provider/timing (Step 5) vs in-app + email first.
