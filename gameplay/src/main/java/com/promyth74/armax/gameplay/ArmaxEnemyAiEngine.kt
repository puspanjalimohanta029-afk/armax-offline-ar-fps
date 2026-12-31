package com.promyth74.armax.gameplay

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class EnemyArchetype {
    BOT_OPERATOR,
    ZOMBIE,
    BOSS_ZOMBIE,
    DRONE,
    BOSS_DRONE,
}

enum class EnemyAiState {
    ADVANCING,
    STRAFING,
    TELEGRAPHING,
    ATTACKING,
    STAGGERED,
    DYING,
    DEAD,
}

enum class EnemyHitZone(val label: String, val multiplier: Float) {
    HEAD("HEADSHOT!", 2.2f),
    BODY("BODY", 1.0f),
    LIMBS("LIMB", 0.75f),
    WEAK_SPOT("CRITICAL!", 2.5f),
}

data class EnemyDifficultyConfig(
    val projectileDamageMin: Int = 6,
    val projectileDamageMax: Int = 10,
    val enemyAccuracy: Float = 0.60f,
    val attackCooldownMinSec: Float = 2.2f,
    val attackCooldownMaxSec: Float = 3.2f,
    val telegraphDurationSec: Float = 1.0f,
    val behindTelegraphDurationSec: Float = 1.1f,
) {
    companion object {
        val RECRUIT = EnemyDifficultyConfig(6, 10, 0.60f, 2.2f, 3.2f, 1.0f, 1.1f)
        val VETERAN = EnemyDifficultyConfig(10, 14, 0.72f, 1.6f, 2.4f, 0.85f, 1.1f)
        val NIGHTMARE = EnemyDifficultyConfig(14, 20, 0.84f, 1.1f, 1.8f, 0.70f, 1.1f)
    }
}

data class ActiveWorldEnemy(
    val id: String,
    val name: String,
    val archetype: EnemyArchetype,
    val teamIndex: Int = 0, // 0 = FFA/PvE, 1 = Red, 2 = Blue
    val hp: Int,
    val maxHp: Int,
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val velocityX: Float = 0f,
    val velocityY: Float = 0f,
    val velocityZ: Float = 0f,
    val aiState: EnemyAiState = EnemyAiState.ADVANCING,
    val strafeSign: Float = 1f,
    val strafeTimerSec: Float = 1.6f,
    val attackCooldownSec: Float = 2.4f,
    val telegraphTimerSec: Float = 0f,      // 0..1.0s (or 1.1s behind) charging window
    val staggerTimerSec: Float = 0f,        // 0..0.28s backward flinch
    val hitFlashTimerSec: Float = 0f,       // 0..0.09s white/gold flash
    val deathTimerSec: Float = 0f,          // 0..0.85s collapse/shrink dissolve
    val walkPhaseRad: Float = 0f,
    val orbitAngleRad: Float = 0f,
    val preferredRangeMin: Float = 5.0f,
    val preferredRangeMax: Float = 9.0f,
    val moveSpeedMps: Float = 2.2f,
    val shieldUp: Boolean = false,
) {
    val isAlive: Boolean get() = aiState != EnemyAiState.DYING && aiState != EnemyAiState.DEAD && hp > 0
    val isRemovable: Boolean get() = aiState == EnemyAiState.DEAD
    val isTelegraphing: Boolean get() = aiState == EnemyAiState.TELEGRAPHING
    val distanceMeters: Float get() = sqrt(worldX * worldX + worldZ * worldZ)
    val hpFraction: Float get() = (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val totalHeight: Float
        get() = when (archetype) {
            EnemyArchetype.BOT_OPERATOR -> 1.80f
            EnemyArchetype.ZOMBIE -> 1.78f
            EnemyArchetype.BOSS_ZOMBIE -> 2.18f
            EnemyArchetype.DRONE -> 0.56f
            EnemyArchetype.BOSS_DRONE -> 0.88f
        }
    val headCenterY: Float
        get() = when (archetype) {
            EnemyArchetype.BOT_OPERATOR -> worldY + 1.56f
            EnemyArchetype.ZOMBIE -> worldY + 1.52f
            EnemyArchetype.BOSS_ZOMBIE -> worldY + 1.84f
            EnemyArchetype.DRONE -> worldY + 0.02f
            EnemyArchetype.BOSS_DRONE -> worldY + 0.14f
        }
    val headRadius: Float
        get() = when (archetype) {
            EnemyArchetype.BOT_OPERATOR -> 0.24f
            EnemyArchetype.ZOMBIE -> 0.26f
            EnemyArchetype.BOSS_ZOMBIE -> 0.34f
            EnemyArchetype.DRONE -> 0.26f
            EnemyArchetype.BOSS_DRONE -> 0.38f
        }
    val bodyRadius: Float
        get() = when (archetype) {
            EnemyArchetype.BOT_OPERATOR -> 0.36f
            EnemyArchetype.ZOMBIE -> 0.38f
            EnemyArchetype.BOSS_ZOMBIE -> 0.56f
            EnemyArchetype.DRONE -> 0.44f
            EnemyArchetype.BOSS_DRONE -> 0.72f
        }
    val isBoss: Boolean get() = archetype == EnemyArchetype.BOSS_DRONE || archetype == EnemyArchetype.BOSS_ZOMBIE
}

data class EnemyProjectile(
    val id: Long,
    val attackerId: String,
    val attackerWorldX: Float,
    val attackerWorldZ: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val damage: Int,
    val isPlasma: Boolean = true,
    val ageSec: Float = 0f,
    val maxAgeSec: Float = 2.6f,
)

data class PlayerDamageEvent(
    val damage: Int,
    val attackerId: String,
    val attackerWorldX: Float,
    val attackerWorldZ: Float,
    val isMelee: Boolean,
)

data class AiTickOutput(
    val enemies: List<ActiveWorldEnemy>,
    val projectiles: List<EnemyProjectile>,
    val playerHits: List<PlayerDamageEvent>,
    val telegraphStartedIds: List<String>,
    val shotsFiredIds: List<String>,
    val behindTelegraphIds: List<String> = emptyList(),
)

data class RaycastHitResult(
    val enemyId: String,
    val enemyName: String,
    val zone: EnemyHitZone,
    val distanceMeters: Float,
    val hitX: Float,
    val hitY: Float,
    val hitZ: Float,
)

/**
 * 60 Hz World-Space Combat AI & Exact 3D Multi-Zone Raycast Hit Detection Engine.
 *
 * - First 2 enemies ALWAYS spawn inside player's live forward 55° cone (7m..10m).
 * - Remaining enemies spread smoothly ±75°..±140° (never dropped directly behind at start!).
 * - Fair BGMI/Light Wars pacing: max 1 simultaneous attacker, 6–10 HP @ 60% accuracy (RECRUIT),
 *   visible 1.0s telegraph (1.1s behind-player warning), and 3.0s spawn grace period!
 * - Pure Kotlin (100% JUnit testable without Android Context).
 */
class ArmaxEnemyAiEngine(
    private val rng: Random = Random(74),
) {
    private var nextProjectileId: Long = 1L
    private var nextEnemySeq: Int = 1

    companion object {
        const val TELEGRAPH_DURATION_SEC = 1.0f
        const val BEHIND_TELEGRAPH_DURATION_SEC = 1.1f
        const val GRACE_PERIOD_SEC = 3.0f
        const val MAX_SIMULTANEOUS_ATTACKERS = 1
        const val STAGGER_DURATION_SEC = 0.28f
        const val HIT_FLASH_DURATION_SEC = 0.09f
        const val DEATH_DURATION_SEC = 0.85f
        const val ZOMBIE_MELEE_STOP_METERS = 1.8f
        const val AIM_ASSIST_PADDING = 1.15f // +15% mobile AR responsiveness
        private val BOT_CALLSIGNS = listOf(
            "VIPER_04", "KESTREL", "NOMAD_7", "PHANTOM", "REAPER_X", "SPECTRE", "IRON_9", "STRIKER",
        )
    }

    /** Relative azimuth offsets: first 2 strictly inside forward ±25° cone, rest ±75°..±140°. */
    private fun spawnOffsetDegForSlot(idx: Int, total: Int): Float = when (idx) {
        0 -> -14f + rng.nextFloat() * 10f   // Left-center inside forward 55° cone
        1 -> 6f + rng.nextFloat() * 14f     // Right-center inside forward 55° cone
        else -> {
            val side = if (idx % 2 == 0) -1f else 1f
            val frac = ((idx - 2).toFloat() / (total - 2).coerceAtLeast(1)).coerceIn(0f, 1f)
            side * (75f + frac * 65f)
        }
    }

    /** Spawn a tactical bot squad anchored relative to the player's CURRENT forward camera yaw! */
    fun spawnBotSquad(
        count: Int,
        teamMode: Boolean = false,
        playerYawDeg: Float = 0f,
        enemyTeamIndex: Int = 2,
    ): List<ActiveWorldEnemy> {
        val safeCount = count.coerceIn(1, 8)
        return (0 until safeCount).map { idx ->
            val offsetDeg = spawnOffsetDegForSlot(idx, safeCount)
            val startDist = if (idx < 2) 7.0f + rng.nextFloat() * 3.0f else 8.5f + rng.nextFloat() * 4.5f
            spawnSingleBot(
                angleDeg = playerYawDeg + offsetDeg,
                startDistMeters = startDist,
                teamIndex = if (teamMode) enemyTeamIndex else 0,
            )
        }
    }

    fun spawnSingleBot(
        angleDeg: Float? = null,
        startDistMeters: Float? = null,
        teamIndex: Int = 0,
        playerYawDeg: Float = 0f,
    ): ActiveWorldEnemy {
        val seq = nextEnemySeq++
        val az = angleDeg ?: (playerYawDeg + ((rng.nextFloat() * 150f) - 75f))
        val dist = startDistMeters ?: (7.5f + rng.nextFloat() * 3.5f)
        val rad = az * (PI.toFloat() / 180f)
        val label = when (teamIndex) {
            1 -> "RED BOT"
            2 -> "BLUE BOT"
            else -> BOT_CALLSIGNS[seq % BOT_CALLSIGNS.size]
        }
        return ActiveWorldEnemy(
            id = "bot_$seq",
            name = label,
            archetype = EnemyArchetype.BOT_OPERATOR,
            teamIndex = teamIndex,
            hp = 100,
            maxHp = 100,
            worldX = sin(rad) * dist,
            worldY = -1.25f,
            worldZ = -cos(rad) * dist,
            strafeSign = if (rng.nextBoolean()) 1f else -1f,
            strafeTimerSec = 1.3f + rng.nextFloat() * 1.4f,
            attackCooldownSec = 2.2f + rng.nextFloat() * 1.2f,
            preferredRangeMin = 5.0f,
            preferredRangeMax = 9.0f,
            moveSpeedMps = 1.9f + rng.nextFloat() * 0.6f,
        )
    }

    /** Spawn a Zombie wave relative to player's live facing angle (first 2 right in front at 7m..10m!). */
    fun spawnZombieWave(wave: Int, playerYawDeg: Float = 0f): List<ActiveWorldEnemy> {
        val safeWave = wave.coerceAtLeast(1)
        val count = (3 + safeWave).coerceAtMost(8)
        val hasBoss = safeWave % 3 == 0
        return (0 until count).map { idx ->
            val seq = nextEnemySeq++
            val offsetDeg = spawnOffsetDegForSlot(idx, count)
            val rad = (playerYawDeg + offsetDeg) * (PI.toFloat() / 180f)
            val dist = if (idx < 2) 7.5f + idx * 1.8f else 9.0f + (idx % 3) * 1.4f
            val isBoss = hasBoss && idx == 0
            val maxHp = if (isBoss) 260 + safeWave * 40 else 85 + safeWave * 14
            ActiveWorldEnemy(
                id = if (isBoss) "bz_${safeWave}_$seq" else "z_${safeWave}_$seq",
                name = if (isBoss) "BOSS ZOMBIE" else "ZOMBIE",
                archetype = if (isBoss) EnemyArchetype.BOSS_ZOMBIE else EnemyArchetype.ZOMBIE,
                hp = maxHp,
                maxHp = maxHp,
                worldX = sin(rad) * dist,
                worldY = -1.25f,
                worldZ = -cos(rad) * dist,
                attackCooldownSec = 1.4f + rng.nextFloat() * 0.6f,
                preferredRangeMin = ZOMBIE_MELEE_STOP_METERS,
                preferredRangeMax = ZOMBIE_MELEE_STOP_METERS,
                moveSpeedMps = if (isBoss) 1.05f else (1.30f + safeWave * 0.10f).coerceAtMost(2.5f),
            )
        }
    }

    /** Spawn a Drone wave orbiting in 3D space (first 2 inside forward 55° cone at 6.5m..9.5m!). */
    fun spawnDroneWave(wave: Int, playerYawDeg: Float = 0f): List<ActiveWorldEnemy> {
        val safeWave = wave.coerceAtLeast(1)
        val isBossWave = safeWave % 5 == 0
        val count = if (isBossWave) 2 else (2 + safeWave / 2).coerceAtMost(6)
        return (0 until count).map { idx ->
            val seq = nextEnemySeq++
            val isBoss = isBossWave && idx == 0
            val offsetDeg = spawnOffsetDegForSlot(idx, count)
            val rad = (playerYawDeg + offsetDeg) * (PI.toFloat() / 180f)
            val dist = if (isBoss) 8.0f else if (idx < 2) 6.5f + idx * 1.6f else 6.8f + (idx % 3) * 1.4f
            val alt = if (isBoss) 0.75f else (0.05f + (idx % 3) * 0.45f).coerceIn(-0.1f, 1.3f)
            val maxHp = if (isBoss) 380 + safeWave * 45 else 75 + safeWave * 12
            ActiveWorldEnemy(
                id = if (isBoss) "bd_${safeWave}_$seq" else "dr_${safeWave}_$seq",
                name = if (isBoss) "BOSS DRONE" else "DRONE",
                archetype = if (isBoss) EnemyArchetype.BOSS_DRONE else EnemyArchetype.DRONE,
                hp = maxHp,
                maxHp = maxHp,
                worldX = sin(rad) * dist,
                worldY = alt,
                worldZ = -cos(rad) * dist,
                orbitAngleRad = rad,
                strafeSign = if (idx % 2 == 0) 1f else -1f,
                attackCooldownSec = 2.4f + rng.nextFloat() * 1.2f,
                preferredRangeMin = 4.5f,
                preferredRangeMax = 9.5f,
                moveSpeedMps = if (isBoss) 1.45f else 2.2f,
                shieldUp = isBoss,
            )
        }
    }

    /** Advance all living enemies, dying collapses, telegraphs, attacks, and flying projectiles. */
    fun tick(
        enemies: List<ActiveWorldEnemy>,
        projectiles: List<EnemyProjectile>,
        dtSec: Float,
        config: EnemyDifficultyConfig = EnemyDifficultyConfig.RECRUIT,
        gracePeriodRemainingSec: Float = 0f,
        playerYawDeg: Float = 0f,
    ): AiTickOutput {
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        val inGrace = gracePeriodRemainingSec > 0f
        val nextEnemies = ArrayList<ActiveWorldEnemy>(enemies.size)
        val nextProjectiles = ArrayList<EnemyProjectile>(projectiles.size + 2)
        val playerHits = mutableListOf<PlayerDamageEvent>()
        val telegraphStarted = mutableListOf<String>()
        val behindTelegraphs = mutableListOf<String>()
        val shotsFired = mutableListOf<String>()
        var activeTelegraphCount = enemies.count { it.isAlive && it.isTelegraphing }

        for (raw in enemies) {
            val hitFlash = (raw.hitFlashTimerSec - dt).coerceAtLeast(0f)
            if (raw.aiState == EnemyAiState.DYING) {
                val dTimer = raw.deathTimerSec + dt
                val nextState = if (dTimer >= DEATH_DURATION_SEC) EnemyAiState.DEAD else EnemyAiState.DYING
                nextEnemies += raw.copy(deathTimerSec = dTimer, hitFlashTimerSec = hitFlash, aiState = nextState)
                continue
            }
            if (raw.aiState == EnemyAiState.DEAD) {
                continue
            }

            // Direction & horizontal distance from enemy to player at origin (0, 0, 0)
            val dx = -raw.worldX
            val dz = -raw.worldZ
            val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            val dirX = dx / dist
            val dirZ = dz / dist
            val rightX = -dirZ
            val rightZ = dirX

            var x = raw.worldX
            var y = raw.worldY
            var z = raw.worldZ
            var vx = 0f
            var vz = 0f
            var vy = 0f
            var state = raw.aiState
            var strafeSign = raw.strafeSign
            var strafeTimer = raw.strafeTimerSec - dt
            var atkCd = raw.attackCooldownSec - dt
            var teleTimer = raw.telegraphTimerSec
            var stagTimer = (raw.staggerTimerSec - dt).coerceAtLeast(0f)
            var walkPhase = raw.walkPhaseRad
            var orbitAng = raw.orbitAngleRad

            if (strafeTimer <= 0f) {
                strafeSign = -strafeSign
                strafeTimer = 1.2f + rng.nextFloat() * 1.6f
            }

            // Handle stagger flinch recovery
            if (state == EnemyAiState.STAGGERED) {
                if (stagTimer <= 0f) {
                    state = EnemyAiState.ADVANCING
                } else {
                    // Slight knockback while reeling
                    vx = -dirX * 0.55f
                    vz = -dirZ * 0.55f
                    x += vx * dt
                    z += vz * dt
                    nextEnemies += raw.copy(
                        worldX = x, worldY = y, worldZ = z,
                        velocityX = vx, velocityY = vy, velocityZ = vz,
                        aiState = state, staggerTimerSec = stagTimer, hitFlashTimerSec = hitFlash,
                    )
                    continue
                }
            }

            // Relative angle from player's live camera forward yaw to this enemy
            val atkWorldDeg = attackerAngleDeg(raw.worldX, raw.worldZ)
            val relAngleDeg = ((atkWorldDeg - playerYawDeg + 540f) % 360f) - 180f
            val isBehindPlayer = abs(relAngleDeg) > 65f
            val requiredTelegraphSec = if (isBehindPlayer) config.behindTelegraphDurationSec else config.telegraphDurationSec

            when (raw.archetype) {
                EnemyArchetype.BOT_OPERATOR -> {
                    when {
                        state == EnemyAiState.TELEGRAPHING -> {
                            teleTimer += dt
                            if (teleTimer >= requiredTelegraphSec) {
                                activeTelegraphCount = (activeTelegraphCount - 1).coerceAtLeast(0)
                                if (!inGrace) {
                                    shotsFired += raw.id
                                    val dmgRange = (config.projectileDamageMax - config.projectileDamageMin).coerceAtLeast(1)
                                    val shotDmg = config.projectileDamageMin + rng.nextInt(dmgRange + 1)
                                    nextProjectiles += spawnProjectile(
                                        raw, x, y + 1.22f, z,
                                        damage = shotDmg,
                                        speed = 15.0f,
                                        isPlasma = false,
                                        accuracy = config.enemyAccuracy,
                                    )
                                }
                                state = EnemyAiState.STRAFING
                                teleTimer = 0f
                                val cdSpan = (config.attackCooldownMaxSec - config.attackCooldownMinSec).coerceAtLeast(0.1f)
                                atkCd = config.attackCooldownMinSec + rng.nextFloat() * cdSpan
                                strafeSign = -strafeSign
                            }
                        }
                        dist > raw.preferredRangeMax -> {
                            state = EnemyAiState.ADVANCING
                            vx = dirX * raw.moveSpeedMps + rightX * strafeSign * 0.50f
                            vz = dirZ * raw.moveSpeedMps + rightZ * strafeSign * 0.50f
                        }
                        dist < raw.preferredRangeMin -> {
                            state = EnemyAiState.STRAFING
                            vx = -dirX * raw.moveSpeedMps * 0.65f + rightX * strafeSign * raw.moveSpeedMps * 0.85f
                            vz = -dirZ * raw.moveSpeedMps * 0.65f + rightZ * strafeSign * raw.moveSpeedMps * 0.85f
                        }
                        else -> {
                            state = EnemyAiState.STRAFING
                            vx = rightX * strafeSign * raw.moveSpeedMps * 0.80f
                            vz = rightZ * strafeSign * raw.moveSpeedMps * 0.80f
                        }
                    }
                    if (state != EnemyAiState.TELEGRAPHING && atkCd <= 0f && dist <= 13.5f && activeTelegraphCount < MAX_SIMULTANEOUS_ATTACKERS) {
                        state = EnemyAiState.TELEGRAPHING
                        teleTimer = 0f
                        activeTelegraphCount += 1
                        telegraphStarted += raw.id
                        if (isBehindPlayer) behindTelegraphs += raw.id
                    }
                    x += vx * dt
                    z += vz * dt
                    walkPhase += sqrt(vx * vx + vz * vz) * dt * 4.2f
                }

                EnemyArchetype.ZOMBIE, EnemyArchetype.BOSS_ZOMBIE -> {
                    if (dist > ZOMBIE_MELEE_STOP_METERS) {
                        state = EnemyAiState.ADVANCING
                        vx = dirX * raw.moveSpeedMps
                        vz = dirZ * raw.moveSpeedMps
                        x += vx * dt
                        z += vz * dt
                        walkPhase += raw.moveSpeedMps * dt * 4.8f
                    } else if (state == EnemyAiState.TELEGRAPHING) {
                        teleTimer += dt
                        walkPhase += dt * 7.5f
                        if (teleTimer >= requiredTelegraphSec) {
                            activeTelegraphCount = (activeTelegraphCount - 1).coerceAtLeast(0)
                            if (!inGrace) {
                                val meleeDmg = if (raw.isBoss) config.projectileDamageMax + 4 else config.projectileDamageMax
                                playerHits += PlayerDamageEvent(
                                    damage = meleeDmg,
                                    attackerId = raw.id,
                                    attackerWorldX = x,
                                    attackerWorldZ = z,
                                    isMelee = true,
                                )
                            }
                            state = EnemyAiState.ATTACKING
                            teleTimer = 0f
                            atkCd = config.attackCooldownMinSec * 0.72f
                        }
                    } else {
                        state = EnemyAiState.ATTACKING
                        walkPhase += dt * 6.5f
                        if (atkCd <= 0f && activeTelegraphCount < MAX_SIMULTANEOUS_ATTACKERS) {
                            state = EnemyAiState.TELEGRAPHING
                            teleTimer = 0f
                            activeTelegraphCount += 1
                            telegraphStarted += raw.id
                            if (isBehindPlayer) behindTelegraphs += raw.id
                        }
                    }
                }

                EnemyArchetype.DRONE, EnemyArchetype.BOSS_DRONE -> {
                    orbitAng += dt * strafeSign * (if (raw.isBoss) 0.34f else 0.52f)
                    if (state == EnemyAiState.TELEGRAPHING) {
                        teleTimer += dt
                        vy = sin(orbitAng * 3.0f) * 0.2f
                        if (teleTimer >= requiredTelegraphSec) {
                            activeTelegraphCount = (activeTelegraphCount - 1).coerceAtLeast(0)
                            if (!inGrace) {
                                shotsFired += raw.id
                                val shotDmg = if (raw.isBoss) config.projectileDamageMax + 2 else config.projectileDamageMin + 2
                                nextProjectiles += spawnProjectile(
                                    raw, x, y, z,
                                    damage = shotDmg,
                                    speed = 13.0f,
                                    isPlasma = true,
                                    accuracy = config.enemyAccuracy,
                                )
                            }
                            state = EnemyAiState.STRAFING
                            teleTimer = 0f
                            val cdSpan = (config.attackCooldownMaxSec - config.attackCooldownMinSec).coerceAtLeast(0.1f)
                            atkCd = config.attackCooldownMinSec + rng.nextFloat() * cdSpan
                        }
                    } else {
                        val desiredDist = (6.6f + sin(orbitAng * 2.0f) * 2.2f).coerceIn(4.5f, 9.5f)
                        val targetX = sin(orbitAng) * desiredDist
                        val targetZ = -cos(orbitAng) * desiredDist
                        val targetY = (0.55f + sin(orbitAng * 2.0f) * 0.55f + (if (raw.isBoss) 0.25f else 0f)).coerceIn(-0.15f, 1.4f)
                        vx = (targetX - x) * 2.4f
                        vy = (targetY - y) * 2.4f
                        vz = (targetZ - z) * 2.4f
                        x += vx * dt
                        y += vy * dt
                        z += vz * dt
                        if (atkCd <= 0f && activeTelegraphCount < MAX_SIMULTANEOUS_ATTACKERS) {
                            state = EnemyAiState.TELEGRAPHING
                            teleTimer = 0f
                            activeTelegraphCount += 1
                            telegraphStarted += raw.id
                            if (isBehindPlayer) behindTelegraphs += raw.id
                        }
                    }
                    walkPhase += dt * 14f
                }
            }

            nextEnemies += raw.copy(
                worldX = x,
                worldY = y,
                worldZ = z,
                velocityX = vx,
                velocityY = vy,
                velocityZ = vz,
                aiState = state,
                strafeSign = strafeSign,
                strafeTimerSec = strafeTimer,
                attackCooldownSec = atkCd,
                telegraphTimerSec = teleTimer,
                staggerTimerSec = stagTimer,
                hitFlashTimerSec = hitFlash,
                walkPhaseRad = walkPhase,
                orbitAngleRad = orbitAng,
                shieldUp = raw.isBoss && raw.aiState == EnemyAiState.STRAFING && raw.hp > raw.maxHp / 2,
            )
        }

        // Advance flying enemy projectiles toward player origin (0, 0, 0)
        for (p in projectiles) {
            val age = p.ageSec + dt
            if (age >= p.maxAgeSec) continue
            val nx = p.x + p.vx * dt
            val ny = p.y + p.vy * dt
            val nz = p.z + p.vz * dt
            val distToPlayer = sqrt(nx * nx + ny * ny + nz * nz)
            if (distToPlayer <= 0.65f) {
                if (!inGrace) {
                    playerHits += PlayerDamageEvent(
                        damage = p.damage,
                        attackerId = p.attackerId,
                        attackerWorldX = p.attackerWorldX,
                        attackerWorldZ = p.attackerWorldZ,
                        isMelee = false,
                    )
                }
                continue
            }
            nextProjectiles += p.copy(x = nx, y = ny, z = nz, ageSec = age)
        }

        return AiTickOutput(
            enemies = nextEnemies,
            projectiles = nextProjectiles,
            playerHits = playerHits,
            telegraphStartedIds = telegraphStarted,
            shotsFiredIds = shotsFired,
            behindTelegraphIds = behindTelegraphs,
        )
    }

    private fun spawnProjectile(
        attacker: ActiveWorldEnemy,
        sx: Float, sy: Float, sz: Float,
        damage: Int,
        speed: Float,
        isPlasma: Boolean,
        accuracy: Float = 0.60f,
    ): EnemyProjectile {
        // 60% accuracy on RECRUIT so glowing tracer/plasma bolts visibly whiz past you!
        val isOnTarget = rng.nextFloat() <= accuracy.coerceIn(0.1f, 1.0f)
        val missSign = if (rng.nextBoolean()) 1f else -1f
        val missSide = if (isOnTarget) 0f else missSign * (1.15f + rng.nextFloat() * 0.70f)
        val lenH = sqrt(sx * sx + sz * sz).coerceAtLeast(0.01f)
        val rightX = -sz / lenH
        val rightZ = sx / lenH
        val tx = rightX * missSide
        val ty = if (isOnTarget) 0f else (rng.nextFloat() * 0.6f - 0.3f)
        val tz = rightZ * missSide
        val dx = tx - sx; val dy = ty - sy; val dz = tz - sz
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        return EnemyProjectile(
            id = nextProjectileId++,
            attackerId = attacker.id,
            attackerWorldX = attacker.worldX,
            attackerWorldZ = attacker.worldZ,
            x = sx, y = sy, z = sz,
            vx = (dx / len) * speed,
            vy = (dy / len) * speed,
            vz = (dz / len) * speed,
            damage = damage,
            isPlasma = isPlasma,
        )
    }

    /**
     * Exact 3D world-space raycast against every alive enemy's hit volumes:
     *   - Head Sphere (2.2x)
     *   - Boss Weak-Spot Core (2.5x during telegraph/shield-down windows)
     *   - Torso/Body Capsule/Cylinder (1.0x)
     * Includes subtle +12% mobile AR aim-assist padding so fast shots feel razor-sharp!
     */
    fun raycastShot(
        enemies: List<ActiveWorldEnemy>,
        rayOriginX: Float,
        rayOriginY: Float,
        rayOriginZ: Float,
        rayDirX: Float,
        rayDirY: Float,
        rayDirZ: Float,
        maxDistance: Float = 36f,
    ): RaycastHitResult? {
        val dirLen = sqrt(rayDirX * rayDirX + rayDirY * rayDirY + rayDirZ * rayDirZ).coerceAtLeast(1e-6f)
        val dx = rayDirX / dirLen
        val dy = rayDirY / dirLen
        val dz = rayDirZ / dirLen

        var closest: RaycastHitResult? = null
        var bestDist = maxDistance

        for (e in enemies) {
            if (!e.isAlive) continue

            // 1. Boss Weak-Spot Core check (highest priority 2.5x during telegraph or when shield is down!)
            if (e.isBoss && (e.isTelegraphing || !e.shieldUp)) {
                val coreY = if (e.archetype == EnemyArchetype.BOSS_DRONE) e.worldY else e.worldY + 1.32f
                val coreT = intersectRaySphere(
                    rayOriginX, rayOriginY, rayOriginZ, dx, dy, dz,
                    e.worldX, coreY, e.worldZ,
                    0.34f * AIM_ASSIST_PADDING,
                )
                if (coreT != null && coreT < bestDist) {
                    bestDist = coreT
                    closest = RaycastHitResult(
                        enemyId = e.id,
                        enemyName = e.name,
                        zone = EnemyHitZone.WEAK_SPOT,
                        distanceMeters = coreT,
                        hitX = rayOriginX + dx * coreT,
                        hitY = rayOriginY + dy * coreT,
                        hitZ = rayOriginZ + dz * coreT,
                    )
                    continue
                }
            }

            // 2. Head sphere check (2.2x headshot priority)
            val headT = intersectRaySphere(
                rayOriginX, rayOriginY, rayOriginZ, dx, dy, dz,
                e.worldX, e.headCenterY, e.worldZ,
                e.headRadius * AIM_ASSIST_PADDING,
            )
            if (headT != null && headT < bestDist) {
                bestDist = headT
                closest = RaycastHitResult(
                    enemyId = e.id,
                    enemyName = e.name,
                    zone = EnemyHitZone.HEAD,
                    distanceMeters = headT,
                    hitX = rayOriginX + dx * headT,
                    hitY = rayOriginY + dy * headT,
                    hitZ = rayOriginZ + dz * headT,
                )
                continue
            }

            // 3. Torso / Body vertical capsule check (1.0x)
            val isDrone = e.archetype == EnemyArchetype.DRONE || e.archetype == EnemyArchetype.BOSS_DRONE
            val capBottomY = if (isDrone) e.worldY - 0.10f else e.worldY + 0.72f
            val capTopY = if (isDrone) e.worldY + 0.14f else e.worldY + e.totalHeight - 0.34f
            val bodyT = intersectRayVerticalCapsule(
                rayOriginX, rayOriginY, rayOriginZ, dx, dy, dz,
                e.worldX, capBottomY, capTopY, e.worldZ,
                e.bodyRadius * AIM_ASSIST_PADDING,
            )
            if (bodyT != null && bodyT < bestDist) {
                bestDist = bodyT
                closest = RaycastHitResult(
                    enemyId = e.id,
                    enemyName = e.name,
                    zone = EnemyHitZone.BODY,
                    distanceMeters = bodyT,
                    hitX = rayOriginX + dx * bodyT,
                    hitY = rayOriginY + dy * bodyT,
                    hitZ = rayOriginZ + dz * bodyT,
                )
                continue
            }

            // 4. Limbs hitbox check (0.75x — lower legs & outer arms for humanoids)
            if (!isDrone) {
                val legT = intersectRayVerticalCapsule(
                    rayOriginX, rayOriginY, rayOriginZ, dx, dy, dz,
                    e.worldX, e.worldY + 0.04f, e.worldY + 0.72f, e.worldZ,
                    e.bodyRadius * 1.15f * AIM_ASSIST_PADDING,
                )
                val armT = intersectRayVerticalCapsule(
                    rayOriginX, rayOriginY, rayOriginZ, dx, dy, dz,
                    e.worldX, e.worldY + 0.82f, e.worldY + e.totalHeight - 0.38f, e.worldZ,
                    e.bodyRadius * 1.48f * AIM_ASSIST_PADDING,
                )
                val limbT = listOfNotNull(legT, armT).minOrNull()
                if (limbT != null && limbT < bestDist) {
                    bestDist = limbT
                    closest = RaycastHitResult(
                        enemyId = e.id,
                        enemyName = e.name,
                        zone = EnemyHitZone.LIMBS,
                        distanceMeters = limbT,
                        hitX = rayOriginX + dx * limbT,
                        hitY = rayOriginY + dy * limbT,
                        hitZ = rayOriginZ + dz * limbT,
                    )
                }
            }
        }
        return closest
    }

    /** Multi-pellet shotgun cone raycast (8 pellets by default). */
    fun raycastShotgunCone(
        enemies: List<ActiveWorldEnemy>,
        ox: Float, oy: Float, oz: Float,
        fwdX: Float, fwdY: Float, fwdZ: Float,
        pelletCount: Int = 8,
        spreadDeg: Float = 5.5f,
    ): List<RaycastHitResult> {
        val hits = mutableListOf<RaycastHitResult>()
        val spreadRad = spreadDeg * (PI.toFloat() / 180f)
        // Build simple right/up basis perpendicular to forward
        var rx = -fwdZ; var rz = fwdX
        val rLen = sqrt(rx * rx + rz * rz).coerceAtLeast(1e-4f)
        rx /= rLen; rz /= rLen
        val ux = -fwdY * rz
        val uy = fwdZ * rx - fwdX * rz
        val uz = fwdY * rx
        for (i in 0 until pelletCount) {
            val ang = (2f * PI.toFloat() * i) / pelletCount
            val r = (if (i == 0) 0f else (0.45f + 0.55f * rng.nextFloat())) * spreadRad
            val px = fwdX + (rx * cos(ang) + ux * sin(ang)) * r
            val py = fwdY + (uy * sin(ang)) * r
            val pz = fwdZ + (rz * cos(ang) + uz * sin(ang)) * r
            raycastShot(enemies, ox, oy, oz, px, py, pz)?.let { hits += it }
        }
        return hits
    }

    /** RPG-7 / Frag Grenade AoE splash sphere damage. */
    fun applyAoeSplash(
        enemies: List<ActiveWorldEnemy>,
        centerX: Float, centerY: Float, centerZ: Float,
        radiusMeters: Float,
        maxDamage: Int,
    ): Pair<List<ActiveWorldEnemy>, List<Pair<ActiveWorldEnemy, Int>>> {
        val damaged = mutableListOf<Pair<ActiveWorldEnemy, Int>>()
        val updated = enemies.map { e ->
            if (!e.isAlive) e
            else {
                val dx = e.worldX - centerX
                val dy = (e.worldY + e.totalHeight * 0.5f) - centerY
                val dz = e.worldZ - centerZ
                val d = sqrt(dx * dx + dy * dy + dz * dz)
                if (d <= radiusMeters) {
                    val falloff = (1f - (d / radiusMeters) * 0.65f).coerceIn(0.3f, 1f)
                    val dmg = (maxDamage * falloff).roundToInt()
                    val after = applyDamageToEnemy(e, dmg, interruptTelegraph = true)
                    damaged += (after to dmg)
                    after
                } else e
            }
        }
        return updated to damaged
    }

    /** Apply weapon damage with hit-flash (90ms), backward stagger, telegraph interruption & death collapse! */
    fun applyDamageToEnemy(
        enemy: ActiveWorldEnemy,
        damage: Int,
        interruptTelegraph: Boolean = true,
    ): ActiveWorldEnemy {
        if (!enemy.isAlive) return enemy
        val nextHp = (enemy.hp - damage).coerceAtLeast(0)
        if (nextHp == 0) {
            return enemy.copy(
                hp = 0,
                aiState = EnemyAiState.DYING,
                hitFlashTimerSec = HIT_FLASH_DURATION_SEC * 1.4f,
                deathTimerSec = 0f,
                telegraphTimerSec = 0f,
            )
        }
        val shouldStagger = interruptTelegraph || enemy.isTelegraphing
        return enemy.copy(
            hp = nextHp,
            hitFlashTimerSec = HIT_FLASH_DURATION_SEC,
            staggerTimerSec = if (shouldStagger) STAGGER_DURATION_SEC else enemy.staggerTimerSec,
            telegraphTimerSec = if (shouldStagger) 0f else enemy.telegraphTimerSec,
            aiState = if (shouldStagger) EnemyAiState.STAGGERED else enemy.aiState,
            // Bots reposition/flip strafe after taking damage
            strafeSign = if (enemy.archetype == EnemyArchetype.BOT_OPERATOR) -enemy.strafeSign else enemy.strafeSign,
            strafeTimerSec = 0.85f,
        )
    }

    /** Returns true if ray (origin + t*dir) intersects sphere centered at (sx, sy, sz). */
    private fun intersectRaySphere(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        sx: Float, sy: Float, sz: Float,
        radius: Float,
    ): Float? {
        val lx = ox - sx
        val ly = oy - sy
        val lz = oz - sz
        val b = lx * dx + ly * dy + lz * dz
        val c = lx * lx + ly * ly + lz * lz - radius * radius
        val disc = b * b - c
        if (disc < 0f) return null
        val t = -b - sqrt(disc)
        return if (t >= 0.1f) t else null
    }

    /** Fast vertical capsule intersection: samples closest point on vertical segment against ray. */
    private fun intersectRayVerticalCapsule(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        cx: Float, minY: Float, maxY: Float, cz: Float,
        radius: Float,
    ): Float? {
        // Check closest horizontal approach in XZ plane
        val hLenSq = dx * dx + dz * dz
        val t = if (hLenSq > 1e-6f) {
            ((cx - ox) * dx + (cz - oz) * dz) / hLenSq
        } else {
            return null
        }
        if (t < 0.1f) return null
        val hx = ox + dx * t
        val hy = oy + dy * t
        val hz = oz + dz * t
        val clampedY = hy.coerceIn(minY, maxY)
        val distSq = (hx - cx) * (hx - cx) + (hy - clampedY) * (hy - clampedY) + (hz - cz) * (hz - cz)
        return if (distSq <= radius * radius) t else null
    }

    /** Angle in degrees from player's forward (-Z) to attacker position (for red directional edge flash). */
    fun attackerAngleDeg(attackerX: Float, attackerZ: Float): Float =
        Math.toDegrees(atan2(attackerX.toDouble(), (-attackerZ).toDouble())).toFloat()
}
