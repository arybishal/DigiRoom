package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class AiToolsTest {

    @Test fun registryHas16NewToolsInAiToolsCategory() {
        assertEquals(16, AiToolsRegistry.size)
        assertTrue(AiToolsRegistry.all { it.category == "AI Tools" })
        assertEquals(16, AiToolsRegistry.map { it.id }.distinct().size)
        // No duplicates with existing tools, ids unique across the catalogue.
        val allIds = ToolRegistry.map { it.id }
        assertEquals(allIds.size, allIds.distinct().size)
        assertTrue("AI Tools" in TOOL_CATEGORIES)
        assertFalse("AI Studio" in TOOL_CATEGORIES)
        // Moved AI Studio tools kept their ids, now in AI Tools.
        for (id in listOf("image", "product", "arena", "fashion", "prompts", "bgremover")) {
            assertEquals(id, "AI Tools", toolById(id)?.category)
        }
        // Existing distinct tools stay in their one category.
        assertEquals("YouTube", toolById("thumbnail")?.category)
        assertEquals("Social Media", toolById("video")?.category)
        // Every new tool is searchable/pinnable via the registry + heart mapping.
        for (t in AiToolsRegistry) {
            assertEquals(t.id, toolById(t.id)?.id)
            assertEquals(t.id, favouriteToolIdFor(Sub.AiTool(t.id), Tab.Create))
            assertTrue(t.keywords.isNotBlank())
        }
    }

    @Test fun everyAiToolHasSamplesAndBuildsSectionedPrompt() {
        for (def in AiToolDefs) {
            assertTrue(def.id, def.samples.size >= 3)
            assertTrue(def.id, def.samples.all { it.second.isNotBlank() })
            val opts = def.optionGroups.map { it.second.first() }
            val prompt = def.build("test idea", "extra", opts)
            assertTrue(def.id, prompt.contains("test idea"))
            assertTrue(def.id, prompt.contains("==="))
            // Sections the prompt asks for must parse back out of a reply.
            val markers = Regex("===([A-Z /-]+)===").findAll(prompt)
                .map { it.groupValues[1] }.toList()
            assertTrue(def.id, markers.size >= 3)
            val fakeReply = markers.joinToString("\n") { "===$it===\nbody of $it" }
            assertEquals(def.id, markers, parseSections(fakeReply).map { it.first })
        }
    }

    @Test fun imageToPromptAsksAllVariants() {
        val p = imageToPromptPrompt("copy lighting")
        for (s in listOf("BREAKDOWN", "EXACT PROMPT", "MIDJOURNEY",
            "STABLE DIFFUSION", "FLUX", "DALL-E", "NEGATIVE PROMPT",
            "copy lighting", "Do not identify"))
            assertTrue(s, p.contains(s))
    }

    @Test fun promptBuildersCarryInputsAndOptions() {
        assertTrue(promptWriterPrompt("cafe poster", "Image generation", "Detailed")
            .contains("cafe poster"))
        assertTrue(negativePromptPrompt("portrait", "Stable Diffusion", "extra fingers")
            .contains("extra fingers"))
        assertTrue(scriptWriterPrompt("shop ad", "Ad (30-60s)", "60 seconds")
            .contains("FULL SCRIPT"))
        assertTrue(seriesWriterPrompt("cafe story", "7", "TikTok / Reels")
            .contains("EPISODE 1 SCRIPT"))
        assertTrue(characterSheetPrompt("red panda", "3D Pixar style")
            .contains("CHARACTER LOCK"))
        assertTrue(storyboardPrompt("tea ad", "6", "Cinematic realistic")
            .contains("VIDEO PROMPTS"))
        assertTrue(logoPromptPrompt("Himal Brew", "Minimal flat", "green")
            .contains("misspells"))
        assertTrue(thumbnailPromptPrompt("Daraz 30 days", "Shocked face")
            .contains("max 4 words"))
        assertTrue(productPhotoPromptPrompt("soap", "spa stones", "Natural / eco")
            .contains("HERO SHOT"))
        assertTrue(aiVideoPromptPrompt("drone lake", "Kling", "10 seconds")
            .contains("Kling"))
        assertTrue(voiceoverScriptPrompt("sale", "Energetic sales", "30 seconds")
            .contains("DELIVERY NOTES"))
        assertTrue(promptTranslatorPrompt("mero pasal", "Image generation")
            .contains("mero pasal"))
        assertTrue(systemPromptPrompt("tutor", "simple language")
            .contains("TEST PROMPTS"))
        assertTrue(chatbotPersonaPrompt("clothing shop", "Friendly",
            "Romanized Nepali + English").contains("HANDOFF"))
    }

    @Test fun visionErrorHintIsHonest() {
        val hint = Ai.visionErrorHint("Groq", "llama-3.3-70b",
            "Bad request. API error 400: image input is not supported by this model")
        assertTrue(hint.contains("does not seem to support images"))
        assertTrue(hint.contains("llama-3.3-70b"))
        // Unrelated errors pass through unchanged.
        assertEquals("Rate limit reached",
            Ai.visionErrorHint("OpenAI", "gpt-4o", "Rate limit reached"))
    }
}
