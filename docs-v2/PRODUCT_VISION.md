# Product Vision — DigitalRoom

**Date:** 2026-12-19 · **Blueprint:** V2 · **Codename:** `MARKETING_OS_V2`
**Name status:** DigitalRoom — chosen by the user 2026-12-19 (CONFIRMED); domain/trademark/store availability NOT verified; name configurable via branding config. See [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md).

## 1. Vision

DigitalRoom is an **AI Digital Marketing & Creative Operating System**: one application from which digital marketers, freelancers, business owners, content creators and agencies run their complete marketing operation — plan, create, publish, schedule, measure and automate — across websites and social platforms, for one brand or many clients.

Today that work is scattered across an AI chat tool, an image generator, a WordPress admin, five social apps, a spreadsheet calendar, an SEO tool and a notes app. DigitalRoom's promise is a single, organised room where the brand context, writing rules, assets, accounts and schedule live together, so every AI generation and every publish action already knows which brand, audience, voice and channel it is for.

## 2. Origin and continuity

DigitalRoom expands the AI Virtual Try-On Studio. The original product is preserved as **Fashion Studio (Module 05)** — human model library, garment library, identity- and garment-preserving virtual try-on, fashion photography — as a specialised module, never reduced to a generic image generator and never removed. V1 documentation is preserved in `../docs/`; this V2 set governs where they differ.

## 3. Who it is for

| Persona | Situation | What DigitalRoom must do for them |
|---|---|---|
| Freelance marketer | Runs content/social for several small clients from a phone | Switch brands instantly; rules and assets stay separated per client; schedule a week of posts in one sitting |
| Small business owner | Own shop/site, no marketing team | Guided creation (article, product photo, caption), approval before anything publishes, plain-language analytics |
| Content creator | Personal brand across IG/TikTok/YouTube/blog | Repurpose one idea into every format; calendar + queue; consistent voice via writing rules |
| Agency team | Multiple members, client approvals | Workspaces, roles, approval workflows, audit trail, per-client reporting |
| Fashion/e-commerce seller | Product catalogue, model photography | Fashion Studio try-on + product descriptions + WordPress/social publishing in one flow |

Primary device assumption: Android phone first (the user's market is mobile-heavy); web is the desk companion in Step 5, sharing the same account, brands and data.

## 4. What the product combines

Fifteen modules (detail: [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md)):

1. Dashboard · 2. AI Content Studio · 3. Custom Writing Rules Engine · 4. AI Image Studio · 5. Fashion Studio · 6. WordPress Manager · 7. Social Media Manager · 8. Content Calendar · 9. SEO Studio · 10. Campaign Manager · 11. Analytics & Reporting · 12. Research Studio · 13. Brand Manager · 14. Automation Studio · 15. Asset Library.

Shared platform capabilities: AI Provider Manager (BYOK), prompt library, notifications, team collaboration, client management, approval workflows. Optional, prioritised later: email marketing, lead management, landing-page builder, ad creative studio, video studio, subtitles, AI voiceover, influencer research, link-in-bio, UTM builder (UTM support is in Campaign Manager from the start), QR generator. Optional features must not bloat the first releases; prioritisation is in [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md).

## 5. Product principles

1. **Brand context is the product.** Every generation, rule, asset, account and schedule belongs to a brand inside a workspace. Isolation between brands/clients is absolute.
2. **Rules before prompts.** The Writing Rules Engine compiles global → workspace → brand → content-type → platform rules into the AI instruction context; contradictions are surfaced, never silently merged. Users write rules once instead of re-prompting every time.
3. **Honest capability.** A platform feature appears only if its official API supports it for the connected account type. Unsupported ≠ hidden failure: the UI says what is and is not possible (e.g. no personal-profile publishing, TikTok draft vs public posting, SEO-plugin meta limits). See [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md).
4. **Publishing is authorised, never accidental.** Three modes — manual, approval-based, configurable automatic — each with explicit permissions. A publish counts as successful only when the external platform confirms it with a post identifier.
5. **BYOK, no lock-in.** Users connect their own AI providers (FASHN, Gemini, OpenAI, Replicate, more later) through modular adapters; keys are encrypted server-side and never exposed to clients. DigitalRoom does not resell inference in V2 scope.
6. **Specialised where it matters.** Fashion try-on, WordPress publishing and social scheduling are deep workflows, not generic AI wrappers.
7. **Mobile-first, premium, calm.** Modern minimalist monochrome design (Inter + Instrument Serif italic accents), image-focused, organised navigation. No generic AI-dashboard look, no decorative gradients.
8. **Sources and truth labels.** Research outputs keep source references; analytics distinguish verified, estimated and unavailable metrics; AI suggestions are labelled as suggestions.

## 6. Positioning

DigitalRoom is not another AI writer, not a social scheduler alone, and not a generic image generator. Its defensible combination is: **brand-aware rules engine + specialised creative studios (including fashion try-on) + real publishing operations (WordPress + 8 social platforms) + calendar/approvals/automation**, operated from Android first. Competitor categories (AI writers, schedulers, design tools) each cover a slice; DigitalRoom's wedge is the connected workflow — research → article + images → WordPress → social repurposing → schedule → analytics — under one brand context.

## 7. Confirmed decisions (summary)

- Android (Kotlin/Jetpack Compose) first; Next.js/TypeScript web later; same backend/database/AI infrastructure/business logic. (CONFIRMED)
- BYOK modular AI provider adapters. (CONFIRMED)
- Complete digital marketing platform scope; not restricted to writing or WordPress. (CONFIRMED)
- Social integrations planned for Instagram, Facebook, LinkedIn, Pinterest, TikTok, YouTube, X, Threads — each per its real API. (CONFIRMED scope; per-platform capability verified in research)
- Manual + approval-based + configurable automatic publishing with explicit permissions. (CONFIRMED)
- Five-step roadmap with approval gates; Step 2 not started. (CONFIRMED)
- Name DigitalRoom; branding configurable; availability unverified. (CONFIRMED name, PENDING verification)

Full register: [DECISION_LOG.md](DECISION_LOG.md).

## 8. Non-goals (V2)

- Not a generic chatbot or open-ended image playground.
- Not an ad-buying platform (campaigns plan/organise/measure; buying media in Meta/Google Ads is out of scope unless later approved).
- Not a website builder (WordPress management yes; hosting/building sites no).
- No fake metrics, fake AI results, or simulated publishing success — ever.
- No scraping-based integrations that violate platform terms; official APIs only.
- Email marketing, CRM/leads, landing pages and video studio are optional later modules, not launch scope.

## 9. Success definition

Blueprint V2 succeeds if a development team can implement Steps 2–5 without architectural guessing: every module specified, every integration grounded in official documentation, data/API/security designed, roadmap gated. Product success (post-launch) is measured by: weekly active workspaces publishing through DigitalRoom, percentage of scheduled posts confirmed published without manual rescue, time from idea to published article+social set, and brand-rule reuse rate. Numeric targets are PROPOSED at Step 5 planning, not invented here.
