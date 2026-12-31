package com.signalmonitor.app.telephony

import android.telephony.TelephonyDisplayInfo
import com.signalmonitor.app.model.CarrierAggregationType
import com.signalmonitor.app.model.RadioGeneration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierAggregationDecoderTest {

    @Test
    fun detects5gAdvancedMultiCarrierAggregation() {
        val ca = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.NR_5G_SA,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED,
            rawCellBandwidthsKHz = listOf(100_000, 60_000),
            fallbackLteBandwidthKHz = null,
            registeredLteBands = emptyList(),
            registeredNrBands = listOf("n78")
        )
        assertEquals(CarrierAggregationType.NR_5G_A, ca.type)
        assertTrue(ca.isActive)
        assertEquals(2, ca.carrierCount)
        assertEquals("2CC", ca.ccLabel)
        assertEquals(160_000, ca.totalBandwidthKHz)
        assertEquals("100 + 60 = 160 MHz", CarrierAggregationDecoder.formatBandwidthSummary(ca))
        assertEquals(
            RadioGeneration.NR_5G_A,
            CarrierAggregationDecoder.refineGeneration(RadioGeneration.NR_5G_SA, ca)
        )
    }

    @Test
    fun detects5gAdvancedFromCellBandwidthsEvenWithoutOverride() {
        val ca = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.NR_5G_SA,
            overrideNetworkType = null,
            rawCellBandwidthsKHz = listOf(100_000, 100_000, 30_000),
            fallbackLteBandwidthKHz = null,
            registeredLteBands = emptyList(),
            registeredNrBands = listOf("n41")
        )
        assertEquals(CarrierAggregationType.NR_5G_A, ca.type)
        assertEquals(3, ca.carrierCount)
        assertEquals("3CC", ca.ccLabel)
        assertEquals("100 + 100 + 30 = 230 MHz", CarrierAggregationDecoder.formatBandwidthSummary(ca))
    }

    @Test
    fun detectsLteAAndLteAPro() {
        val lte2cc = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.LTE_4G,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA,
            rawCellBandwidthsKHz = listOf(20_000, 15_000),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3", "B1"),
            registeredNrBands = emptyList()
        )
        assertEquals(CarrierAggregationType.LTE_A, lte2cc.type)
        assertTrue(lte2cc.isActive)
        assertEquals("2CC", lte2cc.ccLabel)
        assertEquals("20 + 15 = 35 MHz", CarrierAggregationDecoder.formatBandwidthSummary(lte2cc))
        assertEquals("B3 + B1", CarrierAggregationDecoder.formatBandCombo(lte2cc.bandComboLabels))
        assertEquals(
            RadioGeneration.LTE_4G_PLUS,
            CarrierAggregationDecoder.refineGeneration(RadioGeneration.LTE_4G, lte2cc)
        )

        val lte3cc = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.LTE_4G,
            overrideNetworkType = null,
            rawCellBandwidthsKHz = listOf(20_000, 20_000, 10_000),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3"),
            registeredNrBands = emptyList()
        )
        assertEquals(CarrierAggregationType.LTE_A_PRO, lte3cc.type)
        assertEquals("3CC", lte3cc.ccLabel)
    }

    @Test
    fun detectsNsaEndcAndIdleSingleCarrier() {
        val endc = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.NR_5G_NSA,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA,
            rawCellBandwidthsKHz = listOf(20_000, 100_000),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B40"),
            registeredNrBands = listOf("n41")
        )
        assertEquals(CarrierAggregationType.NR_NSA_ENDC, endc.type)
        assertTrue(endc.isActive)
        assertEquals("B40 + n41", CarrierAggregationDecoder.formatBandCombo(endc.bandComboLabels))

        val idle = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.LTE_4G,
            overrideNetworkType = null,
            rawCellBandwidthsKHz = emptyList(),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3"),
            registeredNrBands = emptyList()
        )
        assertEquals(CarrierAggregationType.SINGLE_CARRIER, idle.type)
        assertFalse(idle.isActive)
        assertEquals("1CC", idle.ccLabel)
        assertEquals("20 MHz", CarrierAggregationDecoder.formatBandwidthSummary(idle))
    }

    @Test
    fun formatsFractionalAndStandardBandwidths() {
        assertEquals("1.4 MHz", CarrierAggregationDecoder.formatBandwidthMHz(1_400))
        assertEquals("20 MHz", CarrierAggregationDecoder.formatBandwidthMHz(20_000))
        assertEquals("100 MHz", CarrierAggregationDecoder.formatBandwidthMHz(100_000))
    }

    @Test
    fun lteCaOverrideGuaranteesAtLeastTwoCarriersWhenBandwidthsOmitted() {
        val ca = CarrierAggregationDecoder.resolve(
            generation = RadioGeneration.LTE_4G,
            overrideNetworkType = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA,
            rawCellBandwidthsKHz = emptyList(),
            fallbackLteBandwidthKHz = 20_000,
            registeredLteBands = listOf("B3"),
            registeredNrBands = emptyList()
        )
        assertEquals(CarrierAggregationType.LTE_A, ca.type)
        assertTrue(ca.isActive)
        assertEquals(2, ca.carrierCount)
        assertEquals("2CC", ca.ccLabel)
    }
}
