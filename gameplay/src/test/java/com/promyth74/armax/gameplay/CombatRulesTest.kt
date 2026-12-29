package com.promyth74.armax.gameplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatRulesTest {
    @Test
    fun hitStunBlocksRapidFollowupDamageWithin600ms() {
        val start = CombatantVitals(hp = 100, shield = 0, lastHitTimestampMs = 0L)
        val firstHit = CombatRules.applyDamage(start, rawDamage = 30, nowMs = 1000L)
        assertEquals(70, firstHit.hp)

        val blocked = CombatRules.applyDamage(firstHit, rawDamage = 30, nowMs = 1400L)
        assertEquals(70, blocked.hp)

        val secondHit = CombatRules.applyDamage(blocked, rawDamage = 30, nowMs = 1650L)
        assertEquals(40, secondHit.hp)
    }

    @Test
    fun dbnoTriggersBeforeEliminationWhenEnabled() {
        val start = CombatantVitals(hp = 20, shield = 0)
        val knocked = CombatRules.applyDamage(start, 35, nowMs = 2000L, supportsDbno = true)
        assertTrue(knocked.isDbno)
        assertFalse(knocked.isEliminated)

        val eliminated = CombatRules.applyDamage(knocked, 35, nowMs = 3000L, supportsDbno = true)
        assertTrue(eliminated.isEliminated)
    }

    @Test
    fun safeZoneDetectsInsideAndOutside() {
        val zone = SafeZoneState(phase = 1, centerX = 0f, centerY = 0f, radiusMeters = 25f)
        assertTrue(zone.isInside(10f, 10f))
        assertFalse(zone.isInside(30f, 0f))
    }
}
