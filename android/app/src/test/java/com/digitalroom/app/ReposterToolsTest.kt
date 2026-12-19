package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

class ReposterToolsTest {

    @Test fun instagramUrlParsing() {
        // Reel/post links without a username: id + kind only.
        assertEquals(RepostLink("Instagram", "", "Cabc123XYZ", "reel"),
            parseInstagramUrl("https://www.instagram.com/reel/Cabc123XYZ/?igsh=abc"))
        assertEquals(RepostLink("Instagram", "", "Cxyz_9-1", "post"),
            parseInstagramUrl("https://instagram.com/p/Cxyz_9-1/"))
        assertEquals(RepostLink("Instagram", "", "Ctv12345", "video"),
            parseInstagramUrl("instagram.com/tv/Ctv12345"))
        // Username-prefixed links carry the creator for credit.
        assertEquals(RepostLink("Instagram", "bishal.creates", "Cabc123XYZ", "reel"),
            parseInstagramUrl("https://www.instagram.com/bishal.creates/reel/Cabc123XYZ/"))
        assertEquals(RepostLink("Instagram", "shop.nepal", "Cpost123", "post"),
            parseInstagramUrl("Check this https://m.instagram.com/shop.nepal/p/Cpost123/?utm=1 wow"))
        // Profile + story links.
        assertEquals(RepostLink("Instagram", "bishal.creates", "", "profile"),
            parseInstagramUrl("https://www.instagram.com/bishal.creates/"))
        assertEquals(RepostLink("Instagram", "bishal.creates", "123456789", "story"),
            parseInstagramUrl("https://www.instagram.com/stories/bishal.creates/123456789/"))
        // Not Instagram / reserved paths / junk.
        assertNull(parseInstagramUrl("https://www.facebook.com/somepage/posts/123"))
        assertNull(parseInstagramUrl("https://www.instagram.com/explore/"))
        assertNull(parseInstagramUrl("not a link"))
        assertNull(parseInstagramUrl(""))
    }

    @Test fun facebookUrlParsing() {
        // Page post/video/reel links carry the page name for credit.
        assertEquals(RepostLink("Facebook", "BishalShop", "1234567890", "post"),
            parseFacebookUrl("https://www.facebook.com/BishalShop/posts/1234567890"))
        assertEquals(RepostLink("Facebook", "BishalShop", "987654321", "video"),
            parseFacebookUrl("https://www.facebook.com/BishalShop/videos/987654321/"))
        assertEquals(RepostLink("Facebook", "BishalShop", "555111222", "reel"),
            parseFacebookUrl("https://m.facebook.com/BishalShop/reel/555111222"))
        assertEquals(RepostLink("Facebook", "BishalShop", "pfbid02abcXYZ", "post"),
            parseFacebookUrl("https://www.facebook.com/BishalShop/posts/pfbid02abcXYZ"))
        // Creator-less share/watch/reel links: id + kind only.
        assertEquals(RepostLink("Facebook", "", "rAbC123", "reel"),
            parseFacebookUrl("https://www.facebook.com/share/r/rAbC123/"))
        assertEquals(RepostLink("Facebook", "", "pXyZ789", "post"),
            parseFacebookUrl("https://www.facebook.com/share/p/pXyZ789/?mibextid=ww"))
        assertEquals(RepostLink("Facebook", "", "1234567890", "video"),
            parseFacebookUrl("https://www.facebook.com/watch?v=1234567890"))
        assertEquals(RepostLink("Facebook", "", "aBcDeF1", "video"),
            parseFacebookUrl("https://fb.watch/aBcDeF1/"))
        assertEquals(RepostLink("Facebook", "", "777888999", "reel"),
            parseFacebookUrl("https://www.facebook.com/reel/777888999"))
        // Legacy query-param links.
        assertEquals(RepostLink("Facebook", "100012345678", "pfbid0story1", "post"),
            parseFacebookUrl("https://www.facebook.com/story.php?story_fbid=pfbid0story1&id=100012345678"))
        assertEquals(RepostLink("Facebook", "", "1234509876", "photo"),
            parseFacebookUrl("https://www.facebook.com/photo?fbid=1234509876&set=a.1"))
        assertEquals(RepostLink("Facebook", "100012345678", "", "profile"),
            parseFacebookUrl("https://www.facebook.com/profile.php?id=100012345678"))
        // Group post + page profile.
        assertEquals(RepostLink("Facebook", "nepal.sellers", "1122334455", "post"),
            parseFacebookUrl("https://www.facebook.com/groups/nepal.sellers/posts/1122334455/"))
        assertEquals(RepostLink("Facebook", "BishalShop", "", "profile"),
            parseFacebookUrl("https://www.facebook.com/BishalShop"))
        // Not Facebook / junk.
        assertNull(parseFacebookUrl("https://www.instagram.com/reel/Cabc123XYZ/"))
        assertNull(parseFacebookUrl("hello world"))
        assertNull(parseFacebookUrl(""))
    }

    @Test fun platformDispatchAndPackages() {
        assertEquals("Instagram",
            parseRepostUrl("Instagram", "https://instagram.com/reel/Cabc123")?.platform)
        assertEquals("Facebook",
            parseRepostUrl("Facebook", "https://facebook.com/reel/123456")?.platform)
        // A link for the other platform does not parse in the wrong tool.
        assertNull(parseRepostUrl("Instagram", "https://facebook.com/reel/123456"))
        assertNull(parseRepostUrl("Facebook", "https://instagram.com/reel/Cabc123"))
        assertEquals("Instagram", repostPlatformForTool("ig-reposter"))
        assertEquals("Facebook", repostPlatformForTool("fb-reposter"))
        assertEquals("com.instagram.android", repostPackage("Instagram"))
        assertEquals("com.facebook.katana", repostPackage("Facebook"))
    }

    @Test fun creditCaptionsAlwaysContainUsername() {
        for (platform in listOf("Instagram", "Facebook")) {
            val templates = creditCaptionTemplates(platform, "bishal.creates",
                "New kurti styling idea")
            assertTrue(templates.size >= 4)
            templates.forEach { caption ->
                assertTrue("$platform template must credit @username: $caption",
                    caption.contains("@bishal.creates"))
                assertTrue(caption.contains("New kurti styling idea"))
            }
            // @ prefix / spaces in the typed handle are normalised away.
            creditCaptionTemplates(platform, " @bishal.creates ").forEach {
                assertTrue(it.contains("@bishal.creates"))
                assertFalse(it.contains("@@"))
            }
        }
        assertEquals("bishal.creates", normalizeHandle(" @bishal.creates/ "))
    }

    @Test fun aiPromptAndEnsureCredit() {
        val prompt = repostCaptionPrompt("Instagram", "bishal.creates",
            "kurti styling", "https://instagram.com/reel/Cabc123")
        assertTrue(prompt.contains("@bishal.creates"))
        assertTrue(prompt.contains("Never claim"))
        // AI output that forgets the credit gets it appended; output that
        // already credits (any case) is left untouched.
        val fixed = ensureCredit("Great styling idea! 🔥", "bishal.creates")
        assertTrue(fixed.contains("@bishal.creates"))
        val already = "Loved this from @Bishal.Creates 🔥"
        assertEquals(already, ensureCredit(already, "bishal.creates"))
        assertEquals("No handle known", ensureCredit("No handle known", ""))
    }

    @Test fun queueOrderingAndStatus() {
        val items = listOf(
            RepostItem("1", "Instagram", username = "a", status = "shared",
                plannedDate = "2026-12-20", createdAt = 3),
            RepostItem("2", "Instagram", username = "b", status = "planned",
                plannedDate = "2026-12-26", plannedTime = "7:00 PM", createdAt = 2),
            RepostItem("3", "Instagram", username = "c", status = "planned",
                plannedDate = "2026-12-25", createdAt = 1),
            RepostItem("4", "Facebook", username = "d", status = "planned",
                createdAt = 4))
        // Planned first by date, shared last; other platform excluded.
        assertEquals(listOf("3", "2", "1"),
            repostQueueFor(items, "Instagram").map { it.id })
        assertEquals(listOf("4"), repostQueueFor(items, "Facebook").map { it.id })
        val shared = markRepostShared(items, "3", now = 99)
        assertEquals("shared", shared.first { it.id == "3" }.status)
        assertEquals(99L, shared.first { it.id == "3" }.sharedAt)
        assertEquals("planned", shared.first { it.id == "2" }.status)
    }

    @Test fun registryEntriesInPlatformCategories() {
        val ig = toolById("ig-reposter")
        val fb = toolById("fb-reposter")
        assertNotNull(ig); assertNotNull(fb)
        assertEquals("Instagram", ig!!.category)
        assertEquals("Facebook", fb!!.category)
        assertEquals(Sub.ReposterTool("ig-reposter"), ig.sub)
        assertEquals(Sub.ReposterTool("fb-reposter"), fb.sub)
        // Category order: Instagram/Facebook sections now have tools and
        // sit after Social Media / AI Tools, before WhatsApp.
        assertTrue(TOOL_CATEGORIES.indexOf("Instagram") <
            TOOL_CATEGORIES.indexOf("Facebook"))
        assertTrue(TOOL_CATEGORIES.indexOf("Facebook") <
            TOOL_CATEGORIES.indexOf("WhatsApp"))
        assertEquals("ig-reposter", favouriteToolIdFor(ig.sub, Tab.Create))
        assertEquals("fb-reposter", favouriteToolIdFor(fb.sub, Tab.Create))
    }

    @Test fun repostQueueStoreRoundTripAndOldBackup() {
        val item = RepostItem(
            id = "r1", platform = "Facebook",
            sourceUrl = "https://www.facebook.com/BishalShop/posts/123",
            username = "BishalShop", postId = "123", kind = "post",
            caption = "Credit: @BishalShop", mediaUri = "content://media/1",
            mediaType = "video", plannedDate = "2026-12-25",
            plannedTime = "7:00 PM", note = "evening slot",
            status = "planned", createdAt = 42)
        val decoded = Store.decode(Store.encode(AppData(repostQueue = listOf(item))))
        assertEquals(listOf(item), decoded.repostQueue)
        // Old backups without the field decode with an empty queue.
        val old = Store.backupDecode(
            """{"app":"DigitalRoom","type":"backup","data":{"brands":[]}}""")
        assertNotNull(old)
        assertEquals(emptyList<RepostItem>(), old!!.repostQueue)
    }
}
