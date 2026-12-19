package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================
// StyledDocPreview (v0.9.3) — ONE shared, beautifully designed document
// page preview for every document generator: DocSuite (receipt,
// estimate, credit note, PO, sales order, proforma, work order,
// account statement, packing slip, timesheet, attendance, site visit,
// certificate / business card / letterhead), InvoicePro invoices +
// quotations, and Template Library letters.
//
// It mirrors the styled invoice PDF family (writeInvoicePdf): top
// accent bar, logo placeholder + company header band, big document
// title + number, From / party blocks, shaded meta table, items table
// with a header row, totals box, PAID / status stamp, note, signature
// line and footer. Pure Compose layout — no bitmap rendering, nothing
// heavy on the main thread, so previews stay smooth while typing.
// The page is always paper-white with ink text (like the PDF), even
// when the app itself is in dark theme.
// =====================================================================

private val DocInk = Color(0xFF111111)
private val DocGrey = Color(0xFF6B7280)
private val DocHair = Color(0xFFE5E7EB)
private val DocSoft = Color(0xFFF7F7F8)
private val DocLime = Color(0xFFE2FF41)
private val DocGreen = Color(0xFF15803D)
private val DocRed = Color(0xFFB91C1C)
private val DocAmber = Color(0xFFB45309)

/** Lime logo tile with the company's initials (placeholder until a real logo). */
@Composable
private fun DocLogoPlaceholder(company: String, onDark: Boolean = false) {
    val initials = company.trim().split(Regex("\\s+"))
        .filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifBlank { "D" }
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
        .background(if (onDark) DocLime else DocInk), Alignment.Center) {
        Text(initials, color = if (onDark) DocInk else DocLime,
            fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
    }
}

/** Rotated rubber-stamp label, e.g. PAID / OVERDUE / CREDITED. */
@Composable
private fun DocStamp(text: String, color: Color) {
    Box(Modifier.rotate(-8f).clip(RoundedCornerShape(6.dp))
        .border(2.dp, color, RoundedCornerShape(6.dp))
        .padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(text.uppercase(), color = color, fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp, letterSpacing = 1.5.sp)
    }
}

private fun stampColor(stamp: String): Color = when {
    stamp.contains("PAID", true) && !stamp.contains("PARTIAL", true) -> DocGreen
    stamp.contains("OVERDUE", true) -> DocRed
    stamp.contains("PARTIAL", true) || stamp.contains("DUE", true) -> DocAmber
    else -> DocInk
}

/** Shaded two-column meta table (number / date / extra fields). */
@Composable
private fun DocMetaTable(rows: List<Pair<String, String>>) {
    if (rows.isEmpty()) return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(DocSoft).border(1.dp, DocHair, RoundedCornerShape(12.dp))
        .padding(horizontal = 14.dp, vertical = 6.dp)) {
        rows.forEachIndexed { i, (label, value) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(DocHair))
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp),
                verticalAlignment = Alignment.Top) {
                Text(label.uppercase(), color = DocGrey, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp,
                    modifier = Modifier.weight(1f).padding(end = 12.dp, top = 2.dp))
                Text(value.ifBlank { "—" }, color = DocInk, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold, lineHeight = 18.sp,
                    textAlign = TextAlign.End, modifier = Modifier.weight(1.2f))
            }
        }
    }
}

/** Items table with header row; blank documents show skeleton rows. */
@Composable
private fun DocItemsTable(
    descHeader: String, qtyHeader: String, rateHeader: String,
    items: List<InvoiceItem>, currency: String,
    showAmounts: Boolean = true
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .border(1.dp, DocHair, RoundedCornerShape(12.dp))) {
        Row(Modifier.fillMaxWidth().background(DocInk)
            .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(descHeader.uppercase(), color = Color.White, fontSize = 10.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp,
                modifier = Modifier.weight(1f))
            Text(qtyHeader.uppercase(), color = DocLime, fontSize = 10.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                modifier = Modifier.width(40.dp))
            if (showAmounts) {
                Text(rateHeader.uppercase(), color = Color.White, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                    modifier = Modifier.width(78.dp))
                Text("AMOUNT", color = Color.White, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                    modifier = Modifier.width(84.dp))
            }
        }
        if (items.isEmpty()) {
            repeat(3) { row ->
                Row(Modifier.fillMaxWidth()
                    .background(if (row % 2 == 0) Color.White else DocSoft)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).padding(end = if (row == 1) 64.dp else 28.dp)
                        .height(6.dp).clip(RoundedCornerShape(3.dp)).background(DocHair))
                    Text("—", color = DocGrey, fontSize = 12.sp,
                        textAlign = TextAlign.End, modifier = Modifier.width(40.dp))
                    if (showAmounts) {
                        Text("—", color = DocGrey, fontSize = 12.sp,
                            textAlign = TextAlign.End, modifier = Modifier.width(78.dp))
                        Text("—", color = DocGrey, fontSize = 12.sp,
                            textAlign = TextAlign.End, modifier = Modifier.width(84.dp))
                    }
                }
                if (row < 2) Box(Modifier.fillMaxWidth().height(1.dp).background(DocHair))
            }
        } else items.forEachIndexed { i, item ->
            Row(Modifier.fillMaxWidth()
                .background(if (i % 2 == 0) Color.White else DocSoft)
                .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top) {
                Text(item.description, color = DocInk, fontSize = 13.sp,
                    lineHeight = 18.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
                Text(trimNum(item.qty), color = DocGrey, fontSize = 13.sp,
                    textAlign = TextAlign.End, modifier = Modifier.width(40.dp))
                if (showAmounts) {
                    Text(money(item.rate, currency), color = DocGrey, fontSize = 12.sp,
                        textAlign = TextAlign.End, modifier = Modifier.width(78.dp))
                    Text(money(item.qty * item.rate, currency), color = DocInk,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End, modifier = Modifier.width(84.dp))
                }
            }
            if (i < items.lastIndex)
                Box(Modifier.fillMaxWidth().height(1.dp).background(DocHair))
        }
    }
}

/** Totals box: subtotal/tax/etc rows + dark TOTAL band + paid/balance. */
@Composable
private fun DocTotalsBox(
    rows: List<Pair<String, String>>,
    totalLabel: String, totalValue: String,
    dark: Boolean = true,
    extraRows: List<Pair<String, String>> = emptyList()
) {
    Column(Modifier.fillMaxWidth(0.78f)) {
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp)) {
                Text(label, color = DocGrey, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(value, color = DocInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (rows.isNotEmpty()) Spacer(Modifier.height(6.dp))
        if (dark) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(DocInk).padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(totalLabel.uppercase(), color = DocLime, fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp,
                    modifier = Modifier.weight(1f))
                Text(totalValue, color = Color.White, fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold)
            }
        } else {
            Box(Modifier.fillMaxWidth().height(1.5.dp).background(DocInk))
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(totalLabel.uppercase(), color = DocInk, fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Text(totalValue, color = DocInk, fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold)
            }
        }
        extraRows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp)) {
                Text(label, color = DocGrey, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(value, color = DocInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Signature block: line + label, bottom-right of the page. */
@Composable
private fun DocSignature(label: String) {
    Column(Modifier.width(170.dp)) {
        Spacer(Modifier.height(26.dp))
        Box(Modifier.fillMaxWidth().height(1.2.dp).background(DocInk))
        Spacer(Modifier.height(5.dp))
        Text(label, color = DocGrey, fontSize = 11.sp)
    }
}

/**
 * The designed document page. All DocSuite / InvoicePro previews build
 * on this so every generator looks like a real printed document.
 */
@Composable
fun StyledDocPreview(
    title: String,
    number: String = "",
    company: String = "",
    companyLines: List<String> = emptyList(),
    partyLabel: String = "",
    party: String = "",
    partyLines: List<String> = emptyList(),
    meta: List<Pair<String, String>> = emptyList(),
    itemHeaders: Triple<String, String, String>? = null,
    items: List<InvoiceItem> = emptyList(),
    currency: String = "NPR",
    showItemAmounts: Boolean = true,
    totalRows: List<Pair<String, String>> = emptyList(),
    totalLabel: String? = null,
    totalValue: String = "",
    totalExtraRows: List<Pair<String, String>> = emptyList(),
    stamp: String? = null,
    note: String = "",
    footer: String = "Thank you for your business.",
    signatureLabel: String? = "Authorised signature",
    headerDark: Boolean = false,
    accentBar: Boolean = true,
    totalBoxDark: Boolean = true,
    centeredTitle: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()
        .shadow(6.dp, RoundedCornerShape(18.dp))
        .clip(RoundedCornerShape(18.dp)).background(Color.White)
        .border(1.dp, DocHair, RoundedCornerShape(18.dp))) {
        if (accentBar) {
            Box(Modifier.fillMaxWidth().height(7.dp).background(DocInk))
            Box(Modifier.fillMaxWidth().height(3.dp).background(DocLime))
        }
        // ---- Header band: logo + company | title + number ----
        val headBg = if (headerDark) DocInk else Color.White
        val headInk = if (headerDark) Color.White else DocInk
        val headGrey = if (headerDark) Color(0xFFD1D5DB) else DocGrey
        Column(Modifier.fillMaxWidth().background(headBg).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DocLogoPlaceholder(company, onDark = headerDark)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(company.ifBlank { "Your Business" }, color = headInk,
                        fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
                        lineHeight = 20.sp)
                    companyLines.filter { it.isNotBlank() }.forEach {
                        Text(it, color = headGrey, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
                if (stamp != null) DocStamp(stamp, stampColor(stamp))
            }
            Spacer(Modifier.height(16.dp))
            Column(
                horizontalAlignment = if (centeredTitle)
                    Alignment.CenterHorizontally else Alignment.Start,
                modifier = Modifier.fillMaxWidth()) {
                Text(title.uppercase(), color = headInk,
                    fontWeight = FontWeight.ExtraBold, fontSize = 25.sp,
                    letterSpacing = 0.5.sp, lineHeight = 30.sp,
                    textAlign = if (centeredTitle) TextAlign.Center else TextAlign.Start)
                if (number.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.clip(RoundedCornerShape(50))
                        .background(if (headerDark) Color(0xFF262626) else DocSoft)
                        .border(1.dp, if (headerDark) Color(0xFF404040) else DocHair,
                            RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 3.dp)) {
                        Text(number, color = headInk, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (!headerDark)
            Box(Modifier.fillMaxWidth().height(1.dp).background(DocHair))

        Column(Modifier.padding(20.dp)) {
            // ---- Party block ----
            if (partyLabel.isNotBlank() || party.isNotBlank()) {
                Text(partyLabel.ifBlank { "Prepared for" }.uppercase(),
                    color = DocGrey, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp)
                Spacer(Modifier.height(3.dp))
                Text(party.ifBlank { "—" }, color = DocInk, fontSize = 16.sp,
                    fontWeight = FontWeight.Bold, lineHeight = 21.sp)
                partyLines.filter { it.isNotBlank() }.forEach {
                    Text(it, color = DocGrey, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.height(14.dp))
            }
            // ---- Meta table ----
            DocMetaTable(meta)
            if (meta.isNotEmpty()) Spacer(Modifier.height(16.dp))
            // ---- Items table ----
            if (itemHeaders != null) {
                DocItemsTable(itemHeaders.first, itemHeaders.second, itemHeaders.third,
                    items, currency, showItemAmounts)
                Spacer(Modifier.height(16.dp))
            }
            // ---- Totals + stamp/signature row ----
            if (totalLabel != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        if (stamp != null) DocStamp(stamp, stampColor(stamp))
                    }
                    DocTotalsBox(totalRows, totalLabel, totalValue,
                        totalBoxDark, totalExtraRows)
                }
                Spacer(Modifier.height(8.dp))
            }
            // ---- Note ----
            if (note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(DocSoft).padding(14.dp)) {
                    Text("NOTE", color = DocGrey, fontSize = 10.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(note, color = DocInk, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
            // ---- Signature ----
            if (signatureLabel != null) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    DocSignature(signatureLabel)
                }
            }
            // ---- Footer ----
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(DocHair))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(DocLime)
                    .border(0.5.dp, DocHair, CircleShape))
                Spacer(Modifier.width(7.dp))
                Text(footer, color = DocGrey, fontSize = 11.sp,
                    modifier = Modifier.weight(1f))
                if (company.isNotBlank())
                    Text(company, color = DocGrey, fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------- DocSuite business documents ----------

/** Status stamp for a business document, or null when none applies. */
fun businessDocStamp(doc: BusinessDoc, total: Double): String? = when (doc.type) {
    "receipt" -> "Paid"
    "credit-note" -> "Credited"
    "estimate" -> "Estimate"
    "proforma" -> "Proforma"
    "purchase-order" -> "PO"
    "sales-order" -> "Confirmed"
    "work-order" -> "Assigned"
    "packing-slip" -> "Shipped"
    "attendance" -> attendancePercent(
        doc.fields["workingDays"]?.toDoubleOrNull() ?: 0.0,
        doc.fields["present"]?.toDoubleOrNull() ?: 0.0)
        ?.let { "${trimNum(it)}% present" }
    else -> when {
        total > 0 && doc.paidAmount >= total -> "Paid"
        doc.paidAmount > 0 -> "Partially Paid"
        else -> null
    }
}

/**
 * Styled preview for any DocSuite document (demo, blank, live form or
 * saved). Certificate / business card / letterhead get their own
 * designed layouts; everything else uses the shared document page.
 */
@Composable
fun StyledBusinessDocPreview(
    doc: BusinessDoc, def: DocTypeDef?, brandName: String,
    profile: BusinessProfile, modifier: Modifier = Modifier
) {
    when (doc.type) {
        "certificate" -> { StyledCertificatePreview(doc, brandName, profile, modifier); return }
        "business-card" -> { StyledBusinessCardPreview(doc, modifier); return }
        "letterhead" -> { StyledLetterheadPreview(doc, brandName, profile, modifier); return }
    }
    val company = profile.name.ifBlank { brandName }
    val totals = invoiceTotals(doc.items, doc.taxPercent, doc.discount, doc.shipping)
    val hasItems = def?.showItems ?: doc.items.isNotEmpty()
    val showTotals = (def?.showTotals ?: true) && hasItems
    val blank = doc.items.isEmpty()

    // Extra fields go in the meta table (long prose fields become notes).
    val meta = mutableListOf<Pair<String, String>>()
    if (doc.number.isNotBlank()) meta += "Number" to doc.number
    meta += "Date" to doc.dateText
    val prose = mutableListOf<String>()
    def?.extraFields?.forEach { f ->
        val v = doc.fields[f.key]?.trim().orEmpty()
        if (f.multiline && v.length > 60) prose += "${f.label}: $v"
        else meta += f.label.removeSuffix(" (optional)") to v
    }
    if (doc.type == "account-statement" && !blank) {
        val bal = statementBalance(
            doc.fields["opening"]?.toDoubleOrNull() ?: 0.0, totals.total,
            doc.fields["payments"]?.toDoubleOrNull() ?: 0.0)
        meta += "Closing balance" to money(bal, doc.currency)
    }

    val totalRows = mutableListOf<Pair<String, String>>()
    var totalLabel: String? = null
    var totalValue = "—"
    val extraRows = mutableListOf<Pair<String, String>>()
    when {
        doc.type == "attendance" -> {
            val pct = attendancePercent(
                doc.fields["workingDays"]?.toDoubleOrNull() ?: 0.0,
                doc.fields["present"]?.toDoubleOrNull() ?: 0.0)
            totalLabel = "Attendance"
            totalValue = pct?.let { "${trimNum(it)}%" } ?: "—"
        }
        doc.type == "packing-slip" -> {
            totalLabel = "Total pieces"
            totalValue = if (blank) "—" else trimNum(doc.items.sumOf { it.qty })
        }
        showTotals -> {
            totalLabel = if (doc.type == "receipt") "Amount received" else "Total"
            if (!blank) {
                totalRows += "Subtotal" to money(totals.subtotal, doc.currency)
                if (doc.discount > 0)
                    totalRows += "Discount" to "-${money(doc.discount, doc.currency)}"
                if (doc.taxPercent > 0) totalRows +=
                    "Tax (${trimNum(doc.taxPercent)}%)" to money(totals.tax, doc.currency)
                if (totals.shipping > 0)
                    totalRows += "Shipping" to money(totals.shipping, doc.currency)
                totalValue = money(totals.total, doc.currency)
                if (doc.paidAmount > 0 && doc.type != "receipt") {
                    extraRows += "Paid" to money(doc.paidAmount, doc.currency)
                    extraRows += "Balance due" to
                        money(round2(totals.total - doc.paidAmount), doc.currency)
                }
                if (doc.type == "timesheet")
                    extraRows += "Total hours" to trimNum(doc.items.sumOf { it.qty })
            }
        }
    }

    StyledDocPreview(
        title = doc.title.ifBlank { def?.title ?: "Document" },
        number = doc.number,
        company = company,
        companyLines = listOf(profile.address, profile.contact,
            if (profile.taxId.isNotBlank()) "Tax ID: ${profile.taxId}" else ""),
        partyLabel = def?.partyLabel ?: "Prepared for",
        party = doc.party,
        meta = meta,
        itemHeaders = if (hasItems) Triple(
            def?.itemLabel ?: "Description",
            def?.qtyLabel ?: "Qty",
            def?.rateLabel ?: "Rate") else null,
        items = doc.items,
        currency = doc.currency,
        showItemAmounts = doc.type != "packing-slip",
        totalRows = totalRows,
        totalLabel = totalLabel,
        totalValue = totalValue,
        totalExtraRows = extraRows,
        stamp = businessDocStamp(doc, totals.total),
        note = (prose + listOf(doc.body)).filter { it.isNotBlank() }
            .joinToString("\n\n"),
        footer = when (doc.type) {
            "receipt" -> "Received with thanks."
            "estimate", "proforma" -> "This is not a tax invoice."
            "packing-slip" -> "Please check the contents on delivery."
            else -> "Thank you for your business."
        },
        signatureLabel = when (doc.type) {
            "receipt" -> "Received by"
            "purchase-order" -> "Authorised by"
            "work-order" -> "Assigned by"
            "timesheet", "attendance" -> "Approved by"
            else -> "Authorised signature"
        },
        modifier = modifier
    )
}

/** Framed certificate page (matches writeCertificatePdf). */
@Composable
fun StyledCertificatePreview(doc: BusinessDoc, brandName: String,
                             profile: BusinessProfile, modifier: Modifier = Modifier) {
    val issuer = doc.fields["issuer"]?.ifBlank { null }
        ?: profile.name.ifBlank { brandName }
    Column(modifier.fillMaxWidth()
        .shadow(6.dp, RoundedCornerShape(18.dp))
        .clip(RoundedCornerShape(18.dp)).background(Color.White)
        .border(2.dp, DocInk, RoundedCornerShape(18.dp)).padding(10.dp)) {
        Column(Modifier.fillMaxWidth().border(1.dp, DocHair, RoundedCornerShape(12.dp))
            .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(DocLime)
                .border(1.dp, DocHair, CircleShape), Alignment.Center) {
                Text("★", color = DocInk, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Text("CERTIFICATE", color = DocInk, fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp,
                textAlign = TextAlign.Center)
            Text("of Achievement", color = DocGrey, fontSize = 14.sp,
                fontStyle = FontStyle.Italic)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(64.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                .background(DocLime))
            Spacer(Modifier.height(16.dp))
            Text("This is to certify that", color = DocGrey, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Text(doc.party.ifBlank { "—" }, color = DocInk, fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                lineHeight = 30.sp)
            val achievement = doc.fields["achievement"].orEmpty()
            if (achievement.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(achievement, color = DocInk, fontSize = 14.sp, lineHeight = 21.sp,
                    textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(issuer, color = DocInk, fontSize = 13.sp,
                        fontWeight = FontWeight.Bold)
                    Text(doc.dateText, color = DocGrey, fontSize = 12.sp)
                    if (doc.number.isNotBlank())
                        Text(doc.number, color = DocGrey, fontSize = 11.sp)
                }
                DocSignature(doc.fields["signatory"]?.ifBlank { null }
                    ?: "Signatory")
            }
        }
    }
}

/** Business-card front mock (matches writeBusinessCardPdf). */
@Composable
fun StyledBusinessCardPreview(doc: BusinessDoc, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()
        .shadow(6.dp, RoundedCornerShape(18.dp))
        .clip(RoundedCornerShape(18.dp)).background(Color.White)
        .border(1.dp, DocHair, RoundedCornerShape(18.dp))) {
        Box(Modifier.fillMaxWidth().height(8.dp).background(DocInk))
        Box(Modifier.fillMaxWidth().height(3.dp).background(DocLime))
        Column(Modifier.padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DocLogoPlaceholder(doc.fields["company"]?.ifBlank { null }
                    ?: doc.party)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(doc.party.ifBlank { "Your Name" }, color = DocInk,
                        fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    listOf(doc.fields["role"], doc.fields["company"])
                        .filter { !it.isNullOrBlank() }.forEach {
                            Text(it!!, color = DocGrey, fontSize = 13.sp)
                        }
                }
            }
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(DocHair))
            Spacer(Modifier.height(12.dp))
            listOf(doc.fields["phone"], doc.fields["email"],
                doc.fields["website"], doc.fields["address"])
                .filter { !it.isNullOrBlank() }.forEach {
                    Text(it!!, color = DocInk, fontSize = 13.sp, lineHeight = 20.sp)
                }
            if (listOf("phone", "email", "website", "address")
                    .all { doc.fields[it].isNullOrBlank() })
                Text("phone · email · website", color = DocGrey, fontSize = 13.sp)
        }
    }
}

/** Letterhead page (matches writeLetterheadPdf). */
@Composable
fun StyledLetterheadPreview(doc: BusinessDoc, brandName: String,
                            profile: BusinessProfile, modifier: Modifier = Modifier) {
    val company = doc.party.ifBlank { profile.name.ifBlank { brandName } }
    StyledLetterPreview(
        title = company,
        subtitle = listOfNotNull(
            doc.fields["tagline"]?.takeIf { it.isNotBlank() },
            doc.fields["contact"]?.takeIf { it.isNotBlank() })
            .joinToString("\n"),
        body = doc.fields["letter"].orEmpty()
            .ifBlank { "Dear Sir/Madam,\n\n\n\nKind regards,\n$company" },
        company = company,
        footer = company,
        modifier = modifier
    )
}

// ---------- InvoicePro invoices + quotations ----------

/**
 * Styled invoice/quotation page following the template's real PDF
 * flags (header band, accent bar, table header, totals box, centred
 * title) — the preview now matches writeInvoicePdf.
 */
@Composable
fun StyledInvoicePreview(
    tpl: InvoiceTemplate, inv: Invoice, demo: Boolean = false,
    brandName: String = "", profile: BusinessProfile = BusinessProfile(),
    modifier: Modifier = Modifier
) {
    val totals = invoiceTotals(inv.items, inv.taxPercent, inv.discount, inv.shipping)
    val blank = inv.items.isEmpty()
    val company = profile.name.ifBlank { brandName }
        .ifBlank { if (demo) "Bright Agency" else "Your Business" }
    val status = effectiveInvoiceStatus(inv)
    val meta = mutableListOf<Pair<String, String>>()
    meta += "Number" to inv.number
    meta += "Date" to fmtDate(inv.createdAt)
    if (inv.dueAt > 0) meta += "Due date" to fmtDate(inv.dueAt)
    meta += "Status" to status

    val totalRows = mutableListOf<Pair<String, String>>()
    val extraRows = mutableListOf<Pair<String, String>>()
    if (!blank) {
        totalRows += "Subtotal" to money(totals.subtotal, inv.currency)
        if (inv.discount > 0)
            totalRows += "Discount" to "-${money(inv.discount, inv.currency)}"
        if (inv.taxPercent > 0) totalRows +=
            "Tax (${trimNum(inv.taxPercent)}%)" to money(totals.tax, inv.currency)
        if (totals.shipping > 0)
            totalRows += "Shipping" to money(totals.shipping, inv.currency)
        if (inv.paidAmount > 0) {
            extraRows += "Paid" to money(inv.paidAmount, inv.currency)
            extraRows += "Balance due" to money(balanceDue(inv), inv.currency)
        }
    }

    StyledDocPreview(
        title = inv.type,
        number = inv.number,
        company = company,
        companyLines = listOf(profile.address, profile.contact,
            if (profile.taxId.isNotBlank()) "Tax ID: ${profile.taxId}" else ""),
        partyLabel = if (inv.type == "Quotation") "Prepared for" else "Billed to",
        party = inv.client,
        partyLines = listOf(inv.clientAddress, inv.clientContact,
            if (inv.clientTaxId.isNotBlank()) "Tax ID: ${inv.clientTaxId}" else ""),
        meta = meta,
        itemHeaders = Triple("Description", "Qty", "Rate"),
        items = inv.items,
        currency = inv.currency,
        totalRows = totalRows,
        totalLabel = "Total",
        totalValue = if (blank) "—" else money(totals.total, inv.currency),
        totalExtraRows = extraRows,
        stamp = when (status) {
            "Paid" -> "Paid"
            "Partially Paid" -> "Partially Paid"
            "Overdue" -> "Overdue"
            else -> if (inv.type == "Quotation") "Quotation" else null
        },
        note = listOf(
            if (profile.paymentDetails.isNotBlank())
                "Payment details: ${profile.paymentDetails}" else "",
            inv.note).filter { it.isNotBlank() }.joinToString("\n\n"),
        headerDark = tpl.headerDark,
        accentBar = tpl.accentBar,
        totalBoxDark = tpl.totalBoxDark,
        centeredTitle = tpl.centeredTitle,
        modifier = modifier
    )
}

// ---------- Template Library letters ----------

/**
 * Styled letter/agreement page for Template Library previews: header
 * band with logo placeholder + document title, subject line boxed,
 * numbered clauses, signature lines and a footer — never plain text.
 */
@Composable
fun StyledLetterPreview(
    title: String,
    subtitle: String = "",
    body: String,
    company: String = "",
    footer: String = "",
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()
        .shadow(6.dp, RoundedCornerShape(18.dp))
        .clip(RoundedCornerShape(18.dp)).background(Color.White)
        .border(1.dp, DocHair, RoundedCornerShape(18.dp))) {
        Box(Modifier.fillMaxWidth().height(7.dp).background(DocInk))
        Box(Modifier.fillMaxWidth().height(3.dp).background(DocLime))
        // Header band
        Row(Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically) {
            DocLogoPlaceholder(company.ifBlank { title })
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = DocInk, fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold, lineHeight = 22.sp)
                if (subtitle.isNotBlank())
                    Text(subtitle, color = DocGrey, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(DocHair))
        // Body: paragraph-aware styling
        Column(Modifier.padding(20.dp)) {
            val paragraphs = body.trim().split(Regex("\\n\\s*\\n"))
                .map { it.trim() }.filter { it.isNotEmpty() }
            if (paragraphs.isEmpty()) {
                repeat(4) { row ->
                    Box(Modifier.fillMaxWidth(if (row == 3) 0.55f else 1f)
                        .height(6.dp).clip(RoundedCornerShape(3.dp)).background(DocHair))
                    Spacer(Modifier.height(12.dp))
                }
            }
            paragraphs.forEachIndexed { i, para ->
                if (i > 0) Spacer(Modifier.height(13.dp))
                val firstLine = para.lineSequence().firstOrNull().orEmpty().trim()
                val isSubject = firstLine.startsWith("Subject:", true) ||
                    firstLine.startsWith("विषय:")
                val isHeading = para.length <= 60 && !para.contains('\n') &&
                    para == para.uppercase() && para.any { it.isLetter() }
                when {
                    isSubject -> Column(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp)).background(DocSoft)
                        .border(1.dp, DocHair, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)) {
                        para.lines().forEach { line ->
                            Text(line.trim(), color = DocInk, fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold, lineHeight = 20.sp)
                        }
                    }
                    isHeading -> Text(para, color = DocInk, fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth())
                    else -> para.lines().forEach { raw ->
                        val line = raw.trim()
                        if (line.isEmpty()) return@forEach
                        if ("____" in line) {
                            // Signature line(s): name + ruled line
                            val parts = line.split(Regex("_{3,}"))
                                .map { it.trim() }.filter { it.isNotEmpty() }
                            Spacer(Modifier.height(14.dp))
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                (parts.ifEmpty { listOf("Signature") }).forEach { part ->
                                    Column(Modifier.weight(1f)) {
                                        Box(Modifier.fillMaxWidth().height(1.2.dp)
                                            .background(DocInk))
                                        Spacer(Modifier.height(5.dp))
                                        Text(part, color = DocGrey, fontSize = 11.sp,
                                            lineHeight = 15.sp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        } else {
                            val numbered = Regex("^\\d+[.)]\\s").containsMatchIn(line) ||
                                Regex("^[०-९]+[.)]\\s").containsMatchIn(line)
                            Text(line, color = DocInk, fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                modifier = if (numbered)
                                    Modifier.padding(start = 6.dp) else Modifier)
                        }
                    }
                }
            }
            // Footer
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(DocHair))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(DocLime)
                    .border(0.5.dp, DocHair, CircleShape))
                Spacer(Modifier.width(7.dp))
                Text(footer.ifBlank { title }, color = DocGrey, fontSize = 11.sp,
                    modifier = Modifier.weight(1f))
                Text("Page 1", color = DocGrey, fontSize = 11.sp)
            }
        }
    }
}
