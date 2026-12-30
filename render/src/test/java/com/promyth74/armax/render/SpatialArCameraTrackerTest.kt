package com.promyth74.armax.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SpatialArCameraTrackerTest {

    private fun yawCameraMatrix(yawDegRight: Float): FloatArray {
        // Rotating camera RIGHT around +Y means negative right-hand angle
        val rad = Math.toRadians((-yawDegRight).toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return floatArrayOf(
            c, 0f, -s, 0f,
            0f, 1f, 0f, 0f,
            s, 0f, c, 0f,
            0f, 0f, 0f, 1f,
        )
    }

    @Test
    fun turningRightMovesFixedNorthEnemyOffLeftEdgeAndBehind() {
        val enemyX = 0f
        val enemyY = 0f
        val enemyZ = -8f

        // Looking straight ahead (0 deg)
        val center = SpatialArMath.projectWorldPoint(enemyX, enemyY, enemyZ, yawCameraMatrix(0f), 56f, 16f / 9f)
        assertTrue("Enemy straight ahead must be visible", center.visible)
        assertFalse(center.isBehind)
        assertEquals(0.5f, center.screenX, 0.01f)
        assertEquals(0.5f, center.screenY, 0.01f)
        assertEquals(8.0f, center.distanceMeters, 0.01f)

        // Turn phone 90 deg RIGHT -> enemy slides completely OFF LEFT edge
        val turned90 = SpatialArMath.projectWorldPoint(enemyX, enemyY, enemyZ, yawCameraMatrix(90f), 56f, 16f / 9f)
        assertFalse("Enemy at 0 deg must be off-screen when facing 90 deg right", turned90.visible)
        assertTrue("Enemy should lie to the LEFT (-90 deg)", turned90.relativeAzimuthDeg < -80f)

        // Turn phone 180 deg -> enemy is BEHIND player
        val turned180 = SpatialArMath.projectWorldPoint(enemyX, enemyY, enemyZ, yawCameraMatrix(180f), 56f, 16f / 9f)
        assertFalse(turned180.visible)
        assertTrue("Enemy must be marked isBehind at 180 deg", turned180.isBehind)
        assertTrue(kotlin.math.abs(turned180.relativeAzimuthDeg) > 170f)
    }

    @Test
    fun slerpFilterConvergesSmoothly() {
        val cur = floatArrayOf(1f, 0f, 0f, 0f)
        val target = floatArrayOf(cos(0.5f), 0f, sin(0.5f), 0f)
        repeat(15) { SpatialArMath.slerpQuatInPlace(cur, target, 0.25f) }
        assertEquals(target[0], cur[0], 0.02f)
        assertEquals(target[2], cur[2], 0.02f)
    }
}
