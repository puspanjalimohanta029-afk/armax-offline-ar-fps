package com.promyth74.armax.core

import android.content.Context

/**
 * Compatibility facade delegating directly to the application-scoped
 * [ArmaxEmotionalAudioDirector] singleton so no screen ever spawns a duplicate
 * SoundPool or MediaPlayer instance or kills background music on disposal.
 */
class ArmaxAudioEngine(context: Context) {

    private val director = ArmaxEmotionalAudioDirector.getInstance(context)

    fun playSfx(
        event: AudioEventType,
        customAudioMap: Map<String, CustomAudioEntry>,
        masterVolume: Float = 0.85f,
        randomizePitch: Boolean = false,
    ) {
        director.playEvent(
            event = event,
            customAudioMap = customAudioMap,
            volumeOverride = masterVolume,
            randomizePitch = randomizePitch,
        )
    }

    fun playWeaponShot(
        weapon: WeaponDefinition,
        suppressed: Boolean,
        customAudioMap: Map<String, CustomAudioEntry>,
        masterVolume: Float = 0.85f,
    ) {
        director.playWeaponShotDef(weapon, suppressed, customAudioMap, masterVolume)
    }

    fun playPreview(event: AudioEventType, customAudioMap: Map<String, CustomAudioEntry>, volume: Float = 0.85f) {
        director.playPreview(event, customAudioMap, volume)
    }

    fun startBgm(
        event: AudioEventType,
        customAudioMap: Map<String, CustomAudioEntry>,
        masterMusicVolume: Float = 0.45f,
    ) {
        director.playPreview(event, customAudioMap, masterMusicVolume)
    }

    fun stopBgm() {
        director.auditionEmotionalState(null)
    }

    /** Deliberately a no-op: singleton director stays alive across Compose screen disposals. */
    fun release() = Unit
}
