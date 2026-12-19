package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class AiPowerTest {

    @Test fun costMathAndPrices() {
        val e = UsageEntry("1", "Google Gemini", "gemini-x", 1_000_000, 500_000, 2, "AI", 0)
        // 1M in @0.30 + 0.5M out @2.50 + 2 images @0.04
        assertEquals(0.30 + 1.25 + 0.08, estimateCost(e, 0.30 to 2.50), 0.0001)
        assertEquals(0.59 to 0.79, priceFor(AppData(), "Groq", "llama"))
        val custom = AppData(aiPrices = mapOf("Groq|llama" to "1.5,2.5"))
        assertEquals(1.5 to 2.5, priceFor(custom, "Groq", "llama"))
        assertNull(parsePrice("abc"))
        assertNull(parsePrice("-1,2"))
        assertEquals("$0.00", formatUsd(0.0))
        assertEquals("<$0.01", formatUsd(0.001))
        assertEquals("$1.25", formatUsd(1.254))
    }

    @Test fun usageParsing() {
        val gemini = """{"usageMetadata":{"promptTokenCount":120,"candidatesTokenCount":45}}"""
        assertEquals(120L to 45L, Ai.parseUsage("Google Gemini", gemini))
        val compat = """{"usage":{"prompt_tokens":10,"completion_tokens":7}}"""
        assertEquals(10L to 7L, Ai.parseUsage("Groq", compat))
        assertEquals(10L to 7L, Ai.parseUsage("OpenRouter", compat))
        assertNull(Ai.parseUsage("OpenAI", """{"choices":[]}"""))
        assertNull(Ai.parseUsage("OpenAI", "not json"))
    }

    @Test fun imageAspectSizesAndPrompts() {
        assertEquals("1536x1024", Ai.openAiImageSize("16:9"))
        assertEquals("1024x1536", Ai.openAiImageSize("9:16"))
        assertEquals("1024x1024", Ai.openAiImageSize("1:1"))
        assertTrue(styledImagePrompt("a cat", "Poster", "3:2").contains("Poster"))
        assertTrue(thumbnailPrompt("AI tools", "STOP DOING THIS", "Neon")
            .contains("STOP DOING THIS"))
        assertTrue(voiceContentPrompt("hello note", "Blog draft").contains("hello note"))
    }

    @Test fun nextRunLogic() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 8, 0, 0); set(Calendar.MILLISECOND, 0)
        }
        val morning = cal.timeInMillis
        // 9 AM today is still ahead
        assertEquals(morning + 3600_000, nextRunMillis(morning, 9, "Daily"))
        // 7 AM today already passed -> tomorrow
        assertEquals(morning + 23 * 3600_000L, nextRunMillis(morning, 7, "Daily"))
        // Weekly passed -> +7 days from today's slot
        assertEquals(morning - 3600_000 + 7 * 24 * 3600_000L,
            nextRunMillis(morning, 7, "Weekly"))
    }

    @Test fun storeRoundTripAndOldJson() {
        val d = AppData(
            usageLog = listOf(UsageEntry("u1", "Groq", "llama-3", 100, 50, 0, "Arena", 123)),
            aiPrices = mapOf("Groq|llama-3" to "0.5,0.8"),
            recipes = listOf(Recipe("r1", "Morning", "Caption ideas", "shoes",
                "Daily", 9, true, 0, 456))
        )
        val back = Store.decode(Store.encode(d))
        assertEquals(1, back.usageLog.size)
        assertEquals(100L, back.usageLog[0].inputTokens)
        assertEquals("0.5,0.8", back.aiPrices["Groq|llama-3"])
        assertEquals("Morning", back.recipes[0].name)
        // Backup includes new data
        val restored = Store.backupDecode(Store.backupEncode(d, "0.8.0", 1))
        assertEquals(1, restored?.recipes?.size)
        assertEquals(1, restored?.usageLog?.size)
        // Old JSON without v0.8 fields decodes with defaults
        val old = Store.decode(JSONObject("""{"brands":[],"apiKeys":{}}"""))
        assertTrue(old.usageLog.isEmpty())
        assertTrue(old.recipes.isEmpty())
        assertTrue(old.aiPrices.isEmpty())
    }

    @Test fun usageLogCapped() {
        var list = emptyList<UsageEntry>()
        repeat(510) { list = addUsage(list, UsageEntry("$it", "Groq", "m", 1, 1)) }
        assertEquals(500, list.size)
        assertEquals("509", list.first().id)
    }

    @Test fun registryHasNewToolsNoDupIds() {
        val ids = ToolRegistry.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertTrue(ids.containsAll(listOf("arena", "voice", "thumbnail", "product", "image")))
    }
}

class ProviderRequestTest {
    @org.junit.Test fun openRouterHeadersAndKeyValidation() {
        val h = Ai.compatHeaders("OpenRouter", " sk-or-v1-x ")
        org.junit.Assert.assertEquals("Bearer sk-or-v1-x", h["Authorization"])
        org.junit.Assert.assertEquals("DigiRoom", h["X-Title"])
        org.junit.Assert.assertTrue(h.containsKey("HTTP-Referer"))
        // /models is public on OpenRouter: key must be validated via /auth/key
        org.junit.Assert.assertEquals("https://openrouter.ai/api/v1/auth/key",
            Ai.keyValidationUrl("OpenRouter"))
        // Groq/OpenCode/TokenRouter /models requires auth: listing validates key
        org.junit.Assert.assertNull(Ai.keyValidationUrl("Groq"))
        org.junit.Assert.assertNull(Ai.keyValidationUrl("OpenCode"))
        org.junit.Assert.assertNull(Ai.keyValidationUrl("TokenRouter"))
    }

    @org.junit.Test fun tokenRouterBaseUrlOverride() {
        org.junit.Assert.assertEquals("https://api.tokenrouter.com/v1", Ai.baseUrl("TokenRouter"))
        Ai.baseUrlOverrides = mapOf("TokenRouter" to "https://api.tokenrouter.io/v1/")
        try {
            org.junit.Assert.assertEquals("https://api.tokenrouter.io/v1", Ai.baseUrl("TokenRouter"))
        } finally { Ai.baseUrlOverrides = emptyMap() }
        org.junit.Assert.assertTrue(Ai.TEXT_PROVIDERS.contains("TokenRouter"))
        val h = Ai.compatHeaders("TokenRouter", "tr_x")
        org.junit.Assert.assertEquals("Bearer tr_x", h["Authorization"])
    }
}
