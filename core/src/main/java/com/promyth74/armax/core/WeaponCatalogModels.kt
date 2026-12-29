package com.promyth74.armax.core

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Serializable
enum class WeaponClass(val label: String) {
    AR("AR"),
    SMG("SMG"),
    SNIPER("SNIPER"),
    SHOTGUN("SHOTGUN"),
    PISTOL("PISTOL"),
    HEAVY("HEAVY"),
    BLASTER("BLASTER"),
}

@Serializable
enum class HapticProfile(val label: String, val durationMs: Long, val baseAmplitude: Int) {
    LIGHT_20MS("Light 20ms", 20L, 120),
    MEDIUM_45MS("Punch 45ms", 45L, 190),
    HEAVY_90MS("Heavy Kick 90ms", 90L, 255),
}

@Serializable
enum class VibrationIntensity(val label: String, val scale: Float) {
    LOW("Low", 0.50f),
    MEDIUM("Medium", 0.80f),
    HIGH("High", 1.0f),
}

@Serializable
data class WeaponSkinVariant(
    val id: String,
    val name: String,
    val rarity: SkinRarity,
    val albedoHex: Long,
    val metallic: Float,
    val roughness: Float,
    val emissiveHex: Long,
    val emissiveIntensity: Float,
    val beamColorHex: Long,
    val muzzleFlashHex: Long,
)

@Serializable
data class WeaponDefinition(
    val id: String,
    val displayName: String,
    val weaponClass: WeaponClass,
    val pack: String,
    val modelAssetPath: String,
    val previewAssetPath: String? = null,
    val sfxFireAsset: String,
    val sfxSuppressedAsset: String,
    val sfxReloadAsset: String,
    val baseDamage: Int,
    val fireRateRpm: Int,
    val magazineSize: Int,
    val reloadMs: Long,
    val recoil: Float,
    val adsSpeedMs: Int,
    val hapticProfile: HapticProfile,
    val pelletCount: Int = 1,
    val spreadConeDeg: Float = 0f,
    val aoeRadiusMeters: Float = 0f,
    val rarity: SkinRarity = SkinRarity.STANDARD,
    val skins: List<WeaponSkinVariant> = emptyList(),
) {
    fun toWeaponModelAsset(): WeaponModelAsset = WeaponModelAsset(
        id = id,
        displayName = displayName,
        pack = pack,
        category = weaponClass.name,
        modelAssetPath = modelAssetPath,
        previewAssetPath = previewAssetPath,
        sfxFireAsset = sfxFireAsset,
        sfxReloadAsset = sfxReloadAsset,
        baseDamage = baseDamage,
        fireRateRpm = fireRateRpm,
        magazineSize = magazineSize,
        reloadMs = reloadMs,
        rarity = rarity,
    )
}

@Serializable
data class WeaponsCatalogDocument(
    val schemaVersion: Int = 1,
    val creator: String = ArmaxBrand.AUTHOR,
    val totalWeapons: Int = 0,
    val totalSkinVariants: Int = 0,
    val weapons: List<WeaponDefinition> = emptyList(),
)

/**
 * 3D transform calibration offsets applied to SAF-imported Meshy AI / CC0 .glb models.
 */
@Serializable
data class ModelTransform(
    val scale: Float = 1.0f,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val pitchDeg: Float = 0f,
    val yawDeg: Float = 0f,
    val rollDeg: Float = 0f,
)

@Serializable
enum class CustomModelSlot(val label: String, val guidePolyLimit: String) {
    GUN("Gun / Blaster", "Under 4,000–8,000 tris"),
    DRONE("Solo / Co-op Drone", "Under 4,000–7,500 tris"),
    ZOMBIE("Zombie / Horde Unit", "Under 10,000 tris"),
    ENEMY("Enemy Operator", "Under 8,000–10,000 tris"),
}

@Serializable
data class CustomModelBinding(
    val slot: CustomModelSlot,
    val targetId: String,
    val filePath: String,
    val displayName: String,
    val transform: ModelTransform = ModelTransform(),
)

@Serializable
enum class AudioEventType(
    val label: String,
    val isBgm: Boolean,
    val defaultAssetPath: String,
) {
    // Adaptive Emotional Score Stems (6)
    LOBBY_BGM("Lobby Pulse BGM", true, ArmaxAudioCatalog.STEM_LOBBY_PULSE),
    LOADING_BGM("Loading Screen Music", true, ArmaxAudioCatalog.BGM_LOBBY),
    STEALTH_DRONE("Stealth Sub-Bass Drone", true, ArmaxAudioCatalog.STEM_STEALTH_DRONE),
    TENSION_RISER("Enemy Proximity Riser", true, ArmaxAudioCatalog.STEM_TENSION_RISER),
    COMBAT_BGM("Combat Drive Track", true, ArmaxAudioCatalog.STEM_COMBAT_DRIVE),
    PANIC_CLUTCH("Low-HP Clutch Atmosphere", true, ArmaxAudioCatalog.STEM_PANIC_CLUTCH),

    // Emotional Micro-Stingers & Horror Tension (6)
    HEARTBEAT_SFX("Spatial Heartbeat (Lub-Dub)", false, ArmaxAudioCatalog.SFX_HEARTBEAT),
    VICTORY_STINGER("Victory Fanfare Stinger", false, ArmaxAudioCatalog.STINGER_VICTORY),
    DEFEAT_STINGER("Defeat Dark Drone", false, ArmaxAudioCatalog.STINGER_DEFEAT),
    ZONE_SIREN("Safe Zone Shrinking Siren", false, ArmaxAudioCatalog.SFX_ZONE_SIREN),
    ELIM_SUBDROP("Eliminated / Knocked Sub-Drop", false, ArmaxAudioCatalog.SFX_ELIM_SUBDROP),
    TINNITUS_STING("Heavy Hit Tinnitus / Breath", false, ArmaxAudioCatalog.SFX_TINNITUS_BREATH),

    // Per-Event Combat & UI SFX (16)
    WEAPON_SHOT("Default Shot SFX", false, "audio/default_sfx/weapons/ar_556_single.ogg"),
    RELOAD("Reload", false, "audio/default_sfx/mechanics/ar_reload.ogg"),
    DRY_FIRE("Dry-Fire Click", false, ArmaxAudioCatalog.DRY_FIRE),
    SCOPE_ADS("Scope ADS Click", false, ArmaxAudioCatalog.SCOPE_ADS),
    HIT_MARKER("Hit Marker", false, ArmaxAudioCatalog.HIT_MARKER),
    HEADSHOT_DING("Headshot Ding", false, ArmaxAudioCatalog.HEADSHOT),
    KILL_CONFIRM("Kill Confirm", false, ArmaxAudioCatalog.KILL_CONFIRM),
    FRIENDLY_FIRE_BLOCK("Friendly-Fire Shield", false, ArmaxAudioCatalog.HIT_STUN_ZAP),
    DAMAGE_TAKEN("Damage Taken", false, "audio/default_sfx/combat_feedback/hit_body.ogg"),
    HEAL_MEDKIT("Heal / Medkit", false, ArmaxAudioCatalog.MEDKIT_ARMOR_UP),
    REVIVE_RECALL("Revive / Recall", false, ArmaxAudioCatalog.AMMO_PICKUP),
    EXPLOSION("RPG / Grenade Explosion", false, ArmaxAudioCatalog.EXPLOSION_NEAR),
    DRONE_HUM("Drone Laser / Hum", false, ArmaxAudioCatalog.DRONE_LASER_FIRE),
    ZOMBIE_GROWL("Zombie Growl", false, ArmaxAudioCatalog.ZOMBIE_GROWL),
    BOSS_WARNING("Boss Drone Warning", false, ArmaxAudioCatalog.STINGER_BOSS_WARNING),
    UI_TAP("UI Button Tap", false, ArmaxAudioCatalog.UI_CLICK),
}

@Serializable
data class CustomAudioEntry(
    val eventKey: String,
    val filePath: String? = null,
    val displayName: String? = null,
    val volume: Float = 0.85f,
)

/**
 * Loads and caches app/src/main/assets/data/weapons_catalog.json and provides pure-Kotlin
 * ballistics helpers for shotgun multi-pellet spread cones and RPG/M79 AoE splash damage.
 */
object WeaponsCatalogLoader {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cached: WeaponsCatalogDocument? = null

    fun parseJson(rawJson: String): WeaponsCatalogDocument =
        json.decodeFromString(WeaponsCatalogDocument.serializer(), rawJson)

    fun loadFromAssets(context: Context): WeaponsCatalogDocument {
        cached?.let { return it }
        val loaded = runCatching {
            context.assets.open("data/weapons_catalog.json").bufferedReader().use { it.readText() }
                .let(::parseJson)
        }.getOrElse {
            WeaponsCatalogDocument()
        }
        cached = loaded
        return loaded
    }

    /**
     * Generates deterministic normalized pellet offset directions inside a shotgun spread cone.
     */
    fun generatePelletOffsets(pelletCount: Int, spreadConeDeg: Float): List<Pair<Float, Float>> {
        if (pelletCount <= 1 || spreadConeDeg <= 0f) return listOf(0f to 0f)
        val normalizedRadius = (spreadConeDeg / 90f).coerceIn(0.01f, 0.25f)
        val out = mutableListOf(0f to 0f) // Center pellet always accurate
        val ringCount = pelletCount - 1
        for (i in 0 until ringCount) {
            val angle = (2.0 * Math.PI * i) / ringCount
            val ringFactor = if (i % 2 == 0) 0.55f else 1.0f
            out += (cos(angle).toFloat() * normalizedRadius * ringFactor) to
                (sin(angle).toFloat() * normalizedRadius * ringFactor)
        }
        return out
    }

    /**
     * Linear falloff AoE splash damage calculator for RPG-7 & M79 Grenade Launcher.
     */
    fun computeAoeSplashDamage(
        baseDamage: Int,
        aoeRadiusMeters: Float,
        distanceFromImpactMeters: Float,
    ): Int {
        if (aoeRadiusMeters <= 0f || distanceFromImpactMeters >= aoeRadiusMeters) return 0
        val factor = (1f - (distanceFromImpactMeters / aoeRadiusMeters)).coerceIn(0f, 1f)
        return (baseDamage * (0.25f + 0.75f * factor)).toInt()
    }
}
