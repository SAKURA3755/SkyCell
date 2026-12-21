package com.signalmonitor.app.model

import androidx.compose.runtime.Immutable

/**
 * User-configurable appearance and monitoring settings.
 */
@Immutable
data class AppSettings(
    val isDarkMode: Boolean = false,
    val isMonetEnabled: Boolean = true,
    val refreshIntervalSeconds: Int = 2,
    val isDemoMode: Boolean = false
)
