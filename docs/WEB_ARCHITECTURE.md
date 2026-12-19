# Web Architecture — AI Virtual Try-On Studio (Future Platform)

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Phase | Step 1 planning; implementation is Step 4 (CONFIRMED sequencing) |
| Platform | Next.js + TypeScript (CONFIRMED future platform) |

Related: [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [ANDROID_ARCHITECTURE.md](ANDROID_ARCHITECTURE.md) · [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md)

---

## 1. Purpose and non-goals

The web app is a **second client of the same backend**, not a second product. It
reuses: backend APIs, AI provider adapters, generation engine, database, object
storage, and authentication system (CONFIRMED). Android ships first; nothing in
Steps 2–3 may paint the web client into a corner, and nothing web-specific may leak
into the backend.

Non-goals for web v1: public marketing site beyond a landing page, public sharing
of results, SEO-driven content, admin console (separate design if ever needed).

## 2. How the web client consumes the shared APIs

- Same REST contract (`/v1`), same resources, same job lifecycle, same error
  taxonomy ([API_SPECIFICATION.md](API_SPECIFICATION.md)). Typed TypeScript client
  generated from the committed OpenAPI snapshot; CI checks client/server contract
  drift exactly as Android does.
- Same upload contract: presigned direct-to-storage PUT, validation polling,
  `ready`-only assets. Browser uploads use chunked/multipart where file size
  demands, with progress + resume; drag-and-drop is a web UX addition over the
  same endpoints.
- Same generation contract: estimate → create job (idempotency key) → poll with
  backoff → result with signed preview URLs. No web-only job states.
- Capability-driven UI: provider/model options, task types, parameter forms are
  built from `GET /providers` + `/providers/{slug}/models`, identical logic to
  Android. Adding a provider requires no web release.

## 3. Rendering split (PROPOSED)

| Surface | Rendering | Why |
|---|---|---|
| Landing / marketing / legal pages | Static (SSG) | Speed, SEO, no user data |
| Auth pages | SSR shell + client form | Fast first paint, no session data in HTML |
| App screens (Home, Studios, Try-On, Gallery, Settings) | Client-rendered app (CSR) behind auth, with SSR only for shell/metadata | Highly interactive, private data, signed URLs must never be baked into cached HTML |
| Result/library detail | CSR | Private, user-scoped, frequently changing |

Rules:

- **No private user data or signed URLs in SSR output, static pages, or CDN cache.**
  Authenticated API responses are `Cache-Control: private, no-store` (PROPOSED).
- Next.js server components/route handlers, if used as a backend-for-frontend, are
  limited to session cookie handling and API proxying for auth transport (§4);
  business logic stays in the shared backend. A BFF must not become a second
  backend.
- Image optimisation: derivatives from our storage are already sized/WebP; the
  Next.js image optimiser must not proxy private signed URLs through a shared cache
  without a privacy review (PROPOSED: serve derivatives directly via signed URLs).

## 4. Authentication and session differences

Same accounts and token model as Android
([SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) §6.1), different transport:

| Concern | Android | Web (PROPOSED) |
|---|---|---|
| Access token | Bearer header, memory/Keystore | Bearer header from memory, or httpOnly cookie via BFF |
| Refresh token | Keystore-backed encrypted storage | `httpOnly`, `Secure`, `SameSite=Lax` (or `Strict`) cookie; never readable by JS |
| CSRF | N/A (Bearer) | Required if cookies authenticate requests: SameSite + CSRF token on mutations, or Bearer-only API calls with cookie used solely for refresh |
| XSS impact | N/A | Tokens out of JS reach; strict CSP; no third-party scripts on app pages |
| Logout | Revoke refresh token | Revoke + clear cookies |

Recommended pattern (PROPOSED): refresh token in httpOnly cookie, short-lived
access token in memory, API called with Bearer header; refresh endpoint is the only
cookie-authenticated route and is CSRF-protected. Final pattern follows the auth
decision and domain layout (same-origin vs `api.` subdomain) — open question.

Provider API keys: entered in web UI exactly as on Android — sent once over TLS to
our API, encrypted server-side, never stored in browser storage, never returned.
Add-key page: password-type input, autocomplete off, no analytics on that page.

## 5. Feature parity and web-specific UX

Parity target: Home, Model Studio, Product Studio, Try-On Studio, Provider
Manager, Gallery/Projects, Settings — same modules, same names, same flows as
Android ([SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md)).

Web-appropriate adaptations (UX only, no contract changes):

- Wider layouts: library grids, side-by-side model/product/result in Try-On Studio,
  before/after compare slider with keyboard support.
- Drag-and-drop upload, paste-image-to-upload, bulk selection in Gallery.
- Keyboard shortcuts for power users (generate, regenerate, favourite) — documented
  in-app, never required.
- Downloads: original export, project ZIP via backend export endpoint.
- Camera capture: `getUserMedia` where permitted; file upload remains primary.

Explicitly not web-only: any generation capability, provider, pricing display, or
privacy control. If it matters, it exists on both clients or is a documented
platform limitation.

## 6. Shared design identity

- One design system, two implementations: tokens (colour, typography, spacing,
  radius, elevation) defined once in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) and
  exported as CSS custom properties (web) and Compose theme values (Android).
  Token changes are reviewed once, applied in both.
- Component names and states mirror each other (buttons, cards, chips, empty/
  error/loading states) so design reviews and QA checklists transfer.
- Responsive behaviour: mobile-first layouts scale to desktop; breakpoints and
  grid rules in [UI_UX_SPECIFICATION.md](UI_UX_SPECIFICATION.md). The web app must
  remain fully usable at phone widths (users will open result links on phones).
- Accessibility: WCAG 2.2 AA target (PROPOSED), keyboard navigation, focus states,
  reduced-motion respect — same bar as Android TalkBack support.

## 7. Performance, caching, offline

- Route-level code splitting; app shell cached; API data via a query cache
  (e.g. TanStack Query — PROPOSED) with stale-while-revalidate for libraries/
  gallery, mirroring Android cache policy.
- Images: derivatives-first, responsive `srcset` from derivative set, lazy loading
  below the fold; signed-URL expiry handled by refetch, never by persisting URLs.
- Offline: read-only cached browsing with clear indicator (service worker caching
  app shell + last-seen metadata); generation/uploads require connectivity, same
  rule as Android — no silent queueing of paid actions.
- Budgets (PROPOSED): LCP/INP/CLS targets set in Step 4; bundle budget per route;
  no third-party trackers on authenticated pages.

## 8. Security specifics

- Strict Content-Security-Policy, HSTS, `X-Content-Type-Options`, frame denial on
  app pages; dependency audit in CI; no `dangerouslySetInnerHTML` with user content
  (names/descriptions/instructions are text, always escaped).
- Signed URLs and tokens never in analytics, error reports, or URL query strings
  that get logged (download URLs are fetched via POST and used immediately).
- Session management UI parity: view/revoke devices (refresh-token list) in
  Settings on both clients.
- Same consent/privacy disclosures as Android before provider key entry and first
  generation ([SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)).

## 9. Deployment outline (PROPOSED, Step 4)

- Next.js app deployed independently of backend/Android (own CI/CD, preview
  environments per change, staged rollout); backend API versioning (§7 of API spec)
  guarantees old web builds keep working during deploys.
- Environments mirror backend: local/staging/production with matching API base
  URLs; staging never touches production user data or keys.
- Domain layout (open question): `app.<domain>` + `api.<domain>` vs single origin
  with path routing — decide with auth cookie design before Step 4.

## 10. What Step 1 must guarantee for web (checklist)

- [x] Backend has no Android-specific business logic or data shapes.
- [x] Auth model supports cookie refresh transport without schema change.
- [x] Design tokens are platform-neutral and documented once.
- [x] Upload/job/gallery contracts are client-agnostic (presigned URLs, polling).
- [x] Capability-driven UI data comes from API, not client hard-coding.
- [ ] Domain layout + auth transport final decision (Step 4 gate).
- [ ] Web performance/accessibility budgets quantified (Step 4).

## 11. Open questions

1. Domain layout and cookie/Bearer pattern (§4).
2. BFF (Next.js route handlers) vs direct browser→API calls (CORS, cookie scope).
3. Landing/marketing scope at web launch; SEO needs.
4. PWA installability/offline depth vs plain responsive web.
5. Browser support matrix (evergreen-only PROPOSED).
