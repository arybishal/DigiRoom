# Design System — DigitalRoom (Blueprint V2)

| Field | Value |
|---|---|
| Version | 2.0 (Blueprint V2) |
| Date | 2026-12-19 |
| Status | Step 1 V2 specification — documentation only, no application code |
| Product | **DigitalRoom** — AI Digital Marketing Operating System (name confirmed by user 2026-12-19; configurable branding, see [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md)) |
| Visual reference | `../mockup/index.html` (V1 mockup v2, modern minimalist) — tokens carried over unchanged |
| Related docs | [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) · [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) · [PRODUCT_BLUEPRINT_V2.md](PRODUCT_BLUEPRINT_V2.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [DECISION_LOG.md](DECISION_LOG.md) |

> **Decision labelling.** **CONFIRMED** = agreed product/design decision or carried over from the approved V1 design direction. **PROPOSED** = recommendation awaiting approval at the Step 1 V2 gate; nothing PROPOSED is locked until recorded in [DECISION_LOG.md](DECISION_LOG.md).

---

## 1. Design principles

1. **Premium professional SaaS, not a generic AI dashboard (CONFIRMED).** DigitalRoom is a marketing operating system used daily by marketers, freelancers, business owners and agencies. It must feel like a calm, expensive tool: monochrome chrome, hairline structure, generous whitespace, typography-led hierarchy. No purple/blue gradients, no glow, no glassmorphism, no coloured stat-card grids, no emoji as icons.
2. **Content is the colour (CONFIRMED).** Photography, creatives, brand assets and charts carry all colour. UI chrome stays black/white/grey so a client's brand colours never fight the interface — critical now that multiple brands live in one workspace.
3. **One typeface does the work (CONFIRMED).** Inter for all UI; Instrument Serif italic only as a single-word editorial accent in headlines/wordmark. Never in body, buttons, tables or data.
4. **Honest capability UI (CONFIRMED).** Unsupported platform/provider actions are hidden or disabled *with the reason shown* — never presented as working. Verified, estimated and unavailable metrics are visually distinct (§8). Publishing mode (manual / approval / automatic) is always visible before anything is sent.
5. **Brand-aware, role-aware (CONFIRMED).** The active brand and the user's role are always visible and change what is shown; switching brand never silently mixes assets, rules or accounts.
6. **Mobile-first, web-consistent (CONFIRMED).** Android (Kotlin + Jetpack Compose) first; Next.js web reuses the same tokens and component behaviour with desktop density (§10).
7. **Approval is a first-class surface (CONFIRMED).** Pending approvals are prominent on Home/dashboard and in navigation badges — nothing publishes by surprise.

## 2. Colour tokens (CONFIRMED — carried over from V1 mockup v2)

| Token | Hex | Role |
|---|---|---|
| `color.black` | `#0A0A0A` | Primary action fill, selected state, active nav, switch-on, splash |
| `color.ink` | `#171717` | Primary text, icon strokes |
| `color.grey` | `#737373` | Secondary text (≥12sp only) |
| `color.faint` | `#A3A3A3` | Tertiary/placeholder/inactive — never sole carrier of essential info |
| `color.line` | `#E9E9E7` | Hairline dividers and borders |
| `color.background` | `#F6F6F4` | Page background behind white surfaces (web; Android sheets) |
| `color.surface` | `#FFFFFF` | Screens, cards, fields, dialogs, sidebar |
| `color.soft` | `#F2F2F0` | Soft fills: search, skeletons, notice blocks, table header, calendar off-days |
| `color.live` | `#1A9E54` | Functional status dot only (connected/live), always paired with text |

Rules:

- **CONFIRMED:** No other hues in chrome. No yellowish/cream/stone tones, no brand-colour accent in UI chrome. Brand colours appear only inside brand content (logo, swatches in Brand Manager, creative previews) — never recoluring navigation or buttons.
- **PROPOSED:** Functional red `#B3261E` reserved for destructive confirmations, field errors, and failed-publishing status text/border. Muted brick, does not disturb the monochrome system. Warnings use `color.soft` notice blocks with ink heading — no amber fills.
- **PROPOSED:** Chart series palette (§8) — monochrome ramp plus the live green and error red only where semantics demand; categorical series use grey ramp + pattern/labels, not rainbow hues.
- **CONFIRMED:** Status is never conveyed by colour alone; every status has a text label and, where space allows, an icon.

### 2.1 Contrast (CONFIRMED requirement)

- `ink` on white ≈ 17.9:1 (AAA); `grey` on white ≈ 4.7:1 (AA, ≥12sp); `faint` on white ≈ 2.5:1 — decorative/placeholder/inactive only, essential info duplicated in text/TalkBack.
- White on `black` ≈ 19.8:1. Data-viz labels use `ink`/`grey`, never `faint`.

### 2.2 Dark mode (PROPOSED — deferred)

True monochrome inversion: background `#0A0A0A`, surface `#171717`, soft `#232323`, line `#2A2A28`, text `#F5F5F3`/`#A3A3A3`, primary action white fill/black label. Follow system + manual override. Proposed for Step 5; not Step 2 scope unless approved. Photography, brand assets and chart data colours are unchanged; scrims and compare slider need dedicated QA.

## 3. Typography (CONFIRMED)

| Role | Family | Weights | Notes |
|---|---|---|---|
| All UI | **Inter** | 400/500/600/700 | Tabular numbers for metrics, costs, dates, tables |
| Editorial accent | **Instrument Serif** italic | 400 | Single word in a headline/wordmark only |

Android: Inter via downloadable fonts with Roboto fallback (layouts must tolerate Roboto metrics); Instrument Serif italic bundled. Web: self-hosted/Google Inter variable + Instrument Serif italic, `font-display: swap`. Tracking: body −0.011em, display −0.03…−0.035em, micro-labels +0.14em uppercase.

### 3.1 Type scale

| Style | Size/line-height | Weight | Use |
|---|---|---|---|
| `display.splash` | 40/42 | 600 | Onboarding headline |
| `title.screen` | 27/30 | 600 | Android screen titles |
| `title.page` (web) | 28/34 | 600 | Web page H1 |
| `title.section` | 15/20 | 600 | Section heads |
| `wordmark` | 15/18 | 700 | "Digital*Room*" (serif-italic "Room") |
| `body` | 14.5–15/22 | 400 | Reading text; buttons 600 |
| `body.small` | 12.5–13.5/19 | 400 | Helper text, metadata |
| `editor.body` | 16/26 | 400 | Content editor prose (PROPOSED size; comfortable long-form) |
| `label.name` | 14/18 | 600 | Item names |
| `label.desc` | 12/16 | 400 | Item metadata |
| `label.micro` | 10.5/14 | 600, +0.14em uppercase | Group/step labels |
| `label.nav` | 10/13 | 500/600 active | Bottom-nav labels |
| `data.metric` | 21/24 | 600, tabular | KPI numbers (plain, hairline-separated — no stat cards) |
| `data.table` | 13/18 | 400/600 header | Tables; numeric columns right-aligned, tabular |

## 4. Spacing, radius, elevation, icons (CONFIRMED unless noted)

- **Spacing:** 4pt scale — 4/8/12/16/20/24/32/40/56. Screen padding 20–22 (Android), 24–32 (web content). Section gaps 24–32. Dense web tables may use 8/12 row padding (PROPOSED density token `density.compact` for web only).
- **Radius:** cards/images 20–24; fields 16; chips/buttons pill (999); dialogs/sheets 24 top; calendar cells 12; table container 16.
- **Elevation:** flat. Hairline borders instead of shadows; one soft shadow permitted for floating elements (menus, dialogs, drag ghost): `0 24px 50px rgba(20,22,26,.13)` web equivalent.
- **Icons:** line icons, 1.7 stroke, round caps/joins, 20dp nav / 16–18dp inline. PROPOSED set: Lucide (ISC licence) on web + matching vector drawables on Android; platform brand icons (Instagram, WordPress, etc.) use official glyphs in monochrome ink — never recoloured gradients.
- **Imagery:** real user/brand/generated media only; placeholders are `color.soft` blocks with a text label ("Model photo", "Creative") — no stock-photo faking, no fake AI results in design artifacts.

## 5. Core components

### 5.1 Buttons & actions
Primary = black pill, white 600 label. Secondary = white pill, hairline border, ink label. Soft = `color.soft` fill. Destructive = PROPOSED red text/border, filled red only in confirmation dialog. One primary action per screen region. Disabled = soft fill + faint label + reason available (tooltip/helper text) when capability-related.

### 5.2 Chips, switches, fields
Chips: pill, hairline; selected = black fill. Switch: 40×23, black when on. Fields: 16 radius, hairline, label above (micro or small), helper/error below. Secure fields (API keys, app passwords): masked, no reveal-after-save, paste allowed, `FLAG_SECURE` on Android add-key screens (PROPOSED), never pre-filled from storage.

### 5.3 Cards, lists, tables
Cards are white, hairline border, 20 radius, no shadow. Lists are hairline-divided rows (no boxed rows). Tables (web + Android expanded): soft header row, hairline row dividers, sticky header, right-aligned numerics, row actions in overflow menu, empty/loading skeleton rows. Kanban/queue columns (approval queue, publishing queue): soft column background, white item cards, drag ghost with the one permitted shadow; status column headers carry counts.

### 5.4 Navigation components
Android bottom nav: 5 items (Home, Create, Calendar, Assets, Workspace), line icon + 10sp label, active ink/600, inactive faint, badge count pill (black) for pending approvals. Web sidebar: 240px, white, hairline right border, grouped items (§UI_UX), active item soft fill + ink/600, brand switcher at top, workspace/user menu at bottom. Brand switcher: avatar/logo + brand name + chevron; switching shows a brief brand-context confirmation (name + colour swatch of the *brand*, inside the switcher only).

### 5.5 Editor components (Content Studio)
Rich-text editor: minimal toolbar (headings, bold/italic, lists, quote, link, image insert, divider) as icon buttons with tooltips; word count + reading time + SEO score summary in a quiet footer bar; autosave state text ("Saved · 12:04" / "Saving…" / "Offline — will sync"); version history as a side sheet with diff summary; AI actions in a labelled "AI" menu (rewrite, expand, summarise, translate, repurpose) showing provider + estimated cost before running; inline image blocks with alt-text/caption fields and position controls; comments as margin threads (web) / bottom sheet (Android).

### 5.6 Calendar components
Month grid: hairline cell borders, today = black date pill, off-month = soft fill, event chips = soft fill with platform glyph + time + title truncated; status shown by chip label prefix (Draft/Scheduled/Pending approval/Published/Failed) not colour alone. Week view: time gutter, event blocks; drag-and-drop reschedule with ghost + drop highlight; rescheduling a published item is disabled with reason. Day view: agenda list. Timezone label always visible ("Asia/Dubai · UTC+4"); times stored UTC, displayed local.

### 5.7 Publishing components
Composer: platform selector chips with account avatar; per-platform preview card (honest approximation, labelled "Preview"); character/media counters per platform; capability notices inline (e.g. "Carousel not supported on this account type", "Link posts on X cost more — estimated $0.20/post" cost warning, TikTok consent/privacy selection requirements). Publishing mode selector is a segmented control — Manual / Approval / Automatic — with a one-line consequence description under each; Automatic requires an explicit confirmation dialog naming platforms, brand and guardrails. Queue items show attempt history, external post ID/link once confirmed, retry action on failure with error reason in plain language.

### 5.8 Dialogs, sheets, snackbars, empty/loading/error
Dialogs: 24 radius, title 17/600, body small grey, actions right-aligned (web) / stacked full-width pills (Android destructive). Sheets for pickers (model, product, asset, brand, provider). Snackbars: black pill, white text, one action max. Empty states: centred line icon, one-line title, one-line explanation, single primary action — never illustration-heavy. Loading: skeletons in soft fill matching layout; generation progress uses the V1 ring + stage list with honest stage labels (no fake percentages — percentage only when provider reports progress, otherwise indeterminate stage state). Errors: plain-language message + what to do next + retry where safe; provider errors never show raw keys/tokens.

## 6. Module-specific component notes

- **Dashboard:** KPI row = plain tabular numbers separated by hairlines (no stat cards); activity feed = hairline list; pending approvals = prominent section with count and Review action; integration health = list with live dot + label.
- **Writing Rules:** rule list with scope badge (Global/Workspace/Brand/Article/SEO/Social/Platform/Language/Campaign), priority number, active switch; conflict state = soft notice block naming the conflicting rules; "Test rules" preview pane showing compiled instruction summary in user language (never internal system prompt/secrets).
- **Image/Fashion Studio:** V1 patterns retained — model+garment pickers, provider/model selector with lifecycle labels (Stable/Preview/Experimental), before/after compare slider, result actions (save/export/regenerate).
- **WordPress editor:** site selector, status segmented control (Draft/Schedule/Publish), featured-image slot, SEO metadata fields with "provided by plugin — may not sync" honesty note where applicable, preview in device frame.
- **Automation builder:** vertical step list on Android (trigger → conditions → actions → approval → publish) with connector hairlines; canvas graph on web (PROPOSED) with same step cards; execution log list with per-step status.
- **Analytics:** §8 data-viz rules; date-range picker; metric cards are hairline-separated numbers, not coloured cards; PDF export button with generation state.

## 7. Motion (CONFIRMED direction)

Subtle and functional: 150–250ms ease-out for sheets/dialogs/nav; skeleton shimmer slow and low-contrast; drag ghost slight scale; no decorative animation, no confetti. Reduced-motion setting disables non-essential motion. Generation progress animates only real state changes.

## 8. Data visualisation rules

- **Verified vs estimated vs unavailable (CONFIRMED):** verified metrics = solid ink line/bars with value labels; estimated = dashed line / hatched or soft-grey bars with "Estimated" tag; unavailable = explicit "Not available from {platform}" empty state — never a zero line implying no activity.
- Series colours: ink, grey ramp (`#404040/#737373/#A3A3A3/#D4D4D0`), live green only for positive/live semantics, PROPOSED red only for failures/negative deltas. Direct labels preferred over legends; legends when >2 series.
- Axes: hairline gridlines, grey 11–12sp labels, tabular numbers, units in axis title. Tooltips show exact value + date + verified/estimated tag.
- Accessibility: charts have text summary + data-table alternative; never colour-only encoding (dash/pattern/label differences included).

## 9. Accessibility (CONFIRMED requirement)

Touch targets ≥48dp; contrast per §2.1; TalkBack/VoiceOver labels on all icon buttons, chips, switches, calendar events, chart summaries; dynamic type/font scaling without truncation of essential actions; focus order follows visual order; keyboard navigation + visible focus ring (2px ink offset) on web; drag-and-drop always has a non-drag alternative (tap → "Reschedule" picker); compare slider has toggle alternative (Before/After buttons); status never colour-only.

## 10. Shared Android/web tokens (CONFIRMED)

Single token source (PROPOSED implementation: JSON token file generating Compose theme + CSS custom properties). Names/values identical across platforms; density and layout differ, identity does not. Material 3 colour roles map to tokens (`primary=#0A0A0A`, `surface=#FFFFFF`, `background=#F6F6F4`, `onSurface=#171717`, `outline=#E9E9E7`, `surfaceVariant=#F2F2F0`); no Material default purple anywhere. Branding (app name, wordmark, logo) comes from branding configuration, not hardcoded strings, per [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md).

## 11. Open design decisions (PROPOSED, need approval)

1. Error/destructive red `#B3261E` (§2).
2. Dark mode in Step 5 (§2.2).
3. Lucide icon set (§4).
4. Web compact density for tables (§4).
5. Automation canvas graph on web vs step list everywhere (§6).
6. Command palette on web (see [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md)).
7. Editor body size 16/26 (§3.1).
