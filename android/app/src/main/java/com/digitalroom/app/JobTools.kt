package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.io.File

// =====================================================================
// Job — CV / Resume Maker + Cover Letter Maker.
// 35 templates (ATS-safe, premium/photo, Europass), AI generate/autofill
// from minimal details, AI fill + Fix-with-AI per box, honest heuristic
// ATS keyword check, styled selectable-text PDF export (incl. Europass).
// AI uses the user's default provider/key;
// nothing is invented about the user — prompts forbid fake employers,
// dates, degrees or metrics the user did not provide.
// =====================================================================

data class CvTemplate(
    val id: String, val name: String, val category: String, val description: String,
    val headerCenter: Boolean = false, val darkHeader: Boolean = false,
    val sidebar: Boolean = false, val compact: Boolean = false,
    val nameSize: Float = 24f, val bodySize: Float = 10.5f,
    val headingRule: Boolean = true,
    // v0.9.2 premium/Europass traits (all defaulted; old templates unchanged).
    val photo: Boolean = false,        // photo-forward: selecting turns photo on
    val europass: Boolean = false,     // Europe-standard sections + CEFR grid
    val skillChips: Boolean = false,   // skills as chips/dots, not a comma line
    val timeline: Boolean = false,     // accent dots on experience entries
    val accentName: String = "",       // suggested accent applied on select
    val fontName: String = ""          // suggested font applied on select
)

val CV_TEMPLATES: List<CvTemplate> = listOf(
    CvTemplate("classic-ats", "Classic ATS", "ATS", "Single column, standard headings — safest for ATS portals."),
    CvTemplate("modern-ats", "Modern ATS", "ATS", "Clean modern spacing, still one ATS-safe column.", nameSize = 27f),
    CvTemplate("minimal", "Minimal", "Minimal", "Lots of white space, quiet headings.", headingRule = false),
    CvTemplate("professional", "Professional", "Professional", "Centered name, formal structure for office roles.", headerCenter = true),
    CvTemplate("executive", "Executive", "Professional", "Bold dark header band for senior roles.", darkHeader = true, nameSize = 28f),
    CvTemplate("creative-ats", "Creative ATS-Safe", "Creative", "Creative feel, real text and standard headings.", darkHeader = true),
    CvTemplate("fresher", "Fresher", "Fresher", "Skills and projects first for first jobs.", compact = true),
    CvTemplate("developer", "Developer", "Tech", "Skills-forward layout for engineers.", bodySize = 10f),
    CvTemplate("designer", "Designer", "Creative", "Portfolio links prominent, airy layout.", headerCenter = true, headingRule = false),
    CvTemplate("marketing", "Marketing", "Marketing", "Results bullets and campaigns up front."),
    CvTemplate("sales", "Sales", "Sales", "Targets and numbers stand out.", darkHeader = true),
    CvTemplate("healthcare", "Healthcare", "Healthcare", "Certifications and clinical experience clear."),
    CvTemplate("finance", "Finance", "Finance", "Precise, formal, numbers-friendly.", headerCenter = true),
    CvTemplate("two-column", "Two-Column ATS-Safe", "ATS", "Sidebar for skills/contact, main column for experience.", sidebar = true),
    CvTemplate("compact-1page", "Compact 1-Page", "Compact", "Tight spacing to fit one page.", compact = true, nameSize = 21f, bodySize = 9.5f),
    CvTemplate("elegant", "Elegant", "Professional", "Refined centered header, thin rules.", headerCenter = true, nameSize = 26f),
    CvTemplate("bold", "Bold", "Creative", "Big name, strong section headings.", nameSize = 30f, bodySize = 11f),
    CvTemplate("simple", "Simple", "Minimal", "Plain and honest — works everywhere.", compact = true, headingRule = false),
    // ---- v0.9.2 premium 2026-27 templates (photo-forward where marked) ----
    CvTemplate("ats-2026", "ATS 2026", "ATS", "2026 ATS standard: quantified bullets, links, one clean column.", nameSize = 26f, accentName = "Navy"),
    CvTemplate("aurora-sidebar", "Aurora Sidebar", "Premium", "Photo sidebar with skills and contact, airy main column.", sidebar = true, photo = true, skillChips = true, accentName = "Teal"),
    CvTemplate("midnight-executive", "Midnight Executive", "Premium", "Dark photo header band for senior and leadership roles.", darkHeader = true, photo = true, timeline = true, nameSize = 28f, accentName = "Navy"),
    CvTemplate("studio-portfolio", "Studio Portfolio", "Creative", "Centered photo header, portfolio links first — for designers/creators.", headerCenter = true, headingRule = false, photo = true, accentName = "Burgundy"),
    CvTemplate("nordic-minimal", "Nordic Minimal", "Minimal", "Scandinavian white space, skill chips, quiet slate headings.", headingRule = false, skillChips = true, accentName = "Slate"),
    CvTemplate("tech-stack", "Tech Stack 2026", "Tech", "Mono type, stack chips and projects forward for engineers.", bodySize = 10f, skillChips = true, accentName = "Teal", fontName = "Mono"),
    CvTemplate("product-lead", "Product Lead", "Professional", "Timeline experience and outcome chips for PM/product roles.", skillChips = true, timeline = true, accentName = "Navy"),
    CvTemplate("data-analyst", "Data Analyst", "Tech", "Tools and metrics stand out, precise grid feel.", skillChips = true, bodySize = 10f, accentName = "Forest"),
    CvTemplate("hospitality-photo", "Hospitality Photo", "Photo", "Warm photo header for hotels, F&B and customer-facing roles.", darkHeader = true, photo = true, accentName = "Burgundy"),
    CvTemplate("healthcare-pro", "Healthcare Pro", "Healthcare", "Photo, certifications and clinical timeline kept clear.", photo = true, timeline = true, accentName = "Teal"),
    CvTemplate("remote-global", "Remote Global", "Premium", "Timezone, links and async skills forward for remote roles.", skillChips = true, accentName = "Navy"),
    CvTemplate("graduate-plus", "Graduate Plus", "Fresher", "Photo, projects and skill chips first for new graduates.", compact = true, photo = true, skillChips = true, accentName = "Teal"),
    CvTemplate("luxury-serif", "Luxury Serif", "Premium", "Refined serif, centered header — hospitality, retail, legal.", headerCenter = true, headingRule = false, nameSize = 27f, accentName = "Burgundy", fontName = "Serif"),
    CvTemplate("gulf-professional", "Gulf Professional", "Photo", "Photo sidebar layout expected across UAE/Gulf hiring.", sidebar = true, photo = true, accentName = "Navy"),
    // ---- Europass (Europe standard; original blue layout, no official logo) ----
    CvTemplate("europass-classic", "Europass Classic", "Europass", "Europe standard: personal info, CEFR language grid, digital skills.", photo = true, europass = true, accentName = "Europass Blue"),
    CvTemplate("europass-modern", "Europass Modern", "Europass", "Europass sections with a blue sidebar for personal details.", sidebar = true, photo = true, europass = true, accentName = "Europass Blue"),
    CvTemplate("europass-compact", "Europass Compact", "Europass", "Compact Europass for long histories — same sections, tighter fit.", compact = true, photo = true, europass = true, bodySize = 10f, accentName = "Europass Blue")
)

/** Apply a template's suggested photo/accent/font/mode when it is selected. */
fun applyCvTemplate(cv: CvDocument, t: CvTemplate): CvDocument = cv.copy(
    templateId = t.id,
    cvMode = if (t.europass) "europass" else "standard",
    showPhoto = if (t.photo) true else cv.showPhoto,
    accent = t.accentName.ifBlank { cv.accent },
    fontFamily = t.fontName.ifBlank { cv.fontFamily })

// ---------- Europass (Europe standard sections + CEFR) ----------
val EUROPASS_SECTIONS = listOf("Personal information", "Work experience",
    "Education and training", "Language skills", "Digital skills",
    "Additional information")
val CEFR_LEVELS = listOf("A1", "A2", "B1", "B2", "C1", "C2")
val CEFR_SKILLS = listOf("Listening", "Reading", "Spoken", "Writing")
const val EUROPASS_BLUE_ARGB = 0xFF004494.toInt()
fun normalizeCefr(level: String): String =
    level.trim().uppercase().takeIf { it in CEFR_LEVELS } ?: ""
fun isEuropass(cv: CvDocument): Boolean =
    cvTemplate(cv.templateId).europass || cv.cvMode == "europass"
fun europassLanguageLine(l: EuropassLanguage): String =
    "${l.language} — Listening ${normalizeCefr(l.listening).ifBlank { "-" }} · " +
        "Reading ${normalizeCefr(l.reading).ifBlank { "-" }} · " +
        "Spoken ${normalizeCefr(l.spoken).ifBlank { "-" }} · " +
        "Writing ${normalizeCefr(l.writing).ifBlank { "-" }}"

/** Europass plain text in the fixed Europe-standard section order. */
fun europassPlainText(cv: CvDocument): String {
    val sb = StringBuilder()
    sb.appendLine("CURRICULUM VITAE")
    sb.appendLine(cv.fullName.ifBlank { "Your Name" })
    if (cv.jobTitle.isNotBlank()) sb.appendLine(cv.jobTitle)
    fun section(title: String, body: String) {
        if (body.isNotBlank()) {
            sb.appendLine(); sb.appendLine(title.uppercase()); sb.appendLine(body.trim())
        }
    }
    fun entries(title: String, list: List<CvEntry>) {
        val real = list.filter {
            it.heading.isNotBlank() || it.organization.isNotBlank() || it.bullets.isNotBlank() }
        if (real.isEmpty()) return
        sb.appendLine(); sb.appendLine(title.uppercase())
        real.forEach { e ->
            val head = listOf(e.heading, e.organization)
                .filter { it.isNotBlank() }.joinToString(" — ")
            val meta = listOf(e.period, e.location)
                .filter { it.isNotBlank() }.joinToString(" · ")
            if (meta.isNotBlank()) sb.appendLine(meta)
            if (head.isNotBlank()) sb.appendLine(head)
            e.bullets.lines().map { it.trim().removePrefix("-").removePrefix("•").trim() }
                .filter { it.isNotBlank() }.forEach { sb.appendLine("- $it") }
        }
    }
    section(EUROPASS_SECTIONS[0], listOf(
        cv.address, cv.location, cv.phone, cv.email, cv.links,
        if (cv.dateOfBirth.isNotBlank()) "Date of birth: ${cv.dateOfBirth}" else "",
        if (cv.nationality.isNotBlank()) "Nationality: ${cv.nationality}" else "",
        cv.summary).filter { it.isNotBlank() }.joinToString("\n"))
    entries(EUROPASS_SECTIONS[1], cv.experience)
    entries(EUROPASS_SECTIONS[2], cv.education)
    section(EUROPASS_SECTIONS[3], buildList {
        if (cv.motherTongue.isNotBlank()) add("Mother tongue: ${cv.motherTongue}")
        cv.languageSkills.filter { it.language.isNotBlank() }
            .forEach { add(europassLanguageLine(it)) }
        if (cv.languageSkills.none { it.language.isNotBlank() } &&
            cv.languages.isNotBlank()) add(cv.languages)
    }.joinToString("\n"))
    section(EUROPASS_SECTIONS[4],
        cv.digitalSkills.ifBlank { cvSkillsText(cv) })
    section(EUROPASS_SECTIONS[5], listOf(cv.additionalInfo, cv.certifications)
        .filter { it.isNotBlank() }.joinToString("\n"))
    return sb.toString().trim()
}

fun cvTemplate(id: String): CvTemplate = CV_TEMPLATES.firstOrNull { it.id == id } ?: CV_TEMPLATES[0]

// ---------- #14 design controls (ATS-safe limits) ----------
val CV_SECTION_KEYS = listOf("summary", "skills", "experience", "projects",
    "education", "certifications", "languages")
val CV_SECTION_LABELS = mapOf(
    "summary" to "Professional Summary", "skills" to "Skills",
    "experience" to "Work Experience", "projects" to "Projects",
    "education" to "Education", "certifications" to "Certifications",
    "languages" to "Languages")
/** User order, de-duplicated, unknown keys dropped, missing keys appended. */
fun normalizedSectionOrder(order: List<String>): List<String> =
    (order.filter { it in CV_SECTION_KEYS }.distinct() +
        CV_SECTION_KEYS.filter { it !in order })
fun moveCvSection(order: List<String>, key: String, delta: Int): List<String> {
    val cur = normalizedSectionOrder(order).toMutableList()
    val i = cur.indexOf(key); val j = i + delta
    if (i < 0 || j !in cur.indices) return cur
    cur[i] = cur[j]; cur[j] = key; return cur
}
val CV_FONTS = listOf("Sans", "Serif", "Mono")
val CV_SPACINGS = listOf("Compact", "Normal", "Airy")
/** Dark, print/ATS-safe accents only (name -> ARGB). */
val CV_ACCENTS: List<Pair<String, Int>> = listOf(
    "Black" to 0xFF111111.toInt(), "Navy" to 0xFF1E3A5F.toInt(),
    "Teal" to 0xFF0F766E.toInt(), "Burgundy" to 0xFF7F1D2D.toInt(),
    "Slate" to 0xFF475569.toInt(), "Forest" to 0xFF14532D.toInt(),
    "Europass Blue" to EUROPASS_BLUE_ARGB)
fun cvAccentArgb(name: String): Int =
    CV_ACCENTS.firstOrNull { it.first == name }?.second ?: CV_ACCENTS[0].second
fun cvAccentColor(name: String): Color = Color(cvAccentArgb(name))
fun cvFontFamily(name: String): FontFamily = when (name) {
    "Serif" -> FontFamily.Serif; "Mono" -> FontFamily.Monospace
    else -> FontFamily.SansSerif
}
fun cvTypeface(name: String): Typeface = when (name) {
    "Serif" -> Typeface.SERIF; "Mono" -> Typeface.MONOSPACE
    else -> Typeface.SANS_SERIF
}
/** Skills as typed, trimmed, de-duplicated (order kept). */
fun cvSkillList(skills: String): List<String> =
    skills.split(',', '\n', '•', '|').map { it.trim() }
        .filter { it.isNotBlank() }.distinctBy { it.lowercase() }
fun cvSkillsText(cv: CvDocument): String =
    cvSkillList(cv.skills).joinToString(", ") { skill ->
        val r = cv.skillRatings[skill]
        if (cv.showSkillRatings && r != null) "$skill (${r.coerceIn(1, 5)}/5)" else skill
    }
fun cvInitials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "CV" }

val COVER_TEMPLATES = listOf(
    "Formal" to "Traditional business letter, full structure.",
    "Modern" to "Warm, direct opening with a strong hook.",
    "Short" to "Half-page, to the point."
)
val COVER_TONES = listOf("Professional", "Friendly", "Confident", "Enthusiastic")

/** Realistic demo cover letter per template (fullscreen preview / demo autofill). */
fun coverDemoLetter(template: String): String = when (template) {
    "Modern" -> """Dear Sarah,

Your Digital Marketer role caught my eye because it is exactly where I do my best work: turning social media into sales. At Bright Agency I grew a retail client's Instagram engagement by 40% in six months and managed 12 client accounts across Meta Ads, content and SEO.

I would love to bring that same mix of creativity and analytics to your team. Can we talk this week?

Best regards,
Aisha Khan
+971 50 123 4567 | aisha@mail.com"""
    "Short" -> """Dear Sarah Thomas,

I am applying for the Digital Marketer position at Bright Agency. I have 3 years of experience in social media, Meta Ads and SEO, including a campaign that reached 250k people with 3.2x ROAS.

I would welcome the chance to discuss how I can help your team grow.

Sincerely,
Aisha Khan"""
    else -> """Aisha Khan
Dubai, UAE | +971 50 123 4567 | aisha@mail.com

28 April 2026

Dear Sarah Thomas,

I am writing to apply for the Digital Marketer position at Bright Agency. With 3 years of experience growing social media and paid campaigns for retail brands, I believe I would be a strong fit for your team.

In my current role as Social Media Manager, I increased engagement by 40% in six months and managed 12 client accounts. My Ramadan campaign reached 250k people and delivered 3.2x ROAS. I am Meta Certified and skilled in SEO, content and analytics.

I would welcome the opportunity to discuss how my experience can support Bright Agency's goals. Thank you for your time and consideration.

Sincerely,
Aisha Khan"""
}

/** Blank cover-letter skeleton per template (placeholders to fill). */
fun coverBlankLetter(template: String): String = when (template) {
    "Modern" -> """Dear [Hiring Manager],

[Opening hook — why this role, why you, in 2-3 lines.]

[Your strongest proof: experience, skills and one result with a number.]

[Closing call to action — ask for a call/interview.]

Best regards,
[Your Name]
[Phone] | [Email]"""
    "Short" -> """Dear [Hiring Manager],

I am applying for the [Job Title] position at [Company]. [One line: years of experience + key skills + best result.]

I would welcome the chance to discuss how I can help your team.

Sincerely,
[Your Name]"""
    else -> """[Your Name]
[City, Country] | [Phone] | [Email]

[Date]

Dear [Hiring Manager],

I am writing to apply for the [Job Title] position at [Company]. [Why you fit, in 2-3 lines.]

[Body: relevant experience, skills and achievements with numbers.]

[Closing: thank them and ask for an interview.]

Sincerely,
[Your Name]"""
}

fun blankCv(): CvDocument = CvDocument(
    id = newId(), createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis(),
    experience = listOf(CvEntry(newId())), education = listOf(CvEntry(newId())),
    languageSkills = listOf(EuropassLanguage(newId()))
)

fun cvPlainText(cv: CvDocument): String {
    if (isEuropass(cv)) return europassPlainText(cv)
    val sb = StringBuilder()
    sb.appendLine(cv.fullName.ifBlank { "Your Name" })
    if (cv.jobTitle.isNotBlank()) sb.appendLine(cv.jobTitle)
    val contact = listOf(cv.email, cv.phone, cv.location, cv.links)
        .filter { it.isNotBlank() }.joinToString(" | ")
    if (contact.isNotBlank()) sb.appendLine(contact)
    fun section(title: String, body: String) {
        if (body.isNotBlank()) { sb.appendLine(); sb.appendLine(title.uppercase()); sb.appendLine(body.trim()) }
    }
    fun entries(title: String, list: List<CvEntry>) {
        val real = list.filter { it.heading.isNotBlank() || it.organization.isNotBlank() || it.bullets.isNotBlank() }
        if (real.isEmpty()) return
        sb.appendLine(); sb.appendLine(title.uppercase())
        real.forEach { e ->
            val head = listOf(e.heading, e.organization).filter { it.isNotBlank() }.joinToString(" — ")
            val meta = listOf(e.period, e.location).filter { it.isNotBlank() }.joinToString(" · ")
            if (head.isNotBlank()) sb.appendLine(head)
            if (meta.isNotBlank()) sb.appendLine(meta)
            e.bullets.lines().map { it.trim().removePrefix("-").removePrefix("•").trim() }
                .filter { it.isNotBlank() }.forEach { sb.appendLine("- $it") }
        }
    }
    normalizedSectionOrder(cv.sectionOrder).forEach { key ->
        when (key) {
            "summary" -> section("Professional Summary", cv.summary)
            "skills" -> section("Skills", cvSkillsText(cv))
            "experience" -> entries("Work Experience", cv.experience)
            "projects" -> entries("Projects", cv.projects)
            "education" -> entries("Education", cv.education)
            "certifications" -> section("Certifications", cv.certifications)
            "languages" -> section("Languages", cv.languages)
        }
    }
    return sb.toString().trim()
}

// ---------- ATS keyword check (honest heuristic, not a real ATS) ----------
data class AtsResult(
    val score: Int, val matched: List<String>, val missing: List<String>,
    val checks: List<Pair<String, Boolean>>,
    val suggestions: List<String> = emptyList(),
    val quantifiedBullets: Int = 0, val totalBullets: Int = 0
)

private val ATS_STOP = setOf(
    "the", "and", "for", "with", "you", "your", "our", "are", "will", "this", "that",
    "from", "have", "has", "who", "can", "all", "any", "per", "job", "work", "team",
    "role", "years", "year", "experience", "required", "requirements", "responsibilities",
    "skills", "ability", "strong", "good", "excellent", "including", "etc", "about",
    "into", "over", "more", "than", "then", "them", "they", "their", "what", "when",
    "where", "which", "while", "within", "across", "using", "used", "use", "day",
    "days", "new", "key", "well", "also", "must", "should", "would", "join", "help",
    "looking", "candidate", "candidates", "position", "company", "business", "based",
    "related", "field", "degree", "bachelor", "preferred", "plus", "knowledge"
)

fun atsKeywords(jobDescription: String, max: Int = 30): List<String> {
    val tokens = Regex("[a-z][a-z0-9+#.\\-]{2,}")
        .findAll(jobDescription.lowercase()).map { it.value.trim('.', '-') }
        .filter { it.length >= 3 && it !in ATS_STOP }.toList()
    val freq = tokens.groupingBy { it }.eachCount()
    val singles = freq.entries.sortedWith(
        compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key }
    val bigrams = tokens.zipWithNext { a, b -> "$a $b" }
        .groupingBy { it }.eachCount()
        .filter { it.value >= 2 }.entries
        .sortedByDescending { it.value }.map { it.key }
    return (bigrams.take(8) + singles).distinct().take(max)
}

fun atsCheck(cv: CvDocument, jobDescription: String): AtsResult {
    val text = cvPlainText(cv).lowercase()
    val keywords = atsKeywords(jobDescription)
    val matched = keywords.filter { text.contains(it) }
    val missing = keywords.filter { it !in matched }
    val bullets = (cv.experience + cv.projects).flatMap { it.bullets.lines() }
        .map { it.trim() }.filter { it.isNotBlank() }
    val actionVerbs = listOf("led", "built", "created", "managed", "increased", "reduced",
        "designed", "developed", "launched", "improved", "delivered", "achieved", "grew",
        "handled", "trained", "sold", "wrote", "planned", "organized", "organised")
    val quantified = bullets.count { b -> b.any { it.isDigit() } }
    val weakPhrases = listOf("responsible for", "duties included", "worked on",
        "helped with", "various tasks", "team player", "hard worker")
    val plainLower = cvPlainText(cv).lowercase()
    val titleWords = cv.jobTitle.lowercase().split(Regex("[^a-z]+"))
        .filter { it.length > 2 }
    val checks: List<Pair<String, Boolean>> = listOf(
        "Email on CV" to cv.email.contains("@"),
        "Phone on CV" to (cv.phone.count { it.isDigit() } >= 7),
        "Professional summary (80+ characters)" to (cv.summary.trim().length >= 80),
        "Skills section (5+ skills)" to (cvSkillList(cv.skills).size >= 5),
        "Experience with bullet points" to (bullets.size >= 3),
        "Bullets start with action verbs" to bullets.any { b ->
            val first = b.lowercase().removePrefix("-").removePrefix("•").trim()
            actionVerbs.any { verb -> first.startsWith(verb) } },
        "Quantified results (numbers in 2+ bullets)" to (quantified >= 2),
        "Education listed" to cv.education.any {
            it.heading.isNotBlank() || it.organization.isNotBlank() },
        "Dates on experience" to cv.experience.any { it.period.isNotBlank() },
        "LinkedIn / portfolio link" to cv.links.isNotBlank(),
        "No weak phrases (responsible for, helped with…)" to
            weakPhrases.none { plainLower.contains(it) },
        "Job title words appear in CV" to
            (titleWords.isNotEmpty() && titleWords.any { plainLower.contains(it) })
    )
    val suggestions = mutableListOf<String>()
    if (missing.isNotEmpty()) suggestions +=
        "Add missing keywords only where they are true for you: " +
            missing.take(6).joinToString(", ") + "."
    if (quantified < 2) suggestions +=
        "Quantify results — add real numbers (%, count, time, money) to at least 2 bullets. " +
            "Use the ✦ AI quantified bullets button; it asks with [brackets] instead of inventing."
    if (weakPhrases.any { plainLower.contains(it) }) suggestions +=
        "Replace weak phrases like \"responsible for\" with action verbs + result."
    if (cv.summary.trim().length < 80) suggestions +=
        "Write a 3-4 line summary naming your role, years and strongest skills."
    if (cvSkillList(cv.skills).size < 5) suggestions +=
        "List at least 5 concrete skills (tools + role skills), spelled as in job posts."
    if (cv.links.isBlank()) suggestions +=
        "Add a LinkedIn or portfolio link — recruiters check it."
    if (cv.showPhoto) suggestions +=
        "Photo is ON: many ATS portals ignore or penalise photos — turn it off for ATS uploads, keep it for direct/human sharing."
    if (cv.showSkillRatings) suggestions +=
        "Skill ratings are ON: some ATS parsers read them as noise — consider turning ratings off for portal uploads."
    val stuffed = keywords.filter { kw ->
        Regex(Regex.escape(kw)).findAll(plainLower).count() > 6 }
    if (stuffed.isNotEmpty()) suggestions +=
        "Keyword stuffing risk: \"${stuffed.first()}\" repeats a lot — keep it natural."
    val wordCount = plainLower.split(Regex("\\s+")).count { it.isNotBlank() }
    if (wordCount > 900) suggestions +=
        "CV is long ($wordCount words) — aim for 1-2 pages; trim older roles first."
    if (wordCount in 1..180) suggestions +=
        "CV looks thin ($wordCount words) — add bullets with results for each role."
    val keywordScore = if (keywords.isEmpty()) 0 else matched.size * 65 / keywords.size
    val checkScore = checks.count { it.second } * 35 / checks.size
    return AtsResult((keywordScore + checkScore).coerceIn(0, 100), matched, missing,
        checks, suggestions, quantified, bullets.size)
}

// ---------- AI prompts ----------
private const val CV_RULES =
    "Never invent employers, job titles, dates, degrees, certifications or metrics the user did not provide. " +
    "Use [bracketed placeholders] where a fact is missing. Write in clear professional English."

fun cvGeneratePrompt(name: String, jobTitle: String, years: String, skills: String,
                     education: String, extra: String): String = """
    Create a complete ATS-friendly CV draft from these minimal details.
    Name: $name
    Target job title: $jobTitle
    Experience: $years
    Skills: $skills
    Education: ${education.ifBlank { "not provided" }}
    Extra details: ${extra.ifBlank { "none" }}

    Output EXACTLY these sections, each starting with its marker line:
    ===SUMMARY===
    3-4 line professional summary.
    ===SKILLS===
    Comma-separated skills list (from the user's skills, professionally worded, plus closely related standard skills for the role).
    ===EXPERIENCE===
    One entry per role, separated by a line with only ---
    Each entry exactly:
    Role: <role>
    Company: <company or [Company Name]>
    Period: <period or [Start - End]>
    Bullets:
    - achievement/responsibility bullet (strong action verb)
    - bullet
    - bullet
    ===PROJECTS===
    Same entry format as EXPERIENCE, or leave empty if nothing fits.
    ===EDUCATION===
    Same entry format (Role = degree, Company = institution).
    ===CERTIFICATIONS===
    One per line, or leave empty.
    ===LANGUAGES===
    Comma-separated, or leave empty.
    ===DIGITAL===
    Digital skills (tools/software), or leave empty.
    ===ADDITIONAL===
    Additional information (driving licence, hobbies, volunteering), or leave empty.
    ===LANGUAGES_CEFR===
    One language per line exactly: Language | Listening | Reading | Spoken | Writing
    Levels are CEFR A1, A2, B1, B2, C1 or C2 — only if the user stated a level,
    otherwise use [level]. Leave empty if no languages were provided.
    ===PERSONAL===
    Only facts the user provided, one per line as Key: value, keys limited to
    DateOfBirth, Nationality, Address, MotherTongue. Leave empty otherwise.
    $CV_RULES
""".trimIndent()

fun cvRewritePrompt(boxLabel: String, current: String, jobTitle: String): String = """
    Rewrite this CV $boxLabel professionally for a ${jobTitle.ifBlank { "professional" }} role.
    Keep every real fact; fix grammar; use strong action verbs; keep bullet points as "- " lines if the input has bullets.
    Do not add facts, numbers or employers that are not in the input — use [brackets] if something important is missing.
    Output ONLY the rewritten text, no explanation.
    Input:
    $current
""".trimIndent()

fun cvFillPrompt(boxLabel: String, cv: CvDocument): String = """
    Write the $boxLabel for this CV, using only the facts below.
    Name: ${cv.fullName}. Target role: ${cv.jobTitle}. Skills: ${cv.skills}.
    Experience: ${cv.experience.joinToString("; ") { "${it.heading} at ${it.organization} (${it.period})" }}
    Education: ${cv.education.joinToString("; ") { "${it.heading}, ${it.organization}" }}
    Output ONLY the $boxLabel text (bullets as "- " lines if it is a bullet list). $CV_RULES
""".trimIndent()

fun cvQuantifiedPrompt(current: String, jobTitle: String): String = """
    Rewrite these CV bullet points for a ${jobTitle.ifBlank { "professional" }} role so each bullet
    follows: strong action verb + what you did + measurable result.
    Rules: keep every real fact and every real number from the input. Where a number would
    strengthen a bullet but the input has none, insert a bracketed prompt the user must fill,
    e.g. [by X%], [for N clients], [in X weeks] — NEVER invent a metric, employer or date.
    Keep bullets as "- " lines, one achievement per line, no explanation.
    Input:
    $current
""".trimIndent()

/** Editor "Autofill with AI": fill the draft from the user's own details. */
fun cvAutofillPrompt(cv: CvDocument, details: String): String = """
    Autofill this ${if (isEuropass(cv)) "Europass " else ""}CV from the user's details below.
    Current draft (keep every real fact already in it):
    ${cvPlainText(cv).take(3500)}
    User details / instructions:
    ${details.ifBlank { "(none extra — use the current draft only)" }}

    Output EXACTLY the section-marker format: ===SUMMARY===, ===SKILLS===,
    ===EXPERIENCE===, ===PROJECTS===, ===EDUCATION===, ===CERTIFICATIONS===,
    ===LANGUAGES===, ===DIGITAL===, ===ADDITIONAL===, ===LANGUAGES_CEFR===,
    ===PERSONAL=== (same entry/CEFR/personal formats as a CV draft).
    Fill empty or weak sections from the details; do not drop real facts from
    the current draft. $CV_RULES
""".trimIndent()

fun coverLetterPrompt(jobTitle: String, company: String, jobDescription: String,
                      tone: String, template: String, cv: CvDocument?): String = """
    Write a cover letter. Template style: $template. Tone: $tone.
    Job title: $jobTitle. Company: ${company.ifBlank { "[Company]" }}.
    ${if (jobDescription.isNotBlank()) "Job description:\n$jobDescription" else ""}
    ${if (cv != null) "Candidate CV:\n${cvPlainText(cv).take(4000)}" else "No CV provided — use [bracketed placeholders] for candidate facts."}
    Structure: greeting, opening hook naming the role, 2 short body paragraphs matching real CV facts to the job, closing with call to action, sign-off with candidate name.
    ${if (template == "Short") "Keep it under 180 words." else "Keep it under 350 words."}
    $CV_RULES Output ONLY the letter.
""".trimIndent()

/** Parse the AI CV section format into a document, keeping base identity fields. */
fun parseAiCv(text: String, base: CvDocument): CvDocument {
    val sections = parseSections(text).associate { it.first.uppercase() to it.second }
    fun entries(body: String?): List<CvEntry> {
        if (body.isNullOrBlank()) return emptyList()
        return body.split(Regex("(?m)^\\s*-{3,}\\s*$")).mapNotNull { block ->
            var role = ""; var org = ""; var period = ""
            val bullets = mutableListOf<String>()
            var inBullets = false
            for (line in block.lines()) {
                val t = line.trim()
                when {
                    t.startsWith("Role:", true) -> role = t.drop(5).trim()
                    t.startsWith("Company:", true) -> org = t.drop(8).trim()
                    t.startsWith("Period:", true) -> period = t.drop(7).trim()
                    t.startsWith("Bullets:", true) -> inBullets = true
                    t.startsWith("-") || t.startsWith("•") ->
                        bullets += "- " + t.removePrefix("-").removePrefix("•").trim()
                    inBullets && t.isNotBlank() -> bullets += "- $t"
                }
            }
            if (role.isBlank() && org.isBlank() && bullets.isEmpty()) null
            else CvEntry(newId(), role, org, period, "", bullets.joinToString("\n"))
        }
    }
    val exp = entries(sections["EXPERIENCE"])
    val edu = entries(sections["EDUCATION"])
    val cefr = sections["LANGUAGES_CEFR"]?.lines().orEmpty().mapNotNull { line ->
        val parts = line.split("|").map { it.trim() }
        if (parts.size < 5 || parts[0].isBlank()) null else EuropassLanguage(
            newId(), parts[0], normalizeCefr(parts[1]), normalizeCefr(parts[2]),
            normalizeCefr(parts[3]), normalizeCefr(parts[4]))
    }
    val personal = sections["PERSONAL"]?.lines().orEmpty().mapNotNull { line ->
        val i = line.indexOf(':')
        if (i <= 0) null else line.take(i).trim().lowercase() to
            line.drop(i + 1).trim()
    }.toMap()
    fun personalField(key: String, current: String): String =
        personal[key]?.takeIf { it.isNotBlank() && !it.startsWith("[") } ?: current
    return base.copy(
        summary = sections["SUMMARY"]?.trim()?.ifBlank { base.summary } ?: base.summary,
        skills = sections["SKILLS"]?.trim()?.ifBlank { base.skills } ?: base.skills,
        experience = exp.ifEmpty { base.experience },
        projects = entries(sections["PROJECTS"]).ifEmpty { base.projects },
        education = edu.ifEmpty { base.education },
        certifications = sections["CERTIFICATIONS"]?.trim()?.ifBlank { base.certifications }
            ?: base.certifications,
        languages = sections["LANGUAGES"]?.trim()?.ifBlank { base.languages }
            ?: base.languages,
        digitalSkills = sections["DIGITAL"]?.trim()?.ifBlank { base.digitalSkills }
            ?: base.digitalSkills,
        additionalInfo = sections["ADDITIONAL"]?.trim()?.ifBlank { base.additionalInfo }
            ?: base.additionalInfo,
        languageSkills = cefr.ifEmpty { base.languageSkills },
        dateOfBirth = personalField("dateofbirth", base.dateOfBirth),
        nationality = personalField("nationality", base.nationality),
        address = personalField("address", base.address),
        motherTongue = personalField("mothertongue", base.motherTongue),
        updatedAt = System.currentTimeMillis()
    )
}

/**
 * Autofill merge: the user's own typed content always wins; AI only fills
 * blanks (entries count as blank when every entry is empty). Identity,
 * template and design fields stay exactly as the user left them.
 */
fun mergeAutofill(base: CvDocument, ai: CvDocument): CvDocument {
    fun keep(mine: String, filled: String) = mine.ifBlank { filled }
    fun <T> keepEntries(mine: List<T>, filled: List<T>, blank: (T) -> Boolean) =
        if (mine.any { !blank(it) }) mine else filled.ifEmpty { mine }
    val entryBlank = { e: CvEntry ->
        e.heading.isBlank() && e.organization.isBlank() && e.bullets.isBlank() }
    return base.copy(
        summary = keep(base.summary, ai.summary),
        skills = keep(base.skills, ai.skills),
        experience = keepEntries(base.experience, ai.experience, entryBlank),
        projects = keepEntries(base.projects, ai.projects, entryBlank),
        education = keepEntries(base.education, ai.education, entryBlank),
        certifications = keep(base.certifications, ai.certifications),
        languages = keep(base.languages, ai.languages),
        digitalSkills = keep(base.digitalSkills, ai.digitalSkills),
        additionalInfo = keep(base.additionalInfo, ai.additionalInfo),
        languageSkills = keepEntries(base.languageSkills, ai.languageSkills) {
            it.language.isBlank() },
        dateOfBirth = keep(base.dateOfBirth, ai.dateOfBirth),
        nationality = keep(base.nationality, ai.nationality),
        address = keep(base.address, ai.address),
        motherTongue = keep(base.motherTongue, ai.motherTongue),
        updatedAt = System.currentTimeMillis())
}

fun cvFileName(cv: CvDocument): String =
    (cv.fullName.ifBlank { "CV" }.replace(Regex("[^A-Za-z0-9 ]"), "").trim()
        .replace(Regex("\\s+"), "_").ifBlank { "CV" }) +
        if (isEuropass(cv)) "_Europass_CV.pdf" else "_CV.pdf"

// ---------- Styled PDF export (real selectable text = ATS-readable) ----------
// #14: honours section order, font family/scale (clamped), spacing, accent,
// optional photo (circle-cropped, initials fallback) and skill ratings.
// Anti-aliased paints, widow control on headings, page-number footer.
// ---------- Europass PDF (Europe-standard sections, original blue layout;
// no official Europass logo/branding is reproduced) ----------
fun writeEuropassPdf(context: Context, cv: CvDocument): File {
    val t = cvTemplate(cv.templateId)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, cvFileName(cv))
    val doc = PdfDocument()
    val pageW = 595; val pageH = 842 // A4 @72dpi
    val scale = cv.fontScale.coerceIn(0.9f, 1.1f)
    val compact = t.compact || cv.spacing == "Compact"
    val margin = if (compact) 40f else 48f
    val blue = EUROPASS_BLUE_ARGB
    val grey = 0xFF555555.toInt()
    val face = cvTypeface(cv.fontFamily)
    val bodySize = t.bodySize * scale
    fun paint(size: Float, color: Int, bold: Boolean = false) = Paint().apply {
        textSize = size; this.color = color; isAntiAlias = true
        typeface = Typeface.create(face, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
    val namePaint = paint(22f * scale, blue, bold = true)
    val titlePaint = paint(bodySize + 2f, grey)
    val headPaint = paint(bodySize + 2f, blue, bold = true)
    val bodyPaint = paint(bodySize, 0xFF222222.toInt())
    val smallPaint = paint(bodySize - 0.5f, grey)
    val boldPaint = paint(bodySize, 0xFF222222.toInt(), bold = true)
    val labelPaint = paint(bodySize - 0.5f, blue, bold = true)
    val whitePaint = paint(bodySize, 0xFFFFFFFF.toInt())
    val whiteBold = paint(bodySize, 0xFFFFFFFF.toInt(), bold = true)
    val whiteName = paint(22f * scale, 0xFFFFFFFF.toInt(), bold = true)
    val rulePaint = Paint().apply { color = blue; strokeWidth = 1.4f; isAntiAlias = true }
    val gridPaint = Paint().apply {
        color = 0xFFB9C9DE.toInt(); strokeWidth = 0.7f; isAntiAlias = true
        style = Paint.Style.STROKE
    }
    val lineH = bodySize * if (compact) 1.35f else 1.5f

    var pageNum = 0
    lateinit var canvas: Canvas
    var y = margin
    var currentPage: PdfDocument.Page? = null
    fun startPage() {
        pageNum++
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        currentPage = page; canvas = page.canvas; y = margin
    }
    fun endPage() {
        val page = currentPage ?: return
        val footer = listOf(cv.fullName.ifBlank { "CV" }, "Europass-style CV", "Page $pageNum")
            .joinToString("  ·  ")
        canvas.drawText(footer, (pageW - smallPaint.measureText(footer)) / 2,
            pageH - margin * 0.55f, smallPaint)
        doc.finishPage(page); currentPage = null
    }
    fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val out = mutableListOf<String>()
        text.lines().forEach { raw ->
            if (raw.isBlank()) { out.add(""); return@forEach }
            var rest = raw.trim()
            while (rest.isNotEmpty()) {
                val n = paint.breakText(rest, true, maxWidth, null)
                if (n <= 0) break
                var cut = n
                if (cut < rest.length) {
                    val space = rest.lastIndexOf(' ', cut)
                    if (space > 0) cut = space
                }
                out.add(rest.substring(0, cut).trimEnd())
                rest = rest.substring(cut).trimStart()
            }
        }
        return out
    }
    fun ensure(space: Float) {
        if (y + space > pageH - margin) { endPage(); startPage() }
    }
    fun drawLines(text: String, paint: Paint, x: Float, maxWidth: Float) {
        wrap(text, paint, maxWidth).forEach { line ->
            ensure(lineH)
            if (line.isNotBlank()) canvas.drawText(line, x, y, paint)
            y += lineH
        }
    }
    fun heading(title: String) {
        ensure(lineH * 3.2f)
        y += lineH * 0.9f
        canvas.drawText(title.uppercase(), margin, y, headPaint)
        y += lineH * 0.45f
        canvas.drawLine(margin, y, pageW - margin, y, rulePaint)
        y += lineH * 0.95f
    }
    // Europass signature: dates in a left column, details on the right.
    fun entryRows(list: List<CvEntry>) {
        val real = list.filter {
            it.heading.isNotBlank() || it.organization.isNotBlank() || it.bullets.isNotBlank() }
        if (real.isEmpty()) return
        val periodW = 108f
        val contentX = margin + periodW + 14f
        val contentW = pageW - margin - contentX
        real.forEach { e ->
            ensure(lineH * 3f)
            val startY = y; val startPageNum = pageNum
            var periodY = y
            val meta = listOf(e.period, e.location).filter { it.isNotBlank() }
                .joinToString("\n")
            wrap(meta, labelPaint, periodW).forEach { line ->
                if (line.isNotBlank()) canvas.drawText(line, margin, periodY, labelPaint)
                periodY += lineH
            }
            if (e.heading.isNotBlank()) drawLines(e.heading, boldPaint, contentX, contentW)
            if (e.organization.isNotBlank())
                drawLines(e.organization, bodyPaint, contentX, contentW)
            e.bullets.lines().map { it.trim().removePrefix("-").removePrefix("•").trim() }
                .filter { it.isNotBlank() }.forEach { b ->
                    wrap(b, bodyPaint, contentW - 14f).forEachIndexed { i, line ->
                        ensure(lineH)
                        if (i == 0) canvas.drawText("•", contentX, y, bodyPaint)
                        canvas.drawText(line, contentX + 14f, y, bodyPaint)
                        y += lineH
                    }
                }
            if (pageNum == startPageNum && periodY > y) y = periodY
            if (y < startY) y = margin + lineH
            y += lineH * 0.45f
        }
    }
    fun personalRows(rows: List<Pair<String, String>>, x: Float, maxWidth: Float,
                     label: Paint, value: Paint) {
        val labelW = 118f
        rows.filter { it.second.isNotBlank() }.forEach { (k, v) ->
            ensure(lineH)
            val rowY = y
            canvas.drawText(k, x, rowY, label)
            wrap(v, value, maxWidth - labelW).forEach { line ->
                ensure(lineH)
                if (line.isNotBlank()) canvas.drawText(line, x + labelW, y, value)
                y += lineH
            }
            if (y <= rowY) y = rowY + lineH
        }
    }
    fun drawPhotoRect(x: Float, top: Float, w: Float, h: Float) {
        val bmp = if (cv.photoUri.isNotBlank()) try {
            context.contentResolver.openInputStream(Uri.parse(cv.photoUri))?.use {
                BitmapFactory.decodeStream(it)
            }
        } catch (e: Exception) { null } else null
        val dst = RectF(x, top, x + w, top + h)
        if (bmp != null) {
            val side = minOf(bmp.width, (bmp.height * w / h).toInt().coerceAtLeast(1))
            val srcH = (side * h / w).toInt().coerceAtMost(bmp.height)
            val src = Rect((bmp.width - side) / 2, (bmp.height - srcH) / 2,
                (bmp.width + side) / 2, (bmp.height + srcH) / 2)
            canvas.save()
            canvas.clipPath(Path().apply {
                addRoundRect(dst, 8f, 8f, Path.Direction.CW) })
            canvas.drawBitmap(bmp, src, dst,
                Paint().apply { isAntiAlias = true; isFilterBitmap = true })
            canvas.restore()
        } else {
            canvas.drawRoundRect(dst, 8f, 8f, Paint().apply {
                color = blue; isAntiAlias = true })
            val initials = cvInitials(cv.fullName)
            val p = paint(w * 0.36f, 0xFFFFFFFF.toInt(), bold = true)
            canvas.drawText(initials, x + (w - p.measureText(initials)) / 2,
                top + h / 2 + w * 0.13f, p)
        }
    }
    fun cefrGrid() {
        val rows = cv.languageSkills.filter { it.language.isNotBlank() }
        if (cv.motherTongue.isNotBlank())
            drawLines("Mother tongue: ${cv.motherTongue}", bodyPaint, margin, pageW - margin * 2)
        if (rows.isEmpty()) {
            if (cv.languages.isNotBlank())
                drawLines(cv.languages, bodyPaint, margin, pageW - margin * 2)
            return
        }
        val totalW = pageW - margin * 2
        val langW = totalW * 0.32f
        val colW = (totalW - langW) / CEFR_SKILLS.size
        val rowH = lineH * 1.35f
        fun gridRow(cells: List<String>, header: Boolean) {
            ensure(rowH + lineH * 0.4f)
            val top = y - lineH * 0.85f
            if (header) canvas.drawRect(margin, top, margin + totalW, top + rowH,
                Paint().apply { color = blue })
            var cx = margin
            cells.forEachIndexed { i, cell ->
                val w = if (i == 0) langW else colW
                canvas.drawRect(cx, top, cx + w, top + rowH, gridPaint)
                val p = if (header) whiteBold else if (i == 0) boldPaint else bodyPaint
                val tx = if (i == 0) cx + 8f else cx + (w - p.measureText(cell)) / 2
                canvas.drawText(cell, tx, y, p)
                cx += w
            }
            y = top + rowH + lineH * 0.85f
        }
        gridRow(listOf("Language") + CEFR_SKILLS, header = true)
        rows.forEach { l ->
            gridRow(listOf(l.language, normalizeCefr(l.listening).ifBlank { "-" },
                normalizeCefr(l.reading).ifBlank { "-" },
                normalizeCefr(l.spoken).ifBlank { "-" },
                normalizeCefr(l.writing).ifBlank { "-" }), header = false)
        }
        drawLines("Levels: A1/A2 basic · B1/B2 independent · C1/C2 proficient (CEFR).",
            smallPaint, margin, totalW)
    }

    startPage()
    val name = cv.fullName.ifBlank { "Your Name" }
    val personal = listOf(
        "Address" to listOf(cv.address, cv.location).filter { it.isNotBlank() }
            .joinToString(", "),
        "Phone" to cv.phone, "Email" to cv.email, "Links" to cv.links,
        "Date of birth" to cv.dateOfBirth, "Nationality" to cv.nationality)
    if (t.sidebar) {
        // Europass Modern: blue header band, white personal details.
        val bandH = margin + 118f
        canvas.drawRect(0f, 0f, pageW.toFloat(), bandH, Paint().apply { color = blue })
        if (cv.showPhoto) drawPhotoRect(pageW - margin - 74f, margin - 6f, 74f, 92f)
        y = margin + 14f
        canvas.drawText("CURRICULUM VITAE", margin, y,
            paint(bodySize - 1f, 0xFFCFE0F2.toInt(), bold = true))
        y += lineH * 1.7f
        drawLines(name, whiteName, margin, pageW - margin * 2 - 90f)
        if (cv.jobTitle.isNotBlank())
            drawLines(cv.jobTitle, paint(bodySize + 2f, 0xFFCFE0F2.toInt()),
                margin, pageW - margin * 2 - 90f)
        y = bandH + lineH * 0.6f
        heading(EUROPASS_SECTIONS[0])
        personalRows(personal, margin, pageW - margin * 2, labelPaint, bodyPaint)
    } else {
        y += lineH * 0.4f
        canvas.drawText("C U R R I C U L U M   V I T A E", margin, y,
            paint(bodySize - 1f, blue, bold = true))
        y += lineH * 1.9f
        val textW = if (cv.showPhoto) pageW - margin * 2 - 96f else pageW - margin * 2
        if (cv.showPhoto) drawPhotoRect(pageW - margin - 80f, y - 24f, 80f, 100f)
        drawLines(name, namePaint, margin, textW)
        if (cv.jobTitle.isNotBlank()) drawLines(cv.jobTitle, titlePaint, margin, textW)
        y += lineH * 0.4f
        heading(EUROPASS_SECTIONS[0])
        personalRows(personal, margin, textW, labelPaint, bodyPaint)
        if (cv.showPhoto) y = maxOf(y, margin + 150f)
    }
    if (cv.summary.isNotBlank()) {
        y += lineH * 0.3f
        drawLines(cv.summary, bodyPaint, margin, pageW - margin * 2)
    }
    if (cv.experience.any { it.heading.isNotBlank() || it.bullets.isNotBlank() }) {
        heading(EUROPASS_SECTIONS[1]); entryRows(cv.experience)
    }
    if (cv.education.any { it.heading.isNotBlank() || it.organization.isNotBlank() }) {
        heading(EUROPASS_SECTIONS[2]); entryRows(cv.education)
    }
    heading(EUROPASS_SECTIONS[3]); cefrGrid()
    val digital = cv.digitalSkills.ifBlank { cvSkillsText(cv) }
    if (digital.isNotBlank()) {
        heading(EUROPASS_SECTIONS[4])
        drawLines(digital, bodyPaint, margin, pageW - margin * 2)
    }
    val additional = listOf(cv.additionalInfo, cv.certifications)
        .filter { it.isNotBlank() }.joinToString("\n")
    if (additional.isNotBlank()) {
        heading(EUROPASS_SECTIONS[5])
        drawLines(additional, bodyPaint, margin, pageW - margin * 2)
    }
    endPage()
    file.outputStream().use { doc.writeTo(it) }
    doc.close()
    return file
}

fun writeCvPdf(context: Context, cv: CvDocument): File {
    if (isEuropass(cv)) return writeEuropassPdf(context, cv)
    val t = cvTemplate(cv.templateId)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, cvFileName(cv))
    val doc = PdfDocument()
    val pageW = 595; val pageH = 842 // A4 @72dpi
    val scale = cv.fontScale.coerceIn(0.9f, 1.1f)
    val compact = t.compact || cv.spacing == "Compact"
    val margin = if (compact) 40f else 50f
    val accent = cvAccentArgb(cv.accent)
    val ink = 0xFF111111.toInt(); val grey = 0xFF555555.toInt()
    val face = cvTypeface(cv.fontFamily)
    val bodySize = t.bodySize * scale
    fun paint(size: Float, color: Int, bold: Boolean = false) = Paint().apply {
        textSize = size; this.color = color; isAntiAlias = true
        typeface = Typeface.create(face, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
    val namePaint = paint(t.nameSize * scale, if (t.darkHeader) 0xFFFFFFFF.toInt() else accent, bold = true)
    val titlePaint = paint(bodySize + 2f, if (t.darkHeader) 0xFFDDDDDD.toInt() else grey)
    val headPaint = paint(bodySize + 1.5f, accent, bold = true)
    val bodyPaint = paint(bodySize, 0xFF222222.toInt())
    val smallPaint = paint(bodySize - 0.5f, grey)
    val boldPaint = paint(bodySize, 0xFF222222.toInt(), bold = true)
    val rulePaint = Paint().apply { color = accent; strokeWidth = 1.2f; isAntiAlias = true }
    val lineH = bodySize * when {
        compact -> 1.35f
        cv.spacing == "Airy" -> 1.65f
        else -> 1.5f
    }
    val sectionGap = when {
        compact -> 0.45f
        cv.spacing == "Airy" -> 1.0f
        else -> 0.7f
    }

    var pageNum = 0
    lateinit var canvas: Canvas
    var y = margin
    var currentPage: PdfDocument.Page? = null
    fun startPage() {
        pageNum++
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        currentPage = page; canvas = page.canvas; y = margin
    }
    fun endPage() {
        val page = currentPage ?: return
        // Footer: name + page number (small, grey, never over body text).
        val footer = listOf(cv.fullName.ifBlank { "CV" }, "Page $pageNum")
            .joinToString("  ·  ")
        canvas.drawText(footer, (pageW - smallPaint.measureText(footer)) / 2,
            pageH - margin * 0.55f, smallPaint)
        doc.finishPage(page); currentPage = null
    }
    fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val out = mutableListOf<String>()
        text.lines().forEach { raw ->
            if (raw.isBlank()) { out.add(""); return@forEach }
            var rest = raw.trim()
            while (rest.isNotEmpty()) {
                val n = paint.breakText(rest, true, maxWidth, null)
                if (n <= 0) break
                var cut = n
                if (cut < rest.length) {
                    val space = rest.lastIndexOf(' ', cut)
                    if (space > 0) cut = space
                }
                out.add(rest.substring(0, cut).trimEnd())
                rest = rest.substring(cut).trimStart()
            }
        }
        return out
    }
    fun ensure(space: Float) {
        if (y + space > pageH - margin) { endPage(); startPage() }
    }
    fun drawLines(text: String, paint: Paint, x: Float, maxWidth: Float, indent: Float = 0f) {
        wrap(text, paint, maxWidth - indent).forEach { line ->
            ensure(lineH)
            if (line.isNotBlank()) canvas.drawText(line, x + indent, y, paint)
            y += lineH
        }
    }
    fun heading(title: String, x: Float, maxWidth: Float) {
        ensure(lineH * 3f) // widow control: heading + at least ~2 lines
        y += lineH * sectionGap
        canvas.drawText(title.uppercase(), x, y, headPaint)
        y += lineH * 0.45f
        if (t.headingRule) canvas.drawLine(x, y, x + maxWidth, y, rulePaint)
        y += lineH * 0.8f
    }
    fun entryBlock(e: CvEntry, x: Float, maxWidth: Float) {
        val head = listOf(e.heading, e.organization).filter { it.isNotBlank() }.joinToString(" — ")
        if (head.isNotBlank()) {
            ensure(lineH * 2f)
            if (t.timeline) canvas.drawCircle(x + 4f, y - 4f, 3.5f,
                Paint().apply { color = accent; isAntiAlias = true })
            drawLines(head, boldPaint, x, maxWidth, if (t.timeline) 14f else 0f)
        }
        val meta = listOf(e.period, e.location).filter { it.isNotBlank() }.joinToString(" · ")
        if (meta.isNotBlank()) drawLines(meta, smallPaint, x, maxWidth)
        e.bullets.lines().map { it.trim().removePrefix("-").removePrefix("•").trim() }
            .filter { it.isNotBlank() }.forEach { b ->
                val lines = wrap(b, bodyPaint, maxWidth - 14f)
                lines.forEachIndexed { i, line ->
                    ensure(lineH)
                    if (i == 0) canvas.drawText("•", x, y, bodyPaint)
                    canvas.drawText(line, x + 14f, y, bodyPaint)
                    y += lineH
                }
            }
        y += lineH * 0.35f
    }
    fun sectionEntries(title: String, list: List<CvEntry>, x: Float, maxWidth: Float) {
        val real = list.filter {
            it.heading.isNotBlank() || it.organization.isNotBlank() || it.bullets.isNotBlank() }
        if (real.isEmpty()) return
        heading(title, x, maxWidth)
        real.forEach { entryBlock(it, x, maxWidth) }
    }
    fun sectionText(title: String, body: String, x: Float, maxWidth: Float) {
        if (body.isBlank()) return
        heading(title, x, maxWidth)
        drawLines(body.trim(), bodyPaint, x, maxWidth)
    }
    fun drawSection(key: String, x: Float, maxWidth: Float) {
        when (key) {
            "summary" -> sectionText("Professional Summary", cv.summary, x, maxWidth)
            "skills" -> sectionText("Skills", if (t.skillChips) cvSkillList(cv.skills).joinToString("  \u2022  ") else cvSkillsText(cv), x, maxWidth)
            "experience" -> sectionEntries("Work Experience", cv.experience, x, maxWidth)
            "projects" -> sectionEntries("Projects", cv.projects, x, maxWidth)
            "education" -> sectionEntries("Education", cv.education, x, maxWidth)
            "certifications" -> sectionText("Certifications", cv.certifications, x, maxWidth)
            "languages" -> sectionText("Languages", cv.languages, x, maxWidth)
        }
    }
    fun drawPhoto(cx: Float, cy: Float, radius: Float) {
        val bmp = if (cv.photoUri.isNotBlank()) try {
            context.contentResolver.openInputStream(Uri.parse(cv.photoUri))?.use {
                BitmapFactory.decodeStream(it)
            }
        } catch (e: Exception) { null } else null
        if (bmp != null) {
            val side = minOf(bmp.width, bmp.height)
            val src = Rect((bmp.width - side) / 2, (bmp.height - side) / 2,
                (bmp.width + side) / 2, (bmp.height + side) / 2)
            val dst = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.save()
            canvas.clipPath(Path().apply {
                addCircle(cx, cy, radius, Path.Direction.CW) })
            canvas.drawBitmap(bmp, src, dst,
                Paint().apply { isAntiAlias = true; isFilterBitmap = true })
            canvas.restore()
        } else {
            canvas.drawCircle(cx, cy, radius, Paint().apply {
                color = accent; isAntiAlias = true })
            val initials = cvInitials(cv.fullName)
            val p = paint(radius * 0.8f, 0xFFFFFFFF.toInt(), bold = true)
            canvas.drawText(initials, cx - p.measureText(initials) / 2,
                cy + radius * 0.28f, p)
        }
    }

    startPage()
    val contact = listOf(cv.email, cv.phone, cv.location, cv.links)
        .filter { it.isNotBlank() }.joinToString("  |  ")
    val order = normalizedSectionOrder(cv.sectionOrder)
    if (t.sidebar) {
        // Sidebar (photo/contact/skills/languages/certs) + main column in
        // the user's section order for the remaining sections.
        val sideW = 165f; val mainX = margin + sideW + 24f
        val mainW = pageW - margin - mainX
        canvas.drawRect(0f, 0f, margin + sideW, pageH.toFloat(),
            Paint().apply { color = 0xFFF3F4F6.toInt() })
        canvas.drawRect(0f, 0f, 6f, pageH.toFloat(),
            Paint().apply { color = accent })
        var sy = margin + 6f
        if (cv.showPhoto) { drawPhoto(margin + sideW / 2 - 14f, sy + 34f, 34f); sy += 84f }
        fun sideHeading(title: String) {
            sy += lineH * 0.8f
            canvas.drawText(title.uppercase(), margin - 14f, sy, headPaint); sy += lineH
        }
        fun sideText(body: String) {
            wrap(body, bodyPaint, sideW - 4f).forEach { line ->
                if (line.isNotBlank()) canvas.drawText(line, margin - 14f, sy, bodyPaint)
                sy += lineH
            }
        }
        if (contact.isNotBlank()) {
            sideHeading("Contact")
            listOf(cv.email, cv.phone, cv.location, cv.links).filter { it.isNotBlank() }
                .forEach { sideText(it) }
        }
        if (cv.skills.isNotBlank()) {
            sideHeading("Skills")
            cvSkillList(cv.skills).forEach { skill ->
                val r = cv.skillRatings[skill]
                sideText(if (cv.showSkillRatings && r != null)
                    "$skill  ${"●".repeat(r.coerceIn(1, 5))}${"○".repeat(5 - r.coerceIn(1, 5))}"
                else skill)
            }
        }
        if (cv.languages.isNotBlank()) { sideHeading("Languages"); sideText(cv.languages) }
        if (cv.certifications.isNotBlank()) {
            sideHeading("Certifications"); sideText(cv.certifications) }
        y = margin
        drawLines(cv.fullName.ifBlank { "Your Name" }, namePaint, mainX, mainW)
        if (cv.jobTitle.isNotBlank()) drawLines(cv.jobTitle, titlePaint, mainX, mainW)
        order.filter { it !in setOf("skills", "languages", "certifications") }
            .forEach { drawSection(it, mainX, mainW) }
    } else {
        val name = cv.fullName.ifBlank { "Your Name" }
        if (t.darkHeader) {
            val bandH = margin + t.nameSize * scale + lineH * 2.6f
            canvas.drawRect(0f, 0f, pageW.toFloat(), bandH,
                Paint().apply { color = accent })
            val textX = if (cv.showPhoto) margin + 84f else margin
            if (cv.showPhoto) drawPhoto(margin + 34f, bandH / 2 + 6f, 34f)
            y = margin + t.nameSize * scale * 0.8f
            val nx = if (t.headerCenter && !cv.showPhoto)
                (pageW - namePaint.measureText(name)) / 2 else textX
            canvas.drawText(name, nx, y, namePaint); y += lineH * 1.3f
            if (cv.jobTitle.isNotBlank()) {
                val tx = if (t.headerCenter && !cv.showPhoto)
                    (pageW - titlePaint.measureText(cv.jobTitle)) / 2 else textX
                canvas.drawText(cv.jobTitle, tx, y, titlePaint); y += lineH
            }
            y = bandH + lineH
            if (contact.isNotBlank()) drawLines(contact, smallPaint, margin, pageW - margin * 2)
        } else {
            val textX = if (cv.showPhoto) margin + 84f else margin
            val headW = pageW - margin - textX
            if (cv.showPhoto) drawPhoto(margin + 34f, margin + 34f, 34f)
            y += t.nameSize * scale * 0.6f
            if (t.headerCenter && !cv.showPhoto) {
                canvas.drawText(name, (pageW - namePaint.measureText(name)) / 2, y, namePaint)
                y += lineH * 1.4f
                if (cv.jobTitle.isNotBlank()) {
                    canvas.drawText(cv.jobTitle,
                        (pageW - titlePaint.measureText(cv.jobTitle)) / 2, y, titlePaint)
                    y += lineH
                }
                if (contact.isNotBlank()) {
                    wrap(contact, smallPaint, pageW - margin * 2).forEach { line ->
                        canvas.drawText(line,
                            (pageW - smallPaint.measureText(line)) / 2, y, smallPaint)
                        y += lineH
                    }
                }
            } else {
                // Long names wrap instead of running off the page.
                drawLines(name, namePaint, textX, headW)
                if (cv.jobTitle.isNotBlank()) drawLines(cv.jobTitle, titlePaint, textX, headW)
                if (contact.isNotBlank()) drawLines(contact, smallPaint, textX, headW)
            }
            if (cv.showPhoto) y = maxOf(y, margin + 76f)
            if (t.headingRule) {
                y += lineH * 0.3f
                canvas.drawLine(margin, y, pageW - margin, y, rulePaint); y += lineH * 0.4f
            }
        }
        val x = margin; val w = pageW - margin * 2
        order.forEach { drawSection(it, x, w) }
    }
    endPage()
    file.outputStream().use { doc.writeTo(it) }
    doc.close()
    return file
}

// ---------- Shared Job AI runner (no brand-voice injection) ----------
@Composable
fun rememberJobAiRunner(d: AppData, toast: (String) -> Unit):
        (String, (String) -> Unit, () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    return { prompt, onOk, onDone ->
        val provider = d.defaultTextProvider
        scope.launch {
            when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                    d.selectedModels[provider] ?: "", prompt, feature = "Job tools")) {
                is Ai.Result.Ok -> onOk(r.value)
                is Ai.Result.Err -> toast(r.message)
            }
            onDone()
        }
    }
}

@Composable
fun JobAiButton(label: String, busy: Boolean, d: AppData, onClick: () -> Unit) {
    if (!aiReady(d)) {
        Text("Connect AI in Workspace to use AI fill/rewrite.", color = Muted, fontSize = 12.sp)
    } else {
        PillButton(if (busy) "Working…" else label, Modifier.fillMaxWidth(), dark = false) {
            if (!busy) onClick()
        }
    }
}

/**
 * "Fix with AI" for any description/summary/text field: grammar, spelling
 * and professional polish via the default provider, facts kept. The
 * pre-fix text is remembered so Undo restores the user's original.
 * Honest without a key: tapping explains AI must be connected first.
 */
@Composable
fun FixWithAiButton(label: String, value: String, d: AppData,
                    toast: (String) -> Unit, contextTitle: String = "",
                    key: String = label, onChange: (String) -> Unit) {
    val run = rememberJobAiRunner(d, toast)
    var busy by remember(key) { mutableStateOf(false) }
    var original by remember(key) { mutableStateOf<String?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Chip(if (busy) "Fixing…" else "✦ Fix with AI", false) {
            when {
                busy -> Unit
                value.isBlank() ->
                    toast("Write something first — AI will fix grammar and polish it")
                !aiReady(d) ->
                    toast("Connect AI in Workspace to use Fix with AI")
                else -> {
                    busy = true
                    val before = value
                    run(fixWithAiPrompt(label, value, contextTitle), { text ->
                        original = before
                        onChange(text.trim())
                        toast("Fixed with AI — Undo restores your original")
                    }) { busy = false }
                }
            }
        }
        val orig = original
        if (orig != null && orig != value) {
            Chip("Undo AI fix", false) {
                onChange(orig); original = null; toast("Original restored")
            }
        }
    }
}

/** Sample content so template previews show a real mini page, not grey bars. */
fun cvPreviewSample(templateId: String): CvDocument = CvDocument(
    id = "sample", templateId = templateId, fullName = "Aisha Khan",
    jobTitle = "Digital Marketer", email = "aisha@mail.com",
    phone = "+971 50 123 4567", location = "Dubai, UAE",
    links = "linkedin.com/in/aishakhan",
    summary = "Marketer with 3 years growing social media and paid campaigns for retail brands.",
    skills = "Social Media, Meta Ads, SEO, Content, Canva, Analytics",
    experience = listOf(CvEntry("s1", "Social Media Manager", "Bright Agency",
        "2023 - Present", "Dubai",
        "- Increased engagement by 40% in 6 months\n- Managed 12 client accounts")),
    projects = listOf(CvEntry("s2", "Ramadan Campaign", "Retail Client", "2024", "",
        "- Reached 250k people, 3.2x ROAS")),
    education = listOf(CvEntry("s3", "BBA Marketing", "City University", "2018 - 2022")),
    certifications = "Meta Certified Digital Marketing Associate",
    languages = "English (Fluent), Urdu (Native)",
    showPhoto = cvTemplate(templateId).photo,
    accent = cvTemplate(templateId).accentName.ifBlank { "Black" },
    fontFamily = cvTemplate(templateId).fontName.ifBlank { "Sans" },
    cvMode = if (cvTemplate(templateId).europass) "europass" else "standard",
    dateOfBirth = "12 March 1998", nationality = "Pakistani",
    address = "Al Barsha, Dubai, UAE", motherTongue = "Urdu",
    languageSkills = listOf(
        EuropassLanguage("l1", "English", "B2", "C1", "B2", "B1"),
        EuropassLanguage("l2", "Arabic", "A2", "A1", "A2", "A1")),
    digitalSkills = "Meta Ads Manager, Google Analytics, Canva, WordPress, " +
        "Microsoft Office, CRM tools",
    additionalInfo = "Driving licence: UAE Category 3 (light vehicle). " +
        "Volunteer social media lead for a community sports club.")

@Composable
fun CvPhotoCircle(cv: CvDocument, size: androidx.compose.ui.unit.Dp) {
    if (cv.photoUri.isNotBlank()) {
        coil.compose.AsyncImage(cv.photoUri, "CV photo",
            Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(cvAccentColor(cv.accent)),
            Alignment.Center) {
            Text(cvInitials(cv.fullName), color = Color.White,
                fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
        }
    }
}

/**
 * Live A4-ratio preview of the actual draft in the chosen template/design.
 * Blank fields fall back to sample text so layout is always visible; typed
 * content replaces it instantly as the user edits.
 */
@Composable
fun CvLivePreview(cv: CvDocument, modifier: Modifier = Modifier, mini: Boolean = false,
                  fillSample: Boolean = true) {
    val t = cvTemplate(cv.templateId)
    val sample = cvPreviewSample(cv.templateId)
    // fillSample=false renders the truly blank template (fullscreen preview).
    val shown = if (!fillSample) cv.copy(
        fullName = cv.fullName.ifBlank { "Your Name" },
        jobTitle = cv.jobTitle.ifBlank { "Job Title" })
    else cv.copy(
        fullName = cv.fullName.ifBlank { sample.fullName },
        jobTitle = cv.jobTitle.ifBlank { sample.jobTitle },
        email = cv.email.ifBlank { sample.email },
        phone = cv.phone.ifBlank { sample.phone },
        location = cv.location.ifBlank { sample.location },
        links = cv.links.ifBlank { sample.links },
        summary = cv.summary.ifBlank { sample.summary },
        skills = cv.skills.ifBlank { sample.skills },
        experience = cv.experience.filter {
            it.heading.isNotBlank() || it.bullets.isNotBlank() }
            .ifEmpty { sample.experience },
        projects = cv.projects.filter {
            it.heading.isNotBlank() || it.bullets.isNotBlank() }
            .ifEmpty { sample.projects },
        education = cv.education.filter {
            it.heading.isNotBlank() || it.organization.isNotBlank() }
            .ifEmpty { sample.education },
        certifications = cv.certifications.ifBlank { sample.certifications },
        languages = cv.languages.ifBlank { sample.languages },
        dateOfBirth = cv.dateOfBirth.ifBlank { sample.dateOfBirth },
        nationality = cv.nationality.ifBlank { sample.nationality },
        address = cv.address.ifBlank { sample.address },
        motherTongue = cv.motherTongue.ifBlank { sample.motherTongue },
        languageSkills = cv.languageSkills.filter { it.language.isNotBlank() }
            .ifEmpty { sample.languageSkills },
        digitalSkills = cv.digitalSkills.ifBlank { sample.digitalSkills },
        additionalInfo = cv.additionalInfo.ifBlank { sample.additionalInfo })
    if (t.europass) {
        EuropassLivePreview(shown, t, modifier, mini)
        return
    }
    val accent = cvAccentColor(cv.accent)
    val family = cvFontFamily(cv.fontFamily)
    val scale = cv.fontScale.coerceIn(0.9f, 1.1f)
    val base = if (mini) 6.2f else 8.6f
    val body = (base * scale).sp
    val head = (base * 1.12f * scale).sp
    val nameSize = ((if (mini) 11f else 17f) * (t.nameSize / 24f) * scale).sp
    val gap = when (cv.spacing) { "Compact" -> 4.dp; "Airy" -> 10.dp; else -> 7.dp }
    val contact = listOf(shown.email, shown.phone, shown.location, shown.links)
        .filter { it.isNotBlank() }.joinToString("  |  ")

    @Composable
    fun Section(key: String) {
        val label = CV_SECTION_LABELS[key] ?: key
        Column(Modifier.padding(top = gap)) {
            Text(label.uppercase(), fontSize = head, fontWeight = FontWeight.Bold,
                color = accent, fontFamily = family, maxLines = 1)
            if (t.headingRule) Box(Modifier.fillMaxWidth().height(1.dp)
                .background(accent.copy(alpha = 0.55f)))
            Spacer(Modifier.height(3.dp))
            when (key) {
                "summary" -> Text(shown.summary, fontSize = body, color = Ink,
                    fontFamily = family, lineHeight = body * 1.35f,
                    maxLines = if (mini) 3 else 5, overflow = TextOverflow.Ellipsis)
                "skills" -> if (t.skillChips) {
                    cvSkillList(shown.skills).take(9).chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 3.dp)) {
                            row.forEach { skill ->
                                Box(Modifier.clip(RoundedCornerShape(50))
                                    .background(accent.copy(alpha = 0.12f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)) {
                                    Text(skill, fontSize = body * 0.92f, color = Ink,
                                        fontFamily = family, maxLines = 1)
                                }
                            }
                        }
                    }
                } else Text(cvSkillsText(shown), fontSize = body, color = Ink,
                    fontFamily = family, lineHeight = body * 1.35f,
                    maxLines = if (mini) 3 else 5, overflow = TextOverflow.Ellipsis)
                "certifications" -> Text(shown.certifications, fontSize = body,
                    color = Ink, fontFamily = family, maxLines = 3,
                    overflow = TextOverflow.Ellipsis)
                "languages" -> Text(shown.languages, fontSize = body, color = Ink,
                    fontFamily = family, maxLines = 2, overflow = TextOverflow.Ellipsis)
                else -> {
                    val list = when (key) {
                        "experience" -> shown.experience
                        "projects" -> shown.projects
                        else -> shown.education
                    }
                    list.take(if (mini) 1 else 3).forEach { e ->
                        val headLine = listOf(e.heading, e.organization)
                            .filter { it.isNotBlank() }.joinToString(" — ")
                        if (headLine.isNotBlank()) Row(
                            verticalAlignment = Alignment.CenterVertically) {
                            if (t.timeline) {
                                Box(Modifier.size(5.dp).clip(CircleShape)
                                    .background(accent))
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(headLine, fontSize = body,
                                fontWeight = FontWeight.SemiBold, color = Ink,
                                fontFamily = family, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                        val meta = listOf(e.period, e.location)
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        if (meta.isNotBlank()) Text(meta, fontSize = body * 0.92f,
                            color = Muted, fontFamily = family, maxLines = 1)
                        e.bullets.lines().map {
                            it.trim().removePrefix("-").removePrefix("•").trim() }
                            .filter { it.isNotBlank() }
                            .take(if (mini) 2 else 4).forEach { b ->
                                Text("•  $b", fontSize = body, color = Ink,
                                    fontFamily = family, lineHeight = body * 1.3f,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }
    }

    Column(modifier.clip(RoundedCornerShape(if (mini) 8.dp else 14.dp))
        .background(Color.White)
        .border(1.dp, Hairline, RoundedCornerShape(if (mini) 8.dp else 14.dp))) {
        if (t.sidebar) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.width(if (mini) 62.dp else 104.dp)
                    .background(Soft).padding(if (mini) 7.dp else 11.dp)) {
                    if (cv.showPhoto) {
                        CvPhotoCircle(shown, if (mini) 30.dp else 46.dp)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text("CONTACT", fontSize = head, fontWeight = FontWeight.Bold,
                        color = accent, fontFamily = family)
                    listOf(shown.email, shown.phone, shown.location, shown.links)
                        .filter { it.isNotBlank() }.forEach {
                            Text(it, fontSize = body * 0.92f, color = Ink,
                                fontFamily = family, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                        }
                    Spacer(Modifier.height(gap))
                    Text("SKILLS", fontSize = head, fontWeight = FontWeight.Bold,
                        color = accent, fontFamily = family)
                    cvSkillList(shown.skills).take(8).forEach { skill ->
                        val r = shown.skillRatings[skill]
                        Text(if (shown.showSkillRatings && r != null)
                            "$skill ${"●".repeat(r.coerceIn(1, 5))}" else skill,
                            fontSize = body, color = Ink, fontFamily = family,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(gap))
                    Text("LANGUAGES", fontSize = head, fontWeight = FontWeight.Bold,
                        color = accent, fontFamily = family)
                    Text(shown.languages, fontSize = body, color = Ink,
                        fontFamily = family, maxLines = 3,
                        overflow = TextOverflow.Ellipsis)
                }
                Column(Modifier.weight(1f).padding(if (mini) 8.dp else 13.dp)) {
                    Text(shown.fullName, fontSize = nameSize,
                        fontWeight = FontWeight.Bold, color = accent,
                        fontFamily = family, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    Text(shown.jobTitle, fontSize = body * 1.15f, color = Muted,
                        fontFamily = family, maxLines = 1)
                    normalizedSectionOrder(cv.sectionOrder)
                        .filter { it !in setOf("skills", "languages", "certifications") }
                        .forEach { Section(it) }
                }
            }
        } else {
            if (t.darkHeader) {
                Row(Modifier.fillMaxWidth().background(accent)
                    .padding(if (mini) 9.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (cv.showPhoto) {
                        CvPhotoCircle(shown.copy(accent = "Black"),
                            if (mini) 30.dp else 44.dp)
                        Spacer(Modifier.width(10.dp))
                    }
                    Column {
                        Text(shown.fullName, fontSize = nameSize,
                            fontWeight = FontWeight.Bold, color = Color.White,
                            fontFamily = family, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text(shown.jobTitle, fontSize = body * 1.15f,
                            color = Color.White.copy(alpha = 0.85f),
                            fontFamily = family, maxLines = 1)
                    }
                }
                Column(Modifier.padding(horizontal = if (mini) 9.dp else 14.dp,
                    vertical = if (mini) 6.dp else 10.dp)) {
                    Text(contact, fontSize = body * 0.92f, color = Muted,
                        fontFamily = family, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    normalizedSectionOrder(cv.sectionOrder).forEach { Section(it) }
                }
            } else {
                Column(Modifier.padding(if (mini) 9.dp else 14.dp),
                    horizontalAlignment = if (t.headerCenter && !cv.showPhoto)
                        Alignment.CenterHorizontally else Alignment.Start) {
                    if (cv.showPhoto) {
                        CvPhotoCircle(shown, if (mini) 30.dp else 44.dp)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(shown.fullName, fontSize = nameSize,
                        fontWeight = FontWeight.Bold, color = accent,
                        fontFamily = family, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    Text(shown.jobTitle, fontSize = body * 1.15f, color = Muted,
                        fontFamily = family, maxLines = 1)
                    Text(contact, fontSize = body * 0.92f, color = Muted,
                        fontFamily = family, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    if (t.headingRule) {
                        Spacer(Modifier.height(5.dp))
                        Box(Modifier.fillMaxWidth().height(1.2.dp).background(accent))
                    }
                    Column(Modifier.fillMaxWidth()) {
                        normalizedSectionOrder(cv.sectionOrder).forEach { Section(it) }
                    }
                }
            }
        }
    }
}

/** Europass live preview: blue headings, personal rows, CEFR grid. */
@Composable
fun EuropassLivePreview(cv: CvDocument, t: CvTemplate,
                        modifier: Modifier = Modifier, mini: Boolean = false) {
    val blue = Color(EUROPASS_BLUE_ARGB)
    val family = cvFontFamily(cv.fontFamily)
    val base = if (mini) 6.2f else 8.6f
    val body = base.sp
    val head = (base * 1.15f).sp
    val nameSize = (if (mini) 11f else 16f).sp
    val pad = if (mini) 9.dp else 14.dp

    @Composable
    fun EuSection(title: String, content: @Composable () -> Unit) {
        Column(Modifier.padding(top = if (mini) 6.dp else 9.dp)) {
            Text(title.uppercase(), fontSize = head, fontWeight = FontWeight.Bold,
                color = blue, fontFamily = family, maxLines = 1)
            Box(Modifier.fillMaxWidth().height(1.2.dp).background(blue))
            Spacer(Modifier.height(3.dp))
            content()
        }
    }
    @Composable
    fun EuEntries(list: List<CvEntry>) {
        list.filter { it.heading.isNotBlank() || it.organization.isNotBlank() }
            .take(if (mini) 1 else 3).forEach { e ->
                Row {
                    Text(listOf(e.period, e.location).filter { it.isNotBlank() }
                        .joinToString("\n"), fontSize = body * 0.92f, color = blue,
                        fontWeight = FontWeight.SemiBold, fontFamily = family,
                        modifier = Modifier.width(if (mini) 52.dp else 76.dp),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Column(Modifier.weight(1f)) {
                        Text(listOf(e.heading, e.organization)
                            .filter { it.isNotBlank() }.joinToString(" — "),
                            fontSize = body, fontWeight = FontWeight.SemiBold,
                            color = Ink, fontFamily = family, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        e.bullets.lines().map {
                            it.trim().removePrefix("-").removePrefix("•").trim() }
                            .filter { it.isNotBlank() }
                            .take(if (mini) 1 else 3).forEach { b ->
                                Text("•  $b", fontSize = body, color = Ink,
                                    fontFamily = family, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis)
                            }
                    }
                }
                Spacer(Modifier.height(3.dp))
            }
    }

    Column(modifier.clip(RoundedCornerShape(if (mini) 8.dp else 14.dp))
        .background(Color.White)
        .border(1.dp, Hairline, RoundedCornerShape(if (mini) 8.dp else 14.dp))) {
        if (t.sidebar) {
            Row(Modifier.fillMaxWidth().background(blue).padding(pad),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CURRICULUM VITAE", fontSize = body * 0.9f,
                        fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.8f),
                        fontFamily = family)
                    Text(cv.fullName.ifBlank { "Your Name" }, fontSize = nameSize,
                        fontWeight = FontWeight.Bold, color = Color.White,
                        fontFamily = family, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    if (cv.jobTitle.isNotBlank()) Text(cv.jobTitle,
                        fontSize = body * 1.1f, color = Color.White.copy(alpha = 0.85f),
                        fontFamily = family, maxLines = 1)
                }
                if (cv.showPhoto) CvPhotoCircle(cv, if (mini) 30.dp else 44.dp)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(pad),
                verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("CURRICULUM VITAE", fontSize = body * 0.9f,
                        fontWeight = FontWeight.Bold, color = blue, fontFamily = family)
                    Text(cv.fullName.ifBlank { "Your Name" }, fontSize = nameSize,
                        fontWeight = FontWeight.Bold, color = blue,
                        fontFamily = family, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    if (cv.jobTitle.isNotBlank()) Text(cv.jobTitle,
                        fontSize = body * 1.1f, color = Muted,
                        fontFamily = family, maxLines = 1)
                }
                if (cv.showPhoto) CvPhotoCircle(cv, if (mini) 30.dp else 44.dp)
            }
        }
        Column(Modifier.padding(horizontal = pad,
            vertical = if (mini) 2.dp else 6.dp)) {
            EuSection(EUROPASS_SECTIONS[0]) {
                listOf("Address" to listOf(cv.address, cv.location)
                        .filter { it.isNotBlank() }.joinToString(", "),
                    "Phone" to cv.phone, "Email" to cv.email, "Links" to cv.links,
                    "Date of birth" to cv.dateOfBirth,
                    "Nationality" to cv.nationality)
                    .filter { it.second.isNotBlank() }
                    .take(if (mini) 3 else 6).forEach { (k, v) ->
                        Row {
                            Text(k, fontSize = body * 0.92f, color = blue,
                                fontWeight = FontWeight.SemiBold, fontFamily = family,
                                modifier = Modifier.width(if (mini) 52.dp else 76.dp),
                                maxLines = 1)
                            Text(v, fontSize = body, color = Ink, fontFamily = family,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                if (cv.summary.isNotBlank()) Text(cv.summary, fontSize = body,
                    color = Ink, fontFamily = family, lineHeight = body * 1.35f,
                    maxLines = if (mini) 2 else 4, overflow = TextOverflow.Ellipsis)
            }
            EuSection(EUROPASS_SECTIONS[1]) { EuEntries(cv.experience) }
            EuSection(EUROPASS_SECTIONS[2]) { EuEntries(cv.education) }
            EuSection(EUROPASS_SECTIONS[3]) {
                if (cv.motherTongue.isNotBlank()) Text(
                    "Mother tongue: ${cv.motherTongue}", fontSize = body,
                    color = Ink, fontFamily = family, maxLines = 1)
                val rows = cv.languageSkills.filter { it.language.isNotBlank() }
                if (rows.isEmpty()) {
                    if (cv.languages.isNotBlank()) Text(cv.languages,
                        fontSize = body, color = Ink, fontFamily = family,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                } else {
                    Row(Modifier.fillMaxWidth().background(blue)
                        .padding(horizontal = 4.dp, vertical = 2.dp)) {
                        Text("Language", fontSize = body * 0.92f,
                            fontWeight = FontWeight.Bold, color = Color.White,
                            fontFamily = family, modifier = Modifier.weight(1.6f),
                            maxLines = 1)
                        CEFR_SKILLS.forEach { skill ->
                            Text(skill, fontSize = body * 0.92f,
                                fontWeight = FontWeight.Bold, color = Color.White,
                                fontFamily = family, modifier = Modifier.weight(1f),
                                maxLines = 1)
                        }
                    }
                    rows.take(if (mini) 2 else 4).forEach { l ->
                        Row(Modifier.fillMaxWidth()
                            .border(0.5.dp, blue.copy(alpha = 0.35f))
                            .padding(horizontal = 4.dp, vertical = 2.dp)) {
                            Text(l.language, fontSize = body,
                                fontWeight = FontWeight.SemiBold, color = Ink,
                                fontFamily = family, modifier = Modifier.weight(1.6f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            listOf(l.listening, l.reading, l.spoken, l.writing)
                                .forEach { level ->
                                    Text(normalizeCefr(level).ifBlank { "-" },
                                        fontSize = body, color = Ink,
                                        fontFamily = family,
                                        modifier = Modifier.weight(1f), maxLines = 1)
                                }
                        }
                    }
                }
            }
            EuSection(EUROPASS_SECTIONS[4]) {
                Text(cv.digitalSkills.ifBlank { cvSkillsText(cv) },
                    fontSize = body, color = Ink, fontFamily = family,
                    lineHeight = body * 1.35f, maxLines = if (mini) 2 else 4,
                    overflow = TextOverflow.Ellipsis)
            }
            val additional = listOf(cv.additionalInfo, cv.certifications)
                .filter { it.isNotBlank() }.joinToString("\n")
            if (additional.isNotBlank()) EuSection(EUROPASS_SECTIONS[5]) {
                Text(additional, fontSize = body, color = Ink, fontFamily = family,
                    lineHeight = body * 1.35f, maxLines = if (mini) 2 else 4,
                    overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(if (mini) 6.dp else 10.dp))
        }
    }
}

@Composable
fun CvTemplateCard(t: CvTemplate, selected: Boolean, cv: CvDocument,
                   modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Card)
        .border(if (selected) 2.dp else 1.dp, if (selected) Ink else Hairline,
            RoundedCornerShape(20.dp))
        .clickable { onClick() }.padding(10.dp)) {
        Box {
            // Real mini page: the user's own draft (sample text where blank).
            CvLivePreview(cv.copy(templateId = t.id,
                showPhoto = t.photo || cv.showPhoto,
                accent = t.accentName.ifBlank { cv.accent },
                fontFamily = t.fontName.ifBlank { cv.fontFamily }),
                Modifier.fillMaxWidth(), mini = true)
            if (selected) {
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp)
                    .clip(CircleShape).background(Ink), Alignment.Center) {
                    Icon(Icons.Filled.Check, "Selected", tint = OnAccent,
                        modifier = Modifier.size(14.dp))
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                color = Ink, modifier = Modifier.weight(1f), maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Box(Modifier.clip(RoundedCornerShape(50)).background(Soft)
                .padding(horizontal = 7.dp, vertical = 3.dp)) {
                Text(t.category, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    color = Ink, maxLines = 1)
            }
        }
        Text(t.description, color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (t.photo) Text("Photo template", color = Ink, fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold)
    }
}

/** #14 design controls: font, size, spacing, accent, photo, ratings, order. */
@Composable
fun CvDesignControls(cv: CvDocument, toast: (String) -> Unit,
                     onChange: (CvDocument) -> Unit) {
    val context = LocalContext.current
    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { /* temporary grant still works this session */ }
            onChange(cv.copy(photoUri = uri.toString(), showPhoto = true))
        }
    }
    CardBox(Modifier.fillMaxWidth()) {
        Text("Design", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 15.sp)
        Text("ATS-safe limits: standard fonts, 90-110% size, dark accents, real text.",
            color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(10.dp))
        Text("Font", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
        Spacer(Modifier.height(6.dp))
        ChipRow(CV_FONTS, cv.fontFamily) { onChange(cv.copy(fontFamily = it)) }
        Spacer(Modifier.height(10.dp))
        Text("Text size", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.9f to "90%", 1f to "100%", 1.1f to "110%").forEach { (v, label) ->
                Chip(label, cv.fontScale == v) { onChange(cv.copy(fontScale = v)) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Spacing", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
        Spacer(Modifier.height(6.dp))
        ChipRow(CV_SPACINGS, cv.spacing) { onChange(cv.copy(spacing = it)) }
        Spacer(Modifier.height(10.dp))
        Text("Accent colour", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            CV_ACCENTS.forEach { (name, argb) ->
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(argb))
                    .border(if (cv.accent == name) 3.dp else 1.dp,
                        if (cv.accent == name) Ink else Hairline, CircleShape)
                    .clickable { onChange(cv.copy(accent = name)) },
                    Alignment.Center) {
                    if (cv.accent == name) Icon(Icons.Filled.Check, name,
                        tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
        Text(cv.accent, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Show photo", fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp, color = Ink)
                Text("Off is safer for ATS portals; on for direct sharing.",
                    color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Switch(cv.showPhoto, { onChange(cv.copy(showPhoto = it)) })
        }
        if (cv.showPhoto) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                CvPhotoCircle(cv, 44.dp)
                PillButton(if (cv.photoUri.isBlank()) "Pick photo" else "Change photo",
                    Modifier.weight(1f), dark = false) {
                    pickPhoto.launch(PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (cv.photoUri.isNotBlank()) PillButton("Remove",
                    Modifier.weight(1f), dark = false) {
                    onChange(cv.copy(photoUri = "")); toast("Photo removed")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Skill ratings", fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp, color = Ink)
                Text("Optional 1-5 per skill. Off is cleaner for ATS.",
                    color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Switch(cv.showSkillRatings, { onChange(cv.copy(showSkillRatings = it)) })
        }
        if (cv.showSkillRatings) {
            val skills = cvSkillList(cv.skills)
            if (skills.isEmpty()) Text("Add skills below first, then rate them here.",
                color = Muted, fontSize = 12.sp)
            skills.forEach { skill ->
                val rating = cv.skillRatings[skill] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(skill, fontSize = 13.sp, color = Ink,
                        modifier = Modifier.weight(1f), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    (1..5).forEach { n ->
                        IconButton(onClick = {
                            onChange(cv.copy(skillRatings =
                                cv.skillRatings + (skill to n)))
                        }, modifier = Modifier.size(30.dp)) {
                            Icon(if (n <= rating) Icons.Filled.Star
                                else Icons.Filled.StarBorder,
                                "Rate $skill $n", tint = Ink,
                                modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (isEuropass(cv)) {
            Text("Europass section order", fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp, color = Ink)
            Text("Fixed Europe-standard order: " + EUROPASS_SECTIONS.joinToString(" → ") + ".",
                color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
            return@CardBox
        }
        Text("Section order", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
        Text("Move sections up/down — preview and PDF follow this order.",
            color = Muted, fontSize = 11.sp)
        normalizedSectionOrder(cv.sectionOrder).forEachIndexed { i, key ->
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(12.dp)).background(Soft)
                    .padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text("${i + 1}. ${CV_SECTION_LABELS[key]}", fontSize = 13.sp,
                    color = Ink, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    onChange(cv.copy(sectionOrder = moveCvSection(cv.sectionOrder, key, -1)))
                }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.KeyboardArrowUp, "Move up", tint = Ink)
                }
                IconButton(onClick = {
                    onChange(cv.copy(sectionOrder = moveCvSection(cv.sectionOrder, key, 1)))
                }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Move down", tint = Ink)
                }
            }
        }
    }
}

@Composable
fun CvEntryEditor(
    title: String, entries: List<CvEntry>, jobTitle: String, d: AppData,
    toast: (String) -> Unit, onChange: (List<CvEntry>) -> Unit
) {
    val run = rememberJobAiRunner(d, toast)
    var busyId by remember { mutableStateOf<String?>(null) }
    SectionLabel(title)
    entries.forEachIndexed { idx, e ->
        CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${when (title) { "Experience", "Work experience" -> "Role"; "Projects" -> "Project"; else -> "Education" }} ${idx + 1}", fontWeight = FontWeight.SemiBold,
                    color = Ink, modifier = Modifier.weight(1f))
                IconButton(onClick = { onChange(entries.filter { it.id != e.id }) }) {
                    Icon(Icons.Filled.Delete, "Remove", tint = Muted)
                }
            }
            Field(e.heading, { v -> onChange(entries.map { if (it.id == e.id) it.copy(heading = v) else it }) },
                if (title.startsWith("Education")) "Degree / qualification" else "Role / project name")
            Spacer(Modifier.height(8.dp))
            Field(e.organization, { v -> onChange(entries.map { if (it.id == e.id) it.copy(organization = v) else it }) },
                if (title.startsWith("Education")) "Institution" else "Company / organisation")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    Field(e.period, { v -> onChange(entries.map { if (it.id == e.id) it.copy(period = v) else it }) },
                        "Period (2022 - Present)")
                }
                Box(Modifier.weight(1f)) {
                    Field(e.location, { v -> onChange(entries.map { if (it.id == e.id) it.copy(location = v) else it }) },
                        "Location")
                }
            }
            Spacer(Modifier.height(8.dp))
            Field(e.bullets, { v -> onChange(entries.map { if (it.id == e.id) it.copy(bullets = v) else it }) },
                "Bullet points (one per line)", singleLine = false, minLines = 3)
            Spacer(Modifier.height(8.dp))
            FixWithAiButton("CV bullet points", e.bullets, d, toast,
                contextTitle = jobTitle, key = "bullets-" + e.id) { fixed ->
                onChange(entries.map { if (it.id == e.id) it.copy(bullets = fixed) else it })
            }
            Spacer(Modifier.height(8.dp))
            JobAiButton("✦ AI quantified bullets (add numbers)", busyId == e.id + "-q", d) {
                if (e.bullets.isBlank()) { toast("Write rough bullets first"); return@JobAiButton }
                busyId = e.id + "-q"
                run(cvQuantifiedPrompt(e.bullets, jobTitle), { text ->
                    onChange(entries.map { if (it.id == e.id) it.copy(bullets = text.trim()) else it })
                    toast("Fill every [bracket] with your real numbers")
                }) { busyId = null }
            }
        }
    }
    PillButton("+ Add ${when (title) { "Experience", "Work experience" -> "role"; "Projects" -> "project"; else -> "education" }}", Modifier.fillMaxWidth(), dark = false) {
        onChange(entries + CvEntry(newId()))
    }
}

@Composable
fun CvMakerScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                  back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val run = rememberJobAiRunner(d, toast)
    var tab by rememberRestoredValue("cv-tab", "My CVs")
    var draft by remember { mutableStateOf(blankCv()) }
    var busy by remember { mutableStateOf<String?>(null) }
    // AI quick-generate inputs
    var aiName by remember { mutableStateOf("") }
    var aiTitle by remember { mutableStateOf("") }
    var aiYears by remember { mutableStateOf("") }
    var aiSkills by remember { mutableStateOf("") }
    var aiEducation by remember { mutableStateOf("") }
    var aiExtra by remember { mutableStateOf("") }
    // ATS
    var jd by remember { mutableStateOf("") }
    var ats by remember { mutableStateOf<AtsResult?>(null) }
    var showPreview by remember { mutableStateOf(true) }
    var templateCategory by remember { mutableStateOf("All") }
    var autofillDetails by remember { mutableStateOf("") }
    var previewTemplate by remember { mutableStateOf<CvTemplate?>(null) }

    fun saveDraft() {
        val toSave = draft.copy(updatedAt = System.currentTimeMillis(),
            title = draft.title.ifBlank { "My CV" })
        draft = toSave
        update { data ->
            data.copy(cvs = if (data.cvs.any { it.id == toSave.id })
                data.cvs.map { if (it.id == toSave.id) toSave else it }
            else listOf(toSave) + data.cvs)
        }
        toast("CV saved")
    }

    Screen("CV / Resume Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("cv-maker")) {
            item {
                ToolHeaderBand(ArtKind.Cv,
                    "35 templates — ATS-safe, premium/photo and Europass — with live " +
                    "preview, AI autofill, Fix with AI, ATS check, quality PDF export.")
                Spacer(Modifier.height(12.dp))
                ChipRow(listOf("My CVs", "Templates", "Editor", "ATS Check"), tab) { tab = it }
                Spacer(Modifier.height(8.dp))
            }
            when (tab) {
                "My CVs" -> {
                    item {
                        PillButton("+ New CV", Modifier.fillMaxWidth()) {
                            draft = blankCv(); tab = "Templates"
                        }
                        Spacer(Modifier.height(10.dp))
                        CardBox(Modifier.fillMaxWidth()) {
                            Text("✦ AI generate CV from minimal details",
                                fontWeight = FontWeight.SemiBold, color = Ink)
                            Text("Give a few details — AI drafts summary, skills, experience bullets and more. " +
                                "Review everything; placeholders show where facts are missing.",
                                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                            Spacer(Modifier.height(10.dp))
                            Field(aiName, { aiName = it }, "Full name")
                            Spacer(Modifier.height(8.dp))
                            Field(aiTitle, { aiTitle = it }, "Target job title")
                            Spacer(Modifier.height(8.dp))
                            Field(aiYears, { aiYears = it }, "Experience (e.g. 3 years digital marketing)")
                            Spacer(Modifier.height(8.dp))
                            Field(aiSkills, { aiSkills = it }, "Skills (comma separated)", singleLine = false, minLines = 2)
                            Spacer(Modifier.height(8.dp))
                            Field(aiEducation, { aiEducation = it }, "Education (optional)")
                            Spacer(Modifier.height(8.dp))
                            Field(aiExtra, { aiExtra = it }, "Extra details (optional)", singleLine = false, minLines = 2)
                            Spacer(Modifier.height(8.dp))
                            FixWithAiButton("CV details", aiExtra, d, toast,
                                contextTitle = aiTitle, key = "ai-extra") { aiExtra = it }
                            Spacer(Modifier.height(10.dp))
                            JobAiButton("Generate my CV", busy == "gen", d) {
                                if (aiName.isBlank() || aiTitle.isBlank()) {
                                    toast("Name and target job title are needed"); return@JobAiButton
                                }
                                busy = "gen"
                                run(cvGeneratePrompt(aiName, aiTitle, aiYears, aiSkills, aiEducation, aiExtra),
                                    { text ->
                                        draft = parseAiCv(text, blankCv().copy(
                                            fullName = aiName.trim(), jobTitle = aiTitle.trim(),
                                            skills = aiSkills.trim(),
                                            title = "$aiTitle CV"))
                                        tab = "Editor"
                                        toast("Draft ready — review and edit every box")
                                    }) { busy = null }
                            }
                        }
                        SectionLabel("Saved CVs (${d.cvs.size})")
                        if (d.cvs.isEmpty()) Text("No saved CVs yet — create one or let AI draft it above.",
                            color = Muted, fontSize = 13.sp)
                    }
                    items(d.cvs, key = { it.id }, contentType = { "cv" }) { cv ->
                        CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            Text(cv.title, fontWeight = FontWeight.SemiBold, color = Ink)
                            Text("${cv.fullName.ifBlank { "No name" }} · ${cv.jobTitle.ifBlank { "No title" }} · " +
                                cvTemplate(cv.templateId).name,
                                color = Muted, fontSize = 12.sp)
                            Text("Updated ${fmtDateTime(cv.updatedAt)}", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PillButton("Edit", Modifier.weight(1f)) { draft = cv; tab = "Editor" }
                                PillButton("PDF", Modifier.weight(1f), dark = false) {
                                    try {
                                        shareFile(context, writeCvPdf(context, cv),
                                            "application/pdf", "Share CV PDF")
                                    } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                                }
                                PillButton("Duplicate", Modifier.weight(1f), dark = false) {
                                    val copy = cv.copy(id = newId(), title = cv.title + " copy",
                                        createdAt = System.currentTimeMillis(),
                                        updatedAt = System.currentTimeMillis())
                                    update { it.copy(cvs = listOf(copy) + it.cvs) }
                                    toast("Duplicated")
                                }
                                IconButton(onClick = {
                                    update { it.copy(cvs = it.cvs.filter { x -> x.id != cv.id }) }
                                    toast("Deleted")
                                }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                            }
                        }
                    }
                }
                "Templates" -> {
                    item {
                        Text("Real mini-page previews of your CV. Tap a template for a " +
                            "fullscreen preview (demo data on/off, AI fill). ATS templates " +
                            "keep selectable text and standard headings; Photo templates " +
                            "turn your photo on; Europass templates use the Europe-standard " +
                            "sections with a CEFR language grid.",
                            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(12.dp))
                        ChipRow(listOf("All") + CV_TEMPLATES.map { it.category }.distinct(),
                            templateCategory) { templateCategory = it }
                        Spacer(Modifier.height(12.dp))
                        Text("Live preview — ${cvTemplate(draft.templateId).name}",
                            fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        CvLivePreview(draft, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(14.dp))
                    }
                    items(CV_TEMPLATES.filter {
                        templateCategory == "All" || it.category == templateCategory
                    }.chunked(2), key = { it.first().id },
                        contentType = { "cvTemplateRow" }) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(bottom = 10.dp)) {
                            row.forEach { t ->
                                CvTemplateCard(t, draft.templateId == t.id, draft,
                                    Modifier.weight(1f)) { previewTemplate = t }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    item {
                        PillButton("Continue to Editor", Modifier.fillMaxWidth()) { tab = "Editor" }
                        Spacer(Modifier.height(16.dp))
                    }
                }
                "Editor" -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Live preview · ${cvTemplate(draft.templateId).name}",
                                color = Ink, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f))
                            Chip(if (showPreview) "Hide" else "Show", showPreview) {
                                showPreview = !showPreview
                            }
                        }
                        if (showPreview) {
                            Spacer(Modifier.height(8.dp))
                            CvLivePreview(draft, Modifier.fillMaxWidth())
                            Text("Preview updates as you type. Blank fields show sample text.",
                                color = Muted, fontSize = 11.sp)
                        }
                        SectionLabel("CV format")
                        ChipRow(listOf("Standard", "Europass"),
                            if (isEuropass(draft)) "Europass" else "Standard") { sel ->
                            draft = when {
                                sel == "Europass" && !isEuropass(draft) ->
                                    applyCvTemplate(draft, cvTemplate("europass-classic"))
                                sel == "Standard" && isEuropass(draft) ->
                                    applyCvTemplate(draft, cvTemplate("classic-ats"))
                                else -> draft
                            }
                            toast(if (sel == "Europass")
                                "Europass mode — Europe-standard sections + CEFR grid"
                            else "Standard CV mode")
                        }
                        if (isEuropass(draft)) Text(
                            "Europass: personal information, work experience, education " +
                                "and training, language skills (CEFR A1-C2), digital skills " +
                                "and additional information — exported as a blue Europass-style PDF.",
                            color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                        Spacer(Modifier.height(12.dp))
                        CardBox(Modifier.fillMaxWidth()) {
                            Text("✦ Autofill with AI", fontWeight = FontWeight.SemiBold,
                                color = Ink, fontSize = 15.sp)
                            Text("Describe yourself — AI fills the empty fields below " +
                                "from your details using your default provider. Text you " +
                                "already typed is kept; placeholders mark missing facts." +
                                if (!aiReady(d)) " Connect AI in Workspace first — " +
                                    "demo autofill works offline." else "",
                                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                            Spacer(Modifier.height(10.dp))
                            Field(autofillDetails, { autofillDetails = it },
                                "Your details / prompt (role, years, skills, education, languages…)",
                                singleLine = false, minLines = 3)
                            Spacer(Modifier.height(10.dp))
                            PillButton(if (busy == "autofill") "Autofilling…"
                                else "✦ Autofill with AI", Modifier.fillMaxWidth()) {
                                if (busy == "autofill") return@PillButton
                                if (!aiReady(d)) {
                                    toast("Connect AI in Workspace to use Autofill with AI — or use demo autofill")
                                    return@PillButton
                                }
                                if (autofillDetails.isBlank() && draft.fullName.isBlank() &&
                                    draft.jobTitle.isBlank()) {
                                    toast("Add your details, or at least name + job title, first")
                                    return@PillButton
                                }
                                busy = "autofill"
                                run(cvAutofillPrompt(draft, autofillDetails), { text ->
                                    draft = mergeAutofill(draft, parseAiCv(text, draft))
                                    toast("Autofilled — review every field before saving")
                                }) { busy = null }
                            }
                            Spacer(Modifier.height(8.dp))
                            PillButton("Demo autofill (offline sample)",
                                Modifier.fillMaxWidth(), dark = false) {
                                val demo = cvPreviewSample(draft.templateId)
                                draft = mergeAutofill(draft.copy(
                                    fullName = draft.fullName.ifBlank { demo.fullName },
                                    jobTitle = draft.jobTitle.ifBlank { demo.jobTitle },
                                    email = draft.email.ifBlank { demo.email },
                                    phone = draft.phone.ifBlank { demo.phone },
                                    location = draft.location.ifBlank { demo.location },
                                    links = draft.links.ifBlank { demo.links }), demo)
                                toast("Demo details filled — replace every detail with your own")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        CvDesignControls(draft, toast) { draft = it }
                        Spacer(Modifier.height(8.dp))
                        Field(draft.title, { draft = draft.copy(title = it) }, "CV name (for your list)")
                        SectionLabel("Personal details")
                        Field(draft.fullName, { draft = draft.copy(fullName = it) }, "Full name")
                        Spacer(Modifier.height(8.dp))
                        Field(draft.jobTitle, { draft = draft.copy(jobTitle = it) }, "Job title")
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) {
                                Field(draft.email, { draft = draft.copy(email = it) }, "Email")
                            }
                            Box(Modifier.weight(1f)) {
                                Field(draft.phone, { draft = draft.copy(phone = it) }, "Phone")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Field(draft.location, { draft = draft.copy(location = it) }, "Location (City, Country)")
                        Spacer(Modifier.height(8.dp))
                        Field(draft.links, { draft = draft.copy(links = it) },
                            "Links (LinkedIn, portfolio, GitHub)")
                        if (isEuropass(draft)) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) {
                                    Field(draft.dateOfBirth,
                                        { draft = draft.copy(dateOfBirth = it) },
                                        "Date of birth")
                                }
                                Box(Modifier.weight(1f)) {
                                    Field(draft.nationality,
                                        { draft = draft.copy(nationality = it) },
                                        "Nationality")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Field(draft.address, { draft = draft.copy(address = it) },
                                "Address (street, postcode, city, country)")
                        }
                        SectionLabel(if (isEuropass(draft)) "About me"
                            else "Professional summary")
                        Field(draft.summary, { draft = draft.copy(summary = it) },
                            "Summary", singleLine = false, minLines = 3)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) {
                                JobAiButton("✦ AI fill summary", busy == "summary", d) {
                                    busy = "summary"
                                    run(cvFillPrompt("professional summary (3-4 lines)", draft),
                                        { draft = draft.copy(summary = it.trim()) }) { busy = null }
                                }
                            }
                            Box(Modifier.weight(1f)) {
                                FixWithAiButton("professional summary", draft.summary,
                                    d, toast, contextTitle = draft.jobTitle,
                                    key = "summary") { fixed ->
                                    draft = draft.copy(summary = fixed)
                                }
                            }
                        }
                        SectionLabel("Skills")
                        Field(draft.skills, { draft = draft.copy(skills = it) },
                            "Skills (comma separated)", singleLine = false, minLines = 2)
                        Spacer(Modifier.height(8.dp))
                        JobAiButton("✦ AI suggest skills for this role", busy == "skills", d) {
                            if (draft.jobTitle.isBlank()) { toast("Add your job title first"); return@JobAiButton }
                            busy = "skills"
                            run(cvFillPrompt("skills list (comma separated, 10-14 skills)", draft),
                                { draft = draft.copy(skills = it.trim()) }) { busy = null }
                        }
                        Spacer(Modifier.height(8.dp))
                        FixWithAiButton("skills list", draft.skills, d, toast,
                            contextTitle = draft.jobTitle, key = "skills") { fixed ->
                            draft = draft.copy(skills = fixed)
                        }
                    }
                    item {
                        val europass = isEuropass(draft)
                        CvEntryEditor(if (europass) "Work experience" else "Experience",
                            draft.experience, draft.jobTitle, d, toast) {
                            draft = draft.copy(experience = it)
                        }
                        if (!europass) CvEntryEditor("Projects", draft.projects,
                            draft.jobTitle, d, toast) {
                            draft = draft.copy(projects = it)
                        }
                        CvEntryEditor(if (europass) "Education and training" else "Education",
                            draft.education, draft.jobTitle, d, toast) {
                            draft = draft.copy(education = it)
                        }
                        if (europass) {
                            SectionLabel("Language skills (CEFR A1-C2)")
                            Field(draft.motherTongue,
                                { draft = draft.copy(motherTongue = it) }, "Mother tongue")
                            Spacer(Modifier.height(10.dp))
                            draft.languageSkills.forEach { lang ->
                                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.weight(1f)) {
                                            Field(lang.language, { v ->
                                                draft = draft.copy(languageSkills =
                                                    draft.languageSkills.map {
                                                        if (it.id == lang.id)
                                                            it.copy(language = v) else it })
                                            }, "Language (e.g. English)")
                                        }
                                        IconButton(onClick = {
                                            draft = draft.copy(languageSkills =
                                                draft.languageSkills.filter { it.id != lang.id })
                                        }) {
                                            Icon(Icons.Filled.Delete, "Remove language",
                                                tint = Muted)
                                        }
                                    }
                                    CEFR_SKILLS.forEachIndexed { idx, skill ->
                                        val level = when (idx) {
                                            0 -> lang.listening; 1 -> lang.reading
                                            2 -> lang.spoken; else -> lang.writing
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(skill, fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp, color = Ink)
                                        Spacer(Modifier.height(4.dp))
                                        ChipRow(CEFR_LEVELS, level) { picked ->
                                            draft = draft.copy(languageSkills =
                                                draft.languageSkills.map {
                                                    if (it.id != lang.id) it else when (idx) {
                                                        0 -> it.copy(listening = picked)
                                                        1 -> it.copy(reading = picked)
                                                        2 -> it.copy(spoken = picked)
                                                        else -> it.copy(writing = picked)
                                                    }
                                                })
                                        }
                                    }
                                }
                            }
                            PillButton("+ Add language", Modifier.fillMaxWidth(),
                                dark = false) {
                                draft = draft.copy(languageSkills =
                                    draft.languageSkills + EuropassLanguage(newId()))
                            }
                            SectionLabel("Digital skills")
                            Field(draft.digitalSkills,
                                { draft = draft.copy(digitalSkills = it) },
                                "Digital skills (tools, software, platforms)",
                                singleLine = false, minLines = 2)
                            Spacer(Modifier.height(8.dp))
                            FixWithAiButton("digital skills", draft.digitalSkills, d,
                                toast, contextTitle = draft.jobTitle,
                                key = "digital") { fixed ->
                                draft = draft.copy(digitalSkills = fixed)
                            }
                            SectionLabel("Additional information")
                            Field(draft.additionalInfo,
                                { draft = draft.copy(additionalInfo = it) },
                                "Driving licence, hobbies, volunteering, publications…",
                                singleLine = false, minLines = 2)
                            Spacer(Modifier.height(8.dp))
                            FixWithAiButton("additional information",
                                draft.additionalInfo, d, toast,
                                contextTitle = draft.jobTitle,
                                key = "additional") { fixed ->
                                draft = draft.copy(additionalInfo = fixed)
                            }
                        }
                        SectionLabel("More")
                        Field(draft.certifications, { draft = draft.copy(certifications = it) },
                            "Certifications (one per line)", singleLine = false, minLines = 2)
                        Spacer(Modifier.height(8.dp))
                        FixWithAiButton("certifications", draft.certifications, d, toast,
                            contextTitle = draft.jobTitle, key = "certifications") { fixed ->
                            draft = draft.copy(certifications = fixed)
                        }
                        if (!europass) {
                            Spacer(Modifier.height(8.dp))
                            Field(draft.languages, { draft = draft.copy(languages = it) },
                                "Languages (e.g. Nepali (Native), English (Fluent))")
                            Spacer(Modifier.height(8.dp))
                            FixWithAiButton("languages", draft.languages, d, toast,
                                contextTitle = draft.jobTitle, key = "languages") { fixed ->
                                draft = draft.copy(languages = fixed)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        PillButton("Save CV", Modifier.fillMaxWidth()) { saveDraft() }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton(if (isEuropass(draft)) "Export Europass PDF"
                                else "Export PDF", Modifier.weight(1f)) {
                                try {
                                    shareFile(context, writeCvPdf(context, draft),
                                        "application/pdf", "Share CV PDF")
                                } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                            }
                            PillButton("Copy text", Modifier.weight(1f), dark = false) {
                                clipboard.setText(AnnotatedString(cvPlainText(draft)))
                                toast("CV text copied")
                            }
                            PillButton("Share text", Modifier.weight(1f), dark = false) {
                                shareText(context, cvPlainText(draft), "Share CV")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        PillButton("Check ATS score", Modifier.fillMaxWidth(), dark = false) { tab = "ATS Check" }
                        Spacer(Modifier.height(20.dp))
                    }
                }
                else -> { // ATS Check
                    item {
                        Text("Paste the job description. This is an honest keyword heuristic on your " +
                            "device — not a real ATS — but it shows which job keywords your CV is missing.",
                            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                        if (isEuropass(draft)) Text(
                            "Europass CVs are for European employers/institutions — for ATS " +
                                "portals, switch to a Standard ATS template in the Editor.",
                            color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("Checking: ${draft.title} (${draft.fullName.ifBlank { "no name" }})",
                            fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Field(jd, { jd = it }, "Paste job description",
                            singleLine = false, minLines = 6)
                        Spacer(Modifier.height(10.dp))
                        PillButton("Run ATS check", Modifier.fillMaxWidth()) {
                            if (jd.isBlank()) toast("Paste a job description first")
                            else ats = atsCheck(draft, jd)
                        }
                        ats?.let { r ->
                            Spacer(Modifier.height(16.dp))
                            CardBox(Modifier.fillMaxWidth()) {
                                Text("ATS match score: ${r.score}/100",
                                    fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
                                Text(when {
                                    r.score >= 75 -> "Strong match — review missing keywords below."
                                    r.score >= 50 -> "Decent match — add missing keywords where they are true for you."
                                    else -> "Weak match — tailor skills and bullets to this job (only what is true)."
                                }, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                                Spacer(Modifier.height(10.dp))
                                Text("Matched keywords (${r.matched.size})",
                                    fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 13.sp)
                                Text(r.matched.joinToString(", ").ifBlank { "None yet" },
                                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                                Spacer(Modifier.height(8.dp))
                                Text("Missing keywords (${r.missing.size})",
                                    fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 13.sp)
                                Text(r.missing.joinToString(", ").ifBlank { "None — great coverage" },
                                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                                Spacer(Modifier.height(6.dp))
                                Text("Quantified bullets: ${r.quantifiedBullets}/${r.totalBullets}",
                                    color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                if (r.missing.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("Tap a missing keyword to add it to Skills — only if it is true for you:",
                                        color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Row(Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        r.missing.take(12).forEach { kw ->
                                            Chip("+ $kw", false) {
                                                val cur = cvSkillList(draft.skills)
                                                if (cur.none { it.equals(kw, true) }) {
                                                    draft = draft.copy(skills =
                                                        (cur + kw.replaceFirstChar {
                                                            it.uppercase() })
                                                            .joinToString(", "))
                                                    ats = atsCheck(draft, jd)
                                                    toast("Added to skills — keep only if true")
                                                }
                                            }
                                        }
                                    }
                                }
                                if (r.suggestions.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text("How to improve", fontWeight = FontWeight.SemiBold,
                                        color = Ink, fontSize = 13.sp)
                                    r.suggestions.forEach { tip ->
                                        Text("•  $tip", color = Muted, fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.padding(vertical = 2.dp))
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                r.checks.forEach { (label, ok) ->
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 2.dp)) {
                                        Icon(if (ok) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                            null, tint = if (ok) Ink else Muted,
                                            modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(label, fontSize = 13.sp, color = Ink)
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            JobAiButton("✦ AI tailor summary to this job", busy == "tailor", d) {
                                busy = "tailor"
                                run("Rewrite this CV summary to match the job description keywords " +
                                    "where they are true for the candidate. Never invent facts.\n" +
                                    "Job description:\n${jd.take(3000)}\n\nSummary:\n${draft.summary}\n" +
                                    "Skills: ${draft.skills}\nOutput ONLY the new summary.",
                                    { draft = draft.copy(summary = it.trim()); toast("Summary tailored — review in Editor") }
                                ) { busy = null }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
    }

    // Fullscreen CV template preview (demo toggle + AI fill whole CV).
    previewTemplate?.let { t ->
        val design = applyCvTemplate(draft, t)
        TemplatePreviewDialog(
            title = t.name,
            subtitle = "${t.category} · ${t.description}",
            d = d, toast = toast,
            onClose = { previewTemplate = null },
            onUse = {
                draft = applyCvTemplate(draft, t); tab = "Editor"
                toast("${t.name} selected")
            },
            onUseDemo = {
                draft = cvPreviewSample(t.id).copy(
                    id = newId(), title = "Demo CV — ${t.name}",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    sectionOrder = draft.sectionOrder,
                    fontScale = draft.fontScale, spacing = draft.spacing)
                tab = "Editor"
                toast("Demo CV loaded — replace every detail with your own")
            },
            aiLabel = "✦ AI fill whole CV in this template",
            aiInputLabel = "Your details: name, target job, years, skills, education…",
            aiInputRequired = draft.fullName.isBlank() && draft.jobTitle.isBlank(),
            aiPrompt = { details ->
                cvGeneratePrompt(
                    draft.fullName.ifBlank { "[Your Name — see details]" },
                    draft.jobTitle.ifBlank { "[Target Role — see details]" },
                    "", draft.skills, "",
                    details + "\nTemplate style: ${t.name} (${t.description})")
            },
            onAiResult = { text ->
                draft = parseAiCv(text, design)
                tab = "Editor"
                toast("AI draft ready — review and edit every box")
                true
            },
            goWorkspace = goWorkspace
        ) { demo ->
            if (demo) CvLivePreview(
                cvPreviewSample(t.id).copy(
                    sectionOrder = draft.sectionOrder,
                    fontScale = draft.fontScale, spacing = draft.spacing),
                Modifier.fillMaxWidth())
            else CvLivePreview(
                design.copy(fullName = "", jobTitle = "", email = "", phone = "",
                    location = "", links = "", summary = "", skills = "",
                    experience = emptyList(), education = emptyList(),
                    projects = emptyList(), certifications = "", languages = "",
                    dateOfBirth = "", nationality = "", address = "",
                    motherTongue = "", languageSkills = emptyList(),
                    digitalSkills = "", additionalInfo = "",
                    showPhoto = t.photo),
                Modifier.fillMaxWidth(), fillSample = false)
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo person (Aisha Khan) — your CV keeps your own " +
                    "details and design choices."
                else "Blank template — section headings only, ready for your details.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- Cover Letter Maker ----------
@Composable
fun CoverLetterScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                      back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val run = rememberJobAiRunner(d, toast)
    var draft by remember { mutableStateOf(CoverLetter(newId(),
        createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis())) }
    var jd by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var previewTemplate by remember { mutableStateOf<Pair<String, String>?>(null) }
    val selectedCv = d.cvs.firstOrNull { it.id == draft.cvId }

    fun saveDraft() {
        val toSave = draft.copy(updatedAt = System.currentTimeMillis(),
            title = draft.title.ifBlank {
                listOf(draft.jobTitle, draft.company).filter { it.isNotBlank() }
                    .joinToString(" @ ").ifBlank { "Cover Letter" } })
        draft = toSave
        update { data ->
            data.copy(coverLetters = if (data.coverLetters.any { it.id == toSave.id })
                data.coverLetters.map { if (it.id == toSave.id) toSave else it }
            else listOf(toSave) + data.coverLetters)
        }
        toast("Cover letter saved")
    }

    Screen("Cover Letter Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("cover-letter")) {
            item {
                ToolHeaderBand(ArtKind.Letter,
                    "Pick a template and tone, add the job, and AI writes a letter matched to your CV.")
                SectionLabel("Template")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    COVER_TEMPLATES.forEach { (name, desc) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Card)
                            .border(if (draft.template == name) 2.dp else 1.dp,
                                if (draft.template == name) Ink else Hairline, RoundedCornerShape(20.dp))
                            .clickable { previewTemplate = name to desc }.padding(12.dp)) {
                            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                            Text(desc, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                            Spacer(Modifier.height(6.dp))
                            Text("Tap to preview", color = Ink, fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                SectionLabel("Tone")
                ChipRow(COVER_TONES, draft.tone) { draft = draft.copy(tone = it) }
                SectionLabel("Job")
                Field(draft.jobTitle, { draft = draft.copy(jobTitle = it) }, "Job title")
                Spacer(Modifier.height(8.dp))
                Field(draft.company, { draft = draft.copy(company = it) }, "Company")
                Spacer(Modifier.height(8.dp))
                Field(jd, { jd = it }, "Job description (paste, optional)",
                    singleLine = false, minLines = 4)
                Spacer(Modifier.height(8.dp))
                FixWithAiButton("job description text", jd, d, toast,
                    contextTitle = draft.jobTitle, key = "cover-jd") { jd = it }
                SectionLabel("Use CV")
                if (d.cvs.isEmpty()) {
                    Text("No saved CV yet — letter will use placeholders. Create one in CV Maker first for best results.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                } else {
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("No CV", draft.cvId.isBlank()) { draft = draft.copy(cvId = "") }
                        d.cvs.forEach { cv ->
                            Chip(cv.title, draft.cvId == cv.id) { draft = draft.copy(cvId = cv.id) }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                GenerateButton(d, busy, "✦ Generate cover letter", goWorkspace) {
                    if (draft.jobTitle.isBlank()) { toast("Add the job title first"); return@GenerateButton }
                    busy = true
                    run(coverLetterPrompt(draft.jobTitle, draft.company, jd,
                        draft.tone, draft.template, selectedCv),
                        { text -> draft = draft.copy(body = text.trim()) }) { busy = false }
                }
                SectionLabel("Letter")
                Field(draft.title, { draft = draft.copy(title = it) }, "Letter name (for your list)")
                Spacer(Modifier.height(8.dp))
                Field(draft.body, { draft = draft.copy(body = it) },
                    "Your cover letter", singleLine = false, minLines = 10)
                Spacer(Modifier.height(10.dp))
                FixWithAiButton("cover letter", draft.body, d, toast,
                    contextTitle = draft.jobTitle, key = "cover-body") { fixed ->
                    draft = draft.copy(body = fixed)
                }
                Spacer(Modifier.height(12.dp))
                PillButton("Save letter", Modifier.fillMaxWidth()) { saveDraft() }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Export PDF", Modifier.weight(1f)) {
                        if (draft.body.isBlank()) { toast("Letter is empty"); return@PillButton }
                        try {
                            val name = listOf(draft.jobTitle, draft.company)
                                .filter { it.isNotBlank() }.joinToString("_")
                                .replace(Regex("[^A-Za-z0-9_ ]"), "").replace(" ", "_")
                                .ifBlank { "Cover_Letter" } + ".pdf"
                            shareFile(context, writePdf(context, name, "Cover Letter", draft.body),
                                "application/pdf", "Share cover letter PDF")
                        } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                    }
                    PillButton("Copy", Modifier.weight(1f), dark = false) {
                        clipboard.setText(AnnotatedString(draft.body)); toast("Copied")
                    }
                    PillButton("Share text", Modifier.weight(1f), dark = false) {
                        shareText(context, draft.body, "Share cover letter")
                    }
                }
                SectionLabel("Saved letters (${d.coverLetters.size})")
                if (d.coverLetters.isEmpty()) Text("Nothing saved yet.",
                    color = Muted, fontSize = 13.sp)
            }
            items(d.coverLetters, key = { it.id }, contentType = { "coverLetter" }) { letter ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Text(letter.title, fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("${letter.template} · ${letter.tone} · ${fmtDateTime(letter.updatedAt)}",
                        color = Muted, fontSize = 12.sp)
                    Text(letter.body.take(160), color = Muted, fontSize = 12.sp,
                        lineHeight = 17.sp, maxLines = 3)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Edit", Modifier.weight(1f)) { draft = letter }
                        PillButton("Duplicate", Modifier.weight(1f), dark = false) {
                            val copy = letter.copy(id = newId(), title = letter.title + " copy",
                                createdAt = System.currentTimeMillis(),
                                updatedAt = System.currentTimeMillis())
                            update { it.copy(coverLetters = listOf(copy) + it.coverLetters) }
                            toast("Duplicated")
                        }
                        IconButton(onClick = {
                            update { it.copy(coverLetters = it.coverLetters.filter { x -> x.id != letter.id }) }
                            toast("Deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    // Fullscreen cover-letter template preview (demo toggle + AI fill).
    previewTemplate?.let { (name, desc) ->
        TemplatePreviewDialog(
            title = "$name cover letter",
            subtitle = desc,
            d = d, toast = toast,
            onClose = { previewTemplate = null },
            onUse = {
                draft = draft.copy(template = name)
                toast("$name template selected")
            },
            onUseDemo = {
                draft = draft.copy(id = newId(), template = name,
                    title = "Demo letter — $name",
                    jobTitle = "Digital Marketer", company = "Bright Agency",
                    body = coverDemoLetter(name),
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis())
                toast("Demo letter loaded — replace every detail with your own")
            },
            aiLabel = "✦ AI fill whole letter in this template",
            aiInputLabel = "Job + your experience (or paste the job description)",
            aiInputRequired = draft.jobTitle.isBlank(),
            aiPrompt = { details ->
                coverLetterPrompt(
                    draft.jobTitle.ifBlank { "the role described below" },
                    draft.company,
                    listOf(jd, details).filter { it.isNotBlank() }
                        .joinToString("\n"),
                    draft.tone, name, selectedCv)
            },
            onAiResult = { text ->
                draft = draft.copy(template = name, body = text.trim())
                toast("Letter ready — review and edit below")
                true
            },
            goWorkspace = goWorkspace
        ) { demo ->
            TemplatePreviewPaper(
                if (demo) coverDemoLetter(name) else coverBlankLetter(name))
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo letter for a Digital Marketer role — " +
                    "AI fill uses your job, tone and saved CV."
                else "Blank $name skeleton — brackets show what to fill.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
