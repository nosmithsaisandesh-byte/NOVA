package com.nosmith.nova.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.nosmith.nova.domain.model.NovaAmbientMode
import com.nosmith.nova.domain.model.NovaAnimSpeed
import com.nosmith.nova.domain.model.NovaBlurStrength
import com.nosmith.nova.domain.model.NovaHapticPreset
import com.nosmith.nova.domain.model.NovaLanguage
import com.nosmith.nova.domain.model.NovaMotionIntensity
import com.nosmith.nova.domain.model.NovaOrbStyle
import com.nosmith.nova.domain.model.NovaSfxPreset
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

    private val _orbStyle = MutableStateFlow(
        NovaOrbStyle.fromName(prefs.getString(KEY_ORB_STYLE, NovaOrbStyle.CLASSIC.name))
    )
    val orbStyle: StateFlow<NovaOrbStyle> = _orbStyle.asStateFlow()

    private val _orbScale = MutableStateFlow(
        prefs.getFloat(KEY_ORB_SCALE, 1.0f).coerceIn(0.65f, 1.45f)
    )
    val orbScale: StateFlow<Float> = _orbScale.asStateFlow()

    private val _orbGlowStrength = MutableStateFlow(
        prefs.getFloat(KEY_ORB_GLOW, 1.0f).coerceIn(0.35f, 1.50f)
    )
    val orbGlowStrength: StateFlow<Float> = _orbGlowStrength.asStateFlow()

    private val _motionIntensity = MutableStateFlow(
        NovaMotionIntensity.fromName(prefs.getString(KEY_MOTION_INTENSITY, NovaMotionIntensity.BALANCED.name))
    )
    val motionIntensity: StateFlow<NovaMotionIntensity> = _motionIntensity.asStateFlow()

    private val _motionBlurStrength = MutableStateFlow(
        NovaBlurStrength.fromName(prefs.getString(KEY_MOTION_BLUR, NovaBlurStrength.MEDIUM.name))
    )
    val motionBlurStrength: StateFlow<NovaBlurStrength> = _motionBlurStrength.asStateFlow()

    private val _animSpeed = MutableStateFlow(
        NovaAnimSpeed.fromName(prefs.getString(KEY_ANIM_SPEED, NovaAnimSpeed.STANDARD.name))
    )
    val animSpeed: StateFlow<NovaAnimSpeed> = _animSpeed.asStateFlow()

    private val _ambientMode = MutableStateFlow(
        NovaAmbientMode.fromName(prefs.getString(KEY_AMBIENT_MODE, NovaAmbientMode.SUBTLE.name))
    )
    val ambientMode: StateFlow<NovaAmbientMode> = _ambientMode.asStateFlow()

    private val _batteryFriendlyMode = MutableStateFlow(
        prefs.getBoolean(KEY_BATTERY_FRIENDLY, false)
    )
    val batteryFriendlyMode: StateFlow<Boolean> = _batteryFriendlyMode.asStateFlow()

    private val _compactVoiceLayout = MutableStateFlow(
        prefs.getBoolean(KEY_COMPACT_VOICE_LAYOUT, false)
    )
    val compactVoiceLayout: StateFlow<Boolean> = _compactVoiceLayout.asStateFlow()

    private val _assistantSetupDismissed = MutableStateFlow(
        prefs.getBoolean(KEY_ASSISTANT_SETUP_DISMISSED, false)
    )
    val assistantSetupDismissed: StateFlow<Boolean> = _assistantSetupDismissed.asStateFlow()

    private val _preAlertSeconds = MutableStateFlow(
        prefs.getInt(KEY_PRE_ALERT_SECONDS, DEFAULT_PRE_ALERT_SECONDS).coerceIn(MIN_PRE_ALERT_SECONDS, MAX_PRE_ALERT_SECONDS)
    )
    val preAlertSeconds: StateFlow<Int> = _preAlertSeconds.asStateFlow()

    private val _greetingsEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_GREETINGS_ENABLED, true)
    )
    val greetingsEnabled: StateFlow<Boolean> = _greetingsEnabled.asStateFlow()

    private val _personalityMode = MutableStateFlow(
        com.nosmith.nova.domain.intelligence.NovaPersonalityMode.fromName(
            prefs.getString(KEY_PERSONALITY_MODE, com.nosmith.nova.domain.intelligence.NovaPersonalityMode.CHILL.name)
        )
    )
    val personalityMode: StateFlow<com.nosmith.nova.domain.intelligence.NovaPersonalityMode> = _personalityMode.asStateFlow()

    private val _userName = MutableStateFlow(
        prefs.getString(KEY_USER_NAME, "")?.trim().orEmpty()
    )
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _eyeShape = MutableStateFlow(
        com.nosmith.nova.domain.model.NovaEyeShape.fromName(
            prefs.getString(KEY_EYE_SHAPE, com.nosmith.nova.domain.model.NovaEyeShape.CYLINDER.name)
        )
    )
    val eyeShape: StateFlow<com.nosmith.nova.domain.model.NovaEyeShape> = _eyeShape.asStateFlow()

    private val _blinkCadence = MutableStateFlow(
        com.nosmith.nova.domain.model.NovaBlinkCadence.fromName(
            prefs.getString(KEY_BLINK_CADENCE, com.nosmith.nova.domain.model.NovaBlinkCadence.NATURAL.name)
        )
    )
    val blinkCadence: StateFlow<com.nosmith.nova.domain.model.NovaBlinkCadence> = _blinkCadence.asStateFlow()

    fun getEyeShape(): com.nosmith.nova.domain.model.NovaEyeShape = _eyeShape.value
    fun setEyeShape(shape: com.nosmith.nova.domain.model.NovaEyeShape) {
        prefs.edit().putString(KEY_EYE_SHAPE, shape.name).apply()
        _eyeShape.value = shape
    }

    fun getBlinkCadence(): com.nosmith.nova.domain.model.NovaBlinkCadence = _blinkCadence.value
    fun setBlinkCadence(cadence: com.nosmith.nova.domain.model.NovaBlinkCadence) {
        prefs.edit().putString(KEY_BLINK_CADENCE, cadence.name).apply()
        _blinkCadence.value = cadence
    }

    fun getUserName(): String = _userName.value
    fun setUserName(raw: String): Boolean {
        val clean = raw.trim().take(32)
        if (clean.isEmpty()) return false
        prefs.edit().putString(KEY_USER_NAME, clean).apply()
        _userName.value = clean
        return true
    }

    fun clearUserName() {
        prefs.edit().remove(KEY_USER_NAME).apply()
        _userName.value = ""
    }

    fun isGreetingsEnabled(): Boolean = _greetingsEnabled.value
    fun setGreetingsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GREETINGS_ENABLED, enabled).apply()
        _greetingsEnabled.value = enabled
    }

    fun getPersonalityMode(): com.nosmith.nova.domain.intelligence.NovaPersonalityMode = _personalityMode.value
    fun setPersonalityMode(mode: com.nosmith.nova.domain.intelligence.NovaPersonalityMode) {
        prefs.edit().putString(KEY_PERSONALITY_MODE, mode.name).apply()
        _personalityMode.value = mode
    }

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

    fun setOrbStyle(style: NovaOrbStyle) {
        prefs.edit().putString(KEY_ORB_STYLE, style.name).apply()
        _orbStyle.value = style
    }

    fun setOrbScale(scale: Float) {
        val clamped = scale.coerceIn(0.65f, 1.45f)
        prefs.edit().putFloat(KEY_ORB_SCALE, clamped).apply()
        _orbScale.value = clamped
    }

    fun setOrbGlowStrength(glow: Float) {
        val clamped = glow.coerceIn(0.35f, 1.50f)
        prefs.edit().putFloat(KEY_ORB_GLOW, clamped).apply()
        _orbGlowStrength.value = clamped
    }

    fun setMotionIntensity(intensity: NovaMotionIntensity) {
        prefs.edit().putString(KEY_MOTION_INTENSITY, intensity.name).apply()
        _motionIntensity.value = intensity
    }

    fun setMotionBlurStrength(blur: NovaBlurStrength) {
        prefs.edit().putString(KEY_MOTION_BLUR, blur.name).apply()
        _motionBlurStrength.value = blur
    }

    fun setAnimSpeed(speed: NovaAnimSpeed) {
        prefs.edit().putString(KEY_ANIM_SPEED, speed.name).apply()
        _animSpeed.value = speed
    }

    fun setAmbientMode(mode: NovaAmbientMode) {
        prefs.edit().putString(KEY_AMBIENT_MODE, mode.name).apply()
        _ambientMode.value = mode
    }

    fun setBatteryFriendlyMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BATTERY_FRIENDLY, enabled).apply()
        _batteryFriendlyMode.value = enabled
    }

    fun setCompactVoiceLayout(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_COMPACT_VOICE_LAYOUT, enabled).apply()
        _compactVoiceLayout.value = enabled
    }

    fun getPreAlertSeconds(): Int = _preAlertSeconds.value
    fun setPreAlertSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(MIN_PRE_ALERT_SECONDS, MAX_PRE_ALERT_SECONDS)
        prefs.edit().putInt(KEY_PRE_ALERT_SECONDS, clamped).apply()
        _preAlertSeconds.value = clamped
    }

    fun setAssistantSetupDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_ASSISTANT_SETUP_DISMISSED, dismissed).apply()
        _assistantSetupDismissed.value = dismissed
    }

    fun setHapticPreset(preset: NovaHapticPreset) {
        prefs.edit()
            .putBoolean(KEY_HAPTICS_ENABLED, preset.enabled)
            .putFloat(KEY_HAPTIC_INTENSITY, preset.intensity)
            .apply()
        _hapticsEnabled.value = preset.enabled
        _hapticIntensity.value = preset.intensity
    }

    fun setSfxPreset(preset: NovaSfxPreset) {
        prefs.edit()
            .putBoolean(KEY_SFX_ENABLED, preset.enabled)
            .putFloat(KEY_SFX_VOLUME, preset.volume)
            .apply()
        _sfxEnabled.value = preset.enabled
        _sfxVolume.value = preset.volume
    }

    fun resetPersonalisation() {
        resetTheme()
        prefs.edit()
            .putString(KEY_ORB_STYLE, NovaOrbStyle.CLASSIC.name)
            .putFloat(KEY_ORB_SCALE, 1.0f)
            .putFloat(KEY_ORB_GLOW, 1.0f)
            .putString(KEY_MOTION_INTENSITY, NovaMotionIntensity.BALANCED.name)
            .putString(KEY_MOTION_BLUR, NovaBlurStrength.MEDIUM.name)
            .putString(KEY_ANIM_SPEED, NovaAnimSpeed.STANDARD.name)
            .putString(KEY_AMBIENT_MODE, NovaAmbientMode.SUBTLE.name)
            .putBoolean(KEY_BATTERY_FRIENDLY, false)
            .putBoolean(KEY_COMPACT_VOICE_LAYOUT, false)
            .apply()
        _orbStyle.value = NovaOrbStyle.CLASSIC
        _orbScale.value = 1.0f
        _orbGlowStrength.value = 1.0f
        _motionIntensity.value = NovaMotionIntensity.BALANCED
        _motionBlurStrength.value = NovaBlurStrength.MEDIUM
        _animSpeed.value = NovaAnimSpeed.STANDARD
        _ambientMode.value = NovaAmbientMode.SUBTLE
        _batteryFriendlyMode.value = false
        _compactVoiceLayout.value = false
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
        _orbStyle.value = NovaOrbStyle.CLASSIC
        _orbScale.value = 1.0f
        _orbGlowStrength.value = 1.0f
        _motionIntensity.value = NovaMotionIntensity.BALANCED
        _motionBlurStrength.value = NovaBlurStrength.MEDIUM
        _animSpeed.value = NovaAnimSpeed.STANDARD
        _ambientMode.value = NovaAmbientMode.SUBTLE
        _batteryFriendlyMode.value = false
        _compactVoiceLayout.value = false
        _assistantSetupDismissed.value = false
        _preAlertSeconds.value = DEFAULT_PRE_ALERT_SECONDS
    }

    private fun normalizeWhitespace(input: String): String =
        input.trim().replace(Regex("""\s+"""), " ")

    private fun normalizeIdentity(raw: String?, fallback: String): String {
        val clean = normalizeWhitespace(raw.orEmpty())
        return clean.ifEmpty { fallback }
    }

    companion object {
        const val DEFAULT_REPEAT_INTERVAL_SECONDS = 1
        const val DEFAULT_PRE_ALERT_SECONDS = 10
        const val MIN_PRE_ALERT_SECONDS = 3
        const val MAX_PRE_ALERT_SECONDS = 60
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
        private const val KEY_ORB_STYLE = "orb_style"
        private const val KEY_ORB_SCALE = "orb_scale"
        private const val KEY_ORB_GLOW = "orb_glow"
        private const val KEY_MOTION_INTENSITY = "motion_intensity"
        private const val KEY_MOTION_BLUR = "motion_blur"
        private const val KEY_ANIM_SPEED = "anim_speed"
        private const val KEY_AMBIENT_MODE = "ambient_mode"
        private const val KEY_BATTERY_FRIENDLY = "battery_friendly"
        private const val KEY_COMPACT_VOICE_LAYOUT = "compact_voice_layout"
        private const val KEY_ASSISTANT_SETUP_DISMISSED = "assistant_setup_dismissed"
        private const val KEY_PRE_ALERT_SECONDS = "pre_alert_seconds"
        private const val KEY_GREETINGS_ENABLED = "greetings_enabled"
        private const val KEY_PERSONALITY_MODE = "personality_mode"
        private const val KEY_USER_NAME = "user_preferred_name"
        private const val KEY_EYE_SHAPE = "orb_eye_shape"
        private const val KEY_BLINK_CADENCE = "orb_blink_cadence"
    }
}
