package com.digitalroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    private val releaseJson = """
        {"tag_name":"v0.4.0","name":"DigitalRoom 0.4.0",
         "body":"## What's new\n- Hashtag generator\n- Dark mode\n1. WordPress publish\n* Faster home",
         "assets":[{"name":"notes.txt","browser_download_url":"https://github.com/arybishal/DigiRoom/releases/download/v0.4.0/notes.txt"},
                   {"name":"DigitalRoom.apk","browser_download_url":"https://github.com/arybishal/DigiRoom/releases/download/v0.4.0/DigitalRoom.apk"}]}
    """.trimIndent()

    @Test fun githubReleaseParsesWithApkAssetAndFeatures() {
        val info = parseGitHubRelease(releaseJson)
        assertEquals("v0.4.0", info?.tagName)
        assertEquals("0.4.0", info?.versionName)
        assertTrue(info!!.apkUrl.endsWith("DigitalRoom.apk"))
        assertEquals(
            listOf("Hashtag generator", "Dark mode", "WordPress publish", "Faster home"),
            info.features)
    }

    @Test fun releaseWithoutApkRejected() {
        assertNull(parseGitHubRelease("""{"tag_name":"v0.4.0","assets":[]}"""))
        assertNull(parseGitHubRelease("not json"))
    }

    @Test fun versionComparison() {
        assertTrue(isNewerVersion("v0.4.0", "0.3.0"))
        assertTrue(isNewerVersion("v1.0.0", "0.9.9"))
        assertFalse(isNewerVersion("v0.3.0", "0.3.0"))
        assertFalse(isNewerVersion("v0.2.0", "0.3.0"))
        assertFalse(isNewerVersion("v0.3", "0.3.0"))
    }
}
