package com.nosmith.nova.ui.dashboard

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.ui.components.HoldToCompleteButton
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.hud.NovaAdaptiveHud
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.voice.SpeechState
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun NovaDashboardScreen(
    reminders: List<Reminder>,
    activeAlert: Reminder?,
    speechState: SpeechState,
    masterEnabled: Boolean,
    wakeWordEnabled: Boolean,
    ttsEnabled: Boolean,
    exactAlarmGranted: Boolean,
    statusBanner: String?,
    onToggleMaster: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onCreateManual: (String, Long) -> Unit,
    onUpdateReminder: (Long, String, Long) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onCompleteReminder: (Long) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onClearCompleted: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val context = LocalContext.current
    var taskTitleInput by remember { mutableStateOf("") }
    var selectedDateTime by remember {
        mutableStateOf(ZonedDateTime.now(ZoneId.systemDefault()).plusMinutes(15))
    }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }

    val pending = remember(reminders) { reminders.filter { !it.isCompleted } }
    val completed = remember(reminders) { reminders.filter { it.isCompleted } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.VoidBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Master ON/OFF
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NOVA // NOSMITH.EXE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NovaColors.White
                    )
                    Text(
                        text = "BUILD 001 • LOCAL PERSISTENT REMINDER ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (masterEnabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (masterEnabled) NovaColors.SignalRed else NovaColors.Muted
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = masterEnabled,
                        onCheckedChange = onToggleMaster,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NovaColors.VoidBlack,
                            checkedTrackColor = NovaColors.SignalRed,
                            uncheckedThumbColor = NovaColors.Muted,
                            uncheckedTrackColor = NovaColors.Graphite
                        )
                    )
                }
            }
        }

        // System Control Strip
        item {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NovaControlChip(
                            label = if (wakeWordEnabled) "WAKE-WORD: ON" else "WAKE-WORD: OFF",
                            active = wakeWordEnabled,
                            onClick = { onToggleWakeWord(!wakeWordEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                        NovaControlChip(
                            label = if (ttsEnabled) "VOICE TTS: ON" else "VOICE TTS: OFF",
                            active = ttsEnabled,
                            onClick = { onToggleTts(!ttsEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NovaControlChip(
                            label = if (exactAlarmGranted) "EXACT ALARM: OK" else "GRANT EXACT ALARM",
                            active = exactAlarmGranted,
                            onClick = onOpenExactAlarmSettings,
                            modifier = Modifier.weight(1f)
                        )
                        NovaControlChip(
                            label = "SET DEFAULT ASSIST",
                            active = false,
                            onClick = onOpenAssistantSettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Adaptive Assistant HUD (Standby / Listening / Alert)
        item {
            NovaAdaptiveHud(
                speechState = speechState,
                activeAlert = activeAlert,
                masterEnabled = masterEnabled,
                onStartListening = onStartVoice,
                onStopListening = onStopVoice,
                onDismissError = onDismissVoiceError,
                onCompleteAlert = onCompleteReminder
            )
        }

        // Status feedback banner
        if (statusBanner != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaColors.SignalRed)
                        .background(NovaColors.DeepRed.copy(alpha = 0.22f))
                        .clickable(onClick = onDismissBanner)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NovaColors.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "[ACK]",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                }
            }
        }

        // Manual Reminder Creation
        item {
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NovaSectionHeader(title = "MANUAL ENTRY", trailing = selectedDateTime.zone.id)

                    OutlinedTextField(
                        value = taskTitleInput,
                        onValueChange = { taskTitleInput = it },
                        placeholder = {
                            Text(
                                text = "TASK DESCRIPTION (E.G. CARRY MATHS BOOK)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NovaColors.Muted
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White,
                            cursorColor = NovaColors.SignalRed,
                            focusedContainerColor = NovaColors.VoidBlack,
                            unfocusedContainerColor = NovaColors.VoidBlack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Quick offset chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val now = ZonedDateTime.now(ZoneId.systemDefault())
                        listOf(
                            "+1M" to now.plusMinutes(1),
                            "+15M" to now.plusMinutes(15),
                            "+30M" to now.plusMinutes(30),
                            "+1H" to now.plusHours(1)
                        ).forEach { (label, target) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, NovaColors.BorderDim)
                                    .background(NovaColors.VoidBlack)
                                    .clickable { selectedDateTime = target }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NovaColors.White
                                )
                            }
                        }
                    }

                    // Date / Time picker row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val dateText = selectedDateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                        val timeText = selectedDateTime.format(DateTimeFormatter.ofPattern("HH:mm"))

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.VoidBlack)
                                .clickable {
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            selectedDateTime = selectedDateTime
                                                .withYear(y)
                                                .withMonth(m + 1)
                                                .withDayOfMonth(d)
                                        },
                                        selectedDateTime.year,
                                        selectedDateTime.monthValue - 1,
                                        selectedDateTime.dayOfMonth
                                    ).show()
                                }
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "DATE: $dateText",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.White
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.VoidBlack)
                                .clickable {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            selectedDateTime = selectedDateTime
                                                .withHour(hour)
                                                .withMinute(minute)
                                                .withSecond(0)
                                        },
                                        selectedDateTime.hour,
                                        selectedDateTime.minute,
                                        true
                                    ).show()
                                }
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "TIME: $timeText",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.White
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .border(1.dp, NovaColors.SignalRed)
                            .background(NovaColors.SignalRed)
                            .clickable {
                                onCreateManual(
                                    taskTitleInput,
                                    selectedDateTime.toInstant().toEpochMilli()
                                )
                                taskTitleInput = ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ARM REMINDER",
                            style = MaterialTheme.typography.labelLarge,
                            color = NovaColors.VoidBlack
                        )
                    }
                }
            }
        }

        // Active / Pending Task Queue
        item {
            NovaSectionHeader(
                title = "ACTIVE QUEUE",
                trailing = "${pending.size} ARMED"
            )
        }

        if (pending.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaColors.BorderDim)
                        .background(NovaColors.Graphite)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "NO ACTIVE REMINDERS. USE VOICE OR MANUAL ENTRY.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NovaColors.Muted
                    )
                }
            }
        } else {
            items(pending, key = { it.id }) { reminder ->
                ReminderCard(
                    reminder = reminder,
                    onToggleEnabled = { enabled -> onToggleReminder(reminder.id, enabled) },
                    onEdit = { editingReminder = reminder },
                    onDelete = { onDeleteReminder(reminder.id) },
                    onComplete = { onCompleteReminder(reminder.id) }
                )
            }
        }

        // Completed History
        if (completed.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NovaSectionHeader(
                        title = "COMPLETED",
                        trailing = "${completed.size} DONE",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "[PURGE]",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed,
                        modifier = Modifier.clickable(onClick = onClearCompleted)
                    )
                }
            }

            items(completed, key = { it.id }) { reminder ->
                CompletedReminderRow(
                    reminder = reminder,
                    onDelete = { onDeleteReminder(reminder.id) }
                )
            }
        }
    }

    editingReminder?.let { target ->
        EditReminderDialog(
            reminder = target,
            onDismiss = { editingReminder = null },
            onSave = { newTitle, newMillis ->
                onUpdateReminder(target.id, newTitle, newMillis)
                editingReminder = null
            }
        )
    }
}

@Composable
private fun NovaControlChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .border(1.dp, if (active) NovaColors.SignalRed else NovaColors.BorderDim)
            .background(if (active) NovaColors.DeepRed.copy(alpha = 0.25f) else NovaColors.VoidBlack)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) NovaColors.White else NovaColors.Muted
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onComplete: () -> Unit
) {
    val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
    val formattedDue = Instant.ofEpochMilli(reminder.scheduledAtMillis)
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("MMM dd • HH:mm"))

    val isAlerting = reminder.repeatState == RepeatState.ALERTING ||
        reminder.repeatState == RepeatState.REPEATING ||
        reminder.repeatState == RepeatState.PRE_ALERT

    NovaHudFrame(
        borderColor = if (isAlerting) NovaColors.SignalRed else NovaColors.BorderDim,
        containerColor = NovaColors.Graphite,
        showScanlines = isAlerting
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NovaStatusTag(
                    label = when (reminder.repeatState) {
                        RepeatState.PRE_ALERT -> "PRE-ALERT T-15S"
                        RepeatState.ALERTING -> "ALERTING"
                        RepeatState.REPEATING -> "REPEAT #${reminder.repeatCount}"
                        RepeatState.PAUSED -> "PAUSED"
                        else -> "ARMED"
                    },
                    active = isAlerting || reminder.isEnabled
                )
                Spacer(modifier = Modifier.weight(1f))
                Switch(
                    checked = reminder.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = NovaColors.VoidBlack,
                        checkedTrackColor = NovaColors.SignalRed,
                        uncheckedThumbColor = NovaColors.Muted,
                        uncheckedTrackColor = NovaColors.VoidBlack
                    )
                )
            }

            Text(
                text = reminder.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (reminder.isEnabled) NovaColors.White else NovaColors.Muted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$formattedDue (${reminder.timezoneId})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NovaColors.Muted,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit reminder",
                        tint = NovaColors.Muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete reminder",
                        tint = NovaColors.SignalRed,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HoldToCompleteButton(
                onCompleted = onComplete,
                label = "HOLD DONE",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CompletedReminderRow(
    reminder: Reminder,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NovaColors.BorderDim)
            .background(NovaColors.VoidBlack)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = reminder.title,
            style = MaterialTheme.typography.bodyMedium,
            color = NovaColors.Muted,
            textDecoration = TextDecoration.LineThrough,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Delete completed reminder",
                tint = NovaColors.Muted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun EditReminderDialog(
    reminder: Reminder,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var title by remember { mutableStateOf(reminder.title) }
    var minutesOffset by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NovaColors.Graphite,
        titleContentColor = NovaColors.White,
        textContentColor = NovaColors.White,
        title = {
            Text(
                text = "EDIT REMINDER",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("TITLE") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = minutesOffset,
                    onValueChange = { minutesOffset = it.filter { ch -> ch.isDigit() || ch == '-' } },
                    label = { Text("SHIFT MINUTES (+/-)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val shift = minutesOffset.toLongOrNull() ?: 0L
                val newMillis = reminder.scheduledAtMillis + shift * 60_000L
                onSave(title, newMillis)
            }) {
                Text("SAVE", color = NovaColors.SignalRed)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = NovaColors.Muted)
            }
        }
    )
}
