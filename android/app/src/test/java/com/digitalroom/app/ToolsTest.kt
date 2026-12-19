package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ToolsTest {
    @Test fun newFieldsRoundTrip() {
        val d = AppData(
            brands = listOf(Brand("b1", "My Brand", "", "#0A0A0A",
                voiceSamples = listOf("post one", "post two"),
                voiceSummary = "Friendly, short lines", audience = "young moms",
                toneWords = "bold, simple")),
            savedCaptions = listOf(SavedCaption("c1", "hello", "Instagram", "Fun", "b1", 1,
                category = "Offer", favorite = true, useCount = 3)),
            savedSnippets = listOf(Snippet("s1", "hook", "Hooks", "Stop scrolling!", "b1", 2, true)),
            hashtagSets = listOf(HashtagSet("h1", "Shoes", listOf("#shoes", "#nepal"), "b1", 3)),
            prompts = listOf(PromptItem("p1", "Mine", "Social", "Write [x]", true, 4)),
            pinnedTools = listOf("hooks", "caption")
        )
        val back = Store.decode(Store.encode(d))
        assertEquals(d.brands, back.brands)
        assertEquals(d.savedCaptions, back.savedCaptions)
        assertEquals(d.savedSnippets, back.savedSnippets)
        assertEquals(d.hashtagSets, back.hashtagSets)
        assertEquals(d.prompts, back.prompts)
        assertEquals(d.pinnedTools, back.pinnedTools)
    }

    @Test fun oldJsonDecodesWithDefaults() {
        val old = JSONObject("""{"brands":[{"id":"b1","name":"Old","website":"","colorHex":"#000000"}],
            "savedCaptions":[{"id":"c1","text":"hi","platform":"Instagram","tone":"Fun",
            "brandId":"b1","createdAt":5}]}""")
        val d = Store.decode(old)
        assertEquals("", d.brands[0].voiceSummary)
        assertEquals(emptyList<String>(), d.brands[0].voiceSamples)
        assertEquals("", d.savedCaptions[0].category)
        assertFalse(d.savedCaptions[0].favorite)
        assertEquals(0, d.savedCaptions[0].useCount)
        assertTrue(d.savedSnippets.isEmpty() && d.hashtagSets.isEmpty() &&
            d.prompts.isEmpty())
        // No pinnedTools field in old JSON = starter favourites (as before).
        assertEquals(DEFAULT_PINNED, d.pinnedTools)
    }

    @Test fun explicitEmptyFavouritesStayEmpty() {
        // User removed every favourite: present-but-empty list is kept,
        // Home shows the empty hint instead of resurrecting defaults.
        val d = Store.decode(JSONObject("""{"pinnedTools":[]}"""))
        assertTrue(d.pinnedTools.isEmpty())
        val back = Store.decode(Store.encode(AppData(pinnedTools = emptyList())))
        assertTrue(back.pinnedTools.isEmpty())
        // Fresh installs / reset start from the starter set.
        assertEquals(DEFAULT_PINNED, AppData().pinnedTools)
    }

    @Test fun toggleFavouriteAddRemoveUnlimited() {
        val (added, r1) = toggleFavouriteTool(listOf("hooks"), "caption")
        assertEquals(listOf("hooks", "caption"), added)
        assertEquals(FavouriteToggle.Added, r1)
        val (removed, r2) = toggleFavouriteTool(added, "hooks")
        assertEquals(listOf("caption"), removed)
        assertEquals(FavouriteToggle.Removed, r2)
        // Unlimited (v0.9.2): far beyond the old max of 8 still adds.
        val many = (1..50).map { "t$it" }
        val (grown, r3) = toggleFavouriteTool(many, "extra")
        assertEquals(many + "extra", grown)
        assertEquals(FavouriteToggle.Added, r3)
        // Duplicates are cleaned up on remove.
        val (afterRemove, r4) = toggleFavouriteTool(many + many.first(), many.first())
        assertEquals(FavouriteToggle.Removed, r4)
        assertEquals(49, afterRemove.size)
        // Home list: all favourites, user order kept, unknown ids dropped.
        assertEquals(listOf("hooks", "caption"),
            favouriteTools(listOf("hooks", "nope", "caption", "hooks")).map { it.id })
        val twenty = ToolRegistry.take(20).map { it.id }
        assertEquals(twenty, favouriteTools(twenty).map { it.id })
    }

    @Test fun backupIncludesNewData() {
        val d = AppData(savedSnippets = listOf(Snippet("s1", "ad", "Ad", "Buy now", "b1", 1)),
            pinnedTools = listOf("hooks"))
        val restored = Store.backupDecode(Store.backupEncode(d, "0.5.0", 123))
        assertNotNull(restored)
        assertEquals(d.savedSnippets, restored!!.savedSnippets)
        assertEquals(d.pinnedTools, restored.pinnedTools)
    }

    @Test fun parseListItemsNumberedAndBullets() {
        assertEquals(listOf("one", "two lines\nhere", "three"),
            parseListItems("1. one\n2. two lines\nhere\n3. three"))
        assertEquals(listOf("a", "b"), parseListItems("- a\n- b"))
        assertEquals(10, parseListItems((1..15).joinToString("\n") { "$it. hook $it" }, max = 10).size)
    }

    @Test fun parseSectionsMarkers() {
        val text = "===HOOK===\nStop!\n===SCENES===\n1. Show product\n===CTA===\nFollow us"
        val s = parseSections(text)
        assertEquals(listOf("HOOK", "SCENES", "CTA"), s.map { it.first })
        assertEquals("Stop!", s[0].second)
        assertTrue(s[1].second.contains("Show product"))
    }

    @Test fun snippetDedupe() {
        val a = Snippet("1", "hook", "t", "same", "b1", 1)
        val b = Snippet("2", "hook", "t", "same", "b1", 2)
        val c = Snippet("3", "reply", "t", "same", "b1", 3)
        assertEquals(1, addSnippet(listOf(a), b).size)
        assertEquals(2, addSnippet(listOf(a), c).size)
    }

    @Test fun captionBankFilter() {
        val caps = listOf(
            SavedCaption("1", "shoes sale", "Instagram", "Sales", "b1", 10, "Offer", false, 0),
            SavedCaption("2", "shoes story", "TikTok", "Story", "b1", 20, "General", true, 5),
            SavedCaption("3", "food post", "Instagram", "Fun", "b1", 30, "General", false, 0)
        )
        assertEquals(listOf("2"), filterCaptions(caps, "", "Favorites").map { it.id })
        assertEquals(listOf("1"), filterCaptions(caps, "", "Offer").map { it.id })
        // favorites first, then newest
        assertEquals(listOf("2", "3", "1"), filterCaptions(caps, "", "All").map { it.id })
        assertEquals(listOf("2", "1"), filterCaptions(caps, "shoes", "All").map { it.id })
    }

    @Test fun brandVoiceContextInjected() {
        val d = AppData(brands = listOf(Brand("b1", "Shop", "", "#000",
            voiceSummary = "Friendly Nepali mix", audience = "students", toneWords = "fun")))
        val ctx = brandVoiceContext(d)
        assertTrue(ctx.contains("Friendly Nepali mix"))
        assertTrue(ctx.contains("students"))
        assertTrue(ctx.contains("Never fabricate")) // enabled default rule
        assertTrue(hookPrompt("shoes", "TikTok", "Curiosity").contains("10"))
        assertTrue(repurposePrompt("blog").contains("===X THREAD==="))
    }

    @Test fun registryCoversNewToolsNoDupIds() {
        val ids = ToolRegistry.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        listOf("repurpose", "hooks", "replies", "dm", "adcopy", "email", "whatsapp",
            "prompts", "video").forEach { assertNotNull(toolById(it)) }
        assertTrue(DEFAULT_PINNED.all { toolById(it) != null })
        assertTrue(ToolRegistry.all { it.category in TOOL_CATEGORIES })
        // v0.9.2 catalogue order: 1) Social Media, 2) AI Tools, then all
        // other categories, Manage last. One category per tool, ids
        // unchanged so favourites survive regrouping.
        assertEquals(listOf("Social Media", "AI Tools", "Instagram", "Facebook",
            "WhatsApp", "YouTube", "TikTok", "Marketing", "Content", "WordPress",
            "Design", "Business", "Job", "PDF Tools", "Calculators", "Converters",
            "Developer Tools", "Text Tools", "SEO Tools", "Nepal", "Productivity",
            "Manage"), TOOL_CATEGORIES)
        assertEquals("WhatsApp", toolById("whatsapp")?.category)
        assertEquals("YouTube", toolById("thumbnail")?.category)
        assertEquals("WordPress", toolById("blog")?.category)
        assertEquals("Social Media", toolById("caption")?.category)
        assertEquals("Business", toolById("invoices")?.category)
    }
}
