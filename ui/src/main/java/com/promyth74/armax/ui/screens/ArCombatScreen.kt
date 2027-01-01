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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.promyth74.armax.core.ArmaxAudioCatalog
import com.promyth74.armax.core.ArmaxHapticsEngine
import com.promyth74.armax.core.ArmaxSettings
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.HapticProfile
import com.promyth74.armax.core.SquadSizeMode
import com.promyth74.armax.core.TeamColor
import com.promyth74.armax.core.WeaponModelAsset
import com.promyth74.armax.economy.MatchRewardSummary
import com.promyth74.armax.gameplay.ActiveWorldEnemy
import com.promyth74.armax.gameplay.ArmaxEnemyAiEngine
import com.promyth74.armax.gameplay.BrLootCatalog
import com.promyth74.armax.gameplay.BrLootItem
import com.promyth74.armax.gameplay.BrSafeZoneEngine
import com.promyth74.armax.gameplay.CancelHealReason
import com.promyth74.armax.gameplay.CombatRules
import com.promyth74.armax.gameplay.CombatantVitals
import com.promyth74.armax.gameplay.DroneWaveEngine
import com.promyth74.armax.gameplay.EnemyArchetype
import com.promyth74.armax.gameplay.EnemyHitZone
import com.promyth74.armax.gameplay.EnemyProjectile
import com.promyth74.armax.gameplay.HealingCastState
import com.promyth74.armax.gameplay.HealingItem
import com.promyth74.armax.gameplay.LeaderboardEntry
import com.promyth74.armax.gameplay.MatchSummaryStats
import com.promyth74.armax.gameplay.PveDroneEntity
import com.promyth74.armax.gameplay.PveZombieEntity
import com.promyth74.armax.gameplay.QrStationTracker
import com.promyth74.armax.gameplay.TagCardEvent
import com.promyth74.armax.gameplay.ZombieWaveEngine
import com.promyth74.armax.network.QrPairingCodec
import com.promyth74.armax.network.QrStationType
import com.promyth74.armax.radar.DamageDirectionCalculator
import com.promyth74.armax.ui.components.BgmiExpandableScopePill
import com.promyth74.armax.ui.components.BgmiFireButton
import com.promyth74.armax.ui.components.BgmiHudIconType
import com.promyth74.armax.ui.components.BgmiTacticalIconButton
import com.promyth74.armax.ui.components.BgmiVitalsBar
import com.promyth74.armax.ui.theme.ArmaxFonts
import com.promyth74.armax.ui.theme.BgmiColors
import com.promyth74.armax.ui.theme.ChamferedTacticalShape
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
import kotlinx.coroutines.launch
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

private data class ImpactSpark(
    val id: Long,
    val dx: Float,
    val dy: Float,
    val color: Color,
    val createdMs: Long,
)

private data class KillBannerEvent(
    val victimName: String,
    val weaponName: String,
    val isHeadshot: Boolean,
    val tagSubtitle: String,
)

/**
 * Full landscape markerless AR combat viewport combining:
 * - CameraX 720p (1280x720) with hybrid hardware + digital crop zoom
 * - Offline MediaPipe Pose Landmarker (pose_landmarker_lite.task) + OPPO F11 15/30 FPS Thermal Saver
 * - Complete Game Modes: FFA, TDM, BR (shrinking zone + loot/airdrop), PvE Drones & Boss, Zombie Waves
 * - BGMI/Free Fire Healing Wheel (Bandage/Medkit/Energy Drink/Shield), DBNO Knock, 5s Revive, 10s Recall
 * - Optional physical QR Tactical Station scanner (PvP stays 100% markerless)
 * - Post-match Victory/MVP Leaderboard wired directly to offline Room DB rewards
 */
@Composable
fun ArCombatScreen(
    mode: GameMode,
    equippedWeapon: WeaponModelAsset,
    settings: ArmaxSettings,
    onExitToLobby: () -> Unit,
    squadMode: SquadSizeMode = SquadSizeMode.SQUAD,
    pbrSkin: com.promyth74.armax.render.KenneyPbrSkinPreset = com.promyth74.armax.render.KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL,
    attachments: List<com.promyth74.armax.render.ChildAttachmentSpec> = emptyList(),
    onRecordMatchOutcome: (suspend (MatchSummaryStats) -> MatchRewardSummary)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalArmaxPalette.current
    val scope = rememberCoroutineScope()
    val hostView = androidx.compose.ui.platform.LocalView.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val requiredRuntimePermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            if (settings.gpsRadarEnabled) add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (settings.pttVoiceEnabled) add(Manifest.permission.RECORD_AUDIO)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }.toTypedArray()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        val missing = requiredRuntimePermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    // Optional Auto-Highlight 10-second Clip Recorder (OFF by default in OPPO F11 Smooth preset)
    val highlightBuffer = remember { com.promyth74.armax.core.HighlightRingBuffer(maxDurationMs = 10_000L, targetFps = 4) }
    var latestHighlightClip by remember { mutableStateOf<com.promyth74.armax.core.HighlightClipRecord?>(null) }
    var isExportingHighlight by remember { mutableStateOf(false) }

    val triggerHighlightClip: (String) -> Unit = { reason ->
        if (settings.highlightRecorderEnabled && !isExportingHighlight && highlightBuffer.frameCount() > 0) {
            isExportingHighlight = true
            scope.launch {
                val saved = com.promyth74.armax.core.HighlightClipRecorder.exportMp4Clip(context, highlightBuffer, reason)
                if (saved != null) {
                    latestHighlightClip = saved
                }
                isExportingHighlight = false
            }
        }
    }

    // Match Loop & Survival State
    var showSafetyBanner by remember { mutableStateOf(settings.safetyBoundaryAlerts) }
    var vitals by remember { mutableStateOf(CombatantVitals(hp = 100, shield = 50, boost = 0)) }
    var activeHealCast by remember { mutableStateOf<HealingCastState?>(null) }
    var showHealWheel by remember { mutableStateOf(false) }
    var isReviving by remember { mutableStateOf(false) }
    var reviveProgress by remember { mutableFloatStateOf(0f) }
    var recallChannelMs by remember { mutableLongStateOf(0L) }
    var activeTagCard by remember { mutableStateOf<TagCardEvent?>(null) }

    var kills by remember { mutableIntStateOf(0) }
    var headshots by remember { mutableIntStateOf(0) }
    var assists by remember { mutableIntStateOf(0) }
    var deaths by remember { mutableIntStateOf(0) }
    var damageDealt by remember { mutableIntStateOf(0) }
    var revives by remember { mutableIntStateOf(0) }
    var redScore by remember { mutableIntStateOf(0) }
    var blueScore by remember { mutableIntStateOf(0) }
    var matchSecondsLeft by remember { mutableIntStateOf(settings.matchTimerSeconds) }
    var respawnCountdownSec by remember { mutableIntStateOf(0) }

    // Battle Royale State
    val timerOnlyBr = settings.indoorZoneTimerOnly || !settings.gpsRadarEnabled
    var brZone by remember { mutableStateOf(BrSafeZoneEngine.initialZone(settings.brArenaRadiusMeters, timerOnlyBr)) }
    var simulatedOutsideZone by remember { mutableStateOf(false) }
    var activeLootDrop by remember { mutableStateOf<BrLootItem?>(null) }
    var reserveAmmo by remember { mutableIntStateOf(equippedWeapon.magazineSize * 4) }

    // Active 3D World-Space AI Enemies (Bots for FFA/TDM/BR, Drones, Zombies) & Projectiles
    var currentWave by remember { mutableIntStateOf(1) }
    val enemyAiEngine = remember { ArmaxEnemyAiEngine() }
    val modeAllowsDbno = squadMode != SquadSizeMode.SOLO &&
        (mode == GameMode.LAN_TDM || mode == GameMode.BATTLE_ROYALE)
    val difficultyConfig = remember(settings.difficulty) {
        com.promyth74.armax.gameplay.EnemyDifficultyConfig(
            projectileDamageMin = settings.difficulty.projectileDamageMin,
            projectileDamageMax = settings.difficulty.projectileDamageMax,
            enemyAccuracy = settings.difficulty.enemyAccuracy,
            attackCooldownMinSec = settings.difficulty.attackCooldownMinSec,
            attackCooldownMaxSec = settings.difficulty.attackCooldownMaxSec,
            telegraphDurationSec = settings.difficulty.telegraphDurationSec,
            behindTelegraphDurationSec = 1.1f,
        )
    }
    val enemyTeamForTdm = if (settings.myTeamColor == TeamColor.BLUE) 1 else 2
    val spawnInitialEnemies: (Float) -> List<ActiveWorldEnemy> = remember(mode, settings.aiBotsEnabled, enemyTeamForTdm) {
        { yawDeg ->
            when (mode) {
                GameMode.SOLO_DRONES -> enemyAiEngine.spawnDroneWave(1, playerYawDeg = yawDeg)
                GameMode.ZOMBIE_WAVE -> enemyAiEngine.spawnZombieWave(1, playerYawDeg = yawDeg)
                GameMode.LAN_TDM -> if (settings.aiBotsEnabled) enemyAiEngine.spawnBotSquad(count = 4, teamMode = true, playerYawDeg = yawDeg, enemyTeamIndex = enemyTeamForTdm) else emptyList()
                else -> if (settings.aiBotsEnabled) enemyAiEngine.spawnBotSquad(count = 5, teamMode = false, playerYawDeg = yawDeg) else emptyList()
            }
        }
    }
    var worldEnemies by remember { mutableStateOf(spawnInitialEnemies(0f)) }
    var didAnchorInitialSpawn by remember { mutableStateOf(false) }
    var gracePeriodSec by remember { mutableFloatStateOf(ArmaxEnemyAiEngine.GRACE_PERIOD_SEC) }
    var enemyProjectiles by remember { mutableStateOf<List<EnemyProjectile>>(emptyList()) }
    val rayOriginBuf = remember { FloatArray(3) }
    val rayDirBuf = remember { FloatArray(3) }

    // Match Result & Room DB Rewards
    var matchEnded by remember { mutableStateOf(false) }
    var matchSummary by remember { mutableStateOf<MatchSummaryStats?>(null) }
    var rewardSummary by remember { mutableStateOf<MatchRewardSummary?>(null) }

    LaunchedEffect(settings.highlightRecorderEnabled, matchEnded) {
        if (settings.highlightRecorderEnabled && !matchEnded) {
            while (!matchEnded) {
                com.promyth74.armax.core.HighlightClipRecorder.captureViewFrame(hostView, maxWidth = 640)?.let { bmp ->
                    highlightBuffer.pushFrame(bmp)
                    bmp.recycle()
                }
                delay(250L) // 4 FPS compact ring buffer
            }
        }
    }

    // Optional Tactical QR Station Scanner (PvP stays 100% markerless)
    var stationScanMode by remember { mutableStateOf(false) }
    val stationTracker = remember { QrStationTracker() }
    val stationQrReader = remember { MultiFormatReader() }
    var lastStationScanMs by remember { mutableLongStateOf(0L) }
    var lastLightingSampleMs by remember { mutableLongStateOf(0L) }

    // Optic / Scope / Combat State
    var isAds by remember { mutableStateOf(false) }
    var selectedScope by remember { mutableStateOf(ScopeZoomTier.HOLO_1_25X) }
    var scopePickerExpanded by remember { mutableStateOf(false) }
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
    var reloadStartMs by remember { mutableLongStateOf(0L) }
    var fpsWeaponView by remember { mutableStateOf<com.promyth74.armax.render.ArmaxFpsWeaponView?>(null) }
    var weaponAnimState by remember { mutableStateOf(com.promyth74.armax.render.FpsWeaponTransformState()) }
    var ejectedParticles by remember { mutableStateOf<List<com.promyth74.armax.render.EjectedParticle>>(emptyList()) }
    val floatingDamages = remember { mutableStateListOf<FloatingDamage>() }
    val activeBeams = remember { mutableStateListOf<ActiveBeam>() }
    val damageArrows = remember { mutableStateListOf<DamageIndicator>() }
    val impactSparks = remember { mutableStateListOf<ImpactSpark>() }
    val killFeed = remember { mutableStateListOf<String>() }
    var screenShakeX by remember { mutableFloatStateOf(0f) }
    var screenShakeY by remember { mutableFloatStateOf(0f) }
    var elimFlashUntilMs by remember { mutableLongStateOf(0L) }
    var activeKillBanner by remember { mutableStateOf<KillBannerEvent?>(null) }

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

    // Application-scoped singleton Audio Director (zero focus conflicts, seamless emotional score + 16-stream SoundPool)
    val audioDirector = remember { com.promyth74.armax.core.ArmaxEmotionalAudioDirector.getInstance(context) }
    var lastFiredMs by remember { mutableLongStateOf(-10_000L) }
    var lastDamagedMs by remember { mutableLongStateOf(-10_000L) }
    var prevVitalsHp by remember { mutableIntStateOf(vitals.hp) }
    var prevZonePhase by remember { mutableIntStateOf(brZone.phase) }

    // Initialize MediaPipe PoseLandmarker asynchronously AFTER Frame 1 renders so AR entry is never blocked or crashed
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        delay(250L)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                poseHelper.initialize(useGpuIfAvailable = false)
            }
        }
    }

    DisposableEffect(Unit) {
        runCatching { sensorController.start() }
        if (settings.gpsRadarEnabled) runCatching { gpsController.start() }
        if (settings.pttVoiceEnabled) runCatching { pttRadio.startListening() }
        onDispose {
            runCatching { sensorController.stop() }
            runCatching { gpsController.stop() }
            runCatching { pttRadio.release() }
            runCatching { poseHelper.close() }
            runCatching { cameraController.release() }
            // Never release singleton audioDirector — it smoothly crossfades back to Lobby!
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

    val hapticsEngine = remember { ArmaxHapticsEngine(context) }
    val audioHeartbeatMs by audioDirector.heartbeatPulseMs.collectAsState()
    var lastVignetteBeatMs by remember { mutableLongStateOf(0L) }
    var heartbeatVignetteAlpha by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(audioHeartbeatMs) {
        if (audioHeartbeatMs > 0L && (vitals.hp <= 25 || vitals.isDbno) && !matchEnded) {
            lastVignetteBeatMs = SystemClock.uptimeMillis()
            heartbeatVignetteAlpha = 0.72f
            hapticsEngine.triggerLowHpHeartbeat(
                hpPercent = (vitals.hp / 100f).coerceIn(0f, 1f),
                enabled = settings.vibrationEnabled,
                intensity = settings.vibrationIntensity,
            )
        }
    }

    LaunchedEffect(activeKillBanner) {
        if (activeKillBanner != null) {
            delay(2100L)
            activeKillBanner = null
        }
    }

    // Thermal state & snappy 30–60ms FX / screen shake cleanup heartbeat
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
            screenShakeX = (screenShakeX * 0.42f).let { if (kotlin.math.abs(it) < 0.2f) 0f else it }
            screenShakeY = (screenShakeY * 0.42f).let { if (kotlin.math.abs(it) < 0.2f) 0f else it }
            heartbeatVignetteAlpha = (heartbeatVignetteAlpha * 0.84f).let { if (it < 0.02f) 0f else it }
            floatingDamages.removeAll { now - it.createdMs > 950L }
            activeBeams.removeAll { now - it.createdMs > 150L }
            damageArrows.removeAll { now - it.createdMs > 1400L }
            impactSparks.removeAll { now - it.createdMs > 280L }
            damageTick = now
            delay(32L)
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

    val weaponHapticProfile = remember(equippedWeapon.category) {
        when (equippedWeapon.category) {
            "SMG", "PISTOL" -> HapticProfile.LIGHT_20MS
            "SHOTGUN", "SNIPER", "HEAVY" -> HapticProfile.HEAVY_90MS
            else -> HapticProfile.MEDIUM_45MS
        }
    }

    val playSfx: (String) -> Unit = { key ->
        when (key) {
            "fire" -> audioDirector.playWeaponShot(equippedWeapon, suppressed = false)
            "reload" -> audioDirector.playWeaponReload(equippedWeapon)
            "hit" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.HIT_MARKER)
            "headshot" -> audioDirector.playHeadshotDink()
            "kill" -> audioDirector.playKillConfirmWithStreak()
            "scope" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.SCOPE_ADS)
            "shield" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.FRIENDLY_FIRE_BLOCK)
            "dry" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.DRY_FIRE)
            "heal" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.HEAL_MEDKIT)
            "revive" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.REVIVE_RECALL)
            "boss" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.BOSS_WARNING)
            "damage" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.DAMAGE_TAKEN)
            "telegraph" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.DRONE_HUM)
            "explosion" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.EXPLOSION)
            "zombie" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.ZOMBIE_GROWL)
            "qr" -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.UI_TAP)
            else -> audioDirector.playEvent(com.promyth74.armax.core.AudioEventType.UI_TAP)
        }
    }

    // Trigger heavy hit tinnitus & low-HP panic cue when player loses significant HP
    LaunchedEffect(vitals.hp, vitals.isDbno) {
        val drop = prevVitalsHp - vitals.hp
        if (drop > 0) {
            lastDamagedMs = SystemClock.uptimeMillis()
            if (drop >= 20 || vitals.isDbno) {
                audioDirector.playHeavyHitTinnitus()
            }
            if (vitals.isDbno) {
                audioDirector.playElimSubDrop()
            }
        }
        prevVitalsHp = vitals.hp
    }

    // Trigger eerie distant horror acoustic siren when BR safe zone advances/shrinks
    LaunchedEffect(brZone.phase) {
        if (mode == GameMode.BATTLE_ROYALE && brZone.phase > prevZonePhase) {
            audioDirector.playZoneShrinkSiren()
        }
        prevZonePhase = brZone.phase
    }

    // Feed live combat telemetry into the horror-inspired vertical-layer emotional score engine
    LaunchedEffect(matchEnded) {
        if (!matchEnded) {
            while (!matchEnded) {
                val now = SystemClock.uptimeMillis()
                val nearestRadarEnemy = radarBlips
                    .filter { it.type == com.promyth74.armax.radar.RadarBlipType.ENEMY }
                    .minOfOrNull { it.distanceMeters } ?: 999f
                val nearestAiDist = worldEnemies.filter { it.isAlive }.minOfOrNull { it.distanceMeters } ?: 999f
                val nearestPoseDist = activeBounds?.estimatedDistanceMeters ?: 999f
                val nearestEnemyDist = minOf(nearestRadarEnemy, nearestPoseDist, nearestAiDist)
                val bossOrHorde = worldEnemies.any { it.isBoss && it.isAlive } ||
                    (mode == GameMode.ZOMBIE_WAVE && worldEnemies.count { it.isAlive } >= 4)

                audioDirector.updateCombatTelemetry(
                    com.promyth74.armax.core.CombatAudioTelemetry(
                        inMatch = true,
                        isLoading = false,
                        nearestEnemyDistanceMeters = nearestEnemyDist,
                        enemyInPoseFov = activeBounds != null,
                        secondsSinceFired = (now - lastFiredMs) / 1000f,
                        secondsSinceDamaged = (now - lastDamagedMs) / 1000f,
                        isBossOrHordeActive = bossOrHorde,
                        hp = vitals.hp,
                        isDbno = vitals.isDbno,
                        isFinalCircleClutch = mode == GameMode.BATTLE_ROYALE && brZone.phase >= 3,
                    ),
                )
                delay(200L)
            }
        }
    }

    val finishMatch: (Boolean, Int) -> Unit = { victory, placement ->
        if (!matchEnded) {
            if (victory && (mode == GameMode.BATTLE_ROYALE || currentWave >= 5)) {
                triggerHighlightClip(if (mode == GameMode.BATTLE_ROYALE) "BR_VICTORY" else "BOSS_VICTORY")
            }
            matchEnded = true
            audioDirector.playMatchOutcomeStinger(victory)
            audioDirector.enterScreenState(com.promyth74.armax.core.EmotionalAudioState.STATE_LOBBY)
            val board = listOf(
                LeaderboardEntry("local", settings.callsign, settings.myTeamColor, kills, deaths, assists, damageDealt, headshots, revives, isLocalPlayer = true),
                LeaderboardEntry("bot_1", "VIPER_09", if (settings.myTeamColor == TeamColor.RED) TeamColor.BLUE else TeamColor.RED, (kills - 1).coerceAtLeast(1), 2, 1, 310, 1, 0),
                LeaderboardEntry("bot_2", "NOVA_17", settings.myTeamColor, (kills - 2).coerceAtLeast(0), 3, 2, 240, 0, 1),
                LeaderboardEntry("bot_3", "ECHO_44", if (settings.myTeamColor == TeamColor.RED) TeamColor.BLUE else TeamColor.RED, 2, 4, 0, 180, 1, 0),
            )
            val stats = MatchSummaryStats(
                mode = mode,
                victory = victory,
                placement = placement,
                totalParticipants = if (mode == GameMode.BATTLE_ROYALE) 8 else board.size,
                kills = kills,
                headshots = headshots,
                assists = assists,
                deaths = deaths,
                damageDealt = damageDealt,
                revives = revives,
                waveCleared = if (mode == GameMode.SOLO_DRONES || mode == GameMode.ZOMBIE_WAVE) (currentWave - 1).coerceAtLeast(1) else 0,
                durationSec = (settings.matchTimerSeconds - matchSecondsLeft).coerceAtLeast(1),
                leaderboard = board,
            )
            matchSummary = stats
            onRecordMatchOutcome?.let { callback ->
                scope.launch {
                    rewardSummary = callback(stats)
                }
            }
        }
    }

    // Auto-dismiss "Play Safe — Watch Your Surroundings" banner after 4.5s
    LaunchedEffect(Unit) {
        if (showSafetyBanner) {
            delay(4500L)
            showSafetyBanner = false
        }
    }

    // Auto-dismiss Tag Card flash after 2.4s
    LaunchedEffect(activeTagCard) {
        if (activeTagCard != null) {
            delay(2400L)
            activeTagCard = null
        }
    }

    // 1-second match simulation heartbeat: Timer, BR Safe Zone, Boost Regen, DBNO bleed-out, Respawn
    LaunchedEffect(matchEnded) {
        while (!matchEnded) {
            delay(1000L)
            if (matchSecondsLeft > 0) matchSecondsLeft -= 1
            if (respawnCountdownSec > 0) respawnCountdownSec -= 1

            // Energy Drink boost bar gradual HP regen
            if (vitals.boost > 0 && !vitals.isDbno && !vitals.isEliminated) {
                vitals = CombatRules.tickBoostRegen(vitals, 1f)
            }

            // Out-of-combat Shield Regen: +8/sec after 6 seconds without taking damage!
            val nowUpMs = SystemClock.uptimeMillis()
            if (!vitals.isDbno && !vitals.isEliminated && vitals.shield < 50 && (nowUpMs - lastDamagedMs) >= 6000L) {
                vitals = vitals.copy(shield = (vitals.shield + 8).coerceAtMost(50))
            }

            // Clean 3-second Respawn in FFA / TDM (never DBNO in Solo/FFA!)
            if (vitals.isEliminated && respawnCountdownSec == 0 && (mode == GameMode.FREE_FOR_ALL || mode == GameMode.LAN_TDM)) {
                vitals = CombatantVitals(hp = 100, shield = 50, boost = 0)
                gracePeriodSec = ArmaxEnemyAiEngine.GRACE_PERIOD_SEC
                activePingBanner = "RESPAWNED · 3s SPAWN SHIELD!"
            }

            // DBNO 30-second bleed-out (only active in Duo/Squad TDM & BR)
            if (vitals.isDbno) {
                vitals = CombatRules.tickDbnoBleed(vitals, 1000L)
                if (vitals.isEliminated) {
                    deaths += 1
                    activePingBanner = "ELIMINATED! Recall Card dropped for squad."
                }
            }

            // Battle Royale multi-phase shrinking zone + blue-zone DPS outside circle
            if (mode == GameMode.BATTLE_ROYALE) {
                val nextWarn = (brZone.warningSecondsLeft - 1).coerceAtLeast(0)
                brZone = if (nextWarn == 0) {
                    BrSafeZoneEngine.advancePhase(brZone, settings.brArenaRadiusMeters)
                } else {
                    brZone.copy(warningSecondsLeft = nextWarn)
                }
                if (simulatedOutsideZone && brZone.damagePerSecond > 0) {
                    vitals = CombatRules.applyZoneDamage(
                        current = vitals,
                        dpsDamage = brZone.damagePerSecond,
                        supportsDbno = modeAllowsDbno,
                    )
                }
            }

            if (matchSecondsLeft == 0) {
                val won = when (mode) {
                    GameMode.LAN_TDM -> redScore >= blueScore
                    else -> kills > 0
                }
                finishMatch(won, if (won) 1 else 2)
            }
        }
    }

    // 60 Hz World-Space Combat AI, Forward-Cone Anchor, Grace Period, Fair Attacks & Projectiles
    LaunchedEffect(matchEnded, mode, difficultyConfig, settings.aiBotsEnabled) {
        if (!matchEnded) {
            var lastAiMs = SystemClock.uptimeMillis()
            val targetBotCount = if (mode == GameMode.LAN_TDM) 4 else 5
            while (!matchEnded) {
                delay(16L)
                val nowMs = SystemClock.uptimeMillis()
                val dtSec = ((nowMs - lastAiMs) / 1000f).coerceIn(0.008f, 0.05f)
                lastAiMs = nowMs

                val camYaw = fpsWeaponView?.getWorldCameraYawDeg() ?: 0f
                // Re-anchor initial enemy wave relative to live player facing direction once camera attaches!
                if (!didAnchorInitialSpawn && fpsWeaponView != null) {
                    didAnchorInitialSpawn = true
                    worldEnemies = spawnInitialEnemies(camYaw)
                    gracePeriodSec = ArmaxEnemyAiEngine.GRACE_PERIOD_SEC
                }

                if (gracePeriodSec > 0f) {
                    gracePeriodSec = (gracePeriodSec - dtSec).coerceAtLeast(0f)
                }

                if (vitals.isEliminated) continue

                val tickOut = enemyAiEngine.tick(
                    enemies = worldEnemies,
                    projectiles = enemyProjectiles,
                    dtSec = dtSec,
                    config = difficultyConfig,
                    gracePeriodRemainingSec = gracePeriodSec,
                    playerYawDeg = camYaw,
                )
                var nextEnemies = tickOut.enemies
                enemyProjectiles = tickOut.projectiles

                if (tickOut.behindTelegraphIds.isNotEmpty()) {
                    activePingBanner = "! ENEMY CHARGING BEHIND — TURN AROUND"
                    playSfx("telegraph")
                } else if (tickOut.telegraphStartedIds.isNotEmpty()) {
                    val hasZ = nextEnemies.any { it.id in tickOut.telegraphStartedIds && (it.archetype == EnemyArchetype.ZOMBIE || it.archetype == EnemyArchetype.BOSS_ZOMBIE) }
                    playSfx(if (hasZ) "zombie" else "telegraph")
                }

                if (tickOut.playerHits.isNotEmpty() && !vitals.isDbno && gracePeriodSec <= 0f) {
                    tickOut.playerHits.forEach { hit ->
                        val beforeElim = vitals.isEliminated
                        vitals = CombatRules.applyDamage(
                            current = vitals,
                            rawDamage = hit.damage,
                            nowMs = nowMs,
                            hitStunEnabled = false,
                            supportsDbno = modeAllowsDbno,
                        )
                        val atkWorldDeg = enemyAiEngine.attackerAngleDeg(hit.attackerWorldX, hit.attackerWorldZ)
                        val relDeg = ((atkWorldDeg - camYaw + 540f) % 360f) - 180f
                        damageArrows += DamageIndicator(nowMs + hit.attackerId.hashCode(), relDeg, nowMs)
                        screenShakeX = (if ((nowMs % 2L) == 0L) 1f else -1f) * 9f
                        screenShakeY = 7f
                        playSfx("damage")
                        hapticsEngine.triggerBodyHitTick(settings.vibrationEnabled, settings.vibrationIntensity)
                        if (!beforeElim && vitals.isEliminated) {
                            deaths += 1
                            if (mode == GameMode.FREE_FOR_ALL || mode == GameMode.LAN_TDM) {
                                respawnCountdownSec = 3
                                activePingBanner = "ELIMINATED · RESPAWNING IN 3s..."
                            } else {
                                // Solo Zombie Survival, Drone Arena, or Solo BR -> clean Game Over + RETRY!
                                finishMatch(false, 2)
                            }
                        }
                    }
                }

                // Replenish bots (only when AI BOTS ON) or advance waves in Solo Drones / Zombie Horde
                when (mode) {
                    GameMode.SOLO_DRONES -> {
                        if (nextEnemies.isEmpty()) {
                            currentWave += 1
                            nextEnemies = enemyAiEngine.spawnDroneWave(currentWave, playerYawDeg = camYaw)
                            if (currentWave % 5 == 0) playSfx("boss")
                            activePingBanner = if (currentWave % 5 == 0) {
                                "WARNING: BOSS DRONE — WAVE $currentWave!"
                            } else {
                                "DRONE WAVE $currentWave INCOMING!"
                            }
                        }
                    }
                    GameMode.ZOMBIE_WAVE -> {
                        if (nextEnemies.isEmpty()) {
                            currentWave += 1
                            reserveAmmo += equippedWeapon.magazineSize * ZombieWaveEngine.waveAmmoRefillMultiplier(currentWave)
                            ammoInMag = equippedWeapon.magazineSize
                            nextEnemies = enemyAiEngine.spawnZombieWave(currentWave, playerYawDeg = camYaw)
                            playSfx("zombie")
                            activePingBanner = "WAVE $currentWave · AMMO REFILLED!"
                        }
                    }
                    else -> {
                        if (settings.aiBotsEnabled) {
                            val aliveOrDying = nextEnemies.size
                            if (aliveOrDying < targetBotCount) {
                                val missing = targetBotCount - aliveOrDying
                                val extra = (0 until missing).map {
                                    enemyAiEngine.spawnSingleBot(
                                        teamIndex = if (mode == GameMode.LAN_TDM) enemyTeamForTdm else 0,
                                        playerYawDeg = camYaw,
                                    )
                                }
                                nextEnemies = nextEnemies + extra
                            }
                        } else {
                            nextEnemies = emptyList()
                        }
                    }
                }
                worldEnemies = nextEnemies
            }
        }
    }

    // Active Healing Cast Bar tick (Bandage 3s, Medkit 6s, Energy Drink 4s, Shield Cell 3.5s)
    LaunchedEffect(activeHealCast?.item) {
        while (activeHealCast != null) {
            delay(100L)
            val cur = activeHealCast ?: break
            val nextRem = (cur.remainingMs - 100L).coerceAtLeast(0L)
            if (nextRem == 0L) {
                vitals = CombatRules.applyHeal(vitals, cur.item)
                activePingBanner = "${cur.item.label} complete!"
                playSfx("hit")
                activeHealCast = null
            } else {
                activeHealCast = cur.copy(remainingMs = nextRem)
            }
        }
    }

    // 5-second Squad Revive hold -> restores knocked player at 30 HP
    LaunchedEffect(isReviving) {
        if (isReviving) {
            reviveProgress = 0f
            while (isReviving && reviveProgress < 1f) {
                delay(100L)
                reviveProgress = (reviveProgress + (100f / CombatRules.REVIVE_HOLD_MS)).coerceAtMost(1f)
            }
            if (reviveProgress >= 1f) {
                vitals = CombatRules.revivePlayer(vitals, withinRange = true)
                revives += 1
                isReviving = false
                reviveProgress = 0f
                activePingBanner = "REVIVED AT 30 HP!"
                playSfx("hit")
            }
        }
    }

    // 10-second Tactical Recall Channel (once per match)
    LaunchedEffect(recallChannelMs > 0L) {
        while (recallChannelMs > 0L) {
            delay(100L)
            val next = (recallChannelMs - 100L).coerceAtLeast(0L)
            recallChannelMs = next
            if (next == 0L) {
                vitals = CombatRules.recallPlayer(vitals)
                activePingBanner = "SQUADMATE RECALLED INTO MATCH!"
                playSfx("kill")
            }
        }
    }

    val performReload: () -> Unit = {
        if (!isReloading && ammoInMag < equippedWeapon.magazineSize) {
            isReloading = true
            reloadStartMs = SystemClock.uptimeMillis()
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

    val applyStationTrigger: (QrStationType, String, Int) -> Unit = { stType, stId, cdSec ->
        val now = System.currentTimeMillis()
        if (stationTracker.tryTrigger(stId, cdSec, now)) {
            when (stType) {
                QrStationType.MEDKIT_CRATE -> {
                    vitals = CombatRules.applyHeal(vitals, HealingItem.MEDKIT)
                    activePingBanner = "QR $stId: MEDKIT CRATE (+100 HP)"
                }
                QrStationType.AMMO_AIRDROP -> {
                    val loot = BrLootCatalog.rollAirdrop()
                    activeLootDrop = loot
                    ammoInMag = equippedWeapon.magazineSize
                    reserveAmmo += equippedWeapon.magazineSize * 2
                    activePingBanner = "QR $stId: AIRDROP (${loot.name})"
                }
                QrStationType.RECALL_TOWER -> {
                    vitals = CombatRules.recallPlayer(vitals)
                    activePingBanner = "QR $stId: RECALL TOWER ACTIVATED!"
                }
            }
            playSfx("kill")
        } else {
            val left = stationTracker.remainingCooldownSec(stId, now)
            activePingBanner = "QR $stId cooling down (${left}s)"
        }
    }

    val performFire: () -> Unit = {
        val now = SystemClock.uptimeMillis()
        poseHelper.notifyCombatBoost()

        // Firing cancels any active healing item with feedback
        if (activeHealCast != null) {
            activeHealCast = null
            activePingBanner = CancelHealReason.FIRED_WEAPON.message
        }

        if (!isReloading && !vitals.isDbno && !vitals.isEliminated && !matchEnded) {
            if (ammoInMag <= 0) {
                playSfx("dry")
                if (settings.autoReloadEnabled) performReload()
            } else {
                ammoInMag -= 1
                lastFiredMs = now
                // Tighten bloom dynamically when zoomed into ADS optics
                val bloomStep = if (isAds) 0.24f else 0.55f
                recoilBloom = (recoilBloom + bloomStep).coerceAtMost(if (isAds) 0.85f else 1.8f)
                muzzleFlashAlpha = 1.0f
                // Weapon-class scaled snappy 30–60ms directional micro screen shake
                val shakeMag = when (equippedWeapon.category.uppercase()) {
                    "SMG", "PISTOL" -> 3.8f
                    "SHOTGUN", "SNIPER", "HEAVY" -> 13.5f
                    else -> 6.8f
                } * (if (isAds) 0.72f else 1.0f)
                val sideSign = if ((now % 2L) == 0L) 1f else -1f
                screenShakeX = sideSign * shakeMag * 0.65f
                screenShakeY = -shakeMag

                fpsWeaponView?.triggerFire()
                playSfx("fire")
                hapticsEngine.triggerWeaponPulse(
                    profile = weaponHapticProfile,
                    enabled = settings.vibrationEnabled,
                    intensity = settings.vibrationIntensity,
                )

                val isPlasmaWeapon = equippedWeapon.category.equals("BLASTER", ignoreCase = true)
                val tracerColor = if (isPlasmaWeapon) Color(pbrSkin.beamColorHex) else Color(0xFFFFB030)
                activeBeams += ActiveBeam(
                    id = now,
                    color = tracerColor,
                    endX = 0.50f,
                    endY = 0.50f,
                    createdMs = now,
                )

                fun spawnImpactSparks(sparkCol: Color, count: Int = 8) {
                    for (i in 0 until count) {
                        val angle = (Math.PI * 2.0 * i / count).toFloat() + (now % 17L) * 0.04f
                        val dist = 34f + (i % 3) * 18f
                        impactSparks += ImpactSpark(now + 100L + i, cos(angle) * dist, sin(angle) * dist, sparkCol, now)
                    }
                }

                fun triggerElimJuice(victim: String, isHs: Boolean, subtitle: String) {
                    elimFlashUntilMs = now + 120L
                    activeKillBanner = KillBannerEvent(
                        victimName = victim,
                        weaponName = equippedWeapon.displayName.uppercase(),
                        isHeadshot = isHs,
                        tagSubtitle = subtitle,
                    )
                    playSfx("kill")
                }

                // Dual Hit Detection Step 1: EXACT 3D WORLD-SPACE RAYCAST through active crosshair
                val viewRef = fpsWeaponView
                var virtualEnemyHit = false
                if (viewRef != null && worldEnemies.any { it.isAlive }) {
                    viewRef.getWorldCameraRay(rayOriginBuf, rayDirBuf)
                    val ox = rayOriginBuf[0]; val oy = rayOriginBuf[1]; val oz = rayOriginBuf[2]
                    val dx = rayDirBuf[0]; val dy = rayDirBuf[1]; val dz = rayDirBuf[2]
                    val catUp = equippedWeapon.category.uppercase()

                    fun registerEnemyDamage(enemyBefore: ActiveWorldEnemy, dealt: Int, zone: EnemyHitZone, hitIdOffset: Long) {
                        val isCrit = zone == EnemyHitZone.HEAD || zone == EnemyHitZone.WEAK_SPOT
                        val updated = enemyAiEngine.applyDamageToEnemy(enemyBefore, dealt, interruptTelegraph = true)
                        worldEnemies = worldEnemies.map { if (it.id == enemyBefore.id) updated else it }
                        damageDealt += dealt
                        hitMarkerZone = if (isCrit) HitZone.HEADSHOT else HitZone.TORSO
                        hitMarkerTimerMs = now + 260L
                        spawnImpactSparks(if (isCrit) Color(0xFFFFDE40) else tracerColor)
                        if (isCrit) {
                            hapticsEngine.triggerHeadshotDoublePulse(settings.vibrationEnabled, settings.vibrationIntensity)
                        } else {
                            hapticsEngine.triggerBodyHitTick(settings.vibrationEnabled, settings.vibrationIntensity)
                        }
                        playSfx(if (isCrit) "headshot" else "hit")
                        floatingDamages += FloatingDamage(
                            id = now + hitIdOffset,
                            text = if (isCrit) "${zone.label} -$dealt" else "-$dealt",
                            color = if (isCrit) palette.headshot else palette.hitmarker,
                            startX = 0.50f + ((hitIdOffset % 5L) - 2L) * 0.014f,
                            startY = 0.40f,
                            createdMs = now,
                        )
                        if (!updated.isAlive) {
                            kills += 1
                            if (isCrit) headshots += 1
                            if (mode == GameMode.LAN_TDM) {
                                if (settings.myTeamColor == TeamColor.BLUE) blueScore += 1 else redScore += 1
                            }
                            activeTagCard = TagCardEvent(
                                attackerCallsign = settings.callsign,
                                victimCallsign = updated.name,
                                weaponName = equippedWeapon.displayName,
                                tagCardTitle = "ARMAX · PROMYTH 74",
                                isHeadshot = isCrit,
                            )
                            val tagSub = when {
                                updated.isBoss -> "BOSS ELIMINATED · PROMYTH 74"
                                mode == GameMode.ZOMBIE_WAVE -> "HORDE WAVE $currentWave · PROMYTH 74"
                                mode == GameMode.SOLO_DRONES -> "EMP CORE ELIMINATION · PROMYTH 74"
                                else -> "ARMAX TAG CARD · PROMYTH 74"
                            }
                            triggerElimJuice(updated.name, isCrit, tagSub)
                            if (updated.isBoss || isCrit) {
                                triggerHighlightClip(if (updated.isBoss) "BOSS_KILL" else "HEADSHOT_KILL")
                            }
                            killFeed.add(0, "YOU [${if (isCrit) "HS" else "KILL"}] ${updated.name} · ${dealt}")
                            if (killFeed.size > 3) killFeed.removeAt(killFeed.lastIndex)
                            if (mode == GameMode.FREE_FOR_ALL && kills >= settings.ffaKillTarget) {
                                finishMatch(true, 1)
                            }
                        }
                    }

                    when {
                        catUp == "HEAVY" -> {
                            val direct = enemyAiEngine.raycastShot(worldEnemies, ox, oy, oz, dx, dy, dz)
                            val blastX = direct?.hitX ?: (ox + dx * 9f)
                            val blastY = direct?.hitY ?: (oy + dy * 9f)
                            val blastZ = direct?.hitZ ?: (oz + dz * 9f)
                            playSfx("explosion")
                            val (afterAoe, damagedList) = enemyAiEngine.applyAoeSplash(
                                enemies = worldEnemies,
                                centerX = blastX,
                                centerY = blastY,
                                centerZ = blastZ,
                                radiusMeters = 4.5f,
                                maxDamage = (equippedWeapon.baseDamage * 1.4f).roundToInt(),
                            )
                            if (damagedList.isNotEmpty()) {
                                virtualEnemyHit = true
                                spawnImpactSparks(Color(0xFFFF8F00), count = 14)
                                damagedList.forEachIndexed { idx, (afterEnemy, dmg) ->
                                    val before = worldEnemies.firstOrNull { it.id == afterEnemy.id } ?: return@forEachIndexed
                                    registerEnemyDamage(before, dmg, if (direct?.enemyId == before.id) direct.zone else EnemyHitZone.BODY, 20L + idx)
                                }
                            }
                        }
                        catUp == "SHOTGUN" -> {
                            val pellets = enemyAiEngine.raycastShotgunCone(
                                enemies = worldEnemies,
                                ox = ox, oy = oy, oz = oz,
                                fwdX = dx, fwdY = dy, fwdZ = dz,
                                pelletCount = 8,
                                spreadDeg = if (isAds) 3.4f else 5.8f,
                            )
                            if (pellets.isNotEmpty()) {
                                virtualEnemyHit = true
                                val dmgPerPellet = (equippedWeapon.baseDamage / 4f).roundToInt().coerceAtLeast(8)
                                pellets.groupBy { it.enemyId }.values.forEachIndexed { idx, group ->
                                    val best = group.maxByOrNull { it.zone.multiplier } ?: return@forEachIndexed
                                    val target = worldEnemies.firstOrNull { it.id == best.enemyId } ?: return@forEachIndexed
                                    val totalDmg = (dmgPerPellet * group.size * best.zone.multiplier).roundToInt()
                                    registerEnemyDamage(target, totalDmg, best.zone, 30L + idx)
                                }
                            }
                        }
                        else -> {
                            val hit = enemyAiEngine.raycastShot(worldEnemies, ox, oy, oz, dx, dy, dz)
                            if (hit != null) {
                                val target = worldEnemies.firstOrNull { it.id == hit.enemyId }
                                if (target != null) {
                                    virtualEnemyHit = true
                                    val dmg = (equippedWeapon.baseDamage * hit.zone.multiplier).roundToInt()
                                    registerEnemyDamage(target, dmg, hit.zone, 10L)
                                }
                            }
                        }
                    }
                }

                // Dual Hit Detection Step 2: Offline MediaPipe Pose fallback for real-human LAN PvP
                if (!virtualEnemyHit) {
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
                            val poseSnap = latestPose
                            val teamBlocked = if (poseSnap != null && poseSnap.landmarks.isNotEmpty()) {
                                mode == GameMode.LAN_TDM && poseSnap.teamResult.isFriendlyFireBlocked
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
                                damageDealt += dmg
                                hitMarkerZone = eval.zone
                                hitMarkerTimerMs = now + 260L
                                spawnImpactSparks(if (eval.zone == HitZone.HEADSHOT) Color(0xFFFFDE40) else Color.White)
                                if (eval.zone == HitZone.HEADSHOT) {
                                    hapticsEngine.triggerHeadshotDoublePulse(settings.vibrationEnabled, settings.vibrationIntensity)
                                } else {
                                    hapticsEngine.triggerBodyHitTick(settings.vibrationEnabled, settings.vibrationIntensity)
                                }
                                playSfx(if (eval.zone == HitZone.HEADSHOT) "headshot" else "hit")
                                floatingDamages += FloatingDamage(
                                    id = now + 3,
                                    text = if (eval.zone == HitZone.HEADSHOT) "HEADSHOT! -$dmg" else "-$dmg",
                                    color = if (eval.zone == HitZone.HEADSHOT) palette.headshot else palette.hitmarker,
                                    startX = 0.50f,
                                    startY = 0.41f,
                                    createdMs = now,
                                )
                                if (eval.zone == HitZone.HEADSHOT) {
                                    kills += 1
                                    headshots += 1
                                    if (settings.myTeamColor == TeamColor.BLUE) blueScore += 1 else redScore += 1
                                    activeTagCard = TagCardEvent(
                                        attackerCallsign = settings.callsign,
                                        victimCallsign = "TARGET_07",
                                        weaponName = equippedWeapon.displayName,
                                        tagCardTitle = "ARMAX · PROMYTH 74",
                                        isHeadshot = true,
                                    )
                                    killFeed.add(0, "YOU [HEADSHOT] TARGET · ${dmg} DMG")
                                    if (killFeed.size > 3) killFeed.removeAt(killFeed.lastIndex)
                                    triggerElimJuice("TARGET_07", true, "ARMAX TAG CARD · PROMYTH 74")
                                    triggerHighlightClip(if (kills >= 2) "MULTI_KILL_$kills" else "HEADSHOT_KILL")
                                    if (mode == GameMode.FREE_FOR_ALL && kills >= settings.ffaKillTarget) {
                                        finishMatch(true, 1)
                                    }
                                } else if (simTargetEnabled && damageArrows.isEmpty()) {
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
    }

    val friendlyFireActive = damageTick < friendlyFireShieldUntilMs
    val showHitMarker = damageTick < hitMarkerTimerMs

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // 1. LIVE CAMERAX 720p PREVIEW (COMPATIBLE TextureView so Filament 3D weapon TextureView composites cleanly above it)
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        cameraController.bind(
                            lifecycleOwner = lifecycleOwner,
                            previewView = this,
                            onFrame = { imageProxy ->
                                if (stationScanMode && (System.currentTimeMillis() - lastStationScanMs) > 600L) {
                                    val stationJson = runCatching {
                                        val yBuf = imageProxy.planes[0].buffer.duplicate().apply { rewind() }
                                        val data = ByteArray(yBuf.remaining()).also { yBuf.get(it) }
                                        val src = PlanarYUVLuminanceSource(data, imageProxy.width, imageProxy.height, 0, 0, imageProxy.width, imageProxy.height, false)
                                        stationQrReader.decode(BinaryBitmap(HybridBinarizer(src))).text
                                    }.getOrNull().also { runCatching { stationQrReader.reset() } }
                                    if (stationJson != null) {
                                        val st = QrPairingCodec.decodeStationQr(stationJson)
                                        if (st != null) {
                                            lastStationScanMs = System.currentTimeMillis()
                                            val type = runCatching { QrStationType.valueOf(st.station) }.getOrNull()
                                            if (type != null) {
                                                ContextCompat.getMainExecutor(context).execute {
                                                    applyStationTrigger(type, st.id, st.cd)
                                                    stationScanMode = false
                                                }
                                            }
                                        }
                                    }
                                }
                                val nowMs = SystemClock.uptimeMillis()
                                if (nowMs - lastLightingSampleMs >= 500L) {
                                    lastLightingSampleMs = nowMs
                                    runCatching {
                                        val yPlane = imageProxy.planes[0]
                                        val uPlane = imageProxy.planes[1]
                                        val vPlane = imageProxy.planes[2]
                                        val yBuf = yPlane.buffer.duplicate()
                                        val uBuf = uPlane.buffer.duplicate()
                                        val vBuf = vPlane.buffer.duplicate()
                                        val yLen = yBuf.remaining()
                                        var ySum = 0L
                                        var yCnt = 0L
                                        val yStep = (yLen / 64).coerceAtLeast(1)
                                        var yi = 0
                                        while (yi < yLen) {
                                            ySum += (yBuf.get(yi).toInt() and 0xFF)
                                            yCnt++
                                            yi += yStep
                                        }
                                        val uLen = uBuf.remaining()
                                        val vLen = vBuf.remaining()
                                        val uvStep = (minOf(uLen, vLen) / 32).coerceAtLeast(1)
                                        var uSum = 0L
                                        var vSum = 0L
                                        var uvCnt = 0L
                                        var ui = 0
                                        while (ui < uLen && ui < vLen) {
                                            uSum += (uBuf.get(ui).toInt() and 0xFF)
                                            vSum += (vBuf.get(ui).toInt() and 0xFF)
                                            uvCnt++
                                            ui += uvStep
                                        }
                                        val avgY = if (yCnt > 0L) (ySum.toFloat() / yCnt) / 255f else 0.55f
                                        val avgU = if (uvCnt > 0L) (uSum.toFloat() / uvCnt) - 128f else 0f
                                        val avgV = if (uvCnt > 0L) (vSum.toFloat() / uvCnt) - 128f else 0f
                                        // Warm/cool room bulb tint from YUV chroma
                                        val rTint = (1.0f + (avgV / 128f) * 0.28f).coerceIn(0.75f, 1.15f)
                                        val bTint = (1.0f + (avgU / 128f) * 0.28f).coerceIn(0.75f, 1.15f)
                                        val gTint = (1.0f - ((avgU + avgV) / 256f) * 0.08f).coerceIn(0.84f, 1.08f)
                                        fpsWeaponView?.post {
                                            fpsWeaponView?.setEnvironmentalLighting(avgY, rTint, gTint, bTint)
                                        }
                                    }
                                }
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
                        detectTapGestures { permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA)) }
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

        // 1.5 TRUE 3D FIRST-PERSON FILAMENT WEAPON OVERLAY (translucent TextureView, real .glb mesh, 60 FPS spring physics)
        val isDeepOpticalScope = isAds && selectedScope.housing == ScopeHousingStyle.SNIPER_SCOPE
        val deepScopeBlend = if (selectedScope.housing == ScopeHousingStyle.SNIPER_SCOPE) {
            ((weaponAnimState.adsProgress - 0.45f) / 0.35f).coerceIn(0f, 1f)
        } else {
            0f
        }
        val fpReloadProgress = if (isReloading) {
            val dur = equippedWeapon.reloadMs.coerceIn(700L, 2600L).toFloat()
            ((SystemClock.uptimeMillis() - reloadStartMs) / dur).coerceIn(0f, 1f)
        } else {
            0f
        }

        var engine3dError by remember { mutableStateOf<String?>(null) }
        var projectedHudEntities by remember { mutableStateOf<List<com.promyth74.armax.render.ProjectedEntityHud>>(emptyList()) }
        val calibratedHeadingFor3d = ((sensorState.azimuthDeg - settings.calibratedCompassOffsetDeg) + 360f) % 360f
        val customZombieGlb = settings.customModels[com.promyth74.armax.core.CustomModelSlot.ZOMBIE.name]?.filePath
        val customDroneGlb = settings.customModels[com.promyth74.armax.core.CustomModelSlot.DRONE.name]?.filePath

        // Anchor EVERY live AI enemy (Bot Operator, Drone, Zombie), projectile & BR prop in FIXED 3D WORLD SPACE!
        // Turning the phone 90° right swings an enemy at 0° cleanly off the left edge of the screen.
        val liveWorldObjects = remember(mode, worldEnemies, customZombieGlb, customDroneGlb) {
            val enemyNodes = worldEnemies.map { e ->
                val kind = when (e.archetype) {
                    EnemyArchetype.BOT_OPERATOR -> com.promyth74.armax.render.WorldEntityKind.BOT_OPERATOR
                    EnemyArchetype.ZOMBIE, EnemyArchetype.BOSS_ZOMBIE -> com.promyth74.armax.render.WorldEntityKind.ZOMBIE
                    EnemyArchetype.DRONE, EnemyArchetype.BOSS_DRONE -> com.promyth74.armax.render.WorldEntityKind.DRONE
                }
                val headOffset = when (e.archetype) {
                    EnemyArchetype.BOT_OPERATOR -> 1.98f
                    EnemyArchetype.ZOMBIE -> 1.96f
                    EnemyArchetype.BOSS_ZOMBIE -> 2.38f
                    EnemyArchetype.DRONE -> 0.56f
                    EnemyArchetype.BOSS_DRONE -> 0.88f
                }
                com.promyth74.armax.render.RenderWorldObject(
                    id = e.id,
                    kind = kind,
                    worldX = e.worldX,
                    worldY = e.worldY,
                    worldZ = e.worldZ,
                    distanceMeters = e.distanceMeters,
                    headHeightOffset = headOffset,
                    hpFraction = e.hpFraction,
                    isHitFlashing = e.hitFlashTimerSec > 0f,
                    isDefeated = !e.isAlive,
                    isBoss = e.isBoss,
                    customGlbPath = when (kind) {
                        com.promyth74.armax.render.WorldEntityKind.ZOMBIE -> customZombieGlb
                        com.promyth74.armax.render.WorldEntityKind.DRONE -> customDroneGlb
                        else -> null
                    },
                    name = e.name,
                    teamIndex = e.teamIndex,
                    walkPhaseRad = e.walkPhaseRad,
                    isTelegraphing = e.isTelegraphing,
                    isStaggered = e.staggerTimerSec > 0f,
                    deathProgress = (e.deathTimerSec / ArmaxEnemyAiEngine.DEATH_DURATION_SEC).coerceIn(0f, 1f),
                    shieldUp = e.shieldUp,
                )
            }
            if (mode == GameMode.BATTLE_ROYALE) {
                enemyNodes + listOf(
                    com.promyth74.armax.render.RenderWorldObject(
                        id = "br_crate_1",
                        kind = com.promyth74.armax.render.WorldEntityKind.SUPPLY_CRATE,
                        worldX = -7.5f,
                        worldY = -1.10f,
                        worldZ = -8.5f,
                        distanceMeters = 11.3f,
                        headHeightOffset = 0.95f,
                        hpFraction = 1f,
                        name = "AIRDROP",
                    ),
                    com.promyth74.armax.render.RenderWorldObject(
                        id = "br_tower_1",
                        kind = com.promyth74.armax.render.WorldEntityKind.RECALL_TOWER,
                        worldX = 8.2f,
                        worldY = -0.60f,
                        worldZ = 6.5f,
                        distanceMeters = 10.5f,
                        headHeightOffset = 1.65f,
                        hpFraction = 1f,
                        name = "RECALL",
                    ),
                )
            } else {
                enemyNodes
            }
        }
        val liveProjectiles = remember(enemyProjectiles) {
            enemyProjectiles.map { p ->
                com.promyth74.armax.render.RenderEnemyProjectile(
                    id = p.id,
                    x = p.x,
                    y = p.y,
                    z = p.z,
                    isPlasma = p.isPlasma,
                )
            }
        }

        DisposableEffect(lifecycleOwner, fpsWeaponView) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                when (event) {
                    androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> fpsWeaponView?.pause()
                    androidx.lifecycle.Lifecycle.Event.ON_RESUME -> fpsWeaponView?.resume()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        DisposableEffect(Unit) {
            onDispose {
                fpsWeaponView?.release()
                fpsWeaponView = null
            }
        }

        if (!matchEnded) {
            AndroidView(
                factory = { ctx ->
                    com.promyth74.armax.render.ArmaxFpsWeaponView(ctx, showcaseMode = false).also { view ->
                        fpsWeaponView = view
                        view.onError = { err -> view.post { engine3dError = err } }
                        view.onTransformSample = { state, particles ->
                            weaponAnimState = state
                            if (particles.isNotEmpty() || ejectedParticles.isNotEmpty()) {
                                ejectedParticles = particles.toList()
                            }
                        }
                        view.onWorldProjections = { list ->
                            projectedHudEntities = list
                        }
                        view.setWeaponModel(
                            modelAssetPath = equippedWeapon.modelAssetPath,
                            category = equippedWeapon.category,
                            skinPreset = pbrSkin,
                            attachments = attachments,
                        )
                    }
                },
                update = { view ->
                    view.setWeaponModel(
                        modelAssetPath = equippedWeapon.modelAssetPath,
                        category = equippedWeapon.category,
                        skinPreset = pbrSkin,
                        attachments = attachments,
                    )
                    view.isAds = isAds
                    view.hideWeaponInDeepScope = selectedScope.housing == ScopeHousingStyle.SNIPER_SCOPE
                    view.showHoloFrameInAds = selectedScope.housing != ScopeHousingStyle.SNIPER_SCOPE
                    view.isReloading = isReloading
                    view.reloadProgress = fpReloadProgress
                    view.gyroParallaxX = sensorState.parallaxOffsetX
                    view.gyroParallaxY = sensorState.parallaxOffsetY
                    view.ammoFraction = (ammoInMag.toFloat() / equippedWeapon.magazineSize.coerceAtLeast(1)).coerceIn(0f, 1f)
                    // Always keep 3D world enemies & incoming projectiles visible during ADS and 2x-8x sniper scopes!
                    view.setWorldObjects(liveWorldObjects)
                    view.setEnemyProjectiles(liveProjectiles)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = screenShakeX * 1.4f
                        translationY = screenShakeY * 1.4f
                    },
            )
        }

        // Production screens never display giant red blocking error banners; optional debug pill only if enabled
        if (settings.showDebugHudOverlay) {
            engine3dError?.let { err ->
                Text(
                    text = err,
                    color = Color(0xFFFFD54F),
                    fontFamily = ArmaxFonts.HudChakra,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 112.dp)
                        .clip(ChamferedTacticalShape(3.dp))
                        .background(Color(0x99090907))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        // 2. CUSTOM CANVAS AR OVERLAY: Hitboxes, Tapered Tracers, Sparks, Muzzle Flash, Optics, Hit-Markers, Heartbeat Vignette & Kill Flash
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = screenShakeX
                    translationY = screenShakeY
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                },
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val adsT = weaponAnimState.adsProgress
            val barrelX = w * (0.76f + (0.50f - 0.76f) * adsT)
            val barrelY = h * (0.74f + (0.56f - 0.74f) * adsT)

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
                b.limbSegments.forEach { (a, bb) ->
                    drawLine(
                        color = palette.diamondCyan.copy(alpha = 0.45f),
                        start = Offset(a.x * w, a.y * h),
                        end = Offset(bb.x * w, bb.y * h),
                        strokeWidth = 3f,
                    )
                }
            }

            // Tapered glowing tracer streaks (neon plasma for Kenney Blasters, golden-orange ballistic for realistic guns)
            activeBeams.forEach { beam ->
                val age = ((damageTick - beam.createdMs) / 150f).coerceIn(0f, 1f)
                val alpha = (1f - age).coerceIn(0f, 1f)
                val ex = beam.endX * w
                val ey = beam.endY * h
                val dx = ex - barrelX
                val dy = ey - barrelY
                val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
                val nx = -dy / len
                val ny = dx / len
                val tailHalfW = (1f - age) * 6.5f + 1.5f
                val tipHalfW = 1.2f
                val tapered = Path().apply {
                    moveTo(barrelX + nx * tailHalfW, barrelY + ny * tailHalfW)
                    lineTo(ex + nx * tipHalfW, ey + ny * tipHalfW)
                    lineTo(ex - nx * tipHalfW, ey - ny * tipHalfW)
                    lineTo(barrelX - nx * tailHalfW, barrelY - ny * tailHalfW)
                    close()
                }
                drawPath(
                    path = tapered,
                    brush = Brush.linearGradient(
                        colors = listOf(beam.color.copy(alpha = alpha * 0.25f), beam.color.copy(alpha = alpha * 0.95f), Color.White.copy(alpha = alpha)),
                        start = Offset(barrelX, barrelY),
                        end = Offset(ex, ey),
                    ),
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(barrelX, barrelY),
                    end = Offset(ex, ey),
                    strokeWidth = 2.0f,
                )
            }

            // Dynamic muzzle flash burst synchronized with the 45ms Filament muzzle POINT light
            val flashAlpha = maxOf(muzzleFlashAlpha, weaponAnimState.muzzleLightIntensity)
            if (flashAlpha > 0.06f && deepScopeBlend < 0.7f) {
                val isPlasma = equippedWeapon.category.equals("BLASTER", ignoreCase = true)
                val flashCol = if (isPlasma) Color(pbrSkin.beamColorHex) else Color(0xFFFFA830)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color.White.copy(alpha = flashAlpha),
                            flashCol.copy(alpha = flashAlpha * 0.78f),
                            Color.Transparent,
                        ),
                        center = Offset(barrelX, barrelY),
                        radius = if (isAds) 62f else 92f,
                    ),
                    center = Offset(barrelX, barrelY),
                    radius = if (isAds) 62f else 92f,
                )
            }

            // Ejecting brass shell casings / glowing plasma sparks flying right
            ejectedParticles.forEach { p ->
                val pAlpha = (1f - (p.life / p.maxLife)).coerceIn(0f, 1f)
                val px = p.x * w
                val py = p.y * h
                rotate(degrees = p.rotationDeg, pivot = Offset(px, py)) {
                    if (p.isPlasma) {
                        drawCircle(
                            color = Color(pbrSkin.beamColorHex).copy(alpha = pAlpha),
                            radius = 5.5f,
                            center = Offset(px, py),
                        )
                    } else {
                        drawRect(
                            color = Color(0xFFFFC955).copy(alpha = pAlpha),
                            topLeft = Offset(px - 6f, py - 2.5f),
                            size = Size(12f, 5f),
                        )
                    }
                }
            }

            // Light Wars AR + BGMI Dual-Style Scope Optics
            val scopeKickY = weaponAnimState.scopeKickY
            val reticleX = cx + sensorState.parallaxOffsetX + swayX
            val reticleY = cy + sensorState.parallaxOffsetY + swayY + scopeKickY

            if (adsT > 0.15f) {
                when (selectedScope.housing) {
                    ScopeHousingStyle.SNIPER_SCOPE -> {
                        // 2x / 3x / 4x / 6x / 8x BGMI Optical Lens with smooth cross-fade + dark outer vignette + specular arc + vertical recoil kick
                        val lensAlpha = deepScopeBlend.coerceIn(0f, 1f)
                        if (lensAlpha > 0.02f) {
                            val scopeR = minOf(w, h) * 0.44f
                            // Dark outer peripheral vignette mask
                            drawRect(color = Color.Black.copy(alpha = 0.90f * lensAlpha))
                            drawCircle(
                                color = Color.Transparent,
                                radius = scopeR,
                                center = Offset(cx, cy + scopeKickY * 0.4f),
                                blendMode = BlendMode.Clear,
                            )
                            // Beveled metal lens rim + curved glass specular reflection arc
                            drawCircle(
                                color = Color(0xFF1F2633).copy(alpha = lensAlpha),
                                radius = scopeR + 6f,
                                center = Offset(cx, cy + scopeKickY * 0.4f),
                                style = Stroke(14f),
                            )
                            drawCircle(
                                color = palette.secondaryAccent.copy(alpha = 0.45f * lensAlpha),
                                radius = scopeR - 3f,
                                center = Offset(cx, cy + scopeKickY * 0.4f),
                                style = Stroke(1.8f),
                            )
                            drawArc(
                                color = Color.White.copy(alpha = 0.16f * lensAlpha),
                                startAngle = 205f,
                                sweepAngle = 62f,
                                useCenter = false,
                                topLeft = Offset(cx - scopeR * 0.86f, cy + scopeKickY * 0.4f - scopeR * 0.86f),
                                size = Size(scopeR * 1.72f, scopeR * 1.72f),
                                style = Stroke(6f),
                            )

                            // Etched mil-dot rangefinder lines & elevation ticks shifted by gyro parallax + breathing sway + recoil kick
                            drawLine(Color.Black.copy(alpha = 0.82f * lensAlpha), Offset(cx - scopeR, reticleY), Offset(cx + scopeR, reticleY), 1.8f)
                            drawLine(Color.Black.copy(alpha = 0.82f * lensAlpha), Offset(reticleX, cy - scopeR), Offset(reticleX, cy + scopeR), 1.8f)
                            for (tick in -5..5) {
                                if (tick == 0) continue
                                val offset = tick * 26f
                                drawCircle(palette.crosshair.copy(alpha = lensAlpha), 2.5f, Offset(reticleX + offset, reticleY))
                                drawLine(
                                    palette.crosshair.copy(alpha = lensAlpha),
                                    Offset(reticleX - (if (tick % 2 == 0) 9f else 5f), reticleY + offset),
                                    Offset(reticleX + (if (tick % 2 == 0) 9f else 5f), reticleY + offset),
                                    1.6f,
                                )
                            }
                            drawCircle(palette.primaryAccent.copy(alpha = lensAlpha), 4.5f, Offset(reticleX, reticleY))
                        }
                    }

                    ScopeHousingStyle.RED_DOT_HOLO, ScopeHousingStyle.TACTICAL_MID, ScopeHousingStyle.IRON -> {
                        // Light Wars AR 1x / 1.25x Holo Optic: keeps 3D gun/housing visible + glowing gyro-parallax hologram + translucent glass + ammo arc
                        val holoAlpha = adsT.coerceIn(0f, 1f)
                        val lensR = if (selectedScope == ScopeZoomTier.IRON_1X) 68f else 98f
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(
                                    Color(0xFF00F5D4).copy(alpha = 0.08f * holoAlpha),
                                    Color(0xFF0D2535).copy(alpha = 0.14f * holoAlpha),
                                ),
                                center = Offset(cx, cy),
                                radius = lensR,
                            ),
                            center = Offset(cx, cy),
                            radius = lensR,
                        )
                        drawCircle(
                            color = Color(pbrSkin.beamColorHex).copy(alpha = 0.42f * holoAlpha),
                            radius = lensR,
                            center = Offset(cx, cy),
                            style = Stroke(2.2f),
                        )
                        // Curved glowing ammo arc right beside the optic
                        val ammoFrac = (ammoInMag.toFloat() / equippedWeapon.magazineSize.coerceAtLeast(1)).coerceIn(0f, 1f)
                        drawArc(
                            color = Color.Black.copy(alpha = 0.35f * holoAlpha),
                            startAngle = -50f,
                            sweepAngle = 100f,
                            useCenter = false,
                            topLeft = Offset(cx - lensR - 14f, cy - lensR - 14f),
                            size = Size((lensR + 14f) * 2f, (lensR + 14f) * 2f),
                            style = Stroke(5f),
                        )
                        drawArc(
                            color = (if (ammoFrac < 0.25f) palette.primaryAccent else Color(0xFF00F5D4)).copy(alpha = 0.88f * holoAlpha),
                            startAngle = 50f - (100f * ammoFrac),
                            sweepAngle = 100f * ammoFrac,
                            useCenter = false,
                            topLeft = Offset(cx - lensR - 14f, cy - lensR - 14f),
                            size = Size((lensR + 14f) * 2f, (lensR + 14f) * 2f),
                            style = Stroke(5f),
                        )
                        // Side range ticks
                        for (t in listOf(-1, 1)) {
                            drawLine(
                                Color(pbrSkin.beamColorHex).copy(alpha = 0.5f * holoAlpha),
                                Offset(cx + t * (lensR - 16f), cy),
                                Offset(cx + t * (lensR - 4f), cy),
                                1.8f,
                            )
                        }
                        // Gyro-driven parallax floating hologram reticle
                        val holoColor = if (selectedScope == ScopeZoomTier.IRON_1X) palette.crosshair else Color(0xFF00F5D4)
                        drawCircle(holoColor.copy(alpha = 0.88f * holoAlpha), radius = 15f, center = Offset(reticleX, reticleY), style = Stroke(2.2f))
                        drawCircle(palette.primaryAccent.copy(alpha = holoAlpha), radius = 3.8f, center = Offset(reticleX, reticleY))
                        drawLine(holoColor.copy(alpha = holoAlpha), Offset(reticleX - 28f, reticleY), Offset(reticleX - 11f, reticleY), 2.2f)
                        drawLine(holoColor.copy(alpha = holoAlpha), Offset(reticleX + 11f, reticleY), Offset(reticleX + 28f, reticleY), 2.2f)
                        drawLine(holoColor.copy(alpha = holoAlpha), Offset(reticleX, reticleY - 28f), Offset(reticleX, reticleY - 11f), 2.2f)
                        drawLine(holoColor.copy(alpha = holoAlpha), Offset(reticleX, reticleY + 11f), Offset(reticleX, reticleY + 28f), 2.2f)
                    }
                }
            }

            // Dynamic hipfire / fire-to-scope bloom crosshair (tightens smoothly into the optic)
            if (adsT < 0.72f) {
                val hipAlpha = ((1f - adsT / 0.72f) * palette.hudOpacity).coerceIn(0f, 1f)
                val gap = (10f + recoilBloom * 14f) * (1f - adsT * 0.55f)
                val arm = 12f
                val col = palette.crosshair.copy(alpha = hipAlpha)
                drawLine(col, Offset(cx - gap - arm, cy), Offset(cx - gap, cy), 2.5f)
                drawLine(col, Offset(cx + gap, cy), Offset(cx + gap + arm, cy), 2.5f)
                drawLine(col, Offset(cx, cy - gap - arm), Offset(cx, cy - gap), 2.5f)
                drawLine(col, Offset(cx, cy + gap), Offset(cx, cy + gap + arm), 2.5f)
                drawCircle(col, 2.2f, Offset(cx, cy))
            }

            // Impact Spark Bursts
            impactSparks.forEach { sp ->
                val age = ((damageTick - sp.createdMs) / 280f).coerceIn(0f, 1f)
                val alpha = (1f - age).coerceIn(0f, 1f)
                val sx = cx + sp.dx * age
                val sy = cy + sp.dy * age
                val tailX = cx + sp.dx * (age * 0.55f)
                val tailY = cy + sp.dy * (age * 0.55f)
                drawLine(sp.color.copy(alpha = alpha), Offset(tailX, tailY), Offset(sx, sy), strokeWidth = (1f - age) * 3.8f + 1f)
                drawCircle(Color.White.copy(alpha = alpha), radius = (1f - age) * 3.2f + 0.8f, center = Offset(sx, sy))
            }

            // Animated Hit-Confirm X-Marker (Body: expanding crisp white; Headshot: crimson/gold double-ring X)
            if (showHitMarker) {
                val hmAge = (1f - ((hitMarkerTimerMs - damageTick) / 260f).coerceIn(0f, 1f))
                val expand = 1f + hmAge * 0.45f
                val isHs = hitMarkerZone == HitZone.HEADSHOT
                val hmColor = if (isHs) Color(0xFFFFDE40) else Color.White
                val d = 14f * expand
                val g = 5.5f * expand
                if (isHs) {
                    drawCircle(Color(0xFFE53935).copy(alpha = (1f - hmAge) * 0.92f), radius = 22f * expand, center = Offset(cx, cy), style = Stroke(3.2f))
                    drawCircle(Color(0xFFFFDE40).copy(alpha = (1f - hmAge) * 0.90f), radius = 15f * expand, center = Offset(cx, cy), style = Stroke(2.2f))
                }
                drawLine(hmColor, Offset(cx - d, cy - d), Offset(cx - g, cy - g), if (isHs) 4.2f else 3.4f)
                drawLine(hmColor, Offset(cx + d, cy - d), Offset(cx + g, cy - g), if (isHs) 4.2f else 3.4f)
                drawLine(hmColor, Offset(cx - d, cy + d), Offset(cx - g, cy + g), if (isHs) 4.2f else 3.4f)
                drawLine(hmColor, Offset(cx + d, cy + d), Offset(cx + g, cy + g), if (isHs) 4.2f else 3.4f)
            }

            // Sharp Directional Damage Blood/Plasma Arcs on screen edge facing attacker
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
                        drawPath(path, color = Color(0xFFE53935).copy(alpha = alpha * 0.92f))
                        drawArc(
                            color = Color(0xFFE53935).copy(alpha = alpha * 0.72f),
                            startAngle = -118f,
                            sweepAngle = 56f,
                            useCenter = false,
                            topLeft = Offset(cx - minOf(w, h) * 0.44f, cy - minOf(w, h) * 0.44f),
                            size = Size(minOf(w, h) * 0.88f, minOf(w, h) * 0.88f),
                            style = Stroke(width = 16f * alpha + 4f),
                        )
                    }
                }
            }

            // Horror-Style Low-HP (<25%) / DBNO Dark Crimson Vignette synced to ArmaxEmotionalAudioDirector heartbeat!
            val lowHpDanger = (vitals.hp <= 25 || vitals.isDbno) && !matchEnded
            if (lowHpDanger || heartbeatVignetteAlpha > 0.03f) {
                val baseDark = if (lowHpDanger) 0.28f else 0f
                val vigAlpha = (baseDark + heartbeatVignetteAlpha * 0.56f).coerceIn(0f, 0.78f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0xFF4A0008).copy(alpha = vigAlpha * 0.65f), Color(0xFFE53935).copy(alpha = vigAlpha)),
                        center = Offset(cx, cy),
                        radius = maxOf(w, h) * 0.62f,
                    ),
                )
            }

            // Brief 120ms Elimination Edge Flash (crimson/gold burst on kill)
            if (damageTick < elimFlashUntilMs) {
                val flashT = ((elimFlashUntilMs - damageTick) / 120f).coerceIn(0f, 1f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0xFFFFDE40).copy(alpha = flashT * 0.22f), Color(0xFFE53935).copy(alpha = flashT * 0.42f)),
                        center = Offset(cx, cy),
                        radius = maxOf(w, h) * 0.58f,
                    ),
                )
            }
        }

        // Optical Sniper Live Distance / Elevation Readout chip when zoomed into 2x-8x lens
        if (isDeepOpticalScope && deepScopeBlend > 0.35f) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 112.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.dp, palette.secondaryAccent.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val distText = activeBounds?.let { "${"%.1f".format(it.estimatedDistanceMeters)}m" } ?: "—m"
                Text(text = "${selectedScope.label} OPTIC", color = palette.secondaryAccent, fontSize = 8.sp, fontWeight = FontWeight.Black)
                Text(text = "RNG $distText", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Text(text = "ELEV ${"%.0f".format(sensorState.parallaxOffsetY * -1f)}′", color = palette.tokenGreen, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 3. FLOATING 2.5D DAMAGE NUMBERS (bold Teko-Bold on HEADSHOT!)
        floatingDamages.forEach { fd ->
            val age = ((damageTick - fd.createdMs) / 950f).coerceIn(0f, 1f)
            val isHsText = fd.text.contains("HEADSHOT")
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(x = 0, y = (-40 - age * 92).roundToInt()) }
                    .graphicsLayer {
                        alpha = (1f - age).coerceIn(0f, 1f)
                        val pop = if (isHsText && age < 0.18f) 1.25f - age else 1f
                        scaleX = pop
                        scaleY = pop
                    },
            ) {
                Text(
                    text = fd.text,
                    color = if (isHsText) Color(0xFFFFDE40) else fd.color,
                    fontFamily = if (isHsText) ArmaxFonts.DisplayTeko else ArmaxFonts.HudChakra,
                    fontSize = if (isHsText) 26.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (isHsText) 1.2.sp else 0.sp,
                )
            }
        }

        // 3.5 ANGLED TOP-CENTER KILL BANNER (Skull icon + Weapon name + Light Wars AR Tag Card)
        AnimatedVisibility(
            visible = activeKillBanner != null && !matchEnded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 58.dp),
        ) {
            activeKillBanner?.let { kb ->
                Row(
                    modifier = Modifier
                        .clip(ChamferedTacticalShape(8.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE6090907),
                                    if (kb.isHeadshot) Color(0xE64A0A0E) else Color(0xE61F1909),
                                    Color(0xE6090907),
                                ),
                            ),
                        )
                        .border(
                            1.5.dp,
                            if (kb.isHeadshot) Color(0xFFFFDE40) else BgmiColors.BattlegroundGold,
                            ChamferedTacticalShape(8.dp),
                        )
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Crisp vector skull icon
                    Canvas(modifier = Modifier.size(22.dp)) {
                        val skullCol = if (kb.isHeadshot) Color(0xFFFFDE40) else Color.White
                        drawCircle(skullCol, radius = size.minDimension * 0.36f, center = Offset(size.width * 0.5f, size.height * 0.40f))
                        drawRect(skullCol, topLeft = Offset(size.width * 0.30f, size.height * 0.56f), size = Size(size.width * 0.40f, size.height * 0.28f))
                        drawCircle(Color(0xFF090907), radius = size.minDimension * 0.09f, center = Offset(size.width * 0.37f, size.height * 0.40f))
                        drawCircle(Color(0xFF090907), radius = size.minDimension * 0.09f, center = Offset(size.width * 0.63f, size.height * 0.40f))
                    }
                    Column {
                        Text(
                            text = if (kb.isHeadshot) "HEADSHOT ELIMINATION · ${kb.victimName}" else "ELIMINATED · ${kb.victimName}",
                            color = if (kb.isHeadshot) Color(0xFFFFDE40) else Color.White,
                            fontFamily = ArmaxFonts.DisplayTeko,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = "${kb.weaponName}  •  ${kb.tagSubtitle}",
                            color = BgmiColors.TextSecondary,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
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

        // 4.5 WORLD-PROJECTED OVERHEAD HP BARS + 360° ORBITING BEHIND / LEFT / RIGHT THREAT ARROWS
        val calibratedHeading = calibratedHeadingFor3d
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val vwDp = maxWidth
            val vhDp = maxHeight
            projectedHudEntities.forEach { ent ->
                val tint = Color(ent.kind.colorHex)
                val isCombatEnemy = ent.kind == com.promyth74.armax.render.WorldEntityKind.BOT_OPERATOR ||
                    ent.kind == com.promyth74.armax.render.WorldEntityKind.DRONE ||
                    ent.kind == com.promyth74.armax.render.WorldEntityKind.ZOMBIE
                if (ent.visible) {
                    val barX = (vwDp * ent.screenX.coerceIn(0.05f, 0.95f)) - 34.dp
                    val barY = (vhDp * ent.screenY.coerceIn(0.10f, 0.88f)) - 30.dp
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = barX, y = barY),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val labelText = when {
                            ent.name.isNotBlank() && ent.isBoss -> "★ ${ent.name} · ${ent.distanceMeters.toInt()}m"
                            ent.name.isNotBlank() -> "${ent.name} · ${ent.distanceMeters.toInt()}m"
                            ent.isBoss -> "BOSS · ${ent.distanceMeters.toInt()}m"
                            else -> "${ent.distanceMeters.toInt()}m"
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (ent.isTelegraphing) {
                                Text(
                                    text = "!",
                                    color = Color.White,
                                    fontFamily = ArmaxFonts.HudChakra,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .clip(ChamferedTacticalShape(2.dp))
                                        .background(Color(0xFFE53935))
                                        .padding(horizontal = 3.dp, vertical = 0.5.dp),
                                )
                            }
                            Text(
                                text = labelText,
                                color = when {
                                    ent.isTelegraphing -> Color(0xFFFF8A80)
                                    ent.isBoss -> BgmiColors.GoldHighlight
                                    else -> BgmiColors.TextPrimary
                                },
                                fontFamily = ArmaxFonts.HudChakra,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(ChamferedTacticalShape(2.dp))
                                    .background(BgmiColors.Obsidian.copy(alpha = 0.72f))
                                    .border(
                                        0.6.dp,
                                        if (ent.isTelegraphing) Color(0xFFFF5252) else Color.Transparent,
                                        ChamferedTacticalShape(2.dp),
                                    )
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                        if (isCombatEnemy) {
                            Box(
                                modifier = Modifier
                                    .width(52.dp)
                                    .height(4.5.dp)
                                    .background(Color.Black.copy(alpha = 0.78f))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.42f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(52.dp * ent.hpFraction.coerceIn(0f, 1f))
                                        .height(4.5.dp)
                                        .background(if (ent.hpFraction < 0.35f || ent.isTelegraphing) Color(0xFFE53935) else tint),
                                )
                            }
                        }
                    }
                } else if (isCombatEnemy) {
                    // 360° off-screen threat arrow bubble pointing back toward anchored enemy
                    val az = ent.relativeAzimuthDeg
                    val rad = Math.toRadians(az.toDouble())
                    val ringX = (0.5f + (sin(rad) * 0.42f).toFloat()).coerceIn(0.08f, 0.92f)
                    val ringY = (0.5f - (cos(rad) * 0.34f).toFloat()).coerceIn(0.18f, 0.80f)
                    val badgeLabel = when {
                        ent.isBehind || kotlin.math.abs(az) >= 120f -> if (ent.isTelegraphing) "! BEHIND" else "BEHIND"
                        az < 0f -> "◀ ${ent.distanceMeters.toInt()}m"
                        else -> "${ent.distanceMeters.toInt()}m ▶"
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (vwDp * ringX) - 26.dp, y = (vhDp * ringY) - 10.dp)
                            .clip(ChamferedTacticalShape(3.dp))
                            .background(if (ent.isTelegraphing) Color(0xE68E0000) else Color(0xD94A0008))
                            .border(1.dp, if (ent.isBoss) BgmiColors.GoldHighlight else Color(0xFFFF5252), ChamferedTacticalShape(3.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = badgeLabel,
                            color = Color.White,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        // 4.6 TOP COMPASS BAR (BGMI fading ribbon + N/E/S/W + degree ticks + GPS RADAR fallback)
        TopCompassBar(
            headingDeg = calibratedHeading,
            gpsMode = if (settings.gpsRadarEnabled) gpsFix.mode else com.promyth74.armax.radar.GpsRadarMode.INDOOR_COMPASS_ONLY,
            blips = radarBlips,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 6.dp),
        )

        // 4.7 QUICK-CHAT PING BANNER
        AnimatedVisibility(
            visible = activePingBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 48.dp),
        ) {
            Text(
                text = activePingBanner.orEmpty(),
                color = BgmiColors.Obsidian,
                fontFamily = ArmaxFonts.HudChakra,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(ChamferedTacticalShape(4.dp))
                    .background(BgmiColors.GoldCtaGradient)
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
                    .displayCutoutPadding()
                    .padding(top = 42.dp, end = 14.dp),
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

        // 5. TOP HUD BAR: Exit, Mode Status / Timer / BR Zone / Wave, Kill Feed, UAV & optional Debug Controls
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .displayCutoutPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(4.dp))
                            .background(BgmiColors.Obsidian.copy(alpha = 0.62f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), ChamferedTacticalShape(4.dp))
                            .clickable(onClick = onExitToLobby)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Close, "Exit", tint = BgmiColors.TextPrimary, modifier = Modifier.size(13.dp))
                        Text(
                            text = "LOBBY",
                            color = BgmiColors.TextPrimary,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Text(
                        text = when (mode) {
                            GameMode.FREE_FOR_ALL -> "FFA $kills/${settings.ffaKillTarget} · ${matchSecondsLeft / 60}:${"%02d".format(matchSecondsLeft % 60)}"
                            GameMode.LAN_TDM -> "TDM R:$redScore — B:$blueScore · ${matchSecondsLeft / 60}:${"%02d".format(matchSecondsLeft % 60)}"
                            GameMode.BATTLE_ROYALE -> "BR Z${brZone.phase} · ${if (brZone.timerOnlyMode) "TIMER" else "${brZone.radiusMeters.toInt()}m"} · ${brZone.warningSecondsLeft}s"
                            GameMode.SOLO_DRONES -> {
                                val boss = worldEnemies.firstOrNull { it.isBoss && it.isAlive }
                                if (boss != null) "BOSS W$currentWave · ${boss.name} (${boss.hp}HP)"
                                else "DRONE W$currentWave · ${worldEnemies.count { it.isAlive }} LEFT"
                            }
                            GameMode.ZOMBIE_WAVE -> "ZOMBIE W$currentWave · ${worldEnemies.count { it.isAlive }} LEFT"
                            GameMode.PRIVATE_QR -> "LAN ${mode.shortLabel} · $kills KILLS"
                        },
                        color = BgmiColors.GoldHighlight,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(4.dp))
                            .background(BgmiColors.Obsidian.copy(alpha = 0.68f))
                            .border(1.dp, BgmiColors.BattlegroundGold.copy(alpha = 0.65f), ChamferedTacticalShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "END",
                        color = BgmiColors.Obsidian,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(4.dp))
                            .background(BgmiColors.GoldCtaGradient)
                            .clickable {
                                val won = when (mode) {
                                    GameMode.LAN_TDM -> redScore >= blueScore
                                    else -> kills >= 1 || currentWave > 1
                                }
                                finishMatch(won, if (won) 1 else 2)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                // Debug telemetry hidden by default for a clean BGMI combat HUD
                if (settings.showDebugHudOverlay) {
                    Text(
                        text = "${arCoreStatus.label} · ${thermalState.label}",
                        color = BgmiColors.RareBlue,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(3.dp))
                            .background(BgmiColors.Obsidian.copy(alpha = 0.68f))
                            .border(1.dp, BgmiColors.RareBlue.copy(alpha = 0.45f), ChamferedTacticalShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                // BGMI-style translucent Kill Feed (gold highlight for player's eliminations)
                killFeed.forEach { entry ->
                    val isMyKill = entry.startsWith("YOU")
                    Row(
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(3.dp))
                            .background(BgmiColors.Obsidian.copy(alpha = 0.68f))
                            .border(
                                1.dp,
                                if (isMyKill) BgmiColors.BattlegroundGold.copy(alpha = 0.85f)
                                else Color.White.copy(alpha = 0.18f),
                                ChamferedTacticalShape(3.dp),
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(3.dp, 10.dp)
                                .background(if (isMyKill) BgmiColors.GoldHighlight else BgmiColors.MythicCrimson),
                        )
                        Text(
                            text = entry,
                            color = if (isMyKill) BgmiColors.GoldHighlight else BgmiColors.TextPrimary,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // Right top: QR Station Scan, Zone, UAV Toggle, Range & optional Debug Sim Target
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (stationScanMode) "SCANNING..." else "QR SCAN",
                    color = if (stationScanMode) BgmiColors.Obsidian else BgmiColors.GoldHighlight,
                    fontFamily = ArmaxFonts.HudChakra,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(ChamferedTacticalShape(4.dp))
                        .background(if (stationScanMode) BgmiColors.BattlegroundGold else BgmiColors.Obsidian.copy(alpha = 0.62f))
                        .border(1.dp, BgmiColors.BattlegroundGold.copy(alpha = 0.72f), ChamferedTacticalShape(4.dp))
                        .clickable { stationScanMode = !stationScanMode }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                )
                if (mode == GameMode.BATTLE_ROYALE) {
                    Text(
                        text = if (simulatedOutsideZone) "ZONE: OUT" else "ZONE: IN",
                        color = if (simulatedOutsideZone) BgmiColors.MythicCrimson else BgmiColors.TextPrimary,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(4.dp))
                            .background(BgmiColors.Obsidian.copy(alpha = 0.62f))
                            .border(
                                1.dp,
                                if (simulatedOutsideZone) BgmiColors.MythicCrimson else Color.White.copy(alpha = 0.3f),
                                ChamferedTacticalShape(4.dp),
                            )
                            .clickable { simulatedOutsideZone = !simulatedOutsideZone }
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = if (showMiniRadar) "UAV ON" else "UAV OFF",
                    color = if (showMiniRadar) BgmiColors.TextPrimary else BgmiColors.TextSecondary,
                    fontFamily = ArmaxFonts.HudChakra,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(ChamferedTacticalShape(4.dp))
                        .background(BgmiColors.Obsidian.copy(alpha = 0.62f))
                        .border(
                            1.dp,
                            if (showMiniRadar) BgmiColors.BattlegroundGold.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.22f),
                            ChamferedTacticalShape(4.dp),
                        )
                        .clickable { showMiniRadar = !showMiniRadar }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                )
                activeBounds?.let { b ->
                    Text(
                        text = "RNG ${"%.1f".format(b.estimatedDistanceMeters)}m",
                        color = BgmiColors.GoldHighlight,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(4.dp))
                            .background(BgmiColors.Obsidian.copy(alpha = 0.65f))
                            .border(1.dp, BgmiColors.BattlegroundGold.copy(alpha = 0.55f), ChamferedTacticalShape(4.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
                if (settings.showDebugHudOverlay) {
                    Text(
                        text = if (simTargetEnabled) "SIM: ${simTargetTeam.label}" else "SIM",
                        color = if (simTargetEnabled) Color(simTargetTeam.colorHex) else BgmiColors.TextSecondary,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(4.dp))
                            .background(BgmiColors.Obsidian.copy(alpha = 0.62f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), ChamferedTacticalShape(4.dp))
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
        }

        // 5.2 BR Blue-Zone Pulsing Edge Border when outside safe circle
        if (mode == GameMode.BATTLE_ROYALE && simulatedOutsideZone && !matchEnded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(8.dp, Color(0xFF2979FF).copy(alpha = 0.55f)),
            )
        }

        // 5.3 "Play Safe — Watch Your Surroundings" reminder banner at every match start
        AnimatedVisibility(
            visible = showSafetyBanner && !matchEnded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp),
        ) {
            SafetyBoundaryBanner(
                radiusMeters = if (mode == GameMode.BATTLE_ROYALE) settings.brArenaRadiusMeters else settings.safeRadiusMeters,
                onDismiss = { showSafetyBanner = false },
            )
        }

        // 5.4 Light Wars AR Tag Card Flash on elimination
        AnimatedVisibility(
            visible = activeTagCard != null && !matchEnded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp),
        ) {
            activeTagCard?.let { TagCardFlashOverlay(event = it) }
        }

        // 5.5 Active Healing Cast Bar & Recall Channel Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 102.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            activeHealCast?.let { cast ->
                HealingCastBar(
                    cast = cast,
                    onCancel = {
                        activeHealCast = null
                        activePingBanner = "Healing cancelled."
                    },
                )
            }
            if (recallChannelMs > 0L) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.85f))
                        .border(1.dp, palette.diamondCyan, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "RECALL CHANNEL: ${"%.1f".format(recallChannelMs / 1000f)}s...",
                        color = palette.diamondCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
            activeLootDrop?.let { loot ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.82f))
                        .border(1.dp, Color(loot.colorHex), RoundedCornerShape(4.dp))
                        .clickable { activeLootDrop = null }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(text = "LOOT: ${loot.name} (T${loot.tier})", color = Color(loot.colorHex), fontSize = 9.sp, fontWeight = FontWeight.Black)
                    Text(text = "OK", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 5.6 Consumables & Healing Wheel
        if (showHealWheel && !matchEnded) {
            ConsumablesWheelOverlay(
                onSelect = { item ->
                    if (!vitals.isDbno && !vitals.isEliminated) {
                        activeHealCast = HealingCastState(item = item, remainingMs = item.castMs)
                    }
                },
                onDismiss = { showHealWheel = false },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // 6. BOTTOM CONTROLS: BGMI Vitals Bar, Expandable Scope Pill, Ammo, and Frosted Vector Action Rings
        val liveAmmoFrac = (ammoInMag.toFloat() / equippedWeapon.magazineSize.coerceAtLeast(1)).coerceIn(0f, 1f)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .displayCutoutPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            // Left: BGMI Segmented Vitals (Boost/HP/Vest) + Expandable Scope Switcher + Weapon/Ammo Strip
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BgmiVitalsBar(
                        hp = vitals.hp,
                        shield = vitals.shield,
                        boost = vitals.boost,
                    )
                    if (squadMode != SquadSizeMode.SOLO && vitals.isEliminated && !vitals.recallUsedThisMatch) {
                        Text(
                            text = "RECALL 10s",
                            color = BgmiColors.Obsidian,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(ChamferedTacticalShape(4.dp))
                                .background(BgmiColors.RareBlue)
                                .clickable { recallChannelMs = CombatRules.RECALL_CHANNEL_MS }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    } else if (settings.showDebugHudOverlay && squadMode != SquadSizeMode.SOLO && !vitals.isDbno && !vitals.isEliminated) {
                        Text(
                            text = "TEST KNOCK",
                            color = BgmiColors.TextSecondary,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(ChamferedTacticalShape(3.dp))
                                .background(BgmiColors.Obsidian.copy(alpha = 0.65f))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), ChamferedTacticalShape(3.dp))
                                .clickable {
                                    vitals = CombatRules.applyDamage(vitals, 200, System.currentTimeMillis(), hitStunEnabled = false, supportsDbno = true)
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // BGMI Weapon & Bold Chakra Petch Ammo Pill
                    Row(
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(4.dp))
                            .background(BgmiColors.Obsidian.copy(alpha = 0.62f))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), ChamferedTacticalShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = equippedWeapon.displayName.uppercase(),
                            color = BgmiColors.GoldHighlight,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (isReloading) {
                            Text(
                                text = "RELOADING...",
                                color = BgmiColors.BattlegroundGold,
                                fontFamily = ArmaxFonts.HudChakra,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "$ammoInMag",
                                    color = if (ammoInMag <= 5) BgmiColors.MythicCrimson else BgmiColors.TextPrimary,
                                    fontFamily = ArmaxFonts.HudChakra,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = "/ $reserveAmmo",
                                    color = BgmiColors.TextSecondary,
                                    fontFamily = ArmaxFonts.HudChakra,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    // Compact BGMI-style expandable Scope Switcher pill
                    BgmiExpandableScopePill(
                        selectedScope = selectedScope,
                        expanded = scopePickerExpanded,
                        onToggleExpanded = { scopePickerExpanded = !scopePickerExpanded },
                        onSelectScope = { tier ->
                            selectedScope = tier
                            isAds = tier != ScopeZoomTier.IRON_1X
                            poseHelper.notifyCombatBoost()
                            playSfx("scope")
                        },
                    )
                }
            }

            // Right: Frosted Tactical Circular Vector Controls + BGMI Radial-Ammo Fire Trigger
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.Bottom) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (mode == GameMode.BATTLE_ROYALE) {
                            BgmiTacticalIconButton(
                                icon = BgmiHudIconType.LOOT,
                                size = 40.dp,
                                label = "LOOT",
                                onClick = {
                                    val drop = BrLootCatalog.rollGroundDrop()
                                    activeLootDrop = drop
                                    if (drop.shieldBonus > 0) vitals = vitals.copy(shield = (vitals.shield + drop.shieldBonus).coerceAtMost(100))
                                    playSfx("hit")
                                },
                            )
                        }
                        BgmiTacticalIconButton(
                            icon = BgmiHudIconType.HEAL,
                            active = showHealWheel,
                            size = 42.dp,
                            onClick = { showHealWheel = !showHealWheel },
                        )
                        BgmiTacticalIconButton(
                            icon = BgmiHudIconType.CHAT,
                            active = showQuickChat,
                            size = 42.dp,
                            onClick = { showQuickChat = !showQuickChat },
                        )
                        if (settings.pttVoiceEnabled) {
                            BgmiTacticalIconButton(
                                icon = BgmiHudIconType.PTT,
                                active = pttActive,
                                size = 42.dp,
                                onClick = {
                                    pttActive = !pttActive
                                    if (pttActive) pttRadio.startTransmitting() else pttRadio.stopTransmitting()
                                },
                            )
                        }
                        if (isAds && selectedScope.hasSway) {
                            BgmiTacticalIconButton(
                                icon = BgmiHudIconType.HOLD_BREATH,
                                active = isHoldingBreath,
                                size = 44.dp,
                                label = if (isHoldingBreath) "LOCK" else "HOLD",
                                onClick = { isHoldingBreath = !isHoldingBreath },
                            )
                        }
                    }

                    val rldLayout = settings.hudLayout.placementOf(com.promyth74.armax.core.HudElementId.RELOAD)
                    val adsLayout = settings.hudLayout.placementOf(com.promyth74.armax.core.HudElementId.ADS_SCOPE)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (rldLayout.visible) {
                            BgmiTacticalIconButton(
                                icon = BgmiHudIconType.RELOAD,
                                active = isReloading,
                                size = 46.dp * rldLayout.scale.coerceIn(0.6f, 1.5f),
                                opacity = rldLayout.opacity,
                                onClick = performReload,
                            )
                        }
                        if (adsLayout.visible) {
                            BgmiTacticalIconButton(
                                icon = BgmiHudIconType.ADS,
                                active = isAds,
                                size = 54.dp * adsLayout.scale.coerceIn(0.6f, 1.5f),
                                opacity = adsLayout.opacity,
                                label = if (isAds) selectedScope.label else null,
                                onClick = {
                                    isAds = !isAds
                                    poseHelper.notifyCombatBoost()
                                    playSfx("scope")
                                },
                            )
                        }
                    }
                }

                val rFireLayout = settings.hudLayout.placementOf(com.promyth74.armax.core.HudElementId.RIGHT_FIRE)
                if (rFireLayout.visible) {
                    BgmiFireButton(
                        ammoFraction = liveAmmoFrac,
                        size = 78.dp * rFireLayout.scale.coerceIn(0.6f, 1.5f),
                        opacity = rFireLayout.opacity,
                        onClick = performFire,
                    )
                }
            }
        }

        // Optional Left Fire Button (enabled in Claw 4-Finger & Custom HUD layouts)
        val lFireLayout = settings.hudLayout.placementOf(com.promyth74.armax.core.HudElementId.LEFT_FIRE)
        if (lFireLayout.visible && !matchEnded) {
            BgmiFireButton(
                ammoFraction = liveAmmoFrac,
                size = 60.dp * lFireLayout.scale.coerceIn(0.6f, 1.5f),
                opacity = lFireLayout.opacity,
                onClick = performFire,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .displayCutoutPadding()
                    .padding(start = 18.dp, bottom = 36.dp),
            )
        }

        // 7. DBNO Knocked Bleed-Out & 5s Squad Revive Overlay
        if (vitals.isDbno && !matchEnded) {
            DbnoKnockedOverlay(
                bleedRemainingMs = vitals.dbnoBleedRemainingMs,
                reviveProgress = reviveProgress,
                isReviving = isReviving,
                onReviveTapToggle = { isReviving = !isReviving },
            )
        }

        // 8. Post-Match Results, MVP Leaderboard & Offline Room DB Rewards Screen
        if (matchEnded) {
            matchSummary?.let { summary ->
                MatchResultsMvpOverlay(
                    stats = summary,
                    rewards = rewardSummary,
                    latestClip = latestHighlightClip,
                    onWatchClip = { clip ->
                        runCatching {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                setDataAndType(android.net.Uri.parse(clip.uriString), "video/mp4")
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(intent)
                        }
                    },
                    onShareClip = { clip ->
                        runCatching {
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri.parse(clip.uriString))
                                putExtra(android.content.Intent.EXTRA_TEXT, "Armax highlight — Made by promyth 74")
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Share Armax Highlight"))
                        }
                    },
                    onPlayAgain = {
                        matchEnded = false
                        matchSummary = null
                        rewardSummary = null
                        latestHighlightClip = null
                        highlightBuffer.clear()
                        kills = 0
                        headshots = 0
                        assists = 0
                        deaths = 0
                        damageDealt = 0
                        revives = 0
                        redScore = 0
                        blueScore = 0
                        currentWave = 1
                        matchSecondsLeft = settings.matchTimerSeconds
                        vitals = CombatantVitals(hp = 100, shield = 50, boost = 0)
                        val rematchYaw = fpsWeaponView?.getWorldCameraYawDeg() ?: 0f
                        didAnchorInitialSpawn = false
                        gracePeriodSec = ArmaxEnemyAiEngine.GRACE_PERIOD_SEC
                        worldEnemies = spawnInitialEnemies(rematchYaw)
                        enemyProjectiles = emptyList()
                        brZone = BrSafeZoneEngine.initialZone(settings.brArenaRadiusMeters, timerOnlyBr)
                        showSafetyBanner = settings.safetyBoundaryAlerts
                    },
                    onBackToLobby = onExitToLobby,
                )
            }
        }
    }
}
