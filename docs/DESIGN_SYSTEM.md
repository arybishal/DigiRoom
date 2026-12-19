# Design System — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 specification (documentation only — no application code) |
| Visual reference | `../mockup/index.html` (mockup v2, modern minimalist) |
| Related docs | [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) · [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) · [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) · [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) · [USER_FLOWS.md](USER_FLOWS.md) · [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) · [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md) · [DECISION_LOG.md](DECISION_LOG.md) |

> **Decision labelling.** Every rule in this document is either **CONFIRMED** (agreed product/design decision, or directly visible in mockup v2 which the user approved as the direction) or **PROPOSED** (design-system recommendation awaiting approval at the Step 1 gate). Nothing PROPOSED may be treated as locked until it is recorded in [DECISION_LOG.md](DECISION_LOG.md).

---

## 1. Design principles (CONFIRMED)

1. **The photograph is the interface.** This is a fashion-photography tool. Chrome (bars, cards, buttons) stays monochrome and quiet so model/garment/result photography carries all colour. No brand colour competes with a garment.
2. **Modern, minimalist, monochrome.** Black on white, soft grey fills, hairline dividers, generous whitespace. The v1 direction (serif-led, green accent, yellowish/stone tones) was rejected by the user on 2026-12-19 and must not return.
3. **No generic AI-dashboard look.** No purple/blue gradients, no glow, no glassmorphism, no decorative gradient meshes, no emoji as icons, no stat-card grids with coloured icons. Statistics, where shown, are plain numbers separated by hairlines (mockup v2, Home).
4. **One typeface does the work.** Inter for all UI; Instrument Serif italic only as a single-word editorial accent (see §3.3). Typography — size, weight, tracking, whitespace — creates hierarchy, not colour or boxes.
5. **Honest states.** No fake AI results, no placeholder presented as functionality, no invented provider capability in UI copy. Image areas in mockups/wireframes are labelled placeholders.
6. **Mobile-first, web-consistent.** Android (Kotlin + Jetpack Compose) is first; the future Next.js + TypeScript web app reuses the same tokens, type pairing and component behaviour (§10).

---

## 2. Colour tokens

### 2.1 Palette (CONFIRMED — taken exactly from mockup v2)

| Token | Hex | Role | Usage |
|---|---|---|---|
| `color.black` | `#0A0A0A` | Primary action / selected | Primary buttons, selected chips, active nav icon+label, switch-on track, progress ring arc, splash background, avatar fill |
| `color.ink` | `#171717` | Primary text | Headings, body text, icon strokes on light surfaces |
| `color.grey` | `#737373` | Secondary text | Descriptions, captions, inactive-but-readable labels, helper text |
| `color.faint` | `#A3A3A3` | Tertiary / placeholder | Micro-labels, placeholders, inactive nav items, chevrons, disabled text (see contrast rule §2.3) |
| `color.line` | `#E9E9E7` | Hairline divider / border | List dividers, card borders, field borders, nav top border, stat separators |
| `color.background` | `#F6F6F4` | App/page background | Behind phone surface on web/mockup; Android scaffold background behind content sheets (PROPOSED for Android, see §2.4) |
| `color.surface` | `#FFFFFF` | Surface | Screen background, cards, fields, bottom nav, dialogs, sheets |
| `color.soft` | `#F2F2F0` | Soft fill | Image placeholders, search field fill, soft buttons, provider badge fill, skeleton base |
| `color.live` | `#1A9E54` | Functional status only | The single permitted colour: 7dp "connected/live" dot next to a provider name. Never for text, buttons, charts or decoration |

Rules:

- **CONFIRMED:** No other hues. In particular no yellowish/cream/stone tones, no green brand accent (v1 rejected), no gradient-as-decoration. The only gradients permitted are (a) inside photographic content itself, and (b) a neutral scrim over a photo where text must sit on the image (e.g. BEFORE/AFTER tags use `rgba(10,10,10,0.66)` pill, mockup v2 Result).
- **CONFIRMED:** `color.live` green appears only as a small dot paired with a text label ("Connected"); status is never conveyed by colour alone (accessibility, §9).
- **PROPOSED:** Error/destructive colour. Mockup v2 contains no error state, so no red is confirmed. Proposal: use ink text + explicit wording for inline errors, and reserve a single functional red `#B3261E` only for destructive confirmation buttons and field error borders/text. Rationale: destructive actions must be distinguishable; a muted brick red does not disturb the monochrome system. Alternative considered: pure monochrome errors (rejected — too easy to miss for irreversible actions such as deleting a model or removing an API key). Needs Step 1 approval.
- **PROPOSED:** Warning colour — none. Warnings are presented as soft-fill (`color.soft`) notice blocks with ink heading + grey body and an icon, not amber/yellow fills (yellowish tones are explicitly rejected).

### 2.2 Semantic mapping (PROPOSED naming, values CONFIRMED)

```
surface.primary      = #FFFFFF
surface.background   = #F6F6F4
surface.soft         = #F2F2F0
text.primary         = #171717
text.secondary       = #737373
text.tertiary        = #A3A3A3   (non-essential text only, §2.3)
text.onBlack         = #FFFFFF
border.hairline      = #E9E9E7
action.primary       = #0A0A0A  (fill), label #FFFFFF
action.selected      = #0A0A0A
status.live          = #1A9E54  (dot only)
status.error         = #B3261E  (PROPOSED, §2.1)
scrim.photoTag       = rgba(10,10,10,0.66)
```

Android: map to Material 3 `ColorScheme` roles (`primary=#0A0A0A`, `onPrimary=#FFFFFF`, `surface=#FFFFFF`, `background=#F6F6F4`, `onSurface=#171717`, `onSurfaceVariant=#737373`, `outline=#E9E9E7`, `surfaceVariant=#F2F2F0`) so Compose components inherit the palette; do not use Material default purple anywhere. Web: CSS custom properties with the same names/values.

### 2.3 Contrast (CONFIRMED requirement)

- `ink #171717` on white ≈ 17.9:1 — all primary text. ✅ WCAG AAA.
- `grey #737373` on white ≈ 4.7:1 — secondary text ≥12sp. ✅ WCAG AA for normal text. Do not set grey text below 12sp.
- `faint #A3A3A3` on white ≈ 2.5:1 — **fails** AA for text. Permitted only for: micro-labels that duplicate adjacent information, placeholder text, inactive nav labels paired with icons, chevrons/decoration, and disabled states. Never the sole carrier of essential information. Where a faint label is essential (e.g. step numbers "01 · Model"), the same information must be available via TalkBack text and surrounding context.
- White on `black #0A0A0A` ≈ 19.8:1 ✅. Grey `#A3A3A3` on black (splash body copy) ≈ 7.9:1 ✅ AA.
- `live #1A9E54` dot is decorative-adjacent; always paired with text.

### 2.4 Background usage

- **CONFIRMED (mockup):** screens are white surfaces; `#F6F6F4` is the page behind them.
- **PROPOSED (Android):** main tab screens use white surface full-bleed (as in mockup); `#F6F6F4` reserved for modal sheets' backdrop area, onboarding-adjacent screens, and web page background. Decide at Step 2 visual QA; either way no other background tint is introduced.

### 2.5 Dark mode (PROPOSED — not confirmed)

Mockup v2 is light-only except the black splash. Proposal for Step 4/5, **not** Step 2 scope unless approved:

- True monochrome inversion: background `#0A0A0A`, surface `#171717`, soft `#232323`, line `#2A2A28`, ink→`#F5F5F3`, grey→`#A3A3A3`, faint→`#737373`, primary action becomes white fill with black label, live dot unchanged.
- Photography unchanged; image placeholders use soft dark fill.
- Follow system setting with manual override in Settings.
- Rationale: the palette inverts cleanly because it is already monochrome; cost is mainly QA of photo-adjacent scrims and the compare slider. Risk: doubling visual QA in Step 2 — hence deferred.

---

## 3. Typography

### 3.1 Families (CONFIRMED)

| Role | Family | Weights | Notes |
|---|---|---|---|
| All UI text | **Inter** | 400 Regular, 500 Medium, 600 SemiBold, 700 Bold (wordmark/avatar only) | Optical sizing on web (`opsz` axis); tabular numbers for stats/costs/percentages |
| Editorial accent | **Instrument Serif**, italic only | 400 | Single word (occasionally a short phrase on splash) inside an Inter headline; never body text, never buttons, never labels |

- **Android mapping (CONFIRMED direction):** Inter via downloadable fonts (Google Fonts provider) with bundled fallback; if download fails/offline first run, fall back to Roboto (system sans) — layouts must tolerate Roboto metrics (slightly wider). Instrument Serif italic bundled as a font resource (small, single weight/style) because it is brand-critical on splash/headlines; fallback = serif italic system font. Font licences: Inter and Instrument Serif are both SIL Open Font License — record in [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md).
- **Web mapping (CONFIRMED direction):** self-hosted or Google Fonts Inter variable + Instrument Serif italic, `font-display: swap`, same fallback stack (`-apple-system, "Segoe UI", Roboto, sans-serif`).
- Letter-spacing: body `-0.011em`; display/headlines `-0.03em` to `-0.035em`; micro-labels `+0.14em` uppercase. In Compose, express as `letterSpacing` in `em` units per style below.

### 3.2 Type scale (CONFIRMED sizes from mockup v2; sp = dp-equivalent on Android)

| Style | Size / line-height | Weight | Tracking | Used for |
|---|---|---|---|---|
| `display.splash` | 40 / 42 (1.06) | 600 | −0.035em | Splash headline (may contain serif-italic accent phrase) |
| `display.page` | 52 / 53 | 600 | −0.035em | Web/marketing page H1 only (mockup header) |
| `title.screen` | 27 / 30 (1.12) | 600 | −0.03em | Screen titles: "Models", "Try-On", "Providers" |
| `title.section` | 15 / 20 | 600 | −0.02em | Section heads: "Recent" |
| `wordmark` | 15 / 18 | 700 | −0.02em | "Try-On *Studio*" header/splash mark |
| `body` | 14.5–15 / 22 | 400 | −0.011em | Primary reading text, button labels (600) |
| `body.small` | 12.5–13.5 / 19 | 400 | −0.011em | Helper text, field values, list descriptions |
| `label.name` | 14 / 18 | 600 | −0.015em | Item names (model/product/provider) |
| `label.desc` | 12 / 16 | 400 | 0 | Item metadata ("Full-body · 4 references") |
| `label.micro` | 10.5 / 14 | 600 | +0.14em, UPPERCASE | Step labels "01 · MODEL", group labels |
| `label.nav` | 10 / 13 | 500 (600 active) | 0 | Bottom-nav labels |
| `label.chip` | 12.5 / 16 | 500 | 0 | Filter chips |
| `number.stat` | 21 / 24 | 600 | −0.03em, tabular | Home statistics |
| `number.progress` | 36 / 40 | 600 | −0.04em, tabular | Generation percentage |
| `tag.photo` | 9.5 / 12 | 700 | +0.12em, UPPERCASE | BEFORE / AFTER tags on photos |

Rules:

- **CONFIRMED:** Serif italic accent = one word per headline maximum (splash may accent the final short phrase, as in mockup: "*One photograph.*"). It never appears in lists, forms, errors or navigation.
- **CONFIRMED:** No italic Inter, no underlined text except inline links in legal/privacy copy.
- **PROPOSED:** Minimum text size 10sp (nav/tag) and only where paired with icon/context; essential reading text ≥12sp. Dynamic type: all styles scale with system font size up to at least 1.3× without clipping (test at 1.0/1.15/1.3; see [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §8).

### 3.3 Voice in UI copy (PROPOSED, consistent with mockup)

Short, plain, confident. Sentence case everywhere except micro-labels/photo tags. Buttons are verbs ("Generate", "Add model", "Test connection"). Errors say what happened + what to do, never blame the user, never expose provider raw errors/API keys. Costs are stated before generation. No exclamation marks, no "AI magic" language.

---

## 4. Spacing, layout, radius, elevation

### 4.1 Spacing — 4pt scale (CONFIRMED direction)

Tokens: `space.1=4, 2=8, 3=12, 4=16, 5=20, 6=24, 8=32, 10=40, 12=48, 16=64` (dp).

Observed in mockup v2 and therefore standard:

- Screen horizontal padding: **22dp** (compact width). Vertical rhythm between blocks: **18dp**.
- Card/field internal padding: 14–16dp horizontal, 14dp vertical.
- Grid gaps: 12dp (2-column), 7–8dp (3-column gallery).
- Section head → content: 10–12dp. Label → field: 9dp.
- Bottom nav: 11dp top padding, 20dp bottom (plus system inset on Android — use safe-area insets, never hardcode over gesture bar).

### 4.2 Radius (CONFIRMED)

| Element | Radius |
|---|---|
| Image cards / placeholders | 20dp |
| Result compare container | 22dp |
| Large cards / sheets (top corners) | 24dp |
| Fields (select/input rows) | 16dp |
| Gallery thumbnails (3-col) | 14dp |
| Buttons, chips, search | Full pill (999dp) |
| Avatar, provider badge, icon buttons | Circle |
| Add-tile (dashed) | 20dp, 1.5dp dashed `#D9D9D5` border |

No sharp-cornered cards; no radius above 24dp except pills/circles and the device frame itself.

### 4.3 Elevation (CONFIRMED)

Flat. Separation is by hairline (`color.line`) and soft fill, not shadow. Exceptions (PROPOSED, minimal): compare-slider knob and floating action elements may use a soft neutral shadow (`0 4px 14px rgba(0,0,0,0.22)` web / 4dp elevation Android); dialogs/sheets use platform scrim. No coloured shadows, no glow.

### 4.4 Image aspect ratios (PROPOSED standardisation of mockup)

- Model/product grid card: 4:5 portrait preferred (mockup ≈ 118×178dp); detail hero 3:4.
- Try-On selection tiles: 3:4.
- Result: provider output ratio (user-selected, e.g. 3:4); compare view letterboxes on soft fill, never crops the result silently.
- Gallery: uniform 3:4 thumbs, centre-crop for grid only; full image uncropped in detail.
- Always show a soft-fill placeholder with label/icon while loading; never a broken-image glyph.

---

## 5. Iconography (CONFIRMED)

- **Style:** line icons, **1.7dp stroke** (1.8 for small circle-button icons), round caps/joins, 24dp grid, drawn in `color.ink` (active) / `color.faint` (inactive nav). No filled icons except: check mark inside filled black step circle, live dot, avatar initial.
- **Set (PROPOSED implementation):** a single consistent open set (e.g. Lucide, ISC licence) mapped to Compose vector drawables / web SVG; do not mix icon families. Record licence in [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md). Custom icons only where the set lacks a fashion concept (garment, hanger) — drawn to the same stroke spec.
- **Sizes:** nav 20dp, list/field 18–20dp, circle-button 16dp inside 34dp circle (touch target expanded to 48dp, §9), inline-with-text 15dp.
- **CONFIRMED:** No emoji as UI icons. The `＋` glyph in buttons is set in Inter (light weight feel) or replaced by the plus line icon at Step 2 for consistency (PROPOSED).

---

## 6. Components

Each component: anatomy, states, and rules. Behaviour/flows are in [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md); per-screen usage in [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md).

### 6.1 Buttons (CONFIRMED variants)

| Variant | Fill | Label | Use |
|---|---|---|---|
| Primary | `black` pill | White 14.5/600 | One per screen: Generate, Get started (on black splash this inverts to white fill/black label), Save, Add provider |
| Secondary (line) | White, 1dp `line` border | Ink 14.5/600 | Regenerate, Test connection |
| Soft | `soft` fill | Ink 14.5/600 | Cancel generation, low-emphasis actions |
| Text | None | Grey→ink 13.5/500 | "I already have an account", "See all" |
| Destructive | PROPOSED: white, error-red label/border; filled red only in confirmation dialog | — | Delete model/product/result, remove API key, delete account |

- Height ≥ 48dp (mockup padding 15dp vertical ≈ 50dp). Full-width in form flows; paired buttons share width equally with 12dp gap.
- States: pressed = 92% opacity/scale 0.99 (PROPOSED subtle); disabled = soft fill + faint label, no border change, and the reason must be discoverable (helper text or tap → snackbar explaining, e.g. "Select a model and a garment first"); loading = label replaced by small spinner + verb-ing label ("Generating…"), width locked to prevent layout jump.
- Never two primary buttons competing on one screen. Generate is disabled until model + product + provider/model are valid (see [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) Try-On).

### 6.2 Chips (CONFIRMED)

Pill, 1dp `line` border, white fill, grey 12.5/500 label; selected = black fill, white label, black border. Used for filters (All/Female/Male…), result metadata (selected-style only for the key fact, e.g. "Identity preserved"), provider quick-status on Home (with live dot). Touch target ≥ 40dp height with 48dp effective hit area via padding (PROPOSED implementation detail). Single-select filter groups behave as radio; announce selected state to TalkBack.

### 6.3 Fields & selectors (CONFIRMED)

- **Selector row:** white, 1dp `line`, 16dp radius, 14/16dp padding; left = value (600 ink) or key (grey), right = key/chevron (grey). Examples: Provider row ("FASHN AI" / "Try-On model ⌄"), Quality/Ratio pair.
- **Text input:** same container; label above in `label.micro` where the field needs naming (step labels in Try-On); placeholder in faint; entered text ink. Optional instruction field is single-line expanding to multiline (PROPOSED max 3 lines visible, character guidance in helper text, no hard visible counter unless provider limit applies — see [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md)).
- **Search:** soft fill, full pill, magnifier line icon 15dp, faint placeholder ("Search models").
- **API key input (PROPOSED, security-critical):** password-type field, paste allowed, show/hide eye toggle, never pre-filled, cleared after save, masked display afterwards only as `••••8f2a` (last 4). See [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
- Error state: PROPOSED red border + 12sp error text below field with icon; error text is specific ("That key was rejected by FASHN AI. Check the key and try again.").

### 6.4 Cards & tiles (CONFIRMED)

- **Image tile:** 20dp radius image/placeholder, name (14/600) 10dp below, metadata (12 grey) below name. No border, no shadow, no overlay text on the image except photo tags.
- **Add tile:** dashed border, centred `＋` + label ("Add model"), same size as sibling tiles.
- **Notice block (PROPOSED formalisation):** soft fill, 16–20dp radius, 14dp padding, ink heading optional + grey body 12.5sp. For wearable-vs-object guidance, privacy notes, deletion warnings. No coloured left bars, no amber fills.
- **Stat row (CONFIRMED):** three plain numbers with hairline top/bottom and vertical separators; number 21/600 tabular, label 11 grey. Never coloured stat cards.

### 6.5 Lists (CONFIRMED)

Hairline-separated rows (top border on group, bottom border per row), 15dp vertical padding, optional 38dp circle badge/avatar left (soft fill, 13/700 initial), name + description stack, trailing switch or chevron (`›` faint). Whole row is the touch target (≥56dp). Used for providers, settings, usage.

### 6.6 Switches (CONFIRMED)

40×23dp track (effective target 48dp), off = `#E2E2DF` track/white thumb, on = black track/white thumb. Label + description to the left; switch state announced ("FASHN AI, on, switch"). Toggling a provider off never deletes its key; removing a key is a separate destructive action (see [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) Provider Manager).

### 6.7 Progress ring & steps (CONFIRMED)

- Ring: 158dp diameter, 12dp stroke, track `#ECECEA`, arc black, centred percentage 36/600 tabular + stage label 11.5 grey ("Fitting garment").
- **Honesty rule (CONFIRMED):** percentage/stage must reflect real job state from the backend/provider. If a provider gives no progress fraction, show indeterminate ring (rotating arc) + stage text — never fabricate a percentage. Mockup's 68% is illustrative only.
- Step list: 21dp circles — done = black fill/white check, current = black outline/number + 600 label, upcoming = line outline/faint number + faint label. Steps: Images validated → Accepted by provider → Generating → Quality check & save (wording adapts per task type).

### 6.8 Before/after compare slider (CONFIRMED)

22dp radius container; BEFORE tag top-left, AFTER top-right (photo-tag pill, §2.1); 1.5dp white divider with 36dp white circular knob (⇔ glyph/icon, soft shadow). Drag anywhere on image; knob position = clip boundary. Accessibility: adjustable via TalkBack increment/decrement actions and a "Show original / Show result" toggle alternative (PROPOSED) for users who cannot drag. Default position 54% in mockup; PROPOSED default 50%.

### 6.9 Bottom navigation (CONFIRMED)

Five tabs, fixed order: **Home, Models, Try-On, Gallery, Settings**. White 92% opacity (blur PROPOSED on Android where performant; solid white fallback), hairline top border, 20dp line icons, 10sp labels; active = black icon + 600 label, inactive = faint. No badges except PROPOSED generation-complete dot on Gallery (black dot, with TalkBack announcement). Try-On is centre tab but **not** a raised FAB — equal weight, minimalist. Products are reached from Home/Try-On/Models-adjacent entry points, not a sixth tab (CONFIRMED by mockup; entry-point design in [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §3).

### 6.10 Dialogs, sheets, snackbars (PROPOSED — absent from mockup)

- **Bottom sheet** (24dp top radius, drag handle, white): model/product pickers, provider/model selectors, add-photo source (Camera/Gallery), export options. One primary action per sheet.
- **Confirmation dialog:** centred, 24dp radius, title 17/600, body 14 grey, stacked pill buttons (destructive filled red PROPOSED / cancel line). Required for: delete model/product/result/project, remove provider key, cancel running generation (if provider charges on cancel — wording depends on provider, see [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md)), delete account.
- **Snackbar:** black pill/bar, white 13.5 text, optional action ("Undo", "View"), auto-dismiss 4s (10s with action), never for errors that need a decision — those are inline/dialog.
- **Inline banner:** soft-fill notice block (§6.4) at top of content for offline mode, provider outage, storage warnings.

### 6.11 Empty, loading, error states (PROPOSED patterns, required on every list screen)

- **Empty:** centred line icon (40dp, faint), title 17/600 ("No models yet"), one-line grey explanation, primary pill button ("Add your first model"). No illustrations with colour; no stock imagery.
- **Loading:** skeleton blocks in soft fill with subtle shimmer (disabled under reduced-motion), shaped like final content (tiles/rows). Spinner only for button-level and short (<2s expected) waits.
- **Error:** icon + plain-language title + specific message + retry button; preserves already-entered data. Network vs provider vs validation errors are distinguished in copy (see [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §7).

### 6.12 Avatars & badges (CONFIRMED)

Circle, black fill/white initial (user avatar 34dp header, 44dp settings) or soft fill/ink initial (provider badge 38dp). Real profile photo replaces initial when set (PROPOSED). Provider logos: only if licence/brand guidelines permit; otherwise initial badge (default).

---

## 7. Motion (PROPOSED — mockup is static)

- Subtle and functional: 200–300ms ease-out for sheet/dialog entry, crossfade for tab content, shared-element image transition tile → detail where feasible.
- Progress ring arc animates smoothly between real updates; step check appears with a 150ms scale/fade.
- Compare slider follows finger 1:1, no inertia overshoot.
- **Reduced motion:** honour system animator-off / `prefers-reduced-motion`: replace slides/shimmer with instant/crossfade, ring becomes static arc + stage text.
- No parallax, no looping decorative animation, no confetti on generation success.

---

## 8. Responsive behaviour (PROPOSED, mobile-first CONFIRMED)

| Width class | Range | Layout |
|---|---|---|
| Compact (phone portrait) | <600dp | Single column, 22dp padding, 2-col model/product grid, 3-col gallery, bottom nav |
| Medium (large phone landscape, small tablet, foldable open) | 600–839dp | Content max-width ~720dp centred or 2-pane for Try-On (selection left, preview right); grids 3–4 col; bottom nav retained or navigation rail (decide Step 2) |
| Expanded (tablet/desktop web) | ≥840dp | Web: left rail nav, content max-width 1240dp, grids 4–6 col, Try-On two/three-pane studio; Android tablet mirrors with rail |

- Foldables: treat hinge as layout boundary; never place primary action under hinge; reflow on posture change without losing form state.
- Landscape phone: Try-On becomes side-by-side (tiles left, controls right, Generate pinned bottom-right); progress/result centre content.
- Web reuses tokens/components; hover states = ink text/border darkening only (no colour), focus ring = 2dp black outline offset 2dp (visible, never removed).

---

## 9. Accessibility (CONFIRMED requirements)

- Touch targets ≥48×48dp (visual element may be smaller, e.g. 34dp circle button, with expanded hit area).
- Contrast per §2.3. Focus/selected states never colour-only.
- TalkBack/VoiceOver: every icon button labelled ("Add model", "Search gallery"); images labelled with content description ("Model Aarushi, full-body reference 1 of 4"); chips/switches expose role+state; progress announces stage changes politely, not every percent; compare slider adjustable (§6.8).
- Dynamic type to 1.3× minimum without clipping/overlap; layouts scroll rather than truncate essential text; names may ellipsise in grid tiles only (full name in detail/TalkBack).
- Motion respects reduced-motion (§7). No information conveyed by animation alone.
- Forms: labels programmatically associated, errors announced and linked to fields, API-key field labelled without echoing the key.

---

## 10. Shared Android / web identity (CONFIRMED direction)

- Single token source (colour/type/spacing/radius) exported to Compose theme and CSS variables; token names identical (§2.2).
- Same component names and behaviour specs; platform idioms differ only where OS conventions require (back gesture vs browser back, share sheet, file picker).
- Same copy strings where possible (shared string catalogue reviewed per platform).
- Photography treatment identical: no filters/tints applied to user/model/garment/result images by the UI.
- Any design change is made in this document + mockup first, then implemented on both platforms; no platform-only colour/type drift.

---

## 11. Open design decisions (for Step 1 approval gate)

1. Error/destructive red `#B3261E` (§2.1) — approve or stay fully monochrome?
2. Dark mode deferred to Step 4/5 (§2.5) — confirm.
3. Android scaffold background white vs `#F6F6F4` (§2.4).
4. Products entry point without a sixth tab (see [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §3).
5. Compare slider default 50% and toggle alternative (§6.8).
6. Icon set choice (Lucide proposed) and licence recording.
7. Generation-complete badge on Gallery tab (§6.9).

Record outcomes in [DECISION_LOG.md](DECISION_LOG.md) before Step 2.
