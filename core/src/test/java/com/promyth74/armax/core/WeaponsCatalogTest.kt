package com.promyth74.armax.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeaponsCatalogTest {

    private fun assetsDir(): File = listOf(
        File("../app/src/main/assets"),
        File("app/src/main/assets"),
    ).first { it.isDirectory }

    @Test
    fun weaponsCatalogHas32WeaponsAnd96SkinVariantsAllVerifiedOnDisk() {
        val assets = assetsDir()
        val jsonFile = File(assets, "data/weapons_catalog.json")
        assertTrue("weapons_catalog.json missing", jsonFile.isFile)

        val doc = WeaponsCatalogLoader.parseJson(jsonFile.readText())
        assertEquals(32, doc.weapons.size)
        assertEquals(96, doc.weapons.sumOf { it.skins.size })

        // Verify exact class counts
        val counts = doc.weapons.groupingBy { it.weaponClass }.eachCount()
        assertEquals(7, counts[WeaponClass.AR])
        assertEquals(6, counts[WeaponClass.SMG])
        assertEquals(5, counts[WeaponClass.SNIPER])
        assertEquals(4, counts[WeaponClass.SHOTGUN])
        assertEquals(4, counts[WeaponClass.PISTOL])
        assertEquals(2, counts[WeaponClass.HEAVY])
        assertEquals(4, counts[WeaponClass.BLASTER])

        // Verify every referenced asset exists on disk
        val missing = mutableListOf<String>()
        doc.weapons.forEach { w ->
            assertEquals("Weapon ${w.id} must have 3 custom skins", 3, w.skins.size)
            listOfNotNull(w.modelAssetPath, w.previewAssetPath, w.sfxFireAsset, w.sfxSuppressedAsset, w.sfxReloadAsset)
                .forEach { rel -> if (!File(assets, rel).isFile) missing += "${w.id}:$rel" }
        }
        assertTrue("Missing catalog assets: $missing", missing.isEmpty())

        // Verify all 18 AudioEventType defaults exist on disk
        val missingAudio = AudioEventType.entries.filterNot { File(assets, it.defaultAssetPath).isFile }
        assertTrue("Missing AudioEventType defaults: $missingAudio", missingAudio.isEmpty())
    }

    @Test
    fun shotgunSpreadAndAoeSplashMathAreAccurate() {
        val pellets = WeaponsCatalogLoader.generatePelletOffsets(8, 8.5f)
        assertEquals(8, pellets.size)
        assertEquals(0f to 0f, pellets.first())

        val direct = WeaponsCatalogLoader.computeAoeSplashDamage(110, 4.5f, 0f)
        val mid = WeaponsCatalogLoader.computeAoeSplashDamage(110, 4.5f, 2.25f)
        val outside = WeaponsCatalogLoader.computeAoeSplashDamage(110, 4.5f, 5.0f)
        assertEquals(110, direct)
        assertTrue(mid in 50..85)
        assertEquals(0, outside)
    }
}
