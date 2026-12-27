package com.signalmonitor.app.gnss

import android.location.GnssStatus
import com.signalmonitor.app.model.GnssFixLocation
import com.signalmonitor.app.model.SatelliteConstellation
import com.signalmonitor.app.model.SatelliteSnapshot
import com.signalmonitor.app.ui.i18n.AppStrings
import com.signalmonitor.app.ui.i18n.StringsZhCn
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Decodes Android GnssStatus constellations, carrier frequencies (L1/L5/B1I/B1C/B2a/E1/E5a/G1...),
 * compass cardinal directions, coordinates, and localized GNSS diagnostic reports.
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
                else -> String.format(Locale.US, "%.1f MHz", mhz)
            }
            SatelliteConstellation.GPS, SatelliteConstellation.QZSS -> when {
                near(mhz, 1575.42, 2.0) -> "L1"
                near(mhz, 1227.60, 2.0) -> "L2"
                near(mhz, 1176.45, 2.0) -> "L5"
                else -> String.format(Locale.US, "%.1f MHz", mhz)
            }
            SatelliteConstellation.GALILEO -> when {
                near(mhz, 1575.42, 2.0) -> "E1"
                near(mhz, 1176.45, 2.0) -> "E5a"
                near(mhz, 1207.14, 2.0) -> "E5b"
                near(mhz, 1278.75, 2.0) -> "E6"
                else -> String.format(Locale.US, "%.1f MHz", mhz)
            }
            SatelliteConstellation.GLONASS -> when {
                mhz in 1592.0..1612.0 -> "G1"
                mhz in 1237.0..1258.0 -> "G2"
                near(mhz, 1202.025, 4.0) -> "G3"
                else -> String.format(Locale.US, "%.1f MHz", mhz)
            }
            SatelliteConstellation.NAVIC -> when {
                near(mhz, 1176.45, 2.0) -> "L5"
                near(mhz, 2492.028, 4.0) -> "S"
                else -> String.format(Locale.US, "%.1f MHz", mhz)
            }
            else -> String.format(Locale.US, "%.1f MHz", mhz)
        }
    }

    fun azimuthToCardinal(azimuthDegrees: Float): String =
        StringsZhCn.azimuthToCardinal(azimuthDegrees)

    fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var delta = (toDeg - fromDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    /**
     * Formats lat/lon coordinates cleanly (e.g., "35.681236° N, 139.767125° E").
     */
    fun formatCoordinates(location: GnssFixLocation): String {
        val latDir = if (location.latitude >= 0.0) "N" else "S"
        val lonDir = if (location.longitude >= 0.0) "E" else "W"
        return String.format(
            Locale.US,
            "%.6f° %s, %.6f° %s",
            abs(location.latitude),
            latDir,
            abs(location.longitude),
            lonDir
        )
    }

    /**
     * Formats a localized, shareable plain-text GNSS satellite diagnostic report.
     */
    fun buildSatelliteReport(
        snapshot: SatelliteSnapshot,
        headingDegrees: Float,
        strings: AppStrings = StringsZhCn
    ): String = buildString {
        val normHeading = (((headingDegrees % 360f) + 360f) % 360f).roundToInt() % 360
        appendLine("[${strings.appTitle} · ${strings.gnssOverviewTitle}]")
        appendLine(
            "${snapshot.totalCount} ${strings.visibleSatUnit} | " +
                "${strings.usedInFixLabel}: ${snapshot.usedInFixCount} | " +
                "${strings.avgCn0Label}: ${String.format(Locale.US, "%.1f", snapshot.averageCn0DbHz)} dB-Hz"
        )
        appendLine(strings.headingReadout(normHeading, strings.azimuthToCardinal(headingDegrees)))
        snapshot.fixLocation?.let { loc ->
            val alt = loc.altitudeMeters?.let { String.format(Locale.US, " | Alt %.1f m", it) } ?: ""
            val spd = loc.speedKmh?.let { String.format(Locale.US, " | %.1f km/h", it) } ?: ""
            appendLine("${formatCoordinates(loc)}$alt$spd")
        }
        if (snapshot.groupedByConstellation.isNotEmpty()) {
            appendLine()
            snapshot.groupedByConstellation.forEach { group ->
                val title = strings.constellationTitle(group.constellation)
                val counts = strings.groupUsedTotal(group.usedCount, group.totalCount)
                appendLine("$title: $counts (${String.format(Locale.US, "%.1f", group.averageCn0)} dB-Hz)")
            }
        }
    }.trimEnd()

    private fun near(value: Double, target: Double, tolerance: Double): Boolean =
        abs(value - target) <= tolerance
}
