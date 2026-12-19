package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderConfigTest {
    @Test fun newProvidersUseVerifiedOfficialEndpoints() {
        assertEquals("https://api.groq.com/openai/v1", Ai.OPENAI_COMPATIBLE["Groq"])
        assertEquals("https://openrouter.ai/api/v1", Ai.OPENAI_COMPATIBLE["OpenRouter"])
        assertEquals("https://opencode.ai/zen/v1", Ai.OPENAI_COMPATIBLE["OpenCode"])
        assertEquals("https://api.openai.com/v1", Ai.OPENAI_COMPATIBLE["OpenAI"])
        assertTrue(Ai.TEXT_PROVIDERS.containsAll(
            listOf("Google Gemini", "Groq", "OpenRouter", "OpenCode")))
    }

    @Test fun compatCurationLatestFifteenAndJunkFiltered() {
        val groq = Ai.curateCompatModels("Groq", listOf(
            "openai/gpt-oss-120b", "whisper-large-v3", "openai/gpt-oss-20b",
            "llama-3.3-70b-versatile", "meta-llama/llama-guard-4-12b"))
        assertEquals(listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b",
            "llama-3.3-70b-versatile"), groq)
        val ids = (1..20).map { "vendor/model-$it" }
        val created = ids.mapIndexed { i, id -> id to i.toLong() }.toMap()
        val or = Ai.curateCompatModels("OpenRouter", ids, created)
        assertEquals(15, or.size)
        assertEquals("vendor/model-20", or.first()) // newest first
    }
}

class SocialCredentialTest {
    private fun acc(platform: String, creds: Map<String, String> = emptyMap(),
                    testedAt: Long = 0) =
        SocialAccount("a1", platform, "@brand", "b1", 1L, creds, testedAt)

    @Test fun usernameOnlyIsSetupIncompleteNeverConnected() {
        for (p in SOCIAL_PLATFORMS) {
            val a = acc(p)
            assertFalse("$p complete", socialIsComplete(a))
            assertEquals("Setup incomplete", socialStatus(a))
            assertTrue(missingCredFields(a).isNotEmpty())
        }
    }

    @Test fun completeCredentialsConnectedThenTestedOk() {
        val fb = acc("Facebook", mapOf("pageId" to "123", "pageAccessToken" to "tok"))
        assertTrue(socialIsComplete(fb))
        assertEquals("Connected", socialStatus(fb))
        assertEquals("Tested OK", socialStatus(fb.copy(testedAt = 99L)))
        // Optional fields are not required
        val tt = acc("TikTok", mapOf("accessToken" to "tok"))
        assertTrue(socialIsComplete(tt))
        val yt = acc("YouTube", mapOf("clientId" to "c", "clientSecret" to "s"))
        assertFalse(socialIsComplete(yt)) // refresh token still missing
    }

    @Test fun everyPlatformHasSpecWithRequiredFields() {
        for (p in SOCIAL_PLATFORMS) {
            val spec = SOCIAL_SPECS[p]
            assertTrue("$p spec", spec != null && spec.fields.any { it.required })
        }
    }

    @Test fun legacyAccountMigratesAndCredentialsRoundTrip() {
        // Old JSON: account with no credentials field at all.
        val old = JSONObject("""{"brands":[],"socialAccounts":[
            {"id":"a1","platform":"Instagram","handle":"@old","brandId":"b1","createdAt":5}]}""")
        val migrated = Store.decode(old)
        assertEquals(1, migrated.socialAccounts.size)
        assertEquals("Setup incomplete", socialStatus(migrated.socialAccounts[0]))
        // New data round-trips through encode/decode + backup.
        val d = AppData(socialAccounts = listOf(
            acc("X", mapOf("apiKey" to "k", "apiSecret" to "s",
                "accessToken" to "t", "accessTokenSecret" to "ts"), testedAt = 42L)
                .copy(testedName = "@brand")),
            posts = listOf(Post("p1", "hi", listOf("Facebook"), "b1", 1L, "Scheduled",
                platformFields = mapOf("Facebook.link" to "https://example.com",
                    "Facebook.cta" to "Shop Now"))))
        val back = Store.decode(Store.encode(d))
        assertEquals("ts", back.socialAccounts[0].credentials["accessTokenSecret"])
        assertEquals(42L, back.socialAccounts[0].testedAt)
        assertEquals("Shop Now", back.posts[0].platformFields["Facebook.cta"])
        val restored = Store.backupDecode(Store.backupEncode(d, "0.7.0", 1L))
        assertEquals("k", restored!!.socialAccounts[0].credentials["apiKey"])
    }

    @Test fun oauth1HeaderIsDeterministicAndSigned() {
        val h = SocialApi.oauth1Header("GET", "https://api.twitter.com/2/users/me",
            "ck", "cs", "tk", "ts", "nonce123", "1700000000")
        assertTrue(h.startsWith("OAuth "))
        assertTrue(h.contains("oauth_signature="))
        assertTrue(h.contains("oauth_consumer_key=\"ck\""))
        val h2 = SocialApi.oauth1Header("GET", "https://api.twitter.com/2/users/me",
            "ck", "cs", "tk", "ts", "nonce123", "1700000000")
        assertEquals(h, h2)
    }
}

class BackStackLogicTest {
    @Test fun backPopsOneStepThenHomeThenExit() {
        assertEquals("pop", navBackAction(stackEmpty = false, isHomeTab = false))
        assertEquals("pop", navBackAction(stackEmpty = false, isHomeTab = true))
        assertEquals("home", navBackAction(stackEmpty = true, isHomeTab = false))
        assertEquals("exit", navBackAction(stackEmpty = true, isHomeTab = true))
    }
}

class BgCompositeMathTest {
    @Test fun blendOverMath() {
        val white = 0xFFFFFFFF.toInt(); val black = 0xFF000000.toInt()
        assertEquals(black, blendOver(black, white)) // opaque fg wins
        assertEquals(white, blendOver(0x00000000, white)) // transparent -> bg
        // 50% black over white = mid grey (127)
        val half = blendOver(0x7F000000, white)
        assertEquals(0xFF, (half ushr 24) and 0xFF)
        assertEquals(128, (half shr 16) and 0xFF)
    }
}
