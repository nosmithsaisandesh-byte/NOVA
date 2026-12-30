package com.nosmith.nova.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.audio.NovaSoundEffect
import com.nosmith.nova.domain.intelligence.NovaIntelligenceEngine
import com.nosmith.nova.domain.intelligence.NovaIntent
import com.nosmith.nova.domain.intelligence.NovaOnnxNluEngine
import com.nosmith.nova.domain.intelligence.VoiceConversationContext
import com.nosmith.nova.domain.model.NovaLanguage
import com.nosmith.nova.domain.model.ParsedVoiceCommand
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.notification.NovaVoiceProfile
import com.nosmith.nova.ui.components.NovaToastMessage
import com.nosmith.nova.voice.NovaSpeechEngine
import com.nosmith.nova.voice.SpeechState
import com.nosmith.nova.voice.WakeWordService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class NovaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as NovaApplication
    private val repository = app.repository
    private val preferences = app.preferences
    private val speechEngine = NovaSpeechEngine(application)
    val haptics = app.haptics
    val soundEngine = app.soundEngine

    val reminders: StateFlow<List<Reminder>> = repository.observeAllReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeAlert: StateFlow<Reminder?> = repository.observeActiveAlert()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val masterEnabled: StateFlow<Boolean> = preferences.masterEnabled
    val wakeWordEnabled: StateFlow<Boolean> = preferences.wakeWordEnabled
    val ttsEnabled: StateFlow<Boolean> = preferences.ttsEnabled
    val sfxEnabled: StateFlow<Boolean> = preferences.sfxEnabled
    val sfxVolume: StateFlow<Float> = preferences.sfxVolume
    val hapticsEnabled: StateFlow<Boolean> = preferences.hapticsEnabled
    val hapticIntensity: StateFlow<Float> = preferences.hapticIntensity
    val reducedMotion: StateFlow<Boolean> = preferences.reducedMotion
    val ttsVoiceProfile: StateFlow<NovaVoiceProfile> = preferences.ttsVoiceProfile
    val ttsSpeechRate: StateFlow<Float> = preferences.ttsSpeechRate
    val ttsPitch: StateFlow<Float> = preferences.ttsPitch
    val ttsVoiceName: StateFlow<String?> = preferences.ttsVoiceName
    val repeatIntervalSeconds: StateFlow<Int> = preferences.repeatIntervalSeconds
    val assistantName: StateFlow<String> = preferences.assistantName
    val wakePhrase: StateFlow<String> = preferences.wakePhrase
    val language: StateFlow<NovaLanguage> = preferences.language
    val themePreset: StateFlow<com.nosmith.nova.domain.model.NovaThemePreset> = preferences.themePreset
    val customAccentArgb: StateFlow<Long> = preferences.customAccentArgb
    val darkGraphiteSurface: StateFlow<Boolean> = preferences.darkGraphiteSurface
    val wakeSensitivity: StateFlow<com.nosmith.nova.domain.model.NovaWakeSensitivity> = preferences.wakeSensitivity
    val orbStyle: StateFlow<com.nosmith.nova.domain.model.NovaOrbStyle> = preferences.orbStyle
    val orbScale: StateFlow<Float> = preferences.orbScale
    val orbGlowStrength: StateFlow<Float> = preferences.orbGlowStrength
    val motionIntensity: StateFlow<com.nosmith.nova.domain.model.NovaMotionIntensity> = preferences.motionIntensity
    val motionBlurStrength: StateFlow<com.nosmith.nova.domain.model.NovaBlurStrength> = preferences.motionBlurStrength
    val animSpeed: StateFlow<com.nosmith.nova.domain.model.NovaAnimSpeed> = preferences.animSpeed
    val ambientMode: StateFlow<com.nosmith.nova.domain.model.NovaAmbientMode> = preferences.ambientMode
    val batteryFriendlyMode: StateFlow<Boolean> = preferences.batteryFriendlyMode
    val compactVoiceLayout: StateFlow<Boolean> = preferences.compactVoiceLayout
    val assistantSetupDismissed: StateFlow<Boolean> = preferences.assistantSetupDismissed
    val preAlertSeconds: StateFlow<Int> = preferences.preAlertSeconds
    val greetingsEnabled: StateFlow<Boolean> = preferences.greetingsEnabled
    val personalityMode: StateFlow<com.nosmith.nova.domain.intelligence.NovaPersonalityMode> = preferences.personalityMode
    val userName: StateFlow<String> = preferences.userName
    val eyeShape: StateFlow<com.nosmith.nova.domain.model.NovaEyeShape> = preferences.eyeShape
    val blinkCadence: StateFlow<com.nosmith.nova.domain.model.NovaBlinkCadence> = preferences.blinkCadence
    val isTtsSpeaking: StateFlow<Boolean> = app.announcer.isSpeakingFlow
    val memories: StateFlow<List<com.nosmith.nova.data.db.MemoryEntity>> = app.memoryRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())
    val archivedMemories: StateFlow<List<com.nosmith.nova.data.db.MemoryEntity>> = app.memoryRepository.observeArchived()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())
    val speechState: StateFlow<SpeechState> = speechEngine.state

    private val _isVoiceOverlayVisible = MutableStateFlow(false)
    val isVoiceOverlayVisible: StateFlow<Boolean> = _isVoiceOverlayVisible.asStateFlow()

    private val _voiceClarification = MutableStateFlow<String?>(null)
    val voiceClarification: StateFlow<String?> = _voiceClarification.asStateFlow()

    private val _extractedTaskHint = MutableStateFlow<String?>(null)
    val extractedTaskHint: StateFlow<String?> = _extractedTaskHint.asStateFlow()

    private val _pendingVoiceCommand = MutableStateFlow<ParsedVoiceCommand?>(null)
    val pendingVoiceCommand: StateFlow<ParsedVoiceCommand?> = _pendingVoiceCommand.asStateFlow()

    private val _isVoiceConfirmed = MutableStateFlow(false)
    val isVoiceConfirmed: StateFlow<Boolean> = _isVoiceConfirmed.asStateFlow()

    private val _detectedLanguageLabel = MutableStateFlow<String?>(null)
    val detectedLanguageLabel: StateFlow<String?> = _detectedLanguageLabel.asStateFlow()

    private val _toasts = MutableStateFlow<List<NovaToastMessage>>(emptyList())
    val toasts: StateFlow<List<NovaToastMessage>> = _toasts.asStateFlow()

    private var lastTranscript = ""
    private var lastTranscriptAt = 0L
    private var lastVoiceTapAt = 0L
    private var conversationContext: VoiceConversationContext? = null
    private var isConfirmingVoice = false

    init {
        viewModelScope.launch {
            speechEngine.state.collect { state ->
                when (state) {
                    is SpeechState.Listening -> {
                        if (!state.detectedLanguageLabel.isNullOrBlank()) {
                            _detectedLanguageLabel.value = state.detectedLanguageLabel
                        }
                    }
                    is SpeechState.Result -> {
                        _detectedLanguageLabel.value = state.detectedLanguage?.displayLabel
                        handleVoiceTranscript(state.text)
                    }
                    else -> Unit
                }
            }
        }
    }

    fun startVoiceCapture() {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastVoiceTapAt < 350L) return
        lastVoiceTapAt = nowMs
        if (_isVoiceOverlayVisible.value && speechState.value is SpeechState.Listening) {
            return
        }
        // Release WakeWord mic ownership cleanly before opening VAI SpeechRecognizer
        if (preferences.isWakeWordEnabled()) {
            WakeWordService.pauseMic(app)
        }
        haptics.pulseVoiceActivate()
        soundEngine.play(NovaSoundEffect.MIC_ON)
        _voiceClarification.value = null
        _extractedTaskHint.value = null
        _pendingVoiceCommand.value = null
        _isVoiceConfirmed.value = false
        _detectedLanguageLabel.value = null
        isConfirmingVoice = false
        _isVoiceOverlayVisible.value = true
        speechEngine.reset()
        speechEngine.startListening(
            languageTag = preferences.getLanguage().tag,
            biasingStrings = listOf(preferences.getWakePhrase(), preferences.getAssistantName())
        )
    }

    fun stopVoiceCapture() {
        haptics.pulseMicOff()
        soundEngine.play(NovaSoundEffect.MIC_OFF)
        speechEngine.stopListening()
    }

    fun dismissVoiceOverlay() {
        haptics.pulseMicOff()
        soundEngine.play(NovaSoundEffect.MIC_OFF)
        _isVoiceOverlayVisible.value = false
        _voiceClarification.value = null
        _extractedTaskHint.value = null
        _pendingVoiceCommand.value = null
        _isVoiceConfirmed.value = false
        isConfirmingVoice = false
        conversationContext = null
        speechEngine.reset()
        if (preferences.isWakeWordEnabled() && preferences.isMasterEnabled()) {
            WakeWordService.resumeMic(app)
        }
    }

    fun maybeSpeakLaunchGreeting() {
        if (app.hasGreetedThisLaunch) return
        if (!preferences.isMasterEnabled() || !preferences.isGreetingsEnabled()) return
        if (speechState.value is SpeechState.Listening || activeAlert.value != null) return
        app.hasGreetedThisLaunch = true
        val greeting = com.nosmith.nova.domain.intelligence.NovaPersonalityEngine.pickLaunchGreeting(
            now = ZonedDateTime.now(ZoneId.systemDefault()),
            mode = preferences.getPersonalityMode(),
            userName = preferences.getUserName()
        )
        pushToast(greeting.uppercase())
        if (preferences.isTtsEnabled()) {
            app.announcer.speakResponse(greeting)
        }
    }

    fun confirmPendingVoiceCommand() {
        if (isConfirmingVoice) return
        val cmd = _pendingVoiceCommand.value ?: return
        val scheduledMillis = cmd.scheduledDateTime.toInstant().toEpochMilli()
        if (scheduledMillis <= System.currentTimeMillis()) {
            haptics.pulseError()
            soundEngine.play(NovaSoundEffect.INTERRUPTED)
            _voiceClarification.value = "Time already passed. Specify a future time."
            _pendingVoiceCommand.value = null
            pushToast("TIME ALREADY PASSED // SELECT FUTURE TIME", isError = true)
            return
        }
        isConfirmingVoice = true
        viewModelScope.launch {
            val result = runCatching {
                repository.createReminder(
                    title = cmd.taskTitle,
                    scheduledAtMillis = scheduledMillis,
                    timezoneId = cmd.scheduledDateTime.zone.id
                )
            }
            if (result.isFailure) {
                isConfirmingVoice = false
                haptics.pulseError()
                soundEngine.play(NovaSoundEffect.INTERRUPTED)
                pushToast(result.exceptionOrNull()?.message?.uppercase() ?: "FAILED TO ARM REMINDER", isError = true)
                return@launch
            }
            val timeLabel = cmd.scheduledDateTime.format(DateTimeFormatter.ofPattern("MMM dd HH:mm"))
            _isVoiceConfirmed.value = true
            haptics.pulseSuccess()
            soundEngine.play(NovaSoundEffect.SUCCESS)
            pushToast("ARMED: ${cmd.taskTitle} @ $timeLabel")
            delay(900L)
            _isVoiceOverlayVisible.value = false
            _pendingVoiceCommand.value = null
            _isVoiceConfirmed.value = false
            isConfirmingVoice = false
            speechEngine.reset()
            if (preferences.isWakeWordEnabled() && preferences.isMasterEnabled()) {
                WakeWordService.start(app)
            }
        }
    }

    private fun handleVoiceTranscript(transcript: String) {
        val nowMs = System.currentTimeMillis()
        if (transcript.equals(lastTranscript, ignoreCase = true) && nowMs - lastTranscriptAt < 3_000L) {
            return
        }
        lastTranscript = transcript
        lastTranscriptAt = nowMs

        // Check local Memory NLU first (explicit SAVE / RETRIEVE / UPDATE / DELETE / LIST)
        val memCmd = com.nosmith.nova.domain.intelligence.NovaMemoryParser.parse(
            rawInput = transcript,
            assistantName = preferences.getAssistantName(),
            wakePhrase = preferences.getWakePhrase()
        )
        if (memCmd != null) {
            handleMemoryVoiceCommand(memCmd)
            return
        }

        val casualReply = com.nosmith.nova.domain.intelligence.NovaPersonalityEngine.matchCasualConversation(
            rawText = transcript,
            assistantName = preferences.getAssistantName(),
            wakePhrase = preferences.getWakePhrase()
        )
        if (casualReply != null) {
            soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
            _isVoiceOverlayVisible.value = true
            _voiceClarification.value = casualReply
            _pendingVoiceCommand.value = null
            _isVoiceConfirmed.value = false
            if (preferences.isTtsEnabled()) app.announcer.speakResponse(casualReply)
            pushToast(casualReply.uppercase())
            return
        }

        val now = ZonedDateTime.now(ZoneId.systemDefault())
        // Primary on-device ONNX NLU inference (Intent + BIO Slot Tagging)
        val onnxPrediction = app.onnxNlu.predict(transcript)
        if (onnxPrediction != null) {
            android.util.Log.i(
                "NovaOnnxNlu",
                "intent=${onnxPrediction.intent}(${"%.2f".format(onnxPrediction.intentConfidence)}) " +
                    "task='${onnxPrediction.extractedTask}' time='${onnxPrediction.extractedTime}' " +
                    "latency=${"%.2f".format(onnxPrediction.inferenceLatencyMs)}ms"
            )
        }
        val turn = NovaIntelligenceEngine.interpret(
            rawText = transcript,
            now = now,
            activeContext = conversationContext,
            nowMillis = nowMs,
            assistantName = preferences.getAssistantName(),
            wakePhrase = preferences.getWakePhrase()
        )
        conversationContext = turn.updatedContext
        // If ONNX extracted a clean task where deterministic fallback missed it, enrich safely
        val rawInterp = turn.interpretation
        val interp = if (rawInterp.cleanTaskTitle.isNullOrBlank() &&
            onnxPrediction != null &&
            onnxPrediction.intentConfidence >= 0.65f &&
            !onnxPrediction.extractedTask.isNullOrBlank()
        ) {
            rawInterp.copy(cleanTaskTitle = onnxPrediction.extractedTask)
        } else {
            rawInterp
        }

        when (interp.intent) {
            NovaIntent.WAKE_ONLY -> {
                soundEngine.play(NovaSoundEffect.LISTENING)
                _voiceClarification.value = null
                _extractedTaskHint.value = null
                _pendingVoiceCommand.value = null
                speechEngine.startListening(preferences.getLanguage().tag)
            }

            NovaIntent.CANCEL_PENDING -> {
                soundEngine.play(NovaSoundEffect.CANCEL)
                if (preferences.isTtsEnabled()) {
                    app.announcer.speakResponse("Cancelled.")
                }
                dismissVoiceOverlay()
            }

            NovaIntent.QUERY_TODAY -> {
                val today = now.toLocalDate()
                val todays = reminders.value.filter { !it.isCompleted && it.isEnabled }.filter { r ->
                    java.time.Instant.ofEpochMilli(r.scheduledAtMillis).atZone(now.zone).toLocalDate() == today
                }
                val summary = if (todays.isEmpty()) {
                    "You have no reminders scheduled for today."
                } else {
                    val items = todays.take(4).joinToString(", ") { r ->
                        val t = java.time.Instant.ofEpochMilli(r.scheduledAtMillis).atZone(now.zone)
                            .format(DateTimeFormatter.ofPattern("h:mm a"))
                        "${r.title} at $t"
                    }
                    "You have ${todays.size} reminder${if (todays.size == 1) "" else "s"} today: $items."
                }
                _voiceClarification.value = summary
                _extractedTaskHint.value = null
                _pendingVoiceCommand.value = null
                if (preferences.isTtsEnabled()) {
                    app.announcer.speakResponse(summary)
                }
            }

            NovaIntent.CANCEL_EXISTING -> {
                val q = interp.targetQuery.orEmpty().lowercase()
                val match = reminders.value.firstOrNull {
                    !it.isCompleted && it.title.lowercase().contains(q)
                }
                if (match != null) {
                    terminateReminder(match.id)
                    val msg = "Cancelled reminder: ${match.title}."
                    _voiceClarification.value = msg
                    if (preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                } else {
                    val msg = "No active reminder found matching $q."
                    _voiceClarification.value = msg
                    haptics.pulseError()
                    if (preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                }
            }

            NovaIntent.UPDATE_EXISTING -> {
                val zdt = interp.scheduledDateTime
                val latest = reminders.value.filter { !it.isCompleted }.maxByOrNull { it.createdAtMillis }
                if (zdt != null && latest != null) {
                    updateReminder(latest.id, latest.title, zdt.toInstant().toEpochMilli())
                    val msg = "Updated ${latest.title} to ${zdt.format(DateTimeFormatter.ofPattern("h:mm a"))}."
                    _voiceClarification.value = msg
                    if (preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                } else {
                    val msg = "No active reminder found to update."
                    _voiceClarification.value = msg
                    haptics.pulseError()
                    if (preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                }
            }

            NovaIntent.CONFIRM_PENDING -> {
                val zdt = interp.scheduledDateTime
                val title = interp.cleanTaskTitle
                if (zdt != null && title != null) {
                    _pendingVoiceCommand.value = ParsedVoiceCommand(
                        rawText = transcript,
                        taskTitle = title,
                        scheduledDateTime = zdt,
                        isRelativeDuration = false,
                        isTimeAmbiguous = false
                    )
                    confirmPendingVoiceCommand()
                    if (preferences.isTtsEnabled()) {
                        app.announcer.speakResponse(interp.spokenResponse)
                    }
                }
            }

            else -> {
                if (interp.isComplete && interp.cleanTaskTitle != null && interp.scheduledDateTime != null) {
                    soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
                    haptics.pulseButtonPress()
                    _pendingVoiceCommand.value = ParsedVoiceCommand(
                        rawText = transcript,
                        taskTitle = interp.cleanTaskTitle,
                        scheduledDateTime = interp.scheduledDateTime,
                        isRelativeDuration = false,
                        isTimeAmbiguous = false,
                        confidenceNote = interp.recurrenceRule ?: interp.contextNote
                    )
                    _voiceClarification.value = null
                    _extractedTaskHint.value = null
                    _isVoiceConfirmed.value = false
                    if (preferences.isTtsEnabled()) {
                        app.announcer.speakResponse(interp.spokenResponse)
                    }
                } else {
                    haptics.pulseError()
                    _voiceClarification.value = interp.spokenResponse
                    _extractedTaskHint.value = interp.cleanTaskTitle
                    _pendingVoiceCommand.value = null
                    _isVoiceConfirmed.value = false
                    if (preferences.isTtsEnabled()) {
                        app.announcer.speakResponse(interp.spokenResponse)
                    }
                }
            }
        }
    }

    fun createManualReminder(title: String, scheduledAtMillis: Long): Boolean {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            haptics.pulseError()
            pushToast("TASK TITLE REQUIRED", isError = true)
            return false
        }
        if (scheduledAtMillis <= System.currentTimeMillis()) {
            haptics.pulseError()
            soundEngine.play(NovaSoundEffect.INTERRUPTED)
            pushToast("SELECT A FUTURE TIME", isError = true)
            return false
        }
        viewModelScope.launch {
            val result = runCatching {
                repository.createReminder(
                    title = trimmed,
                    scheduledAtMillis = scheduledAtMillis,
                    timezoneId = ZoneId.systemDefault().id
                )
            }
            if (result.isFailure) {
                haptics.pulseError()
                soundEngine.play(NovaSoundEffect.INTERRUPTED)
                pushToast(result.exceptionOrNull()?.message?.uppercase() ?: "FAILED TO ARM REMINDER", isError = true)
                return@launch
            }
            haptics.pulseSuccess()
            soundEngine.play(NovaSoundEffect.SUCCESS)
            pushToast("ARMED: $trimmed")
            _isVoiceConfirmed.value = true
            delay(2000L)
            _isVoiceConfirmed.value = false
        }
        return true
    }

    fun terminateReminder(id: Long) {
        viewModelScope.launch {
            repository.terminateReminder(id)
            haptics.pulseSuccess()
            soundEngine.play(NovaSoundEffect.CANCEL)
            pushToast("REMINDER TERMINATED // ALARMS CANCELLED")
        }
    }

    fun updateReminder(id: Long, title: String, scheduledAtMillis: Long) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        if (scheduledAtMillis <= System.currentTimeMillis()) {
            haptics.pulseError()
            soundEngine.play(NovaSoundEffect.INTERRUPTED)
            pushToast("SELECT A FUTURE TIME", isError = true)
            return
        }
        viewModelScope.launch {
            val result = runCatching {
                repository.updateReminder(
                    id = id,
                    title = trimmed,
                    scheduledAtMillis = scheduledAtMillis,
                    timezoneId = ZoneId.systemDefault().id
                )
            }
            if (result.isFailure) {
                haptics.pulseError()
                pushToast(result.exceptionOrNull()?.message?.uppercase() ?: "UPDATE FAILED", isError = true)
                return@launch
            }
            haptics.pulseSuccess()
            soundEngine.play(NovaSoundEffect.SUCCESS)
            pushToast("UPDATED: $trimmed")
        }
    }

    fun toggleReminderEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setReminderEnabled(id, enabled)
            if (enabled) haptics.pulseSwitchOn() else haptics.pulseSwitchOff()
            pushToast(if (enabled) "REMINDER ARMED" else "REMINDER PAUSED")
        }
    }

    fun completeReminder(id: Long) {
        viewModelScope.launch {
            val ok = repository.completeReminder(id)
            if (ok) {
                haptics.pulseSuccess()
                soundEngine.play(NovaSoundEffect.SUCCESS)
                pushToast("TASK COMPLETED // ALERTS TERMINATED")
            } else {
                haptics.pulseError()
                pushToast("CANNOT COMPLETE BEFORE SCHEDULED TIME", isError = true)
            }
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            repository.deleteReminder(id)
            haptics.pulseButtonPress()
            pushToast("REMINDER DELETED")
        }
    }

    fun clearCompleted() {
        viewModelScope.launch {
            repository.clearCompleted()
            haptics.pulseButtonPress()
            pushToast("COMPLETED HISTORY PURGED")
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        if (enabled) haptics.pulseSwitchOn() else haptics.pulseSwitchOff()
        viewModelScope.launch {
            repository.setMasterSystemEnabled(enabled)
            if (!enabled && preferences.isWakeWordEnabled()) {
                preferences.setWakeWordEnabled(false)
                WakeWordService.stop(app)
            }
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        if (enabled) haptics.pulseSwitchOn() else haptics.pulseSwitchOff()
        preferences.setWakeWordEnabled(enabled)
        if (enabled) {
            WakeWordService.start(app)
        } else {
            WakeWordService.stop(app)
        }
    }

    fun setTtsEnabled(enabled: Boolean) {
        if (enabled) haptics.pulseSwitchOn() else haptics.pulseSwitchOff()
        preferences.setTtsEnabled(enabled)
    }

    fun setSfxEnabled(enabled: Boolean) {
        if (enabled) haptics.pulseSwitchOn() else haptics.pulseSwitchOff()
        preferences.setSfxEnabled(enabled)
    }

    fun setSfxVolume(volume: Float) {
        preferences.setSfxVolume(volume)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        preferences.setHapticsEnabled(enabled)
        if (enabled) haptics.pulseSwitchOn()
    }

    fun setHapticIntensity(intensity: Float) {
        preferences.setHapticIntensity(intensity)
    }

    fun setReducedMotion(enabled: Boolean) {
        if (enabled) haptics.pulseSwitchOn() else haptics.pulseSwitchOff()
        preferences.setReducedMotion(enabled)
    }

    fun setTtsVoiceProfile(profile: NovaVoiceProfile) {
        haptics.pulseButtonPress()
        preferences.setTtsVoiceProfile(profile)
    }

    fun setTtsSpeechRate(rate: Float) {
        preferences.setTtsSpeechRate(rate)
    }

    fun setTtsPitch(pitch: Float) {
        preferences.setTtsPitch(pitch)
    }

    fun setTtsVoiceName(voiceName: String?) {
        haptics.pulseTick()
        preferences.setTtsVoiceName(voiceName)
    }

    fun getAvailableVoices() = app.announcer.getAvailableVoices()

    fun auditVoices() = app.announcer.auditVoices()

    fun testVoice() {
        haptics.pulseButtonPress()
        app.announcer.testVoice()
    }

    fun setRepeatIntervalSeconds(seconds: Int) {
        haptics.pulseTick()
        preferences.setRepeatIntervalSeconds(seconds)
        pushToast("REPEAT GAP SET TO ${seconds}S")
    }

    fun snoozeReminder(id: Long, minutes: Int) {
        viewModelScope.launch {
            val snoozed = repository.snoozeReminder(id, minutes)
            if (snoozed != null) {
                haptics.pulseSuccess()
                soundEngine.play(NovaSoundEffect.SNOOZE)
                val phrase = com.nosmith.nova.domain.intelligence.NovaPersonalityEngine.pickSnoozePhrase()
                if (preferences.isTtsEnabled()) app.announcer.speakResponse(phrase)
                pushToast("SNOOZED +${minutes}M: ${snoozed.title}")
            }
        }
    }

    fun setAssistantName(name: String) {
        if (preferences.setAssistantName(name)) {
            haptics.pulseTick()
            pushToast("IDENTITY UPDATED: ${preferences.getAssistantName().uppercase()}")
        } else {
            haptics.pulseError()
            pushToast("ASSISTANT NAME CANNOT BE BLANK", isError = true)
        }
    }

    fun setWakePhrase(phrase: String) {
        if (preferences.setWakePhrase(phrase)) {
            haptics.pulseTick()
            if (preferences.isWakeWordEnabled()) {
                WakeWordService.stop(app)
                WakeWordService.start(app)
            }
            pushToast("WAKE CALL UPDATED: ${preferences.getWakePhrase()}")
        } else {
            haptics.pulseError()
            pushToast("WAKE PHRASE CANNOT BE BLANK", isError = true)
        }
    }

    fun resetAssistantIdentity() {
        preferences.resetAssistantIdentity()
        haptics.pulseButtonPress()
        pushToast("RESET TO NOVA / HEY NOVA")
    }

    fun setLanguage(lang: NovaLanguage) {
        haptics.pulseTick()
        preferences.setLanguage(lang)
        val ttsReady = app.announcer.isLanguageSupported(lang)
        if (!ttsReady && lang.tag != null) {
            pushToast("${lang.displayName} TTS PACK MISSING — CHECK SPEECH SETTINGS", isError = true)
        } else {
            pushToast("LANGUAGE: ${lang.displayName.uppercase()}")
        }
    }

    fun isLanguageSupported(lang: NovaLanguage): Boolean = app.announcer.isLanguageSupported(lang)

    fun setThemePreset(preset: com.nosmith.nova.domain.model.NovaThemePreset) {
        haptics.pulseTick()
        preferences.setThemePreset(preset)
        pushToast("THEME: ${preset.displayName.uppercase()}")
    }

    fun setCustomAccentArgb(argb: Long) {
        haptics.pulseTick()
        preferences.setCustomAccentArgb(argb)
        pushToast("CUSTOM ACCENT APPLIED")
    }

    fun setDarkGraphiteSurface(enabled: Boolean) {
        haptics.pulseTick()
        preferences.setDarkGraphiteSurface(enabled)
        pushToast(if (enabled) "SURFACE: DARK GRAPHITE" else "SURFACE: TRUE BLACK")
    }

    fun resetTheme() {
        haptics.pulseButtonPress()
        preferences.resetTheme()
        pushToast("THEME RESET TO NOSMITH RED")
    }

    fun setWakeSensitivity(sensitivity: com.nosmith.nova.domain.model.NovaWakeSensitivity) {
        haptics.pulseTick()
        preferences.setWakeSensitivity(sensitivity)
        pushToast("WAKE SENSITIVITY: ${sensitivity.displayName.uppercase()}")
    }

    fun setOrbStyle(style: com.nosmith.nova.domain.model.NovaOrbStyle) {
        haptics.pulseTick()
        preferences.setOrbStyle(style)
        pushToast("ORB STYLE: ${style.displayName.uppercase()}")
    }

    fun setOrbScale(scale: Float) {
        preferences.setOrbScale(scale)
    }

    fun setOrbGlowStrength(glow: Float) {
        preferences.setOrbGlowStrength(glow)
    }

    fun setMotionIntensity(intensity: com.nosmith.nova.domain.model.NovaMotionIntensity) {
        haptics.pulseTick()
        preferences.setMotionIntensity(intensity)
        pushToast("MOTION: ${intensity.displayName.uppercase()}")
    }

    fun setMotionBlurStrength(blur: com.nosmith.nova.domain.model.NovaBlurStrength) {
        haptics.pulseTick()
        preferences.setMotionBlurStrength(blur)
        pushToast("MOTION BLUR: ${blur.displayName.uppercase()}")
    }

    fun setAnimSpeed(speed: com.nosmith.nova.domain.model.NovaAnimSpeed) {
        haptics.pulseTick()
        preferences.setAnimSpeed(speed)
        pushToast("ANIM SPEED: ${speed.displayName.uppercase()}")
    }

    fun setAmbientMode(mode: com.nosmith.nova.domain.model.NovaAmbientMode) {
        haptics.pulseTick()
        preferences.setAmbientMode(mode)
        pushToast("AMBIENT: ${mode.displayName.uppercase()}")
    }

    fun setBatteryFriendlyMode(enabled: Boolean) {
        haptics.pulseTick()
        preferences.setBatteryFriendlyMode(enabled)
        pushToast(if (enabled) "BATTERY-FRIENDLY MODE ON" else "BATTERY-FRIENDLY MODE OFF")
    }

    fun setCompactVoiceLayout(enabled: Boolean) {
        haptics.pulseTick()
        preferences.setCompactVoiceLayout(enabled)
    }

    fun dismissAssistantSetup() {
        preferences.setAssistantSetupDismissed(true)
    }

    fun setHapticPreset(preset: com.nosmith.nova.domain.model.NovaHapticPreset) {
        preferences.setHapticPreset(preset)
        if (preset.enabled) haptics.pulseTick()
        pushToast("HAPTICS: ${preset.displayName.uppercase()}")
    }

    fun setSfxPreset(preset: com.nosmith.nova.domain.model.NovaSfxPreset) {
        preferences.setSfxPreset(preset)
        if (preset.enabled) soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
        pushToast("SFX: ${preset.displayName.uppercase()}")
    }

    fun resetPersonalisation() {
        haptics.pulseButtonPress()
        preferences.resetPersonalisation()
        pushToast("PERSONALISATION RESET TO NOVA DEFAULTS")
    }

    fun setUserName(name: String) {
        if (preferences.setUserName(name)) {
            haptics.pulseSuccess()
            pushToast("PREFERRED NAME SAVED: ${name.trim().uppercase()}")
        } else {
            haptics.pulseError()
            pushToast("ENTER A VALID NAME", isError = true)
        }
    }

    fun clearUserName() {
        preferences.clearUserName()
        haptics.pulseButtonPress()
        pushToast("PREFERRED NAME CLEARED")
    }

    fun setGreetingsEnabled(enabled: Boolean) {
        preferences.setGreetingsEnabled(enabled)
        haptics.pulseSwitchOn()
    }

    fun setPersonalityMode(mode: com.nosmith.nova.domain.intelligence.NovaPersonalityMode) {
        preferences.setPersonalityMode(mode)
        haptics.pulseButtonPress()
        pushToast("PERSONALITY: ${mode.displayName.uppercase()}")
    }

    fun setEyeShape(shape: com.nosmith.nova.domain.model.NovaEyeShape) {
        preferences.setEyeShape(shape)
        haptics.pulseButtonPress()
        pushToast("EYE SHAPE: ${shape.displayName.uppercase()}")
    }

    fun setBlinkCadence(cadence: com.nosmith.nova.domain.model.NovaBlinkCadence) {
        preferences.setBlinkCadence(cadence)
        haptics.pulseButtonPress()
        pushToast("BLINK CADENCE: ${cadence.displayName.uppercase()}")
    }

    fun setPreAlertSeconds(seconds: Int) {
        preferences.setPreAlertSeconds(seconds)
    }

    fun saveManualMemory(subject: String, content: String, category: String? = null) {
        viewModelScope.launch {
            val verb = if (subject.trim().endsWith("s") && !subject.trim().endsWith("ss")) "are" else "is"
            val normContent = com.nosmith.nova.domain.intelligence.NovaMemoryParser.normalizeToUserPerspective(content)
            val statement = "Your ${subject.trim()} $verb $normContent."
            app.memoryRepository.saveOrUpdate(subject, normContent, statement, category = category)
            haptics.pulseSuccess()
            pushToast("SAVED: ${subject.uppercase()}")
        }
    }

    fun updateManualMemory(id: Long, subject: String, content: String, category: String? = null) {
        viewModelScope.launch {
            val verb = if (subject.trim().endsWith("s") && !subject.trim().endsWith("ss")) "are" else "is"
            val normContent = com.nosmith.nova.domain.intelligence.NovaMemoryParser.normalizeToUserPerspective(content)
            val statement = "Your ${subject.trim()} $verb $normContent."
            app.memoryRepository.updateById(id, subject, normContent, statement, category = category)
            haptics.pulseSuccess()
            pushToast("MEMORY UPDATED.")
        }
    }

    fun archiveMemory(id: Long) {
        viewModelScope.launch {
            app.memoryRepository.setArchived(id, true)
            haptics.pulseButtonPress()
        }
    }

    fun restoreMemory(id: Long) {
        viewModelScope.launch {
            app.memoryRepository.setArchived(id, false)
            haptics.pulseSuccess()
            pushToast("MEMORY RESTORED")
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            if (app.memoryRepository.deleteById(id)) {
                haptics.pulseButtonPress()
                pushToast("MEMORY DELETED.")
            }
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            app.memoryRepository.deleteAll()
            haptics.pulseButtonPress()
            pushToast("ALL LOCAL MEMORIES WIPED")
        }
    }

    private fun handleMemoryVoiceCommand(cmd: com.nosmith.nova.domain.intelligence.ParsedMemoryCommand) {
        viewModelScope.launch {
            _isVoiceOverlayVisible.value = true
            when (cmd.intent) {
                com.nosmith.nova.domain.intelligence.MemoryIntentType.SAVE,
                com.nosmith.nova.domain.intelligence.MemoryIntentType.UPDATE -> {
                    val res = app.memoryRepository.saveOrUpdate(
                        subject = cmd.subject,
                        content = cmd.content,
                        fullStatement = cmd.normalizedStatement
                    )
                    val msg = if (res is com.nosmith.nova.data.repository.MemorySaveResult.Updated) {
                        "Memory updated."
                    } else {
                        "Saved."
                    }
                    soundEngine.play(NovaSoundEffect.SUCCESS)
                    haptics.pulseSuccess()
                    _voiceClarification.value = "$msg ${cmd.normalizedStatement}"
                    _pendingVoiceCommand.value = null
                    _isVoiceConfirmed.value = true
                    if (preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                    pushToast(msg.uppercase())
                }
                com.nosmith.nova.domain.intelligence.MemoryIntentType.RETRIEVE -> {
                    val msg = when (val lookup = app.memoryRepository.retrieve(cmd.subject)) {
                        is com.nosmith.nova.data.repository.MemoryLookupResult.Found -> lookup.memory.fullStatement
                        is com.nosmith.nova.data.repository.MemoryLookupResult.Ambiguous ->
                            "Multiple memories match ${cmd.subject}: ${lookup.candidates.joinToString(", ") { it.subjectDisplay }}. Which one?"
                        is com.nosmith.nova.data.repository.MemoryLookupResult.NotFound ->
                            "I don't have a saved memory for ${cmd.subject}."
                    }
                    soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
                    _voiceClarification.value = msg
                    _pendingVoiceCommand.value = null
                    if (preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                }
                com.nosmith.nova.domain.intelligence.MemoryIntentType.DELETE -> {
                    val deleted = app.memoryRepository.deleteByQuery(cmd.subject)
                    val msg = if (deleted != null) {
                        "Memory deleted."
                    } else {
                        "No saved memory found for ${cmd.subject}."
                    }
                    soundEngine.play(NovaSoundEffect.CANCEL)
                    _voiceClarification.value = msg
                    _pendingVoiceCommand.value = null
                    if (preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                }
                com.nosmith.nova.domain.intelligence.MemoryIntentType.LIST -> {
                    val all = app.memoryRepository.getAll()
                    val msg = if (all.isEmpty()) {
                        "You have no saved memories."
                    } else {
                        "I remember ${all.size} items: ${all.take(5).joinToString("; ") { it.fullStatement }}"
                    }
                    _voiceClarification.value = msg
                    _pendingVoiceCommand.value = null
                    if (preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                }
            }
        }
    }

    fun emergencySilence() {
        haptics.cancel()
        app.soundEngine.stop()
        app.announcer.stop()
        val intent = android.content.Intent(app, com.nosmith.nova.scheduler.NovaAlertService::class.java).apply {
            action = com.nosmith.nova.scheduler.NovaAlertService.ACTION_EMERGENCY_SILENCE
        }
        runCatching { app.startService(intent) }
        pushToast("EMERGENCY SILENCE EXECUTED")
    }

    fun canScheduleExactAlarms(): Boolean = app.scheduler.canScheduleExactAlarms()

    fun pushToast(title: String, isError: Boolean = false) {
        val id = System.currentTimeMillis() + (_toasts.value.size * 7L)
        val item = NovaToastMessage(id = id, title = title, isError = isError)
        _toasts.value = (_toasts.value + item).takeLast(3)
        viewModelScope.launch {
            delay(3200L)
            dismissToast(id)
        }
    }

    fun dismissToast(id: Long) {
        _toasts.value = _toasts.value.filterNot { it.id == id }
    }

    override fun onCleared() {
        speechEngine.destroy()
        super.onCleared()
    }
}
