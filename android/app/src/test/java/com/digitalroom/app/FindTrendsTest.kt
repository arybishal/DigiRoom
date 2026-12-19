package com.digitalroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FindTrendsTest {
    private val rss = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0" xmlns:ht="https://trends.google.com/trending/rss">
        <channel><title>Daily Search Trends</title>
        <item>
          <title>nepal cricket</title>
          <ht:approx_traffic>10,000+</ht:approx_traffic>
          <pubDate>Sat, 19 Dec 2026 10:00:00 -0800</pubDate>
          <ht:news_item>
            <ht:news_item_title>Nepal &amp; India clash in final</ht:news_item_title>
            <ht:news_item_url>https://example.com/news/1</ht:news_item_url>
            <ht:news_item_source>Example News</ht:news_item_source>
          </ht:news_item>
        </item>
        <item>
          <title><![CDATA[winter fashion sale]]></title>
          <ht:approx_traffic>2,000+</ht:approx_traffic>
          <pubDate>Sat, 19 Dec 2026 09:00:00 -0800</pubDate>
        </item>
        <item><title>nepal cricket</title></item>
        </channel></rss>
    """.trimIndent()

    @Test fun parsesGoogleTrendsRss() {
        val trends = parseGoogleTrendsRss(rss)
        assertEquals(2, trends.size) // duplicate title deduped
        assertEquals("nepal cricket", trends[0].title)
        assertEquals("10,000+", trends[0].traffic)
        assertEquals("Nepal & India clash in final", trends[0].newsTitle)
        assertEquals("https://example.com/news/1", trends[0].newsUrl)
        assertEquals("Example News", trends[0].newsSource)
        assertEquals("winter fashion sale", trends[1].title)
        assertEquals("", trends[1].newsUrl)
    }

    @Test fun rssUrlUsesUppercaseGeo() {
        assertEquals("https://trends.google.com/trending/rss?geo=NP", googleTrendsRssUrl("np"))
        assertTrue(TREND_COUNTRIES.any { it.name == "Nepal" && it.geo == "NP" })
        assertTrue(TREND_COUNTRIES.any { it.name == "UAE" && it.geo == "AE" })
        assertEquals(TREND_COUNTRIES.size, TREND_COUNTRIES.distinctBy { it.geo }.size)
    }

    @Test fun nicheFilterMatchesTitleAndNews() {
        val trends = parseGoogleTrendsRss(rss)
        assertEquals(2, filterTrendsByNiche(trends, "").size)
        assertEquals(listOf("winter fashion sale"),
            filterTrendsByNiche(trends, "fashion").map { it.title })
        assertEquals(listOf("nepal cricket"),
            filterTrendsByNiche(trends, "cricket final").map { it.title })
        assertTrue(filterTrendsByNiche(trends, "crypto").isEmpty())
    }

    @Test fun savedDedupeIsCaseInsensitive() {
        val saved = listOf(TrendNote("1", "Nepal Cricket", "Google Trends", "", "", "b1", 0L))
        assertTrue(isTrendSaved(saved, "nepal cricket"))
        assertFalse(isTrendSaved(saved, "winter fashion sale"))
    }

    @Test fun aiPromptLabelsIdeasNotLiveData() {
        val p = nicheTrendIdeasPrompt("fashion", "Nepal", listOf("winter fashion sale"))
        assertTrue(p.contains("fashion")); assertTrue(p.contains("Nepal"))
        assertTrue(p.contains("winter fashion sale"))
        assertTrue(p.contains("not live trend data"))
    }
}
