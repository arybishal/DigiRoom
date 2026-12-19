# UI/UX Specification — DigitalRoom (Blueprint V2)

| Field | Value |
|---|---|
| Version | 2.0 (Blueprint V2) |
| Date | 2026-12-19 |
| Status | Step 1 V2 specification — documentation only |
| Related docs | [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [USER_FLOWS.md](USER_FLOWS.md) · [PRODUCT_BLUEPRINT_V2.md](PRODUCT_BLUEPRINT_V2.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) |

> **CONFIRMED** = agreed decision. **PROPOSED** = awaiting Step 1 V2 approval.

---

## 1. Experience principles

1. **One room for the whole marketing operation (CONFIRMED).** Content, creative, fashion, WordPress, social, calendar, SEO, campaigns, research, automation and analytics share one workspace, one brand context, one asset library and one approval queue. The user should never re-upload or re-explain context between modules.
2. **Brand context is always visible (CONFIRMED).** Active workspace + brand appear in the header/sidebar on every screen. Creating, scheduling or publishing always names the brand it will affect.
3. **Nothing publishes by surprise (CONFIRMED).** Publishing mode (Manual / Approval / Automatic) is explicit, approval queues are prominent, and automatic publishing requires configured guardrails plus confirmation.
4. **Capability honesty (CONFIRMED).** If a platform/provider/account type cannot do something, the UI says so with the reason and the remedy (connect account, upgrade account type, complete platform review/audit, add credits) — unsupported actions are hidden or disabled-with-reason, never fake-enabled.
5. **AI is an assistant with a price tag (CONFIRMED).** Every AI action shows provider, model lifecycle label (Stable/Preview/Experimental), and estimated cost before running; results are drafts until a human approves.
6. **Role-aware calm (CONFIRMED).** Owners/admins see configuration; editors see creation and queues; viewers/approvers see review surfaces. Users never see controls they cannot use without explanation.

## 2. Information architecture

### 2.1 Android (CONFIRMED primary navigation)

Bottom navigation, five tabs:

| Tab | Contains |
|---|---|
| **Home** | Dashboard: overview, pending approvals, scheduled today, recent content/generations, campaign status, integration health, AI usage, quick actions |
| **Create** | Creation hub: Article, Social post, Image, Fashion try-on, Campaign, Automation — plus Content Studio, Image Studio, Fashion Studio, Writing Rules entry points |
| **Calendar** | Month/week/day calendar, approval queue, publishing queue |
| **Assets** | Asset library: images, videos, logos, documents, creatives, model/product photos, collections |
| **Workspace** | Brands, WordPress sites, Social accounts, SEO, Research, Analytics, Campaigns, Automation, Integrations, AI Providers, Team, Settings |

Brand switcher sits in the Home header and Workspace tab; switching brand re-scopes Home, Create defaults, Calendar, Assets and queues. Module screens pushed from Create/Workspace keep the bottom nav visible except in full-screen editors (content editor, try-on workspace, composer) where it hides to maximise canvas (PROPOSED behaviour, standard pattern).

### 2.2 Web (CONFIRMED sidebar)

Sidebar (grouped, collapsible groups PROPOSED):

- **Overview:** Dashboard
- **Create:** Content Studio, Image Studio, Fashion Studio
- **Publish:** WordPress, Social Media, Calendar
- **Grow:** SEO, Campaigns, Research, Analytics
- **Operate:** Automation, Brands, Assets, Integrations, Settings

Brand switcher at sidebar top; workspace switcher + user menu at sidebar bottom; global search/command palette in top bar (PROPOSED, §7). Tablet: icon rail + labels on expand. Mobile web: bottom nav mirroring Android five tabs.

### 2.3 Responsive rules (CONFIRMED direction)

Compact (<600dp): single column, bottom nav, sheets for pickers. Medium (600–1024): two-column lists, editor + inspector side-by-side where space allows. Expanded (>1024): sidebar, multi-pane (list + detail + inspector), calendar month with event titles, automation canvas. Layouts reflow; no feature is desktop-only except PROPOSED automation canvas editing (view/run available on Android).

## 3. Global patterns

- **Headers:** screen title (27/600 Android, 28/600 web), brand context line, primary action pill right. Search fields are soft-fill pills.
- **Pickers:** bottom sheets (Android) / popovers or modals (web) with search, recent items, and "Create new" footer action. Asset picker is shared by editor, composer, WordPress and campaigns.
- **Forms:** label above field, helper below, inline validation on blur + submit, destructive actions separated and confirmed. Long forms (brand setup, integration connect) use stepped sheets with progress text, not one endless scroll.
- **Lists:** hairline rows, swipe actions on Android (archive/delete where safe), overflow menus elsewhere; filters as chips; sort menu; pull-to-refresh; pagination/infinite scroll with skeleton rows.
- **Status language:** one vocabulary everywhere — Draft, In review, Approved, Scheduled, Publishing, Published, Failed, Needs attention. Provider/model lifecycle labels: Stable, Preview, Experimental, Deprecated.
- **Notifications:** in-app notification centre (approvals requested, publish succeeded/failed, integration disconnected, quota/cost warnings, automation failures) + push (Android) / email digest (PROPOSED). Every notification deep-links to the exact item. Notification preferences per category; publishing failures always notify.
- **Offline:** cached lists/assets readable; drafts autosave locally and sync; queued actions labelled "Will send when online"; publishing never executes from a stale offline queue without re-validation.

## 4. Editorial workflow UX (Content Studio + Writing Rules)

Flow: Idea/brief → AI draft (with rules preview) → edit in rich-text editor → SEO check panel → images inserted from Image Studio/Assets at chosen positions → review/approval → publish to WordPress and/or repurpose to social → performance in Analytics.

- **Rules preview before generation (CONFIRMED):** before any AI writing run, a summary sheet lists active rule groups by scope (Global → Workspace → Brand → Content-type → Platform → Campaign) with priority order, and flags conflicts in plain language with a resolve action. The compiled internal prompt is never shown; the user sees rule names and effects.
- **Version history:** every AI generation and manual save creates a version; restore creates a new version (never destructive). Diff view highlights changed paragraphs.
- **Collaboration:** comments anchored to selections; mentions notify; presence avatars in editor header (web; Android shows "edited by" line). Role gates: viewers comment, editors edit, approvers approve.
- **Repurposing:** "Repurpose" action turns an article into social captions, newsletter, LinkedIn article etc. as linked drafts, each inheriting brand rules + platform rules.

## 5. Publishing UX (WordPress + Social + Calendar)

- **Composer honesty:** platform chips show account + capability state. Unsupported format for a platform/account (e.g. carousel, link, video length) disables that option with reason text. Character counters, media specs and first-comment/hashtag fields appear only where the platform supports them.
- **Cost warnings (CONFIRMED):** where publishing itself costs money (notably X pay-per-use, with link posts reported far more expensive than plain posts — verify current pricing in [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md)), the composer shows estimated cost before scheduling/publishing and requires confirmation above a workspace threshold (PROPOSED threshold setting).
- **TikTok consent UX (CONFIRMED constraint):** TikTok Direct Post requires creator consent/privacy selection UX per platform guidelines, and unaudited clients are restricted (private/self-only posting, private accounts, low daily user cap). The composer must implement the required privacy/consent controls and explain audit status; scheduled auto-posting to TikTok must not bypass required consent — until audit approval, TikTok items route to manual confirmation. See research notes and [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md).
- **Modes:** Manual (publish now, user taps), Approval (item enters approval queue; approver sees full preview, brand, platforms, scheduled time, cost; approve/reject/request changes), Automatic (only within workflow/policy guardrails: allowed platforms, brands, content types, time windows, cost caps; every automatic publish is logged and notified).
- **Queue & recovery:** publishing queue shows attempts, external post ID/link after confirmed success, failure reason in plain language, retry (idempotent — never double-posts), and "open in platform" link. A job is "Published" only after external confirmation, never on request-sent.
- **Calendar:** drag-and-drop reschedule (with non-drag alternative), timezone label always visible, approval-pending items visually distinct by label, failed items pinned with retry.

## 6. AI generation UX (Content, Image, Fashion)

Provider/model picker shows lifecycle label, task compatibility, and estimated cost; incompatible models are filtered out with an explanatory empty state ("No connected provider supports virtual try-on — connect FASHN AI"). Generation runs as background jobs: progress screen with honest stages, leave-and-return supported, completion notification. Results land as drafts/assets with provenance metadata (provider, model, prompt summary, rules version, cost estimate vs actual). Fashion Studio keeps V1 honesty: garment try-on separate from object editing; identity/garment preservation described as goals with quality checks, never guaranteed.

## 7. Search & command palette (PROPOSED)

Global search across content, assets, campaigns, brands, integrations and settings. Web command palette (Ctrl/Cmd-K): jump to module, create article/post/creative, switch brand, open approval queue. Android: search icon in Home/Workspace headers. Search respects workspace/brand/role permissions.

## 8. Roles & permissions UX (CONFIRMED direction)

Roles: Owner, Admin, Editor, Approver, Viewer (exact matrix in security docs). UI hides or disables-with-reason actions outside role; approval actions require Approver+; integration connect/disconnect and automatic-publishing policy require Admin+; billing/provider keys require Owner/Admin. Brand-level grants can restrict a member to specific brands; brand switcher only lists permitted brands.

## 9. Onboarding UX

First run: welcome → create workspace → create first brand (name, logo, colours, voice basics) → connect one thing (WordPress, a social account, or an AI provider key) → guided first creation (article or try-on) → approval/publishing mode explanation. Skippable steps, resumable checklist on Home until complete. No fake sample data presented as the user's; optional clearly-labelled demo brand (PROPOSED).

## 10. Empty, loading, error states (CONFIRMED)

Every module defines all three (see [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md)). Empty states teach the next action. Loading uses layout-matched skeletons. Errors state what happened, whether work is safe (draft saved / not published / not charged), and the next step. Integration errors (expired token, missing permission, platform review pending) deep-link to the fix in Integrations.

## 11. Open UX decisions (PROPOSED)

1. Command palette scope (§7). 2. Demo brand in onboarding (§9). 3. Cost-confirmation threshold default (§5). 4. Email digest notifications (§3). 5. Editor bottom-nav hiding (§2.1). 6. Sidebar group collapsing (§2.2).
