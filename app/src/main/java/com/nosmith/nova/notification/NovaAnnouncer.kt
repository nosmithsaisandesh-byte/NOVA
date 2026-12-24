package com.nosmith.nova.notification

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.nosmith.nova.data.preferences.NovaPreferences
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class NovaTtsVoiceOption(
    val name: String,
    val label: String,
    val isLocal: Boolean
)

/**
 * Local TextToSpeech announcer for NOVA.
 * Speaks clearly and concisely at a measured pace: "Reminder. <task>."
 */
class NovaAnnouncer(
    context: Context,
    private val preferences: NovaPreferences
) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private val isReady = AtomicBoolean(false)
    private var pendingMessage: String? = null
    private var pendingCallback: (() -> Unit)? = null

    fun warmup(onReady: (() -> Unit)? = null) {
        if (tts != null && isReady.get()) {
            onReady?.invoke()
            return
        }
        if (tts == null) {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    configureEngine()
                    isReady.set(true)
                    onReady?.invoke()
                    val queued = pendingMessage
                    val cb = pendingCallback
                    pendingMessage = null
                    pendingCallback = null
                    if (queued != null) {
                        speakNow(queued, cb)
                    }
                } else {
                    pendingCallback?.invoke()
                    pendingMessage = null
                    pendingCallback = null
                    onReady?.invoke()
                }
            }
        }
    }

    fun announceReminder(taskTitle: String, onFinished: (() -> Unit)? = null) {
        val cleanTitle = taskTitle.trim().trimEnd('.', '!', '?')
        val phrase = "Reminder. $cleanTitle."
        if (tts == null) {
            pendingMessage = phrase
            pendingCallback = onFinished
            warmup()
        } else if (isReady.get()) {
            speakNow(phrase, onFinished)
        } else {
            pendingMessage = phrase
            pendingCallback = onFinished
        }
    }

    fun testVoice(onFinished: (() -> Unit)? = null) {
        announceReminder("Carry food", onFinished)
    }

    fun getAvailableLocalVoices(): List<NovaTtsVoiceOption> {
        val engine = tts ?: return emptyList()
        val targetLang = Locale.getDefault().language
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        return voices
            .filter { !it.isNetworkConnectionRequired && it.locale.language == targetLang }
            .sortedWith(compareByDescending<Voice> { it.quality }.thenBy { it.name })
            .distinctBy { it.name }
            .take(6)
            .mapIndexed { index, voice ->
                val qualityTag = when {
                    voice.quality >= Voice.QUALITY_VERY_HIGH -> "HD"
                    voice.quality >= Voice.QUALITY_HIGH -> "HIGH"
                    else -> "STD"
                }
                val region = voice.locale.country.ifEmpty { voice.locale.language.uppercase() }
                NovaTtsVoiceOption(
                    name = voice.name,
                    label = "VOICE ${index + 1} ($region • $qualityTag)",
                    isLocal = !voice.isNetworkConnectionRequired
                )
            }
    }

    fun stop() {
        pendingMessage = null
        pendingCallback = null
        tts?.stop()
    }

    private fun configureEngine() {
        val engine = tts ?: return
        val defaultLocale = Locale.getDefault()
        engine.language = defaultLocale
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setSpeechRate(preferences.getTtsSpeechRate())
        engine.setPitch(0.98f)
        selectBestVoice(engine, defaultLocale)
    }

    private fun selectBestVoice(engine: TextToSpeech, locale: Locale) {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (voices.isEmpty()) return

        val preferredName = preferences.getTtsVoiceName()
        val chosen = if (preferredName != null) {
            voices.firstOrNull { it.name == preferredName }
        } else {
            null
        } ?: voices
            .filter { !it.isNetworkConnectionRequired && it.locale.language == locale.language }
            .maxByOrNull { voice ->
                var score = voice.quality
                if (voice.locale.country == locale.country) score += 200
                if (!voice.features.contains("notInstalled")) score += 100
                score
            }

        if (chosen != null) {
            engine.voice = chosen
        }
    }

    private fun speakNow(phrase: String, onFinished: (() -> Unit)?) {
        val engine = tts ?: run {
            onFinished?.invoke()
            return
        }
        configureEngine()
        val utteranceId = "nova_${System.currentTimeMillis()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) onFinished?.invoke()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) onFinished?.invoke()
            }
        })
        engine.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
        isReady.set(false)
    }
}
