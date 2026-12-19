package com.digitalroom.app

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.Calendar

// =====================================================================
// Invoice Pro (change #8) — templates, clients/items libraries, business
// profile, AI quick create, duplicate/recurring, partial payment,
// due/overdue, styled PDF export. All on-device; AI uses the user's
// default provider/key. White/black minimal UI.
// =====================================================================

// ---------- Templates ----------

data class InvoiceTemplate(
    val id: String, val name: String, val blurb: String,
    val headerDark: Boolean,   // black header band with white text
    val accentBar: Boolean,    // thick black bar at very top
    val tableHeaderDark: Boolean,
    val centeredTitle: Boolean,
    val totalBoxDark: Boolean
)

val INVOICE_TEMPLATES: List<InvoiceTemplate> = listOf(
    InvoiceTemplate("classic", "Classic", "Clean lines, timeless",
        headerDark = false, accentBar = true, tableHeaderDark = false,
        centeredTitle = false, totalBoxDark = false),
    InvoiceTemplate("modern", "Modern Minimal", "Lots of white space",
        headerDark = false, accentBar = false, tableHeaderDark = false,
        centeredTitle = false, totalBoxDark = true),
    InvoiceTemplate("bold", "Bold Header", "Black band, strong title",
        headerDark = true, accentBar = false, tableHeaderDark = true,
        centeredTitle = false, totalBoxDark = true),
    InvoiceTemplate("ecommerce", "E-commerce", "Order-style, shipping row",
        headerDark = false, accentBar = true, tableHeaderDark = true,
        centeredTitle = false, totalBoxDark = false),
    InvoiceTemplate("freelancer", "Freelancer", "Personal, friendly",
        headerDark = false, accentBar = false, tableHeaderDark = false,
        centeredTitle = true, totalBoxDark = false),
    InvoiceTemplate("agency", "Agency", "Formal, client-ready",
        headerDark = true, accentBar = true, tableHeaderDark = false,
        centeredTitle = false, totalBoxDark = true),
    InvoiceTemplate("quotation", "Quotation", "Estimate / quote style",
        headerDark = false, accentBar = true, tableHeaderDark = false,
        centeredTitle = true, totalBoxDark = true)
)

fun invoiceTemplate(id: String): InvoiceTemplate =
    INVOICE_TEMPLATES.firstOrNull { it.id == id } ?: INVOICE_TEMPLATES.first()

// ---------- Pure logic (unit-tested) ----------

fun balanceDue(inv: Invoice): Double {
    val total = invoiceTotals(inv.items, inv.taxPercent, inv.discount, inv.shipping).total
    return round2((total - inv.paidAmount).coerceAtLeast(0.0))
}

/** Paid / Partially Paid / Overdue derived from amounts + due date. */
fun effectiveInvoiceStatus(inv: Invoice, now: Long = System.currentTimeMillis()): String {
    val total = invoiceTotals(inv.items, inv.taxPercent, inv.discount, inv.shipping).total
    return when {
        inv.status == "Paid" || (total > 0 && inv.paidAmount >= total) -> "Paid"
        inv.dueAt in 1 until now && inv.type == "Invoice" -> "Overdue"
        inv.paidAmount > 0 -> "Partially Paid"
        else -> inv.status
    }
}

fun addMonths(ms: Long, months: Int): Long =
    Calendar.getInstance().apply { timeInMillis = ms; add(Calendar.MONTH, months) }.timeInMillis

/** Clone for Duplicate / next recurring month: new id+number, Draft, unpaid. */
fun duplicateInvoice(inv: Invoice, newNumber: String, now: Long,
                     advanceMonth: Boolean = false): Invoice = inv.copy(
    id = newId(), number = newNumber, status = "Draft", paidAmount = 0.0,
    createdAt = if (advanceMonth) addMonths(inv.createdAt, 1) else now,
    dueAt = when {
        inv.dueAt <= 0 -> 0
        advanceMonth -> addMonths(inv.dueAt, 1)
        else -> now + (inv.dueAt - inv.createdAt).coerceAtLeast(0)
    }
)

data class AiInvoiceDraft(
    val client: String, val currency: String, val items: List<InvoiceItem>,
    val taxPercent: Double, val discount: Double, val shipping: Double,
    val dueDays: Int, val note: String
)

fun aiInvoicePrompt(description: String): String = """
    Turn this work description into invoice data. Reply with ONLY a JSON object, no markdown, in exactly this shape:
    {"client":"client name or empty","currency":"NPR","taxPercent":0,"discount":0,"shipping":0,"dueDays":7,"note":"","items":[{"description":"work item","qty":1,"rate":0}]}
    Rules: use only amounts/quantities stated in the description — never invent prices; rate 0 if not stated. Currency: NPR unless another is stated (AED/USD/INR/EUR). Keep item descriptions short.
    Description: $description
""".trimIndent()

/** Parse the AI JSON reply (tolerates code fences / surrounding text). */
fun parseAiInvoice(text: String): AiInvoiceDraft? {
    val start = text.indexOf('{'); val end = text.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return try {
        val o = JSONObject(text.substring(start, end + 1))
        val arr = o.optJSONArray("items") ?: return null
        val items = (0 until arr.length()).mapNotNull { i ->
            val it = arr.optJSONObject(i) ?: return@mapNotNull null
            val desc = it.optString("description").trim()
            if (desc.isBlank()) null
            else InvoiceItem(desc, it.optDouble("qty", 1.0).takeIf { q -> q > 0 } ?: 1.0,
                it.optDouble("rate", 0.0).coerceAtLeast(0.0))
        }
        if (items.isEmpty()) return null
        AiInvoiceDraft(
            client = o.optString("client").trim(),
            currency = o.optString("currency", "NPR").uppercase()
                .takeIf { it in listOf("NPR", "AED", "USD", "INR", "EUR") } ?: "NPR",
            items = items,
            taxPercent = o.optDouble("taxPercent", 0.0).coerceIn(0.0, 100.0),
            discount = o.optDouble("discount", 0.0).coerceAtLeast(0.0),
            shipping = o.optDouble("shipping", 0.0).coerceAtLeast(0.0),
            dueDays = o.optInt("dueDays", 7).coerceIn(0, 365),
            note = o.optString("note").trim()
        )
    } catch (_: Exception) { null }
}

// ---------- Styled PDF export ----------

/** A4 invoice PDF styled by the invoice's template. Returns the file. */
fun writeInvoicePdf(context: Context, inv: Invoice, brandName: String,
                    profile: BusinessProfile): File {
    val tpl = invoiceTemplate(inv.templateId)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "${inv.number}.pdf")
    val doc = PdfDocument()
    val pageW = 595f; val pageH = 842f; val margin = 48f
    val ink = Paint().apply { color = 0xFF111111.toInt() }
    val grey = Paint().apply { color = 0xFF6B7280.toInt() }
    val white = Paint().apply { color = 0xFFFFFFFF.toInt() }
    val soft = Paint().apply { color = 0xFFF3F4F6.toInt() }
    val hair = Paint().apply { color = 0xFFE5E7EB.toInt(); strokeWidth = 1f }
    fun text(p: Paint, size: Float, bold: Boolean = false) = Paint(p).apply {
        textSize = size; isFakeBoldText = bold }
    fun right(canvas: android.graphics.Canvas, s: String, x: Float, y: Float, p: Paint) {
        canvas.drawText(s, x - p.measureText(s), y, p)
    }
    val totals = invoiceTotals(inv.items, inv.taxPercent, inv.discount, inv.shipping)
    val fromName = profile.name.ifBlank { brandName }
    var pageNum = 1
    var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
    var canvas = page.canvas
    var y = margin
    fun newPage() {
        doc.finishPage(page); pageNum++
        page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        canvas = page.canvas; y = margin
    }
    // Header
    if (tpl.accentBar) canvas.drawRect(0f, 0f, pageW, 14f, ink)
    if (tpl.headerDark) {
        canvas.drawRect(0f, if (tpl.accentBar) 14f else 0f, pageW, 150f, ink)
        y = 64f
        val title = "${inv.type.uppercase()}"
        if (tpl.centeredTitle) {
            val p = text(white, 30f, true)
            canvas.drawText(title, (pageW - p.measureText(title)) / 2, y, p)
        } else canvas.drawText(title, margin, y, text(white, 30f, true))
        right(canvas, inv.number, pageW - margin, y, text(white, 16f, true))
        canvas.drawText(fromName, margin, y + 34f, text(white, 14f, true))
        right(canvas, fmtDate(inv.createdAt), pageW - margin, y + 34f, text(white, 11f))
        y = 186f
    } else {
        y = margin + 22f
        // Optional logo (picked image) top-left
        if (profile.logoUri.isNotBlank()) {
            try {
                context.contentResolver.openInputStream(Uri.parse(profile.logoUri))?.use { input ->
                    BitmapFactory.decodeStream(input)?.let { bmp ->
                        val h = 44f; val w = h * bmp.width / bmp.height.coerceAtLeast(1)
                        canvas.drawBitmap(bmp, null,
                            RectF(margin, y - 34f, margin + w.coerceAtMost(140f), y - 34f + h), null)
                    }
                }
            } catch (_: Exception) { /* logo optional — never fail the PDF */ }
        }
        val title = inv.type.uppercase()
        if (tpl.centeredTitle) {
            val p = text(ink, 28f, true)
            canvas.drawText(title, (pageW - p.measureText(title)) / 2, y, p)
        } else canvas.drawText(title, margin, y, text(ink, 28f, true))
        right(canvas, inv.number, pageW - margin, y, text(ink, 15f, true))
        y += 26f
        canvas.drawText(fromName, margin, y, text(ink, 13f, true))
        right(canvas, fmtDate(inv.createdAt), pageW - margin, y, text(grey, 11f))
        y += 18f
        canvas.drawLine(margin, y, pageW - margin, y, hair); y += 24f
    }
    // From / To blocks
    fun block(x: Float, heading: String, lines: List<String>): Float {
        var by = y
        canvas.drawText(heading, x, by, text(grey, 10f, true)); by += 18f
        lines.filter { it.isNotBlank() }.forEach {
            canvas.drawText(it.take(42), x, by, text(ink, 12f)); by += 16f }
        return by
    }
    val leftEnd = block(margin, "FROM", listOf(
        if (tpl.headerDark) "" else fromName, profile.address, profile.contact,
        if (profile.taxId.isNotBlank()) "Tax ID: ${profile.taxId}" else ""))
    val rightEnd = block(pageW / 2 + 12f, "BILLED TO", listOf(
        inv.client, inv.clientAddress, inv.clientContact,
        if (inv.clientTaxId.isNotBlank()) "Tax ID: ${inv.clientTaxId}" else "",
        if (inv.dueAt > 0) "Due: ${fmtDate(inv.dueAt)}" else ""))
    y = maxOf(leftEnd, rightEnd) + 18f
    // Items table
    val colQty = pageW - margin - 190f
    val colRate = pageW - margin - 110f
    val colAmt = pageW - margin
    if (tpl.tableHeaderDark) {
        canvas.drawRect(margin, y - 16f, pageW - margin, y + 8f, ink)
        val p = text(white, 11f, true)
        canvas.drawText("DESCRIPTION", margin + 10f, y, p)
        right(canvas, "QTY", colQty, y, p); right(canvas, "RATE", colRate, y, p)
        right(canvas, "AMOUNT", colAmt - 10f, y, p)
    } else {
        val p = text(grey, 10f, true)
        canvas.drawText("DESCRIPTION", margin, y, p)
        right(canvas, "QTY", colQty, y, p); right(canvas, "RATE", colRate, y, p)
        right(canvas, "AMOUNT", colAmt, y, p)
        canvas.drawLine(margin, y + 8f, pageW - margin, y + 8f, hair)
    }
    y += 30f
    inv.items.forEach { item ->
        if (y > pageH - 190f) newPage()
        canvas.drawText(item.description.take(46), margin + if (tpl.tableHeaderDark) 10f else 0f,
            y, text(ink, 12f))
        right(canvas, trimNum(item.qty), colQty, y, text(ink, 12f))
        right(canvas, money(item.rate, inv.currency), colRate, y, text(ink, 12f))
        right(canvas, money(item.qty * item.rate, inv.currency),
            colAmt - if (tpl.tableHeaderDark) 10f else 0f, y, text(ink, 12f))
        y += 12f
        canvas.drawLine(margin, y, pageW - margin, y, hair)
        y += 20f
    }
    // Totals
    y += 6f
    val boxX = pageW - margin - 230f
    val rows = mutableListOf<Pair<String, String>>()
    rows += "Subtotal" to money(totals.subtotal, inv.currency)
    if (inv.discount > 0) rows += "Discount" to "-${money(inv.discount, inv.currency)}"
    if (inv.taxPercent > 0) rows += "Tax (${trimNum(inv.taxPercent)}%)" to money(totals.tax, inv.currency)
    if (totals.shipping > 0) rows += "Shipping" to money(totals.shipping, inv.currency)
    rows.forEach { (label, value) ->
        canvas.drawText(label, boxX, y, text(grey, 12f))
        right(canvas, value, colAmt, y, text(ink, 12f)); y += 20f
    }
    if (tpl.totalBoxDark) {
        canvas.drawRoundRect(RectF(boxX - 12f, y - 18f, colAmt, y + 16f), 10f, 10f, ink)
        canvas.drawText("TOTAL", boxX, y + 4f, text(white, 13f, true))
        right(canvas, money(totals.total, inv.currency), colAmt - 12f, y + 4f,
            text(white, 14f, true))
        y += 38f
    } else {
        canvas.drawLine(boxX, y - 12f, colAmt, y - 12f, hair)
        canvas.drawText("TOTAL", boxX, y + 8f, text(ink, 14f, true))
        right(canvas, money(totals.total, inv.currency), colAmt, y + 8f, text(ink, 15f, true))
        y += 36f
    }
    if (inv.paidAmount > 0) {
        canvas.drawText("Paid", boxX, y, text(grey, 12f))
        right(canvas, money(inv.paidAmount, inv.currency), colAmt, y, text(ink, 12f)); y += 20f
        canvas.drawText("BALANCE DUE", boxX, y, text(ink, 12f, true))
        right(canvas, money(balanceDue(inv), inv.currency), colAmt, y, text(ink, 13f, true))
        y += 28f
    }
    // Footer: payment + note
    if (profile.paymentDetails.isNotBlank()) {
        if (y > pageH - 120f) newPage()
        canvas.drawText("PAYMENT DETAILS", margin, y, text(grey, 10f, true)); y += 18f
        profile.paymentDetails.lines().forEach {
            canvas.drawText(it.take(80), margin, y, text(ink, 12f)); y += 16f }
        y += 10f
    }
    if (inv.note.isNotBlank()) {
        if (y > pageH - 100f) newPage()
        canvas.drawText("NOTE", margin, y, text(grey, 10f, true)); y += 18f
        inv.note.lines().forEach {
            canvas.drawText(it.take(80), margin, y, text(ink, 12f)); y += 16f }
    }
    canvas.drawText("Thank you for your business.", margin, pageH - 44f, text(grey, 11f))
    doc.finishPage(page)
    file.outputStream().use { doc.writeTo(it) }
    doc.close()
    return file
}

// ---------- Demo invoice + fullscreen preview content ----------

/** Realistic demo invoice in [tpl] style (preview / demo autofill). */
fun demoInvoice(tpl: InvoiceTemplate): Invoice = Invoice(
    id = "demo", number = if (tpl.id == "quotation") "QTN-001" else "INV-001",
    type = if (tpl.id == "quotation") "Quotation" else "Invoice",
    client = "ABC Cafe",
    items = listOf(
        InvoiceItem("Social media management (monthly)", 1.0, 20000.0),
        InvoiceItem("Reel editing", 4.0, 2500.0),
        InvoiceItem("Ad campaign setup", 1.0, 5000.0)),
    taxPercent = 13.0, discount = 0.0, currency = "NPR", status = "Draft",
    note = "Payment within 7 days. Bank transfer / eSewa accepted.",
    createdAt = System.currentTimeMillis(), templateId = tpl.id,
    clientContact = "+977 9841234567", clientAddress = "Thamel, Kathmandu",
    shipping = if (tpl.id == "ecommerce") 500.0 else 0.0,
    dueAt = System.currentTimeMillis() + 7 * 86_400_000L)

/** Blank invoice skeleton in [tpl] style. */
fun blankInvoicePreview(tpl: InvoiceTemplate): Invoice = Invoice(
    id = "blank", number = if (tpl.id == "quotation") "QTN-___" else "INV-___",
    type = if (tpl.id == "quotation") "Quotation" else "Invoice",
    client = "", items = emptyList(), taxPercent = 0.0, discount = 0.0,
    currency = "NPR", status = "Draft", note = "",
    createdAt = System.currentTimeMillis(), templateId = tpl.id)

/** Full-page invoice rendering following the template's real PDF flags. */
@Composable
fun InvoicePreviewContent(tpl: InvoiceTemplate, inv: Invoice, demo: Boolean) {
    val totals = invoiceTotals(inv.items, inv.taxPercent, inv.discount, inv.shipping)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(Color.White).border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(16.dp))) {
        if (tpl.accentBar) Box(Modifier.fillMaxWidth().height(6.dp)
            .background(LimeAccent))
        if (tpl.headerDark) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF111111)).padding(20.dp),
                horizontalAlignment = if (tpl.centeredTitle)
                    Alignment.CenterHorizontally else Alignment.Start) {
                Text(inv.type.uppercase(), color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 24.sp)
                Text("${inv.number} · ${if (demo) "Bright Agency" else "Your Business"}",
                    color = Color(0xFFD1D5DB), fontSize = 12.sp)
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = if (tpl.centeredTitle)
                    Alignment.CenterHorizontally else Alignment.Start) {
                Text(inv.type.uppercase(), color = Color(0xFF111111),
                    fontWeight = FontWeight.Bold, fontSize = 24.sp)
                Text("${inv.number} · ${if (demo) "Bright Agency" else "Your Business"}",
                    color = Color(0xFF6B7280), fontSize = 12.sp)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text(if (inv.type == "Quotation") "PREPARED FOR" else "BILLED TO",
                color = Color(0xFF6B7280), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(inv.client.ifBlank { "—" }, color = Color(0xFF111111), fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold)
            listOf(inv.clientContact, inv.clientAddress)
                .filter { it.isNotBlank() }.forEach {
                    Text(it, color = Color(0xFF6B7280), fontSize = 12.sp) }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(if (tpl.tableHeaderDark) Color(0xFF111111) else Color(0xFFF7F7F8))
                .padding(horizontal = 12.dp, vertical = 8.dp)) {
                val hc = if (tpl.tableHeaderDark) Color.White else Color(0xFF6B7280)
                Text("ITEM", color = hc, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("QTY", color = hc, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(18.dp))
                Text("AMOUNT", color = hc, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold)
            }
            if (inv.items.isEmpty()) {
                repeat(3) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp,
                        vertical = 12.dp)) {
                        Box(Modifier.weight(1f).padding(end = 40.dp).height(5.dp)
                            .clip(RoundedCornerShape(3.dp)).background(Color(0xFFE5E7EB)))
                        Text("—", color = Color(0xFF6B7280), fontSize = 12.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E7EB)))
                }
            } else inv.items.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp,
                    vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.description, color = Color(0xFF111111), fontSize = 13.sp,
                            lineHeight = 18.sp)
                        Text("${trimNum(item.qty)} × ${money(item.rate, inv.currency)}",
                            color = Color(0xFF6B7280), fontSize = 11.sp)
                    }
                    Text(trimNum(item.qty), color = Color(0xFF6B7280), fontSize = 13.sp)
                    Spacer(Modifier.width(18.dp))
                    Text(money(item.qty * item.rate, inv.currency), color = Color(0xFF111111),
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E7EB)))
            }
            Spacer(Modifier.height(12.dp))
            if (demo) {
                Text(listOfNotNull(
                    "Subtotal ${money(totals.subtotal, inv.currency)}",
                    if (inv.taxPercent > 0)
                        "Tax ${trimNum(inv.taxPercent)}% ${money(totals.tax, inv.currency)}"
                    else null,
                    if (inv.shipping > 0)
                        "Shipping ${money(inv.shipping, inv.currency)}" else null
                ).joinToString(" · "), color = Color(0xFF6B7280), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
            }
            if (tpl.totalBoxDark) {
                Box(Modifier.align(Alignment.End).clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF111111)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("TOTAL  ${if (demo) money(totals.total, inv.currency) else "—"}",
                        color = Color.White, fontWeight = FontWeight.Bold,
                        fontSize = 15.sp)
                }
            } else {
                Text("TOTAL  ${if (demo) money(totals.total, inv.currency) else "—"}",
                    color = Color(0xFF111111), fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.End))
            }
            if (inv.note.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(inv.note, color = Color(0xFF6B7280), fontSize = 12.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ---------- Template gallery ----------

/**
 * Template gallery. Tap a template -> fullscreen preview (demo toggle).
 * [d]/[toast]/[onAiDraft]/[onUseDemo] are optional so existing callers
 * (PlanSell invoice screens) keep compiling unchanged; when supplied,
 * the preview also offers AI fill of the whole invoice and demo
 * autofill. Without them, AI fill stays available via
 * Invoices -> "AI quick create" (AiInvoiceDialog).
 */
@Composable
fun InvoiceTemplateGallery(
    selectedId: String,
    d: AppData? = null,
    toast: ((String) -> Unit)? = null,
    goWorkspace: (() -> Unit)? = null,
    onAiDraft: ((AiInvoiceDraft, InvoiceTemplate) -> Unit)? = null,
    onUseDemo: ((Invoice, InvoiceTemplate) -> Unit)? = null,
    onSelect: (InvoiceTemplate) -> Unit
) {
    var preview by remember { mutableStateOf<InvoiceTemplate?>(null) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp)) {
        items(INVOICE_TEMPLATES, key = { it.id },
            contentType = { "invoiceTemplate" }) { tpl ->
            val selected = tpl.id == selectedId
            Column(Modifier.width(132.dp).clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .border(if (selected) 2.dp else 1.dp, if (selected) Color(0xFF111111) else Color(0xFFE5E7EB),
                    RoundedCornerShape(18.dp))
                .clickable { preview = tpl }.padding(10.dp)) {
                // Mini preview mock: header, table rows and total box
                // follow this template's real PDF layout flags.
                Column(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(10.dp))
                    .background(Color.White).border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(10.dp))) {
                    if (tpl.accentBar) Box(Modifier.fillMaxWidth().height(5.dp)
                        .background(LimeAccent))
                    if (tpl.headerDark) {
                        Box(Modifier.fillMaxWidth().height(24.dp).background(Color(0xFF111111))
                            .padding(horizontal = 8.dp),
                            if (tpl.centeredTitle) Alignment.Center
                            else Alignment.CenterStart) {
                            Text("INVOICE", color = Color.White, fontSize = 9.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("INVOICE", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            color = Color(0xFF111111),
                            modifier = Modifier.padding(top = 6.dp)
                                .align(if (tpl.centeredTitle) Alignment.CenterHorizontally
                                       else Alignment.Start)
                                .padding(start = if (tpl.centeredTitle) 0.dp else 8.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    // Table header row
                    Row(Modifier.padding(horizontal = 8.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (tpl.tableHeaderDark) Color(0xFF111111) else Color(0xFFF7F7F8))
                        .padding(horizontal = 6.dp, vertical = 3.dp)) {
                        Text("ITEM", fontSize = 6.sp, fontWeight = FontWeight.Bold,
                            color = if (tpl.tableHeaderDark) Color.White else Color(0xFF6B7280),
                            modifier = Modifier.weight(1f))
                        Text("QTY", fontSize = 6.sp, fontWeight = FontWeight.Bold,
                            color = if (tpl.tableHeaderDark) Color.White else Color(0xFF6B7280))
                        Spacer(Modifier.width(8.dp))
                        Text("AMOUNT", fontSize = 6.sp, fontWeight = FontWeight.Bold,
                            color = if (tpl.tableHeaderDark) Color.White else Color(0xFF6B7280))
                    }
                    repeat(2) { row ->
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            .fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)
                                .padding(end = if (row == 0) 10.dp else 26.dp).height(4.dp)
                                .clip(RoundedCornerShape(2.dp)).background(Color(0xFFE5E7EB)))
                            Text(if (row == 0) "2" else "1", fontSize = 7.sp, color = Color(0xFF6B7280))
                            Spacer(Modifier.width(12.dp))
                            Text(if (row == 0) "240" else "90", fontSize = 7.sp,
                                fontWeight = FontWeight.SemiBold, color = Color(0xFF111111))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (tpl.totalBoxDark) {
                        Box(Modifier.padding(8.dp).align(Alignment.End)
                            .clip(RoundedCornerShape(6.dp)).background(Color(0xFF111111))
                            .padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text("TOTAL", color = Color.White, fontSize = 8.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("TOTAL", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111111),
                            modifier = Modifier.padding(end = 8.dp, bottom = 6.dp)
                                .align(Alignment.End))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tpl.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF111111), modifier = Modifier.weight(1f), maxLines = 1)
                    if (selected) Box(Modifier.size(18.dp).clip(CircleShape)
                        .background(LimeAccent), Alignment.Center) {
                        Icon(Icons.Filled.Check, "Selected", tint = Color(0xFF111111),
                            modifier = Modifier.size(12.dp))
                    }
                }
                Text(tpl.blurb, fontSize = 11.sp, color = Color(0xFF6B7280), maxLines = 1)
            }
        }
    }

    // Fullscreen invoice template preview (demo toggle + optional AI fill).
    preview?.let { tpl ->
        TemplatePreviewDialog(
            title = tpl.name,
            subtitle = tpl.blurb + if (tpl.id == selectedId) " · Currently selected" else "",
            d = d, toast = toast ?: {},
            onClose = { preview = null },
            onUse = { onSelect(tpl) },
            onUseDemo = onUseDemo?.let { useDemo ->
                { useDemo(demoInvoice(tpl), tpl) }
            },
            aiLabel = if (onAiDraft != null)
                "✦ AI fill whole invoice in this template" else null,
            aiInputLabel = "Describe the work (client, items, amounts, due days)",
            aiInputRequired = true,
            aiPrompt = if (onAiDraft != null) { desc -> aiInvoicePrompt(desc) }
                else null,
            onAiResult = if (onAiDraft != null) { text: String ->
                val draft = parseAiInvoice(text)
                if (draft == null) {
                    toast?.invoke("AI reply could not be read — try again"); false
                } else { onAiDraft(draft, tpl); true }
            } else null,
            goWorkspace = goWorkspace
        ) { demo ->
            InvoicePreviewContent(tpl,
                if (demo) demoInvoice(tpl) else blankInvoicePreview(tpl), demo)
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo invoice for ABC Cafe — totals include " +
                    "13% tax" + if (tpl.id == "ecommerce") " and shipping." else "."
                else "Blank template — client, items and totals are added " +
                    "in the invoice editor.",
                color = Color(0xFF6B7280), fontSize = 12.sp, lineHeight = 17.sp)
            if (onAiDraft == null) {
                Spacer(Modifier.height(6.dp))
                Text("AI fill: use \"✦ AI quick create\" on the Invoices " +
                    "screen — it fills client, items and amounts for you.",
                    color = Color(0xFF6B7280), fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
}

// ---------- Business profile / clients / items dialogs ----------

@Composable
fun BusinessProfileDialog(start: BusinessProfile, brandName: String,
                          onClose: () -> Unit, onSave: (BusinessProfile) -> Unit) {
    var name by remember { mutableStateOf(start.name.ifBlank { brandName }) }
    var address by remember { mutableStateOf(start.address) }
    var contact by remember { mutableStateOf(start.contact) }
    var taxId by remember { mutableStateOf(start.taxId) }
    var payment by remember { mutableStateOf(start.paymentDetails) }
    var logoUri by remember { mutableStateOf(start.logoUri) }
    val pickLogo = rememberImagePicker { uri -> logoUri = uri.toString() }
    AlertDialog(onDismissRequest = onClose, containerColor = Card,
        title = { Text("Business profile", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                Text("Printed on every invoice and quotation.",
                    color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Field(name, { name = it }, "Business name")
                Spacer(Modifier.height(10.dp))
                Field(address, { address = it }, "Address", singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Field(contact, { contact = it }, "Phone / email")
                Spacer(Modifier.height(10.dp))
                Field(taxId, { taxId = it }, "Tax / VAT / PAN ID")
                Spacer(Modifier.height(10.dp))
                Field(payment, { payment = it }, "Payment details (bank, eSewa…)",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(12.dp))
                PillButton(if (logoUri.isBlank()) "Add logo" else "Change logo",
                    Modifier.fillMaxWidth(), dark = false) { pickLogo() }
                if (logoUri.isNotBlank()) TextButton(onClick = { logoUri = "" }) {
                    Text("Remove logo", color = Muted) }
            }
        },
        confirmButton = {
            PillButton("Save profile") {
                onSave(BusinessProfile(name.trim(), address.trim(), contact.trim(),
                    taxId.trim(), payment.trim(), logoUri))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel", color = Muted) } })
}

@Composable
fun InvoiceClientsDialog(d: AppData, update: ((AppData) -> AppData) -> Unit,
                         onClose: () -> Unit, onPick: ((InvoiceClient) -> Unit)?,
                         toast: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var taxId by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, containerColor = Card,
        title = { Text("Clients", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                if (d.invoiceClients.isEmpty())
                    Text("No saved clients yet — add one below, then reuse in one tap.",
                        color = Muted, fontSize = 13.sp)
                d.invoiceClients.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontWeight = FontWeight.SemiBold, color = Ink)
                            Text(listOf(c.contact, c.address).filter { it.isNotBlank() }
                                .joinToString(" · "), color = Muted, fontSize = 12.sp)
                        }
                        if (onPick != null) PillButton("Use") { onPick(c); onClose() }
                        IconButton(onClick = {
                            update { it.copy(invoiceClients =
                                it.invoiceClients.filter { x -> x.id != c.id }) }
                            toast("Client deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
                SectionLabel("Add client")
                Field(name, { name = it }, "Client name")
                Spacer(Modifier.height(10.dp))
                Field(contact, { contact = it }, "Phone / email")
                Spacer(Modifier.height(10.dp))
                Field(address, { address = it }, "Address")
                Spacer(Modifier.height(10.dp))
                Field(taxId, { taxId = it }, "Tax / VAT / PAN ID")
                Spacer(Modifier.height(12.dp))
                PillButton("Save client", Modifier.fillMaxWidth(), dark = false) {
                    if (name.isBlank()) { toast("Client name needed"); return@PillButton }
                    update { it.copy(invoiceClients = listOf(InvoiceClient(newId(),
                        name.trim(), contact.trim(), address.trim(), taxId.trim(),
                        System.currentTimeMillis())) + it.invoiceClients) }
                    name = ""; contact = ""; address = ""; taxId = ""
                    toast("Client saved")
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text("Close", color = Muted) } })
}

@Composable
fun SavedItemsDialog(d: AppData, update: ((AppData) -> AppData) -> Unit,
                     onClose: () -> Unit, toast: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("NPR") }
    AlertDialog(onDismissRequest = onClose, containerColor = Card,
        title = { Text("Products & services", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                if (d.invoiceSavedItems.isEmpty())
                    Text("Save your services/products with prices — then tap to add them inside any invoice.",
                        color = Muted, fontSize = 13.sp)
                d.invoiceSavedItems.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold, color = Ink)
                            Text(money(item.rate, item.currency) +
                                if (item.unit.isNotBlank()) " / ${item.unit}" else "",
                                color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = {
                            update { it.copy(invoiceSavedItems =
                                it.invoiceSavedItems.filter { x -> x.id != item.id }) }
                            toast("Item deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
                SectionLabel("Add item")
                Field(name, { name = it }, "Name (e.g. Reel editing)")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(rate, { rate = it }, "Price", Modifier.weight(1f))
                    Field(unit, { unit = it }, "Unit (hour, post…)", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("NPR", "AED", "USD", "INR", "EUR").forEach { c ->
                        Chip(c, currency == c) { currency = c } }
                }
                Spacer(Modifier.height(12.dp))
                PillButton("Save item", Modifier.fillMaxWidth(), dark = false) {
                    if (name.isBlank()) { toast("Item name needed"); return@PillButton }
                    update { it.copy(invoiceSavedItems = listOf(SavedInvoiceItem(newId(),
                        name.trim(), rate.toDoubleOrNull() ?: 0.0, currency, unit.trim(),
                        System.currentTimeMillis())) + it.invoiceSavedItems) }
                    name = ""; rate = ""; unit = ""
                    toast("Item saved")
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text("Close", color = Muted) } })
}

// ---------- AI quick create ----------

@Composable
fun AiInvoiceDialog(d: AppData, onClose: () -> Unit,
                    onDraft: (AiInvoiceDraft) -> Unit, toast: (String) -> Unit,
                    goWorkspace: (() -> Unit)? = null) {
    var desc by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = onClose, containerColor = Card,
        title = { Text("AI quick invoice", fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text("Describe the work — AI fills client, items and amounts. " +
                    "You review and edit everything before saving.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                FixWithAiField(desc, { desc = it },
                    "Describe the work — e.g. Social media for ABC Cafe, 4 reels at 2500, management 20000, due in 7 days",
                    d, toast, goWorkspace = goWorkspace,
                    singleLine = false, minLines = 3,
                    contextHint = "invoice work description")
                if (!aiReady(d)) {
                    Spacer(Modifier.height(10.dp))
                    Text("Add your ${d.defaultTextProvider} API key + model in " +
                        "Workspace → AI providers first.", color = Muted, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            PillButton(if (busy) "Creating…" else "Create draft") {
                if (busy) return@PillButton
                if (desc.isBlank()) { toast("Describe the work first"); return@PillButton }
                if (!aiReady(d)) { toast("Connect AI in Workspace first"); return@PillButton }
                busy = true
                val provider = d.defaultTextProvider
                scope.launch {
                    when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                        d.selectedModels[provider] ?: "", aiInvoicePrompt(desc),
                        feature = "AI invoice")) {
                        is Ai.Result.Ok -> {
                            val draft = parseAiInvoice(r.value)
                            if (draft == null) toast("AI reply could not be read — try again")
                            else { onDraft(draft); onClose() }
                        }
                        is Ai.Result.Err -> toast(r.message)
                    }
                    busy = false
                }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel", color = Muted) } })
}
