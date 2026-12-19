package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JobSuiteTest {

    @Test fun interviewSamplesCoverSixRoles() {
        assertEquals(
            listOf("Marketing", "Developer", "Sales", "Designer", "Fresher", "Manager"),
            INTERVIEW_SAMPLES.map { it.role })
        INTERVIEW_SAMPLES.forEach { set ->
            assertTrue(set.role, set.questions.size >= 5)
            set.questions.forEach {
                assertTrue(it.question.isNotBlank())
                assertTrue(it.answer.isNotBlank())
                assertTrue(it.tip.isNotBlank())
            }
        }
        assertEquals("Marketing", interviewSample("unknown").role)
        assertTrue(interviewPrompt("Nurse", "Senior", "ICU role", 10)
            .contains("Nurse"))
    }

    @Test fun trackerStatsFollowUpsAndSorting() {
        val apps = listOf(
            JobApplication("1", "A", "Marketer", "Interview",
                "2026-12-01", "2026-12-10"),
            JobApplication("2", "B", "Designer", "Applied",
                "2026-12-05", "2026-12-20"),
            JobApplication("3", "C", "Sales", "Rejected",
                "2026-11-01", "2026-11-05"),
            JobApplication("4", "D", "Dev", "Wishlist"))
        val stats = trackerStats(apps, today = "2026-12-15")
        assertEquals(4, stats.total)
        assertEquals(3, stats.active)
        assertEquals(1, stats.interviews)
        assertEquals(1, stats.followUpsDue) // only #1; rejected never due
        assertEquals(33, stats.responseRate) // 1 of 3 applied responded
        assertEquals("1", sortedApplications(apps).first().id)
        assertTrue(isFollowUpDue(apps[0], "2026-12-15"))
        assertTrue(!isFollowUpDue(apps[2], "2026-12-15"))
    }

    @Test fun trackerSamplesAndTemplates() {
        val samples = sampleApplications()
        assertTrue(samples.size >= 3)
        assertTrue(samples.all { it.company.startsWith("Sample:") })
        assertTrue(samples.all { it.status in JOB_STATUSES })
        assertTrue(TRACKER_TEMPLATES.size >= 3)
        TRACKER_TEMPLATES.forEach { (_, tpl) ->
            assertTrue(tpl.status in JOB_STATUSES)
            assertTrue(parseIso(tpl.followUpDate) != null)
        }
    }

    @Test fun trackerStoreRoundTripAndOldDefaults() {
        val app = JobApplication("a1", "Agency", "Marketer", "Interview",
            "2026-12-01", "2026-12-10", "Dubai", "AED 7,000",
            "https://example.com/job", "Round 2", 1L, 2L)
        val decoded = Store.decode(Store.encode(AppData(jobApplications = listOf(app))))
        assertEquals(1, decoded.jobApplications.size)
        assertEquals("Agency", decoded.jobApplications[0].company)
        assertEquals("2026-12-10", decoded.jobApplications[0].followUpDate)
        val backup = Store.backupDecode(
            Store.backupEncode(AppData(jobApplications = listOf(app)), "x", 1L))
        assertEquals(1, backup?.jobApplications?.size)
        val old = Store.decode(JSONObject("""{"brands":[],"apiKeys":{}}"""))
        assertTrue(old.jobApplications.isEmpty())
    }

    @Test fun linkedInSamplesAndBuilder() {
        assertTrue(LINKEDIN_SAMPLES.size >= 6)
        LINKEDIN_SAMPLES.forEach {
            assertTrue(it.role, it.headline.length <= 220)
            assertTrue(it.summary.isNotBlank())
        }
        val headlines = buildHeadlines("Digital Marketer", "SEO, Meta Ads, Canva",
            "Grew engagement 40%")
        assertEquals(3, headlines.size)
        headlines.forEach { assertTrue(it.length <= 220) }
        assertTrue(headlines[0].contains("Digital Marketer"))
        val summary = buildLinkedInSummary("Marketer", "SEO", "Grew sales", "3")
        assertTrue(summary.contains("3 years"))
        assertTrue(summary.contains("Grew sales"))
    }

    @Test fun resignationTemplatesFill() {
        assertEquals(listOf("formal", "short", "grateful", "immediate"),
            RESIGNATION_TEMPLATES.map { it.id })
        val filled = fillResignation(RESIGNATION_TEMPLATES[0], "Bishal",
            "Ms. Sara", "Agency", "Marketer", "31 January 2027")
        assertTrue(filled.contains("Bishal"))
        assertTrue(filled.contains("Ms. Sara"))
        assertTrue(filled.contains("31 January 2027"))
        assertTrue(!filled.contains("[Manager Name]"))
        // Blank fields keep placeholders instead of inventing.
        assertTrue(fillResignation(RESIGNATION_TEMPLATES[1],
            "", "", "", "", "").contains("[Your Name]"))
    }

    @Test fun salaryComparisonAndRange() {
        val cmp = compareOffers(
            OfferBreakdown(60000.0, 5000.0, 5000.0, 0.0),
            OfferBreakdown(75000.0, 7500.0, 6000.0, 3000.0, 1500.0))
        assertEquals(70000.0, cmp.current.total, 0.01)
        assertEquals(90000.0, cmp.offer.total, 0.01)
        assertEquals(20000.0, cmp.diff, 0.01)
        assertTrue(cmp.diffPercent > 28.0)
        assertTrue(cmp.verdict.contains("Strong"))
        val (target, ask) = negotiationRange(70000.0, 20.0)
        assertEquals(84000.0, target, 0.01)
        assertTrue(ask > target)
        assertTrue(NEGOTIATION_SCRIPTS.size >= 5)
        NEGOTIATION_SCRIPTS.forEach { assertTrue(it.script.isNotBlank()) }
        assertEquals(1234.0, parseMoney("1,234"), 0.01)
    }

    @Test fun noticePeriodMath() {
        // 2026-12-19 is a Saturday; +30 days = 2027-01-18.
        val r = noticePeriod(LocalDate.of(2026, 12, 19), 30, "Days",
            monthlySalary = 6000.0, shortfallDays = 10)
        assertEquals(LocalDate.of(2027, 1, 18), r.lastWorkingDay)
        assertEquals(30L, r.calendarDays)
        assertTrue(r.workingDays in 20..22)
        assertEquals(2000.0, r.buyoutAmount, 0.01)
        val m = noticePeriod(LocalDate.of(2026, 12, 19), 1, "Months")
        assertEquals(LocalDate.of(2027, 1, 19), m.lastWorkingDay)
        val w = noticePeriod(LocalDate.of(2026, 12, 19), 2, "Weeks")
        assertEquals(LocalDate.of(2027, 1, 2), w.lastWorkingDay)
    }

    @Test fun experienceMergesOverlapsAndFindsGaps() {
        val r = calculateExperience(
            """
            Manager, 2023-01 to 2024-12
            Executive, 2022-01 to 2023-06
            Intern, 2020-01 to 2020-12
            """.trimIndent(), today = LocalDate.of(2026, 12, 19))
        // 2022-01..2024-12 = 36 merged + 2020 = 12 -> 48 months, no double count.
        assertEquals(48L, r.totalMonths)
        assertEquals("4 years", r.summary)
        assertEquals(1, r.gaps.size)
        assertTrue(r.errors.isEmpty())
        val present = calculateExperience("Dev, 2026-10 to Present",
            today = LocalDate.of(2026, 12, 19))
        assertEquals(3L, present.totalMonths) // Oct, Nov, Dec inclusive
        val named = calculateExperience("Dev, Mar 2022 to Jun 2024",
            today = LocalDate.of(2026, 12, 19))
        assertEquals(28L, named.totalMonths)
        val bad = calculateExperience("not a job line",
            today = LocalDate.of(2026, 12, 19))
        assertEquals(1, bad.errors.size)
        assertTrue(calculateExperience(EXPERIENCE_SAMPLE).totalMonths > 0)
    }

    @Test fun registryHasAllJobTools() {
        val job = ToolRegistry.filter { it.category == "Job" }.map { it.id }
        assertEquals(
            listOf("cv", "cover", "interview", "job-tracker", "linkedin",
                "resignation", "salary", "notice-period", "experience", "jd-matcher", "portfolio-page", "reference-letter", "thank-you-email", "follow-up-email", "skill-gap", "salary-slip", "experience-letter", "internship-application", "remote-toolkit"), job)
        assertEquals(ToolRegistry.size, ToolRegistry.map { it.id }.distinct().size)
    }
}
