package com.promyth74.armax

import com.promyth74.armax.core.ArmaxCrashGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Verifies all weapon & enemy .glb assets referenced by Armax exist and have valid
 * uncompressed glTF 2.0 binary headers, pose_landmarker_lite.task is bundled, and
 * ArmaxCrashGuard formats diagnostic reports cleanly.
 */
class AssetIntegritySmokeTest {

    private fun resolveAssetsDir(): File {
        val candidates = listOf(File("src/main/assets"), File("app/src/main/assets"))
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/assets from cwd=${File(".").absolutePath}")
    }

    @Test
    fun allCatalogWeaponsAndEnemyGlbsExistWithValidGltf2Headers() {
        val assetsDir = resolveAssetsDir()
        val catalogFile = File(assetsDir, "data/weapons_catalog.json")
        assertTrue("weapons_catalog.json must exist", catalogFile.isFile)
        val catalogText = catalogFile.readText()
        val modelRegex = Regex(""""modelAssetPath"\s*:\s*"([^"]+)"""")
        val catalogPaths = modelRegex.findAll(catalogText).map { it.groupValues[1] }.toSet()
        assertTrue("Expected at least 32 weapon GLB entries, found ${catalogPaths.size}", catalogPaths.size >= 32)

        val requiredEnemyAndOpticPaths = setOf(
            "models/clean_glb/enemy_bot_operator.glb",
            "models/clean_glb/enemy_zombie.glb",
            "models/clean_glb/enemy_boss_zombie.glb",
            "models/clean_glb/enemy_drone.glb",
            "models/clean_glb/enemy_boss_drone.glb",
            "models/clean_glb/holo_ring_frame.glb",
        )

        (catalogPaths + requiredEnemyAndOpticPaths).sorted().forEach { relPath ->
            val file = File(assetsDir, relPath)
            assertTrue("Missing GLB asset: $relPath", file.isFile)
            val bytes = file.readBytes()
            assertTrue("GLB too small ($relPath): ${bytes.size} bytes", bytes.size >= 1024)
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val magic = buf.int
            val version = buf.int
            val totalLength = buf.int
            assertEquals("Invalid glTF magic in $relPath", 0x46546C67, magic)
            assertEquals("Invalid glTF version in $relPath", 2, version)
            assertEquals("glTF header length mismatch in $relPath", bytes.size, totalLength)
        }

        val poseTask = File(assetsDir, "models/pose_landmarker_lite.task")
        assertTrue("pose_landmarker_lite.task must exist", poseTask.isFile)
        assertTrue("pose_landmarker_lite.task must be non-empty", poseTask.length() > 100_000L)
    }

    @Test
    fun crashGuardFormatsReadableReport() {
        val report = ArmaxCrashGuard.formatReport(
            threadName = "main",
            throwable = IllegalStateException("Test AR entry error"),
            versionName = "1.6.2",
            versionCode = 12,
            timestampMs = 1_700_000_000_000L,
        )
        assertTrue(report.contains("ARMAX CRASH REPORT"))
        assertTrue(report.contains("1.6.2"))
        assertTrue(report.contains("Test AR entry error"))
        assertTrue(report.contains("IllegalStateException"))
    }
}
