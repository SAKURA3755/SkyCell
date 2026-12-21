package com.signalmonitor.app.gnss

import android.location.GnssStatus
import com.signalmonitor.app.model.SatelliteConstellation
import com.signalmonitor.app.model.SatelliteSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Decodes Android GnssStatus constellations, carrier frequencies (L1/L5/B1I/B1C/B2a/E1/E5a/G1...),
 * compass cardinal directions, and shareable GNSS diagnostic reports.
 */
object GnssDecoder {

    fun mapConstellation(constellationType: Int): SatelliteConstellation = when (constellationType) {
        GnssStatus.CONSTELLATION_BEIDOU -> SatelliteConstellation.BEIDOU
        GnssStatus.CONSTELLATION_GPS -> SatelliteConstellation.GPS
        GnssStatus.CONSTELLATION_GLONASS -> SatelliteConstellation.GLONASS
        GnssStatus.CONSTELLATION_GALILEO -> SatelliteConstellation.GALILEO
        GnssStatus.CONSTELLATION_QZSS -> SatelliteConstellation.QZSS
        GnssStatus.CONSTELLATION_IRNSS -> SatelliteConstellation.NAVIC
        GnssStatus.CONSTELLATION_SBAS -> SatelliteConstellation.SBAS
        else -> SatelliteConstellation.UNKNOWN
    }

    /**
     * Decodes a GNSS carrier frequency in Hz into its standard navigation signal band name (e.g. B1I, B2a, L1, L5, E1).
     */
    fun decodeCarrierBand(constellation: SatelliteConstellation, frequencyHz: Float): String? {
        if (frequencyHz <= 0f) return null
        val mhz = frequencyHz / 1_000_000.0
        return when (constellation) {
            SatelliteConstellation.BEIDOU -> when {
                near(mhz, 1561.098, 2.0) -> "B1I"
                near(mhz, 1575.42, 2.0) -> "B1C"
                near(mhz, 1176.45, 2.0) -> "B2a"
                near(mhz, 1207.14, 2.0) -> "B2b"
                near(mhz, 1268.52, 2.0) -> "B3I"
                else -> String.format("%.1f MHz", mhz)
            }
            SatelliteConstellation.GPS, SatelliteConstellation.QZSS -> when {
                near(mhz, 1575.42, 2.0) -> "L1"
                near(mhz, 1227.60, 2.0) -> "L2"
                near(mhz, 1176.45, 2.0) -> "L5"
                else -> String.format("%.1f MHz", mhz)
            }
            SatelliteConstellation.GALILEO -> when {
                near(mhz, 1575.42, 2.0) -> "E1"
                near(mhz, 1176.45, 2.0) -> "E5a"
                near(mhz, 1207.14, 2.0) -> "E5b"
                near(mhz, 1278.75, 2.0) -> "E6"
                else -> String.format("%.1f MHz", mhz)
            }
            SatelliteConstellation.GLONASS -> when {
                mhz in 1592.0..1612.0 -> "G1"
                mhz in 1237.0..1258.0 -> "G2"
                near(mhz, 1202.025, 4.0) -> "G3"
                else -> String.format("%.1f MHz", mhz)
            }
            SatelliteConstellation.NAVIC -> when {
                near(mhz, 1176.45, 2.0) -> "L5"
                near(mhz, 2492.028, 4.0) -> "S"
                else -> String.format("%.1f MHz", mhz)
            }
            else -> String.format("%.1f MHz", mhz)
        }
    }

    /**
     * Converts azimuth angle (0..360°) into Chinese 8-point compass cardinal label.
     */
    fun azimuthToCardinal(azimuthDegrees: Float): String {
        val norm = ((azimuthDegrees % 360f) + 360f) % 360f
        return when {
            norm < 22.5f || norm >= 337.5f -> "北"
            norm < 67.5f -> "东北"
            norm < 112.5f -> "东"
            norm < 157.5f -> "东南"
            norm < 202.5f -> "南"
            norm < 247.5f -> "西南"
            norm < 292.5f -> "西"
            else -> "西北"
        }
    }

    /**
     * Computes shortest signed angular delta from [fromDeg] to [toDeg] in (-180, 180].
     * Used to keep compass rotation smooth across the 359° ↔ 0° North boundary.
     */
    fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var delta = (toDeg - fromDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    /**
     * Formats a shareable plain-text GNSS satellite diagnostic report.
     */
    fun buildSatelliteReport(snapshot: SatelliteSnapshot, headingDegrees: Float): String = buildString {
        val normHeading = (((headingDegrees % 360f) + 360f) % 360f).roundToInt()
        appendLine("【卫星信号监测报告】")
        appendLine("可见卫星：${snapshot.totalCount} 颗 | 已参与定位：${snapshot.usedInFixCount} 颗 | 平均载噪比：${String.format("%.1f", snapshot.averageCn0DbHz)} dB-Hz")
        appendLine("手机朝向：${normHeading}° ${azimuthToCardinal(headingDegrees)}")
        if (snapshot.groupedByConstellation.isNotEmpty()) {
            appendLine()
            appendLine("[按国家和星系分类]")
            snapshot.groupedByConstellation.forEach { group ->
                appendLine("${group.constellation.fullTitle}：已定位 ${group.usedCount} / 可见 ${group.totalCount} 颗 (均 ${String.format("%.1f", group.averageCn0)} dB-Hz)")
            }
        }
    }.trimEnd()

    private fun near(value: Double, target: Double, tolerance: Double): Boolean =
        abs(value - target) <= tolerance
}
