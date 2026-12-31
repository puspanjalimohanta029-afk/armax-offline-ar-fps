package com.promyth74.armax.core

import kotlinx.serialization.Serializable

/**
 * Core identity and global immutable constants for Armax.
 * Armax — Created by promyth 74.
 */
object ArmaxBrand {
    const val APP_NAME = "Armax"
    const val CREDITS = "Armax — Made by promyth 74"
    const val SUBTITLE = "Made by promyth 74"
    const val AUTHOR = "promyth 74"
    const val VERSION_NAME = "1.0.0"
    const val HIT_STUN_MS = 600L
    const val MAX_SQUAD_SIZE = 4
    const val DEFAULT_LAN_DISCOVERY_PORT = 7475
    const val DEFAULT_LAN_UDP_PORT = 7475
    const val DEFAULT_LAN_TCP_PORT = 7474
    const val DEFAULT_LAN_PTT_PORT = 7476
    const val DEFAULT_ROOM_SID = "ARMAX-74"
    const val CUSTOM_UI_DIR = "custom_ui"
}

@Serializable
enum class GameMode(
    val code: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val maxPlayers: Int,
    val tag: String,
) {
    FREE_FOR_ALL("01", "FREE-FOR-ALL", "FFA", "Every operator for themselves", 8, "PVP"),
    LAN_TDM("02", "TEAM DEATHMATCH", "TDM", "Fast squad vs squad LAN combat", 8, "PVP"),
    BATTLE_ROYALE("03", "BATTLE ROYALE", "BR", "Shrinking safe zone survival", 8, "BR"),
    SOLO_DRONES("04", "SOLO/CO-OP DRONES", "DRONES", "Aerial target wave arena", 4, "PVE"),
    ZOMBIE_WAVE("05", "SOLO/CO-OP ZOMBIES", "ZOMBIES", "Horde defense & survival", 4, "PVE"),
    PRIVATE_QR("06", "PRIVATE LAN MATCH", "PRIVATE", "QR invite · custom rules", 8, "LAN"),
}

@Serializable
enum class SquadSizeMode(val size: Int, val label: String) {
    SOLO(1, "SOLO"),
    DUO(2, "DUO"),
    SQUAD(4, "SQUAD"),
}

@Serializable
enum class OperatorClass(val label: String, val description: String, val perks: List<String>) {
    ASSAULT(
        "ASSAULT",
        "Balanced rifleman built for aggressive AR pushes and rapid target transitions.",
        listOf("RAPID ADS", "FAST MAG", "LOCKED"),
    ),
    TACTICAL(
        "TACTICAL",
        "Versatile specialist with broader blaster access and faster scope switching.",
        listOf("OPTIC PRO", "SILENT STEP", "LOCKED"),
    ),
    SUPPORT(
        "SUPPORT",
        "High-capacity suppression specialist with faster shield recharge timing.",
        listOf("BIG CELL", "STABLE GRIP", "LOCKED"),
    ),
    ENGINEER(
        "ENGINEER",
        "Drone disruption expert with bonus damage against aerial & robotic units.",
        listOf("EMP BONUS", "TECH SCAN", "LOCKED"),
    ),
    MEDIC(
        "MEDIC",
        "Field rescuer with faster DBNO revives and stronger medkit efficiency.",
        listOf("QUICK REV", "MED BOOST", "LOCKED"),
    ),
}

@Serializable
enum class GraphicsPreset(
    val label: String,
    val description: String,
    val resolutionScale: Float,
    val analysisWidth: Int,
    val analysisHeight: Int,
    val shadowsEnabled: Boolean,
    val sparksEnabled: Boolean,
    val postProcessEnabled: Boolean,
    val motionBlurEnabled: Boolean,
    val targetFps: FpsLimit,
) {
    LOW(
        label = "OPPO F11 Smooth",
        description = "Ultra-lean 4 GB RAM preset",
        resolutionScale = 0.65f,
        analysisWidth = 480,
        analysisHeight = 360,
        shadowsEnabled = false,
        sparksEnabled = false,
        postProcessEnabled = false,
        motionBlurEnabled = false,
        targetFps = FpsLimit.FPS_30,
    ),
    BALANCED(
        label = "Balanced",
        description = "Crisp frames for mid-tier devices",
        resolutionScale = 0.85f,
        analysisWidth = 640,
        analysisHeight = 480,
        shadowsEnabled = false,
        sparksEnabled = true,
        postProcessEnabled = true,
        motionBlurEnabled = false,
        targetFps = FpsLimit.FPS_45,
    ),
    ULTRA(
        label = "iQOO Ultra",
        description = "Max clarity & effects (API 35 ready)",
        resolutionScale = 1.0f,
        analysisWidth = 960,
        analysisHeight = 720,
        shadowsEnabled = true,
        sparksEnabled = true,
        postProcessEnabled = true,
        motionBlurEnabled = false,
        targetFps = FpsLimit.FPS_60,
    ),
}

@Serializable
enum class FpsLimit(val label: String, val fps: Int) {
    FPS_30("30", 30),
    FPS_45("45", 45),
    FPS_60("60", 60),
    UNLIMITED("Unlimited", 120),
}

@Serializable
enum class ControlLayoutPreset(val label: String) {
    TWO_FINGER("2-Finger"),
    THREE_FINGER("3-Finger"),
    FOUR_FINGER_CLAW("4-Finger Claw"),
}

@Serializable
enum class TacticalFontOption(val id: String, val label: String, val description: String) {
    TACTICAL_SANS("tactical_sans", "Tactical Sans", "Clean modern geometric HUD face"),
    MILITARY_MONO("military_mono", "Military Mono", "Stenciled monospace telemetry look"),
    CONDENSED_BOLD("condensed_bold", "Strike Bold", "High-impact display headers"),
    CYBER_SERIF("cyber_serif", "Armax Serif", "Sharp futuristic editorial accent"),
    CUSTOM_FILE("custom_file", "Custom (.ttf/.otf)", "Loaded from imported font file"),
}

@Serializable
enum class SkinRarity(val label: String, val tintHex: Long) {
    STANDARD("STANDARD", 0xFF9BA3B0),
    RARE("RARE", 0xFF29B6F6),
    EPIC("EPIC", 0xFFAB47BC),
    LEGENDARY("LEGENDARY", 0xFFEC407A),
    MYTHIC("MYTHIC", 0xFFE53935),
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
    val beamColorHex: Long = 0xFFEBB014,
    val skinRarity: SkinRarity = SkinRarity.STANDARD,
)

@Serializable
data class ArmaxThemeConfig(
    val primaryAccentHex: Long = 0xFFEBB014, // BGMI Battleground Gold
    val secondaryAccentHex: Long = 0xFFFFDE40, // BGMI Gold Highlight
    val panelTintHex: Long = 0xFF14171D, // BGMI Tactical Glass Panel
    val crosshairColorHex: Long = 0xFFF4F6F8, // Crisp Tactical White
    val hitmarkerColorHex: Long = 0xFFFFFFFF,
    val headshotColorHex: Long = 0xFFE53935, // Combat Crimson
    val hudOpacity: Float = 0.88f,
    val fontOption: TacticalFontOption = TacticalFontOption.TACTICAL_SANS,
    val customFontPath: String? = null,
    val customFontName: String? = null,
)

@Serializable
data class CustomLoadingConfig(
    val customBgImagePath: String? = null,
    val customMusicPath: String? = null,
    val customTipText: String = "",
)

@Serializable
enum class TeamColor(val label: String, val colorHex: Long) {
    NONE("FREE-FOR-ALL", 0xFFFFD426),
    RED("RED TEAM", 0xFFFF4655),
    BLUE("BLUE TEAM", 0xFF4FC3F7),
}

@Serializable
enum class DifficultyLevel(
    val label: String,
    val shortLabel: String,
    val projectileDamageMin: Int,
    val projectileDamageMax: Int,
    val enemyAccuracy: Float,
    val attackCooldownMinSec: Float,
    val attackCooldownMaxSec: Float,
    val telegraphDurationSec: Float,
) {
    RECRUIT("RECRUIT", "RECRUIT", 6, 10, 0.60f, 2.2f, 3.2f, 1.0f),
    VETERAN("VETERAN", "VETERAN", 10, 14, 0.72f, 1.6f, 2.4f, 0.85f),
    NIGHTMARE("NIGHTMARE", "NIGHTMARE", 14, 20, 0.84f, 1.1f, 1.8f, 0.70f),
}

@Serializable
data class ArmaxSettings(
    val callsign: String = "OPERATOR_74",
    // Gameplay
    val hitStunEnabled: Boolean = true,
    val safetyBoundaryAlerts: Boolean = true,
    val directionalDamageArrows: Boolean = true,
    val autoReloadEnabled: Boolean = true,
    val safeRadiusMeters: Int = 35,
    val myTeamColor: TeamColor = TeamColor.RED,
    val friendlyFireBlockerEnabled: Boolean = true,
    val difficulty: DifficultyLevel = DifficultyLevel.RECRUIT,
    val aiBotsEnabled: Boolean = true,
    val showHitboxDebugOverlay: Boolean = false,
    // Graphics
    val graphicsPreset: GraphicsPreset = GraphicsPreset.BALANCED,
    val resolutionScale: Float = 0.85f,
    val fpsLimit: FpsLimit = FpsLimit.FPS_45,
    val shadowsEnabled: Boolean = false,
    val sparksEnabled: Boolean = true,
    val postProcessEnabled: Boolean = true,
    val motionBlurEnabled: Boolean = false,
    val oppoF11ThermalSaverEnabled: Boolean = true,
    // Audio
    val masterVolume: Float = 1.0f,
    val musicVolume: Float = 0.45f,
    val emotionalScoreVolume: Float = 0.55f,
    val horrorTensionVolume: Float = 0.78f,
    val sfxVolume: Float = 0.85f,
    val uiVolume: Float = 0.70f,
    val voiceCalloutsVolume: Float = 0.90f,
    val pttVoiceEnabled: Boolean = true,
    // Controls & Haptics
    val gyroAimEnabled: Boolean = true,
    val gyroSensitivity: Float = 1.0f,
    val touchSensitivity: Float = 1.0f,
    val autoFireEnabled: Boolean = false,
    val controlLayoutPreset: ControlLayoutPreset = ControlLayoutPreset.THREE_FINGER,
    val vibrationEnabled: Boolean = true,
    val vibrationIntensity: VibrationIntensity = VibrationIntensity.MEDIUM,
    // Sensors & Calibration
    val autoArCoreIfAvailable: Boolean = true,
    val compassFusionEnabled: Boolean = true,
    val gpsBoundaryEnabled: Boolean = true,
    val gpsRadarEnabled: Boolean = true,
    val miniUavRadarVisible: Boolean = true,
    val calibratedCompassOffsetDeg: Float = 0f,
    val calibratedRedHueDeg: Float = 0f,
    val calibratedBlueHueDeg: Float = 215f,
    val teamHueToleranceDeg: Float = 30f,
    // Match Mode Config & PvE High Scores
    val brArenaRadiusMeters: Int = 100,
    val indoorZoneTimerOnly: Boolean = false,
    val ffaKillTarget: Int = 15,
    val matchTimerSeconds: Int = 300,
    val bestDroneWave: Int = 0,
    val bestZombieWave: Int = 0,
    // Auto-Highlight Clip Recorder (OFF by default in OPPO F11 Smooth preset for thermal safety)
    val highlightRecorderEnabled: Boolean = false,
    // Optional Developer/Debug HUD overlay (TEST KNOCK, SIM, ARCore status) — OFF by default
    val showDebugHudOverlay: Boolean = false,
    // BGMI-style Custom HUD Layout Editor (3 saveable profiles)
    val hudLayout: HudLayoutConfig = HudLayoutConfig(),
    // Theme & Custom Assets
    val theme: ArmaxThemeConfig = ArmaxThemeConfig(),
    val loading: CustomLoadingConfig = CustomLoadingConfig(),
    val customModels: Map<String, CustomModelBinding> = emptyMap(),
    val customAudio: Map<String, CustomAudioEntry> = emptyMap(),
)
