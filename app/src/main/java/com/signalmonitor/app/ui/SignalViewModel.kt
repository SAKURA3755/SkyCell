package com.signalmonitor.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.signalmonitor.app.data.CompassRepository
import com.signalmonitor.app.data.GnssRepository
import com.signalmonitor.app.data.SettingsRepository
import com.signalmonitor.app.data.TelephonySignalRepository
import com.signalmonitor.app.gnss.DemoSatelliteProvider
import com.signalmonitor.app.model.AppLanguage
import com.signalmonitor.app.model.AppSettings
import com.signalmonitor.app.model.CompassAccuracy
import com.signalmonitor.app.model.SatelliteSnapshot
import com.signalmonitor.app.model.SimSignalSnapshot
import com.signalmonitor.app.model.TrafficSpeed
import com.signalmonitor.app.telephony.DemoSignalProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Performance-isolated & battery-safe ViewModel:
 * - Stops BOTH hardware sensors AND cellular polling immediately on backgrounding.
 * - Only restarts polling when refreshIntervalSeconds or isDemoMode actually changes
 *   (toggling theme/Monet/language never disturbs modem or GNSS streams).
 * - Feeds live GNSS fix location into CompassRepository for True North magnetic declination.
 */
class SignalViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val signalRepository = TelephonySignalRepository(application)
    private val gnssRepository = GnssRepository(application)
    private val compassRepository = CompassRepository(application)
    private val demoSignalProvider = DemoSignalProvider()
    private val demoSatelliteProvider = DemoSatelliteProvider()

    val settingsFlow: StateFlow<AppSettings> = settingsRepository.settings
    val azimuthFlow: StateFlow<Float> = compassRepository.azimuthDegrees
    val compassAccuracyFlow: StateFlow<CompassAccuracy> = compassRepository.accuracy
    val isTrueNorthFlow: StateFlow<Boolean> = compassRepository.isTrueNorth
    val hasCompassSensor: Boolean = compassRepository.hasCompassSensor

    private val _selectedTab = MutableStateFlow(0)
    val selectedTabFlow: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPausedFlow: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _hasPermissions = MutableStateFlow(signalRepository.hasRequiredPermissions())
    val hasPermissionsFlow: StateFlow<Boolean> = _hasPermissions.asStateFlow()

    private val _sim1 = MutableStateFlow(SimSignalSnapshot(slotIndex = 0))
    val sim1Flow: StateFlow<SimSignalSnapshot> = _sim1.asStateFlow()

    private val _sim2 = MutableStateFlow(SimSignalSnapshot(slotIndex = 1))
    val sim2Flow: StateFlow<SimSignalSnapshot> = _sim2.asStateFlow()

    private val _trafficSpeed = MutableStateFlow(TrafficSpeed())
    val trafficSpeedFlow: StateFlow<TrafficSpeed> = _trafficSpeed.asStateFlow()

    private val _satelliteSnapshot = MutableStateFlow(SatelliteSnapshot())
    val satelliteFlow: StateFlow<SatelliteSnapshot> = _satelliteSnapshot.asStateFlow()

    private var pollingJob: Job? = null
    private var isForegrounded = false
    private var lastAppliedInterval = settingsRepository.settings.value.refreshIntervalSeconds
    private var lastAppliedDemoMode = settingsRepository.settings.value.isDemoMode

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { newSettings ->
                val pollingConfigChanged =
                    newSettings.refreshIntervalSeconds != lastAppliedInterval ||
                        newSettings.isDemoMode != lastAppliedDemoMode
                if (pollingConfigChanged) {
                    lastAppliedInterval = newSettings.refreshIntervalSeconds
                    lastAppliedDemoMode = newSettings.isDemoMode
                    syncHardwareSensors()
                    if (isForegrounded) {
                        restartPolling()
                    }
                }
            }
        }

        // Real-time hardware GNSS stream -> also feeds True North declination to compass
        viewModelScope.launch {
            gnssRepository.snapshot.collect { snap ->
                if (!settingsFlow.value.isDemoMode && !_isPaused.value) {
                    _satelliteSnapshot.value = snap
                    snap.fixLocation?.let { compassRepository.updateLocation(it) }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
        gnssRepository.stop()
        compassRepository.stop()
        signalRepository.release()
    }

    fun onForeground() {
        isForegrounded = true
        // Re-check permissions & GPS state when returning from System Settings
        _hasPermissions.value = signalRepository.hasRequiredPermissions()
        syncHardwareSensors()
        restartPolling()
    }

    fun onBackground() {
        isForegrounded = false
        stopPolling()
        gnssRepository.stop()
        compassRepository.stop()
    }

    fun selectTab(tabIndex: Int) {
        val clamped = tabIndex.coerceIn(0, 2)
        if (_selectedTab.value != clamped) {
            _selectedTab.value = clamped
            syncHardwareSensors()
        }
    }

    fun togglePaused() {
        val nextPaused = !_isPaused.value
        _isPaused.value = nextPaused
        syncHardwareSensors()
        if (!nextPaused) {
            refreshNow()
        }
    }

    fun onPermissionsChanged() {
        _hasPermissions.value = signalRepository.hasRequiredPermissions()
        syncHardwareSensors()
        refreshNow()
    }

    fun setFollowSystemTheme(followSystem: Boolean, currentSystemDark: Boolean) =
        settingsRepository.setFollowSystemTheme(followSystem, currentSystemDark)

    fun setDarkMode(enabled: Boolean) = settingsRepository.setDarkMode(enabled)
    fun setMonetEnabled(enabled: Boolean) = settingsRepository.setMonetEnabled(enabled)
    fun setLanguage(language: AppLanguage) = settingsRepository.setLanguage(language)
    fun setRefreshIntervalSeconds(seconds: Int) = settingsRepository.setRefreshIntervalSeconds(seconds)
    fun setKeepScreenOn(enabled: Boolean) = settingsRepository.setKeepScreenOn(enabled)
    fun setDemoMode(enabled: Boolean) = settingsRepository.setDemoMode(enabled)

    fun refreshNow() {
        viewModelScope.launch {
            fetchOnce(force = true)
        }
    }

    private fun syncHardwareSensors() {
        if (!isForegrounded) {
            gnssRepository.stop()
            compassRepository.stop()
            return
        }

        if (_selectedTab.value == 2) {
            compassRepository.start()
        } else {
            compassRepository.stop()
        }

        val demo = settingsFlow.value.isDemoMode
        if (!demo && !_isPaused.value && gnssRepository.hasFineLocationPermission()) {
            gnssRepository.start()
        } else {
            gnssRepository.stop()
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun restartPolling() {
        stopPolling()
        if (!isForegrounded) return
        pollingJob = viewModelScope.launch {
            while (isActive && isForegrounded) {
                if (!_isPaused.value) {
                    fetchOnce(force = false)
                }
                val intervalMs = (settingsFlow.value.refreshIntervalSeconds.coerceIn(1, 10)) * 1000L
                delay(intervalMs)
            }
        }
    }

    private suspend fun fetchOnce(force: Boolean) {
        if (!force && _isPaused.value) return
        val currentSettings = settingsFlow.value
        val hasPerms = signalRepository.hasRequiredPermissions()
        if (_hasPermissions.value != hasPerms) {
            _hasPermissions.value = hasPerms
        }

        withContext(Dispatchers.IO) {
            if (currentSettings.isDemoMode) {
                val (s1, s2) = demoSignalProvider.nextSnapshots()
                val speed = TrafficSpeed(
                    downloadBytesPerSec = Random.nextLong(180_000L, 4_600_000L),
                    uploadBytesPerSec = Random.nextLong(24_000L, 420_000L)
                )
                val sat = demoSatelliteProvider.nextSnapshot()
                _sim1.value = s1
                _sim2.value = s2
                _trafficSpeed.value = speed
                _satelliteSnapshot.value = sat
                sat.fixLocation?.let { compassRepository.updateLocation(it) }
            } else if (hasPerms) {
                val (s1, s2) = signalRepository.readDualSimSnapshots()
                val speed = signalRepository.readMobileTrafficSpeed()
                _sim1.value = s1
                _sim2.value = s2
                _trafficSpeed.value = speed
            } else {
                _sim1.value = SimSignalSnapshot(slotIndex = 0)
                _sim2.value = SimSignalSnapshot(slotIndex = 1)
                _trafficSpeed.value = TrafficSpeed()
                _satelliteSnapshot.value = SatelliteSnapshot(
                    isGnssEnabled = gnssRepository.isGpsProviderEnabled()
                )
            }
        }
    }
}
