package com.digitalroom.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.File
import java.time.LocalDate
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.min

// =====================================================================
// Change #17 UI — document generators (reuse invoice totals + styled
// invoice PDF), passport photo, barcode, labels, expiry reminders,
// Nepal tools, template library. White/black minimal, on-device.
// =====================================================================

val DocSuiteTools: List<ToolDef> = listOf(
    ToolDef("receipt", "Receipt", Icons.Filled.Receipt, "Business",
        "receipt payment received bill", Sub.DocTool("receipt")),
    ToolDef("estimate", "Estimate", Icons.Filled.Calculate, "Business",
        "estimate cost quote quotation", Sub.DocTool("estimate")),
    ToolDef("credit-note", "Credit Note", Icons.Filled.Undo, "Business",
        "credit note refund return invoice", Sub.DocTool("credit-note")),
    ToolDef("purchase-order", "Purchase Order", Icons.Filled.ShoppingCart, "Business",
        "purchase order po supplier buy", Sub.DocTool("purchase-order")),
    ToolDef("sales-order", "Sales Order", Icons.Filled.PointOfSale, "Business",
        "sales order customer order so", Sub.DocTool("sales-order")),
    ToolDef("proforma-invoice", "Proforma Invoice", Icons.Filled.Description, "Business",
        "proforma invoice advance customs pi", Sub.DocTool("proforma")),
    ToolDef("work-order", "Work Order", Icons.Filled.Engineering, "Business",
        "work order job assign scope", Sub.DocTool("work-order")),
    ToolDef("account-statement", "Account Statement", Icons.Filled.AccountBalance, "Business",
        "account statement balance ledger customer", Sub.DocTool("account-statement")),
    ToolDef("packing-slip", "Packing Slip", Icons.Filled.Inventory2, "Business",
        "packing slip shipment delivery box", Sub.DocTool("packing-slip")),
    ToolDef("timesheet", "Timesheet", Icons.Filled.Schedule, "Business",
        "timesheet hours work employee pay", Sub.DocTool("timesheet")),
    ToolDef("attendance", "Attendance", Icons.Filled.FactCheck, "Business",
        "attendance sheet present absent school office", Sub.DocTool("attendance")),
    ToolDef("certificate", "Certificate Maker", Icons.Filled.WorkspacePremium, "Business",
        "certificate maker achievement completion award degree appreciation " +
            "participation employee month training sports school corporate " +
            "excellence workshop internship volunteer merit seal signature",
        Sub.DocTool("certificate")),
    ToolDef("business-card", "Business Card Maker", Icons.Filled.Badge, "Business",
        "business card maker visiting card print qr vcard front back templates logo",
        Sub.DocTool("business-card")),
    ToolDef("letterhead", "Letterhead", Icons.Filled.Article, "Business",
        "letterhead maker company letter pad", Sub.DocTool("letterhead")),
    ToolDef("site-visit-report", "Site Visit Report", Icons.Filled.Assignment, "Business",
        "job site visit report inspection findings", Sub.DocTool("site-visit")),
    ToolDef("quotation", "Quotation", Icons.Filled.RequestQuote, "Business",
        "quotation quote estimate convert invoice", Sub.DocTool("quotation")),
    ToolDef("template-library", "Template Library", Icons.Filled.MenuBook, "Business",
        "template library letter agreement nepal uae usa uk australia canada hr legal education",
        Sub.DocTool("template-library")),
    ToolDef("passport-photo", "Passport Photo", Icons.Filled.Portrait, "Business",
        "passport photo maker id photo size print sheet", Sub.DocTool("passport-photo")),
    ToolDef("barcode", "Barcode Generator", Icons.Filled.QrCode2, "Business",
        "barcode generator ean upc code128 qr zxing", Sub.DocTool("barcode")),
    ToolDef("label-maker", "Label Maker", Icons.Filled.Label, "Business",
        "label maker sticker address price tag print", Sub.DocTool("label-maker")),
    ToolDef("expiry-reminder", "Expiry Reminder", Icons.Filled.Notifications, "Manage",
        "expiry reminder document passport visa licence renewal alert",
        Sub.DocTool("expiry-reminder")),
    ToolDef("preeti-converter", "Preeti ↔ Unicode", Icons.Filled.Translate, "Nepal",
        "preeti unicode nepali converter font kantipur", Sub.DocTool("preeti-converter")),
    ToolDef("nepal-postal", "Nepal Postal Code", Icons.Filled.LocationOn, "Nepal",
        "nepal postal code zip pin kathmandu pokhara", Sub.DocTool("nepal-postal")),
    ToolDef("nepali-templates", "Nepali Templates", Icons.Filled.Description, "Nepal",
        "nepali template nibedan sifaris bida samjhauta निवेदन",
        Sub.DocTool("nepali-templates"))
)

@Composable
fun DocToolScreen(toolId: String, d: AppData, update: ((AppData) -> AppData) -> Unit,
                  go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit,
                  goWorkspace: (() -> Unit)? = null) {
    when (toolId) {
        "certificate" -> CertificateMakerScreen(d, update, back, goWorkspace, toast)
        // Premium maker (LetterheadMaker.kt); writeLetterheadPdf remains
        // for previously saved letterhead documents.
        "letterhead" -> LetterheadMakerScreen(d, update, back, goWorkspace, toast)
        "quotation" -> QuotationScreen(d, update, go, back, toast)
        "template-library" -> TemplateLibraryScreen(d, update, back, toast, "All", goWorkspace)
        "nepali-templates" -> TemplateLibraryScreen(d, update, back, toast, "Nepal", goWorkspace)
        "passport-photo" -> PassportPhotoScreen(back, toast)
        "barcode" -> BarcodeScreen(back, toast)
        "label-maker" -> LabelMakerScreen(back, toast)
        "expiry-reminder" -> ExpiryScreen(d, update, back, toast, goWorkspace)
        "preeti-converter" -> PreetiScreen(back, toast)
        "nepal-postal" -> NepalPostalScreen(back, toast)
        // Premium maker (BusinessCardMaker.kt); the generic doc generator
        // + writeBusinessCardPdf remain for previously saved documents.
        "business-card" -> BusinessCardMakerScreen(d, update, back, goWorkspace, toast)
        else -> {
            val def = docTypeById(toolId)
            if (def == null) Screen("Tool", back) { Text("Tool not found.", color = Muted) }
            else DocGeneratorScreen(def, d, update, back, toast, goWorkspace)
        }
    }
}

// ---------- Shared saved-document helpers ----------
fun nextDocNumber(d: AppData, def: DocTypeDef): String {
    val maxUsed = d.businessDocs.filter { it.type == def.id }
        .mapNotNull { it.number.removePrefix("${def.prefix}-").toIntOrNull() }.maxOrNull() ?: 0
    return "${def.prefix}-" + (maxUsed + 1).toString().padStart(3, '0')
}

fun saveBusinessDoc(update: ((AppData) -> AppData) -> Unit, doc: BusinessDoc) {
    update { data -> data.copy(businessDocs =
        if (data.businessDocs.any { it.id == doc.id })
            data.businessDocs.map { if (it.id == doc.id) doc else it }
        else listOf(doc) + data.businessDocs) }
}

/** PDF for a saved document: styled invoice engine for item documents,
 *  dedicated layouts for certificate / card / letterhead, plain otherwise. */
fun writeBusinessDocPdf(context: Context, doc: BusinessDoc, brandName: String,
                        profile: BusinessProfile): File {
    val def = docTypeById(doc.type)
    return when (doc.type) {
        "certificate" -> writeCertificatePdf(context, doc, brandName, profile)
        "business-card" -> writeBusinessCardPdf(context, doc)
        "letterhead" -> writeLetterheadPdf(context, doc, brandName, profile)
        else -> if (def?.showItems == true && doc.items.isNotEmpty()) {
            val inv = Invoice(doc.id, doc.number.ifBlank { doc.title }, doc.title,
                doc.party, doc.items, doc.taxPercent, doc.discount, doc.currency,
                "Draft", listOf(
                    def.extraFields.mapNotNull { f ->
                        doc.fields[f.key]?.takeIf { it.isNotBlank() }
                            ?.let { "${f.label}: $it" } }.joinToString("\n"),
                    doc.body).filter { it.isNotBlank() }.joinToString("\n"),
                doc.createdAt.takeIf { it > 0 } ?: System.currentTimeMillis(),
                paidAmount = doc.paidAmount)
            writeInvoicePdf(context, inv, brandName, profile)
        } else writePdf(context,
            "${doc.number.ifBlank { doc.title }.replace(Regex("[^A-Za-z0-9._-]"), "_")}.pdf",
            doc.title, businessDocText(doc, brandName, profile))
    }
}

private fun wrapLines(text: String, paint: Paint, maxWidth: Float): List<String> {
    val lines = mutableListOf<String>()
    text.lines().forEach { raw ->
        if (raw.isBlank()) { lines.add(""); return@forEach }
        var rest = raw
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

private fun exportFile(context: Context, name: String): File =
    File(File(context.cacheDir, "exports").apply { mkdirs() }, name)

fun writeCertificatePdf(context: Context, doc: BusinessDoc, brandName: String,
                        profile: BusinessProfile): File {
    val file = exportFile(context, "${doc.number.ifBlank { "certificate" }}.pdf")
    val pdf = PdfDocument()
    val page = pdf.startPage(PdfDocument.PageInfo.Builder(842, 595, 1).create())
    val c = page.canvas
    val ink = Paint().apply { color = 0xFF111111.toInt() }
    val grey = Paint().apply { color = 0xFF6B7280.toInt() }
    fun p(base: Paint, size: Float, bold: Boolean = false) =
        Paint(base).apply { textSize = size; isFakeBoldText = bold }
    c.drawRect(0f, 0f, 842f, 595f, Paint().apply { color = 0xFFFFFFFF.toInt() })
    c.drawRect(24f, 24f, 818f, 571f, Paint(ink).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f })
    c.drawRect(36f, 36f, 806f, 559f, Paint(grey).apply {
        style = Paint.Style.STROKE; strokeWidth = 1f })
    fun centered(s: String, y: Float, paint: Paint) =
        c.drawText(s, (842f - paint.measureText(s)) / 2, y, paint)
    centered("CERTIFICATE", 130f, p(ink, 40f, true))
    centered(doc.fields["achievement"]?.let { "of Achievement" } ?: "", 168f, p(grey, 16f))
    centered("This is to certify that", 225f, p(grey, 15f))
    centered(doc.party.ifBlank { "—" }, 278f, p(ink, 34f, true))
    var y = 322f
    wrapLines(doc.fields["achievement"].orEmpty(), p(ink, 16f), 640f).forEach {
        centered(it, y, p(ink, 16f)); y += 24f }
    val issuer = doc.fields["issuer"]?.ifBlank { null }
        ?: profile.name.ifBlank { brandName }
    centered(issuer, 448f, p(ink, 15f, true))
    centered(doc.dateText, 474f, p(grey, 13f))
    val signatory = doc.fields["signatory"].orEmpty()
    c.drawLine(600f, 500f, 770f, 500f, Paint(grey).apply { strokeWidth = 1f })
    if (signatory.isNotBlank()) centered(signatory, 522f, p(ink, 13f))
    pdf.finishPage(page)
    file.outputStream().use { pdf.writeTo(it) }; pdf.close()
    return file
}

fun writeBusinessCardPdf(context: Context, doc: BusinessDoc): File {
    val file = exportFile(context, "business-cards.pdf")
    val pdf = PdfDocument()
    val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val c = page.canvas
    val ink = Paint().apply { color = 0xFF111111.toInt() }
    val grey = Paint().apply { color = 0xFF6B7280.toInt() }
    fun p(base: Paint, size: Float, bold: Boolean = false) =
        Paint(base).apply { textSize = size; isFakeBoldText = bold }
    val cardW = 241f; val cardH = 156f; val gapX = 24f; val gapY = 18f
    val startX = (595f - cardW * 2 - gapX) / 2; var y = 40f
    repeat(4) {
        for (col in 0..1) {
            val x = startX + col * (cardW + gapX)
            c.drawRoundRect(RectF(x, y, x + cardW, y + cardH), 10f, 10f,
                Paint(grey).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f })
            c.drawRect(x, y, x + cardW, y + 6f, ink)
            var ty = y + 42f
            c.drawText(doc.party.ifBlank { "Your Name" }, x + 18f, ty, p(ink, 17f, true)); ty += 20f
            listOf(doc.fields["role"], doc.fields["company"]).forEach {
                if (!it.isNullOrBlank()) { c.drawText(it, x + 18f, ty, p(grey, 11.5f)); ty += 17f } }
            ty = y + cardH - 52f
            listOf(doc.fields["phone"], doc.fields["email"],
                doc.fields["website"], doc.fields["address"]).forEach {
                if (!it.isNullOrBlank()) { c.drawText(it.take(38), x + 18f, ty, p(ink, 10.5f)); ty += 15f } }
        }
        y += cardH + gapY
    }
    pdf.finishPage(page)
    file.outputStream().use { pdf.writeTo(it) }; pdf.close()
    return file
}

fun writeLetterheadPdf(context: Context, doc: BusinessDoc, brandName: String,
                       profile: BusinessProfile): File {
    val file = exportFile(context, "letterhead.pdf")
    val pdf = PdfDocument()
    val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val c = page.canvas
    val ink = Paint().apply { color = 0xFF111111.toInt() }
    val grey = Paint().apply { color = 0xFF6B7280.toInt() }
    fun p(base: Paint, size: Float, bold: Boolean = false) =
        Paint(base).apply { textSize = size; isFakeBoldText = bold }
    c.drawRect(0f, 0f, 595f, 12f, ink)
    c.drawText(doc.party.ifBlank { profile.name.ifBlank { brandName } },
        48f, 74f, p(ink, 24f, true))
    var y = 98f
    doc.fields["tagline"]?.takeIf { it.isNotBlank() }?.let {
        c.drawText(it, 48f, y, p(grey, 12.5f)); y += 20f }
    doc.fields["contact"]?.takeIf { it.isNotBlank() }?.lines()?.forEach {
        c.drawText(it.take(80), 48f, y, p(grey, 11.5f)); y += 17f }
    y += 6f
    c.drawLine(48f, y, 547f, y, Paint(ink).apply { strokeWidth = 1.6f }); y += 34f
    wrapLines(doc.fields["letter"].orEmpty(), p(ink, 12.5f), 499f).forEach {
        if (y < 790f) c.drawText(it, 48f, y, p(ink, 12.5f)); y += 19f }
    c.drawLine(48f, 796f, 547f, 796f, Paint(grey).apply { strokeWidth = 0.8f })
    pdf.finishPage(page)
    file.outputStream().use { pdf.writeTo(it) }; pdf.close()
    return file
}

// ---------- "Fix with AI" field classification (pure — unit tested) ----------

/**
 * Authored-prose extra fields get Fix with AI; identifier fields never do.
 * Multiline alone is not enough: delivery address/date and letterhead
 * contact (address/phone/email) are multiline but must not be rewritten.
 */
fun docExtraFieldWantsAiFix(field: DocFieldDef): Boolean =
    field.multiline && field.key !in setOf("delivery", "contact")

/**
 * Template-library placeholders that hold authored prose (reason, scope,
 * obligations, request…) get Fix with AI. Names, dates, amounts, phone,
 * email, addresses and other identifiers never do. English + Nepali.
 */
fun templatePlaceholderWantsAiFix(placeholder: String): Boolean {
    val p = placeholder.lowercase()
    val proseHints = listOf(
        "reason", "scope", "obligation", "your request", "subject",
        "purpose", "advance", "details", "description", "message",
        "कारण", "विषय", "प्रयोजन", "दायित्व", "अनुरोधको विवरण")
    return proseHints.any { it in p }
}

// ---------- Generic document generator screen ----------
@Composable
fun DocGeneratorScreen(def: DocTypeDef, d: AppData,
                       update: ((AppData) -> AppData) -> Unit,
                       back: () -> Unit, toast: (String) -> Unit,
                       goWorkspace: (() -> Unit)? = null) {
    val context = LocalContext.current
    var editingId by remember(def.id) { mutableStateOf<String?>(null) }
    var number by remember(def.id) { mutableStateOf(nextDocNumber(d, def)) }
    var party by remember(def.id) { mutableStateOf("") }
    var dateText by remember(def.id) { mutableStateOf(LocalDate.now().toString()) }
    var currency by remember(def.id) { mutableStateOf("NPR") }
    var tax by remember(def.id) { mutableStateOf("0") }
    var discount by remember(def.id) { mutableStateOf("0") }
    var shipping by remember(def.id) { mutableStateOf("0") }
    var paid by remember(def.id) { mutableStateOf("0") }
    var note by remember(def.id) { mutableStateOf("") }
    val fields = remember(def.id) { mutableStateMapOf<String, String>() }
    var items by remember(def.id) {
        mutableStateOf(listOf(Triple("", "1", "0"))) }
    var showTemplatePreview by remember(def.id) { mutableStateOf(false) }

    fun currentDoc(): BusinessDoc = BusinessDoc(
        id = editingId ?: newId(), type = def.id, title = def.title,
        number = number.trim(), party = party.trim(), dateText = dateText.trim(),
        items = if (def.showItems) items.mapNotNull { (desc, qty, rate) ->
            if (desc.isBlank()) null else InvoiceItem(desc.trim(),
                qty.toDoubleOrNull() ?: 1.0, rate.toDoubleOrNull() ?: 0.0) }
            else emptyList(),
        fields = fields.toMap(), body = note.trim(), currency = currency,
        taxPercent = tax.toDoubleOrNull() ?: 0.0,
        discount = discount.toDoubleOrNull() ?: 0.0,
        shipping = shipping.toDoubleOrNull() ?: 0.0,
        paidAmount = paid.toDoubleOrNull() ?: 0.0,
        createdAt = System.currentTimeMillis())

    fun load(doc: BusinessDoc) {
        editingId = doc.id; number = doc.number; party = doc.party
        dateText = doc.dateText; currency = doc.currency
        tax = trimNum(doc.taxPercent); discount = trimNum(doc.discount)
        shipping = trimNum(doc.shipping); paid = trimNum(doc.paidAmount)
        note = doc.body; fields.clear(); fields.putAll(doc.fields)
        items = doc.items.map { Triple(it.description, trimNum(it.qty), trimNum(it.rate)) }
            .ifEmpty { listOf(Triple("", "1", "0")) }
    }
    fun reset() {
        editingId = null; number = nextDocNumber(d, def); party = ""
        dateText = LocalDate.now().toString(); note = ""; fields.clear()
        items = listOf(Triple("", "1", "0")); tax = "0"; discount = "0"
        shipping = "0"; paid = "0"
    }

    val totals = invoiceTotals(currentDoc().items, tax.toDoubleOrNull() ?: 0.0,
        discount.toDoubleOrNull() ?: 0.0, shipping.toDoubleOrNull() ?: 0.0)
    val saved = d.businessDocs.filter { it.type == def.id }

    Screen(def.title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("doc-${def.id}"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text(def.blurb + " Uses your business profile (Invoices → Business profile) " +
                    "on the PDF.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                PillButton("Preview template (demo / blank / AI fill)",
                    Modifier.fillMaxWidth(), dark = false) {
                    showTemplatePreview = true
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { Field(number, { number = it }, "Number") }
                    Box(Modifier.weight(1f)) { Field(dateText, { dateText = it }, "Date") }
                }
                Spacer(Modifier.height(10.dp))
                Field(party, { party = it }, def.partyLabel)
                def.extraFields.forEach { f ->
                    Spacer(Modifier.height(10.dp))
                    if (docExtraFieldWantsAiFix(f)) {
                        FixWithAiField(fields[f.key] ?: "",
                            { fields[f.key] = it }, f.label, d, toast,
                            goWorkspace = goWorkspace,
                            singleLine = false, minLines = 3,
                            contextHint = "${def.title} — ${f.label}")
                    } else {
                        Field(fields[f.key] ?: "", { fields[f.key] = it }, f.label,
                            singleLine = !f.multiline,
                            minLines = if (f.multiline) 3 else 1)
                    }
                }
                if (def.showItems) {
                    SectionLabel("Items")
                    Text("${def.itemLabel} · ${def.qtyLabel} · ${def.rateLabel}",
                        color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                }
            }
            if (def.showItems) {
                items(items.size, key = { it }, contentType = { "docItemRow" }) { idx ->
                    val (desc, qty, rate) = items[idx]
                    FixWithAiField(desc, { v -> items = items.mapIndexed { i, t ->
                        if (i == idx) t.copy(first = v) else t } },
                        def.itemLabel, d, toast, goWorkspace = goWorkspace,
                        singleLine = false, minLines = 1,
                        contextHint = "${def.title} item ${idx + 1} description")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(0.8f)) {
                            Field(qty, { v -> items = items.mapIndexed { i, t ->
                                if (i == idx) t.copy(second = v) else t } }, def.qtyLabel) }
                        Box(Modifier.weight(1f)) {
                            Field(rate, { v -> items = items.mapIndexed { i, t ->
                                if (i == idx) t.copy(third = v) else t } }, def.rateLabel) }
                        IconButton(onClick = {
                            items = items.filterIndexed { i, _ -> i != idx }
                                .ifEmpty { listOf(Triple("", "1", "0")) } }) {
                            Icon(Icons.Filled.Close, "Remove item", tint = Muted) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                item {
                    PillButton("+ Add item", Modifier.fillMaxWidth(), dark = false) {
                        items = items + Triple("", "1", "0") }
                    Spacer(Modifier.height(12.dp))
                    ChipRow(listOf("NPR", "AED", "USD", "INR", "EUR", "GBP", "AUD", "CAD"),
                        currency) { currency = it }
                }
            }
            item {
                if (def.showTotals) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) { Field(tax, { tax = it }, "Tax %") }
                        Box(Modifier.weight(1f)) { Field(discount, { discount = it }, "Discount") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) { Field(shipping, { shipping = it }, "Shipping") }
                        Box(Modifier.weight(1f)) { Field(paid, { paid = it }, "Paid amount") }
                    }
                    Spacer(Modifier.height(12.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Subtotal ${money(totals.subtotal, currency)} · " +
                            "Tax ${money(totals.tax, currency)}",
                            color = Muted, fontSize = 13.sp)
                        Text("TOTAL ${money(totals.total, currency)}",
                            fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
                        if (def.id == "timesheet")
                            Text("Total hours: ${trimNum(currentDoc().items.sumOf { it.qty })}",
                                color = Muted, fontSize = 13.sp)
                        if (def.id == "account-statement")
                            Text("Closing balance: " + money(statementBalance(
                                fields["opening"]?.toDoubleOrNull() ?: 0.0, totals.total,
                                fields["payments"]?.toDoubleOrNull() ?: 0.0), currency),
                                color = Muted, fontSize = 13.sp)
                    }
                }
                if (def.id == "attendance") {
                    val pct = attendancePercent(
                        fields["workingDays"]?.toDoubleOrNull() ?: 0.0,
                        fields["present"]?.toDoubleOrNull() ?: 0.0)
                    if (pct != null) {
                        Spacer(Modifier.height(12.dp))
                        CardBox(Modifier.fillMaxWidth()) {
                            Text("Attendance: ${trimNum(pct)}%",
                                fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FixWithAiField(note, { note = it }, "Note (optional)",
                    d, toast, goWorkspace = goWorkspace,
                    singleLine = false, minLines = 2,
                    contextHint = "${def.title} note")
                SectionLabel("Live preview")
                StyledBusinessDocPreview(currentDoc(), def,
                    d.activeBrand.name, d.businessProfile)
                Spacer(Modifier.height(16.dp))
                PillButton(if (editingId == null) "Save ${def.title}" else "Save changes",
                    Modifier.fillMaxWidth()) {
                    val doc = currentDoc()
                    saveBusinessDoc(update, doc); editingId = doc.id
                    toast("${def.title} ${doc.number} saved")
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Share PDF", Modifier.weight(1f), dark = false) {
                        try {
                            val file = writeBusinessDocPdf(context, currentDoc(),
                                d.activeBrand.name, d.businessProfile)
                            shareFile(context, file, "application/pdf", "Share ${def.title}")
                        } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                    }
                    PillButton("Share text", Modifier.weight(1f), dark = false) {
                        shareText(context, businessDocText(currentDoc(),
                            d.activeBrand.name, d.businessProfile), "Share ${def.title}")
                    }
                    PillButton("New", Modifier.weight(0.7f), dark = false) { reset() }
                }
                if (saved.isNotEmpty()) SectionLabel("Saved ${def.title}s")
            }
            items(saved, key = { it.id }, contentType = { "savedDoc" }) { doc ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text("${doc.number} · ${doc.party.ifBlank { "—" }}",
                        fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 15.sp)
                    Text(doc.dateText, color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("PDF", Modifier.weight(1f)) {
                            try {
                                val file = writeBusinessDocPdf(context, doc,
                                    d.activeBrand.name, d.businessProfile)
                                shareFile(context, file, "application/pdf", "Share ${def.title}")
                            } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                        }
                        PillButton("Edit", Modifier.weight(1f), dark = false) { load(doc) }
                        IconButton(onClick = {
                            update { it.copy(businessDocs =
                                it.businessDocs.filter { x -> x.id != doc.id }) }
                            toast("Deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }

    // Fullscreen document-template preview (demo toggle + AI fill whole doc).
    if (showTemplatePreview) {
        TemplatePreviewDialog(
            title = def.title,
            subtitle = def.blurb,
            d = d, toast = toast,
            onClose = { showTemplatePreview = false },
            onUse = { /* already in this generator — just close */ },
            onUseDemo = {
                load(demoBusinessDoc(def)); editingId = null
                number = nextDocNumber(d, def)
                toast("Demo ${def.title.lowercase()} loaded — replace every detail")
            },
            aiLabel = "✦ AI fill whole ${def.title.lowercase()}",
            aiInputLabel = "Describe it: who, items, amounts, dates…",
            aiInputRequired = true,
            aiPrompt = { details -> docAiFillPrompt(def, details) },
            onAiResult = { text ->
                val parsed = parseAiBusinessDoc(text, def)
                if (parsed == null) {
                    toast("AI reply could not be read — try again"); false
                } else {
                    load(parsed); editingId = null
                    number = nextDocNumber(d, def)
                    toast("AI draft ready — review every field before saving")
                    true
                }
            },
            goWorkspace = goWorkspace
        ) { demo ->
            StyledBusinessDocPreview(
                if (demo) demoBusinessDoc(def) else blankBusinessDoc(def), def,
                if (demo) "Bright Agency" else d.activeBrand.name,
                if (demo) BusinessProfile(name = "Bright Agency",
                    address = "Office 12, Business Bay, Dubai, UAE",
                    contact = "+971 50 123 4567 · hello@brightagency.example.com")
                else d.businessProfile)
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo data filled in — \"Use with demo data\" " +
                    "loads it into the form above."
                else "Blank template — number, ${def.partyLabel.lowercase()} " +
                    "and fields are filled in the form.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

// ---------- Quotation (extends Invoices — convert to invoice) ----------
@Composable
fun QuotationScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                    go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val quotations = d.invoices.filter { it.type == "Quotation" }
    var previewInv by remember { mutableStateOf<Invoice?>(null) }
    Screen("Quotation", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("quotation"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text("Quotations live in Invoices (same engine, templates and PDF). " +
                    "Create one there, then convert it to an invoice here when the client accepts.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                PillButton("New quotation in Invoices", Modifier.fillMaxWidth()) {
                    go(Sub.Invoices) }
                if (quotations.isEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Text("No quotations yet.", fontWeight = FontWeight.SemiBold, color = Ink)
                } else SectionLabel("Your quotations")
            }
            items(quotations, key = { it.id }, contentType = { "quotation" }) { inv ->
                val totals = invoiceTotals(inv.items, inv.taxPercent, inv.discount, inv.shipping)
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text("${inv.number} · ${inv.client.ifBlank { "No client" }}",
                        fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 15.sp)
                    Text("${fmtDate(inv.createdAt)} · ${money(totals.total, inv.currency)}",
                        color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Preview", Modifier.weight(0.9f), dark = false) {
                            previewInv = inv }
                        PillButton("Convert to Invoice", Modifier.weight(1.4f)) {
                            val maxUsed = d.invoices.filter { it.type == "Invoice" }
                                .mapNotNull { it.number.removePrefix("INV-").toIntOrNull() }
                                .maxOrNull() ?: 0
                            val converted = inv.copy(id = newId(), type = "Invoice",
                                number = "INV-" + (maxUsed + 1).toString().padStart(3, '0'),
                                status = "Draft", paidAmount = 0.0,
                                createdAt = System.currentTimeMillis())
                            update { it.copy(invoices = listOf(converted) + it.invoices) }
                            toast("Created invoice ${converted.number} from ${inv.number}")
                        }
                        PillButton("PDF", Modifier.weight(0.8f), dark = false) {
                            try {
                                val file = writeInvoicePdf(context, inv,
                                    d.activeBrand.name, d.businessProfile)
                                shareFile(context, file, "application/pdf", "Share quotation")
                            } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
    previewInv?.let { inv ->
        AlertDialog(onDismissRequest = { previewInv = null }, containerColor = Card,
            title = { Text("Quotation ${inv.number}",
                fontWeight = FontWeight.SemiBold, color = Ink) },
            text = {
                Column(Modifier.heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())) {
                    StyledInvoicePreview(invoiceTemplate(inv.templateId), inv,
                        brandName = d.activeBrand.name, profile = d.businessProfile)
                }
            },
            confirmButton = {
                PillButton("Close") { previewInv = null }
            })
    }
}

// ---------- Passport Photo Maker ----------
data class PassportSize(val label: String, val wMm: Float, val hMm: Float)
val PASSPORT_SIZES = listOf(
    PassportSize("35 × 45 mm (Nepal / UK / EU)", 35f, 45f),
    PassportSize("2 × 2 inch (USA)", 50.8f, 50.8f),
    PassportSize("33 × 48 mm (China)", 33f, 48f),
    PassportSize("40 × 60 mm", 40f, 60f),
    PassportSize("45 × 45 mm", 45f, 45f)
)

fun cropForPassport(src: Bitmap, aspect: Float, zoom: Float,
                    offsetX: Float, offsetY: Float): Bitmap {
    val srcAspect = src.width.toFloat() / src.height
    var cropW: Int; var cropH: Int
    if (srcAspect > aspect) { cropH = src.height; cropW = (cropH * aspect).toInt() }
    else { cropW = src.width; cropH = (cropW / aspect).toInt() }
    cropW = (cropW / zoom).toInt().coerceIn(1, src.width)
    cropH = (cropH / zoom).toInt().coerceIn(1, src.height)
    val maxX = src.width - cropW; val maxY = src.height - cropH
    val x = (maxX / 2 + offsetX * maxX / 2).toInt().coerceIn(0, maxX)
    val y = (maxY / 2 + offsetY * maxY / 2).toInt().coerceIn(0, maxY)
    return Bitmap.createBitmap(src, x, y, cropW, cropH)
}

fun writePassportSheetPdf(context: Context, photo: Bitmap,
                          size: PassportSize, copies: Int): File {
    val file = exportFile(context, "passport-photos.pdf")
    val pdf = PdfDocument()
    val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val c = page.canvas
    val wPt = size.wMm * 72f / 25.4f; val hPt = size.hMm * 72f / 25.4f
    val cols = maxOf(1, ((595f - 72f) / (wPt + 12f)).toInt())
    var x = 36f; var y = 36f; var col = 0
    val border = Paint().apply { color = 0xFF9CA3AF.toInt()
        style = Paint.Style.STROKE; strokeWidth = 0.7f }
    repeat(copies) {
        c.drawBitmap(photo, null, RectF(x, y, x + wPt, y + hPt), null)
        c.drawRect(x, y, x + wPt, y + hPt, border)
        col++; x += wPt + 12f
        if (col >= cols) { col = 0; x = 36f; y += hPt + 12f }
    }
    pdf.finishPage(page)
    file.outputStream().use { pdf.writeTo(it) }; pdf.close()
    return file
}

@Composable
fun PassportPhotoScreen(back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var size by remember { mutableStateOf(PASSPORT_SIZES[0]) }
    var copies by remember { mutableStateOf("6") }
    var zoom by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    val pick = rememberImagePicker { uri: Uri ->
        bitmap = decodeScaled(context, uri, 1600)
        if (bitmap == null) toast("Could not read that image")
    }
    val cropped = remember(bitmap, size, zoom, offsetX, offsetY) {
        bitmap?.let { cropForPassport(it, size.wMm / size.hMm, zoom, offsetX, offsetY) }
    }
    Screen("Passport Photo", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("passport"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text("Crop a photo to passport size and print a sheet of copies. " +
                    "Use a plain light background photo; for background cleanup try BG Remover first. " +
                    "Always check your country's exact photo rules — this tool only crops and sizes.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                PillButton(if (bitmap == null) "Pick photo" else "Pick another photo",
                    Modifier.fillMaxWidth()) { pick() }
                SectionLabel("Size")
                ChipRow(PASSPORT_SIZES.map { it.label }, size.label) { label ->
                    size = PASSPORT_SIZES.first { it.label == label } }
                SectionLabel("Copies on A4 sheet")
                ChipRow(listOf("4", "6", "8", "12"), copies) { copies = it }
                if (cropped != null) {
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.fillMaxWidth(), Alignment.Center) {
                        Image(cropped.asImageBitmap(), "Passport photo preview",
                            Modifier.width(180.dp)
                                .aspectRatio(size.wMm / size.hMm)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Hairline, RoundedCornerShape(8.dp)))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Zoom", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                    Slider(zoom, { zoom = it }, valueRange = 1f..2.5f,
                        colors = SliderDefaults.colors(thumbColor = Ink,
                            activeTrackColor = Ink, inactiveTrackColor = Hairline))
                    Text("Move left / right", fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp, color = Ink)
                    Slider(offsetX, { offsetX = it }, valueRange = -1f..1f,
                        colors = SliderDefaults.colors(thumbColor = Ink,
                            activeTrackColor = Ink, inactiveTrackColor = Hairline))
                    Text("Move up / down", fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp, color = Ink)
                    Slider(offsetY, { offsetY = it }, valueRange = -1f..1f,
                        colors = SliderDefaults.colors(thumbColor = Ink,
                            activeTrackColor = Ink, inactiveTrackColor = Hairline))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Share print sheet (PDF)", Modifier.weight(1.3f)) {
                            try {
                                val file = writePassportSheetPdf(context, cropped, size,
                                    copies.toIntOrNull() ?: 6)
                                shareFile(context, file, "application/pdf", "Passport photos")
                            } catch (e: Exception) { toast("Failed: ${e.message}") }
                        }
                        PillButton("Share single JPG", Modifier.weight(1f), dark = false) {
                            try {
                                val file = exportFile(context, "passport-photo.jpg")
                                file.outputStream().use {
                                    cropped.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                                shareFile(context, file, "image/jpeg", "Passport photo")
                            } catch (e: Exception) { toast("Failed: ${e.message}") }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

// ---------- Barcode Generator (ZXing) ----------
val BARCODE_FORMATS: List<Pair<String, BarcodeFormat>> = listOf(
    "Code 128" to BarcodeFormat.CODE_128,
    "EAN-13" to BarcodeFormat.EAN_13,
    "UPC-A" to BarcodeFormat.UPC_A,
    "Code 39" to BarcodeFormat.CODE_39,
    "ITF" to BarcodeFormat.ITF,
    "QR Code" to BarcodeFormat.QR_CODE,
    "PDF417" to BarcodeFormat.PDF_417,
    "Data Matrix" to BarcodeFormat.DATA_MATRIX,
    "Aztec" to BarcodeFormat.AZTEC
)

fun barcodeBitmap(content: String, format: BarcodeFormat,
                  width: Int = 900, height: Int = 360): Bitmap? = try {
    val matrix = MultiFormatWriter().encode(content, format, width, height)
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    for (x in 0 until width) for (y in 0 until height) {
        bmp.setPixel(x, y, if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
    }
    bmp
} catch (_: Exception) { null }

@Composable
fun BarcodeScreen(back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    var content by remember { mutableStateOf("") }
    var formatName by remember { mutableStateOf("Code 128") }
    var showText by remember { mutableStateOf(true) }
    val format = BARCODE_FORMATS.first { it.first == formatName }.second
    val effective = remember(content, formatName) {
        val raw = content.trim()
        when {
            formatName == "EAN-13" && raw.length == 12 ->
                ean13CheckDigit(raw)?.let { raw + it } ?: raw
            formatName == "UPC-A" && raw.length == 11 ->
                upcaCheckDigit(raw)?.let { raw + it } ?: raw
            else -> raw
        }
    }
    val square = format in listOf(BarcodeFormat.QR_CODE,
        BarcodeFormat.DATA_MATRIX, BarcodeFormat.AZTEC)
    val bmp = remember(effective, formatName) {
        if (effective.isBlank()) null
        else barcodeBitmap(effective, format, 900, if (square) 900 else 360)
    }
    Screen("Barcode Generator", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("barcode"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text("Real barcodes via ZXing, generated on-device. EAN-13 / UPC-A: " +
                    "type the digits without the check digit and it is added for you.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                Field(content, { content = it }, "Barcode content")
                SectionLabel("Format")
                ChipRow(BARCODE_FORMATS.map { it.first }, formatName) { formatName = it }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(showText, { showText = it },
                        colors = CheckboxDefaults.colors(checkedColor = Ink))
                    Text("Show text under barcode in exported image",
                        color = Ink, fontSize = 14.sp)
                }
                if (content.isNotBlank() && bmp == null) {
                    Spacer(Modifier.height(10.dp))
                    Text("This content can't be encoded as $formatName — check the " +
                        "characters/length for this format.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
                if (bmp != null) {
                    Spacer(Modifier.height(16.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Image(bmp.asImageBitmap(), "Barcode",
                            Modifier.fillMaxWidth()
                                .aspectRatio(if (square) 1f else 2.5f))
                        if (showText) Text(effective, color = Ink, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 8.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    PillButton("Share barcode PNG", Modifier.fillMaxWidth()) {
                        try {
                            val out = if (showText) {
                                val labelled = Bitmap.createBitmap(bmp.width,
                                    bmp.height + 90, Bitmap.Config.ARGB_8888)
                                val c = android.graphics.Canvas(labelled)
                                c.drawColor(0xFFFFFFFF.toInt())
                                c.drawBitmap(bmp, 0f, 0f, null)
                                val p = Paint().apply { color = 0xFF111111.toInt()
                                    textSize = 44f; isFakeBoldText = true }
                                c.drawText(effective,
                                    (bmp.width - p.measureText(effective)) / 2,
                                    bmp.height + 62f, p)
                                labelled
                            } else bmp
                            val file = exportFile(context, "barcode.png")
                            file.outputStream().use {
                                out.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            shareFile(context, file, "image/png", "Barcode")
                        } catch (e: Exception) { toast("Failed: ${e.message}") }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

// ---------- Label Maker ----------
@Composable
fun LabelMakerScreen(back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf("") }
    var barcodeText by remember { mutableStateOf("") }
    var copies by remember { mutableStateOf("8") }
    Screen("Label Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("labels"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text("Simple labels on an A4 sheet (2 columns) — price tags, address " +
                    "labels, shelf labels. Optional Code 128 barcode on each label.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                Field(title, { title = it }, "Label title")
                Spacer(Modifier.height(10.dp))
                Field(lines, { lines = it }, "Lines (one per line)",
                    singleLine = false, minLines = 3)
                Spacer(Modifier.height(10.dp))
                Field(barcodeText, { barcodeText = it }, "Barcode content (optional)")
                SectionLabel("Labels per sheet")
                ChipRow(listOf("4", "8", "12", "16"), copies) { copies = it }
                Spacer(Modifier.height(16.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    Text(title.ifBlank { "Label title" },
                        fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Ink)
                    lines.lines().filter { it.isNotBlank() }.forEach {
                        Text(it, color = Muted, fontSize = 13.sp) }
                    if (barcodeText.isNotBlank()) {
                        val bmp = remember(barcodeText) {
                            barcodeBitmap(barcodeText.trim(), BarcodeFormat.CODE_128, 600, 160) }
                        if (bmp != null) Image(bmp.asImageBitmap(), "Label barcode",
                            Modifier.fillMaxWidth().aspectRatio(3.75f)
                                .padding(top = 8.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                PillButton("Share label sheet (PDF)", Modifier.fillMaxWidth()) {
                    try {
                        val file = writeLabelSheetPdf(context, title, lines,
                            barcodeText.trim(), copies.toIntOrNull() ?: 8)
                        shareFile(context, file, "application/pdf", "Labels")
                    } catch (e: Exception) { toast("Failed: ${e.message}") }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

fun writeLabelSheetPdf(context: Context, title: String, lines: String,
                       barcodeText: String, copies: Int): File {
    val file = exportFile(context, "labels.pdf")
    val pdf = PdfDocument()
    val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val c = page.canvas
    val ink = Paint().apply { color = 0xFF111111.toInt() }
    val grey = Paint().apply { color = 0xFF6B7280.toInt() }
    fun p(base: Paint, size: Float, bold: Boolean = false) =
        Paint(base).apply { textSize = size; isFakeBoldText = bold }
    val labelW = 247f; val labelH = 150f
    val bmp = if (barcodeText.isNotBlank())
        barcodeBitmap(barcodeText, BarcodeFormat.CODE_128, 600, 160) else null
    var x = 36f; var y = 36f; var col = 0
    repeat(copies.coerceIn(1, 16)) {
        c.drawRoundRect(RectF(x, y, x + labelW, y + labelH), 10f, 10f,
            Paint(grey).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f })
        var ty = y + 34f
        c.drawText(title.ifBlank { "Label" }.take(30), x + 16f, ty, p(ink, 16f, true)); ty += 22f
        lines.lines().filter { it.isNotBlank() }.take(4).forEach {
            c.drawText(it.take(38), x + 16f, ty, p(grey, 11.5f)); ty += 17f }
        if (bmp != null) c.drawBitmap(bmp, null,
            RectF(x + 16f, y + labelH - 52f, x + labelW - 16f, y + labelH - 14f), null)
        col++; x += labelW + 20f
        if (col >= 2) { col = 0; x = 36f; y += labelH + 16f }
    }
    pdf.finishPage(page)
    file.outputStream().use { pdf.writeTo(it) }; pdf.close()
    return file
}

// ---------- Expiry Reminder (persisted + WorkManager notification) ----------
class ExpiryWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val name = inputData.getString("name") ?: return Result.failure()
        val date = inputData.getString("date") ?: ""
        notifyExpiry(applicationContext, name, date)
        return Result.success()
    }
}

fun notifyExpiry(context: Context, name: String, date: String) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (android.os.Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(NotificationChannel(
            "expiry", "Expiry reminders", NotificationManager.IMPORTANCE_DEFAULT))
    }
    val pending = PendingIntent.getActivity(context, name.hashCode(),
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val days = daysUntil(date)
    val body = "$name — ${expiryStatusLabel(days)} ($date)"
    val notification = NotificationCompat.Builder(context, "expiry")
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("DigiRoom · Expiry reminder")
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(pending).setAutoCancel(true).build()
    try { manager.notify(("expiry-$name").hashCode(), notification) }
    catch (_: SecurityException) { }
}

/** Schedule (or reschedule) the reminder for 9 AM, remindDaysBefore expiry. */
fun scheduleExpiryReminder(context: Context, item: ExpiryItem) {
    val wm = WorkManager.getInstance(context)
    val expiry = try { LocalDate.parse(item.expiryDate.trim()) } catch (_: Exception) { null }
    if (expiry == null) { wm.cancelUniqueWork("expiry-${item.id}"); return }
    val remindAt = expiry.minusDays(item.remindDaysBefore.toLong())
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, remindAt.year); set(Calendar.MONTH, remindAt.monthValue - 1)
        set(Calendar.DAY_OF_MONTH, remindAt.dayOfMonth)
        set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val now = System.currentTimeMillis()
    val expiryEnd = expiry.plusDays(1).atStartOfDay()
        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    if (expiryEnd <= now) { wm.cancelUniqueWork("expiry-${item.id}"); return }
    val delay = (cal.timeInMillis - now).coerceAtLeast(60_000)
    val request = OneTimeWorkRequestBuilder<ExpiryWorker>()
        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
        .setInputData(workDataOf("name" to item.name, "date" to item.expiryDate))
        .build()
    wm.enqueueUniqueWork("expiry-${item.id}", ExistingWorkPolicy.REPLACE, request)
}

@Composable
fun ExpiryScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                 back: () -> Unit, toast: (String) -> Unit,
                 goWorkspace: (() -> Unit)? = null) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Document") }
    var date by remember { mutableStateOf("") }
    var remind by remember { mutableStateOf("7") }
    var note by remember { mutableStateOf("") }
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        d.expiryItems.forEach { scheduleExpiryReminder(context, it) }
    }
    val sorted = d.expiryItems.sortedBy { daysUntil(it.expiryDate) ?: Long.MAX_VALUE }
    Screen("Expiry Reminder", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("expiry"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text("Track passport, visa, licence, insurance, domain and document " +
                    "expiry dates. A notification is scheduled on this phone for 9 AM on " +
                    "the reminder day (Android may delay it slightly to save battery).",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                Field(name, { name = it }, "Name (e.g. Passport, UAE visa)")
                Spacer(Modifier.height(10.dp))
                ChipRow(listOf("Document", "Visa / ID", "Insurance", "Subscription", "Other"),
                    category) { category = it }
                Spacer(Modifier.height(10.dp))
                Field(date, { date = it }, "Expiry date (YYYY-MM-DD)")
                Spacer(Modifier.height(10.dp))
                Text("Remind me before (days)", fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp, color = Ink)
                Spacer(Modifier.height(8.dp))
                ChipRow(listOf("1", "3", "7", "14", "30", "60"), remind) { remind = it }
                Spacer(Modifier.height(10.dp))
                FixWithAiField(note, { note = it }, "Note (optional)",
                    d, toast, goWorkspace = goWorkspace,
                    singleLine = false, minLines = 2,
                    contextHint = "expiry reminder note")
                Spacer(Modifier.height(14.dp))
                PillButton("Add reminder", Modifier.fillMaxWidth()) {
                    when {
                        name.isBlank() -> toast("Enter a name")
                        daysUntil(date) == null -> toast("Date must be YYYY-MM-DD")
                        else -> {
                            val item = ExpiryItem(newId(), name.trim(), category,
                                date.trim(), remind.toIntOrNull() ?: 7, note.trim(),
                                System.currentTimeMillis())
                            update { it.copy(expiryItems = listOf(item) + it.expiryItems) }
                            scheduleExpiryReminder(context, item)
                            name = ""; date = ""; note = ""
                            toast("Reminder set for ${item.name}")
                        }
                    }
                }
                if (sorted.isNotEmpty()) SectionLabel("Your reminders")
            }
            items(sorted, key = { it.id }, contentType = { "expiryItem" }) { item ->
                val days = daysUntil(item.expiryDate)
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold,
                                color = Ink, fontSize = 15.sp)
                            Text("${item.category} · expires ${item.expiryDate} · " +
                                "remind ${item.remindDaysBefore}d before",
                                color = Muted, fontSize = 12.sp)
                            if (item.note.isNotBlank())
                                Text(item.note, color = Muted, fontSize = 12.sp)
                        }
                        Text(expiryStatusLabel(days),
                            fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            color = if (days != null && days < 0)
                                androidx.compose.ui.graphics.Color(0xFFB3261E) else Ink)
                        IconButton(onClick = {
                            WorkManager.getInstance(context)
                                .cancelUniqueWork("expiry-${item.id}")
                            update { it.copy(expiryItems =
                                it.expiryItems.filter { x -> x.id != item.id }) }
                            toast("Deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

// ---------- Nepal: Preeti converter ----------
@Composable
fun PreetiScreen(back: () -> Unit, toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    var direction by remember { mutableStateOf("Preeti → Unicode") }
    var input by remember { mutableStateOf("") }
    val output = remember(input, direction) {
        if (input.isBlank()) ""
        else if (direction.startsWith("Preeti")) preetiToUnicode(input)
        else unicodeToPreeti(input)
    }
    Screen("Preeti ↔ Unicode", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("preeti"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text("Convert legacy Preeti-font Nepali text to Unicode (and back for " +
                    "print shops). Handles ि-matra and reph reordering, conjuncts and " +
                    "Nepali digits. Rare alt-code glyphs are left unchanged — proofread " +
                    "official documents after converting.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                ChipRow(listOf("Preeti → Unicode", "Unicode → Preeti"), direction) {
                    direction = it }
                Spacer(Modifier.height(12.dp))
                Field(input, { input = it },
                    if (direction.startsWith("Preeti")) "Preeti text (e.g. g]kfn)"
                    else "Unicode Nepali text (e.g. नेपाल)",
                    singleLine = false, minLines = 5)
                Spacer(Modifier.height(8.dp))
                PillButton("Try sample: g]kfn / gd:t] / sfo{", Modifier.fillMaxWidth(),
                    dark = false) {
                    direction = "Preeti → Unicode"; input = "g]kfn gd:t] sfo{" }
                if (output.isNotBlank()) {
                    SectionLabel("Result")
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(output, color = Ink, fontSize = 17.sp, lineHeight = 26.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy result", Modifier.weight(1f)) {
                            clipboard.setText(AnnotatedString(output)); toast("Copied") }
                        PillButton("Use as input", Modifier.weight(1f), dark = false) {
                            input = output
                            direction = if (direction.startsWith("Preeti"))
                                "Unicode → Preeti" else "Preeti → Unicode" }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

// ---------- Nepal: Postal code lookup ----------
// Province -> District -> Area/City cascade over the full embedded
// directory in NepalPostal.kt (753 palikas, 77 districts, 7 provinces),
// plus search by place / district / code. New local-level code is the
// headline; the legacy district-HQ code is shown alongside because many
// courier/bank forms still ask for it.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NepalPostalDropdown(label: String, selectedValue: String,
                                options: List<Pair<String, String>>,
                                onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedValue }?.second
        ?: "Select"
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = selectedLabel, onValueChange = {}, readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Ink, unfocusedBorderColor =
                    androidx.compose.ui.graphics.Color.Transparent,
                focusedContainerColor = Soft, unfocusedContainerColor = Soft,
                focusedLabelColor = Ink, unfocusedLabelColor = Muted,
                focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Ink))
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, color = Ink,
                        fontWeight = if (value == selectedValue)
                            FontWeight.SemiBold else FontWeight.Normal) },
                    onClick = { open = false; onSelect(value) })
            }
        }
    }
}

@Composable
fun NepalPostalScreen(back: () -> Unit, toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    var query by rememberRestoredValue("nepal-postal-query", "")
    var province by rememberRestoredValue("nepal-postal-province", "Bagmati")
    var district by rememberRestoredValue("nepal-postal-district", "Kathmandu")
    var areaCode by rememberRestoredValue("nepal-postal-area", "30608")

    val districts = remember(province) { nepalDistricts(province) }
    val areas = remember(province, district) { nepalAreas(province, district) }
    val districtInfo = remember(province, district) { nepalDistrict(province, district) }
    val selected = areas.firstOrNull { it.newCode == areaCode } ?: areas.firstOrNull()
    val provinceInfo = NEPAL_PROVINCES.firstOrNull { it.name == province }
    val results = remember(query) {
        if (query.isBlank()) emptyList() else searchNepalPostal(query)
    }

    fun copy(code: String) {
        clipboard.setText(AnnotatedString(code)); toast("Copied $code")
    }
    fun pick(p: NepalPostal) {
        province = p.province; district = p.district; areaCode = p.newCode; query = ""
    }

    Screen("Nepal Postal Code", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("nepal-postal"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text("${NEPAL_POSTAL.size} places · ${NEPAL_DISTRICTS.size} districts · " +
                    "${NEPAL_PROVINCES.size} provinces. New local-level codes for all " +
                    "753 palikas (province + district + palika; add your 2-digit ward " +
                    "number for the 7-digit ward code), with the legacy district-HQ " +
                    "code shown too — many courier and bank forms still ask for that " +
                    "one. Confirm at gpo.gov.np for official use.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                Field(query, { query = it }, "Search place, district or code…")
                Spacer(Modifier.height(14.dp))
            }
            if (query.isNotBlank()) {
                item {
                    Text("${results.size} result${if (results.size == 1) "" else "s"}" +
                        if (results.size > 60) " — showing first 60, keep typing to narrow"
                        else "",
                        color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                }
                items(results.take(60), key = { it.newCode },
                    contentType = { "postal" }) { p ->
                    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        .clickable { pick(p) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.place, fontWeight = FontWeight.SemiBold,
                                    color = Ink, fontSize = 15.sp)
                                Text("${p.district} · ${p.province}" +
                                    if (p.legacyCode.isNotBlank())
                                        " · legacy ${p.legacyCode}" else "",
                                    color = Muted, fontSize = 12.sp)
                            }
                            Text(p.newCode, fontWeight = FontWeight.Bold,
                                color = Accent, fontSize = 17.sp)
                        }
                    }
                }
                if (results.isEmpty()) item {
                    Text("No place, district or code matches “$query”. Try the " +
                        "municipality name, a nearby town, or pick from the " +
                        "dropdowns by clearing the search.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            } else {
                item {
                    NepalPostalDropdown("Province", province,
                        NEPAL_PROVINCES.map { it.name to "${it.name} (${it.code})" }) { name ->
                        province = name
                        val first = nepalDistricts(name).firstOrNull()
                        if (first != null) {
                            district = first.name
                            areaCode = nepalAreas(name, first.name)
                                .firstOrNull()?.newCode ?: ""
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    NepalPostalDropdown("District", district,
                        districts.map {
                            it.name to "${it.name} · HQ ${it.hq} · legacy ${it.legacyCode}"
                        }) { name ->
                        district = name
                        areaCode = nepalAreas(province, name)
                            .firstOrNull()?.newCode ?: ""
                    }
                    Spacer(Modifier.height(10.dp))
                    NepalPostalDropdown("Area / City", selected?.newCode ?: "",
                        areas.map { it.newCode to "${it.place} · ${it.newCode}" }) { code ->
                        areaCode = code
                    }
                    Spacer(Modifier.height(16.dp))
                }
                if (selected != null) item {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(selected.place, fontWeight = FontWeight.SemiBold,
                            color = Ink, fontSize = 17.sp, lineHeight = 22.sp)
                        Text("${selected.district} district · ${selected.province} province" +
                            (provinceInfo?.let { " (${it.code})" } ?: ""),
                            color = Muted, fontSize = 13.sp)
                        Spacer(Modifier.height(14.dp))
                        Text("New local-level code", color = Muted, fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text(selected.newCode, color = Ink, fontSize = 36.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
                        Text("Ward code = ${selected.newCode} + ward no. " +
                            "(e.g. ward 1 = ${selected.newCode}01)",
                            color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                        Spacer(Modifier.height(12.dp))
                        if (selected.legacyCode.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Legacy code (this place)", color = Muted,
                                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Still used on many courier / bank forms",
                                        color = Muted, fontSize = 12.sp)
                                }
                                Text(selected.legacyCode, color = Ink, fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        if (districtInfo != null &&
                            districtInfo.legacyCode != selected.legacyCode) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Legacy district HQ code", color = Muted,
                                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${districtInfo.hq} post office",
                                        color = Muted, fontSize = 12.sp)
                                }
                                Text(districtInfo.legacyCode, color = Ink,
                                    fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("Copy ${selected.newCode}",
                                Modifier.weight(1f)) { copy(selected.newCode) }
                            val legacy = selected.legacyCode.ifBlank {
                                districtInfo?.legacyCode ?: "" }
                            if (legacy.isNotBlank())
                                PillButton("Copy legacy $legacy",
                                    Modifier.weight(1f), dark = false) { copy(legacy) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("${areas.size} areas in $district district · " +
                        "${districts.size} districts in $province province. " +
                        "Legacy codes for the split districts (Nawalparasi, Rukum) " +
                        "vary between listings — confirm with Nepal Post if a form " +
                        "rejects one.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

// ---------- Template Library ----------
@Composable
fun TemplateLibraryScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                          back: () -> Unit, toast: (String) -> Unit,
                          initialCountry: String,
                          goWorkspace: (() -> Unit)? = null) {
    val context = LocalContext.current
    var country by remember { mutableStateOf(initialCountry) }
    var category by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DocTemplate?>(null) }
    var preview by remember { mutableStateOf<DocTemplate?>(null) }
    val fills = remember { mutableStateMapOf<String, String>() }
    var edited by remember { mutableStateOf("") }

    val tpl = selected
    if (tpl != null) {
        val placeholders = templatePlaceholders(tpl.body)
        val preview = fillTemplate(tpl.body, fills)
        Screen(tpl.title, onBack = { selected = null }) {
            LazyColumn(state = rememberRestoredLazyListState("tpl-${tpl.id}"),
                modifier = Modifier.fillMaxSize()) {
                item {
                    Text("${tpl.country} · ${tpl.category} sample — fill the fields, " +
                        "edit if needed, then export. Sample only, not legal advice.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(12.dp))
                }
                items(placeholders, key = { it }, contentType = { "placeholderField" }) { ph ->
                    if (templatePlaceholderWantsAiFix(ph)) {
                        FixWithAiField(fills[ph] ?: "", { fills[ph] = it }, ph,
                            d, toast, goWorkspace = goWorkspace,
                            singleLine = false, minLines = 3,
                            contextHint = "${tpl.title} template — $ph")
                    } else {
                        Field(fills[ph] ?: "", { fills[ph] = it }, ph)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                item {
                    SectionLabel("Preview")
                    StyledLetterPreview(tpl.title,
                        "${tpl.country} · ${tpl.category}",
                        edited.ifBlank { preview },
                        company = d.businessProfile.name.ifBlank { d.activeBrand.name })
                    Spacer(Modifier.height(12.dp))
                    PillButton("Edit text manually", Modifier.fillMaxWidth(),
                        dark = false) { edited = preview }
                    if (edited.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        FixWithAiField(edited, { edited = it }, "Document text",
                            d, toast, goWorkspace = goWorkspace,
                            singleLine = false, minLines = 8,
                            contextHint = "${tpl.title} document body")
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Share PDF", Modifier.weight(1f)) {
                            try {
                                val file = writePdf(context, "template.pdf",
                                    tpl.title, edited.ifBlank { preview })
                                shareFile(context, file, "application/pdf", tpl.title)
                            } catch (e: Exception) { toast("PDF failed: ${e.message}") }
                        }
                        PillButton("Share text", Modifier.weight(1f), dark = false) {
                            shareText(context, edited.ifBlank { preview }, tpl.title) }
                        PillButton("Save", Modifier.weight(0.8f), dark = false) {
                            saveBusinessDoc(update, BusinessDoc(
                                newId(), "template", tpl.title,
                                body = edited.ifBlank { preview },
                                dateText = LocalDate.now().toString(),
                                createdAt = System.currentTimeMillis()))
                            toast("Saved to documents")
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
        return
    }

    val results = TEMPLATE_LIBRARY.filter {
        (country == "All" || it.country == country) &&
            (category == "All" || it.category == category) &&
            (query.isBlank() || it.title.contains(query, true) ||
                it.country.contains(query, true) || it.category.contains(query, true))
    }
    Screen(if (initialCountry == "Nepal") "Nepali Templates" else "Template Library",
        onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("templates-$initialCountry"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text("Tap a template for a fullscreen preview (demo data on/off, " +
                    "AI fill), then fill, edit and export as PDF. Samples only; " +
                    "adapt to your situation.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Field(query, { query = it }, "Search templates…")
                SectionLabel("Country")
                ChipRow(listOf("All") + TEMPLATE_COUNTRIES, country) { country = it }
                SectionLabel("Category")
                ChipRow(listOf("All") + TEMPLATE_CATEGORIES, category) { category = it }
                Spacer(Modifier.height(14.dp))
                Text("${results.size} templates", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
            }
            items(results, key = { it.id }, contentType = { "docTemplate" }) { t ->
                MenuRow(Icons.Filled.Description, t.title, "${t.country} · ${t.category}") {
                    preview = t }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }

    // Fullscreen template-library preview (demo toggle + AI fill whole doc).
    preview?.let { t ->
        TemplatePreviewDialog(
            title = t.title,
            subtitle = "${t.country} · ${t.category} · Sample only, not legal advice",
            d = d, toast = toast,
            onClose = { preview = null },
            onUse = { selected = t; fills.clear(); edited = "" },
            onUseDemo = {
                selected = t; fills.clear(); fills.putAll(demoTemplateFills(t))
                edited = ""
                toast("Demo data loaded — replace every detail with your own")
            },
            aiLabel = "✦ AI fill whole template",
            aiInputLabel = "Your details: names, dates, amounts, reason…",
            aiInputRequired = true,
            aiPrompt = { details -> templateAiFillPrompt(t, details) },
            onAiResult = { text ->
                selected = t; fills.clear(); edited = text.trim()
                toast("AI-filled document ready — review and edit before exporting")
                true
            },
            goWorkspace = goWorkspace
        ) { demo ->
            StyledLetterPreview(t.title, "${t.country} · ${t.category}",
                if (demo) fillDemoBraces(t.body) else t.body,
                company = d.businessProfile.name.ifBlank { d.activeBrand.name })
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo names/dates/amounts filled in — " +
                    "\"Use with demo data\" loads them into the fill form."
                else "Blank template — {{placeholders}} become fill-in fields.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
