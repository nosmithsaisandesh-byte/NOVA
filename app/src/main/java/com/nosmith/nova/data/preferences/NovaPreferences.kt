package com.nosmith.nova.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.nosmith.nova.domain.model.NovaLanguage
import com.nosmith.nova.domain.model.NovaThemePreset
import com.nosmith.nova.domain.model.NovaWakeSensitivity
import com.nosmith.nova.notification.NovaVoiceProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-only user control flags for NOVA 4.0.
 */
class NovaPreferences(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences("nova_controls", Context.MODE_PRIVATE)

    private val _masterEnabled = MutableStateFlow(prefs.getBoolean(KEY_MASTER_ENABLED, true))
    val masterEnabled: StateFlow<Boolean> = _masterEnabled.asStateFlow()

    private val _wakeWordEnabled = MutableStateFlow(prefs.getBoolean(KEY_WAKE_WORD_ENABLED, false))
    val wakeWordEnabled: StateFlow<Boolean> = _wakeWordEnabled.asStateFlow()

    private val _ttsEnabled = MutableStateFlow(prefs.getBoolean(KEY_TTS_ENABLED, true))
    val ttsEnabled: StateFlow<Boolean> = _ttsEnabled.asStateFlow()

    private val _sfxEnabled = MutableStateFlow(prefs.getBoolean(KEY_SFX_ENABLED, true))
    val sfxEnabled: StateFlow<Boolean> = _sfxEnabled.asStateFlow()

    private val _sfxVolume = MutableStateFlow(prefs.getFloat(KEY_SFX_VOLUME, 0.85f))
    val sfxVolume: StateFlow<Float> = _sfxVolume.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(prefs.getBoolean(KEY_HAPTICS_ENABLED, true))
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _hapticIntensity = MutableStateFlow(prefs.getFloat(KEY_HAPTIC_INTENSITY, 0.85f))
    val hapticIntensity: StateFlow<Float> = _hapticIntensity.asStateFlow()

    private val _reducedMotion = MutableStateFlow(prefs.getBoolean(KEY_REDUCED_MOTION, false))
    val reducedMotion: StateFlow<Boolean> = _reducedMotion.asStateFlow()

    private val _ttsVoiceProfile = MutableStateFlow(
        runCatching {
            NovaVoiceProfile.valueOf(
                prefs.getString(KEY_TTS_VOICE_PROFILE, NovaVoiceProfile.MALE_COMPOSED.name)
                    ?: NovaVoiceProfile.MALE_COMPOSED.name
            )
        }.getOrDefault(NovaVoiceProfile.MALE_COMPOSED)
    )
    val ttsVoiceProfile: StateFlow<NovaVoiceProfile> = _ttsVoiceProfile.asStateFlow()

    private val _ttsSpeechRate = MutableStateFlow(
        prefs.getFloat(KEY_TTS_SPEECH_RATE, NovaVoiceProfile.MALE_COMPOSED.defaultRate)
    )
    val ttsSpeechRate: StateFlow<Float> = _ttsSpeechRate.asStateFlow()

    private val _ttsPitch = MutableStateFlow(
        prefs.getFloat(KEY_TTS_PITCH, NovaVoiceProfile.MALE_COMPOSED.defaultPitch)
    )
    val ttsPitch: StateFlow<Float> = _ttsPitch.asStateFlow()

    private val _ttsVoiceName = MutableStateFlow(prefs.getString(KEY_TTS_VOICE_NAME, null))
    val ttsVoiceName: StateFlow<String?> = _ttsVoiceName.asStateFlow()

    private val _repeatIntervalSeconds = MutableStateFlow(
        prefs.getInt(KEY_REPEAT_INTERVAL_SECONDS, DEFAULT_REPEAT_INTERVAL_SECONDS).coerceIn(1, 120)
    )
    val repeatIntervalSeconds: StateFlow<Int> = _repeatIntervalSeconds.asStateFlow()

    private val _assistantName = MutableStateFlow(
        normalizeIdentity(prefs.getString(KEY_ASSISTANT_NAME, DEFAULT_ASSISTANT_NAME), DEFAULT_ASSISTANT_NAME)
    )
    val assistantName: StateFlow<String> = _assistantName.asStateFlow()

    private val _wakePhrase = MutableStateFlow(
        normalizeIdentity(prefs.getString(KEY_WAKE_PHRASE, DEFAULT_WAKE_PHRASE), DEFAULT_WAKE_PHRASE)
    )
    val wakePhrase: StateFlow<String> = _wakePhrase.asStateFlow()

    private val _language = MutableStateFlow(
        NovaLanguage.fromName(prefs.getString(KEY_LANGUAGE, NovaLanguage.AUTO.name))
    )
    val language: StateFlow<NovaLanguage> = _language.asStateFlow()

    private val _themePreset = MutableStateFlow(
        NovaThemePreset.fromName(prefs.getString(KEY_THEME_PRESET, NovaThemePreset.NOSMITH_RED.name))
    )
    val themePreset: StateFlow<NovaThemePreset> = _themePreset.asStateFlow()

    private val _customAccentArgb = MutableStateFlow(
        prefs.getLong(KEY_CUSTOM_ACCENT_ARGB, NovaThemePreset.NOSMITH_RED.primaryArgb)
    )
    val customAccentArgb: StateFlow<Long> = _customAccentArgb.asStateFlow()

    private val _darkGraphiteSurface = MutableStateFlow(
        prefs.getBoolean(KEY_DARK_GRAPHITE_SURFACE, false)
    )
    val darkGraphiteSurface: StateFlow<Boolean> = _darkGraphiteSurface.asStateFlow()

    private val _wakeSensitivity = MutableStateFlow(
        NovaWakeSensitivity.fromName(prefs.getString(KEY_WAKE_SENSITIVITY, NovaWakeSensitivity.BALANCED.name))
    )
    val wakeSensitivity: StateFlow<NovaWakeSensitivity> = _wakeSensitivity.asStateFlow()

    fun isMasterEnabled(): Boolean = _masterEnabled.value
    fun setMasterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
        _masterEnabled.value = enabled
    }

    fun isWakeWordEnabled(): Boolean = _wakeWordEnabled.value
    fun setWakeWordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_WORD_ENABLED, enabled).apply()
        _wakeWordEnabled.value = enabled
    }

    fun isTtsEnabled(): Boolean = _ttsEnabled.value
    fun setTtsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_ENABLED, enabled).apply()
        _ttsEnabled.value = enabled
    }

    fun isSfxEnabled(): Boolean = _sfxEnabled.value
    fun setSfxEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SFX_ENABLED, enabled).apply()
        _sfxEnabled.value = enabled
    }

    fun getSfxVolume(): Float = _sfxVolume.value
    fun setSfxVolume(volume: Float) {
        val clamped = volume.coerceIn(0.25f, 1.0f)
        prefs.edit().putFloat(KEY_SFX_VOLUME, clamped).apply()
        _sfxVolume.value = clamped
    }

    fun isHapticsEnabled(): Boolean = _hapticsEnabled.value
    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
        _hapticsEnabled.value = enabled
    }

    fun getHapticIntensity(): Float = _hapticIntensity.value
    fun setHapticIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0.40f, 1.0f)
        prefs.edit().putFloat(KEY_HAPTIC_INTENSITY, clamped).apply()
        _hapticIntensity.value = clamped
    }

    fun isReducedMotion(): Boolean = _reducedMotion.value
    fun setReducedMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_MOTION, enabled).apply()
        _reducedMotion.value = enabled
    }

    fun getTtsVoiceProfile(): NovaVoiceProfile = _ttsVoiceProfile.value
    fun setTtsVoiceProfile(profile: NovaVoiceProfile) {
        prefs.edit()
            .putString(KEY_TTS_VOICE_PROFILE, profile.name)
            .putFloat(KEY_TTS_SPEECH_RATE, profile.defaultRate)
            .putFloat(KEY_TTS_PITCH, profile.defaultPitch)
            .putString(KEY_TTS_VOICE_NAME, null)
            .apply()
        _ttsVoiceProfile.value = profile
        _ttsSpeechRate.value = profile.defaultRate
        _ttsPitch.value = profile.defaultPitch
        _ttsVoiceName.value = null
    }

    fun getTtsSpeechRate(): Float = _ttsSpeechRate.value
    fun setTtsSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.65f, 1.20f)
        prefs.edit().putFloat(KEY_TTS_SPEECH_RATE, clamped).apply()
        _ttsSpeechRate.value = clamped
    }

    fun getTtsPitch(): Float = _ttsPitch.value
    fun setTtsPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.80f, 1.15f)
        prefs.edit().putFloat(KEY_TTS_PITCH, clamped).apply()
        _ttsPitch.value = clamped
    }

    fun getTtsVoiceName(): String? = _ttsVoiceName.value
    fun setTtsVoiceName(voiceName: String?) {
        prefs.edit().putString(KEY_TTS_VOICE_NAME, voiceName).apply()
        _ttsVoiceName.value = voiceName
    }

    fun getRepeatIntervalSeconds(): Int = _repeatIntervalSeconds.value
    fun setRepeatIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(1, 120)
        prefs.edit().putInt(KEY_REPEAT_INTERVAL_SECONDS, clamped).apply()
        _repeatIntervalSeconds.value = clamped
    }

    fun getAssistantName(): String = _assistantName.value
    fun setAssistantName(name: String): Boolean {
        val normalized = normalizeWhitespace(name)
        if (normalized.isEmpty()) return false
        prefs.edit().putString(KEY_ASSISTANT_NAME, normalized).apply()
        _assistantName.value = normalized
        return true
    }

    fun getWakePhrase(): String = _wakePhrase.value
    fun setWakePhrase(phrase: String): Boolean {
        val normalized = normalizeWhitespace(phrase)
        if (normalized.isEmpty()) return false
        prefs.edit().putString(KEY_WAKE_PHRASE, normalized).apply()
        _wakePhrase.value = normalized
        return true
    }

    fun resetAssistantIdentity() {
        prefs.edit()
            .putString(KEY_ASSISTANT_NAME, DEFAULT_ASSISTANT_NAME)
            .putString(KEY_WAKE_PHRASE, DEFAULT_WAKE_PHRASE)
            .apply()
        _assistantName.value = DEFAULT_ASSISTANT_NAME
        _wakePhrase.value = DEFAULT_WAKE_PHRASE
    }

    fun getLanguage(): NovaLanguage = _language.value
    fun setLanguage(lang: NovaLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, lang.name).apply()
        _language.value = lang
    }

    fun getThemePreset(): NovaThemePreset = _themePreset.value
    fun setThemePreset(preset: NovaThemePreset) {
        prefs.edit().putString(KEY_THEME_PRESET, preset.name).apply()
        _themePreset.value = preset
    }

    fun getCustomAccentArgb(): Long = _customAccentArgb.value
    fun setCustomAccentArgb(argb: Long) {
        val opaque = argb or (0xFFL shl 24)
        prefs.edit()
            .putString(KEY_THEME_PRESET, NovaThemePreset.CUSTOM.name)
            .putLong(KEY_CUSTOM_ACCENT_ARGB, opaque)
            .apply()
        _themePreset.value = NovaThemePreset.CUSTOM
        _customAccentArgb.value = opaque
    }

    fun isDarkGraphiteSurface(): Boolean = _darkGraphiteSurface.value
    fun setDarkGraphiteSurface(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_GRAPHITE_SURFACE, enabled).apply()
        _darkGraphiteSurface.value = enabled
    }

    fun resetTheme() {
        prefs.edit()
            .putString(KEY_THEME_PRESET, NovaThemePreset.NOSMITH_RED.name)
            .putLong(KEY_CUSTOM_ACCENT_ARGB, NovaThemePreset.NOSMITH_RED.primaryArgb)
            .putBoolean(KEY_DARK_GRAPHITE_SURFACE, false)
            .apply()
        _themePreset.value = NovaThemePreset.NOSMITH_RED
        _customAccentArgb.value = NovaThemePreset.NOSMITH_RED.primaryArgb
        _darkGraphiteSurface.value = false
    }

    fun getWakeSensitivity(): NovaWakeSensitivity = _wakeSensitivity.value
    fun setWakeSensitivity(sensitivity: NovaWakeSensitivity) {
        prefs.edit().putString(KEY_WAKE_SENSITIVITY, sensitivity.name).apply()
        _wakeSensitivity.value = sensitivity
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        _masterEnabled.value = true
        _wakeWordEnabled.value = false
        _ttsEnabled.value = true
        _sfxEnabled.value = true
        _sfxVolume.value = 0.85f
        _hapticsEnabled.value = true
        _hapticIntensity.value = 0.85f
        _reducedMotion.value = false
        _ttsVoiceProfile.value = NovaVoiceProfile.MALE_COMPOSED
        _ttsSpeechRate.value = NovaVoiceProfile.MALE_COMPOSED.defaultRate
        _ttsPitch.value = NovaVoiceProfile.MALE_COMPOSED.defaultPitch
        _ttsVoiceName.value = null
        _repeatIntervalSeconds.value = DEFAULT_REPEAT_INTERVAL_SECONDS
        _assistantName.value = DEFAULT_ASSISTANT_NAME
        _wakePhrase.value = DEFAULT_WAKE_PHRASE
        _language.value = NovaLanguage.AUTO
        _themePreset.value = NovaThemePreset.NOSMITH_RED
        _customAccentArgb.value = NovaThemePreset.NOSMITH_RED.primaryArgb
        _darkGraphiteSurface.value = false
        _wakeSensitivity.value = NovaWakeSensitivity.BALANCED
    }

    private fun normalizeWhitespace(input: String): String =
        input.trim().replace(Regex("""\s+"""), " ")

    private fun normalizeIdentity(raw: String?, fallback: String): String {
        val clean = normalizeWhitespace(raw.orEmpty())
        return clean.ifEmpty { fallback }
    }

    companion object {
        const val DEFAULT_REPEAT_INTERVAL_SECONDS = 1
        const val DEFAULT_ASSISTANT_NAME = "NOVA"
        const val DEFAULT_WAKE_PHRASE = "Hey NOVA"
        private const val KEY_MASTER_ENABLED = "master_enabled"
        private const val KEY_WAKE_WORD_ENABLED = "wake_word_enabled"
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_SFX_ENABLED = "sfx_enabled"
        private const val KEY_SFX_VOLUME = "sfx_volume"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_HAPTIC_INTENSITY = "haptic_intensity"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
        private const val KEY_TTS_VOICE_PROFILE = "tts_voice_profile"
        private const val KEY_TTS_SPEECH_RATE = "tts_speech_rate"
        private const val KEY_TTS_PITCH = "tts_pitch"
        private const val KEY_TTS_VOICE_NAME = "tts_voice_name"
        private const val KEY_REPEAT_INTERVAL_SECONDS = "repeat_interval_seconds"
        private const val KEY_ASSISTANT_NAME = "assistant_name"
        private const val KEY_WAKE_PHRASE = "wake_phrase"
        private const val KEY_LANGUAGE = "language_mode"
        private const val KEY_THEME_PRESET = "theme_preset"
        private const val KEY_CUSTOM_ACCENT_ARGB = "custom_accent_argb"
        private const val KEY_DARK_GRAPHITE_SURFACE = "dark_graphite_surface"
        private const val KEY_WAKE_SENSITIVITY = "wake_sensitivity"
    }
}
