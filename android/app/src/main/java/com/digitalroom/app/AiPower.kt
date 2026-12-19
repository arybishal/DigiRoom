package com.digitalroom.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.*
import coil.compose.AsyncImage
import kotlinx.coroutines.*
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit

// =====================================================================
// v0.8.0 "AI power" — Model Arena, Image Studio Pro (+Thumbnail/Product
// modes), Voice to Content, AI Cost Tracker, Automation Recipes.
// Final batch of the 30-feature plan. BYOK, honest states, no fake data.
// =====================================================================

// ---------- AI Cost Tracker (pure logic, unit-tested) ----------
/** Rough default USD price per 1M tokens (input to output). Editable in
 *  Workspace; always labelled an estimate — provider bills are the truth. */
val DEFAULT_PRICES: Map<String, Pair<Double, Double>> = mapOf(
    "Google Gemini" to (0.30 to 2.50),
    "OpenAI" to (2.50 to 10.00),
    "Groq" to (0.59 to 0.79),
    "OpenRouter" to (1.00 to 3.00),
    "OpenCode" to (1.00 to 3.00),
    "TokenRouter" to (1.00 to 3.00)
)
const val IMAGE_PRICE_USD = 0.04 // rough per generated image, estimate only

fun priceKey(provider: String, model: String) = "$provider|$model"

fun parsePrice(raw: String?): Pair<Double, Double>? {
    val parts = raw?.split(",") ?: return null
    if (parts.size != 2) return null
    val a = parts[0].trim().toDoubleOrNull() ?: return null
    val b = parts[1].trim().toDoubleOrNull() ?: return null
    if (a < 0 || b < 0) return null
    return a to b
}

fun priceFor(d: AppData, provider: String, model: String): Pair<Double, Double> =
    parsePrice(d.aiPrices[priceKey(provider, model)])
        ?: DEFAULT_PRICES[provider] ?: (1.0 to 3.0)

fun estimateCost(e: UsageEntry, price: Pair<Double, Double>): Double =
    e.inputTokens / 1_000_000.0 * price.first +
        e.outputTokens / 1_000_000.0 * price.second +
        e.images * IMAGE_PRICE_USD

fun totalCost(d: AppData): Double =
    d.usageLog.sumOf { estimateCost(it, priceFor(d, it.provider, it.model)) }

fun formatUsd(v: Double): String = when {
    v <= 0.0 -> "$0.00"
    v < 0.01 -> "<$0.01"
    else -> "$" + String.format(java.util.Locale.US, "%.2f", v)
}

fun addUsage(list: List<UsageEntry>, e: UsageEntry): List<UsageEntry> =
    (listOf(e) + list).take(500)

/** Workspace card: totals, per provider/model rows, editable prices. */
@Composable
fun AiUsageSection(d: AppData, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit) {
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
    SectionLabel("AI usage & cost (estimate)")
    CardBox(Modifier.fillMaxWidth()) {
        if (d.usageLog.isEmpty()) {
            Text("No AI usage recorded yet. Generate something with any AI tool and " +
                "token usage reported by the provider will appear here.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        } else {
            val totalIn = d.usageLog.sumOf { it.inputTokens }
            val totalOut = d.usageLog.sumOf { it.outputTokens }
            val totalImg = d.usageLog.sumOf { it.images }
            Text("Estimated total: ${formatUsd(totalCost(d))}",
                fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Ink)
            Text("${d.usageLog.size} calls · $totalIn input + $totalOut output tokens" +
                if (totalImg > 0) " · $totalImg images" else "",
                color = Muted, fontSize = 13.sp)
            Text("Estimate from the price table below — your provider bill is the truth. " +
                "Only usage the API reports is counted.",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            val groups = d.usageLog.groupBy { it.provider to it.model }
                .entries.sortedByDescending { (_, v) -> v.size }
            groups.forEach { (key, entries) ->
                val (provider, model) = key
                val cost = entries.sumOf { estimateCost(it, priceFor(d, provider, model)) }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("$provider · $model", fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp, color = Ink)
                        Text("${entries.size} calls · ${entries.sumOf { it.inputTokens + it.outputTokens }} tokens · ${formatUsd(cost)}",
                            color = Muted, fontSize = 12.sp)
                    }
                    TextButton(onClick = { editing = key }) {
                        Text("Edit price", color = Accent, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PillButton("Clear usage log", Modifier.fillMaxWidth(), dark = false) {
                update { it.copy(usageLog = emptyList()) }; toast("Usage log cleared")
            }
        }
    }
    editing?.let { (provider, model) ->
        val current = priceFor(d, provider, model)
        var inPrice by remember(provider, model) { mutableStateOf(current.first.toString()) }
        var outPrice by remember(provider, model) { mutableStateOf(current.second.toString()) }
        AlertDialog(onDismissRequest = { editing = null }, containerColor = Card,
            title = { Text("Price for $provider · $model", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text("USD per 1 million tokens. Check your provider's pricing page.",
                        color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Field(inPrice, { inPrice = it }, "Input $ / 1M tokens")
                    Spacer(Modifier.height(10.dp))
                    Field(outPrice, { outPrice = it }, "Output $ / 1M tokens")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = parsePrice("$inPrice,$outPrice")
                    if (parsed == null) { toast("Enter valid prices like 0.30 and 2.50") }
                    else {
                        update { it.copy(aiPrices = it.aiPrices +
                            (priceKey(provider, model) to "${parsed.first},${parsed.second}")) }
                        editing = null; toast("Price saved")
                    }
                }) { Text("Save", color = Accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("Cancel", color = Muted) }
            })
    }
}

// ---------- Model Arena ----------
data class ArenaResult(val provider: String, val model: String,
                       val text: String, val error: String, val millis: Long)

@Composable
fun ModelArenaScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                     back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val ready = Ai.TEXT_PROVIDERS.filter {
        !d.apiKeys[it].isNullOrBlank() && !d.selectedModels[it].isNullOrBlank() }
    var prompt by remember { mutableStateOf("") }
    var providerA by remember { mutableStateOf(ready.getOrNull(0) ?: d.defaultTextProvider) }
    var providerB by remember { mutableStateOf(ready.getOrNull(1) ?: ready.getOrNull(0) ?: "") }
    var busy by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<ArenaResult>>(emptyList()) }
    var winner by remember { mutableStateOf<String?>(null) }

    fun runOne(provider: String): Deferred<ArenaResult> = scope.async {
        val model = d.selectedModels[provider] ?: ""
        val start = System.currentTimeMillis()
        when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "", model,
                prompt.trim() + brandVoiceContext(d), feature = "Model Arena")) {
            is Ai.Result.Ok -> ArenaResult(provider, model, r.value, "",
                System.currentTimeMillis() - start)
            is Ai.Result.Err -> ArenaResult(provider, model, "", r.message,
                System.currentTimeMillis() - start)
        }
    }

    Screen("Model Arena", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("arena")) {
            item {
                Text("Same prompt, two models side by side. Pick the winner — copying saves it.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                if (ready.size < 2) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Connect at least 2 AI providers", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Arena needs two providers with a saved key + selected model " +
                            "(Gemini, OpenAI, Groq, OpenRouter, OpenCode, TokenRouter). " +
                            "Connected now: ${if (ready.isEmpty()) "none" else ready.joinToString()}.",
                            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton("Go to Workspace", Modifier.fillMaxWidth()) { goWorkspace() }
                    }
                } else {
                    Field(prompt, { prompt = it }, "Prompt for both models",
                        singleLine = false, minLines = 3)
                    SectionLabel("Model A")
                    ChipRow(ready, providerA) { providerA = it }
                    SectionLabel("Model B")
                    ChipRow(ready, providerB) { providerB = it }
                    Spacer(Modifier.height(14.dp))
                    PillButton(if (busy) "Running both…" else "Run arena",
                        Modifier.fillMaxWidth()) {
                        if (busy) return@PillButton
                        if (prompt.isBlank()) { toast("Write a prompt first"); return@PillButton }
                        if (providerA == providerB &&
                            d.selectedModels[providerA] == d.selectedModels[providerB]) {
                            toast("Pick two different providers/models"); return@PillButton
                        }
                        busy = true; winner = null; results = emptyList()
                        scope.launch {
                            val a = runOne(providerA); val b = runOne(providerB)
                            results = listOf(a.await(), b.await()); busy = false
                        }
                    }
                    if (busy) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = Accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Asking $providerA and $providerB…", color = Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
            items(results.size, key = { it }, contentType = { "ai-result" }) { i ->
                val r = results[i]
                Spacer(Modifier.height(14.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(AccentSoft),
                            Alignment.Center) {
                            Text(if (i == 0) "A" else "B", fontWeight = FontWeight.Bold, color = Accent)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${r.provider} · ${r.model}", fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp, color = Ink)
                            Text(String.format(java.util.Locale.US, "%.1f s", r.millis / 1000.0),
                                color = Muted, fontSize = 12.sp)
                        }
                        if (winner == r.provider + r.model)
                            Icon(Icons.Filled.EmojiEvents, "Winner", tint = Accent)
                    }
                    Spacer(Modifier.height(10.dp))
                    if (r.error.isNotBlank()) Text(r.error, color = Color(0xFFDC2626),
                        fontSize = 13.sp, lineHeight = 18.sp)
                    else {
                        Text(r.text, fontSize = 14.sp, lineHeight = 20.sp, color = Ink)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("Copy", Modifier.weight(1f)) {
                                clipboard.setText(AnnotatedString(r.text))
                                update { data -> data.copy(savedSnippets = addSnippet(
                                    data.savedSnippets, Snippet(newId(), "arena",
                                        "Arena · ${r.provider}", r.text, data.activeBrandId,
                                        System.currentTimeMillis()))) }
                                toast("Copied & saved")
                            }
                            PillButton("Winner", Modifier.weight(1f), dark = false) {
                                winner = r.provider + r.model
                                toast("${r.provider} wins this round")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Image Studio Pro (Generate / Thumbnail / Product modes) ----------
val IMAGE_STYLES = listOf("Photorealistic", "Product shot", "Poster", "Minimal flat",
    "3D render", "Anime", "Watercolor", "Neon")
val IMAGE_ASPECTS = listOf("1:1", "16:9", "9:16", "3:2", "2:3")

fun styledImagePrompt(prompt: String, style: String, aspect: String): String =
    "$prompt. Style: $style. Aspect ratio $aspect. High quality, no watermark, no gibberish text."

fun thumbnailPrompt(topic: String, titleText: String, style: String): String =
    "YouTube thumbnail, 16:9, bold and eye-catching. Topic: $topic. " +
        "Big readable title text on the image: \"$titleText\" (3-5 words, huge bold letters). " +
        "Style: $style. Strong contrast, one clear focal subject, no small text, no watermark."

private fun saveGeneratedImage(context: Context, bytes: ByteArray, label: String): String? = try {
    val dir = File(context.filesDir, "generated").apply { mkdirs() }
    val file = File(dir, "img-${System.currentTimeMillis()}-${newId()}.png")
    file.writeBytes(bytes)
    Uri.fromFile(file).toString()
} catch (_: Exception) { null }

private fun saveBitmapAsset(context: Context, bitmap: Bitmap, label: String): String? = try {
    val dir = File(context.filesDir, "generated").apply { mkdirs() }
    val file = File(dir, "img-${System.currentTimeMillis()}-${newId()}.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    Uri.fromFile(file).toString()
} catch (_: Exception) { null }

private fun shareImageUri(context: Context, uriString: String) {
    val uri = Uri.parse(uriString)
    val shareUri = if (uri.scheme == "file") FileProvider.getUriForFile(
        context, "${context.packageName}.fileprovider", File(uri.path!!)) else uri
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"; putExtra(Intent.EXTRA_STREAM, shareUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share image"))
}

@Composable
private fun GeneratedImageCard(uri: String, label: String, d: AppData,
                               update: ((AppData) -> AppData) -> Unit,
                               go: (Sub) -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        AsyncImage(uri, label, Modifier.fillMaxWidth().height(240.dp)
            .clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Saved to Assets \u2713", Modifier.weight(1f)) {
                // Auto-saved on generation; tap re-upserts (no duplicate).
                update { it.copy(assets = upsertAssets(it.assets, listOf(
                    newAsset(label, uri, label, "photo")))) }
                toast("In Assets \u2713")
            }
            PillButton("Share", Modifier.weight(1f), dark = false) { shareImageUri(context, uri) }
        }
        Spacer(Modifier.height(8.dp))
        PillButton("Use in Social Composer", Modifier.fillMaxWidth(), dark = false) {
            go(Sub.Composer(null, "", uri))
        }
    }
}

@Composable
fun ImageStudioProScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                         go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit,
                         initialMode: String = "Generate") {
    var mode by remember { mutableStateOf(initialMode) }
    // Header heart follows the visible mode (AI Image / Thumbnail / Product Photo).
    val favouriteId = when (mode) {
        "Thumbnail" -> "thumbnail"
        "Product" -> "product"
        else -> "image"
    }
    CompositionLocalProvider(
        LocalFavouriteTool provides favouriteAction(favouriteId, d, update, toast)) {
        Screen("AI Image Studio", onBack = back) {
            ChipRow(listOf("Generate", "Thumbnail", "Product"), mode) { mode = it }
            Spacer(Modifier.height(6.dp))
            when (mode) {
                "Thumbnail" -> YoutubeThumbnailContent(d, update, go, toast)
                "Product" -> ProductMode(d, update, go, toast)
                else -> GenerateMode(d, update, go, toast)
            }
        }
    }
}

@Composable
private fun GenerateMode(d: AppData, update: ((AppData) -> AppData) -> Unit,
                         go: (Sub) -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(IMAGE_STYLES[0]) }
    var aspect by remember { mutableStateOf("1:1") }
    var batch by remember { mutableStateOf("1") }
    var busy by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    val hasImageKey = !d.apiKeys["Google Gemini"].isNullOrBlank() ||
        !d.apiKeys["OpenAI"].isNullOrBlank()
    LazyColumn(state = rememberRestoredLazyListState("image-generate")) {
        item {
            Text("Generate images with your Gemini or OpenAI key. Results auto-save to Assets.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            Field(prompt, { prompt = it }, "Describe the image", singleLine = false, minLines = 3)
            SectionLabel("Style")
            ChipRow(IMAGE_STYLES, style) { style = it }
            SectionLabel("Aspect ratio")
            ChipRow(IMAGE_ASPECTS, aspect) { aspect = it }
            SectionLabel("How many (batch)")
            ChipRow(listOf("1", "2", "3", "4"), batch) { batch = it }
            Spacer(Modifier.height(14.dp))
            if (!hasImageKey) {
                CardBox(Modifier.fillMaxWidth()) {
                    Text("No image key saved", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("Add a Google Gemini or OpenAI key in Workspace → AI providers. " +
                        "No fake images are shown.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            } else PillButton(if (busy) "Generating…" else "Generate image",
                Modifier.fillMaxWidth()) {
                if (busy) return@PillButton
                if (prompt.isBlank()) { toast("Describe the image first"); return@PillButton }
                busy = true
                scope.launch {
                    val out = mutableListOf<String>()
                    var lastError = ""
                    repeat(batch.toInt()) { i ->
                        val p = styledImagePrompt(prompt.trim(), style, aspect) +
                            if (batch.toInt() > 1) " Variation ${i + 1}, different composition." else ""
                        when (val r = Ai.generateImage(p, d.apiKeys, d.defaultTextProvider, aspect)) {
                            is Ai.Result.Ok -> saveGeneratedImage(context, r.value.bytes, "AI image")
                                ?.let { out += it }
                            is Ai.Result.Err -> lastError = r.message
                        }
                    }
                    if (out.isNotEmpty()) update { data -> data.copy(
                        assets = upsertAssets(data.assets, out.map { uri ->
                            newAsset("AI image", uri, "AI Image", "photo") })) }
                    results = out + results; busy = false
                    if (out.isEmpty()) toast(lastError.ifBlank { "Image generation failed" })
                    else toast("${out.size} image(s) generated — saved to Assets")
                }
            }
            if (busy) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = Accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Generating with your key — this can take a while…",
                        color = Muted, fontSize = 13.sp)
                }
            }
            if (results.isNotEmpty()) SectionLabel("Results")
        }
        items(results.size, key = { it }, contentType = { "ai-result" }) { i ->
            GeneratedImageCard(results[i], "AI image", d, update, go, toast)
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ThumbnailMode(d: AppData, update: ((AppData) -> AppData) -> Unit,
                          go: (Sub) -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var topic by remember { mutableStateOf("") }
    var titleText by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Photorealistic") }
    var busy by remember { mutableStateOf(false) }
    var titles by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    val hasImageKey = !d.apiKeys["Google Gemini"].isNullOrBlank() ||
        !d.apiKeys["OpenAI"].isNullOrBlank()
    LazyColumn(state = rememberRestoredLazyListState("image-thumbnail")) {
        item {
            Text("YouTube thumbnail (16:9) with big title text, plus AI title ideas.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            Field(topic, { topic = it }, "Video topic", singleLine = false, minLines = 2)
            Spacer(Modifier.height(10.dp))
            Field(titleText, { titleText = it }, "Big text on thumbnail (3-5 words)")
            SectionLabel("Style")
            ChipRow(IMAGE_STYLES, style) { style = it }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Title ideas", Modifier.weight(1f), dark = false) {
                    if (topic.isBlank()) { toast("Write the video topic first"); return@PillButton }
                    if (!aiReady(d)) { toast("Add your AI key + model in Workspace first"); return@PillButton }
                    busy = true
                    scope.launch {
                        val provider = d.defaultTextProvider
                        when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                                d.selectedModels[provider] ?: "",
                                "Write 5 short YouTube title ideas (max 8 words each) for: ${topic.trim()}. " +
                                    "Numbered list only. Same language as the topic.",
                                feature = "Thumbnail")) {
                            is Ai.Result.Ok -> titles = parseListItems(r.value, 5)
                            is Ai.Result.Err -> toast(r.message)
                        }
                        busy = false
                    }
                }
                PillButton(if (busy) "Working…" else "Generate thumbnail", Modifier.weight(1f)) {
                    if (busy) return@PillButton
                    if (!hasImageKey) { toast("Add a Gemini or OpenAI key in Workspace first"); return@PillButton }
                    if (topic.isBlank()) { toast("Write the video topic first"); return@PillButton }
                    busy = true
                    scope.launch {
                        val text = titleText.ifBlank { topic.trim().take(28) }
                        when (val r = Ai.generateImage(
                                thumbnailPrompt(topic.trim(), text, style),
                                d.apiKeys, d.defaultTextProvider, "16:9")) {
                            is Ai.Result.Ok -> saveGeneratedImage(context, r.value.bytes, "Thumbnail")
                                ?.let { uri ->
                                    update { data -> data.copy(assets = upsertAssets(
                                        data.assets, listOf(newAsset("Thumbnail", uri,
                                            "Thumbnail Maker", "photo")))) }
                                    results = listOf(uri) + results
                                    toast("Thumbnail generated — saved to Assets") }
                            is Ai.Result.Err -> toast(r.message)
                        }
                        busy = false
                    }
                }
            }
            if (titles.isNotEmpty()) {
                SectionLabel("Title ideas — tap to use as big text")
                titles.forEach { t ->
                    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(t, fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
                            TextButton(onClick = { titleText = t.take(40) }) {
                                Text("Use", color = Accent, fontWeight = FontWeight.SemiBold) }
                            TextButton(onClick = {
                                clipboard.setText(AnnotatedString(t)); toast("Copied") }) {
                                Text("Copy", color = Muted) }
                        }
                    }
                }
            }
            if (results.isNotEmpty()) SectionLabel("Thumbnails")
        }
        items(results.size, key = { it }, contentType = { "ai-result" }) { i ->
            GeneratedImageCard(results[i], "Thumbnail", d, update, go, toast)
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** Poster composite: black gradient, product centered, headline at bottom. */
fun posterComposite(fg: Bitmap, headline: String): Bitmap {
    val size = 1080
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val gradient = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(),
        0xFF111111.toInt(), 0xFF374151.toInt(), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(),
        Paint().apply { shader = gradient })
    val scale = minOf(size * 0.82f / fg.width, size * 0.68f / fg.height)
    val w = fg.width * scale; val h = fg.height * scale
    canvas.drawBitmap(fg, null,
        android.graphics.RectF((size - w) / 2, size * 0.08f, (size + w) / 2, size * 0.08f + h),
        Paint(Paint.FILTER_BITMAP_FLAG))
    if (headline.isNotBlank()) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE; textSize = 72f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val words = headline.trim().split(" ")
        val lines = mutableListOf<String>(); var line = ""
        for (word in words) {
            if (paint.measureText("$line $word") > size * 0.88f && line.isNotBlank()) {
                lines += line; line = word
            } else line = if (line.isBlank()) word else "$line $word"
        }
        if (line.isNotBlank()) lines += line
        lines.take(2).forEachIndexed { i, l ->
            canvas.drawText(l, size / 2f, size * 0.86f + i * 84f, paint)
        }
    }
    return out
}

@Composable
private fun ProductMode(d: AppData, update: ((AppData) -> AppData) -> Unit,
                        go: (Sub) -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoUri by remember { mutableStateOf<String?>(null) }
    var headline by remember { mutableStateOf("") }
    var bgPrompt by remember { mutableStateOf("") }
    var bgChoice by remember { mutableStateOf("Poster") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Bitmap?>(null) }
    var resultUri by remember { mutableStateOf<String?>(null) }
    var resultCutoutUri by remember { mutableStateOf("") }
    val pick = rememberImagePicker { photoUri = it.toString(); result = null; resultUri = null }

    fun process() {
        val uri = photoUri ?: run { toast("Pick a product photo first"); return }
        busy = true
        scope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeScaled(context, Uri.parse(uri)) }
                    ?: throw IllegalStateException("Could not read that photo.")
                val fg = withContext(Dispatchers.IO) { segmentSubject(bitmap) }
                val out: Bitmap = when (bgChoice) {
                    "White" -> compositeOnBackground(fg, 0xFFFFFFFF.toInt())
                    "Black" -> compositeOnBackground(fg, 0xFF111111.toInt())
                    "Transparent" -> fg
                    "AI background" -> {
                        if (bgPrompt.isBlank()) throw IllegalStateException(
                            "Describe the AI background first.")
                        when (val r = Ai.generateImage(
                                "${bgPrompt.trim()}. Empty background scene, no product, no people, no text.",
                                d.apiKeys, d.defaultTextProvider, "1:1")) {
                            is Ai.Result.Ok -> {
                                val bg = BitmapFactory.decodeByteArray(
                                    r.value.bytes, 0, r.value.bytes.size)
                                    ?: throw IllegalStateException("AI background could not be read.")
                                val side = minOf(bg.width, bg.height)
                                val square = Bitmap.createBitmap(bg,
                                    (bg.width - side) / 2, (bg.height - side) / 2, side, side)
                                val canvas = Canvas(square)
                                val scale = minOf(side * 0.85f / fg.width, side * 0.85f / fg.height)
                                val w = fg.width * scale; val h = fg.height * scale
                                canvas.drawBitmap(fg, null, android.graphics.RectF(
                                    (side - w) / 2, (side - h) / 2, (side + w) / 2, (side + h) / 2),
                                    Paint(Paint.FILTER_BITMAP_FLAG))
                                square
                            }
                            is Ai.Result.Err -> throw IllegalStateException(r.message)
                        }
                    }
                    else -> posterComposite(fg, headline)
                }
                result = out
                val savedUri = withContext(Dispatchers.IO) {
                    saveBitmapAsset(context, out, "Product photo") }
                resultUri = savedUri
                // Auto-save to Assets with the alpha cutout, so the
                // background/shadow can be re-edited from the gallery.
                if (savedUri != null) {
                    val cutoutUri = withContext(Dispatchers.IO) {
                        writeAssetBitmap(context, fg, "product-cutout") }
                    resultCutoutUri = cutoutUri
                    val editState = when (bgChoice) {
                        "White" -> encodeBgEditState(BG_SOLID_PRESETS[0],
                            ShadowSettings(), ExportAspect.Original)
                        "Black" -> encodeBgEditState(BG_SOLID_PRESETS[3],
                            ShadowSettings(), ExportAspect.Original)
                        else -> ""
                    }
                    update { data -> data.copy(assets = upsertAssets(data.assets,
                        listOf(newAsset("Product photo", savedUri, "Product Photo",
                            "photo",
                            originId = "product-${uri.hashCode()}-$bgChoice",
                            cutoutUri = cutoutUri,
                            width = out.width, height = out.height,
                            editState = editState)))) }
                }
                toast("Product photo ready — saved to Assets")
            } catch (e: Exception) {
                toast(e.message ?: "Could not enhance that photo. Try another photo.")
            }
            busy = false
        }
    }

    LazyColumn(state = rememberRestoredLazyListState("image-product")) {
        item {
            Text("Pick a product photo — on-device AI cuts out the product, then puts it " +
                "on a poster, clean background, or an AI-generated scene.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            ImageSlot("Product photo", photoUri, Modifier.fillMaxWidth().height(220.dp)) { pick() }
            SectionLabel("Background")
            ChipRow(listOf("Poster", "White", "Black", "Transparent", "AI background"),
                bgChoice) { bgChoice = it }
            if (bgChoice == "Poster") {
                Spacer(Modifier.height(10.dp))
                Field(headline, { headline = it }, "Poster headline (optional)")
            }
            if (bgChoice == "AI background") {
                Spacer(Modifier.height(10.dp))
                Field(bgPrompt, { bgPrompt = it },
                    "Describe the scene (uses Gemini/OpenAI key)",
                    singleLine = false, minLines = 2)
            }
            Spacer(Modifier.height(14.dp))
            PillButton(if (busy) "Enhancing…" else "Enhance product photo",
                Modifier.fillMaxWidth()) { if (!busy) process() }
            if (busy) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = Accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Removing background on-device…", color = Muted, fontSize = 13.sp)
                }
            }
            result?.let { bmp ->
                SectionLabel("Result")
                Image(bmp.asImageBitmap(), "Enhanced product",
                    Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(20.dp))
                        .background(Soft), contentScale = ContentScale.Fit)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Save to gallery", Modifier.weight(1f)) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                savePngToGallery(context, bmp,
                                    "digitalroom-product-${System.currentTimeMillis()}.png") }
                            toast(if (ok) "Saved to Pictures/DigitalRoom"
                                  else "Could not save to gallery")
                        }
                    }
                    PillButton("Saved to Assets \u2713", Modifier.weight(1f), dark = false) {
                        resultUri?.let { uri ->
                            update { it.copy(assets = upsertAssets(it.assets, listOf(
                                newAsset("Product photo", uri, "Product Photo",
                                    "photo", cutoutUri = resultCutoutUri)))) }
                            toast("In Assets \u2713")
                        } ?: toast("Result file not ready yet")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Share", Modifier.weight(1f), dark = false) {
                        resultUri?.let { shareImageUri(context, it) }
                    }
                    PillButton("Use in Composer", Modifier.weight(1f), dark = false) {
                        resultUri?.let { go(Sub.Composer(null, "", it)) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------- Voice Note to Content ----------
fun voiceContentPrompt(transcript: String, output: String): String = when (output) {
    "Blog draft" -> "Turn this spoken note into a clear blog draft with a title, " +
        "short intro, 3-5 sections with ## headings and a closing call to action. " +
        "Keep only facts from the note. Same language as the note.\n\nNote:\n$transcript"
    "Video script" -> "Turn this spoken note into a 45-second video script: " +
        "===HOOK===, ===SCENES=== (numbered, [visual] + spoken line), ===CTA===. " +
        "Same language as the note.\n\nNote:\n$transcript"
    else -> "Turn this spoken note into 3 ready-to-post social media captions " +
        "(numbered list, hook first line, call to action, 3-5 hashtags). " +
        "Same language as the note. Never invent prices or claims.\n\nNote:\n$transcript"
}

@Composable
fun VoiceScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                go: (Sub) -> Unit, back: () -> Unit,
                goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var transcript by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var language by remember { mutableStateOf("English") }
    var output by remember { mutableStateOf("Captions") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context))
            SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(Unit) { onDispose { recognizer?.destroy() } }

    fun startListening() {
        val rec = recognizer ?: run {
            toast("Speech recognition is not available on this phone. Type or paste the note instead.")
            return
        }
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                listening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isNotBlank())
                    transcript = if (transcript.isBlank()) text else "$transcript $text"
            }
            override fun onPartialResults(partial: Bundle?) {
                val text = partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isNotBlank()) transcript = text
            }
            override fun onError(error: Int) {
                listening = false
                toast(when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — try again closer to the mic."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission denied."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Speech service needs internet on this phone."
                    else -> "Speech recognition error ($error). Try again."
                })
            }
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { listening = false }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, when (language) {
                "Nepali" -> "ne-NP"; "Hindi" -> "hi-IN"; else -> "en-US" })
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try { rec.startListening(intent); listening = true }
        catch (e: Exception) { toast("Could not start the microphone: ${e.message}") }
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening()
        else toast("Microphone permission is needed for voice notes.")
    }
    fun micTap() {
        if (listening) { recognizer?.stopListening(); listening = false; return }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED) startListening()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    Screen("Voice to Content", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("voice")) {
            item {
                Text("Speak a note — AI turns it into captions, a blog draft or a video script.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                SectionLabel("Speaking language")
                ChipRow(listOf("English", "Nepali", "Hindi"), language) { language = it }
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(84.dp).clip(CircleShape)
                            .background(if (listening) Color(0xFFDC2626) else Accent)
                            .clickable { micTap() }, Alignment.Center) {
                            Icon(if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
                                if (listening) "Stop" else "Start recording",
                                tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(if (listening) "Listening… tap to stop" else "Tap and speak",
                            fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                        if (recognizer == null)
                            Text("No speech service on this phone — type the note below instead.",
                                color = Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Field(transcript, { transcript = it }, "Transcript (edit if needed)",
                    singleLine = false, minLines = 4)
                SectionLabel("Turn into")
                ChipRow(listOf("Captions", "Blog draft", "Video script"), output) { output = it }
                Spacer(Modifier.height(14.dp))
                GenerateButton(d, busy, "Create $output", goWorkspace) {
                    if (transcript.isBlank()) { toast("Speak or type a note first"); return@GenerateButton }
                    busy = true
                    scope.launch {
                        val provider = d.defaultTextProvider
                        when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                                d.selectedModels[provider] ?: "",
                                voiceContentPrompt(transcript.trim(), output) + brandVoiceContext(d),
                                feature = "Voice")) {
                            is Ai.Result.Ok -> result = r.value
                            is Ai.Result.Err -> toast(r.message)
                        }
                        busy = false
                    }
                }
                if (result.isNotBlank()) {
                    SectionLabel("Result")
                    ResultCards(listOf(result), "voice", "Voice · $output", d, update, toast,
                        onUse = { go(Sub.Composer(null, it)) })
                    if (output == "Blog draft") {
                        PillButton("Save as draft", Modifier.fillMaxWidth(), dark = false) {
                            val title = result.lines().firstOrNull { it.isNotBlank() }
                                ?.removePrefix("#")?.trim()?.take(80) ?: "Voice draft"
                            update { it.copy(drafts = listOf(Draft(newId(), title, result,
                                it.activeBrandId, System.currentTimeMillis())) + it.drafts) }
                            toast("Saved to Drafts")
                        }
                    }
                }
                SavedSnippets("voice", d, update, toast,
                    onUse = { go(Sub.Composer(null, it)) })
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Automation Recipes (WorkManager) ----------
val RECIPE_ACTIONS = listOf("Caption ideas", "Hook ideas", "SEO ideas", "Content ideas")

fun recipePrompt(recipe: Recipe): String = when (recipe.action) {
    "Hook ideas" -> hookPrompt(recipe.topic, "Instagram", "Curiosity")
    "SEO ideas" -> "Give 7 SEO content ideas (title + target keyword + search intent) " +
        "for: ${recipe.topic}. Numbered list only. Never invent search volume numbers."
    "Content ideas" -> "Give 7 social media content ideas for this week about: " +
        "${recipe.topic}. Each: format (Reel/carousel/post/story) + hook + short outline. Numbered list only."
    else -> Ai.captionPrompt(recipe.topic, "Instagram", "Fun", true)
}

/** Next run: today at [hour] if still ahead, else +1 day (Daily) / +7 days (Weekly). */
fun nextRunMillis(now: Long, hour: Int, frequency: String): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    if (cal.timeInMillis <= now) {
        cal.add(Calendar.DAY_OF_YEAR, if (frequency == "Weekly") 7 else 1)
    }
    return cal.timeInMillis
}

fun scheduleRecipe(context: Context, recipe: Recipe) {
    val wm = WorkManager.getInstance(context)
    if (!recipe.enabled) {
        wm.cancelUniqueWork("recipe-${recipe.id}"); return
    }
    val delay = (nextRunMillis(System.currentTimeMillis(), recipe.hour, recipe.frequency)
        - System.currentTimeMillis()).coerceAtLeast(60_000)
    val request = PeriodicWorkRequestBuilder<RecipeWorker>(
        if (recipe.frequency == "Weekly") 7 else 1, TimeUnit.DAYS)
        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
        .setInputData(workDataOf("recipeId" to recipe.id))
        .setConstraints(Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    wm.enqueueUniquePeriodicWork("recipe-${recipe.id}",
        ExistingPeriodicWorkPolicy.UPDATE, request)
}

fun cancelRecipe(context: Context, recipeId: String) {
    WorkManager.getInstance(context).cancelUniqueWork("recipe-$recipeId")
}

class RecipeWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val recipeId = inputData.getString("recipeId") ?: return Result.failure()
        val data = Store.load(applicationContext)
        val recipe = data.recipes.firstOrNull { it.id == recipeId && it.enabled }
            ?: return Result.success()
        val provider = data.defaultTextProvider
        val key = data.apiKeys[provider] ?: ""
        val model = data.selectedModels[provider] ?: ""
        if (key.isBlank() || model.isBlank()) {
            notifyRecipe(applicationContext, recipe.name,
                "Skipped: add your $provider key + model in Workspace.")
            return Result.success()
        }
        Ai.onUsage = { u ->
            // Fire-and-forget append; main app also sets this listener.
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                val cur = Store.load(applicationContext)
                Store.save(applicationContext, cur.copy(usageLog = addUsage(cur.usageLog,
                    UsageEntry(newId(), u.provider, u.model, u.inputTokens,
                        u.outputTokens, u.images, u.feature, System.currentTimeMillis()))))
            }
        }
        return when (val r = Ai.generateText(provider, key, model,
                recipePrompt(recipe) + brandVoiceContext(data), feature = "Recipe")) {
            is Ai.Result.Ok -> {
                val cur = Store.load(applicationContext)
                Store.save(applicationContext, cur.copy(
                    savedSnippets = addSnippet(cur.savedSnippets, Snippet(newId(), "recipe",
                        recipe.name, r.value, cur.activeBrandId, System.currentTimeMillis())),
                    recipes = cur.recipes.map {
                        if (it.id == recipeId) it.copy(lastRunAt = System.currentTimeMillis()) else it }))
                AppLog.log("Recipe ran: ${recipe.name}")
                notifyRecipe(applicationContext, recipe.name,
                    "New ${recipe.action.lowercase()} are saved in Automation → Saved results.")
                Result.success()
            }
            is Ai.Result.Err -> {
                AppLog.log("Recipe failed: ${recipe.name}: ${r.message}")
                notifyRecipe(applicationContext, recipe.name, "Failed: ${r.message}")
                Result.retry()
            }
        }
    }
}

fun notifyRecipe(context: Context, title: String, body: String) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (android.os.Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(NotificationChannel(
            "recipes", "Automation recipes", NotificationManager.IMPORTANCE_DEFAULT))
    }
    val intent = Intent(context, MainActivity::class.java)
    val pending = android.app.PendingIntent.getActivity(context, title.hashCode(), intent,
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
    val notification = NotificationCompat.Builder(context, "recipes")
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("DigiRoom · $title")
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(pending)
        .setAutoCancel(true)
        .build()
    try { manager.notify(title.hashCode(), notification) } catch (_: SecurityException) {}
}

@Composable
fun AutomationRecipesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                            back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var action by remember { mutableStateOf(RECIPE_ACTIONS[0]) }
    var frequency by remember { mutableStateOf("Daily") }
    var hour by remember { mutableStateOf("9") }
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        // Re-arm enabled recipes (covers restore/reset and app updates).
        d.recipes.filter { it.enabled }.forEach { scheduleRecipe(context, it) }
    }

    Screen("Automation Recipes", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("automation")) {
            item {
                Text("Recipes generate ideas on a schedule using your AI key and save them " +
                    "below — nothing is posted automatically. Android may delay a run to " +
                    "save battery; the phone needs internet at run time.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                PillButton("+ New recipe", Modifier.fillMaxWidth()) { showAdd = true }
                if (d.recipes.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("No recipes yet. Example: every morning 9 AM, caption ideas for your shop.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Spacer(Modifier.height(6.dp))
            }
            items(d.recipes.size, key = { d.recipes[it].id }, contentType = { "recipe" }) { i ->
                val r = d.recipes[i]
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                            Text("${r.action} · ${r.frequency} at ${r.hour}:00 · ${r.topic}",
                                color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                            Text(
                                (if (r.lastRunAt > 0) "Last run ${fmtDateTime(r.lastRunAt)} · " else "") +
                                    "Next ${fmtDateTime(nextRunMillis(System.currentTimeMillis(), r.hour, r.frequency))}",
                                color = Muted, fontSize = 12.sp)
                        }
                        Switch(r.enabled, { v ->
                            val updated = r.copy(enabled = v)
                            update { it.copy(recipes = it.recipes.map { x ->
                                if (x.id == r.id) updated else x }) }
                            scheduleRecipe(context, updated)
                        }, colors = SwitchDefaults.colors(
                            checkedThumbColor = OnAccent, checkedTrackColor = Accent))
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = {
                            cancelRecipe(context, r.id)
                            update { it.copy(recipes = it.recipes.filter { x -> x.id != r.id }) }
                            toast("Recipe deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete recipe", tint = Muted) }
                    }
                }
            }
            item {
                SavedSnippets("recipe", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (showAdd) {
        AlertDialog(onDismissRequest = { showAdd = false }, containerColor = Card,
            title = { Text("New recipe", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(Modifier.horizontalScroll(rememberScrollState())) {
                    Column(Modifier.width(320.dp)) {
                        Field(name, { name = it }, "Recipe name (e.g. Morning captions)")
                        Spacer(Modifier.height(10.dp))
                        Field(topic, { topic = it }, "Topic / product")
                        SectionLabel("Action")
                        ChipRow(RECIPE_ACTIONS, action) { action = it }
                        SectionLabel("Frequency")
                        ChipRow(listOf("Daily", "Weekly"), frequency) { frequency = it }
                        Spacer(Modifier.height(10.dp))
                        Field(hour, { hour = it.filter { c -> c.isDigit() }.take(2) },
                            "Hour (0-23)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val h = hour.toIntOrNull()
                    when {
                        name.isBlank() -> toast("Name the recipe first")
                        topic.isBlank() -> toast("Add a topic first")
                        h == null || h !in 0..23 -> toast("Hour must be 0-23")
                        else -> {
                            val recipe = Recipe(newId(), name.trim(), action, topic.trim(),
                                frequency, h, true, 0, System.currentTimeMillis())
                            update { it.copy(recipes = listOf(recipe) + it.recipes) }
                            scheduleRecipe(context, recipe)
                            showAdd = false; name = ""; topic = ""
                            toast("Recipe saved — first run ${fmtDateTime(nextRunMillis(System.currentTimeMillis(), h, frequency))}")
                        }
                    }
                }) { Text("Save recipe", color = Accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("Cancel", color = Muted) }
            })
    }
}
