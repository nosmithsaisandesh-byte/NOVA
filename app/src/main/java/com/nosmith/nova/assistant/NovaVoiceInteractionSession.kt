package com.nosmith.nova.assistant

import android.content.Context
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.nosmith.nova.domain.parser.VoiceCommandParser
import com.nosmith.nova.ui.hud.NovaAdaptiveHud
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaTheme
import com.nosmith.nova.voice.NovaSpeechEngine
import com.nosmith.nova.voice.SpeechState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Renders NOVA's Adaptive HUD directly inside the Android system assistant overlay.
 * Starts listening immediately on invocation, parses the reminder, and persists it locally.
 */
class NovaVoiceInteractionSession(context: Context) :
    VoiceInteractionSession(context),
    LifecycleOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var speechEngine: NovaSpeechEngine
    private var statusMessage by mutableStateOf<String?>(null)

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
                    val now = ZonedDateTime.now(ZoneId.systemDefault())
                    val parsed = VoiceCommandParser.parse(state.text, now)
                    if (parsed != null) {
                        app.repository.createReminder(
                            title = parsed.taskTitle,
                            scheduledAtMillis = parsed.scheduledDateTime.toInstant().toEpochMilli(),
                            timezoneId = parsed.scheduledDateTime.zone.id
                        )
                        val timeText = parsed.scheduledDateTime.format(
                            DateTimeFormatter.ofPattern("MMM dd, HH:mm")
                        )
                        statusMessage = "LOCKED: \"${parsed.taskTitle}\" @ $timeText"
                    } else {
                        statusMessage = "UNPARSED: \"${state.text}\" — OPEN NOVA FOR MANUAL ENTRY"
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
                    val masterEnabled by app.preferences.masterEnabled
                        .collectAsStateWithLifecycle()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NovaColors.VoidBlack)
                            .border(1.dp, NovaColors.SignalRed)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "NOVA // SYSTEM ASSISTANT",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.SignalRed
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .border(1.dp, NovaColors.BorderDim)
                                    .clickable { finish() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "CLOSE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NovaColors.Muted
                                )
                            }
                        }

                        NovaAdaptiveHud(
                            speechState = speechState,
                            activeAlert = activeAlert,
                            masterEnabled = masterEnabled,
                            onStartListening = {
                                statusMessage = null
                                speechEngine.startListening()
                            },
                            onStopListening = { speechEngine.stopListening() },
                            onDismissError = { speechEngine.reset() },
                            onCompleteAlert = { id ->
                                sessionScope.launch {
                                    app.repository.completeReminder(id)
                                }
                            }
                        )

                        statusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyLarge,
                                color = NovaColors.White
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
        statusMessage = null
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
