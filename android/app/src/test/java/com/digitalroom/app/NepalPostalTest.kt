package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class NepalPostalTest {

    @Test fun sevenProvincesSeventySevenDistricts753Palikas() {
        assertEquals(7, nepalProvinces().size)
        assertEquals(listOf("Koshi", "Madhesh", "Bagmati", "Gandaki", "Lumbini",
            "Karnali", "Sudurpashchim"), nepalProvinces().map { it.name })
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7"),
            nepalProvinces().map { it.code })
        assertEquals(77, NEPAL_DISTRICTS.size)
        assertEquals(77, nepalDistricts().size)
        assertEquals(753, NEPAL_POSTAL.size)
        // Every district belongs to a listed province, every palika to a
        // listed district, and district counts per province are the real ones.
        val provinceNames = nepalProvinces().map { it.name }.toSet()
        assertTrue(NEPAL_DISTRICTS.all { it.province in provinceNames })
        assertEquals(mapOf("Koshi" to 14, "Madhesh" to 8, "Bagmati" to 13,
            "Gandaki" to 11, "Lumbini" to 12, "Karnali" to 10,
            "Sudurpashchim" to 9),
            NEPAL_DISTRICTS.groupingBy { it.province }.eachCount())
        assertEquals(mapOf("Koshi" to 137, "Madhesh" to 136, "Bagmati" to 119,
            "Gandaki" to 85, "Lumbini" to 109, "Karnali" to 79,
            "Sudurpashchim" to 88),
            NEPAL_POSTAL.groupingBy { it.province }.eachCount())
    }

    @Test fun codesAreUniqueFiveDigitAndFollowProvinceDistrictPalika() {
        assertEquals(753, NEPAL_POSTAL.map { it.newCode }.distinct().size)
        val provinceCode = nepalProvinces().associate { it.name to it.code }
        val districtByKey = NEPAL_DISTRICTS.associateBy { it.province + "|" + it.name }
        for (p in NEPAL_POSTAL) {
            assertTrue(p.newCode, p.newCode.length == 5 && p.newCode.all { it.isDigit() })
            assertEquals(p.newCode, provinceCode[p.province], p.newCode.take(1))
            val district = districtByKey[p.province + "|" + p.district]
            assertNotNull("${p.place} district", district)
            assertEquals(p.newCode, district!!.prefix, p.newCode.take(3))
            assertTrue(p.place, p.place.isNotBlank())
        }
        // Legacy district-HQ code present for all 77 districts.
        assertTrue(NEPAL_DISTRICTS.all {
            it.legacyCode.length == 5 && it.legacyCode.all { c -> c.isDigit() } &&
                it.hq.isNotBlank() && it.prefix.length == 3
        })
        assertEquals(77, NEPAL_DISTRICTS.map { it.prefix }.distinct().size)
    }

    @Test fun kathmanduAndPokharaCodes() {
        val ktm = searchNepalPostal("Kathmandu").first()
        assertEquals("Kathmandu Metropolitan City", ktm.place)
        assertEquals("30608", ktm.newCode)
        assertEquals("44600", ktm.legacyCode)
        assertEquals("Bagmati", ktm.province)
        assertEquals("Kathmandu", ktm.district)

        val pokhara = searchNepalPostal("Pokhara").first()
        assertEquals("Pokhara Metropolitan City", pokhara.place)
        assertEquals("40504", pokhara.newCode)
        assertEquals("33700", pokhara.legacyCode)
        assertEquals("Gandaki", pokhara.province)
        assertEquals("Kaski", pokhara.district)

        // Legacy + new + ward-code search all land on the same place.
        assertEquals("30608", searchNepalPostal("44600").first().newCode)
        assertEquals("30608", searchNepalPostal("3060805").first().newCode)
        assertEquals("40504", searchNepalPostal("33700").first().newCode)
        assertEquals("40504", searchNepalPostal("40504").first().newCode)
        // Other major cities.
        // "Patan" is also a municipality in Baitadi; Lalitpur (Patan) must be found.
        assertTrue(searchNepalPostal("Patan").any { it.newCode == "30802" })
        assertEquals("30702", searchNepalPostal("Bhaktapur").first().newCode)
        assertEquals("31304", searchNepalPostal("Bharatpur").first().newCode)
        assertEquals("11214", searchNepalPostal("Biratnagar").first().newCode)
        assertEquals("11301", searchNepalPostal("Dharan").first().newCode)
        assertEquals("20807", searchNepalPostal("Birgunj").first().newCode)
        assertEquals("20315", searchNepalPostal("Janakpurdham").first().newCode)
        assertEquals("50802", searchNepalPostal("Butwal").first().newCode)
        assertEquals("51106", searchNepalPostal("Nepalgunj").first().newCode)
        assertEquals("70813", searchNepalPostal("Dhangadhi").first().newCode)
    }

    @Test fun provinceDistrictAreaFiltering() {
        assertEquals(14, nepalDistricts("Koshi").size)
        assertEquals(8, nepalDistricts("Madhesh").size)
        assertEquals(13, nepalDistricts("bagmati").size) // case-insensitive
        assertTrue(nepalDistricts("Nowhere").isEmpty())

        val ktmAreas = nepalAreas("Bagmati", "Kathmandu")
        assertEquals(11, ktmAreas.size)
        assertEquals("30601", ktmAreas.first().newCode)
        assertEquals("30611", ktmAreas.last().newCode)
        assertTrue(ktmAreas.all { it.district == "Kathmandu" && it.province == "Bagmati" })

        val kaski = nepalAreas("Gandaki", "Kaski")
        assertEquals(5, kaski.size)
        assertTrue(kaski.any { it.place == "Pokhara Metropolitan City" && it.newCode == "40504" })

        // Same district name in another province must not leak in, and a
        // district filtered under the wrong province is empty.
        assertTrue(nepalAreas("Koshi", "Kathmandu").isEmpty())
        assertEquals(3, nepalAreas("Lumbini", "Rukum East").size)
        assertEquals(6, nepalAreas("Karnali", "Rukum West").size)
        // Every district has at least one palika; areas sum to 753.
        assertEquals(753, NEPAL_DISTRICTS.sumOf { nepalAreas(it.province, it.name).size })
        assertTrue(NEPAL_DISTRICTS.all { nepalAreas(it.province, it.name).isNotEmpty() })

        val ktmDistrict = nepalDistrict("Bagmati", "Kathmandu")
        assertNotNull(ktmDistrict)
        assertEquals("44600", ktmDistrict!!.legacyCode)
        assertEquals("306", ktmDistrict.prefix)
        assertNull(nepalDistrict("Koshi", "Kathmandu"))
    }

    @Test fun searchByPlaceDistrictCodeAndHqTown() {
        assertEquals(NEPAL_POSTAL.size, searchNepalPostal("").size)
        assertEquals(NEPAL_POSTAL.size, searchNepalPostal("   ").size)
        assertTrue(searchNepalPostal("zzzz-not-a-place").isEmpty())
        // District search returns that district's palikas.
        val khotang = searchNepalPostal("Khotang")
        assertEquals(10, khotang.size)
        assertTrue(khotang.all { it.district == "Khotang" })
        // HQ town alias finds its palika first.
        assertEquals("10505", searchNepalPostal("Diktel").first().newCode)
        assertEquals("30109", searchNepalPostal("Charikot").first().newCode)
        assertEquals("11403", searchNepalPostal("Gaighat").first().newCode)
        assertEquals("50907", searchNepalPostal("Taulihawa").first().newCode)
        assertEquals("70904", searchNepalPostal("Mahendranagar").first().newCode)
        // District legacy HQ code search reaches the district.
        assertTrue(searchNepalPostal("45200").any { it.place.contains("Dhulikhel") })
        assertTrue(searchNepalPostal("56200").any { it.district == "Khotang" })
        // Code-prefix search stays inside the district prefix.
        val prefix = searchNepalPostal("306")
        assertEquals(11, prefix.size)
        assertTrue(prefix.all { it.newCode.startsWith("306") })
    }
}
