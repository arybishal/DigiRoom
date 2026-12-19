# Try-On Studio — Web App (Step 4)

Next.js 15 (App Router) + TypeScript client for the AI Virtual Try-On Studio.
It is a **second client of the shared FastAPI backend** — no AI business logic,
provider adapters, or generation logic live here. The same account, model/product
libraries, provider configurations, projects and generation history are shared
with the Android app.

Design: modern minimalist monochrome (`#0A0A0A` / `#FFFFFF` / `#F2F2F0`),
Inter via `next/font/google` with Instrument Serif italic accents, hairline
dividers, pill buttons, custom CSS (no Tailwind). Responsive: sidebar on
desktop, bottom navigation on mobile.

## Run

```bash
cp .env.example .env.local   # set NEXT_PUBLIC_API_BASE_URL if not localhost:8000
npm install
npm run dev                  # http://localhost:3000
```

Production:

```bash
npm run build
npm run start
```

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `NEXT_PUBLIC_API_BASE_URL` | `http://localhost:8000` | Shared backend base URL; the app appends `/v1` |

## Routes

`/` (redirect), `/login`, `/register`, `/dashboard`, `/models`, `/models/[id]`,
`/products`, `/products/[id]`, `/try-on` (generate → poll → before/after compare
→ download/regenerate), `/gallery`, `/providers` (BYOK add/test/default/enable/
remove), `/projects`, `/settings` (profile, preferences, usage, delete account).

## Security notes

- Provider API keys are entered in the Providers page, sent **once** to the
  backend credential endpoint, and never stored in the browser
  (no `localStorage`, no cookies, no logs).
- Access token is kept in memory; the refresh token is kept in `localStorage`
  for this build so reloads restore the session.
  **Production:** move the refresh token to an `httpOnly`, `Secure`,
  `SameSite=Lax` cookie set by the backend/BFF, keep the access token in
  memory only, and CSRF-protect the refresh route
  (see `../docs/WEB_ARCHITECTURE.md` §4).
- Private/signed image URLs are served directly from the backend; the Next.js
  image optimiser is disabled so private URLs are not proxied through a
  shared cache.
- Errors use the shared `{ error: { code, message } }` envelope; list
  responses may be bare arrays or `{ items: [...] }`; relative `image_url`
  values are resolved against the API base.
