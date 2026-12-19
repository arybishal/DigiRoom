# User Flows — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · Flows reference modules/requirements; screens in [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md).

## UF-01 First run & workspace setup (Phase 2)
Register → create workspace → create first brand (name, logo, colours, voice, audience) → onboarding checklist (connect AI provider, add assets, connect WordPress/social) → Dashboard. Checklist items are skippable; nothing publishes during onboarding.

## UF-02 Connect AI provider BYOK (Phase 3)
Workspace → Integrations → AI Providers → choose provider (FASHN/Gemini/OpenAI/Replicate) → paste API key (secure field) → **Test connection** → models discovered/listed with capabilities → choose default model → Save & enable. Invalid key: nothing saved, specific error. FASHN has no verified zero-cost probe: saved as *unverified*, proven on first generation (labelled). Keys never shown again (last-4 only); replace/remove anytime.

## UF-03 Brand setup & switching (Phase 2)
Create brand → identity/voice/audience → attach writing rules, image style, products → connect brand's WordPress/social accounts → switch brand from header; all modules re-scope; previous brand's drafts/assets/accounts invisible.

## UF-04 Article → WordPress end-to-end (Phases 3–4)
Create → Article → brief (topic, keyword, audience) → rules compiled (preview) → generate draft → edit in rich editor → generate featured + in-article images (Image Studio) → insert at chosen positions with alt text → SEO panel (meta, headings, internal links) → choose WordPress site → preview → Save draft / Publish now / Schedule → publishing job confirms with post ID + live URL → appears in Calendar + history. Failure (auth, media, SEO-meta unsupported) surfaces with recovery; draft is never lost.

## UF-05 Social post creation & scheduling with approval (Phase 4)
Create → Social post → pick brand accounts/platforms → write or generate caption (rules-aware) + hashtags → attach media (per-platform validation + crops) → platform previews → Schedule (timezone shown) → if policy requires: approval request to approver → approved → queue → at due time publish per platform → confirmed post IDs recorded → status in Calendar; failures notify with retry. X posts show per-post cost warning before scheduling.

## UF-06 Fashion try-on (Phase 3)
Create → Fashion Studio → select/add human model (consent confirmed) → select garment (category, references) → provider/model (FASHN default; alternatives labelled) → options → estimated cost → Generate → progress (leave and return) → result with before/after compare → variations/regenerate → save to Assets → optionally send to social composer/WordPress/campaign.

## UF-07 Image creative for campaign (Phases 3–4)
Campaign → Add creative → Image Studio with brand style + platform size preset → generate variations → pick → attach to campaign → schedule social post using it.

## UF-08 Writing rules management (Phase 3)
Workspace → Writing Rules → create rule (category, scope assignment, priority) → test against sample brief → activate → next generation shows compiled summary including new rule. Conflict: generation blocked with both rules shown → user edits priority/deactivates → proceed.

## UF-09 Content repurposing (Phase 3)
Published article → Repurpose → choose outputs (IG caption, LinkedIn post, X thread, email) → generated with platform rules → review each → schedule as a set in Calendar.

## UF-10 Research → content (Phase 4)
Research Studio → competitor/keyword research (sources preserved) → content opportunity → Create brief → Content Studio draft with citations attached → UF-04 continues.

## UF-11 SEO optimisation & Search Console (Phase 4)
Connect Search Console (OAuth read-only) → property sync (lag disclosed) → opportunities (queries/pages) → open article → SEO panel fixes (meta/headings/links/alt) → update WordPress post → track in Analytics.

## UF-12 Campaign lifecycle (Phases 4–5)
Create campaign (objective, audience, budget, products) → brief → generate/collect assets, articles, social posts → UTM links → schedule across channels → approvals → publish → analytics + PDF report.

## UF-13 Automation: new product pipeline (Phase 5)
Automation → template "New Product Launch" → configure brand, channels, approval step → enable. Trigger: product added → description generated → image generated → captions created → approval requested → approved → published to WordPress + social → results recorded. Any step failure pauses run with log + recovery; publishing never bypasses the approval step.

## UF-14 Team & client approval (Phases 2/5)
Owner invites member with role + brand restriction → member drafts content → submits for approval → approver (internal or client) approves/rejects with comment → scheduled publishing proceeds. Audit trail records every decision.

## UF-15 Integration expiry & recovery (Phase 4)
Token expiring → Dashboard + notification warning → reconnect flow (re-authorise) → scheduled items preserved. If expiry hits first: due items fail visibly with reason, one-tap retry after reconnect, no silent loss, no duplicates.

## UF-16 Analytics review & report (Phase 5)
Analytics → select brand/campaign + date range → verified/estimated/unavailable metrics labelled → AI summary citing metrics → export PDF → share with client.

## UF-17 Account, data & deletion (Phase 2+)
Settings → export workspace data (PROPOSED format) → delete brand/workspace/account with typed confirmation → retention window → hard delete including credentials/tokens; external posts already published are not deleted on platforms (stated clearly).
