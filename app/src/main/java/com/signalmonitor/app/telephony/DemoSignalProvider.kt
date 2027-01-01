package com.signalmonitor.app.telephony

import com.signalmonitor.app.model.CarrierAggregationInfo
import com.signalmonitor.app.model.CarrierAggregationType
import com.signalmonitor.app.model.ImsiStatus
import com.signalmonitor.app.model.LayerCarrierAggregation
import com.signalmonitor.app.model.LteCellParams
import com.signalmonitor.app.model.NeighborCellInfo
import com.signalmonitor.app.model.NrCellParams
import com.signalmonitor.app.model.RadioGeneration
import com.signalmonitor.app.model.SimIdentityInfo
import com.signalmonitor.app.model.SimSignalSnapshot
import kotlin.random.Random

/**
 * Generates realistic dual-SIM 5G-A / 5G NSA + 4G LTE-A snapshots for demo/preview mode
 * (useful on emulators or devices without dual SIM / location permissions).
 */
class DemoSignalProvider {
    private val sim1History = ArrayDeque<Int>().apply {
        addAll(listOf(-84, -83, -85, -82, -81, -83, -84, -82, -80, -81, -83, -82))
    }
    private val sim2History = ArrayDeque<Int>().apply {
        addAll(listOf(-96, -95, -97, -94, -95, -98, -96, -94, -95, -93, -95, -96))
    }

    fun nextSnapshots(): Pair<SimSignalSnapshot, SimSignalSnapshot> {
        val now = System.currentTimeMillis()

        // SIM 1: 5G-A (NR-CA 2CC: n78+n78, 100MHz+100MHz) + 1CC LTE B3 fallback
        val sim1Rsrp = (-85..-78).random()
        val sim1Rsrq = (-11..-8).random()
        val sim1Sinr = (16..24).random()
        appendHistory(sim1History, sim1Rsrp)

        val nrArfcn1 = 633984 // ~3509.76 MHz, n78
        val nrBand1 = BandDecoder.decodeNrBand(nrArfcn1, listOf(78))
        val lteEarfcn1 = 1850 // 1870.0 MHz, B3
        val lteBand1 = BandDecoder.decodeLteBand(lteEarfcn1, listOf(3))

        val sim1 = SimSignalSnapshot(
            slotIndex = 0,
            subscriptionId = 1,
            isInserted = true,
            carrierName = "中国电信 (演示)",
            plmn = "460-11",
            isDefaultDataSim = true,
            isDefaultVoiceSim = true,
            isRoaming = false,
            generation = RadioGeneration.NR_5G_A,
            signalLevel = 4,
            primaryRsrpDbm = sim1Rsrp,
            quality = BandDecoder.classifyRsrp(sim1Rsrp),
            simIdentity = SimIdentityInfo(
                phoneNumber = "+8618901086628",
                formattedPhoneNumber = SimIdentityDecoder.formatPhoneNumber("+8618901086628"),
                imsi = "460110482910537",
                imsiPrefix = "46011",
                imsiStatus = ImsiStatus.FULL,
                homePlmn = "460-11",
                homeOperatorName = "中国电信",
                simCountryIso = "CN",
                hasPhoneNumberPermission = true
            ),
            carrierAggregation = CarrierAggregationInfo(
                type = CarrierAggregationType.NR_5G_A,
                isActive = true,
                carrierCount = 2,
                bandwidthsKHz = listOf(100_000, 100_000),
                totalBandwidthKHz = 200_000,
                bandComboLabels = listOf("n78", "n78"),
                lteCa = null,
                nrCa = LayerCarrierAggregation(
                    carrierCount = 2,
                    bandLabels = listOf("n78", "n78"),
                    bandwidthsKHz = listOf(100_000, 100_000)
                )
            ),
            nrParams = NrCellParams(
                band = nrBand1,
                reportedBands = listOf(78),
                nrArfcn = nrArfcn1,
                frequencyMHz = BandDecoder.nrArfcnToFreqMHz(nrArfcn1),
                pci = 312,
                tac = 41208,
                nci = 28521267342L,
                gNodeBId = 28521267342L shr 14,
                cellIdInGnb = 28521267342L and 0x3FFFL,
                ssRsrpDbm = sim1Rsrp,
                ssRsrqDb = sim1Rsrq,
                ssSinrDb = sim1Sinr,
                csiRsrpDbm = sim1Rsrp + 2,
                csiRsrqDb = sim1Rsrq + 1,
                csiSinrDb = sim1Sinr + 1,
                plmn = "460-11",
                isRegistered = true
            ),
            lteParams = LteCellParams(
                band = lteBand1,
                reportedBands = listOf(3),
                earfcn = lteEarfcn1,
                downlinkFreqMHz = BandDecoder.lteEarfcnToFreqMHz(lteEarfcn1),
                bandwidthKHz = 20000,
                pci = 128,
                tac = 41208,
                ci = 126543211,
                eNodeBId = 126543211 shr 8,
                sectorId = 126543211 and 0xFF,
                rsrpDbm = sim1Rsrp - 6,
                rsrqDb = -10,
                rssnrDb = 15,
                rssiDbm = -63,
                cqi = 13,
                timingAdvance = 4,
                plmn = "460-11",
                isRegistered = false
            ),
            neighborCells = listOf(
                NeighborCellInfo(true, "n78", 633984, 315, sim1Rsrp - 9, -12),
                NeighborCellInfo(true, "n1", 427500, 144, sim1Rsrp - 13, -11),
                NeighborCellInfo(false, "B1", 100, 204, -93, -12)
            ),
            rsrpHistory = sim1History.toList(),
            lastUpdatedMillis = now
        )

        // SIM 2: 5G NSA with 4G LTE-A 2CC anchor (B3+B3, 20MHz+15MHz) + 1CC 5G NR n41 (no NR CA shown)
        val sim2LteRsrp = (-98..-91).random()
        val sim2NrRsrp = (-95..-88).random()
        val sim2Sinr = (8..15).random()
        appendHistory(sim2History, sim2NrRsrp)

        val lteEarfcn2 = 1300 // 1815.0 MHz, B3
        val lteBand2 = BandDecoder.decodeLteBand(lteEarfcn2, listOf(3))
        val nrArfcn2 = 504990 // 2524.95 MHz, n41
        val nrBand2 = BandDecoder.decodeNrBand(nrArfcn2, listOf(41))

        val sim2 = SimSignalSnapshot(
            slotIndex = 1,
            subscriptionId = 2,
            isInserted = true,
            carrierName = "中国移动 (演示)",
            plmn = "460-00",
            isDefaultDataSim = false,
            isDefaultVoiceSim = false,
            isRoaming = false,
            generation = RadioGeneration.NR_5G_NSA,
            signalLevel = 3,
            primaryRsrpDbm = sim2NrRsrp,
            quality = BandDecoder.classifyRsrp(sim2NrRsrp),
            simIdentity = SimIdentityInfo(
                phoneNumber = "+8613800138000",
                formattedPhoneNumber = SimIdentityDecoder.formatPhoneNumber("+8613800138000"),
                imsi = "460008391042615",
                imsiPrefix = "46000",
                imsiStatus = ImsiStatus.FULL,
                homePlmn = "460-00",
                homeOperatorName = "中国移动",
                simCountryIso = "CN",
                hasPhoneNumberPermission = true
            ),
            carrierAggregation = CarrierAggregationInfo(
                type = CarrierAggregationType.NR_NSA_ENDC,
                isActive = true,
                carrierCount = 2,
                bandwidthsKHz = listOf(20_000, 15_000, 100_000),
                totalBandwidthKHz = 135_000,
                bandComboLabels = listOf("B3", "B3"),
                lteCa = LayerCarrierAggregation(
                    carrierCount = 2,
                    bandLabels = listOf("B3", "B3"),
                    bandwidthsKHz = listOf(20_000, 15_000)
                ),
                nrCa = null
            ),
            nrParams = NrCellParams(
                band = nrBand2,
                reportedBands = listOf(41),
                nrArfcn = nrArfcn2,
                frequencyMHz = BandDecoder.nrArfcnToFreqMHz(nrArfcn2),
                pci = 504,
                tac = 22891,
                nci = 19248192011L,
                gNodeBId = 19248192011L shr 14,
                cellIdInGnb = 19248192011L and 0x3FFFL,
                ssRsrpDbm = sim2NrRsrp,
                ssRsrqDb = (-13..-10).random(),
                ssSinrDb = sim2Sinr,
                csiRsrpDbm = sim2NrRsrp + 1,
                csiRsrqDb = -11,
                csiSinrDb = sim2Sinr + Random.nextInt(0, 2),
                plmn = "460-00",
                isRegistered = true
            ),
            lteParams = LteCellParams(
                band = lteBand2,
                reportedBands = listOf(3),
                earfcn = lteEarfcn2,
                downlinkFreqMHz = BandDecoder.lteEarfcnToFreqMHz(lteEarfcn2),
                bandwidthKHz = 20000,
                pci = 247,
                tac = 22891,
                ci = 98451203,
                eNodeBId = 98451203 shr 8,
                sectorId = 98451203 and 0xFF,
                rsrpDbm = sim2LteRsrp,
                rsrqDb = (-12..-9).random(),
                rssnrDb = (9..14).random(),
                rssiDbm = -72,
                cqi = 11,
                timingAdvance = 7,
                plmn = "460-00",
                isRegistered = true
            ),
            neighborCells = listOf(
                NeighborCellInfo(true, "n28", 155600, 88, -89, -10),
                NeighborCellInfo(false, "B39", 38400, 119, -99, -13),
                NeighborCellInfo(false, "B8", 3625, 42, -91, -11)
            ),
            rsrpHistory = sim2History.toList(),
            lastUpdatedMillis = now
        )

        return sim1 to sim2
    }

    private fun appendHistory(queue: ArrayDeque<Int>, value: Int) {
        queue.addLast(value)
        while (queue.size > 30) {
            queue.removeFirst()
        }
    }
}
