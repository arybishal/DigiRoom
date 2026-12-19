package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class YoutubeThumbnailTest {

    @Test fun promptIncludesLabelsTitleSceneAndStyle() {
        val p = buildYoutubeThumbnailPrompt(
            listOf("host", "product", "guest"),
            "I TRIED IT!", "host shocked in a Kathmandu market, product glowing",
            "MrBeast-style bold")
        assertTrue(p.contains("Reference image 1: the host"))
        assertTrue(p.contains("Reference image 2: the product"))
        assertTrue(p.contains("Reference image 3: the guest"))
        assertTrue(p.contains("\"I TRIED IT!\""))
        assertTrue(p.contains("Kathmandu market"))
        assertTrue(p.contains("MrBeast-style bold"))
        assertTrue(p.contains("1280x720"))
        assertTrue(p.contains("same faces"))
    }

    @Test fun promptWithoutLabelsOrTitle() {
        val p = buildYoutubeThumbnailPrompt(emptyList(), "", "", "Gaming")
        assertTrue(p.contains("One clear focal subject"))
        assertTrue(p.contains("No text on the image"))
        assertTrue(p.contains("Gaming"))
        // Blank labels are dropped, not numbered.
        val p2 = buildYoutubeThumbnailPrompt(listOf("  ", "host"), "Hi", "", "Vlog")
        assertTrue(p2.contains("Reference image 1: the host"))
        assertFalse(p2.contains("Reference image 2"))
    }

    @Test fun allStylesHaveGuides() {
        assertEquals(
            listOf("MrBeast-style bold", "Gaming", "Tutorial", "Vlog", "News", "Finance"),
            YOUTUBE_THUMB_STYLES)
        YOUTUBE_THUMB_STYLES.forEach { style ->
            assertTrue(style, youtubeThumbStyleGuide(style).isNotBlank())
            assertTrue(buildYoutubeThumbnailPrompt(
                listOf("host"), "TITLE", "scene", style).contains(style))
        }
    }

    @Test fun centerCropRectMath() {
        // Exact 1280x720 stays whole.
        assertEquals(ThumbCropRect(0, 0, 1280, 720), centerCropRect(1280, 720))
        // Wider source: crop left/right, full height.
        assertEquals(ThumbCropRect(560, 0, 1280, 720), centerCropRect(2400, 720))
        // Taller (portrait) source: crop top/bottom, full width.
        // 720 wide -> height 720*720/1280 = 405, top = (1280-405)/2 = 437.
        assertEquals(ThumbCropRect(0, 437, 720, 405), centerCropRect(720, 1280))
        // Square source: 1000x562 (1000*720/1280 = 562), top = 219.
        assertEquals(ThumbCropRect(0, 219, 1000, 562), centerCropRect(1000, 1000))
        // Small source still yields a valid in-bounds 16:9-ish rect.
        val small = centerCropRect(320, 240)
        assertEquals(320, small.width)
        assertEquals(180, small.height)
        assertTrue(small.top >= 0 && small.top + small.height <= 240)
        // Every rect is centred and within bounds.
        listOf(1920 to 1080, 800 to 1200, 4000 to 1000, 100 to 4000).forEach { (w, h) ->
            val r = centerCropRect(w, h)
            assertTrue(r.left >= 0 && r.top >= 0)
            assertTrue(r.left + r.width <= w && r.top + r.height <= h)
            assertTrue(kotlin.math.abs(r.width * 9 - r.height * 16) <= 16)
        }
    }

    @Test fun exactSizeConstants() {
        assertEquals(1280, YT_THUMB_WIDTH)
        assertEquals(720, YT_THUMB_HEIGHT)
        assertTrue(isYoutubeThumbnailSize(1280, 720))
        assertFalse(isYoutubeThumbnailSize(1920, 1080))
        assertFalse(isYoutubeThumbnailSize(1280, 721))
        assertEquals("youtube-thumbnail-123.png", ytThumbFileName(123))
    }

    @Test fun elementReorder() {
        val list = listOf("host", "product", "guest")
        assertEquals(listOf("product", "host", "guest"), moveThumbItem(list, 0, 1))
        assertEquals(listOf("host", "guest", "product"), moveThumbItem(list, 1, 2))
        assertEquals(list, moveThumbItem(list, 0, -1))
        assertEquals(list, moveThumbItem(list, 2, 3))
        assertEquals(list, moveThumbItem(list, 1, 1))
    }

    @Test fun registryRenamedNoDuplicate() {
        val tool = toolById("thumbnail")
        assertNotNull(tool)
        assertEquals("AI YouTube Thumbnail Generator", tool!!.title)
        assertEquals("YouTube", tool.category)
        assertEquals(1, ToolRegistry.count { it.id == "thumbnail" })
        assertEquals(1, ToolRegistry.count {
            it.title == "AI YouTube Thumbnail Generator" })
    }
}
