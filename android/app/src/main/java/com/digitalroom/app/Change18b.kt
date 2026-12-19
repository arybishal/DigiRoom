package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

// =====================================================================
// Change #18 UI (part 2) — Job tools + Productivity. Same white/black
// minimal system; AI via default provider, the rest on-device.
// =====================================================================

// ---------- JD Matcher (deep, vs CV) ----------
@Composable
fun JdMatcherScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit,
                    goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var cvText by remember { mutableStateOf("") }
    var jd by remember { mutableStateOf("") }
    var local by remember { mutableStateOf("") }
    var aiOut by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    Screen("JD Matcher", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-jd-matcher")) {
            item {
                Intro18("Deep match between a job description and your CV: keywords, " +
                    "must-haves, seniority — locally first, then AI tailoring that " +
                    "never invents experience.")
                if (d.cvs.isNotEmpty()) {
                    SectionLabel("Use a saved CV")
                    ChipRow(d.cvs.map { it.title.ifBlank { "My CV" } }, "") { title ->
                        d.cvs.firstOrNull { it.title.ifBlank { "My CV" } == title }?.let {
                            cvText = cvPlainText(it); toast("CV loaded")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Field(cvText, { cvText = it }, "Your CV text", singleLine = false, minLines = 6)
                Spacer(Modifier.height(10.dp))
                Field(jd, { jd = it }, "Job description", singleLine = false, minLines = 6)
                Spacer(Modifier.height(8.dp))
                PillButton("Load sample JD", Modifier.fillMaxWidth(), dark = false) {
                    jd = "Digital Marketer (2+ years experience)\n" +
                        "Must have: Meta Ads and Google Ads experience.\n" +
                        "Required: SEO, content writing, analytics reporting.\n" +
                        "Responsibilities: run campaigns, grow Instagram and TikTok, " +
                        "weekly performance reports, email marketing."
                }
                Spacer(Modifier.height(12.dp))
                PillButton("Analyse match (on-device)", Modifier.fillMaxWidth()) {
                    if (cvText.isBlank() || jd.isBlank()) {
                        toast("CV and job description both needed"); return@PillButton
                    }
                    local = jdMatchText(jdMatch(cvText, jd))
                }
                if (local.isNotBlank())
                    JobOutputBox("Match analysis", local, { local = it }, toast, 9)
                Spacer(Modifier.height(14.dp))
                GenerateButton(d, busy, "AI deep tailoring", goWorkspace) {
                    if (cvText.isBlank() || jd.isBlank()) {
                        toast("CV and job description both needed"); return@GenerateButton
                    }
                    busy = true
                    run(change18Prompt("jd-matcher", mapOf("cv" to cvText, "jd" to jd)),
                        { aiOut = it.trim() }) { busy = false }
                }
                if (aiOut.isNotBlank()) {
                    JobOutputBox("AI tailoring plan", aiOut, { aiOut = it }, toast, 10)
                    Spacer(Modifier.height(10.dp))
                    PillButton("Save plan", Modifier.fillMaxWidth(), dark = false) {
                        update { data -> data.copy(savedSnippets = addSnippet(data.savedSnippets,
                            Snippet(newId(), "jd-matcher", "JD Matcher", aiOut.trim(),
                                data.activeBrandId, System.currentTimeMillis()))) }
                        toast("Saved")
                    }
                }
                SavedSnippets("jd-matcher", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Portfolio Page Maker (HTML export) ----------
@Composable
fun PortfolioScreen(d: AppData, back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf("") }
    var projects by remember { mutableStateOf(
        "Instagram growth for a fashion shop | Grew 2k → 40k followers in 8 months with reels + Meta ads\n" +
        "WordPress blog | 60+ SEO articles ranking for local keywords") }
    var links by remember { mutableStateOf(
        "LinkedIn | https://linkedin.com/in/you\nWhatsApp | https://wa.me/9779800000000") }
    var theme by remember { mutableStateOf("White") }
    fun html() = portfolioHtml(name.trim(), role.trim(), about.trim(),
        parseSkillList(skills),
        projects.lines().mapNotNull { line ->
            val parts = line.split('|', limit = 2).map { it.trim() }
            if (parts[0].isBlank()) null else parts[0] to (parts.getOrNull(1) ?: "")
        },
        parseLinkLines(links), theme == "Black")
    Screen("Portfolio Page Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-portfolio")) {
            item {
                Intro18("A one-page portfolio as a single HTML file — host it free anywhere " +
                    "and share the link with employers.")
                if (d.cvs.isNotEmpty()) {
                    PillButton("Fill from my CV", Modifier.fillMaxWidth(), dark = false) {
                        val cv = d.cvs.first()
                        name = cv.fullName; role = cv.jobTitle; about = cv.summary
                        skills = cv.skills
                        links = listOfNotNull(
                            cv.links.takeIf { it.isNotBlank() }?.let { "Profile | $it" },
                            cv.email.takeIf { it.isNotBlank() }?.let { "Email | mailto:$it" }
                        ).joinToString("\n").ifBlank { links }
                        toast("Filled from ${cv.title}")
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Field(name, { name = it }, "Your name")
                Spacer(Modifier.height(10.dp))
                Field(role, { role = it }, "Role (e.g. Digital Marketer)")
                Spacer(Modifier.height(10.dp))
                Field(about, { about = it }, "About you", singleLine = false, minLines = 3)
                Spacer(Modifier.height(10.dp))
                Field(skills, { skills = it }, "Skills (comma separated)",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Field(projects, { projects = it }, "Projects — Title | result, one per line",
                    singleLine = false, minLines = 4)
                Spacer(Modifier.height(10.dp))
                Field(links, { links = it }, "Links — Label | URL, one per line",
                    singleLine = false, minLines = 3)
                SectionLabel("Theme")
                ChipRow(listOf("White", "Black"), theme) { theme = it }
                Spacer(Modifier.height(14.dp))
                PillButton("Export HTML portfolio", Modifier.fillMaxWidth()) {
                    if (name.isBlank()) { toast("Your name needed"); return@PillButton }
                    shareHtmlFile(context, html(), "portfolio.html", toast)
                }
                Spacer(Modifier.height(8.dp))
                PillButton("Copy HTML code", Modifier.fillMaxWidth(), dark = false) {
                    clipboard.setText(AnnotatedString(html())); toast("HTML copied")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Skill Gap Planner ----------
@Composable
fun SkillGapScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit,
                   goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var role by remember { mutableStateOf("Digital Marketer") }
    var current by remember { mutableStateOf("Canva, CapCut, Instagram, Facebook Ads") }
    var target by remember { mutableStateOf(
        "Meta Ads, Google Ads, SEO, GA4 Analytics, Email Marketing, WordPress, Copywriting") }
    var hours by remember { mutableStateOf("7") }
    var local by remember { mutableStateOf("") }
    var gapText by remember { mutableStateOf("") }
    var aiOut by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    Screen("Skill Gap Planner", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-skill-gap")) {
            item {
                Intro18("Compare your skills with the target role, see the gap and a " +
                    "week-by-week plan at your pace.")
                Field(role, { role = it }, "Target role")
                Spacer(Modifier.height(10.dp))
                Field(current, { current = it }, "Your current skills (comma separated)",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Field(target, { target = it }, "Skills the role needs (comma separated)",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Field(hours, { hours = it }, "Learning hours per week")
                Spacer(Modifier.height(12.dp))
                PillButton("Analyse gap", Modifier.fillMaxWidth()) {
                    val r = skillGap(current, target, num18(hours))
                    local = skillGapText(r); gapText = r.gap.joinToString(", ")
                }
                if (local.isNotBlank())
                    JobOutputBox("Gap analysis", local, { local = it }, toast, 8)
                Spacer(Modifier.height(14.dp))
                GenerateButton(d, busy, "AI learning plan", goWorkspace) {
                    busy = true
                    run(change18Prompt("skill-gap", mapOf("role" to role, "current" to current,
                        "gap" to gapText.ifBlank { target }, "hours" to hours)),
                        { aiOut = it.trim() }) { busy = false }
                }
                if (aiOut.isNotBlank()) {
                    JobOutputBox("Learning plan", aiOut, { aiOut = it }, toast, 10)
                    Spacer(Modifier.height(10.dp))
                    PillButton("Save plan", Modifier.fillMaxWidth(), dark = false) {
                        update { data -> data.copy(savedSnippets = addSnippet(data.savedSnippets,
                            Snippet(newId(), "skill-gap", "Skill Gap Planner", aiOut.trim(),
                                data.activeBrandId, System.currentTimeMillis()))) }
                        toast("Saved")
                    }
                }
                SavedSnippets("skill-gap", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Salary Slip Analyzer ----------
@Composable
fun SalarySlipScreen(back: () -> Unit, toast: (String) -> Unit) {
    var slip by remember { mutableStateOf(
        "Basic salary 40000\nHouse rent allowance 8000\nTransport 3000\n" +
        "Provident fund 4000\nIncome tax 2500\nNet salary 44500") }
    var currency by remember { mutableStateOf("Rs ") }
    var output by remember { mutableStateOf("") }
    Screen("Salary Slip Analyzer", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-salary-slip")) {
            item {
                Intro18("Paste your payslip lines — DigiRoom separates earnings and " +
                    "deductions, checks the net and flags anything odd. Nothing leaves your phone.")
                Field(slip, { slip = it }, "Payslip lines — Label amount, one per line",
                    singleLine = false, minLines = 8)
                SectionLabel("Currency")
                ChipRow(listOf("Rs ", "AED ", "$", "₹"), currency) { currency = it }
                Spacer(Modifier.height(12.dp))
                PillButton("Analyse slip", Modifier.fillMaxWidth()) {
                    output = salarySlipText(parseSalarySlip(slip), currency)
                }
                if (output.isNotBlank())
                    JobOutputBox("Analysis", output, { output = it }, toast, 9)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Remote Job Toolkit ----------
@Composable
fun RemoteToolkitScreen(back: () -> Unit, toast: (String) -> Unit) {
    var home by remember { mutableStateOf("Kathmandu") }
    var other by remember { mutableStateOf("New York") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var time by remember { mutableStateOf("10:00") }
    var output by remember { mutableStateOf("") }
    Screen("Remote Job Toolkit", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-remote")) {
            item {
                Intro18("Plan across timezones: convert meeting times and find the shared " +
                    "9–5 overlap before you accept a remote role.")
                SectionLabel("You are in")
                ChipRow(REMOTE_ZONES.map { it.second }, home) { home = it }
                SectionLabel("Company / team in")
                ChipRow(REMOTE_ZONES.map { it.second }, other) { other = it }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(date, { date = it }, "Date (yyyy-MM-dd)", Modifier.weight(1f))
                    Field(time, { time = it }, "Your time (HH:mm)", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                PillButton("Plan it", Modifier.fillMaxWidth()) {
                    val homeZone = REMOTE_ZONES.first { it.second == home }.first
                    val otherZone = REMOTE_ZONES.first { it.second == other }.first
                    val parsedDate = parseIso(date.trim()) ?: LocalDate.now()
                    val parsedTime = try { LocalTime.parse(time.trim()) }
                        catch (_: Exception) { LocalTime.of(10, 0) }
                    output = remoteToolkitText(homeZone, otherZone, parsedDate, parsedTime)
                }
                if (output.isNotBlank())
                    JobOutputBox("Timezone plan", output, { output = it }, toast, 7)
                SectionLabel("All zones right now")
                REMOTE_ZONES.forEach { (zone, name) ->
                    val now = java.time.ZonedDateTime.now(java.time.ZoneId.of(zone))
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Text(name, fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
                        Text(now.format(java.time.format.DateTimeFormatter
                            .ofPattern("EEE h:mm a", java.util.Locale.US)) +
                            " · " + zoneOffsetLabel(zone),
                            color = Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Meeting Notes to Tasks ----------
@Composable
fun MeetingTasksScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit,
                       goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var notes by remember { mutableStateOf(
        "Decision: launch the Dashain campaign on 1 October.\n" +
        "TODO: Bishal to prepare ad creatives by Friday\n" +
        "Sita: send price list to the client by tomorrow\n" +
        "- [ ] Book the product photoshoot\n" +
        "Agreed: weekly report every Monday.") }
    var decisions by remember { mutableStateOf<List<String>>(emptyList()) }
    var aiOut by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf("") }
    val run = rememberAiRunner(d, toast)
    Screen("Meeting Notes to Tasks", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-meeting-tasks")) {
            item {
                Intro18("Paste meeting notes — action items become a saved task list " +
                    "(TODO / - [ ] / Name: task lines), decisions are pulled out separately.")
                Field(notes, { notes = it }, "Meeting notes", singleLine = false, minLines = 7)
                Spacer(Modifier.height(12.dp))
                PillButton("Extract tasks", Modifier.fillMaxWidth()) {
                    val parsed = parseMeetingNotes(notes)
                    decisions = parsed.decisions
                    val existing = d.meetingTasks.map { it.title.lowercase() }.toSet()
                    val fresh = parsed.tasks
                        .filter { it.title.lowercase() !in existing }
                        .map { it.copy(id = newId(), createdAt = System.currentTimeMillis()) }
                    update { it.copy(meetingTasks = fresh + it.meetingTasks) }
                    toast("${fresh.size} tasks added, ${parsed.decisions.size} decisions found")
                }
                if (decisions.isNotEmpty()) {
                    SectionLabel("Decisions")
                    decisions.forEach {
                        Text("• $it", color = Ink, fontSize = 14.sp, lineHeight = 20.sp,
                            modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                GenerateButton(d, busy, "AI clean summary", goWorkspace) {
                    if (notes.isBlank()) { toast("Paste notes first"); return@GenerateButton }
                    busy = true
                    run(change18Prompt("meeting-tasks", mapOf("notes" to notes)),
                        { aiOut = it.trim() }) { busy = false }
                }
                if (aiOut.isNotBlank())
                    JobOutputBox("AI summary", aiOut, { aiOut = it }, toast, 9)
                SectionLabel("Tasks (${d.meetingTasks.count { !it.done }} open)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Field(manual, { manual = it }, "Add a task", Modifier.weight(1f))
                    PillButton("Add") {
                        if (manual.isBlank()) { toast("Write the task"); return@PillButton }
                        update { it.copy(meetingTasks = listOf(TaskItem(newId(),
                            manual.trim(), "", extractDue(manual), false, "Manual",
                            System.currentTimeMillis())) + it.meetingTasks) }
                        manual = ""
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (d.meetingTasks.isEmpty())
                    Text("No tasks yet — extract from notes above.", color = Muted, fontSize = 13.sp)
            }
            items(d.meetingTasks, key = { it.id }, contentType = { "meeting-task" }) { task ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            update { data -> data.copy(meetingTasks = data.meetingTasks.map {
                                if (it.id == task.id) it.copy(done = !it.done) else it }) }
                        }) {
                            Icon(if (task.done) Icons.Filled.CheckCircle
                                else Icons.Filled.RadioButtonUnchecked,
                                "Done", tint = if (task.done) Green else Muted)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(task.title, fontSize = 15.sp, color = Ink,
                                fontWeight = FontWeight.SemiBold)
                            val meta = listOf(task.owner, task.due.takeIf { it.isNotBlank() }
                                ?.let { "due $it" } ?: "", task.source)
                                .filter { it.isNotBlank() }.joinToString(" · ")
                            if (meta.isNotBlank()) Text(meta, color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = {
                            update { it.copy(meetingTasks =
                                it.meetingTasks.filter { x -> x.id != task.id }) }
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Decision Maker ----------
@Composable
fun DecisionScreen(back: () -> Unit, toast: (String) -> Unit) {
    var options by remember { mutableStateOf(
        "Freelance: income=7, freedom=9, risk=4\nFull-time job: income=8, freedom=5, risk=8") }
    var weights by remember { mutableStateOf("income=2, freedom=1, risk=1") }
    var ranked by remember { mutableStateOf<List<DecisionOption>>(emptyList()) }
    var picked by remember { mutableStateOf("") }
    Screen("Decision Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-decision")) {
            item {
                Intro18("Score options against what matters to you (higher = better, " +
                    "so score \"low risk\" high). Or list plain options and let the wheel decide.")
                Field(options, { options = it },
                    "Options — Name: criterion=score, one per line",
                    singleLine = false, minLines = 4)
                Spacer(Modifier.height(10.dp))
                Field(weights, { weights = it }, "Weights — criterion=weight")
                Spacer(Modifier.height(12.dp))
                PillButton("Score my options", Modifier.fillMaxWidth()) {
                    ranked = scoreDecision(options, weights)
                    if (ranked.isEmpty()) toast("Add at least one option")
                }
                ranked.forEachIndexed { i, opt ->
                    CardBox(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}. ${opt.name}", fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp, color = Ink, modifier = Modifier.weight(1f))
                            Text(fmtNum(opt.score, 1), fontWeight = FontWeight.Bold,
                                fontSize = 18.sp, color = Ink)
                        }
                        Text(opt.detail, color = Muted, fontSize = 13.sp)
                        if (i == 0) Text("Best score with your weights.",
                            color = Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                }
                SectionLabel("Can't decide? Spin it")
                PillButton("Pick one for me", Modifier.fillMaxWidth(), dark = false) {
                    val names = options.lines().map { it.substringBefore(':').trim() }
                        .filter { it.isNotBlank() }
                    picked = pickDecision(names, System.nanoTime()) ?: ""
                    if (picked.isBlank()) toast("Add options first")
                }
                if (picked.isNotBlank())
                    Text("→ $picked", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        color = Ink, modifier = Modifier.padding(top = 14.dp))
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Habit Tracker ----------
@Composable
fun HabitScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                back: () -> Unit, toast: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("5") }
    val today = LocalDate.now()
    Screen("Habit Tracker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-habits")) {
            item {
                Intro18("Simple daily habits with streaks. Tap a day dot to mark it done — " +
                    "saved in DigiRoom and included in backups.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Field(name, { name = it }, "New habit (e.g. Post 1 reel)", Modifier.weight(1f))
                    Field(target, { target = it }, "×/week", Modifier.width(90.dp))
                }
                Spacer(Modifier.height(10.dp))
                PillButton("Add habit", Modifier.fillMaxWidth()) {
                    if (name.isBlank()) { toast("Name the habit"); return@PillButton }
                    update { it.copy(habits = listOf(HabitItem(newId(), name.trim(),
                        (target.toIntOrNull() ?: 5).coerceIn(1, 7), emptyList(),
                        System.currentTimeMillis())) + it.habits) }
                    name = ""; toast("Habit added")
                }
                if (d.habits.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    PillButton("Add sample habits", Modifier.fillMaxWidth(), dark = false) {
                        val samples = listOf("Post 1 piece of content" to 5,
                            "30 min learning" to 5, "Exercise" to 4, "No phone first hour" to 6)
                        update { data -> data.copy(habits = samples.map { (n, t) ->
                            HabitItem(newId(), n, t, emptyList(),
                                System.currentTimeMillis()) } + data.habits) }
                    }
                }
                SectionLabel("Your habits (${d.habits.size})")
            }
            items(d.habits, key = { it.id }, contentType = { "habit" }) { habit ->
                val streak = habitStreak(habit.doneDates, today)
                val week = habitWeekCount(habit.doneDates, today)
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(habit.name, fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp, color = Ink)
                            Text("Streak $streak day${if (streak == 1) "" else "s"} · " +
                                "this week $week/${habit.targetPerWeek}",
                                color = Muted, fontSize = 13.sp)
                        }
                        IconButton(onClick = {
                            update { it.copy(habits = it.habits.filter { x -> x.id != habit.id }) }
                            toast("Habit deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (6 downTo 0).forEach { backDays ->
                            val day = today.minusDays(backDays.toLong())
                            val iso = day.toString()
                            val done = iso in habit.doneDates
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)) {
                                Box(Modifier.size(38.dp).clip(CircleShape)
                                    .background(if (done) Ink else Soft)
                                    .border(1.dp, Hairline, CircleShape)
                                    .clickable {
                                        update { data -> data.copy(habits = data.habits.map {
                                            if (it.id == habit.id) toggleHabitDay(it, iso) else it }) }
                                    }, Alignment.Center) {
                                    if (done) Icon(Icons.Filled.Check, "Done",
                                        tint = Color.White, modifier = Modifier.size(18.dp))
                                    else Text(day.dayOfMonth.toString(), color = Muted,
                                        fontSize = 13.sp)
                                }
                                Text(day.dayOfWeek.name.take(1), color = Muted, fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Expense Tracker ----------
@Composable
fun ExpenseScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                  back: () -> Unit, toast: (String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Food") }
    val summary = expenseSummary(d.expenses)
    Screen("Expense Tracker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-expenses")) {
            item {
                Intro18("Quick daily kharcha tracking — totals by category and month, " +
                    "saved on your phone and in backups.")
                CardBox(Modifier.fillMaxWidth()) {
                    Text("This month: ${fmtNum(summary.thisMonth, 0)}",
                        fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
                    Text("Daily average ${fmtNum(summary.dailyAverage, 0)} · " +
                        "all time ${fmtNum(summary.total, 0)} · ${summary.count} entries",
                        color = Muted, fontSize = 13.sp)
                    summary.byCategory.take(5).forEach { (cat, total) ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            Text(cat, fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
                            Text(fmtNum(total, 0), fontSize = 14.sp, color = Muted)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Field(title, { title = it }, "What did you spend on?")
                Spacer(Modifier.height(10.dp))
                Field(amount, { amount = it }, "Amount")
                SectionLabel("Category")
                ChipRow(listOf("Food", "Transport", "Bills", "Shopping", "Work", "Health", "Fun", "Other"),
                    category) { category = it }
                Spacer(Modifier.height(12.dp))
                PillButton("Add expense", Modifier.fillMaxWidth()) {
                    val amt = num18(amount)
                    if (title.isBlank() || amt <= 0) {
                        toast("Title and amount needed"); return@PillButton
                    }
                    update { it.copy(expenses = listOf(ExpenseItem(newId(), title.trim(), amt,
                        category, LocalDate.now().toString(), "",
                        System.currentTimeMillis())) + it.expenses) }
                    title = ""; amount = ""; toast("Expense added")
                }
                SectionLabel("Recent")
                if (d.expenses.isEmpty())
                    Text("No expenses yet.", color = Muted, fontSize = 13.sp)
            }
            items(d.expenses.take(50), key = { it.id }, contentType = { "expense" }) { e ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                            Text("${e.category} · ${e.date}", color = Muted, fontSize = 12.sp)
                        }
                        Text(fmtNum(e.amount, 0), fontWeight = FontWeight.Bold,
                            fontSize = 16.sp, color = Ink)
                        IconButton(onClick = {
                            update { it.copy(expenses = it.expenses.filter { x -> x.id != e.id }) }
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Pomodoro Timer ----------
@Composable
fun PomodoroScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                   back: () -> Unit, toast: (String) -> Unit) {
    var focusMin by remember { mutableStateOf("25") }
    var breakMin by remember { mutableStateOf("5") }
    var longMin by remember { mutableStateOf("15") }
    var phase by remember { mutableStateOf("Focus") }
    var secondsLeft by remember { mutableStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }
    var completedThisRun by remember { mutableStateOf(0) }
    fun durationFor(p: String): Int = when (p) {
        "Focus" -> (focusMin.toIntOrNull() ?: 25).coerceIn(1, 180) * 60
        "Long break" -> (longMin.toIntOrNull() ?: 15).coerceIn(1, 60) * 60
        else -> (breakMin.toIntOrNull() ?: 5).coerceIn(1, 60) * 60
    }
    LaunchedEffect(running, phase) {
        while (running && secondsLeft > 0) {
            delay(1000)
            secondsLeft -= 1
        }
        if (running && secondsLeft <= 0) {
            running = false
            if (phase == "Focus") {
                completedThisRun += 1
                val mins = (focusMin.toIntOrNull() ?: 25).coerceIn(1, 180)
                update { it.copy(pomodoroSessions = it.pomodoroSessions + 1,
                    pomodoroMinutes = it.pomodoroMinutes + mins) }
                toast("Focus done — take a break")
            } else toast("Break over — back to focus")
            phase = pomodoroNextPhase(phase, completedThisRun)
            secondsLeft = durationFor(phase)
        }
    }
    Screen("Pomodoro Timer", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-pomodoro")) {
            item {
                Intro18("Focus in sprints: 25 minutes work, 5 minutes break, long break " +
                    "after 4 rounds. Keep this screen open while it runs.")
                CardBox(Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(phase.uppercase(), color = Muted, fontSize = 13.sp,
                            fontWeight = FontWeight.Bold)
                        Text(pomodoroLabel(secondsLeft), fontSize = 64.sp,
                            fontWeight = FontWeight.Bold, color = Ink)
                        Text("Lifetime: ${d.pomodoroSessions} sessions · " +
                            "${d.pomodoroMinutes} focus minutes",
                            color = Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (running) "Pause" else "Start", Modifier.weight(1f)) {
                        running = !running
                    }
                    PillButton("Reset", Modifier.weight(1f), dark = false) {
                        running = false; phase = "Focus"; secondsLeft = durationFor("Focus")
                    }
                    PillButton("Skip", Modifier.weight(1f), dark = false) {
                        running = false
                        if (phase == "Focus") completedThisRun += 1
                        phase = pomodoroNextPhase(phase, completedThisRun)
                        secondsLeft = durationFor(phase)
                    }
                }
                SectionLabel("Durations (minutes)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(focusMin, { focusMin = it
                        if (!running && phase == "Focus")
                            secondsLeft = (it.toIntOrNull() ?: 25).coerceIn(1, 180) * 60 },
                        "Focus", Modifier.weight(1f))
                    Field(breakMin, { breakMin = it
                        if (!running && phase == "Break")
                            secondsLeft = (it.toIntOrNull() ?: 5).coerceIn(1, 60) * 60 },
                        "Break", Modifier.weight(1f))
                    Field(longMin, { longMin = it
                        if (!running && phase == "Long break")
                            secondsLeft = (it.toIntOrNull() ?: 15).coerceIn(1, 60) * 60 },
                        "Long break", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                ChipRow(listOf("25 / 5", "50 / 10", "15 / 3"), "") { preset ->
                    val parts = preset.split(" / ")
                    focusMin = parts[0]; breakMin = parts[1]
                    running = false; phase = "Focus"; secondsLeft = durationFor("Focus")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
