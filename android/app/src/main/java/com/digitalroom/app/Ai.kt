package com.digitalroom.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Direct HTTPS calls to AI providers using the user's own API key (BYOK).
 * Keys are only sent to the provider's official endpoint, never logged or shown.
 */
object Ai {

    sealed interface Result<out T> {
        data class Ok<T>(val value: T) : Result<T>
        data class Err(val message: String) : Result<Nothing>
    }

    private data class HttpResp(val code: Int, val body: String)

    private fun http(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        jsonBody: String? = null
    ): HttpResp {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 30_000
            conn.readTimeout = 30_000
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (jsonBody != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            return HttpResp(code, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun friendlyError(provider: String, code: Int, body: String): String {
        val detail = try {
            val o = JSONObject(body)
            o.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: o.optString("detail").takeIf { it.isNotBlank() }
                ?: o.optString("message").takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
        val base = when (code) {
            400 -> "Bad request — check the selected model name is correct."
            401, 403 -> "Invalid API key for $provider. Check the key and try again."
            404 -> "Not found — the selected model may not exist for your key."
            429 -> "Rate limit or quota reached on your $provider account. Try again later."
            in 500..599 -> "$provider server error ($code). Try again in a moment."
            else -> "$provider returned error $code."
        }
        return if (detail != null && code !in listOf(401, 403)) "$base\n$detail" else base
    }

    private suspend fun <T> call(provider: String, block: () -> Result<T>): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (e: UnknownHostException) {
                Result.Err("No internet connection. Check your network and try again.")
            } catch (e: SocketTimeoutException) {
                Result.Err("Request to $provider timed out. Check your connection and try again.")
            } catch (e: Exception) {
                Result.Err("Could not reach $provider: ${e.message ?: "unknown error"}")
            }
        }

    // ---------- Model listing / API test ----------

    /** Real authenticated call: lists models. Doubles as the "Test API" check. */
    suspend fun loadModels(provider: String, apiKey: String): Result<List<String>> {
        if (apiKey.isBlank()) return Result.Err("Add your $provider API key first.")
        return call(provider) {
            when (provider) {
                "Google Gemini" -> {
                    val r = http(
                        "https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000",
                        headers = mapOf("x-goog-api-key" to apiKey.trim())
                    )
                    if (r.code !in 200..299) return@call Result.Err(friendlyError(provider, r.code, r.body))
                    val models = JSONObject(r.body).optJSONArray("models") ?: JSONArray()
                    val names = mutableListOf<String>()
                    for (i in 0 until models.length()) {
                        val m = models.getJSONObject(i)
                        val methods = m.optJSONArray("supportedGenerationMethods")
                        val canGenerate = methods != null &&
                            (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                        if (canGenerate) names.add(m.optString("name").removePrefix("models/"))
                    }
                    Result.Ok(names.filter { it.isNotBlank() }.sorted())
                }
                "OpenAI" -> {
                    val r = http(
                        "https://api.openai.com/v1/models",
                        headers = mapOf("Authorization" to "Bearer ${apiKey.trim()}")
                    )
                    if (r.code !in 200..299) return@call Result.Err(friendlyError(provider, r.code, r.body))
                    val data = JSONObject(r.body).optJSONArray("data") ?: JSONArray()
                    val ids = (0 until data.length()).map { data.getJSONObject(it).optString("id") }
                    val chat = ids.filter { id ->
                        (id.startsWith("gpt-") || id.startsWith("chatgpt-") ||
                            Regex("^o[0-9]").containsMatchIn(id)) &&
                            listOf("audio", "realtime", "image", "tts", "whisper", "embedding",
                                "moderation", "transcribe", "search").none { id.contains(it) }
                    }
                    Result.Ok(chat.ifEmpty { ids }.sorted())
                }
                "Replicate" -> {
                    val r = http(
                        "https://api.replicate.com/v1/models",
                        headers = mapOf("Authorization" to "Bearer ${apiKey.trim()}")
                    )
                    if (r.code !in 200..299) return@call Result.Err(friendlyError(provider, r.code, r.body))
                    val results = JSONObject(r.body).optJSONArray("results") ?: JSONArray()
                    val names = (0 until results.length()).map {
                        val m = results.getJSONObject(it)
                        "${m.optString("owner")}/${m.optString("name")}"
                    }
                    Result.Ok(names.filter { it.length > 1 }.sorted())
                }
                else -> Result.Err("Model listing is not available for $provider yet. " +
                    "Your key is checked when you generate.")
            }
        }
    }

    // ---------- Text generation ----------

    suspend fun generateText(
        provider: String, apiKey: String, model: String, prompt: String
    ): Result<String> {
        if (apiKey.isBlank()) return Result.Err("Add your $provider API key in Workspace first.")
        if (model.isBlank()) return Result.Err("Select a $provider model in Workspace (Load models) first.")
        return call(provider) {
            when (provider) {
                "Google Gemini" -> {
                    val body = JSONObject().apply {
                        put("contents", JSONArray().put(JSONObject().apply {
                            put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                        }))
                        put("generationConfig", JSONObject().put("temperature", 0.8))
                    }.toString()
                    val r = http(
                        "https://generativelanguage.googleapis.com/v1beta/models/${model.trim()}:generateContent",
                        method = "POST",
                        headers = mapOf("x-goog-api-key" to apiKey.trim()),
                        jsonBody = body
                    )
                    if (r.code !in 200..299) return@call Result.Err(friendlyError(provider, r.code, r.body))
                    val parts = JSONObject(r.body).optJSONArray("candidates")
                        ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                    val text = if (parts == null) "" else
                        (0 until parts.length()).joinToString("") { parts.optJSONObject(it)?.optString("text") ?: "" }
                    if (text.isBlank()) Result.Err("Gemini returned an empty response. Try Regenerate.")
                    else Result.Ok(text.trim())
                }
                "OpenAI" -> {
                    val body = JSONObject().apply {
                        put("model", model.trim())
                        put("messages", JSONArray()
                            .put(JSONObject().put("role", "system")
                                .put("content", "You are a helpful social media assistant. Follow the output format exactly."))
                            .put(JSONObject().put("role", "user").put("content", prompt)))
                        put("temperature", 0.8)
                    }.toString()
                    val r = http(
                        "https://api.openai.com/v1/chat/completions",
                        method = "POST",
                        headers = mapOf("Authorization" to "Bearer ${apiKey.trim()}"),
                        jsonBody = body
                    )
                    if (r.code !in 200..299) return@call Result.Err(friendlyError(provider, r.code, r.body))
                    val text = JSONObject(r.body).optJSONArray("choices")
                        ?.optJSONObject(0)?.optJSONObject("message")?.optString("content") ?: ""
                    if (text.isBlank()) Result.Err("OpenAI returned an empty response. Try Regenerate.")
                    else Result.Ok(text.trim())
                }
                else -> Result.Err("Text generation is available with Gemini or OpenAI. " +
                    "Choose one as your default text provider in Workspace.")
            }
        }
    }

    fun hashtagPrompt(caption: String): String = """
        Generate hashtag sets for this social media caption.

        Caption:
        "$caption"

        Rules:
        - Give exactly 6 variations.
        - Each variation must contain exactly 5 hashtags.
        - Hashtags must be relevant to the caption topic, mixing niche and popular tags.
        - Match the caption's language and topic.
        - No banned, spammy, misleading or unrelated hashtags.
        - No duplicate hashtags inside one variation.
        - Output ONLY 6 numbered lines, like:
        1. #tag1 #tag2 #tag3 #tag4 #tag5
        2. #tag1 #tag2 #tag3 #tag4 #tag5
        - No explanations, no extra text.
    """.trimIndent()
}

/**
 * Parse an AI hashtag response into variations of exactly 5 hashtags.
 * Handles numbered lines, plain lines, and one big block of hashtags.
 */
fun parseHashtagVariations(text: String): List<List<String>> {
    val tagRegex = Regex("#[\\p{L}\\p{N}_]+")
    fun tagsIn(s: String): List<String> =
        tagRegex.findAll(s).map { it.value }.distinctBy { it.lowercase() }.toList()

    val perLine = text.lines().map { tagsIn(it) }.filter { it.isNotEmpty() }
    val complete = perLine.filter { it.size >= 5 }.map { it.take(5) }
    val pool = tagsIn(text)
    // One big block (or too few lines): chunk the pool into groups of 5 instead.
    if (complete.size >= 2 || pool.size < 10) {
        if (complete.isNotEmpty()) return complete.take(6)
    }
    return pool.chunked(5).filter { it.size == 5 }.take(6)
}

// ---------- WordPress (Application Passwords, Basic auth) ----------

data class WpPublishResult(val id: Long, val link: String, val status: String)

object WordPress {
    private fun base(site: WpSite): String {
        var u = site.url.trim().trimEnd('/')
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        return u
    }

    private fun auth(site: WpSite): String {
        val raw = "${site.username.trim()}:${site.appPassword.replace(" ", "")}"
        return "Basic " + android.util.Base64.encodeToString(raw.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
    }

    private fun friendly(code: Int, body: String): String {
        val msg = try { JSONObject(body).optString("message").takeIf { it.isNotBlank() } } catch (_: Exception) { null }
        val baseMsg = when (code) {
            401, 403 -> "WordPress rejected the login. Check username + Application Password (not your normal password), and that the user can publish posts."
            404 -> "WordPress REST API not found at this URL. Check the site address."
            400 -> "WordPress rejected the request (400)."
            in 500..599 -> "Your WordPress site returned a server error ($code)."
            else -> "WordPress returned error $code."
        }
        return if (msg != null && code !in listOf(401, 403)) "$baseMsg\n$msg" else baseMsg
    }

    private fun request(site: WpSite, path: String, method: String, jsonBody: String?): Pair<Int, String> {
        fun doReq(url: String): Pair<Int, String> {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = 30_000; conn.readTimeout = 30_000
                conn.setRequestProperty("Authorization", auth(site))
                conn.setRequestProperty("Accept", "application/json")
                if (jsonBody != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                return code to (stream?.bufferedReader()?.use(BufferedReader::readText) ?: "")
            } finally { conn.disconnect() }
        }
        val first = doReq("${base(site)}/wp-json/wp/v2/$path")
        // Some hosts block /wp-json/ pretty permalinks; fall back to rest_route.
        return if (first.first == 404) doReq("${base(site)}/?rest_route=/wp/v2/$path") else first
    }

    private suspend fun <T> call(block: () -> Ai.Result<T>): Ai.Result<T> =
        withContext(Dispatchers.IO) {
            try { block() }
            catch (e: UnknownHostException) { Ai.Result.Err("No internet connection, or the site address is wrong.") }
            catch (e: SocketTimeoutException) { Ai.Result.Err("Connection to your WordPress site timed out.") }
            catch (e: Exception) { Ai.Result.Err("Could not reach your WordPress site: ${e.message ?: "unknown error"}") }
        }

    /** GET users/me — returns the connected user's display name. */
    suspend fun testConnection(site: WpSite): Ai.Result<String> = call {
        if (site.url.isBlank() || site.username.isBlank() || site.appPassword.isBlank())
            return@call Ai.Result.Err("Fill site URL, username and Application Password first.")
        val (code, body) = request(site, "users/me", "GET", null)
        if (code !in 200..299) return@call Ai.Result.Err(friendly(code, body))
        val o = JSONObject(body)
        val name = o.optString("name").ifBlank { o.optString("slug") }.ifBlank { site.username }
        Ai.Result.Ok(name)
    }

    suspend fun publish(site: WpSite, title: String, contentHtml: String, status: String): Ai.Result<WpPublishResult> = call {
        val payload = JSONObject().apply {
            put("title", title); put("content", contentHtml); put("status", status)
        }.toString()
        val (code, body) = request(site, "posts", "POST", payload)
        if (code !in 200..299) return@call Ai.Result.Err(friendly(code, body))
        val o = JSONObject(body)
        Ai.Result.Ok(WpPublishResult(o.optLong("id"), o.optString("link"), o.optString("status", status)))
    }
}

/** Minimal markdown → HTML for WordPress post content. */
fun markdownToHtml(md: String): String {
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    fun inline(s: String): String = esc(s)
        .replace(Regex("\\*\\*(.+?)\\*\\*"), "<strong>$1</strong>")
        .replace(Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)"), "<em>$1</em>")
        .replace(Regex("\\[(.+?)\\]\\((https?://[^)]+)\\)"), "<a href=\"$2\">$1</a>")
    val out = StringBuilder()
    var inList = false
    for (raw in md.lines()) {
        val line = raw.trim()
        val isItem = line.startsWith("- ") || line.startsWith("* ") || Regex("^\\d+[.)] ").containsMatchIn(line)
        if (!isItem && inList) { out.append("</ul>\n"); inList = false }
        when {
            line.isBlank() -> {}
            line.startsWith("### ") -> out.append("<h3>").append(inline(line.drop(4))).append("</h3>\n")
            line.startsWith("## ") -> out.append("<h2>").append(inline(line.drop(3))).append("</h2>\n")
            line.startsWith("# ") -> out.append("<h2>").append(inline(line.drop(2))).append("</h2>\n")
            isItem -> {
                if (!inList) { out.append("<ul>\n"); inList = true }
                out.append("<li>").append(inline(line.replace(Regex("^(-|\\*|\\d+[.)])\\s+"), ""))).append("</li>\n")
            }
            else -> out.append("<p>").append(inline(line)).append("</p>\n")
        }
    }
    if (inList) out.append("</ul>\n")
    return out.toString().trim()
}
