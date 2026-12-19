package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class PdfFontsTest {

    // ----- Catalog -----

    @Test fun catalogSizeAndUniqueIds() {
        assertTrue(PDF_FONT_CATALOG.size >= 56)
        assertTrue(PDF_FONT_CATALOG.size <= 64)
        assertEquals(
            PDF_FONT_CATALOG.size,
            PDF_FONT_CATALOG.map { it.id }.toSet().size,
        )
        assertEquals(
            PDF_FONT_CATALOG.size,
            PDF_FONT_CATALOG.map { it.family }.toSet().size,
        )
    }

    @Test fun catalogEntriesAreWellFormed() {
        for (entry in PDF_FONT_CATALOG) {
            assertTrue(entry.id.isNotBlank())
            assertEquals(entry.id, entry.id.lowercase())
            assertTrue(entry.family.isNotBlank())
            assertTrue(entry.category in PDF_FONT_CATEGORIES)
        }
        // Every category is represented.
        assertEquals(
            PDF_FONT_CATEGORIES.toSet(),
            PDF_FONT_CATALOG.map { it.category }.toSet(),
        )
    }

    @Test fun catalogContainsRequiredFamilies() {
        val families = PDF_FONT_CATALOG.map { it.family }.toSet()
        val required = listOf(
            "Inter", "Roboto", "Open Sans", "Lato", "Montserrat", "Poppins",
            "Raleway", "Nunito", "Work Sans", "DM Sans", "Manrope",
            "Plus Jakarta Sans", "Source Sans 3", "Noto Sans",
            "Noto Sans Devanagari", "Oswald", "Bebas Neue", "Anton",
            "Archivo", "Barlow", "Rubik", "Karla", "Mulish", "PT Sans",
            "Fira Sans", "Ubuntu", "Cabin", "Quicksand", "Josefin Sans",
            "Arimo", "Carlito", "Cousine", "Tinos", "Caladea", "Gelasio",
            "Merriweather", "Playfair Display", "Lora", "PT Serif",
            "Noto Serif", "Crimson Pro", "EB Garamond", "Libre Baskerville",
            "Bitter", "Zilla Slab", "Roboto Slab", "Source Serif 4",
            "Dancing Script", "Pacifico", "Caveat", "Great Vibes",
            "Satisfy", "Shadows Into Light", "Permanent Marker",
            "JetBrains Mono", "Roboto Mono", "Source Code Pro", "Space Mono",
            "IBM Plex Sans", "IBM Plex Serif", "Hind", "Mukta",
        )
        for (family in required) {
            assertTrue("missing $family", family in families)
        }
    }

    @Test fun pdfFontById() {
        assertEquals("Inter", pdfFontById("inter")?.family)
        assertEquals("Plus Jakarta Sans", pdfFontById("plus-jakarta-sans")?.family)
        assertEquals("Noto Sans Devanagari", pdfFontById("noto-sans-devanagari")?.family)
        assertNull(pdfFontById("no-such-font"))
        assertNull(pdfFontById(""))
    }

    // ----- Google Fonts CSS parsing -----

    private val sampleCss = """
        /* latin */
        @font-face {
          font-family: 'Inter';
          font-style: normal;
          font-weight: 400;
          font-display: swap;
          src: url(https://fonts.gstatic.com/s/inter/v13/regular.ttf) format('truetype');
        }
        /* latin */
        @font-face {
          font-family: 'Inter';
          font-style: normal;
          font-weight: 700;
          font-display: swap;
          src: url(https://fonts.gstatic.com/s/inter/v13/bold.ttf) format('truetype');
        }
        /* latin */
        @font-face {
          font-family: 'Inter';
          font-style: italic;
          font-weight: 400;
          font-display: swap;
          src: url(https://fonts.gstatic.com/s/inter/v13/italic.ttf) format('truetype');
        }
        /* latin */
        @font-face {
          font-family: 'Inter';
          font-style: italic;
          font-weight: 700;
          font-display: swap;
          src: url(https://fonts.gstatic.com/s/inter/v13/bold-italic.ttf) format('truetype');
        }
    """.trimIndent()

    @Test fun parseCssAllVariants() {
        val parsed = parseGoogleFontsCss(sampleCss)
        assertEquals(4, parsed.size)
        assertEquals(
            "https://fonts.gstatic.com/s/inter/v13/regular.ttf",
            parsed[400 to false],
        )
        assertEquals(
            "https://fonts.gstatic.com/s/inter/v13/bold.ttf",
            parsed[700 to false],
        )
        assertEquals(
            "https://fonts.gstatic.com/s/inter/v13/italic.ttf",
            parsed[400 to true],
        )
        assertEquals(
            "https://fonts.gstatic.com/s/inter/v13/bold-italic.ttf",
            parsed[700 to true],
        )
    }

    @Test fun parseCssPrefersLatinSubset() {
        val css = """
            /* cyrillic */
            @font-face {
              font-style: normal;
              font-weight: 400;
              src: url(https://example.com/cyrillic.ttf) format('truetype');
            }
            /* latin */
            @font-face {
              font-style: normal;
              font-weight: 400;
              src: url(https://example.com/latin.ttf) format('truetype');
            }
            /* vietnamese */
            @font-face {
              font-style: normal;
              font-weight: 400;
              src: url(https://example.com/vietnamese.ttf) format('truetype');
            }
        """.trimIndent()
        val parsed = parseGoogleFontsCss(css)
        assertEquals(1, parsed.size)
        assertEquals("https://example.com/latin.ttf", parsed[400 to false])
    }

    @Test fun parseCssKeywordWeightsAndQuotedUrls() {
        val css = """
            @font-face {
              font-style: oblique;
              font-weight: bold;
              src: url("https://example.com/bold-oblique.ttf") format('truetype');
            }
            @font-face {
              font-style: normal;
              font-weight: normal;
              src: url('https://example.com/regular.ttf') format('truetype');
            }
        """.trimIndent()
        val parsed = parseGoogleFontsCss(css)
        assertEquals("https://example.com/bold-oblique.ttf", parsed[700 to true])
        assertEquals("https://example.com/regular.ttf", parsed[400 to false])
    }

    @Test fun parseCssEmptyAndGarbage() {
        assertTrue(parseGoogleFontsCss("").isEmpty())
        assertTrue(parseGoogleFontsCss("not css at all").isEmpty())
        assertTrue(
            parseGoogleFontsCss("@font-face { font-weight: 400; }").isEmpty(),
        )
    }

    // ----- Normalization -----

    @Test fun normalizeFontFamilyStripsStyleAndSubset() {
        assertEquals("opensans", normalizeFontFamily("Open Sans"))
        assertEquals("opensans", normalizeFontFamily("OpenSans-Bold"))
        assertEquals("playfairdisplay", normalizeFontFamily("ABCDEF+PlayfairDisplay-BoldItalic"))
        assertEquals("timesnewroman", normalizeFontFamily("Times New Roman"))
        assertEquals("timesnewroman", normalizeFontFamily("TimesNewRomanPSMT"))
        assertEquals("arial", normalizeFontFamily("ArialMT"))
        assertEquals("sourcesans3", normalizeFontFamily("Source Sans 3"))
        assertEquals("ebgaramond", normalizeFontFamily("EB Garamond"))
        assertEquals("ebgaramond", normalizeFontFamily("EBGaramond-Italic"))
        assertEquals("inter", normalizeFontFamily("Inter-Regular"))
        assertEquals("", normalizeFontFamily(""))
    }

    // ----- Matching: exact -----

    @Test fun matchExactFamily() {
        val match = matchPdfFont("Inter")
        assertEquals("Inter", match.entry.family)
        assertTrue(match.exact)
        assertFalse(match.bold)
        assertFalse(match.italic)
        assertEquals("Inter", match.originalFamily)
        assertTrue(match.note.isNotBlank())
    }

    @Test fun matchExactCamelCaseAndSpaces() {
        assertEquals("Playfair Display", matchPdfFont("PlayfairDisplay").entry.family)
        assertTrue(matchPdfFont("PlayfairDisplay").exact)
        assertEquals("Plus Jakarta Sans", matchPdfFont("PlusJakartaSans").entry.family)
        assertEquals("Source Sans 3", matchPdfFont("SourceSans3").entry.family)
        assertEquals("IBM Plex Serif", matchPdfFont("IBMPlexSerif").entry.family)
        assertEquals("Noto Sans Devanagari", matchPdfFont("NotoSansDevanagari").entry.family)
    }

    // ----- Matching: bold / italic / subset prefix -----

    @Test fun matchBoldItalic() {
        val bold = matchPdfFont("Roboto-Bold")
        assertEquals("Roboto", bold.entry.family)
        assertTrue(bold.exact)
        assertTrue(bold.bold)
        assertFalse(bold.italic)

        val italic = matchPdfFont("Lora-Italic")
        assertEquals("Lora", italic.entry.family)
        assertFalse(italic.bold)
        assertTrue(italic.italic)

        val both = matchPdfFont("OpenSans-BoldItalic")
        assertEquals("Open Sans", both.entry.family)
        assertTrue(both.bold)
        assertTrue(both.italic)

        val oblique = matchPdfFont("Helvetica-BoldOblique")
        assertTrue(oblique.bold)
        assertTrue(oblique.italic)

        val comma = matchPdfFont("Calibri,Bold")
        assertTrue(comma.bold)
        assertFalse(comma.italic)
    }

    @Test fun matchSubsetPrefix() {
        val match = matchPdfFont("ABCDEF+Montserrat-Bold")
        assertEquals("Montserrat", match.entry.family)
        assertTrue(match.exact)
        assertTrue(match.bold)
        assertEquals("ABCDEF+Montserrat-Bold", match.originalFamily)

        val alias = matchPdfFont("XYZABC+Calibri")
        assertEquals("Carlito", alias.entry.family)
        assertFalse(alias.exact)
    }

    // ----- Matching: aliases -----

    @Test fun matchAliases() {
        val cases = mapOf(
            "Arial" to "Arimo",
            "Helvetica" to "Arimo",
            "HelveticaNeue" to "Arimo",
            "Times" to "Tinos",
            "TimesNewRoman" to "Tinos",
            "Times New Roman" to "Tinos",
            "Courier" to "Cousine",
            "CourierNew" to "Cousine",
            "Calibri" to "Carlito",
            "Cambria" to "Caladea",
            "Georgia" to "Gelasio",
            "Verdana" to "Noto Sans",
            "Tahoma" to "Noto Sans",
            "Garamond" to "EB Garamond",
            "ComicSansMS" to "Nunito",
            "Comic Sans" to "Nunito",
        )
        for ((input, expected) in cases) {
            val match = matchPdfFont(input)
            assertEquals("$input should map to $expected", expected, match.entry.family)
            assertFalse("$input is a substitute, not exact", match.exact)
            assertTrue(match.note.isNotBlank())
        }
    }

    @Test fun matchAliasKeepsBoldItalic() {
        val match = matchPdfFont("ABCDEF+TimesNewRoman-BoldItalic")
        assertEquals("Tinos", match.entry.family)
        assertTrue(match.bold)
        assertTrue(match.italic)
    }

    // ----- Matching: heuristics and fallback -----

    @Test fun matchHeuristics() {
        assertEquals("Lora", matchPdfFont("SomeUnknownSerif").entry.family)
        assertEquals("Roboto Mono", matchPdfFont("FancyMono").entry.family)
        assertEquals("Dancing Script", matchPdfFont("PrettyScript").entry.family)
        assertEquals("Oswald", matchPdfFont("RobotoCondensed").entry.family)
        assertEquals("Oswald", matchPdfFont("BigDisplay").entry.family)
        assertEquals("Inter", matchPdfFont("TotallyUnknownFamily").entry.family)
        assertFalse(matchPdfFont("TotallyUnknownFamily").exact)
    }

    @Test fun matchBlankFallsBackToInter() {
        val match = matchPdfFont("")
        assertEquals("Inter", match.entry.family)
        assertFalse(match.exact)
        assertFalse(match.bold)
        assertFalse(match.italic)
        assertTrue(match.note.isNotBlank())
    }
}
