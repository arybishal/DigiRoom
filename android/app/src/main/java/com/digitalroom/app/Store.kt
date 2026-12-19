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

data class Brand(val id: String, val name: String, val website: String, val colorHex: String)
data class Rule(val id: String, val text: String, val scope: String, val enabled: Boolean)
data class Draft(val id: String, val title: String, val body: String, val brandId: String, val updated: Long,
                 val templateId: String = "expert")
data class ArticleTemplate(val id: String, val name: String, val text: String) // empty text = bundled Expert asset
data class WpSite(val id: String, val name: String, val url: String, val username: String, val appPassword: String)
data class Post(
    val id: String, val caption: String, val platforms: List<String>, val brandId: String,
    val epochMillis: Long, val status: String // Needs approval | Scheduled
)
data class AssetItem(val id: String, val uri: String, val label: String)

data class AppData(
    val brands: List<Brand> = listOf(
        Brand("b1", "ButtonBlank", "buttonblank.com", "#506930"),
        Brand("b2", "DinosaursFacts", "dinosaursfacts.com", "#1F4D2E"),
        Brand("b3", "BestFreePDFTools", "bestfreepdftools.com", "#0A0A0A")
    ),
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
    val defaultTextProvider: String = "Google Gemini", // Google Gemini | OpenAI
    val blogTemplateEnabled: Boolean = true,
    val templates: List<ArticleTemplate> = listOf(ArticleTemplate("expert", "Expert Blog Writer", "")),
    val selectedTemplateId: String = "expert",
    val wpSites: List<WpSite> = emptyList(),
    val blogTemplateText: String = "", // empty = use bundled asset default
    val githubRepo: String = DEFAULT_GITHUB_REPO, // GitHub repo checked for auto-updates
    val autoUpdateCheck: Boolean = true,
    val automation: Map<String, Boolean> = mapOf(
        "New product → article + captions + image" to true,
        "Approval gate before publishing" to true,
        "Weekly SEO gap report" to false,
        "Repurpose top post after 30 days" to false
    )
) {
    val activeBrand: Brand get() = brands.firstOrNull { it.id == activeBrandId } ?: brands.first()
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
            put("id", it.id); put("name", it.name); put("website", it.website); put("colorHex", it.colorHex) }) } })
        put("activeBrandId", d.activeBrandId)
        put("rules", JSONArray().apply { d.rules.forEach { put(JSONObject().apply {
            put("id", it.id); put("text", it.text); put("scope", it.scope); put("enabled", it.enabled) }) } })
        put("drafts", JSONArray().apply { d.drafts.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("body", it.body); put("brandId", it.brandId); put("updated", it.updated); put("templateId", it.templateId) }) } })
        put("templates", JSONArray().apply { d.templates.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("text", it.text) }) } })
        put("selectedTemplateId", d.selectedTemplateId)
        put("wpSites", JSONArray().apply { d.wpSites.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("url", it.url); put("username", it.username); put("appPassword", it.appPassword) }) } })
        put("posts", JSONArray().apply { d.posts.forEach { put(JSONObject().apply {
            put("id", it.id); put("caption", it.caption); put("platforms", JSONArray(it.platforms))
            put("brandId", it.brandId); put("epochMillis", it.epochMillis); put("status", it.status) }) } })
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
        put("automation", JSONObject(d.automation))
    }

    fun decode(o: JSONObject): AppData {
        fun arr(name: String): JSONArray = o.optJSONArray(name) ?: JSONArray()
        val def = AppData()
        val brands = (0 until arr("brands").length()).map { val b = arr("brands").getJSONObject(it)
            Brand(b.getString("id"), b.getString("name"), b.optString("website"), b.optString("colorHex", "#0A0A0A")) }
        val rules = (0 until arr("rules").length()).map { val r = arr("rules").getJSONObject(it)
            Rule(r.getString("id"), r.getString("text"), r.optString("scope", "Brand"), r.optBoolean("enabled", true)) }
        val drafts = (0 until arr("drafts").length()).map { val r = arr("drafts").getJSONObject(it)
            Draft(r.getString("id"), r.optString("title"), r.optString("body"), r.optString("brandId"), r.optLong("updated"), r.optString("templateId", "expert")) }
        val templates = (0 until arr("templates").length()).map { val r = arr("templates").getJSONObject(it)
            ArticleTemplate(r.getString("id"), r.optString("name"), r.optString("text")) }
        val wpSites = (0 until arr("wpSites").length()).map { val r = arr("wpSites").getJSONObject(it)
            WpSite(r.getString("id"), r.optString("name"), r.optString("url"), r.optString("username"), r.optString("appPassword")) }
        val posts = (0 until arr("posts").length()).map { val r = arr("posts").getJSONObject(it)
            val pl = r.optJSONArray("platforms") ?: JSONArray()
            Post(r.getString("id"), r.optString("caption"), (0 until pl.length()).map { pl.getString(it) },
                r.optString("brandId"), r.optLong("epochMillis"), r.optString("status", "Scheduled")) }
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
