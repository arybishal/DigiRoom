# DigitalRoom Auto-Update Guide (GitHub Releases)

From **v0.3.0** the app updates itself from GitHub. Repo:
**https://github.com/arybishal/DigiRoom**

On every launch (in the background, toggleable in Workspace → App updates) and
when the user taps **Check for updates**, the app calls
`https://api.github.com/repos/arybishal/DigiRoom/releases/latest`, compares the
release tag (e.g. `v0.4.0`) with the installed version, and if newer shows an
update dialog with the release notes as a numbered feature list. **Update now**
downloads the release's `.apk` asset inside the app (progress bar) and opens
Android's installer. Because every release is signed with the same key, the
update installs **over the old app — no uninstall, no data loss**.
(Android still asks the user to tap Install; fully silent install is only
possible via the Play Store. First time, Android may ask to allow "install
unknown apps" for DigitalRoom — the app guides the user to that setting.)

The repo is editable in the app: Workspace → App updates → GitHub repo
(prefilled `arybishal/DigiRoom`).

## One-time: first install of v0.3.0

v0.3.0 is signed with the new permanent release key; older builds used a debug
key, and Android refuses to update across different signatures. So **once**:
uninstall the old DigitalRoom, install `DigitalRoom.apk` v0.3.0. After that,
all updates are automatic over-the-top installs.

## Every new release (step by step)

1. Bump `versionCode` (+1) and `versionName` in
   `android/app/build.gradle.kts` (e.g. code 4, name `0.4.0`).
2. Build the signed release APK: `cd android && ./gradlew assembleRelease`
   → `app/build/outputs/apk/release/app-release.apk`. Rename/copy to
   `DigitalRoom.apk`.
3. On GitHub → repo → **Releases → Draft a new release**:
   - Tag: `v0.4.0` (must match versionName, with leading `v`)
   - Title: `DigitalRoom 0.4.0`
   - Notes: the feature list, one feature per bullet line — the app shows
     these as the numbered "What's new" list, in order. Example:

     ```
     ## What's new
     - Hashtag generator on Home
     - Dark mode (Light / Dark / System)
     - Publish articles to WordPress
     ```

   - Attach **`DigitalRoom.apk`** as a release asset (required — the app
     downloads the first `.apk` asset).
   - Publish release.
4. Done. Installed apps detect it on next launch and offer the update.

## Rules that keep auto-update working

- **Never lose the signing keystore** (`keystore/digitalroom-release.jks` +
  `keystore/keystore.properties`, git-ignored). Same key every release, or
  Android refuses the update. Keep a private backup. Never commit/share it.
- **Tag version must increase** and match `versionName`; `versionCode` must
  also increase. Same/lower = app correctly says "latest version".
- Always attach the `.apk` asset to the release; a release without one is
  reported in-app as "no .apk file attached yet".
- The repo must be public (the phone calls the GitHub API without login).
