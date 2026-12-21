package com.signalmonitor.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.TrafficStats
import android.os.Build
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.signalmonitor.app.model.LteCellParams
import com.signalmonitor.app.model.NeighborCellInfo
import com.signalmonitor.app.model.NrCellParams
import com.signalmonitor.app.model.RadioGeneration
import com.signalmonitor.app.model.SimSignalSnapshot
import com.signalmonitor.app.model.TrafficSpeed
import com.signalmonitor.app.telephony.BandDecoder
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.coroutines.resume

/**
 * Reads dual-SIM 4G LTE and 5G NR band & RF metrics via Android's SubscriptionManager,
 * subscription-scoped TelephonyManager, API 31+ TelephonyDisplayInfo callbacks, and TrafficStats.
 */
class TelephonySignalRepository(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private val subscriptionManager =
        context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
    private val executor = Executors.newSingleThreadExecutor()

    private val historyBySlot = mutableMapOf(
        0 to ArrayDeque<Int>(),
        1 to ArrayDeque<Int>()
    )

    // Tracks API 31+ override network type (5G-A, 5G NSA, LTE CA) per subscriptionId
    private val overrideNetworkTypeBySubId = ConcurrentHashMap<Int, Int>()
    private val registeredDisplayCallbacks = ConcurrentHashMap<Int, Any>()

    // Mobile traffic byte deltas for real-time cellular speed display
    private var lastMobileRxBytes: Long = -1L
    private var lastMobileTxBytes: Long = -1L
    private var lastTrafficTimeMs: Long = 0L

    fun hasRequiredPermissions(): Boolean {
        val phoneState = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val fineLocation = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return phoneState && fineLocation
    }

    /**
     * Computes instantaneous cellular mobile data download/upload speed (bytes/sec).
     */
    fun readMobileTrafficSpeed(): TrafficSpeed {
        val now = System.currentTimeMillis()
        val rx = TrafficStats.getMobileRxBytes()
        val tx = TrafficStats.getMobileTxBytes()
        if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) {
            return TrafficSpeed()
        }
        val elapsedMs = now - lastTrafficTimeMs
        val speed = if (lastMobileRxBytes >= 0L && elapsedMs > 200L) {
            val rxDelta = (rx - lastMobileRxBytes).coerceAtLeast(0L)
            val txDelta = (tx - lastMobileTxBytes).coerceAtLeast(0L)
            TrafficSpeed(
                downloadBytesPerSec = (rxDelta * 1000L) / elapsedMs,
                uploadBytesPerSec = (txDelta * 1000L) / elapsedMs
            )
        } else {
            TrafficSpeed()
        }
        lastMobileRxBytes = rx
        lastMobileTxBytes = tx
        lastTrafficTimeMs = now
        return speed
    }

    fun release() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            registeredDisplayCallbacks.forEach { (subId, cb) ->
                try {
                    val subTm = telephonyManager.createForSubscriptionId(subId)
                    subTm.unregisterTelephonyCallback(cb as TelephonyCallback)
                } catch (_: Exception) {
                }
            }
            registeredDisplayCallbacks.clear()
        }
    }

    @SuppressLint("MissingPermission")
    private fun ensureDisplayInfoCallback(subId: Int, subTm: TelephonyManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (registeredDisplayCallbacks.containsKey(subId)) return
        try {
            val callback = object : TelephonyCallback(), TelephonyCallback.DisplayInfoListener {
                override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                    overrideNetworkTypeBySubId[subId] = telephonyDisplayInfo.overrideNetworkType
                }
            }
            subTm.registerTelephonyCallback(executor, callback)
            registeredDisplayCallbacks[subId] = callback
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun readDualSimSnapshots(): Pair<SimSignalSnapshot, SimSignalSnapshot> {
        if (!hasRequiredPermissions()) {
            return emptySlot(0) to emptySlot(1)
        }

        val activeSubs: List<SubscriptionInfo> = try {
            subscriptionManager.activeSubscriptionInfoList.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }

        val defaultDataSubId = SubscriptionManager.getDefaultDataSubscriptionId()
        val defaultVoiceSubId = SubscriptionManager.getDefaultVoiceSubscriptionId()

        val slot0Sub = activeSubs.firstOrNull { it.simSlotIndex == 0 }
        val slot1Sub = activeSubs.firstOrNull { it.simSlotIndex == 1 }

        val sim1 = if (slot0Sub != null) {
            buildSnapshotForSubscription(
                sub = slot0Sub,
                slotIndex = 0,
                isDefaultData = slot0Sub.subscriptionId == defaultDataSubId,
                isDefaultVoice = slot0Sub.subscriptionId == defaultVoiceSubId
            )
        } else {
            emptySlot(0)
        }

        val sim2 = if (slot1Sub != null) {
            buildSnapshotForSubscription(
                sub = slot1Sub,
                slotIndex = 1,
                isDefaultData = slot1Sub.subscriptionId == defaultDataSubId,
                isDefaultVoice = slot1Sub.subscriptionId == defaultVoiceSubId
            )
        } else {
            emptySlot(1)
        }

        return sim1 to sim2
    }

    @SuppressLint("MissingPermission")
    private suspend fun buildSnapshotForSubscription(
        sub: SubscriptionInfo,
        slotIndex: Int,
        isDefaultData: Boolean,
        isDefaultVoice: Boolean
    ): SimSignalSnapshot {
        val subTm = telephonyManager.createForSubscriptionId(sub.subscriptionId)
        ensureDisplayInfoCallback(sub.subscriptionId, subTm)
        val rawCells = fetchFreshCellInfo(subTm)
        val signalStrength = subTm.signalStrength

        val subMcc = sub.mccString
        val subMnc = sub.mncString
        val plmn = if (!subMcc.isNullOrBlank() && !subMnc.isNullOrBlank()) {
            "$subMcc-$subMnc"
        } else {
            val op = subTm.networkOperator
            if (op != null && op.length >= 5) "${op.substring(0, 3)}-${op.substring(3)}" else "--"
        }

        val rawName = when {
            !sub.displayName.isNullOrBlank() -> sub.displayName.toString()
            !sub.carrierName.isNullOrBlank() -> sub.carrierName.toString()
            !subTm.networkOperatorName.isNullOrBlank() -> subTm.networkOperatorName
            else -> ""
        }
        val carrierName = when {
            rawName.isNotBlank() && !rawName.all { it.isDigit() || it == '-' } -> rawName
            else -> BandDecoder.lookupOperatorName(plmn) ?: rawName.ifBlank { "SIM ${slotIndex + 1}" }
        }

        val subNrStrength = signalStrength
            ?.getCellSignalStrengths(CellSignalStrengthNr::class.java)
            ?.firstOrNull()
        val subLteStrength = signalStrength
            ?.getCellSignalStrengths(CellSignalStrengthLte::class.java)
            ?.firstOrNull()

        val nrCells = rawCells.filterIsInstance<CellInfoNr>()
        val lteCells = rawCells.filterIsInstance<CellInfoLte>()

        val matchedNrCell = pickBestNrCell(nrCells, subMcc, subMnc, subNrStrength)
        val matchedLteCell = pickBestLteCell(lteCells, subMcc, subMnc, subLteStrength)

        val nrParams = matchedNrCell?.let { parseNrCell(it) }
            ?: subNrStrength?.let { buildNrFallbackFromStrength(it, plmn) }
        val lteParams = matchedLteCell?.let { parseLteCell(it) }
            ?: subLteStrength?.let { buildLteFallbackFromStrength(it, plmn) }

        val isLteCa = (lteParams?.bandwidthKHz ?: 0) > 20000 ||
            lteCells.count {
                it.isRegistered && matchesPlmn(it.cellIdentity.mccString, it.cellIdentity.mncString, subMcc, subMnc)
            } > 1

        val generation = resolveRadioGeneration(
            subId = sub.subscriptionId,
            subTm = subTm,
            hasNr = nrParams != null,
            hasLte = lteParams != null,
            nrRegistered = matchedNrCell?.isRegistered == true,
            lteRegistered = matchedLteCell?.isRegistered == true,
            isLteCa = isLteCa
        )

        val primaryRsrp = when (generation) {
            RadioGeneration.NR_5G_A, RadioGeneration.NR_5G_SA, RadioGeneration.NR_5G_NSA ->
                nrParams?.ssRsrpDbm ?: lteParams?.rsrpDbm
            RadioGeneration.LTE_4G_PLUS, RadioGeneration.LTE_4G ->
                lteParams?.rsrpDbm ?: nrParams?.ssRsrpDbm
            else -> nrParams?.ssRsrpDbm ?: lteParams?.rsrpDbm
        }

        val level = signalStrength?.level ?: when (BandDecoder.classifyRsrp(primaryRsrp)) {
            com.signalmonitor.app.model.SignalQuality.EXCELLENT -> 4
            com.signalmonitor.app.model.SignalQuality.GOOD -> 3
            com.signalmonitor.app.model.SignalQuality.FAIR -> 2
            com.signalmonitor.app.model.SignalQuality.POOR -> 1
            else -> 0
        }

        if (primaryRsrp != null && primaryRsrp != Int.MAX_VALUE) {
            appendHistory(slotIndex, primaryRsrp)
        }

        val neighbors = buildNeighbors(
            nrCells = nrCells,
            lteCells = lteCells,
            servingNr = matchedNrCell,
            servingLte = matchedLteCell
        )

        return SimSignalSnapshot(
            slotIndex = slotIndex,
            subscriptionId = sub.subscriptionId,
            isInserted = true,
            carrierName = carrierName,
            plmn = plmn,
            isDefaultDataSim = isDefaultData,
            isDefaultVoiceSim = isDefaultVoice,
            isRoaming = subTm.isNetworkRoaming,
            generation = generation,
            signalLevel = level.coerceIn(0, 4),
            primaryRsrpDbm = primaryRsrp,
            quality = BandDecoder.classifyRsrp(primaryRsrp),
            nrParams = nrParams,
            lteParams = lteParams,
            neighborCells = neighbors,
            rsrpHistory = historyBySlot[slotIndex]?.toList().orEmpty(),
            lastUpdatedMillis = System.currentTimeMillis()
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchFreshCellInfo(subTm: TelephonyManager): List<CellInfo> {
        return suspendCancellableCoroutine { cont ->
            try {
                subTm.requestCellInfoUpdate(
                    executor,
                    object : TelephonyManager.CellInfoCallback() {
                        override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                            if (cont.isActive) {
                                cont.resume(cellInfo)
                            }
                        }

                        override fun onError(errorCode: Int, detail: Throwable?) {
                            if (cont.isActive) {
                                cont.resume(safeAllCellInfo(subTm))
                            }
                        }
                    }
                )
            } catch (_: Exception) {
                if (cont.isActive) {
                    cont.resume(safeAllCellInfo(subTm))
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeAllCellInfo(subTm: TelephonyManager): List<CellInfo> {
        return try {
            subTm.allCellInfo.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun pickBestNrCell(
        cells: List<CellInfoNr>,
        mcc: String?,
        mnc: String?,
        subStrength: CellSignalStrengthNr?
    ): CellInfoNr? {
        if (cells.isEmpty()) return null
        val registered = cells.filter { it.isRegistered }
        val targetRsrp = subStrength?.ssRsrp?.takeIf { isValidSignalValue(it) }

        val byPlmn = registered.filter {
            val id = it.cellIdentity as CellIdentityNr
            matchesPlmn(id.mccString, id.mncString, mcc, mnc)
        }
        if (byPlmn.isNotEmpty()) {
            return pickClosestByRsrp(byPlmn, targetRsrp) {
                (it.cellSignalStrength as CellSignalStrengthNr).ssRsrp
            }
        }

        val anyPlmnMatch = cells.filter {
            val id = it.cellIdentity as CellIdentityNr
            matchesPlmn(id.mccString, id.mncString, mcc, mnc)
        }
        if (anyPlmnMatch.isNotEmpty()) {
            return pickClosestByRsrp(anyPlmnMatch, targetRsrp) {
                (it.cellSignalStrength as CellSignalStrengthNr).ssRsrp
            }
        }

        if (targetRsrp != null) {
            return pickClosestByRsrp(registered.ifEmpty { cells }, targetRsrp) {
                (it.cellSignalStrength as CellSignalStrengthNr).ssRsrp
            }
        }
        return null
    }

    private fun pickBestLteCell(
        cells: List<CellInfoLte>,
        mcc: String?,
        mnc: String?,
        subStrength: CellSignalStrengthLte?
    ): CellInfoLte? {
        if (cells.isEmpty()) return null
        val registered = cells.filter { it.isRegistered }
        val targetRsrp = subStrength?.rsrp?.takeIf { isValidSignalValue(it) }

        val byPlmn = registered.filter {
            val id = it.cellIdentity
            matchesPlmn(id.mccString, id.mncString, mcc, mnc)
        }
        if (byPlmn.isNotEmpty()) {
            return pickClosestByRsrp(byPlmn, targetRsrp) { it.cellSignalStrength.rsrp }
        }

        val anyPlmnMatch = cells.filter {
            val id = it.cellIdentity
            matchesPlmn(id.mccString, id.mncString, mcc, mnc)
        }
        if (anyPlmnMatch.isNotEmpty()) {
            return pickClosestByRsrp(anyPlmnMatch, targetRsrp) { it.cellSignalStrength.rsrp }
        }

        if (targetRsrp != null) {
            return pickClosestByRsrp(registered.ifEmpty { cells }, targetRsrp) {
                it.cellSignalStrength.rsrp
            }
        }
        return null
    }

    private fun <T> pickClosestByRsrp(
        candidates: List<T>,
        targetRsrp: Int?,
        rsrpSelector: (T) -> Int
    ): T? {
        if (candidates.isEmpty()) return null
        if (targetRsrp == null) return candidates.first()
        return candidates.minByOrNull { item ->
            val v = rsrpSelector(item)
            if (isValidSignalValue(v)) kotlin.math.abs(v - targetRsrp) else Int.MAX_VALUE
        }
    }

    private fun matchesPlmn(
        cellMcc: String?,
        cellMnc: String?,
        subMcc: String?,
        subMnc: String?
    ): Boolean {
        if (cellMcc.isNullOrBlank() || subMcc.isNullOrBlank()) return false
        if (cellMcc != subMcc) return false
        if (cellMnc.isNullOrBlank() || subMnc.isNullOrBlank()) return true
        return cellMnc.toIntOrNull() == subMnc.toIntOrNull() || cellMnc == subMnc
    }

    private fun parseNrCell(cell: CellInfoNr): NrCellParams {
        val id = cell.cellIdentity as CellIdentityNr
        val sig = cell.cellSignalStrength as CellSignalStrengthNr

        val reportedBands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            id.bands.toList().filter { it > 0 }
        } else {
            emptyList()
        }
        val nrArfcn = id.nrarfcn.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
        val band = BandDecoder.decodeNrBand(nrArfcn, reportedBands)
        val nci = id.nci.takeIf { it != CellInfo.UNAVAILABLE_LONG && it >= 0L }
        val plmn = if (!id.mccString.isNullOrBlank() && !id.mncString.isNullOrBlank()) {
            "${id.mccString}-${id.mncString}"
        } else null

        return NrCellParams(
            band = band,
            reportedBands = reportedBands,
            nrArfcn = nrArfcn,
            frequencyMHz = nrArfcn?.let { BandDecoder.nrArfcnToFreqMHz(it) },
            pci = id.pci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
            tac = id.tac.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
            nci = nci,
            gNodeBId = nci?.let { it shr 14 },
            cellIdInGnb = nci?.let { it and 0x3FFFL },
            ssRsrpDbm = sig.ssRsrp.takeIf { isValidSignalValue(it) },
            ssRsrqDb = sig.ssRsrq.takeIf { isValidSignalValue(it) },
            ssSinrDb = sig.ssSinr.takeIf { isValidSignalValue(it) },
            csiRsrpDbm = sig.csiRsrp.takeIf { isValidSignalValue(it) },
            csiRsrqDb = sig.csiRsrq.takeIf { isValidSignalValue(it) },
            csiSinrDb = sig.csiSinr.takeIf { isValidSignalValue(it) },
            plmn = plmn,
            isRegistered = cell.isRegistered
        )
    }

    private fun parseLteCell(cell: CellInfoLte): LteCellParams {
        val id = cell.cellIdentity
        val sig = cell.cellSignalStrength

        val reportedBands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            id.bands.toList().filter { it > 0 }
        } else {
            emptyList()
        }
        val earfcn = id.earfcn.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
        val band = BandDecoder.decodeLteBand(earfcn, reportedBands)
        val ci = id.ci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
        val plmn = if (!id.mccString.isNullOrBlank() && !id.mncString.isNullOrBlank()) {
            "${id.mccString}-${id.mncString}"
        } else null

        return LteCellParams(
            band = band,
            reportedBands = reportedBands,
            earfcn = earfcn,
            downlinkFreqMHz = earfcn?.let { BandDecoder.lteEarfcnToFreqMHz(it) },
            bandwidthKHz = id.bandwidth.takeIf { it != CellInfo.UNAVAILABLE && it > 0 },
            pci = id.pci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
            tac = id.tac.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
            ci = ci,
            eNodeBId = ci?.let { it shr 8 },
            sectorId = ci?.let { it and 0xFF },
            rsrpDbm = sig.rsrp.takeIf { isValidSignalValue(it) },
            rsrqDb = sig.rsrq.takeIf { isValidSignalValue(it) },
            rssnrDb = sig.rssnr.takeIf { isValidSignalValue(it) },
            rssiDbm = sig.rssi.takeIf { isValidSignalValue(it) },
            cqi = sig.cqi.takeIf { it != CellInfo.UNAVAILABLE && it in 0..15 },
            timingAdvance = sig.timingAdvance.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
            plmn = plmn,
            isRegistered = cell.isRegistered
        )
    }

    private fun buildNrFallbackFromStrength(
        sig: CellSignalStrengthNr,
        plmn: String
    ): NrCellParams = NrCellParams(
        band = null,
        ssRsrpDbm = sig.ssRsrp.takeIf { isValidSignalValue(it) },
        ssRsrqDb = sig.ssRsrq.takeIf { isValidSignalValue(it) },
        ssSinrDb = sig.ssSinr.takeIf { isValidSignalValue(it) },
        csiRsrpDbm = sig.csiRsrp.takeIf { isValidSignalValue(it) },
        csiRsrqDb = sig.csiRsrq.takeIf { isValidSignalValue(it) },
        csiSinrDb = sig.csiSinr.takeIf { isValidSignalValue(it) },
        plmn = plmn,
        isRegistered = true
    )

    private fun buildLteFallbackFromStrength(
        sig: CellSignalStrengthLte,
        plmn: String
    ): LteCellParams = LteCellParams(
        band = null,
        rsrpDbm = sig.rsrp.takeIf { isValidSignalValue(it) },
        rsrqDb = sig.rsrq.takeIf { isValidSignalValue(it) },
        rssnrDb = sig.rssnr.takeIf { isValidSignalValue(it) },
        rssiDbm = sig.rssi.takeIf { isValidSignalValue(it) },
        cqi = sig.cqi.takeIf { it != CellInfo.UNAVAILABLE && it in 0..15 },
        timingAdvance = sig.timingAdvance.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
        plmn = plmn,
        isRegistered = true
    )

    @SuppressLint("MissingPermission")
    private fun resolveRadioGeneration(
        subId: Int,
        subTm: TelephonyManager,
        hasNr: Boolean,
        hasLte: Boolean,
        nrRegistered: Boolean,
        lteRegistered: Boolean,
        isLteCa: Boolean
    ): RadioGeneration {
        val overrideType = overrideNetworkTypeBySubId[subId]
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && overrideType != null) {
            when (overrideType) {
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED ->
                    return RadioGeneration.NR_5G_A
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ->
                    return RadioGeneration.NR_5G_NSA
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA,
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO ->
                    if (!hasNr) return RadioGeneration.LTE_4G_PLUS
            }
        }

        val networkType = try {
            subTm.dataNetworkType
        } catch (_: Exception) {
            TelephonyManager.NETWORK_TYPE_UNKNOWN
        }

        return when {
            networkType == TelephonyManager.NETWORK_TYPE_NR -> {
                if (lteRegistered && !nrRegistered) RadioGeneration.NR_5G_NSA else RadioGeneration.NR_5G_SA
            }
            hasNr && hasLte -> RadioGeneration.NR_5G_NSA
            hasNr -> RadioGeneration.NR_5G_SA
            networkType == TelephonyManager.NETWORK_TYPE_LTE -> {
                if (isLteCa) RadioGeneration.LTE_4G_PLUS else RadioGeneration.LTE_4G
            }
            hasLte -> RadioGeneration.LTE_4G
            networkType == TelephonyManager.NETWORK_TYPE_UNKNOWN -> RadioGeneration.NO_SERVICE
            else -> RadioGeneration.OTHER
        }
    }

    private fun buildNeighbors(
        nrCells: List<CellInfoNr>,
        lteCells: List<CellInfoLte>,
        servingNr: CellInfoNr?,
        servingLte: CellInfoLte?
    ): List<NeighborCellInfo> {
        val list = mutableListOf<NeighborCellInfo>()
        nrCells.filter { it !== servingNr && !it.isRegistered }.forEach { cell ->
            val id = cell.cellIdentity as CellIdentityNr
            val sig = cell.cellSignalStrength as CellSignalStrengthNr
            val arfcn = id.nrarfcn.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            val reportedBands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                id.bands.toList().filter { it > 0 }
            } else emptyList()
            val bandName = BandDecoder.decodeNrBand(arfcn, reportedBands)?.bandName ?: "NR"
            list += NeighborCellInfo(
                is5g = true,
                bandLabel = bandName,
                arfcn = arfcn,
                pci = id.pci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
                rsrpDbm = sig.ssRsrp.takeIf { isValidSignalValue(it) },
                rsrqDb = sig.ssRsrq.takeIf { isValidSignalValue(it) }
            )
        }
        lteCells.filter { it !== servingLte && !it.isRegistered }.forEach { cell ->
            val id = cell.cellIdentity
            val sig = cell.cellSignalStrength
            val earfcn = id.earfcn.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            val reportedBands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                id.bands.toList().filter { it > 0 }
            } else emptyList()
            val bandName = BandDecoder.decodeLteBand(earfcn, reportedBands)?.bandName ?: "LTE"
            list += NeighborCellInfo(
                is5g = false,
                bandLabel = bandName,
                arfcn = earfcn,
                pci = id.pci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
                rsrpDbm = sig.rsrp.takeIf { isValidSignalValue(it) },
                rsrqDb = sig.rsrq.takeIf { isValidSignalValue(it) }
            )
        }
        // Sort strongest signal first, keep top 10
        return list.sortedByDescending { it.rsrpDbm ?: Int.MIN_VALUE }.take(10)
    }

    private fun isValidSignalValue(value: Int): Boolean {
        return value != CellInfo.UNAVAILABLE && value != Int.MAX_VALUE && value != Int.MIN_VALUE
    }

    private fun appendHistory(slotIndex: Int, rsrp: Int) {
        val queue = historyBySlot.getOrPut(slotIndex) { ArrayDeque() }
        queue.addLast(rsrp)
        while (queue.size > 30) {
            queue.removeFirst()
        }
    }

    private fun emptySlot(slotIndex: Int): SimSignalSnapshot = SimSignalSnapshot(
        slotIndex = slotIndex,
        isInserted = false,
        carrierName = "未插卡",
        generation = RadioGeneration.NO_SERVICE,
        rsrpHistory = historyBySlot[slotIndex]?.toList().orEmpty()
    )
}
