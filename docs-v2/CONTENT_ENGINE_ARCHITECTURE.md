# Content Engine Architecture — DigitalRoom

**Product:** DigitalRoom — AI Digital Marketing Operating System (Product Blueprint V2)
**Date:** 2026-12-19 · **Status:** Step 1 V2, documentation only
**Related:** [AI Engine](AI_ENGINE_ARCHITECTURE.md) · [Writing Rules Engine](WRITING_RULES_ENGINE.md) · [WordPress Integration](WORDPRESS_INTEGRATION.md) · [Social Media Integrations](SOCIAL_MEDIA_INTEGRATIONS.md) · [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md) · [Database Design](DATABASE_DESIGN.md) · [Module Specifications](MODULE_SPECIFICATIONS.md)

> **CONFIRMED** = user-approved decision · **PROPOSED** = recommendation awaiting approval · provider facts carry Verified/UNVERIFIED labels from official-source research (2026-12-19).

---

## 1. Purpose

The Content Engine powers Module 02 (AI Content Studio) and feeds WordPress, Social, Calendar, Campaigns and SEO. It owns: the document model, editorial workflow, versioning, AI generation jobs for text, repurposing/translation, and export. It does **not** own publishing (see [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md)) or provider calls (see [AI Engine](AI_ENGINE_ARCHITECTURE.md)) — it composes both.

**CONFIRMED content types:** blog/long-form articles, product descriptions, social captions, ad copy, website/landing copy, email newsletters, press releases, LinkedIn articles, rewrites, grammar correction, summarisation, translation, repurposing, multi-language generation.

## 2. Document model

**PROPOSED** block-based document model (chosen because WordPress output needs Gutenberg block markup and social output needs structured fields; a single HTML blob cannot serve both losslessly):

- **ContentDocument**: id, workspace, brand, type (`article`, `product_description`, `social_post`, `ad_copy`, `landing_page`, `newsletter`, `press_release`, `linkedin_article`, `generic`), title, language, status (§4), campaign association (optional), SEO fields (focus keyword, meta title/description, slug suggestion), created/updated, author.
- **ContentBlock** (ordered): `heading` (level), `paragraph`, `list`, `quote`, `image` (asset reference + alt + caption + placement intent), `table`, `code`, `divider`, `embed` (URL), `cta`. Rich-text marks (bold/italic/link) inside text blocks as structured spans, not raw HTML.
- **Channel variants**: a document may carry derived variants (e.g. article → caption set, newsletter excerpt) as linked child documents with `derived_from` + transformation type, so repurposing never overwrites the source.
- Serialisers: blocks → Gutenberg markup (WordPress), blocks → clean HTML (web/export), blocks → plain text/markdown (export, email), blocks → platform caption text with per-platform limits enforced at compose time (see [Social Media Integrations](SOCIAL_MEDIA_INTEGRATIONS.md)).

Unknown/external blocks imported from WordPress are preserved verbatim as `raw` blocks; the engine never round-trips content through rendered HTML (verified WordPress constraint — see [WordPress Integration](WORDPRESS_INTEGRATION.md)).

## 3. Editorial workflow

```
idea → draft → in_review → approved → scheduled → published
              ↘ changes_requested → draft        ↘ archived (any state)
```

- **CONFIRMED:** user-approved publishing is a first-class mode; approval is a recorded act (who, when, which version), not a status flag someone can silently flip.
- Draft autosave (**PROPOSED**: debounced, version-coalesced) with offline draft cache on Android and conflict detection on reconnect (server version wins only after user choice — never silent overwrite).
- Comments and mentions on documents/blocks for team collaboration (**PROPOSED** Step 5 depth; data model reserved in Step 2).
- Approval queue surfaces in Dashboard and Calendar; approving a version freezes it — edits after approval create a new version requiring re-approval before publishing.

## 4. Version history

- Every save that changes blocks creates an immutable **ContentVersion** (full block snapshot + diff metadata + author + source: `manual`, `ai_generate`, `ai_rewrite`, `import`, `restore`).
- Restore creates a new version; history is never rewritten.
- AI generations always land as a **proposed version/diff** the user accepts, edits, or discards — AI never silently replaces approved text.
- Retention: **PROPOSED** keep all versions for published documents; coalesce autosave versions older than 30 days for drafts (pending storage decision).

## 5. AI generation integration

- Generation requests are AI Engine jobs (`text.generate` / `text.transform`) carrying: document/type context, compiled writing-rules context (see [Writing Rules Engine](WRITING_RULES_ENGINE.md) — rules compile into the instruction context server-side; internal instructions are never exposed), brand voice profile, target language, length/format constraints, SEO targets where relevant.
- **Long-form strategy (PROPOSED):** outline-first generation (headings approved by user) then section-by-section generation into blocks, so failures/retries are per-section and the user can regenerate one section without losing the article.
- Streaming preview where the provider supports it; otherwise job progress states. Provider/model choice is explicit (BYOK), with capability/lifecycle labels and cost estimate shown before generation.
- Factuality guardrails: research-sourced content keeps source references attached to blocks; AI suggestions are labelled as such (Research Studio rule). The engine does not fabricate citations — citation blocks only come from Research sources or user input.
- Grammar/translation/summarisation are transforms over selected blocks or whole documents, producing proposed versions with side-by-side diff.

## 6. Repurposing and translation

- One-tap derivations (**PROPOSED** catalogue): article → social captions per platform, article → newsletter, article → LinkedIn post/article, product → ad copy variants, long → short summary, any → translated variant (language recorded per document; brand/language writing rules apply).
- Derivations record source version; if the source later changes materially, variants are flagged `source_changed` (not auto-regenerated).
- Hashtag/keyword suggestions are generated as editable metadata, respecting per-platform limits (e.g. Instagram ≤30 hashtags — verify-at-implementation label carried from research).

## 7. Media inside content

- Image blocks reference Asset Library assets (generated, uploaded, fashion results); alt text and caption are first-class fields, AI-suggested but user-editable, and flow into WordPress media fields and social accessibility text where platforms support it.
- Featured image is a document-level asset reference, distinct from in-article images.
- Image generation from within the editor (featured/in-article) is an AI Engine `image.generate`/`image.edit` job whose result lands in the Asset Library first, then is inserted — one asset pipeline for all modules.

## 8. Export

- Export formats (**PROPOSED**): HTML, Markdown, plain text, PDF (report-style), and direct channel handoff (WordPress draft/publish, social composer, calendar scheduling). Export never includes internal prompts, rule text, or provider metadata beyond user-visible generation history.

## 9. Search and organisation

- Full-text search over title/blocks within workspace+brand scope; filters by type, status, campaign, language, author, date. Brand contexts remain isolated (**CONFIRMED**): a document belongs to exactly one brand (or workspace-level unbranded, **PROPOSED**).

## 10. Open questions

- Rich-text editor component choice per platform (Android Compose editor depth vs Web editor) — Step 2/5 spikes; block model is the contract either way.
- Real-time collaborative editing (OT/CRDT) vs comment/approval collaboration — **PROPOSED** latter for V2; revisit after Step 5.
- Email sending: newsletter *content* is in scope; sending infrastructure (ESP integration) is an optional shared feature to prioritise separately — not assumed.
