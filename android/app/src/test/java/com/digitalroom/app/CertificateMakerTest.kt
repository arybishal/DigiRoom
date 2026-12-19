package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class CertificateMakerTest {

    @Test fun atLeast15TemplatesWithUniqueRequiredCategories() {
        assertTrue(CERTIFICATE_TEMPLATES.size >= 15)
        val cats = CERTIFICATE_TEMPLATES.map { it.category }
        assertEquals(cats.size, cats.distinct().size)
        for (required in listOf("University Degree", "Appreciation",
                "Achievement", "Completion", "Participation",
                "Employee of the Month", "Training", "Sports", "School",
                "Corporate", "Excellence", "Workshop", "Internship",
                "Volunteer", "Merit"))
            assertTrue(required, required in cats)
        assertEquals(CERTIFICATE_TEMPLATES.size,
            CERTIFICATE_TEMPLATES.map { it.id }.distinct().size)
        assertEquals(CERTIFICATE_TEMPLATES.size,
            CERTIFICATE_TEMPLATES.map { it.name }.distinct().size)
    }

    @Test fun templatesUseCatalogFontsAndKnownStyles() {
        for (t in CERTIFICATE_TEMPLATES + CERTIFICATE_SCRATCH) {
            for (fontId in listOf(t.headingFontId, t.recipientFontId,
                    t.bodyFontId))
                assertNotNull("${t.id} font $fontId", pdfFontById(fontId))
            assertTrue(t.borderStyle, t.borderStyle in CERT_BORDER_STYLES)
            assertTrue(t.sealStyle, t.sealStyle in CERT_SEAL_STYLES)
            assertTrue(t.heading.isNotBlank())
            assertTrue(t.body.isNotBlank() || t.id == CERTIFICATE_SCRATCH.id)
        }
        assertTrue(CERT_BORDER_STYLES.size >= 6)
        assertTrue(CERT_SEAL_STYLES.size >= 6)
        assertTrue("Uploaded image" in CERT_SEAL_STYLES)
        assertTrue(CERT_COLOR_SWATCHES.size >= 12)
    }

    @Test fun demoDataFillsEveryFieldForEveryTemplate() {
        val keys = CERTIFICATE_FIELDS.map { it.key }
        for (required in listOf("org", "recipient", "course", "date",
                "sign1Name", "sign1Title", "sign2Name", "sign2Title"))
            assertTrue(required, required in keys)
        for (t in CERTIFICATE_TEMPLATES) {
            val demo = certificateDemoValues(t)
            for (f in CERTIFICATE_FIELDS)
                if (f.key != "footer")
                    assertTrue("${t.id} ${f.key}",
                        !demo[f.key].isNullOrBlank())
            // Style values ride along so colours/fonts/border/seal apply.
            for (k in listOf("bgColor", "textColor", "accentColor",
                    "borderColor", "borderStyle", "sealStyle",
                    "headingFont", "recipientFont", "bodyFont"))
                assertTrue("${t.id} $k", !demo[k].isNullOrBlank())
            assertEquals(t.heading, demo["heading"])
        }
    }

    @Test fun blankAndScratchValuesAreEmptyButStyled() {
        val blank = certificateBlankValues(CERTIFICATE_TEMPLATES.first())
        assertEquals("", blank["recipient"])
        assertEquals("", blank["org"])
        assertTrue(blank["heading"]!!.isNotBlank())
        assertTrue(blank["bgColor"]!!.startsWith("#"))

        val scratch = certificateScratchValues()
        assertEquals("cert-scratch", CERTIFICATE_SCRATCH.id)
        assertEquals("", scratch["recipient"])
        assertEquals("", scratch["body"])
        assertEquals("", scratch["course"])
        assertEquals("", scratch["sign1Name"])
        assertNotNull(certificateTemplateById("cert-scratch"))
        assertNull(certificateTemplateById("no-such-template"))
    }

    @Test fun aiPromptCarriesDetailsAndNoOfficialSeal() {
        val t = CERTIFICATE_TEMPLATES.first()
        val demo = certificateDemoValues(t)
        val prompt = certificateAiPrompt(demo, t)
        assertTrue(prompt.contains(demo["recipient"]!!))
        assertTrue(prompt.contains(demo["course"]!!))
        assertTrue(prompt.contains(demo["org"]!!))
        assertTrue(prompt.contains("A4 landscape"))
        assertTrue(prompt.contains("no official"))
    }

    @Test fun sealColoursAndFileStem() {
        val accent = 0xFF123456.toInt()
        assertEquals(accent, certificateSealColor("Minimal Ring", accent))
        assertNotEquals(certificateSealColor("Gold Rosette", accent),
            certificateSealColor("Navy Rosette", accent))
        assertEquals("certificate-aisha-khan",
            certificateFileStem(mapOf("recipient" to "Aisha Khan")))
        assertEquals("certificate", certificateFileStem(emptyMap()))
        assertEquals(1754, CERT_WIDTH)
        assertEquals(1240, CERT_HEIGHT)
    }
}
