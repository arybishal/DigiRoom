package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class PdfEditorTest {

    private fun op(id: String, page: Int = 0,
                   kind: PdfEditKind = PdfEditKind.COVER) =
        PdfEditOp(id, page, kind, PdfRectF(10f, 10f, 50f, 12f))

    // ----- Coordinate transforms -----
    @Test fun viewPdfRoundTrip() {
        val p = viewToPdf(175f, 250f, 350f, 500f, 595f, 842f)
        assertEquals(297.5f, p.x, 0.01f)
        assertEquals(421f, p.y, 0.01f)
        val back = pdfToView(p, 350f, 500f, 595f, 842f)
        assertEquals(175f, back.x, 0.01f)
        assertEquals(250f, back.y, 0.01f)
    }

    @Test fun viewToPdfClampsOntoPage() {
        val p = viewToPdf(-50f, 9999f, 350f, 500f, 595f, 842f)
        assertEquals(0f, p.x, 0.01f)
        assertEquals(842f, p.y, 0.01f)
        assertEquals(PdfPoint(0f, 0f), viewToPdf(10f, 10f, 0f, 0f, 595f, 842f))
    }

    @Test fun topLeftToPdfUserSpace() {
        // A4 crop box at origin: top-left (0,0) is PDF (0, 842).
        assertEquals(PdfPoint(0f, 842f), topLeftToPdf(PdfPoint(0f, 0f), 0f, 842f))
        assertEquals(PdfPoint(100f, 742f),
            topLeftToPdf(PdfPoint(100f, 100f), 0f, 842f))
        // Offset crop box shifts both axes.
        assertEquals(PdfPoint(120f, 772f),
            topLeftToPdf(PdfPoint(100f, 100f), 20f, 872f))
    }

    @Test fun rectToPdfFlipsYToBottomEdge() {
        val r = rectToPdf(PdfRectF(50f, 100f, 200f, 20f), 0f, 842f)
        assertEquals(PdfRectF(50f, 722f, 200f, 20f), r)
        // Dragged up-left rects normalize first.
        val r2 = rectToPdf(PdfRectF(250f, 120f, -200f, -20f), 0f, 842f)
        assertEquals(r, r2)
    }

    @Test fun dragRectAndClamp() {
        assertEquals(PdfRectF(10f, 20f, 90f, 60f),
            rectFromDrag(PdfPoint(100f, 80f), PdfPoint(10f, 20f)))
        val clamped = clampRectToPage(PdfRectF(580f, 830f, 100f, 100f), 595f, 842f)
        assertEquals(580f, clamped.x, 0.01f)
        assertEquals(15f, clamped.w, 0.01f)
        assertEquals(12f, clamped.h, 0.01f)
    }

    // ----- Edit history / undo stack -----
    @Test fun undoRedoStack() {
        var h = PdfEditHistory()
        assertFalse(h.canUndo); assertFalse(h.canRedo)
        h = h.add(op("a")).add(op("b", page = 1))
        assertEquals(listOf("a", "b"), h.ops.map { it.id })
        assertEquals(1, h.opsOnPage(1).size)
        h = h.undo()
        assertEquals(listOf("a"), h.ops.map { it.id })
        assertTrue(h.canRedo)
        h = h.redo()
        assertEquals(listOf("a", "b"), h.ops.map { it.id })
        // A fresh edit after undo clears the redo stack.
        h = h.undo().add(op("c"))
        assertEquals(listOf("a", "c"), h.ops.map { it.id })
        assertFalse(h.canRedo)
        // Undo all the way, then extra undo is a no-op.
        h = h.undo().undo().undo()
        assertTrue(h.ops.isEmpty())
        assertFalse(h.canUndo)
    }

    @Test fun replaceSameOpsIsNoOp() {
        val h = PdfEditHistory().add(op("a"))
        assertSame(h, h.replace(h.ops))
        val cleared = h.replace(emptyList())
        assertTrue(cleared.ops.isEmpty())
        assertEquals(listOf("a"), cleared.undo().ops.map { it.id })
    }

    // ----- Text line grouping -----
    private fun chars(text: String, x0: Float, baseline: Float,
                      size: Float = 12f, page: Int = 0,
                      color: Int = 0xFF111111.toInt(),
                      bold: Boolean = false): List<PdfChar> {
        var x = x0
        return text.map { c ->
            val w = if (c == ' ') size * 0.3f else size * 0.55f
            PdfChar(page, x, baseline, w, size * 0.7f, size, c.toString(),
                color, bold).also { x += w }
        }
    }

    @Test fun groupsGlyphsIntoLinesWithSpaces() {
        val lines = groupTextLines(
            chars("Hello", 50f, 100f) + chars("world", 95f, 100f) +
                chars("Second line", 50f, 130f))
        assertEquals(2, lines.size)
        assertEquals("Hello world", lines[0].text)
        assertEquals("Second line", lines[1].text)
        assertEquals(50f, lines[0].rect.x, 0.01f)
        assertEquals(100f, lines[0].baselineY, 0.01f)
        assertEquals(12f, lines[0].fontSize, 0.01f)
        // Rect top sits above the baseline, height covers the line.
        assertTrue(lines[0].rect.y < 100f)
        assertTrue(lines[0].rect.bottom > 100f)
    }

    @Test fun splitsColumnsAndKeepsPagesApart() {
        val lines = groupTextLines(
            chars("Left column", 50f, 100f) + chars("Right", 400f, 100f) +
                chars("Page two", 50f, 100f, page = 1))
        assertEquals(3, lines.size)
        assertEquals("Left column", lines[0].text)
        assertEquals("Right", lines[1].text)
        assertEquals(1, lines[2].page)
    }

    @Test fun lineKeepsDominantColorAndBold() {
        val red = 0xFFD92D20.toInt()
        val lines = groupTextLines(chars("Title", 50f, 80f, size = 20f,
            color = red, bold = true))
        assertEquals(1, lines.size)
        assertEquals(red, lines[0].colorArgb)
        assertTrue(lines[0].bold)
        assertEquals(20f, lines[0].fontSize, 0.01f)
    }

    @Test fun emptyAndBlankGlyphsYieldNoLines() {
        assertTrue(groupTextLines(emptyList()).isEmpty())
        assertTrue(groupTextLines(chars("   ", 50f, 100f)).isEmpty())
    }

    @Test fun findLineAtTap() {
        val lines = groupTextLines(
            chars("First", 50f, 100f) + chars("Second", 50f, 130f))
        assertEquals("First", findLineAt(lines, PdfPoint(60f, 96f))?.text)
        assertEquals("Second", findLineAt(lines, PdfPoint(60f, 126f))?.text)
        // Far away: nothing.
        assertNull(findLineAt(lines, PdfPoint(500f, 500f)))
        // Just below a line still finds the nearest one.
        assertEquals("First", findLineAt(lines, PdfPoint(60f, 108f))?.text)
    }

    // ----- Text helpers -----
    @Test fun sanitizeAndUnsupported() {
        assertEquals("Hello world", sanitizePdfText("Hello\nworld"))
        assertEquals("Café", sanitizePdfText("Café"))
        assertEquals("Price ?", sanitizePdfText("Price €"))
        assertTrue(pdfTextUnsupported("नमस्ते"))
        assertFalse(pdfTextUnsupported("Café — ok".replace("—", "-")))
    }

    @Test fun fitFontSizeShrinksLongReplacements() {
        assertEquals(12f, fitFontSize("Short", 12f, 200f), 0.01f)
        val shrunk = fitFontSize("A much longer replacement line", 12f, 100f)
        assertTrue(shrunk < 12f)
        assertTrue(shrunk >= 12f * 0.6f)
        assertEquals(12f, fitFontSize("", 12f, 100f), 0.01f)
    }

    @Test fun fontNameApproximation() {
        assertEquals("Helvetica", pdfFontName(bold = false, serif = false))
        assertEquals("Helvetica-Bold", pdfFontName(bold = true, serif = false))
        assertEquals("Times-Roman", pdfFontName(bold = false, serif = true))
        assertEquals("Times-Bold", pdfFontName(bold = true, serif = true))
    }

    @Test fun fitImageRectKeepsAspectAndStaysOnPage() {
        val r = fitImageRect(PdfPoint(297f, 421f), 640, 220, 595f, 842f)
        assertEquals(640f / 220f, r.w / r.h, 0.01f)
        assertTrue(r.x >= 0f && r.right <= 595f)
        assertTrue(r.y >= 0f && r.bottom <= 842f)
        // Tall image is height-capped.
        val tall = fitImageRect(PdfPoint(297f, 421f), 200, 1600, 595f, 842f)
        assertTrue(tall.h <= 842f * 0.4f + 0.01f)
        // Placing near a corner clamps inside the page.
        val corner = fitImageRect(PdfPoint(5f, 5f), 640, 220, 595f, 842f)
        assertTrue(corner.x >= 0f && corner.y >= 0f)
    }

    @Test fun argbComponents() {
        val c = 0xFF175CD3.toInt()
        assertEquals(0x17, argbRed(c))
        assertEquals(0x5C, argbGreen(c))
        assertEquals(0xD3, argbBlue(c))
    }

    @Test fun findOpAtPicksTopmostAndSkipsHidden() {
        val a = op("a").copy(rect = PdfRectF(0f, 0f, 100f, 40f))
        val b = op("b").copy(rect = PdfRectF(10f, 5f, 100f, 40f))
        val hidden = op("c").copy(rect = PdfRectF(10f, 5f, 100f, 40f))
            .copy(hidden = true)
        assertEquals("b", findOpAt(listOf(a, b, hidden), PdfPoint(20f, 20f))?.id)
        assertEquals(null, findOpAt(listOf(a), PdfPoint(400f, 400f)))
    }

    @Test fun transformOpMovesScalesAndRotates() {
        val base = op("t").copy(rect = PdfRectF(100f, 100f, 80f, 20f))
            .copy(fontSize = 14f, baselineY = 114f)
        val moved = transformOp(base, dx = 10f, dy = -5f)
        assertEquals(110f, moved.rect.x, 0.01f)
        assertEquals(109f, moved.baselineY, 0.01f)
        val scaled = transformOp(base, scale = 2f, rotation = 45f)
        assertEquals(160f, scaled.rect.w, 0.01f)
        assertEquals(28f, scaled.fontSize, 0.01f)
        assertEquals(45f, scaled.rotation, 0.01f)
        // Centre stays put when scaling.
        assertEquals(140f, scaled.rect.x + scaled.rect.w / 2f, 0.01f)
    }

    @Test fun editorToolStaysRegisteredOnce() {
        val pdf = ToolRegistry.filter { it.category == "PDF Tools" }
        val editor = pdf.filter { it.id == "pdf-editor" }
        assertEquals(1, editor.size)
        assertEquals("editor", (editor[0].sub as Sub.PdfTool).toolId)
        assertEquals("PDF Editor", pdfToolInfo("editor").title)
    }
}
