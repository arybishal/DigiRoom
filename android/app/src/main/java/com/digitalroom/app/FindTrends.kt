package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// =====================================================================
// Find Trends (inside Trend Tracker — no duplicate tool).
// Source: Google Trends "Trending now" public RSS, one feed per country:
//   https://trends.google.com/trending/rss?geo=NP   (uppercase ISO code)
// No API key. Each item: trending search, ht:approx_traffic bucket,
// pubDate (when it started trending), picture, linked news stories.
// The feed returns ~10 newest trends per country, no category filter —
// niche filtering happens on-device over the fetched items, and AI niche
// ideas (user's own key) are labelled as AI ideas, never as live data.
// =====================================================================

data class TrendCountry(val name: String, val geo: String)

val TREND_COUNTRIES = listOf(
    TrendCountry("Nepal", "NP"), TrendCountry("India", "IN"),
    TrendCountry("UAE", "AE"), TrendCountry("United States", "US"),
    TrendCountry("United Kingdom", "GB"), TrendCountry("Pakistan", "PK"),
    TrendCountry("Bangladesh", "BD"), TrendCountry("Sri Lanka", "LK"),
    TrendCountry("Qatar", "QA"), TrendCountry("Saudi Arabia", "SA"),
    TrendCountry("Kuwait", "KW"), TrendCountry("Oman", "OM"),
    TrendCountry("Australia", "AU"), TrendCountry("Canada", "CA"),
    TrendCountry("Germany", "DE"), TrendCountry("France", "FR"),
    TrendCountry("Japan", "JP"), TrendCountry("South Korea", "KR"),
    TrendCountry("Indonesia", "ID"), TrendCountry("Malaysia", "MY"),
    TrendCountry("Philippines", "PH"), TrendCountry("Singapore", "SG"),
    TrendCountry("South Africa", "ZA"), TrendCountry("Nigeria", "NG"),
    TrendCountry("Brazil", "BR"), TrendCountry("Mexico", "MX"),
    TrendCountry("Spain", "ES"), TrendCountry("Italy", "IT"),
    TrendCountry("Netherlands", "NL"), TrendCountry("Turkey", "TR"),
    TrendCountry("Egypt", "EG")
)

data class FoundTrend(
    val title: String,
    val traffic: String,          // ht:approx_traffic bucket, e.g. "10,000+"
    val startedAt: String,        // pubDate as the feed gives it
    val newsTitle: String,
    val newsUrl: String,
    val newsSource: String
) {
    /** Google Trends explore link for this search in the chosen country. */
    fun exploreUrl(geo: String): String =
        "https://trends.google.com/trends/explore?q=" +
            URLEncoder.encode(title, "UTF-8") + "&geo=" + geo
}

fun googleTrendsRssUrl(geo: String): String =
    "https://trends.google.com/trending/rss?geo=" + geo.uppercase()

private fun trendXmlUnescape(s: String): String = s
    .replace("<![CDATA[", "").replace("]]>", "")
    .replace("&lt;", "<").replace("&gt;", ">")
    .replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'")
    .replace("&amp;", "&").trim()

private fun tagText(block: String, tag: String): String {
    val m = Regex("<$tag>(.*?)</$tag>", RegexOption.DOT_MATCHES_ALL).find(block)
    return m?.let { trendXmlUnescape(it.groupValues[1]) } ?: ""
}

/** Parse Google Trends Trending-now RSS into found trends (pure, tested). */
fun parseGoogleTrendsRss(xml: String): List<FoundTrend> {
    val items = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
        .findAll(xml).map { it.groupValues[1] }.toList()
    return items.mapNotNull { block ->
        val title = tagText(block, "title")
        if (title.isBlank()) return@mapNotNull null
        // First linked news story, if the feed carries one.
        val news = Regex("<ht:news_item>(.*?)</ht:news_item>", RegexOption.DOT_MATCHES_ALL)
            .find(block)?.groupValues?.get(1) ?: ""
        FoundTrend(
            title = title,
            traffic = tagText(block, "ht:approx_traffic"),
            startedAt = tagText(block, "pubDate"),
            newsTitle = tagText(news, "ht:news_item_title"),
            newsUrl = tagText(news, "ht:news_item_url"),
            newsSource = tagText(news, "ht:news_item_source")
        )
    }.distinctBy { it.title.lowercase() }
}

/**
 * Niche filter over fetched trends: every niche word must appear in the
 * trend title or its news context. Blank niche = all trends.
 */
fun filterTrendsByNiche(trends: List<FoundTrend>, niche: String): List<FoundTrend> {
    val words = niche.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 1 }
    if (words.isEmpty()) return trends
    return trends.filter { t ->
        val hay = (t.title + " " + t.newsTitle + " " + t.newsSource).lowercase()
        words.all { hay.contains(it) }
    }
}

/** True when this found trend is already in the saved trends store. */
fun isTrendSaved(saved: List<TrendNote>, title: String): Boolean =
    saved.any { it.title.trim().equals(title.trim(), ignoreCase = true) }

fun nicheTrendIdeasPrompt(niche: String, country: String, liveTitles: List<String>): String = """
    A social media manager in $country works in this niche: $niche.
    ${if (liveTitles.isNotEmpty())
        "These searches are trending in $country right now (Google Trends):\n" +
            liveTitles.joinToString("\n") { "- $it" } +
            "\nUse them only where they genuinely fit the niche; say so when one does not fit."
      else "No live trend list is available; base ideas on evergreen niche angles and say that clearly."}
    Give 6 numbered content ideas for this niche and country. Each: trend/angle name, hook line,
    format (Reel/carousel/post/story), and why it fits $country audiences.
    Never invent statistics, prices or fake claims. These are AI ideas, not live trend data.
""".trimIndent()

// ---------- Fetch + last-fetch cache ----------
private const val TREND_CACHE_PREFS = "trend_cache"

private fun cacheTrendFeed(ctx: Context, geo: String, xml: String) {
    ctx.getSharedPreferences(TREND_CACHE_PREFS, Context.MODE_PRIVATE).edit()
        .putString("xml_$geo", xml)
        .putLong("at_$geo", System.currentTimeMillis()).apply()
}

private fun cachedTrendFeed(ctx: Context, geo: String): Pair<String, Long>? {
    val p = ctx.getSharedPreferences(TREND_CACHE_PREFS, Context.MODE_PRIVATE)
    val xml = p.getString("xml_$geo", null) ?: return null
    return xml to p.getLong("at_$geo", 0L)
}

suspend fun fetchGoogleTrends(ctx: Context, geo: String): Result<List<FoundTrend>> =
    withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(googleTrendsRssUrl(geo)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 20000
                setRequestProperty("User-Agent", "DigiRoom Android (trend tracker)")
                setRequestProperty("Accept", "application/rss+xml, text/xml")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(Exception(
                    if (code == 400) "Google Trends has no feed for this country (HTTP 400)."
                    else "Google Trends fetch failed (HTTP $code). Try again in a bit."))
            }
            val xml = conn.inputStream.bufferedReader().use { it.readText() }
            val trends = parseGoogleTrendsRss(xml)
            if (trends.isEmpty()) return@withContext Result.failure(
                Exception("Google Trends returned no trends for this country right now."))
            cacheTrendFeed(ctx, geo, xml)
            Result.success(trends)
        } catch (e: Exception) {
            Result.failure(Exception("Could not reach Google Trends: ${e.message ?: "network error"}"))
        } finally { conn?.disconnect() }
    }

// ---------- UI section (top of Trend Tracker) ----------
@Composable
fun FindTrendsSection(d: AppData, update: ((AppData) -> AppData) -> Unit,
                      goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var country by remember { mutableStateOf(TREND_COUNTRIES.first()) }
    var niche by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<FoundTrend>>(emptyList()) }
    var fetchedAt by remember { mutableStateOf(0L) }
    var fromCache by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var aiIdeas by remember { mutableStateOf<List<String>>(emptyList()) }
    var aiBusy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val visible = filterTrendsByNiche(found, niche)

    fun loadCached(c: TrendCountry) {
        val cached = cachedTrendFeed(ctx, c.geo)
        if (cached != null) {
            found = parseGoogleTrendsRss(cached.first)
            fetchedAt = cached.second; fromCache = true
        } else { found = emptyList(); fetchedAt = 0L; fromCache = false }
        error = ""; aiIdeas = emptyList()
    }
    LaunchedEffect(Unit) { loadCached(country) }

    CardBox(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Whatshot, null, tint = Ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Find Trends", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Ink)
        }
        Text("See what is trending in a country right now, filter by your niche, and save the ones that fit.",
            color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Text("Country", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
        Spacer(Modifier.height(8.dp))
        ChipRow(TREND_COUNTRIES.map { it.name }, country.name) { name ->
            country = TREND_COUNTRIES.first { it.name == name }
            loadCached(country)
        }
        Spacer(Modifier.height(12.dp))
        Field(niche, { niche = it }, "Your niche (optional) — e.g. fashion, food, tech")
        Spacer(Modifier.height(12.dp))
        PillButton(
            if (loading) "Finding trends…" else "Find trends in ${country.name}",
            Modifier.fillMaxWidth()) {
            if (loading) return@PillButton
            loading = true; error = ""
            scope.launch {
                fetchGoogleTrends(ctx, country.geo)
                    .onSuccess {
                        found = it; fetchedAt = System.currentTimeMillis(); fromCache = false
                    }
                    .onFailure { error = it.message ?: "Fetch failed" }
                loading = false
            }
        }
        if (loading) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = Ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Asking Google Trends (${country.geo})…", color = Muted, fontSize = 13.sp)
            }
        }
        if (error.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(error, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            if (found.isNotEmpty())
                Text("Showing the last fetched list below.", color = Muted, fontSize = 12.sp)
        }
        if (found.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Source: Google Trends · ${country.name} (${country.geo})" +
                    if (fetchedAt > 0) " · ${if (fromCache) "cached" else "fetched"} ${fmtDateTime(fetchedAt)}" else "",
                color = Muted, fontSize = 12.sp)
            if (niche.isNotBlank())
                Text("${visible.size} of ${found.size} trends match “${niche.trim()}”.",
                    color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            if (visible.isEmpty()) {
                Text("No live trend matches this niche right now. Clear the niche to see all ${found.size}, " +
                    "or get AI niche ideas below.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
            visible.forEach { t ->
                val saved = isTrendSaved(d.trends, t.title)
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(t.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                    val meta = listOfNotNull(
                        t.traffic.takeIf { it.isNotBlank() }?.let { "$it searches" },
                        t.newsSource.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, color = Muted, fontSize = 12.sp)
                    if (t.newsTitle.isNotBlank())
                        Text(t.newsTitle, color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(if (saved) "Saved ✓" else "Save trend", Modifier.weight(1f),
                            dark = !saved) {
                            if (saved) { toast("Already in your saved trends"); return@PillButton }
                            update { data ->
                                if (isTrendSaved(data.trends, t.title)) data
                                else data.copy(trends = listOf(TrendNote(
                                    newId(), t.title, "Google Trends",
                                    t.newsUrl.ifBlank { t.exploreUrl(country.geo) },
                                    "Trending in ${country.name}" +
                                        (if (t.traffic.isNotBlank()) " · ${t.traffic} searches" else "") +
                                        " · via Google Trends",
                                    data.activeBrandId, System.currentTimeMillis())) + data.trends)
                            }
                            toast("Trend saved")
                        }
                        PillButton("Open", Modifier.weight(1f), dark = false) {
                            val url = t.newsUrl.ifBlank { t.exploreUrl(country.geo) }
                            // Feed content is remote input: only ever hand
                            // http(s) URLs to other apps (no intent:/file:).
                            try {
                                val uri = Uri.parse(url)
                                if (uri.scheme == "https" || uri.scheme == "http")
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                else toast("Could not open link")
                            }
                            catch (_: Exception) { toast("Could not open link") }
                        }
                    }
                }
                HorizontalDivider(color = Hairline)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("AI niche ideas", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
        Text("AI suggestions for your niche in ${country.name}, using the live list above when available. " +
            "Ideas only — not live trend data.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(10.dp))
        if (!aiReady(d)) {
            PillButton("Connect AI in Workspace", Modifier.fillMaxWidth(), dark = false) { goWorkspace() }
        } else {
            PillButton(if (aiBusy) "Asking AI…" else "Get AI niche ideas", Modifier.fillMaxWidth(),
                dark = false) {
                if (aiBusy) return@PillButton
                if (niche.isBlank()) { toast("Write your niche first"); return@PillButton }
                aiBusy = true; aiIdeas = emptyList()
                run(nicheTrendIdeasPrompt(niche.trim(), country.name, found.map { it.title }),
                    { text -> aiIdeas = parseListItems(text, 6) }) { aiBusy = false }
            }
        }
        if (aiIdeas.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ResultCards(aiIdeas, "trend", "AI niche · ${niche.trim()} · ${country.name}",
                d, update, toast)
        }
    }
}
