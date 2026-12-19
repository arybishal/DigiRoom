package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

// =====================================================================
// Shared fullscreen template preview (Task D): every template system
// (CV, Cover Letter, Landing, Invoice, Doc generators, Template
// Library, Job samples) opens this dialog on tap.
//  - Close (X) button, title + subtitle
//  - "Demo data" toggle: caller renders demo-filled vs blank template
//  - "Use this template" (+ optional "Use with demo data" autofill)
//  - Optional AI fill of the WHOLE template via the user's default
//    provider/key/model (same pattern as rememberJobAiRunner /
//    rememberAiRunner). Honest no-key state — nothing is faked.
// White/black minimal UI, matching the rest of the app.
// =====================================================================

/**
 * Fullscreen template preview.
 *
 * [content] receives the Demo-data toggle state (true = filled with
 * realistic sample data, false = blank template) and renders the page.
 *
 * The dialog closes itself before [onUse] / [onUseDemo] run, and after
 * a successful AI fill when [onAiResult] returns true (return false to
 * keep the preview open, e.g. when the AI reply could not be parsed).
 *
 * AI fill: pass [aiLabel] + [aiPrompt] + [onAiResult]. [aiPrompt]
 * receives the optional input text ([aiInputLabel] field; "" when no
 * input field is shown). When [d] is null or no key/model is saved for
 * the default provider, an honest explanation is shown instead of a
 * button ([aiUnavailableNote] overrides the wording, e.g. when the
 * caller cannot supply [d] at all).
 */
@Composable
fun TemplatePreviewDialog(
    title: String,
    subtitle: String,
    d: AppData?,
    toast: (String) -> Unit,
    onClose: () -> Unit,
    onUse: () -> Unit,
    useLabel: String = "Use this template",
    onUseDemo: (() -> Unit)? = null,
    aiLabel: String? = null,
    aiInputLabel: String? = null,
    aiInputRequired: Boolean = false,
    aiPrompt: ((String) -> String)? = null,
    onAiResult: ((String) -> Boolean)? = null,
    aiUnavailableNote: String? = null,
    goWorkspace: (() -> Unit)? = null,
    content: @Composable (demo: Boolean) -> Unit
) {
    var demo by remember(title) { mutableStateOf(true) }
    var aiInput by remember(title) { mutableStateOf("") }
    var aiBusy by remember(title) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Card) {
            Column(Modifier.fillMaxSize()) {
                // Header: title/subtitle + X close
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp,
                    top = 16.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                            color = Ink, lineHeight = 25.sp)
                        if (subtitle.isNotBlank()) Text(subtitle, color = Muted,
                            fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    IconButton(onClick = onClose) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Soft),
                            Alignment.Center) {
                            Icon(Icons.Filled.Close, "Close preview", tint = Ink,
                                modifier = Modifier.size(19.dp))
                        }
                    }
                }
                // Demo data toggle
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Demo data", fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp, color = Ink)
                        Text(if (demo) "Showing the template filled with sample data"
                            else "Showing the blank template",
                            color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = demo, onCheckedChange = { demo = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Ink,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Hairline,
                            uncheckedBorderColor = Hairline))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                // Preview body
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(20.dp)) {
                    content(demo)
                    Spacer(Modifier.height(12.dp))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                // Actions: AI fill (optional) + Use
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp,
                    vertical = 14.dp)) {
                    if (aiLabel != null && aiPrompt != null && onAiResult != null) {
                        if (d == null || !aiReady(d)) {
                            Text(aiUnavailableNote
                                ?: ("AI fill needs your ${d?.defaultTextProvider ?: "AI"} " +
                                    "API key + model — add them in Workspace → AI providers. " +
                                    "Generation uses your own key; nothing is faked."),
                                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                            if (goWorkspace != null && d != null) {
                                Spacer(Modifier.height(8.dp))
                                PillButton("Go to Workspace", Modifier.fillMaxWidth(),
                                    dark = false) { onClose(); goWorkspace() }
                            }
                        } else {
                            if (aiInputLabel != null) {
                                Field(aiInput, { aiInput = it }, aiInputLabel,
                                    singleLine = false, minLines = 2)
                                Spacer(Modifier.height(10.dp))
                            }
                            PillButton(if (aiBusy) "AI filling…" else aiLabel,
                                Modifier.fillMaxWidth(), dark = false) {
                                if (aiBusy) return@PillButton
                                if (aiInputRequired && aiInput.isBlank()) {
                                    toast("Add a few details first so AI can fill the template")
                                    return@PillButton
                                }
                                aiBusy = true
                                val provider = d.defaultTextProvider
                                scope.launch {
                                    when (val r = Ai.generateText(provider,
                                        d.apiKeys[provider] ?: "",
                                        d.selectedModels[provider] ?: "",
                                        aiPrompt(aiInput.trim()),
                                        feature = "Template AI fill")) {
                                        is Ai.Result.Ok ->
                                            if (onAiResult(r.value)) onClose()
                                        is Ai.Result.Err -> toast(r.message)
                                    }
                                    aiBusy = false
                                }
                            }
                            if (aiBusy) {
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(color = Ink,
                                        modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("Asking ${d.defaultTextProvider} · " +
                                        "${d.selectedModels[d.defaultTextProvider] ?: ""}…",
                                        color = Muted, fontSize = 12.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (demo && onUseDemo != null) {
                        PillButton("Use with demo data", Modifier.fillMaxWidth(),
                            dark = false) { onClose(); onUseDemo() }
                        Spacer(Modifier.height(10.dp))
                    }
                    PillButton(useLabel, Modifier.fillMaxWidth()) { onClose(); onUse() }
                }
            }
        }
    }
}

/** Paper-like page for text templates inside the preview. */
@Composable
fun TemplatePreviewPaper(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(16.dp)).padding(20.dp)) {
        Text(text, color = Color(0xFF111111), fontSize = 14.sp, lineHeight = 21.sp)
    }
}

/** Label/value rows for form-style templates (blank shows "—"). */
@Composable
fun TemplatePreviewFields(rows: List<Pair<String, String>>,
                          modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(16.dp)).padding(20.dp)) {
        rows.forEachIndexed { i, (label, value) ->
            if (i > 0) Spacer(Modifier.height(12.dp))
            Text(label.uppercase(), color = Color(0xFF6B7280), fontSize = 10.sp,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(value.ifBlank { "—" }, color = Color(0xFF111111), fontSize = 14.sp,
                lineHeight = 20.sp)
        }
    }
}

// ---------- Demo placeholder values (pure, shared) ----------

/**
 * Realistic demo value for a template placeholder like "Your Name",
 * "Amount" or "मिति". Keyword-based; unknown placeholders get a generic
 * sample so a demo preview never shows raw {{...}} / [...] markers.
 */
fun demoPlaceholderValue(placeholder: String): String {
    val p = placeholder.lowercase()
    if (p.trim().all { it.isDigit() }) return p.trim()
    return when {
        // Nepali placeholders (Template Library)
        "मिति" in p -> "२०८३-०१-१५"
        "तपाईंको नाम" in p || "नाम" in p -> "राम बहादुर श्रेष्ठ"
        "फोन" in p -> "९८४१२३४५६७"
        "ठेगाना" in p -> "काठमाडौं, नेपाल"
        "रकम" in p -> "५०,०००"
        "दिन" in p -> "३"
        "विषय" in p -> "सहयोग सम्बन्धमा"
        "कारण" in p -> "पारिवारिक कारण"
        "कार्यालय" in p -> "जिल्ला प्रशासन कार्यालय"
        "संस्था" in p -> "हिमालय ट्रेडर्स प्रा.लि."
        "पद" in p -> "कार्यालय सहायक"
        "साक्षी" in p -> "सीता शर्मा"
        "पक्ष" in p -> "राम बहादुर श्रेष्ठ"
        "दायित्व" in p -> "सम्झौता अनुसारको काम सम्पन्न गर्ने"
        "प्रयोजन" in p -> "नयाँ रोजगारी"
        "देखि" in p -> "२०८३-०१-२०"
        "सम्म" in p -> "२०८३-०१-२२"
        "अनुरोध" in p -> "आवश्यक कागजात उपलब्ध गराइदिने"
        "काम" in p -> "लेखा तथा प्रशासन"
        "प्रमुख" in p -> "कार्यालय प्रमुखज्यू"
        // English placeholders
        "email" in p -> "aisha@mail.com"
        "phone" in p || "mobile" in p -> "+971 50 123 4567"
        "date" in p && ("last" in p || "end" in p || "valid" in p) -> "31 January 2027"
        "date" in p -> "28 April 2026"
        "amount" in p || "salary" in p || "price" in p -> "25,000"
        "discount" in p -> "40"
        "address" in p -> "Office 12, Business Bay, Dubai, UAE"
        "manager" in p -> "Sarah Thomas"
        "candidate" in p || "student" in p || "client name" in p ||
            "guest" in p || "recipient" in p || "witness" in p -> "Aisha Khan"
        "your name" in p || p == "name" || "party a" in p -> "Aisha Khan"
        "party b" in p -> "Bright Agency LLC"
        "company" in p || "organisation" in p || "organization" in p ||
            "school" in p || "college" in p || "brand" in p -> "Bright Agency"
        "job title" in p || p == "title" || "role" in p -> "Digital Marketer"
        "product" in p -> "GlowSkin Vitamin C Serum"
        "service" in p -> "Social Media Management"
        "topic" in p -> "Digital Marketing"
        "audience" in p -> "small business owners"
        "skills" in p -> "SEO, Content, Canva"
        "skill" in p -> "Social Media Marketing"
        "result" in p || "achievement" in p && "target" in p ->
            "40% more engagement in 6 months"
        "delivery charge" in p -> "Rs. 100"
        "old price" in p -> "Rs. 2,199"
        "live/recorded" in p -> "Recorded"
        "client" in p -> "Aisha Khan"
        "field" in p -> "Marketing"
        "years" in p -> "3"
        "event" in p -> "Marketing Growth Live"
        "time" in p -> "7:00 PM"
        "dish" in p -> "Chicken Biryani"
        "hours" in p -> "9 AM – 10 PM"
        "area" in p -> "within 5 km"
        "class" in p || "course" in p -> "BBA, 3rd Year"
        "request" in p -> "three days of leave"
        "reason" in p -> "a family function in my hometown"
        "subject" in p -> "Request for leave"
        "scope" in p || "obligation" in p -> "manage social media content for 3 months"
        "timeline" in p -> "2 weeks from confirmation"
        "payment" in p -> "50% advance, 50% on delivery"
        "probation" in p -> "3 months"
        "start" in p -> "1 May 2026"
        "sir" in p || "madam" in p -> "Sir/Madam"
        "achievement" in p -> "growing engagement by 40% in 6 months"
        "project" in p -> "Ramadan campaign"
        "link" in p || "website" in p -> "linkedin.com/in/aishakhan"
        "city" in p || "location" in p -> "Dubai, UAE"
        "x" == p.trim() || "x years" in p -> "3"
        "100k" in p -> "250k"
        "views" in p -> "250k views"
        "bba" in p -> "BBA"
        "university" in p -> "City University"
        "industry" in p -> "retail"
        "personal reasons" in p -> "personal reasons"
        "specific" in p -> "the Ramadan campaign"
        "app" in p -> "DigiRoom"
        "problem" in p -> "slow offline sync"
        "solution" in p -> "a local-first database with background sync"
        "niche" in p -> "retail brands"
        else -> "Sample ${placeholder.trim().replaceFirstChar { it.lowercase() }}"
    }
}

/** Replace {{placeholder}} markers with demo values. */
fun fillDemoBraces(body: String): String =
    Regex("\\{\\{(.+?)\\}\\}").replace(body) { demoPlaceholderValue(it.groupValues[1]) }

/** Replace [placeholder] markers with demo values. */
fun fillDemoBrackets(body: String): String =
    Regex("\\[([^\\[\\]]{1,60})\\]").replace(body) {
        demoPlaceholderValue(it.groupValues[1]) }
