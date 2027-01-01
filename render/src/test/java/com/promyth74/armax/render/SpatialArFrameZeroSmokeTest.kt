package com.promyth74.armax.render

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies SpatialArMath.projectWorldPoint never throws or emits NaN/Inf on Frame 0
 * (0x0 viewport / aspectRatio=0f, short matrix, or uninitialized NaN sensor matrix).
 */
class SpatialArFrameZeroSmokeTest {

    @Test
    fun zeroViewportAndInvalidMatricesFailSafely() {
        val identity = FloatArray(16).apply {
            this[0] = 1f; this[5] = 1f; this[10] = 1f; this[15] = 1f
        }
        val zeroAspect = SpatialArMath.projectWorldPoint(0f, 0f, -8f, identity, 56f, 0f)
        assertFalse("Zero aspectRatio must return visible=false", zeroAspect.visible)
        assertTrue(zeroAspect.screenX.isFinite() && zeroAspect.screenY.isFinite())

        val nanMat = FloatArray(16) { Float.NaN }
        val nanProj = SpatialArMath.projectWorldPoint(0f, 0f, -8f, nanMat, 56f, 16f / 9f)
        assertFalse("NaN camera matrix must return visible=false", nanProj.visible)
        assertTrue(nanProj.screenX.isFinite() && nanProj.screenY.isFinite())

        val shortMat = FloatArray(4)
        val shortProj = SpatialArMath.projectWorldPoint(0f, 0f, -8f, shortMat, 56f, 16f / 9f)
        assertFalse("Short camera matrix must return visible=false", shortProj.visible)

        val originProj = SpatialArMath.projectWorldPoint(0f, 0f, 0f, identity, 56f, 16f / 9f)
        assertTrue(originProj.distanceMeters.isFinite() && originProj.screenX.isFinite() && originProj.screenY.isFinite())
    }
}
