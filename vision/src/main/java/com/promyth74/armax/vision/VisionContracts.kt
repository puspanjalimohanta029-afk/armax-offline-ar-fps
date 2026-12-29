package com.promyth74.armax.vision

/**
 * Optic zoom tiers matching BGMI-style 1x/2x/4x/6x/8x scopes mapped to CameraX setZoomRatio().
 */
enum class ScopeZoomTier(val label: String, val ratio: Float, val gyroScale: Float) {
    IRON_1X("1x", 1.0f, 1.0f),
    TACTICAL_2X("2x", 2.0f, 0.75f),
    MARKSMAN_4X("4x", 4.0f, 0.55f),
    RECON_6X("6x", 6.0f, 0.38f),
    LONGSHOT_8X("8x", 8.0f, 0.25f);

    fun clampToDevice(minZoomRatio: Float, maxZoomRatio: Float): Float =
        ratio.coerceIn(minZoomRatio, maxZoomRatio)
}

data class PoseHitBox(
    val normalizedX: Float,
    val normalizedY: Float,
    val confidence: Float,
    val isHeadshot: Boolean,
)

/**
 * Configuration contract for MediaPipe Pose Landmarker LIVE_STREAM mode
 * inspired by google-ai-edge/mediapipe-samples.
 */
data class PoseDetectorConfig(
    val modelAssetPath: String = "pose_landmarker_lite.task",
    val minDetectionConfidence: Float = 0.55f,
    val minTrackingConfidence: Float = 0.50f,
    val maxNumPoses: Int = 2,
    val analysisIntervalMs: Long = 50L,
)
