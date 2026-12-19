package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File

// =====================================================================
// v0.9.3 WhatsApp category tools. The existing "whatsapp" tool
// (WhatsAppWriterScreen, AI broadcast messages) stays the ONE broadcast
// writer — nothing here duplicates it. These tools cover links/QR,
// catalog & order messages, auto-replies, status captions, group
// invites, payment/appointment reminders and an FAQ reply bank.
// Saved templates/FAQs reuse AppData.savedSnippets (kind field), so no
// Store schema change and old backups decode unchanged. AI uses the
// user's default provider via rememberAiRunner; no-key = NoKeyCard.
// =====================================================================

// ---------- Pure helpers (unit-tested) ----------

/**
 * Normalise a phone number to international digits for wa.me.
 * "+977 98-…" / "00977…" are taken as already-international. Otherwise a
 * leading trunk 0 is stripped and [countryCode] is prepended, unless the
 * digits already start with the country code and are long enough to be a
 * full international number (country code + at least 9 digits).
 * Returns null when the result is not 7–15 digits (E.164 bounds).
 */
fun normalizeWhatsAppPhone(raw: String, countryCode: String): String? {
    val trimmed = raw.trim()
    var digits = trimmed.filter { it.isDigit() }
    if (digits.isEmpty()) return null
    val cc = countryCode.filter { it.isDigit() }
    val international = trimmed.startsWith("+") || digits.startsWith("00")
    if (digits.startsWith("00")) digits = digits.drop(2)
    if (!international) {
        digits = when {
            cc.isNotEmpty() && digits.startsWith(cc) && digits.length >= cc.length + 9 -> digits
            digits.startsWith("0") -> cc + digits.drop(1)
            else -> cc + digits
        }
    }
    return digits.takeIf { it.length in 7..15 }
}

/** RFC 3986 percent-encoding for a wa.me ?text= value (space = %20). */
fun waUrlEncode(text: String): String {
    val sb = StringBuilder()
    for (b in text.toByteArray(Charsets.UTF_8)) {
        val c = b.toInt().toChar()
        if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' ||
            c == '-' || c == '_' || c == '.' || c == '~') sb.append(c)
        else sb.append('%').append("%02X".format(b.toInt() and 0xFF))
    }
    return sb.toString()
}

/** https://wa.me/<digits> link, with prefilled message when given. */
fun waMeLink(phone: String, countryCode: String, message: String = ""): String? {
    val digits = normalizeWhatsAppPhone(phone, countryCode) ?: return null
    val base = "https://wa.me/$digits"
    return if (message.isBlank()) base else "$base?text=${waUrlEncode(message.trim())}"
}

/** Content encoded into the WhatsApp chat QR — exactly the wa.me link. */
fun whatsappQrContent(phone: String, countryCode: String, message: String = ""): String? =
    waMeLink(phone, countryCode, message)

data class CatalogItem(val name: String, val price: String = "", val note: String = "")

/** Parse catalog lines: "Name | price | note" (price/note optional). */
fun parseCatalogItems(text: String): List<CatalogItem> =
    text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
        val parts = line.split("|").map { it.trim() }
        CatalogItem(parts[0], parts.getOrElse(1) { "" }, parts.getOrElse(2) { "" })
    }.filter { it.name.isNotEmpty() }

fun formatCatalogMessage(business: String, itemsText: String, currency: String,
                         footer: String = ""): String {
    val items = parseCatalogItems(itemsText)
    if (items.isEmpty()) return ""
    val sb = StringBuilder()
    if (business.isNotBlank()) sb.append("*").append(business.trim()).append("*\n")
    sb.append("Hello! Here is our latest catalog:\n")
    items.forEachIndexed { i, item ->
        sb.append("\n").append(i + 1).append(". *").append(item.name).append("*")
        if (item.price.isNotBlank()) {
            sb.append(" — ")
            if (item.price.first().isDigit() && currency.isNotBlank())
                sb.append(currency.trim()).append(" ")
            sb.append(item.price)
        }
        if (item.note.isNotBlank()) sb.append("\n   ").append(item.note)
    }
    sb.append("\n\n").append(footer.trim().ifBlank {
        "Reply with the item number to order. Thank you!" })
    return sb.toString()
}

/** Order-form fields, one per line (commas also accepted). */
fun parseOrderFields(text: String): List<String> =
    text.split('\n', ',').map { it.trim().trimEnd(':') }
        .filter { it.isNotEmpty() }.distinct()

/** The message a customer sends after tapping the order link. */
fun formatOrderFormMessage(business: String, fieldsText: String): String {
    val fields = parseOrderFields(fieldsText)
    if (fields.isEmpty()) return ""
    val sb = StringBuilder("Hello")
    if (business.isNotBlank()) sb.append(" ").append(business.trim())
    sb.append("! I want to place an order:\n")
    fields.forEach { sb.append("\n*").append(it).append(":* ") }
    sb.append("\n\nPlease confirm availability and the total. Thank you!")
    return sb.toString()
}

/** Replace {key} placeholders; unknown placeholders are left as-is. */
fun fillWaTemplate(template: String, values: Map<String, String>): String {
    var out = template
    values.forEach { (k, v) -> out = out.replace("{$k}", v) }
    return out
}

data class WaTemplate(val title: String, val category: String, val text: String)

val WA_AUTO_REPLY_TEMPLATES = listOf(
    WaTemplate("Greeting", "Greeting",
        "Hello! 👋 Welcome to {business}. Thanks for messaging us — how can we help you today?"),
    WaTemplate("Away / after hours", "Greeting",
        "Hi! Thanks for your message. We're away right now and will reply as soon as we're back. " +
            "Meanwhile, please share what you're looking for and we'll help you first."),
    WaTemplate("Price enquiry", "Sales",
        "Hello! Thanks for asking. The price is [price]. Would you like me to share photos/details, " +
            "or shall I book one for you?"),
    WaTemplate("Delivery info", "Sales",
        "We deliver to [areas]. Delivery takes [time] and costs [charge]. " +
            "Cash on delivery is available. Please share your name, address and phone to order."),
    WaTemplate("Payment methods", "Sales",
        "You can pay by [cash on delivery / bank transfer / eSewa / Khalti]. " +
            "Once payment is done, please send the screenshot here and we'll confirm your order."),
    WaTemplate("Location & hours", "Info",
        "We're at [address], open [days] from [open time] to [close time]. " +
            "You're welcome to visit — or order here and we'll deliver."),
    WaTemplate("Order confirmed", "Orders",
        "Thank you! ✅ Your order is confirmed: [items]. Total: [total]. " +
            "Expected delivery: [date/time]. We'll message you when it's on the way."),
    WaTemplate("Complaint / sorry", "Support",
        "We're really sorry about this 🙏 Please share a photo and your order details — " +
            "we'll fix it right away with a replacement or refund."),
    WaTemplate("Thank you", "Support",
        "Thank you for shopping with {business}! 💚 If you're happy, a kind review or " +
            "telling a friend means a lot to us.")
)

val WA_STATUS_TEMPLATES = listOf(
    WaTemplate("New arrival", "Sales", "✨ Just arrived! {topic} — message us to order before it sells out."),
    WaTemplate("Offer", "Sales", "🔥 Special offer on {topic}! Limited time only — tap to chat and grab yours."),
    WaTemplate("Restock", "Sales", "Back in stock 🎉 {topic} is available again. Order now on WhatsApp!"),
    WaTemplate("Behind the scenes", "Story", "A little behind-the-scenes of {topic} 👀 More coming soon…"),
    WaTemplate("Thank you", "Story", "Thank you for all the love on {topic} 💚 You make this possible."),
    WaTemplate("Motivation", "Story", "Small steps every day. {topic} — keep going, you've got this 💪"),
    WaTemplate("Question", "Engagement", "Quick question: what do you think about {topic}? Reply and tell us! 💬"),
    WaTemplate("Coming soon", "Engagement", "Something new is coming… {topic} 👀 Stay tuned!")
)

fun formatPaymentReminder(tone: String, name: String, amount: String, dueDate: String,
                          item: String, payMethod: String, business: String): String {
    val who = name.trim().ifBlank { "[Name]" }
    val amt = amount.trim().ifBlank { "[amount]" }
    val due = dueDate.trim().ifBlank { "[due date]" }
    val what = item.trim().ifBlank { "your purchase" }
    val how = payMethod.trim()
    val from = business.trim()
    val payLine = if (how.isNotBlank()) "\nYou can pay via $how." else ""
    val sign = if (from.isNotBlank()) "\n— $from" else ""
    return when (tone) {
        "Firm" -> "Hello $who, this is a reminder that *$amt* for $what was due on $due " +
            "and is still pending. Please clear it today so we can keep your account active." +
            payLine + "\nIf you've already paid, please share the screenshot. Thank you." + sign
        "Final" -> "Hello $who, final reminder: *$amt* for $what (due $due) is still unpaid. " +
            "Please settle it within 24 hours, otherwise we may have to pause further orders/services." +
            payLine + "\nReply here if there's any issue — we're happy to discuss." + sign
        else -> "Hello $who 👋 Friendly reminder: *$amt* for $what is due on $due." +
            payLine + "\nNo rush if you've already paid — just share the screenshot. Thank you!" + sign
    }
}

fun formatAppointmentMessage(type: String, name: String, service: String, date: String,
                             time: String, place: String, business: String): String {
    val who = name.trim().ifBlank { "[Name]" }
    val what = service.trim().ifBlank { "your appointment" }
    val whenText = listOf(date.trim(), time.trim()).filter { it.isNotEmpty() }
        .joinToString(" at ").ifBlank { "[date & time]" }
    val where = if (place.isNotBlank()) " at ${place.trim()}" else ""
    val from = if (business.isNotBlank()) "\n— ${business.trim()}" else ""
    return when (type) {
        "Confirm" -> "Hello $who ✅ Your appointment for *$what* is confirmed for *$whenText*$where. " +
            "Please arrive a few minutes early. Reply here if you need to change anything." + from
        "Reschedule" -> "Hello $who, sorry — we need to reschedule your *$what* planned for $whenText. " +
            "Would another time work for you? Please reply with a time that suits you. Thank you for understanding 🙏" + from
        "Thank you" -> "Hello $who, thank you for visiting us for *$what* 💚 " +
            "We hope you loved it! Message us anytime to book your next appointment." + from
        else -> "Hello $who 👋 Reminder: your *$what* is on *$whenText*$where. " +
            "Please reply *YES* to confirm, or let us know if you need to reschedule." + from
    }
}

fun isWhatsAppGroupLink(link: String): Boolean =
    link.trim().startsWith("https://chat.whatsapp.com/") &&
        link.trim().removePrefix("https://chat.whatsapp.com/").isNotBlank()

fun formatGroupInviteMessage(groupName: String, inviteLink: String, purpose: String,
                             extra: String): String {
    val sb = StringBuilder("Hello! 👋 You're invited to join our WhatsApp group")
    if (groupName.isNotBlank()) sb.append(" *").append(groupName.trim()).append("*")
    sb.append(".")
    if (purpose.isNotBlank()) sb.append("\n\n").append(purpose.trim())
    if (extra.isNotBlank()) sb.append("\n").append(extra.trim())
    if (inviteLink.isNotBlank()) sb.append("\n\nJoin here: ").append(inviteLink.trim())
    sb.append("\n\nPlease be kind and keep messages on topic. See you inside!")
    return sb.toString()
}

/** Parse "Q: … / A: …" pairs (AI FAQ output). A may span lines. */
fun parseFaqPairs(text: String): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    var q: String? = null
    val a = StringBuilder()
    fun flush() {
        val question = q
        if (question != null && a.toString().isNotBlank())
            out += question to a.toString().trim()
        a.clear()
    }
    for (raw in text.lines()) {
        val line = raw.trim().replace("**", "")
        when {
            line.startsWith("Q:", ignoreCase = true) -> { flush(); q = line.drop(2).trim() }
            line.startsWith("A:", ignoreCase = true) -> a.append(line.drop(2).trim())
            q != null && line.isNotEmpty() && a.isNotEmpty() -> a.append("\n").append(line)
        }
    }
    flush()
    return out.filter { it.first.isNotBlank() }
}

// ---------- AI prompt builders ----------
private const val WA_LANG_RULE =
    "Write in the same language as the user's input (if the input is Romanized Nepali, " +
        "reply in Romanized Nepali). Never invent prices, discounts or fake claims."

fun waAutoReplyPrompt(business: String, category: String): String = """
    Write 4 WhatsApp auto-reply templates for this business: $business.
    Situation: $category. Short, warm, ready to paste into WhatsApp Business quick replies.
    Use [brackets] for details the owner must fill in. A few emojis, *bold* for key words.
    Numbered list 1-4 only. $WA_LANG_RULE
""".trimIndent()

fun waStatusPrompt(topic: String, mood: String): String = """
    Write 10 WhatsApp Status captions. Topic: $topic. Mood: $mood.
    Each under 15 words, with 1-2 emojis, varied angles, some with a call to action to reply/order.
    Numbered list 1-10 only. $WA_LANG_RULE
""".trimIndent()

fun waPaymentReminderPrompt(details: String, tone: String): String = """
    Write 3 WhatsApp payment reminder messages. Tone: $tone. Details: $details.
    Polite but clear about amount and due date from the details only; use [brackets]
    for anything missing. Short lines, *bold* for the amount.
    Numbered list 1-3 only. $WA_LANG_RULE
""".trimIndent()

fun waAppointmentPrompt(details: String, type: String): String = """
    Write 3 WhatsApp appointment messages. Type: $type. Details: $details.
    Clear date/time from the details only, [brackets] for anything missing,
    ask the customer to reply to confirm where suitable.
    Numbered list 1-3 only. $WA_LANG_RULE
""".trimIndent()

fun waGroupInvitePrompt(details: String): String = """
    Write 3 WhatsApp group invite messages people can forward. Details: $details.
    Friendly, explain the benefit of joining, end with a placeholder line: Join here: [invite link]
    Numbered list 1-3 only. $WA_LANG_RULE
""".trimIndent()

fun waFaqPrompt(business: String): String = """
    Write 6 frequently asked questions customers ask this business on WhatsApp, with
    short ready-to-send answers: $business.
    Format each exactly as:
    Q: the question
    A: the answer (1-3 short lines, [brackets] for prices/times you don't know)
    $WA_LANG_RULE
""".trimIndent()

// ---------- Shared UI / intents ----------

/** Share text straight to WhatsApp; falls back to the share sheet. */
fun shareToWhatsApp(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
        setPackage("com.whatsapp")
    }
    try { context.startActivity(intent) } catch (_: Exception) {
        try {
            context.startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
                }, "Share"))
        } catch (_: Exception) { }
    }
}

fun openWhatsAppLink(context: Context, url: String, toast: (String) -> Unit) {
    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    catch (_: Exception) { toast("Could not open the link") }
}

private fun saveWaSnippet(d: AppData, update: ((AppData) -> AppData) -> Unit,
                          kind: String, title: String, text: String) {
    update { data -> data.copy(savedSnippets = addSnippet(data.savedSnippets,
        Snippet(newId(), kind, title, text.trim(), data.activeBrandId,
            System.currentTimeMillis()))) }
}

@Composable
private fun WaIntro(text: String) {
    Text(text, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    Spacer(Modifier.height(14.dp))
}

/** Output card: Copy (auto-saves) / Save / WhatsApp / optional Open link. */
@Composable
private fun WaOutputCard(text: String, kind: String, title: String, d: AppData,
                         update: ((AppData) -> AppData) -> Unit,
                         toast: (String) -> Unit, openUrl: String? = null) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = Ink)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Copy", Modifier.weight(1f)) {
                clipboard.setText(AnnotatedString(text))
                saveWaSnippet(d, update, kind, title, text); toast("Copied & saved")
            }
            PillButton("WhatsApp", Modifier.weight(1f), dark = false) {
                saveWaSnippet(d, update, kind, title, text)
                shareToWhatsApp(context, text)
            }
            PillButton("Save", Modifier.weight(1f), dark = false) {
                saveWaSnippet(d, update, kind, title, text); toast("Saved")
            }
        }
        if (openUrl != null) {
            Spacer(Modifier.height(8.dp))
            PillButton("Open link", Modifier.fillMaxWidth(), dark = false) {
                openWhatsAppLink(context, openUrl, toast)
            }
        }
    }
}

@Composable
private fun WaSavedSection(kind: String, d: AppData,
                           update: ((AppData) -> AppData) -> Unit,
                           toast: (String) -> Unit) {
    val context = LocalContext.current
    SavedSnippets(kind, d, update, toast,
        onUse = { shareToWhatsApp(context, it) }, useLabel = "WhatsApp")
}

@Composable
private fun WaAiResults(results: List<String>, kind: String, title: String, d: AppData,
                        update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit) {
    if (results.isEmpty()) return
    val context = LocalContext.current
    SectionLabel("AI results — copying saves automatically")
    ResultCards(results, kind, title, d, update, toast,
        onUse = { shareToWhatsApp(context, it) }, useLabel = "WhatsApp")
}

val WA_COUNTRY_CODES = listOf(
    "Nepal +977" to "977", "UAE +971" to "971", "India +91" to "91",
    "USA +1" to "1", "UK +44" to "44", "Qatar +974" to "974",
    "Saudi +966" to "966", "Australia +61" to "61")

@Composable
private fun WaPhoneFields(cc: String, onCc: (String) -> Unit,
                          phone: String, onPhone: (String) -> Unit,
                          phoneLabel: String = "WhatsApp number") {
    ChipRow(WA_COUNTRY_CODES.map { it.first },
        WA_COUNTRY_CODES.firstOrNull { it.second == cc }?.first ?: "") { label ->
        WA_COUNTRY_CODES.firstOrNull { it.first == label }?.let { onCc(it.second) }
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(cc, { onCc(it.filter { c -> c.isDigit() }.take(4)) }, "Code",
            modifier = Modifier.weight(0.35f))
        Field(phone, onPhone, phoneLabel, modifier = Modifier.weight(0.65f))
    }
    Text("Local number is fine (e.g. 98… or 050…) — or paste the full +977… number.",
        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun WaInvalidPhoneHint(phone: String, link: String?) {
    if (phone.isNotBlank() && link == null) {
        Spacer(Modifier.height(10.dp))
        Text("That number doesn't look complete — check the country code and digits.",
            color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

// ---------- Screens ----------

@Composable
fun WhatsAppToolScreen(toolId: String, d: AppData,
                       update: ((AppData) -> AppData) -> Unit,
                       back: () -> Unit, goWorkspace: () -> Unit,
                       toast: (String) -> Unit) {
    key(toolId) {
        when (toolId) {
            "wa-link" -> WaLinkScreen(d, update, back, toast)
            "wa-qr" -> WaQrScreen(d, update, back, toast)
            "wa-catalog" -> WaCatalogScreen(d, update, back, toast)
            "wa-order-form" -> WaOrderFormScreen(d, update, back, toast)
            "wa-auto-reply" -> WaAutoReplyScreen(d, update, back, goWorkspace, toast)
            "wa-status" -> WaStatusScreen(d, update, back, goWorkspace, toast)
            "wa-group-invite" -> WaGroupInviteScreen(d, update, back, goWorkspace, toast)
            "wa-payment-reminder" -> WaPaymentScreen(d, update, back, goWorkspace, toast)
            "wa-appointment" -> WaAppointmentScreen(d, update, back, goWorkspace, toast)
            "wa-faq" -> WaFaqScreen(d, update, back, goWorkspace, toast)
            else -> Screen("WhatsApp", back) { Text("Tool not found.", color = Muted) }
        }
    }
}

@Composable
private fun WaLinkScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                         back: () -> Unit, toast: (String) -> Unit) {
    var cc by rememberRestoredValue("wa-link-cc", "977")
    var phone by rememberRestoredValue("wa-link-phone", "")
    var message by rememberRestoredValue("wa-link-message", "Hello! I saw your page and want to know more.")
    val link = waMeLink(phone, cc, message)
    Screen("WhatsApp Link", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Make a tap-to-chat wa.me link for your bio, posters and ads — " +
                "with a ready-made first message.")
            WaPhoneFields(cc, { cc = it }, phone, { phone = it })
            Spacer(Modifier.height(10.dp))
            Field(message, { message = it }, "Prefilled message (optional)",
                singleLine = false, minLines = 3)
            WaInvalidPhoneHint(phone, link)
            if (link != null) {
                SectionLabel("Your link")
                WaOutputCard(link, "wa-link", "WhatsApp Link", d, update, toast, openUrl = link)
            }
            WaSavedSection("wa-link", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun shareWaQr(context: Context, bitmap: Bitmap): Boolean = try {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "whatsapp-qr.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share WhatsApp QR"))
    true
} catch (_: Exception) { false }

@Composable
private fun WaQrScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                       back: () -> Unit, toast: (String) -> Unit) {
    var cc by rememberRestoredValue("wa-qr-cc", "977")
    var phone by rememberRestoredValue("wa-qr-phone", "")
    var message by rememberRestoredValue("wa-qr-message", "Hello!")
    val context = LocalContext.current
    val content = whatsappQrContent(phone, cc, message)
    val bitmap = remember(content) { content?.let { qrBitmap(it) } }
    Screen("WhatsApp QR", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("A QR code for your shop counter, packaging or poster. " +
                "Scanning it opens a WhatsApp chat with you.")
            WaPhoneFields(cc, { cc = it }, phone, { phone = it })
            Spacer(Modifier.height(10.dp))
            Field(message, { message = it }, "Prefilled message (optional)",
                singleLine = false, minLines = 2)
            WaInvalidPhoneHint(phone, content)
            if (content != null && bitmap != null) {
                SectionLabel("Your QR code")
                CardBox(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(bitmap.asImageBitmap(), "WhatsApp QR code",
                            Modifier.size(240.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(content, color = Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Save PNG", Modifier.weight(1f)) {
                            if (savePngToGallery(context, bitmap, "whatsapp-qr.png"))
                                toast("Saved to gallery (Pictures/DigitalRoom)")
                            else toast("Could not save the QR image")
                        }
                        PillButton("Share QR", Modifier.weight(1f), dark = false) {
                            if (!shareWaQr(context, bitmap)) toast("Could not share the QR image")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                WaOutputCard(content, "wa-qr", "WhatsApp QR link", d, update, toast, openUrl = content)
            }
            WaSavedSection("wa-qr", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WaCatalogScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                            back: () -> Unit, toast: (String) -> Unit) {
    var business by rememberRestoredValue("wa-catalog-business", "")
    var currency by rememberRestoredValue("wa-catalog-currency", "Rs.")
    var items by rememberRestoredValue("wa-catalog-items",
        "Red Kurti | 1,499 | Sizes S–XL\nBlue Co-ord Set | 2,199 | New arrival")
    var footer by rememberRestoredValue("wa-catalog-footer", "")
    val message = formatCatalogMessage(business, items, currency, footer)
    Screen("Catalog Message", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Turn your product list into one neat WhatsApp catalog message. " +
                "One product per line: Name | price | note.")
            Field(business, { business = it }, "Business name (optional)")
            Spacer(Modifier.height(10.dp))
            ChipRow(listOf("Rs.", "AED", "₹", "$", "£"), currency) { currency = it }
            Spacer(Modifier.height(10.dp))
            Field(items, { items = it }, "Products — Name | price | note",
                singleLine = false, minLines = 6)
            Spacer(Modifier.height(10.dp))
            Field(footer, { footer = it }, "Closing line (optional)", singleLine = false, minLines = 2)
            if (message.isNotBlank()) {
                SectionLabel("Catalog message")
                WaOutputCard(message, "wa-catalog", "Catalog Message", d, update, toast)
            } else {
                Spacer(Modifier.height(10.dp))
                Text("Add at least one product line above.", color = Muted, fontSize = 13.sp)
            }
            WaSavedSection("wa-catalog", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WaOrderFormScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                              back: () -> Unit, toast: (String) -> Unit) {
    var business by rememberRestoredValue("wa-order-business", "")
    var cc by rememberRestoredValue("wa-order-cc", "977")
    var phone by rememberRestoredValue("wa-order-phone", "")
    var fields by rememberRestoredValue("wa-order-fields",
        "Product\nQuantity\nYour name\nDelivery address\nPhone")
    val template = formatOrderFormMessage(business, fields)
    val link = if (template.isBlank()) null else waMeLink(phone, cc, template)
    Screen("Order Form", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Customers tap your order link and WhatsApp opens with this form " +
                "ready to fill in. Put the link in your bio, ads and posts.")
            Field(business, { business = it }, "Business name (optional)")
            Spacer(Modifier.height(12.dp))
            WaPhoneFields(cc, { cc = it }, phone, { phone = it }, "Your WhatsApp number (orders come here)")
            Spacer(Modifier.height(10.dp))
            Field(fields, { fields = it }, "Form fields — one per line",
                singleLine = false, minLines = 5)
            WaInvalidPhoneHint(phone, link)
            if (template.isNotBlank()) {
                SectionLabel("Order message customers will send")
                WaOutputCard(template, "wa-order-form", "Order Form", d, update, toast)
            }
            if (link != null) {
                SectionLabel("Your order link")
                WaOutputCard(link, "wa-order-form", "Order link", d, update, toast, openUrl = link)
            }
            WaSavedSection("wa-order-form", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WaTemplateCard(template: WaTemplate, text: String, kind: String,
                           d: AppData, update: ((AppData) -> AppData) -> Unit,
                           toast: (String) -> Unit, onUse: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(template.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
        Spacer(Modifier.height(4.dp))
        Text(text, fontSize = 13.sp, lineHeight = 18.sp, color = Muted)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Use", Modifier.weight(1f)) { onUse(text) }
            PillButton("Copy", Modifier.weight(1f), dark = false) {
                clipboard.setText(AnnotatedString(text))
                saveWaSnippet(d, update, kind, template.title, text); toast("Copied & saved")
            }
            PillButton("WhatsApp", Modifier.weight(1f), dark = false) {
                saveWaSnippet(d, update, kind, template.title, text)
                shareToWhatsApp(context, text)
            }
        }
    }
}

@Composable
private fun WaAutoReplyScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                              back: () -> Unit, goWorkspace: () -> Unit,
                              toast: (String) -> Unit) {
    var business by rememberRestoredValue("wa-auto-business", "")
    var category by rememberRestoredValue("wa-auto-category", "All")
    var editor by rememberRestoredValue("wa-auto-editor", "")
    var results by rememberRestoredValue("wa-auto-results", emptyList<String>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val categories = listOf("All") + WA_AUTO_REPLY_TEMPLATES.map { it.category }.distinct()
    val shown = WA_AUTO_REPLY_TEMPLATES.filter { category == "All" || it.category == category }
    Screen("Auto-reply Templates", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Ready-made replies for WhatsApp Business quick replies and greeting/away " +
                "messages. Tap Use to edit, then copy or send.")
            Field(business, { business = it }, "Business name (fills {business})")
            Spacer(Modifier.height(10.dp))
            ChipRow(categories, category) { category = it }
            SectionLabel("Template library")
            shown.forEach { t ->
                WaTemplateCard(t,
                    fillWaTemplate(t.text, mapOf("business" to business.trim().ifBlank { "{business}" })),
                    "wa-auto-reply", d, update, toast) { editor = it }
            }
            SectionLabel("Your reply (edit freely)")
            Field(editor, { editor = it }, "Reply text", singleLine = false, minLines = 4)
            if (editor.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                WaOutputCard(editor.trim(), "wa-auto-reply", "Auto-reply", d, update, toast)
            }
            SectionLabel("Generate with AI")
            GenerateButton(d, busy,
                if (category == "All") "Generate replies" else "Generate $category replies",
                goWorkspace) {
                if (business.isBlank()) { toast("Write your business name / type first"); return@GenerateButton }
                busy = true
                run(waAutoReplyPrompt(business.trim(),
                    if (category == "All") "general customer messages" else category),
                    { text ->
                        results = parseListItems(text)
                        if (results.isEmpty()) toast("AI reply could not be read — try again")
                    }) { busy = false }
            }
            WaAiResults(results, "wa-auto-reply", "Auto-reply (AI)", d, update, toast)
            WaSavedSection("wa-auto-reply", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WaStatusScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                           back: () -> Unit, goWorkspace: () -> Unit,
                           toast: (String) -> Unit) {
    var topic by rememberRestoredValue("wa-status-topic", "")
    var mood by rememberRestoredValue("wa-status-mood", "Sales")
    var editor by rememberRestoredValue("wa-status-editor", "")
    var results by rememberRestoredValue("wa-status-results", emptyList<String>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    Screen("Status Captions", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Short captions for your WhatsApp Status — offers, new arrivals, " +
                "behind-the-scenes and more.")
            Field(topic, { topic = it }, "Topic / product", singleLine = false, minLines = 2)
            SectionLabel("Mood")
            ChipRow(listOf("Sales", "Story", "Engagement", "Funny", "Motivation"), mood) { mood = it }
            SectionLabel("Template captions")
            WA_STATUS_TEMPLATES.filter { mood in listOf("Funny", "Motivation") || it.category == mood }
                .forEach { t ->
                    WaTemplateCard(t,
                        fillWaTemplate(t.text, mapOf("topic" to topic.trim().ifBlank { "{topic}" })),
                        "wa-status", d, update, toast) { editor = it }
                }
            SectionLabel("Your caption (edit freely)")
            Field(editor, { editor = it }, "Status caption", singleLine = false, minLines = 3)
            if (editor.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                WaOutputCard(editor.trim(), "wa-status", "Status Caption", d, update, toast)
            }
            SectionLabel("Generate with AI")
            GenerateButton(d, busy, "Generate 10 captions", goWorkspace) {
                if (topic.isBlank()) { toast("Write the topic / product first"); return@GenerateButton }
                busy = true
                run(waStatusPrompt(topic.trim(), mood), { text ->
                    results = parseListItems(text, max = 10)
                    if (results.isEmpty()) toast("AI reply could not be read — try again")
                }) { busy = false }
            }
            WaAiResults(results, "wa-status", "Status Caption (AI)", d, update, toast)
            WaSavedSection("wa-status", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WaGroupInviteScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                                back: () -> Unit, goWorkspace: () -> Unit,
                                toast: (String) -> Unit) {
    var groupName by rememberRestoredValue("wa-group-name", "")
    var inviteLink by rememberRestoredValue("wa-group-link", "")
    var purpose by rememberRestoredValue("wa-group-purpose", "")
    var extra by rememberRestoredValue("wa-group-extra", "")
    var results by rememberRestoredValue("wa-group-results", emptyList<String>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val message = formatGroupInviteMessage(groupName, inviteLink, purpose, extra)
    Screen("Group Invite", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Write an invite message for your WhatsApp group that people can forward. " +
                "Get the invite link in WhatsApp: Group info → Invite via link.")
            Field(groupName, { groupName = it }, "Group name")
            Spacer(Modifier.height(10.dp))
            Field(inviteLink, { inviteLink = it }, "Invite link (chat.whatsapp.com/…)")
            if (inviteLink.isNotBlank() && !isWhatsAppGroupLink(inviteLink)) {
                Text("That doesn't look like a WhatsApp group invite link — it should start " +
                    "with https://chat.whatsapp.com/", color = Ink, fontSize = 12.sp,
                    fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(10.dp))
            Field(purpose, { purpose = it }, "What is the group for?",
                singleLine = false, minLines = 3)
            Spacer(Modifier.height(10.dp))
            Field(extra, { extra = it }, "Extra line (optional: offers, timings…)",
                singleLine = false, minLines = 2)
            SectionLabel("Invite message")
            WaOutputCard(message, "wa-group-invite", "Group Invite", d, update, toast,
                openUrl = inviteLink.trim().takeIf { isWhatsAppGroupLink(it) })
            SectionLabel("Generate with AI")
            GenerateButton(d, busy, "Generate invite variants", goWorkspace) {
                if (purpose.isBlank() && groupName.isBlank()) {
                    toast("Write the group name or purpose first"); return@GenerateButton
                }
                busy = true
                run(waGroupInvitePrompt(
                    listOf(groupName, purpose, extra).filter { it.isNotBlank() }
                        .joinToString(". ")), { text ->
                    results = parseListItems(text)
                        .map { it.replace("[invite link]", inviteLink.trim().ifBlank { "[invite link]" }) }
                    if (results.isEmpty()) toast("AI reply could not be read — try again")
                }) { busy = false }
            }
            WaAiResults(results, "wa-group-invite", "Group Invite (AI)", d, update, toast)
            WaSavedSection("wa-group-invite", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WaPaymentScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                            back: () -> Unit, goWorkspace: () -> Unit,
                            toast: (String) -> Unit) {
    var name by rememberRestoredValue("wa-pay-name", "")
    var amount by rememberRestoredValue("wa-pay-amount", "")
    var dueDate by rememberRestoredValue("wa-pay-due", "")
    var item by rememberRestoredValue("wa-pay-item", "")
    var payMethod by rememberRestoredValue("wa-pay-method", "")
    var business by rememberRestoredValue("wa-pay-business", "")
    var tone by rememberRestoredValue("wa-pay-tone", "Gentle")
    var results by rememberRestoredValue("wa-pay-results", emptyList<String>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val message = formatPaymentReminder(tone, name, amount, dueDate, item, payMethod, business)
    Screen("Payment Reminder", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Polite-to-firm payment reminders that get you paid without awkward calls. " +
                "Blank fields stay as [brackets] to fill in WhatsApp.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(name, { name = it }, "Customer name", modifier = Modifier.weight(1f))
                Field(amount, { amount = it }, "Amount", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(dueDate, { dueDate = it }, "Due date", modifier = Modifier.weight(1f))
                Field(item, { item = it }, "For (item / invoice)", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Field(payMethod, { payMethod = it }, "Pay via (optional: eSewa, bank…)")
            Spacer(Modifier.height(10.dp))
            Field(business, { business = it }, "Your business name (optional)")
            SectionLabel("Tone")
            ChipRow(listOf("Gentle", "Firm", "Final"), tone) { tone = it }
            SectionLabel("Reminder message")
            WaOutputCard(message, "wa-payment-reminder", "Payment Reminder ($tone)",
                d, update, toast)
            SectionLabel("Generate with AI")
            GenerateButton(d, busy, "Generate $tone variants", goWorkspace) {
                val details = listOf(
                    "Customer: ${name.ifBlank { "[Name]" }}",
                    "Amount: ${amount.ifBlank { "[amount]" }}",
                    "Due: ${dueDate.ifBlank { "[due date]" }}",
                    "For: ${item.ifBlank { "purchase" }}",
                    if (payMethod.isNotBlank()) "Pay via: $payMethod" else "",
                    if (business.isNotBlank()) "From: $business" else ""
                ).filter { it.isNotBlank() }.joinToString(". ")
                busy = true
                run(waPaymentReminderPrompt(details, tone), { text ->
                    results = parseListItems(text)
                    if (results.isEmpty()) toast("AI reply could not be read — try again")
                }) { busy = false }
            }
            WaAiResults(results, "wa-payment-reminder", "Payment Reminder (AI)", d, update, toast)
            WaSavedSection("wa-payment-reminder", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WaAppointmentScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                                back: () -> Unit, goWorkspace: () -> Unit,
                                toast: (String) -> Unit) {
    var name by rememberRestoredValue("wa-appt-name", "")
    var service by rememberRestoredValue("wa-appt-service", "")
    var date by rememberRestoredValue("wa-appt-date", "")
    var time by rememberRestoredValue("wa-appt-time", "")
    var place by rememberRestoredValue("wa-appt-place", "")
    var business by rememberRestoredValue("wa-appt-business", "")
    var type by rememberRestoredValue("wa-appt-type", "Reminder")
    var results by rememberRestoredValue("wa-appt-results", emptyList<String>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val message = formatAppointmentMessage(type, name, service, date, time, place, business)
    Screen("Appointment Reminder", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Confirm, remind, reschedule or thank — appointment messages customers " +
                "actually reply to.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(name, { name = it }, "Customer name", modifier = Modifier.weight(1f))
                Field(service, { service = it }, "Service", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(date, { date = it }, "Date", modifier = Modifier.weight(1f))
                Field(time, { time = it }, "Time", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Field(place, { place = it }, "Place (optional)")
            Spacer(Modifier.height(10.dp))
            Field(business, { business = it }, "Your business name (optional)")
            SectionLabel("Message type")
            ChipRow(listOf("Reminder", "Confirm", "Reschedule", "Thank you"), type) { type = it }
            SectionLabel("Appointment message")
            WaOutputCard(message, "wa-appointment", "Appointment ($type)", d, update, toast)
            SectionLabel("Generate with AI")
            GenerateButton(d, busy, "Generate $type variants", goWorkspace) {
                val details = listOf(
                    "Customer: ${name.ifBlank { "[Name]" }}",
                    "Service: ${service.ifBlank { "appointment" }}",
                    "When: ${listOf(date, time).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "[date & time]" }}",
                    if (place.isNotBlank()) "Place: $place" else "",
                    if (business.isNotBlank()) "From: $business" else ""
                ).filter { it.isNotBlank() }.joinToString(". ")
                busy = true
                run(waAppointmentPrompt(details, type), { text ->
                    results = parseListItems(text)
                    if (results.isEmpty()) toast("AI reply could not be read — try again")
                }) { busy = false }
            }
            WaAiResults(results, "wa-appointment", "Appointment (AI)", d, update, toast)
            WaSavedSection("wa-appointment", d, update, toast)
            Spacer(Modifier.height(24.dp))
        }
    }
}

val WA_STARTER_FAQS = listOf(
    "What is the price?" to "Hello! The price is [price]. Would you like photos/details, or shall I book one for you?",
    "Do you deliver?" to "Yes, we deliver to [areas] in [time]. Delivery charge is [charge], and cash on delivery is available.",
    "How can I order?" to "Just send your name, address and phone number here with the item you want — we'll confirm right away ✅",
    "Where are you located?" to "We're at [address], open [days] [open]–[close]. You can also order here for delivery."
)

@Composable
private fun WaFaqScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                        back: () -> Unit, goWorkspace: () -> Unit,
                        toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var query by rememberRestoredValue("wa-faq-query", "")
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var editId by remember { mutableStateOf<String?>(null) }
    var aiDetails by rememberRestoredValue("wa-faq-ai-details", "")
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    // FAQ bank lives in savedSnippets kind="wa-faq" (title=question,
    // text=answer): persisted + included in backup, no schema change.
    val faqs = remember(d.savedSnippets, query) {
        d.savedSnippets.filter { it.kind == "wa-faq" }
            .filter { query.isBlank() || it.title.contains(query, true) ||
                it.text.contains(query, true) }
    }
    Screen("FAQ Reply Bank", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            WaIntro("Save answers to questions customers ask again and again. " +
                "Search, copy, or send straight to WhatsApp in one tap.")
            Field(query, { query = it }, "Search questions")
            SectionLabel(if (editId == null) "Add a question & answer" else "Edit question & answer")
            Field(question, { question = it }, "Question", singleLine = false, minLines = 2)
            Spacer(Modifier.height(10.dp))
            Field(answer, { answer = it }, "Ready-to-send answer", singleLine = false, minLines = 3)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(if (editId == null) "Save to bank" else "Save changes",
                    Modifier.weight(1f)) {
                    if (question.isBlank() || answer.isBlank()) {
                        toast("Write both the question and the answer"); return@PillButton
                    }
                    val id = editId
                    if (id == null) saveWaSnippet(d, update, "wa-faq",
                        question.trim(), answer.trim())
                    else update { data -> data.copy(savedSnippets = data.savedSnippets.map {
                        if (it.id == id) it.copy(title = question.trim(), text = answer.trim()) else it }) }
                    question = ""; answer = ""; editId = null; toast("Saved to FAQ bank")
                }
                if (editId != null) PillButton("Cancel", Modifier.weight(1f), dark = false) {
                    question = ""; answer = ""; editId = null
                }
            }
            SectionLabel("Your FAQ bank (${faqs.size})")
            if (faqs.isEmpty()) {
                Text(if (query.isBlank())
                    "Nothing saved yet — add your first Q&A above, use a starter below, or generate with AI."
                    else "No saved answer matches \"$query\".",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
            }
            faqs.forEach { faq ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(faq.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                            color = Ink, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            update { it.copy(savedSnippets =
                                it.savedSnippets.filter { x -> x.id != faq.id }) }
                            if (editId == faq.id) { editId = null; question = ""; answer = "" }
                            toast("Deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                    Text(faq.text, fontSize = 13.sp, lineHeight = 18.sp, color = Muted)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy answer", Modifier.weight(1f)) {
                            clipboard.setText(AnnotatedString(faq.text)); toast("Answer copied")
                        }
                        PillButton("WhatsApp", Modifier.weight(1f), dark = false) {
                            shareToWhatsApp(context, faq.text)
                        }
                        PillButton("Edit", Modifier.weight(1f), dark = false) {
                            editId = faq.id; question = faq.title; answer = faq.text
                        }
                    }
                }
            }
            SectionLabel("Starter questions")
            WA_STARTER_FAQS.forEach { (q, a) ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text(q, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                    Spacer(Modifier.height(4.dp))
                    Text(a, fontSize = 13.sp, lineHeight = 18.sp, color = Muted)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Add to bank", Modifier.weight(1f)) {
                            saveWaSnippet(d, update, "wa-faq", q, a); toast("Added — edit the [brackets]")
                        }
                        PillButton("Copy answer", Modifier.weight(1f), dark = false) {
                            clipboard.setText(AnnotatedString(a)); toast("Answer copied")
                        }
                    }
                }
            }
            SectionLabel("Generate with AI")
            Field(aiDetails, { aiDetails = it },
                "Your business (products, delivery, timings…)", singleLine = false, minLines = 3)
            Spacer(Modifier.height(10.dp))
            GenerateButton(d, busy, "Generate FAQs into my bank", goWorkspace) {
                if (aiDetails.isBlank()) { toast("Describe your business first"); return@GenerateButton }
                busy = true
                run(waFaqPrompt(aiDetails.trim()), { text ->
                    val pairs = parseFaqPairs(text)
                    if (pairs.isEmpty()) toast("AI reply could not be read — try again")
                    else {
                        update { data ->
                            pairs.fold(data) { acc, pair ->
                                acc.copy(savedSnippets = addSnippet(acc.savedSnippets,
                                    Snippet(newId(), "wa-faq", pair.first, pair.second,
                                        acc.activeBrandId, System.currentTimeMillis())))
                            }
                        }
                        toast("${pairs.size} FAQs added to your bank")
                    }
                }) { busy = false }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
