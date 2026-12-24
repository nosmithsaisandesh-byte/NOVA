package com.nosmith.nova.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.nosmith.nova.data.preferences.NovaPreferences

/**
 * Haptic Engine 2.0: Consistent tactile language for NOVA.
 * Differentiates ON vs OFF, press vs release, sliders, wheel ticks, voice states,
 * progressive hold-to-complete, and escalating alarm vibrations.
 */
class NovaHapticsEngine(
    context: Context,
    private val preferences: NovaPreferences? = null
) {
    private val appContext = context.applicationContext

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private fun canVibrateUi(): Boolean {
        if (vibrator?.hasVibrator() != true) return false
        return preferences?.isHapticsEnabled() ?: true
    }

    fun pulseButtonPress() {
        if (!canVibrateUi()) return
        vibrateOneShot(durationMs = 16L, amplitude = 135, isAlarm = false)
    }

    fun pulseButtonRelease() {
        if (!canVibrateUi()) return
        vibrateOneShot(durationMs = 8L, amplitude = 70, isAlarm = false)
    }

    fun pulseButton() = pulseButtonPress()

    fun pulseTick() {
        if (!canVibrateUi()) return
        vibrateOneShot(durationMs = 10L, amplitude = 90, isAlarm = false)
    }

    fun pulseSwitchOn() {
        if (!canVibrateUi()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 14L, 28L, 22L)
        val amplitudes = intArrayOf(0, 120, 0, 210)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun pulseSwitchOff() {
        if (!canVibrateUi()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 20L, 24L, 10L)
        val amplitudes = intArrayOf(0, 160, 0, 75)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun pulseSlider() {
        if (!canVibrateUi()) return
        vibrateOneShot(durationMs = 8L, amplitude = 80, isAlarm = false)
    }

    fun pulseWheelTick() {
        if (!canVibrateUi()) return
        vibrateOneShot(durationMs = 11L, amplitude = 105, isAlarm = false)
    }

    fun pulseActionSheetOpen() {
        if (!canVibrateUi()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 12L, 20L, 18L)
        val amplitudes = intArrayOf(0, 95, 0, 155)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun pulseSwipe() {
        if (!canVibrateUi()) return
        vibrateOneShot(durationMs = 14L, amplitude = 145, isAlarm = false)
    }

    fun pulseDragLift() {
        if (!canVibrateUi()) return
        vibrateOneShot(durationMs = 15L, amplitude = 125, isAlarm = false)
    }

    fun pulseVoiceActivate() {
        if (!canVibrateUi()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 14L, 26L, 24L)
        val amplitudes = intArrayOf(0, 110, 0, 195)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun pulseMicOff() {
        if (!canVibrateUi()) return
        vibrateOneShot(durationMs = 14L, amplitude = 95, isAlarm = false)
    }

    fun pulseSuccess() {
        if (!canVibrateUi()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 20L, 42L, 42L)
        val amplitudes = intArrayOf(0, 175, 0, 255)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun pulseError() {
        if (!canVibrateUi()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 28L, 35L, 28L, 35L, 24L)
        val amplitudes = intArrayOf(0, 190, 0, 190, 0, 130)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    /**
     * Strong warning haptic triggered when HOLD DONE or HOLD TERMINATE is released early.
     */
    fun pulseInterruptedHold() {
        if (!canVibrateUi()) return
        val vib = vibrator ?: return
        val timings = longArrayOf(0L, 45L, 40L, 65L)
        val amplitudes = intArrayOf(0, 230, 0, 255)
        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    /**
     * Progressive haptic pulse while holding DONE.
     * Intensity & pulse duration escalate smoothly as progress approaches 1.0.
     */
    fun pulseHoldProgress(progress: Float) {
        if (!canVibrateUi()) return
        val p = progress.coerceIn(0f, 1f)
        val curved = p * p * 0.4f + p * 0.6f
        val amplitude = (55 + (curved * 200f)).toInt().coerceIn(1, 255)
        val duration = 11L + (curved * 19f).toLong()
        vibrateOneShot(durationMs = duration, amplitude = amplitude, isAlarm = false)
    }

    fun pulseWarning() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val timings = longArrayOf(0L, 65L, 70L, 65L)
        val amplitudes = intArrayOf(0, 180, 0, 200)
        vibrateAlarm(vib, VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun pulseRepeatAlarm(repeatCount: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val highAmp = (205 + (repeatCount * 15)).coerceAtMost(255)
        val timings = longArrayOf(0L, 210L, 100L, 230L, 100L, 320L)
        val amplitudes = intArrayOf(0, highAmp, 0, highAmp, 0, 255)
        vibrateAlarm(vib, VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    fun cancel() {
        runCatching { vibrator?.cancel() }
    }

    private fun scaleAmp(base: Int): Int {
        val factor = preferences?.getHapticIntensity() ?: 0.85f
        return (base * factor).toInt().coerceIn(1, 255)
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int, isAlarm: Boolean) {
        val vib = vibrator ?: return
        val scaled = if (isAlarm) amplitude else scaleAmp(amplitude)
        val effect = if (vib.hasAmplitudeControl()) {
            VibrationEffect.createOneShot(durationMs, scaled)
        } else {
            VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        if (isAlarm) vibrateAlarm(vib, effect) else vib.vibrate(effect)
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
