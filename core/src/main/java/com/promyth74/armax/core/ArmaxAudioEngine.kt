package com.promyth74.armax.core

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import java.io.File
import kotlin.random.Random

/**
 * Low-latency SoundPool SFX + MediaPlayer looping BGM audio engine.
 * - Auto-maps every AudioEventType and WeaponDefinition to bundled default_sfx/ assets
 * - Slight pitch randomization (0.95..1.05) on rapid fire for punchy realism
 * - Supports per-event SAF-imported custom audio overrides under filesDir/custom_audio/
 */
class ArmaxAudioEngine(private val context: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val soundCache = mutableMapOf<String, Int>()
    private var bgmPlayer: MediaPlayer? = null
    private var activeBgmKey: String? = null

    fun playSfx(
        event: AudioEventType,
        customAudioMap: Map<String, CustomAudioEntry>,
        masterVolume: Float = 0.85f,
        randomizePitch: Boolean = false,
    ) {
        val entry = customAudioMap[event.name]
        val customPath = entry?.filePath
        val effectiveVol = (masterVolume * (entry?.volume ?: 1.0f)).coerceIn(0f, 1f)
        val pitch = if (randomizePitch) 0.95f + Random.nextFloat() * 0.10f else 1.0f

        if (!customPath.isNullOrBlank() && File(customPath).isFile) {
            playFilePath(customPath, effectiveVol, pitch)
        } else {
            playAssetPath(event.defaultAssetPath, effectiveVol, pitch)
        }
    }

    fun playWeaponShot(
        weapon: WeaponDefinition,
        suppressed: Boolean,
        customAudioMap: Map<String, CustomAudioEntry>,
        masterVolume: Float = 0.85f,
    ) {
        val perGunKey = "GUN_${weapon.id}"
        val customEntry = customAudioMap[perGunKey] ?: customAudioMap[AudioEventType.WEAPON_SHOT.name]
        val vol = (masterVolume * (customEntry?.volume ?: 1.0f)).coerceIn(0f, 1f)
        val pitch = 0.95f + Random.nextFloat() * 0.10f
        val customPath = customEntry?.filePath
        if (!customPath.isNullOrBlank() && File(customPath).isFile) {
            playFilePath(customPath, vol, pitch)
        } else {
            val chosenAsset = if (suppressed) weapon.sfxSuppressedAsset else weapon.sfxFireAsset
            playAssetPath(chosenAsset, vol, pitch)
        }
    }

    fun playPreview(event: AudioEventType, customAudioMap: Map<String, CustomAudioEntry>, volume: Float = 0.85f) {
        if (event.isBgm) {
            startBgm(event, customAudioMap, volume)
        } else {
            playSfx(event, customAudioMap, volume, randomizePitch = false)
        }
    }

    fun startBgm(
        event: AudioEventType,
        customAudioMap: Map<String, CustomAudioEntry>,
        masterMusicVolume: Float = 0.35f,
    ) {
        val entry = customAudioMap[event.name]
        val customPath = entry?.filePath
        val sourceKey = if (!customPath.isNullOrBlank() && File(customPath).isFile) customPath else event.defaultAssetPath
        val vol = (masterMusicVolume * (entry?.volume ?: 1.0f)).coerceIn(0f, 1f)

        if (activeBgmKey == sourceKey && bgmPlayer != null) {
            bgmPlayer?.setVolume(vol, vol)
            return
        }

        stopBgm()
        val player = MediaPlayer()
        val ok = runCatching {
            if (!customPath.isNullOrBlank() && File(customPath).isFile) {
                player.setDataSource(customPath)
            } else {
                val afd = context.assets.openFd(event.defaultAssetPath)
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
            }
            player.isLooping = true
            player.setVolume(vol, vol)
            player.prepare()
            player.start()
            true
        }.getOrDefault(false)

        if (ok) {
            bgmPlayer = player
            activeBgmKey = sourceKey
        } else {
            runCatching { player.release() }
        }
    }

    fun stopBgm() {
        runCatching {
            bgmPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        bgmPlayer = null
        activeBgmKey = null
    }

    private fun playAssetPath(assetPath: String, volume: Float, pitch: Float) {
        val cachedId = soundCache[assetPath]
        if (cachedId != null && cachedId != 0) {
            soundPool.play(cachedId, volume, volume, 1, 0, pitch)
            return
        }
        val loaded = runCatching {
            context.assets.openFd(assetPath).use { afd -> soundPool.load(afd, 1) }
        }.getOrDefault(0)
        if (loaded != 0) {
            soundCache[assetPath] = loaded
            soundPool.setOnLoadCompleteListener { sp, sampleId, status ->
                if (status == 0 && sampleId == loaded) {
                    sp.play(sampleId, volume, volume, 1, 0, pitch)
                }
            }
        }
    }

    private fun playFilePath(filePath: String, volume: Float, pitch: Float) {
        val cachedId = soundCache[filePath]
        if (cachedId != null && cachedId != 0) {
            soundPool.play(cachedId, volume, volume, 1, 0, pitch)
            return
        }
        val loaded = runCatching { soundPool.load(filePath, 1) }.getOrDefault(0)
        if (loaded != 0) {
            soundCache[filePath] = loaded
            soundPool.setOnLoadCompleteListener { sp, sampleId, status ->
                if (status == 0 && sampleId == loaded) {
                    sp.play(sampleId, volume, volume, 1, 0, pitch)
                }
            }
        }
    }

    fun release() {
        stopBgm()
        runCatching { soundPool.release() }
        soundCache.clear()
    }
}
