package com.nosmith.nova.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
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
import com.nosmith.nova.ui.components.NovaMovingDialClock
import com.nosmith.nova.ui.components.NovaOrbState
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaSheetAction
import com.nosmith.nova.ui.components.NovaSkeletonCard
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaSwipeReminderRow
import com.nosmith.nova.ui.components.NovaTextDecoder
import com.nosmith.nova.ui.components.NovaTooltip
import com.nosmith.nova.ui.components.NovaVoiceBeam
import com.nosmith.nova.ui.components.NovaVoiceOrb
import com.nosmith.nova.ui.components.novaDragAndLift
import com.nosmith.nova.ui.components.novaLightSweep
import com.nosmith.nova.ui.hud.NovaAdaptiveHud
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.novaFastDisplacement
import com.nosmith.nova.voice.SpeechState
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * NOVA 6.0 Tactical Dashboard:
 * - Animated Standby / Active Alert HUD
 * - Next Objective Hero with live countdown
 * - Vertical Red Temporal Rail for upcoming reminders
 * - Always-available HOLD TO COMPLETE + separate HOLD TO TERMINATE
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
    onSnoozeReminder: (Long, Int) -> Unit = { _, _ -> },
    assistantName: String = "NOVA",
    wakePhrase: String = "Hey NOVA",
    detectedLanguageLabel: String? = null,
    orbStyle: com.nosmith.nova.domain.model.NovaOrbStyle = com.nosmith.nova.domain.model.NovaOrbStyle.CLASSIC,
    orbScale: Float = 1.0f,
    orbGlowStrength: Float = 1.0f,
    eyeShape: com.nosmith.nova.domain.model.NovaEyeShape = com.nosmith.nova.domain.model.NovaEyeShape.CYLINDER,
    blinkCadence: com.nosmith.nova.domain.model.NovaBlinkCadence = com.nosmith.nova.domain.model.NovaBlinkCadence.NATURAL,
    compactVoiceLayout: Boolean = false,
    isVoiceConfirmed: Boolean = false,
    isTtsSpeaking: Boolean = false,
    assistantSetupDismissed: Boolean = false,
    onOpenAssistantSettings: () -> Unit = {},
    onDismissAssistantSetup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = remember(context) {
        (context.applicationContext as? NovaApplication)?.haptics ?: NovaHapticsEngine(context)
    }

    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var actionSheetReminder by remember { mutableStateOf<Reminder?>(null) }
    var isHydrating by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(220L)
        isHydrating = false
    }

    val pending = remember(reminders) { reminders.filter { !it.isCompleted } }
    val completed = remember(reminders) { reminders.filter { it.isCompleted } }
    val nextObjective = remember(pending, activeAlert) {
        if (activeAlert == null) pending.firstOrNull { it.isEnabled } else null
    }
    val timelineItems = remember(pending, nextObjective) {
        if (nextObjective != null) pending.drop(1) else pending
    }

    Box(modifier = modifier.fillMaxSize().background(NovaColors.TrueBlack)) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeAlert != null) {
                    item(key = "adaptive_hud", contentType = "hud") {
                        NovaDotMatrixReveal(revealKey = "hud_${activeAlert.id}") {
                            NovaAdaptiveHud(
                                speechState = speechState,
                                activeAlert = activeAlert,
                                masterEnabled = masterEnabled,
                                onStartListening = onStartVoice,
                                onStopListening = onStopVoice,
                                onDismissError = onDismissVoiceError,
                                onCompleteAlert = onCompleteReminder,
                                onTerminateAlert = onTerminateReminder,
                                onSnoozeAlert = onSnoozeReminder,
                                assistantName = assistantName,
                                wakePhrase = wakePhrase
                            )
                        }
                    }
                }

            if (!assistantSetupDismissed && !com.nosmith.nova.assistant.NovaAssistantHelper.isNovaDefaultAssistant(context)) {
                item(key = "assistant_setup_banner", contentType = "banner") {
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
                            Text(
                                text = "POWER-BUTTON & ASSISTANT INVOCATION",
                                style = MaterialTheme.typography.labelLarge,
                                color = NovaColors.SignalRed
                            )
                            Text(
                                text = com.nosmith.nova.assistant.NovaAssistantHelper.getOemLimitationNote(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NovaColors.Muted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(1.dp, NovaColors.SignalRed)
                                        .background(NovaColors.DeepRed.copy(alpha = 0.45f))
                                        .clickable { onOpenAssistantSettings() }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("SET AS ASSISTANT", style = MaterialTheme.typography.labelSmall, color = NovaColors.White)
                                }
                                Box(
                                    modifier = Modifier
                                        .border(1.dp, NovaColors.BorderDim)
                                        .background(NovaColors.TrueBlack)
                                        .clickable { onDismissAssistantSetup() }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("DISMISS", style = MaterialTheme.typography.labelSmall, color = NovaColors.Muted)
                                }
                            }
                        }
                    }
                }
            }

            // Next Objective Hero (when no active alert is already occupying the hero)
            if (nextObjective != null) {
                item(key = "next_objective_${nextObjective.id}", contentType = "hero") {
                    NovaDotMatrixReveal(revealKey = "hero_${nextObjective.id}") {
                        NextObjectiveHero(
                            reminder = nextObjective,
                            onComplete = { onCompleteReminder(nextObjective.id) },
                            onTerminate = { onTerminateReminder(nextObjective.id) }
                        )
                    }
                }
            }

            item(key = "timeline_header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NovaSectionHeader(
                        title = "UPCOMING TIMELINE",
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
                            text = "+ ARM",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )
                    }
                }
            }

            if (isHydrating) {
                items(2, key = { "skel_$it" }, contentType = { "skeleton" }) {
                    NovaSkeletonCard()
                }
            } else if (pending.isEmpty()) {
                item(key = "empty_queue", contentType = "empty") {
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
                                    text = "TIMELINE CLEAR",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NovaColors.White
                                )
                                Text(
                                    text = "Tap MIC for voice command or + ARM to schedule a reminder.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NovaColors.Muted
                                )
                            }
                        }
                    }
                }
            } else {
                items(
                    items = timelineItems,
                    key = { it.id },
                    contentType = { "timeline_item" }
                ) { reminder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        // Vertical Red Temporal Rail
                        Column(
                            modifier = Modifier
                                .width(20.dp)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        if (reminder.isEnabled) NovaColors.SignalRed else NovaColors.Muted
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .weight(1f)
                                    .background(NovaColors.DeepRed)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        NovaSwipeReminderRow(
                            onSwipeLeftDelete = { onTerminateReminder(reminder.id) },
                            onSwipeRightToggle = { onToggleReminder(reminder.id, !reminder.isEnabled) },
                            haptics = haptics,
                            modifier = Modifier.weight(1f)
                        ) {
                            ReminderTimelineCard(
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
            }

            if (completed.isNotEmpty()) {
                item(key = "completed_header", contentType = "header") {
                    NovaSectionHeader(
                        title = "COMPLETED LOG",
                        trailing = "${completed.size} DONE"
                    )
                }

                items(
                    items = completed.take(5),
                    key = { "done_${it.id}" },
                    contentType = { "completed_item" }
                ) { reminder ->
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

            if (activeAlert == null) {
                val orbState = when {
                    !masterEnabled -> NovaOrbState.ERROR
                    isVoiceConfirmed -> NovaOrbState.SUCCESS
                    isTtsSpeaking -> NovaOrbState.SPEAKING
                    speechState is SpeechState.Listening -> NovaOrbState.LISTENING
                    speechState is SpeechState.Result -> NovaOrbState.PROCESSING
                    speechState is SpeechState.Error -> NovaOrbState.ERROR
                    else -> NovaOrbState.STANDBY
                }
                val normalizedRms = (speechState as? SpeechState.Listening)?.rmsLevel ?: 0f
                val upperName = assistantName.uppercase()
                val stateTitle = when (orbState) {
                    NovaOrbState.LISTENING -> "$upperName // LISTENING"
                    NovaOrbState.PROCESSING -> "$upperName // PROCESSING"
                    NovaOrbState.SPEAKING -> "$upperName // SPEAKING"
                    NovaOrbState.SUCCESS -> "$upperName // CONFIRMED"
                    NovaOrbState.SUMMONING -> "$upperName // SUMMONING"
                    NovaOrbState.DISMISS -> "$upperName // DISMISSING"
                    NovaOrbState.ERROR -> if (!masterEnabled) "$upperName // SYSTEM OFF" else "$upperName // ERROR — TAP TO RETRY"
                    NovaOrbState.STANDBY -> "$upperName // STANDBY"
                }
                val subText = when (speechState) {
                    is SpeechState.Listening -> speechState.partialText.ifBlank { "SPEAK COMMAND..." }
                    is SpeechState.Result -> speechState.text
                    is SpeechState.Error -> speechState.message
                    else -> if (masterEnabled) "TAP OR HOLD ORB • SAY \"$wakePhrase\"" else "MASTER ENGINE DISARMED"
                }

                val partialText = (speechState as? SpeechState.Listening)?.partialText.orEmpty()
                val wordCount = remember(partialText) {
                    partialText.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                }
                val wordPulse = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(wordCount, orbState) {
                    if ((orbState == NovaOrbState.LISTENING || orbState == NovaOrbState.SPEAKING) && wordCount > 0) {
                        wordPulse.snapTo(1f)
                        wordPulse.animateTo(0f, androidx.compose.animation.core.tween(260))
                    }
                }

                NovaVoiceBeam(
                    rmsLevel = normalizedRms,
                    listening = orbState == NovaOrbState.LISTENING,
                    processing = orbState == NovaOrbState.PROCESSING,
                    speaking = orbState == NovaOrbState.SPEAKING,
                    wordPulse = wordPulse.value,
                    modifier = Modifier.fillMaxWidth()
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .novaFastDisplacement(triggerKey = orbState, displacementY = 20f)
                        .padding(horizontal = 16.dp, vertical = if (compactVoiceLayout) 6.dp else 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NovaVoiceOrb(
                        orbState = orbState,
                        rmsLevel = normalizedRms,
                        assistantName = assistantName,
                        size = if (compactVoiceLayout) 114.dp else 156.dp,
                        orbStyle = orbStyle,
                        orbScale = orbScale,
                        glowStrength = orbGlowStrength,
                        eyeShape = eyeShape,
                        blinkCadence = blinkCadence,
                        partialText = partialText,
                        onClick = {
                            haptics.pulseButtonPress()
                            if (speechState is SpeechState.Listening) {
                                onStopVoice()
                            } else if (masterEnabled) {
                                onStartVoice()
                            }
                        },
                        onLongClick = {
                            if (masterEnabled) {
                                haptics.pulseVoiceActivate()
                                onStartVoice()
                            }
                        }
                    )
                    Text(
                        text = stateTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = NovaColors.White
                    )
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (orbState == NovaOrbState.LISTENING) NovaColors.SignalRed else NovaColors.Muted
                    )
                    if (!detectedLanguageLabel.isNullOrBlank()) {
                        NovaStatusTag(
                            label = "DETECTED: $detectedLanguageLabel",
                            active = true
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
                    NovaSheetAction("COMPLETE (DONE)") { onCompleteReminder(targetSheet.id) },
                    NovaSheetAction("EDIT REMINDER") { editingReminder = targetSheet },
                    NovaSheetAction(
                        if (targetSheet.isEnabled) "PAUSE REMINDER" else "ARM REMINDER"
                    ) { onToggleReminder(targetSheet.id, !targetSheet.isEnabled) },
                    NovaSheetAction("TERMINATE REMINDER", isDestructive = true) {
                        onTerminateReminder(targetSheet.id)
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
private fun NextObjectiveHero(
    reminder: Reminder,
    onComplete: () -> Unit,
    onTerminate: () -> Unit
) {
    val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
    val formattedTime = Instant.ofEpochMilli(reminder.scheduledAtMillis)
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("hh:mm a • MMM dd"))

    NovaHudFrame(
        borderColor = NovaColors.SignalRed,
        containerColor = NovaColors.Graphite,
        modifier = Modifier.novaLightSweep()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "> NEXT OBJECTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.SignalRed
                )
                Spacer(modifier = Modifier.weight(1f))
                NextObjectiveCountdown(targetMillis = reminder.scheduledAtMillis)
            }

            NovaTextDecoder(
                text = reminder.title,
                style = MaterialTheme.typography.headlineMedium,
                color = NovaColors.White,
                decodeKey = reminder.id
            )

            Text(
                text = "$formattedTime (${reminder.timezoneId})",
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HoldToCompleteButton(
                    onCompleted = onComplete,
                    enabled = true,
                    isTerminateMode = false,
                    label = "HOLD DONE",
                    modifier = Modifier.weight(1.4f)
                )
                HoldToCompleteButton(
                    onCompleted = onTerminate,
                    enabled = true,
                    isTerminateMode = true,
                    label = "TERMINATE",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NextObjectiveCountdown(targetMillis: Long) {
    var nowMillis by remember(targetMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(targetMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val deltaSec = ((targetMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    val h = deltaSec / 3600L
    val m = (deltaSec % 3600L) / 60L
    val s = deltaSec % 60L
    Text(
        text = if (deltaSec > 0) String.format("T-%02d:%02d:%02d", h, m, s) else "DUE NOW",
        style = MaterialTheme.typography.labelLarge,
        color = NovaColors.SignalRed
    )
}

@Composable
private fun ReminderTimelineCard(
    reminder: Reminder,
    haptics: NovaHapticsEngine,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenActionSheet: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onComplete: () -> Unit,
    onTerminate: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showSwipeTip by remember { mutableStateOf(false) }

    val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
    val formattedDue = Instant.ofEpochMilli(reminder.scheduledAtMillis)
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("MMM dd • hh:mm a"))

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
                            NovaSheetAction("GESTURE TIP") { showSwipeTip = !showSwipeTip },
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
                text = "$formattedDue • ${reminder.timezoneId}",
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )

            NovaTooltip(
                text = "SWIPE RIGHT TO PAUSE/ARM • SWIPE LEFT TO TERMINATE",
                visible = showSwipeTip
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HoldToCompleteButton(
                    onCompleted = onComplete,
                    enabled = true,
                    isTerminateMode = false,
                    label = "HOLD DONE",
                    modifier = Modifier.weight(1.3f)
                )
                HoldToCompleteButton(
                    onCompleted = onTerminate,
                    enabled = true,
                    isTerminateMode = true,
                    label = "TERMINATE",
                    modifier = Modifier.weight(1f)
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
