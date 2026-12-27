package com.signalmonitor.app.model

import androidx.compose.runtime.Immutable

/**
 * Wi-Fi RF spectrum bands supported by modern Android devices (2.4 GHz, 5 GHz, 6 GHz).
 */
enum class WifiBand(val label: String, val shortLabel: String) {
    BAND_2_4_GHZ("2.4 GHz", "2.4G"),
    BAND_5_GHZ("5 GHz", "5G"),
    BAND_6_GHZ("6 GHz", "6G"),
    UNKNOWN("Unknown", "?")
}

/**
 * IEEE 802.11 generation label matching Cellular-Z style badges.
 */
enum class WifiStandard(val label: String, val ieeeName: String) {
    WIFI_7("Wi-Fi 7", "802.11be"),
    WIFI_6E("Wi-Fi 6E", "802.11ax 6G"),
    WIFI_6("Wi-Fi 6", "802.11ax"),
    WIFI_5("Wi-Fi 5", "802.11ac"),
    WIFI_4("Wi-Fi 4", "802.11n"),
    LEGACY("802.11a/b/g", "802.11a/b/g"),
    UNKNOWN("Wi-Fi", "802.11")
}

/**
 * Simplified Wi-Fi encryption classification parsed from ScanResult.capabilities.
 */
enum class WifiSecurityType(val label: String, val isOpen: Boolean = false) {
    WPA3("WPA3"),
    WPA2_WPA3("WPA2/3"),
    WPA2("WPA2"),
    WPA_WPA2("WPA/2"),
    WPA("WPA"),
    WEP("WEP"),
    OWE("OWE"),
    OPEN("OPEN", isOpen = true)
}

/**
 * Single discovered nearby Wi-Fi Access Point (BSSID).
 */
@Immutable
data class WifiNetworkInfo(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMHz: Int,
    val centerFreqMHz: Int,
    val channel: Int,
    val centerChannel: Int,
    val bandwidthMHz: Int,
    val band: WifiBand,
    val standard: WifiStandard,
    val security: WifiSecurityType,
    val rawCapabilities: String = "",
    val vendorName: String? = null,
    val estimatedDistanceMeters: Double? = null,
    val isConnected: Boolean = false,
    val is80211mcResponder: Boolean = false,
    val isPasspoint: Boolean = false,
    val lastSeenTimestampMillis: Long = System.currentTimeMillis()
) {
    val isHiddenSsid: Boolean
        get() = ssid.isBlank()

    val uniqueKey: String = "${bssid.lowercase()}_$frequencyMHz"

    val channelSummary: String = if (centerChannel != channel && bandwidthMHz > 20) {
        "CH $channel ($centerChannel)"
    } else {
        "CH $channel"
    }
}

/**
 * Telemetry for the currently connected Wi-Fi Access Point.
 */
@Immutable
data class ConnectedWifiInfo(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMHz: Int,
    val channel: Int,
    val band: WifiBand,
    val standard: WifiStandard,
    val linkSpeedMbps: Int? = null,
    val txLinkSpeedMbps: Int? = null,
    val rxLinkSpeedMbps: Int? = null,
    val ipAddress: String? = null,
    val vendorName: String? = null,
    val bandwidthMHz: Int? = null,
    val security: WifiSecurityType? = null
)

/**
 * Channel congestion & recommendation metric computed for a candidate channel.
 */
@Immutable
data class ChannelRecommendation(
    val channel: Int,
    val band: WifiBand,
    val congestionScore: Float, // 0f = completely clean, 100f = severely congested
    val ratingStars: Int,       // 1..5 stars (5 = best / cleanest)
    val overlappingApCount: Int
)

/**
 * Complete immutable Wi-Fi scan snapshot with precomputed per-band counts and channel ratings
 * so Compose LazyColumn and Canvas rendering remain allocation-free at 60fps.
 */
@Immutable
data class WifiScanSnapshot(
    val networks: List<WifiNetworkInfo> = emptyList(),
    val connectedWifi: ConnectedWifiInfo? = null,
    val isWifiEnabled: Boolean = true,
    val isScanning: Boolean = false,
    val isThrottled: Boolean = false,
    val recommendations24G: List<ChannelRecommendation> = emptyList(),
    val recommendations5G: List<ChannelRecommendation> = emptyList(),
    val lastUpdatedMillis: Long = System.currentTimeMillis()
) {
    val totalCount: Int = networks.size
    val count24G: Int = networks.count { it.band == WifiBand.BAND_2_4_GHZ }
    val count5G: Int = networks.count { it.band == WifiBand.BAND_5_GHZ }
    val count6G: Int = networks.count { it.band == WifiBand.BAND_6_GHZ }
    val strongestRssiDbm: Int? = networks.maxOfOrNull { it.rssiDbm }

    val bestChannel24G: ChannelRecommendation? = recommendations24G.minByOrNull { it.congestionScore }
    val bestChannel5G: ChannelRecommendation? = recommendations5G.minByOrNull { it.congestionScore }
}
