package com.nosmith.nova.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

sealed interface SpeechState {
    data object Idle : SpeechState
    data class Listening(
        val partialText: String = "",
        val rmsLevel: Float = 0f,
        val isOnDevice: Boolean = true
    ) : SpeechState
    data class Result(val text: String, val isOnDevice: Boolean) : SpeechState
    data class Error(val code: Int, val message: String) : SpeechState
}

/**
 * Local-first speech recognition wrapper.
 * Prefers Android's on-device recognizer when available; falls back to offline-preferred platform recognizer.
 */
class NovaSpeechEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice: Boolean = false
    private val isSessionActive = AtomicBoolean(false)

    private val _state = MutableStateFlow<SpeechState>(SpeechState.Idle)
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    fun startListening() {
        if (!isSessionActive.compareAndSet(false, true)) return
        mainHandler.post {
            stopInternal()
            val onDeviceAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

            val instance = if (onDeviceAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                usingOnDevice = true
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                usingOnDevice = false
                SpeechRecognizer.createSpeechRecognizer(context)
            }

            if (!SpeechRecognizer.isRecognitionAvailable(context) && !onDeviceAvailable) {
                _state.value = SpeechState.Error(
                    code = SpeechRecognizer.ERROR_CLIENT,
                    message = "No speech recognizer available on this device. Use manual entry."
                )
                return@post
            }

            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = SpeechState.Listening(isOnDevice = usingOnDevice)
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val current = _state.value
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    if (current is SpeechState.Listening) {
                        _state.value = current.copy(rmsLevel = normalized)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    isSessionActive.set(false)
                    _state.value = SpeechState.Error(error, mapErrorMessage(error))
                }

                override fun onResults(results: Bundle?) {
                    isSessionActive.set(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        _state.value = SpeechState.Result(best, usingOnDevice)
                    } else {
                        _state.value = SpeechState.Error(
                            SpeechRecognizer.ERROR_NO_MATCH,
                            "No speech detected. Retry or create manually."
                        )
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    val current = _state.value
                    if (current is SpeechState.Listening && partial.isNotEmpty()) {
                        _state.value = current.copy(partialText = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            recognizer = instance

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _state.value = SpeechState.Listening(isOnDevice = usingOnDevice)
            instance.startListening(intent)
        }
    }

    fun stopListening() {
        isSessionActive.set(false)
        mainHandler.post {
            recognizer?.stopListening()
        }
    }

    fun reset() {
        isSessionActive.set(false)
        mainHandler.post {
            stopInternal()
            _state.value = SpeechState.Idle
        }
    }

    fun destroy() {
        isSessionActive.set(false)
        mainHandler.post {
            stopInternal()
        }
    }

    private fun stopInternal() {
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
    }

    private fun mapErrorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio capture error."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Offline recognizer unavailable; network recognizer failed."
        SpeechRecognizer.ERROR_NO_MATCH -> "Could not understand command. Retry or enter manually."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy. Try again."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
        else -> "Speech recognition error ($code)."
    }
}
