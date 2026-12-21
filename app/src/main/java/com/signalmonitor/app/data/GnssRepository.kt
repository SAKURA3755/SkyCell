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
import com.signalmonitor.app.model.SatelliteInfo
import com.signalmonitor.app.model.SatelliteSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

/**
 * Listens to Android's hardware GNSS receiver via [LocationManager.registerGnssStatusCallback]
 * and lightweight GPS location updates so satellites are actively tracked while foregrounded.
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
            _snapshot.update { it.copy(hasFix = true) }
        }

        override fun onSatelliteStatusChanged(status: GnssStatus) {
            val parsed = ArrayList<SatelliteInfo>(status.satelliteCount)
            for (i in 0 until status.satelliteCount) {
                val constellation = GnssDecoder.mapConstellation(status.getConstellationType(i))
                val freqHz = if (status.hasCarrierFrequencyHz(i)) {
                    status.getCarrierFrequencyHz(i)
                } else {
                    0f
                }
                val freqMHz = if (freqHz > 0f) freqHz / 1_000_000.0 else null
                val bandLabel = if (freqHz > 0f) {
                    GnssDecoder.decodeCarrierBand(constellation, freqHz)
                } else null

                parsed.add(
                    SatelliteInfo(
                        svid = status.getSvid(i),
                        constellation = constellation,
                        cn0DbHz = status.getCn0DbHz(i),
                        elevationDegrees = status.getElevationDegrees(i).coerceIn(0f, 90f),
                        azimuthDegrees = ((status.getAzimuthDegrees(i) % 360f) + 360f) % 360f,
                        usedInFix = status.usedInFix(i),
                        hasEphemeris = status.hasEphemerisData(i),
                        hasAlmanac = status.hasAlmanacData(i),
                        carrierFrequencyMHz = freqMHz,
                        carrierBandLabel = bandLabel
                    )
                )
            }

            // Sort used-in-fix first, then strongest CN0 dB-Hz descending
            parsed.sortWith(
                compareByDescending<SatelliteInfo> { it.usedInFix }
                    .thenByDescending { it.cn0DbHz }
                    .thenBy { it.constellation.ordinal }
                    .thenBy { it.svid }
            )

            _snapshot.value = SatelliteSnapshot(
                satellites = parsed,
                isGnssEnabled = isGpsProviderEnabled(),
                hasFix = hasLocationFix || parsed.any { it.usedInFix },
                fixAccuracyMeters = latestAccuracyMeters,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            hasLocationFix = true
            latestAccuracyMeters = if (location.hasAccuracy()) location.accuracy else null
            _snapshot.update {
                it.copy(
                    hasFix = true,
                    fixAccuracyMeters = latestAccuracyMeters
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
