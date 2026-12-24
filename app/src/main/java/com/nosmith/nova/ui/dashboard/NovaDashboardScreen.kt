package com.nosmith.nova.ui.dashboard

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
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Interface 1: Main Dashboard.
 * Prioritizes active alerts, pending reminders, and upcoming tasks on a true black canvas.
 */
@Composable
fun NovaDashboardScreen(
    reminders: List<Reminder>,
    activeAlert: Reminder?,
    speechState: SpeechState,
    masterEnabled: Boolean,
    statusBanner: String?,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onNavigateToCreate: () -> Unit,
    onUpdateReminder: (Long, String, Long) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onCompleteReminder: (Long) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }

    val pending = remember(reminders) { reminders.filter { !it.isCompleted } }
    val completed = remember(reminders) { reminders.filter { it.isCompleted } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(NovaColors.TrueBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Adaptive HUD: Standby Pill / Expanding Listening / Terminal Alert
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

        if (statusBanner != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaColors.SignalRed)
                        .background(NovaColors.DeepRed.copy(alpha = 0.25f))
                        .clickable(onClick = onDismissBanner)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "> $statusBanner",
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

        // Pending / Upcoming Tasks (Primary Focus)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NovaSectionHeader(
                    title = "PENDING TASKS",
                    trailing = "${pending.size} ARMED",
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .border(1.dp, NovaColors.SignalRed)
                        .background(NovaColors.TrueBlack)
                        .clickable(onClick = onNavigateToCreate)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "+ NEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                }
            }
        }

        if (pending.isEmpty()) {
            item {
                NovaHudFrame(
                    borderColor = NovaColors.BorderDim,
                    containerColor = NovaColors.Graphite,
                    showScanlines = false
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "QUEUE CLEAR",
                            style = MaterialTheme.typography.titleMedium,
                            color = NovaColors.White
                        )
                        Text(
                            text = "Tap NOVA // STANDBY above for voice capture or + NEW for manual entry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NovaColors.Muted
                        )
                    }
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

        if (completed.isNotEmpty()) {
            item {
                NovaSectionHeader(
                    title = "COMPLETED",
                    trailing = "${completed.size} DONE"
                )
            }

            items(completed.take(5), key = { it.id }) { reminder ->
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
                    IconButton(onClick = { onDeleteReminder(reminder.id) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete completed reminder",
                            tint = NovaColors.Muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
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
private fun ReminderCard(
    reminder: Reminder,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onComplete: () -> Unit
) {
    var nowMillis by remember(reminder.id, reminder.scheduledAtMillis) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(reminder.id, reminder.scheduledAtMillis) {
        while (nowMillis < reminder.scheduledAtMillis) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val isDue = nowMillis >= reminder.scheduledAtMillis
    val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
    val formattedDue = Instant.ofEpochMilli(reminder.scheduledAtMillis)
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("MMM dd • HH:mm"))
    val formattedTimeOnly = Instant.ofEpochMilli(reminder.scheduledAtMillis)
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("HH:mm"))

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
                        checkedThumbColor = NovaColors.TrueBlack,
                        checkedTrackColor = NovaColors.SignalRed,
                        uncheckedThumbColor = NovaColors.Muted,
                        uncheckedTrackColor = NovaColors.TrueBlack
                    )
                )
            }

            Text(
                text = reminder.title,
                style = MaterialTheme.typography.titleLarge,
                color = if (reminder.isEnabled) NovaColors.White else NovaColors.Muted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$formattedDue  •  ${reminder.timezoneId}",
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
                enabled = isDue,
                label = "HOLD DONE",
                disabledLabel = "LOCKED UNTIL $formattedTimeOnly",
                modifier = Modifier.fillMaxWidth()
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
