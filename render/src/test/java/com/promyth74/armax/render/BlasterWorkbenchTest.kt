package com.promyth74.armax.render

import com.promyth74.armax.core.HapticProfile
import com.promyth74.armax.core.SkinRarity
import com.promyth74.armax.core.WeaponClass
import com.promyth74.armax.core.WeaponDefinition
import com.promyth74.armax.core.WeaponSkinVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlasterWorkbenchTest {
    private val sampleWeapon = WeaponDefinition(
        id = "kb_a",
        displayName = "Pulse Blaster A",
        weaponClass = WeaponClass.BLASTER,
        pack = "kenney_blasters",
        modelAssetPath = "models/kenney_blasters/Models/GLTF format/blasterA.glb",
        sfxFireAsset = "audio/default_sfx/weapons/blaster_pistol.ogg",
        sfxSuppressedAsset = "audio/default_sfx/weapons/laser_zing.ogg",
        sfxReloadAsset = "audio/default_sfx/mechanics/blaster_reload.ogg",
        baseDamage = 24,
        fireRateRpm = 420,
        magazineSize = 20,
        reloadMs = 1350L,
        recoil = 0.40f,
        adsSpeedMs = 150,
        hapticProfile = HapticProfile.MEDIUM_45MS,
        skins = listOf(
            WeaponSkinVariant("base_tactical", "Base Tactical", SkinRarity.STANDARD, 0xFFE8EEF5, 0.4f, 0.6f, 0x0, 0f, 0xFFFFD426, 0xFFFFD426),
            WeaponSkinVariant("cyber_phonk_neon", "Cyber Phonk Neon", SkinRarity.EPIC, 0xFF1A1033, 0.7f, 0.28f, 0xFF2CE59B, 1.3f, 0xFF2CE59B, 0xFF2CE59B),
            WeaponSkinVariant("promyth_gold_mythic", "Promyth Gold/Mythic", SkinRarity.MYTHIC, 0xFFD4AF37, 0.96f, 0.16f, 0xFFFF4655, 1.6f, 0xFFFF4655, 0xFFFFD426),
        ),
    )

    @Test
    fun sixSlotAttachmentsDynamicallyModifyStatsAndSuppressedFlag() {
        val loadout = ModularBlasterLoadout(
            weaponId = "kb_a",
            skinId = "cyber_phonk_neon",
            opticId = "opt_4x",
            muzzleId = "muz_sup",
            gripId = "grp_vert",
            laserId = "las_cyan",
            magId = "mag_ext",
        )
        val stats = BlasterWorkbenchCatalog.computeEffectiveStats(sampleWeapon, loadout)
        assertTrue(stats.suppressed)
        assertEquals("4x", stats.zoomLabel)
        assertEquals(32, stats.magazineSize) // 20 + 12
        assertEquals(27, stats.damage) // 24 + 4 (4x) - 1 (sup)
        assertTrue(stats.recoil < sampleWeapon.recoil)
        assertEquals(0xFF00F5D4L, stats.laserColorHex)
        assertEquals("Cyber Phonk Neon", stats.activeSkin?.name)
    }
}
