package com.signalmonitor.app.telephony

import android.telephony.TelephonyDisplayInfo
import com.signalmonitor.app.model.CarrierAggregationType
import com.signalmonitor.app.model.RadioGeneration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierAggregationDecoderTest {

    @Test
    fun lte2ccSameBandFormatsAsB3PlusB3And20MhzPlus15Mhz() {
        val ca = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.LTE_4G,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA,
            rawCellBandwidthsKHz = listOf(20_000, 15_000),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3"),
            registeredNrBands = emptyList()
        )
        val lteCa = ca.lteCa
        assertNotNull(lteCa)
        assertNull(ca.nrCa)
        assertEquals(CarrierAggregationType.LTE_A, ca.type)
        assertEquals(2, lteCa!!.carrierCount)
        assertEquals("2CC", lteCa.ccLabel)
        assertEquals("B3+B3", CarrierAggregationDecoder.formatBandComboCompact(lteCa.bandLabels))
        assertEquals("20MHz+15MHz", CarrierAggregationDecoder.formatBandwidthChain(lteCa.bandwidthsKHz))
        assertEquals(
            RadioGeneration.LTE_4G_PLUS,
            CarrierAggregationDecoder.refineGeneration(RadioGeneration.LTE_4G, ca)
        )
    }

    @Test
    fun lte2ccInterBandPreservesObservedDistinctBands() {
        val ca = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.LTE_4G,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA,
            rawCellBandwidthsKHz = listOf(20_000, 15_000),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3", "B1"),
            registeredNrBands = emptyList()
        )
        val lteCa = ca.lteCa!!
        assertEquals("B3+B1", CarrierAggregationDecoder.formatBandComboCompact(lteCa.bandLabels))
        assertEquals("20MHz+15MHz", CarrierAggregationDecoder.formatBandwidthChain(lteCa.bandwidthsKHz))
    }

    @Test
    fun lteSummedSingleBandwidthFromModemSplitsCleanlyInto2cc() {
        val ca = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.LTE_4G,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA,
            rawCellBandwidthsKHz = listOf(35_000),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3"),
            registeredNrBands = emptyList()
        )
        val lteCa = ca.lteCa!!
        assertEquals(2, lteCa.carrierCount)
        assertEquals("B3+B3", CarrierAggregationDecoder.formatBandComboCompact(lteCa.bandLabels))
        assertEquals("20MHz+15MHz", CarrierAggregationDecoder.formatBandwidthChain(lteCa.bandwidthsKHz))
    }

    @Test
    fun singleCarrierOrUnrecognized5gHidesCaCompletely() {
        // Xiaomi 5G SA where modem only reports 1CC or empty cellBandwidths
        val nrUnrecognized = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.NR_5G_SA,
            overrideNetworkType = null,
            rawCellBandwidthsKHz = listOf(100_000),
            fallbackLteBandwidthKHz = null,
            registeredLteBands = emptyList(),
            registeredNrBands = listOf("n78")
        )
        assertNull(nrUnrecognized.nrCa)
        assertNull(nrUnrecognized.lteCa)
        assertFalse(nrUnrecognized.hasMultiCarrier)
        assertEquals(CarrierAggregationType.SINGLE_CARRIER, nrUnrecognized.type)

        // Even if carrier icon sends NR_ADVANCED without confirmed >= 2CC, keep nrCa null
        val nrIconOnly = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.NR_5G_SA,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED,
            rawCellBandwidthsKHz = emptyList(),
            fallbackLteBandwidthKHz = null,
            registeredLteBands = emptyList(),
            registeredNrBands = listOf("n78")
        )
        assertNull(nrIconOnly.nrCa)
        assertFalse(nrIconOnly.hasMultiCarrier)

        // Idle 1CC LTE
        val lteIdle = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.LTE_4G,
            overrideNetworkType = null,
            rawCellBandwidthsKHz = listOf(20_000),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3"),
            registeredNrBands = emptyList()
        )
        assertNull(lteIdle.lteCa)
        assertFalse(lteIdle.hasMultiCarrier)
    }

    @Test
    fun confirmed5g2ccFormatsInlineBandsAndBandwidthChain() {
        val ca = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.NR_5G_SA,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED,
            rawCellBandwidthsKHz = listOf(100_000, 60_000),
            fallbackLteBandwidthKHz = null,
            registeredLteBands = emptyList(),
            registeredNrBands = listOf("n78")
        )
        val nrCa = ca.nrCa
        assertNotNull(nrCa)
        assertNull(ca.lteCa)
        assertTrue(ca.hasMultiCarrier)
        assertEquals(CarrierAggregationType.NR_5G_A, ca.type)
        assertEquals("2CC", nrCa!!.ccLabel)
        assertEquals("n78+n78", CarrierAggregationDecoder.formatBandComboCompact(nrCa.bandLabels))
        assertEquals("100MHz+60MHz", CarrierAggregationDecoder.formatBandwidthChain(nrCa.bandwidthsKHz))
        assertEquals(
            RadioGeneration.NR_5G_A,
            CarrierAggregationDecoder.refineGeneration(RadioGeneration.NR_5G_SA, ca)
        )
    }

    @Test
    fun nsaSeparatesLte2ccAnchorFrom1ccNr() {
        val ca = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.NR_5G_NSA,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA,
            rawCellBandwidthsKHz = listOf(20_000, 15_000, 100_000),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3"),
            registeredNrBands = listOf("n41")
        )
        assertNotNull(ca.lteCa)
        assertNull(ca.nrCa)
        assertEquals("B3+B3", CarrierAggregationDecoder.formatBandComboCompact(ca.lteCa!!.bandLabels))
        assertEquals("20MHz+15MHz", CarrierAggregationDecoder.formatBandwidthChain(ca.lteCa!!.bandwidthsKHz))
    }

    @Test
    fun formatsFractionalAndStandardBandwidths() {
        assertEquals("1.4 MHz", CarrierAggregationDecoder.formatBandwidthMHz(1_400))
        assertEquals("20 MHz", CarrierAggregationDecoder.formatBandwidthMHz(20_000))
        assertEquals("20MHz+1.4MHz", CarrierAggregationDecoder.formatBandwidthChain(listOf(20_000, 1_400)))
        assertNull(CarrierAggregationDecoder.formatBandwidthChain(listOf(20_000)))
    }
}
