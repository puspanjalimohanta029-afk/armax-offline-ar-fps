package com.promyth74.armax.render

/**
 * 3-Point Filament/Canvas Studio Lighting Rig tuned for low-poly Kenney Blaster Kit
 * models so every bevel has warm key contrast, crisp cyan/amber rim highlights,
 * and zero flat/black unlit polygons.
 */
data class StudioLightingRig(
    val keyColorHex: Long = 0xFFFFF4E0, // Warm-white directional key light
    val keyIntensity: Float = 1.0f,
    val rimCyanHex: Long = 0xFF4FC3F7, // Cool cyan rim edge highlight
    val rimAmberHex: Long = 0xFFFFD426, // Warm amber counter-rim highlight
    val ambientIblHex: Long = 0xFF1F2A38, // Soft cool ambient bounce
    val ambientStrength: Float = 0.42f,
)

/**
 * 3 Distinct stylized PBR Skin Presets applied at runtime across both the
 * Lobby 3D Kenney showcase and First-Person AR combat weapon rig.
 */
enum class KenneyPbrSkinPreset(
    val id: String,
    val label: String,
    val shortLabel: String,
    val tintHex: Long,
    val rimHex: Long,
    val beamColorHex: Long,
    val muzzleFlashHex: Long,
    val tintAlpha: Float,
    val emissiveBoost: Float,
    val metallic: Float,
    val roughness: Float,
) {
    KENNEY_CLEAN_TACTICAL(
        id = "kenney_clean_tactical",
        label = "Kenney Clean Tactical",
        shortLabel = "TACTICAL",
        tintHex = 0xFFFFFFFF,
        rimHex = 0xFF4FC3F7,
        beamColorHex = 0xFF4FC3F7,
        muzzleFlashHex = 0xFFFFD426,
        tintAlpha = 0.0f,
        emissiveBoost = 0.18f,
        metallic = 0.42f,
        roughness = 0.48f,
    ),
    CYBER_PHONK_NEON(
        id = "cyber_phonk_neon",
        label = "Cyber Phonk Neon",
        shortLabel = "CYBER NEON",
        tintHex = 0xFF00E5FF,
        rimHex = 0xFFFF2EE6,
        beamColorHex = 0xFF00E5FF,
        muzzleFlashHex = 0xFFFF2EE6,
        tintAlpha = 0.24f,
        emissiveBoost = 0.65f,
        metallic = 0.65f,
        roughness = 0.30f,
    ),
    PROMYTH_GOLD_MYTHIC(
        id = "promyth_gold_mythic",
        label = "Promyth Gold/Mythic",
        shortLabel = "GOLD MYTHIC",
        tintHex = 0xFFFFD426,
        rimHex = 0xFFFF4655,
        beamColorHex = 0xFFFFD426,
        muzzleFlashHex = 0xFFFF4655,
        tintAlpha = 0.28f,
        emissiveBoost = 0.55f,
        metallic = 0.92f,
        roughness = 0.20f,
    ),
}

object KenneyAssetPaths {
    const val DEFAULT_HERO_BLASTER_GLB = "models/kenney_blasters/Models/GLTF format/blasterB.glb"
    const val DEFAULT_HERO_BLASTER_PNG = "models/kenney_blasters/Side/blasterB.png"
    const val CLIP_GLB = "models/kenney_blasters/Models/GLTF format/clipA.glb"
    const val TARGET_A_GLB = "models/kenney_blasters/Models/GLTF format/targetA.glb"
    const val TARGET_B_GLB = "models/kenney_blasters/Models/GLTF format/targetB.glb"
    const val BULLET_A_GLB = "models/kenney_blasters/Models/GLTF format/foamBulletA.glb"
    const val BULLET_B_GLB = "models/kenney_blasters/Models/GLTF format/foamBulletB.glb"
}
