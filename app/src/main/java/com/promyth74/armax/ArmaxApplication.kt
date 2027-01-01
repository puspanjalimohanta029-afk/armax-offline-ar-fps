package com.promyth74.armax

import android.app.Application
import com.promyth74.armax.core.ArmaxCrashGuard
import com.promyth74.armax.core.ArmaxEmotionalAudioDirector

/**
 * Application entry point for Armax (Made by promyth 74).
 * Installs ArmaxCrashGuard first to capture any unexpected crash to filesDir/last_crash.txt,
 * then boots the process-scoped ArmaxEmotionalAudioDirector singleton early so
 * audio stems and SoundPool channels stay seamlessly alive across all screens.
 */
class ArmaxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ArmaxCrashGuard.install(
            context = this,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
        )
        ArmaxEmotionalAudioDirector.getInstance(this)
    }
}
