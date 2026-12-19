# DigitalRoom — Web Architecture

**Product:** DigitalRoom — AI Digital Marketing Operating System
**Version:** Blueprint V2 · **Date:** 2026-12-19 · **Status:** Step 1 documentation only (no implementation authorised by this file); web is built in Step 5 (CONFIRMED roadmap), architecture fixed now so Android/backend decisions do not paint it into a corner.
**Name note:** "DigitalRoom" is user-confirmed (2026-12-19), overriding any template-spec "name not selected" text. Branding stays configurable — see [NAMING_AND_BRANDING.md](NAMING_AND_BRANDING.md).

**CONFIRMED vs PROPOSED.** CONFIRMED = user/brief decision; PROPOSED = this blueprint's recommendation, revisable at Step 5 start with the change recorded in [DECISION_LOG.md](DECISION_LOG.md); UNVERIFIED = third-party capability not confirmed from official sources, never to be promised in UI copy.

Sibling documents: [README.md](README.md) · [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) · [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md) · [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md) · [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) · [USER_FLOWS.md](USER_FLOWS.md) · [MODULE_SPECIFICATIONS.md](MODULE_SPECIFICATIONS.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) · [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) · [DECISION_LOG.md](DECISION_LOG.md)

---

## 1. Confirmed foundations

| # | Decision | Status |
|---|---|---|
| C1 | Web client: Next.js + TypeScript, built after Android (Step 5), sharing the same FastAPI backend and REST/OpenAPI contract. No AI/publishing/credential logic in the web tier. | CONFIRMED |
| C2 | Web navigation (16 areas): Dashboard, Content, Image, Fashion, WordPress, Social, Calendar, SEO, Campaigns, Research, Automation, Analytics, Brands, Assets, Integrations, Settings. | CONFIRMED |
| C3 | BYOK credentials/OAuth tokens never exposed to the frontend; entered once, encrypted server-side, masked metadata only in UI. | CONFIRMED |
| C4 | Workspaces + multiple brands + RBAC + brand-level permissions; brand isolation enforced by backend, reflected by UI. | CONFIRMED |
| C5 | Publishing modes manual / approval-based / configurable automatic under explicit permission; success only on confirmed external post ID. | CONFIRMED |
| C6 | UTC storage, IANA timezone display/scheduling. | CONFIRMED |
| C7 | Design: minimalist monochrome (`#0A0A0A` / `#FFFFFF` / `#F2F2F0`), Inter + Instrument Serif italic accents. | CONFIRMED |
| C8 | Fashion Studio virtual try-on preserved, separate from AI Image Studio object editing. | CONFIRMED |
| C9 | V1 web prototype absorbed/migrated, not discarded. | CONFIRMED |

Everything else is PROPOSED unless marked UNVERIFIED.

## 2. Role of the web client (PROPOSED)

Web is the **wide-canvas companion**, not a second product: same account, workspaces, brands, content, calendar, assets, connections, and job history as Android. It earns its place where a larger screen and keyboard matter — long-form content editing, calendar planning across brands/targets, analytics tables/exports, automation workflow building, bulk asset management, and team administration. Anything doable on web that changes state goes through the same API, permissions, approval, and publishing policy as Android. Feature parity is the goal for state-changing operations; presentation may differ (builder canvas on web, manage/approve on Android — see [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md)).

Explicit non-goals: no server-side rendering of private data for SEO (the app is behind auth; only marketing/auth pages are public), no offline-first PWA in Step 5 scope (installable shell + read cache is a later PROPOSED enhancement), no direct browser-to-provider/platform calls with user credentials (all third-party calls are backend jobs).

## 3. Next.js structure (PROPOSED)

Next.js App Router + TypeScript strict mode. Rendering split is defined in §5; structure below is the target shape, evolved from the V1 prototype's `src/app` + `src/lib` + `src/components` layout.

```
web/
  src/
    app/
      (public)/                 marketing landing, login, register,
                                password reset, OAuth return landing
      (app)/                    authenticated shell (sidebar + topbar)
        dashboard/              01
        content/                02 (+ writing-rules sub-routes for 03)
        image/                  04
        fashion/                05 (models, garments, try-on, history)
        wordpress/              06
        social/                 07 (per-platform sub-routes)
        calendar/               08
        seo/                    09
        campaigns/              10
        research/               12
        automation/             14 (list, builder, runs)
        analytics/              11
        brands/                 13
        assets/                 15
        integrations/           AI Provider Manager (BYOK), WordPress/social
                                connections overview, prompt library
        settings/               profile, workspace/team, notifications,
                                security, billing-adjacent (if ever)
      api/                      ONLY thin BFF auth/session routes if needed
                                (see §6); no business logic, no proxying of
                                domain API by default
    components/                 design-system components + shared composites
                                (asset picker, brand switcher, job progress,
                                approval banner, connection health)
    features/                   per-module hooks, view models, form schemas
      content/ image/ fashion/ wordpress/ social/ calendar/ seo/
      campaigns/ research/ automation/ analytics/ brands/ assets/
    lib/
      api/                      generated client from OpenAPI + hand-written
                                wrapper (auth, idempotency, error mapping)
      auth/                     session state, refresh, route guards
      tenancy/                  current workspace/brand context
      time/                     UTC <-> IANA timezone formatting/parsing
      design-tokens/            shared tokens (see §8)
    styles/                     global CSS, token variables
  public/                       static assets only (no user media)
```

Rules:

- Route segments map 1:1 to the 16 confirmed nav areas; module numbers (01–15) are documentation labels, not URL segments. Writing Rules (03) lives under Content + Brands (rule sets are brand-owned, edited in context) rather than as a 17th nav item — PROPOSED IA, confirm against [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md).
- Workspace/brand context: current workspace + brand in URL-independent app state with a visible switcher, persisted per user (server-side preference + local mirror). PROPOSED alternative — brand slug in the URL path — is better for shareable links and multi-tab work but complicates every route; decision needed at Step 5 start (§14). Either way, switching brand clears brand-scoped client caches so data never bleeds across brands in the UI.
- Server Components are used for shell/layout and public pages; interactive module screens are Client Components fed by the API client (§5). No module screen fetches private data in a Server Component with shared caching.

## 4. Route map for the 16 nav areas (PROPOSED)

| Nav area | Route(s) | Key screens |
|---|---|---|
| Dashboard | `/dashboard` | Due today, pending approvals, recent jobs/publishes, connection/quota warnings (read model) |
| Content | `/content`, `/content/[id]`, `/content/writing-rules` | Content list, editor with versions/variants, rule sets + evaluation reports (02 + 03) |
| Image | `/image`, `/image/[jobId]` | AI Image Studio generation/editing, history (04) |
| Fashion | `/fashion`, `/fashion/models`, `/fashion/garments`, `/fashion/try-on` | Virtual try-on studio, model/garment libraries, compare (05) |
| WordPress | `/wordpress`, `/wordpress/[siteId]` | Connected sites, health, post/media sync, publish targets (06) |
| Social | `/social`, `/social/[platform]`, `/social/accounts` | Per-platform accounts, variants, quotas, publish outcomes (07) |
| Calendar | `/calendar` | Month/week/agenda planning, drag-reschedule, timezone-explicit (08) |
| SEO | `/seo`, `/seo/[projectId]` | Briefs, on-page checks, Search Console insights (09) |
| Campaigns | `/campaigns`, `/campaigns/[id]` | Campaign grouping, timeline, goals (10) |
| Research | `/research`, `/research/[id]` | Research projects, sources, briefs (12) |
| Automation | `/automation`, `/automation/[id]/builder`, `/automation/runs` | Workflow list, visual builder, run history, kill-switch (14) |
| Analytics | `/analytics`, `/analytics/reports` | Normalised metrics, report builder/exports (11) |
| Brands | `/brands`, `/brands/[id]` | Brand profiles, brand kit, per-brand permissions (13) |
| Assets | `/assets` | Asset library, folders/tags, renditions, usage (15) |
| Integrations | `/integrations` | AI Provider Manager (BYOK), connection overview, prompt library |
| Settings | `/settings/*` | Profile, team/roles, notifications, security, workspace settings |

Public routes: `/` (marketing/redirect), `/login`, `/register`, `/reset-password`, OAuth callback landing (backend-owned callback; web landing only displays outcome). All `(app)` routes require an authenticated session; unauthenticated access redirects to login with a safe return path (allow-listed, no open redirect).

## 5. SSR / CSR split (PROPOSED)

- **Public pages** (marketing, login, register): statically rendered / SSR with full SEO metadata; no user data.
- **Authenticated app:** client-rendered data. The shell (sidebar/topbar skeleton) may be server-rendered for first paint, but **no private data is rendered or cached on the server**: no brand content, calendar items, asset URLs, or analytics in SSR output, RSC payloads, or shared CDN/Next data cache. Reasons: per-user/per-brand authorisation, signed media URLs, and the catastrophic failure mode of one brand's data served from a shared cache to another. `Cache-Control: private, no-store` on authenticated HTML/API responses (API sets its own; web tier must not override).
- Data fetching in the app uses a client query cache (PROPOSED: TanStack Query) keyed by workspace + brand + resource, with stale-while-revalidate for lists, explicit invalidation on mutations, and polling for non-terminal jobs (backoff, pause when tab hidden). Optimistic updates only for low-risk local-feeling actions (rename, tag); never optimistic for approve/publish/schedule outcomes — those wait for server confirmation and show pending state.
- Next.js image optimisation stays **disabled for private/signed media** (as in V1) so private URLs are not proxied through a shared optimiser cache; public marketing images may use it. Media is served from object storage/CDN via short-lived signed URLs issued by the backend.
- Streaming/Suspense is used for shell + panel loading states, not as a reason to move private fetching server-side.

## 6. Auth session design (PROPOSED; fixes V1's known gap)

V1 web kept the access token in memory but the refresh token in `localStorage`, with its README explicitly flagging the production move. V2 web auth:

- **Refresh token:** `httpOnly`, `Secure`, `SameSite=Lax` (Strict if OAuth return flows allow — PROPOSED Lax for callback compatibility) cookie set by the backend (or a thin BFF auth route if the API is on another origin), path-scoped to the refresh endpoint, rotating on each use with reuse detection server-side.
- **Access token:** short-lived, held **in memory only** (never `localStorage`/`sessionStorage`, never a JS-readable cookie). On page load, a silent refresh exchanges the cookie for a fresh access token; failure → login.
- **CSRF:** refresh/logout and any cookie-authenticated endpoint require a CSRF token (double-submit or custom-header check) plus Origin/Referer validation; state-changing domain API calls use the Bearer access token (not ambient cookie auth), which removes CSRF exposure for the domain API by construction.
- **Origin strategy (PROPOSED):** web app and API under one registrable domain (e.g. `app.` + `api.` subdomains, or same-origin path routing) so cookies and CORS stay simple and strict. CORS allow-list contains exactly the web origin(s); no wildcard with credentials, ever.
- Session UX: idle/absolute session policy from [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md); session-expired preserves unsaved editor drafts locally (browser storage for draft text only — never tokens, never credentials) and restores them after re-login with a clear notice.
- Credential entry (BYOK keys, WordPress application passwords): password-type fields, `autocomplete` controlled, value sent once over TLS to the write-only backend endpoint, cleared from component state immediately after submit, never logged, never in analytics/error reports. OAuth connect buttons start the backend-owned flow; the browser never receives platform tokens.

## 7. API client generation from OpenAPI (PROPOSED)

- The backend OpenAPI document ([API_SPECIFICATION.md](API_SPECIFICATION.md)) is the contract; TypeScript types + a typed client are generated in CI (e.g. `openapi-typescript` + a thin fetch wrapper, or an equivalent generator vetted in [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md)). Generated code is committed or built in CI with a drift check — a backend contract change that breaks web fails the build, not production.
- Hand-written wrapper responsibilities: base URL, access-token injection, single-flight refresh on 401, idempotency-key generation per user intent, error-envelope mapping to typed errors, request IDs for support, timezone header/context where the API requires it.
- V1's tolerant parsing (bare array vs `{items:[...]}`, relative `image_url` resolution) is retired: V2 API responses have one shape, absolute or consistently-resolved media URLs, and cursor pagination everywhere. Client code must not reintroduce shape-guessing.
- Realtime: polling baseline (jobs, publish outcomes, approvals); Web Push (PROPOSED Step 5) for publish/approval terminal states; SSE/websockets only if a measured need appears (collaborative editing is not in Step 5 scope).

## 8. Shared design tokens and styling (PROPOSED)

- One token source of truth shared with Android: colour (`#0A0A0A`, `#FFFFFF`, `#F2F2F0` + derived greys/states), typography (Inter; Instrument Serif italic for accents only), spacing, radii (pill buttons), hairline dividers, elevation, motion durations. Tokens defined once (PROPOSED: JSON/CSS variables in the web repo mirrored to Android theme values, or a small shared package if a monorepo is adopted — §14) and documented in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md). Hard-coded hex values in components are a review failure.
- Styling approach: V1 used custom CSS with no Tailwind. PROPOSED: keep CSS variables + component-scoped styles (CSS Modules) to preserve the exact monochrome language and avoid utility-class drift, unless Step 5 team preference strongly favours Tailwind with tokens mapped into its theme — either is acceptable if tokens remain the source of truth and the visual result matches [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md). Decision recorded at Step 5 start.
- Fonts: self-hosted/subset Inter + Instrument Serif via `next/font` local files (V1 used `next/font/google`; self-hosting avoids a third-party request and layout shift — PROPOSED), `font-display: swap`, preloaded only for weights actually used.
- Accessibility: WCAG 2.2 AA target (PROPOSED): visible focus, keyboard-complete editor/calendar/builder alternatives, sufficient contrast within the monochrome palette (grey text on `#F2F2F0` is the risk area — test, don't assume), reduced-motion respect, semantic landmarks for the 16-area nav.

## 9. Responsive behaviour (PROPOSED)

Breakpoints (align with [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md)): `≥1280` full sidebar + content + optional inspector panel; `1024–1279` collapsible icon sidebar; `768–1023` top bar + drawer nav, single-column content with panel overlays; `<768` mobile web: bottom navigation mirroring Android's five tabs (Home/Create/Calendar/Assets/Workspace) with the 16 areas reachable via Workspace/Create hubs — mobile web is a companion, Android remains the primary mobile client.

- Tables (analytics, assets, members) collapse to card lists or horizontally scrollable regions with sticky first columns; never shrink text below readable size to fit.
- Calendar: month → week → agenda as width narrows; drag interactions get tap-to-move equivalents on touch.
- Editor: inspector/variant panels become bottom sheets on narrow screens; writing-rules report remains reachable without losing draft state.

## 10. Editor, calendar, and automation-builder web adaptations (PROPOSED)

- **Content editor:** the fullest editor surface — block-lite model shared with Android (headings, paragraphs, lists, links, image/asset blocks, embeds where supported), channel-variant tabs (WordPress article, per-platform captions), writing-rules panel with live evaluation report, version history/diff, approval actions in-context. Serialisation is to the backend canonical model; Gutenberg block markup conversion is backend-side. Editor library choice (e.g. ProseMirror/TipTap-class) is a Step 5 decision vetted for licence, bundle size, and canonical-model fit in [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md); building a bespoke rich-text editor is explicitly not proposed.
- **Image/Fashion studios:** side-by-side prompt/parameters + canvas/compare, history strip, asset picker drawer, job progress with honest provider/model/cost-estimate labelling. No client-side generation; all results are backend jobs.
- **Calendar:** multi-brand/target filtering, month/week/agenda, drag-reschedule with server validation (quota/conflict/policy warnings returned by API), timezone selector always visible, bulk actions gated by permission.
- **Automation builder:** visual node/edge canvas (trigger → conditions → actions, approval steps) with a form-based inspector, validation mirroring backend rules, dry-run, version history, and run-history overlay. Canvas library choice is Step 5 (licence/bundle/ accessibility of keyboard alternative required — a canvas-only builder with no list/form equivalent is not acceptable). Android manages/approves; web builds — one workflow definition model served by the backend.
- **Analytics:** tables first, charts second; exports (CSV) generated by backend jobs for large ranges; delay/completeness labels rendered wherever the API provides them.

## 11. Performance (PROPOSED; budgets in [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md))

- Route-level code splitting per nav area; editor/builder/chart libraries lazy-loaded only on their routes. Bundle budget per route enforced in CI (PROPOSED starting point: initial app shell JS < 250 KB gzipped; heavy routes justified individually).
- Lists virtualised where counts can grow (assets, content, analytics rows); cursor pagination from the API; thumbnail renditions in grids, full assets only in detail/compare.
- Core Web Vitals targets for public pages (LCP/CLS/INP in the "good" band) and interaction-latency targets for app routes measured with real-user monitoring (privacy-scrubbed) in Step 5.
- No private data in CDN/shared caches (§5); static assets content-hashed and long-cached; API responses `private, no-store` unless the API explicitly marks a response cacheable.
- Images: responsive `srcset` from backend renditions for public/marketing; private media via signed URLs with rendition sizes matched to display.

## 12. Deployment (PROPOSED)

- Web tier is stateless: containerised Next.js (standalone output) or platform-hosted equivalent, deployed independently of the backend with version compatibility against the API contract (web must tolerate the previous API minor version during rollouts; API changes are backward-compatible within `/v1` or versioned).
- Environments mirror backend (§13 of [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md)): local, staging (connector sandboxes/test accounts), production. Environment config via injected variables; only `NEXT_PUBLIC_*` values reach the browser and they must never contain secrets (API base URL and public keys only).
- Security headers: strict CSP (no inline script except framework-required nonces/hashes), `X-Content-Type-Options`, `Referrer-Policy`, frame-ancestors denial for app routes, HSTS at the edge. CSP must allow signed-media origins and FCM/Web Push endpoints explicitly, not via wildcards.
- Preview deployments per pull request against staging API (no production credentials/data in previews); production deploys gated by CI (typecheck, lint, unit/component tests, contract drift check, bundle budget, accessibility checks).
- Rollback is redeploy-previous; database/API rollbacks are backend concerns and must not be required for a web-only rollback.

## 13. V1 web prototype absorption (honest status)

Inspected 2026-12-19 (`../web`): Next.js 15.5 App Router + React 19 + TypeScript, custom CSS (no Tailwind), monochrome design with Inter via `next/font/google` + Instrument Serif accents, sidebar desktop / bottom nav mobile, routes `/login`, `/register`, `/dashboard`, `/models(/[id])`, `/products(/[id])`, `/try-on`, `/gallery`, `/providers`, `/projects`, `/settings`; `src/lib/api.ts` + `src/lib/auth.tsx`; access token in memory, **refresh token in `localStorage`** (flagged in its own README); image optimiser disabled for private URLs; tolerant list/URL parsing; no test suite present in the prototype.

Absorption plan (PROPOSED, Step 5):

- Keep: design language/tokens, shell patterns (sidebar/bottom nav), try-on flow screens as the seed of `/fashion`, providers screen as the seed of `/integrations`, API-wrapper patterns (error envelope, refresh-on-401) rewritten over the generated client.
- Replace: auth storage (httpOnly refresh cookie + in-memory access + CSRF, §6), route map (V1 models/products/gallery/projects fold into Fashion/Assets/Brands/Campaigns per §4), hand-written DTOs (generated from OpenAPI), tolerant parsing (single response shape), Google-hosted fonts (self-hosted subsets).
- Add: the 11 nav areas with no V1 equivalent (Content, Image, WordPress, Social, Calendar, SEO, Campaigns, Research, Automation, Analytics, Brands), workspace/brand context, approvals, notifications, test suite (unit/component/e2e for critical flows), accessibility and bundle-budget CI gates.
- Estimates must not treat the prototype as "web mostly done": it proves the design language and try-on client flow, roughly one of sixteen areas.

## 14. Open questions / proposed decisions needing confirmation

1. Brand context in URL path vs app state (shareable links/multi-tab vs simpler routing) — PROPOSED app state for Step 5, revisit if link-sharing demand appears.
2. Styling system: CSS Modules + tokens (PROPOSED, continuity with V1) vs Tailwind with token theme.
3. Editor and workflow-canvas library choices — Step 5, licence/bundle/accessibility vetted.
4. Monorepo (shared tokens/types with backend-adjacent tooling) vs separate web repo — PROPOSED: keep web in the existing project tree; share tokens by generated artefact, not by importing backend code.
5. Web Push scope and PWA installability in Step 5 vs later.
6. Marketing site scope (single landing vs full site/CMS) — outside the app architecture; confirm separately so it does not block Step 5.

## 15. Client state, forms, and data-fetching contract (PROPOSED)

- **Server state** (content, calendar, assets, jobs, quotas, analytics) lives in the query cache keyed by workspace + brand + resource + filters; components read from cache hooks, never fetch ad hoc. Mutations invalidate or patch the affected keys explicitly; blanket cache clears are reserved for brand/workspace switch and logout.
- **UI state** (panel open/closed, selection, builder canvas viewport, editor cursor) is local component state or URL search params where shareability/back-button behaviour matters (filters, calendar view/date, analytics range). Global client stores are limited to session, tenancy context, and toast/notification surfaces — no Redux-style mirror of server data.
- **Forms:** schema-validated (shared validation rules mirrored from API schemas where practical, server remains authoritative), inline field errors from the API error envelope mapped back to fields, submit buttons disabled only with a visible pending state, and unsaved-changes guards on editor/builder/settings routes. Credential forms follow §6 (clear-on-submit, never persisted).
- **Polling discipline:** job/publish status polls only while the tab is visible and the job is non-terminal, with exponential backoff and a terminal-state stop; list screens do not poll by default (manual refresh + mutation invalidation + push where available).
- **Error surfaces:** route-level error boundaries per nav area (one module crashing must not white-screen the shell), inline retry for data errors, permission errors naming the missing grant, connection errors deep-linking to Integrations. Request IDs are copyable for support; raw provider/platform error bodies are never rendered.

## 16. Accessibility and localisation (PROPOSED)

- Keyboard-complete operation for shell navigation, editor, calendar (including reschedule without drag), automation builder (list/form equivalent to the canvas), and all dialogs/menus with visible focus and focus trapping/restoration.
- WCAG 2.2 AA: contrast verified for grey-on-`#F2F2F0` secondary text, status never conveyed by colour alone, form errors programmatically associated, charts paired with data tables.
- Strings externalised from Step 5 start (no hard-coded UI copy in components), locale-aware date/time/number formatting with explicit IANA timezone labels in calendar/scheduling surfaces, RTL verified before any RTL locale ships.
- Reduced-motion media query respected; no auto-playing media in app routes.

## 17. Testing outline (PROPOSED; detail in [TESTING_STRATEGY.md](TESTING_STRATEGY.md))

- **Unit/component:** design-system components, form validation, timezone conversion (including DST edges), permission-gated rendering, error-envelope mapping — with a mocked API client.
- **Contract:** generated client compiles against backend OpenAPI in CI; recorded-fixture tests for critical responses (job lifecycle, publish outcomes, quota warnings).
- **End-to-end (staging API + test accounts):** login/session refresh, brand-switch isolation (no cross-brand data flash), content create → rules report → approval → schedule, Fashion try-on job lifecycle, connection-expiry surfacing, automation builder save/validate/dry-run.
- **Visual/accessibility:** screenshot tests for shell + module empty/loading/error states in design tokens; automated a11y checks in CI plus manual keyboard/screen-reader passes before Step 5 launch.
- **Performance gates:** bundle budgets per route, Lighthouse-class checks on public pages, interaction-latency checks on calendar/editor with seeded large datasets.

## 18. Security headers and browser hardening checklist (PROPOSED)

1. CSP: `default-src 'self'` baseline; script sources nonce/hash-based; connect/img/media sources explicitly allow API origin, signed-media/CDN origins, and push endpoints; `frame-ancestors 'none'` for app routes; report-uri/report-to monitored in staging then production.
2. Cookies: refresh cookie per §6; no other cookies without a documented purpose; analytics cookies only with consent per [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
3. Storage: `localStorage`/`sessionStorage` hold only non-sensitive preferences and unsaved draft text (clearly scoped, purged on logout); never tokens, credentials, or signed URLs beyond their immediate use.
4. Third-party scripts: none in authenticated routes by default; any analytics/support widget is a reviewed exception with CSP + privacy sign-off.
5. Dependency hygiene: lockfile committed, automated vulnerability scanning in CI, major framework upgrades scheduled (Next.js/React) rather than deferred until forced.

## 19. Internationalisation, SEO, and public-surface boundaries (PROPOSED)

- Authenticated app routes are `noindex` and excluded from sitemaps; only marketing/auth pages carry SEO metadata, Open Graph tags, and structured data. The app must never leak brand/content names into public metadata, error pages, or share previews.
- Locale routing (path prefix vs preference) is decided with the first non-English locale; architecture keeps strings externalised (§16) so either choice is mechanical. Dates/times always render with an explicit timezone where scheduling is involved, regardless of locale.
- Public pages and the app share design tokens but not data-fetching code paths; a marketing CMS, if adopted, is a separate concern that cannot read app data.

## 20. Browser support and progressive enhancement (PROPOSED)

- Supported: current and previous major versions of Chrome, Edge, Firefox, and Safari (desktop + mobile Safari/Chrome); the automation builder and editor declare their minimum requirements in-product rather than failing silently on old browsers.
- Core flows (login, approvals, calendar view, publish actions) work without optional enhancements (Web Push, drag-and-drop, clipboard APIs) via fallbacks; enhancements layer on top and are feature-detected.
- No reliance on third-party cookies for any app function; embedded third-party content (platform previews) is sandboxed/allow-listed or replaced with backend-fetched metadata.

## 21. Observability on web (PROPOSED)

- Client error reporting (scrubbed, §18) grouped by route area with release/version tags; source maps uploaded privately to the error tracker, never served publicly.
- Real-user performance beacons (LCP/INP/CLS on public pages, interaction latency on app routes) aggregated without user/content identifiers; API request IDs attached to error reports for backend correlation.
- Uptime/status communication: maintenance and platform/provider outage banners driven by backend status flags, so web and Android tell the same story during incidents.

- Synthetic checks from outside the deployment verify login page, shell load, and API health independently, so a web-tier failure is distinguishable from a backend failure in the first minute of an incident.
- Deploy markers annotate error/performance graphs; a release that regresses error rate or INP beyond agreed thresholds is rolled back first and investigated second.
