package com.nosmith.nova.assistant

import android.content.Context
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.audio.NovaSoundEffect
import com.nosmith.nova.domain.model.ParsedVoiceCommand
import com.nosmith.nova.domain.parser.VoiceCommandParser
import com.nosmith.nova.domain.parser.VoiceParseOutcome
import com.nosmith.nova.ui.hud.AlertHud
import com.nosmith.nova.ui.overlay.FloatingVoiceHud
import com.nosmith.nova.ui.theme.NovaTheme
import com.nosmith.nova.voice.NovaSpeechEngine
import com.nosmith.nova.voice.SpeechState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Renders NOVA's translucent FloatingVoiceHud directly inside the Android system assistant overlay.
 */
class NovaVoiceInteractionSession(context: Context) :
    VoiceInteractionSession(context),
    LifecycleOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var speechEngine: NovaSpeechEngine
    private var pendingCommand by mutableStateOf<ParsedVoiceCommand?>(null)
    private var clarificationPrompt by mutableStateOf<String?>(null)
    private var extractedTaskHint by mutableStateOf<String?>(null)
    private var isConfirmed by mutableStateOf(false)
    private var lastTranscript = ""
    private var lastTranscriptAt = 0L

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        speechEngine = NovaSpeechEngine(context)

        val app = context.applicationContext as NovaApplication
        sessionScope.launch {
            speechEngine.state.collect { state ->
                if (state is SpeechState.Result) {
                    val nowMs = System.currentTimeMillis()
                    if (state.text.equals(lastTranscript, ignoreCase = true) && nowMs - lastTranscriptAt < 3_000L) {
                        return@collect
                    }
                    lastTranscript = state.text
                    lastTranscriptAt = nowMs

                    val now = ZonedDateTime.now(ZoneId.systemDefault())
                    when (val outcome = VoiceCommandParser.parseOutcome(state.text, now)) {
                        VoiceParseOutcome.WakeOnly -> {
                            app.soundEngine.play(NovaSoundEffect.LISTENING)
                            clarificationPrompt = null
                            extractedTaskHint = null
                            pendingCommand = null
                            speechEngine.startListening()
                        }

                        is VoiceParseOutcome.NeedsClarification -> {
                            app.haptics.pulseError()
                            clarificationPrompt = outcome.reason
                            extractedTaskHint = outcome.extractedTask
                            pendingCommand = null
                            isConfirmed = false
                        }

                        is VoiceParseOutcome.Parsed -> {
                            app.soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
                            app.haptics.pulseButtonPress()
                            pendingCommand = outcome.command
                            clarificationPrompt = null
                            extractedTaskHint = null
                            isConfirmed = false
                        }
                    }
                }
            }
        }
    }

    override fun onCreateContentView(): View {
        val app = context.applicationContext as NovaApplication
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@NovaVoiceInteractionSession)
            setViewTreeSavedStateRegistryOwner(this@NovaVoiceInteractionSession)
            setContent {
                NovaTheme {
                    val speechState by speechEngine.state.collectAsStateWithLifecycle()
                    val activeAlert by app.repository.observeActiveAlert()
                        .collectAsStateWithLifecycle(initialValue = null)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Transparent)
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (activeAlert != null) {
                                AlertHud(
                                    reminder = activeAlert!!,
                                    onComplete = {
                                        sessionScope.launch {
                                            app.repository.completeReminder(activeAlert!!.id)
                                        }
                                    }
                                )
                            }
                            FloatingVoiceHud(
                                visible = true,
                                speechState = speechState,
                                pendingCommand = pendingCommand,
                                clarificationPrompt = clarificationPrompt,
                                extractedTaskHint = extractedTaskHint,
                                isConfirmed = isConfirmed,
                                onConfirmCommand = {
                                    val cmd = pendingCommand ?: return@FloatingVoiceHud
                                    sessionScope.launch {
                                        app.repository.createReminder(
                                            title = cmd.taskTitle,
                                            scheduledAtMillis = cmd.scheduledDateTime.toInstant().toEpochMilli(),
                                            timezoneId = cmd.scheduledDateTime.zone.id
                                        )
                                        isConfirmed = true
                                        app.haptics.pulseSuccess()
                                        app.soundEngine.play(NovaSoundEffect.SUCCESS)
                                        delay(900L)
                                        finish()
                                    }
                                },
                                onRetry = {
                                    clarificationPrompt = null
                                    extractedTaskHint = null
                                    pendingCommand = null
                                    isConfirmed = false
                                    app.soundEngine.play(NovaSoundEffect.MIC_ON)
                                    speechEngine.startListening()
                                },
                                onDismiss = {
                                    app.soundEngine.play(NovaSoundEffect.MIC_OFF)
                                    app.haptics.pulseMicOff()
                                    finish()
                                }
                            )
                        }
                    }
                }
            }
        }
        return composeView
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        val app = context.applicationContext as NovaApplication
        app.haptics.pulseVoiceActivate()
        app.soundEngine.play(NovaSoundEffect.MIC_ON)
        pendingCommand = null
        clarificationPrompt = null
        extractedTaskHint = null
        isConfirmed = false
        speechEngine.startListening()
    }

    override fun onHide() {
        speechEngine.stopListening()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onHide()
    }

    override fun onDestroy() {
        speechEngine.destroy()
        sessionScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }
}
