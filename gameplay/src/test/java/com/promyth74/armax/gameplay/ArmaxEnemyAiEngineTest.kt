package com.promyth74.armax.gameplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

class ArmaxEnemyAiEngineTest {

    @Test
    fun raycastDetectsHeadshotBodyAndMiss() {
        val ai = ArmaxEnemyAiEngine(Random(74))
        val bot = ActiveWorldEnemy(
            id = "bot_test",
            name = "VIPER_04",
            archetype = EnemyArchetype.BOT_OPERATOR,
            hp = 100,
            maxHp = 100,
            worldX = 0f,
            worldY = -1.25f,
            worldZ = -8f,
        )

        // Aim directly at bot's head sphere
        val headDy = bot.headCenterY
        val headHit = ai.raycastShot(listOf(bot), 0f, 0f, 0f, 0f, headDy, -8f)
        assertNotNull("Expected headshot raycast hit", headHit)
        assertEquals(EnemyHitZone.HEAD, headHit!!.zone)

        // Aim at bot's torso
        val bodyHit = ai.raycastShot(listOf(bot), 0f, 0f, 0f, 0f, -0.45f, -8f)
        assertNotNull("Expected body raycast hit", bodyHit)
        assertEquals(EnemyHitZone.BODY, bodyHit!!.zone)

        // Aim way off to the right -> miss
        val miss = ai.raycastShot(listOf(bot), 0f, 0f, 0f, 5f, 0f, -8f)
        assertNull("Expected miss when aiming 5m off target", miss)
    }

    @Test
    fun bossWeakSpotRegistersDuringTelegraph() {
        val ai = ArmaxEnemyAiEngine(Random(74))
        val boss = ActiveWorldEnemy(
            id = "boss_1",
            name = "APEX DRONE BOSS",
            archetype = EnemyArchetype.BOSS_DRONE,
            hp = 450,
            maxHp = 450,
            worldX = 0f,
            worldY = 0.0f,
            worldZ = -7f,
            aiState = EnemyAiState.TELEGRAPHING,
            shieldUp = false,
        )
        val hit = ai.raycastShot(listOf(boss), 0f, 0f, 0f, 0f, 0f, -7f)
        assertNotNull(hit)
        assertEquals(EnemyHitZone.WEAK_SPOT, hit!!.zone)
    }

    @Test
    fun botAndZombieDistancesConvergeOverTimeFrom12mToCombatRange() {
        val ai = ArmaxEnemyAiEngine(Random(12))
        var bots = listOf(ai.spawnSingleBot(angleDeg = 0f, startDistMeters = 12f))
        var zombies = listOf(
            ActiveWorldEnemy(
                id = "z_1",
                name = "INFECTED",
                archetype = EnemyArchetype.ZOMBIE,
                hp = 100,
                maxHp = 100,
                worldX = 0f,
                worldY = -1.25f,
                worldZ = -12f,
                moveSpeedMps = 2.0f,
            ),
        )
        var projectiles = emptyList<EnemyProjectile>()
        var sawTelegraphOrFire = false

        // Simulate 6.0 seconds at 60 Hz (360 ticks) to match fair RECRUIT 1.0s telegraph & 2.2s–3.2s cooldown
        repeat(360) {
            val outB = ai.tick(bots, projectiles, 1f / 60f)
            bots = outB.enemies
            projectiles = outB.projectiles
            if (outB.telegraphStartedIds.isNotEmpty() || outB.shotsFiredIds.isNotEmpty()) {
                sawTelegraphOrFire = true
            }
            val outZ = ai.tick(zombies, emptyList(), 1f / 60f)
            zombies = outZ.enemies
        }

        val botDist = bots.first().distanceMeters
        val zDist = zombies.first().distanceMeters
        assertTrue("Bot must close from 12m into combat range (<= 9.2m), got $botDist", botDist <= 9.2f)
        assertTrue("Bot must telegraph and fire back!", sawTelegraphOrFire)
        assertTrue("Zombie must advance from 12m down toward melee range (<= 3.5m), got $zDist", zDist <= 3.5f)
    }

    @Test
    fun damageStaggersInterruptsTelegraphAndKills() {
        val ai = ArmaxEnemyAiEngine(Random(3))
        val bot = ActiveWorldEnemy(
            id = "b1", name = "NOMAD_7", archetype = EnemyArchetype.BOT_OPERATOR,
            hp = 100, maxHp = 100, worldX = 0f, worldY = -1.25f, worldZ = -6f,
            aiState = EnemyAiState.TELEGRAPHING, telegraphTimerSec = 0.5f,
        )
        val hurt = ai.applyDamageToEnemy(bot, 35, interruptTelegraph = true)
        assertEquals(65, hurt.hp)
        assertEquals(EnemyAiState.STAGGERED, hurt.aiState)
        assertEquals(0f, hurt.telegraphTimerSec, 0.001f)
        assertTrue(hurt.hitFlashTimerSec > 0.05f)

        val killed = ai.applyDamageToEnemy(hurt, 80)
        assertEquals(0, killed.hp)
        assertEquals(EnemyAiState.DYING, killed.aiState)
        assertTrue(sqrt(killed.deathTimerSec) == 0f)
    }

    @Test
    fun raycastDetectsLimbsAt075xMultiplier() {
        val ai = ArmaxEnemyAiEngine(Random(74))
        val bot = ActiveWorldEnemy(
            id = "bot_limb", name = "RED BOT", archetype = EnemyArchetype.BOT_OPERATOR,
            hp = 100, maxHp = 100, worldX = 0f, worldY = -1.25f, worldZ = -8f,
        )
        // Lower leg hit at y = -1.00m
        val legHit = ai.raycastShot(listOf(bot), 0f, 0f, 0f, 0f, -1.00f, -8f)
        assertNotNull("Expected lower leg limb hit", legHit)
        assertEquals(EnemyHitZone.LIMBS, legHit!!.zone)
        assertEquals(0.75f, legHit.zone.multiplier, 0.001f)
    }

    @Test
    fun forwardConeSpawningPlacesFirstTwoInFrontOfLivePlayerYaw() {
        val ai = ArmaxEnemyAiEngine(Random(74))
        val yaw = 90f // Player facing +X right
        val zombies = ai.spawnZombieWave(1, playerYawDeg = yaw)
        assertTrue(zombies.size >= 4)
        for (i in 0..1) {
            val z = zombies[i]
            val ang = ai.attackerAngleDeg(z.worldX, z.worldZ)
            val delta = kotlin.math.abs(((ang - yaw + 540f) % 360f) - 180f)
            assertTrue("Slot $i should spawn inside forward 55° cone, delta=$delta", delta <= 27.5f)
            assertTrue("Slot $i dist should be 7m..10m, got ${z.distanceMeters}", z.distanceMeters in 6.9f..10.2f)
        }
    }

    @Test
    fun gracePeriodBlocksAllDamageAndCapsSimultaneousAttackersAtOne() {
        val ai = ArmaxEnemyAiEngine(Random(99))
        val bots = (0..3).map { i ->
            ai.spawnSingleBot(angleDeg = -20f + i * 15f, startDistMeters = 8f).copy(attackCooldownSec = 0f)
        }
        val incomingProj = EnemyProjectile(
            id = 1L, attackerId = "bot_1", attackerWorldX = 0f, attackerWorldZ = -8f,
            x = 0f, y = 0f, z = -0.3f, vx = 0f, vy = 0f, vz = 15f, damage = 10,
        )
        val outGrace = ai.tick(bots, listOf(incomingProj), dtSec = 0.016f, config = EnemyDifficultyConfig.RECRUIT, gracePeriodRemainingSec = 2.5f)
        assertTrue("Grace period MUST block all damage!", outGrace.playerHits.isEmpty())
        val telegraphing = outGrace.enemies.count { it.isTelegraphing }
        assertTrue("At most 1 enemy may telegraph simultaneously, got $telegraphing", telegraphing <= 1)
    }

    @Test
    fun recruitBotDealsFairDamageAndNoDbnoInSoloOrFfa() {
        val ai = ArmaxEnemyAiEngine(Random(5))
        var bots = listOf(ai.spawnSingleBot(angleDeg = 0f, startDistMeters = 7.5f).copy(attackCooldownSec = 0f))
        var projs = emptyList<EnemyProjectile>()
        repeat(90) {
            val out = ai.tick(bots, projs, dtSec = 1f / 60f, config = EnemyDifficultyConfig.RECRUIT, gracePeriodRemainingSec = 0f, playerYawDeg = 0f)
            bots = out.enemies
            projs = out.projectiles
        }
        projs.forEach { p ->
            assertTrue("RECRUIT projectile damage must be 6..10, got ${p.damage}", p.damage in 6..10)
        }

        val fullVitals = CombatantVitals(hp = 40, shield = 0, boost = 0)
        val ffaDead = CombatRules.applyDamage(fullVitals, rawDamage = 60, nowMs = 1000L, hitStunEnabled = false, supportsDbno = false)
        assertTrue("FFA/Solo must eliminate directly without DBNO", ffaDead.isEliminated && !ffaDead.isDbno)

        val squadKnocked = CombatRules.applyDamage(fullVitals, rawDamage = 60, nowMs = 1000L, hitStunEnabled = false, supportsDbno = true)
        assertTrue("Duo/Squad TDM/BR must enter DBNO first", squadKnocked.isDbno && !squadKnocked.isEliminated)
    }
}
