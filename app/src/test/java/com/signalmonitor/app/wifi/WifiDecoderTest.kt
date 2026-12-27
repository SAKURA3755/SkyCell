package com.signalmonitor.app.wifi

import com.signalmonitor.app.model.ConnectedWifiInfo
import com.signalmonitor.app.model.SignalQuality
import com.signalmonitor.app.model.WifiBand
import com.signalmonitor.app.model.WifiNetworkInfo
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.model.WifiSecurityType
import com.signalmonitor.app.model.WifiStandard
import com.signalmonitor.app.ui.i18n.StringsEn
import com.signalmonitor.app.ui.i18n.StringsJa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiDecoderTest {

    @Test
    fun frequencyToBandAndChannelAcrossAllBands() {
        assertEquals(WifiBand.BAND_2_4_GHZ, WifiDecoder.frequencyToBand(2412))
        assertEquals(1, WifiDecoder.frequencyToChannel(2412))
        assertEquals(6, WifiDecoder.frequencyToChannel(2437))
        assertEquals(11, WifiDecoder.frequencyToChannel(2462))
        assertEquals(14, WifiDecoder.frequencyToChannel(2484))

        assertEquals(WifiBand.BAND_5_GHZ, WifiDecoder.frequencyToBand(5180))
        assertEquals(36, WifiDecoder.frequencyToChannel(5180))
        assertEquals(149, WifiDecoder.frequencyToChannel(5745))
        assertEquals(165, WifiDecoder.frequencyToChannel(5825))

        assertEquals(WifiBand.BAND_6_GHZ, WifiDecoder.frequencyToBand(6135))
        assertEquals(37, WifiDecoder.frequencyToChannel(6135))
        assertEquals(2, WifiDecoder.frequencyToChannel(5935))

        // Round-trip channel -> frequency
        assertEquals(2437, WifiDecoder.channelToFrequencyMHz(6, WifiBand.BAND_2_4_GHZ))
        assertEquals(5745, WifiDecoder.channelToFrequencyMHz(149, WifiBand.BAND_5_GHZ))
        assertEquals(6135, WifiDecoder.channelToFrequencyMHz(37, WifiBand.BAND_6_GHZ))
    }

    @Test
    fun decodeWifiStandardsAndSecurityTypes() {
        assertEquals(WifiStandard.WIFI_7, WifiDecoder.decodeWifiStandard(8, WifiBand.BAND_5_GHZ))
        assertEquals(WifiStandard.WIFI_6, WifiDecoder.decodeWifiStandard(6, WifiBand.BAND_5_GHZ))
        assertEquals(WifiStandard.WIFI_6E, WifiDecoder.decodeWifiStandard(6, WifiBand.BAND_6_GHZ))
        assertEquals(WifiStandard.WIFI_5, WifiDecoder.decodeWifiStandard(5, WifiBand.BAND_5_GHZ))
        assertEquals(WifiStandard.WIFI_4, WifiDecoder.decodeWifiStandard(4, WifiBand.BAND_2_4_GHZ))

        assertEquals(WifiSecurityType.WPA2_WPA3, WifiDecoder.parseSecurity("[WPA2-PSK-CCMP][WPA3-SAE-CCMP][ESS]"))
        assertEquals(WifiSecurityType.WPA2_WPA3, WifiDecoder.parseSecurity("[RSN-PSK+SAE-CCMP][ESS]"))
        assertEquals(WifiSecurityType.WPA3, WifiDecoder.parseSecurity("[RSN-SAE-CCMP][ESS]"))
        assertEquals(WifiSecurityType.OWE, WifiDecoder.parseSecurity("[RSN-OWE-CCMP][ESS]"))
        assertEquals(WifiSecurityType.WPA2, WifiDecoder.parseSecurity("[WPA2-PSK-CCMP][ESS]"))
        assertEquals(WifiSecurityType.OPEN, WifiDecoder.parseSecurity("[ESS]"))
    }

    @Test
    fun vendorLookupDistanceAndRssiQuality() {
        assertEquals("Xiaomi", WifiDecoder.lookupVendor("28:6C:07:A1:42:58"))
        assertEquals("Huawei", WifiDecoder.lookupVendor("48:57:02:3D:71:10"))
        assertEquals("ASUS", WifiDecoder.lookupVendor("38:D5:47:88:19:C2"))
        assertEquals("TP-Link", WifiDecoder.lookupVendor("50:C7:BF:22:6A:9E"))

        val dist = WifiDecoder.estimateDistanceMeters(-55, 5745)
        assertNotNull(dist)
        assertTrue(dist!! > 0.5 && dist < 20.0)

        assertEquals(SignalQuality.EXCELLENT, WifiDecoder.classifyRssi(-48))
        assertEquals(SignalQuality.GOOD, WifiDecoder.classifyRssi(-62))
        assertEquals(SignalQuality.FAIR, WifiDecoder.classifyRssi(-74))
        assertEquals(SignalQuality.POOR, WifiDecoder.classifyRssi(-82))
        assertEquals(SignalQuality.VERY_POOR, WifiDecoder.classifyRssi(-92))
    }

    @Test
    fun channelRecommendationsFavorCleanChannel() {
        val aps = listOf(
            WifiNetworkInfo(
                ssid = "StrongCh1_A",
                bssid = "28:6C:07:00:00:01",
                rssiDbm = -45,
                frequencyMHz = 2412,
                centerFreqMHz = 2412,
                channel = 1,
                centerChannel = 1,
                bandwidthMHz = 20,
                band = WifiBand.BAND_2_4_GHZ,
                standard = WifiStandard.WIFI_6,
                security = WifiSecurityType.WPA2
            ),
            WifiNetworkInfo(
                ssid = "StrongCh1_B",
                bssid = "48:57:02:00:00:02",
                rssiDbm = -50,
                frequencyMHz = 2412,
                centerFreqMHz = 2422,
                channel = 1,
                centerChannel = 3,
                bandwidthMHz = 40,
                band = WifiBand.BAND_2_4_GHZ,
                standard = WifiStandard.WIFI_6,
                security = WifiSecurityType.WPA2
            ),
            WifiNetworkInfo(
                ssid = "MedCh6",
                bssid = "50:C7:BF:00:00:03",
                rssiDbm = -58,
                frequencyMHz = 2437,
                centerFreqMHz = 2437,
                channel = 6,
                centerChannel = 6,
                bandwidthMHz = 20,
                band = WifiBand.BAND_2_4_GHZ,
                standard = WifiStandard.WIFI_4,
                security = WifiSecurityType.WPA2
            )
        )

        val recs = WifiDecoder.computeChannelRecommendations(aps, WifiBand.BAND_2_4_GHZ)
        val ch1 = recs.first { it.channel == 1 }
        val ch11 = recs.first { it.channel == 11 }
        assertTrue(ch11.congestionScore < ch1.congestionScore)
        assertEquals(5, ch11.ratingStars)
    }

    @Test
    fun localizedWifiReportIncludesConnectedAndBestChannels() {
        val ap = WifiNetworkInfo(
            ssid = "SkyCell_5G_Home",
            bssid = "28:6C:07:A1:42:58",
            rssiDbm = -46,
            frequencyMHz = 5745,
            centerFreqMHz = 5775,
            channel = 149,
            centerChannel = 155,
            bandwidthMHz = 80,
            band = WifiBand.BAND_5_GHZ,
            standard = WifiStandard.WIFI_6,
            security = WifiSecurityType.WPA2_WPA3,
            vendorName = "Xiaomi",
            isConnected = true
        )
        val snap = WifiScanSnapshot(
            networks = listOf(ap),
            connectedWifi = ConnectedWifiInfo(
                ssid = ap.ssid,
                bssid = ap.bssid,
                rssiDbm = ap.rssiDbm,
                frequencyMHz = ap.frequencyMHz,
                channel = ap.channel,
                band = ap.band,
                standard = ap.standard,
                linkSpeedMbps = 1201,
                ipAddress = "192.168.31.108"
            ),
            recommendations5G = WifiDecoder.computeChannelRecommendations(listOf(ap), WifiBand.BAND_5_GHZ)
        )

        val zh = WifiDecoder.buildWifiReport(snap)
        assertTrue(zh.contains("SkyCell_5G_Home"))
        assertTrue(zh.contains("1201 Mbps"))
        assertTrue(zh.contains("当前连接 Wi-Fi"))

        val en = WifiDecoder.buildWifiReport(snap, StringsEn)
        assertTrue(en.contains("Connected Wi-Fi"))
        assertTrue(en.contains("Recommended Channels"))

        val ja = WifiDecoder.buildWifiReport(snap, StringsJa)
        assertTrue(ja.contains("接続中の Wi-Fi"))
        assertTrue(ja.contains("推奨チャネル"))
    }
}
