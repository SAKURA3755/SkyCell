package com.signalmonitor.app.ui.i18n

import com.signalmonitor.app.model.AppLanguage
import com.signalmonitor.app.model.SatelliteConstellation
import com.signalmonitor.app.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppStringsTest {

    @Test
    fun resolveSystemLocaleMapping() {
        assertEquals(StringsZhCn, resolveAppStrings(AppLanguage.SYSTEM, Locale.SIMPLIFIED_CHINESE))
        assertEquals(StringsZhTw, resolveAppStrings(AppLanguage.SYSTEM, Locale.TRADITIONAL_CHINESE))
        assertEquals(StringsJa, resolveAppStrings(AppLanguage.SYSTEM, Locale.JAPANESE))
        assertEquals(StringsEn, resolveAppStrings(AppLanguage.SYSTEM, Locale.US))
        assertEquals(StringsEn, resolveAppStrings(AppLanguage.SYSTEM, Locale.GERMAN))
    }

    @Test
    fun explicitLanguageSelectionOverridesSystemLocale() {
        assertEquals("Settings", resolveAppStrings(AppLanguage.EN, Locale.CHINA).settingsTitle)
        assertEquals("設定", resolveAppStrings(AppLanguage.JA, Locale.US).settingsTitle)
        assertEquals("设置", resolveAppStrings(AppLanguage.ZH_CN, Locale.JAPAN).settingsTitle)
        assertEquals("設定", resolveAppStrings(AppLanguage.ZH_TW, Locale.US).settingsTitle)
    }

    @Test
    fun localizedCompassDirectionsAndConstellations() {
        assertEquals("N", StringsEn.azimuthToCardinal(0f))
        assertEquals("NE", StringsEn.azimuthToCardinal(45f))
        assertEquals("北東", StringsJa.azimuthToCardinal(45f))
        assertEquals("东北", StringsZhCn.azimuthToCardinal(45f))
        assertTrue(StringsJa.constellationTitle(SatelliteConstellation.QZSS).contains("みちびき"))
        assertTrue(StringsEn.constellationTitle(SatelliteConstellation.BEIDOU).contains("China"))
    }

    @Test
    fun themeModeAndLanguageKeysRoundTrip() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(mode, ThemeMode.fromKey(mode.key))
        }
        AppLanguage.entries.forEach { lang ->
            assertEquals(lang, AppLanguage.fromKey(lang.key))
        }
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromKey(null))
    }
}
