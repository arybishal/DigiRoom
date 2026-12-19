# DigitalRoom — Product Blueprint V2 Documentation

**Product:** DigitalRoom — AI Digital Marketing & Creative Operating System
**Internal codename:** `MARKETING_OS_V2`
**Date:** 2026-12-19 · **Blueprint version:** V2 (Step 1 of the revised five-step roadmap)
**Status:** Documentation only. Step 2 (Core Platform Foundation) has **not** started and requires explicit user approval after [STEP_1_V2_COMPLETION_REPORT.md](STEP_1_V2_COMPLETION_REPORT.md).

DigitalRoom expands the AI Virtual Try-On Studio (V1) into a complete digital marketing hub: AI content, AI image and fashion photography (virtual try-on preserved as a specialised module), WordPress management, social media management, content calendar, SEO, campaigns, analytics, research, brand management, marketing automation and an asset library — Android first (Kotlin/Jetpack Compose), Next.js web later, one shared backend, bring-your-own-key AI providers.

The product name **DigitalRoom was chosen by the user on 2026-12-19**. Domain, trademark and app-store availability are **not verified** (see [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md)); the name must remain configurable through branding configuration, never hard-coded throughout the codebase.

## How to read this set

- **CONFIRMED** = decided by the user or verified from official documentation.
- **PROPOSED** = recommended in this blueprint, awaiting approval or implementation-phase validation.
- **UNVERIFIED** = claimed nowhere; must be checked against official sources before implementation relies on it.
- Integration capability claims trace to the research notes in `../research/` (official sources, accessed 2026-12-19). Nothing in this set invents endpoints, permissions, pricing or capabilities.

## Document map (35 files)

### Product
| Document | Contents |
|---|---|
| [README.md](README.md) | This map, conventions, status |
| [PRODUCT_VISION.md](PRODUCT_VISION.md) | Vision, users, positioning, principles, non-goals |
| [PRODUCT_BLUEPRINT_V2.md](PRODUCT_BLUEPRINT_V2.md) | Master blueprint: scope, modules, phases, decisions summary |
| [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) | Numbered FR/NFR per module, priorities, phase mapping |
| [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) | Behaviour, state and error rules across features |
| [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) | Detailed spec for Modules 01–15 + shared capabilities |
| [USER_FLOWS.md](USER_FLOWS.md) | Numbered end-to-end user flows |
| [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md) | DigitalRoom decision record, alternatives, verification checklist |
| [DECISION_LOG.md](DECISION_LOG.md) | ADR register (Confirmed/Proposed) + open questions |

### Design
| Document | Contents |
|---|---|
| [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) | Tokens, typography, components, accessibility |
| [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) | IA, navigation, interaction patterns, state rules |
| [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) | Screen specs + wireframes for critical workflows |

### Architecture
| Document | Contents |
|---|---|
| [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) | Whole-system architecture, module boundaries |
| [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) | Kotlin/Compose client architecture |
| [WEB_ARCHITECTURE.md](WEB_ARCHITECTURE.md) | Next.js/TypeScript client architecture |
| [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) | FastAPI modular monolith, workers, scheduler |
| [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) | Provider registry, adapters, task routing, jobs |
| [CONTENT_ENGINE_ARCHITECTURE.md](CONTENT_ENGINE_ARCHITECTURE.md) | Content generation/editorial pipeline |
| [WRITING_RULES_ENGINE.md](WRITING_RULES_ENGINE.md) | Rule model, inheritance, conflict resolution, compilation |
| [MARKETING_AUTOMATION_ARCHITECTURE.md](MARKETING_AUTOMATION_ARCHITECTURE.md) | Workflow engine, triggers, approvals |
| [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) | Connector framework, OAuth, token vault |
| [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) | WordPress REST/App Passwords design |
| [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) | Per-platform capability matrix and constraints |
| [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) | Publishing modes, scheduler, idempotency, recovery |
| [DATABASE_DESIGN.md](DATABASE_DESIGN.md) | Full schema, relationships, indexes, migrations |
| [API_SPECIFICATION.md](API_SPECIFICATION.md) | Versioned REST contract |
| [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) | Object storage, media pipeline, retention |
| [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) | AuthN/Z, secrets, publishing authorisation, privacy |
| [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) | Budgets, caching, queues, budget devices |
| [TESTING_STRATEGY.md](TESTING_STRATEGY.md) | Test levels, contract tests, fidelity, gates |
| [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md) | Dependency categories + licence register |
| [RISK_REGISTER.md](RISK_REGISTER.md) | Risks with likelihood/impact/mitigation/owner phase |
| [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) | Five steps, deliverables, approval gates |
| [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) | Measurable criteria per step |
| [TRACEABILITY_MATRIX.md](TRACEABILITY_MATRIX.md) | Requirement → feature → architecture → data → API → test → phase |
| [STEP_1_V2_COMPLETION_REPORT.md](STEP_1_V2_COMPLETION_REPORT.md) | Step 1 V2 final report + pending decisions |

## Relationship to V1

- V1 documentation (`../docs/`, 27 documents) and `../STEP_1_COMPLETION_REPORT.md` are **preserved unchanged** as the record of the Virtual Try-On Studio blueprint. Fashion Studio (Module 05) carries that product forward; where V1 and V2 conflict, V2 governs and the deviation is recorded in [DECISION_LOG.md](DECISION_LOG.md).
- Existing V1 implementation assets, stated honestly: a FastAPI try-on backend prototype (`../backend/`, automated tests passing) and a Next.js web prototype (`../web/`, production build passing) exist; the Android build was stopped incomplete. These are **not** the V2 product. V2 implementation (Steps 2–5) will absorb and rework them — backend modules become Fashion Studio/AI-engine seeds, web patterns inform the Step 5 client — under the V2 architecture, not by pretending the prototypes already satisfy it.
- The V1 mockup (`../mockup/index.html`, modern minimalist monochrome, Inter + Instrument Serif italic accents) remains the design-direction reference; V2 navigation and screens are specified in [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) and [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md).

## Roadmap at a glance

| Step | Name | Gate |
|---|---|---|
| 1 | Product Blueprint V2 (this set) | User approval of completion report |
| 2 | Core Platform Foundation | Android shell, backend, auth, workspace/brands, assets, integration framework |
| 3 | AI Creative & Content Engine | BYOK, writing rules, content editor, image studio, Fashion Studio |
| 4 | Marketing Operations | WordPress, social, calendar, publishing, SEO, campaigns, approvals |
| 5 | Web, Automation & Production | Next.js web, analytics, automation, teams, hardening, release |

Detail: [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md).
