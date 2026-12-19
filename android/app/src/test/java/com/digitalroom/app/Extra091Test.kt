package com.digitalroom.app

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class Extra091Test {

    @Test fun registryDesignAndExtraNoDuplicates() {
        val allIds = ToolRegistry.map { it.id }
        assertEquals(allIds.size, allIds.distinct().size)
        assertTrue("Design" in TOOL_CATEGORIES)
        assertEquals(7, DesignToolsRegistry.size)
        assertTrue(DesignToolsRegistry.all { it.category == "Design" })
        assertEquals(8, Extra091Registry.size)
        for (t in DesignToolsRegistry + Extra091Registry) {
            assertEquals(t.id, toolById(t.id)?.id)
            assertEquals(t.id, favouriteToolIdFor(Sub.Tool091(t.id), Tab.Create))
            assertTrue(t.keywords.isNotBlank())
        }
        assertEquals("Nepal", toolById("nepali-calendar")?.category)
        assertEquals("Calculators", toolById("unit-price")?.category)
        assertEquals("Calculators", toolById("loan-vs-rent")?.category)
        assertEquals("Productivity", toolById("daily-planner")?.category)
        // Existing habit/pomodoro untouched (no duplicates).
        assertNotNull(toolById("habit-tracker")); assertNotNull(toolById("pomodoro"))
        for (def in DesignMakerDefs) {
            assertTrue(def.id, def.templates.size >= 10)
            assertTrue(def.id, def.demo.isNotEmpty())
            assertTrue(def.id, def.aiPrompt(def.demo, def.templates.first()).isNotBlank())
        }
    }

    @Test fun chaptersTimestamps() {
        assertEquals("0:00", formatChapterTimestamp(0))
        assertEquals("1:24", formatChapterTimestamp(84))
        assertEquals("1:02:03", formatChapterTimestamp(3723))
        assertEquals(84L, parseTimestampToSeconds("1:24"))
        assertEquals(3723L, parseTimestampToSeconds("1:02:03"))
        assertNull(parseTimestampToSeconds("abc"))
        val timed = buildChapters("0:30 Intro\n1:24 Problem\n3:10 Demo")
        assertEquals(0L, timed.first().first) // forced 0:00
        assertEquals("0:00 Intro\n1:24 Problem\n3:10 Demo", chaptersText(timed))
        val untimed = buildChapters("Intro\nMiddle\nEnd", 600)
        assertEquals(listOf(0L, 200L, 400L), untimed.map { it.first })
        val tight = buildChapters("0:00 A\n0:05 B\n0:08 C")
        assertTrue(tight.zipWithNext().all { (a, b) -> b.first >= a.first + 10 })
    }

    @Test fun agendaTimes() {
        val agenda = buildAgenda("Weekly", "2026-12-21", "10:00", "A, B",
            "Wins - 10\nSales - 15")
        assertTrue(agenda.contains("10:00  Wins  (10 min)"))
        assertTrue(agenda.contains("10:10  Sales  (15 min)"))
        assertTrue(agenda.contains("10:25  Wrap-up"))
    }

    @Test fun unitPriceCheapest() {
        val rows = compareUnitPrices(listOf(
            Triple("5kg", 650.0, 5.0), Triple("10kg", 1200.0, 10.0),
            Triple("25kg", 2750.0, 25.0)))
        assertEquals(130.0, rows[0].perUnit, 0.001)
        assertTrue(rows[2].isCheapest)
        assertEquals(110.0, rows[2].perUnit, 0.001)
        assertTrue(rows[2].savingVsDearestPct > 15)
        assertTrue(compareUnitPrices(listOf(Triple("x", 0.0, 0.0))).isEmpty())
    }

    @Test fun loanVsRentMath() {
        val r = loanVsRent(12_000_000.0, 20.0, 10.0, 20, 35_000.0, 5.0, 6.0, 1.0)
        // EMI for 96 lakh, 10%/yr, 240 months ≈ Rs 92,645
        assertEquals(92645.0, r.emi, 50.0)
        assertTrue(r.totalInterest > 12_000_000)
        assertTrue(r.rentTotalCost > 35_000.0 * 12 * 20)
        assertTrue(r.homeValueAtEnd > 12_000_000)
        assertTrue(r.verdict.isNotBlank())
        // Zero-interest sanity: EMI = loan / months
        val free = loanVsRent(1_200_000.0, 0.0, 0.0, 10, 10_000.0, 0.0, 0.0, 0.0)
        assertEquals(10_000.0, free.emi, 0.001)
        assertEquals(0.0, free.totalInterest, 0.001)
    }

    @Test fun bsAdConversionAnchors() {
        assertEquals(LocalDate.of(2023, 4, 14), bsToAd(BsDate(2080, 1, 1)))
        assertEquals(LocalDate.of(2024, 4, 13), bsToAd(BsDate(2081, 1, 1)))
        assertEquals(LocalDate.of(2025, 4, 14), bsToAd(BsDate(2082, 1, 1)))
        assertEquals(LocalDate.of(2026, 4, 14), bsToAd(BsDate(2083, 1, 1)))
        // Cross-checked: 23 Mangsir 2083 = 9 Dec 2026
        assertEquals(LocalDate.of(2026, 12, 9), bsToAd(BsDate(2083, 8, 23)))
        assertEquals(BsDate(2083, 8, 23), adToBs(LocalDate.of(2026, 12, 9)))
        assertEquals(BsDate(2081, 4, 15), adToBs(LocalDate.of(2024, 7, 30)))
        // Round-trip across the supported range
        var date = bsToAd(BsDate(2079, 1, 1))!!
        val end = bsToAd(BsDate(2086, 12, 30))!!
        while (!date.isAfter(end)) {
            val bs = adToBs(date); assertNotNull("$date", bs)
            assertEquals("$date", date, bsToAd(bs!!))
            date = date.plusDays(37)
        }
        // Honest range errors
        assertNull(bsToAd(BsDate(2078, 1, 1)))
        assertNull(bsToAd(BsDate(2087, 1, 1)))
        assertNull(bsToAd(BsDate(2083, 2, 32))) // Jestha 2083 has 31
        assertNull(adToBs(LocalDate.of(2020, 1, 1)))
    }

    @Test fun festivalCountdownSorted() {
        val list = festivalCountdowns(LocalDate.of(2026, 12, 19))
        assertTrue(list.isNotEmpty())
        assertEquals(list.map { it.second }.sorted(), list.map { it.second })
        assertTrue(list.any { it.first.contains("Christmas") && it.second == 6L })
        assertTrue(list.any { it.first.contains("Nepali New Year") })
    }

    @Test fun bulkQueueHelpers() {
        assertEquals("digitalroom-bg-01.png", bulkZipEntryName(0, 9))
        assertEquals("digitalroom-bg-100.png", bulkZipEntryName(99, 100))
        val items = listOf(
            BulkItem("a", BulkStatus.Done), BulkItem("b", BulkStatus.Failed),
            BulkItem("c"), BulkItem("d"))
        assertEquals(0.5f, bulkProgress(items), 0.001f)
        assertEquals(2, nextBulkIndex(items))
        val cancelled = cancelBulkQueue(items)
        assertEquals(BulkStatus.Done, cancelled[0].status)
        assertEquals(BulkStatus.Cancelled, cancelled[2].status)
        assertEquals(-1, nextBulkIndex(cancelled))
        assertEquals(1f, bulkProgress(cancelled), 0.001f)
        val (bg, shadow, aspect) = bulkPresetSettings("E-commerce", false)
        assertTrue(bg is EditorBackground.Solid)
        assertTrue(shadow.enabled)
        assertEquals(ExportAspect.Square, aspect)
    }

    @Test fun photoRestorationPrompt() {
        val p = photoRestorationPrompt("grandparents wedding", "torn corner",
            "Family album print")
        for (s in listOf("RESTORATION PROMPT", "COLORIZE", "NEGATIVE",
            "torn corner", "keep the original"))
            assertTrue(s, p.contains(s))
    }
}
