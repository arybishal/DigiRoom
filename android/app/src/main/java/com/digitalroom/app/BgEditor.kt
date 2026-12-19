package com.digitalroom.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ---------- Background choices ----------

sealed interface EditorBackground {
    val label: String
    data object Transparent : EditorBackground { override val label = "Transparent" }
    data class Solid(override val label: String, val argb: Int) : EditorBackground
    data class Gradient(override val label: String, val top: Int, val bottom: Int) :
        EditorBackground
    data class AiScene(override val label: String, val bitmap: Bitmap) : EditorBackground
}

val BG_SOLID_PRESETS = listOf(
    EditorBackground.Solid("E-commerce White", 0xFFFFFFFF.toInt()),
    EditorBackground.Solid("Soft Grey", 0xFFF3F4F6.toInt()),
    EditorBackground.Solid("Warm Beige", 0xFFF5EFE6.toInt()),
    EditorBackground.Solid("Black", 0xFF111111.toInt()),
)
val BG_GRADIENT_PRESETS = listOf(
    EditorBackground.Gradient("Studio Grey", 0xFFFFFFFF.toInt(), 0xFFD1D5DB.toInt()),
    EditorBackground.Gradient("Soft Blue", 0xFFEFF6FF.toInt(), 0xFFBFDBFE.toInt()),
    EditorBackground.Gradient("Blush", 0xFFFFF1F2.toInt(), 0xFFFECDD3.toInt()),
    EditorBackground.Gradient("Mint", 0xFFECFDF5.toInt(), 0xFFA7F3D0.toInt()),
    EditorBackground.Gradient("Warm Sunset", 0xFFFFFBEB.toInt(), 0xFFFDE68A.toInt()),
    EditorBackground.Gradient("Charcoal", 0xFF374151.toInt(), 0xFF111111.toInt()),
)
val BG_CUSTOM_COLORS = listOf(
    0xFFFFFFFF, 0xFFF3F4F6, 0xFFE5E7EB, 0xFF111111, 0xFF87CEEB, 0xFF1877F2,
    0xFFFFC0CB, 0xFFE60023, 0xFFF59E0B, 0xFF10B981, 0xFF8B5CF6, 0xFFEC4899,
).map { it.toInt() }

/** Scene chips -> internal prompt (user can edit before generating). */
val AI_BG_SCENES: Map<String, String> = linkedMapOf(
    "Studio" to "Clean professional photo studio background, soft seamless backdrop, " +
        "gentle floor reflection, soft diffused lighting, empty scene",
    "Office" to "Modern bright office interior background, blurred desks and windows, " +
        "natural daylight, empty scene",
    "Outdoor" to "Bright outdoor park background, soft green bokeh, sunny daylight, empty scene",
    "Cafe" to "Cozy cafe interior background, warm wooden tables, soft window light, " +
        "shallow depth of field, empty scene",
    "Luxury" to "Luxury marble and gold interior background, elegant soft spotlight, empty scene",
    "Nature" to "Serene nature background, mountains and soft sky, golden hour light, empty scene",
    "Custom" to "",
)

fun aiBackgroundPrompt(scene: String, editedPrompt: String): String {
    val base = editedPrompt.trim().ifBlank { AI_BG_SCENES[scene].orEmpty() }
    return "$base. Empty background only: no people, no product, no objects in the center, " +
        "no text, no watermark. Leave clear space in the middle for the subject. " +
        "Photorealistic, high quality."
}

// ---------- Realistic shadow ----------

enum class ShadowStyle { Contact, Floor, Drop }

data class ShadowSettings(
    val enabled: Boolean = false,
    val style: ShadowStyle = ShadowStyle.Contact,
    val intensity: Float = 0.35f,   // 0..1 darkness
    val softness: Float = 0.6f,     // 0..1 blur amount
    val offsetX: Float = 0f,        // -1..1, fraction of subject width / 4
    val offsetY: Float = 0.15f,     // -1..1
)

/** Bounding box of non-transparent pixels, or null if fully transparent. */
fun alphaBounds(fg: Bitmap): RectF? {
    val w = fg.width; val h = fg.height
    val pixels = IntArray(w * h)
    fg.getPixels(pixels, 0, w, 0, 0, w, h)
    var left = w; var top = h; var right = -1; var bottom = -1
    for (y in 0 until h) for (x in 0 until w) {
        if ((pixels[y * w + x] ushr 24) > 8) {
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
    }
    if (right < 0) return null
    return RectF(left.toFloat(), top.toFloat(), (right + 1).toFloat(), (bottom + 1).toFloat())
}

/** Separable box blur on an alpha plane (pure, unit-testable). */
fun boxBlurAlpha(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
    if (radius < 1) return src.copyOf()
    val tmp = FloatArray(w * h)
    val out = FloatArray(w * h)
    for (y in 0 until h) {
        var acc = 0f
        for (x in -radius..radius) acc += src[y * w + x.coerceIn(0, w - 1)]
        for (x in 0 until w) {
            tmp[y * w + x] = acc / (2 * radius + 1)
            acc += src[y * w + (x + radius + 1).coerceAtMost(w - 1)] -
                src[y * w + (x - radius).coerceAtLeast(0)]
        }
    }
    for (x in 0 until w) {
        var acc = 0f
        for (y in -radius..radius) acc += tmp[y.coerceIn(0, h - 1) * w + x]
        for (y in 0 until h) {
            out[y * w + x] = acc / (2 * radius + 1)
            acc += tmp[(y + radius + 1).coerceAtMost(h - 1) * w + x] -
                tmp[(y - radius).coerceAtLeast(0) * w + x]
        }
    }
    return out
}

/**
 * Black silhouette of the subject alpha, blurred. Built at reduced resolution
 * (max 512px) then upscaled on draw, which adds natural softness and keeps
 * slider updates fast. Alpha scaled by [ShadowSettings.intensity].
 */
fun shadowBitmap(fg: Bitmap, s: ShadowSettings): Bitmap {
    val scale = min(1f, 512f / max(fg.width, fg.height))
    val w = max(1, (fg.width * scale).roundToInt())
    val h = max(1, (fg.height * scale).roundToInt())
    val small = if (scale < 1f) Bitmap.createScaledBitmap(fg, w, h, true) else fg
    val pixels = IntArray(w * h)
    small.getPixels(pixels, 0, w, 0, 0, w, h)
    var alpha = FloatArray(w * h) { ((pixels[it] ushr 24) and 0xFF) / 255f }
    val radius = (s.softness.coerceIn(0f, 1f) * min(w, h) * 0.06f).roundToInt()
    // Two passes approximate a gaussian falloff.
    alpha = boxBlurAlpha(alpha, w, h, radius)
    alpha = boxBlurAlpha(alpha, w, h, radius)
    val intensity = s.intensity.coerceIn(0f, 1f)
    val outPixels = IntArray(w * h) {
        val a = (alpha[it] * intensity * 255f).roundToInt().coerceIn(0, 255)
        (a shl 24) // black with shadow alpha
    }
    return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
}

enum class ExportAspect(val label: String, val ratio: Float?) {
    Original("Original", null), Square("1:1", 1f), Portrait("4:5", 0.8f), Story("9:16", 9f / 16f)
}

// ---------- Persisted editor state (Assets re-edit, v0.9.2) ----------
// Compact "bg|shadow|aspect" string stored on the asset so reopening the
// editor restores background + realistic shadow. AI-scene backgrounds
// hold a Bitmap that cannot persist, so they encode as ai:<label> and
// decode to Transparent (user regenerates the scene).
fun encodeBgEditState(background: EditorBackground, shadow: ShadowSettings,
                      aspect: ExportAspect): String {
    val bg = when (background) {
        is EditorBackground.Transparent -> "transparent"
        is EditorBackground.Solid -> "solid:${background.argb}:${background.label}"
        is EditorBackground.Gradient ->
            "gradient:${background.top}:${background.bottom}:${background.label}"
        is EditorBackground.AiScene -> "ai:${background.label}"
    }
    val sh = listOf(shadow.enabled, shadow.style.name, shadow.intensity,
        shadow.softness, shadow.offsetX, shadow.offsetY).joinToString(",")
    return "$bg|$sh|${aspect.name}"
}

data class BgEditState(val background: EditorBackground,
                       val shadow: ShadowSettings, val aspect: ExportAspect)

fun decodeBgEditState(text: String): BgEditState {
    val parts = text.split("|")
    val background: EditorBackground = when {
        parts.isEmpty() || parts[0] == "transparent" || parts[0].startsWith("ai:") ->
            EditorBackground.Transparent
        parts[0].startsWith("solid:") -> {
            val f = parts[0].split(":", limit = 3)
            val argb = f.getOrNull(1)?.toIntOrNull()
            if (argb == null) EditorBackground.Transparent
            else EditorBackground.Solid(f.getOrNull(2)?.ifBlank { "Custom" } ?: "Custom", argb)
        }
        parts[0].startsWith("gradient:") -> {
            val f = parts[0].split(":", limit = 4)
            val top = f.getOrNull(1)?.toIntOrNull(); val bottom = f.getOrNull(2)?.toIntOrNull()
            if (top == null || bottom == null) EditorBackground.Transparent
            else EditorBackground.Gradient(
                f.getOrNull(3)?.ifBlank { "Gradient" } ?: "Gradient", top, bottom)
        }
        else -> EditorBackground.Transparent
    }
    val sf = parts.getOrNull(1)?.split(",").orEmpty()
    fun f(i: Int, def: Float) = sf.getOrNull(i)?.toFloatOrNull() ?: def
    val shadow = ShadowSettings(
        enabled = sf.getOrNull(0)?.toBoolean() ?: false,
        style = ShadowStyle.entries.firstOrNull { it.name == sf.getOrNull(1) }
            ?: ShadowStyle.Contact,
        intensity = f(2, 0.35f).coerceIn(0f, 1f),
        softness = f(3, 0.6f).coerceIn(0f, 1f),
        offsetX = f(4, 0f).coerceIn(-1f, 1f),
        offsetY = f(5, 0.15f).coerceIn(-1f, 1f))
    val aspect = ExportAspect.entries.firstOrNull { it.name == parts.getOrNull(2) }
        ?: ExportAspect.Original
    return BgEditState(background, shadow, aspect)
}

/**
 * Final composite: background -> realistic shadow -> subject.
 * [aspect] pads the canvas (background fills the pad) for listing/social sizes.
 */
fun compositeEditor(
    fg: Bitmap,
    background: EditorBackground,
    shadow: ShadowSettings,
    aspect: ExportAspect = ExportAspect.Original,
): Bitmap {
    val ratio = aspect.ratio
    val canvasW: Int; val canvasH: Int
    if (ratio == null) {
        canvasW = fg.width; canvasH = fg.height
    } else if (fg.width / fg.height.toFloat() > ratio) {
        canvasW = fg.width; canvasH = (fg.width / ratio).roundToInt()
    } else {
        canvasH = fg.height; canvasW = (fg.height * ratio).roundToInt()
    }
    val out = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    when (background) {
        is EditorBackground.Transparent -> Unit
        is EditorBackground.Solid -> canvas.drawColor(background.argb)
        is EditorBackground.Gradient -> canvas.drawRect(
            0f, 0f, canvasW.toFloat(), canvasH.toFloat(),
            Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, canvasH.toFloat(),
                    background.top, background.bottom, Shader.TileMode.CLAMP)
            })
        is EditorBackground.AiScene -> {
            val bg = background.bitmap
            val cover = max(canvasW / bg.width.toFloat(), canvasH / bg.height.toFloat())
            val bw = bg.width * cover; val bh = bg.height * cover
            canvas.drawBitmap(bg, null, RectF(
                (canvasW - bw) / 2, (canvasH - bh) / 2,
                (canvasW + bw) / 2, (canvasH + bh) / 2), paint)
        }
    }
    // Subject placement: full-bleed for Original, padded for export aspects.
    val fit = if (ratio == null) 1f else 0.92f
    val subScale = min(canvasW * fit / fg.width, canvasH * fit / fg.height)
    val subW = fg.width * subScale; val subH = fg.height * subScale
    val subLeft = (canvasW - subW) / 2; val subTop = (canvasH - subH) / 2
    val subjectRect = RectF(subLeft, subTop, subLeft + subW, subTop + subH)

    if (shadow.enabled) {
        val bounds = alphaBounds(fg)
        if (bounds != null) {
            val shadowBmp = shadowBitmap(fg, shadow)
            // Subject bbox in canvas coordinates.
            val bx = subLeft + bounds.left * subScale
            val by = subTop + bounds.top * subScale
            val bw = bounds.width() * subScale
            val bh = bounds.height() * subScale
            val offX = shadow.offsetX.coerceIn(-1f, 1f) * bw * 0.25f
            val offY = shadow.offsetY.coerceIn(-1f, 1f) * bh * 0.1f
            val dest: RectF = when (shadow.style) {
                // Full silhouette behind subject, offset like a drop shadow.
                ShadowStyle.Drop -> RectF(
                    subjectRect.left + offX, subjectRect.top + bh * 0.02f + offY,
                    subjectRect.right + offX, subjectRect.bottom + bh * 0.02f + offY)
                // Silhouette squashed onto the floor at the subject's base.
                ShadowStyle.Floor -> {
                    val sh = bh * 0.30f
                    RectF(bx + offX - bw * 0.04f, by + bh - sh * 0.35f + offY,
                        bx + bw + offX + bw * 0.04f, by + bh + sh * 0.65f + offY)
                }
                // Tight soft pool right under the subject (product listings).
                ShadowStyle.Contact -> {
                    val sh = bh * 0.12f
                    RectF(bx + offX - bw * 0.06f, by + bh - sh * 0.55f + offY,
                        bx + bw + offX + bw * 0.06f, by + bh + sh * 0.45f + offY)
                }
            }
            // For floor/contact, crop shadow source to the subject bbox so the
            // silhouette maps onto the base instead of the whole frame.
            if (shadow.style == ShadowStyle.Drop) {
                canvas.drawBitmap(shadowBmp, null, dest, paint)
            } else {
                val sx = shadowBmp.width / fg.width.toFloat()
                val sy = shadowBmp.height / fg.height.toFloat()
                val src = android.graphics.Rect(
                    (bounds.left * sx).toInt(), (bounds.top * sy).toInt(),
                    (bounds.right * sx).toInt().coerceAtLeast(1),
                    (bounds.bottom * sy).toInt().coerceAtLeast(1))
                canvas.drawBitmap(shadowBmp, src, dest, paint)
            }
        }
    }
    canvas.drawBitmap(fg, null, subjectRect, paint)
    return out
}

// ---------- Editor UI ----------

@Composable
fun BgEditorSection(
    d: AppData,
    foreground: Bitmap,
    original: Bitmap?,
    onComposite: (Bitmap) -> Unit,
    toast: (String) -> Unit,
    // Re-edit from Assets: restore saved background/shadow/aspect and
    // report every change so the caller can persist it on the asset.
    initialEditState: String = "",
    onEditState: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val initial = remember(foreground, initialEditState) {
        decodeBgEditState(initialEditState) }
    var background by remember(foreground) {
        mutableStateOf<EditorBackground>(initial.background) }
    var shadow by remember(foreground) { mutableStateOf(initial.shadow) }
    var aspect by remember(foreground) { mutableStateOf(initial.aspect) }
    LaunchedEffect(background, shadow, aspect) {
        onEditState(encodeBgEditState(background, shadow, aspect)) }
    var showBefore by remember(foreground) { mutableStateOf(false) }
    var scene by remember { mutableStateOf("Studio") }
    var scenePrompt by remember { mutableStateOf(AI_BG_SCENES["Studio"].orEmpty()) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var customHex by remember { mutableStateOf("") }

    val composite by produceState<Bitmap?>(null, foreground, background, shadow, aspect) {
        value = withContext(Dispatchers.Default) {
            compositeEditor(foreground, background, shadow, aspect) }
    }
    LaunchedEffect(composite) { composite?.let(onComposite) }

    fun applyEcommerce() {
        background = BG_SOLID_PRESETS.first() // E-commerce White
        shadow = ShadowSettings(enabled = true, style = ShadowStyle.Contact,
            intensity = 0.32f, softness = 0.65f, offsetX = 0f, offsetY = 0.1f)
        aspect = ExportAspect.Square
        toast("E-commerce mode: white background + soft shadow, 1:1")
    }

    SectionLabel("Editor")
    PillButton("E-commerce mode — white + shadow, 1:1", Modifier.fillMaxWidth()) {
        applyEcommerce() }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("After", !showBefore) { showBefore = false }
        Chip("Before", showBefore) { showBefore = true }
    }
    Spacer(Modifier.height(12.dp))
    val preview = composite
    Box(
        Modifier.fillMaxWidth()
            .aspectRatio(
                (preview?.width ?: foreground.width).toFloat() /
                    (preview?.height ?: foreground.height).toFloat().coerceAtLeast(1f))
            .clip(RoundedCornerShape(24.dp))
            .background(Soft),
        contentAlignment = Alignment.Center,
    ) {
        when {
            showBefore && original != null -> Image(
                original.asImageBitmap(), "Original photo",
                Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            preview != null -> {
                if (background is EditorBackground.Transparent) Checkerboard()
                Image(preview.asImageBitmap(), "Edited image",
                    Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            else -> CircularProgressIndicator(color = Ink)
        }
    }

    SectionLabel("Background")
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val sel = background is EditorBackground.Transparent
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                .border(if (sel) 2.dp else 1.dp, if (sel) Ink else Color(0xFFE5E7EB),
                    RoundedCornerShape(16.dp))
                .clickable { background = EditorBackground.Transparent }) {
                CheckerSwatch(Modifier.fillMaxSize())
                SwatchSubjectMark(Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(4.dp))
            Text("Transparent", fontSize = 11.sp, color = Ink,
                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
        }
        BG_SOLID_PRESETS.forEach { preset ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                    .background(Color(preset.argb))
                    .border(if (background == preset) 2.dp else 1.dp,
                        if (background == preset) Ink else Color(0xFFE5E7EB),
                        RoundedCornerShape(16.dp))
                    .clickable { background = preset }) {
                    SwatchSubjectMark(Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(4.dp))
                Text(preset.label, fontSize = 11.sp, color = Ink,
                    fontWeight = if (background == preset) FontWeight.Bold
                                 else FontWeight.Normal)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text("Studio gradients", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 13.sp)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BG_GRADIENT_PRESETS.forEach { preset ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(
                        listOf(Color(preset.top), Color(preset.bottom))))
                    .border(if (background == preset) 2.dp else 1.dp,
                        if (background == preset) Ink else Color(0xFFE5E7EB),
                        RoundedCornerShape(16.dp))
                    .clickable { background = preset }) {
                    SwatchSubjectMark(Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(4.dp))
                Text(preset.label, fontSize = 11.sp, color = Ink,
                    fontWeight = if (background == preset) FontWeight.Bold
                                 else FontWeight.Normal)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text("Custom color", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 13.sp)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        BG_CUSTOM_COLORS.forEach { argb ->
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color(argb))
                .border(1.dp, Color(0xFFE5E7EB), CircleShape)
                .clickable { background = EditorBackground.Solid("Custom", argb) })
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            Field(customHex, { customHex = it }, "Hex color, e.g. #F5EFE6")
        }
        PillButton("Apply", Modifier, dark = false) {
            val hex = customHex.trim().removePrefix("#")
            val parsed = hex.toLongOrNull(16)
            if (parsed != null && hex.length == 6) {
                background = EditorBackground.Solid("Custom",
                    (0xFF000000L or parsed).toInt())
            } else toast("Enter a 6-digit hex color, e.g. #F5EFE6")
        }
    }

    SectionLabel("AI background")
    Text("Pick a scene — the prompt is written for you and stays editable. " +
        "Uses your Gemini/OpenAI key from Workspace.",
        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    Spacer(Modifier.height(10.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AI_BG_SCENES.keys.forEach { name ->
            BgSceneThumb(name, scene == name) {
                scene = name
                if (name != "Custom") scenePrompt = AI_BG_SCENES[name].orEmpty()
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Field(scenePrompt, { scenePrompt = it }, "Background prompt (editable)",
        singleLine = false, minLines = 2)
    Spacer(Modifier.height(10.dp))
    val hasImageKey = !d.apiKeys["Google Gemini"].isNullOrBlank() ||
        !d.apiKeys["OpenAI"].isNullOrBlank()
    if (!hasImageKey) {
        CardBox(Modifier.fillMaxWidth()) {
            Text("No image API key saved", fontWeight = FontWeight.SemiBold, color = Ink)
            Text("Add a Google Gemini or OpenAI key in Workspace → AI providers, " +
                "then generate an AI background here.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
    }
    PillButton(
        if (aiBusy) "Generating background…" else "Generate AI background",
        Modifier.fillMaxWidth()) {
        if (aiBusy) return@PillButton
        if (scenePrompt.isBlank()) {
            aiError = "Describe the background first, or pick a scene above."
            return@PillButton
        }
        aiBusy = true; aiError = null
        scope.launch {
            when (val r = Ai.generateImage(
                aiBackgroundPrompt(scene, scenePrompt),
                d.apiKeys, d.defaultTextProvider, "1:1")) {
                is Ai.Result.Ok -> {
                    val bmp = withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(r.value.bytes, 0, r.value.bytes.size) }
                    if (bmp != null) {
                        background = EditorBackground.AiScene("AI · $scene", bmp)
                        toast("AI background ready")
                    } else aiError = "AI background could not be read. Try again."
                }
                is Ai.Result.Err -> aiError = r.message
            }
            aiBusy = false
        }
    }
    aiError?.let { err ->
        Spacer(Modifier.height(10.dp))
        Text(err, color = Color(0xFFB91C1C), fontSize = 13.sp, lineHeight = 18.sp)
    }
    if (background is EditorBackground.AiScene) {
        Spacer(Modifier.height(8.dp))
        Text("Current background: ${(background as EditorBackground.AiScene).label}. " +
            "Generate again for a new variation.",
            color = Muted, fontSize = 12.sp)
    }

    SectionLabel("Realistic shadow")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Create realistic shadow", fontWeight = FontWeight.SemiBold, color = Ink)
            Text("Generated from the subject shape — grounds it on any background.",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Switch(shadow.enabled, { shadow = shadow.copy(enabled = it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = Ink,
                uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFFD1D5DB)))
    }
    if (shadow.enabled) {
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Contact", shadow.style == ShadowStyle.Contact) {
                shadow = shadow.copy(style = ShadowStyle.Contact) }
            Chip("Floor", shadow.style == ShadowStyle.Floor) {
                shadow = shadow.copy(style = ShadowStyle.Floor) }
            Chip("Drop", shadow.style == ShadowStyle.Drop) {
                shadow = shadow.copy(style = ShadowStyle.Drop) }
        }
        ShadowSlider("Intensity", shadow.intensity) {
            shadow = shadow.copy(intensity = it) }
        ShadowSlider("Softness", shadow.softness) {
            shadow = shadow.copy(softness = it) }
        ShadowSlider("Offset left / right", (shadow.offsetX + 1f) / 2f) {
            shadow = shadow.copy(offsetX = it * 2f - 1f) }
        ShadowSlider("Offset up / down", (shadow.offsetY + 1f) / 2f) {
            shadow = shadow.copy(offsetY = it * 2f - 1f) }
    }

    SectionLabel("Export size")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExportAspect.entries.forEach { option ->
            Chip(option.label, aspect == option) { aspect = option } }
    }
}

@Composable
private fun ShadowSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ink, fontSize = 13.sp, modifier = Modifier.width(130.dp))
        Slider(value.coerceIn(0f, 1f), onChange, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Ink, activeTrackColor = Ink,
                inactiveTrackColor = Color(0xFFE5E7EB)))
    }
}

@Composable
private fun Checkerboard() {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val cell = 28f
        var y = 0f; var row = 0
        while (y < size.height) {
            var x = 0f; var col = 0
            while (x < size.width) {
                drawRect(
                    if ((row + col) % 2 == 0) Color(0xFFCCCCCC) else Color.White,
                    androidx.compose.ui.geometry.Offset(x, y),
                    androidx.compose.ui.geometry.Size(cell, cell))
                x += cell; col++
            }
            y += cell; row++
        }
    }
}
