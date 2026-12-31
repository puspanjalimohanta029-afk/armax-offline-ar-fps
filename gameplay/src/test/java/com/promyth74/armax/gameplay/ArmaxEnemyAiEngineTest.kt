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

        // Simulate 4.5 seconds at 60 Hz (270 ticks)
        repeat(270) {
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
        assertTrue("Bot must close from 12m into combat range (<= 8.8m), got $botDist", botDist <= 8.8f)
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
}
