package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class PlanSellTest {

    // ---- CSV ----
    @Test fun csvQuotedCommasAndEscapedQuotes() {
        val rows = parseCsv("caption,date\n\"Hello, world\",2026-12-25 10:00\n\"Say \"\"hi\"\" now\",2026-12-26 09:00")
        assertEquals(3, rows.size)
        assertEquals("Hello, world", rows[1][0])
        assertEquals("Say \"hi\" now", rows[2][0])
    }

    @Test fun bulkCsvParsesValidSkipsBad() {
        val (rows, skipped) = parseBulkCsv(
            "caption,date,platforms\n" +
            "\"Launch day, finally!\",2026-12-25 10:00,Instagram;Facebook\n" +
            "No date here,not-a-date,TikTok\n" +
            ",2026-12-26 10:00,Instagram\n" +
            "Second post,2026-12-27,unknownplatform;threads")
        assertEquals(2, rows.size)
        assertEquals(2, skipped)
        assertEquals(listOf("Instagram", "Facebook"), rows[0].platforms)
        assertEquals(listOf("Threads"), rows[1].platforms)
        val cal = Calendar.getInstance().apply { timeInMillis = rows[0].epochMillis }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(25, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, cal.get(Calendar.HOUR_OF_DAY))
    }

    @Test fun bulkTemplateParses() {
        val (rows, skipped) = parseBulkCsv(BULK_CSV_TEMPLATE)
        assertEquals(3, rows.size)
        assertEquals(0, skipped)
    }

    // ---- UTM ----
    @Test fun utmBuildsAndEncodes() {
        assertEquals(
            "https://example.com/offer?utm_source=instagram&utm_medium=social&utm_campaign=dashain%20offer",
            buildUtmUrl("example.com/offer", "instagram", "social", "dashain offer"))
        assertEquals(
            "https://example.com/?ref=qr&utm_source=poster",
            buildUtmUrl("https://example.com/?ref=qr", "poster", "", ""))
        assertEquals("", buildUtmUrl("  ", "instagram", "social", "x"))
        assertEquals("https://example.com", buildUtmUrl("example.com", "", "", ""))
    }

    // ---- Invoice math ----
    @Test fun invoiceTotalsWithTaxAndDiscount() {
        val items = listOf(InvoiceItem("Social media management", 1.0, 25000.0),
            InvoiceItem("Reels", 4.0, 2500.0))
        val t = invoiceTotals(items, taxPercent = 13.0, discount = 5000.0)
        assertEquals(35000.0, t.subtotal, 0.001)
        assertEquals(3900.0, t.tax, 0.001) // 13% of 30000
        assertEquals(33900.0, t.total, 0.001)
    }

    @Test fun invoiceTotalsRoundingAndFloor() {
        val t = invoiceTotals(listOf(InvoiceItem("x", 3.0, 33.333)), 0.0, 99999.0)
        assertEquals(100.0, t.subtotal, 0.001)
        assertEquals(0.0, t.total, 0.001) // discount cannot go below zero
        assertEquals("NPR 1,234.50", money(1234.5, "NPR"))
        assertEquals("2", trimNum(2.0))
        assertEquals("2.5", trimNum(2.5))
    }

    @Test fun invoiceTextContainsTotals() {
        val inv = Invoice("i1", "INV-001", "Invoice", "Client A",
            listOf(InvoiceItem("Design", 2.0, 1000.0)), 10.0, 0.0, "NPR",
            "Draft", "Pay within 7 days", 0L)
        val text = invoiceText(inv, "My Brand")
        assertTrue(text.contains("INVOICE INV-001"))
        assertTrue(text.contains("TOTAL: NPR 2,200.00"))
        assertTrue(text.contains("Pay within 7 days"))
    }

    // ---- Calendar helpers ----
    @Test fun monthShapeMondayFirst() {
        // 1 Dec 2026 is a Tuesday -> offset 1 (Mon=0), 31 days
        val (offset, days) = monthShape(2026, Calendar.DECEMBER)
        assertEquals(1, offset)
        assertEquals(31, days)
        // Feb 2026: 28 days, 1 Feb 2026 is a Sunday -> offset 6
        val (o2, d2) = monthShape(2026, Calendar.FEBRUARY)
        assertEquals(6, o2)
        assertEquals(28, d2)
    }

    @Test fun bestTimesExistForAllPlatforms() {
        SOCIAL_PLATFORMS.forEach { assertTrue(bestTimes(it).isNotEmpty()) }
    }

    // ---- FAQ schema ----
    @Test fun faqSchemaIsValidJsonLd() {
        val json = faqSchemaJson(listOf(
            "What is \"this\"?" to "A test & more.",
            "Price?" to "Ask us."))
        val parsed = JSONObject(json)
        assertEquals("FAQPage", parsed.getString("@type"))
        val entities = parsed.getJSONArray("mainEntity")
        assertEquals(2, entities.length())
        assertEquals("What is \"this\"?", entities.getJSONObject(0).getString("name"))
    }

    @Test fun parseQaPairsWorks() {
        val pairs = parseQaPairs("Q: First?\nA: Answer one.\n\nQ: Second?\nA: Answer two\ncontinued.")
        assertEquals(2, pairs.size)
        assertEquals("First?", pairs[0].first)
        assertTrue(pairs[1].second.contains("continued"))
    }

    // ---- Report from real counts ----
    @Test fun reportUsesRealCountsOnly() {
        val now = System.currentTimeMillis()
        val d = AppData(posts = listOf(
            Post("p1", "a", listOf("Instagram"), "b1", now, "Scheduled"),
            Post("p2", "b", listOf("Instagram", "Facebook"), "b1", now, "Needs approval"),
            Post("p3", "old", listOf("TikTok"), "b1", now - 100L * 86_400_000, "Scheduled")))
        val text = reportText(d, 30, now)
        assertTrue(text.contains("Scheduled posts: 1"))
        assertTrue(text.contains("Waiting approval: 1"))
        assertTrue(text.contains("Instagram: 2"))
        assertFalse(text.contains("TikTok:"))
    }

    // ---- Store round-trip + backward compat ----
    @Test fun planSellFieldsRoundTrip() {
        val d = AppData(
            trends = listOf(TrendNote("t1", "Dance sound", "TikTok", "https://x", "fits us", "b1", 1, true)),
            keywordPlans = listOf(KeywordPlan("k1", "shoes nepal", "===CLUSTERS===\n...", "b1", 2)),
            competitors = listOf(Competitor("c1", "Rival", "rival.com", "@rival", "posts daily", "b1", 3)),
            utmLinks = listOf(UtmLink("u1", "instagram · social", "https://e.com/?utm_source=instagram", 4)),
            invoices = listOf(Invoice("i1", "INV-001", "Invoice", "Client",
                listOf(InvoiceItem("Work", 2.0, 500.0), InvoiceItem("Extra", 1.5, 200.0)),
                13.0, 100.0, "AED", "Sent", "note", 5))
        )
        val back = Store.decode(Store.encode(d))
        assertEquals(d.trends, back.trends)
        assertEquals(d.keywordPlans, back.keywordPlans)
        assertEquals(d.competitors, back.competitors)
        assertEquals(d.utmLinks, back.utmLinks)
        assertEquals(d.invoices, back.invoices)
        // Backup includes the new collections too
        val restored = Store.backupDecode(Store.backupEncode(d, "0.6.0", 99))
        assertNotNull(restored)
        assertEquals(d.invoices, restored!!.invoices)
        assertEquals(d.trends, restored.trends)
    }

    @Test fun oldJsonWithoutPlanSellFieldsDecodes() {
        val old = JSONObject("""{"brands":[{"id":"b1","name":"Old","website":"","colorHex":"#000000"}]}""")
        val d = Store.decode(old)
        assertTrue(d.trends.isEmpty() && d.keywordPlans.isEmpty() &&
            d.competitors.isEmpty() && d.utmLinks.isEmpty() && d.invoices.isEmpty())
    }

    @Test fun registryHasPlanSellToolsNoDupIds() {
        val ids = ToolRegistry.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        listOf("bulk", "trends", "landing", "keywords", "utm",
            "competitors", "reports", "invoices").forEach {
            assertNotNull("missing tool $it", toolById(it))
        }
    }
}
