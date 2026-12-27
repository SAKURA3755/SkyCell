package com.signalmonitor.app.gnss

import com.signalmonitor.app.model.GnssFixLocation
import com.signalmonitor.app.model.SatelliteConstellation
import com.signalmonitor.app.model.SatelliteInfo
import com.signalmonitor.app.model.SatelliteSnapshot
import com.signalmonitor.app.ui.i18n.StringsEn
import com.signalmonitor.app.ui.i18n.StringsJa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GnssDecoderTest {

    @Test
    fun decodeCarrierBandsForMajorConstellations() {
        assertEquals("B1I", GnssDecoder.decodeCarrierBand(SatelliteConstellation.BEIDOU, 1_561_098_000f))
        assertEquals("B1C", GnssDecoder.decodeCarrierBand(SatelliteConstellation.BEIDOU, 1_575_420_000f))
        assertEquals("B2a", GnssDecoder.decodeCarrierBand(SatelliteConstellation.BEIDOU, 1_176_450_000f))
        assertEquals("L1", GnssDecoder.decodeCarrierBand(SatelliteConstellation.GPS, 1_575_420_000f))
        assertEquals("L5", GnssDecoder.decodeCarrierBand(SatelliteConstellation.GPS, 1_176_450_000f))
        assertEquals("E1", GnssDecoder.decodeCarrierBand(SatelliteConstellation.GALILEO, 1_575_420_000f))
        assertEquals("E5a", GnssDecoder.decodeCarrierBand(SatelliteConstellation.GALILEO, 1_176_450_000f))
        assertEquals("G1", GnssDecoder.decodeCarrierBand(SatelliteConstellation.GLONASS, 1_602_000_000f))
    }

    @Test
    fun azimuthToChineseCardinalDirections() {
        assertEquals("北", GnssDecoder.azimuthToCardinal(0f))
        assertEquals("北", GnssDecoder.azimuthToCardinal(355f))
        assertEquals("东北", GnssDecoder.azimuthToCardinal(45f))
        assertEquals("东", GnssDecoder.azimuthToCardinal(90f))
        assertEquals("东南", GnssDecoder.azimuthToCardinal(135f))
        assertEquals("南", GnssDecoder.azimuthToCardinal(180f))
        assertEquals("西南", GnssDecoder.azimuthToCardinal(225f))
        assertEquals("西", GnssDecoder.azimuthToCardinal(270f))
        assertEquals("西北", GnssDecoder.azimuthToCardinal(315f))
    }

    @Test
    fun shortestAngleDeltaWrapsSmoothlyAcrossNorth() {
        assertEquals(10f, GnssDecoder.shortestAngleDelta(355f, 5f), 0.01f)
        assertEquals(-10f, GnssDecoder.shortestAngleDelta(5f, 355f), 0.01f)
        assertEquals(90f, GnssDecoder.shortestAngleDelta(0f, 90f), 0.01f)
        assertEquals(-90f, GnssDecoder.shortestAngleDelta(0f, 270f), 0.01f)
    }

    @Test
    fun formatCoordinatesHandlesHemispheres() {
        val tokyo = GnssFixLocation(latitude = 35.681236, longitude = 139.767125)
        assertEquals("35.681236° N, 139.767125° E", GnssDecoder.formatCoordinates(tokyo))

        val sydney = GnssFixLocation(latitude = -33.868820, longitude = -151.209290)
        assertEquals("33.868820° S, 151.209290° W", GnssDecoder.formatCoordinates(sydney))
    }

    @Test
    fun duplicateMultiFrequencySatellitesHaveUniqueKeys() {
        val satA = SatelliteInfo(
            svid = 19,
            constellation = SatelliteConstellation.BEIDOU,
            cn0DbHz = 41.2f,
            elevationDegrees = 62f,
            azimuthDegrees = 140f,
            usedInFix = true,
            carrierBandLabel = "B1C",
            instanceIndex = 0
        )
        val satB = satA.copy(instanceIndex = 1)
        assertNotEquals(satA.uniqueKey, satB.uniqueKey)
    }

    @Test
    fun constellationGroupingAndReportIncludesFlags() {
        val snap = SatelliteSnapshot(
            satellites = listOf(
                SatelliteInfo(6, SatelliteConstellation.BEIDOU, 40f, 70f, 180f, true),
                SatelliteInfo(12, SatelliteConstellation.BEIDOU, 36f, 50f, 90f, true),
                SatelliteInfo(3, SatelliteConstellation.GPS, 35f, 60f, 0f, true),
                SatelliteInfo(193, SatelliteConstellation.QZSS, 38f, 80f, 175f, false)
            ),
            hasFix = true,
            fixLocation = GnssFixLocation(35.681236, 139.767125, altitudeMeters = 42.5, speedMetersPerSec = 1.0f)
        )
        assertEquals(4, snap.totalCount)
        assertEquals(3, snap.usedInFixCount)
        val groups = snap.groupedByConstellation
        assertEquals(3, groups.size)
        assertEquals(SatelliteConstellation.BEIDOU, groups.first().constellation)
        assertEquals("🇨🇳 中国 · 北斗", groups.first().constellation.fullTitle)

        val reportZh = GnssDecoder.buildSatelliteReport(snap, 92f)
        assertTrue(reportZh.contains("🇨🇳 中国 · 北斗"))
        assertTrue(reportZh.contains("🇺🇸 美国 · GPS"))
        assertTrue(reportZh.contains("🇯🇵 日本 · 准天顶"))
        assertTrue(reportZh.contains("092° 东"))
        assertTrue(reportZh.contains("35.681236° N, 139.767125° E"))

        val reportEn = GnssDecoder.buildSatelliteReport(snap, 92f, StringsEn)
        assertTrue(reportEn.contains("China · BeiDou"))
        assertTrue(reportEn.contains("092° E"))

        val reportJa = GnssDecoder.buildSatelliteReport(snap, 92f, StringsJa)
        assertTrue(reportJa.contains("日本 · みちびき"))
        assertTrue(reportJa.contains("092° 東"))
    }
}
