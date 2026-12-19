package com.digitalroom.app

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

// =====================================================================
// PDF Tools (Change #5) — fully on-device via PdfBox-Android
// (com.tom-roush:pdfbox-android, Apache-2.0) + Android PdfRenderer for
// page rendering. No backend, no upload. Outputs go to cache exports,
// then the user saves to Downloads/Documents, shares, or saves to Assets.
// =====================================================================

data class PdfToolInfo(val id: String, val title: String, val subtitle: String, val icon: ImageVector)

val PDF_TOOLS: List<PdfToolInfo> = listOf(
    PdfToolInfo("editor", "PDF Editor", "All page-editing tools in one place", Icons.Filled.PictureAsPdf),
    PdfToolInfo("merge", "Merge PDF", "Combine PDFs into one file, in order", Icons.Filled.CallMerge),
    PdfToolInfo("split", "Split PDF", "Split by page ranges or every page", Icons.Filled.CallSplit),
    PdfToolInfo("extract", "Extract Pages", "Save selected pages as a new PDF", Icons.Filled.ContentCut),
    PdfToolInfo("delete", "Delete Pages", "Remove pages you don't need", Icons.Filled.DeleteSweep),
    PdfToolInfo("rotate", "Rotate PDF", "Rotate all or selected pages", Icons.Filled.RotateRight),
    PdfToolInfo("reorder", "Reorder Pages", "Move pages up/down into a new order", Icons.Filled.SwapVert),
    PdfToolInfo("images2pdf", "Images to PDF", "Photos/scans into one PDF", Icons.Filled.Image),
    PdfToolInfo("pdf2images", "PDF to Images", "Render pages as PNG or JPG", Icons.Filled.PhotoLibrary),
    PdfToolInfo("compress", "Compress PDF", "Shrink image-heavy PDFs", Icons.Filled.Compress),
    PdfToolInfo("numbers", "Page Numbers", "Add page numbers in the footer", Icons.Filled.FormatListNumbered),
    PdfToolInfo("watermark", "Watermark", "Diagonal text watermark on every page", Icons.Filled.BrandingWatermark),
    PdfToolInfo("info", "PDF Viewer", "Preview pages + file information", Icons.Filled.PictureAsPdf),
    PdfToolInfo("protect", "Protect PDF", "Add a password to open the PDF", Icons.Filled.Lock),
    PdfToolInfo("unlock", "Unlock PDF", "Remove password (you must know it)", Icons.Filled.LockOpen),
    PdfToolInfo("esign", "eSign PDF", "Draw or type a signature onto a page", Icons.Filled.Draw),
    PdfToolInfo("pdf2word", "PDF to Word", "Extract text to .docx / .txt (text only)", Icons.Filled.Description),
    PdfToolInfo("word2pdf", "Word to PDF", "Convert .docx / .txt text to PDF", Icons.Filled.PictureAsPdf),
    PdfToolInfo("mergefiles", "Merge Files to PDF", "Images, .txt, .docx and PDFs into one PDF", Icons.Filled.CallMerge),
)

fun pdfToolInfo(id: String): PdfToolInfo = PDF_TOOLS.firstOrNull { it.id == id } ?: PDF_TOOLS.first()

// ---------- Pure helpers (unit-tested) ----------
/** Parse "1-3, 5, 8-" into 0-based page indices. Blank = all pages. */
fun parsePageRanges(input: String, totalPages: Int): List<Int> {
    require(totalPages > 0) { "PDF has no pages." }
    if (input.isBlank()) return (0 until totalPages).toList()
    val out = sortedSetOf<Int>()
    for (raw in input.split(",")) {
        val part = raw.trim()
        if (part.isEmpty()) continue
        val bits = part.split("-").map { it.trim() }
        when {
            bits.size == 1 -> {
                val n = bits[0].toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid page \"$part\". Use pages like 1-3, 5, 8-")
                require(n in 1..totalPages) { "Page $n is outside 1-$totalPages." }
                out += n - 1
            }
            bits.size == 2 -> {
                val start = bits[0].toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid range \"$part\". Use pages like 1-3, 5, 8-")
                val end = if (bits[1].isEmpty()) totalPages else bits[1].toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid range \"$part\". Use pages like 1-3, 5, 8-")
                require(start in 1..totalPages && end in 1..totalPages) {
                    "Range \"$part\" is outside 1-$totalPages." }
                require(start <= end) { "Range \"$part\" starts after it ends." }
                for (n in start..end) out += n - 1
            }
            else -> throw IllegalArgumentException("Invalid range \"$part\". Use pages like 1-3, 5, 8-")
        }
    }
    require(out.isNotEmpty()) { "Select at least one page." }
    return out.toList()
}

/** Parse split groups keeping each comma group separate: "1-3, 5" -> [[0,1,2],[4]]. */
fun parsePageGroups(input: String, totalPages: Int): List<List<Int>> {
    require(totalPages > 0) { "PDF has no pages." }
    require(input.isNotBlank()) { "Enter page ranges, e.g. 1-3, 4-6, 7-" }
    return input.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        .map { parsePageRanges(it, totalPages) }
        .also { require(it.isNotEmpty()) { "Enter page ranges, e.g. 1-3, 4-6, 7-" } }
}

fun movePageOrder(order: List<Int>, from: Int, to: Int): List<Int> {
    if (from !in order.indices || to !in order.indices || from == to) return order
    val list = order.toMutableList()
    list.add(to, list.removeAt(from))
    return list
}

fun pdfBaseName(name: String): String =
    name.substringBeforeLast('.', name).ifBlank { "document" }
        .replace(Regex("[^A-Za-z0-9._-]"), "_").trim().ifBlank { "document" }

fun pdfOutputName(sourceName: String, suffix: String, ext: String = "pdf"): String =
    "${pdfBaseName(sourceName)}-$suffix.$ext"

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
}

// ---------- File / document plumbing ----------
class PdfPicked(val file: File, val name: String, val size: Long)

private fun initPdfBox(context: Context) =
    PDFBoxResourceLoader.init(context.applicationContext)

private fun queryNameSize(context: Context, uri: Uri): Pair<String, Long> {
    var name = "document.pdf"; var size = 0L
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val si = c.getColumnIndex(OpenableColumns.SIZE)
            if (ni >= 0) c.getString(ni)?.let { name = it }
            if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
        }
    }
    return name to size
}

/** Copy a picked document into cache so PdfBox/PdfRenderer get a seekable file. */
private fun copyPicked(context: Context, uri: Uri, image: Boolean = false): PdfPicked {
    val (name, size) = queryNameSize(context, uri)
    val dir = File(context.cacheDir, "pdf-tools-input").apply { mkdirs() }
    val safe = pdfBaseName(name) + "." + name.substringAfterLast('.', if (image) "jpg" else "pdf")
    val file = File(dir, "${System.currentTimeMillis()}-$safe")
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(file).use { input.copyTo(it) }
    } ?: throw IllegalStateException("Could not read \"$name\".")
    return PdfPicked(file, name, if (size > 0) size else file.length())
}

private fun loadPdf(context: Context, file: File, password: String): PDDocument {
    initPdfBox(context)
    return try {
        if (password.isEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
    } catch (e: InvalidPasswordException) {
        throw IllegalStateException(
            "This PDF is password-protected. Enter its password below and try again.")
    } catch (e: Exception) {
        throw IllegalStateException(
            "Could not open this PDF — it may be corrupt or not a real PDF. (${e.message ?: "unknown error"})")
    }
}

private fun outDir(context: Context): File =
    File(context.cacheDir, "exports/pdf-${System.currentTimeMillis()}").apply { mkdirs() }

private fun saveDoc(doc: PDDocument, dir: File, name: String): File {
    val file = File(dir, name)
    FileOutputStream(file).use { doc.save(it) }
    return file
}

/** New document containing [pages] (0-based) imported from [src], in given order. */
private fun pagesDocument(src: PDDocument, pages: List<Int>): PDDocument {
    val out = PDDocument()
    for (i in pages) out.importPage(src.getPage(i))
    return out
}

private fun pageCountOf(context: Context, file: File, password: String): Int =
    loadPdf(context, file, password).use { it.numberOfPages }

// ---------- Operations (all blocking; call on IO/Default) ----------
private fun opMerge(context: Context, inputs: List<PdfPicked>, password: String,
                    progress: (String) -> Unit): List<File> {
    require(inputs.size >= 2) { "Pick at least 2 PDFs to merge." }
    val out = PDDocument()
    try {
        inputs.forEachIndexed { idx, picked ->
            progress("Merging ${idx + 1} of ${inputs.size}: ${picked.name}")
            loadPdf(context, picked.file, password).use { doc ->
                for (i in 0 until doc.numberOfPages) out.importPage(doc.getPage(i))
            }
        }
        return listOf(saveDoc(out, outDir(context), "merged-${inputs.size}-pdfs.pdf"))
    } finally { out.close() }
}

private fun opSplit(context: Context, input: PdfPicked, password: String, mode: String,
                    ranges: String, progress: (String) -> Unit): List<File> {
    loadPdf(context, input.file, password).use { doc ->
        val total = doc.numberOfPages
        val groups = if (mode == "Every page") (0 until total).map { listOf(it) }
                     else parsePageGroups(ranges, total)
        val dir = outDir(context)
        return groups.mapIndexed { idx, pages ->
            progress("Writing part ${idx + 1} of ${groups.size}")
            val label = if (pages.size == 1) "page-${pages[0] + 1}"
                        else "pages-${pages.first() + 1}-${pages.last() + 1}"
            pagesDocument(doc, pages).use { part ->
                saveDoc(part, dir, pdfOutputName(input.name, label)) }
        }
    }
}

private fun opExtract(context: Context, input: PdfPicked, password: String,
                      ranges: String): List<File> =
    loadPdf(context, input.file, password).use { doc ->
        val pages = parsePageRanges(ranges, doc.numberOfPages)
        pagesDocument(doc, pages).use { out ->
            listOf(saveDoc(out, outDir(context), pdfOutputName(input.name, "extracted"))) }
    }

private fun opDelete(context: Context, input: PdfPicked, password: String,
                     ranges: String): List<File> =
    loadPdf(context, input.file, password).use { doc ->
        val remove = parsePageRanges(ranges, doc.numberOfPages).toSet()
        val keep = (0 until doc.numberOfPages).filter { it !in remove }
        require(keep.isNotEmpty()) { "You can't delete every page." }
        pagesDocument(doc, keep).use { out ->
            listOf(saveDoc(out, outDir(context), pdfOutputName(input.name, "trimmed"))) }
    }

private fun opRotate(context: Context, input: PdfPicked, password: String,
                     ranges: String, angle: Int): List<File> =
    loadPdf(context, input.file, password).use { doc ->
        for (i in parsePageRanges(ranges, doc.numberOfPages)) {
            val page = doc.getPage(i)
            page.rotation = ((page.rotation + angle) % 360 + 360) % 360
        }
        listOf(saveDoc(doc, outDir(context), pdfOutputName(input.name, "rotated")))
    }

private fun opReorder(context: Context, input: PdfPicked, password: String,
                      order: List<Int>): List<File> =
    loadPdf(context, input.file, password).use { doc ->
        require(order.size == doc.numberOfPages && order.toSet().size == order.size) {
            "Page order is incomplete — reopen the PDF and try again." }
        pagesDocument(doc, order).use { out ->
            listOf(saveDoc(out, outDir(context), pdfOutputName(input.name, "reordered"))) }
    }

private fun opImagesToPdf(context: Context, images: List<PdfPicked>, pageSize: String,
                          progress: (String) -> Unit): List<File> {
    initPdfBox(context)
    require(images.isNotEmpty()) { "Pick at least one image." }
    val doc = PDDocument()
    try {
        images.forEachIndexed { idx, picked ->
            progress("Adding image ${idx + 1} of ${images.size}")
            val bmp = decodeScaled(context, Uri.fromFile(picked.file), 2048)
                ?: throw IllegalStateException("Could not read image \"${picked.name}\".")
            val jpeg = ByteArrayOutputStream().also {
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
            val image = PDImageXObject.createFromByteArray(doc, jpeg, picked.name)
            val rect = when (pageSize) {
                "Letter" -> if (bmp.width > bmp.height)
                    PDRectangle(PDRectangle.LETTER.height, PDRectangle.LETTER.width) else PDRectangle.LETTER
                "Fit image" -> PDRectangle(bmp.width.toFloat(), bmp.height.toFloat())
                else -> if (bmp.width > bmp.height)
                    PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width) else PDRectangle.A4
            }
            val page = PDPage(rect)
            doc.addPage(page)
            val margin = if (pageSize == "Fit image") 0f else 36f
            val availW = rect.width - margin * 2
            val availH = rect.height - margin * 2
            val scale = min(availW / bmp.width, availH / bmp.height)
            val w = bmp.width * scale; val h = bmp.height * scale
            PDPageContentStream(doc, page).use { cs ->
                cs.drawImage(image, (rect.width - w) / 2, (rect.height - h) / 2, w, h) }
        }
        return listOf(saveDoc(doc, outDir(context), "images-${images.size}.pdf"))
    } finally { doc.close() }
}

/** Decrypted temp copy so PdfRenderer can open protected PDFs. */
private fun renderableFile(context: Context, input: PdfPicked, password: String): File {
    if (password.isEmpty()) return input.file
    val dir = outDir(context)
    loadPdf(context, input.file, password).use { doc ->
        doc.setAllSecurityToBeRemoved(true)
        return saveDoc(doc, dir, "render-temp.pdf")
    }
}

private fun renderPage(renderer: PdfRenderer, index: Int, scale: Float): Bitmap {
    renderer.openPage(index).use { page ->
        val bmp = Bitmap.createBitmap(
            max(1, (page.width * scale).toInt()), max(1, (page.height * scale).toInt()),
            Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(AndroidColor.WHITE)
        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bmp
    }
}

private fun opPdfToImages(context: Context, input: PdfPicked, password: String,
                          ranges: String, scale: Float, format: String,
                          progress: (String) -> Unit): List<File> {
    val file = renderableFile(context, input, password)
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    PdfRenderer(pfd).use { renderer ->
        val pages = parsePageRanges(ranges, renderer.pageCount)
        val dir = outDir(context)
        val ext = if (format == "JPG") "jpg" else "png"
        return pages.mapIndexed { idx, pageIndex ->
            progress("Rendering page ${pageIndex + 1} (${idx + 1} of ${pages.size})")
            val bmp = renderPage(renderer, pageIndex, scale)
            val out = File(dir, pdfOutputName(input.name, "page-${pageIndex + 1}", ext))
            FileOutputStream(out).use {
                bmp.compress(
                    if (format == "JPG") Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG,
                    92, it)
            }
            out
        }
    }
}

private fun opCompress(context: Context, input: PdfPicked, password: String,
                       strong: Boolean, progress: (String) -> Unit): Pair<List<File>, String> {
    val maxDim = if (strong) 1200 else 1800
    val quality = if (strong) 0.55f else 0.75f
    loadPdf(context, input.file, password).use { doc ->
        var replaced = 0
        val seen = mutableSetOf<String>()
        for (p in 0 until doc.numberOfPages) {
            progress("Compressing page ${p + 1} of ${doc.numberOfPages}")
            val resources = doc.getPage(p).resources ?: continue
            for (name in resources.xObjectNames.toList()) {
                val key = name.name + "@" + System.identityHashCode(
                    runCatching { resources.getXObject(name) }.getOrNull())
                if (!seen.add(key)) continue
                val xobj = runCatching { resources.getXObject(name) }.getOrNull()
                if (xobj !is PDImageXObject) continue
                if (max(xobj.width, xobj.height) <= maxDim && !strong) continue
                val bmp = runCatching { xobj.image }.getOrNull() ?: continue
                val scaled = if (max(bmp.width, bmp.height) > maxDim) {
                    val s = maxDim.toFloat() / max(bmp.width, bmp.height)
                    Bitmap.createScaledBitmap(bmp,
                        max(1, (bmp.width * s).toInt()), max(1, (bmp.height * s).toInt()), true)
                } else bmp
                runCatching {
                    resources.put(name, JPEGFactory.createFromImage(doc, scaled, quality))
                    replaced++
                }
            }
        }
        val dir = outDir(context)
        val outFile = saveDoc(doc, dir, pdfOutputName(input.name, "compressed"))
        val before = input.file.length(); val after = outFile.length()
        return if (after >= before) {
            // Honest: keep the smaller original rather than a bigger "compressed" file.
            val copy = File(dir, pdfOutputName(input.name, "compressed"))
            input.file.copyTo(copy, overwrite = true)
            listOf(copy) to "Already optimized — re-saving would make it bigger " +
                "(${formatBytes(before)}). Kept the original size. " +
                "Compress helps most on scanned/photo PDFs."
        } else {
            listOf(outFile) to "Compressed ${formatBytes(before)} → ${formatBytes(after)} " +
                "($replaced image${if (replaced == 1) "" else "s"} recompressed)."
        }
    }
}

private fun opPageNumbers(context: Context, input: PdfPicked, password: String,
                          position: String, format: String, startAt: Int,
                          skipFirst: Boolean): List<File> =
    loadPdf(context, input.file, password).use { doc ->
        val total = doc.numberOfPages
        for (i in 0 until total) {
            if (skipFirst && i == 0) continue
            val page = doc.getPage(i)
            val label = when (format) {
                "Page 1" -> "Page ${startAt + i}"
                "1 / N" -> "${startAt + i} / ${startAt + total - 1}"
                else -> "${startAt + i}"
            }
            val font = PDType1Font.HELVETICA
            val size = 10f
            val textW = font.getStringWidth(label) / 1000f * size
            val box = page.cropBox
            val x = when (position) {
                "Bottom left" -> box.lowerLeftX + 36f
                "Bottom right" -> box.upperRightX - 36f - textW
                else -> box.lowerLeftX + (box.width - textW) / 2f
            }
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.beginText(); cs.setFont(font, size)
                cs.setNonStrokingColor(90, 90, 90)
                cs.newLineAtOffset(x, box.lowerLeftY + 24f)
                cs.showText(label); cs.endText()
            }
        }
        listOf(saveDoc(doc, outDir(context), pdfOutputName(input.name, "numbered")))
    }

private fun opWatermark(context: Context, input: PdfPicked, password: String,
                        text: String, opacity: Float, fontSize: Float): List<File> {
    require(text.isNotBlank()) { "Enter watermark text first." }
    return loadPdf(context, input.file, password).use { doc ->
        val font = PDType1Font.HELVETICA_BOLD
        val textW = font.getStringWidth(text) / 1000f * fontSize
        for (i in 0 until doc.numberOfPages) {
            val page = doc.getPage(i)
            val box = page.cropBox
            val angle = atan2(box.height.toDouble(), box.width.toDouble())
            val gs = PDExtendedGraphicsState().apply {
                nonStrokingAlphaConstant = opacity.coerceIn(0.05f, 0.9f) }
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.saveGraphicsState()
                cs.setGraphicsStateParameters(gs)
                cs.beginText(); cs.setFont(font, fontSize)
                cs.setNonStrokingColor(120, 120, 120)
                cs.setTextMatrix(Matrix.getRotateInstance(angle,
                    box.lowerLeftX + box.width / 2f - (textW / 2f * kotlin.math.cos(angle)).toFloat(),
                    box.lowerLeftY + box.height / 2f - (textW / 2f * kotlin.math.sin(angle)).toFloat()))
                cs.showText(text); cs.endText()
                cs.restoreGraphicsState()
            }
        }
        listOf(saveDoc(doc, outDir(context), pdfOutputName(input.name, "watermarked")))
    }
}

private fun opProtect(context: Context, input: PdfPicked, password: String,
                      userPassword: String, ownerPassword: String): List<File> {
    require(userPassword.isNotEmpty()) { "Enter a password to protect this PDF." }
    return loadPdf(context, input.file, password).use { doc ->
        val policy = StandardProtectionPolicy(
            ownerPassword.ifEmpty { userPassword }, userPassword, AccessPermission())
        policy.encryptionKeyLength = 128
        doc.protect(policy)
        listOf(saveDoc(doc, outDir(context), pdfOutputName(input.name, "protected")))
    }
}

private fun opUnlock(context: Context, input: PdfPicked, password: String): List<File> {
    require(password.isNotEmpty()) { "Enter the PDF's current password to unlock it." }
    return loadPdf(context, input.file, password).use { doc ->
        doc.setAllSecurityToBeRemoved(true)
        listOf(saveDoc(doc, outDir(context), pdfOutputName(input.name, "unlocked")))
    }
}

data class PdfInfoData(val rows: List<Pair<String, String>>, val thumbnails: List<Bitmap>)

private fun loadPdfInfo(context: Context, input: PdfPicked, password: String): PdfInfoData {
    val rows = mutableListOf<Pair<String, String>>()
    loadPdf(context, input.file, password).use { doc ->
        val info = doc.documentInformation
        fun fmt(cal: Calendar?): String = cal?.let {
            SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(it.time) } ?: "—"
        rows += "File" to input.name
        rows += "Size" to formatBytes(input.file.length())
        rows += "Pages" to doc.numberOfPages.toString()
        rows += "PDF version" to doc.version.toString()
        rows += "Password protected" to if (doc.isEncrypted) "Yes" else "No"
        rows += "Title" to (info.title?.ifBlank { "—" } ?: "—")
        rows += "Author" to (info.author?.ifBlank { "—" } ?: "—")
        rows += "Subject" to (info.subject?.ifBlank { "—" } ?: "—")
        rows += "Keywords" to (info.keywords?.ifBlank { "—" } ?: "—")
        rows += "Creator" to (info.creator?.ifBlank { "—" } ?: "—")
        rows += "Producer" to (info.producer?.ifBlank { "—" } ?: "—")
        rows += "Created" to fmt(info.creationDate)
        rows += "Modified" to fmt(info.modificationDate)
        if (doc.numberOfPages > 0) {
            val first = doc.getPage(0).cropBox
            rows += "First page size" to
                "${first.width.toInt()} × ${first.height.toInt()} pt"
        }
    }
    val thumbs = mutableListOf<Bitmap>()
    runCatching {
        val file = renderableFile(context, input, password)
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        PdfRenderer(pfd).use { renderer ->
            for (i in 0 until min(renderer.pageCount, 60)) thumbs += renderPage(renderer, i, 0.35f)
        }
    }
    return PdfInfoData(rows, thumbs)
}

// ---------- Output actions ----------
private fun mimeOf(file: File): String = when (file.extension.lowercase()) {
    "pdf" -> "application/pdf"; "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"; else -> "application/octet-stream"
}

/** Save outputs into Downloads (API 29+ MediaStore). Returns count saved. */
private fun saveToDownloads(context: Context, files: List<File>): Int {
    if (Build.VERSION.SDK_INT < 29) return 0
    var saved = 0
    for (file in files) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name)
            put(MediaStore.Downloads.MIME_TYPE, mimeOf(file))
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/DigitalRoom")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: continue
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { it.copyTo(out) } } != null
        }.getOrDefault(false)
        if (ok) {
            values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            saved++
        }
    }
    return saved
}

private fun shareFiles(context: Context, files: List<File>) {
    val uris = files.map {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = mimeOf(files[0]); putExtra(Intent.EXTRA_STREAM, uris[0]) }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = if (files.all { mimeOf(it) == mimeOf(files[0]) }) mimeOf(files[0]) else "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)) }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Share"))
}

// ---------- Screen ----------
@Composable
fun PdfToolScreen(toolId: String, d: AppData, update: ((AppData) -> AppData) -> Unit,
                  go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val info = pdfToolInfo(toolId)
    if (toolId in PDF_EXTRA_IDS) { PdfExtraScreen(toolId, back, toast); return }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (toolId == "editor") {
        Screen("PDF Editor", onBack = back) {
            LazyColumn(state = rememberRestoredLazyListState("pdf-editor"),
                modifier = Modifier.fillMaxSize()) {
                item {
                    Text("Edit PDF pages on-device — pick a job. Files never leave your phone.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(16.dp))
                }
                items(PDF_TOOLS.filter { it.id != "editor" },
                    key = { it.id }, contentType = { "pdf-tool" }) { tool ->
                    MenuRow(tool.icon, tool.title, tool.subtitle) { go(Sub.PdfTool(tool.id)) }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
        return
    }

    var inputs by remember(toolId) { mutableStateOf<List<PdfPicked>>(emptyList()) }
    var password by remember(toolId) { mutableStateOf("") }
    var pageCount by remember(toolId) { mutableStateOf<Int?>(null) }
    var busy by remember(toolId) { mutableStateOf(false) }
    var status by remember(toolId) { mutableStateOf<String?>(null) }
    var error by remember(toolId) { mutableStateOf<String?>(null) }
    var results by remember(toolId) { mutableStateOf<List<File>>(emptyList()) }
    var resultNote by remember(toolId) { mutableStateOf<String?>(null) }
    var pdfInfo by remember(toolId) { mutableStateOf<PdfInfoData?>(null) }
    var preview by remember(toolId) { mutableStateOf<Bitmap?>(null) }

    // Options
    var ranges by remember(toolId) { mutableStateOf("") }
    var splitMode by remember(toolId) { mutableStateOf("By ranges") }
    var angle by remember(toolId) { mutableStateOf("90°") }
    var order by remember(toolId) { mutableStateOf<List<Int>>(emptyList()) }
    var pageSize by remember(toolId) { mutableStateOf("A4") }
    var imgFormat by remember(toolId) { mutableStateOf("PNG") }
    var imgScale by remember(toolId) { mutableStateOf("2x") }
    var compressMode by remember(toolId) { mutableStateOf("Balanced") }
    var numPosition by remember(toolId) { mutableStateOf("Bottom center") }
    var numFormat by remember(toolId) { mutableStateOf("1") }
    var numStart by remember(toolId) { mutableStateOf("1") }
    var numSkipFirst by remember(toolId) { mutableStateOf(false) }
    var wmText by remember(toolId) { mutableStateOf("DRAFT") }
    var wmOpacity by remember(toolId) { mutableStateOf(0.25f) }
    var wmSize by remember(toolId) { mutableStateOf("Medium") }
    var newPassword by remember(toolId) { mutableStateOf("") }
    var confirmPassword by remember(toolId) { mutableStateOf("") }
    var ownerPassword by remember(toolId) { mutableStateOf("") }

    val multi = toolId == "merge" || toolId == "images2pdf"
    val isImages = toolId == "images2pdf"

    fun refreshPageCount() {
        val first = inputs.firstOrNull() ?: return
        if (isImages) return
        scope.launch {
            try {
                val count = withContext(Dispatchers.IO) {
                    pageCountOf(context, first.file, password) }
                pageCount = count; error = null
                if (toolId == "reorder") order = (0 until count).toList()
            } catch (e: Exception) {
                pageCount = null; error = e.message
            }
        }
    }

    val pickOne = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; error = null; results = emptyList(); pdfInfo = null
            try {
                inputs = listOf(withContext(Dispatchers.IO) { copyPicked(context, uri) })
                refreshPageCount()
            } catch (e: Exception) { error = e.message }
            busy = false
        }
    }
    val pickMany = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            busy = true; error = null; results = emptyList()
            try {
                val picked = withContext(Dispatchers.IO) {
                    uris.map { copyPicked(context, it, image = isImages) } }
                inputs = if (toolId == "merge") inputs + picked else picked
            } catch (e: Exception) { error = e.message }
            busy = false
        }
    }
    // Fallback save (pre-API 29): user picks the destination document.
    var pendingSave by remember(toolId) { mutableStateOf<File?>(null) }
    val createDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val file = pendingSave
        if (uri != null && file != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { it.copyTo(out) } } != null
                }.getOrDefault(false)
            }
            toast(if (ok) "Saved ${file.name}" else "Save failed — try Share instead")
        }
        pendingSave = null
    }

    fun run() {
        if (busy) return
        busy = true; error = null; results = emptyList(); resultNote = null
        status = "Working…"
        scope.launch {
            try {
                val progress: (String) -> Unit = { msg ->
                    scope.launch(Dispatchers.Main) { status = msg } }
                val out: Pair<List<File>, String?> = withContext(Dispatchers.IO) {
                    val first = inputs.firstOrNull()
                        ?: throw IllegalStateException(
                            if (isImages) "Pick at least one image first."
                            else "Pick a PDF first.")
                    when (toolId) {
                        "merge" -> opMerge(context, inputs, password, progress) to null
                        "split" -> opSplit(context, first, password, splitMode, ranges, progress) to null
                        "extract" -> opExtract(context, first, password, ranges) to null
                        "delete" -> opDelete(context, first, password, ranges) to null
                        "rotate" -> opRotate(context, first, password, ranges,
                            angle.removeSuffix("°").toInt()) to null
                        "reorder" -> opReorder(context, first, password, order) to null
                        "images2pdf" -> opImagesToPdf(context, inputs, pageSize, progress) to null
                        "pdf2images" -> opPdfToImages(context, first, password, ranges,
                            imgScale.removeSuffix("x").toFloat(), imgFormat, progress) to null
                        "compress" -> opCompress(context, first, password,
                            compressMode == "Strong", progress)
                        "numbers" -> opPageNumbers(context, first, password, numPosition,
                            numFormat, numStart.toIntOrNull()
                                ?: throw IllegalArgumentException("Start number must be a number."),
                            numSkipFirst) to null
                        "watermark" -> opWatermark(context, first, password, wmText, wmOpacity,
                            when (wmSize) { "Small" -> 36f; "Large" -> 84f; else -> 56f }) to null
                        "protect" -> {
                            require(newPassword == confirmPassword) {
                                "Passwords don't match — retype them." }
                            opProtect(context, first, password, newPassword, ownerPassword) to
                                "Keep this password safe — without it the PDF can't be opened."
                        }
                        "unlock" -> opUnlock(context, first, password) to null
                        "info" -> {
                            val data = loadPdfInfo(context, first, password)
                            withContext(Dispatchers.Main) { pdfInfo = data }
                            emptyList<File>() to null
                        }
                        else -> emptyList<File>() to null
                    }
                }
                results = out.first; resultNote = out.second
                if (out.first.isNotEmpty())
                    toast("Done — ${out.first.size} file${if (out.first.size == 1) "" else "s"} ready")
            } catch (e: Exception) {
                error = e.message ?: "Something went wrong with this PDF."
            }
            busy = false; status = null
        }
    }

    Screen(info.title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("pdf-$toolId"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text(info.subtitle + ". On-device only — files never leave your phone.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(16.dp))
                PillButton(
                    when {
                        isImages -> if (inputs.isEmpty()) "Pick images" else "Pick images again"
                        toolId == "merge" -> if (inputs.isEmpty()) "Pick PDFs" else "Add more PDFs"
                        else -> if (inputs.isEmpty()) "Pick a PDF" else "Pick another PDF"
                    }, Modifier.fillMaxWidth()) {
                    if (multi) pickMany.launch(
                        if (isImages) arrayOf("image/*") else arrayOf("application/pdf"))
                    else pickOne.launch(arrayOf("application/pdf"))
                }
                if (inputs.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    inputs.forEachIndexed { idx, picked ->
                        CardBox(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(Soft),
                                    Alignment.Center) {
                                    Icon(if (isImages) Icons.Filled.Image else Icons.Filled.PictureAsPdf,
                                        null, tint = Ink, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(picked.name, fontWeight = FontWeight.SemiBold,
                                        color = Ink, fontSize = 14.sp, maxLines = 2)
                                    Text(formatBytes(picked.size) +
                                        if (idx == 0 && pageCount != null && !isImages)
                                            " · $pageCount pages" else "",
                                        color = Muted, fontSize = 12.sp)
                                }
                                if (multi) {
                                    IconButton(onClick = {
                                        inputs = inputs.filterIndexed { i, _ -> i != idx }
                                    }) {
                                        Icon(Icons.Filled.Close, "Remove", tint = Muted)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (toolId == "merge" && inputs.size > 1) {
                        Text("Merge order is top to bottom. Remove and re-add to change it.",
                            color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                    }
                }
                if (!isImages && inputs.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Field(password, { password = it },
                        if (toolId == "unlock") "Current PDF password"
                        else "PDF password (only if protected)",
                        password = true)
                    if (pageCount == null && error != null) {
                        Spacer(Modifier.height(10.dp))
                        PillButton("Open with this password", Modifier.fillMaxWidth(), dark = false) {
                            error = null; refreshPageCount() }
                    }
                }
            }

            // ----- Per-tool options -----
            item {
                Spacer(Modifier.height(16.dp))
                when (toolId) {
                    "split" -> {
                        SectionLabel("Split mode")
                        ChipRow(listOf("By ranges", "Every page"), splitMode) { splitMode = it }
                        if (splitMode == "By ranges") {
                            Spacer(Modifier.height(12.dp))
                            Field(ranges, { ranges = it }, "Ranges, e.g. 1-3, 4-6, 7-")
                            Text("Each range becomes its own PDF.",
                                color = Muted, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    "extract" -> Field(ranges, { ranges = it }, "Pages, e.g. 1-3, 5")
                    "delete" -> Field(ranges, { ranges = it }, "Pages to delete, e.g. 2, 4-6")
                    "rotate" -> {
                        SectionLabel("Rotate by")
                        ChipRow(listOf("90°", "180°", "270°"), angle) { angle = it }
                        Spacer(Modifier.height(12.dp))
                        Field(ranges, { ranges = it }, "Pages (blank = all), e.g. 1-3, 5")
                    }
                    "pdf2images" -> {
                        SectionLabel("Format")
                        ChipRow(listOf("PNG", "JPG"), imgFormat) { imgFormat = it }
                        SectionLabel("Quality")
                        ChipRow(listOf("1x", "2x", "3x"), imgScale) { imgScale = it }
                        Spacer(Modifier.height(12.dp))
                        Field(ranges, { ranges = it }, "Pages (blank = all), e.g. 1-3, 5")
                    }
                    "images2pdf" -> {
                        SectionLabel("Page size")
                        ChipRow(listOf("A4", "Letter", "Fit image"), pageSize) { pageSize = it }
                    }
                    "compress" -> {
                        SectionLabel("Compression")
                        ChipRow(listOf("Balanced", "Strong"), compressMode) { compressMode = it }
                        Text("Recompresses images inside the PDF. Text stays sharp. " +
                            "Strong shrinks more but photos get softer.",
                            color = Muted, fontSize = 12.sp,
                            modifier = Modifier.padding(top = 8.dp))
                    }
                    "numbers" -> {
                        SectionLabel("Position")
                        ChipRow(listOf("Bottom left", "Bottom center", "Bottom right"),
                            numPosition) { numPosition = it }
                        SectionLabel("Format")
                        ChipRow(listOf("1", "Page 1", "1 / N"), numFormat) { numFormat = it }
                        Spacer(Modifier.height(12.dp))
                        Field(numStart, { numStart = it.filter { c -> c.isDigit() } },
                            "Start numbering at")
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(numSkipFirst, { numSkipFirst = it },
                                colors = CheckboxDefaults.colors(checkedColor = Ink))
                            Text("Skip first page (cover)", color = Ink, fontSize = 14.sp)
                        }
                    }
                    "watermark" -> {
                        Field(wmText, { wmText = it }, "Watermark text")
                        SectionLabel("Size")
                        ChipRow(listOf("Small", "Medium", "Large"), wmSize) { wmSize = it }
                        SectionLabel("Opacity")
                        Slider(wmOpacity, { wmOpacity = it }, valueRange = 0.05f..0.7f,
                            colors = SliderDefaults.colors(
                                thumbColor = Ink, activeTrackColor = Ink,
                                inactiveTrackColor = Hairline))
                        Text("${(wmOpacity * 100).toInt()}% — lower is lighter",
                            color = Muted, fontSize = 12.sp)
                    }
                    "protect" -> {
                        Field(newPassword, { newPassword = it }, "New password", password = true)
                        Spacer(Modifier.height(10.dp))
                        Field(confirmPassword, { confirmPassword = it },
                            "Repeat new password", password = true)
                        Spacer(Modifier.height(10.dp))
                        Field(ownerPassword, { ownerPassword = it },
                            "Owner password (optional)", password = true)
                    }
                    "info" -> Text("Tap Load to see page previews and file information.",
                        color = Muted, fontSize = 13.sp)
                }
            }

            if (toolId == "reorder" && order.isNotEmpty()) {
                item { SectionLabel("New page order") }
                itemsIndexed(order, key = { _, page -> page }) { idx, page ->
                    CardBox(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Page ${page + 1}", fontWeight = FontWeight.SemiBold,
                                color = Ink, modifier = Modifier.weight(1f))
                            IconButton(onClick = { order = movePageOrder(order, idx, idx - 1) },
                                enabled = idx > 0) {
                                Icon(Icons.Filled.ArrowUpward, "Move up", tint = Ink) }
                            IconButton(onClick = { order = movePageOrder(order, idx, idx + 1) },
                                enabled = idx < order.lastIndex) {
                                Icon(Icons.Filled.ArrowDownward, "Move down", tint = Ink) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            item {
                Spacer(Modifier.height(20.dp))
                PillButton(
                    if (busy) "Working…" else when (toolId) {
                        "info" -> "Load PDF info"
                        "merge" -> "Merge PDFs"
                        "split" -> "Split PDF"
                        "images2pdf" -> "Create PDF"
                        "pdf2images" -> "Convert to images"
                        else -> info.title
                    }, Modifier.fillMaxWidth()) { if (!busy) run() }
                if (busy) {
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = Ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(status ?: "Working…", color = Muted, fontSize = 13.sp)
                    }
                }
                error?.let { err ->
                    Spacer(Modifier.height(16.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Couldn't do that", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text(err, color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                }
                resultNote?.let { note ->
                    Spacer(Modifier.height(16.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(note, color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }

            pdfInfo?.let { data ->
                item { SectionLabel("File information") }
                items(data.rows, key = { it.first }, contentType = { "pdf-info-row" }) { (label, value) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Text(label, color = Muted, fontSize = 13.sp,
                            modifier = Modifier.weight(1f))
                        Text(value, color = Ink, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
                if (data.thumbnails.isNotEmpty()) {
                    item { SectionLabel("Pages (tap to preview)") }
                    itemsIndexed(data.thumbnails.chunked(3), key = { i, _ -> i },
                        contentType = { _, _ -> "pdf-thumb-row" }) { _, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { bmp ->
                                Image(bmp.asImageBitmap(), "Page preview",
                                    Modifier.weight(1f).aspectRatio(0.72f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                                        .background(Soft)
                                        .clickable { preview = bmp },
                                    contentScale = ContentScale.Fit)
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            if (results.isNotEmpty()) {
                item { SectionLabel("Result") }
                items(results, key = { it.absolutePath }, contentType = { "pdf-result" }) { file ->
                    CardBox(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Description, null, tint = Ink,
                                modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(file.name, fontWeight = FontWeight.SemiBold,
                                    color = Ink, fontSize = 14.sp, maxLines = 2)
                                Text(formatBytes(file.length()), color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    PillButton("Save to Downloads", Modifier.fillMaxWidth()) {
                        scope.launch {
                            if (Build.VERSION.SDK_INT >= 29) {
                                val saved = withContext(Dispatchers.IO) {
                                    saveToDownloads(context, results) }
                                toast(if (saved == results.size)
                                    "Saved to Download/DigitalRoom"
                                else "Saved $saved of ${results.size} — try Share for the rest")
                            } else {
                                pendingSave = results.first()
                                createDoc.launch(results.first().name)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Share", Modifier.weight(1f), dark = false) {
                            runCatching { shareFiles(context, results) }
                                .onFailure { toast("No app found to share with") }
                        }
                        PillButton("Save to Assets", Modifier.weight(1f), dark = false) {
                            scope.launch {
                                val items = withContext(Dispatchers.IO) {
                                    val dir = File(context.filesDir, "pdf-tools")
                                        .apply { mkdirs() }
                                    results.map { file ->
                                        val copy = File(dir,
                                            "${System.currentTimeMillis()}-${file.name}")
                                        file.copyTo(copy, overwrite = true)
                                        val uri = FileProvider.getUriForFile(context,
                                            "${context.packageName}.fileprovider", copy)
                                        AssetItem(newId(), uri.toString(), info.title)
                                    }
                                }
                                update { it.copy(assets = items + it.assets) }
                                toast("Saved to Assets")
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    preview?.let { bmp ->
        AlertDialog(onDismissRequest = { preview = null }, containerColor = Card,
            title = { Text("Page preview", fontWeight = FontWeight.SemiBold) },
            text = {
                Image(bmp.asImageBitmap(), "Page preview",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit)
            },
            confirmButton = {
                TextButton(onClick = { preview = null }) { Text("Close", color = Ink) }
            })
    }
}
