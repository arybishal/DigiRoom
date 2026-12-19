package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class PdfToolsTest {
    @Test fun parseRangesBlankIsAll() {
        assertEquals(listOf(0, 1, 2, 3), parsePageRanges("", 4))
        assertEquals(listOf(0, 1, 2, 3), parsePageRanges("  ", 4))
    }

    @Test fun parseRangesMixed() {
        assertEquals(listOf(0, 1, 2, 4, 7, 8, 9), parsePageRanges("1-3, 5, 8-", 10))
        assertEquals(listOf(1, 2), parsePageRanges("3,2,2", 5)) // sorted + deduped
        assertEquals(listOf(4), parsePageRanges("5", 5))
    }

    @Test fun parseRangesRejectsBadInput() {
        assertThrows(IllegalArgumentException::class.java) { parsePageRanges("0", 5) }
        assertThrows(IllegalArgumentException::class.java) { parsePageRanges("6", 5) }
        assertThrows(IllegalArgumentException::class.java) { parsePageRanges("3-1", 5) }
        assertThrows(IllegalArgumentException::class.java) { parsePageRanges("a-b", 5) }
        assertThrows(IllegalArgumentException::class.java) { parsePageRanges("1", 0) }
    }

    @Test fun parseGroupsKeepsGroupsSeparate() {
        assertEquals(listOf(listOf(0, 1, 2), listOf(3, 4), listOf(6, 7)),
            parsePageGroups("1-3, 4-5, 7-", 8))
        assertThrows(IllegalArgumentException::class.java) { parsePageGroups("", 8) }
        assertThrows(IllegalArgumentException::class.java) { parsePageGroups("1-9", 8) }
    }

    @Test fun moveOrderWorks() {
        assertEquals(listOf(1, 0, 2), movePageOrder(listOf(0, 1, 2), 0, 1))
        assertEquals(listOf(2, 0, 1), movePageOrder(listOf(0, 1, 2), 2, 0))
        assertEquals(listOf(0, 1, 2), movePageOrder(listOf(0, 1, 2), 0, 5))
        assertEquals(listOf(0, 1, 2), movePageOrder(listOf(0, 1, 2), 1, 1))
    }

    @Test fun outputNamesAndSizes() {
        assertEquals("report-merged.pdf", pdfOutputName("report.pdf", "merged"))
        assertEquals("my_file-page-2.png", pdfOutputName("my file.pdf", "page-2", "png"))
        assertEquals("document", pdfBaseName(""))
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.5 KB", formatBytes(1536))
        assertEquals("2.0 MB", formatBytes(2L * 1024 * 1024))
    }

    @Test fun registryHasPdfToolsCategory() {
        assertTrue("PDF Tools" in TOOL_CATEGORIES)
        val pdf = ToolRegistry.filter { it.category == "PDF Tools" }
        assertEquals(19, pdf.size) // +4 PDF extras (#17)
        assertEquals(pdf.size, pdf.map { it.id }.toSet().size)
        assertEquals(PDF_TOOLS.map { it.id }.toSet(),
            pdf.map { (it.sub as Sub.PdfTool).toolId }.toSet())
        // Whole registry stays duplicate-free (search/pin/favourite safety).
        assertEquals(ToolRegistry.size, ToolRegistry.map { it.id }.toSet().size)
    }
}
