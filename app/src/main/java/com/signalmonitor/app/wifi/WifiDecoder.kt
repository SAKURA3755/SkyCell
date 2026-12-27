package com.signalmonitor.app.wifi

import android.net.wifi.ScanResult
import android.os.Build
import com.signalmonitor.app.model.ChannelRecommendation
import com.signalmonitor.app.model.SignalQuality
import com.signalmonitor.app.model.WifiBand
import com.signalmonitor.app.model.WifiNetworkInfo
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.model.WifiSecurityType
import com.signalmonitor.app.model.WifiStandard
import com.signalmonitor.app.ui.i18n.AppStrings
import com.signalmonitor.app.ui.i18n.StringsZhCn
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Decodes Wi-Fi 2.4/5/6 GHz channels, bandwidths, 802.11 standards, security types,
 * OUI router vendors, FSPL estimated distance, channel congestion scores, and localized reports.
 */
object WifiDecoder {

    /**
     * Common consumer & enterprise router OUI prefixes (first 3 octets, uppercase XX:XX:XX).
     */
    private val knownOuiVendors = mapOf(
        // Xiaomi / Redmi
        "28:6C:07" to "Xiaomi",
        "34:CE:00" to "Xiaomi",
        "50:64:2B" to "Xiaomi",
        "64:09:80" to "Xiaomi",
        "78:11:DC" to "Xiaomi",
        "88:C3:97" to "Xiaomi",
        "9C:9D:7E" to "Xiaomi",
        "C4:0B:CB" to "Xiaomi",
        "D4:97:0B" to "Xiaomi",
        "F0:B4:29" to "Xiaomi",
        // Huawei / Honor
        "00:E0:FC" to "Huawei",
        "24:09:95" to "Huawei",
        "48:57:02" to "Huawei",
        "54:A5:1B" to "Huawei",
        "70:8A:09" to "Huawei",
        "88:CE:FA" to "Huawei",
        "AC:85:3D" to "Huawei",
        "CC:A2:23" to "Huawei",
        "E4:68:A3" to "Huawei",
        "F4:E3:FB" to "Huawei",
        // TP-Link / Mercury
        "14:CC:20" to "TP-Link",
        "30:B5:C2" to "TP-Link",
        "50:C7:BF" to "TP-Link",
        "60:E3:27" to "TP-Link",
        "74:DA:88" to "TP-Link",
        "98:DA:C4" to "TP-Link",
        "B0:95:75" to "TP-Link",
        "C0:25:E9" to "TP-Link",
        "D8:07:B6" to "TP-Link",
        "EC:08:6B" to "TP-Link",
        // ASUS
        "04:92:26" to "ASUS",
        "1C:87:2C" to "ASUS",
        "2C:56:DC" to "ASUS",
        "38:D5:47" to "ASUS",
        "50:46:5D" to "ASUS",
        "74:D0:2B" to "ASUS",
        "AC:9E:17" to "ASUS",
        "F0:2F:74" to "ASUS",
        // Apple
        "28:CF:E9" to "Apple",
        "3C:15:C2" to "Apple",
        "70:56:81" to "Apple",
        "A4:5E:60" to "Apple",
        "DC:A9:04" to "Apple",
        // Netgear
        "20:E5:2A" to "Netgear",
        "28:C6:8E" to "Netgear",
        "44:94:FC" to "Netgear",
        "A0:21:B7" to "Netgear",
        "C4:04:15" to "Netgear",
        // Ubiquiti / UniFi
        "04:18:D6" to "Ubiquiti",
        "24:A4:3C" to "Ubiquiti",
        "74:83:C2" to "Ubiquiti",
        "78:8A:20" to "Ubiquiti",
        "FC:EC:DA" to "Ubiquiti",
        // Cisco / Aruba / H3C / Ruijie / ZTE
        "00:1A:A1" to "Cisco",
        "58:AC:78" to "Cisco",
        "24:DE:C6" to "Aruba",
        "9C:1C:12" to "Aruba",
        "3C:8C:40" to "H3C",
        "74:25:8A" to "H3C",
        "58:69:6C" to "Ruijie",
        "80:05:88" to "Ruijie",
        "4C:16:F1" to "ZTE",
        "78:96:82" to "ZTE",
        "C8:5A:9F" to "ZTE",
        // Japan / Global consumer (Buffalo, NEC, Elecom, Google, Linksys)
        "00:1D:73" to "Buffalo",
        "10:6F:3F" to "Buffalo",
        "B0:C7:45" to "Buffalo",
        "00:12:E2" to "NEC",
        "40:4A:03" to "NEC",
        "98:F1:99" to "NEC",
        "04:AB:18" to "Elecom",
        "F4:F5:D8" to "Google",
        "54:60:09" to "Google",
        "C0:56:27" to "Linksys"
    )

    fun frequencyToBand(freqMHz: Int): WifiBand = when (freqMHz) {
        in 2400..2500 -> WifiBand.BAND_2_4_GHZ
        in 4900..5925 -> WifiBand.BAND_5_GHZ
        in 5926..7125 -> WifiBand.BAND_6_GHZ
        else -> WifiBand.UNKNOWN
    }

    /**
     * Converts IEEE 802.11 center/primary frequency (MHz) to standard Wi-Fi channel number.
     */
    fun frequencyToChannel(freqMHz: Int): Int = when {
        freqMHz == 2484 -> 14
        freqMHz in 2412..2472 -> (freqMHz - 2407) / 5
        freqMHz in 5160..5885 -> (freqMHz - 5000) / 5
        freqMHz == 5935 -> 2 // 6 GHz special channel 2
        freqMHz in 5955..7115 -> (freqMHz - 5950) / 5
        else -> 0
    }

    fun channelToFrequencyMHz(channel: Int, band: WifiBand): Int = when (band) {
        WifiBand.BAND_2_4_GHZ -> if (channel == 14) 2484 else 2407 + channel * 5
        WifiBand.BAND_5_GHZ -> 5000 + channel * 5
        WifiBand.BAND_6_GHZ -> if (channel == 2) 5935 else 5950 + channel * 5
        WifiBand.UNKNOWN -> 0
    }

    fun decodeBandwidthMHz(channelWidthConstant: Int): Int = when (channelWidthConstant) {
        ScanResult.CHANNEL_WIDTH_20MHZ -> 20
        ScanResult.CHANNEL_WIDTH_40MHZ -> 40
        ScanResult.CHANNEL_WIDTH_80MHZ -> 80
        ScanResult.CHANNEL_WIDTH_160MHZ,
        ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
        else -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                channelWidthConstant == ScanResult.CHANNEL_WIDTH_320MHZ
            ) {
                320
            } else {
                20
            }
        }
    }

    /**
     * Decodes Android ScanResult / WifiInfo wifiStandard constant (API 30+) with 6 GHz Wi-Fi 6E distinction.
     */
    fun decodeWifiStandard(standardConstant: Int, band: WifiBand): WifiStandard {
        // Constants match android.net.wifi.ScanResult.WIFI_STANDARD_*
        return when (standardConstant) {
            8 -> WifiStandard.WIFI_7 // WIFI_STANDARD_11BE (API 33+)
            6 -> if (band == WifiBand.BAND_6_GHZ) WifiStandard.WIFI_6E else WifiStandard.WIFI_6 // WIFI_STANDARD_11AX
            5 -> WifiStandard.WIFI_5 // WIFI_STANDARD_11AC
            4 -> WifiStandard.WIFI_4 // WIFI_STANDARD_11N
            1 -> WifiStandard.LEGACY // WIFI_STANDARD_LEGACY
            else -> WifiStandard.UNKNOWN
        }
    }

    fun parseSecurity(capabilities: String?): WifiSecurityType {
        if (capabilities.isNullOrBlank()) return WifiSecurityType.OPEN
        val upper = capabilities.uppercase(Locale.ROOT)
        val hasWpa3 = upper.contains("SAE") || upper.contains("WPA3") || upper.contains("SUITE_B")
        val hasOwe = upper.contains("OWE")
        val hasWpa2 = upper.contains("WPA2") ||
            (upper.contains("RSN") && (upper.contains("PSK") || upper.contains("EAP") || (!hasWpa3 && !hasOwe)))
        val hasWpa = upper.contains("WPA-") || upper.contains("[WPA]")
        val hasWep = upper.contains("WEP")

        return when {
            hasWpa3 && hasWpa2 -> WifiSecurityType.WPA2_WPA3
            hasWpa3 -> WifiSecurityType.WPA3
            hasOwe -> WifiSecurityType.OWE
            hasWpa2 && hasWpa -> WifiSecurityType.WPA_WPA2
            hasWpa2 -> WifiSecurityType.WPA2
            hasWpa -> WifiSecurityType.WPA
            hasWep -> WifiSecurityType.WEP
            else -> WifiSecurityType.OPEN
        }
    }

    fun lookupVendor(bssid: String?): String? {
        if (bssid.isNullOrBlank()) return null
        val normalized = bssid.trim().uppercase(Locale.ROOT)
        if (normalized.length < 8) return null
        val prefix = normalized.substring(0, 8)
        return knownOuiVendors[prefix]
    }

    /**
     * Free-space path loss (FSPL) approximate line-of-sight distance in meters (same model used by Cellular-Z).
     */
    fun estimateDistanceMeters(rssiDbm: Int, frequencyMHz: Int): Double? {
        if (frequencyMHz <= 0 || rssiDbm >= 0 || rssiDbm < -120) return null
        val exp = (27.55 - (20.0 * log10(frequencyMHz.toDouble())) + abs(rssiDbm).toDouble()) / 20.0
        val raw = 10.0.pow(exp)
        return (raw * 10.0).roundToInt() / 10.0
    }

    fun formatDistance(meters: Double?): String {
        if (meters == null || meters < 0.0) return "--"
        return when {
            meters >= 100.0 -> String.format(Locale.US, "≈ %.0f m", meters)
            else -> String.format(Locale.US, "≈ %.1f m", meters)
        }
    }

    fun classifyRssi(rssiDbm: Int?): SignalQuality {
        if (rssiDbm == null || rssiDbm >= 0 || rssiDbm < -120) return SignalQuality.UNKNOWN
        return when {
            rssiDbm >= -55 -> SignalQuality.EXCELLENT
            rssiDbm >= -67 -> SignalQuality.GOOD
            rssiDbm >= -77 -> SignalQuality.FAIR
            rssiDbm >= -87 -> SignalQuality.POOR
            else -> SignalQuality.VERY_POOR
        }
    }

    fun rssiToProgress(rssiDbm: Int): Float {
        val clamped = rssiDbm.coerceIn(-100, -35)
        return (clamped - (-100)).toFloat() / (-35 - (-100)).toFloat()
    }

    /**
     * Computes channel congestion scores and 1..5 star recommendations for standard non-overlapping channels.
     */
    fun computeChannelRecommendations(
        networks: List<WifiNetworkInfo>,
        band: WifiBand
    ): List<ChannelRecommendation> {
        val candidateChannels = when (band) {
            WifiBand.BAND_2_4_GHZ -> listOf(1, 6, 11, 13)
            WifiBand.BAND_5_GHZ -> listOf(36, 40, 44, 48, 52, 56, 60, 64, 149, 153, 157, 161, 165)
            WifiBand.BAND_6_GHZ -> listOf(5, 21, 37, 53, 69, 85, 101)
            WifiBand.UNKNOWN -> emptyList()
        }
        if (candidateChannels.isEmpty()) return emptyList()

        val bandNetworks = networks.filter { it.band == band }
        return candidateChannels.map { candidateCh ->
            val candidateFreq = channelToFrequencyMHz(candidateCh, band)
            var penalty = 0f
            var overlapCount = 0

            for (ap in bandNetworks) {
                // Distance in MHz between candidate 20 MHz channel center and AP center frequency
                val deltaMHz = abs(candidateFreq - ap.centerFreqMHz)
                val halfSpan = (ap.bandwidthMHz / 2) + 10 // +10 MHz half-width of candidate 20MHz channel
                if (deltaMHz < halfSpan) {
                    overlapCount++
                    val overlapFactor = ((halfSpan - deltaMHz).toFloat() / halfSpan.toFloat()).coerceIn(0.15f, 1f)
                    val strengthWeight = ((ap.rssiDbm + 100).coerceIn(5, 65) / 65f)
                    penalty += overlapFactor * strengthWeight * 28f
                }
            }

            val score = penalty.coerceIn(0f, 100f)
            val stars = when {
                score < 12f -> 5
                score < 28f -> 4
                score < 48f -> 3
                score < 72f -> 2
                else -> 1
            }
            ChannelRecommendation(
                channel = candidateCh,
                band = band,
                congestionScore = score,
                ratingStars = stars,
                overlappingApCount = overlapCount
            )
        }
    }

    /**
     * Formats a localized, shareable Cellular-Z style Wi-Fi diagnostic & channel report.
     */
    fun buildWifiReport(
        snapshot: WifiScanSnapshot,
        strings: AppStrings = StringsZhCn
    ): String = buildString {
        appendLine("[${strings.appTitle} · ${strings.wifiTabLabel}]")
        snapshot.connectedWifi?.let { conn ->
            appendLine("${strings.wifiConnectedTitle}: ${conn.ssid} (${conn.bssid})")
            val speedStr = conn.linkSpeedMbps?.let { " | $it Mbps" } ?: ""
            val ipStr = conn.ipAddress?.let { " | IP $it" } ?: ""
            appendLine("${conn.band.label} · CH ${conn.channel} (${conn.frequencyMHz} MHz) · ${conn.standard.label} | ${conn.rssiDbm} dBm$speedStr$ipStr")
        }
        appendLine(
            "${strings.wifiNearbyTotal(snapshot.totalCount)} " +
                "(2.4G: ${snapshot.count24G}, 5G: ${snapshot.count5G}, 6G: ${snapshot.count6G})"
        )
        snapshot.bestChannel24G?.let { rec ->
            appendLine("${strings.wifiBestChannelLabel} (2.4G): CH ${rec.channel} (${rec.ratingStars}★)")
        }
        snapshot.bestChannel5G?.let { rec ->
            appendLine("${strings.wifiBestChannelLabel} (5G): CH ${rec.channel} (${rec.ratingStars}★)")
        }
        if (snapshot.networks.isNotEmpty()) {
            appendLine()
            snapshot.networks.take(12).forEach { ap ->
                val name = if (ap.isHiddenSsid) strings.wifiHiddenSsid else ap.ssid
                val connTag = if (ap.isConnected) " *" else ""
                val vendor = ap.vendorName?.let { " [$it]" } ?: ""
                appendLine(
                    "$name$connTag$vendor | ${ap.rssiDbm} dBm | ${ap.band.shortLabel} ${ap.channelSummary} " +
                        "${ap.bandwidthMHz}MHz | ${ap.standard.label} | ${ap.security.label} | ${ap.bssid}"
                )
            }
        }
    }.trimEnd()
}
