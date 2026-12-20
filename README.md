<p align="center">
  <img src="docs/media/hero-banner.png" alt="DigiRoom — One room for your whole marketing" width="100%">
</p>

<h1 align="center">DigiRoom</h1>

<p align="center">
  <strong>One room for your whole marketing.</strong><br>
  An AI digital marketing hub for Android — 236 tools for social media,
  AI content, design, WordPress, jobs, PDFs and everyday work.
</p>

<p align="center">
  <a href="https://github.com/arybishal/DigiRoom/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/arybishal/DigiRoom?label=latest&color=e2ff41"></a>
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android%208.0%2B-0b0b0b">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-0b0b0b">
  <img alt="BYOK" src="https://img.shields.io/badge/AI-Bring%20Your%20Own%20Key-e2ff41">
</p>

> **Suggested GitHub repo description:**
> AI digital marketing hub for Android — 236 tools: AI content & prompts,
> social media, design makers, background remover, WordPress publishing,
> CV maker, PDF tools, calculators. BYOK (Gemini/OpenAI/Groq/OpenRouter…),
> on-device models, auto-updates via GitHub Releases.
>
> **Suggested topics:** `android` `kotlin` `jetpack-compose` `ai`
> `digital-marketing` `social-media` `content-creation` `wordpress`
> `byok` `gemini` `openai` `background-remover` `cv-maker` `pdf-tools`

---

## What is DigiRoom?

DigiRoom (DigitalRoom) is a single Android app that puts the daily work of a
**social media manager, digital marketer, content creator, freelancer or job
seeker** in one place. Instead of jumping between a caption generator, a
hashtag site, a background remover, a CV maker, a PDF site and ten calculator
pages, everything lives in one searchable catalogue — organised by category,
with favourites, templates and samples in almost every tool.

It is built around three ideas:

1. **Your AI, your key (BYOK).** DigiRoom has no subscription and no
   middleman server. You paste your own API key from a provider you choose,
   pick a model, and every AI tool uses it. You pay the provider directly —
   often nothing on free tiers — and your key never leaves your phone except
   to call that provider.
2. **On-device where possible.** Background removal, plagiarism/originality
   checks, PDF tools, calculators, converters and document generators run
   100% on your phone. Files are not uploaded to a DigiRoom server, because
   there isn't one.
3. **Honest tools.** No fake "posted" states, no invented search volume, no
   made-up analytics. When something needs a key, a backend or a platform
   approval, the app says so plainly.

### Who is it for?

- **Social media managers** — captions, hooks, hashtags, carousel/reel
  makers, composer, calendar, approvals, bulk scheduling, trends.
- **Digital marketers** — ad copy, funnel and budget planners, SEO toolkit,
  keyword planner, landing pages, UTM/QR, competitor and client reports.
- **Creators & AI enthusiasts** — Image to Prompt, prompt/script/series
  writers, storyboard, character sheets, AI video prompts, model arena.
- **Freelancers & small businesses** — invoices, quotations, receipts,
  estimates, business cards, letterheads, price lists, menus, ID cards.
- **Job seekers** — CV maker with 35 templates (ATS, premium/photo, Europass), cover letters,
  interview prep, application tracker, LinkedIn and salary tools.
- **Everyone** — 19 PDF tools, 61 calculator-suite tools, Nepali calendar,
  Preeti ↔ Unicode, Gulf gratuity/VAT calculators and more.

---

## Screenshots

<p align="center">
  <img src="docs/media/screenshot-home.png" width="19%" alt="Home">
  <img src="docs/media/screenshot-create.png" width="19%" alt="Create — tool categories">
  <img src="docs/media/screenshot-image-to-prompt.png" width="19%" alt="Image to Prompt">
  <img src="docs/media/screenshot-bg-remover.png" width="19%" alt="Background Remover editor">
  <img src="docs/media/screenshot-cv-maker.png" width="19%" alt="CV Maker">
</p>
<p align="center">
  <img src="docs/media/screenshot-pdf-tools.png" width="19%" alt="PDF Tools">
  <img src="docs/media/screenshot-calculators.png" width="19%" alt="Calculators">
  <img src="docs/media/screenshot-dark-mode.png" width="19%" alt="Dark mode">
</p>

<sub>UI previews rendered from the app's design system (white/black minimal,
Plus Jakarta Sans, Design-2 logo). Light, Dark and System themes are built in.</sub>

---

## How the AI works

### Bring Your Own Key (BYOK)

Workspace → **AI providers** has a collapsible card per provider. Tap to
open, paste your key, **Save key** — models load automatically (latest 15
shown), pick one, and the card closes itself. **Test API** confirms the key
works and shows a clear "Test successful" state. One provider/model is your
**default**; every AI tool, the Ask DigiRoom chat popup and AI fill in
templates use it.

| Provider | Notes |
|---|---|
| **Google Gemini** | Text, vision and image generation |
| **OpenAI** | Text, vision and image generation |
| **Groq** | Fast open models |
| **OpenRouter** | Many models behind one key; key validated via its API |
| **OpenCode (Zen)** | Coding-focused models |
| **TokenRouter** | Editable base URL for compatible endpoints |
| **Replicate** | Image models |
| **FASHN** | Fashion try-on |

- **Text tools** send your input + brand voice + writing rules to the
  provider and return the result. Copying a result auto-saves it.
- **Vision tools** (e.g. Image to Prompt) send the photo to a
  vision-capable model on your key and return a breakdown + ready prompts.
  If your model has no vision, you get an honest error — never a fake prompt.
- **Image generation** (Image Studio, AI backgrounds, Generate-with-AI in
  design makers, featured/in-article blog images) uses your Gemini/OpenAI
  image model and your plan's limits.
- **AI Cost Tracker** estimates spend from API-reported usage only.
- **Model Arena** runs the same prompt on two models side by side.

### On-device AI models (download once, run offline)

| Model | Size | Used for |
|---|---|---|
| **MODNet** | ~6.3 MB | Background removal — portraits/people (Apache-2.0) |
| **ORMBG** | ~42.3 MB | Background removal — products/e-commerce (Apache-2.0) |
| **BEN2** | ~208.9 MB | Background removal — fine boundary detail (MIT) |
| **all-MiniLM-L6-v2** | ~23 MB | Semantic plagiarism/originality check (Apache-2.0) |

Models download on demand from Hugging Face, are stored app-private, run via
ONNX Runtime, work offline afterwards, and can be deleted in Manage Cache.
Your photos and text never leave the phone for these features.

### Brand voice & writing rules

Paste sample posts in **Brands** and the AI learns your style; every
generator then writes in that voice. **Writing Rules** (brand/global/SEO/
platform, with toggles) are applied to every generation — for example "no
fabricated stats", "simple words", "always end with a CTA".

---

## The 236 tools, by category

Every tool lives in exactly **one** category (no duplicates), is searchable
from Create, and can be favourited with the heart at the top of the tool —
favourites appear on Home (unlimited). Templates everywhere open a **fullscreen
preview** with a demo-data toggle, "Use template", demo autofill and
**AI fill** of the whole document.

### Social Media (22)
Caption Generator · Hook Generator · Hashtag Generator + Bank · Social Post
(Composer) · Calendar · Approvals · Comment Reply · DM Scripts · Bulk
Schedule (CSV) · Trend Tracker with **Find Trends** (live Google Trends by
country + niche filter) · Repurpose Engine · Video Script · Carousel Maker ·
Reel Cover Maker · Bio Generator · First Comment Generator · Repost Reminder ·
Engagement Calculator · Best Time Planner · Story Ideas · Giveaway Picker ·
Link-in-Bio Page Maker

### AI Tools (22)
**Image to Prompt** (photo → exact prompt, Midjourney/SD/Flux/DALL·E variants) ·
Prompt Writer/Enhancer · Negative Prompt · Script Writer · AI Series Writer ·
Character Sheet · Storyboard · Logo Prompt · Thumbnail Prompt · Product Photo
Prompt · AI Video Prompt (Runway/Kling/Pika) · Voiceover Script · Prompt
Translator (Nepali idea → English prompt) · System Prompt Builder · Chatbot
Persona · Photo Restoration Prompt · AI Image Studio · Product Photo Enhancer ·
Model Arena · Fashion Try-On · Prompt Library · **Background Remover**
(3 on-device models, background editor, AI backgrounds, realistic shadow,
e-commerce preset, **bulk mode** with ZIP export)

### WhatsApp (1) · YouTube (2)
WhatsApp Broadcast Writer · Thumbnail Generator · YouTube Chapters
(Instagram/Facebook/TikTok categories appear automatically once a
platform-only tool exists — cross-platform tools live in Social Media.)

### Marketing (19)
URL Shortener (is.gd/v.gd/TinyURL + QR + history) · Campaigns · Landing Page
(12 templates + AI writer + HTML/WordPress export) · Ad Copy · SEO Toolkit ·
Analytics · Keyword Planner · UTM + QR · Competitor Tracker · Funnel Builder ·
Ad Budget Planner · ROAS/CPA Calculator · Audience Persona · Content Pillars ·
A/B Test Tracker · Email Subject Tester · UTM Campaign Manager · Review Reply ·
Offer/Pricing Page Generator

### Content (4)
Email Writer · **Plagiarism/Originality Check** (exact-phrase + MiniLM
semantic, in the Article Writer and standalone) · Voice to Content ·
Podcast Notes

### WordPress (4)
Blog Writer / Content Studio (topic → brief → full article with featured +
in-article AI images → publish to your site) · Drafts · Article Templates ·
Websites (multiple WordPress sites, Application Passwords)

### Design (7)
Meme Generator · Quote Image Maker · Festival Poster (Dashain/Tihar/Eid/
Christmas/New Year) · Menu Maker · Price List Maker (10 templates each) ·
**ID Card Maker** (25 realistic original templates — university, school,
office/corporate, hospital, press/media, event staff, gym, library,
generic government-style with no official seals/logos, student/employee/
visitor and more; front + back preview, photo + logo, real QR/barcode, ID
number, validity/expiry and signature strip; PNG per side, PDF with both
sides) · **Invitation Maker** (24 premium elegant templates — wedding,
anniversary, birthday kids/adult, baby shower, engagement, housewarming,
corporate event, graduation and more; every element editable — names,
date/time, venue, message, colours, font style, photo, RSVP and QR
location). All design makers: fullscreen template preview with demo
autofill, photo + logo upload, manual PNG/PDF download, **Generate with
AI** from your filled details, and a **Fix with AI** button on every text
field (grammar/professional polish that keeps your facts, with undo).

### Business (22)
Client Reports · Invoice/Quotation Maker Pro (7 templates, clients, services,
partial payment, overdue) · Receipt · Estimate · Credit Note · Purchase Order ·
Sales Order · Proforma Invoice · Work Order · Account Statement · Packing Slip ·
Timesheet · Attendance · Certificate · Business Card · Letterhead · Site Visit
Report · Quotation · Template Library (7 countries × 5 categories) ·
Passport Photo Maker · Barcode Generator · Label Maker

### Job (19)
**CV Maker** (35 templates — ATS-safe, premium/photo and Europass with
Europe-standard sections + CEFR A1-C2 language grid; live/fullscreen preview
with demo autofill, in-editor **Autofill with AI**, **Fix with AI** on every
text field with undo, editable/reorderable sections, ATS keyword check vs a
job description, styled PDF incl. Europass PDF) · Cover Letter Maker ·
Interview Prep (sample Q&A by role) · Job Application Tracker · LinkedIn
Profile · Resignation Letter · Salary & Offers · Notice Period · Experience
Calculator · JD Matcher · Portfolio Page · Reference Letter · Thank-you Email ·
Follow-up Email · Skill Gap Planner · Salary Slip Analyzer · Experience
Letter · Internship Application · Remote Job Toolkit — with pre-made
templates/samples in every tool.

### PDF Tools (19) — 100% on-device
PDF Editor · Merge · Split · Extract Pages · Delete Pages · Rotate · Reorder ·
Images to PDF · PDF to Images · Compress · Page Numbers · Watermark ·
PDF Viewer/Info · Protect · Unlock · eSign PDF · PDF to Word · Word to PDF ·
Merge Files to PDF

### Calculators (30) · Converters (11) · Developer (11) · Text (7) · SEO extras (4)
Percentage, interest, EMI, mortgage, SIP, margin, discount, GST/VAT, tip,
salary, overtime, BMI, BMR/TDEE, body fat, ideal weight, age, date difference,
pregnancy due date, GPA, Gulf gratuity, UAE VAT, Hijri converter, leave salary,
gold, zakat, unit-price compare, loan vs rent — plus unit/currency (manual
rate)/number-base/roman/time-zone converters; JSON, Base64, URL encode, UUID,
password, hash, regex, cron, colour and slug developer tools; word counter,
case converter, lorem ipsum, duplicate-line removal, sort lines, find &
replace, text diff; keyword density, meta title width, robots.txt and
llms.txt generators.

### Nepal (4)
Preeti ↔ Unicode · Nepal Postal Code · Nepali Document Templates · Nepali
Calendar (BS ⇄ AD + festival countdown)

### Productivity (8)
Meeting to Tasks · Decision Maker · Habit Tracker · Expense Tracker ·
Pomodoro Timer · Meeting Agenda · Daily Planner · Water Tracker

### Manage (6)
Brands · Writing Rules · Assets · Automation Recipes · Workspace ·
Expiry Reminder

---

## Publishing: social + WordPress

- **Social accounts** connect in Workspace settings only, with their **real
  API credentials** and a read-only **Test connection** — a username alone
  never counts as connected. Step-by-step "How to connect" guides are built in
  for Instagram, Facebook, TikTok, YouTube, Threads, LinkedIn, Pinterest and X.
- **Social Composer** is post/schedule only: pick accounts, caption with AI
  generate/improve/hashtags, photo/video, per-platform CTA fields, then
  **Post now** or **Schedule**. Facebook Page text/link posts publish directly
  by API today; other platforms use the share sheet until their media-upload +
  backend OAuth phase (see `docs-v2/SOCIAL_MEDIA_INTEGRATIONS.md`). The app
  never fakes a "posted" state.
- **Calendar + Approvals + Bulk Schedule** plan everything in one queue with
  Manual / Approval / Automatic publishing modes.
- **WordPress**: add multiple sites (URL + username + Application Password),
  test the connection, then publish articles as draft or live — featured and
  in-article images upload to the media library automatically.

---

## Install & update

1. Download the latest `DigitalRoom_V<version>.apk` from
   [Releases](https://github.com/arybishal/DigiRoom/releases/latest).
2. Install it (Android 8.0+). Updates install over the top — your data,
   keys and favourites stay.
3. In the app, Workspace → **App updates → Check for updates** reads the
   latest GitHub release and downloads the new APK for you.

Release APKs are signed with the project's release key
(certificate SHA-256 `3e1d8f3e…6904dd`), so every update verifies as the
same app.

## Privacy & security

- **No DigiRoom account, no DigiRoom server, no tracking.** Your data lives
  on your phone.
- API keys, WordPress passwords and social tokens are stored **encrypted**
  (AES-256-GCM, AndroidKeyStore) and excluded from Android Auto Backup.
- On-device features (BG removal, MiniLM, PDFs, calculators, documents)
  never upload your files or text.
- AI features send only what the tool needs to **your chosen provider**
  with **your key**. The URL Shortener sends the long URL to the free
  service you pick (labelled in-app).
- Backup export is plain JSON containing your secrets — the app warns you
  before export. Keep the file private.
- Full audit notes: `docs-v2/SECURITY_AUDIT_V091.md`.

## Honest limitations

- AI quality, speed and cost depend on your provider, model and plan.
  Image/vision features need a model that supports them.
- Direct social posting is wired for Facebook Page text/link today; other
  platforms use the share sheet/queue until backend OAuth + media upload.
- The plagiarism checker compares against **your own** drafts/posts
  (exact-phrase + semantic) plus optional AI opinion — it is not a web
  plagiarism database.
- Currency conversion uses a manual rate (no fake live rates). Keyword
  Planner shows clusters/intent, not invented search volume.
- eSign is a visual signature; PDF ↔ Word is text-based; Hijri dates are
  tabular (±1 day); gratuity/ATS scores are estimates with disclaimers.

## Tech stack

Kotlin · Jetpack Compose · Material 3 · single-module Android app
(`com.digitalroom.app`, minSdk 26, targetSdk 35) · ONNX Runtime (BG/MiniLM
models) · PdfBox-Android · ML Kit (product enhancer) · WorkManager ·
Plus Jakarta Sans · R8 minify/shrink on release builds · 219 unit tests.

## Roadmap

- Backend OAuth + media-upload direct posting for Instagram/TikTok/YouTube/X
- Password-encrypted backup export
- More design templates and festival packs
- Optional web plagiarism check via a search API key

## License

No license file is included yet — all rights reserved by the author until
one is added. Third-party models keep their own licenses (MODNet/ORMBG/
MiniLM: Apache-2.0; BEN2: MIT).

---

<p align="center">Made by <strong>Bishal Aryal</strong> · DigiRoom v0.9.4</p>
