package com.promyth74.armax.core

import kotlinx.serialization.Serializable

/**
 * Core identity and global immutable constants for Armax.
 * Armax — Made by promyth 74.
 */
object ArmaxBrand {
    const val APP_NAME = "Armax"
    const val CREDITS = "Armax — Made by promyth 74"
    const val AUTHOR = "promyth 74"
    const val VERSION_NAME = "1.0.0"
    const val HIT_STUN_MS = 600L
    const val MAX_SQUAD_SIZE = 4
    const val DEFAULT_LAN_DISCOVERY_PORT = 47470
    const val DEFAULT_LAN_TCP_PORT = 47471
}

@Serializable
enum class GameMode(val code: String, val label: String, val subtitle: String, val maxPlayers: Int) {
    SOLO_DRONES("01", "SOLO DRONES", "Offline wave target arena", 1),
    LAN_TDM("02", "LAN TDM", "Fast team deathmatch", 8),
    BATTLE_ROYALE("03", "BATTLE ROYALE", "Shrinking safe zone survival", 8),
    ZOMBIE_WAVE("04", "ZOMBIE WAVE", "Co-op horde defense", 4),
    PRIVATE_QR("05", "PRIVATE QR", "Instant QR room invite", 8),
}

@Serializable
enum class SquadSizeMode(val size: Int, val label: String) {
    SOLO(1, "SOLO"),
    DUO(2, "DUO"),
    SQUAD(4, "SQUAD"),
}

@Serializable
enum class OperatorClass(val label: String, val description: String) {
    ASSAULT("ASSAULT", "Balanced rifleman built for aggressive AR pushes."),
    TACTICAL("TACTICAL", "Versatile specialist with broader blaster access."),
    SUPPORT("SUPPORT", "High-capacity suppression and fast shield recovery."),
    ENGINEER("ENGINEER", "Drone disruption and rapid reload mechanics."),
    MEDIC("MEDIC", "Faster DBNO revives and bonus medkit efficiency."),
}

@Serializable
enum class GraphicsPreset(
    val label: String,
    val analysisWidth: Int,
    val analysisHeight: Int,
    val shadowsEnabled: Boolean,
    val sparksEnabled: Boolean,
    val targetFps: Int,
) {
    LOW("LOW", 480, 360, false, false, 30),
    BALANCED("BALANCED", 640, 480, false, true, 45),
    HIGH("HIGH", 640, 480, true, true, 60),
    ULTRA("ULTRA", 960, 720, true, true, 60),
}

@Serializable
enum class SkinRarity(val label: String, val tintHex: Long) {
    STANDARD("STANDARD", 0xFFB0BEC5),
    RARE("RARE", 0xFF29B6F6),
    EPIC("EPIC", 0xFFAB47BC),
    LEGENDARY("LEGENDARY", 0xFFFFD426),
    MYTHIC("MYTHIC", 0xFFFF4655),
}

@Serializable
data class WeaponModelAsset(
    val id: String,
    val displayName: String,
    val pack: String,
    val category: String,
    val modelAssetPath: String,
    val previewAssetPath: String? = null,
    val sfxFireAsset: String = "audio/default_sfx/weapons/ar_556_single.ogg",
    val sfxReloadAsset: String = "audio/default_sfx/mechanics/ar_reload.ogg",
    val baseDamage: Int = 24,
    val fireRateRpm: Int = 480,
    val magazineSize: Int = 24,
    val reloadMs: Long = 1800L,
    val rarity: SkinRarity = SkinRarity.STANDARD,
)

@Serializable
data class BlasterAttachment(
    val id: String,
    val name: String,
    val slot: AttachmentSlot,
    val modelAssetPath: String? = null,
    val zoomMultiplier: Float = 1f,
    val damageBonus: Int = 0,
    val recoilMultiplier: Float = 1f,
    val magazineBonus: Int = 0,
)

@Serializable
enum class AttachmentSlot { OPTIC, BARREL, GRIP, MAGAZINE, STOCK }

@Serializable
data class BlasterBuild(
    val baseWeaponId: String,
    val attachments: List<BlasterAttachment> = emptyList(),
    val beamColorHex: Long = 0xFFFF4655,
    val skinRarity: SkinRarity = SkinRarity.STANDARD,
)

@Serializable
data class ArmaxSettings(
    val callsign: String = "OPERATOR_74",
    val graphicsPreset: GraphicsPreset = GraphicsPreset.BALANCED,
    val autoArCoreIfAvailable: Boolean = true,
    val gyroAimEnabled: Boolean = true,
    val hitStunEnabled: Boolean = true,
    val safetyBoundaryAlerts: Boolean = true,
    val directionalDamageArrows: Boolean = true,
    val musicVolume: Float = 0.25f,
    val sfxVolume: Float = 0.85f,
)
