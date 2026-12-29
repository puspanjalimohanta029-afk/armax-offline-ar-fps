package com.promyth74.armax.vision

import com.promyth74.armax.core.TeamColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class HsvColor(
    val hueDeg: Float,     // 0..360
    val saturation: Float, // 0..1
    val value: Float,      // 0..1
)

data class TeamClassificationResult(
    val avgHsv: HsvColor,
    val detectedTeam: TeamColor,
    val isFriendlyFireBlocked: Boolean,
)

/**
 * Lighting-resilient HSV Hue jersey classifier used for TDM friendly-fire blocking.
 * Samples a 5x5 pixel grid inside the detected torso quadrilateral directly from
 * the CameraX YUV_420_888 ImageProxy buffer.
 */
object TeamColorClassifier {

    private const val MIN_TEAM_SATURATION = 0.24f
    private const val MIN_TEAM_VALUE = 0.16f

    fun rgbToHsv(r: Int, g: Int, b: Int): HsvColor {
        val rf = r.coerceIn(0, 255) / 255f
        val gf = g.coerceIn(0, 255) / 255f
        val bf = b.coerceIn(0, 255) / 255f
        val cMax = max(rf, max(gf, bf))
        val cMin = min(rf, min(gf, bf))
        val delta = cMax - cMin

        val hue = when {
            delta <= 1e-5f -> 0f
            cMax == rf -> 60f * (((gf - bf) / delta) % 6f)
            cMax == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val sat = if (cMax <= 1e-5f) 0f else delta / cMax
        return HsvColor(hueDeg = hue, saturation = sat, value = cMax)
    }

    fun circularHueDistanceDeg(a: Float, b: Float): Float {
        val raw = abs((a - b) % 360f)
        return min(raw, 360f - raw)
    }

    fun classifyAverageRgb(
        avgR: Int,
        avgG: Int,
        avgB: Int,
        shooterTeam: TeamColor,
        friendlyFireBlockerEnabled: Boolean = true,
        redCenterHueDeg: Float = 0f,
        blueCenterHueDeg: Float = 215f,
        toleranceDeg: Float = 32f,
    ): TeamClassificationResult {
        val hsv = rgbToHsv(avgR, avgG, avgB)
        val detectedTeam = when {
            hsv.saturation < MIN_TEAM_SATURATION || hsv.value < MIN_TEAM_VALUE -> TeamColor.NONE
            circularHueDistanceDeg(hsv.hueDeg, redCenterHueDeg) <= toleranceDeg -> TeamColor.RED
            circularHueDistanceDeg(hsv.hueDeg, blueCenterHueDeg) <= toleranceDeg -> TeamColor.BLUE
            else -> TeamColor.NONE
        }
        val blocked = friendlyFireBlockerEnabled &&
            shooterTeam != TeamColor.NONE &&
            detectedTeam == shooterTeam
        return TeamClassificationResult(
            avgHsv = hsv,
            detectedTeam = detectedTeam,
            isFriendlyFireBlocked = blocked,
        )
    }

    /**
     * Converts a single pixel from YUV_420_888 plane byte arrays to RGB using BT.601 coefficients.
     */
    fun yuvToRgb(
        yByte: Byte,
        uByte: Byte,
        vByte: Byte,
    ): Triple<Int, Int, Int> {
        val y = (yByte.toInt() and 0xFF)
        val u = (uByte.toInt() and 0xFF) - 128
        val v = (vByte.toInt() and 0xFF) - 128
        val r = (y + 1.402f * v).toInt().coerceIn(0, 255)
        val g = (y - 0.344136f * u - 0.714136f * v).toInt().coerceIn(0, 255)
        val b = (y + 1.772f * u).toInt().coerceIn(0, 255)
        return Triple(r, g, b)
    }

    /**
     * Computes average RGB over a 5x5 sampling grid centered inside the given normalized torso quad.
     */
    fun sample5x5TorsoRgb(
        width: Int,
        height: Int,
        yBytes: ByteArray,
        yRowStride: Int,
        uBytes: ByteArray,
        vBytes: ByteArray,
        uvRowStride: Int,
        uvPixelStride: Int,
        torsoQuad: List<PosePoint>,
    ): Triple<Int, Int, Int> {
        if (torsoQuad.isEmpty() || width <= 0 || height <= 0) return Triple(128, 128, 128)
        val cx = torsoQuad.map { it.x }.average().toFloat().coerceIn(0.05f, 0.95f)
        val cy = torsoQuad.map { it.y }.average().toFloat().coerceIn(0.05f, 0.95f)
        val minX = torsoQuad.minOf { it.x }
        val maxX = torsoQuad.maxOf { it.x }
        val minY = torsoQuad.minOf { it.y }
        val maxY = torsoQuad.maxOf { it.y }
        val spanX = ((maxX - minX) * 0.25f).coerceIn(0.02f, 0.14f)
        val spanY = ((maxY - minY) * 0.25f).coerceIn(0.02f, 0.14f)

        var sumR = 0
        var sumG = 0
        var sumB = 0
        var count = 0

        for (gx in -2..2) {
            for (gy in -2..2) {
                val nx = (cx + gx * (spanX / 2f)).coerceIn(0f, 0.999f)
                val ny = (cy + gy * (spanY / 2f)).coerceIn(0f, 0.999f)
                val px = (nx * width).toInt().coerceIn(0, width - 1)
                val py = (ny * height).toInt().coerceIn(0, height - 1)

                val yIdx = py * yRowStride + px
                val uvIdx = (py / 2) * uvRowStride + (px / 2) * uvPixelStride
                if (yIdx in yBytes.indices && uvIdx in uBytes.indices && uvIdx in vBytes.indices) {
                    val (r, g, b) = yuvToRgb(yBytes[yIdx], uBytes[uvIdx], vBytes[uvIdx])
                    sumR += r
                    sumG += g
                    sumB += b
                    count++
                }
            }
        }
        return if (count == 0) Triple(128, 128, 128) else Triple(sumR / count, sumG / count, sumB / count)
    }
}
