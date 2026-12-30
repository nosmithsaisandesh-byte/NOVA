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
import com.nosmith.nova.audio.NovaSoundEffect
import com.nosmith.nova.domain.model.ParsedVoiceCommand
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

/**
 * System-wide floating voice overlay service using TYPE_APPLICATION_OVERLAY.
 * Shows extracted task preview with Confirm / Cancel without covering the screen in black.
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

    private var pendingCommand by mutableStateOf<ParsedVoiceCommand?>(null)
    private var clarificationPrompt by mutableStateOf<String?>(null)
    private var extractedTaskHint by mutableStateOf<String?>(null)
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

        val app = applicationContext as NovaApplication
        if (app.preferences.isWakeWordEnabled()) {
            com.nosmith.nova.voice.WakeWordService.pauseMic(this)
        }
        app.announcer.warmup()
        app.haptics.pulseVoiceActivate()
        app.soundEngine.play(NovaSoundEffect.MIC_ON)

        pendingCommand = null
        clarificationPrompt = null
        extractedTaskHint = null
        isConfirmed = false
        speechEngine.reset()
        speechEngine.startListening(
            languageTag = app.preferences.getLanguage().tag,
            biasingStrings = listOf(app.preferences.getWakePhrase(), app.preferences.getAssistantName())
        )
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

        val app = applicationContext as NovaApplication
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingVoiceOverlayService)
            setViewTreeSavedStateRegistryOwner(this@FloatingVoiceOverlayService)
            setContent {
                val themePreset by app.preferences.themePreset.collectAsStateWithLifecycle()
                val customAccentArgb by app.preferences.customAccentArgb.collectAsStateWithLifecycle()
                val darkGraphiteSurface by app.preferences.darkGraphiteSurface.collectAsStateWithLifecycle()
                val orbStyle by app.preferences.orbStyle.collectAsStateWithLifecycle()
                val orbScale by app.preferences.orbScale.collectAsStateWithLifecycle()
                val orbGlow by app.preferences.orbGlowStrength.collectAsStateWithLifecycle()
                val eyeShape by app.preferences.eyeShape.collectAsStateWithLifecycle()
                val blinkCadence by app.preferences.blinkCadence.collectAsStateWithLifecycle()
                val assistantName by app.preferences.assistantName.collectAsStateWithLifecycle()

                NovaTheme(
                    preset = themePreset,
                    customAccentArgb = customAccentArgb,
                    darkGraphiteSurface = darkGraphiteSurface
                ) {
                    val speechState by speechEngine.state.collectAsStateWithLifecycle()
                    val orbState = when {
                        isConfirmed -> com.nosmith.nova.ui.components.NovaOrbState.SUCCESS
                        speechState is SpeechState.Listening -> com.nosmith.nova.ui.components.NovaOrbState.LISTENING
                        speechState is SpeechState.Result -> com.nosmith.nova.ui.components.NovaOrbState.PROCESSING
                        speechState is SpeechState.Error -> com.nosmith.nova.ui.components.NovaOrbState.ERROR
                        else -> com.nosmith.nova.ui.components.NovaOrbState.STANDBY
                    }
                    val rms = (speechState as? SpeechState.Listening)?.rmsLevel ?: 0f
                    val partial = (speechState as? SpeechState.Listening)?.partialText.orEmpty()

                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Transparent)
                            .padding(horizontal = 16.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
                    ) {
                        FloatingVoiceHud(
                            visible = true,
                            speechState = speechState,
                            pendingCommand = pendingCommand,
                            clarificationPrompt = clarificationPrompt,
                            extractedTaskHint = extractedTaskHint,
                            isConfirmed = isConfirmed,
                            onConfirmCommand = { confirmCommand(app) },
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
                                stopSelf()
                            }
                        )
                        com.nosmith.nova.ui.components.NovaVoiceOrb(
                            orbState = orbState,
                            rmsLevel = rms,
                            assistantName = assistantName,
                            size = 128.dp,
                            orbStyle = orbStyle,
                            orbScale = orbScale.coerceIn(0.65f, 1.25f),
                            glowStrength = orbGlow,
                            eyeShape = eyeShape,
                            blinkCadence = blinkCadence,
                            partialText = partial,
                            onClick = {
                                if (speechState is SpeechState.Listening) {
                                    speechEngine.stopListening()
                                } else {
                                    speechEngine.startListening()
                                }
                            }
                        )
                    }
                }
            }
        }
        overlayView = view
        windowManager.addView(view, params)
    }

    private fun handleTranscript(app: NovaApplication, text: String) {
        val nowMs = System.currentTimeMillis()
        if (text.equals(lastProcessedTranscript, ignoreCase = true) && nowMs - lastProcessedAt < 3_000L) {
            return
        }
        lastProcessedTranscript = text
        lastProcessedAt = nowMs

        val turn = com.nosmith.nova.domain.intelligence.NovaIntelligenceEngine.interpret(
            rawText = text,
            now = ZonedDateTime.now(ZoneId.systemDefault()),
            activeContext = null,
            nowMillis = nowMs
        )
        val interp = turn.interpretation
        when (interp.intent) {
            com.nosmith.nova.domain.intelligence.NovaIntent.WAKE_ONLY -> {
                app.soundEngine.play(NovaSoundEffect.LISTENING)
                clarificationPrompt = null
                extractedTaskHint = null
                pendingCommand = null
                speechEngine.startListening()
            }

            else -> {
                if (interp.isComplete && interp.cleanTaskTitle != null && interp.scheduledDateTime != null) {
                    app.soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
                    app.haptics.pulseButtonPress()
                    pendingCommand = ParsedVoiceCommand(
                        rawText = text,
                        taskTitle = interp.cleanTaskTitle,
                        scheduledDateTime = interp.scheduledDateTime,
                        isRelativeDuration = false,
                        isTimeAmbiguous = false
                    )
                    clarificationPrompt = null
                    extractedTaskHint = null
                    isConfirmed = false
                    if (app.preferences.isTtsEnabled()) app.announcer.speakResponse(interp.spokenResponse)
                } else {
                    app.haptics.pulseError()
                    clarificationPrompt = interp.spokenResponse
                    extractedTaskHint = interp.cleanTaskTitle
                    pendingCommand = null
                    isConfirmed = false
                    if (app.preferences.isTtsEnabled()) app.announcer.speakResponse(interp.spokenResponse)
                }
            }
        }
    }

    private fun confirmCommand(app: NovaApplication) {
        val cmd = pendingCommand ?: return
        val scheduledMillis = cmd.scheduledDateTime.toInstant().toEpochMilli()
        if (scheduledMillis <= System.currentTimeMillis()) {
            app.haptics.pulseError()
            clarificationPrompt = "Time already passed. Specify a future time."
            pendingCommand = null
            return
        }
        scope.launch {
            runCatching {
                app.repository.createReminder(
                    title = cmd.taskTitle,
                    scheduledAtMillis = scheduledMillis,
                    timezoneId = cmd.scheduledDateTime.zone.id
                )
            }
            isConfirmed = true
            app.haptics.pulseSuccess()
            app.soundEngine.play(NovaSoundEffect.SUCCESS)
            delay(900L)
            stopSelf()
        }
    }

    override fun onDestroy() {
        speechEngine.destroy()
        val app = applicationContext as NovaApplication
        if (app.preferences.isWakeWordEnabled() && app.preferences.isMasterEnabled()) {
            com.nosmith.nova.voice.WakeWordService.resumeMic(this)
        }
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
