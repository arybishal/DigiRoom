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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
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
    val imagePath: String? = null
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
    val serif: Boolean = false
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
    val serif: Boolean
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
        serif = inked.count { it.serif } * 2 >= inked.size && inked.isNotEmpty())
}

/** Line tapped at [point]: smallest containing line, else nearest within reach. */
fun findLineAt(lines: List<PdfTextLine>, point: PdfPoint,
               pad: Float = 6f, maxDistance: Float = 16f): PdfTextLine? {
    val containing = lines.filter { it.rect.contains(point, pad) }
    if (containing.isNotEmpty()) return containing.minByOrNull { it.rect.area }
    return lines.minByOrNull { it.rect.distanceTo(point) }
        ?.takeIf { it.rect.distanceTo(point) <= maxDistance }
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
private fun renderEditorPage(doc: PdfEditorDoc, pageIndex: Int): Bitmap {
    val geom = doc.pages[pageIndex]
    val scale = (1500f / max(1f, geom.displayWidth)).coerceIn(1f, 3f)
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
                .any { fontName.contains(it, ignoreCase = true) })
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

private fun drawOpPdf(context: Context, doc: PDDocument,
                      cs: PDPageContentStream, op: PdfEditOp,
                      cropLeft: Float, cropTop: Float) {
    val rectPdf = rectToPdf(op.rect, cropLeft, cropTop)
    when (op.kind) {
        PdfEditKind.COVER -> cs.fillRectPdf(rectPdf, op.coverColorArgb)
        PdfEditKind.REPLACE_TEXT, PdfEditKind.ADD_TEXT -> {
            if (op.kind == PdfEditKind.REPLACE_TEXT)
                cs.fillRectPdf(rectPdf, op.coverColorArgb)
            val text = sanitizePdfText(op.text)
            if (text.isNotEmpty()) {
                cs.beginText()
                cs.setFont(type1Font(op.bold, op.serif), op.fontSize)
                cs.setNonStrokingColor(
                    argbRed(op.colorArgb), argbGreen(op.colorArgb),
                    argbBlue(op.colorArgb))
                cs.newLineAtOffset(cropLeft + op.rect.x,
                    cropTop - op.effectiveBaseline())
                cs.showText(text)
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
                pageOps.forEach { op ->
                    drawOpPdf(context, pdf, cs, op,
                        crop.lowerLeftX, crop.upperRightY)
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

    // Render current page + extract its text lines.
    LaunchedEffect(currentDoc, page) {
        val d = currentDoc ?: return@LaunchedEffect
        pageBitmap = null
        try {
            pageBitmap = withContext(Dispatchers.IO) { renderEditorPage(d, page) }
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

    fun handleGesture(start: PdfPoint, points: List<PdfPoint>, isTap: Boolean) {
        val g = geom ?: return
        val end = points.lastOrNull() ?: start
        when (mode) {
            EditorMode.EDIT_TEXT -> {
                if (!isTap) return
                val line = findLineAt(pageLines, start)
                if (line == null) {
                    toast(if (pageLines.isEmpty())
                        "No selectable text on this page — it may be a scan. " +
                            "Use Add text or Cover instead."
                    else "No text line there — tap a highlighted line.")
                } else {
                    replaceLine = line
                    dialogText = line.text
                    dialogSize = line.fontSize.coerceIn(6f, 72f)
                    dialogColor = line.colorArgb
                    dialogBold = line.bold
                    fitWidth = true
                }
            }
            EditorMode.ADD_TEXT -> {
                if (!isTap) return
                addTextAt = start
                dialogText = ""
                dialogSize = 16f
                dialogColor = inkColor
                dialogBold = false
            }
            EditorMode.COVER -> {
                if (isTap) {
                    val line = findLineAt(pageLines, start)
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
                    points = sampled))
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
        { start: PdfPoint, points: List<PdfPoint>, isTap: Boolean ->
            handleGesture(start, points, isTap) })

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

    Screen("PDF Editor", onBack = {
        if (history.ops.isNotEmpty() && resultCurrent == null)
            showExitConfirm = true else back()
    }) {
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
            return@Screen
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
            EditorMode.DRAW, EditorMode.RECT, EditorMode.ELLIPSE,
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

        // ----- Page canvas -----
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center) {
            val maxW = maxWidth
            val maxH = maxHeight
            val aspect = geom.displayWidth / max(1f, geom.displayHeight)
            val pageW = if (maxW / aspect <= maxH) maxW else maxH * aspect
            val pageH = pageW / aspect
            Box(Modifier.size(pageW, pageH)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .border(1.dp, Hairline, RoundedCornerShape(8.dp))) {
                pageBitmap?.let { bmp ->
                    Image(bmp.asImageBitmap(), "Page ${page + 1}",
                        Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                } ?: Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = Ink,
                        modifier = Modifier.size(28.dp))
                }
                EditorOverlay(
                    geom = geom, page = page, mode = mode,
                    ops = history.opsOnPage(page), lines = pageLines,
                    dragPreview = dragPreview, inkColor = inkColor,
                    highlightColor = highlightColor, strokeWidth = strokeWidth,
                    opBitmaps = opBitmaps,
                    onPreview = { dragPreview = it },
                    onGesture = { s, pts, tap -> gestureHandler(s, pts, tap) })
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
                    Text("Size ${dialogSize.toInt()} pt", color = Muted,
                        fontSize = 12.sp)
                    Slider(dialogSize, { dialogSize = it },
                        valueRange = 6f..72f,
                        colors = SliderDefaults.colors(
                            thumbColor = Ink, activeTrackColor = Ink,
                            inactiveTrackColor = Hairline))
                    ColorPalette(EDITOR_COLORS, dialogColor) { dialogColor = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(fitWidth, { fitWidth = it },
                            colors = CheckboxDefaults.colors(checkedColor = Ink))
                        Text("Fit to original width", color = Ink, fontSize = 13.sp)
                        Spacer(Modifier.width(8.dp))
                        Checkbox(dialogBold, { dialogBold = it },
                            colors = CheckboxDefaults.colors(checkedColor = Ink))
                        Text("Bold", color = Ink, fontSize = 13.sp)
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
                            bold = dialogBold, serif = line.serif))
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
                    Spacer(Modifier.height(10.dp))
                    Text("Size ${dialogSize.toInt()} pt", color = Muted,
                        fontSize = 12.sp)
                    Slider(dialogSize, { dialogSize = it },
                        valueRange = 8f..48f,
                        colors = SliderDefaults.colors(
                            thumbColor = Ink, activeTrackColor = Ink,
                            inactiveTrackColor = Hairline))
                    ColorPalette(EDITOR_COLORS, dialogColor) { dialogColor = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(dialogBold, { dialogBold = it },
                            colors = CheckboxDefaults.colors(checkedColor = Ink))
                        Text("Bold", color = Ink, fontSize = 13.sp)
                    }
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
                                bold = dialogBold))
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

/** Transparent overlay: draws ops + line hints, captures tap/drag gestures. */
@Composable
private fun EditorOverlay(
    geom: PdfPageGeom, page: Int, mode: EditorMode,
    ops: List<PdfEditOp>, lines: List<PdfTextLine>,
    dragPreview: List<PdfPoint>, inkColor: Int, highlightColor: Int,
    strokeWidth: Float, opBitmaps: Map<String, Bitmap?>,
    onPreview: (List<PdfPoint>) -> Unit,
    onGesture: (PdfPoint, List<PdfPoint>, Boolean) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val previewHandler by rememberUpdatedState(onPreview)
    val gesture by rememberUpdatedState(onGesture)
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
                while (!up) {
                    val next = awaitPointerEvent(PointerEventPass.Initial)
                    val change = next.changes.firstOrNull { it.id == down.id }
                        ?: break
                    change.consume()
                    val p = toPdf(change.position)
                    maxTravel = max(maxTravel,
                        hypot(p.x - start.x, p.y - start.y))
                    if (points.last() != p) points += p
                    previewHandler(points.toList())
                    if (change.changedToUp() || !change.pressed) up = true
                }
                previewHandler(emptyList())
                // Under ~5pt of travel counts as a tap.
                gesture(start, points.toList(), maxTravel < 5f)
            }
        }
    }) {
        val scale = size.width / max(1f, geom.displayWidth)
        fun px(p: PdfPoint) = Offset(p.x * scale, p.y * scale)
        fun rectOffset(r: PdfRectF) = Offset(r.x * scale, r.y * scale)
        fun rectSize(r: PdfRectF) = Size(r.w * scale, r.h * scale)

        // Tappable-line hints while editing/covering text.
        if (mode == EditorMode.EDIT_TEXT || mode == EditorMode.COVER) {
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

        ops.forEach { op ->
            when (op.kind) {
                PdfEditKind.COVER -> drawRect(Color(op.coverColorArgb),
                    rectOffset(op.rect), rectSize(op.rect))
                PdfEditKind.REPLACE_TEXT, PdfEditKind.ADD_TEXT -> {
                    if (op.kind == PdfEditKind.REPLACE_TEXT)
                        drawRect(Color(op.coverColorArgb),
                            rectOffset(op.rect), rectSize(op.rect))
                    val text = sanitizePdfText(op.text)
                    if (text.isNotEmpty()) {
                        val layout = textMeasurer.measure(text, TextStyle(
                            fontSize = with(density) {
                                (op.fontSize * scale).toSp() },
                            color = Color(op.colorArgb),
                            fontFamily = if (op.serif) FontFamily.Serif
                                         else FontFamily.SansSerif,
                            fontWeight = if (op.bold) FontWeight.Bold
                                         else FontWeight.Normal))
                        drawText(layout, topLeft = Offset(
                            op.rect.x * scale,
                            op.effectiveBaseline() * scale - layout.firstBaseline))
                    }
                }
                PdfEditKind.HIGHLIGHT -> drawRect(
                    Color(op.colorArgb).copy(alpha = 0.35f),
                    rectOffset(op.rect), rectSize(op.rect))
                PdfEditKind.RECT -> drawRect(Color(op.colorArgb),
                    rectOffset(op.rect), rectSize(op.rect),
                    style = Stroke(width = op.strokeWidth * scale))
                PdfEditKind.ELLIPSE -> drawOval(Color(op.colorArgb),
                    rectOffset(op.rect), rectSize(op.rect),
                    style = Stroke(width = op.strokeWidth * scale))
                PdfEditKind.LINE -> if (op.points.size >= 2) drawLine(
                    Color(op.colorArgb), px(op.points[0]), px(op.points[1]),
                    strokeWidth = op.strokeWidth * scale, cap = StrokeCap.Round)
                PdfEditKind.DRAW -> {
                    if (op.points.size == 1) drawCircle(Color(op.colorArgb),
                        radius = max(1.5f, op.strokeWidth * scale / 2),
                        center = px(op.points[0]))
                    else if (op.points.isNotEmpty()) {
                        val path = Path().apply {
                            moveTo(op.points[0].x * scale, op.points[0].y * scale)
                            op.points.drop(1).forEach { lineTo(it.x * scale, it.y * scale) }
                        }
                        drawPath(path, Color(op.colorArgb),
                            style = Stroke(width = op.strokeWidth * scale,
                                cap = StrokeCap.Round))
                    }
                }
                PdfEditKind.IMAGE -> {
                    val bmp = opBitmaps[op.id]
                    if (bmp != null) drawImage(bmp.asImageBitmap(),
                        dstOffset = IntOffset(
                            (op.rect.x * scale).toInt(), (op.rect.y * scale).toInt()),
                        dstSize = IntSize(
                            max(1, (op.rect.w * scale).toInt()),
                            max(1, (op.rect.h * scale).toInt())))
                    else drawRect(Color(0xFF111111).copy(alpha = 0.15f),
                        rectOffset(op.rect), rectSize(op.rect))
                }
            }
        }

        // In-progress drag preview.
        if (dragPreview.size >= 2) {
            val start = dragPreview.first()
            val end = dragPreview.last()
            when (mode) {
                EditorMode.HIGHLIGHT -> {
                    val r = rectFromDrag(start, end)
                    drawRect(Color(highlightColor).copy(alpha = 0.35f),
                        rectOffset(r), rectSize(r))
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
                EditorMode.DRAW -> {
                    val path = Path().apply {
                        moveTo(start.x * scale, start.y * scale)
                        dragPreview.drop(1).forEach {
                            lineTo(it.x * scale, it.y * scale) }
                    }
                    drawPath(path, Color(inkColor),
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
