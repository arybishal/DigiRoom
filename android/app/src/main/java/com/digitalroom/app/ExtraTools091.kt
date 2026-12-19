package com.digitalroom.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.time.LocalDate
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.pow
import kotlin.math.roundToLong

// =====================================================================
// v0.9.1 extra tools: YouTube Chapters, Podcast Notes, Meeting Agenda,
// Daily Planner (extends Productivity — Habit/Pomodoro stay separate),
// Water Tracker, Unit Price Compare, Loan vs Rent, Nepali Calendar
// BS<->AD + festival countdown. Deterministic tools work offline;
// AI ones use the default provider with honest no-key states.
// =====================================================================

// ---------- YouTube chapters (pure) ----------
fun formatChapterTimestamp(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec)
    else "%d:%02d".format(m, sec)
}

fun parseTimestampToSeconds(text: String): Long? {
    val parts = text.trim().split(":").map { it.trim().toLongOrNull() ?: return null }
    return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> null
    }
}

/**
 * Lines may start with a timestamp ("1:23 Topic") or be plain topics.
 * Plain topics are spaced evenly across [durationSeconds] (or 2 min apart).
 * First chapter is always forced to 0:00 (YouTube requirement).
 */
fun buildChapters(input: String, durationSeconds: Long = 0): List<Pair<Long, String>> {
    val lines = input.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (lines.isEmpty()) return emptyList()
    val parsed = lines.map { line ->
        val m = Regex("""^(\d{1,2}:\d{2}(?::\d{2})?)\s*[-–—:]?\s*(.+)$""").find(line)
        if (m != null) (parseTimestampToSeconds(m.groupValues[1]) ?: 0L) to
            m.groupValues[2].trim()
        else null to line.removePrefix("- ").trim()
    }
    val anyTimed = parsed.any { it.first != null }
    val step = when {
        durationSeconds > 0 && lines.size > 1 -> durationSeconds / lines.size
        else -> 120L
    }
    val out = parsed.mapIndexed { i, (t, title) ->
        (t ?: if (anyTimed) (parsed.take(i).lastOrNull { it.first != null }?.first ?: 0L) + step
              else i * step) to title
    }.sortedBy { it.first }.toMutableList()
    if (out.isNotEmpty()) out[0] = 0L to out[0].second
    // YouTube needs >=10s gaps; nudge duplicates forward.
    for (i in 1 until out.size)
        if (out[i].first < out[i - 1].first + 10)
            out[i] = (out[i - 1].first + 10) to out[i].second
    return out
}

fun chaptersText(chapters: List<Pair<Long, String>>): String =
    chapters.joinToString("\n") { (t, title) -> "${formatChapterTimestamp(t)} $title" }

// ---------- Meeting agenda (pure) ----------
/** Minutes since midnight -> "HH:MM" clock label. */
fun clockTime(minutes: Long): String = "%d:%02d".format(minutes / 60, minutes % 60)

/** Items: "Topic - 15" (minutes) per line; default 10 min each. */
fun buildAgenda(title: String, date: String, startTime: String,
                attendees: String, items: String): String {
    val startParts = startTime.replace(".", ":").split(":")
        .mapNotNull { it.trim().toLongOrNull() }
    val startMin = if (startParts.size == 2) startParts[0] * 60 + startParts[1]
        else 10 * 60L
    var cursor = startMin
    val sb = StringBuilder()
    sb.appendLine(title.ifBlank { "Meeting Agenda" })
    if (date.isNotBlank()) sb.appendLine("Date: $date")
    if (attendees.isNotBlank()) sb.appendLine("Attendees: $attendees")
    sb.appendLine()
    for (raw in items.lines().map { it.trim() }.filter { it.isNotBlank() }) {
        val m = Regex("""^(.*?)\s*[-–]\s*(\d+)\s*(?:min)?$""").find(raw)
        val topic = m?.groupValues?.get(1)?.trim() ?: raw
        val mins = m?.groupValues?.get(2)?.toLongOrNull() ?: 10L
        sb.appendLine("${clockTime(cursor)}  $topic  (${mins} min)")
        cursor += mins
    }
    sb.appendLine("${clockTime(cursor)}  Wrap-up & next steps")
    return sb.toString().trim()
}

// ---------- Unit price compare (pure) ----------
data class UnitPriceRow(val label: String, val price: Double, val qty: Double,
                        val perUnit: Double, val isCheapest: Boolean,
                        val savingVsDearestPct: Double)

fun compareUnitPrices(rows: List<Triple<String, Double, Double>>): List<UnitPriceRow> {
    val valid = rows.filter { it.second > 0 && it.third > 0 }
    if (valid.isEmpty()) return emptyList()
    val perUnits = valid.map { it.second / it.third }
    val cheapest = perUnits.min(); val dearest = perUnits.max()
    return valid.mapIndexed { i, (label, price, qty) ->
        UnitPriceRow(label, price, qty, perUnits[i],
            perUnits[i] == cheapest,
            if (dearest > 0) (dearest - perUnits[i]) / dearest * 100 else 0.0)
    }
}

// ---------- Loan vs rent (pure) ----------
data class LoanVsRentResult(
    val emi: Double, val totalInterest: Double,
    val buyNetCost: Double, val rentTotalCost: Double,
    val homeValueAtEnd: Double, val equityAtEnd: Double,
    val verdict: String
)

fun loanVsRent(homePrice: Double, downPct: Double, annualRatePct: Double,
               years: Int, monthlyRent: Double, rentIncreasePct: Double,
               appreciationPct: Double, maintenancePctYear: Double): LoanVsRentResult {
    val loan = homePrice * (1 - downPct / 100)
    val down = homePrice * downPct / 100
    val r = annualRatePct / 100 / 12
    val n = years * 12
    val emi = if (r <= 0) loan / n else loan * r * (1 + r).pow(n) / ((1 + r).pow(n) - 1)
    val totalPaid = emi * n
    val interest = totalPaid - loan
    val homeValue = homePrice * (1 + appreciationPct / 100).pow(years)
    val maintenance = homePrice * maintenancePctYear / 100 * years
    // Net cost of buying = money out (down + EMIs + maintenance) - home value kept.
    val buyNet = down + totalPaid + maintenance - homeValue
    var rentTotal = 0.0; var rent = monthlyRent
    repeat(years) { rentTotal += rent * 12; rent *= (1 + rentIncreasePct / 100) }
    val verdict = when {
        buyNet < rentTotal * 0.95 -> "Buying looks cheaper over $years years"
        rentTotal < buyNet * 0.95 -> "Renting looks cheaper over $years years"
        else -> "Very close — decide on lifestyle, not just money"
    }
    return LoanVsRentResult(emi, interest, buyNet, rentTotal, homeValue,
        homeValue, verdict)
}

// ---------- Nepali calendar BS <-> AD (pure) ----------
// Month lengths are published per year (no formula). Table BS 2079-2086
// cross-checked from public converters (majority-agreeing datasets);
// anchor: 1 Baisakh 2080 BS = 14 April 2023 AD. Outside this range the
// converter says so honestly instead of guessing. 2084+ are projections
// in source datasets and may shift by a day when officially gazetted.
val BS_MONTH_NAMES = listOf("Baisakh", "Jestha", "Ashadh", "Shrawan", "Bhadra",
    "Ashwin", "Kartik", "Mangsir", "Poush", "Magh", "Falgun", "Chaitra")
val BS_MONTH_DAYS: Map<Int, List<Int>> = mapOf(
    2079 to listOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
    2080 to listOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
    2081 to listOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
    2082 to listOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
    2083 to listOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
    2084 to listOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
    2085 to listOf(31, 32, 31, 32, 30, 31, 30, 30, 29, 30, 30, 30),
    2086 to listOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30)
)
val BS_ANCHOR_AD: LocalDate = LocalDate.of(2023, 4, 14) // 1 Baisakh 2080
const val BS_ANCHOR_YEAR = 2080

data class BsDate(val year: Int, val month: Int, val day: Int) {
    override fun toString() = "$day ${BS_MONTH_NAMES[month - 1]} $year BS"
}

fun bsToAd(bs: BsDate): LocalDate? {
    val months = BS_MONTH_DAYS[bs.year] ?: return null
    if (bs.month !in 1..12 || bs.day !in 1..months[bs.month - 1]) return null
    var days = 0L
    if (bs.year >= BS_ANCHOR_YEAR)
        for (y in BS_ANCHOR_YEAR until bs.year) days += BS_MONTH_DAYS[y]!!.sum()
    else
        for (y in bs.year until BS_ANCHOR_YEAR) days -= BS_MONTH_DAYS[y]?.sum() ?: return null
    for (m in 0 until bs.month - 1) days += months[m]
    days += (bs.day - 1)
    return BS_ANCHOR_AD.plusDays(days)
}

fun adToBs(ad: LocalDate): BsDate? {
    var remaining = ad.toEpochDay() - BS_ANCHOR_AD.toEpochDay()
    var year = BS_ANCHOR_YEAR
    if (remaining >= 0) {
        while (true) {
            val len = BS_MONTH_DAYS[year]?.sum() ?: return null
            if (remaining < len) break
            remaining -= len; year++
            if (year > BS_MONTH_DAYS.keys.max()) return null
        }
    } else {
        while (remaining < 0) {
            year--
            val len = BS_MONTH_DAYS[year]?.sum() ?: return null
            remaining += len
        }
    }
    val months = BS_MONTH_DAYS[year] ?: return null
    var month = 1
    while (remaining >= months[month - 1]) { remaining -= months[month - 1]; month++ }
    return BsDate(year, month, (remaining + 1).toInt())
}

/** (name, BS month, BS day, approximate?) — lunar festivals shift yearly. */
val NEPAL_FESTIVALS = listOf(
    Triple("Nepali New Year", 1 to 1, false),
    Triple("Dashain (Vijaya Dashami, approx)", 6 to 10, true),
    Triple("Tihar (Laxmi Puja, approx)", 7 to 15, true),
    Triple("Maghe Sankranti", 10 to 1, false),
    Triple("Holi (approx)", 11 to 15, true)
)

fun festivalCountdowns(today: LocalDate): List<Pair<String, Long>> {
    val out = mutableListOf<Pair<String, Long>>()
    val bsToday = adToBs(today)
    for ((name, md, approx) in NEPAL_FESTIVALS) {
        var best: Long? = null
        val years = if (bsToday != null) listOf(bsToday.year, bsToday.year + 1)
            else listOf(BS_ANCHOR_YEAR)
        for (y in years) {
            val ad = bsToAd(BsDate(y, md.first, md.second)) ?: continue
            val diff = ad.toEpochDay() - today.toEpochDay()
            if (diff >= 0 && (best == null || diff < best)) best = diff
        }
        best?.let { out += (name + if (approx) " *" else "") to it }
    }
    // Fixed AD festivals
    for ((name, month, day) in listOf(Triple("Christmas", 12, 25),
            Triple("New Year (AD)", 1, 1))) {
        var date = LocalDate.of(today.year, month, day)
        if (date.isBefore(today)) date = date.plusYears(1)
        out += name to (date.toEpochDay() - today.toEpochDay())
    }
    return out.sortedBy { it.second }
}

// ---------- Daily planner reminder (WorkManager, like Expiry) ----------
class PlannerWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val text = inputData.getString("text") ?: return Result.failure()
        val manager = applicationContext.getSystemService(
            Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("planner", "Daily planner reminders",
                NotificationManager.IMPORTANCE_DEFAULT))
        val pending = PendingIntent.getActivity(applicationContext, 9101,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(applicationContext, "planner")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("DigiRoom · Today's plan")
            .setContentText(text.lines().firstOrNull() ?: text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending).setAutoCancel(true).build()
        try { manager.notify(9101, notification) } catch (_: SecurityException) { }
        return Result.success()
    }
}

fun schedulePlannerReminder(context: Context, hour: Int, minute: Int, text: String) {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
    }
    val delay = (cal.timeInMillis - System.currentTimeMillis()).coerceAtLeast(60_000)
    val request = OneTimeWorkRequestBuilder<PlannerWorker>()
        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
        .setInputData(workDataOf("text" to text)).build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        "daily-planner", ExistingWorkPolicy.REPLACE, request)
}

// ---------- Registry ----------
val Extra091Registry: List<ToolDef> = listOf(
    ToolDef("youtube-chapters", "YouTube Chapters", Icons.Filled.ListAlt, "YouTube",
        "youtube chapters timestamps description timeline markers", Sub.Tool091("youtube-chapters")),
    ToolDef("podcast-notes", "Podcast Notes", Icons.Filled.Podcasts, "Content",
        "podcast notes show notes summary quotes timestamps", Sub.Tool091("podcast-notes")),
    ToolDef("meeting-agenda", "Meeting Agenda", Icons.Filled.EventNote, "Productivity",
        "meeting agenda minutes schedule attendees topics", Sub.Tool091("meeting-agenda")),
    ToolDef("daily-planner", "Daily Planner", Icons.Filled.Checklist, "Productivity",
        "daily planner todo to-do tasks reminder day plan checklist", Sub.Tool091("daily-planner")),
    ToolDef("water-tracker", "Water Tracker", Icons.Filled.WaterDrop, "Productivity",
        "water tracker glasses hydration habit drink reminder", Sub.Tool091("water-tracker")),
    ToolDef("unit-price", "Unit Price Compare", Icons.Filled.Scale, "Calculators",
        "unit price compare per kg per litre cheapest value shopping", Sub.Tool091("unit-price")),
    ToolDef("loan-vs-rent", "Loan vs Rent", Icons.Filled.HomeWork, "Calculators",
        "loan vs rent buy or rent emi home loan calculator", Sub.Tool091("loan-vs-rent")),
    ToolDef("nepali-calendar", "Nepali Calendar", Icons.Filled.CalendarMonth, "Nepal",
        "nepali calendar bs ad converter bikram sambat festival countdown dashain tihar",
        Sub.Tool091("nepali-calendar"))
)

@Composable
fun Tool091Screen(toolId: String, d: AppData, update: ((AppData) -> AppData) -> Unit,
                  back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    when (toolId) {
        in DesignMakerDefs.map { it.id } ->
            DesignMakerScreen(toolId, d, update, back, goWorkspace, toast)
        "youtube-chapters" -> YoutubeChaptersScreen(d, update, back, goWorkspace, toast)
        "podcast-notes" -> PodcastNotesScreen(d, update, back, goWorkspace, toast)
        "meeting-agenda" -> MeetingAgendaScreen(d, update, back, toast)
        "daily-planner" -> DailyPlannerScreen(d, update, back, toast)
        "water-tracker" -> WaterTrackerScreen(d, update, back, toast)
        "unit-price" -> UnitPriceScreen(back, toast)
        "loan-vs-rent" -> LoanVsRentScreen(back, toast)
        "nepali-calendar" -> NepaliCalendarScreen(back, toast)
        else -> Screen("Tool", back) { Text("Tool not found.", color = Muted) }
    }
}

// ---------- Shared small helpers ----------
@Composable
private fun CopySaveRow(text: String, kind: String, title: String,
                        update: ((AppData) -> AppData) -> Unit,
                        toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton("Copy", Modifier.weight(1f)) {
            clipboard.setText(AnnotatedString(text))
            update { data -> data.copy(savedSnippets = addSnippet(data.savedSnippets,
                Snippet(newId(), kind, title, text, data.activeBrandId,
                    System.currentTimeMillis()))) }
            toast("Copied & saved")
        }
        PillButton("Share", Modifier.weight(1f), dark = false) {
            // shareText needs a context; handled by caller screens via Copy.
            clipboard.setText(AnnotatedString(text)); toast("Copied — paste anywhere")
        }
    }
}

@Composable
private fun SimpleScreen(title: String, intro: String, back: () -> Unit,
                         content: @Composable ColumnScope.() -> Unit) {
    Screen(title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("tool091-$title")) {
            item(key = "tool091-header-$title", contentType = "header") {
                Text(intro, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                content()
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

// ---------- Screens ----------
@Composable
fun YoutubeChaptersScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                          back: () -> Unit, goWorkspace: () -> Unit,
                          toast: (String) -> Unit) {
    var input by rememberRestoredValue("yt-chapters-input", "")
    var duration by rememberRestoredValue("yt-chapters-duration", "")
    var result by rememberRestoredValue("yt-chapters-result", "")
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    SimpleScreen("YouTube Chapters",
        "Paste topics (one per line, timestamps optional) or a transcript outline. " +
            "First chapter is forced to 0:00 as YouTube requires.", back) {
        ChipRow(listOf("Sample: tutorial", "Sample: vlog", "Sample: timed"), "") { s ->
            input = when (s) {
                "Sample: tutorial" -> "Intro\nWhat you need\nStep 1 setup\nStep 2 editing\nCommon mistakes\nFinal result"
                "Sample: vlog" -> "Morning in Pokhara\nBreakfast hunt\nLake boat ride\nSunset point\nDinner & wrap up"
                else -> "0:00 Intro\n1:24 The problem\n3:10 Solution demo\n6:45 Pricing\n8:20 Final thoughts"
            }
            if (duration.isBlank()) duration = "10:00"
        }
        Spacer(Modifier.height(12.dp))
        Field(input, { input = it }, "Topics — one per line (e.g. 1:24 The problem)",
            singleLine = false, minLines = 6)
        Spacer(Modifier.height(10.dp))
        Field(duration, { duration = it }, "Video length mm:ss (for untimed topics, optional)")
        Spacer(Modifier.height(14.dp))
        PillButton("Build chapters", Modifier.fillMaxWidth()) {
            val chapters = buildChapters(input,
                parseTimestampToSeconds(duration) ?: 0)
            if (chapters.size < 3) toast("Add at least 3 topics (YouTube needs 3+ chapters)")
            else result = chaptersText(chapters)
        }
        Spacer(Modifier.height(10.dp))
        GenerateButton(d, busy, "✦ AI chapters from transcript", goWorkspace) {
            if (input.isBlank()) { toast("Paste transcript or outline first"); return@GenerateButton }
            busy = true
            run("Create YouTube chapters from this transcript/outline. Output ONLY " +
                "lines like \"0:00 Title\", first line 0:00, at least 3 chapters, " +
                "titles under 5 words:\n$input",
                { text -> result = text.trim() }) { busy = false }
        }
        if (result.isNotBlank()) {
            SectionLabel("Chapters — paste into video description")
            CardBox(Modifier.fillMaxWidth()) { Text(result, color = Ink,
                fontSize = 14.sp, lineHeight = 21.sp) }
            Spacer(Modifier.height(10.dp))
            CopySaveRow(result, "youtube-chapters", "YouTube Chapters", update, toast)
        }
    }
}

@Composable
fun PodcastNotesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                       back: () -> Unit, goWorkspace: () -> Unit,
                       toast: (String) -> Unit) {
    var input by rememberRestoredValue("podcast-input", "")
    var title by rememberRestoredValue("podcast-title", "")
    SectionToolScreen("Podcast Notes",
        "Transcript or rough notes → summary, key points, quotes and show notes.",
        "podcast-notes", "Make podcast notes", d, update, back, goWorkspace, toast,
        validate = { if (input.isBlank()) "Paste transcript or notes first" else null },
        buildPrompt = { """
            Turn this podcast transcript/notes into publish-ready notes.
            Episode title: ${title.ifBlank { "untitled" }}
            Transcript/notes:
            $input
            Output EXACTLY these sections:
            ===SUMMARY===
            3-4 sentence episode summary.
            ===KEY POINTS===
            Numbered main takeaways.
            ===BEST QUOTES===
            3-5 quotable lines (only words actually in the input).
            ===SHOW NOTES===
            Description with timestamps placeholders [00:00], links placeholders,
            and a call to action. Never invent facts not in the input.
        """.trimIndent() }) {
        ChipRow(listOf("Sample episode"), "") {
            title = "Starting a cafe in Pokhara"
            input = "Guest opened cafe with 8 lakh budget. Rent biggest cost. " +
                "Social media brought first customers. Mistake: too big menu. " +
                "Advice: start small, know your numbers, location over decoration."
        }
        Spacer(Modifier.height(12.dp))
        Field(title, { title = it }, "Episode title (optional)")
        Spacer(Modifier.height(10.dp))
        Field(input, { input = it }, "Transcript or rough notes",
            singleLine = false, minLines = 6)
    }
}

@Composable
fun MeetingAgendaScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                        back: () -> Unit, toast: (String) -> Unit) {
    var title by rememberRestoredValue("agenda-title", "")
    var date by rememberRestoredValue("agenda-date", LocalDate.now().toString())
    var start by rememberRestoredValue("agenda-start", "10:00")
    var attendees by rememberRestoredValue("agenda-attendees", "")
    var items by rememberRestoredValue("agenda-items", "")
    var result by rememberRestoredValue("agenda-result", "")
    SimpleScreen("Meeting Agenda",
        "One topic per line with minutes, e.g. \"Sales review - 15\". Times are calculated for you.",
        back) {
        ChipRow(listOf("Sample: weekly team", "Sample: client"), "") { s ->
            if (s.contains("weekly")) {
                title = "Weekly Team Meeting"; attendees = "Bishal, Sita, Ram"
                items = "Last week wins - 10\nSales numbers - 15\nProblems & blockers - 15\nNext week plan - 10"
            } else {
                title = "Client Meeting"; attendees = "Client + our team"
                items = "Introductions - 5\nRequirements - 20\nBudget & timeline - 15\nNext steps - 5"
            }
        }
        Spacer(Modifier.height(12.dp))
        Field(title, { title = it }, "Meeting title")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Field(date, { date = it }, "Date") }
            Box(Modifier.weight(1f)) { Field(start, { start = it }, "Start HH:MM") }
        }
        Spacer(Modifier.height(10.dp))
        Field(attendees, { attendees = it }, "Attendees")
        Spacer(Modifier.height(10.dp))
        Field(items, { items = it }, "Topics — one per line: Topic - minutes",
            singleLine = false, minLines = 5)
        Spacer(Modifier.height(14.dp))
        PillButton("Build agenda", Modifier.fillMaxWidth()) {
            if (items.isBlank()) toast("Add at least one topic")
            else result = buildAgenda(title, date, start, attendees, items)
        }
        if (result.isNotBlank()) {
            SectionLabel("Agenda")
            CardBox(Modifier.fillMaxWidth()) { Text(result, color = Ink,
                fontSize = 14.sp, lineHeight = 21.sp) }
            Spacer(Modifier.height(10.dp))
            CopySaveRow(result, "meeting-agenda", "Meeting Agenda", update, toast)
        }
    }
}

@Composable
fun DailyPlannerScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                       back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    var tasks by rememberRestoredValue("planner-tasks", emptyList<Pair<String, Boolean>>())
    var newTask by remember { mutableStateOf("") }
    var remindTime by rememberRestoredValue("planner-remind", "08:00")
    SimpleScreen("Daily Planner",
        "Today's to-do list with a reminder notification. (Habits live in Habit " +
            "Tracker, focus sessions in Pomodoro — this is your day plan.)", back) {
        ChipRow(listOf("Sample day"), "") {
            tasks = listOf("Morning walk" to false, "Post today's reel" to false,
                "Reply to customer DMs" to false, "Check shop stock" to false,
                "Plan tomorrow's content" to false)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Field(newTask, { newTask = it }, "Add a task") }
            PillButton("Add") {
                if (newTask.isNotBlank()) { tasks = tasks + (newTask.trim() to false); newTask = "" }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (tasks.isEmpty()) Text("No tasks yet — add one or load the sample day.",
            color = Muted, fontSize = 13.sp)
        tasks.forEachIndexed { i, (task, done) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(done, { checked ->
                    tasks = tasks.mapIndexed { j, t -> if (j == i) t.first to checked else t }
                }, colors = CheckboxDefaults.colors(checkedColor = Ink))
                Text(task, color = if (done) Muted else Ink, fontSize = 15.sp,
                    modifier = Modifier.weight(1f))
                PillButton("Delete", dark = false) {
                    tasks = tasks.filterIndexed { j, _ -> j != i } }
            }
        }
        val doneCount = tasks.count { it.second }
        if (tasks.isNotEmpty()) Text("$doneCount of ${tasks.size} done",
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
        SectionLabel("Reminder")
        Field(remindTime, { remindTime = it }, "Remind me at HH:MM")
        Spacer(Modifier.height(10.dp))
        PillButton("Set reminder with my plan", Modifier.fillMaxWidth()) {
            val parts = remindTime.split(":").mapNotNull { it.trim().toIntOrNull() }
            if (parts.size != 2 || parts[0] !in 0..23 || parts[1] !in 0..59)
                toast("Time must be HH:MM, e.g. 08:00")
            else if (tasks.isEmpty()) toast("Add tasks first")
            else {
                schedulePlannerReminder(context, parts[0], parts[1],
                    tasks.joinToString("\n") { (t, done) -> (if (done) "✓ " else "• ") + t })
                toast("Reminder set for $remindTime (notification permission may be needed)")
            }
        }
        Spacer(Modifier.height(10.dp))
        if (tasks.isNotEmpty()) CopySaveRow(
            "Today's plan (${LocalDate.now()}):\n" + tasks.joinToString("\n") {
                (t, done) -> (if (done) "✓ " else "• ") + t },
            "daily-planner", "Daily Planner", update, toast)
    }
}

@Composable
fun WaterTrackerScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                       back: () -> Unit, toast: (String) -> Unit) {
    val today = LocalDate.now().toString()
    var state by rememberRestoredValue("water-state", "$today|0|8")
    val parts = state.split("|")
    var glasses = if (parts.getOrNull(0) == today) parts.getOrNull(1)?.toIntOrNull() ?: 0 else 0
    var goal = parts.getOrNull(2)?.toIntOrNull() ?: 8
    fun save() { state = "$today|$glasses|$goal" }
    SimpleScreen("Water Tracker",
        "Tap + for every glass. Goal resets daily; save your day log anytime. " +
            "(Other habits: Habit Tracker.)", back) {
        CardBox(Modifier.fillMaxWidth()) {
            Text("$glasses / $goal glasses", fontSize = 28.sp,
                fontWeight = FontWeight.Bold, color = Ink)
            Text(when {
                glasses >= goal -> "Goal reached — great hydration today!"
                glasses >= goal / 2 -> "Halfway there, keep sipping."
                else -> "Start with one glass now."
            }, color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("− Glass", Modifier.weight(1f), dark = false) {
                    glasses = (glasses - 1).coerceAtLeast(0); save() }
                PillButton("+ Glass", Modifier.weight(1f)) {
                    glasses++; save()
                    if (glasses == goal) toast("Water goal reached!") }
            }
        }
        SectionLabel("Daily goal (glasses)")
        ChipRow(listOf("6", "8", "10", "12"), goal.toString()) {
            goal = it.toInt(); save() }
        Spacer(Modifier.height(14.dp))
        CopySaveRow("Water log $today: $glasses/$goal glasses",
            "water-tracker", "Water Tracker", update, toast)
    }
}

@Composable
fun UnitPriceScreen(back: () -> Unit, toast: (String) -> Unit) {
    var unit by rememberRestoredValue("unit-price-unit", "kg")
    val rows = remember { mutableStateListOf(
        Triple("A", "", ""), Triple("B", "", ""), Triple("C", "", "")) }
    var result by remember { mutableStateOf<List<UnitPriceRow>>(emptyList()) }
    SimpleScreen("Unit Price Compare",
        "Compare pack sizes fairly — price per unit, cheapest highlighted.", back) {
        ChipRow(listOf("Sample: rice"), "") {
            unit = "kg"
            rows[0] = Triple("5 kg bag", "650", "5")
            rows[1] = Triple("10 kg bag", "1200", "10")
            rows[2] = Triple("25 kg bag", "2750", "25")
        }
        Spacer(Modifier.height(12.dp))
        Field(unit, { unit = it }, "Unit (kg / litre / piece…)")
        rows.forEachIndexed { i, (label, price, qty) ->
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1.2f)) { Field(label,
                    { rows[i] = Triple(it, price, qty) }, "Option ${i + 1}") }
                Box(Modifier.weight(1f)) { Field(price,
                    { rows[i] = Triple(label, it, qty) }, "Price Rs") }
                Box(Modifier.weight(1f)) { Field(qty,
                    { rows[i] = Triple(label, price, it) }, "Qty ($unit)") }
            }
        }
        Spacer(Modifier.height(14.dp))
        PillButton("Compare", Modifier.fillMaxWidth()) {
            result = compareUnitPrices(rows.map {
                Triple(it.first, it.second.toDoubleOrNull() ?: 0.0,
                    it.third.toDoubleOrNull() ?: 0.0) })
            if (result.isEmpty()) toast("Enter price and quantity for at least one option")
        }
        result.forEach { r ->
            Spacer(Modifier.height(10.dp))
            CardBox(Modifier.fillMaxWidth()) {
                Text("${r.label} — Rs ${"%.2f".format(r.perUnit)} per $unit" +
                    if (r.isCheapest) "  ★ CHEAPEST" else "",
                    fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 15.sp)
                Text("Rs ${r.price} for ${r.qty} $unit" +
                    if (r.savingVsDearestPct > 0)
                        " · saves ${"%.1f".format(r.savingVsDearestPct)}% vs dearest" else "",
                    color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun LoanVsRentScreen(back: () -> Unit, toast: (String) -> Unit) {
    var price by rememberRestoredValue("lvr-price", "")
    var down by rememberRestoredValue("lvr-down", "20")
    var rate by rememberRestoredValue("lvr-rate", "10")
    var years by rememberRestoredValue("lvr-years", "20")
    var rent by rememberRestoredValue("lvr-rent", "")
    var rentInc by rememberRestoredValue("lvr-rentinc", "5")
    var appr by rememberRestoredValue("lvr-appr", "6")
    var maint by rememberRestoredValue("lvr-maint", "1")
    var result by remember { mutableStateOf<LoanVsRentResult?>(null) }
    fun money(v: Double) = "Rs " + "%,d".format(v.roundToLong())
    SimpleScreen("Loan vs Rent",
        "Buy with a home loan vs keep renting — EMI, interest, rent growth and " +
            "home value over the same years. Estimate only, not financial advice.", back) {
        ChipRow(listOf("Sample: Kathmandu flat"), "") {
            price = "12000000"; down = "20"; rate = "10"; years = "20"
            rent = "35000"; rentInc = "5"; appr = "6"; maint = "1"
        }
        Spacer(Modifier.height(12.dp))
        Field(price, { price = it }, "Home price (Rs)")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Field(down, { down = it }, "Down payment %") }
            Box(Modifier.weight(1f)) { Field(rate, { rate = it }, "Loan interest %/yr") }
            Box(Modifier.weight(1f)) { Field(years, { years = it }, "Years") }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Field(rent, { rent = it }, "Monthly rent (Rs)") }
            Box(Modifier.weight(1f)) { Field(rentInc, { rentInc = it }, "Rent rise %/yr") }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Field(appr, { appr = it }, "Home value rise %/yr") }
            Box(Modifier.weight(1f)) { Field(maint, { maint = it }, "Maintenance %/yr") }
        }
        Spacer(Modifier.height(14.dp))
        PillButton("Compare buy vs rent", Modifier.fillMaxWidth()) {
            val p = price.toDoubleOrNull(); val rnt = rent.toDoubleOrNull()
            val y = years.toIntOrNull()
            if (p == null || p <= 0 || rnt == null || rnt <= 0 || y == null || y <= 0)
                toast("Enter home price, rent and years")
            else result = loanVsRent(p, down.toDoubleOrNull() ?: 20.0,
                rate.toDoubleOrNull() ?: 10.0, y, rnt,
                rentInc.toDoubleOrNull() ?: 5.0, appr.toDoubleOrNull() ?: 6.0,
                maint.toDoubleOrNull() ?: 1.0)
        }
        result?.let { r ->
            Spacer(Modifier.height(14.dp))
            CardBox(Modifier.fillMaxWidth()) {
                Text(r.verdict, fontWeight = FontWeight.Bold, color = Ink, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Text("Monthly EMI: ${money(r.emi)}", color = Ink, fontSize = 14.sp)
                Text("Total interest: ${money(r.totalInterest)}", color = Muted, fontSize = 13.sp)
                Text("Net cost of buying: ${money(r.buyNetCost)}", color = Ink, fontSize = 14.sp)
                Text("Total rent paid: ${money(r.rentTotalCost)}", color = Ink, fontSize = 14.sp)
                Text("Home value at end: ${money(r.homeValueAtEnd)}", color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun NepaliCalendarScreen(back: () -> Unit, toast: (String) -> Unit) {
    val today = LocalDate.now()
    var bsInput by rememberRestoredValue("bs-input",
        adToBs(today)?.let { "${it.year}-${it.month}-${it.day}" } ?: "2083-1-1")
    var adInput by rememberRestoredValue("ad-input", today.toString())
    var result by rememberRestoredValue("bs-result", "")
    SimpleScreen("Nepali Calendar",
        "BS ⇄ AD converter + festival countdown. Supported range BS " +
            "${BS_MONTH_DAYS.keys.min()}–${BS_MONTH_DAYS.keys.max()} (published month " +
            "lengths; later years are projections and may shift a day).", back) {
        adToBs(today)?.let { bs ->
            CardBox(Modifier.fillMaxWidth()) {
                Text("Today: $bs", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp)
                Text("$today AD · ${today.dayOfWeek}", color = Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(12.dp))
        }
        Field(bsInput, { bsInput = it }, "BS date YYYY-M-D (e.g. 2083-8-23)")
        Spacer(Modifier.height(10.dp))
        PillButton("BS → AD", Modifier.fillMaxWidth()) {
            val p = bsInput.split("-").mapNotNull { it.trim().toIntOrNull() }
            val ad = if (p.size == 3) bsToAd(BsDate(p[0], p[1], p[2])) else null
            result = if (ad != null) "${BsDate(p[0], p[1], p[2])} = $ad AD (${ad.dayOfWeek})"
                else "Invalid or out of supported range BS " +
                    "${BS_MONTH_DAYS.keys.min()}–${BS_MONTH_DAYS.keys.max()}"
        }
        Spacer(Modifier.height(14.dp))
        Field(adInput, { adInput = it }, "AD date YYYY-MM-DD")
        Spacer(Modifier.height(10.dp))
        PillButton("AD → BS", Modifier.fillMaxWidth(), dark = false) {
            val ad = runCatching { LocalDate.parse(adInput.trim()) }.getOrNull()
            val bs = ad?.let { adToBs(it) }
            result = when {
                ad == null -> "Date must be YYYY-MM-DD"
                bs == null -> "Out of supported range (BS " +
                    "${BS_MONTH_DAYS.keys.min()}–${BS_MONTH_DAYS.keys.max()})"
                else -> "$ad AD = $bs (${ad.dayOfWeek})"
            }
        }
        if (result.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            CardBox(Modifier.fillMaxWidth()) {
                Text(result, fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 15.sp)
            }
        }
        SectionLabel("Festival countdown")
        festivalCountdowns(today).forEach { (name, days) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Text(name, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(if (days == 0L) "Today!" else "in $days days",
                    color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text("* Lunar festivals (Dashain/Tihar/Holi) shift each year — dates shown " +
            "are approximate; confirm from the official patro.", color = Muted,
            fontSize = 12.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(top = 8.dp))
    }
}
