package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

// =====================================================================
// Assets Library (v0.9.2): masonry gallery with All/Photos/Designs/PDF/
// Posts filters + search, fullscreen detail (share/save/delete/use in
// composer), BG cutout re-edit, and the shared auto-save helpers every
// producer (BG remover/editor/bulk, design makers, image tools,
// carousel/reel cover, composer) writes through.
//
// Stored uri convention: app-private files are stored as file:// uris
// (Coil loads them directly, no FileProvider grant needed — storing a
// content:// FileProvider uri was the old BG/design save path and left
// assets blank/unloadable, and bg-bulk/design were not even in
// file_paths.xml so getUriForFile threw). FileProvider is only used at
// share time; assets/, design/ and bg-bulk/ are now in file_paths.xml.
// =====================================================================

enum class AssetFilter(val label: String, val kind: String) {
    All("All", ""), Photos("Photos", "photo"), Designs("Designs", "design"),
    Pdf("PDF", "pdf"), Posts("Posts", "post")
}

/** Explicit kind, else inferred for legacy (id/uri/label-only) assets. */
fun assetKindOf(a: AssetItem): String {
    if (a.kind in listOf("photo", "design", "pdf", "post")) return a.kind
    val uri = a.uri.lowercase()
    val label = a.label.lowercase()
    return when {
        a.caption.isNotBlank() || a.mediaUris.isNotEmpty() -> "post"
        uri.endsWith(".pdf") || "/pdf-tools/" in uri || "pdf_tools" in uri ||
            label.endsWith(" pdf") || " pdf " in label ||
            label.startsWith("pdf ") -> "pdf"
        "/design/" in uri -> "design"
        else -> "photo"
    }
}

/** Source label shown on cards; inferred for legacy assets. */
fun assetSourceLabel(a: AssetItem): String {
    if (a.source.isNotBlank()) return a.source
    val label = a.label
    return when {
        label.startsWith("BG removed") -> "Background Remover"
        label == "AI image" -> "AI Image"
        label == "Thumbnail" -> "Thumbnail Maker"
        label == "Product photo" -> "Product Photo"
        assetKindOf(a) == "pdf" -> "PDF Tools"
        assetKindOf(a) == "design" -> label.ifBlank { "Design Maker" }
        assetKindOf(a) == "post" -> "Social Composer"
        label == "Image" || label.isBlank() -> "Added manually"
        else -> label
    }
}

fun assetIsBgEditable(a: AssetItem): Boolean = a.cutoutUri.isNotBlank()

/** Masonry aspect: real dimensions when known, else a stable per-id ratio. */
fun assetAspectRatio(a: AssetItem): Float {
    if (a.width > 0 && a.height > 0)
        return (a.width.toFloat() / a.height).coerceIn(0.45f, 2.2f)
    if (assetKindOf(a) == "pdf") return 0.78f
    val ratios = listOf(0.8f, 1f, 1.25f, 0.67f, 1.4f, 0.9f)
    return ratios[(a.id.hashCode() and Int.MAX_VALUE) % ratios.size]
}

/** Filter + search (label/source/caption/kind), newest first, stable. */
fun filterAssets(assets: List<AssetItem>, filter: AssetFilter,
                 query: String): List<AssetItem> {
    val q = query.trim().lowercase()
    return assets
        .filter { filter == AssetFilter.All || assetKindOf(it) == filter.kind }
        .filter { a ->
            q.isBlank() || a.label.lowercase().contains(q) ||
                assetSourceLabel(a).lowercase().contains(q) ||
                a.caption.lowercase().contains(q) ||
                assetKindOf(a).contains(q)
        }
        .sortedByDescending { it.createdAt }
}

/**
 * Auto-save upsert: an item with the same non-blank originId (or same
 * uri+kind) replaces the existing record — keeping its id — instead of
 * duplicating on every editor tweak/export/re-save. New items go first.
 */
fun upsertAssets(existing: List<AssetItem>,
                 incoming: List<AssetItem>): List<AssetItem> {
    var result = existing
    for (item in incoming) {
        val match = result.firstOrNull { old ->
            (item.originId.isNotBlank() && old.originId == item.originId) ||
                (item.uri.isNotBlank() && old.uri == item.uri &&
                    assetKindOf(old) == assetKindOf(item))
        }
        result = if (match != null)
            listOf(item.copy(id = match.id)) + result.filter { it.id != match.id }
        else listOf(item) + result
    }
    return result
}

fun newAsset(label: String, uri: String, source: String, kind: String,
             originId: String = "", caption: String = "", cutoutUri: String = "",
             mediaUris: List<String> = emptyList(), width: Int = 0, height: Int = 0,
             editState: String = "", now: Long = System.currentTimeMillis(),
             id: String = newId()): AssetItem =
    AssetItem(id, uri, label, source = source, kind = kind, createdAt = now,
        caption = caption, cutoutUri = cutoutUri, mediaUris = mediaUris,
        originId = originId, width = width, height = height, editState = editState)

/** Composer post asset: media + caption, upserted per post id. */
fun postAsset(postId: String, caption: String, mediaUris: List<String>,
              now: Long = System.currentTimeMillis()): AssetItem {
    val firstLine = caption.trim().lineSequence().firstOrNull()?.trim().orEmpty()
    return newAsset(
        label = firstLine.take(48).ifBlank { "Social post" },
        uri = mediaUris.firstOrNull().orEmpty(),
        source = "Social Composer", kind = "post",
        originId = "post-$postId", caption = caption.trim(),
        mediaUris = mediaUris, now = now)
}

// ---------- File helpers (call on IO) ----------

fun assetsDir(context: Context): File =
    File(context.filesDir, "assets").apply { mkdirs() }

/** Write a PNG into app-private assets/ and return its file:// uri. */
fun writeAssetBitmap(context: Context, bitmap: Bitmap, prefix: String): String {
    val file = File(assetsDir(context),
        "$prefix-${System.currentTimeMillis()}-${newId()}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return Uri.fromFile(file).toString()
}

fun writeAssetBytes(context: Context, bytes: ByteArray, prefix: String,
                    ext: String = "png"): String {
    val file = File(assetsDir(context),
        "$prefix-${System.currentTimeMillis()}-${newId()}.$ext")
    file.writeBytes(bytes)
    return Uri.fromFile(file).toString()
}

/** Copy an existing file (e.g. a generated PDF) into assets/. */
fun copyFileToAssets(context: Context, source: File, prefix: String): String {
    val ext = source.extension.ifBlank { "bin" }
    val file = File(assetsDir(context),
        "$prefix-${System.currentTimeMillis()}-${newId()}.$ext")
    source.copyTo(file, overwrite = true)
    return Uri.fromFile(file).toString()
}

fun assetLocalFile(uri: String): File? =
    if (uri.startsWith("file://")) Uri.parse(uri).path?.let { File(it) } else null

/** Shareable uri: FileProvider for our files, passthrough for content://. */
fun shareableAssetUri(context: Context, uri: String): Uri? {
    val parsed = Uri.parse(uri)
    if (parsed.scheme != "file") return parsed
    val file = parsed.path?.let { File(it) } ?: return null
    if (!file.exists()) return null
    return try {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) { null }
}

fun shareAsset(context: Context, a: AssetItem): Boolean = try {
    val media = a.mediaUris.ifEmpty { listOf(a.uri) }.filter { it.isNotBlank() }
    val uris = media.mapNotNull { shareableAssetUri(context, it) }
    val mime = when (assetKindOf(a)) {
        "pdf" -> "application/pdf"
        else -> "image/*"
    }
    val intent = when {
        uris.isEmpty() -> Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, a.caption.ifBlank { a.label })
        }
        uris.size == 1 -> Intent(Intent.ACTION_SEND).apply {
            type = mime; putExtra(Intent.EXTRA_STREAM, uris[0])
            if (a.caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, a.caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        else -> Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mime
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            if (a.caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, a.caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(intent, "Share asset"))
    true
} catch (_: Exception) { false }

/** Delete app-private files owned by [a] unless another asset uses them. */
fun deleteAssetFiles(a: AssetItem, remaining: List<AssetItem>) {
    val stillUsed = remaining.flatMap {
        listOf(it.uri, it.cutoutUri) + it.mediaUris }.toSet()
    (listOf(a.uri, a.cutoutUri)).filter { it.isNotBlank() && it !in stillUsed }
        .forEach { uri ->
            val file = assetLocalFile(uri) ?: return@forEach
            // Only our own output dirs — never a picked user photo.
            val parent = file.parentFile?.name
            if (parent in listOf("assets", "bg-remover", "bg-bulk", "design",
                    "generated", "pdf-tools")) file.delete()
        }
}

// ---------- Gallery UI ----------

@Composable
fun AssetsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                 go: (Sub) -> Unit, toast: (String) -> Unit) {
    var query by rememberRestoredValue("assets-query", "")
    var filterLabel by rememberRestoredValue("assets-filter", AssetFilter.All.label)
    val filter = AssetFilter.entries.firstOrNull { it.label == filterLabel }
        ?: AssetFilter.All
    var selectedId by remember { mutableStateOf<String?>(null) }
    val shown = remember(d.assets, filter, query) { filterAssets(d.assets, filter, query) }
    val pick = rememberImagePicker { uri ->
        update { it.copy(assets = upsertAssets(it.assets, listOf(newAsset(
            "Image", uri.toString(), "Added manually", "photo")))) }
        toast("Added to Assets")
    }
    Screen("Asset Library") {
        Field(query, { query = it }, "Search assets, tools, captions…")
        Spacer(Modifier.height(12.dp))
        ChipRow(AssetFilter.entries.map { it.label }, filter.label) { filterLabel = it }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${shown.size} of ${d.assets.size} assets · outputs auto-save here",
                color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("+ Add image", color = Ink, fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Soft)
                    .clickable { pick() }
                    .padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        if (d.assets.isEmpty()) {
            EmptyStateGraphic(ArtKind.Assets, "No assets yet",
                "Background removals, designs, AI images, PDFs and composer posts " +
                    "auto-save here with their source and date. Add an image to start.",
                actionLabel = "Add image") { pick() }
        } else if (shown.isEmpty()) {
            CardBox(Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Search, null, tint = Muted)
                Spacer(Modifier.height(8.dp))
                Text("Nothing matches", fontWeight = FontWeight.SemiBold, color = Ink)
                Text("Try another filter or search word.", color = Muted, fontSize = 13.sp)
            }
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                state = rememberLazyStaggeredGridState(),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalItemSpacing = 10.dp,
                contentPadding = PaddingValues(bottom = 20.dp)) {
                items(shown, key = { it.id }, contentType = { "asset" }) { a ->
                    AssetCard(a) { selectedId = a.id }
                }
            }
        }
    }
    val selected = d.assets.firstOrNull { it.id == selectedId }
    if (selected != null) {
        AssetDetailDialog(selected, d, update, go, toast) { selectedId = null }
    }
}

@Composable
private fun AssetCard(a: AssetItem, onClick: () -> Unit) {
    val kind = assetKindOf(a)
    Column(Modifier.clip(RoundedCornerShape(20.dp)).background(Card)
        .border(1.dp, Hairline, RoundedCornerShape(20.dp))
        .clickable { onClick() }) {
        Box(Modifier.fillMaxWidth().aspectRatio(assetAspectRatio(a)).background(Soft)) {
            when {
                kind == "pdf" -> Column(Modifier.fillMaxSize().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Filled.PictureAsPdf, "PDF", tint = Ink,
                        modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("PDF", fontWeight = FontWeight.Bold, color = Ink, fontSize = 13.sp)
                }
                a.uri.isNotBlank() -> AsyncImage(a.uri, a.label, Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop)
                else -> Text(a.caption.ifBlank { a.label }, color = Ink, fontSize = 14.sp,
                    lineHeight = 19.sp, maxLines = 8, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxSize().padding(14.dp))
            }
            Text(when (kind) {
                "design" -> "Design"; "pdf" -> "PDF"; "post" -> "Post"; else -> "Photo"
            }, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 7.dp, vertical = 3.dp))
            if (assetIsBgEditable(a)) {
                Icon(Icons.Filled.Edit, "Editable background", tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .padding(5.dp))
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(a.label.ifBlank { "Untitled" }, fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            if (kind == "post" && a.caption.isNotBlank() && a.uri.isNotBlank()) {
                Text(a.caption, fontSize = 12.sp, color = Muted, maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp))
            }
            Text(assetSourceLabel(a) +
                if (a.createdAt > 0) " · ${fmtDateTime(a.createdAt)}" else "",
                fontSize = 11.sp, color = Muted, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

// ---------- Fullscreen detail + BG re-edit ----------

@Composable
private fun AssetDetailDialog(a: AssetItem, d: AppData,
                              update: ((AppData) -> AppData) -> Unit,
                              go: (Sub) -> Unit, toast: (String) -> Unit,
                              onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val kind = assetKindOf(a)
    var previewUri by remember(a.id) { mutableStateOf(a.uri) }
    var confirmDelete by remember(a.id) { mutableStateOf(false) }
    var editing by remember(a.id) { mutableStateOf(false) }
    var saving by remember(a.id) { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Paper) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.label.ifBlank { "Untitled" }, fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        Text(assetSourceLabel(a) +
                            if (a.createdAt > 0) " · ${fmtDateTime(a.createdAt)}" else " · Earlier",
                            color = Muted, fontSize = 12.sp)
                    }
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Soft)
                        .clickable { onClose() }, Alignment.Center) {
                        Icon(Icons.Filled.Close, "Close", tint = Ink)
                    }
                }
                Spacer(Modifier.height(14.dp))

                if (editing && assetIsBgEditable(a)) {
                    BgAssetReEdit(a, d, update, toast,
                        onDone = { editing = false })
                } else {
                    Box(Modifier.fillMaxWidth()
                        .aspectRatio(assetAspectRatio(a).coerceIn(0.55f, 1.6f))
                        .clip(RoundedCornerShape(24.dp)).background(Soft),
                        contentAlignment = Alignment.Center) {
                        when {
                            kind == "pdf" -> Column(
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.PictureAsPdf, "PDF", tint = Ink,
                                    modifier = Modifier.size(64.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(a.label, color = Ink, fontWeight = FontWeight.SemiBold)
                                Text("Share or save to open this PDF.",
                                    color = Muted, fontSize = 12.sp)
                            }
                            previewUri.isNotBlank() -> AsyncImage(previewUri, a.label,
                                Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            else -> Icon(Icons.Filled.PhotoLibrary, null, tint = Muted,
                                modifier = Modifier.size(48.dp))
                        }
                    }
                    if (a.mediaUris.size > 1) {
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            a.mediaUris.forEach { uri ->
                                AsyncImage(uri, "Post media",
                                    Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                                        .border(if (uri == previewUri) 2.dp else 1.dp,
                                            if (uri == previewUri) Ink else Hairline,
                                            RoundedCornerShape(14.dp))
                                        .clickable { previewUri = uri },
                                    contentScale = ContentScale.Crop)
                            }
                        }
                    }
                    if (a.caption.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        CardBox(Modifier.fillMaxWidth()) {
                            Text("Caption", fontWeight = FontWeight.SemiBold, color = Ink,
                                fontSize = 13.sp)
                            Text(a.caption, color = Ink, fontSize = 14.sp,
                                lineHeight = 20.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    if (kind == "photo" && a.source == "Background Remover" &&
                        !assetIsBgEditable(a)) {
                        Spacer(Modifier.height(12.dp))
                        Text("This older BG asset has no saved cutout, so its " +
                            "background can't be re-edited. Remove the background " +
                            "again and the new asset will stay editable.",
                            color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    if (assetIsBgEditable(a)) {
                        PillButton("Edit background / shadow", Modifier.fillMaxWidth()) {
                            editing = true }
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Share", Modifier.weight(1f), dark = false) {
                            if (!shareAsset(context, a))
                                toast("Could not share — file may be missing")
                        }
                        PillButton(when {
                            kind == "pdf" -> "Save PDF"
                            a.uri.isBlank() -> "Copy caption"
                            else -> "Save to gallery"
                        }, Modifier.weight(1f), dark = false) {
                            when {
                                kind == "pdf" -> scope.launch {
                                    saving = true
                                    val ok = withContext(Dispatchers.IO) {
                                        val f = assetLocalFile(a.uri)
                                        f != null && f.exists() &&
                                            saveFileToDownloads091(context, f,
                                                "application/pdf")
                                    }
                                    saving = false
                                    toast(if (ok) "Saved to Downloads/DigitalRoom"
                                          else "Save failed — try Share")
                                }
                                a.uri.isBlank() -> {
                                    clipboard.setText(AnnotatedString(a.caption))
                                    toast("Caption copied")
                                }
                                else -> scope.launch {
                                    saving = true
                                    val ok = withContext(Dispatchers.IO) {
                                        val bmp = decodeScaled(context,
                                            Uri.parse(previewUri.ifBlank { a.uri }))
                                        bmp != null && savePngToGallery(context, bmp,
                                            "digitalroom-asset-" +
                                                "${System.currentTimeMillis()}.png")
                                    }
                                    saving = false
                                    toast(if (ok) "Saved to Pictures/DigitalRoom"
                                          else "Save failed — try Share")
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PillButton("Use in Social Composer", Modifier.fillMaxWidth(),
                        dark = false) {
                        val media = a.mediaUris.ifEmpty {
                            listOf(a.uri).filter { it.isNotBlank() } }
                        onClose()
                        go(Sub.Composer(null, a.caption,
                            media.firstOrNull().orEmpty(), media))
                    }
                    Spacer(Modifier.height(10.dp))
                    if (!confirmDelete) {
                        PillButton("Delete asset", Modifier.fillMaxWidth(),
                            dark = false) { confirmDelete = true }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("Keep", Modifier.weight(1f), dark = false) {
                                confirmDelete = false }
                            PillButton("Delete for sure", Modifier.weight(1f)) {
                                val remaining = d.assets.filter { it.id != a.id }
                                update { it.copy(assets = remaining) }
                                scope.launch(Dispatchers.IO) {
                                    deleteAssetFiles(a, remaining) }
                                toast("Asset deleted")
                                onClose()
                            }
                        }
                    }
                    if (saving) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = Ink,
                                modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Saving…", color = Muted, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

/** Reopen the BG editor on the stored alpha cutout; save updates in place. */
@Composable
private fun BgAssetReEdit(a: AssetItem, d: AppData,
                          update: ((AppData) -> AppData) -> Unit,
                          toast: (String) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var composite by remember(a.id) { mutableStateOf<Bitmap?>(null) }
    var editState by remember(a.id) { mutableStateOf(a.editState) }
    var saving by remember(a.id) { mutableStateOf(false) }
    val cutout by produceState<Bitmap?>(null, a.cutoutUri) {
        value = withContext(Dispatchers.IO) {
            try { decodeScaled(context, Uri.parse(a.cutoutUri)) }
            catch (_: Exception) { null }
        }
    }
    Text("Change the background or realistic shadow — the cutout subject " +
        "is kept, and saving updates this asset in place.",
        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    Spacer(Modifier.height(12.dp))
    val fg = cutout
    if (fg == null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(color = Ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Loading cutout…", color = Muted, fontSize = 13.sp)
        }
    } else {
        BgEditorSection(d = d, foreground = fg, original = null,
            onComposite = { composite = it }, toast = toast,
            initialEditState = a.editState,
            onEditState = { editState = it })
        Spacer(Modifier.height(16.dp))
        PillButton(if (saving) "Saving…" else "Save edited image to Assets",
            Modifier.fillMaxWidth()) {
            val bmp = composite
            if (bmp == null || saving) {
                if (bmp == null) toast("Editor is still preparing — try again")
                return@PillButton
            }
            saving = true
            scope.launch {
                val uri = withContext(Dispatchers.IO) {
                    writeAssetBitmap(context, bmp, "bg-edited") }
                update { data -> data.copy(assets = data.assets.map { old ->
                    if (old.id != a.id) old else old.copy(
                        uri = uri, width = bmp.width, height = bmp.height,
                        editState = editState,
                        createdAt = System.currentTimeMillis())
                }) }
                saving = false
                toast("Saved — updated in Assets")
                onDone()
            }
        }
        Spacer(Modifier.height(10.dp))
        PillButton("Cancel editing", Modifier.fillMaxWidth(), dark = false) { onDone() }
    }
}
