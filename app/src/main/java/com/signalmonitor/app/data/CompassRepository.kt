package com.signalmonitor.app.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.signalmonitor.app.gnss.GnssDecoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Provides smooth, low-pass filtered phone compass heading (0° = North, 90° = East,
 * 180° = South, 270° = West) using hardware Rotation Vector fusion with Accel+Mag fallback.
 * Quantizes tiny sub-0.4° micro-jitter so stationary devices emit zero redundant UI invalidations.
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

    private var isStarted = false
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val accelBuffer = FloatArray(3)
    private val magBuffer = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false

    private var smoothSin = 0.0
    private var smoothCos = 1.0
    private var hasInitialized = false
    private var lastEmittedDeg = -999f

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val rawAzimuthRad: Float? = when (event.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientationAngles)
                    orientationAngles[0]
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    System.arraycopy(event.values, 0, accelBuffer, 0, 3)
                    hasAccel = true
                    computeAccelMagAzimuth()
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    System.arraycopy(event.values, 0, magBuffer, 0, 3)
                    hasMag = true
                    computeAccelMagAzimuth()
                }
                else -> null
            }

            if (rawAzimuthRad != null) {
                val s = sin(rawAzimuthRad.toDouble())
                val c = cos(rawAzimuthRad.toDouble())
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
                // Suppress sub-0.4° micro-noise when phone is still
                if (lastEmittedDeg < -100f || abs(GnssDecoder.shortestAngleDelta(lastEmittedDeg, filteredDeg)) >= 0.4f) {
                    lastEmittedDeg = filteredDeg
                    _azimuthDegrees.value = filteredDeg
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            // No-op
        }
    }

    private fun computeAccelMagAzimuth(): Float? {
        if (!hasAccel || !hasMag) return null
        val ok = SensorManager.getRotationMatrix(rotationMatrix, null, accelBuffer, magBuffer)
        if (!ok) return null
        SensorManager.getOrientation(rotationMatrix, orientationAngles)
        return orientationAngles[0]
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
