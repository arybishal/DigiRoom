# Screen Specifications — DigitalRoom (Blueprint V2)

| Field | Value |
|---|---|
| Version | 2.0 (Blueprint V2) |
| Date | 2026-12-19 |
| Status | Step 1 V2 specification — documentation only; wireframes are ASCII, image areas are labelled placeholders (no fake AI results) |
| Related docs | [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [USER_FLOWS.md](USER_FLOWS.md) |

Conventions: wireframes show Android compact layout unless marked Web. `▦` = image/asset placeholder, `●` = live dot, `[Button]` = pill button, `(chip)` = chip, `─` = hairline. Every screen defines Empty / Loading / Error states; shared patterns are in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) §5.8. **CONFIRMED** vs **PROPOSED** labelling applies throughout.

---

## S1. Onboarding / Workspace creation

Purpose: account → workspace → first brand → first connection → first creation.

```
┌──────────────────────────────┐
│ DigitalRoom                  │
│                              │
│ Your marketing,              │
│ one *room*.                  │
│ Content, creative, fashion,  │
│ publishing, SEO, campaigns.  │
│ ●○○○                         │
│ [ Get started ]              │
│ I already have an account    │
└──────────────────────────────┘
Step 2: Workspace name · role (Solo/Agency/Team)
Step 3: First brand — name, logo ▦, colours, voice
Step 4: Connect one — WordPress / Social / AI key
Step 5: Publishing mode explainer (Manual default)
```
States: Empty n/a. Loading: button spinner, steps disabled. Error: inline field errors; connection failure keeps entered data, offers skip. Accessibility: step progress announced; skip always available.

## S2. Brand / Workspace switcher

```
┌──────────────────────────────┐
│ Switch brand            ✕    │
│ WORKSPACE  Acme Agency  ⌄    │
│ ──────────────────────────── │
│ ▦  Brand A        ✓ Active   │
│ ▦  Brand B                   │
│ ▦  Brand C        (no access)│
│ ──────────────────────────── │
│ + New brand                  │
│ Manage brands · Team         │
└──────────────────────────────┘
```
Rules: only permitted brands selectable; switching re-scopes all tabs and shows confirmation toast naming the brand. Error: brand load failure → retry, current brand unchanged.

## S3. Dashboard (Home)

```
┌──────────────────────────────┐
│ DigitalRoom        ▦ BrandA⌄│
│ Good morning, Bishal         │
│ ──────────────────────────── │
│ 12        4         3        │
│ Scheduled Approvals Campaigns│
│ ──────────────────────────── │
│ Pending approvals (4) Review │
│ ▦ Article · BrandA · WP  ›   │
│ ▦ Post · Instagram · 18:00 › │
│ ──────────────────────────── │
│ Today                        │
│ 10:00 ▦ Reel · TikTok        │
│ 18:00 ▦ Post · Instagram     │
│ ──────────────────────────── │
│ Integrations  ●WP ●IG ○X     │
│ AI usage this month  $— est. │
│ [ + Create ]                 │
│ Home Create Cal Assets Work. │
└──────────────────────────────┘
```
Role/brand-aware: approvers see approvals first; viewers see read-only overview. Empty: onboarding checklist + first-create actions. Loading: skeleton rows. Error: section-level retry, other sections still render.

## S4. Content editor

```
┌──────────────────────────────┐
│ ← Article        Saved 12:04 │
│ BrandA · Blog · Draft        │
│ H1 Title of the article      │
│ Body text …                  │
│ ▦ Featured image  [Replace]  │
│ Alt text: …  Caption: …       │
│ Body text …                  │
│ [+ Insert image] [AI ▾]      │
│ ──────────────────────────── │
│ B I H2 H3 • 1. ❝ 🔗 ▦ ⋯    │
│ 1,240 words · SEO 82 · v7    │
│ [Preview] [Send for approval]│
└──────────────────────────────┘
```
AI menu: Continue, Rewrite, Expand, Summarise, Translate, Repurpose — each shows provider + est. cost. Version history + comments via header icons. Empty: template picker (Blog, Product description, Landing page, Newsletter, Press release, LinkedIn article, Blank). Loading: AI generation inline skeleton paragraphs, cancellable. Error: autosave failure banner "Draft saved on device — will sync"; AI failure keeps text untouched, no charge claim.

## S5. Writing rules settings

```
┌──────────────────────────────┐
│ ← Writing rules     [+ Rule] │
│ (All)(Global)(Brand)(SEO)…   │
│ ──────────────────────────── │
│ Brand voice — friendly  [on] │
│ BRAND · Priority 10 · v3     │
│ No clickbait headlines  [on] │
│ SEO · Priority 20 · v1       │
│ ⚠ Conflict: tone rules       │
│   "formal" vs "friendly"  ›  │
│ ──────────────────────────── │
│ [ Test rules ]               │
│ Preview: summary of active   │
│ rules for Blog · BrandA      │
└──────────────────────────────┘
```
Rule editor: scope, applies-to (brand/content type/platform/language/campaign), priority, instruction text, active switch, version history. Conflict state names both rules + resolution (higher priority wins / edit). Empty: starter rule templates. Error: save failure retains edits.

## S6. AI image generation

```
┌──────────────────────────────┐
│ ← Image Studio               │
│ BrandA · Social graphic      │
│ Prompt                       │
│ ┌──────────────────────────┐ │
│ │ Describe the image…      │ │
│ └──────────────────────────┘ │
│ Style (Brand style)(Photo)…  │
│ Ratio (1:1)(4:5)(16:9)(9:16) │
│ Provider Gemini · Model ⌄    │
│ Preview label · Est. $0.04   │
│ [ Generate ]                 │
│ Recent  ▦ ▦ ▦ ▦              │
└──────────────────────────────┘
```
Modes: Text-to-image, Image-to-image, Background remove/replace, Enhance/Upscale, Variations, Product photography, Ad creative, Blog featured/in-article. Unsupported mode for connected providers → disabled with reason + connect action. Result: save to Assets, send to WordPress media, use in composer. Loading: job stages, leave-and-return. Error: provider message in plain language, retry/regenerate.

## S7. Fashion try-on (preserved V1 module)

```
┌──────────────────────────────┐
│ ← Fashion Studio             │
│ 01 · MODEL      02 · GARMENT │
│ ┌────────┐  +   ┌────────┐   │
│ │ ▦      │      │ ▦      │   │
│ │ Aarushi│      │ Shirt  │   │
│ └────────┘      └────────┘   │
│ Provider FASHN · Try-On Max  │
│ Preview · Est. cost shown    │
│ Quality (High) Ratio (3:4)   │
│ Instruction (optional)       │
│ [ Generate try-on ]          │
└──────────────────────────────┘
Result: before/after compare slider, identity/garment
quality notes, Save / Export / Regenerate / Use in post.
```
Garment try-on separate from object editing (labelled). No connected try-on provider → honest empty state with connect guidance. Consent reminder on model selection. States as V1.

## S8. WordPress post editor

```
┌──────────────────────────────┐
│ ← WordPress post             │
│ Site: brand-a.com      ⌄ ●   │
│ Title …                      │
│ ▦ Featured image [Change]    │
│ Body (from Content Studio)   │
│ ▦ In-article image · pos 3   │
│ Categories (News)(Guides)    │
│ Tags …  Slug …               │
│ SEO title …  Meta desc …     │
│ (Draft)(Schedule)(Publish)    │
│ Mode: Approval required      │
│ [ Preview ] [ Send ]         │
└──────────────────────────────┘
```
SEO fields note plugin limitations where metadata may not sync. Publish states: Draft saved / Scheduled (UTC + local shown) / Publishing / Published with external link / Failed with recovery (retry, open in WP admin). Empty: no site connected → connect flow. Error: auth/permission errors deep-link to Integrations.

## S9. Social composer

```
┌──────────────────────────────┐
│ ← New post        BrandA     │
│ (●IG @branda)(●FB)(○TikTok)  │
│ (○LinkedIn)(○X)(○Threads)    │
│ Caption …            212/2200│
│ [AI caption] [Hashtags]      │
│ ▦ ▦ + Add media              │
│ Preview · Instagram          │
│ ┌──────────────────────────┐ │
│ │ ▦  caption preview…      │ │
│ └──────────────────────────┘ │
│ ⚠ X link post est. $0.20     │
│ When (Now)(Schedule)(Queue)  │
│ Mode (Manual)(Approval)(Auto)│
│ [ Schedule post ]            │
└──────────────────────────────┘
```
Per-platform counters/specs; unsupported options disabled with reason. TikTok selected → required privacy/consent controls + audit-status notice; unaudited → manual confirmation routing explained. Cost warnings before confirm. Empty: no accounts → connect. Error per platform after publish attempt, others unaffected.

## S10. Content calendar

```
┌──────────────────────────────┐
│ Calendar   BrandA  Asia/Dubai│
│ (Month)(Week)(Day)  [Queue]  │
│ Mo Tu We Th Fr Sa Su         │
│ ── ──  1  2  3  4  5         │
│  6  7  8▦ 9 10 11 12         │
│ 13 14 15 16▦17 18 19         │
│ ──────────────────────────── │
│ Thu 16                       │
│ 10:00 ▦ Reel · TikTok · Sched│
│ 18:00 ▦ Post · IG · Approval │
│ 19:30 ▦ Blog · WP · Draft    │
│ Home Create Cal Assets Work. │
└──────────────────────────────┘
```
Drag-and-drop reschedule + tap-to-reschedule alternative; filters by brand/platform/status/campaign; approval-pending and failed labelled. Empty: "Nothing scheduled — plan with AI" action. Loading: skeleton grid. Error: sync failure banner, cached calendar shown.

## S11. Approval queue

```
┌──────────────────────────────┐
│ ← Approvals (4)              │
│ (All)(WordPress)(Social)     │
│ ──────────────────────────── │
│ ▦ Blog: Spring guide         │
│ BrandA · WP · Fri 10:00      │
│ By Sara · Est. cost $0.12    │
│ [Preview] [Reject] [Approve] │
│ ──────────────────────────── │
│ ▦ Post: Launch teaser        │
│ BrandA · IG+FB · Today 18:00 │
│ [Preview] [Reject] [Approve] │
└──────────────────────────────┘
```
Preview shows full content, platforms, brand, time, cost. Reject/request-changes requires comment. Bulk approve PROPOSED with per-item summary confirmation. Empty: "All caught up". Error: approval action failure keeps item queued.

## S12. Brand management

```
┌──────────────────────────────┐
│ ← Brands            [+ Brand]│
│ ▦ Brand A   Active           │
│   brand-a.com · 3 accounts   │
│ ▦ Brand B                    │
│   brand-b.com · 1 account    │
│ ──────────────────────────── │
│ Brand A settings             │
│ Logo ▦  Colours ■ ■ ■        │
│ Typography · Voice profile   │
│ Audience · Writing rules ›   │
│ Products · Social · WP ›     │
│ Image styles · Assets ›      │
└──────────────────────────────┘
```
Brand isolation: assets/rules/accounts scoped; deleting a brand requires typed confirmation and lists consequences. Empty: create first brand. Error: logo upload validation messages.

## S13. Campaign workspace

```
┌──────────────────────────────┐
│ ← Spring Launch    BrandA    │
│ Objective: Sales · 1–30 Apr  │
│ Budget $500 · Spent $— est.  │
│ ──────────────────────────── │
│ Assets ▦ ▦ ▦   Articles 2    │
│ Social posts 8 · Ads 3       │
│ Schedule ──●────●───●──      │
│ UTM links 4 · Clicks —       │
│ [ + Add content ] [ Report ] │
└──────────────────────────────┘
```
Tabs (web) / sections (Android): Overview, Content, Assets, Schedule, Links, Analytics. Metrics labelled verified/estimated/unavailable. Empty: brief template. Error: partial data labelled.

## S14. Automation workflow builder

```
┌──────────────────────────────┐
│ ← Automation      [New flow] │
│ New product launch      [on] │
│ ● Trigger: New product       │
│ │                            │
│ ○ Generate description (AI)  │
│ ○ Generate image (AI)        │
│ ○ Create captions            │
│ ○ Request approval           │
│ ○ Publish IG + WP            │
│ ○ Record results             │
│ [+ Add step] [Test run]      │
│ Last run: Failed at Publish ›│
└──────────────────────────────┘
```
Step editor: type, conditions, delay, provider/model, approval assignee, retry policy. Publishing steps show mode/policy guardrails; automatic publish requires Admin confirmation. Execution log per run/step. Empty: templates. Error: failed step highlighted with reason + resume/retry.

## S15. Analytics dashboard

```
┌──────────────────────────────┐
│ Analytics  BrandA  Last 28d⌄ │
│ ──────────────────────────── │
│ Reach        Clicks   Growth │
│ 128.4k       4,210    +6.2%  │
│ Verified     Verified Est.   │
│ ──────────────────────────── │
│ Engagement        ╱╲  ─ ─    │
│ ── Verified  - - Estimated   │
│ ──────────────────────────── │
│ By platform                  │
│ Instagram  …  WordPress  …    │
│ TikTok: Not available via API│
│ [ Export PDF report ]        │
└──────────────────────────────┘
```
Verified/estimated/unavailable visually distinct per DESIGN_SYSTEM §8; chart text summary + table alternative. Empty: connect analytics sources. Loading: skeleton KPIs. Error: per-source failure, others render.

## S16. Integrations settings

```
┌──────────────────────────────┐
│ ← Integrations               │
│ AI PROVIDERS                 │
│ FASHN      ● Connected  ›    │
│ Gemini     ● Connected  ›    │
│ OpenAI     ○ Not connected › │
│ WORDPRESS                    │
│ brand-a.com ● Connected  ›   │
│ SOCIAL                       │
│ Instagram  ● @branda     ›   │
│ TikTok     ⚠ Audit pending › │
│ X          ○ Credits req.  › │
│ Search Console ● Connected › │
└──────────────────────────────┘
```
Detail screen per integration: account, permissions granted, health, last sync, reconnect/disconnect, capability list with honest limitations, least-privilege explanation. Keys/tokens never displayed after save. Empty/error states per row.

## S17. Asset library

```
┌──────────────────────────────┐
│ Assets   BrandA      ⌕  [⇪]  │
│ (All)(Images)(Video)(Logos)  │
│ (Documents)(Creatives)       │
│ ▦ ▦ ▦                        │
│ ▦ ▦ ▦                        │
│ ▦ ▦ ▦                        │
│ Collections: Spring · Brand  │
│ Home Create Cal Assets Work. │
└──────────────────────────────┘
```
Search/filter by tag, type, source (uploaded/generated), usage ("used in 3 posts"). Detail: metadata, variants, download, delete with usage warning, retention info. Empty: upload/generate actions. Loading: skeleton grid. Error: upload failures listed with retry.

## 18. Screen × state coverage (CONFIRMED requirement)

| Screen | Empty | Loading | Error | Offline |
|---|---|---|---|---|
| S1 Onboarding | n/a | ✓ | ✓ inline | ✓ resume |
| S2 Switcher | ✓ create | ✓ | ✓ retry | ✓ cached |
| S3 Dashboard | ✓ checklist | ✓ skeleton | ✓ per-section | ✓ cached |
| S4 Editor | ✓ templates | ✓ AI inline | ✓ autosave banner | ✓ local draft |
| S5 Rules | ✓ templates | ✓ | ✓ conflict/save | ✓ cached |
| S6 Image | ✓ connect | ✓ job stages | ✓ provider | ✓ queue |
| S7 Fashion | ✓ connect | ✓ job stages | ✓ provider | ✓ queue |
| S8 WordPress | ✓ connect site | ✓ sync | ✓ auth/publish | ✓ draft local |
| S9 Composer | ✓ connect acct | ✓ media upload | ✓ per-platform | ✓ draft local |
| S10 Calendar | ✓ plan action | ✓ skeleton | ✓ sync banner | ✓ cached |
| S11 Approvals | ✓ caught up | ✓ | ✓ action retry | ✓ cached list |
| S12 Brands | ✓ create | ✓ | ✓ upload | ✓ cached |
| S13 Campaign | ✓ brief | ✓ | ✓ partial data | ✓ cached |
| S14 Automation | ✓ templates | ✓ run log | ✓ step failure | ✓ view only |
| S15 Analytics | ✓ connect | ✓ skeleton | ✓ per-source | ✓ last snapshot |
| S16 Integrations | ✓ connect | ✓ health check | ✓ per-row | ✓ last status |
| S17 Assets | ✓ upload | ✓ skeleton | ✓ upload retry | ✓ cached thumbs |

Web layouts reuse these screens with sidebar navigation, multi-pane detail and tables per [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) §2.3; no separate web-only feature set except PROPOSED automation canvas and command palette.
