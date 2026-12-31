package com.promyth74.armax.vision

import com.promyth74.armax.core.ArmaxBrand
import kotlin.math.hypot
import kotlin.math.max

/**
 * Pure-Kotlin markerless hit detection engine mapping normalized MediaPipe Pose landmarks (0..32)
 * into landscape screen-space hitboxes:
 * - Headshot Zone (2.25x damage): Bounding circle around landmarks 0..10 padded by 15% of shoulder width
 * - Torso Hitbox (1.0x damage): Convex quadrilateral formed by shoulders (11, 12) & hips (23, 24)
 * - Limbs Hitbox (0.75x damage): Capsule segments for arms (11-13-15, 12-14-16) & legs (23-25-27, 24-26-28)
 */
object HitBoxEvaluator {

    private const val HEAD_PADDING_SHOULDER_FRACTION = 0.20f
    private const val TORSO_OUTWARD_PADDING_FRACTION = 0.10f
    private const val LIMB_RADIUS_SHOULDER_FRACTION = 0.18f
    private const val AVG_SHOULDER_WIDTH_METERS = 0.42f
    private const val APPROX_HORIZONTAL_FOV_SCALE = 1.05f

    private val LIMB_INDEX_PAIRS = listOf(
        11 to 13, 13 to 15, // Left arm
        12 to 14, 14 to 16, // Right arm
        23 to 25, 25 to 27, // Left leg
        24 to 26, 26 to 28, // Right leg
    )

    fun extractTargetBounds(
        landmarks: List<PosePoint>,
        minConfidence: Float = 0.50f,
    ): TargetBounds? {
        if (landmarks.size < 29) return null

        val lShoulder = landmarks[11]
        val rShoulder = landmarks[12]
        val lHip = landmarks[23]
        val rHip = landmarks[24]

        val rawTorso = listOf(lShoulder, rShoulder, rHip, lHip)
        val coreConfidence = rawTorso.map { it.confidence }.average().toFloat()
        if (coreConfidence < minConfidence) return null

        // Pad torso quad outward by 10% around its centroid for responsive mobile AR hit registration
        val tCx = rawTorso.map { it.x }.average().toFloat()
        val tCy = rawTorso.map { it.y }.average().toFloat()
        val padScale = 1f + TORSO_OUTWARD_PADDING_FRACTION
        val torsoCore = rawTorso.map { pt ->
            pt.copy(
                x = (tCx + (pt.x - tCx) * padScale).coerceIn(0f, 1f),
                y = (tCy + (pt.y - tCy) * padScale).coerceIn(0f, 1f),
            )
        }

        val shoulderWidth = hypot(
            (rShoulder.x - lShoulder.x).toDouble(),
            (rShoulder.y - lShoulder.y).toDouble(),
        ).toFloat().coerceAtLeast(0.04f)

        // Head bounding circle around landmarks 0..10 padded by 20% of shoulder width
        val headPoints = landmarks.subList(0, 11).filter { it.confidence >= minConfidence * 0.8f }
            .ifEmpty { listOf(landmarks[0]) }
        val headCx = headPoints.map { it.x }.average().toFloat()
        val headCy = headPoints.map { it.y }.average().toFloat()
        val maxHeadDist = headPoints.maxOfOrNull {
            hypot((it.x - headCx).toDouble(), (it.y - headCy).toDouble()).toFloat()
        } ?: (shoulderWidth * 0.28f)
        val headRadius = max(maxHeadDist, shoulderWidth * 0.22f) + (shoulderWidth * HEAD_PADDING_SHOULDER_FRACTION)

        val limbSegments = LIMB_INDEX_PAIRS.mapNotNull { (aIdx, bIdx) ->
            val a = landmarks[aIdx]
            val b = landmarks[bIdx]
            if (a.confidence >= minConfidence * 0.75f && b.confidence >= minConfidence * 0.75f) {
                a to b
            } else {
                null
            }
        }

        // Optical pinhole distance estimate based on shoulder angular span
        val estimatedDistM = ((AVG_SHOULDER_WIDTH_METERS / shoulderWidth) * APPROX_HORIZONTAL_FOV_SCALE)
            .coerceIn(1.2f, 95f)

        return TargetBounds(
            headCenterX = headCx,
            headCenterY = headCy,
            headRadius = headRadius,
            torsoQuad = torsoCore,
            limbSegments = limbSegments,
            estimatedDistanceMeters = estimatedDistM,
            avgConfidence = coreConfidence,
        )
    }

    fun evaluateShot(
        landmarks: List<PosePoint>,
        crosshairX: Float,
        crosshairY: Float,
        nowMs: Long,
        lastHitTimestampMs: Long,
        hitStunEnabled: Boolean = true,
        minConfidence: Float = 0.55f,
    ): HitEvaluationResult {
        if (hitStunEnabled && (nowMs - lastHitTimestampMs) < ArmaxBrand.HIT_STUN_MS) {
            return HitEvaluationResult(
                zone = HitZone.MISS,
                damageMultiplier = 0f,
                hitPointX = crosshairX,
                hitPointY = crosshairY,
                confidence = 0f,
                blockedByHitStun = true,
            )
        }

        val bounds = extractTargetBounds(landmarks, minConfidence = minConfidence)
            ?: return HitEvaluationResult(HitZone.MISS, 0f, crosshairX, crosshairY, 0f)

        // Priority 1: Headshot circle
        val headDist = hypot(
            (crosshairX - bounds.headCenterX).toDouble(),
            (crosshairY - bounds.headCenterY).toDouble(),
        ).toFloat()
        if (headDist <= bounds.headRadius) {
            return HitEvaluationResult(
                zone = HitZone.HEADSHOT,
                damageMultiplier = HitZone.HEADSHOT.damageMultiplier,
                hitPointX = crosshairX,
                hitPointY = crosshairY,
                confidence = bounds.avgConfidence,
            )
        }

        // Priority 2: Convex torso quadrilateral (11, 12, 24, 23)
        if (isPointInPolygon(crosshairX, crosshairY, bounds.torsoQuad)) {
            return HitEvaluationResult(
                zone = HitZone.TORSO,
                damageMultiplier = HitZone.TORSO.damageMultiplier,
                hitPointX = crosshairX,
                hitPointY = crosshairY,
                confidence = bounds.avgConfidence,
            )
        }

        // Priority 3: Limb segments (arms & legs)
        val shoulderWidth = hypot(
            (bounds.torsoQuad[1].x - bounds.torsoQuad[0].x).toDouble(),
            (bounds.torsoQuad[1].y - bounds.torsoQuad[0].y).toDouble(),
        ).toFloat().coerceAtLeast(0.04f)
        val limbHitRadius = (shoulderWidth * LIMB_RADIUS_SHOULDER_FRACTION).coerceAtLeast(0.025f)

        for ((a, b) in bounds.limbSegments) {
            if (distancePointToSegment(crosshairX, crosshairY, a.x, a.y, b.x, b.y) <= limbHitRadius) {
                return HitEvaluationResult(
                    zone = HitZone.LIMBS,
                    damageMultiplier = HitZone.LIMBS.damageMultiplier,
                    hitPointX = crosshairX,
                    hitPointY = crosshairY,
                    confidence = bounds.avgConfidence,
                )
            }
        }

        return HitEvaluationResult(HitZone.MISS, 0f, crosshairX, crosshairY, bounds.avgConfidence)
    }

    internal fun isPointInPolygon(px: Float, py: Float, quad: List<PosePoint>): Boolean {
        if (quad.size < 3) return false
        var inside = false
        var j = quad.size - 1
        for (i in quad.indices) {
            val xi = quad[i].x
            val yi = quad[i].y
            val xj = quad[j].x
            val yj = quad[j].y
            val intersects = ((yi > py) != (yj > py)) &&
                (px < (xj - xi) * (py - yi) / ((yj - yi).takeIf { it != 0f } ?: 1e-6f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    internal fun distancePointToSegment(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        if (abLenSq <= 1e-8f) {
            return hypot((px - ax).toDouble(), (py - ay).toDouble()).toFloat()
        }
        val t = (((px - ax) * abx + (py - ay) * aby) / abLenSq).coerceIn(0f, 1f)
        val cx = ax + t * abx
        val cy = ay + t * aby
        return hypot((px - cx).toDouble(), (py - cy).toDouble()).toFloat()
    }
}
