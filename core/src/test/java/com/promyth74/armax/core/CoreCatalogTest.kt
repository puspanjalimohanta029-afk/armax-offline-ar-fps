package com.promyth74.armax.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreCatalogTest {
    @Test
    fun kenneyBlastersArePrimaryBackbone() {
        assertTrue(ArmaxAssetCatalog.kenneyBlasters.isNotEmpty())
        assertTrue(ArmaxAssetCatalog.kenneyBlasters.all { it.modelAssetPath.endsWith(".glb") })
        assertTrue(ArmaxAssetCatalog.kenneyBlasters.all { it.previewAssetPath != null })
    }

    @Test
    fun allCatalogAssetsExistOnDisk() {
        val assetsDir = listOf(
            File("../app/src/main/assets"),
            File("app/src/main/assets"),
        ).firstOrNull { it.isDirectory }
        assertTrue("Could not locate app/src/main/assets from ${File(".").absolutePath}", assetsDir != null)

        val missing = mutableListOf<String>()
        for (weapon in ArmaxAssetCatalog.allWeapons) {
            listOfNotNull(
                weapon.modelAssetPath,
                weapon.previewAssetPath,
                weapon.sfxFireAsset,
                weapon.sfxReloadAsset,
            ).forEach { rel ->
                if (!File(assetsDir, rel).isFile) missing += rel
            }
        }
        for (att in ArmaxAssetCatalog.defaultAttachments) {
            att.modelAssetPath?.let { rel ->
                if (!File(assetsDir, rel).isFile) missing += rel
            }
        }
        for (audioPath in ArmaxAudioCatalog.allCorePaths) {
            if (!File(assetsDir, audioPath).isFile) missing += audioPath
        }
        assertTrue("Missing catalog assets: $missing", missing.isEmpty())
    }

    @Test
    fun safeCollectionHelpersHandleEmptyAndPopulatedLists() {
        val list = mutableListOf("a", "b", "c")
        assertEquals("a", list.safeRemoveFirst())
        assertEquals("c", list.safeRemoveLast())
        assertEquals("b", list.safeRemoveFirst())
        assertNull(list.safeRemoveFirst())
        assertNull(list.safeRemoveLast())
    }
}
