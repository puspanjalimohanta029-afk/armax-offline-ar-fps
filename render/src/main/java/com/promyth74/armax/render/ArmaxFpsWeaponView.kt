package com.promyth74.armax.render

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import android.widget.FrameLayout
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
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
import java.nio.ByteBuffer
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
 * Self-contained Google Filament + gltfio translucent 3D weapon renderer on a TextureView.
 *
 * Uses TextureView (isOpaque = false) + Filament View.BlendMode.TRANSLUCENT + skybox = null
 * + clearOptions.clear = true + dynamicResolution disabled so alpha composites seamlessly:
 *   CameraX PreviewView (below) -> ArmaxFpsWeaponView 3D GLB (middle) -> Scopes & HUD (above)
 *
 * Supports:
 * - Both First-Person FPS weapon mode AND interactive Lobby/Loadout/Build Blaster showcase mode
 * - Real .glb loading from app/src/main/assets/ with bounding-box normalization & auto forward alignment
 * - Child 3D attachment .glb parenting (scopes, silencers, clips, grips)
 * - 3-point studio lighting + programmatic IBL + dynamic 45ms muzzle POINT light
 * - 3 PBR material skin overrides (Tactical / Cyber Phonk Neon / Promyth Gold/Mythic)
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
    private val childAttachmentAssets = mutableListOf<FilamentAsset>()
    private var normalizedWeaponTransform = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private var normalizedWeaponHalfExtent = floatArrayOf(0.15f, 0.08f, 0.22f)

    // Requested state (safe to call from Compose SideEffect / LaunchedEffect)
    private var pendingModelPath: String? = null
    private var loadedModelPath: String? = null
    private var pendingAttachments: List<ChildAttachmentSpec> = emptyList()
    private var loadedAttachmentsKey: String = ""
    private var activeSkinPreset: KenneyPbrSkinPreset = KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL
    private var lastAppliedSkinId: String = ""
    private var skinTintOverrideHex: Long? = null

    // FPS Spring Animation state
    val springAnimator = WeaponSpringAnimator()
    var isAds: Boolean = false
    var isReloading: Boolean = false
    var reloadProgress: Float = 0f
    var gyroParallaxX: Float = 0f
    var gyroParallaxY: Float = 0f
    var onTransformSample: ((FpsWeaponTransformState, List<EjectedParticle>) -> Unit)? = null

    // Showcase turntable state
    var showcaseYawDeg: Float = -24f
    var showcasePitchDeg: Float = 10f
    var showcaseAutoSpin: Boolean = true
    var showcaseDistance: Float = 1.85f

    private var lastFrameNanos: Long = 0L
    private var isRunning: Boolean = false
    private var isDestroyed: Boolean = false
    private var currentSurfaceWidth: Int = 1
    private var currentSurfaceHeight: Int = 1

    // Reusable matrix buffers (zero GC allocation per frame)
    private val rootMat = FloatArray(16)
    private val workMat = FloatArray(16)
    private val finalMat = FloatArray(16)

    init {
        addView(textureView)
        runCatching {
            initFilamentEngine()
        }
    }

    private fun initFilamentEngine() {
        ensureNativeInitialized()
        val eng = Engine.create()
        engine = eng
        val ren = eng.createRenderer()
        renderer = ren
        val scn = eng.createScene()
        scene = scn
        val v = eng.createView()
        filamentView = v
        cameraEntity = eng.entityManager.create()
        val cam = eng.createCamera(cameraEntity)
        camera = cam

        // True transparent overlay configuration
        scn.skybox = null
        v.scene = scn
        v.camera = cam
        v.blendMode = View.BlendMode.TRANSLUCENT
        v.isShadowingEnabled = false
        v.dynamicResolutionOptions = v.dynamicResolutionOptions.apply {
            enabled = false
        }
        v.ambientOcclusionOptions = v.ambientOcclusionOptions.apply {
            enabled = false
        }
        ren.clearOptions = ren.clearOptions.apply {
            clear = true
            clearColor = floatArrayOf(0f, 0f, 0f, 0f)
        }

        // Camera framing
        cam.setExposure(16f, 1f / 125f, 100f)
        cam.lookAt(0.0, 0.0, 0.0, 0.0, 0.0, -1.0, 0.0, 1.0, 0.0)

        // Programmatic soft IBL indirect light (zero external .ktx bloat)
        val ibl = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(0.88f, 0.92f, 1.0f))
            .intensity(26_000f)
            .build(eng)
        indirectLight = ibl
        scn.indirectLight = ibl

        // 3-Point Studio Lighting + Dynamic 45ms Muzzle Point Light
        val em = eng.entityManager
        keyLightEntity = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.957f, 0.878f) // Warm-white key (#FFF4E0)
            .intensity(98_000f)
            .direction(-0.45f, -0.70f, -0.55f)
            .castShadows(false)
            .build(eng, keyLightEntity)
        scn.addEntity(keyLightEntity)

        rimCyanLightEntity = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.31f, 0.765f, 0.969f) // Cool cyan rim (#4FC3F7)
            .intensity(46_000f)
            .direction(0.65f, 0.25f, 0.70f)
            .castShadows(false)
            .build(eng, rimCyanLightEntity)
        scn.addEntity(rimCyanLightEntity)

        rimAmberLightEntity = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.831f, 0.149f) // Warm amber counter-rim (#FFD426)
            .intensity(28_000f)
            .direction(-0.70f, 0.35f, 0.60f)
            .castShadows(false)
            .build(eng, rimAmberLightEntity)
        scn.addEntity(rimAmberLightEntity)

        muzzleLightEntity = em.create()
        LightManager.Builder(LightManager.Type.POINT)
            .color(1.0f, 0.60f, 0.18f)
            .intensity(0f)
            .falloff(2.4f)
            .position(0.22f, -0.14f, -0.68f)
            .castShadows(false)
            .build(eng, muzzleLightEntity)
        scn.addEntity(muzzleLightEntity)

        // Root entity for weapon + child attachments
        weaponRootEntity = em.create()
        eng.transformManager.create(weaponRootEntity)

        // gltfio loader
        val matProvider = UbershaderProvider(eng)
        materialProvider = matProvider
        assetLoader = AssetLoader(eng, matProvider, em)
        resourceLoader = ResourceLoader(eng)

        // Attach translucent TextureView via UiHelper
        uiHelper.isOpaque = false
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                val e = engine ?: return
                swapChain?.let { runCatching { e.destroySwapChain(it) } }
                swapChain = runCatching {
                    e.createSwapChain(surface, SwapChain.CONFIG_TRANSPARENT)
                }.getOrElse {
                    runCatching { e.createSwapChain(surface) }.getOrNull()
                }
                val ren = renderer
                val disp = textureView.display
                if (ren != null && disp != null) {
                    runCatching { displayHelper.attach(ren, disp) }
                }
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
                if (width <= 0 || height <= 0) return
                currentSurfaceWidth = width
                currentSurfaceHeight = height
                filamentView?.viewport = Viewport(0, 0, width, height)
                val aspect = width.toDouble() / height.toDouble()
                val fov = if (showcaseMode) 38.0 else 56.0
                camera?.setProjection(fov, aspect, 0.04, 24.0, Camera.Fov.VERTICAL)
            }
        }
        uiHelper.attachTo(textureView)
        startLoop()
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
        activeSkinPreset = skinPreset
        skinTintOverrideHex = skinTintOverride
        pendingAttachments = attachments
        springAnimator.setWeaponCategory(category)
        if (changedWeapon && loadedModelPath != null && !showcaseMode) {
            springAnimator.triggerEquip()
        }
    }

    fun triggerFire() {
        springAnimator.triggerFire()
    }

    fun triggerEquip() {
        springAnimator.triggerEquip()
    }

    fun startLoop() {
        if (isRunning || isDestroyed) return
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
        if (!isDestroyed) startLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!isRunning || isDestroyed) return
        choreographer.postFrameCallback(this)

        val dtSec = if (lastFrameNanos == 0L) 0.016f
        else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNanos = frameTimeNanos

        if (!uiHelper.isReadyToRender) return
        val eng = engine ?: return
        val ren = renderer ?: return
        val sc = swapChain ?: return
        val vw = filamentView ?: return

        // Load or swap real .glb weapon asset if changed
        val targetPath = pendingModelPath
        if (targetPath != null && targetPath != loadedModelPath) {
            loadPrimaryWeaponGlb(targetPath)
        }

        // Load or swap real 3D child attachments if changed
        val attKey = pendingAttachments.joinToString("|") {
            "${it.modelAssetPath}@${it.socket.offsetX},${it.socket.offsetY},${it.socket.offsetZ},${it.socket.scale}"
        }
        if (activeWeaponAsset != null && attKey != loadedAttachmentsKey) {
            reloadChildAttachments(pendingAttachments)
            loadedAttachmentsKey = attKey
        }

        // Update PBR material skin preset
        val desiredSkinKey = "${activeSkinPreset.id}:${skinTintOverrideHex ?: 0L}"
        if (activeWeaponAsset != null && desiredSkinKey != lastAppliedSkinId) {
            applyPbrSkinToAsset(activeWeaponAsset!!, activeSkinPreset, skinTintOverrideHex)
            childAttachmentAssets.forEach { applyPbrSkinToAsset(it, activeSkinPreset, skinTintOverrideHex) }
            lastAppliedSkinId = desiredSkinKey
        }

        // Advance transform animation
        if (showcaseMode) {
            updateShowcaseTransform(eng, dtSec, frameTimeNanos)
        } else {
            updateFirstPersonTransform(eng, dtSec)
        }

        // Render frame
        runCatching {
            if (ren.beginFrame(sc, frameTimeNanos)) {
                ren.render(vw)
                ren.endFrame()
            }
        }
    }

    private fun updateFirstPersonTransform(eng: Engine, dtSec: Float) {
        val state = springAnimator.step(
            dtSec = dtSec,
            isAds = isAds,
            isReloading = isReloading,
            reloadProgress = reloadProgress,
            gyroParallaxX = gyroParallaxX,
            gyroParallaxY = gyroParallaxY,
        )

        // Smooth camera kickback on heavy weapons
        camera?.lookAt(
            0.0,
            0.0,
            0.0,
            0.0,
            sin(Math.toRadians(state.cameraKickPitchDeg.toDouble())) * 0.65,
            -1.0,
            0.0,
            1.0,
            0.0,
        )

        // Root matrix: translate -> yaw -> pitch -> roll
        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, state.posX, state.posY, state.posZ)
        Matrix.rotateM(rootMat, 0, state.yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(rootMat, 0, state.pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(rootMat, 0, state.rollDeg, 0f, 0f, 1f)

        val tm = eng.transformManager
        val rootInst = tm.getInstance(weaponRootEntity)
        if (rootInst != 0) tm.setTransform(rootInst, rootMat)

        // Apply normalized weapon local transform under root
        activeWeaponAsset?.let { asset ->
            val assetInst = tm.getInstance(asset.root)
            if (assetInst != 0) {
                tm.setTransform(assetInst, normalizedWeaponTransform)
            }
        }

        // Dynamic 45ms muzzle POINT light flashing onto weapon receiver
        val lm = eng.lightManager
        val muzzleInst = lm.getInstance(muzzleLightEntity)
        if (muzzleInst != 0) {
            val profile = springAnimator.getProfile()
            val colHex = if (profile.isPlasma) activeSkinPreset.beamColorHex else profile.muzzleLightColorHex
            val r = ((colHex shr 16) and 0xFF) / 255f
            val g = ((colHex shr 8) and 0xFF) / 255f
            val b = (colHex and 0xFF) / 255f
            lm.setColor(muzzleInst, r, g, b)
            lm.setPosition(
                muzzleInst,
                state.posX * 0.85f,
                state.posY + 0.05f,
                state.posZ - normalizedWeaponHalfExtent[2] - 0.14f,
            )
            lm.setIntensity(muzzleInst, state.muzzleLightIntensity * 65_000f)
        }

        // Fade weapon out cleanly only when in deep 2x-8x full-screen sniper scope lens
        onTransformSample?.invoke(state, springAnimator.particles)
    }

    private fun updateShowcaseTransform(eng: Engine, dtSec: Float, frameTimeNanos: Long) {
        if (showcaseAutoSpin) {
            showcaseYawDeg = (showcaseYawDeg + dtSec * 18f) % 360f
        }
        val bobY = sin(frameTimeNanos / 900_000_000.0).toFloat() * 0.025f

        camera?.lookAt(0.0, 0.05, showcaseDistance.toDouble(), 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)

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
     * Reads a real .glb asset from app/src/main/assets/, loads PBR textures/materials via gltfio,
     * and calls autoFitFirstPersonTransform() so every weapon faces downrange (-Z) at proper scale.
     */
    private fun loadPrimaryWeaponGlb(assetPath: String) {
        val eng = engine ?: return
        val scn = scene ?: return
        val loader = assetLoader ?: return
        val resLoader = resourceLoader ?: return

        // Tear down previous weapon & attachments
        clearChildAttachments()
        activeWeaponAsset?.let { old ->
            runCatching { scn.removeEntities(old.entities) }
            runCatching { loader.destroyAsset(old) }
        }
        activeWeaponAsset = null
        loadedModelPath = assetPath
        loadedAttachmentsKey = ""
        lastAppliedSkinId = ""

        val buffer = readAssetToDirectBuffer(assetPath) ?: return
        val asset = runCatching { loader.createAsset(buffer) }.getOrNull() ?: return
        val ok = runCatching {
            resLoader.loadResources(asset)
            asset.releaseSourceData()
            true
        }.getOrDefault(false)
        if (!ok) {
            runCatching { loader.destroyAsset(asset) }
            return
        }

        scn.addEntities(asset.entities)
        autoFitFirstPersonTransform(asset, targetLength = if (showcaseMode) 1.38f else 0.44f)

        // Parent weapon root under our animated weaponRootEntity
        val tm = eng.transformManager
        val parentInst = tm.getInstance(weaponRootEntity)
        val childInst = tm.getInstance(asset.root)
        if (parentInst != 0 && childInst != 0) {
            tm.setParent(childInst, parentInst)
            tm.setTransform(childInst, normalizedWeaponTransform)
        }
        activeWeaponAsset = asset
    }

    private fun reloadChildAttachments(specs: List<ChildAttachmentSpec>) {
        clearChildAttachments()
        val eng = engine ?: return
        val scn = scene ?: return
        val loader = assetLoader ?: return
        val resLoader = resourceLoader ?: return
        val tm = eng.transformManager
        val parentInst = tm.getInstance(weaponRootEntity)
        if (parentInst == 0) return

        specs.forEach { spec ->
            val buf = readAssetToDirectBuffer(spec.modelAssetPath) ?: return@forEach
            val child = runCatching { loader.createAsset(buf) }.getOrNull() ?: return@forEach
            val loaded = runCatching {
                resLoader.loadResources(child)
                child.releaseSourceData()
                true
            }.getOrDefault(false)
            if (!loaded) {
                runCatching { loader.destroyAsset(child) }
                return@forEach
            }
            scn.addEntities(child.entities)
            val box = child.boundingBox
            val maxDim = max(box.halfExtent[0], max(box.halfExtent[1], box.halfExtent[2])).coerceAtLeast(0.01f) * 2f
            val targetSize = (if (showcaseMode) 0.34f else 0.14f) * spec.socket.scale
            val s = targetSize / maxDim
            val sx = spec.socket.offsetX * (if (showcaseMode) 2.4f else 1f)
            val sy = spec.socket.offsetY * (if (showcaseMode) 2.4f else 1f)
            val sz = spec.socket.offsetZ * (if (showcaseMode) 2.4f else 1f)

            Matrix.setIdentityM(workMat, 0)
            Matrix.translateM(workMat, 0, sx, sy, sz)
            Matrix.scaleM(workMat, 0, s, s, s)
            Matrix.translateM(workMat, 0, -box.center[0], -box.center[1], -box.center[2])

            val childInst = tm.getInstance(child.root)
            if (childInst != 0) {
                tm.setParent(childInst, parentInst)
                tm.setTransform(childInst, workMat)
            }
            childAttachmentAssets.add(child)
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

    /**
     * Auto-normalizes bounding box scale & forward orientation so EVERY loaded .glb
     * (Kenney Blasters, Quaternius, Flat Guns East, Ultimate GLB) centers cleanly and
     * points forward downrange (-Z) toward the crosshair — never sideways!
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

        // If the gun's barrel runs along X instead of Z, rotate yaw 90 deg to point downrange (-Z)
        val yawAlignDeg = when {
            ex > ez * 1.15f -> if (showcaseMode) 0f else 90f
            else -> if (showcaseMode) 90f else 0f
        }

        Matrix.setIdentityM(workMat, 0)
        Matrix.rotateM(workMat, 0, yawAlignDeg, 0f, 1f, 0f)
        Matrix.scaleM(workMat, 0, scale, scale, scale)
        Matrix.translateM(workMat, 0, -cx, -cy, -cz)
        System.arraycopy(workMat, 0, normalizedWeaponTransform, 0, 16)

        normalizedWeaponHalfExtent = floatArrayOf(
            (if (ex > ez) ez else ex) * scale,
            ey * scale,
            (if (ex > ez) ex else ez) * scale,
        )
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
                    when (skin) {
                        KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL -> {
                            mi.setParameter("metallicFactor", skin.metallic)
                            mi.setParameter("roughnessFactor", skin.roughness)
                            mi.setParameter("emissiveFactor", 0f, 0f, 0f)
                        }
                        KenneyPbrSkinPreset.CYBER_PHONK_NEON -> {
                            mi.setParameter("baseColorFactor", 0.35f + r * 0.65f, 0.35f + g * 0.65f, 0.35f + b * 0.65f, 1.0f)
                            mi.setParameter("metallicFactor", skin.metallic)
                            mi.setParameter("roughnessFactor", skin.roughness)
                            mi.setParameter("emissiveFactor", er * 0.42f, eg * 0.42f, eb * 0.42f)
                        }
                        KenneyPbrSkinPreset.PROMYTH_GOLD_MYTHIC -> {
                            mi.setParameter("baseColorFactor", 1.0f, 0.84f, 0.22f, 1.0f)
                            mi.setParameter("metallicFactor", 0.92f)
                            mi.setParameter("roughnessFactor", 0.22f)
                            mi.setParameter("emissiveFactor", 0.14f, 0.08f, 0.0f)
                        }
                    }
                }
            }
        }
    }

    private fun readAssetToDirectBuffer(assetPath: String): ByteBuffer? = runCatching {
        context.assets.open(assetPath).use { input ->
            val bytes = input.readBytes()
            ByteBuffer.allocateDirect(bytes.size).apply {
                put(bytes)
                rewind()
            }
        }
    }.getOrNull()

    fun release() {
        if (isDestroyed) return
        isDestroyed = true
        stopLoop()
        runCatching { uiHelper.detach() }
        runCatching { displayHelper.detach() }

        val eng = engine ?: return
        val scn = scene
        val loader = assetLoader
        clearChildAttachments()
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
