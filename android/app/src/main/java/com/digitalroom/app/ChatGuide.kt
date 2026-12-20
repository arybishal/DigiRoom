package com.digitalroom.app

/**
 * DigiRoom Guide logic for the in-app AI chat.
 *
 * The chat is a full app guide, not just a chatbot:
 *  - It knows every tool/category in [ToolRegistry] (the system prompt is
 *    built from the live registry, so new tools are known automatically).
 *  - Category/tool questions are answered locally and instantly (works even
 *    without an AI key) with tap-to-open tool chips.
 *  - AI answers can reference tools with [[tool:<id>]] markers, which the UI
 *    strips out and renders as tap-to-open chips under the message.
 */

data class GuideReply(val text: String, val toolIds: List<String> = emptyList())

/** Quick suggestion chips shown in the greeting. */
val GUIDE_CHIPS = listOf(
    "PDF Tools", "Social Media", "AI Tools", "CV & Job", "Design",
    "WhatsApp", "Calculators", "WordPress", "Marketing", "Business"
)

/** Chip label -> registry category (null = handled as a search). */
private fun chipCategory(chip: String): String? = when (chip) {
    "CV & Job" -> "Job"
    else -> TOOL_CATEGORIES.firstOrNull { it.equals(chip, ignoreCase = true) }
}

fun toolsInCategory(category: String): List<ToolDef> =
    ToolRegistry.filter { it.category.equals(category, ignoreCase = true) }

/** Registry summary for the AI system prompt, grouped by category. */
fun registrySummaryForPrompt(): String = buildString {
    appendLine("DigiRoom has ${ToolRegistry.size} tools in ${TOOL_CATEGORIES.size} categories:")
    for (cat in TOOL_CATEGORIES) {
        val tools = toolsInCategory(cat)
        if (tools.isEmpty()) continue
        appendLine("- $cat (${tools.size}): " +
            tools.joinToString(", ") { "${it.title} [[tool:${it.id}]]" })
    }
}

/** Full system prompt: guide persona + live registry + current screen. */
fun guideSystemPrompt(currentContext: String): String = """
    You are the DigiRoom Guide inside the DigiRoom (DigitalRoom) Android app,
    an AI digital marketing hub. You know the whole app and help the user do
    anything in it: find the right tool, explain how a tool works step by step,
    troubleshoot problems, and help with marketing content.

    ${registrySummaryForPrompt()}
    Current screen: $currentContext

    Rules:
    - When you mention a tool the user can open, write its marker exactly as
      shown above, e.g. [[tool:caption]]. The app turns markers into
      tap-to-open buttons. Mention at most 6 tools per answer.
    - If the user asks about a category (e.g. "PDF Tools"), list its tools
      simply with markers and ask which one they want.
    - Give short numbered steps for how-to questions. For problems, give the
      likely cause and the fix (API key in Workspace -> AI providers, model
      selection, social accounts in Workspace -> Social accounts with
      "How to get API" guides, WordPress sites in Workspace -> Websites,
      background models download on first use, favourites heart, language and
      theme in Workspace -> Appearance, backup in Workspace).
    - Honest limits: direct social posting is only Facebook Page text/link;
      other platforms post via the share sheet. Plagiarism check compares with
      the user's own content + AI, not a web database. Reposters need the
      user's own media (no downloading others' content). AI features use the
      user's own provider key/model.
    - Never invent tools or features not listed above.
    - Answer in the same language the user writes in (English, Nepali or
      Romanized Nepali). Be concise, friendly and practical.
""".trimIndent()

private val TOOL_MARKER = Regex("""\[\[tool:([A-Za-z0-9\-_]+)\]\]""")

/** Strip [[tool:id]] markers from an AI answer; return clean text + valid ids. */
fun parseToolMarkers(raw: String): GuideReply {
    val ids = TOOL_MARKER.findAll(raw).map { it.groupValues[1] }
        .filter { toolById(it) != null }.distinct().take(8).toList()
    val text = TOOL_MARKER.replace(raw, "")
        .replace(Regex("[ \t]{2,}"), " ")
        .replace(Regex("\n{3,}"), "\n\n").trim()
    return GuideReply(text, ids)
}

/**
 * Local (no-AI) guide answer for category/tool-finding questions.
 * Returns null when the question needs the AI (how-to, content, problems).
 */
fun localGuideReply(query: String): GuideReply? {
    val q = query.trim().lowercase()
    if (q.isBlank()) return null
    // Exact chip / category name, or "show/list <category> tools".
    val category = chipCategory(query.trim())
        ?: TOOL_CATEGORIES.firstOrNull { cat ->
            val c = cat.lowercase()
            q == c || q == "$c tools" || q.contains(c) &&
                (q.contains("tool") || q.contains("list") || q.contains("show") ||
                    q.contains("what") || q.length <= c.length + 12)
        }
    if (category != null) {
        val tools = toolsInCategory(category)
        if (tools.isNotEmpty()) return GuideReply(
            "$category मा ${tools.size} tools छन् — तल tap गरेर खोल्नुहोस्:\n" +
                tools.joinToString("\n") { "• ${it.title}" },
            tools.map { it.id })
    }
    // "Where is / find / open <tool>" style searches over title + keywords.
    val findIntent = listOf("where", "find", "open", "which tool", "tool for",
        "कहाँ", "खोल", "kun tool").any { q.contains(it) }
    if (findIntent) {
        val words = q.split(Regex("[^a-z0-9]+")).filter { it.length > 2 }
        val scored = ToolRegistry.map { t ->
            val hay = "${t.title} ${t.category} ${t.keywords}".lowercase()
            t to words.count { hay.contains(it) }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(6)
        if (scored.isNotEmpty()) return GuideReply(
            "यी tools मिल्न सक्छ — tap गरेर खोल्नुहोस्:",
            scored.map { it.first.id })
    }
    return null
}
