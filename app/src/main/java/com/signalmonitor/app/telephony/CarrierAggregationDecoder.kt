package com.signalmonitor.app.telephony

import android.telephony.TelephonyDisplayInfo
import com.signalmonitor.app.model.CarrierAggregationInfo
import com.signalmonitor.app.model.CarrierAggregationType
import com.signalmonitor.app.model.LayerCarrierAggregation
import com.signalmonitor.app.model.RadioGeneration
import java.util.Locale

/**
 * Pure non-root / non-Shizuku Carrier Aggregation (LTE-A, LTE-A Pro, 5G-A, EN-DC) resolver
 * combining official Android public signals:
 * - TelephonyDisplayInfo override network type
 * - ServiceState.getCellBandwidths() per-carrier kHz array
 * - Registered CellInfo band labels
 *
 * Per-layer CA ([LayerCarrierAggregation]) is ONLY emitted when >= 2CC is confirmed;
 * 1CC or unrecognized states stay null so the UI hides CA completely.
 */
object CarrierAggregationDecoder {

    private val STANDARD_LTE_BANDWIDTHS_KHZ = setOf(
        1_400, 3_000, 5_000, 10_000, 15_000, 20_000
    )

    /**
     * Resolves [CarrierAggregationInfo] including per-layer [LayerCarrierAggregation] for
     * 4G LTE and 5G NR (>= 2CC only).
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

        // Valid 3GPP LTE/NR single-carrier bandwidth range: 1.4 MHz .. 400 MHz
        val validBandwidths = rawCellBandwidthsKHz.filter { it in 1_000..400_000 }

        val isOverrideNrNsa = overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA
        val isOverrideLtePro = overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO
        val isOverrideLteCa = overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA

        val isPureNr = generation == RadioGeneration.NR_5G_SA || generation == RadioGeneration.NR_5G_A
        val isNsa = generation == RadioGeneration.NR_5G_NSA || isOverrideNrNsa
        val isPureLte = !isPureNr && !isNsa && (
            generation == RadioGeneration.LTE_4G ||
                generation == RadioGeneration.LTE_4G_PLUS ||
                registeredLteBands.isNotEmpty()
            )

        val lteRawBandwidths: List<Int> = when {
            isPureLte -> expandSummedLteBandwidthIfStandard(validBandwidths, fallbackLteBandwidthKHz)
            // In 5G NSA (EN-DC), 3GPP LTE single carriers are strictly <= 20 MHz
            isNsa -> validBandwidths.filter { it <= 20_000 }
            else -> emptyList()
        }

        val nrRawBandwidths: List<Int> = when {
            isPureNr -> validBandwidths
            isNsa -> validBandwidths.filter { it > 20_000 }
            else -> emptyList()
        }

        // 4G LTE >= 2CC resolution
        val lteCaConfirmed = lteRawBandwidths.size >= 2 ||
            registeredLteBands.size >= 2 ||
            (isPureLte && (
                isOverrideLteCa ||
                    isOverrideLtePro ||
                    generation == RadioGeneration.LTE_4G_PLUS ||
                    lteRawBandwidths.sum() > 20_000
                ))

        val lteCa: LayerCarrierAggregation? = if (
            lteCaConfirmed && (registeredLteBands.isNotEmpty() || lteRawBandwidths.size >= 2)
        ) {
            val cc = maxOf(lteRawBandwidths.size, registeredLteBands.size, 2).coerceAtMost(5)
            LayerCarrierAggregation(
                carrierCount = cc,
                bandLabels = buildCarrierBandLabels(registeredLteBands, cc),
                bandwidthsKHz = if (lteRawBandwidths.size >= 2) lteRawBandwidths else emptyList()
            )
        } else {
            null
        }

        // 5G NR >= 2CC resolution (strictly requires >= 2 NR bandwidths or >= 2 registered NR cells
        // so 1CC or OEM-unreported 5G CA on devices like Xiaomi stays hidden)
        val nrCaConfirmed = nrRawBandwidths.size >= 2 || registeredNrBands.size >= 2
        val nrCa: LayerCarrierAggregation? = if (nrCaConfirmed) {
            val cc = maxOf(nrRawBandwidths.size, registeredNrBands.size, 2).coerceAtMost(5)
            LayerCarrierAggregation(
                carrierCount = cc,
                bandLabels = buildCarrierBandLabels(registeredNrBands, cc),
                bandwidthsKHz = if (nrRawBandwidths.size >= 2) nrRawBandwidths else emptyList()
            )
        } else {
            null
        }

        val type = when {
            nrCa != null -> CarrierAggregationType.NR_5G_A
            isNsa -> CarrierAggregationType.NR_NSA_ENDC
            lteCa != null && (lteCa.carrierCount >= 3 || isOverrideLtePro) ->
                CarrierAggregationType.LTE_A_PRO
            lteCa != null -> CarrierAggregationType.LTE_A
            else -> CarrierAggregationType.SINGLE_CARRIER
        }

        val effectiveBandwidths = when {
            validBandwidths.isNotEmpty() -> validBandwidths
            fallbackLteBandwidthKHz != null && fallbackLteBandwidthKHz in 1_000..100_000 ->
                listOf(fallbackLteBandwidthKHz)
            else -> emptyList()
        }

        val combinedBands = when {
            nrCa != null -> nrCa.bandLabels
            lteCa != null -> lteCa.bandLabels
            isNsa -> (registeredLteBands + registeredNrBands).take(5)
            else -> (registeredNrBands + registeredLteBands).take(5)
        }

        val carrierCount = when {
            nrCa != null -> nrCa.carrierCount
            lteCa != null -> lteCa.carrierCount
            isNsa -> maxOf(effectiveBandwidths.size, combinedBands.size, 2)
            else -> 1
        }

        return CarrierAggregationInfo(
            type = type,
            isActive = nrCa != null || lteCa != null,
            carrierCount = carrierCount,
            bandwidthsKHz = effectiveBandwidths,
            totalBandwidthKHz = effectiveBandwidths.sum(),
            bandComboLabels = combinedBands,
            lteCa = lteCa,
            nrCa = nrCa
        )
    }

    /**
     * Some Qualcomm LTE modems report a single summed bandwidth (> 20 MHz, e.g. [35000])
     * in ServiceState.cellBandwidths instead of [20000, 15000]. If PCell width and the
     * remainder are both standard 3GPP LTE carrier widths, split cleanly into [PCell, SCell].
     */
    private fun expandSummedLteBandwidthIfStandard(
        validBandwidths: List<Int>,
        pCellBandwidthKHz: Int?
    ): List<Int> {
        if (validBandwidths.size == 1 && validBandwidths[0] > 20_000 && pCellBandwidthKHz != null) {
            val remainder = validBandwidths[0] - pCellBandwidthKHz
            if (pCellBandwidthKHz in STANDARD_LTE_BANDWIDTHS_KHZ &&
                remainder in STANDARD_LTE_BANDWIDTHS_KHZ
            ) {
                return listOf(pCellBandwidthKHz, remainder)
            }
        }
        return validBandwidths
    }

    /**
     * Builds a carrier-length band list (e.g. ["B3"] with 2CC -> ["B3", "B3"];
     * ["B3", "B1"] with 2CC -> ["B3", "B1"]).
     */
    private fun buildCarrierBandLabels(
        observedBands: List<String>,
        carrierCount: Int
    ): List<String> {
        val primary = observedBands.firstOrNull() ?: return emptyList()
        if (observedBands.size >= carrierCount) {
            return observedBands.take(carrierCount)
        }
        return buildList(carrierCount) {
            addAll(observedBands)
            while (size < carrierCount) {
                add(primary)
            }
        }
    }

    /**
     * Upgrades [RadioGeneration] when multi-carrier LTE or NR CA is confirmed.
     */
    fun refineGeneration(
        baseGeneration: RadioGeneration,
        caInfo: CarrierAggregationInfo
    ): RadioGeneration = when {
        baseGeneration == RadioGeneration.NR_5G_SA && caInfo.nrCa != null ->
            RadioGeneration.NR_5G_A
        baseGeneration == RadioGeneration.LTE_4G && caInfo.lteCa != null ->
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
     * Formats compact per-carrier bandwidth chain for >= 2CC (e.g. "20MHz+15MHz", "100MHz+100MHz").
     * Returns null when fewer than 2 carriers are present.
     */
    fun formatBandwidthChain(bandwidthsKHz: List<Int>): String? {
        if (bandwidthsKHz.size < 2) return null
        return bandwidthsKHz.joinToString("+") { "${formatBandwidthCompact(it)}MHz" }
    }

    /**
     * Formats compact carrier band combination (e.g. "B3+B3", "B3+B1", "n78+n78").
     */
    fun formatBandComboCompact(bandLabels: List<String>): String? {
        if (bandLabels.size < 2) return null
        return bandLabels.joinToString("+")
    }

    /**
     * Formats per-carrier bandwidths + sum (e.g. "20 + 15 = 35 MHz" or "20 MHz").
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
