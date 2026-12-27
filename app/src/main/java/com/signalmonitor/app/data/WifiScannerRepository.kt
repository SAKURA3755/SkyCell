package com.signalmonitor.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.signalmonitor.app.model.ConnectedWifiInfo
import com.signalmonitor.app.model.WifiBand
import com.signalmonitor.app.model.WifiNetworkInfo
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.wifi.WifiDecoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.util.concurrent.Executors

/**
 * Hardware Wi-Fi scanner repository modeled after Cellular-Z:
 * - Listens to SCAN_RESULTS_AVAILABLE_ACTION + Android 11+ ScanResultsCallback
 * - Captures connected WifiInfo & IPv4 via ConnectivityManager (FLAG_INCLUDE_LOCATION_INFO on API 31+)
 *   with clean fallback to WifiManager.connectionInfo on API 29-30
 * - Gracefully handles Android's 4-scans-per-2-min scan throttling and reports throttled state
 */
class WifiScannerRepository(private val context: Context) {

    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager: ConnectivityManager? =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _snapshot = MutableStateFlow(
        WifiScanSnapshot(isWifiEnabled = wifiManager?.isWifiEnabled == true)
    )
    val snapshot: StateFlow<WifiScanSnapshot> = _snapshot.asStateFlow()

    private val callbackExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var isStarted = false

    @Volatile
    private var latestCallbackWifiInfo: WifiInfo? = null

    @Volatile
    private var latestIpv4Address: String? = null

    @Volatile
    private var lastScanThrottled = false

    @Volatile
    private var currentlyScanning = false

    private var scanReceiver: BroadcastReceiver? = null
    private var scanResultsCallback: WifiManager.ScanResultsCallback? = null
    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null

    fun hasScanPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun isWifiEnabled(): Boolean = wifiManager?.isWifiEnabled == true

    fun start() {
        if (isStarted) return
        val wm = wifiManager ?: return
        isStarted = true

        // 1. Register BroadcastReceiver for scan completions & Wi-Fi state toggles
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    WifiManager.SCAN_RESULTS_AVAILABLE_ACTION -> {
                        val updated = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
                        currentlyScanning = false
                        lastScanThrottled = !updated
                        refreshCachedSnapshot()
                    }
                    WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                        refreshCachedSnapshot()
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
        }
        try {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            scanReceiver = receiver
        } catch (_: SecurityException) {
            // Ignored
        }

        // 2. Register API 30+ ScanResultsCallback for low-latency system scan notifications
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cb = object : WifiManager.ScanResultsCallback() {
                override fun onScanResultsAvailable() {
                    currentlyScanning = false
                    lastScanThrottled = false
                    refreshCachedSnapshot()
                }
            }
            try {
                wm.registerScanResultsCallback(callbackExecutor, cb)
                scanResultsCallback = cb
            } catch (_: SecurityException) {
                // Ignored
            }
        }

        // 3. Observe active Wi-Fi network capabilities & IPv4 address
        registerWifiNetworkCallback()

        // Immediately publish cached scan results & connected AP info
        refreshCachedSnapshot()
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        currentlyScanning = false

        scanReceiver?.let {
            runCatching { context.unregisterReceiver(it) }
            scanReceiver = null
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            scanResultsCallback?.let { cb ->
                runCatching { wifiManager?.unregisterScanResultsCallback(cb) }
                scanResultsCallback = null
            }
        }

        wifiNetworkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
            wifiNetworkCallback = null
        }
    }

    fun release() {
        stop()
        callbackExecutor.shutdownNow()
    }

    /**
     * Triggers an active Wi-Fi scan. Returns true if Android accepted the scan request,
     * or false if throttled / Wi-Fi disabled / permission missing (still refreshes cached results).
     */
    @Suppress("DEPRECATION")
    fun triggerScan(): Boolean {
        val wm = wifiManager ?: return false
        if (!wm.isWifiEnabled || !hasScanPermission()) {
            currentlyScanning = false
            lastScanThrottled = false
            refreshCachedSnapshot()
            return false
        }
        currentlyScanning = true
        _snapshot.value = _snapshot.value.copy(isScanning = true, isWifiEnabled = true)
        val accepted = try {
            wm.startScan()
        } catch (_: SecurityException) {
            false
        }
        if (!accepted) {
            currentlyScanning = false
            lastScanThrottled = true
            refreshCachedSnapshot()
        }
        return accepted
    }

    @SuppressLint("MissingPermission")
    fun refreshCachedSnapshot() {
        val wm = wifiManager
        val enabled = wm?.isWifiEnabled == true
        if (wm == null || !enabled || !hasScanPermission()) {
            _snapshot.value = WifiScanSnapshot(
                isWifiEnabled = enabled,
                isScanning = false,
                isThrottled = false,
                lastUpdatedMillis = System.currentTimeMillis()
            )
            return
        }

        val activeWifiInfo = resolveCurrentWifiInfo(wm)
        val connectedBssid = activeWifiInfo?.bssid
            ?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" }
            ?.lowercase()

        val rawResults = try {
            wm.scanResults.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }

        val now = System.currentTimeMillis()
        // Deduplicate by BSSID + frequency keeping strongest RSSI
        val deduped = LinkedHashMap<String, WifiNetworkInfo>()
        for (sr in rawResults) {
            val info = mapScanResult(sr, connectedBssid, now) ?: continue
            val existing = deduped[info.uniqueKey]
            if (existing == null || info.rssiDbm > existing.rssiDbm) {
                deduped[info.uniqueKey] = info
            }
        }

        val sortedNetworks = deduped.values.sortedWith(
            compareByDescending<WifiNetworkInfo> { it.isConnected }
                .thenByDescending { it.rssiDbm }
        )

        val matchedConnectedAp = sortedNetworks.firstOrNull { it.isConnected }
        val connectedWifi = buildConnectedInfo(activeWifiInfo, matchedConnectedAp)

        _snapshot.value = WifiScanSnapshot(
            networks = sortedNetworks,
            connectedWifi = connectedWifi,
            isWifiEnabled = true,
            isScanning = currentlyScanning,
            isThrottled = lastScanThrottled,
            recommendations24G = WifiDecoder.computeChannelRecommendations(sortedNetworks, WifiBand.BAND_2_4_GHZ),
            recommendations5G = WifiDecoder.computeChannelRecommendations(sortedNetworks, WifiBand.BAND_5_GHZ),
            lastUpdatedMillis = now
        )
    }

    private fun registerWifiNetworkCallback() {
        val cm = connectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    latestCallbackWifiInfo = caps.transportInfo as? WifiInfo
                    refreshCachedSnapshot()
                }

                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    latestIpv4Address = extractIpv4(linkProperties)
                    refreshCachedSnapshot()
                }

                override fun onLost(network: Network) {
                    latestCallbackWifiInfo = null
                    latestIpv4Address = null
                    refreshCachedSnapshot()
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    latestIpv4Address = extractIpv4(linkProperties)
                    refreshCachedSnapshot()
                }

                override fun onLost(network: Network) {
                    latestIpv4Address = null
                    refreshCachedSnapshot()
                }
            }
        }

        try {
            cm.registerNetworkCallback(request, callback)
            wifiNetworkCallback = callback
            // Also seed IPv4 from currently active Wi-Fi network if already connected
            val activeNet = cm.activeNetwork
            if (activeNet != null) {
                val caps = cm.getNetworkCapabilities(activeNet)
                if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                    latestIpv4Address = extractIpv4(cm.getLinkProperties(activeNet))
                }
            }
        } catch (_: SecurityException) {
            // Ignored
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun resolveCurrentWifiInfo(wm: WifiManager): WifiInfo? {
        val fromCallback = latestCallbackWifiInfo
        if (fromCallback != null && fromCallback.networkId != -1) {
            return fromCallback
        }
        return try {
            wm.connectionInfo?.takeIf { it.frequency > 0 && it.rssi > -120 }
        } catch (_: SecurityException) {
            null
        }
    }

    private fun buildConnectedInfo(
        wifiInfo: WifiInfo?,
        matchedScanAp: WifiNetworkInfo?
    ): ConnectedWifiInfo? {
        if (wifiInfo == null) return null
        val freq = wifiInfo.frequency
        if (freq <= 0 || wifiInfo.rssi <= -120) return null

        val rawSsid = wifiInfo.ssid?.removeSurrounding("\"").orEmpty()
        val cleanSsid = when {
            rawSsid.isBlank() || rawSsid == "<unknown ssid>" -> matchedScanAp?.ssid.orEmpty()
            else -> rawSsid
        }
        val bssid = wifiInfo.bssid
            ?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" }
            ?.uppercase()
            ?: matchedScanAp?.bssid
            ?: "--"

        val band = WifiDecoder.frequencyToBand(freq)
        val channel = WifiDecoder.frequencyToChannel(freq)
        val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WifiDecoder.decodeWifiStandard(wifiInfo.wifiStandard, band)
        } else {
            matchedScanAp?.standard ?: com.signalmonitor.app.model.WifiStandard.UNKNOWN
        }
        val txSpeed = wifiInfo.txLinkSpeedMbps.takeIf { it > 0 }
        val rxSpeed = wifiInfo.rxLinkSpeedMbps.takeIf { it > 0 }
        val linkSpeed = wifiInfo.linkSpeed.takeIf { it > 0 } ?: txSpeed ?: rxSpeed

        return ConnectedWifiInfo(
            ssid = cleanSsid,
            bssid = bssid,
            rssiDbm = wifiInfo.rssi,
            frequencyMHz = freq,
            channel = channel,
            band = band,
            standard = standard,
            linkSpeedMbps = linkSpeed,
            txLinkSpeedMbps = txSpeed,
            rxLinkSpeedMbps = rxSpeed,
            ipAddress = latestIpv4Address,
            vendorName = WifiDecoder.lookupVendor(bssid),
            bandwidthMHz = matchedScanAp?.bandwidthMHz,
            security = matchedScanAp?.security
        )
    }

    private fun mapScanResult(
        sr: ScanResult,
        connectedBssidLower: String?,
        nowMillis: Long
    ): WifiNetworkInfo? {
        val bssid = sr.BSSID?.uppercase() ?: return null
        val freq = sr.frequency
        if (freq <= 0) return null

        val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            sr.wifiSsid?.bytes
                ?.takeIf { it.isNotEmpty() }
                ?.let { String(it, Charsets.UTF_8) }
                ?: sr.wifiSsid?.toString()?.removeSurrounding("\"").orEmpty()
        } else {
            @Suppress("DEPRECATION")
            sr.SSID.orEmpty()
        }

        val band = WifiDecoder.frequencyToBand(freq)
        val bandwidthMHz = WifiDecoder.decodeBandwidthMHz(sr.channelWidth)
        val centerFreq = if (sr.centerFreq0 > 0 && bandwidthMHz > 20) sr.centerFreq0 else freq
        val channel = WifiDecoder.frequencyToChannel(freq)
        val centerChannel = WifiDecoder.frequencyToChannel(centerFreq)
        val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WifiDecoder.decodeWifiStandard(sr.wifiStandard, band)
        } else {
            com.signalmonitor.app.model.WifiStandard.UNKNOWN
        }
        val security = WifiDecoder.parseSecurity(sr.capabilities)
        val isConnected = connectedBssidLower != null && bssid.lowercase() == connectedBssidLower

        return WifiNetworkInfo(
            ssid = ssid,
            bssid = bssid,
            rssiDbm = sr.level,
            frequencyMHz = freq,
            centerFreqMHz = centerFreq,
            channel = channel,
            centerChannel = centerChannel,
            bandwidthMHz = bandwidthMHz,
            band = band,
            standard = standard,
            security = security,
            rawCapabilities = sr.capabilities.orEmpty(),
            vendorName = WifiDecoder.lookupVendor(bssid),
            estimatedDistanceMeters = WifiDecoder.estimateDistanceMeters(sr.level, freq),
            isConnected = isConnected,
            is80211mcResponder = sr.is80211mcResponder,
            isPasspoint = sr.isPasspointNetwork,
            lastSeenTimestampMillis = nowMillis
        )
    }

    private fun extractIpv4(linkProperties: LinkProperties?): String? {
        return linkProperties?.linkAddresses
            ?.mapNotNull { it.address as? Inet4Address }
            ?.firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
    }
}
