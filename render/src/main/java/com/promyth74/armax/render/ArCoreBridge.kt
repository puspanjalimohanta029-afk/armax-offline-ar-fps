package com.promyth74.armax.render

import android.content.Context
import com.google.ar.core.ArCoreApk
import kotlin.math.abs

enum class ArCoreRuntimeStatus(val label: String) {
    SUPPORTED_READY("ARCORE PLANE ANCHOR"),
    SUPPORTED_NOT_INSTALLED("ARCORE AVAILABLE"),
    UNSUPPORTED("3DOF IMU VIRTUAL WORLD"),
    CHECKING("CHECKING ARCORE..."),
}

enum class WorldEntityKind(val label: String, val colorHex: Long) {
    BOT_OPERATOR("BOT", 0xFF00F5D4),
    DRONE("DRONE", 0xFFFF4655),
    ZOMBIE("ZOMBIE", 0xFF76FF03),
    SUPPLY_CRATE("SUPPLY CRATE", 0xFFFFD426),
    RECALL_TOWER("RECALL TOWER", 0xFF4FC3F7),
}

data class WorldAnchorEntity(
    val id: String,
    val kind: WorldEntityKind,
    val label: String,
    val worldAzimuthDeg: Float,
    val distanceMeters: Float,
    val elevationRatio: Float = 0.48f, // 0..1 screen height anchor
    val hp: Int = 100,
)

data class ProjectedWorldMarker(
    val entity: WorldAnchorEntity,
    val screenX: Float, // 0..1 normalized landscape X
    val screenY: Float, // 0..1 normalized landscape Y
    val scale: Float,   // optical depth scale factor
    val visible: Boolean,
)

/**
 * Dual-tier ARCore / 3DoF IMU Virtual World bridge:
 * - Queries ArCoreApk.getInstance().checkAvailability(context) at runtime (zero crashes on OPPO F11).
 * - When ARCore is supported AND enabled in Settings -> reports SUPPORTED_READY for plane-anchored entities.
 * - When ARCore is unavailable OR toggled OFF -> projects the exact same Drones, Zombies, Supply Crates,
 *   and Recall Towers using calibrated 3DoF compass/gyro angular bearing + optical depth scaling.
 */
object ArCoreBridge {

    fun checkStatus(context: Context, userEnabled: Boolean): ArCoreRuntimeStatus {
        if (!userEnabled) return ArCoreRuntimeStatus.UNSUPPORTED
        return runCatching {
            when (ArCoreApk.getInstance().checkAvailability(context)) {
                ArCoreApk.Availability.SUPPORTED_INSTALLED -> ArCoreRuntimeStatus.SUPPORTED_READY
                ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD,
                ArCoreApk.Availability.SUPPORTED_NOT_INSTALLED,
                -> ArCoreRuntimeStatus.SUPPORTED_NOT_INSTALLED
                ArCoreApk.Availability.UNKNOWN_CHECKING -> ArCoreRuntimeStatus.CHECKING
                else -> ArCoreRuntimeStatus.UNSUPPORTED
            }
        }.getOrDefault(ArCoreRuntimeStatus.UNSUPPORTED)
    }

    val starterWorldEntities: List<WorldAnchorEntity> = listOf(
        WorldAnchorEntity("dr_1", WorldEntityKind.DRONE, "SCOUT DRONE", 25f, 14f, 0.34f, 80),
        WorldAnchorEntity("zb_1", WorldEntityKind.ZOMBIE, "HOLLOW RUNNER", 340f, 11f, 0.56f, 120),
        WorldAnchorEntity("cr_1", WorldEntityKind.SUPPLY_CRATE, "AIRDROP CRATE", 105f, 22f, 0.58f, 999),
        WorldAnchorEntity("rt_1", WorldEntityKind.RECALL_TOWER, "RECALL TOWER", 215f, 28f, 0.44f, 999),
    )

    /**
     * Projects world-anchored entities onto normalized landscape camera coordinates
     * using calibrated compass heading & horizontal FOV (default ~64°).
     */
    fun projectEntityToViewport(
        entity: WorldAnchorEntity,
        playerHeadingDeg: Float,
        horizontalFovDeg: Float = 64f,
    ): ProjectedWorldMarker {
        var rel = (entity.worldAzimuthDeg - playerHeadingDeg) % 360f
        if (rel > 180f) rel -= 360f
        if (rel < -180f) rel += 360f

        val halfFov = (horizontalFovDeg / 2f).coerceAtLeast(10f)
        val visible = abs(rel) <= halfFov
        val normX = 0.5f + (rel / horizontalFovDeg)
        val depthScale = (14f / entity.distanceMeters.coerceAtLeast(4f)).coerceIn(0.45f, 1.85f)
        return ProjectedWorldMarker(
            entity = entity,
            screenX = normX,
            screenY = entity.elevationRatio,
            scale = depthScale,
            visible = visible,
        )
    }
}
