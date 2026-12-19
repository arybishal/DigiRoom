package com.digitalroom.app

import android.content.Context
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import kotlin.math.max
import kotlin.math.min

// =====================================================================
// PDF Editor page operations + viewport math (v0.9.2 follow-up).
//
// Page ops (delete / duplicate / move) run on a WORKING COPY: the
// source file is never modified. Each op loads the current working
// file, mutates the page tree in place (so metadata, outlines and
// untouched pages are preserved as-is), and saves a fresh file under
// cacheDir/pdf-editor-pages/. The caller then swaps its PdfPicked /
// render file to the returned file and remaps its edit ops with the
// pure remap* functions below so overlays stay on the right pages.
// A password-protected source is saved WITHOUT its password (same
// policy as applyPdfEdits) — the working copy must stay openable by
// PdfRenderer and by later page ops with an empty password.
//
// All file functions are BLOCKING; call on IO/Default.
// =====================================================================

// ---------- Pure edit-op remapping (unit-tested) ----------

/**
 * Ops after deleting [deleted] pages: ops on deleted pages are
 * dropped, ops on later pages shift down by the number of deleted
 * pages before them. Order and ids are preserved.
 */
fun remapOpsAfterDelete(ops: List<PdfEditOp>, deleted: Set<Int>): List<PdfEditOp> {
    if (deleted.isEmpty()) return ops
    return ops.mapNotNull { op ->
        if (op.page in deleted) null
        else {
            val shift = deleted.count { it < op.page }
            if (shift == 0) op else op.copy(page = op.page - shift)
        }
    }
}

/**
 * Ops after moving the page at [from] to index [to] in a document of
 * [pageCount] pages (same semantics as removing at [from] and
 * inserting at [to], so the moved page ends up exactly at [to]).
 * Pages between the two indices shift by one towards [from].
 */
fun remapOpsAfterMove(ops: List<PdfEditOp>, from: Int, to: Int,
                      pageCount: Int): List<PdfEditOp> {
    require(pageCount > 0) { "PDF has no pages." }
    require(from in 0 until pageCount) { "Page ${from + 1} is outside 1-$pageCount." }
    require(to in 0 until pageCount) { "Page ${to + 1} is outside 1-$pageCount." }
    if (from == to) return ops
    return ops.map { op ->
        val newPage = when {
            op.page == from -> to
            from < to && op.page in (from + 1)..to -> op.page - 1
            to < from && op.page in to until from -> op.page + 1
            else -> op.page
        }
        if (newPage == op.page) op else op.copy(page = newPage)
    }
}

/**
 * Ops after inserting a duplicate of page [source] at [insertAt]
 * (normally source + 1): ops on pages at/after [insertAt] shift up
 * by one, and copies of the source page's ops land on [insertAt]
 * with fresh ids (so selection/undo never sees duplicate ids).
 * Copies are taken from the pre-shift source ops, so this also works
 * when [insertAt] <= [source]. Copied ops are appended after the
 * shifted ops, keeping their relative (z-)order on the new page.
 */
fun remapOpsAfterDuplicate(ops: List<PdfEditOp>, source: Int,
                           insertAt: Int): List<PdfEditOp> {
    require(source >= 0) { "Invalid page ${source + 1}." }
    require(insertAt >= 0) { "Invalid insert position ${insertAt + 1}." }
    val shifted = ops.map { op ->
        if (op.page >= insertAt) op.copy(page = op.page + 1) else op
    }
    val usedIds = ops.mapTo(mutableSetOf()) { it.id }
    val copies = ops.filter { it.page == source }.map { op ->
        var id = newId()
        while (id in usedIds) id = newId()
        usedIds += id
        op.copy(id = id, page = insertAt)
    }
    return shifted + copies
}

// ---------- Pure viewport math (unit-tested) ----------

/**
 * Zoom/pan state for the page preview. The page is displayed
 * centered at (containerW/2 + panX, containerH/2 + panY) with size
 * (fitW * zoom, fitH * zoom), where fitW/fitH is the page's size at
 * zoom 1 (typically fit-to-container). Pan is in container pixels.
 */
data class PdfViewport(val zoom: Float = 1f, val panX: Float = 0f,
                       val panY: Float = 0f)

private fun clampZoom(zoom: Float, minZoom: Float, maxZoom: Float): Float {
    val lo = min(minZoom, maxZoom)
    val hi = max(minZoom, maxZoom)
    return if (zoom.isNaN()) lo.coerceAtLeast(1f).coerceAtMost(hi)
           else zoom.coerceIn(lo, hi)
}

/**
 * Clamp zoom to [minZoom]..[maxZoom] and pan so the page can't be
 * lost off-screen: when the page is larger than the container, pan
 * may overshoot the flush-edge position by a margin of 25% of the
 * container dimension; when it is smaller, it may move at most that
 * margin away from center. Degenerate sizes reset pan to center.
 */
fun clampViewport(v: PdfViewport, containerW: Float, containerH: Float,
                  fitW: Float, fitH: Float,
                  minZoom: Float = 0.5f, maxZoom: Float = 6f): PdfViewport {
    val zoom = clampZoom(v.zoom, minZoom, maxZoom)
    if (containerW <= 0f || containerH <= 0f || fitW <= 0f || fitH <= 0f ||
        containerW.isNaN() || containerH.isNaN() || fitW.isNaN() || fitH.isNaN()) {
        return PdfViewport(zoom, 0f, 0f)
    }
    val maxPanX = max(0f, (fitW * zoom - containerW) / 2f) + containerW * 0.25f
    val maxPanY = max(0f, (fitH * zoom - containerH) / 2f) + containerH * 0.25f
    return PdfViewport(
        zoom,
        if (v.panX.isNaN()) 0f else v.panX.coerceIn(-maxPanX, maxPanX),
        if (v.panY.isNaN()) 0f else v.panY.coerceIn(-maxPanY, maxPanY))
}

/**
 * Zoom by [factor] around the gesture centroid (container coords):
 * the page point under the centroid stays under the centroid.
 * The result is clamped, so at the pan limits stability gives way
 * to keeping the page reachable.
 */
fun zoomViewportAt(v: PdfViewport, factor: Float,
                   centroidX: Float, centroidY: Float,
                   containerW: Float, containerH: Float,
                   fitW: Float, fitH: Float,
                   minZoom: Float = 0.5f, maxZoom: Float = 6f): PdfViewport {
    val start = clampViewport(v, containerW, containerH, fitW, fitH, minZoom, maxZoom)
    if (factor <= 0f || factor.isNaN() || centroidX.isNaN() || centroidY.isNaN() ||
        containerW <= 0f || containerH <= 0f || fitW <= 0f || fitH <= 0f) return start
    val newZoom = clampZoom(start.zoom * factor, minZoom, maxZoom)
    if (newZoom == start.zoom) return start
    // Offset of the centroid from the page center scales with zoom;
    // move the center so that same page point stays at the centroid.
    val ratio = newZoom / start.zoom
    val centerX = containerW / 2f + start.panX
    val centerY = containerH / 2f + start.panY
    val newPanX = centroidX - (centroidX - centerX) * ratio - containerW / 2f
    val newPanY = centroidY - (centroidY - centerY) * ratio - containerH / 2f
    return clampViewport(PdfViewport(newZoom, newPanX, newPanY),
        containerW, containerH, fitW, fitH, minZoom, maxZoom)
}

/** Zoom at which a page [fitW] wide (at zoom 1) exactly fills [containerW]. */
fun fitZoomForWidth(containerW: Float, fitW: Float): Float =
    if (containerW > 0f && fitW > 0f) containerW / fitW else 1f

/** Zoom at which a page [fitH] tall (at zoom 1) exactly fills [containerH]. */
fun fitZoomForHeight(containerH: Float, fitH: Float): Float =
    if (containerH > 0f && fitH > 0f) containerH / fitH else 1f

/** Zoom at which the whole page fits inside the container. */
fun fitZoom(containerW: Float, containerH: Float,
            fitW: Float, fitH: Float): Float =
    min(fitZoomForWidth(containerW, fitW), fitZoomForHeight(containerH, fitH))

// ---------- Blocking page ops on a working copy ----------

/** Directory holding editor working copies after page ops. */
private fun pageOpsDir(context: Context): File =
    File(context.cacheDir, "pdf-editor-pages").apply { mkdirs() }

/**
 * Save [doc] as cacheDir/pdf-editor-pages/<timestamp>-<name>.pdf and
 * return the file. Never overwrites [input]'s file (PdfBox may still
 * be reading it through a random-access handle while saving) or an
 * earlier working copy from the same millisecond.
 */
private fun saveWorkingCopy(context: Context, doc: PDDocument,
                            input: PdfPicked, password: String): File {
    if (password.isNotEmpty()) doc.setAllSecurityToBeRemoved(true)
    val dir = pageOpsDir(context)
    val stamp = System.currentTimeMillis()
    val base = pdfBaseName(input.name)
    var name = "$stamp-$base.pdf"
    var n = 2
    while (File(dir, name).exists() ||
           File(dir, name).canonicalPath == input.file.canonicalPath) {
        name = "$stamp-$base-${n++}.pdf"
    }
    return saveDoc(doc, dir, name)
}

private fun requirePage(index: Int, pageCount: Int) {
    require(index in 0 until pageCount) {
        "Page ${index + 1} is outside 1-$pageCount." }
}

/**
 * Delete [pages] (0-based) from a working copy of [input] and return
 * the new file. Refuses to delete every page.
 */
fun deletePdfPages(context: Context, input: PdfPicked, password: String,
                   pages: Set<Int>): File {
    require(pages.isNotEmpty()) { "Select at least one page to delete." }
    return loadPdf(context, input.file, password).use { doc ->
        val total = doc.numberOfPages
        require(total > 0) { "This PDF has no pages." }
        pages.forEach { requirePage(it, total) }
        require(pages.size < total) { "You can't delete every page." }
        // Descending so earlier indices stay valid while removing.
        pages.sortedDescending().forEach { doc.removePage(it) }
        saveWorkingCopy(context, doc, input, password)
    }
}

/**
 * Duplicate page [page] (0-based), inserting the copy immediately
 * after it, and return the working-copy file.
 *
 * PdfBox's importPage appends a new page sharing the source's
 * content stream and resources objects. Inside the SAME document
 * that sharing is valid and keeps the file small; later overlay
 * edits append a new content stream to the duplicate's own page
 * dictionary, so the original page is not modified. Annotations are
 * not carried over by importPage. The imported page is then moved
 * from the end of the document to right after the source.
 */
fun duplicatePdfPage(context: Context, input: PdfPicked, password: String,
                     page: Int): File {
    return loadPdf(context, input.file, password).use { doc ->
        val total = doc.numberOfPages
        require(total > 0) { "This PDF has no pages." }
        requirePage(page, total)
        val source = doc.getPage(page)
        val imported = doc.importPage(source)
        // importPage copies media/crop box + rotation; carry the
        // remaining boxes and make sure resources survived (they can
        // be inherited from the page tree on the source).
        imported.artBox = source.artBox
        imported.bleedBox = source.bleedBox
        imported.trimBox = source.trimBox
        if (imported.resources == null) imported.resources = source.resources
        if (page < total - 1) {
            // importPage appended at the end; move it after the source.
            doc.pages.remove(imported)
            doc.pages.insertAfter(imported, source)
        }
        saveWorkingCopy(context, doc, input, password)
    }
}

/**
 * Move the page at [from] to index [to] (0-based; the page ends up
 * exactly at [to], matching [remapOpsAfterMove]) and return the
 * working-copy file. Moving to the same index returns an unchanged
 * copy.
 */
fun movePdfPage(context: Context, input: PdfPicked, password: String,
                from: Int, to: Int): File {
    return loadPdf(context, input.file, password).use { doc ->
        val total = doc.numberOfPages
        require(total > 0) { "This PDF has no pages." }
        requirePage(from, total)
        requirePage(to, total)
        if (from != to) {
            val moving = doc.getPage(from)
            doc.pages.remove(moving)
            // After removal the page currently at [to] is the one the
            // moved page must precede; at the end it just appends.
            if (to >= doc.numberOfPages) doc.addPage(moving)
            else doc.pages.insertBefore(moving, doc.getPage(to))
        }
        saveWorkingCopy(context, doc, input, password)
    }
}

/** Page geometries (crop box + rotation) of [file], in page order. */
fun pdfPageGeoms(context: Context, file: File, password: String): List<PdfPageGeom> =
    loadPdf(context, file, password).use { doc ->
        (0 until doc.numberOfPages).map { i ->
            val page = doc.getPage(i)
            PdfPageGeom(page.cropBox.width, page.cropBox.height, page.rotation)
        }
    }
