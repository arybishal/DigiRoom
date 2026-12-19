package com.digitalroom.app

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class NepaliCalendarTest {

    @Test fun festivalLookupKnownDates() {
        // Dashain tika: 16 Ashwin 2082 = 2 Oct 2025; 4 Kartik 2083 = 21 Oct 2026.
        val dashain82 = festivalsOn(BsDate(2082, 6, 16))
        assertTrue(dashain82.any { it.name == "Vijaya Dashami" && it.publicHoliday })
        assertEquals(LocalDate.of(2025, 10, 2), bsToAd(BsDate(2082, 6, 16)))
        assertTrue(festivalsOn(BsDate(2083, 7, 4))
            .any { it.name == "Vijaya Dashami" && it.publicHoliday })
        assertEquals(LocalDate.of(2026, 10, 21), bsToAd(BsDate(2083, 7, 4)))
        // Tihar: Laxmi Puja 22 Kartik 2083, Bhai Tika 25 Kartik 2083.
        assertTrue(festivalsOn(BsDate(2083, 7, 22)).any { it.name == "Laxmi Puja" })
        assertTrue(festivalsOn(BsDate(2083, 7, 25)).any { it.name == "Bhai Tika" })
        // Holi hills/Terai split, Chhath, Janai Purnima, Teej, Indra/Gai Jatra.
        assertTrue(festivalsOn(BsDate(2083, 12, 7)).any { it.name.startsWith("Holi") })
        assertTrue(festivalsOn(BsDate(2083, 12, 8)).any { it.name.startsWith("Holi") })
        assertTrue(festivalsOn(BsDate(2082, 7, 10)).any { it.name == "Chhath Parva" })
        assertTrue(festivalsOn(BsDate(2083, 5, 12))
            .any { it.name.startsWith("Janai Purnima") })
        assertTrue(festivalsOn(BsDate(2082, 5, 10)).any { it.name.contains("Teej") })
        assertTrue(festivalsOn(BsDate(2083, 6, 9)).any { it.name == "Indra Jatra" })
        assertTrue(festivalsOn(BsDate(2083, 5, 13)).any { it.name == "Gai Jatra" })
        assertTrue(festivalsOn(BsDate(2083, 5, 19))
            .any { it.name == "Krishna Janmashtami" })
        // National days + Lhosars + Eid/Christmas.
        assertTrue(festivalsOn(BsDate(2083, 2, 15)).any { it.name == "Republic Day" })
        assertTrue(festivalsOn(BsDate(2083, 6, 3)).any { it.name == "Constitution Day" })
        assertTrue(festivalsOn(BsDate(2083, 10, 16)).any { it.name == "Martyrs' Day" })
        assertTrue(festivalsOn(BsDate(2083, 9, 27)).any { it.name == "Prithvi Jayanti" })
        assertTrue(festivalsOn(BsDate(2083, 9, 15)).any { it.name == "Tamu Lhosar" })
        assertTrue(festivalsOn(BsDate(2083, 10, 24)).any { it.name == "Sonam Lhosar" })
        assertTrue(festivalsOn(BsDate(2083, 11, 25)).any { it.name == "Gyalpo Lhosar" })
        assertTrue(festivalsOn(BsDate(2083, 9, 10)).any { it.name == "Christmas Day" })
        assertTrue(festivalsOn(BsDate(2083, 2, 14))
            .any { it.name.startsWith("Eid al-Adha") && !it.approximate })
        // Eid al-Fitr 2083 is an estimate and must stay flagged approximate.
        assertTrue(festivalsOn(BsDate(2083, 11, 26))
            .any { it.name == "Eid al-Fitr" && it.approximate })
        // Ordinary day: 23 Mangsir 2083 = 9 Dec 2026 has no festival.
        assertTrue(festivalsOn(BsDate(2083, 8, 23)).isEmpty())
        // Years without a full table: fixed national days only.
        assertTrue(festivalsOn(BsDate(2084, 2, 15)).any { it.name == "Republic Day" })
        assertTrue(festivalsOn(BsDate(2084, 1, 1)).any { it.name == "Nepali New Year" })
    }

    @Test fun festivalDataIntegrity() {
        assertTrue(NEPAL_FESTIVAL_DATES.size >= 90)
        // Every entry is a real BS date in the supported range.
        for (f in NEPAL_FESTIVAL_DATES) assertNotNull("$f", bsToAd(f.bs))
        // No duplicate (date, name) pairs.
        val keys = NEPAL_FESTIVAL_DATES.map { it.bs to it.name }
        assertEquals(keys.size, keys.distinct().size)
        // Both full years are covered.
        assertTrue(NEPAL_FESTIVAL_DATES.count { it.bs.year == 2082 } >= 40)
        assertTrue(NEPAL_FESTIVAL_DATES.count { it.bs.year == 2083 } >= 40)
    }

    @Test fun upcomingFestivalsSortedFromToday() {
        // 5 Poush 2083 = 20 Dec 2026; next is Yomari Punhi on 9 Poush.
        val upcoming = upcomingFestivals(BsDate(2083, 9, 5), 10)
        assertEquals(10, upcoming.size)
        assertEquals("Yomari Punhi · Udhauli", upcoming.first().name)
        assertEquals(BsDate(2083, 9, 9), upcoming.first().bs)
        val ads = upcoming.map { bsToAd(it.bs)!! }
        assertEquals(ads.sorted(), ads)
        assertTrue(ads.all { !it.isBefore(LocalDate.of(2026, 12, 20)) })
        assertTrue(upcoming.any { it.name == "Christmas Day" })
        assertTrue(upcoming.any { it.name == "Tamu Lhosar" })
        // From a festival day itself, that festival is included first.
        val onDashain = upcomingFestivals(BsDate(2083, 7, 4), 3)
        assertEquals("Vijaya Dashami", onDashain.first().name)
        // Invalid input / count.
        assertTrue(upcomingFestivals(BsDate(2090, 1, 1), 10).isEmpty())
        assertTrue(upcomingFestivals(BsDate(2083, 1, 1), 0).isEmpty())
    }

    @Test fun approxTithiValidAndKnown() {
        // Known tithis: Ghatasthapana = Shukla Pratipada, Vijaya Dashami
        // = Shukla Dashami, Janai Purnima = Purnima.
        assertEquals("Shukla Pratipada", approxTithi(LocalDate.of(2025, 9, 22)))
        assertEquals("Shukla Dashami", approxTithi(LocalDate.of(2025, 10, 2)))
        assertEquals("Shukla Dashami", approxTithi(LocalDate.of(2026, 10, 21)))
        assertEquals("Purnima", approxTithi(LocalDate.of(2025, 8, 9)))
        assertEquals("Krishna Ashtami", approxTithi(LocalDate.of(2025, 8, 16)))
        val valid = (TITHI_NAMES.map { "Shukla $it" } +
            TITHI_NAMES.map { "Krishna $it" } + listOf("Purnima", "Amavasya")).toSet()
        var date = LocalDate.of(2025, 1, 1)
        repeat(730) {
            assertTrue("$date", approxTithiIndex(date) in 1..30)
            assertTrue("$date ${approxTithi(date)}", approxTithi(date) in valid)
            date = date.plusDays(1)
        }
        // Tithi advances by roughly one per day (never jumps backwards far).
        var prev = approxTithiIndex(LocalDate.of(2026, 1, 1))
        date = LocalDate.of(2026, 1, 2)
        repeat(120) {
            val cur = approxTithiIndex(date)
            val step = (cur - prev + 30) % 30
            assertTrue("$date step $step", step in 0..2)
            prev = cur; date = date.plusDays(1)
        }
    }

    @Test fun monthGridFirstWeekday() {
        // 1 Baisakh 2083 = Tue 14 Apr 2026 -> 2; 1 Ashwin 2083 = Thu 17 Sep 2026 -> 4.
        assertEquals(2, bsMonthFirstWeekday(2083, 1))
        assertEquals(4, bsMonthFirstWeekday(2083, 6))
        // 1 Baisakh 2082 = Mon 14 Apr 2025 -> 1.
        assertEquals(1, bsMonthFirstWeekday(2082, 1))
        assertNull(bsMonthFirstWeekday(2090, 1))

        val grid = bsMonthGrid(2083, 6) // Ashwin: 31 days, starts Thursday
        assertEquals(0, grid.size % 7)
        assertEquals(4, grid.takeWhile { it == null }.size)
        assertEquals(BsDate(2083, 6, 1), grid[4])
        assertEquals(31, grid.count { it != null })
        assertEquals(BsDate(2083, 6, 31), grid.filterNotNull().last())
        // Every supported month grids cleanly.
        for ((year, months) in BS_MONTH_DAYS) for (m in 1..12) {
            val g = bsMonthGrid(year, m)
            assertEquals("$year-$m", 0, g.size % 7)
            assertEquals("$year-$m", months[m - 1], g.count { it != null })
        }
        assertTrue(bsMonthGrid(2090, 1).isEmpty())
    }

    @Test fun shiftBsMonthAcrossYears() {
        assertEquals(2083 to 1, shiftBsMonth(2082, 12, 1))
        assertEquals(2082 to 12, shiftBsMonth(2083, 1, -1))
        assertEquals(2084 to 6, shiftBsMonth(2083, 6, 12))
        assertNull(shiftBsMonth(2079, 1, -1))
        assertNull(shiftBsMonth(2086, 12, 1))
    }
}
