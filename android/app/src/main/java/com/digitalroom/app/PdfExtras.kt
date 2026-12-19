package com.digitalroom.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// =====================================================================
// Change #17 PDF extras — eSign, PDF to Word, Word to PDF, Merge Files.
// On-device via PdfBox-Android. Conversions are TEXT-based and labelled
// honestly: layout, tables and images are not preserved.
// =====================================================================

val PDF_EXTRA_IDS = setOf("esign", "pdf2word", "word2pdf", "mergefiles")

// ---------- Pure helpers (unit-tested) ----------
fun xmlEscape(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;")
    .replace(">", "&gt;").replace("\"", "&quot;")

fun xmlUnescape(s: String): String = s.replace("&lt;", "<").replace("&gt;", ">")
    .replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")

/** Paragraph texts from a .docx word/document.xml payload. */
fun docxParagraphs(documentXml: String): List<String> =
    documentXml.split("</w:p>").mapNotNull { chunk ->
        val texts = Regex("<w:t[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL)
            .findAll(chunk).map { xmlUnescape(it.groupValues[1]) }.toList()
        val joined = texts.joinToString("")
        if (joined.isBlank() && texts.isEmpty()) null else joined
    }

/** Word-wrap plain text to a max character width (for text PDF pages). */
fun wrapTextLines(text: String, maxChars: Int): List<String> {
    val out = mutableListOf<String>()
    text.lines().forEach { raw ->
        if (raw.isBlank()) { out.add(""); return@forEach }
        var line = ""
        for (word in raw.split(Regex("\\s+"))) {
            when {
                line.isEmpty() -> line = word
                line.length + 1 + word.length <= maxChars -> line += " $word"
                else -> { out.add(line); line = word }
            }
            while (line.length > maxChars) {
                out.add(line.substring(0, maxChars)); line = line.substring(maxChars)
            }
        }
        if (line.isNotEmpty()) out.add(line)
    }
    return out
}

fun classifyMergeFile(name: String): String = when (
    name.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "pdf"
    "jpg", "jpeg", "png", "webp", "bmp", "gif" -> "image"
    "txt", "md", "log", "csv" -> "text"
    "docx" -> "docx"
    else -> "unsupported"
}

/** Minimal valid .docx (OOXML) with one paragraph per line. */
fun writeDocx(file: File, text: String) {
    val paragraphs = text.lines().joinToString("") { line ->
        "<w:p><w:r><w:t xml:space=\"preserve\">${xmlEscape(line)}</w:t></w:r></w:p>"
    }
    val documentXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
        "<w:body>$paragraphs</w:body></w:document>"
    val contentTypes = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
        "</Types>"
    val rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>" +
        "</Relationships>"
    ZipOutputStream(FileOutputStream(file)).use { zip ->
        fun entry(name: String, content: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray(Charsets.UTF_8)); zip.closeEntry()
        }
        entry("[Content_Types].xml", contentTypes)
        entry("_rels/.rels", rels)
        entry("word/document.xml", documentXml)
    }
}

fun readDocxText(file: File): String {
    ZipInputStream(file.inputStream()).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            if (entry.name == "word/document.xml") {
                // Untrusted .docx: cap the decompressed entry so a zip bomb
                // cannot OOM the app (32 MB of XML is far beyond real docs).
                val buf = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                while (true) {
                    val n = zip.read(chunk)
                    if (n < 0) break
                    buf.write(chunk, 0, n)
                    if (buf.size() > 32 * 1024 * 1024)
                        throw IllegalStateException("This .docx is too large to open safely.")
                }
                val xml = buf.toString(Charsets.UTF_8.name())
                return docxParagraphs(xml).joinToString("\n")
            }
            entry = zip.nextEntry
        }
    }
    throw IllegalStateException("No document text found — is this a real .docx file?")
}

// ---------- File plumbing ----------
class PickedFile(val file: File, val name: String)

private fun copyPickedFile(context: Context, uri: Uri): PickedFile {
    var name = "file"
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (ni >= 0) c.getString(ni)?.let { name = it }
        }
    }
    val dir = File(context.cacheDir, "pdf-extras-input").apply { mkdirs() }
    val safe = name.replace(Regex("[^A-Za-z0-9._ -]"), "_")
    val file = File(dir, "${System.currentTimeMillis()}-$safe")
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(file).use { input.copyTo(it) }
    } ?: throw IllegalStateException("Could not read \"$name\".")
    return PickedFile(file, name)
}

private fun loadPdfExtra(context: Context, file: File, password: String): PDDocument {
    PDFBoxResourceLoader.init(context.applicationContext)
    return try {
        if (password.isEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
    } catch (e: InvalidPasswordException) {
        throw IllegalStateException(
            "This PDF is password-protected. Enter its password and try again.")
    } catch (e: Exception) {
        throw IllegalStateException("Could not open this PDF. (${e.message ?: "unknown error"})")
    }
}

private fun extraOutDir(context: Context): File =
    File(context.cacheDir, "exports/pdfx-${System.currentTimeMillis()}").apply { mkdirs() }

private fun saveExtraToDownloads(context: Context, file: File, mime: String): Boolean {
    if (Build.VERSION.SDK_INT < 29) return false
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, file.name)
        put(MediaStore.Downloads.MIME_TYPE, mime)
        put(MediaStore.Downloads.RELATIVE_PATH, "Download/DigitalRoom")
        put(MediaStore.Downloads.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(
        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
    val ok = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { it.copyTo(out) } } != null
    }.getOrDefault(false)
    if (ok) {
        values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
    }
    return ok
}

/** Append plain-text pages (Helvetica, ASCII-safe) to a PdfBox document. */
private fun addTextPages(doc: PDDocument, text: String) {
    val font = PDType1Font.HELVETICA
    val lines = wrapTextLines(text, 92)
    var idx = 0
    do {
        val page = PDPage(PDRectangle.A4); doc.addPage(page)
        PDPageContentStream(doc, page).use { cs ->
            cs.beginText(); cs.setFont(font, 11f)
            cs.newLineAtOffset(48f, 794f)
            var y = 794f
            while (idx < lines.size && y > 48f) {
                val safe = lines[idx].replace(Regex("[^\\x20-\\x7E]"), "?")
                cs.showText(safe); cs.newLineAtOffset(0f, -15f); y -= 15f; idx++
            }
            cs.endText()
        }
    } while (idx < lines.size)
}

// ---------- Operations ----------
private fun opPdfToWord(context: Context, input: PickedFile, password: String,
                        format: String): Pair<File, String> {
    val text = loadPdfExtra(context, input.file, password).use { doc ->
        PDFTextStripper().getText(doc)
    }.trim()
    if (text.isBlank()) throw IllegalStateException(
        "No extractable text in this PDF — it may be scanned images. " +
            "This tool does not do OCR.")
    val dir = extraOutDir(context)
    val base = pdfBaseName(input.name)
    val file = if (format == "Word (.docx)") {
        File(dir, "$base.docx").also { writeDocx(it, text) }
    } else File(dir, "$base.txt").also { it.writeText(text) }
    return file to "Extracted ${text.length} characters of text. Layout, tables " +
        "and images are not preserved — text only."
}

private fun opWordToPdf(context: Context, input: PickedFile): Pair<File, String> {
    val kind = classifyMergeFile(input.name)
    val text = when (kind) {
        "docx" -> readDocxText(input.file)
        "text" -> input.file.readText()
        else -> throw IllegalStateException("Pick a .docx or .txt file.")
    }.trim()
    if (text.isBlank()) throw IllegalStateException("That file has no text.")
    PDFBoxResourceLoader.init(context.applicationContext)
    val doc = PDDocument()
    try {
        addTextPages(doc, text)
        val file = File(extraOutDir(context), pdfBaseName(input.name) + ".pdf")
        FileOutputStream(file).use { doc.save(it) }
        return file to "Text converted to PDF. Original Word layout, fonts and " +
            "images are not preserved."
    } finally { doc.close() }
}

private fun opMergeFiles(context: Context, inputs: List<PickedFile>,
                         progress: (String) -> Unit): Pair<File, String> {
    require(inputs.isNotEmpty()) { "Pick at least one file." }
    PDFBoxResourceLoader.init(context.applicationContext)
    val doc = PDDocument()
    var skipped = 0
    try {
        inputs.forEachIndexed { idx, picked ->
            progress("Adding ${idx + 1} of ${inputs.size}: ${picked.name}")
            when (classifyMergeFile(picked.name)) {
                "pdf" -> loadPdfExtra(context, picked.file, "").use { src ->
                    for (i in 0 until src.numberOfPages) doc.importPage(src.getPage(i))
                }
                "image" -> {
                    val bmp = decodeScaled(context, Uri.fromFile(picked.file), 2048)
                        ?: throw IllegalStateException("Could not read image \"${picked.name}\".")
                    val jpeg = ByteArrayOutputStream().also {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
                    val image = PDImageXObject.createFromByteArray(doc, jpeg, picked.name)
                    val rect = if (bmp.width > bmp.height)
                        PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                        else PDRectangle.A4
                    val page = PDPage(rect); doc.addPage(page)
                    val scale = minOf((rect.width - 72f) / bmp.width,
                        (rect.height - 72f) / bmp.height)
                    val w = bmp.width * scale; val h = bmp.height * scale
                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(image, (rect.width - w) / 2, (rect.height - h) / 2, w, h) }
                }
                "text" -> addTextPages(doc, picked.file.readText())
                "docx" -> addTextPages(doc, readDocxText(picked.file))
                else -> skipped++
            }
        }
        if (doc.numberOfPages == 0) throw IllegalStateException(
            "Nothing could be merged — pick PDF, image, .txt or .docx files.")
        val file = File(extraOutDir(context), "merged-files.pdf")
        FileOutputStream(file).use { doc.save(it) }
        return file to "Merged into ${doc.numberOfPages} pages" +
            if (skipped > 0) " ($skipped unsupported file(s) skipped)." else "."
    } finally { doc.close() }
}

fun signatureBitmap(strokes: List<List<Offset>>, typedName: String): Bitmap {
    val bmp = Bitmap.createBitmap(640, 220, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    if (typedName.isNotBlank()) {
        val p = Paint().apply {
            color = 0xFF111111.toInt(); textSize = 72f; isAntiAlias = true
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val w = p.measureText(typedName)
        c.drawText(typedName, (640f - w) / 2, 135f, p)
    } else {
        val p = Paint().apply {
            color = 0xFF111111.toInt(); strokeWidth = 5f; isAntiAlias = true
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        strokes.forEach { stroke ->
            if (stroke.size < 2) return@forEach
            val path = android.graphics.Path()
            path.moveTo(stroke.first().x * 640f, stroke.first().y * 220f)
            stroke.drop(1).forEach { path.lineTo(it.x * 640f, it.y * 220f) }
            c.drawPath(path, p)
        }
    }
    return bmp
}

private fun opEsign(context: Context, input: PickedFile, password: String,
                    pageNumber: Int, position: String,
                    signature: Bitmap, signerName: String): Pair<File, String> {
    loadPdfExtra(context, input.file, password).use { doc ->
        require(pageNumber in 1..doc.numberOfPages) {
            "Page must be between 1 and ${doc.numberOfPages}." }
        val page = doc.getPage(pageNumber - 1)
        val box = page.cropBox
        val sigW = 170f; val sigH = 58f
        val x = when (position) {
            "Bottom left", "Top left" -> box.lowerLeftX + 48f
            "Bottom center" -> box.lowerLeftX + (box.width - sigW) / 2
            else -> box.upperRightX - 48f - sigW
        }
        val y = if (position.startsWith("Top")) box.upperRightY - 48f - sigH
                else box.lowerLeftY + 64f
        val image = LosslessFactory.createFromImage(doc, signature)
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND,
            true, true).use { cs ->
            cs.drawImage(image, x, y, sigW, sigH)
            val label = listOf(signerName.trim(),
                "Signed ${LocalDate.now()}").filter { it.isNotBlank() }
                .joinToString(" · ")
            cs.beginText(); cs.setFont(PDType1Font.HELVETICA, 9f)
            cs.setNonStrokingColor(90, 90, 90)
            cs.newLineAtOffset(x, y - 14f)
            cs.showText(label.replace(Regex("[^\\x20-\\x7E]"), "?"))
            cs.endText()
        }
        val file = File(extraOutDir(context), pdfOutputName(input.name, "signed"))
        FileOutputStream(file).use { doc.save(it) }
        return file to "Signature placed on page $pageNumber ($position). " +
            "This is a visual signature image, not a cryptographic digital signature."
    }
}

// ---------- Screen ----------
@Composable
fun PdfExtraScreen(toolId: String, back: () -> Unit, toast: (String) -> Unit) {
    val info = pdfToolInfo(toolId)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputs by remember(toolId) { mutableStateOf<List<PickedFile>>(emptyList()) }
    var password by remember(toolId) { mutableStateOf("") }
    var busy by remember(toolId) { mutableStateOf(false) }
    var status by remember(toolId) { mutableStateOf<String?>(null) }
    var error by remember(toolId) { mutableStateOf<String?>(null) }
    var result by remember(toolId) { mutableStateOf<File?>(null) }
    var resultNote by remember(toolId) { mutableStateOf<String?>(null) }
    // Options
    var wordFormat by remember(toolId) { mutableStateOf("Word (.docx)") }
    var signMode by remember(toolId) { mutableStateOf("Draw") }
    var typedName by remember(toolId) { mutableStateOf("") }
    var signerName by remember(toolId) { mutableStateOf("") }
    var signPage by remember(toolId) { mutableStateOf("1") }
    var signPosition by remember(toolId) { mutableStateOf("Bottom right") }
    var strokes by remember(toolId) { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var currentStroke by remember(toolId) { mutableStateOf<List<Offset>>(emptyList()) }

    val multi = toolId == "mergefiles"
    val pickOne = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; error = null; result = null
            try { inputs = listOf(withContext(Dispatchers.IO) { copyPickedFile(context, uri) }) }
            catch (e: Exception) { error = e.message }
            busy = false
        }
    }
    val pickMany = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            busy = true; error = null; result = null
            try {
                inputs = inputs + withContext(Dispatchers.IO) {
                    uris.map { copyPickedFile(context, it) } }
            } catch (e: Exception) { error = e.message }
            busy = false
        }
    }

    fun mimeFor(file: File): String = when (file.extension.lowercase()) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }

    fun run() {
        if (busy) return
        busy = true; error = null; result = null; resultNote = null; status = "Working…"
        scope.launch {
            try {
                val progress: (String) -> Unit = { msg ->
                    scope.launch(Dispatchers.Main) { status = msg } }
                val out = withContext(Dispatchers.IO) {
                    val first = inputs.firstOrNull()
                        ?: throw IllegalStateException("Pick a file first.")
                    when (toolId) {
                        "pdf2word" -> opPdfToWord(context, first, password, wordFormat)
                        "word2pdf" -> opWordToPdf(context, first)
                        "mergefiles" -> opMergeFiles(context, inputs, progress)
                        "esign" -> {
                            val sig = signatureBitmap(strokes,
                                if (signMode == "Type") typedName.trim() else "")
                            if (signMode == "Draw" && strokes.all { it.size < 2 })
                                throw IllegalStateException("Draw your signature first.")
                            if (signMode == "Type" && typedName.isBlank())
                                throw IllegalStateException("Type your name for the signature.")
                            opEsign(context, first, password,
                                signPage.toIntOrNull()
                                    ?: throw IllegalArgumentException("Page must be a number."),
                                signPosition, sig, signerName)
                        }
                        else -> throw IllegalStateException("Unknown tool.")
                    }
                }
                result = out.first; resultNote = out.second
                toast("Done — file ready")
            } catch (e: Exception) {
                error = e.message ?: "Something went wrong."
            }
            busy = false; status = null
        }
    }

    Screen(info.title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("pdfx-$toolId"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text(info.subtitle + ". On-device only — files never leave your phone.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                PillButton(when {
                    multi -> if (inputs.isEmpty()) "Pick files" else "Add more files"
                    toolId == "word2pdf" -> "Pick .docx / .txt file"
                    inputs.isEmpty() -> "Pick a PDF"
                    else -> "Pick another PDF"
                }, Modifier.fillMaxWidth()) {
                    if (multi) pickMany.launch(arrayOf("*/*"))
                    else pickOne.launch(when (toolId) {
                        "word2pdf" -> arrayOf(
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "text/plain")
                        else -> arrayOf("application/pdf")
                    })
                }
                if (inputs.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    inputs.forEachIndexed { idx, picked ->
                        CardBox(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Description, null, tint = Ink,
                                    modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(picked.name, fontWeight = FontWeight.SemiBold,
                                        color = Ink, fontSize = 14.sp, maxLines = 2)
                                    Text(formatBytes(picked.file.length()) +
                                        if (multi) " · ${classifyMergeFile(picked.name)}" else "",
                                        color = Muted, fontSize = 12.sp)
                                }
                                if (multi) IconButton(onClick = {
                                    inputs = inputs.filterIndexed { i, _ -> i != idx }
                                }) { Icon(Icons.Filled.Close, "Remove", tint = Muted) }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (multi) Text("Merge order is top to bottom. PDFs keep their pages; " +
                        "images become pages; .txt/.docx become text pages.",
                        color = Muted, fontSize = 12.sp)
                }
                if (toolId == "pdf2word" || toolId == "esign") {
                    Spacer(Modifier.height(10.dp))
                    Field(password, { password = it },
                        "PDF password (only if protected)", password = true)
                }
            }
            item {
                Spacer(Modifier.height(14.dp))
                when (toolId) {
                    "pdf2word" -> {
                        SectionLabel("Output format")
                        ChipRow(listOf("Word (.docx)", "Plain text (.txt)"), wordFormat) {
                            wordFormat = it }
                        Text("Text extraction only — layout, tables and images are " +
                            "not preserved. Scanned PDFs need OCR (not included).",
                            color = Muted, fontSize = 12.sp,
                            modifier = Modifier.padding(top = 8.dp))
                    }
                    "word2pdf" -> Text("Reads .docx / .txt text and lays it out as a " +
                        "clean PDF. Original Word formatting and images are not preserved.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    "esign" -> {
                        SectionLabel("Signature")
                        ChipRow(listOf("Draw", "Type"), signMode) { signMode = it }
                        Spacer(Modifier.height(12.dp))
                        if (signMode == "Draw") {
                            Box(Modifier.fillMaxWidth().height(170.dp)
                                .clip(RoundedCornerShape(16.dp)).background(Soft)
                                .border(1.dp, Hairline, RoundedCornerShape(16.dp))) {
                                Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            currentStroke = listOf(Offset(
                                                offset.x / size.width,
                                                offset.y / size.height))
                                        },
                                        onDrag = { change, _ ->
                                            currentStroke = currentStroke + Offset(
                                                (change.position.x / size.width)
                                                    .coerceIn(0f, 1f),
                                                (change.position.y / size.height)
                                                    .coerceIn(0f, 1f))
                                        },
                                        onDragEnd = {
                                            if (currentStroke.size > 1)
                                                strokes = strokes + listOf(currentStroke)
                                            currentStroke = emptyList()
                                        })
                                }) {
                                    (strokes + listOf(currentStroke)).forEach { stroke ->
                                        if (stroke.size > 1) {
                                            val path = Path()
                                            path.moveTo(stroke.first().x * size.width,
                                                stroke.first().y * size.height)
                                            stroke.drop(1).forEach {
                                                path.lineTo(it.x * size.width,
                                                    it.y * size.height) }
                                            drawPath(path, Color(0xFF111111),
                                                style = Stroke(width = 5f, cap = StrokeCap.Round))
                                        }
                                    }
                                }
                                if (strokes.isEmpty() && currentStroke.isEmpty())
                                    Text("Draw your signature here", color = Muted,
                                        fontSize = 13.sp,
                                        modifier = Modifier.align(Alignment.Center))
                            }
                            Spacer(Modifier.height(8.dp))
                            PillButton("Clear signature", Modifier.fillMaxWidth(),
                                dark = false) { strokes = emptyList() }
                        } else {
                            Field(typedName, { typedName = it }, "Type your name")
                            if (typedName.isNotBlank()) Text(typedName, color = Ink,
                                fontSize = 30.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                modifier = Modifier.padding(top = 10.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Field(signerName, { signerName = it },
                            "Printed name under signature (optional)")
                        Spacer(Modifier.height(10.dp))
                        Field(signPage, { signPage = it.filter { c -> c.isDigit() } },
                            "Place on page number")
                        SectionLabel("Position on page")
                        ChipRow(listOf("Bottom right", "Bottom left", "Bottom center",
                            "Top right", "Top left"), signPosition) { signPosition = it }
                        Text("Visual signature image with date — not a cryptographic " +
                            "digital signature.",
                            color = Muted, fontSize = 12.sp,
                            modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            item {
                Spacer(Modifier.height(20.dp))
                PillButton(if (busy) "Working…" else when (toolId) {
                    "esign" -> "Sign PDF"
                    "pdf2word" -> "Convert to Word"
                    "word2pdf" -> "Convert to PDF"
                    else -> "Merge files to PDF"
                }, Modifier.fillMaxWidth()) { if (!busy) run() }
                if (busy) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = Ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(status ?: "Working…", color = Muted, fontSize = 13.sp)
                    }
                }
                error?.let { err ->
                    Spacer(Modifier.height(14.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Couldn't do that", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text(err, color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                }
                resultNote?.let { note ->
                    Spacer(Modifier.height(14.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(note, color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                result?.let { file ->
                    Spacer(Modifier.height(14.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(file.name, fontWeight = FontWeight.SemiBold, color = Ink,
                            fontSize = 14.sp)
                        Text(formatBytes(file.length()), color = Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    PillButton("Save to Downloads", Modifier.fillMaxWidth()) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                saveExtraToDownloads(context, file, mimeFor(file)) }
                            toast(if (ok) "Saved to Download/DigitalRoom"
                                else "Save not available — use Share")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PillButton("Share", Modifier.fillMaxWidth(), dark = false) {
                        runCatching { shareFile(context, file, mimeFor(file), info.title) }
                            .onFailure { toast("No app found to share with") }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
