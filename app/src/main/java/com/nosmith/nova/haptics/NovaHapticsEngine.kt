package com.nosmith.nova.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/**
 * Centralized haptic & vibration engine for NOVA.
 * Uses Android VibrationEffect APIs and respects system haptic settings for UI feedback.
 */
class NovaHapticsEngine(context: Context) {

    private val appContext = context.applicationContext

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private fun isUiHapticsAllowed(): Boolean {
        val hasVib = vibrator?.hasVibrator() == true
        if (!hasVib) return false
        val enabled = Settings.System.getInt(
            appContext.contentResolver,
            Settings.System.HAPTIC_FEEDBACK_ENABLED,
            1
        )
        return enabled != 0
    }

    fun pulseButton() {
        if (!isUiHapticsAllowed()) return
        vibrateOneShot(durationMs = 18L, amplitude = 130, isAlarm = false)
    }

    fun pulseTick() {
        if (!isUiHapticsAllowed()) return
        vibrateOneShot(durationMs = 10L, amplitude = 95, isAlarm = false)
    }

    fun pulseSuccess() {
        if (!isUiHapticsAllowed()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 22L, 45L, 40L)
        val amplitudes = intArrayOf(0, 175, 0, 255)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun pulseError() {
        if (!isUiHapticsAllowed()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 30L, 35L, 30L, 35L, 30L)
        val amplitudes = intArrayOf(0, 190, 0, 190, 0, 140)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    /**
     * Progressive haptic pulse while holding DONE.
     * Intensity scales smoothly from 45 to 255 with hold progress.
     */
    fun pulseHoldProgress(progress: Float) {
        if (!isUiHapticsAllowed()) return
        val clamped = progress.coerceIn(0f, 1f)
        val amplitude = (45 + (clamped * 210f)).toInt().coerceIn(1, 255)
        val duration = (12L + (clamped * 16f).toLong())
        vibrateOneShot(durationMs = duration, amplitude = amplitude, isAlarm = false)
    }

    /**
     * Distinct short warning vibration for T-15s pre-alert.
     */
    fun pulseWarning() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val timings = longArrayOf(0L, 65L, 70L, 65L)
        val amplitudes = intArrayOf(0, 180, 0, 200)
        vibrateAlarm(vib, VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    /**
     * Stronger, escalating vibration pattern for main & repeated alarms.
     */
    fun pulseRepeatAlarm(repeatCount: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val highAmp = (210 + (repeatCount * 15)).coerceAtMost(255)
        val timings = longArrayOf(0L, 220L, 110L, 240L, 110L, 340L)
        val amplitudes = intArrayOf(0, highAmp, 0, highAmp, 0, 255)
        vibrateAlarm(vib, VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun cancel() {
        runCatching { vibrator?.cancel() }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int, isAlarm: Boolean) {
        val vib = vibrator ?: return
        val effect = if (vib.hasAmplitudeControl()) {
            VibrationEffect.createOneShot(durationMs, amplitude)
        } else {
            VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        if (isAlarm) {
            vibrateAlarm(vib, effect)
        } else {
            vib.vibrate(effect)
        }
    }

    private fun vibrateAlarm(vib: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_ALARM)
                .build()
            vib.vibrate(effect, attrs)
        } else {
            vib.vibrate(effect)
        }
    }
}
