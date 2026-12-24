package com.nosmith.nova.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.notification.NovaTtsVoiceOption
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.dashboard.NovaDashboardScreen
import com.nosmith.nova.ui.screens.NovaCreateScreen
import com.nosmith.nova.ui.screens.NovaSettingsScreen
import com.nosmith.nova.ui.screens.NovaVoiceScreen
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.voice.SpeechState

enum class NovaRoute(val label: String) {
    DASHBOARD("QUEUE"),
    VOICE("VOICE"),
    CREATE("CREATE"),
    SETTINGS("CONFIG")
}

@Composable
fun NovaAppShell(
    reminders: List<Reminder>,
    activeAlert: Reminder?,
    speechState: SpeechState,
    masterEnabled: Boolean,
    wakeWordEnabled: Boolean,
    ttsEnabled: Boolean,
    ttsSpeechRate: Float,
    ttsVoiceName: String?,
    availableVoices: List<NovaTtsVoiceOption>,
    exactAlarmGranted: Boolean,
    statusBanner: String?,
    onToggleMaster: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onSelectSpeechRate: (Float) -> Unit,
    onSelectVoice: (String?) -> Unit,
    onTestVoice: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onResetVoiceError: () -> Unit,
    onCreateManual: (String, Long) -> Unit,
    onUpdateReminder: (Long, String, Long) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onCompleteReminder: (Long) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onClearCompleted: () -> Unit,
    onDismissBanner: () -> Unit,
    initialRoute: NovaRoute = NovaRoute.DASHBOARD
) {
    var currentRoute by remember(initialRoute) { mutableStateOf(initialRoute) }
    val completedCount = remember(reminders) { reminders.count { it.isCompleted } }

    Scaffold(
        containerColor = NovaColors.TrueBlack,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NovaColors.TrueBlack)
                    .statusBarsPadding()
                    .border(1.dp, NovaColors.BorderDim)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NOVA // NOSMITH.EXE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NovaColors.White
                    )
                    Text(
                        text = "PROJECT 001 • PERSISTENT REMINDER ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                }
                NovaStatusTag(
                    label = if (masterEnabled) "ARMED" else "OFF",
                    active = masterEnabled,
                    modifier = Modifier.clickable { onToggleMaster(!masterEnabled) }
                )
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NovaColors.TrueBlack)
                    .navigationBarsPadding()
                    .border(1.dp, NovaColors.BorderDim)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NovaRoute.entries.forEach { route ->
                    val selected = currentRoute == route
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) NovaColors.SignalRed else NovaColors.BorderDim
                            )
                            .background(
                                if (selected) NovaColors.DeepRed.copy(alpha = 0.35f)
                                else NovaColors.Graphite
                            )
                            .clickable { currentRoute = route }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = route.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) NovaColors.White else NovaColors.Muted
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(NovaColors.TrueBlack)
        ) {
            when (currentRoute) {
                NovaRoute.DASHBOARD -> NovaDashboardScreen(
                    reminders = reminders,
                    activeAlert = activeAlert,
                    speechState = speechState,
                    masterEnabled = masterEnabled,
                    statusBanner = statusBanner,
                    onStartVoice = onStartVoice,
                    onStopVoice = onStopVoice,
                    onDismissVoiceError = onResetVoiceError,
                    onNavigateToCreate = { currentRoute = NovaRoute.CREATE },
                    onUpdateReminder = onUpdateReminder,
                    onToggleReminder = onToggleReminder,
                    onCompleteReminder = onCompleteReminder,
                    onDeleteReminder = onDeleteReminder,
                    onDismissBanner = onDismissBanner
                )

                NovaRoute.VOICE -> NovaVoiceScreen(
                    speechState = speechState,
                    masterEnabled = masterEnabled,
                    statusBanner = statusBanner,
                    onStartVoice = onStartVoice,
                    onStopVoice = onStopVoice,
                    onResetError = onResetVoiceError,
                    onFallbackManual = { currentRoute = NovaRoute.CREATE }
                )

                NovaRoute.CREATE -> NovaCreateScreen(
                    onCreateReminder = { title, millis ->
                        onCreateManual(title, millis)
                        currentRoute = NovaRoute.DASHBOARD
                    }
                )

                NovaRoute.SETTINGS -> NovaSettingsScreen(
                    masterEnabled = masterEnabled,
                    wakeWordEnabled = wakeWordEnabled,
                    ttsEnabled = ttsEnabled,
                    ttsSpeechRate = ttsSpeechRate,
                    ttsVoiceName = ttsVoiceName,
                    availableVoices = availableVoices,
                    exactAlarmGranted = exactAlarmGranted,
                    completedCount = completedCount,
                    onToggleMaster = onToggleMaster,
                    onToggleWakeWord = onToggleWakeWord,
                    onToggleTts = onToggleTts,
                    onSelectSpeechRate = onSelectSpeechRate,
                    onSelectVoice = onSelectVoice,
                    onTestVoice = onTestVoice,
                    onOpenTtsSettings = onOpenTtsSettings,
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    onOpenAssistantSettings = onOpenAssistantSettings,
                    onOpenAppInfoSettings = onOpenAppInfoSettings,
                    onClearCompleted = onClearCompleted
                )
            }
        }
    }
}
