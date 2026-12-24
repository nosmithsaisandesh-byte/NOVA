package com.nosmith.nova.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.nosmith.nova.data.preferences.NovaPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class NovaSoundEffect {
    MIC_ON,
    MIC_OFF,
    LISTENING,
    COMMAND_RECOGNIZED,
    SUCCESS,
    WARNING,
    MAIN_ALARM,
    REPEAT_ALARM,
    INTERRUPTED,
    CANCEL
}

/**
 * Original synthesized cyberpunk SFX engine for NOVA.
 * Pre-generates 16-bit 44.1 kHz filtered PCM buffers, prevents overlapping playback,
 * and keeps system SFX strictly separate from TTS announcements.
 */
class NovaSoundEngine(
    private val preferences: NovaPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val buffers = HashMap<NovaSoundEffect, ShortArray>()
    private var activeTrack: AudioTrack? = null
    private var playJob: Job? = null

    fun preload() {
        scope.launch {
            if (buffers.isEmpty()) {
                buffers[NovaSoundEffect.MIC_ON] = synthesizeSweep(390.0, 780.0, 115, 0.34)
                buffers[NovaSoundEffect.MIC_OFF] = synthesizeSweep(690.0, 330.0, 105, 0.30)
                buffers[NovaSoundEffect.LISTENING] = synthesizeTone(540.0, 48, 0.16)
                buffers[NovaSoundEffect.COMMAND_RECOGNIZED] = synthesizeClick(1080.0, 42, 0.34)
                buffers[NovaSoundEffect.SUCCESS] = synthesizeTwoStage(523.25, 783.99, 95, 115, 0.38)
                buffers[NovaSoundEffect.WARNING] = synthesizeDoubleBeep(880.0, 85, 65, 0.55)
                buffers[NovaSoundEffect.MAIN_ALARM] = synthesizeAlarmPattern(440.0, 660.0, 580, 0.72)
                buffers[NovaSoundEffect.REPEAT_ALARM] = synthesizeRepeatPattern(520.0, 780.0, 680, 0.78)
                buffers[NovaSoundEffect.INTERRUPTED] = synthesizeSweep(320.0, 170.0, 140, 0.42)
                buffers[NovaSoundEffect.CANCEL] = synthesizeTwoStage(620.0, 410.0, 80, 100, 0.36)
            }
        }
    }

    fun play(effect: NovaSoundEffect, isAlarmStream: Boolean = false) {
        if (!isAlarmStream && !preferences.isSfxEnabled()) return

        playJob?.cancel()
        stopCurrentTrack()

        playJob = scope.launch {
            val pcm = buffers[effect] ?: when (effect) {
                NovaSoundEffect.MIC_ON -> synthesizeSweep(390.0, 780.0, 115, 0.34)
                NovaSoundEffect.MIC_OFF -> synthesizeSweep(690.0, 330.0, 105, 0.30)
                NovaSoundEffect.LISTENING -> synthesizeTone(540.0, 48, 0.16)
                NovaSoundEffect.COMMAND_RECOGNIZED -> synthesizeClick(1080.0, 42, 0.34)
                NovaSoundEffect.SUCCESS -> synthesizeTwoStage(523.25, 783.99, 95, 115, 0.38)
                NovaSoundEffect.WARNING -> synthesizeDoubleBeep(880.0, 85, 65, 0.55)
                NovaSoundEffect.MAIN_ALARM -> synthesizeAlarmPattern(440.0, 660.0, 580, 0.72)
                NovaSoundEffect.REPEAT_ALARM -> synthesizeRepeatPattern(520.0, 780.0, 680, 0.78)
                NovaSoundEffect.INTERRUPTED -> synthesizeSweep(320.0, 170.0, 140, 0.42)
                NovaSoundEffect.CANCEL -> synthesizeTwoStage(620.0, 410.0, 80, 100, 0.36)
            }.also { buffers[effect] = it }

            playBufferBlocking(pcm, isAlarmStream)
        }
    }

    /**
     * Plays an alarm/warning SFX synchronously on a coroutine before TTS speaks,
     * guaranteeing SFX never interrupts or overlaps spoken voice announcements.
     */
    fun playBlocking(effect: NovaSoundEffect, isAlarmStream: Boolean = true) {
        if (!isAlarmStream && !preferences.isSfxEnabled()) return
        stopCurrentTrack()
        val pcm = buffers[effect] ?: when (effect) {
            NovaSoundEffect.WARNING -> synthesizeDoubleBeep(880.0, 85, 65, 0.55)
            NovaSoundEffect.MAIN_ALARM -> synthesizeAlarmPattern(440.0, 660.0, 580, 0.72)
            NovaSoundEffect.REPEAT_ALARM -> synthesizeRepeatPattern(520.0, 780.0, 680, 0.78)
            else -> synthesizeTwoStage(523.25, 783.99, 95, 115, 0.38)
        }
        playBufferBlocking(pcm, isAlarmStream)
    }

    fun stop() {
        playJob?.cancel()
        stopCurrentTrack()
    }

    @Synchronized
    private fun stopCurrentTrack() {
        activeTrack?.let { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        }
        activeTrack = null
    }

    private fun playBufferBlocking(pcm: ShortArray, isAlarmStream: Boolean) {
        val byteSize = pcm.size * 2
        val attrs = AudioAttributes.Builder()
            .setUsage(
                if (isAlarmStream) AudioAttributes.USAGE_ALARM
                else AudioAttributes.USAGE_ASSISTANCE_SONIFICATION
            )
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(byteSize.coerceAtLeast(2048))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return

        synchronized(this) {
            activeTrack = track
        }

        runCatching {
            track.write(pcm, 0, pcm.size)
            track.play()
            val durationMs = (pcm.size * 1000L) / SAMPLE_RATE
            Thread.sleep(durationMs + 25L)
        }

        synchronized(this) {
            if (activeTrack === track) {
                activeTrack = null
            }
        }
        runCatching {
            track.stop()
            track.release()
        }
    }

    // --- DSP Synthesis Helpers (Low-pass smoothed, harmonic-textured, transient-controlled) ---

    private fun synthesizeSweep(f0: Double, f1: Double, ms: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * ms) / 1000
        val out = ShortArray(n)
        var phase = 0.0
        var prev = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / n
            val freq = f0 + (f1 - f0) * (1.0 - (1.0 - t) * (1.0 - t))
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = sin(PI * t) * exp(-1.2 * t)
            val raw = (sin(phase) * 0.78 + sin(phase * 2.0) * 0.22) * env * gain
            // Gentle 1-pole low-pass filter for warm futuristic texture
            prev = prev * 0.35 + raw * 0.65
            out[i] = (prev * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeTone(freq: Double, ms: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * ms) / 1000
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / n
            val env = sin(PI * t)
            val sample = sin(2.0 * PI * freq * i / SAMPLE_RATE) * env * gain
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeClick(freq: Double, ms: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * ms) / 1000
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / n
            val env = exp(-7.5 * t) * (1.0 - exp(-40.0 * t))
            val sample = (sin(2.0 * PI * freq * i / SAMPLE_RATE) * 0.7 +
                sin(2.0 * PI * freq * 1.5 * i / SAMPLE_RATE) * 0.3) * env * gain
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeTwoStage(
        f1: Double,
        f2: Double,
        ms1: Int,
        ms2: Int,
        gain: Double
    ): ShortArray {
        val s1 = synthesizeSweep(f1, f1 * 1.03, ms1, gain * 0.85)
        val s2 = synthesizeSweep(f2, f2 * 1.01, ms2, gain)
        return s1 + s2
    }

    private fun synthesizeDoubleBeep(freq: Double, beepMs: Int, gapMs: Int, gain: Double): ShortArray {
        val beep = synthesizeTone(freq, beepMs, gain)
        val gap = ShortArray((SAMPLE_RATE * gapMs) / 1000)
        return beep + gap + beep
    }

    private fun synthesizeAlarmPattern(fLow: Double, fHigh: Double, totalMs: Int, gain: Double): ShortArray {
        val p1 = synthesizeSweep(fLow, fHigh, totalMs / 2, gain)
        val gap = ShortArray((SAMPLE_RATE * 60) / 1000)
        val p2 = synthesizeSweep(fHigh, fLow * 1.15, totalMs / 2, gain)
        return p1 + gap + p2
    }

    private fun synthesizeRepeatPattern(fLow: Double, fHigh: Double, totalMs: Int, gain: Double): ShortArray {
        val unit = totalMs / 3
        val b1 = synthesizeSweep(fLow, fHigh, unit - 35, gain)
        val gap = ShortArray((SAMPLE_RATE * 35) / 1000)
        return b1 + gap + b1 + gap + b1
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
    }
}
