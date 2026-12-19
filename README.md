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
  AI using the selected template + your writing rules.
- **Writing Rules Engine** — brand/global/SEO/platform rules with toggles,
  applied to every AI generation.
- **Hashtag Generator** (Home → Tools) — paste a caption, AI returns
  6 variations × exactly 5 hashtags, numbered, each with Copy / Use-in-caption.
- **AI providers (BYOK)** — paste your Gemini / OpenAI / Replicate key,
  **Test API**, **Load models** from the provider, select your model from a
  dropdown (or type it manually). FASHN key field for fashion try-on.
- **Fashion Studio / Image Studio** — pick model + garment photos; generation
  runs through your provider key/backend (no fake results, ever).
- **WordPress publishing** — Settings → Website → WordPress → Add Website
  (site URL, username, WordPress **Application Password**), test connection,
  then publish articles from Content Studio to a selected site (Draft or live,
  with confirm dialog).
- **Social Composer + Calendar + Approvals** — caption, platform chips
  (Instagram, Facebook, Threads, LinkedIn, Pinterest, TikTok, YouTube, X),
  date/time scheduling, approval queue. Publishing modes: Manual / Approval /
  Automatic.
- **Brands, Automation, Assets** — brand kit colours, workflow toggles with an
  approval gate, image asset library.
- **Anime UI** — yellow / black / white, thick outlines, sticker chips, hard
  shadows. **Light / Dark / System** themes.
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
