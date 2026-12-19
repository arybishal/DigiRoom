# User Flows — AI Virtual Try-On Studio

| Field | Value |
|---|---|
| Version | 1.0 |
| Date | 2026-12-19 |
| Status | Step 1 — Product Planning and Design Specification |

Related: [FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) ·
[SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) ·
[PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md)

Flow IDs (**UF-**) are stable references for design, implementation, and
acceptance testing. Each flow lists actor, preconditions, main path,
alternate/failure paths, and postconditions. Screen names match
[SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) and the mockup at
[`../mockup/index.html`](../mockup/index.html).

## UF-01 — First run: account to first generation

**Actor:** new user. **Preconditions:** app installed, no account.

1. Splash → Onboarding (≤3 screens: value, BYOK, privacy/consent). User may
   skip to sign-up.
2. Sign up → consent/age attestation (explicit, FR-AUTH-03) → Home with
   first-run checklist (connect provider → add model → add product → first
   generation).
3. Checklist "Connect provider" → Provider Manager → choose provider
   (guided: FASHN AI recommended for dedicated try-on; others labelled by
   actual capability) → setup help → enter API key → save → connection test.
   - *Test fails (invalid key / no billing / access denied):* specific
     reason + fix guidance; user stays in flow, key field preserved
     (masked), checklist item remains incomplete.
4. Checklist "Add model" → Model Studio → create model → add reference
   (gallery/camera) → tag coverage → upload progress → ready.
   - *Upload validation fails:* specific message (format/size/dimensions),
     guidance, retry with another image.
5. Checklist "Add product" → Product Studio → create product → category →
   front image (+ optional back/side) → ready.
6. Checklist "First generation" → Try-On Studio prefilled (model, product,
   default provider/model) → review parameters + cost estimate → Generate.
7. Progress state → completed → Result with before/after comparison →
   Save/Export or Regenerate. Checklist completes and disappears.

**Postconditions:** account exists; ≥1 provider connected; ≥1 model and
product; ≥1 completed job and result in Gallery.
**Failure exits:** user abandons at any step; checklist and partial data
persist; returning resumes at the incomplete item. No provider credits are
spent before step 6's explicit Generate.

## UF-02 — Returning user: quick try-on

**Preconditions:** signed in, provider connected, libraries populated.

1. Home → "New try-on" (or Try-On tab).
2. Select model (recent first) → select product → confirm references.
3. Provider/model default preselected; user may change. Parameters from
   generation defaults; optional instructions.
4. Cost estimate shown → Generate → progress (may leave screen) →
   notification on completion → Result → export/regenerate/favourite/add to
   project.

**Alternates:** incompatible category/provider combination → disabled option
with reason + suggested provider/task; portrait-only reference warning →
user confirms or picks another reference; out-of-credits failure → billing
guidance, inputs preserved for retry after top-up.

## UF-03 — Add/manage Human Model

1. Model Studio → Add → name/description → add references (gallery/camera,
   multiple) → tag coverage → set primary → save.
2. Edit: rename, add/replace/delete references, change primary.
3. Delete model: confirmation explains results remain with tombstone
   reference → deleted from library; cached thumbnails purged.

**Failures:** upload interrupted (network) → resume/retry per image; invalid
image → validation message; camera permission denied → explanation +
gallery alternative + settings link.

## UF-04 — Add/manage Product

1. Product Studio → Add → name, category, colour, description → add
   front/back/side references → garment photo type if relevant → save.
2. Edit/delete as UF-03. Changing category re-validates task eligibility
   for future generations only; past jobs unchanged.

**Alternates:** category = Other objects → studio will offer General Object
Editing, not Garment Virtual Try-On; UI explains why at selection time, not
only at generation failure.

## UF-05 — Connect / test / remove AI provider (BYOK)

1. Provider Manager → provider → detail (capabilities, lifecycle/licence
   labels, pricing basis, privacy summary, setup help).
2. Enter API key → Save (TLS to backend, encrypted, masked hint returned).
3. Connection test → success: available registry models listed, choose
   defaults per task type → provider enabled.
   - *Failure:* invalid key / billing not set up / model access denied /
     network — specific copy + next action; credential can be corrected or
     removed; provider not enabled for generation until test passes
     (**PROPOSED** hard gate; see [DECISION_LOG.md](DECISION_LOG.md)).
4. Disable provider: excluded from studio selection; defaults pointing to it
   prompt for replacement at next studio visit.
5. Remove credentials: confirmation → key deleted server-side; past
   jobs/results remain; advise rotating key at provider if compromise is
   suspected.

**Postconditions:** no readable key ever returns to client; Provider Manager
shows status, defaults, usage.

## UF-06 — Generation failure and retry

**Preconditions:** job submitted from Studio (UF-02).

1. Job fails → progress screen (or notification + Gallery history entry)
   shows category + human reason + job ID.
2. User chooses: Fix input (validation/pose) → Studio prefilled, offending
   input highlighted; Fix provider (auth/credits) → Provider Manager, then
   return to prefilled Studio; Retry as-is (provider outage/timeout) →
   cost estimate re-shown → explicit confirm → new job.
3. Moderation-blocked: explanation, no same-input retry encouragement, no
   circumvention guidance; user may choose different inputs/provider.

**Billing rule:** auto-retry only where it cannot double-bill
([FEATURE_SPECIFICATION.md](FEATURE_SPECIFICATION.md) § 6.5). Every manual
retry is a new job; previous failed job remains in History.

## UF-07 — Cancel generation

1. Progress screen → Cancel → confirmation (honest copy: if provider
   cancellation is supported it will be requested; otherwise job is
   abandoned client-side and provider may still complete/charge —
   *requires validation* per provider).
2. Job marked cancelled; late provider result, if any, is discarded and
   not added to Gallery; History records cancellation and any reported
   cost.

## UF-08 — Compare, export, regenerate result

1. Gallery or Result screen → before/after slider, zoom, full-screen.
2. Export → full-resolution file saved/shared; progress for large files;
   failure (storage permission/space) → specific message, result remains.
3. Regenerate → Studio prefilled with original inputs/settings → edit or
   confirm → new job → new result; original untouched.
4. Favourite / add to project / delete (confirmation) from same screen.

## UF-09 — Organise with Projects

1. Gallery → Projects → create project (name) → add results (from result
   detail or multi-select **PROPOSED** Step 4).
2. Project detail: results grid, counts, rename, remove results, delete
   project (results kept unless explicitly deleted too).
3. Home recent projects reflect activity.

## UF-10 — Product-to-Model (generated person)

1. Studio → task type Product-to-Model → select product (no human model
   required; optional style/face/background references only where provider
   supports them).
2. Provider/model filtered to Product-to-Model capability (e.g. FASHN
   `product-to-model`, Preview — labelled as such).
3. Generate → result clearly labelled "generated model" in metadata/UI so
   it is never confused with identity-preserved try-on.

## UF-11 — General Object Editing / Background / Enhancement / Model Editing

1. Studio → choose task type → inputs adapt:
   - General Object Editing: model/scene image + object product +
     instruction where supported.
   - Background Editing: source image + background choice/instruction or
     removal.
   - Image Enhancement: source image + enhancement options supported by
     model (e.g. upscale factor).
   - Model Editing: model reference + instruction/options.
2. Provider/model filtered by task capability; general editing providers
   (Gemini/OpenAI) are presented here without try-on preservation claims.
3. Generate → progress → result → export/regenerate as UF-08.

## UF-12 — Privacy controls and account deletion

1. Settings → Privacy → provider privacy summaries; data export request;
   delete account/data.
2. Delete: explanation (models, products, results, credentials deleted;
   retention exceptions stated) → explicit confirmation → deletion
   executed → signed out, local cache purged.
3. Export: request acknowledged with delivery method/timeline defined in
   [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) (**PROPOSED**
   mechanism).

## UF-13 — Offline / interrupted generation recovery

1. User submits generation, loses network or closes app.
2. Backend job continues; provider completion handled server-side
   (polling/webhook), result persisted to storage immediately.
3. On reconnect/reopen: Studio/Gallery reconciles job state; completed
   result appears with notification; failed job shows reason (UF-06).
   No duplicate job is created by reconnect (idempotency, NFR-REL-03).

## UF-14 — Provider/model deprecation handling

1. Registry marks a model deprecated/retired (provider lifecycle change).
2. Users with that model as default see a notice in Provider Manager and
   Studio; generation with retired model is blocked with explanation.
3. User selects replacement model; past results/metadata unchanged; cost
   estimate basis updates. No silent switch to a differently-priced model.

## Flow coverage map

| Module | Flows |
|---|---|
| Onboarding/account | UF-01, UF-12 |
| Home | UF-01, UF-02, UF-09 |
| Model Studio | UF-03 |
| Product Studio | UF-04 |
| Try-On Studio | UF-02, UF-06, UF-07, UF-10, UF-11, UF-13 |
| Provider Manager | UF-05, UF-14 |
| Gallery/History | UF-08, UF-09 |
| Settings/privacy | UF-12 |
