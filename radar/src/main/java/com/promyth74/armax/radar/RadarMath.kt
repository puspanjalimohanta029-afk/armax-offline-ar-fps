package com.promyth74.armax.radar

import kotlin.math.abs

/**
 * Pure-Kotlin bearing math for radar blips and laser-tag directional damage arrows.
 */
object DamageDirectionCalculator {
    /**
     * Normalizes signed relative angle between player heading and incoming attacker bearing
     * into [-180, 180] degrees (0 = dead ahead, +90 = right, -90 = left, ±180 = behind).
     */
    fun relativeBearingDeg(playerHeadingDeg: Float, attackerBearingDeg: Float): Float {
        var delta = (attackerBearingDeg - playerHeadingDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    fun isThreatBehind(relativeDeg: Float): Boolean = abs(relativeDeg) >= 135f
}
