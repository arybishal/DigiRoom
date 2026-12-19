# DigitalRoom Design System

**Version 5.0 — True Minimal White/Black** (app v0.8.0, 2026-12-19)

User screenshot feedback: indigo/dark UI looked worse. v5 is strict
minimal: **white background everywhere, black icons, black text.**
Always light — system dark mode and saved theme are ignored.

## Palette (v5)
- Background / Paper / Card: **white `#FFFFFF`** on every screen + sheet.
- Ink / icons / primary buttons: **black `#111111`** (white text on black).
- Muted text: `#6B7280` (readable). Soft fill: `#F7F7F8`.
  Icon circles: light grey `#F3F4F6` with black icon.
- Hairline border: `#E5E7EB` on cards/tiles/nav (white-on-white definition).
- Indigo `#4F46E5`: sparing only — tiny dots/links, never blocks/heroes.
- Semantic only: success `#15803D`, danger `#DC2626`, platform brand
  icon colors, logo mark (Design 2 lime tile, user choice).
- Home hero: black card, white text (only large black surface).
  Bottom nav: white pill, hairline border, black icons, active = black
  liquid bubble pill with white icon/label (spring 0.58/150, stretch
  ~1.6x + squash; Home/Workspace icon-only). Chat FAB: black.
- Tiles: strict equal-width 4-column grids (Row weight(1f) on the tile
  root), identical 112dp height (fits 2-line label), centered icon circle + centered label
  (max 2 lines, ellipsis), 10dp gaps. Same for Home favourites,
  Modules and Create categories.
- Favourite tools: heart at the top-right of every tool/module header
  (outline grey = not favourited, filled black heart on grey circle =
  favourited; no red — stays white/black minimal). One list
  (`pinnedTools`, max 8) drives the heart, Create long-press (heart badge
  on tile) and Home's "Favourite tools" section near the top, which shows
  only favourited tools (empty state: heart + "tap the heart inside a
  tool" hint). Fresh installs start with a starter set; removing all
  favourites stays empty.
- Plus Jakarta Sans, radius 20-28, full-pill buttons (black primary,
  soft-grey secondary), spring animations, 120Hz request.

## Before / after
| Token | v4.1 indigo | v5.0 minimal |
|---|---|---|
| Background | `#F7F7F8` / dark `#0E1116` | white `#FFFFFF` always |
| Primary/accent | indigo `#4F46E5` blocks | black `#111111` |
| Icon circles | indigo-soft `#EEF0FF`, indigo icon | grey `#F3F4F6`, black icon |
| Hero | indigo block | black card, white text |
| Bottom nav | black pill, indigo bubble | white pill + border, black bubble |
| Sheets/calendar | dark charcoal | white / `#F7F7F8` |
| Theme | Light/Dark/System | forced light |

---

## v4.1 changes (v0.8.0 "AI power", palette superseded by v5)
- Model Arena, Image Studio Pro (Generate/Thumbnail/Product modes),
  Voice to Content, AI usage & cost card in Workspace (above Backup),
  Automation Recipes. Same indigo system, tiles, scaffold, back stack;
  new tiles: Arena, Thumbnail, Product Photo (AI Studio), Voice (Content).

## v4.0 changes (v0.7.0)
- Full redesign above; onboarding (4 slides, first open only), delete saved
  API key, app reset, in-app logs (last in Settings), 120Hz request.
- Workspace is settings only (no duplicate tool entries).

## v3.4 changes (v0.7.0 user-requested, superseded palette)
- Back = one step back (sub-screen stack → tab → Home → exit); sheets and
  dialogs dismiss first.
- Platform icons everywhere accounts/platforms are listed: drawn colored
  circles with glyphs (Instagram gradient ◎, Facebook blue f, TikTok ♪,
  YouTube red ▶, Threads @, LinkedIn in, Pinterest P, X) — no image assets.
- Social accounts live only in Workspace settings: icon + handle + status
  pill (Setup incomplete = soft, Connected/Tested OK = lime), expandable
  per-platform credential form, Test connection + Save.
- Composer is post/schedule only: connected-account cards with icons,
  AI caption assist chips, per-platform CTA cards with platform icon header.
- AI providers add Groq / OpenRouter / OpenCode cards (same accordion).

## v3.3 changes (v0.6.0 "Plan & sell")
- Calendar tab is Calendar Pro: Month (Monday-first grid, lime selected day,
  dot counts) / Week / List views on the black sheet, prev/next/Today, and a
  "Best times to post" guidance card (labelled general guidance).
- Post Preview dialog: white Instagram/Facebook mock cards and a black
  9:16-ish TikTok mock, platform chips on top; opened from Composer and
  Calendar post rows.
- New Plan & sell tools (Bulk Schedule, Trends, Keywords, Landing Page,
  UTM + QR, Competitors, Reports, Invoices) reuse the v3.2 scaffold, tile
  catalogue and saved-snippets pattern; QR renders black-on-white in a
  rounded card. SEO screen becomes SEO Toolkit with Meta / FAQ schema /
  Internal links chips; Search Console card stays at the bottom.

## v3.2 changes (v0.5.0 "Create faster")
- Create tab is the full tool catalogue: global search field + category
  sections by platform/purpose (Social Media / Instagram / Facebook /
  WhatsApp / YouTube / TikTok / WordPress / Content / Marketing /
  Business / AI Studio / Job / PDF Tools / Manage; cross-platform tools
  live in Social Media, empty categories hidden, header shows count)
  of 4-col tile grids,
  rendered from one ToolRegistry. Lime dot = pinned to Home; long-press a
  tile to pin/unpin (max 8 favourites).
- Home Tools grid → "Favourite tools" (pinned, defaults provided) +
  "All tools" row to the catalogue. Modules grid unchanged.
- All AI generator tools share one scaffold: intro, fields, chip rows,
  lime Generate pill, result cards (Copy auto-saves / Save / Use),
  Saved section. Honest no-key card with Go to Workspace.

## v3.1 changes (v0.4.1, from user screenshot feedback)

- **Home is always black** (`#0A0A0A`) in both themes, exactly like reference
  screen 1: olive bolt circle, charcoal grid/bell circles (lime dot), lime
  avatar circle, muted-white greeting + large white user name (never a brand
  name; no brand chips on Home — brand switching lives in Workspace).
- **Readability floor:** muted text `#4A4A4A` on light, `#C4C4C4` on
  black/charcoal; body text ≥14sp, labels ≥12sp semibold, no 10–11sp text.
- **List pattern applied:** Calendar/Approvals use light header + black
  rounded sheet + charcoal cards + white text + lime status pills
  (reference screen 2).
- **AI chat popup:** floating lime chat button above the pill nav on main
  tabs; black bottom sheet, lime user bubbles, charcoal AI bubbles, starter
  chips, honest no-key state. Uses the user's provider/model/key.

## 1. Reference analysis

### Layout
- **Home (dark):** near-black canvas. Top row of circular icon buttons (bolt
  in a dark-olive circle, grid, bell with a lime dot, avatar). Small grey
  greeting, then a large medium-weight name. One oversized **lime hero card**:
  small label, huge metric, white delta pill, mini black bar chart, white
  arrow circle top-right. Below, a **2-column bento grid** of stat cards
  alternating charcoal and white, each with a small circular icon, a tiny
  delta pill, a big number and a grey label. A **floating dark pill bottom
  nav**: lime pill (icon + label) for the active tab, icon-only charcoal
  circles for the rest.
- **List (mixed):** off-white header with a large title and circular
  search/filter buttons, then a huge black sheet with a 32dp rounded top
  containing filter chips (lime = selected, charcoal = unselected) and dark
  list cards (radius ~24) with circular avatars, status pills
  (lime/white/pastel), circular contact-action buttons and a lime
  "View →" pill.
- **Detail (light):** off-white background, circular white back/more buttons,
  centred title, company row with a black circular avatar and lime status
  pill, a huge amount, a grey progress-stepper card with check circles,
  section headings, a grey contact card with circular actions, a black
  "next action" pill bar (lime icon circle + lime arrow circle), and a
  full-width lime pill CTA with a bolt icon.

### Colour
Sampled from the reference: lime accent `#E2FF41`, black `#0A0A0A`, charcoal
cards `#1E1E1E` / `#292929`, light background `#F0F0F0`, white cards, muted
grey secondary text. Lime is used sparingly — hero card, selected states,
primary CTA, status highlights — and **always with black text/icons on it**.

### Typography
A geometric sans in the Plus Jakarta Sans / Manrope family: medium (500) and
semibold (600) headings with tight letter-spacing, large numerals, small grey
secondary text, sentence case (no shouty uppercase stickers).

### Shape & surface
Radius 24–32 on cards, full pills for buttons/chips/nav, circular icon
buttons. **Borderless soft surfaces**: no thick outlines, no hard offset
shadows; separation comes from surface contrast (white on off-white, charcoal
on black).

### Motion
Quiet and functional: the bottom-nav active pill animates its width when the
tab changes; accordions expand/collapse with a size animation. No bounce, no
sticker pops.

---

## 2. Design tokens

Implemented as Compose colour tokens in `MainActivity.kt`, driven by the saved
theme mode (Light / Dark / System). Hero, bottom nav and bento charcoal/white
cards stay black/white in **both** themes, exactly like the reference.

| Token | Light | Dark | Use |
|---|---|---|---|
| `Lime` | `#E2FF41` | `#E2FF41` | Primary accent, hero, selected, CTA (black text only) |
| `TrueBlack` | `#0A0A0A` | `#0A0A0A` | Bottom nav, black pill bars, text on lime |
| `Charcoal` | `#1E1E1E` | `#1E1E1E` | Bento dark cards, dark-mode card surface |
| `CharcoalSoft` | `#292929` | `#292929` | Nav inactive circles, dark-mode soft surface |
| `OliveCircle` | `#2F361C` | `#2F361C` | Bolt/logo circle on Home |
| `Ink` | `#0A0A0A` | `#FFFFFF` | Primary text |
| `Paper` | `#F4F4F2` | `#0A0A0A` | Screen background |
| `Card` | `#FFFFFF` | `#1E1E1E` | Card / row surface |
| `Soft` | `#ECECE9` | `#292929` | Filled fields, unselected chips, icon circles |
| `Hairline` | `#E7E7E4` | `#2C2C2C` | Dividers only |
| `Muted` | `#737373` | `#A3A3A3` | Secondary text |
| `Green` | `#4D7C0F` | `#E2FF41` | Success / status text |

Material 3 `colorScheme` maps: `primary = Lime`, `onPrimary = TrueBlack`,
`background = Paper`, `surface = Card`, `surfaceVariant = Soft`,
`outline = Hairline`, `inverseSurface = TrueBlack/White` (snackbar),
standard error colours. Shapes: 12 / 16 / 24 / 28 / 32dp.

Launcher icon: lime "D" + spark on black. Window background / status bar:
`#F4F4F2`.

## 3. Typography

**Plus Jakarta Sans** (SIL OFL 1.1, license in `docs/licenses/`), bundled in
`res/font/` as static weights 400 / 500 / 600 / 700 / 800
(`plus_jakarta_sans_400.ttf` … `_800.ttf`, instantiated from the official
variable font in google/fonts `ofl/plusjakartasans`).

Material 3 type scale (all Plus Jakarta Sans):

| Style | Size / line | Weight | Tracking |
|---|---|---|---|
| displayLarge | 40 / 44 | 600 | −1.0 |
| displayMedium | 34 / 38 | 600 | −0.8 |
| headlineLarge | 28 / 32 | 600 | −0.6 |
| headlineMedium | 24 / 28 | 600 | −0.5 |
| headlineSmall | 20 / 24 | 600 | −0.4 |
| titleLarge | 18 / 22 | 600 | −0.3 |
| titleMedium | 15 / 19 | 600 | −0.2 |
| titleSmall | 13 / 16 | 500 | 0 |
| bodyLarge | 15 / 21 | 400 | 0 |
| bodyMedium | 13 / 18 | 400 | 0 |
| bodySmall | 12 / 16 | 400 | 0 |
| labelLarge | 14 / 17 | 600 | 0 |
| labelMedium | 12 / 15 | 500 | 0 |
| labelSmall | 11 / 14 | 500 | 0 |

Screen titles are 26sp semibold; the Home brand name is 32sp semibold; the
hero metric is 56sp semibold. Numerals are real counts — never invented.

## 4. Components

- **Screen** — off-white/black canvas, 20dp horizontal padding. Header: 48dp
  circular back button (white/charcoal circle) + 26sp semibold title. No
  coloured header bar, no divider.
- **CardBox** — radius 26, borderless `Card` surface, 18dp padding.
- **PillButton** — 56dp full pill. Primary: lime with black semibold text.
  Secondary/tertiary: `Soft` fill with `Ink` text. No border, no elevation.
- **Chip** — full pill; selected = lime/black text, unselected = `Soft`/`Ink`.
  Used for brand switcher, filters, platforms, modes.
- **SectionLabel** — 16sp semibold sentence-case heading, 24dp top / 12dp
  bottom spacing. No sticker, no uppercase.
- **MenuRow** — radius 24 `Card` row: 48dp circular icon container (`Soft`),
  semibold title, grey subtitle, optional lime trailing pill, chevron inside
  a 32dp soft circle.
- **Field** — filled `Soft`, radius 20, no outline at rest, 1dp `Ink` focus
  border, grey label → ink label on focus. Dropdowns share the same style.
- **CircleButton** — 48–52dp circle (`Card`, olive or black), optional lime
  notification dot.
- **StatCard (bento)** — radius 28, 136dp tall, alternating charcoal/white in
  both themes: circular icon, tiny context pill, 30sp number, grey label.
- **Dialogs / snackbar / switches / progress** — inherit the scheme: lime
  primary with black content, black snackbar with white text in light mode
  (inverted in dark), lime switch track, lime progress on hairline track.
- **Status pills** — lime pill + black 10sp semibold text for highlights
  ("needs you", "Connected"); `Soft` pill for neutral states.

## 5. Navigation

Floating dark pill bar, always black: 16dp side margins, 12dp vertical,
radius 36, 6dp inner padding. Selected tab = lime pill with icon + label;
unselected = 44dp charcoal circle, icon only. Width animates
(`animateContentSize`). Five tabs unchanged: Home, Create, Calendar, Assets,
Workspace.

## 6. Home pattern (reference screen 1 → DigitalRoom)

1. Top circles: bolt (olive circle, lime bolt → Create), bell with lime dot
   when approvals are pending (→ Approvals), brand-initial avatar in the
   brand colour (→ Brands).
2. Time-of-day greeting in grey, active brand name at 32sp.
3. Brand switcher chips (scrollable), lime = active.
4. **Lime hero card** (radius 30): "Scheduled posts" label, real scheduled
   count at 56sp, white arrow circle (→ Calendar), white pill showing the
   publishing mode, and a mini black bar chart of real counts
   (drafts / approvals / scheduled / assets / brands).
5. Next-post caption line in grey (real data, honest empty state).
6. **2×2 bento stat cards** with real counts: Drafts (charcoal), Approvals
   waiting (white), Scheduled posts (white), Assets (charcoal) — each with a
   context pill (rules on / needs you / mode / brand count) and tap targets.
7. "Needs you", "Tools" and "Modules" lists built from MenuRow.

## 7. Settings / Workspace patterns

- **AI provider accordion cards:** each provider (Google Gemini, OpenAI,
  FASHN AI, Replicate) is a collapsed radius-26 card showing the provider
  name, a Connected (lime) / Not connected (soft) status pill based on the
  *saved* key, the selected model, and a chevron in a soft circle. Tap to
  expand/collapse with a size animation; only one provider open at a time.
  Expanded content: API key field, Save key, Test API, Load models, model
  dropdown, manual model entry.
- **Auto-close flow:** Save key persists the key, shows "✓ Key saved",
  automatically loads models and opens the model dropdown; choosing a model
  collapses the accordion. FASHN (no model list) collapses on Save key.
- **Latest models only:** model lists are curated to the newest 8
  (version-sorted, stable before preview/exp), with "Showing latest 15
  models" status text.
- **App updates** sits at the very bottom of Workspace: current version,
  Check for updates pill, auto-check toggle, status text. The update repo is
  hardcoded (`arybishal/DigiRoom`); there is no repo URL field.
- There is no Backend URL setting (removed in v0.4.0); WordPress websites
  live under Settings → Website as before.

## 8. Reference → DigitalRoom mapping

| Reference (CRM) | DigitalRoom |
|---|---|
| Revenue hero card | Scheduled-posts lime hero with real bar chart |
| New Leads / Won Deals bento | Drafts / Approvals / Scheduled / Assets bento |
| Bell with lime dot | Approvals bell, dot when pending > 0 |
| Avatar | Active-brand initial circle |
| Leads filter chips | Brand switcher, platform chips, mode chips |
| Lead status pills | Approval / publishing-mode / Connected pills |
| "View →" lime pill | Primary PillButton (lime, black text) |
| Deal stepper card | CardBox + SectionLabel groupings |
| Black next-action bar | Floating black pill nav; black pill surfaces |
| Update Deal lime CTA | Full-width lime PillButton CTAs |
| Circular contact actions | CircleButton, MenuRow icon/chevron circles |

## 9. Light / dark behaviour

Light: off-white `#F4F4F2` canvas, white cards, black text. Dark: black
canvas, charcoal cards, white text. In both modes the hero card is lime, the
bottom nav is black, and bento cards alternate charcoal/white — the reference
mixes black and white surfaces on the same screen, and so does DigitalRoom.
Theme mode (Light / Dark / System) is unchanged and applies instantly.

## 10. Accessibility

- Lime is **only** paired with black text/icons (contrast ≈ 15:1). Lime is
  never used as text on white.
- Body text: black on off-white/white, white on black/charcoal (≥ 12:1).
  Muted grey is for secondary text only, never essential actions.
- Touch targets: 56dp primary buttons, 48–52dp circular buttons, 44dp nav
  circles, full-row MenuRow targets.
- Status is never colour-only: pills carry text ("Connected", "needs you"),
  the bell dot is paired with the approvals count on Home.
- Type never goes below 10sp (tiny context pills); body text is 12–15sp.

## 11. Rules for future UI work

1. No outlines thicker than a 1dp focus border; no hard shadows; no sticker
   labels, stars or sparkle decorations in chrome.
2. One lime hero/CTA moment per screen; lime elsewhere only for selected
   states and status highlights.
3. Radius: cards 24–30, fields 20, pills/circles full.
4. Every number shown must be a real count from `AppData` (sample data only
   behind the explicit, labelled sample toggles in SEO/Analytics).
5. New screens compose Screen / CardBox / PillButton / Chip / SectionLabel /
   MenuRow / Field / CircleButton before inventing new components.

## 8. v0.4.0 feature patterns

- **Content Studio:** connected-website dropdown only (never sample brands
  as websites; empty state = "No website connected yet — Add website"),
  featured-image + in-article-media tick options with 1–6 stepper, progress
  states while the complete article + images generate.
- **Social Composer:** account cards (platform initial in black circle,
  handle, "Manual share" pill), lime selected state, caption + media
  thumbnails, Post now / Schedule segmented chips, "How to connect"
  accordion guides (one open at a time, same pattern as AI providers).
- **Caption Generator:** above Hashtag Generator in Tools; platform/tone
  chips, hashtag toggle, caption cards with Copy (auto-saves) / Save,
  Saved captions list below.
