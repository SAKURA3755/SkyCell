package com.signalmonitor.app.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.signalmonitor.app.data.CompassRepository
import com.signalmonitor.app.data.GnssRepository
import com.signalmonitor.app.data.SettingsRepository
import com.signalmonitor.app.data.TelephonySignalRepository
import com.signalmonitor.app.data.WifiScannerRepository
import com.signalmonitor.app.gnss.DemoSatelliteProvider
import com.signalmonitor.app.model.AppLanguage
import com.signalmonitor.app.model.AppSettings
import com.signalmonitor.app.model.CompassAccuracy
import com.signalmonitor.app.model.SatelliteSnapshot
import com.signalmonitor.app.model.SimSignalSnapshot
import com.signalmonitor.app.model.TrafficSpeed
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.telephony.DemoSignalProvider
import com.signalmonitor.app.wifi.DemoWifiProvider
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
 * Performance-isolated & battery-safe ViewModel across 4 tabs:
 *   0 = SIM 1, 1 = SIM 2, 2 = Wi-Fi Scanner, 3 = GNSS Satellites.
 * - Stops hardware sensors, Wi-Fi callbacks, and cellular polling immediately on backgrounding.
 * - Auto-triggers active Wi-Fi scans conservatively (every ~15s while on the Wi-Fi tab) to respect
 *   Android's scan throttling budget, plus immediate scan on manual refresh.
 */
class SignalViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val signalRepository = TelephonySignalRepository(application)
    private val wifiScannerRepository = WifiScannerRepository(application)
    private val gnssRepository = GnssRepository(application)
    private val compassRepository = CompassRepository(application)
    private val demoSignalProvider = DemoSignalProvider()
    private val demoWifiProvider = DemoWifiProvider()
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

    private val _wifiSnapshot = MutableStateFlow(
        WifiScanSnapshot(isWifiEnabled = wifiScannerRepository.isWifiEnabled())
    )
    val wifiFlow: StateFlow<WifiScanSnapshot> = _wifiSnapshot.asStateFlow()

    private val _satelliteSnapshot = MutableStateFlow(SatelliteSnapshot())
    val satelliteFlow: StateFlow<SatelliteSnapshot> = _satelliteSnapshot.asStateFlow()

    private var pollingJob: Job? = null
    private var isForegrounded = false
    private var lastWifiActiveScanElapsedMs = 0L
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

        // Real-time Wi-Fi scan & connection callbacks
        viewModelScope.launch {
            wifiScannerRepository.snapshot.collect { snap ->
                if (!settingsFlow.value.isDemoMode && !_isPaused.value) {
                    _wifiSnapshot.value = snap
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
        gnssRepository.stop()
        compassRepository.stop()
        wifiScannerRepository.release()
        signalRepository.release()
    }

    fun onForeground() {
        isForegrounded = true
        _hasPermissions.value = signalRepository.hasRequiredPermissions()
        syncHardwareSensors()
        restartPolling()
    }

    fun onBackground() {
        isForegrounded = false
        stopPolling()
        gnssRepository.stop()
        compassRepository.stop()
        wifiScannerRepository.stop()
    }

    fun selectTab(tabIndex: Int) {
        val clamped = tabIndex.coerceIn(0, 3)
        if (_selectedTab.value != clamped) {
            _selectedTab.value = clamped
            syncHardwareSensors()
            if (clamped == TAB_WIFI && !settingsFlow.value.isDemoMode && !_isPaused.value) {
                maybeTriggerAutoWifiScan(minGapMs = 15_000L)
            }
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

    fun hasPhoneNumbersPermission(): Boolean = signalRepository.hasPhoneNumbersPermission()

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
            if (_selectedTab.value == TAB_WIFI && !settingsFlow.value.isDemoMode) {
                triggerWifiScan()
            }
        }
    }

    fun triggerWifiScan() {
        viewModelScope.launch(Dispatchers.IO) {
            if (settingsFlow.value.isDemoMode) {
                _wifiSnapshot.value = demoWifiProvider.nextSnapshot()
            } else {
                lastWifiActiveScanElapsedMs = SystemClock.elapsedRealtime()
                wifiScannerRepository.triggerScan()
            }
        }
    }

    private fun maybeTriggerAutoWifiScan(minGapMs: Long) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastWifiActiveScanElapsedMs >= minGapMs) {
            lastWifiActiveScanElapsedMs = now
            viewModelScope.launch(Dispatchers.IO) {
                wifiScannerRepository.triggerScan()
            }
        }
    }

    private fun syncHardwareSensors() {
        if (!isForegrounded) {
            gnssRepository.stop()
            compassRepository.stop()
            wifiScannerRepository.stop()
            return
        }

        // Compass only runs on the GNSS Satellite Sky Plot tab (tab 3)
        if (_selectedTab.value == TAB_SATELLITE) {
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

        if (!demo && !_isPaused.value && wifiScannerRepository.hasScanPermission()) {
            wifiScannerRepository.start()
        } else {
            wifiScannerRepository.stop()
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
                val wifi = demoWifiProvider.nextSnapshot()
                val sat = demoSatelliteProvider.nextSnapshot()
                _sim1.value = s1
                _sim2.value = s2
                _trafficSpeed.value = speed
                _wifiSnapshot.value = wifi
                _satelliteSnapshot.value = sat
                sat.fixLocation?.let { compassRepository.updateLocation(it) }
            } else if (hasPerms) {
                val (s1, s2) = signalRepository.readDualSimSnapshots()
                val speed = signalRepository.readMobileTrafficSpeed()
                _sim1.value = s1
                _sim2.value = s2
                _trafficSpeed.value = speed

                // Refresh live connected Wi-Fi RSSI & cached scan results; actively scan every ~15s on Wi-Fi tab
                wifiScannerRepository.refreshCachedSnapshot()
                if (_selectedTab.value == TAB_WIFI) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastWifiActiveScanElapsedMs >= 15_000L) {
                        lastWifiActiveScanElapsedMs = now
                        wifiScannerRepository.triggerScan()
                    }
                }
            } else {
                _sim1.value = SimSignalSnapshot(slotIndex = 0)
                _sim2.value = SimSignalSnapshot(slotIndex = 1)
                _trafficSpeed.value = TrafficSpeed()
                _wifiSnapshot.value = WifiScanSnapshot(isWifiEnabled = wifiScannerRepository.isWifiEnabled())
                _satelliteSnapshot.value = SatelliteSnapshot(
                    isGnssEnabled = gnssRepository.isGpsProviderEnabled()
                )
            }
        }
    }

    companion object {
        const val TAB_SIM1 = 0
        const val TAB_SIM2 = 1
        const val TAB_WIFI = 2
        const val TAB_SATELLITE = 3
    }
}
