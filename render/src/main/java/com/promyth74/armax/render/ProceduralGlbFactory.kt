package com.promyth74.armax.render

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.max

/**
 * Pure-Kotlin binary glTF 2.0 (`.glb`) generator for stylized tactical 3D meshes fed directly
 * into Filament's existing gltfio AssetLoader (UbershaderProvider).
 *
 * ZERO external `.mat` compiler required, ZERO OpenGL raw shader errors, works identically on
 * OpenGL ES 3.0 & Vulkan across Android 11–15 (OPPO F11 & iQOO Z10x).
 *
 * Builds:
 * - Stylized 3D Tactical Gloved Hands & Forearms gripping the first-person weapon
 * - Glowing Diegetic 3-Segment Ammo/Energy Bar mounted on top of the weapon receiver
 * - Multi-part 3D Attack Drone (chassis, swept wings, glowing spinning core)
 * - Multi-part 3D Zombie Enemy (torso, head, glowing magenta/crimson eyes, outstretched arms)
 * - 3D Supply Crate / Airdrop & 3D Recall Tower Beacon
 * - 3D Verification Cube (used only if an external .glb fails to parse)
 */
object ProceduralGlbFactory {

    data class BoxPart(
        val cx: Float,
        val cy: Float,
        val cz: Float,
        val sx: Float,
        val sy: Float,
        val sz: Float,
        val r: Float,
        val g: Float,
        val b: Float,
        val metallic: Float = 0.25f,
        val roughness: Float = 0.55f,
        val emissiveR: Float = 0f,
        val emissiveG: Float = 0f,
        val emissiveB: Float = 0f,
        val name: String = "part",
    )

    /** Builds a valid, 4-byte-aligned glTF 2.0 binary (.glb) buffer from colored PBR box parts. */
    fun buildGlbFromBoxes(parts: List<BoxPart>): ByteBuffer {
        require(parts.isNotEmpty()) { "ProceduralGlbFactory requires at least one box part" }

        // Each box has 24 vertices (4 per face for crisp flat normals) and 36 ushort indices
        val posFloatsPerBox = 24 * 3
        val normFloatsPerBox = 24 * 3
        val idxCountPerBox = 36

        val posChunkBytes = posFloatsPerBox * 4
        val normChunkBytes = normFloatsPerBox * 4
        val idxChunkBytes = idxCountPerBox * 2 // 72 bytes (already 4-byte aligned!)

        val binSize = parts.size * (posChunkBytes + normChunkBytes + idxChunkBytes)
        val binBuf = ByteBuffer.allocate(binSize).order(ByteOrder.LITTLE_ENDIAN)

        val bufferViews = mutableListOf<String>()
        val accessors = mutableListOf<String>()
        val materials = mutableListOf<String>()
        val meshes = mutableListOf<String>()
        val nodes = mutableListOf<String>()

        var offset = 0
        parts.forEachIndexed { idx, p ->
            val hx = p.sx * 0.5f
            val hy = p.sy * 0.5f
            val hz = p.sz * 0.5f

            val faces = arrayOf(
                // +Z front
                Triple(floatArrayOf(0f, 0f, 1f), arrayOf(
                    floatArrayOf(-hx, -hy, hz), floatArrayOf(hx, -hy, hz),
                    floatArrayOf(hx, hy, hz), floatArrayOf(-hx, hy, hz),
                ), idx),
                // -Z back
                Triple(floatArrayOf(0f, 0f, -1f), arrayOf(
                    floatArrayOf(hx, -hy, -hz), floatArrayOf(-hx, -hy, -hz),
                    floatArrayOf(-hx, hy, -hz), floatArrayOf(hx, hy, -hz),
                ), idx),
                // +X right
                Triple(floatArrayOf(1f, 0f, 0f), arrayOf(
                    floatArrayOf(hx, -hy, hz), floatArrayOf(hx, -hy, -hz),
                    floatArrayOf(hx, hy, -hz), floatArrayOf(hx, hy, hz),
                ), idx),
                // -X left
                Triple(floatArrayOf(-1f, 0f, 0f), arrayOf(
                    floatArrayOf(-hx, -hy, -hz), floatArrayOf(-hx, -hy, hz),
                    floatArrayOf(-hx, hy, hz), floatArrayOf(-hx, hy, -hz),
                ), idx),
                // +Y top
                Triple(floatArrayOf(0f, 1f, 0f), arrayOf(
                    floatArrayOf(-hx, hy, hz), floatArrayOf(hx, hy, hz),
                    floatArrayOf(hx, hy, -hz), floatArrayOf(-hx, hy, -hz),
                ), idx),
                // -Y bottom
                Triple(floatArrayOf(0f, -1f, 0f), arrayOf(
                    floatArrayOf(-hx, -hy, -hz), floatArrayOf(hx, -hy, -hz),
                    floatArrayOf(hx, -hy, hz), floatArrayOf(-hx, -hy, hz),
                ), idx),
            )

            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY

            val posOffset = offset
            for ((_, corners, _) in faces) {
                for (c in corners) {
                    val vx = c[0] + p.cx
                    val vy = c[1] + p.cy
                    val vz = c[2] + p.cz
                    binBuf.putFloat(vx)
                    binBuf.putFloat(vy)
                    binBuf.putFloat(vz)
                    minX = min(minX, vx); minY = min(minY, vy); minZ = min(minZ, vz)
                    maxX = max(maxX, vx); maxY = max(maxY, vy); maxZ = max(maxZ, vz)
                }
            }
            offset += posChunkBytes

            val normOffset = offset
            for ((nrm, _, _) in faces) {
                repeat(4) {
                    binBuf.putFloat(nrm[0])
                    binBuf.putFloat(nrm[1])
                    binBuf.putFloat(nrm[2])
                }
            }
            offset += normChunkBytes

            val idxOffset = offset
            for (f in 0 until 6) {
                val base = (f * 4).toShort()
                binBuf.putShort(base)
                binBuf.putShort((base + 1).toShort())
                binBuf.putShort((base + 2).toShort())
                binBuf.putShort(base)
                binBuf.putShort((base + 2).toShort())
                binBuf.putShort((base + 3).toShort())
            }
            offset += idxChunkBytes

            val bvPos = bufferViews.size
            bufferViews += """{"buffer":0,"byteOffset":$posOffset,"byteLength":$posChunkBytes,"target":34962}"""
            val bvNorm = bufferViews.size
            bufferViews += """{"buffer":0,"byteOffset":$normOffset,"byteLength":$normChunkBytes,"target":34962}"""
            val bvIdx = bufferViews.size
            bufferViews += """{"buffer":0,"byteOffset":$idxOffset,"byteLength":$idxChunkBytes,"target":34963}"""

            val accPos = accessors.size
            accessors += """{"bufferView":$bvPos,"componentType":5126,"count":24,"type":"VEC3","min":[$minX,$minY,$minZ],"max":[$maxX,$maxY,$maxZ]}"""
            val accNorm = accessors.size
            accessors += """{"bufferView":$bvNorm,"componentType":5126,"count":24,"type":"VEC3"}"""
            val accIdx = accessors.size
            accessors += """{"bufferView":$bvIdx,"componentType":5123,"count":36,"type":"SCALAR"}"""

            val matIdx = materials.size
            val emissiveStr = if (p.emissiveR > 0f || p.emissiveG > 0f || p.emissiveB > 0f) {
                ""","emissiveFactor":[${p.emissiveR},${p.emissiveG},${p.emissiveB}]"""
            } else ""
            materials += """{"name":"mat_${p.name}","pbrMetallicRoughness":{"baseColorFactor":[${p.r},${p.g},${p.b},1.0],"metallicFactor":${p.metallic},"roughnessFactor":${p.roughness}}$emissiveStr}"""

            val meshIdx = meshes.size
            meshes += """{"primitives":[{"attributes":{"POSITION":$accPos,"NORMAL":$accNorm},"indices":$accIdx,"material":$matIdx}]}"""
            nodes += """{"name":"${p.name}","mesh":$meshIdx}"""
        }

        val nodeIndices = (0 until nodes.size).joinToString(",")
        val jsonRaw = """{"asset":{"version":"2.0","generator":"ArmaxProceduralGlb"},"scene":0,"scenes":[{"nodes":[$nodeIndices]}],"nodes":[${nodes.joinToString(",")}],"meshes":[${meshes.joinToString(",")}],"materials":[${materials.joinToString(",")}],"accessors":[${accessors.joinToString(",")}],"bufferViews":[${bufferViews.joinToString(",")}],"buffers":[{"byteLength":$binSize}]}"""
        val jsonBytesUnpadded = jsonRaw.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (jsonBytesUnpadded.size % 4)) % 4
        val jsonChunkLen = jsonBytesUnpadded.size + jsonPad

        val totalLen = 12 + 8 + jsonChunkLen + 8 + binSize
        val glb = ByteBuffer.allocateDirect(totalLen).order(ByteOrder.LITTLE_ENDIAN)

        // GLB Header
        glb.putInt(0x46546C67) // "glTF"
        glb.putInt(2)          // version 2
        glb.putInt(totalLen)

        // JSON chunk
        glb.putInt(jsonChunkLen)
        glb.putInt(0x4E4F534A) // "JSON"
        glb.put(jsonBytesUnpadded)
        repeat(jsonPad) { glb.put(0x20.toByte()) }

        // BIN chunk
        glb.putInt(binSize)
        glb.putInt(0x004E4942) // "BIN\0"
        glb.put(binBuf.array())

        glb.rewind()
        return glb
    }

    /** Stylized first-person tactical gloved hands + forearm sleeves gripping the weapon. */
    fun buildTacticalHandsGlb(): ByteBuffer = buildGlbFromBoxes(
        listOf(
            // Right firing hand palm & armored knuckle guard
            BoxPart(0.032f, -0.075f, 0.088f, 0.056f, 0.068f, 0.078f, 0.14f, 0.16f, 0.19f, 0.2f, 0.65f, name = "r_glove"),
            BoxPart(0.032f, -0.050f, 0.066f, 0.058f, 0.018f, 0.026f, 0.28f, 0.30f, 0.34f, 0.65f, 0.35f, name = "r_knuckle"),
            // Right tactical wrist cuff & sleeve
            BoxPart(0.050f, -0.105f, 0.175f, 0.068f, 0.064f, 0.140f, 0.11f, 0.12f, 0.14f, 0.1f, 0.85f, name = "r_sleeve"),
            BoxPart(0.044f, -0.086f, 0.126f, 0.064f, 0.018f, 0.024f, 0.92f, 0.69f, 0.08f, 0.4f, 0.4f, 0.18f, 0.12f, 0.0f, name = "r_gold_trim"),
            // Left support hand gripping foregrip/rail
            BoxPart(-0.048f, -0.060f, -0.055f, 0.054f, 0.052f, 0.076f, 0.14f, 0.16f, 0.19f, 0.2f, 0.65f, name = "l_glove"),
            BoxPart(-0.050f, -0.040f, -0.068f, 0.056f, 0.015f, 0.024f, 0.28f, 0.30f, 0.34f, 0.65f, 0.35f, name = "l_knuckle"),
            // Left forearm sleeve angled inward from bottom-left
            BoxPart(-0.095f, -0.110f, 0.065f, 0.066f, 0.060f, 0.185f, 0.10f, 0.11f, 0.13f, 0.1f, 0.85f, name = "l_sleeve"),
            BoxPart(-0.065f, -0.075f, -0.012f, 0.062f, 0.016f, 0.020f, 0.0f, 0.86f, 0.78f, 0.3f, 0.3f, 0.0f, 0.32f, 0.28f, name = "l_cyan_band"),
        ),
    )

    /** Hollow open-window 3D holographic reflex sight (rail base at y=0, empty center aperture at y=+0.055). */
    fun buildHollowHoloSightGlb(): ByteBuffer = buildGlbFromBoxes(
        listOf(
            BoxPart(0.0f, 0.008f, 0.0f, 0.056f, 0.016f, 0.072f, 0.14f, 0.16f, 0.19f, 0.85f, 0.30f, name = "holo_base"),
            BoxPart(-0.036f, 0.055f, 0.0f, 0.006f, 0.080f, 0.022f, 0.16f, 0.18f, 0.22f, 0.88f, 0.28f, name = "holo_left"),
            BoxPart(0.036f, 0.055f, 0.0f, 0.006f, 0.080f, 0.022f, 0.16f, 0.18f, 0.22f, 0.88f, 0.28f, name = "holo_right"),
            BoxPart(0.0f, 0.094f, 0.0f, 0.078f, 0.007f, 0.022f, 0.16f, 0.18f, 0.22f, 0.88f, 0.28f, name = "holo_top"),
            BoxPart(-0.031f, 0.055f, 0.0f, 0.0025f, 0.068f, 0.006f, 0.0f, 0.96f, 0.83f, 0.1f, 0.15f, 0.0f, 0.92f, 0.80f, name = "holo_glow_l"),
            BoxPart(0.031f, 0.055f, 0.0f, 0.0025f, 0.068f, 0.006f, 0.0f, 0.96f, 0.83f, 0.1f, 0.15f, 0.0f, 0.92f, 0.80f, name = "holo_glow_r"),
            BoxPart(0.0f, 0.089f, 0.0f, 0.064f, 0.0025f, 0.006f, 0.0f, 0.96f, 0.83f, 0.1f, 0.15f, 0.0f, 0.92f, 0.80f, name = "holo_glow_t"),
        ),
    )

    /** Diegetic single glowing energy/ammo bar segment (retained for compatibility/tests). */
    fun buildAmmoSegmentGlb(r: Float, g: Float, b: Float): ByteBuffer = buildGlbFromBoxes(
        listOf(
            BoxPart(0f, 0f, 0f, 0.018f, 0.010f, 0.032f, r, g, b, 0.1f, 0.2f, r * 0.95f, g * 0.95f, b * 0.95f, name = "ammo_seg"),
        ),
    )

    /** Multi-part stylized 3D hovering attack Drone (metallic chassis, swept wings, glowing core). */
    fun buildAttackDroneGlb(): ByteBuffer = buildGlbFromBoxes(
        listOf(
            BoxPart(0f, 0f, 0f, 0.56f, 0.26f, 0.56f, 0.20f, 0.24f, 0.30f, 0.8f, 0.35f, name = "drone_body"),
            BoxPart(0f, 0.04f, -0.30f, 0.28f, 0.20f, 0.14f, 1.0f, 0.22f, 0.25f, 0.2f, 0.2f, 0.95f, 0.12f, 0.15f, name = "drone_eye_core"),
            BoxPart(-0.56f, 0.05f, 0f, 0.58f, 0.08f, 0.26f, 0.14f, 0.17f, 0.22f, 0.85f, 0.3f, name = "wing_l"),
            BoxPart(0.56f, 0.05f, 0f, 0.58f, 0.08f, 0.26f, 0.14f, 0.17f, 0.22f, 0.85f, 0.3f, name = "wing_r"),
            BoxPart(-0.82f, 0.12f, 0f, 0.16f, 0.14f, 0.30f, 0.0f, 0.92f, 0.84f, 0.2f, 0.2f, 0.0f, 0.65f, 0.60f, name = "thruster_l"),
            BoxPart(0.82f, 0.12f, 0f, 0.16f, 0.14f, 0.30f, 0.0f, 0.92f, 0.84f, 0.2f, 0.2f, 0.0f, 0.65f, 0.60f, name = "thruster_r"),
            BoxPart(0f, -0.18f, 0.08f, 0.34f, 0.12f, 0.34f, 0.12f, 0.14f, 0.18f, 0.7f, 0.4f, name = "turret_pod"),
        ),
    )

    /** Articulated stylized low-poly 3D Zombie with glowing eyes & outstretched arms. */
    fun buildZombieEnemyGlb(): ByteBuffer = buildGlbFromBoxes(
        listOf(
            // Legs
            BoxPart(-0.14f, -0.68f, 0f, 0.18f, 0.62f, 0.20f, 0.16f, 0.18f, 0.22f, 0.05f, 0.9f, name = "leg_l"),
            BoxPart(0.14f, -0.68f, 0f, 0.18f, 0.62f, 0.20f, 0.16f, 0.18f, 0.22f, 0.05f, 0.9f, name = "leg_r"),
            // Tattered torso
            BoxPart(0f, -0.05f, 0f, 0.52f, 0.66f, 0.28f, 0.25f, 0.19f, 0.30f, 0.05f, 0.88f, name = "torso"),
            // Chest wound glow
            BoxPart(0.06f, 0.02f, 0.145f, 0.14f, 0.14f, 0.03f, 0.67f, 0.28f, 0.74f, 0.1f, 0.3f, 0.42f, 0.12f, 0.48f, name = "core_scar"),
            // Hunched head
            BoxPart(0f, 0.50f, 0.05f, 0.36f, 0.36f, 0.34f, 0.34f, 0.46f, 0.36f, 0.05f, 0.80f, name = "head"),
            // Glowing magenta/crimson eyes
            BoxPart(-0.08f, 0.52f, 0.225f, 0.07f, 0.05f, 0.03f, 1.0f, 0.18f, 0.35f, 0.1f, 0.1f, 1.0f, 0.15f, 0.45f, name = "eye_l"),
            BoxPart(0.08f, 0.52f, 0.225f, 0.07f, 0.05f, 0.03f, 1.0f, 0.18f, 0.35f, 0.1f, 0.1f, 1.0f, 0.15f, 0.45f, name = "eye_r"),
            // Outstretched attacking arms
            BoxPart(-0.34f, 0.10f, 0.26f, 0.16f, 0.16f, 0.58f, 0.34f, 0.46f, 0.36f, 0.05f, 0.82f, name = "arm_l"),
            BoxPart(0.34f, 0.06f, 0.28f, 0.16f, 0.16f, 0.58f, 0.34f, 0.46f, 0.36f, 0.05f, 0.82f, name = "arm_r"),
        ),
    )

    /** 3D Military Airdrop / Supply Crate with glowing Battleground Gold straps. */
    fun buildSupplyCrateGlb(): ByteBuffer = buildGlbFromBoxes(
        listOf(
            BoxPart(0f, 0f, 0f, 0.85f, 0.72f, 0.85f, 0.14f, 0.24f, 0.18f, 0.3f, 0.65f, name = "crate_body"),
            BoxPart(0f, 0.38f, 0f, 0.90f, 0.10f, 0.90f, 0.92f, 0.69f, 0.08f, 0.7f, 0.3f, 0.22f, 0.14f, 0.0f, name = "crate_lid"),
            BoxPart(0f, 0f, 0.435f, 0.18f, 0.74f, 0.03f, 1.0f, 0.82f, 0.18f, 0.6f, 0.3f, 0.35f, 0.24f, 0.0f, name = "strap_f"),
            BoxPart(0f, 0.68f, 0f, 0.14f, 0.14f, 0.14f, 1.0f, 0.86f, 0.25f, 0.1f, 0.1f, 0.95f, 0.72f, 0.12f, name = "beacon"),
        ),
    )

    /** 3D Tactical Recall Tower Pylon with glowing cyan ring. */
    fun buildRecallTowerGlb(): ByteBuffer = buildGlbFromBoxes(
        listOf(
            BoxPart(0f, -0.75f, 0f, 0.56f, 0.22f, 0.56f, 0.15f, 0.18f, 0.22f, 0.8f, 0.35f, name = "base"),
            BoxPart(0f, 0f, 0f, 0.22f, 1.45f, 0.22f, 0.20f, 0.24f, 0.30f, 0.85f, 0.30f, name = "mast"),
            BoxPart(0f, 0.78f, 0f, 0.48f, 0.10f, 0.48f, 0.16f, 0.71f, 0.96f, 0.2f, 0.2f, 0.16f, 0.71f, 0.96f, name = "halo"),
            BoxPart(0f, 0.92f, 0f, 0.18f, 0.20f, 0.18f, 0.0f, 0.96f, 0.83f, 0.1f, 0.1f, 0.0f, 0.96f, 0.83f, name = "beacon_core"),
        ),
    )

    /** Bright verification test cube (shown ONLY as last-resort diagnostic if a .glb fails to load). */
    fun buildFallbackDiagnosticCubeGlb(): ByteBuffer = buildGlbFromBoxes(
        listOf(
            BoxPart(0f, 0f, 0f, 0.4f, 0.4f, 0.4f, 0.92f, 0.69f, 0.08f, 0.4f, 0.3f, 0.45f, 0.30f, 0.0f, name = "diag_cube"),
        ),
    )
}
