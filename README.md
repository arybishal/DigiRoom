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

## v0.9.1

- **Originality checker** — on-device MiniLM semantic similarity for
  plagiarism/originality checks (no text leaves the phone for the local pass).
- **Template fullscreen preview** — every template gallery (invoice, CV,
  landing, document library, job tracker) opens a fullscreen preview with a
  demo-data toggle, "Use template", demo autofill and AI fill of the whole
  document/invoice (your key; Workspace shortcut when no key is set).
- **Smoothness & size** — keyed lazy lists, deferred heavy work, and R8
  minify/shrink-resources on release builds for a smaller, faster APK.
- **AI Tools category** — the old AI Studio tools moved here (same tool ids,
  favourites kept) plus 15 new tools: Image to Prompt (photo → exact prompt
  with Midjourney/SD/Flux/DALL-E variants, vision via your default provider),
  Prompt Writer/Enhancer, Negative Prompt, Script Writer (full YouTube/ad
  script), AI Series Writer, Character Sheet, Storyboard, Logo Prompt,
  Thumbnail Prompt, Product Photo Prompt, AI Video Prompt (Runway/Kling/
  Pika), Voiceover Script, Prompt Translator (Nepali idea → English prompt),
  System Prompt Builder and Chatbot Persona Builder. Samples in every tool;
  copy auto-saves, prompt outputs save to the Prompt Library.
- **Design makers + more tools** — new **Design** category: Meme Generator,
  Quote Image Maker, Festival Poster (Dashain/Tihar/Eid/Christmas/New Year),
  Menu Maker, Price List Maker, ID Card Maker and Invitation Maker
  (wedding/birthday/baby shower/office), each with 10 templates, fullscreen
  preview + demo autofill, photo/logo upload, manual PNG/PDF download and
  "Generate with AI". Plus Photo Restoration Prompt (AI Tools), YouTube
  Chapter Generator, Podcast Notes, Meeting Agenda, Daily Planner with
  reminder, Water Tracker, Unit Price Compare, Loan vs Rent calculator and
  Nepali Calendar BS⇄AD converter (BS 2079–2086) with festival countdown.
- **Bulk Background Remover** — many photos at once with one model +
  background/shadow/e-commerce preset, queue progress + cancel, per-photo
  save/share, Save All and ZIP export (MODNet recommended for bulk; BEN2 is
  slow/heavy per photo).
- **Theme** — Workspace → Appearance: Light / Dark / System (existing users keep Light, new installs follow System). Dark is a proper near-black theme; documents/templates/PDFs stay paper-white as designed.
- **Security hardening** — encrypted on-device storage for keys/secrets and
  the fixes in `docs-v2/SECURITY_AUDIT_V091.md`.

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
- **Tool catalogue** — Create tab with global search + categories by
  platform/purpose (Social Media, Instagram, Facebook, WhatsApp, YouTube,
  TikTok, WordPress, Content, Marketing, Business, AI Studio, Job,
  Calculators, Converters, Developer Tools, Text Tools, SEO Tools,
  PDF Tools, Manage; empty categories hidden, header shows tool count);
  tap the heart
  at the top of any tool (or long-press its tile) to favourite it — Home's
  "Favourite tools" section near the top shows only your favourites (max 8).
- **Plan & sell tools (v0.6)** — Calendar Pro (month/week/list views +
  best-time guidance), Bulk Schedule (CSV import or one-caption-per-line
  queue), Post Preview (Instagram/Facebook/TikTok mockups in Composer and
  Calendar), Trend Tracker (Find Trends: pick a country → live Google
  Trends list, filter by niche, save trends → AI content ideas; AI niche
  ideas labelled as ideas, not live data), SEO Toolkit
  (meta titles/descriptions, FAQ schema JSON-LD, internal-link ideas from
  your real drafts), Keyword Planner (clusters + intent, no invented
  search volume), Landing Page (12 ready templates — product launch, e-commerce, lead magnet, webinar, app, agency, restaurant, course, coming soon, sale, WhatsApp order, portfolio — select, edit sections, AI fill/rewrite, copy/draft/single-file HTML export/WordPress draft, duplicate & save your own templates; AI Writer mode kept), UTM Link Builder +
  QR code, Competitor Tracker (gap analysis from your own notes — no
  scraping), Client Reports (real activity counts, share text/PDF) and
  Invoice/Quotation Maker Pro (7 templates with styled PDF, saved clients & services, business profile with logo/payment details, AI quick create, duplicate/recurring monthly, shipping, partial payment + balance due, due date/overdue).
- **AI providers (BYOK)** — collapsible provider cards in Workspace: tap to
  open, paste your Gemini / OpenAI / **Groq / OpenRouter / OpenCode (Zen) / TokenRouter** /
  Replicate key, **Save key** (models load
  automatically, latest 15 shown), pick a model and the card closes itself.
  **Test API** and manual model entry included. FASHN key field for fashion
  try-on. Connected status is shown on each collapsed card.
- **Fashion Studio / Image Studio** — pick model + garment photos; generation
  runs through your provider key/backend (no fake results, ever).
- **WordPress publishing** — Settings → Website → WordPress → Add Website
  (site URL, username, WordPress **Application Password**), test connection,
  then publish articles from Content Studio to a selected site (Draft or live,
  with confirm dialog).
- **Social accounts (Workspace settings only, v0.7)** — connect Instagram,
  Facebook, TikTok, YouTube, Threads, LinkedIn, Pinterest and X with their
  **real API credentials** (Page ID + token, IG ID + token, OAuth refresh
  token, API keys…), per-platform forms with required-field validation and a
  read-only **Test connection**. Username alone never counts as connected;
  old username-only accounts show **Setup incomplete** until credentials are
  added. Step-by-step **How to connect** guides live with the accounts.
- **Social Composer + Calendar + Approvals** — post/schedule only: pick
  connected accounts (platform icons shown), caption with **AI generate /
  improve / hashtags**, photo/video upload, per-platform CTA options
  (Facebook link + CTA button, Instagram first comment, TikTok
  title/privacy/duet/stitch, YouTube title/description/tags/visibility, X
  link, LinkedIn link, Pinterest title/link, Threads reply control),
  **Post now** or **Schedule**. Facebook Page text/link posts publish
  directly by API; other platforms use the share sheet until their
  media-upload + backend OAuth phase — see
  [docs-v2/SOCIAL_MEDIA_INTEGRATIONS.md](docs-v2/SOCIAL_MEDIA_INTEGRATIONS.md).
  Publishing modes: Manual / Approval / Automatic.
- **Back button** — one step back through screens, tab → Home, Home → exit.
- **Background Remover (v0.7, models v0.8.1)** — Tools → AI Studio: pick a
  photo and download one of 3 models — MODNet (~6.3 MB,
  portraits, Apache-2.0), ORMBG (~42.3 MB, products, Apache-2.0) or BEN2
  (~208.9 MB, fine detail, MIT) ONNX models from Hugging Face; models run
  100% on-device via ONNX Runtime, work offline after download, and can be
  deleted in Manage Cache. After removal an **editor** opens: change the
  background (transparent, e-commerce white, studio gradients, custom color,
  or an AI-generated scene — Studio/Office/Outdoor/Cafe/Luxury/Nature/Custom
  with an editable auto-written prompt, using your Gemini/OpenAI key), add a
  **realistic shadow** generated from the subject shape (Contact/Floor/Drop,
  intensity/softness/offset sliders), or tap **E-commerce mode** for white
  background + soft shadow at 1:1. Export Original/1:1/4:5/9:16, save PNG to
  gallery, share, save to Assets, or send straight to Social Composer.
- **Plagiarism / Originality Check** — in the Article Writer (check before
  save/publish, warns above 30%, never hard-blocks) and as a standalone tool
  (Tools → Content). It compares **only against your own saved drafts &
  posts on this phone**: exact-phrase (5-word n-gram) similarity with
  flagged sentences highlighted, plus an optional **semantic paraphrase
  check** — download the all-MiniLM-L6-v2 quantized ONNX model (~23 MB,
  Apache-2.0, from Hugging Face `Xenova/all-MiniLM-L6-v2`, pinned revision,
  SHA-256 verified) in the Plagiarism Checker; it then runs 100% on-device
  via ONNX Runtime (WordPiece tokenizer + mean-pooled 384-dim embeddings,
  cosine similarity per sentence), works offline, and can be deleted in
  Manage Cache. Without the model, checks fall back to exact-phrase only.
  Neither score searches Google, the web, or a plagiarism database; the
  optional AI analysis is an opinion about generic/copied-sounding phrasing,
  not proof.
- **PDF Tools** — Tools → PDF Tools, fully on-device (PdfBox-Android,
  no upload): PDF Editor hub, Merge, Split (ranges/every page), Extract
  Pages, Delete Pages, Rotate, Reorder, Images to PDF, PDF to Images
  (PNG/JPG), Compress (image recompression, honest before/after size),
  Page Numbers, Watermark, PDF Viewer (previews + metadata), Protect with
  password and Unlock (with the password). Outputs save to
  Download/DigitalRoom, share, or save to Assets. Protected/corrupt PDFs
  show honest errors and ask for the password.
- **Job — CV/Resume Maker + Cover Letter Maker** — Tools → Job: 18
  ATS-friendly CV templates (Classic/Modern ATS, Minimal, Professional,
  Executive, Creative ATS-safe, Fresher, Developer, Designer, Marketing,
  Sales, Healthcare, Finance, Two-column, Compact 1-page…), AI generate a
  full CV from minimal details, AI fill/rewrite per box (summary, skills,
  experience bullets corrected professionally — never invents employers or
  metrics), heuristic ATS keyword check against a pasted job description
  (score, matched/missing keywords, basic checks), multiple CVs
  save/duplicate/delete, styled selectable-text PDF + share text. Cover
  Letter Maker: Formal/Modern/Short templates × tone, matched to a saved
  CV + job description, AI generate/rewrite, save, PDF/share.
- **Calculators & utilities (55 tools)** — curated from primefreetools.com
  (plan: `docs-v2/CALCULATORS_PLAN.md`), all on-device, no duplicates:
  **Calculators** (Percentage, Compound/Simple Interest, Loan EMI, Mortgage,
  SIP, Profit Margin, Discount, GST/VAT, Tip, Salary/Hourly, Overtime, BMI,
  BMR & TDEE, Body Fat, Ideal Weight, Age, Date Difference, Pregnancy Due
  Date with disclaimer, GPA, Pizza/Party, Dog Age), **Converters** (Length,
  Weight, Temperature, Area, Volume, Speed, Data, Currency with manual rate,
  Number Base, Roman Numerals, Time Zone), **Developer Tools** (JSON
  Formatter, JSON ↔ CSV, Base64, URL Encode/Decode, UUID, Password
  Generator, Hash, Regex Tester, Cron Explainer, Color Converter, Slug),
  **Text Tools** (Word Counter, Case Converter, Lorem Ipsum, Remove
  Duplicate Lines, Sort Lines, Find & Replace, Text Diff) and **SEO Tools**
  extras (Keyword Density, Meta Title Width, Robots.txt, LLMS.txt).
- **Workspace = settings only** — AI providers, Social accounts, Websites,
  theme, publishing mode, Backup and App updates. Brands, Writing Rules,
  Approvals, Automation and Hashtag Generator live in Tools (no duplicates).
- **Brands, Automation, Assets** — brand kit colours, workflow toggles with an
  approval gate, image asset library.
- **True minimal UI** (design system v5.0) — white background everywhere,
  black icons and text, black primary buttons, hairline-bordered cards,
  black Home hero, white floating pill navigation with a liquid
  water-bubble animation (Home/Workspace icon-only), equal-width tile
  grids. Always light (dark mode ignored), 120Hz display mode requested.
- **Onboarding** — 4 swipeable showcase slides on first open only.
- **Settings extras** — delete a saved API key per provider, full app
  reset (with backup warning), and an in-app log viewer (last in Settings;
  secrets are never logged).
- **AI power tools (v0.8)** — **Model Arena** (same prompt to two
  providers/models side by side, winner pick), **Image Studio Pro**
  (style presets, aspect ratios, batch 1-4; Gemini/OpenAI key),
  **Thumbnail Generator** (16:9 + big title text + AI title ideas),
  **Product Photo Enhancer** (on-device ML Kit cutout → poster / clean /
  transparent / AI-scene background), **Voice to Content**
  (English/Nepali/Hindi speech → captions, blog draft or video script),
  **AI Cost Tracker** (provider-reported token usage, per-model totals,
  editable price table in Workspace — estimate only) and **Automation
  Recipes** (daily/weekly scheduled idea generation via WorkManager,
  saved results + notification; nothing posts automatically).
  This completes the 30-feature plan (v0.5 + v0.6 + v0.8).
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
