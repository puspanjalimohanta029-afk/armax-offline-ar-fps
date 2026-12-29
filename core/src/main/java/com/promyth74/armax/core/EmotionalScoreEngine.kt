package com.promyth74.armax.core

/**
 * Six horror-inspired emotional audio states for Armax (Made by promyth 74).
 */
enum class EmotionalAudioState(val label: String) {
    STATE_LOBBY("Lobby Pulse"),
    STATE_LOADING("Loading Screen"),
    STATE_STEALTH("Stealth / Hunting"),
    STATE_TENSION_RISING("Enemy Proximity"),
    STATE_COMBAT("Active Combat"),
    STATE_PANIC_CLUTCH("Panic / Low-HP Clutch"),
}

/**
 * Real-time gameplay telemetry fed into [EmotionalScoreEngine.computeMix].
 */
data class CombatAudioTelemetry(
    val inMatch: Boolean = false,
    val isLoading: Boolean = false,
    val nearestEnemyDistanceMeters: Float = 999f,
    val enemyInPoseFov: Boolean = false,
    val secondsSinceFired: Float = 999f,
    val secondsSinceDamaged: Float = 999f,
    val isBossOrHordeActive: Boolean = false,
    val hp: Int = 100,
    val isDbno: Boolean = false,
    val isFinalCircleClutch: Boolean = false,
)

/**
 * Target vertical-layer stem gains (0..1) and dynamic heartbeat pacing.
 */
data class EmotionalMixTarget(
    val state: EmotionalAudioState,
    val tensionLevel: Float,
    val bedTrack: AudioEventType,
    val bedWeight: Float,
    val tensionWeight: Float,
    val driveTrack: AudioEventType,
    val driveWeight: Float,
    val heartbeatGain: Float,
    val heartbeatIntervalMs: Long,
    val crossfadeDurationMs: Long,
)

/**
 * Pure-Kotlin horror-game emotional score state machine & DSP math helpers.
 * Completely deterministic and JUnit-testable without Android dependencies.
 */
object EmotionalScoreEngine {

    /** -4 dB sidechain duck gain multiplier (10^(-4/20) ≈ 0.631f). */
    const val SIDECHAIN_DUCK_GAIN = 0.631f

    /** Hold time (ms) before sidechain duck smoothly releases after gunshot/explosion. */
    const val SIDECHAIN_HOLD_MS = 180L

    /** Proximity threshold (meters) where enemy triggers stealth -> rising tension. */
    const val PROXIMITY_ALERT_METERS = 15.0f

    /** Escalating kill-confirm pitch multiplier for rapid Double/Triple/Multi-Kills. */
    fun multiKillPitch(streakCount: Int): Float {
        val clamped = (streakCount - 1).coerceIn(0, 4)
        return 1.0f + clamped * 0.10f
    }

    /**
     * Smoothly computes the active sidechain ducking factor given time elapsed since last loud SFX.
     * - 0..180ms: full -4 dB duck (`0.631f`)
     * - 180..480ms: smooth linear release back to `1.0f`
     * - >480ms: `1.0f` (unducked)
     */
    fun computeSidechainDuckFactor(elapsedSinceLoudSfxMs: Long): Float {
        if (elapsedSinceLoudSfxMs < 0L) return 1.0f
        if (elapsedSinceLoudSfxMs <= SIDECHAIN_HOLD_MS) return SIDECHAIN_DUCK_GAIN
        val releaseWindow = 300f
        val progress = ((elapsedSinceLoudSfxMs - SIDECHAIN_HOLD_MS) / releaseWindow).coerceIn(0f, 1f)
        return SIDECHAIN_DUCK_GAIN + (1.0f - SIDECHAIN_DUCK_GAIN) * progress
    }

    /**
     * Step a single gain smoothly toward [target] over [crossfadeMs].
     */
    fun stepGain(current: Float, target: Float, dtMs: Long, crossfadeMs: Long): Float {
        if (crossfadeMs <= 0L) return target.coerceIn(0f, 1f)
        val maxDelta = dtMs.toFloat() / crossfadeMs.toFloat()
        val diff = target - current
        return when {
            diff > maxDelta -> current + maxDelta
            diff < -maxDelta -> current - maxDelta
            else -> target
        }.coerceIn(0f, 1f)
    }

    /**
     * Computes real-time tension (0.0..1.0), emotional state, and 3-layer vertical stem weights.
     */
    fun computeMix(telemetry: CombatAudioTelemetry): EmotionalMixTarget {
        if (telemetry.isLoading) {
            return EmotionalMixTarget(
                state = EmotionalAudioState.STATE_LOADING,
                tensionLevel = 0.05f,
                bedTrack = AudioEventType.LOADING_BGM,
                bedWeight = 0.90f,
                tensionWeight = 0.0f,
                driveTrack = AudioEventType.COMBAT_BGM,
                driveWeight = 0.0f,
                heartbeatGain = 0.0f,
                heartbeatIntervalMs = 0L,
                crossfadeDurationMs = 900L,
            )
        }
        if (!telemetry.inMatch) {
            return EmotionalMixTarget(
                state = EmotionalAudioState.STATE_LOBBY,
                tensionLevel = 0.10f,
                bedTrack = AudioEventType.LOBBY_BGM,
                bedWeight = 0.90f,
                tensionWeight = 0.0f,
                driveTrack = AudioEventType.COMBAT_BGM,
                driveWeight = 0.0f,
                heartbeatGain = 0.0f,
                heartbeatIntervalMs = 0L,
                crossfadeDurationMs = 1100L,
            )
        }

        // Priority 1: Critical Danger / Low HP (<25%) / DBNO / Final BR Circle Clutch -> STATE_PANIC_CLUTCH
        val lowHpPanic = telemetry.hp in 1..24
        val critical = telemetry.isDbno || lowHpPanic || telemetry.isFinalCircleClutch
        if (critical) {
            val severity = when {
                telemetry.isDbno -> 1.0f
                telemetry.hp <= 10 -> 0.98f
                lowHpPanic -> 0.90f + ((25 - telemetry.hp) / 25f) * 0.08f
                else -> 0.88f
            }.coerceIn(0.85f, 1.0f)
            // Faster pounding lub-dub as HP approaches zero (620ms -> 385ms ≈ 97 -> 155 BPM)
            val interval = (620f - (severity - 0.85f) * 1560f).toLong().coerceIn(385L, 640L)
            return EmotionalMixTarget(
                state = EmotionalAudioState.STATE_PANIC_CLUTCH,
                tensionLevel = severity,
                bedTrack = AudioEventType.STEALTH_DRONE,
                bedWeight = 0.35f,
                tensionWeight = 0.50f,
                driveTrack = AudioEventType.PANIC_CLUTCH,
                driveWeight = 1.0f,
                heartbeatGain = 0.92f,
                heartbeatIntervalMs = interval,
                crossfadeDurationMs = 800L,
            )
        }

        // Priority 2: Active Firefight / Combat (firing, taking fire, Boss/Horde wave) -> STATE_COMBAT
        val activeFire = telemetry.secondsSinceFired <= 4.5f
        val takingFire = telemetry.secondsSinceDamaged <= 5.0f
        if (activeFire || takingFire || telemetry.isBossOrHordeActive) {
            val heat = when {
                takingFire -> 0.82f
                telemetry.isBossOrHordeActive -> 0.78f
                else -> 0.72f
            }.coerceIn(0.65f, 0.85f)
            return EmotionalMixTarget(
                state = EmotionalAudioState.STATE_COMBAT,
                tensionLevel = heat,
                bedTrack = AudioEventType.STEALTH_DRONE,
                bedWeight = 0.25f,
                tensionWeight = 0.45f,
                driveTrack = AudioEventType.COMBAT_BGM,
                driveWeight = 1.0f,
                heartbeatGain = if (takingFire) 0.36f else 0.0f,
                heartbeatIntervalMs = if (takingFire) 660L else 0L,
                crossfadeDurationMs = 850L,
            )
        }

        // Priority 3: Enemy Proximity (<=15m GPS/Radar) OR inside MediaPipe Pose FOV -> STATE_TENSION_RISING
        val withinProximity = telemetry.nearestEnemyDistanceMeters <= PROXIMITY_ALERT_METERS
        if (withinProximity || telemetry.enemyInPoseFov) {
            val distFactor = if (withinProximity) {
                (1.0f - (telemetry.nearestEnemyDistanceMeters.coerceAtLeast(0f) / PROXIMITY_ALERT_METERS))
            } else {
                0.55f
            }
            val tension = (0.32f + distFactor * 0.32f).coerceIn(0.30f, 0.65f)
            val riserGain = (0.45f + distFactor * 0.55f).coerceIn(0.45f, 1.0f)
            val hbInterval = (900f - distFactor * 260f).toLong().coerceIn(640L, 900L)
            return EmotionalMixTarget(
                state = EmotionalAudioState.STATE_TENSION_RISING,
                tensionLevel = tension,
                bedTrack = AudioEventType.STEALTH_DRONE,
                bedWeight = 0.65f,
                tensionWeight = riserGain,
                driveTrack = AudioEventType.COMBAT_BGM,
                driveWeight = 0.0f,
                heartbeatGain = (0.28f + distFactor * 0.32f).coerceIn(0.28f, 0.60f),
                heartbeatIntervalMs = hbInterval,
                crossfadeDurationMs = 1100L,
            )
        }

        // Default in-match: Stealth / Hunting eerie atmospheric drone -> STATE_STEALTH
        return EmotionalMixTarget(
            state = EmotionalAudioState.STATE_STEALTH,
            tensionLevel = 0.16f,
            bedTrack = AudioEventType.STEALTH_DRONE,
            bedWeight = 0.88f,
            tensionWeight = 0.0f,
            driveTrack = AudioEventType.COMBAT_BGM,
            driveWeight = 0.0f,
            heartbeatGain = 0.0f,
            heartbeatIntervalMs = 0L,
            crossfadeDurationMs = 1500L,
        )
    }
}
