package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LanguageTest {
    @Test fun twentyLanguagesInPickerOrderEnglishDefault() {
        assertEquals(20, APP_LANGUAGES.size)
        assertEquals(
            listOf("en", "ne", "hi", "bn", "ar", "es", "fr", "pt", "ru", "zh-CN",
                "ja", "ko", "de", "it", "tr", "ur", "id", "vi", "th", "fa"),
            APP_LANGUAGES.map { it.code })
        assertEquals(
            listOf("English", "Nepali", "Hindi", "Bengali", "Arabic", "Spanish",
                "French", "Portuguese", "Russian", "Chinese (Simplified)",
                "Japanese", "Korean", "German", "Italian", "Turkish", "Urdu",
                "Indonesian", "Vietnamese", "Thai", "Persian"),
            APP_LANGUAGES.map { it.englishName })
        assertEquals(20, APP_LANGUAGES.map { it.code }.distinct().size)
        assertTrue(APP_LANGUAGES.all {
            it.nativeName.isNotBlank() && it.englishName.isNotBlank() })
        assertEquals("en", DEFAULT_LANGUAGE_CODE)
        assertEquals("en", AppData().languageCode)
    }

    @Test fun rtlSetIsArabicUrduPersianOnly() {
        assertEquals(setOf("ar", "ur", "fa"),
            APP_LANGUAGES.filter { it.rtl }.map { it.code }.toSet())
        assertTrue(isRtlLanguage("ar"))
        assertTrue(isRtlLanguage("ur"))
        assertTrue(isRtlLanguage("fa"))
        assertFalse(isRtlLanguage("en"))
        assertFalse(isRtlLanguage("ne"))
        assertFalse(isRtlLanguage("bogus")) // falls back to English LTR
    }

    @Test fun normalizeHandlesCaseUnderscoreZhAndUnknown() {
        assertEquals("ne", normalizeLanguageCode("ne"))
        assertEquals("ne", normalizeLanguageCode("NE"))
        assertEquals("ne", normalizeLanguageCode(" ne-NP "))
        assertEquals("zh-CN", normalizeLanguageCode("zh"))
        assertEquals("zh-CN", normalizeLanguageCode("zh_CN"))
        assertEquals("zh-CN", normalizeLanguageCode("zh-TW"))
        assertEquals("en", normalizeLanguageCode(null))
        assertEquals("en", normalizeLanguageCode(""))
        assertEquals("en", normalizeLanguageCode("xx"))
    }

    @Test fun stringTableCompleteForEveryLanguageAndKey() {
        assertEquals(APP_LANGUAGES.map { it.code }.toSet(), STR_TABLE.keys)
        assertEquals(STR_KEYS.size, STR_KEYS.distinct().size)
        for (lang in APP_LANGUAGES) {
            val table = STR_TABLE.getValue(lang.code)
            assertEquals("keys for ${lang.code}", STR_KEYS.toSet(), table.keys)
            for (key in STR_KEYS) {
                assertTrue("${lang.code}/$key blank",
                    table.getValue(key).isNotBlank())
            }
        }
        // Main-UI coverage spot checks: nav, headings, common buttons.
        for (key in listOf("home", "create", "calendar", "assets", "workspace",
            "settings", "language", "appearance", "favourite_tools", "all_tools",
            "asset_library", "backup", "save", "cancel", "search", "favourite",
            "generate", "copy", "share", "download", "delete", "edit", "add",
            "back", "close", "language_note")) {
            assertTrue(key, key in STR_KEYS)
        }
        // Non-English actually translates (not an English copy).
        assertNotEquals(trFor("en", "home"), trFor("ne", "home"))
        assertNotEquals(trFor("en", "settings"), trFor("ar", "settings"))
        assertNotEquals(trFor("en", "save"), trFor("ja", "save"))
        // Unknown language/key never crashes or blanks.
        assertEquals(trFor("en", "home"), trFor("xx", "home"))
        assertEquals("no_such_key", trFor("ne", "no_such_key"))
    }

    @Test fun categoryDisplayNamesTranslatedKeysUnchanged() {
        // Every catalogue category key has a display-name entry.
        assertEquals(TOOL_CATEGORIES.toSet(), CATEGORY_STR_KEYS.keys)
        // Keys stay English (grouping/favourites/saved data unaffected).
        assertTrue("Social Media" in TOOL_CATEGORIES)
        assertTrue(ToolRegistry.all { it.category in TOOL_CATEGORIES })
        assertEquals("Social Media", categoryDisplayName("Social Media", "en"))
        assertNotEquals("Social Media", categoryDisplayName("Social Media", "ne"))
        assertNotEquals("Marketing", categoryDisplayName("Marketing", "ar"))
        // Brand/platform names stay as-is honestly.
        assertEquals("Instagram", categoryDisplayName("Instagram", "ne"))
        // Unknown category passes through.
        assertEquals("Whatever", categoryDisplayName("Whatever", "ne"))
    }

    @Test fun commonButtonLabelsTranslateExactAndPhrases() {
        assertEquals(trFor("ne", "save"), localizedCommonLabel("Save", "ne"))
        assertEquals(trFor("ar", "cancel"), localizedCommonLabel("Cancel", "ar"))
        assertEquals(trFor("fa", "favourite"),
            localizedCommonLabel("Favorite", "fa"))
        assertEquals("Save", localizedCommonLabel("Save", "en"))
        // Longer button labels translate too now (the reported bug was
        // that most of the app stayed English after switching).
        assertNotEquals("Save key", localizedCommonLabel("Save key", "ne"))
        assertTrue(localizedCommonLabel("Save key", "ne").contains("कुञ्जी"))
        val gen = localizedCommonLabel("Generate 6 captions", "ne")
        assertNotEquals("Generate 6 captions", gen)
        assertTrue(gen.contains("6")) // numbers preserved
        assertNotEquals("Use in Composer",
            localizedCommonLabel("Use in Composer", "ne"))
    }

    @Test fun nepaliSwitchChangesToolTitlesButtonsAndHeaders() {
        // The exact user report: switch to Nepali, app must visibly change.
        // Tool tiles (registry titles), screen headers, buttons, labels.
        for (title in listOf("Caption Gen", "Hooks", "Hashtags", "Social Post",
            "Blog Writer", "PDF Editor", "Merge PDF", "CV Maker",
            "Business Card Maker", "Video Script", "WhatsApp Broadcast",
            "Age Calculator", "Salary Slip Analyzer", "Prompt Writer",
            "Invoice", "BG Remover", "Repurpose", "Hook Generator")) {
            assertNotEquals(title, localizedToolTitle(title, "ne"))
            assertEquals(title, localizedToolTitle(title, "en"))
        }
        assertEquals("क्याप्सन जेनेरेटर", localizedToolTitle("Caption Gen", "ne"))
        assertEquals("PDF सम्पादक", localizedToolTitle("PDF Editor", "ne"))
        assertEquals("सामाजिक पोस्ट", localizedToolTitle("Social Post", "ne"))
        // Brand/acronym-only titles stay as-is honestly.
        assertEquals("SEO", localizedToolTitle("SEO", "ne"))
        assertEquals("WhatsApp QR", localizedToolTitle("WhatsApp QR", "ne"))
        // Descriptions, field labels, section labels, settings rows.
        assertNotEquals("Convert length units instantly.",
            localizedToolDescription("Convert length units instantly.", "ne"))
        assertNotEquals("Topic / product", localizedText("Topic / product", "ne"))
        assertNotEquals("Saved", localizedText("Saved", "ne"))
        assertNotEquals("WordPress sites for publishing",
            localizedText("WordPress sites for publishing", "ne"))
        assertTrue(localizedText("WordPress sites for publishing", "ne")
            .startsWith("WordPress")) // brand preserved
        // Curated phrases reuse STR_TABLE in every language.
        assertEquals(trFor("ne", "favourite_tools"),
            localizedText("Favourite tools", "ne"))
        assertEquals(trFor("ar", "asset_library"),
            localizedText("Asset Library", "ar"))
        // Already-translated text is never double-translated.
        assertEquals(trFor("ne", "export_backup"),
            localizedText(trFor("ne", "export_backup"), "ne"))
        assertEquals(trFor("es", "settings"),
            localizedText(trFor("es", "settings"), "es"))
        // Unknown language falls back to English text unchanged.
        assertEquals("Caption Gen", localizedToolTitle("Caption Gen", "xx"))
    }

    @Test fun everyLanguageTranslatesCoreUiAndMostToolTitles() {
        // Word table completeness: every non-English language, every word.
        assertEquals(APP_LANGUAGES.map { it.code }.toSet() - "en",
            WORD_ROWS.keys)
        assertEquals(WORD_ROWS.keys, EXTRA_WORD_ROWS.keys)
        for ((code, row) in WORD_ROWS) {
            assertEquals(code, WORD_KEYS.size, row.size)
            assertTrue(code, row.all { it.isNotBlank() })
        }
        for ((code, row) in EXTRA_WORD_ROWS) {
            assertEquals(code, EXTRA_WORD_KEYS.size, row.size)
            assertTrue(code, row.all { it.isNotBlank() })
        }
        assertEquals(WORD_KEYS.size, WORD_KEYS.distinct().size)
        // Core UI strings exist + differ from English where the language
        // does not legitimately share the word (checked on a sample that
        // differs in all 19: save/settings/search/generate).
        for (lang in APP_LANGUAGES) {
            if (lang.code == "en") continue
            for (key in listOf("home", "create", "workspace", "settings",
                "language", "save", "cancel", "search", "generate",
                "favourite_tools", "all_tools", "backup")) {
                assertTrue("${lang.code}/$key", trFor(lang.code, key).isNotBlank())
            }
            assertNotEquals(lang.code, trFor("en", "settings"),
                trFor(lang.code, "settings"))
            // Most registry tool titles visibly change in every language
            // (the rest are acronyms/brands like SEO, BMI, WhatsApp QR;
            // German shares many spellings with English, hence lower).
            val changed = ToolRegistry.count {
                localizedToolTitle(it.title, lang.code) != it.title }
            val pct = changed * 100 / ToolRegistry.size
            assertTrue("${lang.code}: only $pct% of ${ToolRegistry.size} " +
                "tool titles change", pct >= 65)
        }
        // Nepali specifically: the overwhelming majority change.
        val neChanged = ToolRegistry.count {
            localizedToolTitle(it.title, "ne") != it.title }
        assertTrue("ne $neChanged/${ToolRegistry.size}",
            neChanged * 100 / ToolRegistry.size >= 80)
        // Tool ids/categories are never localized (internal keys).
        assertTrue(ToolRegistry.all { it.category in TOOL_CATEGORIES })
    }

    @Test fun languagePersistsInStoreAndBackup() {
        val d = AppData(languageCode = "ne", onboardingDone = true)
        assertEquals("ne", Store.decode(Store.encode(d)).languageCode)
        val backup = Store.backupEncode(d, "0.9.2", 123L)
        assertEquals("ne", Store.backupDecode(backup)?.languageCode)
        // RTL choice round-trips too.
        val rtl = AppData(languageCode = "ur", onboardingDone = true)
        assertEquals("ur", Store.decode(Store.encode(rtl)).languageCode)
        assertTrue(isRtlLanguage(Store.decode(Store.encode(rtl)).languageCode))
        // Old JSON without the field defaults to English.
        val old = JSONObject("""{"onboardingDone":true}""")
        assertEquals("en", Store.decode(old).languageCode)
        // A bogus saved code is normalised, never crashes the UI.
        val bogus = JSONObject("""{"onboardingDone":true,"languageCode":"xx"}""")
        assertEquals("en", Store.decode(bogus).languageCode)
        val zh = JSONObject("""{"onboardingDone":true,"languageCode":"zh"}""")
        assertEquals("zh-CN", Store.decode(zh).languageCode)
    }
}
