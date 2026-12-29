package com.promyth74.armax.render

import android.app.ActivityManager
import android.content.Context
import com.promyth74.armax.core.WeaponDefinition
import com.promyth74.armax.core.WeaponSkinVariant

/**
 * Checks whether the device supports OpenGL ES 3.0 for lightweight Filament / SceneView .glb rendering.
 * Falls back cleanly to our GPU-accelerated 2.5D Compose Canvas showcase when ES 3.0 is unavailable.
 */
object RenderGpuCapability {
    fun isOpenGlEs30Supported(context: Context): Boolean = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        am.deviceConfigurationInfo.reqGlEsVersion >= 0x00030000
    }.getOrDefault(false)
}

enum class WorkbenchSlot(val label: String) {
    OPTIC("Optics"),
    MUZZLE("Emitter / Muzzle"),
    GRIP("Grip"),
    LASER("Tactical Laser"),
    MAGAZINE("Power Cell / Mag"),
    COSMETIC("Cosmetics"),
}

data class SocketTransform(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val offsetZ: Float = 0f,
    val scale: Float = 1f,
)

data class WorkbenchPart(
    val id: String,
    val name: String,
    val slot: WorkbenchSlot,
    val modelAssetPath: String? = null,
    val socket: SocketTransform = SocketTransform(),
    val damageDelta: Int = 0,
    val rpmDelta: Int = 0,
    val recoilMultiplier: Float = 1.0f,
    val adsSpeedDeltaMs: Int = 0,
    val magDelta: Int = 0,
    val zoomLabel: String = "1x",
    val suppressed: Boolean = false,
    val laserColorHex: Long? = null,
)

data class ModularBlasterLoadout(
    val weaponId: String,
    val skinId: String = "base_tactical",
    val opticId: String = "opt_iron",
    val muzzleId: String = "muz_std",
    val gripId: String = "grp_none",
    val laserId: String = "las_none",
    val magId: String = "mag_std",
    val beamColorOverrideHex: Long? = null,
    val charmId: String = "charm_wing",
    val tagCardId: String = "tag_promyth74",
)

data class EffectiveWeaponStats(
    val damage: Int,
    val fireRateRpm: Int,
    val magazineSize: Int,
    val adsSpeedMs: Int,
    val recoil: Float,
    val zoomLabel: String,
    val suppressed: Boolean,
    val laserColorHex: Long?,
    val beamColorHex: Long,
    val activeSkin: WeaponSkinVariant?,
)

/**
 * Exact Light Wars AR "Build Your Blaster" modular part catalog with socket transforms.
 * Players own modular parts once and swap them across compatible blasters & rifles.
 */
object BlasterWorkbenchCatalog {

    val optics: List<WorkbenchPart> = listOf(
        WorkbenchPart("opt_iron", "Iron Sights", WorkbenchSlot.OPTIC, null, SocketTransform(0f, -0.22f, 0f), adsSpeedDeltaMs = 0, zoomLabel = "1x"),
        WorkbenchPart("opt_red_dot", "Red Dot", WorkbenchSlot.OPTIC, "models/realistic_guns/ultimate_glb/Scope.glb", SocketTransform(0f, -0.24f, 0f, 0.7f), adsSpeedDeltaMs = -15, recoilMultiplier = 0.96f, zoomLabel = "1.25x"),
        WorkbenchPart("opt_holo", "Holo 1.25x", WorkbenchSlot.OPTIC, "models/realistic_guns/quaternius/OBJ/Accessories/Scope_1.obj", SocketTransform(0f, -0.25f, 0f, 0.75f), adsSpeedDeltaMs = -10, recoilMultiplier = 0.94f, zoomLabel = "1.25x"),
        WorkbenchPart("opt_2x", "2x Tactical", WorkbenchSlot.OPTIC, "models/realistic_guns/quaternius/OBJ/Accessories/Scope_1.obj", SocketTransform(0f, -0.26f, 0f, 0.85f), damageDelta = 2, recoilMultiplier = 0.90f, adsSpeedDeltaMs = 15, zoomLabel = "2x"),
        WorkbenchPart("opt_3x", "3x Prism", WorkbenchSlot.OPTIC, "models/realistic_guns/quaternius/OBJ/Accessories/Scope_2.obj", SocketTransform(0f, -0.26f, 0f, 0.90f), damageDelta = 3, recoilMultiplier = 0.88f, adsSpeedDeltaMs = 25, zoomLabel = "3x"),
        WorkbenchPart("opt_4x", "4x Marksman", WorkbenchSlot.OPTIC, "models/realistic_guns/quaternius/OBJ/Accessories/Scope_2.obj", SocketTransform(0f, -0.27f, 0f, 0.95f), damageDelta = 4, recoilMultiplier = 0.85f, adsSpeedDeltaMs = 35, zoomLabel = "4x"),
        WorkbenchPart("opt_6x", "6x Recon", WorkbenchSlot.OPTIC, "models/realistic_guns/quaternius/OBJ/Accessories/Scope_3.obj", SocketTransform(0f, -0.28f, 0f, 1.0f), damageDelta = 6, recoilMultiplier = 0.82f, adsSpeedDeltaMs = 55, zoomLabel = "6x"),
        WorkbenchPart("opt_8x", "8x Longshot", WorkbenchSlot.OPTIC, "models/realistic_guns/quaternius/OBJ/Accessories/Scope_3.obj", SocketTransform(0f, -0.28f, 0f, 1.1f), damageDelta = 8, recoilMultiplier = 0.80f, adsSpeedDeltaMs = 70, zoomLabel = "8x"),
    )

    val muzzles: List<WorkbenchPart> = listOf(
        WorkbenchPart("muz_std", "Standard Barrel", WorkbenchSlot.MUZZLE, null, SocketTransform(0.38f, -0.05f, 0f)),
        WorkbenchPart("muz_sup", "Suppressor", WorkbenchSlot.MUZZLE, "models/realistic_guns/quaternius/OBJ/Accessories/Silencer_1.obj", SocketTransform(0.42f, -0.05f, 0f, 0.9f), damageDelta = -1, recoilMultiplier = 0.86f, adsSpeedDeltaMs = 15, suppressed = true),
        WorkbenchPart("muz_comp", "Compensator", WorkbenchSlot.MUZZLE, "models/realistic_guns/quaternius/OBJ/Accessories/Silencer_Short.obj", SocketTransform(0.40f, -0.05f, 0f, 0.85f), damageDelta = 2, recoilMultiplier = 0.78f, adsSpeedDeltaMs = 10),
        WorkbenchPart("muz_plasma", "Plasma Splitter", WorkbenchSlot.MUZZLE, "models/realistic_guns/quaternius/OBJ/Accessories/Silencer_2.obj", SocketTransform(0.43f, -0.05f, 0f, 1.0f), damageDelta = 6, rpmDelta = -30, recoilMultiplier = 0.92f),
    )

    val grips: List<WorkbenchPart> = listOf(
        WorkbenchPart("grp_none", "No Grip", WorkbenchSlot.GRIP, null, SocketTransform(0.10f, 0.16f, 0f)),
        WorkbenchPart("grp_vert", "Vertical Foregrip", WorkbenchSlot.GRIP, "models/realistic_guns/quaternius/OBJ/Accessories/Grip.obj", SocketTransform(0.10f, 0.20f, 0f, 0.9f), recoilMultiplier = 0.80f, adsSpeedDeltaMs = 10),
        WorkbenchPart("grp_ang", "Angled Grip", WorkbenchSlot.GRIP, "models/realistic_guns/quaternius/OBJ/Accessories/Grip.obj", SocketTransform(0.12f, 0.18f, 0f, 0.85f), recoilMultiplier = 0.88f, adsSpeedDeltaMs = -30),
    )

    val lasers: List<WorkbenchPart> = listOf(
        WorkbenchPart("las_none", "None", WorkbenchSlot.LASER, null, SocketTransform(0.24f, 0.04f, 0f)),
        WorkbenchPart("las_red", "Red Laser", WorkbenchSlot.LASER, "models/realistic_guns/quaternius/OBJ/Accessories/Flashlight.obj", SocketTransform(0.24f, 0.04f, 0f, 0.7f), recoilMultiplier = 0.94f, adsSpeedDeltaMs = -15, laserColorHex = 0xFFFF4655L),
        WorkbenchPart("las_green", "Green Laser", WorkbenchSlot.LASER, "models/realistic_guns/quaternius/OBJ/Accessories/Flashlight.obj", SocketTransform(0.24f, 0.04f, 0f, 0.7f), recoilMultiplier = 0.92f, adsSpeedDeltaMs = -20, laserColorHex = 0xFF2CE59BL),
        WorkbenchPart("las_cyan", "Cyan Laser", WorkbenchSlot.LASER, "models/realistic_guns/quaternius/OBJ/Accessories/Flashlight.obj", SocketTransform(0.24f, 0.04f, 0f, 0.7f), recoilMultiplier = 0.90f, adsSpeedDeltaMs = -22, laserColorHex = 0xFF00F5D4L),
    )

    val magazines: List<WorkbenchPart> = listOf(
        WorkbenchPart("mag_std", "Standard Cell", WorkbenchSlot.MAGAZINE, null, SocketTransform(-0.08f, 0.18f, 0f)),
        WorkbenchPart("mag_ext", "Extended Cell", WorkbenchSlot.MAGAZINE, "models/kenney_blasters/Models/GLTF format/clipA.glb", SocketTransform(-0.08f, 0.22f, 0f, 1.0f), magDelta = 12, adsSpeedDeltaMs = 15),
        WorkbenchPart("mag_quick", "Quickdraw Mag", WorkbenchSlot.MAGAZINE, "models/kenney_blasters/Models/GLTF format/clipA.glb", SocketTransform(-0.08f, 0.20f, 0f, 0.95f), magDelta = 4, adsSpeedDeltaMs = -20),
        WorkbenchPart("mag_over", "Overcharge Core", WorkbenchSlot.MAGAZINE, "models/kenney_blasters/Models/GLTF format/foamBulletA.glb", SocketTransform(-0.08f, 0.21f, 0f, 1.05f), damageDelta = 5, rpmDelta = 40, magDelta = 6, recoilMultiplier = 1.08f),
    )

    fun computeEffectiveStats(weapon: WeaponDefinition, loadout: ModularBlasterLoadout): EffectiveWeaponStats {
        val optic = optics.firstOrNull { it.id == loadout.opticId } ?: optics.first()
        val muzzle = muzzles.firstOrNull { it.id == loadout.muzzleId } ?: muzzles.first()
        val grip = grips.firstOrNull { it.id == loadout.gripId } ?: grips.first()
        val laser = lasers.firstOrNull { it.id == loadout.laserId } ?: lasers.first()
        val mag = magazines.firstOrNull { it.id == loadout.magId } ?: magazines.first()
        val skin = weapon.skins.firstOrNull { it.id == loadout.skinId } ?: weapon.skins.firstOrNull()

        val parts = listOf(optic, muzzle, grip, laser, mag)
        val totalDmg = (weapon.baseDamage + parts.sumOf { it.damageDelta }).coerceAtLeast(1)
        val totalRpm = (weapon.fireRateRpm + parts.sumOf { it.rpmDelta }).coerceAtLeast(25)
        val totalMag = (weapon.magazineSize + parts.sumOf { it.magDelta }).coerceAtLeast(1)
        val totalAds = (weapon.adsSpeedMs + parts.sumOf { it.adsSpeedDeltaMs }).coerceAtLeast(80)
        val totalRecoil = parts.fold(weapon.recoil) { acc, p -> acc * p.recoilMultiplier }.coerceIn(0.08f, 1.5f)
        val beamHex = loadout.beamColorOverrideHex ?: skin?.beamColorHex ?: 0xFFFF4655L

        return EffectiveWeaponStats(
            damage = totalDmg,
            fireRateRpm = totalRpm,
            magazineSize = totalMag,
            adsSpeedMs = totalAds,
            recoil = totalRecoil,
            zoomLabel = optic.zoomLabel,
            suppressed = muzzle.suppressed,
            laserColorHex = laser.laserColorHex,
            beamColorHex = beamHex,
            activeSkin = skin,
        )
    }
}
