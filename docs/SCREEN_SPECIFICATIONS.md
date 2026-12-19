# Screen Specifications — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 specification (documentation only — no application code) |
| Visual reference | `../mockup/index.html` (mockup v2, modern minimalist) |
| Related docs | [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) · [USER_FLOWS.md](USER_FLOWS.md) · [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) · [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [DECISION_LOG.md](DECISION_LOG.md) |

> Tokens/components: [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md). Global patterns, validation copy and state rules: [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md). **CONFIRMED** = in mockup v2 or agreed decision. **PROPOSED** = awaiting Step 1 approval. Wireframes are structural (compact phone width, ~360dp); image boxes are labelled placeholders — never fake AI results. Bottom nav order everywhere: **Home · Models · Try-On · Gallery · Settings**.

**Common to all tab screens (CONFIRMED):** white surface, 22dp horizontal padding, 18dp block rhythm, status bar ink-on-white, bottom nav with hairline top border. **Common accessibility:** targets ≥48dp, TalkBack labels as noted per screen, dynamic type to 1.3×, contrast per [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §2.3. **Common responsive:** compact <600dp as wireframed; medium 600–839dp grids gain columns / Try-On two-pane; expanded ≥840dp rail nav + multi-pane (web) — see [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §8.

---

## S1. Splash / Onboarding — mockup 01 (CONFIRMED page 1; pages 2–3 PROPOSED)

**Purpose:** brand moment + 3-page value story → account. **Layout:** full-bleed black `#0A0A0A`, wordmark top-left, headline block bottom, dots, white primary pill, text action.

```
┌──────────────────────────────┐
│ Try-On Studio                │  wordmark 15/700, "Studio" serif italic
│                              │
│        (black, empty)        │
│                              │
│ Your model.                  │  40/600 -0.035em, white
│ Your garment.                │
│ One photograph.  ←serif it.  │
│ Upload a person and a piece  │  14 grey #A3A3A3
│ of clothing. Generate a …    │
│ ●━━ ○ ○                      │  dots: active 18dp white pill
│ [       Get started        ] │  white pill, black label
│    I already have an account │  text action, grey
└──────────────────────────────┘
```

- **Pages (PROPOSED):** 1 Model+garment (above). 2 "Your keys. *Your providers.*" — BYOK explanation. 3 "Private *by design.*" — images sent only to chosen provider. Swipe + dots; Get started on every page; Skip (PROPOSED) top-right from page 2.
- **States:** returning signed-in user → brief splash → Home (no onboarding). Signed-out returning → page 1 with sign-in emphasised (PROPOSED).
- **Accessibility:** headline read as one phrase; dots decorative (page announced "Page 1 of 3"); buttons ≥48dp; grey-on-black contrast 7.9:1 ✅.
- **Motion:** page crossfade/slide 250ms; reduced-motion = crossfade only.

## S2. Sign in / Create account (PROPOSED — auth method is an open decision)

**Purpose:** authenticate; account isolates models/products/keys. **Layout:** white, back chevron, title 27/600, fields, primary pill pinned bottom.

```
┌──────────────────────────────┐
│ (‹)                          │
│ Create account               │
│ Your studio, your keys,      │  grey helper
│ your photographs.            │
│ EMAIL                        │  micro label
│ [ you@example.com          ] │
│ PASSWORD                     │
│ [ ••••••••              👁 ] │  eye = line icon toggle
│ [      Create account      ] │
│ ──────── or ────────         │
│ [   Continue with Google   ] │  line button (if approved)
│ Already have an account?     │
│ Sign in                      │
└──────────────────────────────┘
```

- **Validation:** email format, password policy stated before submit; errors inline under fields ([UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §6.1); wrong credentials = one generic message (no account-enumeration leak).
- **States:** loading (button spinner, fields disabled), offline banner, success → Home (new user sees guided empty Home, S3 variant).
- **Accessibility:** labels bound to fields; password toggle labelled "Show password/Hide password"; autofill hints; error summary announced.

## S3. Home dashboard — mockup 02 (CONFIRMED)

**Purpose:** start a try-on fast; see recent work, stats, provider status. **Layout:** wordmark+avatar header, greeting/headline, primary button, stat row, Recent row, provider chips, bottom nav (Home active).

```
┌──────────────────────────────┐
│ Try-On Studio           (B)  │
│ Good morning, Bishal         │  12.5 grey
│ What are we                  │  27/600, "fitting" serif italic
│ fitting today?               │
│ [      ＋ New try-on       ] │  black pill
│ 128      │ 6       │ 24      │  stat row, hairlines
│ Generations Models  Products │
│ Recent              See all  │
│ [Result] [Result] [Result]   │  3 tiles, 20dp radius
│ CONNECTED PROVIDERS          │  micro label
│ (●FASHN AI) (●Gemini) (＋Add)│  chips; black=selected/default
├──────────────────────────────┤
│ ⌂Home ◎Models ✦Try-On ▦Gall ⚙│
└──────────────────────────────┘
```

- **Interactions:** New try-on → S10 (defaults loaded). Recent tile → S14. See all → Gallery. Provider chip → S15/S17. Avatar → Settings/account. PROPOSED: Products entry row + running-job card (tap → S13) inserted above Recent when applicable.
- **States:** *New user (PROPOSED):* headline + checklist card (1 Connect a provider, 2 Add a model, 3 Add a product; each row → relevant add flow; completed rows get black check) instead of stats/recent. *Loading:* skeleton headline block/tiles. *Error:* inline notice + Retry; cached content shown if available. *Offline:* banner, cached recent visible.
- **Accessibility:** stats read as "128 generations, 6 models, 24 products"; chips include "connected" in label; recent tiles labelled with model+product+date.

## S4. Model Studio — list — mockup 03 (CONFIRMED)

**Purpose:** browse/search/filter/select human models; add new. **Layout:** title+add circle button, search pill, filter chips, 2-col tile grid, bottom nav (Models active).

```
┌──────────────────────────────┐
│ Models                  (＋) │
│ ( ⌕ Search models          ) │  soft pill
│ (All)(Female)(Male)(Full-b.) │  chips, scrollable
│ [Model photo] [Model photo]  │  4:5 tiles, 20dp radius
│ Aarushi       Daniel         │  14/600
│ Full-body·4ref Half-body·2ref│  12 grey
│ [Model photo] [ ┄ Add model┄]│  dashed add tile
│ Mei           ＋             │
│ Portrait·3ref                │
├──────────────────────────────┤
│ ⌂ ◎Models ✦ ▦ ⚙             │
└──────────────────────────────┘
```

- **Interactions:** tile → S5; add tile/button → S6; long-press (PROPOSED) → select mode (delete/use). In picker mode (from Try-On) same grid in sheet, tap selects and returns.
- **States:** *Empty library:* icon, "No models yet", "Add a person you have permission to photograph. Their identity is preserved in every generation.", [Add your first model]. *Empty search:* "No models match '{query}'" + Clear. *Loading:* skeleton tiles. *Error:* notice + Retry.
- **Validation:** none on list; filters combine with search (AND).
- **Accessibility:** tile label "Aarushi, full-body, 4 references, button"; add button "Add model"; chip selected state announced.

## S5. Model detail (PROPOSED layout; features CONFIRMED)

**Purpose:** manage one model: references, metadata, use/delete. **Layout:** back + overflow, hero reference (3:4), thumbnail strip of references, name/description/framing, primary action, danger zone separated.

```
┌──────────────────────────────┐
│ (‹)                     (⋯)  │
│ [      Primary reference   ] │  22dp radius, pinch-zoom
│ [ref][ref][ref][ ＋ Add ]    │  strip; Primary tag on first
│ Aarushi                      │  22/600 (PROPOSED size)
│ Full-body · Female           │  grey metadata
│ Description text…            │
│ [      Use in try-on       ] │  black pill → S10 prefilled
│ [ Edit details ] [Replace…]  │  line buttons (PROPOSED pair)
│ Delete model                 │  destructive text, separated
└──────────────────────────────┘
```

- **Interactions:** reference tap → full-screen viewer; long-press/drag reorder (PROPOSED), set primary, replace, delete reference (confirmation if primary/last — last reference cannot be deleted, explain). Overflow: Rename, Export references (PROPOSED), Delete.
- **States:** uploading reference (progress on tile, retry on fail); delete confirmation dialog states scope (model+references removed; past results kept unless deleted separately — PROPOSED policy).
- **Accessibility:** references labelled "Reference 1 of 4, primary"; delete clearly destructive.

## S6. Add / Edit model (features CONFIRMED; layout PROPOSED)

**Purpose:** create model with ≥1 reference (camera/gallery), name, framing, description. **Layout:** title, photo area, source actions, fields, pinned Save.

```
┌──────────────────────────────┐
│ (‹)  Add model               │
│ [ ┄  ＋ Add reference photo┄]│  dashed 20dp, 3:4
│ [  Camera  ] [  Gallery  ]   │  line buttons / sheet
│ [ref][ref][ ＋ ]             │  added refs, remove ✕ each
│ NAME                         │
│ [ Aarushi                  ] │
│ FRAMING                      │
│ (Full-body)(Half-body)(Port.)│  chips single-select
│ DESCRIPTION (OPTIONAL)       │
│ [ Notes about this model   ] │
│ ☐ I have permission to use   │  consent (PROPOSED)
│   these photos               │
│ [        Save model        ] │  disabled until valid
└──────────────────────────────┘
```

- **Validation:** ≥1 photo, name non-empty, framing selected, consent checked (PROPOSED); image checks per [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §6.2 with guidance ("Full-body, plain background works best").
- **States:** camera permission rationale before system prompt; upload progress per photo; save loading; error preserves form.
- **Accessibility:** each added photo labelled with remove action; consent checkbox full-row target.

## S7. Product Studio — list — mockup 04 (CONFIRMED)

**Purpose:** browse products by category; wearable/object separation visible. **Layout:** as S4 with category chips and guidance line. Entry per [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §2.2 (PROPOSED).

```
┌──────────────────────────────┐
│ Products                (＋) │
│ (All)(Tops)(Dresses)(Shoes)  │  + Bags Accessories Jewelry…
│ [Garment]     [Garment]      │
│ Linen shirt   Summer dress   │
│ Shirt·Front+back Dress·Front │
│ [Garment]     [Product]      │
│ Denim jacket  Leather tote   │
│ Jacket·3 views Bag·Accessory │
│ Garments use Virtual Try-On. │  12.5 grey guidance
│ Bags, jewelry and objects    │
│ use Object Editing.          │
├──────────────────────────────┤
│ ⌂ ◎ ✦ ▦ ⚙                   │
└──────────────────────────────┘
```

- **Categories (CONFIRMED):** T-shirts, Shirts, Jackets, Sweaters, Hoodies, Trousers, Jeans, Shorts, Skirts, Dresses, Suits, Shoes, Bags, Accessories, Jewelry, Other. Chip row groups (PROPOSED): All, Tops, Dresses, Bottoms, Shoes, Bags, Accessories, Jewelry, Other — full category stored per product.
- **States:** empty library ("No products yet" + [Add your first product]); empty category/filter; loading skeletons; error+retry. Search field PROPOSED above chips when >12 products (or always, for consistency with Models — decide Step 2).
- **Accessibility:** tile label includes category + task type ("Leather tote, bag, object editing").

## S8. Product detail (PROPOSED layout; features CONFIRMED)

Mirror of S5: hero image, view strip (Front/Back/Side/Detail tags), name, category · colour, description, task-type line ("Virtual Try-On garment" / "Object Editing item"), [Use in try-on], edit/replace/delete images, delete product (confirmation, scope stated).

## S9. Add / Edit product (features CONFIRMED; layout PROPOSED)

Mirror of S6: photos with view-label selector per image (Front/Back/Side/Detail), name, category selector (required — decides task type, helper text says so), colour (text + optional swatch PROPOSED), description optional. Validation: ≥1 photo, name, category. Guidance: "Front view on a plain background gives the cleanest result."

## S10. Try-On Studio (compose) — mockup 05 (CONFIRMED)

**Purpose:** compose one generation. **Layout:** title+reset, model+garment tiles with step micro-labels, provider field, quality/ratio pair, instruction field, Generate + cost line, bottom nav (Try-On active).

```
┌──────────────────────────────┐
│ Try-On                  (↺)  │
│ 01·MODEL      02·GARMENT     │  micro labels
│ [Aarushi]  ＋  [Linen shirt] │  3:4 tiles; tap = picker sheet
│ 03·PROVIDER                  │
│ [ FASHN AI    Try-On model⌄] │  selector field → S12
│ [Quality High] [Ratio 3:4]   │  selector pair
│ [ Instruction (optional)   ] │
│ [        Generate          ] │  black pill
│ Estimated cost: …            │  12.5 grey, centred
├──────────────────────────────┤
│ ⌂ ◎ ✦Try-On ▦ ⚙             │
└──────────────────────────────┘
```

- **Interactions:** tile tap → picker sheet (S11) with Add-new; filled tile long-press/✕ to clear (PROPOSED); provider field → S12; quality/ratio → option sheets constrained by selected model; reset (↺) clears selections after confirmation if instruction typed (PROPOSED); Generate → validation → S13. Draft persists across tab switches/app restart (PROPOSED).
- **Task adaptation:** selecting shoes/bag/accessory/jewelry/other changes step-02 label to "02 · PRODUCT", headline task label to applicable editing task, provider list filters, guidance line appears. Garment → "Virtual Try-On" (see [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §4).
- **States:** *Empty (first run):* dashed tiles "Select model"/"Select garment", provider field "Connect a provider" → S16, Generate disabled with reason. *Partial:* filled tile shows photo+name; missing item pulses? No — static dashed + helper text (minimalist). *Invalid combo:* inline notice (e.g. model doesn't support ratio) + auto-suggest nearest valid option. *No provider connected:* notice block + [Connect provider]; Generate disabled.
- **Validation:** model + product + connected enabled provider + supported AI model + parameters in range. Disabled Generate tap → snackbar naming first missing item.
- **Cost line:** estimate in provider units/currency if known; else "Cost depends on your provider plan". Never invented.
- **Accessibility:** tiles labelled "Step 1, model, Aarushi selected, button to change"; Generate label includes cost estimate; step order announced.

## S11. Model / Product picker sheets (PROPOSED)

Bottom sheet (24dp top radius): title ("Select model"), search if >8, 2-col tile grid (same tiles as S4/S7), pinned [＋ Add new model/product] → S6/S9 then auto-select on save. Selected item shows black check badge. Empty state inside sheet mirrors list empty state with add action.

## S12. Provider & AI model selector sheet (PROPOSED; capability honesty CONFIRMED)

```
┌──────────────────────────────┐
│ Select provider & model      │
│ ● FASHN AI            ✓      │  live dot, connected
│   Virtual try-on             │  capability tag (verified only)
│   (Try-On model)(…models…)   │  model chips/rows
│ ● Gemini                     │
│   Image editing              │
│ ○ OpenAI — Not connected     │  tap → S16, returns here
│ ○ Replicate — Not connected  │
│ Models that can't do garment │
│ try-on are shown disabled    │
│ with the reason.             │
└──────────────────────────────┘
```

- Disabled rows state reason ("Doesn't support garment try-on", "Provider disabled in Settings"). Selecting provider+model updates S10 field and parameter options/cost estimate.

## S13. Generation progress — mockup 07 (CONFIRMED)

**Purpose:** truthful job status; background-safe. **Layout:** title+close, progress ring, step list, reassurance copy, Cancel soft button, bottom nav.

```
┌──────────────────────────────┐
│ Generating              (✕)  │
│         ╭──────╮             │
│        │  68%   │            │  ring: black arc, % tabular
│        │Fitting │            │  stage label (real state)
│         ╰──────╯             │
│ ✓ Images validated           │  done: black circle+check
│ ✓ Accepted by FASHN AI       │
│ ③ Generating try-on          │  current: outline, 600
│ ④ Quality check & save       │  upcoming: faint
│ Leave anytime — generation   │  grey copy
│ continues in the background. │
│ [          Cancel          ] │  soft pill
├──────────────────────────────┤
│ ⌂ ◎ ✦Try-On ▦ ⚙             │
└──────────────────────────────┘
```

- **Honesty:** % only if provider/backend reports a fraction; otherwise indeterminate ring + stage text (mockup 68% illustrative). Elapsed timer PROPOSED.
- **Interactions:** ✕/back → leaves job running, returns to Try-On/Home with running-job indicator; Cancel → confirmation (cost wording per provider) → cancelled state; completion → auto-advance to S14 if still on screen, else notification + Gallery badge.
- **States:** queued (ring empty, "Waiting to start"), uploading (per-image progress), failed (see variant below), timed out (retry/change provider), offline (job continues server-side; banner explains).
- **Accessibility:** stage changes announced politely; ring has text equivalent; Cancel reachable without gesture.

### S13 variant — Generation failed (PROPOSED)

```
┌──────────────────────────────┐
│ Generation failed       (✕)  │
│           ( ! )              │  line icon in soft circle
│ FASHN AI couldn't complete   │  17/600, plain language
│ this try-on.                 │
│ Reason: provider quota …     │  specific, no raw codes
│ You were not charged.        │  only if verified known
│ [        Try again         ] │  primary, same inputs
│ [     Change provider      ] │  line
│ Details ▾  Job ID …          │  expandable, for support
└──────────────────────────────┘
```

## S14. Result preview — mockup 08 (CONFIRMED)

**Purpose:** judge fidelity (compare), save/export, regenerate. **Layout:** title+favourite heart, compare image, metadata chips, Regenerate/Save pair, bottom nav (Gallery active).

```
┌──────────────────────────────┐
│ Result                  (♡)  │
│ [BEFORE]   │      [AFTER]    │  photo tags, divider+knob ⇔
│ [   Generated result       ] │  compare container 22dp
│ [   drag to compare        ] │
│ (Identity preserved)(FASHN)  │  chips; key fact black
│ (High · 3:4)                 │
│ [ Regenerate ] [   Save   ]  │  line + black pills
├──────────────────────────────┤
│ ⌂ ◎ ✦ ▦Gallery ⚙            │
└──────────────────────────────┘
```

- **Interactions:** drag compare (default 50% PROPOSED; mockup 54%); pinch zoom (compare disabled while zoomed, PROPOSED); Save → export sheet (Save to device / Share / Add to project); Regenerate → S13 new job same inputs; overflow (PROPOSED): View metadata, Use as model reference?, Delete. Metadata section below fold: model, product, provider, AI model, parameters, instruction, actual cost, date, job ID.
- **Honesty:** "Identity preserved" chip only if an actual check ran; otherwise show neutral metadata chips only. Before image = original model reference (labelled), After = result.
- **States:** result still processing (opens S13), result deleted elsewhere (notice + back), export in progress/success snackbar ("Saved to Photos" + View).
- **Accessibility:** compare adjustable via TalkBack + Show original/Show result toggle alternative; chips read as metadata list; favourite toggle state announced.

## S15. AI Provider Manager — list — mockup 06 (CONFIRMED)

**Purpose:** BYOK overview: connected state, enable/disable, add. **Layout:** title+add, privacy explainer, hairline list with badge/name/status/switch, test result line, Test connection line button, bottom nav (Settings active).

```
┌──────────────────────────────┐
│ Providers               (＋) │
│ Your own API keys, encrypted │  grey explainer
│ on the server. Never shown   │
│ again, never sent from app.  │
│ (F) FASHN AI          [on ]  │  switch black when on
│     ● Virtual try-on · ••••8f│  live dot + masked key
│ (G) Gemini            [on ]  │
│     ● Image editing · ••••41 │
│ (O) OpenAI            [off]  │
│     Image editing · Not conn.│
│ (R) Replicate         [off]  │
│     Hosted models · Not conn.│
│ ✓ Connection test passed —   │  status line (when run)
│   models loaded.             │
│ [     Test connection      ] │  line pill
├──────────────────────────────┤
│ ⌂ ◎ ✦ ▦ ⚙Settings           │
└──────────────────────────────┘
```

- **Interactions:** row → S17 (connected) or S16 (not connected); switch toggles enabled without deleting key; add → provider chooser → S16. Test connection tests selected/default provider (PROPOSED: per-row test in S17; list-level tests default).
- **States:** none connected (explainer + provider list all "Not connected" + guidance which to connect first for try-on, based on verified research); test in progress (spinner + "Contacting {provider}…"); test failed (specific error line + Retry, key unchanged).
- **Accessibility:** switch labelled "{Provider}, connected, on"; masked key read as "key ending 8f2a".

## S16. Add provider — key entry, test, model discovery (features CONFIRMED; layout PROPOSED)

**Purpose:** guided BYOK: choose → paste key → test → models → default → save. **Layout:** stepped single screen or 3-step flow (PROPOSED stepped with progress dots like onboarding).

```
┌──────────────────────────────┐
│ (‹)  Add FASHN AI            │
│ Virtual try-on provider.     │  verified capability summary
│ Get a key from FASHN AI ↗    │  external link (PROPOSED)
│ API KEY                      │
│ [ ••••••••••••          👁 ] │  secure field, paste allowed
│ Keys are encrypted on our    │  trust copy
│ server and never shown again.│
│ [      Test connection     ] │
│ ✓ Connected. 3 models found. │  after test
│ DEFAULT MODEL                │
│ (● Try-On model) (○ …)       │  radio rows w/ capability
│ [     Save & enable        ] │  disabled until test passes
└──────────────────────────────┘
```

- **Rules:** Save disabled until test succeeds (never save an untested key as "connected"); key field cleared after save; no key in logs/analytics/screenshots; model list only from provider discovery or verified registry (label source); if discovery unsupported, show verified known models and say so.
- **Validation/errors:** empty key, rejected key, network failure, quota/billing issue — each specific ([UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §6.1), user stays on step, key retained in field for correction (not persisted).
- **Accessibility:** key field labelled, value never echoed by TalkBack; test result announced.

## S17. Provider detail (features CONFIRMED; layout PROPOSED)

Sections: status (live dot, masked key, connected date), default model selector, enable switch, usage & cost this period (or "not reported by this provider"), data/retention summary for this provider with policy link, actions: Test connection, Replace key (→ S16 variant), Remove key (destructive confirmation: provider disabled, past results kept, key deleted server-side). Error history last failure (PROPOSED, sanitised).

## S18. Gallery / History — mockup 09 (CONFIRMED)

**Purpose:** all generations; search/filter/projects. **Layout:** title+search icon, filter chips, 3-col grid (14dp radius), project summary block, bottom nav (Gallery active).

```
┌──────────────────────────────┐
│ Gallery                 (⌕)  │
│ (All)(Projects)(Favourites)  │  (+ By model / By product)
│ [ ][ ][ ]                    │  3-col grid, 3:4 thumbs
│ [ ][ ][ ]                    │
│ [ ][ ][ ]                    │
│ PROJECT                      │  micro label
│ Spring catalogue             │
│ 18 generations · 3 models ·  │
│ 9 products                   │
├──────────────────────────────┤
│ ⌂ ◎ ✦ ▦Gallery ⚙            │
└──────────────────────────────┘
```

- **Interactions:** thumb → S14; search expands to field (name/model/product/provider/instruction); filters combine; long-press multi-select (PROPOSED) with export/delete bar; running jobs appear as first tiles with progress overlay (PROPOSED).
- **States:** empty ("No generations yet" + [Start a try-on]); empty search/filter; loading skeleton grid; offline cached grid + banner.
- **Accessibility:** thumb label "{Model} wearing {product}, {provider}, {date}"; filter state announced; grid navigable row-wise.

## S19. Project detail (PROPOSED)

Header (name, counts, rename/delete overflow), grid of its generations (as S18), [Add generations] picker, export-all (PROPOSED). Empty project state with add action.

## S20. Settings — mockup 10 (CONFIRMED)

**Purpose:** account, providers summary, defaults, storage, privacy, about. **Layout:** title, profile row, hairline list, deletion warning copy, bottom nav (Settings active).

```
┌──────────────────────────────┐
│ Settings                     │
│ (B) Bishal Aryal          ›  │  44dp avatar
│     Account & profile        │
│ AI providers              ›  │
│ 2 connected · Default FASHN  │
│ Generation defaults       ›  │
│ High · 3:4 · Identity chk on │
│ Quality & storage         ›  │
│ Originals kept · Wi-Fi upl.  │
│ Privacy                   ›  │
│ Retention, export, delete    │
│ About                     ›  │
│ Version · Licences · Support │
│ Deleting your account        │  grey warning copy
│ removes models, products,    │
│ results and stored keys.     │
├──────────────────────────────┤
│ ⌂ ◎ ✦ ▦ ⚙Settings           │
└──────────────────────────────┘
```

- Sub-screens (PROPOSED detail): Account (name, email, sign out), Generation defaults (provider/model, quality, ratio, identity check toggle — only if check exists), Quality & storage (keep originals, Wi-Fi-only uploads, cache size + clear), About (version, licences incl. Inter/Instrument Serif/icon set, support, terms/privacy links).
- **States:** signed-out variant (sign-in row, local-only explanation if applicable); values always reflect current state (no stale summaries).

## S21. Privacy & data (CONFIRMED requirement; layout PROPOSED)

Sections: What is stored (models/products/results/keys — plain list), Provider sharing summary (per connected provider + policy links), Retention controls (PROPOSED options), Export my data (request → preparing → download/share), Delete account (separated, explanation of scope/irreversibility, strong confirmation, final sign-out). Copy reviewed against [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md); no claim stronger than the implemented behaviour.

---

## State variants — quick reference wireframes

### Empty library (Models/Products/Gallery pattern)

```
┌──────────────────────────────┐
│ Models                  (＋) │
│                              │
│            ◎                 │  40dp line icon, faint
│       No models yet          │  17/600
│  Add a person you have       │  grey, centred, ≤2 lines
│  permission to photograph.   │
│  [    Add your first model ] │  black pill
├──────────────────────────────┤
│ ⌂ ◎Models ✦ ▦ ⚙             │
└──────────────────────────────┘
```

### Loading (list/grid pattern)

```
┌──────────────────────────────┐
│ Models                  (＋) │
│ ( ⌕ Search models          ) │
│ (All)(Female)(Male)          │
│ [░░░░░░░░] [░░░░░░░░]        │  soft skeleton tiles,
│ [░░░░░░░░] [░░░░░░░░]        │  subtle shimmer* 
│ ░░░░░░      ░░░░░░           │  skeleton name bars
├──────────────────────────────┤
│ ⌂ ◎Models ✦ ▦ ⚙             │  *off under reduced-motion
└──────────────────────────────┘
```

### Error (full-screen pattern; inline notice preferred where content exists)

```
┌──────────────────────────────┐
│ Models                  (＋) │
│            ( ! )             │
│     Couldn't load models     │
│  Check your connection and   │
│  try again.                  │
│  [         Retry           ] │
├──────────────────────────────┤
│ ⌂ ◎Models ✦ ▦ ⚙             │
└──────────────────────────────┘
```

### Offline banner (above content, all screens)

```
┌──────────────────────────────┐
│ ▓ You're offline. Changes    │  soft-fill banner, ink text
│   will sync when you         │
│   reconnect.                 │
│ …cached content below…       │
└──────────────────────────────┘
```

---

## Screen × state coverage matrix

| Screen | Empty | Loading | Error | Success/complete | Disabled logic |
|---|---|---|---|---|---|
| S1 Onboarding | n/a | splash hold | n/a | → S2/Home | — |
| S2 Auth | — | button spinner | inline field/form | → Home | submit until valid |
| S3 Home | guided checklist | skeletons | notice+retry, cache | stats/recent/chips | — |
| S4/S7 Lists | library + search variants | skeleton grid | notice+retry | grid | — |
| S5/S8 Detail | no extra refs (add tile) | image placeholders | load error+retry | hero+strip | delete last ref blocked w/ reason |
| S6/S9 Add/Edit | dashed add area | upload progress | inline validation | saved → detail/list | Save until valid |
| S10 Try-On | dashed tiles, no provider | picker skeletons | invalid-combo notice | ready to generate | Generate until valid, reason on tap |
| S11/S12 Sheets | empty picker | model discovery spinner | discovery error+retry | selection returns | unsupported rows disabled w/ reason |
| S13 Progress | queued | ring+steps (real) | failed variant | → S14 / notify | Cancel per provider support |
| S14 Result | — | image placeholder | deleted-elsewhere notice | compare+actions | export while processing blocked |
| S15 Providers | none connected | test spinner | test-failed line | list + switches | switch off ≠ key deleted |
| S16 Add provider | key empty | testing / discovering | specific key errors | saved+enabled | Save until test passes |
| S17 Provider detail | usage not reported | usage spinner | last-error shown | full detail | remove = confirmation |
| S18 Gallery | no generations / no match | skeleton grid | notice+retry, cache | grid+projects | bulk actions need selection |
| S20/S21 Settings | signed-out variant | value placeholders | save error inline | current values | delete account strong confirm |

Acceptance checks for these screens are in [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md); build order in [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md).
