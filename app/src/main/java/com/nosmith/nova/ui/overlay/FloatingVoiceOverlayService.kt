package com.nosmith.nova.ui.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.nosmith.nova.domain.parser.VoiceCommandParser
import com.nosmith.nova.domain.parser.VoiceParseOutcome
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
import java.time.format.DateTimeFormatter

/**
 * System-wide floating voice overlay service using TYPE_APPLICATION_OVERLAY.
 * Renders a compact translucent HUD over the active Android screen without replacing it.
 */
class FloatingVoiceOverlayService :
    Service(),
    LifecycleOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var speechEngine: NovaSpeechEngine
    private var overlayView: ComposeView? = null

    private var recognizedCommand by mutableStateOf<String?>(null)
    private var clarificationPrompt by mutableStateOf<String?>(null)
    private var isConfirmed by mutableStateOf(false)
    private var lastProcessedTranscript = ""
    private var lastProcessedAt = 0L

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        speechEngine = NovaSpeechEngine(this)

        val app = applicationContext as NovaApplication
        scope.launch {
            speechEngine.state.collect { state ->
                if (state is SpeechState.Result) {
                    handleTranscript(app, state.text)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISMISS) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        attachOverlayIfNeeded()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        recognizedCommand = null
        clarificationPrompt = null
        isConfirmed = false
        speechEngine.startListening()
        return START_NOT_STICKY
    }

    private fun attachOverlayIfNeeded() {
        if (overlayView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 120
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingVoiceOverlayService)
            setViewTreeSavedStateRegistryOwner(this@FloatingVoiceOverlayService)
            setContent {
                NovaTheme {
                    val speechState by speechEngine.state.collectAsStateWithLifecycle()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Transparent)
                            .padding(horizontal = 16.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            ),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        FloatingVoiceHud(
                            visible = true,
                            speechState = speechState,
                            recognizedCommand = recognizedCommand,
                            clarificationPrompt = clarificationPrompt,
                            isConfirmed = isConfirmed,
                            onRetry = {
                                clarificationPrompt = null
                                recognizedCommand = null
                                isConfirmed = false
                                speechEngine.startListening()
                            },
                            onDismiss = { stopSelf() }
                        )
                    }
                }
            }
        }
        overlayView = view
        windowManager.addView(view, params)
    }

    private suspend fun handleTranscript(app: NovaApplication, text: String) {
        val nowMs = System.currentTimeMillis()
        if (text.equals(lastProcessedTranscript, ignoreCase = true) && nowMs - lastProcessedAt < 3_000L) {
            return
        }
        lastProcessedTranscript = text
        lastProcessedAt = nowMs

        when (val outcome = VoiceCommandParser.parseOutcome(text, ZonedDateTime.now(ZoneId.systemDefault()))) {
            VoiceParseOutcome.WakeOnly -> {
                clarificationPrompt = null
                recognizedCommand = "LISTENING FOR COMMAND..."
                speechEngine.startListening()
            }

            is VoiceParseOutcome.NeedsClarification -> {
                app.haptics.pulseError()
                clarificationPrompt = outcome.reason
                isConfirmed = false
            }

            is VoiceParseOutcome.Parsed -> {
                val cmd = outcome.command
                app.repository.createReminder(
                    title = cmd.taskTitle,
                    scheduledAtMillis = cmd.scheduledDateTime.toInstant().toEpochMilli(),
                    timezoneId = cmd.scheduledDateTime.zone.id
                )
                val timeLabel = cmd.scheduledDateTime.format(DateTimeFormatter.ofPattern("MMM dd HH:mm"))
                recognizedCommand = "${cmd.taskTitle} @ $timeLabel"
                clarificationPrompt = null
                isConfirmed = true
                app.haptics.pulseSuccess()
                delay(1500L)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        speechEngine.destroy()
        overlayView?.let { runCatching { windowManager.removeView(it) } }
        overlayView = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW = "com.nosmith.nova.action.SHOW_VOICE_OVERLAY"
        const val ACTION_DISMISS = "com.nosmith.nova.action.DISMISS_VOICE_OVERLAY"

        fun start(context: Context) {
            val intent = Intent(context, FloatingVoiceOverlayService::class.java).apply {
                action = ACTION_SHOW
            }
            context.startService(intent)
        }
    }
}
