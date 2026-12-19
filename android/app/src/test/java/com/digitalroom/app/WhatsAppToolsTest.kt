package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class WhatsAppToolsTest {

    @Test fun phoneNormalizationLocalAndInternational() {
        // Local numbers get the chosen country code; trunk 0 stripped.
        assertEquals("9779801234567", normalizeWhatsAppPhone("9801234567", "977"))
        assertEquals("971501234567", normalizeWhatsAppPhone("050 123 4567", "971"))
        assertEquals("919876543210", normalizeWhatsAppPhone("098765 43210", "91"))
        // Already-international input is kept as-is, any formatting.
        assertEquals("9779801234567", normalizeWhatsAppPhone("+977 980-1234567", "971"))
        assertEquals("9779801234567", normalizeWhatsAppPhone("00977 9801234567", "977"))
        assertEquals("9779801234567", normalizeWhatsAppPhone("9779801234567", "977"))
        assertEquals("15551234567", normalizeWhatsAppPhone("+1 (555) 123-4567", "977"))
        // Invalid: empty, too short, too long.
        assertNull(normalizeWhatsAppPhone("", "977"))
        assertNull(normalizeWhatsAppPhone("123", "977"))
        assertNull(normalizeWhatsAppPhone("+9779801234567890123", "977"))
    }

    @Test fun waMeLinkEncoding() {
        assertEquals("https://wa.me/9779801234567",
            waMeLink("9801234567", "977"))
        assertEquals("https://wa.me/9779801234567?text=Hello%20there%21",
            waMeLink("9801234567", "977", "Hello there!"))
        // Newlines, &, ? and non-ASCII are percent-encoded; space is %20.
        assertEquals("https://wa.me/971501234567?text=Line1%0ALine2%20%26%20more%3F",
            waMeLink("0501234567", "971", "Line1\nLine2 & more?"))
        assertEquals("%E0%A4%A8%E0%A4%AE%E0%A4%B8%E0%A5%8D%E0%A4%A4%E0%A5%87",
            waUrlEncode("नमस्ते"))
        // Unreserved characters pass through untouched.
        assertEquals("a-b_c.d~e09AZ", waUrlEncode("a-b_c.d~e09AZ"))
        assertNull(waMeLink("12", "977", "hi"))
    }

    @Test fun qrContentIsTheWaMeLink() {
        assertEquals(waMeLink("9801234567", "977", "Hello!"),
            whatsappQrContent("9801234567", "977", "Hello!"))
        assertEquals("https://wa.me/9779801234567?text=Hello%21",
            whatsappQrContent("+9779801234567", "971", "Hello!"))
        assertNull(whatsappQrContent("", "977"))
    }

    @Test fun catalogMessageFormat() {
        val msg = formatCatalogMessage("Bishal Shop",
            "Red Kurti | 1,499 | Sizes S-XL\nBlue Set | AED 80\nPlain Scarf", "Rs.")
        assertTrue(msg.startsWith("*Bishal Shop*\nHello! Here is our latest catalog:"))
        assertTrue(msg.contains("1. *Red Kurti* — Rs. 1,499\n   Sizes S-XL"))
        // Price that already carries a currency is not prefixed again.
        assertTrue(msg.contains("2. *Blue Set* — AED 80"))
        assertTrue(msg.contains("3. *Plain Scarf*"))
        assertTrue(msg.endsWith("Reply with the item number to order. Thank you!"))
        assertEquals("", formatCatalogMessage("Shop", "  \n ", "Rs."))
        assertEquals(2, parseCatalogItems("A | 10\n\nB").size)
    }

    @Test fun orderFormMessageAndLink() {
        assertEquals(listOf("Product", "Quantity", "Your name"),
            parseOrderFields("Product\nQuantity, Your name\nProduct"))
        val msg = formatOrderFormMessage("Bishal Shop", "Product\nQuantity\nDelivery address")
        assertEquals(
            "Hello Bishal Shop! I want to place an order:\n\n" +
                "*Product:* \n*Quantity:* \n*Delivery address:* \n\n" +
                "Please confirm availability and the total. Thank you!", msg)
        // The order link carries the whole form prefilled.
        val link = waMeLink("9801234567", "977", msg)!!
        assertTrue(link.startsWith("https://wa.me/9779801234567?text=Hello%20Bishal%20Shop%21"))
        assertTrue(link.contains("%2AProduct%3A%2A"))
        assertEquals("", formatOrderFormMessage("Shop", ""))
    }

    @Test fun reminderAndInviteTemplates() {
        val gentle = formatPaymentReminder("Gentle", "Sita", "Rs. 2,000", "Friday",
            "kurti order", "eSewa", "Bishal Shop")
        assertTrue(gentle.contains("Hello Sita"))
        assertTrue(gentle.contains("*Rs. 2,000*"))
        assertTrue(gentle.contains("due on Friday"))
        assertTrue(gentle.contains("pay via eSewa"))
        assertTrue(gentle.endsWith("— Bishal Shop"))
        // Blank fields stay as fill-in brackets.
        assertTrue(formatPaymentReminder("Final", "", "", "", "", "", "")
            .contains("[Name]"))
        val appt = formatAppointmentMessage("Reminder", "Ram", "haircut",
            "Saturday", "4 PM", "Main Street", "")
        assertTrue(appt.contains("*haircut*"))
        assertTrue(appt.contains("*Saturday at 4 PM* at Main Street"))
        assertTrue(formatAppointmentMessage("Confirm", "", "", "", "", "", "")
            .contains("[date & time]"))
        assertTrue(isWhatsAppGroupLink("https://chat.whatsapp.com/AbC123xYz"))
        assertFalse(isWhatsAppGroupLink("https://chat.whatsapp.com/"))
        assertFalse(isWhatsAppGroupLink("https://example.com/group"))
        val invite = formatGroupInviteMessage("Daily Offers",
            "https://chat.whatsapp.com/AbC123", "Daily deals for members.", "")
        assertTrue(invite.contains("*Daily Offers*"))
        assertTrue(invite.contains("Join here: https://chat.whatsapp.com/AbC123"))
    }

    @Test fun templateFillAndFaqParsing() {
        assertEquals("Welcome to Shop, {name}",
            fillWaTemplate("Welcome to {business}, {name}", mapOf("business" to "Shop")))
        val pairs = parseFaqPairs(
            "Q: Price?\nA: Rs. 500.\nDelivery extra.\n\nQ: Delivery?\nA: Yes, in 2 days.")
        assertEquals(listOf("Price?" to "Rs. 500.\nDelivery extra.",
            "Delivery?" to "Yes, in 2 days."), pairs)
        assertTrue(parseFaqPairs("no pairs here").isEmpty())
        assertTrue(WA_AUTO_REPLY_TEMPLATES.isNotEmpty())
        assertTrue(WA_STATUS_TEMPLATES.all { it.text.contains("{topic}") })
        assertTrue(waStatusPrompt("shoes", "Sales").contains("10"))
        assertTrue(waFaqPrompt("shoe shop").contains("Q:"))
    }

    @Test fun registryWhatsAppCategoryNoDuplicates() {
        val wa = ToolRegistry.filter { it.category == "WhatsApp" }
        assertEquals(
            listOf("whatsapp", "wa-link", "wa-qr", "wa-catalog", "wa-order-form",
                "wa-auto-reply", "wa-status", "wa-group-invite",
                "wa-payment-reminder", "wa-appointment", "wa-faq"),
            wa.map { it.id })
        // Existing broadcast writer kept (id unchanged), no second broadcast tool.
        assertEquals("WhatsApp Broadcast", toolById("whatsapp")?.title)
        assertEquals(1, ToolRegistry.count { it.title.contains("Broadcast") })
        val ids = ToolRegistry.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }
}
