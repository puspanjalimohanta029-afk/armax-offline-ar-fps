package com.promyth74.armax.gameplay

import com.promyth74.armax.core.GameMode
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Smoke test confirming ArmaxEnemyAiEngine initializes and ticks Frame 0 cleanly
 * across all 5 playable game modes with uninitialized yaw (0f) and no GPS/sensors.
 */
class ArEntrySmokeTest {

    @Test
    fun allFiveModesInitializeAndTickFrameZeroWithoutExceptions() {
        val ai = ArmaxEnemyAiEngine(Random(74))
        val modes = listOf(
            GameMode.FREE_FOR_ALL,
            GameMode.LAN_TDM,
            GameMode.BATTLE_ROYALE,
            GameMode.ZOMBIE_WAVE,
            GameMode.SOLO_DRONES,
        )

        modes.forEach { mode ->
            val initialEnemies = when (mode) {
                GameMode.FREE_FOR_ALL, GameMode.PRIVATE_QR -> ai.spawnBotSquad(count = 4, teamMode = false, playerYawDeg = 0f)
                GameMode.LAN_TDM -> ai.spawnBotSquad(count = 4, teamMode = true, playerYawDeg = 0f)
                GameMode.BATTLE_ROYALE -> ai.spawnBotSquad(count = 5, teamMode = false, playerYawDeg = 0f)
                GameMode.ZOMBIE_WAVE -> ai.spawnZombieWave(wave = 1, playerYawDeg = 0f)
                GameMode.SOLO_DRONES -> ai.spawnDroneWave(wave = 1, playerYawDeg = 0f)
            }
            assertTrue("Mode $mode must spawn >= 1 enemy", initialEnemies.isNotEmpty())

            val tickOut = ai.tick(
                enemies = initialEnemies,
                projectiles = emptyList(),
                dtSec = 1f / 60f,
                gracePeriodRemainingSec = 3.0f,
                playerYawDeg = 0f,
            )
            assertTrue("Mode $mode tick must preserve finite enemy coordinates", tickOut.enemies.all {
                it.worldX.isFinite() && it.worldY.isFinite() && it.worldZ.isFinite() && it.distanceMeters.isFinite()
            })
        }
    }
}
