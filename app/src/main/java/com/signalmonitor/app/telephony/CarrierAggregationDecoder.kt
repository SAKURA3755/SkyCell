package com.signalmonitor.app.telephony

import android.telephony.TelephonyDisplayInfo
import com.signalmonitor.app.model.CarrierAggregationInfo
import com.signalmonitor.app.model.CarrierAggregationType
import com.signalmonitor.app.model.RadioGeneration
import java.util.Locale

/**
 * Pure non-root / non-Shizuku Carrier Aggregation (LTE-A, LTE-A Pro, 5G-A, EN-DC) resolver
 * combining official Android public signals:
 * - TelephonyDisplayInfo override network type
 * - ServiceState.getCellBandwidths() per-carrier kHz array
 * - Registered CellInfo / reported band labels
 */
object CarrierAggregationDecoder {

    /**
     * Resolves [CarrierAggregationInfo] from official public Telephony signals.
     */
    fun resolve(
        generation: RadioGeneration,
        overrideNetworkType: Int?,
        rawCellBandwidthsKHz: List<Int>,
        fallbackLteBandwidthKHz: Int?,
        registeredLteBands: List<String>,
        registeredNrBands: List<String>
    ): CarrierAggregationInfo {
        if (generation == RadioGeneration.NO_SERVICE) {
            return CarrierAggregationInfo(
                type = CarrierAggregationType.NONE,
                isActive = false,
                carrierCount = 0
            )
        }

        // Filter out invalid/sentinel bandwidths (valid 3GPP LTE/NR carrier widths: 1.4 MHz .. 400 MHz)
        val validBandwidths = rawCellBandwidthsKHz.filter { it in 1_000..400_000 }
        val effectiveBandwidths = when {
            validBandwidths.isNotEmpty() -> validBandwidths
            fallbackLteBandwidthKHz != null && fallbackLteBandwidthKHz in 1_000..100_000 ->
                listOf(fallbackLteBandwidthKHz)
            else -> emptyList()
        }
        val totalBwKHz = effectiveBandwidths.sum()
        val bwCount = effectiveBandwidths.size

        val isOverrideNrAdvanced = overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED
        val isOverrideNrNsa = overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA
        val isOverrideLtePro = overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO
        val isOverrideLteCa = overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA

        val hasNr = generation == RadioGeneration.NR_5G_A ||
            generation == RadioGeneration.NR_5G_SA ||
            generation == RadioGeneration.NR_5G_NSA ||
            registeredNrBands.isNotEmpty()

        val hasLte = generation == RadioGeneration.LTE_4G ||
            generation == RadioGeneration.LTE_4G_PLUS ||
            generation == RadioGeneration.NR_5G_NSA ||
            registeredLteBands.isNotEmpty()

        val type = when {
            // 5G-A / NR-CA: system explicitly reports NR_ADVANCED, or SA multi-CC NR / >100MHz aggregated NR
            isOverrideNrAdvanced ||
                generation == RadioGeneration.NR_5G_A ||
                (generation == RadioGeneration.NR_5G_SA && (bwCount >= 2 || totalBwKHz > 100_000 || registeredNrBands.size >= 2)) ->
                CarrierAggregationType.NR_5G_A

            // 5G NSA (EN-DC: LTE anchor + NR carrier)
            isOverrideNrNsa || generation == RadioGeneration.NR_5G_NSA ->
                CarrierAggregationType.NR_NSA_ENDC

            // LTE-A Pro (4.5G: system override or 3CC+ LTE aggregation)
            !hasNr && (isOverrideLtePro || (hasLte && (bwCount >= 3 || registeredLteBands.size >= 3))) ->
                CarrierAggregationType.LTE_A_PRO

            // LTE-A (4G+: system override, 2CC+ LTE bandwidths, >20MHz total LTE BW, or 2+ registered LTE cells)
            !hasNr && (
                isOverrideLteCa ||
                    generation == RadioGeneration.LTE_4G_PLUS ||
                    (hasLte && (bwCount >= 2 || registeredLteBands.size >= 2 || totalBwKHz > 20_000))
                ) ->
                CarrierAggregationType.LTE_A

            else -> CarrierAggregationType.SINGLE_CARRIER
        }

        val isActive = type != CarrierAggregationType.SINGLE_CARRIER && type != CarrierAggregationType.NONE

        val bandCombo = when (type) {
            CarrierAggregationType.NR_NSA_ENDC -> (registeredLteBands + registeredNrBands).take(5)
            CarrierAggregationType.NR_5G_A -> registeredNrBands.ifEmpty { registeredLteBands }.take(5)
            else -> (registeredNrBands + registeredLteBands).take(5)
        }

        val minExpectedCc = when (type) {
            CarrierAggregationType.NR_NSA_ENDC,
            CarrierAggregationType.LTE_A,
            CarrierAggregationType.LTE_A_PRO -> 2
            CarrierAggregationType.NONE -> 0
            else -> 1
        }
        val carrierCount = maxOf(bwCount, bandCombo.size, minExpectedCc)

        return CarrierAggregationInfo(
            type = type,
            isActive = isActive,
            carrierCount = carrierCount,
            bandwidthsKHz = effectiveBandwidths,
            totalBandwidthKHz = totalBwKHz,
            bandComboLabels = bandCombo
        )
    }

    /**
     * Upgrades [RadioGeneration] when ServiceState.cellBandwidths proves active 5G-A or 4G+ CA
     * even if the carrier's DisplayInfo override lagged behind.
     */
    fun refineGeneration(
        baseGeneration: RadioGeneration,
        caInfo: CarrierAggregationInfo
    ): RadioGeneration = when {
        baseGeneration == RadioGeneration.NR_5G_SA && caInfo.type == CarrierAggregationType.NR_5G_A ->
            RadioGeneration.NR_5G_A
        baseGeneration == RadioGeneration.LTE_4G &&
            (caInfo.type == CarrierAggregationType.LTE_A || caInfo.type == CarrierAggregationType.LTE_A_PRO) ->
            RadioGeneration.LTE_4G_PLUS
        else -> baseGeneration
    }

    fun formatBandwidthMHz(bandwidthKHz: Int): String {
        if (bandwidthKHz <= 0) return "--"
        return if (bandwidthKHz % 1000 == 0) {
            "${bandwidthKHz / 1000} MHz"
        } else {
            String.format(Locale.US, "%.1f MHz", bandwidthKHz / 1000.0)
        }
    }

    fun formatBandwidthCompact(bandwidthKHz: Int): String {
        if (bandwidthKHz <= 0) return "--"
        return if (bandwidthKHz % 1000 == 0) {
            "${bandwidthKHz / 1000}"
        } else {
            String.format(Locale.US, "%.1f", bandwidthKHz / 1000.0)
        }
    }

    /**
     * Formats per-carrier bandwidths + sum (e.g. "100 + 60 = 160 MHz" or "20 MHz").
     */
    fun formatBandwidthSummary(caInfo: CarrierAggregationInfo): String? {
        if (caInfo.bandwidthsKHz.isEmpty()) return null
        if (caInfo.bandwidthsKHz.size == 1) {
            return formatBandwidthMHz(caInfo.bandwidthsKHz.first())
        }
        val parts = caInfo.bandwidthsKHz.joinToString(" + ") { formatBandwidthCompact(it) }
        val total = formatBandwidthMHz(caInfo.totalBandwidthKHz)
        return "$parts = $total"
    }

    fun formatBandCombo(bandLabels: List<String>): String? {
        if (bandLabels.isEmpty()) return null
        return bandLabels.joinToString(" + ")
    }
}
