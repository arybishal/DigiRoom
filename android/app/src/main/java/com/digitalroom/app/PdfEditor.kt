package com.digitalroom.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.util.Matrix
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

// =====================================================================
// PDF Editor (v0.9.2) — a real on-page editor, not a hub list. Opening
// "PDF Editor" goes straight here: upload a PDF, see the rendered page,
// tap a text line to replace it, add text / image / signature, highlight,
// draw, add shapes, cover text, undo, then save/share the edited PDF.
//
// Honest approach, labelled in the UI: PDFs have no editable text flow,
// so "edit text" is an OVERLAY — the original line is covered with a
// filled rectangle and the new text is written on top in a similar size
// and colour (Helvetica/Times/Courier approximation). The original text
// still exists underneath in the file; this is not secure redaction and
// not true in-place text editing. Everything runs on-device (PdfBox-
// Android + PdfRenderer); edits are appended as a new content stream.
//
// Coordinates: every edit op is stored in PDF points with a TOP-LEFT
// origin (x right, y down) relative to the displayed page (crop box).
// Conversion to PDF user space (bottom-left origin) happens only when
// writing the file. Pure model + transforms are unit-tested.
// =====================================================================

// ---------- Pure edit model (unit-tested) ----------

/** Point in page space: PDF points from the page's top-left corner. */
data class PdfPoint(val x: Float, val y: Float)

/** Rectangle in page space (top-left origin, y down). */
data class PdfRectF(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
    val area: Float get() = abs(w * h)
    fun normalized(): PdfRectF = PdfRectF(min(x, right), min(y, bottom), abs(w), abs(h))
    fun padded(pad: Float): PdfRectF =
        PdfRectF(x - pad, y - pad, w + pad * 2, h + pad * 2)
    fun contains(p: PdfPoint, pad: Float = 0f): Boolean =
        p.x >= x - pad && p.x <= right + pad && p.y >= y - pad && p.y <= bottom + pad
    /** Distance from [p] to this rect (0 when inside). */
    fun distanceTo(p: PdfPoint): Float {
        val dx = max(max(x - p.x, 0f), p.x - right)
        val dy = max(max(y - p.y, 0f), p.y - bottom)
        return hypot(dx, dy)
    }
}

enum class PdfEditKind {
    REPLACE_TEXT, ADD_TEXT, COVER, HIGHLIGHT, DRAW, RECT, ELLIPSE, LINE, IMAGE
}

/**
 * One edit on one page. [rect] is the bounding box in page space; for
 * text ops [baselineY] is the text baseline (page space, y down), for
 * DRAW/LINE [points] holds the path, for IMAGE [imagePath] is a local
 * PNG/JPEG in app cache that gets embedded on save.
 */
data class PdfEditOp(
    val id: String,
    val page: Int,
    val kind: PdfEditKind,
    val rect: PdfRectF,
    val text: String = "",
    val fontSize: Float = 14f,
    val colorArgb: Int = 0xFF111111.toInt(),
    val coverColorArgb: Int = 0xFFFFFFFF.toInt(),
    val strokeWidth: Float = 2.5f,
    val baselineY: Float = -1f,
    val bold: Boolean = false,
    val serif: Boolean = false,
    val points: List<PdfPoint> = emptyList(),
    val imagePath: String? = null,
    // v0.9.3 flexible editor
    val fontId: String? = null,
    val italic: Boolean = false,
    val align: Int = 0,               // 0 left, 1 centre, 2 right
    val letterSpacing: Float = 0f,    // points
    val lineSpacing: Float = 1.15f,   // × font size
    val rotation: Float = 0f,         // degrees, clockwise on screen
    val opacity: Float = 1f,
    val hidden: Boolean = false
) {
    /** Baseline to draw text on; defaults to near the bottom of [rect]. */
    fun effectiveBaseline(): Float =
        if (baselineY >= 0f) baselineY else rect.y + fontSize * 0.95f
}

/** Undo/redo over whole op-list snapshots (ops are immutable). */
data class PdfEditHistory(
    val ops: List<PdfEditOp> = emptyList(),
    val undoStack: List<List<PdfEditOp>> = emptyList(),
    val redoStack: List<List<PdfEditOp>> = emptyList()
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    fun add(op: PdfEditOp): PdfEditHistory = replace(ops + op)
    fun replace(newOps: List<PdfEditOp>): PdfEditHistory =
        if (newOps == ops) this
        else PdfEditHistory(newOps, undoStack + listOf(ops), emptyList())
    fun undo(): PdfEditHistory =
        if (!canUndo) this
        else PdfEditHistory(undoStack.last(), undoStack.dropLast(1),
            redoStack + listOf(ops))
    fun redo(): PdfEditHistory =
        if (!canRedo) this
        else PdfEditHistory(redoStack.last(), undoStack + listOf(ops),
            redoStack.dropLast(1))
    fun opsOnPage(page: Int): List<PdfEditOp> = ops.filter { it.page == page }
}

/** View pixels -> page points (clamped onto the page). */
fun viewToPdf(px: Float, py: Float, viewW: Float, viewH: Float,
              pageW: Float, pageH: Float): PdfPoint {
    if (viewW <= 0f || viewH <= 0f) return PdfPoint(0f, 0f)
    return PdfPoint(
        (px / viewW * pageW).coerceIn(0f, pageW),
        (py / viewH * pageH).coerceIn(0f, pageH))
}

/** Page points -> view pixels. */
fun pdfToView(p: PdfPoint, viewW: Float, viewH: Float,
              pageW: Float, pageH: Float): PdfPoint {
    if (pageW <= 0f || pageH <= 0f) return PdfPoint(0f, 0f)
    return PdfPoint(p.x / pageW * viewW, p.y / pageH * viewH)
}

fun rectFromDrag(a: PdfPoint, b: PdfPoint): PdfRectF =
    PdfRectF(min(a.x, b.x), min(a.y, b.y), abs(b.x - a.x), abs(b.y - a.y))

fun clampRectToPage(rect: PdfRectF, pageW: Float, pageH: Float): PdfRectF {
    val r = rect.normalized()
    val x = r.x.coerceIn(0f, max(0f, pageW - 1f))
    val y = r.y.coerceIn(0f, max(0f, pageH - 1f))
    return PdfRectF(x, y, min(r.w, pageW - x), min(r.h, pageH - y))
}

/** Page-space point -> PDF user space (bottom-left origin). */
fun topLeftToPdf(p: PdfPoint, cropLeft: Float, cropTop: Float): PdfPoint =
    PdfPoint(cropLeft + p.x, cropTop - p.y)

/** Page-space rect -> PDF user-space rect (y is the BOTTOM edge). */
fun rectToPdf(rect: PdfRectF, cropLeft: Float, cropTop: Float): PdfRectF {
    val r = rect.normalized()
    return PdfRectF(cropLeft + r.x, cropTop - r.y - r.h, r.w, r.h)
}

/** One extracted glyph with its position (baseline from page top). */
data class PdfChar(
    val page: Int,
    val x: Float,
    val baselineY: Float,
    val width: Float,
    val height: Float,
    val fontSize: Float,
    val text: String,
    val colorArgb: Int = 0xFF111111.toInt(),
    val bold: Boolean = false,
    val serif: Boolean = false,
    val fontName: String = ""
)

/** A tappable line of existing text on a page. */
data class PdfTextLine(
    val page: Int,
    val text: String,
    val rect: PdfRectF,
    val baselineY: Float,
    val fontSize: Float,
    val colorArgb: Int,
    val bold: Boolean,
    val serif: Boolean,
    val fontName: String = ""
)

/**
 * Group extracted glyphs into lines: cluster by baseline, sort by x,
 * insert spaces for word gaps, and split at column-sized gaps so a
 * two-column layout does not become one giant line.
 */
fun groupTextLines(chars: List<PdfChar>): List<PdfTextLine> {
    val usable = chars.filter { it.text.isNotEmpty() && it.fontSize > 0f }
    if (usable.isEmpty()) return emptyList()
    val byPage = usable.groupBy { it.page }
    val out = mutableListOf<PdfTextLine>()
    for ((page, pageChars) in byPage) {
        val sorted = pageChars.sortedWith(
            compareBy<PdfChar> { it.baselineY }.thenBy { it.x })
        val clusters = mutableListOf<MutableList<PdfChar>>()
        for (c in sorted) {
            val cluster = clusters.lastOrNull()
            val tol = max(2f, 0.4f * c.fontSize)
            if (cluster != null &&
                abs(c.baselineY - cluster.first().baselineY) <= tol) {
                cluster += c
            } else clusters += mutableListOf(c)
        }
        for (cluster in clusters) {
            val line = cluster.sortedBy { it.x }
            // Split into segments at large horizontal gaps (columns).
            var segment = mutableListOf<PdfChar>()
            fun flush() {
                if (segment.isNotEmpty()) buildLine(page, segment)?.let { out += it }
                segment = mutableListOf()
            }
            for (c in line) {
                val prev = segment.lastOrNull()
                if (prev != null) {
                    val gap = c.x - (prev.x + prev.width)
                    if (gap > max(28f, 2.5f * c.fontSize)) flush()
                }
                segment += c
            }
            flush()
        }
    }
    return out.sortedWith(compareBy<PdfTextLine> { it.page }
        .thenBy { it.baselineY }.thenBy { it.rect.x })
}

private fun buildLine(page: Int, segment: List<PdfChar>): PdfTextLine? {
    val sb = StringBuilder()
    var prev: PdfChar? = null
    for (c in segment) {
        val p = prev
        if (p != null) {
            val gap = c.x - (p.x + p.width)
            if (gap > 0.25f * c.fontSize &&
                !p.text.endsWith(" ") && !c.text.startsWith(" ")) sb.append(' ')
        }
        sb.append(c.text)
        prev = c
    }
    val text = sb.toString().trim()
    if (text.isEmpty()) return null
    val fontSize = segment.maxOf { it.fontSize }
    val baseline = segment.map { it.baselineY }.average().toFloat()
    val left = segment.minOf { it.x }
    val right = segment.maxOf { it.x + it.width }
    val inked = segment.filter { it.text.isNotBlank() }
    val color = inked.groupingBy { it.colorArgb }.eachCount()
        .maxByOrNull { it.value }?.key ?: 0xFF111111.toInt()
    return PdfTextLine(
        page = page, text = text,
        rect = PdfRectF(left, baseline - fontSize * 0.95f,
            max(1f, right - left), fontSize * 1.3f),
        baselineY = baseline, fontSize = fontSize, colorArgb = color,
        bold = inked.count { it.bold } * 2 >= inked.size && inked.isNotEmpty(),
        serif = inked.count { it.serif } * 2 >= inked.size && inked.isNotEmpty(),
        fontName = inked.groupingBy { it.fontName }.eachCount()
            .maxByOrNull { it.value }?.key ?: "")
}

/** Line tapped at [point]: smallest containing line, else nearest within reach. */
fun findLineAt(lines: List<PdfTextLine>, point: PdfPoint,
               pad: Float = 6f, maxDistance: Float = 16f): PdfTextLine? {
    val containing = lines.filter { it.rect.contains(point, pad) }
    if (containing.isNotEmpty()) return containing.minByOrNull { it.rect.area }
    return lines.minByOrNull { it.rect.distanceTo(point) }
        ?.takeIf { it.rect.distanceTo(point) <= maxDistance }
}

/** Topmost edit element at [point] (later ops draw on top). */
fun findOpAt(ops: List<PdfEditOp>, point: PdfPoint,
             pad: Float = 8f): PdfEditOp? =
    ops.asReversed().firstOrNull { op ->
        !op.hidden && when (op.kind) {
            PdfEditKind.DRAW, PdfEditKind.LINE ->
                op.points.any { hypot(it.x - point.x, it.y - point.y) <= pad + 6f }
            else -> op.rect.contains(point, pad)
        }
    }

/** Move/resize/rotate an op, keeping baseline and path points in sync. */
fun transformOp(op: PdfEditOp, dx: Float = 0f, dy: Float = 0f,
                scale: Float = 1f, rotation: Float? = null): PdfEditOp {
    val cx = op.rect.x + op.rect.w / 2f
    val cy = op.rect.y + op.rect.h / 2f
    val w = max(4f, op.rect.w * scale)
    val h = max(4f, op.rect.h * scale)
    return op.copy(
        rect = PdfRectF(cx - w / 2f + dx, cy - h / 2f + dy, w, h),
        fontSize = (op.fontSize * scale).coerceIn(4f, 200f),
        baselineY = if (op.baselineY >= 0f)
            cy + (op.baselineY - cy) * scale + dy else op.baselineY,
        points = op.points.map {
            PdfPoint(cx + (it.x - cx) * scale + dx,
                     cy + (it.y - cy) * scale + dy) },
        rotation = rotation ?: op.rotation)
}

/** Built-in PDF font that best approximates the original line. */
fun pdfFontName(bold: Boolean, serif: Boolean): String = when {
    serif && bold -> "Times-Bold"
    serif -> "Times-Roman"
    bold -> "Helvetica-Bold"
    else -> "Helvetica"
}

/**
 * Text the built-in WinAnsi fonts can actually write. Anything else
 * (e.g. Devanagari, emoji) becomes "?" — the UI warns before saving.
 */
fun sanitizePdfText(text: String): String = buildString {
    for (c in text) {
        when {
            c == '\n' || c == '\r' || c == '\t' -> append(' ')
            c.code in 0x20..0x7E || c.code in 0xA0..0xFF -> append(c)
            else -> append('?')
        }
    }
}.trim()

fun pdfTextUnsupported(text: String): Boolean =
    text.any { it.code > 0xFF || (it.code in 0x7F..0x9F) }

/**
 * Shrink [baseSize] so [text] roughly fits [maxWidth] points
 * (average glyph ≈ 0.52 × font size for Helvetica-like fonts),
 * never below 60% of the original size.
 */
fun fitFontSize(text: String, baseSize: Float, maxWidth: Float): Float {
    if (text.isEmpty() || maxWidth <= 0f) return baseSize
    val estWidth = text.length * 0.52f * baseSize
    if (estWidth <= maxWidth) return baseSize
    return max(baseSize * 0.6f, baseSize * maxWidth / estWidth)
}

/** Rect for placing an image centred at [center], aspect preserved. */
fun fitImageRect(center: PdfPoint, imageW: Int, imageH: Int,
                 pageW: Float, pageH: Float,
                 maxWidthFraction: Float = 0.45f): PdfRectF {
    val aspect = if (imageH > 0) imageW.toFloat() / imageH else 1f
    var w = min(pageW * maxWidthFraction, pageW - 24f).coerceAtLeast(24f)
    var h = w / aspect
    val maxH = pageH * 0.4f
    if (h > maxH) { h = maxH; w = h * aspect }
    return clampRectToPage(
        PdfRectF(center.x - w / 2, center.y - h / 2, w, h), pageW, pageH)
}

fun argbRed(argb: Int): Int = (argb shr 16) and 0xFF
fun argbGreen(argb: Int): Int = (argb shr 8) and 0xFF
fun argbBlue(argb: Int): Int = argb and 0xFF

/** Ink palette for text / drawing / shapes (name to ARGB). */
val EDITOR_COLORS: List<Pair<String, Int>> = listOf(
    "Black" to 0xFF111111.toInt(), "Grey" to 0xFF666666.toInt(),
    "Red" to 0xFFD92D20.toInt(), "Orange" to 0xFFF79009.toInt(),
    "Green" to 0xFF12805C.toInt(), "Blue" to 0xFF175CD3.toInt(),
    "Purple" to 0xFF6941C6.toInt(), "White" to 0xFFFFFFFF.toInt())

/** Translucent highlight palette (name to ARGB). */
val HIGHLIGHT_COLORS: List<Pair<String, Int>> = listOf(
    "Yellow" to 0xFFFFE14D.toInt(), "Lime" to 0xFFB7F04D.toInt(),
    "Cyan" to 0xFF6FE3F7.toInt(), "Pink" to 0xFFFFB3D9.toInt(),
    "Orange" to 0xFFFFC46B.toInt())

// ---------- Document plumbing (blocking; call on IO) ----------

data class PdfPageGeom(val width: Float, val height: Float, val rotation: Int) {
    /** Size as displayed (rotation applied), matching PdfRenderer. */
    val displayWidth: Float get() = if (rotation % 180 == 0) width else height
    val displayHeight: Float get() = if (rotation % 180 == 0) height else width
}

class PdfEditorDoc(
    val input: PdfPicked,
    val pages: List<PdfPageGeom>,
    val renderFile: File
) {
    val pageCount: Int get() = pages.size
    val hasRotatedPages: Boolean get() = pages.any { it.rotation % 360 != 0 }
}

private fun openEditorDoc(context: Context, input: PdfPicked,
                          password: String): PdfEditorDoc {
    val pages = loadPdf(context, input.file, password).use { doc ->
        require(doc.numberOfPages > 0) { "This PDF has no pages." }
        (0 until doc.numberOfPages).map { i ->
            val page = doc.getPage(i)
            PdfPageGeom(page.cropBox.width, page.cropBox.height, page.rotation)
        }
    }
    // Decrypted temp copy so PdfRenderer can preview protected PDFs.
    val renderFile = renderableFile(context, input, password)
    return PdfEditorDoc(input, pages, renderFile)
}

/** Render one page for preview. Opens/closes the renderer each time. */
private fun renderEditorPage(doc: PdfEditorDoc, pageIndex: Int,
                             targetWidthPx: Int = 1500): Bitmap {
    val geom = doc.pages[pageIndex]
    val scale = (targetWidthPx / max(1f, geom.displayWidth)).coerceIn(0.4f, 6f)
    val pfd = ParcelFileDescriptor.open(
        doc.renderFile, ParcelFileDescriptor.MODE_READ_ONLY)
    PdfRenderer(pfd).use { renderer ->
        return renderPage(renderer, pageIndex.coerceIn(0, renderer.pageCount - 1), scale)
    }
}

/** Collect glyphs with positions + non-stroking colour for one page. */
private class LineStripper(private val pageIndex: Int) : PDFTextStripper() {
    val chars = mutableListOf<PdfChar>()
    override fun processTextPosition(text: TextPosition) {
        super.processTextPosition(text)
        val unicode = text.unicode ?: return
        if (unicode.isEmpty()) return
        // Only horizontal text can be tapped/replaced as a line.
        val dir = text.dir
        if (dir != 0f && dir != 180f) return
        val fontSize = text.fontSizeInPt.toFloat()
            .takeIf { it > 0f } ?: (text.heightDir / 0.7f)
        if (fontSize <= 0f) return
        val color = runCatching {
            val pdColor = graphicsState.nonStrokingColor
            val rgb = pdColor.colorSpace.toRGB(pdColor.components)
            (0xFF shl 24) or
                ((rgb[0].coerceIn(0f, 1f) * 255).toInt() shl 16) or
                ((rgb[1].coerceIn(0f, 1f) * 255).toInt() shl 8) or
                (rgb[2].coerceIn(0f, 1f) * 255).toInt()
        }.getOrDefault(0xFF111111.toInt())
        val fontName = runCatching { text.font?.name ?: "" }.getOrDefault("")
        chars += PdfChar(
            page = pageIndex,
            x = text.xDirAdj,
            baselineY = text.yDirAdj,
            width = text.widthDirAdj,
            height = text.heightDir,
            fontSize = fontSize,
            text = unicode,
            colorArgb = color,
            bold = fontName.contains("Bold", ignoreCase = true),
            serif = listOf("Times", "Serif", "Georgia", "Roman", "Garamond")
                .any { fontName.contains(it, ignoreCase = true) },
            fontName = fontName)
    }
}

private fun extractLines(context: Context, doc: PdfEditorDoc,
                         password: String, pageIndex: Int): List<PdfTextLine> =
    loadPdf(context, doc.input.file, password).use { pdf ->
        val stripper = LineStripper(pageIndex).apply {
            sortByPosition = true
            startPage = pageIndex + 1
            endPage = pageIndex + 1
        }
        runCatching { stripper.getText(pdf) }
        groupTextLines(stripper.chars)
    }

// ---------- Writing edits back (appended content stream) ----------

private fun type1Font(bold: Boolean, serif: Boolean): PDType1Font =
    when (pdfFontName(bold, serif)) {
        "Times-Bold" -> PDType1Font.TIMES_BOLD
        "Times-Roman" -> PDType1Font.TIMES_ROMAN
        "Helvetica-Bold" -> PDType1Font.HELVETICA_BOLD
        else -> PDType1Font.HELVETICA
    }

private fun PDPageContentStream.fillRectPdf(rect: PdfRectF, argb: Int) {
    setNonStrokingColor(argbRed(argb), argbGreen(argb), argbBlue(argb))
    addRect(rect.x, rect.y, rect.w, rect.h)
    fill()
}

private fun PDPageContentStream.strokeEllipsePdf(rect: PdfRectF) {
    val cx = rect.x + rect.w / 2f
    val cy = rect.y + rect.h / 2f
    val rx = rect.w / 2f
    val ry = rect.h / 2f
    val k = 0.5523f
    moveTo(cx + rx, cy)
    curveTo(cx + rx, cy + ry * k, cx + rx * k, cy + ry, cx, cy + ry)
    curveTo(cx - rx * k, cy + ry, cx - rx, cy + ry * k, cx - rx, cy)
    curveTo(cx - rx, cy - ry * k, cx - rx * k, cy - ry, cx, cy - ry)
    curveTo(cx + rx * k, cy - ry, cx + rx, cy - ry * k, cx + rx, cy)
    closePath()
    stroke()
}

/** Bundled Plus Jakarta Sans extracted to cache so PdfBox can embed it. */
private fun bundledJakartaFile(context: Context, bold: Boolean): File {
    val dir = File(context.filesDir, "pdf-fonts").apply { mkdirs() }
    val file = File(dir, if (bold) "plus-jakarta-sans-700.ttf"
                         else "plus-jakarta-sans-400.ttf")
    if (!file.exists() || file.length() < 10_000) {
        val res = if (bold) R.font.plus_jakarta_sans_700
                  else R.font.plus_jakarta_sans_400
        context.resources.openRawResource(res).use { input ->
            file.outputStream().use { input.copyTo(it) } }
    }
    return file
}

/** Embedded TTF for [op] when its font is downloaded/bundled, else null. */
private fun embeddedFont(context: Context, doc: PDDocument, op: PdfEditOp,
                         cache: MutableMap<String, PDFont>): PDFont? {
    val entry = op.fontId?.let { pdfFontById(it) } ?: return null
    val key = "${entry.id}-${op.bold}-${op.italic}"
    cache[key]?.let { return it }
    val file = when {
        entry.id == "plus-jakarta-sans" ->
            runCatching { bundledJakartaFile(context, op.bold) }.getOrNull()
        else -> listOf(
            pdfFontFile(context, entry, op.bold, op.italic),
            pdfFontFile(context, entry, op.bold, false),
            pdfFontFile(context, entry, false, op.italic),
            pdfFontFile(context, entry, false, false))
            .firstOrNull { it.exists() && it.length() > 10_000 }
    } ?: return null
    val font = runCatching { PDType0Font.load(doc, file) }.getOrNull()
        ?: return null
    cache[key] = font
    return font
}

private fun drawOpPdf(context: Context, doc: PDDocument,
                      cs: PDPageContentStream, op: PdfEditOp,
                      cropLeft: Float, cropTop: Float,
                      fontCache: MutableMap<String, PDFont>) {
    if (op.hidden) return
    val rectPdf = rectToPdf(op.rect, cropLeft, cropTop)
    cs.saveGraphicsState()
    if (op.opacity < 0.999f) {
        cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply {
            nonStrokingAlphaConstant = op.opacity.coerceIn(0.05f, 1f)
            strokingAlphaConstant = op.opacity.coerceIn(0.05f, 1f)
        })
    }
    if (op.rotation != 0f) {
        // Screen-clockwise rotation = negative angle in PDF space,
        // around the element centre.
        val cx = cropLeft + op.rect.x + op.rect.w / 2f
        val cy = cropTop - (op.rect.y + op.rect.h / 2f)
        cs.transform(Matrix.getRotateInstance(
            Math.toRadians(-op.rotation.toDouble()), cx, cy))
    }
    when (op.kind) {
        PdfEditKind.COVER -> cs.fillRectPdf(rectPdf, op.coverColorArgb)
        PdfEditKind.REPLACE_TEXT, PdfEditKind.ADD_TEXT -> {
            if (op.kind == PdfEditKind.REPLACE_TEXT)
                cs.fillRectPdf(rectPdf, op.coverColorArgb)
            val embedded = embeddedFont(context, doc, op, fontCache)
            val font: PDFont = embedded ?: type1Font(op.bold, op.serif)
            val lines = op.text.split("\n").map {
                if (embedded != null) it.trim() else sanitizePdfText(it) }
                .filter { it.isNotEmpty() }
            if (lines.isNotEmpty()) {
                cs.beginText()
                cs.setFont(font, op.fontSize)
                if (op.letterSpacing != 0f)
                    cs.setCharacterSpacing(op.letterSpacing)
                cs.setNonStrokingColor(
                    argbRed(op.colorArgb), argbGreen(op.colorArgb),
                    argbBlue(op.colorArgb))
                lines.forEachIndexed { i, line ->
                    val lineW = runCatching {
                        font.getStringWidth(line) / 1000f * op.fontSize +
                            op.letterSpacing * line.length
                    }.getOrDefault(line.length * 0.52f * op.fontSize)
                    val xOff = when (op.align) {
                        1 -> max(0f, (op.rect.w - lineW) / 2f)
                        2 -> max(0f, op.rect.w - lineW)
                        else -> 0f
                    }
                    val baseline = op.effectiveBaseline() +
                        i * op.fontSize * op.lineSpacing
                    cs.setTextMatrix(Matrix.getTranslateInstance(
                        cropLeft + op.rect.x + xOff, cropTop - baseline))
                    runCatching { cs.showText(line) }.onFailure {
                        // Glyph missing in this font: write sanitized text
                        // in the built-in font instead of failing the save.
                        cs.setFont(type1Font(op.bold, op.serif), op.fontSize)
                        cs.setTextMatrix(Matrix.getTranslateInstance(
                            cropLeft + op.rect.x + xOff, cropTop - baseline))
                        runCatching { cs.showText(sanitizePdfText(line)) }
                        cs.setFont(font, op.fontSize)
                    }
                }
                cs.endText()
            }
        }
        PdfEditKind.HIGHLIGHT -> {
            cs.saveGraphicsState()
            cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply {
                nonStrokingAlphaConstant = 0.35f
            })
            cs.fillRectPdf(rectPdf, op.colorArgb)
            cs.restoreGraphicsState()
        }
        PdfEditKind.RECT, PdfEditKind.ELLIPSE -> {
            cs.setStrokingColor(argbRed(op.colorArgb),
                argbGreen(op.colorArgb), argbBlue(op.colorArgb))
            cs.setLineWidth(op.strokeWidth)
            if (op.kind == PdfEditKind.RECT) {
                cs.addRect(rectPdf.x, rectPdf.y, rectPdf.w, rectPdf.h)
                cs.stroke()
            } else cs.strokeEllipsePdf(rectPdf)
        }
        PdfEditKind.LINE, PdfEditKind.DRAW -> {
            if (op.points.isEmpty()) return
            cs.setStrokingColor(argbRed(op.colorArgb),
                argbGreen(op.colorArgb), argbBlue(op.colorArgb))
            cs.setLineWidth(op.strokeWidth)
            if (op.points.size == 1) {
                val p = topLeftToPdf(op.points[0], cropLeft, cropTop)
                val r = max(1f, op.strokeWidth / 2f)
                cs.fillRectPdf(PdfRectF(p.x - r, p.y - r, r * 2, r * 2),
                    op.colorArgb)
            } else {
                val first = topLeftToPdf(op.points[0], cropLeft, cropTop)
                cs.moveTo(first.x, first.y)
                op.points.drop(1).forEach { pt ->
                    val p = topLeftToPdf(pt, cropLeft, cropTop)
                    cs.lineTo(p.x, p.y)
                }
                cs.stroke()
            }
        }
        PdfEditKind.IMAGE -> {
            val path = op.imagePath ?: return
            val bmp = decodeFileScaled(path, 1600)
                ?: throw IllegalStateException(
                    "An added image could not be read — remove it and add it again.")
            val image = if (bmp.hasAlpha())
                LosslessFactory.createFromImage(doc, bmp)
            else JPEGFactory.createFromImage(doc, bmp, 0.88f)
            cs.drawImage(image, rectPdf.x, rectPdf.y, rectPdf.w, rectPdf.h)
        }
    }
    cs.restoreGraphicsState()
}

/**
 * Apply [ops] to a copy of the PDF and return the edited file.
 * A password-protected source is saved WITHOUT its password (the UI
 * says so) — silently keeping unknown encryption settings would be worse.
 */
private fun applyPdfEdits(context: Context, doc: PdfEditorDoc,
                          password: String, ops: List<PdfEditOp>): File {
    require(ops.isNotEmpty()) { "Make at least one edit first." }
    loadPdf(context, doc.input.file, password).use { pdf ->
        if (password.isNotEmpty()) pdf.setAllSecurityToBeRemoved(true)
        for ((pageIndex, pageOps) in ops.groupBy { it.page }) {
            if (pageIndex !in 0 until pdf.numberOfPages) continue
            val page = pdf.getPage(pageIndex)
            val crop = page.cropBox
            PDPageContentStream(pdf, page,
                PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                val fontCache = mutableMapOf<String, PDFont>()
                pageOps.forEach { op ->
                    drawOpPdf(context, pdf, cs, op,
                        crop.lowerLeftX, crop.upperRightY, fontCache)
                }
            }
        }
        return saveDoc(pdf, outDir(context),
            pdfOutputName(doc.input.name, "edited"))
    }
}

private fun decodeFileScaled(path: String, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
    return BitmapFactory.decodeFile(path,
        BitmapFactory.Options().apply { inSampleSize = sample })
}

/** Persist a picked/drawn image into cache so ops can embed it on save. */
private fun storeEditorImage(context: Context, bmp: Bitmap,
                             signature: Boolean): File {
    val dir = File(context.cacheDir, "pdf-editor-images").apply { mkdirs() }
    val file = File(dir, "${System.currentTimeMillis()}-" +
        if (signature) "signature.png" else "image.png")
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file
}

// ---------- Editor UI ----------

private enum class EditorMode(val label: String, val icon: ImageVector,
                              val hint: String) {
    SELECT("Select", Icons.Filled.PanTool,
        "Tap an element to select it, drag to move. Pinch to zoom, " +
            "two fingers to pan — in every tool."),
    EDIT_TEXT("Edit text", Icons.Filled.Edit,
        "Tap a highlighted text line to replace it. Overlay edit: the " +
            "original is covered and new text written on top in a similar " +
            "size and colour."),
    ADD_TEXT("Add text", Icons.Filled.TextFields,
        "Tap anywhere on the page to place new text."),
    HIGHLIGHT("Highlight", Icons.Filled.Highlight,
        "Drag across text to highlight it."),
    DRAW("Draw", Icons.Filled.Draw, "Drag on the page to draw freehand."),
    RECT("Box", Icons.Filled.CropSquare, "Drag to draw a rectangle."),
    ELLIPSE("Circle", Icons.Filled.RadioButtonUnchecked,
        "Drag to draw a circle or ellipse."),
    LINE("Line", Icons.Filled.Remove, "Drag to draw a straight line."),
    COVER("Cover", Icons.Filled.Block,
        "Tap a text line to cover/delete it, or drag a white cover box. " +
            "Covering hides text visually — it does not securely erase it."),
    IMAGE("Image", Icons.Filled.Image,
        "Pick an image, then tap the page to place it."),
    SELECT_TEXT("Copy text", Icons.Filled.ContentCopy,
        "Drag a box over text to select it, then copy."),
    ERASER("Eraser", Icons.Filled.AutoFixOff,
        "Drag over your pen strokes to erase them."),
    SIGN("Sign", Icons.Filled.Fingerprint,
        "Draw your signature, then tap the page to place it. Visual " +
            "signature only, not a cryptographic digital signature.")
}

private class PendingPlacement(val file: File, val width: Int,
                               val height: Int, val signature: Boolean)

@Composable
private fun EditorModeChip(mode: EditorMode, selected: Boolean,
                           onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(18.dp))
            .background(if (selected) Accent else Soft)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(mode.icon, mode.label,
            tint = if (selected) OnAccent else Ink,
            modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(mode.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) OnAccent else Ink, maxLines = 1)
    }
}

@Composable
private fun ColorPalette(colors: List<Pair<String, Int>>, selected: Int,
                         onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val all = if (colors.any { it.second == selected }) colors
                  else listOf("Current" to selected) + colors
        all.forEach { (name, argb) ->
            Box(Modifier.size(30.dp).clip(CircleShape)
                .background(Color(argb))
                .border(if (argb == selected) 3.dp else 1.dp,
                    if (argb == selected) Ink else Hairline, CircleShape)
                .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center) {
                if (argb == selected) Icon(Icons.Filled.Check, name,
                    tint = if (argb == 0xFFFFFFFF.toInt() ||
                        argb == 0xFFFFE14D.toInt()) Color.Black else Color.White,
                    modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EditorActionButton(text: String, modifier: Modifier = Modifier,
                               dark: Boolean = true, enabled: Boolean = true,
                               onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (dark) Accent else Soft,
            contentColor = if (dark) OnAccent else Ink,
            disabledContainerColor = Soft, disabledContentColor = Muted),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp, pressedElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PdfEditorScreen(update: ((AppData) -> AppData) -> Unit,
                    back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf<PdfPicked?>(null) }
    var password by remember { mutableStateOf("") }
    var openedPassword by remember { mutableStateOf("") }
    var doc by remember { mutableStateOf<PdfEditorDoc?>(null) }
    var page by remember { mutableStateOf(0) }
    var mode by remember { mutableStateOf(EditorMode.EDIT_TEXT) }
    var history by remember { mutableStateOf(PdfEditHistory()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var linesByPage by remember {
        mutableStateOf<Map<Int, List<PdfTextLine>>>(emptyMap()) }
    var inkColor by remember { mutableStateOf(EDITOR_COLORS[0].second) }
    var highlightColor by remember { mutableStateOf(HIGHLIGHT_COLORS[0].second) }
    var strokeWidth by remember { mutableStateOf(2.5f) }
    var pending by remember { mutableStateOf<PendingPlacement?>(null) }
    var dragPreview by remember { mutableStateOf<List<PdfPoint>>(emptyList()) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var resultOps by remember { mutableStateOf<List<PdfEditOp>>(emptyList()) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showSignaturePad by remember { mutableStateOf(false) }
    // Text dialog state (shared by replace / add)
    var replaceLine by remember { mutableStateOf<PdfTextLine?>(null) }
    var addTextAt by remember { mutableStateOf<PdfPoint?>(null) }
    var dialogText by remember { mutableStateOf("") }
    var dialogSize by remember { mutableStateOf(16f) }
    var dialogColor by remember { mutableStateOf(EDITOR_COLORS[0].second) }
    var dialogBold by remember { mutableStateOf(false) }
    var fitWidth by remember { mutableStateOf(true) }
    // Decoded previews for IMAGE ops, keyed by op id.
    var opBitmaps by remember { mutableStateOf<Map<String, Bitmap?>>(emptyMap()) }
    // v0.9.3 flexible editor state
    var fullscreen by remember { mutableStateOf(true) }
    var viewport by remember { mutableStateOf(PdfViewport()) }
    var continuous by remember { mutableStateOf(false) }
    var selectedOpId by remember { mutableStateOf<String?>(null) }
    var movePreview by remember { mutableStateOf<PdfPoint?>(null) }
    var selectedPages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var thumbs by remember { mutableStateOf<Map<Int, Bitmap>>(emptyMap()) }
    var pageBitmaps by remember { mutableStateOf<Map<Int, Bitmap>>(emptyMap()) }
    var showLayers by remember { mutableStateOf(false) }
    var showFontPicker by remember { mutableStateOf(false) }
    var dialogFontId by remember { mutableStateOf<String?>(null) }
    var dialogItalic by remember { mutableStateOf(false) }
    var dialogAlign by remember { mutableStateOf(0) }
    var dialogLetterSpacing by remember { mutableStateOf(0f) }
    var dialogLineSpacing by remember { mutableStateOf(1.15f) }
    var penType by remember { mutableStateOf("Pen") }
    var penOpacity by remember { mutableStateOf(1f) }
    var eraserSize by remember { mutableStateOf(14f) }
    var selectedText by remember { mutableStateOf("") }
    var confirmDeletePages by remember { mutableStateOf(false) }
    var fontFamilies by remember {
        mutableStateOf<Map<String, FontFamily>>(emptyMap()) }
    var downloadingFont by remember { mutableStateOf<String?>(null) }
    var editingOpId by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    val currentDoc = doc
    val geom = currentDoc?.pages?.getOrNull(page)
    val pageLines = linesByPage[page] ?: emptyList()
    val resultCurrent = resultFile?.takeIf { resultOps == history.ops }

    fun resetForNewDoc() {
        doc = null; page = 0; history = PdfEditHistory()
        linesByPage = emptyMap(); pageBitmap = null; pending = null
        resultFile = null; resultOps = emptyList(); dragPreview = emptyList()
    }

    fun openDoc(picked: PdfPicked, pwd: String) {
        busy = true; error = null
        scope.launch {
            try {
                val opened = withContext(Dispatchers.IO) {
                    openEditorDoc(context, picked, pwd) }
                resetForNewDoc()
                doc = opened; openedPassword = pwd
                toast("Opened ${picked.name} — ${opened.pageCount} pages")
            } catch (e: Exception) {
                error = e.message ?: "Could not open this PDF."
            }
            busy = false
        }
    }

    val pickPdf = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; error = null
            try {
                val picked = withContext(Dispatchers.IO) { copyPicked(context, uri) }
                input = picked; password = ""
                busy = false
                openDoc(picked, "")
            } catch (e: Exception) {
                error = e.message; busy = false
            }
        }
    }
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; error = null
            try {
                val placement = withContext(Dispatchers.IO) {
                    val picked = copyPicked(context, uri, image = true)
                    val bmp = decodeScaled(context, Uri.fromFile(picked.file), 1600)
                        ?: throw IllegalStateException("Could not read that image.")
                    PendingPlacement(storeEditorImage(context, bmp, false),
                        bmp.width, bmp.height, signature = false)
                }
                pending = placement; mode = EditorMode.IMAGE
                toast("Image ready — tap the page to place it")
            } catch (e: Exception) { error = e.message }
            busy = false
        }
    }
    var pendingSave by remember { mutableStateOf<File?>(null) }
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

    // Render current page at zoom-appropriate resolution (async, cached;
    // the previous bitmap stays on screen while a sharper one renders,
    // so pinch zoom never flickers or blocks the main thread).
    val zoomBucket = when {
        viewport.zoom > 3f -> 3600
        viewport.zoom > 1.8f -> 2600
        viewport.zoom > 1.1f -> 1900
        else -> 1500
    }
    LaunchedEffect(currentDoc, page, zoomBucket) {
        val d = currentDoc ?: return@LaunchedEffect
        try {
            val bmp = withContext(Dispatchers.IO) {
                renderEditorPage(d, page, zoomBucket) }
            pageBitmap = bmp
            pageBitmaps = pageBitmaps + (page to bmp)
        } catch (e: Exception) {
            error = "Could not preview this page. (${e.message ?: "render error"})"
        }
        if (linesByPage[page] == null) {
            val lines = withContext(Dispatchers.IO) {
                runCatching { extractLines(context, d, openedPassword, page) }
                    .getOrDefault(emptyList())
            }
            linesByPage = linesByPage + (page to lines)
        }
    }
    // Thumbnails + neighbouring pages, rendered off the main thread.
    LaunchedEffect(currentDoc, page, continuous) {
        val d = currentDoc ?: return@LaunchedEffect
        val wanted = (0 until d.pageCount).filter { it !in thumbs }
        if (wanted.isNotEmpty()) {
            val rendered = withContext(Dispatchers.IO) {
                wanted.associateWith { i ->
                    runCatching { renderEditorPage(d, i, 260) }.getOrNull() }
                    .filterValues { it != null }
                    .mapValues { it.value!! }
            }
            thumbs = thumbs + rendered
        }
        if (continuous) {
            for (i in 0 until d.pageCount) {
                if (linesByPage[i] == null) {
                    val lines = withContext(Dispatchers.IO) {
                        runCatching { extractLines(context, d, openedPassword, i) }
                            .getOrDefault(emptyList()) }
                    linesByPage = linesByPage + (i to lines)
                }
            }
            val missing = (0 until d.pageCount).filter { it !in pageBitmaps }
            for (i in missing) {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching { renderEditorPage(d, i, 1300) }.getOrNull() }
                if (bmp != null) pageBitmaps = pageBitmaps + (i to bmp)
            }
        }
    }
    // Decode IMAGE op previews off the main thread.
    LaunchedEffect(history.ops) {
        val missing = history.ops.filter {
            it.kind == PdfEditKind.IMAGE && it.id !in opBitmaps }
        if (missing.isNotEmpty()) {
            val decoded = withContext(Dispatchers.IO) {
                missing.associate { op ->
                    op.id to op.imagePath?.let { decodeFileScaled(it, 700) } }
            }
            opBitmaps = opBitmaps + decoded
        }
    }

    fun placePending(at: PdfPoint) {
        val g = geom ?: return
        val p = pending ?: return
        history = history.add(PdfEditOp(
            id = newId(), page = page, kind = PdfEditKind.IMAGE,
            rect = fitImageRect(at, p.width, p.height,
                g.displayWidth, g.displayHeight),
            imagePath = p.file.absolutePath))
        pending = null
        toast(if (p.signature) "Signature placed" else "Image placed")
    }

    fun handleGesture(start: PdfPoint, points: List<PdfPoint>, isTap: Boolean,
                      pageOverride: Int = page) {
        val page = pageOverride
        val g = currentDoc?.pages?.getOrNull(page) ?: return
        val end = points.lastOrNull() ?: start
        when (mode) {
            EditorMode.SELECT -> {
                val hit = findOpAt(history.opsOnPage(page), start)
                if (isTap) {
                    selectedOpId = hit?.id
                    if (hit == null) toast("Tap an element you added to select it")
                } else if (hit != null) {
                    selectedOpId = hit.id
                    history = history.replace(history.ops.map {
                        if (it.id == hit.id)
                            transformOp(it, end.x - start.x, end.y - start.y)
                        else it })
                }
                movePreview = null
            }
            EditorMode.SELECT_TEXT -> {
                if (isTap) return
                val r = rectFromDrag(start, end)
                val picked = (linesByPage[page] ?: emptyList()).filter {
                    it.rect.x < r.right && it.rect.right > r.x &&
                    it.rect.y < r.bottom && it.rect.bottom > r.y }
                    .sortedWith(compareBy<PdfTextLine> { it.baselineY }
                        .thenBy { it.rect.x })
                selectedText = picked.joinToString("\n") { it.text }
                if (selectedText.isEmpty())
                    toast("No text in that box — drag over printed text")
            }
            EditorMode.ERASER -> {
                val before = history.ops
                val kept = before.filterNot { op ->
                    op.page == page && op.kind == PdfEditKind.DRAW &&
                        op.points.any { pt -> points.any {
                            hypot(it.x - pt.x, it.y - pt.y) <= eraserSize } }
                }
                if (kept.size != before.size) history = history.replace(kept)
                else if (isTap) toast("Drag over pen strokes to erase them")
            }
            EditorMode.EDIT_TEXT -> {
                if (!isTap) return
                val line = findLineAt(linesByPage[page] ?: emptyList(), start)
                if (line == null) {
                    toast(if ((linesByPage[page] ?: emptyList()).isEmpty())
                        "No selectable text on this page — it may be a scan. " +
                            "Use Add text or Cover instead."
                    else "No text line there — tap a highlighted line.")
                } else {
                    replaceLine = line
                    dialogText = line.text
                    dialogSize = line.fontSize.coerceIn(6f, 72f)
                    dialogColor = line.colorArgb
                    val match = matchPdfFont(line.fontName)
                    dialogBold = match.bold || line.bold
                    dialogItalic = match.italic
                    dialogFontId = match.entry.id
                    dialogAlign = 0; dialogLetterSpacing = 0f
                    dialogLineSpacing = 1.15f
                    fitWidth = true
                }
            }
            EditorMode.ADD_TEXT -> {
                if (!isTap) return
                addTextAt = start
                dialogText = ""
                dialogSize = 16f
                dialogColor = inkColor
                dialogBold = false; dialogItalic = false
                dialogAlign = 0; dialogLetterSpacing = 0f
                dialogLineSpacing = 1.15f
            }
            EditorMode.COVER -> {
                if (isTap) {
                    val line = findLineAt(linesByPage[page] ?: emptyList(), start)
                    if (line != null) {
                        history = history.add(PdfEditOp(
                            newId(), page, PdfEditKind.COVER,
                            PdfRectF(line.rect.x - 2f, line.rect.y - 1f,
                                line.rect.w + 4f, line.rect.h + 2f)))
                        toast("Text covered")
                    } else toast("Tap a text line, or drag a cover box.")
                } else {
                    val rect = clampRectToPage(rectFromDrag(start, end),
                        g.displayWidth, g.displayHeight)
                    if (rect.w >= 6f && rect.h >= 6f)
                        history = history.add(PdfEditOp(
                            newId(), page, PdfEditKind.COVER, rect))
                }
            }
            EditorMode.HIGHLIGHT, EditorMode.RECT, EditorMode.ELLIPSE -> {
                if (isTap) return
                val rect = clampRectToPage(rectFromDrag(start, end),
                    g.displayWidth, g.displayHeight)
                if (rect.w < 6f || rect.h < 5f) return
                history = history.add(PdfEditOp(
                    newId(), page,
                    when (mode) {
                        EditorMode.HIGHLIGHT -> PdfEditKind.HIGHLIGHT
                        EditorMode.RECT -> PdfEditKind.RECT
                        else -> PdfEditKind.ELLIPSE
                    },
                    rect,
                    colorArgb = if (mode == EditorMode.HIGHLIGHT)
                        highlightColor else inkColor,
                    strokeWidth = strokeWidth))
            }
            EditorMode.LINE -> {
                if (isTap) return
                if (hypot(end.x - start.x, end.y - start.y) < 6f) return
                history = history.add(PdfEditOp(
                    newId(), page, PdfEditKind.LINE,
                    rectFromDrag(start, end),
                    colorArgb = inkColor, strokeWidth = strokeWidth,
                    points = listOf(start, end)))
            }
            EditorMode.DRAW -> {
                val sampled = mutableListOf<PdfPoint>()
                for (p in points) {
                    val last = sampled.lastOrNull()
                    if (last == null ||
                        hypot(p.x - last.x, p.y - last.y) >= 1.2f) sampled += p
                }
                if (sampled.isEmpty()) sampled += start
                val rect = PdfRectF(
                    sampled.minOf { it.x }, sampled.minOf { it.y },
                    sampled.maxOf { it.x } - sampled.minOf { it.x },
                    sampled.maxOf { it.y } - sampled.minOf { it.y })
                history = history.add(PdfEditOp(
                    newId(), page, PdfEditKind.DRAW, rect,
                    colorArgb = inkColor, strokeWidth = strokeWidth,
                    points = sampled, opacity = penOpacity))
            }
            EditorMode.IMAGE -> {
                if (!isTap) return
                if (pending != null) placePending(start)
                else pickImage.launch(arrayOf("image/*"))
            }
            EditorMode.SIGN -> {
                if (!isTap) return
                if (pending != null) placePending(start)
                else showSignaturePad = true
            }
        }
    }
    val gestureHandler by rememberUpdatedState(
        { start: PdfPoint, points: List<PdfPoint>, isTap: Boolean, pg: Int ->
            handleGesture(start, points, isTap, pg) })


    // ----- v0.9.3 helpers: fonts, page ops, selection -----
    fun composeFontFamily(entry: PdfFontEntry): FontFamily? {
        fontFamilies[entry.id]?.let { return it }
        val family = when {
            entry.id == "plus-jakarta-sans" -> FontFamily(
                Font(R.font.plus_jakarta_sans_400, FontWeight.Normal),
                Font(R.font.plus_jakarta_sans_700, FontWeight.Bold))
            else -> {
                val regular = pdfFontFile(context, entry, false, false)
                if (!regular.exists()) null else {
                    val fonts = mutableListOf(
                        Font(regular, FontWeight.Normal, FontStyle.Normal))
                    pdfFontFile(context, entry, true, false)
                        .takeIf { it.exists() }?.let {
                            fonts += Font(it, FontWeight.Bold, FontStyle.Normal) }
                    pdfFontFile(context, entry, false, true)
                        .takeIf { it.exists() }?.let {
                            fonts += Font(it, FontWeight.Normal, FontStyle.Italic) }
                    pdfFontFile(context, entry, true, true)
                        .takeIf { it.exists() }?.let {
                            fonts += Font(it, FontWeight.Bold, FontStyle.Italic) }
                    runCatching { FontFamily(fonts) }.getOrNull()
                }
            }
        }
        if (family != null) fontFamilies = fontFamilies + (entry.id to family)
        return family
    }

    fun ensureFont(entry: PdfFontEntry, then: () -> Unit = {}) {
        if (entry.id == "plus-jakarta-sans" ||
            isPdfFontDownloaded(context, entry)) {
            composeFontFamily(entry); then(); return
        }
        if (downloadingFont != null) return
        downloadingFont = entry.id
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    downloadPdfFont(context, entry) { } }
                fontFamilies = fontFamilies - entry.id
                composeFontFamily(entry)
                toast("${entry.family} downloaded — ready to use")
                then()
            } catch (e: Exception) {
                error = e.message ?: "Font download failed."
            }
            downloadingFont = null
        }
    }

    fun applyPageOp(newOps: List<PdfEditOp>, newPage: Int,
                    block: (PdfEditorDoc) -> File) {
        val d = currentDoc ?: return
        if (busy) return
        busy = true; error = null
        scope.launch {
            try {
                val (file, geoms) = withContext(Dispatchers.IO) {
                    val f = block(d)
                    f to pdfPageGeoms(context, f, "")
                }
                val picked = PdfPicked(file, d.input.name, file.length())
                doc = PdfEditorDoc(picked, geoms, file)
                input = picked
                openedPassword = ""
                history = PdfEditHistory(newOps)
                page = newPage.coerceIn(0, max(0, geoms.size - 1))
                linesByPage = emptyMap(); thumbs = emptyMap()
                pageBitmaps = emptyMap(); pageBitmap = null
                selectedPages = emptySet(); selectedOpId = null
                resultFile = null; resultOps = emptyList()
                viewport = PdfViewport()
            } catch (e: Exception) {
                error = e.message ?: "Page operation failed."
            }
            busy = false
        }
    }

    fun updateSelected(transform: (PdfEditOp) -> PdfEditOp) {
        val id = selectedOpId ?: return
        history = history.replace(history.ops.map {
            if (it.id == id) transform(it) else it })
    }

    fun saveEdited(action: String) {
        val d = currentDoc ?: return
        if (history.ops.isEmpty()) { toast("Make at least one edit first"); return }
        if (busy) return
        busy = true; error = null
        scope.launch {
            try {
                val file = resultCurrent ?: withContext(Dispatchers.IO) {
                    applyPdfEdits(context, d, openedPassword, history.ops) }
                resultFile = file; resultOps = history.ops
                when (action) {
                    "downloads" -> {
                        if (Build.VERSION.SDK_INT >= 29) {
                            val saved = withContext(Dispatchers.IO) {
                                saveToDownloads(context, listOf(file)) }
                            toast(if (saved == 1)
                                "Saved to Download/DigitalRoom: ${file.name}"
                            else "Save failed — try Share instead")
                        } else {
                            pendingSave = file
                            createDoc.launch(file.name)
                        }
                    }
                    "share" -> runCatching { shareFiles(context, listOf(file)) }
                        .onFailure { toast("No app found to share with") }
                    "assets" -> {
                        val item = withContext(Dispatchers.IO) {
                            val dir = File(context.filesDir, "pdf-tools")
                                .apply { mkdirs() }
                            val copy = File(dir,
                                "${System.currentTimeMillis()}-${file.name}")
                            file.copyTo(copy, overwrite = true)
                            val uri = FileProvider.getUriForFile(context,
                                "${context.packageName}.fileprovider", copy)
                            AssetItem(newId(), uri.toString(), "PDF Editor")
                        }
                        update { it.copy(assets = listOf(item) + it.assets) }
                        toast("Saved to Assets")
                    }
                    else -> toast("Edited PDF ready: ${file.name}")
                }
            } catch (e: Exception) {
                error = e.message ?: "Could not save the edited PDF."
            }
            busy = false
        }
    }


    /** Font/size/colour/style controls shared by text dialogs. */
    @Composable
    fun TextStyleControls() {
        val entry = dialogFontId?.let { pdfFontById(it) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry?.family ?: "Built-in font", color = Ink,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = entry?.let { composeFontFamily(it) })
                Text(when {
                    entry == null -> "Helvetica / Times approximation"
                    entry.id == "plus-jakarta-sans" -> "Bundled in app"
                    isPdfFontDownloaded(context, entry) ->
                        "Downloaded · embedded in PDF"
                    downloadingFont == entry.id -> "Downloading…"
                    else -> "Tap Choose to download & embed"
                }, color = Muted, fontSize = 11.sp)
            }
            EditorActionButton("Choose font", dark = false) {
                showFontPicker = true }
        }
        Spacer(Modifier.height(8.dp))
        Text("Size ${dialogSize.toInt()} pt", color = Muted, fontSize = 12.sp)
        Slider(dialogSize, { dialogSize = it }, valueRange = 6f..96f,
            colors = SliderDefaults.colors(thumbColor = Ink,
                activeTrackColor = Ink, inactiveTrackColor = Hairline))
        ColorPalette(EDITOR_COLORS, dialogColor) { dialogColor = it }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = dialogBold,
                onClick = { dialogBold = !dialogBold },
                label = { Text("Bold", fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Accent,
                    selectedLabelColor = OnAccent))
            FilterChip(selected = dialogItalic,
                onClick = { dialogItalic = !dialogItalic },
                label = { Text("Italic", fontStyle = FontStyle.Italic) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Accent,
                    selectedLabelColor = OnAccent))
            listOf(0 to "Left", 1 to "Centre", 2 to "Right").forEach { (v, l) ->
                FilterChip(selected = dialogAlign == v,
                    onClick = { dialogAlign = v },
                    label = { Text(l, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Accent,
                        selectedLabelColor = OnAccent))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Letter spacing", color = Muted, fontSize = 12.sp,
                modifier = Modifier.width(96.dp))
            Slider(dialogLetterSpacing, { dialogLetterSpacing = it },
                valueRange = -1f..6f, modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = Ink,
                    activeTrackColor = Ink, inactiveTrackColor = Hairline))
            Text("${"%.1f".format(dialogLetterSpacing)}",
                color = Muted, fontSize = 12.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Line spacing", color = Muted, fontSize = 12.sp,
                modifier = Modifier.width(96.dp))
            Slider(dialogLineSpacing, { dialogLineSpacing = it },
                valueRange = 0.9f..2.2f, modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = Ink,
                    activeTrackColor = Ink, inactiveTrackColor = Hairline))
            Text("${"%.2f".format(dialogLineSpacing)}×",
                color = Muted, fontSize = 12.sp)
        }
        if (dialogText.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(dialogText, color = Color(dialogColor),
                fontSize = dialogSize.coerceIn(10f, 40f).sp,
                fontFamily = entry?.let { composeFontFamily(it) },
                fontWeight = if (dialogBold) FontWeight.Bold
                             else FontWeight.Normal,
                fontStyle = if (dialogItalic) FontStyle.Italic
                            else FontStyle.Normal,
                textAlign = when (dialogAlign) {
                    1 -> TextAlign.Center; 2 -> TextAlign.Right
                    else -> TextAlign.Left },
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp)).background(Soft)
                    .padding(12.dp))
        }
    }

    fun requestClose() {
        if (history.ops.isNotEmpty() && resultCurrent == null)
            showExitConfirm = true else back()
    }

    @Composable
    fun ColumnScope.EditorBody() {
        if (currentDoc == null || geom == null) {
            // ----- Upload state: straight into the editor, no hub list -----
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Text("Upload a PDF and edit it right on the page: tap text " +
                    "to replace it, add text, images and signatures, " +
                    "highlight, draw and cover. On-device only — the file " +
                    "never leaves your phone.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(16.dp))
                PillButton(if (busy) "Opening…" else "Upload PDF",
                    Modifier.fillMaxWidth()) {
                    if (!busy) pickPdf.launch(arrayOf("application/pdf"))
                }
                input?.let { picked ->
                    Spacer(Modifier.height(12.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(picked.name, fontWeight = FontWeight.SemiBold,
                            color = Ink, fontSize = 14.sp, maxLines = 2)
                        Text(formatBytes(picked.size), color = Muted, fontSize = 12.sp)
                    }
                    if (error != null) {
                        Spacer(Modifier.height(12.dp))
                        Field(password, { password = it },
                            "PDF password (only if protected)", password = true)
                        Spacer(Modifier.height(10.dp))
                        PillButton("Open with this password",
                            Modifier.fillMaxWidth(), dark = false) {
                            if (!busy) openDoc(picked, password)
                        }
                    }
                }
                error?.let { err ->
                    Spacer(Modifier.height(16.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Couldn't open that", fontWeight = FontWeight.SemiBold,
                            color = Ink)
                        Text(err, color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    Text("How text editing works here",
                        fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("PDFs don't store editable paragraphs, so replacing " +
                        "text covers the original line and writes the new " +
                        "text on top in a similar size and colour. The " +
                        "original words remain underneath in the file — " +
                        "covering is visual, not secure erasure. Scanned " +
                        "pages have no selectable text; use Add text and " +
                        "Cover on those.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(24.dp))
            }
            return@EditorBody
        }

        // ----- Editing state -----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(currentDoc.input.name, fontWeight = FontWeight.SemiBold,
                    color = Ink, fontSize = 14.sp, maxLines = 1)
                Text("${currentDoc.pageCount} pages · " +
                    "${history.ops.size} edit${if (history.ops.size == 1) "" else "s"}" +
                    if (openedPassword.isNotEmpty())
                        " · saved copy will have no password" else "",
                    color = Muted, fontSize = 12.sp)
            }
            TextButton(onClick = {
                if (!busy) pickPdf.launch(arrayOf("application/pdf")) }) {
                Text("Open another", color = Ink, fontWeight = FontWeight.SemiBold)
            }
        }
        if (currentDoc.hasRotatedPages) {
            Text("Note: this PDF has rotated pages — edits may not line up " +
                "exactly on those pages.",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorMode.entries.forEach { m ->
                EditorModeChip(m, mode == m) { mode = m }
            }
        }
        Spacer(Modifier.height(10.dp))
        // Mode settings
        when (mode) {
            EditorMode.HIGHLIGHT -> ColorPalette(HIGHLIGHT_COLORS,
                highlightColor) { highlightColor = it }
            EditorMode.RECT, EditorMode.ELLIPSE,
            EditorMode.LINE, EditorMode.ADD_TEXT -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorPalette(EDITOR_COLORS, inkColor) { inkColor = it }
                }
                if (mode != EditorMode.ADD_TEXT) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Stroke", color = Muted, fontSize = 12.sp)
                        Slider(strokeWidth, { strokeWidth = it },
                            valueRange = 1f..8f, modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Ink, activeTrackColor = Ink,
                                inactiveTrackColor = Hairline))
                        Text("${"%.1f".format(strokeWidth)} pt",
                            color = Muted, fontSize = 12.sp)
                    }
                }
            }
            EditorMode.DRAW -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Pen" to 1f, "Marker" to 0.45f, "Pencil" to 0.7f)
                        .forEach { (name, alpha) ->
                            FilterChip(selected = penType == name,
                                onClick = {
                                    penType = name; penOpacity = alpha
                                    strokeWidth = when (name) {
                                        "Marker" -> 7f; "Pencil" -> 1.6f
                                        else -> 2.5f }
                                },
                                label = { Text(name, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Accent,
                                    selectedLabelColor = OnAccent))
                        }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorPalette(EDITOR_COLORS, inkColor) { inkColor = it }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Width", color = Muted, fontSize = 12.sp)
                    Slider(strokeWidth, { strokeWidth = it },
                        valueRange = 0.8f..14f, modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Ink,
                            activeTrackColor = Ink, inactiveTrackColor = Hairline))
                    Text("${"%.1f".format(strokeWidth)} pt",
                        color = Muted, fontSize = 12.sp)
                }
            }
            EditorMode.ERASER -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Eraser size", color = Muted, fontSize = 12.sp)
                    Slider(eraserSize, { eraserSize = it },
                        valueRange = 5f..40f, modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Ink,
                            activeTrackColor = Ink, inactiveTrackColor = Hairline))
                    Text("${eraserSize.toInt()} pt", color = Muted, fontSize = 12.sp)
                }
            }
            EditorMode.IMAGE -> EditorActionButton(
                if (pending != null) "Pick a different image" else "Pick image",
                Modifier.fillMaxWidth(), dark = false) {
                pickImage.launch(arrayOf("image/*")) }
            EditorMode.SIGN -> EditorActionButton(
                if (pending != null) "Draw signature again" else "Draw signature",
                Modifier.fillMaxWidth(), dark = false) { showSignaturePad = true }
            else -> {}
        }
        pending?.let { p ->
            Spacer(Modifier.height(8.dp))
            CardBox(Modifier.fillMaxWidth()) {
                Text((if (p.signature) "Signature" else "Image") +
                    " ready — tap the page to place it, or:",
                    color = Ink, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorActionButton("Place in centre", Modifier.weight(1f)) {
                        placePending(PdfPoint(
                            geom.displayWidth / 2, geom.displayHeight / 2)) }
                    EditorActionButton("Cancel", Modifier.weight(1f),
                        dark = false) { pending = null }
                }
            }
        }
        Text(mode.hint, color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(vertical = 8.dp))
        if ((mode == EditorMode.EDIT_TEXT || mode == EditorMode.COVER) &&
            linesByPage.containsKey(page) && pageLines.isEmpty()) {
            Text("No selectable text found on this page (it may be a scan).",
                color = Muted, fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 8.dp))
        }
        error?.let { err ->
            CardBox(Modifier.fillMaxWidth()) {
                Text(err, color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(8.dp))
        }

        // ----- Zoom controls -----
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = {
                viewport = viewport.copy(
                    zoom = (viewport.zoom / 1.25f).coerceAtLeast(0.5f))
            }) { Icon(Icons.Filled.ZoomOut, "Zoom out", tint = Ink) }
            Text("${(viewport.zoom * 100).toInt()}%", color = Ink,
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(46.dp), textAlign = TextAlign.Center)
            IconButton(onClick = {
                viewport = viewport.copy(
                    zoom = (viewport.zoom * 1.25f).coerceAtMost(6f))
            }) { Icon(Icons.Filled.ZoomIn, "Zoom in", tint = Ink) }
            Slider(viewport.zoom, { viewport = viewport.copy(zoom = it) },
                valueRange = 0.5f..6f, modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = Ink,
                    activeTrackColor = Ink, inactiveTrackColor = Hairline))
            TextButton(onClick = { viewport = PdfViewport() }) {
                Text("Fit page", color = Ink, fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold) }
            TextButton(onClick = {
                viewport = viewport.copy(zoom = 1.6f, panY = 0f) }) {
                Text("Fit width", color = Ink, fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = !continuous,
                onClick = { continuous = false },
                label = { Text("Single page", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Accent,
                    selectedLabelColor = OnAccent))
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = continuous,
                onClick = { continuous = true },
                label = { Text("Continuous", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Accent,
                    selectedLabelColor = OnAccent))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showLayers = true }) {
                Icon(Icons.Filled.Layers, null, tint = Ink,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Layers (${history.opsOnPage(page).size})", color = Ink,
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (selectedText.isNotEmpty()) {
            CardBox(Modifier.fillMaxWidth()) {
                Text(selectedText, color = Ink, fontSize = 13.sp,
                    maxLines = 3, lineHeight = 17.sp)
                Row {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(selectedText))
                        toast("Text copied")
                    }) { Text("Copy", color = Ink,
                        fontWeight = FontWeight.SemiBold) }
                    TextButton(onClick = { selectedText = "" }) {
                        Text("Clear", color = Muted) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // ----- Page canvas: pinch zoom + pan, GPU-scaled (120 Hz) -----
        if (!continuous) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)
                .clip(RoundedCornerShape(12.dp)).background(Soft),
                contentAlignment = Alignment.Center) {
                val density = LocalDensity.current
                val containerW = with(density) { maxWidth.toPx() }
                val containerH = with(density) { maxHeight.toPx() }
                val aspect = geom.displayWidth / max(1f, geom.displayHeight)
                val fitWdp = if (maxWidth / aspect <= maxHeight) maxWidth
                             else maxHeight * aspect
                val fitHdp = fitWdp / aspect
                val fitW = with(density) { fitWdp.toPx() }
                val fitH = with(density) { fitHdp.toPx() }
                Box(Modifier.size(fitWdp, fitHdp)
                    .graphicsLayer {
                        // Read in draw phase only: pinch/pan updates do
                        // not recompose the page (smooth at 120 Hz).
                        scaleX = viewport.zoom
                        scaleY = viewport.zoom
                        translationX = viewport.panX
                        translationY = viewport.panY
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .border(1.dp, Hairline, RoundedCornerShape(8.dp))) {
                    (pageBitmap ?: pageBitmaps[page])?.let { bmp ->
                        Image(bmp.asImageBitmap(), "Page ${page + 1}",
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds)
                    } ?: Box(Modifier.fillMaxSize(), Alignment.Center) {
                        CircularProgressIndicator(color = Ink,
                            modifier = Modifier.size(28.dp))
                    }
                    EditorOverlay(
                        geom = geom, page = page, mode = mode,
                        ops = history.opsOnPage(page), lines = pageLines,
                        dragPreview = dragPreview, inkColor = inkColor,
                        highlightColor = highlightColor,
                        strokeWidth = strokeWidth, opBitmaps = opBitmaps,
                        selectedOpId = selectedOpId,
                        movePreview = movePreview,
                        fontFamilies = fontFamilies,
                        onPreview = { dragPreview = it },
                        onMovePreview = { movePreview = it },
                        onTransform = { factor, pan, centroid ->
                            // Centroid is in unscaled page-box pixels;
                            // convert to container pixels.
                            val cx = containerW / 2f + viewport.panX +
                                (centroid.x - fitW / 2f) * viewport.zoom
                            val cy = containerH / 2f + viewport.panY +
                                (centroid.y - fitH / 2f) * viewport.zoom
                            var v = zoomViewportAt(viewport, factor, cx, cy,
                                containerW, containerH, fitW, fitH)
                            v = clampViewport(v.copy(
                                panX = v.panX + pan.x,
                                panY = v.panY + pan.y),
                                containerW, containerH, fitW, fitH)
                            viewport = v
                        },
                        onGesture = { st, pts, tap ->
                            gestureHandler(st, pts, tap, page) })
                }
            }
        } else {
            // Continuous multi-page scroll; zoom scales page width.
            val listState = rememberLazyListState()
            LaunchedEffect(page) {
                if (listState.firstVisibleItemIndex != page)
                    listState.animateScrollToItem(page)
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)
                .clip(RoundedCornerShape(12.dp)).background(Soft)) {
                val pageWdp = maxWidth * viewport.zoom.coerceIn(0.6f, 2.5f)
                LazyColumn(state = listState,
                    modifier = Modifier.fillMaxSize()
                        .horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)) {
                    items((0 until currentDoc.pageCount).toList(),
                        key = { it }) { i ->
                        val g = currentDoc.pages[i]
                        val aspect = g.displayWidth / max(1f, g.displayHeight)
                        Column(Modifier.width(pageWdp)) {
                            Text("Page ${i + 1}", color = Muted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(start = 4.dp,
                                    bottom = 4.dp))
                            Box(Modifier.size(pageWdp, pageWdp / aspect)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .border(if (i == page) 2.dp else 1.dp,
                                    if (i == page) Ink else Hairline,
                                    RoundedCornerShape(8.dp))
                                .clickable { page = i }) {
                                (pageBitmaps[i] ?: thumbs[i])?.let { bmp ->
                                    Image(bmp.asImageBitmap(),
                                        "Page ${i + 1}",
                                        Modifier.fillMaxSize(),
                                        contentScale = ContentScale.FillBounds)
                                } ?: Box(Modifier.fillMaxSize(),
                                    Alignment.Center) {
                                    CircularProgressIndicator(color = Ink,
                                        modifier = Modifier.size(24.dp))
                                }
                                EditorOverlay(
                                    geom = g, page = i, mode = mode,
                                    ops = history.opsOnPage(i),
                                    lines = if (i == page) pageLines
                                            else linesByPage[i] ?: emptyList(),
                                    dragPreview = if (i == page)
                                        dragPreview else emptyList(),
                                    inkColor = inkColor,
                                    highlightColor = highlightColor,
                                    strokeWidth = strokeWidth,
                                    opBitmaps = opBitmaps,
                                    selectedOpId = selectedOpId,
                                    movePreview = if (i == page)
                                        movePreview else null,
                                    fontFamilies = fontFamilies,
                                    onPreview = { dragPreview = it },
                                    onMovePreview = { movePreview = it },
                                    onTransform = { factor, _, _ ->
                                        viewport = viewport.copy(zoom =
                                            (viewport.zoom * factor)
                                                .coerceIn(0.6f, 2.5f))
                                    },
                                    onGesture = { st, pts, tap ->
                                        if (page != i) page = i
                                        gestureHandler(st, pts, tap, page) })
                            }
                        }
                    }
                }
            }
        }

        // ----- Page nav + undo/redo -----
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (page > 0) page-- },
                enabled = page > 0) {
                Icon(Icons.Filled.ChevronLeft, "Previous page", tint = Ink) }
            Text("Page ${page + 1} of ${currentDoc.pageCount}",
                color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = {
                if (page < currentDoc.pageCount - 1) page++ },
                enabled = page < currentDoc.pageCount - 1) {
                Icon(Icons.Filled.ChevronRight, "Next page", tint = Ink) }
            Spacer(Modifier.weight(1f))
            if (history.opsOnPage(page).isNotEmpty()) {
                TextButton(onClick = {
                    history = history.replace(
                        history.ops.filter { it.page != page })
                }) { Text("Clear page", color = Muted, fontSize = 12.sp) }
            }
            IconButton(onClick = { history = history.undo() },
                enabled = history.canUndo) {
                Icon(Icons.Filled.Undo, "Undo",
                    tint = if (history.canUndo) Ink else Muted) }
            IconButton(onClick = { history = history.redo() },
                enabled = history.canRedo) {
                Icon(Icons.Filled.Redo, "Redo",
                    tint = if (history.canRedo) Ink else Muted) }
        }
        // ----- Selected element toolbar -----
        history.ops.firstOrNull { it.id == selectedOpId }?.let { sel ->
            CardBox(Modifier.fillMaxWidth()) {
                Text("Selected: ${sel.kind.name.replace('_', ' ').lowercase()}" +
                    if (sel.text.isNotEmpty()) " \"${sel.text.take(28)}\"" else "",
                    color = Ink, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        history = history.add(sel.copy(id = newId(),
                            rect = sel.rect.copy(x = sel.rect.x + 14f,
                                y = sel.rect.y + 14f),
                            baselineY = if (sel.baselineY >= 0f)
                                sel.baselineY + 14f else sel.baselineY,
                            points = sel.points.map {
                                PdfPoint(it.x + 14f, it.y + 14f) }))
                    }) { Text("Duplicate", color = Ink, fontSize = 12.sp) }
                    TextButton(onClick = {
                        history = history.replace(
                            history.ops.filter { it.id != sel.id })
                        selectedOpId = null
                    }) { Text("Delete", color = Ink, fontSize = 12.sp) }
                    TextButton(onClick = {
                        val ops = history.ops.toMutableList()
                        val idx = ops.indexOfFirst { it.id == sel.id }
                        if (idx in 0 until ops.lastIndex) {
                            val tmp = ops[idx]; ops[idx] = ops[idx + 1]
                            ops[idx + 1] = tmp
                            history = history.replace(ops)
                        }
                    }) { Text("Bring fwd", color = Ink, fontSize = 12.sp) }
                    TextButton(onClick = {
                        val ops = history.ops.toMutableList()
                        val idx = ops.indexOfFirst { it.id == sel.id }
                        if (idx > 0) {
                            val tmp = ops[idx]; ops[idx] = ops[idx - 1]
                            ops[idx - 1] = tmp
                            history = history.replace(ops)
                        }
                    }) { Text("Send back", color = Ink, fontSize = 12.sp) }
                    if (sel.kind == PdfEditKind.ADD_TEXT ||
                        sel.kind == PdfEditKind.REPLACE_TEXT) {
                        TextButton(onClick = {
                            dialogText = sel.text
                            dialogSize = sel.fontSize
                            dialogColor = sel.colorArgb
                            dialogBold = sel.bold; dialogItalic = sel.italic
                            dialogFontId = sel.fontId
                            dialogAlign = sel.align
                            dialogLetterSpacing = sel.letterSpacing
                            dialogLineSpacing = sel.lineSpacing
                            editingOpId = sel.id
                        }) { Text("Edit text", color = Ink, fontSize = 12.sp) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rotate", color = Muted, fontSize = 12.sp,
                        modifier = Modifier.width(52.dp))
                    Slider(sel.rotation,
                        { v -> updateSelected { it.copy(rotation = v) } },
                        valueRange = -180f..180f, modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Ink,
                            activeTrackColor = Ink, inactiveTrackColor = Hairline))
                    Text("${sel.rotation.toInt()}°", color = Muted, fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Opacity", color = Muted, fontSize = 12.sp,
                        modifier = Modifier.width(52.dp))
                    Slider(sel.opacity,
                        { v -> updateSelected { it.copy(opacity = v) } },
                        valueRange = 0.1f..1f, modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Ink,
                            activeTrackColor = Ink, inactiveTrackColor = Hairline))
                    Text("${(sel.opacity * 100).toInt()}%",
                        color = Muted, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorActionButton("Smaller", Modifier.weight(1f),
                        dark = false) {
                        updateSelected { transformOp(it, scale = 0.9f) } }
                    EditorActionButton("Bigger", Modifier.weight(1f),
                        dark = false) {
                        updateSelected { transformOp(it, scale = 1.1f) } }
                    EditorActionButton("Done", Modifier.weight(1f)) {
                        selectedOpId = null }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // ----- Thumbnail strip: tap to go, long-press to multi-select -----
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().height(92.dp)) {
            items((0 until currentDoc.pageCount).toList(), key = { it }) { i ->
                val g = currentDoc.pages[i]
                val aspect = g.displayWidth / max(1f, g.displayHeight)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(66.dp).aspectRatio(aspect)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White)
                        .border(when {
                            i in selectedPages -> 3.dp
                            i == page -> 2.dp
                            else -> 1.dp },
                            if (i in selectedPages || i == page) Ink
                            else Hairline, RoundedCornerShape(6.dp))
                        .combinedClickable(
                            onClick = {
                                if (selectedPages.isNotEmpty())
                                    selectedPages = if (i in selectedPages)
                                        selectedPages - i else selectedPages + i
                                else { page = i; viewport = PdfViewport() }
                            },
                            onLongClick = {
                                selectedPages = if (i in selectedPages)
                                    selectedPages - i else selectedPages + i
                            })) {
                        thumbs[i]?.let { bmp ->
                            Image(bmp.asImageBitmap(), "Page ${i + 1}",
                                Modifier.fillMaxSize(),
                                contentScale = ContentScale.FillBounds)
                        }
                        if (i in selectedPages) {
                            Box(Modifier.align(Alignment.TopEnd)
                                .size(20.dp).clip(CircleShape)
                                .background(Accent),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, "Selected",
                                    tint = OnAccent,
                                    modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Text("${i + 1}", color = if (i == page) Ink else Muted,
                        fontSize = 11.sp,
                        fontWeight = if (i == page) FontWeight.Bold
                                     else FontWeight.Normal)
                }
            }
        }
        if (selectedPages.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${selectedPages.size} selected", color = Ink,
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { confirmDeletePages = true },
                    enabled = selectedPages.size < currentDoc.pageCount) {
                    Text("Delete", color = Ink, fontSize = 12.sp) }
                TextButton(onClick = {
                    val src = selectedPages.min()
                    applyPageOp(
                        remapOpsAfterDuplicate(history.ops, src, src + 1),
                        src + 1) { d ->
                        duplicatePdfPage(context, d.input,
                            openedPassword, src) }
                }) { Text("Duplicate", color = Ink, fontSize = 12.sp) }
                TextButton(onClick = {
                    val from = selectedPages.min()
                    if (from > 0) applyPageOp(
                        remapOpsAfterMove(history.ops, from, from - 1,
                            currentDoc.pageCount), from - 1) { d ->
                        movePdfPage(context, d.input, openedPassword,
                            from, from - 1) }
                }) { Text("◀ Move", color = Ink, fontSize = 12.sp) }
                TextButton(onClick = {
                    val from = selectedPages.min()
                    if (from < currentDoc.pageCount - 1) applyPageOp(
                        remapOpsAfterMove(history.ops, from, from + 1,
                            currentDoc.pageCount), from + 1) { d ->
                        movePdfPage(context, d.input, openedPassword,
                            from, from + 1) }
                }) { Text("Move ▶", color = Ink, fontSize = 12.sp) }
                TextButton(onClick = { selectedPages = emptySet() }) {
                    Text("Clear", color = Muted, fontSize = 12.sp) }
            }
            Text("Long-press thumbnails to select pages. Delete works on " +
                "all selected; duplicate/move use the first selected page.",
                color = Muted, fontSize = 11.sp)
        }
        if (busy) LinearProgressIndicator(
            color = Ink, trackColor = Hairline,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
        resultCurrent?.let { file ->
            Text("Edited PDF ready: ${file.name} (${formatBytes(file.length())})" +
                if (openedPassword.isNotEmpty()) " — password removed" else "",
                color = Muted, fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorActionButton("Downloads", Modifier.weight(1f),
                enabled = history.ops.isNotEmpty() && !busy) {
                saveEdited("downloads") }
            EditorActionButton("Share", Modifier.weight(1f), dark = false,
                enabled = history.ops.isNotEmpty() && !busy) {
                saveEdited("share") }
            EditorActionButton("Assets", Modifier.weight(1f), dark = false,
                enabled = history.ops.isNotEmpty() && !busy) {
                saveEdited("assets") }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (fullscreen && currentDoc != null) {
        Dialog(onDismissRequest = { requestClose() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false)) {
            Column(Modifier.fillMaxSize().background(Paper)
                .statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 14.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("PDF Editor", fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold, color = Ink,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = { fullscreen = false }) {
                        Icon(Icons.Filled.FullscreenExit, "Minimize editor",
                            tint = Ink) }
                    IconButton(onClick = { requestClose() }) {
                        Icon(Icons.Filled.Close, "Close editor", tint = Ink) }
                }
                EditorBody()
            }
        }
    } else {
        Screen("PDF Editor", onBack = { requestClose() }) {
            if (currentDoc != null) {
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { fullscreen = true }) {
                        Icon(Icons.Filled.Fullscreen, null, tint = Ink,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fullscreen", color = Ink,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            EditorBody()
        }
    }

    // ----- Replace-text dialog -----
    replaceLine?.let { line ->
        AlertDialog(
            onDismissRequest = { replaceLine = null },
            containerColor = Card,
            title = { Text("Edit text", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Original: \"${line.text}\"", color = Muted,
                        fontSize = 12.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(10.dp))
                    Field(dialogText, { dialogText = it }, "New text",
                        singleLine = false, minLines = 1)
                    Spacer(Modifier.height(10.dp))
                    val match = matchPdfFont(line.fontName)
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Original font: " +
                            (line.fontName.ifBlank { "unknown" }) +
                            " · ${line.fontSize.toInt()} pt",
                            color = Ink, fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text(match.note, color = Muted, fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(vertical = 4.dp))
                        EditorActionButton(
                            if (downloadingFont == match.entry.id)
                                "Downloading ${match.entry.family}…"
                            else "Use matched font: ${match.entry.family}",
                            Modifier.fillMaxWidth(), dark = false) {
                            dialogFontId = match.entry.id
                            dialogBold = match.bold
                            dialogItalic = match.italic
                            ensureFont(match.entry)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TextStyleControls()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(fitWidth, { fitWidth = it },
                            colors = CheckboxDefaults.colors(checkedColor = Ink))
                        Text("Fit to original width", color = Ink, fontSize = 13.sp)
                    }
                    if (pdfTextUnsupported(dialogText)) {
                        Text("Some characters can't be written in the PDF's " +
                            "built-in fonts and will appear as \"?\".",
                            color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text("Overlay edit: the original line is covered with " +
                        "white and the new text written on top. The " +
                        "original words stay underneath in the file.",
                        color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = {
                        history = history.add(PdfEditOp(
                            newId(), line.page, PdfEditKind.COVER,
                            PdfRectF(line.rect.x - 2f, line.rect.y - 1f,
                                line.rect.w + 4f, line.rect.h + 2f)))
                        replaceLine = null
                        toast("Text covered")
                    }) {
                        Text("Delete this text (cover it)", color = Ink,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = dialogText.isNotBlank(),
                    onClick = {
                        val size = if (fitWidth)
                            fitFontSize(dialogText.trim(), dialogSize, line.rect.w)
                        else dialogSize
                        history = history.add(PdfEditOp(
                            id = newId(), page = line.page,
                            kind = PdfEditKind.REPLACE_TEXT,
                            rect = PdfRectF(line.rect.x, line.rect.y - 1f,
                                line.rect.w + 3f, line.rect.h + 2f),
                            text = dialogText.trim(), fontSize = size,
                            colorArgb = dialogColor,
                            baselineY = line.baselineY,
                            bold = dialogBold, serif = line.serif,
                            fontId = dialogFontId, italic = dialogItalic,
                            align = dialogAlign,
                            letterSpacing = dialogLetterSpacing,
                            lineSpacing = dialogLineSpacing))
                        inkColor = dialogColor
                        replaceLine = null
                    }) { Text("Replace", color = Ink,
                        fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { replaceLine = null }) {
                    Text("Cancel", color = Muted) }
            })
    }

    // ----- Add-text dialog -----
    addTextAt?.let { at ->
        val g = geom
        AlertDialog(
            onDismissRequest = { addTextAt = null },
            containerColor = Card,
            title = { Text("Add text", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Field(dialogText, { dialogText = it }, "Text",
                        singleLine = false, minLines = 1)
                    TextButton(onClick = {
                        clipboard.getText()?.text?.let { dialogText = it }
                    }) { Text("Paste from clipboard", color = Ink,
                        fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
                    Spacer(Modifier.height(6.dp))
                    TextStyleControls()
                    if (pdfTextUnsupported(dialogText)) {
                        Text("Some characters can't be written in the PDF's " +
                            "built-in fonts and will appear as \"?\".",
                            color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = dialogText.isNotBlank() && g != null,
                    onClick = {
                        if (g != null) {
                            val text = dialogText.trim()
                            val estW = text.length * 0.52f * dialogSize
                            val x = min(at.x, max(0f, g.displayWidth - 40f))
                            history = history.add(PdfEditOp(
                                id = newId(), page = page,
                                kind = PdfEditKind.ADD_TEXT,
                                rect = PdfRectF(x, at.y, estW, dialogSize * 1.3f),
                                text = text, fontSize = dialogSize,
                                colorArgb = dialogColor,
                                baselineY = at.y + dialogSize * 0.95f,
                                bold = dialogBold, fontId = dialogFontId,
                                italic = dialogItalic, align = dialogAlign,
                                letterSpacing = dialogLetterSpacing,
                                lineSpacing = dialogLineSpacing))
                            inkColor = dialogColor
                        }
                        addTextAt = null
                    }) { Text("Add", color = Ink,
                        fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { addTextAt = null }) {
                    Text("Cancel", color = Muted) }
            })
    }


    // ----- Font picker: 56+ Google Fonts, download on demand -----
    if (showFontPicker) {
        var query by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("All") }
        val filtered = remember(query, category) {
            PDF_FONT_CATALOG.filter {
                (category == "All" || it.category == category) &&
                    (query.isBlank() ||
                        it.family.contains(query, ignoreCase = true))
            }
        }
        AlertDialog(
            onDismissRequest = { showFontPicker = false },
            containerColor = Card,
            title = { Text("Fonts (${PDF_FONT_CATALOG.size})",
                fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Field(query, { query = it }, "Search fonts")
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("All") + PDF_FONT_CATEGORIES) { cat ->
                            FilterChip(selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Accent,
                                    selectedLabelColor = OnAccent))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.height(420.dp)) {
                        items(filtered, key = { it.id }) { entry ->
                            val downloaded = entry.id == "plus-jakarta-sans" ||
                                isPdfFontDownloaded(context, entry)
                            Row(Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (dialogFontId == entry.id)
                                    AccentSoft else Color.Transparent)
                                .clickable {
                                    dialogFontId = entry.id
                                    ensureFont(entry)
                                    showFontPicker = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.family, color = Ink,
                                        fontSize = 16.sp,
                                        fontFamily = composeFontFamily(entry))
                                    Text("Ag Preview 123 · ${entry.category}" +
                                        if (downloaded) " · ready"
                                        else " · tap to download",
                                        color = Muted, fontSize = 11.sp,
                                        fontFamily = composeFontFamily(entry))
                                }
                                when {
                                    downloadingFont == entry.id ->
                                        CircularProgressIndicator(color = Ink,
                                            modifier = Modifier.size(20.dp))
                                    downloaded -> Icon(Icons.Filled.Check,
                                        "Downloaded", tint = Ink,
                                        modifier = Modifier.size(20.dp))
                                    else -> Icon(Icons.Filled.Download,
                                        "Download", tint = Muted,
                                        modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                    Text("Fonts are open-license Google Fonts, downloaded " +
                        "once and embedded into your PDF.",
                        color = Muted, fontSize = 11.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontPicker = false }) {
                    Text("Close", color = Ink,
                        fontWeight = FontWeight.SemiBold) }
            })
    }

    // ----- Layers panel -----
    if (showLayers) {
        val pageOps = history.opsOnPage(page).asReversed()
        AlertDialog(
            onDismissRequest = { showLayers = false },
            containerColor = Card,
            title = { Text("Layers — page ${page + 1}",
                fontWeight = FontWeight.SemiBold) },
            text = {
                if (pageOps.isEmpty()) {
                    Text("No edits on this page yet. Add text, draw, " +
                        "highlight or place an image and it appears here.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                } else LazyColumn(Modifier.height(380.dp)) {
                    items(pageOps, key = { it.id }) { op ->
                        Row(Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedOpId == op.id)
                                AccentSoft else Color.Transparent)
                            .clickable {
                                selectedOpId = op.id
                                mode = EditorMode.SELECT
                                showLayers = false
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(op.kind.name.replace('_', ' ')
                                    .lowercase().replaceFirstChar {
                                        it.uppercase() } +
                                    if (op.text.isNotEmpty())
                                        " \"${op.text.take(24)}\"" else "",
                                    color = Ink, fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1)
                                Text("Opacity ${(op.opacity * 100).toInt()}%" +
                                    if (op.rotation != 0f)
                                        " · ${op.rotation.toInt()}°" else "",
                                    color = Muted, fontSize = 11.sp)
                            }
                            IconButton(onClick = {
                                history = history.replace(history.ops.map {
                                    if (it.id == op.id)
                                        it.copy(hidden = !it.hidden) else it })
                            }) {
                                Icon(if (op.hidden)
                                    Icons.Filled.VisibilityOff
                                else Icons.Filled.Visibility,
                                    if (op.hidden) "Show" else "Hide",
                                    tint = Muted,
                                    modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = {
                                history = history.replace(
                                    history.ops.filter { it.id != op.id })
                                if (selectedOpId == op.id) selectedOpId = null
                            }) {
                                Icon(Icons.Filled.Delete, "Delete layer",
                                    tint = Muted,
                                    modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLayers = false }) {
                    Text("Close", color = Ink,
                        fontWeight = FontWeight.SemiBold) }
            })
    }

    // ----- Delete pages confirm -----
    if (confirmDeletePages) {
        AlertDialog(
            onDismissRequest = { confirmDeletePages = false },
            containerColor = Card,
            title = { Text("Delete ${selectedPages.size} page" +
                if (selectedPages.size == 1) "?" else "s?",
                fontWeight = FontWeight.SemiBold) },
            text = { Text("Pages ${selectedPages.sorted().joinToString {
                "${it + 1}" }} and their edits will be removed from the " +
                "working copy. Your original file is not changed.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp) },
            confirmButton = {
                TextButton(onClick = {
                    val deleted = selectedPages
                    confirmDeletePages = false
                    applyPageOp(remapOpsAfterDelete(history.ops, deleted),
                        page) { d ->
                        deletePdfPages(context, d.input,
                            openedPassword, deleted) }
                }) { Text("Delete", color = Ink,
                    fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePages = false }) {
                    Text("Cancel", color = Muted) }
            })
    }

    // ----- Edit existing text element -----
    editingOpId?.let { opId ->
        AlertDialog(
            onDismissRequest = { editingOpId = null },
            containerColor = Card,
            title = { Text("Edit text element",
                fontWeight = FontWeight.SemiBold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Field(dialogText, { dialogText = it }, "Text",
                        singleLine = false, minLines = 1)
                    Spacer(Modifier.height(10.dp))
                    TextStyleControls()
                }
            },
            confirmButton = {
                TextButton(enabled = dialogText.isNotBlank(), onClick = {
                    history = history.replace(history.ops.map { op ->
                        if (op.id != opId) op else op.copy(
                            text = dialogText.trim(),
                            fontSize = dialogSize,
                            colorArgb = dialogColor,
                            bold = dialogBold, italic = dialogItalic,
                            fontId = dialogFontId, align = dialogAlign,
                            letterSpacing = dialogLetterSpacing,
                            lineSpacing = dialogLineSpacing)
                    })
                    editingOpId = null
                }) { Text("Save", color = Ink,
                    fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { editingOpId = null }) {
                    Text("Cancel", color = Muted) }
            })
    }

    // ----- Signature pad -----
    if (showSignaturePad) {
        SignaturePadDialog(
            onDismiss = { showSignaturePad = false },
            onDone = { strokes ->
                showSignaturePad = false
                scope.launch {
                    busy = true
                    try {
                        val bmp = signatureBitmap(strokes, "")
                        val file = withContext(Dispatchers.IO) {
                            storeEditorImage(context, bmp, signature = true) }
                        pending = PendingPlacement(file, bmp.width, bmp.height,
                            signature = true)
                        mode = EditorMode.SIGN
                        toast("Signature ready — tap the page to place it")
                    } catch (e: Exception) { error = e.message }
                    busy = false
                }
            })
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = Card,
            title = { Text("Leave without saving?",
                fontWeight = FontWeight.SemiBold) },
            text = { Text("You have ${history.ops.size} unsaved " +
                "edit${if (history.ops.size == 1) "" else "s"}. " +
                "Save to Downloads, Share or Assets first, or leave and lose them.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp) },
            confirmButton = {
                TextButton(onClick = { showExitConfirm = false; back() }) {
                    Text("Leave", color = Ink, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Keep editing", color = Muted) }
            })
    }
}

/**
 * Transparent overlay: draws ops + line hints, captures gestures.
 * One finger = current tool; two fingers = pinch zoom + pan in every
 * tool (reported via [onTransform] with centroid in page-box pixels).
 * Coordinates are page-box pixels mapped to PDF points, so editing is
 * accurate at any zoom — the page box itself is GPU-scaled.
 */
@Composable
private fun EditorOverlay(
    geom: PdfPageGeom, page: Int, mode: EditorMode,
    ops: List<PdfEditOp>, lines: List<PdfTextLine>,
    dragPreview: List<PdfPoint>, inkColor: Int, highlightColor: Int,
    strokeWidth: Float, opBitmaps: Map<String, Bitmap?>,
    selectedOpId: String? = null, movePreview: PdfPoint? = null,
    fontFamilies: Map<String, FontFamily> = emptyMap(),
    onPreview: (List<PdfPoint>) -> Unit,
    onMovePreview: (PdfPoint?) -> Unit = {},
    onTransform: (Float, Offset, Offset) -> Unit = { _, _, _ -> },
    onGesture: (PdfPoint, List<PdfPoint>, Boolean) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val previewHandler by rememberUpdatedState(onPreview)
    val moveHandler by rememberUpdatedState(onMovePreview)
    val transformHandler by rememberUpdatedState(onTransform)
    val gesture by rememberUpdatedState(onGesture)
    val currentMode by rememberUpdatedState(mode)
    val currentOps by rememberUpdatedState(ops)
    Canvas(Modifier.fillMaxSize().pointerInput(geom, page) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val down = event.changes.firstOrNull { it.changedToDown() }
                    ?: continue
                down.consume()
                fun toPdf(offset: Offset) = viewToPdf(
                    offset.x, offset.y, size.width.toFloat(),
                    size.height.toFloat(), geom.displayWidth, geom.displayHeight)
                val start = toPdf(down.position)
                val points = mutableListOf(start)
                var maxTravel = 0f
                var up = false
                var transforming = false
                var prevCentroid: Offset? = null
                var prevDistance = 0f
                val selectDrag = currentMode == EditorMode.SELECT &&
                    findOpAt(currentOps, start) != null
                while (!up) {
                    val next = awaitPointerEvent(PointerEventPass.Initial)
                    val pressed = next.changes.filter { it.pressed }
                    if (pressed.size >= 2) {
                        // Two fingers: pinch zoom + pan, cancel tool drag.
                        if (!transforming) {
                            transforming = true
                            previewHandler(emptyList())
                            moveHandler(null)
                            prevCentroid = null
                        }
                        next.changes.forEach { it.consume() }
                        val a = pressed[0].position
                        val b = pressed[1].position
                        val centroid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
                        val distance = hypot(a.x - b.x, a.y - b.y)
                        val pc = prevCentroid
                        if (pc != null && prevDistance > 0f && distance > 0f) {
                            transformHandler(
                                distance / prevDistance,
                                Offset(centroid.x - pc.x, centroid.y - pc.y),
                                centroid)
                        }
                        prevCentroid = centroid
                        prevDistance = distance
                        continue
                    }
                    if (transforming) {
                        // Wait for all fingers to lift before next gesture.
                        if (pressed.isEmpty()) up = true
                        continue
                    }
                    val change = next.changes.firstOrNull { it.id == down.id }
                        ?: break
                    change.consume()
                    val p = toPdf(change.position)
                    maxTravel = max(maxTravel,
                        hypot(p.x - start.x, p.y - start.y))
                    if (points.last() != p) points += p
                    if (selectDrag) moveHandler(
                        PdfPoint(p.x - start.x, p.y - start.y))
                    else previewHandler(points.toList())
                    if (change.changedToUp() || !change.pressed) up = true
                }
                previewHandler(emptyList())
                if (!transforming) {
                    // Under ~5pt of travel counts as a tap.
                    gesture(start, points.toList(), maxTravel < 5f)
                }
                moveHandler(null)
            }
        }
    }) {
        val scale = size.width / max(1f, geom.displayWidth)
        fun px(p: PdfPoint) = Offset(p.x * scale, p.y * scale)
        fun rectOffset(r: PdfRectF) = Offset(r.x * scale, r.y * scale)
        fun rectSize(r: PdfRectF) = Size(r.w * scale, r.h * scale)

        if (mode == EditorMode.EDIT_TEXT || mode == EditorMode.COVER ||
            mode == EditorMode.SELECT_TEXT) {
            lines.forEach { line ->
                drawRoundRect(
                    color = Color(0xFF111111).copy(alpha = 0.06f),
                    topLeft = rectOffset(line.rect), size = rectSize(line.rect),
                    cornerRadius = CornerRadius(3f, 3f))
                drawRoundRect(
                    color = Color(0xFF111111).copy(alpha = 0.28f),
                    topLeft = rectOffset(line.rect), size = rectSize(line.rect),
                    cornerRadius = CornerRadius(3f, 3f),
                    style = Stroke(width = 1f))
            }
        }

        ops.filter { !it.hidden }.forEach { op ->
            val isSelected = op.id == selectedOpId
            val shift = if (isSelected && movePreview != null) movePreview
                        else PdfPoint(0f, 0f)
            val drawOp = if (shift.x != 0f || shift.y != 0f)
                transformOp(op, shift.x, shift.y) else op
            val centre = Offset(
                (drawOp.rect.x + drawOp.rect.w / 2f) * scale,
                (drawOp.rect.y + drawOp.rect.h / 2f) * scale)
            withTransform({
                if (drawOp.rotation != 0f) rotate(drawOp.rotation, centre)
            }) {
            when (drawOp.kind) {
                PdfEditKind.COVER -> drawRect(
                    Color(drawOp.coverColorArgb).copy(alpha = drawOp.opacity),
                    rectOffset(drawOp.rect), rectSize(drawOp.rect))
                PdfEditKind.REPLACE_TEXT, PdfEditKind.ADD_TEXT -> {
                    if (drawOp.kind == PdfEditKind.REPLACE_TEXT)
                        drawRect(Color(drawOp.coverColorArgb)
                            .copy(alpha = drawOp.opacity),
                            rectOffset(drawOp.rect), rectSize(drawOp.rect))
                    val family = drawOp.fontId?.let { fontFamilies[it] }
                        ?: if (drawOp.serif) FontFamily.Serif
                           else FontFamily.SansSerif
                    drawOp.text.split("\n").filter { it.isNotBlank() }
                        .forEachIndexed { i, rawLine ->
                            val text = if (drawOp.fontId != null) rawLine
                                       else sanitizePdfText(rawLine)
                            if (text.isEmpty()) return@forEachIndexed
                            val layout = textMeasurer.measure(text, TextStyle(
                                fontSize = with(density) {
                                    (drawOp.fontSize * scale).toSp() },
                                color = Color(drawOp.colorArgb)
                                    .copy(alpha = drawOp.opacity),
                                fontFamily = family,
                                fontWeight = if (drawOp.bold) FontWeight.Bold
                                             else FontWeight.Normal,
                                fontStyle = if (drawOp.italic) FontStyle.Italic
                                            else FontStyle.Normal,
                                letterSpacing = with(density) {
                                    (drawOp.letterSpacing * scale).toSp() }))
                            val xOff = when (drawOp.align) {
                                1 -> max(0f, (drawOp.rect.w * scale -
                                    layout.size.width) / 2f)
                                2 -> max(0f, drawOp.rect.w * scale -
                                    layout.size.width)
                                else -> 0f
                            }
                            drawText(layout, topLeft = Offset(
                                drawOp.rect.x * scale + xOff,
                                (drawOp.effectiveBaseline() +
                                    i * drawOp.fontSize *
                                        drawOp.lineSpacing) * scale -
                                    layout.firstBaseline))
                        }
                }
                PdfEditKind.HIGHLIGHT -> drawRect(
                    Color(drawOp.colorArgb)
                        .copy(alpha = 0.35f * drawOp.opacity),
                    rectOffset(drawOp.rect), rectSize(drawOp.rect))
                PdfEditKind.RECT -> drawRect(
                    Color(drawOp.colorArgb).copy(alpha = drawOp.opacity),
                    rectOffset(drawOp.rect), rectSize(drawOp.rect),
                    style = Stroke(width = drawOp.strokeWidth * scale))
                PdfEditKind.ELLIPSE -> drawOval(
                    Color(drawOp.colorArgb).copy(alpha = drawOp.opacity),
                    rectOffset(drawOp.rect), rectSize(drawOp.rect),
                    style = Stroke(width = drawOp.strokeWidth * scale))
                PdfEditKind.LINE -> if (drawOp.points.size >= 2) drawLine(
                    Color(drawOp.colorArgb).copy(alpha = drawOp.opacity),
                    px(drawOp.points[0]), px(drawOp.points[1]),
                    strokeWidth = drawOp.strokeWidth * scale,
                    cap = StrokeCap.Round)
                PdfEditKind.DRAW -> {
                    if (drawOp.points.size == 1) drawCircle(
                        Color(drawOp.colorArgb).copy(alpha = drawOp.opacity),
                        radius = max(1.5f, drawOp.strokeWidth * scale / 2),
                        center = px(drawOp.points[0]))
                    else if (drawOp.points.isNotEmpty()) {
                        val path = Path().apply {
                            moveTo(drawOp.points[0].x * scale,
                                drawOp.points[0].y * scale)
                            drawOp.points.drop(1).forEach {
                                lineTo(it.x * scale, it.y * scale) }
                        }
                        drawPath(path,
                            Color(drawOp.colorArgb)
                                .copy(alpha = drawOp.opacity),
                            style = Stroke(
                                width = drawOp.strokeWidth * scale,
                                cap = StrokeCap.Round))
                    }
                }
                PdfEditKind.IMAGE -> {
                    val bmp = opBitmaps[drawOp.id]
                    if (bmp != null) drawImage(bmp.asImageBitmap(),
                        alpha = drawOp.opacity,
                        dstOffset = IntOffset(
                            (drawOp.rect.x * scale).toInt(),
                            (drawOp.rect.y * scale).toInt()),
                        dstSize = IntSize(
                            max(1, (drawOp.rect.w * scale).toInt()),
                            max(1, (drawOp.rect.h * scale).toInt())))
                    else drawRect(Color(0xFF111111).copy(alpha = 0.15f),
                        rectOffset(drawOp.rect), rectSize(drawOp.rect))
                }
            }
            }
            if (isSelected) {
                val r = drawOp.rect.padded(5f)
                drawRoundRect(Color(0xFF175CD3),
                    topLeft = rectOffset(r), size = rectSize(r),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 2f))
                listOf(
                    Offset(r.x * scale, r.y * scale),
                    Offset(r.right * scale, r.y * scale),
                    Offset(r.x * scale, r.bottom * scale),
                    Offset(r.right * scale, r.bottom * scale)
                ).forEach { corner ->
                    drawCircle(Color.White, radius = 7f, center = corner)
                    drawCircle(Color(0xFF175CD3), radius = 7f,
                        center = corner, style = Stroke(width = 2f))
                }
            }
        }

        if (dragPreview.size >= 2) {
            val start = dragPreview.first()
            val end = dragPreview.last()
            when (mode) {
                EditorMode.HIGHLIGHT, EditorMode.SELECT_TEXT -> {
                    val r = rectFromDrag(start, end)
                    drawRect(Color(highlightColor).copy(alpha = 0.35f),
                        rectOffset(r), rectSize(r))
                    if (mode == EditorMode.SELECT_TEXT)
                        drawRect(Color(0xFF175CD3), rectOffset(r),
                            rectSize(r), style = Stroke(width = 1.5f))
                }
                EditorMode.COVER -> {
                    val r = rectFromDrag(start, end)
                    drawRect(Color.White.copy(alpha = 0.85f),
                        rectOffset(r), rectSize(r))
                    drawRect(Color(0xFF111111).copy(alpha = 0.4f),
                        rectOffset(r), rectSize(r), style = Stroke(width = 1f))
                }
                EditorMode.RECT -> {
                    val r = rectFromDrag(start, end)
                    drawRect(Color(inkColor), rectOffset(r), rectSize(r),
                        style = Stroke(width = strokeWidth * scale))
                }
                EditorMode.ELLIPSE -> {
                    val r = rectFromDrag(start, end)
                    drawOval(Color(inkColor), rectOffset(r), rectSize(r),
                        style = Stroke(width = strokeWidth * scale))
                }
                EditorMode.LINE -> drawLine(Color(inkColor),
                    px(start), px(end),
                    strokeWidth = strokeWidth * scale, cap = StrokeCap.Round)
                EditorMode.DRAW, EditorMode.ERASER -> {
                    val path = Path().apply {
                        moveTo(start.x * scale, start.y * scale)
                        dragPreview.drop(1).forEach {
                            lineTo(it.x * scale, it.y * scale) }
                    }
                    drawPath(path,
                        if (mode == EditorMode.ERASER)
                            Color(0xFFD92D20).copy(alpha = 0.5f)
                        else Color(inkColor),
                        style = Stroke(width = strokeWidth * scale,
                            cap = StrokeCap.Round))
                }
                else -> {}
            }
        }
    }
}

@Composable
private fun SignaturePadDialog(onDismiss: () -> Unit,
                               onDone: (List<List<Offset>>) -> Unit) {
    var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("Draw your signature", fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(180.dp)
                    .clip(RoundedCornerShape(16.dp)).background(Soft)
                    .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                    .onSizeChanged { padSize = it }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                if (padSize.width > 0) current = listOf(Offset(
                                    offset.x / padSize.width,
                                    offset.y / padSize.height))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (padSize.width > 0) current = current + Offset(
                                    (change.position.x / padSize.width)
                                        .coerceIn(0f, 1f),
                                    (change.position.y / padSize.height)
                                        .coerceIn(0f, 1f))
                            },
                            onDragEnd = {
                                if (current.size >= 2) strokes = strokes + listOf(current)
                                current = emptyList()
                            },
                            onDragCancel = { current = emptyList() })
                    }) {
                    Canvas(Modifier.fillMaxSize()) {
                        (strokes + listOf(current)).forEach { stroke ->
                            if (stroke.size >= 2) {
                                val path = Path().apply {
                                    moveTo(stroke[0].x * size.width,
                                        stroke[0].y * size.height)
                                    stroke.drop(1).forEach {
                                        lineTo(it.x * size.width,
                                            it.y * size.height) }
                                }
                                drawPath(path, Color(0xFF111111),
                                    style = Stroke(width = 3f,
                                        cap = StrokeCap.Round))
                            }
                        }
                    }
                    if (strokes.isEmpty() && current.isEmpty()) {
                        Text("Sign here", color = Muted, fontSize = 13.sp,
                            modifier = Modifier.align(Alignment.Center))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Visual signature image only — not a cryptographic " +
                    "digital signature.", color = Muted, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = strokes.isNotEmpty(),
                onClick = { onDone(strokes) }) {
                Text("Use signature", color = Ink,
                    fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { strokes = emptyList(); current = emptyList() }) {
                    Text("Clear", color = Muted) }
                TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) }
            }
        })
}
