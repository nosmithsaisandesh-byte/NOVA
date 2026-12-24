package com.nosmith.nova.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
        requestBaselinePermissions()

        val launchedFromWakeWord = intent?.getBooleanExtra(WakeWordService.EXTRA_START_LISTENING, false) == true
        if (launchedFromWakeWord) {
            launchVoiceWithPermission()
        }

        setContent {
            NovaTheme {
                val reminders by viewModel.reminders.collectAsStateWithLifecycle()
                val activeAlert by viewModel.activeAlert.collectAsStateWithLifecycle()
                val speechState by viewModel.speechState.collectAsStateWithLifecycle()
                val masterEnabled by viewModel.masterEnabled.collectAsStateWithLifecycle()
                val wakeWordEnabled by viewModel.wakeWordEnabled.collectAsStateWithLifecycle()
                val ttsEnabled by viewModel.ttsEnabled.collectAsStateWithLifecycle()
                val ttsSpeechRate by viewModel.ttsSpeechRate.collectAsStateWithLifecycle()
                val ttsVoiceName by viewModel.ttsVoiceName.collectAsStateWithLifecycle()
                val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

                NovaAppShell(
                    reminders = reminders,
                    activeAlert = activeAlert,
                    speechState = speechState,
                    masterEnabled = masterEnabled,
                    wakeWordEnabled = wakeWordEnabled,
                    ttsEnabled = ttsEnabled,
                    ttsSpeechRate = ttsSpeechRate,
                    ttsVoiceName = ttsVoiceName,
                    availableVoices = viewModel.getAvailableLocalVoices(),
                    exactAlarmGranted = viewModel.canScheduleExactAlarms(),
                    statusBanner = statusBanner,
                    onToggleMaster = viewModel::setMasterEnabled,
                    onToggleWakeWord = { enable ->
                        if (enable && !hasAudioPermission()) {
                            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        } else {
                            viewModel.setWakeWordEnabled(enable)
                        }
                    },
                    onToggleTts = viewModel::setTtsEnabled,
                    onSelectSpeechRate = viewModel::setTtsSpeechRate,
                    onSelectVoice = viewModel::setTtsVoiceName,
                    onTestVoice = viewModel::testVoice,
                    onOpenTtsSettings = { openTtsSettings() },
                    onOpenExactAlarmSettings = { openExactAlarmSettings() },
                    onOpenAssistantSettings = { openAssistantSettings() },
                    onOpenAppInfoSettings = { openAppInfoSettings() },
                    onStartVoice = { launchVoiceWithPermission() },
                    onStopVoice = viewModel::stopVoiceCapture,
                    onResetVoiceError = viewModel::resetVoiceError,
                    onCreateManual = viewModel::createManualReminder,
                    onUpdateReminder = viewModel::updateReminder,
                    onToggleReminder = viewModel::toggleReminderEnabled,
                    onCompleteReminder = viewModel::completeReminder,
                    onDeleteReminder = viewModel::deleteReminder,
                    onClearCompleted = viewModel::clearCompleted,
                    onDismissBanner = viewModel::dismissBanner,
                    initialRoute = if (launchedFromWakeWord) NovaRoute.VOICE else NovaRoute.DASHBOARD
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(WakeWordService.EXTRA_START_LISTENING, false)) {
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

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun openAssistantSettings() {
        startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
    }

    private fun openAppInfoSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }

    private fun openTtsSettings() {
        runCatching {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        }
    }
}
