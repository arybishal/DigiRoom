package com.digitalroom.app

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.*
import org.junit.Test

class LetterheadMakerTest {

    @Test fun atLeast12UniqueTemplates() {
        assertTrue(LETTERHEAD_TEMPLATES.size >= 12)
        assertEquals(LETTERHEAD_TEMPLATES.size,
            LETTERHEAD_TEMPLATES.map { it.id }.distinct().size)
        assertEquals(LETTERHEAD_TEMPLATES.size,
            LETTERHEAD_TEMPLATES.map { it.name }.distinct().size)
        assertEquals(LETTERHEAD_TEMPLATES.size,
            LETTERHEAD_TEMPLATES.map { it.layout }.distinct().size)
        for (t in LETTERHEAD_TEMPLATES) {
            assertTrue(t.id, t.name.isNotBlank() && t.category.isNotBlank())
            assertTrue(t.id, t.blurb.isNotBlank())
            // Every template colour is a valid hex the editor can apply.
            for (hex in listOf(t.primaryHex, t.accentHex, t.paperHex, t.inkHex))
                assertNotNull("${t.id} $hex", parseLetterheadHex(hex))
            // Template fonts exist in the downloadable catalog.
            assertNotNull(t.headingFontId, pdfFontById(t.headingFontId))
            assertNotNull(t.bodyFontId, pdfFontById(t.bodyFontId))
        }
        assertEquals(LETTERHEAD_TEMPLATES.first(),
            letterheadTemplateById("does-not-exist"))
        assertEquals(LETTERHEAD_TEMPLATES[3],
            letterheadTemplateById(LETTERHEAD_TEMPLATES[3].id))
    }

    @Test fun demoDataIsCompleteAndRealistic() {
        val demo = letterheadDemoData()
        for (value in listOf(demo.company, demo.tagline, demo.address,
                demo.phone, demo.email, demo.website, demo.dateText,
                demo.recipient, demo.subject, demo.body, demo.signerName,
                demo.signerTitle, demo.typedSignature, demo.footer))
            assertTrue(value.isNotBlank())
        assertTrue(demo.email.contains("@"))
        assertTrue(demo.body.contains(demo.signerName) ||
            demo.body.contains("Kind regards"))
        assertEquals(
            "${demo.phone}  ·  ${demo.email}  ·  ${demo.website}",
            letterheadContactLine(demo))
        // Blank fields are dropped from the contact line.
        assertEquals("a@b.com", letterheadContactLine(
            LetterheadData(email = "a@b.com")))
        assertEquals("", letterheadContactLine(LetterheadData()))
    }

    @Test fun hexColourParsing() {
        assertEquals(0xFF111111.toInt(), parseLetterheadHex("#111111"))
        assertEquals(0xFF1E3A8A.toInt(), parseLetterheadHex("1e3a8a"))
        assertEquals(0xFFE2FF41.toInt(), parseLetterheadHex("  #E2FF41 "))
        // #RGB expands each nibble.
        assertEquals(0xFFFF0000.toInt(), parseLetterheadHex("#F00"))
        assertEquals(0xFF112233.toInt(), parseLetterheadHex("#123"))
        // #AARRGGBB keeps alpha.
        assertEquals(0x80112233.toInt(), parseLetterheadHex("#80112233"))
        // Invalid input is rejected, never guessed.
        for (bad in listOf(null, "", "#", "#12", "#1234", "#12345",
                "#GGGGGG", "red", "#12 3456", "0x112233"))
            assertNull("$bad", parseLetterheadHex(bad))
        // Round-trip through the formatter.
        assertEquals("#1E3A8A", letterheadHex(parseLetterheadHex("#1e3a8a")!!))
        assertEquals("#E2FF41", letterheadHex(0xFFE2FF41.toInt()))
        // Palette entries are all valid and unique.
        assertTrue(LETTERHEAD_PALETTE.size >= 12)
        assertEquals(LETTERHEAD_PALETTE.size,
            LETTERHEAD_PALETTE.map { it.second }.distinct().size)
        for ((_, hex) in LETTERHEAD_PALETTE)
            assertNotNull(hex, parseLetterheadHex(hex))
    }

    @Test fun initialsAndFileBase() {
        assertEquals("BA", letterheadInitials("Bright Agency"))
        assertEquals("HI", letterheadInitials("Himal"))
        assertEquals("L", letterheadInitials("  "))
        assertEquals("bright-agency-letterhead",
            letterheadFileBase("Bright Agency!"))
        assertEquals("letterhead-letterhead", letterheadFileBase(""))
    }

    @Test fun profileContactParsing() {
        val (phone, email, website) = parseLetterheadContact(
            "+971 50 123 4567 · hello@brightagency.example.com · " +
                "www.brightagency.example.com")
        assertEquals("+971 50 123 4567", phone)
        assertEquals("hello@brightagency.example.com", email)
        assertEquals("www.brightagency.example.com", website)
        assertEquals(Triple("", "", ""), parseLetterheadContact(""))
        assertEquals("98XXXXXXXX",
            parseLetterheadContact("98XXXXXXXX").first)
    }

    @Test fun signatureStrokeRoundTrip() {
        val strokes = listOf(
            listOf(Offset(0.1f, 0.2f), Offset(0.5f, 0.8f), Offset(0.9f, 0.3f)),
            listOf(Offset(0f, 1f), Offset(1f, 0f)))
        val decoded = decodeLetterheadStrokes(encodeLetterheadStrokes(strokes))
        assertEquals(2, decoded.size)
        assertEquals(3, decoded[0].size)
        assertEquals(0.5f, decoded[0][1].x, 0.001f)
        assertEquals(0.8f, decoded[0][1].y, 0.001f)
        assertTrue(decodeLetterheadStrokes("").isEmpty())
        assertTrue(decodeLetterheadStrokes("junk|1,2").isEmpty())
        // Single-point strokes are not persisted.
        assertEquals("", encodeLetterheadStrokes(
            listOf(listOf(Offset(0.5f, 0.5f)))))
    }
}
