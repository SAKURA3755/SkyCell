package com.signalmonitor.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.signalmonitor.app.gnss.GnssDecoder
import com.signalmonitor.app.model.GnssFixLocation
import com.signalmonitor.app.model.SatelliteInfo
import com.signalmonitor.app.model.SatelliteSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

/**
 * Listens to Android's hardware GNSS receiver via [LocationManager.registerGnssStatusCallback]
 * and lightweight GPS location updates so satellites, coordinates, altitude, speed, and TTFF
 * are tracked cleanly while foregrounded.
 */
class GnssRepository(private val context: Context) {

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private val _snapshot = MutableStateFlow(SatelliteSnapshot())
    val snapshot: StateFlow<SatelliteSnapshot> = _snapshot.asStateFlow()

    private var isStarted = false
    private var latestAccuracyMeters: Float? = null
    private var latestFixLocation: GnssFixLocation? = null
    private var latestTtffSeconds: Float? = null
    private var hasLocationFix = false

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onStarted() {
            _snapshot.update { it.copy(isGnssEnabled = isGpsProviderEnabled()) }
        }

        override fun onStopped() {
            _snapshot.update { it.copy(isGnssEnabled = isGpsProviderEnabled()) }
        }

        override fun onFirstFix(ttffMillis: Int) {
            hasLocationFix = true
            latestTtffSeconds = if (ttffMillis > 0) ttffMillis / 1000f else null
            _snapshot.update {
                it.copy(
                    hasFix = true,
                    ttffSeconds = latestTtffSeconds
                )
            }
        }

        override fun onSatelliteStatusChanged(status: GnssStatus) {
            val count = status.satelliteCount
            val parsed = ArrayList<SatelliteInfo>(count)
            // Disambiguate multi-signal entries that share (constellation, svid, bandLabel)
            // so LazyColumn keys NEVER collide even with 60+ dual-frequency GNSS signals.
            val seenKeyCounts = HashMap<String, Int>(count)

            for (i in 0 until count) {
                val constellation = GnssDecoder.mapConstellation(status.getConstellationType(i))
                val svid = status.getSvid(i)
                val freqHz = if (status.hasCarrierFrequencyHz(i)) {
                    status.getCarrierFrequencyHz(i)
                } else {
                    0f
                }
                val freqMHz = if (freqHz > 0f) freqHz / 1_000_000.0 else null
                val bandLabel = if (freqHz > 0f) {
                    GnssDecoder.decodeCarrierBand(constellation, freqHz)
                } else null

                val baseKey = "${constellation.ordinal}_${svid}_${bandLabel.orEmpty()}"
                val occurrence = seenKeyCounts[baseKey] ?: 0
                seenKeyCounts[baseKey] = occurrence + 1

                parsed.add(
                    SatelliteInfo(
                        svid = svid,
                        constellation = constellation,
                        cn0DbHz = status.getCn0DbHz(i),
                        elevationDegrees = status.getElevationDegrees(i).coerceIn(0f, 90f),
                        azimuthDegrees = ((status.getAzimuthDegrees(i) % 360f) + 360f) % 360f,
                        usedInFix = status.usedInFix(i),
                        hasEphemeris = status.hasEphemerisData(i),
                        hasAlmanac = status.hasAlmanacData(i),
                        carrierFrequencyMHz = freqMHz,
                        carrierBandLabel = bandLabel,
                        instanceIndex = occurrence
                    )
                )
            }

            // Sort used-in-fix first, then strongest CN0 dB-Hz descending
            parsed.sortWith(
                compareByDescending<SatelliteInfo> { it.usedInFix }
                    .thenByDescending { it.cn0DbHz }
                    .thenBy { it.constellation.ordinal }
                    .thenBy { it.svid }
                    .thenBy { it.instanceIndex }
            )

            _snapshot.value = SatelliteSnapshot(
                satellites = parsed,
                isGnssEnabled = isGpsProviderEnabled(),
                hasFix = hasLocationFix || parsed.any { it.usedInFix },
                fixAccuracyMeters = latestAccuracyMeters,
                fixLocation = latestFixLocation,
                ttffSeconds = latestTtffSeconds,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            hasLocationFix = true
            latestAccuracyMeters = if (location.hasAccuracy()) location.accuracy else null
            latestFixLocation = GnssFixLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                altitudeMeters = if (location.hasAltitude()) location.altitude else null,
                speedMetersPerSec = if (location.hasSpeed()) location.speed else null,
                accuracyMeters = latestAccuracyMeters
            )
            _snapshot.update {
                it.copy(
                    hasFix = true,
                    fixAccuracyMeters = latestAccuracyMeters,
                    fixLocation = latestFixLocation
                )
            }
        }

        override fun onProviderEnabled(provider: String) {
            _snapshot.update { it.copy(isGnssEnabled = isGpsProviderEnabled()) }
        }

        override fun onProviderDisabled(provider: String) {
            _snapshot.update { it.copy(isGnssEnabled = isGpsProviderEnabled()) }
        }

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
            // Required for older platform compatibility
        }
    }

    fun hasFineLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun isGpsProviderEnabled(): Boolean = try {
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    } catch (_: Exception) {
        false
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (isStarted || !hasFineLocationPermission()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                locationManager.registerGnssStatusCallback(callbackExecutor, gnssCallback)
            } else {
                @Suppress("DEPRECATION")
                locationManager.registerGnssStatusCallback(gnssCallback, mainHandler)
            }
            if (locationManager.allProviders.contains(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000L,
                    0f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            isStarted = true
            _snapshot.update { it.copy(isGnssEnabled = isGpsProviderEnabled()) }
        } catch (_: Exception) {
            isStarted = false
        }
    }

    fun stop() {
        if (!isStarted) return
        try {
            locationManager.unregisterGnssStatusCallback(gnssCallback)
        } catch (_: Exception) {
        }
        try {
            locationManager.removeUpdates(locationListener)
        } catch (_: Exception) {
        }
        isStarted = false
    }
}
