package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// =====================================================================
// v0.9.3 "AI YouTube Thumbnail Generator" — extends the existing
// Thumbnail tool (id "thumbnail", YouTube category; no duplicate tool).
// Upload labelled characters/photos/elements, describe the scene, the
// app builds an editable prompt, generates 2-4 variations with the
// user's image provider and exports exact 1280x720 PNGs. A manual
// 16:9 template editor (position/scale elements, title styles,
// colour/gradient/image background) works with no AI key at all.
// Reference images are sent to Gemini (inlineData); the OpenAI image
// endpoint used by Ai.generateImage is text-only, so the UI says so.
// =====================================================================

const val YT_THUMB_WIDTH = 1280
const val YT_THUMB_HEIGHT = 720

val YOUTUBE_THUMB_STYLES = listOf(
    "MrBeast-style bold", "Gaming", "Tutorial", "Vlog", "News", "Finance")

/** Style direction injected into the auto-built prompt. Pure/tested. */
fun youtubeThumbStyleGuide(style: String): String = when (style) {
    "Gaming" -> "Gaming thumbnail: dramatic game-world backdrop, neon rim light, " +
        "intense action pose, saturated colours, glowing accents."
    "Tutorial" -> "Tutorial thumbnail: clean bright background, friendly expert " +
        "pointing at the result, clear before/after or step visual, lots of empty " +
        "space around the title, trustworthy and uncluttered."
    "Vlog" -> "Vlog thumbnail: warm natural light, candid real-life moment, " +
        "genuine surprised/happy expression, colourful location backdrop, personal feel."
    "News" -> "News thumbnail: serious breaking-news look, bold red/white contrast, " +
        "documentary photo feel, urgent but credible, no sensational fake elements."
    "Finance" -> "Finance thumbnail: premium dark background with green/gold accents, " +
        "rising chart or money visual, confident expression, clean corporate boldness."
    else -> "MrBeast-style bold thumbnail: one huge exaggerated facial expression, " +
        "maximum saturation and contrast, giant simple shapes, bright solid background " +
        "colour, instantly readable at tiny size."
}

/**
 * Auto-built, user-editable generation prompt from the labelled uploads,
 * title text, scene description and style. Pure/tested.
 */
fun buildYoutubeThumbnailPrompt(
    labels: List<String>, titleText: String, scene: String, style: String
): String {
    val cleanLabels = labels.map { it.trim() }.filter { it.isNotBlank() }
    val sb = StringBuilder()
    sb.append("Create a YouTube thumbnail image, exactly 16:9 (1280x720), ")
        .append("bold and eye-catching at small size.\n")
    if (cleanLabels.isNotEmpty()) {
        sb.append("Use the uploaded reference images as the exact subjects — keep the " +
            "same faces, people, products and logos, do not replace them with lookalikes:\n")
        cleanLabels.forEachIndexed { i, label ->
            sb.append("- Reference image ${i + 1}: the $label")
            sb.append(when (i) {
                0 -> " — main subject, large, on one side of the frame, exaggerated expression.\n"
                1 -> " — second subject, clearly visible beside the main subject.\n"
                else -> " — supporting element, smaller, not covering the title.\n"
            })
        }
    } else {
        sb.append("One clear focal subject with an exaggerated, readable expression.\n")
    }
    if (scene.isNotBlank()) sb.append("Scene: ${scene.trim()}\n")
    if (titleText.isNotBlank()) {
        sb.append("Big title text on the thumbnail, spelled exactly: " +
            "\"${titleText.trim()}\" — huge bold capital letters with a thick outline, " +
            "only this text, no other words, no small text.\n")
    } else {
        sb.append("No text on the image.\n")
    }
    sb.append("Style: $style. ${youtubeThumbStyleGuide(style)}\n")
    sb.append("Strong contrast, sharp focus, keep faces and title inside safe margins " +
        "(nothing important in the bottom-right corner where the duration badge sits), " +
        "no watermark, no gibberish text, no borders.")
    return sb.toString()
}

// ---------- 1280x720 crop math (pure/tested) ----------

data class ThumbCropRect(val left: Int, val top: Int, val width: Int, val height: Int)

/** Largest centred rect of [srcW]x[srcH] with the target aspect ratio. */
fun centerCropRect(
    srcW: Int, srcH: Int,
    targetW: Int = YT_THUMB_WIDTH, targetH: Int = YT_THUMB_HEIGHT
): ThumbCropRect {
    require(srcW > 0 && srcH > 0 && targetW > 0 && targetH > 0)
    // Compare srcW/srcH with targetW/targetH without floating point.
    val wider = srcW.toLong() * targetH > srcH.toLong() * targetW
    val w: Int
    val h: Int
    if (wider) {
        h = srcH
        w = (srcH.toLong() * targetW / targetH).toInt().coerceIn(1, srcW)
    } else {
        w = srcW
        h = (srcW.toLong() * targetH / targetW).toInt().coerceIn(1, srcH)
    }
    return ThumbCropRect((srcW - w) / 2, (srcH - h) / 2, w, h)
}

/** Centre-crop then resize to exact 1280x720 (YouTube thumbnail size). */
fun cropResizeToYoutubeThumbnail(src: Bitmap): Bitmap {
    if (src.width == YT_THUMB_WIDTH && src.height == YT_THUMB_HEIGHT) return src
    val r = centerCropRect(src.width, src.height)
    val cropped = Bitmap.createBitmap(src, r.left, r.top, r.width, r.height)
    val out = Bitmap.createScaledBitmap(cropped, YT_THUMB_WIDTH, YT_THUMB_HEIGHT, true)
    if (cropped !== src && cropped !== out) cropped.recycle()
    return out
}

/** Move an item (element reorder); out-of-range indexes are a no-op. Pure/tested. */
fun <T> moveThumbItem(list: List<T>, from: Int, to: Int): List<T> {
    if (from !in list.indices || to !in list.indices || from == to) return list
    val out = list.toMutableList()
    out.add(to, out.removeAt(from))
    return out
}

// ---------- Manual template model ----------

data class YtElement(
    val id: String, val uri: String, val label: String,
    val x: Float = 0.68f, val y: Float = 0.52f, val scale: Float = 1f
)

data class YtSwatch(val name: String, val argb: Long) {
    val color: Color get() = Color(argb)
}

val YT_BG_SWATCHES = listOf(
    YtSwatch("Black", 0xFF0B0B0B), YtSwatch("White", 0xFFFFFFFF),
    YtSwatch("Lime", 0xFFE2FF41), YtSwatch("Yellow", 0xFFFFD400),
    YtSwatch("Red", 0xFFE62117), YtSwatch("Blue", 0xFF1450C8),
    YtSwatch("Purple", 0xFF6D28D9), YtSwatch("Orange", 0xFFFF7A00),
    YtSwatch("Teal", 0xFF0E7C7B), YtSwatch("Pink", 0xFFFF4D8D))

val YT_TITLE_SWATCHES = listOf(
    YtSwatch("White", 0xFFFFFFFF), YtSwatch("Black", 0xFF0B0B0B),
    YtSwatch("Yellow", 0xFFFFD400), YtSwatch("Lime", 0xFFE2FF41),
    YtSwatch("Red", 0xFFE62117), YtSwatch("Cyan", 0xFF22D3EE))

val YT_GRADIENTS = listOf(
    "Sunset" to (0xFFFF7A00L to 0xFFE62117L),
    "Ocean" to (0xFF0EA5E9L to 0xFF1450C8L),
    "Grape" to (0xFF6D28D9L to 0xFFFF4D8DL),
    "Forest" to (0xFF16A34AL to 0xFF0B3D2EL),
    "Night" to (0xFF111827L to 0xFF374151L),
    "Gold" to (0xFFFFD400L to 0xFFFF7A00L))

val YT_TITLE_STYLES = listOf("Bold outline", "Highlight box", "Minimal")
val YT_TITLE_POSITIONS = listOf("Left", "Center", "Bottom")

private fun defaultElementPlacement(index: Int): Pair<Float, Float> = when (index) {
    0 -> 0.70f to 0.52f
    1 -> 0.30f to 0.55f
    2 -> 0.50f to 0.38f
    else -> (0.18f + 0.16f * (index % 5)) to 0.72f
}

private val YT_LABEL_SUGGESTIONS = listOf("host", "product", "guest", "logo", "element")

/** Render the manual template at exact 1280x720. Call on IO. */
fun renderManualYoutubeThumbnail(
    context: Context, elements: List<YtElement>, titleText: String,
    bgType: String, bgSwatch: YtSwatch, gradient: Pair<Long, Long>,
    bgImageUri: String?, titleStyle: String, titleSwatch: YtSwatch,
    titlePosition: String, titleScale: Float
): Bitmap {
    val w = YT_THUMB_WIDTH
    val h = YT_THUMB_HEIGHT
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    // Background: colour / gradient / image (centre-cropped to 16:9).
    val bgBitmap = if (bgType == "Image" && !bgImageUri.isNullOrBlank())
        decodeScaled(context, Uri.parse(bgImageUri), 1600) else null
    when {
        bgBitmap != null -> {
            val r = centerCropRect(bgBitmap.width, bgBitmap.height)
            canvas.drawBitmap(bgBitmap,
                Rect(r.left, r.top, r.left + r.width, r.top + r.height),
                RectF(0f, 0f, w.toFloat(), h.toFloat()),
                Paint(Paint.FILTER_BITMAP_FLAG))
        }
        bgType == "Gradient" -> {
            val paint = Paint().apply {
                shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
                    gradient.first.toInt(), gradient.second.toInt(), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        }
        else -> canvas.drawColor(bgSwatch.argb.toInt())
    }
    // Elements in list order (later = on top), centred on x/y fractions.
    val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    for (el in elements) {
        val bmp = decodeScaled(context, Uri.parse(el.uri), 1024) ?: continue
        // Fit inside a 42% x 84% box (mirrors the preview's ContentScale.Fit).
        val fit = minOf(w * 0.42f * el.scale.coerceIn(0.2f, 2f) / bmp.width.coerceAtLeast(1),
            h * 0.84f * el.scale.coerceIn(0.2f, 2f) / bmp.height.coerceAtLeast(1))
        val dstW = bmp.width * fit
        val dstH = bmp.height * fit
        val cx = el.x.coerceIn(0f, 1f) * w
        val cy = el.y.coerceIn(0f, 1f) * h
        canvas.drawBitmap(bmp, null,
            RectF(cx - dstW / 2, cy - dstH / 2, cx + dstW / 2, cy + dstH / 2), bmpPaint)
    }
    // Title text.
    val title = titleText.trim()
    if (title.isNotBlank()) {
        val textSize = 92f * titleScale.coerceIn(0.5f, 1.6f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleSwatch.argb.toInt()
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = if (titlePosition == "Left") Paint.Align.LEFT else Paint.Align.CENTER
            if (titleStyle == "Minimal") setShadowLayer(10f, 0f, 4f, 0x99000000.toInt())
        }
        val maxWidth = if (titlePosition == "Left") w * 0.52f else w * 0.88f
        val lines = mutableListOf<String>()
        var line = ""
        for (word in title.split(Regex("\\s+"))) {
            val candidate = if (line.isBlank()) word else "$line $word"
            if (fill.measureText(candidate) > maxWidth && line.isNotBlank()) {
                lines += line; line = word
            } else line = candidate
        }
        if (line.isNotBlank()) lines += line
        val shown = lines.take(3)
        val lineHeight = textSize * 1.08f
        val blockH = lineHeight * shown.size
        var baseline = when (titlePosition) {
            "Bottom" -> h - 48f - blockH + textSize
            else -> (h - blockH) / 2f + textSize
        }
        val x = if (titlePosition == "Left") 56f else w / 2f
        for (l in shown) {
            val textW = fill.measureText(l)
            val left = if (titlePosition == "Left") x else x - textW / 2
            if (titleStyle == "Highlight box") {
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (titleSwatch.argb == 0xFF0B0B0BL)
                        0xFFFFD400.toInt() else 0xFF0B0B0B.toInt()
                }
                canvas.drawRoundRect(
                    RectF(left - 22f, baseline - textSize * 0.92f,
                        left + textW + 22f, baseline + textSize * 0.28f),
                    18f, 18f, boxPaint)
            }
            if (titleStyle == "Bold outline") {
                val stroke = Paint(fill).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = textSize * 0.16f
                    strokeJoin = Paint.Join.ROUND
                    color = if (titleSwatch.argb == 0xFF0B0B0BL)
                        0xFFFFFFFF.toInt() else 0xFF0B0B0B.toInt()
                }
                canvas.drawText(l, x, baseline, stroke)
            }
            canvas.drawText(l, x, baseline, fill)
            baseline += lineHeight
        }
    }
    return out
}

private fun shareYtPng(context: Context, uriString: String) {
    val uri = Uri.parse(uriString)
    val shareUri = if (uri.scheme == "file") FileProvider.getUriForFile(
        context, "${context.packageName}.fileprovider", File(uri.path!!)) else uri
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, shareUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share thumbnail"))
}

/** Download = Downloads/DigitalRoom, falling back to the gallery. Call on IO. */
private fun downloadYtPng(context: Context, bitmap: Bitmap, name: String): Boolean {
    val file = File(context.cacheDir, name)
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return saveFileToDownloads091(context, file, "image/png") ||
        savePngToGallery(context, bitmap, name)
}

// ---------- Screen ----------

@Composable
fun YoutubeThumbnailScreen(
    d: AppData, update: ((AppData) -> AppData) -> Unit,
    go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit
) {
    Screen("AI YouTube Thumbnail Generator", onBack = back) {
        YoutubeThumbnailContent(d, update, go, toast)
    }
}

@Composable
fun YoutubeThumbnailContent(
    d: AppData, update: ((AppData) -> AppData) -> Unit,
    go: (Sub) -> Unit, toast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("AI Generate") }
    var elements by remember { mutableStateOf<List<YtElement>>(emptyList()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var titleText by remember { mutableStateOf("") }
    var scene by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(YOUTUBE_THUMB_STYLES[0]) }
    var prompt by remember {
        mutableStateOf(buildYoutubeThumbnailPrompt(emptyList(), "", "", YOUTUBE_THUMB_STYLES[0]))
    }
    var promptEdited by remember { mutableStateOf(false) }
    var variations by remember { mutableStateOf("2") }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    // Manual template state.
    var bgType by remember { mutableStateOf("Gradient") }
    var bgSwatch by remember { mutableStateOf(YT_BG_SWATCHES[0]) }
    var gradientName by remember { mutableStateOf(YT_GRADIENTS[0].first) }
    var bgImageUri by remember { mutableStateOf<String?>(null) }
    var titleStyle by remember { mutableStateOf(YT_TITLE_STYLES[0]) }
    var titleSwatch by remember { mutableStateOf(YT_TITLE_SWATCHES[0]) }
    var titlePosition by remember { mutableStateOf(YT_TITLE_POSITIONS[0]) }
    var titleScale by remember { mutableStateOf(1f) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val hasGemini = !d.apiKeys["Google Gemini"].isNullOrBlank()
    val hasOpenAi = !d.apiKeys["OpenAI"].isNullOrBlank()
    val hasImageKey = hasGemini || hasOpenAi

    // Keep the auto prompt in sync until the user edits it by hand.
    LaunchedEffect(elements.map { it.label }, titleText, scene, style) {
        if (!promptEdited) prompt = buildYoutubeThumbnailPrompt(
            elements.map { it.label }, titleText, scene, style)
    }

    fun addElements(uris: List<Uri>) {
        val room = 6 - elements.size
        if (room <= 0) { toast("Up to 6 characters / elements"); return }
        val added = uris.take(room).mapIndexed { i, uri ->
            val index = elements.size + i
            val (x, y) = defaultElementPlacement(index)
            YtElement(newId(), uri.toString(),
                YT_LABEL_SUGGESTIONS.getOrElse(index) { "element" }, x, y)
        }
        elements = elements + added
        selectedId = added.lastOrNull()?.id ?: selectedId
        if (uris.size > room) toast("Added $room — up to 6 elements")
    }

    val pickMany = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        if (uris.isNotEmpty()) addElements(uris)
    }
    val pickOne = rememberImagePicker { addElements(listOf(it)) }
    val pickBg = rememberImagePicker { bgImageUri = it.toString(); bgType = "Image" }

    fun saveToAssets(uri: String) {
        update { data -> data.copy(assets = upsertAssets(data.assets, listOf(
            newAsset(titleText.trim().ifBlank { "YouTube thumbnail" }, uri,
                "AI YouTube Thumbnail Generator", "photo",
                width = YT_THUMB_WIDTH, height = YT_THUMB_HEIGHT)))) }
    }

    fun generate() {
        if (busy) return
        if (!hasImageKey) {
            toast("Add a Gemini or OpenAI key in Workspace — or use Manual template")
            return
        }
        if (prompt.isBlank()) { toast("Write or rebuild the prompt first"); return }
        busy = true
        scope.launch {
            val count = variations.toIntOrNull()?.coerceIn(2, 4) ?: 2
            // Reference images go to Gemini as inlineData; OpenAI's image
            // endpoint here is text-only (the UI note says this honestly).
            val refs = if (hasGemini && elements.isNotEmpty())
                withContext(Dispatchers.IO) {
                    elements.mapNotNull { encodeImageForVision(context, Uri.parse(it.uri)) }
                } else emptyList()
            val out = mutableListOf<String>()
            var lastError = ""
            repeat(count) { i ->
                progress = "Generating variation ${i + 1} of $count…"
                val p = prompt.trim() +
                    "\nVariation ${i + 1} of $count: different composition and background " +
                    "colour, same subjects and exact title text."
                when (val r = Ai.generateImage(p, d.apiKeys, d.defaultTextProvider,
                        "16:9", refs)) {
                    is Ai.Result.Ok -> {
                        val uri = withContext(Dispatchers.IO) {
                            val bmp = BitmapFactory.decodeByteArray(
                                r.value.bytes, 0, r.value.bytes.size)
                            bmp?.let {
                                writeAssetBitmap(context,
                                    cropResizeToYoutubeThumbnail(it), "yt-thumbnail")
                            }
                        }
                        if (uri != null) { out += uri; saveToAssets(uri) }
                        else lastError = "Generated image could not be read"
                    }
                    is Ai.Result.Err -> lastError = r.message
                }
            }
            results = out + results
            progress = ""
            busy = false
            if (out.isEmpty()) toast(lastError.ifBlank { "Image generation failed" })
            else toast("${out.size} thumbnail(s) at 1280×720 — saved to Assets")
        }
    }

    fun exportManual(action: String) {
        if (busy) return
        busy = true
        scope.launch {
            val gradient = YT_GRADIENTS.firstOrNull { it.first == gradientName }?.second
                ?: YT_GRADIENTS[0].second
            val bmp = withContext(Dispatchers.IO) {
                renderManualYoutubeThumbnail(context, elements, titleText, bgType,
                    bgSwatch, gradient, bgImageUri, titleStyle, titleSwatch,
                    titlePosition, titleScale)
            }
            when (action) {
                "download" -> {
                    val ok = withContext(Dispatchers.IO) {
                        downloadYtPng(context, bmp,
                            "youtube-thumbnail-${System.currentTimeMillis()}.png")
                    }
                    toast(if (ok) "1280×720 PNG downloaded" else "Could not download PNG")
                }
                "share" -> {
                    val uri = withContext(Dispatchers.IO) {
                        writeAssetBitmap(context, bmp, "yt-thumbnail")
                    }
                    saveToAssets(uri)
                    shareYtPng(context, uri)
                }
                else -> {
                    val uri = withContext(Dispatchers.IO) {
                        writeAssetBitmap(context, bmp, "yt-thumbnail")
                    }
                    saveToAssets(uri)
                    results = listOf(uri) + results
                    toast("Saved to Assets — 1280×720 PNG")
                }
            }
            busy = false
        }
    }

    LazyColumn(state = rememberRestoredLazyListState("youtube-thumbnail")) {
        item(key = "yt-header", contentType = "header") {
            Text("Upload your characters / photos, label each one (host, product…), " +
                "add title + scene — AI generates exact 1280×720 thumbnails. " +
                "No key? Use the manual template editor.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            ChipRow(listOf("AI Generate", "Manual template"), mode) { mode = it }

            SectionLabel("Characters / photos / elements")
            if (elements.isEmpty()) {
                Text("None yet — add your face photo, product, guest, logo… " +
                    "Labels tell the AI (and the manual editor) what each one is.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
            }
            elements.forEachIndexed { index, el ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    .clickable { selectedId = el.id }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(el.uri, el.label,
                            Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop)
                        Spacer(Modifier.width(10.dp))
                        Field(el.label, { v ->
                            elements = elements.map {
                                if (it.id == el.id) it.copy(label = v) else it }
                        }, "Label (host, product…)", modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = {
                            elements = moveThumbItem(elements, index, index - 1)
                        }, enabled = index > 0) { Text("↑ Move", color = Ink) }
                        TextButton(onClick = {
                            elements = moveThumbItem(elements, index, index + 1)
                        }, enabled = index < elements.lastIndex) { Text("↓ Move", color = Ink) }
                        TextButton(onClick = {
                            elements = elements.filter { it.id != el.id }
                            if (selectedId == el.id) selectedId = null
                        }) { Text("Remove", color = Muted) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Add photos", Modifier.weight(1f)) {
                    pickMany.launch(PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                PillButton("Add one file", Modifier.weight(1f), dark = false) { pickOne() }
            }

            SectionLabel("Title text + scene")
            Field(titleText, { titleText = it }, "Big title text (3-5 words)")
            Spacer(Modifier.height(10.dp))
            Field(scene, { scene = it },
                "Scene description (e.g. host shocked, holding the product, city behind)",
                singleLine = false, minLines = 2)
            SectionLabel("Style")
            ChipRow(YOUTUBE_THUMB_STYLES, style) { style = it }
        }

        if (mode == "AI Generate") {
            item(key = "yt-ai", contentType = "ai") {
                SectionLabel("AI prompt (auto-built — edit if you like)")
                Field(prompt, { prompt = it; promptEdited = true }, "Generation prompt",
                    singleLine = false, minLines = 5)
                Spacer(Modifier.height(8.dp))
                PillButton("Rebuild prompt from labels / title / scene",
                    Modifier.fillMaxWidth(), dark = false) {
                    prompt = buildYoutubeThumbnailPrompt(
                        elements.map { it.label }, titleText, scene, style)
                    promptEdited = false
                    toast("Prompt rebuilt")
                }
                Spacer(Modifier.height(10.dp))
                Text(when {
                    elements.isEmpty() ->
                        "No reference photos — the AI will invent the subject. " +
                            "Add photos above to keep your real face / product."
                    hasGemini ->
                        "Your ${elements.size} labelled photo(s) are sent as reference " +
                            "images to Gemini so the same people / product appear."
                    else ->
                        "Note: your OpenAI image key is text-only here, so reference " +
                            "photos cannot be sent — labels still guide the prompt. " +
                            "Add a Gemini key in Workspace to send the actual photos, " +
                            "or use Manual template to place them yourself."
                }, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                SectionLabel("Variations")
                ChipRow(listOf("2", "3", "4"), variations) { variations = it }
                Spacer(Modifier.height(14.dp))
                if (!hasImageKey) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("No image key saved", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Add a Google Gemini or OpenAI key in Workspace → AI " +
                            "providers, or switch to Manual template above. " +
                            "No fake images are shown.",
                            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                } else {
                    PillButton(
                        if (busy) "Generating…" else if (results.isEmpty())
                            "Generate thumbnails" else "Regenerate variations",
                        Modifier.fillMaxWidth()) { generate() }
                }
                if (busy) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = Ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(progress.ifBlank { "Working…" },
                            color = Muted, fontSize = 13.sp)
                    }
                }
            }
        } else {
            item(key = "yt-manual", contentType = "manual") {
                SectionLabel("Manual template — 16:9 canvas")
                Text("Drag elements on the canvas, tap one to select it, then set " +
                    "its size / position. Exports at exact 1280×720 PNG.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                // Canvas preview (mirrors renderManualYoutubeThumbnail).
                BoxWithConstraints(
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(when {
                            bgType == "Gradient" -> Brush.linearGradient(listOf(
                                Color((YT_GRADIENTS.firstOrNull { it.first == gradientName }
                                    ?: YT_GRADIENTS[0]).second.first),
                                Color((YT_GRADIENTS.firstOrNull { it.first == gradientName }
                                    ?: YT_GRADIENTS[0]).second.second)))
                            bgType == "Image" -> Brush.linearGradient(
                                listOf(Soft, Soft))
                            else -> Brush.linearGradient(
                                listOf(bgSwatch.color, bgSwatch.color))
                        })
                        .onSizeChanged { canvasSize = it }
                ) {
                    if (bgType == "Image" && !bgImageUri.isNullOrBlank()) {
                        AsyncImage(bgImageUri, "Background", Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop)
                    }
                    elements.forEach { el ->
                        val elW = maxWidth * 0.42f * el.scale
                        val elH = maxHeight * 0.84f * el.scale
                        AsyncImage(el.uri, el.label,
                            Modifier.size(elW, elH)
                                .offset(x = maxWidth * el.x - elW / 2,
                                    y = maxHeight * el.y - elH / 2)
                                .border(if (el.id == selectedId) 2.dp else 0.dp,
                                    if (el.id == selectedId) Ink else Color.Transparent,
                                    RoundedCornerShape(8.dp))
                                .clickable { selectedId = el.id }
                                .pointerInput(el.id) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        if (canvasSize.width > 0 && canvasSize.height > 0) {
                                            elements = elements.map {
                                                if (it.id == el.id) it.copy(
                                                    x = (it.x + drag.x / canvasSize.width)
                                                        .coerceIn(0f, 1f),
                                                    y = (it.y + drag.y / canvasSize.height)
                                                        .coerceIn(0f, 1f))
                                                else it
                                            }
                                            selectedId = el.id
                                        }
                                    }
                                },
                            contentScale = ContentScale.Fit)
                    }
                    if (titleText.isNotBlank()) {
                        val align = when (titlePosition) {
                            "Left" -> Alignment.CenterStart
                            "Bottom" -> Alignment.BottomCenter
                            else -> Alignment.Center
                        }
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = align) {
                            Text(titleText.trim(),
                                color = titleSwatch.color,
                                fontSize = (26f * titleScale).sp,
                                lineHeight = (28f * titleScale).sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = TextStyle(shadow = Shadow(
                                    color = if (titleStyle == "Minimal")
                                        Color.Black.copy(alpha = 0.6f) else Color.Transparent,
                                    blurRadius = 8f)),
                                modifier = if (titleStyle == "Highlight box")
                                    Modifier.background(
                                        if (titleSwatch.argb == 0xFF0B0B0BL)
                                            Color(0xFFFFD400) else Color(0xFF0B0B0B),
                                        RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                else Modifier)
                        }
                    }
                }
                val selected = elements.firstOrNull { it.id == selectedId }
                if (selected != null) {
                    SectionLabel("Selected: ${selected.label.ifBlank { "element" }}")
                    YtSlider("Size", selected.scale, 0.3f..1.8f) { v ->
                        elements = elements.map {
                            if (it.id == selected.id) it.copy(scale = v) else it }
                    }
                    YtSlider("Left / right", selected.x, 0f..1f) { v ->
                        elements = elements.map {
                            if (it.id == selected.id) it.copy(x = v) else it }
                    }
                    YtSlider("Up / down", selected.y, 0f..1f) { v ->
                        elements = elements.map {
                            if (it.id == selected.id) it.copy(y = v) else it }
                    }
                } else if (elements.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Tap an element on the canvas to resize / position it.",
                        color = Muted, fontSize = 13.sp)
                }
                SectionLabel("Background")
                ChipRow(listOf("Color", "Gradient", "Image"), bgType) { bgType = it }
                Spacer(Modifier.height(10.dp))
                when (bgType) {
                    "Gradient" -> ChipRow(YT_GRADIENTS.map { it.first }, gradientName) {
                        gradientName = it
                    }
                    "Image" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(if (bgImageUri == null) "Pick background image"
                            else "Change background image", Modifier.weight(1f)) { pickBg() }
                        if (bgImageUri != null) PillButton("Remove", Modifier.weight(1f),
                            dark = false) { bgImageUri = null }
                    }
                    else -> YtSwatchRow(YT_BG_SWATCHES, bgSwatch) { bgSwatch = it }
                }
                SectionLabel("Title style")
                ChipRow(YT_TITLE_STYLES, titleStyle) { titleStyle = it }
                Spacer(Modifier.height(10.dp))
                ChipRow(YT_TITLE_POSITIONS, titlePosition) { titlePosition = it }
                Spacer(Modifier.height(10.dp))
                YtSwatchRow(YT_TITLE_SWATCHES, titleSwatch) { titleSwatch = it }
                YtSlider("Title size", titleScale, 0.6f..1.5f) { titleScale = it }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (busy) "Working…" else "Download PNG",
                        Modifier.weight(1f)) { exportManual("download") }
                    PillButton("Save to Assets", Modifier.weight(1f), dark = false) {
                        exportManual("assets")
                    }
                }
                Spacer(Modifier.height(8.dp))
                PillButton("Share PNG", Modifier.fillMaxWidth(), dark = false) {
                    exportManual("share")
                }
            }
        }

        if (results.isNotEmpty()) {
            item(key = "yt-results-label", contentType = "label") {
                SectionLabel("Thumbnails — 1280×720 PNG")
            }
            items(results.size, key = { "yt-result-${results[it]}" },
                contentType = { "yt-result" }) { i ->
                val uri = results[i]
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    AsyncImage(uri, "YouTube thumbnail",
                        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Download PNG", Modifier.weight(1f)) {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    val bmp = decodeScaled(context, Uri.parse(uri), 1280)
                                        ?.let { cropResizeToYoutubeThumbnail(it) }
                                    bmp != null && downloadYtPng(context, bmp,
                                        "youtube-thumbnail-${System.currentTimeMillis()}.png")
                                }
                                toast(if (ok) "1280×720 PNG downloaded"
                                    else "Could not download PNG")
                            }
                        }
                        PillButton("Share", Modifier.weight(1f), dark = false) {
                            shareYtPng(context, uri)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Saved to Assets ✓", Modifier.weight(1f), dark = false) {
                            saveToAssets(uri); toast("In Assets ✓")
                        }
                        PillButton("Use in Composer", Modifier.weight(1f), dark = false) {
                            go(Sub.Composer(null, "", uri))
                        }
                    }
                }
            }
        }
        item(key = "yt-bottom", contentType = "spacer") { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun YtSlider(label: String, value: Float,
                     range: ClosedFloatingPointRange<Float>,
                     onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ink, fontSize = 13.sp, modifier = Modifier.width(110.dp))
        Slider(value.coerceIn(range.start, range.endInclusive), onChange,
            valueRange = range, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Ink, activeTrackColor = Ink,
                inactiveTrackColor = Color(0xFFE5E7EB)))
    }
}

@Composable
private fun YtSwatchRow(swatches: List<YtSwatch>, selected: YtSwatch,
                        onSelect: (YtSwatch) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        swatches.forEach { s ->
            Box(Modifier.size(40.dp).clip(CircleShape).background(s.color)
                .border(if (s == selected) 3.dp else 1.dp,
                    if (s == selected) Ink else Hairline, CircleShape)
                .clickable { onSelect(s) })
        }
    }
    Spacer(Modifier.height(6.dp))
    Text(selected.name, color = Muted, fontSize = 12.sp)
}

/** Exact-size check helper (export guard / tests of the constants). */
fun isYoutubeThumbnailSize(width: Int, height: Int): Boolean =
    width == YT_THUMB_WIDTH && height == YT_THUMB_HEIGHT &&
        (width * 9 == height * 16)

internal fun ytThumbFileName(now: Long): String =
    "youtube-thumbnail-${now.coerceAtLeast(0)}.png"

