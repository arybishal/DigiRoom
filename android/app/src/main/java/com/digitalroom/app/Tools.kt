package com.digitalroom.app

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

// =====================================================================
// v0.5.0 "Create faster" — shared AI-tool scaffold, tool registry and
// the new generator tools. Every tool uses the user's default provider /
// model / key via Ai.generateText; no fake output, honest no-key states.
// Saveable outputs go to ONE store: AppData.savedSnippets (kind field).
// =====================================================================

// ---------- Brand voice + rules context injected into AI prompts ----------
fun brandVoiceContext(d: AppData): String {
    val b = d.activeBrand
    val parts = mutableListOf<String>()
    if (b.voiceSummary.isNotBlank()) parts += "Brand voice (${b.name}): ${b.voiceSummary}"
    if (b.audience.isNotBlank()) parts += "Audience: ${b.audience}"
    if (b.toneWords.isNotBlank()) parts += "Tone words: ${b.toneWords}"
    val rules = d.rules.filter { it.enabled }
    if (rules.isNotEmpty()) parts += "Writing rules:\n" + rules.joinToString("\n") { "- ${it.text}" }
    return if (parts.isEmpty()) "" else "\n\n" + parts.joinToString("\n")
}

// ---------- Pure helpers (unit-tested) ----------
/** Parse a numbered/bulleted list, keeping multi-line items. */
fun parseListItems(text: String, max: Int = 12): List<String> {
    val items = mutableListOf<String>()
    var current: StringBuilder? = null
    for (line in text.lines()) {
        val m = Regex("^\\s*(?:\\d+[.)]|[-•*])\\s+(.*)$").find(line)
        if (m != null) {
            current?.let { items.add(it.toString().trim()) }
            current = StringBuilder(m.groupValues[1])
        } else if (current != null && line.isNotBlank()) {
            current.append("\n").append(line.trim())
        }
    }
    current?.let { items.add(it.toString().trim()) }
    val clean = items.filter { it.isNotBlank() }
    if (clean.isNotEmpty()) return clean.take(max)
    return text.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotBlank() }.take(max)
}

/** Parse "===SECTION NAME===" blocks (Repurpose / Email / Video Script). */
fun parseSections(text: String): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    var title: String? = null
    val body = StringBuilder()
    fun flush() {
        val t = title
        if (t != null && body.toString().isNotBlank()) out += t to body.toString().trim()
        body.clear()
    }
    for (line in text.lines()) {
        val m = Regex("^\\s*={2,}\\s*(.+?)\\s*={2,}\\s*$").find(line)
            ?: Regex("^\\s*#{1,3}\\s+(.+)$").find(line)
        if (m != null) { flush(); title = m.groupValues[1].trim() }
        else if (title != null) body.appendLine(line)
    }
    flush()
    return out
}

/** Add a snippet, deduped by kind+text. Newest first. */
fun addSnippet(list: List<Snippet>, s: Snippet): List<Snippet> =
    if (list.any { it.kind == s.kind && it.text.trim() == s.text.trim() }) list
    else listOf(s) + list

fun filterCaptions(list: List<SavedCaption>, query: String, category: String): List<SavedCaption> =
    list.filter { c ->
        (category == "All" || (category == "Favorites" && c.favorite) || c.category == category) &&
            (query.isBlank() || c.text.contains(query, true) ||
                c.platform.contains(query, true) || c.category.contains(query, true))
    }.sortedWith(compareByDescending<SavedCaption> { it.favorite }.thenByDescending { it.createdAt })

// ---------- Prompt builders ----------
private const val LANG_RULE =
    "Write in the same language as the user's input (if the input is Romanized Nepali, reply in Romanized Nepali). Never invent prices, discounts, statistics or fake claims."

fun repurposePrompt(source: String): String = """
    Repurpose this content into social media formats. Keep the real facts from the source only.
    Source:
    $source

    Output EXACTLY these sections, each starting with its marker line:
    ===INSTAGRAM CAROUSEL===
    5-7 slides, numbered, slide 1 is a strong hook, last slide is a call to action. Short text per slide.
    ===REEL SCRIPT===
    30-45 second spoken script with [visual] notes per line.
    ===TIKTOK HOOKS===
    5 numbered first-3-seconds hooks.
    ===X THREAD===
    5-7 numbered short posts.
    ===LINKEDIN POST===
    One professional post with line breaks and a question at the end.
    $LANG_RULE
""".trimIndent()

fun hookPrompt(topic: String, platform: String, style: String): String = """
    Write 10 scroll-stopping hooks (first line only) for a $platform post/video.
    Topic: $topic
    Style: $style
    Each hook under 12 words, all different angles (curiosity, mistake, number, question, bold claim, story).
    Numbered list 1-10 only, no explanation. $LANG_RULE
""".trimIndent()

fun replyPrompt(comment: String, tone: String, context: String): String = """
    Write 3 replies to this social media comment. Tone: $tone.
    ${if (context.isNotBlank()) "Context about the post/business: $context" else ""}
    Comment: "$comment"
    Replies should feel human, not robotic. If the comment is a complaint, be calm and offer help.
    Numbered list 1-3 only. $LANG_RULE
""".trimIndent()

fun dmPrompt(goal: String, details: String): String = """
    Write 5 ready-to-send DM scripts. Goal: $goal.
    Details: $details
    Short, friendly, one clear next step each. Use [Name] as placeholder.
    Numbered list 1-5 only. $LANG_RULE
""".trimIndent()

fun adCopyPrompt(product: String, platform: String, audience: String, offer: String): String = """
    Write 4 ad copy sets for $platform. Product/service: $product.
    Audience: ${audience.ifBlank { "general" }}. Offer: ${offer.ifBlank { "none specified" }}.
    ${if (platform == "Google Ads")
        "Each set: Headline (max 30 characters) / Headline 2 (max 30) / Description (max 90 characters)."
      else "Each set: Primary text (2 lines) / Headline (max 40 characters) / CTA button suggestion."}
    Make sets A/B-testable: different angles (benefit, pain point, curiosity, social proof style without inventing proof).
    Numbered list 1-4, label each line. $LANG_RULE
""".trimIndent()

fun emailPrompt(topic: String, goal: String, tone: String): String = """
    Write a marketing email. Topic: $topic. Goal: $goal. Tone: $tone.
    Output EXACTLY these sections:
    ===SUBJECT LINES===
    10 numbered subject lines, varied styles, no spammy ALL CAPS.
    ===EMAIL BODY===
    One complete email: greeting with [Name], short paragraphs, one clear call to action, sign-off.
    $LANG_RULE
""".trimIndent()

fun whatsappPrompt(type: String, details: String): String = """
    Write 3 WhatsApp broadcast messages. Type: $type. Details: $details.
    WhatsApp style: short lines, a few emojis, *bold* for key words, clear call to action, personal tone.
    Numbered list 1-3 only. $LANG_RULE
""".trimIndent()

fun videoScriptPrompt(topic: String, platform: String, length: String): String = """
    Write a $length video script for $platform. Topic: $topic.
    Output EXACTLY these sections:
    ===HOOK===
    First 3 seconds spoken line + on-screen text.
    ===SCENES===
    Numbered scenes: time range, what is shown [visual], what is said.
    ===CTA===
    Closing call to action + caption suggestion with 3-5 hashtags.
    $LANG_RULE
""".trimIndent()

fun voiceSummaryPrompt(samples: List<String>): String = """
    Analyse these sample posts from one brand and describe its writing voice in 4-6 short lines:
    tone, sentence length, emoji use, language mix, common phrases, how it sells/closes.
    This summary will be given to an AI so it writes in the same voice. Be specific and practical.
    Samples:
    ${samples.joinToString("\n---\n")}
""".trimIndent()

// ---------- Tool registry (Home favourites + Create catalogue + search) ----------
@Immutable
data class ToolDef(
    val id: String, val title: String, val icon: ImageVector,
    val category: String, val keywords: String,
    val sub: Sub? = null, val tab: Tab? = null
)

// Catalogue order (v0.9.2): 1) Social Media, 2) AI Tools, then all other
// categories (platforms, marketing/content, …), with Manage last. A tool
// that spans several platforms lives in "Social Media"; platform categories
// (Instagram/Facebook/TikTok) stay in the order list and appear in the
// catalogue as soon as a platform-specific tool exists — empty categories
// are hidden. Tool ids never change, so favourites/pins survive regrouping.
val TOOL_CATEGORIES = listOf(
    "Social Media", "AI Tools",
    "Instagram", "Facebook", "WhatsApp", "YouTube", "TikTok",
    "Marketing", "Content", "WordPress", "Design", "Business", "Job",
    "PDF Tools", "Calculators", "Converters", "Developer Tools", "Text Tools",
    "SEO Tools", "Nepal", "Productivity", "Manage")

val ToolRegistry: List<ToolDef> = listOf(
    // Social Media (cross-platform)
    ToolDef("caption", "Caption Gen", Icons.Filled.ChatBubble, "Social Media", "caption post instagram facebook tiktok", Sub.CaptionGen),
    ToolDef("hooks", "Hooks", Icons.Filled.Bolt, "Social Media", "hook viral first line reel tiktok shorts youtube", Sub.Hooks),
    ToolDef("hashtag", "Hashtags", Icons.Filled.Tag, "Social Media", "hashtag generator bank tags instagram tiktok", Sub.Hashtag),
    ToolDef("composer", "Social Post", Icons.Filled.Share, "Social Media", "composer schedule post accounts", Sub.Composer(null)),
    ToolDef("calendar", "Calendar", Icons.Filled.DateRange, "Social Media", "calendar schedule queue", tab = Tab.Calendar),
    ToolDef("approvals", "Approvals", Icons.Filled.CheckCircle, "Social Media", "approval review", Sub.Approvals),
    ToolDef("replies", "Replies", Icons.Filled.Reply, "Social Media", "comment reply assistant instagram facebook tiktok youtube", Sub.Replies),
    ToolDef("dm", "DM Scripts", Icons.Filled.MarkChatRead, "Social Media", "dm message sales script instagram facebook whatsapp", Sub.DmScripts),
    ToolDef("bulk", "Bulk Schedule", Icons.Filled.PlaylistAdd, "Social Media", "bulk schedule csv import queue many posts", Sub.BulkSchedule),
    ToolDef("trends", "Trends", Icons.Filled.Whatshot, "Social Media", "trend tracker viral sound format", Sub.Trends),
    // v0.9.3 platform Reposters (ReposterTools.kt) — first tools in the
    // Instagram/Facebook categories, so those sections now appear.
    ToolDef("ig-reposter", "Instagram Reposter", Icons.Filled.Repeat, "Instagram", "instagram reposter repost reel credit caption queue share", Sub.ReposterTool("ig-reposter")),
    ToolDef("fb-reposter", "Facebook Reposter", Icons.Filled.Repeat, "Facebook", "facebook reposter repost reel video credit caption queue share page", Sub.ReposterTool("fb-reposter")),
    // WordPress + Content
    ToolDef("blog", "Blog Writer", Icons.Filled.Article, "WordPress", "blog article wordpress seo website", Sub.BlogNew),
    ToolDef("repurpose", "Repurpose", Icons.Filled.Recycling, "Social Media", "repurpose carousel thread reel convert", Sub.Repurpose),
    ToolDef("video", "Video Script", Icons.Filled.Movie, "Social Media", "video reel tiktok youtube shorts script", Sub.VideoScript),
    ToolDef("email", "Email", Icons.Filled.Email, "Content", "email campaign subject newsletter", Sub.EmailWriter),
    ToolDef("plagiarism", "Plagiarism Check", Icons.Filled.FactCheck, "Content", "plagiarism checker originality duplicate similarity copy check article", Sub.PlagiarismChecker),
    ToolDef("shortener", "URL Shortener", Icons.Filled.Link, "Marketing", "url shortener short link tinyurl is.gd v.gd qr", Sub.UrlShortener),
    ToolDef("whatsapp", "WhatsApp Broadcast", Icons.Filled.Forum, "WhatsApp", "whatsapp broadcast message writer chat ai", Sub.WhatsAppWriter),
    // v0.9.3 WhatsApp category (WhatsAppTools.kt; broadcast above stays the
    // one broadcast writer — no duplicates)
    ToolDef("wa-link", "WhatsApp Link", Icons.Filled.Link, "WhatsApp", "whatsapp link generator wa.me chat link prefilled message click to chat", Sub.WhatsAppTool("wa-link")),
    ToolDef("wa-qr", "WhatsApp QR", Icons.Filled.QrCode2, "WhatsApp", "whatsapp qr code chat scan shop counter poster", Sub.WhatsAppTool("wa-qr")),
    ToolDef("wa-catalog", "Catalog Message", Icons.Filled.Storefront, "WhatsApp", "whatsapp catalog product list price message shop menu", Sub.WhatsAppTool("wa-catalog")),
    ToolDef("wa-order-form", "Order Form", Icons.Filled.ShoppingCart, "WhatsApp", "whatsapp order form link checkout buy message template", Sub.WhatsAppTool("wa-order-form")),
    ToolDef("wa-auto-reply", "Auto-reply", Icons.Filled.Reply, "WhatsApp", "whatsapp auto reply templates quick replies greeting away message business", Sub.WhatsAppTool("wa-auto-reply")),
    ToolDef("wa-status", "Status Captions", Icons.Filled.ChatBubble, "WhatsApp", "whatsapp status caption maker story offer new arrival", Sub.WhatsAppTool("wa-status")),
    ToolDef("wa-group-invite", "Group Invite", Icons.Filled.Groups, "WhatsApp", "whatsapp group invite message link join community", Sub.WhatsAppTool("wa-group-invite")),
    ToolDef("wa-payment-reminder", "Payment Reminder", Icons.Filled.Payments, "WhatsApp", "whatsapp payment reminder due amount invoice collect money", Sub.WhatsAppTool("wa-payment-reminder")),
    ToolDef("wa-appointment", "Appointment Reminder", Icons.Filled.Schedule, "WhatsApp", "whatsapp appointment reminder confirm reschedule booking salon clinic", Sub.WhatsAppTool("wa-appointment")),
    ToolDef("wa-faq", "FAQ Reply Bank", Icons.Filled.MarkChatRead, "WhatsApp", "whatsapp faq reply bank saved answers questions customer support", Sub.WhatsAppTool("wa-faq")),
    ToolDef("drafts", "Drafts", Icons.Filled.Edit, "WordPress", "draft editor write", Sub.Editor(null)),
    ToolDef("templates", "Templates", Icons.Filled.Description, "WordPress", "template article", Sub.Templates),
    ToolDef("campaign", "Campaign", Icons.Filled.Campaign, "Marketing", "campaign idea", Sub.Campaign),
    ToolDef("landing", "Landing Page", Icons.Filled.Web, "Marketing", "landing page templates copy hero sales page html wordpress", Sub.LandingPage),
    // Marketing + Business
    ToolDef("adcopy", "Ad Copy", Icons.Filled.AdsClick, "Marketing", "ads facebook instagram google headline meta", Sub.AdCopy),
    ToolDef("seo", "SEO", Icons.Filled.TrendingUp, "Marketing", "seo meta faq schema internal links search console", Sub.Seo),
    ToolDef("analytics", "Analytics", Icons.Filled.BarChart, "Marketing", "analytics stats", Sub.Analytics),
    ToolDef("keywords", "Keywords", Icons.Filled.Key, "Marketing", "keyword planner clusters intent seo", Sub.Keywords),
    ToolDef("utm", "UTM + QR", Icons.Filled.QrCode2, "Marketing", "utm link builder qr code campaign tracking", Sub.UtmLinks),
    ToolDef("competitors", "Competitors", Icons.Filled.Groups, "Marketing", "competitor tracker gap analysis", Sub.Competitors),
    ToolDef("reports", "Reports", Icons.Filled.Assessment, "Business", "client report pdf summary", Sub.Reports),
    ToolDef("invoices", "Invoices", Icons.Filled.ReceiptLong, "Business", "invoice quotation bill client payment", Sub.Invoices),
    // AI Tools (renamed from AI Studio in v0.9.1; ids unchanged) + YouTube
    ToolDef("image", "AI Image", Icons.Filled.Image, "AI Tools", "image generate poster studio batch", Sub.ImageStudio()),
    ToolDef("thumbnail", "AI YouTube Thumbnail Generator", Icons.Filled.SmartDisplay, "YouTube", "ai youtube thumbnail generator title 16:9 1280x720 video characters host product", Sub.ImageStudio("Thumbnail")),
    ToolDef("product", "Product Photo", Icons.Filled.PhotoCamera, "AI Tools", "product photo enhancer poster background", Sub.ImageStudio("Product")),
    ToolDef("arena", "Model Arena", Icons.Filled.Compare, "AI Tools", "model arena compare gemini openai groq", Sub.Arena),
    ToolDef("voice", "Voice", Icons.Filled.Mic, "Content", "voice note speech transcript caption blog", Sub.Voice),
    ToolDef("fashion", "Fashion", Icons.Filled.Checkroom, "AI Tools", "fashion try on garment", Sub.Fashion),
    ToolDef("prompts", "Prompts", Icons.Filled.Psychology, "AI Tools", "prompt library ai", Sub.PromptLibrary),
    ToolDef("bgremover", "BG Remover", Icons.Filled.ContentCut, "AI Tools", "background remover transparent cutout photo erase bg", Sub.BgRemover),
    // v0.9.1 AI Tools (AiTools.kt): prompt/script/persona makers
    *AiToolsRegistry.toTypedArray(),
    // v0.9.1 Design makers + extra tools (DesignMakers.kt / ExtraTools091.kt)
    *DesignToolsRegistry.toTypedArray(),
    *Extra091Registry.toTypedArray(),
    // PDF Tools (on-device, PdfBox-Android)
    ToolDef("pdf-editor", "PDF Editor", Icons.Filled.PictureAsPdf, "PDF Tools", "pdf editor edit text annotate highlight draw sign cover image", Sub.PdfTool("editor")),
    ToolDef("pdf-merge", "Merge PDF", Icons.Filled.CallMerge, "PDF Tools", "pdf merge combine join", Sub.PdfTool("merge")),
    ToolDef("pdf-split", "Split PDF", Icons.Filled.CallSplit, "PDF Tools", "pdf split pages separate", Sub.PdfTool("split")),
    ToolDef("pdf-extract", "Extract Pages", Icons.Filled.ContentCut, "PDF Tools", "pdf extract pages select", Sub.PdfTool("extract")),
    ToolDef("pdf-delete", "Delete Pages", Icons.Filled.DeleteSweep, "PDF Tools", "pdf delete remove pages", Sub.PdfTool("delete")),
    ToolDef("pdf-rotate", "Rotate PDF", Icons.Filled.RotateRight, "PDF Tools", "pdf rotate pages orientation", Sub.PdfTool("rotate")),
    ToolDef("pdf-reorder", "Reorder Pages", Icons.Filled.SwapVert, "PDF Tools", "pdf reorder arrange pages order", Sub.PdfTool("reorder")),
    ToolDef("pdf-images", "Images to PDF", Icons.Filled.Image, "PDF Tools", "images photos jpg png to pdf convert", Sub.PdfTool("images2pdf")),
    ToolDef("pdf-to-images", "PDF to Images", Icons.Filled.PhotoLibrary, "PDF Tools", "pdf to images jpg png convert pages", Sub.PdfTool("pdf2images")),
    ToolDef("pdf-compress", "Compress PDF", Icons.Filled.Compress, "PDF Tools", "pdf compress reduce size smaller", Sub.PdfTool("compress")),
    ToolDef("pdf-numbers", "Page Numbers", Icons.Filled.FormatListNumbered, "PDF Tools", "pdf page numbers numbering footer", Sub.PdfTool("numbers")),
    ToolDef("pdf-watermark", "Watermark", Icons.Filled.BrandingWatermark, "PDF Tools", "pdf watermark text stamp", Sub.PdfTool("watermark")),
    ToolDef("pdf-info", "PDF Viewer", Icons.Filled.PictureAsPdf, "PDF Tools", "pdf viewer info preview pages metadata", Sub.PdfTool("info")),
    ToolDef("pdf-protect", "Protect PDF", Icons.Filled.Lock, "PDF Tools", "pdf protect password encrypt lock", Sub.PdfTool("protect")),
    ToolDef("pdf-unlock", "Unlock PDF", Icons.Filled.LockOpen, "PDF Tools", "pdf unlock remove password decrypt", Sub.PdfTool("unlock")),
    ToolDef("pdf-esign", "eSign PDF", Icons.Filled.Draw, "PDF Tools", "esign sign pdf signature draw type", Sub.PdfTool("esign")),
    ToolDef("pdf-pdf2word", "PDF to Word", Icons.Filled.Description, "PDF Tools", "pdf to word docx convert text extract", Sub.PdfTool("pdf2word")),
    ToolDef("pdf-word2pdf", "Word to PDF", Icons.Filled.PictureAsPdf, "PDF Tools", "word docx txt to pdf convert", Sub.PdfTool("word2pdf")),
    ToolDef("pdf-mergefiles", "Merge Files to PDF", Icons.Filled.CallMerge, "PDF Tools", "merge files images txt docx pdf combine", Sub.PdfTool("mergefiles")),
    // Document generators / Nepal / template library (change #17)
    *DocSuiteTools.toTypedArray(),
    // Job
    ToolDef("cv", "CV Maker", Icons.Filled.Description, "Job", "cv resume maker ats templates europass europe cefr photo job application biodata", Sub.CvMaker),
    ToolDef("cover", "Cover Letter", Icons.Filled.Email, "Job", "cover letter maker job application apply", Sub.CoverLetter),
    ToolDef("interview", "Interview Prep", Icons.Filled.Forum, "Job", "interview prep questions answers practice hr round", Sub.InterviewPrep),
    ToolDef("job-tracker", "Job Tracker", Icons.Filled.PlaylistAdd, "Job", "job application tracker applied status follow up pipeline", Sub.JobTracker),
    ToolDef("linkedin", "LinkedIn Profile", Icons.Filled.Business, "Job", "linkedin headline summary about profile generator", Sub.LinkedIn),
    ToolDef("resignation", "Resignation", Icons.Filled.Email, "Job", "resignation letter maker quit job notice template", Sub.Resignation),
    ToolDef("salary", "Salary & Offers", Icons.Filled.Payments, "Job", "salary negotiation offer comparison counter offer raise script", Sub.Salary),
    ToolDef("notice-period", "Notice Period", Icons.Filled.CalendarMonth, "Job", "notice period calculator last working day buyout resignation date", Sub.NoticePeriod),
    ToolDef("experience", "Experience Calc", Icons.Filled.Schedule, "Job", "experience calculator total years months work history gap", Sub.Experience),
    // Calculators / Converters / Developer / Text / SEO extra (Change #11,
    // generated from Calculators.kt definitions — one entry per tool)
    *AllCalcTools.map { c ->
        ToolDef(c.id, c.title, c.icon, c.category, c.keywords, Sub.CalcTool(c.id))
    }.toTypedArray(),
    // Change #18: Marketing/Social/Job/Productivity tools
    *Change18Tools.toTypedArray(),
    // Manage
    ToolDef("brands", "Brands", Icons.Filled.Business, "Manage", "brand voice audience", Sub.Brands),
    ToolDef("rules", "Writing Rules", Icons.Filled.Rule, "Manage", "rules writing expert blog", Sub.Rules),
    ToolDef("websites", "Websites", Icons.Filled.Language, "WordPress", "wordpress website", Sub.Websites),
    ToolDef("assets", "Assets", Icons.Filled.PhotoLibrary, "Manage", "assets media images", tab = Tab.Assets),
    ToolDef("automation", "Automation", Icons.Filled.AutoMode, "Manage", "automation workflow", Sub.Automation),
    ToolDef("workspace", "Workspace", Icons.Filled.Person, "Manage", "settings api key backup update", tab = Tab.Workspace)
)

val DEFAULT_PINNED = listOf("caption", "hooks", "hashtag", "blog", "repurpose", "composer", "adcopy", "prompts")

private val toolRegistryById: Map<String, ToolDef> by lazy {
    ToolRegistry.associateBy { it.id }
}
fun toolById(id: String): ToolDef? = toolRegistryById[id]

// ---------- Favourite tools (ONE source of truth: AppData.pinnedTools) ----------
// The heart at the top of every tool screen, long-press pinning in the
// Create catalogue and the Home "Favourite tools" section all read/write
// this same list — there is no second favourites system.
enum class FavouriteToggle { Added, Removed }

/**
 * Toggle [id] in the favourites list. Favourites are unlimited (v0.9.2 —
 * the old max-8 cap is gone); Home shows all of them in its scrollable list.
 */
fun toggleFavouriteTool(pinned: List<String>, id: String): Pair<List<String>, FavouriteToggle> {
    val cur = pinned.distinct()
    return if (id in cur) (cur - id) to FavouriteToggle.Removed
    else (cur + id) to FavouriteToggle.Added
}

/** All favourited tools in the user's order; unknown ids dropped. */
fun favouriteTools(pinned: List<String>): List<ToolDef> =
    pinned.distinct().mapNotNull { toolById(it) }

// ---------- Shared scaffold ----------
/** Runs generateText with the default provider; returns text or throws message via callback. */
@Composable
fun rememberAiRunner(d: AppData, toast: (String) -> Unit):
        (String, (String) -> Unit, () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(d, toast) { { prompt, onOk, onDone ->
        val provider = d.defaultTextProvider
        scope.launch {
            when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                    d.selectedModels[provider] ?: "", prompt + brandVoiceContext(d))) {
                is Ai.Result.Ok -> onOk(r.value)
                is Ai.Result.Err -> toast(r.message)
            }
            onDone()
        }
    } }
}

@Composable
fun NoKeyCard(d: AppData, goWorkspace: () -> Unit) {
    val provider = d.defaultTextProvider
    CardBox(Modifier.fillMaxWidth()) {
        Text(loc("AI not connected yet"), fontWeight = FontWeight.SemiBold, color = Ink)
        Text("Add your $provider API key and pick a model in Workspace → AI providers, then come back. " +
            "Generation uses your own key — nothing is faked.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        PillButton("Go to Workspace", Modifier.fillMaxWidth()) { goWorkspace() }
    }
}

fun aiReady(d: AppData): Boolean =
    !d.apiKeys[d.defaultTextProvider].isNullOrBlank() &&
        !d.selectedModels[d.defaultTextProvider].isNullOrBlank()

@Composable
fun GenerateButton(d: AppData, busy: Boolean, label: String, goWorkspace: () -> Unit, onClick: () -> Unit) {
    if (!aiReady(d)) NoKeyCard(d, goWorkspace)
    else PillButton(if (busy) "Generating…" else label, Modifier.fillMaxWidth()) {
        if (!busy) onClick()
    }
    if (busy) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(color = Ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Asking ${d.defaultTextProvider} · ${d.selectedModels[d.defaultTextProvider] ?: ""}…",
                color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { Chip(it, selected == it) { onSelect(it) } }
    }
}

/** One result card with Copy (auto-saves snippet) / Save / optional Use. */
@Composable
fun ResultCard(
    text: String, kind: String, titlePrefix: String,
    update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit,
    onUse: ((String) -> Unit)? = null, useLabel: String = "Use in Composer"
) {
    val clipboard = LocalClipboardManager.current
    fun save() {
        update { data -> data.copy(savedSnippets = addSnippet(data.savedSnippets,
            Snippet(newId(), kind, titlePrefix, text.trim(), data.activeBrandId,
                System.currentTimeMillis()))) }
    }
    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = Ink)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Copy", Modifier.weight(1f)) {
                clipboard.setText(AnnotatedString(text)); save(); toast("Copied & saved")
            }
            PillButton("Save", Modifier.weight(1f), dark = false) {
                save(); toast("Saved")
            }
            if (onUse != null) PillButton(useLabel, Modifier.weight(1f), dark = false) { onUse(text) }
        }
    }
}

/** Result cards inside a Column (non-lazy callers). */
@Composable
fun ResultCards(
    results: List<String>, kind: String, titlePrefix: String,
    d: AppData, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit,
    onUse: ((String) -> Unit)? = null, useLabel: String = "Use in Composer"
) {
    results.forEach { text ->
        ResultCard(text, kind, titlePrefix, update, toast, onUse, useLabel)
    }
}

/** Result cards as keyed lazy items (virtualised, scroll-anchored). */
fun LazyListScope.resultCardItems(
    results: List<String>, kind: String, titlePrefix: String,
    update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit,
    onUse: ((String) -> Unit)? = null, useLabel: String = "Use in Composer"
) {
    itemsIndexed(results, key = { i, _ -> "result-$kind-$i" },
        contentType = { _, _ -> "result-card" }) { _, text ->
        ResultCard(text, kind, titlePrefix, update, toast, onUse, useLabel)
    }
}

/** One saved snippet card. */
@Composable
fun SavedSnippetCard(
    s: Snippet, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit,
    onUse: ((String) -> Unit)? = null, useLabel: String = "Use in Composer"
) {
    val clipboard = LocalClipboardManager.current
    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text(s.text, fontSize = 14.sp, lineHeight = 20.sp, color = Ink, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                update { it.copy(savedSnippets = it.savedSnippets.map { x ->
                    if (x.id == s.id) x.copy(favorite = !x.favorite) else x }) }
            }) {
                Icon(if (s.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    "Favorite", tint = if (s.favorite) Green else Muted)
            }
        }
        Text(fmtDateTime(s.createdAt), color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Copy", Modifier.weight(1f), dark = false) {
                clipboard.setText(AnnotatedString(s.text)); toast("Copied") }
            if (onUse != null) PillButton(useLabel, Modifier.weight(1f)) { onUse(s.text) }
            IconButton(onClick = {
                update { it.copy(savedSnippets = it.savedSnippets.filter { x -> x.id != s.id }) }
                toast("Deleted")
            }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
        }
    }
}

/** Saved snippets of one kind, newest first (Column callers). */
@Composable
fun SavedSnippets(
    kind: String, d: AppData, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit,
    onUse: ((String) -> Unit)? = null, useLabel: String = "Use in Composer"
) {
    val mine = remember(d.savedSnippets, kind) { d.savedSnippets.filter { it.kind == kind } }
    SectionLabel("Saved")
    if (mine.isEmpty()) {
        Text("Nothing saved yet — copying a result saves it here automatically.",
            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
    mine.forEach { s -> SavedSnippetCard(s, update, toast, onUse, useLabel) }
}

/** Saved snippets as keyed lazy items, incl. the "Saved" header. */
fun LazyListScope.savedSnippetItems(
    kind: String, d: AppData, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit,
    onUse: ((String) -> Unit)? = null, useLabel: String = "Use in Composer"
) {
    val mine = d.savedSnippets.filter { it.kind == kind }
    item(key = "saved-header-$kind", contentType = "section") {
        SectionLabel("Saved")
        if (mine.isEmpty()) {
            Text("Nothing saved yet — copying a result saves it here automatically.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
    items(mine, key = { it.id }, contentType = { "saved-snippet" }) { s ->
        SavedSnippetCard(s, update, toast, onUse, useLabel)
    }
}

/** Generic list-output tool screen: fields supplied by caller via [inputs]. */
@Composable
fun ListToolScreen(
    title: String, intro: String, kind: String, generateLabel: String,
    d: AppData, update: ((AppData) -> AppData) -> Unit,
    back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit,
    validate: () -> String?, buildPrompt: () -> String,
    onUse: ((String) -> Unit)? = null, useLabel: String = "Use in Composer",
    inputs: @Composable ColumnScope.() -> Unit
) {
    // Restored (not plain remember): leaving for Composer and coming back
    // must find the same results, else the list shrinks and the restored
    // scroll offset clamps/jumps.
    var results by rememberRestoredValue("tool-list-results-$title", emptyList<String>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    Screen(title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("tool-list-$title")) {
            item(key = "tool-list-header-$title", contentType = "header") {
                Text(loc(intro), color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                inputs()
                Spacer(Modifier.height(14.dp))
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
            }
            resultCardItems(results, kind, title, update, toast, onUse, useLabel)
            savedSnippetItems(kind, d, update, toast, onUse, useLabel)
            item(key = "tool-list-bottom-$title", contentType = "spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- New tool screens ----------
@Composable
fun HooksScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit,
                back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var topic by rememberRestoredValue("hooks-topic", "")
    var platform by rememberRestoredValue("hooks-platform", "Instagram")
    var style by rememberRestoredValue("hooks-style", "Curiosity")
    ListToolScreen("Hook Generator", "10 scroll-stopping first lines for your post or video.",
        "hook", "Generate 10 hooks", d, update, back, goWorkspace, toast,
        validate = { if (topic.isBlank()) "Write the topic first" else null },
        buildPrompt = { hookPrompt(topic.trim(), platform, style) },
        onUse = { go(Sub.Composer(null, it)) }) {
        Field(topic, { topic = it }, "Topic / product", singleLine = false, minLines = 2)
        SectionLabel("Platform")
        ChipRow(SOCIAL_PLATFORMS + "General", platform) { platform = it }
        SectionLabel("Style")
        ChipRow(listOf("Curiosity", "Mistake", "Number list", "Question", "Bold claim", "Story"), style) { style = it }
    }
}

@Composable
fun RepliesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                  back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var comment by rememberRestoredValue("replies-comment", "")
    var context by rememberRestoredValue("replies-context", "")
    var tone by rememberRestoredValue("replies-tone", "Friendly")
    ListToolScreen("Comment Replies", "Paste a comment — get 3 human-sounding replies in your brand voice.",
        "reply", "Generate replies", d, update, back, goWorkspace, toast,
        validate = { if (comment.isBlank()) "Paste the comment first" else null },
        buildPrompt = { replyPrompt(comment.trim(), tone, context.trim()) }) {
        Field(comment, { comment = it }, "The comment", singleLine = false, minLines = 3)
        Spacer(Modifier.height(10.dp))
        Field(context, { context = it }, "Context (optional: post / business)", singleLine = false, minLines = 2)
        SectionLabel("Tone")
        ChipRow(listOf("Friendly", "Professional", "Funny", "Calm (complaint)", "Sales"), tone) { tone = it }
    }
}

@Composable
fun DmScriptsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                    back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var details by rememberRestoredValue("dm-details", "")
    var goal by rememberRestoredValue("dm-goal", "Sell a product")
    ListToolScreen("DM Scripts", "Ready-to-send direct message scripts for sales, support and follow-ups.",
        "dm", "Generate scripts", d, update, back, goWorkspace, toast,
        validate = { if (details.isBlank()) "Add product / situation details first" else null },
        buildPrompt = { dmPrompt(goal, details.trim()) }) {
        Field(details, { details = it }, "Product / situation details", singleLine = false, minLines = 3)
        SectionLabel("Goal")
        ChipRow(listOf("Sell a product", "Follow-up", "Answer price question", "Support / complaint",
            "Book a call", "Thank a customer"), goal) { goal = it }
    }
}

@Composable
fun AdCopyScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                 back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var product by rememberRestoredValue("adcopy-product", "")
    var audience by rememberRestoredValue("adcopy-audience", "")
    var offer by rememberRestoredValue("adcopy-offer", "")
    var platform by rememberRestoredValue("adcopy-platform", "Facebook Ads")
    ListToolScreen("Ad Copy Generator", "4 A/B-testable ad sets with platform character limits in mind.",
        "ad", "Generate ad sets", d, update, back, goWorkspace, toast,
        validate = { if (product.isBlank()) "Write the product / service first" else null },
        buildPrompt = { adCopyPrompt(product.trim(), platform, audience.trim(), offer.trim()) }) {
        Field(product, { product = it }, "Product / service", singleLine = false, minLines = 2)
        Spacer(Modifier.height(10.dp))
        Field(audience, { audience = it }, "Audience (optional)")
        Spacer(Modifier.height(10.dp))
        Field(offer, { offer = it }, "Offer (optional, real offers only)")
        SectionLabel("Platform")
        ChipRow(listOf("Facebook Ads", "Google Ads", "TikTok Ads", "Instagram Ads"), platform) { platform = it }
    }
}

@Composable
fun WhatsAppWriterScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                         back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var details by rememberRestoredValue("whatsapp-details", "")
    var type by rememberRestoredValue("whatsapp-type", "Offer")
    val context = LocalContext.current
    ListToolScreen("WhatsApp Broadcast", "Broadcast-ready messages with WhatsApp formatting. Copy or share straight to WhatsApp.",
        "whatsapp", "Generate messages", d, update, back, goWorkspace, toast,
        validate = { if (details.isBlank()) "Add the details first" else null },
        buildPrompt = { whatsappPrompt(type, details.trim()) },
        onUse = { text ->
            val intent = Intent(Intent.ACTION_SEND).apply {
                this.type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
                setPackage("com.whatsapp")
            }
            try { context.startActivity(intent) }
            catch (_: Exception) {
                context.startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        this.type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }, "Share"))
            }
        }, useLabel = "Share") {
        Field(details, { details = it }, "Details (product, price, date…)", singleLine = false, minLines = 3)
        SectionLabel("Type")
        ChipRow(listOf("Offer", "New arrival", "Announcement", "Reminder", "Festival greeting"), type) { type = it }
    }
}

/** Section-output tool (Repurpose / Email / Video Script). */
@Composable
fun SectionToolScreen(
    title: String, intro: String, kind: String, generateLabel: String,
    d: AppData, update: ((AppData) -> AppData) -> Unit,
    back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit,
    validate: () -> String?, buildPrompt: () -> String,
    onUse: ((String) -> Unit)? = null,
    inputs: @Composable ColumnScope.() -> Unit
) {
    var sections by rememberRestoredValue(
        "tool-section-results-$title", emptyList<Pair<String, String>>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    Screen(title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("tool-section-$title")) {
            item(key = "tool-section-header-$title", contentType = "header") {
                Text(loc(intro), color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                inputs()
                Spacer(Modifier.height(14.dp))
                GenerateButton(d, busy, generateLabel, goWorkspace) {
                    val err = validate()
                    if (err != null) { toast(err); return@GenerateButton }
                    busy = true
                    run(buildPrompt(), { text ->
                        sections = parseSections(text)
                        if (sections.isEmpty()) sections = listOf("Result" to text)
                    }) { busy = false }
                }
            }
            itemsIndexed(sections, key = { i, (name, _) -> "section-$i-$name" },
                contentType = { _, _ -> "result-section" }) { _, (name, body) ->
                SectionLabel(name.lowercase().replaceFirstChar { it.uppercase() })
                ResultCard(body, kind, "$title · $name", update, toast, onUse)
            }
            savedSnippetItems(kind, d, update, toast, onUse)
            item(key = "tool-section-bottom-$title", contentType = "spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun RepurposeScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit,
                    back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var source by rememberRestoredValue("repurpose-source", "")
    SectionToolScreen("Repurpose Engine",
        "One blog post or idea → Instagram carousel, Reel script, TikTok hooks, X thread and LinkedIn post.",
        "repurpose", "Repurpose it", d, update, back, goWorkspace, toast,
        validate = { if (source.isBlank()) "Paste content or pick a draft first" else null },
        buildPrompt = { repurposePrompt(source.trim()) },
        onUse = { go(Sub.Composer(null, it)) }) {
        if (d.drafts.isNotEmpty()) {
            SectionLabel("Use a draft")
            ChipRow(d.drafts.take(8).map { it.title.ifBlank { "Untitled" } }, "") { title ->
                d.drafts.firstOrNull { it.title.ifBlank { "Untitled" } == title }?.let {
                    source = (it.title + "\n\n" + it.body).trim()
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Field(source, { source = it }, "Source content", singleLine = false, minLines = 6)
    }
}

@Composable
fun EmailWriterScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                      back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var topic by rememberRestoredValue("email-topic", "")
    var goal by rememberRestoredValue("email-goal", "Sell")
    var tone by rememberRestoredValue("email-tone", "Friendly")
    SectionToolScreen("Email Campaign", "10 subject lines + a complete email body.",
        "email", "Write email", d, update, back, goWorkspace, toast,
        validate = { if (topic.isBlank()) "Write the topic / product first" else null },
        buildPrompt = { emailPrompt(topic.trim(), goal, tone) }) {
        Field(topic, { topic = it }, "Topic / product", singleLine = false, minLines = 2)
        SectionLabel("Goal")
        ChipRow(listOf("Sell", "Announce", "Educate", "Win back", "Welcome"), goal) { goal = it }
        SectionLabel("Tone")
        ChipRow(listOf("Friendly", "Professional", "Urgent", "Story"), tone) { tone = it }
    }
}

@Composable
fun VideoScriptScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit,
                      back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var topic by rememberRestoredValue("video-topic", "")
    var platform by rememberRestoredValue("video-platform", "TikTok")
    var length by rememberRestoredValue("video-length", "30 seconds")
    SectionToolScreen("Video Script", "Hook, scene-by-scene script and CTA for short video.",
        "script", "Write script", d, update, back, goWorkspace, toast,
        validate = { if (topic.isBlank()) "Write the video topic first" else null },
        buildPrompt = { videoScriptPrompt(topic.trim(), platform, length) },
        onUse = { go(Sub.Composer(null, it)) }) {
        Field(topic, { topic = it }, "Video topic", singleLine = false, minLines = 2)
        SectionLabel("Platform")
        ChipRow(listOf("TikTok", "Instagram Reels", "YouTube Shorts", "YouTube"), platform) { platform = it }
        SectionLabel("Length")
        ChipRow(listOf("15 seconds", "30 seconds", "60 seconds", "3 minutes"), length) { length = it }
    }
}

// ---------- Prompt Library ----------
val STARTER_PROMPTS = listOf(
    PromptItem("starter-1", "Viral caption formula", "Social",
        "Write a caption using this formula: bold hook line, 2 short value lines, one question to the audience, call to action. Topic: [topic]"),
    PromptItem("starter-2", "Product benefit angles", "Marketing",
        "List 7 different benefit angles for [product] for [audience]. For each: the pain point, the benefit, and a one-line ad headline."),
    PromptItem("starter-3", "Content ideas for a week", "Social",
        "Give me 7 content ideas for [niche] for one week: mix of educational, entertaining, story and sales posts. Each with a hook."),
    PromptItem("starter-4", "SEO blog outline", "Content",
        "Create an SEO blog outline for keyword [keyword]: H1, intro hook, H2/H3 sections, FAQ questions people actually ask, internal link ideas."),
    PromptItem("starter-5", "Objection handling", "Sales",
        "A customer said: [objection]. Write 3 calm replies that acknowledge, reframe value, and offer a next step without sounding pushy."),
    PromptItem("starter-6", "Rewrite simpler", "Writing",
        "Rewrite this in simple, clear language a 12-year-old understands. Keep the meaning, cut fluff: [text]"),
    PromptItem("starter-7", "Offer stack", "Marketing",
        "Turn [product] into an irresistible offer: core promise, bonuses, guarantee idea, urgency without fake scarcity, price framing."),
    PromptItem("starter-8", "Competitor teardown", "Marketing",
        "Analyse this competitor post/ad: what hook, angle, proof and CTA does it use? How can I do it better for [my brand]? [paste competitor content]")
)

@Composable
fun PromptLibraryScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                        back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    var query by rememberRestoredValue("prompt-library-query", "")
    var category by rememberRestoredValue("prompt-library-category", "All")
    var showAdd by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<String?>(null) }
    var pTitle by remember { mutableStateOf("") }
    var pCategory by remember { mutableStateOf("Social") }
    var pText by remember { mutableStateOf("") }
    var runFor by remember { mutableStateOf<PromptItem?>(null) }
    var runInput by remember { mutableStateOf("") }
    var runResult by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val categories = remember(d.prompts) {
        listOf("All", "Favorites") +
            (STARTER_PROMPTS + d.prompts).map { it.category }.distinct()
    }
    val myPromptIds = remember(d.prompts) { d.prompts.mapTo(HashSet()) { it.id } }
    val all = remember(d.prompts, category, query) {
        (d.prompts + STARTER_PROMPTS).filter { p ->
            (category == "All" || (category == "Favorites" && p.favorite) || p.category == category) &&
                (query.isBlank() || p.title.contains(query, true) || p.text.contains(query, true))
        }.sortedWith(compareByDescending<PromptItem> { it.favorite }.thenByDescending { it.createdAt })
    }

    Screen("Prompt Library", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("prompt-library")) {
            item(key = "prompt-library-header", contentType = "header") {
                Text("Your best AI prompts in one place. Copy, or tap Run to use one with your model right here.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Field(query, { query = it }, "Search prompts")
                Spacer(Modifier.height(10.dp))
                ChipRow(categories, category) { category = it }
                Spacer(Modifier.height(12.dp))
                PillButton("+ Add prompt", Modifier.fillMaxWidth()) {
                    editId = null; pTitle = ""; pText = ""; pCategory = "Social"; showAdd = true
                }
                Spacer(Modifier.height(6.dp))
            }
            items(all, key = { it.id }, contentType = { "prompt" }) { p ->
                val mine = p.id in myPromptIds
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(p.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                            Text(p.category + if (mine) "" else " · starter", color = Muted, fontSize = 12.sp)
                        }
                        if (mine) IconButton(onClick = {
                            update { it.copy(prompts = it.prompts.map { x ->
                                if (x.id == p.id) x.copy(favorite = !x.favorite) else x }) }
                        }) {
                            Icon(if (p.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                "Favorite", tint = if (p.favorite) Green else Muted)
                        }
                    }
                    Text(p.text, fontSize = 13.sp, lineHeight = 18.sp, color = Muted,
                        modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Run", Modifier.weight(1f)) {
                            runFor = p; runInput = ""; runResult = ""
                        }
                        PillButton("Copy", Modifier.weight(1f), dark = false) {
                            clipboard.setText(AnnotatedString(p.text)); toast("Prompt copied") }
                        if (mine) {
                            PillButton("Edit", Modifier.weight(1f), dark = false) {
                                editId = p.id; pTitle = p.title; pCategory = p.category
                                pText = p.text; showAdd = true
                            }
                            IconButton(onClick = {
                                update { it.copy(prompts = it.prompts.filter { x -> x.id != p.id }) }
                                toast("Deleted")
                            }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                        }
                    }
                }
            }
            item(key = "prompt-library-bottom", contentType = "spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (showAdd) {
        AlertDialog(onDismissRequest = { showAdd = false }, containerColor = Card,
            title = { Text(if (editId == null) "Add prompt" else "Edit prompt", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Field(pTitle, { pTitle = it }, "Title")
                    Spacer(Modifier.height(10.dp))
                    Field(pCategory, { pCategory = it }, "Category")
                    Spacer(Modifier.height(10.dp))
                    Field(pText, { pText = it }, "Prompt text — use [brackets] for blanks",
                        singleLine = false, minLines = 4)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pTitle.isBlank() || pText.isBlank()) { toast("Title and prompt needed"); return@TextButton }
                    if (editId == null) update { it.copy(prompts = listOf(
                        PromptItem(newId(), pTitle.trim(), pCategory.trim().ifBlank { "General" },
                            pText.trim(), false, System.currentTimeMillis())) + it.prompts) }
                    else update { it.copy(prompts = it.prompts.map { x ->
                        if (x.id == editId) x.copy(title = pTitle.trim(),
                            category = pCategory.trim().ifBlank { "General" }, text = pText.trim()) else x }) }
                    showAdd = false; toast("Prompt saved")
                }) { Text("Save", color = Ink, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel", color = Muted) } })
    }
    runFor?.let { p ->
        AlertDialog(onDismissRequest = { runFor = null }, containerColor = Card,
            title = { Text(p.title, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(Modifier.heightIn(max = 460.dp)) {
                    Text(p.text, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(10.dp))
                    Field(runInput, { runInput = it }, "Fill the blanks / add your input",
                        singleLine = false, minLines = 3)
                    if (runResult.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(runResult, color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            },
            confirmButton = {
                if (runResult.isBlank()) PillButton(if (busy) "Running…" else "Run with AI") {
                    if (!aiReady(d)) { runFor = null; goWorkspace(); return@PillButton }
                    if (!busy) {
                        busy = true
                        run(p.text + "\n\nUser input: " + runInput, { runResult = it }) { busy = false }
                    }
                } else PillButton("Copy result") {
                    clipboard.setText(AnnotatedString(runResult)); toast("Copied")
                }
            },
            dismissButton = { TextButton(onClick = { runFor = null }) { Text("Close", color = Muted) } })
    }
}
