package com.promyth74.armax.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promyth74.armax.core.ArmaxAudioCatalog
import com.promyth74.armax.core.ArmaxHapticsEngine
import com.promyth74.armax.core.ArmaxSettings
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.HapticProfile
import com.promyth74.armax.core.TeamColor
import com.promyth74.armax.core.WeaponModelAsset
import com.promyth74.armax.radar.DamageDirectionCalculator
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import com.promyth74.armax.vision.ArmaxCameraController
import com.promyth74.armax.vision.ArmaxPoseLandmarkerHelper
import com.promyth74.armax.vision.DetectedPoseFrame
import com.promyth74.armax.vision.GyroScopeSensorController
import com.promyth74.armax.vision.GyroScopeSensorState
import com.promyth74.armax.vision.HitBoxEvaluator
import com.promyth74.armax.vision.HitZone
import com.promyth74.armax.vision.PosePoint
import com.promyth74.armax.vision.ScopeHousingStyle
import com.promyth74.armax.vision.ScopeZoomTier
import com.promyth74.armax.vision.TeamColorClassifier
import com.promyth74.armax.vision.ThermalModeState
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class FloatingDamage(
    val id: Long,
    val text: String,
    val color: Color,
    val startX: Float,
    val startY: Float,
    val createdMs: Long,
)

private data class ActiveBeam(
    val id: Long,
    val color: Color,
    val endX: Float,
    val endY: Float,
    val createdMs: Long,
)

private data class DamageIndicator(
    val id: Long,
    val relativeDeg: Float,
    val createdMs: Long,
)

/**
 * Full landscape markerless AR combat viewport combining:
 * - CameraX 720p (1280x720) with hybrid hardware + digital crop zoom
 * - Offline MediaPipe Pose Landmarker (pose_landmarker_lite.task) + OPPO F11 15/30 FPS Thermal Saver
 * - Headshot (2.25x), Torso (1.0x), Limbs (0.75x) hitboxes + 0.6s hit-stun
 * - HSV 5x5 torso team jersey friendly-fire blocker ("FRIENDLY FIRE BLOCKED" shield)
 * - Light Wars AR + BGMI Holographic Optics (1x / 1.25x / 2x / 3x / 4x / 6x / 8x) with gyro parallax & Hold Breath sway
 * - Custom Canvas HUD: recoil bloom crosshair, hit markers, headshot skull, laser beams, muzzle flash, damage numbers, kill feed & red directional arrows
 */
@Composable
fun ArCombatScreen(
    mode: GameMode,
    equippedWeapon: WeaponModelAsset,
    settings: ArmaxSettings,
    onExitToLobby: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalArmaxPalette.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Optic / Scope / Combat State
    var isAds by remember { mutableStateOf(false) }
    var selectedScope by remember { mutableStateOf(ScopeZoomTier.HOLO_1_25X) }
    var isHoldingBreath by remember { mutableStateOf(false) }
    var ammoInMag by remember(equippedWeapon.id) { mutableIntStateOf(equippedWeapon.magazineSize) }
    var isReloading by remember { mutableStateOf(false) }
    var recoilBloom by remember { mutableFloatStateOf(0f) }
    var lastHitTimestampMs by remember { mutableLongStateOf(-10_000L) }
    var simTargetEnabled by remember { mutableStateOf(false) }
    var simTargetTeam by remember { mutableStateOf(TeamColor.BLUE) }

    // Camera / Zoom / Sensor / Pose State
    var deviceMinZoom by remember { mutableFloatStateOf(1.0f) }
    var deviceMaxZoom by remember { mutableFloatStateOf(4.0f) }
    var sensorState by remember { mutableStateOf(GyroScopeSensorState()) }
    var latestPose by remember { mutableStateOf<DetectedPoseFrame?>(null) }
    var thermalState by remember { mutableStateOf(ThermalModeState.IDLE_SAVING) }

    // Visual FX State
    var muzzleFlashAlpha by remember { mutableFloatStateOf(0f) }
    var hitMarkerZone by remember { mutableStateOf<HitZone?>(null) }
    var hitMarkerTimerMs by remember { mutableLongStateOf(0L) }
    var friendlyFireShieldUntilMs by remember { mutableLongStateOf(0L) }
    var damageTick by remember { mutableLongStateOf(0L) }
    val floatingDamages = remember { mutableStateListOf<FloatingDamage>() }
    val activeBeams = remember { mutableStateListOf<ActiveBeam>() }
    val damageArrows = remember { mutableStateListOf<DamageIndicator>() }
    val killFeed = remember { mutableStateListOf<String>() }

    // Controllers
    val cameraController = remember { ArmaxCameraController(context) }
    val poseHelper = remember {
        ArmaxPoseLandmarkerHelper(
            context = context,
            onPoseDetected = { frame ->
                latestPose = frame
            },
        )
    }

    LaunchedEffect(settings.myTeamColor, settings.friendlyFireBlockerEnabled, settings.calibratedRedHueDeg, settings.calibratedBlueHueDeg) {
        poseHelper.updateTeamConfig(
            ArmaxPoseLandmarkerHelper.TeamSamplerConfig(
                shooterTeam = settings.myTeamColor,
                friendlyFireBlockerEnabled = settings.friendlyFireBlockerEnabled,
                redCenterHueDeg = settings.calibratedRedHueDeg,
                blueCenterHueDeg = settings.calibratedBlueHueDeg,
                toleranceDeg = settings.teamHueToleranceDeg,
            ),
        )
    }

    val sensorController = remember {
        GyroScopeSensorController(context) { state -> sensorState = state }
    }

    // Offline GPS Radar (gracefully falls back to COMPASS ONLY indoors)
    var gpsFix by remember { mutableStateOf(com.promyth74.armax.radar.GpsRadarFix()) }
    val gpsController = remember {
        com.promyth74.armax.radar.OfflineGpsRadarController(context) { fix -> gpsFix = fix }
    }
    var showMiniRadar by remember(settings.miniUavRadarVisible) { mutableStateOf(settings.miniUavRadarVisible) }
    var showQuickChat by remember { mutableStateOf(false) }
    var activePingBanner by remember { mutableStateOf<String?>(null) }
    var pttActive by remember { mutableStateOf(false) }

    val pttRadio = remember { com.promyth74.armax.network.UdpPttRadio() }
    val arCoreStatus = remember(settings.autoArCoreIfAvailable) {
        com.promyth74.armax.render.ArCoreBridge.checkStatus(context, settings.autoArCoreIfAvailable)
    }

    val radarBlips = remember {
        listOf(
            com.promyth74.armax.radar.RadarBlip("ally_1", "BRAVO", com.promyth74.armax.radar.RadarBlipType.TEAMMATE, 16f, 45f),
            com.promyth74.armax.radar.RadarBlip("en_1", "DRONE", com.promyth74.armax.radar.RadarBlipType.ENEMY, 14f, 25f),
            com.promyth74.armax.radar.RadarBlip("drp_1", "DROP", com.promyth74.armax.radar.RadarBlipType.AIRDROP, 22f, 105f),
            com.promyth74.armax.radar.RadarBlip("twr_1", "TOWER", com.promyth74.armax.radar.RadarBlipType.RECALL_TOWER, 28f, 215f),
            com.promyth74.armax.radar.RadarBlip("kn_1", "DOWN", com.promyth74.armax.radar.RadarBlipType.KNOCKED, 19f, 305f),
        )
    }

    LaunchedEffect(activePingBanner) {
        if (activePingBanner != null) {
            delay(2800L)
            activePingBanner = null
        }
    }

    // SoundPool wired to our categorized audio suite
    val soundPool = remember {
        SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
    }
    val soundIds = remember {
        fun load(path: String): Int = runCatching {
            context.assets.openFd(path).use { soundPool.load(it, 1) }
        }.getOrDefault(0)

        mapOf(
            "fire" to load(equippedWeapon.sfxFireAsset),
            "reload" to load(equippedWeapon.sfxReloadAsset),
            "hit" to load(ArmaxAudioCatalog.HIT_MARKER),
            "headshot" to load(ArmaxAudioCatalog.HEADSHOT),
            "kill" to load(ArmaxAudioCatalog.KILL_CONFIRM),
            "scope" to load(ArmaxAudioCatalog.SCOPE_ADS),
            "shield" to load(ArmaxAudioCatalog.HIT_STUN_ZAP),
        )
    }

    DisposableEffect(Unit) {
        poseHelper.initialize(useGpuIfAvailable = false)
        sensorController.start()
        if (settings.gpsRadarEnabled) gpsController.start()
        if (settings.pttVoiceEnabled) pttRadio.startListening()
        onDispose {
            sensorController.stop()
            gpsController.stop()
            pttRadio.release()
            poseHelper.close()
            cameraController.release()
            soundPool.release()
        }
    }

    // Smooth zoom interpolation (hardware + digital crop blending)
    val effectiveScope = if (isAds) selectedScope else ScopeZoomTier.IRON_1X
    val hybridZoom = remember(effectiveScope, deviceMinZoom, deviceMaxZoom) {
        effectiveScope.computeHybridZoom(deviceMinZoom, deviceMaxZoom)
    }
    val smoothHwZoom by animateFloatAsState(
        targetValue = hybridZoom.hardwareZoom,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "hw_zoom",
    )
    val smoothDigitalCrop by animateFloatAsState(
        targetValue = hybridZoom.digitalCropScale,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "digital_crop",
    )

    LaunchedEffect(smoothHwZoom) {
        cameraController.applyHardwareZoomRatio(smoothHwZoom)
    }

    // Thermal state & FX cleanup heartbeat
    LaunchedEffect(settings.oppoF11ThermalSaverEnabled, isAds) {
        while (true) {
            val now = SystemClock.uptimeMillis()
            thermalState = poseHelper.thermalController.currentState(
                nowMs = now,
                thermalSaverEnabled = settings.oppoF11ThermalSaverEnabled,
                isAdsActive = isAds,
            )
            recoilBloom = (recoilBloom * 0.80f).let { if (it < 0.01f) 0f else it }
            muzzleFlashAlpha = (muzzleFlashAlpha * 0.55f).let { if (it < 0.02f) 0f else it }
            floatingDamages.removeAll { now - it.createdMs > 950L }
            activeBeams.removeAll { now - it.createdMs > 130L }
            damageArrows.removeAll { now - it.createdMs > 1400L }
            damageTick = now
            delay(50L)
        }
    }

    // Sniper sway on 4x/6x/8x optics (stabilized by Hold Breath)
    val swayTransition = rememberInfiniteTransition(label = "sniper_sway")
    val swayPhase by swayTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "sway_phase",
    )
    val swayAmp = when {
        !isAds || !selectedScope.hasSway || isHoldingBreath -> 0f
        else -> when (selectedScope) {
            ScopeZoomTier.MARKSMAN_4X -> 5f
            ScopeZoomTier.RECON_6X -> 9f
            ScopeZoomTier.LONGSHOT_8X -> 14f
            else -> 0f
        }
    }
    val swayX = sin(swayPhase) * swayAmp
    val swayY = cos(swayPhase * 1.4f) * (swayAmp * 0.6f)

    // Simulated standing target pose when training mode is enabled
    val simPose = remember {
        val pts = MutableList(33) { PosePoint(0.50f, 0.50f, 0.95f, 0.95f) }
        for (i in 0..10) pts[i] = PosePoint(0.50f + (i - 5) * 0.004f, 0.30f, 0.95f, 0.95f)
        pts[11] = PosePoint(0.44f, 0.40f, 0.95f, 0.95f)
        pts[12] = PosePoint(0.56f, 0.40f, 0.95f, 0.95f)
        pts[13] = PosePoint(0.40f, 0.52f, 0.95f, 0.95f)
        pts[14] = PosePoint(0.60f, 0.52f, 0.95f, 0.95f)
        pts[15] = PosePoint(0.39f, 0.63f, 0.95f, 0.95f)
        pts[16] = PosePoint(0.61f, 0.63f, 0.95f, 0.95f)
        pts[23] = PosePoint(0.45f, 0.63f, 0.95f, 0.95f)
        pts[24] = PosePoint(0.55f, 0.63f, 0.95f, 0.95f)
        pts[25] = PosePoint(0.45f, 0.76f, 0.95f, 0.95f)
        pts[26] = PosePoint(0.55f, 0.76f, 0.95f, 0.95f)
        pts[27] = PosePoint(0.45f, 0.89f, 0.95f, 0.95f)
        pts[28] = PosePoint(0.55f, 0.89f, 0.95f, 0.95f)
        pts
    }
    val activeBounds = latestPose?.bounds ?: if (simTargetEnabled) HitBoxEvaluator.extractTargetBounds(simPose) else null

    val hapticsEngine = remember { ArmaxHapticsEngine(context) }
    val weaponHapticProfile = remember(equippedWeapon.category) {
        when (equippedWeapon.category) {
            "SMG", "PISTOL" -> HapticProfile.LIGHT_20MS
            "SHOTGUN", "SNIPER", "HEAVY" -> HapticProfile.HEAVY_90MS
            else -> HapticProfile.MEDIUM_45MS
        }
    }

    val playSfx: (String) -> Unit = { key ->
        val id = soundIds[key] ?: 0
        if (id != 0) soundPool.play(id, settings.sfxVolume, settings.sfxVolume, 1, 0, 1.0f)
    }

    val performReload: () -> Unit = {
        if (!isReloading && ammoInMag < equippedWeapon.magazineSize) {
            isReloading = true
            playSfx("reload")
        }
    }

    LaunchedEffect(isReloading) {
        if (isReloading) {
            delay(equippedWeapon.reloadMs.coerceIn(700L, 2600L))
            ammoInMag = equippedWeapon.magazineSize
            isReloading = false
        }
    }

    val performFire: () -> Unit = {
        val now = SystemClock.uptimeMillis()
        poseHelper.notifyCombatBoost()
        if (!isReloading) {
            if (ammoInMag <= 0) {
                if (settings.autoReloadEnabled) performReload()
            } else {
                ammoInMag -= 1
                recoilBloom = (recoilBloom + 0.55f).coerceAtMost(1.8f)
                muzzleFlashAlpha = 1.0f
                playSfx("fire")
                hapticsEngine.triggerWeaponPulse(
                    profile = weaponHapticProfile,
                    enabled = settings.vibrationEnabled,
                    intensity = settings.vibrationIntensity,
                )

                activeBeams += ActiveBeam(
                    id = now,
                    color = palette.primaryAccent,
                    endX = 0.50f,
                    endY = 0.50f,
                    createdMs = now,
                )

                val landmarksToEval = latestPose?.landmarks?.takeIf { it.isNotEmpty() }
                    ?: if (simTargetEnabled) simPose else emptyList()

                if (landmarksToEval.isNotEmpty()) {
                    val eval = HitBoxEvaluator.evaluateShot(
                        landmarks = landmarksToEval,
                        crosshairX = 0.50f,
                        crosshairY = 0.50f,
                        nowMs = now,
                        lastHitTimestampMs = lastHitTimestampMs,
                        hitStunEnabled = settings.hitStunEnabled,
                    )

                    if (eval.blockedByHitStun) {
                        floatingDamages += FloatingDamage(
                            id = now + 1,
                            text = "0.6s STUN",
                            color = palette.diamondCyan,
                            startX = 0.50f,
                            startY = 0.43f,
                            createdMs = now,
                        )
                    } else if (eval.isHit) {
                        val teamBlocked = if (latestPose != null && latestPose!!.landmarks.isNotEmpty()) {
                            mode == GameMode.LAN_TDM && latestPose!!.teamResult.isFriendlyFireBlocked
                        } else {
                            mode == GameMode.LAN_TDM &&
                                simTargetEnabled &&
                                settings.friendlyFireBlockerEnabled &&
                                settings.myTeamColor != TeamColor.NONE &&
                                simTargetTeam == settings.myTeamColor
                        }

                        if (teamBlocked) {
                            friendlyFireShieldUntilMs = now + 1300L
                            playSfx("shield")
                            floatingDamages += FloatingDamage(
                                id = now + 2,
                                text = "SHIELDED",
                                color = palette.diamondCyan,
                                startX = 0.50f,
                                startY = 0.42f,
                                createdMs = now,
                            )
                        } else {
                            lastHitTimestampMs = now
                            val dmg = (equippedWeapon.baseDamage * eval.damageMultiplier).roundToInt()
                            hitMarkerZone = eval.zone
                            hitMarkerTimerMs = now + 220L
                            playSfx(if (eval.zone == HitZone.HEADSHOT) "headshot" else "hit")
                            floatingDamages += FloatingDamage(
                                id = now + 3,
                                text = if (eval.zone == HitZone.HEADSHOT) "-$dmg HEADSHOT!" else "-$dmg",
                                color = if (eval.zone == HitZone.HEADSHOT) palette.headshot else palette.hitmarker,
                                startX = 0.50f,
                                startY = 0.41f,
                                createdMs = now,
                            )
                            if (eval.zone == HitZone.HEADSHOT) {
                                hapticsEngine.triggerHeadshotDoublePulse(
                                    enabled = settings.vibrationEnabled,
                                    intensity = settings.vibrationIntensity,
                                )
                                killFeed.add(0, "YOU [HEADSHOT] TARGET · ${dmg} DMG")
                                if (killFeed.size > 3) killFeed.removeAt(killFeed.lastIndex)
                                playSfx("kill")
                            } else if (simTargetEnabled && damageArrows.isEmpty()) {
                                // Simulate attacker direction edge arrow for demo clarity
                                val rel = DamageDirectionCalculator.relativeBearingDeg(
                                    playerHeadingDeg = sensorState.azimuthDeg,
                                    attackerBearingDeg = (sensorState.azimuthDeg + 115f) % 360f,
                                )
                                damageArrows += DamageIndicator(now + 4, rel, now)
                            }
                        }
                    }
                }
            }
        }
    }

    val friendlyFireActive = damageTick < friendlyFireShieldUntilMs
    val showHitMarker = damageTick < hitMarkerTimerMs

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // 1. LIVE CAMERAX 720p PREVIEW with smooth digital crop blend when zooming beyond HW max
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        cameraController.bind(
                            lifecycleOwner = lifecycleOwner,
                            previewView = this,
                            onFrame = { imageProxy ->
                                poseHelper.analyzeFrame(
                                    imageProxy = imageProxy,
                                    thermalSaverEnabled = settings.oppoF11ThermalSaverEnabled,
                                    isAdsActive = isAds,
                                )
                            },
                            onBound = { minZ, maxZ ->
                                deviceMinZoom = minZ
                                deviceMaxZoom = maxZ
                            },
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = smoothDigitalCrop
                        scaleY = smoothDigitalCrop
                    },
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E1014))
                    .pointerInput(Unit) {
                        detectTapGestures { permissionLauncher.launch(Manifest.permission.CAMERA) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "TAP TO GRANT CAMERA PERMISSION FOR 720p AR VISION",
                    color = palette.secondaryAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        // 2. CUSTOM CANVAS AR OVERLAY: Hitboxes, Scope Housing, Gyro Parallax Reticle, Beams, Muzzle Flash, Crosshair, Damage Arrows
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            // Subtle corner target brackets on detected Pose or Training Target
            activeBounds?.let { b ->
                val hx = b.headCenterX * w
                val hy = b.headCenterY * h
                val hr = b.headRadius * minOf(w, h)
                drawCircle(
                    color = palette.headshot.copy(alpha = 0.55f),
                    radius = hr,
                    center = Offset(hx, hy),
                    style = Stroke(width = 2.2f),
                )
                // Torso convex quad
                if (b.torsoQuad.size == 4) {
                    val quadPath = Path().apply {
                        moveTo(b.torsoQuad[0].x * w, b.torsoQuad[0].y * h)
                        for (i in 1..3) lineTo(b.torsoQuad[i].x * w, b.torsoQuad[i].y * h)
                        close()
                    }
                    drawPath(
                        path = quadPath,
                        color = palette.tokenGreen.copy(alpha = 0.60f),
                        style = Stroke(width = 2f),
                    )
                }
                // Limb segments
                b.limbSegments.forEach { (a, bb) ->
                    drawLine(
                        color = palette.diamondCyan.copy(alpha = 0.45f),
                        start = Offset(a.x * w, a.y * h),
                        end = Offset(bb.x * w, bb.y * h),
                        strokeWidth = 3f,
                    )
                }
            }

            // Active laser/tracer beams from weapon muzzle to center reticle
            activeBeams.forEach { beam ->
                val age = ((damageTick - beam.createdMs) / 130f).coerceIn(0f, 1f)
                val alpha = (1f - age).coerceIn(0f, 1f)
                drawLine(
                    color = beam.color.copy(alpha = alpha * 0.9f),
                    start = Offset(w * 0.80f, h * 0.86f),
                    end = Offset(beam.endX * w, beam.endY * h),
                    strokeWidth = (1f - age) * 7f + 2f,
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(w * 0.80f, h * 0.86f),
                    end = Offset(beam.endX * w, beam.endY * h),
                    strokeWidth = 2f,
                )
            }

            // Muzzle flash burst
            if (muzzleFlashAlpha > 0.05f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color.White.copy(alpha = muzzleFlashAlpha),
                            palette.secondaryAccent.copy(alpha = muzzleFlashAlpha * 0.7f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.80f, h * 0.86f),
                        radius = 84f,
                    ),
                    center = Offset(w * 0.80f, h * 0.86f),
                    radius = 84f,
                )
            }

            // Light Wars AR + BGMI Holographic Scope & Vignette
            val reticleX = cx + sensorState.parallaxOffsetX + swayX
            val reticleY = cy + sensorState.parallaxOffsetY + swayY

            if (isAds) {
                when (selectedScope.housing) {
                    ScopeHousingStyle.SNIPER_SCOPE -> {
                        val scopeR = minOf(w, h) * 0.42f
                        // Outer dark scope mask
                        drawRect(color = Color.Black.copy(alpha = 0.86f))
                        drawCircle(
                            color = Color.Transparent,
                            radius = scopeR,
                            center = Offset(cx, cy),
                            blendMode = BlendMode.Clear,
                        )
                        drawCircle(color = Color(0xFF2B313E), radius = scopeR, center = Offset(cx, cy), style = Stroke(8f))
                        drawCircle(color = palette.primaryAccent.copy(alpha = 0.4f), radius = scopeR - 5f, center = Offset(cx, cy), style = Stroke(1.5f))

                        // Mil-dot rangefinder crosshair shifted by gyro parallax + sniper sway
                        drawLine(Color.Black.copy(alpha = 0.7f), Offset(cx - scopeR, reticleY), Offset(cx + scopeR, reticleY), 1.8f)
                        drawLine(Color.Black.copy(alpha = 0.7f), Offset(reticleX, cy - scopeR), Offset(reticleX, cy + scopeR), 1.8f)
                        for (tick in -5..5) {
                            if (tick == 0) continue
                            val offset = tick * 24f
                            drawCircle(palette.crosshair, 2.5f, Offset(reticleX + offset, reticleY))
                            drawCircle(palette.crosshair, 2.5f, Offset(reticleX, reticleY + offset))
                        }
                        drawCircle(palette.primaryAccent, 4.5f, Offset(reticleX, reticleY))
                    }

                    ScopeHousingStyle.RED_DOT_HOLO, ScopeHousingStyle.TACTICAL_MID -> {
                        val ringR = if (selectedScope == ScopeZoomTier.HOLO_1_25X) 72f else 112f
                        // Subtle holographic optic frame vignette
                        drawCircle(
                            color = palette.crosshair.copy(alpha = 0.25f),
                            radius = ringR,
                            center = Offset(cx, cy),
                            style = Stroke(2.2f),
                        )
                        // Housing bezel corners
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.35f),
                            radius = ringR + 18f,
                            center = Offset(cx, cy),
                            style = Stroke(10f),
                        )
                        // Gyro-driven parallax glowing holographic reticle inside glass
                        val holoColor = palette.crosshair
                        drawCircle(holoColor.copy(alpha = 0.85f), radius = 14f, center = Offset(reticleX, reticleY), style = Stroke(2f))
                        drawCircle(palette.primaryAccent, radius = 3.5f, center = Offset(reticleX, reticleY))
                        drawLine(holoColor, Offset(reticleX - 24f, reticleY), Offset(reticleX - 10f, reticleY), 2f)
                        drawLine(holoColor, Offset(reticleX + 10f, reticleY), Offset(reticleX + 24f, reticleY), 2f)
                        drawLine(holoColor, Offset(reticleX, reticleY - 24f), Offset(reticleX, reticleY - 10f), 2f)
                        drawLine(holoColor, Offset(reticleX, reticleY + 10f), Offset(reticleX, reticleY + 24f), 2f)
                    }

                    ScopeHousingStyle.IRON -> Unit
                }
            }

            // Dynamic hipfire / bloom crosshair
            if (!isAds || selectedScope == ScopeZoomTier.IRON_1X) {
                val gap = 10f + recoilBloom * 14f
                val arm = 12f
                val col = palette.crosshair.copy(alpha = palette.hudOpacity)
                drawLine(col, Offset(cx - gap - arm, cy), Offset(cx - gap, cy), 2.5f)
                drawLine(col, Offset(cx + gap, cy), Offset(cx + gap + arm, cy), 2.5f)
                drawLine(col, Offset(cx, cy - gap - arm), Offset(cx, cy - gap), 2.5f)
                drawLine(col, Offset(cx, cy + gap), Offset(cx, cy + gap + arm), 2.5f)
                drawCircle(col, 2.2f, Offset(cx, cy))
            }

            // White / Red Hit Markers
            if (showHitMarker) {
                val hmColor = if (hitMarkerZone == HitZone.HEADSHOT) palette.headshot else palette.hitmarker
                val d = 14f
                val g = 5f
                drawLine(hmColor, Offset(cx - d, cy - d), Offset(cx - g, cy - g), 3.5f)
                drawLine(hmColor, Offset(cx + d, cy - d), Offset(cx + g, cy - g), 3.5f)
                drawLine(hmColor, Offset(cx - d, cy + d), Offset(cx - g, cy + g), 3.5f)
                drawLine(hmColor, Offset(cx + d, cy + d), Offset(cx + g, cy + g), 3.5f)
            }

            // Directional Damage Edge Arrows (red) around crosshair
            if (settings.directionalDamageArrows) {
                damageArrows.forEach { arrow ->
                    val alpha = (1f - ((damageTick - arrow.createdMs) / 1400f)).coerceIn(0f, 1f)
                    rotate(degrees = arrow.relativeDeg, pivot = Offset(cx, cy)) {
                        val arcTop = cy - 92f
                        val path = Path().apply {
                            moveTo(cx, arcTop - 16f)
                            lineTo(cx - 12f, arcTop)
                            lineTo(cx + 12f, arcTop)
                            close()
                        }
                        drawPath(path, color = palette.primaryAccent.copy(alpha = alpha * 0.9f))
                    }
                }
            }
        }

        // 3. FLOATING 2.5D DAMAGE NUMBERS
        floatingDamages.forEach { fd ->
            val age = ((damageTick - fd.createdMs) / 950f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(x = 0, y = (-40 - age * 90).roundToInt()) }
                    .graphicsLayer { alpha = (1f - age).coerceIn(0f, 1f) },
            ) {
                Text(
                    text = fd.text,
                    color = fd.color,
                    fontSize = if (fd.text.contains("HEADSHOT")) 16.sp else 13.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        // 4. FRIENDLY FIRE BLOCKED SHIELD OVERLAY
        AnimatedVisibility(
            visible = friendlyFireActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.diamondCyan.copy(alpha = 0.25f))
                    .border(2.dp, palette.diamondCyan, RoundedCornerShape(6.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.Shield, "Shield", tint = palette.diamondCyan, modifier = Modifier.size(18.dp))
                Text(
                    text = "FRIENDLY FIRE BLOCKED",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                )
            }
        }

        // 4.5 SPATIAL WORLD ANCHORS (ARCore plane anchor OR 3DoF IMU Virtual World fallback)
        val calibratedHeading = ((sensorState.azimuthDeg - settings.calibratedCompassOffsetDeg) + 360f) % 360f
        if (!isAds) {
            val markers = com.promyth74.armax.render.ArCoreBridge.starterWorldEntities.map {
                com.promyth74.armax.render.ArCoreBridge.projectEntityToViewport(it, calibratedHeading)
            }.filter { it.visible }
            markers.forEach { m ->
                val tint = Color(m.entity.kind.colorHex)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            x = (m.screenX * 620f).dp,
                            y = (m.screenY * 320f).dp,
                        )
                        .graphicsLayer {
                            scaleX = m.scale.coerceIn(0.65f, 1.25f)
                            scaleY = m.scale.coerceIn(0.65f, 1.25f)
                        }
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, tint, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${m.entity.kind.label} · ${m.entity.distanceMeters.toInt()}m",
                        color = tint,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }

        // 4.6 TOP COMPASS BAR (N/E/S/W + degree ticks + GPS RADAR / COMPASS ONLY fallback)
        TopCompassBar(
            headingDeg = calibratedHeading,
            gpsMode = if (settings.gpsRadarEnabled) gpsFix.mode else com.promyth74.armax.radar.GpsRadarMode.INDOOR_COMPASS_ONLY,
            blips = radarBlips,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
        )

        // 4.7 QUICK-CHAT PING BANNER
        AnimatedVisibility(
            visible = activePingBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp),
        ) {
            Text(
                text = activePingBanner.orEmpty(),
                color = Color(0xFF111318),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.secondaryAccent)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }

        // 4.8 TOGGLEABLE MINI UAV SWEEP RADAR (corner)
        if (showMiniRadar) {
            MiniUavSweepRadar(
                headingDeg = calibratedHeading,
                blips = radarBlips,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 40.dp, end = 14.dp),
            )
        }

        // 4.9 RADIAL QUICK-CHAT WHEEL
        if (showQuickChat) {
            QuickChatRadialWheel(
                onPick = { code ->
                    activePingBanner = "${settings.callsign}: ${code.text}"
                    playSfx("hit")
                },
                onDismiss = { showQuickChat = false },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // 5. TOP HUD BAR: Exit, Kill Feed, ARCore/3DoF Status, Distance Readout, Thermal Saver Badge & Team Toggle
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.surface.copy(alpha = 0.85f))
                            .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                            .clickable(onClick = onExitToLobby)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Close, "Exit", tint = palette.textPrimary, modifier = Modifier.size(13.dp))
                        Text("LOBBY", color = palette.textPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                    Text(
                        text = "${mode.shortLabel} · ${thermalState.label}",
                        color = if (thermalState == ThermalModeState.IDLE_SAVING) palette.tokenGreen else palette.secondaryAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.surface.copy(alpha = 0.85f))
                            .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Text(
                    text = arCoreStatus.label,
                    color = palette.diamondCyan,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )

                // Kill Feed
                killFeed.forEach { entry ->
                    Text(
                        text = entry,
                        color = palette.secondaryAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // Right top: Range + UAV Toggle + Sim Target controls
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (showMiniRadar) "UAV ON" else "UAV OFF",
                    color = if (showMiniRadar) palette.tokenGreen else palette.textSecondary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                        .clickable { showMiniRadar = !showMiniRadar }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
                activeBounds?.let { b ->
                    Text(
                        text = "RNG ${"%.1f".format(b.estimatedDistanceMeters)}m",
                        color = palette.secondaryAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.surface.copy(alpha = 0.85f))
                            .border(1.dp, palette.secondaryAccent.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = if (simTargetEnabled) "SIM: ${simTargetTeam.label}" else "SIM TARGET",
                    color = if (simTargetEnabled) Color(simTargetTeam.colorHex) else palette.textSecondary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                        .clickable {
                            if (!simTargetEnabled) {
                                simTargetEnabled = true
                            } else {
                                simTargetTeam = if (simTargetTeam == TeamColor.BLUE) TeamColor.RED else TeamColor.BLUE
                            }
                        }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                )
            }
        }

        // 6. BOTTOM CONTROLS: Scope Selector Strip, Ammo, Quick-Chat, PTT Mic, Hold Breath, RLD, ADS & FIRE
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            // Left: Optic switcher (1x / 1.25x / 2x / 3x / 4x / 6x / 8x) + Ammo
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(ScopeZoomTier.entries) { tier ->
                        val active = tier == selectedScope
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) palette.primaryAccent else palette.surface.copy(alpha = 0.85f))
                                .border(1.dp, if (active) palette.primaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                                .clickable {
                                    selectedScope = tier
                                    isAds = tier != ScopeZoomTier.IRON_1X
                                    poseHelper.notifyCombatBoost()
                                    playSfx("scope")
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = tier.label,
                                color = if (active) Color.White else palette.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = equippedWeapon.displayName.uppercase(),
                        color = palette.textSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isReloading) "RELOADING..." else "$ammoInMag / ${equippedWeapon.magazineSize}",
                        color = if (ammoInMag <= 5) palette.primaryAccent else palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            // Right: Quick-Chat, PTT Mic, Hold Breath, RLD, ADS, and FIRE
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.dp, palette.secondaryAccent, RoundedCornerShape(4.dp))
                        .clickable { showQuickChat = !showQuickChat }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text("CHAT", color = palette.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
                if (settings.pttVoiceEnabled) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (pttActive) palette.tokenGreen else palette.surface.copy(alpha = 0.85f))
                            .border(1.dp, palette.tokenGreen, RoundedCornerShape(4.dp))
                            .clickable {
                                pttActive = !pttActive
                                if (pttActive) pttRadio.startTransmitting() else pttRadio.stopTransmitting()
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (pttActive) "MIC ON" else "PTT",
                            color = if (pttActive) Color(0xFF111318) else palette.tokenGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
                if (isAds && selectedScope.hasSway) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isHoldingBreath) palette.diamondCyan else palette.surface.copy(alpha = 0.85f))
                            .border(1.5.dp, palette.diamondCyan, RoundedCornerShape(4.dp))
                            .clickable { isHoldingBreath = !isHoldingBreath }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = if (isHoldingBreath) "BREATH LOCKED" else "HOLD BREATH",
                            color = if (isHoldingBreath) Color(0xFF111318) else palette.diamondCyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.5.dp, palette.hairline, CircleShape)
                        .clickable(onClick = performReload),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("RLD", color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(if (isAds) palette.secondaryAccent else palette.surface.copy(alpha = 0.85f))
                        .border(2.dp, palette.secondaryAccent, CircleShape)
                        .clickable {
                            isAds = !isAds
                            poseHelper.notifyCombatBoost()
                            playSfx("scope")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isAds) selectedScope.label else "ADS",
                        color = if (isAds) Color(0xFF111318) else palette.secondaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(palette.primaryAccent.copy(alpha = 0.90f))
                        .border(3.dp, Color.White, CircleShape)
                        .clickable(onClick = performFire),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("FIRE", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
            }
        }
    }
}
