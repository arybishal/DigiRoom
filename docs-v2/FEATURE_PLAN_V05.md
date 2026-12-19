# DigiRoom Feature Plan — 30 Features, No Duplicates (v0.5 → v0.7)

Status: **v0.5.0 implemented 2026-12-19** (12 features: #1 #2 #6 #7 #9 #10 #13 #15 #16 #21 #27 #29 + scaffold/registry/search/favourites). **v0.6.0 "Plan & sell" implemented 2026-12-19** (11 features: #3 Calendar Pro, #4 Bulk Schedule + CSV, #5 Post Preview, #8 Trends, #11 SEO Toolkit, #12 Keywords, #14 Landing Page, #17 UTM + QR via ZXing core, #18 Competitors, #19 Reports, #20 Invoices; new `PlanSell.kt`, AppData fields trends/keywordPlans/competitors/utmLinks/invoices). **v0.7.0 shipped user-requested changes instead** (back-stack fix, Groq/OpenRouter/OpenCode providers, social icons, social accounts moved to Workspace settings with real API credential forms + test connection, Composer = post/schedule only with per-platform CTA). The planned AI-power batch moves to **v0.8.0**. **v0.8.0 "AI power" implemented 2026-12-19** (#22 Model Arena, #23 Image Studio Pro, #24 Thumbnail mode, #25 Product Enhancer mode, #26 Voice to Content, #28 AI Cost Tracker, #30 Automation Recipes via WorkManager; new `AiPower.kt`, AppData fields usageLog/aiPrices/recipes). **30-feature plan COMPLETE.** Direct social-API posting remains the separate backend phase.
Baseline audited: v0.4.1 (`versionCode 5`), `MainActivity.kt` (~2,967 lines,
all screens), `Store.kt` (AppData + JSON encode/decode + backup),
`Ai.kt` (text/image generation, WordPress), `Update.kt`, README, docs-v2.

Design rules for every feature below (from DESIGN_SYSTEM.md v3.1):
black `#0A0A0A` / charcoal `#1E1E1E` / lime `#E2FF41` (black text on lime) /
off-white `#F4F4F2`, Plus Jakarta Sans, radius 22–32 borderless cards, pill
buttons/chips, 4-column tile grids, body ≥14sp, labels ≥12sp semibold,
muted `#4A4A4A` on light / `#C4C4C4` on black. Honest states only — no fake
results, no invented metrics, errors shown in plain language.

---

## 1. Existing feature inventory (v0.4.1, audited from code)

### Navigation
| Area | What exists |
|---|---|
| Bottom nav (floating pill, spring bubble slide) | Home, Create, Calendar, Assets, Workspace |
| Home (always black) | Greeting "Bishal", lime hero (scheduled count, approval-mode pill, real-count bar chart), 2×2 bento stats (Drafts/Approvals/Scheduled/Assets), Needs-you strip, **Tools tile grid** (8 tiles), **Modules tile grid** (12 tiles) |
| Create tab | Menu list: blog post, blank draft, social post, AI image, fashion, campaign, caption gen, hashtag gen |
| AI chat popup | Floating lime button on main tabs → bottom sheet "Ask DigiRoom AI", starter chips, session-only history, user's provider/model/key |

### Screens / tools (Sub routes)
| Screen | Real capability today | Honest limitation |
|---|---|---|
| Blog Writer (`BlogNew`) | Topic, Core Question, website dropdown (connected WP sites only), Primary Keyword, featured-image tick, in-article media tick + count 1–6; generates full article + images in one go; saves Draft | Image gen depends on key/plan |
| Editor | Edit draft, AI generate with template + rules, featured/media preview, publish to WordPress (media upload, `featured_media`, markdown→HTML incl. `<img>`) | — |
| Templates / TemplateEdit | Multiple article templates, bundled "Expert Blog Writer", add/edit/delete, dropdown select | Article templates only (not general prompts) |
| Rules | Brand/Global/SEO/Platform writing rules, toggles, applied to AI generation | Free-text rules only, no learned voice |
| Caption Generator | Topic + platform (8 + General) + tone (5) + hashtag toggle → 6 captions; Copy auto-saves; Saved Captions list (copy / use in Composer / delete) | No search/category/favorite/reuse count |
| Hashtag Generator | Caption → 6 variations × 5 hashtags, Copy / Use in caption | Nothing saved — no bank |
| Social Composer | Accounts (8 platforms, multi-select, add/delete, "Manual share" status), caption, multi photo/video upload, Post now (share sheet) vs Schedule (queue), approval mode, How-to-connect guides per platform | No direct API posting (backend OAuth phase), no preview, one post at a time |
| Calendar | Posts grouped by day on black sheet, status pills, approve/edit/delete | List only — no month/week grid, no best-time |
| Approvals | Pending queue, approve → scheduled | — |
| Campaign | Name + idea → creates 1 article draft stub + 1 social post | Stub text only, no AI, no repurposing |
| Fashion Studio | Model + garment photo pickers, save picks to Assets, FASHN key check | Generation unavailable (backend), honest message |
| AI Image Studio | Prompt field + optional reference image picker | **Placeholder** — Generate only shows a toast, even though `Ai.generateImage` already works (used by Blog Writer) |
| SEO Studio | "Connect Search Console" card + optional labelled sample data | No real SEO tools yet |
| Analytics | "Connect accounts" card + optional labelled sample data | No real metrics yet |
| Brands | Add/edit/delete brands, colour, active brand switch | No voice/audience fields |
| Automation | 4 fixed workflow toggles (new product, approval gate, weekly SEO gap, repurpose after 30d) | Toggles only — nothing executes |
| Assets | Image grid, add/remove, labels | Images only, no categories/search |
| Websites / WpEdit | WordPress sites CRUD, Application Password, test connection | — |
| Workspace | Theme, publishing mode, default provider, AI provider accordions (Gemini/OpenAI/FASHN/Replicate; save key → latest-8 models → auto-close; Test API), Backup export/import (plain JSON, warned), App updates (last) | No usage/cost tracking |

### Platform / data
- **AI (`Ai.kt`)**: `generateText` (Gemini `generateContent`, OpenAI chat
  completions; temperature 0.8; friendly errors), `generateImage`
  (Gemini `gemini-2.5-flash-image` inlineData, OpenAI `gpt-image-1` b64;
  provider fallback), model listing + latest-8 curation, caption/hashtag
  prompt builders + parsers. **No token/usage data is captured** — responses'
  `usageMetadata`/`usage` fields are currently discarded.
- **WordPress (`Ai.kt`)**: test connection, media upload, publish draft/live.
- **Store**: single AppData JSON in DataStore Preferences; hand-written
  encode/decode with defaults for missing fields (backward compatible);
  backup wrapper `{app, type, version, exportedAt, data}`; old plain JSON
  import accepted; invalid import rejected without touching data.
- **AppData fields**: brands, activeBrandId, rules, drafts, posts, assets,
  backendUrl (legacy), apiKeys, publishingMode, themeMode, selectedModels,
  defaultTextProvider, blogTemplateEnabled, templates, selectedTemplateId,
  wpSites, blogTemplateText, githubRepo, autoUpdateCheck, socialAccounts,
  savedCaptions, automation (fixed toggle map).
- **Deps**: Compose BOM 2024.12.01, Material3 + icons-extended, activity-
  compose, lifecycle-runtime-compose, DataStore Preferences, Coil. Nothing
  else. Permissions: INTERNET, REQUEST_INSTALL_PACKAGES only.
- **Tests**: 19 unit tests (Store/Settings/Update incl. backup round-trip,
  old-JSON import, invalid rejection, save-key regression, model curation).

---

## 2. The 30 features mapped — no duplicates

Legend: **NEW** = build fresh · **UPGRADE** = extend the named existing
screen/model, do not create a parallel one · **EXISTS** = already shipped,
skip. Effort: S ≈ ≤½ day, M ≈ 1–2 days, L ≈ 3+ days incl. tests.
"AI" = uses `Ai.generateText`/`generateImage` with user's key/model unless
noted. Every AI tool reuses one shared scaffold (§4) so S/M estimates hold.

| # | Feature | Status | Lives where (UI) | Data model change | AI | Effort |
|---|---|---|---|---|---|---|
| 1 | Repurpose Engine | **NEW** (Campaign stub ≠ repurpose) | Tools tile "Repurpose"; entry also from Editor draft + Composer | `repurposed: List<RepurposeSet>` (source ref, outputs map) or save outputs into drafts/posts/savedCaptions; v1 session + save-as | Text, 1 call returning structured sections (carousel slides, Reel script, TikTok hook, X thread, LinkedIn) parsed like captions | M |
| 2 | Hook Generator | **NEW** | Tools tile "Hooks" (next to Caption Gen) | `savedHooks` reuse SavedCaption shape w/ kind, or generic `savedSnippets` (see §5) | Text, 10 hooks by platform/style chips | S |
| 3 | Content Calendar Pro | **UPGRADE** CalendarScreen | Calendar tab (month/week toggle + list) | None (posts already dated); best-time = static per-platform table + user's own scheduled history note, labelled as general guidance | None (optional AI "plan my week" later) | M |
| 4 | Bulk Schedule | **UPGRADE** Composer + Calendar | Calendar "+ Bulk add" + Composer queue mode | None — creates many `Post`s; CSV import via OpenDocument, parse `caption,date,time,platforms` | None | M |
| 5 | Post Preview | **NEW** | Inside Composer ("Preview" button) + Calendar post row | None | None — Compose mockups (IG/FB/TikTok frames, handle, caption, media) | M |
| 6 | Comment Reply Assistant | **NEW** | Tools tile "Replies" | Save replies into `savedSnippets` (kind=reply) | Text: paste comment + tone → 3 replies | S |
| 7 | DM Script Generator | **NEW** | Tools tile "DM Scripts" (same screen family as #6, separate tile) | `savedSnippets` (kind=dm) | Text: goal chips (sale/support/follow-up) → scripts | S |
| 8 | Trend Tracker | **NEW** | Modules tile "Trends" | `trends: List<TrendNote>` (title, platform, link, note, createdAt, used flag) | Text: "turn into content ideas" per trend | S |
| 9 | Hashtag Bank | **UPGRADE** HashtagScreen | Same screen, "Bank" section below generator | `hashtagSets: List<HashtagSet>` (name/category, tags, brandId) | Existing generator + save-to-bank | S |
| 10 | Caption Bank Pro | **UPGRADE** CaptionGenScreen Saved Captions | Same screen (search field, category chips, favorite star, reuse count) | Extend `SavedCaption`: `category`, `favorite`, `useCount` (defaults keep old JSON valid) | Existing | S |
| 11 | SEO Toolkit | **UPGRADE** SeoScreen (placeholder → real tools) | Modules tile "SEO" (keep Search Console card at bottom) | `seoAudits`/saved meta in `savedSnippets` (kind=meta/faq); internal-link suggestions from drafts/wpSites titles | Text: meta title/desc, FAQ schema JSON-LD, internal links | M |
| 12 | Keyword Planner | **NEW** (SEO-adjacent, separate tile) | Tools tile "Keywords" | `keywordPlans: List<KeywordPlan>` (seed, clusters, intent, saved) | Text: clusters + intent + content ideas; **no fake search volume** — labelled AI suggestions | M |
| 13 | Ad Copy Generator | **NEW** | Tools tile "Ad Copy" | `savedSnippets` (kind=ad) | Text: FB/Google format, headline/desc sets, A/B variants, char counts enforced in UI | S |
| 14 | Landing Page Copy | **NEW** | Tools tile "Landing Page" | Save as Draft (existing) | Text: hero/benefits/FAQ/CTA sections → Editor | S |
| 15 | Email Campaign Writer | **NEW** | Tools tile "Email" | `savedSnippets` (kind=email) or Draft | Text: 10 subject lines + body | S |
| 16 | WhatsApp Broadcast Writer | **NEW** | Tools tile "WhatsApp" | `savedSnippets` (kind=whatsapp) | Text: offer/announcement formats + share-sheet send | S |
| 17 | UTM Builder + QR | **NEW** | Modules tile "UTM Links" | `utmLinks: List<UtmLink>` (url, params, short label, createdAt) | None | M (QR, see §6) |
| 18 | Competitor Tracker | **NEW** | Modules tile "Competitors" | `competitors: List<Competitor>` (name, website, handles, notes) | Text gap analysis from user's notes (no scraping; honest input-based) | M |
| 19 | Client Report Generator | **NEW** (Analytics placeholder stays for real metrics) | Modules tile "Reports" | `reports` optional; v1 generate-and-share, counts from real local data (drafts/posts/approvals/assets in period) | Text summary over real counts; export text/HTML/PDF (§6) | M |
| 20 | Invoice/Quotation | **NEW** | Modules tile "Invoices" | `invoices: List<Invoice>` (client, items, tax, currency, status, number) | None (optional AI line-item wording) | M |
| 21 | Prompt Library | **NEW** (Templates are article-only; Rules are constraints — neither is a prompt library) | Tools tile "Prompts"; "Use" sends to chat/tools | `prompts: List<PromptItem>` (title, category, text, favorite) + starter pack | None to store; run via chat/generateText | S |
| 22 | Model Arena | **NEW** | Tools tile "Arena" | `arenaRuns` optional session-only v1 | Text ×2 providers in parallel (needs both keys; honest single-key state), side-by-side, copy/save winner | M |
| 23 | AI Image Studio Pro | **UPGRADE** ImageStudioScreen (placeholder → real, wiring existing `Ai.generateImage`) | Tools tile "AI Image" (existing) | Save results to Assets + `filesDir/generated/`; preset/aspect in prompt | Image: style presets, aspect chips (prompt-level; provider size param where supported), batch 1–4 sequential | M |
| 24 | Thumbnail Generator | **NEW** (mode inside Image Studio Pro, not a separate engine) | Image Studio preset + Tools tile "Thumbnail" deep-linking to that preset | Assets | Image + AI title-text suggestions; 16:9 | S (after #23) |
| 25 | Product Photo Enhancer | **UPGRADE** Fashion/ImageStudio/Assets (one "Enhance" mode, not a 3rd studio) | Assets item action + Image Studio mode | Assets (before/after pair) | Image edit via Gemini image model with reference photo; honest capability note (not FASHN try-on) | M |
| 26 | Voice Note to Content | **NEW** | Create tab + Tools tile "Voice" | Transcript → Draft/caption/snippet | Speech-to-text (§6) then text tools | M |
| 27 | Video Script Writer | **NEW** | Tools tile "Video Script" | `savedSnippets` (kind=script) or Draft | Text: platform/length chips, scene-by-scene table, hook+CTA | S |
| 28 | AI Cost Tracker | **UPGRADE** Ai.kt + Workspace | Workspace section "AI usage" (above Backup) | `usageLog: List<UsageEntry>` (provider, model, in/out tokens, est. cost, feature, ts); capture `usageMetadata`/`usage` in Ai.kt | None; price table bundled + editable, labelled estimate | M |
| 29 | Brand Voice Trainer | **UPGRADE** Brands + Rules | Brands screen per-brand "Voice" section | Extend `Brand`: `voiceSamples: List<String>`, `voiceSummary: String`, `audience`, `toneWords` | Text: summarise samples → summary injected into every AI prompt alongside rules | M |
| 30 | Automation Recipes | **UPGRADE** AutomationScreen (fixed toggles → real recipes) | Modules tile "Automation" (existing) | `recipes: List<Recipe>` (trigger type, schedule, action, enabled, lastRun); migrate 4 toggles | Actions call existing generators; local scheduling (§6), approval gate respected | L |

**Counts: 20 NEW · 10 UPGRADE · 0 already-exists.** Nothing on the list is
fully shipped today; the 10 upgrades extend existing screens/models so no
parallel duplicates are created (one Calendar, one Hashtag screen, one
Caption bank, one Image Studio, one Automation, one SEO screen).

Anti-duplicate rules while building:
- All "save this text" features write to **one** `savedSnippets` store with a
  `kind` field — no per-tool saved lists (Captions keep their existing store
  and gain fields; hooks/replies/DM/ads/email/WhatsApp/scripts/meta share
  snippets).
- All text generators share **one scaffold composable** (inputs → chips →
  generate → result cards with Copy/Save/Use) — only prompt + fields differ.
- Image features (#23/#24/#25) are **modes of one Image Studio**, sharing
  generate/save-to-Assets code with Blog Writer images.
- Voice (#29) feeds prompts; Rules stay as hard constraints — summary +
  rules both injected, neither replaces the other.

---

## 3. Phasing

### v0.5.0 — "Create faster" (highest daily value, zero new permissions/deps)
Shared AI-tool scaffold + navigation rework (§4) land first, then:
**#1 Repurpose, #2 Hooks, #6 Replies, #7 DM Scripts, #9 Hashtag Bank,
#10 Caption Bank Pro, #13 Ad Copy, #15 Email, #16 WhatsApp, #21 Prompt
Library, #27 Video Script, #29 Brand Voice.**
Rationale: pure `generateText` + local storage; every tool is S/M on the
shared scaffold; banks/library make outputs reusable; brand voice improves
*every* existing generator immediately. No backend, no permissions, no new
deps. This is the release a social media manager feels daily.

### v0.6.0 — "Plan & sell" (operations/marketing)
**#3 Calendar Pro, #4 Bulk Schedule + CSV, #5 Post Preview, #8 Trends,
#11 SEO Toolkit, #12 Keyword Planner, #14 Landing Page, #17 UTM + QR,
#18 Competitors, #19 Reports, #20 Invoices.**
Rationale: planning/billing layer on top of v0.5 content; introduces file
import (CSV) and export (report/invoice) and QR — all doable on-device
(§6). Preview makes Composer trustworthy before direct posting exists.

### v0.8.0 — "AI power" (media + automation) — moved from v0.7.0
**#22 Model Arena, #23 Image Studio Pro, #24 Thumbnails, #25 Product
Enhancer, #26 Voice to Content, #28 Cost Tracker, #30 Automation Recipes.**
Rationale: image/voice/arena need the most care (provider variance, mic
permission, parallel calls); cost tracker should instrument Ai.kt once all
callers exist; automation last because recipes orchestrate the tools built
in v0.5–0.6 and need notification/scheduling decisions (§6). Direct social
API posting (backend OAuth) remains its own separate phase after this.

Each release: versionName bump (0.5.0/0.6.0/0.7.0 user changes/0.8.0), versionCode +1,
`DigitalRoom_V<version>.apk`, GitHub release + PC sync, README/DESIGN_SYSTEM
updated, tests green before ship.

---

## 4. Navigation plan (30+ features, no clutter)

Keep 5-tab floating pill nav unchanged. Organise by **categories + search**,
not more tabs:

- **Home**: hero + bento unchanged. Tools/Modules tile grids become
  **"Favourites" (user-pinned, max 8) + "All tools" tile** — Home stays one
  screen. Long-press a tile anywhere to pin/unpin (`pinnedTools: List<String>`).
- **Create tab** becomes the full catalogue: search field at top, then
  category sections with 4-col tile grids:
  - *Social*: Caption Gen, Hooks, Hashtags (+Bank), Composer, Calendar,
    Bulk Schedule, Preview, Replies, DM Scripts, Trends
  - *Content*: Blog Writer, Repurpose, Video Script, Email, WhatsApp,
    Landing Page, Voice, Drafts, Templates
  - *Marketing*: Ad Copy, SEO Toolkit, Keywords, UTM Links, Competitors,
    Reports, Invoices, Campaign
  - *AI Studio*: AI Image (+Thumbnail/Enhance modes), Fashion, Prompt
    Library, Model Arena, Ask DigiRoom AI
  - *Manage* (Modules): Brands (+Voice), Rules, Websites, Assets,
    Automation, Analytics, Workspace
- **Search**: filters tiles by name/keyword (each tool registers
  `id, title, icon, category, keywords, route` in one `ToolRegistry` list;
  Home favourites, Create catalogue and search all render from it — adding
  a feature = one registry entry + one screen).
- Tile style unchanged: charcoal tile, lime icon in charcoal-soft circle,
  12sp semibold white label, radius 22. Category headers white on black /
  ink on off-white per surface.
- Chat popup button stays; Prompt Library "Use" and Arena can hand off to it.

Implementation note: `Sub` sealed routes grow by ~20 entries — fine. Split
MainActivity.kt by feature files (`ui/tools/…`, `ui/social/…`) during v0.5
scaffold work before it passes ~4k lines; keep one module.

---

## 5. Data & persistence

New AppData fields (all defaulted; old JSON and old backups decode fine —
same pattern as `savedCaptions`/`socialAccounts` additions):

```kotlin
val savedSnippets: List<Snippet> = emptyList()   // kind: hook|reply|dm|ad|email|whatsapp|script|meta|faq
val hashtagSets: List<HashtagSet> = emptyList()
val prompts: List<PromptItem> = emptyList()      // + bundled starter pack merged on first run
val trends: List<TrendNote> = emptyList()
val keywordPlans: List<KeywordPlan> = emptyList()
val competitors: List<Competitor> = emptyList()
val utmLinks: List<UtmLink> = emptyList()
val invoices: List<Invoice> = emptyList()
val usageLog: List<UsageEntry> = emptyList()     // cap at e.g. 500 entries, oldest dropped
val recipes: List<Recipe> = emptyList()
val pinnedTools: List<String> = emptyList()
```
Extended existing models (new fields with defaults):
`SavedCaption(category="", favorite=false, useCount=0)`,
`Brand(voiceSamples=[], voiceSummary="", audience="", toneWords="")`,
`Post` unchanged (bulk/preview need nothing), `automation` map kept for
back-compat, migrated into recipes on first v0.7 launch.

Rules:
- Every new list: encode/decode in Store.kt + round-trip test; **backup
  includes everything automatically** since backup wraps `encode(AppData)`
  — verify import summary counts mention new collections.
- Brand scoping: snippets/sets/trends/competitors carry `brandId` like
  captions/accounts; global items (prompts, UTM, invoices) may omit it.
- Generated images: files in `filesDir/generated/`, referenced from Assets
  (paths not embedded in backup — same honest limitation as draft images).
- No schema version field needed while decode-defaults pattern holds;
  add `"schema": 2` to backup wrapper in v0.5 for future migrations.

---

## 6. Backend / permissions / new dependencies — flagged items

| Need | Feature | Approach with existing stack |
|---|---|---|
| Voice input | #26 | Android `SpeechRecognizer` (built-in, no dep) + `RECORD_AUDIO` permission with rationale; fallback: system voice-typing in any text field (zero permission). No audio leaves device except recognizer service. Whisper API optional later via user's OpenAI key. |
| QR code | #17 | Generate QR bitmap manually is ~200 lines; prefer **one small dep** `com.google.zxing:core` (pure Java, no transitive deps) — or draw with Canvas from a minimal encoder. Decide at build; ZXing core is the pragmatic choice. |
| PDF export | #19 #20 | Android `PdfDocument` API (built-in, no dep) drawing Compose-like layout on canvas; share via FileProvider (already configured). HTML/text export as fallback. |
| CSV import | #4 | OpenDocument + hand-rolled CSV parser (quoted fields) + unit tests; template CSV export via CreateDocument. No dep. |
| Notifications | #30, scheduled-post reminders | `POST_NOTIFICATIONS` (Android 13+) + NotificationManager; ask only when first recipe/reminder enabled. |
| Background scheduling | #30 | `WorkManager` would be a new dep (`androidx.work:work-runtime-ktx`) — justified only here; alternative AlarmManager + receiver (no dep, more code, exact-alarm permission issues on Android 14+). **Recommend WorkManager** in v0.7; recipes run when phone is on — honest copy, server scheduler remains backend phase. |
| Token/cost data | #28 | Parse `usageMetadata` (Gemini) / `usage` (OpenAI) already in responses; bundled price table (per-1M tokens, editable in Workspace, labelled estimate — prices change). |
| Image aspect/batch | #23–25 | Prompt-level aspect + provider size params where supported (`gpt-image-1` size; Gemini prompt); batch = sequential calls with progress + partial-failure honesty (same pattern as Blog Writer images). |
| Competitor data | #18 | **No scraping** (ToS/legal). User-entered notes/handles only; AI analyses what user provides. |
| Search volume | #12 | No fake numbers. AI cluster/intent suggestions labelled as such; real volume needs a paid API/backend later. |
| Best-time | #3 | Static platform guidance table labelled "general guidance", plus user's own queue shown; no invented per-account analytics. |
| Direct posting/analytics | — | Unchanged: backend OAuth phase (SOCIAL_MEDIA_INTEGRATIONS.md), not in v0.5–0.7. |

New deps total across all three releases: **at most 2** (ZXing core,
WorkManager), each isolated to one feature. Everything else is platform
APIs + existing stack.

---

## 7. Testing plan

Per release, before build:
- **Unit (existing JUnit + org.json setup)**: Store round-trip for every new
  field/model; old-JSON (v0.4.1 fixture) decode; backup encode/decode with
  new collections; prompt builders contain brand voice + rules; parsers
  (repurpose sections, hooks, ad sets, FAQ schema JSON validity); CSV parser
  (quoted commas, bad rows skipped with count); UTM builder encoding; invoice
  totals/tax rounding; usage cost math; recipe next-run calculation;
  hashtag/caption bank search/filter.
- **Build**: `testDebugUnitTest assembleRelease`, verify APK version,
  signing cert unchanged, size sane.
- **Manual on device (user screenshot loop)**: Home favourites, Create
  search/categories, each new tool with a real key (generate → copy → save →
  reuse), no-key honest states, backup export→import after upgrade,
  update-over-install from previous version with data intact.
- **Regression**: caption/hashtag/composer/calendar/blog flows untouched by
  scaffold refactor — same routes, same saved data.

---

## 8. Summary

- **20 new, 10 upgrades, 0 duplicates/already-exists.**
- v0.5.0 Create faster (12) → v0.6.0 Plan & sell (11) → v0.7.0 user-requested fixes/providers/social settings → v0.8.0 AI power (7).
- One tool registry + categories + search + pinned favourites keeps 40+
  destinations navigable in the existing 5-tab shell.
- One snippets store + one AI-tool scaffold + one Image Studio prevent
  duplicate code and duplicate UI.
- ≤2 new dependencies total; no backend required for any of the 30.
