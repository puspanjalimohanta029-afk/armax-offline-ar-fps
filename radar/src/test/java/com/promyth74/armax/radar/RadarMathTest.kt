package com.promyth74.armax.radar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarMathTest {

    @Test
    fun relativeBearingNormalizesAcrossZeroAnd360() {
        assertEquals(0f, DamageDirectionCalculator.relativeBearingDeg(10f, 10f), 0.1f)
        assertEquals(90f, DamageDirectionCalculator.relativeBearingDeg(0f, 90f), 0.1f)
        assertEquals(-20f, DamageDirectionCalculator.relativeBearingDeg(10f, 350f), 0.1f)
        assertTrue(DamageDirectionCalculator.isThreatBehind(170f))
        assertFalse(DamageDirectionCalculator.isThreatBehind(45f))
    }

    @Test
    fun haversineAndBearingAreAccurate() {
        // ~111.2m per 0.001 degree latitude
        val dist = DamageDirectionCalculator.haversineDistanceMeters(28.6139, 77.2090, 28.6149, 77.2090)
        assertTrue("Expected ~111m, got $dist", dist in 105f..118f)

        val bearingNorth = DamageDirectionCalculator.forwardBearingDeg(28.6139, 77.2090, 28.6149, 77.2090)
        assertTrue("Expected ~0 deg North, got $bearingNorth", bearingNorth < 2f || bearingNorth > 358f)

        val bearingEast = DamageDirectionCalculator.forwardBearingDeg(0.0, 0.0, 0.0, 0.001)
        assertEquals(90f, bearingEast, 1.0f)
    }

    @Test
    fun radarProjectionPlacesTargetsCorrectlyAndClampsFarBlips() {
        val nearAhead = RadarBlip("b1", "ALLY", RadarBlipType.TEAMMATE, 25f, 0f)
        val pt = DamageDirectionCalculator.projectToRadar(0f, nearAhead, radarRangeMeters = 50f)
        assertEquals(0f, pt.x, 0.05f)
        assertEquals(-0.5f, pt.y, 0.05f)
        assertFalse(pt.clampedToEdge)

        val farRight = RadarBlip("b2", "DROP", RadarBlipType.AIRDROP, 120f, 90f)
        val ptFar = DamageDirectionCalculator.projectToRadar(0f, farRight, radarRangeMeters = 50f)
        assertTrue(ptFar.clampedToEdge)
        assertTrue(ptFar.x > 0.85f)
    }
}
