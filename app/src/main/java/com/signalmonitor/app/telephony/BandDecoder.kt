package com.signalmonitor.app.telephony

import com.signalmonitor.app.model.BandInfo
import com.signalmonitor.app.model.SignalQuality
import com.signalmonitor.app.model.SimSignalSnapshot
import kotlin.math.roundToInt

/**
 * Decodes 4G LTE (3GPP TS 36.101) and 5G NR (3GPP TS 38.101 / TS 38.104) bands,
 * channel numbers (EARFCN / NR-ARFCN), center frequencies, PLMN names, traffic speeds,
 * and formats copyable RF diagnostic reports.
 */
object BandDecoder {

    private data class LteBandSpec(
        val band: Int,
        val duplexMode: String,
        val fDlLowMHz: Double,
        val nOffsDl: Int,
        val range: IntRange,
        val commonName: String
    )

    private data class NrBandSpec(
        val band: Int,
        val duplexMode: String,
        val arfcnRange: IntRange,
        val commonName: String
    )

    private val lteBands = listOf(
        LteBandSpec(1, "FDD", 2110.0, 0, 0..599, "2100 MHz"),
        LteBandSpec(2, "FDD", 1930.0, 600, 600..1199, "1900 MHz PCS"),
        LteBandSpec(3, "FDD", 1805.0, 1200, 1200..1949, "1800 MHz"),
        LteBandSpec(4, "FDD", 2110.0, 1950, 1950..2399, "1700/2100 AWS"),
        LteBandSpec(5, "FDD", 869.0, 2400, 2400..2649, "850 MHz"),
        LteBandSpec(7, "FDD", 2620.0, 2750, 2750..3449, "2600 MHz"),
        LteBandSpec(8, "FDD", 925.0, 3450, 3450..3799, "900 MHz"),
        LteBandSpec(11, "FDD", 1475.9, 4750, 4750..4949, "1500 MHz"),
        LteBandSpec(12, "FDD", 729.0, 5010, 5010..5179, "700 MHz"),
        LteBandSpec(13, "FDD", 746.0, 5180, 5180..5279, "700 MHz"),
        LteBandSpec(17, "FDD", 734.0, 5730, 5730..5849, "700 MHz"),
        LteBandSpec(18, "FDD", 860.0, 5850, 5850..5999, "850 MHz"),
        LteBandSpec(19, "FDD", 875.0, 6000, 6000..6149, "850 MHz"),
        LteBandSpec(20, "FDD", 791.0, 6150, 6150..6449, "800 MHz DD"),
        LteBandSpec(21, "FDD", 1495.9, 6450, 6450..6599, "1500 MHz"),
        LteBandSpec(25, "FDD", 1930.0, 8040, 8040..8689, "1900 MHz"),
        LteBandSpec(26, "FDD", 859.0, 8690, 8690..9039, "850 MHz"),
        LteBandSpec(28, "FDD", 758.0, 9210, 9210..9659, "700 MHz APT"),
        LteBandSpec(34, "TDD", 2010.0, 36200, 36200..36349, "2000 MHz"),
        LteBandSpec(38, "TDD", 2570.0, 37750, 37750..38249, "2600 MHz"),
        LteBandSpec(39, "TDD", 1880.0, 38250, 38250..38649, "1900 MHz"),
        LteBandSpec(40, "TDD", 2300.0, 38650, 38650..39649, "2300 MHz"),
        LteBandSpec(41, "TDD", 2496.0, 39650, 39650..41589, "2500/2600 MHz"),
        LteBandSpec(42, "TDD", 3400.0, 41590, 41590..43589, "3500 MHz"),
        LteBandSpec(43, "TDD", 3600.0, 43590, 43590..45589, "3700 MHz"),
        LteBandSpec(66, "FDD", 2110.0, 66436, 66436..67335, "AWS-3"),
        LteBandSpec(71, "FDD", 617.0, 68586, 68586..68935, "600 MHz")
    )

    private val nrBands = listOf(
        NrBandSpec(1, "FDD", 422000..434000, "2100 MHz"),
        NrBandSpec(2, "FDD", 386000..398000, "1900 MHz"),
        NrBandSpec(3, "FDD", 361000..376000, "1800 MHz"),
        NrBandSpec(5, "FDD", 173800..178800, "850 MHz"),
        NrBandSpec(7, "FDD", 524000..538000, "2600 MHz"),
        NrBandSpec(8, "FDD", 185000..192000, "900 MHz"),
        NrBandSpec(20, "FDD", 158200..164200, "800 MHz"),
        NrBandSpec(28, "FDD", 151600..160600, "700 MHz"),
        NrBandSpec(38, "TDD", 514000..524000, "2600 MHz"),
        NrBandSpec(40, "TDD", 460000..480000, "2300 MHz"),
        NrBandSpec(41, "TDD", 499200..537999, "2600 MHz"),
        NrBandSpec(66, "FDD", 422000..440000, "AWS-3"),
        NrBandSpec(71, "FDD", 123400..130400, "600 MHz"),
        NrBandSpec(78, "TDD", 620000..653333, "3500 MHz C-Band"),
        NrBandSpec(77, "TDD", 620000..680000, "3700 MHz C-Band"),
        NrBandSpec(79, "TDD", 693334..733333, "4900 MHz"),
        NrBandSpec(257, "TDD mmWave", 2054166..2104165, "28 GHz"),
        NrBandSpec(258, "TDD mmWave", 2016667..2070832, "26 GHz"),
        NrBandSpec(260, "TDD mmWave", 2229166..2279165, "39 GHz"),
        NrBandSpec(261, "TDD mmWave", 2070833..2084999, "28 GHz")
    )

    private val knownPlmnOperators = mapOf(
        "460-00" to "中国移动",
        "460-02" to "中国移动",
        "460-04" to "中国移动",
        "460-07" to "中国移动",
        "460-08" to "中国移动",
        "460-01" to "中国联通",
        "460-06" to "中国联通",
        "460-09" to "中国联通",
        "460-03" to "中国电信",
        "460-05" to "中国电信",
        "460-11" to "中国电信",
        "460-15" to "中国广电",
        "440-10" to "NTT docomo",
        "440-11" to "Rakuten Mobile",
        "440-20" to "SoftBank",
        "440-50" to "au (KDDI)",
        "440-51" to "au (KDDI)",
        "440-52" to "au (KDDI)",
        "440-53" to "au (KDDI)"
    )

    /**
     * Resolves a human-friendly operator name from PLMN when the SIM display name is numeric or blank.
     */
    fun lookupOperatorName(plmn: String?): String? {
        if (plmn.isNullOrBlank()) return null
        return knownPlmnOperators[plmn]
    }

    /**
     * Computes 4G LTE downlink frequency in MHz from EARFCN.
     */
    fun lteEarfcnToFreqMHz(earfcn: Int): Double? {
        if (earfcn < 0) return null
        val spec = lteBands.firstOrNull { earfcn in it.range } ?: return null
        return ((spec.fDlLowMHz + 0.1 * (earfcn - spec.nOffsDl)) * 10.0).roundToInt() / 10.0
    }

    /**
     * Resolves 4G LTE [BandInfo] from reported Android bands and/or EARFCN.
     */
    fun decodeLteBand(earfcn: Int?, reportedBands: List<Int> = emptyList()): BandInfo? {
        val freq = earfcn?.let { lteEarfcnToFreqMHz(it) }
        val fromReported = reportedBands.firstOrNull()?.let { bandNum ->
            val spec = lteBands.firstOrNull { it.band == bandNum }
            BandInfo(
                bandNumber = bandNum,
                bandName = "B$bandNum",
                duplexMode = spec?.duplexMode ?: "LTE",
                frequencyMHz = freq,
                commonName = spec?.commonName ?: "Band $bandNum"
            )
        }
        if (fromReported != null) return fromReported

        val spec = earfcn?.let { ch -> lteBands.firstOrNull { ch in it.range } } ?: return null
        return BandInfo(
            bandNumber = spec.band,
            bandName = "B${spec.band}",
            duplexMode = spec.duplexMode,
            frequencyMHz = freq,
            commonName = spec.commonName
        )
    }

    /**
     * Computes 5G NR center frequency in MHz from NR-ARFCN using 3GPP TS 38.104 global frequency raster.
     */
    fun nrArfcnToFreqMHz(nrArfcn: Int): Double? {
        if (nrArfcn < 0 || nrArfcn > 3279165) return null
        val raw = when {
            nrArfcn <= 599999 -> nrArfcn * 0.005
            nrArfcn <= 2016666 -> 3000.0 + (nrArfcn - 600000) * 0.015
            else -> 24250.08 + (nrArfcn - 2016667) * 0.060
        }
        return (raw * 100.0).roundToInt() / 100.0
    }

    /**
     * Resolves 5G NR [BandInfo] from reported Android bands and/or NR-ARFCN.
     */
    fun decodeNrBand(nrArfcn: Int?, reportedBands: List<Int> = emptyList()): BandInfo? {
        val freq = nrArfcn?.let { nrArfcnToFreqMHz(it) }
        val fromReported = reportedBands.firstOrNull()?.let { bandNum ->
            val spec = nrBands.firstOrNull { it.band == bandNum }
            BandInfo(
                bandNumber = bandNum,
                bandName = "n$bandNum",
                duplexMode = spec?.duplexMode ?: "NR",
                frequencyMHz = freq,
                commonName = spec?.commonName ?: "n$bandNum"
            )
        }
        if (fromReported != null) return fromReported

        val spec = nrArfcn?.let { ch -> nrBands.firstOrNull { ch in it.arfcnRange } } ?: return null
        return BandInfo(
            bandNumber = spec.band,
            bandName = "n${spec.band}",
            duplexMode = spec.duplexMode,
            frequencyMHz = freq,
            commonName = spec.commonName
        )
    }

    /**
     * Formats frequency nicely in MHz or GHz (for mmWave).
     */
    fun formatFrequency(freqMHz: Double?): String {
        if (freqMHz == null) return "--"
        return if (freqMHz >= 10000.0) {
            String.format("%.2f GHz", freqMHz / 1000.0)
        } else {
            String.format("%.1f MHz", freqMHz)
        }
    }

    /**
     * Formats bytes per second into compact B/s, KB/s, or MB/s string.
     */
    fun formatSpeed(bytesPerSec: Long): String {
        val safe = bytesPerSec.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L -> String.format("%.2f MB/s", safe / (1024.0 * 1024.0))
            safe >= 1024L -> String.format("%.1f KB/s", safe / 1024.0)
            else -> "$safe B/s"
        }
    }

    /**
     * Formats estimated tower distance from LTE Timing Advance.
     */
    fun formatDistance(meters: Int?): String {
        if (meters == null || meters < 0) return "--"
        return if (meters >= 1000) {
            String.format("≈ %.2f km", meters / 1000.0)
        } else {
            "≈ $meters m"
        }
    }

    /**
     * Classifies 4G/5G RSRP (dBm) into human-readable quality tiers.
     */
    fun classifyRsrp(rsrpDbm: Int?): SignalQuality {
        if (rsrpDbm == null || rsrpDbm == Int.MAX_VALUE || rsrpDbm < -156 || rsrpDbm > -30) {
            return SignalQuality.UNKNOWN
        }
        return when {
            rsrpDbm >= -85 -> SignalQuality.EXCELLENT
            rsrpDbm >= -95 -> SignalQuality.GOOD
            rsrpDbm >= -105 -> SignalQuality.FAIR
            rsrpDbm >= -115 -> SignalQuality.POOR
            else -> SignalQuality.VERY_POOR
        }
    }

    /**
     * Maps RSRP (-130..-65 dBm) to a 0f..1f gauge progress ratio.
     */
    fun rsrpToProgress(rsrpDbm: Int?): Float {
        if (rsrpDbm == null || rsrpDbm == Int.MAX_VALUE) return 0f
        val clamped = rsrpDbm.coerceIn(-130, -65)
        return (clamped - (-130)).toFloat() / (-65 - (-130)).toFloat()
    }

    /**
     * Builds a clean, shareable plain-text RF diagnostic report for one SIM slot.
     */
    fun buildRfReport(sim: SimSignalSnapshot): String = buildString {
        appendLine("【信号监测诊断报告 · 卡 ${sim.slotIndex + 1}】")
        appendLine("运营商：${sim.carrierName} (PLMN ${sim.plmn})")
        appendLine("网络制式：${sim.generation.shortLabel} | 主 RSRP：${sim.primaryRsrpDbm?.let { "$it dBm" } ?: "--"} (${sim.quality.label})")
        sim.nrParams?.let { nr ->
            appendLine()
            appendLine("[5G NR 参数]")
            appendLine("频段：${nr.band?.let { "${it.bandName} (${it.duplexMode}, ${it.commonName})" } ?: "--"}")
            appendLine("NR-ARFCN：${nr.nrArfcn ?: "--"} | 频率：${formatFrequency(nr.frequencyMHz)}")
            appendLine("SS-RSRP：${nr.ssRsrpDbm ?: "--"} dBm | SS-RSRQ：${nr.ssRsrqDb ?: "--"} dB | SS-SINR：${nr.ssSinrDb ?: "--"} dB")
            appendLine("PCI：${nr.pci ?: "--"} | TAC：${nr.tac ?: "--"} | gNodeB：${nr.gNodeBId ?: "--"} | NCI：${nr.nci ?: "--"}")
        }
        sim.lteParams?.let { lte ->
            appendLine()
            appendLine("[4G LTE 参数]")
            appendLine("频段：${lte.band?.let { "${it.bandName} (${it.duplexMode}, ${it.commonName})" } ?: "--"} | 带宽：${lte.bandwidthMHzLabel}")
            appendLine("EARFCN：${lte.earfcn ?: "--"} | 下行频率：${formatFrequency(lte.downlinkFreqMHz)}")
            appendLine("RSRP：${lte.rsrpDbm ?: "--"} dBm | RSRQ：${lte.rsrqDb ?: "--"} dB | SINR：${lte.rssnrDb ?: "--"} dB | RSSI：${lte.rssiDbm ?: "--"} dBm")
            appendLine("PCI：${lte.pci ?: "--"} | TAC：${lte.tac ?: "--"} | eNodeB/扇区：${lte.eNodeBId ?: "--"}/${lte.sectorId ?: "--"} | TA：${lte.timingAdvance ?: "--"} (${formatDistance(lte.estimatedDistanceMeters)})")
        }
    }.trimEnd()
}
