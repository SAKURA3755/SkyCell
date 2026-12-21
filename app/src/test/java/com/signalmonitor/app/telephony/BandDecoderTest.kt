package com.signalmonitor.app.telephony

import com.signalmonitor.app.model.LteCellParams
import com.signalmonitor.app.model.RadioGeneration
import com.signalmonitor.app.model.SignalQuality
import com.signalmonitor.app.model.SimSignalSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BandDecoderTest {

    @Test
    fun decodeLteBand3Earfcn() {
        val freq = BandDecoder.lteEarfcnToFreqMHz(1850)
        assertNotNull(freq)
        assertEquals(1870.0, freq!!, 0.01)

        val band = BandDecoder.decodeLteBand(earfcn = 1850)
        assertNotNull(band)
        assertEquals(3, band!!.bandNumber)
        assertEquals("B3", band.bandName)
        assertEquals("FDD", band.duplexMode)
    }

    @Test
    fun decodeLteBand41TddEarfcn() {
        val band = BandDecoder.decodeLteBand(earfcn = 40936)
        assertNotNull(band)
        assertEquals(41, band!!.bandNumber)
        assertEquals("B41", band.bandName)
        assertEquals("TDD", band.duplexMode)
        assertEquals(2624.6, band.frequencyMHz!!, 0.01)
    }

    @Test
    fun decodeNrBand78Arfcn() {
        val freq = BandDecoder.nrArfcnToFreqMHz(633984)
        assertNotNull(freq)
        assertEquals(3509.76, freq!!, 0.01)

        val band = BandDecoder.decodeNrBand(nrArfcn = 633984)
        assertNotNull(band)
        assertEquals(78, band!!.bandNumber)
        assertEquals("n78", band.bandName)
        assertEquals("TDD", band.duplexMode)
    }

    @Test
    fun decodeNrBand41AndBand28() {
        val n41 = BandDecoder.decodeNrBand(nrArfcn = 504990)
        assertNotNull(n41)
        assertEquals("n41", n41!!.bandName)
        assertEquals(2524.95, n41.frequencyMHz!!, 0.01)

        val n28 = BandDecoder.decodeNrBand(nrArfcn = 155600)
        assertNotNull(n28)
        assertEquals("n28", n28!!.bandName)
        assertEquals("FDD", n28.duplexMode)
        assertEquals(778.0, n28.frequencyMHz!!, 0.01)
    }

    @Test
    fun decodeNrReportedBandOverridesOverlap() {
        val band = BandDecoder.decodeNrBand(nrArfcn = 633984, reportedBands = listOf(77))
        assertNotNull(band)
        assertEquals(77, band!!.bandNumber)
        assertEquals("n77", band.bandName)
    }

    @Test
    fun classifyRsrpQualityTiers() {
        assertEquals(SignalQuality.EXCELLENT, BandDecoder.classifyRsrp(-80))
        assertEquals(SignalQuality.GOOD, BandDecoder.classifyRsrp(-92))
        assertEquals(SignalQuality.FAIR, BandDecoder.classifyRsrp(-102))
        assertEquals(SignalQuality.POOR, BandDecoder.classifyRsrp(-112))
        assertEquals(SignalQuality.VERY_POOR, BandDecoder.classifyRsrp(-122))
        assertEquals(SignalQuality.UNKNOWN, BandDecoder.classifyRsrp(null))
        assertEquals(SignalQuality.UNKNOWN, BandDecoder.classifyRsrp(Int.MAX_VALUE))
    }

    @Test
    fun invalidArfcnReturnsNull() {
        assertNull(BandDecoder.lteEarfcnToFreqMHz(-1))
        assertNull(BandDecoder.nrArfcnToFreqMHz(-1))
        assertNull(BandDecoder.nrArfcnToFreqMHz(4000000))
    }

    @Test
    fun operatorPlmnLookupAndFormatters() {
        assertEquals("中国移动", BandDecoder.lookupOperatorName("460-00"))
        assertEquals("中国电信", BandDecoder.lookupOperatorName("460-11"))
        assertEquals("NTT docomo", BandDecoder.lookupOperatorName("440-10"))
        assertEquals("512 B/s", BandDecoder.formatSpeed(512))
        assertEquals("2.0 KB/s", BandDecoder.formatSpeed(2048))
        assertEquals("1.50 MB/s", BandDecoder.formatSpeed(1572864))
        assertEquals("≈ 312 m", BandDecoder.formatDistance(312))
        assertEquals("≈ 1.25 km", BandDecoder.formatDistance(1250))
    }

    @Test
    fun rfReportIncludesBandAndTaDistance() {
        val lte = LteCellParams(
            band = BandDecoder.decodeLteBand(1850),
            earfcn = 1850,
            downlinkFreqMHz = 1870.0,
            bandwidthKHz = 20000,
            pci = 128,
            rsrpDbm = -88,
            timingAdvance = 4
        )
        val sim = SimSignalSnapshot(
            slotIndex = 0,
            isInserted = true,
            carrierName = "中国电信",
            plmn = "460-11",
            generation = RadioGeneration.LTE_4G,
            primaryRsrpDbm = -88,
            quality = SignalQuality.GOOD,
            lteParams = lte
        )
        val report = BandDecoder.buildRfReport(sim)
        assertTrue(report.contains("卡 1"))
        assertTrue(report.contains("B3"))
        assertTrue(report.contains("1850"))
        assertTrue(report.contains("≈ 312 m"))
    }
}
