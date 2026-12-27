package com.signalmonitor.app.data

import android.content.Context
import com.signalmonitor.app.model.AppLanguage
import com.signalmonitor.app.model.AppSettings
import com.signalmonitor.app.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists user theme (Follow System / Light / Dark, Monet Dynamic Color),
 * language, keep-screen-on, and refresh preferences.
 */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val initialThemeMode: ThemeMode = when {
        prefs.contains(KEY_THEME_MODE) -> ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, null))
        prefs.contains(KEY_DARK_MODE_LEGACY) -> {
            if (prefs.getBoolean(KEY_DARK_MODE_LEGACY, false)) ThemeMode.DARK else ThemeMode.LIGHT
        }
        else -> ThemeMode.SYSTEM
    }

    private val _settings = MutableStateFlow(
        AppSettings(
            themeMode = initialThemeMode,
            isMonetEnabled = prefs.getBoolean(KEY_MONET_ENABLED, true),
            language = AppLanguage.fromKey(prefs.getString(KEY_LANGUAGE, null)),
            refreshIntervalSeconds = prefs.getInt(KEY_REFRESH_INTERVAL, 2),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
            isDemoMode = prefs.getBoolean(KEY_DEMO_MODE, false)
        )
    )
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setFollowSystemTheme(followSystem: Boolean, currentSystemDark: Boolean) {
        val nextMode = if (followSystem) {
            ThemeMode.SYSTEM
        } else {
            if (currentSystemDark) ThemeMode.DARK else ThemeMode.LIGHT
        }
        setThemeMode(nextMode)
    }

    fun setDarkMode(enabled: Boolean) {
        setThemeMode(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    fun setMonetEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MONET_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(isMonetEnabled = enabled)
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.key).apply()
        _settings.value = _settings.value.copy(language = language)
    }

    fun setRefreshIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(1, 10)
        prefs.edit().putInt(KEY_REFRESH_INTERVAL, clamped).apply()
        _settings.value = _settings.value.copy(refreshIntervalSeconds = clamped)
    }

    fun setKeepScreenOn(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
        _settings.value = _settings.value.copy(keepScreenOn = enabled)
    }

    fun setDemoMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEMO_MODE, enabled).apply()
        _settings.value = _settings.value.copy(isDemoMode = enabled)
    }

    companion object {
        private const val PREFS_NAME = "signal_monitor_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DARK_MODE_LEGACY = "dark_mode"
        private const val KEY_MONET_ENABLED = "monet_enabled"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_REFRESH_INTERVAL = "refresh_interval_seconds"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_DEMO_MODE = "demo_mode"
    }
}
