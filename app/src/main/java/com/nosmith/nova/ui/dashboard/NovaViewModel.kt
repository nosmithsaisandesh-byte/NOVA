package com.nosmith.nova.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.parser.VoiceCommandParser
import com.nosmith.nova.voice.NovaSpeechEngine
import com.nosmith.nova.voice.SpeechState
import com.nosmith.nova.voice.WakeWordService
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

    val reminders: StateFlow<List<Reminder>> = repository.observeAllReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeAlert: StateFlow<Reminder?> = repository.observeActiveAlert()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val masterEnabled: StateFlow<Boolean> = preferences.masterEnabled
    val wakeWordEnabled: StateFlow<Boolean> = preferences.wakeWordEnabled
    val ttsEnabled: StateFlow<Boolean> = preferences.ttsEnabled
    val ttsSpeechRate: StateFlow<Float> = preferences.ttsSpeechRate
    val ttsVoiceName: StateFlow<String?> = preferences.ttsVoiceName
    val speechState: StateFlow<SpeechState> = speechEngine.state

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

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
        _statusBanner.value = null
        speechEngine.startListening()
    }

    fun stopVoiceCapture() {
        speechEngine.stopListening()
    }

    fun resetVoiceError() {
        speechEngine.reset()
    }

    private suspend fun handleVoiceTranscript(transcript: String) {
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val parsed = VoiceCommandParser.parse(transcript, now)
        if (parsed != null) {
            repository.createReminder(
                title = parsed.taskTitle,
                scheduledAtMillis = parsed.scheduledDateTime.toInstant().toEpochMilli(),
                timezoneId = parsed.scheduledDateTime.zone.id
            )
            val timeLabel = parsed.scheduledDateTime.format(DateTimeFormatter.ofPattern("MMM dd HH:mm"))
            _statusBanner.value = "ARMED: ${parsed.taskTitle} @ $timeLabel"
        } else {
            _statusBanner.value = "COULD NOT PARSE \"$transcript\" — USE MANUAL ENTRY BELOW."
        }
        speechEngine.reset()
    }

    fun createManualReminder(title: String, scheduledAtMillis: Long) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            _statusBanner.value = "TASK TITLE REQUIRED."
            return
        }
        viewModelScope.launch {
            repository.createReminder(
                title = trimmed,
                scheduledAtMillis = scheduledAtMillis,
                timezoneId = ZoneId.systemDefault().id
            )
            _statusBanner.value = "ARMED: $trimmed"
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
            _statusBanner.value = "UPDATED: $trimmed"
        }
    }

    fun toggleReminderEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setReminderEnabled(id, enabled)
        }
    }

    fun completeReminder(id: Long) {
        viewModelScope.launch {
            repository.completeReminder(id)
            _statusBanner.value = "TASK COMPLETED // ALERTS TERMINATED."
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            repository.deleteReminder(id)
        }
    }

    fun clearCompleted() {
        viewModelScope.launch {
            repository.clearCompleted()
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

    fun setTtsSpeechRate(rate: Float) {
        preferences.setTtsSpeechRate(rate)
    }

    fun setTtsVoiceName(voiceName: String?) {
        preferences.setTtsVoiceName(voiceName)
    }

    fun getAvailableLocalVoices() = app.announcer.getAvailableLocalVoices()

    fun testVoice() {
        app.announcer.testVoice()
    }

    fun canScheduleExactAlarms(): Boolean = app.scheduler.canScheduleExactAlarms()

    fun dismissBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        speechEngine.destroy()
        super.onCleared()
    }
}
