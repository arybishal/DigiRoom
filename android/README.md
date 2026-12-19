# DigitalRoom — Android app

Kotlin + Jetpack Compose, single module, package `com.digitalroom.app`, minSdk 26, targetSdk 35.
**Anime UI: yellow / black / white**, thick black outlines, sticker chips, hard shadows.
Light / Dark / System themes. 5-tab navigation: Home, Create, Calendar, Assets, Workspace.

## Build
Requires JDK 17 and Android SDK (platform 35, build-tools 35.0.0).

    ./gradlew assembleRelease

APK output: `app/build/outputs/apk/release/app-release.apk`.
The deliverable APK is at the project root: `DigitalRoom.apk` (release-signed).

## v0.3.0 — auto-update + consistent signing
- **Release signing**: signed with the permanent keystore at
  `<project>/keystore/digitalroom-release.jks` (git-ignored, never in source
  zips; password only in `keystore/keystore.properties`). If the keystore is
  absent the release build falls back to debug signing so it still builds.
  ⚠️ v0.3.0's signature differs from the old debug APKs: uninstall the old app
  once, install v0.3.0, and every later update installs over it (data kept).
- **In-app auto-update from GitHub Releases**: on launch (toggleable) and via
  Workspace → App updates → Check for updates, the app calls
  `api.github.com/repos/arybishal/DigiRoom/releases/latest` (repo editable in
  Settings), compares the release tag with the installed version, shows the
  release notes as a numbered feature list, downloads the `.apk` asset in-app
  with progress, and opens the Android installer (FileProvider +
  REQUEST_INSTALL_PACKAGES, unknown-apps permission guided). Android still
  asks the user to tap Install — silent install needs Play Store.
- Release steps: see `UPDATE_GUIDE.md` in the project root.

## v0.2.0
- **Test API + Load models + model select** (Workspace → AI providers): real authenticated
  model-list calls for Gemini / OpenAI / Replicate with the user's own key; select from a
  dropdown or type a model name manually; selection persisted. Default text provider
  (Gemini/OpenAI) selector. FASHN has no zero-cost test endpoint — key checked at generation.
- **Hashtag Generator** (Home → Tools): paste a caption → AI returns 6 variations ×
  exactly 5 hashtags, numbered, each with Copy and Use-in-caption. Regenerate supported.
- **Dark mode**: Light / Dark / System in Workspace → Appearance, persisted, instant.
- **Anime redesign**: yellow/black/white everywhere, launcher icon included.
- **Multiple article templates**: add / edit / delete templates (Expert Blog Writer is the
  default); select via dropdown in Content Studio / New Blog Post; AI generation uses the
  selected template + writing rules. Template choice saved per draft.
- **WordPress websites**: Workspace → Settings → Website → WordPress → Add Website
  (site name, URL, username, Application Password, with in-form help). Multiple sites,
  masked password, real Test connection (`GET /wp-json/wp/v2/users/me`, `?rest_route=`
  fallback).
- **Publish from Content Studio**: website dropdown, Draft/Publish choice, confirm dialog
  before going live, real `POST /wp-json/wp/v2/posts` (simple markdown → HTML), success
  shows post ID + link.

## Also included (Step 2 Core Foundation)
Dashboard with brand switcher, Content Studio drafts, Expert Blog Writer template,
Writing Rules, Social Composer + scheduling + approvals, Calendar, Fashion/Image studio
photo picking (generation needs backend + key, no fake results), Brands, Automation
toggles, Assets, SEO/Analytics honest empty states. Local data persists (DataStore JSON).

## Honest limitations
- Live Gemini/OpenAI/WordPress calls are implemented against official endpoints but were
  not tested with real user keys/sites in this build environment.
- API keys and WordPress Application Passwords are stored in app-private on-device storage
  in this build; move to encrypted storage + backend vault before public release.
- Backend is not deployed yet: fashion try-on generation, social publishing and live
  analytics need the server + provider keys + platform app approvals.
- `legacy-tryon-v1/` preserves the earlier try-on-only Android code (not compiled).

## Structure
- `app/src/main/java/com/digitalroom/app/MainActivity.kt` — all screens (Compose)
- `app/src/main/java/com/digitalroom/app/Ai.kt` — Gemini/OpenAI/Replicate + WordPress HTTPS, hashtag parsing, markdown→HTML
- `app/src/main/java/com/digitalroom/app/Store.kt` — data models + DataStore persistence
- `app/src/main/assets/blog_writer_template.md` — official Expert Blog Writer template
- `app/src/test/.../StoreTest.kt` — unit tests (template, hashtag parsing, markdown)
