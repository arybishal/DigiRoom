package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

// =====================================================================
// Shared "Fix with AI" text field (v0.9.2) — reusable by any tool.
//
// API for other tools:
//   FixWithAiField(
//       value = text, onChange = { text = it },
//       label = "Description",          // shown on the field + in prompt
//       d = appData,                    // for provider/key/model (BYOK)
//       toast = toast,
//       goWorkspace = goWorkspace,      // optional; shown in no-key state
//       singleLine = false, minLines = 3,
//       contextHint = "ID card back notes"  // optional prompt context
//   )
//
// Behaviour: renders the standard Field plus a small "✦ Fix with AI"
// button. Tapping it sends the current text to the user's default
// provider/model (Ai.generateText, same pattern as TemplatePreview)
// asking for a grammar/spelling/professional polish that keeps every
// fact, name, number, date, price and the original language/script.
// The cleaned reply replaces the field and an "Undo AI fix" button
// restores the exact original. Honest no-key state: without a saved
// key+model nothing is sent or faked — an inline note explains and
// offers Go to Workspace. Errors leave the text untouched.
// =====================================================================

/** Prompt for a fact-preserving polish. Pure — unit tested. */
fun fixWithAiPrompt(label: String, text: String, contextHint: String = ""): String {
    val where = if (contextHint.isNotBlank()) " for $contextHint" else ""
    return "Fix and polish the following text$where (field: \"$label\").\n" +
        "Correct grammar, spelling and punctuation, and make the wording clear " +
        "and professional.\n" +
        "Rules: keep every fact exactly — names, numbers, dates, times, prices, " +
        "phone numbers, addresses and IDs must not change. Keep the original " +
        "language and script. Keep the same line breaks and list structure. " +
        "Do not add new information, do not remove information, and keep it " +
        "about the same length. If it is already correct, return it unchanged.\n" +
        "Return ONLY the corrected text — no quotes, no explanation, no markdown.\n\n" +
        text
}

/** Strip wrappers models sometimes add around the corrected text. Pure. */
fun cleanFixedAiText(raw: String): String {
    var t = raw.trim()
    // Code fence: ```lang ... ```
    if (t.startsWith("```")) {
        t = t.removePrefix("```").substringAfter("\n", t).trim()
        if (t.endsWith("```")) t = t.removeSuffix("```").trim()
    }
    // Leading labels like "Corrected text:" / "Polished:"
    val labelPrefixes = listOf("corrected text:", "corrected:", "polished text:",
        "polished:", "fixed text:", "fixed:", "here is the corrected text:",
        "here's the corrected text:")
    val lower = t.lowercase()
    for (p in labelPrefixes) if (lower.startsWith(p)) {
        t = t.substring(p.length).trim(); break
    }
    // Whole reply wrapped in matching quotes (single line only, so real
    // quoted content inside longer text is never touched).
    if (!t.contains("\n") && t.length >= 2 &&
        ((t.first() == '"' && t.last() == '"') ||
         (t.first() == '“' && t.last() == '”'))) {
        t = t.substring(1, t.length - 1).trim()
    }
    return t
}

@Composable
fun FixWithAiField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    d: AppData,
    toast: (String) -> Unit,
    modifier: Modifier = Modifier,
    goWorkspace: (() -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    contextHint: String = ""
) {
    var busy by remember(label, contextHint) { mutableStateOf(false) }
    var original by remember(label, contextHint) { mutableStateOf<String?>(null) }
    var showNoKey by remember(label, contextHint) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(modifier) {
        Field(value, onChange, label, singleLine = singleLine, minLines = minLines)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Soft)
                .clickable {
                    if (busy) return@clickable
                    if (value.isBlank()) {
                        toast("Write something first, then Fix with AI can polish it")
                        return@clickable
                    }
                    if (!aiReady(d)) { showNoKey = true; return@clickable }
                    showNoKey = false
                    busy = true
                    val before = value
                    val provider = d.defaultTextProvider
                    scope.launch {
                        when (val r = Ai.generateText(provider,
                            d.apiKeys[provider] ?: "",
                            d.selectedModels[provider] ?: "",
                            fixWithAiPrompt(label, before, contextHint),
                            feature = "Fix with AI")) {
                            is Ai.Result.Ok -> {
                                val fixed = cleanFixedAiText(r.value)
                                if (fixed.isBlank()) {
                                    toast("AI returned empty text — your text is unchanged")
                                } else {
                                    original = before
                                    onChange(fixed)
                                    toast(if (fixed == before) "Already looks good"
                                          else "Fixed with AI — Undo restores the original")
                                }
                            }
                            is Ai.Result.Err -> toast(r.message)
                        }
                        busy = false
                    }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(if (busy) "Fixing…" else "✦ Fix with AI",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            }
            if (busy) CircularProgressIndicator(color = Ink,
                modifier = Modifier.size(16.dp))
            if (original != null && !busy) {
                Box(Modifier.clip(RoundedCornerShape(50)).background(Soft)
                    .clickable {
                        original?.let { onChange(it) }
                        original = null
                        toast("Original restored")
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text("↩ Undo AI fix", fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold, color = Ink)
                }
            }
        }
        if (showNoKey) {
            Spacer(Modifier.height(6.dp))
            Text("Fix with AI needs your ${d.defaultTextProvider} API key + model — " +
                "add them in Workspace → AI providers. It uses your own key; " +
                "nothing is sent or faked without one.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            if (goWorkspace != null) {
                Spacer(Modifier.height(8.dp))
                PillButton("Go to Workspace", Modifier.fillMaxWidth(), dark = false) {
                    goWorkspace()
                }
            }
        }
    }
}
