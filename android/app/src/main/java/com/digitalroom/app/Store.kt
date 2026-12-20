package com.digitalroom.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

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
                 val mediaPaths: List<String> = emptyList(), // in-article image file paths
                 // Plagiarism/originality check metadata (change #12), all
                 // defaulted so old JSON/backups decode. -1 = never checked.
                 // Local similarity vs the user's own drafts/posts only.
                 val plagiarismSimilarity: Int = -1,
                 val plagiarismCheckedAt: Long = 0,
                 val plagiarismAiRisk: String = "", // Low | Medium | High | ""
                 val plagiarismFlaggedCount: Int = 0)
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
/**
 * One item in the Assets Library (v0.9.2 gallery). [uri] is the display/
 * share file ("" for a caption-only post); [cutoutUri] is the separate
 * alpha-PNG subject for BG-remover assets so the editor can reopen and
 * change background/shadow. All fields after [label] are defaulted so
 * old JSON/backups (id/uri/label only) decode unchanged — kind/source
 * are then inferred from the uri/label (see Assets.kt).
 * kind: photo | design | pdf | post | "" (infer). [originId] identifies
 * the producing output (post id, BG source, design values…) so auto-save
 * upserts instead of duplicating on every edit/export.
 */
data class AssetItem(
    val id: String, val uri: String, val label: String,
    val source: String = "",          // e.g. "Background Remover", "AI Image"
    val kind: String = "",            // photo | design | pdf | post | "" = infer
    val createdAt: Long = 0,          // 0 = legacy/unknown date
    val caption: String = "",         // composer posts
    val cutoutUri: String = "",       // alpha PNG for BG re-edit
    val mediaUris: List<String> = emptyList(), // composer post media
    val originId: String = "",        // auto-save upsert key
    val width: Int = 0, val height: Int = 0,   // masonry aspect (0 = unknown)
    val editState: String = ""        // encoded BG editor bg/shadow/aspect
)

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

/** One shortened link from the URL Shortener tool (change #13). */
data class ShortLink(
    val id: String, val longUrl: String, val shortUrl: String,
    val provider: String, // is.gd | v.gd | TinyURL
    val alias: String = "", val createdAt: Long = 0
)

data class InvoiceItem(val description: String, val qty: Double, val rate: Double)

data class Invoice(
    val id: String, val number: String, val type: String, // Invoice | Quotation
    val client: String, val items: List<InvoiceItem>, val taxPercent: Double,
    val discount: Double, val currency: String, val status: String, // Draft | Sent | Paid
    val note: String, val createdAt: Long,
    // Invoice Pro (change #8) — all defaulted so old JSON/backups decode.
    val templateId: String = "classic",
    val clientId: String = "",
    val clientContact: String = "", val clientAddress: String = "",
    val clientTaxId: String = "",
    val shipping: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAt: Long = 0, // 0 = no due date
    val recurringMonthly: Boolean = false
)

/** Saved invoice client — reuse across invoices. */
data class InvoiceClient(
    val id: String, val name: String, val contact: String = "",
    val address: String = "", val taxId: String = "", val createdAt: Long = 0
)

/** Saved product/service line — tap to add to an invoice. */
data class SavedInvoiceItem(
    val id: String, val name: String, val rate: Double,
    val currency: String = "NPR", val unit: String = "", val createdAt: Long = 0
)

/** Business details printed on every invoice (logo = picked image uri). */
data class BusinessProfile(
    val name: String = "", val address: String = "", val contact: String = "",
    val taxId: String = "", val paymentDetails: String = "", val logoUri: String = ""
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

// ---- Landing page templates (user-saved; built-ins live in LandingTemplates.kt) ----
data class LandingSection(
    val key: String, // hero | benefits | features | how | testimonials | pricing | faq | final | custom
    val title: String,
    val headline: String = "", // hero/final headline
    val body: String = "",     // sub-headline (hero/final) or section copy
    val cta: String = ""       // CTA button text (hero/final)
)
data class LandingTemplate(
    val id: String, val name: String, val category: String, val goal: String,
    val sections: List<LandingSection>, val createdAt: Long = 0
)

// ---- Job: CV / Resume + Cover Letter Maker ----
data class CvEntry(
    val id: String, val heading: String = "", val organization: String = "",
    val period: String = "", val location: String = "", val bullets: String = ""
)
/** Europass language row: CEFR level (A1..C2, "" = not set) per skill. */
data class EuropassLanguage(
    val id: String, val language: String = "",
    val listening: String = "", val reading: String = "",
    val spoken: String = "", val writing: String = ""
)
data class CvDocument(
    val id: String, val title: String = "My CV", val templateId: String = "classic-ats",
    val fullName: String = "", val jobTitle: String = "", val email: String = "",
    val phone: String = "", val location: String = "", val links: String = "",
    val summary: String = "", val skills: String = "",
    val experience: List<CvEntry> = emptyList(),
    val education: List<CvEntry> = emptyList(),
    val projects: List<CvEntry> = emptyList(),
    val certifications: String = "", val languages: String = "",
    val createdAt: Long = 0, val updatedAt: Long = 0,
    // #14 design controls — all defaulted so old JSON/backups decode as before.
    val sectionOrder: List<String> = listOf("summary", "skills", "experience",
        "projects", "education", "certifications", "languages"),
    val fontFamily: String = "Sans", // Sans | Serif | Mono (ATS-safe set)
    val fontScale: Float = 1f,        // clamped 0.9..1.1 in the editor/PDF
    val spacing: String = "Normal",   // Compact | Normal | Airy
    val accent: String = "Black",     // dark, print-safe accent name
    val showPhoto: Boolean = false, val photoUri: String = "",
    val showSkillRatings: Boolean = false,
    val skillRatings: Map<String, Int> = emptyMap(), // skill -> 1..5
    // v0.9.2 Europass mode — all defaulted so old JSON/backups decode as before.
    val cvMode: String = "standard", // standard | europass
    val dateOfBirth: String = "", val nationality: String = "",
    val address: String = "", val motherTongue: String = "",
    val languageSkills: List<EuropassLanguage> = emptyList(),
    val digitalSkills: String = "", val additionalInfo: String = ""
)
data class JobApplication(
    val id: String, val company: String = "", val role: String = "",
    val status: String = "Applied", // Wishlist|Applied|Screening|Interview|Offer|Rejected|Accepted
    val appliedDate: String = "",   // ISO yyyy-MM-dd ("" = not applied yet)
    val followUpDate: String = "",  // ISO yyyy-MM-dd
    val location: String = "", val salary: String = "",
    val link: String = "", val notes: String = "",
    val createdAt: Long = 0, val updatedAt: Long = 0
)
data class CoverLetter(
    val id: String, val title: String = "Cover Letter",
    val jobTitle: String = "", val company: String = "",
    val tone: String = "Professional", val template: String = "Formal",
    val cvId: String = "", val body: String = "",
    val createdAt: Long = 0, val updatedAt: Long = 0
)

// ---- Change #17: business documents + expiry reminders ----
/** One saved document from the document generators / template library. */
data class BusinessDoc(
    val id: String, val type: String, // DocTypeDef id, or "template"
    val title: String, val number: String = "", val party: String = "",
    val dateText: String = "", val items: List<InvoiceItem> = emptyList(),
    val fields: Map<String, String> = emptyMap(), // extra fields by key
    val body: String = "", val currency: String = "NPR",
    val taxPercent: Double = 0.0, val discount: Double = 0.0,
    val shipping: Double = 0.0, val paidAmount: Double = 0.0,
    val createdAt: Long = 0
)
data class ExpiryItem(
    val id: String, val name: String, val category: String = "Document",
    val expiryDate: String = "", // ISO yyyy-MM-dd
    val remindDaysBefore: Int = 7, val note: String = "",
    val createdAt: Long = 0
)

// ---- Change #18: marketing/social/job/productivity trackers ----
/** One A/B test in the A/B Test Tracker (counts entered by the user). */
data class AbTestItem(
    val id: String, val name: String, val variantA: String = "A", val variantB: String = "B",
    val visitorsA: Int = 0, val conversionsA: Int = 0,
    val visitorsB: Int = 0, val conversionsB: Int = 0,
    val note: String = "", val createdAt: Long = 0
)
/** Repost reminder: an old post worth resharing (distinct from Repurpose). */
data class RepostReminder(
    val id: String, val title: String, val platform: String = "Instagram",
    val originalDate: String = "", val remindDate: String = "", // ISO yyyy-MM-dd
    val note: String = "", val done: Boolean = false, val createdAt: Long = 0
)
data class HabitItem(
    val id: String, val name: String, val targetPerWeek: Int = 5,
    val doneDates: List<String> = emptyList(), // ISO yyyy-MM-dd
    val createdAt: Long = 0
)
data class ExpenseItem(
    val id: String, val title: String, val amount: Double = 0.0,
    val category: String = "General", val date: String = "", // ISO yyyy-MM-dd
    val note: String = "", val createdAt: Long = 0
)
/** Task extracted/added in Meeting Notes to Tasks. */
data class TaskItem(
    val id: String, val title: String, val owner: String = "",
    val due: String = "", val done: Boolean = false,
    val source: String = "", val createdAt: Long = 0
)

/**
 * One planned/shared repost (v0.9.3 Instagram/Facebook Reposter).
 * [mediaUri] is the user's OWN picked photo/video (persistable content://
 * uri) — never scraped/downloaded from the platform. status: planned |
 * shared. All fields defaulted so old JSON/backups decode unchanged.
 */
data class RepostItem(
    val id: String, val platform: String = "Instagram", // Instagram | Facebook
    val sourceUrl: String = "", val username: String = "", // original creator, no @
    val postId: String = "", val kind: String = "", // reel | post | video | photo | profile
    val caption: String = "", val mediaUri: String = "",
    val mediaType: String = "", // image | video | ""
    val plannedDate: String = "", val plannedTime: String = "",
    val note: String = "", val status: String = "planned", // planned | shared
    val createdAt: Long = 0, val sharedAt: Long = 0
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
    val languageCode: String = DEFAULT_LANGUAGE_CODE, // v0.9.2 UI language (en default)
    val themeMigrated: Boolean = false, // v0.9.1 theme migration done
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
    val starPopupShown: Boolean = false, // v0.9.5 one-time GitHub star popup
    val socialAccounts: List<SocialAccount> = emptyList(),
    val savedCaptions: List<SavedCaption> = emptyList(),
    val savedSnippets: List<Snippet> = emptyList(),
    val hashtagSets: List<HashtagSet> = emptyList(),
    val prompts: List<PromptItem> = emptyList(),
    // Favourite tools (heart in tool header / long-press in Create / Home
    // section — one list). Fresh installs + app reset start with the starter
    // set; an explicitly saved empty list means "no favourites" and is kept.
    val pinnedTools: List<String> = DEFAULT_PINNED,
    val trends: List<TrendNote> = emptyList(),
    val keywordPlans: List<KeywordPlan> = emptyList(),
    val competitors: List<Competitor> = emptyList(),
    val utmLinks: List<UtmLink> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val invoiceClients: List<InvoiceClient> = emptyList(),
    val invoiceSavedItems: List<SavedInvoiceItem> = emptyList(),
    val businessProfile: BusinessProfile = BusinessProfile(),
    val defaultInvoiceTemplate: String = "classic",
    val usageLog: List<UsageEntry> = emptyList(),
    val aiPrices: Map<String, String> = emptyMap(), // "provider|model" -> "inputPer1M,outputPer1M" USD
    val recipes: List<Recipe> = emptyList(),
    val landingTemplates: List<LandingTemplate> = emptyList(), // user's own landing templates
    val cvs: List<CvDocument> = emptyList(),
    val coverLetters: List<CoverLetter> = emptyList(),
    val jobApplications: List<JobApplication> = emptyList(), // Job tracker (#14)
    val shortLinks: List<ShortLink> = emptyList(), // URL Shortener history (#13)
    val businessDocs: List<BusinessDoc> = emptyList(), // document generators (#17)
    val expiryItems: List<ExpiryItem> = emptyList(), // expiry reminders (#17)
    val abTests: List<AbTestItem> = emptyList(), // A/B Test Tracker (#18)
    val repostReminders: List<RepostReminder> = emptyList(), // Repost Reminder (#18)
    val habits: List<HabitItem> = emptyList(), // Habit Tracker (#18)
    val expenses: List<ExpenseItem> = emptyList(), // Expense Tracker (#18)
    val meetingTasks: List<TaskItem> = emptyList(), // Meeting Notes to Tasks (#18)
    val repostQueue: List<RepostItem> = emptyList(), // IG/FB Reposter queue (v0.9.3)
    val pomodoroSessions: Int = 0, // completed focus sessions (#18)
    val pomodoroMinutes: Int = 0,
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
    // Unreadable ciphertext is parked here (never overwritten) instead of
    // being silently destroyed by the next save; see load().
    private val UNREADABLE_KEY = stringPreferencesKey("app_data_json_unreadable")

    // ---- Encryption at rest (v0.9.1 security audit) ----
    // AppData holds spendable secrets (AI API keys, WordPress application
    // passwords, social tokens). It used to sit in DataStore as plain JSON,
    // readable via device backup / forensic extraction. Now the whole JSON
    // blob is AES-256-GCM encrypted with a non-exportable AndroidKeyStore
    // key; DataStore only ever holds "enc:v1:<base64 iv+ciphertext>".
    // Legacy plain JSON (pre-v0.9.1 installs) is decoded as-is and rewritten
    // encrypted on first load, so no user keys are lost in migration.
    // The Keystore key never leaves the device and is excluded from backup
    // (res/xml/backup_rules.xml), so the user-facing backup export remains
    // the way to move data to a new phone.
    internal const val ENC_PREFIX = "enc:v1:"
    private const val KEY_ALIAS = "digiroom_app_data_v1"

    private fun keystoreKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            // We supply a fresh SecureRandom 96-bit IV per save (stored with
            // the ciphertext). AndroidKeyStore rejects caller-provided GCM
            // IVs when randomized encryption is required, so it must be off.
            .setRandomizedEncryptionRequired(false)
            .build())
        return gen.generateKey()
    }

    /** Pure AES-GCM wrap (unit-tested); format: enc:v1: + base64(iv || ct). */
    internal fun encryptWithKey(key: SecretKey, plain: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return ENC_PREFIX + Base64.getEncoder().encodeToString(iv + ct)
    }

    internal fun decryptWithKey(key: SecretKey, stored: String): String {
        require(stored.startsWith(ENC_PREFIX)) { "not encrypted app data" }
        val raw = Base64.getDecoder().decode(stored.removePrefix(ENC_PREFIX))
        require(raw.size > 12) { "truncated encrypted app data" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        return String(cipher.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8)
    }

    private fun encrypt(plain: String): String = encryptWithKey(keystoreKey(), plain)
    private fun decrypt(stored: String): String = decryptWithKey(keystoreKey(), stored)

    suspend fun load(context: Context): AppData {
        val raw = context.dataStore.data.first()[KEY] ?: return AppData()
        if (!raw.startsWith(ENC_PREFIX)) {
            // Legacy plain JSON: decode, then migrate to encrypted in place.
            // The edit re-checks the current value so a concurrent save from
            // a worker is never clobbered by the migration rewrite.
            val data = try { decode(JSONObject(raw)) } catch (e: Exception) { return AppData() }
            try {
                context.dataStore.edit { prefs ->
                    if (prefs[KEY] == raw) prefs[KEY] = encrypt(raw)
                }
            } catch (_: Exception) { /* next load/save retries; data still readable */ }
            return data
        }
        return try {
            decode(JSONObject(decrypt(raw)))
        } catch (e: Exception) {
            // Key lost/invalidated (e.g. restored ciphertext without its
            // Keystore key). Park the blob untouched for possible manual
            // recovery rather than letting the next save overwrite it, and
            // start fresh so the app stays usable (backup import restores).
            try {
                context.dataStore.edit { prefs ->
                    if (prefs[UNREADABLE_KEY] == null) prefs[UNREADABLE_KEY] = raw
                    if (prefs[KEY] == raw) prefs.remove(KEY)
                }
            } catch (_: Exception) {}
            AppData()
        }
    }

    suspend fun save(context: Context, data: AppData) {
        val stored = encrypt(encode(data).toString())
        context.dataStore.edit { it[KEY] = stored }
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
            put("websiteId", it.websiteId); put("featuredImagePath", it.featuredImagePath); put("mediaPaths", JSONArray(it.mediaPaths))
            put("plagiarismSimilarity", it.plagiarismSimilarity); put("plagiarismCheckedAt", it.plagiarismCheckedAt)
            put("plagiarismAiRisk", it.plagiarismAiRisk); put("plagiarismFlaggedCount", it.plagiarismFlaggedCount) }) } })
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
            put("id", it.id); put("uri", it.uri); put("label", it.label)
            put("source", it.source); put("kind", it.kind); put("createdAt", it.createdAt)
            put("caption", it.caption); put("cutoutUri", it.cutoutUri)
            put("mediaUris", JSONArray(it.mediaUris)); put("originId", it.originId)
            put("width", it.width); put("height", it.height); put("editState", it.editState) }) } })
        put("backendUrl", d.backendUrl)
        put("apiKeys", JSONObject(d.apiKeys))
        put("publishingMode", d.publishingMode)
        put("themeMode", d.themeMode)
        put("languageCode", normalizeLanguageCode(d.languageCode))
        put("themeMigrated", d.themeMigrated)
        put("selectedModels", JSONObject(d.selectedModels))
        put("defaultTextProvider", d.defaultTextProvider)
        put("blogTemplateEnabled", d.blogTemplateEnabled)
        put("blogTemplateText", d.blogTemplateText)
        put("githubRepo", d.githubRepo)
        put("autoUpdateCheck", d.autoUpdateCheck)
        put("onboardingDone", d.onboardingDone)
        put("starPopupShown", d.starPopupShown)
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
            put("createdAt", it.createdAt)
            put("templateId", it.templateId); put("clientId", it.clientId)
            put("clientContact", it.clientContact); put("clientAddress", it.clientAddress)
            put("clientTaxId", it.clientTaxId); put("shipping", it.shipping)
            put("paidAmount", it.paidAmount); put("dueAt", it.dueAt)
            put("recurringMonthly", it.recurringMonthly) }) } })
        put("invoiceClients", JSONArray().apply { d.invoiceClients.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("contact", it.contact)
            put("address", it.address); put("taxId", it.taxId); put("createdAt", it.createdAt) }) } })
        put("invoiceSavedItems", JSONArray().apply { d.invoiceSavedItems.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("rate", it.rate)
            put("currency", it.currency); put("unit", it.unit); put("createdAt", it.createdAt) }) } })
        put("businessProfile", JSONObject().apply {
            put("name", d.businessProfile.name); put("address", d.businessProfile.address)
            put("contact", d.businessProfile.contact); put("taxId", d.businessProfile.taxId)
            put("paymentDetails", d.businessProfile.paymentDetails)
            put("logoUri", d.businessProfile.logoUri) })
        put("defaultInvoiceTemplate", d.defaultInvoiceTemplate)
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
        put("landingTemplates", JSONArray().apply { d.landingTemplates.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("category", it.category)
            put("goal", it.goal); put("createdAt", it.createdAt)
            put("sections", JSONArray().apply { it.sections.forEach { sec -> put(JSONObject().apply {
                put("key", sec.key); put("title", sec.title); put("headline", sec.headline)
                put("body", sec.body); put("cta", sec.cta) }) } }) }) } })
        fun cvEntries(list: List<CvEntry>) = JSONArray().apply { list.forEach { put(JSONObject().apply {
            put("id", it.id); put("heading", it.heading); put("organization", it.organization)
            put("period", it.period); put("location", it.location); put("bullets", it.bullets) }) } }
        put("cvs", JSONArray().apply { d.cvs.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("templateId", it.templateId)
            put("fullName", it.fullName); put("jobTitle", it.jobTitle); put("email", it.email)
            put("phone", it.phone); put("location", it.location); put("links", it.links)
            put("summary", it.summary); put("skills", it.skills)
            put("experience", cvEntries(it.experience)); put("education", cvEntries(it.education))
            put("projects", cvEntries(it.projects)); put("certifications", it.certifications)
            put("languages", it.languages); put("createdAt", it.createdAt); put("updatedAt", it.updatedAt)
            put("sectionOrder", JSONArray(it.sectionOrder)); put("fontFamily", it.fontFamily)
            put("fontScale", it.fontScale.toDouble()); put("spacing", it.spacing)
            put("accent", it.accent); put("showPhoto", it.showPhoto); put("photoUri", it.photoUri)
            put("showSkillRatings", it.showSkillRatings)
            put("skillRatings", JSONObject(it.skillRatings))
            put("cvMode", it.cvMode); put("dateOfBirth", it.dateOfBirth)
            put("nationality", it.nationality); put("address", it.address)
            put("motherTongue", it.motherTongue)
            put("languageSkills", JSONArray().apply { it.languageSkills.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("language", l.language)
                    put("listening", l.listening); put("reading", l.reading)
                    put("spoken", l.spoken); put("writing", l.writing) }) } })
            put("digitalSkills", it.digitalSkills)
            put("additionalInfo", it.additionalInfo) }) } })
        put("coverLetters", JSONArray().apply { d.coverLetters.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("jobTitle", it.jobTitle)
            put("company", it.company); put("tone", it.tone); put("template", it.template)
            put("cvId", it.cvId); put("body", it.body)
            put("createdAt", it.createdAt); put("updatedAt", it.updatedAt) }) } })
        put("jobApplications", JSONArray().apply { d.jobApplications.forEach { put(JSONObject().apply {
            put("id", it.id); put("company", it.company); put("role", it.role)
            put("status", it.status); put("appliedDate", it.appliedDate)
            put("followUpDate", it.followUpDate); put("location", it.location)
            put("salary", it.salary); put("link", it.link); put("notes", it.notes)
            put("createdAt", it.createdAt); put("updatedAt", it.updatedAt) }) } })
        put("shortLinks", JSONArray().apply { d.shortLinks.forEach { put(JSONObject().apply {
            put("id", it.id); put("longUrl", it.longUrl); put("shortUrl", it.shortUrl)
            put("provider", it.provider); put("alias", it.alias); put("createdAt", it.createdAt) }) } })
        put("businessDocs", JSONArray().apply { d.businessDocs.forEach { put(JSONObject().apply {
            put("id", it.id); put("type", it.type); put("title", it.title)
            put("number", it.number); put("party", it.party); put("dateText", it.dateText)
            put("items", JSONArray().apply { it.items.forEach { item -> put(JSONObject().apply {
                put("description", item.description); put("qty", item.qty); put("rate", item.rate) }) } })
            put("fields", JSONObject(it.fields)); put("body", it.body)
            put("currency", it.currency); put("taxPercent", it.taxPercent)
            put("discount", it.discount); put("shipping", it.shipping)
            put("paidAmount", it.paidAmount); put("createdAt", it.createdAt) }) } })
        put("expiryItems", JSONArray().apply { d.expiryItems.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("category", it.category)
            put("expiryDate", it.expiryDate); put("remindDaysBefore", it.remindDaysBefore)
            put("note", it.note); put("createdAt", it.createdAt) }) } })
        put("abTests", JSONArray().apply { d.abTests.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("variantA", it.variantA)
            put("variantB", it.variantB); put("visitorsA", it.visitorsA)
            put("conversionsA", it.conversionsA); put("visitorsB", it.visitorsB)
            put("conversionsB", it.conversionsB); put("note", it.note)
            put("createdAt", it.createdAt) }) } })
        put("repostReminders", JSONArray().apply { d.repostReminders.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("platform", it.platform)
            put("originalDate", it.originalDate); put("remindDate", it.remindDate)
            put("note", it.note); put("done", it.done); put("createdAt", it.createdAt) }) } })
        put("habits", JSONArray().apply { d.habits.forEach { put(JSONObject().apply {
            put("id", it.id); put("name", it.name); put("targetPerWeek", it.targetPerWeek)
            put("doneDates", JSONArray(it.doneDates)); put("createdAt", it.createdAt) }) } })
        put("expenses", JSONArray().apply { d.expenses.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("amount", it.amount)
            put("category", it.category); put("date", it.date); put("note", it.note)
            put("createdAt", it.createdAt) }) } })
        put("meetingTasks", JSONArray().apply { d.meetingTasks.forEach { put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("owner", it.owner)
            put("due", it.due); put("done", it.done); put("source", it.source)
            put("createdAt", it.createdAt) }) } })
        put("repostQueue", JSONArray().apply { d.repostQueue.forEach { put(JSONObject().apply {
            put("id", it.id); put("platform", it.platform); put("sourceUrl", it.sourceUrl)
            put("username", it.username); put("postId", it.postId); put("kind", it.kind)
            put("caption", it.caption); put("mediaUri", it.mediaUri)
            put("mediaType", it.mediaType); put("plannedDate", it.plannedDate)
            put("plannedTime", it.plannedTime); put("note", it.note)
            put("status", it.status); put("createdAt", it.createdAt)
            put("sharedAt", it.sharedAt) }) } })
        put("pomodoroSessions", d.pomodoroSessions)
        put("pomodoroMinutes", d.pomodoroMinutes)
        put("automation", JSONObject(d.automation))
    }

    /** Backup file: metadata wrapper around the normal AppData JSON. */
    fun backupEncode(d: AppData, version: String, exportedAt: Long): String =
        JSONObject().apply {
            put("app", "DigitalRoom"); put("type", "backup")
            put("version", version); put("exportedAt", exportedAt); put("schema", 10)
            // The export is intentionally plain JSON (portable restore), so it
            // carries every secret in clear text — say so inside the file too,
            // not only in the export UI warning.
            put("containsSecrets", true)
            put("warning", "This backup contains API keys, WordPress passwords " +
                "and social tokens in plain text. Keep it private.")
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
            o.has("brands") || o.has("apiKeys") || o.has("drafts") || o.has("wpSites") || o.has("assets") -> decode(o)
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
                r.optString("featuredImagePath"), strList(r, "mediaPaths"),
                r.optInt("plagiarismSimilarity", -1), r.optLong("plagiarismCheckedAt"),
                r.optString("plagiarismAiRisk"), r.optInt("plagiarismFlaggedCount")) }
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
            AssetItem(r.getString("id"), r.optString("uri"), r.optString("label"),
                r.optString("source"), r.optString("kind"), r.optLong("createdAt"),
                r.optString("caption"), r.optString("cutoutUri"),
                strList(r, "mediaUris"), r.optString("originId"),
                r.optInt("width"), r.optInt("height"), r.optString("editState")) }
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
            themeMode = migrateThemeMode(o.optString("themeMode", "System"),
                o.optBoolean("onboardingDone", true),
                o.optBoolean("themeMigrated", false)),
            themeMigrated = true,
            languageCode = normalizeLanguageCode(o.optString("languageCode", DEFAULT_LANGUAGE_CODE)),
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
            starPopupShown = o.optBoolean("starPopupShown", false),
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
            // Missing field (very old JSON) = starter favourites, as before;
            // a present-but-empty list = user removed every favourite.
            pinnedTools = if (o.has("pinnedTools")) strListOf(o, "pinnedTools") else DEFAULT_PINNED,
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
                    r.optDouble("taxPercent", 0.0), r.optDouble("discount", 0.0),
                    r.optString("currency", "NPR"), r.optString("status", "Draft"),
                    r.optString("note"), r.optLong("createdAt"),
                    r.optString("templateId", "classic"), r.optString("clientId"),
                    r.optString("clientContact"), r.optString("clientAddress"),
                    r.optString("clientTaxId"), r.optDouble("shipping", 0.0),
                    r.optDouble("paidAmount", 0.0), r.optLong("dueAt"),
                    r.optBoolean("recurringMonthly")) },
            invoiceClients = (0 until arr("invoiceClients").length()).map { val r = arr("invoiceClients").getJSONObject(it)
                InvoiceClient(r.optString("id"), r.optString("name"), r.optString("contact"),
                    r.optString("address"), r.optString("taxId"), r.optLong("createdAt")) },
            invoiceSavedItems = (0 until arr("invoiceSavedItems").length()).map { val r = arr("invoiceSavedItems").getJSONObject(it)
                SavedInvoiceItem(r.optString("id"), r.optString("name"), r.optDouble("rate", 0.0),
                    r.optString("currency", "NPR"), r.optString("unit"), r.optLong("createdAt")) },
            businessProfile = o.optJSONObject("businessProfile")?.let { r ->
                BusinessProfile(r.optString("name"), r.optString("address"), r.optString("contact"),
                    r.optString("taxId"), r.optString("paymentDetails"), r.optString("logoUri"))
            } ?: BusinessProfile(),
            defaultInvoiceTemplate = o.optString("defaultInvoiceTemplate", "classic"),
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
            landingTemplates = (0 until arr("landingTemplates").length()).map { val r = arr("landingTemplates").getJSONObject(it)
                val secs = r.optJSONArray("sections") ?: JSONArray()
                LandingTemplate(r.optString("id"), r.optString("name"), r.optString("category"),
                    r.optString("goal"),
                    (0 until secs.length()).map { i -> val sec = secs.getJSONObject(i)
                        LandingSection(sec.optString("key", "custom"), sec.optString("title"),
                            sec.optString("headline"), sec.optString("body"), sec.optString("cta")) },
                    r.optLong("createdAt")) },
            cvs = (0 until arr("cvs").length()).map { val r = arr("cvs").getJSONObject(it)
                fun entries(name: String): List<CvEntry> {
                    val a = r.optJSONArray(name) ?: JSONArray()
                    return (0 until a.length()).map { i -> val e = a.getJSONObject(i)
                        CvEntry(e.optString("id"), e.optString("heading"), e.optString("organization"),
                            e.optString("period"), e.optString("location"), e.optString("bullets")) }
                }
                CvDocument(r.optString("id"), r.optString("title", "My CV"),
                    r.optString("templateId", "classic-ats"), r.optString("fullName"),
                    r.optString("jobTitle"), r.optString("email"), r.optString("phone"),
                    r.optString("location"), r.optString("links"), r.optString("summary"),
                    r.optString("skills"), entries("experience"), entries("education"),
                    entries("projects"), r.optString("certifications"), r.optString("languages"),
                    r.optLong("createdAt"), r.optLong("updatedAt"),
                    strListOf(r, "sectionOrder").ifEmpty {
                        listOf("summary", "skills", "experience", "projects",
                            "education", "certifications", "languages") },
                    r.optString("fontFamily", "Sans"),
                    r.optDouble("fontScale", 1.0).toFloat().coerceIn(0.9f, 1.1f),
                    r.optString("spacing", "Normal"), r.optString("accent", "Black"),
                    r.optBoolean("showPhoto"), r.optString("photoUri"),
                    r.optBoolean("showSkillRatings"),
                    r.optJSONObject("skillRatings")?.let { m ->
                        m.keys().asSequence().associateWith { m.optInt(it).coerceIn(1, 5) }
                    } ?: emptyMap(),
                    r.optString("cvMode", "standard"), r.optString("dateOfBirth"),
                    r.optString("nationality"), r.optString("address"),
                    r.optString("motherTongue"),
                    (r.optJSONArray("languageSkills") ?: JSONArray()).let { a ->
                        (0 until a.length()).map { i -> val l = a.getJSONObject(i)
                            EuropassLanguage(l.optString("id"), l.optString("language"),
                                l.optString("listening"), l.optString("reading"),
                                l.optString("spoken"), l.optString("writing")) } },
                    r.optString("digitalSkills"), r.optString("additionalInfo")) },
            coverLetters = (0 until arr("coverLetters").length()).map { val r = arr("coverLetters").getJSONObject(it)
                CoverLetter(r.optString("id"), r.optString("title", "Cover Letter"),
                    r.optString("jobTitle"), r.optString("company"),
                    r.optString("tone", "Professional"), r.optString("template", "Formal"),
                    r.optString("cvId"), r.optString("body"),
                    r.optLong("createdAt"), r.optLong("updatedAt")) },
            jobApplications = (0 until arr("jobApplications").length()).map { val r = arr("jobApplications").getJSONObject(it)
                JobApplication(r.optString("id"), r.optString("company"), r.optString("role"),
                    r.optString("status", "Applied"), r.optString("appliedDate"),
                    r.optString("followUpDate"), r.optString("location"), r.optString("salary"),
                    r.optString("link"), r.optString("notes"),
                    r.optLong("createdAt"), r.optLong("updatedAt")) },
            shortLinks = (0 until arr("shortLinks").length()).map { val r = arr("shortLinks").getJSONObject(it)
                ShortLink(r.optString("id"), r.optString("longUrl"), r.optString("shortUrl"),
                    r.optString("provider"), r.optString("alias"), r.optLong("createdAt")) },
            businessDocs = (0 until arr("businessDocs").length()).map { val r = arr("businessDocs").getJSONObject(it)
                val itemsArr = r.optJSONArray("items") ?: JSONArray()
                BusinessDoc(r.optString("id"), r.optString("type"), r.optString("title"),
                    r.optString("number"), r.optString("party"), r.optString("dateText"),
                    (0 until itemsArr.length()).map { i -> val item = itemsArr.getJSONObject(i)
                        InvoiceItem(item.optString("description"), item.optDouble("qty", 1.0),
                            item.optDouble("rate", 0.0)) },
                    strMapOf(r, "fields"), r.optString("body"),
                    r.optString("currency", "NPR"), r.optDouble("taxPercent", 0.0),
                    r.optDouble("discount", 0.0), r.optDouble("shipping", 0.0),
                    r.optDouble("paidAmount", 0.0), r.optLong("createdAt")) },
            expiryItems = (0 until arr("expiryItems").length()).map { val r = arr("expiryItems").getJSONObject(it)
                ExpiryItem(r.optString("id"), r.optString("name"),
                    r.optString("category", "Document"), r.optString("expiryDate"),
                    r.optInt("remindDaysBefore", 7), r.optString("note"),
                    r.optLong("createdAt")) },
            abTests = (0 until arr("abTests").length()).map { val r = arr("abTests").getJSONObject(it)
                AbTestItem(r.optString("id"), r.optString("name"),
                    r.optString("variantA", "A"), r.optString("variantB", "B"),
                    r.optInt("visitorsA"), r.optInt("conversionsA"),
                    r.optInt("visitorsB"), r.optInt("conversionsB"),
                    r.optString("note"), r.optLong("createdAt")) },
            repostReminders = (0 until arr("repostReminders").length()).map { val r = arr("repostReminders").getJSONObject(it)
                RepostReminder(r.optString("id"), r.optString("title"),
                    r.optString("platform", "Instagram"), r.optString("originalDate"),
                    r.optString("remindDate"), r.optString("note"),
                    r.optBoolean("done"), r.optLong("createdAt")) },
            habits = (0 until arr("habits").length()).map { val r = arr("habits").getJSONObject(it)
                HabitItem(r.optString("id"), r.optString("name"),
                    r.optInt("targetPerWeek", 5), strListOf(r, "doneDates"),
                    r.optLong("createdAt")) },
            expenses = (0 until arr("expenses").length()).map { val r = arr("expenses").getJSONObject(it)
                ExpenseItem(r.optString("id"), r.optString("title"), r.optDouble("amount", 0.0),
                    r.optString("category", "General"), r.optString("date"),
                    r.optString("note"), r.optLong("createdAt")) },
            meetingTasks = (0 until arr("meetingTasks").length()).map { val r = arr("meetingTasks").getJSONObject(it)
                TaskItem(r.optString("id"), r.optString("title"), r.optString("owner"),
                    r.optString("due"), r.optBoolean("done"), r.optString("source"),
                    r.optLong("createdAt")) },
            repostQueue = (0 until arr("repostQueue").length()).map { val r = arr("repostQueue").getJSONObject(it)
                RepostItem(r.optString("id"), r.optString("platform", "Instagram"),
                    r.optString("sourceUrl"), r.optString("username"),
                    r.optString("postId"), r.optString("kind"), r.optString("caption"),
                    r.optString("mediaUri"), r.optString("mediaType"),
                    r.optString("plannedDate"), r.optString("plannedTime"),
                    r.optString("note"), r.optString("status", "planned"),
                    r.optLong("createdAt"), r.optLong("sharedAt")) },
            pomodoroSessions = o.optInt("pomodoroSessions"),
            pomodoroMinutes = o.optInt("pomodoroMinutes"),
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
