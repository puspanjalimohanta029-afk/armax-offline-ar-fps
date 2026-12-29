package com.promyth74.armax.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteOrder

class AssetModelIndexAndProceduralGlbTest {

    @Test
    fun resolvesNestedKenneyAndDashNames() {
        val available = listOf(
            "models/kenney_blasters/Models/GLB format/blaster-a.glb",
            "models/kenney_blasters/Models/GLTF format/blasterN.glb",
            "models/guns/Assault_Rifle.glb",
            "models/realistic_guns/flat_east/Flat Guns East/GLB/Sniper_Rifle_East.glb",
        )
        assertEquals(
            "models/kenney_blasters/Models/GLB format/blaster-a.glb",
            AssetModelIndex.resolveFromList(available, "models/kenney_blasters/blasterA.glb", "BLASTER"),
        )
        assertEquals(
            "models/kenney_blasters/Models/GLTF format/blasterN.glb",
            AssetModelIndex.resolveFromList(available, "blaster-n.glb", "BLASTER"),
        )
        assertEquals(
            "models/guns/Assault_Rifle.glb",
            AssetModelIndex.resolveFromList(available, "missing_ar.glb", "rifle"),
        )
    }

    @Test
    fun proceduralGlbsAreValidGltf2Binaries() {
        val samples = listOf(
            "hands" to ProceduralGlbFactory.buildTacticalHandsGlb(),
            "ammo" to ProceduralGlbFactory.buildAmmoSegmentGlb(0f, 0.96f, 0.83f),
            "drone" to ProceduralGlbFactory.buildAttackDroneGlb(),
            "zombie" to ProceduralGlbFactory.buildZombieEnemyGlb(),
            "crate" to ProceduralGlbFactory.buildSupplyCrateGlb(),
            "tower" to ProceduralGlbFactory.buildRecallTowerGlb(),
            "cube" to ProceduralGlbFactory.buildFallbackDiagnosticCubeGlb(),
        )
        for ((name, buf) in samples) {
            buf.order(ByteOrder.LITTLE_ENDIAN).rewind()
            val magic = buf.int
            val version = buf.int
            val totalLen = buf.int
            assertEquals("$name magic", 0x46546C67, magic)
            assertEquals("$name version", 2, version)
            assertEquals("$name totalLen", buf.capacity(), totalLen)

            val jsonLen = buf.int
            val jsonType = buf.int
            assertEquals("$name JSON chunk type", 0x4E4F534A, jsonType)
            assertEquals("$name JSON 4-byte aligned", 0, jsonLen % 4)
            val jsonBytes = ByteArray(jsonLen).also { buf.get(it) }
            val jsonStr = String(jsonBytes, Charsets.UTF_8)
            assertTrue("$name has glTF 2.0 version", jsonStr.contains("\"version\":\"2.0\""))
            assertTrue("$name has POSITION", jsonStr.contains("\"POSITION\""))
            assertTrue("$name has NORMAL", jsonStr.contains("\"NORMAL\""))

            val binLen = buf.int
            val binType = buf.int
            assertEquals("$name BIN chunk type", 0x004E4942, binType)
            assertEquals("$name BIN 4-byte aligned", 0, binLen % 4)
            assertEquals("$name exact remaining bytes", binLen, buf.remaining())
            assertNotNull(jsonStr)
        }
    }
}
