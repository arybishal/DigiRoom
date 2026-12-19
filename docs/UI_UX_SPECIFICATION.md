# UI/UX Specification — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 specification (documentation only — no application code) |
| Visual reference | `../mockup/index.html` (mockup v2, modern minimalist) |
| Related docs | [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) · [USER_FLOWS.md](USER_FLOWS.md) · [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) · [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) · [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) · [DECISION_LOG.md](DECISION_LOG.md) |

> **CONFIRMED** = agreed decision or directly in mockup v2. **PROPOSED** = recommendation awaiting Step 1 approval. Tokens, type and components are defined once in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) and referenced here, not redefined. Per-screen layout/state detail is in [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md); end-to-end journeys in [USER_FLOWS.md](USER_FLOWS.md).

---

## 1. Experience principles (CONFIRMED)

1. **Photography first, chrome quiet.** Monochrome minimalist UI (see [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §1). The user is judging identity/garment fidelity — nothing in the UI may tint, crop silently, or distract from that judgement.
2. **Two photos, one button.** The core job — pick model, pick garment, generate — must be reachable in ≤3 taps from Home with sensible defaults (last provider/model/settings remembered).
3. **Honest AI.** Show real provider/model names, real job stages, estimated cost before generating, actual cost after. Never fabricate progress percentages, capability claims, or results. If a provider cannot do a task (e.g. a general image editor asked for true garment try-on), say so in the selector, not after failure.
4. **BYOK without fear.** Adding a key is a guided, testable step: paste → test → models load → save. Keys are masked, removable, and the UI states plainly where keys live (encrypted server-side, never in the app) — see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
5. **Nothing is lost.** Generation continues in background; leaving a screen, losing network, or the app being killed must not lose a paid job or entered data. Draft Try-On selections persist.
6. **Private by default.** Human reference photos are private assets: no public links, no sharing without explicit action, deletion actually deletes (wording in §9).

---

## 2. Information architecture (CONFIRMED structure, PROPOSED details)

### 2.1 Primary navigation — 5 tabs

`Home · Models · Try-On · Gallery · Settings` (bottom nav, [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §6.9). Tab state (scroll position, filters) is preserved when switching. Try-On is the centre tab, equal visual weight.

### 2.2 Where Products live (PROPOSED — needs approval)

Mockup v2 has no Products tab, yet Product Studio is a core module. Proposed entry points, in priority order:

1. **Try-On Studio garment tile** → product picker sheet with "Manage products" link to full Product Studio.
2. **Home** → "Products" section/row under Recent (count + quick add), mirroring Models access.
3. **Models tab header** → segmented control `Models | Products` (PROPOSED alternative if user testing shows Products are hard to find).

Rationale: keeps the confirmed 5-tab bar; products are most often chosen in the Try-On context anyway. Risk: catalogue-heavy users (sellers) may want first-class Products — revisit after Step 3 usage. Record decision in [DECISION_LOG.md](DECISION_LOG.md).

### 2.3 Screen inventory

| # | Screen | Tab/parent | Mockup |
|---|---|---|---|
| S1 | Splash / Onboarding (3 pages) | — (first run) | 01 |
| S2 | Sign in / Create account | Onboarding | — (PROPOSED) |
| S3 | Home dashboard | Home | 02 |
| S4 | Model Studio — list | Models | 03 |
| S5 | Model detail (references, edit, delete) | Models | — |
| S6 | Add/Edit model (camera + gallery, multi-reference) | Models | — |
| S7 | Product Studio — list (categories) | Home/Try-On entry (§2.2) | 04 |
| S8 | Product detail (views, edit, delete) | Products | — |
| S9 | Add/Edit product | Products | — |
| S10 | Try-On Studio (compose) | Try-On | 05 |
| S11 | Model picker / Product picker (sheets) | Try-On | — |
| S12 | Provider & model selector (sheet) | Try-On | — |
| S13 | Generation progress | Try-On (job) | 07 |
| S14 | Result preview (compare, save/export, regenerate) | Gallery/Try-On | 08 |
| S15 | AI Provider Manager (list) | Settings (+ Home chip) | 06 |
| S16 | Add provider (key entry, test, model discovery) | Providers | — |
| S17 | Provider detail (default model, usage, cost, remove key) | Providers | — |
| S18 | Gallery / History (grid, search, filters, projects) | Gallery | 09 |
| S19 | Project detail | Gallery | — |
| S20 | Settings (account, defaults, quality/storage, privacy, about) | Settings | 10 |
| S21 | Privacy & data (retention, export, delete account) | Settings | — |

Full specification of each screen: [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md).

---

## 3. Global patterns

### 3.1 Headers (CONFIRMED)

Tab screens: large title 27/600 left (Home uses wordmark + avatar instead), one circular icon button right maximum (add/search). Detail screens (PROPOSED): back chevron circle left, title centred or left 17/600, overflow (⋯) right only if ≥2 secondary actions. No coloured app bars, no elevation shadow; hairline appears on scroll (PROPOSED).

### 3.2 Search & filters (CONFIRMED pattern)

Search field (soft pill) under header where lists can grow (Models, Products, Gallery). Filter chips in a horizontally scrollable row below search; single-select; selected chip black. Filters + search combine (AND). Empty-result state differs from empty-library state (§7).

### 3.3 Pickers (PROPOSED)

Model/product/provider selection uses bottom sheets ([DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §6.10) with the same tile/list components as their studios, a search field if >8 items, and a pinned "Add new" action. Selecting returns to Try-On with the tile filled; no full-screen navigation away from the compose state.

### 3.4 Forms (PROPOSED)

One column, labels above fields (`label.micro`), helper text below, primary pill button pinned above keyboard/bottom safe area. Validate on submit + on blur after first error; never validate-as-you-type punitively. Preserve input on error/back. Required vs optional stated in label ("Instruction (optional)").

### 3.5 Image handling UX (CONFIRMED requirements)

- Add photo sources: **Camera** and **Gallery** (system picker; no broad storage permission — photo picker only). Multiple references per model/product; drag to reorder (PROPOSED), first image = primary (labelled "Primary"), replace/delete per image with confirmation for delete.
- Before upload: client-side validation + guidance (see §6.2): format, minimum resolution, single person/garment visibility, blur warning. Compression per [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md) / [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md); user sees upload progress per image, retry per failed image, never a silent failure.
- Full-screen image viewer: pinch zoom, swipe between references, metadata caption; result viewer adds compare toggle.

### 3.6 Cost & usage transparency (CONFIRMED requirement)

- Try-On shows estimated cost under Generate before tapping (provider currency/credits as the provider bills; if estimate unavailable, state "Cost depends on your provider plan" — never invent a price).
- Result/Gallery metadata shows actual cost/credits where the provider reports it.
- Provider detail shows usage this period where supported; otherwise "Usage isn't reported by this provider" (see [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) for per-provider reality).

---

## 4. Core workflow — Try-On Studio (CONFIRMED flow)

```
Select model → Select product → Preview both → Provider → AI model →
Parameters (quality, ratio, task options) → Optional instruction →
[Estimated cost] → Generate → Progress (background-safe) →
Result (compare) → Save/Export / Regenerate / New try-on
```

UX rules:

- **Defaults:** last-used provider+model, quality and ratio pre-selected; model/product pre-filled when arriving from a detail screen ("Use in try-on").
- **Task-type honesty:** garment categories → "Virtual Try-On"; shoes/bags/accessories/jewelry/other objects → task label changes to the applicable editing task and provider list filters to providers/models that support it, with a one-line explanation. Never present object editing as guaranteed wearable try-on. Task taxonomy: [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md).
- **Provider/model selector** shows capability tags (e.g. "Virtual try-on", "Image editing", "Product-to-model") and disabled reasons ("Not connected", "Doesn't support garment try-on"). Connecting a provider from inside the selector returns to the same compose state.
- **Validation before Generate** (§6): both images present, provider connected + enabled, model supports task, parameters within model limits. Generate disabled with discoverable reason until valid.
- **Progress** (§7.3): real stages, cancel where provider supports it, leave-and-notify, retry on failure without re-selecting inputs.
- **Result:** before/after compare, identity/garment quality signals only if actually computed (never decorative badges), Save to gallery (automatic — result is already a gallery item; "Save" = export to device/share), Regenerate (same inputs, new job), Adjust (back to compose with inputs kept).

---

## 5. Module UX summaries

### 5.1 Home dashboard (CONFIRMED)

Greeting + headline with serif accent, primary "＋ New try-on", plain stat row (Generations/Models/Products), Recent generations (tap → result), connected-provider chips (tap → Provider Manager; "＋ Add" when none/one). PROPOSED additions: Products entry row (§2.2), in-progress job card when a generation is running (tap → progress), empty-state variant for new users (guided first steps: 1 Connect provider, 2 Add model, 3 Add product — checklist pattern, dismissible).

### 5.2 Model Studio (CONFIRMED features)

Grid of model tiles (photo, name, framing · reference count), search, filters (All/Female/Male/Full-body…), add tile + header add button. Detail: reference gallery (primary first), name/description, framing type, "Use in try-on" primary, edit/replace/delete references, delete model (confirmation; warns results already generated are kept unless also deleted — PROPOSED policy, confirm in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)). Male and female models equally supported; gender/framing are user-set metadata for filtering/guidance, never inferred by face analysis in UI copy.

### 5.3 Product Studio (CONFIRMED features)

Category chips/grid: T-shirts, Shirts, Jackets, Sweaters, Hoodies, Trousers, Jeans, Shorts, Skirts, Dresses, Suits, Shoes, Bags, Accessories, Jewelry, Other. Each product: multiple images with view labels (Front/Back/Side/Detail), colour + category metadata, description. Wearable vs object-editing separation is visible: category determines task type, explained in one line on list and detail ("Garments use Virtual Try-On. Bags, jewelry and objects use Object Editing." — mockup copy, CONFIRMED).

### 5.4 AI Provider Manager — BYOK (CONFIRMED features)

List of providers with live dot + masked key + enable switch; not-connected providers shown with "Not connected". Add flow: choose provider → what it's good for (verified capabilities only) → paste key (secure field) → **Test connection** → discovered models list → choose default model → Save & enable. Test failure keeps user on the step with a specific, non-technical error. Provider detail: default model, enable/disable, usage/cost (where supported), replace key, remove key (destructive confirmation). Keys never displayed in full after save, never in logs/screenshots guidance ("Don't share screenshots of this screen" PROPOSED hint during key entry).

### 5.5 Gallery & History (CONFIRMED features)

3-column grid, search, filters (All/Projects/Favourites/By model/By product + provider/task PROPOSED), project grouping, tap → result preview with full metadata (model, product, provider, AI model, parameters, instruction, cost, date, job ID). Actions: favourite, regenerate, export/share, add to project, delete (confirmation). Multi-select for bulk export/delete (PROPOSED, long-press to enter).

### 5.6 Settings (CONFIRMED features)

Account/profile, AI providers (summary + link), generation defaults (provider/model, quality, ratio, identity check), quality & storage (originals kept, Wi-Fi-only uploads), privacy (retention, export data, delete account), about (version, licences, support). Destructive account deletion is separated, explained, and confirmed with typed/press-and-hold confirmation (PROPOSED).

### 5.7 Onboarding (CONFIRMED first page; rest PROPOSED)

Black splash with wordmark, headline with serif accent, 3-page value story (1 Model+garment, 2 Your keys/your providers, 3 Private by design), dots indicator, Get started → account creation, "I already have an account" text action. Skippable after page 1 (PROPOSED). No permission requests during onboarding; camera/notification permissions are requested in context with rationale.

---

## 6. Validation & guidance copy

### 6.1 Form validation (PROPOSED messages, tone per [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §3.3)

| Situation | Message |
|---|---|
| Model name empty | "Give this model a name so you can find them later." |
| No reference photo | "Add at least one reference photo." |
| Product category missing | "Choose a category — it decides how the try-on is generated." |
| API key empty | "Paste your API key to continue." |
| API key rejected | "That key was rejected by {provider}. Check the key and try again." |
| Key valid, no models | "Connected, but no supported models were found for this key." |
| Generate tapped while invalid | Snackbar naming the first missing item: "Select a garment to continue." |
| Instruction too long | "Keep instructions under {limit} characters for {model}." (limit only if provider-documented) |

### 6.2 Image guidance (CONFIRMED requirement; thresholds PROPOSED pending provider research)

Inline, before upload: preferred framing (full-body for full outfits), plain background helps, garment laid flat/on hanger front view, avoid heavy occlusion/filters. Hard rejects only for: unsupported format, corrupt file, below provider minimum dimensions, above size limit after compression — each with a specific message and remedy. Soft warnings (blur, low light, multiple people detected if such check exists) allow "Use anyway". Exact limits per provider: [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) / [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md). Never claim a quality check the system does not actually perform.

---

## 7. States — global rules

### 7.1 Empty states

Every list/grid: empty-library (icon, title, explanation, primary add action) vs empty-search/filter ("No models match 'xyz'" + Clear search). Home new-user state is a guided checklist, not blank stats (PROPOSED §5.1). Copy per screen in [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md).

### 7.2 Loading states

Skeleton tiles/rows for lists; button spinner for actions; upload progress per image; provider test = inline progress with stage text ("Contacting {provider}…"). No full-screen blocking spinner except initial app load/splash.

### 7.3 Generation states (CONFIRMED lifecycle UX)

`Queued → Validating → Uploading → Accepted by provider → Generating → Quality check → Saving → Completed`, plus `Failed`, `Cancelled`, `Timed out`. UI: progress ring + step list ([DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §6.7), stage text always truthful, elapsed time (PROPOSED), cancel button (with cost warning if provider may still charge), "Notify me" implicit via background completion notification (permission in context). Failure screen: what failed (validation/provider/network), whether it was charged (only if known), Retry (same inputs), Change provider, Back to studio. Job recovery after app restart/network loss: job reappears on Home/Gallery with current state.

### 7.4 Error taxonomy in copy (PROPOSED)

Distinguish: **Your input** (fixable here), **Provider** (key/quota/outage — name provider, link to provider detail), **Network** (offline banner + auto-retry queue for uploads), **Our service** (apologise, job ID for support, no charge claim unless verified). Raw provider error codes available under "Details" for support, never as the headline, never containing keys.

### 7.5 Offline (PROPOSED)

Banner "You're offline. Changes will sync when you reconnect." Cached models/products/gallery browsable; uploads/generation queue with visible pending state; provider test/generate disabled with reason. See [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md).

---

## 8. Accessibility & responsive UX

Requirements are in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §8–§9 and apply to every screen; screen-specific labels are listed in [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md). UX-level rules:

- Complete core flow (add model → add product → generate → view result) operable with TalkBack alone and with 1.3× font scaling.
- Colour never sole signal: live dot + text, selected chip = fill + TalkBack state, step state = icon + text.
- Motion subtle, reduced-motion honoured ([DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §7).
- Compact/medium/expanded layouts per [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §8; Try-On two-pane on medium+, web studio multi-pane, same flow order and copy.
- Touch targets ≥48dp; swipe actions (delete/favourite) always have a visible button alternative.

---

## 9. Privacy & trust UX (CONFIRMED requirements)

- Before first generation with a provider: one-time notice that model/product images are sent to that provider under its policy, with link; per-provider retention summary in provider detail (from [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) / [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)). No blanket "your images are never shared" claim.
- Deletion copy states scope precisely: deleting a model/product/result/key/account — what is removed, what remains (e.g. already-exported files, provider-side copies per their retention), and irreversibility.
- Export/share always user-initiated via system share sheet; no public URLs by default.
- Consent: user confirms they have rights to uploaded human/garment photos at add time (PROPOSED checkbox/copy, legal review in Step 5).

---

## 10. Open UX decisions (Step 1 gate)

1. Products entry point (§2.2) — segmented Models|Products vs Home/Try-On entry.
2. Auth methods at launch (email/password, Google, both) — affects S2 and onboarding; backend impact in [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md).
3. Whether generation auto-saves to Gallery always (proposed yes) vs explicit save.
4. Multi-select in Gallery in Step 2 or Step 4.
5. Notification permission timing (first generation start — proposed).
6. Favourites/projects in Step 2 scope or Step 4 (mockup shows both; roadmap in [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)).

Record outcomes in [DECISION_LOG.md](DECISION_LOG.md).
