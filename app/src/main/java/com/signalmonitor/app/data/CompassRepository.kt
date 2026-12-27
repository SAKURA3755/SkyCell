package com.signalmonitor.app.data

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.signalmonitor.app.gnss.GnssDecoder
import com.signalmonitor.app.model.CompassAccuracy
import com.signalmonitor.app.model.GnssFixLocation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Provides smooth, tilt-compensated phone compass heading (0° = North, 90° = East,
 * 180° = South, 270° = West):
 * - Automatically remaps coordinate axes when the phone is held upright (pitch > 45°)
 *   to prevent gimbal-lock / 180° heading flips during natural handheld viewing.
 * - Applies True North magnetic declination via [GeomagneticField] as soon as a GPS fix is obtained.
 * - Reports magnetometer calibration quality via [accuracy] to alert on magnetic interference.
 */
class CompassRepository(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    val hasCompassSensor: Boolean =
        rotationSensor != null || (accelerometer != null && magnetometer != null)

    private val _azimuthDegrees = MutableStateFlow(0f)
    val azimuthDegrees: StateFlow<Float> = _azimuthDegrees.asStateFlow()

    private val _accuracy = MutableStateFlow(CompassAccuracy.HIGH)
    val accuracy: StateFlow<CompassAccuracy> = _accuracy.asStateFlow()

    private val _isTrueNorth = MutableStateFlow(false)
    val isTrueNorth: StateFlow<Boolean> = _isTrueNorth.asStateFlow()

    private var isStarted = false
    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val accelBuffer = FloatArray(3)
    private val magBuffer = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false

    @Volatile
    private var magneticDeclinationDeg: Float = 0f

    private var smoothSin = 0.0
    private var smoothCos = 1.0
    private var hasInitialized = false
    private var lastEmittedDeg = -999f

    /**
     * Updates local magnetic declination from a valid GNSS fix so headings point to True North.
     */
    fun updateLocation(location: GnssFixLocation?) {
        if (location == null) return
        try {
            val field = GeomagneticField(
                location.latitude.toFloat(),
                location.longitude.toFloat(),
                (location.altitudeMeters ?: 0.0).toFloat(),
                System.currentTimeMillis()
            )
            magneticDeclinationDeg = field.declination
            _isTrueNorth.value = true
        } catch (_: Exception) {
        }
    }

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val matrixReady = when (event.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    true
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    System.arraycopy(event.values, 0, accelBuffer, 0, 3)
                    hasAccel = true
                    hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, accelBuffer, magBuffer)
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    System.arraycopy(event.values, 0, magBuffer, 0, 3)
                    hasMag = true
                    hasAccel && SensorManager.getRotationMatrix(rotationMatrix, null, accelBuffer, magBuffer)
                }
                else -> false
            }

            if (matrixReady) {
                // Check phone tilt: when tilted upright (|pitch| > ~45°), remap Y->Z so azimuth stays stable!
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val pitchDeg = Math.toDegrees(orientationAngles[1].toDouble())
                val rawAzimuthRad = if (abs(pitchDeg) > 48.0) {
                    val ok = SensorManager.remapCoordinateSystem(
                        rotationMatrix,
                        SensorManager.AXIS_X,
                        SensorManager.AXIS_Z,
                        remappedMatrix
                    )
                    if (ok) {
                        SensorManager.getOrientation(remappedMatrix, orientationAngles)
                    }
                    orientationAngles[0]
                } else {
                    orientationAngles[0]
                }

                // Add True North declination offset (0 when no GPS fix yet)
                val trueAzimuthRad = rawAzimuthRad + Math.toRadians(magneticDeclinationDeg.toDouble())
                val s = sin(trueAzimuthRad)
                val c = cos(trueAzimuthRad)
                if (!hasInitialized) {
                    smoothSin = s
                    smoothCos = c
                    hasInitialized = true
                } else {
                    val alpha = 0.20
                    smoothSin = smoothSin * (1.0 - alpha) + s * alpha
                    smoothCos = smoothCos * (1.0 - alpha) + c * alpha
                }
                val filteredDeg = ((Math.toDegrees(atan2(smoothSin, smoothCos)).toFloat() % 360f) + 360f) % 360f
                if (lastEmittedDeg < -100f || abs(GnssDecoder.shortestAngleDelta(lastEmittedDeg, filteredDeg)) >= 0.4f) {
                    lastEmittedDeg = filteredDeg
                    _azimuthDegrees.value = filteredDeg
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                _accuracy.value = when (accuracy) {
                    SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> CompassAccuracy.HIGH
                    SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> CompassAccuracy.MEDIUM
                    SensorManager.SENSOR_STATUS_ACCURACY_LOW -> CompassAccuracy.LOW
                    else -> CompassAccuracy.UNRELIABLE
                }
            }
        }
    }

    fun start() {
        if (isStarted || !hasCompassSensor) return
        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelerometer?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
            }
            magnetometer?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
            }
        }
        isStarted = true
    }

    fun stop() {
        if (!isStarted) return
        sensorManager.unregisterListener(listener)
        isStarted = false
    }
}
