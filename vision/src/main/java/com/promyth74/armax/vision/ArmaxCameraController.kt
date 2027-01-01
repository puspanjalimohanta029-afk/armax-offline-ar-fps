package com.promyth74.armax.vision

import android.content.Context
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * CameraX 720p (1280x720) landscape pipeline referencing android/camera-samples.
 * Uses STRATEGY_KEEP_ONLY_LATEST and smooth hardware zoom clamping with hybrid digital fallback.
 */
class ArmaxCameraController(
    private val context: Context,
) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var boundCamera: Camera? = null

    var minZoomRatio: Float = 1.0f
        private set
    var maxZoomRatio: Float = 4.0f
        private set

    fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onFrame: (ImageProxy) -> Unit,
        onBound: (minZoom: Float, maxZoom: Float) -> Unit = { _, _ -> },
        onError: (String) -> Unit = {},
    ) {
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            onError("Camera permission required")
            return
        }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider

                val selector720p = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1280, 720),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build()

                val preview = Preview.Builder()
                    .setResolutionSelector(selector720p)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(selector720p)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build()
                    .also { imageAnalysis ->
                        imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            onFrame(imageProxy)
                        }
                    }

                provider.unbindAll()
                val camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
                boundCamera = camera

                val zoomState = camera.cameraInfo.zoomState.value
                minZoomRatio = zoomState?.minZoomRatio ?: 1.0f
                maxZoomRatio = zoomState?.maxZoomRatio ?: 4.0f
                onBound(minZoomRatio, maxZoomRatio)
            }.onFailure { ex ->
                onError("CameraX bind error: ${ex.message}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun applyZoom(tier: ScopeZoomTier): HybridZoomResult {
        val hybrid = tier.computeHybridZoom(minZoomRatio, maxZoomRatio)
        boundCamera?.cameraControl?.setZoomRatio(hybrid.hardwareZoom)
        return hybrid
    }

    fun applyHardwareZoomRatio(ratio: Float) {
        val clamped = ratio.coerceIn(minZoomRatio, maxZoomRatio)
        boundCamera?.cameraControl?.setZoomRatio(clamped)
    }

    fun unbind() {
        runCatching { cameraProvider?.unbindAll() }
        boundCamera = null
    }

    fun release() {
        unbind()
        analysisExecutor.shutdown()
    }
}
