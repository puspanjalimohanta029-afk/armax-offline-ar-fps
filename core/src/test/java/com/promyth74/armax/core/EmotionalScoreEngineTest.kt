package com.promyth74.armax.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmotionalScoreEngineTest {

    @Test
    fun allSixEmotionalStatesTriggerCorrectly() {
        val lobby = EmotionalScoreEngine.computeMix(CombatAudioTelemetry(inMatch = false, isLoading = false))
        assertEquals(EmotionalAudioState.STATE_LOBBY, lobby.state)
        assertEquals(AudioEventType.LOBBY_BGM, lobby.bedTrack)

        val loading = EmotionalScoreEngine.computeMix(CombatAudioTelemetry(inMatch = false, isLoading = true))
        assertEquals(EmotionalAudioState.STATE_LOADING, loading.state)

        val stealth = EmotionalScoreEngine.computeMix(CombatAudioTelemetry(inMatch = true, nearestEnemyDistanceMeters = 45f))
        assertEquals(EmotionalAudioState.STATE_STEALTH, stealth.state)
        assertTrue(stealth.tensionLevel in 0.0f..0.3f)
        assertEquals(0L, stealth.heartbeatIntervalMs)

        val rising = EmotionalScoreEngine.computeMix(CombatAudioTelemetry(inMatch = true, nearestEnemyDistanceMeters = 10f))
        assertEquals(EmotionalAudioState.STATE_TENSION_RISING, rising.state)
        assertTrue(rising.tensionLevel in 0.3f..0.65f)
        assertTrue(rising.tensionWeight > 0.4f)
        assertTrue(rising.heartbeatIntervalMs > 0L)

        val combat = EmotionalScoreEngine.computeMix(CombatAudioTelemetry(inMatch = true, secondsSinceFired = 1.0f))
        assertEquals(EmotionalAudioState.STATE_COMBAT, combat.state)
        assertTrue(combat.tensionLevel in 0.65f..0.85f)
        assertEquals(1.0f, combat.driveWeight, 0.001f)

        val panic = EmotionalScoreEngine.computeMix(CombatAudioTelemetry(inMatch = true, hp = 18))
        assertEquals(EmotionalAudioState.STATE_PANIC_CLUTCH, panic.state)
        assertTrue(panic.tensionLevel in 0.85f..1.0f)
        assertEquals(AudioEventType.PANIC_CLUTCH, panic.driveTrack)
        assertTrue(panic.heartbeatIntervalMs in 385L..640L)
    }

    @Test
    fun poseFovAloneTriggersTensionRisingBeforeFiring() {
        val mix = EmotionalScoreEngine.computeMix(
            CombatAudioTelemetry(inMatch = true, nearestEnemyDistanceMeters = 50f, enemyInPoseFov = true),
        )
        assertEquals(EmotionalAudioState.STATE_TENSION_RISING, mix.state)
    }

    @Test
    fun heartbeatAcceleratesAsHpDrops() {
        val hp22 = EmotionalScoreEngine.computeMix(CombatAudioTelemetry(inMatch = true, hp = 22))
        val hp8 = EmotionalScoreEngine.computeMix(CombatAudioTelemetry(inMatch = true, hp = 8))
        assertTrue(hp8.heartbeatIntervalMs < hp22.heartbeatIntervalMs)
    }

    @Test
    fun sidechainDuckHoldsMinus4DbFor180msThenReleases() {
        assertEquals(EmotionalScoreEngine.SIDECHAIN_DUCK_GAIN, EmotionalScoreEngine.computeSidechainDuckFactor(0L), 0.001f)
        assertEquals(EmotionalScoreEngine.SIDECHAIN_DUCK_GAIN, EmotionalScoreEngine.computeSidechainDuckFactor(180L), 0.001f)
        val midRelease = EmotionalScoreEngine.computeSidechainDuckFactor(330L)
        assertTrue(midRelease > EmotionalScoreEngine.SIDECHAIN_DUCK_GAIN && midRelease < 1.0f)
        assertEquals(1.0f, EmotionalScoreEngine.computeSidechainDuckFactor(500L), 0.001f)
    }

    @Test
    fun multiKillPitchEscalatesAndCaps() {
        assertEquals(1.0f, EmotionalScoreEngine.multiKillPitch(1), 0.001f)
        assertEquals(1.1f, EmotionalScoreEngine.multiKillPitch(2), 0.001f)
        assertEquals(1.2f, EmotionalScoreEngine.multiKillPitch(3), 0.001f)
        assertEquals(1.4f, EmotionalScoreEngine.multiKillPitch(9), 0.001f)
    }

    @Test
    fun allAudioEventTypeAssetsExistOnDisk() {
        val assetsDir = listOf(File("../app/src/main/assets"), File("app/src/main/assets")).firstOrNull { it.isDirectory }
        assertTrue("Missing app/src/main/assets", assetsDir != null)
        val missing = AudioEventType.entries
            .map { it.defaultAssetPath }
            .filter { !File(assetsDir, it).isFile }
        assertTrue("Missing AudioEventType assets: $missing", missing.isEmpty())
    }
}
