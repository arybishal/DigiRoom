package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class PdfPageOpsTest {

    private fun op(id: String, page: Int) =
        PdfEditOp(id, page, PdfEditKind.COVER, PdfRectF(10f, 10f, 50f, 12f))

    private fun pagesOf(ops: List<PdfEditOp>) = ops.map { it.id to it.page }

    // ----- remapOpsAfterDelete -----

    @Test fun deleteDropsAndShifts() {
        val ops = listOf(op("a", 0), op("b", 1), op("c", 2), op("d", 3), op("e", 4))
        assertEquals(
            listOf("a" to 0, "c" to 1, "e" to 2),
            pagesOf(remapOpsAfterDelete(ops, setOf(1, 3))))
    }

    @Test fun deleteFirstAndLast() {
        val ops = listOf(op("a", 0), op("b", 1), op("c", 2))
        assertEquals(listOf("b" to 0), pagesOf(remapOpsAfterDelete(ops, setOf(0, 2))))
        assertEquals(ops, remapOpsAfterDelete(ops, emptySet()))
        assertTrue(remapOpsAfterDelete(ops, setOf(0, 1, 2)).isEmpty())
    }

    // ----- remapOpsAfterMove -----

    @Test fun moveForwardShiftsBetweenDown() {
        val ops = (0..4).map { op("p$it", it) }
        // Move page 1 to index 3: order becomes 0,2,3,1,4.
        assertEquals(
            listOf("p0" to 0, "p1" to 3, "p2" to 1, "p3" to 2, "p4" to 4),
            pagesOf(remapOpsAfterMove(ops, from = 1, to = 3, pageCount = 5)))
    }

    @Test fun moveBackwardShiftsBetweenUp() {
        val ops = (0..4).map { op("p$it", it) }
        // Move page 3 to index 1: order becomes 0,3,1,2,4.
        assertEquals(
            listOf("p0" to 0, "p1" to 2, "p2" to 3, "p3" to 1, "p4" to 4),
            pagesOf(remapOpsAfterMove(ops, from = 3, to = 1, pageCount = 5)))
    }

    @Test fun moveToEndsAndNoOp() {
        val ops = (0..2).map { op("p$it", it) }
        assertEquals(listOf("p0" to 2, "p1" to 0, "p2" to 1),
            pagesOf(remapOpsAfterMove(ops, 0, 2, 3)))
        assertEquals(listOf("p0" to 1, "p1" to 2, "p2" to 0),
            pagesOf(remapOpsAfterMove(ops, 2, 0, 3)))
        assertEquals(ops, remapOpsAfterMove(ops, 1, 1, 3))
    }

    @Test fun moveValidatesIndices() {
        val ops = listOf(op("a", 0))
        assertThrows(IllegalArgumentException::class.java) {
            remapOpsAfterMove(ops, -1, 0, 3) }
        assertThrows(IllegalArgumentException::class.java) {
            remapOpsAfterMove(ops, 0, 3, 3) }
        assertThrows(IllegalArgumentException::class.java) {
            remapOpsAfterMove(ops, 0, 0, 0) }
    }

    // ----- remapOpsAfterDuplicate -----

    @Test fun duplicateAfterSourceCopiesOpsWithNewIds() {
        val ops = listOf(op("a", 0), op("b", 1), op("c", 1), op("d", 2))
        val out = remapOpsAfterDuplicate(ops, source = 1, insertAt = 2)
        // Originals: d shifts 2 -> 3; copies of b/c land on page 2.
        assertEquals(6, out.size)
        assertEquals(
            listOf("a" to 0, "b" to 1, "c" to 1, "d" to 3),
            pagesOf(out.take(4)))
        val copies = out.drop(4)
        assertEquals(listOf(2, 2), copies.map { it.page })
        assertEquals(ops[1].rect, copies[0].rect)
        assertEquals(ops[2].kind, copies[1].kind)
        // Fresh, unique ids — never colliding with existing ops.
        val ids = out.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertFalse(copies[0].id in setOf("a", "b", "c", "d"))
    }

    @Test fun duplicateBeforeSourceStillCopiesSourceOps() {
        val ops = listOf(op("a", 0), op("b", 2))
        // Insert copy of page 2 at index 0: everything shifts up,
        // the copy (of the pre-shift page 2) lands on page 0.
        val out = remapOpsAfterDuplicate(ops, source = 2, insertAt = 0)
        assertEquals(listOf("a" to 1, "b" to 3), pagesOf(out.take(2)))
        assertEquals(0, out[2].page)
        assertNotEquals("b", out[2].id)
    }

    @Test fun duplicatePageWithoutOpsJustShifts() {
        val ops = listOf(op("a", 0), op("b", 2))
        val out = remapOpsAfterDuplicate(ops, source = 1, insertAt = 2)
        assertEquals(listOf("a" to 0, "b" to 3), pagesOf(out))
        assertThrows(IllegalArgumentException::class.java) {
            remapOpsAfterDuplicate(ops, -1, 0) }
    }

    // ----- clampViewport -----

    // Container 400x600, page fits exactly at zoom 1 unless stated.
    @Test fun clampZoomBounds() {
        assertEquals(6f, clampViewport(PdfViewport(100f), 400f, 600f, 400f, 600f).zoom, 0.001f)
        assertEquals(0.5f, clampViewport(PdfViewport(0.01f), 400f, 600f, 400f, 600f).zoom, 0.001f)
        assertEquals(2f, clampViewport(PdfViewport(2f), 400f, 600f, 400f, 600f).zoom, 0.001f)
        // Custom bounds.
        assertEquals(3f, clampViewport(PdfViewport(9f), 400f, 600f, 400f, 600f,
            minZoom = 1f, maxZoom = 3f).zoom, 0.001f)
    }

    @Test fun clampPanSmallPageAllowsQuarterContainerMargin() {
        // Page 200x300 in 400x600 at zoom 1: smaller than container,
        // so pan is limited to the 25% margin (100 x 150).
        val v = clampViewport(PdfViewport(1f, 1000f, -1000f), 400f, 600f, 200f, 300f)
        assertEquals(100f, v.panX, 0.001f)
        assertEquals(-150f, v.panY, 0.001f)
        // Inside the margin: untouched.
        val ok = clampViewport(PdfViewport(1f, 40f, -60f), 400f, 600f, 200f, 300f)
        assertEquals(PdfViewport(1f, 40f, -60f), ok)
    }

    @Test fun clampPanLargePageFlushPlusMargin() {
        // Zoom 2: page 800x1200. Flush-edge pan is (800-400)/2=200,
        // plus 25% of 400 = 100 margin -> max 300 (Y: 300+150=450).
        val v = clampViewport(PdfViewport(2f, 9999f, -9999f), 400f, 600f, 400f, 600f)
        assertEquals(300f, v.panX, 0.001f)
        assertEquals(-450f, v.panY, 0.001f)
        // Exactly flush is allowed.
        val flush = clampViewport(PdfViewport(2f, 200f, -300f), 400f, 600f, 400f, 600f)
        assertEquals(PdfViewport(2f, 200f, -300f), flush)
    }

    @Test fun clampDegenerateSizesCenterPage() {
        assertEquals(PdfViewport(1f, 0f, 0f),
            clampViewport(PdfViewport(1f, 50f, 50f), 0f, 600f, 400f, 600f))
        assertEquals(PdfViewport(1f, 0f, 0f),
            clampViewport(PdfViewport(1f, 50f, 50f), 400f, 600f, 0f, 600f))
    }

    // ----- zoomViewportAt -----

    /** Page-relative position (0..1 across the page) of a container point. */
    private fun relX(v: PdfViewport, cx: Float, containerW: Float, fitW: Float) =
        (cx - (containerW / 2f + v.panX)) / (fitW * v.zoom) + 0.5f

    private fun relY(v: PdfViewport, cy: Float, containerH: Float, fitH: Float) =
        (cy - (containerH / 2f + v.panY)) / (fitH * v.zoom) + 0.5f

    @Test fun zoomAtKeepsCentroidPointStable() {
        val before = PdfViewport(1f, 0f, 0f)
        val after = zoomViewportAt(before, 2f, 300f, 450f, 400f, 600f, 400f, 600f)
        assertEquals(2f, after.zoom, 0.001f)
        assertEquals(-100f, after.panX, 0.001f)
        assertEquals(-150f, after.panY, 0.001f)
        assertEquals(relX(before, 300f, 400f, 400f), relX(after, 300f, 400f, 400f), 0.0001f)
        assertEquals(relY(before, 450f, 600f, 600f), relY(after, 450f, 600f, 600f), 0.0001f)
    }

    @Test fun zoomAtFromPannedStateIsStable() {
        val before = PdfViewport(2f, 50f, -80f)
        val after = zoomViewportAt(before, 1.5f, 120f, 500f, 400f, 600f, 400f, 600f)
        assertEquals(3f, after.zoom, 0.001f)
        assertEquals(relX(before, 120f, 400f, 400f), relX(after, 120f, 400f, 400f), 0.0001f)
        assertEquals(relY(before, 500f, 600f, 600f), relY(after, 500f, 600f, 600f), 0.0001f)
        // Zooming back out by the inverse factor restores the viewport.
        val back = zoomViewportAt(after, 1f / 1.5f, 120f, 500f, 400f, 600f, 400f, 600f)
        assertEquals(before.zoom, back.zoom, 0.001f)
        assertEquals(before.panX, back.panX, 0.01f)
        assertEquals(before.panY, back.panY, 0.01f)
    }

    @Test fun zoomAtCenterKeepsPan() {
        val after = zoomViewportAt(PdfViewport(1f, 0f, 0f), 3f,
            200f, 300f, 400f, 600f, 400f, 600f)
        assertEquals(PdfViewport(3f, 0f, 0f), after)
    }

    @Test fun zoomAtClampsToZoomBounds() {
        val maxed = zoomViewportAt(PdfViewport(5f, 0f, 0f), 4f,
            200f, 300f, 400f, 600f, 400f, 600f)
        assertEquals(6f, maxed.zoom, 0.001f)
        // Already at max: no zoom change, no pan jump.
        val stuck = zoomViewportAt(PdfViewport(6f, 10f, 10f), 2f,
            300f, 450f, 400f, 600f, 400f, 600f)
        assertEquals(PdfViewport(6f, 10f, 10f), stuck)
        val mined = zoomViewportAt(PdfViewport(1f, 0f, 0f), 0.01f,
            200f, 300f, 400f, 600f, 400f, 600f)
        assertEquals(0.5f, mined.zoom, 0.001f)
        // Invalid factor: unchanged (but clamped).
        assertEquals(PdfViewport(1f, 0f, 0f), zoomViewportAt(
            PdfViewport(1f, 0f, 0f), 0f, 200f, 300f, 400f, 600f, 400f, 600f))
    }

    @Test fun zoomAtPanStillClamped() {
        // Narrow page (100 wide at zoom 1) panned to its margin,
        // zooming hard around the opposite edge: raw stability pan
        // would be 1600, so the clamp (max 200 at zoom 6) must win.
        val after = zoomViewportAt(PdfViewport(1f, 100f, 0f), 6f,
            0f, 300f, 400f, 600f, 100f, 600f)
        assertEquals(6f, after.zoom, 0.001f)
        assertEquals(200f, after.panX, 0.001f)
        assertEquals(clampViewport(after, 400f, 600f, 100f, 600f), after)
    }

    // ----- fit helpers -----

    @Test fun fitZoomHelpers() {
        // Height-limited fit: page 300x600 in 400x600 at zoom 1.
        assertEquals(400f / 300f, fitZoomForWidth(400f, 300f), 0.001f)
        assertEquals(1f, fitZoomForHeight(600f, 600f), 0.001f)
        assertEquals(1f, fitZoom(400f, 600f, 300f, 600f), 0.001f)
        assertEquals(0.5f, fitZoom(400f, 600f, 800f, 600f), 0.001f)
        assertEquals(1f, fitZoomForWidth(400f, 0f), 0.001f)
        assertEquals(1f, fitZoom(0f, 0f, 300f, 600f), 0.001f)
    }
}
