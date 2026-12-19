package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

class Change18Test {
    private fun close(expected: Double, actual: Double, tol: Double = 0.01) =
        assertTrue("expected $expected got $actual", abs(expected - actual) <= tol)

    @Test fun registryHas35Change18ToolsNoDuplicates() {
        val ids = ToolRegistry.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        val expected = mapOf(
            "funnel-builder" to "Marketing", "ad-budget" to "Marketing",
            "roas-cpa" to "Marketing", "persona-builder" to "Marketing",
            "content-pillars" to "Marketing", "ab-test" to "Marketing",
            "email-subject" to "Marketing", "utm-campaigns" to "Marketing",
            "review-reply" to "Marketing", "offer-page" to "Marketing",
            "carousel-maker" to "Social Media", "reel-cover" to "Social Media",
            "bio-generator" to "Social Media", "first-comment" to "Social Media",
            "repost-reminder" to "Social Media", "engagement-calc" to "Social Media",
            "best-time-planner" to "Social Media", "story-ideas" to "Social Media",
            "giveaway-picker" to "Social Media", "link-in-bio" to "Social Media",
            "jd-matcher" to "Job", "portfolio-page" to "Job",
            "reference-letter" to "Job", "thank-you-email" to "Job",
            "follow-up-email" to "Job", "skill-gap" to "Job",
            "salary-slip" to "Job", "experience-letter" to "Job",
            "internship-application" to "Job", "remote-toolkit" to "Job",
            "meeting-tasks" to "Productivity", "decision-maker" to "Productivity",
            "habit-tracker" to "Productivity", "expense-tracker" to "Productivity",
            "pomodoro" to "Productivity")
        assertEquals(35, expected.size)
        expected.forEach { (id, cat) ->
            val tool = toolById(id)
            assertNotNull(id, tool)
            assertEquals(id, cat, tool?.category)
            assertEquals(id, favouriteToolIdFor(Sub.ExtraTool(id), Tab.Home))
        }
        assertTrue(ToolRegistry.all { it.category in TOOL_CATEGORIES })
        // Extensions, not duplicates of existing tools.
        assertEquals(1, ids.count { it == "utm" })
        assertEquals(1, ids.count { it == "utm-campaigns" })
        assertEquals(1, ids.count { it == "repurpose" })
        assertEquals(1, ids.count { it == "repost-reminder" })
        assertEquals(1, ids.count { it == "calendar" })
        assertEquals(1, ids.count { it == "best-time-planner" })
    }

    @Test fun funnelMath() {
        val r = funnelCalc(10000.0, 600.0, 250.0, 60.0, 2500.0, 100.0)
        close(6.0, r.stepRates[0]); close(41.67, r.stepRates[1], 0.1)
        close(24.0, r.stepRates[2]); close(0.6, r.overallRate)
        close(150000.0, r.revenue); close(15.0, r.revenuePerVisitor)
        close(16667.0, r.visitorsForTarget)
        assertTrue(r.weakestStep.startsWith("Visitors"))
        assertTrue(funnelText(r, "Rs ").contains("Overall"))
    }

    @Test fun adBudgetPlanner() {
        val split = parseChannelSplit("Meta Ads 50, Google 30, TikTok 20")
        assertEquals(3, split.size)
        val r = adBudgetCalc(30000.0, 30, "Meta Ads 50, Google 30, TikTok 20",
            25.0, 10.0, 20.0, 2500.0)
        close(1000.0, r.daily)
        close(15000.0, r.channels[0].amount); close(500.0, r.channels[0].daily)
        close(1200.0, r.estClicks); close(120.0, r.estLeads); close(24.0, r.estSales)
        close(60000.0, r.estRevenue); close(2.0, r.estRoas); close(1250.0, r.estCpa)
        // Shares normalise even if they do not add to 100.
        val r2 = adBudgetCalc(1000.0, 10, "A 1, B 1", 0.0, 0.0, 0.0, 0.0)
        close(500.0, r2.channels[0].amount)
    }

    @Test fun roasCpaMath() {
        val r = roasCpaCalc(10000.0, 35000.0, 50.0, 800.0, 40000.0, 40.0)
        close(3.5, r.roas); close(200.0, r.cpa); close(12.5, r.cpc)
        close(250.0, r.cpm); close(2.0, r.ctr); close(6.25, r.cvr)
        close(25000.0, r.profit); close(2.5, r.breakEvenRoas)
        assertTrue(r.verdict.contains("Profitable"))
        val losing = roasCpaCalc(10000.0, 15000.0, 10.0, 0.0, 0.0, 40.0)
        assertTrue(losing.verdict.contains("Below break-even"))
    }

    @Test fun abTestStats() {
        close(0.5, normalCdf(0.0), 0.001)
        close(0.975, normalCdf(1.96), 0.001)
        val clear = abTestCalc(1200, 84, 1150, 104)
        close(7.0, clear.rateA, 0.1); close(9.04, clear.rateB, 0.1)
        assertTrue(clear.liftPct > 25)
        assertTrue(clear.confidencePct > 80)
        val huge = abTestCalc(10000, 500, 10000, 700)
        assertTrue(huge.winner.startsWith("B wins"))
        val none = abTestCalc(100, 5, 100, 6)
        assertTrue(none.winner.contains("No clear winner"))
        assertTrue(clear.neededPerVariant > 0)
    }

    @Test fun emailSubjectScoring() {
        val spam = scoreSubject("FREE MONEY!!! Act now winner")
        val good = scoreSubject("[Name], 5 ways to grow your shop")
        assertTrue(good.score > spam.score)
        assertTrue(spam.tips.any { it.contains("Spam") || it.contains("CAPS") })
        assertTrue(good.score in 0..100)
    }

    @Test fun utmCampaignManagerExtendsUtm() {
        assertEquals("dashain-offer-2026", utmSlug("Dashain Offer 2026"))
        val matrix = utmCampaignMatrix("shop.com", "Dashain Offer",
            listOf("Instagram", "Facebook"), listOf("social", "cpc"), "reel 1")
        assertEquals(4, matrix.size)
        assertTrue(matrix.all { it.url.contains("utm_campaign=dashain-offer") })
        assertTrue(matrix[0].url.startsWith("https://shop.com?"))
        assertEquals("dashain-offer", utmCampaignOf(matrix[0].url))
        val grouped = groupUtmByCampaign(matrix.mapIndexed { i, l -> l.copy(id = "$i") } +
            UtmLink("x", "old", "https://a.com", 0))
        assertEquals(4, grouped["dashain-offer"]?.size)
        assertEquals(1, grouped["(no campaign)"]?.size)
    }

    @Test fun engagementMath() {
        val r = engagementCalc(450.0, 38.0, 22.0, 61.0, 12000.0, 9500.0, 3.0)
        close(571.0, r.total); close(4.76, r.rateByFollowers, 0.1)
        close(6.01, r.rateByReach, 0.1)
        assertTrue(r.label.startsWith("Excellent") || r.label.startsWith("Good"))
        close(0.0, r.neededForTarget)
        val low = engagementCalc(10.0, 0.0, 0.0, 0.0, 10000.0, 0.0, 3.0)
        assertTrue(low.label.startsWith("Low"))
        close(290.0, low.neededForTarget)
    }

    @Test fun carouselSplitAndStyles() {
        val slides = splitCarousel("Hook title\nswipe\n\n1. First point\nbody here\n\nCTA\ncomment GUIDE")
        assertEquals(3, slides.size)
        assertEquals("Hook title", slides[0].title)
        assertEquals("First point", slides[1].title)
        assertEquals("body here", slides[1].body)
        assertTrue(CAROUSEL_STYLES.size >= 4)
    }

    @Test fun bestTimeWeekPlan() {
        val from = LocalDate.of(2026, 12, 21) // Monday
        val plan = bestTimeWeekPlan("Instagram", 4, from)
        assertEquals(4, plan.size)
        assertEquals(from, plan[0].date)
        assertTrue(plan.all { it.platform == "Instagram" })
        assertTrue(plan.all { it.timeLabel in bestTimes("Instagram") })
        assertEquals(7, bestTimeWeekPlan("TikTok", 9, from).size) // clamped
        assertEquals(1, bestTimeWeekPlan("TikTok", 0, from).size)
    }

    @Test fun repostReminderDates() {
        val today = LocalDate.of(2026, 12, 19)
        assertEquals("Due today", repostStatus("2026-12-19", today))
        assertEquals("Due tomorrow", repostStatus("2026-12-20", today))
        assertEquals("Due 3 days ago", repostStatus("2026-12-16", today))
        assertEquals("2027-02-17", suggestedRepostDate("2026-12-19", 60))
    }

    @Test fun giveawayPickerFairAndSeeded() {
        val entrants = parseEntrants("@a\n@b\n@A\n@c, @d", "@d")
        assertEquals(listOf("@a", "@b", "@c"), entrants)
        val tickets = parseEntrants("@a\n@a\n@b", "", duplicatesCountAsTickets = true)
        assertEquals(3, tickets.size)
        val pool = (1..20).map { "@user$it" }
        val r1 = pickGiveaway(pool, 2, 3, 42L)
        val r2 = pickGiveaway(pool, 2, 3, 42L)
        assertEquals(r1, r2) // reproducible
        assertEquals(2, r1.winners.size); assertEquals(3, r1.backups.size)
        assertTrue((r1.winners + r1.backups).distinct().size == 5)
        assertEquals(20, r1.entrantCount)
        val capped = pickGiveaway(pool.take(2), 5, 5, 1L)
        assertEquals(2, capped.winners.size); assertEquals(0, capped.backups.size)
    }

    @Test fun htmlPagesEscapeAndBuild() {
        val links = parseLinkLines("Shop | shop.com\nhttps://instagram.com/x")
        assertEquals("Shop" to "https://shop.com", links[0])
        assertEquals("instagram.com", links[1].first)
        val bio = linkInBioHtml("<Bishal>", "Marketer & creator", links)
        assertTrue(bio.contains("&lt;Bishal&gt;"))
        assertTrue(bio.contains("Marketer &amp; creator"))
        assertTrue(bio.startsWith("<!DOCTYPE html>"))
        val portfolio = portfolioHtml("Bishal", "Digital Marketer", "About",
            listOf("Meta Ads", "SEO"), listOf("Shop growth" to "2k to 40k"), links, dark = true)
        assertTrue(portfolio.contains("Meta Ads"))
        assertTrue(portfolio.contains("#111111"))
        assertTrue(portfolio.contains("Shop growth"))
    }

    @Test fun jdMatcherDeep() {
        val cv = "Digital Marketer with Meta Ads, SEO and content writing. " +
            "Grew Instagram to 40k. Weekly analytics reporting."
        val jd = "Digital Marketer (2+ years experience)\n" +
            "Must have: Meta Ads and Google Ads experience.\n" +
            "Required: SEO, content writing, analytics reporting."
        val r = jdMatch(cv, jd)
        assertTrue(r.score in 1..100)
        assertTrue(r.matched.any { it.contains("meta") })
        assertEquals(2, r.yearsRequired)
        assertEquals("Mid-level", r.seniority)
        assertTrue(r.mustHaves.isNotEmpty())
        assertTrue(jdMatchText(r).contains("Match score"))
        val senior = jdMatch(cv, "Senior Marketing Manager, 6 years, lead a team")
        assertEquals("Senior", senior.seniority)
    }

    @Test fun skillGapPlan() {
        val r = skillGap("Meta Ads, Canva", "Meta Ads, SEO, GA4, Email Marketing", 7.0)
        assertEquals(listOf("Meta Ads"), r.have)
        assertEquals(3, r.gap.size)
        close(25.0, r.coveragePct)
        assertTrue(r.weeks > 0)
        assertEquals(3, r.plan.size)
        val done = skillGap("SEO, GA4", "SEO, GA4", 5.0)
        assertTrue(done.gap.isEmpty())
        assertTrue(skillGapText(done).contains("No gap"))
    }

    @Test fun salarySlipAnalyzer() {
        val r = parseSalarySlip(
            "Basic salary 40000\nHouse rent 8000\nTransport 3000\n" +
            "Provident fund 4000\nIncome tax 2500\nNet salary 44500")
        close(51000.0, r.gross); close(6500.0, r.totalDeductions)
        close(44500.0, r.net); close(12.7, r.deductionPct, 0.1)
        assertEquals(3, r.earnings.size); assertEquals(2, r.deductions.size)
        val mismatch = parseSalarySlip("Basic 40000\nTax 2000\nNet 30000")
        assertTrue(mismatch.notes.any { it.contains("differs") })
        assertTrue(salarySlipText(r, "Rs ").contains("Net (calculated)"))
    }

    @Test fun remoteTimezonePlanner() {
        val date = LocalDate.of(2026, 12, 21)
        // Kathmandu 10:00 = New York 23:15 previous day (EST, UTC-5; KTM UTC+5:45).
        val converted = convertZoneTime(date, LocalTime.of(10, 0),
            "Asia/Kathmandu", "America/New_York")
        assertEquals(LocalTime.of(23, 15), converted.toLocalTime())
        assertEquals(date.minusDays(1), converted.toLocalDate())
        assertEquals("UTC+5:45", zoneOffsetLabel("Asia/Kathmandu",
            java.time.ZonedDateTime.of(date, LocalTime.NOON, java.time.ZoneId.of("Asia/Kathmandu"))))
        // Dubai <-> Kathmandu overlap exists; Kathmandu <-> New York 9-5 does not.
        assertNotNull(workOverlap("Asia/Kathmandu", "Asia/Dubai", date))
        assertNull(workOverlap("Asia/Kathmandu", "America/New_York", date))
        val text = remoteToolkitText("Asia/Kathmandu", "Asia/Dubai", date, LocalTime.of(10, 0))
        assertTrue(text.contains("overlap"))
    }

    @Test fun meetingNotesParsing() {
        val parsed = parseMeetingNotes(
            "Decision: launch on 1 October.\n" +
            "TODO: prepare ad creatives by Friday\n" +
            "Sita: send price list to the client by tomorrow\n" +
            "- [ ] Book the photoshoot\n" +
            "Agreed: weekly report every Monday.\nRandom chat line")
        assertEquals(3, parsed.tasks.size)
        assertEquals(2, parsed.decisions.size)
        assertEquals("Sita", parsed.tasks[1].owner)
        assertEquals("Friday", parsed.tasks[0].due)
        assertEquals("Tomorrow", parsed.tasks[1].due)
    }

    @Test fun decisionMakerScoring() {
        val ranked = scoreDecision(
            "Freelance: income=7, freedom=9, risk=4\nJob: income=8, freedom=5, risk=8",
            "income=2, freedom=1, risk=1")
        assertEquals(2, ranked.size)
        // Freelance (14+9+4)/4=6.75, Job (16+5+8)/4=7.25
        assertEquals("Job", ranked[0].name)
        close(7.25, ranked[0].score)
        assertEquals(pickDecision(listOf("A", "B", "C"), 7L),
            pickDecision(listOf("A", "B", "C"), 7L))
        assertNull(pickDecision(emptyList(), 1L))
    }

    @Test fun habitStreaks() {
        val today = LocalDate.of(2026, 12, 19) // Saturday
        val habit = HabitItem("h1", "Post", 5,
            listOf("2026-12-17", "2026-12-18", "2026-12-19"))
        assertEquals(3, habitStreak(habit.doneDates, today))
        assertEquals(2, habitStreak(listOf("2026-12-17", "2026-12-18"), today))
        assertEquals(0, habitStreak(listOf("2026-12-10"), today))
        assertTrue(habitWeekCount(habit.doneDates, today) in 1..3)
        val toggled = toggleHabitDay(habit, "2026-12-19")
        assertFalse("2026-12-19" in toggled.doneDates)
        assertTrue("2026-12-20" in toggleHabitDay(habit, "2026-12-20").doneDates)
    }

    @Test fun expenseSummaryMath() {
        val today = LocalDate.of(2026, 12, 19)
        val expenses = listOf(
            ExpenseItem("1", "Lunch", 500.0, "Food", "2026-12-19"),
            ExpenseItem("2", "Bus", 100.0, "Transport", "2026-12-18"),
            ExpenseItem("3", "Dinner", 900.0, "Food", "2026-11-30"))
        val s = expenseSummary(expenses, today)
        close(1500.0, s.total); close(600.0, s.thisMonth)
        assertEquals("Food", s.byCategory[0].first)
        close(1400.0, s.byCategory[0].second)
        close(600.0 / 19, s.dailyAverage, 0.1)
    }

    @Test fun pomodoroLogic() {
        assertEquals("25:00", pomodoroLabel(1500))
        assertEquals("4:05", pomodoroLabel(245))
        assertEquals("0:00", pomodoroLabel(-5))
        assertEquals("Break", pomodoroNextPhase("Focus", 1))
        assertEquals("Long break", pomodoroNextPhase("Focus", 4))
        assertEquals("Focus", pomodoroNextPhase("Break", 1))
    }

    @Test fun promptsAndSamplesExist() {
        listOf("funnel-builder", "persona-builder", "content-pillars", "review-reply",
            "offer-page", "bio-generator", "first-comment", "story-ideas", "jd-matcher",
            "skill-gap", "reference-letter", "thank-you-email", "follow-up-email",
            "experience-letter", "internship-application", "email-subject",
            "meeting-tasks").forEach { id ->
            val prompt = change18Prompt(id, mapOf("product" to "X", "brand" to "X",
                "review" to "Great", "about" to "Me", "post" to "Post", "jd" to "JD",
                "cv" to "CV", "name" to "Name", "role" to "Role", "topic" to "Topic",
                "notes" to "Notes"))
            assertTrue(id, prompt.length > 80)
            assertTrue(id, prompt.contains("Never invent"))
        }
        assertTrue(CHANGE18_SAMPLES.size >= 10)
        assertTrue(CHANGE18_SAMPLES.values.all { it.isNotEmpty() })
    }

    @Test fun trackersPersistInBackupAndOldBackupsDefault() {
        val data = AppData(
            abTests = listOf(AbTestItem("a1", "Headline", "A", "B", 100, 10, 100, 15, "", 5)),
            repostReminders = listOf(RepostReminder("r1", "Best reel", "Instagram",
                "2026-10-01", "2026-12-01", "worked", false, 5)),
            habits = listOf(HabitItem("h1", "Post", 5, listOf("2026-12-19"), 5)),
            expenses = listOf(ExpenseItem("e1", "Lunch", 500.0, "Food", "2026-12-19", "", 5)),
            meetingTasks = listOf(TaskItem("t1", "Send report", "Sita", "Friday", false, "Meeting", 5)),
            pomodoroSessions = 7, pomodoroMinutes = 175)
        val restored = Store.backupDecode(Store.backupEncode(data, "0.10.0", 1L))!!
        assertEquals(data.abTests, restored.abTests)
        assertEquals(data.repostReminders, restored.repostReminders)
        assertEquals(data.habits, restored.habits)
        assertEquals(data.expenses, restored.expenses)
        assertEquals(data.meetingTasks, restored.meetingTasks)
        assertEquals(7, restored.pomodoroSessions)
        assertEquals(175, restored.pomodoroMinutes)
        // Old backup without the new fields decodes with defaults.
        val old = Store.backupDecode("""{"brands":[],"apiKeys":{}}""")!!
        assertTrue(old.abTests.isEmpty() && old.habits.isEmpty() &&
            old.expenses.isEmpty() && old.meetingTasks.isEmpty() &&
            old.repostReminders.isEmpty())
        assertEquals(0, old.pomodoroSessions)
    }
}
