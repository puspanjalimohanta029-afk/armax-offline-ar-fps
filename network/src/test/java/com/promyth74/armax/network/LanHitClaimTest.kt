package com.promyth74.armax.network

import com.promyth74.armax.core.TeamColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanHitClaimTest {

    @Test
    fun resolvesNearestEnemyOrDirect1v1FallbackAndBlocksFriendlyFire() {
        val shooter = LanPlayerState(
            playerId = "p1",
            callsign = "ALPHA",
            team = TeamColor.RED,
            headingDeg = 0f,
            lat = 20.0,
            lng = 85.0,
        )
        val teammate = LanPlayerState(
            playerId = "p2",
            callsign = "BRAVO",
            team = TeamColor.RED,
            headingDeg = 0f,
            lat = 20.0001,
            lng = 85.0,
        )
        val enemy = LanPlayerState(
            playerId = "p3",
            callsign = "CHARLIE",
            team = TeamColor.BLUE,
            headingDeg = 180f,
            lat = 20.00012,
            lng = 85.0,
        )

        val resolved = AuthoritativeShotValidator.resolveTargetByBearingOrFallback(
            shooter = shooter,
            allPlayers = listOf(shooter, teammate, enemy),
            shooterHeadingDeg = 0f,
            teamMode = true,
        )
        assertNotNull(resolved)
        assertEquals("p3", resolved!!.playerId)

        // Friendly-fire blocked
        val (_, ffAccepted) = AuthoritativeShotValidator.validateShot(
            shooter = shooter,
            target = teammate,
            rawDamage = 30,
            isHeadshot = false,
            nowMs = 2000L,
            teamMode = true,
        )
        assertFalse(ffAccepted)
    }

    @Test
    fun validatesHeadshotLimbsHitStunAndSoloVsSquadDbno() {
        val shooter = LanPlayerState(playerId = "s1", callsign = "S", team = TeamColor.NONE)
        val target = LanPlayerState(playerId = "t1", callsign = "T", team = TeamColor.NONE, hp = 100, armor = 20)

        // Headshot 2.2x: 30 * 2.2 = 66 dmg (20 armor + 46 hp -> 54 hp left)
        val (afterHs, hsOk) = AuthoritativeShotValidator.validateShot(
            shooter = shooter, target = target, rawDamage = 30, isHeadshot = true,
            nowMs = 1000L, teamMode = false, hitZone = "HEADSHOT", supportsDbno = false,
        )
        assertTrue(hsOk)
        assertEquals(0, afterHs.armor)
        assertEquals(54, afterHs.hp)

        // Blocked inside 0.6s hit-stun window
        val (_, stunBlocked) = AuthoritativeShotValidator.validateShot(
            shooter = shooter, target = afterHs, rawDamage = 30, isHeadshot = false,
            nowMs = 1200L, teamMode = false,
        )
        assertFalse(stunBlocked)

        // Solo/FFA lethal shot -> eliminated directly (NO DBNO)
        val (ffaDead, ffaOk) = AuthoritativeShotValidator.validateShot(
            shooter = shooter, target = afterHs, rawDamage = 60, isHeadshot = false,
            nowMs = 2000L, teamMode = false, supportsDbno = false,
        )
        assertTrue(ffaOk)
        assertTrue(ffaDead.isEliminated && !ffaDead.isKnocked)

        // Squad TDM/BR lethal shot -> DBNO knocked first
        val (sqKnocked, sqOk) = AuthoritativeShotValidator.validateShot(
            shooter = shooter, target = afterHs, rawDamage = 60, isHeadshot = false,
            nowMs = 2000L, teamMode = false, supportsDbno = true,
        )
        assertTrue(sqOk)
        assertTrue(sqKnocked.isKnocked && !sqKnocked.isEliminated)
    }
}
