package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class BgModelsTest {
    @Test fun modelMetadataComplete() {
        assertEquals(3, BG_MODELS.size)
        assertEquals(listOf("modnet", "ormbg", "ben2"), BG_MODELS.map { it.id })
        BG_MODELS.forEach {
            assertTrue(it.url.startsWith("https://huggingface.co/"))
            assertTrue(it.url.endsWith(".onnx"))
            assertTrue(it.sizeBytes > 1_000_000)
            assertEquals(3, it.mean.size); assertEquals(3, it.std.size)
        }
        assertEquals(512, bgModelById("modnet")!!.inputSize)
        assertEquals(1024, bgModelById("ormbg")!!.inputSize)
        assertEquals(1024, bgModelById("ben2")!!.inputSize)
        assertNull(bgModelById("quick")) // Quick built-in option removed
        assertEquals("modnet", BG_DEFAULT_MODEL_ID)
    }

    @Test fun normalizeMaskSigmoidAndRange() {
        val logits = normalizeMask(floatArrayOf(-10f, 0f, 10f), false)
        assertTrue(logits[0] < 0.01f); assertEquals(0.5f, logits[1], 0.001f)
        assertTrue(logits[2] > 0.99f)
        val ranged = normalizeMask(floatArrayOf(0.2f, 0.6f), true)
        assertEquals(0f, ranged[0], 0.001f); assertEquals(1f, ranged[1], 0.001f)
        val plain = normalizeMask(floatArrayOf(0.2f, 0.6f), false)
        assertEquals(0.2f, plain[0], 0.001f); assertEquals(0.6f, plain[1], 0.001f)
    }

    @Test fun applyMaskAlphaAndRgbPreserved() {
        val pixels = intArrayOf(0xFF112233.toInt(), 0xFF445566.toInt(),
            0xFF778899.toInt(), 0xFFAABBCC.toInt())
        val out = applyMaskToPixels(pixels, 2, 2, floatArrayOf(1f, 0f, 0.5f, 1f), 2, 2)
        assertEquals(255, out[0] ushr 24)
        assertEquals(0, out[1] ushr 24)
        assertEquals(127, out[2] ushr 24)
        assertEquals(0x112233, out[0] and 0xFFFFFF)
        assertEquals(0xAABBCC, out[3] and 0xFFFFFF)
    }

    @Test fun formatMbWorks() {
        assertEquals("0 MB", formatMb(0))
        assertEquals("6.3 MB", formatMb(6_632_188))
        assertEquals("42.3 MB", formatMb(44_315_205))
    }
}
