package com.promyth74.armax.radar

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class RadarBlipType(val label: String, val colorHex: Long) {
    TEAMMATE("ALLY", 0xFF2CE59B),
    ENEMY("HOSTILE", 0xFFFF4655),
    KNOCKED("DOWN", 0xFFFF7043),
    AIRDROP("DROP", 0xFFFFD426),
    RECALL_TOWER("TOWER", 0xFF4FC3F7),
    SAFE_ZONE("ZONE", 0xFFFFFFFF),
}

data class RadarBlip(
    val id: String,
    val label: String,
    val type: RadarBlipType,
    val distanceMeters: Float,
    val absoluteBearingDeg: Float,
)

data class PolarRadarPoint(
    val x: Float, // -1..1
    val y: Float, // -1..1 (negative = ahead/up)
    val clampedToEdge: Boolean,
)

/**
 * Pure-Kotlin Haversine GPS distance, forward bearing, polar Mini UAV Radar projection,
 * and laser-tag directional damage arrow math.
 */
object DamageDirectionCalculator {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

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

    /**
     * Computes great-circle distance in meters using the Haversine formula.
     */
    fun haversineDistanceMeters(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
    ): Float {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2.0) * sin(dLng / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return (EARTH_RADIUS_METERS * c).toFloat()
    }

    /**
     * Computes forward azimuth bearing in degrees [0, 360) from (lat1, lng1) to (lat2, lng2).
     */
    fun forwardBearingDeg(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
    ): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLng = Math.toRadians(lng2 - lng1)
        val y = sin(dLng) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLng)
        val deg = Math.toDegrees(atan2(y, x)).toFloat()
        return (deg + 360f) % 360f
    }

    /**
     * Projects a target into normalized Mini UAV Sweep Radar space (-1..1).
     */
    fun projectToRadar(
        playerHeadingDeg: Float,
        blip: RadarBlip,
        radarRangeMeters: Float = 50f,
    ): PolarRadarPoint {
        val relRad = Math.toRadians(relativeBearingDeg(playerHeadingDeg, blip.absoluteBearingDeg).toDouble())
        val rawNorm = blip.distanceMeters / radarRangeMeters.coerceAtLeast(1f)
        val clamped = rawNorm > 1f
        val r = rawNorm.coerceIn(0f, 0.94f)
        return PolarRadarPoint(
            x = (sin(relRad) * r).toFloat(),
            y = (-cos(relRad) * r).toFloat(),
            clampedToEdge = clamped,
        )
    }
}
