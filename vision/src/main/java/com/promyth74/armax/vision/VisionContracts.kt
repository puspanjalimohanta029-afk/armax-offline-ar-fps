package com.promyth74.armax.vision

import kotlin.math.max

/**
 * Scope housing visual style for authentic Light Wars AR + BGMI holographic optics.
 */
enum class ScopeHousingStyle {
    IRON,
    RED_DOT_HOLO,
    TACTICAL_MID,
    SNIPER_SCOPE,
}

/**
 * Optic zoom tiers matching Light Wars AR + BGMI:
 * Iron (1.0x), Red Dot/Holo (1.25x), 2x, 3x, 4x, 6x, and 8x.
 */
enum class ScopeZoomTier(
    val label: String,
    val ratio: Float,
    val gyroScale: Float,
    val hasSway: Boolean,
    val housing: ScopeHousingStyle,
) {
    IRON_1X("1x", 1.0f, 1.0f, false, ScopeHousingStyle.IRON),
    HOLO_1_25X("1.25x", 1.25f, 0.90f, false, ScopeHousingStyle.RED_DOT_HOLO),
    TACTICAL_2X("2x", 2.0f, 0.75f, false, ScopeHousingStyle.TACTICAL_MID),
    TACTICAL_3X("3x", 3.0f, 0.65f, false, ScopeHousingStyle.TACTICAL_MID),
    MARKSMAN_4X("4x", 4.0f, 0.52f, true, ScopeHousingStyle.SNIPER_SCOPE),
    RECON_6X("6x", 6.0f, 0.36f, true, ScopeHousingStyle.SNIPER_SCOPE),
    LONGSHOT_8X("8x", 8.0f, 0.24f, true, ScopeHousingStyle.SNIPER_SCOPE);

    fun clampToDevice(minZoomRatio: Float, maxZoomRatio: Float): Float =
        ratio.coerceIn(minZoomRatio, maxZoomRatio)

    /**
     * Computes hybrid zoom blending hardware CameraX zoom with clean digital Canvas crop zoom
     * whenever the device's hardware maxZoomRatio is lower than 6x/8x.
     */
    fun computeHybridZoom(minZoomRatio: Float, maxZoomRatio: Float): HybridZoomResult {
        val safeMax = max(maxZoomRatio, minZoomRatio.coerceAtLeast(1.0f))
        val hw = ratio.coerceIn(minZoomRatio.coerceAtLeast(1.0f), safeMax)
        val digitalCrop = if (ratio > hw && hw > 0f) (ratio / hw).coerceIn(1.0f, 3.0f) else 1.0f
        return HybridZoomResult(
            targetZoom = ratio,
            hardwareZoom = hw,
            digitalCropScale = digitalCrop,
        )
    }
}

data class HybridZoomResult(
    val targetZoom: Float,
    val hardwareZoom: Float,
    val digitalCropScale: Float,
)

/**
 * Normalized landmark coordinate from MediaPipe Pose Landmarker (0..1 image space).
 */
data class PosePoint(
    val x: Float,
    val y: Float,
    val visibility: Float = 1.0f,
    val presence: Float = 1.0f,
) {
    val confidence: Float
        get() = minOf(visibility, presence)
}

enum class HitZone(val label: String, val damageMultiplier: Float) {
    HEADSHOT("HEADSHOT", 2.25f),
    TORSO("TORSO", 1.0f),
    LIMBS("LIMBS", 0.75f),
    MISS("MISS", 0f),
}

data class PoseHitBox(
    val normalizedX: Float,
    val normalizedY: Float,
    val confidence: Float,
    val isHeadshot: Boolean,
)

data class TargetBounds(
    val headCenterX: Float,
    val headCenterY: Float,
    val headRadius: Float,
    val torsoQuad: List<PosePoint>,
    val limbSegments: List<Pair<PosePoint, PosePoint>>,
    val estimatedDistanceMeters: Float,
    val avgConfidence: Float,
)

data class HitEvaluationResult(
    val zone: HitZone,
    val damageMultiplier: Float,
    val hitPointX: Float,
    val hitPointY: Float,
    val confidence: Float,
    val blockedByHitStun: Boolean = false,
) {
    val isHit: Boolean
        get() = zone != HitZone.MISS && !blockedByHitStun
}

/**
 * Configuration contract for MediaPipe Pose Landmarker LIVE_STREAM mode
 * inspired by google-ai-edge/mediapipe-samples. ZERO network downloads.
 */
data class PoseDetectorConfig(
    val modelAssetPath: String = "models/pose_landmarker_lite.task",
    val minDetectionConfidence: Float = 0.55f,
    val minTrackingConfidence: Float = 0.50f,
    val minPresenceConfidence: Float = 0.50f,
    val maxNumPoses: Int = 2,
    val idleFps: Int = 15,
    val activeFps: Int = 30,
)

enum class ThermalModeState(val label: String, val targetFps: Int) {
    IDLE_SAVING("15 FPS IDLE", 15),
    COMBAT_BOOST("30 FPS ACTIVE", 30),
    FULL_PERFORMANCE("30 FPS FULL", 30),
}

/**
 * Thermal & Battery Saver ("OPPO F11 Mode"):
 * Throttles MediaPipe inference to 15 FPS when idle, and instantly ramps to 30 FPS
 * the millisecond the player taps ADS/Scope or Fire (with a smooth cooldown hold).
 */
class PoseThermalController(
    private val idleIntervalMs: Long = 66L, // ~15 FPS
    private val activeIntervalMs: Long = 33L, // ~30 FPS
    private val boostHoldMs: Long = 1800L,
) {
    private var lastBoostTriggerMs: Long = -10_000L
    private var lastInferenceMs: Long = -10_000L

    fun onCombatAction(nowMs: Long) {
        lastBoostTriggerMs = nowMs
    }

    fun currentState(nowMs: Long, thermalSaverEnabled: Boolean, isAdsActive: Boolean): ThermalModeState {
        if (!thermalSaverEnabled) return ThermalModeState.FULL_PERFORMANCE
        val boosted = isAdsActive || (nowMs - lastBoostTriggerMs) <= boostHoldMs
        return if (boosted) ThermalModeState.COMBAT_BOOST else ThermalModeState.IDLE_SAVING
    }

    fun shouldAnalyzeFrame(
        nowMs: Long,
        thermalSaverEnabled: Boolean,
        isAdsActive: Boolean,
    ): Boolean {
        val state = currentState(nowMs, thermalSaverEnabled, isAdsActive)
        val requiredInterval = if (state == ThermalModeState.IDLE_SAVING) idleIntervalMs else activeIntervalMs
        if (nowMs - lastInferenceMs >= requiredInterval) {
            lastInferenceMs = nowMs
            return true
        }
        return false
    }
}
