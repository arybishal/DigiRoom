package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class DesignMakersTest {

    private val idCard get() = designMakerDef("id-card")!!
    private val invitation get() = designMakerDef("invitation-maker")!!

    @Test fun idCardTemplatesAtLeast20WithRequiredCategories() {
        assertTrue(idCard.templates.size >= 20)
        assertEquals(ID_CARD_TEMPLATE_SPECS.size, idCard.templates.size)
        val cats = idCard.templates.map { it.category }.toSet()
        for (required in listOf("University", "School", "Office / Corporate",
                "Hospital", "Press / Media", "Event Staff", "Gym", "Library",
                "Student", "Employee", "Visitor"))
            assertTrue(required, required in cats)
        assertTrue(cats.any { it.contains("Government-style") && it.contains("generic") })
        // Distinct ids/names, every template categorised with a motif.
        assertEquals(idCard.templates.size, idCard.templates.map { it.id }.distinct().size)
        assertEquals(idCard.templates.size, idCard.templates.map { it.name }.distinct().size)
        assertTrue(idCard.templates.all { it.category.isNotBlank() && it.motif.isNotBlank() })
        // Generic civic designs only — no official seal/emblem wording.
        for (t in idCard.templates.filter { it.category.contains("Government") }) {
            val text = (t.name + " " + t.category).lowercase()
            assertFalse(text, "seal" in text || "emblem" in text || "official" in text)
        }
    }

    @Test fun invitationTemplatesAtLeast20WithRequiredCategories() {
        assertEquals(24, invitation.templates.size)
        assertEquals(INVITATION_TEMPLATE_SPECS.size, invitation.templates.size)
        val cats = invitation.templates.map { it.category }.toSet()
        for (required in listOf("Wedding", "Anniversary", "Birthday (Kids)",
                "Birthday (Adult)", "Party", "Baby Shower", "Engagement",
                "Housewarming", "Corporate Event", "Graduation",
                "Haldi / Mehendi", "Reception"))
            assertTrue(required, required in cats)
        assertEquals(invitation.templates.size,
            invitation.templates.map { it.id }.distinct().size)
        assertEquals(invitation.templates.size,
            invitation.templates.map { it.name }.distinct().size)
        assertTrue(invitation.templates.all {
            it.category.isNotBlank() && it.motif.isNotBlank() })
    }

    @Test fun invitationScenesDistinctPerOccasionType() {
        // v0.9.3: every template maps to a real scene (never the
        // generic fallback), every scene is used, and each occasion
        // type gets a DIFFERENT scene — not one layout recoloured.
        val scenes = invitation.templates.map { invitationScene(it) }
        assertTrue(scenes.all { it in INVITATION_SCENES })
        assertEquals(INVITATION_SCENES.toSet(), scenes.toSet())
        assertEquals(13, INVITATION_SCENES.size)
        val byCategory = invitation.templates.groupBy { it.category }
        for ((cat, tpls) in byCategory) {
            val distinct = tpls.map { invitationScene(it) }.distinct()
            if (cat == "Haldi / Mehendi")
                assertEquals(cat, setOf("haldi", "mehendi"), distinct.toSet())
            else assertEquals(cat, 1, distinct.size)
        }
        // No two categories share a scene.
        val catScenes = byCategory.entries
            .flatMap { (cat, tpls) -> tpls.map { invitationScene(it) to cat } }
            .groupBy({ it.first }, { it.second })
        for ((scene, cats) in catScenes)
            assertEquals(scene, 1, cats.distinct().size)
        // Spot-check the headline pairings.
        fun sceneOf(name: String) = invitationScene(
            invitation.templates.first { it.name == name })
        assertEquals("birthday-kids", sceneOf("Rainbow Kids Birthday"))
        assertEquals("birthday-adult", sceneOf("Midnight Gold Birthday"))
        assertEquals("party-neon", sceneOf("Neon Glow Party"))
        assertEquals("wedding", sceneOf("Royal Gold Wedding"))
        assertEquals("baby-shower", sceneOf("Dreamy Baby Shower"))
        assertEquals("corporate", sceneOf("Corporate Gala"))
        assertEquals("engagement", sceneOf("Diamond Engagement"))
        assertEquals("housewarming", sceneOf("Warm Housewarming"))
        assertEquals("graduation", sceneOf("Navy Graduation"))
        assertEquals("haldi", sceneOf("Haldi Yellow Celebration"))
        assertEquals("mehendi", sceneOf("Mehendi Green Paisley"))
        assertEquals("reception", sceneOf("Reception Noir Gold"))
        assertEquals("anniversary", sceneOf("Golden Anniversary"))
    }

    @Test fun idCardFieldsAndDemoCoverRealisticCard() {
        val keys = idCard.fields.map { it.key }.toSet()
        for (required in listOf("title", "subtitle", "org", "cardType",
                "idNumber", "department", "blood", "phone", "validFrom",
                "validUntil", "address", "emergency", "backNote",
                "signature", "qrContent"))
            assertTrue(required, required in keys)
        // Demo autofill fills every field except the optional QR override.
        for (f in idCard.fields)
            if (f.key != "qrContent")
                assertTrue(f.key, !idCard.demo[f.key].isNullOrBlank())
        val prompt = idCard.aiPrompt(idCard.demo, idCard.templates.first())
        assertTrue(prompt.contains("front and back"))
        assertTrue(prompt.contains("no official"))
        assertTrue(prompt.contains(idCard.demo["idNumber"]!!))
    }

    @Test fun invitationFieldsAndDemoCoverAllElements() {
        val keys = invitation.fields.map { it.key }.toSet()
        for (required in listOf("title", "subtitle", "host", "message",
                "date", "time", "venue", "address", "dress", "rsvp",
                "qrLocation", "footer"))
            assertTrue(required, required in keys)
        for (f in invitation.fields)
            assertTrue(f.key, !invitation.demo[f.key].isNullOrBlank())
        // Colours + font are editable values with demo defaults.
        assertTrue(invitation.demo["bgColor"]!!.startsWith("#"))
        assertTrue(invitation.demo["accentColor"]!!.startsWith("#"))
        assertTrue(invitation.demo["fontStyle"] in INVITATION_FONT_STYLES)
        assertTrue(INVITATION_FONT_STYLES.size >= 4)
        assertTrue(DESIGN_COLOR_SWATCHES.size >= 10)
        val prompt = invitation.aiPrompt(invitation.demo, invitation.templates.first())
        assertTrue(prompt.contains(invitation.demo["subtitle"]!!))
        assertTrue(prompt.contains(invitation.demo["venue"]!!))
    }

    @Test fun designColorHelpers() {
        assertEquals(0xFFB45309.toInt(), parseDesignColor("#B45309", 0))
        assertEquals(0xFFB45309.toInt(), parseDesignColor("b45309", 0))
        assertEquals(7, parseDesignColor("not-a-color", 7))
        assertEquals(7, parseDesignColor(null, 7))
        assertEquals(7, parseDesignColor("#12345", 7))
        assertEquals("#B45309", designColorHex(0xFFB45309.toInt()))
        assertEquals(0xFF111111.toInt(), designOnColor(0xFFFFFFFF.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), designOnColor(0xFF111111.toInt()))
        // Lime/yellow accent text falls back to readable on light bg.
        assertEquals(0xFF111111.toInt(),
            designAccentText(0xFFE2FF41.toInt(), 0xFFFFFFFF.toInt()))
        assertEquals(0xFFB45309.toInt(),
            designAccentText(0xFFB45309.toInt(), 0xFFFFFBEB.toInt()))
        // Every swatch parses and round-trips.
        for ((_, hex) in DESIGN_COLOR_SWATCHES)
            assertEquals(hex, designColorHex(parseDesignColor(hex, 0)))
    }

    @Test fun toolIdsAndCategoriesUnchanged() {
        assertEquals("Design", toolById("id-card")?.category)
        assertEquals("Design", toolById("invitation-maker")?.category)
        assertEquals(7, DesignToolsRegistry.size)
        // Other makers keep their 10 templates.
        for (def in DesignMakerDefs)
            if (def.id !in listOf("id-card", "invitation-maker"))
                assertEquals(def.id, 10, def.templates.size)
    }

    @Test fun fixWithAiPromptKeepsFacts() {
        val p = fixWithAiPrompt("Message", "join us on 12 Mangsir, Rs 500 entry",
            "Invitation Maker")
        assertTrue(p.contains("join us on 12 Mangsir, Rs 500 entry"))
        assertTrue(p.contains("keep every fact"))
        assertTrue(p.contains("names, numbers, dates"))
        assertTrue(p.contains("original"))
        assertTrue(p.contains("ONLY the corrected text"))
        assertTrue(p.contains("Invitation Maker"))
    }

    @Test fun cleanFixedAiTextStripsWrappers() {
        assertEquals("Hello world.", cleanFixedAiText("  Hello world.  "))
        assertEquals("Hello world.", cleanFixedAiText("\"Hello world.\""))
        assertEquals("Hello world.", cleanFixedAiText("Corrected text: Hello world."))
        assertEquals("Line one\nLine two",
            cleanFixedAiText("```\nLine one\nLine two\n```"))
        // Quoted content inside longer text is preserved.
        assertEquals("She said \"hi\" today.",
            cleanFixedAiText("She said \"hi\" today."))
        assertEquals("", cleanFixedAiText("   "))
    }
}
