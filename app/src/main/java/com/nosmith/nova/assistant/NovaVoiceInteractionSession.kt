package com.nosmith.nova.assistant

import android.content.Context
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import com.nosmith.nova.domain.intelligence.NovaIntelligenceEngine
import com.nosmith.nova.domain.intelligence.NovaIntent
import com.nosmith.nova.domain.intelligence.VoiceConversationContext
import com.nosmith.nova.domain.model.ParsedVoiceCommand
import com.nosmith.nova.ui.components.NovaOrbState
import com.nosmith.nova.ui.components.NovaVoiceBeam
import com.nosmith.nova.ui.components.NovaVoiceOrb
import com.nosmith.nova.ui.hud.AlertHud
import com.nosmith.nova.ui.overlay.FloatingVoiceHud
import com.nosmith.nova.ui.theme.NovaTheme
import com.nosmith.nova.ui.theme.ProvideNovaMotion
import com.nosmith.nova.ui.theme.novaFastDisplacement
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
    private var isDismissing by mutableStateOf(false)
    private var isSummoning by mutableStateOf(true)
    private var summonToken by mutableStateOf(0)
    private var lastTranscript = ""
    private var lastTranscriptAt = 0L
    private var conversationContext: VoiceConversationContext? = null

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

                    val memCmd = com.nosmith.nova.domain.intelligence.NovaMemoryParser.parse(
                        rawInput = state.text,
                        assistantName = app.preferences.getAssistantName(),
                        wakePhrase = app.preferences.getWakePhrase()
                    )
                    if (memCmd != null) {
                        when (memCmd.intent) {
                            com.nosmith.nova.domain.intelligence.MemoryIntentType.SAVE,
                            com.nosmith.nova.domain.intelligence.MemoryIntentType.UPDATE -> {
                                val res = app.memoryRepository.saveOrUpdate(
                                    subject = memCmd.subject,
                                    content = memCmd.content,
                                    fullStatement = memCmd.normalizedStatement
                                )
                                val msg = if (res is com.nosmith.nova.data.repository.MemorySaveResult.Updated) {
                                    "Memory updated."
                                } else {
                                    "Saved."
                                }
                                app.soundEngine.play(NovaSoundEffect.SUCCESS)
                                app.haptics.pulseSuccess()
                                clarificationPrompt = "$msg ${memCmd.normalizedStatement}"
                                extractedTaskHint = null
                                pendingCommand = null
                                isConfirmed = true
                                if (app.preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                            }
                            com.nosmith.nova.domain.intelligence.MemoryIntentType.RETRIEVE -> {
                                val msg = when (val lookup = app.memoryRepository.retrieve(memCmd.subject)) {
                                    is com.nosmith.nova.data.repository.MemoryLookupResult.Found -> lookup.memory.fullStatement
                                    is com.nosmith.nova.data.repository.MemoryLookupResult.Ambiguous ->
                                        "Multiple memories match ${memCmd.subject}: ${lookup.candidates.joinToString(", ") { it.subjectDisplay }}. Which one?"
                                    is com.nosmith.nova.data.repository.MemoryLookupResult.NotFound ->
                                        "I don't have a saved memory for ${memCmd.subject}."
                                }
                                app.soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
                                clarificationPrompt = msg
                                extractedTaskHint = null
                                pendingCommand = null
                                isConfirmed = false
                                if (app.preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                            }
                            com.nosmith.nova.domain.intelligence.MemoryIntentType.DELETE -> {
                                val deleted = app.memoryRepository.deleteByQuery(memCmd.subject)
                                val msg = if (deleted != null) {
                                    "Memory deleted."
                                } else {
                                    "No saved memory found for ${memCmd.subject}."
                                }
                                app.soundEngine.play(NovaSoundEffect.CANCEL)
                                clarificationPrompt = msg
                                extractedTaskHint = null
                                pendingCommand = null
                                isConfirmed = false
                                if (app.preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                            }
                            com.nosmith.nova.domain.intelligence.MemoryIntentType.LIST -> {
                                val all = app.memoryRepository.getAll()
                                val msg = if (all.isEmpty()) {
                                    "You have no saved memories."
                                } else {
                                    "I remember ${all.size} items: ${all.take(5).joinToString("; ") { it.fullStatement }}"
                                }
                                app.soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
                                clarificationPrompt = msg
                                extractedTaskHint = null
                                pendingCommand = null
                                isConfirmed = false
                                if (app.preferences.isTtsEnabled()) app.announcer.speakResponse(msg)
                            }
                        }
                        return@collect
                    }

                    val casualReply = com.nosmith.nova.domain.intelligence.NovaPersonalityEngine.matchCasualConversation(
                        rawText = state.text,
                        assistantName = app.preferences.getAssistantName(),
                        wakePhrase = app.preferences.getWakePhrase()
                    )
                    if (casualReply != null) {
                        app.soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
                        clarificationPrompt = "Your $casualReply".removePrefix("Your ")
                        extractedTaskHint = null
                        pendingCommand = null
                        isConfirmed = false
                        if (app.preferences.isTtsEnabled()) app.announcer.speakResponse(casualReply)
                        return@collect
                    }

                    val now = ZonedDateTime.now(ZoneId.systemDefault())
                    val turn = NovaIntelligenceEngine.interpret(
                        rawText = state.text,
                        now = now,
                        activeContext = conversationContext,
                        nowMillis = nowMs,
                        assistantName = app.preferences.getAssistantName(),
                        wakePhrase = app.preferences.getWakePhrase()
                    )
                    conversationContext = turn.updatedContext
                    val interp = turn.interpretation

                    when (interp.intent) {
                        NovaIntent.WAKE_ONLY -> {
                            app.soundEngine.play(NovaSoundEffect.LISTENING)
                            clarificationPrompt = null
                            extractedTaskHint = null
                            pendingCommand = null
                            speechEngine.startListening()
                        }

                        NovaIntent.CANCEL_PENDING -> {
                            app.soundEngine.play(NovaSoundEffect.CANCEL)
                            if (app.preferences.isTtsEnabled()) app.announcer.speakResponse("Cancelled.")
                            finish()
                        }

                        else -> {
                            if (interp.isComplete && interp.cleanTaskTitle != null && interp.scheduledDateTime != null) {
                                app.soundEngine.play(NovaSoundEffect.COMMAND_RECOGNIZED)
                                app.haptics.pulseButtonPress()
                                pendingCommand = ParsedVoiceCommand(
                                    rawText = state.text,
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
            }
        }
    }

    override fun onCreateContentView(): View {
        val app = context.applicationContext as NovaApplication
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@NovaVoiceInteractionSession)
            setViewTreeSavedStateRegistryOwner(this@NovaVoiceInteractionSession)
            setContent {
                val themePreset by app.preferences.themePreset.collectAsStateWithLifecycle()
                val customAccentArgb by app.preferences.customAccentArgb.collectAsStateWithLifecycle()
                val darkGraphiteSurface by app.preferences.darkGraphiteSurface.collectAsStateWithLifecycle()
                val reducedMotion by app.preferences.reducedMotion.collectAsStateWithLifecycle()
                val motionIntensity by app.preferences.motionIntensity.collectAsStateWithLifecycle()
                val blurStrength by app.preferences.motionBlurStrength.collectAsStateWithLifecycle()
                val animSpeed by app.preferences.animSpeed.collectAsStateWithLifecycle()
                val batteryFriendly by app.preferences.batteryFriendlyMode.collectAsStateWithLifecycle()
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
                    ProvideNovaMotion(
                        userReducedMotion = reducedMotion,
                        motionIntensity = motionIntensity,
                        blurStrength = blurStrength,
                        animSpeed = animSpeed,
                        batteryFriendly = batteryFriendly
                    ) {
                        val speechState by speechEngine.state.collectAsStateWithLifecycle()
                        val isTtsSpeaking by app.announcer.isSpeakingFlow.collectAsStateWithLifecycle()
                        val activeAlert by app.repository.observeActiveAlert()
                            .collectAsStateWithLifecycle(initialValue = null)

                        LaunchedEffect(summonToken) {
                            isSummoning = true
                            delay(850L)
                            isSummoning = false
                        }

                        val orbState = when {
                            isDismissing -> NovaOrbState.DISMISS
                            isConfirmed -> NovaOrbState.SUCCESS
                            isTtsSpeaking -> NovaOrbState.SPEAKING
                            isSummoning -> NovaOrbState.SUMMONING
                            speechState is SpeechState.Listening -> NovaOrbState.LISTENING
                            speechState is SpeechState.Result -> NovaOrbState.PROCESSING
                            speechState is SpeechState.Error -> NovaOrbState.ERROR
                            else -> NovaOrbState.SUMMONING
                        }
                        val rmsLevel = (speechState as? SpeechState.Listening)?.rmsLevel ?: 0f
                        val partialText = (speechState as? SpeechState.Listening)?.partialText.orEmpty()
                        val wordCount = remember(partialText) {
                            partialText.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                        }
                        val wordPulse = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(wordCount, orbState) {
                            if (!reducedMotion && (orbState == NovaOrbState.LISTENING || orbState == NovaOrbState.SPEAKING) && wordCount > 0) {
                                wordPulse.snapTo(1f)
                                wordPulse.animateTo(0f, androidx.compose.animation.core.tween(260))
                            }
                        }
                        val accentArgb = com.nosmith.nova.ui.theme.NovaColors.SignalRed.toArgb().toLong() and 0xFFFFFFFFL
                        val deepArgb = com.nosmith.nova.ui.theme.NovaColors.DeepRed.toArgb().toLong() and 0xFFFFFFFFL

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Transparent)
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                            contentAlignment = androidx.compose.ui.Alignment.BottomCenter
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .novaFastDisplacement(triggerKey = summonToken, displacementY = 42f),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                            ) {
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
                                        speechEngine.startListening(
                                            languageTag = app.preferences.getLanguage().tag,
                                            biasingStrings = listOf(
                                                app.preferences.getWakePhrase(),
                                                app.preferences.getAssistantName()
                                            )
                                        )
                                    },
                                    onDismiss = {
                                        sessionScope.launch {
                                            isDismissing = true
                                            app.soundEngine.play(NovaSoundEffect.MIC_OFF)
                                            app.haptics.pulseMicOff()
                                            delay(210L)
                                            finish()
                                        }
                                    }
                                )
                                NovaVoiceBeam(
                                    rmsLevel = rmsLevel,
                                    listening = orbState == NovaOrbState.LISTENING,
                                    processing = orbState == NovaOrbState.PROCESSING,
                                    speaking = orbState == NovaOrbState.SPEAKING,
                                    wordPulse = wordPulse.value,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(226.dp),
                                    contentAlignment = androidx.compose.ui.Alignment.Center
                                ) {
                                NovaVoiceOrb(
                                    orbState = orbState,
                                    rmsLevel = rmsLevel,
                                    assistantName = assistantName,
                                    size = 152.dp,
                                    orbStyle = orbStyle,
                                    orbScale = orbScale.coerceIn(0.65f, 1.30f),
                                    glowStrength = orbGlow,
                                    eyeShape = eyeShape,
                                    blinkCadence = blinkCadence,
                                    partialText = partialText,
                                    playSummonRingsOnMount = false,
                                    onClick = {
                                        if (speechState is SpeechState.Listening) {
                                            speechEngine.stopListening()
                                        } else {
                                            speechEngine.startListening(
                                                languageTag = app.preferences.getLanguage().tag,
                                                biasingStrings = listOf(
                                                    app.preferences.getWakePhrase(),
                                                    app.preferences.getAssistantName()
                                                )
                                            )
                                        }
                                    }
                                )
                                }
                            }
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
        if (app.preferences.isWakeWordEnabled()) {
            com.nosmith.nova.voice.WakeWordService.pauseMic(context)
        }
        app.announcer.warmup()
        app.haptics.pulseVoiceActivate()
        app.soundEngine.play(NovaSoundEffect.MIC_ON)
        pendingCommand = null
        clarificationPrompt = null
        extractedTaskHint = null
        isConfirmed = false
        isDismissing = false
        summonToken++
        speechEngine.reset()
        speechEngine.startListening(
            languageTag = app.preferences.getLanguage().tag,
            biasingStrings = listOf(
                app.preferences.getWakePhrase(),
                app.preferences.getAssistantName()
            )
        )
    }

    override fun onHide() {
        speechEngine.stopListening()
        val app = context.applicationContext as NovaApplication
        if (app.preferences.isWakeWordEnabled() && app.preferences.isMasterEnabled()) {
            com.nosmith.nova.voice.WakeWordService.resumeMic(context)
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onHide()
    }

    override fun onDestroy() {
        speechEngine.destroy()
        val app = context.applicationContext as NovaApplication
        if (app.preferences.isWakeWordEnabled() && app.preferences.isMasterEnabled()) {
            com.nosmith.nova.voice.WakeWordService.resumeMic(context)
        }
        sessionScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }
}
