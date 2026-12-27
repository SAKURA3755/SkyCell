package com.signalmonitor.app.gnss

import com.signalmonitor.app.model.GnssFixLocation
import com.signalmonitor.app.model.SatelliteConstellation
import com.signalmonitor.app.model.SatelliteInfo
import com.signalmonitor.app.model.SatelliteSnapshot
import kotlin.random.Random

/**
 * Generates realistic multi-constellation GNSS satellite snapshots (BeiDou, GPS, GLONASS,
 * Galileo, QZSS, NavIC) including dual-frequency signals and GPS fix telemetry for demo mode.
 */
class DemoSatelliteProvider {

    private val baseSatellites = listOf(
        // 🇨🇳 中国 · 北斗 (BeiDou)
        SatelliteInfo(6, SatelliteConstellation.BEIDOU, 41.2f, 74f, 165f, true, true, true, 1561.1, "B1I"),
        SatelliteInfo(12, SatelliteConstellation.BEIDOU, 39.5f, 61f, 38f, true, true, true, 1575.4, "B1C"),
        SatelliteInfo(19, SatelliteConstellation.BEIDOU, 37.8f, 52f, 224f, true, true, true, 1176.5, "B2a"),
        SatelliteInfo(25, SatelliteConstellation.BEIDOU, 35.1f, 44f, 312f, true, true, true, 1575.4, "B1C"),
        SatelliteInfo(33, SatelliteConstellation.BEIDOU, 33.4f, 36f, 118f, true, true, true, 1176.5, "B2a"),
        SatelliteInfo(38, SatelliteConstellation.BEIDOU, 29.0f, 24f, 274f, true, true, true, 1561.1, "B1I"),
        SatelliteInfo(42, SatelliteConstellation.BEIDOU, 21.5f, 14f, 84f, false, true, true, 1561.1, "B1I"),

        // 🇺🇸 美国 · GPS
        SatelliteInfo(3, SatelliteConstellation.GPS, 38.6f, 68f, 342f, true, true, true, 1575.4, "L1"),
        SatelliteInfo(10, SatelliteConstellation.GPS, 36.2f, 55f, 102f, true, true, true, 1176.5, "L5"),
        SatelliteInfo(16, SatelliteConstellation.GPS, 32.8f, 41f, 206f, true, true, true, 1575.4, "L1"),
        SatelliteInfo(23, SatelliteConstellation.GPS, 30.1f, 29f, 292f, true, true, true, 1176.5, "L5"),
        SatelliteInfo(31, SatelliteConstellation.GPS, 22.4f, 16f, 54f, false, true, true, 1575.4, "L1"),

        // 🇷🇺 俄罗斯 · 格洛纳斯 (GLONASS)
        SatelliteInfo(2, SatelliteConstellation.GLONASS, 34.0f, 58f, 142f, true, true, true, 1602.0, "G1"),
        SatelliteInfo(9, SatelliteConstellation.GLONASS, 31.3f, 39f, 258f, true, true, true, 1602.0, "G1"),
        SatelliteInfo(17, SatelliteConstellation.GLONASS, 27.6f, 25f, 18f, true, true, true, 1602.0, "G1"),
        SatelliteInfo(21, SatelliteConstellation.GLONASS, 19.2f, 11f, 190f, false, false, true, 1602.0, "G1"),

        // 🇪🇺 欧盟 · 伽利略 (Galileo)
        SatelliteInfo(4, SatelliteConstellation.GALILEO, 36.9f, 63f, 240f, true, true, true, 1575.4, "E1"),
        SatelliteInfo(11, SatelliteConstellation.GALILEO, 33.5f, 47f, 72f, true, true, true, 1176.5, "E5a"),
        SatelliteInfo(24, SatelliteConstellation.GALILEO, 28.4f, 31f, 328f, true, true, true, 1575.4, "E1"),
        SatelliteInfo(30, SatelliteConstellation.GALILEO, 20.1f, 15f, 152f, false, true, true, 1176.5, "E5a"),

        // 🇯🇵 日本 · 准天顶 (QZSS)
        SatelliteInfo(193, SatelliteConstellation.QZSS, 40.4f, 79f, 178f, true, true, true, 1575.4, "L1"),
        SatelliteInfo(195, SatelliteConstellation.QZSS, 35.8f, 49f, 134f, true, true, true, 1176.5, "L5"),

        // 🇮🇳 印度 · NavIC
        SatelliteInfo(5, SatelliteConstellation.NAVIC, 26.7f, 27f, 232f, false, true, true, 1176.5, "L5")
    )

    fun nextSnapshot(): SatelliteSnapshot {
        val jittered = baseSatellites.mapIndexed { idx, sat ->
            val deltaCn0 = (Random.nextFloat() - 0.5f) * 2.2f
            val newCn0 = (sat.cn0DbHz + deltaCn0).coerceIn(10f, 49f)
            sat.copy(cn0DbHz = newCn0, instanceIndex = idx)
        }
        val accuracy = 2.6f + Random.nextFloat() * 1.2f
        return SatelliteSnapshot(
            satellites = jittered,
            isGnssEnabled = true,
            hasFix = true,
            fixAccuracyMeters = accuracy,
            fixLocation = GnssFixLocation(
                latitude = 35.681236 + (Random.nextDouble() - 0.5) * 0.00004,
                longitude = 139.767125 + (Random.nextDouble() - 0.5) * 0.00004,
                altitudeMeters = 42.5 + (Random.nextDouble() - 0.5) * 1.2,
                speedMetersPerSec = 0.2f + Random.nextFloat() * 0.8f,
                accuracyMeters = accuracy
            ),
            ttffSeconds = 3.2f,
            lastUpdatedMillis = System.currentTimeMillis()
        )
    }
}
