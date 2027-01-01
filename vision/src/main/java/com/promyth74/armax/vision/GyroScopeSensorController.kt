package com.promyth74.armax.vision

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs

data class GyroScopeSensorState(
    val azimuthDeg: Float = 0f,
    val parallaxOffsetX: Float = 0f,
    val parallaxOffsetY: Float = 0f,
    val hasGyroscope: Boolean = false,
)

/**
 * Hardware sensor controller combining:
 * - TYPE_ROTATION_VECTOR for 360-degree compass calibration & directional damage arrows
 * - TYPE_GYROSCOPE for subtle holographic reticle parallax shift inside Light Wars AR / BGMI optics
 */
class GyroScopeSensorController(
    context: Context,
    private val onState: (GyroScopeSensorState) -> Unit,
) : SensorEventListener {

    private val sensorManager: SensorManager? = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor: Sensor? = runCatching { sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }.getOrNull()
    private val gyroSensor: Sensor? = runCatching { sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) }.getOrNull()

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private var azimuthDeg: Float = 0f
    private var parallaxX: Float = 0f
    private var parallaxY: Float = 0f

    fun start() {
        val sm = sensorManager ?: return
        rotationSensor?.let {
            runCatching { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }
        gyroSensor?.let {
            runCatching { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }
    }

    fun stop() {
        runCatching { sensorManager?.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                if (event.values.size < 3 || !event.values.take(3).all { it.isFinite() }) return
                runCatching {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientationAngles)
                    val deg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                    if (deg.isFinite()) {
                        azimuthDeg = (deg + 360f) % 360f
                    }
                }
            }
            Sensor.TYPE_GYROSCOPE -> {
                if (event.values.size < 2) return
                // Smooth damped reflex reticle parallax (subtle shift proportional to angular velocity)
                val gx = event.values[0]
                val gy = event.values[1]
                if (!gx.isFinite() || !gy.isFinite()) return
                val targetX = (gy * 18f).coerceIn(-22f, 22f)
                val targetY = (gx * 14f).coerceIn(-16f, 16f)
                parallaxX = parallaxX * 0.72f + targetX * 0.28f
                parallaxY = parallaxY * 0.72f + targetY * 0.28f
                if (abs(parallaxX) < 0.05f || !parallaxX.isFinite()) parallaxX = 0f
                if (abs(parallaxY) < 0.05f || !parallaxY.isFinite()) parallaxY = 0f
            }
        }
        onState(
            GyroScopeSensorState(
                azimuthDeg = azimuthDeg,
                parallaxOffsetX = parallaxX,
                parallaxOffsetY = parallaxY,
                hasGyroscope = gyroSensor != null,
            ),
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
