package com.digitalroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator

/** v0.9.1 security audit fixes: encrypted store, log redaction, update URL. */
class SecurityAuditTest {

    private fun aesKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun appDataEncryptionRoundTrip() {
        val key = aesKey()
        val plain = """{"apiKeys":{"OpenAI":"sk-test123456789"}}"""
        val stored = Store.encryptWithKey(key, plain)
        assertTrue(stored.startsWith(Store.ENC_PREFIX))
        assertFalse(stored.contains("sk-test"))
        assertEquals(plain, Store.decryptWithKey(key, stored))
    }

    @Test fun tamperedCiphertextRejected() {
        val key = aesKey()
        val stored = Store.encryptWithKey(key, "secret data")
        val tampered = stored.dropLast(4) + "AAAA"
        assertThrows(Exception::class.java) { Store.decryptWithKey(key, tampered) }
        assertThrows(Exception::class.java) { Store.decryptWithKey(aesKey(), stored) }
        assertThrows(Exception::class.java) { Store.decryptWithKey(key, """{"plain":true}""") }
    }

    @Test fun logRedactionStripsSecrets() {
        val out = AppLog.redact(
            "failed Authorization: Bearer abcdef1234567890 key sk-1234567890abcdef " +
                "AIzaSyA1234567890abcdef access_token=tok123456 password=hunter2 ok")
        assertFalse(out.contains("abcdef1234567890"))
        assertFalse(out.contains("sk-1234567890abcdef"))
        assertFalse(out.contains("AIzaSyA"))
        assertFalse(out.contains("tok123456"))
        assertFalse(out.contains("hunter2"))
        assertTrue(out.contains("<redacted>"))
        assertTrue(out.endsWith("ok"))
        // Ordinary events pass through untouched.
        assertEquals("Provider key saved: OpenAI", AppLog.redact("Provider key saved: OpenAI"))
        assertEquals("Recipe ran: Morning post", AppLog.redact("Recipe ran: Morning post"))
    }

    @Test fun updateApkUrlMustBeHttpsGithub() {
        assertTrue(isTrustedApkUrl(
            "https://github.com/arybishal/DigiRoom/releases/download/v0.9.1/DigitalRoom.apk"))
        assertFalse(isTrustedApkUrl("http://github.com/arybishal/DigiRoom/releases/x.apk"))
        assertFalse(isTrustedApkUrl("https://evil.example.com/DigitalRoom.apk"))
        assertFalse(isTrustedApkUrl("https://github.com.evil.example.com/x.apk"))
        assertFalse(isTrustedApkUrl("not a url"))
        // A hostile release JSON with an off-GitHub APK is rejected entirely.
        assertEquals(null, parseGitHubRelease(
            """{"tag_name":"v9.9.9","assets":[{"name":"x.apk",""" +
                """"browser_download_url":"https://evil.example.com/x.apk"}]}"""))
    }

    @Test fun apkFileNameCannotEscapeFolder() {
        assertEquals("DigitalRoom-0.9.1.apk", safeApkFileName("0.9.1"))
        assertFalse(safeApkFileName("../../etc/passwd").contains("/"))
    }

    @Test fun providerBaseUrlUpgradedToHttps() {
        val old = Ai.baseUrlOverrides
        try {
            Ai.baseUrlOverrides = mapOf("TokenRouter" to "http://api.example.com/v1/")
            assertEquals("https://api.example.com/v1", Ai.baseUrl("TokenRouter"))
            Ai.baseUrlOverrides = mapOf("TokenRouter" to "api.example.com/v1")
            assertEquals("https://api.example.com/v1", Ai.baseUrl("TokenRouter"))
            Ai.baseUrlOverrides = emptyMap()
            assertEquals("https://api.tokenrouter.com/v1", Ai.baseUrl("TokenRouter"))
        } finally {
            Ai.baseUrlOverrides = old
        }
    }

    @Test fun backupFileDeclaresItContainsSecrets() {
        val text = Store.backupEncode(AppData(), "0.9.1", 1L)
        assertTrue(text.contains("\"containsSecrets\": true"))
        // And it still round-trips through the importer.
        assertEquals("b1", Store.backupDecode(text)?.activeBrandId)
    }
}
