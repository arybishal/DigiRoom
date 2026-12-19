package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JobToolsTest {
    private val cv = CvDocument(
        id = "cv1", title = "Marketing CV", templateId = "modern-ats",
        fullName = "Bishal Aryal", jobTitle = "Digital Marketer",
        email = "bishal@example.com", phone = "+971 50 000 0000",
        location = "Dubai, UAE", links = "linkedin.com/in/bishal",
        summary = "Digital marketer with three years running social media campaigns " +
            "and content for small businesses across Instagram and Facebook.",
        skills = "Social Media Marketing, Content Writing, SEO, Meta Ads, Canva, Analytics",
        experience = listOf(CvEntry("e1", "Social Media Manager", "Agency", "2023 - Present",
            "Dubai", "- Increased engagement by 40% in 6 months\n- Managed 12 client accounts")),
        education = listOf(CvEntry("ed1", "BBA", "Tribhuvan University", "2018 - 2022")),
        languages = "Nepali (Native), English (Fluent)"
    )

    @Test fun templates15To20Unique() {
        assertTrue(CV_TEMPLATES.size in 15..20)
        assertEquals(CV_TEMPLATES.size, CV_TEMPLATES.map { it.id }.distinct().size)
        assertEquals("classic-ats", cvTemplate("unknown-id").id)
    }

    @Test fun plainTextHasStandardHeadings() {
        val text = cvPlainText(cv)
        assertTrue(text.contains("Bishal Aryal"))
        assertTrue(text.contains("PROFESSIONAL SUMMARY"))
        assertTrue(text.contains("WORK EXPERIENCE"))
        assertTrue(text.contains("- Increased engagement"))
    }

    @Test fun atsScoresMatchedAndMissing() {
        val jd = "We need a digital marketer with social media marketing, SEO, " +
            "Meta Ads and Google Analytics experience. Content writing and " +
            "email marketing required. Social media marketing daily."
        val r = atsCheck(cv, jd)
        assertTrue(r.score in 1..100)
        assertTrue(r.matched.any { it.contains("seo") })
        assertTrue(r.missing.isNotEmpty())
        assertTrue(r.checks.first { it.first == "Email on CV" }.second)
    }

    @Test fun atsEmptyJobDescriptionStillChecksBasics() {
        val r = atsCheck(cv, "")
        assertTrue(r.matched.isEmpty())
        assertTrue(r.score > 0) // basic checks still count
    }

    @Test fun parseAiCvSections() {
        val ai = """
            ===SUMMARY===
            Marketer summary here.
            ===SKILLS===
            SEO, Meta Ads, Canva
            ===EXPERIENCE===
            Role: Social Media Manager
            Company: [Company Name]
            Period: 2023 - Present
            Bullets:
            - Grew followers
            - Ran ad campaigns
            ---
            Role: Intern
            Company: Startup
            Period: 2022 - 2023
            Bullets:
            - Wrote captions
            ===EDUCATION===
            Role: BBA
            Company: Tribhuvan University
            Period: 2018 - 2022
            Bullets:
            ===LANGUAGES===
            Nepali, English
        """.trimIndent()
        val parsed = parseAiCv(ai, blankCv().copy(fullName = "Bishal", jobTitle = "Marketer"))
        assertEquals("Bishal", parsed.fullName)
        assertEquals("Marketer summary here.", parsed.summary)
        assertEquals(2, parsed.experience.size)
        assertEquals("Social Media Manager", parsed.experience[0].heading)
        assertTrue(parsed.experience[0].bullets.contains("- Grew followers"))
        assertEquals("BBA", parsed.education[0].heading)
        assertEquals("Nepali, English", parsed.languages)
    }

    @Test fun storeRoundTripAndOldJsonDefaults() {
        val letter = CoverLetter("cl1", "Marketer @ Agency", "Digital Marketer", "Agency",
            "Confident", "Modern", "cv1", "Dear Hiring Manager...", 1L, 2L)
        val data = AppData(cvs = listOf(cv), coverLetters = listOf(letter))
        val decoded = Store.decode(Store.encode(data))
        assertEquals(1, decoded.cvs.size)
        assertEquals("Bishal Aryal", decoded.cvs[0].fullName)
        assertEquals("Social Media Manager", decoded.cvs[0].experience[0].heading)
        assertEquals(1, decoded.coverLetters.size)
        assertEquals("Agency", decoded.coverLetters[0].company)
        // Backup includes them; old JSON without the fields decodes empty.
        val backup = Store.backupDecode(Store.backupEncode(data, "0.8.1", 123L))
        assertEquals(1, backup?.cvs?.size)
        val old = Store.decode(JSONObject("""{"brands":[],"apiKeys":{}}"""))
        assertTrue(old.cvs.isEmpty())
        assertTrue(old.coverLetters.isEmpty())
    }

    @Test fun registryHasJobTools() {
        assertEquals("Job", toolById("cv")?.category)
        assertEquals("Job", toolById("cover")?.category)
        assertEquals(ToolRegistry.size, ToolRegistry.map { it.id }.distinct().size)
    }

    @Test fun sectionOrderMoveAndNormalize() {
        val order = normalizedSectionOrder(listOf("experience", "skills", "bogus"))
        assertEquals("experience", order[0])
        assertEquals(CV_SECTION_KEYS.toSet(), order.toSet())
        assertEquals(CV_SECTION_KEYS.size, order.size)
        val moved = moveCvSection(CV_SECTION_KEYS, "skills", -1)
        assertEquals("skills", moved[0])
        assertEquals(CV_SECTION_KEYS, moveCvSection(CV_SECTION_KEYS, "summary", -1))
        // Plain text follows the user's order.
        val reordered = cv.copy(sectionOrder =
            listOf("experience", "summary", "skills", "projects",
                "education", "certifications", "languages"))
        val text = cvPlainText(reordered)
        assertTrue(text.indexOf("WORK EXPERIENCE") < text.indexOf("PROFESSIONAL SUMMARY"))
    }

    @Test fun designControlsAndSkillRatings() {
        assertTrue(CV_FONTS.containsAll(listOf("Sans", "Serif", "Mono")))
        assertEquals(0xFF1E3A5F.toInt(), cvAccentArgb("Navy"))
        assertEquals(CV_ACCENTS[0].second, cvAccentArgb("unknown"))
        assertEquals(listOf("SEO", "Meta Ads"), cvSkillList("SEO, Meta Ads, seo"))
        val rated = cv.copy(showSkillRatings = true,
            skillRatings = mapOf("SEO" to 5))
        assertTrue(cvSkillsText(rated).contains("SEO (5/5)"))
        assertTrue(!cvSkillsText(cv).contains("/5)"))
        assertEquals("BA", cvInitials("Bishal Aryal"))
    }

    @Test fun atsSuggestionsAndQuantified() {
        val weak = cv.copy(summary = "short", links = "",
            experience = listOf(CvEntry("e1", "Manager", "Agency",
                "2023 - Present", "", "- Responsible for social media\n- Helped with posts")))
        val r = atsCheck(weak, "social media marketing seo")
        assertEquals(0, r.quantifiedBullets)
        assertEquals(2, r.totalBullets)
        assertTrue(r.suggestions.any { it.contains("Quantify") })
        assertTrue(r.suggestions.any { it.contains("weak phrases") })
        assertTrue(r.checks.all { it.first.isNotBlank() })
        val strong = atsCheck(cv, "social media marketing seo meta ads")
        assertTrue(strong.quantifiedBullets >= 2)
        assertTrue(strong.score > r.score)
        assertTrue(cvQuantifiedPrompt("- Ran ads", "Marketer").contains("[by X%]"))
    }

    @Test fun designFieldsStoreRoundTrip() {
        val designed = cv.copy(
            sectionOrder = listOf("skills", "experience", "summary", "projects",
                "education", "certifications", "languages"),
            fontFamily = "Serif", fontScale = 1.1f, spacing = "Airy",
            accent = "Navy", showPhoto = true, photoUri = "content://photo/1",
            showSkillRatings = true, skillRatings = mapOf("SEO" to 4))
        val decoded = Store.decode(Store.encode(AppData(cvs = listOf(designed))))
        val back = decoded.cvs[0]
        assertEquals("skills", back.sectionOrder[0])
        assertEquals("Serif", back.fontFamily)
        assertEquals(1.1f, back.fontScale, 0.001f)
        assertEquals("Airy", back.spacing)
        assertEquals("Navy", back.accent)
        assertTrue(back.showPhoto)
        assertEquals("content://photo/1", back.photoUri)
        assertEquals(4, back.skillRatings["SEO"])
    }
}
