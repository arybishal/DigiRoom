package com.digitalroom.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

// =====================================================================
// Changes #12 + #13 — Plagiarism / originality check (in the Article
// Writer AND as a standalone tool, one shared engine) + URL Shortener.
//
// HONESTY RULES (do not weaken):
//  * The local check compares ONLY against the user's own saved drafts
//    and posts on this phone: word n-gram similarity always, plus —
//    when the optional MiniLM model is downloaded (MiniLm.kt) —
//    on-device semantic (meaning) similarity that also catches
//    paraphrased reuse. Neither searches Google, the web, or any
//    plagiarism database, and the UI says so wherever a score is shown.
//  * The optional AI analysis is the model's opinion about generic /
//    copied-sounding phrasing. It cannot verify web sources and must
//    never be presented as proof of plagiarism or originality.
//  * The shortener sends the long URL to the chosen free third-party
//    service (is.gd / v.gd / TinyURL, no API key). Errors from those
//    services are shown as-is, never faked as success.
// =====================================================================

// ---------- Plagiarism engine (pure, unit-tested) ----------

data class PlagiarismSource(val id: String, val title: String, val kind: String, val text: String)

data class FlaggedSentence(
    val sentence: String,
    val similarityPercent: Int,
    val sourceTitle: String,
    val sourceKind: String,
    /** Cosine % vs the closest own-content sentence when MiniLM ran, else null. */
    val semanticPercent: Int? = null,
    /** True when only the semantic check caught this sentence (reworded copy);
     *  similarityPercent then holds the cosine %. */
    val semanticOnly: Boolean = false
)

data class SourceMatch(val title: String, val kind: String, val similarityPercent: Int)

data class PlagiarismReport(
    val similarityPercent: Int,          // local n-gram similarity vs own drafts/posts
    val sourcesCompared: Int,
    val wordCount: Int,
    val sentences: List<String>,
    val flagged: List<FlaggedSentence>,
    val matchedSources: List<SourceMatch>,
    val checkedAt: Long = System.currentTimeMillis(),
    /**
     * MiniLM semantic score: % of checked sentences whose meaning closely
     * matches a sentence in the user's own drafts/posts. Null when the
     * model is not downloaded (n-gram only) or could not run.
     */
    val semanticPercent: Int? = null,
    val semanticFlaggedCount: Int = 0,
    /** True when inference caps trimmed very long text / a huge library. */
    val semanticTruncated: Boolean = false,
    /** Why the semantic check did not run, when the model is present but failed. */
    val semanticError: String? = null
) {
    /**
     * Gate rule (#12): warn above 30% local similarity — exact-phrase or
     * semantic, whichever catches it. Never hard-blocks.
     */
    val needsWarning: Boolean get() = similarityPercent > PLAGIARISM_WARN_PERCENT ||
        (semanticPercent ?: 0) > SEMANTIC_WARN_PERCENT
}

const val PLAGIARISM_WARN_PERCENT = 30
const val PLAGIARISM_NGRAM = 5

/** Lowercase word tokens; markdown, URLs and punctuation stripped. */
fun plagiarismWords(text: String): List<String> {
    val cleaned = text
        .replace(Regex("!\\[[^]]*]\\([^)]*\\)"), " ")          // markdown images
        .replace(Regex("\\[([^]]*)]\\([^)]*\\)"), "$1")        // markdown links keep label
        .replace(Regex("https?://\\S+"), " ")
        .lowercase()
    return Regex("[\\p{L}\\p{N}]+").findAll(cleaned).map { it.value }.toList()
}

/** Word n-grams. Short texts (< n words) fall back to one whole-text gram. */
fun wordNgrams(words: List<String>, n: Int = PLAGIARISM_NGRAM): Set<String> = when {
    words.isEmpty() -> emptySet()
    words.size < n -> if (words.size >= 3) setOf(words.joinToString(" ")) else emptySet()
    else -> (0..words.size - n).map { words.subList(it, it + n).joinToString(" ") }.toSet()
}

/** Split into display sentences, markdown markers removed. */
fun splitSentences(text: String): List<String> {
    val out = mutableListOf<String>()
    for (rawLine in text.lines()) {
        val line = rawLine
            .replace(Regex("!\\[[^]]*]\\([^)]*\\)"), " ")
            .replace(Regex("\\[([^]]*)]\\([^)]*\\)"), "$1")
            .replace(Regex("^\\s*#{1,6}\\s*"), "")
            .replace(Regex("^\\s*(?:[-*+]|\\d+[.)])\\s+"), "")
            .replace("**", "").replace("__", "").replace("`", "")
            .trim()
        if (line.isBlank()) continue
        line.split(Regex("(?<=[.!?।])\\s+(?=[\"'“(]?[\\p{L}\\p{N}])"))
            .map { it.trim() }
            .filter { plagiarismWords(it).size >= 2 }
            .forEach { out += it }
    }
    return out
}

/**
 * Local similarity of [text] against [sources] (the user's own drafts /
 * posts). Score = % of the text's distinct 5-word phrases that also
 * appear in at least one source. A sentence is flagged when >= 40% of
 * its phrases match one source.
 */
fun analyzePlagiarism(
    text: String,
    sources: List<PlagiarismSource>,
    checkedAt: Long = System.currentTimeMillis()
): PlagiarismReport {
    val words = plagiarismWords(text)
    val grams = wordNgrams(words)
    val sentences = splitSentences(text)
    if (grams.isEmpty() || sources.isEmpty()) {
        return PlagiarismReport(0, sources.size, words.size, sentences,
            emptyList(), emptyList(), checkedAt)
    }
    val sourceGrams = sources.map { it to wordNgrams(plagiarismWords(it.text)) }
        .filter { it.second.isNotEmpty() }
    val union = HashSet<String>().apply { sourceGrams.forEach { addAll(it.second) } }
    val overall = (grams.count { it in union } * 100.0 / grams.size).roundToInt()

    val matched = sourceGrams.map { (src, sg) ->
        SourceMatch(src.title, src.kind,
            (grams.count { it in sg } * 100.0 / grams.size).roundToInt())
    }.filter { it.similarityPercent > 0 }
        .sortedByDescending { it.similarityPercent }.take(10)

    val flagged = sentences.mapNotNull { sentence ->
        val sWords = plagiarismWords(sentence)
        if (sWords.size < PLAGIARISM_NGRAM) return@mapNotNull null
        val sGrams = wordNgrams(sWords)
        if (sGrams.isEmpty()) return@mapNotNull null
        var best: Pair<PlagiarismSource, Int>? = null
        for ((src, sg) in sourceGrams) {
            val pct = (sGrams.count { it in sg } * 100.0 / sGrams.size).roundToInt()
            if (best == null || pct > best.second) best = src to pct
        }
        val b = best ?: return@mapNotNull null
        if (b.second >= 40) FlaggedSentence(sentence, b.second, b.first.title, b.first.kind)
        else null
    }
    return PlagiarismReport(overall, sources.size, words.size, sentences,
        flagged, matched, checkedAt)
}

/** Sources = the user's own saved drafts + posts. [excludeDraftId] = the draft being checked. */
fun plagiarismSources(d: AppData, excludeDraftId: String? = null): List<PlagiarismSource> =
    d.drafts.filter { it.id != excludeDraftId && it.body.isNotBlank() }
        .map { PlagiarismSource(it.id, it.title.ifBlank { "Untitled draft" }, "Draft", it.title + "\n" + it.body) } +
    d.posts.filter { it.caption.isNotBlank() }
        .map { PlagiarismSource(it.id, it.caption.take(60), "Saved post", it.caption) }

/** Fold a MiniLM semantic result into an n-gram report (pure, unit-tested). */
fun mergeSemanticResult(report: PlagiarismReport, semantic: SemanticResult): PlagiarismReport {
    val bySentence = semantic.flagged.associateBy { it.sentence }
    val merged = report.flagged.map { f ->
        val sem = bySentence[f.sentence]
        if (sem == null) f else f.copy(semanticPercent = sem.cosinePercent)
    } + semantic.flagged
        .filter { sem -> report.flagged.none { it.sentence == sem.sentence } }
        .map { sem ->
            FlaggedSentence(sem.sentence, sem.cosinePercent, sem.sourceTitle,
                sem.sourceKind, semanticPercent = sem.cosinePercent, semanticOnly = true)
        }
    return report.copy(
        flagged = merged,
        semanticPercent = semantic.percent,
        semanticFlaggedCount = semantic.flagged.size,
        semanticTruncated = semantic.truncated,
        semanticError = null)
}

/** Local (no-AI) rewrite guidance shown with every report. */
fun localRewriteSuggestions(report: PlagiarismReport): List<String> = buildList {
    if (report.flagged.isNotEmpty()) {
        add("Rewrite each highlighted sentence in your own structure — change the order of ideas, not just single words.")
        add("Add your own example, experience, price or local detail that only you would write.")
        add("If a line must stay word-for-word, put it in quotes and name the source.")
        add("Merge two short copied sentences into one, or split one long sentence into two.")
    } else {
        add("No sentence closely matches your saved drafts/posts. Still read it once for generic, template-sounding lines.")
        add("Add one personal example or local detail to make it clearly yours.")
    }
}

// ---------- AI originality analysis (opinion, never proof) ----------

data class AiOriginality(
    val risk: String,                    // Low | Medium | High | Unknown
    val flagged: List<String>,
    val notes: String,
    val suggestions: List<String>
) {
    val needsWarning: Boolean get() = risk == "Medium" || risk == "High" || flagged.isNotEmpty()
}

fun aiOriginalityPrompt(text: String): String = """
    You are reviewing a draft for ORIGINALITY RISK only. You cannot browse the web and you have
    no plagiarism database, so you must NOT claim this text is copied from, or cleared against,
    any website or source. Judge only: generic/template-sounding phrasing, lines that read like
    copied marketing copy, repeated internal phrasing, and sentences a reader would find unoriginal.
    Reply in EXACTLY this format and nothing else:
    RISK: Low OR Medium OR High
    FLAGGED:
    - copy each risky sentence exactly as written (max 8), or "- none"
    NOTES:
    2-3 short honest sentences about what sounds generic or original. Say clearly this is an
    opinion, not a web plagiarism check.
    SUGGESTIONS:
    - 3 short rewrite suggestions, or "- none"
    Draft:
    ${text.take(12000)}
""".trimIndent()

fun parseAiOriginality(raw: String): AiOriginality {
    var section = ""
    var risk = "Unknown"
    val flagged = mutableListOf<String>()
    val notes = StringBuilder()
    val suggestions = mutableListOf<String>()
    for (line in raw.lines()) {
        val t = line.trim()
        when {
            t.startsWith("RISK:", true) -> {
                val v = t.substringAfter(":").trim().lowercase()
                risk = when {
                    v.startsWith("high") -> "High"
                    v.startsWith("medium") -> "Medium"
                    v.startsWith("low") -> "Low"
                    else -> "Unknown"
                }
            }
            t.equals("FLAGGED:", true) -> section = "flagged"
            t.equals("NOTES:", true) -> section = "notes"
            t.equals("SUGGESTIONS:", true) -> section = "suggestions"
            t.isBlank() -> {}
            section == "flagged" -> {
                val item = t.removePrefix("-").removePrefix("•").trim().trim('"')
                if (item.isNotBlank() && !item.equals("none", true)) flagged += item
            }
            section == "suggestions" -> {
                val item = t.removePrefix("-").removePrefix("•").trim()
                if (item.isNotBlank() && !item.equals("none", true)) suggestions += item
            }
            section == "notes" -> notes.appendLine(t)
            else -> notes.appendLine(t)
        }
    }
    return AiOriginality(risk, flagged.take(8), notes.toString().trim(), suggestions.take(6))
}

fun aiRewriteFlaggedPrompt(sentences: List<String>): String = """
    Rewrite each numbered sentence below in completely fresh wording and sentence structure.
    Keep the same meaning and facts, invent nothing, keep the same language as each sentence.
    Output ONLY a numbered list with exactly ${sentences.size} items, in the same order.
    ${sentences.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")}
""".trimIndent()

/** Replace flagged sentences with their rewrites. Returns new text + how many were applied. */
fun applySentenceRewrites(
    text: String, flagged: List<FlaggedSentence>, rewrites: List<String>
): Pair<String, Int> {
    if (rewrites.size != flagged.size) return text to 0
    var out = text
    var applied = 0
    flagged.forEachIndexed { i, f ->
        val replacement = rewrites[i].trim()
        if (replacement.isNotBlank() && out.contains(f.sentence)) {
            out = out.replaceFirst(f.sentence, replacement)
            applied++
        }
    }
    return out to applied
}

data class PlagiarismCheckOutcome(
    val report: PlagiarismReport,
    val ai: AiOriginality?,
    val aiError: String?
)

/** Shared check used by the Article Writer and the standalone tool. */
suspend fun runPlagiarismCheck(
    d: AppData, text: String, excludeDraftId: String?, includeAi: Boolean,
    context: android.content.Context? = null
): PlagiarismCheckOutcome {
    // Semantic (MiniLM) runs when the model is downloaded; the Article
    // Writer call site passes no Context, so fall back to the one the
    // plagiarism UI registered (it is on screen before any check runs).
    val ctx = context ?: MiniLmEngine.registeredContext()
    val report = withContext(Dispatchers.Default) {
        val sources = plagiarismSources(d, excludeDraftId)
        val base = analyzePlagiarism(text, sources)
        if (ctx == null || sources.isEmpty() || base.sentences.isEmpty() ||
            !miniLmDownloaded(ctx)) {
            base
        } else {
            try {
                val embedder = MiniLmEngine.embedder(ctx)
                mergeSemanticResult(base, analyzeSemantic(text, sources) { embedder.embed(it) })
            } catch (e: Exception) {
                // Honest fallback: exact-phrase score still stands, and the
                // report says the semantic check could not run.
                base.copy(semanticError =
                    "Semantic (MiniLM) check could not run on this device " +
                        "(${e.message ?: "model error"}) — exact-phrase score only. " +
                        "You can delete and re-download the model in the Plagiarism Checker.")
            }
        }
    }
    if (!includeAi) return PlagiarismCheckOutcome(report, null, null)
    if (!aiReady(d)) return PlagiarismCheckOutcome(report, null,
        "AI analysis skipped — add your ${d.defaultTextProvider} key + model in Workspace to enable it.")
    val provider = d.defaultTextProvider
    return when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
        d.selectedModels[provider] ?: "", aiOriginalityPrompt(text),
        feature = "Plagiarism check")) {
        is Ai.Result.Ok -> PlagiarismCheckOutcome(report, parseAiOriginality(r.value), null)
        is Ai.Result.Err -> PlagiarismCheckOutcome(report, null, "AI analysis failed: ${r.message}")
    }
}

/** AI rewrite of flagged sentences via the default provider. */
suspend fun runAiRewriteFlagged(
    d: AppData, flagged: List<FlaggedSentence>
): Ai.Result<List<String>> {
    if (!aiReady(d)) return Ai.Result.Err(
        "Add your ${d.defaultTextProvider} key + model in Workspace to use AI rewrite.")
    val provider = d.defaultTextProvider
    return when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
        d.selectedModels[provider] ?: "",
        aiRewriteFlaggedPrompt(flagged.map { it.sentence }),
        feature = "Plagiarism rewrite")) {
        is Ai.Result.Ok -> {
            val items = parseListItems(r.value, flagged.size)
            if (items.size == flagged.size) Ai.Result.Ok(items)
            else Ai.Result.Err("AI rewrite could not be matched to the flagged sentences — try again.")
        }
        is Ai.Result.Err -> r
    }
}

fun plagiarismSummaryText(report: PlagiarismReport, ai: AiOriginality?): String = buildString {
    appendLine("Originality check — ${report.similarityPercent}% exact-phrase similarity" +
        (report.semanticPercent?.let { ", $it% semantic (meaning) similarity" } ?: ""))
    appendLine("Compared against ${report.sourcesCompared} of your own saved drafts/posts " +
        "(${report.wordCount} words checked). This is NOT a web/Google plagiarism database check.")
    if (report.semanticPercent != null)
        appendLine("Semantic score is from the on-device MiniLM model vs your own content " +
            "(${report.semanticFlaggedCount} sentence(s) closely matching in meaning" +
            (if (report.semanticTruncated) "; very long text/library was trimmed for speed" else "") + ").")
    report.semanticError?.let { appendLine(it) }
    if (report.matchedSources.isNotEmpty()) {
        appendLine("Closest matches:")
        report.matchedSources.forEach { appendLine("- ${it.kind}: ${it.title} (${it.similarityPercent}%)") }
    }
    if (report.flagged.isNotEmpty()) {
        appendLine("Flagged sentences:")
        report.flagged.forEach { appendLine("- (${it.similarityPercent}% " +
            (if (it.semanticOnly) "semantic meaning match" else "similar") +
            " vs ${it.sourceKind} “${it.sourceTitle}”) ${it.sentence}") }
    }
    ai?.let {
        appendLine("AI originality opinion: ${it.risk} risk (opinion only, not proof).")
        if (it.notes.isNotBlank()) appendLine(it.notes)
    }
}.trim()

// ---------- Shared report UI (Article Writer + standalone tool) ----------

val HighlightBg = Color(0xFFFFF3C4)

@Composable
fun PlagiarismHonestyNote() {
    val context = LocalContext.current
    // Lets the shared engine (incl. the Article Writer, whose call site
    // has no Context) find the downloaded MiniLM model. See MiniLm.kt.
    SideEffect { MiniLmEngine.registerContext(context) }
    Text("Local check compares only your own saved drafts & posts on this phone " +
        "(exact phrases, plus meaning when the MiniLM model is downloaded). " +
        "It does not search Google, the web, or a plagiarism database. " +
        "AI analysis is an opinion about generic/copied-sounding phrasing — not proof.",
        color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
fun PlagiarismReportCard(
    report: PlagiarismReport,
    ai: AiOriginality?,
    aiError: String?,
    aiReadyFlag: Boolean,
    rewriting: Boolean,
    rewrites: List<String>,
    onAiCheck: (() -> Unit)? = null,
    onRewrite: (() -> Unit)? = null,
    onApplyRewrites: (() -> Unit)? = null,
    toast: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val flaggedSet = remember(report) { report.flagged.map { it.sentence }.toSet() }
    val context = LocalContext.current
    val miniLmPresent = remember(report) { miniLmDownloaded(context) }
    CardBox(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${report.similarityPercent}%", fontSize = 34.sp,
                    fontWeight = FontWeight.Bold, color = Ink)
                Text("exact-phrase similarity vs your drafts/posts",
                    color = Muted, fontSize = 12.sp)
            }
            if (report.semanticPercent != null) {
                Column(Modifier.weight(1f)) {
                    Text("${report.semanticPercent}%", fontSize = 34.sp,
                        fontWeight = FontWeight.Bold, color = Ink)
                    Text("semantic (meaning) similarity — MiniLM on-device",
                        color = Muted, fontSize = 12.sp)
                }
            }
            Chip(when {
                report.needsWarning -> "Needs rewrite"
                report.similarityPercent > 10 ||
                    (report.semanticPercent ?: 0) > 10 -> "Some overlap"
                else -> "Looks original"
            }, report.needsWarning) {}
        }
        if (report.semanticPercent == null && report.semanticError == null && !miniLmPresent) {
            Spacer(Modifier.height(8.dp))
            Text("Semantic paraphrase check is off — download the MiniLM model " +
                "($MINILM_SIZE_LABEL) in Tools → Plagiarism Checker to also catch " +
                "reworded copying of your own content.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        report.semanticError?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        if (report.semanticPercent != null) {
            Spacer(Modifier.height(8.dp))
            Text("${report.semanticFlaggedCount} sentence(s) closely match your own " +
                "content in meaning (MiniLM, on-device, vs your drafts/posts only — " +
                "not a web database)." +
                (if (report.semanticTruncated)
                    " Very long text/library was trimmed for speed." else ""),
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("${report.sourcesCompared} saved drafts/posts compared · ${report.wordCount} words · " +
            "${report.flagged.size} flagged sentence${if (report.flagged.size == 1) "" else "s"}",
            color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        PlagiarismHonestyNote()
        if (report.matchedSources.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Closest matches in your own content", fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp, color = Ink)
            report.matchedSources.forEach { m ->
                Text("• ${m.kind}: ${m.title} — ${m.similarityPercent}%",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        if (report.sentences.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Highlighted text (flagged sentences marked)", fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp, color = Ink)
            Spacer(Modifier.height(6.dp))
            val shown = remember(report) {
                val joined = report.sentences.joinToString(" ")
                if (joined.length > 12000) joined.take(12000) else joined
            }
            val annotated = remember(report, shown) {
                buildAnnotatedString {
                    var first = true
                    for (s in report.sentences) {
                        if (length >= shown.length) break
                        if (!first) append(" ")
                        first = false
                        if (s in flaggedSet) {
                            withStyle(SpanStyle(background = HighlightBg,
                                fontWeight = FontWeight.SemiBold)) { append(s) }
                        } else append(s)
                    }
                }
            }
            Text(annotated, fontSize = 13.sp, lineHeight = 19.sp, color = Ink)
            if (report.sentences.joinToString(" ").length > 12000)
                Text("Preview trimmed — flagged sentences below are complete.",
                    color = Muted, fontSize = 12.sp)
        }
        if (report.flagged.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Flagged sentences", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
            report.flagged.forEach { f ->
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(HighlightBg).padding(12.dp)) {
                    Column {
                        Text(f.sentence, fontSize = 13.sp, lineHeight = 18.sp, color = Ink)
                        Text(if (f.semanticOnly)
                                "${f.similarityPercent}% meaning match (reworded) with " +
                                    "${f.sourceKind}: ${f.sourceTitle} — MiniLM on-device"
                            else "${f.similarityPercent}% similar to ${f.sourceKind}: ${f.sourceTitle}" +
                                (f.semanticPercent?.let { " · $it% meaning match" } ?: ""),
                            color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Rewrite suggestions", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
        localRewriteSuggestions(report).forEach {
            Text("• $it", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        // AI section
        Spacer(Modifier.height(12.dp))
        Text("AI originality analysis", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
        when {
            ai != null -> {
                Text("Risk opinion: ${ai.risk} (opinion only — the AI cannot check web sources)",
                    color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
                if (ai.flagged.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    ai.flagged.forEach { s ->
                        Box(Modifier.fillMaxWidth().padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(16.dp)).background(HighlightBg).padding(12.dp)) {
                            Text(s, fontSize = 13.sp, lineHeight = 18.sp, color = Ink)
                        }
                    }
                }
                if (ai.notes.isNotBlank())
                    Text(ai.notes, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                ai.suggestions.forEach {
                    Text("• $it", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            aiError != null -> Text(aiError, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            onAiCheck != null && aiReadyFlag ->
                PillButton("Run AI originality analysis", Modifier.fillMaxWidth(), dark = false) { onAiCheck() }
            else -> Text("Add your AI key + model in Workspace to enable AI originality analysis.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        if (report.flagged.isNotEmpty() && onRewrite != null) {
            Spacer(Modifier.height(12.dp))
            if (aiReadyFlag) {
                PillButton(if (rewriting) "Rewriting…" else "AI rewrite flagged sentences",
                    Modifier.fillMaxWidth()) { if (!rewriting) onRewrite() }
            } else {
                Text("AI rewrite needs your AI key + model in Workspace. " +
                    "The suggestions above work without AI.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        if (rewrites.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Rewritten sentences", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
            rewrites.forEachIndexed { i, r ->
                Text("${i + 1}. $r", fontSize = 13.sp, lineHeight = 18.sp, color = Ink,
                    modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onApplyRewrites != null)
                    PillButton("Apply rewrites", Modifier.weight(1f)) { onApplyRewrites() }
                PillButton("Copy rewrites", Modifier.weight(1f), dark = false) {
                    clipboard.setText(AnnotatedString(
                        rewrites.mapIndexed { i, r -> "${i + 1}. $r" }.joinToString("\n")))
                    toast("Rewrites copied")
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        PillButton("Copy check summary", Modifier.fillMaxWidth(), dark = false) {
            clipboard.setText(AnnotatedString(plagiarismSummaryText(report, ai)))
            toast("Summary copied")
        }
    }
}

// ---------- Standalone Plagiarism Checker tool (#13) ----------

@Composable
fun PlagiarismCheckerScreen(
    d: AppData, update: ((AppData) -> AppData) -> Unit,
    back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var pickedDraftId by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<PlagiarismReport?>(null) }
    var checkedText by remember { mutableStateOf("") }
    var ai by remember { mutableStateOf<AiOriginality?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var rewriting by remember { mutableStateOf(false) }
    var rewrites by remember { mutableStateOf<List<String>>(emptyList()) }

    fun check(includeAi: Boolean) {
        if (text.isBlank()) { toast("Paste text or pick a draft first"); return }
        if (checking) return
        checking = true; rewrites = emptyList()
        val snapshot = text
        scope.launch {
            val outcome = runPlagiarismCheck(d, snapshot, pickedDraftId, includeAi, context)
            report = outcome.report; ai = outcome.ai; aiError = outcome.aiError
            checkedText = snapshot
            // Save the result on the picked draft when the text is unchanged.
            val draftId = pickedDraftId
            if (draftId != null && d.drafts.any { it.id == draftId && it.body == snapshot }) {
                update { data -> data.copy(drafts = data.drafts.map { dr ->
                    if (dr.id == draftId) dr.copy(
                        plagiarismSimilarity = outcome.report.similarityPercent,
                        plagiarismCheckedAt = outcome.report.checkedAt,
                        plagiarismAiRisk = outcome.ai?.risk ?: dr.plagiarismAiRisk,
                        plagiarismFlaggedCount = outcome.report.flagged.size)
                    else dr }) }
            }
            checking = false
        }
    }

    Screen("Plagiarism Checker", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("plagiarism-checker")) {
            item {
                Text("Check how similar a text is to your own saved drafts & posts, " +
                    "with flagged sentences highlighted and rewrite help.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(8.dp))
                PlagiarismHonestyNote()
                Spacer(Modifier.height(12.dp))
                MiniLmModelCard(toast)
                if (d.drafts.isNotEmpty()) {
                    SectionLabel("Pick a draft")
                    d.drafts.take(10).forEach { dr ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (pickedDraftId == dr.id) AccentSoft else Soft)
                            .clickable {
                                pickedDraftId = dr.id; text = dr.body
                                report = null; ai = null; aiError = null; rewrites = emptyList()
                            }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Article, null, tint = Ink, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(dr.title.ifBlank { "Untitled" }, fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp, color = Ink, maxLines = 1)
                                Text(fmtDateTime(dr.updated) +
                                    if (dr.plagiarismSimilarity >= 0)
                                        " · last check ${dr.plagiarismSimilarity}% local similarity" else "",
                                    color = Muted, fontSize = 12.sp)
                            }
                            if (pickedDraftId == dr.id)
                                Icon(Icons.Filled.CheckCircle, "Selected", tint = Ink)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                SectionLabel("Text to check")
                Field(text, { text = it; if (pickedDraftId != null &&
                    d.drafts.firstOrNull { x -> x.id == pickedDraftId }?.body != it) pickedDraftId = null },
                    "Paste your article / caption here", singleLine = false, minLines = 8)
                Spacer(Modifier.height(12.dp))
                PillButton(if (checking) "Checking…" else "Check originality",
                    Modifier.fillMaxWidth()) { check(includeAi = true) }
                if (!aiReady(d)) {
                    Spacer(Modifier.height(10.dp))
                    Text("Local check works without AI. Add your ${d.defaultTextProvider} key + model " +
                        "for the AI originality opinion and AI rewrite.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    PillButton("Go to Workspace", Modifier.fillMaxWidth(), dark = false) { goWorkspace() }
                }
                if (report != null && checkedText != text) {
                    Spacer(Modifier.height(10.dp))
                    Text("Text changed since the last check — run the check again for a fresh score.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.height(14.dp))
            }
            item {
                report?.let { r ->
                    PlagiarismReportCard(r, ai, aiError, aiReady(d), rewriting, rewrites,
                        onAiCheck = { check(includeAi = true) },
                        onRewrite = {
                            rewriting = true
                            scope.launch {
                                when (val res = runAiRewriteFlagged(d, r.flagged)) {
                                    is Ai.Result.Ok -> rewrites = res.value
                                    is Ai.Result.Err -> toast(res.message)
                                }
                                rewriting = false
                            }
                        },
                        onApplyRewrites = {
                            val (newText, applied) = applySentenceRewrites(text, r.flagged, rewrites)
                            if (applied > 0) {
                                text = newText; pickedDraftId = null
                                toast("Applied $applied rewrite${if (applied == 1) "" else "s"} — check again")
                            } else toast("Rewrites could not be matched into the text — copy them instead")
                        },
                        toast = toast)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- URL Shortener (#13): is.gd / v.gd / TinyURL, free, no key ----------

enum class ShortenerProvider(val label: String, val host: String, val aliasParam: String) {
    IsGd("is.gd", "is.gd", "shorturl"),
    VGd("v.gd", "v.gd", "shorturl"),
    TinyUrl("TinyURL", "tinyurl.com", "alias")
}

/** Normalise user input to an http(s) URL, or null if it cannot be one. */
fun normalizeLongUrl(input: String): String? {
    var u = input.trim()
    if (u.isBlank() || u.any { it.isWhitespace() }) return null
    if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) u = "https://$u"
    val parsed = try { URL(u) } catch (_: Exception) { return null }
    if (parsed.protocol != "http" && parsed.protocol != "https") return null
    val host = parsed.host ?: return null
    if (!host.contains(".") && host != "localhost") return null
    return u
}

fun validShortAlias(alias: String): Boolean =
    alias.isBlank() || Regex("[A-Za-z0-9_-]{3,30}").matches(alias.trim())

/** Build the provider create URL. Null when the long URL or alias is invalid. */
fun buildShortenerUrl(provider: ShortenerProvider, longUrl: String, alias: String): String? {
    val normalized = normalizeLongUrl(longUrl) ?: return null
    val a = alias.trim()
    if (!validShortAlias(a)) return null
    val enc = URLEncoder.encode(normalized, "UTF-8")
    val base = when (provider) {
        ShortenerProvider.IsGd -> "https://is.gd/create.php?format=simple&url=$enc"
        ShortenerProvider.VGd -> "https://v.gd/create.php?format=simple&url=$enc"
        ShortenerProvider.TinyUrl -> "https://tinyurl.com/api-create.php?url=$enc"
    }
    return if (a.isBlank()) base
        else base + "&${provider.aliasParam}=" + URLEncoder.encode(a, "UTF-8")
}

/**
 * Parse a provider response. Success = a bare short URL.
 * is.gd/v.gd answer errors as plain text ("Error: …"), TinyURL as
 * "Error" text — both are surfaced honestly, never as a fake link.
 */
fun parseShortenerResponse(provider: ShortenerProvider, httpCode: Int, body: String): Ai.Result<String> {
    val t = body.trim()
    val firstLine = t.lineSequence().firstOrNull()?.trim().orEmpty()
    if (httpCode in 200..299 && firstLine.startsWith("http") && !firstLine.any { it.isWhitespace() }) {
        return Ai.Result.Ok(firstLine)
    }
    val detail = when {
        t.isBlank() -> "empty response"
        t.length > 200 -> t.take(200) + "…"
        else -> t
    }
    return Ai.Result.Err("${provider.label} could not shorten this link" +
        (if (httpCode !in 200..299) " (HTTP $httpCode)" else "") + ": $detail")
}

suspend fun shortenUrl(
    provider: ShortenerProvider, longUrl: String, alias: String
): Ai.Result<String> = withContext(Dispatchers.IO) {
    val requestUrl = buildShortenerUrl(provider, longUrl, alias)
        ?: return@withContext Ai.Result.Err(
            if (normalizeLongUrl(longUrl) == null)
                "That does not look like a valid web link. Example: https://yourwebsite.com/page"
            else "Custom alias must be 3-30 letters, numbers, - or _.")
    try {
        val conn = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("User-Agent", "DigitalRoom Android")
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        parseShortenerResponse(provider, code, body)
    } catch (e: Exception) {
        Ai.Result.Err("Could not reach ${provider.label} — check your internet and try again. (${e.message ?: "network error"})")
    }
}

@Composable
fun UrlShortenerScreen(
    d: AppData, update: ((AppData) -> AppData) -> Unit,
    back: () -> Unit, toast: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var longUrl by remember { mutableStateOf("") }
    var alias by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf(ShortenerProvider.IsGd) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ShortLink?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val qr = remember(result?.shortUrl) {
        result?.shortUrl?.let { qrBitmap(it) }
    }

    fun shorten() {
        if (busy) return
        if (normalizeLongUrl(longUrl) == null) {
            error = "That does not look like a valid web link. Example: https://yourwebsite.com/page"
            return
        }
        if (!validShortAlias(alias)) {
            error = "Custom alias must be 3-30 letters, numbers, - or _ (or leave it empty)."
            return
        }
        busy = true; error = null
        scope.launch {
            when (val r = shortenUrl(provider, longUrl, alias)) {
                is Ai.Result.Ok -> {
                    val link = ShortLink(newId(), normalizeLongUrl(longUrl) ?: longUrl.trim(),
                        r.value, provider.label, alias.trim(), System.currentTimeMillis())
                    result = link
                    update { it.copy(shortLinks =
                        (listOf(link) + it.shortLinks.filter { x -> x.shortUrl != link.shortUrl })
                            .take(100)) }
                    toast("Short link created")
                }
                is Ai.Result.Err -> error = r.message
            }
            busy = false
        }
    }

    Screen("URL Shortener", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("url-shortener")) {
            item {
                Text("Turn a long link into a short one for captions, WhatsApp and posters. " +
                    "Free services, no API key needed.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Field(longUrl, { longUrl = it }, "Long URL (https://…)")
                Spacer(Modifier.height(10.dp))
                Field(alias, { alias = it }, "Custom alias (optional, e.g. dashain-offer)")
                Text("Alias works on is.gd, v.gd and TinyURL when the name is still free. " +
                    "If it is taken, the service returns an error and nothing is created.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 8.dp))
                SectionLabel("Service")
                ChipRow(ShortenerProvider.entries.map { it.label }, provider.label) { label ->
                    provider = ShortenerProvider.entries.first { it.label == label }
                }
                Spacer(Modifier.height(14.dp))
                PillButton(if (busy) "Shortening…" else "Shorten link",
                    Modifier.fillMaxWidth()) { shorten() }
                if (busy) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent, trackColor = Hairline)
                }
                error?.let {
                    Spacer(Modifier.height(12.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(it, color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                result?.let { link ->
                    Spacer(Modifier.height(14.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Your short link", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text(link.shortUrl, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink,
                            modifier = Modifier.padding(vertical = 6.dp))
                        Text("→ ${link.longUrl}", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                        Text("via ${link.provider}", color = Muted, fontSize = 12.sp)
                        if (qr != null) {
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                                Image(qr.asImageBitmap(), "QR code for ${link.shortUrl}",
                                    Modifier.size(200.dp).clip(RoundedCornerShape(20.dp))
                                        .background(Color.White).padding(12.dp))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("Copy", Modifier.weight(1f)) {
                                clipboard.setText(AnnotatedString(link.shortUrl)); toast("Copied") }
                            PillButton("Share", Modifier.weight(1f), dark = false) {
                                shareText(context, link.shortUrl, "Share short link") }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Honest note: your long URL is sent to ${provider.label} to create the link, " +
                    "and anyone with the short link can open it. Do not shorten private or " +
                    "password-protected links. Free services can rate-limit or go down — " +
                    "try another service if one fails.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                SectionLabel("History")
                if (d.shortLinks.isEmpty())
                    Text("No short links yet — created links are saved here.",
                        color = Muted, fontSize = 13.sp)
            }
            items(d.shortLinks, key = { it.id }, contentType = { "shortLink" }) { link ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text(link.shortUrl, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                    Text("→ ${link.longUrl}", color = Muted, fontSize = 12.sp,
                        lineHeight = 16.sp, maxLines = 2)
                    Text("${link.provider} · ${fmtDateTime(link.createdAt)}",
                        color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        PillButton("Copy", Modifier.weight(1f), dark = false) {
                            clipboard.setText(AnnotatedString(link.shortUrl)); toast("Copied") }
                        PillButton("Share", Modifier.weight(1f), dark = false) {
                            shareText(context, link.shortUrl, "Share short link") }
                        IconButton(onClick = {
                            update { it.copy(shortLinks = it.shortLinks.filter { x -> x.id != link.id }) }
                            if (result?.id == link.id) result = null
                            toast("Deleted from history")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
