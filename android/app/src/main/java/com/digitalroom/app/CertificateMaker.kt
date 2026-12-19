package com.digitalroom.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// Certificate Maker (v0.9.3): 15 premium original templates (degree,
// appreciation, achievement, completion, participation, employee of
// the month, training, sports, school, corporate, excellence,
// workshop, internship, volunteer, merit) + blank scratch design.
// Recipient/course/organisation/date, logo import, drawn rosette seal
// options + uploaded seal, two signatories (name/title + drawn or
// typed signature), demo preview, editable colours/fonts (PdfFonts
// catalog, downloaded on demand), border styles, fullscreen preview,
// A4-landscape PDF + PNG export, Generate with AI (existing image
// provider pattern), save/share + Assets auto-save. Seals are generic
// decorative rosettes only — no official emblems.
// =====================================================================

data class CertificateTemplate(
    val id: String, val name: String, val category: String,
    val bg: Int, val fg: Int, val accent: Int,
    val borderStyle: String, val sealStyle: String,
    val heading: String, val subheading: String,
    val presented: String, val body: String,
    val headingFontId: String, val recipientFontId: String,
    val bodyFontId: String, val layout: Int
)

val CERT_BORDER_STYLES: List<String> = listOf(
    "Classic Double", "Gold Frame", "Corner Ornaments", "Side Band",
    "Top Band", "Minimal Line", "Dashed Frame", "None")

val CERT_SEAL_STYLES: List<String> = listOf(
    "Gold Rosette", "Navy Rosette", "Crimson Rosette", "Emerald Rosette",
    "Black Rosette", "Ribbon Rosette", "Minimal Ring", "Uploaded image", "None")

/** Extra certificate-friendly swatches on top of the design swatches. */
val CERT_COLOR_SWATCHES: List<Pair<String, String>> = listOf(
    "Ivory" to "#FFFBEB", "White" to "#FFFFFF", "Cream" to "#F5EFE6",
    "Parchment" to "#FEF3C7", "Navy" to "#172554", "Royal Blue" to "#1D4ED8",
    "Burgundy" to "#7F1D1D", "Crimson" to "#991B1B", "Gold" to "#B45309",
    "Champagne" to "#D4AF37", "Emerald" to "#065F46", "Teal" to "#0F766E",
    "Forest" to "#14532D", "Purple" to "#5B21B6", "Charcoal" to "#111827",
    "Black" to "#111111", "Slate" to "#475569", "Rose" to "#E11D48",
    "Orange" to "#EA580C", "Sky" to "#0284C7", "Lime" to "#E2FF41")

private fun certTpl(id: String, name: String, category: String,
                    bg: Long, fg: Long, accent: Long,
                    border: String, seal: String,
                    heading: String, sub: String, presented: String,
                    body: String, hFont: String, rFont: String,
                    bFont: String, layout: Int) = CertificateTemplate(
    id, name, category, bg.toInt(), fg.toInt(), accent.toInt(), border, seal,
    heading, sub, presented, body, hFont, rFont, bFont, layout)

val CERTIFICATE_TEMPLATES: List<CertificateTemplate> = listOf(
    certTpl("cert-degree", "University Degree", "University Degree",
        0xFFFFFBEB, 0xFF172554, 0xFFB45309, "Classic Double", "Gold Rosette",
        "CERTIFICATE", "of Graduation", "This is to certify that",
        "has successfully completed all requirements and is hereby awarded the degree, with all the rights and honours pertaining thereto.",
        "playfair-display", "great-vibes", "eb-garamond", 0),
    certTpl("cert-appreciation", "Appreciation", "Appreciation",
        0xFFFFFFFF, 0xFF134E4A, 0xFF0F766E, "Corner Ornaments", "Emerald Rosette",
        "CERTIFICATE", "of Appreciation", "Proudly presented to",
        "in sincere appreciation of outstanding dedication, generous support and the positive difference made to our team and community.",
        "eb-garamond", "dancing-script", "lora", 0),
    certTpl("cert-achievement", "Achievement", "Achievement",
        0xFF111827, 0xFFFAFAF9, 0xFFD4AF37, "Gold Frame", "Ribbon Rosette",
        "CERTIFICATE", "of Achievement", "This certificate is awarded to",
        "in recognition of exceptional achievement, consistent excellence and remarkable results throughout the year.",
        "playfair-display", "great-vibes", "montserrat", 4),
    certTpl("cert-completion", "Course Completion", "Completion",
        0xFFEFF6FF, 0xFF1E3A8A, 0xFF2563EB, "Top Band", "Navy Rosette",
        "CERTIFICATE", "of Completion", "This is to certify that",
        "has successfully completed the course and satisfied all assessment requirements with commendable performance.",
        "montserrat", "dancing-script", "open-sans", 2),
    certTpl("cert-participation", "Participation", "Participation",
        0xFFFDF2F8, 0xFF831843, 0xFFDB2777, "Dashed Frame", "Minimal Ring",
        "CERTIFICATE", "of Participation", "Proudly presented to",
        "for active and enthusiastic participation. Thank you for your time, energy and valuable contribution.",
        "poppins", "satisfy", "nunito", 0),
    certTpl("cert-employee-month", "Employee of the Month", "Employee of the Month",
        0xFF111111, 0xFFFFFFFF, 0xFFE2FF41, "Side Band", "Black Rosette",
        "EMPLOYEE OF THE MONTH", "Star Performer Award", "Proudly awarded to",
        "in recognition of outstanding performance, teamwork and going above and beyond for our customers this month.",
        "anton", "montserrat", "plus-jakarta-sans", 1),
    certTpl("cert-training", "Training", "Training",
        0xFFF0FDF4, 0xFF14532D, 0xFF16A34A, "Classic Double", "Emerald Rosette",
        "CERTIFICATE", "of Training", "This is to certify that",
        "has completed the professional training programme and demonstrated the required knowledge and practical skills.",
        "raleway", "dancing-script", "lato", 0),
    certTpl("cert-sports", "Sports Champion", "Sports",
        0xFF7F1D1D, 0xFFFFFBEB, 0xFFF59E0B, "Side Band", "Ribbon Rosette",
        "CHAMPION", "Sports Achievement Award", "Awarded to",
        "for outstanding sporting achievement, discipline, teamwork and a champion's spirit on and off the field.",
        "bebas-neue", "oswald", "barlow", 3),
    certTpl("cert-school", "School Award", "School",
        0xFFFEF9C3, 0xFF713F12, 0xFFEA580C, "Corner Ornaments", "Gold Rosette",
        "CERTIFICATE", "of Excellence in School", "Proudly presented to",
        "for excellent academic performance, good conduct and active participation in school activities this year.",
        "quicksand", "caveat", "nunito", 0),
    certTpl("cert-corporate", "Corporate Award", "Corporate",
        0xFFFFFFFF, 0xFF111827, 0xFF334155, "Minimal Line", "Minimal Ring",
        "CERTIFICATE", "of Corporate Recognition", "Presented to",
        "in recognition of valuable contribution, professional excellence and commitment to the success of the organisation.",
        "inter", "playfair-display", "inter", 3),
    certTpl("cert-excellence", "Excellence", "Excellence",
        0xFF1C1917, 0xFFFFFBEB, 0xFFD4AF37, "Gold Frame", "Gold Rosette",
        "AWARD OF EXCELLENCE", "Highest Honour", "This honour is bestowed upon",
        "whose pursuit of excellence, integrity and leadership sets the standard for everyone around them.",
        "playfair-display", "great-vibes", "eb-garamond", 4),
    certTpl("cert-workshop", "Workshop", "Workshop",
        0xFFFFF7ED, 0xFF431407, 0xFFEA580C, "Top Band", "Crimson Rosette",
        "CERTIFICATE", "of Workshop Completion", "This is to certify that",
        "attended and successfully completed the hands-on workshop, including all practical sessions and assignments.",
        "work-sans", "satisfy", "dm-sans", 2),
    certTpl("cert-internship", "Internship", "Internship",
        0xFFEEF2FF, 0xFF312E81, 0xFF4F46E5, "Classic Double", "Navy Rosette",
        "CERTIFICATE", "of Internship", "This is to certify that",
        "successfully completed the internship programme, showing professionalism, initiative and strong learning ability.",
        "manrope", "dancing-script", "source-sans-3", 0),
    certTpl("cert-volunteer", "Volunteer", "Volunteer",
        0xFFECFDF5, 0xFF064E3B, 0xFF059669, "Corner Ornaments", "Emerald Rosette",
        "CERTIFICATE", "of Volunteer Service", "With heartfelt thanks to",
        "for selfless volunteer service and the generous gift of time and kindness to our community.",
        "lora", "great-vibes", "mulish", 0),
    certTpl("cert-merit", "Merit", "Merit",
        0xFFFFFBEB, 0xFF450A0A, 0xFF991B1B, "Classic Double", "Crimson Rosette",
        "CERTIFICATE", "of Merit", "Awarded with merit to",
        "in recognition of meritorious achievement and distinguished performance, placing among the very best.",
        "libre-baskerville", "great-vibes", "merriweather", 0)
)

/** Blank scratch design — every word/colour/font/border is the user's. */
val CERTIFICATE_SCRATCH: CertificateTemplate = certTpl(
    "cert-scratch", "Blank (from scratch)", "Scratch",
    0xFFFFFFFF, 0xFF111111, 0xFFB45309, "Classic Double", "Gold Rosette",
    "CERTIFICATE", "", "Proudly presented to", "",
    "playfair-display", "great-vibes", "lora", 0)

fun certificateTemplateById(id: String): CertificateTemplate? =
    (CERTIFICATE_TEMPLATES + CERTIFICATE_SCRATCH).firstOrNull { it.id == id }

/** Editable text fields, in editor order. */
val CERTIFICATE_FIELDS: List<DesignField> = listOf(
    DesignField("org", "Organisation / institution"),
    DesignField("heading", "Heading (e.g. CERTIFICATE)"),
    DesignField("subheading", "Subheading (e.g. of Achievement)"),
    DesignField("presented", "Presented line"),
    DesignField("recipient", "Recipient name"),
    DesignField("body", "Body text", multiline = true),
    DesignField("course", "Course / award / achievement"),
    DesignField("date", "Date"),
    DesignField("certNo", "Certificate no. (optional)"),
    DesignField("footer", "Footer line (optional)"),
    DesignField("sign1Name", "Signatory 1 — name"),
    DesignField("sign1Title", "Signatory 1 — title"),
    DesignField("sign1Typed", "Signatory 1 — typed signature (if not drawn)"),
    DesignField("sign2Name", "Signatory 2 — name"),
    DesignField("sign2Title", "Signatory 2 — title"),
    DesignField("sign2Typed", "Signatory 2 — typed signature (if not drawn)"))

/** Style values (colours/fonts/border/seal) a template brings. Pure. */
fun certificateStyleValues(tpl: CertificateTemplate): Map<String, String> = mapOf(
    "bgColor" to designColorHex(tpl.bg),
    "textColor" to designColorHex(tpl.fg),
    "accentColor" to designColorHex(tpl.accent),
    "borderColor" to designColorHex(tpl.accent),
    "borderStyle" to tpl.borderStyle,
    "sealStyle" to tpl.sealStyle,
    "headingFont" to tpl.headingFontId,
    "recipientFont" to tpl.recipientFontId,
    "bodyFont" to tpl.bodyFontId,
    "textScale" to "1.0")

/** Realistic demo data per template category. Pure — unit tested. */
fun certificateDemoValues(tpl: CertificateTemplate): Map<String, String> {
    val parts = when (tpl.category) {
        "University Degree" -> listOf("Himalaya University", "Aisha Khan",
            "Bachelor of Business Administration", "Dr. S. Sharma", "Vice Chancellor",
            "Prof. R. Thapa", "Dean of Studies")
        "Employee of the Month" -> listOf("DigiRoom Studio", "Bishal Aryal",
            "Employee of the Month — December 2026", "M. Gurung", "Managing Director",
            "S. Karki", "Team Lead")
        "Sports" -> listOf("City Sports Club", "Rohan Shrestha",
            "Inter-School Football Championship — Best Player", "Coach D. Tamang",
            "Head Coach", "P. Lama", "Club President")
        "School" -> listOf("Sunrise Secondary School", "Priya Sharma",
            "First Position — Grade 10, Academic Year 2083", "K. Adhikari",
            "Principal", "N. Pokharel", "Class Teacher")
        "Internship" -> listOf("TechHimal Pvt. Ltd.", "Anisha Gurung",
            "Digital Marketing Internship (3 months)", "R. Shrestha", "HR Manager",
            "B. Aryal", "Marketing Lead")
        "Volunteer" -> listOf("Community Care Nepal", "Sita Devi",
            "100 Hours of Community Service", "A. Rai", "Programme Director",
            "J. Magar", "Volunteer Coordinator")
        "Corporate" -> listOf("Everest Holdings", "David Miller",
            "Outstanding Contribution Award 2026", "S. Chen", "Chief Executive",
            "M. Patel", "Head of People")
        else -> listOf("Himalaya Institute of Learning", "Aisha Khan",
            "Advanced Digital Marketing Programme", "Dr. S. Sharma", "Director",
            "Prof. R. Thapa", "Programme Head")
    }
    val org = parts[0]; val recipient = parts[1]; val course = parts[2]
    val s1 = parts[3]; val s1t = parts[4]; val s2 = parts[5]; val s2t = parts[6]
    return certificateStyleValues(tpl) + mapOf(
        "org" to org, "heading" to tpl.heading, "subheading" to tpl.subheading,
        "presented" to tpl.presented, "recipient" to recipient,
        "body" to tpl.body, "course" to course,
        "date" to "20 December 2026", "certNo" to "CERT-2026-001",
        "footer" to "", "sign1Name" to s1, "sign1Title" to s1t,
        "sign1Typed" to s1, "sign2Name" to s2, "sign2Title" to s2t,
        "sign2Typed" to s2)
}

/** Blank template: template wording/style, empty personal details. Pure. */
fun certificateBlankValues(tpl: CertificateTemplate): Map<String, String> =
    certificateStyleValues(tpl) + mapOf(
        "org" to "", "heading" to tpl.heading, "subheading" to tpl.subheading,
        "presented" to tpl.presented, "recipient" to "", "body" to tpl.body,
        "course" to "", "date" to "", "certNo" to "", "footer" to "",
        "sign1Name" to "", "sign1Title" to "", "sign1Typed" to "",
        "sign2Name" to "", "sign2Title" to "", "sign2Typed" to "")

/** Fully blank scratch values (only the word CERTIFICATE pre-filled). Pure. */
fun certificateScratchValues(): Map<String, String> =
    certificateBlankValues(CERTIFICATE_SCRATCH) +
        mapOf("body" to "", "presented" to "")

/** Generate-with-AI prompt (existing image-provider pattern). Pure. */
fun certificateAiPrompt(values: Map<String, String>,
                        tpl: CertificateTemplate): String =
    "Premium printable certificate design, ${tpl.name} (${tpl.category}) style, " +
        "A4 landscape. Organisation \"${values["org"]}\", heading " +
        "\"${values["heading"]} ${values["subheading"]}\", presented to " +
        "\"${values["recipient"]}\" for \"${values["course"]}\". " +
        "Body: \"${values["body"]}\" Date ${values["date"]}. " +
        "Colours: background ${values["bgColor"]}, accent ${values["accentColor"]}; " +
        "border style ${values["borderStyle"]}; decorative generic rosette seal " +
        "(no official emblem, logo or government seal), two signature lines for " +
        "\"${values["sign1Name"]}, ${values["sign1Title"]}\" and " +
        "\"${values["sign2Name"]}, ${values["sign2Title"]}\". Elegant readable " +
        "typography, generous white space, no watermark."

/** Rosette colour for a seal style. Pure. */
fun certificateSealColor(style: String, accent: Int): Int = when (style) {
    "Navy Rosette" -> 0xFF1E3A8A.toInt()
    "Crimson Rosette" -> 0xFF991B1B.toInt()
    "Emerald Rosette" -> 0xFF065F46.toInt()
    "Black Rosette" -> 0xFF111111.toInt()
    "Minimal Ring" -> accent
    else -> 0xFFB45309.toInt() // Gold / Ribbon / uploaded fallback
}

/** Safe export file stem from the recipient name. Pure. */
fun certificateFileStem(values: Map<String, String>): String {
    val base = values["recipient"].orEmpty().trim()
        .replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').lowercase()
    return if (base.isBlank()) "certificate" else "certificate-$base"
}

// ---------- Rendering (android Canvas — preview, PNG and PDF share it) ----------

/** A4 landscape at ~150 dpi. */
const val CERT_WIDTH = 1754
const val CERT_HEIGHT = 1240

private val certTypefaceCache =
    java.util.concurrent.ConcurrentHashMap<String, Typeface>()

/** Downloaded PdfFonts typeface when cached, else a category fallback. */
private fun certTypeface(context: Context?, fontId: String?, bold: Boolean): Typeface {
    val entry = fontId?.let { pdfFontById(it) }
    if (context != null && entry != null) {
        val key = "${entry.id}-$bold"
        certTypefaceCache[key]?.let { return it }
        val file = listOf(pdfFontFile(context, entry, bold, false),
            pdfFontFile(context, entry, false, false))
            .firstOrNull { it.isFile && it.length() > 10_000 }
        if (file != null) {
            val tf = runCatching { Typeface.createFromFile(file) }.getOrNull()
            if (tf != null) {
                val styled = if (bold) Typeface.create(tf, Typeface.BOLD) else tf
                certTypefaceCache[key] = styled
                return styled
            }
        }
    }
    val base = when (entry?.category) {
        "Serif" -> Typeface.SERIF
        "Handwriting" -> Typeface.create("cursive", Typeface.NORMAL)
        "Mono" -> Typeface.MONOSPACE
        else -> Typeface.SANS_SERIF
    }
    return Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
}

private fun certWrap(text: String, paint: Paint, maxWidth: Float): List<String> {
    val out = mutableListOf<String>()
    for (para in text.split("\n")) {
        if (para.isBlank()) { out += ""; continue }
        var line = ""
        for (word in para.split(" ")) {
            val trial = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(trial) <= maxWidth || line.isEmpty()) line = trial
            else { out += line; line = word }
        }
        if (line.isNotEmpty()) out += line
    }
    return out
}

private fun certFit(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var t = text
    while (t.isNotEmpty() && paint.measureText("$t…") > maxWidth) t = t.dropLast(1)
    return "$t…"
}

/** Drawn signature strokes (normalised 0..1 points) -> transparent bitmap. */
fun certificateSignatureBitmap(
    strokes: List<List<Pair<Float, Float>>>): Bitmap? {
    if (strokes.all { it.size < 2 }) return null
    val bmp = Bitmap.createBitmap(720, 240, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1F2937.toInt(); style = Paint.Style.STROKE
        strokeWidth = 7f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    for (stroke in strokes) {
        if (stroke.size < 2) continue
        val path = Path()
        path.moveTo(stroke[0].first * 720f, stroke[0].second * 240f)
        for (p in stroke.drop(1)) path.lineTo(p.first * 720f, p.second * 240f)
        canvas.drawPath(path, paint)
    }
    return bmp
}

private fun drawCertBorder(canvas: Canvas, style: String, w: Float, h: Float,
                           border: Int, accent: Int, u: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun strokeRect(inset: Float, width: Float, color: Int, dash: Boolean = false) {
        p.style = Paint.Style.STROKE; p.strokeWidth = width; p.color = color
        p.pathEffect = if (dash) android.graphics.DashPathEffect(
            floatArrayOf(18f * u, 12f * u), 0f) else null
        canvas.drawRect(inset, inset, w - inset, h - inset, p)
        p.pathEffect = null
    }
    when (style) {
        "Classic Double" -> {
            strokeRect(42f * u, 5f * u, border); strokeRect(62f * u, 1.6f * u, border)
        }
        "Gold Frame" -> {
            strokeRect(30f * u, 16f * u, border); strokeRect(58f * u, 2f * u, border)
        }
        "Corner Ornaments" -> {
            strokeRect(46f * u, 2f * u, border)
            p.style = Paint.Style.FILL; p.color = accent
            val len = 150f * u; val t = 12f * u; val i = 46f * u
            // L-shaped corners + diamond studs
            canvas.drawRect(i, i, i + len, i + t, p); canvas.drawRect(i, i, i + t, i + len, p)
            canvas.drawRect(w - i - len, i, w - i, i + t, p)
            canvas.drawRect(w - i - t, i, w - i, i + len, p)
            canvas.drawRect(i, h - i - t, i + len, h - i, p)
            canvas.drawRect(i, h - i - len, i + t, h - i, p)
            canvas.drawRect(w - i - len, h - i - t, w - i, h - i, p)
            canvas.drawRect(w - i - t, h - i - len, w - i, h - i, p)
            for ((cx, cy) in listOf(w / 2 to i, w / 2 to h - i, i to h / 2, w - i to h / 2)) {
                val d = 16f * u
                val path = Path().apply {
                    moveTo(cx, cy - d); lineTo(cx + d, cy); lineTo(cx, cy + d)
                    lineTo(cx - d, cy); close() }
                canvas.drawPath(path, p)
            }
        }
        "Side Band" -> {
            p.style = Paint.Style.FILL; p.color = accent
            canvas.drawRect(0f, 0f, 110f * u, h, p)
            p.color = border; canvas.drawRect(110f * u, 0f, 122f * u, h, p)
            strokeRect(150f * u, 1.6f * u, border)
        }
        "Top Band" -> {
            p.style = Paint.Style.FILL; p.color = accent
            canvas.drawRect(0f, 0f, w, 64f * u, p)
            p.color = border; canvas.drawRect(0f, 64f * u, w, 76f * u, p)
            strokeRect(42f * u, 1.6f * u, border)
        }
        "Minimal Line" -> strokeRect(56f * u, 1.6f * u, border)
        "Dashed Frame" -> {
            strokeRect(44f * u, 4f * u, border, dash = true)
            strokeRect(66f * u, 1.6f * u, border)
        }
        else -> Unit // None
    }
}

/** Generic decorative rosette seal (never an official emblem). */
private fun drawCertSeal(canvas: Canvas, style: String, cx: Float, cy: Float,
                         r: Float, accent: Int, uploaded: Bitmap?, u: Float) {
    if (style == "None") return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (style == "Uploaded image" && uploaded != null) {
        canvas.save()
        val clip = Path().apply {
            addCircle(cx, cy, r, Path.Direction.CW) }
        canvas.clipPath(clip)
        val side = min(uploaded.width, uploaded.height).toFloat()
        val src = android.graphics.Rect(
            ((uploaded.width - side) / 2).toInt(),
            ((uploaded.height - side) / 2).toInt(),
            ((uploaded.width + side) / 2).toInt(),
            ((uploaded.height + side) / 2).toInt())
        canvas.drawBitmap(uploaded, src, RectF(cx - r, cy - r, cx + r, cy + r), paint)
        canvas.restore()
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f * u
        paint.color = accent; canvas.drawCircle(cx, cy, r, paint)
        return
    }
    val color = certificateSealColor(style, accent)
    if (style == "Ribbon Rosette") {
        paint.style = Paint.Style.FILL; paint.color = 0xFF991B1B.toInt()
        for (dir in listOf(-1f, 1f)) {
            val path = Path().apply {
                moveTo(cx + dir * r * 0.25f, cy + r * 0.55f)
                lineTo(cx + dir * r * 0.95f, cy + r * 1.75f)
                lineTo(cx + dir * r * 0.45f, cy + r * 1.55f)
                lineTo(cx + dir * r * 0.05f, cy + r * 1.85f)
                close() }
            canvas.drawPath(path, paint)
        }
    }
    if (style == "Minimal Ring") {
        paint.style = Paint.Style.STROKE; paint.color = color
        paint.strokeWidth = 4f * u; canvas.drawCircle(cx, cy, r, paint)
        paint.strokeWidth = 1.6f * u; canvas.drawCircle(cx, cy, r * 0.82f, paint)
    } else {
        // Scalloped rosette: ring of petals + filled centre.
        paint.style = Paint.Style.FILL; paint.color = color
        val petals = 24
        for (i in 0 until petals) {
            val a = (i * 2 * Math.PI / petals)
            canvas.drawCircle(cx + (cos(a) * r * 0.86).toFloat(),
                cy + (sin(a) * r * 0.86).toFloat(), r * 0.20f, paint)
        }
        canvas.drawCircle(cx, cy, r * 0.88f, paint)
        paint.color = 0xFFFFFFFF.toInt(); paint.alpha = 46
        canvas.drawCircle(cx, cy, r * 0.70f, paint)
        paint.alpha = 255
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2.4f * u
        paint.color = designOnColor(color)
        canvas.drawCircle(cx, cy, r * 0.66f, paint)
    }
    // Star in the middle.
    paint.style = Paint.Style.FILL
    paint.color = if (style == "Minimal Ring") color
        else designOnColor(color)
    val star = Path()
    for (i in 0 until 10) {
        val a = -Math.PI / 2 + i * Math.PI / 5
        val rad = if (i % 2 == 0) r * 0.42f else r * 0.18f
        val x = cx + (cos(a) * rad).toFloat(); val y = cy + (sin(a) * rad).toFloat()
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close(); canvas.drawPath(star, paint)
}

/**
 * Render the certificate at [scale] of full size (1f = export).
 * Same code path for thumbnails, preview, PNG and PDF.
 */
fun renderCertificateBitmap(context: Context?, tpl: CertificateTemplate,
                            values: Map<String, String>,
                            logo: Bitmap? = null, sealImage: Bitmap? = null,
                            sig1: Bitmap? = null, sig2: Bitmap? = null,
                            scale: Float = 1f): Bitmap {
    val w = (CERT_WIDTH * scale).toInt().coerceAtLeast(88)
    val h = (CERT_HEIGHT * scale).toInt().coerceAtLeast(62)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val u = w / CERT_WIDTH.toFloat()
    val bg = parseDesignColor(values["bgColor"], tpl.bg)
    val fg = parseDesignColor(values["textColor"], tpl.fg)
    val accent = parseDesignColor(values["accentColor"], tpl.accent)
    val border = parseDesignColor(values["borderColor"], tpl.accent)
    val borderStyle = values["borderStyle"] ?: tpl.borderStyle
    val sealStyle = values["sealStyle"] ?: tpl.sealStyle
    val ts = (values["textScale"]?.toFloatOrNull() ?: 1f).coerceIn(0.8f, 1.3f)
    val leftAligned = tpl.layout == 3
    val sideBand = borderStyle == "Side Band"
    val contentLeft = if (sideBand) 210f * u else 170f * u
    val contentRight = w - 170f * u
    val cx = (contentLeft + contentRight) / 2
    val textW = contentRight - contentLeft
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    canvas.drawColor(bg)
    // Faint watermark monogram from the organisation initials.
    val org = values["org"].orEmpty()
    if (tpl.layout != 4 && org.isNotBlank()) {
        paint.color = accent; paint.alpha = 22
        paint.typeface = certTypeface(context, values["headingFont"], true)
        paint.textSize = 560f * u
        val mono = org.split(" ").filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercase() }
        canvas.drawText(mono, cx - paint.measureText(mono) / 2,
            h / 2 + 190f * u, paint)
        paint.alpha = 255
    }
    drawCertBorder(canvas, borderStyle, w.toFloat(), h.toFloat(), border, accent, u)

    fun drawLine(text: String, y: Float, size: Float, color: Int,
                 fontId: String?, bold: Boolean, spacing: Float = 0f): Float {
        if (text.isBlank()) return y
        paint.color = color; paint.textSize = size * u * ts
        paint.typeface = certTypeface(context, fontId, bold)
        paint.letterSpacing = spacing
        val shown = certFit(text, paint, textW)
        val x = if (leftAligned) contentLeft else cx - paint.measureText(shown) / 2
        canvas.drawText(shown, x, y, paint)
        paint.letterSpacing = 0f
        return y + size * 1.25f * u * ts
    }
    fun drawWrapped(text: String, y: Float, size: Float, color: Int,
                    fontId: String?, bold: Boolean, maxLines: Int = 4): Float {
        if (text.isBlank()) return y
        paint.color = color; paint.textSize = size * u * ts
        paint.typeface = certTypeface(context, fontId, bold)
        var yy = y
        for (line in certWrap(text, paint, textW * 0.92f).take(maxLines)) {
            val x = if (leftAligned) contentLeft else cx - paint.measureText(line) / 2
            canvas.drawText(line, x, yy, paint)
            yy += size * 1.42f * u * ts
        }
        return yy
    }

    var y = if (borderStyle == "Top Band") 190f * u else 150f * u
    // Logo (imported) centred above the organisation, or top-left if aligned.
    if (logo != null) {
        val size = 130f * u
        val lx = if (leftAligned) contentLeft else cx - size / 2
        val rect = RectF(lx, y - 60f * u, lx + size, y - 60f * u + size)
        canvas.save()
        val clip = Path().apply {
            addRoundRect(rect, 26f * u, 26f * u, Path.Direction.CW) }
        canvas.clipPath(clip)
        val side = min(logo.width, logo.height).toFloat()
        val src = android.graphics.Rect(
            ((logo.width - side) / 2).toInt(), ((logo.height - side) / 2).toInt(),
            ((logo.width + side) / 2).toInt(), ((logo.height + side) / 2).toInt())
        canvas.drawBitmap(logo, src, rect, paint)
        canvas.restore()
        y += 92f * u
    }
    y = drawLine(org.uppercase(), y, 40f, designAccentText(accent, bg),
        values["bodyFont"], true, spacing = 0.14f)
    if (org.isNotBlank()) y += 18f * u
    y = drawLine(values["heading"].orEmpty(), y + 58f * u,
        if (tpl.layout == 4) 74f else 88f, fg, values["headingFont"], true,
        spacing = if (tpl.layout == 4) 0.10f else 0.04f)
    y = drawLine(values["subheading"].orEmpty(), y + 6f * u, 46f,
        designAccentText(accent, bg), values["headingFont"], false)
    // Ornament divider
    run {
        val oy = y + 26f * u
        paint.color = accent; paint.style = Paint.Style.FILL
        val x0 = if (leftAligned) contentLeft else cx - 190f * u
        canvas.drawRect(x0, oy, x0 + 160f * u, oy + 3.4f * u, paint)
        val d = 11f * u; val dx = x0 + 190f * u
        canvas.drawPath(Path().apply {
            moveTo(dx, oy - d); lineTo(dx + d, oy + 2f * u)
            lineTo(dx, oy + d + 4f * u); lineTo(dx - d, oy + 2f * u); close() }, paint)
        canvas.drawRect(dx + 30f * u, oy, dx + 190f * u, oy + 3.4f * u, paint)
        y = oy + 52f * u
    }
    y = drawLine(values["presented"].orEmpty(), y + 22f * u, 36f,
        designAccentText(fg, bg), values["bodyFont"], false)
    y = drawLine(values["recipient"].orEmpty().ifBlank { "Recipient Name" },
        y + 72f * u, 96f, fg, values["recipientFont"], false)
    // Recipient underline flourish
    run {
        paint.color = accent
        val x0 = if (leftAligned) contentLeft else cx - 330f * u
        canvas.drawRoundRect(RectF(x0, y - 34f * u, x0 + 660f * u, y - 29f * u),
            3f * u, 3f * u, paint)
        y += 26f * u
    }
    y = drawWrapped(values["body"].orEmpty(), y + 34f * u, 37f, fg,
        values["bodyFont"], false)
    y = drawLine(values["course"].orEmpty(), y + 30f * u, 44f,
        designAccentText(accent, bg), values["bodyFont"], true)

    // Footer zone: date/cert no (left), seal (centre), signatures (sides).
    val baseY = h - 250f * u
    drawCertSeal(canvas, sealStyle, cx, baseY + 30f * u, 92f * u, accent,
        sealImage, u)
    fun signature(sig: Bitmap?, typed: String, name: String, title: String,
                  centerX: Float) {
        val lineW = 400f * u
        if (sig != null) {
            canvas.drawBitmap(sig, null, RectF(centerX - lineW / 2,
                baseY - 118f * u, centerX + lineW / 2, baseY - 6f * u), paint)
        } else if (typed.isNotBlank()) {
            paint.color = fg; paint.textSize = 52f * u
            paint.typeface = certTypeface(context, "dancing-script", false)
            val shown = certFit(typed, paint, lineW)
            canvas.drawText(shown, centerX - paint.measureText(shown) / 2,
                baseY - 22f * u, paint)
        }
        paint.color = designAccentText(fg, bg); paint.style = Paint.Style.FILL
        canvas.drawRect(centerX - lineW / 2, baseY, centerX + lineW / 2,
            baseY + 2.4f * u, paint)
        paint.color = fg; paint.textSize = 34f * u
        paint.typeface = certTypeface(context, values["bodyFont"], true)
        val n = certFit(name, paint, lineW + 60f * u)
        if (n.isNotBlank()) canvas.drawText(n,
            centerX - paint.measureText(n) / 2, baseY + 48f * u, paint)
        paint.textSize = 29f * u
        paint.typeface = certTypeface(context, values["bodyFont"], false)
        paint.color = designAccentText(fg, bg)
        val t = certFit(title, paint, lineW + 60f * u)
        if (t.isNotBlank()) canvas.drawText(t,
            centerX - paint.measureText(t) / 2, baseY + 88f * u, paint)
    }
    signature(sig1, values["sign1Typed"].orEmpty(), values["sign1Name"].orEmpty(),
        values["sign1Title"].orEmpty(), contentLeft + 230f * u)
    signature(sig2, values["sign2Typed"].orEmpty(), values["sign2Name"].orEmpty(),
        values["sign2Title"].orEmpty(), contentRight - 230f * u)

    val meta = listOf(values["date"].orEmpty(),
        values["certNo"].orEmpty().takeIf { it.isNotBlank() }
            ?.let { "No. $it" } ?: "").filter { it.isNotBlank() }
        .joinToString("   ·   ")
    if (meta.isNotBlank()) {
        paint.color = designAccentText(fg, bg); paint.textSize = 30f * u
        paint.typeface = certTypeface(context, values["bodyFont"], false)
        canvas.drawText(meta, cx - paint.measureText(meta) / 2, h - 92f * u, paint)
    }
    val footer = values["footer"].orEmpty()
    if (footer.isNotBlank()) {
        paint.color = designAccentText(fg, bg); paint.textSize = 26f * u
        paint.typeface = certTypeface(context, values["bodyFont"], false)
        val shown = certFit(footer, paint, textW)
        canvas.drawText(shown, cx - paint.measureText(shown) / 2, h - 56f * u, paint)
    }
    return bmp
}

/** One-page A4-landscape PDF (842x595 pt) wrapping the certificate. */
fun writeCertificateMakerPdf(context: Context, bitmap: Bitmap,
                             stem: String = "certificate"): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "$stem-${System.currentTimeMillis()}.pdf")
    val doc = PdfDocument()
    val page = doc.startPage(PdfDocument.PageInfo.Builder(842, 595, 1).create())
    page.canvas.drawBitmap(bitmap, null, RectF(0f, 0f, 842f, 595f), null)
    doc.finishPage(page)
    FileOutputStream(file).use { doc.writeTo(it) }
    doc.close()
    return file
}

// ---------- Screen ----------

@Composable
private fun CertColorPicker(label: String, hex: String, fallback: Int,
                            onPick: (String) -> Unit) {
    Text(label, fontSize = 13.sp, color = Ink, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(CERT_COLOR_SWATCHES, key = { label + it.second }) { (_, swatch) ->
            val selected = hex.equals(swatch, true)
            Box(Modifier.size(38.dp).clip(CircleShape)
                .background(Color(parseDesignColor(swatch, fallback)))
                .border(if (selected) 3.dp else 1.dp,
                    if (selected) Ink else Hairline, CircleShape)
                .clickable { onPick(swatch) })
        }
    }
    Spacer(Modifier.height(8.dp))
    Field(hex, { onPick(it) }, "$label hex (e.g. #172554)")
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun CertFontPicker(label: String, selectedId: String,
                           onSelect: (PdfFontEntry) -> Unit) {
    val context = LocalContext.current
    var category by remember(label, pdfFontById(selectedId)?.category) {
        mutableStateOf(pdfFontById(selectedId)?.category ?: "Serif") }
    Text(label, fontSize = 13.sp, color = Ink, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    ChipRow(PDF_FONT_CATEGORIES, category) { category = it }
    Spacer(Modifier.height(8.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(PDF_FONT_CATALOG.filter { it.category == category },
            key = { label + it.id }) { entry ->
            val downloaded = isPdfFontDownloaded(context, entry)
            Chip(entry.family + if (downloaded) " ✓" else " ↓",
                entry.id == selectedId) { onSelect(entry) }
        }
    }
    Text("↓ downloads the free font once (Google Fonts, OFL); ✓ is ready offline.",
        color = Muted, fontSize = 11.sp,
        modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
}

/** Draw-a-signature dialog; strokes are normalised 0..1 points. */
@Composable
private fun CertSignatureDialog(title: String,
                                initial: List<List<Pair<Float, Float>>>,
                                onClose: () -> Unit,
                                onUse: (List<List<Pair<Float, Float>>>) -> Unit) {
    var strokes by remember(title) {
        mutableStateOf(initial.map { s -> s.map { Offset(it.first, it.second) } }) }
    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth().padding(20.dp),
            shape = RoundedCornerShape(24.dp), color = Card) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                        color = Ink, modifier = Modifier.weight(1f))
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, "Close", tint = Ink) }
                }
                Text("Draw with your finger. It is placed above the signature line; " +
                    "leave empty to use the typed signature instead.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(12.dp))
                ComposeCanvas(Modifier.fillMaxWidth().height(220.dp)
                    .clip(RoundedCornerShape(18.dp)).background(Soft)
                    .border(1.dp, Hairline, RoundedCornerShape(18.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                strokes = strokes + listOf(listOf(Offset(
                                    offset.x / size.width, offset.y / size.height))) },
                            onDrag = { change, _ ->
                                change.consume()
                                val p = Offset(change.position.x / size.width,
                                    change.position.y / size.height)
                                strokes = strokes.dropLast(1) +
                                    listOf((strokes.lastOrNull() ?: emptyList()) + p)
                            })
                    }) {
                    // Signature baseline guide
                    drawLine(Color.Gray, Offset(size.width * 0.06f, size.height * 0.82f),
                        Offset(size.width * 0.94f, size.height * 0.82f), 2f)
                    for (stroke in strokes) {
                        for (i in 1 until stroke.size) {
                            drawLine(Color(0xFF1F2937),
                                Offset(stroke[i - 1].x * size.width,
                                    stroke[i - 1].y * size.height),
                                Offset(stroke[i].x * size.width,
                                    stroke[i].y * size.height),
                                strokeWidth = 5f, cap = StrokeCap.Round)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Clear", Modifier.weight(1f), dark = false) {
                        strokes = emptyList() }
                    PillButton("Use signature", Modifier.weight(1f)) {
                        onUse(strokes.map { s -> s.map { it.x to it.y } })
                        onClose() }
                }
            }
        }
    }
}

@Composable
fun CertificateMakerScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                           back: () -> Unit, goWorkspace: (() -> Unit)? = null,
                           toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var templateId by rememberRestoredValue("cert-template",
        CERTIFICATE_TEMPLATES.first().id)
    val tpl = certificateTemplateById(templateId) ?: CERTIFICATE_TEMPLATES.first()
    val values = remember { mutableStateMapOf<String, String>().apply {
        putAll(certificateDemoValues(CERTIFICATE_TEMPLATES.first())) } }
    var logoUri by rememberRestoredValue("cert-logo", "")
    var sealUri by rememberRestoredValue("cert-seal", "")
    var logo by remember { mutableStateOf<Bitmap?>(null) }
    var sealImage by remember { mutableStateOf<Bitmap?>(null) }
    var sig1Strokes by remember { mutableStateOf<List<List<Pair<Float, Float>>>>(emptyList()) }
    var sig2Strokes by remember { mutableStateOf<List<List<Pair<Float, Float>>>>(emptyList()) }
    var drawingSig by remember { mutableStateOf<Int?>(null) }
    var previewTpl by remember { mutableStateOf<CertificateTemplate?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fontBusy by remember { mutableStateOf<String?>(null) }
    var fontTick by remember { mutableIntStateOf(0) }

    val pickLogo = rememberImagePicker { uri -> logoUri = uri.toString() }
    val pickSeal = rememberImagePicker { uri -> sealUri = uri.toString()
        values["sealStyle"] = "Uploaded image" }
    LaunchedEffect(logoUri) {
        logo = if (logoUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeScaled(context, Uri.parse(logoUri), 512) } }
    LaunchedEffect(sealUri) {
        sealImage = if (sealUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeScaled(context, Uri.parse(sealUri), 512) } }

    val sig1 = remember(sig1Strokes) { certificateSignatureBitmap(sig1Strokes) }
    val sig2 = remember(sig2Strokes) { certificateSignatureBitmap(sig2Strokes) }
    val snapshot = values.toMap()
    val preview by produceState<Bitmap?>(null, tpl.id, snapshot, logo,
        sealImage, sig1, sig2, fontTick) {
        value = withContext(Dispatchers.Default) {
            renderCertificateBitmap(context, tpl, snapshot, logo, sealImage,
                sig1, sig2, 0.5f) } }
    fun fullBitmap(): Bitmap = renderCertificateBitmap(context, tpl,
        values.toMap(), logo, sealImage, sig1, sig2, 1f)

    fun useTemplate(t: CertificateTemplate, demo: Boolean) {
        templateId = t.id
        if (demo) { values.clear(); values.putAll(certificateDemoValues(t)) }
        else {
            // Adopt the template's look + wording, keep personal details.
            values.putAll(certificateStyleValues(t))
            values["heading"] = t.heading; values["subheading"] = t.subheading
            values["presented"] = t.presented
            if (values["body"].isNullOrBlank()) values["body"] = t.body
        }
    }
    fun startScratch() {
        templateId = CERTIFICATE_SCRATCH.id
        values.clear(); values.putAll(certificateScratchValues())
        logoUri = ""; sealUri = ""
        sig1Strokes = emptyList(); sig2Strokes = emptyList()
        toast("Blank certificate — design it your way")
    }
    fun selectFont(key: String, entry: PdfFontEntry) {
        values[key] = entry.id
        if (isPdfFontDownloaded(context, entry) || fontBusy != null) return
        fontBusy = entry.id
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { downloadPdfFont(context, entry) { } }.isSuccess }
            toast(if (ok) "${entry.family} downloaded — applied"
                  else "Couldn't download ${entry.family} — using a similar font")
            // Re-render with the real typeface.
            fontTick++
            fontBusy = null
        }
    }

    fun origin(suffix: String = ""): String =
        "certificate-${tpl.id}-${values.toMap().hashCode()}$suffix"
    suspend fun autoSave(bitmap: Bitmap, label: String = "Certificate",
                         kind: String = "design", suffix: String = "") {
        val uri = withContext(Dispatchers.IO) {
            writeAssetBitmap(context, bitmap, "certificate") }
        update { it.copy(assets = upsertAssets(it.assets, listOf(newAsset(
            label, uri, "Certificate Maker", kind, originId = origin(suffix),
            width = bitmap.width, height = bitmap.height)))) }
    }
    fun downloadPng() {
        scope.launch {
            val bmp = withContext(Dispatchers.Default) { fullBitmap() }
            val ok = withContext(Dispatchers.IO) {
                savePngToGallery(context, bmp,
                    "${certificateFileStem(values.toMap())}-" +
                        "${System.currentTimeMillis()}.png") }
            autoSave(bmp)
            toast(if (ok) "PNG saved to Pictures/DigitalRoom + Assets"
                  else "Gallery save failed — kept in Assets")
        }
    }
    fun downloadPdf() {
        scope.launch {
            val bmp = withContext(Dispatchers.Default) { fullBitmap() }
            val (ok, assetUri) = withContext(Dispatchers.IO) {
                val f = writeCertificateMakerPdf(context, bmp,
                    certificateFileStem(values.toMap()))
                saveFileToDownloads091(context, f, "application/pdf") to
                    copyFileToAssets(context, f, "certificate-pdf") }
            update { it.copy(assets = upsertAssets(it.assets, listOf(newAsset(
                "Certificate PDF", assetUri, "Certificate Maker", "pdf",
                originId = origin("-pdf"))))) }
            toast(if (ok) "A4 PDF saved to Downloads/DigitalRoom + Assets"
                  else "PDF kept in Assets (Downloads save failed)")
        }
    }
    fun sharePng() {
        scope.launch {
            val bmp = withContext(Dispatchers.Default) { fullBitmap() }
            val file = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                File(dir, "${certificateFileStem(values.toMap())}-" +
                    "${System.currentTimeMillis()}.png").also { f ->
                    FileOutputStream(f).use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out) } } }
            autoSave(bmp)
            shareFile(context, file, "image/png", "Certificate")
        }
    }
    fun sharePdf() {
        scope.launch {
            val bmp = withContext(Dispatchers.Default) { fullBitmap() }
            val file = withContext(Dispatchers.IO) {
                writeCertificateMakerPdf(context, bmp,
                    certificateFileStem(values.toMap())) }
            autoSave(bmp, "Certificate PDF", "pdf", "-pdf")
            shareFile(context, file, "application/pdf", "Certificate")
        }
    }
    val hasImageKey = !d.apiKeys["Google Gemini"].isNullOrBlank() ||
        !d.apiKeys["OpenAI"].isNullOrBlank()

    Screen("Certificate Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("certificate-maker")) {
            item(key = "cert-body", contentType = "body") {
                Text("15 premium templates + blank scratch design — logo, seal, " +
                    "two signatures, your colours and fonts. A4 landscape PDF/PNG.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                SectionLabel("Templates — tap for fullscreen preview")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(CERTIFICATE_TEMPLATES, key = { it.id },
                        contentType = { "certTemplate" }) { t ->
                        val thumb by produceState<Bitmap?>(null, t.id) {
                            value = withContext(Dispatchers.Default) {
                                renderCertificateBitmap(context, t,
                                    certificateDemoValues(t), scale = 0.14f) } }
                        Column(Modifier.width(150.dp).clip(RoundedCornerShape(14.dp))
                            .background(Card)
                            .border(if (t.id == tpl.id) 2.dp else 1.dp,
                                if (t.id == tpl.id) Ink else Hairline,
                                RoundedCornerShape(14.dp))
                            .clickable { previewTpl = t }.padding(6.dp)) {
                            thumb?.let { Image(it.asImageBitmap(), t.name,
                                Modifier.fillMaxWidth().height(96.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop) }
                            Text(t.name, fontSize = 11.sp, color = Ink,
                                fontWeight = FontWeight.SemiBold, maxLines = 1,
                                modifier = Modifier.padding(top = 6.dp))
                            Text(t.category, fontSize = 10.sp, color = Muted,
                                maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("✎ Start from scratch", Modifier.weight(1f),
                        dark = tpl.id != CERTIFICATE_SCRATCH.id) { startScratch() }
                    PillButton("Use demo data", Modifier.weight(1f), dark = false) {
                        values.clear(); values.putAll(certificateDemoValues(tpl))
                        toast("Demo data loaded — edit and download") }
                }
                Spacer(Modifier.height(14.dp))
                preview?.let { Image(it.asImageBitmap(), "Certificate preview",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(18.dp))
                        .clickable { fullscreen = true },
                    contentScale = ContentScale.FillWidth) }
                Text("Tap the preview for fullscreen.",
                    color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp))

                SectionLabel("Fill details")
                CERTIFICATE_FIELDS.forEach { f ->
                    val prose = f.key == "body"
                    if (prose) FixWithAiField(values[f.key] ?: "",
                        { values[f.key] = it }, f.label, d, toast,
                        goWorkspace = goWorkspace, singleLine = false, minLines = 3,
                        contextHint = "certificate body (${tpl.name} template)")
                    else Field(values[f.key] ?: "", { values[f.key] = it }, f.label)
                    Spacer(Modifier.height(12.dp))
                }

                SectionLabel("Logo, seal & signatures")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (logoUri.isBlank()) "Add logo" else "Change logo",
                        Modifier.weight(1f), dark = false) { pickLogo() }
                    PillButton(if (sealUri.isBlank()) "Upload seal" else "Change seal",
                        Modifier.weight(1f), dark = false) { pickSeal() }
                }
                if (logoUri.isNotBlank() || sealUri.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (logoUri.isNotBlank()) PillButton("Remove logo",
                            Modifier.weight(1f), dark = false) { logoUri = "" }
                        if (sealUri.isNotBlank()) PillButton("Remove seal image",
                            Modifier.weight(1f), dark = false) { sealUri = ""
                                values["sealStyle"] = tpl.sealStyle }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Seal style (drawn rosette, or your uploaded image)",
                    fontSize = 13.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ChipRow(CERT_SEAL_STYLES, values["sealStyle"] ?: tpl.sealStyle) {
                    values["sealStyle"] = it }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (sig1Strokes.isEmpty()) "✎ Draw signature 1"
                        else "✎ Redraw signature 1",
                        Modifier.weight(1f), dark = false) { drawingSig = 1 }
                    PillButton(if (sig2Strokes.isEmpty()) "✎ Draw signature 2"
                        else "✎ Redraw signature 2",
                        Modifier.weight(1f), dark = false) { drawingSig = 2 }
                }
                if (sig1Strokes.isNotEmpty() || sig2Strokes.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sig1Strokes.isNotEmpty()) PillButton("Clear signature 1",
                            Modifier.weight(1f), dark = false) { sig1Strokes = emptyList() }
                        if (sig2Strokes.isNotEmpty()) PillButton("Clear signature 2",
                            Modifier.weight(1f), dark = false) { sig2Strokes = emptyList() }
                    }
                }
                Text("No drawn signature? The typed signature fields above are " +
                    "rendered in a script font instead.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 8.dp))

                SectionLabel("Colours, border & fonts")
                CertColorPicker("Background colour", values["bgColor"] ?: "",
                    tpl.bg) { values["bgColor"] = it }
                CertColorPicker("Text colour", values["textColor"] ?: "",
                    tpl.fg) { values["textColor"] = it }
                CertColorPicker("Accent colour", values["accentColor"] ?: "",
                    tpl.accent) { values["accentColor"] = it }
                CertColorPicker("Border colour", values["borderColor"] ?: "",
                    tpl.accent) { values["borderColor"] = it }
                Text("Border style", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ChipRow(CERT_BORDER_STYLES,
                    values["borderStyle"] ?: tpl.borderStyle) {
                    values["borderStyle"] = it }
                Spacer(Modifier.height(14.dp))
                Text("Text size", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ChipRow(listOf("Small", "Medium", "Large"),
                    when (values["textScale"]) {
                        "0.9" -> "Small"; "1.12" -> "Large"; else -> "Medium" }) {
                    values["textScale"] = when (it) {
                        "Small" -> "0.9"; "Large" -> "1.12"; else -> "1.0" } }
                Spacer(Modifier.height(14.dp))
                CertFontPicker("Heading font", values["headingFont"] ?: tpl.headingFontId) {
                    selectFont("headingFont", it) }
                CertFontPicker("Recipient font",
                    values["recipientFont"] ?: tpl.recipientFontId) {
                    selectFont("recipientFont", it) }
                CertFontPicker("Body font", values["bodyFont"] ?: tpl.bodyFontId) {
                    selectFont("bodyFont", it) }

                SectionLabel("Download & share")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Download PNG", Modifier.weight(1f)) { downloadPng() }
                    PillButton("Download PDF (A4)", Modifier.weight(1f),
                        dark = false) { downloadPdf() }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Share PNG", Modifier.weight(1f), dark = false) { sharePng() }
                    PillButton("Share PDF", Modifier.weight(1f), dark = false) { sharePdf() }
                }
                Spacer(Modifier.height(8.dp))
                PillButton("Save to Assets", Modifier.fillMaxWidth(), dark = false) {
                    scope.launch {
                        autoSave(withContext(Dispatchers.Default) { fullBitmap() })
                        toast("Saved to Assets ✓") } }

                Spacer(Modifier.height(14.dp))
                if (!hasImageKey) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Generate with AI needs an image key",
                            fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Add a Google Gemini or OpenAI key in Workspace to " +
                            "generate this certificate with AI. Manual download " +
                            "above works without any key.",
                            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                        if (goWorkspace != null) {
                            Spacer(Modifier.height(10.dp))
                            PillButton("Go to Workspace", Modifier.fillMaxWidth()) {
                                goWorkspace() }
                        }
                    }
                } else {
                    PillButton(if (aiBusy) "Generating with AI…"
                        else "✦ Generate with AI", Modifier.fillMaxWidth()) {
                        if (!aiBusy) {
                            aiBusy = true
                            scope.launch {
                                when (val r = Ai.generateImage(
                                    certificateAiPrompt(values.toMap(), tpl),
                                    d.apiKeys, d.defaultTextProvider, "3:2")) {
                                    is Ai.Result.Ok -> {
                                        val bmp = BitmapFactory.decodeByteArray(
                                            r.value.bytes, 0, r.value.bytes.size)
                                        aiBitmap = bmp
                                        if (bmp != null) {
                                            autoSave(bmp, "Certificate (AI)",
                                                suffix = "-ai-" +
                                                    r.value.bytes.contentHashCode())
                                            toast("AI certificate saved to Assets")
                                        }
                                    }
                                    is Ai.Result.Err -> toast(r.message)
                                }
                                aiBusy = false
                            }
                        }
                    }
                }
                aiBitmap?.let { bmp ->
                    Spacer(Modifier.height(14.dp))
                    SectionLabel("AI version")
                    Image(bmp.asImageBitmap(), "AI generated certificate",
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.FillWidth)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Save AI PNG", Modifier.weight(1f)) {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    savePngToGallery(context, bmp,
                                        "certificate-ai-" +
                                            "${System.currentTimeMillis()}.png") }
                                toast(if (ok) "Saved to Pictures/DigitalRoom"
                                      else "Save failed") } }
                        PillButton("Share AI PNG", Modifier.weight(1f), dark = false) {
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    val dir = File(context.cacheDir, "exports")
                                        .apply { mkdirs() }
                                    File(dir, "certificate-ai-" +
                                        "${System.currentTimeMillis()}.png").also { f ->
                                        FileOutputStream(f).use { out ->
                                            bmp.compress(Bitmap.CompressFormat.PNG,
                                                100, out) } } }
                                shareFile(context, file, "image/png", "Certificate") } }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    drawingSig?.let { which ->
        CertSignatureDialog(
            title = "Signature $which",
            initial = if (which == 1) sig1Strokes else sig2Strokes,
            onClose = { drawingSig = null },
            onUse = { strokes ->
                if (which == 1) sig1Strokes = strokes else sig2Strokes = strokes })
    }

    if (fullscreen) {
        Dialog(onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = Paper) {
                Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tpl.name, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                            color = Ink, modifier = Modifier.weight(1f))
                        IconButton(onClick = { fullscreen = false }) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(Soft),
                                Alignment.Center) {
                                Icon(Icons.Filled.Close, "Close preview", tint = Ink,
                                    modifier = Modifier.size(19.dp)) } }
                    }
                    Spacer(Modifier.height(12.dp))
                    preview?.let { Image(it.asImageBitmap(), "Certificate fullscreen",
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.FillWidth) }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Download PNG", Modifier.weight(1f)) { downloadPng() }
                        PillButton("PDF (A4)", Modifier.weight(1f), dark = false) {
                            downloadPdf() }
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton("Share PNG", Modifier.fillMaxWidth(), dark = false) {
                        sharePng() }
                }
            }
        }
    }

    previewTpl?.let { t ->
        TemplatePreviewDialog(
            title = t.name,
            subtitle = "Certificate template · ${t.category}",
            d = d, toast = toast,
            onClose = { previewTpl = null },
            onUse = { useTemplate(t, demo = false); previewTpl = null },
            onUseDemo = { useTemplate(t, demo = true); previewTpl = null
                toast("Demo data loaded — edit and download") },
            goWorkspace = goWorkspace
        ) { demo ->
            val shown = if (demo) certificateDemoValues(t)
                else values.toMap() + certificateStyleValues(t) + mapOf(
                    "heading" to t.heading, "subheading" to t.subheading,
                    "presented" to t.presented)
            val bmp by produceState<Bitmap?>(null, t.id, demo, shown, logo,
                sealImage, sig1, sig2) {
                value = withContext(Dispatchers.Default) {
                    renderCertificateBitmap(context, t, shown,
                        if (demo) null else logo,
                        if (demo) null else sealImage,
                        if (demo) null else sig1,
                        if (demo) null else sig2, 0.6f) } }
            bmp?.let { Image(it.asImageBitmap(), "${t.name} preview",
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                contentScale = ContentScale.FillWidth) }
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo data — tap \"Use demo\" to load it into the editor."
                else "Your current details in this template.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
