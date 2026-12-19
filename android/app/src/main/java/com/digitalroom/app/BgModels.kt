package com.digitalroom.app

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Downloadable on-device background-removal models (v0.8.1).
 * Sources verified Dec 2026:
 * - MODNet: Xenova/modnet (ZHKKKe/MODNet), Apache-2.0, quantized 6,632,188 B
 * - ORMBG: onnx-community/ormbg-ONNX (schirrmacher/ormbg), Apache-2.0, quantized ~42.3 MiB
 * - BEN2: onnx-community/BEN2-ONNX (PramaLLC/BEN2), MIT, fp16 ~208.9 MiB
 * Preprocessing from each repo's preprocessor_config.json.
 */
data class BgModel(
    val id: String, val name: String, val tag: String, val description: String,
    val sizeBytes: Long, val sizeLabel: String, val license: String,
    val url: String, val inputSize: Int,
    val mean: FloatArray, val std: FloatArray, val rangeNormalize: Boolean = false,
)

val BG_MODELS = listOf(
    BgModel("modnet", "MODNet", "PORTRAITS & PEOPLE (FASTEST)",
        "Trimap-free neural matting network (6.3 MB). Specially trained for human selfies, headshots, and hair strands.",
        6_632_188L, "~6.3 MB", "Apache 2.0",
        "https://huggingface.co/Xenova/modnet/resolve/main/onnx/model_quantized.onnx",
        512, floatArrayOf(0.5f, 0.5f, 0.5f), floatArrayOf(0.5f, 0.5f, 0.5f)),
    BgModel("ormbg", "ORMBG", "E-COMMERCE & PRODUCTS",
        "Open Remove Background Model (42 MB, Apache 2.0). Highly accurate dichotomous segmentation for retail, products, and objects.",
        44_315_205L, "~42.3 MB", "Apache 2.0",
        "https://huggingface.co/onnx-community/ormbg-ONNX/resolve/main/onnx/model_quantized.onnx",
        1024, floatArrayOf(0f, 0f, 0f), floatArrayOf(1f, 1f, 1f)),
    BgModel("ben2", "BEN2", "FINE BOUNDARY DETAIL",
        "Boundary-Aware Ensemble Network (209 MB, MIT License). Confidence-guided refinement for fine silhouettes and complex contours. Large download — needs a strong phone with plenty of free RAM.",
        219_000_000L, "~208.9 MB", "MIT",
        "https://huggingface.co/onnx-community/BEN2-ONNX/resolve/main/onnx/model_fp16.onnx",
        1024, floatArrayOf(0.485f, 0.456f, 0.406f), floatArrayOf(0.229f, 0.224f, 0.225f),
        rangeNormalize = true),
)

/** Default model before any download / after migration from the removed Quick option. */
const val BG_DEFAULT_MODEL_ID = "modnet"

fun bgModelById(id: String): BgModel? = BG_MODELS.firstOrNull { it.id == id }

fun bgModelsDir(context: Context): File = File(context.filesDir, "bg-models").apply { mkdirs() }
fun bgModelFile(context: Context, model: BgModel): File = File(bgModelsDir(context), "${model.id}.onnx")
fun bgModelDownloaded(context: Context, model: BgModel): Boolean {
    val f = bgModelFile(context, model)
    return f.exists() && f.length() > model.sizeBytes * 0.9
}
fun formatMb(bytes: Long): String =
    if (bytes <= 0) "0 MB" else String.format("%.1f MB", bytes / 1048576.0)

fun loadBgModelChoice(context: Context): String {
    val saved = context.getSharedPreferences("digiroom", Context.MODE_PRIVATE)
        .getString("bg_model", BG_DEFAULT_MODEL_ID)
    // Migrate the removed "quick" choice (and any unknown id) to the default model.
    return if (saved != null && bgModelById(saved) != null) saved else BG_DEFAULT_MODEL_ID
}

fun saveBgModelChoice(context: Context, id: String) {
    context.getSharedPreferences("digiroom", Context.MODE_PRIVATE)
        .edit().putString("bg_model", id).apply()
}

/** Blocking download with progress 0f..1f; call on IO dispatcher. */
fun downloadBgModel(context: Context, model: BgModel, onProgress: (Float) -> Unit) {
    val target = bgModelFile(context, model)
    val part = File(target.parentFile, "${model.id}.onnx.part")
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(model.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000; readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "DigitalRoom-Android")
        }
        if (conn.responseCode !in 200..299)
            throw IllegalStateException("Download failed (HTTP ${conn.responseCode}). Check your connection and try again.")
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: model.sizeBytes
        conn.inputStream.use { input ->
            part.outputStream().use { output ->
                val buf = ByteArray(128 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n); done += n
                    // Models come from a mutable branch URL; a wrong/huge
                    // response must not fill the phone's storage.
                    if (done > model.sizeBytes * 6 / 5 + 1024 * 1024)
                        throw IllegalStateException(
                            "Download stopped: file is larger than expected for ${model.name}.")
                    onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        if (part.length() < model.sizeBytes * 0.9)
            throw IllegalStateException("Download incomplete (${formatMb(part.length())} of ${model.sizeLabel}). Try again on a stable connection.")
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) throw IllegalStateException("Could not save the model file.")
        onProgress(1f)
    } catch (e: Exception) {
        part.delete()
        throw e
    } finally {
        conn?.disconnect()
    }
}

/** Normalize a raw mask: sigmoid if logits, optional min-max range normalize. */
fun normalizeMask(mask: FloatArray, rangeNormalize: Boolean): FloatArray {
    var mn = Float.MAX_VALUE; var mx = -Float.MAX_VALUE
    for (v in mask) { if (v < mn) mn = v; if (v > mx) mx = v }
    val out = FloatArray(mask.size)
    if (mn < -0.01f || mx > 1.01f) {
        for (i in mask.indices) out[i] = 1f / (1f + exp(-mask[i]))
        mn = out.min(); mx = out.max()
    } else {
        mask.copyInto(out)
    }
    if (rangeNormalize && mx > mn) {
        for (i in out.indices) out[i] = (out[i] - mn) / (mx - mn)
    }
    for (i in out.indices) out[i] = out[i].coerceIn(0f, 1f)
    return out
}

/** Apply a small mask to full-size ARGB pixels with bilinear sampling. */
fun applyMaskToPixels(pixels: IntArray, width: Int, height: Int,
                      mask: FloatArray, maskW: Int, maskH: Int): IntArray {
    val out = IntArray(pixels.size)
    for (y in 0 until height) {
        val my = if (height == 1) 0f else y.toFloat() * (maskH - 1) / (height - 1)
        val y0 = my.toInt().coerceIn(0, maskH - 1)
        val y1 = min(y0 + 1, maskH - 1)
        val fy = my - y0
        for (x in 0 until width) {
            val mx = if (width == 1) 0f else x.toFloat() * (maskW - 1) / (width - 1)
            val x0 = mx.toInt().coerceIn(0, maskW - 1)
            val x1 = min(x0 + 1, maskW - 1)
            val fx = mx - x0
            val top = mask[y0 * maskW + x0] * (1 - fx) + mask[y0 * maskW + x1] * fx
            val bot = mask[y1 * maskW + x0] * (1 - fx) + mask[y1 * maskW + x1] * fx
            val a = ((top * (1 - fy) + bot * fy).coerceIn(0f, 1f) * 255f).toInt()
            val i = y * width + x
            out[i] = (a shl 24) or (pixels[i] and 0x00FFFFFF)
        }
    }
    return out
}

private fun floatToHalfBits(f: Float): Short {
    val bits = java.lang.Float.floatToIntBits(f)
    val sign = (bits ushr 16) and 0x8000
    var exp = ((bits ushr 23) and 0xFF) - 112
    var frac = bits and 0x7FFFFF
    if (exp >= 31) return (sign or 0x7C00).toShort()
    if (exp <= 0) {
        if (exp < -10) return sign.toShort()
        frac = frac or 0x800000
        val shift = 14 - exp
        var half = frac ushr shift
        if ((frac shr (shift - 1)) and 1 == 1 && (half and 1 == 1 ||
                (frac and ((1 shl (shift - 1)) - 1)) != 0)) half++
        return (sign or half).toShort()
    }
    if ((frac and 0x1000) != 0 && ((frac and 0x0FFF) != 0 || (frac and 0x2000) != 0)) {
        frac += 0x2000
        if (frac >= 0x800000) { frac = 0; exp++ }
    }
    return (sign or (exp shl 10) or (frac ushr 13)).toShort()
}

private fun halfBitsToFloat(h: Short): Float {
    val bits = h.toInt() and 0xFFFF
    val sign = (bits and 0x8000) shl 16
    val exp = (bits ushr 10) and 0x1F
    var frac = bits and 0x3FF
    val out = when {
        exp == 0 -> {
            if (frac == 0) sign
            else {
                var e = -14
                while (frac and 0x400 == 0) { frac = frac shl 1; e-- }
                frac = frac and 0x3FF
                sign or ((e + 127) shl 23) or (frac shl 13)
            }
        }
        exp == 31 -> sign or 0x7F800000 or (frac shl 13)
        else -> sign or ((exp + 112) shl 23) or (frac shl 13)
    }
    return java.lang.Float.intBitsToFloat(out)
}

/** Run a downloaded ONNX model on [bitmap]; returns foreground with alpha. Blocking — IO dispatcher. */
fun runBgModel(context: Context, model: BgModel, bitmap: Bitmap): Bitmap {
    val file = bgModelFile(context, model)
    if (!bgModelDownloaded(context, model))
        throw IllegalStateException("${model.name} is not downloaded yet. Download it from the model list first.")
    val size = model.inputSize
    val resized = Bitmap.createScaledBitmap(bitmap, size, size, true)
    val pixels = IntArray(size * size)
    resized.getPixels(pixels, 0, size, 0, 0, size, size)
    val input = FloatArray(3 * size * size)
    for (i in pixels.indices) {
        val p = pixels[i]
        input[i] = (((p shr 16) and 0xFF) / 255f - model.mean[0]) / model.std[0]
        input[size * size + i] = (((p shr 8) and 0xFF) / 255f - model.mean[1]) / model.std[1]
        input[2 * size * size + i] = ((p and 0xFF) / 255f - model.mean[2]) / model.std[2]
    }
    val env = OrtEnvironment.getEnvironment()
    val options = OrtSession.SessionOptions().apply {
        setIntraOpNumThreads(max(2, Runtime.getRuntime().availableProcessors() / 2))
        setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
    }
    env.createSession(file.absolutePath, options).use { session ->
        val inputName = session.inputNames.first()
        val inputType = (session.inputInfo[inputName]?.info as? TensorInfo)?.type
        val shape = longArrayOf(1, 3, size.toLong(), size.toLong())
        val tensor = if (inputType == OnnxJavaType.FLOAT16) {
            val shorts = ShortArray(input.size) { floatToHalfBits(input[it]) }
            OnnxTensor.createTensor(env, ShortBuffer.wrap(shorts), shape, OnnxJavaType.FLOAT16)
        } else {
            OnnxTensor.createTensor(env, FloatBuffer.wrap(input), shape)
        }
        tensor.use {
            session.run(mapOf(inputName to it)).use { result ->
                val outTensor = result[0] as OnnxTensor
                val outShape = outTensor.info.shape
                val maskH = outShape[outShape.size - 2].toInt()
                val maskW = outShape[outShape.size - 1].toInt()
                val count = maskW * maskH
                val raw = FloatArray(count)
                if (outTensor.info.type == OnnxJavaType.FLOAT16) {
                    val sb = outTensor.shortBuffer
                    for (i in 0 until count) raw[i] = halfBitsToFloat(sb.get(i))
                } else {
                    val fb = outTensor.floatBuffer
                    for (i in 0 until count) raw[i] = fb.get(i)
                }
                val mask = normalizeMask(raw, model.rangeNormalize)
                if (mask.max() < 0.5f)
                    throw IllegalStateException("No clear subject found with ${model.name}. Try another model or a clearer photo.")
                val src = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(src, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                val outPixels = applyMaskToPixels(src, bitmap.width, bitmap.height, mask, maskW, maskH)
                return Bitmap.createBitmap(outPixels, bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            }
        }
    }
}

@Composable
fun BgModelPicker(
    context: Context,
    selectedId: String,
    downloadingId: String?,
    downloadProgress: Float,
    refreshKey: Int,
    onSelect: (String) -> Unit,
    onDownload: (BgModel) -> Unit,
    onDelete: (BgModel) -> Unit,
) {
    var showCache by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Select AI Background Removal Model", fontWeight = FontWeight.Bold,
                color = Ink, fontSize = 16.sp)
            Text("Choose a model for your image type. All models run 100% locally " +
                "on your device. Download once, then it works offline.",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Text(if (showCache) "Hide Cache" else "Manage Cache", color = Ink,
            fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(50))
                .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(50))
                .clickable { showCache = !showCache }
                .padding(horizontal = 12.dp, vertical = 8.dp))
    }
    Spacer(Modifier.height(12.dp))

    BG_MODELS.forEach { model ->
        val downloaded = remember(refreshKey, downloadingId) { bgModelDownloaded(context, model) }
        val cacheBytes = remember(refreshKey, downloadingId) {
            bgModelFile(context, model).let { if (it.exists()) it.length() else 0L } }
        ModelCard(
            name = model.name, tag = model.tag, description = model.description,
            sizeLabel = model.sizeLabel, license = model.license,
            selected = selectedId == model.id, downloaded = downloaded,
            downloading = downloadingId == model.id, progress = downloadProgress,
            onClick = { if (downloaded) onSelect(model.id) },
            onDownload = if (downloaded) null else ({ onDownload(model) }),
            onDelete = if (downloaded) ({ onDelete(model) }) else null,
            showCache = showCache, cacheBytes = cacheBytes)
        Spacer(Modifier.height(10.dp))
    }
    if (showCache) {
        val total = remember(refreshKey, downloadingId) {
            BG_MODELS.sumOf { bgModelFile(context, it).let { f -> if (f.exists()) f.length() else 0L } } }
        Text("Downloaded models use ${formatMb(total)} of app storage. " +
            "Deleting a model frees space; you can download it again anytime.",
            color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun ModelCard(
    name: String, tag: String, description: String, sizeLabel: String, license: String,
    selected: Boolean, downloaded: Boolean, downloading: Boolean, progress: Float,
    onClick: () -> Unit, onDownload: (() -> Unit)?, onDelete: (() -> Unit)?,
    showCache: Boolean, cacheBytes: Long,
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Card)
            .border(if (selected) 2.dp else 1.dp,
                if (selected) Ink else Hairline, RoundedCornerShape(20.dp))
            .clickable(enabled = downloaded && !downloading) { onClick() }
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp)
            Spacer(Modifier.width(8.dp))
            Text(tag, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(Soft)
                    .padding(horizontal = 8.dp, vertical = 4.dp))
            Spacer(Modifier.weight(1f))
            if (selected) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(Ink),
                    contentAlignment = Alignment.Center) {
                    Text("✓", color = OnAccent, fontSize = 14.sp,
                        fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(description, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Artifact: $sizeLabel", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(license, color = Muted, fontSize = 12.sp)
        }
        if (downloading) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(progress = { progress }, color = Ink,
                trackColor = Soft, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text("Downloading… ${(progress * 100).toInt()}% — keep the app open.",
                color = Muted, fontSize = 12.sp)
        } else if (!downloaded && onDownload != null) {
            Spacer(Modifier.height(12.dp))
            PillButton("Download $sizeLabel", Modifier.fillMaxWidth()) { onDownload() }
        } else if (downloaded && !selected) {
            Spacer(Modifier.height(10.dp))
            Text("Downloaded — tap to use this model", color = Ink,
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        if (showCache && onDelete != null) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("On device: ${formatMb(cacheBytes)}", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text("Delete", color = Color(0xFFB91C1C), fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .clickable { onDelete() }
                        .padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
    }
}
