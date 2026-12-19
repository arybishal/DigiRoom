package com.digitalroom.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

val Context.dataStore by preferencesDataStore(name = "digitalroom")

fun newId(): String = UUID.randomUUID().toString().take(12)

const val DEFAULT_GITHUB_REPO = "arybishal/DigiRoom"

data class Brand(val id: String, val name: String, val website: String, val colorHex: String,
                 // Brand Voice (v0.5): learned from the user's own sample posts.
                 val voiceSamples: List<String> = emptyList(),
                 val voiceSummary: String = "",
                 val audience: String = "",
                 val toneWords: String = "")
data class Rule(val id: String, val text: String, val scope: String, val enabled: Boolean)
data class Draft(val id: String, val title: String, val body: String, val brandId: String, val updated: Long,
                 val templateId: String = "expert",
                 val websiteId: String = "", // WpSite id selected in Content Studio
                 val featuredImagePath: String = "", // app-private file path
                 val mediaPaths: List<String> = emptyList()) // in-article image file paths
data class ArticleTemplate(val id: String, val name: String, val text: String) // empty text = bundled Expert asset
data class WpSite(val id: String, val name: String, val url: String, val username: String, val appPassword: String)
data class Post(
    val id: String, val caption: String, val platforms: List<String>, val brandId: String,
    val epochMillis: Long, val status: String, // Needs approval | Scheduled | Ready to post
    val accountIds: List<String> = emptyList(),
    val mediaUris: List<String> = emptyList(),
    // Per-platform composer fields, key = "Platform.field" (v0.7)
    val platformFields: Map<String, String> = emptyMap()
)

data class SocialAccount(
    val id: String, val platform: String, val handle: String,
    val brandId: String, val createdAt: Long,
    // Real API credentials per platform spec (v0.7). Empty = legacy
    // username-only account -> "Setup incomplete", never deleted.
    val credentials: Map<String, String> = emptyMap(),
    val testedAt: Long = 0, // last successful Test connection
    val testedName: String = "" // name returned by the platform test
)

data class SavedCaption(
    val id: String, val text: String, val platform: String, val tone: String,
    val brandId: String, val createdAt: Long,
    // Caption Bank Pro (v0.5)
    val category: String = "",
    val favorite: Boolean = false,
    val useCount: Int = 0
)

/** One saved text output from any AI tool (hooks, replies, ads, scripts…). */
data class Snippet(
    val id: String, val kind: String, val title: String, val text: String,
    val brandId: String, val createdAt: Long, val favorite: Boolean = false
)

data class HashtagSet(
    val id: String, val name: String, val tags: List<String>,
    val brandId: String, val createdAt: Long
)

data class PromptItem(
    val id: String, val title: String, val category: String, val text: String,
    val favorite: Boolean = false, val createdAt: Long = 0
)
data class AssetItem(val id: String, val uri: String, val label: String)

// ---- v0.6.0 "Plan & sell" models ----
data class TrendNote(
    val id: String, val title: String, val platform: String, val link: String,
    val note: String, val brandId: String, val createdAt: Long, val used: Boolean = false
)

data class KeywordPlan(
    val id: String, val seed: String, val body: String,
    val brandId: String, val createdAt: Long
)

data class Competitor(
    val id: String, val name: String, val website: String, val handles: String,
    val notes: String, val brandId: String, val createdAt: Long
)

data class UtmLink(
    val id: String, val label: String, val url: String, val createdAt: Long
)

data class InvoiceItem(val description: String, val qty: Double, val rate: Double)

data class Invoice(
    val id: String, val number: String, val type: String, // Invoice | Quotation
    val client: String, val items: List<InvoiceItem>, val taxPercent: Double,
    val discount: Double, val currency: String, val status: String, // Draft | Sent | Paid
    val note: String, val createdAt: Long
)

// ---- v0.8.0 "AI power" models ----
data class UsageEntry(
    val id: String, val provider: String, val model: String,
    val inputTokens: Long, val outputTokens: Long, val images: Int = 0,
    val feature: String = "AI", val createdAt: Long = 0
)
data class Recipe(
    val id: String, val name: String, val action: String, // Caption ideas|Hook ideas|SEO ideas|Content ideas
    val topic: String, val frequency: String, // Daily | Weekly
    val hour: Int = 9, val enabled: Boolean = true,
    val lastRunAt: Long = 0, val createdAt: Long = 0
)

data class AppData(
    // Fresh installs start with one generic brand — no sample brand names.
    // Existing saved brand data is never touched by this default.
    val brands: List<Brand> = listOf(Brand("b1", "My Brand", "", "#0A0A0A")),
    val activeBrandId: String = "b1",
    val rules: List<Rule> = listOf(
        Rule("r1", "Simple English, short sentences. No academic words.", "Brand", true),
        Rule("r2", "Never fabricate experiences, statistics, clients or case studies.", "Global", true),
        Rule("r3", "Verify prices, features and other changing facts before publishing.", "Global", true),
        Rule("r4", "SEO: primary keyword naturally in headline and first section.", "SEO", true),
        Rule("r5", "Instagram: maximum 5 hashtags.", "Platform", false)
    ),
    val drafts: List<Draft> = emptyList(),
    val posts: List<Post> = emptyList(),
    val assets: List<AssetItem> = emptyList(),
    val backendUrl: String = "",
    val apiKeys: Map<String, String> = emptyMap(),
    val publishingMode: String = "Approval", // Manual | Approval | Automatic
    val themeMode: String = "System", // Light | Dark | System
    val selectedModels: Map<String, String> = emptyMap(), // provider -> model name
    val defaultTextProvider: String = "Google Gemini", // Gemini | OpenAI | Groq | OpenRouter | OpenCode
    val blogTemplateEnabled: Boolean = true,
    val templates: List<ArticleTemplate> = listOf(ArticleTemplate("expert", "Expert Blog Writer", "")),
    val selectedTemplateId: String = "expert",
    val wpSites: List<WpSite> = emptyList(),
    val blogTemplateText: String = "", // empty = use bundled asset default
    val githubRepo: String = DEFAULT_GITHUB_REPO, // GitHub repo checked for auto-updates
    val autoUpdateCheck: Boolean = true,
    val onboardingDone: Boolean = false,
    val socialAccounts: List<SocialAccount> = emptyList(),
    val savedCaptions: List<SavedCaption> = emptyList(),
    val savedSnippets: List<Snippet> = emptyList(),
    val hashtagSets: List<HashtagSet> = emptyList(),
    val prompts: List<PromptItem> = emptyList(),
    val pinnedTools: List<String> = emptyList(),
    val trends: List<TrendNote> = emptyList(),
    val keywordPlans: List<KeywordPlan> = emptyList(),
    val competitors: List<Competitor> = emptyList(),
    val utmLinks: List<UtmLink> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val usageLog: List<UsageEntry> = emptyList(),
    val aiPrices: Map<String, String> = emptyMap(), // "provider|model" -> "inputPer1M,outputPer1M" USD
    val recipes: List<Recipe> = emptyList(),
    val providerTestedAt: Map<String, String> = emptyMap(), // provider -> epoch millis of last successful Test API
    val providerBaseUrls: Map<String, String> = emptyMap(), // editable base URL (TokenRouter)
    val automation: Map<String, Boolean> = mapOf(
        "New product → article + captions + image" to true,
        "Approval gate before publishing" to true,
        "Weekly SEO gap report" to false,
        "Repurpose top post after 30 days" to false
    )
) {
    val activeBrand: Brand get() = brands.firstOrNull { it.id == activeBrandId }
        ?: brands.firstOrNull() ?: Brand("b1", "My Brand", "", "#0A0A0A")
}

object Store {
    private val KEY = stringPreferencesKey("app_data_json")

    suspend fun load(context: Context): AppData {
        val raw = context.dataStore.data.first()[KEY] ?: return AppData()
        return try { decode(JSONObject(raw)) } catch (e: Exception) { AppData() }
    }

    suspend fun save(context: Context, data: AppData) {
        context.dataStore.edit { it[KEY] = encode(data).toString() }
    }

    fun encode(d: AppData): JSONObject = JSONObject().apply {
        put("brands", JSONArray().apply { d.brands.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("website", it.website); put("colorHex", it.colorHex)
            put("voiceSamples", JSONArray(it.voiceSamples)); put("voiceSummary", it.voiceSummary)
            put("audience", it.audience); put("toneWords", it.toneWords) }) } })
        put("activeBrandId", d.activeBrandId)
        put("rules", JSONArray().apply { d.rules.forEach { put(JSONObject().apply {
            put("id", it.id); put("text", it.text); put("scope", it.scope); put("enabled", it.enabled) }) } })
        put("drafts", JSONArray().apply { d.drafts.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("body", it.body); put("brandId", it.brandId); put("updated", it.updated); put("templateId", it.templateId)
            put("websiteId", it.websiteId); put("featuredImagePath", it.featuredImagePath); put("mediaPaths", JSONArray(it.mediaPaths)) }) } })
        put("templates", JSONArray().apply { d.templates.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("text", it.text) }) } })
        put("selectedTemplateId", d.selectedTemplateId)
        put("wpSites", JSONArray().apply { d.wpSites.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("url", it.url); put("username", it.username); put("appPassword", it.appPassword) }) } })
        put("posts", JSONArray().apply { d.posts.forEach { put(JSONObject().apply {
            put("id", it.id); put("caption", it.caption); put("platforms", JSONArray(it.platforms))
            put("brandId", it.brandId); put("epochMillis", it.epochMillis); put("status", it.status)
            put("accountIds", JSONArray(it.accountIds)); put("mediaUris", JSONArray(it.mediaUris))
            put("platformFields", JSONObject(it.platformFields)) }) } })
        put("assets", JSONArray().apply { d.assets.forEach { put(JSONObject().apply {
            put("id", it.id); put("uri", it.uri); put("label", it.label) }) } })
        put("backendUrl", d.backendUrl)
        put("apiKeys", JSONObject(d.apiKeys))
        put("publishingMode", d.publishingMode)
        put("themeMode", d.themeMode)
        put("selectedModels", JSONObject(d.selectedModels))
        put("defaultTextProvider", d.defaultTextProvider)
        put("blogTemplateEnabled", d.blogTemplateEnabled)
        put("blogTemplateText", d.blogTemplateText)
        put("githubRepo", d.githubRepo)
        put("autoUpdateCheck", d.autoUpdateCheck)
        put("onboardingDone", d.onboardingDone)
        put("socialAccounts", JSONArray().apply { d.socialAccounts.forEach { put(JSONObject().apply {
            put("id", it.id); put("platform", it.platform); put("handle", it.handle)
            put("brandId", it.brandId); put("createdAt", it.createdAt)
            put("credentials", JSONObject(it.credentials))
            put("testedAt", it.testedAt); put("testedName", it.testedName) }) } })
        put("savedCaptions", JSONArray().apply { d.savedCaptions.forEach { put(JSONObject().apply {
            put("id", it.id); put("text", it.text); put("platform", it.platform); put("tone", it.tone)
            put("brandId", it.brandId); put("createdAt", it.createdAt)
            put("category", it.category); put("favorite", it.favorite); put("useCount", it.useCount) }) } })
        put("savedSnippets", JSONArray().apply { d.savedSnippets.forEach { put(JSONObject().apply {
            put("id", it.id); put("kind", it.kind); put("title", it.title); put("text", it.text)
            put("brandId", it.brandId); put("createdAt", it.createdAt); put("favorite", it.favorite) }) } })
        put("hashtagSets", JSONArray().apply { d.hashtagSets.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("tags", JSONArray(it.tags))
            put("brandId", it.brandId); put("createdAt", it.createdAt) }) } })
        put("prompts", JSONArray().apply { d.prompts.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("category", it.category); put("text", it.text)
            put("favorite", it.favorite); put("createdAt", it.createdAt) }) } })
        put("pinnedTools", JSONArray(d.pinnedTools))
        put("trends", JSONArray().apply { d.trends.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("platform", it.platform)
            put("link", it.link); put("note", it.note); put("brandId", it.brandId)
            put("createdAt", it.createdAt); put("used", it.used) }) } })
        put("keywordPlans", JSONArray().apply { d.keywordPlans.forEach { put(JSONObject().apply {
            put("id", it.id); put("seed", it.seed); put("body", it.body)
            put("brandId", it.brandId); put("createdAt", it.createdAt) }) } })
        put("competitors", JSONArray().apply { d.competitors.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("website", it.website)
            put("handles", it.handles); put("notes", it.notes); put("brandId", it.brandId)
            put("createdAt", it.createdAt) }) } })
        put("utmLinks", JSONArray().apply { d.utmLinks.forEach { put(JSONObject().apply {
            put("id", it.id); put("label", it.label); put("url", it.url)
            put("createdAt", it.createdAt) }) } })
        put("invoices", JSONArray().apply { d.invoices.forEach { put(JSONObject().apply {
            put("id", it.id); put("number", it.number); put("type", it.type)
            put("client", it.client)
            put("items", JSONArray().apply { it.items.forEach { item -> put(JSONObject().apply {
                put("description", item.description); put("qty", item.qty); put("rate", item.rate) }) } })
            put("taxPercent", it.taxPercent); put("discount", it.discount)
            put("currency", it.currency); put("status", it.status); put("note", it.note)
            put("createdAt", it.createdAt) }) } })
        put("usageLog", JSONArray().apply { d.usageLog.forEach { put(JSONObject().apply {
            put("id", it.id); put("provider", it.provider); put("model", it.model)
            put("inputTokens", it.inputTokens); put("outputTokens", it.outputTokens)
            put("images", it.images); put("feature", it.feature); put("createdAt", it.createdAt) }) } })
        put("aiPrices", JSONObject(d.aiPrices))
        put("providerTestedAt", JSONObject(d.providerTestedAt))
        put("providerBaseUrls", JSONObject(d.providerBaseUrls))
        put("recipes", JSONArray().apply { d.recipes.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("action", it.action)
            put("topic", it.topic); put("frequency", it.frequency); put("hour", it.hour)
            put("enabled", it.enabled); put("lastRunAt", it.lastRunAt); put("createdAt", it.createdAt) }) } })
        put("automation", JSONObject(d.automation))
    }

    /** Backup file: metadata wrapper around the normal AppData JSON. */
    fun backupEncode(d: AppData, version: String, exportedAt: Long): String =
        JSONObject().apply {
            put("app", "DigitalRoom"); put("type", "backup")
            put("version", version); put("exportedAt", exportedAt); put("schema", 4)
            put("data", encode(d))
        }.toString(2)

    /**
     * Parse a backup file. Accepts the wrapped format and plain older
     * AppData JSON (missing new fields get decode defaults).
     * Returns null for anything that is not a DigitalRoom backup.
     */
    fun backupDecode(text: String): AppData? = try {
        val o = JSONObject(text)
        val inner = o.optJSONObject("data")
        when {
            inner != null && o.optString("app") == "DigitalRoom" -> decode(inner)
            inner != null -> null
            o.has("brands") || o.has("apiKeys") || o.has("drafts") || o.has("wpSites") -> decode(o)
            else -> null
        }
    } catch (e: Exception) { null }

    fun decode(o: JSONObject): AppData {
        fun arr(name: String): JSONArray = o.optJSONArray(name) ?: JSONArray()
        val def = AppData()
        fun strListOf(o: JSONObject, name: String): List<String> {
            val a = o.optJSONArray(name) ?: return emptyList()
            return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
        }
        val brands = (0 until arr("brands").length()).map { val b = arr("brands").getJSONObject(it)
            Brand(b.getString("id"), b.getString("name"), b.optString("website"), b.optString("colorHex", "#0A0A0A"),
                strListOf(b, "voiceSamples"), b.optString("voiceSummary"),
                b.optString("audience"), b.optString("toneWords")) }
        val rules = (0 until arr("rules").length()).map { val r = arr("rules").getJSONObject(it)
            Rule(r.getString("id"), r.getString("text"), r.optString("scope", "Brand"), r.optBoolean("enabled", true)) }
        fun strList(o: JSONObject, name: String): List<String> {
            val a = o.optJSONArray(name) ?: return emptyList()
            return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
        }
        val drafts = (0 until arr("drafts").length()).map { val r = arr("drafts").getJSONObject(it)
            Draft(r.getString("id"), r.optString("title"), r.optString("body"), r.optString("brandId"), r.optLong("updated"),
                r.optString("templateId", "expert"), r.optString("websiteId"),
                r.optString("featuredImagePath"), strList(r, "mediaPaths")) }
        val templates = (0 until arr("templates").length()).map { val r = arr("templates").getJSONObject(it)
            ArticleTemplate(r.getString("id"), r.optString("name"), r.optString("text")) }
        val wpSites = (0 until arr("wpSites").length()).map { val r = arr("wpSites").getJSONObject(it)
            WpSite(r.getString("id"), r.optString("name"), r.optString("url"), r.optString("username"), r.optString("appPassword")) }
        fun strMapOf(o: JSONObject, name: String): Map<String, String> {
            val m = o.optJSONObject(name) ?: return emptyMap()
            return m.keys().asSequence().associateWith { m.optString(it) }
        }
        val posts = (0 until arr("posts").length()).map { val r = arr("posts").getJSONObject(it)
            val pl = r.optJSONArray("platforms") ?: JSONArray()
            Post(r.getString("id"), r.optString("caption"), (0 until pl.length()).map { pl.getString(it) },
                r.optString("brandId"), r.optLong("epochMillis"), r.optString("status", "Scheduled"),
                strList(r, "accountIds"), strList(r, "mediaUris"),
                strMapOf(r, "platformFields")) }
        val assets = (0 until arr("assets").length()).map { val r = arr("assets").getJSONObject(it)
            AssetItem(r.getString("id"), r.getString("uri"), r.optString("label")) }
        fun strMap(name: String): Map<String, String> {
            val m = o.optJSONObject(name) ?: return emptyMap()
            return m.keys().asSequence().associateWith { m.optString(it) }
        }
        fun boolMap(name: String): Map<String, Boolean> {
            val m = o.optJSONObject(name) ?: return def.automation
            return m.keys().asSequence().associateWith { m.optBoolean(it) }
        }
        return AppData(
            brands = brands.ifEmpty { def.brands },
            activeBrandId = o.optString("activeBrandId", "b1"),
            rules = rules, drafts = drafts, posts = posts, assets = assets,
            backendUrl = o.optString("backendUrl"),
            apiKeys = strMap("apiKeys"),
            publishingMode = o.optString("publishingMode", "Approval"),
            themeMode = o.optString("themeMode", "System"),
            selectedModels = strMap("selectedModels"),
            defaultTextProvider = o.optString("defaultTextProvider", "Google Gemini"),
            blogTemplateEnabled = o.optBoolean("blogTemplateEnabled", true),
            templates = templates.ifEmpty { def.templates },
            selectedTemplateId = o.optString("selectedTemplateId", "expert"),
            wpSites = wpSites,
            blogTemplateText = o.optString("blogTemplateText"),
            githubRepo = o.optString("githubRepo", DEFAULT_GITHUB_REPO).ifBlank { DEFAULT_GITHUB_REPO },
            autoUpdateCheck = o.optBoolean("autoUpdateCheck", true),
            onboardingDone = o.optBoolean("onboardingDone", true),
            socialAccounts = (0 until arr("socialAccounts").length()).map { val r = arr("socialAccounts").getJSONObject(it)
                SocialAccount(r.getString("id"), r.optString("platform"), r.optString("handle"),
                    r.optString("brandId"), r.optLong("createdAt"),
                    strMapOf(r, "credentials"), r.optLong("testedAt"),
                    r.optString("testedName")) },
            savedCaptions = (0 until arr("savedCaptions").length()).map { val r = arr("savedCaptions").getJSONObject(it)
                SavedCaption(r.getString("id"), r.optString("text"), r.optString("platform"),
                    r.optString("tone"), r.optString("brandId"), r.optLong("createdAt"),
                    r.optString("category"), r.optBoolean("favorite"), r.optInt("useCount")) },
            savedSnippets = (0 until arr("savedSnippets").length()).map { val r = arr("savedSnippets").getJSONObject(it)
                Snippet(r.getString("id"), r.optString("kind"), r.optString("title"), r.optString("text"),
                    r.optString("brandId"), r.optLong("createdAt"), r.optBoolean("favorite")) },
            hashtagSets = (0 until arr("hashtagSets").length()).map { val r = arr("hashtagSets").getJSONObject(it)
                HashtagSet(r.getString("id"), r.optString("name"), strListOf(r, "tags"),
                    r.optString("brandId"), r.optLong("createdAt")) },
            prompts = (0 until arr("prompts").length()).map { val r = arr("prompts").getJSONObject(it)
                PromptItem(r.getString("id"), r.optString("title"), r.optString("category"),
                    r.optString("text"), r.optBoolean("favorite"), r.optLong("createdAt")) },
            pinnedTools = strListOf(o, "pinnedTools"),
            trends = (0 until arr("trends").length()).map { val r = arr("trends").getJSONObject(it)
                TrendNote(r.getString("id"), r.optString("title"), r.optString("platform"),
                    r.optString("link"), r.optString("note"), r.optString("brandId"),
                    r.optLong("createdAt"), r.optBoolean("used")) },
            keywordPlans = (0 until arr("keywordPlans").length()).map { val r = arr("keywordPlans").getJSONObject(it)
                KeywordPlan(r.getString("id"), r.optString("seed"), r.optString("body"),
                    r.optString("brandId"), r.optLong("createdAt")) },
            competitors = (0 until arr("competitors").length()).map { val r = arr("competitors").getJSONObject(it)
                Competitor(r.getString("id"), r.optString("name"), r.optString("website"),
                    r.optString("handles"), r.optString("notes"), r.optString("brandId"),
                    r.optLong("createdAt")) },
            utmLinks = (0 until arr("utmLinks").length()).map { val r = arr("utmLinks").getJSONObject(it)
                UtmLink(r.getString("id"), r.optString("label"), r.optString("url"),
                    r.optLong("createdAt")) },
            invoices = (0 until arr("invoices").length()).map { val r = arr("invoices").getJSONObject(it)
                val itemsArr = r.optJSONArray("items") ?: JSONArray()
                Invoice(r.getString("id"), r.optString("number"), r.optString("type", "Invoice"),
                    r.optString("client"),
                    (0 until itemsArr.length()).map { i -> val item = itemsArr.getJSONObject(i)
                        InvoiceItem(item.optString("description"), item.optDouble("qty", 1.0),
                            item.optDouble("rate", 0.0)) },
                    r.optDouble("taxPercent"), r.optDouble("discount"),
                    r.optString("currency", "NPR"), r.optString("status", "Draft"),
                    r.optString("note"), r.optLong("createdAt")) },
            usageLog = (0 until arr("usageLog").length()).map { val r = arr("usageLog").getJSONObject(it)
                UsageEntry(r.optString("id"), r.optString("provider"), r.optString("model"),
                    r.optLong("inputTokens"), r.optLong("outputTokens"), r.optInt("images"),
                    r.optString("feature", "AI"), r.optLong("createdAt")) },
            aiPrices = strMap("aiPrices"),
            providerTestedAt = strMap("providerTestedAt"),
            providerBaseUrls = strMap("providerBaseUrls"),
            recipes = (0 until arr("recipes").length()).map { val r = arr("recipes").getJSONObject(it)
                Recipe(r.optString("id"), r.optString("name"), r.optString("action", "Caption ideas"),
                    r.optString("topic"), r.optString("frequency", "Daily"), r.optInt("hour", 9),
                    r.optBoolean("enabled", true), r.optLong("lastRunAt"), r.optLong("createdAt")) },
            automation = boolMap("automation")
        )
    }
}

/** Fill the Expert Blog Writer template placeholders with the user's inputs. */
fun applyBlogTemplate(template: String, topic: String, coreQuestion: String, brand: String, keyword: String): String =
    template
        .replace("[INSERT TOPIC]", topic.ifBlank { "[topic]" })
        .replace("[INSERT EXACT QUESTION]", coreQuestion.ifBlank { "[core question]" })
        .replace("[INSERT BRAND OR WEBSITE, OPTIONAL]", brand.ifBlank { "[brand]" })
        .replace("[INSERT PRIMARY KEYWORD]", keyword.ifBlank { "[primary keyword]" })
