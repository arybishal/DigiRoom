package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class OriginalityToolsTest {

    private val sourceText =
        "Our shop sells handmade shoes in Kathmandu for daily walking comfort. " +
        "Every pair is stitched by local makers using soft leather and strong thread. " +
        "Customers can visit the store any day to try different sizes and colours."

    // ---------- n-gram similarity ----------

    @Test fun identicalTextIs100PercentAndFlagged() {
        val report = analyzePlagiarism(sourceText,
            listOf(PlagiarismSource("d1", "Old article", "Draft", sourceText)))
        assertEquals(100, report.similarityPercent)
        assertTrue(report.needsWarning)
        assertEquals(3, report.flagged.size)
        assertEquals("Old article", report.flagged[0].sourceTitle)
        assertEquals(100, report.matchedSources[0].similarityPercent)
        assertEquals(1, report.sourcesCompared)
    }

    @Test fun unrelatedTextScoresLow() {
        val other = "Cooking rice at home needs clean water and a heavy pot with a tight lid. " +
            "Steam the vegetables separately so they stay bright green and crisp."
        val report = analyzePlagiarism(other,
            listOf(PlagiarismSource("d1", "Old article", "Draft", sourceText)))
        assertTrue("expected low score, got ${report.similarityPercent}",
            report.similarityPercent <= 10)
        assertFalse(report.needsWarning)
        assertTrue(report.flagged.isEmpty())
    }

    @Test fun halfCopiedTextWarnsAndFlagsOnlyCopiedSentences() {
        val mixed = "Our shop sells handmade shoes in Kathmandu for daily walking comfort. " +
            "Every pair is stitched by local makers using soft leather and strong thread. " +
            "Monsoon rain makes the roads slippery for motorbikes in the valley. " +
            "Farmers plant rice seedlings when the first heavy clouds arrive."
        val report = analyzePlagiarism(mixed,
            listOf(PlagiarismSource("d1", "Old article", "Draft", sourceText)))
        assertTrue("expected >30, got ${report.similarityPercent}", report.needsWarning)
        assertEquals(2, report.flagged.size)
        assertTrue(report.flagged.all { it.sentence.contains("shoes") || it.sentence.contains("stitched") })
    }

    @Test fun noSourcesMeansZeroNotFakeScore() {
        val report = analyzePlagiarism(sourceText, emptyList())
        assertEquals(0, report.similarityPercent)
        assertEquals(0, report.sourcesCompared)
        assertTrue(report.flagged.isEmpty())
    }

    @Test fun markdownAndUrlsDoNotInflateSimilarity() {
        val md = "## Heading\n\n![photo](/data/img.png)\n\n" +
            "[Read more](https://example.com/page) about **gardening** tools for spring planting season."
        val words = plagiarismWords(md)
        assertFalse(words.contains("https"))
        assertFalse(words.contains("photo"))
        assertTrue(words.contains("gardening"))
        val report = analyzePlagiarism(md,
            listOf(PlagiarismSource("d1", "Old", "Draft", sourceText)))
        assertEquals(0, report.similarityPercent)
    }

    @Test fun sourcesExcludeTheDraftBeingChecked() {
        val d = AppData(
            drafts = listOf(
                Draft("a", "Mine", sourceText, "b1", 1),
                Draft("b", "Other", "Completely different words about cooking rice at home today.", "b1", 2)),
            posts = listOf(Post("p1", "A caption about shoes", listOf("Instagram"), "b1", 3, "Scheduled"))
        )
        val sources = plagiarismSources(d, excludeDraftId = "a")
        assertEquals(listOf("b", "p1"), sources.map { it.id })
        // Checking draft "a" against the rest must not match itself.
        val report = analyzePlagiarism(sourceText, sources)
        assertTrue(report.similarityPercent < 100)
    }

    @Test fun sentenceSplittingKeepsSentences() {
        val sentences = splitSentences("First sentence here now. Second one follows!\n\n## Title line\nThird line without end")
        assertEquals(4, sentences.size)
        assertEquals("First sentence here now.", sentences[0])
    }

    @Test fun applyRewritesReplacesFlaggedSentences() {
        val report = analyzePlagiarism(sourceText,
            listOf(PlagiarismSource("d1", "Old", "Draft", sourceText)))
        val rewrites = listOf("Rewritten one.", "Rewritten two.", "Rewritten three.")
        val (out, applied) = applySentenceRewrites(sourceText, report.flagged, rewrites)
        assertEquals(3, applied)
        assertEquals("Rewritten one. Rewritten two. Rewritten three.", out)
        // Count mismatch never applies partially.
        val (out2, applied2) = applySentenceRewrites(sourceText, report.flagged, listOf("Only one."))
        assertEquals(0, applied2)
        assertEquals(sourceText, out2)
    }

    // ---------- AI originality parsing ----------

    @Test fun parseAiOriginalitySections() {
        val ai = parseAiOriginality("""
            RISK: Medium
            FLAGGED:
            - Our shop sells handmade shoes in Kathmandu for daily walking comfort.
            NOTES:
            Some lines sound like generic marketing copy. This is an opinion, not a web check.
            SUGGESTIONS:
            - Add a personal story.
            - Use local details.
        """.trimIndent())
        assertEquals("Medium", ai.risk)
        assertTrue(ai.needsWarning)
        assertEquals(1, ai.flagged.size)
        assertTrue(ai.notes.contains("opinion"))
        assertEquals(2, ai.suggestions.size)
    }

    @Test fun parseAiOriginalityLowRiskNone() {
        val ai = parseAiOriginality("RISK: Low\nFLAGGED:\n- none\nNOTES:\nSounds personal.\nSUGGESTIONS:\n- none")
        assertEquals("Low", ai.risk)
        assertFalse(ai.needsWarning)
        assertTrue(ai.flagged.isEmpty())
    }

    @Test fun aiPromptNeverClaimsWebCheck() {
        val prompt = aiOriginalityPrompt("Some draft text here.")
        assertTrue(prompt.contains("no plagiarism database"))
        assertTrue(prompt.contains("must NOT claim"))
    }

    // ---------- URL shortener ----------

    @Test fun buildIsGdAndVGdUrls() {
        val long = "https://example.com/a page?x=1&y=2"
        // Space makes it invalid input for normalize; use encoded form instead.
        assertNull(buildShortenerUrl(ShortenerProvider.IsGd, long, ""))
        val ok = "https://example.com/page?x=1&y=2"
        assertEquals(
            "https://is.gd/create.php?format=simple&url=https%3A%2F%2Fexample.com%2Fpage%3Fx%3D1%26y%3D2",
            buildShortenerUrl(ShortenerProvider.IsGd, ok, ""))
        assertEquals(
            "https://v.gd/create.php?format=simple&url=https%3A%2F%2Fexample.com%2Fpage%3Fx%3D1%26y%3D2&shorturl=my-alias",
            buildShortenerUrl(ShortenerProvider.VGd, ok, "my-alias"))
    }

    @Test fun buildTinyUrlWithAlias() {
        assertEquals(
            "https://tinyurl.com/api-create.php?url=https%3A%2F%2Fexample.com%2Foffer&alias=dashain-offer",
            buildShortenerUrl(ShortenerProvider.TinyUrl, "example.com/offer", "dashain-offer"))
        // Missing scheme is normalised to https.
        assertEquals("https://example.com/offer", normalizeLongUrl("example.com/offer"))
    }

    @Test fun invalidUrlsAndAliasesRejected() {
        assertNull(normalizeLongUrl(""))
        assertNull(normalizeLongUrl("not a url"))
        assertNull(normalizeLongUrl("ftp://example.com/file"))
        assertNull(normalizeLongUrl("https://nodot/page"))
        assertFalse(validShortAlias("ab"))
        assertFalse(validShortAlias("has space"))
        assertFalse(validShortAlias("bad/slash"))
        assertTrue(validShortAlias(""))
        assertTrue(validShortAlias("good-alias_1"))
        assertNull(buildShortenerUrl(ShortenerProvider.IsGd, "https://example.com", "x"))
    }

    @Test fun parseShortenerSuccessAndErrors() {
        val ok = parseShortenerResponse(ShortenerProvider.IsGd, 200, "https://is.gd/abc123\n")
        assertTrue(ok is Ai.Result.Ok && ok.value == "https://is.gd/abc123")

        val taken = parseShortenerResponse(ShortenerProvider.IsGd, 200,
            "Error: The shortened URL you picked already exists, please choose another.")
        assertTrue(taken is Ai.Result.Err && taken.message.contains("already exists"))

        val httpErr = parseShortenerResponse(ShortenerProvider.TinyUrl, 400, "Error")
        assertTrue(httpErr is Ai.Result.Err && httpErr.message.contains("HTTP 400"))

        val empty = parseShortenerResponse(ShortenerProvider.VGd, 200, "")
        assertTrue(empty is Ai.Result.Err)
    }

    // ---------- Store: draft metadata + short link history ----------

    @Test fun draftPlagiarismMetadataAndShortLinksRoundTrip() {
        val d = AppData(
            drafts = listOf(Draft("d1", "Title", "Body text", "b1", 5,
                plagiarismSimilarity = 42, plagiarismCheckedAt = 99,
                plagiarismAiRisk = "Medium", plagiarismFlaggedCount = 3)),
            shortLinks = listOf(ShortLink("s1", "https://example.com/long",
                "https://is.gd/abc", "is.gd", "abc", 7))
        )
        val back = Store.decode(Store.encode(d))
        assertEquals(d.drafts, back.drafts)
        assertEquals(d.shortLinks, back.shortLinks)
        // Backup wrapper carries them too.
        val restored = Store.backupDecode(Store.backupEncode(d, "0.0.0", 1))
        assertEquals(d.drafts, restored!!.drafts)
        assertEquals(d.shortLinks, restored.shortLinks)
    }

    @Test fun oldJsonDecodesWithPlagiarismDefaults() {
        val old = JSONObject("""{"drafts":[{"id":"d1","title":"Old","body":"Text",
            "brandId":"b1","updated":5}]}""")
        val d = Store.decode(old)
        assertEquals(-1, d.drafts[0].plagiarismSimilarity)
        assertEquals(0L, d.drafts[0].plagiarismCheckedAt)
        assertEquals("", d.drafts[0].plagiarismAiRisk)
        assertEquals(0, d.drafts[0].plagiarismFlaggedCount)
        assertTrue(d.shortLinks.isEmpty())
    }

    @Test fun registryHasBothToolsSearchableAndPinnable() {
        val plag = toolById("plagiarism")
        assertNotNull(plag)
        assertEquals("Content", plag!!.category)
        assertEquals(Sub.PlagiarismChecker, plag.sub)
        assertTrue(plag.keywords.contains("plagiarism"))
        val short = toolById("shortener")
        assertNotNull(short)
        assertEquals(Sub.UrlShortener, short!!.sub)
        assertTrue(short.keywords.contains("tinyurl"))
        assertEquals("plagiarism", favouriteToolIdFor(Sub.PlagiarismChecker, Tab.Create))
        assertEquals("shortener", favouriteToolIdFor(Sub.UrlShortener, Tab.Create))
    }
}
