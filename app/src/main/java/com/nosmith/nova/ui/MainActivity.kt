package com.nosmith.nova.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nosmith.nova.ui.dashboard.NovaViewModel
import com.nosmith.nova.ui.theme.NovaTheme
import com.nosmith.nova.ui.theme.ProvideNovaMotion
import com.nosmith.nova.voice.WakeWordService

class MainActivity : ComponentActivity() {

    private val viewModel: NovaViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == true && pendingVoiceAction) {
            pendingVoiceAction = false
            viewModel.startVoiceCapture()
        }
    }

    private var pendingVoiceAction = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighRefreshRateMode()
        requestBaselinePermissions()

        if (intent?.getBooleanExtra(WakeWordService.EXTRA_START_LISTENING, false) == true ||
            intent?.action == Intent.ACTION_ASSIST
        ) {
            launchVoiceWithPermission()
        }

        setContent {
            val themePreset by viewModel.themePreset.collectAsStateWithLifecycle()
            val customAccentArgb by viewModel.customAccentArgb.collectAsStateWithLifecycle()
            val darkGraphiteSurface by viewModel.darkGraphiteSurface.collectAsStateWithLifecycle()
            val wakeSensitivity by viewModel.wakeSensitivity.collectAsStateWithLifecycle()
            val orbStyle by viewModel.orbStyle.collectAsStateWithLifecycle()
            val orbScale by viewModel.orbScale.collectAsStateWithLifecycle()
            val orbGlowStrength by viewModel.orbGlowStrength.collectAsStateWithLifecycle()
            val motionIntensity by viewModel.motionIntensity.collectAsStateWithLifecycle()
            val motionBlurStrength by viewModel.motionBlurStrength.collectAsStateWithLifecycle()
            val animSpeed by viewModel.animSpeed.collectAsStateWithLifecycle()
            val ambientMode by viewModel.ambientMode.collectAsStateWithLifecycle()
            val batteryFriendlyMode by viewModel.batteryFriendlyMode.collectAsStateWithLifecycle()
            val compactVoiceLayout by viewModel.compactVoiceLayout.collectAsStateWithLifecycle()
            val assistantSetupDismissed by viewModel.assistantSetupDismissed.collectAsStateWithLifecycle()
            val preAlertSeconds by viewModel.preAlertSeconds.collectAsStateWithLifecycle()
            val memories by viewModel.memories.collectAsStateWithLifecycle()
            val archivedMemories by viewModel.archivedMemories.collectAsStateWithLifecycle()
            val isTtsSpeaking by viewModel.isTtsSpeaking.collectAsStateWithLifecycle()
            val userName by viewModel.userName.collectAsStateWithLifecycle()
            val greetingsEnabled by viewModel.greetingsEnabled.collectAsStateWithLifecycle()
            val personalityMode by viewModel.personalityMode.collectAsStateWithLifecycle()
            val eyeShape by viewModel.eyeShape.collectAsStateWithLifecycle()
            val blinkCadence by viewModel.blinkCadence.collectAsStateWithLifecycle()

            androidx.compose.runtime.LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(1400L)
                viewModel.maybeSpeakLaunchGreeting()
            }

            NovaTheme(
                preset = themePreset,
                customAccentArgb = customAccentArgb,
                darkGraphiteSurface = darkGraphiteSurface
            ) {
                val reminders by viewModel.reminders.collectAsStateWithLifecycle()
                val activeAlert by viewModel.activeAlert.collectAsStateWithLifecycle()
                val speechState by viewModel.speechState.collectAsStateWithLifecycle()
                val detectedLanguageLabel by viewModel.detectedLanguageLabel.collectAsStateWithLifecycle()
                val isVoiceOverlayVisible by viewModel.isVoiceOverlayVisible.collectAsStateWithLifecycle()
                val voiceClarification by viewModel.voiceClarification.collectAsStateWithLifecycle()
                val extractedTaskHint by viewModel.extractedTaskHint.collectAsStateWithLifecycle()
                val pendingVoiceCommand by viewModel.pendingVoiceCommand.collectAsStateWithLifecycle()
                val isVoiceConfirmed by viewModel.isVoiceConfirmed.collectAsStateWithLifecycle()
                val toasts by viewModel.toasts.collectAsStateWithLifecycle()

                val masterEnabled by viewModel.masterEnabled.collectAsStateWithLifecycle()
                val wakeWordEnabled by viewModel.wakeWordEnabled.collectAsStateWithLifecycle()
                val ttsEnabled by viewModel.ttsEnabled.collectAsStateWithLifecycle()
                val sfxEnabled by viewModel.sfxEnabled.collectAsStateWithLifecycle()
                val sfxVolume by viewModel.sfxVolume.collectAsStateWithLifecycle()
                val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
                val hapticIntensity by viewModel.hapticIntensity.collectAsStateWithLifecycle()
                val reducedMotion by viewModel.reducedMotion.collectAsStateWithLifecycle()
                val ttsVoiceProfile by viewModel.ttsVoiceProfile.collectAsStateWithLifecycle()
                val ttsSpeechRate by viewModel.ttsSpeechRate.collectAsStateWithLifecycle()
                val ttsPitch by viewModel.ttsPitch.collectAsStateWithLifecycle()
                val ttsVoiceName by viewModel.ttsVoiceName.collectAsStateWithLifecycle()
                val repeatIntervalSeconds by viewModel.repeatIntervalSeconds.collectAsStateWithLifecycle()
                val assistantName by viewModel.assistantName.collectAsStateWithLifecycle()
                val wakePhrase by viewModel.wakePhrase.collectAsStateWithLifecycle()
                val language by viewModel.language.collectAsStateWithLifecycle()

                ProvideNovaMotion(
                    userReducedMotion = reducedMotion,
                    motionIntensity = motionIntensity,
                    blurStrength = motionBlurStrength,
                    animSpeed = animSpeed,
                    batteryFriendly = batteryFriendlyMode
                ) {
                    NovaAppShell(
                        reminders = reminders,
                        activeAlert = activeAlert,
                        speechState = speechState,
                        isVoiceOverlayVisible = isVoiceOverlayVisible,
                        voiceClarification = voiceClarification,
                        extractedTaskHint = extractedTaskHint,
                        pendingVoiceCommand = pendingVoiceCommand,
                        isVoiceConfirmed = isVoiceConfirmed,
                        toasts = toasts,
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
                        availableVoices = viewModel.getAvailableVoices(),
                        voiceAudit = viewModel.auditVoices(),
                        exactAlarmGranted = viewModel.canScheduleExactAlarms(),
                        overlayGranted = Settings.canDrawOverlays(this),
                        onToggleMaster = viewModel::setMasterEnabled,
                        onToggleWakeWord = { enable ->
                            if (enable && !hasAudioPermission()) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            } else {
                                viewModel.setWakeWordEnabled(enable)
                            }
                        },
                        onToggleTts = viewModel::setTtsEnabled,
                        onToggleSfx = viewModel::setSfxEnabled,
                        onSelectSfxVolume = viewModel::setSfxVolume,
                        onToggleHaptics = viewModel::setHapticsEnabled,
                        onSelectHapticIntensity = viewModel::setHapticIntensity,
                        onToggleReducedMotion = viewModel::setReducedMotion,
                        onSelectVoiceProfile = viewModel::setTtsVoiceProfile,
                        onSelectSpeechRate = viewModel::setTtsSpeechRate,
                        onSelectPitch = viewModel::setTtsPitch,
                        onSelectVoice = viewModel::setTtsVoiceName,
                        onTestVoice = viewModel::testVoice,
                        onOpenTtsSettings = { openTtsSettings() },
                        onOpenOverlaySettings = { openOverlaySettings() },
                        onOpenExactAlarmSettings = { openExactAlarmSettings() },
                        onOpenAssistantSettings = { openAssistantSettings() },
                        onOpenAppInfoSettings = { openAppInfoSettings() },
                        onStartVoice = { launchVoiceWithPermission() },
                        onStopVoice = viewModel::stopVoiceCapture,
                        onConfirmVoiceCommand = viewModel::confirmPendingVoiceCommand,
                        onDismissVoiceOverlay = viewModel::dismissVoiceOverlay,
                        onDismissToast = viewModel::dismissToast,
                        onCreateManual = viewModel::createManualReminder,
                        onUpdateReminder = viewModel::updateReminder,
                        onToggleReminder = viewModel::toggleReminderEnabled,
                        onCompleteReminder = viewModel::completeReminder,
                        onTerminateReminder = viewModel::terminateReminder,
                        onDeleteReminder = viewModel::deleteReminder,
                        onClearCompleted = viewModel::clearCompleted,
                        onSnoozeReminder = viewModel::snoozeReminder,
                        repeatIntervalSeconds = repeatIntervalSeconds,
                        onSelectRepeatInterval = viewModel::setRepeatIntervalSeconds,
                        onEmergencySilence = viewModel::emergencySilence,
                        assistantName = assistantName,
                        wakePhrase = wakePhrase,
                        language = language,
                        isLanguageTtsReady = viewModel::isLanguageSupported,
                        onUpdateAssistantName = viewModel::setAssistantName,
                        onUpdateWakePhrase = viewModel::setWakePhrase,
                        onResetIdentity = viewModel::resetAssistantIdentity,
                        onSelectLanguage = viewModel::setLanguage,
                        themePreset = themePreset,
                        customAccentArgb = customAccentArgb,
                        darkGraphiteSurface = darkGraphiteSurface,
                        wakeSensitivity = wakeSensitivity,
                        onSelectThemePreset = viewModel::setThemePreset,
                        onSelectCustomAccent = viewModel::setCustomAccentArgb,
                        onToggleDarkGraphiteSurface = viewModel::setDarkGraphiteSurface,
                        onResetTheme = viewModel::resetTheme,
                        onSelectWakeSensitivity = viewModel::setWakeSensitivity,
                        detectedLanguageLabel = detectedLanguageLabel,
                        orbStyle = orbStyle,
                        orbScale = orbScale,
                        orbGlowStrength = orbGlowStrength,
                        motionIntensity = motionIntensity,
                        motionBlurStrength = motionBlurStrength,
                        animSpeed = animSpeed,
                        ambientMode = ambientMode,
                        batteryFriendlyMode = batteryFriendlyMode,
                        compactVoiceLayout = compactVoiceLayout,
                        assistantSetupDismissed = assistantSetupDismissed,
                        onSelectOrbStyle = viewModel::setOrbStyle,
                        onSelectOrbScale = viewModel::setOrbScale,
                        onSelectOrbGlow = viewModel::setOrbGlowStrength,
                        onSelectMotionIntensity = viewModel::setMotionIntensity,
                        onSelectMotionBlur = viewModel::setMotionBlurStrength,
                        onSelectAnimSpeed = viewModel::setAnimSpeed,
                        onSelectAmbientMode = viewModel::setAmbientMode,
                        onToggleBatteryFriendly = viewModel::setBatteryFriendlyMode,
                        onToggleCompactVoiceLayout = viewModel::setCompactVoiceLayout,
                        onDismissAssistantSetup = viewModel::dismissAssistantSetup,
                        onSelectHapticPreset = viewModel::setHapticPreset,
                        onSelectSfxPreset = viewModel::setSfxPreset,
                        onResetPersonalisation = viewModel::resetPersonalisation,
                        preAlertSeconds = preAlertSeconds,
                        onSelectPreAlertSeconds = viewModel::setPreAlertSeconds,
                        userName = userName,
                        onUpdateUserName = viewModel::setUserName,
                        onClearUserName = viewModel::clearUserName,
                        greetingsEnabled = greetingsEnabled,
                        onToggleGreetings = viewModel::setGreetingsEnabled,
                        personalityMode = personalityMode,
                        onSelectPersonalityMode = viewModel::setPersonalityMode,
                        eyeShape = eyeShape,
                        onSelectEyeShape = viewModel::setEyeShape,
                        blinkCadence = blinkCadence,
                        onSelectBlinkCadence = viewModel::setBlinkCadence,
                        memories = memories,
                        archivedMemories = archivedMemories,
                        isTtsSpeaking = isTtsSpeaking,
                        onSaveMemory = viewModel::saveManualMemory,
                        onUpdateMemory = viewModel::updateManualMemory,
                        onArchiveMemory = viewModel::archiveMemory,
                        onRestoreMemory = viewModel::restoreMemory,
                        onDeleteMemory = viewModel::deleteMemory,
                        onClearAllMemories = viewModel::clearAllMemories
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(WakeWordService.EXTRA_START_LISTENING, false) ||
            intent.action == Intent.ACTION_ASSIST
        ) {
            launchVoiceWithPermission()
        }
    }

    private fun launchVoiceWithPermission() {
        if (hasAudioPermission()) {
            viewModel.startVoiceCapture()
        } else {
            pendingVoiceAction = true
            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        }
    }

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    private fun requestBaselinePermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun openOverlaySettings() {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun openAssistantSettings() {
        runCatching {
            startActivity(com.nosmith.nova.assistant.NovaAssistantHelper.createAssistantSetupIntent(this))
        }.onFailure {
            startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
        }
    }

    private fun openAppInfoSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }

    private fun requestHighRefreshRateMode() {
        val currentDisplay: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return

        val best120Mode = currentDisplay.supportedModes
            .filter {
                it.physicalWidth == currentDisplay.mode.physicalWidth &&
                    it.physicalHeight == currentDisplay.mode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }

        if (best120Mode != null) {
            val params = window.attributes
            params.preferredDisplayModeId = best120Mode.modeId
            window.attributes = params
        }
    }

    private fun openTtsSettings() {
        runCatching {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        }
    }
}
