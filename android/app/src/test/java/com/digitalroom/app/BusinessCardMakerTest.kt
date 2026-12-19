package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class BusinessCardMakerTest {

    @Test fun atLeast15UniqueProfessionalTemplates() {
        assertTrue(BUSINESS_CARD_TEMPLATES.size >= 15)
        assertEquals(BUSINESS_CARD_TEMPLATES.size,
            BUSINESS_CARD_TEMPLATES.map { it.id }.distinct().size)
        assertEquals(BUSINESS_CARD_TEMPLATES.size,
            BUSINESS_CARD_TEMPLATES.map { it.name }.distinct().size)
        // Real spread of professions and genuinely different layouts.
        assertTrue(BUSINESS_CARD_TEMPLATES.map { it.category }
            .distinct().size >= 10)
        assertTrue(BUSINESS_CARD_TEMPLATES.map { it.layout }
            .distinct().size >= 12)
        for (t in BUSINESS_CARD_TEMPLATES) {
            assertTrue(t.id, t.category.isNotBlank() && t.blurb.isNotBlank())
            assertTrue(t.id, t.alignment in BUSINESS_CARD_ALIGNMENTS)
            assertTrue(t.id, t.accentPosition in BUSINESS_CARD_ACCENT_POSITIONS)
            assertTrue(t.id, t.backStyle in listOf("same", "accent", "dark"))
            // Every template font is a real PdfFonts catalog entry.
            assertNotNull(t.id, pdfFontById(t.fontId))
            // Defaults round-trip through the editable style.
            val style = businessCardStyleFor(t)
            assertEquals(t.id, style.templateId)
            assertEquals(designColorHex(t.bg), style.bgHex)
            assertEquals(designColorHex(t.accent), style.accentHex)
            assertEquals(t.fontId, style.fontId)
        }
        // Unknown id falls back instead of crashing.
        assertEquals(BUSINESS_CARD_TEMPLATES.first(),
            businessCardTemplate("no-such-template"))
    }

    @Test fun curatedFontsAllExistInCatalog() {
        assertTrue(BUSINESS_CARD_FONT_IDS.size >= 12)
        assertEquals(BUSINESS_CARD_FONT_IDS.size,
            BUSINESS_CARD_FONT_IDS.distinct().size)
        for (id in BUSINESS_CARD_FONT_IDS) assertNotNull(id, pdfFontById(id))
        // Sans, serif, display and script choices are all offered.
        val categories = BUSINESS_CARD_FONT_IDS
            .mapNotNull { pdfFontById(it)?.category }.toSet()
        assertTrue(categories.containsAll(
            listOf("Sans", "Serif", "Display", "Handwriting")))
    }

    @Test fun vCardBuilder() {
        val v = businessCardVCard(BUSINESS_CARD_DEMO)
        assertTrue(v.startsWith("BEGIN:VCARD\nVERSION:3.0"))
        assertTrue(v.endsWith("END:VCARD"))
        assertTrue(v.contains("N:Aryal;Bishal;;;"))
        assertTrue(v.contains("FN:Bishal Aryal"))
        assertTrue(v.contains("TITLE:Digital Marketer & AI Enthusiast"))
        assertTrue(v.contains("ORG:DigitalRoom"))
        assertTrue(v.contains("TEL;TYPE=CELL:+971 50 123 4567"))
        assertTrue(v.contains("EMAIL;TYPE=WORK:hello@bishalaryal.com.np"))
        // Bare domain gains a scheme in the vCard URL.
        assertTrue(v.contains("URL:https://bishalaryal.com.np"))
        assertTrue(v.contains("ADR;TYPE=WORK:;;Business Bay\\, Dubai\\, UAE;;;;"))
        // Blank card: valid envelope, no empty properties.
        val blank = businessCardVCard(BUSINESS_CARD_BLANK)
        assertEquals("BEGIN:VCARD\nVERSION:3.0\nEND:VCARD", blank)
        // Escaping of separators / newlines in user text.
        val tricky = businessCardVCard(BusinessCardData(
            name = "A; B", company = "X, Y\nZ", address = "1;2"))
        assertTrue(tricky.contains("ORG:X\\, Y\\nZ"))
        assertTrue(tricky.contains("ADR;TYPE=WORK:;;1\\;2;;;;"))
        assertFalse(tricky.contains("TEL"))
    }

    @Test fun qrContentModes() {
        val d = BUSINESS_CARD_DEMO
        assertEquals(businessCardVCard(d), businessCardQrContent(d, "vCard"))
        assertEquals("https://bishalaryal.com.np",
            businessCardQrContent(d, "Website"))
        assertEquals("tel:+971501234567", businessCardQrContent(d, "Phone"))
        assertEquals("mailto:hello@bishalaryal.com.np",
            businessCardQrContent(d, "Email"))
        assertEquals("https://example.com/pay",
            businessCardQrContent(d, "Custom", " https://example.com/pay "))
        // Empty source fields fall back to the vCard, never a blank QR.
        assertEquals(businessCardVCard(BUSINESS_CARD_BLANK),
            businessCardQrContent(BUSINESS_CARD_BLANK, "Website"))
        assertEquals(businessCardVCard(d),
            businessCardQrContent(d, "Custom", "  "))
        assertEquals(businessCardVCard(d), businessCardQrContent(d, "???"))
        assertEquals("https://example.com",
            normalizeBusinessCardWebsite("example.com"))
        assertEquals("http://example.com",
            normalizeBusinessCardWebsite("http://example.com"))
        assertEquals("", normalizeBusinessCardWebsite("  "))
    }

    @Test fun printDimensions() {
        assertEquals(85.0, BC_TRIM_W_MM, 0.0)
        assertEquals(55.0, BC_TRIM_H_MM, 0.0)
        assertEquals(3.0, BC_BLEED_MM, 0.0)
        // Bleed box 91x61, crop-marks page 111x81.
        assertEquals(91.0 to 61.0, bcBleedSizeMm())
        assertEquals(111.0 to 81.0, bcPrintPageSizeMm())
        // PDF points: trim is the classic 241x156 pt card.
        assertEquals(241.0, bcMmToPt(BC_TRIM_W_MM), 0.5)
        assertEquals(156.0, bcMmToPt(BC_TRIM_H_MM), 0.5)
        assertEquals(315.0, bcMmToPt(111.0), 0.5)
        assertEquals(230.0, bcMmToPt(81.0), 0.5)
        // 300 dpi PNG of the trimmed card.
        assertEquals(1004 to 650, bcPngSizePx())
        assertEquals(1075, bcMmToPx(91.0))
        // Design space is 12 units/mm and matches the trim ratio.
        assertEquals(85f * 12, BC_DESIGN_W, 0f)
        assertEquals(55f * 12, BC_DESIGN_H, 0f)
        assertEquals(36f, BC_BLEED_UNITS, 0f)
    }

    @Test fun demoBlankAndContactLines() {
        // Demo fills every field; blank fills none.
        val demoFields = listOf(BUSINESS_CARD_DEMO.name, BUSINESS_CARD_DEMO.title,
            BUSINESS_CARD_DEMO.company, BUSINESS_CARD_DEMO.tagline,
            BUSINESS_CARD_DEMO.phone, BUSINESS_CARD_DEMO.email,
            BUSINESS_CARD_DEMO.website, BUSINESS_CARD_DEMO.address,
            BUSINESS_CARD_DEMO.social, BUSINESS_CARD_DEMO.backHeadline,
            BUSINESS_CARD_DEMO.backText)
        assertTrue(demoFields.all { it.isNotBlank() })
        assertEquals(BusinessCardData(), BUSINESS_CARD_BLANK)
        assertTrue(businessCardContactLines(BUSINESS_CARD_BLANK).isEmpty())
        val lines = businessCardContactLines(BUSINESS_CARD_DEMO)
        assertEquals(listOf("TEL", "EMAIL", "WEB", "ADDR", "SOCIAL"),
            lines.map { it.first })
        // Scratch style is a plain, valid starting point.
        assertEquals("#FFFFFF", BUSINESS_CARD_SCRATCH_STYLE.bgHex)
        assertTrue(BUSINESS_CARD_SCRATCH_STYLE.alignment in
            BUSINESS_CARD_ALIGNMENTS)
        assertNotNull(pdfFontById(BUSINESS_CARD_SCRATCH_STYLE.fontId))
    }

    @Test fun aiPromptCarriesCardFacts() {
        val tpl = BUSINESS_CARD_TEMPLATES.first()
        val prompt = businessCardAiPrompt(
            BUSINESS_CARD_DEMO, tpl, businessCardStyleFor(tpl))
        assertTrue(prompt.contains("front and back"))
        assertTrue(prompt.contains("85x55mm"))
        assertTrue(prompt.contains(BUSINESS_CARD_DEMO.name))
        assertTrue(prompt.contains(BUSINESS_CARD_DEMO.company))
        assertTrue(prompt.contains(BUSINESS_CARD_DEMO.phone))
        assertTrue(prompt.contains(designColorHex(tpl.bg)))
        assertTrue(prompt.contains("QR code"))
        assertTrue(prompt.contains("no watermark"))
    }
}
