package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class InvoiceProTest {

    private fun inv(paid: Double = 0.0, dueAt: Long = 0, status: String = "Sent") = Invoice(
        "i1", "INV-001", "Invoice", "Client A",
        listOf(InvoiceItem("Design", 2.0, 1000.0)), 10.0, 0.0, "NPR",
        status, "", 1_700_000_000_000L,
        templateId = "bold", shipping = 200.0, paidAmount = paid, dueAt = dueAt)

    @Test fun templatesExistAndFallback() {
        assertEquals(7, INVOICE_TEMPLATES.size)
        assertEquals(INVOICE_TEMPLATES.size, INVOICE_TEMPLATES.map { it.id }.distinct().size)
        assertEquals("bold", invoiceTemplate("bold").id)
        assertEquals("classic", invoiceTemplate("nope").id)
    }

    @Test fun shippingInTotalsAndBalance() {
        val t = invoiceTotals(inv().items, 10.0, 0.0, shipping = 200.0)
        assertEquals(2000.0, t.subtotal, 0.001)
        assertEquals(200.0, t.tax, 0.001)
        assertEquals(2400.0, t.total, 0.001)
        assertEquals(1400.0, balanceDue(inv(paid = 1000.0)), 0.001)
        assertEquals(0.0, balanceDue(inv(paid = 99999.0)), 0.001)
    }

    @Test fun effectiveStatusPaidPartialOverdue() {
        val now = 1_800_000_000_000L
        assertEquals("Paid", effectiveInvoiceStatus(inv(paid = 2400.0), now))
        assertEquals("Partially Paid", effectiveInvoiceStatus(inv(paid = 500.0), now))
        assertEquals("Overdue",
            effectiveInvoiceStatus(inv(dueAt = now - 1000), now))
        assertEquals("Sent", effectiveInvoiceStatus(inv(dueAt = now + 1000), now))
        // Quotations never go overdue
        assertEquals("Sent", effectiveInvoiceStatus(
            inv(dueAt = now - 1000).copy(type = "Quotation"), now))
    }

    @Test fun duplicateAndRecurringClone() {
        val src = inv(paid = 2400.0, dueAt = 1_700_000_000_000L + 7 * 86_400_000L,
            status = "Paid").copy(recurringMonthly = true)
        val dup = duplicateInvoice(src, "INV-002", 1_800_000_000_000L)
        assertEquals("INV-002", dup.number)
        assertEquals("Draft", dup.status)
        assertEquals(0.0, dup.paidAmount, 0.001)
        assertNotEquals(src.id, dup.id)
        assertEquals("bold", dup.templateId)
        val next = duplicateInvoice(src, "INV-003", 1_800_000_000_000L, advanceMonth = true)
        assertEquals(addMonths(src.createdAt, 1), next.createdAt)
        assertEquals(addMonths(src.dueAt, 1), next.dueAt)
        assertTrue(next.recurringMonthly)
    }

    @Test fun aiInvoiceParse() {
        val draft = parseAiInvoice("""
            Here you go:
            ```json
            {"client":"ABC Cafe","currency":"npr","taxPercent":13,"discount":0,
             "shipping":150,"dueDays":7,"note":"Pay via eSewa",
             "items":[{"description":"Reels","qty":4,"rate":2500},
                      {"description":"Management","qty":1,"rate":20000},
                      {"description":"","qty":1,"rate":5}]}
            ```
        """.trimIndent())
        assertNotNull(draft)
        assertEquals("ABC Cafe", draft!!.client)
        assertEquals("NPR", draft.currency)
        assertEquals(2, draft.items.size)
        assertEquals(4.0, draft.items[0].qty, 0.001)
        assertEquals(150.0, draft.shipping, 0.001)
        assertNull(parseAiInvoice("no json here"))
        assertNull(parseAiInvoice("""{"items":[]}"""))
    }

    @Test fun invoiceTextHasBalanceAndProfile() {
        val text = invoiceText(inv(paid = 1000.0), "Brand",
            BusinessProfile(name = "Digi Studio", paymentDetails = "eSewa 98xx"))
        assertTrue(text.contains("From: Digi Studio"))
        assertTrue(text.contains("Shipping: NPR 200.00"))
        assertTrue(text.contains("BALANCE DUE: NPR 1,400.00"))
        assertTrue(text.contains("Payment: eSewa 98xx"))
    }

    @Test fun storeRoundTripAndOldJsonDefaults() {
        val data = AppData(
            invoices = listOf(inv(paid = 100.0, dueAt = 123L)),
            invoiceClients = listOf(InvoiceClient("c1", "ABC", "98", "KTM", "PAN1", 1L)),
            invoiceSavedItems = listOf(SavedInvoiceItem("s1", "Reel", 2500.0, "NPR", "post", 1L)),
            businessProfile = BusinessProfile("Studio", "Addr", "98", "PAN", "Bank", "uri"),
            defaultInvoiceTemplate = "agency")
        val back = Store.decode(Store.encode(data))
        assertEquals("bold", back.invoices[0].templateId)
        assertEquals(200.0, back.invoices[0].shipping, 0.001)
        assertEquals("ABC", back.invoiceClients[0].name)
        assertEquals("Reel", back.invoiceSavedItems[0].name)
        assertEquals("Studio", back.businessProfile.name)
        assertEquals("agency", back.defaultInvoiceTemplate)
        // Backup wrapper includes the new data too
        val restored = Store.backupDecode(Store.backupEncode(data, "0.8.1", 1L))
        assertEquals(1, restored!!.invoiceClients.size)
        // Old JSON (pre-Pro) still decodes with defaults
        val old = Store.decode(JSONObject("""{"brands":[],"invoices":[
            {"id":"i9","number":"INV-009","type":"Invoice","client":"Old",
             "items":[{"description":"x","qty":1,"rate":10}],
             "taxPercent":0,"discount":0,"currency":"NPR","status":"Draft",
             "note":"","createdAt":5}]}"""))
        assertEquals("classic", old.invoices[0].templateId)
        assertEquals(0.0, old.invoices[0].paidAmount, 0.001)
        assertTrue(old.invoiceClients.isEmpty())
        assertEquals("classic", old.defaultInvoiceTemplate)
    }
}
