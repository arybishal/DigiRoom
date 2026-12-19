package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class CalculatorsTest {
    private fun close(expected: Double, actual: Double, tol: Double = 0.01) =
        assertTrue("expected $expected got $actual", abs(expected - actual) <= tol)

    @Test fun registryNoDuplicatesAndCategories() {
        val ids = AllCalcTools.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(61, AllCalcTools.size) // +6 Gulf tools (#17)
        assertEquals(22, CalculatorTools.size)
        assertEquals(11, ConverterTools.size)
        assertEquals(11, DeveloperTools.size)
        assertEquals(7, TextTools.size)
        assertEquals(4, SeoExtraTools.size)
        // Every calc tool is in the main registry exactly once, valid category.
        val registryIds = ToolRegistry.map { it.id }
        assertEquals(registryIds.size, registryIds.distinct().size)
        ids.forEach { assertTrue(it in registryIds) }
        assertTrue(AllCalcTools.all { it.category in TOOL_CATEGORIES })
        // No overlap with pre-existing tools (QR/invoice/SEO toolkit stay single).
        assertEquals(1, registryIds.count { it == "utm" })
        assertEquals(1, registryIds.count { it == "invoices" })
        assertEquals(1, registryIds.count { it == "seo" })
    }

    @Test fun financeMath() {
        close(8884.88, emiPayment(100000.0, 12.0, 12), 0.5)
        close(1000.0, emiPayment(12000.0, 0.0, 12))
        close(16105.10, compoundFutureValue(10000.0, 10.0, 5.0, 1, 0.0), 1.0)
        val (fv, invested) = sipFutureValue(1000.0, 0.0, 1.0, 0.0)
        close(12000.0, fv); close(12000.0, invested)
        val pct = calcToolById("calc-percentage")!!.compute(
            mapOf("mode" to "Percent of number", "a" to "20", "b" to "500"))
        assertTrue(pct.contains("100"))
        val gst = calcToolById("calc-gst-vat")!!.compute(
            mapOf("amount" to "1130", "rate" to "13", "mode" to "Remove tax (inclusive)"))
        assertTrue(gst.contains("1,000"))
    }

    @Test fun healthMath() {
        close(24.22, bmiValue(70.0, 170.0), 0.05)
        assertEquals("Normal", bmiCategory(22.0))
        close(1627.5, bmrValue("Male", 70.0, 170.0, 28.0))
        close(65.9, idealWeightDevine("Male", 170.0), 0.2)
        close(56.75, dogHumanAge(5.0), 0.1)
        val bf = bodyFatNavy("Male", 170.0, 38.0, 85.0, 0.0)
        assertTrue(bf in 5.0..40.0)
    }

    @Test fun converters() {
        close(1.609344, convertUnit("length", 1.0, "Mile", "Kilometre"), 0.0001)
        close(2.20462, convertUnit("weight", 1.0, "Kilogram", "Pound"), 0.0001)
        close(212.0, convertTemp(100.0, "Celsius", "Fahrenheit"))
        close(0.0, convertTemp(32.0, "Fahrenheit", "Celsius"))
        assertEquals("MMXXVI", toRoman(2026))
        assertEquals(2026, fromRoman("MMXXVI"))
        assertEquals(4, fromRoman("IV"))
        try { fromRoman("IIII"); fail("should reject") }
        catch (e: IllegalArgumentException) { /* expected */ }
    }

    @Test fun developerHelpers() {
        assertEquals("hello-world-2026", slugify("Hello World 2026!"))
        assertEquals("aGVsbG8=", base64Encode("hello"))
        assertEquals("hello", base64Decode("aGVsbG8="))
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            hashHex("abc", "SHA-256"))
        assertTrue(formatJson("{\"a\":1}").contains("\"a\": 1"))
        try { formatJson("{nope}"); fail("should reject") }
        catch (e: IllegalArgumentException) { /* expected */ }
        val csv = jsonArrayToCsv("[{\"name\":\"Asha\",\"sales\":120},{\"name\":\"B, C\",\"sales\":95}]")
        assertTrue(csv.startsWith("name,sales"))
        assertTrue(csv.contains("\"B, C\",95"))
        val json = csvToJsonArray("name,sales\nAsha,120")
        assertTrue(json.contains("\"sales\": 120"))
        assertTrue(explainCron("30 9 * * 1").contains("Monday"))
        assertEquals(Triple(79, 70, 229), hexToRgb("#4F46E5"))
        val (h, s, l) = rgbToHsl(255, 0, 0)
        close(0.0, h); close(100.0, s); close(50.0, l)
    }

    @Test fun textAndSeoHelpers() {
        val stats = wordStats("One two three. Four five!")
        assertEquals(5, stats["words"]); assertEquals(2, stats["sentences"])
        assertEquals("Hello World", convertCase("hello world", "Title Case"))
        assertEquals("helloWorld", convertCase("hello world", "camelCase"))
        assertEquals("hello_world", convertCase("hello world", "snake_case"))
        val (count, density) = keywordDensity(
            "digital marketing is great and digital marketing works", "digital marketing")
        assertEquals(2, count); close(50.0, density, 0.1)
        assertTrue(estimatePixelWidth("WWWW") > estimatePixelWidth("iiii"))
        val robots = calcToolById("seo-robots")!!.compute(mapOf(
            "sitemap" to "https://example.com/sitemap.xml",
            "disallow" to "/admin/", "ai" to "Block AI crawlers"))
        assertTrue(robots.contains("User-agent: GPTBot"))
        assertTrue(robots.contains("Sitemap: https://example.com/sitemap.xml"))
    }

    @Test fun everyToolComputesWithDefaults() {
        // Smoke: every tool runs on its default field values (or fails with a
        // friendly IllegalArgumentException, never a crash-type exception).
        for (def in AllCalcTools) {
            val values = def.fields.associate { it.key to it.default }
            try {
                val out = def.compute(values)
                assertTrue("${def.id} empty result", out.isNotBlank())
            } catch (e: IllegalArgumentException) {
                // Acceptable only for tools whose defaults are intentionally blank.
                assertTrue("${def.id}: ${e.message}",
                    def.fields.any { it.default.isBlank() })
            }
        }
    }
}
