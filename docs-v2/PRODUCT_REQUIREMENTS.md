# Product Requirements — DigitalRoom Blueprint V2

**Date:** 2026-12-19 · Priority: **P0** launch-blocking for its phase, **P1** important, **P2** optional/later. Phase = roadmap step (2 Core, 3 Creative, 4 Operations, 5 Web/Automation/Production). Traceability: [TRACEABILITY_MATRIX.md](TRACEABILITY_MATRIX.md).

## 1. Platform & tenancy

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-PLAT-01 | Android app (Kotlin/Compose) with nav Home/Create/Calendar/Assets/Workspace | P0 | 2 |
| FR-PLAT-02 | Next.js/TypeScript web sharing backend, account, brands, data | P0 | 5 |
| FR-PLAT-03 | Registration, login, session refresh, logout, account deletion | P0 | 2 |
| FR-PLAT-04 | Workspaces with members, invites, roles Owner/Admin/Editor/Viewer | P0 | 2 |
| FR-PLAT-05 | Multiple brands per workspace with absolute context isolation | P0 | 2 |
| FR-PLAT-06 | Brand-level member restriction (member sees only assigned brands) | P1 | 2 |
| FR-PLAT-07 | Configurable branding (app name DigitalRoom not hard-coded) | P1 | 2 |
| FR-PLAT-08 | Audit log for security/publishing/credential events | P1 | 2 |

## 2. Module requirements

### Dashboard (01)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-DASH-01 | Role/brand-aware overview: schedule, approvals, campaigns, integrations, AI usage | P0 | 2/4 |
| FR-DASH-02 | Recent activity/content/generations; quick actions; notifications summary | P0 | 2 |
| FR-DASH-03 | Honest empty states; per-widget error isolation; no fake metrics | P0 | 2 |

### AI Content Studio (02)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-CONT-01 | Generate: article, product description, caption, ad copy, website/landing, email, press release, LinkedIn article | P0 | 3 |
| FR-CONT-02 | Transform: rewrite, grammar, summarise, translate, repurpose, multi-language | P0 | 3 |
| FR-CONT-03 | Rich-text editor, inline images, draft autosave, version history + restore | P0 | 3 |
| FR-CONT-04 | Editorial states idea→drafting→in_review→approved→scheduled→published→archived | P0 | 3 |
| FR-CONT-05 | Comments; export Markdown/HTML (+DOCX/PDF PROPOSED); publish hand-off | P1 | 3/5 |

### Writing Rules Engine (03)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-RULE-01 | Rule CRUD, categories (global/workspace/brand/article/product/SEO/social/platform/language/campaign), activate/deactivate, priority, grouping, versioning | P0 | 3 |
| FR-RULE-02 | Assignment to brand/content-type/platform/language/campaign; inheritance | P0 | 3 |
| FR-RULE-03 | Deterministic compilation order; hard constraints non-overridable; conflict detection UI | P0 | 3 |
| FR-RULE-04 | Rule testing + compiled-instruction preview (no internal prompts/secrets exposed) | P1 | 3 |

### AI Image Studio (04)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-IMG-01 | Text-to-image, image-to-image/edit, variations, aspect ratios, custom dimensions | P0 | 3 |
| FR-IMG-02 | Product/ad/social/blog image workflows with platform size presets | P0 | 3 |
| FR-IMG-03 | Background removal/replacement, enhancement, upscaling where provider supports | P1 | 3 |
| FR-IMG-04 | Brand image styles; export; WordPress media hand-off | P1 | 3/4 |
| FR-IMG-05 | Per-model capability gating; unsupported operations hidden/disabled with reason | P0 | 3 |

### Fashion Studio (05)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-FASH-01 | Human model library, multiple references, consent confirmation | P0 | 3 |
| FR-FASH-02 | Garment/product library, categories, front/back/side references | P0 | 3 |
| FR-FASH-03 | Virtual try-on generation, variations, before/after compare, export | P0 | 3 |
| FR-FASH-04 | Batch generation where provider supports; identity/garment quality goals | P1 | 3 |
| FR-FASH-05 | Try-on separate from object editing; honest provider labelling | P0 | 3 |

### WordPress Manager (06)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-WP-01 | Connect multiple self-hosted sites (REST + Application Passwords), capability preflight | P0 | 4 |
| FR-WP-02 | Posts/pages CRUD, categories/tags, media upload with alt/caption | P0 | 4 |
| FR-WP-03 | Draft/publish/schedule/update; featured + in-article images; preview | P0 | 4 |
| FR-WP-04 | SEO metadata where supported; detect-or-companion strategy, no false promise | P1 | 4 |
| FR-WP-05 | Publishing history, failure recovery, external-edit sync detection | P0 | 4 |
| FR-WP-06 | Article→WordPress end-to-end workflow (images at positions, metadata, site choice) | P0 | 4 |

### Social Media Manager (07)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-SOC-01 | OAuth account connections for IG/FB/LinkedIn/Pinterest/TikTok/YouTube/X/Threads (staged by review readiness) | P0 | 4 |
| FR-SOC-02 | Composer with per-platform validation, media/carousel/video where supported | P0 | 4 |
| FR-SOC-03 | Caption/hashtag generation (rules-aware) | P1 | 4 |
| FR-SOC-04 | Scheduling queue, status with confirmed post IDs, retry, quota awareness | P0 | 4 |
| FR-SOC-05 | Analytics where supported, truth-labelled; permission management | P1 | 4/5 |
| FR-SOC-06 | Interim modes where review pending (TikTok draft, LinkedIn personal) labelled as such | P1 | 4 |

### Content Calendar (08)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-CAL-01 | Month/week/day views unifying WordPress + social + campaigns | P0 | 4 |
| FR-CAL-02 | Drag-drop reschedule, draft management, approval queue | P0 | 4 |
| FR-CAL-03 | UTC storage + IANA timezone display, DST-safe; reminders | P0 | 4 |
| FR-CAL-04 | AI content planning suggestions (labelled) | P2 | 4/5 |

### SEO Studio (09)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-SEO-01 | Keyword research/clustering/intent (estimates labelled unless data source connected) | P1 | 4 |
| FR-SEO-02 | Article optimisation: meta, headings, internal links, alt text | P0 | 4 |
| FR-SEO-03 | SEO audit + content-gap analysis | P1 | 4 |
| FR-SEO-04 | Search Console OAuth sync with lag/cap disclosure; sitemap insights where supported | P1 | 4 |

### Campaign Manager (10)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-CAMP-01 | Campaigns: objectives, audience, brief, budget plan, product association | P0 | 4 |
| FR-CAMP-02 | Asset/content/social/ad collections, schedules, UTM builder + tracking links | P0 | 4 |
| FR-CAMP-03 | Campaign analytics + reporting export | P1 | 5 |

### Analytics & Reporting (11)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-ANLY-01 | Website/WordPress/social/campaign metrics, custom ranges, snapshots | P0 | 5 |
| FR-ANLY-02 | Verified/estimated/unavailable labelling on every metric | P0 | 5 |
| FR-ANLY-03 | AI summaries citing source metrics; PDF report export | P1 | 5 |

### Research Studio (12)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-RES-01 | Website/competitor/industry/trend research with preserved sources | P1 | 4 |
| FR-RES-02 | Content-gap + keyword opportunities; saved research; research→article brief | P1 | 4 |
| FR-RES-03 | Facts vs AI suggestions visually separated; unsourced numbers flagged | P0 | 4 |

### Brand Manager (13)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-BRAND-01 | Brand CRUD: identity, logo, colours, typography, website, voice, audience | P0 | 2 |
| FR-BRAND-02 | Brand links: rules, products, social, WordPress, image styles, campaigns, assets | P0 | 2/3/4 |
| FR-BRAND-03 | Isolation enforcement in data, AI context, assets, accounts | P0 | 2 |

### Automation Studio (14)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-AUTO-01 | Workflow builder: triggers, conditions, actions, delays, approvals, notifications | P0 | 5 |
| FR-AUTO-02 | Manual/scheduled/event/conditional execution; retries; execution logs; versioning | P0 | 5 |
| FR-AUTO-03 | Publishing only under authorisation + workflow policy; failure recovery | P0 | 5 |

### Asset Library (15)
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-ASSET-01 | Upload/store images, videos, logos, documents, generated creatives, model photos | P0 | 2 |
| FR-ASSET-02 | Search/filter/tags/collections/metadata/provenance/usage history | P0 | 2/3 |
| FR-ASSET-03 | Retention/deletion policies; signed private access; in-use warnings | P0 | 2 |

### Shared
| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-PROV-01 | BYOK provider manager: add/test/discover/default/enable/remove, encrypted keys | P0 | 3 |
| FR-PROV-02 | Usage tracking + labelled cost estimates per provider/model | P1 | 3 |
| FR-SHARE-01 | Prompt library per brand/content-type with versioning | P1 | 3 |
| FR-SHARE-02 | Notifications (in-app; push PROPOSED) for approvals/publishing/token expiry | P1 | 2/4 |
| FR-SHARE-03 | Approval workflows with records for content/publishing/automation | P0 | 4 |
| FR-SHARE-04 | Team collaboration + client management (agency) | P1 | 5 |

## 3. Publishing requirements

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-PUB-01 | Three modes: manual, approval-based, configurable automatic — explicit permissions each | P0 | 4 |
| FR-PUB-02 | Scheduler with UTC + IANA timezone, idempotency, duplicate prevention | P0 | 4 |
| FR-PUB-03 | Attempt history; success only on external confirmation + post ID | P0 | 4 |
| FR-PUB-04 | Retry/backoff, failure recovery, status sync, notifications | P0 | 4 |

## 4. Non-functional requirements

| ID | Requirement | Pri |
|---|---|---|
| NFR-SEC-01 | Secrets (AI keys, OAuth tokens, WP passwords) envelope-encrypted, never client-visible/logged | P0 |
| NFR-SEC-02 | Workspace/brand authorisation on every query; cross-tenant access impossible | P0 |
| NFR-SEC-03 | Upload validation (type/size), private media via signed URLs, rate limiting, audit logs | P0 |
| NFR-PERF-01 | Android responsive on budget devices; async generation/publishing; image caching/pagination | P0 |
| NFR-PERF-02 | Backend modular monolith scales horizontally (stateless API, worker queues) | P1 |
| NFR-REL-01 | Job/publishing recovery after restart; no double-submit/double-charge/double-post | P0 |
| NFR-UX-01 | Modern minimalist monochrome, Inter; accessibility (48dp targets, contrast, TalkBack) | P0 |
| NFR-EXT-01 | New AI provider / social platform added via adapter/connector without core rewrite | P1 |
| NFR-COST-01 | Cost estimates always labelled; X per-post cost warned before publishing | P1 |
| NFR-PRIV-01 | Consent for human photos; retention/deletion; provider data-sharing disclosed per integration | P0 |

## 5. Constraints & assumptions

- Official APIs only; platform review processes (Meta App Review, LinkedIn/TikTok vetting, Pinterest Standard access, YouTube audit) are external dependencies with lead time — roadmap starts them early.
- BYOK means generation quality/cost/availability depend on user provider accounts; DigitalRoom must degrade honestly when keys/quota are absent.
- Existing V1 backend/web prototypes are absorbed/reworked, not assumed V2-complete; Android V1 build was stopped incomplete.

## 6. Optional feature prioritisation

Scored by value × complexity × external dependency (H/M/L): UTM builder (H/L/L → Phase 4, in Campaigns), QR generator (M/L/L → optional Phase 4), ad creative studio (H/M/M → Phase 5 candidate), link-in-bio (M/M/L → later), subtitles/voiceover (M/M/M → later), video studio (H/H/H → post-V2), email marketing (H/H/M → post-V2), leads/CRM (M/H/M → post-V2), landing-page builder (M/H/M → post-V2), influencer research (M/M/H → post-V2). None block V2 launch scope.
