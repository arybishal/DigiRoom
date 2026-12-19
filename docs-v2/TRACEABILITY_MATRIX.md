# Traceability Matrix — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · **Version:** 2.0 · **Status:** Step 1 (Blueprint V2) — documentation only
**Related:** [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)

**ID convention:** requirements use `FR-<MODULE>-##` (functional) and `NFR-<AREA>-##` (non-functional). [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) uses the same scheme; IDs below are the canonical allocation — if the requirements doc groups a range, the range here defines its members. Phases: S2 Core Foundation, S3 AI Creative & Content, S4 Marketing Operations, S5 Web/Automation/Production (S1 = this blueprint).

---

## 1. Modules 01–15

| Requirement | Feature | Architecture module | DB entity | API requirement | Test requirement | Phase |
|---|---|---|---|---|---|---|
| FR-DASH-01..04 Overview, activity, approvals, integrations, AI usage, quick actions; role/brand-aware | Dashboard | Dashboard aggregation service | (derived) `publishing_jobs`, `content_generation_jobs`, `approval_requests`, `integration_connections` | `GET /home` aggregate, brand-scoped | Aggregation correctness; brand-switch rescoping; empty states | S2 skeleton, S4 full |
| FR-CONT-01..08 Generate blog/long-form/product/social/ad/website/landing/email/press/LinkedIn; multi-language | AI Content Studio | Content Engine + AI Orchestration | `content_documents`, `content_versions`, `content_blocks`, `content_generation_jobs` | Content CRUD + generate/rewrite endpoints | Contract fixtures per provider; brand-context application | S3 |
| FR-CONT-09..12 Rewrite, grammar, summarise, translate, repurpose | Content transforms | Content Engine | `content_versions` (transform lineage) | Transform endpoints with source version pin | Lineage + no-overwrite tests | S3 |
| FR-CONT-13..16 Rich editor, autosave, version history, comments, export | Editorial workflow | Content Engine | `content_documents`, `content_versions`, comments | Autosave/conflict, restore, export endpoints | Autosave conflict; restore integrity | S3 (comments S5) |
| FR-RULE-01..06 Rule CRUD, categories (global/workspace/brand/type/SEO/social/platform/language/campaign), priority, grouping, assignment | Writing Rules Engine | Rules service | `writing_rules`, `writing_rule_versions` | Rules CRUD + assignment endpoints | Inheritance/priority unit suite | S3 |
| FR-RULE-07..10 Inheritance, conflict resolution, compile preview, rule testing | Rules evaluation/compilation | Rules compiler | `writing_rule_versions`, generation instruction snapshot | `POST /rules/compile-preview`, test endpoint | Contradiction surfaced, never silent; preview = sent instruction | S3 |
| FR-IMG-01..06 Text-to-image, image-to-image, product/ad/social/blog imagery, variations, aspect/custom size | AI Image Studio | AI Orchestration + Image Processing | `image_generation_jobs`, `media_assets`, `media_variants` | Image job endpoints | Adapter contracts; capability filtering | S3 |
| FR-IMG-07..10 Background remove/replace, edit, enhance, upscale, brand styles, WP media upload | Image editing | Image Processing | `media_variants`, `brand_guidelines` (styles) | Edit job endpoints; WP media via connector | Provider-verified ops only; export checks | S3 (WP upload S4) |
| FR-FASH-01..04 Human model library, multi-reference, consent | Fashion Studio | Fashion service + Assets | `human_models`, `model_reference_images`, `consent_records` | Model CRUD + image upload | Consent gate; isolation | S3 (absorb V1) |
| FR-FASH-05..08 Garment/product library, categories, front/back/side | Fashion Studio | Fashion service | `products`, `product_reference_images` | Product CRUD + images | Category→task routing | S3 |
| FR-FASH-09..12 Virtual try-on, fashion photography, variations, batch, before/after, export | Try-on engine | AI Orchestration (FASHN primary) | `fashion_try_on_jobs`, `generated_images`, `usage_records` | Generation job endpoints | Fidelity rubric; job lifecycle; cost labels | S3 |
| FR-WP-01..04 Multi-site connect, test, credential handling | WordPress Manager | WP Connector + Vault | `wordpress_sites`, `integration_connections` | Site CRUD + test endpoint | App-Password auth fixtures; diagnostics | S4 |
| FR-WP-05..10 Posts/pages/categories/tags/media CRUD, draft/publish/schedule, featured/in-article images, alt/captions | WP publishing | WP Connector + Publishing Engine | `wordpress_post_mappings`, `publishing_jobs/attempts/results` | WP content + publish endpoints | Staging-site E2E; external ID recorded | S4 |
| FR-WP-11..13 SEO metadata (detected only), preview, history, failure recovery, external sync | WP sync | WP Connector | `wordpress_post_mappings` (sync state) | Preview/sync endpoints | SEO-meta detection; recovery drill | S4 |
| FR-SOC-01..04 Account connect (8 platforms), OAuth, permission management | Social Manager | Social Connectors + Vault | `social_accounts`, `integration_connections` | OAuth connect/callback, account CRUD | OAuth state/PKCE; token refresh/expiry | S4 |
| FR-SOC-05..09 Composer, per-platform formatting, image/video/carousel, captions/hashtags | Social composer | Social Connectors + Content Engine | `social_post_mappings`, `publishing_jobs` | Compose/validate endpoints | Capability-matrix UI derivation; media validation per platform | S4 |
| FR-SOC-10..13 Scheduling, queue, status, retry, analytics where supported | Social publishing | Publishing Engine | `publishing_attempts/results`, `analytics_snapshots` | Schedule/queue/status endpoints | Sandbox/draft-mode tests per platform; quota guards | S4 |
| FR-CAL-01..05 Month/week/day, drag-drop, WP+social+campaign timelines | Content Calendar | Calendar service | `calendar_events` | Calendar query/reschedule endpoints | Timezone/DST; drag alternative (a11y) | S4 |
| FR-CAL-06..09 Drafts, approval queue, AI planning, reminders, timezone | Calendar ops | Calendar + Approvals | `approval_requests`, `notifications` | Approval/reminder endpoints | Approval blocks publish; reminder firing | S4 |
| FR-SEO-01..05 Keyword research/clustering/intent, optimisation, meta, headings, internal links, alt text | SEO Studio | SEO Services | `seo_projects`, `keywords`, `keyword_groups` | SEO analysis endpoints | Deterministic analysis fixtures | S4 |
| FR-SEO-06..09 Audit, content gap, competitor, Search Console, sitemap | SEO insights | SEO + Research | `seo_audits`, `content_opportunities` | Audit/GSC endpoints | Owned-property GSC; unavailable-state honesty | S4 |
| FR-CAMP-01..06 Campaign CRUD, objectives, audience, brief, budget, product association | Campaign Manager | Campaign service | `campaigns`, `campaign_budgets`, `campaign_channels` | Campaign CRUD | Budget-cap enforcement | S4 |
| FR-CAMP-07..10 Assets/content, creatives, schedules, UTM, analytics/reporting | Campaign execution | Campaign + Publishing | `campaign_assets`, `campaign_content`, `tracking_links`, `campaign_metrics` | UTM/link + metrics endpoints | UTM attachment; metric labelling | S4 (analytics S5) |
| FR-ANLY-01..06 Website/WP/social/campaign metrics, reach/impressions/clicks/growth, conversions, date ranges | Analytics | Analytics service | `analytics_snapshots` | Metrics query endpoints | Verified/estimated/unavailable labelling | S5 |
| FR-ANLY-07..08 AI summaries, report generation, PDF export | Reporting | Analytics + Content Engine | `report_exports` | Report endpoints | Export integrity; summary source trace | S5 |
| FR-RES-01..05 Website/competitor/industry/trend research, content gaps, keyword opportunities | Research Studio | Research Services | `research_projects`, `research_sources`, `competitor_profiles`, `content_opportunities` | Research endpoints | Source preservation; fact vs suggestion separation | S4–S5 |
| FR-RES-06..07 Saved research, research-to-article workflow | Research handoff | Research + Content | `research_projects` → `content_documents` link | Convert-to-article endpoint | Lineage preserved | S5 |
| FR-BRAND-01..06 Multi-brand, identity/logo/colours/typography/website/voice/audience | Brand Manager | Brand service | `brands`, `brand_assets`, `brand_guidelines`, `brand_voice_profiles` | Brand CRUD + context endpoint | Brand isolation suite | S2 |
| FR-BRAND-07..10 Brand rules/products/social/WP/image styles/campaigns/collections; context isolation | Brand context | Brand + Rules + Integrations | `brand_writing_rules`, `brand_products`, `brand_websites` | Brand-scoped everything | Cross-brand leak tests | S2–S4 |
| FR-AUTO-01..06 Workflow builder: triggers/conditions/actions/delays/approvals/publishing/notifications | Automation Studio | Workflow Engine | `automation_workflows`, `workflow_versions/triggers/steps` | Workflow CRUD + validate | Policy validation; no-publish-without-authorisation | S5 |
| FR-AUTO-07..10 Manual/scheduled/event/conditional execution, retries, logs, versioning, permissions | Automation runtime | Workflow Engine + Scheduler | `workflow_executions`, `approval_requests`, `notifications` | Execute/history endpoints | Kill switch; execution-log completeness | S5 |
| FR-ASSET-01..06 Images/videos/logos/docs/creatives/product/model/brand assets; search/filter/tags/collections | Asset Library | Asset Management | `media_assets`, `media_variants` | Asset CRUD/search endpoints | Upload validation; signed URLs | S2 |
| FR-ASSET-07..08 Metadata, usage history, deletion/retention | Asset governance | Asset Management | `media_assets` (usage refs) | Usage/delete endpoints | Delete cascades; retention jobs | S2, S5 |

## 2. Shared features & platform

| Requirement | Feature | Architecture module | DB entity | API requirement | Test requirement | Phase |
|---|---|---|---|---|---|---|
| FR-SHARED-01 BYOK provider manager (connect/test/default/enable/remove/usage) | AI Provider Manager | Provider Registry + Vault | `ai_providers`, `ai_credentials`, `ai_models`, `ai_capabilities` | Provider endpoints | Invalid key not saved; no key re-display | S3 |
| FR-SHARED-02 Prompt library | Prompt Library | Content Engine | `prompt_templates` | Template CRUD | Brand scoping | S3 |
| FR-SHARED-03 Notifications | Notifications | Notification service | `notifications` | Notification endpoints | Approval/failure/token-expiry events | S4 |
| FR-SHARED-04 Team collaboration, roles, client management | Team | Identity/Workspace | `workspaces`, `workspace_members`, roles/permissions | Member/role endpoints | AuthZ matrix | S2 basic, S5 full |
| FR-SHARED-05 Approval workflows | Approvals | Publishing + Workflow | `approval_requests` | Approve/reject endpoints | Publish blocked pre-approval | S4 |
| FR-SHARED-06 UTM builder, QR generator | Utilities | Campaign service | `tracking_links` | Link/QR endpoints | URL encoding correctness | S4 |
| FR-SHARED-07 Deferred: email marketing, leads, landing builder, ad creative studio, video studio, subtitles, voiceover, influencer research, link-in-bio | Backlog (scored, not in first release) | — | — | — | — | Post-S5 |
| FR-PLAT-01 Auth, sessions, workspace tenancy | Identity | Auth service | `users`, `workspaces`, `workspace_members`, `user_preferences`, `audit_logs` | Auth endpoints | Rotation/revocation; isolation | S2 |
| FR-PLAT-02 Publishing modes: manual/approval/automatic; UTC+IANA; idempotency; attempts; duplicate prevention | Publishing Engine | Publishing + Scheduler | `publishing_jobs/attempts/results` | Publish/schedule endpoints | Duplicate-submit; DST; recovery | S4 |
| FR-PLAT-03 Integration framework: connector interface, vault, webhooks, audit | Integrations | Integration Architecture | `integration_connections`, `audit_logs` | Connect/test/webhook endpoints | Webhook signature; secret scanning | S2 |
| NFR-SEC-01 Encryption, least privilege, rate limiting, retention/deletion | Security | Cross-cutting | Vault + `audit_logs` | All | Security suite ([TESTING_STRATEGY.md](TESTING_STRATEGY.md) §8) | S2–S5 |
| NFR-PERF-01 Budget-device Android, API/queue budgets | Performance | Cross-cutting | — | All | Load + device profile tests | S2, S5 |
| NFR-UX-01 Minimalist design system, a11y, responsive Android/web parity | Design | Clients | — | — | A11y + visual QA per release | S2–S5 |
| NFR-COST-01 Estimate labelling, budget caps (AI + X posting) | Cost control | AI Orchestration + Publishing | `usage_records`, `campaign_budgets` | Estimate endpoints | Cap blocks pre-spend | S3–S4 |

## 3. Coverage check

- Modules 01–15 each have ≥1 row with architecture, entity, API, test, and phase. ✔
- Review/audit-gated rows (FR-SOC-*, FR-ANLY-*) carry interim modes in [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) §7 and sandbox tests in [TESTING_STRATEGY.md](TESTING_STRATEGY.md) §6. ✔
- Deferred shared features are named as deferred (FR-SHARED-07), not silently dropped. ✔
- V1 absorption: FR-FASH-* and FR-SHARED-01 map to existing V1 backend seeds; tenancy retrofit tracked under FR-PLAT-01/FR-BRAND-*. ✔
