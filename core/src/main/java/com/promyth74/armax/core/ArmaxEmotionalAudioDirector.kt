package com.promyth74.armax.core

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Bulletproof application-scoped singleton Audio Director for Armax (Made by promyth 74).
 *
 * Fixes BGM dropouts permanently:
 * - Zero audio-focus hijacking: SoundPool (maxStreams = 16, USAGE_GAME) NEVER requests audio focus,
 *   and the 3 synchronized Media3 ExoPlayer vertical stems run with handleAudioFocus = false.
 * - ProcessLifecycleOwner integration (onStart resume, onStop pause) so screen navigation and
 *   Compose recompositions NEVER cut or restart music—they smoothly crossfade instead.
 * - Single permanent SoundPool OnLoadCompleteListener with queued playback so the very first
 *   shot or UI click never drops silently.
 */
class ArmaxEmotionalAudioDirector private constructor(
    private val appContext: Context,
) : DefaultLifecycleObserver {

    private data class PendingPlay(
        val leftVol: Float,
        val rightVol: Float,
        val priority: Int,
        val pitch: Float,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Low-latency zero-focus SoundPool (16 overlapping channels)
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(16)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val soundCache = ConcurrentHashMap<String, Int>()
    private val pendingPlays = ConcurrentHashMap<Int, PendingPlay>()

    // 3 synchronized Media3 ExoPlayer vertical stems (never request audio focus)
    private val media3Attrs = Media3AudioAttributes.Builder()
        .setUsage(C.USAGE_GAME)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private val bedPlayer: ExoPlayer = createStemPlayer()      // Lobby / Loading / Stealth Drone
    private val tensionPlayer: ExoPlayer = createStemPlayer()  // Bowed Metallic Enemy Proximity Riser
    private val drivePlayer: ExoPlayer = createStemPlayer()    // Combat Drive / Panic Clutch

    private var activeBedUri: String? = null
    private var activeTensionUri: String? = null
    private var activeDriveUri: String? = null

    private var currentBedGain = 0f
    private var currentTensionGain = 0f
    private var currentDriveGain = 0f

    @Volatile
    private var lastLoudSfxMs = -10_000L

    @Volatile
    private var isAppForeground = true

    @Volatile
    private var manualAuditionState: EmotionalAudioState? = null

    @Volatile
    private var settings: ArmaxSettings = ArmaxSettings()

    @Volatile
    private var telemetry: CombatAudioTelemetry = CombatAudioTelemetry()

    private var targetMix: EmotionalMixTarget = EmotionalScoreEngine.computeMix(telemetry)

    private val _currentState = MutableStateFlow(EmotionalAudioState.STATE_LOBBY)
    val currentState: StateFlow<EmotionalAudioState> = _currentState.asStateFlow()

    private val _currentTension = MutableStateFlow(0.10f)
    val currentTension: StateFlow<Float> = _currentTension.asStateFlow()

    /** Emits uptimeMillis on every lub-dub beat so HUD low-HP vignette pulses in exact sync. */
    private val _heartbeatPulseMs = MutableStateFlow(0L)
    val heartbeatPulseMs: StateFlow<Long> = _heartbeatPulseMs.asStateFlow()

    private var killStreakCount = 0
    private var lastKillTimeMs = -10_000L
    private var lastHeartbeatMs = 0L

    private var mixerJob: Job? = null
    private var lifecycleRegistered = false

    init {
        soundPool.setOnLoadCompleteListener { sp, sampleId, status ->
            val pending = pendingPlays.remove(sampleId)
            if (status == 0 && pending != null) {
                sp.play(sampleId, pending.leftVol, pending.rightVol, pending.priority, 0, pending.pitch)
            }
        }
        preloadCoreSfx()
        startMixerLoop()
        registerLifecycleSafely()
    }

    private fun createStemPlayer(): ExoPlayer {
        return ExoPlayer.Builder(appContext)
            .setAudioAttributes(media3Attrs, /* handleAudioFocus = */ false)
            .setHandleAudioBecomingNoisy(false)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                playWhenReady = true
            }
    }

    private fun registerLifecycleSafely() {
        if (lifecycleRegistered) return
        scope.launch {
            runCatching {
                ProcessLifecycleOwner.get().lifecycle.addObserver(this@ArmaxEmotionalAudioDirector)
                lifecycleRegistered = true
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        isAppForeground = true
        resumeScore()
    }

    override fun onStop(owner: LifecycleOwner) {
        isAppForeground = false
        pauseScore()
    }

    fun resumeScore() {
        scope.launch {
            runCatching {
                bedPlayer.play()
                tensionPlayer.play()
                drivePlayer.play()
            }
        }
    }

    fun pauseScore() {
        scope.launch {
            runCatching {
                bedPlayer.pause()
                tensionPlayer.pause()
                drivePlayer.pause()
            }
        }
    }

    private fun preloadCoreSfx() {
        val coreEvents = listOf(
            AudioEventType.HIT_MARKER,
            AudioEventType.HEADSHOT_DING,
            AudioEventType.KILL_CONFIRM,
            AudioEventType.FRIENDLY_FIRE_BLOCK,
            AudioEventType.SCOPE_ADS,
            AudioEventType.DRY_FIRE,
            AudioEventType.UI_TAP,
            AudioEventType.HEARTBEAT_SFX,
            AudioEventType.ZONE_SIREN,
            AudioEventType.ELIM_SUBDROP,
            AudioEventType.TINNITUS_STING,
            AudioEventType.VICTORY_STINGER,
            AudioEventType.DEFEAT_STINGER,
            AudioEventType.BOSS_WARNING,
            AudioEventType.HEAL_MEDKIT,
        )
        coreEvents.forEach { ev ->
            preloadAsset(ev.defaultAssetPath)
        }
        preloadAsset(ArmaxAudioCatalog.UI_TAB_SWITCH)
        preloadAsset(ArmaxAudioCatalog.ARMOR_BREAK)
        preloadAsset(ArmaxAudioCatalog.LOW_AMMO)
    }

    private fun preloadAsset(assetPath: String): Int {
        soundCache[assetPath]?.let { if (it != 0) return it }
        val id = runCatching {
            appContext.assets.openFd(assetPath).use { afd -> soundPool.load(afd, 1) }
        }.getOrDefault(0)
        if (id != 0) soundCache[assetPath] = id
        return id
    }

    /**
     * Push live settings (volumes + SAF custom overrides) from DataStore/UI without restarting music.
     */
    fun updateSettings(nextSettings: ArmaxSettings) {
        val oldAudio = settings.customAudio
        val oldLoadingMusic = settings.loading.customMusicPath
        settings = nextSettings
        if (oldAudio != nextSettings.customAudio || oldLoadingMusic != nextSettings.loading.customMusicPath) {
            // Re-sync stem URIs if user uploaded or cleared a custom track
            refreshActiveStemSources(force = true)
        }
    }

    /**
     * Notify director of screen stage (Splash/Loading/Lobby) when outside combat.
     */
    fun enterScreenState(state: EmotionalAudioState) {
        manualAuditionState = null
        telemetry = when (state) {
            EmotionalAudioState.STATE_LOADING -> telemetry.copy(inMatch = false, isLoading = true)
            EmotionalAudioState.STATE_LOBBY -> telemetry.copy(inMatch = false, isLoading = false)
            else -> telemetry.copy(inMatch = true, isLoading = false)
        }
        targetMix = EmotionalScoreEngine.computeMix(telemetry)
        _currentState.value = targetMix.state
        _currentTension.value = targetMix.tensionLevel
        refreshActiveStemSources(force = false)
    }

    /**
     * Continuously update live combat telemetry for horror-style vertical layering.
     */
    fun updateCombatTelemetry(next: CombatAudioTelemetry) {
        manualAuditionState = null
        telemetry = next
        targetMix = EmotionalScoreEngine.computeMix(next)
        _currentState.value = targetMix.state
        _currentTension.value = targetMix.tensionLevel
        refreshActiveStemSources(force = false)
    }

    /**
     * Temporarily audition any emotional state from Settings -> Audio.
     * Pass null to return to automatic state tracking.
     */
    fun auditionEmotionalState(state: EmotionalAudioState?) {
        manualAuditionState = state
        if (state == null) {
            targetMix = EmotionalScoreEngine.computeMix(telemetry)
        } else {
            val previewTelemetry = when (state) {
                EmotionalAudioState.STATE_LOBBY -> CombatAudioTelemetry(inMatch = false, isLoading = false)
                EmotionalAudioState.STATE_LOADING -> CombatAudioTelemetry(inMatch = false, isLoading = true)
                EmotionalAudioState.STATE_STEALTH -> CombatAudioTelemetry(inMatch = true)
                EmotionalAudioState.STATE_TENSION_RISING -> CombatAudioTelemetry(inMatch = true, nearestEnemyDistanceMeters = 6f, enemyInPoseFov = true)
                EmotionalAudioState.STATE_COMBAT -> CombatAudioTelemetry(inMatch = true, secondsSinceFired = 0.5f, isBossOrHordeActive = true)
                EmotionalAudioState.STATE_PANIC_CLUTCH -> CombatAudioTelemetry(inMatch = true, hp = 14, isDbno = false)
            }
            targetMix = EmotionalScoreEngine.computeMix(previewTelemetry)
        }
        _currentState.value = targetMix.state
        _currentTension.value = targetMix.tensionLevel
        refreshActiveStemSources(force = false)
    }

    private fun resolveUriString(event: AudioEventType): String {
        val customPath = if (event == AudioEventType.LOADING_BGM) {
            settings.customAudio[event.name]?.filePath ?: settings.loading.customMusicPath
        } else {
            settings.customAudio[event.name]?.filePath
        }
        return if (!customPath.isNullOrBlank() && File(customPath).isFile) {
            Uri.fromFile(File(customPath)).toString()
        } else {
            "asset:///${event.defaultAssetPath}"
        }
    }

    private fun refreshActiveStemSources(force: Boolean) {
        scope.launch {
            val bedUri = resolveUriString(targetMix.bedTrack)
            val tenUri = resolveUriString(AudioEventType.TENSION_RISER)
            val drvUri = resolveUriString(targetMix.driveTrack)

            if (force || bedUri != activeBedUri) {
                activeBedUri = bedUri
                setStemUri(bedPlayer, bedUri)
            }
            if (force || tenUri != activeTensionUri) {
                activeTensionUri = tenUri
                setStemUri(tensionPlayer, tenUri)
            }
            if (force || drvUri != activeDriveUri) {
                activeDriveUri = drvUri
                setStemUri(drivePlayer, drvUri)
            }
        }
    }

    private fun setStemUri(player: ExoPlayer, uriString: String) {
        runCatching {
            player.setMediaItem(MediaItem.fromUri(uriString))
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.prepare()
            if (isAppForeground) player.play()
        }
    }

    private fun startMixerLoop() {
        mixerJob?.cancel()
        mixerJob = scope.launch {
            val tickMs = 33L
            while (true) {
                delay(tickMs)
                if (!isAppForeground) continue

                val now = SystemClock.uptimeMillis()
                val mix = targetMix

                // Smooth crossfade each vertical layer over 800–1500ms
                currentBedGain = EmotionalScoreEngine.stepGain(currentBedGain, mix.bedWeight, tickMs, mix.crossfadeDurationMs)
                currentTensionGain = EmotionalScoreEngine.stepGain(currentTensionGain, mix.tensionWeight, tickMs, mix.crossfadeDurationMs)
                currentDriveGain = EmotionalScoreEngine.stepGain(currentDriveGain, mix.driveWeight, tickMs, mix.crossfadeDurationMs)

                // Smart sidechain ducking (-4 dB for 180ms after gunshot/explosion)
                val duck = EmotionalScoreEngine.computeSidechainDuckFactor(now - lastLoudSfxMs)
                val scoreBase = (settings.masterVolume * settings.emotionalScoreVolume).coerceIn(0f, 1f)
                val bedTrackCustomVol = settings.customAudio[mix.bedTrack.name]?.volume ?: 1.0f
                val tensionCustomVol = settings.customAudio[AudioEventType.TENSION_RISER.name]?.volume ?: 1.0f
                val driveCustomVol = settings.customAudio[mix.driveTrack.name]?.volume ?: 1.0f
                val horrorScale = settings.horrorTensionVolume.coerceIn(0f, 1f)

                runCatching {
                    bedPlayer.volume = (currentBedGain * scoreBase * bedTrackCustomVol * duck).coerceIn(0f, 1f)
                    tensionPlayer.volume = (currentTensionGain * scoreBase * horrorScale * tensionCustomVol * duck).coerceIn(0f, 1f)
                    drivePlayer.volume = (currentDriveGain * scoreBase * driveCustomVol * duck).coerceIn(0f, 1f)
                }

                // Dynamic spatial heartbeat lub-dub (scales faster as HP drops)
                if (mix.heartbeatIntervalMs > 0L && mix.heartbeatGain > 0f) {
                    if (now - lastHeartbeatMs >= mix.heartbeatIntervalMs) {
                        lastHeartbeatMs = now
                        _heartbeatPulseMs.value = now
                        val hbVol = (mix.heartbeatGain * settings.masterVolume * settings.horrorTensionVolume).coerceIn(0f, 1f)
                        playEvent(
                            event = AudioEventType.HEARTBEAT_SFX,
                            volumeOverride = hbVol,
                            priority = 3,
                            pitch = if (mix.state == EmotionalAudioState.STATE_PANIC_CLUTCH) 1.06f else 0.96f,
                        )
                    }
                }
            }
        }
    }

    /** Trigger automatic smart sidechain ducking (-4 dB for 180ms) on loud combat transients. */
    fun notifyLoudCombatTransient() {
        lastLoudSfxMs = SystemClock.uptimeMillis()
    }

    fun playWeaponShot(
        weapon: WeaponModelAsset,
        suppressed: Boolean = false,
        customAudioMap: Map<String, CustomAudioEntry> = settings.customAudio,
    ) {
        notifyLoudCombatTransient()
        val perGunKey = "GUN_${weapon.id}"
        val customEntry = customAudioMap[perGunKey] ?: customAudioMap[AudioEventType.WEAPON_SHOT.name]
        val vol = (settings.masterVolume * settings.sfxVolume * (customEntry?.volume ?: 1.0f)).coerceIn(0f, 1f)
        val pitch = 0.95f + Random.nextFloat() * 0.10f
        val customPath = customEntry?.filePath
        if (!customPath.isNullOrBlank() && File(customPath).isFile) {
            playFilePath(customPath, vol, priority = 2, pitch = pitch)
        } else {
            val asset = if (suppressed) {
                when (weapon.category.uppercase()) {
                    "SMG" -> "audio/default_sfx/weapons/smg_suppressed.ogg"
                    "SNIPER", "DMR" -> "audio/default_sfx/weapons/sniper_suppressed.ogg"
                    else -> "audio/default_sfx/weapons/ar_suppressed.ogg"
                }
            } else {
                weapon.sfxFireAsset
            }
            playAssetPath(asset, vol, priority = 2, pitch = pitch)
        }
    }

    fun playWeaponShotDef(
        weapon: WeaponDefinition,
        suppressed: Boolean,
        customAudioMap: Map<String, CustomAudioEntry> = settings.customAudio,
        masterVolume: Float = settings.sfxVolume,
    ) {
        notifyLoudCombatTransient()
        val perGunKey = "GUN_${weapon.id}"
        val customEntry = customAudioMap[perGunKey] ?: customAudioMap[AudioEventType.WEAPON_SHOT.name]
        val vol = (settings.masterVolume * masterVolume * (customEntry?.volume ?: 1.0f)).coerceIn(0f, 1f)
        val pitch = 0.95f + Random.nextFloat() * 0.10f
        val customPath = customEntry?.filePath
        if (!customPath.isNullOrBlank() && File(customPath).isFile) {
            playFilePath(customPath, vol, priority = 2, pitch = pitch)
        } else {
            val chosen = if (suppressed) weapon.sfxSuppressedAsset else weapon.sfxFireAsset
            playAssetPath(chosen, vol, priority = 2, pitch = pitch)
        }
    }

    fun playWeaponReload(weapon: WeaponModelAsset) {
        val vol = (settings.masterVolume * settings.sfxVolume).coerceIn(0f, 1f)
        playAssetPath(weapon.sfxReloadAsset, vol, priority = 1, pitch = 1.0f)
    }

    fun playHeadshotDink() {
        val vol = (settings.masterVolume * settings.sfxVolume).coerceIn(0f, 1f)
        playEvent(AudioEventType.HEADSHOT_DING, volumeOverride = vol, priority = 4, pitch = 1.03f)
    }

    fun playKillConfirmWithStreak() {
        val now = SystemClock.uptimeMillis()
        killStreakCount = if (now - lastKillTimeMs <= 5_500L) killStreakCount + 1 else 1
        lastKillTimeMs = now
        val pitch = EmotionalScoreEngine.multiKillPitch(killStreakCount)
        val vol = (settings.masterVolume * settings.sfxVolume).coerceIn(0f, 1f)
        playEvent(AudioEventType.KILL_CONFIRM, volumeOverride = vol, priority = 4, pitch = pitch)
    }

    fun playElimSubDrop() {
        notifyLoudCombatTransient()
        val vol = (settings.masterVolume * settings.horrorTensionVolume).coerceIn(0f, 1f)
        playEvent(AudioEventType.ELIM_SUBDROP, volumeOverride = vol, priority = 4, pitch = 1.0f)
    }

    fun playZoneShrinkSiren() {
        val vol = (settings.masterVolume * settings.horrorTensionVolume * 0.85f).coerceIn(0f, 1f)
        playEvent(AudioEventType.ZONE_SIREN, volumeOverride = vol, priority = 3, pitch = 1.0f)
    }

    fun playHeavyHitTinnitus() {
        notifyLoudCombatTransient()
        val vol = (settings.masterVolume * settings.horrorTensionVolume * 0.80f).coerceIn(0f, 1f)
        playEvent(AudioEventType.TINNITUS_STING, volumeOverride = vol, priority = 4, pitch = 1.0f)
    }

    fun playMatchOutcomeStinger(victory: Boolean) {
        val ev = if (victory) AudioEventType.VICTORY_STINGER else AudioEventType.DEFEAT_STINGER
        val vol = (settings.masterVolume * settings.sfxVolume.coerceAtLeast(0.75f)).coerceIn(0f, 1f)
        playEvent(ev, volumeOverride = vol, priority = 5, pitch = 1.0f)
    }

    fun playUiClick(tabSwitch: Boolean = false) {
        val vol = (settings.masterVolume * settings.uiVolume).coerceIn(0f, 1f)
        if (tabSwitch) {
            playAssetPath(ArmaxAudioCatalog.UI_TAB_SWITCH, vol, priority = 1, pitch = 1.0f)
        } else {
            playEvent(AudioEventType.UI_TAP, volumeOverride = vol, priority = 1, pitch = 1.0f)
        }
    }

    fun playEvent(
        event: AudioEventType,
        customAudioMap: Map<String, CustomAudioEntry> = settings.customAudio,
        volumeOverride: Float? = null,
        priority: Int = 2,
        pitch: Float = 1.0f,
        randomizePitch: Boolean = false,
    ) {
        if (event == AudioEventType.EXPLOSION) notifyLoudCombatTransient()
        val entry = customAudioMap[event.name]
        val baseVol = volumeOverride ?: (settings.masterVolume * (if (event == AudioEventType.UI_TAP) settings.uiVolume else settings.sfxVolume))
        val vol = (baseVol * (entry?.volume ?: 1.0f)).coerceIn(0f, 1f)
        val finalPitch = if (randomizePitch) 0.95f + Random.nextFloat() * 0.10f else pitch
        val customPath = entry?.filePath
        if (!customPath.isNullOrBlank() && File(customPath).isFile) {
            playFilePath(customPath, vol, priority, finalPitch)
        } else {
            playAssetPath(event.defaultAssetPath, vol, priority, finalPitch)
        }
    }

    fun playPreview(event: AudioEventType, customAudioMap: Map<String, CustomAudioEntry>, volume: Float = 0.85f) {
        if (event.isBgm) {
            val mappedState = when (event) {
                AudioEventType.LOBBY_BGM -> EmotionalAudioState.STATE_LOBBY
                AudioEventType.LOADING_BGM -> EmotionalAudioState.STATE_LOADING
                AudioEventType.STEALTH_DRONE -> EmotionalAudioState.STATE_STEALTH
                AudioEventType.TENSION_RISER -> EmotionalAudioState.STATE_TENSION_RISING
                AudioEventType.COMBAT_BGM -> EmotionalAudioState.STATE_COMBAT
                AudioEventType.PANIC_CLUTCH -> EmotionalAudioState.STATE_PANIC_CLUTCH
                else -> EmotionalAudioState.STATE_LOBBY
            }
            auditionEmotionalState(mappedState)
        } else {
            playEvent(event, customAudioMap, volumeOverride = volume, priority = 3, randomizePitch = false)
        }
    }

    private fun playAssetPath(assetPath: String, volume: Float, priority: Int, pitch: Float) {
        if (volume <= 0.001f) return
        val cachedId = soundCache[assetPath]
        if (cachedId != null && cachedId != 0) {
            soundPool.play(cachedId, volume, volume, priority, 0, pitch)
            return
        }
        val loaded = runCatching {
            appContext.assets.openFd(assetPath).use { afd -> soundPool.load(afd, priority) }
        }.getOrDefault(0)
        if (loaded != 0) {
            soundCache[assetPath] = loaded
            pendingPlays[loaded] = PendingPlay(volume, volume, priority, pitch)
        }
    }

    private fun playFilePath(filePath: String, volume: Float, priority: Int, pitch: Float) {
        if (volume <= 0.001f) return
        val cachedId = soundCache[filePath]
        if (cachedId != null && cachedId != 0) {
            soundPool.play(cachedId, volume, volume, priority, 0, pitch)
            return
        }
        val loaded = runCatching { soundPool.load(filePath, priority) }.getOrDefault(0)
        if (loaded != 0) {
            soundCache[filePath] = loaded
            pendingPlays[loaded] = PendingPlay(volume, volume, priority, pitch)
        }
    }

    companion object {
        @Volatile
        private var instance: ArmaxEmotionalAudioDirector? = null

        fun getInstance(context: Context): ArmaxEmotionalAudioDirector {
            return instance ?: synchronized(this) {
                instance ?: ArmaxEmotionalAudioDirector(context.applicationContext).also { instance = it }
            }
        }
    }
}
