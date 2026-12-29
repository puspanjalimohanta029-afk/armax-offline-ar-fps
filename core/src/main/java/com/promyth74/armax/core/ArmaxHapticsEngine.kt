package com.promyth74.armax.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Tactile Vibration / Haptics Engine using Android VibrationEffect waveforms:
 * - Light 20ms pulse (SMG / Pistol)
 * - Medium 45ms punch (AR / Blaster)
 * - Heavy 90ms kick (Shotgun / AWM / RPG)
 * - Sharp double-pulse (Headshot)
 * - Low pulsing heartbeat when HP drops below 25%
 */
class ArmaxHapticsEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun triggerWeaponPulse(
        profile: HapticProfile,
        enabled: Boolean,
        intensity: VibrationIntensity,
    ) {
        if (!enabled || vibrator?.hasVibrator() != true) return
        val amp = (profile.baseAmplitude * intensity.scale).toInt().coerceIn(1, 255)
        vibrateOneShot(profile.durationMs, amp)
    }

    fun triggerBodyHitTick(
        enabled: Boolean,
        intensity: VibrationIntensity,
    ) {
        if (!enabled || vibrator?.hasVibrator() != true) return
        val amp = (135 * intensity.scale).toInt().coerceIn(1, 255)
        vibrateOneShot(15L, amp)
    }

    fun triggerHeadshotDoublePulse(
        enabled: Boolean,
        intensity: VibrationIntensity,
    ) {
        if (!enabled || vibrator?.hasVibrator() != true) return
        val high = (255 * intensity.scale).toInt().coerceIn(1, 255)
        val timings = longArrayOf(0L, 30L, 55L, 48L)
        val amps = intArrayOf(0, high, 0, high)
        runCatching {
            vibrator?.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        }
    }

    fun triggerLowHpHeartbeat(
        hpPercent: Float,
        enabled: Boolean,
        intensity: VibrationIntensity,
    ) {
        if (!enabled || hpPercent >= 0.25f || vibrator?.hasVibrator() != true) return
        val soft = (90 * intensity.scale).toInt().coerceIn(1, 255)
        val thump = (165 * intensity.scale).toInt().coerceIn(1, 255)
        val timings = longArrayOf(0L, 45L, 120L, 65L)
        val amps = intArrayOf(0, soft, 0, thump)
        runCatching {
            vibrator?.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        runCatching {
            vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        }
    }
}
