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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// =====================================================================
// Premium Business Card Maker (v0.9.3).
//
// 15 realistic professional templates, front + back, logo/photo import,
// real QR code (ZXing; vCard / website / phone / email / custom),
// fully editable fields, colours, font (PdfFonts catalog), alignment
// and accent-bar position, demo data, blank-from-scratch, "Generate
// with AI" (same image-generation pattern as DesignMakers.kt), and
// print-ready export: 85x55 mm trim + 3 mm bleed + crop marks PDF,
// plus 300 dpi PNG front/back, save to gallery/Downloads/Assets, share.
//
// The old DocSuite "business-card" doc type + writeBusinessCardPdf stay
// untouched for saved documents; this screen is what the business-card
// tool opens now (see DocToolScreen routing).
// =====================================================================

// ---------- Print dimensions (pure, unit tested) ----------

/** Standard business-card trim size. */
const val BC_TRIM_W_MM = 85.0
const val BC_TRIM_H_MM = 55.0

/** Bleed added on every side for print. */
const val BC_BLEED_MM = 3.0

/** White margin around the bleed box on the crop-marks page. */
const val BC_MARK_MARGIN_MM = 10.0

/** Design space the renderer draws in: 12 units per mm of trim. */
const val BC_DESIGN_W = 1020f
const val BC_DESIGN_H = 660f
const val BC_BLEED_UNITS = 36f // 3 mm * 12

fun bcMmToPt(mm: Double): Double = mm * 72.0 / 25.4
fun bcMmToPx(mm: Double, dpi: Int = 300): Int = (mm / 25.4 * dpi).roundToInt()

/** Trim + bleed on all sides: 91 x 61 mm. */
fun bcBleedSizeMm(): Pair<Double, Double> =
    (BC_TRIM_W_MM + 2 * BC_BLEED_MM) to (BC_TRIM_H_MM + 2 * BC_BLEED_MM)

/** Crop-marks page: bleed box + mark margin on all sides: 111 x 81 mm. */
fun bcPrintPageSizeMm(): Pair<Double, Double> {
    val (bw, bh) = bcBleedSizeMm()
    return (bw + 2 * BC_MARK_MARGIN_MM) to (bh + 2 * BC_MARK_MARGIN_MM)
}

/** 300 dpi PNG size of the trimmed card: 1004 x 650 px. */
fun bcPngSizePx(dpi: Int = 300): Pair<Int, Int> =
    bcMmToPx(BC_TRIM_W_MM, dpi) to bcMmToPx(BC_TRIM_H_MM, dpi)

// ---------- Card data (pure) ----------

data class BusinessCardData(
    val name: String = "",
    val title: String = "",
    val company: String = "",
    val tagline: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val social: String = "",
    val backHeadline: String = "",
    val backText: String = ""
)

val BUSINESS_CARD_DEMO = BusinessCardData(
    name = "Bishal Aryal",
    title = "Digital Marketer & AI Enthusiast",
    company = "DigitalRoom",
    tagline = "Social media, design & AI — content people stop for.",
    phone = "+971 50 123 4567",
    email = "hello@bishalaryal.com.np",
    website = "bishalaryal.com.np",
    address = "Business Bay, Dubai, UAE",
    social = "@bishalaryal",
    backHeadline = "Let's build your brand",
    backText = "Social media management · Content design · AI workflows\nScan the QR to save my contact."
)

val BUSINESS_CARD_BLANK = BusinessCardData()

/** Label/value contact rows that are actually filled in, in print order. */
fun businessCardContactLines(data: BusinessCardData): List<Pair<String, String>> =
    listOf(
        "TEL" to data.phone, "EMAIL" to data.email, "WEB" to data.website,
        "ADDR" to data.address, "SOCIAL" to data.social
    ).map { it.first to it.second.trim() }.filter { it.second.isNotBlank() }

/** "example.com" -> "https://example.com"; already-schemed URLs pass through. */
fun normalizeBusinessCardWebsite(raw: String): String {
    val w = raw.trim()
    if (w.isBlank()) return ""
    return if (w.startsWith("http://", true) || w.startsWith("https://", true)) w
    else "https://$w"
}

private fun vCardEscape(s: String): String = s.trim()
    .replace("\\", "\\\\").replace("\n", "\\n")
    .replace(",", "\\,").replace(";", "\\;")

/**
 * vCard 3.0 text for the QR code — scanning it offers "save contact"
 * on Android/iOS. Blank fields are omitted; values are escaped.
 */
fun businessCardVCard(data: BusinessCardData): String {
    val lines = mutableListOf("BEGIN:VCARD", "VERSION:3.0")
    val name = data.name.trim()
    if (name.isNotBlank()) {
        val parts = name.split(Regex("\\s+"))
        val family = if (parts.size > 1) parts.last() else ""
        val given = if (parts.size > 1) parts.dropLast(1).joinToString(" ") else name
        lines += "N:${vCardEscape(family)};${vCardEscape(given)};;;"
        lines += "FN:${vCardEscape(name)}"
    }
    if (data.title.isNotBlank()) lines += "TITLE:${vCardEscape(data.title)}"
    if (data.company.isNotBlank()) lines += "ORG:${vCardEscape(data.company)}"
    if (data.phone.isNotBlank())
        lines += "TEL;TYPE=CELL:${vCardEscape(data.phone)}"
    if (data.email.isNotBlank())
        lines += "EMAIL;TYPE=WORK:${vCardEscape(data.email)}"
    val site = normalizeBusinessCardWebsite(data.website)
    if (site.isNotBlank()) lines += "URL:${vCardEscape(site)}"
    if (data.address.isNotBlank())
        lines += "ADR;TYPE=WORK:;;${vCardEscape(data.address)};;;;"
    if (data.tagline.isNotBlank()) lines += "NOTE:${vCardEscape(data.tagline)}"
    lines += "END:VCARD"
    return lines.joinToString("\n")
}

val BUSINESS_CARD_QR_MODES = listOf("vCard", "Website", "Phone", "Email", "Custom")
val BUSINESS_CARD_ALIGNMENTS = listOf("Left", "Center", "Right")
val BUSINESS_CARD_ACCENT_POSITIONS = listOf("None", "Left", "Top", "Right", "Bottom")

/** What the QR encodes for [mode]; falls back to the vCard when empty. */
fun businessCardQrContent(data: BusinessCardData, mode: String,
                          custom: String = ""): String = when (mode) {
    "Website" -> normalizeBusinessCardWebsite(data.website)
        .ifBlank { businessCardVCard(data) }
    "Phone" -> data.phone.trim().takeIf { it.isNotBlank() }
        ?.let { "tel:${it.replace(Regex("[^0-9+*#]"), "")}" }
        ?: businessCardVCard(data)
    "Email" -> data.email.trim().takeIf { it.isNotBlank() }
        ?.let { "mailto:$it" } ?: businessCardVCard(data)
    "Custom" -> custom.trim().ifBlank { businessCardVCard(data) }
    else -> businessCardVCard(data) // "vCard" and anything unknown
}

// ---------- Templates (pure) ----------

/**
 * One premium template. [layout] picks the front decoration family
 * (see renderBusinessCard), [backStyle] is "same" | "accent" | "dark".
 * Colours/font/alignment/accent position are only defaults — every one
 * stays editable in the editor.
 */
data class BusinessCardTemplate(
    val id: String, val name: String, val category: String,
    val bg: Int, val fg: Int, val accent: Int,
    val layout: Int, val alignment: String, val accentPosition: String,
    val fontId: String, val backStyle: String, val blurb: String
)

private fun bcTpl(id: String, name: String, category: String,
                  bg: Long, fg: Long, accent: Long, layout: Int,
                  alignment: String, accentPosition: String,
                  fontId: String, backStyle: String, blurb: String) =
    BusinessCardTemplate(id, name, category, bg.toInt(), fg.toInt(),
        accent.toInt(), layout, alignment, accentPosition, fontId,
        backStyle, blurb)

// Layouts: 0 left rail, 1 top band, 2 double frame, 3 right panel,
// 4 bottom band, 5 diagonal corners, 6 left sidebar, 7 corner brackets,
// 8 centred monogram, 9 photo right, 10 mid stripe, 11 soft arcs,
// 12 Swiss grid, 13 gold frame, 14 geometric blocks.
val BUSINESS_CARD_TEMPLATES: List<BusinessCardTemplate> = listOf(
    bcTpl("bc-corporate-navy", "Corporate Navy", "Corporate",
        0xFFFFFFFF, 0xFF172554, 0xFF1E40AF, 0, "Left", "None",
        "inter", "accent", "Clean navy rail — safe for any office role."),
    bcTpl("bc-lime-modern", "Lime Modern", "Creative",
        0xFF111111, 0xFFFFFFFF, 0xFFE2FF41, 5, "Left", "Bottom",
        "plus-jakarta-sans", "accent", "Black + lime diagonal, DigiRoom style."),
    bcTpl("bc-luxury-gold", "Luxury Black Gold", "Luxury",
        0xFF0C0A09, 0xFFFAFAF9, 0xFFD4AF37, 13, "Center", "None",
        "playfair-display", "dark", "Gold double frame on black, serif type."),
    bcTpl("bc-minimal-swiss", "Minimal Swiss", "Minimal",
        0xFFFFFFFF, 0xFF111111, 0xFF111111, 12, "Left", "None",
        "inter", "same", "Grid, rules and big type. Nothing extra."),
    bcTpl("bc-tech-panel", "Tech Panel", "Tech / Startup",
        0xFF0F172A, 0xFFF8FAFC, 0xFF38BDF8, 3, "Left", "None",
        "manrope", "accent", "Dark card, sky panel for logo + QR."),
    bcTpl("bc-real-estate", "Real Estate Slate", "Real Estate",
        0xFFF8FAFC, 0xFF1F2937, 0xFF334155, 6, "Left", "None",
        "montserrat", "dark", "Photo sidebar — made for agents."),
    bcTpl("bc-salon-blush", "Salon Blush", "Salon / Beauty",
        0xFFFDF2F8, 0xFF831843, 0xFFDB2777, 11, "Center", "None",
        "raleway", "accent", "Soft blush arcs, elegant centred type."),
    bcTpl("bc-restaurant", "Restaurant Cream", "Restaurant / Cafe",
        0xFFFFFBEB, 0xFF451A03, 0xFFB45309, 1, "Left", "None",
        "lora", "accent", "Warm cream, top band with the house name."),
    bcTpl("bc-healthcare", "Healthcare Teal", "Healthcare",
        0xFFFFFFFF, 0xFF134E4A, 0xFF0F766E, 4, "Left", "None",
        "work-sans", "accent", "Clinical teal, contact in the bottom band."),
    bcTpl("bc-legal", "Legal Serif", "Legal / Finance",
        0xFFFFFDF5, 0xFF292524, 0xFF92400E, 2, "Center", "None",
        "libre-baskerville", "same", "Ivory, double frame, classic serif."),
    bcTpl("bc-photographer", "Photographer Mono", "Photography",
        0xFF09090B, 0xFFFFFFFF, 0xFFFFFFFF, 9, "Left", "Left",
        "oswald", "dark", "Full-bleed photo right, condensed type."),
    bcTpl("bc-freelancer", "Freelancer Pop", "Freelancer",
        0xFFFFFFFF, 0xFF312E81, 0xFFF97316, 14, "Left", "None",
        "poppins", "accent", "Indigo + orange geometric blocks."),
    bcTpl("bc-boutique", "Boutique Script", "Boutique / Fashion",
        0xFFF5EFE6, 0xFF292524, 0xFFB45309, 8, "Center", "None",
        "great-vibes", "same", "Monogram medallion, script name."),
    bcTpl("bc-fitness", "Fitness Energy", "Gym / Fitness",
        0xFF111111, 0xFFFFFFFF, 0xFF84CC16, 10, "Left", "None",
        "bebas-neue", "accent", "Black, energy stripe, tall display type."),
    bcTpl("bc-consultant", "Consultant Corners", "Consulting",
        0xFFEFF6FF, 0xFF1E3A8A, 0xFF2563EB, 7, "Left", "Top",
        "dm-sans", "accent", "Pale blue, corner brackets, blue accent.")
)

fun businessCardTemplate(id: String): BusinessCardTemplate =
    BUSINESS_CARD_TEMPLATES.firstOrNull { it.id == id }
        ?: BUSINESS_CARD_TEMPLATES.first()

/** Curated card fonts — every id exists in the PdfFonts catalog. */
val BUSINESS_CARD_FONT_IDS: List<String> = listOf(
    "plus-jakarta-sans", "inter", "montserrat", "poppins", "raleway",
    "work-sans", "dm-sans", "manrope", "playfair-display", "lora",
    "merriweather", "eb-garamond", "libre-baskerville", "oswald",
    "bebas-neue", "dancing-script", "great-vibes", "jetbrains-mono")

/** Editable style snapshot the renderer draws from. */
data class BusinessCardStyle(
    val templateId: String,
    val bgHex: String, val fgHex: String, val accentHex: String,
    val fontId: String,
    val alignment: String = "Left",
    val accentPosition: String = "None",
    val showQr: Boolean = true,
    val qrMode: String = "vCard",
    val qrCustom: String = "",
    val showLogo: Boolean = true,
    val showPhoto: Boolean = true,
    val textScale: Float = 1f
)

/** A template's defaults as an editable style (colours stay editable). */
fun businessCardStyleFor(tpl: BusinessCardTemplate): BusinessCardStyle =
    BusinessCardStyle(
        templateId = tpl.id,
        bgHex = designColorHex(tpl.bg), fgHex = designColorHex(tpl.fg),
        accentHex = designColorHex(tpl.accent), fontId = tpl.fontId,
        alignment = tpl.alignment, accentPosition = tpl.accentPosition)

/** Blank-from-scratch style: plain white card, black type, no frills. */
val BUSINESS_CARD_SCRATCH_STYLE = BusinessCardStyle(
    templateId = "bc-minimal-swiss", bgHex = "#FFFFFF", fgHex = "#111111",
    accentHex = "#111111", fontId = "inter", alignment = "Left",
    accentPosition = "Left")

/** Prompt for "Generate with AI" (same provider flow as DesignMakers). */
fun businessCardAiPrompt(data: BusinessCardData, tpl: BusinessCardTemplate,
                         style: BusinessCardStyle): String =
    "Premium business card design, front and back side by side, " +
    "${tpl.name} (${tpl.category}) style, landscape 85x55mm card. " +
    "Name \"${data.name}\", title \"${data.title}\", company " +
    "\"${data.company}\", tagline \"${data.tagline}\", phone " +
    "\"${data.phone}\", email \"${data.email}\", website " +
    "\"${data.website}\", address \"${data.address}\". Colours: " +
    "background ${style.bgHex}, text ${style.fgHex}, accent " +
    "${style.accentHex}; ${style.alignment.lowercase()}-aligned layout, " +
    "space for a logo and a QR code on the back. Clean professional " +
    "print-ready typography, generous white space, exact readable " +
    "text, no watermark, no mockup hands or desk scene."

// ---------- Renderer (android Canvas, offline) ----------

private fun bcWrap(text: String, paint: Paint, maxWidth: Float): List<String> {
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

private fun bcFit(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var t = text
    while (t.isNotEmpty() && paint.measureText("$t…") > maxWidth) t = t.dropLast(1)
    return "$t…"
}

/** Shrink [paint] until [text] fits [maxWidth] (never below 55%). */
private fun bcFitSize(text: String, paint: Paint, maxWidth: Float) {
    val base = paint.textSize
    while (paint.textSize > base * 0.55f &&
        paint.measureText(text) > maxWidth) paint.textSize *= 0.94f
}

private fun bcInitials(name: String): String =
    name.split(" ", "-", ".").filter { it.isNotBlank() }
        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "BC" }

private fun bcPhotoCover(canvas: Canvas, photo: Bitmap, dest: RectF, paint: Paint) {
    val scale = maxOf(dest.width() / photo.width, dest.height() / photo.height)
    val w = photo.width * scale; val h = photo.height * scale
    canvas.save(); canvas.clipRect(dest)
    canvas.drawBitmap(photo, null, RectF(
        dest.centerX() - w / 2, dest.centerY() - h / 2,
        dest.centerX() + w / 2, dest.centerY() + h / 2), paint)
    canvas.restore()
}

private fun bcRoundedClip(canvas: Canvas, rect: RectF, radius: Float,
                          draw: () -> Unit) {
    val path = Path().apply {
        addRoundRect(rect, radius, radius, Path.Direction.CW) }
    canvas.save(); canvas.clipPath(path); draw(); canvas.restore()
}

/** Uploaded logo, or a monogram medallion in the accent colour. */
private fun bcLogo(canvas: Canvas, logo: Bitmap?, label: String, rect: RectF,
                   accent: Int, paint: Paint, bold: Typeface) {
    if (logo != null) {
        bcRoundedClip(canvas, rect, rect.width() * 0.26f) {
            bcPhotoCover(canvas, logo, rect, paint) }
        return
    }
    paint.color = accent; paint.alpha = 255; paint.style = Paint.Style.FILL
    canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() / 2, paint)
    paint.color = designOnColor(accent); paint.typeface = bold
    paint.textSize = rect.width() * 0.36f
    val s = bcInitials(label)
    canvas.drawText(s, rect.centerX() - paint.measureText(s) / 2,
        rect.centerY() + paint.textSize * 0.36f, paint)
}

/** White QR card with caption; placeholder box when content is blank. */
private fun bcQr(canvas: Canvas, content: String, rect: RectF,
                 paint: Paint, bold: Typeface, caption: String) {
    val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    canvas.drawRoundRect(rect, 16f, 16f, card)
    val qr = if (content.isBlank()) null
        else barcodeBitmap(content, BarcodeFormat.QR_CODE, 360, 360)
    val capH = rect.height() * 0.15f
    if (qr != null) {
        val pad = rect.width() * 0.07f
        canvas.drawBitmap(qr, null, RectF(rect.left + pad, rect.top + pad,
            rect.right - pad, rect.bottom - capH), paint)
    } else {
        paint.color = 0xFF9CA3AF.toInt(); paint.typeface = bold
        paint.textSize = rect.width() * 0.2f
        canvas.drawText("QR", rect.centerX() - paint.measureText("QR") / 2,
            rect.centerY(), paint)
    }
    paint.color = 0xFF374151.toInt(); paint.typeface = bold
    paint.textSize = capH * 0.62f
    val label = bcFit(caption, paint, rect.width() * 0.92f)
    canvas.drawText(label, rect.centerX() - paint.measureText(label) / 2,
        rect.bottom - capH * 0.28f, paint)
}

/**
 * Render one side. [widthPx] is the output width; with [bleed] the
 * canvas grows by 3 mm on every side and edge decoration extends into
 * the bleed so trimming never leaves a white edge.
 */
fun renderBusinessCardBitmap(
    data: BusinessCardData, style: BusinessCardStyle,
    photo: Bitmap?, logo: Bitmap?,
    regular: Typeface, bold: Typeface,
    side: String = "front", widthPx: Int = 1020, bleed: Boolean = false
): Bitmap {
    val tpl = businessCardTemplate(style.templateId)
    val b = if (bleed) BC_BLEED_UNITS else 0f
    val designW = BC_DESIGN_W + 2 * b
    val heightPx = (widthPx * (BC_DESIGN_H + 2 * b) / designW).roundToInt()
        .coerceAtLeast(54)
    val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(54), heightPx,
        Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val scale = widthPx / designW
    canvas.scale(scale, scale)
    canvas.translate(b, b)
    val w = BC_DESIGN_W; val h = BC_DESIGN_H
    val ts = style.textScale.coerceIn(0.8f, 1.25f)

    // Back can flip to the accent / a dark ground; front uses the style.
    val frontBg = parseDesignColor(style.bgHex, tpl.bg)
    val frontFg = parseDesignColor(style.fgHex, tpl.fg)
    val accent = parseDesignColor(style.accentHex, tpl.accent)
    val bg: Int; val fg: Int
    if (side == "back") {
        when (tpl.backStyle) {
            "accent" -> { bg = accent; fg = designOnColor(accent) }
            "dark" -> { bg = 0xFF111111.toInt(); fg = 0xFFFFFFFF.toInt() }
            else -> { bg = frontBg; fg = frontFg }
        }
    } else { bg = frontBg; fg = frontFg }
    val accentText = designAccentText(accent, bg)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    val softAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent; alpha = 42 }

    canvas.drawRect(-b, -b, w + b, h + b,
        Paint().apply { color = bg })

    // ---- Template decoration (edge shapes overshoot into the bleed) ----
    when (tpl.layout) {
        0 -> { canvas.drawRect(-b, -b, 20f, h + b, accentPaint)
               canvas.drawRect(30f, -b, 34f, h + b, softAccent) }
        1 -> { canvas.drawRect(-b, -b, w + b, 118f, accentPaint)
               canvas.drawRect(-b, 118f, w + b, 124f, softAccent) }
        2, 13 -> {
            val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent
                this.style = Paint.Style.STROKE; strokeWidth = 4f }
            canvas.drawRoundRect(RectF(26f, 26f, w - 26f, h - 26f), 10f, 10f, frame)
            frame.strokeWidth = 1.6f
            canvas.drawRoundRect(RectF(40f, 40f, w - 40f, h - 40f), 8f, 8f, frame)
            if (tpl.layout == 13) for ((cx, cy) in listOf(
                    26f to 26f, (w - 26f) to 26f, 26f to (h - 26f),
                    (w - 26f) to (h - 26f))) {
                val r = 13f
                canvas.drawPath(Path().apply {
                    moveTo(cx, cy - r); lineTo(cx + r, cy)
                    lineTo(cx, cy + r); lineTo(cx - r, cy); close() }, accentPaint)
            }
        }
        3 -> { canvas.drawRect(716f, -b, w + b, h + b, accentPaint)
               canvas.drawCircle(w + b, -b, 210f, softAccent)
               canvas.drawCircle(716f, h + b, 130f, softAccent) }
        4 -> { canvas.drawRect(-b, h - 104f, w + b, h + b, accentPaint)
               canvas.drawRect(-b, h - 110f, w + b, h - 104f, softAccent) }
        5 -> { canvas.drawPath(Path().apply {
                   moveTo(w * 0.58f, -b); lineTo(w + b, -b)
                   lineTo(w + b, 210f); close() }, accentPaint)
               canvas.drawPath(Path().apply {
                   moveTo(-b, h + b); lineTo(240f, h + b)
                   lineTo(-b, h - 130f); close() }, softAccent) }
        6 -> { canvas.drawRect(-b, -b, 332f, h + b, accentPaint)
               canvas.drawRect(332f, -b, 338f, h + b, softAccent) }
        7 -> {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent
                this.style = Paint.Style.STROKE; strokeWidth = 7f
                strokeCap = Paint.Cap.SQUARE }
            val m = 34f; val len = 86f
            canvas.drawLine(m, m + len, m, m, p); canvas.drawLine(m, m, m + len, m, p)
            canvas.drawLine(w - m - len, m, w - m, m, p)
            canvas.drawLine(w - m, m, w - m, m + len, p)
            canvas.drawLine(m, h - m - len, m, h - m, p)
            canvas.drawLine(m, h - m, m + len, h - m, p)
            canvas.drawLine(w - m - len, h - m, w - m, h - m, p)
            canvas.drawLine(w - m, h - m - len, w - m, h - m, p)
        }
        8 -> { canvas.drawCircle(w / 2, h * 0.40f, 238f, softAccent)
               val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent
                   this.style = Paint.Style.STROKE; strokeWidth = 2.5f }
               canvas.drawCircle(w / 2, h * 0.40f, 238f, ring) }
        9 -> { canvas.drawRect(664f, -b, w + b, h + b, accentPaint)
               if (photo != null && style.showPhoto)
                   bcPhotoCover(canvas, photo,
                       RectF(664f, -b, w + b, h + b), paint) }
        10 -> { canvas.drawRect(-b, 452f, w + b, 472f, accentPaint)
                canvas.drawRect(-b, 482f, w + b, 488f, softAccent) }
        11 -> { for (r in listOf(300f, 226f, 152f)) {
                    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accent; alpha = 90
                        this.style = Paint.Style.STROKE; strokeWidth = 3f }
                    canvas.drawCircle(w + 30f, h + 40f, r, ring)
                    canvas.drawCircle(-30f, -40f, r * 0.8f, ring) } }
        12 -> { canvas.drawRect(64f, 64f, w - 64f, 68f, accentPaint)
                canvas.drawRect(652f, 64f, 656f, h - 64f, softAccent)
                canvas.drawRect(64f, h - 68f, w - 64f, h - 64f, softAccent) }
        14 -> { canvas.drawPath(Path().apply {
                    moveTo(w + b, -b); lineTo(w + b, 250f)
                    lineTo(w - 250f, -b); close() }, accentPaint)
                canvas.drawCircle(w - 96f, 96f, 44f, softAccent)
                canvas.drawPath(Path().apply {
                    moveTo(-b, h + b); lineTo(210f, h + b)
                    lineTo(-b, h - 210f); close() }, softAccent)
                canvas.drawCircle(120f, h - 88f, 30f, accentPaint) }
    }

    // ---- Editable accent bar (on top of the template decoration) ----
    when (style.accentPosition) {
        "Left" -> canvas.drawRect(-b, -b, 16f, h + b, accentPaint)
        "Right" -> canvas.drawRect(w - 16f, -b, w + b, h + b, accentPaint)
        "Top" -> canvas.drawRect(-b, -b, w + b, 16f, accentPaint)
        "Bottom" -> canvas.drawRect(-b, h - 16f, w + b, h + b, accentPaint)
    }

    val qrContent = businessCardQrContent(data, style.qrMode, style.qrCustom)
    val qrCaption = when (style.qrMode) {
        "Website" -> "SCAN · WEBSITE"; "Phone" -> "SCAN · CALL"
        "Email" -> "SCAN · EMAIL"; "Custom" -> "SCAN ME"
        else -> "SCAN · SAVE CONTACT"
    }
    val company = data.company.ifBlank { "Your Company" }
    val name = data.name.ifBlank { "Your Name" }

    // Text anchor helpers honouring the chosen alignment.
    fun alignedX(left: Float, right: Float, text: String, p: Paint,
                 align: String = style.alignment): Float =
        when (align) {
            "Center" -> (left + right) / 2 - p.measureText(text) / 2
            "Right" -> right - p.measureText(text)
            else -> left
        }
    fun drawAligned(text: String, left: Float, right: Float, y: Float, p: Paint,
                    align: String = style.alignment) {
        val t = bcFit(text, p, right - left)
        canvas.drawText(t, alignedX(left, right, t, p, align), y, p)
    }
    fun drawLines(lines: List<String>, left: Float, right: Float,
                  startY: Float, p: Paint, lineH: Float,
                  align: String = style.alignment): Float {
        var y = startY
        for (line in lines) {
            drawAligned(line, left, right, y, p, align); y += lineH }
        return y
    }

    if (side == "back") {
        // ---- Back: medallion, headline, message, QR, contact strip ----
        val cx = w / 2
        if (style.showLogo) bcLogo(canvas, logo, company,
            RectF(cx - 62f, 64f, cx + 62f, 188f),
            if (tpl.backStyle == "accent") bg else accent, paint, bold)
        var y = 252f
        paint.color = fg; paint.typeface = bold; paint.textSize = 44f * ts
        bcFitSize(company, paint, w - 200f)
        y = drawLines(bcWrap(company, paint, w - 200f).take(1),
            100f, w - 100f, y, paint, 54f * ts, align = "Center")
        val headline = data.backHeadline.ifBlank { data.tagline }
        if (headline.isNotBlank()) {
            paint.typeface = regular; paint.textSize = 30f * ts
            paint.color = if (tpl.backStyle == "same") accentText else fg
            y = drawLines(bcWrap(headline, paint, w - 240f).take(2),
                120f, w - 120f, y + 8f, paint, 40f * ts, align = "Center")
        }
        // Accent rule
        canvas.drawRoundRect(RectF(cx - 56f, y + 2f, cx + 56f, y + 10f),
            4f, 4f, if (tpl.backStyle == "accent")
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg } else accentPaint)
        y += 44f
        if (style.showQr && data.backText.isNotBlank()) {
            // QR left, message right — both fit above the contact strip.
            val qrSize = 172f
            val qrTop = minOf(y, h - 76f - qrSize)
            bcQr(canvas, qrContent,
                RectF(150f, qrTop, 150f + qrSize, qrTop + qrSize),
                paint, bold, qrCaption)
            paint.color = fg; paint.typeface = regular; paint.textSize = 26f * ts
            var ty = qrTop + 38f
            for (line in bcWrap(data.backText, paint, 500f).take(4)) {
                canvas.drawText(bcFit(line, paint, 500f), 372f, ty, paint)
                ty += 36f * ts
            }
            y = qrTop + qrSize + 18f
        } else if (style.showQr) {
            val qrSize = 196f
            val qrTop = minOf(y, h - 64f - qrSize - 44f)
            bcQr(canvas, qrContent,
                RectF(cx - qrSize / 2, qrTop, cx + qrSize / 2, qrTop + qrSize),
                paint, bold, qrCaption)
            y = qrTop + qrSize + 18f
        } else if (data.backText.isNotBlank()) {
            paint.color = fg; paint.typeface = regular; paint.textSize = 27f * ts
            drawLines(bcWrap(data.backText, paint, w - 260f).take(4),
                130f, w - 130f, y + 16f, paint, 37f * ts, align = "Center")
        }
        val strip = listOf(data.phone, data.email, data.website)
            .map { it.trim() }.filter { it.isNotBlank() }.joinToString("   ·   ")
        if (strip.isNotBlank()) {
            paint.color = fg; paint.typeface = bold; paint.textSize = 24f * ts
            bcFitSize(strip, paint, w - 160f)
            val t = bcFit(strip, paint, w - 160f)
            canvas.drawText(t, cx - paint.measureText(t) / 2, h - 40f, paint)
        }
        return bmp
    }

    // ---- Front ----
    // Content column depends on panel/sidebar/photo layouts.
    val left = when (tpl.layout) { 6 -> 392f; 0 -> 72f; 12 -> 64f; else -> 64f }
    val right = when (tpl.layout) { 3 -> 664f; 9 -> 612f; 12 -> 616f; else -> w - 64f }
    val onTopBand = tpl.layout == 1
    val onBottomBand = tpl.layout == 4
    val bandFg = designOnColor(accent)

    // Logo / photo placement
    val logoSize = 104f
    when {
        tpl.layout == 6 -> {
            if (photo != null && style.showPhoto) {
                val pr = RectF(56f, 64f, 276f, 330f)
                bcRoundedClip(canvas, pr, 24f) { bcPhotoCover(canvas, photo, pr, paint) }
            } else if (style.showLogo) bcLogo(canvas, logo, company,
                RectF(96f, 84f, 96f + 140f, 84f + 140f), bg, paint, bold)
            paint.color = bandFg; paint.typeface = bold; paint.textSize = 31f * ts
            bcFitSize(company, paint, 252f)
            drawLines(bcWrap(company, paint, 252f).take(2), 40f, 292f, 392f,
                paint, 40f * ts)
            if (data.tagline.isNotBlank()) {
                paint.typeface = regular; paint.textSize = 22f * ts
                drawLines(bcWrap(data.tagline, paint, 252f).take(3),
                    40f, 292f, 478f, paint, 30f * ts)
            }
        }
        tpl.layout == 3 -> {
            if (photo != null && style.showPhoto) {
                val pr = RectF(808f, 56f, 808f + 120f, 56f + 120f)
                val circle = Path().apply { addOval(pr, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(circle)
                bcPhotoCover(canvas, photo, pr, paint); canvas.restore()
            } else if (style.showLogo) bcLogo(canvas, logo, company,
                RectF(716f + 100f, 64f, 716f + 100f + 104f, 64f + 104f),
                bg, paint, bold)
            if (style.showQr) bcQr(canvas, qrContent,
                RectF(766f, 330f, 766f + 204f, 330f + 204f),
                paint, bold, qrCaption)
        }
        tpl.layout == 9 -> {
            if (photo == null || !style.showPhoto) {
                if (style.showLogo) bcLogo(canvas, logo, company,
                    RectF(764f, h / 2 - 70f, 904f, h / 2 + 70f), bg, paint, bold)
            }
        }
        tpl.layout == 8 -> {
            if (photo != null && style.showPhoto) {
                val pr = RectF(w / 2 - 62f, 92f, w / 2 + 62f, 216f)
                val circle = Path().apply { addOval(pr, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(circle)
                bcPhotoCover(canvas, photo, pr, paint); canvas.restore()
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent
                    this.style = Paint.Style.STROKE; strokeWidth = 4f }
                canvas.drawOval(pr, ring)
            } else if (style.showLogo) bcLogo(canvas, logo, company,
                RectF(w / 2 - 58f, 96f, w / 2 + 58f, 212f), accent, paint, bold)
        }
        onTopBand -> {
            if (style.showLogo) bcLogo(canvas, logo, company,
                RectF(56f, 14f, 56f + 90f, 14f + 90f), bg, paint, bold)
            paint.color = bandFg; paint.typeface = bold; paint.textSize = 40f * ts
            bcFitSize(company, paint, w - 300f)
            canvas.drawText(bcFit(company, paint, w - 300f), 170f, 66f, paint)
            if (data.tagline.isNotBlank()) {
                paint.typeface = regular; paint.textSize = 24f * ts
                canvas.drawText(bcFit(data.tagline, paint, w - 300f), 170f, 98f, paint)
            }
            if (photo != null && style.showPhoto) {
                val pr = RectF(w - 146f, 12f, w - 52f, 106f)
                val circle = Path().apply { addOval(pr, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(circle)
                bcPhotoCover(canvas, photo, pr, paint); canvas.restore()
            }
        }
        else -> {
            val logoX = when (style.alignment) {
                "Center" -> w / 2 - logoSize / 2
                "Right" -> right - logoSize
                else -> left
            }
            if (style.showLogo) bcLogo(canvas, logo, company,
                RectF(logoX, 52f, logoX + logoSize, 52f + logoSize),
                accent, paint, bold)
            if (photo != null && style.showPhoto) {
                val px = if (style.alignment == "Right") left else right - 118f
                val pr = RectF(px, 48f, px + 118f, 48f + 118f)
                val circle = Path().apply { addOval(pr, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(circle)
                bcPhotoCover(canvas, photo, pr, paint); canvas.restore()
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent
                    this.style = Paint.Style.STROKE; strokeWidth = 4f }
                canvas.drawOval(pr, ring)
            }
        }
    }

    // Name / title / company block
    var y = when (tpl.layout) {
        1 -> 252f; 6 -> 176f; 8 -> 330f; 12 -> 220f; else -> 286f
    }
    paint.color = fg; paint.typeface = bold
    paint.textSize = (if (tpl.layout == 12) 72f else 62f) * ts
    bcFitSize(name, paint, right - left)
    y = drawLines(bcWrap(name, paint, right - left).take(2),
        left, right, y, paint, paint.textSize * 1.12f)
    if (data.title.isNotBlank()) {
        paint.color = accentText; paint.typeface = bold; paint.textSize = 31f * ts
        paint.letterSpacing = 0.04f
        y = drawLines(bcWrap(data.title.uppercase(), paint, right - left).take(2),
            left, right, y + 6f, paint, 40f * ts)
        paint.letterSpacing = 0f
    }
    // Accent rule under the title
    val ruleW = 92f
    val ruleX = when (style.alignment) {
        "Center" -> (left + right) / 2 - ruleW / 2
        "Right" -> right - ruleW
        else -> left
    }
    canvas.drawRoundRect(RectF(ruleX, y + 4f, ruleX + ruleW, y + 12f),
        4f, 4f, accentPaint)
    y += 52f
    if (tpl.layout != 6 && tpl.layout != 1) {
        paint.color = fg; paint.typeface = bold; paint.textSize = 33f * ts
        y = drawLines(bcWrap(company, paint, right - left).take(1),
            left, right, y, paint, 42f * ts)
        if (data.tagline.isNotBlank()) {
            paint.typeface = regular; paint.textSize = 25f * ts
            paint.color = fg; paint.alpha = 205
            y = drawLines(bcWrap(data.tagline, paint, right - left).take(2),
                left, right, y + 2f, paint, 33f * ts)
            paint.alpha = 255
        }
    }

    // Contact block (bottom band / QR-aware)
    val contacts = businessCardContactLines(data)
    val qrOnFront = style.showQr && tpl.layout != 3
    if (qrOnFront) {
        val qrSize = 168f
        val qrX = if (style.alignment == "Right") left else right - qrSize
        val qrBottom = if (onBottomBand) h - 128f else h - 52f
        bcQr(canvas, qrContent,
            RectF(qrX, qrBottom - qrSize, qrX + qrSize, qrBottom),
            paint, bold, qrCaption)
    }
    val contactLeft = if (qrOnFront && style.alignment == "Right") left + 196f else left
    val contactRight = if (qrOnFront && style.alignment != "Right") right - 196f else right
    if (onBottomBand) {
        val strip = contacts.joinToString("    ·    ") { it.second }
        if (strip.isNotBlank()) {
            paint.color = bandFg; paint.typeface = bold; paint.textSize = 26f * ts
            bcFitSize(strip, paint, w - 140f)
            val t = bcFit(strip, paint, w - 140f)
            canvas.drawText(t, (w - paint.measureText(t)) / 2, h - 42f, paint)
        }
    } else {
        var cy = h - 52f - (contacts.size.coerceAtMost(4) - 1) * 38f * ts
        if (tpl.layout == 10) cy = maxOf(cy, 540f)
        for ((label, value) in contacts.take(4)) {
            paint.typeface = bold; paint.textSize = 21f * ts
            paint.color = accentText
            val labelW = 86f
            val valuePaint = Paint(paint).apply {
                color = fg; typeface = regular; textSize = 27f * ts }
            bcFitSize(value, valuePaint, contactRight - contactLeft - labelW)
            val v = bcFit(value, valuePaint, contactRight - contactLeft - labelW)
            when (style.alignment) {
                "Center" -> {
                    val total = labelW + valuePaint.measureText(v)
                    val sx = (contactLeft + contactRight) / 2 - total / 2
                    canvas.drawText(label, sx, cy, paint)
                    canvas.drawText(v, sx + labelW, cy, valuePaint)
                }
                "Right" -> {
                    canvas.drawText(v, contactRight - valuePaint.measureText(v),
                        cy, valuePaint)
                    canvas.drawText(label,
                        contactRight - valuePaint.measureText(v) - labelW, cy, paint)
                }
                else -> {
                    canvas.drawText(label, contactLeft, cy, paint)
                    canvas.drawText(v, contactLeft + labelW, cy, valuePaint)
                }
            }
            cy += 38f * ts
        }
    }
    return bmp
}

// ---------- Fonts (PdfFonts catalog, download-on-demand) ----------

/**
 * (regular, bold) typefaces for [fontId]: the downloaded catalog TTF
 * when present, else a close system fallback by category — the editor
 * offers the download, nothing silently pretends to be the real font.
 */
fun businessCardTypefaces(context: Context, fontId: String): Pair<Typeface, Typeface> {
    val entry = pdfFontById(fontId)
    if (entry != null) {
        val regularFile = pdfFontFile(context, entry)
        if (isPdfFontDownloaded(context, entry)) {
            val regular = runCatching { Typeface.createFromFile(regularFile) }
                .getOrNull()
            if (regular != null) {
                val boldFile = pdfFontFile(context, entry, bold = true)
                val bold = if (isPdfFontDownloaded(context, entry, bold = true))
                    runCatching { Typeface.createFromFile(boldFile) }.getOrNull()
                else null
                return regular to (bold ?: Typeface.create(regular, Typeface.BOLD))
            }
        }
    }
    val base = when (entry?.category) {
        "Serif" -> Typeface.SERIF
        "Handwriting" -> Typeface.create("cursive", Typeface.NORMAL)
        "Mono" -> Typeface.MONOSPACE
        "Display" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        else -> Typeface.SANS_SERIF
    }
    return base to Typeface.create(base, Typeface.BOLD)
}

// ---------- Print-ready PDF (bleed + crop marks) ----------

/**
 * Two pages (front, back) at 111x81 mm: the card rendered with 3 mm
 * bleed, centred, with crop marks at the 85x55 mm trim corners and a
 * small spec line in the margin — what a print shop asks for.
 */
fun writeBusinessCardPrintPdf(
    context: Context, data: BusinessCardData, style: BusinessCardStyle,
    photo: Bitmap?, logo: Bitmap?, regular: Typeface, bold: Typeface
): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "business-card-print-${System.currentTimeMillis()}.pdf")
    val (pageWmm, pageHmm) = bcPrintPageSizeMm()
    val pageW = bcMmToPt(pageWmm).roundToInt()
    val pageH = bcMmToPt(pageHmm).roundToInt()
    val margin = bcMmToPt(BC_MARK_MARGIN_MM).toFloat()
    val bleedPt = bcMmToPt(BC_BLEED_MM).toFloat()
    val (bleedWmm, bleedHmm) = bcBleedSizeMm()
    val bleedW = bcMmToPt(bleedWmm).toFloat()
    val bleedH = bcMmToPt(bleedHmm).toFloat()
    val pdf = PdfDocument()
    listOf("front", "back").forEachIndexed { i, side ->
        val page = pdf.startPage(
            PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create())
        val c = page.canvas
        c.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(),
            Paint().apply { color = 0xFFFFFFFF.toInt() })
        val bmp = renderBusinessCardBitmap(data, style, photo, logo,
            regular, bold, side, widthPx = 1620, bleed = true)
        c.drawBitmap(bmp, null,
            RectF(margin, margin, margin + bleedW, margin + bleedH), null)
        // Crop marks at the trim corners (offset past the bleed).
        val trimL = margin + bleedPt; val trimT = margin + bleedPt
        val trimR = margin + bleedW - bleedPt; val trimB = margin + bleedH - bleedPt
        val gap = bcMmToPt(2.0).toFloat(); val len = bcMmToPt(6.0).toFloat()
        val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111111.toInt(); strokeWidth = 0.6f }
        for (x in listOf(trimL, trimR)) {
            c.drawLine(x, trimT - gap - len, x, trimT - gap, mark)
            c.drawLine(x, trimB + gap, x, trimB + gap + len, mark)
        }
        for (y in listOf(trimT, trimB)) {
            c.drawLine(trimL - gap - len, y, trimL - gap, y, mark)
            c.drawLine(trimR + gap, y, trimR + gap + len, y, mark)
        }
        // Spec line in the bottom margin.
        val spec = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B7280.toInt(); textSize = 7.5f }
        val label = "${side.uppercase()} · trim 85×55 mm · bleed 3 mm · " +
            "crop marks at trim · ${data.name.ifBlank { "Business card" }}"
        c.drawText(label, (pageW - spec.measureText(label)) / 2,
            pageH - bcMmToPt(4.0).toFloat(), spec)
        pdf.finishPage(page)
    }
    FileOutputStream(file).use { pdf.writeTo(it) }
    pdf.close()
    return file
}

// ---------- Screen ----------

@Composable
fun BusinessCardMakerScreen(
    d: AppData, update: ((AppData) -> AppData) -> Unit,
    back: () -> Unit, goWorkspace: (() -> Unit)?, toast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var templateId by rememberRestoredValue(
        "bc-template", BUSINESS_CARD_TEMPLATES.first().id)
    val tpl = businessCardTemplate(templateId)
    var bgHex by rememberRestoredValue("bc-bg", designColorHex(tpl.bg))
    var fgHex by rememberRestoredValue("bc-fg", designColorHex(tpl.fg))
    var accentHex by rememberRestoredValue("bc-accent", designColorHex(tpl.accent))
    var fontId by rememberRestoredValue("bc-font", tpl.fontId)
    var alignment by rememberRestoredValue("bc-align", tpl.alignment)
    var accentPosition by rememberRestoredValue("bc-accent-pos", tpl.accentPosition)
    var side by rememberRestoredValue("bc-side", "front")
    var showQr by rememberRestoredValue("bc-show-qr", true)
    var qrMode by rememberRestoredValue("bc-qr-mode", "vCard")
    var qrCustom by rememberRestoredValue("bc-qr-custom", "")
    var showLogo by rememberRestoredValue("bc-show-logo", true)
    var showPhoto by rememberRestoredValue("bc-show-photo", true)
    var textScale by rememberRestoredValue("bc-text-scale", 1f)
    var photoUri by rememberRestoredValue("bc-photo", "")
    var logoUri by rememberRestoredValue("bc-logo", "")

    var name by rememberRestoredValue("bc-name", BUSINESS_CARD_DEMO.name)
    var title by rememberRestoredValue("bc-title", BUSINESS_CARD_DEMO.title)
    var company by rememberRestoredValue("bc-company", BUSINESS_CARD_DEMO.company)
    var tagline by rememberRestoredValue("bc-tagline", BUSINESS_CARD_DEMO.tagline)
    var phone by rememberRestoredValue("bc-phone", BUSINESS_CARD_DEMO.phone)
    var email by rememberRestoredValue("bc-email", BUSINESS_CARD_DEMO.email)
    var website by rememberRestoredValue("bc-website", BUSINESS_CARD_DEMO.website)
    var address by rememberRestoredValue("bc-address", BUSINESS_CARD_DEMO.address)
    var social by rememberRestoredValue("bc-social", BUSINESS_CARD_DEMO.social)
    var backHeadline by rememberRestoredValue(
        "bc-back-headline", BUSINESS_CARD_DEMO.backHeadline)
    var backText by rememberRestoredValue("bc-back-text", BUSINESS_CARD_DEMO.backText)

    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var logo by remember { mutableStateOf<Bitmap?>(null) }
    var previewTpl by remember { mutableStateOf<BusinessCardTemplate?>(null) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fontVersion by remember { mutableStateOf(0) }
    var fontBusy by remember { mutableStateOf(false) }
    val pickPhoto = rememberImagePicker { uri -> photoUri = uri.toString() }
    val pickLogo = rememberImagePicker { uri -> logoUri = uri.toString() }
    LaunchedEffect(photoUri) {
        photo = if (photoUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeScaled(context, Uri.parse(photoUri), 1024) }
    }
    LaunchedEffect(logoUri) {
        logo = if (logoUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeScaled(context, Uri.parse(logoUri), 512) }
    }

    val data = BusinessCardData(name, title, company, tagline, phone, email,
        website, address, social, backHeadline, backText)
    val style = BusinessCardStyle(templateId, bgHex, fgHex, accentHex, fontId,
        alignment, accentPosition, showQr, qrMode, qrCustom, showLogo,
        showPhoto, textScale)
    val typefaces = remember(fontId, fontVersion) {
        businessCardTypefaces(context, fontId) }

    fun applyStyle(s: BusinessCardStyle) {
        templateId = s.templateId; bgHex = s.bgHex; fgHex = s.fgHex
        accentHex = s.accentHex; fontId = s.fontId; alignment = s.alignment
        accentPosition = s.accentPosition; showQr = s.showQr
        qrMode = s.qrMode; showLogo = s.showLogo; showPhoto = s.showPhoto
        textScale = s.textScale; side = "front"
    }
    fun applyData(v: BusinessCardData) {
        name = v.name; title = v.title; company = v.company
        tagline = v.tagline; phone = v.phone; email = v.email
        website = v.website; address = v.address; social = v.social
        backHeadline = v.backHeadline; backText = v.backText
    }
    fun useTemplate(t: BusinessCardTemplate) = applyStyle(businessCardStyleFor(t))

    val preview by produceState<Bitmap?>(null, data, style, photo, logo, side,
            typefaces) {
        value = withContext(Dispatchers.Default) {
            renderBusinessCardBitmap(data, style, photo, logo,
                typefaces.first, typefaces.second, side, widthPx = 816) }
    }
    fun exportBitmap(forSide: String): Bitmap {
        val (wPx, _) = bcPngSizePx()
        return renderBusinessCardBitmap(data, style, photo, logo,
            typefaces.first, typefaces.second, forSide, widthPx = wPx)
    }
    fun origin(suffix: String = ""): String =
        "business-card-$templateId-${data.hashCode()}-${style.hashCode()}$suffix"
    suspend fun autoSave(bitmap: Bitmap, label: String, suffix: String) {
        val uri = withContext(Dispatchers.IO) {
            writeAssetBitmap(context, bitmap, "business-card") }
        update { it.copy(assets = upsertAssets(it.assets, listOf(newAsset(
            label, uri, "Business Card Maker", "design",
            originId = origin(suffix),
            width = bitmap.width, height = bitmap.height)))) }
    }
    val hasImageKey = !d.apiKeys["Google Gemini"].isNullOrBlank() ||
        !d.apiKeys["OpenAI"].isNullOrBlank()
    val fontEntry = pdfFontById(fontId)
    val fontDownloaded = remember(fontId, fontVersion) {
        fontEntry != null && isPdfFontDownloaded(context, fontEntry) }

    Screen("Business Card Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("business-card"),
            modifier = Modifier.fillMaxSize()) {
            item(key = "bc-main", contentType = "main") {
                Text("15 premium templates, front + back. Print-ready " +
                    "85×55 mm PDF with 3 mm bleed and crop marks, 300 dpi " +
                    "PNG, real QR (vCard / website), logo + photo, every " +
                    "colour, font and layout editable.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)

                SectionLabel("Templates — tap for fullscreen preview")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(BUSINESS_CARD_TEMPLATES, key = { it.id },
                        contentType = { "bcTemplate" }) { t ->
                        val thumb by produceState<Bitmap?>(null, t.id) {
                            value = withContext(Dispatchers.Default) {
                                val tf = businessCardTypefaces(context, t.fontId)
                                renderBusinessCardBitmap(BUSINESS_CARD_DEMO,
                                    businessCardStyleFor(t), null, null,
                                    tf.first, tf.second, "front", widthPx = 306)
                            }
                        }
                        Column(Modifier.width(132.dp).clip(RoundedCornerShape(14.dp))
                            .background(Card)
                            .border(if (t.id == tpl.id) 2.dp else 1.dp,
                                if (t.id == tpl.id) Ink else Hairline,
                                RoundedCornerShape(14.dp))
                            .clickable { previewTpl = t }.padding(6.dp)) {
                            thumb?.let { Image(it.asImageBitmap(), t.name,
                                Modifier.fillMaxWidth().height(78.dp)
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

                Spacer(Modifier.height(14.dp))
                preview?.let { Image(it.asImageBitmap(),
                    "Business card $side preview",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.FillWidth) }
                Spacer(Modifier.height(12.dp))
                ChipRow(listOf("Front", "Back"),
                    if (side == "back") "Back" else "Front") {
                    side = it.lowercase() }
                Text("Previewing the $side — exports always include both sides.",
                    color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp))

                SectionLabel("Start from")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Demo data", Modifier.weight(1f), dark = false) {
                        applyData(BUSINESS_CARD_DEMO); toast("Demo data loaded") }
                    PillButton("Blank / scratch", Modifier.weight(1f), dark = false) {
                        applyData(BUSINESS_CARD_BLANK)
                        applyStyle(BUSINESS_CARD_SCRATCH_STYLE)
                        toast("Blank card — design from scratch") }
                }

                SectionLabel("Your details")
                Field(name, { name = it }, "Full name")
                Spacer(Modifier.height(10.dp))
                Field(title, { title = it }, "Job title")
                Spacer(Modifier.height(10.dp))
                Field(company, { company = it }, "Company / brand")
                Spacer(Modifier.height(10.dp))
                FixWithAiField(tagline, { tagline = it }, "Tagline (optional)",
                    d, toast, goWorkspace = goWorkspace,
                    contextHint = "Business card tagline")
                Spacer(Modifier.height(10.dp))
                Field(phone, { phone = it }, "Phone")
                Spacer(Modifier.height(10.dp))
                Field(email, { email = it }, "Email")
                Spacer(Modifier.height(10.dp))
                Field(website, { website = it }, "Website")
                Spacer(Modifier.height(10.dp))
                Field(address, { address = it }, "Address")
                Spacer(Modifier.height(10.dp))
                Field(social, { social = it }, "Social handle (optional)")
                Spacer(Modifier.height(10.dp))
                Field(backHeadline, { backHeadline = it },
                    "Back headline (optional)")
                Spacer(Modifier.height(10.dp))
                FixWithAiField(backText, { backText = it },
                    "Back message (optional)", d, toast,
                    goWorkspace = goWorkspace, singleLine = false, minLines = 2,
                    contextHint = "Business card back message")

                SectionLabel("Logo & photo")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (logoUri.isBlank()) "Add logo" else "Change logo",
                        Modifier.weight(1f), dark = false) { pickLogo() }
                    PillButton(if (photoUri.isBlank()) "Add photo" else "Change photo",
                        Modifier.weight(1f), dark = false) { pickPhoto() }
                }
                if (logoUri.isNotBlank() || photoUri.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (logoUri.isNotBlank()) PillButton("Remove logo",
                            Modifier.weight(1f), dark = false) { logoUri = "" }
                        if (photoUri.isNotBlank()) PillButton("Remove photo",
                            Modifier.weight(1f), dark = false) { photoUri = "" }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show logo / monogram", color = Ink, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("Without a logo, your initials are used.",
                            color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = showLogo, onCheckedChange = { showLogo = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White, checkedTrackColor = Ink,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Hairline,
                            uncheckedBorderColor = Hairline))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show photo", color = Ink, fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    Switch(checked = showPhoto, onCheckedChange = { showPhoto = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White, checkedTrackColor = Ink,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Hairline,
                            uncheckedBorderColor = Hairline))
                }

                SectionLabel("QR code")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show QR code", color = Ink, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("vCard = scanning saves your contact.",
                            color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = showQr, onCheckedChange = { showQr = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White, checkedTrackColor = Ink,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Hairline,
                            uncheckedBorderColor = Hairline))
                }
                if (showQr) {
                    Spacer(Modifier.height(10.dp))
                    ChipRow(BUSINESS_CARD_QR_MODES, qrMode) { qrMode = it }
                    if (qrMode == "Custom") {
                        Spacer(Modifier.height(10.dp))
                        Field(qrCustom, { qrCustom = it },
                            "Custom QR content (link or text)")
                    }
                }

                SectionLabel("Colours, font & layout")
                Text("Background colour", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                BcSwatchRow(bgHex) { bgHex = it }
                Spacer(Modifier.height(12.dp))
                Text("Text colour", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                BcSwatchRow(fgHex) { fgHex = it }
                Spacer(Modifier.height(12.dp))
                Text("Accent colour", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                BcSwatchRow(accentHex) { accentHex = it }
                Spacer(Modifier.height(12.dp))
                Text("Font", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ChipRow(BUSINESS_CARD_FONT_IDS.mapNotNull {
                        pdfFontById(it)?.family },
                    fontEntry?.family ?: "") { family ->
                    BUSINESS_CARD_FONT_IDS.firstOrNull {
                        pdfFontById(it)?.family == family }?.let { fontId = it }
                }
                if (fontEntry != null && !fontDownloaded) {
                    Spacer(Modifier.height(8.dp))
                    Text("${fontEntry.family} is not downloaded yet — preview " +
                        "uses a close system font until you download it " +
                        "(free, open-licensed, cached on device).",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    PillButton(if (fontBusy) "Downloading font…"
                        else "Download ${fontEntry.family} font",
                        Modifier.fillMaxWidth(), dark = false) {
                        if (!fontBusy) {
                            fontBusy = true
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        downloadPdfFont(context, fontEntry) { }
                                    }.isSuccess }
                                fontBusy = false; fontVersion++
                                toast(if (ok) "${fontEntry.family} downloaded ✓"
                                    else "Font download failed — check internet")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Text alignment", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ChipRow(BUSINESS_CARD_ALIGNMENTS, alignment) { alignment = it }
                Spacer(Modifier.height(12.dp))
                Text("Accent bar position", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ChipRow(BUSINESS_CARD_ACCENT_POSITIONS, accentPosition) {
                    accentPosition = it }
                Spacer(Modifier.height(12.dp))
                Text("Text size", fontSize = 13.sp, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Slider(value = textScale, onValueChange = { textScale = it },
                    valueRange = 0.8f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = Ink,
                        activeTrackColor = Ink, inactiveTrackColor = Hairline))

                SectionLabel("Export — print-ready")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("PDF + bleed/marks", Modifier.weight(1f)) {
                        scope.launch {
                            val (ok, assetUri) = withContext(Dispatchers.IO) {
                                val f = writeBusinessCardPrintPdf(context, data,
                                    style, photo, logo,
                                    typefaces.first, typefaces.second)
                                saveFileToDownloads091(context, f,
                                    "application/pdf") to
                                    copyFileToAssets(context, f, "business-card-pdf")
                            }
                            update { it.copy(assets = upsertAssets(it.assets,
                                listOf(newAsset("Business card print PDF",
                                    assetUri, "Business Card Maker", "pdf",
                                    originId = origin("-pdf"))))) }
                            toast(if (ok) "Print PDF saved to Downloads/DigitalRoom + Assets"
                                else "Print PDF kept in Assets (Downloads save failed)")
                        }
                    }
                    PillButton("Share PDF", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                writeBusinessCardPrintPdf(context, data, style,
                                    photo, logo, typefaces.first, typefaces.second) }
                            val assetUri = withContext(Dispatchers.IO) {
                                copyFileToAssets(context, file, "business-card-pdf") }
                            update { it.copy(assets = upsertAssets(it.assets,
                                listOf(newAsset("Business card print PDF",
                                    assetUri, "Business Card Maker", "pdf",
                                    originId = origin("-pdf"))))) }
                            shareFile(context, file, "application/pdf",
                                "Business card (print PDF)")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("PNG Front", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            val bmp = withContext(Dispatchers.Default) {
                                exportBitmap("front") }
                            val ok = withContext(Dispatchers.IO) {
                                savePngToGallery(context, bmp,
                                    "business-card-front-${System.currentTimeMillis()}.png") }
                            autoSave(bmp, "Business card (front)", "-front")
                            toast(if (ok) "Front PNG saved to Pictures/DigitalRoom + Assets"
                                else "Gallery save failed — kept in Assets")
                        }
                    }
                    PillButton("PNG Back", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            val bmp = withContext(Dispatchers.Default) {
                                exportBitmap("back") }
                            val ok = withContext(Dispatchers.IO) {
                                savePngToGallery(context, bmp,
                                    "business-card-back-${System.currentTimeMillis()}.png") }
                            autoSave(bmp, "Business card (back)", "-back")
                            toast(if (ok) "Back PNG saved to Pictures/DigitalRoom + Assets"
                                else "Gallery save failed — kept in Assets")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Share PNG ($side)", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            val bmp = withContext(Dispatchers.Default) {
                                exportBitmap(side) }
                            val file = withContext(Dispatchers.IO) {
                                val dir = File(context.cacheDir, "exports")
                                    .apply { mkdirs() }
                                File(dir, "business-card-$side-" +
                                    "${System.currentTimeMillis()}.png")
                                    .also { f -> FileOutputStream(f).use { out ->
                                        bmp.compress(Bitmap.CompressFormat.PNG,
                                            100, out) } } }
                            autoSave(bmp, "Business card ($side)", "-$side")
                            shareFile(context, file, "image/png", "Business card")
                        }
                    }
                    PillButton("Save to Assets", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            autoSave(withContext(Dispatchers.Default) {
                                exportBitmap("front") },
                                "Business card (front)", "-front")
                            autoSave(withContext(Dispatchers.Default) {
                                exportBitmap("back") },
                                "Business card (back)", "-back")
                            toast("Front + back saved to Assets ✓")
                        }
                    }
                }
                Text("PDF: front + back pages, 85×55 mm trim, 3 mm bleed, " +
                    "crop marks. PNG: 1004×650 px (300 dpi). Give the PDF " +
                    "to your print shop as-is.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 10.dp))

                SectionLabel("Generate with AI")
                if (!hasImageKey) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Generate with AI needs an image key",
                            fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Add a Google Gemini or OpenAI key in Workspace " +
                            "to generate a concept design with AI. The manual " +
                            "export above is print-exact and works without " +
                            "any key.", color = Muted, fontSize = 13.sp,
                            lineHeight = 18.sp)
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
                                    businessCardAiPrompt(data, tpl, style),
                                    d.apiKeys, d.defaultTextProvider, "3:2")) {
                                    is Ai.Result.Ok -> {
                                        val bmp = BitmapFactory.decodeByteArray(
                                            r.value.bytes, 0, r.value.bytes.size)
                                        aiBitmap = bmp
                                        if (bmp != null) {
                                            autoSave(bmp, "Business card (AI)",
                                                "-ai-${r.value.bytes.contentHashCode()}")
                                            toast("AI design saved to Assets")
                                        } else toast("AI returned an unreadable image")
                                    }
                                    is Ai.Result.Err -> toast(r.message)
                                }
                                aiBusy = false
                            }
                        }
                    }
                    Text("AI makes a concept image — check every letter " +
                        "before printing. Manual export is exact.",
                        color = Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
                aiBitmap?.let { bmp ->
                    Spacer(Modifier.height(14.dp))
                    Text("AI version", fontWeight = FontWeight.SemiBold, color = Ink)
                    Spacer(Modifier.height(8.dp))
                    Image(bmp.asImageBitmap(), "AI generated business card",
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.FillWidth)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Save AI PNG", Modifier.weight(1f)) {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    savePngToGallery(context, bmp,
                                        "business-card-ai-${System.currentTimeMillis()}.png") }
                                toast(if (ok) "Saved to Pictures/DigitalRoom"
                                    else "Save failed")
                            }
                        }
                        PillButton("Share AI PNG", Modifier.weight(1f), dark = false) {
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    val dir = File(context.cacheDir, "exports")
                                        .apply { mkdirs() }
                                    File(dir, "business-card-ai-" +
                                        "${System.currentTimeMillis()}.png")
                                        .also { f -> FileOutputStream(f).use { out ->
                                            bmp.compress(Bitmap.CompressFormat.PNG,
                                                100, out) } } }
                                shareFile(context, file, "image/png",
                                    "Business card (AI)")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    previewTpl?.let { t ->
        TemplatePreviewDialog(
            title = t.name,
            subtitle = "Business card template · ${t.category} — ${t.blurb}",
            d = d, toast = toast,
            onClose = { previewTpl = null },
            onUse = { useTemplate(t); previewTpl = null },
            onUseDemo = {
                applyData(BUSINESS_CARD_DEMO); useTemplate(t)
                previewTpl = null; toast("Demo data loaded — edit and export")
            },
            goWorkspace = goWorkspace
        ) { demo ->
            val shownData = if (demo) BUSINESS_CARD_DEMO else data
            val shownStyle = businessCardStyleFor(t)
            val tf = remember(t.id, fontVersion) {
                businessCardTypefaces(context, t.fontId) }
            for (previewSide in listOf("front", "back")) {
                Text(previewSide.replaceFirstChar { it.uppercase() },
                    fontWeight = FontWeight.SemiBold, color = Ink,
                    fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                val bmp by produceState<Bitmap?>(null, t.id, demo, shownData,
                        previewSide, photo, logo) {
                    value = withContext(Dispatchers.Default) {
                        renderBusinessCardBitmap(shownData, shownStyle,
                            if (demo) null else photo,
                            if (demo) null else logo,
                            tf.first, tf.second, previewSide, widthPx = 816) }
                }
                bmp?.let { Image(it.asImageBitmap(),
                    "${t.name} $previewSide preview",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.FillWidth) }
                Spacer(Modifier.height(14.dp))
            }
            Text(if (demo) "Demo data — tap \"Use with demo data\" to load " +
                    "it into the editor."
                else "Your current details in this template.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

/** Colour swatch row (shared DESIGN_COLOR_SWATCHES palette). */
@Composable
private fun BcSwatchRow(selectedHex: String, onPick: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(DESIGN_COLOR_SWATCHES, key = { it.second }) { (_, hex) ->
            val selected = selectedHex.equals(hex, true)
            Box(Modifier.size(38.dp).clip(CircleShape)
                .background(Color(parseDesignColor(hex, 0xFFFFFFFF.toInt())))
                .border(if (selected) 3.dp else 1.dp,
                    if (selected) Ink else Hairline, CircleShape)
                .clickable { onPick(hex) })
        }
    }
}
