package com.digitalroom.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.io.File

// =====================================================================
// Landing Page templates (inside the existing Landing Page tool):
// gallery of ready templates -> select -> section editor (editable,
// AI fill/rewrite) -> copy / draft / single-file HTML / WordPress draft.
// Users can duplicate any template, save their own, delete their own.
// Built-ins are code; user templates persist in AppData.landingTemplates
// (backup includes them automatically).
// =====================================================================

// ---------- Pure logic (unit-tested) ----------

private fun sec(key: String, title: String, headline: String = "", body: String = "", cta: String = "") =
    LandingSection(key, title, headline, body, cta)

private fun benefits(vararg lines: String) = sec("benefits", "Benefits", body = lines.joinToString("\n"))
private fun features(vararg lines: String) = sec("features", "Features", body = lines.joinToString("\n"))
private fun how(vararg lines: String) = sec("how", "How it works", body = lines.joinToString("\n"))
private fun testimonials(vararg lines: String) = sec("testimonials", "Testimonials", body = lines.joinToString("\n"))
private fun pricing(body: String) = sec("pricing", "Pricing", body = body)
private fun faq(vararg pairs: String) = sec("faq", "FAQ", body = pairs.joinToString("\n"))
private fun hero(headline: String, sub: String, cta: String) = sec("hero", "Hero", headline, sub, cta)
private fun finalCta(headline: String, sub: String, cta: String) = sec("final", "Final CTA", headline, sub, cta)

/** 12 ready-to-edit templates. [Product]/[Brand]/[Price] are placeholders
 *  the editor fills from the product field, or the user edits directly. */
fun builtinLandingTemplates(): List<LandingTemplate> = listOf(
    LandingTemplate("tpl-launch", "Product Launch", "Product Launch", "Get orders / bookings", listOf(
        hero("Meet [Product] — finally here", "The wait is over. [Product] helps you get more done with less effort, from day one.", "Order now"),
        benefits("**Save time every day** — built for busy people", "**Easy to start** — no learning curve", "**Made to last** — quality you can feel"),
        features("- Core feature one, explained simply", "- Core feature two, explained simply", "- Works anywhere, any time"),
        how("1. Order in 2 minutes", "2. We deliver to your door", "3. Start using it the same day"),
        faq("Q: When will I receive it?", "A: Delivery time is confirmed after you order.", "Q: Is there a warranty?", "A: Yes — details come with your order confirmation."),
        finalCta("Be first to try [Product]", "Launch stock is limited. Reserve yours today.", "Order now"))),
    LandingTemplate("tpl-ecom", "E-commerce Offer", "E-commerce Offer", "Get orders / bookings", listOf(
        hero("[Product] — now at a special price", "Quality you can see, price you'll love. Cash on delivery available.", "Buy now"),
        benefits("**Cash on delivery** — pay when it arrives", "**Easy returns** — no questions asked", "**Fast delivery** — nationwide"),
        features("- Premium materials", "- Multiple colours/sizes", "- Gift-ready packaging"),
        pricing("[Product] — [Price] (was [Old Price])\nFree delivery on orders above [Amount]"),
        faq("Q: How do I pay?", "A: Cash on delivery, or prepay for a small extra discount.", "Q: Can I return it?", "A: Yes, within 7 days if unused."),
        finalCta("Don't miss this offer", "Stock moves fast at this price.", "Buy now"))),
    LandingTemplate("tpl-lead", "Lead Magnet / Free Guide", "Lead Magnet", "Collect leads", listOf(
        hero("Free guide: [Topic] made simple", "Download the free step-by-step guide and learn what actually works — no fluff.", "Send me the free guide"),
        benefits("**Step-by-step** — follow along easily", "**Real examples** — not theory", "**5-minute read** — quick wins first"),
        how("1. Enter your email/WhatsApp", "2. We send the guide instantly", "3. Apply the first tip today"),
        faq("Q: Is it really free?", "A: Yes. We may send helpful tips later — unsubscribe any time."),
        finalCta("Get your free guide now", "Join readers who started this week.", "Send me the free guide"))),
    LandingTemplate("tpl-webinar", "Webinar / Event", "Webinar / Event", "Event signup", listOf(
        hero("[Event Name] — live session", "Join us live on [Date] at [Time] and learn [Topic] with real examples and Q&A.", "Reserve my seat"),
        benefits("**Live Q&A** — ask your questions", "**Replay included** — watch any time", "**Free resources** — slides + checklist"),
        features("- Session 1: the foundations", "- Session 2: practical walkthrough", "- Session 3: mistakes to avoid"),
        faq("Q: Where is it held?", "A: Online — link sent after signup.", "Q: What if I miss it?", "A: The replay is sent to everyone who registered."),
        finalCta("Seats are limited", "Reserve yours before registration closes.", "Reserve my seat"))),
    LandingTemplate("tpl-app", "App Download", "App Download", "App installs", listOf(
        hero("[Product] — everything in one app", "Download [Product] and manage it all from your phone, in minutes.", "Get the app"),
        benefits("**Fast & light** — works on any phone", "**Simple design** — no training needed", "**Free to start** — upgrade any time"),
        features("- Feature one that saves time", "- Feature two that keeps you organised", "- Notifications that matter"),
        how("1. Download the app", "2. Create your free account", "3. Start in under a minute"),
        finalCta("Try [Product] free today", "Join happy users already on board.", "Get the app"))),
    LandingTemplate("tpl-agency", "Agency / Service", "Agency / Service", "WhatsApp enquiries", listOf(
        hero("We help [Audience] grow with [Service]", "[Brand] plans, creates and manages it for you — so you can focus on your business.", "Book a free call"),
        benefits("**Done for you** — no extra staff needed", "**Clear reporting** — know what's working", "**Local support** — real people, quick replies"),
        features("- Strategy + monthly plan", "- Content/design included", "- Monthly performance report"),
        testimonials("\"[Brand] made everything easy. Results in the first month.\" — [Client Name]", "\"Professional, fast and honest. Highly recommended.\" — [Client Name]"),
        pricing("Starter — [Price]/month\nGrowth — [Price]/month\nCustom — let's talk"),
        faq("Q: How do we start?", "A: Book a free call; we send a plan within 2 days.", "Q: Is there a contract?", "A: Monthly plans, cancel any time."),
        finalCta("Ready to grow?", "Book a free, no-pressure call today.", "Book a free call"))),
    LandingTemplate("tpl-restaurant", "Restaurant / Cafe", "Restaurant", "Get orders / bookings", listOf(
        hero("Fresh, tasty, made with love at [Brand]", "From [Signature Dish] to daily specials — taste the difference today.", "Order / Book a table"),
        benefits("**Fresh ingredients** — cooked to order", "**Family friendly** — something for everyone", "**Quick service** — hot and on time"),
        features("- Signature: [Signature Dish]", "- Daily lunch specials", "- Home delivery available"),
        testimonials("\"Best [Dish] in town!\" — [Guest Name]", "\"Our family's favourite spot.\" — [Guest Name]"),
        faq("Q: Where are you located?", "A: [Address] — open [Hours].", "Q: Do you deliver?", "A: Yes, within [Area]."),
        finalCta("Hungry? Visit [Brand] today", "Walk in, or order ahead and skip the wait.", "Order now"))),
    LandingTemplate("tpl-course", "Course / Training", "Course", "Event signup", listOf(
        hero("Learn [Topic] step by step", "A practical course for beginners — real projects, clear lessons, certificate included.", "Enrol now"),
        benefits("**Beginner friendly** — start from zero", "**Practical projects** — build while you learn", "**Certificate** — show your skills"),
        features("- Module 1: foundations", "- Module 2: hands-on practice", "- Module 3: final project + review"),
        pricing("Full course — [Price]\nInstalments available. Early-bird discount until [Date]."),
        faq("Q: Do I need experience?", "A: No, the course starts from the basics.", "Q: Live or recorded?", "A: [Live/Recorded] with lifetime access."),
        finalCta("Your future starts here", "Enrol today and learn at your pace.", "Enrol now"))),
    LandingTemplate("tpl-soon", "Coming Soon", "Coming Soon", "Collect leads", listOf(
        hero("[Product] is coming soon", "Something exciting is on the way. Join the waitlist and be first to know.", "Join the waitlist"),
        benefits("**Early access** — try it before everyone", "**Launch offer** — waitlist-only pricing", "**Shape the product** — tell us what you need"),
        how("1. Join the waitlist", "2. Get launch updates by email/WhatsApp", "3. Be first in when we open"),
        finalCta("Don't miss the launch", "Join the waitlist in 10 seconds.", "Join the waitlist"))),
    LandingTemplate("tpl-sale", "Sale / Black Friday", "Sale", "Get orders / bookings", listOf(
        hero("Big Sale — up to [Discount]% off", "For a limited time only. Best-sellers at their lowest prices of the year.", "Shop the sale"),
        benefits("**Lowest prices** — once a year only", "**Free delivery** — on sale orders", "**Easy returns** — shop with confidence"),
        pricing("[Product A] — [Price] (was [Old Price])\n[Product B] — [Price] (was [Old Price])\nSale ends [Date]"),
        faq("Q: When does the sale end?", "A: [Date] or while stock lasts.", "Q: Can I combine offers?", "A: Sale prices already include the discount."),
        finalCta("Sale ends soon", "When it's gone, it's gone.", "Shop the sale"))),
    LandingTemplate("tpl-whatsapp", "WhatsApp Order Page", "E-commerce Offer", "WhatsApp enquiries", listOf(
        hero("Order [Product] on WhatsApp", "Message us, confirm your order, pay on delivery. Simple.", "Chat on WhatsApp"),
        benefits("**Order in 1 minute** — just send a message", "**Pay on delivery** — no advance needed", "**Quick replies** — 9am–9pm daily"),
        how("1. Tap the WhatsApp button", "2. Send your name + address", "3. We confirm and deliver"),
        pricing("[Product] — [Price]\nDelivery: [Delivery Charge] (free above [Amount])"),
        finalCta("Ready to order?", "Tap below and say hello.", "Chat on WhatsApp"))),
    LandingTemplate("tpl-portfolio", "Personal Brand / Portfolio", "Agency / Service", "Collect leads", listOf(
        hero("Hi, I'm [Name] — I help [Audience] with [Skill]", "Practical work, honest advice, results you can measure.", "Work with me"),
        benefits("**Proven experience** — [Years] years in [Field]", "**Clear process** — know every step", "**Fast turnaround** — deadlines respected"),
        features("- Service one", "- Service two", "- Service three"),
        testimonials("\"Working with [Name] was smooth from start to finish.\" — [Client]"),
        finalCta("Let's build something great", "Tell me about your project.", "Work with me")))
)

val LANDING_CATEGORIES = listOf("All", "My templates") +
    builtinLandingTemplates().map { it.category }.distinct()

/** Replace [Product]/[Brand] placeholders with real values when given. */
fun fillLandingPlaceholders(text: String, product: String, brand: String): String {
    var out = text
    if (product.isNotBlank()) out = out.replace("[Product]", product.trim())
    if (brand.isNotBlank()) out = out.replace("[Brand]", brand.trim())
    return out
}

fun landingSectionText(s: LandingSection, product: String = "", brand: String = ""): String {
    val head = fillLandingPlaceholders(s.headline, product, brand)
    val body = fillLandingPlaceholders(s.body, product, brand)
    val cta = fillLandingPlaceholders(s.cta, product, brand)
    return listOf(head, body, if (cta.isNotBlank()) "CTA: $cta" else "")
        .filter { it.isNotBlank() }.joinToString("\n")
}

fun landingPlainText(t: LandingTemplate, product: String = "", brand: String = ""): String =
    t.sections.joinToString("\n\n") { s ->
        "${s.title.uppercase()}\n${landingSectionText(s, product, brand)}"
    }

fun landingMarkdown(t: LandingTemplate, product: String = "", brand: String = ""): String =
    t.sections.joinToString("\n\n") { s ->
        if (s.key == "hero") "# ${fillLandingPlaceholders(s.headline, product, brand)}\n\n" +
            fillLandingPlaceholders(s.body, product, brand) +
            if (s.cta.isNotBlank()) "\n\n**${fillLandingPlaceholders(s.cta, product, brand)}**" else ""
        else "## ${s.title}\n\n${landingSectionText(s, product, brand)}"
    }

private fun htmlEsc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;")
    .replace(">", "&gt;").replace("\"", "&quot;")

private fun landingBodyHtml(body: String): String {
    val lines = body.lines().map { it.trim() }.filter { it.isNotBlank() }
    fun inline(s: String) = htmlEsc(s).replace(Regex("\\*\\*(.+?)\\*\\*"), "<strong>$1</strong>")
    val listLines = lines.filter { it.startsWith("- ") || Regex("^\\d+[.)] ").containsMatchIn(it) }
    return if (listLines.size >= 2 && listLines.size == lines.size)
        "<ul>" + lines.joinToString("") {
            "<li>${inline(it.replace(Regex("^(-|\\d+[.)])\\s+"), ""))}</li>" } + "</ul>"
    else lines.joinToString("") { "<p>${inline(it)}</p>" }
}

/** Single-file styled HTML (white/black minimal, responsive, no external assets). */
fun landingHtml(t: LandingTemplate, product: String = "", brand: String = ""): String {
    val title = t.sections.firstOrNull { it.key == "hero" }?.headline
        ?.let { fillLandingPlaceholders(it, product, brand) }?.ifBlank { t.name } ?: t.name
    val body = t.sections.joinToString("\n") { s ->
        val head = htmlEsc(fillLandingPlaceholders(s.headline, product, brand))
        val text = landingBodyHtml(fillLandingPlaceholders(s.body, product, brand))
        val cta = fillLandingPlaceholders(s.cta, product, brand)
        val ctaHtml = if (cta.isNotBlank())
            "<p><a class=\"btn\" href=\"#\">${htmlEsc(cta)}</a></p>" else ""
        when (s.key) {
            "hero" -> "<header class=\"hero\"><h1>$head</h1>$text$ctaHtml</header>"
            "final" -> "<section class=\"final\"><h2>${head.ifBlank { htmlEsc(s.title) }}</h2>$text$ctaHtml</section>"
            else -> "<section><h2>${htmlEsc(s.title)}</h2>$text$ctaHtml</section>"
        }
    }
    return """<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${htmlEsc(title)}</title>
<style>
*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,'Segoe UI',Roboto,sans-serif;color:#111;background:#fff;line-height:1.6}
header,section{max-width:760px;margin:0 auto;padding:48px 24px}
.hero{text-align:center;padding-top:72px}.hero h1{font-size:40px;line-height:1.15;letter-spacing:-.5px;margin:0 0 16px}
h2{font-size:26px;letter-spacing:-.3px;margin:0 0 16px}p{color:#374151;margin:0 0 12px}
ul{padding-left:20px;color:#374151}li{margin-bottom:8px}
.btn{display:inline-block;background:#111;color:#fff;text-decoration:none;font-weight:600;padding:14px 32px;border-radius:999px;margin-top:12px}
.final{text-align:center;background:#f7f7f8;border-radius:24px;margin-bottom:48px}
@media(max-width:560px){.hero h1{font-size:30px}header,section{padding:36px 20px}}
</style></head><body>
$body
</body></html>"""
}

/** Semantic HTML for a WordPress draft (WP strips most <style>, so inline-safe). */
fun landingWordPressHtml(t: LandingTemplate, product: String = "", brand: String = ""): String =
    t.sections.joinToString("\n") { s ->
        val head = htmlEsc(fillLandingPlaceholders(s.headline, product, brand))
        val text = landingBodyHtml(fillLandingPlaceholders(s.body, product, brand))
        val cta = fillLandingPlaceholders(s.cta, product, brand)
        val ctaHtml = if (cta.isNotBlank()) "<p><strong>${htmlEsc(cta)}</strong></p>" else ""
        if (s.key == "hero") "<h2>$head</h2>$text$ctaHtml"
        else "<h2>${htmlEsc(head.ifBlank { s.title })}</h2>$text$ctaHtml"
    }

/** Map AI ===SECTION=== output onto the template's sections (by key/title). */
fun applyAiSections(t: LandingTemplate, ai: List<Pair<String, String>>): LandingTemplate {
    fun find(vararg names: String): String? = ai.firstOrNull { (name, _) ->
        names.any { name.contains(it, ignoreCase = true) }
    }?.second?.trim()?.ifBlank { null }
    val sections = t.sections.map { s ->
        val text = when (s.key) {
            "hero" -> find("hero")
            "benefits" -> find("benefit")
            "features" -> find("feature")
            "how" -> find("how")
            "testimonials" -> find("testimonial", "review")
            "pricing" -> find("pricing", "price", "offer")
            "faq" -> find("faq", "question")
            "final" -> find("final")
            else -> find(s.title)
        } ?: return@map s
        if (s.key == "hero" || s.key == "final") {
            val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
            val ctaLine = lines.lastOrNull { it.startsWith("CTA", ignoreCase = true) }
            s.copy(
                headline = lines.firstOrNull()?.removePrefix("Headline:")?.trim() ?: s.headline,
                body = lines.drop(1).filter { it != ctaLine }
                    .joinToString("\n").removePrefix("Sub-headline:").trim()
                    .ifBlank { s.body },
                cta = ctaLine?.substringAfter(":")?.trim()?.ifBlank { s.cta } ?: s.cta)
        } else s.copy(body = text)
    }
    return t.copy(sections = sections)
}

fun landingTemplatePrompt(t: LandingTemplate, product: String, audience: String, goal: String): String {
    val markers = t.sections.joinToString("\n") { s ->
        "===${s.title.uppercase()}===\n" + when (s.key) {
            "hero", "final" -> "Headline line, then sub-headline line(s), then a line starting with CTA: button text."
            "faq" -> "Questions and short answers, format Q: / A: on separate lines."
            "pricing" -> "Price lines exactly as given by the user; never invent prices — keep [Price] placeholders if unknown."
            else -> "Short lines; use - bullets or numbered steps where natural."
        }
    }
    return """
        Fill this landing page template ("${t.name}", ${t.category}) with real copy.
        Product/service: ${product.ifBlank { "[Product]" }}
        Audience: ${audience.ifBlank { "general" }}. Goal: $goal.
        Keep the same sections and order. Replace placeholders with the product details above;
        keep [Price]/[Date]-style placeholders where the real value is unknown — never invent
        prices, discounts, statistics, testimonials or fake claims.
        Output EXACTLY these sections, each starting with its marker line:
        $markers
        Write in the same language as the user's input.
    """.trimIndent()
}

fun landingSectionPrompt(t: LandingTemplate, s: LandingSection, product: String,
                         audience: String, goal: String): String = """
    Rewrite ONLY the "${s.title}" section of a landing page ("${t.name}").
    Product/service: ${product.ifBlank { "[Product]" }}. Audience: ${audience.ifBlank { "general" }}. Goal: $goal.
    Current text:
    ${landingSectionText(s, product)}
    ${if (s.key == "hero" || s.key == "final")
        "Output: headline line, sub-headline line(s), then a line starting with CTA: button text."
      else "Output only the section copy, short lines, - bullets or numbered steps where natural."}
    Never invent prices, discounts, statistics, testimonials or fake claims; keep unknown
    values as [Price]-style placeholders. Same language as the user's input.
""".trimIndent()

/**
 * Demo-filled copy of a landing template: every [placeholder] replaced
 * with realistic sample data (fullscreen preview / demo autofill).
 */
fun landingDemoTemplate(t: LandingTemplate): LandingTemplate {
    fun fill(text: String): String = fillDemoBrackets(
        text.replace("[Price]", "Rs. 1,499").replace("[Old Price]", "Rs. 2,199")
            .replace("[Amount]", "Rs. 2,000").replace("[Discount]", "40"))
    return t.copy(sections = t.sections.map { s ->
        s.copy(headline = fill(s.headline), body = fill(s.body), cta = fill(s.cta)) })
}

/** Page-style rendering of a landing template for the fullscreen preview. */
@Composable
fun LandingPreviewContent(t: LandingTemplate) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(16.dp))) {
        t.sections.forEach { s ->
            val isHero = s.key == "hero"
            val isFinal = s.key == "final"
            Column(Modifier.fillMaxWidth()
                .background(if (isHero) Color(0xFF111111) else if (isFinal) Color(0xFFF7F7F8) else Color.White)
                .padding(20.dp),
                horizontalAlignment = if (isHero || isFinal)
                    Alignment.CenterHorizontally else Alignment.Start) {
                if (!isHero && !isFinal) {
                    Text(s.title.uppercase(), color = Color(0xFF6B7280), fontSize = 10.sp,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                }
                if (s.headline.isNotBlank()) {
                    Text(s.headline.replace("**", ""),
                        color = if (isHero) Color.White else Color(0xFF111111),
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isHero) 24.sp else 19.sp,
                        lineHeight = if (isHero) 30.sp else 25.sp)
                    Spacer(Modifier.height(6.dp))
                }
                if (s.body.isNotBlank()) Text(s.body.replace("**", ""),
                    color = if (isHero) Color(0xFFD1D5DB) else Color(0xFF111111),
                    fontSize = 14.sp, lineHeight = 21.sp)
                if (s.cta.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.clip(RoundedCornerShape(50))
                        .background(if (isHero) LimeAccent else Color(0xFF111111))
                        .padding(horizontal = 20.dp, vertical = 10.dp)) {
                        Text(s.cta, color = if (isHero) Color(0xFF111111) else Color.White,
                            fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E7EB)))
        }
    }
}

// ---------- UI: gallery + editor (inside the Landing Page tool) ----------

@Composable
fun LandingTemplatesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                           go: (Sub) -> Unit, back: () -> Unit,
                           goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var mode by rememberRestoredValue("landing-mode", "Templates") // Templates | AI Writer
    var editing by remember { mutableStateOf<LandingTemplate?>(null) }
    Screen("Landing Page", onBack = back) {
        ChipRow(listOf("Templates", "AI Writer"), mode) { mode = it; editing = null }
        Spacer(Modifier.height(12.dp))
        when {
            editing != null -> LandingEditor(editing!!, d, update, go, goWorkspace, toast) { editing = null }
            mode == "AI Writer" -> LandingAiWriter(d, update, go, goWorkspace, toast)
            else -> LandingGallery(d, update, toast, goWorkspace) { editing = it }
        }
    }
}

@Composable
private fun LandingGallery(d: AppData, update: ((AppData) -> AppData) -> Unit,
                           toast: (String) -> Unit, goWorkspace: () -> Unit,
                           onUse: (LandingTemplate) -> Unit) {
    var category by rememberRestoredValue("landing-category", "All")
    var preview by remember { mutableStateOf<LandingTemplate?>(null) }
    val builtins = remember { builtinLandingTemplates() }
    val shown = when (category) {
        "All" -> builtins + d.landingTemplates
        "My templates" -> d.landingTemplates
        else -> builtins.filter { it.category == category } +
            d.landingTemplates.filter { it.category == category }
    }
    LazyColumn(state = rememberRestoredLazyListState("landing-gallery"),
        modifier = Modifier.fillMaxSize()) {
        item {
            Text("Tap a template for a fullscreen preview (demo data on/off, AI fill), edit every section, then export as HTML, draft or WordPress draft.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            ChipRow(LANDING_CATEGORIES, category) { category = it }
            Spacer(Modifier.height(14.dp))
            if (shown.isEmpty()) {
                EmptyStateGraphic(ArtKind.Publish, "No templates here yet",
                    "Open any template, edit it, then \"Save as my template\" — it will appear here.")
            }
        }
        items(shown, key = { it.id }) { t ->
            val mine = d.landingTemplates.any { it.id == t.id }
            LandingTemplateCard(t, mine,
                onUse = { onUse(t) },
                onPreview = { preview = t },
                onDuplicate = {
                    val copy = t.copy(id = newId(), name = t.name + " copy",
                        createdAt = System.currentTimeMillis())
                    update { it.copy(landingTemplates = listOf(copy) + it.landingTemplates) }
                    toast("Duplicated to My templates")
                },
                onDelete = if (mine) ({
                    update { it.copy(landingTemplates = it.landingTemplates.filter { x -> x.id != t.id }) }
                    toast("Template deleted")
                }) else null)
            Spacer(Modifier.height(12.dp))
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    // Fullscreen landing template preview (demo toggle + AI fill whole page).
    preview?.let { t ->
        TemplatePreviewDialog(
            title = t.name,
            subtitle = "${t.category} · Goal: ${t.goal} · " +
                t.sections.joinToString(" · ") { it.title },
            d = d, toast = toast,
            onClose = { preview = null },
            onUse = { onUse(t) },
            onUseDemo = {
                onUse(landingDemoTemplate(t))
                toast("Demo page loaded — replace the sample product, prices and claims")
            },
            aiLabel = "✦ AI fill whole page in this template",
            aiInputLabel = "Product / service + audience (e.g. Vitamin C serum for women 25-40)",
            aiInputRequired = true,
            aiPrompt = { details ->
                landingTemplatePrompt(t, details, d.activeBrand.audience, t.goal)
            },
            onAiResult = { text ->
                val parsed = parseSections(text)
                if (parsed.isEmpty()) {
                    toast("AI reply could not be read — try again"); false
                } else {
                    onUse(applyAiSections(t, parsed))
                    toast("Page filled — edit any section in the editor")
                    true
                }
            },
            goWorkspace = goWorkspace
        ) { demo ->
            LandingPreviewContent(if (demo) landingDemoTemplate(t) else t)
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo product/brand/prices filled in — " +
                    "\"Use with demo data\" opens the editor with this copy."
                else "Blank template — [placeholders] are filled in the editor or by AI.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun LandingTemplateCard(t: LandingTemplate, mine: Boolean, onUse: () -> Unit,
                                onPreview: () -> Unit,
                                onDuplicate: () -> Unit, onDelete: (() -> Unit)?) {
    val heroSec = t.sections.firstOrNull { it.key == "hero" }
    CardBox(Modifier.fillMaxWidth()) {
        // Mini preview: browser window — chrome bar, black hero with
        // lime CTA, then the template's real sections as page blocks.
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .border(1.dp, Hairline, RoundedCornerShape(16.dp))
            .clickable { onPreview() }) {
            Row(Modifier.fillMaxWidth().background(Soft)
                .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(LimeAccent))
                Spacer(Modifier.width(5.dp))
                Box(Modifier.size(8.dp).clip(CircleShape).background(Hairline))
                Spacer(Modifier.width(5.dp))
                Box(Modifier.size(8.dp).clip(CircleShape).background(Hairline))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Card)
                    .padding(horizontal = 10.dp, vertical = 3.dp)) {
                    Text("yourpage.com", color = Muted, fontSize = 10.sp, maxLines = 1)
                }
            }
            Column(Modifier.fillMaxWidth().background(Color(0xFF111111)).padding(16.dp)) {
                Text(heroSec?.headline?.ifBlank { t.name } ?: t.name, color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!heroSec?.body.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(heroSec!!.body, color = Color(0xFFD1D5DB), fontSize = 12.sp,
                        lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (!heroSec?.cta.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.clip(RoundedCornerShape(50)).background(LimeAccent)
                        .padding(horizontal = 14.dp, vertical = 6.dp)) {
                        Text(heroSec!!.cta, color = Color(0xFF111111), fontSize = 12.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
            // Section blocks: one mini block per real section (max 3 shown).
            val blocks = t.sections.filter { it.key != "hero" }.take(3)
            if (blocks.isNotEmpty()) Row(Modifier.fillMaxWidth().background(Card)
                .padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                blocks.forEach { sec ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(Soft).padding(8.dp)) {
                        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp))
                            .background(LimeAccent))
                        Spacer(Modifier.height(6.dp))
                        Text(sec.title, color = Ink, fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth(0.85f).height(4.dp)
                            .clip(RoundedCornerShape(2.dp)).background(Hairline))
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.fillMaxWidth(0.6f).height(4.dp)
                            .clip(RoundedCornerShape(2.dp)).background(Hairline))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Ink,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.clip(RoundedCornerShape(50)).background(Soft)
                .padding(horizontal = 10.dp, vertical = 5.dp)) {
                Text(if (mine) "My template" else t.category, fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold, color = Ink)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(t.sections.joinToString(" · ") { it.title }, color = Muted,
            fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            PillButton("Use template", Modifier.weight(1f)) { onUse() }
            PillButton("Preview", Modifier.weight(0.8f), dark = false) { onPreview() }
            IconButton(onClick = onDuplicate) {
                Icon(Icons.Filled.ContentCopy, "Duplicate to My templates", tint = Ink)
            }
            if (onDelete != null) IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, "Delete my template", tint = Muted)
            }
        }
    }
}

@Composable
private fun LandingEditor(initial: LandingTemplate, d: AppData,
                          update: ((AppData) -> AppData) -> Unit,
                          go: (Sub) -> Unit, goWorkspace: () -> Unit,
                          toast: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val run = rememberAiRunner(d, toast)
    var template by remember(initial.id) { mutableStateOf(initial) }
    var product by remember(initial.id) { mutableStateOf("") }
    var audience by remember(initial.id) { mutableStateOf(d.activeBrand.audience) }
    var goal by remember(initial.id) { mutableStateOf(initial.goal) }
    var saveName by remember(initial.id) { mutableStateOf(initial.name) }
    var busyWhole by remember { mutableStateOf(false) }
    var busySection by remember { mutableStateOf<String?>(null) }
    var wpSiteId by remember { mutableStateOf(d.wpSites.firstOrNull()?.id ?: "") }
    var wpBusy by remember { mutableStateOf(false) }
    val brand = d.activeBrand.name

    val saveHtml = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(landingHtml(template, product, brand).toByteArray(Charsets.UTF_8))
                }
                toast("HTML saved")
            } catch (e: Exception) { toast("Could not save HTML: ${e.message}") }
        }
    }

    fun setSection(index: Int, section: LandingSection) {
        template = template.copy(sections = template.sections.mapIndexed { i, s ->
            if (i == index) section else s })
    }

    LazyColumn(state = rememberRestoredLazyListState("landing-editor"),
        modifier = Modifier.fillMaxSize()) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to templates", tint = Ink)
                }
                Column(Modifier.weight(1f)) {
                    Text(template.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Ink)
                    Text(template.category, color = Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            FixWithAiField(product, { product = it },
                "Product / service (fills [Product])", d, toast,
                goWorkspace = goWorkspace, singleLine = false, minLines = 2,
                contextHint = "landing page product description")
            Spacer(Modifier.height(10.dp))
            Field(audience, { audience = it }, "Audience (optional)")
            SectionLabel("Goal")
            ChipRow(listOf("Get orders / bookings", "Collect leads", "WhatsApp enquiries",
                "App installs", "Event signup"), goal) { goal = it }
            Spacer(Modifier.height(14.dp))
            GenerateButton(d, busyWhole, "AI fill whole page", goWorkspace) {
                busyWhole = true
                run(landingTemplatePrompt(template, product.trim(), audience.trim(), goal), { text ->
                    val parsed = parseSections(text)
                    if (parsed.isEmpty()) toast("AI reply could not be read — try again")
                    else { template = applyAiSections(template, parsed); toast("Page filled — edit any section below") }
                }) { busyWhole = false }
            }
            SectionLabel("Sections — tap text to edit")
        }
        items(template.sections.indices.toList(), key = { template.sections[it].key + it }) { index ->
            val s = template.sections[index]
            CardBox(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                        color = Ink, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        if (index > 0) template = template.copy(sections =
                            template.sections.toMutableList().apply {
                                add(index - 1, removeAt(index)) })
                    }, enabled = index > 0) {
                        Icon(Icons.Filled.ArrowUpward, "Move section up",
                            tint = if (index > 0) Ink else Muted)
                    }
                    IconButton(onClick = {
                        if (index < template.sections.lastIndex) template = template.copy(sections =
                            template.sections.toMutableList().apply {
                                add(index + 1, removeAt(index)) })
                    }, enabled = index < template.sections.lastIndex) {
                        Icon(Icons.Filled.ArrowDownward, "Move section down",
                            tint = if (index < template.sections.lastIndex) Ink else Muted)
                    }
                    IconButton(onClick = {
                        template = template.copy(sections =
                            template.sections.filterIndexed { i, _ -> i != index })
                    }) { Icon(Icons.Filled.Delete, "Remove section", tint = Muted) }
                }
                if (s.key == "hero" || s.key == "final") {
                    FixWithAiField(s.headline,
                        { setSection(index, s.copy(headline = it)) },
                        "Headline", d, toast, goWorkspace = goWorkspace,
                        singleLine = false, minLines = 2,
                        contextHint = "landing page ${s.title} headline ${index + 1}")
                    Spacer(Modifier.height(8.dp))
                    FixWithAiField(s.body,
                        { setSection(index, s.copy(body = it)) },
                        "Sub-headline", d, toast, goWorkspace = goWorkspace,
                        singleLine = false, minLines = 2,
                        contextHint = "landing page ${s.title} sub-headline ${index + 1}")
                    Spacer(Modifier.height(8.dp))
                    Field(s.cta, { setSection(index, s.copy(cta = it)) }, "CTA button text")
                } else {
                    FixWithAiField(s.body,
                        { setSection(index, s.copy(body = it)) },
                        s.title, d, toast, goWorkspace = goWorkspace,
                        singleLine = false, minLines = 3,
                        contextHint = "landing page ${s.title} section ${index + 1}")
                }
                Spacer(Modifier.height(10.dp))
                if (aiReady(d)) {
                    PillButton(if (busySection == s.key + index) "Rewriting…" else "AI rewrite this section",
                        Modifier.fillMaxWidth(), dark = false) {
                        if (busySection == null) {
                            busySection = s.key + index
                            run(landingSectionPrompt(template, s, product.trim(), audience.trim(), goal),
                                { text ->
                                    val one = applyAiSections(template.copy(sections = listOf(s)),
                                        listOf(s.title to text))
                                    setSection(index, one.sections.first())
                                    toast("${s.title} rewritten")
                                }) { busySection = null }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        item {
            SectionLabel("Add section")
            ChipRow(listOf("Benefits", "Features", "How it works", "Testimonials",
                "Pricing", "FAQ", "Custom"), "") { label ->
                val key = when (label) {
                    "Benefits" -> "benefits"; "Features" -> "features"
                    "How it works" -> "how"; "Testimonials" -> "testimonials"
                    "Pricing" -> "pricing"; "FAQ" -> "faq"; else -> "custom"
                }
                template = template.copy(sections = template.sections +
                    LandingSection(key, label, body = ""))
            }
            SectionLabel("Export")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Copy text", Modifier.weight(1f), dark = false) {
                    clipboard.setText(AnnotatedString(landingPlainText(template, product, brand)))
                    toast("Landing page text copied")
                }
                PillButton("Save as draft", Modifier.weight(1f), dark = false) {
                    val id = newId()
                    val title = product.trim().ifBlank { template.name }
                    update { it.copy(drafts = listOf(Draft(id, "Landing page — ${title.take(50)}",
                        landingMarkdown(template, product, brand), it.activeBrandId,
                        System.currentTimeMillis())) + it.drafts) }
                    toast("Saved to Drafts")
                    go(Sub.Editor(id))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Share HTML", Modifier.weight(1f)) {
                    try {
                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                        val file = File(dir, "landing-page.html")
                        file.writeText(landingHtml(template, product, brand))
                        shareFile(context, file, "text/html", "Share landing page HTML")
                    } catch (e: Exception) { toast("Could not export HTML: ${e.message}") }
                }
                PillButton("Save HTML file", Modifier.weight(1f), dark = false) {
                    saveHtml.launch("landing-page.html")
                }
            }
            Spacer(Modifier.height(14.dp))
            if (d.wpSites.isEmpty()) {
                Text("Connect a WordPress site in Workspace → Websites to send this page as a WordPress draft.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            } else {
                Text("WordPress draft", fontWeight = FontWeight.SemiBold, color = Ink)
                Spacer(Modifier.height(8.dp))
                ChipRow(d.wpSites.map { it.name },
                    d.wpSites.firstOrNull { it.id == wpSiteId }?.name ?: "") { name ->
                    wpSiteId = d.wpSites.firstOrNull { it.name == name }?.id ?: wpSiteId
                }
                Spacer(Modifier.height(10.dp))
                PillButton(if (wpBusy) "Sending…" else "Send to WordPress as draft",
                    Modifier.fillMaxWidth(), dark = false) {
                    val site = d.wpSites.firstOrNull { it.id == wpSiteId }
                    if (site == null) toast("Pick a website first")
                    else if (!wpBusy) {
                        wpBusy = true
                        scope.launch {
                            val title = template.sections.firstOrNull { it.key == "hero" }
                                ?.headline?.let { fillLandingPlaceholders(it, product, brand) }
                                ?.ifBlank { template.name } ?: template.name
                            when (val r = WordPress.publish(site, title,
                                landingWordPressHtml(template, product, brand), "draft")) {
                                is Ai.Result.Ok -> toast("WordPress draft created on ${site.name}")
                                is Ai.Result.Err -> toast(r.message)
                            }
                            wpBusy = false
                        }
                    }
                }
            }
            SectionLabel("My templates")
            Field(saveName, { saveName = it }, "Template name")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Save as my template", Modifier.weight(1f)) {
                    val name = saveName.trim().ifBlank { template.name }
                    val saved = template.copy(id = newId(), name = name, goal = goal,
                        createdAt = System.currentTimeMillis())
                    update { it.copy(landingTemplates = listOf(saved) + it.landingTemplates) }
                    toast("Saved to My templates")
                }
                PillButton("Duplicate", Modifier.weight(1f), dark = false) {
                    val copy = template.copy(id = newId(),
                        name = template.name + " copy", goal = goal,
                        createdAt = System.currentTimeMillis())
                    update { it.copy(landingTemplates = listOf(copy) + it.landingTemplates) }
                    toast("Duplicated to My templates")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Original AI-from-scratch writer, kept as a mode inside the same tool. */
@Composable
private fun LandingAiWriter(d: AppData, update: ((AppData) -> AppData) -> Unit,
                            go: (Sub) -> Unit, goWorkspace: () -> Unit,
                            toast: (String) -> Unit) {
    var product by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("Get orders / bookings") }
    var sections by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LazyColumn(state = rememberRestoredLazyListState("landing-ai-writer"),
        modifier = Modifier.fillMaxSize()) {
        item {
            Text("Hero, benefits, how-it-works, FAQ and final CTA — ready to paste into your page builder, or save as a draft.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            FixWithAiField(product, { product = it }, "Product / service",
                d, toast, goWorkspace = goWorkspace,
                singleLine = false, minLines = 2,
                contextHint = "landing page product description (AI writer)")
            Spacer(Modifier.height(10.dp))
            Field(audience, { audience = it }, "Audience (optional)")
            SectionLabel("Goal")
            ChipRow(listOf("Get orders / bookings", "Collect leads", "WhatsApp enquiries",
                "App installs", "Event signup"), goal) { goal = it }
            Spacer(Modifier.height(14.dp))
            SectionToolBody("Full page copy in sections.", "landing", "Write landing page",
                d, update, goWorkspace, toast,
                validate = { if (product.isBlank()) "Write the product / service first" else null },
                buildPrompt = { landingPrompt(product.trim(), audience.trim(), goal) },
                onSections = { sections = it })
            if (sections.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                PillButton("Save all as draft", Modifier.fillMaxWidth()) {
                    val id = newId()
                    val body = sections.joinToString("\n\n") {
                        "## ${it.first.lowercase().replaceFirstChar { c -> c.uppercase() }}\n${it.second}"
                    }
                    update { it.copy(drafts = listOf(Draft(id,
                        "Landing page — ${product.trim().take(50)}", body,
                        it.activeBrandId, System.currentTimeMillis())) + it.drafts) }
                    toast("Saved to Drafts")
                    go(Sub.Editor(id))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
