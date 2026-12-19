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

    // ---- v0.8 AI Cost Tracker: usage capture where APIs report it ----
    data class Usage(val provider: String, val model: String,
                     val inputTokens: Long, val outputTokens: Long,
                     val images: Int = 0, val feature: String = "AI")
    /** Set by the app; called on IO thread after a successful generation. */
    @Volatile var onUsage: ((Usage) -> Unit)? = null
    private fun report(u: Usage) { try { onUsage?.invoke(u) } catch (_: Exception) {} }

    /** Parse token usage from a provider response body. Null if not reported. */
    internal fun parseUsage(provider: String, body: String): Pair<Long, Long>? = try {
        val o = JSONObject(body)
        if (provider == "Google Gemini") {
            val m = o.optJSONObject("usageMetadata")
            if (m == null) null else m.optLong("promptTokenCount") to m.optLong("candidatesTokenCount")
        } else {
            val u = o.optJSONObject("usage")
            if (u == null) null else u.optLong("prompt_tokens") to u.optLong("completion_tokens")
        }
    } catch (_: Exception) { null }

    /** OpenAI image size for an aspect ratio label. */
    internal fun openAiImageSize(aspect: String): String = when (aspect) {
        "16:9", "3:2" -> "1536x1024"
        "9:16", "2:3" -> "1024x1536"
        else -> "1024x1024"
    }

    /**
     * OpenAI-compatible text providers (verified official endpoints, Dec 2026):
     * OpenAI api.openai.com/v1; Groq api.groq.com/openai/v1 (console.groq.com/docs/openai);
     * OpenRouter openrouter.ai/api/v1 (models list is public, chat needs Bearer key);
     * OpenCode Zen opencode.ai/zen/v1 unified chat/completions (beta; some models are
     * native Anthropic/Gemini/Responses-only, unified endpoint covers chat models).
     * All: GET {base}/models + POST {base}/chat/completions, Authorization: Bearer.
     */
    val OPENAI_COMPATIBLE: Map<String, String> = mapOf(
        "OpenAI" to "https://api.openai.com/v1",
        "Groq" to "https://api.groq.com/openai/v1",
        "OpenRouter" to "https://openrouter.ai/api/v1",
        "OpenCode" to "https://opencode.ai/zen/v1",
        // TokenRouter: several services share the name; default is
        // tokenrouter.com docs (api.tokenrouter.com/v1). Base URL is
        // editable in Workspace (e.g. https://api.tokenrouter.io/v1).
        "TokenRouter" to "https://api.tokenrouter.com/v1"
    )
    val TEXT_PROVIDERS = listOf("Google Gemini", "OpenAI", "Groq", "OpenRouter", "OpenCode", "TokenRouter")

    /** User-edited base URLs (TokenRouter), set by the app. */
    @Volatile var baseUrlOverrides: Map<String, String> = emptyMap()

    internal fun baseUrl(provider: String): String {
        val override = baseUrlOverrides[provider]?.trim()?.trimEnd('/')
            ?.takeIf { it.isNotBlank() } ?: return OPENAI_COMPATIBLE.getValue(provider)
        // A user-typed http:// base URL would send the Bearer key in clear
        // text (and cleartext is blocked app-wide anyway) — upgrade it.
        return when {
            override.startsWith("http://", ignoreCase = true) ->
                "https://" + override.substring(7)
            override.contains("://") -> override
            else -> "https://$override"
        }
    }

    /** Auth headers per provider. OpenRouter also gets attribution headers. */
    internal fun compatHeaders(provider: String, apiKey: String): Map<String, String> {
        val h = mutableMapOf("Authorization" to "Bearer ${apiKey.trim()}")
        if (provider == "OpenRouter") {
            h["HTTP-Referer"] = "https://github.com/arybishal/DigiRoom"
            h["X-Title"] = "DigiRoom"
        }
        return h
    }

    /** Key-validation URL, or null when GET /models itself requires auth.
     *  OpenRouter /models is PUBLIC, so the key must be checked via
     *  GET /auth/key — otherwise any key "tests" successfully. */
    internal fun keyValidationUrl(provider: String): String? =
        if (provider == "OpenRouter") "${baseUrl(provider)}/auth/key" else null

    /** Latest-15 curation for OpenAI-compatible model lists. */
    internal fun curateCompatModels(provider: String, ids: List<String>,
                                    created: Map<String, Long> = emptyMap()): List<String> {
        val junk = listOf("whisper", "tts", "embedding", "moderation", "guard",
            "transcribe", "audio", "realtime", "image", "video", "speech")
        val clean = ids.filter { it.isNotBlank() && junk.none { j -> it.lowercase().contains(j) } }
            .distinct()
        return when (provider) {
            "OpenAI" -> curateOpenAiModels(clean.filter { id ->
                id.startsWith("gpt-") || id.startsWith("chatgpt-") ||
                    Regex("^o[0-9]").containsMatchIn(id) }.ifEmpty { clean })
            // OpenRouter catalog is huge: newest by created timestamp first.
            "OpenRouter" -> clean.sortedByDescending { created[it] ?: 0L }.take(15)
            // Groq/OpenCode return a curated list; keep API order.
            else -> clean.take(15)
        }
    }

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
            // Cap the body: a broken/hostile endpoint must not OOM the app.
            // 32 MB still fits base64 image responses comfortably.
            val body = stream?.use { input ->
                val buf = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(chunk)
                    if (n < 0) break
                    buf.write(chunk, 0, n)
                    if (buf.size() > 32 * 1024 * 1024)
                        throw java.io.IOException("Response too large (over 32 MB).")
                }
                buf.toString(Charsets.UTF_8.name())
            } ?: ""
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
        return if (detail != null) "$base\nAPI error $code: $detail" else "$base (HTTP $code)"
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
                    Result.Ok(curateGeminiModels(names.filter { it.isNotBlank() }))
                }
                in OPENAI_COMPATIBLE -> {
                    val base = baseUrl(provider)
                    // OpenRouter /models is public: validate the key first.
                    keyValidationUrl(provider)?.let { validateUrl ->
                        val v = http(validateUrl, headers = compatHeaders(provider, apiKey))
                        if (v.code !in 200..299)
                            return@call Result.Err(friendlyError(provider, v.code, v.body) +
                                "\nEndpoint is built in (openrouter.ai/api/v1) — only the key " +
                                "(sk-or-v1-…) is needed. Check it at openrouter.ai/keys.")
                    }
                    val r = http("$base/models", headers = compatHeaders(provider, apiKey))
                    if (r.code !in 200..299) return@call Result.Err(friendlyError(provider, r.code, r.body))
                    val data = JSONObject(r.body).optJSONArray("data") ?: JSONArray()
                    val ids = mutableListOf<String>(); val created = mutableMapOf<String, Long>()
                    for (i in 0 until data.length()) {
                        val m = data.getJSONObject(i); val id = m.optString("id")
                        if (id.isNotBlank()) { ids.add(id); created[id] = m.optLong("created") }
                    }
                    val curated = curateCompatModels(provider, ids, created)
                    if (curated.isEmpty()) Result.Err("$provider returned no chat models for this key.")
                    else Result.Ok(curated)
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
                    Result.Ok(names.filter { it.length > 1 }.take(15)) // API order, latest first
                }
                else -> Result.Err("Model listing is not available for $provider yet. " +
                    "Your key is checked when you generate.")
            }
        }
    }

    // ---------- Latest-model curation (max 15, newest first) ----------

    /** Gemini: version descending (3 > 2.5 > 2.0), stable before preview/exp. */
    internal fun curateGeminiModels(names: List<String>): List<String> {
        fun version(name: String): Pair<Int, Int> {
            val m = Regex("""gemini-(\d+)(?:\.(\d+))?""").find(name) ?: return 0 to 0
            return (m.groupValues[1].toIntOrNull() ?: 0) to (m.groupValues[2].toIntOrNull() ?: 0)
        }
        fun unstable(name: String) =
            if (listOf("preview", "exp", "experimental").any { name.contains(it) }) 1 else 0
        fun tier(name: String) = when {
            name.contains("flash-lite") -> 2
            name.contains("flash") -> 1
            name.contains("pro") -> 0
            else -> 3
        }
        return names.distinct().sortedWith(
            compareByDescending<String> { version(it).first }
                .thenByDescending { version(it).second }
                .thenBy { unstable(it) }
                .thenBy { tier(it) }
                .thenBy { it.length }
        ).take(15)
    }

    /** OpenAI: gpt-5 > 4.1 > 4o > 4; o-series near the top; aliases before dated snapshots. */
    internal fun curateOpenAiModels(ids: List<String>): List<String> {
        fun version(id: String): Double {
            Regex("""^o(\d+)""").find(id)?.let {
                return 4.5 + (it.groupValues[1].toIntOrNull() ?: 0) * 0.1
            }
            val m = Regex("""gpt-(\d+)(?:\.(\d+))?(o)?""").find(id) ?: return 0.0
            val major = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val minor = (m.groupValues[2].toDoubleOrNull() ?: 0.0) / 10.0
            val oBonus = if (m.groupValues[3] == "o") 0.05 else 0.0
            return major + minor + oBonus
        }
        fun dated(id: String) = if (Regex("""-20\d\d""").containsMatchIn(id)) 1 else 0
        fun tier(id: String) = when {
            id.contains("nano") -> 2
            id.contains("mini") -> 1
            else -> 0
        }
        return ids.distinct().sortedWith(
            compareByDescending<String> { version(it) }
                .thenBy { dated(it) }
                .thenBy { tier(it) }
                .thenBy { it.length }
        ).take(15)
    }

    // ---------- Text generation ----------

    suspend fun generateText(
        provider: String, apiKey: String, model: String, prompt: String,
        feature: String = "AI text"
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
                    else {
                        parseUsage(provider, r.body)?.let { (i, o) ->
                            report(Usage(provider, model.trim(), i, o, feature = feature)) }
                        Result.Ok(text.trim())
                    }
                }
                in OPENAI_COMPATIBLE -> {
                    val base = baseUrl(provider)
                    val body = JSONObject().apply {
                        put("model", model.trim())
                        put("messages", JSONArray()
                            .put(JSONObject().put("role", "system")
                                .put("content", "You are a helpful social media assistant. Follow the output format exactly."))
                            .put(JSONObject().put("role", "user").put("content", prompt)))
                        put("temperature", 0.8)
                    }.toString()
                    val r = http("$base/chat/completions", method = "POST",
                        headers = compatHeaders(provider, apiKey),
                        jsonBody = body)
                    if (r.code !in 200..299) return@call Result.Err(friendlyError(provider, r.code, r.body))
                    val msg = JSONObject(r.body).optJSONArray("choices")
                        ?.optJSONObject(0)?.optJSONObject("message")
                    var text = msg?.optString("content") ?: ""
                    if (text.isBlank()) text = msg?.optString("reasoning_content") ?: ""
                    if (text.isBlank()) Result.Err("$provider returned an empty response. Try Regenerate.")
                    else {
                        parseUsage(provider, r.body)?.let { (i, o) ->
                            report(Usage(provider, model.trim(), i, o, feature = feature)) }
                        Result.Ok(text.trim())
                    }
                }
                else -> Result.Err("Text generation is available with Gemini, OpenAI, Groq, " +
                    "OpenRouter, OpenCode or TokenRouter. Choose one as your default text provider in Workspace.")
            }
        }
    }

    // ---------- Vision (Image to Prompt) ----------

    /** Honest hint when a provider/model rejects image input. Pure/tested. */
    internal fun visionErrorHint(provider: String, model: String, detail: String): String {
        val d = detail.lowercase()
        val noVision = listOf("image", "vision", "multimodal", "modalit",
            "does not support", "not support", "unsupported").any { d.contains(it) }
        return if (noVision)
            "The selected $provider model ($model) does not seem to support " +
                "images. Pick a vision-capable model in Workspace (e.g. a Gemini " +
                "Flash/Pro or GPT-4o-class model) and try again."
        else detail
    }

    /**
     * Vision call with the default provider: Gemini inlineData parts,
     * OpenAI-compatible image_url data URI. Text-only models return an
     * honest "no vision" error — never a made-up description.
     */
    suspend fun describeImage(
        provider: String, apiKey: String, model: String, prompt: String,
        base64Image: String, mimeType: String
    ): Result<String> {
        if (apiKey.isBlank()) return Result.Err("Add your $provider API key in Workspace first.")
        if (model.isBlank()) return Result.Err("Select a $provider model in Workspace (Load models) first.")
        return call(provider) {
            when (provider) {
                "Google Gemini" -> {
                    val body = JSONObject().apply {
                        put("contents", JSONArray().put(JSONObject().apply {
                            put("parts", JSONArray()
                                .put(JSONObject().put("text", prompt))
                                .put(JSONObject().put("inlineData", JSONObject()
                                    .put("mimeType", mimeType)
                                    .put("data", base64Image))))
                        }))
                        put("generationConfig", JSONObject().put("temperature", 0.7))
                    }.toString()
                    val r = http(
                        "https://generativelanguage.googleapis.com/v1beta/models/${model.trim()}:generateContent",
                        method = "POST",
                        headers = mapOf("x-goog-api-key" to apiKey.trim()),
                        jsonBody = body)
                    if (r.code !in 200..299) return@call Result.Err(
                        visionErrorHint(provider, model.trim(),
                            friendlyError(provider, r.code, r.body)))
                    val parts = JSONObject(r.body).optJSONArray("candidates")
                        ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                    val text = if (parts == null) "" else
                        (0 until parts.length()).joinToString("") {
                            parts.optJSONObject(it)?.optString("text") ?: "" }
                    if (text.isBlank()) Result.Err("Gemini returned an empty response. Try again.")
                    else {
                        parseUsage(provider, r.body)?.let { (i, o) ->
                            report(Usage(provider, model.trim(), i, o,
                                feature = "Image to Prompt")) }
                        Result.Ok(text.trim())
                    }
                }
                in OPENAI_COMPATIBLE -> {
                    val base = baseUrl(provider)
                    val body = JSONObject().apply {
                        put("model", model.trim())
                        put("messages", JSONArray().put(JSONObject()
                            .put("role", "user")
                            .put("content", JSONArray()
                                .put(JSONObject().put("type", "text")
                                    .put("text", prompt))
                                .put(JSONObject().put("type", "image_url")
                                    .put("image_url", JSONObject().put("url",
                                        "data:$mimeType;base64,$base64Image"))))))
                        put("temperature", 0.7)
                    }.toString()
                    val r = http("$base/chat/completions", method = "POST",
                        headers = compatHeaders(provider, apiKey), jsonBody = body)
                    if (r.code !in 200..299) return@call Result.Err(
                        visionErrorHint(provider, model.trim(),
                            friendlyError(provider, r.code, r.body)))
                    val msg = JSONObject(r.body).optJSONArray("choices")
                        ?.optJSONObject(0)?.optJSONObject("message")
                    var text = msg?.optString("content") ?: ""
                    if (text.isBlank()) text = msg?.optString("reasoning_content") ?: ""
                    if (text.isBlank()) Result.Err("$provider returned an empty response. Try again.")
                    else {
                        parseUsage(provider, r.body)?.let { (i, o) ->
                            report(Usage(provider, model.trim(), i, o,
                                feature = "Image to Prompt")) }
                        Result.Ok(text.trim())
                    }
                }
                else -> Result.Err("Image to Prompt needs a vision-capable provider " +
                    "(Gemini, OpenAI, Groq, OpenRouter, OpenCode or TokenRouter). " +
                    "Choose one as your default provider in Workspace.")
            }
        }
    }

    // ---------- Image generation ----------

    data class GeneratedImage(val bytes: ByteArray, val mimeType: String)

    /**
     * Generate one image with whichever provider key is available, preferring
     * [preferredProvider]. Gemini: gemini-2.5-flash-image via generateContent
     * (inlineData). OpenAI: gpt-image-1 (b64_json). No fake images — errors
     * are returned honestly (key/plan/model availability depends on the user).
     */
    suspend fun generateImage(
        prompt: String, apiKeys: Map<String, String>, preferredProvider: String,
        aspect: String = "1:1",
        referenceImages: List<Pair<String, String>> = emptyList()
    ): Result<GeneratedImage> {
        // Reference images (base64 to mimeType) are only sent to Gemini
        // (inlineData parts); the OpenAI generations endpoint used here is
        // text-only, so prefer Gemini whenever references are supplied.
        val order = (if (referenceImages.isNotEmpty())
            listOf("Google Gemini", preferredProvider, "OpenAI")
            else listOf(preferredProvider, "Google Gemini", "OpenAI")).distinct()
            .filter { !apiKeys[it].isNullOrBlank() }
        if (order.isEmpty()) return Result.Err(
            "No image-capable API key saved. Add a Google Gemini or OpenAI key in Workspace → AI providers.")
        var lastError = "Image generation failed."
        for (provider in order) {
            val r = when (provider) {
                "Google Gemini" -> geminiImage("$prompt\nAspect ratio: $aspect.", apiKeys[provider]!!.trim(), referenceImages)
                "OpenAI" -> openAiImage(prompt, apiKeys[provider]!!.trim(), aspect)
                else -> Result.Err("Image generation is not available with $provider.")
            }
            if (r is Result.Ok) {
                report(Usage(provider,
                    if (provider == "OpenAI") "gpt-image-1" else "gemini-2.5-flash-image",
                    0, 0, images = 1, feature = "AI image"))
                return r
            }
            lastError = (r as Result.Err).message
        }
        return Result.Err(lastError)
    }

    private suspend fun geminiImage(
        prompt: String, apiKey: String,
        referenceImages: List<Pair<String, String>> = emptyList()
    ): Result<GeneratedImage> =
        call("Google Gemini") {
            val requestParts = JSONArray().put(JSONObject().put("text", prompt))
            referenceImages.forEach { (base64, mimeType) ->
                requestParts.put(JSONObject().put("inlineData", JSONObject()
                    .put("mimeType", mimeType).put("data", base64)))
            }
            val body = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", requestParts)
                }))
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray().put("TEXT").put("IMAGE"))
                })
            }.toString()
            val r = http(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent",
                method = "POST",
                headers = mapOf("x-goog-api-key" to apiKey),
                jsonBody = body
            )
            if (r.code !in 200..299) return@call Result.Err(friendlyError("Google Gemini", r.code, r.body))
            val parts = JSONObject(r.body).optJSONArray("candidates")
                ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            var found: GeneratedImage? = null
            if (parts != null) for (i in 0 until parts.length()) {
                val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                val data = inline.optString("data")
                if (data.isNotBlank()) {
                    found = GeneratedImage(
                        android.util.Base64.decode(data, android.util.Base64.DEFAULT),
                        inline.optString("mimeType", "image/png"))
                    break
                }
            }
            found?.let { Result.Ok(it) }
                ?: Result.Err("Gemini returned no image. Your key/plan may not include image generation.")
        }

    private suspend fun openAiImage(prompt: String, apiKey: String, aspect: String = "1:1"): Result<GeneratedImage> =
        call("OpenAI") {
            val body = JSONObject().apply {
                put("model", "gpt-image-1")
                put("prompt", prompt)
                put("size", openAiImageSize(aspect))
                put("n", 1)
            }.toString()
            val r = http(
                "https://api.openai.com/v1/images/generations",
                method = "POST",
                headers = mapOf("Authorization" to "Bearer $apiKey"),
                jsonBody = body
            )
            if (r.code !in 200..299) return@call Result.Err(friendlyError("OpenAI", r.code, r.body))
            val b64 = JSONObject(r.body).optJSONArray("data")?.optJSONObject(0)?.optString("b64_json") ?: ""
            if (b64.isBlank()) Result.Err("OpenAI returned no image. Your key/plan may not include image generation.")
            else Result.Ok(GeneratedImage(
                android.util.Base64.decode(b64, android.util.Base64.DEFAULT), "image/png"))
        }


    fun captionPrompt(topic: String, platform: String, tone: String, includeHashtags: Boolean): String = """
        Write 6 social media caption variations for this post.
        Topic/product: $topic
        Platform: $platform
        Tone: $tone
        Rules:
        - Match the platform: Instagram/Facebook = warm + emojis + call to action;
          TikTok/YouTube = short hook first line; LinkedIn = professional, minimal emoji;
          X/Threads = short and punchy; General = balanced.
        - Each caption must feel different (question, story, benefit, curiosity, direct offer, relatable).
        - ${if (includeHashtags) "End each caption with 3-5 relevant hashtags." else "Do NOT add hashtags."}
        - Never invent prices, discounts or fake claims.
        Format exactly as a numbered list:
        1. caption
        2. caption
        (and so on to 6). No introduction or explanation.
    """.trimIndent()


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
/** Parse a numbered caption list robustly; falls back to blank-line blocks. */
fun parseCaptionVariations(text: String): List<String> {
    val numbered = mutableListOf<String>()
    var current: StringBuilder? = null
    for (line in text.lines()) {
        val m = Regex("^\\s*(\\d+)[.)]\\s+(.*)$").find(line)
        if (m != null) {
            current?.let { numbered.add(it.toString().trim()) }
            current = StringBuilder(m.groupValues[2])
        } else if (current != null && line.isNotBlank()) {
            current.append("\n").append(line.trim())
        }
    }
    current?.let { numbered.add(it.toString().trim()) }
    val clean = numbered.filter { it.isNotBlank() }
    if (clean.isNotEmpty()) return clean.take(6)
    return text.split(Regex("\n\\s*\n")).map { it.trim() }
        .filter { it.isNotBlank() }.take(6)
}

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
        // Application Password goes in a Basic-auth header: never over
        // cleartext. An http:// site URL is upgraded to https:// (cleartext
        // traffic is disabled app-wide, so http could never work anyway).
        if (u.startsWith("http://", ignoreCase = true)) u = "https://" + u.substring(7)
        else if (!u.startsWith("https://", ignoreCase = true)) u = "https://$u"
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

    data class WpMedia(val id: Long, val sourceUrl: String)

    /** Upload one image file to the WP media library. */
    suspend fun uploadMedia(site: WpSite, bytes: ByteArray, fileName: String, mimeType: String): Ai.Result<WpMedia> = call {
        fun doReq(url: String): Pair<Int, String> {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 30_000; conn.readTimeout = 60_000
                conn.doOutput = true
                conn.setRequestProperty("Authorization", auth(site))
                conn.setRequestProperty("Content-Type", mimeType)
                conn.setRequestProperty("Content-Disposition", "attachment; filename=\"$fileName\"")
                conn.outputStream.use { it.write(bytes) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                return code to (stream?.bufferedReader()?.use(BufferedReader::readText) ?: "")
            } finally { conn.disconnect() }
        }
        var (code, body) = doReq("${base(site)}/wp-json/wp/v2/media")
        if (code == 404) { val r = doReq("${base(site)}/?rest_route=/wp/v2/media"); code = r.first; body = r.second }
        if (code !in 200..299) return@call Ai.Result.Err(friendly(code, body))
        val o = JSONObject(body)
        Ai.Result.Ok(WpMedia(o.optLong("id"), o.optString("source_url")))
    }

    suspend fun publish(site: WpSite, title: String, contentHtml: String, status: String,
                        featuredMediaId: Long = 0): Ai.Result<WpPublishResult> = call {
        val payload = JSONObject().apply {
            put("title", title); put("content", contentHtml); put("status", status)
            if (featuredMediaId > 0) put("featured_media", featuredMediaId)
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
        .replace(Regex("!\\[(.*?)\\]\\(([^)]+)\\)"), "<img src=\"$2\" alt=\"$1\" />")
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
