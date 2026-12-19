package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class Change17Test {
    private fun close(expected: Double, actual: Double, tol: Double = 0.01) =
        assertTrue("expected $expected got $actual", abs(expected - actual) <= tol)

    @Test fun registryHasChange17ToolsNoDuplicates() {
        val ids = ToolRegistry.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        listOf("receipt", "estimate", "credit-note", "purchase-order", "sales-order",
            "proforma-invoice", "work-order", "account-statement", "packing-slip",
            "timesheet", "attendance", "certificate", "business-card", "letterhead",
            "site-visit-report", "quotation", "template-library", "passport-photo",
            "barcode", "label-maker", "expiry-reminder", "preeti-converter",
            "nepal-postal", "nepali-templates",
            "pdf-esign", "pdf-pdf2word", "pdf-word2pdf", "pdf-mergefiles",
            "calc-gratuity", "calc-uae-vat", "calc-hijri", "calc-leave-salary",
            "calc-gold", "calc-zakat").forEach { assertNotNull(it, toolById(it)) }
        assertTrue(ToolRegistry.all { it.category in TOOL_CATEGORIES })
        assertEquals("Business", toolById("receipt")?.category)
        assertEquals("PDF Tools", toolById("pdf-esign")?.category)
        assertEquals("Calculators", toolById("calc-gratuity")?.category)
        assertEquals("Nepal", toolById("preeti-converter")?.category)
        // Heart/favourite mapping resolves for the new routes.
        assertEquals("receipt", favouriteToolIdFor(Sub.DocTool("receipt"), Tab.Home))
        assertEquals("pdf-esign", favouriteToolIdFor(Sub.PdfTool("esign"), Tab.Home))
        assertEquals("calc-gratuity",
            favouriteToolIdFor(Sub.CalcTool("calc-gratuity"), Tab.Home))
        // Quotation is an extension of Invoices, not a second invoice engine.
        assertEquals(1, ids.count { it == "invoices" })
        assertEquals(1, ids.count { it == "quotation" })
    }

    @Test fun gratuityFormulas() {
        // UAE: 10,000 basic, 3.5 yrs -> 10,000/30*21*3.5 = 24,500; <1 yr = 0.
        close(24500.0, gratuity("UAE", 10000.0, 3.5, false).amount)
        close(0.0, gratuity("UAE", 10000.0, 0.5, false).amount)
        // UAE 8 yrs: 35,000 + 30,000 = 65,000. Cap 24 months.
        close(65000.0, gratuity("UAE", 10000.0, 8.0, true).amount)
        close(240000.0, gratuity("UAE", 10000.0, 40.0, false).amount)
        // Saudi: 6,000 wage 10 yrs terminated = 2.5*6000 + 5*6000 = 45,000.
        close(45000.0, gratuity("Saudi Arabia", 6000.0, 10.0, false).amount)
        // Saudi resign at 4 yrs: base 12,000, one-third = 4,000; under 2 = 0.
        close(4000.0, gratuity("Saudi Arabia", 6000.0, 4.0, true).amount)
        close(0.0, gratuity("Saudi Arabia", 6000.0, 1.5, true).amount)
        // Kuwait: 2,600 wage, 5 yrs = 2600/26*15*5 = 7,500; resign 4 yrs half of 6,000.
        close(7500.0, gratuity("Kuwait", 2600.0, 5.0, false).amount)
        close(3000.0, gratuity("Kuwait", 2600.0, 4.0, true).amount)
        close(0.0, gratuity("Kuwait", 2600.0, 2.0, true).amount)
        // Qatar: 21 days/yr of basic.
        close(21000.0, gratuity("Qatar", 10000.0, 3.0, false).amount)
        close(0.0, gratuity("Qatar", 10000.0, 0.5, false).amount)
        // Oman new law: one month/yr; 2 old-law years of 5 total.
        close(50000.0, gratuity("Oman", 10000.0, 5.0, false).amount)
        close(40000.0, gratuity("Oman", 10000.0, 5.0, false, omanOldLawYears = 2.0).amount)
        // Bahrain: half month first 3, then full.
        close(35000.0, gratuity("Bahrain", 10000.0, 5.0, false).amount)
    }

    @Test fun gulfCalculators() {
        val (vat, total) = vatAdd(1000.0, 5.0)
        close(50.0, vat); close(1050.0, total)
        val (net, vat2) = vatRemove(1050.0, 5.0)
        close(1000.0, net); close(50.0, vat2)
        close(5000.0, leaveSalary(5000.0, 30.0, 30.0))
        close(5769.23, leaveSalary(5000.0, 30.0, 26.0))
        val (grams, metal, goldTotal) = goldValue(1.0, "Tola", 22.0, 300.0, 10.0)
        close(11.66, grams); close(3207.55, metal, 1.0); close(3528.30, goldTotal, 1.0)
        val (netW, due) = zakatDue(60000.0, 10000.0, 20000.0, true)
        close(50000.0, netW); close(1250.0, due)
        close(0.0, zakatDue(10000.0, 0.0, 20000.0, true).second)
        close(0.0, zakatDue(60000.0, 0.0, 20000.0, false).second)
        // Every Gulf tool computes with its defaults.
        for (def in GulfCalcTools) {
            val out = def.compute(def.fields.associate { it.key to it.default })
            assertTrue(def.id, out.isNotBlank())
        }
    }

    @Test fun hijriConversion() {
        // 20 Jul 2023 = 1 Muharram 1445 (tabular civil; Umm al-Qura may differ by a day).
        assertEquals(Triple(1445, 1, 1), gregorianToHijri(LocalDate.of(2023, 7, 20)))
        assertEquals(LocalDate.of(2023, 7, 20), hijriToGregorian(1445, 1, 1))
        // Round-trip a spread of dates.
        listOf(LocalDate.of(2026, 12, 19), LocalDate.of(2000, 1, 1),
            LocalDate.of(2030, 6, 15)).forEach { date ->
            val (y, m, d) = gregorianToHijri(date)
            assertEquals(date, hijriToGregorian(y, m, d))
        }
    }

    @Test fun preetiConversion() {
        assertEquals("नेपाल", preetiToUnicode("g]kfn"))
        assertEquals("नेपाली", preetiToUnicode("g]kfnL"))
        assertEquals("नमस्ते", preetiToUnicode("gd:t]"))
        assertEquals("हिमाल", preetiToUnicode("lxdfn"))
        assertEquals("कार्य", preetiToUnicode("sfo{"))
        assertEquals("सरकार", preetiToUnicode(";/sf/"))
        assertEquals("काठमाडौँ", preetiToUnicode("sf7df8f}F"))
        assertEquals("संविधान", preetiToUnicode(";+ljwfg"))
        assertEquals("शिक्षा", preetiToUnicode("lzIff"))
        assertEquals("पानी", preetiToUnicode("kfgL"))
        assertEquals("१२३४", preetiToUnicode("!@#\$"))
        assertEquals("फुल", preetiToUnicode("km'n"))
        assertEquals("क्षेत्र", preetiToUnicode("If]q"))
        assertEquals("आफ्नो", preetiToUnicode("cfkm\\gf]"))
        // Reverse direction.
        assertEquals("g]kfn", unicodeToPreeti("नेपाल"))
        assertEquals("gd:t]", unicodeToPreeti("नमस्ते"))
        assertEquals("sfo{", unicodeToPreeti("कार्य"))
        assertEquals("lxdfn", unicodeToPreeti("हिमाल"))
        // Round-trip.
        val sample = "नेपाल सरकार"
        assertEquals(sample, preetiToUnicode(unicodeToPreeti(sample)))
    }

    @Test fun nepalPostalLookup() {
        assertTrue(searchNepalPostal("Kathmandu").any {
            it.newCode == "30608" && it.legacyCode == "44600" })
        assertTrue(searchNepalPostal("33700").any { it.place.contains("Pokhara") })
        assertTrue(searchNepalPostal("40504").any { it.place.contains("Pokhara") })
        assertEquals(NEPAL_POSTAL.size, searchNepalPostal("").size)
        assertTrue(searchNepalPostal("zzzz-not-a-place").isEmpty())
    }

    @Test fun documentGenerators() {
        assertEquals(15, DOC_TYPES.size)
        assertEquals(DOC_TYPES.size, DOC_TYPES.map { it.id }.distinct().size)
        val doc = BusinessDoc("d1", "receipt", "Receipt", "REC-001", "Ram",
            "2026-12-19", listOf(InvoiceItem("Design work", 2.0, 5000.0)),
            mapOf("method" to "Bank transfer"), "", "NPR",
            taxPercent = 13.0, paidAmount = 11300.0, createdAt = 1L)
        val text = businessDocText(doc, "My Brand")
        assertTrue(text.contains("RECEIPT REC-001"))
        assertTrue(text.contains("TOTAL: NPR 11,300.00"))
        assertTrue(text.contains("Bank transfer"))
        close(90.0, attendancePercent(20.0, 18.0)!!)
        assertNull(attendancePercent(0.0, 0.0))
        close(700.0, statementBalance(1000.0, 500.0, 800.0))
        // Saved docs survive backup encode/decode; old backups still decode.
        val data = AppData(businessDocs = listOf(doc),
            expiryItems = listOf(ExpiryItem("e1", "Passport", "Document",
                "2030-01-01", 30, "", 1L)))
        val restored = Store.backupDecode(Store.backupEncode(data, "0.9.0", 1L))!!
        assertEquals(1, restored.businessDocs.size)
        assertEquals("REC-001", restored.businessDocs[0].number)
        assertEquals("Bank transfer", restored.businessDocs[0].fields["method"])
        assertEquals(1, restored.expiryItems.size)
        assertEquals(30, restored.expiryItems[0].remindDaysBefore)
        val old = Store.backupDecode(
            """{"app":"DigitalRoom","type":"backup","data":{"brands":[]}}""")!!
        assertTrue(old.businessDocs.isEmpty())
        assertTrue(old.expiryItems.isEmpty())
    }

    @Test fun templateLibrary() {
        // 7 countries x 5 categories + 4 Nepali samples.
        assertEquals(39, TEMPLATE_LIBRARY.size)
        for (country in TEMPLATE_COUNTRIES) for (category in TEMPLATE_CATEGORIES) {
            assertTrue("$country/$category", TEMPLATE_LIBRARY.any {
                it.country == country && it.category == category })
        }
        assertTrue(TEMPLATE_LIBRARY.any { it.title.contains("निवेदन") })
        val tpl = TEMPLATE_LIBRARY.first { it.country == "UAE" && it.category == "Business" }
        assertTrue(tpl.body.contains("AED"))
        val placeholders = templatePlaceholders(tpl.body)
        assertTrue(placeholders.isNotEmpty())
        val filled = fillTemplate("Dear {{Name}}, pay {{Amount}}",
            mapOf("Name" to "Ram"))
        assertEquals("Dear Ram, pay {{Amount}}", filled)
    }

    @Test fun barcodeAndExpiryHelpers() {
        assertEquals(7, ean13CheckDigit("590123412345"))
        assertNull(ean13CheckDigit("123"))
        assertEquals(2, upcaCheckDigit("03600029145"))
        val today = LocalDate.of(2026, 12, 19)
        assertEquals(12L, daysUntil("2026-12-31", today))
        assertEquals(-1L, daysUntil("2026-12-18", today))
        assertNull(daysUntil("not-a-date", today))
        assertEquals("Expires today", expiryStatusLabel(0))
        assertTrue(expiryStatusLabel(-3).contains("Expired"))
    }

    @Test fun pdfExtraHelpers() {
        assertEquals("pdf", classifyMergeFile("a.PDF"))
        assertEquals("image", classifyMergeFile("photo.jpg"))
        assertEquals("text", classifyMergeFile("notes.txt"))
        assertEquals("docx", classifyMergeFile("letter.docx"))
        assertEquals("unsupported", classifyMergeFile("song.mp3"))
        val xml = "<w:document><w:body>" +
            "<w:p><w:r><w:t>Hello &amp; welcome</w:t></w:r></w:p>" +
            "<w:p><w:r><w:t>Second</w:t></w:r><w:r><w:t> line</w:t></w:r></w:p>" +
            "</w:body></w:document>"
        assertEquals(listOf("Hello & welcome", "Second line"), docxParagraphs(xml))
        assertEquals("a &amp; &lt;b&gt;", xmlEscape("a & <b>"))
        val wrapped = wrapTextLines("one two three four five", 7)
        assertTrue(wrapped.all { it.length <= 7 })
        assertEquals("one two", wrapped.first())
        assertEquals(listOf("", "x"), wrapTextLines("\nx", 10))
    }

    @Test fun fixWithAiDocFieldClassification() {
        // Authored prose (multiline) gets Fix with AI…
        assertTrue(docExtraFieldWantsAiFix(
            DocFieldDef("reason", "Reason for credit", true)))
        assertTrue(docExtraFieldWantsAiFix(
            DocFieldDef("scope", "Scope of work", true)))
        assertTrue(docExtraFieldWantsAiFix(
            DocFieldDef("letter", "Letter text", true)))
        assertTrue(docExtraFieldWantsAiFix(
            DocFieldDef("findings", "Findings / work done", true)))
        // …identifier/address/contact fields never do, even when multiline.
        assertFalse(docExtraFieldWantsAiFix(
            DocFieldDef("delivery", "Delivery address / date", true)))
        assertFalse(docExtraFieldWantsAiFix(
            DocFieldDef("contact", "Address · phone · email", true)))
        assertFalse(docExtraFieldWantsAiFix(
            DocFieldDef("against", "Against invoice no.")))
        assertFalse(docExtraFieldWantsAiFix(
            DocFieldDef("opening", "Opening balance")))
        // Every real doc type: only prose extras are classified in.
        val wired = DOC_TYPES.flatMap { def ->
            def.extraFields.filter { docExtraFieldWantsAiFix(it) }
                .map { def.id + ":" + it.key } }
        assertEquals(
            listOf("credit-note:reason", "work-order:scope",
                "attendance:remarks", "certificate:achievement",
                "letterhead:letter", "site-visit:findings",
                "site-visit:nextSteps"), wired)
    }

    @Test fun fixWithAiTemplatePlaceholderClassification() {
        // Prose placeholders (English + Nepali).
        listOf("Reason in 2–3 sentences.", "scope of work", "obligation A",
            "your request", "Subject", "e.g. 50% advance, 50% on delivery",
            "कारण", "विषय", "प्रयोजन", "दायित्व क", "अनुरोधको विवरण")
            .forEach { assertTrue(it, templatePlaceholderWantsAiFix(it)) }
        // Identifiers never.
        listOf("Your Name", "Date", "Amount", "Phone", "Email", "Salary",
            "Recipient Address", "Job Title", "मिति", "रकम", "ठेगाना",
            "फोन नं.", "तपाईंको नाम")
            .forEach { assertFalse(it, templatePlaceholderWantsAiFix(it)) }
    }
}
