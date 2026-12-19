package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

// =====================================================================
// Change #18 UI — 35 tools. White/black minimal, existing primitives
// (Screen/CardBox/PillButton/ChipRow/Field), AI via the user's default
// provider (rememberAiRunner), calculators fully local, trackers
// persisted in AppData (backup included). Registry tiles get search,
// long-press pin and the header heart for free via ToolRegistry.
// =====================================================================

val Change18Tools: List<ToolDef> = listOf(
    // Digital Marketer (Marketing)
    ToolDef("funnel-builder", "Funnel Builder", Icons.Filled.FilterList, "Marketing",
        "funnel builder stages leads conversion sales pipeline", Sub.ExtraTool("funnel-builder")),
    ToolDef("ad-budget", "Ad Budget Planner", Icons.Filled.Payments, "Marketing",
        "ad budget planner meta google tiktok spend split daily", Sub.ExtraTool("ad-budget")),
    ToolDef("roas-cpa", "ROAS / CPA", Icons.Filled.TrendingUp, "Marketing",
        "roas cpa calculator ads return cost per acquisition cpc cpm", Sub.ExtraTool("roas-cpa")),
    ToolDef("persona-builder", "Audience Persona", Icons.Filled.Person, "Marketing",
        "audience persona builder buyer customer avatar target", Sub.ExtraTool("persona-builder")),
    ToolDef("content-pillars", "Content Pillars", Icons.Filled.Apps, "Marketing",
        "content pillar planner calendar topics categories", Sub.ExtraTool("content-pillars")),
    ToolDef("ab-test", "A/B Test Tracker", Icons.Filled.Compare, "Marketing",
        "ab test tracker split test variant conversion significance", Sub.ExtraTool("ab-test")),
    ToolDef("email-subject", "Email Subject Tester", Icons.Filled.Email, "Marketing",
        "email subject line tester score spam open rate", Sub.ExtraTool("email-subject")),
    ToolDef("utm-campaigns", "UTM Campaigns", Icons.Filled.Campaign, "Marketing",
        "utm campaign manager bulk links matrix naming convention tracking", Sub.ExtraTool("utm-campaigns")),
    ToolDef("review-reply", "Review Reply", Icons.Filled.Star, "Marketing",
        "review reply generator google facebook rating response", Sub.ExtraTool("review-reply")),
    ToolDef("offer-page", "Offer / Pricing Page", Icons.Filled.LocalOffer, "Marketing",
        "offer pricing page generator plans packages sales", Sub.ExtraTool("offer-page")),
    // Social Media
    ToolDef("carousel-maker", "Carousel Maker", Icons.Filled.PhotoLibrary, "Social Media",
        "carousel maker slides instagram text design png export", Sub.ExtraTool("carousel-maker")),
    ToolDef("reel-cover", "Reel Cover Maker", Icons.Filled.SmartDisplay, "Social Media",
        "reel cover maker thumbnail tiktok shorts title png", Sub.ExtraTool("reel-cover")),
    ToolDef("bio-generator", "Bio Generator", Icons.Filled.Badge, "Social Media",
        "bio generator instagram tiktok profile about", Sub.ExtraTool("bio-generator")),
    ToolDef("first-comment", "First Comment", Icons.Filled.ChatBubble, "Social Media",
        "first comment generator pinned comment hashtags engagement", Sub.ExtraTool("first-comment")),
    ToolDef("repost-reminder", "Repost Reminder", Icons.Filled.Recycling, "Social Media",
        "repost reminder reshare old post evergreen recycle", Sub.ExtraTool("repost-reminder")),
    ToolDef("engagement-calc", "Engagement Calc", Icons.Filled.Favorite, "Social Media",
        "engagement rate calculator likes comments shares followers reach", Sub.ExtraTool("engagement-calc")),
    ToolDef("best-time-planner", "Best Time Planner", Icons.Filled.Schedule, "Social Media",
        "best time to post planner weekly schedule when post", Sub.ExtraTool("best-time-planner")),
    ToolDef("story-ideas", "Story Ideas", Icons.Filled.AutoMode, "Social Media",
        "story idea generator instagram facebook stories poll", Sub.ExtraTool("story-ideas")),
    ToolDef("giveaway-picker", "Giveaway Picker", Icons.Filled.EmojiEvents, "Social Media",
        "giveaway picker winner random comment picker contest", Sub.ExtraTool("giveaway-picker")),
    ToolDef("link-in-bio", "Link in Bio", Icons.Filled.Link, "Social Media",
        "link in bio page maker html links profile", Sub.ExtraTool("link-in-bio")),
    // Job
    ToolDef("jd-matcher", "JD Matcher", Icons.Filled.FactCheck, "Job",
        "jd matcher job description cv match ats keywords deep", Sub.ExtraTool("jd-matcher")),
    ToolDef("portfolio-page", "Portfolio Page", Icons.Filled.Web, "Job",
        "portfolio page maker html personal website projects", Sub.ExtraTool("portfolio-page")),
    ToolDef("reference-letter", "Reference Letter", Icons.Filled.Description, "Job",
        "reference letter generator recommendation referee", Sub.ExtraTool("reference-letter")),
    ToolDef("thank-you-email", "Thank-you Email", Icons.Filled.Email, "Job",
        "thank you email interview gratitude follow up", Sub.ExtraTool("thank-you-email")),
    ToolDef("follow-up-email", "Follow-up Email", Icons.Filled.Send, "Job",
        "follow up email job application no reply reminder", Sub.ExtraTool("follow-up-email")),
    ToolDef("skill-gap", "Skill Gap Planner", Icons.Filled.School, "Job",
        "skill gap planner learn roadmap missing skills career", Sub.ExtraTool("skill-gap")),
    ToolDef("salary-slip", "Salary Slip Analyzer", Icons.Filled.ReceiptLong, "Job",
        "salary slip analyzer payslip deductions gross net check", Sub.ExtraTool("salary-slip")),
    ToolDef("experience-letter", "Experience Letter", Icons.Filled.WorkspacePremium, "Job",
        "experience letter service letter relieving certificate job", Sub.ExtraTool("experience-letter")),
    ToolDef("internship-application", "Internship Application", Icons.Filled.Assignment, "Job",
        "internship application email cover letter apply intern", Sub.ExtraTool("internship-application")),
    ToolDef("remote-toolkit", "Remote Job Toolkit", Icons.Filled.Public, "Job",
        "remote job toolkit timezone planner overlap meeting world clock", Sub.ExtraTool("remote-toolkit")),
    // Productivity
    ToolDef("meeting-tasks", "Meeting to Tasks", Icons.Filled.PlaylistAdd, "Productivity",
        "meeting notes to tasks action items todo decisions", Sub.ExtraTool("meeting-tasks")),
    ToolDef("decision-maker", "Decision Maker", Icons.Filled.Scale, "Productivity",
        "decision maker pros cons weighted score choose random picker", Sub.ExtraTool("decision-maker")),
    ToolDef("habit-tracker", "Habit Tracker", Icons.Filled.CheckCircle, "Productivity",
        "habit tracker streak daily routine goals", Sub.ExtraTool("habit-tracker")),
    ToolDef("expense-tracker", "Expense Tracker", Icons.Filled.Savings, "Productivity",
        "expense tracker spending money budget daily kharcha", Sub.ExtraTool("expense-tracker")),
    ToolDef("pomodoro", "Pomodoro Timer", Icons.Filled.Schedule, "Productivity",
        "pomodoro timer focus break productivity study work", Sub.ExtraTool("pomodoro"))
)

@Composable
fun ExtraToolScreen(toolId: String, d: AppData, update: ((AppData) -> AppData) -> Unit,
                    go: (Sub) -> Unit, back: () -> Unit, goWorkspace: () -> Unit,
                    toast: (String) -> Unit) {
    when (toolId) {
        "funnel-builder" -> FunnelScreen(d, update, back, goWorkspace, toast)
        "ad-budget" -> CalcTool18("Ad Budget Planner",
            "Split a budget across channels and estimate clicks, leads and sales from your own CPC and conversion rates.",
            listOf(
                Field18("total", "Total budget", default = "30000"),
                Field18("days", "Days", default = "30"),
                Field18("currency", "Currency label", default = "Rs "),
                Field18("split", "Channel split (Name %)", multiline = true,
                    default = "Meta Ads 50, Google Ads 30, TikTok 20"),
                Field18("cpc", "Average CPC (optional)", default = "25"),
                Field18("leadRate", "Click → lead %", default = "10"),
                Field18("closeRate", "Lead → sale %", default = "20"),
                Field18("avgValue", "Average sale value", default = "2500")),
            back, toast) { f ->
            adBudgetText(adBudgetCalc(num18(f["total"] ?: ""), num18(f["days"] ?: "30").toInt(),
                f["split"] ?: "", num18(f["cpc"] ?: ""), num18(f["leadRate"] ?: ""),
                num18(f["closeRate"] ?: ""), num18(f["avgValue"] ?: "")),
                num18(f["days"] ?: "30").toInt().coerceAtLeast(1), f["currency"] ?: "")
        }
        "roas-cpa" -> CalcTool18("ROAS / CPA Calculator",
            "Return on ad spend, cost per conversion and break-even ROAS at your margin — calculated on-device.",
            listOf(
                Field18("spend", "Ad spend", default = "10000"),
                Field18("revenue", "Revenue from ads", default = "35000"),
                Field18("conversions", "Conversions / orders", default = "50"),
                Field18("clicks", "Clicks (optional)", default = "800"),
                Field18("impressions", "Impressions (optional)", default = "40000"),
                Field18("margin", "Profit margin % (optional)", default = "40"),
                Field18("currency", "Currency label", default = "Rs ")),
            back, toast) { f ->
            roasText(roasCpaCalc(num18(f["spend"] ?: ""), num18(f["revenue"] ?: ""),
                num18(f["conversions"] ?: ""), num18(f["clicks"] ?: ""),
                num18(f["impressions"] ?: ""), num18(f["margin"] ?: "")), f["currency"] ?: "")
        }
        "persona-builder" -> AiTool18(toolId, "Audience Persona Builder",
            "A buyer persona you can actually write ads and content for.",
            listOf(Field18("product", "Product / service", multiline = true),
                Field18("audience", "Who buys it now", multiline = true),
                Field18("price", "Price range")),
            "product", d, update, back, goWorkspace, toast)
        "content-pillars" -> AiTool18(toolId, "Content Pillar Planner",
            "4–5 pillars, post ideas per pillar and a 4-week rotation.",
            listOf(Field18("brand", "Brand / niche", multiline = true),
                Field18("audience", "Audience"),
                Field18("goal", "Goal", options = listOf("Sales", "Leads", "Followers", "Trust")),
                Field18("frequency", "Posts per week", default = "5")),
            "brand", d, update, back, goWorkspace, toast)
        "ab-test" -> AbTestScreen(d, update, back, toast)
        "email-subject" -> EmailSubjectScreen(d, update, back, goWorkspace, toast)
        "utm-campaigns" -> UtmCampaignsScreen(d, update, go, back, toast)
        "review-reply" -> AiTool18(toolId, "Review Reply Generator",
            "Paste any Google/Facebook review — get 3 replies that sound human.",
            listOf(Field18("business", "Business name"),
                Field18("stars", "Stars", options = listOf("5", "4", "3", "2", "1")),
                Field18("review", "The review", multiline = true),
                Field18("tone", "Tone", options = listOf("Warm professional", "Friendly", "Calm & sorry", "Short & sweet"))),
            "review", d, update, back, goWorkspace, toast)
        "offer-page" -> AiTool18(toolId, "Offer / Pricing Page Generator",
            "Headline, plans, FAQ and CTA for an offer page. Only real prices — nothing invented.",
            listOf(Field18("product", "Product / service", multiline = true),
                Field18("audience", "Audience"),
                Field18("price", "Price / plans", multiline = true),
                Field18("includes", "What's included", multiline = true),
                Field18("bonus", "Guarantee / bonus (optional)")),
            "product", d, update, back, goWorkspace, toast)
        "carousel-maker" -> CarouselScreen(d, update, back, goWorkspace, toast)
        "reel-cover" -> ReelCoverScreen(d, update, back, goWorkspace, toast)
        "bio-generator" -> AiTool18(toolId, "Bio Generator",
            "Profile bios sized for each platform, in your tone.",
            listOf(Field18("platform", "Platform",
                    options = listOf("Instagram", "TikTok", "X", "LinkedIn", "Facebook")),
                Field18("about", "Who / what you are", multiline = true),
                Field18("niche", "Niche / keywords"),
                Field18("cta", "Call to action"),
                Field18("tone", "Tone", options = listOf("Friendly", "Bold", "Professional", "Funny")),
                Field18("count", "How many", default = "6")),
            "about", d, update, back, goWorkspace, toast)
        "first-comment" -> AiTool18(toolId, "First Comment Generator",
            "Pinned first comments that pull replies, saves and clicks.",
            listOf(Field18("post", "Post topic / caption", multiline = true),
                Field18("goal", "Goal",
                    options = listOf("More comments", "Saves & shares", "Link clicks", "Sales"))),
            "post", d, update, back, goWorkspace, toast)
        "repost-reminder" -> RepostScreen(d, update, back, toast)
        "engagement-calc" -> CalcTool18("Engagement Calculator",
            "Engagement rate by followers and by reach, with an honest rating.",
            listOf(
                Field18("likes", "Likes", default = "450"),
                Field18("comments", "Comments", default = "38"),
                Field18("shares", "Shares", default = "22"),
                Field18("saves", "Saves", default = "61"),
                Field18("followers", "Followers", default = "12000"),
                Field18("reach", "Reach (optional)", default = "9500"),
                Field18("target", "Target rate %", default = "3")),
            back, toast) { f ->
            val target = num18(f["target"] ?: "3")
            engagementText(engagementCalc(num18(f["likes"] ?: ""), num18(f["comments"] ?: ""),
                num18(f["shares"] ?: ""), num18(f["saves"] ?: ""), num18(f["followers"] ?: ""),
                num18(f["reach"] ?: ""), target), target)
        }
        "best-time-planner" -> BestTimePlannerScreen(d, update, back, toast)
        "story-ideas" -> AiTool18(toolId, "Story Idea Generator",
            "14 story ideas for the week — exact text and sticker for each.",
            listOf(Field18("brand", "Brand / niche", multiline = true),
                Field18("goal", "Goal", options = listOf("Sales", "Leads", "Engagement", "Trust"))),
            "brand", d, update, back, goWorkspace, toast)
        "giveaway-picker" -> GiveawayScreen(d, update, back, toast)
        "link-in-bio" -> LinkInBioScreen(d, back, toast)
        "jd-matcher" -> JdMatcherScreen(d, update, back, goWorkspace, toast)
        "portfolio-page" -> PortfolioScreen(d, back, toast)
        "reference-letter" -> AiTool18(toolId, "Reference Letter",
            "A sign-ready reference letter from the facts you give.",
            listOf(Field18("name", "Candidate name"), Field18("role", "Role they did"),
                Field18("company", "Company"), Field18("period", "Period"),
                Field18("strengths", "Strengths / achievements", multiline = true),
                Field18("referee", "Referee name & title")),
            "name", d, update, back, goWorkspace, toast)
        "thank-you-email" -> AiTool18(toolId, "Thank-you Email",
            "Short and detailed versions, with subject lines.",
            listOf(Field18("occasion", "After…",
                    options = listOf("an interview", "a meeting", "an offer", "help from a mentor")),
                Field18("name", "Your name"), Field18("role", "Role / company"),
                Field18("person", "Person to thank"),
                Field18("detail", "One specific thing discussed", multiline = true)),
            "role", d, update, back, goWorkspace, toast)
        "follow-up-email" -> AiTool18(toolId, "Follow-up Email",
            "Three polite nudges: gentle, value-add and closing the loop.",
            listOf(Field18("situation", "Situation",
                    options = listOf("No reply after applying", "Waiting after final interview",
                        "No reply to a proposal", "Client has not paid")),
                Field18("name", "Your name"), Field18("role", "Role / company"),
                Field18("days", "Days since last contact"),
                Field18("value", "New value to add (optional)", multiline = true)),
            "role", d, update, back, goWorkspace, toast)
        "skill-gap" -> SkillGapScreen(d, update, back, goWorkspace, toast)
        "salary-slip" -> SalarySlipScreen(back, toast)
        "experience-letter" -> AiTool18(toolId, "Experience Letter",
            "Standard experience/service letter, ready for letterhead.",
            listOf(Field18("name", "Employee name"), Field18("role", "Designation"),
                Field18("company", "Company"), Field18("period", "Period"),
                Field18("duties", "Duties / achievements", multiline = true)),
            "name", d, update, back, goWorkspace, toast)
        "internship-application" -> AiTool18(toolId, "Internship Application",
            "Subject lines, a ready email and a short DM version.",
            listOf(Field18("name", "Your name"), Field18("role", "Field / role wanted"),
                Field18("company", "Company"), Field18("education", "Education"),
                Field18("skills", "Skills / projects", multiline = true),
                Field18("availability", "Availability")),
            "role", d, update, back, goWorkspace, toast)
        "remote-toolkit" -> RemoteToolkitScreen(back, toast)
        "meeting-tasks" -> MeetingTasksScreen(d, update, back, goWorkspace, toast)
        "decision-maker" -> DecisionScreen(back, toast)
        "habit-tracker" -> HabitScreen(d, update, back, toast)
        "expense-tracker" -> ExpenseScreen(d, update, back, toast)
        "pomodoro" -> PomodoroScreen(d, update, back, toast)
        else -> Screen("Tool", back) { Text("Tool not found.", color = Muted) }
    }
}

// ---------- Generic scaffolds ----------
data class Field18(val key: String, val label: String, val multiline: Boolean = false,
                   val options: List<String> = emptyList(), val default: String = "")

@Composable
fun Intro18(text: String) {
    Text(text, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    Spacer(Modifier.height(12.dp))
}

@Composable
fun Fields18(fields: List<Field18>, values: Map<String, String>,
             onChange: (String, String) -> Unit) {
    fields.forEach { f ->
        if (f.options.isNotEmpty()) {
            SectionLabel(f.label)
            ChipRow(f.options, values[f.key] ?: f.options.first()) { onChange(f.key, it) }
            Spacer(Modifier.height(10.dp))
        } else {
            Field(values[f.key] ?: "", { onChange(f.key, it) }, f.label,
                singleLine = !f.multiline, minLines = if (f.multiline) 3 else 1)
            Spacer(Modifier.height(10.dp))
        }
    }
}

fun defaults18(fields: List<Field18>): Map<String, String> =
    fields.associate { it.key to it.default.ifBlank { it.options.firstOrNull() ?: "" } }

/** AI tool: samples/templates, fields, default-provider generation, saved output. */
@Composable
fun AiTool18(toolId: String, title: String, intro: String, fields: List<Field18>,
             requiredKey: String, d: AppData, update: ((AppData) -> AppData) -> Unit,
             back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var values by remember(toolId) { mutableStateOf(defaults18(fields)) }
    var output by remember(toolId) { mutableStateOf("") }
    var busy by remember(toolId) { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val samples = CHANGE18_SAMPLES[toolId].orEmpty()
    Screen(title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-$toolId")) {
            item {
                Intro18(intro)
                if (samples.isNotEmpty()) {
                    SectionLabel("Templates / samples — tap to fill")
                    ChipRow(samples.map { it.first }, "") { label ->
                        samples.firstOrNull { it.first == label }?.let { (_, fill) ->
                            values = defaults18(fields) + fill
                            toast("Sample loaded — edit it to yours")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Fields18(fields, values) { k, v -> values = values + (k to v) }
                GenerateButton(d, busy, "Generate with AI", goWorkspace) {
                    if ((values[requiredKey] ?: "").isBlank()) {
                        toast("Fill the main field first"); return@GenerateButton
                    }
                    busy = true
                    run(change18Prompt(toolId, values), { output = it.trim() }) { busy = false }
                }
                if (output.isNotBlank()) {
                    JobOutputBox("Result — edit, copy or share", output, { output = it }, toast, 9)
                    Spacer(Modifier.height(10.dp))
                    PillButton("Save to DigiRoom", Modifier.fillMaxWidth(), dark = false) {
                        update { data -> data.copy(savedSnippets = addSnippet(data.savedSnippets,
                            Snippet(newId(), toolId, title, output.trim(), data.activeBrandId,
                                System.currentTimeMillis()))) }
                        toast("Saved")
                    }
                }
                SavedSnippets(toolId, d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Local calculator: fields -> on-device result, copy/share. */
@Composable
fun CalcTool18(title: String, intro: String, fields: List<Field18>,
               back: () -> Unit, toast: (String) -> Unit,
               compute: (Map<String, String>) -> String) {
    var values by remember(title) { mutableStateOf(defaults18(fields)) }
    var output by remember(title) { mutableStateOf("") }
    Screen(title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-calc-$title")) {
            item {
                Intro18(intro)
                Fields18(fields, values) { k, v -> values = values + (k to v) }
                PillButton("Calculate", Modifier.fillMaxWidth()) {
                    output = try { compute(values) } catch (e: Exception) {
                        "Check the numbers and try again."
                    }
                }
                if (output.isNotBlank())
                    JobOutputBox("Result", output, { output = it }, toast, 6)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Funnel Builder (calculator + AI plan) ----------
@Composable
fun FunnelScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit,
                 goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val calcFields = listOf(
        Field18("visitors", "Visitors / reach", default = "10000"),
        Field18("leads", "Leads / chats", default = "600"),
        Field18("qualified", "Qualified leads", default = "250"),
        Field18("customers", "Customers", default = "60"),
        Field18("avgValue", "Average sale value", default = "2500"),
        Field18("target", "Customer target", default = "100"),
        Field18("currency", "Currency label", default = "Rs "))
    var values by remember { mutableStateOf(defaults18(calcFields)) }
    var output by remember { mutableStateOf("") }
    var product by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("Sales") }
    var plan by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    Screen("Funnel Builder", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-funnel")) {
            item {
                Intro18("See where your funnel leaks, then get an AI plan for every stage.")
                SectionLabel("Your numbers")
                Fields18(calcFields, values) { k, v -> values = values + (k to v) }
                PillButton("Analyse funnel", Modifier.fillMaxWidth()) {
                    output = funnelText(funnelCalc(num18(values["visitors"] ?: ""),
                        num18(values["leads"] ?: ""), num18(values["qualified"] ?: ""),
                        num18(values["customers"] ?: ""), num18(values["avgValue"] ?: ""),
                        num18(values["target"] ?: "")), values["currency"] ?: "")
                }
                if (output.isNotBlank())
                    JobOutputBox("Funnel analysis", output, { output = it }, toast, 7)
                SectionLabel("AI funnel plan")
                Field(product, { product = it }, "Product / service",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Field(audience, { audience = it }, "Audience")
                SectionLabel("Goal")
                ChipRow(listOf("Sales", "Leads", "Bookings", "App installs"), goal) { goal = it }
                Spacer(Modifier.height(12.dp))
                GenerateButton(d, busy, "Build my funnel plan", goWorkspace) {
                    if (product.isBlank()) { toast("Write the product first"); return@GenerateButton }
                    busy = true
                    run(change18Prompt("funnel-builder", mapOf(
                        "product" to product, "audience" to audience, "goal" to goal,
                        "numbers" to output)), { plan = it.trim() }) { busy = false }
                }
                if (plan.isNotBlank()) {
                    JobOutputBox("Funnel plan", plan, { plan = it }, toast, 10)
                    Spacer(Modifier.height(10.dp))
                    PillButton("Save plan", Modifier.fillMaxWidth(), dark = false) {
                        update { data -> data.copy(savedSnippets = addSnippet(data.savedSnippets,
                            Snippet(newId(), "funnel-builder", "Funnel Builder", plan.trim(),
                                data.activeBrandId, System.currentTimeMillis()))) }
                        toast("Saved")
                    }
                }
                SavedSnippets("funnel-builder", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- A/B Test Tracker ----------
@Composable
fun AbTestScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                 back: () -> Unit, toast: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var variantA by remember { mutableStateOf("A — current") }
    var variantB by remember { mutableStateOf("B — new") }
    var visitorsA by remember { mutableStateOf("") }
    var convA by remember { mutableStateOf("") }
    var visitorsB by remember { mutableStateOf("") }
    var convB by remember { mutableStateOf("") }
    Screen("A/B Test Tracker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-ab")) {
            item {
                Intro18("Track split tests with a real two-proportion z-test — " +
                    "no guessing which variant won. Tests are saved in DigiRoom.")
                Field(name, { name = it }, "Test name (e.g. Landing headline)")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(variantA, { variantA = it }, "Variant A", Modifier.weight(1f))
                    Field(variantB, { variantB = it }, "Variant B", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(visitorsA, { visitorsA = it }, "Visitors A", Modifier.weight(1f))
                    Field(convA, { convA = it }, "Conversions A", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(visitorsB, { visitorsB = it }, "Visitors B", Modifier.weight(1f))
                    Field(convB, { convB = it }, "Conversions B", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                PillButton("Save test", Modifier.fillMaxWidth()) {
                    if (name.isBlank()) { toast("Give the test a name"); return@PillButton }
                    val item = AbTestItem(newId(), name.trim(), variantA.trim(), variantB.trim(),
                        num18(visitorsA).toInt(), num18(convA).toInt(),
                        num18(visitorsB).toInt(), num18(convB).toInt(), "",
                        System.currentTimeMillis())
                    update { it.copy(abTests = listOf(item) + it.abTests) }
                    name = ""; visitorsA = ""; convA = ""; visitorsB = ""; convB = ""
                    toast("Test saved")
                }
                Spacer(Modifier.height(8.dp))
                PillButton("Load sample test", Modifier.fillMaxWidth(), dark = false) {
                    name = "Ad creative: video vs photo"; visitorsA = "1200"; convA = "84"
                    visitorsB = "1150"; convB = "104"
                }
                SectionLabel("Your tests (${d.abTests.size})")
                if (d.abTests.isEmpty())
                    Text("No tests yet — add one above.", color = Muted, fontSize = 13.sp)
            }
            items(d.abTests, key = { it.id }, contentType = { "ab-test" }) { item ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                            color = Ink, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            update { it.copy(abTests = it.abTests.filter { x -> x.id != item.id }) }
                            toast("Test deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                    Text(abText(item), color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Email Subject Tester ----------
@Composable
fun EmailSubjectScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit,
                       goWorkspace: () -> Unit, toast: (String) -> Unit) {
    var subjects by remember { mutableStateOf(
        "Your order is ready\nFREE MONEY!!! Act now winner\n5 ways to grow your shop this month\n[Name], your cart misses you") }
    var scored by remember { mutableStateOf<List<SubjectScore>>(emptyList()) }
    var topic by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("") }
    var aiOut by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    Screen("Email Subject Tester", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-subject")) {
            item {
                Intro18("Score subject lines locally (length, caps, spam words, hooks), " +
                    "then let AI write stronger ones.")
                Field(subjects, { subjects = it }, "Subject lines — one per line",
                    singleLine = false, minLines = 4)
                Spacer(Modifier.height(12.dp))
                PillButton("Score them", Modifier.fillMaxWidth()) {
                    scored = subjects.lines().map { it.trim() }.filter { it.isNotBlank() }
                        .map { scoreSubject(it) }.sortedByDescending { it.score }
                    if (scored.isEmpty()) toast("Write at least one subject line")
                }
                scored.forEach { s ->
                    CardBox(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${s.score}", fontWeight = FontWeight.Bold, fontSize = 22.sp,
                                color = Ink)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.subject, fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp, color = Ink)
                                Text("${s.subject.length} characters", color = Muted, fontSize = 12.sp)
                            }
                        }
                        s.tips.forEach {
                            Text("• $it", color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                SectionLabel("AI: stronger subjects")
                Field(topic, { topic = it }, "Email topic", singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Field(audience, { audience = it }, "Audience (optional)")
                Spacer(Modifier.height(12.dp))
                GenerateButton(d, busy, "Generate 10 subjects", goWorkspace) {
                    if (topic.isBlank()) { toast("Write the email topic"); return@GenerateButton }
                    busy = true
                    run(change18Prompt("email-subject", mapOf("topic" to topic,
                        "subject" to subjects.lines().firstOrNull().orEmpty(),
                        "audience" to audience)), { aiOut = it.trim() }) { busy = false }
                }
                if (aiOut.isNotBlank()) {
                    JobOutputBox("AI subjects", aiOut, { aiOut = it }, toast, 9)
                    Spacer(Modifier.height(10.dp))
                    PillButton("Save", Modifier.fillMaxWidth(), dark = false) {
                        update { data -> data.copy(savedSnippets = addSnippet(data.savedSnippets,
                            Snippet(newId(), "email-subject", "Email Subject Tester",
                                aiOut.trim(), data.activeBrandId, System.currentTimeMillis()))) }
                        toast("Saved")
                    }
                }
                SavedSnippets("email-subject", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- UTM Campaign Manager (extends UTM + QR) ----------
@Composable
fun UtmCampaignsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                       go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    var base by remember { mutableStateOf(d.activeBrand.website) }
    var campaign by remember { mutableStateOf("") }
    var sources by remember { mutableStateOf("instagram, facebook, tiktok, whatsapp") }
    var mediums by remember { mutableStateOf("social, cpc") }
    var content by remember { mutableStateOf("") }
    var matrix by remember { mutableStateOf<List<UtmLink>>(emptyList()) }
    val grouped = groupUtmByCampaign(d.utmLinks)
    Screen("UTM Campaign Manager", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-utm-campaigns")) {
            item {
                Intro18("Build a whole campaign's tagged links at once (every source × medium), " +
                    "with a clean naming convention. Saved links join your existing UTM + QR list.")
                Field(base, { base = it }, "Website / landing page URL")
                Spacer(Modifier.height(10.dp))
                Field(campaign, { campaign = it }, "Campaign name (e.g. Dashain Offer 2026)")
                if (campaign.isNotBlank())
                    Text("utm_campaign=${utmSlug(campaign)}", color = Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(10.dp))
                Field(sources, { sources = it }, "Sources (comma separated)")
                Spacer(Modifier.height(10.dp))
                Field(mediums, { mediums = it }, "Mediums (comma separated)")
                Spacer(Modifier.height(10.dp))
                Field(content, { content = it }, "Content tag (optional, e.g. reel-1)")
                Spacer(Modifier.height(12.dp))
                PillButton("Build campaign links", Modifier.fillMaxWidth()) {
                    if (base.isBlank() || campaign.isBlank()) {
                        toast("Website and campaign name needed"); return@PillButton
                    }
                    matrix = utmCampaignMatrix(base, campaign,
                        sources.split(','), mediums.split(','), content)
                    if (matrix.isEmpty()) toast("Add at least one source and medium")
                }
                if (matrix.isNotEmpty()) {
                    SectionLabel("${matrix.size} links ready")
                    PillButton("Save all to UTM links", Modifier.fillMaxWidth()) {
                        val fresh = matrix.filter { m ->
                            d.utmLinks.none { it.url == m.url } }
                            .map { it.copy(id = newId(), createdAt = System.currentTimeMillis()) }
                        update { it.copy(utmLinks = fresh + it.utmLinks) }
                        toast("${fresh.size} links saved (${matrix.size - fresh.size} already existed)")
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton("Copy all links", Modifier.fillMaxWidth(), dark = false) {
                        clipboard.setText(AnnotatedString(
                            matrix.joinToString("\n") { "${it.label}\n${it.url}" }))
                        toast("All links copied")
                    }
                }
            }
            items(matrix, key = { it.url }, contentType = { "utm-matrix" }) { link ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text(link.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                    Text(link.url, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(8.dp))
                    PillButton("Copy", Modifier.fillMaxWidth(), dark = false) {
                        clipboard.setText(AnnotatedString(link.url)); toast("Link copied")
                    }
                }
            }
            item {
                SectionLabel("Saved campaigns (${grouped.size})")
                if (grouped.isEmpty())
                    Text("No saved UTM links yet.", color = Muted, fontSize = 13.sp)
                grouped.forEach { (name, links) ->
                    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                                Text("${links.size} link${if (links.size == 1) "" else "s"}",
                                    color = Muted, fontSize = 12.sp)
                            }
                            IconButton(onClick = {
                                val ids = links.map { it.id }.toSet()
                                update { it.copy(utmLinks = it.utmLinks.filter { x -> x.id !in ids }) }
                                toast("Campaign links deleted")
                            }) { Icon(Icons.Filled.Delete, "Delete campaign", tint = Muted) }
                        }
                        links.take(4).forEach {
                            Text(it.url, color = Muted, fontSize = 12.sp, maxLines = 1,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                PillButton("Open UTM + QR builder", Modifier.fillMaxWidth(), dark = false) {
                    go(Sub.UtmLinks)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Carousel + Reel Cover (PNG export) ----------
fun wrap18(text: String, paint: Paint, maxWidth: Float): List<String> {
    val lines = mutableListOf<String>()
    text.lines().forEach { raw ->
        if (raw.isBlank()) { lines.add(""); return@forEach }
        var rest = raw.trim()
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

/** Render one designed slide/cover to a PNG-ready bitmap (white/black minimal). */
fun renderDesignBitmap(title: String, body: String, footer: String,
                       style: CarouselStyle, width: Int, height: Int): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawRect(0f, 0f, width.toFloat(), height.toFloat(),
        Paint().apply { color = style.bg })
    val margin = width * 0.09f
    val accentPaint = Paint().apply { color = style.accent }
    c.drawRect(margin, height * 0.08f, margin + width * 0.14f, height * 0.08f + 14f, accentPaint)
    val titlePaint = Paint().apply {
        color = style.fg; textSize = width * 0.085f; isFakeBoldText = true; isAntiAlias = true
    }
    val bodyPaint = Paint().apply {
        color = style.fg; textSize = width * 0.045f; isAntiAlias = true; alpha = 220
    }
    var y = height * 0.20f
    wrap18(title, titlePaint, width - margin * 2).take(6).forEach { line ->
        c.drawText(line, margin, y, titlePaint); y += width * 0.105f
    }
    y += height * 0.03f
    wrap18(body, bodyPaint, width - margin * 2).take(10).forEach { line ->
        c.drawText(line, margin, y, bodyPaint); y += width * 0.065f
    }
    val footPaint = Paint().apply {
        color = style.fg; textSize = width * 0.038f; isFakeBoldText = true; isAntiAlias = true
    }
    c.drawText(footer, margin, height - height * 0.06f, footPaint)
    return bmp
}

fun sharePngs(context: Context, bitmaps: List<Bitmap>, baseName: String,
              toast: (String) -> Unit) {
    try {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val uris = bitmaps.mapIndexed { i, bmp ->
            val file = File(dir, "$baseName-${i + 1}.png")
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND).apply {
            type = "image/png"; putExtra(Intent.EXTRA_STREAM, uris[0])
        } else Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/png"; putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Share PNG"))
    } catch (e: Exception) { toast("Could not export: ${e.message}") }
}

fun shareHtmlFile(context: Context, html: String, fileName: String, toast: (String) -> Unit) {
    try {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(html)
        shareFile(context, file, "text/html", "Share HTML page")
    } catch (e: Exception) { toast("Could not export: ${e.message}") }
}

@Composable
fun CarouselScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit,
                   goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(
        "5 mistakes killing your Instagram reach\nSwipe to fix them today\n\n" +
        "1. No hook in 2 seconds\nStart with the result, not your logo.\n\n" +
        "2. Posting and disappearing\nReply to comments in the first hour.\n\n" +
        "3. No saves-worthy value\nChecklists and steps get saved.\n\n" +
        "Want the full checklist?\nComment GUIDE and I will send it.") }
    var topic by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var styleName by remember { mutableStateOf(CAROUSEL_STYLES[1].name) }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val style = CAROUSEL_STYLES.first { it.name == styleName }
    val slides = splitCarousel(text)
    Screen("Carousel Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-carousel")) {
            item {
                Intro18("Paste text (blank line = new slide, first line = title), pick a design, " +
                    "export real 1080×1350 PNG slides.")
                Field(text, { text = it }, "Slide text", singleLine = false, minLines = 8)
                Spacer(Modifier.height(10.dp))
                Field(handle, { handle = it }, "Handle / footer (e.g. @yourbrand)")
                SectionLabel("Design")
                ChipRow(CAROUSEL_STYLES.map { it.name }, styleName) { styleName = it }
                SectionLabel("AI: topic → slides")
                Field(topic, { topic = it }, "Topic")
                Spacer(Modifier.height(10.dp))
                GenerateButton(d, busy, "Write slides with AI", goWorkspace) {
                    if (topic.isBlank()) { toast("Write a topic first"); return@GenerateButton }
                    busy = true
                    run("Write a 6-slide Instagram carousel about: $topic\n" +
                        "Format: slides separated by a blank line. First line of each slide is a " +
                        "short bold title, then 1-2 short lines. Slide 1 is a hook, last slide is " +
                        "a call to action. No numbering, no markdown.",
                        { text = it.trim() }) { busy = false }
                }
                SectionLabel("Preview (${slides.size} slides)")
                if (slides.isEmpty())
                    Text("Write some slide text above.", color = Muted, fontSize = 13.sp)
            }
            itemsIndexed(slides, key = { i, _ -> i },
                contentType = { _, _ -> "carousel-slide" }) { i, slide ->
                Box(Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(24.dp)).background(Color(style.bg))
                    .border(1.dp, Hairline, RoundedCornerShape(24.dp))
                    .aspectRatio(4f / 5f).padding(22.dp)) {
                    Column {
                        Box(Modifier.width(44.dp).height(5.dp)
                            .background(Color(style.accent), RoundedCornerShape(50)))
                        Spacer(Modifier.height(18.dp))
                        Text(slide.title, color = Color(style.fg), fontSize = 24.sp,
                            lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                        if (slide.body.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(slide.body, color = Color(style.fg), fontSize = 15.sp,
                                lineHeight = 21.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        Row {
                            Text(handle.ifBlank { "DigiRoom" }, color = Color(style.fg),
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f))
                            Text("${i + 1}/${slides.size}", color = Color(style.fg), fontSize = 13.sp)
                        }
                    }
                }
            }
            item {
                PillButton("Export PNG slides", Modifier.fillMaxWidth()) {
                    if (slides.isEmpty()) { toast("No slides to export"); return@PillButton }
                    val bitmaps = slides.mapIndexed { i, slide ->
                        renderDesignBitmap(slide.title, slide.body,
                            (handle.ifBlank { "DigiRoom" }) + "   ${i + 1}/${slides.size}",
                            style, 1080, 1350)
                    }
                    // Auto-save every slide to Assets (upsert per slide of
                    // this carousel text+style, so re-export updates).
                    scope.launch {
                        val assets = withContext(Dispatchers.IO) {
                            bitmaps.mapIndexed { i, bmp -> newAsset(
                                label = "Carousel slide ${i + 1}/${slides.size}",
                                uri = writeAssetBitmap(context, bmp, "carousel"),
                                source = "Carousel Maker", kind = "design",
                                originId = "carousel-${text.hashCode()}-" +
                                    "${styleName.hashCode()}-$i",
                                width = bmp.width, height = bmp.height) }
                        }
                        update { it.copy(assets = upsertAssets(it.assets, assets)) }
                        toast("${assets.size} slides saved to Assets")
                    }
                    sharePngs(context, bitmaps, "digiroom-carousel", toast)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun ReelCoverScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                    back: () -> Unit, goWorkspace: () -> Unit,
                    toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("3 mistakes killing your reach") }
    var subtitle by remember { mutableStateOf("Fix #2 today — it takes 5 minutes") }
    var handle by remember { mutableStateOf("") }
    var styleName by remember { mutableStateOf(CAROUSEL_STYLES[0].name) }
    var topic by remember { mutableStateOf("") }
    var ideas by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val style = CAROUSEL_STYLES.first { it.name == styleName }
    Screen("Reel Cover Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-reel-cover")) {
            item {
                Intro18("A clean 1080×1920 cover so your profile grid looks planned, " +
                    "not random. Title stays in the safe centre area.")
                Field(title, { title = it }, "Cover title", singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Field(subtitle, { subtitle = it }, "Subtitle (optional)")
                Spacer(Modifier.height(10.dp))
                Field(handle, { handle = it }, "Handle / footer")
                SectionLabel("Design")
                ChipRow(CAROUSEL_STYLES.map { it.name }, styleName) { styleName = it }
                SectionLabel("Sample titles")
                ChipRow(listOf("Stop doing this", "Nobody tells you this",
                    "Day 1 of building in public", "POV: your first sale"), "") { title = it }
                SectionLabel("Preview")
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Color(style.bg))
                    .border(1.dp, Hairline, RoundedCornerShape(24.dp))
                    .aspectRatio(9f / 16f).padding(24.dp)) {
                    Column {
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.width(44.dp).height(5.dp)
                            .background(Color(style.accent), RoundedCornerShape(50)))
                        Spacer(Modifier.height(16.dp))
                        Text(title, color = Color(style.fg), fontSize = 30.sp,
                            lineHeight = 36.sp, fontWeight = FontWeight.Bold)
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(subtitle, color = Color(style.fg), fontSize = 16.sp,
                                lineHeight = 22.sp)
                        }
                        Spacer(Modifier.weight(1.4f))
                        Text(handle.ifBlank { "DigiRoom" }, color = Color(style.fg),
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(14.dp))
                PillButton("Export PNG cover", Modifier.fillMaxWidth()) {
                    if (title.isBlank()) { toast("Write a title first"); return@PillButton }
                    val bmp = renderDesignBitmap(title, subtitle,
                        handle.ifBlank { "DigiRoom" }, style, 1080, 1920)
                    // Auto-save the cover to Assets (upsert per title+style).
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) {
                            writeAssetBitmap(context, bmp, "reel-cover") }
                        update { it.copy(assets = upsertAssets(it.assets, listOf(
                            newAsset("Reel cover: ${title.take(40)}", uri,
                                "Reel Cover Maker", "design",
                                originId = "reel-cover-${title.hashCode()}-" +
                                    "${subtitle.hashCode()}-${styleName.hashCode()}",
                                width = bmp.width, height = bmp.height)))) }
                        toast("Cover saved to Assets")
                    }
                    sharePngs(context, listOf(bmp), "digiroom-reel-cover", toast)
                }
                SectionLabel("AI title ideas")
                Field(topic, { topic = it }, "Video topic")
                Spacer(Modifier.height(10.dp))
                GenerateButton(d, busy, "Generate cover titles", goWorkspace) {
                    if (topic.isBlank()) { toast("Write the video topic"); return@GenerateButton }
                    busy = true
                    run("Write 8 short Reel cover titles (max 6 words each) for: $topic\n" +
                        "Numbered list only.", { ideas = parseListItems(it) }) { busy = false }
                }
                ideas.forEach { idea ->
                    CardBox(Modifier.fillMaxWidth().padding(top = 8.dp)
                        .clickable { title = idea; toast("Title loaded above") }) {
                        Text(idea, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Tap to use on the cover", color = Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Repost Reminder ----------
@Composable
fun RepostScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                 back: () -> Unit, toast: (String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("Instagram") }
    var original by remember { mutableStateOf(LocalDate.now().toString()) }
    var interval by remember { mutableStateOf("60 days") }
    var note by remember { mutableStateOf("") }
    val sorted = d.repostReminders.sortedWith(
        compareBy<RepostReminder> { it.done }.thenBy { it.remindDate })
    Screen("Repost Reminder", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-repost")) {
            item {
                Intro18("Your best posts deserve a second life. Track what to reshare and when — " +
                    "this is a reminder list, Repurpose still converts formats.")
                Field(title, { title = it }, "Post title / link note", singleLine = false, minLines = 2)
                SectionLabel("Platform")
                ChipRow(SOCIAL_PLATFORMS, platform) { platform = it }
                Spacer(Modifier.height(10.dp))
                Field(original, { original = it }, "Original post date (yyyy-MM-dd)")
                SectionLabel("Remind me after")
                ChipRow(listOf("30 days", "60 days", "90 days", "180 days"), interval) { interval = it }
                Spacer(Modifier.height(10.dp))
                Field(note, { note = it }, "Note (why it worked)", singleLine = false, minLines = 2)
                Spacer(Modifier.height(12.dp))
                PillButton("Add reminder", Modifier.fillMaxWidth()) {
                    if (title.isBlank()) { toast("Name the post first"); return@PillButton }
                    val days = interval.filter { it.isDigit() }.toLongOrNull() ?: 60
                    val item = RepostReminder(newId(), title.trim(), platform,
                        original.trim(), suggestedRepostDate(original.trim(), days),
                        note.trim(), false, System.currentTimeMillis())
                    update { it.copy(repostReminders = listOf(item) + it.repostReminders) }
                    title = ""; note = ""; toast("Reminder set for ${item.remindDate}")
                }
                SectionLabel("Reminders (${sorted.size})")
                if (sorted.isEmpty())
                    Text("Nothing tracked yet — add your best-performing post.",
                        color = Muted, fontSize = 13.sp)
            }
            items(sorted, key = { it.id }, contentType = { "repost" }) { item ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                                color = Ink)
                            Text("${item.platform} · posted ${item.originalDate} · " +
                                "repost ${item.remindDate} (${repostStatus(item.remindDate)})",
                                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                            if (item.note.isNotBlank())
                                Text(item.note, color = Muted, fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 4.dp))
                        }
                        IconButton(onClick = {
                            update { it.copy(repostReminders =
                                it.repostReminders.filter { x -> x.id != item.id }) }
                            toast("Reminder deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton(if (item.done) "Reposted ✓ — tap to reopen" else "Mark reposted",
                        Modifier.fillMaxWidth(), dark = !item.done) {
                        update { data -> data.copy(repostReminders = data.repostReminders.map {
                            if (it.id == item.id) it.copy(done = !it.done) else it }) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Best Time Planner ----------
@Composable
fun BestTimePlannerScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                          back: () -> Unit, toast: (String) -> Unit) {
    var platform by remember { mutableStateOf("Instagram") }
    var perWeek by remember { mutableStateOf("4") }
    var plan by remember { mutableStateOf<List<PlannedSlot>>(emptyList()) }
    Screen("Best Time Planner", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-best-time")) {
            item {
                Intro18("A weekly posting plan using general best-time guidance (the same " +
                    "guidance shown in Calendar) — this planner turns it into dated slots " +
                    "you can push into your Calendar queue.")
                SectionLabel("Platform")
                ChipRow(SOCIAL_PLATFORMS, platform) { platform = it }
                SectionLabel("Posts per week")
                ChipRow((1..7).map { it.toString() }, perWeek) { perWeek = it }
                Spacer(Modifier.height(12.dp))
                Text("Best times for $platform: ${bestTimes(platform).joinToString(" · ")}",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                PillButton("Build my week", Modifier.fillMaxWidth()) {
                    plan = bestTimeWeekPlan(platform, perWeek.toIntOrNull() ?: 4)
                }
                plan.forEach { slot ->
                    CardBox(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        Text("${slot.date.dayOfWeek.name.lowercase()
                            .replaceFirstChar { it.uppercase() }} ${slot.date}",
                            fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                        Text("${slot.timeLabel} · ${slot.platform}", color = Muted, fontSize = 13.sp)
                        Text(slot.idea, color = Ink, fontSize = 14.sp,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                }
                if (plan.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    PillButton("Add plan to Calendar queue", Modifier.fillMaxWidth()) {
                        val existing = d.posts.map { it.caption to it.epochMillis }.toSet()
                        val fresh = plan.mapNotNull { slot ->
                            val epoch = slot.date.atTime(11, 0)
                                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                            val caption = "[${slot.platform} ${slot.timeLabel}] ${slot.idea}"
                            if ((caption to epoch) in existing) null
                            else Post(newId(), caption, listOf(slot.platform),
                                d.activeBrandId, epoch, "Scheduled")
                        }
                        update { it.copy(posts = it.posts + fresh) }
                        toast("${fresh.size} slots added to Calendar queue")
                    }
                    Text("Slots land at 11:00 as editable placeholders — set the exact " +
                        "time and caption in Calendar / Composer.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Giveaway Picker ----------
@Composable
fun GiveawayScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                   back: () -> Unit, toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    var entrants by remember { mutableStateOf(
        "@aisha.creates\n@bishal.marketing\n@sita.shop\n@ram.travels\n@gita.fashion\n@hari.tech") }
    var exclude by remember { mutableStateOf("") }
    var winners by remember { mutableStateOf("1") }
    var backups by remember { mutableStateOf("2") }
    var dupTickets by remember { mutableStateOf("Unique people") }
    var seed by remember { mutableStateOf(System.currentTimeMillis().toString()) }
    var result by remember { mutableStateOf<GiveawayResult?>(null) }
    Screen("Giveaway Picker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-giveaway")) {
            item {
                Intro18("Paste commenters/entrants, draw winners fairly. The seed makes the " +
                    "draw reproducible — share it so anyone can verify the same result.")
                Field(entrants, { entrants = it }, "Entrants — one per line",
                    singleLine = false, minLines = 6)
                Spacer(Modifier.height(10.dp))
                Field(exclude, { exclude = it }, "Exclude (your own accounts, comma separated)")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(winners, { winners = it }, "Winners", Modifier.weight(1f))
                    Field(backups, { backups = it }, "Backups", Modifier.weight(1f))
                }
                SectionLabel("Duplicates")
                ChipRow(listOf("Unique people", "Each entry = ticket"), dupTickets) { dupTickets = it }
                Spacer(Modifier.height(10.dp))
                Field(seed, { seed = it }, "Draw seed (for verification)")
                Spacer(Modifier.height(12.dp))
                PillButton("Pick winners", Modifier.fillMaxWidth()) {
                    val list = parseEntrants(entrants, exclude,
                        dupTickets == "Each entry = ticket")
                    if (list.isEmpty()) { toast("Add entrants first"); return@PillButton }
                    result = pickGiveaway(list, winners.toIntOrNull() ?: 1,
                        backups.toIntOrNull() ?: 0, seed.toLongOrNull() ?: 0L)
                }
                result?.let { r ->
                    CardBox(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                        Text("🏆 Winner${if (r.winners.size == 1) "" else "s"}",
                            fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Ink)
                        r.winners.forEach {
                            Text(it, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                        if (r.backups.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text("Backups: ${r.backups.joinToString(", ")}",
                                color = Muted, fontSize = 14.sp)
                        }
                        Text("${r.entrantCount} unique entrants · seed ${r.seed}",
                            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    val announcement = "🎉 Giveaway winner${if (r.winners.size == 1) "" else "s"}: " +
                        r.winners.joinToString(", ") +
                        (if (r.backups.isNotEmpty()) "\nBackups: ${r.backups.joinToString(", ")}" else "") +
                        "\nDrawn fairly from ${r.entrantCount} entrants (seed ${r.seed}). " +
                        "Thank you everyone who joined!"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy announcement", Modifier.weight(1f)) {
                            clipboard.setText(AnnotatedString(announcement)); toast("Copied")
                        }
                        PillButton("Save draw", Modifier.weight(1f), dark = false) {
                            update { data -> data.copy(savedSnippets = addSnippet(
                                data.savedSnippets, Snippet(newId(), "giveaway-picker",
                                    "Giveaway Picker", announcement, data.activeBrandId,
                                    System.currentTimeMillis()))) }
                            toast("Draw saved")
                        }
                    }
                }
                SavedSnippets("giveaway-picker", d, update, toast)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Link in Bio (HTML export) ----------
@Composable
fun LinkInBioScreen(d: AppData, back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var name by remember { mutableStateOf(d.activeBrand.name) }
    var bio by remember { mutableStateOf("") }
    var links by remember { mutableStateOf(
        "WhatsApp orders | https://wa.me/9779800000000\nInstagram | https://instagram.com/yourbrand\nWebsite | https://yourbrand.com") }
    var theme by remember { mutableStateOf("White") }
    Screen("Link in Bio Page Maker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("extra-link-in-bio")) {
            item {
                Intro18("One clean page with all your links. Export the HTML file and host it " +
                    "anywhere (your website, GitHub Pages, Netlify) — no monthly fee.")
                Field(name, { name = it }, "Name / brand")
                Spacer(Modifier.height(10.dp))
                Field(bio, { bio = it }, "Short bio", singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Field(links, { links = it }, "Links — Label | URL, one per line",
                    singleLine = false, minLines = 5)
                SectionLabel("Theme")
                ChipRow(listOf("White", "Black"), theme) { theme = it }
                SectionLabel("Preview")
                val parsed = parseLinkLines(links)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(if (theme == "Black") Color(0xFF111111) else Color.White)
                    .border(1.dp, Hairline, RoundedCornerShape(24.dp)).padding(22.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.size(64.dp).clip(CircleShape)
                            .background(if (theme == "Black") Color.White else Ink),
                            Alignment.Center) {
                            Text(name.trim().firstOrNull()?.uppercase() ?: "D",
                                color = if (theme == "Black") Ink else Color.White,
                                fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(name.ifBlank { "Your name" },
                            color = if (theme == "Black") Color.White else Ink,
                            fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        if (bio.isNotBlank()) Text(bio,
                            color = if (theme == "Black") Color(0xFFA3A3A3) else Muted,
                            fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                        Spacer(Modifier.height(14.dp))
                        parsed.forEach { (label, _) ->
                            Box(Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (theme == "Black") Color(0xFF1C1C1C) else Soft)
                                .border(1.dp, Hairline, RoundedCornerShape(50))
                                .padding(vertical = 13.dp), Alignment.Center) {
                                Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                                    color = if (theme == "Black") Color.White else Ink)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                PillButton("Export HTML page", Modifier.fillMaxWidth()) {
                    if (name.isBlank() || parsed.isEmpty()) {
                        toast("Name and at least one link needed"); return@PillButton
                    }
                    shareHtmlFile(context,
                        linkInBioHtml(name.trim(), bio.trim(), parsed, theme == "Black"),
                        "link-in-bio.html", toast)
                }
                Spacer(Modifier.height(8.dp))
                PillButton("Copy HTML code", Modifier.fillMaxWidth(), dark = false) {
                    clipboard.setText(AnnotatedString(
                        linkInBioHtml(name.trim(), bio.trim(), parsed, theme == "Black")))
                    toast("HTML copied")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
