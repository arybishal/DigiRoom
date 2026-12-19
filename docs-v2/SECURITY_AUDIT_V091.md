# DigiRoom v0.9.1 — Security Audit

- **Scope:** Android app (`android/app`, Kotlin/Compose, v0.9.0 codebase).
  Secret storage, logging, backup export, cleartext/network, exported
  components, FileProvider, WebView, URL shortener, PDF/DOCX parsing,
  intents/deep links, clipboard, screenshots, dependencies.
- **Method:** full source grep + read of `Store.kt`, `Ai.kt`, `Social.kt`,
  `Update.kt`, `AppExtras.kt` (AppLog), `BgModels.kt`, `PdfTools.kt`,
  `PdfExtras.kt`, `FindTrends.kt`, `OriginalityTools.kt` (shortener),
  `AndroidManifest.xml` (source + merged), `res/xml/file_paths.xml`,
  `build.gradle.kts`. No dynamic/device testing.
- **Severity:** Critical / High / Medium / Low / Info.
  Status: **Fixed** (this change), **Accepted** (documented risk), or
  **Recommend** (needs product decision / other owner).

## Summary

The app's design is sound for a BYOK tool: keys go only to the provider the
user configured, over HTTPS, with no DigiRoom server in between; there is no
WebView, no deep link, and no `Log.*` call anywhere. The one serious gap was
**secrets at rest**: every API key, WordPress application password and social
token sat in DataStore as plain JSON, and `allowBackup="true"` let Android
Auto Backup copy that file to the cloud. That is now encrypted with a
device-bound AndroidKeyStore key, with in-place migration so existing users
keep their keys.

## Findings

| # | Finding | Severity | Status |
|---|---------|----------|--------|
| 1 | All secrets (AI keys, WP app passwords, social tokens) stored as **plain JSON in DataStore** (`Store.kt`); readable via backup extraction, rooted/forensic access, or any future file-disclosure bug | High | **Fixed** |
| 2 | `allowBackup="true"` with no backup rules: plain secret JSON eligible for cloud Auto Backup and device transfer | High | **Fixed** |
| 3 | Update APK URL trusted from GitHub API response; update repo string can arrive via imported backup, so a hostile backup could point the installer prompt at an arbitrary APK URL. Release tag also used unsanitised in the download filename (path traversal) | Medium | **Fixed** |
| 4 | WordPress site URL / editable provider base URL could be `http://…`, sending Basic-auth app password / Bearer key in clear text (in practice blocked by platform cleartext default, but as a confusing failure, and one manifest change away from leaking) | Medium | **Fixed** |
| 5 | In-app log (`AppLog`) relied on callers never passing secrets; crash handler and recipe failures log exception/API messages, and the log has a Copy button | Low | **Fixed** (redaction) |
| 6 | `file_paths.xml` exposed an unused `external-files/updates/` path; conversely `files/generated/` (AI images) was missing, so sharing those threw | Low | **Fixed** |
| 7 | Unbounded reads of untrusted/remote data: AI response body, update APK download, BG model download, `.docx` zip entry (zip bomb), Trends RSS | Low | **Fixed** (caps; RSS already small/fixed host) |
| 8 | Trends "Open" handed feed-supplied URL to `ACTION_VIEW` with no scheme check (`intent:`/`file:` from a compromised feed) | Low | **Fixed** |
| 9 | Backup export is plain JSON containing all secrets | Medium | **Accepted + hardened** (see below) |
| 10 | Meta (Facebook/Instagram/Threads) access tokens sent as URL query parameter in connection tests | Low | **Accepted** |
| 11 | No screenshot/recents protection (`FLAG_SECURE`) on credential screens | Low | **Recommend** (opt-in toggle) |
| 12 | BG-remover models downloaded from mutable Hugging Face `main` URLs, size-checked only, no pinned revision/hash | Low | **Recommend** |
| 13 | PDF/DOCX parsing of user-picked files via PdfBox-Android 2.0.27.0; no size/page caps on picked-file copy | Low | **Accepted / Recommend** |
| 14 | Release build `isMinifyEnabled = false`; no dependency lockfile or automated dependency scanning; ML Kit subject segmentation is a beta (`16.0.0-beta1`) | Info | **Recommend** |

## Fixes applied

### 1+2. Encrypted storage with migration (`Store.kt`, manifest, backup rules)

- Whole `AppData` JSON is now AES-256-GCM encrypted with a non-exportable
  AndroidKeyStore key (`digiroom_app_data_v1`, randomized IV per save).
  DataStore holds only `enc:v1:<base64(iv‖ciphertext)>`. No new dependency
  (AndroidX Security/EncryptedSharedPreferences is deprecated; Keystore +
  `javax.crypto` is the supported path).
- **Migration:** a legacy plain-JSON value is decoded as before and rewritten
  encrypted on first load; the rewrite re-checks the current value inside the
  DataStore edit so a concurrent worker save is never clobbered. If the
  migration write fails, data stays readable and the next load/save retries.
  Existing keys/passwords/tokens are preserved — this was the hard
  requirement and the reason for encrypting in place rather than moving to a
  new store.
- **Key-loss handling:** if ciphertext cannot be decrypted (e.g. restored
  without its Keystore key), the blob is parked under
  `app_data_json_unreadable` and never overwritten; the app starts fresh so
  backup import can restore. It is not silently destroyed by the next save.
- `usesCleartextTraffic="false"` is now explicit.
- New `res/xml/backup_rules.xml` (pre-Android 12) and
  `res/xml/data_extraction_rules.xml` (Android 12+ cloud backup **and**
  device transfer) exclude `datastore/` (ciphertext whose key cannot travel
  with it would restore as unreadable data) and `bg-models/` (large,
  re-downloadable). Other app files still back up normally.
  **Behaviour change to note:** switching phones via Google backup/device
  transfer no longer carries DigiRoom data; the in-app backup export/import
  is the migration path (it already was the only reliable one for keys).
- Unit tests: encrypt/decrypt round-trip, tamper/wrong-key/plaintext
  rejection (`SecurityAuditTest`).

### 3. Update download hardening (`Update.kt`)

- `parseGitHubRelease` only accepts an APK asset whose URL is
  `https://github.com/…`; `download()` re-checks before fetching. Android's
  same-signer rule already blocked installing a foreign APK over DigiRoom,
  but the user should never be prompted to install one at all.
- Download filename is sanitised (`safeApkFileName`) so a hostile tag like
  `../../x` cannot escape `cache/updates/`.
- Download capped at 400 MB (partial file deleted).

### 4. No credentials over cleartext (`Ai.kt`)

- WordPress base URL: `http://` is upgraded to `https://` (app password is
  Basic auth). Editable provider base URL (TokenRouter): same upgrade, and a
  bare host gets `https://` prepended. All built-in endpoints were already
  HTTPS; keys are sent as headers (`Authorization` / `x-goog-api-key`),
  never in URLs.

### 5. Log redaction (`AppExtras.kt`)

- No `android.util.Log`/`println` anywhere in the app. The in-app `AppLog`
  ring buffer now redacts credential-shaped text (Authorization/Bearer/Basic,
  `sk-…`, `AIza…`, `gsk_…`, `api_key=`/`access_token=`/`password=`/…) before
  storing, so crash/API error messages and the Copy-log button cannot leak a
  secret even if a future caller logs one. Callers audited: provider/social
  test results log names only; crash handler logs exception class+message
  (now redacted).

### 6. FileProvider paths (`res/xml/file_paths.xml`)

- Removed unused `external-files-path updates/`. Added `files/generated/`
  (AI-generated images are shared from there; previously `getUriForFile`
  would throw). Paths remain narrow subdirectories of cache/files — never
  `datastore/`, `shared_prefs/`, or a root. Provider is `exported=false`
  with `grantUriPermissions=true`; every share intent sets
  `FLAG_GRANT_READ_URI_PERMISSION` per-URI.

### 7+8. Untrusted input caps and scheme check

- AI HTTP response body capped at 32 MB (fits base64 image replies).
- BG model download capped at ~1.2× expected size + 1 MB.
- `.docx` `word/document.xml` decompression capped at 32 MB (zip bomb).
- Trends feed links: only `http(s)` URLs are handed to `ACTION_VIEW`.
  RSS parsing is regex-based (no XML parser, so no XXE surface).

## Accepted risks / notes per audit area

- **Backup export (9):** plain JSON by design — it is the portable restore
  format and the new-phone migration path. Mitigations already present: the
  export UI warns prominently that the file contains API keys, WordPress
  passwords and social tokens, and the toast repeats "keep the file
  private". Added `containsSecrets: true` + a `warning` field inside the
  file itself. A password-encrypted backup option is the natural next step
  (product decision; format change) — **recommend** for a later release.
  Import validates the `app: "DigitalRoom"` wrapper (or legacy shape) and
  asks for confirmation before replacing all data; note an imported backup
  can set `githubRepo`/base URLs, which is why fixes 3–4 validate at use
  time rather than trusting stored values.
- **Meta tokens in query string (10):** Facebook/Instagram/Threads
  connection tests pass `access_token` as a query parameter, which is Meta's
  documented Graph API method, over HTTPS to Meta's own hosts. Query strings
  can appear in the provider's server logs; moving to an `Authorization`
  header is supported for Facebook but less certain for Instagram/Threads
  login flows, so it was not changed blind. All other providers use headers.
- **URL shortener:** warning is present and honest ("your long URL is sent
  to <service>… anyone with the short link can open it. Do not shorten
  private or password-protected links."). Requests are HTTPS to
  is.gd/v.gd/tinyurl.com with the URL encoded as a parameter; no keys
  involved. History is stored in the now-encrypted store. No change needed.
- **Exported components:** source manifest exports only `MainActivity`
  (launcher intent-filter, no deep links, no intent extras read) and the
  FileProvider is non-exported. Merged manifest adds WorkManager's job
  services, exported but protected by `BIND_JOB_SERVICE`/`DUMP`
  permissions. No receivers, no custom services. Permissions are minimal:
  INTERNET, REQUEST_INSTALL_PACKAGES (self-update), RECORD_AUDIO,
  POST_NOTIFICATIONS (+ library WAKE_LOCK/ACCESS_NETWORK_STATE/
  RECEIVE_BOOT_COMPLETED/FOREGROUND_SERVICE from WorkManager).
- **WebView:** none in the app — no JS bridge/file-access surface.
- **Intents out:** share sheets carry user content/media URIs with read
  grants; developer-site links are hardcoded HTTPS; composer share uses
  stored media URIs (a hostile imported backup could put an arbitrary
  content URI there, but sharing still requires the user to tap Post and
  pick a target app — accepted).
- **Clipboard:** secrets are never copied to the clipboard; copy actions are
  generated content, captions, links, and the (now redacted) log. Android
  13+ shows a clipboard preview — acceptable for user-initiated copies.
- **Screenshots (11):** credential fields are password-masked, but there is
  no `FLAG_SECURE`, so recents thumbnails/screenshots can show settings
  screens. Forcing it app-wide would break legitimate screenshots of
  designs/posts (core use), so **recommend** an opt-in "Protect credential
  screens" toggle in Workspace (needs `MainActivity` change — outside this
  task's file ownership).
- **PDF parsing (13):** files are user-picked via the system picker, copied
  to app cache, parsed on-device by PdfBox-Android; no JavaScript execution,
  no network fetch of embedded resources. Residual risk is a parser bug in
  PdfBox triggered by a malicious PDF the user opens — same trust level as
  any PDF reader. Picked-file copy has no size cap; a huge file can fill
  cache (user-initiated, cache is evictable). **Recommend** keeping
  PdfBox-Android updated and considering a generous copy cap (e.g. 500 MB).
- **Dependencies (14):** versions are reasonably current (Compose BOM
  2024.12.01, core-ktx 1.15.0, Coil 2.7.0, ZXing 3.5.3, ONNX Runtime
  1.20.0, WorkManager 2.9.0, DataStore 1.1.1, ExifInterface 1.3.7).
  No lockfile/verification metadata and no automated vuln scanning were
  found; ML Kit subject segmentation is a beta. Release minification is
  off (larger APK, easier reverse engineering — low impact for a BYOK app
  with no embedded secrets; no API keys are compiled into the APK).
  **Recommend:** enable Dependabot/OSV scanning on the repo, pin BG model
  URLs to a Hugging Face revision + SHA-256 (12), and re-check PdfBox /
  ONNX Runtime advisories at each release. This audit did not query a
  vulnerability database, so "no known issues" is **not** claimed.

## Files changed

- `android/app/src/main/java/com/digitalroom/app/Store.kt` — encrypted
  storage + migration + backup `containsSecrets` marker
- `android/app/src/main/AndroidManifest.xml` — cleartext off, backup rules
- `android/app/src/main/res/xml/file_paths.xml` — narrowed/fixed paths
- `android/app/src/main/res/xml/backup_rules.xml` — new
- `android/app/src/main/res/xml/data_extraction_rules.xml` — new
- `android/app/src/main/java/com/digitalroom/app/Ai.kt` — https upgrade,
  response cap
- `android/app/src/main/java/com/digitalroom/app/AppExtras.kt` — log redaction
- `android/app/src/main/java/com/digitalroom/app/Update.kt` — trusted APK
  URL, safe filename, download cap
- `android/app/src/main/java/com/digitalroom/app/BgModels.kt` — download cap
- `android/app/src/main/java/com/digitalroom/app/PdfExtras.kt` — docx zip cap
- `android/app/src/main/java/com/digitalroom/app/FindTrends.kt` — scheme check
- `android/app/src/test/java/com/digitalroom/app/SecurityAuditTest.kt` — new
  tests (crypto round-trip/tamper, redaction, update URL, filename, base-URL
  upgrade, backup marker)
- `docs-v2/SECURITY_AUDIT_V091.md` — this document

`MainActivity.kt` / `Tools.kt` / `OriginalityTools.kt` were not edited.
