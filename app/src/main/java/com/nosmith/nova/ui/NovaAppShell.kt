package com.nosmith.nova.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.domain.model.ParsedVoiceCommand
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.notification.NovaTtsVoiceOption
import com.nosmith.nova.notification.NovaVoiceAudit
import com.nosmith.nova.notification.NovaVoiceProfile
import com.nosmith.nova.ui.components.NovaBootSequence
import com.nosmith.nova.ui.components.NovaLogo
import com.nosmith.nova.ui.components.NovaLogoState
import com.nosmith.nova.ui.components.NovaMorphingTabBar
import com.nosmith.nova.ui.components.NovaPixelNetworkBackground
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaToastMessage
import com.nosmith.nova.ui.components.NovaToastStack
import com.nosmith.nova.ui.dashboard.NovaDashboardScreen
import com.nosmith.nova.ui.overlay.FloatingVoiceHud
import com.nosmith.nova.ui.overlay.SideEntryAlertPopup
import com.nosmith.nova.ui.screens.NovaCreateScreen
import com.nosmith.nova.ui.screens.NovaCreatorScreen
import com.nosmith.nova.ui.screens.NovaMemoryScreen
import com.nosmith.nova.ui.screens.NovaSettingsScreen
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.novaFastDisplacement
import com.nosmith.nova.voice.SpeechState
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun NovaAppShell(
    reminders: List<Reminder>,
    activeAlert: Reminder?,
    speechState: SpeechState,
    isVoiceOverlayVisible: Boolean,
    voiceClarification: String?,
    extractedTaskHint: String?,
    pendingVoiceCommand: ParsedVoiceCommand?,
    isVoiceConfirmed: Boolean,
    toasts: List<NovaToastMessage>,
    masterEnabled: Boolean,
    wakeWordEnabled: Boolean,
    ttsEnabled: Boolean,
    sfxEnabled: Boolean,
    sfxVolume: Float,
    hapticsEnabled: Boolean,
    hapticIntensity: Float,
    reducedMotion: Boolean,
    ttsVoiceProfile: NovaVoiceProfile,
    ttsSpeechRate: Float,
    ttsPitch: Float,
    ttsVoiceName: String?,
    availableVoices: List<NovaTtsVoiceOption>,
    voiceAudit: NovaVoiceAudit,
    exactAlarmGranted: Boolean,
    overlayGranted: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onSelectSfxVolume: (Float) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSelectHapticIntensity: (Float) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onSelectVoiceProfile: (NovaVoiceProfile) -> Unit,
    onSelectSpeechRate: (Float) -> Unit,
    onSelectPitch: (Float) -> Unit,
    onSelectVoice: (String?) -> Unit,
    onTestVoice: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onConfirmVoiceCommand: () -> Unit,
    onDismissVoiceOverlay: () -> Unit,
    onDismissToast: (Long) -> Unit,
    onCreateManual: (String, Long) -> Boolean,
    onUpdateReminder: (Long, String, Long) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onCompleteReminder: (Long) -> Unit,
    onTerminateReminder: (Long) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onClearCompleted: () -> Unit,
    onSnoozeReminder: (Long, Int) -> Unit = { _, _ -> },
    repeatIntervalSeconds: Int = 1,
    onSelectRepeatInterval: (Int) -> Unit = {},
    onEmergencySilence: () -> Unit = {},
    assistantName: String = "NOVA",
    wakePhrase: String = "Hey NOVA",
    language: com.nosmith.nova.domain.model.NovaLanguage = com.nosmith.nova.domain.model.NovaLanguage.AUTO,
    isLanguageTtsReady: (com.nosmith.nova.domain.model.NovaLanguage) -> Boolean = { true },
    onUpdateAssistantName: (String) -> Unit = {},
    onUpdateWakePhrase: (String) -> Unit = {},
    onResetIdentity: () -> Unit = {},
    onSelectLanguage: (com.nosmith.nova.domain.model.NovaLanguage) -> Unit = {},
    themePreset: com.nosmith.nova.domain.model.NovaThemePreset = com.nosmith.nova.domain.model.NovaThemePreset.NOSMITH_RED,
    customAccentArgb: Long = com.nosmith.nova.domain.model.NovaThemePreset.NOSMITH_RED.primaryArgb,
    darkGraphiteSurface: Boolean = false,
    wakeSensitivity: com.nosmith.nova.domain.model.NovaWakeSensitivity = com.nosmith.nova.domain.model.NovaWakeSensitivity.BALANCED,
    onSelectThemePreset: (com.nosmith.nova.domain.model.NovaThemePreset) -> Unit = {},
    onSelectCustomAccent: (Long) -> Unit = {},
    onToggleDarkGraphiteSurface: (Boolean) -> Unit = {},
    onResetTheme: () -> Unit = {},
    onSelectWakeSensitivity: (com.nosmith.nova.domain.model.NovaWakeSensitivity) -> Unit = {},
    detectedLanguageLabel: String? = null,
    orbStyle: com.nosmith.nova.domain.model.NovaOrbStyle = com.nosmith.nova.domain.model.NovaOrbStyle.CLASSIC,
    orbScale: Float = 1.0f,
    orbGlowStrength: Float = 1.0f,
    motionIntensity: com.nosmith.nova.domain.model.NovaMotionIntensity = com.nosmith.nova.domain.model.NovaMotionIntensity.BALANCED,
    motionBlurStrength: com.nosmith.nova.domain.model.NovaBlurStrength = com.nosmith.nova.domain.model.NovaBlurStrength.MEDIUM,
    animSpeed: com.nosmith.nova.domain.model.NovaAnimSpeed = com.nosmith.nova.domain.model.NovaAnimSpeed.STANDARD,
    ambientMode: com.nosmith.nova.domain.model.NovaAmbientMode = com.nosmith.nova.domain.model.NovaAmbientMode.SUBTLE,
    batteryFriendlyMode: Boolean = false,
    compactVoiceLayout: Boolean = false,
    assistantSetupDismissed: Boolean = false,
    onSelectOrbStyle: (com.nosmith.nova.domain.model.NovaOrbStyle) -> Unit = {},
    onSelectOrbScale: (Float) -> Unit = {},
    onSelectOrbGlow: (Float) -> Unit = {},
    onSelectMotionIntensity: (com.nosmith.nova.domain.model.NovaMotionIntensity) -> Unit = {},
    onSelectMotionBlur: (com.nosmith.nova.domain.model.NovaBlurStrength) -> Unit = {},
    onSelectAnimSpeed: (com.nosmith.nova.domain.model.NovaAnimSpeed) -> Unit = {},
    onSelectAmbientMode: (com.nosmith.nova.domain.model.NovaAmbientMode) -> Unit = {},
    onToggleBatteryFriendly: (Boolean) -> Unit = {},
    onToggleCompactVoiceLayout: (Boolean) -> Unit = {},
    onDismissAssistantSetup: () -> Unit = {},
    onSelectHapticPreset: (com.nosmith.nova.domain.model.NovaHapticPreset) -> Unit = {},
    onSelectSfxPreset: (com.nosmith.nova.domain.model.NovaSfxPreset) -> Unit = {},
    onResetPersonalisation: () -> Unit = {},
    preAlertSeconds: Int = 10,
    onSelectPreAlertSeconds: (Int) -> Unit = {},
    userName: String = "",
    onUpdateUserName: (String) -> Unit = {},
    onClearUserName: () -> Unit = {},
    greetingsEnabled: Boolean = true,
    onToggleGreetings: (Boolean) -> Unit = {},
    personalityMode: com.nosmith.nova.domain.intelligence.NovaPersonalityMode = com.nosmith.nova.domain.intelligence.NovaPersonalityMode.CHILL,
    onSelectPersonalityMode: (com.nosmith.nova.domain.intelligence.NovaPersonalityMode) -> Unit = {},
    eyeShape: com.nosmith.nova.domain.model.NovaEyeShape = com.nosmith.nova.domain.model.NovaEyeShape.CYLINDER,
    onSelectEyeShape: (com.nosmith.nova.domain.model.NovaEyeShape) -> Unit = {},
    blinkCadence: com.nosmith.nova.domain.model.NovaBlinkCadence = com.nosmith.nova.domain.model.NovaBlinkCadence.NATURAL,
    onSelectBlinkCadence: (com.nosmith.nova.domain.model.NovaBlinkCadence) -> Unit = {},
    memories: List<com.nosmith.nova.data.db.MemoryEntity> = emptyList(),
    archivedMemories: List<com.nosmith.nova.data.db.MemoryEntity> = emptyList(),
    isTtsSpeaking: Boolean = false,
    onSaveMemory: (String, String, String?) -> Unit = { _, _, _ -> },
    onUpdateMemory: (Long, String, String, String?) -> Unit = { _, _, _, _ -> },
    onArchiveMemory: (Long) -> Unit = {},
    onRestoreMemory: (Long) -> Unit = {},
    onDeleteMemory: (Long) -> Unit = {},
    onClearAllMemories: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = remember(context) {
        (context.applicationContext as? NovaApplication)?.haptics ?: NovaHapticsEngine(context)
    }

    // 0 = HUD (Dashboard), 1 = + ARM (Create), 2 = MEM (Memory), 3 = SYS (Settings)
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreatorPage by remember { mutableStateOf(false) }
    var showBootSequence by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(isVoiceOverlayVisible) {
        if (isVoiceOverlayVisible) showBootSequence = false
    }
    var sidePopupDismissedId by remember { mutableIntStateOf(-1) }
    val tabs = remember { listOf("HUD", "+ ARM", "MEM", "SYS") }
    val completedCount = remember(reminders) { reminders.count { it.isCompleted } }

    Box(modifier = Modifier.fillMaxSize().background(NovaColors.TrueBlack)) {
        if (ambientMode != com.nosmith.nova.domain.model.NovaAmbientMode.OFF && !batteryFriendlyMode) {
            NovaPixelNetworkBackground()
        }

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NovaColors.TrueBlack.copy(alpha = 0.88f))
                        .statusBarsPadding()
                        .border(1.dp, NovaColors.BorderDim)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NovaLogo(
                        size = 30.dp,
                        animateEntrance = true,
                        logoState = if (activeAlert != null) NovaLogoState.GLITCH else NovaLogoState.STABLE_IDLE
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                haptics.pulseButton()
                                showCreatorPage = !showCreatorPage
                            }
                    ) {
                        Text(
                            text = "${assistantName.uppercase()} // NOSMITH.EXE",
                            style = MaterialTheme.typography.headlineMedium,
                            color = NovaColors.White
                        )
                        Text(
                            text = "V1.1 • OVERDRIVE INSTRUMENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )
                    }
                    LiveTelemetryClock()
                    Spacer(modifier = Modifier.width(8.dp))
                    NovaStatusTag(
                        label = if (masterEnabled) "ARMED" else "OFF",
                        active = masterEnabled,
                        modifier = Modifier.clickable {
                            haptics.pulseButtonPress()
                            onToggleMaster(!masterEnabled)
                        }
                    )
                }
            },
            bottomBar = {
                NovaMorphingTabBar(
                    labels = tabs,
                    selectedIndex = selectedTab,
                    isMicActive = isVoiceOverlayVisible,
                    onSelect = { index ->
                        showCreatorPage = false
                        selectedTab = index
                    },
                    onMicTap = {
                        if (isVoiceOverlayVisible) {
                            onDismissVoiceOverlay()
                        } else {
                            onStartVoice()
                        }
                    },
                    haptics = haptics,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showCreatorPage) {
                    NovaCreatorScreen(onBack = { showCreatorPage = false })
                } else {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (fadeIn(NovaMotion.fastTween()) + slideInHorizontally(
                                initialOffsetX = { dir * (it / 4) },
                                animationSpec = NovaMotion.snappySpring()
                            )) togetherWith (fadeOut(NovaMotion.fastTween(120)) + slideOutHorizontally(
                                targetOffsetX = { -dir * (it / 4) },
                                animationSpec = NovaMotion.fastTween(120)
                            ))
                        },
                        label = "nova_screen_transition"
                    ) { tab ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .novaFastDisplacement(
                                    triggerKey = tab,
                                    displacementX = 34f,
                                    displacementY = 0f
                                )
                        ) {
                        when (tab) {
                            0 -> NovaDashboardScreen(
                                reminders = reminders,
                                activeAlert = activeAlert,
                                speechState = speechState,
                                masterEnabled = masterEnabled,
                                onStartVoice = onStartVoice,
                                onStopVoice = onStopVoice,
                                onDismissVoiceError = onDismissVoiceOverlay,
                                onNavigateToCreate = { selectedTab = 1 },
                                onUpdateReminder = onUpdateReminder,
                                onToggleReminder = onToggleReminder,
                                onCompleteReminder = onCompleteReminder,
                                onTerminateReminder = onTerminateReminder,
                                onDeleteReminder = onDeleteReminder,
                                onSnoozeReminder = onSnoozeReminder,
                                assistantName = assistantName,
                                wakePhrase = wakePhrase,
                                detectedLanguageLabel = detectedLanguageLabel,
                                orbStyle = orbStyle,
                                orbScale = orbScale,
                                orbGlowStrength = orbGlowStrength,
                                eyeShape = eyeShape,
                                blinkCadence = blinkCadence,
                                compactVoiceLayout = compactVoiceLayout,
                                isVoiceConfirmed = isVoiceConfirmed,
                                isTtsSpeaking = isTtsSpeaking,
                                assistantSetupDismissed = assistantSetupDismissed,
                                onOpenAssistantSettings = onOpenAssistantSettings,
                                onDismissAssistantSetup = onDismissAssistantSetup
                            )

                            1 -> NovaCreateScreen(
                                onCreateReminder = { title, millis ->
                                    val ok = onCreateManual(title, millis)
                                    if (ok) {
                                        selectedTab = 0
                                    }
                                    ok
                                },
                                onCancel = { selectedTab = 0 },
                                preAlertSeconds = preAlertSeconds
                            )

                            2 -> NovaMemoryScreen(
                                memories = memories,
                                archivedMemories = archivedMemories,
                                onSaveMemory = onSaveMemory,
                                onUpdateMemory = onUpdateMemory,
                                onArchiveMemory = onArchiveMemory,
                                onRestoreMemory = onRestoreMemory,
                                onDeleteMemory = onDeleteMemory,
                                onClearAll = onClearAllMemories
                            )

                            3 -> NovaSettingsScreen(
                                masterEnabled = masterEnabled,
                                wakeWordEnabled = wakeWordEnabled,
                                ttsEnabled = ttsEnabled,
                                sfxEnabled = sfxEnabled,
                                sfxVolume = sfxVolume,
                                hapticsEnabled = hapticsEnabled,
                                hapticIntensity = hapticIntensity,
                                reducedMotion = reducedMotion,
                                ttsVoiceProfile = ttsVoiceProfile,
                                ttsSpeechRate = ttsSpeechRate,
                                ttsPitch = ttsPitch,
                                ttsVoiceName = ttsVoiceName,
                                availableVoices = availableVoices,
                                voiceAudit = voiceAudit,
                                exactAlarmGranted = exactAlarmGranted,
                                overlayGranted = overlayGranted,
                                completedCount = completedCount,
                                onToggleMaster = onToggleMaster,
                                onToggleWakeWord = onToggleWakeWord,
                                onToggleTts = onToggleTts,
                                onToggleSfx = onToggleSfx,
                                onSelectSfxVolume = onSelectSfxVolume,
                                onToggleHaptics = onToggleHaptics,
                                onSelectHapticIntensity = onSelectHapticIntensity,
                                onToggleReducedMotion = onToggleReducedMotion,
                                onSelectVoiceProfile = onSelectVoiceProfile,
                                onSelectSpeechRate = onSelectSpeechRate,
                                onSelectPitch = onSelectPitch,
                                onSelectVoice = onSelectVoice,
                                onTestVoice = onTestVoice,
                                onOpenTtsSettings = onOpenTtsSettings,
                                onOpenOverlaySettings = onOpenOverlaySettings,
                                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                                onOpenAssistantSettings = onOpenAssistantSettings,
                                onOpenAppInfoSettings = onOpenAppInfoSettings,
                                onOpenCreatorPage = { showCreatorPage = true },
                                onClearCompleted = onClearCompleted,
                                repeatIntervalSeconds = repeatIntervalSeconds,
                                onSelectRepeatInterval = onSelectRepeatInterval,
                                onEmergencySilence = onEmergencySilence,
                                assistantName = assistantName,
                                wakePhrase = wakePhrase,
                                language = language,
                                isLanguageTtsReady = isLanguageTtsReady,
                                onUpdateAssistantName = onUpdateAssistantName,
                                onUpdateWakePhrase = onUpdateWakePhrase,
                                onResetIdentity = onResetIdentity,
                                onSelectLanguage = onSelectLanguage,
                                themePreset = themePreset,
                                customAccentArgb = customAccentArgb,
                                darkGraphiteSurface = darkGraphiteSurface,
                                wakeSensitivity = wakeSensitivity,
                                onSelectThemePreset = onSelectThemePreset,
                                onSelectCustomAccent = onSelectCustomAccent,
                                onToggleDarkGraphiteSurface = onToggleDarkGraphiteSurface,
                                onResetTheme = onResetTheme,
                                onSelectWakeSensitivity = onSelectWakeSensitivity,
                                orbStyle = orbStyle,
                                orbScale = orbScale,
                                orbGlowStrength = orbGlowStrength,
                                eyeShape = eyeShape,
                                blinkCadence = blinkCadence,
                                motionIntensity = motionIntensity,
                                motionBlurStrength = motionBlurStrength,
                                animSpeed = animSpeed,
                                ambientMode = ambientMode,
                                batteryFriendlyMode = batteryFriendlyMode,
                                compactVoiceLayout = compactVoiceLayout,
                                onSelectOrbStyle = onSelectOrbStyle,
                                onSelectOrbScale = onSelectOrbScale,
                                onSelectOrbGlow = onSelectOrbGlow,
                                onSelectMotionIntensity = onSelectMotionIntensity,
                                onSelectMotionBlur = onSelectMotionBlur,
                                onSelectAnimSpeed = onSelectAnimSpeed,
                                onSelectAmbientMode = onSelectAmbientMode,
                                onToggleBatteryFriendly = onToggleBatteryFriendly,
                                onToggleCompactVoiceLayout = onToggleCompactVoiceLayout,
                                onSelectHapticPreset = onSelectHapticPreset,
                                onSelectSfxPreset = onSelectSfxPreset,
                                onResetPersonalisation = onResetPersonalisation,
                                preAlertSeconds = preAlertSeconds,
                                onSelectPreAlertSeconds = onSelectPreAlertSeconds,
                                userName = userName,
                                onUpdateUserName = onUpdateUserName,
                                onClearUserName = onClearUserName,
                                greetingsEnabled = greetingsEnabled,
                                onToggleGreetings = onToggleGreetings,
                                personalityMode = personalityMode,
                                onSelectPersonalityMode = onSelectPersonalityMode,
                                onSelectEyeShape = onSelectEyeShape,
                                onSelectBlinkCadence = onSelectBlinkCadence
                            )
                        }
                        }
                    }
                }

                FloatingVoiceHud(
                    visible = isVoiceOverlayVisible,
                    speechState = speechState,
                    pendingCommand = pendingVoiceCommand,
                    clarificationPrompt = voiceClarification,
                    extractedTaskHint = extractedTaskHint,
                    isConfirmed = isVoiceConfirmed,
                    onConfirmCommand = onConfirmVoiceCommand,
                    onRetry = onStartVoice,
                    onDismiss = onDismissVoiceOverlay,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )

                NovaToastStack(
                    toasts = toasts,
                    onDismiss = onDismissToast,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(14.dp)
                )

                SideEntryAlertPopup(
                    reminder = activeAlert,
                    visible = activeAlert != null && selectedTab != 0 && sidePopupDismissedId != activeAlert.id.toInt(),
                    onOpenAlert = {
                        showCreatorPage = false
                        selectedTab = 0
                    },
                    onDismiss = { activeAlert?.let { sidePopupDismissedId = it.id.toInt() } },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 8.dp)
                )
            }
        }

        NovaBootSequence(
            visible = showBootSequence,
            onFinished = { showBootSequence = false }
        )
    }
}

@Composable
private fun LiveTelemetryClock() {
    var clockText by remember {
        mutableStateOf(ZonedDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss")))
    }
    LaunchedEffect(Unit) {
        val fmt = DateTimeFormatter.ofPattern("HH:mm:ss")
        while (true) {
            clockText = ZonedDateTime.now(ZoneId.systemDefault()).format(fmt)
            delay(1000L)
        }
    }
    Text(
        text = clockText,
        style = MaterialTheme.typography.labelSmall,
        color = NovaColors.Muted
    )
}
