package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// v0.9.1 Bulk Background Remover: many photos, one chosen model +
// background/shadow/e-commerce preset applied to all, sequential queue
// with per-photo + overall progress, cancel, per-item save/share,
// Save All (gallery + Assets) and ZIP export. Per-item errors (incl.
// OOM) are reported honestly and the queue continues.
// =====================================================================

enum class BulkStatus { Waiting, Processing, Done, Failed, Cancelled }

data class BulkItem(
    val uri: String,
    val status: BulkStatus = BulkStatus.Waiting,
    val resultPath: String? = null,
    val error: String? = null,
    // Alpha cutout file:// uri kept on the auto-saved asset for re-edit.
    val cutoutUri: String? = null
)

private data class BulkOutput(val file: File, val cutoutUri: String,
                              val width: Int, val height: Int)

/** ZIP entry name, zero-padded so files sort in queue order. Pure/tested. */
fun bulkZipEntryName(index: Int, total: Int): String {
    val width = maxOf(2, total.toString().length)
    return "digitalroom-bg-${(index + 1).toString().padStart(width, '0')}.png"
}

/** Overall progress 0f..1f from finished (done+failed+cancelled) count. */
fun bulkProgress(items: List<BulkItem>): Float =
    if (items.isEmpty()) 0f
    else items.count { it.status == BulkStatus.Done ||
        it.status == BulkStatus.Failed || it.status == BulkStatus.Cancelled }
        .toFloat() / items.size

/** Index of next item to process, or -1 when the queue is finished. */
fun nextBulkIndex(items: List<BulkItem>): Int =
    items.indexOfFirst { it.status == BulkStatus.Waiting }

/** Mark every not-yet-finished item cancelled (pure queue transition). */
fun cancelBulkQueue(items: List<BulkItem>): List<BulkItem> = items.map {
    if (it.status == BulkStatus.Waiting || it.status == BulkStatus.Processing)
        it.copy(status = BulkStatus.Cancelled) else it
}

val BULK_PRESETS = listOf("Transparent", "E-commerce", "White", "Soft Grey",
    "Studio Grey", "Black")

/** Preset -> (background, shadow, aspect) applied to every photo. */
fun bulkPresetSettings(preset: String, shadowOn: Boolean):
        Triple<EditorBackground, ShadowSettings, ExportAspect> = when (preset) {
    "E-commerce" -> Triple(BG_SOLID_PRESETS[0],
        ShadowSettings(enabled = true, style = ShadowStyle.Contact), ExportAspect.Square)
    "White" -> Triple(BG_SOLID_PRESETS[0],
        ShadowSettings(enabled = shadowOn), ExportAspect.Original)
    "Soft Grey" -> Triple(BG_SOLID_PRESETS[1],
        ShadowSettings(enabled = shadowOn), ExportAspect.Original)
    "Studio Grey" -> Triple(BG_GRADIENT_PRESETS[0],
        ShadowSettings(enabled = shadowOn), ExportAspect.Original)
    "Black" -> Triple(BG_SOLID_PRESETS[3],
        ShadowSettings(enabled = false), ExportAspect.Original)
    else -> Triple(EditorBackground.Transparent,
        ShadowSettings(enabled = false), ExportAspect.Original)
}

/** Write PNG files into one ZIP. Returns the zip file. */
fun writeBulkZip(context: Context, files: List<File>): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val zip = File(dir, "digitalroom-bg-bulk-${System.currentTimeMillis()}.zip")
    ZipOutputStream(FileOutputStream(zip)).use { out ->
        files.forEachIndexed { i, file ->
            out.putNextEntry(ZipEntry(bulkZipEntryName(i, files.size)))
            file.inputStream().use { it.copyTo(out) }
            out.closeEntry()
        }
    }
    return zip
}

@Composable
fun BulkBgSection(d: AppData, update: ((AppData) -> AppData) -> Unit,
                  selectedModel: String, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<BulkItem>>(emptyList()) }
    var preset by remember { mutableStateOf("E-commerce") }
    var shadowOn by remember { mutableStateOf(true) }
    var job by remember { mutableStateOf<Job?>(null) }
    val running = job?.isActive == true
    val model = bgModelById(selectedModel) ?: bgModelById(BG_DEFAULT_MODEL_ID)!!
    val doneFiles = items.filter { it.status == BulkStatus.Done }
        .mapNotNull { it.resultPath?.let { p -> File(p) } }
        .filter { it.exists() }

    val pickMany = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty()) {
            items = uris.map { BulkItem(it.toString()) }
            toast("${uris.size} photos queued")
        }
    }

    fun processAll() {
        if (running || items.isEmpty()) return
        if (!bgModelDownloaded(context, model)) {
            toast("${model.name} is not downloaded yet — download it from the model list above first")
            return
        }
        items = items.map { it.copy(status = BulkStatus.Waiting,
            resultPath = null, error = null, cutoutUri = null) }
        val (background, shadow, aspect) = bulkPresetSettings(preset, shadowOn)
        job = scope.launch {
            while (true) {
                val idx = nextBulkIndex(items)
                if (idx < 0) break
                items = items.mapIndexed { i, it ->
                    if (i == idx) it.copy(status = BulkStatus.Processing) else it }
                try {
                    val uri = Uri.parse(items[idx].uri)
                    val bulkOut = withContext(Dispatchers.Default) {
                        // Downscale large photos: bulk must not OOM the phone.
                        val bmp = decodeScaled(context, uri, 1600)
                            ?: throw IllegalStateException("Could not read this photo.")
                        val fg = runBgModel(context, model, bmp)
                        val out = compositeEditor(fg, background, shadow, aspect)
                        val dir = File(context.filesDir, "bg-bulk").apply { mkdirs() }
                        val file = File(dir, "bg-${System.currentTimeMillis()}-$idx.png")
                        FileOutputStream(file).use { stream ->
                            out.compress(android.graphics.Bitmap.CompressFormat.PNG,
                                100, stream) }
                        // Separate alpha cutout so the asset stays re-editable.
                        val cut = writeAssetBitmap(context, fg, "bg-cutout")
                        BulkOutput(file, cut, out.width, out.height)
                    }
                    items = items.mapIndexed { i, it ->
                        if (i == idx) it.copy(status = BulkStatus.Done,
                            resultPath = bulkOut.file.absolutePath,
                            cutoutUri = bulkOut.cutoutUri) else it }
                    // Auto-save each finished photo into Assets (file:// uri;
                    // the old Save-all stored a FileProvider uri for a folder
                    // missing from file_paths.xml, which threw and saved
                    // nothing). Upsert per source+preset: re-runs update.
                    update { data -> data.copy(assets = upsertAssets(data.assets,
                        listOf(newAsset(
                            label = "BG removed (bulk)",
                            uri = Uri.fromFile(bulkOut.file).toString(),
                            source = "Background Remover (bulk)", kind = "photo",
                            originId = "bg-bulk-${items[idx].uri.hashCode()}-$preset",
                            cutoutUri = bulkOut.cutoutUri,
                            width = bulkOut.width, height = bulkOut.height,
                            editState = encodeBgEditState(background, shadow, aspect))))) }
                } catch (e: CancellationException) {
                    items = cancelBulkQueue(items); throw e
                } catch (e: OutOfMemoryError) {
                    items = items.mapIndexed { i, it ->
                        if (i == idx) it.copy(status = BulkStatus.Failed,
                            error = "Out of memory — try MODNet or fewer/smaller photos")
                        else it }
                } catch (e: Exception) {
                    items = items.mapIndexed { i, it ->
                        if (i == idx) it.copy(status = BulkStatus.Failed,
                            error = e.message ?: "Failed") else it }
                }
            }
            val done = items.count { it.status == BulkStatus.Done }
            val failed = items.count { it.status == BulkStatus.Failed }
            toast("Bulk done: $done auto-saved to Assets" +
                if (failed > 0) ", $failed failed (see each photo)" else "")
        }
    }

    Column {
        CardBox(Modifier.fillMaxWidth()) {
            Text("Bulk mode", fontWeight = FontWeight.SemiBold, color = Ink)
            Text("Pick many photos — the selected model (${model.name}) and preset " +
                "below are applied to all, one by one. Large models (BEN2) take " +
                "long per photo and use lots of RAM; MODNet (small/fast) is " +
                "recommended for bulk. Photos are downscaled to 1600px for safety.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(12.dp))
        SectionLabel("Preset for all photos")
        ChipRow(BULK_PRESETS, preset) { preset = it }
        if (preset !in listOf("Transparent", "E-commerce", "Black")) {
            Spacer(Modifier.height(8.dp))
            ChipRow(listOf("Shadow on", "Shadow off"),
                if (shadowOn) "Shadow on" else "Shadow off") { shadowOn = it == "Shadow on" }
        }
        Spacer(Modifier.height(14.dp))
        PillButton(if (items.isEmpty()) "Pick many photos"
            else "Pick photos again (${items.size} queued)",
            Modifier.fillMaxWidth(), dark = items.isEmpty()) {
            pickMany.launch(PickVisualMediaRequest(
                ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        if (items.isNotEmpty() && !running) {
            Spacer(Modifier.height(10.dp))
            PillButton("Remove backgrounds (${items.size} photos)",
                Modifier.fillMaxWidth()) { processAll() }
        }
        if (running) {
            Spacer(Modifier.height(14.dp))
            val finished = items.count { it.status == BulkStatus.Done ||
                it.status == BulkStatus.Failed }
            Text("Processing ${finished + 1} of ${items.size}…",
                color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { bulkProgress(items) },
                modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = Soft)
            Spacer(Modifier.height(10.dp))
            PillButton("Cancel queue", Modifier.fillMaxWidth(), dark = false) {
                job?.cancel(); items = cancelBulkQueue(items)
                toast("Queue cancelled — finished photos are kept")
            }
        }
        if (items.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("${items.count { it.status == BulkStatus.Done }} done · " +
                "${items.count { it.status == BulkStatus.Failed }} failed · " +
                "${items.size} total", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            // Results grid (3 columns, chunked rows — parent already scrolls)
            items.chunked(3).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)) {
                    rowItems.forEach { item ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(Card).border(1.dp, Hairline,
                                RoundedCornerShape(14.dp)).padding(6.dp)) {
                            val model2: Any = item.resultPath?.let { File(it) }
                                ?: Uri.parse(item.uri)
                            AsyncImage(model2, "Bulk photo",
                                Modifier.fillMaxWidth().height(96.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop)
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (item.status == BulkStatus.Processing)
                                    CircularProgressIndicator(color = Ink,
                                        modifier = Modifier.size(14.dp))
                                Text(when (item.status) {
                                    BulkStatus.Waiting -> "Waiting"
                                    BulkStatus.Processing -> " Working…"
                                    BulkStatus.Done -> "Done ✓"
                                    BulkStatus.Failed -> "Failed"
                                    BulkStatus.Cancelled -> "Cancelled"
                                }, fontSize = 11.sp, color = Ink,
                                    fontWeight = FontWeight.SemiBold)
                            }
                            item.error?.let { Text(it, fontSize = 10.sp,
                                color = Muted, lineHeight = 13.sp) }
                            if (item.status == BulkStatus.Done &&
                                item.resultPath != null) {
                                Spacer(Modifier.height(6.dp))
                                PillButton("Save", Modifier.fillMaxWidth(), dark = false) {
                                    scope.launch {
                                        val bmp = withContext(Dispatchers.IO) {
                                            android.graphics.BitmapFactory
                                                .decodeFile(item.resultPath) }
                                        val ok = bmp != null && withContext(Dispatchers.IO) {
                                            savePngToGallery(context, bmp,
                                                "digitalroom-bg-${System.currentTimeMillis()}.png") }
                                        toast(if (ok) "Saved to Pictures/DigitalRoom"
                                              else "Save failed")
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                PillButton("Share", Modifier.fillMaxWidth(), dark = false) {
                                    shareFile(context, File(item.resultPath),
                                        "image/png", "Share image")
                                }
                            }
                        }
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (doneFiles.isNotEmpty() && !running) {
            Spacer(Modifier.height(8.dp))
            PillButton("Save all (${doneFiles.size}) to gallery",
                Modifier.fillMaxWidth()) {
                scope.launch {
                    var saved = 0
                    withContext(Dispatchers.IO) {
                        doneFiles.forEachIndexed { i, file ->
                            val bmp = android.graphics.BitmapFactory.decodeFile(file.path)
                            if (bmp != null && savePngToGallery(context, bmp,
                                    bulkZipEntryName(i, doneFiles.size))) saved++
                        }
                    }
                    toast("Saved $saved of ${doneFiles.size} to Pictures/DigitalRoom")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Save all to Assets", Modifier.weight(1f), dark = false) {
                    // Already auto-saved per photo; this upserts the same
                    // records (no duplicates) for anyone who expects the tap.
                    val doneItems = items.filter {
                        it.status == BulkStatus.Done && it.resultPath != null }
                    val newAssets = doneItems.map { item ->
                        newAsset(label = "BG removed (bulk)",
                            uri = Uri.fromFile(File(item.resultPath!!)).toString(),
                            source = "Background Remover (bulk)", kind = "photo",
                            originId = "bg-bulk-${item.uri.hashCode()}-$preset",
                            cutoutUri = item.cutoutUri.orEmpty())
                    }
                    update { it.copy(assets = upsertAssets(it.assets, newAssets)) }
                    toast("${newAssets.size} in Assets \u2713")
                }
                PillButton("Export ZIP", Modifier.weight(1f), dark = false) {
                    scope.launch {
                        val zip = withContext(Dispatchers.IO) {
                            writeBulkZip(context, doneFiles) }
                        val saved = withContext(Dispatchers.IO) {
                            saveFileToDownloads091(context, zip, "application/zip") }
                        toast(if (saved) "ZIP saved to Downloads/DigitalRoom"
                              else "ZIP ready — sharing instead")
                        if (!saved) shareFile(context, zip, "application/zip",
                            "Share ZIP")
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            PillButton("Share ZIP", Modifier.fillMaxWidth(), dark = false) {
                scope.launch {
                    val zip = withContext(Dispatchers.IO) {
                        writeBulkZip(context, doneFiles) }
                    shareFile(context, zip, "application/zip", "Share ZIP")
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
