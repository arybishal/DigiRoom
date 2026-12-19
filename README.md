# DigitalRoom ✦

**One room for your whole marketing.** DigitalRoom is an AI digital marketing
hub for Android: create content in your own voice, generate images and fashion
try-on photos, publish to WordPress and social media, schedule everything on
one calendar, and see what worked — with your own AI keys (BYOK), your brands,
and approval before anything goes live.

> **Suggested GitHub repo description:**
> AI digital marketing hub for Android — content studio with writing rules,
> hashtag generator, fashion try-on, WordPress publishing, scheduling &
> approvals. BYOK (Gemini/OpenAI), anime UI, auto-updates via GitHub Releases.
>
> **Suggested topics:** `android` `kotlin` `jetpack-compose` `ai`
> `digital-marketing` `content-creation` `wordpress` `social-media`
> `byok` `gemini` `openai`

## Features

- **Dashboard** — brand switcher (multiple brands, isolated), today's queue,
  approvals waiting, next post.
- **AI Content Studio** — drafts saved on-device; **multiple article
  templates** you add/edit, selected from a dropdown (ships with an
  "Expert Blog Writer" template: 1,500–2,500 words, no academic words, no
  fabricated stats/experience, trade-offs, FAQs, natural SEO). Generate with
  AI using the selected template + your writing rules. New-blog flow: Topic,
  Core Question, **connected-website dropdown** (only your WordPress sites),
  Primary Keyword, optional **featured image** + **in-article media**
  (tick + count 1–6) — "Create blog brief & draft" generates the complete
  article and images together (Gemini/OpenAI image models, your key);
  publishing uploads the images to WordPress and sets the featured image.
- **Writing Rules Engine** — brand/global/SEO/platform rules with toggles,
  applied to every AI generation.
- **Ask DigiRoom AI** — floating chat button opens an AI chat popup about the app and marketing (your own API key/model).
- **Caption Generator** (Tools, above Hashtag Generator) — topic + platform +
  tone → 6 caption variations; copying a caption **auto-saves** it to Saved
  Captions for later (copy again / use in Social Composer / delete).
- **Hashtag Generator + Hashtag Bank** — paste a caption, AI returns
  6 variations × exactly 5 hashtags; save named sets to the bank and reuse.
- **Create faster tools (v0.5)** — Repurpose Engine (one post → carousel,
  Reel script, TikTok hooks, X thread, LinkedIn), Hook Generator, Comment
  Reply Assistant, DM Scripts, Ad Copy (Facebook/Google A/B sets), Email
  Campaign Writer (10 subject lines + body), WhatsApp Broadcast Writer,
  Video Script Writer and a Prompt Library (starter pack + your prompts,
  run in-app). Copying any result auto-saves it.
- **Caption Bank Pro** — search, categories, favourites and use counts.
- **Brand Voice** — paste sample posts in Brands; AI learns your style and
  every generator writes in that voice.
- **Tool catalogue** — Create tab with search + categories; long-press a
  tile to pin it to Home favourites (max 8).
- **Plan & sell tools (v0.6)** — Calendar Pro (month/week/list views +
  best-time guidance), Bulk Schedule (CSV import or one-caption-per-line
  queue), Post Preview (Instagram/Facebook/TikTok mockups in Composer and
  Calendar), Trend Tracker (save trends → AI content ideas), SEO Toolkit
  (meta titles/descriptions, FAQ schema JSON-LD, internal-link ideas from
  your real drafts), Keyword Planner (clusters + intent, no invented
  search volume), Landing Page Copy (save as draft), UTM Link Builder +
  QR code, Competitor Tracker (gap analysis from your own notes — no
  scraping), Client Reports (real activity counts, share text/PDF) and
  Invoice/Quotation Maker (tax/discount totals, PDF share).
- **AI providers (BYOK)** — collapsible provider cards in Workspace: tap to
  open, paste your Gemini / OpenAI / Replicate key, **Save key** (models load
  automatically, latest 8 shown), pick a model and the card closes itself.
  **Test API** and manual model entry included. FASHN key field for fashion
  try-on. Connected status is shown on each collapsed card.
- **Fashion Studio / Image Studio** — pick model + garment photos; generation
  runs through your provider key/backend (no fake results, ever).
- **WordPress publishing** — Settings → Website → WordPress → Add Website
  (site URL, username, WordPress **Application Password**), test connection,
  then publish articles from Content Studio to a selected site (Draft or live,
  with confirm dialog).
- **Social Composer + Calendar + Approvals** — **Add account** for multiple
  accounts (Instagram, Facebook, TikTok, YouTube, Threads, LinkedIn,
  Pinterest, X), multi-select where to post, caption + photo/video upload,
  **Post now** (share sheet into the platform app) or **Schedule** (Calendar
  queue), approval queue, and in-app **How to connect accounts** guides per
  platform. Direct API posting arrives with the backend OAuth phase — see
  [docs-v2/SOCIAL_MEDIA_INTEGRATIONS.md](docs-v2/SOCIAL_MEDIA_INTEGRATIONS.md).
  Publishing modes: Manual / Approval / Automatic.
- **Brands, Automation, Assets** — brand kit colours, workflow toggles with an
  approval gate, image asset library.
- **Lime / black / off-white UI** (design system v3.0) — Plus Jakarta Sans,
  borderless rounded bento cards, lime hero metric card, floating dark pill
  navigation with a lime active pill, circular icon buttons.
  **Light / Dark / System** themes.
- **Auto-update** — checks GitHub Releases on launch, shows the new version's
  feature list, downloads and installs over the old app (no uninstall, no
  data loss). See [UPDATE_GUIDE.md](UPDATE_GUIDE.md).

## Install / update

1. Download `DigitalRoom.apk` from the
   [latest release](https://github.com/arybishal/DigiRoom/releases/latest).
2. Install it (allow "install unknown apps" if Android asks).
3. Future versions: the app detects them automatically and offers the update
   in-app. You can also check manually: Workspace → App updates →
   **Check for updates**.

> Note: v0.3.0 introduced permanent release signing. If you had an older
> debug build installed, uninstall it once before installing v0.3.0; after
> that, updates install over the top.

## Screenshots / mockup

Design mockup (12 Android screens + web dashboard) is in
[`mockup-digitalroom/index.html`](mockup-digitalroom/index.html) — open it in a
browser. Product blueprint documents are in [`docs-v2/`](docs-v2/).

## Build from source

Requires JDK 17 and Android SDK (platform 35, build-tools 35.0.0).

```bash
cd android
./gradlew assembleRelease   # or assembleDebug
```

Release APK: `android/app/build/outputs/apk/release/app-release.apk`.
Release signing reads `keystore/keystore.properties` if present (git-ignored,
never committed); without it, the release build falls back to debug signing so
a fresh clone still builds — but only the official keystore produces APKs
that update over previous releases.

## Tech stack

- **Android:** Kotlin, Jetpack Compose (Material 3), single module,
  minSdk 26 / targetSdk 35, DataStore persistence, Coil images.
- **Backend (in progress):** FastAPI + PostgreSQL/Redis/S3 design
  (`backend/`, see `docs-v2/`), shared by Android and the future web app.
- **Web (planned):** Next.js + TypeScript (`web/` prototype included).
- **AI (BYOK):** Google Gemini, OpenAI, FASHN AI (virtual try-on), Replicate.
- **Integrations:** WordPress REST API (Application Passwords); social
  platforms per official APIs (see blueprint for review/audit gates).

## Roadmap

1. ✅ Product Blueprint V2 (`docs-v2/`)
2. ✅ Core platform: Android app, brands, assets, templates, WordPress publish,
   hashtag generator, auto-update
3. AI Creative & Content Engine: full backend, image generation, fashion
   try-on generation end-to-end
4. Marketing Operations: social publishing, calendar engine, SEO studio
   (Search Console), campaigns, analytics
5. Web app, automation workflows, team collaboration, production hardening

## Honest limitations

- AI generation and WordPress publishing call the real APIs with your own
  keys/site; they need a valid key / Application Password to work.
- Social publishing and live analytics need the backend plus platform app
  reviews (Meta, TikTok, LinkedIn…) — the app shows honest empty states
  instead of fake numbers.
- API keys and WordPress Application Passwords are stored in app-private
  on-device storage in this build; encrypted storage + backend vault are
  planned before public release. Never share keys in chat/issues.
- Android always asks you to tap **Install** for an update (silent install is
  Play-Store-only).
