package com.digitalroom.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ThemeTest {
    @Test fun resolveModes() {
        assertFalse(resolveThemeDark("Light", systemDark = true))
        assertFalse(resolveThemeDark("Light", systemDark = false))
        assertTrue(resolveThemeDark("Dark", systemDark = false))
        assertTrue(resolveThemeDark("Dark", systemDark = true))
        assertTrue(resolveThemeDark("System", systemDark = true))
        assertFalse(resolveThemeDark("System", systemDark = false))
        assertTrue(resolveThemeDark("bogus", systemDark = true))
        assertEquals(listOf("Light", "Dark", "System"), THEME_MODES)
    }

    @Test fun migrationExistingKeepsLightNewGetsSystem() {
        // Existing user: onboarding done, stored mode ignored before v0.9.1.
        assertEquals("Light", migrateThemeMode("System", true, false))
        assertEquals("Light", migrateThemeMode("Dark", true, false))
        // New install: onboarding not done -> System default.
        assertEquals("System", migrateThemeMode("System", false, false))
        // After migration the user's choice is respected.
        assertEquals("Dark", migrateThemeMode("Dark", true, true))
        assertEquals("System", migrateThemeMode("System", true, true))
        assertEquals("System", AppData().themeMode)
        assertFalse(AppData().onboardingDone)
    }

    @Test fun themePersistsInStoreAndBackup() {
        val d = AppData(themeMode = "Dark", themeMigrated = true,
            onboardingDone = true)
        val back = Store.decode(Store.encode(d))
        assertEquals("Dark", back.themeMode)
        assertTrue(back.themeMigrated)
        // Old JSON (pre-v0.9.1, onboarding done, no migration flag) -> Light.
        val old = JSONObject("""{"onboardingDone":true,"themeMode":"System"}""")
        assertEquals("Light", Store.decode(old).themeMode)
        // Choosing System after migration survives a round-trip.
        val chosen = Store.decode(Store.encode(
            AppData(themeMode = "System", themeMigrated = true,
                onboardingDone = true)))
        assertEquals("System", chosen.themeMode)
    }

    @Test fun darkSchemeIsDarkLightSchemeIsLight() {
        val dark = appColorScheme(true)
        val light = appColorScheme(false)
        assertTrue(dark.background.red < 0.1f)
        assertTrue(dark.onBackground.red > 0.9f)
        assertTrue(light.background.red > 0.9f)
        assertTrue(light.onBackground.red < 0.1f)
    }
}
