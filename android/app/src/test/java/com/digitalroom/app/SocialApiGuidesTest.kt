package com.digitalroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialApiGuidesTest {

    @Test fun allEightPlatformsInSocialOrderWithSpecs() {
        assertEquals(8, SOCIAL_API_GUIDES.size)
        assertEquals(SOCIAL_PLATFORMS, SOCIAL_API_GUIDES.map { it.platform })
        assertEquals(8, SOCIAL_API_GUIDES.map { it.platform }.distinct().size)
        for (g in SOCIAL_API_GUIDES) {
            assertTrue("${g.platform} spec", SOCIAL_SPECS.containsKey(g.platform))
            assertEquals(g, socialApiGuide(g.platform))
        }
    }

    @Test fun everyGuideHasStepsPermissionsReviewLimits() {
        for (g in SOCIAL_API_GUIDES) {
            assertTrue("${g.platform} steps", g.steps.size >= 4)
            assertTrue("${g.platform} blank step", g.steps.all { it.isNotBlank() })
            assertTrue("${g.platform} permissions", g.permissions.isNotEmpty())
            assertTrue("${g.platform} blank permission",
                g.permissions.all { it.isNotBlank() })
            assertTrue("${g.platform} account", g.accountNeeded.isNotBlank())
            assertTrue("${g.platform} review", g.review.isNotBlank())
            assertTrue("${g.platform} limits", g.limits.isNotBlank())
        }
    }

    @Test fun everyGuideLinksOfficialHttpsOnly() {
        val officialHosts = setOf(
            "developers.facebook.com", "developers.tiktok.com",
            "console.cloud.google.com", "developers.google.com",
            "developer.linkedin.com", "learn.microsoft.com",
            "developers.pinterest.com", "console.x.com", "docs.x.com")
        for (g in SOCIAL_API_GUIDES) {
            assertTrue("${g.platform} links", g.links.isNotEmpty())
            for (link in g.links) {
                assertTrue("${g.platform} label", link.label.isNotBlank())
                assertTrue("${g.platform} https: ${link.url}",
                    link.url.startsWith("https://"))
                val host = link.url.removePrefix("https://")
                    .substringBefore('/').substringBefore('?')
                assertTrue("${g.platform} non-official host $host",
                    host in officialHosts)
            }
        }
    }

    @Test fun guidesNameTheRealScopesDigiRoomNeeds() {
        fun perms(platform: String) =
            socialApiGuide(platform)!!.permissions.joinToString(" ")
        assertTrue(perms("Instagram").contains("instagram_business_content_publish"))
        assertTrue(perms("Facebook").contains("pages_manage_posts"))
        assertTrue(perms("TikTok").contains("video.publish"))
        assertTrue(perms("YouTube").contains("youtube.upload"))
        assertTrue(perms("Threads").contains("threads_content_publish"))
        assertTrue(perms("LinkedIn").contains("w_member_social"))
        assertTrue(perms("Pinterest").contains("pins:write"))
        assertTrue(perms("X").contains("Read and write"))
    }

    @Test fun reviewGatesAndExpiryAreStatedHonestly() {
        // The gates users actually hit must not be hidden.
        assertTrue(socialApiGuide("TikTok")!!.review.contains("private"))
        assertTrue(socialApiGuide("Pinterest")!!.review.contains("Trial"))
        assertTrue(socialApiGuide("Pinterest")!!.review.contains("Standard"))
        assertTrue(socialApiGuide("X")!!.accountNeeded.contains("pay-per-use"))
        assertTrue(socialApiGuide("YouTube")!!.review.contains("7 days"))
        assertTrue(socialApiGuide("Instagram")!!.limits.contains("60 days"))
        assertTrue(socialApiGuide("TikTok")!!.limits.contains("24 hours"))
        assertTrue(socialApiGuide("LinkedIn")!!.limits.contains("60 days"))
    }
}
