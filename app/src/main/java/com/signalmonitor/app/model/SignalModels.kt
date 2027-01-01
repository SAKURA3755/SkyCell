package com.signalmonitor.app.model

import androidx.compose.runtime.Immutable

/**
 * Signal quality classification derived from RSRP (4G LTE / 5G NR).
 */
enum class SignalQuality(val label: String) {
    EXCELLENT("极佳"),
    GOOD("良好"),
    FAIR("一般"),
    POOR("较弱"),
    VERY_POOR("极差"),
    UNKNOWN("未知")
}

/**
 * Radio access generation shown for a SIM or cell.
 */
enum class RadioGeneration(val shortLabel: String) {
    NR_5G_A("5G-A"),
    NR_5G_SA("5G SA"),
    NR_5G_NSA("5G NSA"),
    LTE_4G_PLUS("4G+"),
    LTE_4G("4G LTE"),
    OTHER("3G/2G"),
    NO_SERVICE("无服务")
}

/**
 * Decoded 3GPP frequency band metadata.
 */
@Immutable
data class BandInfo(
    val bandNumber: Int,
    val bandName: String,
    val duplexMode: String,
    val frequencyMHz: Double?,
    val commonName: String
)

/**
 * Real-time mobile cellular throughput sample (bytes per second).
 */
@Immutable
data class TrafficSpeed(
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L
)

/**
 * Detailed 4G LTE RF and cell identity parameters.
 */
@Immutable
data class LteCellParams(
    val band: BandInfo?,
    val reportedBands: List<Int> = emptyList(),
    val earfcn: Int? = null,
    val downlinkFreqMHz: Double? = null,
    val bandwidthKHz: Int? = null,
    val pci: Int? = null,
    val tac: Int? = null,
    val ci: Int? = null,
    val eNodeBId: Int? = null,
    val sectorId: Int? = null,
    val rsrpDbm: Int? = null,
    val rsrqDb: Int? = null,
    val rssnrDb: Int? = null,
    val rssiDbm: Int? = null,
    val cqi: Int? = null,
    val timingAdvance: Int? = null,
    val plmn: String? = null,
    val isRegistered: Boolean = true
) {
    val bandwidthMHzLabel: String
        get() = when {
            bandwidthKHz == null || bandwidthKHz <= 0 -> "--"
            bandwidthKHz % 1000 == 0 -> "${bandwidthKHz / 1000} MHz"
            else -> String.format("%.1f MHz", bandwidthKHz / 1000.0)
        }

    /**
     * Estimated distance to serving eNodeB based on 3GPP LTE Timing Advance (1 TA ≈ 78.12 m).
     */
    val estimatedDistanceMeters: Int?
        get() = timingAdvance?.takeIf { it in 0..1282 }?.let { (it * 78.12).toInt() }
}

/**
 * Detailed 5G NR RF and cell identity parameters.
 */
@Immutable
data class NrCellParams(
    val band: BandInfo?,
    val reportedBands: List<Int> = emptyList(),
    val nrArfcn: Int? = null,
    val frequencyMHz: Double? = null,
    val pci: Int? = null,
    val tac: Int? = null,
    val nci: Long? = null,
    val gNodeBId: Long? = null,
    val cellIdInGnb: Long? = null,
    val ssRsrpDbm: Int? = null,
    val ssRsrqDb: Int? = null,
    val ssSinrDb: Int? = null,
    val csiRsrpDbm: Int? = null,
    val csiRsrqDb: Int? = null,
    val csiSinrDb: Int? = null,
    val plmn: String? = null,
    val isRegistered: Boolean = true
)

/**
 * Lightweight neighboring cell summary (4G or 5G).
 */
@Immutable
data class NeighborCellInfo(
    val is5g: Boolean,
    val bandLabel: String,
    val arfcn: Int?,
    val pci: Int?,
    val rsrpDbm: Int?,
    val rsrqDb: Int?
)

/**
 * Availability tier of the SIM card's IMSI on the current Android version / privilege level.
 */
enum class ImsiStatus {
    FULL,        // Full 14-15 digit IMSI read from TelephonyManager.subscriberId
    PREFIX_ONLY, // Android 10+ blocks full subscriberId for non-privileged apps; HPLMN (MCC+MNC) identified
    UNAVAILABLE
}

/**
 * SIM card identity telemetry: phone number (MSISDN), IMSI / HPLMN prefix, home operator & country.
 */
@Immutable
data class SimIdentityInfo(
    val phoneNumber: String? = null,
    val formattedPhoneNumber: String? = null,
    val imsi: String? = null,
    val imsiPrefix: String? = null,
    val imsiStatus: ImsiStatus = ImsiStatus.UNAVAILABLE,
    val homePlmn: String? = null,
    val homeOperatorName: String? = null,
    val simCountryIso: String? = null,
    val hasPhoneNumberPermission: Boolean = true
)

/**
 * Carrier Aggregation (CA) / Dual-Connectivity state detected via official public Android APIs
 * (TelephonyDisplayInfo + ServiceState.cellBandwidths + registered CellInfo entries).
 */
enum class CarrierAggregationType {
    NR_5G_A,
    NR_NSA_ENDC,
    LTE_A_PRO,
    LTE_A,
    SINGLE_CARRIER,
    NONE
}

/**
 * Per-RAT (4G LTE or 5G NR) multi-carrier aggregation summary.
 * Only created when >= 2CC is confirmed; null for 1CC or unrecognized states.
 */
@Immutable
data class LayerCarrierAggregation(
    val carrierCount: Int,
    val bandLabels: List<String> = emptyList(),
    val bandwidthsKHz: List<Int> = emptyList()
) {
    val ccLabel: String
        get() = "${carrierCount}CC"

    val totalBandwidthKHz: Int
        get() = bandwidthsKHz.sum()
}

/**
 * Aggregated carrier bandwidths, CC count, and per-layer (LTE / NR) 2CC+ summaries.
 */
@Immutable
data class CarrierAggregationInfo(
    val type: CarrierAggregationType = CarrierAggregationType.NONE,
    val isActive: Boolean = false,
    val carrierCount: Int = 0,
    val bandwidthsKHz: List<Int> = emptyList(),
    val totalBandwidthKHz: Int = 0,
    val bandComboLabels: List<String> = emptyList(),
    val lteCa: LayerCarrierAggregation? = null,
    val nrCa: LayerCarrierAggregation? = null
) {
    val ccLabel: String
        get() = if (carrierCount > 0) "${carrierCount}CC" else "--"

    val hasMultiCarrier: Boolean
        get() = lteCa != null || nrCa != null
}

/**
 * Complete snapshot of one SIM slot (Slot 0 = SIM 1, Slot 1 = SIM 2).
 */
@Immutable
data class SimSignalSnapshot(
    val slotIndex: Int,
    val subscriptionId: Int = -1,
    val isInserted: Boolean = false,
    val carrierName: String = "未插卡",
    val plmn: String = "--",
    val isDefaultDataSim: Boolean = false,
    val isDefaultVoiceSim: Boolean = false,
    val isRoaming: Boolean = false,
    val generation: RadioGeneration = RadioGeneration.NO_SERVICE,
    val signalLevel: Int = 0, // 0..4
    val primaryRsrpDbm: Int? = null,
    val quality: SignalQuality = SignalQuality.UNKNOWN,
    val simIdentity: SimIdentityInfo = SimIdentityInfo(),
    val carrierAggregation: CarrierAggregationInfo = CarrierAggregationInfo(),
    val nrParams: NrCellParams? = null,
    val lteParams: LteCellParams? = null,
    val neighborCells: List<NeighborCellInfo> = emptyList(),
    val rsrpHistory: List<Int> = emptyList(),
    val lastUpdatedMillis: Long = System.currentTimeMillis()
) {
    val primaryBandShort: String?
        get() = when (generation) {
            RadioGeneration.NR_5G_A, RadioGeneration.NR_5G_SA, RadioGeneration.NR_5G_NSA ->
                nrParams?.band?.bandName ?: lteParams?.band?.bandName
            else -> lteParams?.band?.bandName ?: nrParams?.band?.bandName
        }
}
