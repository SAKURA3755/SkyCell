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
import android.telephony.ServiceState
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.signalmonitor.app.model.ImsiStatus
import com.signalmonitor.app.model.LteCellParams
import com.signalmonitor.app.model.NeighborCellInfo
import com.signalmonitor.app.model.NrCellParams
import com.signalmonitor.app.model.RadioGeneration
import com.signalmonitor.app.model.SimIdentityInfo
import com.signalmonitor.app.model.SimSignalSnapshot
import com.signalmonitor.app.model.TrafficSpeed
import com.signalmonitor.app.telephony.BandDecoder
import com.signalmonitor.app.telephony.CarrierAggregationDecoder
import com.signalmonitor.app.telephony.SimIdentityDecoder
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.coroutines.resume

/**
 * Reads dual-SIM 4G LTE and 5G NR band & RF metrics via Android's SubscriptionManager,
 * subscription-scoped TelephonyManager, API 31+ TelephonyDisplayInfo & ServiceState callbacks
 * (for non-root LTE-A / 5G-A carrier aggregation bandwidths), and TrafficStats.
 */
class TelephonySignalRepository(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private val subscriptionManager =
        context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
    private val executor = Executors.newFixedThreadPool(2)

    private val historyBySlot = ConcurrentHashMap<Int, ArrayDeque<Int>>().apply {
        put(0, ArrayDeque())
        put(1, ArrayDeque())
    }

    private val overrideNetworkTypeBySubId = ConcurrentHashMap<Int, Int>()
    private val cellBandwidthsBySubId = ConcurrentHashMap<Int, List<Int>>()
    private val registeredDisplayCallbacks = ConcurrentHashMap<Int, Any>()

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

    fun hasPhoneNumbersPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_PHONE_NUMBERS
        ) == PackageManager.PERMISSION_GRANTED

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
        cellBandwidthsBySubId.clear()
    }

    @SuppressLint("MissingPermission")
    private fun ensureDisplayInfoCallback(subId: Int, subTm: TelephonyManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (registeredDisplayCallbacks.containsKey(subId)) return
        try {
            val callback = object : TelephonyCallback(),
                TelephonyCallback.DisplayInfoListener,
                TelephonyCallback.ServiceStateListener {
                override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                    overrideNetworkTypeBySubId[subId] = telephonyDisplayInfo.overrideNetworkType
                }

                override fun onServiceStateChanged(serviceState: ServiceState) {
                    val bws = runCatching { serviceState.cellBandwidths.toList() }.getOrDefault(emptyList())
                    cellBandwidthsBySubId[subId] = bws
                }
            }
            subTm.registerTelephonyCallback(executor, callback)
            registeredDisplayCallbacks[subId] = callback
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun readDualSimSnapshots(): Pair<SimSignalSnapshot, SimSignalSnapshot> = coroutineScope {
        if (!hasRequiredPermissions()) {
            return@coroutineScope emptySlot(0) to emptySlot(1)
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

        // Query both SIM slots in parallel so a sluggish secondary modem never stalls SIM 1
        val sim1Deferred = async {
            if (slot0Sub != null) {
                buildSnapshotForSubscription(
                    sub = slot0Sub,
                    slotIndex = 0,
                    isDefaultData = slot0Sub.subscriptionId == defaultDataSubId,
                    isDefaultVoice = slot0Sub.subscriptionId == defaultVoiceSubId
                )
            } else {
                emptySlot(0)
            }
        }

        val sim2Deferred = async {
            if (slot1Sub != null) {
                buildSnapshotForSubscription(
                    sub = slot1Sub,
                    slotIndex = 1,
                    isDefaultData = slot1Sub.subscriptionId == defaultDataSubId,
                    isDefaultVoice = slot1Sub.subscriptionId == defaultVoiceSubId
                )
            } else {
                emptySlot(1)
            }
        }

        sim1Deferred.await() to sim2Deferred.await()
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
        val rawCells = fetchFreshCellInfoWithTimeout(subTm)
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

        val registeredLteBands = buildList {
            val seenCells = HashSet<Pair<Int?, Int?>>()
            lteParams?.band?.bandName?.let {
                add(it)
                seenCells.add(lteParams.pci to lteParams.earfcn)
            }
            lteCells
                .filter {
                    it !== matchedLteCell &&
                        it.isRegistered &&
                        matchesPlmn(it.cellIdentity.mccString, it.cellIdentity.mncString, subMcc, subMnc)
                }
                .forEach { cell ->
                    val earfcn = cell.cellIdentity.earfcn.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
                    val pci = cell.cellIdentity.pci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
                    if (seenCells.add(pci to earfcn)) {
                        val bands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            cell.cellIdentity.bands.toList().filter { it > 0 }
                        } else emptyList()
                        BandDecoder.decodeLteBand(earfcn, bands)?.bandName?.let(::add)
                    }
                }
        }

        val registeredNrBands = buildList {
            val seenCells = HashSet<Pair<Int?, Int?>>()
            nrParams?.band?.bandName?.let {
                add(it)
                seenCells.add(nrParams.pci to nrParams.nrArfcn)
            }
            nrCells
                .filter {
                    val id = it.cellIdentity as CellIdentityNr
                    it !== matchedNrCell &&
                        it.isRegistered &&
                        matchesPlmn(id.mccString, id.mncString, subMcc, subMnc)
                }
                .forEach { cell ->
                    val id = cell.cellIdentity as CellIdentityNr
                    val arfcn = id.nrarfcn.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
                    val pci = id.pci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
                    if (seenCells.add(pci to arfcn)) {
                        val bands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            id.bands.toList().filter { it > 0 }
                        } else emptyList()
                        BandDecoder.decodeNrBand(arfcn, bands)?.bandName?.let(::add)
                    }
                }
        }

        val liveServiceState = runCatching { subTm.serviceState }.getOrNull()
        val effectiveRawBandwidths = if (liveServiceState != null) {
            val liveBws = runCatching { liveServiceState.cellBandwidths.toList() }.getOrDefault(emptyList())
            cellBandwidthsBySubId[sub.subscriptionId] = liveBws
            liveBws
        } else {
            cellBandwidthsBySubId[sub.subscriptionId].orEmpty()
        }

        val isLteCa = (lteParams?.bandwidthKHz ?: 0) > 20000 ||
            registeredLteBands.size > 1 ||
            effectiveRawBandwidths.count { it > 0 } > 1

        val baseGeneration = resolveRadioGeneration(
            subId = sub.subscriptionId,
            subTm = subTm,
            hasNr = nrParams != null,
            hasActiveNr = matchedNrCell?.isRegistered == true || subNrStrength != null,
            hasLte = lteParams != null,
            nrRegistered = matchedNrCell?.isRegistered == true,
            lteRegistered = matchedLteCell?.isRegistered == true,
            isLteCa = isLteCa
        )

        val carrierAggregation = CarrierAggregationDecoder.resolve(
            generation = baseGeneration,
            overrideNetworkType = overrideNetworkTypeBySubId[sub.subscriptionId],
            rawCellBandwidthsKHz = effectiveRawBandwidths,
            fallbackLteBandwidthKHz = lteParams?.bandwidthKHz,
            registeredLteBands = registeredLteBands,
            registeredNrBands = registeredNrBands
        )
        val generation = CarrierAggregationDecoder.refineGeneration(baseGeneration, carrierAggregation)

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
            servingLte = matchedLteCell,
            subMcc = subMcc,
            subMnc = subMnc
        )

        val simIdentity = readSimIdentity(sub, subTm)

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
            simIdentity = simIdentity,
            carrierAggregation = carrierAggregation,
            nrParams = nrParams,
            lteParams = lteParams,
            neighborCells = neighbors,
            rsrpHistory = synchronized(historyBySlot) {
                historyBySlot[slotIndex]?.toList().orEmpty()
            },
            lastUpdatedMillis = System.currentTimeMillis()
        )
    }

    /**
     * Multi-source SIM Phone Number (MSISDN) & IMSI / HPLMN extraction:
     * - Phone number tries API 33+ SubscriptionManager.getPhoneNumber, SubscriptionInfo.number,
     *   and per-subscription TelephonyManager.line1Number.
     * - Full 15-digit IMSI is attempted via TelephonyManager.subscriberId; when blocked on
     *   Android 10+ for non-privileged apps, falls back cleanly to SIM HPLMN (MCC+MNC) via simOperator.
     */
    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission", "HardwareIds")
    private fun readSimIdentity(sub: SubscriptionInfo, subTm: TelephonyManager): SimIdentityInfo {
        val hasPhoneNumPerm = hasPhoneNumbersPermission()

        val rawCandidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching { subscriptionManager.getPhoneNumber(sub.subscriptionId) }
                    .getOrNull()
                    ?.let(::add)
            }
            runCatching { sub.number }.getOrNull()?.let(::add)
            runCatching { subTm.line1Number }.getOrNull()?.let(::add)
        }
        val sanitizedNumber = rawCandidates.firstNotNullOfOrNull { SimIdentityDecoder.sanitizePhoneNumber(it) }
        val formattedNumber = sanitizedNumber?.let { SimIdentityDecoder.formatPhoneNumber(it) }

        val fullImsi = runCatching { subTm.subscriberId }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.length in 14..16 && it.all(Char::isDigit) }

        val simOperator = runCatching { subTm.simOperator }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.length in 5..6 && it.all(Char::isDigit) }
            ?: if (!sub.mccString.isNullOrBlank() && !sub.mncString.isNullOrBlank()) {
                "${sub.mccString}${sub.mncString}".filter(Char::isDigit).takeIf { it.length in 5..6 }
            } else {
                null
            }

        val imsiStatus = when {
            fullImsi != null -> ImsiStatus.FULL
            simOperator != null -> ImsiStatus.PREFIX_ONLY
            else -> ImsiStatus.UNAVAILABLE
        }
        val homePlmn = SimIdentityDecoder.parseHomePlmn(simOperator ?: fullImsi)
        val imsiPrefix = simOperator ?: SimIdentityDecoder.extractImsiPrefix(fullImsi)

        val simOpName = runCatching { subTm.simOperatorName }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.all { c -> c.isDigit() || c == '-' } }
            ?: BandDecoder.lookupOperatorName(homePlmn)

        val countryIso = runCatching { subTm.simCountryIso }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.uppercase()
            ?: sub.countryIso?.trim()?.takeIf { it.isNotBlank() }?.uppercase()

        return SimIdentityInfo(
            phoneNumber = sanitizedNumber,
            formattedPhoneNumber = formattedNumber,
            imsi = fullImsi,
            imsiPrefix = imsiPrefix,
            imsiStatus = imsiStatus,
            homePlmn = homePlmn,
            homeOperatorName = simOpName,
            simCountryIso = countryIso,
            hasPhoneNumberPermission = hasPhoneNumPerm
        )
    }

    /**
     * Guards [TelephonyManager.requestCellInfoUpdate] with a 1.8s timeout so OEM modems that
     * drop callbacks on idle/roaming slots never freeze polling permanently.
     */
    @SuppressLint("MissingPermission")
    private suspend fun fetchFreshCellInfoWithTimeout(subTm: TelephonyManager): List<CellInfo> {
        val fresh = withTimeoutOrNull(1800L) {
            suspendCancellableCoroutine<List<CellInfo>> { cont ->
                try {
                    subTm.requestCellInfoUpdate(
                        executor,
                        object : TelephonyManager.CellInfoCallback() {
                            override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                                if (cont.isActive) cont.resume(cellInfo)
                            }

                            override fun onError(errorCode: Int, detail: Throwable?) {
                                if (cont.isActive) cont.resume(safeAllCellInfo(subTm))
                            }
                        }
                    )
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(safeAllCellInfo(subTm))
                }
            }
        }
        return fresh ?: safeAllCellInfo(subTm)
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
        hasActiveNr: Boolean,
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
                    if (!nrRegistered) return RadioGeneration.LTE_4G_PLUS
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
            hasActiveNr && hasLte -> RadioGeneration.NR_5G_NSA
            hasActiveNr -> RadioGeneration.NR_5G_SA
            networkType == TelephonyManager.NETWORK_TYPE_LTE -> {
                if (isLteCa) RadioGeneration.LTE_4G_PLUS else RadioGeneration.LTE_4G
            }
            hasNr && hasLte -> RadioGeneration.NR_5G_NSA
            hasNr -> RadioGeneration.NR_5G_SA
            hasLte -> RadioGeneration.LTE_4G
            networkType == TelephonyManager.NETWORK_TYPE_UNKNOWN -> RadioGeneration.NO_SERVICE
            else -> RadioGeneration.OTHER
        }
    }

    private fun buildNeighbors(
        nrCells: List<CellInfoNr>,
        lteCells: List<CellInfoLte>,
        servingNr: CellInfoNr?,
        servingLte: CellInfoLte?,
        subMcc: String?,
        subMnc: String?
    ): List<NeighborCellInfo> {
        val list = mutableListOf<NeighborCellInfo>()
        nrCells.filter { cell ->
            if (cell === servingNr || cell.isRegistered) return@filter false
            val id = cell.cellIdentity as CellIdentityNr
            // Keep if PLMN is blank (common for neighbor reports) or matches this SIM's PLMN
            id.mccString.isNullOrBlank() || matchesPlmn(id.mccString, id.mncString, subMcc, subMnc)
        }.forEach { cell ->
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
        lteCells.filter { cell ->
            if (cell === servingLte || cell.isRegistered) return@filter false
            val id = cell.cellIdentity
            id.mccString.isNullOrBlank() || matchesPlmn(id.mccString, id.mncString, subMcc, subMnc)
        }.forEach { cell ->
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
        return list.sortedByDescending { it.rsrpDbm ?: Int.MIN_VALUE }.take(10)
    }

    private fun isValidSignalValue(value: Int): Boolean {
        return value != CellInfo.UNAVAILABLE && value != Int.MAX_VALUE && value != Int.MIN_VALUE
    }

    private fun appendHistory(slotIndex: Int, rsrp: Int) {
        synchronized(historyBySlot) {
            val queue = historyBySlot.getOrPut(slotIndex) { ArrayDeque() }
            queue.addLast(rsrp)
            while (queue.size > 30) {
                queue.removeFirst()
            }
        }
    }

    private fun emptySlot(slotIndex: Int): SimSignalSnapshot = SimSignalSnapshot(
        slotIndex = slotIndex,
        isInserted = false,
        carrierName = "",
        generation = RadioGeneration.NO_SERVICE,
        rsrpHistory = synchronized(historyBySlot) {
            historyBySlot[slotIndex]?.toList().orEmpty()
        }
    )
}
