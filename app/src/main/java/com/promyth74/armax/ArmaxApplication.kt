package com.promyth74.armax

import android.app.Application
import com.promyth74.armax.core.ArmaxEmotionalAudioDirector

/**
 * Application entry point for Armax (Made by promyth 74).
 * Boots the process-scoped ArmaxEmotionalAudioDirector singleton early so
 * audio stems and SoundPool channels stay seamlessly alive across all screens.
 */
class ArmaxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ArmaxEmotionalAudioDirector.getInstance(this)
    }
}
