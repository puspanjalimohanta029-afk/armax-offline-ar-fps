package com.promyth74.armax.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.promyth74.armax.core.TeamColor
import java.io.ByteArrayOutputStream

data class DetectedPoseFrame(
    val landmarks: List<PosePoint>,
    val bounds: TargetBounds?,
    val torsoAvgRgb: Triple<Int, Int, Int>,
    val teamResult: TeamClassificationResult,
    val inferenceLatencyMs: Long,
    val thermalState: ThermalModeState,
    val timestampMs: Long,
)

/**
 * Offline MediaPipe Pose Landmarker helper referencing google-ai-edge/mediapipe-samples.
 * Bundles models/pose_landmarker_lite.task inside app/src/main/assets/ (ZERO network calls).
 * Features OPPO F11 Thermal Saver (15 FPS idle -> instant 30 FPS on ADS/Scope/Fire).
 */
class ArmaxPoseLandmarkerHelper(
    private val context: Context,
    private val config: PoseDetectorConfig = PoseDetectorConfig(),
    private val onPoseDetected: (DetectedPoseFrame) -> Unit,
    private val onError: (String) -> Unit = {},
) {
    private var poseLandmarker: PoseLandmarker? = null
    val thermalController = PoseThermalController(
        idleIntervalMs = (1000L / config.idleFps.coerceAtLeast(1)),
        activeIntervalMs = (1000L / config.activeFps.coerceAtLeast(1)),
    )

    @Volatile
    private var lastTorsoRgb: Triple<Int, Int, Int> = Triple(128, 128, 128)

    @Volatile
    private var lastTorsoQuad: List<PosePoint> = emptyList()

    @Volatile
    private var latestTeamConfig: TeamSamplerConfig = TeamSamplerConfig()

    data class TeamSamplerConfig(
        val shooterTeam: TeamColor = TeamColor.RED,
        val friendlyFireBlockerEnabled: Boolean = true,
        val redCenterHueDeg: Float = 0f,
        val blueCenterHueDeg: Float = 215f,
        val toleranceDeg: Float = 30f,
    )

    fun updateTeamConfig(cfg: TeamSamplerConfig) {
        latestTeamConfig = cfg
    }

    private val poseLock = Any()

    fun initialize(useGpuIfAvailable: Boolean = false) {
        synchronized(poseLock) {
            if (poseLandmarker != null) return
            val modelOk = runCatching {
                context.assets.open(config.modelAssetPath).use { it.available() > 1024 }
            }.getOrDefault(false)
            if (!modelOk) {
                onError("Offline Pose model missing or empty: ${config.modelAssetPath}")
                return
            }
            val delegateOrder = if (useGpuIfAvailable) listOf(Delegate.GPU, Delegate.CPU) else listOf(Delegate.CPU)
            for (delegate in delegateOrder) {
                val ok = try {
                    val baseOptions = BaseOptions.builder()
                        .setDelegate(delegate)
                        .setModelAssetPath(config.modelAssetPath)
                        .build()
                    val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                        .setBaseOptions(baseOptions)
                        .setOutputSegmentationMasks(false)
                        .setMinPoseDetectionConfidence(config.minDetectionConfidence)
                        .setMinTrackingConfidence(config.minTrackingConfidence)
                        .setMinPosePresenceConfidence(config.minPresenceConfidence)
                        .setNumPoses(config.maxNumPoses)
                        .setRunningMode(RunningMode.LIVE_STREAM)
                        .setResultListener { result, _ -> handleResult(result) }
                        .setErrorListener { error -> onError(error.message ?: "PoseLandmarker error") }
                        .build()
                    poseLandmarker = PoseLandmarker.createFromOptions(context, options)
                    true
                } catch (ex: Throwable) {
                    if (delegate == Delegate.CPU) {
                        onError("Offline Pose model init failed: ${ex.javaClass.simpleName}: ${ex.message}")
                    }
                    false
                }
                if (ok) return
            }
        }
    }

    fun notifyCombatBoost() {
        thermalController.onCombatAction(SystemClock.uptimeMillis())
    }

    fun analyzeFrame(
        imageProxy: ImageProxy,
        thermalSaverEnabled: Boolean,
        isAdsActive: Boolean,
        onSampleCenterRgb: ((Triple<Int, Int, Int>) -> Unit)? = null,
    ) {
        val nowMs = SystemClock.uptimeMillis()

        // Always sample center RGB quickly if calibration wizard requested it
        if (onSampleCenterRgb != null) {
            extractYuvPlanes(imageProxy)?.let { planes ->
                val centerQuad = listOf(
                    PosePoint(0.45f, 0.45f),
                    PosePoint(0.55f, 0.45f),
                    PosePoint(0.55f, 0.55f),
                    PosePoint(0.45f, 0.55f),
                )
                val rgb = TeamColorClassifier.sample5x5TorsoRgb(
                    width = imageProxy.width,
                    height = imageProxy.height,
                    yBytes = planes.y,
                    yRowStride = planes.yRowStride,
                    uBytes = planes.u,
                    vBytes = planes.v,
                    uvRowStride = planes.uvRowStride,
                    uvPixelStride = planes.uvPixelStride,
                    torsoQuad = centerQuad,
                )
                onSampleCenterRgb(rgb)
            }
        }

        // Refresh torso 5x5 YUV->RGB sample inside last detected torso quad
        val quad = lastTorsoQuad
        if (quad.isNotEmpty()) {
            updateTorsoSampleFromImageProxy(imageProxy, quad)
        }

        val landmarker = poseLandmarker ?: run {
            imageProxy.close()
            return
        }

        if (!thermalController.shouldAnalyzeFrame(nowMs, thermalSaverEnabled, isAdsActive)) {
            imageProxy.close()
            return
        }

        try {
            val bitmap = imageProxyToRotatedBitmap(imageProxy)
            if (bitmap != null) {
                val mpImage = BitmapImageBuilder(bitmap).build()
                synchronized(poseLock) {
                    poseLandmarker?.detectAsync(mpImage, nowMs)
                }
            }
        } catch (ex: Throwable) {
            onError("Pose frame error: ${ex.message}")
        } finally {
            runCatching { imageProxy.close() }
        }
    }

    private fun handleResult(result: PoseLandmarkerResult) {
        val nowMs = SystemClock.uptimeMillis()
        val latency = (nowMs - result.timestampMs()).coerceAtLeast(0L)
        val firstPose = result.landmarks().firstOrNull()
        val points = firstPose?.map { lm ->
            PosePoint(
                x = lm.x(),
                y = lm.y(),
                visibility = lm.visibility().orElse(1f),
                presence = lm.presence().orElse(1f),
            )
        } ?: emptyList()

        val bounds = if (points.isNotEmpty()) {
            HitBoxEvaluator.extractTargetBounds(points, minConfidence = config.minDetectionConfidence)
        } else null
        lastTorsoQuad = bounds?.torsoQuad.orEmpty()

        val rgb = lastTorsoRgb
        val tCfg = latestTeamConfig
        val teamResult = TeamColorClassifier.classifyAverageRgb(
            avgR = rgb.first,
            avgG = rgb.second,
            avgB = rgb.third,
            shooterTeam = tCfg.shooterTeam,
            friendlyFireBlockerEnabled = tCfg.friendlyFireBlockerEnabled,
            redCenterHueDeg = tCfg.redCenterHueDeg,
            blueCenterHueDeg = tCfg.blueCenterHueDeg,
            toleranceDeg = tCfg.toleranceDeg,
        )

        onPoseDetected(
            DetectedPoseFrame(
                landmarks = points,
                bounds = bounds,
                torsoAvgRgb = rgb,
                teamResult = teamResult,
                inferenceLatencyMs = latency,
                thermalState = thermalController.currentState(nowMs, true, false),
                timestampMs = nowMs,
            ),
        )
    }

    fun updateTorsoSampleFromImageProxy(imageProxy: ImageProxy, torsoQuad: List<PosePoint>) {
        if (torsoQuad.isEmpty()) return
        val planes = extractYuvPlanes(imageProxy) ?: return
        lastTorsoRgb = TeamColorClassifier.sample5x5TorsoRgb(
            width = imageProxy.width,
            height = imageProxy.height,
            yBytes = planes.y,
            yRowStride = planes.yRowStride,
            uBytes = planes.u,
            vBytes = planes.v,
            uvRowStride = planes.uvRowStride,
            uvPixelStride = planes.uvPixelStride,
            torsoQuad = torsoQuad,
        )
    }

    fun close() {
        synchronized(poseLock) {
            runCatching { poseLandmarker?.close() }
            poseLandmarker = null
        }
    }

    private data class YuvPlanes(
        val y: ByteArray,
        val u: ByteArray,
        val v: ByteArray,
        val yRowStride: Int,
        val uvRowStride: Int,
        val uvPixelStride: Int,
    )

    private fun extractYuvPlanes(image: ImageProxy): YuvPlanes? {
        if (image.planes.size < 3) return null
        val yBuf = image.planes[0].buffer.duplicate().apply { rewind() }
        val uBuf = image.planes[1].buffer.duplicate().apply { rewind() }
        val vBuf = image.planes[2].buffer.duplicate().apply { rewind() }
        val yBytes = ByteArray(yBuf.remaining()).also { yBuf.get(it) }
        val uBytes = ByteArray(uBuf.remaining()).also { uBuf.get(it) }
        val vBytes = ByteArray(vBuf.remaining()).also { vBuf.get(it) }
        return YuvPlanes(
            y = yBytes,
            u = uBytes,
            v = vBytes,
            yRowStride = image.planes[0].rowStride,
            uvRowStride = image.planes[1].rowStride,
            uvPixelStride = image.planes[1].pixelStride,
        )
    }

    private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap? {
        return runCatching {
            // Downscale conversion to NV21 JPEG quickly for MediaPipe input
            val nv21 = yuv420888ToNv21(image) ?: return null
            val yuvImage = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
            val out = ByteArrayOutputStream()
            yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), 72, out)
            val bytes = out.toByteArray()
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val rotation = image.imageInfo.rotationDegrees
            if (rotation == 0) raw else {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            }
        }.getOrNull()
    }

    private fun yuv420888ToNv21(image: ImageProxy): ByteArray? {
        if (image.planes.size < 3) return null
        val yBuffer = image.planes[0].buffer.duplicate().apply { rewind() }
        val uBuffer = image.planes[1].buffer.duplicate().apply { rewind() }
        val vBuffer = image.planes[2].buffer.duplicate().apply { rewind() }
        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()
        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        // Standard VU interleaved copy for NV21
        val vCopyLen = vSize.coerceAtMost(nv21.size - ySize)
        vBuffer.get(nv21, ySize, vCopyLen)
        val uStart = (ySize + vCopyLen).coerceAtMost(nv21.size)
        val uCopyLen = uSize.coerceAtMost(nv21.size - uStart)
        if (uCopyLen > 0) uBuffer.get(nv21, uStart, uCopyLen)
        return nv21
    }
}
