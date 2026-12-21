package com.signalmonitor.app.data

import android.content.Context
import android.content.res.Configuration
import com.signalmonitor.app.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists user theme (Dark Mode, Monet Dynamic Color) and refresh preferences.
 */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val initialDarkMode: Boolean = if (prefs.contains(KEY_DARK_MODE)) {
        prefs.getBoolean(KEY_DARK_MODE, false)
    } else {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    private val _settings = MutableStateFlow(
        AppSettings(
            isDarkMode = initialDarkMode,
            isMonetEnabled = prefs.getBoolean(KEY_MONET_ENABLED, true),
            refreshIntervalSeconds = prefs.getInt(KEY_REFRESH_INTERVAL, 2),
            isDemoMode = prefs.getBoolean(KEY_DEMO_MODE, false)
        )
    )
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
        _settings.value = _settings.value.copy(isDarkMode = enabled)
    }

    fun setMonetEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MONET_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(isMonetEnabled = enabled)
    }

    fun setRefreshIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(1, 10)
        prefs.edit().putInt(KEY_REFRESH_INTERVAL, clamped).apply()
        _settings.value = _settings.value.copy(refreshIntervalSeconds = clamped)
    }

    fun setDemoMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEMO_MODE, enabled).apply()
        _settings.value = _settings.value.copy(isDemoMode = enabled)
    }

    companion object {
        private const val PREFS_NAME = "signal_monitor_prefs"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_MONET_ENABLED = "monet_enabled"
        private const val KEY_REFRESH_INTERVAL = "refresh_interval_seconds"
        private const val KEY_DEMO_MODE = "demo_mode"
    }
}
