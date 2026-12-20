package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class ChatGuideTest {
    @Test fun categoryChipListsTools() {
        val r = localGuideReply("PDF Tools")!!
        assertTrue(r.toolIds.contains("pdf-editor"))
        assertEquals(toolsInCategory("PDF Tools").size, r.toolIds.size)
    }
    @Test fun cvChipMapsToJob() {
        val r = localGuideReply("CV & Job")!!
        assertTrue(r.toolIds.contains("cv"))
    }
    @Test fun findToolSearch() {
        val r = localGuideReply("which tool for background remove")!!
        assertTrue(r.toolIds.contains("bgremover"))
    }
    @Test fun howToGoesToAi() {
        assertNull(localGuideReply("How do I connect Instagram?"))
    }
    @Test fun markersParsedAndStripped() {
        val r = parseToolMarkers("Use [[tool:caption]] and [[tool:nope]] now")
        assertEquals(listOf("caption"), r.toolIds)
        assertFalse(r.text.contains("[["))
    }
    @Test fun promptKnowsAllTools() {
        val p = guideSystemPrompt("Tab: Create")
        assertTrue(p.contains("${ToolRegistry.size} tools"))
        assertTrue(p.contains("[[tool:pdf-editor]]"))
        assertTrue(p.contains("Tab: Create"))
    }
}
