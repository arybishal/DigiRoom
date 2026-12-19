package com.digitalroom.app

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

// ================= Platform icons (drawn, no external assets) =================

/** Colored circle + recognizable glyph per platform. */
@Composable
fun PlatformIcon(platform: String, size: Int = 40) {
    val glyph: String
    val brush: Brush
    when (platform) {
        "Instagram" -> { glyph = "◎"; brush = Brush.linearGradient(
            listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF962FBF))) }
        "Facebook" -> { glyph = "f"; brush = Brush.linearGradient(
            listOf(Color(0xFF1877F2), Color(0xFF1877F2))) }
        "TikTok" -> { glyph = "♪"; brush = Brush.linearGradient(
            listOf(Color(0xFF25F4EE), Color(0xFF000000), Color(0xFFFE2C55))) }
        "YouTube" -> { glyph = "▶"; brush = Brush.linearGradient(
            listOf(Color(0xFFFF0000), Color(0xFFFF0000))) }
        "Threads" -> { glyph = "@"; brush = Brush.linearGradient(
            listOf(Color(0xFF000000), Color(0xFF000000))) }
        "LinkedIn" -> { glyph = "in"; brush = Brush.linearGradient(
            listOf(Color(0xFF0A66C2), Color(0xFF0A66C2))) }
        "Pinterest" -> { glyph = "P"; brush = Brush.linearGradient(
            listOf(Color(0xFFE60023), Color(0xFFE60023))) }
        "X" -> { glyph = "X"; brush = Brush.linearGradient(
            listOf(Color(0xFF000000), Color(0xFF000000))) }
        else -> { glyph = platform.take(1); brush = Brush.linearGradient(
            listOf(TrueBlack, TrueBlack)) }
    }
    Box(Modifier.size(size.dp).clip(CircleShape).background(brush), Alignment.Center) {
        Text(glyph, color = Color.White, fontWeight = FontWeight.ExtraBold,
            fontSize = (size * 0.44f).sp)
    }
}

/** Platform chip with icon beside the name. */
@Composable
fun PlatformChip(platform: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50))
        .background(if (selected) Accent else Soft)
        .clickable { onClick() }.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        PlatformIcon(platform, 26)
        Spacer(Modifier.width(8.dp))
        Text(platform, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) OnAccent else Ink, maxLines = 1)
    }
}

// ================= Credential specs (real API requirements) =================

data class CredField(val key: String, val label: String, val secret: Boolean = true,
                     val required: Boolean = true, val hint: String = "")

data class PlatformSpec(val platform: String, val fields: List<CredField>,
                        val requirement: String)

val SOCIAL_SPECS: Map<String, PlatformSpec> = listOf(
    PlatformSpec("Facebook", listOf(
        CredField("pageId", "Page ID", secret = false, hint = "Numeric ID of your Facebook Page"),
        CredField("pageAccessToken", "Page Access Token",
            hint = "Meta app with pages_manage_posts + pages_read_engagement")),
        "Facebook Page (not personal profile) + Meta app Page Access Token."),
    PlatformSpec("Instagram", listOf(
        CredField("igUserId", "Instagram account ID", secret = false,
            hint = "Professional (Business/Creator) account ID"),
        CredField("accessToken", "Access token",
            hint = "instagram_business_basic + instagram_business_content_publish")),
        "Instagram Business/Creator account + Meta app token. Personal accounts cannot post by API."),
    PlatformSpec("TikTok", listOf(
        CredField("accessToken", "Access token", hint = "Login Kit OAuth token, video.publish scope"),
        CredField("openId", "Open ID", secret = false, required = false,
            hint = "From the OAuth response")),
        "TikTok developer app + Content Posting API. Until TikTok audits the app, Direct Post is private-only."),
    PlatformSpec("YouTube", listOf(
        CredField("clientId", "OAuth Client ID", secret = false),
        CredField("clientSecret", "OAuth Client Secret"),
        CredField("refreshToken", "Refresh token", hint = "Scope youtube.upload; Testing tokens expire in 7 days"),
        CredField("channelId", "Channel ID", secret = false, required = false)),
        "Google Cloud project + YouTube Data API v3 + channel-owner OAuth (an API key cannot upload)."),
    PlatformSpec("X", listOf(
        CredField("apiKey", "API Key (consumer key)"),
        CredField("apiSecret", "API Key Secret"),
        CredField("accessToken", "Access Token"),
        CredField("accessTokenSecret", "Access Token Secret")),
        "X developer app with paid API plan (posting is not free), OAuth 1.0a user tokens with write permission."),
    PlatformSpec("LinkedIn", listOf(
        CredField("accessToken", "Access token", hint = "Scope w_member_social"),
        CredField("authorUrn", "Person/Org URN", secret = false,
            hint = "urn:li:person:… or urn:li:organization:…")),
        "LinkedIn developer app; personal posting self-serve, Company Page needs partner approval."),
    PlatformSpec("Pinterest", listOf(
        CredField("accessToken", "Access token", hint = "Scopes boards:read, pins:write"),
        CredField("boardId", "Board ID", secret = false, hint = "Board the Pins go to")),
        "Pinterest business account + developer app (trial access first, review for standard)."),
    PlatformSpec("Threads", listOf(
        CredField("threadsUserId", "Threads user ID", secret = false),
        CredField("accessToken", "Access token",
            hint = "threads_basic + threads_content_publish")),
        "Threads profile + Meta app with Threads API product.")
).associateBy { it.platform }

fun missingCredFields(acc: SocialAccount): List<CredField> =
    SOCIAL_SPECS[acc.platform]?.fields?.filter {
        it.required && acc.credentials[it.key].isNullOrBlank() } ?: emptyList()

fun socialIsComplete(acc: SocialAccount): Boolean = missingCredFields(acc).isEmpty()

/** Honest status: never "Connected" on username alone. */
fun socialStatus(acc: SocialAccount): String = when {
    !socialIsComplete(acc) -> "Setup incomplete"
    acc.testedAt > 0 -> "Tested OK"
    else -> "Connected"
}

// ================= Social API test / posting =================

object SocialApi {
    private fun http(url: String, method: String = "GET",
                     headers: Map<String, String> = emptyMap(),
                     body: String? = null, contentType: String = "application/json"): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 30_000; conn.readTimeout = 30_000
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", contentType)
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            return code to (stream?.bufferedReader()?.use(BufferedReader::readText) ?: "")
        } finally { conn.disconnect() }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    private fun cred(acc: SocialAccount, k: String): String = acc.credentials[k]?.trim() ?: ""

    private fun err(platform: String, code: Int, body: String): Ai.Result.Err {
        val detail = try {
            val o = JSONObject(body)
            o.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: o.optString("message").takeIf { it.isNotBlank() }
                ?: o.optString("detail").takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
        val base = when (code) {
            400 -> "$platform rejected the request (400) — check the IDs you entered."
            401, 403 -> "$platform rejected the credentials ($code) — token invalid, expired, or missing permission."
            404 -> "$platform could not find that account/ID (404)."
            429 -> "$platform rate limit reached (429). Try again later."
            else -> "$platform returned error $code."
        }
        return Ai.Result.Err(if (detail != null) "$base\n$detail" else base)
    }

    /** OAuth 1.0a HMAC-SHA1 Authorization header (X user-context calls). */
    internal fun oauth1Header(method: String, url: String, consumerKey: String,
                              consumerSecret: String, token: String, tokenSecret: String,
                              nonce: String, timestamp: String): String {
        fun pct(s: String): String = URLEncoder.encode(s, "UTF-8")
            .replace("+", "%20").replace("*", "%2A").replace("%7E", "~")
        val params = sortedMapOf(
            "oauth_consumer_key" to consumerKey, "oauth_nonce" to nonce,
            "oauth_signature_method" to "HMAC-SHA1", "oauth_timestamp" to timestamp,
            "oauth_token" to token, "oauth_version" to "1.0")
        val paramStr = params.entries.joinToString("&") { "${pct(it.key)}=${pct(it.value)}" }
        val baseStr = listOf(method.uppercase(), pct(url), pct(paramStr)).joinToString("&")
        val signingKey = "${pct(consumerSecret)}&${pct(tokenSecret)}"
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(signingKey.toByteArray(Charsets.UTF_8), "HmacSHA1"))
        val sig = java.util.Base64.getEncoder()
            .encodeToString(mac.doFinal(baseStr.toByteArray(Charsets.UTF_8)))
        val all = params + ("oauth_signature" to sig)
        return "OAuth " + all.entries.joinToString(", ") { "${pct(it.key)}=\"${pct(it.value)}\"" }
    }

    /** Safe read-only connection test. Returns the account name from the platform. */
    suspend fun testConnection(acc: SocialAccount): Ai.Result<String> =
        withContext(Dispatchers.IO) {
            try {
                if (!socialIsComplete(acc))
                    return@withContext Ai.Result.Err(
                        "Missing: " + missingCredFields(acc).joinToString(", ") { it.label })
                when (acc.platform) {
                    "Facebook" -> {
                        val (c, b) = http("https://graph.facebook.com/v21.0/${cred(acc, "pageId")}" +
                            "?fields=name&access_token=${enc(cred(acc, "pageAccessToken"))}")
                        if (c !in 200..299) err(acc.platform, c, b)
                        else Ai.Result.Ok(JSONObject(b).optString("name").ifBlank { acc.handle })
                    }
                    "Instagram" -> {
                        val (c, b) = http("https://graph.instagram.com/v21.0/${cred(acc, "igUserId")}" +
                            "?fields=username&access_token=${enc(cred(acc, "accessToken"))}")
                        if (c !in 200..299) err(acc.platform, c, b)
                        else Ai.Result.Ok("@" + JSONObject(b).optString("username").ifBlank { acc.handle })
                    }
                    "Threads" -> {
                        val (c, b) = http("https://graph.threads.net/v1.0/${cred(acc, "threadsUserId")}" +
                            "?fields=username&access_token=${enc(cred(acc, "accessToken"))}")
                        if (c !in 200..299) err(acc.platform, c, b)
                        else Ai.Result.Ok("@" + JSONObject(b).optString("username").ifBlank { acc.handle })
                    }
                    "TikTok" -> {
                        val (c, b) = http(
                            "https://open.tiktokapis.com/v2/user/info/?fields=open_id,display_name",
                            headers = mapOf("Authorization" to "Bearer ${cred(acc, "accessToken")}"))
                        if (c !in 200..299) err(acc.platform, c, b)
                        else {
                            val user = JSONObject(b).optJSONObject("data")?.optJSONObject("user")
                            Ai.Result.Ok(user?.optString("display_name")?.ifBlank { acc.handle } ?: acc.handle)
                        }
                    }
                    "YouTube" -> {
                        val form = "client_id=${enc(cred(acc, "clientId"))}" +
                            "&client_secret=${enc(cred(acc, "clientSecret"))}" +
                            "&refresh_token=${enc(cred(acc, "refreshToken"))}" +
                            "&grant_type=refresh_token"
                        val (c1, b1) = http("https://oauth2.googleapis.com/token", "POST",
                            body = form, contentType = "application/x-www-form-urlencoded")
                        if (c1 !in 200..299) err(acc.platform, c1, b1)
                        else {
                            val token = JSONObject(b1).optString("access_token")
                            val (c2, b2) = http(
                                "https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true",
                                headers = mapOf("Authorization" to "Bearer $token"))
                            if (c2 !in 200..299) err(acc.platform, c2, b2)
                            else {
                                val items = JSONObject(b2).optJSONArray("items")
                                val title = items?.optJSONObject(0)?.optJSONObject("snippet")
                                    ?.optString("title") ?: ""
                                if (title.isBlank()) Ai.Result.Err(
                                    "Token works but no YouTube channel found for this Google account.")
                                else Ai.Result.Ok(title)
                            }
                        }
                    }
                    "X" -> {
                        val url = "https://api.twitter.com/2/users/me"
                        val nonce = ByteArray(16).also { SecureRandom().nextBytes(it) }
                            .joinToString("") { "%02x".format(it) }
                        val header = oauth1Header("GET", url, cred(acc, "apiKey"),
                            cred(acc, "apiSecret"), cred(acc, "accessToken"),
                            cred(acc, "accessTokenSecret"), nonce,
                            (System.currentTimeMillis() / 1000).toString())
                        val (c, b) = http(url, headers = mapOf("Authorization" to header))
                        if (c !in 200..299) err(acc.platform, c, b)
                        else Ai.Result.Ok("@" + (JSONObject(b).optJSONObject("data")
                            ?.optString("username")?.ifBlank { acc.handle } ?: acc.handle))
                    }
                    "LinkedIn" -> {
                        val (c, b) = http("https://api.linkedin.com/v2/userinfo",
                            headers = mapOf("Authorization" to "Bearer ${cred(acc, "accessToken")}"))
                        if (c !in 200..299) err(acc.platform, c, b)
                        else Ai.Result.Ok(JSONObject(b).optString("name").ifBlank { acc.handle })
                    }
                    "Pinterest" -> {
                        val (c, b) = http("https://api.pinterest.com/v5/user_account",
                            headers = mapOf("Authorization" to "Bearer ${cred(acc, "accessToken")}"))
                        if (c !in 200..299) err(acc.platform, c, b)
                        else Ai.Result.Ok("@" + JSONObject(b).optString("username").ifBlank { acc.handle })
                    }
                    else -> Ai.Result.Err("No test endpoint for ${acc.platform}.")
                }
            } catch (e: Exception) {
                Ai.Result.Err("Could not reach ${acc.platform}: ${e.message ?: "network error"}")
            }
        }

    /**
     * Direct Facebook Page text/link post — the one client-side post that is
     * safe with a stored Page token (POST /{page-id}/feed). Other platforms
     * need public media URLs / upload flows / backend OAuth, so they stay
     * share-sheet + queue. Returns the new post id.
     */
    suspend fun postToFacebookPage(acc: SocialAccount, message: String, link: String): Ai.Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("message", message)
                    if (link.isNotBlank()) put("link", link)
                    put("access_token", cred(acc, "pageAccessToken"))
                }.toString()
                val (c, b) = http(
                    "https://graph.facebook.com/v21.0/${cred(acc, "pageId")}/feed",
                    "POST", body = payload)
                if (c !in 200..299) err("Facebook", c, b)
                else Ai.Result.Ok(JSONObject(b).optString("id"))
            } catch (e: Exception) {
                Ai.Result.Err("Could not reach Facebook: ${e.message ?: "network error"}")
            }
        }
}

// ================= Settings: Social accounts section =================

@Composable
fun SocialAccountsSection(d: AppData, update: ((AppData) -> AppData) -> Unit,
                          toast: (String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var deleteAcc by remember { mutableStateOf<SocialAccount?>(null) }
    var showGuides by remember { mutableStateOf(false) }

    SectionLabel(tr("social_accounts"))
    Text("Connect accounts here with their real API credentials. The Social Composer " +
        "only posts/schedules to accounts connected in this section.",
        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    Spacer(Modifier.height(12.dp))
    if (d.socialAccounts.isEmpty() && !adding)
        Text("No social accounts yet.", color = Muted, fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 10.dp))
    d.socialAccounts.forEach { acc ->
        val status = socialStatus(acc)
        CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformIcon(acc.platform, 44)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(acc.handle, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(acc.platform + if (acc.testedName.isNotBlank()) " · ${acc.testedName}" else "",
                        color = Muted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (acc.testedAt > 0)
                        Text("✓ Test successful · ${fmtDateTime(acc.testedAt)}", color = Green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.clip(RoundedCornerShape(50))
                    .background(if (status == "Setup incomplete") Soft else Accent)
                    .padding(horizontal = 10.dp, vertical = 5.dp)) {
                    Text(status, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        color = if (status == "Setup incomplete") Muted else OnAccent)
                }
                IconButton(onClick = { deleteAcc = acc }) {
                    Icon(Icons.Filled.Close, "Remove account", tint = Muted) }
            }
            if (status == "Setup incomplete")
                Text("Missing: " + missingCredFields(acc).joinToString(", ") { it.label } +
                    ". Username alone cannot post — add the API credentials.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(10.dp))
            PillButton(if (editingId == acc.id) "Close" else
                if (status == "Setup incomplete") "Complete setup" else "Edit credentials",
                Modifier.fillMaxWidth(), dark = false) {
                editingId = if (editingId == acc.id) null else acc.id
            }
            AnimatedVisibility(editingId == acc.id) {
                Column(Modifier.padding(top = 12.dp)) {
                    SocialAccountForm(acc.platform, acc, d, update, toast) { editingId = null }
                }
            }
        }
    }
    PillButton(if (adding) "Cancel" else "+ Add social account",
        Modifier.fillMaxWidth(), dark = !adding) { adding = !adding }
    AnimatedVisibility(adding) {
        var platform by remember { mutableStateOf("Instagram") }
        CardBox(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Text("Choose platform", fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SOCIAL_PLATFORMS.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        row.forEach { p -> PlatformChip(p, platform == p) { platform = p } }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            key(platform) {
                SocialAccountForm(platform, null, d, update, toast) { adding = false }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    TextButton(onClick = { showGuides = true }) {
        Text("How to get API — step-by-step guides",
            color = Ink, fontWeight = FontWeight.SemiBold) }
    if (showGuides) SocialApiGuidesDialog { showGuides = false }

    deleteAcc?.let { acc ->
        AlertDialog(onDismissRequest = { deleteAcc = null }, containerColor = Card,
            title = { Text("Remove account?", fontWeight = FontWeight.SemiBold) },
            text = { Text("${acc.platform} ${acc.handle} and its stored credentials will be " +
                "removed from DigiRoom. Your real ${acc.platform} account is not affected.") },
            confirmButton = { TextButton(onClick = {
                update { it.copy(socialAccounts = it.socialAccounts.filter { x -> x.id != acc.id }) }
                deleteAcc = null; toast("Account removed")
            }) { Text("Remove", color = Ink, fontWeight = FontWeight.SemiBold) } },
            dismissButton = { TextButton(onClick = { deleteAcc = null }) {
                Text("Cancel", color = Muted) } })
    }
}

@Composable
fun SocialAccountForm(platform: String, existing: SocialAccount?, d: AppData,
                      update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit,
                      onDone: () -> Unit) {
    val spec = SOCIAL_SPECS[platform] ?: return
    val scope = rememberCoroutineScope()
    var handle by remember(existing?.id, platform) { mutableStateOf(existing?.handle ?: "") }
    val values = remember(existing?.id, platform) {
        mutableStateMapOf<String, String>().apply {
            spec.fields.forEach { put(it.key, existing?.credentials?.get(it.key) ?: "") } }
    }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }

    fun build(testedAt: Long = existing?.testedAt ?: 0,
              testedName: String = existing?.testedName ?: ""): SocialAccount =
        SocialAccount(existing?.id ?: newId(), platform, handle.trim(),
            existing?.brandId ?: d.activeBrandId,
            existing?.createdAt ?: System.currentTimeMillis(),
            values.mapValues { it.value.trim() }.filterValues { it.isNotBlank() },
            testedAt, testedName)

    fun missing(): List<String> = buildList {
        if (handle.isBlank()) add("Handle / display name")
        spec.fields.filter { it.required && values[it.key].isNullOrBlank() }
            .forEach { add(it.label) }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        PlatformIcon(platform, 36)
        Spacer(Modifier.width(10.dp))
        Text(platform, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Ink)
    }
    Text(spec.requirement, color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
        modifier = Modifier.padding(top = 8.dp))
    var showGuide by remember(platform) { mutableStateOf(false) }
    TextButton(onClick = { showGuide = true },
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
        Text("How to get API for $platform ↗", color = Ink,
            fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
    if (showGuide) SocialApiGuidesDialog(platform) { showGuide = false }
    Spacer(Modifier.height(8.dp))
    Field(handle, { handle = it }, "Handle / display name (e.g. @yourbrand)")
    spec.fields.forEach { f ->
        Spacer(Modifier.height(10.dp))
        Field(values[f.key] ?: "", { values[f.key] = it },
            f.label + if (f.required) "" else " (optional)", password = f.secret)
        if (f.hint.isNotBlank())
            Text(f.hint, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
    status?.let { st ->
        Spacer(Modifier.height(10.dp))
        Text(st, color = if (statusOk) Green else Ink, fontSize = 13.sp,
            fontWeight = FontWeight.Medium, lineHeight = 18.sp)
    }
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton(if (busy) "Testing…" else "Test connection", Modifier.weight(1f), dark = false) {
            if (busy) return@PillButton
            val miss = missing()
            if (miss.isNotEmpty()) {
                statusOk = false
                status = "Fill required fields first: " + miss.joinToString(", ")
                return@PillButton
            }
            busy = true; status = null
            scope.launch {
                when (val r = SocialApi.testConnection(build())) {
                    is Ai.Result.Ok -> {
                        val acc = build(System.currentTimeMillis(), r.value)
                        update { data -> data.copy(socialAccounts =
                            if (existing == null) data.socialAccounts + acc
                            else data.socialAccounts.map { if (it.id == acc.id) acc else it }) }
                        statusOk = true
                        status = "✓ Test successful — connected as ${r.value}. Account saved."
                        AppLog.log("Social test OK: $platform"); toast("$platform connected: ${r.value}")
                    }
                    is Ai.Result.Err -> { statusOk = false; status = r.message; AppLog.log("Social test failed: $platform") }
                }
                busy = false
            }
        }
        PillButton("Save account", Modifier.weight(1f)) {
            val miss = missing()
            if (miss.isNotEmpty()) {
                statusOk = false
                status = "Cannot save yet — missing: " + miss.joinToString(", ") +
                    ". Username alone is not a connection."
                return@PillButton
            }
            val acc = build()
            update { data -> data.copy(socialAccounts =
                if (existing == null) data.socialAccounts + acc
                else data.socialAccounts.map { if (it.id == acc.id) acc else it }) }
            toast("$platform account saved")
            onDone()
        }
    }
    Text("Credentials stay on this phone (and in your private backup file). " +
        "Test connection is read-only — it never posts anything.",
        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
}
