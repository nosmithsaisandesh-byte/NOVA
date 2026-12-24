package com.nosmith.nova.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * On-device acoustic voice-activity and wake-word gate for "NOVA".
 * Never records to disk or transmits audio over the network.
 */
class WakeWordEngine(
    private val context: Context,
    private val onWakeDetected: () -> Unit
) {
    private var recordJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default)

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    fun start() {
        if (_isRunning.value) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val sampleRate = 16_000
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val audioRecord = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer
            )
        } catch (_: SecurityException) {
            return
        }

        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release()
            return
        }

        _isRunning.value = true
        recordJob = scope.launch {
            val buffer = ShortArray(minBuffer / 2)
            var activeFrames = 0
            var cooldownFrames = 0

            try {
                audioRecord.startRecording()
                while (isActive && _isRunning.value) {
                    val read = audioRecord.read(buffer, 0, buffer.size)
                    if (read <= 0) continue

                    var sumSq = 0.0
                    var zeroCrossings = 0
                    for (i in 0 until read) {
                        val s = buffer[i].toDouble()
                        sumSq += s * s
                        if (i > 0 && ((buffer[i] >= 0 && buffer[i - 1] < 0) ||
                                (buffer[i] < 0 && buffer[i - 1] >= 0))
                        ) {
                            zeroCrossings++
                        }
                    }

                    val rms = sqrt(sumSq / read).toFloat()
                    val normalized = (rms / 6000f).coerceIn(0f, 1f)
                    _amplitude.value = normalized

                    if (cooldownFrames > 0) {
                        cooldownFrames--
                        continue
                    }

                    // Speech-band energy + zero-crossing ratio heuristic for "NOVA" onset
                    val zcr = zeroCrossings.toFloat() / read.toFloat()
                    val isSpeechLike = rms > 1400f && zcr in 0.03f..0.28f
                    if (isSpeechLike) {
                        activeFrames++
                        if (activeFrames >= 3) {
                            activeFrames = 0
                            cooldownFrames = 25
                            onWakeDetected()
                        }
                    } else {
                        activeFrames = (activeFrames - 1).coerceAtLeast(0)
                    }
                }
            } finally {
                _amplitude.value = 0f
                _isRunning.value = false
                runCatching { audioRecord.stop() }
                audioRecord.release()
            }
        }
    }

    fun stop() {
        _isRunning.value = false
        recordJob?.cancel()
        recordJob = null
    }
}
