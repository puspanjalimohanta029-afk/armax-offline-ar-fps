package com.promyth74.armax.gameplay

import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.TeamColor
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Light Wars AR-style Tag Card flash shown on elimination.
 */
data class TagCardEvent(
    val attackerCallsign: String,
    val victimCallsign: String,
    val weaponName: String,
    val tagCardTitle: String,
    val isHeadshot: Boolean,
    val accentHex: Long = 0xFFFF4655,
    val createdMs: Long = System.currentTimeMillis(),
)

data class LeaderboardEntry(
    val id: String,
    val callsign: String,
    val team: TeamColor,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val damage: Int,
    val headshots: Int = 0,
    val revives: Int = 0,
    val isLocalPlayer: Boolean = false,
) {
    val score: Int get() = kills * 100 + assists * 40 + headshots * 50 + revives * 75 + (damage / 10)
}

/**
 * Complete post-match statistics bundle forwarded to ArmaxEconomyRepository.
 */
data class MatchSummaryStats(
    val mode: GameMode,
    val victory: Boolean,
    val placement: Int = 1,
    val totalParticipants: Int = 8,
    val kills: Int = 0,
    val headshots: Int = 0,
    val assists: Int = 0,
    val deaths: Int = 0,
    val damageDealt: Int = 0,
    val revives: Int = 0,
    val waveCleared: Int = 0,
    val durationSec: Int = 0,
    val leaderboard: List<LeaderboardEntry> = emptyList(),
)

/**
 * Battle Royale loot & supply airdrop items (Level 1-3 vests/helmets, high-tier weapons, scopes, medkits).
 */
enum class LootCategory { WEAPON, ARMOR_VEST, HELMET, SCOPE, CONSUMABLE }

data class BrLootItem(
    val id: String,
    val name: String,
    val category: LootCategory,
    val tier: Int, // 1..3
    val weaponId: String? = null,
    val shieldBonus: Int = 0,
    val healItem: HealingItem? = null,
    val isAirdropExclusive: Boolean = false,
    val colorHex: Long = 0xFFFFD426,
)

object BrLootCatalog {
    val groundLoot: List<BrLootItem> = listOf(
        BrLootItem("vest_1", "Level 1 Tactical Vest", LootCategory.ARMOR_VEST, 1, shieldBonus = 30, colorHex = 0xFF90A4AE),
        BrLootItem("vest_2", "Level 2 Ballistic Vest", LootCategory.ARMOR_VEST, 2, shieldBonus = 60, colorHex = 0xFF4FC3F7),
        BrLootItem("helm_1", "Level 1 Patrol Helmet", LootCategory.HELMET, 1, shieldBonus = 20, colorHex = 0xFF90A4AE),
        BrLootItem("helm_2", "Level 2 Tactical Helmet", LootCategory.HELMET, 2, shieldBonus = 40, colorHex = 0xFF4FC3F7),
        BrLootItem("loot_med", "Field Medkit", LootCategory.CONSUMABLE, 2, healItem = HealingItem.MEDKIT, colorHex = 0xFF2CE59B),
        BrLootItem("loot_band", "Bandage Roll", LootCategory.CONSUMABLE, 1, healItem = HealingItem.BANDAGE, colorHex = 0xFFE0E6ED),
        BrLootItem("loot_ed", "Energy Drink", LootCategory.CONSUMABLE, 2, healItem = HealingItem.ENERGY_DRINK, colorHex = 0xFF4FC3F7),
        BrLootItem("loot_4x", "4x Marksman Optic", LootCategory.SCOPE, 2, colorHex = 0xFFAB47BC),
    )

    val airdropLoot: List<BrLootItem> = listOf(
        BrLootItem("air_awm", "AWM (.300 Magnum)", LootCategory.WEAPON, 3, weaponId = "sr_awm", isAirdropExclusive = true, colorHex = 0xFFFF4655),
        BrLootItem("air_groza", "Groza (7.62mm)", LootCategory.WEAPON, 3, weaponId = "ar_groza", isAirdropExclusive = true, colorHex = 0xFFFF4655),
        BrLootItem("air_rpg", "RPG-7 Launcher", LootCategory.WEAPON, 3, weaponId = "hv_rpg7", isAirdropExclusive = true, colorHex = 0xFFFFD426),
        BrLootItem("vest_3", "Level 3 Spetsnaz Vest", LootCategory.ARMOR_VEST, 3, shieldBonus = 100, isAirdropExclusive = true, colorHex = 0xFFFFD426),
        BrLootItem("helm_3", "Level 3 Titanium Helmet", LootCategory.HELMET, 3, shieldBonus = 60, isAirdropExclusive = true, colorHex = 0xFFFFD426),
        BrLootItem("air_8x", "8x Longshot Scope", LootCategory.SCOPE, 3, isAirdropExclusive = true, colorHex = 0xFFFFD426),
    )

    fun rollGroundDrop(random: Random = Random.Default): BrLootItem = groundLoot[random.nextInt(groundLoot.size)]
    fun rollAirdrop(random: Random = Random.Default): BrLootItem = airdropLoot[random.nextInt(airdropLoot.size)]
}

/**
 * Multi-phase Battle Royale shrinking safe zone engine.
 * Supports physical GPS arena radius (30m-300m) AND Indoor Timer-Only mode when GPS is off.
 */
object BrSafeZoneEngine {
    private val shrinkRatios = listOf(1.0f, 0.72f, 0.48f, 0.28f, 0.12f, 0.0f)
    private val phaseDps = listOf(0, 2, 4, 7, 12, 20)
    private val phaseDurationsSec = listOf(35, 30, 25, 20, 15, 10)

    fun initialZone(initialRadiusMeters: Int, timerOnlyMode: Boolean): SafeZoneState {
        val clamped = initialRadiusMeters.coerceIn(30, 300).toFloat()
        return SafeZoneState(
            phase = 1,
            centerX = 0f,
            centerY = 0f,
            radiusMeters = clamped,
            damagePerSecond = phaseDps[0],
            warningSecondsLeft = phaseDurationsSec[0],
            isShrinking = false,
            timerOnlyMode = timerOnlyMode,
        )
    }

    fun advancePhase(current: SafeZoneState, initialRadiusMeters: Int): SafeZoneState {
        val nextPhase = (current.phase + 1).coerceAtMost(shrinkRatios.size)
        val clampedBase = initialRadiusMeters.coerceIn(30, 300).toFloat()
        val nextRadius = (clampedBase * shrinkRatios[nextPhase - 1]).roundToInt().toFloat()
        return current.copy(
            phase = nextPhase,
            radiusMeters = nextRadius,
            damagePerSecond = phaseDps[nextPhase - 1],
            warningSecondsLeft = phaseDurationsSec[nextPhase - 1],
            isShrinking = nextPhase > 1,
        )
    }
}

/**
 * PvE Drone Waves (Light Wars AR style): orbiting movement, laser telegraph attacks,
 * weak-spot cores (2.0x), and multi-phase Armored Boss Drones every 5 waves.
 */
enum class BossPhase(val label: String) {
    ARMOR_SHIELD("SHIELD ARMOR"),
    CORE_EXPOSED("CORE EXPOSED"),
}

data class PveDroneEntity(
    val id: String,
    val wave: Int,
    val isBoss: Boolean,
    val hp: Int,
    val maxHp: Int,
    val armorShield: Int = 0,
    val orbitAzimuthDeg: Float,
    val elevationNorm: Float, // 0.20..0.48
    val distanceMeters: Float,
    val telegraphCharging: Boolean = false,
    val telegraphProgress: Float = 0f,
    val bossPhase: BossPhase = BossPhase.ARMOR_SHIELD,
) {
    val isDefeated: Boolean get() = hp <= 0
}

object DroneWaveEngine {
    fun spawnWave(wave: Int): List<PveDroneEntity> {
        val safeWave = wave.coerceAtLeast(1)
        val isBossWave = safeWave % 5 == 0
        if (isBossWave) {
            return listOf(
                PveDroneEntity(
                    id = "boss_w$safeWave",
                    wave = safeWave,
                    isBoss = true,
                    hp = 380 + safeWave * 45,
                    maxHp = 380 + safeWave * 45,
                    armorShield = 180 + safeWave * 20,
                    orbitAzimuthDeg = 0f,
                    elevationNorm = 0.30f,
                    distanceMeters = 14f,
                    bossPhase = BossPhase.ARMOR_SHIELD,
                ),
                PveDroneEntity(
                    id = "escort_w${safeWave}_1",
                    wave = safeWave,
                    isBoss = false,
                    hp = 85 + safeWave * 10,
                    maxHp = 85 + safeWave * 10,
                    orbitAzimuthDeg = 42f,
                    elevationNorm = 0.38f,
                    distanceMeters = 18f,
                ),
            )
        }
        val count = (2 + (safeWave / 2)).coerceAtMost(6)
        return (1..count).map { idx ->
            PveDroneEntity(
                id = "drone_w${safeWave}_$idx",
                wave = safeWave,
                isBoss = false,
                hp = 70 + safeWave * 14,
                maxHp = 70 + safeWave * 14,
                orbitAzimuthDeg = (idx - 1) * (360f / count),
                elevationNorm = 0.28f + (idx % 3) * 0.06f,
                distanceMeters = 6.5f + (idx % 3) * 2.8f,
            )
        }
    }

    fun applyHit(drone: PveDroneEntity, baseDamage: Int, isWeakSpotCore: Boolean): PveDroneEntity {
        if (drone.isDefeated) return drone
        val mult = if (isWeakSpotCore) 2.0f else 1.0f
        val dmg = (baseDamage * mult).roundToInt()
        return if (drone.isBoss && drone.armorShield > 0) {
            val nextShield = (drone.armorShield - dmg).coerceAtLeast(0)
            drone.copy(
                armorShield = nextShield,
                bossPhase = if (nextShield == 0) BossPhase.CORE_EXPOSED else BossPhase.ARMOR_SHIELD,
            )
        } else {
            drone.copy(hp = (drone.hp - dmg).coerceAtLeast(0))
        }
    }
}

/**
 * PvE Zombie Survival waves with headshot multipliers & wave ammo refills.
 */
data class PveZombieEntity(
    val id: String,
    val wave: Int,
    val name: String,
    val hp: Int,
    val maxHp: Int,
    val azimuthDeg: Float,
    val distanceMeters: Float,
    val speedMps: Float,
    val isBrute: Boolean = false,
) {
    val isDefeated: Boolean get() = hp <= 0
}

object ZombieWaveEngine {
    const val HEADSHOT_MULTIPLIER = 2.5f

    fun spawnWave(wave: Int): List<PveZombieEntity> {
        val safeWave = wave.coerceAtLeast(1)
        val count = (3 + safeWave).coerceAtMost(9)
        return (1..count).map { idx ->
            val brute = safeWave >= 3 && idx == count
            val maxHp = if (brute) 240 + safeWave * 30 else 85 + safeWave * 16
            // Distribute around full 360° ring with idx=1 straight ahead at 0°!
            val az = ((idx - 1) * (360f / count)) % 360f
            PveZombieEntity(
                id = "z_w${safeWave}_$idx",
                wave = safeWave,
                name = if (brute) "ARMORED BRUTE" else "INFECTED RUNNER",
                hp = maxHp,
                maxHp = maxHp,
                azimuthDeg = az,
                distanceMeters = 5.5f + (idx % 4) * 2.5f,
                speedMps = if (brute) 0.45f else (0.55f + safeWave * 0.06f).coerceAtMost(1.35f),
                isBrute = brute,
            )
        }
    }

    fun applyHit(zombie: PveZombieEntity, baseDamage: Int, isHeadshot: Boolean): PveZombieEntity {
        if (zombie.isDefeated) return zombie
        val dmg = if (isHeadshot) (baseDamage * HEADSHOT_MULTIPLIER).roundToInt() else baseDamage
        return zombie.copy(hp = (zombie.hp - dmg).coerceAtLeast(0))
    }

    fun waveAmmoRefillMultiplier(wave: Int): Int = if (wave % 3 == 0) 3 else 2
}

/**
 * Tracks physical Tactical QR Station cooldowns locally and via LAN sync.
 */
class QrStationTracker {
    private val cooldownEndsMs = mutableMapOf<String, Long>()

    fun remainingCooldownSec(stationId: String, nowMs: Long): Int {
        val end = cooldownEndsMs[stationId] ?: return 0
        return ((end - nowMs + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    fun tryTrigger(stationId: String, cooldownSec: Int, nowMs: Long): Boolean {
        if (remainingCooldownSec(stationId, nowMs) > 0) return false
        cooldownEndsMs[stationId] = nowMs + cooldownSec.coerceIn(10, 300) * 1000L
        return true
    }

    fun applyRemoteCooldown(stationId: String, cooldownSec: Int, nowMs: Long) {
        cooldownEndsMs[stationId] = nowMs + cooldownSec.coerceIn(10, 300) * 1000L
    }
}
