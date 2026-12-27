package com.signalmonitor.app.model

import androidx.compose.runtime.Immutable

/**
 * Supported dark/light appearance modes.
 */
enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/**
 * Supported in-app languages.
 */
enum class AppLanguage(val key: String, val nativeLabel: String) {
    SYSTEM("system", "System"),
    ZH_CN("zh-CN", "简体中文"),
    ZH_TW("zh-TW", "繁體中文"),
    EN("en", "English"),
    JA("ja", "日本語");

    companion object {
        fun fromKey(key: String?): AppLanguage =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/**
 * User-configurable appearance, language, and monitoring settings.
 */
@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isMonetEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val refreshIntervalSeconds: Int = 2,
    val keepScreenOn: Boolean = false,
    val isDemoMode: Boolean = false
) {
    val followSystemTheme: Boolean
        get() = themeMode == ThemeMode.SYSTEM
}
