package com.promyth74.armax.vision

import com.promyth74.armax.core.TeamColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionUnitTest {

    private fun syntheticStandingPose(): List<PosePoint> {
        val pts = MutableList(33) { PosePoint(0.5f, 0.5f, 0.95f, 0.95f) }
        // Head landmarks 0..10 centered around (0.50, 0.25)
        for (i in 0..10) {
            pts[i] = PosePoint(0.50f + (i - 5) * 0.005f, 0.25f, 0.95f, 0.95f)
        }
        // Shoulders (11, 12) width = 0.16
        pts[11] = PosePoint(0.42f, 0.36f, 0.95f, 0.95f)
        pts[12] = PosePoint(0.58f, 0.36f, 0.95f, 0.95f)
        // Elbows & wrists (13..16)
        pts[13] = PosePoint(0.36f, 0.48f, 0.95f, 0.95f)
        pts[14] = PosePoint(0.64f, 0.48f, 0.95f, 0.95f)
        pts[15] = PosePoint(0.34f, 0.60f, 0.95f, 0.95f)
        pts[16] = PosePoint(0.66f, 0.60f, 0.95f, 0.95f)
        // Hips (23, 24)
        pts[23] = PosePoint(0.44f, 0.62f, 0.95f, 0.95f)
        pts[24] = PosePoint(0.56f, 0.62f, 0.95f, 0.95f)
        // Knees & ankles (25..28)
        pts[25] = PosePoint(0.44f, 0.76f, 0.95f, 0.95f)
        pts[26] = PosePoint(0.56f, 0.76f, 0.95f, 0.95f)
        pts[27] = PosePoint(0.44f, 0.90f, 0.95f, 0.95f)
        pts[28] = PosePoint(0.56f, 0.90f, 0.95f, 0.95f)
        return pts
    }

    @Test
    fun headshotTorsoLimbAndMissZonesResolveCorrectly() {
        val pose = syntheticStandingPose()
        val head = HitBoxEvaluator.evaluateShot(pose, 0.50f, 0.25f, nowMs = 2000L, lastHitTimestampMs = 0L)
        assertEquals(HitZone.HEADSHOT, head.zone)
        assertEquals(2.25f, head.damageMultiplier, 0.01f)

        val torso = HitBoxEvaluator.evaluateShot(pose, 0.50f, 0.48f, nowMs = 2000L, lastHitTimestampMs = 0L)
        assertEquals(HitZone.TORSO, torso.zone)
        assertEquals(1.0f, torso.damageMultiplier, 0.01f)

        val limb = HitBoxEvaluator.evaluateShot(pose, 0.35f, 0.54f, nowMs = 2000L, lastHitTimestampMs = 0L)
        assertEquals(HitZone.LIMBS, limb.zone)
        assertEquals(0.75f, limb.damageMultiplier, 0.01f)

        val miss = HitBoxEvaluator.evaluateShot(pose, 0.05f, 0.05f, nowMs = 2000L, lastHitTimestampMs = 0L)
        assertEquals(HitZone.MISS, miss.zone)
        assertFalse(miss.isHit)
    }

    @Test
    fun hitStunBlocksRapidRepeatHitsWithin600ms() {
        val pose = syntheticStandingPose()
        val blocked = HitBoxEvaluator.evaluateShot(pose, 0.50f, 0.48f, nowMs = 1400L, lastHitTimestampMs = 1000L)
        assertTrue(blocked.blockedByHitStun)
        assertFalse(blocked.isHit)
    }

    @Test
    fun hsvClassifierHandlesRedWrapAroundAndBlocksFriendlyFire() {
        val redShot = TeamColorClassifier.classifyAverageRgb(
            avgR = 230, avgG = 35, avgB = 45,
            shooterTeam = TeamColor.RED,
        )
        assertEquals(TeamColor.RED, redShot.detectedTeam)
        assertTrue(redShot.isFriendlyFireBlocked)

        val blueEnemy = TeamColorClassifier.classifyAverageRgb(
            avgR = 30, avgG = 110, avgB = 235,
            shooterTeam = TeamColor.RED,
        )
        assertEquals(TeamColor.BLUE, blueEnemy.detectedTeam)
        assertFalse(blueEnemy.isFriendlyFireBlocked)

        val neutralWall = TeamColorClassifier.classifyAverageRgb(
            avgR = 140, avgG = 140, avgB = 138,
            shooterTeam = TeamColor.RED,
        )
        assertEquals(TeamColor.NONE, neutralWall.detectedTeam)
        assertFalse(neutralWall.isFriendlyFireBlocked)
    }

    @Test
    fun hybridZoomBlendsHardwareAndDigitalCropCleanly() {
        val result = ScopeZoomTier.LONGSHOT_8X.computeHybridZoom(minZoomRatio = 1.0f, maxZoomRatio = 4.0f)
        assertEquals(4.0f, result.hardwareZoom, 0.01f)
        assertEquals(2.0f, result.digitalCropScale, 0.01f)

        val holo = ScopeZoomTier.HOLO_1_25X.computeHybridZoom(minZoomRatio = 1.0f, maxZoomRatio = 4.0f)
        assertEquals(1.25f, holo.hardwareZoom, 0.01f)
        assertEquals(1.0f, holo.digitalCropScale, 0.01f)
    }

    @Test
    fun thermalControllerThrottlesIdleTo15FpsAndBoostsOnCombat() {
        val controller = PoseThermalController()
        assertEquals(ThermalModeState.IDLE_SAVING, controller.currentState(0L, true, false))
        assertTrue(controller.shouldAnalyzeFrame(100L, true, false))
        assertFalse(controller.shouldAnalyzeFrame(130L, true, false)) // 30ms < 66ms idle
        assertTrue(controller.shouldAnalyzeFrame(170L, true, false)) // 70ms >= 66ms idle

        controller.onCombatAction(200L)
        assertEquals(ThermalModeState.COMBAT_BOOST, controller.currentState(250L, true, false))
        assertTrue(controller.shouldAnalyzeFrame(210L, true, false)) // 40ms >= 33ms active
    }
}
