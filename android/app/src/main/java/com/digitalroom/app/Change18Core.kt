package com.digitalroom.app

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt
import kotlin.random.Random

// =====================================================================
// Change #18 core — pure logic for the 35 new tools (Marketing 10,
// Social Media 10, Job 10, Productivity 5). Calculators/planners run
// fully on-device; AI tools build prompts for the user's default
// provider. No duplicates: UTM Campaign Manager extends the existing
// UTM + QR builder (buildUtmUrl / AppData.utmLinks), Repost Reminder is
// a reshare tracker (Repurpose converts formats), Best Time Planner is
// a weekly planning view built on Calendar's bestTimes() guidance, and
// calculators reuse fmtNum / parseMoney / slugify from earlier changes.
// =====================================================================

fun num18(raw: String): Double =
    raw.replace(",", "").trim().toDoubleOrNull() ?: 0.0

fun pct18(part: Double, whole: Double): Double =
    if (whole <= 0) 0.0 else part * 100.0 / whole

// ---------- Funnel Builder ----------
data class FunnelStage(val name: String, val count: Double)
data class FunnelResult(
    val stages: List<FunnelStage>, val stepRates: List<Double>,
    val overallRate: Double, val revenue: Double, val revenuePerVisitor: Double,
    val visitorsForTarget: Double, val weakestStep: String
)

fun funnelCalc(visitors: Double, leads: Double, qualified: Double, customers: Double,
               avgValue: Double, targetCustomers: Double): FunnelResult {
    val stages = listOf(FunnelStage("Visitors", visitors), FunnelStage("Leads", leads),
        FunnelStage("Qualified", qualified), FunnelStage("Customers", customers))
    val steps = stages.zipWithNext { a, b -> pct18(b.count, a.count) }
    val overall = pct18(customers, visitors)
    val weakest = if (steps.isEmpty()) "" else {
        val i = steps.indices.minByOrNull { steps[it] } ?: 0
        "${stages[i].name} → ${stages[i + 1].name} (${fmtNum(steps[i], 1)}%)"
    }
    return FunnelResult(stages, steps, overall, customers * avgValue,
        if (visitors > 0) customers * avgValue / visitors else 0.0,
        if (overall > 0 && targetCustomers > 0) ceil(targetCustomers * 100.0 / overall) else 0.0,
        weakest)
}

fun funnelText(r: FunnelResult, currency: String = ""): String = buildString {
    r.stages.forEachIndexed { i, s ->
        appendLine("${s.name}: ${fmtNum(s.count, 0)}" +
            if (i > 0) "  (${fmtNum(r.stepRates[i - 1], 1)}% of previous)" else "")
    }
    appendLine("Overall visitor → customer: ${fmtNum(r.overallRate, 2)}%")
    appendLine("Weakest step: ${r.weakestStep.ifBlank { "—" }}")
    if (r.revenue > 0) {
        appendLine("Revenue: $currency${fmtNum(r.revenue, 0)}")
        appendLine("Revenue per visitor: $currency${fmtNum(r.revenuePerVisitor, 2)}")
    }
    if (r.visitorsForTarget > 0)
        appendLine("Visitors needed for your customer target at this rate: ${fmtNum(r.visitorsForTarget, 0)}")
}.trim()

// ---------- Ad Budget Planner ----------
data class ChannelPlan(val channel: String, val sharePct: Double, val amount: Double,
                       val daily: Double)
data class AdBudgetResult(
    val total: Double, val daily: Double, val channels: List<ChannelPlan>,
    val estClicks: Double, val estLeads: Double, val estSales: Double,
    val estRevenue: Double, val estRoas: Double, val estCpa: Double
)

/** Split lines like "Meta Ads 50, Google 30, TikTok 20" (shares normalised). */
fun parseChannelSplit(raw: String): List<Pair<String, Double>> =
    raw.split(',', '\n', ';').mapNotNull { part ->
        val m = Regex("^\\s*(.+?)\\s*[:=]?\\s*(\\d+(?:\\.\\d+)?)\\s*%?\\s*$").find(part.trim())
            ?: return@mapNotNull null
        val name = m.groupValues[1].trim().trimEnd(':', '=').trim()
        val share = m.groupValues[2].toDoubleOrNull() ?: return@mapNotNull null
        if (name.isBlank() || share <= 0) null else name to share
    }

fun adBudgetCalc(total: Double, days: Int, splitRaw: String, cpc: Double,
                 leadRatePct: Double, closeRatePct: Double, avgValue: Double): AdBudgetResult {
    val d = max(1, days)
    val split = parseChannelSplit(splitRaw).ifEmpty { listOf("Ads" to 100.0) }
    val shareSum = split.sumOf { it.second }.takeIf { it > 0 } ?: 100.0
    val channels = split.map { (name, share) ->
        val amount = total * share / shareSum
        ChannelPlan(name, share * 100.0 / shareSum, amount, amount / d)
    }
    val clicks = if (cpc > 0) total / cpc else 0.0
    val leads = clicks * leadRatePct / 100.0
    val sales = leads * closeRatePct / 100.0
    val revenue = sales * avgValue
    return AdBudgetResult(total, total / d, channels, clicks, leads, sales, revenue,
        if (total > 0) revenue / total else 0.0,
        if (sales > 0) total / sales else 0.0)
}

fun adBudgetText(r: AdBudgetResult, days: Int, currency: String = ""): String = buildString {
    appendLine("Total budget: $currency${fmtNum(r.total, 0)} over $days days " +
        "($currency${fmtNum(r.daily, 0)}/day)")
    r.channels.forEach {
        appendLine("• ${it.channel}: ${fmtNum(it.sharePct, 0)}% = $currency${fmtNum(it.amount, 0)} " +
            "($currency${fmtNum(it.daily, 0)}/day)")
    }
    if (r.estClicks > 0) {
        appendLine("Estimated clicks: ${fmtNum(r.estClicks, 0)}")
        appendLine("Estimated leads: ${fmtNum(r.estLeads, 0)}")
        appendLine("Estimated sales: ${fmtNum(r.estSales, 1)}")
        if (r.estRevenue > 0) {
            appendLine("Estimated revenue: $currency${fmtNum(r.estRevenue, 0)}")
            appendLine("Estimated ROAS: ${fmtNum(r.estRoas, 2)}x · CPA: $currency${fmtNum(r.estCpa, 0)}")
        }
        appendLine("Estimates use your CPC / conversion inputs — real results vary.")
    }
}.trim()

// ---------- ROAS / CPA Calculator ----------
data class RoasResult(
    val roas: Double, val cpa: Double, val cpc: Double, val cpm: Double,
    val ctr: Double, val cvr: Double, val profit: Double,
    val breakEvenRoas: Double, val verdict: String
)

fun roasCpaCalc(spend: Double, revenue: Double, conversions: Double, clicks: Double,
                impressions: Double, marginPct: Double): RoasResult {
    val roas = if (spend > 0) revenue / spend else 0.0
    val breakEven = if (marginPct in 0.1..100.0) 100.0 / marginPct else 0.0
    val verdict = when {
        spend <= 0 -> "Enter ad spend to see the verdict."
        breakEven > 0 && roas >= breakEven -> "Profitable at your margin (ROAS above break-even ${fmtNum(breakEven, 2)}x)."
        breakEven > 0 -> "Below break-even ${fmtNum(breakEven, 2)}x at your margin — likely losing money."
        roas >= 3 -> "Strong ROAS (3x+). Check margin before scaling."
        roas >= 1 -> "Revenue covers spend, but profit depends on your margin."
        else -> "Revenue is below ad spend."
    }
    return RoasResult(roas,
        if (conversions > 0) spend / conversions else 0.0,
        if (clicks > 0) spend / clicks else 0.0,
        if (impressions > 0) spend * 1000.0 / impressions else 0.0,
        pct18(clicks, impressions), pct18(conversions, clicks),
        revenue - spend, breakEven, verdict)
}

fun roasText(r: RoasResult, currency: String = ""): String = buildString {
    appendLine("ROAS: ${fmtNum(r.roas, 2)}x")
    if (r.cpa > 0) appendLine("CPA (cost per conversion): $currency${fmtNum(r.cpa, 2)}")
    if (r.cpc > 0) appendLine("CPC: $currency${fmtNum(r.cpc, 2)}")
    if (r.cpm > 0) appendLine("CPM: $currency${fmtNum(r.cpm, 2)}")
    if (r.ctr > 0) appendLine("CTR: ${fmtNum(r.ctr, 2)}%")
    if (r.cvr > 0) appendLine("Click → conversion: ${fmtNum(r.cvr, 2)}%")
    appendLine("Revenue − spend: $currency${fmtNum(r.profit, 0)}")
    if (r.breakEvenRoas > 0) appendLine("Break-even ROAS at your margin: ${fmtNum(r.breakEvenRoas, 2)}x")
    appendLine(r.verdict)
}.trim()

// ---------- A/B Test Tracker (two-proportion z-test) ----------
data class AbResult(
    val rateA: Double, val rateB: Double, val liftPct: Double,
    val z: Double, val confidencePct: Double, val winner: String,
    val neededPerVariant: Int
)

/** Standard normal CDF via erf approximation (Abramowitz–Stegun 7.1.26). */
fun normalCdf(x: Double): Double {
    val t = 1.0 / (1.0 + 0.2316419 * abs(x))
    val poly = t * (0.319381530 + t * (-0.356563782 + t * (1.781477937 +
        t * (-1.821255978 + t * 1.330274429))))
    val cdf = 1.0 - exp(-x * x / 2.0) / sqrt(2.0 * Math.PI) * poly
    return if (x >= 0) cdf else 1.0 - cdf
}

fun abTestCalc(visitorsA: Int, conversionsA: Int, visitorsB: Int, conversionsB: Int): AbResult {
    val rateA = if (visitorsA > 0) conversionsA.toDouble() / visitorsA else 0.0
    val rateB = if (visitorsB > 0) conversionsB.toDouble() / visitorsB else 0.0
    val pooled = if (visitorsA + visitorsB > 0)
        (conversionsA + conversionsB).toDouble() / (visitorsA + visitorsB) else 0.0
    val se = if (visitorsA > 0 && visitorsB > 0 && pooled in 0.0001..0.9999)
        sqrt(pooled * (1 - pooled) * (1.0 / visitorsA + 1.0 / visitorsB)) else 0.0
    val z = if (se > 0) (rateB - rateA) / se else 0.0
    val confidence = (2 * normalCdf(abs(z)) - 1) * 100.0
    val lift = if (rateA > 0) (rateB - rateA) * 100.0 / rateA else 0.0
    val winner = when {
        visitorsA == 0 || visitorsB == 0 -> "Add visitors for both variants."
        confidence >= 95 && rateB > rateA -> "B wins (95%+ confidence)."
        confidence >= 95 && rateA > rateB -> "A wins (95%+ confidence)."
        confidence >= 80 -> "Leaning ${if (rateB > rateA) "B" else "A"}, not conclusive yet."
        else -> "No clear winner yet — keep collecting data."
    }
    // Rough per-variant sample to detect a 20% relative lift at 95%/80% power.
    val p1 = max(rateA, 0.001); val p2 = p1 * 1.2
    val needed = ceil(2 * 7.84 * p1 * (1 - p1) / max(0.0000001, (p2 - p1) * (p2 - p1))).toInt()
    return AbResult(rateA * 100, rateB * 100, lift, z, confidence, winner, needed)
}

fun abText(item: AbTestItem): String {
    val r = abTestCalc(item.visitorsA, item.conversionsA, item.visitorsB, item.conversionsB)
    return buildString {
        appendLine("${item.variantA}: ${item.conversionsA}/${item.visitorsA} = ${fmtNum(r.rateA, 2)}%")
        appendLine("${item.variantB}: ${item.conversionsB}/${item.visitorsB} = ${fmtNum(r.rateB, 2)}%")
        appendLine("Lift of B vs A: ${if (r.liftPct >= 0) "+" else ""}${fmtNum(r.liftPct, 1)}%")
        appendLine("Confidence: ${fmtNum(r.confidencePct, 0)}% (z = ${fmtNum(r.z, 2)})")
        appendLine(r.winner)
        appendLine("To detect a 20% lift you need roughly ${r.neededPerVariant} visitors per variant.")
    }.trim()
}

// ---------- Email Subject Tester (local scoring) ----------
data class SubjectScore(val subject: String, val score: Int, val tips: List<String>)

val SPAM_WORDS = listOf("free money", "guaranteed", "act now", "limited time!!!",
    "winner", "cash prize", "no risk", "100% free", "buy now", "urgent!!!",
    "miracle", "earn money", "work from home", "crypto", "loan approved")

fun scoreSubject(subject: String): SubjectScore {
    val s = subject.trim()
    var score = 70
    val tips = mutableListOf<String>()
    when {
        s.length in 30..50 -> { score += 12; tips += "Good length for mobile inboxes (30–50 chars)." }
        s.length < 15 -> { score -= 10; tips += "Very short — add a specific benefit or curiosity hook." }
        s.length > 65 -> { score -= 12; tips += "Long — it will be cut off on mobile. Aim under 50 chars." }
        else -> tips += "Length is acceptable."
    }
    val words = s.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.size in 4..8) score += 6 else if (words.size > 11) {
        score -= 6; tips += "Many words — trim to the strongest 4–8."
    }
    val caps = s.count { it.isUpperCase() }
    if (caps > s.length / 3 && s.length > 6) {
        score -= 15; tips += "Too much ALL CAPS — looks like spam."
    }
    if (s.count { it == '!' } >= 2) { score -= 8; tips += "Multiple exclamation marks hurt deliverability." }
    if (s.contains('?')) { score += 5; tips += "Question format can lift opens." }
    if (s.any { it.isDigit() }) { score += 5; tips += "A number makes it concrete." }
    if (s.contains("[Name]") || s.contains("{name}", true) || s.contains("{{")) {
        score += 6; tips += "Personalisation token present."
    }
    val lower = s.lowercase(Locale.US)
    SPAM_WORDS.firstOrNull { lower.contains(it) }?.let {
        score -= 18; tips += "Spam-trigger phrase: \"$it\" — remove it."
    }
    if (listOf("you", "your").any { lower.split(Regex("[^a-z]+")).contains(it) }) {
        score += 4; tips += "Speaks to the reader (you/your)."
    }
    return SubjectScore(s, score.coerceIn(0, 100), tips)
}

// ---------- UTM Campaign Manager (extends UTM + QR) ----------
/** Naming-convention slug for utm values: lowercase, hyphens, no spaces. */
fun utmSlug(raw: String): String = slugify(raw.trim()).ifBlank { "" }

/** One tagged link per source × medium for a campaign (matrix builder). */
fun utmCampaignMatrix(base: String, campaign: String, sources: List<String>,
                      mediums: List<String>, content: String = ""): List<UtmLink> {
    val camp = utmSlug(campaign)
    return sources.map { utmSlug(it) }.filter { it.isNotBlank() }.distinct().flatMap { src ->
        mediums.map { utmSlug(it) }.filter { it.isNotBlank() }.distinct().map { med ->
            UtmLink("", "$camp · $src · $med",
                buildUtmUrl(base, src, med, camp, "", utmSlug(content)), 0)
        }
    }.filter { it.url.isNotBlank() }
}

/** Campaign name inside a saved UTM link, or "" if none. */
fun utmCampaignOf(url: String): String =
    Regex("[?&]utm_campaign=([^&]+)").find(url)?.groupValues?.get(1)
        ?.let { java.net.URLDecoder.decode(it, "UTF-8") } ?: ""

fun groupUtmByCampaign(links: List<UtmLink>): Map<String, List<UtmLink>> =
    links.groupBy { utmCampaignOf(it.url).ifBlank { "(no campaign)" } }
        .toSortedMap()

// ---------- Engagement Calculator ----------
data class EngagementResult(
    val total: Double, val rateByFollowers: Double, val rateByReach: Double,
    val label: String, val neededForTarget: Double
)

fun engagementCalc(likes: Double, comments: Double, shares: Double, saves: Double,
                   followers: Double, reach: Double, targetRatePct: Double = 3.0): EngagementResult {
    val total = likes + comments + shares + saves
    val byFollowers = pct18(total, followers)
    val byReach = pct18(total, reach)
    val base = if (byReach > 0) byReach else byFollowers
    val label = when {
        base <= 0 -> "Enter followers or reach to rate this post."
        base < 1 -> "Low — improve hook, first slide/frame and CTA."
        base < 3 -> "Average — solid, test stronger saves/shares prompts."
        base < 6 -> "Good — above typical feed performance."
        else -> "Excellent — repurpose and repost this format."
    }
    val denom = if (reach > 0) reach else followers
    return EngagementResult(total, byFollowers, byReach, label,
        max(0.0, denom * targetRatePct / 100.0 - total))
}

fun engagementText(r: EngagementResult, targetRatePct: Double = 3.0): String = buildString {
    appendLine("Total engagements: ${fmtNum(r.total, 0)}")
    if (r.rateByFollowers > 0) appendLine("Rate by followers: ${fmtNum(r.rateByFollowers, 2)}%")
    if (r.rateByReach > 0) appendLine("Rate by reach: ${fmtNum(r.rateByReach, 2)}%")
    appendLine(r.label)
    if (r.neededForTarget > 0)
        appendLine("Need ${fmtNum(r.neededForTarget, 0)} more engagements to hit ${fmtNum(targetRatePct, 1)}%.")
}.trim()

// ---------- Carousel Maker ----------
data class CarouselSlide(val title: String, val body: String)
data class CarouselStyle(val name: String, val bg: Int, val fg: Int, val accent: Int)

val CAROUSEL_STYLES = listOf(
    CarouselStyle("White minimal", 0xFFFFFFFF.toInt(), 0xFF111111.toInt(), 0xFF111111.toInt()),
    CarouselStyle("Black bold", 0xFF111111.toInt(), 0xFFFFFFFF.toInt(), 0xFFE2FF41.toInt()),
    CarouselStyle("Lime pop", 0xFFE2FF41.toInt(), 0xFF111111.toInt(), 0xFF111111.toInt()),
    CarouselStyle("Soft grey", 0xFFF3F4F6.toInt(), 0xFF111111.toInt(), 0xFF6B7280.toInt()),
    CarouselStyle("Indigo night", 0xFF1E1B4B.toInt(), 0xFFFFFFFF.toInt(), 0xFFE2FF41.toInt())
)

/** Split pasted text into slides: blank-line blocks, first line = title. */
fun splitCarousel(text: String, maxSlides: Int = 10): List<CarouselSlide> {
    val blocks = text.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotBlank() }
    val raw = if (blocks.size >= 2) blocks
        else text.lines().map { it.trim() }.filter { it.isNotBlank() }
    return raw.take(maxSlides).map { block ->
        val lines = block.lines().map { it.trim() }.filter { it.isNotBlank() }
        val first = lines.firstOrNull().orEmpty()
            .replace(Regex("^(slide\\s*)?\\d+[.):-]\\s*", RegexOption.IGNORE_CASE), "")
        CarouselSlide(first, lines.drop(1).joinToString("\n"))
    }.filter { it.title.isNotBlank() }
}

// ---------- Best Time Planner (weekly plan on bestTimes guidance) ----------
data class PlannedSlot(val date: LocalDate, val timeLabel: String, val platform: String,
                       val idea: String)

val CONTENT_IDEA_ROTATION = listOf(
    "Educational tip / how-to", "Behind the scenes", "Product or offer post",
    "Story / customer result", "Question / poll for comments",
    "Reel: hook + quick value", "Carousel: checklist or steps")

/** Next [postsPerWeek] posting slots from [from], spread across the week. */
fun bestTimeWeekPlan(platform: String, postsPerWeek: Int,
                     from: LocalDate = LocalDate.now()): List<PlannedSlot> {
    val n = postsPerWeek.coerceIn(1, 7)
    val times = bestTimes(platform)
    val offsets = when (n) {
        1 -> listOf(1); 2 -> listOf(1, 4); 3 -> listOf(0, 2, 4)
        4 -> listOf(0, 1, 3, 5); 5 -> listOf(0, 1, 2, 3, 4)
        6 -> listOf(0, 1, 2, 3, 4, 5); else -> (0..6).toList()
    }
    return offsets.mapIndexed { i, off ->
        PlannedSlot(from.plusDays(off.toLong()), times[i % times.size], platform,
            CONTENT_IDEA_ROTATION[i % CONTENT_IDEA_ROTATION.size])
    }
}

// ---------- Repost Reminder ----------
fun repostStatus(remindDate: String, today: LocalDate = LocalDate.now()): String {
    val d = parseIso(remindDate) ?: return "No date"
    val days = ChronoUnit.DAYS.between(today, d)
    return when {
        days < 0 -> "Due ${-days} day${if (days == -1L) "" else "s"} ago"
        days == 0L -> "Due today"
        days == 1L -> "Due tomorrow"
        else -> "In $days days"
    }
}

fun suggestedRepostDate(originalDate: String, afterDays: Long): String =
    (parseIso(originalDate) ?: LocalDate.now()).plusDays(afterDays).toString()

// ---------- Giveaway Picker ----------
/** Parse entrants: one per line or comma separated; @handles kept, deduped. */
fun parseEntrants(raw: String, excludeRaw: String = "",
                  duplicatesCountAsTickets: Boolean = false): List<String> {
    val excluded = excludeRaw.split(',', '\n', ';')
        .map { it.trim().lowercase(Locale.US).removePrefix("@") }.filter { it.isNotBlank() }.toSet()
    val entries = raw.split('\n', ',', ';').map { it.trim() }.filter { it.isNotBlank() }
        .filter { it.lowercase(Locale.US).removePrefix("@") !in excluded }
    return if (duplicatesCountAsTickets) entries
        else entries.distinctBy { it.lowercase(Locale.US).removePrefix("@") }
}

data class GiveawayResult(val winners: List<String>, val backups: List<String>,
                          val entrantCount: Int, val seed: Long)

/** Fair seeded draw — same seed + list always gives the same result. */
fun pickGiveaway(entrants: List<String>, winnerCount: Int, backupCount: Int,
                 seed: Long): GiveawayResult {
    val shuffled = entrants.shuffled(Random(seed))
    val w = winnerCount.coerceIn(0, shuffled.size)
    val b = backupCount.coerceIn(0, shuffled.size - w)
    return GiveawayResult(shuffled.take(w), shuffled.drop(w).take(b),
        entrants.distinct().size, seed)
}

// ---------- HTML page builders (Link-in-Bio / Portfolio) ----------
fun htmlEscape(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;")
    .replace(">", "&gt;").replace("\"", "&quot;")

/** "Label | https://…" lines -> link list. Bare URLs get a host label. */
fun parseLinkLines(raw: String): List<Pair<String, String>> =
    raw.lines().mapNotNull { line ->
        val t = line.trim(); if (t.isBlank()) return@mapNotNull null
        val parts = t.split('|', limit = 2).map { it.trim() }
        val urlRaw = if (parts.size == 2) parts[1] else parts[0]
        val url = if (urlRaw.contains("://")) urlRaw else "https://$urlRaw"
        val label = if (parts.size == 2 && parts[0].isNotBlank()) parts[0]
            else urlRaw.removePrefix("https://").removePrefix("http://")
                .removePrefix("www.").substringBefore('/')
        label to url
    }

private fun pageShell(title: String, dark: Boolean, body: String): String {
    val bg = if (dark) "#111111" else "#ffffff"
    val fg = if (dark) "#ffffff" else "#111111"
    val muted = if (dark) "#a3a3a3" else "#6b7280"
    val card = if (dark) "#1c1c1c" else "#f7f7f8"
    val border = if (dark) "#2c2c2c" else "#e5e7eb"
    return """<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${htmlEscape(title)}</title>
<style>
*{box-sizing:border-box}body{margin:0;background:$bg;color:$fg;
font-family:-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;
display:flex;justify-content:center;padding:32px 18px 48px}
main{width:100%;max-width:560px;text-align:center}
.avatar{width:84px;height:84px;border-radius:50%;background:$fg;color:$bg;
display:flex;align-items:center;justify-content:center;font-size:32px;
font-weight:800;margin:0 auto 14px}
h1{font-size:26px;margin:0 0 6px;letter-spacing:-.5px}
.bio{color:$muted;font-size:15px;line-height:1.55;margin:0 auto 22px;max-width:440px}
a.btn{display:block;background:$card;border:1px solid $border;color:$fg;
text-decoration:none;font-weight:600;font-size:16px;padding:16px 20px;
border-radius:999px;margin:0 0 12px}
a.btn:hover{border-color:$fg}
section{text-align:left;margin-top:28px}
h2{font-size:18px;margin:0 0 10px}
.card{background:$card;border:1px solid $border;border-radius:20px;
padding:16px 18px;margin-bottom:12px;text-align:left}
.card b{font-size:16px}.card p{color:$muted;font-size:14px;line-height:1.55;margin:6px 0 0}
.tag{display:inline-block;border:1px solid $border;border-radius:999px;
padding:5px 12px;font-size:13px;margin:0 6px 8px 0;background:$card}
footer{color:$muted;font-size:12px;margin-top:34px}
</style></head><body><main>
$body
<footer>Made with DigiRoom</footer>
</main></body></html>"""
}

fun linkInBioHtml(name: String, bio: String, links: List<Pair<String, String>>,
                  dark: Boolean = false): String {
    val initial = htmlEscape(name.trim().firstOrNull()?.uppercase() ?: "D")
    val buttons = links.joinToString("\n") { (label, url) ->
        """<a class="btn" href="${htmlEscape(url)}" target="_blank" rel="noopener">${htmlEscape(label)}</a>"""
    }
    return pageShell(name.ifBlank { "Links" }, dark, """
<div class="avatar">$initial</div>
<h1>${htmlEscape(name)}</h1>
<p class="bio">${htmlEscape(bio)}</p>
$buttons""".trim())
}

fun portfolioHtml(name: String, role: String, about: String, skills: List<String>,
                  projects: List<Pair<String, String>>,
                  links: List<Pair<String, String>>, dark: Boolean = false): String {
    val initial = htmlEscape(name.trim().firstOrNull()?.uppercase() ?: "P")
    val skillTags = skills.filter { it.isNotBlank() }
        .joinToString("") { """<span class="tag">${htmlEscape(it.trim())}</span>""" }
    val projectCards = projects.filter { it.first.isNotBlank() }.joinToString("\n") { (t, d) ->
        """<div class="card"><b>${htmlEscape(t)}</b><p>${htmlEscape(d)}</p></div>"""
    }
    val buttons = links.joinToString("\n") { (label, url) ->
        """<a class="btn" href="${htmlEscape(url)}" target="_blank" rel="noopener">${htmlEscape(label)}</a>"""
    }
    return pageShell("$name — $role", dark, """
<div class="avatar">$initial</div>
<h1>${htmlEscape(name)}</h1>
<p class="bio"><b>${htmlEscape(role)}</b></p>
<p class="bio">${htmlEscape(about)}</p>
${if (skillTags.isNotBlank()) "<section><h2>Skills</h2>$skillTags</section>" else ""}
${if (projectCards.isNotBlank()) "<section><h2>Projects</h2>$projectCards</section>" else ""}
${if (buttons.isNotBlank()) "<section><h2>Links</h2>$buttons</section>" else ""}""".trim())
}

// ---------- JD Matcher (deep, vs CV text) ----------
data class JdMatchResult(
    val score: Int, val matched: List<String>, val missing: List<String>,
    val mustHaves: List<String>, val mustHaveHit: List<String>,
    val yearsRequired: Int, val seniority: String, val tips: List<String>
)

fun jdMatch(cvText: String, jobDescription: String): JdMatchResult {
    val cv = cvText.lowercase(Locale.US)
    val jd = jobDescription.lowercase(Locale.US)
    val keywords = atsKeywords(jobDescription, 40)
    val matched = keywords.filter { cv.contains(it) }
    val missing = keywords.filter { it !in matched }
    val mustHaves = jobDescription.lines()
        .filter { line ->
            val l = line.lowercase(Locale.US)
            listOf("must", "required", "requirement", "essential", "mandatory")
                .any { l.contains(it) } && line.trim().length in 8..160
        }.map { it.trim().trimStart('-', '•', '*', ' ') }.distinct().take(8)
    val mustHit = mustHaves.filter { line ->
        val words = line.lowercase(Locale.US).split(Regex("[^a-z0-9+#]+"))
            .filter { it.length >= 4 && it !in listOf("must", "required", "have", "with") }
        words.isNotEmpty() && words.count { cv.contains(it) } >= max(1, words.size / 3)
    }
    val years = Regex("(\\d+)\\s*(?:\\+|-|to)?\\s*(?:\\d+\\s*)?(?:years|yrs)")
        .findAll(jd).mapNotNull { it.groupValues[1].toIntOrNull() }.maxOrNull() ?: 0
    val seniority = when {
        listOf("senior", "lead", "manager", "head of").any { jd.contains(it) } || years >= 5 -> "Senior"
        listOf("junior", "entry", "intern", "trainee", "fresher").any { jd.contains(it) } -> "Entry / Junior"
        years >= 2 -> "Mid-level"
        else -> "Not stated"
    }
    val keywordScore = if (keywords.isEmpty()) 0 else matched.size * 70 / keywords.size
    val mustScore = if (mustHaves.isEmpty()) 30 else mustHit.size * 30 / mustHaves.size
    val tips = mutableListOf<String>()
    if (missing.isNotEmpty()) tips += "Missing keywords (add only if true): " +
        missing.take(8).joinToString(", ") + "."
    if (mustHaves.isNotEmpty() && mustHit.size < mustHaves.size)
        tips += "Answer every must-have explicitly in your summary or bullets."
    if (years > 0) tips += "JD asks about $years years — state your real years clearly at the top."
    tips += "Mirror the exact job title from the JD in your CV headline."
    tips += "Quantify 2–3 bullets with numbers that match this JD's goals."
    return JdMatchResult((keywordScore + mustScore).coerceIn(0, 100), matched, missing,
        mustHaves, mustHit, years, seniority, tips)
}

fun jdMatchText(r: JdMatchResult): String = buildString {
    appendLine("Match score: ${r.score}/100 · Level: ${r.seniority}" +
        if (r.yearsRequired > 0) " · Experience asked: ${r.yearsRequired}+ years" else "")
    appendLine("Matched (${r.matched.size}): ${r.matched.take(15).joinToString(", ")}")
    appendLine("Missing (${r.missing.size}): ${r.missing.take(15).joinToString(", ")}")
    if (r.mustHaves.isNotEmpty()) {
        appendLine("Must-haves covered: ${r.mustHaveHit.size}/${r.mustHaves.size}")
        r.mustHaves.forEach { appendLine("${if (it in r.mustHaveHit) "✓" else "✗"} $it") }
    }
    appendLine("Tips:")
    r.tips.forEach { appendLine("• $it") }
}.trim()

// ---------- Skill Gap Planner ----------
data class SkillGapResult(val have: List<String>, val gap: List<String>,
                          val coveragePct: Double, val weeks: Int, val plan: List<String>)

fun parseSkillList(raw: String): List<String> =
    raw.split(',', '\n', ';', '•').map { it.trim() }.filter { it.isNotBlank() }
        .distinctBy { it.lowercase(Locale.US) }

fun skillGap(currentRaw: String, targetRaw: String, hoursPerWeek: Double): SkillGapResult {
    val current = parseSkillList(currentRaw)
    val target = parseSkillList(targetRaw)
    val currentLower = current.map { it.lowercase(Locale.US) }.toSet()
    val have = target.filter { it.lowercase(Locale.US) in currentLower }
    val gap = target.filter { it.lowercase(Locale.US) !in currentLower }
    val coverage = pct18(have.size.toDouble(), target.size.toDouble())
    // Rule of thumb: ~15 focused hours per new skill to job-ready basics.
    val weeks = if (gap.isEmpty() || hoursPerWeek <= 0) 0
        else ceil(gap.size * 15.0 / hoursPerWeek).toInt()
    val plan = gap.mapIndexed { i, skill ->
        val startWeek = if (hoursPerWeek > 0) (i * 15.0 / hoursPerWeek).toInt() + 1 else i + 1
        "Week $startWeek+: $skill — learn basics, build one small project, add proof to CV/portfolio."
    }
    return SkillGapResult(have, gap, coverage, weeks, plan)
}

fun skillGapText(r: SkillGapResult): String = buildString {
    appendLine("Coverage: ${fmtNum(r.coveragePct, 0)}% (${r.have.size} of ${r.have.size + r.gap.size} target skills)")
    if (r.have.isNotEmpty()) appendLine("Already have: ${r.have.joinToString(", ")}")
    if (r.gap.isNotEmpty()) appendLine("Gap: ${r.gap.joinToString(", ")}")
    if (r.weeks > 0) appendLine("Estimated plan length: about ${r.weeks} weeks at your pace.")
    r.plan.forEach { appendLine("• $it") }
    if (r.gap.isEmpty() && r.have.isNotEmpty())
        appendLine("No gap — focus on proof: projects, results and references.")
}.trim()

// ---------- Salary Slip Analyzer ----------
data class SlipLine(val label: String, val amount: Double, val deduction: Boolean)
data class SalarySlipResult(
    val earnings: List<SlipLine>, val deductions: List<SlipLine>,
    val gross: Double, val totalDeductions: Double, val net: Double,
    val deductionPct: Double, val statedNet: Double, val notes: List<String>
)

private val DEDUCTION_WORDS = listOf("tax", "tds", "pf", "provident", "esi", "insurance",
    "deduction", "loan", "advance", "penalty", "fine", "social security", "ssf",
    "cit", "pension", "unpaid", "leave without", "lwp")

/** Parse pasted slip lines like "Basic salary 40,000" / "Tax: 2,500". */
fun parseSalarySlip(raw: String): SalarySlipResult {
    val lines = mutableListOf<SlipLine>()
    var statedNet = 0.0
    var statedGross = 0.0
    raw.lines().forEach { line ->
        val t = line.trim(); if (t.isBlank()) return@forEach
        val m = Regex("^(.+?)[:\\-]?\\s+(?:rs\\.?|npr|aed|usd|inr|\\$)?\\s*([\\d,]+(?:\\.\\d+)?)\\s*$",
            RegexOption.IGNORE_CASE).find(t) ?: return@forEach
        val label = m.groupValues[1].trim().trimEnd(':', '-').trim()
        val amount = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: return@forEach
        val lower = label.lowercase(Locale.US)
        when {
            lower.contains("net") || lower.contains("take home") || lower.contains("payable") ->
                statedNet = amount
            lower.contains("gross") || lower.contains("total earning") -> statedGross = amount
            lower.contains("total deduction") -> Unit // recomputed below
            else -> lines += SlipLine(label, amount,
                DEDUCTION_WORDS.any { lower.contains(it) })
        }
    }
    val earnings = lines.filter { !it.deduction }
    val deductions = lines.filter { it.deduction }
    val gross = if (statedGross > 0 && earnings.isEmpty()) statedGross
        else earnings.sumOf { it.amount }
    val totalDed = deductions.sumOf { it.amount }
    val net = gross - totalDed
    val notes = mutableListOf<String>()
    if (statedNet > 0 && abs(statedNet - net) > 1)
        notes += "Stated net (${fmtNum(statedNet, 0)}) differs from gross − deductions " +
            "(${fmtNum(net, 0)}) by ${fmtNum(abs(statedNet - net), 0)} — ask payroll why."
    if (gross > 0 && totalDed / gross > 0.35)
        notes += "Deductions are over 35% of gross — check tax/PF/loan lines."
    if (earnings.none { it.label.lowercase(Locale.US).contains("basic") })
        notes += "No basic salary line found — PF/gratuity usually depend on it."
    if (lines.isEmpty()) notes += "No amounts recognised. Paste lines like \"Basic 40000\"."
    return SalarySlipResult(earnings, deductions, gross, totalDed, net,
        pct18(totalDed, gross), statedNet, notes)
}

fun salarySlipText(r: SalarySlipResult, currency: String = ""): String = buildString {
    if (r.earnings.isNotEmpty()) {
        appendLine("Earnings:")
        r.earnings.forEach { appendLine("• ${it.label}: $currency${fmtNum(it.amount, 0)}") }
    }
    if (r.deductions.isNotEmpty()) {
        appendLine("Deductions:")
        r.deductions.forEach { appendLine("• ${it.label}: −$currency${fmtNum(it.amount, 0)}") }
    }
    appendLine("Gross: $currency${fmtNum(r.gross, 0)}")
    appendLine("Total deductions: $currency${fmtNum(r.totalDeductions, 0)} " +
        "(${fmtNum(r.deductionPct, 1)}% of gross)")
    appendLine("Net (calculated): $currency${fmtNum(r.net, 0)}")
    if (r.statedNet > 0) appendLine("Net (on slip): $currency${fmtNum(r.statedNet, 0)}")
    r.notes.forEach { appendLine("⚠ $it") }
}.trim()

// ---------- Remote Job Toolkit (timezone planner) ----------
val REMOTE_ZONES = listOf(
    "Asia/Kathmandu" to "Kathmandu", "Asia/Dubai" to "Dubai",
    "Asia/Kolkata" to "India", "Asia/Singapore" to "Singapore",
    "Europe/London" to "London", "Europe/Berlin" to "Berlin",
    "America/New_York" to "New York", "America/Chicago" to "Chicago",
    "America/Denver" to "Denver", "America/Los_Angeles" to "Los Angeles",
    "Australia/Sydney" to "Sydney", "Asia/Tokyo" to "Tokyo"
)

fun zoneOffsetLabel(zoneId: String, at: ZonedDateTime = ZonedDateTime.now()): String {
    val offset = ZoneId.of(zoneId).rules.getOffset(at.toInstant())
    val totalMin = offset.totalSeconds / 60
    val sign = if (totalMin < 0) "−" else "+"
    return "UTC$sign${abs(totalMin) / 60}:${(abs(totalMin) % 60).toString().padStart(2, '0')}"
}

/** Convert a local time in [fromZone] to the same moment in [toZone]. */
fun convertZoneTime(date: LocalDate, time: LocalTime, fromZone: String, toZone: String): ZonedDateTime =
    ZonedDateTime.of(date, time, ZoneId.of(fromZone))
        .withZoneSameInstant(ZoneId.of(toZone))

/** Overlap of 9:00–17:00 work hours between two zones, in [homeZone] time. */
fun workOverlap(homeZone: String, otherZone: String,
                date: LocalDate = LocalDate.now()): Pair<LocalTime, LocalTime>? {
    val home = ZoneId.of(homeZone); val other = ZoneId.of(otherZone)
    val otherStart = ZonedDateTime.of(date, LocalTime.of(9, 0), other)
        .withZoneSameInstant(home)
    val otherEnd = ZonedDateTime.of(date, LocalTime.of(17, 0), other)
        .withZoneSameInstant(home)
    // Work in minutes from home midnight; allow wrap for far-apart zones.
    fun mins(z: ZonedDateTime): Int {
        val dayShift = ChronoUnit.DAYS.between(date, z.toLocalDate()).toInt()
        return dayShift * 1440 + z.hour * 60 + z.minute
    }
    val start = max(9 * 60, mins(otherStart))
    val end = min(17 * 60, mins(otherEnd))
    if (end <= start) return null
    return LocalTime.of(start / 60, start % 60) to LocalTime.of(end / 60, end % 60)
}

fun remoteToolkitText(homeZone: String, otherZone: String, date: LocalDate,
                      meetingTime: LocalTime): String {
    val homeName = REMOTE_ZONES.firstOrNull { it.first == homeZone }?.second ?: homeZone
    val otherName = REMOTE_ZONES.firstOrNull { it.first == otherZone }?.second ?: otherZone
    val converted = convertZoneTime(date, meetingTime, homeZone, otherZone)
    val overlap = workOverlap(homeZone, otherZone, date)
    val fmt = java.time.format.DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    return buildString {
        appendLine("$homeName (${zoneOffsetLabel(homeZone)}) ↔ $otherName (${zoneOffsetLabel(otherZone)})")
        appendLine("Meeting ${meetingTime.format(fmt)} $homeName = " +
            "${converted.toLocalTime().format(fmt)} $otherName" +
            if (converted.toLocalDate() != date) " (${converted.toLocalDate()})" else "")
        if (overlap != null) appendLine("Shared 9–5 overlap: ${overlap.first.format(fmt)}–" +
            "${overlap.second.format(fmt)} $homeName time — schedule calls inside this window.")
        else appendLine("No 9–5 overlap — agree async updates + one rotating call slot.")
        appendLine("Remote checklist: overlap hours in contract, async standup, " +
            "written decisions, payment method + tax form, equipment/internet backup.")
    }.trim()
}

// ---------- Meeting Notes to Tasks ----------
data class MeetingParse(val tasks: List<TaskItem>, val decisions: List<String>)

/** Extract action items: "- [ ] …", "TODO: …", "Name: …", "… by Fri". */
fun parseMeetingNotes(raw: String, source: String = "Meeting"): MeetingParse {
    val tasks = mutableListOf<TaskItem>()
    val decisions = mutableListOf<String>()
    raw.lines().forEach { line ->
        val t = line.trim().trimStart('-', '•', '*', ' ')
        if (t.isBlank()) return@forEach
        val lower = t.lowercase(Locale.US)
        when {
            lower.startsWith("decision") || lower.startsWith("decided") ||
                lower.startsWith("agreed") ->
                decisions += t.substringAfter(':', t).trim().ifBlank { t }
            t.startsWith("[ ]") || lower.startsWith("todo") || lower.startsWith("action") ||
                lower.startsWith("task") -> {
                val body = when {
                    t.startsWith("[ ]") -> t.removePrefix("[ ]").trim()
                    ':' in t -> t.substringAfter(':').trim()
                    else -> t
                }
                tasks += TaskItem("", body, "", extractDue(body), false, source)
            }
            Regex("^[A-Z][a-z]+\\s*[:\\-]\\s+.+").matches(t) &&
                listOf("will", "to ", "send", "prepare", "check", "finish", "update",
                    "call", "share", "review").any { lower.contains(it) } -> {
                val owner = t.substringBefore(':').substringBefore('-').trim()
                val body = t.substringAfter(owner).trimStart(':', '-', ' ').trim()
                tasks += TaskItem("", body, owner, extractDue(body), false, source)
            }
        }
    }
    return MeetingParse(tasks.filter { it.title.isNotBlank() }, decisions)
}

fun extractDue(text: String): String {
    val m = Regex("\\b(?:by|due|before)\\s+([A-Za-z]{3,9}(?:day)?|\\d{4}-\\d{2}-\\d{2}|tomorrow|today)\\b",
        RegexOption.IGNORE_CASE).find(text)
    return m?.groupValues?.get(1)?.replaceFirstChar { it.uppercase() } ?: ""
}

// ---------- Decision Maker ----------
data class DecisionOption(val name: String, val score: Double, val detail: String)

/** Options lines "Name: cost=8, speed=6" with weights "cost=2, speed=1". */
fun scoreDecision(optionsRaw: String, weightsRaw: String): List<DecisionOption> {
    val weights = parseChannelSplit(weightsRaw)
        .associate { it.first.lowercase(Locale.US) to it.second }
    return optionsRaw.lines().mapNotNull { line ->
        val t = line.trim(); if (t.isBlank()) return@mapNotNull null
        val name = t.substringBefore(':').trim().ifBlank { return@mapNotNull null }
        val rest = t.substringAfter(':', "")
        val scores = parseChannelSplit(rest)
        if (scores.isEmpty()) {
            // Plain option: pros/cons after '+' / '-'
            val pros = t.count { it == '+' }; val cons = t.count { it == '-' }
            DecisionOption(name, (pros - cons).toDouble(), "$pros pros, $cons cons")
        } else {
            var total = 0.0; var weightSum = 0.0
            scores.forEach { (criterion, value) ->
                val w = weights[criterion.lowercase(Locale.US)] ?: 1.0
                total += value * w; weightSum += w
            }
            DecisionOption(name, if (weightSum > 0) total / weightSum else 0.0,
                scores.joinToString(", ") { "${it.first} ${fmtNum(it.second, 0)}" })
        }
    }.sortedByDescending { it.score }
}

/** Seeded coin-flip / wheel pick from plain options. */
fun pickDecision(options: List<String>, seed: Long): String? =
    options.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
        ?.let { it[Random(seed).nextInt(it.size)] }

// ---------- Habit Tracker ----------
fun habitStreak(doneDates: List<String>, today: LocalDate = LocalDate.now()): Int {
    val set = doneDates.mapNotNull { parseIso(it) }.toSet()
    var day = if (today in set) today else today.minusDays(1)
    var streak = 0
    while (day in set) { streak++; day = day.minusDays(1) }
    return streak
}

fun habitWeekCount(doneDates: List<String>, today: LocalDate = LocalDate.now()): Int {
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    return doneDates.mapNotNull { parseIso(it) }
        .count { !it.isBefore(monday) && !it.isAfter(monday.plusDays(6)) }
}

fun toggleHabitDay(habit: HabitItem, date: String): HabitItem =
    habit.copy(doneDates = if (date in habit.doneDates) habit.doneDates - date
        else (habit.doneDates + date).sorted())

// ---------- Expense Tracker ----------
data class ExpenseSummary(val total: Double, val thisMonth: Double,
                          val byCategory: List<Pair<String, Double>>,
                          val dailyAverage: Double, val count: Int)

fun expenseSummary(expenses: List<ExpenseItem>, today: LocalDate = LocalDate.now()): ExpenseSummary {
    val monthPrefix = today.toString().substring(0, 7)
    val byCat = expenses.groupBy { it.category.ifBlank { "General" } }
        .mapValues { (_, v) -> v.sumOf { it.amount } }
        .entries.sortedByDescending { it.value }.map { it.key to it.value }
    val thisMonth = expenses.filter { it.date.startsWith(monthPrefix) }.sumOf { it.amount }
    return ExpenseSummary(expenses.sumOf { it.amount }, thisMonth, byCat,
        if (today.dayOfMonth > 0) thisMonth / today.dayOfMonth else 0.0, expenses.size)
}

// ---------- Pomodoro ----------
fun pomodoroLabel(secondsLeft: Int): String =
    "%d:%02d".format(max(0, secondsLeft) / 60, max(0, secondsLeft) % 60)

fun pomodoroNextPhase(phase: String, completedFocus: Int): String = when {
    phase != "Focus" -> "Focus"
    completedFocus % 4 == 0 && completedFocus > 0 -> "Long break"
    else -> "Break"
}

// ---------- AI prompts + samples/templates (change #18) ----------
private const val RULE18 =
    "Never invent prices, statistics, employers, dates or claims the user did not give; " +
    "use [bracketed placeholders] for missing facts. Write in the same language as the " +
    "user's input (Romanized Nepali in, Romanized Nepali out)."

fun change18Prompt(toolId: String, f: Map<String, String>): String {
    fun v(key: String) = f[key]?.trim().orEmpty()
    fun line(label: String, key: String) =
        if (v(key).isNotBlank()) "$label: ${v(key)}\n" else ""
    val head = when (toolId) {
        "funnel-builder" -> """
            Build a practical marketing funnel plan.
            ${line("Product/service", "product")}${line("Audience", "audience")}${line("Goal", "goal")}${line("Current numbers", "numbers")}
            Output sections: ===FUNNEL STAGES=== (awareness→interest→lead→sale→repeat, what happens at each),
            ===CONTENT & ADS PER STAGE===, ===LEAD MAGNET IDEAS=== (3), ===FOLLOW-UP SEQUENCE=== (5 messages outline),
            ===METRICS TO WATCH=== (per stage, with how to improve the weakest step)."""
        "persona-builder" -> """
            Build a detailed buyer persona.
            ${line("Product/service", "product")}${line("Who buys it now", "audience")}${line("Price range", "price")}
            Output sections: ===PERSONA=== (name, age, job, income level, location type),
            ===PAINS & DESIRES===, ===OBJECTIONS=== (and honest answers),
            ===WHERE THEY HANG OUT=== (platforms, groups, search terms),
            ===MESSAGES THAT WORK=== (5 hooks in their words), ===OFFER ANGLE===."""
        "content-pillars" -> """
            Create a content pillar plan.
            ${line("Brand/niche", "brand")}${line("Audience", "audience")}${line("Goal", "goal")}${line("Posts per week", "frequency")}
            Output: 4-5 pillars, each with purpose, % of posts, 6 specific post ideas with hooks,
            and formats. Then ===4-WEEK CALENDAR=== a simple weekly rotation table in text."""
        "review-reply" -> """
            Write replies to this customer review. Tone: ${v("tone").ifBlank { "Warm professional" }}.
            ${line("Business", "business")}Review (${v("stars").ifBlank { "?" }} stars): "${v("review")}"
            Give 3 numbered replies: short, detailed, and one that invites them back.
            Thank them, address the specific point, never argue, no fake promises."""
        "offer-page" -> """
            Write an offer / pricing page.
            ${line("Product/service", "product")}${line("Audience", "audience")}${line("Price/plans", "price")}${line("What's included", "includes")}${line("Guarantee/bonus", "bonus")}
            Output sections: ===HEADLINE=== (3 options), ===SUBHEADLINE===, ===WHO IT'S FOR===,
            ===WHAT YOU GET=== (benefit bullets), ===PRICING PLANS=== (table in text, mark most popular),
            ===FAQ=== (5), ===FINAL CTA===. No invented discounts or fake scarcity."""
        "bio-generator" -> """
            Write ${v("count").ifBlank { "6" }} social media bios for ${v("platform").ifBlank { "Instagram" }}.
            ${line("Who/what", "about")}${line("Niche/keywords", "niche")}${line("Call to action", "cta")}Tone: ${v("tone").ifBlank { "Friendly" }}.
            Respect platform length (Instagram 150 chars, TikTok 80, X 160, LinkedIn headline 220).
            Numbered list only, varied styles: clear, bold, funny, keyword-rich."""
        "first-comment" -> """
            Write 6 first-comment options to pin under this post.
            ${line("Post topic/caption", "post")}Goal: ${v("goal").ifBlank { "More comments" }}.
            Mix: question, poll-style choice, extra tip, hashtags block, link/CTA comment,
            funny/relatable. Numbered list only."""
        "story-ideas" -> """
            Give 14 Instagram/Facebook Story ideas for one week (2 per day).
            ${line("Brand/niche", "brand")}${line("Goal", "goal")}
            Each: day, story type (poll, question box, quiz, behind scenes, offer, testimonial,
            this-or-that), exact text to write, sticker to use. Numbered list."""
        "jd-matcher" -> """
            You are a CV coach. Compare this CV with the job description.
            Job description:\n${v("jd")}\n\nCV:\n${v("cv")}
            Output sections: ===VERDICT=== (fit level + why), ===STRENGTHS TO HIGHLIGHT===,
            ===GAPS & HOW TO CLOSE THEM=== (honest, no inventing experience),
            ===REWRITTEN SUMMARY=== (tailored, using only CV facts),
            ===BULLETS TO ADD/CHANGE=== (5, with [brackets] where numbers are missing),
            ===INTERVIEW TALKING POINTS===."""
        "skill-gap" -> """
            Build a learning plan to close this skill gap.
            ${line("Target role", "role")}${line("Current skills", "current")}${line("Missing skills", "gap")}${line("Hours per week", "hours")}
            Output sections: ===PRIORITY ORDER=== (what employers check first),
            ===WEEK BY WEEK PLAN===, ===FREE/LOW-COST RESOURCES=== (types of resources, well-known names only),
            ===PROOF PROJECTS=== (one per skill), ===HOW TO SHOW IT ON CV===."""
        "reference-letter" -> """
            Write a professional reference letter.
            ${line("Candidate name", "name")}${line("Role they did", "role")}${line("Company", "company")}${line("Period", "period")}${line("Strengths/achievements", "strengths")}${line("Referee name & title", "referee")}
            Formal letter format with date placeholder, specific strengths, clear recommendation,
            contact placeholder. One complete letter, ready to sign."""
        "thank-you-email" -> """
            Write a thank-you email after ${v("occasion").ifBlank { "an interview" }}.
            ${line("Your name", "name")}${line("Role/company", "role")}${line("Person thanked", "person")}${line("One specific thing discussed", "detail")}
            Give 2 versions: ===SHORT=== and ===DETAILED===. Subject line for each.
            Warm, specific, no begging."""
        "follow-up-email" -> """
            Write a polite follow-up email. Situation: ${v("situation").ifBlank { "No reply after applying" }}.
            ${line("Your name", "name")}${line("Role/company", "role")}${line("Days since last contact", "days")}${line("New value to add", "value")}
            Give 3 numbered versions: gentle nudge, value-add, final closing-the-loop.
            Subject lines included. Short paragraphs."""
        "experience-letter" -> """
            Write an experience / service letter on company letterhead style.
            ${line("Employee name", "name")}${line("Designation", "role")}${line("Company", "company")}${line("Period", "period")}${line("Duties/achievements", "duties")}
            Standard format: To Whom It May Concern, role, period, responsibilities,
            conduct line, wishes, signature block placeholders. One complete letter."""
        "internship-application" -> """
            Write an internship application (email + short cover note).
            ${line("Your name", "name")}${line("Field/role wanted", "role")}${line("Company", "company")}${line("Education", "education")}${line("Skills/projects", "skills")}${line("Availability", "availability")}
            Output sections: ===SUBJECT LINE=== (3 options), ===EMAIL=== (complete, ready to send),
            ===SHORT DM VERSION=== (for LinkedIn/Instagram). Honest, eager, specific."""
        "email-subject" -> """
            Improve these email subject lines for opens without spam tactics.
            ${line("Email topic", "topic")}${line("Current subject", "subject")}Audience: ${v("audience").ifBlank { "customers" }}.
            Give 10 numbered alternatives under 50 characters: curiosity, benefit, number,
            question, personal. Then one line: which 2 to A/B test first and why."""
        "meeting-tasks" -> """
            Turn these meeting notes into a clean action list.
            Notes:\n${v("notes")}
            Output sections: ===DECISIONS===, ===ACTION ITEMS=== (owner — task — due, one per line),
            ===OPEN QUESTIONS===, ===SUMMARY FOR THE TEAM=== (5 lines, ready to paste in chat)."""
        else -> "Help with this task.\n" + f.entries.joinToString("\n") { "${it.key}: ${it.value}" }
    }
    return head.trimIndent().trim() + "\n" + RULE18
}

/** Sample/template fills per AI tool: label -> field values. */
val CHANGE18_SAMPLES: Map<String, List<Pair<String, Map<String, String>>>> = mapOf(
    "funnel-builder" to listOf(
        "Clothing shop" to mapOf("product" to "Online clothing shop, kurtis and co-ord sets",
            "audience" to "Women 20-35, Nepal + UAE diaspora", "goal" to "WhatsApp orders",
            "numbers" to "10,000 reach/week, 300 profile visits, 40 WhatsApp chats, 12 orders"),
        "Coaching" to mapOf("product" to "IELTS speaking course, 4 weeks live",
            "audience" to "Students planning to study abroad", "goal" to "Free demo bookings",
            "numbers" to "")),
    "persona-builder" to listOf(
        "Restaurant" to mapOf("product" to "Family restaurant, Nepali + Indian food",
            "audience" to "Families and office groups nearby", "price" to "Mid-range"),
        "Skincare" to mapOf("product" to "Natural skincare for sensitive skin",
            "audience" to "Women 25-40 who tried many products", "price" to "Premium")),
    "content-pillars" to listOf(
        "Marketing freelancer" to mapOf("brand" to "Digital marketing freelancer",
            "audience" to "Small business owners", "goal" to "Client leads",
            "frequency" to "5"),
        "Fashion shop" to mapOf("brand" to "Women's fashion shop",
            "audience" to "Women 20-35", "goal" to "Sales", "frequency" to "6")),
    "review-reply" to listOf(
        "5-star praise" to mapOf("business" to "Himalaya Restaurant", "stars" to "5",
            "review" to "Best momo in town! Staff were so friendly, will come again.",
            "tone" to "Warm professional"),
        "1-star complaint" to mapOf("business" to "Himalaya Restaurant", "stars" to "1",
            "review" to "Waited 40 minutes and food was cold. Very disappointed.",
            "tone" to "Calm & sorry")),
    "offer-page" to listOf(
        "Social media package" to mapOf("product" to "Monthly social media management",
            "audience" to "Small shops and restaurants",
            "price" to "Basic 15,000/mo, Growth 25,000/mo, Pro 40,000/mo",
            "includes" to "12 posts, 4 reels, captions, hashtags, monthly report",
            "bonus" to "Free profile audit in first month"),
        "Course" to mapOf("product" to "Digital marketing course, 6 weeks",
            "audience" to "Beginners wanting freelance income", "price" to "One-time 9,999",
            "includes" to "Live classes, recordings, certificate, private group",
            "bonus" to "7-day refund guarantee")),
    "bio-generator" to listOf(
        "Marketer" to mapOf("platform" to "Instagram",
            "about" to "Digital marketer helping small brands sell on social media",
            "niche" to "Meta ads, content, SEO", "cta" to "DM 'GROW' for free audit",
            "tone" to "Bold", "count" to "6"),
        "Shop" to mapOf("platform" to "TikTok", "about" to "Women's fashion, new drops weekly",
            "niche" to "Kurti, co-ord, festive wear", "cta" to "Order on WhatsApp",
            "tone" to "Friendly", "count" to "6")),
    "first-comment" to listOf(
        "Product post" to mapOf("post" to "New summer kurti collection launch, 20% off this week",
            "goal" to "More comments"),
        "Reel" to mapOf("post" to "3 mistakes killing your Instagram reach",
            "goal" to "Saves & shares")),
    "story-ideas" to listOf(
        "Fashion shop" to mapOf("brand" to "Women's fashion shop", "goal" to "Sales"),
        "Marketer" to mapOf("brand" to "Digital marketing freelancer", "goal" to "Leads")),
    "reference-letter" to listOf(
        "Standard" to mapOf("name" to "[Candidate Name]", "role" to "Social Media Executive",
            "company" to "[Company]", "period" to "Jan 2023 – Dec 2025",
            "strengths" to "Grew Instagram from 2k to 40k, reliable, great with clients",
            "referee" to "[Your Name], Marketing Manager")),
    "thank-you-email" to listOf(
        "After interview" to mapOf("occasion" to "an interview", "name" to "[Your Name]",
            "role" to "Digital Marketer at [Company]", "person" to "[Interviewer Name]",
            "detail" to "your plan to grow the YouTube channel this year")),
    "follow-up-email" to listOf(
        "No reply" to mapOf("situation" to "No reply after applying", "name" to "[Your Name]",
            "role" to "Digital Marketer at [Company]", "days" to "7", "value" to ""),
        "After interview" to mapOf("situation" to "Waiting after final interview",
            "name" to "[Your Name]", "role" to "Digital Marketer at [Company]",
            "days" to "5", "value" to "I drafted 3 content ideas for your launch")),
    "experience-letter" to listOf(
        "Standard" to mapOf("name" to "[Employee Name]", "role" to "Sales Executive",
            "company" to "[Company]", "period" to "1 March 2022 to 31 December 2025",
            "duties" to "Client handling, monthly targets, CRM updates")),
    "internship-application" to listOf(
        "Marketing intern" to mapOf("name" to "[Your Name]", "role" to "Digital Marketing Intern",
            "company" to "[Company]", "education" to "BBA, final year",
            "skills" to "Canva, CapCut, ran Instagram page for college club (3k followers)",
            "availability" to "3 months, can start immediately"))
)
