package com.nosmith.nova.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.parser.VoiceCommandParser
import com.nosmith.nova.domain.parser.VoiceParseOutcome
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

    val reminders: StateFlow<List<Reminder>> = repository.observeAllReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeAlert: StateFlow<Reminder?> = repository.observeActiveAlert()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val masterEnabled: StateFlow<Boolean> = preferences.masterEnabled
    val wakeWordEnabled: StateFlow<Boolean> = preferences.wakeWordEnabled
    val ttsEnabled: StateFlow<Boolean> = preferences.ttsEnabled
    val ttsVoiceProfile: StateFlow<NovaVoiceProfile> = preferences.ttsVoiceProfile
    val ttsSpeechRate: StateFlow<Float> = preferences.ttsSpeechRate
    val ttsPitch: StateFlow<Float> = preferences.ttsPitch
    val ttsVoiceName: StateFlow<String?> = preferences.ttsVoiceName
    val speechState: StateFlow<SpeechState> = speechEngine.state

    private val _isVoiceOverlayVisible = MutableStateFlow(false)
    val isVoiceOverlayVisible: StateFlow<Boolean> = _isVoiceOverlayVisible.asStateFlow()

    private val _voiceClarification = MutableStateFlow<String?>(null)
    val voiceClarification: StateFlow<String?> = _voiceClarification.asStateFlow()

    private val _voiceConfirmedCommand = MutableStateFlow<String?>(null)
    val voiceConfirmedCommand: StateFlow<String?> = _voiceConfirmedCommand.asStateFlow()

    private val _isVoiceConfirmed = MutableStateFlow(false)
    val isVoiceConfirmed: StateFlow<Boolean> = _isVoiceConfirmed.asStateFlow()

    private val _toasts = MutableStateFlow<List<NovaToastMessage>>(emptyList())
    val toasts: StateFlow<List<NovaToastMessage>> = _toasts.asStateFlow()

    private var lastTranscript = ""
    private var lastTranscriptAt = 0L

    init {
        viewModelScope.launch {
            speechEngine.state.collect { state ->
                if (state is SpeechState.Result) {
                    handleVoiceTranscript(state.text)
                }
            }
        }
    }

    fun startVoiceCapture() {
        haptics.pulseButton()
        _voiceClarification.value = null
        _voiceConfirmedCommand.value = null
        _isVoiceConfirmed.value = false
        _isVoiceOverlayVisible.value = true
        speechEngine.startListening()
    }

    fun stopVoiceCapture() {
        haptics.pulseTick()
        speechEngine.stopListening()
    }

    fun dismissVoiceOverlay() {
        haptics.pulseTick()
        _isVoiceOverlayVisible.value = false
        _voiceClarification.value = null
        _voiceConfirmedCommand.value = null
        _isVoiceConfirmed.value = false
        speechEngine.reset()
    }

    private suspend fun handleVoiceTranscript(transcript: String) {
        val nowMs = System.currentTimeMillis()
        if (transcript.equals(lastTranscript, ignoreCase = true) && nowMs - lastTranscriptAt < 3_000L) {
            return
        }
        lastTranscript = transcript
        lastTranscriptAt = nowMs

        val now = ZonedDateTime.now(ZoneId.systemDefault())
        when (val outcome = VoiceCommandParser.parseOutcome(transcript, now)) {
            VoiceParseOutcome.WakeOnly -> {
                _voiceClarification.value = null
                _voiceConfirmedCommand.value = null
                speechEngine.startListening()
            }

            is VoiceParseOutcome.NeedsClarification -> {
                haptics.pulseError()
                _voiceClarification.value = outcome.reason
                _isVoiceConfirmed.value = false
            }

            is VoiceParseOutcome.Parsed -> {
                val parsed = outcome.command
                repository.createReminder(
                    title = parsed.taskTitle,
                    scheduledAtMillis = parsed.scheduledDateTime.toInstant().toEpochMilli(),
                    timezoneId = parsed.scheduledDateTime.zone.id
                )
                val timeLabel = parsed.scheduledDateTime.format(DateTimeFormatter.ofPattern("MMM dd HH:mm"))
                _voiceConfirmedCommand.value = "${parsed.taskTitle} @ $timeLabel"
                _voiceClarification.value = null
                _isVoiceConfirmed.value = true
                haptics.pulseSuccess()
                pushToast("ARMED: ${parsed.taskTitle} @ $timeLabel")
                delay(1400L)
                dismissVoiceOverlay()
            }
        }
    }

    fun createManualReminder(title: String, scheduledAtMillis: Long) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            haptics.pulseError()
            pushToast("TASK TITLE REQUIRED", isError = true)
            return
        }
        viewModelScope.launch {
            repository.createReminder(
                title = trimmed,
                scheduledAtMillis = scheduledAtMillis,
                timezoneId = ZoneId.systemDefault().id
            )
            haptics.pulseSuccess()
            pushToast("ARMED: $trimmed")
        }
    }

    fun updateReminder(id: Long, title: String, scheduledAtMillis: Long) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateReminder(
                id = id,
                title = trimmed,
                scheduledAtMillis = scheduledAtMillis,
                timezoneId = ZoneId.systemDefault().id
            )
            haptics.pulseSuccess()
            pushToast("UPDATED: $trimmed")
        }
    }

    fun toggleReminderEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setReminderEnabled(id, enabled)
            pushToast(if (enabled) "REMINDER ARMED" else "REMINDER PAUSED")
        }
    }

    fun completeReminder(id: Long) {
        viewModelScope.launch {
            val ok = repository.completeReminder(id)
            if (ok) {
                haptics.pulseSuccess()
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
            haptics.pulseButton()
            pushToast("REMINDER DELETED")
        }
    }

    fun clearCompleted() {
        viewModelScope.launch {
            repository.clearCompleted()
            haptics.pulseButton()
            pushToast("COMPLETED HISTORY PURGED")
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMasterSystemEnabled(enabled)
            if (!enabled && preferences.isWakeWordEnabled()) {
                preferences.setWakeWordEnabled(false)
                WakeWordService.stop(app)
            }
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        preferences.setWakeWordEnabled(enabled)
        if (enabled) {
            WakeWordService.start(app)
        } else {
            WakeWordService.stop(app)
        }
    }

    fun setTtsEnabled(enabled: Boolean) {
        preferences.setTtsEnabled(enabled)
    }

    fun setTtsVoiceProfile(profile: NovaVoiceProfile) {
        haptics.pulseButton()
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

    fun isSelectedVoiceNetworkDependent() = app.announcer.isSelectedVoiceNetworkDependent()

    fun testVoice() {
        haptics.pulseButton()
        app.announcer.testVoice()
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
