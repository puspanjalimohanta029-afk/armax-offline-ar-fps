package com.promyth74.armax.core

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
    fun safeCollectionHelpersHandleEmptyAndPopulatedLists() {
        val list = mutableListOf("a", "b", "c")
        assertEquals("a", list.safeRemoveFirst())
        assertEquals("c", list.safeRemoveLast())
        assertEquals("b", list.safeRemoveFirst())
        assertNull(list.safeRemoveFirst())
        assertNull(list.safeRemoveLast())
    }
}
