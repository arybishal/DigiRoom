package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * In-app auto-update from GitHub Releases.
 *
 * The app checks https://api.github.com/repos/<owner>/<repo>/releases/latest
 * (default repo: arybishal/DigiRoom, editable in Settings → App updates).
 * The release tag (e.g. "v0.4.0") is compared with the installed version;
 * if newer, an update dialog shows the release notes as a feature list,
 * downloads the release's .apk asset in-app with progress, and opens the
 * Android installer. Every release is signed with the same key, so updates
 * install over the old app with no uninstall and no data loss.
 * Android still asks the user to tap Install (silent install is impossible
 * outside the Play Store / device-owner mode).
 */
data class UpdateInfo(
    val versionName: String,      // e.g. "0.4.0" (tag without leading v)
    val tagName: String,          // e.g. "v0.4.0"
    val apkUrl: String,           // browser_download_url of the .apk asset
    val notes: String,            // raw release body (markdown)
    val features: List<String>    // release body parsed into list items, in order
)

/** "v0.4.0" / "0.4" → listOf(0,4,0); non-numeric parts become 0. */
fun parseVersion(tag: String): List<Int> =
    tag.trim().removePrefix("v").removePrefix("V")
        .split(".").map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        .let { if (it.isEmpty()) listOf(0) else it }

fun isNewerVersion(remoteTag: String, currentVersionName: String): Boolean {
    val r = parseVersion(remoteTag)
    val c = parseVersion(currentVersionName)
    for (i in 0 until maxOf(r.size, c.size)) {
        val rv = r.getOrElse(i) { 0 }
        val cv = c.getOrElse(i) { 0 }
        if (rv != cv) return rv > cv
    }
    return false
}

/** Release-notes markdown → ordered feature list items (bullets/numbers/headings handled). */
fun releaseFeatureList(body: String): List<String> {
    val items = mutableListOf<String>()
    for (raw in body.lines()) {
        var line = raw.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("#")) continue // headings are section titles, not features
        line = line.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim()
        line = line.replace(Regex("^\\d+[.)]\\s*"), "").trim()
        line = line.replace("**", "").replace("`", "").trim()
        if (line.isNotEmpty()) items += line
    }
    return items
}

/** Parse a GitHub "latest release" API response. Null if no tag or no .apk asset. */
fun parseGitHubRelease(json: String): UpdateInfo? = try {
    val o = JSONObject(json)
    val tag = o.optString("tag_name").trim()
    val assets = o.optJSONArray("assets")
    var apkUrl = ""
    if (assets != null) {
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val name = a.optString("name")
            val url = a.optString("browser_download_url")
            // Only accept an https github.com download URL: the repo string
            // can arrive via an imported backup, and this URL decides what
            // APK the user is prompted to install. (Android's signature
            // check is the last line of defence, not the only one.)
            if (name.endsWith(".apk", ignoreCase = true) && isTrustedApkUrl(url)) { apkUrl = url; break }
        }
    }
    if (tag.isBlank() || apkUrl.isBlank()) null
    else {
        val body = o.optString("body")
        UpdateInfo(
            versionName = tag.removePrefix("v").removePrefix("V"),
            tagName = tag,
            apkUrl = apkUrl,
            notes = body,
            features = releaseFeatureList(body)
        )
    }
} catch (_: Exception) { null }

/** True only for https://github.com/... release asset URLs. */
internal fun isTrustedApkUrl(url: String): Boolean = try {
    val u = URL(url.trim())
    u.protocol.equals("https", ignoreCase = true) &&
        u.host.equals("github.com", ignoreCase = true)
} catch (_: Exception) { false }

/** Tag text is remote input — never let it escape the updates folder. */
internal fun safeApkFileName(versionName: String): String =
    "DigitalRoom-" + versionName.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk"

object Updater {

    sealed interface CheckResult {
        data class Available(val info: UpdateInfo) : CheckResult
        data object UpToDate : CheckResult
        data class Failed(val message: String) : CheckResult
    }

    /** repo = "owner/name", e.g. "arybishal/DigiRoom". */
    suspend fun check(repo: String): CheckResult = withContext(Dispatchers.IO) {
        val clean = repo.trim().trim('/').removePrefix("https://github.com/")
        if (!clean.contains("/")) return@withContext CheckResult.Failed(
            "Update check is not configured.")
        val url = "https://api.github.com/repos/$clean/releases/latest"
        try {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 15_000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "DigitalRoom-Android")
                when (val code = conn.responseCode) {
                    in 200..299 -> {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val info = parseGitHubRelease(body) ?: return@withContext CheckResult.Failed(
                            "Latest GitHub release has no .apk file attached yet.")
                        if (isNewerVersion(info.tagName, BuildConfig.VERSION_NAME))
                            CheckResult.Available(info) else CheckResult.UpToDate
                    }
                    404 -> CheckResult.Failed(
                        "No GitHub release found for $clean yet. Create a release with the APK attached — see UPDATE_GUIDE.md.")
                    403, 429 -> CheckResult.Failed("GitHub rate limit hit — try again in a little while.")
                    else -> CheckResult.Failed("GitHub answered HTTP $code.")
                }
            } finally { conn.disconnect() }
        } catch (_: UnknownHostException) {
            CheckResult.Failed("No internet connection — could not check for updates.")
        } catch (_: SocketTimeoutException) {
            CheckResult.Failed("Update check timed out — try again.")
        } catch (e: Exception) {
            CheckResult.Failed("Update check failed: ${e.message ?: "unknown error"}")
        }
    }

    /** Downloads the release APK into app cache; onProgress receives 0..100 (or -1 if size unknown). */
    suspend fun download(context: Context, info: UpdateInfo, onProgress: (Int) -> Unit): Ai.Result<File> =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                if (!isTrustedApkUrl(info.apkUrl))
                    return@withContext Ai.Result.Err(
                        "Update download blocked: APK URL is not an https github.com link.")
                val out = File(dir, safeApkFileName(info.versionName))
                val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
                try {
                    conn.connectTimeout = 30_000
                    conn.readTimeout = 60_000
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("User-Agent", "DigitalRoom-Android")
                    val code = conn.responseCode
                    if (code !in 200..299) return@withContext Ai.Result.Err("Download failed: GitHub answered HTTP $code.")
                    val total = conn.contentLengthLong
                    var done = 0L
                    conn.inputStream.use { input ->
                        out.outputStream().use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                                done += n
                                if (done > 400L * 1024 * 1024) {
                                    out.delete()
                                    return@withContext Ai.Result.Err(
                                        "Download stopped: file is larger than 400 MB.")
                                }
                                withContext(Dispatchers.Main) {
                                    onProgress(if (total > 0) ((done * 100) / total).toInt() else -1)
                                }
                            }
                        }
                    }
                } finally { conn.disconnect() }
                if (!out.exists() || out.length() == 0L)
                    Ai.Result.Err("Downloaded file is empty — check the APK attached to the GitHub release.")
                else Ai.Result.Ok(out)
            } catch (_: UnknownHostException) {
                Ai.Result.Err("No internet connection — download failed.")
            } catch (_: SocketTimeoutException) {
                Ai.Result.Err("Download timed out — try again on a better connection.")
            } catch (e: Exception) {
                Ai.Result.Err("Download failed: ${e.message ?: "unknown error"}")
            }
        }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** Opens Android's "install unknown apps" permission screen for this app. */
    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Launches the system installer for a downloaded APK. Returns error text or null. */
    fun install(context: Context, apk: File): String? = try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        null
    } catch (e: Exception) {
        "Could not open the installer: ${e.message ?: "unknown error"}"
    }
}
