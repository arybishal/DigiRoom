package com.digitalroom.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// Premium Letterhead Maker (v0.9.3). 12 original A4 templates, demo-data
// preview toggle, logo import (monogram fallback), fully editable
// company/contact/letter/signature/footer, editable colours (palette +
// hex) and fonts (PdfFonts catalog: download on demand, embedded in the
// PDF / used in the PNG when downloaded, serif/sans fallback otherwise).
// Export: real PdfBox PDF (multi-page letter, embedded logo + font) and
// PNG bitmap; save/share + Assets auto-save like DesignMakers. Drafts
// persist as BusinessDoc type "letterhead" (all design state in fields).
// White/black minimal editor UI; the paper keeps its own colours.
// =====================================================================

/** One letterhead template. [layout] is a renderer key (see geometry). */
data class LetterheadTemplate(
    val id: String, val name: String, val category: String,
    val layout: String, val primaryHex: String, val accentHex: String,
    val paperHex: String, val inkHex: String,
    val headingFontId: String, val bodyFontId: String,
    val blurb: String
)

val LETTERHEAD_TEMPLATES: List<LetterheadTemplate> = listOf(
    LetterheadTemplate("classic-executive", "Classic Executive", "Corporate",
        "classic", "#111111", "#B45309", "#FFFFFF", "#111111",
        "plus-jakarta-sans", "inter",
        "Black top bar, logo left, gold rule. Safe for any business."),
    LetterheadTemplate("centered-prestige", "Centered Prestige", "Corporate",
        "centered", "#172554", "#B45309", "#FFFFFF", "#172554",
        "playfair-display", "lora",
        "Centred serif masthead with a double rule — formal letters."),
    LetterheadTemplate("sidebar-studio", "Sidebar Studio", "Creative",
        "sidebar", "#111111", "#E2FF41", "#FFFFFF", "#111111",
        "montserrat", "inter",
        "Black sidebar with logo + contact, lime accent. Agency look."),
    LetterheadTemplate("navy-top-band", "Navy Top Band", "Corporate",
        "top-band", "#1E3A8A", "#38BDF8", "#FFFFFF", "#111827",
        "poppins", "open-sans",
        "Full navy header band, white company name, logo right."),
    LetterheadTemplate("minimal-whitespace", "Minimal Whitespace", "Minimal",
        "minimal", "#111111", "#9CA3AF", "#FFFFFF", "#111111",
        "manrope", "inter",
        "Small caps name, contact right, one hairline. Lots of air."),
    LetterheadTemplate("split-header-pro", "Split Header Pro", "Corporate",
        "split", "#0F766E", "#F59E0B", "#FFFFFF", "#111827",
        "raleway", "source-sans-3",
        "Company left, contact block right, thick + thin rules."),
    LetterheadTemplate("footer-band", "Footer Band", "Retail",
        "footer-band", "#7F1D1D", "#D4AF37", "#FFFBEB", "#292524",
        "merriweather", "source-sans-3",
        "Warm cream paper, maroon footer band with contact line."),
    LetterheadTemplate("corner-accent", "Corner Accent", "Creative",
        "corner", "#4F46E5", "#EC4899", "#FFFFFF", "#111827",
        "montserrat", "nunito",
        "Indigo/pink corner blocks — startups and creators."),
    LetterheadTemplate("heritage-frame", "Heritage Frame", "Legal",
        "heritage", "#451A03", "#B45309", "#FFFBEB", "#451A03",
        "eb-garamond", "lora",
        "Ivory, centred Garamond, ornament + inset frame. Law / heritage."),
    LetterheadTemplate("monogram-mark", "Monogram Mark", "Minimal",
        "monogram", "#14532D", "#84CC16", "#FFFFFF", "#14532D",
        "playfair-display", "inter",
        "Big monogram circle (or your logo) beside the company name."),
    LetterheadTemplate("bottom-contact", "Bottom Contact", "Minimal",
        "bottom-contact", "#111111", "#DC2626", "#FFFFFF", "#111111",
        "oswald", "inter",
        "Name only at top; contact + footer centred at the bottom."),
    LetterheadTemplate("modern-frame", "Modern Frame", "Creative",
        "frame", "#111111", "#E2FF41", "#FFFFFF", "#111111",
        "plus-jakarta-sans", "plus-jakarta-sans",
        "Full-page black frame, lime tagline pill. Bold and modern.")
)

fun letterheadTemplateById(id: String): LetterheadTemplate =
    LETTERHEAD_TEMPLATES.firstOrNull { it.id == id } ?: LETTERHEAD_TEMPLATES.first()

/** Editable letterhead content (everything the user can type). */
data class LetterheadData(
    val company: String = "", val tagline: String = "",
    val address: String = "", val phone: String = "",
    val email: String = "", val website: String = "",
    val dateText: String = "", val recipient: String = "",
    val subject: String = "", val body: String = "",
    val signerName: String = "", val signerTitle: String = "",
    val typedSignature: String = "", val footer: String = ""
)

fun letterheadDemoData(): LetterheadData = LetterheadData(
    company = "Bright Agency",
    tagline = "Marketing that grows sales",
    address = "Office 12, Business Bay, Dubai, UAE",
    phone = "+971 50 123 4567",
    email = "hello@brightagency.example.com",
    website = "www.brightagency.example.com",
    dateText = "20 December 2026",
    recipient = "ABC Cafe\nThamel, Kathmandu",
    subject = "Social media management — monthly package confirmation",
    body = "Dear ABC Cafe team,\n\n" +
        "Thank you for choosing Bright Agency for your social media " +
        "management. This letter confirms our monthly package starting " +
        "1 January 2027, including 12 posts, 4 reels and monthly reporting.\n\n" +
        "Please sign and return one copy to confirm. We look forward to " +
        "growing your brand together.\n\nKind regards,",
    signerName = "Aisha Khan",
    signerTitle = "Founder, Bright Agency",
    typedSignature = "Aisha Khan",
    footer = "Bright Agency LLC · Trade Licence 123456 · " +
        "hello@brightagency.example.com"
)

/** Contact line from the separate fields (blanks dropped). Pure. */
fun letterheadContactLine(d: LetterheadData): String =
    listOf(d.phone, d.email, d.website).map { it.trim() }
        .filter { it.isNotBlank() }.joinToString("  ·  ")

/** Initials for the monogram fallback (1–2 letters). Pure. */
fun letterheadInitials(company: String): String {
    val words = company.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.isEmpty()) return "L"
    return if (words.size == 1) words[0].take(2).uppercase()
    else (words[0].take(1) + words[1].take(1)).uppercase()
}

/** Safe export file base name from the company name. Pure. */
fun letterheadFileBase(company: String): String {
    val cleaned = company.trim().lowercase()
        .replace(Regex("[^a-z0-9]+"), "-").trim('-')
    return (cleaned.ifBlank { "letterhead" }) + "-letterhead"
}

/**
 * Split a free-form business-profile contact string into
 * (phone, email, website) best-effort. Pure.
 */
fun parseLetterheadContact(contact: String): Triple<String, String, String> {
    var phone = ""; var email = ""; var website = ""
    contact.split(Regex("[·|\\n;,]")).map { it.trim() }
        .filter { it.isNotBlank() }.forEach { part ->
            when {
                "@" in part && email.isBlank() -> email = part
                (part.startsWith("www.", true) || part.startsWith("http", true) ||
                    Regex("^[\\w-]+\\.(com|net|org|io|co|np|ae)(/.*)?$",
                        RegexOption.IGNORE_CASE).matches(part)) &&
                    website.isBlank() -> website = part
                phone.isBlank() -> phone = part
                else -> phone = "$phone · $part"
            }
        }
    return Triple(phone, email, website)
}

// ---------- Colours (pure) ----------

/** Palette swatches for the colour editor: name to #RRGGBB. */
val LETTERHEAD_PALETTE: List<Pair<String, String>> = listOf(
    "Black" to "#111111", "Charcoal" to "#374151", "Grey" to "#6B7280",
    "White" to "#FFFFFF", "Ivory" to "#FFFBEB", "Cream" to "#F5EFE6",
    "Navy" to "#172554", "Blue" to "#1D4ED8", "Sky" to "#38BDF8",
    "Teal" to "#0F766E", "Emerald" to "#059669", "Forest" to "#14532D",
    "Lime" to "#E2FF41", "Gold" to "#B45309", "Champagne" to "#D4AF37",
    "Maroon" to "#7F1D1D", "Red" to "#DC2626", "Rose" to "#E11D48",
    "Pink" to "#EC4899", "Indigo" to "#4F46E5", "Purple" to "#7C3AED",
    "Orange" to "#EA580C"
)

/**
 * Parse a hex colour: #RGB, #RRGGBB or #AARRGGBB ('#' optional,
 * case-insensitive). Returns ARGB, or null when invalid. Pure.
 */
fun parseLetterheadHex(hex: String?): Int? {
    val h = hex?.trim()?.removePrefix("#")?.trim() ?: return null
    if (h.isEmpty() || h.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' })
        return null
    return when (h.length) {
        3 -> {
            val r = h[0].digitToInt(16); val g = h[1].digitToInt(16)
            val b = h[2].digitToInt(16)
            (0xFF000000L or ((r * 17).toLong() shl 16) or
                ((g * 17).toLong() shl 8) or (b * 17).toLong()).toInt()
        }
        6 -> (0xFF000000L or (h.toLongOrNull(16) ?: return null)).toInt()
        8 -> (h.toLongOrNull(16) ?: return null).toInt()
        else -> null
    }
}

fun letterheadHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

/** Black or white, whichever reads on [bg] (reuses design luminance rule). */
fun letterheadOnColor(bg: Int): Int = designOnColor(bg)

// ---------- Signature strokes encode/decode (pure) ----------

/** Normalised (0..1) strokes -> "x,y;x,y|x,y" for draft persistence. */
fun encodeLetterheadStrokes(strokes: List<List<Offset>>): String =
    strokes.filter { it.size >= 2 }.joinToString("|") { stroke ->
        stroke.joinToString(";") {
            "%.3f,%.3f".format(java.util.Locale.US,
                it.x.coerceIn(0f, 1f), it.y.coerceIn(0f, 1f)) } }

fun decodeLetterheadStrokes(text: String): List<List<Offset>> =
    text.split("|").mapNotNull { part ->
        val pts = part.split(";").mapNotNull { p ->
            val xy = p.split(",")
            if (xy.size != 2) null else {
                val x = xy[0].toFloatOrNull(); val y = xy[1].toFloatOrNull()
                if (x == null || y == null) null
                else Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
            }
        }
        if (pts.size >= 2) pts else null
    }

// ---------- Style / geometry ----------

/** Resolved design choices (template + user colour/font overrides). */
data class LetterheadStyle(
    val template: LetterheadTemplate,
    val primary: Int, val accent: Int, val paper: Int, val ink: Int,
    val headingFontId: String, val bodyFontId: String,
    val signatureFontId: String = "dancing-script"
) {
    companion object {
        fun of(t: LetterheadTemplate) = LetterheadStyle(t,
            parseLetterheadHex(t.primaryHex) ?: 0xFF111111.toInt(),
            parseLetterheadHex(t.accentHex) ?: 0xFF111111.toInt(),
            parseLetterheadHex(t.paperHex) ?: 0xFFFFFFFF.toInt(),
            parseLetterheadHex(t.inkHex) ?: 0xFF111111.toInt(),
            t.headingFontId, t.bodyFontId)
    }
}

private data class LhGeom(val left: Float, val right: Float,
                          val headerBottom: Float, val footerTop: Float)

private fun lhGeom(layout: String): LhGeom = when (layout) {
    "sidebar" -> LhGeom(132f, 547f, 156f, 792f)
    "frame", "heritage" -> LhGeom(64f, 531f, 176f, 768f)
    "centered" -> LhGeom(64f, 531f, 186f, 786f)
    "top-band" -> LhGeom(48f, 547f, 152f, 786f)
    "minimal" -> LhGeom(48f, 547f, 124f, 786f)
    "bottom-contact" -> LhGeom(48f, 547f, 116f, 724f)
    "footer-band" -> LhGeom(48f, 547f, 158f, 764f)
    "monogram" -> LhGeom(48f, 547f, 164f, 786f)
    else -> LhGeom(48f, 547f, 158f, 786f) // classic, split, corner
}

private fun lhBlend(a: Int, b: Int, t: Float): Int {
    fun ch(shift: Int): Int {
        val av = (a shr shift) and 0xFF; val bv = (b shr shift) and 0xFF
        return (av + (bv - av) * t).toInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

// ---------- Fonts (catalog download / bundled / fallback) ----------

/** Bundled Plus Jakarta Sans extracted so Canvas/PdfBox can use the file. */
private fun lhBundledJakartaFile(context: Context, bold: Boolean): File {
    val dir = File(context.filesDir, "pdf-fonts").apply { mkdirs() }
    val file = File(dir, if (bold) "plus-jakarta-sans-700.ttf"
                         else "plus-jakarta-sans-400.ttf")
    if (!file.exists() || file.length() < 10_000) {
        val res = if (bold) R.font.plus_jakarta_sans_700
                  else R.font.plus_jakarta_sans_400
        context.resources.openRawResource(res).use { input ->
            file.outputStream().use { input.copyTo(it) } }
    }
    return file
}

/** Downloaded/bundled TTF for a catalog font variant, else null. */
private fun lhFontFile(context: Context, fontId: String,
                       bold: Boolean, italic: Boolean): File? {
    val entry = pdfFontById(fontId) ?: return null
    if (entry.id == "plus-jakarta-sans")
        return runCatching { lhBundledJakartaFile(context, bold) }.getOrNull()
    return listOf(
        pdfFontFile(context, entry, bold, italic),
        pdfFontFile(context, entry, bold, false),
        pdfFontFile(context, entry, false, italic),
        pdfFontFile(context, entry, false, false))
        .firstOrNull { it.exists() && it.length() > 10_000 }
}

private val lhTypefaceCache = mutableMapOf<String, Typeface>()

/** Android Typeface: downloaded file when present, else serif/sans/etc. */
private fun lhTypeface(context: Context, fontId: String,
                       bold: Boolean = false, italic: Boolean = false): Typeface {
    val file = lhFontFile(context, fontId, bold, italic)
    val key = "$fontId-$bold-$italic-${file?.lastModified() ?: 0}"
    synchronized(lhTypefaceCache) { lhTypefaceCache[key]?.let { return it } }
    val style = when {
        bold && italic -> Typeface.BOLD_ITALIC
        bold -> Typeface.BOLD
        italic -> Typeface.ITALIC
        else -> Typeface.NORMAL
    }
    val tf = if (file != null) {
        val base = runCatching { Typeface.createFromFile(file) }.getOrNull()
        if (base != null) Typeface.create(base, style) else null
    } else null
    val result = tf ?: run {
        val entry = pdfFontById(fontId)
        val base = when (entry?.category) {
            "Serif" -> Typeface.SERIF
            "Mono" -> Typeface.MONOSPACE
            "Handwriting" -> Typeface.create("cursive", Typeface.NORMAL)
            else -> Typeface.SANS_SERIF
        }
        Typeface.create(base, style)
    }
    synchronized(lhTypefaceCache) { lhTypefaceCache[key] = result }
    return result
}

/** Compose family from the downloaded file (or bundled Jakarta), else null. */
fun letterheadComposeFamily(context: Context, entry: PdfFontEntry): FontFamily? {
    if (entry.id == "plus-jakarta-sans") return FontFamily(
        Font(R.font.plus_jakarta_sans_400, FontWeight.Normal),
        Font(R.font.plus_jakarta_sans_700, FontWeight.Bold))
    val regular = pdfFontFile(context, entry, false, false)
    if (!regular.exists() || regular.length() <= 10_000) return null
    val fonts = mutableListOf(Font(regular, FontWeight.Normal, FontStyle.Normal))
    pdfFontFile(context, entry, true, false).takeIf { it.exists() }
        ?.let { fonts += Font(it, FontWeight.Bold, FontStyle.Normal) }
    pdfFontFile(context, entry, false, true).takeIf { it.exists() }
        ?.let { fonts += Font(it, FontWeight.Normal, FontStyle.Italic) }
    pdfFontFile(context, entry, true, true).takeIf { it.exists() }
        ?.let { fonts += Font(it, FontWeight.Bold, FontStyle.Italic) }
    return runCatching { FontFamily(fonts) }.getOrNull()
}

/** Compose fallback family by catalog category. */
fun letterheadFallbackFamily(entry: PdfFontEntry?): FontFamily =
    when (entry?.category) {
        "Serif" -> FontFamily.Serif
        "Mono" -> FontFamily.Monospace
        "Handwriting" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }

private fun lhIsSerif(fontId: String): Boolean =
    pdfFontById(fontId)?.category in listOf("Serif", "Handwriting")

// ---------- Canvas (PNG / preview) renderer, A4 points 595×842 ----------

private fun lhWrap(text: String, paint: Paint, maxWidth: Float): List<String> {
    val lines = mutableListOf<String>()
    text.lines().forEach { raw ->
        if (raw.isBlank()) { lines.add(""); return@forEach }
        var rest = raw.trim()
        while (rest.isNotEmpty()) {
            val n = paint.breakText(rest, true, maxWidth, null)
            if (n <= 0) break
            var cut = n
            if (cut < rest.length) {
                val space = rest.lastIndexOf(' ', cut)
                if (space > 0) cut = space
            }
            lines.add(rest.substring(0, cut).trimEnd())
            rest = rest.substring(cut).trimStart()
        }
    }
    return lines
}

private fun lhFit(paint: Paint, text: String, maxWidth: Float, minSize: Float) {
    while (paint.textSize > minSize && paint.measureText(text) > maxWidth)
        paint.textSize -= 1f
}

private fun lhEllipsize(paint: Paint, text: String, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var t = text
    while (t.isNotEmpty() && paint.measureText("$t…") > maxWidth) t = t.dropLast(1)
    return t.trimEnd() + "…"
}

/**
 * Render one A4 page to a bitmap ([scale] 1 = 595×842, 2.5 ≈ 180dpi PNG).
 * Long letters: first page only here — the PDF export paginates fully.
 * [sigMode] is "Draw" | "Typed" | "None".
 */
fun renderLetterheadBitmap(context: Context, data: LetterheadData,
                           style: LetterheadStyle, logo: Bitmap?,
                           strokes: List<List<Offset>>, sigMode: String,
                           scale: Float): Bitmap {
    val w = max(1, (595f * scale).toInt()); val h = max(1, (842f * scale).toInt())
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    c.scale(scale, scale)
    val t = style.template; val g = lhGeom(t.layout)
    val primary = style.primary; val accent = style.accent
    val paper = style.paper; val ink = style.ink
    val muted = lhBlend(ink, paper, 0.42f)
    val onPrimary = letterheadOnColor(primary)
    val headTf = { b: Boolean, i: Boolean -> lhTypeface(context, style.headingFontId, b, i) }
    val bodyTf = { b: Boolean, i: Boolean -> lhTypeface(context, style.bodyFontId, b, i) }
    fun p(color: Int, size: Float, tf: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; textSize = size; typeface = tf }
    fun rect(x: Float, y: Float, rw: Float, rh: Float, color: Int) =
        c.drawRect(x, y, x + rw, y + rh, p(color, 1f, Typeface.DEFAULT))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) =
        c.drawLine(x1, y1, x2, y2, p(color, 1f, Typeface.DEFAULT).apply {
            strokeWidth = width; strokeCap = Paint.Cap.ROUND })
    fun text(s: String, x: Float, y: Float, paint: Paint) {
        if (s.isNotBlank()) c.drawText(s, x, y, paint) }
    fun centered(s: String, cx: Float, y: Float, paint: Paint) {
        if (s.isNotBlank()) c.drawText(s, cx - paint.measureText(s) / 2, y, paint) }
    fun right(s: String, x: Float, y: Float, paint: Paint) {
        if (s.isNotBlank()) c.drawText(s, x - paint.measureText(s), y, paint) }
    fun wrapped(s: String, x: Float, y0: Float, maxW: Float,
                paint: Paint, lineH: Float, alignCenter: Boolean = false): Float {
        var y = y0
        lhWrap(s, paint, maxW).forEach { ln ->
            if (ln.isNotBlank()) {
                if (alignCenter) centered(ln, x + maxW / 2, y, paint)
                else c.drawText(ln, x, y, paint)
            }
            y += lineH
        }
        return y
    }
    fun logoBox(x: Float, y: Float, size: Float, circle: Boolean,
                bg: Int = primary, fg: Int = onPrimary) {
        if (logo != null) {
            val s = min(size / logo.width, size / logo.height)
            val dw = logo.width * s; val dh = logo.height * s
            c.drawBitmap(logo, null,
                RectF(x + (size - dw) / 2, y + (size - dh) / 2,
                    x + (size + dw) / 2, y + (size + dh) / 2),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            if (circle) c.drawCircle(x + size / 2, y + size / 2, size / 2,
                p(bg, 1f, Typeface.DEFAULT))
            else c.drawRoundRect(RectF(x, y, x + size, y + size),
                size * 0.22f, size * 0.22f, p(bg, 1f, Typeface.DEFAULT))
            val ip = p(fg, size * 0.38f, headTf(true, false))
            centered(letterheadInitials(data.company), x + size / 2,
                y + size / 2 + size * 0.135f, ip)
        }
    }

    rect(0f, 0f, 595f, 842f, paper)
    val company = data.company.ifBlank { "Your Company" }
    val contact = letterheadContactLine(data)
    val addressOne = data.address.lines().map { it.trim() }
        .filter { it.isNotBlank() }.joinToString(", ")

    // ---- Decoration + header per layout ----
    when (t.layout) {
        "top-band" -> {
            rect(0f, 0f, 595f, 118f, primary); rect(0f, 118f, 595f, 4f, accent)
            logoBox(475f, 23f, 72f, circle = false,
                bg = onPrimary, fg = primary)
            val cp = p(onPrimary, 29f, headTf(true, false))
            lhFit(cp, company, 405f, 16f); text(company, 48f, 56f, cp)
            if (data.tagline.isNotBlank()) {
                val tp = p(lhBlend(onPrimary, primary, 0.25f), 13f, bodyTf(false, true))
                text(lhEllipsize(tp, data.tagline, 405f), 48f, 78f, tp)
            }
            val sub = listOf(addressOne, contact).filter { it.isNotBlank() }
                .joinToString("  ·  ")
            if (sub.isNotBlank()) {
                val sp = p(lhBlend(onPrimary, primary, 0.35f), 10.5f, bodyTf(false, false))
                text(lhEllipsize(sp, sub, 405f), 48f, 100f, sp)
            }
        }
        "sidebar" -> {
            rect(0f, 0f, 104f, 842f, primary); rect(104f, 0f, 4f, 842f, accent)
            logoBox(22f, 34f, 60f, circle = true, bg = accent,
                fg = letterheadOnColor(accent))
            var sy = 138f
            val sp = p(lhBlend(onPrimary, primary, 0.15f), 9.5f, bodyTf(false, false))
            listOf(data.address, data.phone, data.email, data.website)
                .filter { it.isNotBlank() }.forEach { part ->
                    sy = wrapped(part, 16f, sy, 72f, sp, 13f) + 8f }
            if (data.footer.isNotBlank())
                wrapped(data.footer, 16f, 742f, 72f,
                    p(lhBlend(onPrimary, primary, 0.4f), 8.5f, bodyTf(false, false)), 12f)
            val cp = p(ink, 27f, headTf(true, false))
            lhFit(cp, company, g.right - g.left, 15f); text(company, g.left, 70f, cp)
            if (data.tagline.isNotBlank())
                text(lhEllipsize(p(muted, 13f, bodyTf(false, true)),
                    data.tagline, g.right - g.left), g.left, 94f,
                    p(muted, 13f, bodyTf(false, true)))
            rect(g.left, 112f, 64f, 4f, accent)
            line(g.left, 128f, g.right, 128f, lhBlend(ink, paper, 0.82f), 1f)
        }
        "centered", "heritage" -> {
            if (t.layout == "heritage") {
                c.drawRect(24f, 24f, 571f, 818f, p(primary, 1f, Typeface.DEFAULT)
                    .apply { this.style = Paint.Style.STROKE; strokeWidth = 1.6f })
                c.drawRect(31f, 31f, 564f, 811f, p(accent, 1f, Typeface.DEFAULT)
                    .apply { this.style = Paint.Style.STROKE; strokeWidth = 0.8f })
            }
            logoBox(262f, 34f, 70f, circle = true)
            val cp = p(primary, 30f, headTf(true, false))
            lhFit(cp, company, 467f, 16f); centered(company, 297.5f, 138f, cp)
            var y = 138f
            if (data.tagline.isNotBlank()) {
                y += 22f
                centered(lhEllipsize(p(muted, 12.5f, bodyTf(false, true)),
                    data.tagline, 467f), 297.5f, y, p(muted, 12.5f, bodyTf(false, true)))
            }
            val sub = listOf(addressOne, contact).filter { it.isNotBlank() }
                .joinToString("  ·  ")
            if (sub.isNotBlank()) {
                y += 19f
                val sp = p(muted, 10.5f, bodyTf(false, false))
                centered(lhEllipsize(sp, sub, 467f), 297.5f, y, sp)
            }
            val ry = max(y + 16f, g.headerBottom - 14f)
            line(g.left, ry, 272f, ry, primary, 1.6f)
            line(323f, ry, g.right, ry, primary, 1.6f)
            // Diamond ornament
            val dia = AndroidPath().apply {
                moveTo(297.5f, ry - 7f); lineTo(305f, ry); lineTo(297.5f, ry + 7f)
                lineTo(290f, ry); close() }
            c.drawPath(dia, p(accent, 1f, Typeface.DEFAULT))
            line(g.left, ry + 5f, g.right, ry + 5f, accent, 0.8f)
        }
        "minimal" -> {
            var x = 48f
            if (logo != null) { logoBox(48f, 36f, 46f, circle = false); x = 110f }
            val cp = p(ink, 19f, headTf(true, false)).apply { letterSpacing = 0.14f }
            lhFit(cp, company.uppercase(), 300f, 12f)
            text(company.uppercase(), x, 62f, cp)
            if (data.tagline.isNotBlank())
                text(lhEllipsize(p(muted, 11.5f, bodyTf(false, false)),
                    data.tagline, 300f), x, 82f, p(muted, 11.5f, bodyTf(false, false)))
            val rp = p(muted, 10.5f, bodyTf(false, false))
            var ry = 52f
            listOf(addressOne, contact).filter { it.isNotBlank() }.forEach {
                right(lhEllipsize(rp, it, 230f), 547f, ry, rp); ry += 16f }
            line(48f, 102f, 547f, 102f, lhBlend(ink, paper, 0.8f), 1f)
        }
        "split" -> {
            logoBox(48f, 38f, 62f, circle = false)
            val cp = p(ink, 26f, headTf(true, false))
            lhFit(cp, company, 270f, 15f); text(company, 126f, 66f, cp)
            if (data.tagline.isNotBlank())
                text(lhEllipsize(p(primary, 12.5f, bodyTf(false, true)),
                    data.tagline, 270f), 126f, 88f,
                    p(primary, 12.5f, bodyTf(false, true)))
            val rp = p(muted, 10.5f, bodyTf(false, false))
            var ry = 50f
            listOf(data.address, data.phone, data.email, data.website)
                .filter { it.isNotBlank() }.forEach { part ->
                    part.lines().forEach { ln ->
                        right(lhEllipsize(rp, ln.trim(), 170f), 547f, ry, rp); ry += 15f } }
            rect(48f, 122f, 499f, 3.5f, primary)
            rect(48f, 129f, 499f, 1f, accent)
        }
        "monogram" -> {
            logoBox(48f, 36f, 88f, circle = true)
            val cp = p(primary, 29f, headTf(true, false))
            lhFit(cp, company, 390f, 16f); text(company, 156f, 72f, cp)
            var y = 72f
            if (data.tagline.isNotBlank()) {
                y += 24f
                text(lhEllipsize(p(muted, 13f, bodyTf(false, true)),
                    data.tagline, 390f), 156f, y, p(muted, 13f, bodyTf(false, true)))
            }
            val sub = listOf(addressOne, contact).filter { it.isNotBlank() }
                .joinToString("  ·  ")
            if (sub.isNotBlank()) {
                y += 20f
                val sp = p(muted, 10.5f, bodyTf(false, false))
                text(lhEllipsize(sp, sub, 390f), 156f, y, sp)
            }
            rect(156f, 132f, 72f, 4f, accent)
            line(48f, 148f, 547f, 148f, lhBlend(ink, paper, 0.85f), 1f)
        }
        "bottom-contact" -> {
            if (logo != null) logoBox(483f, 34f, 64f, circle = false)
            val cp = p(ink, 30f, headTf(true, false))
            lhFit(cp, company, 415f, 16f); text(company, 48f, 68f, cp)
            if (data.tagline.isNotBlank())
                text(lhEllipsize(p(muted, 13f, bodyTf(false, true)),
                    data.tagline, 415f), 48f, 92f, p(muted, 13f, bodyTf(false, true)))
            rect(48f, 104f, 56f, 4f, accent)
        }
        "frame" -> {
            c.drawRect(22f, 22f, 573f, 820f, p(primary, 1f, Typeface.DEFAULT)
                .apply { this.style = Paint.Style.STROKE; strokeWidth = 2.5f })
            logoBox(64f, 46f, 62f, circle = false)
            val cp = p(ink, 27f, headTf(true, false))
            lhFit(cp, company, 300f, 15f); text(company, 142f, 76f, cp)
            if (data.tagline.isNotBlank()) {
                val tp = p(letterheadOnColor(accent), 11.5f, bodyTf(true, false))
                val tw = min(tp.measureText(data.tagline) + 24f, 300f)
                c.drawRoundRect(RectF(142f, 88f, 142f + tw, 112f), 12f, 12f,
                    p(accent, 1f, Typeface.DEFAULT))
                text(lhEllipsize(tp, data.tagline, tw - 24f), 154f, 104f, tp)
            }
            val rp = p(muted, 10.5f, bodyTf(false, false))
            var ry = 62f
            listOf(addressOne, data.phone, data.email, data.website)
                .filter { it.isNotBlank() }.forEach {
                    right(lhEllipsize(rp, it, 170f), 531f, ry, rp); ry += 16f }
            line(64f, 132f, 531f, 132f, lhBlend(ink, paper, 0.85f), 1f)
        }
        "corner" -> {
            val tri = AndroidPath().apply {
                moveTo(430f, 0f); lineTo(595f, 0f); lineTo(595f, 120f); close() }
            c.drawPath(tri, p(primary, 1f, Typeface.DEFAULT))
            val tri2 = AndroidPath().apply {
                moveTo(500f, 0f); lineTo(595f, 0f); lineTo(595f, 66f); close() }
            c.drawPath(tri2, p(accent, 1f, Typeface.DEFAULT))
            val tri3 = AndroidPath().apply {
                moveTo(0f, 842f); lineTo(0f, 752f); lineTo(120f, 842f); close() }
            c.drawPath(tri3, p(accent, 1f, Typeface.DEFAULT))
            logoBox(48f, 40f, 62f, circle = false)
            val cp = p(ink, 27f, headTf(true, false))
            lhFit(cp, company, 300f, 15f); text(company, 126f, 70f, cp)
            if (data.tagline.isNotBlank())
                text(lhEllipsize(p(primary, 12.5f, bodyTf(false, true)),
                    data.tagline, 300f), 126f, 93f,
                    p(primary, 12.5f, bodyTf(false, true)))
            val sub = listOf(addressOne, contact).filter { it.isNotBlank() }
                .joinToString("  ·  ")
            if (sub.isNotBlank()) {
                val sp = p(muted, 10.5f, bodyTf(false, false))
                text(lhEllipsize(sp, sub, 430f), 48f, 128f, sp)
            }
            rect(48f, 140f, 499f, 2.5f, primary)
        }
        else -> { // classic, footer-band
            rect(0f, 0f, 595f, 10f, primary)
            rect(0f, 10f, 150f, 4f, accent)
            logoBox(48f, 38f, 64f, circle = false)
            val cp = p(ink, 27f, headTf(true, false))
            lhFit(cp, company, 300f, 15f); text(company, 128f, 68f, cp)
            if (data.tagline.isNotBlank())
                text(lhEllipsize(p(muted, 12.5f, bodyTf(false, true)),
                    data.tagline, 300f), 128f, 91f,
                    p(muted, 12.5f, bodyTf(false, true)))
            val rp = p(muted, 10.5f, bodyTf(false, false))
            var ry = 56f
            listOf(addressOne, data.phone, data.email, data.website)
                .filter { it.isNotBlank() }.forEach {
                    right(lhEllipsize(rp, it, 175f), 547f, ry, rp); ry += 16f }
            line(48f, 126f, 547f, 126f, primary, 1.6f)
            rect(48f, 126f, 76f, 3.5f, accent)
        }
    }

    // ---- Letter content ----
    var y = g.headerBottom + 8f
    val bodyPaint = p(ink, 11.5f, bodyTf(false, false))
    val smallPaint = p(muted, 10.5f, bodyTf(false, false))
    if (data.dateText.isNotBlank()) {
        right(data.dateText, g.right, y, smallPaint); y += 24f
    }
    if (data.recipient.isNotBlank()) {
        y = wrapped(data.recipient, g.left, y, g.right - g.left,
            p(ink, 11.5f, bodyTf(false, false)), 16f) + 10f
    }
    if (data.subject.isNotBlank()) {
        val sp = p(ink, 12f, bodyTf(true, false))
        y = wrapped("Subject: " + data.subject, g.left, y,
            g.right - g.left, sp, 17f) + 12f
    }
    val reserveSig = if (sigMode == "None" && data.signerName.isBlank()) 0f else 118f
    val bodyLimit = g.footerTop - reserveSig
    var truncated = false
    if (data.body.isNotBlank()) {
        for (ln in lhWrap(data.body, bodyPaint, g.right - g.left)) {
            if (y > bodyLimit) { truncated = true; break }
            if (ln.isNotBlank()) c.drawText(ln, g.left, y, bodyPaint)
            y += 17.5f
        }
        if (truncated) text("… (continued in PDF)", g.left, min(y, bodyLimit + 14f),
            p(muted, 10f, bodyTf(false, true)))
    }

    // ---- Signature ----
    if (sigMode != "None" || data.signerName.isNotBlank()) {
        val sigTop = if (data.body.isBlank()) max(y + 30f, 600f)
                     else min(y + 26f, g.footerTop - 104f)
        val sigX = g.left; val sigW = 210f; val sigH = 54f
        when (sigMode) {
            "Draw" -> strokes.filter { it.size >= 2 }.forEach { stroke ->
                val path = AndroidPath()
                path.moveTo(sigX + stroke.first().x * sigW,
                    sigTop + stroke.first().y * sigH)
                stroke.drop(1).forEach {
                    path.lineTo(sigX + it.x * sigW, sigTop + it.y * sigH) }
                c.drawPath(path, p(ink, 1f, Typeface.DEFAULT).apply {
                    this.style = Paint.Style.STROKE; strokeWidth = 2f
                    strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
            }
            "Typed" -> if (data.typedSignature.isNotBlank()) {
                val sp = p(ink, 30f, lhTypeface(context, style.signatureFontId))
                lhFit(sp, data.typedSignature, sigW, 16f)
                text(data.typedSignature, sigX + 4f, sigTop + 40f, sp)
            }
        }
        line(sigX, sigTop + sigH + 6f, sigX + sigW, sigTop + sigH + 6f,
            lhBlend(ink, paper, 0.55f), 1f)
        var ny = sigTop + sigH + 24f
        if (data.signerName.isNotBlank()) {
            text(data.signerName, sigX, ny, p(ink, 12f, bodyTf(true, false)))
            ny += 16f
        }
        if (data.signerTitle.isNotBlank())
            text(data.signerTitle, sigX, ny, smallPaint)
    }

    // ---- Footer ----
    when (t.layout) {
        "footer-band" -> {
            rect(0f, 790f, 595f, 52f, primary); rect(0f, 786f, 595f, 4f, accent)
            val fp = p(onPrimary, 10.5f, bodyTf(false, false))
            val line1 = data.footer.ifBlank { contact }
            centered(lhEllipsize(fp, line1, 499f), 297.5f, 812f, fp)
            if (data.footer.isNotBlank() && contact.isNotBlank()) {
                val fp2 = p(lhBlend(onPrimary, primary, 0.35f), 9.5f, bodyTf(false, false))
                centered(lhEllipsize(fp2, contact, 499f), 297.5f, 829f, fp2)
            }
        }
        "bottom-contact" -> {
            line(48f, 740f, 547f, 740f, accent, 1.6f)
            var fy = 762f
            listOf(contact, addressOne, data.footer)
                .filter { it.isNotBlank() }.forEach {
                    val fp = p(muted, 10.5f, bodyTf(false, false))
                    centered(lhEllipsize(fp, it, 499f), 297.5f, fy, fp); fy += 18f }
        }
        "sidebar" -> Unit // footer already in the sidebar
        "heritage", "centered" -> {
            line(g.left, g.footerTop + 6f, g.right, g.footerTop + 6f, primary, 1.2f)
            line(g.left, g.footerTop + 10f, g.right, g.footerTop + 10f, accent, 0.8f)
            if (data.footer.isNotBlank()) {
                val fp = p(muted, 10f, bodyTf(false, false))
                centered(lhEllipsize(fp, data.footer, g.right - g.left),
                    297.5f, g.footerTop + 30f, fp)
            }
        }
        else -> {
            line(g.left, g.footerTop + 8f, g.right, g.footerTop + 8f,
                lhBlend(ink, paper, 0.82f), 1f)
            val fp = p(muted, 10f, bodyTf(false, false))
            val foot = data.footer.ifBlank { contact }
            text(lhEllipsize(fp, foot, (g.right - g.left) * 0.72f),
                g.left, g.footerTop + 28f, fp)
            if (data.footer.isNotBlank() && data.website.isNotBlank())
                right(data.website, g.right, g.footerTop + 28f, fp)
        }
    }
    return bmp
}

// ---------- PdfBox PDF export (real text, embedded logo + font) ----------

private class LhPdfFont(val font: PDFont, val embedded: Boolean,
                        val serif: Boolean, val bold: Boolean, val italic: Boolean)

private fun lhType1(serif: Boolean, bold: Boolean, italic: Boolean): PDType1Font =
    when {
        serif && bold && italic -> PDType1Font.TIMES_BOLD_ITALIC
        serif && bold -> PDType1Font.TIMES_BOLD
        serif && italic -> PDType1Font.TIMES_ITALIC
        serif -> PDType1Font.TIMES_ROMAN
        bold && italic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
        bold -> PDType1Font.HELVETICA_BOLD
        italic -> PDType1Font.HELVETICA_OBLIQUE
        else -> PDType1Font.HELVETICA
    }

/**
 * Write the letterhead as an A4 PDF via PdfBox. Downloaded catalog fonts
 * are embedded (PDType0Font); otherwise Times/Helvetica by category.
 * The logo bitmap is embedded; long letters flow onto extra pages with
 * a small running header. Blocking — call on IO.
 */
fun writeLetterheadPdfFile(context: Context, data: LetterheadData,
                           style: LetterheadStyle, logo: Bitmap?,
                           strokes: List<List<Offset>>, sigMode: String): File {
    initPdfBox(context)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, letterheadFileBase(data.company) + ".pdf")
    val t = style.template; val g = lhGeom(t.layout)
    val primary = style.primary; val accent = style.accent
    val paper = style.paper; val ink = style.ink
    val muted = lhBlend(ink, paper, 0.42f)
    val onPrimary = letterheadOnColor(primary)
    val company = data.company.ifBlank { "Your Company" }
    val contact = letterheadContactLine(data)
    val addressOne = data.address.lines().map { it.trim() }
        .filter { it.isNotBlank() }.joinToString(", ")

    val doc = PDDocument()
    try {
        val fontCache = mutableMapOf<String, LhPdfFont>()
        fun font(fontId: String, bold: Boolean = false,
                 italic: Boolean = false): LhPdfFont {
            val key = "$fontId-$bold-$italic"
            fontCache[key]?.let { return it }
            val serif = lhIsSerif(fontId)
            val fileF = lhFontFile(context, fontId, bold, italic)
            val embedded = fileF?.let {
                runCatching { PDType0Font.load(doc, it) }.getOrNull() }
            val result = if (embedded != null)
                LhPdfFont(embedded, true, serif, bold, italic)
            else LhPdfFont(lhType1(serif, bold, italic), false, serif, bold, italic)
            fontCache[key] = result
            return result
        }
        fun head(b: Boolean = false, i: Boolean = false) = font(style.headingFontId, b, i)
        fun bodyF(b: Boolean = false, i: Boolean = false) = font(style.bodyFontId, b, i)
        fun width(f: LhPdfFont, size: Float, s: String): Float {
            val prepared = if (f.embedded) s else sanitizePdfText(s)
            return runCatching { f.font.getStringWidth(prepared) / 1000f * size }
                .getOrDefault(prepared.length * 0.52f * size)
        }
        fun fitSize(f: LhPdfFont, s: String, size: Float,
                    maxW: Float, minSize: Float): Float {
            var sz = size
            while (sz > minSize && width(f, sz, s) > maxW) sz -= 1f
            return sz
        }
        fun ellipsize(f: LhPdfFont, s: String, size: Float, maxW: Float): String {
            if (width(f, size, s) <= maxW) return s
            var v = s
            while (v.isNotEmpty() && width(f, size, "$v…") > maxW) v = v.dropLast(1)
            return v.trimEnd() + "…"
        }
        fun wrapPdf(s: String, f: LhPdfFont, size: Float,
                    maxW: Float): List<String> {
            val out = mutableListOf<String>()
            s.lines().forEach { raw ->
                if (raw.isBlank()) { out.add(""); return@forEach }
                var line = ""
                raw.trim().split(Regex("\\s+")).forEach { word ->
                    val trial = if (line.isEmpty()) word else "$line $word"
                    if (width(f, size, trial) <= maxW || line.isEmpty()) line = trial
                    else { out.add(line); line = word }
                }
                if (line.isNotEmpty()) out.add(line)
            }
            return out
        }

        val logoImage = logo?.let { bmp ->
            runCatching {
                if (bmp.hasAlpha()) LosslessFactory.createFromImage(doc, bmp)
                else JPEGFactory.createFromImage(doc, bmp, 0.9f)
            }.getOrNull()
        }

        // Drawing helpers in top-left A4 point coordinates.
        fun PDPageContentStream.fillRectTop(x: Float, y: Float,
                                            w: Float, h: Float, color: Int) {
            setNonStrokingColor(argbRed(color), argbGreen(color), argbBlue(color))
            addRect(x, 842f - y - h, w, h); fill()
        }
        fun PDPageContentStream.strokeRectTop(x: Float, y: Float, w: Float,
                                              h: Float, color: Int, lw: Float) {
            setStrokingColor(argbRed(color), argbGreen(color), argbBlue(color))
            setLineWidth(lw); addRect(x, 842f - y - h, w, h); stroke()
        }
        fun PDPageContentStream.lineTop(x1: Float, y1: Float, x2: Float,
                                        y2: Float, color: Int, lw: Float) {
            setStrokingColor(argbRed(color), argbGreen(color), argbBlue(color))
            setLineWidth(lw); moveTo(x1, 842f - y1); lineTo(x2, 842f - y2); stroke()
        }
        fun PDPageContentStream.circleTop(cx: Float, cy: Float,
                                          r: Float, color: Int) {
            val k = 0.5523f * r; val py = 842f - cy
            setNonStrokingColor(argbRed(color), argbGreen(color), argbBlue(color))
            moveTo(cx + r, py)
            curveTo(cx + r, py + k, cx + k, py + r, cx, py + r)
            curveTo(cx - k, py + r, cx - r, py + k, cx - r, py)
            curveTo(cx - r, py - k, cx - k, py - r, cx, py - r)
            curveTo(cx + k, py - r, cx + r, py - k, cx + r, py)
            closePath(); fill()
        }
        fun PDPageContentStream.triTop(points: List<Pair<Float, Float>>, color: Int) {
            setNonStrokingColor(argbRed(color), argbGreen(color), argbBlue(color))
            moveTo(points[0].first, 842f - points[0].second)
            points.drop(1).forEach { lineTo(it.first, 842f - it.second) }
            closePath(); fill()
        }
        fun PDPageContentStream.show(x: Float, yTop: Float, s: String,
                                     f: LhPdfFont, size: Float, color: Int) {
            if (s.isBlank()) return
            val prepared = if (f.embedded) s else sanitizePdfText(s)
            try {
                beginText()
                setFont(f.font, size)
                setNonStrokingColor(argbRed(color), argbGreen(color), argbBlue(color))
                setTextMatrix(Matrix.getTranslateInstance(x, 842f - yTop))
                showText(prepared)
                endText()
            } catch (_: Exception) {
                runCatching { endText() }
                // Glyph missing in the embedded font: built-in fallback.
                val fb = lhType1(f.serif, f.bold, f.italic)
                runCatching {
                    beginText(); setFont(fb, size)
                    setNonStrokingColor(argbRed(color), argbGreen(color), argbBlue(color))
                    setTextMatrix(Matrix.getTranslateInstance(x, 842f - yTop))
                    showText(sanitizePdfText(s)); endText()
                }
            }
        }
        fun PDPageContentStream.showCentered(cx: Float, y: Float, s: String,
                                             f: LhPdfFont, size: Float, color: Int) =
            show(cx - width(f, size, s) / 2, y, s, f, size, color)
        fun PDPageContentStream.showRight(x: Float, y: Float, s: String,
                                          f: LhPdfFont, size: Float, color: Int) =
            show(x - width(f, size, s), y, s, f, size, color)
        fun PDPageContentStream.wrapped(s: String, x: Float, y0: Float,
                                        maxW: Float, f: LhPdfFont, size: Float,
                                        color: Int, leading: Float,
                                        center: Boolean = false): Float {
            var y = y0
            wrapPdf(s, f, size, maxW).forEach { ln ->
                if (ln.isNotBlank()) {
                    if (center) showCentered(x + maxW / 2, y, ln, f, size, color)
                    else show(x, y, ln, f, size, color)
                }
                y += leading
            }
            return y
        }
        fun PDPageContentStream.logoBox(x: Float, y: Float, size: Float,
                                        circle: Boolean, bg: Int = primary,
                                        fg: Int = onPrimary) {
            if (logo != null && logoImage != null) {
                val s = min(size / logo.width, size / logo.height)
                val dw = logo.width * s; val dh = logo.height * s
                drawImage(logoImage, x + (size - dw) / 2,
                    842f - y - (size + dh) / 2, dw, dh)
            } else {
                if (circle) circleTop(x + size / 2, y + size / 2, size / 2, bg)
                else fillRectTop(x, y, size, size, bg)
                val initials = letterheadInitials(data.company)
                val sz = size * 0.38f
                showCentered(x + size / 2, y + size / 2 + sz * 0.35f,
                    initials, head(true), sz, fg)
            }
        }

        fun PDPageContentStream.header() {
            fillRectTop(0f, 0f, 595f, 842f, paper)
            when (t.layout) {
                "top-band" -> {
                    fillRectTop(0f, 0f, 595f, 118f, primary)
                    fillRectTop(0f, 118f, 595f, 4f, accent)
                    logoBox(475f, 23f, 72f, false, onPrimary, primary)
                    val sz = fitSize(head(true), company, 29f, 405f, 16f)
                    show(48f, 56f, company, head(true), sz, onPrimary)
                    if (data.tagline.isNotBlank())
                        show(48f, 78f, ellipsize(bodyF(i = true), data.tagline, 13f, 405f),
                            bodyF(i = true), 13f, lhBlend(onPrimary, primary, 0.25f))
                    val sub = listOf(addressOne, contact)
                        .filter { it.isNotBlank() }.joinToString("  ·  ")
                    if (sub.isNotBlank())
                        show(48f, 100f, ellipsize(bodyF(), sub, 10.5f, 405f),
                            bodyF(), 10.5f, lhBlend(onPrimary, primary, 0.35f))
                }
                "sidebar" -> {
                    fillRectTop(0f, 0f, 104f, 842f, primary)
                    fillRectTop(104f, 0f, 4f, 842f, accent)
                    logoBox(22f, 34f, 60f, true, accent, letterheadOnColor(accent))
                    var sy = 138f
                    listOf(data.address, data.phone, data.email, data.website)
                        .filter { it.isNotBlank() }.forEach { part ->
                            sy = wrapped(part, 16f, sy, 72f, bodyF(), 9.5f,
                                lhBlend(onPrimary, primary, 0.15f), 13f) + 8f }
                    if (data.footer.isNotBlank())
                        wrapped(data.footer, 16f, 742f, 72f, bodyF(), 8.5f,
                            lhBlend(onPrimary, primary, 0.4f), 12f)
                    val sz = fitSize(head(true), company, 27f, g.right - g.left, 15f)
                    show(g.left, 70f, company, head(true), sz, ink)
                    if (data.tagline.isNotBlank())
                        show(g.left, 94f,
                            ellipsize(bodyF(i = true), data.tagline, 13f, g.right - g.left),
                            bodyF(i = true), 13f, muted)
                    fillRectTop(g.left, 112f, 64f, 4f, accent)
                    lineTop(g.left, 128f, g.right, 128f, lhBlend(ink, paper, 0.82f), 1f)
                }
                "centered", "heritage" -> {
                    if (t.layout == "heritage") {
                        strokeRectTop(24f, 24f, 547f, 794f, primary, 1.6f)
                        strokeRectTop(31f, 31f, 533f, 780f, accent, 0.8f)
                    }
                    logoBox(262f, 34f, 70f, true)
                    val sz = fitSize(head(true), company, 30f, 467f, 16f)
                    showCentered(297.5f, 138f, company, head(true), sz, primary)
                    var y = 138f
                    if (data.tagline.isNotBlank()) {
                        y += 22f
                        showCentered(297.5f, y,
                            ellipsize(bodyF(i = true), data.tagline, 12.5f, 467f),
                            bodyF(i = true), 12.5f, muted)
                    }
                    val sub = listOf(addressOne, contact)
                        .filter { it.isNotBlank() }.joinToString("  ·  ")
                    if (sub.isNotBlank()) {
                        y += 19f
                        showCentered(297.5f, y, ellipsize(bodyF(), sub, 10.5f, 467f),
                            bodyF(), 10.5f, muted)
                    }
                    val ry = max(y + 16f, g.headerBottom - 14f)
                    lineTop(g.left, ry, 272f, ry, primary, 1.6f)
                    lineTop(323f, ry, g.right, ry, primary, 1.6f)
                    triTop(listOf(297.5f to ry - 7f, 305f to ry,
                        297.5f to ry + 7f, 290f to ry), accent)
                    lineTop(g.left, ry + 5f, g.right, ry + 5f, accent, 0.8f)
                }
                "minimal" -> {
                    var x = 48f
                    if (logo != null) { logoBox(48f, 36f, 46f, false); x = 110f }
                    val upper = company.uppercase()
                    val sz = fitSize(head(true), upper, 19f, 300f, 12f)
                    show(x, 62f, upper, head(true), sz, ink)
                    if (data.tagline.isNotBlank())
                        show(x, 82f, ellipsize(bodyF(), data.tagline, 11.5f, 300f),
                            bodyF(), 11.5f, muted)
                    var ry = 52f
                    listOf(addressOne, contact).filter { it.isNotBlank() }.forEach {
                        showRight(547f, ry, ellipsize(bodyF(), it, 10.5f, 230f),
                            bodyF(), 10.5f, muted); ry += 16f }
                    lineTop(48f, 102f, 547f, 102f, lhBlend(ink, paper, 0.8f), 1f)
                }
                "split" -> {
                    logoBox(48f, 38f, 62f, false)
                    val sz = fitSize(head(true), company, 26f, 270f, 15f)
                    show(126f, 66f, company, head(true), sz, ink)
                    if (data.tagline.isNotBlank())
                        show(126f, 88f,
                            ellipsize(bodyF(i = true), data.tagline, 12.5f, 270f),
                            bodyF(i = true), 12.5f, primary)
                    var ry = 50f
                    listOf(data.address, data.phone, data.email, data.website)
                        .filter { it.isNotBlank() }.forEach { part ->
                            part.lines().forEach { ln ->
                                showRight(547f, ry,
                                    ellipsize(bodyF(), ln.trim(), 10.5f, 170f),
                                    bodyF(), 10.5f, muted); ry += 15f } }
                    fillRectTop(48f, 122f, 499f, 3.5f, primary)
                    fillRectTop(48f, 129f, 499f, 1f, accent)
                }
                "monogram" -> {
                    logoBox(48f, 36f, 88f, true)
                    val sz = fitSize(head(true), company, 29f, 390f, 16f)
                    show(156f, 72f, company, head(true), sz, primary)
                    var y = 72f
                    if (data.tagline.isNotBlank()) {
                        y += 24f
                        show(156f, y,
                            ellipsize(bodyF(i = true), data.tagline, 13f, 390f),
                            bodyF(i = true), 13f, muted)
                    }
                    val sub = listOf(addressOne, contact)
                        .filter { it.isNotBlank() }.joinToString("  ·  ")
                    if (sub.isNotBlank()) {
                        y += 20f
                        show(156f, y, ellipsize(bodyF(), sub, 10.5f, 390f),
                            bodyF(), 10.5f, muted)
                    }
                    fillRectTop(156f, 132f, 72f, 4f, accent)
                    lineTop(48f, 148f, 547f, 148f, lhBlend(ink, paper, 0.85f), 1f)
                }
                "bottom-contact" -> {
                    if (logo != null) logoBox(483f, 34f, 64f, false)
                    val sz = fitSize(head(true), company, 30f, 415f, 16f)
                    show(48f, 68f, company, head(true), sz, ink)
                    if (data.tagline.isNotBlank())
                        show(48f, 92f,
                            ellipsize(bodyF(i = true), data.tagline, 13f, 415f),
                            bodyF(i = true), 13f, muted)
                    fillRectTop(48f, 104f, 56f, 4f, accent)
                }
                "frame" -> {
                    strokeRectTop(22f, 22f, 551f, 798f, primary, 2.5f)
                    logoBox(64f, 46f, 62f, false)
                    val sz = fitSize(head(true), company, 27f, 300f, 15f)
                    show(142f, 76f, company, head(true), sz, ink)
                    if (data.tagline.isNotBlank()) {
                        val tw = min(width(bodyF(true), 11.5f, data.tagline) + 24f, 300f)
                        fillRectTop(142f, 88f, tw, 24f, accent)
                        show(154f, 104f,
                            ellipsize(bodyF(true), data.tagline, 11.5f, tw - 24f),
                            bodyF(true), 11.5f, letterheadOnColor(accent))
                    }
                    var ry = 62f
                    listOf(addressOne, data.phone, data.email, data.website)
                        .filter { it.isNotBlank() }.forEach {
                            showRight(531f, ry, ellipsize(bodyF(), it, 10.5f, 170f),
                                bodyF(), 10.5f, muted); ry += 16f }
                    lineTop(64f, 132f, 531f, 132f, lhBlend(ink, paper, 0.85f), 1f)
                }
                "corner" -> {
                    triTop(listOf(430f to 0f, 595f to 0f, 595f to 120f), primary)
                    triTop(listOf(500f to 0f, 595f to 0f, 595f to 66f), accent)
                    triTop(listOf(0f to 842f, 0f to 752f, 120f to 842f), accent)
                    logoBox(48f, 40f, 62f, false)
                    val sz = fitSize(head(true), company, 27f, 300f, 15f)
                    show(126f, 70f, company, head(true), sz, ink)
                    if (data.tagline.isNotBlank())
                        show(126f, 93f,
                            ellipsize(bodyF(i = true), data.tagline, 12.5f, 300f),
                            bodyF(i = true), 12.5f, primary)
                    val sub = listOf(addressOne, contact)
                        .filter { it.isNotBlank() }.joinToString("  ·  ")
                    if (sub.isNotBlank())
                        show(48f, 128f, ellipsize(bodyF(), sub, 10.5f, 430f),
                            bodyF(), 10.5f, muted)
                    fillRectTop(48f, 140f, 499f, 2.5f, primary)
                }
                else -> { // classic, footer-band
                    fillRectTop(0f, 0f, 595f, 10f, primary)
                    fillRectTop(0f, 10f, 150f, 4f, accent)
                    logoBox(48f, 38f, 64f, false)
                    val sz = fitSize(head(true), company, 27f, 300f, 15f)
                    show(128f, 68f, company, head(true), sz, ink)
                    if (data.tagline.isNotBlank())
                        show(128f, 91f,
                            ellipsize(bodyF(i = true), data.tagline, 12.5f, 300f),
                            bodyF(i = true), 12.5f, muted)
                    var ry = 56f
                    listOf(addressOne, data.phone, data.email, data.website)
                        .filter { it.isNotBlank() }.forEach {
                            showRight(547f, ry, ellipsize(bodyF(), it, 10.5f, 175f),
                                bodyF(), 10.5f, muted); ry += 16f }
                    lineTop(48f, 126f, 547f, 126f, primary, 1.6f)
                    fillRectTop(48f, 126f, 76f, 3.5f, accent)
                }
            }
        }

        fun PDPageContentStream.footer() {
            when (t.layout) {
                "footer-band" -> {
                    fillRectTop(0f, 790f, 595f, 52f, primary)
                    fillRectTop(0f, 786f, 595f, 4f, accent)
                    showCentered(297.5f, 812f,
                        ellipsize(bodyF(), data.footer.ifBlank { contact }, 10.5f, 499f),
                        bodyF(), 10.5f, onPrimary)
                    if (data.footer.isNotBlank() && contact.isNotBlank())
                        showCentered(297.5f, 829f,
                            ellipsize(bodyF(), contact, 9.5f, 499f), bodyF(), 9.5f,
                            lhBlend(onPrimary, primary, 0.35f))
                }
                "bottom-contact" -> {
                    lineTop(48f, 740f, 547f, 740f, accent, 1.6f)
                    var fy = 762f
                    listOf(contact, addressOne, data.footer)
                        .filter { it.isNotBlank() }.forEach {
                            showCentered(297.5f, fy,
                                ellipsize(bodyF(), it, 10.5f, 499f),
                                bodyF(), 10.5f, muted); fy += 18f }
                }
                "sidebar" -> Unit
                "heritage", "centered" -> {
                    lineTop(g.left, g.footerTop + 6f, g.right, g.footerTop + 6f, primary, 1.2f)
                    lineTop(g.left, g.footerTop + 10f, g.right, g.footerTop + 10f, accent, 0.8f)
                    if (data.footer.isNotBlank())
                        showCentered(297.5f, g.footerTop + 30f,
                            ellipsize(bodyF(), data.footer, 10f, g.right - g.left),
                            bodyF(), 10f, muted)
                }
                else -> {
                    lineTop(g.left, g.footerTop + 8f, g.right, g.footerTop + 8f,
                        lhBlend(ink, paper, 0.82f), 1f)
                    show(g.left, g.footerTop + 28f,
                        ellipsize(bodyF(), data.footer.ifBlank { contact }, 10f,
                            (g.right - g.left) * 0.72f), bodyF(), 10f, muted)
                    if (data.footer.isNotBlank() && data.website.isNotBlank())
                        showRight(g.right, g.footerTop + 28f, data.website,
                            bodyF(), 10f, muted)
                }
            }
        }

        fun PDPageContentStream.runningHeader(pageNo: Int) {
            fillRectTop(0f, 0f, 595f, 842f, paper)
            if (t.layout == "sidebar") {
                fillRectTop(0f, 0f, 104f, 842f, primary)
                fillRectTop(104f, 0f, 4f, 842f, accent)
            }
            if (t.layout == "frame") strokeRectTop(22f, 22f, 551f, 798f, primary, 2.5f)
            if (t.layout == "heritage") {
                strokeRectTop(24f, 24f, 547f, 794f, primary, 1.6f)
                strokeRectTop(31f, 31f, 533f, 780f, accent, 0.8f)
            }
            val sz = fitSize(head(true), company, 15f, 340f, 11f)
            show(g.left, 62f, company, head(true), sz, ink)
            showRight(g.right, 62f, "Page $pageNo", bodyF(), 10f, muted)
            lineTop(g.left, 74f, g.right, 74f, accent, 1.6f)
        }

        // ---- Flow lines + pagination ----
        class LhLine(val text: String, val f: LhPdfFont, val size: Float,
                          val color: Int, val leading: Float,
                          val right: Boolean = false, val spaceBefore: Float = 0f)
        val lines = mutableListOf<LhLine>()
        if (data.dateText.isNotBlank())
            lines += LhLine(data.dateText, bodyF(), 10.5f, muted, 24f, right = true)
        if (data.recipient.isNotBlank()) {
            wrapPdf(data.recipient, bodyF(), 11.5f, g.right - g.left).forEach {
                lines += LhLine(it, bodyF(), 11.5f, ink, 16f) }
            lines += LhLine("", bodyF(), 11.5f, ink, 10f)
        }
        if (data.subject.isNotBlank()) {
            wrapPdf("Subject: " + data.subject, bodyF(true), 12f,
                g.right - g.left).forEach {
                lines += LhLine(it, bodyF(true), 12f, ink, 17f) }
            lines += LhLine("", bodyF(), 11.5f, ink, 12f)
        }
        if (data.body.isNotBlank())
            wrapPdf(data.body, bodyF(), 11.5f, g.right - g.left).forEach {
                lines += LhLine(it, bodyF(), 11.5f, ink, 17.5f) }

        val needSig = sigMode != "None" || data.signerName.isNotBlank()
        var pageNo = 0
        var cs: PDPageContentStream? = null
        var y = 0f
        fun newPage() {
            cs?.let { it.footer(); it.close() }
            pageNo++
            val page = PDPage(PDRectangle.A4); doc.addPage(page)
            val stream = PDPageContentStream(doc, page)
            cs = stream
            if (pageNo == 1) { stream.header(); y = g.headerBottom + 8f }
            else { stream.runningHeader(pageNo); y = 104f }
        }
        newPage()
        for (ln in lines) {
            if (y + ln.spaceBefore > g.footerTop - 4f) newPage()
            y += ln.spaceBefore
            val stream = cs!!
            if (ln.text.isNotBlank()) {
                if (ln.right) stream.showRight(g.right, y, ln.text, ln.f, ln.size, ln.color)
                else stream.show(g.left, y, ln.text, ln.f, ln.size, ln.color)
            }
            y += ln.leading
        }
        if (needSig) {
            val sigH = 54f
            var sigTop = if (data.body.isBlank() && pageNo == 1)
                max(y + 30f, 600f) else y + 26f
            if (sigTop + sigH + 46f > g.footerTop) {
                newPage(); sigTop = y + 10f
            }
            val stream = cs!!
            val sigX = g.left; val sigW = 210f
            when (sigMode) {
                "Draw" -> strokes.filter { it.size >= 2 }.forEach { stroke ->
                    stream.setStrokingColor(argbRed(ink), argbGreen(ink), argbBlue(ink))
                    stream.setLineWidth(2f)
                    stream.moveTo(sigX + stroke.first().x * sigW,
                        842f - (sigTop + stroke.first().y * sigH))
                    stroke.drop(1).forEach {
                        stream.lineTo(sigX + it.x * sigW,
                            842f - (sigTop + it.y * sigH)) }
                    stream.stroke()
                }
                "Typed" -> if (data.typedSignature.isNotBlank()) {
                    val sf = font(style.signatureFontId)
                    val sz = fitSize(sf, data.typedSignature, 30f, sigW, 16f)
                    stream.show(sigX + 4f, sigTop + 40f,
                        data.typedSignature, sf, sz, ink)
                }
            }
            stream.lineTop(sigX, sigTop + sigH + 6f, sigX + sigW,
                sigTop + sigH + 6f, lhBlend(ink, paper, 0.55f), 1f)
            var ny = sigTop + sigH + 24f
            if (data.signerName.isNotBlank()) {
                stream.show(sigX, ny, data.signerName, bodyF(true), 12f, ink)
                ny += 16f
            }
            if (data.signerTitle.isNotBlank())
                stream.show(sigX, ny, data.signerTitle, bodyF(), 10.5f, muted)
        }
        cs?.let { it.footer(); it.close() }
        FileOutputStream(file).use { doc.save(it) }
        return file
    } finally {
        doc.close()
    }
}

// ---------- Screen ----------

@Composable
fun LetterheadMakerScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                          back: () -> Unit, goWorkspace: (() -> Unit)? = null,
                          toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Initial values from the business profile / brand (editable after).
    val initial = remember {
        val profile = d.businessProfile
        val (phone, email, website) = parseLetterheadContact(profile.contact)
        LetterheadData(
            company = profile.name.ifBlank {
                d.activeBrand.name.takeIf { it != "My Brand" } ?: "" },
            address = profile.address, phone = phone, email = email,
            website = website, dateText = LocalDate.now().toString())
    }
    var company by remember { mutableStateOf(initial.company) }
    var tagline by remember { mutableStateOf("") }
    var address by remember { mutableStateOf(initial.address) }
    var phone by remember { mutableStateOf(initial.phone) }
    var email by remember { mutableStateOf(initial.email) }
    var website by remember { mutableStateOf(initial.website) }
    var dateText by remember { mutableStateOf(initial.dateText) }
    var recipient by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var signerName by remember { mutableStateOf("") }
    var signerTitle by remember { mutableStateOf("") }
    var typedSignature by remember { mutableStateOf("") }
    var footer by remember { mutableStateOf("") }

    var templateId by remember { mutableStateOf(LETTERHEAD_TEMPLATES.first().id) }
    val template = letterheadTemplateById(templateId)
    var primaryHex by remember { mutableStateOf(template.primaryHex) }
    var accentHex by remember { mutableStateOf(template.accentHex) }
    var paperHex by remember { mutableStateOf(template.paperHex) }
    var inkHex by remember { mutableStateOf(template.inkHex) }
    var headingFontId by remember { mutableStateOf(template.headingFontId) }
    var bodyFontId by remember { mutableStateOf(template.bodyFontId) }
    var signatureFontId by remember { mutableStateOf("dancing-script") }

    var logoUri by remember { mutableStateOf(d.businessProfile.logoUri) }
    var logo by remember { mutableStateOf<Bitmap?>(null) }
    var sigMode by remember { mutableStateOf("Typed") } // Draw | Typed | None
    var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var demoPreview by remember { mutableStateOf(false) }
    var previewTpl by remember { mutableStateOf<LetterheadTemplate?>(null) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var downloadingFont by remember { mutableStateOf<String?>(null) }
    var fontRefresh by remember { mutableStateOf(0) }
    val composeFamilies = remember { mutableStateMapOf<String, FontFamily?>() }

    val pickLogo = rememberImagePicker { uri -> logoUri = uri.toString() }
    LaunchedEffect(logoUri) {
        logo = if (logoUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeScaled(context, Uri.parse(logoUri), 1024) }
        if (logoUri.isNotBlank() && logo == null)
            toast("Could not read that logo image")
    }

    val data = LetterheadData(company, tagline, address, phone, email, website,
        dateText, recipient, subject, body, signerName, signerTitle,
        typedSignature, footer)
    val style = LetterheadStyle(template,
        parseLetterheadHex(primaryHex) ?: 0xFF111111.toInt(),
        parseLetterheadHex(accentHex) ?: 0xFF111111.toInt(),
        parseLetterheadHex(paperHex) ?: 0xFFFFFFFF.toInt(),
        parseLetterheadHex(inkHex) ?: 0xFF111111.toInt(),
        headingFontId, bodyFontId, signatureFontId)
    val demo = remember { letterheadDemoData() }

    fun loadData(v: LetterheadData) {
        company = v.company; tagline = v.tagline; address = v.address
        phone = v.phone; email = v.email; website = v.website
        dateText = v.dateText; recipient = v.recipient; subject = v.subject
        body = v.body; signerName = v.signerName; signerTitle = v.signerTitle
        typedSignature = v.typedSignature; footer = v.footer
    }
    fun useTemplate(t: LetterheadTemplate) {
        templateId = t.id
        primaryHex = t.primaryHex; accentHex = t.accentHex
        paperHex = t.paperHex; inkHex = t.inkHex
        headingFontId = t.headingFontId; bodyFontId = t.bodyFontId
    }
    fun loadDemo() {
        loadData(demo); sigMode = "Typed"; strokes = emptyList()
        editingId = null; demoPreview = false
        toast("Demo data loaded — replace every detail with yours")
    }

    // ---- Fonts ----
    fun composeFamily(entry: PdfFontEntry): FontFamily {
        if (!composeFamilies.containsKey(entry.id))
            composeFamilies[entry.id] = letterheadComposeFamily(context, entry)
        return composeFamilies[entry.id] ?: letterheadFallbackFamily(entry)
    }
    fun fontDownloaded(entry: PdfFontEntry): Boolean =
        entry.id == "plus-jakarta-sans" || isPdfFontDownloaded(context, entry)
    fun ensureFont(entry: PdfFontEntry) {
        if (fontDownloaded(entry)) { composeFamily(entry); return }
        if (downloadingFont != null) return
        downloadingFont = entry.id
        scope.launch {
            try {
                withContext(Dispatchers.IO) { downloadPdfFont(context, entry) { } }
                composeFamilies.remove(entry.id)
                fontRefresh++
                toast("${entry.family} downloaded — embedded in exports")
            } catch (e: Exception) {
                toast(e.message ?: "Font download failed — fallback font is used")
            }
            downloadingFont = null
        }
    }

    // ---- Export / Assets (DesignMakers pattern) ----
    fun origin(suffix: String = ""): String =
        "letterhead-$templateId-${data.hashCode()}-$primaryHex$accentHex" +
            "$paperHex$inkHex-$headingFontId-$bodyFontId-$signatureFontId-" +
            "${logoUri.hashCode()}-$sigMode-${encodeLetterheadStrokes(strokes).hashCode()}$suffix"
    suspend fun autoSavePng(bmp: Bitmap) {
        val uri = withContext(Dispatchers.IO) {
            writeAssetBitmap(context, bmp, "letterhead") }
        update { it.copy(assets = upsertAssets(it.assets, listOf(newAsset(
            "Letterhead — ${company.ifBlank { template.name }}", uri,
            "Letterhead Maker", "design", originId = origin(),
            width = bmp.width, height = bmp.height)))) }
    }
    suspend fun autoSavePdf(file: File) {
        val uri = withContext(Dispatchers.IO) {
            copyFileToAssets(context, file, "letterhead-pdf") }
        update { it.copy(assets = upsertAssets(it.assets, listOf(newAsset(
            "Letterhead PDF — ${company.ifBlank { template.name }}", uri,
            "Letterhead Maker", "pdf", originId = origin("-pdf"))))) }
    }
    fun fullBitmap(): Bitmap = renderLetterheadBitmap(
        context, data, style, logo, strokes, sigMode, 2.5f)
    fun exportPng(share: Boolean) {
        if (busy) return; busy = true
        scope.launch {
            try {
                val bmp = withContext(Dispatchers.Default) { fullBitmap() }
                if (share) {
                    val file = withContext(Dispatchers.IO) {
                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                        File(dir, letterheadFileBase(company) + ".png").also { f ->
                            FileOutputStream(f).use { out ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, out) } }
                    }
                    autoSavePng(bmp)
                    shareFile(context, file, "image/png", "Share letterhead")
                } else {
                    val ok = withContext(Dispatchers.IO) {
                        savePngToGallery(context, bmp,
                            letterheadFileBase(company) + "-" +
                                System.currentTimeMillis() + ".png") }
                    autoSavePng(bmp)
                    toast(if (ok) "PNG saved to Pictures/DigitalRoom + Assets"
                          else "Gallery save failed — kept in Assets")
                }
            } catch (e: Exception) { toast("PNG failed: ${e.message}") }
            busy = false
        }
    }
    fun exportPdf(share: Boolean) {
        if (busy) return; busy = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    writeLetterheadPdfFile(context, data, style, logo, strokes, sigMode) }
                if (share) {
                    autoSavePdf(file)
                    shareFile(context, file, "application/pdf", "Share letterhead")
                } else {
                    val ok = withContext(Dispatchers.IO) {
                        saveFileToDownloads091(context, file, "application/pdf") }
                    autoSavePdf(file)
                    toast(if (ok) "PDF saved to Downloads/DigitalRoom + Assets"
                          else "PDF kept in Assets (Downloads save failed)")
                }
            } catch (e: Exception) { toast("PDF failed: ${e.message}") }
            busy = false
        }
    }

    // ---- Drafts (BusinessDoc type "letterhead") ----
    fun saveDraft() {
        val def = docTypeById("letterhead")
        val existing = d.businessDocs.firstOrNull { it.id == editingId }
        val doc = BusinessDoc(
            id = editingId ?: newId(), type = "letterhead",
            title = "Letterhead Maker",
            number = existing?.number?.ifBlank { null }
                ?: def?.let { nextDocNumber(d, it) } ?: "LH-001",
            party = company.trim(), dateText = dateText.trim(),
            fields = mapOf(
                "company" to company, "tagline" to tagline, "address" to address,
                "phone" to phone, "email" to email, "website" to website,
                "recipient" to recipient, "subject" to subject,
                "signerName" to signerName, "signerTitle" to signerTitle,
                "typedSignature" to typedSignature, "footer" to footer,
                "templateId" to templateId, "primaryHex" to primaryHex,
                "accentHex" to accentHex, "paperHex" to paperHex,
                "inkHex" to inkHex, "headingFontId" to headingFontId,
                "bodyFontId" to bodyFontId, "signatureFontId" to signatureFontId,
                "sigMode" to sigMode, "logoUri" to logoUri,
                "strokes" to encodeLetterheadStrokes(strokes),
                // Legacy keys so older builds still render something sane.
                "contact" to listOf(address, letterheadContactLine(data))
                    .filter { it.isNotBlank() }.joinToString("\n"),
                "letter" to body),
            body = body, createdAt = existing?.createdAt?.takeIf { it > 0 }
                ?: System.currentTimeMillis())
        saveBusinessDoc(update, doc)
        editingId = doc.id
        toast("Letterhead draft ${doc.number} saved")
    }
    fun loadDraft(doc: BusinessDoc) {
        val f = doc.fields
        loadData(LetterheadData(
            company = f["company"] ?: doc.party, tagline = f["tagline"] ?: "",
            address = f["address"] ?: "", phone = f["phone"] ?: "",
            email = f["email"] ?: "", website = f["website"] ?: "",
            dateText = doc.dateText, recipient = f["recipient"] ?: "",
            subject = f["subject"] ?: "", body = doc.body,
            signerName = f["signerName"] ?: "",
            signerTitle = f["signerTitle"] ?: "",
            typedSignature = f["typedSignature"] ?: "",
            footer = f["footer"] ?: ""))
        val t = letterheadTemplateById(f["templateId"] ?: "")
        templateId = t.id
        primaryHex = f["primaryHex"] ?: t.primaryHex
        accentHex = f["accentHex"] ?: t.accentHex
        paperHex = f["paperHex"] ?: t.paperHex
        inkHex = f["inkHex"] ?: t.inkHex
        headingFontId = f["headingFontId"] ?: t.headingFontId
        bodyFontId = f["bodyFontId"] ?: t.bodyFontId
        signatureFontId = f["signatureFontId"] ?: "dancing-script"
        sigMode = f["sigMode"] ?: "Typed"
        logoUri = f["logoUri"] ?: ""
        strokes = decodeLetterheadStrokes(f["strokes"] ?: "")
        editingId = doc.id; demoPreview = false
        toast("Draft ${doc.number} loaded")
    }
    val savedDrafts = d.businessDocs.filter { it.type == "letterhead" }

    Screen("Letterhead Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("letterhead-maker"),
            modifier = Modifier.fillMaxSize()) {
            item(key = "lh-header", contentType = "header") {
                Text("Premium A4 letterhead — 12 templates, your logo, colours " +
                    "and fonts, letter + signature, PDF/PNG export. Everything " +
                    "is editable; exports also save to Assets.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Demo data preview", fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp, color = Ink)
                        Text(if (demoPreview)
                                "Preview shows sample data — your fields are untouched"
                            else "Preview shows your details",
                            color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = demoPreview,
                        onCheckedChange = { demoPreview = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White, checkedTrackColor = Ink,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Hairline,
                            uncheckedBorderColor = Hairline))
                }
                Spacer(Modifier.height(10.dp))
                val preview by produceState<Bitmap?>(null, data, style, logo,
                    strokes, sigMode, demoPreview, fontRefresh) {
                    value = withContext(Dispatchers.Default) {
                        if (demoPreview) renderLetterheadBitmap(context, demo,
                            style, null, emptyList(), "Typed", 0.85f)
                        else renderLetterheadBitmap(context, data, style, logo,
                            strokes, sigMode, 0.85f)
                    }
                }
                preview?.let {
                    Image(it.asImageBitmap(), "Letterhead preview",
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                            .clickable { previewTpl = template },
                        contentScale = ContentScale.FillWidth)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Fullscreen preview", Modifier.weight(1f)) {
                        previewTpl = template }
                    PillButton("Use demo data", Modifier.weight(1f), dark = false) {
                        loadDemo() }
                }
                SectionLabel("Templates — tap for fullscreen preview")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(LETTERHEAD_TEMPLATES, key = { it.id },
                        contentType = { "lhTemplate" }) { t ->
                        val thumb by produceState<Bitmap?>(null, t.id, fontRefresh) {
                            value = withContext(Dispatchers.Default) {
                                renderLetterheadBitmap(context, demo,
                                    LetterheadStyle.of(t), null,
                                    emptyList(), "Typed", 0.16f) }
                        }
                        Column(Modifier.width(104.dp).clip(RoundedCornerShape(14.dp))
                            .background(Card)
                            .border(if (t.id == templateId) 2.dp else 1.dp,
                                if (t.id == templateId) Ink else Hairline,
                                RoundedCornerShape(14.dp))
                            .clickable { previewTpl = t }.padding(6.dp)) {
                            thumb?.let {
                                Image(it.asImageBitmap(), t.name,
                                    Modifier.fillMaxWidth().height(118.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop)
                            }
                            Text(t.name, fontSize = 11.sp, color = Ink,
                                fontWeight = FontWeight.SemiBold, maxLines = 1,
                                modifier = Modifier.padding(top = 6.dp))
                            Text(t.category, fontSize = 10.sp, color = Muted,
                                maxLines = 1)
                        }
                    }
                }
                Text(template.blurb, color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp))
            }

            item(key = "lh-company", contentType = "section") {
                SectionLabel("Company details")
                Field(company, { company = it }, "Company / your name")
                Spacer(Modifier.height(10.dp))
                FixWithAiField(tagline, { tagline = it }, "Tagline (optional)",
                    d, toast, goWorkspace = goWorkspace,
                    contextHint = "Letterhead tagline")
                Spacer(Modifier.height(10.dp))
                Field(address, { address = it }, "Address",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { Field(phone, { phone = it }, "Phone") }
                    Box(Modifier.weight(1f)) { Field(email, { email = it }, "Email") }
                }
                Spacer(Modifier.height(10.dp))
                Field(website, { website = it }, "Website")
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (logo != null) Image(logo!!.asImageBitmap(), "Logo",
                        Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Hairline, RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit)
                    Column(Modifier.weight(1f)) {
                        Text(if (logoUri.isBlank()) "No logo — monogram initials are used"
                            else "Logo imported", color = Ink, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("PNG with transparency looks best.",
                            color = Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (logoUri.isBlank()) "Import logo" else "Change logo",
                        Modifier.weight(1f), dark = false) { pickLogo() }
                    if (logoUri.isNotBlank())
                        PillButton("Remove logo", Modifier.weight(1f), dark = false) {
                            logoUri = "" }
                }
            }

            item(key = "lh-colours", contentType = "section") {
                SectionLabel("Colours")
                var colorTarget by remember { mutableStateOf("Primary") }
                val currentHex = when (colorTarget) {
                    "Accent" -> accentHex; "Paper" -> paperHex
                    "Text" -> inkHex; else -> primaryHex
                }
                var hexText by remember { mutableStateOf(currentHex) }
                LaunchedEffect(colorTarget, templateId) { hexText = currentHex }
                fun setColor(hex: String) {
                    when (colorTarget) {
                        "Accent" -> accentHex = hex; "Paper" -> paperHex = hex
                        "Text" -> inkHex = hex; else -> primaryHex = hex
                    }
                    hexText = hex
                }
                ChipRow(listOf("Primary", "Accent", "Paper", "Text"),
                    colorTarget) { colorTarget = it }
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LETTERHEAD_PALETTE, key = { "lh-pal-" + it.second },
                        contentType = { "lhSwatch" }) { (name, hex) ->
                        val selected = currentHex.equals(hex, true)
                        Box(Modifier.size(38.dp).clip(CircleShape)
                            .background(Color(parseLetterheadHex(hex)
                                ?: 0xFF111111.toInt()))
                            .border(if (selected) 3.dp else 1.dp,
                                if (selected) Ink else Hairline, CircleShape)
                            .clickable { setColor(hex) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1.4f)) {
                        Field(hexText, { hexText = it },
                            "$colorTarget hex (e.g. #1E3A8A)") }
                    PillButton("Apply hex", Modifier.weight(1f), dark = false) {
                        val parsed = parseLetterheadHex(hexText)
                        if (parsed == null)
                            toast("Invalid hex — use #RGB, #RRGGBB or #AARRGGBB")
                        else setColor(letterheadHex(parsed))
                    }
                }
                Text("Primary $primaryHex · Accent $accentHex · " +
                    "Paper $paperHex · Text $inkHex",
                    color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp))
            }

            item(key = "lh-fonts", contentType = "section") {
                SectionLabel("Fonts")
                var fontTarget by remember { mutableStateOf("Heading") }
                var fontCategory by remember { mutableStateOf("All") }
                var fontSearch by remember { mutableStateOf("") }
                val selectedFontId = when (fontTarget) {
                    "Body" -> bodyFontId; "Signature" -> signatureFontId
                    else -> headingFontId
                }
                fun setFont(id: String) {
                    when (fontTarget) {
                        "Body" -> bodyFontId = id
                        "Signature" -> signatureFontId = id
                        else -> headingFontId = id
                    }
                }
                ChipRow(listOf("Heading", "Body", "Signature"),
                    fontTarget) { fontTarget = it }
                Spacer(Modifier.height(10.dp))
                Field(fontSearch, { fontSearch = it }, "Search fonts")
                Spacer(Modifier.height(10.dp))
                ChipRow(listOf("All") + PDF_FONT_CATEGORIES,
                    fontCategory) { fontCategory = it }
                Spacer(Modifier.height(10.dp))
                val fonts = PDF_FONT_CATALOG.filter {
                    (fontCategory == "All" || it.category == fontCategory) &&
                        (fontSearch.isBlank() ||
                            it.family.contains(fontSearch.trim(), true))
                }
                if (fonts.isEmpty()) Text("No fonts match that search.",
                    color = Muted, fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(fonts, key = { "lh-font-" + it.id },
                        contentType = { "lhFont" }) { entry ->
                        val selected = entry.id == selectedFontId
                        val downloaded = fontDownloaded(entry)
                        Column(Modifier.width(148.dp)
                            .clip(RoundedCornerShape(14.dp)).background(Card)
                            .border(if (selected) 2.dp else 1.dp,
                                if (selected) Ink else Hairline,
                                RoundedCornerShape(14.dp))
                            .clickable {
                                setFont(entry.id); ensureFont(entry) }
                            .padding(12.dp)) {
                            Text(entry.family, color = Ink, fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1,
                                fontFamily = composeFamily(entry))
                            Text("AaBbCc 123", color = Muted, fontSize = 13.sp,
                                maxLines = 1, fontFamily = composeFamily(entry))
                            Text(entry.category + " · " + when {
                                downloadingFont == entry.id -> "Downloading…"
                                entry.id == "plus-jakarta-sans" -> "Bundled"
                                downloaded -> "Downloaded"
                                else -> "Tap to download"
                            }, color = Muted, fontSize = 11.sp, maxLines = 1,
                                modifier = Modifier.padding(top = 6.dp))
                            if (selected) Text("Selected for $fontTarget",
                                color = Ink, fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                val selEntry = pdfFontById(selectedFontId)
                if (selEntry != null) Text(
                    "$fontTarget font: ${selEntry.family} (${selEntry.category}) — " +
                        if (fontDownloaded(selEntry))
                            "embedded in PDF, used in PNG."
                        else "not downloaded yet; a " +
                            (if (selEntry.category == "Serif") "serif" else "sans") +
                            " fallback is used until you tap it to download.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 8.dp))
            }

            item(key = "lh-letter", contentType = "section") {
                SectionLabel("Letter")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        Field(dateText, { dateText = it }, "Date") }
                }
                Spacer(Modifier.height(10.dp))
                Field(recipient, { recipient = it },
                    "Recipient (name / address, optional)",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                FixWithAiField(subject, { subject = it }, "Subject (optional)",
                    d, toast, goWorkspace = goWorkspace,
                    contextHint = "Letterhead letter subject")
                Spacer(Modifier.height(10.dp))
                FixWithAiField(body, { body = it },
                    "Letter body (blank = blank letterhead)",
                    d, toast, goWorkspace = goWorkspace,
                    singleLine = false, minLines = 8,
                    contextHint = "Letter on company letterhead")
                Text("Long letters flow onto extra PDF pages with a running " +
                    "header. PNG exports the first page.",
                    color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp))
            }

            item(key = "lh-signature", contentType = "section") {
                SectionLabel("Signature")
                ChipRow(listOf("Draw", "Typed", "None"), sigMode) { sigMode = it }
                Spacer(Modifier.height(12.dp))
                if (sigMode == "Draw") {
                    Box(Modifier.fillMaxWidth().height(150.dp)
                        .clip(RoundedCornerShape(16.dp)).background(Soft)
                        .border(1.dp, Hairline, RoundedCornerShape(16.dp))) {
                        Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentStroke = listOf(Offset(
                                        (offset.x / size.width).coerceIn(0f, 1f),
                                        (offset.y / size.height).coerceIn(0f, 1f)))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + Offset(
                                        (change.position.x / size.width)
                                            .coerceIn(0f, 1f),
                                        (change.position.y / size.height)
                                            .coerceIn(0f, 1f))
                                },
                                onDragEnd = {
                                    if (currentStroke.size >= 2)
                                        strokes = strokes + listOf(currentStroke)
                                    currentStroke = emptyList()
                                },
                                onDragCancel = { currentStroke = emptyList() })
                        }) {
                            (strokes + listOf(currentStroke)).forEach { stroke ->
                                if (stroke.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(stroke.first().x * size.width,
                                            stroke.first().y * size.height)
                                        stroke.drop(1).forEach {
                                            lineTo(it.x * size.width,
                                                it.y * size.height) }
                                    }
                                    drawPath(path, Color(0xFF111111),
                                        style = Stroke(width = 4f,
                                            cap = StrokeCap.Round))
                                }
                            }
                        }
                        if (strokes.isEmpty() && currentStroke.isEmpty())
                            Text("Draw your signature here", color = Muted,
                                fontSize = 13.sp,
                                modifier = Modifier.align(Alignment.Center))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Undo stroke", Modifier.weight(1f), dark = false) {
                            strokes = strokes.dropLast(1) }
                        PillButton("Clear", Modifier.weight(1f), dark = false) {
                            strokes = emptyList(); currentStroke = emptyList() }
                    }
                    Spacer(Modifier.height(10.dp))
                } else if (sigMode == "Typed") {
                    Field(typedSignature, { typedSignature = it },
                        "Typed signature")
                    if (typedSignature.isNotBlank()) {
                        val entry = pdfFontById(signatureFontId)
                        Text(typedSignature, color = Ink, fontSize = 30.sp,
                            fontFamily = entry?.let { composeFamily(it) }
                                ?: FontFamily.Cursive,
                            modifier = Modifier.padding(top = 8.dp))
                        Text("Change the script in Fonts → Signature.",
                            color = Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Field(signerName, { signerName = it },
                    "Signer name (under signature)")
                Spacer(Modifier.height(10.dp))
                Field(signerTitle, { signerTitle = it },
                    "Signer title (optional)")
                Spacer(Modifier.height(10.dp))
                Field(footer, { footer = it },
                    "Footer text (licence, registration, note…)",
                    singleLine = false, minLines = 2)
            }

            item(key = "lh-export", contentType = "section") {
                SectionLabel("Export")
                if (busy) Text("Working…", color = Muted, fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Download PDF", Modifier.weight(1f)) {
                        exportPdf(share = false) }
                    PillButton("Share PDF", Modifier.weight(1f), dark = false) {
                        exportPdf(share = true) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Download PNG", Modifier.weight(1f), dark = false) {
                        exportPng(share = false) }
                    PillButton("Share PNG", Modifier.weight(1f), dark = false) {
                        exportPng(share = true) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Save to Assets", Modifier.weight(1f), dark = false) {
                        if (!busy) {
                            busy = true
                            scope.launch {
                                try {
                                    val bmp = withContext(Dispatchers.Default) {
                                        fullBitmap() }
                                    autoSavePng(bmp)
                                    toast("Saved to Assets ✓")
                                } catch (e: Exception) {
                                    toast("Save failed: ${e.message}")
                                }
                                busy = false
                            }
                        }
                    }
                    PillButton(if (editingId == null) "Save draft"
                        else "Save draft changes",
                        Modifier.weight(1f), dark = false) { saveDraft() }
                }
                Spacer(Modifier.height(8.dp))
                PillButton("New blank letterhead", Modifier.fillMaxWidth(),
                    dark = false) {
                    loadData(initial.copy(dateText = LocalDate.now().toString()))
                    strokes = emptyList(); editingId = null; demoPreview = false
                    toast("New letterhead from your business profile")
                }
                if (savedDrafts.isNotEmpty()) SectionLabel("Saved drafts")
            }
            items(savedDrafts, key = { it.id }, contentType = { "lhDraft" }) { doc ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text("${doc.number} · ${doc.party.ifBlank { "Untitled" }}",
                        fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 15.sp)
                    Text(letterheadTemplateById(doc.fields["templateId"] ?: "").name +
                        " · " + doc.dateText, color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Load draft", Modifier.weight(1f)) {
                            loadDraft(doc) }
                        IconButton(onClick = {
                            update { it.copy(businessDocs =
                                it.businessDocs.filter { x -> x.id != doc.id }) }
                            if (editingId == doc.id) editingId = null
                            toast("Draft deleted")
                        }) {
                            Icon(Icons.Filled.Delete, "Delete draft", tint = Muted)
                        }
                    }
                }
            }
            item(key = "lh-end", contentType = "end") {
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    // Fullscreen preview (shared dialog: close X + demo-data toggle).
    previewTpl?.let { t ->
        TemplatePreviewDialog(
            title = t.name,
            subtitle = "Letterhead template · ${t.category} — ${t.blurb}",
            d = d, toast = toast,
            onClose = { previewTpl = null },
            onUse = { useTemplate(t); previewTpl = null },
            onUseDemo = {
                loadDemo(); useTemplate(t); previewTpl = null
            },
            goWorkspace = goWorkspace
        ) { demoOn ->
            val shownStyle = if (t.id == templateId) style
                             else LetterheadStyle.of(t)
            val bmp by produceState<Bitmap?>(null, t.id, demoOn, data,
                shownStyle, logo, strokes, sigMode, fontRefresh) {
                value = withContext(Dispatchers.Default) {
                    if (demoOn) renderLetterheadBitmap(context, demo,
                        shownStyle, null, emptyList(), "Typed", 1.1f)
                    else renderLetterheadBitmap(context, data, shownStyle,
                        logo, strokes, sigMode, 1.1f)
                }
            }
            bmp?.let {
                Image(it.asImageBitmap(), "${t.name} fullscreen preview",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.FillWidth)
            }
            Spacer(Modifier.height(10.dp))
            Text(if (demoOn) "Demo data — \"Use with demo data\" loads it " +
                    "into the editor."
                else "Your current details in this template.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
