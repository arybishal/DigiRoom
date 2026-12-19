package com.digitalroom.app

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Alpha-composite one ARGB pixel over an opaque background color. */
fun blendOver(fgArgb: Int, bgArgb: Int): Int {
    val a = (fgArgb ushr 24) and 0xFF
    if (a == 255) return fgArgb
    if (a == 0) return bgArgb or (0xFF shl 24)
    fun ch(fg: Int, bg: Int): Int = (fg * a + bg * (255 - a)) / 255
    val r = ch((fgArgb shr 16) and 0xFF, (bgArgb shr 16) and 0xFF)
    val g = ch((fgArgb shr 8) and 0xFF, (bgArgb shr 8) and 0xFF)
    val b = ch(fgArgb and 0xFF, bgArgb and 0xFF)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/** Foreground bitmap on a solid background (null bg = keep transparency). */
fun compositeOnBackground(fg: Bitmap, bgArgb: Int?): Bitmap {
    if (bgArgb == null) return fg
    val out = Bitmap.createBitmap(fg.width, fg.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(bgArgb)
    canvas.drawBitmap(fg, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
    return out
}

internal suspend fun segmentSubject(bitmap: Bitmap): Bitmap =
    suspendCancellableCoroutine { cont ->
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .enableForegroundConfidenceMask()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        segmenter.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val mask = result.foregroundConfidenceMask
                var maxConf = 0f
                if (mask != null) {
                    mask.rewind()
                    while (mask.hasRemaining()) {
                        val v = mask.get()
                        if (v > maxConf) maxConf = v
                    }
                }
                val fg = result.foregroundBitmap
                segmenter.close()
                when {
                    fg == null || maxConf < 0.5f -> cont.resumeWithException(
                        IllegalStateException(
                            "No clear subject found in this photo. Try a photo where the " +
                                "person, pet or product stands out from the background."))
                    else -> cont.resume(fg)
                }
            }
            .addOnFailureListener { e ->
                segmenter.close()
                cont.resumeWithException(e)
            }
    }

internal fun decodeScaled(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, opts) } ?: return null
    // EXIF rotation
    val rotation = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            when (androidx.exifinterface.media.ExifInterface(input).getAttributeInt(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL)) {
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    } catch (_: Exception) { 0f }
    if (rotation == 0f) return raw
    val matrix = android.graphics.Matrix().apply { postRotate(rotation) }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}

internal fun savePngToGallery(context: Context, bitmap: Bitmap, name: String): Boolean {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DigitalRoom")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = context.contentResolver.insert(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    context.contentResolver.openOutputStream(uri)?.use {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: return false
    if (Build.VERSION.SDK_INT >= 29) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
    }
    return true
}

@Composable
fun BgRemoverScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                    go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var foreground by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showBefore by remember { mutableStateOf(false) }
    // null = transparent; otherwise ARGB background
    var bgColor by remember { mutableStateOf<Int?>(null) }
    var bgName by remember { mutableStateOf("Transparent") }
    var selectedModel by remember { mutableStateOf(loadBgModelChoice(context)) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var cacheRefresh by remember { mutableStateOf(0) }

    fun process(uri: Uri) {
        busy = true; error = null; foreground = null; showBefore = false
        scope.launch {
            try {
                val bmp = withContext(Dispatchers.IO) { decodeScaled(context, uri) }
                    ?: throw IllegalStateException("Could not read that photo.")
                original = bmp
                val model = bgModelById(selectedModel)
                foreground = if (model == null) segmentSubject(bmp)
                    else withContext(Dispatchers.Default) { runBgModel(context, model, bmp) }
            } catch (e: Exception) {
                error = (e.message ?: "Background removal failed.") +
                    if (selectedModel == BG_QUICK)
                        "\nFirst use downloads a small on-device model via Google Play " +
                        "services — connect to the internet once, then it works offline."
                    else "\nTry the Quick model, or delete and re-download this model " +
                        "from Manage Cache if the file may be damaged."
            }
            busy = false
        }
    }
    fun downloadModel(model: BgModel) {
        if (downloadingId != null) return
        downloadingId = model.id; downloadProgress = 0f; error = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    downloadBgModel(context, model) { p ->
                        scope.launch(Dispatchers.Main) { downloadProgress = p }
                    }
                }
                selectedModel = model.id
                saveBgModelChoice(context, model.id)
                toast("${model.name} downloaded — selected")
            } catch (e: Exception) {
                error = e.message ?: "Model download failed."
            }
            downloadingId = null; cacheRefresh++
        }
    }
    val pick = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { sourceUri = uri; process(uri) }
    }
    fun resultBitmap(): Bitmap? = foreground?.let { compositeOnBackground(it, bgColor) }
    fun writeResultFile(dir: File): File? {
        val bmp = resultBitmap() ?: return null
        dir.mkdirs()
        val file = File(dir, "digitalroom-bg-${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    Screen("Background Remover", onBack = back) {
        Column(Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())) {
            Text("Remove a photo background on-device — no API key, no upload.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(16.dp))
            BgModelPicker(
                context = context,
                selectedId = selectedModel,
                downloadingId = downloadingId,
                downloadProgress = downloadProgress,
                refreshKey = cacheRefresh,
                onSelect = { id ->
                    selectedModel = id; saveBgModelChoice(context, id)
                    sourceUri?.let { if (foreground == null && !busy) process(it) }
                },
                onDownload = { downloadModel(it) },
                onDelete = { model ->
                    bgModelFile(context, model).delete()
                    if (selectedModel == model.id) {
                        selectedModel = BG_QUICK; saveBgModelChoice(context, BG_QUICK)
                    }
                    cacheRefresh++
                    toast("${model.name} deleted")
                })
            Spacer(Modifier.height(14.dp))
            PillButton(if (sourceUri == null) "Pick a photo" else "Pick another photo",
                Modifier.fillMaxWidth()) {
                pick.launch(PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            if (busy) {
                Spacer(Modifier.height(24.dp))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Ink)
                    Spacer(Modifier.height(10.dp))
                    Text("Removing background…", color = Muted, fontSize = 13.sp)
                }
            }
            error?.let { err ->
                Spacer(Modifier.height(16.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    Text("Could not remove background", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text(err, color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 8.dp))
                    PillButton("Retry", Modifier.fillMaxWidth(), dark = false) {
                        sourceUri?.let { process(it) } }
                }
            }
            val fg = foreground
            if (fg != null && !busy) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("After", !showBefore) { showBefore = false }
                    Chip("Before", showBefore) { showBefore = true }
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().aspectRatio(
                    fg.width.toFloat() / fg.height.toFloat().coerceAtLeast(1f))
                    .clip(RoundedCornerShape(24.dp))) {
                    if (showBefore) {
                        original?.let {
                            Image(it.asImageBitmap(), "Original photo",
                                Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    } else {
                        if (bgColor == null) {
                            // Checkerboard = transparency
                            ComposeCanvas(Modifier.fillMaxSize()) {
                                val cell = 28f
                                var y = 0f; var row = 0
                                while (y < size.height) {
                                    var x = 0f; var col = 0
                                    while (x < size.width) {
                                        drawRect(
                                            if ((row + col) % 2 == 0) Color(0xFFCCCCCC)
                                            else Color.White,
                                            Offset(x, y), Size(cell, cell))
                                        x += cell; col++
                                    }
                                    y += cell; row++
                                }
                            }
                        } else {
                            Box(Modifier.fillMaxSize().background(Color(bgColor!!)))
                        }
                        Image(fg.asImageBitmap(), "Background removed",
                            Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    }
                }
                SectionLabel("Background")
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Chip("Transparent", bgName == "Transparent") {
                        bgColor = null; bgName = "Transparent" }
                    listOf(
                        "White" to 0xFFFFFFFF.toInt(), "Black" to 0xFF0A0A0A.toInt(),
                        "Grey" to 0xFFF3F4F6.toInt(), "Sky" to 0xFF87CEEB.toInt(),
                        "Pink" to 0xFFFFC0CB.toInt(), "Red" to 0xFFE60023.toInt(),
                        "Blue" to 0xFF1877F2.toInt(), "Grey" to 0xFF888888.toInt()
                    ).forEach { (name, argb) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(44.dp).clip(CircleShape)
                                .background(Color(argb))
                                .clickable { bgColor = argb; bgName = name })
                            Text(name, fontSize = 11.sp,
                                fontWeight = if (bgName == name) FontWeight.Bold else FontWeight.Normal,
                                color = Ink)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                PillButton("Save PNG to gallery", Modifier.fillMaxWidth()) {
                    val bmp = resultBitmap() ?: return@PillButton
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            savePngToGallery(context, bmp,
                                "digitalroom-bg-${System.currentTimeMillis()}.png") }
                        toast(if (ok) "Saved to Pictures/DigitalRoom"
                              else "Save failed — try Share instead")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Share", Modifier.weight(1f), dark = false) {
                        val file = writeResultFile(File(context.cacheDir, "exports"))
                            ?: return@PillButton
                        val uri = FileProvider.getUriForFile(
                            context, "${context.packageName}.fileprovider", file)
                        context.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }, "Share image"))
                    }
                    PillButton("Save to Assets", Modifier.weight(1f), dark = false) {
                        val file = writeResultFile(File(context.filesDir, "bg-remover"))
                            ?: return@PillButton
                        val uri = FileProvider.getUriForFile(
                            context, "${context.packageName}.fileprovider", file)
                        update { it.copy(assets = listOf(
                            AssetItem(newId(), uri.toString(), "BG removed")) + it.assets) }
                        toast("Saved to Assets")
                    }
                }
                Spacer(Modifier.height(10.dp))
                PillButton("Use in Social Composer", Modifier.fillMaxWidth(), dark = false) {
                    val file = writeResultFile(File(context.filesDir, "bg-remover"))
                        ?: return@PillButton
                    val uri = FileProvider.getUriForFile(
                        context, "${context.packageName}.fileprovider", file)
                    go(Sub.Composer(null, "", uri.toString()))
                }
                Spacer(Modifier.height(20.dp))
            } else if (sourceUri != null && !busy && error == null) {
                Spacer(Modifier.height(16.dp))
                AsyncImage(sourceUri, "Selected photo",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Fit)
            }
        }
    }
}
