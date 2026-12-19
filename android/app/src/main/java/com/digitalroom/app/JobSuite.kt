package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

// =====================================================================
// Job suite (#14 + #15): Interview Prep, Application Tracker, LinkedIn
// Headline & Summary, Resignation Letter, Salary Negotiation / Offer
// Comparison, Notice Period Calculator, Experience Calculator.
// Every tool ships pre-made samples/templates: pick one -> it fills the
// editable fields -> edit/use/copy/share. AI (user's key) is optional
// polish on top; calculators and samples work fully offline.
// =====================================================================

// ---------- Shared bits ----------
/**
 * Editable prose output (notes / summary / letter / script). When [d] is
 * supplied the field is a FixWithAiField (grammar/polish + Undo); callers
 * without AppData keep the plain field.
 */
@Composable
fun JobOutputBox(label: String, value: String, onChange: (String) -> Unit,
                 toast: (String) -> Unit, minLines: Int = 7,
                 d: AppData? = null, goWorkspace: (() -> Unit)? = null,
                 contextHint: String = "") {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    SectionLabel(label)
    if (d != null) {
        FixWithAiField(value, onChange, label, d, toast,
            goWorkspace = goWorkspace, singleLine = false, minLines = minLines,
            contextHint = contextHint.ifBlank { label })
    } else {
        Field(value, onChange, label, singleLine = false, minLines = minLines)
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton("Copy", Modifier.weight(1f)) {
            if (value.isBlank()) toast("Nothing to copy yet")
            else { clipboard.setText(AnnotatedString(value)); toast("Copied") }
        }
        PillButton("Share", Modifier.weight(1f), dark = false) {
            if (value.isBlank()) toast("Nothing to share yet")
            else shareText(context, value, label)
        }
    }
}

@Composable
fun SampleCard(title: String, subtitle: String, selected: Boolean,
               modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Card)
        .border(if (selected) 2.dp else 1.dp, if (selected) Ink else Hairline,
            RoundedCornerShape(20.dp))
        .clickable { onClick() }.padding(14.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
        Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(6.dp))
        Text(if (selected) "Loaded below — edit it" else "Tap to preview",
            color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

fun fmtMoney(v: Double): String =
    if (v == v.roundToLong().toDouble()) "%,d".format(v.roundToLong())
    else "%,.2f".format(v)
fun parseMoney(s: String): Double =
    s.replace(",", "").replace(Regex("[^0-9.\\-]"), "").toDoubleOrNull() ?: 0.0

// ---------- Template preview helpers (demo autofill + AI fill) ----------

/** Demo-filled tracker entry for a tracker template. */
fun demoTrackerApplication(name: String, tpl: JobApplication): JobApplication =
    tpl.copy(
        company = "Bright Agency", role = "Digital Marketer",
        location = "Dubai, UAE", salary = "AED 6,000-8,000",
        link = "brightagency.example.com/careers",
        notes = when {
            "Referral" in name -> "Referred by: Aisha Khan (Marketing team)\n" +
                "Thank-you message sent: Yes\nNext step: HR screening call"
            "Walk-in" in name -> "Visited office on: ${todayIso()}\n" +
                "Spoke with: Sarah Thomas (HR)\nDocuments given: CV + portfolio"
            else -> "Applied via: Company website\nCV version sent: " +
                "Digital Marketer v2\nContact person: Sarah Thomas (HR)"
        })

fun trackerAiPrompt(templateName: String, details: String): String = """
    Turn these job-application details into tracker fields for a "$templateName" entry.
    Output EXACTLY these lines, nothing else:
    Company: <company or empty>
    Role: <job title or empty>
    Status: <one of Wishlist, Applied, Screening, Interview, Offer, Rejected, Accepted>
    Location: <location or empty>
    Salary: <salary as stated or empty>
    Notes: <short notes: how applied, contact person, next step>
    Never invent a company, salary or date the user did not state.
    Details: $details
""".trimIndent()

/** Parse tracker AI lines; null when nothing usable. */
fun parseAiTracker(text: String, base: JobApplication): JobApplication? {
    fun field(label: String): String = text.lines().firstOrNull {
        it.trim().startsWith("$label:", ignoreCase = true)
    }?.substringAfter(":")?.trim() ?: ""
    val company = field("Company"); val role = field("Role")
    if (company.isBlank() && role.isBlank()) return null
    val status = JOB_STATUSES.firstOrNull {
        it.equals(field("Status"), ignoreCase = true) } ?: base.status
    return base.copy(company = company, role = role, status = status,
        location = field("Location"), salary = field("Salary"),
        notes = field("Notes").ifBlank { base.notes })
}

/** Parse LinkedIn AI output (HEADLINES:/SUMMARY:) into headlines + summary. */
fun parseAiLinkedIn(text: String): Pair<List<String>, String> {
    val parts = text.split("SUMMARY:", ignoreCase = true)
    val headlines = parts.firstOrNull()?.lines()
        ?.map { it.trim().removePrefix("HEADLINES:").trim() }
        ?.filter { it.matches(Regex("^\\d+\\..*")) }
        ?.map { it.replace(Regex("^\\d+\\.\\s*"), "").take(220) }
        ?: emptyList()
    return headlines to (parts.getOrNull(1)?.trim() ?: text.trim())
}

// ---------- Interview Prep: samples (#15) + AI ----------
data class InterviewQ(val question: String, val answer: String, val tip: String)
data class InterviewSampleSet(val role: String, val questions: List<InterviewQ>)

val INTERVIEW_SAMPLES: List<InterviewSampleSet> = listOf(
    InterviewSampleSet("Marketing", listOf(
        InterviewQ("Tell me about a campaign you ran and its result.",
            "Use STAR: I ran a Ramadan Instagram campaign for a retail client (Situation/Task), built 12 reels + Meta ads with a small budget (Action), and reached 250k people with 3.2x ROAS (Result). Replace with your real numbers.",
            "Always end with a number: reach, leads, sales or ROAS."),
        InterviewQ("How do you measure if content is working?",
            "I track reach, saves/shares, profile visits, link clicks and leads weekly, then double down on the top 20% formats and stop what does not convert.",
            "Name the tools: Meta Business Suite, GA4, Search Console."),
        InterviewQ("How would you grow our Instagram from zero?",
            "First I study competitors and audience, set 3 content pillars, post 4-5 reels weekly with strong hooks, reply to every comment, and review analytics every Friday to iterate.",
            "Show a 30-60-90 day plan, not random posting."),
        InterviewQ("What is SEO and how do you use it?",
            "SEO is making pages rank on Google: keyword research, helpful content, titles/meta, internal links and technical basics. I use it so blog posts bring free traffic for months.",
            "Give one keyword example from your niche."),
        InterviewQ("How do you handle a post that gets negative comments?",
            "I reply politely and fast, move personal issues to DM, never argue publicly, and report real problems to the team so we fix the root cause.",
            "Calm + fast + solution. Never delete criticism unless abusive."),
        InterviewQ("Why should we hire you?",
            "I combine content, ads and analytics in one person, I have [X years] experience with [your niche], and I focus on sales results, not just likes.",
            "Match their job post words to your proof."))),
    InterviewSampleSet("Developer", listOf(
        InterviewQ("Explain a project you built end to end.",
            "I built [app] with Kotlin/Compose: planned features, designed the database, wrote the code, tested edge cases and shipped it. The hardest part was [problem], solved by [solution].",
            "Structure: problem -> your role -> tech -> result."),
        InterviewQ("How do you debug a bug you cannot reproduce?",
            "I add logs, check recent changes, test on different versions/devices, write a small reproduction case, then fix and add a regression test.",
            "Show a process, not guessing."),
        InterviewQ("What is the difference between val and var in Kotlin?",
            "val is read-only after assignment, var can change. Prefer val for safety; use var only when state truly changes.",
            "Short, correct, with a preference and reason."),
        InterviewQ("How do you keep code clean in a team?",
            "Small functions, clear names, code reviews, tests for core logic, and following the project's existing patterns instead of inventing new ones.",
            "Mention Git branches and pull requests."),
        InterviewQ("Tell me about a time you missed a deadline.",
            "I underestimated [task]. I told my lead early, cut scope to the must-haves, shipped the core on time and finished the rest next sprint. Now I break work into smaller estimates.",
            "Honesty + early communication + lesson."),
        InterviewQ("How do you learn a new technology fast?",
            "I read the official docs, build a small project, then apply it to a real feature and review my code against examples from experienced developers.",
            "Give a recent example."))),
    InterviewSampleSet("Sales", listOf(
        InterviewQ("How do you handle a customer who says 'too expensive'?",
            "I ask what they compare it with, restate the value and result, offer a smaller starting option, and never drop price before understanding the real objection.",
            "Objection = missing information, not rejection."),
        InterviewQ("Tell me about your best sale.",
            "A client was unsure about [product]. I listened, showed [proof/demo], followed up twice with helpful info, and closed [amount] — then they renewed/referred others.",
            "Numbers + follow-up story."),
        InterviewQ("How do you find new leads?",
            "Referrals from happy clients, walk-ins/social media DMs, partnerships, and re-contacting old enquiries. I log every lead and follow up on a schedule.",
            "Mention your tracker/CRM habit."),
        InterviewQ("What if you miss your monthly target?",
            "I check my funnel: leads, calls, meetings, closing rate. Usually one stage is weak; I fix that first and increase daily activity instead of waiting.",
            "Show funnel thinking."),
        InterviewQ("Why do customers buy from you?",
            "I listen first, recommend honestly even if it is the cheaper option, and follow up after the sale. Trust brings repeat business.",
            "Trust > pressure."),
        InterviewQ("Sell me this pen.",
            "First: what do you use a pen for daily? Then connect: this one writes smoothly for long notes, never leaks in your pocket, and lasts [X] months — shall I pack one?",
            "Ask needs before features."))),
    InterviewSampleSet("Designer", listOf(
        InterviewQ("Walk me through your design process.",
            "Understand the goal and audience, research references, sketch wireframes, design in Figma, get feedback, iterate, then hand off with assets and specs.",
            "Goal first, tools second."),
        InterviewQ("How do you handle feedback you disagree with?",
            "I ask what problem they see, test both options if possible, explain my reasoning with user goals, and accept the final call professionally.",
            "Never make it personal."),
        InterviewQ("What makes a design good?",
            "It solves the user's problem clearly: strong hierarchy, readable type, enough contrast, consistent spacing, and one clear action per screen.",
            "Mention accessibility: contrast, tap targets."),
        InterviewQ("Show me a design you improved.",
            "This landing page had low clicks. I simplified the headline, moved the CTA above the fold and increased contrast; clicks improved by [X%].",
            "Before/after + result."),
        InterviewQ("Which tools do you use daily?",
            "Figma for UI, Photoshop/Illustrator for graphics, Canva for quick social posts, and I keep files organised with named layers and components.",
            "Match tools in their job post."),
        InterviewQ("How do you design for social media fast?",
            "Templates with brand colours/fonts, batch-create weekly content, strong first-frame hook, readable text at small size, then check analytics and repeat winners.",
            "Speed + system, not one-off art."))),
    InterviewSampleSet("Fresher", listOf(
        InterviewQ("Tell me about yourself.",
            "I recently completed [degree/course] in [field]. During my studies I did [project/internship] where I learned [skills]. I am looking for my first role where I can grow and contribute from day one.",
            "Past -> skills -> why this job. Keep under 90 seconds."),
        InterviewQ("You have no experience. Why hire you?",
            "I may be new, but I have practised [skills] through projects, I learn fast, and I am reliable. Give me a task and I will show you my work quality.",
            "Proof projects beat promises."),
        InterviewQ("What are your strengths and weaknesses?",
            "Strength: I am organised and finish what I start — for example [example]. Weakness: I used to [real weakness]; I am improving by [action].",
            "Real weakness + action, not 'I am a perfectionist'."),
        InterviewQ("Where do you see yourself in 3 years?",
            "Growing into a skilled [role] who handles work independently and helps train new joiners, ideally in this company.",
            "Show ambition + loyalty."),
        InterviewQ("Are you willing to learn new tools?",
            "Yes — I taught myself [tool] online for my project, and I enjoy learning. I can start training immediately.",
            "Give one self-taught example."),
        InterviewQ("Do you have any questions for us?",
            "Yes: What does success look like in the first 3 months? Who will train me? What are the next steps in the process?",
            "Always ask 2-3 questions."))),
    InterviewSampleSet("Manager", listOf(
        InterviewQ("How do you manage a team that misses deadlines?",
            "I find the root cause — unclear tasks, overload or blockers — then set weekly priorities, short daily check-ins and clear owners with dates.",
            "Systems, not blame."),
        InterviewQ("Tell me about a difficult team member.",
            "I spoke privately, listened first, agreed clear expectations and support, reviewed progress weekly, and performance improved / we made a fair decision.",
            "Private, documented, fair."),
        InterviewQ("How do you prioritise when everything is urgent?",
            "Impact vs effort: customer/revenue impact first, delegate what others can do, say no with reasons, and communicate trade-offs to stakeholders early.",
            "Show a framework."),
        InterviewQ("How do you measure your team's success?",
            "Clear KPIs per role, weekly review of numbers, quality checks, and customer feedback — plus team growth, not only output.",
            "Numbers + people."),
        InterviewQ("Describe a decision you made with incomplete data.",
            "I gathered what data existed, weighed risks, chose the reversible option, set a review date, and adjusted when real results came in.",
            "Reversible vs irreversible decisions."),
        InterviewQ("Why do you want to manage here?",
            "Your team is growing in [area], which matches my experience building [result]. I want to build systems and people, not just manage tasks.",
            "Connect their stage to your proof.")))
)

fun interviewSample(role: String): InterviewSampleSet =
    INTERVIEW_SAMPLES.firstOrNull { it.role == role } ?: INTERVIEW_SAMPLES[0]

fun interviewPrompt(role: String, level: String, jobDescription: String,
                    count: Int): String = """
    Create $count interview questions with strong sample answers for a
    $level $role candidate.
    ${if (jobDescription.isNotBlank()) "Job description:\n${jobDescription.take(3000)}" else ""}
    Format exactly, repeating:
    Q: <question>
    A: <sample answer in first person, 3-5 lines, with [bracketed placeholders] for personal facts/numbers>
    Tip: <one-line tip>
    Mix: introduction, technical/role skills, scenario, behavioural, closing.
    Never invent the candidate's employers or metrics — use [brackets].
""".trimIndent()

// ---------- Application Tracker ----------
val JOB_STATUSES = listOf("Wishlist", "Applied", "Screening", "Interview",
    "Offer", "Rejected", "Accepted")

fun todayIso(): String = LocalDate.now().toString()
fun plusDaysIso(days: Long): String = LocalDate.now().plusDays(days).toString()
fun parseIso(s: String): LocalDate? =
    try { if (s.isBlank()) null else LocalDate.parse(s.trim()) } catch (e: Exception) { null }
fun isFollowUpDue(app: JobApplication, today: String = todayIso()): Boolean {
    val due = parseIso(app.followUpDate) ?: return false
    val now = parseIso(today) ?: return false
    return !due.isAfter(now) && app.status !in setOf("Rejected", "Accepted", "Offer")
}
data class TrackerStats(val total: Int, val active: Int, val interviews: Int,
                        val offers: Int, val followUpsDue: Int, val responseRate: Int)
fun trackerStats(apps: List<JobApplication>, today: String = todayIso()): TrackerStats {
    val applied = apps.count { it.status != "Wishlist" }
    val responded = apps.count {
        it.status in setOf("Screening", "Interview", "Offer", "Accepted") }
    return TrackerStats(
        total = apps.size,
        active = apps.count { it.status !in setOf("Rejected", "Accepted") },
        interviews = apps.count { it.status == "Interview" },
        offers = apps.count { it.status in setOf("Offer", "Accepted") },
        followUpsDue = apps.count { isFollowUpDue(it, today) },
        responseRate = if (applied == 0) 0 else responded * 100 / applied)
}
fun sortedApplications(apps: List<JobApplication>): List<JobApplication> =
    apps.sortedWith(compareByDescending<JobApplication> { isFollowUpDue(it) }
        .thenBy { it.followUpDate.ifBlank { "9999-12-31" } }
        .thenByDescending { it.updatedAt })

/** Pre-made tracker entries (#15) — clearly sample companies, editable. */
fun sampleApplications(): List<JobApplication> {
    val now = System.currentTimeMillis()
    return listOf(
        JobApplication(newId(), "Sample: Bright Agency", "Digital Marketer",
            "Interview", plusDaysIso(-6), todayIso(), "Dubai, UAE",
            "AED 6,000-8,000", "", "Sample entry — edit or delete. Prepare campaign results.",
            now, now),
        JobApplication(newId(), "Sample: City Retail Group", "Social Media Executive",
            "Applied", plusDaysIso(-3), plusDaysIso(4), "Remote",
            "", "", "Sample entry — follow up if no reply in a week.", now, now),
        JobApplication(newId(), "Sample: Tech Startup", "Content Creator",
            "Wishlist", "", plusDaysIso(2), "Hybrid", "",
            "", "Sample entry — tailor CV keywords before applying.", now, now),
        JobApplication(newId(), "Sample: Hotel Group", "Marketing Executive",
            "Screening", plusDaysIso(-10), plusDaysIso(1), "Abu Dhabi, UAE",
            "AED 7,000", "", "Sample entry — recruiter call done, waiting for round 2.",
            now, now))
}
val TRACKER_TEMPLATES: List<Pair<String, JobApplication>> = listOf(
    "Standard application" to JobApplication("", "", "", "Applied",
        todayIso(), plusDaysIso(7), "", "", "",
        "Applied via: \nCV version sent: \nContact person: "),
    "Referral application" to JobApplication("", "", "", "Applied",
        todayIso(), plusDaysIso(5), "", "", "",
        "Referred by: \nThank-you message sent: No\nNext step: "),
    "Walk-in / direct" to JobApplication("", "", "", "Screening",
        todayIso(), plusDaysIso(3), "", "", "",
        "Visited office on: \nSpoke with: \nDocuments given: CV"))

// ---------- LinkedIn Headline & Summary ----------
data class LinkedInSample(val role: String, val headline: String, val summary: String)
val LINKEDIN_SAMPLES: List<LinkedInSample> = listOf(
    LinkedInSample("Digital Marketer",
        "Digital Marketer | Social Media & Meta Ads | Helping Brands Grow Sales with Content",
        "Digital marketer with [3] years helping retail and service brands grow through social media, paid ads and content.\n\nI plan campaigns end to end: strategy, creatives, ad setup and weekly analytics. Recent work includes [campaign + result, e.g. 40% more engagement in 6 months].\n\nSkills: Social Media Marketing, Meta Ads, SEO, Content Writing, Canva, Analytics.\nOpen to opportunities in [Dubai / Remote]. Let's connect."),
    LinkedInSample("Developer",
        "Android Developer | Kotlin & Jetpack Compose | Building Fast, Clean Mobile Apps",
        "Android developer focused on Kotlin and Jetpack Compose. I build apps with clean architecture, offline-first data and polished UI.\n\nProjects: [app name — what it does, users/result]. I care about readable code, tests and shipping on time.\n\nSkills: Kotlin, Compose, REST APIs, Firebase, Git.\nOpen to Android roles — message me."),
    LinkedInSample("Sales Executive",
        "Sales Executive | B2B & Retail Sales | Building Trust That Brings Repeat Customers",
        "Sales executive with [X] years in [industry]. I help customers choose the right product honestly, follow up consistently and turn first buyers into repeat clients.\n\nResult: [target achievement, e.g. 115% of quarterly target].\n\nSkills: Lead Generation, Negotiation, CRM, Customer Service.\nLet's connect if you need [your product/service]."),
    LinkedInSample("Graphic Designer",
        "Graphic Designer | Brand Identity & Social Media Design | Designs That Stop the Scroll",
        "Designer creating brand identities and social media creatives for small businesses and agencies.\n\nI work in Figma, Photoshop and Illustrator, with a focus on clean hierarchy, strong typography and designs that sell — not just look pretty.\n\nPortfolio: [link]\nOpen to freelance and full-time roles."),
    LinkedInSample("Fresher / Graduate",
        "Recent [BBA] Graduate | Aspiring [Digital Marketer] | Skilled in [SEO, Content, Canva]",
        "Recent graduate in [field] from [university], looking for my first role in [industry].\n\nThrough projects and internships I have practised [skills] and built [project]. I learn fast, communicate clearly and finish work on time.\n\nOpen to entry-level roles and internships in [city/remote]."),
    LinkedInSample("Manager / Team Lead",
        "Marketing Manager | Leading Teams & Campaigns | Strategy, Budgets and Measurable Growth",
        "Marketing manager with [X] years leading teams and multi-channel campaigns.\n\nI set strategy, manage budgets and coach team members to deliver measurable growth: [headline result].\n\nStrengths: Team Leadership, Campaign Strategy, Analytics, Stakeholder Management.\nOpen to connecting with marketing leaders."),
    LinkedInSample("Content Creator",
        "Content Creator | Reels, Shorts & Brand Stories | [100k+] Views for Local Brands",
        "I create short-form video and content that helps local brands get seen and remembered.\n\nFrom hook to edit, I handle scripting, shooting and posting. Recent series reached [views/result].\n\nBrands: let's make content your customers actually watch. DM me."),
    LinkedInSample("Customer Support",
        "Customer Support Specialist | Fast, Friendly Help in English, Hindi & Nepali",
        "Customer support specialist who solves problems quickly and keeps customers calm and loyal.\n\nExperienced with chat, email and phone support, CRM tools and handling difficult cases with patience.\n\nSkills: Communication, Problem Solving, CRM, Multilingual Support."))

/** Offline headline builder (no AI needed). LinkedIn limit is 220 chars. */
fun buildHeadlines(role: String, skills: String, achievement: String): List<String> {
    val r = role.ifBlank { "[Your Role]" }
    val skillList = skills.split(',').map { it.trim() }.filter { it.isNotBlank() }
    val top = skillList.take(3).joinToString(" & ").ifBlank { "[Top Skills]" }
    val ach = achievement.ifBlank { "Helping Teams Deliver Results" }
    return listOf(
        "$r | $top | $ach",
        "$r specializing in $top — $ach",
        "$ach | $r | ${skillList.take(4).joinToString(", ").ifBlank { top }}"
    ).map { it.take(220) }
}
fun buildLinkedInSummary(role: String, skills: String, achievement: String,
                         years: String): String {
    val r = role.ifBlank { "[Your Role]" }
    val y = years.ifBlank { "[X]" }
    val ach = achievement.ifBlank { "[your best result with a number]" }
    val sk = skills.ifBlank { "[Skill 1, Skill 2, Skill 3]" }
    return "$r with $y years of experience.\n\n" +
        "Highlight: $ach.\n\n" +
        "Skills: $sk.\n\n" +
        "I focus on clear communication, reliable delivery and measurable results. " +
        "Open to new opportunities — let's connect."
}
fun linkedInPrompt(role: String, skills: String, achievement: String,
                   years: String, industry: String): String = """
    Write LinkedIn profile copy for a $role.
    Years of experience: ${years.ifBlank { "[not given]" }}.
    Skills: ${skills.ifBlank { "[not given]" }}.
    Achievement: ${achievement.ifBlank { "[not given — use bracketed placeholder]" }}.
    Industry: ${industry.ifBlank { "[general]" }}.
    Output exactly:
    HEADLINES:
    1. <headline under 220 characters>
    2. <headline>
    3. <headline>
    SUMMARY:
    <first-person summary, 120-180 words, short paragraphs, ending with a call to connect>
    Never invent employers or metrics; use [brackets] where facts are missing.
""".trimIndent()

// ---------- Resignation Letter ----------
data class ResignationTemplate(val id: String, val name: String, val description: String,
                               val body: String)
val RESIGNATION_TEMPLATES: List<ResignationTemplate> = listOf(
    ResignationTemplate("formal", "Formal", "Traditional, safe for any company.",
        "Dear [Manager Name],\n\nI am writing to formally resign from my position as [Job Title] at [Company], effective [Last Working Day].\n\nThank you for the opportunities for professional and personal development that you have provided me during my time here. I have enjoyed working with the team and appreciate the support I have received.\n\nI will do everything I can to ensure a smooth handover of my responsibilities during my notice period. Please let me know how you would like me to prioritise my remaining work.\n\nThank you again for everything.\n\nSincerely,\n[Your Name]\n[Phone] | [Email]"),
    ResignationTemplate("short", "Short & Simple", "Half-page, straight to the point.",
        "Dear [Manager Name],\n\nPlease accept this letter as notice of my resignation from my role as [Job Title] at [Company]. My last working day will be [Last Working Day].\n\nThank you for the opportunity to work here. I will complete a proper handover before I leave.\n\nBest regards,\n[Your Name]"),
    ResignationTemplate("grateful", "Grateful", "Warm thank-you tone, keeps the door open.",
        "Dear [Manager Name],\n\nAfter much thought, I have decided to resign from my position as [Job Title] at [Company], with my last working day on [Last Working Day].\n\nI am truly grateful for everything I have learned here — especially [specific project/skill/mentor]. The team has supported my growth in ways I will always appreciate, and I am proud of what we achieved together, including [achievement].\n\nThis was not an easy decision, but it is the right step for my career. I will make sure my work is handed over properly and I am happy to help train my replacement.\n\nI hope we stay in touch, and I wish you and the team continued success.\n\nWith gratitude,\n[Your Name]\n[Phone] | [Email]"),
    ResignationTemplate("immediate", "Immediate / Urgent", "When you must leave quickly — still polite.",
        "Dear [Manager Name],\n\nI am writing to resign from my position as [Job Title] at [Company], effective immediately / from [Last Working Day] due to [personal reasons — keep brief].\n\nI understand this is short notice and I sincerely apologise for any inconvenience. I will hand over my current tasks, files and passwords today and remain reachable at [Phone] for urgent questions during the transition.\n\nThank you for the opportunities and support during my time here.\n\nSincerely,\n[Your Name]"))

fun fillResignation(template: ResignationTemplate, name: String, manager: String,
                    company: String, jobTitle: String, lastDay: String): String =
    template.body
        .replace("[Your Name]", name.ifBlank { "[Your Name]" })
        .replace("[Manager Name]", manager.ifBlank { "[Manager Name]" })
        .replace("[Company]", company.ifBlank { "[Company]" })
        .replace("[Job Title]", jobTitle.ifBlank { "[Job Title]" })
        .replace("[Last Working Day]", lastDay.ifBlank { "[Last Working Day]" })

// ---------- Salary Negotiation / Offer Comparison ----------
data class OfferBreakdown(val base: Double, val bonus: Double, val benefits: Double,
                          val equity: Double, val commuteCost: Double = 0.0) {
    val total: Double get() = base + bonus + benefits + equity - commuteCost
}
data class OfferComparison(val current: OfferBreakdown, val offer: OfferBreakdown,
                           val diff: Double, val diffPercent: Double,
                           val verdict: String)
fun compareOffers(current: OfferBreakdown, offer: OfferBreakdown): OfferComparison {
    val diff = offer.total - current.total
    val pct = if (current.total == 0.0) 0.0 else diff * 100.0 / current.total
    val verdict = when {
        current.total == 0.0 -> "Add your current package to see the real difference."
        pct >= 20 -> "Strong offer — 20%+ total increase is a clear step up."
        pct >= 10 -> "Good offer — solid increase; check growth, title and work-life balance."
        pct > 0 -> "Small increase — negotiate base, bonus or joining amount before accepting."
        pct == 0.0 -> "Same total — decide on growth, title, commute and stability."
        else -> "Offer is lower in total — negotiate or think carefully before switching."
    }
    return OfferComparison(current, offer, diff, pct, verdict)
}
/** Anchor/ask range: target increase over current, ask a bit above target. */
fun negotiationRange(currentTotal: Double, targetPercent: Double): Pair<Double, Double> {
    val target = currentTotal * (1 + targetPercent / 100.0)
    return target to target * 1.08
}

data class NegotiationScript(val scenario: String, val script: String)
val NEGOTIATION_SCRIPTS: List<NegotiationScript> = listOf(
    NegotiationScript("First counter-offer",
        "Thank you for the offer — I am excited about the role and the team. Based on my experience in [skills] and the market range for this position, I was expecting a base closer to [amount]. Is there flexibility to meet me there? I am ready to accept quickly if we can align on this."),
    NegotiationScript("They say budget is fixed",
        "I understand budgets have limits. If the base cannot move, could we look at a joining bonus, a performance review in 6 months with a salary adjustment, or extra leave / work-from-home days? I want to find a package that works for both of us."),
    NegotiationScript("Asking for a raise (current job)",
        "Over the past [period], I have [achievements with numbers]. My responsibilities have grown to include [new duties]. Based on this and market rates, I would like to discuss adjusting my salary to [amount]. What would you need to see from me to make that happen?"),
    NegotiationScript("Competing offer",
        "I want to be transparent: I have another offer at [amount], but [this company] is my first choice because of [team/growth/product]. If you can get closer to [amount], I will accept and close the other process today."),
    NegotiationScript("Buying time to decide",
        "Thank you — this is a big decision and I want to review the full package carefully. Could I confirm by [day/date]? I will come back with a clear answer then, and I appreciate your patience."),
    NegotiationScript("Accepting gracefully",
        "I am happy to accept the offer of [amount] for the [role] position, starting [date]. Please send the written offer so I can review and sign. Thank you for the opportunity — I am looking forward to starting."))

fun salaryPrompt(role: String, current: String, offer: String,
                 situation: String): String = """
    Write a polite, confident salary negotiation script for a $role.
    Current package: ${current.ifBlank { "[not given]" }}.
    Offer / target: ${offer.ifBlank { "[not given]" }}.
    Situation: $situation.
    Give: 1) what to say (spoken script, under 120 words), 2) if they push back,
    3) closing line. Use [brackets] for missing numbers. Never sound threatening.
""".trimIndent()

// ---------- Notice Period Calculator ----------
data class NoticeResult(val resignationDate: LocalDate, val lastWorkingDay: LocalDate,
                        val calendarDays: Long, val workingDays: Long,
                        val buyoutAmount: Double)
fun noticePeriod(resignDate: LocalDate, amount: Int, unit: String,
                 monthlySalary: Double = 0.0, shortfallDays: Int = 0): NoticeResult {
    val last = when (unit) {
        "Weeks" -> resignDate.plusWeeks(amount.toLong())
        "Months" -> resignDate.plusMonths(amount.toLong())
        else -> resignDate.plusDays(amount.toLong())
    }
    var working = 0L
    var d = resignDate.plusDays(1)
    while (!d.isAfter(last)) {
        if (d.dayOfWeek.value <= 5) working++ // Mon-Fri
        d = d.plusDays(1)
    }
    val buyout = if (monthlySalary > 0 && shortfallDays > 0)
        monthlySalary / 30.0 * shortfallDays else 0.0
    return NoticeResult(resignDate, last, ChronoUnit.DAYS.between(resignDate, last),
        working, buyout)
}
fun fmtIsoDate(iso: String): String {
    val d = parseIso(iso) ?: return iso
    return d.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy"))
}

// ---------- Experience Calculator ----------
data class ExperiencePeriod(val label: String, val start: YearMonth,
                            val end: YearMonth) { // end inclusive
    val months: Long get() =
        (ChronoUnit.MONTHS.between(start, end) + 1).coerceAtLeast(0)
}
data class ExperienceResult(val periods: List<ExperiencePeriod>,
                            val totalMonths: Long, val merged: List<ExperiencePeriod>,
                            val gaps: List<String>, val errors: List<String>) {
    val years: Long get() = totalMonths / 12
    val months: Long get() = totalMonths % 12
    val summary: String get() = when {
        totalMonths == 0L -> "0 months"
        years == 0L -> "$months month${if (months == 1L) "" else "s"}"
        months == 0L -> "$years year${if (years == 1L) "" else "s"}"
        else -> "$years year${if (years == 1L) "" else "s"} " +
            "$months month${if (months == 1L) "" else "s"}"
    }
}
private fun parseYearMonth(token: String, today: LocalDate): YearMonth? {
    val t = token.trim().lowercase()
    if (t in setOf("present", "now", "current", "today")) return YearMonth.from(today)
    val m = Regex("(\\d{4})[-/](\\d{1,2})").find(t)
    if (m != null) {
        val month = m.groupValues[2].toInt()
        if (month in 1..12) return YearMonth.of(m.groupValues[1].toInt(), month)
        return null
    }
    val y = Regex("^(\\d{4})$").find(t)
    if (y != null) return YearMonth.of(y.groupValues[1].toInt(), 1)
    val names = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug",
        "sep", "oct", "nov", "dec")
    val named = Regex("([a-z]{3,9})\\s+(\\d{4})").find(t)
    if (named != null) {
        val idx = names.indexOf(named.groupValues[1].take(3))
        if (idx >= 0) return YearMonth.of(named.groupValues[2].toInt(), idx + 1)
    }
    return null
}
/**
 * Parse lines like "Marketing Executive, 2022-03 to 2024-06" or
 * "2020-01 - Present". Overlapping periods are merged so total experience
 * is never double-counted.
 */
fun calculateExperience(input: String, today: LocalDate = LocalDate.now()): ExperienceResult {
    val periods = mutableListOf<ExperiencePeriod>()
    val errors = mutableListOf<String>()
    input.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
        val parts = line.split(Regex("(?i)\\s+(?:to|until)\\s+|\\s+-\\s+|\\s+–\\s+"))
        if (parts.size < 2) { errors += "Could not read: \"$line\" — use: Role, 2022-03 to 2024-06"; return@forEach }
        val end = parseYearMonth(parts.last(), today)
        val startPart = parts.dropLast(1).joinToString(" - ")
        val start = parseYearMonth(startPart.substringAfterLast(','), today)
            ?: parseYearMonth(startPart, today)
        if (start == null || end == null) {
            errors += "Could not read dates in: \"$line\""; return@forEach
        }
        if (end.isBefore(start)) {
            errors += "End before start in: \"$line\""; return@forEach
        }
        val label = startPart.substringBeforeLast(',').trim()
            .ifBlank { "Role ${periods.size + 1}" }
        periods += ExperiencePeriod(label, start, end)
    }
    val sorted = periods.sortedBy { it.start }
    val merged = mutableListOf<ExperiencePeriod>()
    sorted.forEach { p ->
        val lastM = merged.lastOrNull()
        if (lastM != null && !p.start.isAfter(lastM.end.plusMonths(1))) {
            if (p.end.isAfter(lastM.end))
                merged[merged.lastIndex] = lastM.copy(end = p.end)
        } else merged += p
    }
    val gaps = mutableListOf<String>()
    merged.zipWithNext { a, b ->
        val gapMonths = ChronoUnit.MONTHS.between(a.end, b.start) - 1
        if (gapMonths > 0) gaps += "$gapMonths month${if (gapMonths == 1L) "" else "s"} " +
            "gap between ${a.end} and ${b.start}"
    }
    return ExperienceResult(periods, merged.sumOf { it.months }, merged, gaps, errors)
}
val EXPERIENCE_SAMPLE = """
    Social Media Manager, 2023-02 to Present
    Marketing Intern, 2022-06 to 2023-01
    Freelance Content Writer, 2021-01 to 2022-05
""".trimIndent()

// ---------- Interview Prep screen ----------
@Composable
fun InterviewPrepScreen(d: AppData, back: () -> Unit, goWorkspace: () -> Unit,
                        toast: (String) -> Unit) {
    val run = rememberJobAiRunner(d, toast)
    var role by remember { mutableStateOf("Marketing") }
    var customRole by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("Mid-level") }
    var jd by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var practiceIdx by remember { mutableStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var openQ by remember { mutableStateOf<String?>(null) }
    var showSamplePreview by remember { mutableStateOf(false) }
    val effectiveRole = customRole.ifBlank { role }
    val sample = interviewSample(role)

    Screen("Interview Prep", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("interview-prep")) {
            item {
                ToolHeaderBand(ArtKind.Interview,
                    "Sample Q&A sets by role, practice mode, and AI questions " +
                    "tailored to the job description.")
                SectionLabel("Role")
                ChipRow(INTERVIEW_SAMPLES.map { it.role }, role) {
                    role = it; customRole = ""; practiceIdx = 0; revealed = false
                }
                Spacer(Modifier.height(8.dp))
                Field(customRole, { customRole = it },
                    "Or type your exact role (e.g. Barista, Nurse)")
                Spacer(Modifier.height(8.dp))
                ChipRow(listOf("Fresher", "Mid-level", "Senior"), level) { level = it }
                Spacer(Modifier.height(10.dp))
                PillButton("Preview $role sample set (demo / blank / AI fill)",
                    Modifier.fillMaxWidth(), dark = false) {
                    showSamplePreview = true
                }
                SectionLabel("Practice mode — $role")
                val q = sample.questions[practiceIdx % sample.questions.size]
                CardBox(Modifier.fillMaxWidth()) {
                    Text("Question ${practiceIdx % sample.questions.size + 1}" +
                        " of ${sample.questions.size}",
                        color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(q.question, fontWeight = FontWeight.SemiBold,
                        color = Ink, fontSize = 16.sp, lineHeight = 22.sp)
                    if (revealed) {
                        Spacer(Modifier.height(10.dp))
                        Text(q.answer, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Tip: ${q.tip}", color = Muted, fontSize = 12.sp,
                            lineHeight = 17.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(if (revealed) "Hide answer" else "Reveal answer",
                            Modifier.weight(1f), dark = false) { revealed = !revealed }
                        PillButton("Next question", Modifier.weight(1f)) {
                            practiceIdx++; revealed = false
                        }
                    }
                }
                SectionLabel("Sample Q&A — $role (tap to open, copy to edit)")
            }
            items(sample.questions, key = { it.question },
                    contentType = { "interview-q" }) { item ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(Modifier.clickable {
                        openQ = if (openQ == item.question) null else item.question
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Text(item.question, fontWeight = FontWeight.SemiBold,
                            color = Ink, fontSize = 14.sp, lineHeight = 19.sp,
                            modifier = Modifier.weight(1f))
                        Icon(if (openQ == item.question)
                            Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            null, tint = Muted)
                    }
                    if (openQ == item.question) {
                        Spacer(Modifier.height(8.dp))
                        Text(item.answer, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Tip: ${item.tip}", color = Muted, fontSize = 12.sp,
                            lineHeight = 17.sp)
                        Spacer(Modifier.height(8.dp))
                        PillButton("Use in editor below", Modifier.fillMaxWidth(),
                            dark = false) {
                            output = "Q: ${item.question}\nA: ${item.answer}\nTip: ${item.tip}"
                            toast("Loaded — personalise the [brackets]")
                        }
                    }
                }
            }
            item {
                SectionLabel("AI questions for this job")
                Field(jd, { jd = it }, "Paste job description (optional)",
                    singleLine = false, minLines = 4)
                Spacer(Modifier.height(10.dp))
                GenerateButton(d, busy, "✦ Generate 10 Q&A for $effectiveRole",
                    goWorkspace) {
                    busy = true
                    run(interviewPrompt(effectiveRole, level, jd, 10),
                        { output = it.trim() }) { busy = false }
                }
                JobOutputBox("Your interview notes (edit freely)", output,
                    { output = it }, toast, minLines = 9, d = d,
                    goWorkspace = goWorkspace,
                    contextHint = "interview preparation notes")
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Fullscreen interview sample preview (demo toggle + AI fill).
    if (showSamplePreview) {
        TemplatePreviewDialog(
            title = "$role interview sample set",
            subtitle = "${sample.questions.size} questions with sample answers and tips",
            d = d, toast = toast,
            onClose = { showSamplePreview = false },
            onUse = {
                output = sample.questions.joinToString("\n\n") {
                    "Q: ${it.question}\nA: ${it.answer}\nTip: ${it.tip}" }
                toast("Sample set loaded in your notes — personalise the [brackets]")
            },
            onUseDemo = {
                output = sample.questions.joinToString("\n\n") {
                    "Q: ${it.question}\nA: ${fillDemoBrackets(it.answer)}\n" +
                        "Tip: ${it.tip}" }
                toast("Demo answers loaded — replace with your real experience")
            },
            aiLabel = "✦ AI fill Q&A for $effectiveRole",
            aiInputLabel = "Paste the job description (optional)",
            aiPrompt = { details ->
                interviewPrompt(effectiveRole, level,
                    details.ifBlank { jd }, 10)
            },
            onAiResult = { text ->
                output = text.trim()
                toast("AI Q&A ready in your notes below")
                true
            },
            goWorkspace = goWorkspace
        ) { demo ->
            TemplatePreviewPaper(sample.questions.joinToString("\n\n") { q ->
                if (demo) "Q: ${q.question}\nA: ${fillDemoBrackets(q.answer)}\n" +
                    "Tip: ${q.tip}"
                else "Q: ${q.question}\nA: ____________________\n" +
                    "Tip: ${q.tip}"
            })
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo answers filled in — swap in your real " +
                    "examples and numbers before the interview."
                else "Blank answer lines — practise writing your own answers, " +
                    "then compare with Demo data on.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- Job Application Tracker screen ----------
@Composable
fun JobTrackerScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                     back: () -> Unit, toast: (String) -> Unit,
                     goWorkspace: (() -> Unit)? = null) {
    var filter by remember { mutableStateOf("All") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var company by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Applied") }
    var applied by remember { mutableStateOf(todayIso()) }
    var followUp by remember { mutableStateOf(plusDaysIso(7)) }
    var location by remember { mutableStateOf("") }
    var salary by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var previewTemplate by remember {
        mutableStateOf<Pair<String, JobApplication>?>(null) }
    val stats = trackerStats(d.jobApplications)
    val shown = sortedApplications(d.jobApplications)
        .filter { filter == "All" || it.status == filter }

    fun loadIntoForm(app: JobApplication) {
        editingId = app.id.ifBlank { null }
        company = app.company; role = app.role; status = app.status
        applied = app.appliedDate; followUp = app.followUpDate
        location = app.location; salary = app.salary; link = app.link
        notes = app.notes
    }
    fun clearForm() {
        editingId = null; company = ""; role = ""; status = "Applied"
        applied = todayIso(); followUp = plusDaysIso(7)
        location = ""; salary = ""; link = ""; notes = ""
    }
    fun save() {
        if (company.isBlank() && role.isBlank()) {
            toast("Add company or role first"); return
        }
        if ((applied.isNotBlank() && parseIso(applied) == null) ||
            (followUp.isNotBlank() && parseIso(followUp) == null)) {
            toast("Dates must be YYYY-MM-DD"); return
        }
        val now = System.currentTimeMillis()
        val existing = d.jobApplications.firstOrNull { it.id == editingId }
        val app = JobApplication(
            id = editingId ?: newId(), company = company.trim(), role = role.trim(),
            status = status, appliedDate = applied.trim(),
            followUpDate = followUp.trim(), location = location.trim(),
            salary = salary.trim(), link = link.trim(), notes = notes.trim(),
            createdAt = existing?.createdAt ?: now, updatedAt = now)
        update { data ->
            data.copy(jobApplications = if (existing != null)
                data.jobApplications.map { if (it.id == app.id) app else it }
            else listOf(app) + data.jobApplications)
        }
        toast(if (existing != null) "Application updated" else "Application added")
        clearForm()
    }

    Screen("Job Application Tracker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("job-tracker")) {
            item {
                ToolHeaderBand(ArtKind.Tracker,
                    "Track every application, status and follow-up date. " +
                    "Saved on device and included in backup export.")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Total" to stats.total, "Active" to stats.active,
                        "Interviews" to stats.interviews, "Offers" to stats.offers)
                        .forEach { (label, value) ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(Soft).padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$value", fontWeight = FontWeight.Bold,
                                    color = Ink, fontSize = 17.sp)
                                Text(label, color = Muted, fontSize = 10.sp)
                            }
                        }
                }
                Spacer(Modifier.height(8.dp))
                Text("Follow-ups due: ${stats.followUpsDue} · " +
                    "Response rate: ${stats.responseRate}%",
                    color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                SectionLabel(if (editingId == null) "Add application" else "Edit application")
                Field(company, { company = it }, "Company")
                Spacer(Modifier.height(8.dp))
                Field(role, { role = it }, "Role / job title")
                Spacer(Modifier.height(8.dp))
                ChipRow(JOB_STATUSES, status) { status = it }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        Field(applied, { applied = it }, "Applied (YYYY-MM-DD)")
                    }
                    Box(Modifier.weight(1f)) {
                        Field(followUp, { followUp = it }, "Follow-up (YYYY-MM-DD)")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        Field(location, { location = it }, "Location")
                    }
                    Box(Modifier.weight(1f)) {
                        Field(salary, { salary = it }, "Salary offered")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Field(link, { link = it }, "Job link (optional)")
                Spacer(Modifier.height(8.dp))
                FixWithAiField(notes, { notes = it }, "Notes", d, toast,
                    goWorkspace = goWorkspace, singleLine = false, minLines = 2,
                    contextHint = "job application tracker notes")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (editingId == null) "Add application" else "Save changes",
                        Modifier.weight(1f)) { save() }
                    PillButton("Clear", Modifier.weight(1f), dark = false) { clearForm() }
                }
                SectionLabel("Start from a template / samples")
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TRACKER_TEMPLATES.forEach { (name, tpl) ->
                        Chip(name, false) { previewTemplate = name to tpl }
                    }
                }
                Spacer(Modifier.height(10.dp))
                PillButton("Load sample entries (editable)", Modifier.fillMaxWidth(),
                    dark = false) {
                    update { it.copy(jobApplications =
                        sampleApplications() + it.jobApplications) }
                    toast("Samples added — edit or delete them")
                }
                SectionLabel("Applications (${shown.size})")
                ChipRow(listOf("All") + JOB_STATUSES, filter) { filter = it }
                Spacer(Modifier.height(10.dp))
                if (shown.isEmpty()) Text(
                    "Nothing here yet — add an application or load the samples.",
                    color = Muted, fontSize = 13.sp)
            }
            items(shown, key = { it.id }, contentType = { "job-application" }) { app ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.role.ifBlank { "Role" },
                                fontWeight = FontWeight.SemiBold, color = Ink,
                                fontSize = 15.sp)
                            Text(app.company.ifBlank { "Company" },
                                color = Muted, fontSize = 12.sp)
                        }
                        Box(Modifier.clip(RoundedCornerShape(50))
                            .background(if (isFollowUpDue(app)) Ink else Soft)
                            .padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Text(if (isFollowUpDue(app)) "Follow up!" else app.status,
                                fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                color = if (isFollowUpDue(app))
                                    androidx.compose.ui.graphics.Color.White else Ink)
                        }
                    }
                    val meta = listOf(
                        if (app.appliedDate.isNotBlank())
                            "Applied ${fmtIsoDate(app.appliedDate)}" else "",
                        if (app.followUpDate.isNotBlank())
                            "Follow-up ${fmtIsoDate(app.followUpDate)}" else "",
                        app.location, app.salary).filter { it.isNotBlank() }
                    if (meta.isNotEmpty()) Text(meta.joinToString(" · "),
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    if (app.notes.isNotBlank()) Text(app.notes, color = Muted,
                        fontSize = 12.sp, lineHeight = 17.sp, maxLines = 3)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(JOB_STATUSES, app.status) { next ->
                        update { data -> data.copy(jobApplications =
                            data.jobApplications.map {
                                if (it.id == app.id) it.copy(status = next,
                                    updatedAt = System.currentTimeMillis()) else it }) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Edit", Modifier.weight(1f), dark = false) {
                            loadIntoForm(app); toast("Loaded in form above")
                        }
                        PillButton("+7d follow-up", Modifier.weight(1f), dark = false) {
                            update { data -> data.copy(jobApplications =
                                data.jobApplications.map {
                                    if (it.id == app.id) it.copy(
                                        followUpDate = plusDaysIso(7),
                                        updatedAt = System.currentTimeMillis()) else it }) }
                            toast("Follow-up set to ${fmtIsoDate(plusDaysIso(7))}")
                        }
                        IconButton(onClick = {
                            update { it.copy(jobApplications =
                                it.jobApplications.filter { x -> x.id != app.id }) }
                            toast("Deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    // Fullscreen tracker-template preview (demo toggle + AI fill).
    previewTemplate?.let { (name, tpl) ->
        TemplatePreviewDialog(
            title = name,
            subtitle = "Job application tracker template",
            d = d, toast = toast,
            onClose = { previewTemplate = null },
            onUse = {
                loadIntoForm(tpl)
                toast("Template loaded — fill company & role")
            },
            onUseDemo = {
                loadIntoForm(demoTrackerApplication(name, tpl))
                toast("Demo entry loaded — replace with your real application")
            },
            aiLabel = "✦ AI fill this tracker entry",
            aiInputLabel = "Describe the application (company, role, how you applied…)",
            aiInputRequired = true,
            aiPrompt = { details -> trackerAiPrompt(name, details) },
            onAiResult = { text ->
                val parsed = parseAiTracker(text, tpl)
                if (parsed == null) {
                    toast("AI reply could not be read — try again"); false
                } else {
                    loadIntoForm(parsed)
                    toast("AI-filled entry loaded — review, then Add application")
                    true
                }
            },
            goWorkspace = goWorkspace
        ) { demo ->
            val shown = if (demo) demoTrackerApplication(name, tpl) else tpl
            TemplatePreviewFields(listOf(
                "Company" to shown.company,
                "Role" to shown.role,
                "Status" to shown.status,
                "Applied" to fmtIsoDate(shown.appliedDate),
                "Follow-up" to fmtIsoDate(shown.followUpDate),
                "Location" to shown.location,
                "Salary" to shown.salary,
                "Notes" to shown.notes))
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo application filled in — dates and follow-up " +
                    "are set from the template."
                else "Blank template — status, dates and note prompts are " +
                    "pre-filled; company and role are yours to add.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- LinkedIn Headline & Summary screen ----------
@Composable
fun LinkedInScreen(d: AppData, back: () -> Unit, goWorkspace: () -> Unit,
                   toast: (String) -> Unit) {
    val run = rememberJobAiRunner(d, toast)
    var role by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf("") }
    var achievement by remember { mutableStateOf("") }
    var years by remember { mutableStateOf("") }
    var industry by remember { mutableStateOf("") }
    var headlines by remember { mutableStateOf<List<String>>(emptyList()) }
    var summary by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var selectedSample by remember { mutableStateOf<String?>(null) }
    var previewSample by remember { mutableStateOf<LinkedInSample?>(null) }
    val clipboard = LocalClipboardManager.current

    Screen("LinkedIn Headline & Summary", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("linkedin")) {
            item {
                ToolHeaderBand(ArtKind.Profile,
                    "Pick a sample, or generate from your role — headlines stay " +
                    "under LinkedIn's 220-character limit.")
                SectionLabel("Your details")
                Field(role, { role = it }, "Role (e.g. Digital Marketer)")
                Spacer(Modifier.height(8.dp))
                Field(skills, { skills = it }, "Top skills (comma separated)",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(8.dp))
                FixWithAiField(achievement, { achievement = it },
                    "Best achievement (with number if possible)", d, toast,
                    goWorkspace = goWorkspace, singleLine = false, minLines = 2,
                    contextHint = "LinkedIn best achievement")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        Field(years, { years = it }, "Years experience")
                    }
                    Box(Modifier.weight(1f)) {
                        Field(industry, { industry = it }, "Industry")
                    }
                }
                Spacer(Modifier.height(12.dp))
                PillButton("Generate headlines + summary", Modifier.fillMaxWidth()) {
                    headlines = buildHeadlines(role, skills, achievement)
                    summary = buildLinkedInSummary(role, skills, achievement, years)
                    selectedSample = null
                }
                Spacer(Modifier.height(10.dp))
                GenerateButton(d, busy, "✦ AI write my LinkedIn profile", goWorkspace) {
                    if (role.isBlank()) { toast("Add your role first"); return@GenerateButton }
                    busy = true
                    run(linkedInPrompt(role, skills, achievement, years, industry),
                        { text ->
                            val parts = text.split("SUMMARY:", ignoreCase = true)
                            headlines = parts.firstOrNull()?.lines()
                                ?.map { it.trim().removePrefix("HEADLINES:").trim() }
                                ?.filter { it.matches(Regex("^\\d+\\..*")) }
                                ?.map { it.replace(Regex("^\\d+\\.\\s*"), "").take(220) }
                                ?: emptyList()
                            summary = parts.getOrNull(1)?.trim() ?: text.trim()
                        }) { busy = false }
                }
                if (headlines.isNotEmpty()) {
                    SectionLabel("Headlines (tap to copy)")
                    headlines.forEach { h ->
                        CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            Text(h, color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
                            Text("${h.length}/220 characters", color = Muted,
                                fontSize = 11.sp)
                            Spacer(Modifier.height(6.dp))
                            PillButton("Copy headline", Modifier.fillMaxWidth(),
                                dark = false) {
                                clipboard.setText(AnnotatedString(h)); toast("Copied")
                            }
                        }
                    }
                }
                JobOutputBox("Summary / About (edit freely)", summary,
                    { summary = it }, toast, minLines = 8, d = d,
                    goWorkspace = goWorkspace,
                    contextHint = "LinkedIn summary / About")
                SectionLabel("Samples by role")
            }
            items(LINKEDIN_SAMPLES.chunked(2),
                    key = { row -> row.first().role },
                    contentType = { "sample-row" }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 10.dp)) {
                    row.forEach { sample ->
                        SampleCard(sample.role, sample.headline,
                            selectedSample == sample.role, Modifier.weight(1f)) {
                            previewSample = sample
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    // Fullscreen LinkedIn sample preview (demo toggle + AI fill).
    previewSample?.let { sample ->
        TemplatePreviewDialog(
            title = "${sample.role} — LinkedIn sample",
            subtitle = "Headline (max 220 characters) + About summary",
            d = d, toast = toast,
            onClose = { previewSample = null },
            onUse = {
                selectedSample = sample.role; role = sample.role
                headlines = listOf(sample.headline); summary = sample.summary
                toast("Sample loaded — replace the [brackets]")
            },
            onUseDemo = {
                selectedSample = sample.role; role = sample.role
                headlines = listOf(fillDemoBrackets(sample.headline))
                summary = fillDemoBrackets(sample.summary)
                toast("Demo profile loaded — replace with your real details")
            },
            aiLabel = "✦ AI fill LinkedIn profile for ${sample.role}",
            aiInputLabel = "Your skills, years and best achievement (optional)",
            aiPrompt = { details ->
                linkedInPrompt(sample.role,
                    details.ifBlank { skills }, achievement, years, industry)
            },
            onAiResult = { text ->
                val (heads, sum) = parseAiLinkedIn(text)
                selectedSample = null; role = sample.role
                headlines = heads; summary = sum
                toast("AI profile ready — review headlines and summary")
                true
            },
            goWorkspace = goWorkspace
        ) { demo ->
            TemplatePreviewFields(listOf(
                "Headline" to if (demo) fillDemoBrackets(sample.headline)
                    else sample.headline,
                "About / Summary" to if (demo) fillDemoBrackets(sample.summary)
                    else sample.summary))
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo details filled in where the sample had " +
                    "[brackets]."
                else "Blank template — [brackets] show what to personalise.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- Resignation Letter screen ----------
@Composable
fun ResignationScreen(d: AppData, back: () -> Unit, goWorkspace: () -> Unit,
                      toast: (String) -> Unit) {
    val context = LocalContext.current
    val run = rememberJobAiRunner(d, toast)
    var templateId by remember { mutableStateOf("formal") }
    var name by remember { mutableStateOf("") }
    var manager by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var jobTitle by remember { mutableStateOf("") }
    var lastDay by remember { mutableStateOf("") }
    var letter by remember {
        mutableStateOf(RESIGNATION_TEMPLATES[0].body) }
    var busy by remember { mutableStateOf(false) }
    var previewTemplate by remember { mutableStateOf<ResignationTemplate?>(null) }
    val template = RESIGNATION_TEMPLATES.first { it.id == templateId }

    fun refill() {
        letter = fillResignation(template, name, manager, company, jobTitle, lastDay)
    }

    Screen("Resignation Letter Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("resignation")) {
            item {
                ToolHeaderBand(ArtKind.Letter,
                    "Choose a template, fill your details, edit, then copy, " +
                    "share or export PDF.")
                SectionLabel("Template")
            }
            items(RESIGNATION_TEMPLATES.chunked(2),
                    key = { row -> row.first().name },
                    contentType = { "sample-row" }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 10.dp)) {
                    row.forEach { tpl ->
                        SampleCard(tpl.name, tpl.description,
                            templateId == tpl.id, Modifier.weight(1f)) {
                            previewTemplate = tpl
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                SectionLabel("Your details")
                Field(name, { name = it }, "Your name")
                Spacer(Modifier.height(8.dp))
                Field(manager, { manager = it }, "Manager name")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        Field(jobTitle, { jobTitle = it }, "Job title")
                    }
                    Box(Modifier.weight(1f)) {
                        Field(company, { company = it }, "Company")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Field(lastDay, { lastDay = it },
                    "Last working day (e.g. 31 January 2027)")
                Spacer(Modifier.height(10.dp))
                PillButton("Fill template with my details", Modifier.fillMaxWidth()) {
                    refill(); toast("Filled — review before sending")
                }
                JobOutputBox("Your letter (edit freely)", letter, { letter = it },
                    toast, minLines = 12, d = d, goWorkspace = goWorkspace,
                    contextHint = "resignation letter")
                Spacer(Modifier.height(10.dp))
                GenerateButton(d, busy, "✦ AI polish letter", goWorkspace) {
                    if (letter.isBlank()) { toast("Letter is empty"); return@GenerateButton }
                    busy = true
                    run(cvRewritePrompt("resignation letter", letter, jobTitle),
                        { letter = it.trim() }) { busy = false }
                }
                Spacer(Modifier.height(10.dp))
                PillButton("Export PDF", Modifier.fillMaxWidth(), dark = false) {
                    if (letter.isBlank()) { toast("Letter is empty"); return@PillButton }
                    try {
                        shareFile(context,
                            writePdf(context, "Resignation_Letter.pdf",
                                "Resignation Letter", letter),
                            "application/pdf", "Share resignation letter PDF")
                    } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Fullscreen resignation template preview (demo toggle + AI fill).
    previewTemplate?.let { tpl ->
        TemplatePreviewDialog(
            title = "${tpl.name} resignation letter",
            subtitle = tpl.description,
            d = d, toast = toast,
            onClose = { previewTemplate = null },
            onUse = {
                templateId = tpl.id
                letter = fillResignation(tpl, name, manager, company,
                    jobTitle, lastDay)
                toast("${tpl.name} template selected")
            },
            onUseDemo = {
                templateId = tpl.id
                name = "Aisha Khan"; manager = "Sarah Thomas"
                company = "Bright Agency"; jobTitle = "Digital Marketer"
                lastDay = "31 January 2027"
                letter = fillDemoBrackets(fillResignation(tpl, name, manager,
                    company, jobTitle, lastDay))
                toast("Demo letter loaded — replace every detail with your own")
            },
            aiLabel = "✦ AI fill whole resignation letter",
            aiInputLabel = "Your details + reason (name, role, company, last day…)",
            aiInputRequired = name.isBlank() && company.isBlank(),
            aiPrompt = { details ->
                "Write a resignation letter based on this template, filled " +
                    "with the user's details. Keep the template's tone and " +
                    "structure. Use [brackets] only where a fact is missing; " +
                    "never invent names, dates or reasons. Output ONLY the letter.\n" +
                    "Template (${tpl.name}):\n${tpl.body}\n" +
                    "Known details: name=$name, manager=$manager, " +
                    "role=$jobTitle, company=$company, last day=$lastDay.\n" +
                    "Extra details: $details"
            },
            onAiResult = { text ->
                templateId = tpl.id; letter = text.trim()
                toast("Letter ready — review before sending")
                true
            },
            goWorkspace = goWorkspace
        ) { demo ->
            TemplatePreviewPaper(
                if (demo) fillDemoBrackets(fillResignation(tpl,
                    "Aisha Khan", "Sarah Thomas", "Bright Agency",
                    "Digital Marketer", "31 January 2027"))
                else tpl.body)
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo letter filled in — \"Use with demo data\" " +
                    "also fills the detail fields."
                else "Blank template — [brackets] are filled from your " +
                    "details below or by AI.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- Salary Negotiation / Offer Comparison screen ----------
@Composable
fun SalaryScreen(d: AppData, back: () -> Unit, goWorkspace: () -> Unit,
                 toast: (String) -> Unit) {
    val run = rememberJobAiRunner(d, toast)
    var curBase by remember { mutableStateOf("") }
    var curBonus by remember { mutableStateOf("") }
    var curBenefits by remember { mutableStateOf("") }
    var offBase by remember { mutableStateOf("") }
    var offBonus by remember { mutableStateOf("") }
    var offBenefits by remember { mutableStateOf("") }
    var offEquity by remember { mutableStateOf("") }
    var offCommute by remember { mutableStateOf("") }
    var targetPct by remember { mutableStateOf("20") }
    var role by remember { mutableStateOf("") }
    var script by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var selectedScript by remember { mutableStateOf<String?>(null) }
    var previewScript by remember { mutableStateOf<NegotiationScript?>(null) }
    val current = OfferBreakdown(parseMoney(curBase), parseMoney(curBonus),
        parseMoney(curBenefits), 0.0)
    val offer = OfferBreakdown(parseMoney(offBase), parseMoney(offBonus),
        parseMoney(offBenefits), parseMoney(offEquity), parseMoney(offCommute))
    val cmp = compareOffers(current, offer)
    val (target, ask) = negotiationRange(current.total,
        targetPct.toDoubleOrNull() ?: 20.0)

    Screen("Salary Negotiation & Offers", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("salary")) {
            item {
                ToolHeaderBand(ArtKind.Salary,
                    "Compare total packages (not just base), find your ask " +
                    "range, and use ready negotiation scripts. Yearly amounts.")
                SectionLabel("Current package (per year)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { Field(curBase, { curBase = it }, "Base salary") }
                    Box(Modifier.weight(1f)) { Field(curBonus, { curBonus = it }, "Bonus") }
                }
                Spacer(Modifier.height(8.dp))
                Field(curBenefits, { curBenefits = it },
                    "Benefits value (insurance, allowances…)")
                SectionLabel("New offer (per year)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { Field(offBase, { offBase = it }, "Base salary") }
                    Box(Modifier.weight(1f)) { Field(offBonus, { offBonus = it }, "Bonus") }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        Field(offBenefits, { offBenefits = it }, "Benefits value")
                    }
                    Box(Modifier.weight(1f)) {
                        Field(offEquity, { offEquity = it }, "Equity / shares")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Field(offCommute, { offCommute = it },
                    "Extra commute cost per year (subtracted)")
                Spacer(Modifier.height(14.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    Text("Total comparison", fontWeight = FontWeight.SemiBold,
                        color = Ink, fontSize = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Current total: ${fmtMoney(current.total)}",
                        color = Ink, fontSize = 13.sp)
                    Text("Offer total: ${fmtMoney(offer.total)}",
                        color = Ink, fontSize = 13.sp)
                    Text("Difference: ${if (cmp.diff >= 0) "+" else ""}" +
                        "${fmtMoney(cmp.diff)} " +
                        "(${String.format("%+.1f", cmp.diffPercent)}%)",
                        color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(cmp.verdict, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                    if (current.total > 0) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                Field(targetPct, { targetPct = it },
                                    "Target increase %")
                            }
                            Column(Modifier.weight(1.4f)) {
                                Text("Target: ${fmtMoney(target)}", color = Ink,
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Ask (anchor): ${fmtMoney(ask)}", color = Muted,
                                    fontSize = 12.sp)
                            }
                        }
                        Text("Ask slightly above target so the final number " +
                            "lands near your target.",
                            color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
                SectionLabel("Negotiation scripts (samples)")
            }
            items(NEGOTIATION_SCRIPTS.chunked(2),
                    key = { row -> row.first().scenario },
                    contentType = { "sample-row" }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 10.dp)) {
                    row.forEach { s ->
                        SampleCard(s.scenario, s.script.take(90) + "…",
                            selectedScript == s.scenario, Modifier.weight(1f)) {
                            previewScript = s
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                SectionLabel("AI script for your situation")
                Field(role, { role = it }, "Role (e.g. Digital Marketer)")
                Spacer(Modifier.height(10.dp))
                GenerateButton(d, busy, "✦ AI write my negotiation script",
                    goWorkspace) {
                    busy = true
                    run(salaryPrompt(role, fmtMoney(current.total),
                        fmtMoney(offer.total),
                        selectedScript ?: "counter-offer"),
                        { script = it.trim() }) { busy = false }
                }
                JobOutputBox("Your script (edit freely)", script, { script = it },
                    toast, minLines = 7, d = d, goWorkspace = goWorkspace,
                    contextHint = "salary negotiation script")
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Fullscreen negotiation-script preview (demo toggle + AI fill).
    previewScript?.let { s ->
        TemplatePreviewDialog(
            title = s.scenario,
            subtitle = "Salary negotiation script sample",
            d = d, toast = toast,
            onClose = { previewScript = null },
            onUse = {
                selectedScript = s.scenario; script = s.script
                toast("Script loaded — fill the [brackets]")
            },
            onUseDemo = {
                selectedScript = s.scenario
                script = fillDemoBrackets(s.script)
                toast("Demo script loaded — replace amounts with your own")
            },
            aiLabel = "✦ AI fill script for my situation",
            aiInputLabel = "Your role + situation (optional)",
            aiPrompt = { details ->
                salaryPrompt(details.ifBlank {
                    role.ifBlank { "professional" } },
                    fmtMoney(current.total), fmtMoney(offer.total), s.scenario)
            },
            onAiResult = { text ->
                selectedScript = s.scenario; script = text.trim()
                toast("AI script ready — review below")
                true
            },
            goWorkspace = goWorkspace
        ) { demo ->
            TemplatePreviewPaper(
                if (demo) fillDemoBrackets(s.script) else s.script)
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo amounts/details filled in — use your real " +
                    "numbers from the comparison above."
                else "Blank script — [brackets] show what to personalise.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- Notice Period Calculator screen ----------
@Composable
fun NoticePeriodScreen(back: () -> Unit, toast: (String) -> Unit) {
    var resignDate by remember { mutableStateOf(todayIso()) }
    var amount by remember { mutableStateOf("30") }
    var unit by remember { mutableStateOf("Days") }
    var salary by remember { mutableStateOf("") }
    var shortfall by remember { mutableStateOf("") }
    val parsed = parseIso(resignDate)
    val result = parsed?.let {
        noticePeriod(it, amount.toIntOrNull() ?: 0, unit,
            parseMoney(salary), shortfall.toIntOrNull() ?: 0)
    }
    Screen("Notice Period Calculator", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("notice-period")) {
            item {
                ToolHeaderBand(ArtKind.Schedule,
                    "Find your last working day, working days left, and " +
                    "notice buyout amount if you leave early.")
                SectionLabel("Resignation date")
                Field(resignDate, { resignDate = it }, "Date (YYYY-MM-DD)")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Today", Modifier.weight(1f), dark = false) {
                        resignDate = todayIso()
                    }
                    PillButton("Tomorrow", Modifier.weight(1f), dark = false) {
                        resignDate = plusDaysIso(1)
                    }
                }
                SectionLabel("Notice period")
                Field(amount, { amount = it }, "Amount")
                Spacer(Modifier.height(8.dp))
                ChipRow(listOf("Days", "Weeks", "Months"), unit) { unit = it }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("15 Days" to ("15" to "Days"), "30 Days" to ("30" to "Days"),
                        "60 Days" to ("60" to "Days"), "90 Days" to ("90" to "Days"),
                        "1 Month" to ("1" to "Months"), "2 Months" to ("2" to "Months"),
                        "3 Months" to ("3" to "Months")).forEach { (label, v) ->
                        Chip(label, amount == v.first && unit == v.second) {
                            amount = v.first; unit = v.second
                        }
                    }
                }
                SectionLabel("Buyout (optional)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        Field(salary, { salary = it }, "Monthly salary")
                    }
                    Box(Modifier.weight(1f)) {
                        Field(shortfall, { shortfall = it }, "Days short")
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (parsed == null) {
                    Text("Enter a valid date as YYYY-MM-DD (e.g. ${todayIso()}).",
                        color = Muted, fontSize = 13.sp)
                } else if (result != null) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Last working day", color = Muted, fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text(result.lastWorkingDay.format(
                            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy")),
                            color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Resignation date: ${fmtIsoDate(resignDate)}",
                            color = Ink, fontSize = 13.sp)
                        Text("Notice length: ${result.calendarDays} calendar days",
                            color = Ink, fontSize = 13.sp)
                        Text("Working days (Mon-Fri): ${result.workingDays}",
                            color = Ink, fontSize = 13.sp)
                        if (result.buyoutAmount > 0) Text(
                            "Estimated buyout: ${fmtMoney(result.buyoutAmount)} " +
                                "(monthly salary / 30 × days short)",
                            color = Ink, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text("Check your contract — some companies count the " +
                            "resignation day itself, weekends or holidays differently.",
                            color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

// ---------- Experience Calculator screen ----------
@Composable
fun ExperienceScreen(back: () -> Unit, toast: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    var showSamplePreview by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ExperienceResult?>(null) }
    val clipboard = LocalClipboardManager.current
    Screen("Experience Calculator", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("experience")) {
            item {
                ToolHeaderBand(ArtKind.Tracker,
                    "Add each job on its own line. Overlapping periods are " +
                    "merged so experience is never double-counted.")
                SectionLabel("Your jobs")
                Field(input, { input = it },
                    "Role, YYYY-MM to YYYY-MM (or Present)",
                    singleLine = false, minLines = 5)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Calculate", Modifier.weight(1f)) {
                        if (input.isBlank()) toast("Add at least one job line")
                        else result = calculateExperience(input)
                    }
                    PillButton("Load sample", Modifier.weight(1f), dark = false) {
                        input = EXPERIENCE_SAMPLE
                        result = calculateExperience(EXPERIENCE_SAMPLE)
                    }
                }
                Spacer(Modifier.height(10.dp))
                PillButton("Preview sample (demo / blank)",
                    Modifier.fillMaxWidth(), dark = false) {
                    showSamplePreview = true
                }
                result?.let { r ->
                    Spacer(Modifier.height(14.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Total experience", color = Muted, fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text(r.summary, color = Ink, fontSize = 22.sp,
                            fontWeight = FontWeight.Bold)
                        Text("${r.totalMonths} months total (overlaps merged)",
                            color = Muted, fontSize = 12.sp)
                        if (r.periods.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            r.periods.forEach { p ->
                                Text("• ${p.label}: ${p.start} to ${p.end} " +
                                    "(${p.months} months)",
                                    color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
                            }
                        }
                        if (r.gaps.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            r.gaps.forEach { g ->
                                Text("Gap: $g", color = Muted, fontSize = 12.sp)
                            }
                        }
                        if (r.errors.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            r.errors.forEach { e ->
                                Text(e, color = Muted, fontSize = 12.sp,
                                    lineHeight = 17.sp)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        PillButton("Copy summary for CV / LinkedIn",
                            Modifier.fillMaxWidth(), dark = false) {
                            clipboard.setText(AnnotatedString(
                                "Total experience: ${r.summary}"))
                            toast("Copied")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Formats that work: 2022-03 to 2024-06 · Mar 2022 to " +
                    "Jun 2024 · 2021 to Present. Put the role before a comma.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Fullscreen experience-sample preview (demo toggle; calculator, no AI).
    if (showSamplePreview) {
        TemplatePreviewDialog(
            title = "Experience sample",
            subtitle = "One job per line — overlaps are merged, never double-counted",
            d = null, toast = toast,
            onClose = { showSamplePreview = false },
            onUse = {
                input = EXPERIENCE_SAMPLE
                result = calculateExperience(EXPERIENCE_SAMPLE)
                toast("Sample loaded — replace with your jobs")
            },
            onUseDemo = {
                input = EXPERIENCE_SAMPLE
                result = calculateExperience(EXPERIENCE_SAMPLE)
                toast("Sample loaded — replace with your jobs")
            }
        ) { demo ->
            if (demo) {
                val r = calculateExperience(EXPERIENCE_SAMPLE)
                TemplatePreviewPaper(EXPERIENCE_SAMPLE +
                    "\n\nTotal experience: ${r.summary} " +
                    "(${r.totalMonths} months, overlaps merged)")
            } else {
                TemplatePreviewPaper(
                    "[Role], [YYYY-MM] to [YYYY-MM or Present]\n" +
                    "[Role], [YYYY-MM] to [YYYY-MM]\n" +
                    "[Role], [YYYY-MM] to [YYYY-MM]")
            }
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo jobs with the calculated total."
                else "Blank format — one job per line, role before the comma.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
