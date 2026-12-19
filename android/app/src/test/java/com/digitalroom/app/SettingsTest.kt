package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreRoundTripTest {
    @Test fun apiKeysAndSelectedModelsSurviveEncodeDecode() {
        val d = AppData(
            apiKeys = mapOf("Google Gemini" to "gem-key-123", "OpenAI" to "sk-test-456"),
            selectedModels = mapOf("Google Gemini" to "gemini-2.5-flash", "OpenAI" to "gpt-5")
        )
        val back = Store.decode(Store.encode(d))
        assertEquals("gem-key-123", back.apiKeys["Google Gemini"])
        assertEquals("sk-test-456", back.apiKeys["OpenAI"])
        assertEquals("gemini-2.5-flash", back.selectedModels["Google Gemini"])
        assertEquals("gpt-5", back.selectedModels["OpenAI"])
        assertEquals(d.brands.size, back.brands.size)
        assertEquals(d.publishingMode, back.publishingMode)
    }

    @Test fun savingModelAfterKeyKeepsBoth() {
        // Regression: save key, then select model — neither may lose the other.
        var d = AppData()
        d = d.copy(apiKeys = d.apiKeys + ("Google Gemini" to "gem-key-123"))
        d = d.copy(selectedModels = d.selectedModels + ("Google Gemini" to "gemini-2.5-pro"))
        val back = Store.decode(Store.encode(d))
        assertEquals("gem-key-123", back.apiKeys["Google Gemini"])
        assertEquals("gemini-2.5-pro", back.selectedModels["Google Gemini"])
    }
}

class ModelCurationTest {
    @Test fun geminiLatestFifteenNewestFirstStableBeforePreview() {
        val names = listOf(
            "gemini-1.5-flash", "gemini-2.0-flash", "gemini-2.5-flash",
            "gemini-2.5-pro", "gemini-2.5-flash-lite", "gemini-3-pro-preview",
            "gemini-3-flash-preview", "gemini-2.0-flash-lite", "gemini-1.5-pro",
            "gemini-2.5-flash-preview-09-2025",
            "gemini-2.0-pro", "gemini-2.5-flash-image", "gemini-3-pro",
            "gemini-2.0-flash-exp", "gemini-1.0-pro", "gemini-2.5-pro-preview"
        )
        val out = Ai.curateGeminiModels(names)
        assertEquals(15, out.size)
        assertTrue(out.first().startsWith("gemini-3"))
        assertTrue(out.indexOf("gemini-2.5-pro") < out.indexOf("gemini-2.5-flash"))
        assertTrue(out.indexOf("gemini-2.5-flash") < out.indexOf("gemini-2.5-flash-preview-09-2025"))
        assertTrue("gemini-1.0-pro" !in out)
    }

    @Test fun openAiLatestFifteenVersionDescending() {
        val ids = listOf(
            "gpt-4", "gpt-4o", "gpt-4o-mini", "gpt-4.1", "gpt-4.1-mini",
            "gpt-5", "gpt-5-mini", "gpt-5-nano", "o3", "o4-mini",
            "gpt-4-0613", "gpt-3.5-turbo", "gpt-5-chat-latest", "gpt-4.1-nano",
            "o1", "o1-mini", "gpt-4-turbo"
        )
        val out = Ai.curateOpenAiModels(ids)
        assertEquals(15, out.size)
        assertEquals("gpt-5", out.first())
        assertTrue(out.indexOf("gpt-4.1") < out.indexOf("gpt-4o"))
        assertTrue(out.indexOf("gpt-4o") < out.indexOf("gpt-4") || "gpt-4" !in out)
        assertTrue("gpt-3.5-turbo" !in out || out.size == 15)
    }

    @Test fun draftSocialAndCaptionRoundTrip() {
        val data = AppData(
            drafts = listOf(Draft("d1", "T", "B", "b1", 1L, "expert",
                websiteId = "w1", featuredImagePath = "/files/f.png",
                mediaPaths = listOf("/files/m1.png", "/files/m2.jpg"))),
            posts = listOf(Post("p1", "cap", listOf("Instagram"), "b1", 2L, "Scheduled",
                accountIds = listOf("a1"), mediaUris = listOf("content://media/1"))),
            socialAccounts = listOf(SocialAccount("a1", "Instagram", "@brand", "b1", 3L)),
            savedCaptions = listOf(SavedCaption("c1", "Hello caption", "Instagram", "Fun", "b1", 4L))
        )
        val back = Store.decode(JSONObject(Store.encode(data).toString()))
        assertEquals("w1", back.drafts[0].websiteId)
        assertEquals("/files/f.png", back.drafts[0].featuredImagePath)
        assertEquals(listOf("/files/m1.png", "/files/m2.jpg"), back.drafts[0].mediaPaths)
        assertEquals(listOf("a1"), back.posts[0].accountIds)
        assertEquals(listOf("content://media/1"), back.posts[0].mediaUris)
        assertEquals("@brand", back.socialAccounts[0].handle)
        assertEquals("Hello caption", back.savedCaptions[0].text)
    }

    @Test fun oldJsonWithoutNewFieldsDecodes() {
        val back = Store.decode(JSONObject("""{"drafts":[{"id":"d1","title":"T","body":"B","brandId":"b","updated":1}],
            "posts":[{"id":"p1","caption":"c","platforms":["X"],"brandId":"b","epochMillis":2,"status":"Scheduled"}]}"""))
        assertEquals("", back.drafts[0].websiteId)
        assertTrue(back.drafts[0].mediaPaths.isEmpty())
        assertTrue(back.posts[0].accountIds.isEmpty())
        assertTrue(back.socialAccounts.isEmpty())
        assertTrue(back.savedCaptions.isEmpty())
    }

    @Test fun markdownImageRendersAsImg() {
        val html = markdownToHtml("Intro\n\n![alt text](https://example.com/a.png)\n\n## Head")
        assertTrue(html.contains("<img src=\"https://example.com/a.png\" alt=\"alt text\" />"))
        assertTrue(html.contains("<h2>Head</h2>"))
    }

    @Test fun captionParsing() {
        val caps = parseCaptionVariations("1. First caption\n2. Second one\nstill second\n3. Third")
        assertEquals(3, caps.size)
        assertEquals("First caption", caps[0])
        assertTrue(caps[1].contains("still second"))
    }
}
