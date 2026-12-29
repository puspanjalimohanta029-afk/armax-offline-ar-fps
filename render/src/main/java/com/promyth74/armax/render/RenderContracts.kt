package com.promyth74.armax.render

import android.content.Context
import android.content.pm.PackageManager
import com.promyth74.armax.core.BlasterBuild

/**
 * Armax runs smoothly WITHOUT ARCore by default (CameraX + Gyro/Compass + GLB preview).
 * ARCore is strictly optional and auto-detected safely via reflection/package inspection.
 */
enum class RenderBackend {
    STANDARD_NON_AR,
    ARCORE_OPTIONAL,
}

object ArCapabilityDetector {
    private const val ARCORE_PACKAGE = "com.google.ar.core"

    fun isArCoreInstalled(context: Context): Boolean = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(ARCORE_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun selectBackend(context: Context, userPrefersAutoArCore: Boolean): RenderBackend {
        return if (userPrefersAutoArCore && isArCoreInstalled(context)) {
            RenderBackend.ARCORE_OPTIONAL
        } else {
            RenderBackend.STANDARD_NON_AR
        }
    }
}

data class BeamTrailEffect(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val colorHex: Long,
    val durationMs: Long = 110L,
)

data class GunsmithPreviewState(
    val activeBuild: BlasterBuild,
    val rotationYawDeg: Float = -24f,
    val rotationPitchDeg: Float = 8f,
    val zoomScale: Float = 1.0f,
    val backend: RenderBackend = RenderBackend.STANDARD_NON_AR,
)
