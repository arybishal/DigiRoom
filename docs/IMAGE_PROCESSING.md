# Image Processing

- **Project:** AI Virtual Try-On Studio
- **Version:** 1.0 · **Date:** 2026-12-19 · **Status:** Step 1 (documentation only)
- **Related:** [AI_ENGINE_ARCHITECTURE.md](AI_ENGINE_ARCHITECTURE.md) · [AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md) · [STORAGE_ARCHITECTURE.md](STORAGE_ARCHITECTURE.md) · [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) · [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md) · [TESTING_STRATEGY.md](TESTING_STRATEGY.md)

**Confirmed priorities:** human identity preservation; garment design,
colour, texture, pattern, and logo preservation; natural proportions;
realistic fit; professional fashion-photography quality; high-resolution
output. No provider guarantees these (see research) — this document
specifies how we validate, prepare, and check images so the product gives
providers the best possible input and detects bad output honestly.
Provider limits cited are verified facts from
[AI_PROVIDER_RESEARCH.md](AI_PROVIDER_RESEARCH.md); thresholds marked
**Proposed** are starting values to tune with the Step 3 test set. No
benchmark results are claimed anywhere in this document.

---

## 1. Pipeline overview

```
Capture/upload (Android) → client-side checks + compression
  → resumable upload to backend → server validation (decode, safety, metadata strip)
  → stored original (private) + derivatives (preview, thumbnail, provider-ready)
  → per-job preprocessing for the selected provider/model/task
  → provider generation → immediate result download → result validation/QC
  → stored result + thumbnails → gallery/export
```

Principles:

- Originals are preserved byte-for-byte in private storage (user asset);
  all processing creates derivatives. Deleting an asset deletes originals
  and derivatives (see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)).
- Validate early and cheaply: never spend a user's provider credits on an
  image a provider will reject (wrong category, too small, undecodable).
- Prepare per provider/model/task, not one-size-fits-all: constraints and
  guidance differ (e.g. FASHN Try-On Max crops; v1.6 fixed 864×1296
  processing; Gemini/OpenAI reference budgets).
- Strip sensitive metadata (EXIF GPS, device identifiers) from every
  derivative sent to providers or shared/exported, unless the user
  explicitly exports their own original.

## 2. Upload validation

Client-side (Android, before upload — fast feedback, saves bandwidth):

- Source: gallery picker or camera capture; supported intake formats
  JPEG, PNG, WebP, HEIC/HEIF (transcoded server-side where providers
  don't verifiably accept them).
- Proposed intake limits: max file size 25 MB per image, min dimension
  512 px on the long edge for model/product references (warn below
  1024 px), max dimension 8192 px (downscale derivative, keep original).
  Final values tuned in Step 2/3 against provider constraints.
- Basic checks: decodable, not corrupt, orientation applied, aspect
  ratio sanity (warn on extreme panoramas for model photos).

Server-side (authoritative; client checks are never trusted):

- Re-decode in a sandboxed worker; reject polyglot/corrupt files,
  decompression bombs (pixel-count ceiling), and non-image content
  regardless of extension/MIME claims.
- Verify format by content sniffing; record true format, dimensions,
  colour space/profile, alpha presence.
- Malware scanning of uploads (proposed; see security doc), content
  safety screening appropriate to human imagery (adults-only posture;
  see [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md)).
- Extract and then strip EXIF (especially GPS) from derivatives; keep
  only non-sensitive technical metadata (dimensions, orientation) in the
  asset record.

## 3. Formats, compression, colour

- Storage originals: as uploaded. Working derivatives: JPEG (quality
  ~92, 4:4:4 chroma where garment pattern/logo detail matters) or PNG
  where alpha/lossless is required; WebP for app previews/thumbnails.
- Client compression before upload (budget devices, mobile data):
  resize long edge to a proposed 2048 px for upload derivative while
  offering "upload original" on Wi-Fi; never compress so aggressively
  that logos/patterns smear — garment references get higher quality
  settings than model references (proposed; validate visually in Step 3).
- Colour: convert derivatives to sRGB for provider submission and app
  display; honour embedded ICC profiles during conversion; record if the
  source was Display P3/Adobe RGB so colour-shift complaints are
  diagnosable. Accurate garment colour is a stated priority — avoid
  filters, auto-enhance, or white-balance "corrections" on references.
- Alpha: product cutouts with transparency are preserved as PNG;
  flattening onto a background only as a provider-specific derivative
  when the target model requires it, and the choice is recorded.

## 4. Derivatives and thumbnails

Per asset (model reference, product reference, result):

- `preview`: long edge ~1024 px, WebP/JPEG — studio screens, compare view.
- `thumb`: long edge ~320 px — grids/lists (lazy-loaded, cached).
- `provider_ready`: generated per job (§5), not stored long-term beyond
  job audit needs (proposed: retain with job record for reproducibility,
  subject to retention policy).
- Generation is asynchronous (worker) with placeholder/blur-up states in
  UI; lists never block on derivative creation. See
  [PERFORMANCE_STRATEGY.md](PERFORMANCE_STRATEGY.md).

## 5. Preprocessing per task and provider

### 5.1 Common preparation

- Orientation normalisation; sRGB conversion; EXIF strip.
- Optional user-guided crop (model: full/half-body framing; product:
  garment region) with the crop stored as asset metadata so regeneration
  reuses it.
- Quality warnings (non-blocking unless provider-invalid): blur,
  underexposure, heavy occlusion, multiple people detected, garment
  partially out of frame. Detection methods are **proposed** (on-device
  or server vision checks) and must be validated for false positives
  across skin tones, body types, and garment styles before becoming
  blocking rules.

### 5.2 Garment virtual try-on

- FASHN `tryon-max`: crop model image to the person; crop
  product-on-model photos to the garment without the model's head (vendor
  guidance to avoid face carry-over); enforce verified limits (≤30 MiB,
  ≥15×15, aspect 1:16–16:1) — our stricter intake limits already satisfy
  these. Single garment image; whole-outfit image for multi-item looks.
- FASHN `tryon-v1.6`: category selection (`auto|tops|bottoms|one-pieces`)
  from product metadata with user override; `garment_photo_type`
  (`flat-lay|model|auto`) from product reference type; note fixed
  864×1296 processing — warn users choosing v1.6 that output detail is
  capped regardless of input size. v1.6 file limits unverified → apply
  our intake limits.
- Replicate `prunaai/p-image-try-on` (post-licence): person + up to 11
  garment images (guide users to ≤6 recommended); `preserve_input_size`
  implications explained (output at input resolution).
- Experimental editing try-on (Gemini/OpenAI): person image as character
  reference, garment as object reference within verified budgets
  (Gemini ≤10 objects + ≤4 characters on current workhorses; OpenAI ≤16
  edit images); prompt template specifies identity/garment preservation
  intent without promising it; labelled experimental in UX.

### 5.3 Product-to-model, object editing, background, enhancement

- Product-to-model: clean product reference preferred (flat-lay or
  cutout); optional face/background references only where the provider
  supports them and consent rules are satisfied.
- Object editing (bags, jewelry, accessories, non-wearables): object
  reference + model reference; scale/placement guidance via instruction
  text; never marketed as guaranteed realistic wear.
- Background removal/replacement: preserve subject edges (hair, sheer
  fabrics are known hard cases — QC flags, §7); replacement scenes via
  editing providers with lighting-consistency instruction.
- Enhancement/upscale: only provider-verified paths; record that
  enhancement can invent detail (logos/text may change) and keep the
  pre-enhancement result available.

## 6. Provider input transport

- Signed URLs: short-lived, single-purpose, unguessable; validity covers
  provider fetch + prediction duration with margin, then expires. Used
  for FASHN (recommended) and Replicate (URL preferred over data URL for
  files >256 KB).
- Base64: for sensitive human photos where the provider's retention is
  better with base64 (FASHN: processing copy deleted at request end,
  1-day backstop; record holds only a placeholder), and for Gemini/OpenAI
  inline inputs within their size constraints (OpenAI data URL maxLength
  20,971,520 chars; Gemini inline limits unverified → keep derivatives
  modest, proposed ≤10 MB).
- The choice is recorded per job for privacy auditability. Signed URLs
  and base64 payloads never appear in logs.

## 7. Output handling and quality checks

- Download/decode immediately (Replicate 1 h expiry; FASHN CDN 3 days /
  base64 60 min; Gemini/OpenAI base64 in response). Store original output
  bytes unchanged; derive preview/thumb; record dimensions, format,
  provider usage, and watermark presence (Gemini SynthID always).
- Automated QC (proposed methods; thresholds tuned on the Step 3 test
  set; failures flag for user review, never silently delete paid output):
  - Technical: decodable, expected dimensions/aspect, not blank/solid,
    not truncated.
  - Identity check: face-embedding similarity between model reference and
    result, with conservative thresholds and known limitations (pose,
    occlusion, demographic bias) — used as a warning signal ("identity
    may have drifted"), not a pass/fail guarantee. Face processing is
    opt-in-scoped to QC of the user's own assets, embeddings are not
    retained beyond QC need, and no identification of third parties is
    performed (see security doc).
  - Garment check: colour-histogram/region comparison and, where
    feasible, logo/text region similarity between garment reference and
    result — warning signal only.
  - Artefact heuristics: extra limbs/hands anomalies are **not** reliably
    detectable automatically; do not claim otherwise. User visual review
    with before/after compare is the primary quality gate.
- Regeneration reuses the same prepared inputs and parameters (seed
  where supported) so users can iterate without re-uploading.

## 8. Export

- Export original result bytes (PNG/JPEG as generated) or a chosen
  derivative; metadata stripped by default; optional provenance note
  (provider/model/date) embedded only if the user enables it. Gemini
  SynthID watermark cannot be removed and export copy must not imply
  otherwise.
- Share sheet / save-to-gallery on Android; download on web. Export does
  not change retention of the stored asset.

## 9. Open questions

- Final intake size/dimension limits after Step 3 provider testing
  (especially v1.6 and Gemini inline limits, currently unverified).
- On-device vs server person/garment detection for warnings (privacy,
  budget-device performance, accuracy across demographics).
- Whether identity/garment QC ships in v1 or as a fast follow, given
  bias/false-positive risk.
- HEIC/HEIF handling path on Android versions without native decode.
