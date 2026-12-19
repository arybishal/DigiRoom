# Feature Specification — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · Behaviour, state and error rules that apply across modules. Module detail: [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md). Requirements: [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md).

## 1. Global behaviour rules

1. **Brand context:** every create/generate/publish action executes inside the active workspace + brand. Switching brand clears in-progress selections that belong to the previous brand (with warning if unsaved).
2. **No dead controls:** a visible action works, or is disabled with a visible reason (missing provider, missing permission, unsupported by platform/model). Unsupported platform/model features are hidden or labelled — never simulated.
3. **Honest states:** empty, loading, error, offline and partial-data states are designed per screen ([SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md)); fake data, fake metrics and fake success are prohibited.
4. **Cost transparency:** before any paid generation/publish (notably X posts), show estimated cost labelled as estimate with basis; token/compute-priced providers never quoted as exact.
5. **Confirmation & undo:** destructive actions (delete brand/model/product/asset/account, remove credential, disconnect account) require confirmation naming consequences; soft-delete with retention window where specified in [DATABASE_DESIGN.md](DATABASE_DESIGN.md).
6. **Autosave:** content drafts, composer drafts and workflow drafts autosave; leaving a screen never loses work silently.
7. **Offline:** browsing cached brands/assets/calendar works offline (Android); generation/publishing actions queue as drafts with clear "will send when online" state — never marked done offline.

## 2. State machines

**Content document:** `idea → drafting → in_review → approved → scheduled → published → archived`. Rejection returns `in_review → drafting` with comment. Editing published content creates a new version; republishing is an explicit action.

**Generation job (content/image/fashion):** `queued → validating → running → provider_waiting → processing → succeeded | failed | cancelled | expired`. Provider job ID persisted before polling (restart resumes, no double charge). Cancel honoured where provider supports it; otherwise local-discard with honest message.

**Publishing job:** `draft → awaiting_approval → scheduled → publishing → published_confirmed | failed | cancelled`. `published_confirmed` requires external post ID + readback where API allows. A sent request alone is never success. Attempts are recorded immutably.

**Approval request:** `pending → approved | rejected | expired`; approver, timestamp, comment recorded; automation/content/publishing share this model.

**Integration connection:** `connected | degraded (token expiring) | expired | revoked | error`. Degraded/expired surfaces on Dashboard + Integrations with reconnect action; scheduled items on an expired connection fail visibly at due time with notification, not silently.

**Automation execution:** `running → waiting_approval | waiting_delay → succeeded | failed | cancelled`, per-step status + logs.

**Campaign:** `draft → active → paused → completed → archived`.

## 3. Editorial & generation behaviour

- Generation always applies compiled writing rules for the brand/content-type/platform/language; user may view the compiled summary (rule names + plain-language effect), never internal system prompts or secrets.
- Rule conflicts block generation with a resolution prompt listing both rules; hard constraints (banned terms, mandatory disclaimers) win over style rules.
- Regeneration creates a new version/result; previous versions remain restorable.
- Repurposing preserves source link (derived-from) so analytics can trace performance to origin content.
- AI output is labelled AI-generated in metadata/provenance; human edits tracked by version author.

## 4. Publishing behaviour

- **Modes:** Manual (publish now by authorised user), Approval-based (requires approval record), Automatic (pre-authorised policy: channels, content types, time windows, approver-exempt rules — set by Owner/Admin only).
- **Scheduling:** stored UTC, displayed in user's IANA timezone; DST transitions resolve to the intended local wall-clock time with notice if ambiguous.
- **Idempotency:** each publishing job carries an idempotency key; retries and worker restarts cannot double-post. Platform containers (Meta) are created just-in-time because they expire (~24h).
- **Quota:** per-account platform quotas tracked and surfaced (e.g. Meta daily caps); queue defers rather than fails when quota exhausted, with user notification.
- **Failure:** classified (auth expired, permission, media invalid, quota, platform outage, policy rejection) with next action; retry policy per class; failed items stay visible in Calendar/queue until resolved or cancelled.
- **WordPress:** publish verifies post status after submission; scheduled posts verified after due time; missed WP-Cron schedules recovered by DigitalRoom-side publish.

## 5. Integration behaviour

- Connection flow always: authorise → capability preflight → show exactly what DigitalRoom can/cannot do with this account → save. Capability changes (permission revoked, token expired) re-run preflight and downgrade UI honestly.
- Tokens/keys: encrypted vault, refresh jobs before expiry where platform allows, re-consent UX where it does not (e.g. LinkedIn 60-day, no self-serve refresh — per research).
- Media pipeline per platform: format conversion (e.g. Instagram JPEG ≤8MB, ratio crops), signed public URLs for platform fetch, renditions for Reels/Stories/Shorts.

## 6. Error taxonomy (user-facing)

| Class | Example | User message pattern | Retry |
|---|---|---|---|
| Validation | Image too large, caption too long for platform | Specific field + limit | Fix & resend |
| Permission | Role cannot publish; platform scope missing | Who/what is needed | After grant |
| Credential | AI key invalid, token expired | Reconnect/test action | After reconnect |
| Quota/Cost | Provider credits exhausted, X balance, daily cap | Amount/limit + reset time if known | At reset |
| Provider/Platform | 5xx, timeout, moderation rejection | Plain reason + job ID for support | Auto backoff where safe |
| Conflict | Rule contradiction, external WP edit detected | Both versions shown, choose | After resolve |
| Not supported | Feature unavailable for account/model | Honest explanation + alternative | No |

Errors never expose secrets, internal prompts, or raw provider payloads to end users; full detail goes to logs/audit.

## 7. Search, filtering, organisation

Global search across content, assets, campaigns, brands (workspace-scoped, permission-filtered). Lists support filter by brand/status/type/date and sort by updated/scheduled/performance where data exists. Tags and collections are brand-scoped.

## 8. Notifications

Events: approval requested/decided, publish confirmed/failed, generation complete/failed, token expiring/expired, automation run outcome, quota warnings. In-app inbox is source of truth; push (PROPOSED FCM) mirrors it. Users control per-event channels; publishing-failure and approval notifications default on.

## 9. Accessibility & localisation

48dp minimum targets, contrast-checked monochrome palette (faint grey for non-essential text only), TalkBack/VoiceOver labels, dynamic type, reduced motion, colour never the sole status signal. UI language English at launch (PROPOSED); content generation multi-language from Phase 3; UI localisation framework-ready.
