# Security and Privacy

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only)
- **Related:** [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) · [AI_PROVIDER_INTEGRATION.md](AI_PROVIDER_INTEGRATION.md) · [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) · [DATABASE_DESIGN.md](DATABASE_DESIGN.md) · [API_SPECIFICATION.md](API_SPECIFICATION.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [RISK_REGISTER.md](RISK_REGISTER.md)

**Confirmed rules:** API keys never exposed in frontend requests,
application logs, or crash reports; credentials encrypted and isolated by
authenticated user; human reference images are private user assets;
external providers have **different** retention/training policies and the
product must document and surface those differences. Provider facts are
from [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) (official sources,
2026-12-19). Controls marked **Proposed** require implementation-time
security review; this document is a specification, not a compliance
certification. Legal review (privacy policy, terms, regional law) is a
Step 5 gate.

---

## 1. Threat model summary

Assets: human reference photos, product photos, generated results,
provider API credentials (directly spendable money), account credentials,
usage/billing metadata.

Key threats: credential theft (DB leak, logs, client exposure) → attacker
spends user's provider balance; cross-user asset access (IDOR, signed-URL
leakage); non-consensual imagery abuse (uploading someone else's photo,
sexualised edits); account takeover; upload attacks (malicious files,
decompression bombs, SSRF via provider URL inputs); scraping/abuse of
our API; provider-side retention beyond user expectation.

Trust boundaries: Android/web clients (untrusted), our API/workers
(trusted), object storage (private), external AI providers (third parties
with per-provider policies, §7).

## 2. Authentication and authorization

- Accounts required for generation, asset storage, and BYOK credentials
  (confirmed product shape: credentials isolated by authenticated user).
  Auth mechanism (proposed): standards-based tokens (short-lived access
  token + rotating refresh token) issued by our backend or a vetted
  identity provider; password storage, if passwords are used, with a
  modern password hash (Argon2id/bcrypt) — final choice recorded in
  [DECISION_LOG.md](DECISION_LOG.md) at Step 2. Social/email login options
  are a product decision, not assumed here.
- Authorization: every asset, credential, job, project, and usage record
  is owned by exactly one user; every API operation checks ownership
  server-side (no client-trusted IDs). Admin/support access is
  role-based, least-privilege, audited, and never includes plaintext
  provider keys (support cannot view keys by design).
- Session security: token expiry/rotation, revocation on password change
  and account deletion, device/session listing (proposed), brute-force
  throttling on login, optional 2FA as a later hardening item.
- Age posture: **adults-only (18+)** for generation features. Basis:
  FASHN ToS 18+ for direct account use; Gemini API terms require API
  users 18+ and clients not directed at under-18s; provider policies
  prohibit sexualising minors absolutely. Age attestation at signup and
  in model-photo consent flow (§8); no try-on of minors, no exceptions.

## 3. API key security (BYOK credentials)

- Entry: masked field in client → single TLS submission to backend →
  encrypted at rest immediately. Keys are **never** returned to clients
  (masked hint only, e.g. last 4), never placed in URLs/query strings,
  analytics, crash reports, or logs.
- Encryption at rest (proposed design): envelope encryption — per-credential
  data key wrapped by a master key held in a KMS/secret manager outside
  the database; authenticated encryption (e.g. AES-GCM); key rotation
  procedure for the master key; decryption only inside backend workers at
  provider-call time, in memory, never persisted decrypted, never sent to
  clients. Database backups therefore contain only ciphertext.
- Isolation: credential rows are user-scoped; workers fetch by
  (user, credential) with ownership re-checked at job execution, not only
  at job creation.
- Lifecycle: replace = test new key then atomic swap and destroy old
  material; remove/account-delete = destroy key material promptly
  (including from backups per backup-retention schedule, §6).
- Leakage response: if a key is ever suspected exposed (log incident,
  breach), affected users are notified to rotate at the provider, the
  credential is disabled platform-side, and the incident is recorded.
  Users are advised at onboarding to use provider-side key restrictions/
  spend caps where providers offer them.
- Our own secrets (DB, storage, signing keys) live in a secret manager /
  environment injection, never in source control; separate secrets per
  environment.

## 4. Secure image uploads and storage

- Upload path: authenticated, size/type limited, resumable where
  feasible; server re-decodes and content-sniffs every file (extension
  and client MIME are untrusted); pixel-count and file-size ceilings
  against decompression bombs; sandboxed image workers; malware scanning
  (proposed).
- SSRF defence: the backend never fetches arbitrary user-supplied URLs
  for assets in v1 (upload only). Provider input URLs we generate are
  our own short-lived signed URLs. Webhook endpoints validate payloads
  and never follow attacker-controlled redirects to internal addresses.
- Storage: private buckets (no public objects), server-side encryption
  at rest, per-user key prefixes, access only via short-lived signed URLs
  issued after ownership checks, or via authenticated API streaming.
  Signed URLs are single-purpose and short-lived; provider-bound URLs
  expire after prediction completion plus margin.
- EXIF/GPS stripped from derivatives and exports (see
  [IMAGE_PROCESSING.md](IMAGE_PROCESSING.md)); originals retain metadata
  only inside private storage and are exportable by the owner.
- Transport: TLS everywhere (clients, provider APIs, webhooks); HSTS on
  web; certificate validation never disabled in adapters.

## 5. Application and API security

- Input validation on every endpoint (schema-validated requests, strict
  enums for provider/model/task, bounded strings/prompts/instructions).
- Rate limiting: per-user and per-IP limits on auth, upload, generation,
  and credential-test endpoints; generation additionally bounded by
  per-credential provider limits (engine doc). Credential-test endpoint
  is throttled to prevent key-guessing/oracle abuse.
- Abuse prevention: generation quotas per account tier (proposed),
  anomaly detection on job volume/cost, provider-error pattern alerts
  (e.g. repeated moderation blocks), and account suspension tooling.
- Prompt/instruction handling: user instructions are data, not system
  instructions; templates are server-side; no user input can change
  provider endpoints, headers, or credential selection.
- Dependencies: pinned, scanned for known vulnerabilities, updated on a
  cadence (see [DEPENDENCY_AND_LICENSES.md](DEPENDENCY_AND_LICENSES.md)).
- Logging: structured logs with redaction by design — no keys, tokens,
  signed URLs, base64 payloads, or image content; user IDs pseudonymised
  where feasible; log access restricted and audited. Crash reports
  scrubbed of the same. Provider error details stored for support are
  redacted copies.
- Monitoring: auth failures, credential-test failures, moderation-block
  rates, provider 429/5xx rates, job failure spikes, storage access
  anomalies (see [BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)).

## 6. Retention and deletion (our platform)

Proposed defaults, to be finalised with legal review and stated in the
privacy policy:

| Data | Retention | Deletion |
|---|---|---|
| Model/product originals + derivatives | Until user deletes asset or account | Hard delete from storage + DB; derivatives included |
| Generated results + job metadata | Until user deletes result/project or account | Same; usage aggregates may be retained anonymised for accounting |
| Provider credentials | Until removed/replaced/account deletion | Key material destroyed promptly |
| Job audit records (provider, model, params, cost) | Life of account (support/billing disputes) | Deleted/anonymised on account deletion |
| Logs | Short rolling window (proposed 30–90 days) | Automatic expiry |
| Backups | Rolling window (proposed ≤35 days), encrypted | Deleted data ages out with backup rotation; restore procedures re-apply deletions |

- User controls: delete single asset/result, delete project, export my
  data (assets + metadata), delete account (cascading, confirmed with
  clear warning; see [DATABASE_DESIGN.md](DATABASE_DESIGN.md) cascade
  rules). Deletion is effective in live systems immediately; backup
  ageing is disclosed honestly.
- Provider-side copies are **not** deletable by us in all cases (§7) —
  UX and privacy copy must say exactly what deletion does and does not
  reach, per provider used.

## 7. Provider data-sharing differences (verified 2026-12-19)

This table is the source for in-app privacy notices. Full detail and
sources: [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md).

| Dimension | FASHN AI | Google Gemini API | OpenAI API | Replicate |
|---|---|---|---|---|
| Training on submitted content | **No**, unless express opt-in via separate agreement | **Paid:** no. **Unpaid:** yes — used to improve products, human review possible | **No** by default (opt-in only) | **Unverified** — no explicit no-training commitment found |
| Input retention | URL: string kept in request record; base64: copy deleted at request end (1-day backstop) | Paid: logged "limited period" for abuse/safety/legal (duration unverified) | Abuse-monitoring logs up to 30 days; images app-state none | API prediction inputs/outputs/logs **auto-removed after 1 hour** |
| Output retention | CDN 3 days; base64 60 min (single-task); Agent base64 still CDN 3 days | Base64 in response; logging as above | Base64 in response; stored edits expire 30 days if used | Output files removed after 1 hour (API); web-playground data indefinite (never used by us) |
| Request records / deletion | Records **not auto-deleted**; no deletion endpoint; email legal@fashn.ai | DPA for paid services; deletion rights per terms | Data-controls docs; ZDR only with prior approval | Privacy rights via privacy@replicate.com; per-model third-party terms |
| Subprocessors / third parties | AI/infra subprocessors under DPAs; published list | Google facilities worldwide (transient storage/caching) | Per OpenAI data-controls docs | Third-party model owners process inputs under their terms |
| Watermark / provenance | None documented | **SynthID on all outputs** | None documented (unverified) | Per model (unverified) |
| Age terms | 18+ direct account use | API users 18+; clients not for under-18s | Usage policies; minors protections | Acceptable Use Policy |

Product rules derived from this table:

- Show the relevant row, in plain language, **before** a user first sends
  a human photo to each provider; record notice version accepted.
- Gemini: never route human photos through unpaid quota; warn about
  unpaid-tier terms at credential setup; disclose SynthID.
- FASHN: prefer short-lived signed URLs; base64 for sensitive photos;
  disclose non-auto-deleted request records.
- Replicate: disclose unverified training stance; never promise
  no-training; per-model terms linked.
- OpenAI: disclose 30-day abuse logs and CSAM-scanning retention
  exception; prefer `store=false` flows.

## 8. Consent, rights, and content rules

- **Rights attestation:** uploading a human model photo requires the user
  to attest they are the person pictured or have that person's consent
  for virtual try-on generation, and that they hold rights to garment/
  product images. Attestation is recorded (timestamp, asset, notice
  version). This mirrors provider requirements (FASHN: inappropriate
  imagery without consent violates ToS; OpenAI: likeness without consent
  prohibited; Gemini: rights to uploaded images required).
- **Adults only:** model photos must depict adults (18+). No try-on,
  editing, or enhancement of minors. Suspected violations are blocked
  from generation and handled under the abuse process.
- **Non-consensual intimate imagery:** absolutely prohibited, including
  "undressing" edits, sexualised try-on of real people, and revealing-
  garment placement intended to sexualise. Instruction templates and
  provider moderation are defence-in-depth, not substitutes for product
  rules and enforcement.
- **Impersonation/deception:** generated results must not be presented as
  real photographs of real events; provenance disclosure (provider
  watermark where present, optional export metadata) is supported, and
  marketing copy never claims results are unedited photos.
- **IP:** users are responsible for garment/logo rights; the product does
  not verify trademark ownership but provides a takedown/report channel
  (proposed) and honours valid notices.
- **Enforcement:** report channel, review queue, graduated sanctions
  (warning → generation suspension → account termination), and
  preservation/referral duties for illegal content (CSAM) per legal
  advice. Exact workflows are Step 5 deliverables; the policy posture is
  fixed now so architecture supports it (audit records, asset hashing
  for repeat-abuse detection — proposed, privacy-reviewed).

## 9. Privacy by design

- Data minimisation: collect only account, asset, job, and usage data
  needed to operate; no contact-list/location collection; analytics
  (if any) without image content, prompts, or keys, and with opt-out.
- Face data: identity QC (if shipped) processes the user's own assets
  only, embeddings are transient/not retained beyond QC need, no
  identification of third parties, no face database. Separate explicit
  notice before enabling.
- Regional considerations: EEA/UK/Switzerland Gemini paid-terms rule;
  GDPR-style rights (access, export, deletion, rectification) supported
  by design regardless of launch region; data-residency options are
  provider-dependent (OpenAI regional endpoints +10% noted in research)
  and not promised in v1.
- Privacy policy and in-app notices are versioned; material changes
  re-notify users before further generation with affected providers.

## 10. Open questions

- Identity provider vs own auth; 2FA timing; social login scope.
- KMS/secret-manager choice per hosting environment; master-key rotation
  drill ownership.
- Malware scanning and content-safety screening vendors/models (accuracy
  and bias validation required, especially for fashion imagery).
- Exact retention windows and backup ageing with legal review.
- Whether asset hashing for abuse detection is proportionate and lawful
  in launch regions.
