package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.round

// =====================================================================
// v0.6.0 "Plan & sell" — Calendar Pro, Bulk Schedule + CSV, Post Preview,
// Trends, SEO Toolkit, Keywords, Landing Page, UTM + QR, Competitors,
// Reports, Invoices. Honest states only: best-times are labelled general
// guidance, keyword ideas carry no invented search volume, competitor
// analysis uses only notes the user typed (no scraping).
// =====================================================================

// ---------- Pure logic (unit-tested) ----------

/** Hand-rolled CSV parser: quoted fields, escaped quotes, CRLF. */
fun parseCsv(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var inQuotes = false
    var i = 0
    fun endCell() { row.add(cell.toString()); cell.clear() }
    fun endRow() { endCell(); if (row.any { it.isNotBlank() }) rows.add(row); row = mutableListOf() }
    while (i < text.length) {
        val c = text[i]
        when {
            inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
            c == '"' -> inQuotes = !inQuotes
            !inQuotes && c == ',' -> endCell()
            !inQuotes && (c == '\n' || c == '\r') -> {
                if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                endRow()
            }
            else -> cell.append(c)
        }
        i++
    }
    if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
    return rows
}

data class BulkRow(val caption: String, val epochMillis: Long, val platforms: List<String>)

private val BULK_DATE_FORMATS = listOf(
    "yyyy-MM-dd HH:mm", "yyyy-MM-dd h:mm a", "yyyy-MM-dd",
    "dd/MM/yyyy HH:mm", "dd/MM/yyyy", "MM/dd/yyyy HH:mm"
)

fun parseBulkDate(raw: String): Long? {
    val s = raw.trim()
    for (f in BULK_DATE_FORMATS) {
        try {
            val fmt = SimpleDateFormat(f, Locale.US).apply { isLenient = false }
            val pos = java.text.ParsePosition(0)
            val date = fmt.parse(s, pos)
            if (date != null && pos.index == s.length) return date.time
        } catch (_: Exception) { }
    }
    // ISO-ish with T
    return try {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).parse(s.replace("Z", ""))?.time
    } catch (_: Exception) { null }
}

/**
 * Parse bulk-schedule CSV. Columns: caption,date[,platforms] where date is
 * "yyyy-MM-dd HH:mm" and platforms are separated by ; or |.
 * A header row containing "caption" is skipped. Returns rows + skipped count.
 */
fun parseBulkCsv(text: String): Pair<List<BulkRow>, Int> {
    val rows = parseCsv(text)
    val out = mutableListOf<BulkRow>()
    var skipped = 0
    rows.forEachIndexed { idx, cols ->
        if (idx == 0 && cols.any { it.trim().equals("caption", true) }) return@forEachIndexed
        val caption = cols.getOrNull(0)?.trim().orEmpty()
        val whenMs = cols.getOrNull(1)?.let { parseBulkDate(it) }
        if (caption.isBlank() || whenMs == null) { skipped++; return@forEachIndexed }
        val platforms = cols.getOrNull(2)?.split(';', '|')
            ?.map { it.trim() }
            ?.mapNotNull { p -> SOCIAL_PLATFORMS.firstOrNull { it.equals(p, true) } }
            ?.distinct() ?: emptyList()
        out += BulkRow(caption, whenMs, platforms)
    }
    return out to skipped
}

const val BULK_CSV_TEMPLATE =
    "caption,date,platforms\n" +
    "\"New product launch is live!\",2026-12-25 10:00,Instagram;Facebook\n" +
    "\"Behind the scenes of our work\",2026-12-26 18:30,TikTok\n" +
    "\"Weekend offer — message us to order\",2026-12-27 09:00,Instagram;Threads"

/** Build a UTM-tagged URL. Blank params are omitted; values URL-encoded. */
fun buildUtmUrl(base: String, source: String, medium: String, campaign: String,
                term: String = "", content: String = ""): String {
    val b = base.trim()
    if (b.isBlank()) return ""
    val withScheme = if (b.contains("://")) b else "https://$b"
    val params = listOf(
        "utm_source" to source, "utm_medium" to medium, "utm_campaign" to campaign,
        "utm_term" to term, "utm_content" to content
    ).filter { it.second.isNotBlank() }
        .joinToString("&") { (k, v) ->
            "$k=" + URLEncoder.encode(v.trim(), "UTF-8").replace("+", "%20")
        }
    if (params.isEmpty()) return withScheme
    val sep = if (withScheme.contains('?')) "&" else "?"
    return withScheme + sep + params
}

fun round2(v: Double): Double = round(v * 100) / 100.0

data class InvoiceTotals(val subtotal: Double, val tax: Double, val total: Double,
                         val shipping: Double = 0.0)

fun invoiceTotals(items: List<InvoiceItem>, taxPercent: Double, discount: Double,
                  shipping: Double = 0.0): InvoiceTotals {
    val subtotal = round2(items.sumOf { it.qty * it.rate })
    val taxable = (subtotal - discount).coerceAtLeast(0.0)
    val tax = round2(taxable * taxPercent / 100.0)
    val ship = round2(shipping.coerceAtLeast(0.0))
    return InvoiceTotals(subtotal, tax, round2(taxable + tax + ship), ship)
}

fun money(amount: Double, currency: String): String =
    "$currency " + String.format(Locale.US, "%,.2f", amount)

fun invoiceText(inv: Invoice, brandName: String,
                profile: BusinessProfile = BusinessProfile()): String {
    val t = invoiceTotals(inv.items, inv.taxPercent, inv.discount, inv.shipping)
    val sb = StringBuilder()
    sb.appendLine("${inv.type.uppercase()} ${inv.number}")
    sb.appendLine("From: ${profile.name.ifBlank { brandName }}")
    if (profile.address.isNotBlank()) sb.appendLine(profile.address)
    if (profile.contact.isNotBlank()) sb.appendLine(profile.contact)
    if (profile.taxId.isNotBlank()) sb.appendLine("Tax ID: ${profile.taxId}")
    sb.appendLine("To: ${inv.client}")
    if (inv.clientAddress.isNotBlank()) sb.appendLine(inv.clientAddress)
    if (inv.clientContact.isNotBlank()) sb.appendLine(inv.clientContact)
    if (inv.clientTaxId.isNotBlank()) sb.appendLine("Client Tax ID: ${inv.clientTaxId}")
    sb.appendLine("Date: ${fmtDate(inv.createdAt)}")
    if (inv.dueAt > 0) sb.appendLine("Due: ${fmtDate(inv.dueAt)}")
    sb.appendLine()
    inv.items.forEach {
        sb.appendLine("• ${it.description} — ${trimNum(it.qty)} × ${money(it.rate, inv.currency)} = ${money(it.qty * it.rate, inv.currency)}")
    }
    sb.appendLine()
    sb.appendLine("Subtotal: ${money(t.subtotal, inv.currency)}")
    if (inv.discount > 0) sb.appendLine("Discount: -${money(inv.discount, inv.currency)}")
    if (inv.taxPercent > 0) sb.appendLine("Tax (${trimNum(inv.taxPercent)}%): ${money(t.tax, inv.currency)}")
    if (t.shipping > 0) sb.appendLine("Shipping: ${money(t.shipping, inv.currency)}")
    sb.appendLine("TOTAL: ${money(t.total, inv.currency)}")
    if (inv.paidAmount > 0) {
        sb.appendLine("Paid: ${money(inv.paidAmount, inv.currency)}")
        sb.appendLine("BALANCE DUE: ${money(balanceDue(inv), inv.currency)}")
    }
    if (profile.paymentDetails.isNotBlank()) {
        sb.appendLine(); sb.appendLine("Payment: ${profile.paymentDetails}") }
    if (inv.note.isNotBlank()) { sb.appendLine(); sb.appendLine(inv.note) }
    return sb.toString().trim()
}

fun trimNum(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString()
    else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

/** General best-time guidance per platform — labelled as guidance, not account data. */
fun bestTimes(platform: String): List<String> = when (platform) {
    "Instagram" -> listOf("Tue–Thu 11 AM–1 PM", "Weekdays 7–9 PM", "Sat 10 AM")
    "Facebook" -> listOf("Weekdays 9 AM–12 PM", "Wed 11 AM", "Sun 1 PM")
    "TikTok" -> listOf("Tue–Thu 6–9 PM", "Fri 5 PM", "Sun 9 AM")
    "YouTube" -> listOf("Thu–Sat 12–3 PM", "Weekdays 6–8 PM")
    "Threads" -> listOf("Weekdays 8–10 AM", "Lunch 12–1 PM")
    "LinkedIn" -> listOf("Tue–Thu 8–10 AM", "Wed 12 PM")
    "Pinterest" -> listOf("Evenings 8–11 PM", "Sat morning")
    "X" -> listOf("Weekdays 9 AM–12 PM", "Wed 9 AM")
    else -> listOf("Weekdays 9 AM–12 PM", "Evenings 7–9 PM")
}

/** Monday-first offset (0=Mon) of the 1st of a month, and days in month. */
fun monthShape(year: Int, month: Int): Pair<Int, Int> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, 1)
    }
    val dow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
    val offset = (dow + 5) % 7 // Mon=0
    return offset to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun sameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
        ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

/** FAQPage JSON-LD from Q/A pairs, properly escaped. */
fun faqSchemaJson(pairs: List<Pair<String, String>>): String {
    val entities = JSONArray()
    pairs.forEach { (q, a) ->
        entities.put(JSONObject().apply {
            put("@type", "Question"); put("name", q)
            put("acceptedAnswer", JSONObject().apply {
                put("@type", "Answer"); put("text", a)
            })
        })
    }
    return JSONObject().apply {
        put("@context", "https://schema.org"); put("@type", "FAQPage")
        put("mainEntity", entities)
    }.toString(2)
}

/** Parse "Q: ... / A: ..." lines from an AI reply. */
fun parseQaPairs(text: String): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    var q: String? = null
    val a = StringBuilder()
    fun flush() {
        val qq = q
        if (qq != null && a.isNotBlank()) out += qq to a.toString().trim()
        a.clear()
    }
    for (line in text.lines()) {
        val t = line.trim().removePrefix("-").trim()
        when {
            t.startsWith("Q:", true) || t.startsWith("Q.", true) -> {
                flush(); q = t.drop(2).trim()
            }
            t.startsWith("A:", true) || t.startsWith("A.", true) -> a.append(t.drop(2).trim())
            q != null && t.isNotBlank() -> a.append(" ").append(t)
        }
    }
    flush()
    return out
}

/** Client report from REAL local counts only. days<=0 means all time. */
fun reportText(d: AppData, days: Int, now: Long = System.currentTimeMillis()): String {
    val from = if (days > 0) now - days * 86_400_000L else 0L
    val period = if (days > 0) "Last $days days" else "All time"
    val posts = d.posts.filter { it.epochMillis >= from }
    val drafts = d.drafts.filter { it.updated >= from }
    val sb = StringBuilder()
    sb.appendLine("DigitalRoom report — ${d.activeBrand.name}")
    sb.appendLine("Period: $period · Generated ${fmtDate(now)}")
    sb.appendLine()
    sb.appendLine("• Scheduled posts: ${posts.count { it.status == "Scheduled" }}")
    sb.appendLine("• Waiting approval: ${posts.count { it.status == "Needs approval" }}")
    sb.appendLine("• Ready to post: ${posts.count { it.status == "Ready to post" }}")
    sb.appendLine("• Blog drafts created/updated: ${drafts.size}")
    sb.appendLine("• Saved captions: ${d.savedCaptions.size}")
    sb.appendLine("• Saved tool outputs: ${d.savedSnippets.size}")
    sb.appendLine("• Social accounts set up: ${d.socialAccounts.size}" +
        if (d.socialAccounts.isNotEmpty())
            " (${d.socialAccounts.joinToString(", ") { "${it.platform} ${it.handle}" }})" else "")
    sb.appendLine("• Websites connected: ${d.wpSites.size}")
    sb.appendLine("• Media assets: ${d.assets.size}")
    val byPlatform = posts.flatMap { it.platforms }.groupingBy { it }.eachCount()
    if (byPlatform.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine("Posts by platform:")
        byPlatform.entries.sortedByDescending { it.value }
            .forEach { sb.appendLine("• ${it.key}: ${it.value}") }
    }
    sb.appendLine()
    sb.appendLine("Note: counts are from work planned/created in DigitalRoom. " +
        "Reach/engagement analytics need connected platform accounts.")
    return sb.toString().trim()
}

// ---------- PDF + share helpers ----------
fun writePdf(context: Context, fileName: String, title: String, body: String): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, fileName)
    val doc = PdfDocument()
    val pageW = 595; val pageH = 842; val margin = 48f
    val titlePaint = Paint().apply { textSize = 20f; isFakeBoldText = true; color = 0xFF0A0A0A.toInt() }
    val bodyPaint = Paint().apply { textSize = 12.5f; color = 0xFF1E1E1E.toInt() }
    val limePaint = Paint().apply { color = 0xFF111111.toInt() }
    val maxWidth = pageW - margin * 2
    val lines = mutableListOf<String>()
    body.lines().forEach { raw ->
        if (raw.isBlank()) { lines.add(""); return@forEach }
        var rest = raw
        while (rest.isNotEmpty()) {
            val n = bodyPaint.breakText(rest, true, maxWidth, null)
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
    var pageNum = 1
    var idx = 0
    while (idx < lines.size || pageNum == 1) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        val canvas = page.canvas
        canvas.drawRect(0f, 0f, pageW.toFloat(), 14f, limePaint)
        var y = margin + 14f
        if (pageNum == 1) {
            canvas.drawText(title, margin, y, titlePaint); y += 34f
        }
        while (idx < lines.size && y < pageH - margin) {
            canvas.drawText(lines[idx], margin, y, bodyPaint)
            y += 19f; idx++
        }
        doc.finishPage(page)
        pageNum++
        if (idx >= lines.size) break
    }
    file.outputStream().use { doc.writeTo(it) }
    doc.close()
    return file
}

fun shareFile(context: Context, file: File, mime: String, chooserTitle: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}

fun shareText(context: Context, text: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}

/** QR bitmap via ZXing core. Returns null if the content cannot be encoded. */
fun qrBitmap(content: String, sizePx: Int = 640): Bitmap? = try {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) for (y in 0 until sizePx) {
        bmp.setPixel(x, y, if (matrix.get(x, y)) 0xFF0A0A0A.toInt() else 0xFFFFFFFF.toInt())
    }
    bmp
} catch (_: Exception) { null }

// ---------- Prompt builders ----------
private const val LANG_RULE_PS =
    "Write in the same language as the user's input (if the input is Romanized Nepali, reply in Romanized Nepali). Never invent prices, discounts, statistics or fake claims."

fun trendIdeasPrompt(t: TrendNote): String = """
    Turn this trend into content ideas for a social media manager.
    Trend: ${t.title} (platform: ${t.platform})
    ${if (t.note.isNotBlank()) "Notes: ${t.note}" else ""}
    ${if (t.link.isNotBlank()) "Link: ${t.link}" else ""}
    Give 5 numbered ideas. Each: hook line, format (Reel/carousel/post/story), and a one-line caption angle.
    $LANG_RULE_PS
""".trimIndent()

fun metaPrompt(topic: String, keyword: String): String = """
    Write SEO meta options for a page. Topic: $topic. Primary keyword: $keyword.
    Output EXACTLY these sections:
    ===META TITLES===
    5 numbered meta titles, each 50-60 characters, keyword near the start, no clickbait lies.
    ===META DESCRIPTIONS===
    5 numbered meta descriptions, each 140-160 characters, with a soft call to action.
    ===URL SLUGS===
    3 numbered short lowercase hyphenated slugs.
    $LANG_RULE_PS
""".trimIndent()

fun faqPrompt(topic: String): String = """
    Write 6 frequently asked questions and helpful answers about: $topic.
    Format each exactly as:
    Q: the question
    A: a 2-3 sentence honest answer
    No invented prices or statistics. $LANG_RULE_PS
""".trimIndent()

fun internalLinksPrompt(topic: String, targets: List<String>): String = """
    Suggest internal links for a blog post about: $topic.
    Existing pages/posts you may link to (use ONLY these, exact titles):
    ${targets.joinToString("\n") { "- $it" }}
    For each suggestion give: anchor text → target title, and where in the article it fits.
    Numbered list, maximum 6. If none fit well, say so honestly. $LANG_RULE_PS
""".trimIndent()

fun keywordPrompt(seed: String, niche: String): String = """
    Build a keyword plan from this seed keyword: "$seed".
    ${if (niche.isNotBlank()) "Niche/business: $niche" else ""}
    Output EXACTLY these sections:
    ===CLUSTERS===
    4-6 keyword clusters. For each: cluster name, then 4-6 related keyword phrases people might search.
    ===SEARCH INTENT===
    For each cluster: intent (informational / commercial / transactional / navigational) and why.
    ===CONTENT IDEAS===
    6 numbered content ideas mapped to clusters (blog, video or social format each).
    IMPORTANT: do NOT invent search volume, difficulty scores or traffic numbers — you do not have that data.
    $LANG_RULE_PS
""".trimIndent()

fun landingPrompt(product: String, audience: String, goal: String): String = """
    Write landing page copy. Product/service: $product.
    Audience: ${audience.ifBlank { "general" }}. Goal: $goal.
    Output EXACTLY these sections:
    ===HERO===
    Headline (under 10 words), sub-headline (1-2 lines), primary CTA button text.
    ===BENEFITS===
    4 numbered benefits: bold benefit title + one supporting line each. Real benefits only, no invented proof.
    ===HOW IT WORKS===
    3 numbered simple steps.
    ===FAQ===
    4 questions with short answers, format Q: / A: on separate lines.
    ===FINAL CTA===
    Closing headline + one line + CTA button text.
    $LANG_RULE_PS
""".trimIndent()

fun competitorPrompt(c: Competitor, myBrand: String): String = """
    Analyse this competitor for "$myBrand" using ONLY the notes below. You cannot browse or scrape;
    if the notes are thin, say what extra info would help instead of inventing facts.
    Competitor: ${c.name}
    ${if (c.website.isNotBlank()) "Website: ${c.website}" else ""}
    ${if (c.handles.isNotBlank()) "Social handles: ${c.handles}" else ""}
    Notes from observation:
    ${c.notes}
    Output EXACTLY these sections:
    ===WHAT THEY DO WELL===
    Numbered points based only on the notes.
    ===GAPS WE CAN USE===
    Numbered gaps/opportunities for $myBrand.
    ===CONTENT ANGLES TO TRY===
    5 numbered content ideas that differentiate us.
    ===WATCH LIST===
    What to observe next (specific things to note down).
    $LANG_RULE_PS
""".trimIndent()

fun reportSummaryPrompt(report: String): String = """
    Write a short, professional client summary (120-180 words) from this activity report.
    Mention only numbers that appear in the report. No invented reach, sales or growth claims.
    End with 3 suggested next steps as a numbered list.
    Report:
    $report
    $LANG_RULE_PS
""".trimIndent()

// ---------- Calendar Pro (upgrade of Calendar tab) ----------
@Composable
fun CalendarProScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                      go: (Sub) -> Unit, toast: (String) -> Unit) {
    var view by rememberRestoredValue("calendar-view", "Month") // Month | Week | List
    var cursor by rememberRestoredValue("calendar-cursor", System.currentTimeMillis())
    var selectedDay by rememberRestoredValue("calendar-selected-day", System.currentTimeMillis())
    val cal = Calendar.getInstance().apply { timeInMillis = cursor }
    val year = cal.get(Calendar.YEAR); val month = cal.get(Calendar.MONTH)
    val monthName = SimpleDateFormat("MMMM yyyy", appLocale()).format(Date(cursor))
    val today = System.currentTimeMillis()

    fun shift(amount: Int) {
        val c = Calendar.getInstance().apply { timeInMillis = cursor }
        when (view) {
            "Month" -> c.add(Calendar.MONTH, amount)
            "Week" -> c.add(Calendar.DAY_OF_YEAR, amount * 7)
            else -> c.add(Calendar.DAY_OF_YEAR, amount * 7)
        }
        cursor = c.timeInMillis
    }

    Screen(tr("calendar")) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            PillButton("+ " + tr("new_post"), Modifier.weight(1f)) { go(Sub.Composer(null)) }
            PillButton(tr("bulk_add"), Modifier.weight(1f), dark = false) { go(Sub.BulkSchedule) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Month", "Week", "List").forEach { v ->
                Chip(tr(v.lowercase()), view == v) { view = v } }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(32.dp))
            .background(Soft).padding(horizontal = 16.dp, vertical = 14.dp)) {
            LazyColumn(state = rememberRestoredLazyListState("tab-calendar")) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(when (view) {
                            "Month" -> monthName
                            "Week" -> tr("week") + " · " + SimpleDateFormat("d MMM", appLocale())
                                .format(Date(weekStart(cursor)))
                            else -> tr("all_posts")
                        }, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = { shift(-1) }) {
                            Icon(Icons.Filled.ChevronLeft, "Previous", tint = Color.White) }
                        TextButton(onClick = { cursor = today; selectedDay = today }) {
                            Text(tr("today"), color = Accent, fontWeight = FontWeight.SemiBold) }
                        IconButton(onClick = { shift(1) }) {
                            Icon(Icons.Filled.ChevronRight, "Next", tint = Color.White) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (view == "Month") {
                    item {
                        val (offset, days) = monthShape(year, month)
                        Row(Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                                Text(it, color = MutedOnBlack, fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val cells: List<Int?> = List(offset) { null } + (1..days).toList()
                        cells.chunked(7).forEach { week ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                week.forEach { day ->
                                    if (day == null) Spacer(Modifier.weight(1f))
                                    else {
                                        val dayMs = Calendar.getInstance().apply {
                                            set(year, month, day, 12, 0, 0)
                                        }.timeInMillis
                                        val count = d.posts.count { sameDay(it.epochMillis, dayMs) }
                                        val isSel = sameDay(dayMs, selectedDay)
                                        val isToday = sameDay(dayMs, today)
                                        Column(
                                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                                .background(if (isSel) Accent else Charcoal)
                                                .clickable { selectedDay = dayMs }
                                                .padding(vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("$day", fontSize = 14.sp,
                                                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (isSel) OnAccent else Ink)
                                            Text(if (count > 0) "●".repeat(count.coerceAtMost(3)) else " ",
                                                fontSize = 8.sp, lineHeight = 10.sp,
                                                color = if (isSel) OnAccent else Accent)
                                        }
                                    }
                                }
                                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(fmtDate(selectedDay), color = Ink, fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                    }
                    val dayPosts = d.posts.filter { sameDay(it.epochMillis, selectedDay) }
                        .sortedBy { it.epochMillis }
                    if (dayPosts.isEmpty()) item {
                        Text("No posts this day. Tap + New post or Bulk add.",
                            color = MutedOnBlack, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                    } else items(dayPosts, key = { it.id }, contentType = { "post" }) { p -> PostRow(d, p, update, go, toast) }
                } else if (view == "Week") {
                    val start = weekStart(cursor)
                    (0..6).forEach { i ->
                        val dayMs = start + i * 86_400_000L
                        val dayPosts = d.posts.filter { sameDay(it.epochMillis, dayMs) }
                            .sortedBy { it.epochMillis }
                        item {
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(SimpleDateFormat("EEE d MMM", appLocale())
                                    .format(Date(dayMs)),
                                    color = if (sameDay(dayMs, today)) Accent else Ink,
                                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f))
                                Text("${dayPosts.size} post(s)", color = MutedOnBlack, fontSize = 12.sp)
                            }
                            if (dayPosts.isEmpty())
                                Text("—", color = MutedOnBlack, fontSize = 13.sp)
                        }
                        items(dayPosts, key = { it.id }, contentType = { "post" }) { p -> PostRow(d, p, update, go, toast) }
                    }
                } else {
                    if (d.posts.isEmpty()) item {
                        Text("Nothing scheduled yet. Posts you schedule appear here, grouped by day.",
                            color = MutedOnBlack, fontSize = 13.sp)
                    }
                    val grouped = d.posts.sortedBy { it.epochMillis }.groupBy { fmtDate(it.epochMillis) }
                    grouped.forEach { (day, posts) ->
                        item { SectionLabel(day, color = Ink) }
                        items(posts, key = { it.id }, contentType = { "post" }) { p -> PostRow(d, p, update, go, toast) }
                    }
                }
                item {
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                        .background(Charcoal).padding(18.dp)) {
                        Text(tr("best_times"), color = Ink, fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("General guidance for each platform — not your account's analytics. " +
                            "Your own audience may differ; watch what works and adjust.",
                            color = MutedOnBlack, fontSize = 12.sp, lineHeight = 17.sp)
                        Spacer(Modifier.height(10.dp))
                        SOCIAL_PLATFORMS.forEach { platform ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Text(platform, color = Accent, fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold, modifier = Modifier.width(96.dp))
                                Text(bestTimes(platform).joinToString(" · "),
                                    color = Ink, fontSize = 13.sp, lineHeight = 17.sp,
                                    modifier = Modifier.weight(1f))
                            }
                        }
                        if (d.posts.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Your queue: ${d.posts.count { it.status == "Scheduled" }} scheduled, " +
                                "${d.posts.count { it.status == "Needs approval" }} waiting approval, " +
                                "${d.posts.count { it.status == "Ready to post" }} ready to post.",
                                color = MutedOnBlack, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

fun weekStart(ms: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    val dow = c.get(Calendar.DAY_OF_WEEK)
    val back = (dow + 5) % 7
    c.add(Calendar.DAY_OF_YEAR, -back)
    c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

// ---------- Bulk Schedule + CSV (upgrade of Composer/Calendar queue) ----------
@Composable
fun BulkScheduleScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                       back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var mode by remember { mutableStateOf("CSV") } // CSV | Lines
    var csvText by remember { mutableStateOf("") }
    var linesText by remember { mutableStateOf("") }
    var startInDays by remember { mutableStateOf("1") }
    var timeText by remember { mutableStateOf("10:00") }
    var everyDays by remember { mutableStateOf("1") }
    var selectedAccounts by remember { mutableStateOf<Set<String>>(emptySet()) }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                csvText = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.readText() ?: ""
                toast("CSV loaded — check the preview below")
            } catch (_: Exception) { toast("Could not read that file") }
        }
    }
    val (csvRows, csvSkipped) = remember(csvText) {
        if (csvText.isBlank()) emptyList<BulkRow>() to 0 else parseBulkCsv(csvText)
    }
    val lineRows = remember(linesText, startInDays, timeText, everyDays) {
        val captions = linesText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val start = startInDays.toIntOrNull()?.coerceIn(0, 365) ?: 1
        val every = everyDays.toIntOrNull()?.coerceIn(1, 30) ?: 1
        val parts = timeText.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 10
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        captions.mapIndexed { i, caption ->
            val c = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, start + i * every)
                set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            BulkRow(caption, c.timeInMillis, emptyList())
        }
    }
    val rows = if (mode == "CSV") csvRows else lineRows
    val status = if (d.publishingMode == "Approval") "Needs approval" else "Scheduled"

    Screen("Bulk Schedule", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("bulk-schedule")) {
            item {
                Text("Queue many posts at once into Calendar. Status will be \"$status\" " +
                    "(${d.publishingMode} mode). Nothing posts automatically — direct API " +
                    "posting still needs the account-connect phase.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("CSV import", mode == "CSV") { mode = "CSV" }
                    Chip("One per line", mode == "Lines") { mode = "Lines" }
                }
                Spacer(Modifier.height(12.dp))
                if (mode == "CSV") {
                    Field(csvText, { csvText = it },
                        "Paste CSV: caption,date,platforms", singleLine = false, minLines = 6)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Import CSV file", Modifier.weight(1f), dark = false) {
                            filePicker.launch(arrayOf("text/*", "text/csv", "*/*")) }
                        PillButton("Copy template", Modifier.weight(1f), dark = false) {
                            clipboard.setText(AnnotatedString(BULK_CSV_TEMPLATE))
                            toast("Template copied — edit dates, then paste back")
                        }
                    }
                    Text("Date format: 2026-12-25 10:00. Platforms separated by ; " +
                        "(Instagram;Facebook). Wrap captions containing commas in \"quotes\".",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 8.dp))
                    if (csvText.isNotBlank())
                        Text("Preview: ${csvRows.size} valid row(s)" +
                            if (csvSkipped > 0) ", $csvSkipped skipped (bad caption/date)" else "",
                            color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 8.dp))
                } else {
                    Field(linesText, { linesText = it },
                        "One caption per line", singleLine = false, minLines = 6)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field(startInDays, { startInDays = it }, "Start in (days)",
                            modifier = Modifier.weight(1f))
                        Field(timeText, { timeText = it }, "Time (HH:mm)",
                            modifier = Modifier.weight(1f))
                        Field(everyDays, { everyDays = it }, "Every (days)",
                            modifier = Modifier.weight(1f))
                    }
                    if (lineRows.isNotEmpty())
                        Text("Preview: ${lineRows.size} post(s), first ${fmtDateTime(lineRows.first().epochMillis)}, " +
                            "last ${fmtDateTime(lineRows.last().epochMillis)}",
                            color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 8.dp))
                }
                SectionLabel("Accounts for these posts")
                if (d.socialAccounts.isEmpty()) {
                    Text("No accounts yet — connect accounts in Workspace → Social accounts, " +
                        "or queue with platform names only from the CSV.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                } else {
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        d.socialAccounts.forEach { acc ->
                            Row(Modifier.clip(RoundedCornerShape(50))
                                .background(if (acc.id in selectedAccounts) Accent else Soft)
                                .clickable {
                                    selectedAccounts = if (acc.id in selectedAccounts)
                                        selectedAccounts - acc.id else selectedAccounts + acc.id
                                }
                                .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                PlatformIcon(acc.platform, 26)
                                Spacer(Modifier.width(8.dp))
                                Text("${acc.platform} ${acc.handle}", fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (acc.id in selectedAccounts) OnAccent else Ink)
                            }
                        }
                    }
                    Text("Selected accounts apply to every row. CSV platform names are kept too.",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(16.dp))
                PillButton("Create ${rows.size} post(s)", Modifier.fillMaxWidth()) {
                    if (rows.isEmpty()) { toast("Nothing valid to schedule yet"); return@PillButton }
                    val accountPlatforms = d.socialAccounts
                        .filter { it.id in selectedAccounts }.map { it.platform }
                    val newPosts = rows.map { r ->
                        Post(newId(), r.caption,
                            (r.platforms + accountPlatforms).distinct(),
                            d.activeBrandId, r.epochMillis, status,
                            accountIds = selectedAccounts.toList())
                    }
                    update { it.copy(posts = (it.posts + newPosts).sortedBy { p -> p.epochMillis }) }
                    toast("${newPosts.size} post(s) added to Calendar as $status")
                    back()
                }
                if (rows.isNotEmpty()) {
                    SectionLabel("Preview")
                    rows.take(10).forEach { r ->
                        CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            Text(r.caption, fontSize = 14.sp, lineHeight = 19.sp, color = Ink, maxLines = 2)
                            Text(fmtDateTime(r.epochMillis) +
                                if (r.platforms.isNotEmpty()) " · " + r.platforms.joinToString(", ") else "",
                                color = Muted, fontSize = 12.sp)
                        }
                    }
                    if (rows.size > 10)
                        Text("…and ${rows.size - 10} more", color = Muted, fontSize = 13.sp)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Post Preview mockups (Composer + Calendar) ----------
@Composable
fun PostPreviewDialog(caption: String, mediaUris: List<String>, handle: String,
                      platforms: List<String>, onClose: () -> Unit) {
    val options = listOf("Instagram", "Facebook", "TikTok")
    var platform by remember {
        mutableStateOf(options.firstOrNull { it in platforms } ?: "Instagram") }
    val name = handle.ifBlank { "@yourbrand" }
    AlertDialog(onDismissRequest = onClose, containerColor = Card,
        title = { Text("Post preview", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { p -> Chip(p, platform == p) { platform = p } }
                }
                Spacer(Modifier.height(14.dp))
                when (platform) {
                    "TikTok" -> TikTokMock(caption, mediaUris, name)
                    "Facebook" -> FacebookMock(caption, mediaUris, name)
                    else -> InstagramMock(caption, mediaUris, name)
                }
                Spacer(Modifier.height(10.dp))
                Text("Mockup only — the real app may crop media and text slightly differently.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        },
        confirmButton = {
            PillButton("Done") { onClose() }
        })
}

@Composable
private fun AvatarCircle(name: String, size: Int = 40) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(TrueBlack), Alignment.Center) {
        Text(name.removePrefix("@").take(1).uppercase(), color = Accent,
            fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
private fun MockMedia(mediaUris: List<String>, ratio: Float) {
    if (mediaUris.isNotEmpty()) {
        AsyncImage(Uri.parse(mediaUris.first()), "Post media",
            Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Crop)
        if (mediaUris.size > 1)
            Text("1/${mediaUris.size} · carousel", color = Muted, fontSize = 12.sp,
                modifier = Modifier.padding(top = 6.dp))
    } else {
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(16.dp))
            .background(Soft), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Image, null, tint = Muted, modifier = Modifier.size(34.dp))
                Text("No media attached", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun InstagramMock(caption: String, mediaUris: List<String>, name: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White)
        .padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle(name)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = TrueBlack, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Original audio", color = Color(0xFF4A4A4A), fontSize = 12.sp)
            }
            Icon(Icons.Filled.MoreHoriz, null, tint = TrueBlack)
        }
        Spacer(Modifier.height(10.dp))
        MockMedia(mediaUris, 1f)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Filled.FavoriteBorder, "Like", tint = TrueBlack)
            Icon(Icons.Filled.ChatBubbleOutline, "Comment", tint = TrueBlack)
            Icon(Icons.Filled.Send, "Share", tint = TrueBlack)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Filled.BookmarkBorder, "Save", tint = TrueBlack)
        }
        Spacer(Modifier.height(8.dp))
        Text(caption.ifBlank { "Your caption will appear here…" },
            color = TrueBlack, fontSize = 14.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun FacebookMock(caption: String, mediaUris: List<String>, name: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White)
        .padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle(name)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(name.removePrefix("@"), color = TrueBlack,
                    fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Just now · Public", color = Color(0xFF4A4A4A), fontSize = 12.sp)
            }
            Icon(Icons.Filled.MoreHoriz, null, tint = TrueBlack)
        }
        Spacer(Modifier.height(10.dp))
        Text(caption.ifBlank { "Your caption will appear here…" },
            color = TrueBlack, fontSize = 14.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(10.dp))
        MockMedia(mediaUris, 1.5f)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(Icons.Filled.ThumbUpOffAlt to "Like",
                Icons.Filled.ChatBubbleOutline to "Comment",
                Icons.Filled.Share to "Share").forEach { (icon, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, label, tint = Color(0xFF4A4A4A), modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(label, color = Color(0xFF4A4A4A), fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TikTokMock(caption: String, mediaUris: List<String>, name: String) {
    Box(Modifier.fillMaxWidth().aspectRatio(0.62f).clip(RoundedCornerShape(24.dp))
        .background(TrueBlack)) {
        if (mediaUris.isNotEmpty())
            AsyncImage(Uri.parse(mediaUris.first()), "Post media",
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)
            .fillMaxWidth(0.78f)) {
            Text(name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(caption.ifBlank { "Your caption will appear here…" },
                color = Color.White, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 3)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.MusicNote, null, tint = Color.White,
                    modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("original sound", color = Color.White, fontSize = 12.sp)
            }
        }
        Column(Modifier.align(Alignment.BottomEnd).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AvatarCircle(name, 44)
            Icon(Icons.Filled.Favorite, "Like", tint = Color.White, modifier = Modifier.size(30.dp))
            Icon(Icons.Filled.ChatBubble, "Comment", tint = Color.White, modifier = Modifier.size(28.dp))
            Icon(Icons.Filled.Bookmark, "Save", tint = Color.White, modifier = Modifier.size(28.dp))
            Icon(Icons.Filled.Share, "Share", tint = Color.White, modifier = Modifier.size(28.dp))
        }
    }
}

// ---------- Trend Tracker ----------
@Composable
fun TrendsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                 back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("TikTok") }
    var link by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var ideasFor by remember { mutableStateOf<TrendNote?>(null) }
    var ideas by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val visible = d.trends.filter {
        filter == "All" || (filter == "Unused" && !it.used) || it.platform == filter
    }.sortedByDescending { it.createdAt }

    Screen("Trend Tracker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("trends")) {
            item {
                FindTrendsSection(d, update, goWorkspace, toast)
                Spacer(Modifier.height(20.dp))
                Text("Saved trends", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Ink)
                Spacer(Modifier.height(6.dp))
                Text("Save trending topics, sounds and formats you spot, then turn them into content ideas before they cool down.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                PillButton("+ Save a trend", Modifier.fillMaxWidth()) { showAdd = true }
                Spacer(Modifier.height(12.dp))
                ChipRow(listOf("All", "Unused", "Google Trends") + SOCIAL_PLATFORMS, filter) { filter = it }
                Spacer(Modifier.height(6.dp))
                if (visible.isEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    Text("No trends saved yet.", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("Saw a trending sound or format? Save it here with a note.",
                        color = Muted, fontSize = 13.sp)
                }
            }
            items(visible, key = { it.id }, contentType = { "trend" }) { t ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                            Text("${t.platform} · ${fmtDateTime(t.createdAt)}" +
                                if (t.used) " · used" else "",
                                color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = {
                            update { it.copy(trends = it.trends.map { x ->
                                if (x.id == t.id) x.copy(used = !x.used) else x }) }
                        }) {
                            Icon(if (t.used) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                "Mark used", tint = if (t.used) Green else Muted)
                        }
                    }
                    if (t.note.isNotBlank())
                        Text(t.note, color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 6.dp))
                    if (t.link.isNotBlank())
                        Text(t.link, color = Ink, fontSize = 12.sp, maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Content ideas", Modifier.weight(1f)) {
                            ideasFor = t; ideas = emptyList()
                            if (!aiReady(d)) { goWorkspace(); return@PillButton }
                            busy = true
                            run(trendIdeasPrompt(t), { text -> ideas = parseListItems(text, 6) }) { busy = false }
                        }
                        IconButton(onClick = {
                            update { it.copy(trends = it.trends.filter { x -> x.id != t.id }) }
                            toast("Trend deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                    if (ideasFor?.id == t.id) {
                        if (busy) Text("Asking AI…", color = Muted, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 10.dp))
                        if (ideas.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            ResultCards(ideas, "trend", "Trend · ${t.title}", d, update, toast)
                        }
                    }
                }
            }
            item {
                SavedSnippets("trend", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (showAdd) {
        AlertDialog(onDismissRequest = { showAdd = false }, containerColor = Card,
            title = { Text("Save a trend", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Field(title, { title = it }, "Trend / sound / format", singleLine = false, minLines = 2)
                    Spacer(Modifier.height(10.dp))
                    ChipRow(SOCIAL_PLATFORMS, platform) { platform = it }
                    Spacer(Modifier.height(10.dp))
                    Field(link, { link = it }, "Link (optional)")
                    Spacer(Modifier.height(10.dp))
                    Field(note, { note = it }, "Note: why it fits your brand (optional)",
                        singleLine = false, minLines = 2)
                }
            },
            confirmButton = {
                PillButton("Save trend") {
                    if (title.isBlank()) { toast("Write the trend first"); return@PillButton }
                    update { it.copy(trends = listOf(TrendNote(newId(), title.trim(), platform,
                        link.trim(), note.trim(), it.activeBrandId,
                        System.currentTimeMillis())) + it.trends) }
                    title = ""; link = ""; note = ""; showAdd = false
                    toast("Trend saved")
                }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) {
                Text("Cancel", color = Muted) } })
    }
}

// ---------- SEO Toolkit (upgrade of SeoScreen placeholder) ----------
@Composable
fun SeoToolkitScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                     back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var tool by remember { mutableStateOf("Meta") } // Meta | FAQ | Links
    var topic by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var sample by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    // FAQ state
    var qaPairs by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var faqBusy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val linkTargets = (d.drafts.map { it.title }.filter { it.isNotBlank() } +
        d.wpSites.map { "${it.name} (${it.url})" }).distinct()

    Screen("SEO Toolkit", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("seo")) {
            item {
                Text("Real SEO helpers that work today with your AI key: meta tags, FAQ schema and internal-link ideas.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Meta", "FAQ schema", "Internal links").forEach { t ->
                        Chip(t, tool == t) { tool = t }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Field(topic, { topic = it }, "Page / article topic", singleLine = false, minLines = 2)
                if (tool == "Meta") {
                    Spacer(Modifier.height(10.dp))
                    Field(keyword, { keyword = it }, "Primary keyword")
                }
                Spacer(Modifier.height(6.dp))
            }
            item {
                when (tool) {
                    "Meta" -> SectionToolBody("Meta titles, descriptions and URL slugs with character counts in mind.",
                        "meta", "Generate meta", d, update, goWorkspace, toast,
                        validate = { if (topic.isBlank()) "Write the topic first" else null },
                        buildPrompt = { metaPrompt(topic.trim(), keyword.trim().ifBlank { topic.trim() }) })
                    "FAQ schema" -> {
                        Text("Generate FAQs, then copy the ready-made FAQPage JSON-LD schema for your website.",
                            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(12.dp))
                        GenerateButton(d, faqBusy, "Generate FAQs", goWorkspace) {
                            if (topic.isBlank()) { toast("Write the topic first"); return@GenerateButton }
                            faqBusy = true
                            run(faqPrompt(topic.trim()), { text ->
                                qaPairs = parseQaPairs(text)
                                if (qaPairs.isEmpty()) toast("AI reply could not be read — try again")
                            }) { faqBusy = false }
                        }
                        if (qaPairs.isNotEmpty()) {
                            SectionLabel("FAQs")
                            qaPairs.forEach { (q, a) ->
                                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                    Text(q, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                                    Text(a, color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                                        modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                            SectionLabel("FAQ schema (JSON-LD)")
                            val schema = faqSchemaJson(qaPairs)
                            CardBox(Modifier.fillMaxWidth()) {
                                Text(schema, fontSize = 11.sp, lineHeight = 15.sp, color = Ink)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PillButton("Copy schema", Modifier.weight(1f)) {
                                    clipboard.setText(AnnotatedString(schema))
                                    update { it.copy(savedSnippets = addSnippet(it.savedSnippets,
                                        Snippet(newId(), "faq", "FAQ schema · ${topic.trim()}",
                                            schema, it.activeBrandId, System.currentTimeMillis()))) }
                                    toast("Schema copied & saved")
                                }
                                PillButton("Copy FAQs", Modifier.weight(1f), dark = false) {
                                    clipboard.setText(AnnotatedString(
                                        qaPairs.joinToString("\n\n") { "Q: ${it.first}\nA: ${it.second}" }))
                                    toast("FAQs copied")
                                }
                            }
                        }
                        SavedSnippets("faq", d, update, toast)
                    }
                    else -> {
                        if (linkTargets.isEmpty()) {
                            CardBox(Modifier.fillMaxWidth()) {
                                Text("No pages to link to yet", fontWeight = FontWeight.SemiBold, color = Ink)
                                Text("Internal-link ideas use your real draft titles and connected " +
                                    "websites. Create a draft in Blog Writer or connect a WordPress " +
                                    "site first — DigiRoom will not invent pages.",
                                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                            }
                        } else {
                            Text("Suggestions link only to your ${linkTargets.size} real draft(s)/site(s).",
                                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                            Spacer(Modifier.height(12.dp))
                            ListToolBody("link", "Suggest internal links", d, update, goWorkspace, toast,
                                validate = { if (topic.isBlank()) "Write the article topic first" else null },
                                buildPrompt = { internalLinksPrompt(topic.trim(), linkTargets) })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SectionLabel("Search Console")
                CardBox(Modifier.fillMaxWidth()) {
                    Text("Connect Google Search Console", fontWeight = FontWeight.Bold, color = Ink)
                    Text("Real clicks, impressions, CTR and position appear here after you connect " +
                        "Search Console through your backend. No invented numbers.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 14.dp)) {
                    Text("Preview with sample data", Modifier.weight(1f),
                        fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Ink)
                    Switch(sample, { sample = it })
                }
                if (sample) {
                    SectionLabel("Sample data — not your real numbers")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CardBox(Modifier.weight(1f)) {
                            Text("CLICKS · SAMPLE", fontSize = 12.sp, color = Muted, fontWeight = FontWeight.Bold)
                            Text("1,284", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Ink) }
                        CardBox(Modifier.weight(1f)) {
                            Text("AVG POSITION · SAMPLE", fontSize = 12.sp, color = Muted, fontWeight = FontWeight.Bold)
                            Text("14.6", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Ink) }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Section-output body without its own Screen (for embedding in tabbed tools). */
@Composable
fun SectionToolBody(intro: String, kind: String, generateLabel: String,
                    d: AppData, update: ((AppData) -> AppData) -> Unit,
                    goWorkspace: () -> Unit, toast: (String) -> Unit,
                    validate: () -> String?, buildPrompt: () -> String,
                    onSections: ((List<Pair<String, String>>) -> Unit)? = null) {
    var sections by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    Text(intro, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    Spacer(Modifier.height(12.dp))
    GenerateButton(d, busy, generateLabel, goWorkspace) {
        val err = validate()
        if (err != null) { toast(err); return@GenerateButton }
        busy = true
        run(buildPrompt(), { text ->
            sections = parseSections(text)
            if (sections.isEmpty()) sections = listOf("Result" to text)
            onSections?.invoke(sections)
        }) { busy = false }
    }
    sections.forEach { (name, body) ->
        SectionLabel(name.lowercase().replaceFirstChar { it.uppercase() })
        ResultCards(listOf(body), kind, name, d, update, toast)
    }
    SavedSnippets(kind, d, update, toast)
}

/** List-output body without its own Screen. */
@Composable
fun ListToolBody(kind: String, generateLabel: String,
                 d: AppData, update: ((AppData) -> AppData) -> Unit,
                 goWorkspace: () -> Unit, toast: (String) -> Unit,
                 validate: () -> String?, buildPrompt: () -> String) {
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    GenerateButton(d, busy, generateLabel, goWorkspace) {
        val err = validate()
        if (err != null) { toast(err); return@GenerateButton }
        busy = true
        run(buildPrompt(), { text ->
            results = parseListItems(text)
            if (results.isEmpty()) toast("AI reply could not be read — try again")
        }) { busy = false }
    }
    if (results.isNotEmpty()) SectionLabel("Results — copying saves automatically")
    ResultCards(results, kind, generateLabel, d, update, toast)
    SavedSnippets(kind, d, update, toast)
}

// ---------- Keyword Planner ----------
@Composable
fun KeywordPlannerScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                         back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var seed by remember { mutableStateOf("") }
    var niche by remember { mutableStateOf("") }
    var sections by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val clipboard = LocalClipboardManager.current
    Screen("Keyword Planner", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("keywords")) {
            item {
                Text("Seed keyword → clusters, search intent and content ideas. " +
                    "These are AI suggestions — DigiRoom has no search-volume data and will not invent numbers.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Field(seed, { seed = it }, "Seed keyword (e.g. digital marketing nepal)")
                Spacer(Modifier.height(10.dp))
                Field(niche, { niche = it }, "Niche / business (optional)")
                Spacer(Modifier.height(14.dp))
                SectionToolBody("Clusters + intent + content ideas in one plan.",
                    "keyword", "Build keyword plan", d, update, goWorkspace, toast,
                    validate = { if (seed.isBlank()) "Write a seed keyword first" else null },
                    buildPrompt = { keywordPrompt(seed.trim(), niche.trim()) },
                    onSections = { sections = it })
                if (sections.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    PillButton("Save this plan", Modifier.fillMaxWidth()) {
                        val body = sections.joinToString("\n\n") { "===${it.first}===\n${it.second}" }
                        update { it.copy(keywordPlans = listOf(KeywordPlan(newId(), seed.trim(),
                            body, it.activeBrandId, System.currentTimeMillis())) + it.keywordPlans) }
                        toast("Keyword plan saved")
                    }
                }
                SectionLabel("Saved plans")
                if (d.keywordPlans.isEmpty())
                    Text("No saved plans yet.", color = Muted, fontSize = 13.sp)
            }
            items(d.keywordPlans, key = { it.id }, contentType = { "keyword-plan" }) { plan ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text(plan.seed, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                    Text(fmtDateTime(plan.createdAt), color = Muted, fontSize = 12.sp)
                    Text(plan.body, fontSize = 13.sp, lineHeight = 18.sp, color = Muted,
                        maxLines = 8, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy plan", Modifier.weight(1f), dark = false) {
                            clipboard.setText(AnnotatedString(plan.body)); toast("Plan copied") }
                        IconButton(onClick = {
                            update { it.copy(keywordPlans = it.keywordPlans.filter { x -> x.id != plan.id }) }
                            toast("Plan deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Landing Page (templates + AI writer, see LandingTemplates.kt) ----------
@Composable
fun LandingPageScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                      go: (Sub) -> Unit, back: () -> Unit,
                      goWorkspace: () -> Unit, toast: (String) -> Unit) {
    LandingTemplatesScreen(d, update, go, back, goWorkspace, toast)
}

// ---------- UTM Link Builder + QR ----------
@Composable
fun UtmLinksScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                   back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var base by remember { mutableStateOf(d.activeBrand.website) }
    var source by remember { mutableStateOf("instagram") }
    var medium by remember { mutableStateOf("social") }
    var campaign by remember { mutableStateOf("") }
    var term by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    val url = buildUtmUrl(base, source, medium, campaign, term, content)
    val qr = remember(url) { if (url.isNotBlank()) qrBitmap(url) else null }

    Screen("UTM Links + QR", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("utm")) {
            item {
                Text("Tag campaign links so analytics can tell where clicks came from, and get a QR code for posters, packaging and shop counters.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Field(base, { base = it }, "Website / landing page URL")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(source, { source = it }, "Source (instagram)", Modifier.weight(1f))
                    Field(medium, { medium = it }, "Medium (social)", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Field(campaign, { campaign = it }, "Campaign (dashain-offer)")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(term, { term = it }, "Term (optional)", Modifier.weight(1f))
                    Field(content, { content = it }, "Content (optional)", Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                ChipRow(listOf("instagram", "facebook", "tiktok", "youtube", "whatsapp", "google"),
                    source) { source = it }
                Spacer(Modifier.height(6.dp))
                ChipRow(listOf("social", "cpc", "email", "qr", "referral"), medium) { medium = it }
                if (url.isNotBlank()) {
                    SectionLabel("Your tagged link")
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(url, fontSize = 13.sp, lineHeight = 18.sp, color = Ink)
                    }
                    Spacer(Modifier.height(12.dp))
                    if (qr != null) {
                        Box(Modifier.fillMaxWidth(), Alignment.Center) {
                            Image(qr.asImageBitmap(), "QR code for $url",
                                Modifier.size(220.dp).clip(RoundedCornerShape(20.dp))
                                    .background(Color.White).padding(12.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy link", Modifier.weight(1f)) {
                            clipboard.setText(AnnotatedString(url)); toast("Link copied") }
                        PillButton("Save link", Modifier.weight(1f), dark = false) {
                            val label = listOf(source, medium, campaign)
                                .filter { it.isNotBlank() }.joinToString(" · ")
                            update { it.copy(utmLinks = listOf(UtmLink(newId(),
                                label.ifBlank { "Campaign link" }, url,
                                System.currentTimeMillis())) + it.utmLinks) }
                            toast("Link saved")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Share link", Modifier.weight(1f), dark = false) {
                            shareText(context, url, "Share campaign link") }
                        PillButton("Share QR image", Modifier.weight(1f), dark = false) {
                            if (qr == null) { toast("QR could not be made for this link"); return@PillButton }
                            try {
                                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                val file = File(dir, "digiroom-qr.png")
                                file.outputStream().use {
                                    qr.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                shareFile(context, file, "image/png", "Share QR code")
                            } catch (e: Exception) { toast("Could not share QR: ${e.message}") }
                        }
                    }
                }
                SectionLabel("Saved links")
                if (d.utmLinks.isEmpty())
                    Text("No saved links yet.", color = Muted, fontSize = 13.sp)
            }
            items(d.utmLinks, key = { it.id }, contentType = { "utm-link" }) { link ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text(link.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                    Text(link.url, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2)
                    Text(fmtDateTime(link.createdAt), color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy", Modifier.weight(1f), dark = false) {
                            clipboard.setText(AnnotatedString(link.url)); toast("Link copied") }
                        PillButton("QR", Modifier.weight(1f), dark = false) {
                            base = link.url; source = ""; medium = ""; campaign = ""
                            term = ""; content = ""
                            toast("QR shown above")
                        }
                        IconButton(onClick = {
                            update { it.copy(utmLinks = it.utmLinks.filter { x -> x.id != link.id }) }
                            toast("Link deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Competitor Tracker ----------
@Composable
fun CompetitorsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                      back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var handles by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var analysisFor by remember { mutableStateOf<Competitor?>(null) }
    var sections by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)

    Screen("Competitors", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("competitors")) {
            item {
                Text("Track competitors from what you observe yourself — DigiRoom does not scrape " +
                    "their accounts. Good notes in, useful gap analysis out.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                PillButton("+ Add competitor", Modifier.fillMaxWidth()) {
                    editId = null; name = ""; website = ""; handles = ""; notes = ""
                    showAdd = true
                }
                Spacer(Modifier.height(6.dp))
                if (d.competitors.isEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    Text("No competitors tracked yet.", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("Add one with notes: what they post, offers, prices you saw, what gets engagement.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            items(d.competitors, key = { it.id }, contentType = { "competitor" }) { c ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Ink)
                    val meta = listOf(c.website, c.handles).filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, color = Muted, fontSize = 12.sp, maxLines = 2)
                    if (c.notes.isNotBlank())
                        Text(c.notes, color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                            maxLines = 6, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Gap analysis", Modifier.weight(1f)) {
                            if (c.notes.isBlank()) {
                                toast("Add observation notes first — analysis uses only your notes")
                                return@PillButton
                            }
                            if (!aiReady(d)) { goWorkspace(); return@PillButton }
                            analysisFor = c; sections = emptyList(); busy = true
                            run(competitorPrompt(c, d.activeBrand.name), { text ->
                                sections = parseSections(text)
                                if (sections.isEmpty()) sections = listOf("Analysis" to text)
                            }) { busy = false }
                        }
                        PillButton("Edit", Modifier.weight(1f), dark = false) {
                            editId = c.id; name = c.name; website = c.website
                            handles = c.handles; notes = c.notes; showAdd = true
                        }
                        IconButton(onClick = {
                            update { it.copy(competitors = it.competitors.filter { x -> x.id != c.id }) }
                            toast("Competitor removed")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                    if (analysisFor?.id == c.id) {
                        if (busy) Text("Analysing your notes…", color = Muted, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 10.dp))
                        sections.forEach { (title, body) ->
                            SectionLabel(title.lowercase().replaceFirstChar { it.uppercase() })
                            ResultCards(listOf(body), "competitor", "${c.name} · $title",
                                d, update, toast)
                        }
                    }
                }
            }
            item {
                SavedSnippets("competitor", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (showAdd) {
        AlertDialog(onDismissRequest = { showAdd = false }, containerColor = Card,
            title = { Text(if (editId == null) "Add competitor" else "Edit competitor",
                fontWeight = FontWeight.SemiBold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Field(name, { name = it }, "Competitor name")
                    Spacer(Modifier.height(10.dp))
                    Field(website, { website = it }, "Website (optional)")
                    Spacer(Modifier.height(10.dp))
                    Field(handles, { handles = it }, "Social handles (optional)")
                    Spacer(Modifier.height(10.dp))
                    Field(notes, { notes = it },
                        "Your observation notes: posts, offers, prices seen, engagement…",
                        singleLine = false, minLines = 5)
                }
            },
            confirmButton = {
                PillButton("Save") {
                    if (name.isBlank()) { toast("Competitor name needed"); return@PillButton }
                    if (editId == null) update { it.copy(competitors = listOf(Competitor(
                        newId(), name.trim(), website.trim(), handles.trim(), notes.trim(),
                        it.activeBrandId, System.currentTimeMillis())) + it.competitors) }
                    else update { it.copy(competitors = it.competitors.map { x ->
                        if (x.id == editId) x.copy(name = name.trim(), website = website.trim(),
                            handles = handles.trim(), notes = notes.trim()) else x }) }
                    showAdd = false; toast("Competitor saved")
                }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) {
                Text("Cancel", color = Muted) } })
    }
}

// ---------- Client Report Generator ----------
@Composable
fun ReportsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                  back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var period by remember { mutableStateOf("Last 30 days") }
    val days = when (period) { "Last 7 days" -> 7; "Last 30 days" -> 30
        "Last 90 days" -> 90; else -> 0 }
    val report = remember(d, days) { reportText(d, days) }
    var summary by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)

    Screen("Client Reports", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("reports")) {
            item {
                Text("A shareable activity report built from your real DigiRoom work — " +
                    "posts planned, drafts, accounts. No invented reach or sales numbers.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                ChipRow(listOf("Last 7 days", "Last 30 days", "Last 90 days", "All time"),
                    period) { period = it; summary = "" }
                Spacer(Modifier.height(14.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    Text(report, fontSize = 14.sp, lineHeight = 20.sp, color = Ink)
                }
                Spacer(Modifier.height(12.dp))
                GenerateButton(d, busy, "Write AI client summary", goWorkspace) {
                    busy = true
                    run(reportSummaryPrompt(report), { summary = it }) { busy = false }
                }
                if (summary.isNotBlank()) {
                    SectionLabel("Client summary")
                    ResultCards(listOf(summary), "report", "Report · $period", d, update, toast)
                }
                Spacer(Modifier.height(12.dp))
                val fullText = if (summary.isBlank()) report
                    else report + "\n\nSummary\n" + summary
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Share text", Modifier.weight(1f)) {
                        shareText(context, fullText, "Share report") }
                    PillButton("Share PDF", Modifier.weight(1f), dark = false) {
                        try {
                            val file = writePdf(context, "digiroom-report.pdf",
                                "DigitalRoom report — ${d.activeBrand.name}", fullText)
                            shareFile(context, file, "application/pdf", "Share report PDF")
                        } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                    }
                    PillButton("Copy", Modifier.weight(1f), dark = false) {
                        clipboard.setText(AnnotatedString(fullText)); toast("Report copied") }
                }
                SavedSnippets("report", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Invoice / Quotation Maker (Pro: templates + libraries) ----------
@Composable
fun InvoicesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                   back: () -> Unit, toast: (String) -> Unit,
                   goWorkspace: (() -> Unit)? = null) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<Invoice?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var showClients by remember { mutableStateOf(false) }
    var showItems by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    var clientPickForNew by remember { mutableStateOf(false) }

    fun nextNumber(type: String): String {
        val prefix = if (type == "Quotation") "QUO" else "INV"
        val maxUsed = d.invoices.filter { it.type == type }
            .mapNotNull { it.number.removePrefix("$prefix-").toIntOrNull() }.maxOrNull() ?: 0
        return "$prefix-" + (maxUsed + 1).toString().padStart(3, '0')
    }
    fun blank(type: String) = Invoice(newId(), nextNumber(type), type, "",
        listOf(InvoiceItem("", 1.0, 0.0)), 0.0, 0.0, "NPR", "Draft", "",
        System.currentTimeMillis(), templateId = d.defaultInvoiceTemplate)
    fun openEditor(inv: Invoice) { editing = inv; showEditor = true }
    fun saveInvoice(inv: Invoice) {
        update { data -> data.copy(invoices =
            if (data.invoices.any { it.id == inv.id })
                data.invoices.map { if (it.id == inv.id) inv else it }
            else listOf(inv) + data.invoices) }
    }

    Screen("Invoices", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("invoices")) {
            item {
                Text("Invoices & quotations with templates, saved clients and services — " +
                    "create manually, from a client, by duplicating, or with AI.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("+ New invoice", Modifier.weight(1f)) { openEditor(blank("Invoice")) }
                    PillButton("+ Quotation", Modifier.weight(1f), dark = false) {
                        openEditor(blank("Quotation").copy(
                            templateId = if (d.defaultInvoiceTemplate == "classic")
                                "quotation" else d.defaultInvoiceTemplate)) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("✦ AI quick create", Modifier.weight(1f), dark = false) {
                        showAi = true }
                    PillButton("From client", Modifier.weight(1f), dark = false) {
                        clientPickForNew = true; showClients = true }
                }
                SectionLabel("Template")
                InvoiceTemplateGallery(d.defaultInvoiceTemplate, d = d, toast = toast,
                    goWorkspace = goWorkspace,
                    onAiDraft = { draft, tpl ->
                        val now = System.currentTimeMillis()
                        openEditor(blank(if (tpl.id == "quotation") "Quotation"
                            else "Invoice").copy(
                            templateId = tpl.id, client = draft.client,
                            items = draft.items, taxPercent = draft.taxPercent,
                            discount = draft.discount, shipping = draft.shipping,
                            currency = draft.currency, note = draft.note,
                            dueAt = if (draft.dueDays > 0)
                                now + draft.dueDays * 86_400_000L else 0))
                        toast("AI draft ready in ${tpl.name} — review and save")
                    },
                    onUseDemo = { demo, tpl ->
                        openEditor(demo.copy(id = newId(),
                            number = nextNumber(demo.type), templateId = tpl.id,
                            createdAt = System.currentTimeMillis()))
                        toast("Demo invoice loaded — edit and save")
                    }) { tpl ->
                    update { it.copy(defaultInvoiceTemplate = tpl.id) }
                    toast("${tpl.name} template — used for new invoices")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Business profile", Modifier.weight(1f), dark = false) {
                        showProfile = true }
                    PillButton("Clients (${d.invoiceClients.size})",
                        Modifier.weight(1f), dark = false) {
                        clientPickForNew = false; showClients = true }
                    PillButton("Services (${d.invoiceSavedItems.size})",
                        Modifier.weight(1f), dark = false) { showItems = true }
                }
                if (d.invoices.isEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    Text("No invoices yet.", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("Pick a template, add a client and services once, then create " +
                        "invoices in seconds and share the styled PDF.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                } else {
                    val outstanding = d.invoices.filter { it.type == "Invoice" }
                        .sumOf { balanceDue(it) }
                    if (outstanding > 0) {
                        Spacer(Modifier.height(14.dp))
                        CardBox(Modifier.fillMaxWidth()) {
                            Text("Outstanding balance", color = Muted, fontSize = 12.sp)
                            Text(money(outstanding, d.invoices.first().currency),
                                fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                        }
                    }
                    SectionLabel("Your invoices")
                }
            }
            items(d.invoices.sortedByDescending { it.createdAt },
                key = { it.id }, contentType = { "invoice" }) { inv ->
                val totals = invoiceTotals(inv.items, inv.taxPercent, inv.discount, inv.shipping)
                val status = effectiveInvoiceStatus(inv)
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${inv.type} ${inv.number} · ${inv.client.ifBlank { "No client" }}",
                                fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                            Text("${fmtDate(inv.createdAt)} · ${inv.items.size} item(s) · " +
                                invoiceTemplate(inv.templateId).name +
                                if (inv.recurringMonthly) " · Monthly" else "",
                                color = Muted, fontSize = 12.sp)
                            if (inv.dueAt > 0) Text("Due ${fmtDate(inv.dueAt)}",
                                color = if (status == "Overdue") Color(0xFFDC2626) else Muted,
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(Modifier.clip(RoundedCornerShape(50))
                            .background(when (status) {
                                "Paid" -> Accent
                                "Overdue" -> Color(0xFFDC2626)
                                else -> Soft })
                            .padding(horizontal = 11.dp, vertical = 6.dp)) {
                            Text(status, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                color = if (status == "Paid" || status == "Overdue")
                                    OnAccent else Ink)
                        }
                    }
                    Text(money(totals.total, inv.currency), fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold, color = Ink,
                        modifier = Modifier.padding(top = 8.dp))
                    if (inv.paidAmount > 0 && balanceDue(inv) > 0)
                        Text("Paid ${money(inv.paidAmount, inv.currency)} · " +
                            "Balance ${money(balanceDue(inv), inv.currency)}",
                            color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("PDF", Modifier.weight(1f)) {
                            try {
                                val file = writeInvoicePdf(context, inv,
                                    d.activeBrand.name, d.businessProfile)
                                shareFile(context, file, "application/pdf", "Share ${inv.type}")
                            } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                        }
                        PillButton("Share text", Modifier.weight(1f), dark = false) {
                            shareText(context,
                                invoiceText(inv, d.activeBrand.name, d.businessProfile),
                                "Share ${inv.type}") }
                        PillButton("Edit", Modifier.weight(1f), dark = false) { openEditor(inv) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Draft", "Sent", "Paid").forEach { s ->
                            Chip(s, inv.status == s) {
                                update { it.copy(invoices = it.invoices.map { x ->
                                    if (x.id == inv.id) x.copy(status = s,
                                        paidAmount = if (s == "Paid") totals.total
                                            else x.paidAmount) else x }) }
                            }
                        }
                        Chip("Duplicate", false) {
                            val copy = duplicateInvoice(inv, nextNumber(inv.type),
                                System.currentTimeMillis())
                            saveInvoice(copy); toast("Duplicated as ${copy.number}")
                        }
                        if (inv.recurringMonthly) Chip("Next month", false) {
                            val copy = duplicateInvoice(inv, nextNumber(inv.type),
                                System.currentTimeMillis(), advanceMonth = true)
                            saveInvoice(copy); toast("Recurring copy ${copy.number} created")
                        }
                        IconButton(onClick = {
                            update { it.copy(invoices = it.invoices.filter { x -> x.id != inv.id }) }
                            toast("Deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showProfile) BusinessProfileDialog(d.businessProfile, d.activeBrand.name,
        onClose = { showProfile = false },
        onSave = { profile ->
            update { it.copy(businessProfile = profile) }
            showProfile = false; toast("Business profile saved")
        })
    if (showClients) InvoiceClientsDialog(d, update,
        onClose = { showClients = false },
        onPick = if (clientPickForNew) { c ->
            openEditor(blank("Invoice").copy(client = c.name, clientId = c.id,
                clientContact = c.contact, clientAddress = c.address,
                clientTaxId = c.taxId))
        } else null,
        toast = toast)
    if (showItems) SavedItemsDialog(d, update,
        onClose = { showItems = false }, toast = toast)
    if (showAi) AiInvoiceDialog(d, onClose = { showAi = false },
        onDraft = { draft ->
            val now = System.currentTimeMillis()
            openEditor(blank("Invoice").copy(
                client = draft.client, items = draft.items,
                taxPercent = draft.taxPercent, discount = draft.discount,
                shipping = draft.shipping, currency = draft.currency,
                note = draft.note,
                dueAt = if (draft.dueDays > 0) now + draft.dueDays * 86_400_000L else 0))
            toast("AI draft ready — review and save")
        }, toast = toast, goWorkspace = goWorkspace)
    if (showEditor) {
        editing?.let { start ->
            InvoiceEditorDialog(start, d, update,
                onClose = { showEditor = false }, goWorkspace = goWorkspace,
                onSave = { inv ->
                    saveInvoice(inv); showEditor = false
                    toast("${inv.type} ${inv.number} saved")
                }, toast = toast)
        }
    }
}

@Composable
private fun InvoiceEditorDialog(start: Invoice, d: AppData,
                                update: ((AppData) -> AppData) -> Unit,
                                onClose: () -> Unit, onSave: (Invoice) -> Unit,
                                toast: (String) -> Unit,
                                goWorkspace: (() -> Unit)? = null) {
    var type by remember { mutableStateOf(start.type) }
    var number by remember { mutableStateOf(start.number) }
    var client by remember { mutableStateOf(start.client) }
    var clientId by remember { mutableStateOf(start.clientId) }
    var clientContact by remember { mutableStateOf(start.clientContact) }
    var clientAddress by remember { mutableStateOf(start.clientAddress) }
    var clientTaxId by remember { mutableStateOf(start.clientTaxId) }
    var templateId by remember { mutableStateOf(start.templateId) }
    var currency by remember { mutableStateOf(start.currency) }
    var taxText by remember { mutableStateOf(trimNum(start.taxPercent)) }
    var discountText by remember { mutableStateOf(trimNum(start.discount)) }
    var shippingText by remember { mutableStateOf(trimNum(start.shipping)) }
    var paidText by remember { mutableStateOf(trimNum(start.paidAmount)) }
    var dueDays by remember { mutableStateOf(
        if (start.dueAt > 0) ((start.dueAt - start.createdAt) / 86_400_000L)
            .toInt().coerceAtLeast(0) else -1) }
    var recurring by remember { mutableStateOf(start.recurringMonthly) }
    var note by remember { mutableStateOf(start.note) }
    var rows by remember {
        mutableStateOf(start.items.map {
            Triple(it.description, trimNum(it.qty), trimNum(it.rate)) }
            .ifEmpty { listOf(Triple("", "1", "0")) })
    }
    val items = rows.map { (desc, qty, rate) ->
        InvoiceItem(desc.trim(), qty.toDoubleOrNull() ?: 0.0, rate.toDoubleOrNull() ?: 0.0) }
    val totals = invoiceTotals(items, taxText.toDoubleOrNull() ?: 0.0,
        discountText.toDoubleOrNull() ?: 0.0, shippingText.toDoubleOrNull() ?: 0.0)
    val paid = paidText.toDoubleOrNull() ?: 0.0

    AlertDialog(onDismissRequest = onClose, containerColor = Card,
        title = { Text("${if (start.client.isBlank()) "New" else "Edit"} ${type.lowercase()}",
            fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Invoice", "Quotation").forEach { t -> Chip(t, type == t) { type = t } }
                }
                SectionLabel("Template")
                InvoiceTemplateGallery(templateId, d = d, toast = toast,
                    goWorkspace = goWorkspace,
                    onAiDraft = { draft, tpl ->
                        templateId = tpl.id; client = draft.client; clientId = ""
                        rows = draft.items.map { Triple(it.description,
                            trimNum(it.qty), trimNum(it.rate)) }
                            .ifEmpty { listOf(Triple("", "1", "0")) }
                        taxText = trimNum(draft.taxPercent)
                        discountText = trimNum(draft.discount)
                        shippingText = trimNum(draft.shipping)
                        currency = draft.currency; note = draft.note
                        if (draft.dueDays > 0) dueDays = draft.dueDays
                        toast("AI filled this ${type.lowercase()} — review and save")
                    },
                    onUseDemo = { demo, tpl ->
                        templateId = tpl.id; client = demo.client; clientId = ""
                        rows = demo.items.map { Triple(it.description,
                            trimNum(it.qty), trimNum(it.rate)) }
                        taxText = trimNum(demo.taxPercent)
                        discountText = trimNum(demo.discount)
                        shippingText = trimNum(demo.shipping)
                        currency = demo.currency; note = demo.note
                        toast("Demo data loaded — edit and save")
                    }) { templateId = it.id }
                SectionLabel("Client")
                if (d.invoiceClients.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        d.invoiceClients.forEach { c ->
                            Chip(c.name, clientId == c.id) {
                                client = c.name; clientId = c.id
                                clientContact = c.contact; clientAddress = c.address
                                clientTaxId = c.taxId
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(number, { number = it }, "Number", Modifier.weight(1f))
                    Field(client, { client = it; clientId = "" }, "Client name",
                        Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(clientContact, { clientContact = it }, "Client phone/email",
                        Modifier.weight(1f))
                    Field(clientTaxId, { clientTaxId = it }, "Client tax ID",
                        Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Field(clientAddress, { clientAddress = it }, "Client address")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("NPR", "AED", "USD", "INR", "EUR").forEach { c ->
                        Chip(c, currency == c) { currency = c } }
                }
                SectionLabel("Items")
                if (d.invoiceSavedItems.isNotEmpty()) {
                    Text("Tap a saved service to add it:", color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        d.invoiceSavedItems.forEach { saved ->
                            Chip("+ ${saved.name} · ${money(saved.rate, saved.currency)}",
                                false) {
                                val clean = rows.filter { it.first.isNotBlank() }
                                rows = clean + Triple(
                                    saved.name + if (saved.unit.isNotBlank())
                                        " (${saved.unit})" else "",
                                    "1", trimNum(saved.rate))
                                currency = saved.currency
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                rows.forEachIndexed { i, row ->
                    FixWithAiField(row.first, { v ->
                        rows = rows.mapIndexed { j, r -> if (j == i) r.copy(first = v) else r }
                    }, "Description", d, toast, goWorkspace = goWorkspace,
                        singleLine = false, minLines = 1,
                        contextHint = "${type.lowercase()} item ${i + 1} description")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Field(row.second, { v ->
                            rows = rows.mapIndexed { j, r -> if (j == i) r.copy(second = v) else r }
                        }, "Qty", Modifier.weight(0.8f))
                        Field(row.third, { v ->
                            rows = rows.mapIndexed { j, r -> if (j == i) r.copy(third = v) else r }
                        }, "Rate", Modifier.weight(1f))
                        IconButton(onClick = {
                            if (rows.size > 1) rows = rows.filterIndexed { j, _ -> j != i }
                        }) { Icon(Icons.Filled.Close, "Remove item", tint = Muted) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                PillButton("+ Add item", Modifier.fillMaxWidth(), dark = false) {
                    rows = rows + Triple("", "1", "0") }
                SectionLabel("Totals & payment")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(taxText, { taxText = it }, "Tax %", Modifier.weight(1f))
                    Field(discountText, { discountText = it }, "Discount", Modifier.weight(1f))
                    Field(shippingText, { shippingText = it }, "Shipping", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Field(paidText, { paidText = it }, "Paid amount (partial payment ok)")
                Spacer(Modifier.height(10.dp))
                Text("Due date", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Chip("No due date", dueDays < 0) { dueDays = -1 }
                    listOf(0, 7, 14, 30).forEach { days ->
                        Chip(if (days == 0) "Today" else "+$days days", dueDays == days) {
                            dueDays = days }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Recurring monthly", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Clone next month in one tap from the list.",
                            color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
                Spacer(Modifier.height(10.dp))
                FixWithAiField(note, { note = it },
                    "Note (payment details, validity…)", d, toast,
                    goWorkspace = goWorkspace, singleLine = false, minLines = 2,
                    contextHint = "${type.lowercase()} note")
                Spacer(Modifier.height(14.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    Text("From: ${d.businessProfile.name.ifBlank { d.activeBrand.name }} · " +
                        invoiceTemplate(templateId).name, color = Muted, fontSize = 12.sp)
                    Text("Subtotal: ${money(totals.subtotal, currency)}",
                        fontSize = 14.sp, color = Ink)
                    if (totals.tax > 0)
                        Text("Tax: ${money(totals.tax, currency)}", fontSize = 14.sp, color = Ink)
                    if (totals.shipping > 0)
                        Text("Shipping: ${money(totals.shipping, currency)}",
                            fontSize = 14.sp, color = Ink)
                    Text("TOTAL: ${money(totals.total, currency)}", fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold, color = Ink)
                    if (paid > 0) Text(
                        "Balance due: ${money((totals.total - paid).coerceAtLeast(0.0), currency)}",
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                }
            }
        },
        confirmButton = {
            PillButton("Save $type") {
                if (client.isBlank()) { toast("Client name needed"); return@PillButton }
                if (items.all { it.description.isBlank() }) {
                    toast("Add at least one item"); return@PillButton }
                // Save new client to the library for reuse (dedupe by name).
                if (clientId.isBlank() && d.invoiceClients.none {
                        it.name.equals(client.trim(), true) }) {
                    update { it.copy(invoiceClients = listOf(InvoiceClient(newId(),
                        client.trim(), clientContact.trim(), clientAddress.trim(),
                        clientTaxId.trim(), System.currentTimeMillis())) + it.invoiceClients) }
                }
                onSave(start.copy(type = type, number = number.trim().ifBlank { start.number },
                    client = client.trim(), clientId = clientId,
                    clientContact = clientContact.trim(),
                    clientAddress = clientAddress.trim(),
                    clientTaxId = clientTaxId.trim(),
                    templateId = templateId,
                    items = items.filter { it.description.isNotBlank() },
                    taxPercent = taxText.toDoubleOrNull() ?: 0.0,
                    discount = discountText.toDoubleOrNull() ?: 0.0,
                    shipping = shippingText.toDoubleOrNull() ?: 0.0,
                    paidAmount = paid.coerceAtLeast(0.0),
                    dueAt = if (dueDays >= 0)
                        start.createdAt + dueDays * 86_400_000L else 0,
                    recurringMonthly = recurring,
                    currency = currency, note = note.trim(),
                    status = if (paid >= totals.total && totals.total > 0) "Paid"
                        else start.status))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel", color = Muted) } })
}
