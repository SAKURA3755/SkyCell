package com.signalmonitor.app.wifi

import com.signalmonitor.app.model.ConnectedWifiInfo
import com.signalmonitor.app.model.WifiBand
import com.signalmonitor.app.model.WifiNetworkInfo
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.model.WifiSecurityType
import com.signalmonitor.app.model.WifiStandard
import kotlin.random.Random

/**
 * Generates a realistic multi-band Wi-Fi neighborhood (2.4 GHz, 5 GHz, 6 GHz)
 * with overlapping 20/40/80/160 MHz channels for Demo Mode previews.
 */
class DemoWifiProvider {

    private data class SeedAp(
        val ssid: String,
        val bssid: String,
        val baseRssi: Int,
        val freqMHz: Int,
        val centerFreqMHz: Int,
        val bandwidthMHz: Int,
        val standard: WifiStandard,
        val security: WifiSecurityType,
        val caps: String,
        val connected: Boolean = false
    )

    private val seeds = listOf(
        // Connected Wi-Fi 6 5GHz home router
        SeedAp("SkyCell_5G_Home", "28:6C:07:A1:42:58", -46, 5745, 5775, 80, WifiStandard.WIFI_6, WifiSecurityType.WPA2_WPA3, "[WPA2-PSK-CCMP][WPA3-SAE-CCMP][ESS]", connected = true),
        SeedAp("SkyCell_2.4G", "28:6C:07:A1:42:57", -51, 2437, 2437, 20, WifiStandard.WIFI_6, WifiSecurityType.WPA2_WPA3, "[WPA2-PSK-CCMP][SAE][ESS]"),
        // 5 GHz nearby neighbors
        SeedAp("ASUS_ROG_GT6_5G", "38:D5:47:88:19:C2", -58, 5180, 5210, 80, WifiStandard.WIFI_7, WifiSecurityType.WPA3, "[RSN-SAE-CCMP][ESS]"),
        SeedAp("Huawei_AX6_5G", "48:57:02:3D:71:10", -63, 5220, 5250, 160, WifiStandard.WIFI_6, WifiSecurityType.WPA2_WPA3, "[WPA2-PSK-CCMP][SAE][ESS]"),
        SeedAp("TP-LINK_5G_8F02", "50:C7:BF:22:6A:9E", -69, 5785, 5775, 80, WifiStandard.WIFI_5, WifiSecurityType.WPA2, "[WPA2-PSK-CCMP][ESS]"),
        SeedAp("UniFi_Office_5G", "74:83:C2:11:90:44", -74, 5260, 5290, 80, WifiStandard.WIFI_6, WifiSecurityType.WPA2, "[WPA2-EAP-CCMP][ESS]"),
        SeedAp("CMCC-5G-Studio", "78:96:82:5B:03:D8", -79, 5825, 5825, 20, WifiStandard.WIFI_5, WifiSecurityType.WPA2, "[WPA2-PSK-CCMP][ESS]"),
        SeedAp("", "58:69:6C:40:12:AF", -83, 5200, 5210, 40, WifiStandard.WIFI_5, WifiSecurityType.WPA2, "[WPA2-PSK-CCMP][ESS]"),
        // 2.4 GHz neighborhood (showing realistic congestion on CH 1 & CH 6 vs cleaner CH 11)
        SeedAp("Huawei_AX6_2.4G", "48:57:02:3D:71:0F", -56, 2412, 2422, 40, WifiStandard.WIFI_6, WifiSecurityType.WPA2_WPA3, "[WPA2-PSK-CCMP][SAE][ESS]"),
        SeedAp("ChinaNet-2.4G-7C12", "4C:16:F1:91:3C:12", -62, 2412, 2412, 20, WifiStandard.WIFI_4, WifiSecurityType.WPA2, "[WPA2-PSK-CCMP][ESS]"),
        SeedAp("TP-LINK_24G_8F02", "50:C7:BF:22:6A:9D", -65, 2437, 2447, 40, WifiStandard.WIFI_4, WifiSecurityType.WPA_WPA2, "[WPA-PSK-TKIP][WPA2-PSK-CCMP][ESS]"),
        SeedAp("Xiaomi_Mesh_302", "64:09:80:14:EE:09", -71, 2427, 2427, 20, WifiStandard.WIFI_6, WifiSecurityType.WPA2, "[WPA2-PSK-CCMP][ESS]"),
        SeedAp("Cafe_Guest_Free", "B0:95:75:67:AA:21", -76, 2462, 2462, 20, WifiStandard.WIFI_4, WifiSecurityType.OPEN, "[ESS]"),
        SeedAp("CU_SmartHome_901", "C8:5A:9F:33:18:7B", -82, 2417, 2417, 20, WifiStandard.WIFI_4, WifiSecurityType.WPA2, "[WPA2-PSK-CCMP][ESS]"),
        // 6 GHz Wi-Fi 6E / Wi-Fi 7 preview
        SeedAp("SkyCell_6G_Lab", "28:6C:07:A1:42:59", -54, 6135, 6185, 160, WifiStandard.WIFI_7, WifiSecurityType.WPA3, "[RSN-SAE-GCMP-256][ESS]"),
        SeedAp("ASUS_WiFi6E_6G", "38:D5:47:88:19:C3", -68, 6295, 6345, 160, WifiStandard.WIFI_6E, WifiSecurityType.WPA3, "[RSN-SAE-CCMP][ESS]")
    )

    fun nextSnapshot(): WifiScanSnapshot {
        val now = System.currentTimeMillis()
        val networks = seeds.map { seed ->
            val band = WifiDecoder.frequencyToBand(seed.freqMHz)
            val rssi = (seed.baseRssi + Random.nextInt(-3, 4)).coerceIn(-96, -32)
            val channel = WifiDecoder.frequencyToChannel(seed.freqMHz)
            val centerChannel = WifiDecoder.frequencyToChannel(seed.centerFreqMHz)
            WifiNetworkInfo(
                ssid = seed.ssid,
                bssid = seed.bssid,
                rssiDbm = rssi,
                frequencyMHz = seed.freqMHz,
                centerFreqMHz = seed.centerFreqMHz,
                channel = channel,
                centerChannel = centerChannel,
                bandwidthMHz = seed.bandwidthMHz,
                band = band,
                standard = seed.standard,
                security = seed.security,
                rawCapabilities = seed.caps,
                vendorName = WifiDecoder.lookupVendor(seed.bssid),
                estimatedDistanceMeters = WifiDecoder.estimateDistanceMeters(rssi, seed.freqMHz),
                isConnected = seed.connected,
                is80211mcResponder = seed.standard == WifiStandard.WIFI_6 || seed.standard == WifiStandard.WIFI_7,
                lastSeenTimestampMillis = now
            )
        }.sortedByDescending { it.rssiDbm }

        val active = networks.firstOrNull { it.isConnected }
        val connectedInfo = active?.let {
            ConnectedWifiInfo(
                ssid = it.ssid,
                bssid = it.bssid,
                rssiDbm = it.rssiDbm,
                frequencyMHz = it.frequencyMHz,
                channel = it.channel,
                band = it.band,
                standard = it.standard,
                linkSpeedMbps = 1201,
                txLinkSpeedMbps = 1201,
                rxLinkSpeedMbps = 1201,
                ipAddress = "192.168.31.108",
                vendorName = it.vendorName,
                bandwidthMHz = it.bandwidthMHz,
                security = it.security
            )
        }

        return WifiScanSnapshot(
            networks = networks,
            connectedWifi = connectedInfo,
            isWifiEnabled = true,
            isScanning = false,
            isThrottled = false,
            recommendations24G = WifiDecoder.computeChannelRecommendations(networks, WifiBand.BAND_2_4_GHZ),
            recommendations5G = WifiDecoder.computeChannelRecommendations(networks, WifiBand.BAND_5_GHZ),
            lastUpdatedMillis = now
        )
    }
}
