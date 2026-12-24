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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.ui.components.HoldToCompleteButton
import com.nosmith.nova.ui.components.NovaActionSheet
import com.nosmith.nova.ui.components.NovaContextMenu
import com.nosmith.nova.ui.components.NovaCyberSwitch
import com.nosmith.nova.ui.components.NovaDotMatrixReveal
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaSheetAction
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaSwipeReminderRow
import com.nosmith.nova.ui.components.NovaTextDecoder
import com.nosmith.nova.ui.components.NovaTooltip
import com.nosmith.nova.ui.components.novaDragAndLift
import com.nosmith.nova.ui.hud.NovaAdaptiveHud
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.voice.SpeechState
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Interface 1: Main Dashboard.
 * Prioritizes active alerts, pending reminders, swipe actions, and upcoming tasks.
 */
@Composable
fun NovaDashboardScreen(
    reminders: List<Reminder>,
    activeAlert: Reminder?,
    speechState: SpeechState,
    masterEnabled: Boolean,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onNavigateToCreate: () -> Unit,
    onUpdateReminder: (Long, String, Long) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onCompleteReminder: (Long) -> Unit,
    onTerminateReminder: (Long) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = remember(context) {
        (context.applicationContext as? NovaApplication)?.haptics ?: NovaHapticsEngine(context)
    }

    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var actionSheetReminder by remember { mutableStateOf<Reminder?>(null) }

    val pending = remember(reminders) { reminders.filter { !it.isCompleted } }
    val completed = remember(reminders) { reminders.filter { it.isCompleted } }

    Box(modifier = modifier.fillMaxSize().background(NovaColors.TrueBlack)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NovaDotMatrixReveal(revealKey = "hud_${activeAlert?.id ?: 0L}") {
                    NovaAdaptiveHud(
                        speechState = speechState,
                        activeAlert = activeAlert,
                        masterEnabled = masterEnabled,
                        onStartListening = onStartVoice,
                        onStopListening = onStopVoice,
                        onDismissError = onDismissVoiceError,
                        onCompleteAlert = onCompleteReminder,
                        onTerminateAlert = onTerminateReminder
                    )
                }
            }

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
                            .clickable {
                                haptics.pulseButton()
                                onNavigateToCreate()
                            }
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
                    NovaDotMatrixReveal(revealKey = "empty_queue") {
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
                                NovaTextDecoder(
                                    text = "QUEUE CLEAR",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NovaColors.White
                                )
                                Text(
                                    text = "Tap NOVA // STANDBY above for floating voice capture or + NEW for manual entry.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NovaColors.Muted
                                )
                            }
                        }
                    }
                }
            } else {
                items(pending, key = { it.id }) { reminder ->
                    NovaSwipeReminderRow(
                        onSwipeLeftDelete = { onDeleteReminder(reminder.id) },
                        onSwipeRightToggle = { onToggleReminder(reminder.id, !reminder.isEnabled) },
                        haptics = haptics
                    ) {
                        ReminderCard(
                            reminder = reminder,
                            haptics = haptics,
                            onToggleEnabled = { enabled -> onToggleReminder(reminder.id, enabled) },
                            onOpenActionSheet = { actionSheetReminder = reminder },
                            onEdit = { editingReminder = reminder },
                            onDelete = { onDeleteReminder(reminder.id) },
                            onComplete = { onCompleteReminder(reminder.id) },
                            onTerminate = { onTerminateReminder(reminder.id) }
                        )
                    }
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
                        IconButton(
                            onClick = {
                                haptics.pulseButton()
                                onDeleteReminder(reminder.id)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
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

        val targetSheet = actionSheetReminder
        NovaActionSheet(
            visible = targetSheet != null,
            title = "TASK_ACTIONS.exe",
            actions = if (targetSheet != null) {
                listOf(
                    NovaSheetAction("EDIT REMINDER") { editingReminder = targetSheet },
                    NovaSheetAction(
                        if (targetSheet.isEnabled) "PAUSE REMINDER" else "ARM REMINDER"
                    ) { onToggleReminder(targetSheet.id, !targetSheet.isEnabled) },
                    NovaSheetAction("DELETE REMINDER", isDestructive = true) {
                        onDeleteReminder(targetSheet.id)
                    }
                )
            } else emptyList(),
            onDismiss = { actionSheetReminder = null },
            haptics = haptics
        )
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
    haptics: NovaHapticsEngine,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenActionSheet: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onComplete: () -> Unit,
    onTerminate: () -> Unit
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

    var menuExpanded by remember { mutableStateOf(false) }
    var showLockedTip by remember { mutableStateOf(false) }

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
        showScanlines = isAlerting,
        modifier = Modifier
            .novaDragAndLift(haptics = haptics)
            .clickable { onOpenActionSheet() }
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
                NovaCyberSwitch(
                    checked = reminder.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    haptics = haptics
                )
                Box {
                    IconButton(
                        onClick = {
                            haptics.pulseTick()
                            menuExpanded = true
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Context menu",
                            tint = NovaColors.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    NovaContextMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        items = listOf(
                            NovaSheetAction("EDIT") { onEdit() },
                            NovaSheetAction("INFO: SWIPE TO TOGGLE") { showLockedTip = !showLockedTip },
                            NovaSheetAction("DELETE", isDestructive = true) { onDelete() }
                        ),
                        haptics = haptics
                    )
                }
            }

            NovaTextDecoder(
                text = reminder.title,
                style = MaterialTheme.typography.titleLarge,
                color = if (reminder.isEnabled) NovaColors.White else NovaColors.Muted,
                decodeKey = reminder.id
            )

            Text(
                text = "$formattedDue  •  ${reminder.timezoneId}",
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )

            NovaTooltip(
                text = "SWIPE RIGHT TO PAUSE/ARM • SWIPE LEFT TO DELETE",
                visible = showLockedTip
            )

            if (isDue) {
                HoldToCompleteButton(
                    onCompleted = onComplete,
                    enabled = true,
                    isTerminateMode = false,
                    label = "HOLD TO COMPLETE",
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                HoldToCompleteButton(
                    onCompleted = onTerminate,
                    enabled = true,
                    isTerminateMode = true,
                    label = "HOLD TO TERMINATE",
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
