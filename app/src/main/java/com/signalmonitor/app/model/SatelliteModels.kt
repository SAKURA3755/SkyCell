package com.signalmonitor.app.model

import androidx.compose.runtime.Immutable

/**
 * GNSS satellite constellations mapped to country/region, flag emoji, display name,
 * and standard prefix code (matching RINEX / GPSTest conventions).
 */
enum class SatelliteConstellation(
    val flag: String,
    val country: String,
    val displayName: String,
    val codePrefix: String
) {
    BEIDOU("🇨🇳", "中国", "北斗", "C"),
    GPS("🇺🇸", "美国", "GPS", "G"),
    GLONASS("🇷🇺", "俄罗斯", "格洛纳斯", "R"),
    GALILEO("🇪🇺", "欧盟", "伽利略", "E"),
    QZSS("🇯🇵", "日本", "准天顶", "J"),
    NAVIC("🇮🇳", "印度", "NavIC", "I"),
    SBAS("🌐", "国际", "SBAS 增强", "S"),
    UNKNOWN("🛰️", "未知", "其他卫星", "U");

    val fullTitle: String = "$flag $country · $displayName"
}

/**
 * Live GNSS location fix telemetry (coordinates, altitude, speed, TTFF).
 */
@Immutable
data class GnssFixLocation(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double? = null,
    val speedMetersPerSec: Float? = null,
    val accuracyMeters: Float? = null
) {
    val speedKmh: Float?
        get() = speedMetersPerSec?.takeIf { it >= 0f }?.let { it * 3.6f }
}

/**
 * Compass calibration quality reported by hardware magnetometer / rotation vector sensor.
 */
enum class CompassAccuracy {
    HIGH,
    MEDIUM,
    LOW,
    UNRELIABLE
}

/**
 * Single tracked GNSS satellite telemetry item.
 * [instanceIndex] disambiguates multi-signal / dual-frequency entries sharing the same SVID
 * so LazyColumn keys are guaranteed collision-free even with 60+ signals.
 */
@Immutable
data class SatelliteInfo(
    val svid: Int,
    val constellation: SatelliteConstellation,
    val cn0DbHz: Float,
    val elevationDegrees: Float, // 0..90 (90 = zenith, 0 = horizon)
    val azimuthDegrees: Float,   // 0..360 (0 = N, 90 = E, 180 = S, 270 = W)
    val usedInFix: Boolean,
    val hasEphemeris: Boolean = false,
    val hasAlmanac: Boolean = false,
    val carrierFrequencyMHz: Double? = null,
    val carrierBandLabel: String? = null,
    val instanceIndex: Int = 0
) {
    val shortId: String = "${constellation.codePrefix}${svid.toString().padStart(2, '0')}"

    val uniqueKey: String = "${constellation.ordinal}_${svid}_${carrierBandLabel.orEmpty()}_$instanceIndex"
}

/**
 * Per-country / constellation breakdown count for the top summary section.
 */
@Immutable
data class ConstellationGroupSummary(
    val constellation: SatelliteConstellation,
    val totalCount: Int,
    val usedCount: Int,
    val averageCn0: Float
)

/**
 * Complete immutable snapshot of GNSS status with precomputed summaries (zero UI-thread grouping).
 */
@Immutable
data class SatelliteSnapshot(
    val satellites: List<SatelliteInfo> = emptyList(),
    val isGnssEnabled: Boolean = true,
    val hasFix: Boolean = false,
    val fixAccuracyMeters: Float? = null,
    val fixLocation: GnssFixLocation? = null,
    val ttffSeconds: Float? = null,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
) {
    val totalCount: Int = satellites.size

    val usedInFixCount: Int = satellites.count { it.usedInFix }

    val averageCn0DbHz: Float = run {
        var sum = 0f
        var count = 0
        for (sat in satellites) {
            if (sat.cn0DbHz > 0f) {
                sum += sat.cn0DbHz
                count++
            }
        }
        if (count == 0) 0f else sum / count
    }

    val groupedByConstellation: List<ConstellationGroupSummary> = satellites
        .groupBy { it.constellation }
        .map { (constellation, list) ->
            var cn0Sum = 0f
            var cn0Count = 0
            var used = 0
            for (sat in list) {
                if (sat.usedInFix) used++
                if (sat.cn0DbHz > 0f) {
                    cn0Sum += sat.cn0DbHz
                    cn0Count++
                }
            }
            ConstellationGroupSummary(
                constellation = constellation,
                totalCount = list.size,
                usedCount = used,
                averageCn0 = if (cn0Count == 0) 0f else cn0Sum / cn0Count
            )
        }
        .sortedWith(
            compareByDescending<ConstellationGroupSummary> { it.usedCount }
                .thenByDescending { it.totalCount }
                .thenBy { it.constellation.ordinal }
        )
}
