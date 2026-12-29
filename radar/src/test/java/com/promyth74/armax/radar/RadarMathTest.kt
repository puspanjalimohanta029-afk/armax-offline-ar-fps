package com.promyth74.armax.radar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarMathTest {
    @Test
    fun normalizesRelativeBearingCorrectly() {
        assertEquals(90f, DamageDirectionCalculator.relativeBearingDeg(10f, 100f), 0.01f)
        assertEquals(-90f, DamageDirectionCalculator.relativeBearingDeg(100f, 10f), 0.01f)
        assertEquals(-170f, DamageDirectionCalculator.relativeBearingDeg(10f, 200f), 0.01f)
        assertTrue(DamageDirectionCalculator.isThreatBehind(-170f))
    }
}
