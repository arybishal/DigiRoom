package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LandingTemplatesTest {

    @Test fun builtinTemplatesCoverCategories() {
        val all = builtinLandingTemplates()
        assertTrue(all.size >= 10)
        assertEquals(all.size, all.map { it.id }.distinct().size)
        val cats = all.map { it.category }.toSet()
        listOf("Product Launch", "E-commerce Offer", "Lead Magnet", "Webinar / Event",
            "App Download", "Agency / Service", "Restaurant", "Course",
            "Coming Soon", "Sale").forEach { assertTrue(it, it in cats) }
        all.forEach { t ->
            assertTrue(t.name, t.sections.isNotEmpty())
            assertEquals("hero", t.sections.first().key)
            assertTrue(t.sections.first().headline.isNotBlank())
        }
    }

    @Test fun placeholdersFillAndExports() {
        val t = builtinLandingTemplates().first()
        val text = landingPlainText(t, "Glow Serum", "GlowCo")
        assertTrue(text.contains("Glow Serum"))
        assertFalse(text.contains("[Product]"))
        val html = landingHtml(t, "Glow <Serum>", "GlowCo")
        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertTrue(html.contains("Glow &lt;Serum&gt;"))
        assertTrue(html.contains("class=\"btn\""))
        assertFalse(html.contains("http://") || html.contains("https://"))
        val wp = landingWordPressHtml(t, "Glow Serum", "GlowCo")
        assertTrue(wp.contains("<h2>"))
        assertFalse(wp.contains("<style>"))
        assertTrue(landingMarkdown(t, "Glow Serum").startsWith("# "))
    }

    @Test fun aiSectionsMapOntoTemplate() {
        val t = builtinLandingTemplates().first()
        val ai = parseSections("""
            ===HERO===
            New headline here
            A short sub line.
            CTA: Shop today
            ===BENEFITS===
            - One benefit
            - Two benefit
        """.trimIndent())
        val filled = applyAiSections(t, ai)
        val hero = filled.sections.first { it.key == "hero" }
        assertEquals("New headline here", hero.headline)
        assertEquals("Shop today", hero.cta)
        assertTrue(filled.sections.first { it.key == "benefits" }.body.contains("One benefit"))
        // Untouched sections keep template copy.
        assertEquals(t.sections.first { it.key == "faq" }.body,
            filled.sections.first { it.key == "faq" }.body)
    }

    @Test fun promptsKeepPlaceholdersHonest() {
        val t = builtinLandingTemplates().first { it.category == "E-commerce Offer" }
        val prompt = landingTemplatePrompt(t, "Shoes", "runners", "Get orders / bookings")
        assertTrue(prompt.contains("===HERO==="))
        assertTrue(prompt.contains("never invent"))
        val section = landingSectionPrompt(t, t.sections.first { it.key == "pricing" },
            "Shoes", "", "Get orders / bookings")
        assertTrue(section.contains("Pricing"))
    }

    @Test fun userTemplateRoundTripAndOldJson() {
        val mine = builtinLandingTemplates().first().copy(
            id = "mine1", name = "My Launch", createdAt = 123L)
        val data = AppData(landingTemplates = listOf(mine))
        val back = Store.decode(JSONObject(Store.encode(data).toString()))
        assertEquals(1, back.landingTemplates.size)
        assertEquals("My Launch", back.landingTemplates[0].name)
        assertEquals(mine.sections.size, back.landingTemplates[0].sections.size)
        assertEquals(mine.sections[0].headline, back.landingTemplates[0].sections[0].headline)
        // Backup includes them; old JSON without the field defaults empty.
        val restored = Store.backupDecode(Store.backupEncode(data, "0.8.1", 1L))
        assertEquals(1, restored!!.landingTemplates.size)
        assertTrue(Store.decode(JSONObject("{}")).landingTemplates.isEmpty())
    }
}
