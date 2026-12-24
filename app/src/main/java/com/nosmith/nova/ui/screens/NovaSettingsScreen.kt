package com.nosmith.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nosmith.nova.notification.NovaTtsVoiceOption
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.theme.NovaColors
import kotlin.math.abs

/**
 * Interface 5: Real Functional Settings Screen.
 * Every control maps directly to live scheduling, TTS pacing/voice, or Android system permissions.
 */
@Composable
fun NovaSettingsScreen(
    masterEnabled: Boolean,
    wakeWordEnabled: Boolean,
    ttsEnabled: Boolean,
    ttsSpeechRate: Float,
    ttsVoiceName: String?,
    availableVoices: List<NovaTtsVoiceOption>,
    exactAlarmGranted: Boolean,
    completedCount: Int,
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
    onClearCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(NovaColors.TrueBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NovaSectionHeader(title = "SYSTEM_CONFIG.exe", trailing = "LOCAL ONLY")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SettingSwitchRow(
                        title = "MASTER REMINDER ENGINE",
                        subtitle = "Arms or disarms all AlarmManager schedules",
                        checked = masterEnabled,
                        onCheckedChange = onToggleMaster
                    )
                    SettingSwitchRow(
                        title = "ON-DEVICE WAKE-WORD STANDBY",
                        subtitle = "Foreground AudioRecord listener for \"NOVA\" (MIC indicator shown)",
                        checked = wakeWordEnabled,
                        onCheckedChange = onToggleWakeWord
                    )
                    SettingSwitchRow(
                        title = "VOICE ANNOUNCEMENTS (TTS)",
                        subtitle = "Speaks \"Reminder. <task>.\" at main & 2-minute repeats",
                        checked = ttsEnabled,
                        onCheckedChange = onToggleTts
                    )
                }
            }
        }

        item {
            NovaSectionHeader(title = "VOICE ENGINE & PACING")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "SPEECH RATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0.72f to "0.72x SLOW",
                            0.85f to "0.85x CLEAR",
                            1.00f to "1.00x STD"
                        ).forEach { (rate, label) ->
                            val selected = abs(ttsSpeechRate - rate) < 0.04f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        1.dp,
                                        if (selected) NovaColors.SignalRed else NovaColors.BorderDim
                                    )
                                    .background(
                                        if (selected) NovaColors.DeepRed.copy(alpha = 0.3f)
                                        else NovaColors.TrueBlack
                                    )
                                    .clickable { onSelectSpeechRate(rate) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NovaColors.White else NovaColors.Muted
                                )
                            }
                        }
                    }

                    if (availableVoices.isNotEmpty()) {
                        Text(
                            text = "LOCAL VOICE PROFILE",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val autoSelected = ttsVoiceName == null
                            VoiceOptionRow(
                                label = "AUTO (BEST LOCAL HD VOICE)",
                                selected = autoSelected,
                                onClick = { onSelectVoice(null) }
                            )
                            availableVoices.forEach { voice ->
                                VoiceOptionRow(
                                    label = voice.label,
                                    selected = ttsVoiceName == voice.name,
                                    onClick = { onSelectVoice(voice.name) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.SignalRed)
                                .background(NovaColors.TrueBlack)
                                .clickable(onClick = onTestVoice)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "> TEST VOICE",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.TrueBlack)
                                .clickable(onClick = onOpenTtsSettings)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "ANDROID TTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.Muted
                            )
                        }
                    }
                }
            }
        }

        item {
            NovaSectionHeader(title = "ANDROID & HYPEROS PERMISSIONS")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "EXACT ALARM SCHEDULING",
                                style = MaterialTheme.typography.titleMedium,
                                color = NovaColors.White
                            )
                            Text(
                                text = "Required for T-15s pre-alert and 2-minute repeats",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NovaColors.Muted
                            )
                        }
                        NovaStatusTag(
                            label = if (exactAlarmGranted) "GRANTED" else "REQUIRED",
                            active = exactAlarmGranted,
                            modifier = Modifier.clickable(onClick = onOpenExactAlarmSettings)
                        )
                    }

                    ActionSettingRow(
                        title = "DEFAULT DIGITAL ASSISTANT",
                        subtitle = "Select NOVA so long-press power button launches NOVA",
                        actionLabel = "CONFIGURE",
                        onClick = onOpenAssistantSettings
                    )

                    ActionSettingRow(
                        title = "HYPEROS AUTOSTART & BATTERY",
                        subtitle = "Set Battery saver to No restrictions & enable Autostart on Redmi",
                        actionLabel = "APP INFO",
                        onClick = onOpenAppInfoSettings
                    )
                }
            }
        }

        item {
            NovaSectionHeader(title = "LOCAL SQLITE STORAGE")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "COMPLETED HISTORY",
                            style = MaterialTheme.typography.titleMedium,
                            color = NovaColors.White
                        )
                        Text(
                            text = "$completedCount completed reminders stored locally",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NovaColors.Muted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (completedCount > 0) NovaColors.SignalRed else NovaColors.BorderDim
                            )
                            .background(NovaColors.TrueBlack)
                            .clickable(enabled = completedCount > 0, onClick = onClearCompleted)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "PURGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (completedCount > 0) NovaColors.SignalRed else NovaColors.Muted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (selected) NovaColors.SignalRed else NovaColors.BorderDim)
            .background(if (selected) NovaColors.DeepRed.copy(alpha = 0.25f) else NovaColors.TrueBlack)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (selected) "> $label" else "  $label",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) NovaColors.White else NovaColors.Muted
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NovaColors.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )
        }
        Spacer(modifier = Modifier.padding(horizontal = 6.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NovaColors.TrueBlack,
                checkedTrackColor = NovaColors.SignalRed,
                uncheckedThumbColor = NovaColors.Muted,
                uncheckedTrackColor = NovaColors.TrueBlack
            )
        )
    }
}

@Composable
private fun ActionSettingRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NovaColors.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )
        }
        Box(
            modifier = Modifier
                .border(1.dp, NovaColors.SignalRed)
                .background(NovaColors.TrueBlack)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = NovaColors.White
            )
        }
    }
}
