package com.nosmith.nova.notification

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.nosmith.nova.data.preferences.NovaPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

enum class NovaVoiceGender {
    MALE,
    FEMALE,
    UNKNOWN
}

enum class NovaVoiceProfile(
    val displayTitle: String,
    val subtitle: String,
    val targetGender: NovaVoiceGender,
    val defaultRate: Float,
    val defaultPitch: Float
) {
    MALE_COMPOSED(
        displayTitle = "NOVA MALE // AURA-M",
        subtitle = "Deep, composed, authoritative male delivery (Jarvis-inspired)",
        targetGender = NovaVoiceGender.MALE,
        defaultRate = 0.88f,
        defaultPitch = 0.94f
    ),
    FEMALE_COMPOSED(
        displayTitle = "NOVA FEMALE // AURA-F",
        subtitle = "Clear, composed, futuristic female delivery (Edith-inspired)",
        targetGender = NovaVoiceGender.FEMALE,
        defaultRate = 0.92f,
        defaultPitch = 1.00f
    )
}

data class NovaTtsVoiceOption(
    val name: String,
    val label: String,
    val gender: NovaVoiceGender,
    val isLocal: Boolean
)

data class NovaVoiceAudit(
    val enginePackage: String,
    val totalEnglishVoices: Int,
    val offlineMaleCount: Int,
    val offlineFemaleCount: Int,
    val activeVoiceName: String?,
    val activeVoiceIsOffline: Boolean,
    val activeMatchesProfileGender: Boolean
)

/**
 * Local TextToSpeech announcer for NOVA 4.0.
 * Audits installed Android TTS engines/voices, distinguishes genuine Male vs Female models
 * without faking gender via pitch shifting, and serializes announcements to prevent overlap.
 */
class NovaAnnouncer(
    context: Context,
    private val preferences: NovaPreferences
) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private val isReady = AtomicBoolean(false)
    private val isSpeaking = AtomicBoolean(false)
    private val _isSpeakingFlow = MutableStateFlow(false)
    val isSpeakingFlow: StateFlow<Boolean> = _isSpeakingFlow.asStateFlow()
    private var pendingMessage: String? = null
    private var pendingCallback: (() -> Unit)? = null
    private var lastSpokenPhrase: String = ""
    private var lastSpokenAtMillis: Long = 0L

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
        val perspective = com.nosmith.nova.domain.intelligence.NovaOnnxNluEngine.buildPerspectiveTexts(
            originalTranscript = taskTitle,
            storedTask = taskTitle
        )
        speakText(perspective.alarmAnnouncement, onFinished)
    }

    fun speakResponse(response: String, onFinished: (() -> Unit)? = null) {
        val clean = response.trim()
        if (clean.isEmpty()) {
            onFinished?.invoke()
            return
        }
        speakText(clean, onFinished)
    }

    private fun speakText(phrase: String, onFinished: (() -> Unit)?) {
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

    private fun formatSpokenReminder(rawTitle: String): String {
        val clean = rawTitle.trim().trimEnd('.', '!', '?')
        return clean
    }

    fun testVoice(onFinished: (() -> Unit)? = null) {
        announceReminder("Review system deployment", onFinished)
    }

    fun auditVoices(): NovaVoiceAudit {
        val engine = tts ?: return NovaVoiceAudit(
            enginePackage = "uninitialized",
            totalEnglishVoices = 0,
            offlineMaleCount = 0,
            offlineFemaleCount = 0,
            activeVoiceName = null,
            activeVoiceIsOffline = false,
            activeMatchesProfileGender = false
        )
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
            .filter { it.locale.language == "en" }
        val offlineMale = voices.count {
            !it.isNetworkConnectionRequired && classifyGender(it) == NovaVoiceGender.MALE
        }
        val offlineFemale = voices.count {
            !it.isNetworkConnectionRequired && classifyGender(it) == NovaVoiceGender.FEMALE
        }
        val active = runCatching { engine.voice }.getOrNull()
        val profile = preferences.getTtsVoiceProfile()
        return NovaVoiceAudit(
            enginePackage = engine.defaultEngine ?: "system",
            totalEnglishVoices = voices.size,
            offlineMaleCount = offlineMale,
            offlineFemaleCount = offlineFemale,
            activeVoiceName = active?.name,
            activeVoiceIsOffline = active?.isNetworkConnectionRequired == false,
            activeMatchesProfileGender = active != null && classifyGender(active) == profile.targetGender
        )
    }

    fun getAvailableVoices(): List<NovaTtsVoiceOption> {
        val engine = tts ?: return emptyList()
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        return voices
            .filter { it.locale.language == "en" }
            .sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )
            .distinctBy { it.name }
            .take(12)
            .map { voice ->
                val gender = classifyGender(voice)
                val genderTag = when (gender) {
                    NovaVoiceGender.MALE -> "MALE"
                    NovaVoiceGender.FEMALE -> "FEMALE"
                    NovaVoiceGender.UNKNOWN -> "STD"
                }
                val netTag = if (voice.isNetworkConnectionRequired) "NET" else "OFFLINE"
                val region = voice.locale.country.ifEmpty { "EN" }
                NovaTtsVoiceOption(
                    name = voice.name,
                    label = "$genderTag • $region • $netTag (${voice.name.takeLast(10)})",
                    gender = gender,
                    isLocal = !voice.isNetworkConnectionRequired
                )
            }
    }

    fun stop() {
        pendingMessage = null
        pendingCallback = null
        isSpeaking.set(false)
        _isSpeakingFlow.value = false
        tts?.stop()
    }

    private fun configureEngine() {
        val engine = tts ?: return
        val selectedLang = preferences.getLanguage()
        val targetLocale = selectedLang.tag?.let { Locale.forLanguageTag(it) } ?: run {
            val def = Locale.getDefault()
            if (def.language in setOf("en", "te", "hi")) def else Locale.US
        }
        val avail = runCatching { engine.isLanguageAvailable(targetLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (avail >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = targetLocale
        } else if (selectedLang.tag == null) {
            engine.language = Locale.US
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setSpeechRate(preferences.getTtsSpeechRate().coerceIn(0.65f, 1.20f))
        engine.setPitch(preferences.getTtsPitch().coerceIn(0.80f, 1.15f))
        if (targetLocale.language == "en") {
            selectProfileVoice(engine)
        }
    }

    fun isLanguageSupported(language: com.nosmith.nova.domain.model.NovaLanguage): Boolean {
        val tag = language.tag ?: return true
        val engine = tts ?: return false
        val avail = runCatching { engine.isLanguageAvailable(Locale.forLanguageTag(tag)) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return avail >= TextToSpeech.LANG_AVAILABLE
    }

    private fun selectProfileVoice(engine: TextToSpeech) {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (voices.isEmpty()) return

        val preferredName = preferences.getTtsVoiceName()
        val explicit = preferredName?.let { name -> voices.firstOrNull { it.name == name } }
        if (explicit != null) {
            engine.voice = explicit
            return
        }

        val profile = preferences.getTtsVoiceProfile()
        val englishVoices = voices.filter { it.locale.language == "en" }
        val matchingGender = englishVoices.filter { classifyGender(it) == profile.targetGender }

        // Prefer offline matching-gender voice; never silently fall back to opposite gender
        val chosen = matchingGender
            .sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenByDescending { it.locale.country == "GB" || it.locale.country == "US" }
            )
            .firstOrNull()

        if (chosen != null) {
            engine.voice = chosen
        }
    }

    private fun classifyGender(voice: Voice): NovaVoiceGender {
        val n = voice.name.lowercase(Locale.ROOT)
        val isMale = n.contains("male") || n.contains("-tpd-") || n.contains("-iom-") ||
            n.contains("-iol-") || n.contains("-gbd-") || n.contains("-rjs-") ||
            n.contains("-end-") || n.contains("-ene-") || n.contains("-aud-") ||
            n.contains("-inm-")
        if (isMale) return NovaVoiceGender.MALE

        val isFemale = n.contains("female") || n.contains("-tpf-") || n.contains("-sfg-") ||
            n.contains("-iob-") || n.contains("-tpc-") || n.contains("-gba-") ||
            n.contains("-gbc-") || n.contains("-ena-") || n.contains("-enc-") ||
            n.contains("-iog-") || n.contains("-inf-")
        if (isFemale) return NovaVoiceGender.FEMALE

        return NovaVoiceGender.UNKNOWN
    }

    @Synchronized
    private fun speakNow(phrase: String, onFinished: (() -> Unit)?) {
        val engine = tts ?: run {
            onFinished?.invoke()
            return
        }
        val nowMs = System.currentTimeMillis()
        // Deduplicate rapid double-triggers of the exact same utterance within 800ms
        if (phrase == lastSpokenPhrase && nowMs - lastSpokenAtMillis < 800L && isSpeaking.get()) {
            onFinished?.invoke()
            return
        }
        lastSpokenPhrase = phrase
        lastSpokenAtMillis = nowMs
        if (isSpeaking.get()) {
            engine.stop()
        }
        configureEngine()
        val selectedLang = preferences.getLanguage()
        if (selectedLang.tag != null && !isLanguageSupported(selectedLang)) {
            // Never silently read Telugu/Hindi text with an unrelated English voice
            val hasNonAscii = phrase.any { it.code > 127 }
            if (hasNonAscii) {
                onFinished?.invoke()
                return
            }
        }
        val utteranceId = "nova_${System.currentTimeMillis()}"
        isSpeaking.set(true)
        _isSpeakingFlow.value = true
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) {
                    isSpeaking.set(false)
                    _isSpeakingFlow.value = false
                    onFinished?.invoke()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) {
                    isSpeaking.set(false)
                    _isSpeakingFlow.value = false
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
