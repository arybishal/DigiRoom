package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class BgEditorTest {
    @Test fun boxBlurSpreadsAlphaAndKeepsRange() {
        val src = FloatArray(25) { if (it == 12) 1f else 0f } // 5x5 center dot
        val blurred = boxBlurAlpha(src, 5, 5, 1)
        assertTrue(blurred[12] < 1f)          // peak softened
        assertTrue(blurred[11] > 0f)          // spread to neighbours
        assertTrue(blurred.all { it in 0f..1f })
        assertArrayEquals(src, boxBlurAlpha(src, 5, 5, 0), 0.0001f)
    }

    @Test fun aiBackgroundPromptUsesSceneAndGuards() {
        val studio = aiBackgroundPrompt("Studio", AI_BG_SCENES["Studio"].orEmpty())
        assertTrue(studio.contains("photo studio"))
        assertTrue(studio.contains("no people"))
        assertTrue(studio.contains("no text"))
        val custom = aiBackgroundPrompt("Custom", "A beach at sunset")
        assertTrue(custom.startsWith("A beach at sunset"))
        // Blank edited prompt falls back to the scene preset.
        assertTrue(aiBackgroundPrompt("Cafe", "  ").contains("cafe"))
    }

    @Test fun presetsAndScenesComplete() {
        assertEquals("E-commerce White", BG_SOLID_PRESETS.first().label)
        assertEquals(0xFFFFFFFF.toInt(), BG_SOLID_PRESETS.first().argb)
        assertTrue(BG_GRADIENT_PRESETS.size >= 4)
        assertEquals(
            listOf("Studio", "Office", "Outdoor", "Cafe", "Luxury", "Nature", "Custom"),
            AI_BG_SCENES.keys.toList())
        assertEquals(1f, ExportAspect.Square.ratio!!, 0.001f)
        assertNull(ExportAspect.Original.ratio)
    }

    @Test fun shadowDefaultsAreEcommerceFriendly() {
        val s = ShadowSettings(enabled = true)
        assertEquals(ShadowStyle.Contact, s.style)
        assertTrue(s.intensity in 0.1f..0.6f)
        assertTrue(s.softness in 0f..1f)
    }
}
