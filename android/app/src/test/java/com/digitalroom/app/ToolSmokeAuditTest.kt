package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

/**
 * Tool smoke audit (v0.9.2): every registry entry must be unique, sit in a
 * known (visible-in-Create) category, have exactly one route, resolve in
 * its inner dispatcher (so no tool lands on a "Tool not found." placeholder)
 * and round-trip through favouriteToolIdFor (so the header heart works).
 *
 * The handled-id sets below mirror the string `when (toolId)` dispatchers
 * that pure Kotlin cannot introspect:
 *  - ExtraToolScreen  Change18.kt (35 branches + else placeholder)
 *  - DocToolScreen    DocSuite.kt (12 explicit branches, rest via DOC_TYPES)
 *  - Tool091Screen    ExtraTools091.kt (DesignMakerDefs + 8 explicit)
 *  - AiToolScreen     AiTools.kt ("image-to-prompt" + AiToolDefs)
 *  - PdfToolScreen    PdfTools.kt/PdfExtras.kt (PDF_TOOLS ids)
 *  - CalcToolScreen   Calculators.kt (AllCalcTools ids)
 * Top-level Sub routing in MainActivity is a sealed exhaustive `when`, so
 * the compiler already guarantees every Sub type is handled there.
 */
class ToolSmokeAuditTest {

    private val extraToolHandled = setOf(
        "funnel-builder", "ad-budget", "roas-cpa", "persona-builder",
        "content-pillars", "ab-test", "email-subject", "utm-campaigns",
        "review-reply", "offer-page", "carousel-maker", "reel-cover",
        "bio-generator", "first-comment", "repost-reminder", "engagement-calc",
        "best-time-planner", "story-ideas", "giveaway-picker", "link-in-bio",
        "jd-matcher", "portfolio-page", "reference-letter", "thank-you-email",
        "follow-up-email", "skill-gap", "salary-slip", "experience-letter",
        "internship-application", "remote-toolkit", "meeting-tasks",
        "decision-maker", "habit-tracker", "expense-tracker", "pomodoro")

    private val docToolExplicit = setOf(
        "certificate", "letterhead", "quotation", "template-library",
        "nepali-templates", "passport-photo", "barcode", "label-maker",
        "expiry-reminder", "preeti-converter", "nepal-postal", "business-card")

    private val tool091Explicit = setOf(
        "youtube-chapters", "podcast-notes", "meeting-agenda", "daily-planner",
        "water-tracker", "unit-price", "loan-vs-rent", "nepali-calendar")

    @Test fun registryIdsUniqueAndWellFormed() {
        val ids = ToolRegistry.map { it.id }
        assertEquals("duplicate tool ids: " +
            ids.groupBy { it }.filterValues { it.size > 1 }.keys,
            ids.size, ids.toSet().size)
        for (t in ToolRegistry) {
            assertTrue("blank id/title/keywords: $t",
                t.id.isNotBlank() && t.title.isNotBlank() && t.keywords.isNotBlank())
            assertTrue("${t.id} category '${t.category}' not in TOOL_CATEGORIES " +
                "(tool would be invisible in Create)", t.category in TOOL_CATEGORIES)
            assertTrue("${t.id} must have exactly one route (sub xor tab), " +
                "sub=${t.sub} tab=${t.tab}", (t.sub == null) != (t.tab == null))
        }
        assertTrue("DEFAULT_PINNED must all exist",
            DEFAULT_PINNED.all { toolById(it) != null })
    }

    @Test fun noUnexpectedEmptyCategories() {
        // TikTok is intentionally empty for now (Tools.kt catalogue
        // comment); Instagram/Facebook got Reposter tools in v0.9.3.
        // Any other empty category is drift.
        val empty = TOOL_CATEGORIES.filter { cat ->
            ToolRegistry.none { it.category == cat } }.toSet()
        assertEquals(setOf("TikTok"), empty)
    }

    @Test fun everyToolResolvesInItsDispatcher() {
        val unresolved = mutableListOf<String>()
        for (t in ToolRegistry) {
            val ok = when (val s = t.sub) {
                null -> t.tab != null
                is Sub.PdfTool -> PDF_TOOLS.any { it.id == s.toolId }
                is Sub.CalcTool -> calcToolById(s.toolId) != null
                is Sub.DocTool -> s.toolId in docToolExplicit ||
                    docTypeById(s.toolId) != null
                is Sub.ExtraTool -> s.toolId in extraToolHandled
                is Sub.AiTool -> s.toolId == "image-to-prompt" ||
                    aiToolDef(s.toolId) != null
                is Sub.Tool091 -> s.toolId in tool091Explicit ||
                    designMakerDef(s.toolId) != null
                // Object/data-class Subs are handled by the sealed
                // exhaustive when in MainActivity (compile-time checked).
                else -> true
            }
            if (!ok) unresolved += "${t.id} -> ${t.sub}"
        }
        assertTrue("tools routing to 'Tool not found.': $unresolved",
            unresolved.isEmpty())
    }

    @Test fun dispatcherSetsMatchRegistryExactly() {
        fun subIds(pred: (Sub) -> String?): Set<String> =
            ToolRegistry.mapNotNull { it.sub?.let(pred) }.toSet()
        assertEquals(PDF_TOOLS.map { it.id }.toSet(),
            subIds { (it as? Sub.PdfTool)?.toolId })
        assertEquals(AllCalcTools.map { it.id }.toSet(),
            subIds { (it as? Sub.CalcTool)?.toolId })
        assertEquals(extraToolHandled,
            subIds { (it as? Sub.ExtraTool)?.toolId })
        assertEquals(setOf("image-to-prompt") + AiToolDefs.map { it.id },
            subIds { (it as? Sub.AiTool)?.toolId })
        assertEquals(tool091Explicit + DesignMakerDefs.map { it.id },
            subIds { (it as? Sub.Tool091)?.toolId })
        // Every DOC_TYPES entry is reachable from some registry tool.
        val docIds = subIds { (it as? Sub.DocTool)?.toolId }
        assertTrue("unreachable DOC_TYPES: ${DOC_TYPES.map { it.id }.toSet() - docIds}",
            DOC_TYPES.all { it.id in docIds })
    }

    @Test fun favouriteHeartRoundTripsForEveryTool() {
        // The header heart derives the tool id from the current Sub/tab;
        // it must give back the registry id or the heart silently vanishes.
        // Workspace is settings and intentionally has no heart.
        val broken = ToolRegistry.filter { it.id != "workspace" }
            .filter { favouriteToolIdFor(it.sub, it.tab ?: Tab.Create) != it.id }
            .map { "${it.id} -> ${favouriteToolIdFor(it.sub, it.tab ?: Tab.Create)}" }
        assertTrue("favourite heart broken for: $broken", broken.isEmpty())
    }

    @Test fun calculatorsProduceOutputFromDefaults() {
        for (def in AllCalcTools) {
            val values = def.fields.associate { it.key to it.default }
            try {
                assertTrue("${def.id} empty result",
                    def.compute(values).isNotBlank())
            } catch (e: IllegalArgumentException) {
                // Only acceptable when a default is intentionally blank
                // (user must type something first).
                assertTrue("${def.id}: ${e.message}",
                    def.fields.any { it.default.isBlank() })
            }
        }
    }
}
