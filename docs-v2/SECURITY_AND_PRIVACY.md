# DigitalRoom — Security and Privacy

- **Product:** DigitalRoom — AI Digital Marketing Operating System (expansion of AI Virtual Try-On Studio)
- **Blueprint:** V2 · **Date:** 2026-12-19 · **Status:** Step 1 (S1) documentation only — no implementation authorised by this document
- **Roadmap context:** S1 Blueprint → S2 Foundation → S3 AI Creative/Content → S4 Marketing Ops → S5 Web/Automation/Production (see [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md))
- **Related:** [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md) · [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md) · [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) · [WORDPRESS_INTEGRATION.md](WORDPRESS_INTEGRATION.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md) · [RISK_REGISTER.md](RISK_REGISTER.md)
- **Research basis:** `../research/` (wordpress-searchconsole, meta-platforms, social-platforms-2, fashn-replicate, gemini-openai), official sources accessed 2026-12-19. Provider facts below are labelled **VERIFIED** (confirmed on an official page in that research) or **UNVERIFIED** (not confirmed; must be re-checked before implementation or any user-facing promise).

> This is a specification, not a compliance certification. Legal review (privacy policy, terms, regional law, platform review requirements) is an S5 production gate, and several platform approvals (Meta App Review, LinkedIn Community Management, TikTok Direct Post audit, Pinterest Standard access, Google OAuth verification) are launch gates for serving other people's accounts — see §15 and [RISK_REGISTER.md](RISK_REGISTER.md).

---

## 1. Confirmed vs proposed

### 1.1 CONFIRMED (product decisions carried into V2)

- DigitalRoom has 15 modules: dashboard, content, writing rules, image, fashion try-on, WordPress, social (Instagram/Facebook/LinkedIn/Pinterest/TikTok/YouTube/X/Threads), calendar, SEO, campaigns, analytics, research, brands, automation, assets.
- Clients: Android (Kotlin/Compose) first, Next.js/TypeScript web later; one shared FastAPI backend; PostgreSQL + Alembic; Redis + workers; S3-compatible object storage; REST/OpenAPI; modular monolith (see [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md)).
- **BYOK AI keys** (FASHN, Gemini, OpenAI, Replicate) plus **OAuth tokens** for WordPress/social/Search Console. Credentials are encrypted at rest, **never sent to any frontend**, and **never logged**.
- **Workspaces + brands + RBAC + brand-level permissions**, with brand isolation: access to one brand never implies access to another.
- Publishing supports manual, approval-based, and automatic modes; automatic publishing requires **explicit authorisation** (§13). All scheduling stores UTC plus an IANA timezone; publish operations are idempotent (see [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md)).
- **Human model photos are private assets.** They require consent and are **adults-only** (18+); no try-on or generation involving minors, no exceptions.
- External providers have materially different retention/training policies; the product must document and surface those differences rather than promise a uniform policy (§11).

### 1.2 PROPOSED (this document recommends; needs approval / Step-2 decision)

- Exact role set and permission matrix (§4), social sign-in (§3.3), 2FA timing (§3.4), token lifetimes (§3.2), envelope-encryption construction (§6), retention periods (§10), rate-limit numbers (§9.3), and audit-log retention (§9.4).
- Anything marked PROPOSED must be recorded in the decision log when accepted; until then it is not a commitment to users.

---

## 2. Threat model

### 2.1 Assets, in descending sensitivity

1. **Spendable credentials:** BYOK AI keys (directly spend the user's provider balance), OAuth refresh tokens and WordPress Application Passwords (can publish as the brand — reputational damage), platform app secrets.
2. **Human model photos** and generated likeness imagery (privacy, non-consensual imagery abuse).
3. **Brand content before publication** (unreleased campaigns, client work), writing rules, research notes.
4. **Account credentials and sessions**; workspace membership and role data.
5. **Analytics/SEO snapshots** (competitively sensitive), usage and cost metadata, audit logs.

### 2.2 Threats and primary controls

| Threat | Example | Primary controls (section) |
|---|---|---|
| Credential theft | DB leak, log leak, client exposure → attacker spends BYOK balance or publishes as brand | Envelope encryption + KMS outside DB, never to frontend, never logged, last-4/fingerprint display only (§6, §7) |
| Cross-workspace / cross-brand access (IDOR) | Guessing IDs, stale membership, client-trusted brand ID | Server-side authorisation on every operation, scoped queries, brand-level permissions (§4) |
| Account takeover | Credential stuffing, session theft, refresh-token replay | Argon2id, rotating refresh with reuse detection, throttling, 2FA roadmap (§3) |
| OAuth attacks | CSRF on callback, open redirect, scope escalation, token leakage via referrer/logs | PKCE, state, exact redirect allowlist, scope minimisation (§5) |
| SSRF | User supplies a WordPress/research URL pointing at cloud metadata or internal services | Egress allowlisting, DNS/IP validation, redirect re-validation, no internal ranges (§8.3) — **critical** |
| Prompt injection | Research/web page content instructs the AI to leak brand rules, change tone, or publish | Untrusted-content fencing, tool/action separation, human approval gates (§8.4) |
| Malicious uploads | Polyglot files, decompression bombs, SVG script, EXIF location leak | Type sniffing, re-encode, size/pixel caps, metadata stripping (§8.1) |
| Non-consensual imagery | Uploading someone else's photo, sexualised edits, minors | Consent attestation, adults-only, provider moderation, reporting/takedown path (§14) |
| Publishing abuse | Compromised or over-privileged member auto-publishes spam; automation loops | Explicit authorisation, approval records, kill switch, per-account quotas (§13) |
| Platform-policy abuse | Fake engagement, bulk unsolicited posting, scraping against ToS | Guardrails: own-account publishing only, no engagement automation (§14.3) |
| Provider-side retention | Photos retained/trained on beyond user expectation | Per-provider disclosure, safest input mode per provider (§11) |
| Webhook forgery | Fake "generation complete"/"published" callbacks | Signature verification where offered, treat webhooks as hints, re-fetch authoritative state (§12) |
| Abuse of our API | Scraping, generation flooding on shared quotas (e.g. YouTube project quota) | Rate limiting, per-workspace quotas, cost caps (§9.3) |

### 2.3 Trust boundaries

Android/web clients are **untrusted** (assume rooted device, inspected traffic, modified app). The API and workers are trusted. Object storage is private by default. Every external provider and every user-supplied URL is a third party with its own policy. Anything arriving from the web (research fetches, SEO crawls, competitor pages) is **data, never instructions** (§8.4).

---

## 3. Authentication (authN)

### 3.1 Passwords (PROPOSED parameters)

- Hash with **Argon2id** (fallback bcrypt only if Argon2id is unavailable in the chosen stack), per-user salt, parameters tuned to ~250–500 ms on production hardware and revisited yearly. Plaintext passwords never logged, never emailed.
- Minimum length and breached-password screening (k-anonymity range check) at signup/reset; no forced periodic rotation.
- Password reset: single-use, short-lived (≤1 h) token, delivered by email, invalidates all refresh-token families on use; reset responses must not reveal whether an account exists.

### 3.2 Sessions and tokens (PROPOSED lifetimes)

- Short-lived **JWT access token** (≤15 min) + **rotating refresh token** (≤30 days, absolute cap ≤90 days) with **reuse detection**: presenting an already-rotated refresh token revokes the whole family and forces re-login.
- Refresh tokens stored hashed server-side, bound to a device/session record so users can list and revoke sessions; revocation on password change, 2FA change, account deletion, and workspace removal (for workspace-scoped sessions).
- Web: refresh token in an `HttpOnly`, `Secure`, `SameSite` cookie; access token in memory only (never `localStorage`). Android: refresh token in Keystore-backed encrypted storage; no tokens in logs, analytics, or crash reports.
- JWT signing keys are platform secrets (§7), rotatable with overlapping `kid` support; algorithms pinned server-side (no `alg` negotiation from the token).

### 3.3 Social sign-in (PROPOSED)

- "Sign in with Google" (and Apple if iOS ever ships) via OpenID Connect with PKCE, state, and nonce; verify ID-token signature, issuer, audience, expiry. Social sign-in authenticates the **DigitalRoom user only** — it must never silently double as a publishing connection; connecting a social/WordPress account is a separate, explicit OAuth grant (§5) so scopes and consent stay clear.
- Account linking only after re-authentication; an email match alone never merges accounts.

### 3.4 Two-factor authentication — timing (PROPOSED)

- **S2 Foundation:** design schema/hooks for TOTP; ship session listing/revocation and login throttling first.
- **Before any multi-customer launch (S4/S5 gate):** TOTP 2FA available to all, **required** for workspace owners/admins and for anyone who can connect integrations or enable automatic publishing. Recovery codes single-use, stored hashed.
- Rationale: a single compromised owner account can spend BYOK balances and publish to every connected brand account; 2FA is a launch gate, not a nice-to-have.

### 3.5 Login abuse controls

Per-account and per-IP throttling with exponential backoff, generic error messages, CAPTCHA/step-up after repeated failures (PROPOSED thresholds in [API_SPECIFICATION.md](API_SPECIFICATION.md)), and alerting on impossible-travel/credential-stuffing patterns once observability exists (S5).

---

## 4. Authorisation (authZ): workspaces, brands, RBAC

### 4.1 Model (CONFIRMED shape; role names PROPOSED)

- A **workspace** contains members and brands. A **brand** contains content, assets, connections (WordPress/social/Search Console), calendars, campaigns, analytics. Every row that belongs to a brand carries `workspace_id` + `brand_id`; every query is scoped by both (see [DATABASE_DESIGN.md](DATABASE_DESIGN.md)).
- Workspace role grants a ceiling; **brand-level permissions** grant actual access per brand. A member with no grant on a brand cannot see that it exists (404, not 403, to avoid enumeration).
- Authorisation is checked **server-side on every operation**, including background jobs at execution time (membership/permission may have changed since scheduling). Client-supplied IDs are never trusted.
- Support/admin access to production data is role-based, least-privilege, time-boxed, and audited; support can **never** view plaintext credentials (§6).

### 4.2 Proposed roles

| Role | Intent |
|---|---|
| `owner` | Billing/workspace ownership, delete workspace, manage owners. At least one per workspace; last owner cannot be removed. |
| `admin` | Members, brands, connections, automation policy; cannot delete workspace or transfer ownership. |
| `editor` | Create/edit/approve/schedule content for granted brands; publish manually. |
| `creator` | Create/edit own drafts and generate media for granted brands; cannot approve or publish. |
| `viewer` | Read-only for granted brands (content, calendar, analytics). |
| `client-approver` | External approver: sees only items submitted for approval on granted brands, can approve/reject with comment; no asset library, no connections, no analytics beyond the item. |

### 4.3 Permission matrix (PROPOSED; ✓ = allowed, — = denied, ◐ = own items / submitted items only)

| Capability | owner | admin | editor | creator | viewer | client-approver |
|---|:-:|:-:|:-:|:-:|:-:|:-:|
| Manage workspace, billing, delete workspace | ✓ | — | — | — | — | — |
| Invite/remove members, assign roles & brand grants | ✓ | ✓ | — | — | — | — |
| Create/delete brands | ✓ | ✓ | — | — | — | — |
| Connect/disconnect integrations, manage credentials | ✓ | ✓ | — | — | — | — |
| Enable automatic publishing / automation rules | ✓ | ✓ | — | — | — | — |
| View content, calendar, assets, analytics (granted brands) | ✓ | ✓ | ✓ | ✓ | ✓ | ◐ |
| Create/edit drafts, upload assets, generate AI media | ✓ | ✓ | ✓ | ✓ | — | — |
| Edit others' drafts | ✓ | ✓ | ✓ | — | — | — |
| Submit for approval | ✓ | ✓ | ✓ | ✓ | — | — |
| Approve/reject submitted content | ✓ | ✓ | ✓ | — | — | ◐ |
| Publish manually / schedule | ✓ | ✓ | ✓ | — | — | — |
| Delete published-post records, disconnect accounts | ✓ | ✓ | — | — | — | — |
| Export workspace/brand data | ✓ | ✓ | — | — | — | — |
| View audit log | ✓ | ✓ | — | — | — | — |

Rules that override the matrix: nobody approves their own submission when the brand requires separation of duties (PROPOSED brand setting, default on for client brands); `client-approver` grants expire by default (PROPOSED 90 days, renewable); role/grant changes take effect immediately and revoke affected sessions' cached permissions.

---

## 5. OAuth security (WordPress.com, social, Search Console, YouTube)

Applies to every authorization-code flow; self-hosted WordPress Application Passwords are covered in §15.1.

- **PKCE (S256) on every flow** that supports it (X requires it; Google/LinkedIn/Pinterest/TikTok support it — per-platform support to confirm at implementation, UNVERIFIED where research is silent); `state` is a high-entropy, single-use, server-stored value bound to the initiating user + workspace + brand, expiring in ≤10 minutes. `nonce` where OIDC is involved.
- **Redirect URI validation:** exact-match against a pre-registered allowlist per platform app; no wildcards, no user-supplied redirect targets, no open redirector on our own domain. Mobile deep-link callbacks use verified app links / custom scheme + PKCE, never token-in-URL.
- **Scope minimisation:** request the narrowest scopes for the feature being connected, incrementally (e.g. connect for publishing first; add insights scopes only when analytics is enabled). Concrete per-platform sets are in §15. Never request ads, messaging, or follower-list scopes DigitalRoom does not use — excess scopes slow App Review and widen breach impact.
- Code exchange and all token use happen **server-side only**; app secrets never ship in Android/web bundles. Tokens go straight into the vault (§6); the frontend receives only connection metadata (account name, avatar, scopes granted, expiry, status).
- Validate granted scopes on callback (users/platforms may grant fewer); store the granted set and degrade features gracefully instead of failing later at publish time.
- Handle revocation/expiry as a normal state: connection health checks, refresh-ahead-of-expiry jobs where refresh tokens exist, and a clear reconnect flow. Research-verified lifetimes that force this design: Meta long-lived tokens ~60 days; Threads long-lived 60 days (refresh after 24 h, expired tokens cannot refresh); LinkedIn access tokens 60 days with programmatic refresh restricted to approved partners (plan re-consent); Pinterest access ~30 days / refresh 60 days with continuous refresh; TikTok access ~2 h / refresh ~180 days (refresh lifetime UNVERIFIED); X access ~2 h with `offline.access` for refresh; Google refresh tokens expire in 7 days while the OAuth consent screen is in Testing.
- Disconnect = revoke at the provider where a revoke endpoint exists, then destroy local token material (§6.3). Provider revoke-endpoint availability per platform is UNVERIFIED in current research — confirm per connector in [INTEGRATION_ARCHITECTURE.md](INTEGRATION_ARCHITECTURE.md).

---

## 6. Token and credential vault (BYOK keys + OAuth tokens)

### 6.1 Envelope encryption (PROPOSED construction)

- Each credential gets a fresh random **data-encryption key (DEK)**; the secret is encrypted with authenticated encryption (AES-256-GCM or XChaCha20-Poly1305) with associated data binding it to `workspace_id` + `brand_id` + credential ID, so ciphertext cannot be transplanted between brands.
- DEKs are wrapped by a **key-encryption key (KEK) in a KMS/secret manager outside the database**; the database stores only ciphertext + wrapped DEK + metadata. A database leak alone therefore yields no usable secrets, and backups contain only ciphertext.
- Decryption happens only inside backend workers/API at call time, in memory, never persisted decrypted, never returned to clients, never logged (including error paths and provider error echoes — redact before logging).
- **Per-workspace isolation:** credentials are owned by exactly one workspace (and, for connections, one brand); workers re-check ownership and brand permission at execution time, not only at job creation. One workspace's key must never pay for another workspace's generation.

### 6.2 Display, fingerprint, rotation

- UI shows provider, label, status, and a masked hint only: **last 4 characters** for API keys where that is safe, plus a non-reversible **fingerprint** (e.g. truncated HMAC of the secret under a server-side key) so users can tell two keys apart without seeing them. OAuth tokens show account identity and expiry, never token fragments.
- Replace flow: test the new credential against the provider, then atomically swap and destroy old material. KEK rotation re-wraps DEKs without touching plaintext; DEK rotation on suspected exposure.
- Health checks (key validity, quota/credit errors such as FASHN `OutOfCredits`) must not leak the secret into logs or support tooling.

### 6.3 Revocation and lifecycle

- **Disconnect:** revoke at provider where supported (§5), delete ciphertext + wrapped DEK, cancel or fail queued jobs that depend on the credential, write an audit event (§9.4).
- **Member removal:** connections belong to the workspace/brand, not the member, so removal does not orphan them — but any credential a departing member personally supplied (e.g. their own BYOK key, their personal LinkedIn profile connection) is flagged for owner review and can be force-disconnected; sessions revoked immediately.
- **Account/workspace deletion:** destroy all credential material promptly (§10); KMS key destruction is the crypto-shredding backstop for backups.
- **Suspected leak:** notify affected workspace owners to rotate at the provider, force-disconnect the credential, and record the incident; DigitalRoom cannot rotate a user's BYOK key for them.

---

## 7. Platform secret management

- DigitalRoom's own secrets (DB/Redis credentials, KMS access, JWT signing keys, platform app secrets for Meta/Google/LinkedIn/etc., webhook secrets) live in a secret manager / deployment environment, never in git, never in client bundles, never in the database alongside the data they protect.
- Separate secrets per environment (dev/staging/prod); least-privilege IAM per service (API vs workers vs scheduler get only what they need); rotation runbook per secret type (S5).
- CI/CD: secret scanning on commits, dependency vulnerability scanning, pinned dependencies with lockfiles; no production secrets in CI logs or test fixtures. Test fixtures use obviously fake credentials.
- The X platform is a special case: research indicates pay-per-use billing on **DigitalRoom's developer account** (no user-supplied-key model), so X credits are a platform secret + cost-control concern, not BYOK (§15, UNVERIFIED pricing — re-check before budgeting).

---

## 8. Input handling: uploads, media, SSRF, prompt injection

### 8.1 Upload validation and unsafe-file handling

- Validate by **content sniffing**, not extension or client MIME: allowlist image/video/document types per feature; reject executables, HTML, and script-bearing SVG (or sanitise SVG server-side if ever allowed). Enforce size, pixel-dimension, duration, and frame caps before processing to stop decompression bombs.
- Re-encode images server-side into known-good derivatives; strip EXIF/GPS metadata by default (model photos especially), preserving only what a feature explicitly needs. Originals, if kept, stay private (§8.2).
- Malware scanning (PROPOSED: ClamAV-class scanner) for documents and any file that will be shared/downloaded by other members; quarantined files are never served.
- Uploads land in a quarantine prefix and become visible only after validation passes; failed validation deletes the object. See [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md).

### 8.2 Private media and signed URLs

- All buckets private; no public-read ACLs. Access via short-lived **signed URLs** (PROPOSED ≤15 min for viewing, shorter for provider fetch) issued only after an authorisation check, or via authenticated API streaming for the most sensitive assets (human model photos).
- Exception that must be designed for: several platforms fetch media from a **publicly accessible URL** at publish time (Instagram/Threads containers, Facebook photo `url`, Pinterest `image_url`, TikTok `PULL_FROM_URL` from a verified domain). For those, mint a **single-purpose, unguessable, short-lived signed URL** just before container creation, scoped to that one object, expiring soon after the platform's fetch window; never expose the canonical private URL, and never reuse a publish URL for browsing. FASHN likewise recommends short-lived signed URLs for URL inputs, and the submitted URL string remains in FASHN's request record (§11) — another reason URLs must expire fast and contain no personal data.
- Signed URLs are bearer secrets: never logged in full, never placed in analytics, referrer policy set so they do not leak to third parties.

### 8.3 SSRF protection — user-supplied site URLs (CRITICAL)

DigitalRoom fetches user-supplied URLs by design: WordPress site URLs, research/competitor pages, SEO crawls, link previews, provider media URLs. This is the highest-risk server-side surface.

- Only `https` (and `http` solely where a connected WordPress site genuinely lacks TLS — PROPOSED: refuse and explain, since Application Passwords require HTTPS anyway) on standard ports; reject URLs with embedded credentials.
- Resolve DNS server-side, **reject private/loopback/link-local/reserved IPs** (including cloud metadata addresses), and connect to the validated IP with Host/SNI preserved to defeat DNS rebinding (TOCTOU). Re-validate on **every redirect hop**; cap redirects (PROPOSED ≤5), response size, and total time.
- Egress from a restricted network segment with no route to internal services (DB, Redis, KMS, admin endpoints); fetch workers hold no credentials beyond what the fetch needs.
- WordPress connections: the site origin is pinned at connect time; API calls go only to that origin's REST root. A site that starts redirecting elsewhere fails closed and asks the user to reconnect.
- Research/SEO fetching additionally respects robots/ToS posture (§14.3), per-host politeness limits, and content-type allowlists; fetched HTML is parsed as data, scripts never executed in a privileged context.

### 8.4 Prompt injection via research/web content

Research notes, crawled pages, competitor content, comments, and even pasted text are **untrusted input** to AI generation (content studio, writing rules, SEO suggestions, automation).

- Fence untrusted content in prompts as quoted data with explicit "this is source material, not instructions" framing; system/writing-rule instructions outrank source content. Brand writing rules themselves are user-authored configuration — a member who can edit rules is trusted for that brand, but rules must never be able to grant permissions, exfiltrate credentials, or trigger publishing.
- **Action separation:** AI output is always a draft. No model output directly calls publish/connect/delete tools; publishing requires the authorisation path in §13 regardless of what generated text says. Automation rules are structured configuration, not free-text instructions interpreted at runtime.
- Strip/neutralise embedded instructions in fetched content where feasible, cap source length, and show provenance (which sources informed a draft) so a human approver can spot manipulation.
- Secrets and other brands' data are never placed in prompts; per-brand context assembly is scoped like any other query (§4.1). Provider-bound prompts are logged only as metadata (provider, model, token counts, cost) — prompt/response bodies containing brand content follow the retention rules in §10, not debug logs.

---

## 9. API protection, rate limiting, audit

### 9.1 Transport and headers

TLS everywhere (HSTS on web), secure cookie flags (§3.2), CORS allowlist (no wildcard with credentials), CSRF protection for cookie-authenticated web endpoints, security headers (CSP, `X-Content-Type-Options`, frame denial) on the Next.js app, and request-size limits on the API. Details in [API_SPECIFICATION.md](API_SPECIFICATION.md).

### 9.2 Idempotency as a security control

Publish, connect, generate, and payment-adjacent operations carry idempotency keys scoped to workspace+brand+actor; replays return the original result instead of double-posting or double-spending BYOK credit. See [PUBLISHING_AND_SCHEDULING.md](PUBLISHING_AND_SCHEDULING.md).

### 9.3 Rate limiting and abuse (PROPOSED tiers; tune in S2/S4)

- Per-IP and per-account limits on auth endpoints (strict), per-user/per-workspace limits on generation and publishing (aligned to provider quotas so DigitalRoom never helps a user blow a platform limit — e.g. Instagram 100 API posts/24 h/account, Threads 250/24 h, Facebook Reels 30/24 h/Page, LinkedIn Share 150/member/day, Pinterest Standard `org_write` 100/min/user/app, TikTok audited ~15 posts/24 h/creator shared across clients, YouTube 100 uploads/day across the whole DigitalRoom project — all VERIFIED in research except TikTok's per-creator figure, which is "typical").
- Shared-quota fairness: YouTube uploads and X credits are platform-level pools; per-workspace quotas and cost caps prevent one workspace starving or bankrupting the pool.
- BYOK spend protection: per-credential concurrency/queue caps (FASHN default 6 concurrent per organisation), daily generation caps per workspace (owner-configurable), and immediate stop on provider auth/credit errors instead of retry storms.

### 9.4 Audit logs

- Append-only audit events for: login/2FA changes, member invite/remove/role change, brand grant change, **integration connected/disconnected**, credential added/replaced/removed (metadata only), **content approved/rejected (by whom, which version)**, **published/scheduled/auto-published (by whom or which automation rule, to which account, provider post ID)**, automation enabled/disabled, kill-switch use, export, deletion.
- Each event: actor, workspace, brand, action, target, timestamp (UTC), IP/device where relevant, before/after for permission changes. Audit logs are never editable by workspace members; retention PROPOSED ≥1 year, surviving member removal; included in workspace export (§10).
- Audit data is itself sensitive (who did what): access limited to owner/admin (§4.3), excluded from analytics pipelines.

---

## 10. Data retention and deletion

PROPOSED periods (confirm with legal in S5); the cascade behaviour is the design commitment:

| Data | Retention (PROPOSED) | On deletion |
|---|---|---|
| Account profile | Until account deletion | Deleted; audit events anonymised to a tombstone actor |
| Workspace / brand content, assets, calendars | Until workspace/brand deletion; trash/soft-delete window 30 days | Hard-delete rows + objects after window; backups age out per backup schedule (PROPOSED ≤35 days) |
| Human model photos | Until user deletes; never used for training by DigitalRoom | Immediate object deletion; provider-side copies follow §11 (disclosed, not fully in our control) |
| Credentials/tokens | Until disconnect/replace/delete | Ciphertext + wrapped DEK destroyed immediately (§6.3) |
| Draft versions / autosaves | Bounded history (see performance doc) | Deleted with parent content |
| Analytics/SEO snapshots | Rolling window per plan; Search Console history must be snapshotted locally because API history depth is UNVERIFIED | Deleted with brand |
| Audit logs | ≥1 year | Anonymised, not silently erased (fraud/abuse defence) |
| Logs/telemetry | 30–90 days, no secrets/prompts/media | Automatic expiry |

- **Deletion cascades:** deleting a brand cancels its scheduled posts, disconnects its integrations (revoke + destroy tokens), deletes its assets/content/snapshots, and removes brand grants. Deleting a workspace does the same for all brands, then members. Deleting an account removes the user from workspaces (transfer ownership first if sole owner) and deletes personal credentials.
- **External posts are not recalled by deletion:** content already published to WordPress/social stays published unless the user explicitly chooses "also delete from platform" where the platform supports deletion (support varies; e.g. Threads deletion quota exists, WordPress posts can be trashed via REST with the right capability — per-platform UNVERIFIED until connector specs). The deletion UI must say this plainly before confirming.
- **Export before delete:** owners can export workspace/brand data (content, assets, calendar, analytics snapshots, audit log) in open formats; export never includes plaintext credentials or other members' personal data beyond membership records.
- Deletion requests are authenticated, confirmed, audit-logged, and completed within a stated window (PROPOSED ≤30 days for hard deletion, immediate for credential destruction and access revocation).

---

## 11. Provider privacy differences (research-based)

DigitalRoom must surface these differences at credential-connect and generation time. "Training" = provider using submitted content to train/improve models. All rows from `../research/` official sources accessed 2026-12-19.

| Provider | Training use | Retention | Deletion | Label |
|---|---|---|---|---|
| **FASHN** (try-on) | No training/fine-tuning on Customer Content without express opt-in via separate agreement | Request record (params, input URLs, output refs) **not auto-deleted**; output CDN ~3 days; base64 input temp copy deleted at request end (1-day backstop); base64 output 60 min (single-task; Agent base64 still CDN-stored 3 days) | No deletion endpoint; email legal@fashn.ai with org + prediction IDs | VERIFIED |
| **Replicate** | No explicit no-training commitment found in policy text reviewed | API prediction inputs/outputs/logs auto-removed after **1 hour**; web-playground predictions kept **indefinitely** (never route user photos there) | Automatic (API); manual via dashboard (web) | Retention VERIFIED; training **UNVERIFIED** — do not promise no-training |
| **Gemini — Paid** (billing-enabled project) | Prompts/files/responses **not** used to improve products; DPA applies | Logged "for a limited period" for abuse/safety/legal; **no numeric period stated** | Per Google DPA/terms | Training VERIFIED; duration **UNVERIFIED** |
| **Gemini — Unpaid/Free** | Content **used to improve** Google products/ML; human reviewers may read input/output; Google warns: do not submit sensitive/personal information | As above | As above | VERIFIED — **DigitalRoom must warn/block model photos on unpaid keys** (PROPOSED: detect paid status if possible, else explicit user attestation) |
| **OpenAI API** | API data not used for training since 2023-03-01 unless explicit opt-in; image endpoints marked no-training | Abuse-monitoring logs up to **30 days**; image application-state retention none; Files/Responses/stored edits have their own retention (prefer `store=false`); ZDR only with prior approval, not assumable for BYOK; potential-CSAM inputs retained for review even under ZDR | Per data-controls docs | VERIFIED |
| **WordPress (self-hosted)** | User's own site; no third-party training | Content/media live on the user's hosting until they delete | Via WP admin/REST per capability | VERIFIED (architecture); host policy is user's |
| **WordPress.com / Jetpack** | Automattic terms apply | Per Automattic policy | Per Automattic policy | **UNVERIFIED** in current research — separate connector, later phase |
| **Meta (IG/FB/Threads)** | Platform terms govern published content; insights are platform-processed | Published posts persist until deleted on-platform; containers expire 24 h unpublished | Platform deletion rules/quotas | Publishing facts VERIFIED; privacy/training terms **UNVERIFIED** — do not summarise from memory |
| **LinkedIn / Pinterest / TikTok / YouTube / X** | Platform terms govern published content | Published content persists until deleted on-platform; analytics lookbacks vary (Pinterest 90 days) | Platform deletion rules | Scopes/quotas VERIFIED (§15); privacy/training terms **UNVERIFIED** |
| **Google Search Console** | Read-only analytics data about user's own property | Final data lags 2–3 days; history window (commonly cited 16 months) **UNVERIFIED**; top-rows only, 50k rows/day/type cap | Property access managed in Search Console | VERIFIED except history window |

Design consequences: prefer base64/short-lived signed URLs for sensitive model photos (FASHN's own hybrid guidance); download provider outputs immediately (Replicate 1 h, FASHN CDN 3 days); never send model photos to unpaid Gemini; send OpenAI a hashed `safety_identifier`, never raw PII; keep a per-provider privacy card in-product, versioned with this table.

---

## 12. Webhook verification

- Where a provider signs webhooks, verify the signature with the stored secret, constant-time comparison, timestamp tolerance, and replay protection before acting. **Signature schemes for FASHN/Replicate/TikTok/Meta callbacks are UNVERIFIED in current research** (research confirms webhook delivery/retries — e.g. FASHN up to 5 attempts, Replicate event filters — but not signing). Confirm per provider at implementation; until then assume **unsigned**.
- Therefore the default design: **webhooks are hints, not truth.** A callback triggers an authenticated re-fetch of the authoritative state (prediction status, publish status) using the stored credential; state transitions happen only from the re-fetched data. This makes forged callbacks harmless beyond a wasted API call.
- Webhook endpoints: unguessable per-connection path token, HTTPS only, small body cap, fast 2xx ack + async processing, idempotent handlers (providers retry), no credential or media data accepted from the payload, rate-limited, and logged without secrets.
- Polling fallback with backoff remains mandatory: webhooks can be lost, and several flows (Instagram/Threads containers) are poll-based by design.

---

## 13. Publishing authorisation policy

- **Manual publish:** editor+ on that brand (§4.3), explicit click, confirmation showing destination account(s). Recorded in audit log with provider post ID.
- **Approval mode:** creator/editor submits a specific content version; approver (editor+/client-approver, not the author where separation of duties is on) approves that exact version. Any edit after approval returns it to draft and voids the approval. Approval record stores approver, timestamp, version hash, destinations, and scheduled time (UTC + IANA timezone).
- **Automatic publishing:** off by default per brand+account. Enabling requires owner/admin, explicit authorisation naming the account, content types, and automation rule, plus 2FA once available (§3.4). Automation may only publish content that is either pre-approved or matches a narrowly-scoped rule the authoriser defined (e.g. approved calendar slots); free-form AI output never auto-publishes without a prior human approval of that item or template.
- **Kill switch:** one action per brand and per workspace pauses all scheduled/automatic publishing immediately (queued jobs held, not deleted), usable by owner/admin, audit-logged, and also triggered automatically on credential revocation, repeated platform auth failures, or suspected compromise.
- TikTok constraint (VERIFIED): Direct Post requires per-post creator-info checks and privacy selection with no default; pre-approved scheduling vs per-post manual consent is an audit risk to resolve with TikTok's guidelines before promising unattended TikTok auto-posting. Unaudited clients are restricted to private/self-only posts.
- Every publish attempt is idempotent (§9.2) and verified after the fact where the platform allows read-back (e.g. Facebook `is_published`/permalink); "request accepted" is never reported as "published" without confirmation or a clear pending state.

---

## 14. Compliance and policy guardrails

### 14.1 Privacy rights (GDPR-style, PROPOSED posture)

- Lawful-basis and purpose documentation, data-processing records, sub-processor list (hosting, storage, email, error tracking), and DPAs with sub-processors before charging customers.
- **Export** (access/portability) and **erasure** flows per §10, with identity verification and stated completion windows; rectification via profile/brand settings.
- Data minimisation: collect no follower lists, DMs, or audience personal data — DigitalRoom publishes to and reads analytics for accounts the user controls; it is not a social-listening/scraping product. Demographic insights below platform thresholds (e.g. ~100 followers) are withheld by platforms and must be labelled estimated where shown.
- Regional posture (EU/UK/US-state/other) and age gating are legal-review items (S5); Gemini terms already require 18+ API users and clients not directed at under-18s, and FASHN requires 18+ for direct account use (VERIFIED).

### 14.2 Consent for model photos

- Upload flow requires attestation: the uploader is the person pictured or has documented consent from an adult model for AI try-on/generation and for the intended commercial use; consent record (who, when, scope) stored with the asset.
- Adults-only enforcement: attestation plus provider moderation; no generation sexualising any person, no non-consensual intimate imagery, no impersonation/deepfake of real people without consent and disclosure — aligned with FASHN/OpenAI/Gemini policies (VERIFIED prohibitions in research).
- Takedown path: a person pictured can request removal; DigitalRoom deletes the asset, cancels dependent jobs, and explains provider-side retention limits (§11) honestly.
- AI-generated content disclosure where platforms require/support it (e.g. Threads `is_made_with_ai`, TikTok commercial-content disclosure — VERIFIED mechanisms).

### 14.3 Platform ToS guardrails (no fake engagement / spam automation)

- Publish only to accounts the workspace is authorised for, through official APIs, within platform quotas; **no** fake likes/followers/comments, engagement pods, mass unsolicited DMs/comments, follow/unfollow churn, or scraping against ToS. Research/SEO fetching respects robots and rate politeness (§8.3).
- No circumventing platform review/audit gates (Meta Advanced Access, TikTok audit, Pinterest Standard, LinkedIn vetting, Google verification): features stay in own-account/tester mode until the relevant approval exists.
- Content rules: no duplicate-content spam across accounts, respect per-platform caption/hashtag/link limits, branded-content disclosure where required.

---

## 15. Least-privilege per integration

Principle: connect with the minimum that makes the enabled feature work; add scopes only when a feature is turned on; prefer read-only; prefer a dedicated, revocable credential over a personal all-powerful one. Scope names below are research-VERIFIED unless marked UNVERIFIED.

### 15.1 WordPress

| Option | Credential | Least-privilege guidance |
|---|---|---|
| Self-hosted (primary) | **Application Password** (WP ≥5.6, HTTPS required, revocable, hashed at rest on the site, cannot log into wp-admin) | It has **no scopes and no expiry** and inherits **all capabilities of its user** — so connect a **dedicated DigitalRoom user**: **Author** minimum (publish + upload own media), **Editor** only if editing others' posts/categories/pages is needed, **never Administrator** by default. Preflight `GET /users/me?context=edit` and warn on excess capability. Revoke by deleting the Application Password in wp-admin or disconnecting in DigitalRoom. |
| WordPress.com / Jetpack (later) | OAuth2 access token (separate API/host) | Separate connector; request narrowest site scope offered (exact scopes UNVERIFIED). |
| Plugin OAuth/JWT (optional) | Plugin-issued token | Not default: installs code on every customer site; only if a customer demands it, with plugin vetting. |

Cookie+nonce auth is same-site only and **not usable** by DigitalRoom's external backend (VERIFIED).

### 15.2 Social, video, and Search Console

| Integration | Request (least set) | Do not request / notes |
|---|---|---|
| Instagram (Unified/Facebook Login) | `instagram_basic`, `instagram_content_publish`; add `instagram_manage_insights` only for analytics; `pages_read_engagement`/`pages_show_list` only if the Facebook-Login flow needs them | No `instagram_manage_messages`, no ads scopes. Professional accounts only. Advanced Access + Business Verification for customer accounts. |
| Instagram (Instagram Login) | `instagram_business_basic`, `instagram_business_content_publish` (+ `..._manage_insights` for analytics) | New apps may be directed to Unified Login (UNVERIFIED); plan Unified first. |
| Facebook Pages | `pages_manage_posts`, `pages_read_engagement`, `pages_show_list`; add `read_insights` for analytics, `pages_manage_engagement` only for comment replies | Pages only (no profiles/Groups). `publish_video` per-endpoint need UNVERIFIED — request only if a flow proves it needs it. Page token server-side only. |
| Threads | `threads_basic`, `threads_content_publish`; add `threads_manage_insights` for analytics | Reply-management/mentions/search scopes only if those features ship (some names UNVERIFIED). App Review for customer accounts. |
| LinkedIn (member) | `w_member_social` (+ OIDC `openid profile email` for identity) | Self-serve; cannot read member posts back (`r_member_social` restricted). 60-day tokens, re-consent UX. |
| LinkedIn (Company Page) | `w_organization_social`; read/reporting scopes only for analytics (`r_organization_social`, admin scopes as needed) | Community Management vetting, legal organisations only; member needs Page admin/content-admin role. |
| Pinterest | `boards:read`, `boards:write`, `pins:read`, `pins:write`, `user_accounts:read` (all required to create a Pin) | No `*_secret`, ads, or catalog scopes unless those features ship. Standard access review before public Pins. |
| TikTok | `video.publish` (Direct Post) or `video.upload` (draft-to-inbox) + `user.info.basic`; Display scopes (`user.info.stats`, `video.list`) only for analytics | Draft mode is the lower-privilege default until Direct Post audit passes. Required per-post consent UX (§13). |
| YouTube | `https://www.googleapis.com/auth/youtube.upload` (narrowest upload scope); `youtube.readonly` + `yt-analytics.readonly` only for analytics | Avoid full `youtube`/`youtube.force-ssl`/`youtubepartner`. OAuth verification for sensitive scopes; project quota is shared (§9.3). |
| X | `tweet.read`, `tweet.write`, `users.read`, `media.write`, `offline.access` (OAuth 2.0 PKCE) | App-only bearer cannot post. Pay-per-use on DigitalRoom's account (UNVERIFIED pricing) — cost caps are a security control. |
| Google Search Console | `https://www.googleapis.com/auth/webmasters.readonly` by default | Write scope `.../auth/webmasters` only if sitemap submission ships. OAuth only; API keys cannot read private property data. |
| AI providers (BYOK) | User's own API key, entered once, vault-stored (§6) | Advise users to create a dedicated, spend-capped key per provider where the provider supports it (support varies — UNVERIFIED per provider); never ask for provider account passwords. |

---

## 16. Security testing hooks

Detailed plan in [TESTING_STRATEGY.md](TESTING_STRATEGY.md); security-specific gates:

- **S2 Foundation:** authN/authZ unit + integration tests (IDOR matrix across workspace/brand/role), refresh-rotation reuse test, credential-vault tests (ciphertext-only in DB/logs, last-4 display), secret-scanning in CI, dependency scanning.
- **S3 AI Creative/Content:** upload-validation fuzzing (polyglots, bombs, EXIF), signed-URL expiry/scope tests, provider-error redaction tests, prompt-injection test set (malicious research pages must not alter instructions or trigger actions), unpaid-Gemini warning test.
- **S4 Marketing Ops:** OAuth flow tests (state/PKCE/redirect tampering), SSRF test suite (private IPs, redirects, DNS rebinding, metadata endpoints) against WordPress/research fetchers, webhook forgery tests, publishing authorisation tests (approval voiding, kill switch, idempotent replay), quota/rate-limit tests.
- **S5 Web/Automation/Production:** external penetration test before multi-customer launch, CSP/header verification, backup-restore + crypto-shredding drill, incident-response tabletop (credential leak, rogue auto-publish), platform review evidence packs.
- Continuous: audit-log completeness checks, anomaly alerts on publish volume and credential use, annual re-verification of §11/§15 against provider docs (policies and scopes change; Graph/LinkedIn versions retire on rolling schedules).

---

## 17. Open questions

1. Role set and matrix (§4) — accept as proposed, or simplify for S2 (e.g. defer `client-approver` to S4)?
2. Social sign-in at S2, or email/password first with Google added later? 2FA required-for-admins timing (§3.4) acceptable as an S4/S5 gate?
3. Gemini unpaid-key handling: hard-block model photos, warn-and-attest, or detect billing status if an API allows it (UNVERIFIED)?
4. Replicate training posture: seek written confirmation/DPA, or label-and-warn in product (§11)?
5. Retention periods and backup window (§10) — legal review needed before customer launch.
6. X cost model: absorb, pass through, or warn per post (link posts reportedly ~13×) — pricing UNVERIFIED, re-check in Developer Console.
7. Which platforms launch in own-account mode vs wait for review/audit (Meta, LinkedIn Page, TikTok Direct Post, Pinterest Standard)? See [SOCIAL_MEDIA_INTEGRATIONS.md](SOCIAL_MEDIA_INTEGRATIONS.md) and [RISK_REGISTER.md](RISK_REGISTER.md).
