package com.promyth74.armax.render

import android.content.Context
import android.opengl.Matrix
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import android.widget.FrameLayout
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.MaterialProvider
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Shared child attachment descriptor loaded from real .glb files on socket transforms.
 */
data class ChildAttachmentSpec(
    val modelAssetPath: String,
    val socket: SocketTransform,
)

/**
 * Diagnostic snapshot emitted after every model load (zero silent failures).
 */
data class AssetLoadStatus(
    val resolvedPath: String,
    val entityCount: Int,
    val renderableCount: Int,
    val backendName: String,
    val usedFallbackCube: Boolean = false,
)

/**
 * Real-time 3D world entity descriptor anchored at FIXED 3D world-space coordinates
 * `(worldX, worldY, worldZ)` around the player at `(0, 0, 0)`.
 */
data class RenderWorldObject(
    val id: String,
    val kind: WorldEntityKind,
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val distanceMeters: Float,
    val headHeightOffset: Float = 0.85f,
    val hpFraction: Float = 1f,
    val isHitFlashing: Boolean = false,
    val isDefeated: Boolean = false,
    val isBoss: Boolean = false,
    val customGlbPath: String? = null,
    val name: String = "",
    val teamIndex: Int = 0,
    val walkPhaseRad: Float = 0f,
    val isTelegraphing: Boolean = false,
    val isStaggered: Boolean = false,
    val deathProgress: Float = 0f,
    val shieldUp: Boolean = false,
)

/**
 * Per-frame glowing 3D enemy projectile bolt traveling through fixed world space.
 */
data class RenderEnemyProjectile(
    val id: Long,
    val x: Float,
    val y: Float,
    val z: Float,
    val isPlasma: Boolean = true,
)

/**
 * Per-frame world-to-screen projection emitted for Compose HP bars & 360° BEHIND threat arrows.
 */
data class ProjectedEntityHud(
    val id: String,
    val kind: WorldEntityKind,
    val hpFraction: Float,
    val distanceMeters: Float,
    val visible: Boolean,
    val screenX: Float,
    val screenY: Float,
    val isBehind: Boolean,
    val relativeAzimuthDeg: Float,
    val isBoss: Boolean = false,
    val name: String = "",
    val isTelegraphing: Boolean = false,
)

/** Typealias matching Armax3DViewport naming across Lobby, Loadout, Workbench, and Combat. */
typealias Armax3DViewport = ArmaxFpsWeaponView

/**
 * Bulletproof translucent Google Filament + gltfio 3D viewport on a TextureView:
 *   CameraX PreviewView (COMPATIBLE) -> Armax3DViewport (TextureView, isOpaque=false) -> HUD & Optics
 *
 * Separates WORLD SPACE (fixed 3D enemies, drones, zombies, crates, recall towers driven by
 * `TYPE_GAME_ROTATION_VECTOR` 3DoF / optional ARCore 6DoF camera) from VIEWMODEL SPACE
 * (weapon + hollow open-window holographic reflex sight locked to camera with zero clipping).
 */
class ArmaxFpsWeaponView(
    context: Context,
    private val showcaseMode: Boolean = false,
) : FrameLayout(context), Choreographer.FrameCallback {

    private val textureView = TextureView(context).apply {
        isOpaque = false
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    private val choreographer = Choreographer.getInstance()
    private val displayHelper = DisplayHelper(context)
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    val spatialCameraTracker = SpatialArCameraTracker(context)

    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var filamentView: View? = null
    private var camera: Camera? = null
    private var cameraEntity: Int = 0
    private var swapChain: SwapChain? = null
    private var materialProvider: MaterialProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var indirectLight: IndirectLight? = null

    private var keyLightEntity: Int = 0
    private var rimCyanLightEntity: Int = 0
    private var rimAmberLightEntity: Int = 0
    private var muzzleLightEntity: Int = 0

    private var weaponRootEntity: Int = 0
    private var activeWeaponAsset: FilamentAsset? = null
    private var handsAsset: FilamentAsset? = null
    private var holoSightAsset: FilamentAsset? = null
    private var weaponEntitiesHidden: Boolean = false
    private var handsEntitiesHidden: Boolean = false
    private var holoEntitiesHidden: Boolean = false
    private val childAttachmentAssets = mutableListOf<FilamentAsset>()

    // Real 3D world entities anchored in fixed 3D room coordinates
    private data class WorldNode(
        val kind: WorldEntityKind,
        val isBoss: Boolean,
        val loadedFromPath: String?,
        val asset: FilamentAsset,
        val rootEntity: Int,
        val normScale: Float,
        val center: FloatArray,
        val minY: Float,
        val groundedHumanoid: Boolean,
        val rig: ArticulatedEnemyRig,
    )
    private data class ProjectileNode(
        val asset: FilamentAsset,
        val isPlasma: Boolean,
    )
    private val worldNodes = mutableMapOf<String, WorldNode>()
    private var pendingWorldObjects: List<RenderWorldObject> = emptyList()
    private val projectileNodes = mutableMapOf<Long, ProjectileNode>()
    private var pendingProjectiles: List<RenderEnemyProjectile> = emptyList()

    private var normalizedWeaponTransform = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private var normalizedWeaponHalfExtent = floatArrayOf(0.15f, 0.08f, 0.22f)
    private var normalizedWeaponMaxY: Float = 0.065f
    private var normalizedWeaponMinZ: Float = -0.24f
    private var normalizedWeaponMaxZ: Float = 0.24f

    // Requested state
    private var pendingModelPath: String? = null
    private var pendingCategory: String = "BLASTER"
    private var loadedModelPath: String? = null
    private var pendingAttachments: List<ChildAttachmentSpec> = emptyList()
    private var loadedAttachmentsKey: String = ""
    private var activeSkinPreset: KenneyPbrSkinPreset = KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL
    private var lastAppliedSkinId: String = ""
    private var skinTintOverrideHex: Long? = null

    // Diagnostics callbacks
    var onError: ((String) -> Unit)? = null
    var onLoadStatus: ((AssetLoadStatus) -> Unit)? = null

    // FPS Spring Animation, Optics & World Projection State
    val springAnimator = WeaponSpringAnimator()
    var isAds: Boolean = false
    var hideWeaponInDeepScope: Boolean = false
    var showHoloFrameInAds: Boolean = true
    var isReloading: Boolean = false
    var reloadProgress: Float = 0f
    var gyroParallaxX: Float = 0f
    var gyroParallaxY: Float = 0f
    var ammoFraction: Float = 1.0f
    var onTransformSample: ((FpsWeaponTransformState, List<EjectedParticle>) -> Unit)? = null
    var onWorldProjections: ((List<ProjectedEntityHud>) -> Unit)? = null

    // Showcase turntable state
    var showcaseYawDeg: Float = -26f
    var showcasePitchDeg: Float = 10f
    var showcaseAutoSpin: Boolean = true
    var showcaseDistance: Float = 1.72f

    private var lastFrameNanos: Long = 0L
    private var isRunning: Boolean = false
    private var isPaused: Boolean = false
    private var isDestroyed: Boolean = false
    private var currentSurfaceWidth: Int = 0
    private var currentSurfaceHeight: Int = 0
    private var backendLabel: String = "UNKNOWN"
    private val worldCameraMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val localWeaponMat = FloatArray(16)
    private val muzzleWorldPos = FloatArray(4)
    private val muzzleLocalPos = FloatArray(4)

    // Automatic pure OpenGL ES 3.0 translucent fallback (ZERO opaque yellow cube, ZERO blocking error banner!)
    private var glesFallbackView: Gles3GlbFallbackView? = null
    private var usingGlesFallback: Boolean = false

    // Reusable matrix buffers (zero GC churn per frame)
    private val rootMat = FloatArray(16)
    private val workMat = FloatArray(16)

    init {
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        setWillNotDraw(false)
        addView(textureView)
        AssetModelIndex.ensureIndexed(context)
        try {
            initFilamentEngine()
        } catch (t: Throwable) {
            val msg = "Filament init failed: ${t.javaClass.simpleName}: ${t.message}"
            Log.e(TAG, msg, t)
            onError?.invoke(msg)
            activateGles3Fallback(pendingModelPath)
        }
    }

    private fun activateGles3Fallback(assetPath: String?) {
        if (usingGlesFallback || isDestroyed) return
        usingGlesFallback = true
        stopLoop()
        Log.w(TAG, "Activating pure OpenGL ES 3.0 translucent fallback renderer for '${assetPath ?: "none"}'")
        post {
            if (isDestroyed) return@post
            textureView.visibility = GONE
            val fb = Gles3GlbFallbackView(context, showcaseMode = showcaseMode).apply {
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                autoSpin = showcaseAutoSpin
                yawDeg = showcaseYawDeg
                pitchDeg = showcasePitchDeg
                if (assetPath != null) {
                    val resolved = AssetModelIndex.resolveGlbPath(context, assetPath, fallbackKeyword = pendingCategory)
                        ?: assetPath
                    setModelPath(resolved)
                }
            }
            glesFallbackView = fb
            addView(fb)
            if (isPaused) fb.pause()
        }
    }

    /**
     * Step 4: Real-room environmental lighting estimation driven by CameraX ImageAnalysis.
     * Dynamically tunes Filament's key DirectionalLight intensity (45_000f..135_000f) and RGB tint.
     */
    fun setEnvironmentalLighting(normalizedLuminance: Float, rTint: Float, gTint: Float, bTint: Float) {
        val lum = normalizedLuminance.coerceIn(0f, 1f)
        val intensity = 45_000f + lum * 90_000f
        val r = rTint.coerceIn(0.68f, 1.15f)
        val g = gTint.coerceIn(0.68f, 1.15f)
        val b = bTint.coerceIn(0.68f, 1.15f)

        if (usingGlesFallback) {
            glesFallbackView?.setAmbientLight(0.55f + lum * 0.75f, r, g, b)
            return
        }
        val eng = engine ?: return
        val lm = eng.lightManager
        val keyInst = lm.getInstance(keyLightEntity)
        if (keyInst != 0) {
            lm.setIntensity(keyInst, intensity)
            lm.setColor(keyInst, r, g, b)
        }
        indirectLight?.intensity = 22_000f + lum * 20_000f
    }

    private fun initFilamentEngine() {
        ensureNativeInitialized()
        // Explicitly prefer OpenGL ES 3.0 for reliable alpha translucency across Android 11–15
        val eng = try {
            Engine.create(Engine.Backend.OPENGL)
        } catch (glErr: Throwable) {
            Log.w(TAG, "Backend.OPENGL create failed, falling back to default Engine.create()", glErr)
            Engine.create()
        }
        engine = eng
        backendLabel = eng.backend.name
        Log.i(TAG, "Filament Engine initialized on backend=$backendLabel (showcase=$showcaseMode)")

        val ren = eng.createRenderer()
        renderer = ren
        val scn = eng.createScene()
        scene = scn
        val v = eng.createView()
        filamentView = v
        cameraEntity = eng.entityManager.create()
        val cam = eng.createCamera(cameraEntity)
        camera = cam

        // Exact Google Filament sample-transparent-view configuration (ZERO opaque yellow/olive box!)
        scn.skybox = null
        v.scene = scn
        v.camera = cam
        v.blendMode = View.BlendMode.TRANSLUCENT
        v.isPostProcessingEnabled = true
        v.antiAliasing = View.AntiAliasing.NONE
        v.dynamicResolutionOptions = v.dynamicResolutionOptions.apply { enabled = false }
        v.ambientOcclusionOptions = v.ambientOcclusionOptions.apply { enabled = false }
        v.fogOptions = v.fogOptions.apply { enabled = false }
        ren.clearOptions = ren.clearOptions.apply {
            clear = true
            discard = true
            clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        }

        // Camera framing
        cam.setExposure(16f, 1f / 125f, 100f)
        cam.lookAt(0.0, 0.0, 0.0, 0.0, 0.0, -1.0, 0.0, 1.0, 0.0)

        // Valid 3-band spherical harmonics IBL (27 floats — safe across all Filament versions)
        val shBands = floatArrayOf(
            // L0 ambient (bright cool-neutral studio fill so no .glb ever turns black)
            0.92f, 0.96f, 1.04f,
            // L1 directional bias
            0.22f, 0.25f, 0.30f,
            0.35f, 0.38f, 0.42f,
            0.18f, 0.20f, 0.24f,
            // L2 subtle studio harmonics
            0.05f, 0.05f, 0.06f,
            -0.04f, -0.04f, -0.03f,
            0.06f, 0.07f, 0.08f,
            0.04f, 0.03f, 0.02f,
            0.05f, 0.06f, 0.07f,
        )
        val ibl = IndirectLight.Builder()
            .irradiance(3, shBands)
            .intensity(30_000f)
            .build(eng)
        indirectLight = ibl
        scn.indirectLight = ibl

        // Strong 3-Point Studio Lighting + Dynamic 45ms Muzzle Point Light
        val em = eng.entityManager
        keyLightEntity = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.957f, 0.878f) // Warm-white key (#FFF4E0)
            .intensity(110_000f)
            .direction(-0.42f, -0.68f, -0.58f)
            .castShadows(false)
            .build(eng, keyLightEntity)
        scn.addEntity(keyLightEntity)

        rimCyanLightEntity = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.31f, 0.765f, 0.969f) // Cool cyan/steel rim (#4FC3F7)
            .intensity(50_000f)
            .direction(0.65f, 0.28f, 0.70f)
            .castShadows(false)
            .build(eng, rimCyanLightEntity)
        scn.addEntity(rimCyanLightEntity)

        rimAmberLightEntity = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.831f, 0.149f) // Warm amber counter-rim (#FFD426)
            .intensity(32_000f)
            .direction(-0.70f, 0.36f, 0.58f)
            .castShadows(false)
            .build(eng, rimAmberLightEntity)
        scn.addEntity(rimAmberLightEntity)

        muzzleLightEntity = em.create()
        LightManager.Builder(LightManager.Type.POINT)
            .color(1.0f, 0.62f, 0.18f)
            .intensity(0f)
            .falloff(2.5f)
            .position(0.22f, -0.14f, -0.68f)
            .castShadows(false)
            .build(eng, muzzleLightEntity)
        scn.addEntity(muzzleLightEntity)

        // Root entity for weapon + hands + diegetic ammo bars + child attachments
        weaponRootEntity = em.create()
        eng.transformManager.create(weaponRootEntity)

        // gltfio loader
        val matProvider = UbershaderProvider(eng)
        materialProvider = matProvider
        assetLoader = AssetLoader(eng, matProvider, em)
        resourceLoader = ResourceLoader(eng)

        // Build stylized 3D tactical hands (hidden during ADS) & hollow open-window holo reflex sight
        if (!showcaseMode) {
            buildFirstPersonHandsAndHoloSight()
            spatialCameraTracker.start()
        }

        // Attach translucent TextureView via UiHelper
        uiHelper.isOpaque = false
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                val e = engine ?: return
                swapChain?.let { runCatching { e.destroySwapChain(it) } }
                swapChain = try {
                    e.createSwapChain(surface, uiHelper.swapChainFlags)
                } catch (t: Throwable) {
                    Log.w(TAG, "createSwapChain with flags=${uiHelper.swapChainFlags} failed, retrying default", t)
                    try {
                        e.createSwapChain(surface)
                    } catch (t2: Throwable) {
                        val msg = "SwapChain creation failed: ${t2.message}"
                        Log.e(TAG, msg, t2)
                        onError?.invoke(msg)
                        null
                    }
                }
                val renRef = renderer
                val disp = textureView.display
                if (renRef != null && disp != null) {
                    runCatching { displayHelper.attach(renRef, disp) }
                }
                syncViewportIfNeeded(textureView.width, textureView.height)
            }

            override fun onDetachedFromSurface() {
                displayHelper.detach()
                swapChain?.let { sc ->
                    engine?.let { e ->
                        runCatching {
                            e.destroySwapChain(sc)
                            e.flushAndWait()
                        }
                    }
                }
                swapChain = null
            }

            override fun onResized(width: Int, height: Int) {
                syncViewportIfNeeded(width, height)
            }
        }
        uiHelper.attachTo(textureView)
        startLoop()
    }

    private fun syncViewportIfNeeded(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        if (width == currentSurfaceWidth && height == currentSurfaceHeight) return
        currentSurfaceWidth = width
        currentSurfaceHeight = height
        filamentView?.viewport = Viewport(0, 0, width, height)
        val aspect = width.toDouble() / height.toDouble()
        val fov = if (showcaseMode) 36.0 else 56.0
        camera?.setProjection(fov, aspect, 0.03, 48.0, Camera.Fov.VERTICAL)
        Log.d(TAG, "Viewport updated to ${width}x${height} (fov=$fov, showcase=$showcaseMode)")
    }

    private fun buildFirstPersonHandsAndHoloSight() {
        val eng = engine ?: return
        val scn = scene ?: return
        val loader = assetLoader ?: return
        val resLoader = resourceLoader ?: return
        val tm = eng.transformManager
        val parentInst = tm.getInstance(weaponRootEntity)
        if (parentInst == 0) return

        // Tactical gloved hands + sleeves tucked strictly below barrel/grip (hidden during ADS!)
        runCatching {
            val handsBuf = ProceduralGlbFactory.buildTacticalHandsGlb()
            val hAsset = loader.createAsset(handsBuf)
            if (hAsset != null) {
                resLoader.loadResources(hAsset)
                hAsset.releaseSourceData()
                scn.addEntities(hAsset.entities)
                val hInst = ensureTransformInstance(tm, hAsset.root)
                tm.setParent(hInst, parentInst)
                Matrix.setIdentityM(workMat, 0)
                Matrix.translateM(workMat, 0, 0f, -0.02f, 0.02f)
                tm.setTransform(hInst, workMat)
                handsAsset = hAsset
            }
        }.onFailure { Log.e(TAG, "Failed to build tactical hands", it) }

        // Hollow Open-Window 3D Holographic Reflex Sight (100% transparent empty center aperture!)
        runCatching {
            val holoBuf = readAssetToDirectBuffer("models/clean_glb/holo_ring_frame.glb")
                ?: ProceduralGlbFactory.buildHollowHoloSightGlb()
            val sAsset = loader.createAsset(holoBuf)
            if (sAsset != null) {
                resLoader.loadResources(sAsset)
                sAsset.releaseSourceData()
                scn.addEntities(sAsset.entities)
                val sInst = ensureTransformInstance(tm, sAsset.root)
                tm.setParent(sInst, parentInst)
                positionHoloSightOnTopRail(tm, sAsset)
                holoSightAsset = sAsset
                Log.i(TAG, "Mounted hollow 3D holo_ring_frame.glb (entities=${sAsset.entities.size})")
            }
        }.onFailure { Log.e(TAG, "Failed to build hollow holo sight frame", it) }
    }

    private fun positionHoloSightOnTopRail(
        tm: com.google.android.filament.TransformManager,
        asset: FilamentAsset,
    ) {
        val sInst = ensureTransformInstance(tm, asset.root)
        Matrix.setIdentityM(workMat, 0)
        // Seat rail clamp flush on top of weapon's normalized maxY, safely centered over receiver
        val railZ = ((normalizedWeaponMinZ + normalizedWeaponMaxZ) * 0.5f).coerceIn(-0.06f, 0.06f)
        Matrix.translateM(workMat, 0, 0f, normalizedWeaponMaxY, railZ)
        tm.setTransform(sInst, workMat)
    }

    private fun setAssetVisibility(scn: Scene, asset: FilamentAsset?, hidden: Boolean, currentHidden: Boolean): Boolean {
        if (asset == null || hidden == currentHidden) return currentHidden
        if (hidden) runCatching { scn.removeEntities(asset.entities) }
        else runCatching { scn.addEntities(asset.entities) }
        return hidden
    }

    fun setWeaponModel(
        modelAssetPath: String,
        category: String,
        skinPreset: KenneyPbrSkinPreset,
        skinTintOverride: Long? = null,
        attachments: List<ChildAttachmentSpec> = emptyList(),
    ) {
        val changedWeapon = pendingModelPath != modelAssetPath
        pendingModelPath = modelAssetPath
        pendingCategory = category
        activeSkinPreset = skinPreset
        skinTintOverrideHex = skinTintOverride
        pendingAttachments = attachments
        springAnimator.setWeaponCategory(category)
        if (usingGlesFallback) {
            val resolved = AssetModelIndex.resolveGlbPath(context, modelAssetPath, fallbackKeyword = category)
                ?: modelAssetPath
            glesFallbackView?.setModelPath(resolved)
        }
        if (changedWeapon && loadedModelPath != null && !showcaseMode) {
            springAnimator.triggerEquip()
        }
    }

    fun setWorldObjects(objects: List<RenderWorldObject>) {
        pendingWorldObjects = objects
    }

    fun setEnemyProjectiles(projectiles: List<RenderEnemyProjectile>) {
        pendingProjectiles = projectiles
    }

    /**
     * Writes the live 3D world-space camera origin and forward (-Z) ray direction into
     * caller-provided 3-element arrays for exact crosshair raycast hit detection.
     */
    fun getWorldCameraRay(outOrigin: FloatArray, outForward: FloatArray) {
        outOrigin[0] = worldCameraMatrix[12]
        outOrigin[1] = worldCameraMatrix[13]
        outOrigin[2] = worldCameraMatrix[14]
        val fx = -worldCameraMatrix[8]
        val fy = -worldCameraMatrix[9]
        val fz = -worldCameraMatrix[10]
        val len = kotlin.math.sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-6f)
        outForward[0] = fx / len
        outForward[1] = fy / len
        outForward[2] = fz / len
    }

    /** Live camera yaw angle (degrees, 0 = -Z forward, +90 = +X right) for directional damage arrows. */
    fun getWorldCameraYawDeg(): Float {
        val fx = -worldCameraMatrix[8]
        val fz = -worldCameraMatrix[10]
        return Math.toDegrees(kotlin.math.atan2(fx.toDouble(), (-fz).toDouble())).toFloat()
    }

    fun triggerFire() {
        springAnimator.triggerFire()
    }

    fun triggerEquip() {
        springAnimator.triggerEquip()
    }

    fun pause() {
        isPaused = true
        stopLoop()
        if (!showcaseMode) spatialCameraTracker.stop()
        glesFallbackView?.pause()
    }

    fun resume() {
        isPaused = false
        if (!showcaseMode) spatialCameraTracker.start()
        if (usingGlesFallback) {
            glesFallbackView?.resume()
        } else if (!isDestroyed) {
            startLoop()
        }
    }

    fun startLoop() {
        if (isRunning || isDestroyed || isPaused) return
        isRunning = true
        lastFrameNanos = 0L
        choreographer.postFrameCallback(this)
    }

    fun stopLoop() {
        isRunning = false
        choreographer.removeFrameCallback(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!isDestroyed && !isPaused) startLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!isRunning || isDestroyed || isPaused) return
        choreographer.postFrameCallback(this)

        val dtSec = if (lastFrameNanos == 0L) 0.016f
        else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNanos = frameTimeNanos

        if (!uiHelper.isReadyToRender) return
        val eng = engine ?: return
        val ren = renderer ?: return
        val sc = swapChain ?: return
        val vw = filamentView ?: return

        // Self-heal viewport/projection if TextureView laid out after surface attach
        syncViewportIfNeeded(textureView.width, textureView.height)

        // Load or swap real .glb weapon asset
        val targetPath = pendingModelPath
        if (targetPath != null && targetPath != loadedModelPath) {
            loadPrimaryWeaponGlb(targetPath, pendingCategory)
        }

        // Load or swap real 3D child attachments
        val attKey = pendingAttachments.joinToString("|") {
            "${it.modelAssetPath}@${it.socket.offsetX},${it.socket.offsetY},${it.socket.offsetZ},${it.socket.scale}"
        }
        if (activeWeaponAsset != null && attKey != loadedAttachmentsKey) {
            reloadChildAttachments(pendingAttachments)
            loadedAttachmentsKey = attKey
        }

        // Apply PBR skin preset safely (ZERO force-unwrap !!)
        val desiredSkinKey = "${activeSkinPreset.id}:${skinTintOverrideHex ?: 0L}"
        val loadedWeapon = activeWeaponAsset
        if (loadedWeapon != null && desiredSkinKey != lastAppliedSkinId) {
            applyPbrSkinToAsset(loadedWeapon, activeSkinPreset, skinTintOverrideHex)
            childAttachmentAssets.forEach { applyPbrSkinToAsset(it, activeSkinPreset, skinTintOverrideHex) }
            lastAppliedSkinId = desiredSkinKey
        }

        // Advance animations & update 3D AR world entities
        if (showcaseMode) {
            updateShowcaseTransform(eng, dtSec, frameTimeNanos)
        } else {
            updateFirstPersonTransform(eng, dtSec)
            if (currentSurfaceWidth > 0 && currentSurfaceHeight > 0) {
                syncAndAnimateWorldObjects(eng, frameTimeNanos)
                syncAndAnimateProjectiles(eng, frameTimeNanos)
            }
        }

        // Render frame (log errors instead of silently swallowing)
        try {
            if (ren.beginFrame(sc, frameTimeNanos)) {
                ren.render(vw)
                ren.endFrame()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Filament render frame error: ${t.message}", t)
        }
    }

    private fun updateFirstPersonTransform(eng: Engine, dtSec: Float) {
        val scn = scene ?: return
        // Dynamic unobstructed ADS alignment: seat weapon body below crosshair so eye looks straight
        // through the EMPTY center aperture of holo_ring_frame.glb (ZERO gun metal blocking reticle!)
        val adsTargetY = -(normalizedWeaponMaxY + HOLO_APERTURE_CENTER_OFFSET)
        val state = springAnimator.step(
            dtSec = dtSec,
            isAds = isAds,
            isReloading = isReloading,
            reloadProgress = reloadProgress,
            gyroParallaxX = gyroParallaxX,
            gyroParallaxY = gyroParallaxY,
            adsTargetY = adsTargetY,
        )

        // 1. Update TRUE 3DoF / ARCore 6DoF WORLD CAMERA model matrix (guarded against NaN/Inf!)
        spatialCameraTracker.copyWorldCameraMatrix(worldCameraMatrix)
        if (!worldCameraMatrix.all { it.isFinite() }) {
            Matrix.setIdentityM(worldCameraMatrix, 0)
        }
        if (state.cameraKickPitchDeg.isFinite() && state.cameraKickPitchDeg > 0.01f) {
            Matrix.rotateM(worldCameraMatrix, 0, state.cameraKickPitchDeg * 0.45f, 1f, 0f, 0f)
        }
        camera?.setModelMatrix(worldCameraMatrix)

        // 2. Keep weapon + holo sight + hands locked tightly to camera (ViewModel = worldCamera * localFps)
        Matrix.setIdentityM(localWeaponMat, 0)
        Matrix.translateM(localWeaponMat, 0, state.posX, state.posY, state.posZ)
        Matrix.rotateM(localWeaponMat, 0, state.yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(localWeaponMat, 0, state.pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(localWeaponMat, 0, state.rollDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(rootMat, 0, worldCameraMatrix, 0, localWeaponMat, 0)

        val tm = eng.transformManager
        val rootInst = tm.getInstance(weaponRootEntity)
        if (rootInst != 0) tm.setTransform(rootInst, rootMat)

        activeWeaponAsset?.let { asset ->
            val assetInst = tm.getInstance(asset.root)
            if (assetInst != 0) tm.setTransform(assetInst, normalizedWeaponTransform)
        }
        holoSightAsset?.let { sAsset ->
            positionHoloSightOnTopRail(tm, sAsset)
        }

        // 3. Clean visibility rules:
        //    - Hide procedural hands during ADS so NO wrist/sleeve block ever obscures sight picture
        //    - Hide 3D gun + holo frame in 2x-8x deep optical scope once adsProgress >= 0.65f
        val hideAllForDeepScope = hideWeaponInDeepScope && state.adsProgress >= 0.65f
        val hideHands = hideAllForDeepScope || state.adsProgress > 0.25f
        val hideHolo = hideAllForDeepScope || !showHoloFrameInAds

        weaponEntitiesHidden = setAssetVisibility(scn, activeWeaponAsset, hideAllForDeepScope, weaponEntitiesHidden)
        handsEntitiesHidden = setAssetVisibility(scn, handsAsset, hideHands, handsEntitiesHidden)
        holoEntitiesHidden = setAssetVisibility(scn, holoSightAsset, hideHolo, holoEntitiesHidden)

        // Transform muzzle point-light flash into world space
        val lm = eng.lightManager
        val muzzleInst = lm.getInstance(muzzleLightEntity)
        if (muzzleInst != 0) {
            val profile = springAnimator.getProfile()
            val colHex = if (profile.isPlasma) activeSkinPreset.beamColorHex else profile.muzzleLightColorHex
            val r = ((colHex shr 16) and 0xFF) / 255f
            val g = ((colHex shr 8) and 0xFF) / 255f
            val b = (colHex and 0xFF) / 255f
            lm.setColor(muzzleInst, r, g, b)
            muzzleLocalPos[0] = state.posX * 0.85f
            muzzleLocalPos[1] = state.posY + 0.04f
            muzzleLocalPos[2] = state.posZ - normalizedWeaponHalfExtent[2] - 0.14f
            muzzleLocalPos[3] = 1f
            Matrix.multiplyMV(muzzleWorldPos, 0, worldCameraMatrix, 0, muzzleLocalPos, 0)
            lm.setPosition(muzzleInst, muzzleWorldPos[0], muzzleWorldPos[1], muzzleWorldPos[2])
            lm.setIntensity(muzzleInst, if (hideAllForDeepScope) 0f else state.muzzleLightIntensity * 75_000f)
        }

        onTransformSample?.invoke(state, springAnimator.particles)
    }

    private fun updateShowcaseTransform(eng: Engine, dtSec: Float, frameTimeNanos: Long) {
        if (showcaseAutoSpin) {
            showcaseYawDeg = (showcaseYawDeg + dtSec * 22f) % 360f
        }
        val bobY = sin(frameTimeNanos / 900_000_000.0).toFloat() * 0.025f

        camera?.lookAt(0.0, 0.06, showcaseDistance.toDouble(), 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)

        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, 0f, bobY, 0f)
        Matrix.rotateM(rootMat, 0, showcasePitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(rootMat, 0, showcaseYawDeg, 0f, 1f, 0f)

        val tm = eng.transformManager
        val rootInst = tm.getInstance(weaponRootEntity)
        if (rootInst != 0) tm.setTransform(rootInst, rootMat)

        activeWeaponAsset?.let { asset ->
            val assetInst = tm.getInstance(asset.root)
            if (assetInst != 0) tm.setTransform(assetInst, normalizedWeaponTransform)
        }
    }

    /**
     * Renders & animates real 3D Drones, Zombies, Supply Crates & Recall Towers anchored at
     * FIXED 3D world-space coordinates `(obj.worldX, obj.worldY, obj.worldZ)` around the room!
     * Turning the phone 90° right swings an enemy at 0° cleanly OFF the left edge of the screen.
     */
    private fun syncAndAnimateWorldObjects(eng: Engine, frameTimeNanos: Long) {
        val scn = scene ?: return
        val loader = assetLoader ?: return
        val resLoader = resourceLoader ?: return
        val tm = eng.transformManager

        val desiredIds = pendingWorldObjects.map { it.id }.toSet()
        val toRemove = worldNodes.keys.filter { it !in desiredIds }
        toRemove.forEach { key ->
            worldNodes.remove(key)?.let { node ->
                runCatching { scn.removeEntities(node.asset.entities) }
                runCatching { loader.destroyAsset(node.asset) }
            }
        }

        val tSec = frameTimeNanos / 1_000_000_000.0
        val aspect = if (currentSurfaceHeight > 0) currentSurfaceWidth.toFloat() / currentSurfaceHeight.toFloat() else 16f / 9f
        val projectedList = ArrayList<ProjectedEntityHud>(pendingWorldObjects.size)

        var createdThisFrame = 0
        pendingWorldObjects.forEachIndexed { idx, obj ->
            val existing = worldNodes[obj.id]
            val needsCreate = existing == null || existing.kind != obj.kind || existing.isBoss != obj.isBoss || existing.loadedFromPath != obj.customGlbPath
            val node = if (needsCreate) {
                if (createdThisFrame >= 1) {
                    return@forEachIndexed // Stagger 1 enemy GLB per frame to prevent Frame-0 OOM/SIGSEGV!
                }
                createdThisFrame += 1
                existing?.let {
                    runCatching { scn.removeEntities(it.asset.entities) }
                    runCatching { loader.destroyAsset(it.asset) }
                }
                runCatching {
                    createWorldNode(eng, scn, loader, resLoader, obj)
                }.onFailure { t ->
                    Log.w(TAG, "Non-fatal enemy spawn failure for ${obj.id}: ${t.message}")
                }.getOrNull()?.also { worldNodes[obj.id] = it }
            } else {
                existing
            } ?: return@forEachIndexed

            val bob = when (obj.kind) {
                WorldEntityKind.DRONE -> sin(tSec * 2.8 + idx).toFloat() * 0.14f
                WorldEntityKind.BOT_OPERATOR, WorldEntityKind.ZOMBIE -> 0f // driven by articulated torso rig
                WorldEntityKind.SUPPLY_CRATE -> sin(tSec * 1.4).toFloat() * 0.06f
                WorldEntityKind.RECALL_TOWER -> 0f
            }
            // Face enemy's +Z front directly toward player origin (0, 0, 0) in world space!
            val facingYawDeg = Math.toDegrees(kotlin.math.atan2((-obj.worldX).toDouble(), (-obj.worldZ).toDouble())).toFloat()
            val yaw = when (obj.kind) {
                WorldEntityKind.DRONE -> facingYawDeg + sin(tSec * 1.5 + idx).toFloat() * 14f
                WorldEntityKind.BOT_OPERATOR -> facingYawDeg + sin(tSec * 2.0 + idx).toFloat() * 5f
                WorldEntityKind.ZOMBIE -> facingYawDeg + sin(tSec * 3.0 + idx).toFloat() * 6f
                WorldEntityKind.SUPPLY_CRATE, WorldEntityKind.RECALL_TOWER -> ((tSec * 28.0) % 360.0).toFloat()
            }
            val dProg = if (obj.isDefeated) obj.deathProgress.coerceIn(0f, 1f) else 0f
            val dissolveScale = if (obj.isDefeated) (1f - dProg * 0.88f).coerceAtLeast(0.08f) else 1f
            val bankRoll = when {
                obj.isDefeated -> 38f * dProg
                obj.isHitFlashing -> 8f * (if ((frameTimeNanos % 2L) == 0L) 1f else -1f)
                obj.kind == WorldEntityKind.DRONE -> cos(tSec * 2.2 + idx).toFloat() * 12f
                else -> 0f
            }
            val fallPitch = when {
                obj.isDefeated -> -82f * dProg
                obj.isStaggered -> -10f
                else -> 0f
            }

            val inst = tm.getInstance(node.rootEntity)
            if (inst != 0) {
                Matrix.setIdentityM(workMat, 0)
                Matrix.translateM(
                    workMat,
                    0,
                    obj.worldX,
                    obj.worldY + bob - (if (obj.isDefeated && obj.kind == WorldEntityKind.DRONE) dProg * 0.8f else 0f),
                    obj.worldZ,
                )
                Matrix.rotateM(workMat, 0, yaw, 0f, 1f, 0f)
                Matrix.rotateM(workMat, 0, fallPitch, 1f, 0f, 0f)
                Matrix.rotateM(workMat, 0, bankRoll, 0f, 0f, 1f)
                val s = node.normScale * dissolveScale
                Matrix.scaleM(workMat, 0, s, s, s)
                val pivotY = if (node.groundedHumanoid) -node.minY else -node.center[1]
                Matrix.translateM(workMat, 0, -node.center[0], pivotY, -node.center[2])
                tm.setTransform(inst, workMat)
            }

            // 60 FPS articulated limb/rotor/shield/telegraph/hit-flash animation
            if (obj.kind == WorldEntityKind.BOT_OPERATOR || obj.kind == WorldEntityKind.ZOMBIE || obj.kind == WorldEntityKind.DRONE) {
                EnemyAnimator.applyFrame(eng, node.rig, obj, tSec)
            }

            // Project 3D enemy HEAD world position into screen space for HP bar & BEHIND threat arrows
            if (!obj.isDefeated) {
                val headProj = SpatialArMath.projectWorldPoint(
                    worldX = obj.worldX,
                    worldY = obj.worldY + bob + obj.headHeightOffset,
                    worldZ = obj.worldZ,
                    cameraModelMatrix = worldCameraMatrix,
                    fovVerticalDeg = 56f,
                    aspectRatio = aspect,
                )
                projectedList.add(
                    ProjectedEntityHud(
                        id = obj.id,
                        kind = obj.kind,
                        hpFraction = obj.hpFraction,
                        distanceMeters = headProj.distanceMeters,
                        visible = headProj.visible,
                        screenX = headProj.screenX,
                        screenY = headProj.screenY,
                        isBehind = headProj.isBehind,
                        relativeAzimuthDeg = headProj.relativeAzimuthDeg,
                        isBoss = obj.isBoss,
                        name = obj.name,
                        isTelegraphing = obj.isTelegraphing,
                    ),
                )
            }
        }
        onWorldProjections?.invoke(projectedList)
    }

    /** Renders glowing 3D enemy tracer/plasma bolts flying toward the player in fixed world space. */
    private fun syncAndAnimateProjectiles(eng: Engine, frameTimeNanos: Long) {
        val scn = scene ?: return
        val loader = assetLoader ?: return
        val resLoader = resourceLoader ?: return
        val tm = eng.transformManager

        val desiredIds = pendingProjectiles.map { it.id }.toSet()
        val toRemove = projectileNodes.keys.filter { it !in desiredIds }
        toRemove.forEach { key ->
            projectileNodes.remove(key)?.let { node ->
                runCatching { scn.removeEntities(node.asset.entities) }
                runCatching { loader.destroyAsset(node.asset) }
            }
        }

        val spin = ((frameTimeNanos / 1_000_000_000.0) * 540.0 % 360.0).toFloat()
        var createdProjThisFrame = 0
        pendingProjectiles.forEach { proj ->
            val node = projectileNodes[proj.id] ?: run {
                if (createdProjThisFrame >= 1) return@forEach
                createdProjThisFrame += 1
                val buf = if (proj.isPlasma) {
                    ProceduralGlbFactory.buildGlbFromBoxes(
                        listOf(
                            ProceduralGlbFactory.BoxPart(
                                cx = 0f, cy = 0f, cz = 0f,
                                sx = 0.16f, sy = 0.16f, sz = 0.34f,
                                r = 1.0f, g = 0.22f, b = 0.14f,
                                metallic = 0.1f, roughness = 0.2f,
                                emissiveR = 1.0f, emissiveG = 0.35f, emissiveB = 0.08f,
                                name = "plasma_bolt",
                            ),
                        ),
                    )
                } else {
                    ProceduralGlbFactory.buildGlbFromBoxes(
                        listOf(
                            ProceduralGlbFactory.BoxPart(
                                cx = 0f, cy = 0f, cz = 0f,
                                sx = 0.09f, sy = 0.09f, sz = 0.48f,
                                r = 1.0f, g = 0.72f, b = 0.18f,
                                metallic = 0.2f, roughness = 0.25f,
                                emissiveR = 1.0f, emissiveG = 0.52f, emissiveB = 0.06f,
                                name = "bot_tracer",
                            ),
                        ),
                    )
                }
                val asset = runCatching { loader.createAsset(buf) }.getOrNull() ?: return@forEach
                val ok = runCatching {
                    resLoader.loadResources(asset)
                    asset.releaseSourceData()
                    true
                }.getOrDefault(false)
                if (!ok || asset.entities.isEmpty()) {
                    runCatching { loader.destroyAsset(asset) }
                    return@forEach
                }
                scn.addEntities(asset.entities)
                ensureTransformInstance(tm, asset.root)
                ProjectileNode(asset, proj.isPlasma).also { projectileNodes[proj.id] = it }
            }

            if (!proj.x.isFinite() || !proj.y.isFinite() || !proj.z.isFinite()) return@forEach
            val inst = tm.getInstance(node.asset.root)
            if (inst != 0) {
                val yaw = Math.toDegrees(kotlin.math.atan2((-proj.x).toDouble(), (-proj.z).toDouble())).toFloat()
                Matrix.setIdentityM(workMat, 0)
                Matrix.translateM(workMat, 0, proj.x, proj.y, proj.z)
                Matrix.rotateM(workMat, 0, yaw, 0f, 1f, 0f)
                Matrix.rotateM(workMat, 0, spin, 0f, 0f, 1f)
                tm.setTransform(inst, workMat)
            }
        }
    }

    private fun createWorldNode(
        eng: Engine,
        scn: Scene,
        loader: AssetLoader,
        resLoader: ResourceLoader,
        obj: RenderWorldObject,
    ): WorldNode? {
        val buf = try {
            val custom = obj.customGlbPath
            when {
                !custom.isNullOrBlank() && File(custom).isFile -> {
                    val bytes = File(custom).readBytes()
                    ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
                        put(bytes)
                        rewind()
                    }
                }
                obj.kind == WorldEntityKind.BOT_OPERATOR -> {
                    readAssetToDirectBuffer("models/clean_glb/enemy_bot_operator.glb")
                        ?: ProceduralGlbFactory.buildZombieEnemyGlb()
                }
                obj.kind == WorldEntityKind.DRONE -> {
                    val path = if (obj.isBoss || obj.id.contains("boss", ignoreCase = true)) {
                        "models/clean_glb/enemy_boss_drone.glb"
                    } else {
                        "models/clean_glb/enemy_drone.glb"
                    }
                    readAssetToDirectBuffer(path) ?: ProceduralGlbFactory.buildAttackDroneGlb()
                }
                obj.kind == WorldEntityKind.ZOMBIE -> {
                    val path = if (obj.isBoss || obj.id.contains("boss", ignoreCase = true)) {
                        "models/clean_glb/enemy_boss_zombie.glb"
                    } else {
                        "models/clean_glb/enemy_zombie.glb"
                    }
                    readAssetToDirectBuffer(path) ?: ProceduralGlbFactory.buildZombieEnemyGlb()
                }
                obj.kind == WorldEntityKind.SUPPLY_CRATE -> {
                    readAssetToDirectBuffer("models/clean_glb/supply_crate.glb")
                        ?: ProceduralGlbFactory.buildSupplyCrateGlb()
                }
                else -> {
                    readAssetToDirectBuffer("models/clean_glb/recall_tower.glb")
                        ?: ProceduralGlbFactory.buildRecallTowerGlb()
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to read world object buffer for ${obj.kind}", t)
            return null
        }

        val asset = runCatching { loader.createAsset(buf) }.getOrNull() ?: return null
        val ok = runCatching {
            resLoader.loadResources(asset)
            asset.releaseSourceData()
            true
        }.getOrDefault(false)
        if (!ok || asset.entities.isEmpty()) {
            runCatching { loader.destroyAsset(asset) }
            return null
        }
        scn.addEntities(asset.entities)
        val rootInst = ensureTransformInstance(eng.transformManager, asset.root)
        val box = asset.boundingBox
        val groundedHumanoid = obj.kind == WorldEntityKind.BOT_OPERATOR || obj.kind == WorldEntityKind.ZOMBIE
        val height = (box.halfExtent[1] * 2f).coerceAtLeast(0.01f)
        val maxDim = max(box.halfExtent[0], max(box.halfExtent[1], box.halfExtent[2])).coerceAtLeast(0.01f) * 2f
        val normScale = when {
            obj.kind == WorldEntityKind.BOT_OPERATOR -> 1.78f / height
            obj.kind == WorldEntityKind.ZOMBIE && obj.isBoss -> 2.18f / height
            obj.kind == WorldEntityKind.ZOMBIE -> 1.76f / height
            obj.kind == WorldEntityKind.DRONE && obj.isBoss -> 2.15f / maxDim
            obj.kind == WorldEntityKind.DRONE -> 1.35f / maxDim
            obj.kind == WorldEntityKind.SUPPLY_CRATE -> 1.25f / maxDim
            else -> 2.60f / maxDim
        }
        val minY = box.center[1] - box.halfExtent[1]
        val rig = ArticulatedEnemyRig(obj.kind, asset, obj.isBoss, eng.transformManager)
        Log.i(TAG, "Spawned articulated 3D ${obj.kind} '${obj.id}' (boss=${obj.isBoss}, entities=${asset.entities.size}, scale=$normScale)")
        return WorldNode(
            kind = obj.kind,
            isBoss = obj.isBoss,
            loadedFromPath = obj.customGlbPath,
            asset = asset,
            rootEntity = asset.root,
            normScale = normScale,
            center = floatArrayOf(box.center[0], box.center[1], box.center[2]),
            minY = minY,
            groundedHumanoid = groundedHumanoid,
            rig = rig,
        ).also {
            if (rootInst == 0) Log.w(TAG, "WorldNode ${obj.id} has no transform instance!")
        }
    }

    /**
     * Loads a verified clean_glb via AssetModelIndex. Never renders an opaque yellow diagnostic cube:
     * if gltfio rejects a file, seamlessly retries sanitized fallback model or switches to Gles3GlbFallbackView.
     */
    private fun loadPrimaryWeaponGlb(requestedPath: String, category: String) {
        val eng = engine ?: return
        val scn = scene ?: return
        val loader = assetLoader ?: return
        val resLoader = resourceLoader ?: return

        clearChildAttachments()
        activeWeaponAsset?.let { old ->
            runCatching { scn.removeEntities(old.entities) }
            runCatching { loader.destroyAsset(old) }
        }
        activeWeaponAsset = null
        loadedModelPath = requestedPath
        loadedAttachmentsKey = ""
        lastAppliedSkinId = ""

        val resolvedPath = AssetModelIndex.resolveGlbPath(context, requestedPath, fallbackKeyword = category)
            ?: AssetModelIndex.resolveGlbPath(context, "models/clean_glb/assault_rifle.glb", fallbackKeyword = "rifle")
        if (resolvedPath == null) {
            val err = "No clean .glb model found for '$requestedPath'"
            Log.e(TAG, err)
            onError?.invoke(err)
            return
        }

        val buffer = readAssetToDirectBuffer(resolvedPath)
        if (buffer == null) {
            val err = "Asset read failed: '$resolvedPath'"
            Log.e(TAG, err)
            onError?.invoke(err)
            activateGles3Fallback(resolvedPath)
            return
        }

        val asset = try {
            loader.createAsset(buffer)
                ?: throw IllegalStateException("gltfio createAsset returned null for '$resolvedPath'")
        } catch (t: Throwable) {
            Log.e(TAG, "GLB parse failed for '$resolvedPath', switching to GLES3 fallback", t)
            onError?.invoke("Switched to GLES3 renderer (${resolvedPath.substringAfterLast('/')})")
            activateGles3Fallback(resolvedPath)
            return
        }

        try {
            resLoader.loadResources(asset)
            asset.releaseSourceData()
        } catch (t: Throwable) {
            Log.e(TAG, "gltfio loadResources failed for '$resolvedPath', switching to GLES3 fallback", t)
            runCatching { loader.destroyAsset(asset) }
            activateGles3Fallback(resolvedPath)
            return
        }

        val entities = asset.entities
        if (entities.isEmpty()) {
            Log.e(TAG, "GLB loaded 0 entities for '$resolvedPath', switching to GLES3 fallback")
            runCatching { loader.destroyAsset(asset) }
            activateGles3Fallback(resolvedPath)
            return
        }

        scn.addEntities(entities)
        val rm = eng.renderableManager
        val renderableCount = entities.count { rm.hasComponent(it) }
        autoFitFirstPersonTransform(asset, targetLength = if (showcaseMode) 1.56f else 0.50f)

        val tm = eng.transformManager
        val parentInst = ensureTransformInstance(tm, weaponRootEntity)
        val childInst = ensureTransformInstance(tm, asset.root)
        tm.setParent(childInst, parentInst)
        tm.setTransform(childInst, normalizedWeaponTransform)

        activeWeaponAsset = asset
        Log.i(
            TAG,
            "LOADED 3D GLB '$resolvedPath' | entities=${entities.size} | renderables=$renderableCount | backend=$backendLabel | showcase=$showcaseMode",
        )
        onLoadStatus?.invoke(
            AssetLoadStatus(
                resolvedPath = resolvedPath,
                entityCount = entities.size,
                renderableCount = renderableCount,
                backendName = backendLabel,
                usedFallbackCube = false,
            ),
        )
    }

    private fun reloadChildAttachments(specs: List<ChildAttachmentSpec>) {
        clearChildAttachments()
        val eng = engine ?: return
        val scn = scene ?: return
        val loader = assetLoader ?: return
        val resLoader = resourceLoader ?: return
        val tm = eng.transformManager
        val parentInst = ensureTransformInstance(tm, weaponRootEntity)

        specs.forEach { spec ->
            val resolved = AssetModelIndex.resolveGlbPath(context, spec.modelAssetPath) ?: return@forEach
            val buf = readAssetToDirectBuffer(resolved) ?: return@forEach
            val child = runCatching { loader.createAsset(buf) }.getOrNull() ?: return@forEach
            val loaded = runCatching {
                resLoader.loadResources(child)
                child.releaseSourceData()
                true
            }.getOrDefault(false)
            if (!loaded || child.entities.isEmpty()) {
                runCatching { loader.destroyAsset(child) }
                return@forEach
            }
            scn.addEntities(child.entities)
            val box = child.boundingBox
            val maxDim = max(box.halfExtent[0], max(box.halfExtent[1], box.halfExtent[2])).coerceAtLeast(0.01f) * 2f
            val targetSize = (if (showcaseMode) 0.36f else 0.14f) * spec.socket.scale
            val s = targetSize / maxDim
            val sx = spec.socket.offsetX * (if (showcaseMode) 2.6f else 1f)
            val sy = spec.socket.offsetY * (if (showcaseMode) 2.6f else 1f)
            val sz = spec.socket.offsetZ * (if (showcaseMode) 2.6f else 1f)

            Matrix.setIdentityM(workMat, 0)
            Matrix.translateM(workMat, 0, sx, sy, sz)
            Matrix.scaleM(workMat, 0, s, s, s)
            Matrix.translateM(workMat, 0, -box.center[0], -box.center[1], -box.center[2])

            val childInst = ensureTransformInstance(tm, child.root)
            tm.setParent(childInst, parentInst)
            tm.setTransform(childInst, workMat)
            childAttachmentAssets.add(child)
            Log.i(TAG, "Attached 3D child '$resolved' (entities=${child.entities.size})")
        }
    }

    private fun clearChildAttachments() {
        val scn = scene ?: return
        val loader = assetLoader ?: return
        childAttachmentAssets.forEach { old ->
            runCatching { scn.removeEntities(old.entities) }
            runCatching { loader.destroyAsset(old) }
        }
        childAttachmentAssets.clear()
    }

    private fun ensureTransformInstance(tm: com.google.android.filament.TransformManager, entity: Int): Int {
        val existing = tm.getInstance(entity)
        return if (existing != 0) existing else tm.create(entity)
    }

    /**
     * Auto-normalizes bounding box scale & forward orientation so EVERY loaded .glb
     * centers cleanly and points forward downrange (-Z) toward the crosshair.
     */
    private fun autoFitFirstPersonTransform(asset: FilamentAsset, targetLength: Float) {
        val box = asset.boundingBox
        val cx = box.center[0]
        val cy = box.center[1]
        val cz = box.center[2]
        val ex = box.halfExtent[0]
        val ey = box.halfExtent[1]
        val ez = box.halfExtent[2]

        val longest = max(ex, max(ey, ez)).coerceAtLeast(0.001f) * 2f
        val scale = targetLength / longest

        // All sanitized models/clean_glb/*.glb are pre-oriented with barrel pointing forward along -Z and +Y up.
        val yawAlignDeg = when {
            ex > ez * 1.15f -> if (showcaseMode) 0f else 90f
            else -> if (showcaseMode) 90f else 0f
        }

        Matrix.setIdentityM(workMat, 0)
        Matrix.rotateM(workMat, 0, yawAlignDeg, 0f, 1f, 0f)
        Matrix.scaleM(workMat, 0, scale, scale, scale)
        Matrix.translateM(workMat, 0, -cx, -cy, -cz)
        System.arraycopy(workMat, 0, normalizedWeaponTransform, 0, 16)

        val normHalfX = (if (ex > ez) ez else ex) * scale
        val normHalfY = ey * scale
        val normHalfZ = (if (ex > ez) ex else ez) * scale
        normalizedWeaponHalfExtent = floatArrayOf(normHalfX, normHalfY, normHalfZ)
        normalizedWeaponMaxY = normHalfY
        normalizedWeaponMinZ = -normHalfZ
        normalizedWeaponMaxZ = normHalfZ
        Log.d(TAG, "autoFit: longest=$longest scale=$scale yaw=$yawAlignDeg maxY=$normalizedWeaponMaxY center=($cx,$cy,$cz)")
    }

    private fun applyPbrSkinToAsset(
        asset: FilamentAsset,
        skin: KenneyPbrSkinPreset,
        tintOverrideHex: Long?,
    ) {
        val eng = engine ?: return
        val rm = eng.renderableManager
        val activeHex = tintOverrideHex ?: skin.tintHex
        val r = ((activeHex shr 16) and 0xFF) / 255f
        val g = ((activeHex shr 8) and 0xFF) / 255f
        val b = (activeHex and 0xFF) / 255f
        val rimHex = skin.rimHex
        val er = ((rimHex shr 16) and 0xFF) / 255f
        val eg = ((rimHex shr 8) and 0xFF) / 255f
        val eb = (rimHex and 0xFF) / 255f

        asset.entities.forEach { entity ->
            val inst = rm.getInstance(entity)
            if (inst == 0) return@forEach
            val primCount = rm.getPrimitiveCount(inst)
            for (p in 0 until primCount) {
                val mi = rm.getMaterialInstanceAt(inst, p) ?: continue
                runCatching {
                    val mat = mi.material
                    when (skin) {
                        KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL -> {
                            if (mat.hasParameter("metallicFactor")) mi.setParameter("metallicFactor", skin.metallic)
                            if (mat.hasParameter("roughnessFactor")) mi.setParameter("roughnessFactor", skin.roughness)
                            if (mat.hasParameter("emissiveFactor")) mi.setParameter("emissiveFactor", 0f, 0f, 0f)
                        }
                        KenneyPbrSkinPreset.CYBER_PHONK_NEON -> {
                            if (mat.hasParameter("baseColorFactor")) mi.setParameter("baseColorFactor", 0.35f + r * 0.65f, 0.35f + g * 0.65f, 0.35f + b * 0.65f, 1.0f)
                            if (mat.hasParameter("metallicFactor")) mi.setParameter("metallicFactor", skin.metallic)
                            if (mat.hasParameter("roughnessFactor")) mi.setParameter("roughnessFactor", skin.roughness)
                            if (mat.hasParameter("emissiveFactor")) mi.setParameter("emissiveFactor", er * 0.42f, eg * 0.42f, eb * 0.42f)
                        }
                        KenneyPbrSkinPreset.PROMYTH_GOLD_MYTHIC -> {
                            if (mat.hasParameter("baseColorFactor")) mi.setParameter("baseColorFactor", 1.0f, 0.84f, 0.22f, 1.0f)
                            if (mat.hasParameter("metallicFactor")) mi.setParameter("metallicFactor", 0.92f)
                            if (mat.hasParameter("roughnessFactor")) mi.setParameter("roughnessFactor", 0.22f)
                            if (mat.hasParameter("emissiveFactor")) mi.setParameter("emissiveFactor", 0.16f, 0.09f, 0.0f)
                        }
                    }
                }
            }
        }
    }

    private fun readAssetToDirectBuffer(assetPath: String): ByteBuffer? = try {
        context.assets.open(assetPath).use { input ->
            val bytes = input.readBytes()
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
                put(bytes)
                rewind()
            }
        }
    } catch (t: Throwable) {
        Log.e(TAG, "readAssetToDirectBuffer FAILED for '$assetPath': ${t.javaClass.simpleName}: ${t.message}", t)
        null
    }

    fun release() {
        if (isDestroyed) return
        isDestroyed = true
        stopLoop()
        glesFallbackView?.release()
        glesFallbackView = null
        runCatching { uiHelper.detach() }
        runCatching { displayHelper.detach() }

        val eng = engine ?: return
        val scn = scene
        val loader = assetLoader
        clearChildAttachments()
        worldNodes.values.forEach { n ->
            scn?.let { runCatching { it.removeEntities(n.asset.entities) } }
            loader?.let { runCatching { it.destroyAsset(n.asset) } }
        }
        worldNodes.clear()
        projectileNodes.values.forEach { pn ->
            scn?.let { runCatching { it.removeEntities(pn.asset.entities) } }
            loader?.let { runCatching { it.destroyAsset(pn.asset) } }
        }
        projectileNodes.clear()
        holoSightAsset?.let { s ->
            scn?.let { runCatching { it.removeEntities(s.entities) } }
            loader?.let { runCatching { it.destroyAsset(s) } }
        }
        holoSightAsset = null
        spatialCameraTracker.stop()
        handsAsset?.let { h ->
            scn?.let { runCatching { it.removeEntities(h.entities) } }
            loader?.let { runCatching { it.destroyAsset(h) } }
        }
        handsAsset = null
        activeWeaponAsset?.let { a ->
            scn?.let { runCatching { it.removeEntities(a.entities) } }
            loader?.let { runCatching { it.destroyAsset(a) } }
        }
        activeWeaponAsset = null

        runCatching { resourceLoader?.destroy() }
        runCatching { assetLoader?.destroy() }
        runCatching { materialProvider?.destroyMaterials() }
        runCatching { materialProvider?.destroy() }
        indirectLight?.let { runCatching { eng.destroyIndirectLight(it) } }
        scn?.let { s ->
            listOf(keyLightEntity, rimCyanLightEntity, rimAmberLightEntity, muzzleLightEntity).forEach { le ->
                if (le != 0) {
                    runCatching { s.removeEntity(le) }
                    runCatching { eng.destroyEntity(le) }
                }
            }
        }
        if (weaponRootEntity != 0) runCatching { eng.destroyEntity(weaponRootEntity) }
        if (cameraEntity != 0) runCatching { eng.destroyEntity(cameraEntity) }
        swapChain?.let { runCatching { eng.destroySwapChain(it) } }
        filamentView?.let { runCatching { eng.destroyView(it) } }
        scn?.let { runCatching { eng.destroyScene(it) } }
        renderer?.let { runCatching { eng.destroyRenderer(it) } }
        runCatching { eng.destroy() }

        engine = null
        renderer = null
        scene = null
        filamentView = null
        camera = null
        swapChain = null
        resourceLoader = null
        assetLoader = null
        materialProvider = null
        indirectLight = null
    }

    companion object {
        private const val TAG = "Armax3D"
        /** Height of the EMPTY center aperture inside holo_ring_frame.glb above the weapon rail base (maxY). */
        const val HOLO_APERTURE_CENTER_OFFSET = 0.055f

        @Volatile
        private var nativeInitialized = false

        private fun ensureNativeInitialized() {
            if (!nativeInitialized) {
                synchronized(this) {
                    if (!nativeInitialized) {
                        com.google.android.filament.Filament.init()
                        Gltfio.init()
                        nativeInitialized = true
                    }
                }
            }
        }
    }
}
