package com.nosmith.nova.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.nosmith.nova.domain.intelligence.DetectedLanguageResult
import com.nosmith.nova.domain.intelligence.NovaLanguageDetector
import com.nosmith.nova.domain.model.NovaLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

sealed interface SpeechState {
    data object Idle : SpeechState
    data class Listening(
        val partialText: String = "",
        val rmsLevel: Float = 0f,
        val isOnDevice: Boolean = true,
        val detectedLanguageLabel: String? = null
    ) : SpeechState
    data class Result(
        val text: String,
        val isOnDevice: Boolean,
        val detectedLanguage: DetectedLanguageResult? = null
    ) : SpeechState
    data class Error(val code: Int, val message: String) : SpeechState
}

/**
 * Local-first speech recognition wrapper with unique session IDs,
 * automatic fallback from on-device to standard recognizer if offline pack is missing,
 * and idempotent result delivery.
 */
class NovaSpeechEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice: Boolean = false
    private val isSessionActive = AtomicBoolean(false)
    private val sessionSeq = AtomicLong(0L)

    private val _state = MutableStateFlow<SpeechState>(SpeechState.Idle)
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    private var activeLanguageTag: String? = null
    private var activeBiasingStrings: List<String> = emptyList()
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var recoveryAttemptsForSession = 0

    fun startListening(
        languageTag: String? = activeLanguageTag,
        biasingStrings: List<String> = activeBiasingStrings
    ) {
        activeLanguageTag = languageTag
        activeBiasingStrings = biasingStrings
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            isSessionActive.set(false)
            _state.value = SpeechState.Error(
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                "Microphone permission required."
            )
            return
        }
        if (!isSessionActive.compareAndSet(false, true)) return
        recoveryAttemptsForSession = 0
        val sessionId = sessionSeq.incrementAndGet()
        requestVoiceAudioFocus()
        startSession(
            sessionId = sessionId,
            allowOnDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
            languageTag = languageTag,
            biasingStrings = biasingStrings
        )
    }

    private fun requestVoiceAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        if (isSessionActive.get()) {
                            stopListening()
                        }
                    }
                }
                .build()
                .also { focusRequest = it }
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            }
        }
    }

    private fun abandonVoiceAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(null) }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun createOnDeviceSafe(): SpeechRecognizer? {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return null
        return runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
    }

    private fun startSession(
        sessionId: Long,
        allowOnDevice: Boolean,
        languageTag: String?,
        biasingStrings: List<String>
    ) {
        mainHandler.post {
            if (sessionId != sessionSeq.get()) {
                isSessionActive.set(false)
                return@post
            }
            stopInternal()

            val platformAvailable = SpeechRecognizer.isRecognitionAvailable(context)
            val onDeviceInstance = if (allowOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                createOnDeviceSafe()
            } else {
                null
            }

            if (!platformAvailable && onDeviceInstance == null) {
                isSessionActive.set(false)
                _state.value = SpeechState.Error(
                    code = SpeechRecognizer.ERROR_CLIENT,
                    message = "No speech recognizer available on this device. Install Google Speech Services or use manual entry."
                )
                return@post
            }

            val instance = if (onDeviceInstance != null) {
                usingOnDevice = true
                onDeviceInstance
            } else {
                usingOnDevice = false
                SpeechRecognizer.createSpeechRecognizer(context)
            }

            val deliveredForSession = AtomicBoolean(false)

            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionId != sessionSeq.get()) return
                    _state.value = SpeechState.Listening(isOnDevice = usingOnDevice)
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    if (sessionId != sessionSeq.get()) return
                    val current = _state.value
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    if (current is SpeechState.Listening) {
                        _state.value = current.copy(rmsLevel = normalized)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (sessionId != sessionSeq.get()) return
                    if (usingOnDevice && platformAvailable &&
                        (error == SpeechRecognizer.ERROR_CLIENT ||
                            error == SpeechRecognizer.ERROR_NETWORK ||
                            error == 12 || error == 13)
                    ) {
                        startSession(
                            sessionId = sessionId,
                            allowOnDevice = false,
                            languageTag = languageTag,
                            biasingStrings = biasingStrings
                        )
                        return
                    }
                    // Bounded single recovery for transient recognizer busy/audio/server disconnect errors
                    if ((error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                            error == SpeechRecognizer.ERROR_AUDIO ||
                            error == SpeechRecognizer.ERROR_CLIENT) &&
                        recoveryAttemptsForSession < 1 &&
                        isSessionActive.get()
                    ) {
                        recoveryAttemptsForSession++
                        mainHandler.postDelayed({
                            if (sessionId == sessionSeq.get() && isSessionActive.get()) {
                                startSession(
                                    sessionId = sessionId,
                                    allowOnDevice = false,
                                    languageTag = languageTag,
                                    biasingStrings = biasingStrings
                                )
                            }
                        }, 320L)
                        return
                    }
                    isSessionActive.set(false)
                    abandonVoiceAudioFocus()
                    _state.value = SpeechState.Error(error, mapErrorMessage(error, languageTag))
                }

                override fun onResults(results: Bundle?) {
                    if (sessionId != sessionSeq.get()) return
                    if (!deliveredForSession.compareAndSet(false, true)) return
                    isSessionActive.set(false)
                    abandonVoiceAudioFocus()
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    val recognizerLang = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        results?.getString(SpeechRecognizer.DETECTED_LANGUAGE)
                    } else {
                        null
                    }
                    val explicitLang = NovaLanguage.entries.firstOrNull { it.tag == languageTag }
                        ?: NovaLanguage.AUTO
                    if (best.isNotEmpty()) {
                        val detected = NovaLanguageDetector.detect(
                            transcript = best,
                            recognizerDetectedTag = recognizerLang,
                            explicitLanguage = explicitLang
                        )
                        _state.value = SpeechState.Result(best, usingOnDevice, detectedLanguage = detected)
                    } else {
                        _state.value = SpeechState.Error(
                            SpeechRecognizer.ERROR_NO_MATCH,
                            "No speech detected. Retry or create manually."
                        )
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionId != sessionSeq.get()) return
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    val recognizerLang = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        partialResults?.getString(SpeechRecognizer.DETECTED_LANGUAGE)
                    } else {
                        null
                    }
                    val explicitLang = NovaLanguage.entries.firstOrNull { it.tag == languageTag }
                        ?: NovaLanguage.AUTO
                    val current = _state.value
                    if (current is SpeechState.Listening && partial.isNotEmpty()) {
                        val detected = NovaLanguageDetector.detect(
                            transcript = partial,
                            recognizerDetectedTag = recognizerLang,
                            explicitLanguage = explicitLang
                        )
                        _state.value = current.copy(
                            partialText = partial,
                            detectedLanguageLabel = detected.displayLabel
                        )
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            recognizer = instance

            val effectiveLang = languageTag ?: Locale.getDefault().toLanguageTag()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                if (languageTag != null) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, effectiveLang)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, effectiveLang)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, effectiveLang)
                    putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
                    putStringArrayListExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
                        arrayListOf("en-IN", "te-IN", "hi-IN")
                    )
                    putStringArrayListExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,
                        arrayListOf("en-IN", "te-IN", "hi-IN")
                    )
                } else {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, effectiveLang)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && biasingStrings.isNotEmpty()) {
                    putStringArrayListExtra(
                        RecognizerIntent.EXTRA_BIASING_STRINGS,
                        ArrayList(biasingStrings.distinct())
                    )
                }
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, usingOnDevice)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _state.value = SpeechState.Listening(isOnDevice = usingOnDevice)
            runCatching { instance.startListening(intent) }.onFailure {
                if (usingOnDevice && platformAvailable) {
                    startSession(
                        sessionId = sessionId,
                        allowOnDevice = false,
                        languageTag = languageTag,
                        biasingStrings = biasingStrings
                    )
                } else {
                    isSessionActive.set(false)
                    _state.value = SpeechState.Error(
                        SpeechRecognizer.ERROR_CLIENT,
                        "Unable to start speech recognition."
                    )
                }
            }
        }
    }

    fun stopListening() {
        isSessionActive.set(false)
        abandonVoiceAudioFocus()
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
        }
    }

    fun reset() {
        isSessionActive.set(false)
        sessionSeq.incrementAndGet()
        abandonVoiceAudioFocus()
        mainHandler.post {
            stopInternal()
            _state.value = SpeechState.Idle
        }
    }

    fun destroy() {
        isSessionActive.set(false)
        sessionSeq.incrementAndGet()
        abandonVoiceAudioFocus()
        mainHandler.post {
            stopInternal()
        }
    }

    private fun stopInternal() {
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
    }

    private fun mapErrorMessage(code: Int, languageTag: String?): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio capture error."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network recognizer error. Install offline language pack or retry."
        SpeechRecognizer.ERROR_NO_MATCH -> "Could not understand command. Retry or enter manually."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer busy. Tap orb to retry."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap orb and speak clearly."
        12, 13 -> "Speech pack for ${languageTag ?: "selected language"} is not installed. Download it in system Speech Settings."
        else -> "Speech recognition error ($code)."
    }
}
