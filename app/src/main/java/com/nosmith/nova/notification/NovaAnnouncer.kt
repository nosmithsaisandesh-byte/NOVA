package com.nosmith.nova.notification

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.nosmith.nova.data.preferences.NovaPreferences
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

enum class NovaVoiceProfile(
    val displayTitle: String,
    val subtitle: String,
    val defaultRate: Float,
    val defaultPitch: Float
) {
    MALE_COMPOSED(
        displayTitle = "AURA-M // COMPOSED MALE",
        subtitle = "Deep, calm, authoritative pacing (Jarvis-inspired)",
        defaultRate = 0.86f,
        defaultPitch = 0.86f
    ),
    FEMALE_COMPOSED(
        displayTitle = "AURA-F // CLEAR FEMALE",
        subtitle = "Crisp, composed, futuristic clarity (Edith-inspired)",
        defaultRate = 0.90f,
        defaultPitch = 1.04f
    )
}

data class NovaTtsVoiceOption(
    val name: String,
    val label: String,
    val isLocal: Boolean
)

/**
 * Local TextToSpeech announcer for NOVA.
 * Supports Male/Female composed profiles, independent rate & pitch, offline voice preference,
 * and strict non-overlapping utterance serialization.
 */
class NovaAnnouncer(
    context: Context,
    private val preferences: NovaPreferences
) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private val isReady = AtomicBoolean(false)
    private val isSpeaking = AtomicBoolean(false)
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

    fun getAvailableVoices(): List<NovaTtsVoiceOption> {
        val engine = tts ?: return emptyList()
        val targetLang = Locale.getDefault().language
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        return voices
            .filter { it.locale.language == targetLang }
            .sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )
            .distinctBy { it.name }
            .take(8)
            .mapIndexed { index, voice ->
                val qualityTag = when {
                    voice.quality >= Voice.QUALITY_VERY_HIGH -> "HD"
                    voice.quality >= Voice.QUALITY_HIGH -> "HIGH"
                    else -> "STD"
                }
                val netTag = if (voice.isNetworkConnectionRequired) "NET" else "OFFLINE"
                val region = voice.locale.country.ifEmpty { voice.locale.language.uppercase() }
                NovaTtsVoiceOption(
                    name = voice.name,
                    label = "V${index + 1} ($region • $qualityTag • $netTag)",
                    isLocal = !voice.isNetworkConnectionRequired
                )
            }
    }

    fun isSelectedVoiceNetworkDependent(): Boolean {
        val engine = tts ?: return false
        val current = runCatching { engine.voice }.getOrNull() ?: return false
        return current.isNetworkConnectionRequired
    }

    fun stop() {
        pendingMessage = null
        pendingCallback = null
        isSpeaking.set(false)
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
        engine.setSpeechRate(preferences.getTtsSpeechRate().coerceIn(0.65f, 1.20f))
        engine.setPitch(preferences.getTtsPitch().coerceIn(0.75f, 1.25f))
        selectBestVoice(engine, defaultLocale)
    }

    private fun selectBestVoice(engine: TextToSpeech, locale: Locale) {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (voices.isEmpty()) return

        val preferredName = preferences.getTtsVoiceName()
        val explicit = preferredName?.let { name -> voices.firstOrNull { it.name == name } }
        if (explicit != null) {
            engine.voice = explicit
            return
        }

        val profile = preferences.getTtsVoiceProfile()
        val localPool = voices.filter {
            !it.isNetworkConnectionRequired && it.locale.language == locale.language
        }.ifEmpty {
            voices.filter { it.locale.language == locale.language }
        }

        val chosen = localPool.maxByOrNull { voice ->
            var score = voice.quality
            if (voice.locale.country == locale.country) score += 200
            if (!voice.isNetworkConnectionRequired) score += 500
            val lower = voice.name.lowercase(Locale.ROOT)
            val looksMale = lower.contains("male") || lower.contains("-iom") ||
                lower.contains("-gbd") || lower.contains("-tpd") || lower.contains("-iom")
            val looksFemale = lower.contains("female") || lower.contains("-tpf") ||
                lower.contains("-sfg") || lower.contains("-iob")
            when (profile) {
                NovaVoiceProfile.MALE_COMPOSED -> if (looksMale) score += 150
                NovaVoiceProfile.FEMALE_COMPOSED -> if (looksFemale) score += 150
            }
            score
        }

        if (chosen != null) {
            engine.voice = chosen
        }
    }

    @Synchronized
    private fun speakNow(phrase: String, onFinished: (() -> Unit)?) {
        val engine = tts ?: run {
            onFinished?.invoke()
            return
        }
        // Never overlap two TTS announcements
        if (isSpeaking.get()) {
            engine.stop()
        }
        configureEngine()
        val utteranceId = "nova_${System.currentTimeMillis()}"
        isSpeaking.set(true)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) {
                    isSpeaking.set(false)
                    onFinished?.invoke()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) {
                    isSpeaking.set(false)
                    onFinished?.invoke()
                }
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
