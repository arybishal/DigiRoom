# Module Specifications — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · Conventions: **Phase** = roadmap step delivering the module (2 Core, 3 Creative, 4 Operations, 5 Web/Automation/Production). Permissions reference workspace roles (Owner/Admin/Editor/Viewer) and brand roles; detail in [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md). Capability claims follow `../research/` notes; UNVERIFIED items are labelled.

---

## Module 01 — Dashboard · Phase 2 shell, data completes Phases 4–5

**Purpose:** One-glance, role- and brand-aware command centre.
**Features:** marketing overview (scheduled today/week, pending approvals, campaign status, connected integrations health, AI usage summary), recent activity feed, recent content/generations, upcoming publishing queue, important notifications, quick actions (New article, New image, Try-on, New post, Schedule).
**Behaviour:** scoped to active workspace + selected brand (or all-brands aggregate for Owner/Admin); Viewer sees read-only; widgets hide when their module has no data yet (honest empty states, no fake numbers); every widget deep-links to its module; integration health shows token-expiry warnings.
**States:** loading skeleton, empty (new workspace onboarding checklist), partial-data, error per widget (one failing widget never blanks the screen).
**Permissions:** all roles; actions gated by role. **Dependencies:** all modules (read models), notifications.

## Module 02 — AI Content Studio · Phase 3

**Purpose:** Complete editorial production for every text format.
**Formats:** blog/long-form articles, product descriptions, social captions, ad copy, website/landing copy, email newsletters, press releases, LinkedIn articles; transforms: rewrite, grammar correction, summarise, translate, repurpose (article→captions/thread/email etc.), multi-language generation.
**Editor:** rich-text editor (headings, lists, links, images inline from Asset Library/Image Studio), draft autosave, version history with restore, comments + collaboration (full real-time co-editing PROPOSED Phase 5; comments Phase 3/5), export (Markdown/HTML/DOCX/PDF PROPOSED formats), publish hand-off to WordPress/social/calendar.
**Editorial workflow:** Brief → Generate (rules-compiled) → Edit → Review/approve → Schedule/publish → Measure. Content states: `idea, drafting, in_review, approved, scheduled, published, archived`.
**Generation:** provider/model selectable per generation (BYOK), brand + writing-rules context applied automatically, instruction preview (compiled rules summary, never internal system prompts/secrets), cost estimate labelled, regeneration creates new version, never overwrites silently.
**Permissions:** Editor+ create/edit; approval per workspace policy. **Dependencies:** Rules Engine (03), Provider Manager, Brands (13), Assets (15), WordPress (06)/Social (07) hand-off.

## Module 03 — Custom Writing Rules Engine · Phase 3

**Purpose:** Shared platform capability that makes AI output consistently on-brand without re-prompting.
**Rule categories:** Global, Workspace, Brand, Article, Product Description, SEO, Social Media, Platform-Specific, Language, Campaign.
**Features:** create/edit/activate/deactivate, priority ordering, version history, grouping, assignment to brand/content-type/platform/language/campaign, inheritance across levels, conflict detection + resolution UI, rule testing (sample generation against a test brief), preview of compiled instruction summary before generation.
**Compilation:** deterministic order (global → workspace → brand → content-type → platform → language → campaign → one-off instruction); later levels may narrow/override only where rule type allows; hard constraints (e.g. banned words, required disclaimers) cannot be overridden by lower levels; contradictions are flagged to the user with both rules shown — never silently applied. Full design: [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md).
**Permissions:** Admin+ manage workspace/brand rules; Editors propose. **Dependencies:** Content Studio, SEO, Social, Campaigns, AI orchestration.

## Module 04 — AI Image Studio · Phase 3

**Purpose:** Marketing image production beyond fashion.
**Features:** text-to-image, image-to-image/editing, product photography, ad creatives, social graphics (platform sizes), blog featured + in-article images, background removal/replacement, enhancement, upscaling, variations, aspect ratios + custom dimensions, brand image styles (saved style presets per brand), export, direct WordPress media upload hand-off.
**Provider honesty:** capability matrix per provider/model (sizes, reference images, editing, upscale, background removal) from [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md); UI exposes only supported operations per selected model; Gemini/OpenAI labelled general generation/editing, no preservation guarantees; watermark/licence notes per provider shown where researched (e.g. SynthID).
**States:** queued/running/succeeded/failed/cancelled job lifecycle shared with Fashion Studio. **Dependencies:** Provider Manager, Assets, Brands, WordPress media.

## Module 05 — Fashion Studio · Phase 3 (V1 preserved)

**Purpose:** The original Virtual Try-On Studio, specialised and intact.
**Features:** human model library (multiple references: full/half-body/portrait, consent confirmation required), garment/product library (categories t-shirt…jewelry/other; front/back/side/detail references), virtual try-on, fashion photography generation, product advertising creatives, identity + garment preservation as primary quality goals, multiple variations, before/after compare, batch generation where provider supports it, export.
**Boundaries:** garment try-on is separate from general object editing (Module 04); arbitrary objects are never presented as wearable. FASHN is primary try-on provider; Gemini/OpenAI paths labelled experimental editing; Replicate models per-model vetted (IDM-VTON excluded — non-commercial; p-image-try-on disabled pending licence verification).
**Quality:** fidelity test set + rubric from V1 carried forward; no perfect-preservation promises. **Dependencies:** Provider Manager, Assets, Brands (model/product libraries brand-scoped in V2).

## Module 06 — WordPress Manager · Phase 4

**Purpose:** Reliable multi-site WordPress publishing operation. Major integration priority.
**Connection:** self-hosted sites via core REST API + Application Passwords (HTTPS, WP ≥5.6, dedicated Author/Editor user); connection test = index discovery + `users/me?context=edit` capability preflight with clear warnings for missing `publish_posts`/`upload_files`; WordPress.com/Jetpack OAuth connector is a separate later phase. Credentials encrypted in vault, never shown to clients.
**Features:** multiple sites per brand, posts + pages, categories/tags, media library (upload, alt text, captions), create/edit drafts, publish now, schedule, update published posts, featured + in-article images at chosen positions, SEO metadata **where supported** (core REST cannot promise Yoast/RankMath meta — detect-or-companion-plugin strategy, per-plugin verification), preview, publishing history, failed-publish recovery, external post synchronisation (detect edits made in wp-admin).
**Article workflow:** write in Content Studio → generate/insert images → metadata → choose site → preview (Gutenberg block markup preserved via `content.raw`, never round-tripped through `rendered`) → publish/schedule. Scheduling prefers DigitalRoom-side publish-at-due-time (WP-Cron unreliability); if WordPress `future` status is used, verify after due time and recover missed schedules.
**Limits honesty:** no core rate limit → DigitalRoom imposes per-site politeness limits + backoff; pagination cap 100/page. Detail: [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md).
**Permissions:** Editor+ draft; publish per approval policy. **Dependencies:** Content, Image, Assets, Calendar, Publishing Engine.

## Module 07 — Social Media Manager · Phase 4 (staged by platform review)

**Purpose:** One composer + queue for Instagram, Facebook, LinkedIn, Pinterest, TikTok, YouTube, X, Threads.
**Features:** account connections (OAuth, token vault + refresh jobs), post composer with platform-specific formatting/validation, image/video/carousel publishing where supported, caption + hashtag generation (rules-aware), scheduling via DigitalRoom queue, publishing status with confirmed post IDs, retry, analytics where supported, permission management.
**Per-platform reality (researched):** Meta = one app, three token types, App Review/Business Verification gate, no native IG/Threads scheduling, quota-aware queue, JPEG/ratio media pipeline; LinkedIn Page + TikTok public posting need organisational vetting/audit (interim: personal profile, TikTok draft upload); Pinterest Trial pins invisible until Standard access; X is paid-per-post (link posts ~13×) — cost warning/pass-through; YouTube quota per project shared across users, `publishAt` delegable. Full matrix: [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md).
**Never promised:** personal-profile publishing (Meta), Facebook Groups, IG story stickers, native IG/Threads scheduling, unsupported analytics.
**Permissions:** connect accounts Admin+; compose Editor+; publish per policy. **Dependencies:** Content, Image/Fashion, Assets, Calendar, Publishing Engine, Brands.

## Module 08 — Content Calendar · Phase 4

**Purpose:** Single schedule across WordPress, social and campaigns.
**Features:** month/week/day views, drag-and-drop rescheduling (web; long-press move on Android PROPOSED), WordPress + social schedules unified, campaign timeline overlay, draft management, approval queue, AI content planning (gap detection + suggested slots — suggestions labelled), reminders, timezone handling (UTC storage, IANA timezone preserved and displayed, DST-safe).
**States:** draft/scheduled/awaiting-approval/publishing/published/failed per item, colour + icon (never colour alone). **Dependencies:** Publishing Engine, WordPress, Social, Campaigns, Approvals.

## Module 09 — SEO Studio · Phase 4

**Purpose:** Search optimisation tied to content production.
**Features:** keyword research + clustering, search intent labelling, article optimisation scoring (headings, meta title/description, internal linking suggestions, image alt text), SEO audit (site/content level), content-gap analysis, competitor research hand-off (Module 12), Google Search Console integration (OAuth read-only default; daily snapshot sync; 2–3 day lag and top-rows caps disclosed in UI), sitemap insights where supported.
**Honesty:** keyword volumes/difficulty only from a real data source if connected (PROPOSED provider decision); otherwise AI suggestions labelled as estimates. No ranking guarantees. **Dependencies:** Content, WordPress, Research, Analytics.

## Module 10 — Campaign Manager · Phase 4

**Purpose:** Organise marketing pushes end-to-end.
**Features:** campaign creation, objectives, audience definition, briefs, budget planning (planned vs recorded spend; no ad buying), product association, asset/article/social/ad-creative collections, publishing schedules, UTM link builder + tracking links, campaign analytics, reporting export.
**States:** draft/active/paused/completed/archived. **Dependencies:** Brands, Content, Image/Fashion, Calendar, Analytics, Assets.

## Module 11 — Analytics & Reporting · Phase 5

**Purpose:** Truth-labelled performance picture.
**Features:** website analytics (Search Console + PROPOSED GA4), WordPress performance, social engagement/reach/impressions/clicks/audience growth, campaign metrics, conversion tracking where supported, custom date ranges, AI performance summaries (labelled, source metrics cited), report generation + PDF export.
**Truth labels:** every metric tagged **verified** (platform-reported), **estimated** (modelled/sampled, e.g. some Meta insights), or **unavailable** (with reason: permission, follower threshold, deprecation). Snapshot storage for history beyond platform retention. **Dependencies:** integrations, Campaigns, SEO.

## Module 12 — Research Studio · Phase 4

**Purpose:** Evidence-first research feeding content.
**Features:** website research, competitor analysis, industry research, trending topics, content-gap analysis, keyword opportunities, saved research projects with source references, research→article workflow (brief generated with citations attached).
**Rules:** factual findings keep source links; AI-generated suggestions are visually separated and labelled; no fabricated statistics — unsourced numbers are flagged, not presented as fact. **Dependencies:** SEO, Content, Campaigns.

## Module 13 — Brand Manager · Phase 2

**Purpose:** Multi-brand foundation; isolation boundary for everything.
**Per brand:** identity (name, logo), colours, typography, website(s), brand voice profile, writing rules link, target audience, products, social accounts, WordPress connections, image styles, campaigns, asset collections.
**Rules:** brand contexts never leak into each other (queries, AI context, assets, accounts); brand switcher is explicit; deleting/archiving a brand follows retention policy with export option. **Permissions:** Owner/Admin manage brands; brand-level roles restrict members to assigned brands. **Dependencies:** Workspace/identity, all modules consume brand context.

## Module 14 — Automation Studio · Phase 5

**Purpose:** Workflow engine for repeatable marketing operations.
**Model:** triggers (manual, scheduled, event e.g. new product, webhook PROPOSED), conditions, actions (generate content/image, create captions, request approval, publish, notify, record results), delays, approval steps, retries, execution logs, workflow versioning, permission controls.
**Example:** New Product → Generate Description → Generate Image → Create Captions → Request Approval → Publish → Record Results.
**Safety:** publishing actions execute only under valid user authorisation + configured workflow policy; every run is logged with inputs/outputs; failed steps pause with recovery options, never silently skip approvals. Detail: [MARKETING_AUTOMATION_ARCHITECTURE.md](MARKETING_AUTOMATION_ARCHITECTURE.md).
**Dependencies:** all creation/publishing modules, Approvals, Notifications.

## Module 15 — Asset Library · Phase 2

**Purpose:** One home for every file the operation produces or uploads.
**Features:** images, videos, logos, documents, generated creatives, product images, human model photographs, brand assets; search, filtering (type/brand/campaign/date/source), tags, collections, metadata (dimensions, provider/model, prompt/rules version, licence notes), usage history (where published), deletion + retention policies, signed-URL private access.
**Rules:** human model photos are private assets with consent records; generated assets keep provenance (provider, model, job, cost estimate); deletion warns where asset is used in scheduled/published content. **Dependencies:** Storage, Brands, all studios.

---

## Shared platform capabilities

| Capability | Scope | Phase |
|---|---|---|
| AI Provider Manager (BYOK) | Add/test/discover models/defaults/enable-disable/remove, usage + cost estimates, per-provider errors; keys encrypted, never client-visible | Framework 2, full 3 |
| Prompt Library | Saved prompts/templates per brand/content-type, versioning, sharing within workspace | 3 |
| Notifications | In-app + push (PROPOSED FCM): approvals, publish success/failure, token expiry, automation events | 2 skeleton, 4 full |
| Team Collaboration | Workspace members, roles, invites, comments, activity/audit | 2 foundation, 5 full |
| Client Management | Agency view: clients = brands/workspaces grouping, client approval links (PROPOSED) | 5 |
| Approval Workflows | Content/publishing/automation approvals, records, reminders, escalation PROPOSED | 4 |
| UTM Builder / QR Generator | In Campaign Manager / Asset tools | 4 / optional |
| Optional later | Email marketing, lead management, landing-page builder, ad creative studio, video studio, subtitles, AI voiceover, influencer research, link-in-bio | Post-V2 unless reprioritised |

Prioritisation rationale (value × complexity × external dependency) is in [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) §6.
