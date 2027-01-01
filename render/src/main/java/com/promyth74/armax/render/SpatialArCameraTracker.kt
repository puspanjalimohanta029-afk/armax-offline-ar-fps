package com.promyth74.armax.render

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.Matrix
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Result of projecting a fixed 3D world-space coordinate `(wx, wy, wz)` through the
 * active 3DoF/6DoF AR camera (`projMatrix * inv(worldCameraMatrix)`).
 */
data class ProjectedWorldPoint(
    val visible: Boolean,
    val screenX: Float,       // 0..1 left-to-right when visible
    val screenY: Float,       // 0..1 top-to-bottom when visible
    val isBehind: Boolean,
    val relativeAzimuthDeg: Float, // -180..+180 (0 = center, -90 = left, +90 = right, ±180 = behind)
    val distanceMeters: Float,
)

/**
 * Pure-Kotlin 3D quaternion slerp + Y-up world-camera matrix math (JUnit testable without Android).
 */
object SpatialArMath {
    /**
     * Converts Android row-major 4x4 rotation matrix (`v_world_android = R * v_cam`)
     * into Filament Y-up column-major camera model matrix (`v_world_gl = M * v_cam`).
     *
     * Android world: +X East, +Y North, +Z Up
     * Filament world: +X East, +Y Up, +Z South (-Z North = initial forward)
     */
    fun androidRowMajorToFilamentCameraModel(remappedAndroidR: FloatArray, outModel: FloatArray) {
        // Basis transform B: (x_e, y_n, z_u) -> (x_e, z_u, -y_n)
        // Column-major transpose of row-major R gives col_j = (R[j], R[4+j], R[8+j]) in Android world.
        // Applying B to each column yields Filament column-major camera model matrix:
        for (col in 0 until 3) {
            val xe = remappedAndroidR[0 * 4 + col]
            val yn = remappedAndroidR[1 * 4 + col]
            val zu = remappedAndroidR[2 * 4 + col]
            outModel[col * 4 + 0] = xe
            outModel[col * 4 + 1] = zu
            outModel[col * 4 + 2] = -yn
            outModel[col * 4 + 3] = 0f
        }
        outModel[12] = 0f
        outModel[13] = 0f
        outModel[14] = 0f
        outModel[15] = 1f
    }

    /** Extract unit quaternion (w, x, y, z) from upper-left 3x3 of a column-major 4x4 matrix. */
    fun matrixToQuat(m: FloatArray, outQ: FloatArray) {
        val m00 = m[0]; val m01 = m[4]; val m02 = m[8]
        val m10 = m[1]; val m11 = m[5]; val m12 = m[9]
        val m20 = m[2]; val m21 = m[6]; val m22 = m[10]
        val trace = m00 + m11 + m22
        if (trace > 0f) {
            val s = sqrt(trace + 1f) * 2f
            outQ[0] = 0.25f * s
            outQ[1] = (m21 - m12) / s
            outQ[2] = (m02 - m20) / s
            outQ[3] = (m10 - m01) / s
        } else if (m00 > m11 && m00 > m22) {
            val s = sqrt(1f + m00 - m11 - m22) * 2f
            outQ[0] = (m21 - m12) / s
            outQ[1] = 0.25f * s
            outQ[2] = (m01 + m10) / s
            outQ[3] = (m02 + m20) / s
        } else if (m11 > m22) {
            val s = sqrt(1f + m11 - m00 - m22) * 2f
            outQ[0] = (m02 - m20) / s
            outQ[1] = (m01 + m10) / s
            outQ[2] = 0.25f * s
            outQ[3] = (m12 + m21) / s
        } else {
            val s = sqrt(1f + m22 - m00 - m11) * 2f
            outQ[0] = (m10 - m01) / s
            outQ[1] = (m02 + m20) / s
            outQ[2] = (m12 + m21) / s
            outQ[3] = 0.25f * s
        }
        val len = sqrt(outQ[0] * outQ[0] + outQ[1] * outQ[1] + outQ[2] * outQ[2] + outQ[3] * outQ[3]).coerceAtLeast(1e-6f)
        outQ[0] /= len; outQ[1] /= len; outQ[2] /= len; outQ[3] /= len
    }

    /** Normalized slerp-approximation low-pass filter (`alpha = 0.25f`). */
    fun slerpQuatInPlace(current: FloatArray, target: FloatArray, alpha: Float) {
        var dot = current[0] * target[0] + current[1] * target[1] + current[2] * target[2] + current[3] * target[3]
        val sign = if (dot < 0f) -1f else 1f
        dot = abs(dot)
        val t = alpha.coerceIn(0f, 1f)
        if (dot > 0.9995f) {
            for (i in 0 until 4) current[i] = current[i] + t * (target[i] * sign - current[i])
        } else {
            val theta0 = kotlin.math.acos(dot.coerceIn(-1f, 1f))
            val theta = theta0 * t
            val sinTheta = kotlin.math.sin(theta)
            val sinTheta0 = kotlin.math.sin(theta0)
            val s0 = kotlin.math.cos(theta) - dot * sinTheta / sinTheta0
            val s1 = (sinTheta / sinTheta0) * sign
            for (i in 0 until 4) current[i] = s0 * current[i] + s1 * target[i]
        }
        val len = sqrt(current[0] * current[0] + current[1] * current[1] + current[2] * current[2] + current[3] * current[3]).coerceAtLeast(1e-6f)
        for (i in 0 until 4) current[i] /= len
    }

    /** Convert unit quaternion (w, x, y, z) to column-major 4x4 rotation matrix. */
    fun quatToMatrix(q: FloatArray, outM: FloatArray) {
        val w = q[0]; val x = q[1]; val y = q[2]; val z = q[3]
        val xx = x * x; val yy = y * y; val zz = z * z
        val xy = x * y; val xz = x * z; val yz = y * z
        val wx = w * x; val wy = w * y; val wz = w * z

        outM[0] = 1f - 2f * (yy + zz)
        outM[1] = 2f * (xy + wz)
        outM[2] = 2f * (xz - wy)
        outM[3] = 0f

        outM[4] = 2f * (xy - wz)
        outM[5] = 1f - 2f * (xx + zz)
        outM[6] = 2f * (yz + wx)
        outM[7] = 0f

        outM[8] = 2f * (xz + wy)
        outM[9] = 2f * (yz - wx)
        outM[10] = 1f - 2f * (xx + yy)
        outM[11] = 0f

        outM[12] = 0f
        outM[13] = 0f
        outM[14] = 0f
        outM[15] = 1f
    }

    /**
     * Builds a pure-rotation camera view-projection projection helper without needing android.opengl.Matrix
     * (so it runs cleanly in JVM unit tests too!).
     */
    fun projectWorldPoint(
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        cameraModelMatrix: FloatArray,
        fovVerticalDeg: Float,
        aspectRatio: Float,
    ): ProjectedWorldPoint {
        if (!worldX.isFinite() || !worldY.isFinite() || !worldZ.isFinite() ||
            !fovVerticalDeg.isFinite() || !aspectRatio.isFinite() || aspectRatio <= 0.05f ||
            cameraModelMatrix.size < 16 || !cameraModelMatrix[0].isFinite()
        ) {
            return ProjectedWorldPoint(false, -1f, -1f, true, 0f, 0f)
        }
        // Camera position = column 3
        val dx = worldX - cameraModelMatrix[12]
        val dy = worldY - cameraModelMatrix[13]
        val dz = worldZ - cameraModelMatrix[14]
        val dist = sqrt(dx * dx + dy * dy + dz * dz)

        // Orthonormal camera basis vectors (columns 0, 1, 2)
        val cx = dx * cameraModelMatrix[0] + dy * cameraModelMatrix[1] + dz * cameraModelMatrix[2]
        val cy = dx * cameraModelMatrix[4] + dy * cameraModelMatrix[5] + dz * cameraModelMatrix[6]
        val cz = dx * cameraModelMatrix[8] + dy * cameraModelMatrix[9] + dz * cameraModelMatrix[10]

        // Relative horizontal bearing: 0° = straight ahead (-Z), +90° = right (+X), -90° = left (-X), ±180° = behind (+Z)
        val relAzDeg = Math.toDegrees(atan2(cx.toDouble(), (-cz).toDouble())).toFloat()
        val isBehind = cz >= -0.05f

        val halfTanV = tan(Math.toRadians(fovVerticalDeg.toDouble() * 0.5)).toFloat().coerceAtLeast(0.01f)
        val halfTanH = halfTanV * aspectRatio.coerceAtLeast(0.1f)

        if (isBehind) {
            return ProjectedWorldPoint(
                visible = false,
                screenX = -1f,
                screenY = -1f,
                isBehind = true,
                relativeAzimuthDeg = relAzDeg,
                distanceMeters = dist,
            )
        }

        val depth = (-cz).coerceAtLeast(0.05f)
        val ndcX = (cx / depth) / halfTanH
        val ndcY = (cy / depth) / halfTanV
        val screenX = (ndcX + 1f) * 0.5f
        val screenY = (1f - ndcY) * 0.5f
        if (!screenX.isFinite() || !screenY.isFinite()) {
            return ProjectedWorldPoint(false, -1f, -1f, false, relAzDeg, dist)
        }
        val visible = screenX in -0.04f..1.04f && screenY in -0.06f..1.06f

        return ProjectedWorldPoint(
            visible = visible,
            screenX = screenX,
            screenY = screenY,
            isBehind = false,
            relativeAzimuthDeg = relAzDeg,
            distanceMeters = dist,
        )
    }
}

/**
 * 60–120 Hz 3DoF Spatial AR camera tracker using `Sensor.TYPE_GAME_ROTATION_VECTOR`
 * (zero magnetometer drift, fallback to `TYPE_ROTATION_VECTOR`), properly remapped for
 * landscape `ROTATION_90` vs `ROTATION_270` and smoothed via quaternion slerp (`alpha = 0.25f`).
 *
 * Also supports optional ARCore 6DoF pose override when ARCore is enabled in Settings.
 */
class SpatialArCameraTracker(
    private val context: Context,
) : SensorEventListener {

    private val sensorManager: SensorManager? = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor: Sensor? = runCatching {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    }.getOrNull()

    private val rawR = FloatArray(16)
    private val remappedR = FloatArray(16)
    private val targetModel = FloatArray(16)
    private val targetQuat = FloatArray(4)
    private val smoothedQuat = floatArrayOf(1f, 0f, 0f, 0f)
    private val cameraModelLock = Any()
    private val smoothedModel = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private var arCorePoseOverride: FloatArray? = null
    private var hasFirstSample = false
    private var yawRecenterOffsetDeg: Float? = null
    private var registered = false

    fun start() {
        val sm = sensorManager ?: return
        val sensor = rotationSensor ?: return
        if (registered) return
        registered = runCatching {
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        }.getOrDefault(false)
    }

    fun stop() {
        if (!registered) return
        runCatching { sensorManager?.unregisterListener(this) }
        registered = false
    }

    /** Optional ARCore 6DoF pose override (pass null to return to 3DoF Game Rotation Vector). */
    fun setArCorePoseOverride(modelMatrix4x4: FloatArray?) {
        synchronized(cameraModelLock) {
            arCorePoseOverride = modelMatrix4x4?.copyOf(16)
        }
    }

    /** Resets forward yaw reference so enemies spawned around 0° start directly in front of the player. */
    fun recenterYaw() {
        yawRecenterOffsetDeg = null
    }

    fun copyWorldCameraMatrix(out: FloatArray) {
        synchronized(cameraModelLock) {
            val ov = arCorePoseOverride
            if (ov != null) {
                System.arraycopy(ov, 0, out, 0, 16)
            } else {
                System.arraycopy(smoothedModel, 0, out, 0, 16)
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rot = readDisplayRotation()
        SensorManager.getRotationMatrixFromVector(rawR, event.values)
        when (rot) {
            Surface.ROTATION_270 ->
                SensorManager.remapCoordinateSystem(rawR, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remappedR)
            else -> // Default landscape ROTATION_90
                SensorManager.remapCoordinateSystem(rawR, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, remappedR)
        }
        SpatialArMath.androidRowMajorToFilamentCameraModel(remappedR, targetModel)

        // Establish initial forward heading as world -Z so match start always frames Wave 1 cleanly
        if (yawRecenterOffsetDeg == null) {
            val fwdX = -targetModel[8]
            val fwdZ = -targetModel[10]
            yawRecenterOffsetDeg = Math.toDegrees(atan2(fwdX.toDouble(), (-fwdZ).toDouble())).toFloat()
        }
        val recenterDeg = yawRecenterOffsetDeg ?: 0f
        if (abs(recenterDeg) > 0.01f) {
            val rotY = FloatArray(16)
            Matrix.setIdentityM(rotY, 0)
            Matrix.rotateM(rotY, 0, -recenterDeg, 0f, 1f, 0f)
            val tmp = FloatArray(16)
            Matrix.multiplyMM(tmp, 0, rotY, 0, targetModel, 0)
            System.arraycopy(tmp, 0, targetModel, 0, 16)
        }

        SpatialArMath.matrixToQuat(targetModel, targetQuat)
        synchronized(cameraModelLock) {
            if (!hasFirstSample) {
                System.arraycopy(targetQuat, 0, smoothedQuat, 0, 4)
                hasFirstSample = true
            } else {
                SpatialArMath.slerpQuatInPlace(smoothedQuat, targetQuat, alpha = 0.25f)
            }
            SpatialArMath.quatToMatrix(smoothedQuat, smoothedModel)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @Suppress("DEPRECATION")
    private fun readDisplayRotation(): Int = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.rotation ?: Surface.ROTATION_90
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.defaultDisplay.rotation
        }
    } catch (_: Throwable) {
        Surface.ROTATION_90
    }
}
