package com.promyth74.armax.gameplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameModesAndSurvivalTest {

    @Test
    fun healingBandageCapsAt75AndMedkitRestores100AndEnergyBoostRegenerates() {
        val wounded = CombatantVitals(hp = 68, shield = 0, boost = 0)
        val bandaged = CombatRules.applyHeal(wounded, HealingItem.BANDAGE)
        assertEquals(75, bandaged.hp)

        val full = CombatRules.applyHeal(bandaged, HealingItem.MEDKIT)
        assertEquals(100, full.hp)

        val boosted = CombatRules.applyHeal(wounded, HealingItem.ENERGY_DRINK)
        assertEquals(45, boosted.boost)
        val ticked = CombatRules.tickBoostRegen(boosted, 1f)
        assertTrue(ticked.hp > wounded.hp)
        assertTrue(ticked.boost < boosted.boost)
    }

    @Test
    fun dbnoBleedOutReviveAndRecallWorkProperly() {
        val start = CombatantVitals(hp = 10, shield = 0)
        val knocked = CombatRules.applyDamage(start, 40, nowMs = 1000L, supportsDbno = true)
        assertTrue(knocked.isDbno)
        assertEquals(30_000L, knocked.dbnoBleedRemainingMs)

        // Revive within 5m restores 30 HP
        val revived = CombatRules.revivePlayer(knocked, withinRange = true)
        assertFalse(revived.isDbno)
        assertEquals(30, revived.hp)

        // Bleed-out eliminates player -> Recall restores once per match
        val bledOut = CombatRules.tickDbnoBleed(knocked, 30_000L)
        assertTrue(bledOut.isEliminated)

        val recalled = CombatRules.recallPlayer(bledOut)
        assertFalse(recalled.isEliminated)
        assertTrue(recalled.recallUsedThisMatch)
        assertEquals(100, recalled.hp)

        // Second recall is blocked
        val elimAgain = recalled.copy(isEliminated = true, hp = 0)
        val blockedRecall = CombatRules.recallPlayer(elimAgain)
        assertTrue(blockedRecall.isEliminated)
    }

    @Test
    fun brSafeZoneShrinksAcrossPhasesAndClampsRadius() {
        val z1 = BrSafeZoneEngine.initialZone(initialRadiusMeters = 500, timerOnlyMode = false)
        assertEquals(300f, z1.radiusMeters, 0.01f)
        val z2 = BrSafeZoneEngine.advancePhase(z1, 500)
        assertTrue(z2.radiusMeters < z1.radiusMeters)
        assertTrue(z2.damagePerSecond > 0)
    }

    @Test
    fun droneWaveSpawnsBossEvery5WavesWithShieldThenCorePhase() {
        val normalWave = DroneWaveEngine.spawnWave(1)
        assertTrue(normalWave.none { it.isBoss })

        val bossWave = DroneWaveEngine.spawnWave(5)
        val boss = bossWave.first { it.isBoss }
        assertEquals(BossPhase.ARMOR_SHIELD, boss.bossPhase)

        val brokeShield = DroneWaveEngine.applyHit(boss, baseDamage = 400, isWeakSpotCore = true)
        assertEquals(0, brokeShield.armorShield)
        assertEquals(BossPhase.CORE_EXPOSED, brokeShield.bossPhase)

        val coreHit = DroneWaveEngine.applyHit(brokeShield, baseDamage = 50, isWeakSpotCore = true)
        assertEquals(boss.hp - 100, coreHit.hp)
    }

    @Test
    fun zombieWaveAppliesHeadshotMultiplierAndAmmoRefill() {
        val wave = ZombieWaveEngine.spawnWave(3)
        assertTrue(wave.any { it.isBrute })
        val runner = wave.first()
        val hs = ZombieWaveEngine.applyHit(runner, baseDamage = 20, isHeadshot = true)
        assertEquals(runner.hp - 50, hs.hp)
        assertEquals(3, ZombieWaveEngine.waveAmmoRefillMultiplier(3))
    }

    @Test
    fun qrStationTrackerEnforcesCooldown() {
        val tracker = QrStationTracker()
        assertTrue(tracker.tryTrigger("BR-01", cooldownSec = 45, nowMs = 1_000L))
        assertFalse(tracker.tryTrigger("BR-01", cooldownSec = 45, nowMs = 10_000L))
        assertTrue(tracker.remainingCooldownSec("BR-01", 10_000L) > 0)
        assertTrue(tracker.tryTrigger("BR-01", cooldownSec = 45, nowMs = 47_000L))
    }
}
