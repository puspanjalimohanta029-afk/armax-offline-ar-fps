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
    WEAK_SPOT("CRITICAL!", 2.5f),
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
    val attackCooldownSec: Float = 2.2f,
    val telegraphTimerSec: Float = 0f,      // 0..0.75s charging window
    val staggerTimerSec: Float = 0f,        // 0..0.28s backward flinch
    val hitFlashTimerSec: Float = 0f,       // 0..0.09s white/gold flash
    val deathTimerSec: Float = 0f,          // 0..0.85s collapse/shrink dissolve
    val walkPhaseRad: Float = 0f,
    val orbitAngleRad: Float = 0f,
    val preferredRangeMin: Float = 4.5f,
    val preferredRangeMax: Float = 8.5f,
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
            EnemyArchetype.BOT_OPERATOR -> 1.78f
            EnemyArchetype.ZOMBIE -> 1.76f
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
 * 60 Hz World-Space Combat AI & Exact 3D Raycast Hit Detection Engine.
 *
 * - Enemies spawn in a 360° ring (9m..14m) with AT LEAST 1 inside forward 70° view.
 * - Bots actively advance into 4.5m..8.5m, strafe left/right, reposition on hit, telegraph 0.75s, and fire projectiles.
 * - Zombies actively shamble/sprint straight down to 1.8m melee strike range and lunge!
 * - Drones orbit smooth 3D figure-8 flight paths at -0.2m..+1.5m altitude and dive into 4m..9m before firing.
 * - Pure Kotlin (100% JUnit testable without Android Context).
 */
class ArmaxEnemyAiEngine(
    private val rng: Random = Random(74),
) {
    private var nextProjectileId: Long = 1L
    private var nextEnemySeq: Int = 1

    companion object {
        const val TELEGRAPH_DURATION_SEC = 0.75f
        const val STAGGER_DURATION_SEC = 0.28f
        const val HIT_FLASH_DURATION_SEC = 0.09f
        const val DEATH_DURATION_SEC = 0.85f
        const val ZOMBIE_MELEE_STOP_METERS = 1.8f
        const val AIM_ASSIST_PADDING = 1.12f // +12% mobile AR feel
        private val BOT_CALLSIGNS = listOf(
            "VIPER_04", "KESTREL", "NOMAD_7", "PHANTOM", "REAPER_X", "SPECTRE", "IRON_9", "STRIKER",
        )
    }

    /** Spawn a full tactical bot squad (FFA/TDM/BR) with guaranteed target inside forward 70° cone. */
    fun spawnBotSquad(count: Int, teamMode: Boolean = false): List<ActiveWorldEnemy> {
        val safeCount = count.coerceIn(1, 8)
        return (0 until safeCount).map { idx ->
            // Slot 0 ALWAYS spawns inside forward ±22° (action starts immediately!)
            val angleDeg = if (idx == 0) {
                (rng.nextFloat() * 34f) - 17f
            } else {
                (idx * (360f / safeCount) + (rng.nextFloat() * 24f - 12f)) % 360f
            }
            val startDist = if (idx == 0) 9.5f + rng.nextFloat() * 2.5f else 9.0f + rng.nextFloat() * 5.0f
            spawnSingleBot(angleDeg, startDist, if (teamMode) 2 else 0)
        }
    }

    fun spawnSingleBot(angleDeg: Float? = null, startDistMeters: Float? = null, teamIndex: Int = 0): ActiveWorldEnemy {
        val seq = nextEnemySeq++
        val az = angleDeg ?: ((rng.nextFloat() * 300f) - 150f)
        val dist = startDistMeters ?: (9.5f + rng.nextFloat() * 4.5f)
        val rad = az * (PI.toFloat() / 180f)
        return ActiveWorldEnemy(
            id = "bot_$seq",
            name = BOT_CALLSIGNS[seq % BOT_CALLSIGNS.size],
            archetype = EnemyArchetype.BOT_OPERATOR,
            teamIndex = teamIndex,
            hp = 100,
            maxHp = 100,
            worldX = sin(rad) * dist,
            worldY = -1.25f,
            worldZ = -cos(rad) * dist,
            strafeSign = if (rng.nextBoolean()) 1f else -1f,
            strafeTimerSec = 1.1f + rng.nextFloat() * 1.4f,
            attackCooldownSec = 1.6f + rng.nextFloat() * 1.6f,
            preferredRangeMin = 4.5f,
            preferredRangeMax = 8.5f,
            moveSpeedMps = 2.0f + rng.nextFloat() * 0.7f,
        )
    }

    /** Spawn a Zombie wave across 360° with guaranteed forward zombie at ~10m. */
    fun spawnZombieWave(wave: Int): List<ActiveWorldEnemy> {
        val safeWave = wave.coerceAtLeast(1)
        val count = (3 + safeWave).coerceAtMost(8)
        val hasBoss = safeWave % 3 == 0
        return (0 until count).map { idx ->
            val seq = nextEnemySeq++
            val angleDeg = if (idx == 0) (rng.nextFloat() * 28f - 14f) else idx * (360f / count)
            val rad = angleDeg * (PI.toFloat() / 180f)
            val dist = if (idx == 0) 9.5f else 9.0f + (idx % 4) * 1.6f
            val isBoss = hasBoss && idx == count - 1
            val maxHp = if (isBoss) 280 + safeWave * 45 else 90 + safeWave * 16
            ActiveWorldEnemy(
                id = if (isBoss) "bz_${safeWave}_$seq" else "z_${safeWave}_$seq",
                name = if (isBoss) "BOSS BRUTE" else "INFECTED",
                archetype = if (isBoss) EnemyArchetype.BOSS_ZOMBIE else EnemyArchetype.ZOMBIE,
                hp = maxHp,
                maxHp = maxHp,
                worldX = sin(rad) * dist,
                worldY = -1.25f,
                worldZ = -cos(rad) * dist,
                attackCooldownSec = 1.0f + rng.nextFloat() * 0.6f,
                preferredRangeMin = ZOMBIE_MELEE_STOP_METERS,
                preferredRangeMax = ZOMBIE_MELEE_STOP_METERS,
                moveSpeedMps = if (isBoss) 1.05f else (1.35f + safeWave * 0.12f).coerceAtMost(2.8f),
            )
        }
    }

    /** Spawn a Drone wave orbiting in 3D figure-8 paths at -0.2m..+1.5m altitude. */
    fun spawnDroneWave(wave: Int): List<ActiveWorldEnemy> {
        val safeWave = wave.coerceAtLeast(1)
        val isBossWave = safeWave % 5 == 0
        val count = if (isBossWave) 2 else (2 + safeWave / 2).coerceAtMost(6)
        return (0 until count).map { idx ->
            val seq = nextEnemySeq++
            val isBoss = isBossWave && idx == 0
            val angleDeg = if (idx == 0) (rng.nextFloat() * 24f - 12f) else idx * (360f / count)
            val rad = angleDeg * (PI.toFloat() / 180f)
            val dist = if (isBoss) 8.5f else 6.5f + (idx % 3) * 2.0f
            val alt = if (isBoss) 0.85f else (-0.10f + (idx % 3) * 0.65f).coerceIn(-0.2f, 1.5f)
            val maxHp = if (isBoss) 420 + safeWave * 50 else 80 + safeWave * 14
            ActiveWorldEnemy(
                id = if (isBoss) "bd_${safeWave}_$seq" else "dr_${safeWave}_$seq",
                name = if (isBoss) "APEX DRONE BOSS" else "RECON DRONE",
                archetype = if (isBoss) EnemyArchetype.BOSS_DRONE else EnemyArchetype.DRONE,
                hp = maxHp,
                maxHp = maxHp,
                worldX = sin(rad) * dist,
                worldY = alt,
                worldZ = -cos(rad) * dist,
                orbitAngleRad = rad,
                strafeSign = if (idx % 2 == 0) 1f else -1f,
                attackCooldownSec = 1.8f + rng.nextFloat() * 1.4f,
                preferredRangeMin = 4.2f,
                preferredRangeMax = 8.8f,
                moveSpeedMps = if (isBoss) 1.5f else 2.4f,
                shieldUp = isBoss,
            )
        }
    }

    /** Advance all living enemies, dying collapses, telegraphs, attacks, and flying projectiles. */
    fun tick(
        enemies: List<ActiveWorldEnemy>,
        projectiles: List<EnemyProjectile>,
        dtSec: Float,
    ): AiTickOutput {
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        val nextEnemies = ArrayList<ActiveWorldEnemy>(enemies.size)
        val nextProjectiles = ArrayList<EnemyProjectile>(projectiles.size + 2)
        val playerHits = mutableListOf<PlayerDamageEvent>()
        val telegraphStarted = mutableListOf<String>()
        val shotsFired = mutableListOf<String>()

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

            when (raw.archetype) {
                EnemyArchetype.BOT_OPERATOR -> {
                    when {
                        state == EnemyAiState.TELEGRAPHING -> {
                            teleTimer += dt
                            // Hold still briefly while aiming telegraph
                            if (teleTimer >= TELEGRAPH_DURATION_SEC) {
                                shotsFired += raw.id
                                nextProjectiles += spawnProjectile(raw, x, y + 1.22f, z, damage = 9, speed = 15.5f, isPlasma = false)
                                state = EnemyAiState.STRAFING
                                teleTimer = 0f
                                atkCd = 1.9f + rng.nextFloat() * 1.3f
                                strafeSign = -strafeSign
                            }
                        }
                        dist > raw.preferredRangeMax -> {
                            state = EnemyAiState.ADVANCING
                            vx = dirX * raw.moveSpeedMps + rightX * strafeSign * 0.55f
                            vz = dirZ * raw.moveSpeedMps + rightZ * strafeSign * 0.55f
                        }
                        dist < raw.preferredRangeMin -> {
                            state = EnemyAiState.STRAFING
                            vx = -dirX * raw.moveSpeedMps * 0.65f + rightX * strafeSign * raw.moveSpeedMps * 0.85f
                            vz = -dirZ * raw.moveSpeedMps * 0.65f + rightZ * strafeSign * raw.moveSpeedMps * 0.85f
                        }
                        else -> {
                            state = EnemyAiState.STRAFING
                            vx = rightX * strafeSign * raw.moveSpeedMps * 0.82f
                            vz = rightZ * strafeSign * raw.moveSpeedMps * 0.82f
                        }
                    }
                    if (state != EnemyAiState.TELEGRAPHING && atkCd <= 0f && dist <= 13.5f) {
                        state = EnemyAiState.TELEGRAPHING
                        teleTimer = 0f
                        telegraphStarted += raw.id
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
                    } else {
                        state = EnemyAiState.ATTACKING
                        walkPhase += dt * 7.5f
                        if (atkCd <= 0f) {
                            playerHits += PlayerDamageEvent(
                                damage = if (raw.isBoss) 18 else 10,
                                attackerId = raw.id,
                                attackerWorldX = x,
                                attackerWorldZ = z,
                                isMelee = true,
                            )
                            atkCd = if (raw.isBoss) 1.35f else 1.15f
                        }
                    }
                }

                EnemyArchetype.DRONE, EnemyArchetype.BOSS_DRONE -> {
                    orbitAng += dt * strafeSign * (if (raw.isBoss) 0.34f else 0.56f)
                    if (state == EnemyAiState.TELEGRAPHING) {
                        teleTimer += dt
                        // Subtle hover lock while charging red eye laser
                        vy = sin(orbitAng * 3.0f) * 0.2f
                        if (teleTimer >= TELEGRAPH_DURATION_SEC) {
                            shotsFired += raw.id
                            nextProjectiles += spawnProjectile(
                                raw, x, y, z,
                                damage = if (raw.isBoss) 14 else 8,
                                speed = 13.5f,
                                isPlasma = true,
                            )
                            state = EnemyAiState.STRAFING
                            teleTimer = 0f
                            atkCd = if (raw.isBoss) 2.1f else 2.6f
                        }
                    } else {
                        // Figure-8 curved flight spline diving smoothly into 4m..9m
                        val desiredDist = (6.4f + sin(orbitAng * 2.0f) * 2.2f).coerceIn(4.0f, 9.0f)
                        val targetX = sin(orbitAng) * desiredDist
                        val targetZ = -cos(orbitAng) * desiredDist
                        val targetY = (0.55f + sin(orbitAng * 2.0f) * 0.65f + (if (raw.isBoss) 0.30f else 0f)).coerceIn(-0.2f, 1.5f)
                        vx = (targetX - x) * 2.4f
                        vy = (targetY - y) * 2.4f
                        vz = (targetZ - z) * 2.4f
                        x += vx * dt
                        y += vy * dt
                        z += vz * dt
                        if (atkCd <= 0f) {
                            state = EnemyAiState.TELEGRAPHING
                            teleTimer = 0f
                            telegraphStarted += raw.id
                        }
                    }
                    walkPhase += dt * 14f // rotor spin phase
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
                playerHits += PlayerDamageEvent(
                    damage = p.damage,
                    attackerId = p.attackerId,
                    attackerWorldX = p.attackerWorldX,
                    attackerWorldZ = p.attackerWorldZ,
                    isMelee = false,
                )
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
        )
    }

    private fun spawnProjectile(
        attacker: ActiveWorldEnemy,
        sx: Float, sy: Float, sz: Float,
        damage: Int,
        speed: Float,
        isPlasma: Boolean,
    ): EnemyProjectile {
        // Target player chest/eye at (0, 0, 0)
        val dx = -sx; val dy = -sy; val dz = -sz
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

            // 3. Torso / Body vertical capsule check
            val capBottomY = if (e.archetype == EnemyArchetype.DRONE || e.archetype == EnemyArchetype.BOSS_DRONE) e.worldY - 0.10f else e.worldY + 0.18f
            val capTopY = if (e.archetype == EnemyArchetype.DRONE || e.archetype == EnemyArchetype.BOSS_DRONE) e.worldY + 0.14f else e.worldY + e.totalHeight - 0.25f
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
