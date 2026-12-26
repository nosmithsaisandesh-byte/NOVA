package com.nosmith.nova.ui.hud

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.ui.components.HoldToCompleteButton
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaLogo
import com.nosmith.nova.ui.components.NovaLogoState
import com.nosmith.nova.ui.components.NovaOrbState
import com.nosmith.nova.ui.components.NovaPillFrame
import com.nosmith.nova.ui.components.NovaSegmentedBar
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaStretchySegmentedBar
import com.nosmith.nova.ui.components.NovaTerminalFrame
import com.nosmith.nova.ui.components.NovaVoiceOrb
import com.nosmith.nova.ui.components.NovaWarningTriangle
import com.nosmith.nova.ui.components.NovaWaveform
import com.nosmith.nova.ui.components.novaGlitchPhysics
import com.nosmith.nova.ui.components.novaLightSweep
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.rememberReducedMotion
import com.nosmith.nova.voice.SpeechState
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class HudVisualState {
    STANDBY,
    LISTENING,
    ALERT
}

/**
 * Adaptive Assistant Interface implementing:
 * - STATE A: STANDBY (octagonal pill HUD, subtle red indicator)
 * - STATE B: LISTENING (expanded geometric frame, waveform, live transcription)
 * - STATE C: ALERT (CHOICE.exe-inspired terminal warning window, warning triangle, segmented bar, hold-to-complete)
 */
@Composable
fun NovaAdaptiveHud(
    speechState: SpeechState,
    activeAlert: Reminder?,
    masterEnabled: Boolean,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onDismissError: () -> Unit,
    onCompleteAlert: (Long) -> Unit,
    onTerminateAlert: (Long) -> Unit = {},
    onSnoozeAlert: (Long, Int) -> Unit = { _, _ -> },
    assistantName: String = "NOVA",
    wakePhrase: String = "Hey NOVA",
    modifier: Modifier = Modifier
) {
    val visualState = when {
        activeAlert != null -> HudVisualState.ALERT
        speechState is SpeechState.Listening || speechState is SpeechState.Error -> HudVisualState.LISTENING
        else -> HudVisualState.STANDBY
    }

    AnimatedContent(
        targetState = visualState,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        label = "nova_adaptive_hud"
    ) { state ->
        when (state) {
            HudVisualState.STANDBY -> StandbyHud(
                masterEnabled = masterEnabled,
                assistantName = assistantName,
                wakePhrase = wakePhrase,
                onActivateVoice = onStartListening
            )

            HudVisualState.LISTENING -> ListeningHud(
                speechState = speechState,
                onStop = onStopListening,
                onRetry = onStartListening,
                onDismiss = onDismissError
            )

            HudVisualState.ALERT -> {
                val reminder = activeAlert
                if (reminder != null) {
                    AlertHud(
                        reminder = reminder,
                        onComplete = { onCompleteAlert(reminder.id) },
                        onTerminate = { onTerminateAlert(reminder.id) },
                        onSnooze = { mins -> onSnoozeAlert(reminder.id, mins) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StandbyHud(
    masterEnabled: Boolean,
    assistantName: String = "NOVA",
    wakePhrase: String = "Hey NOVA",
    onActivateVoice: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    var isGlitching by remember { mutableStateOf(false) }

    LaunchedEffect(masterEnabled, reducedMotion) {
        if (!masterEnabled || reducedMotion) {
            isGlitching = false
            return@LaunchedEffect
        }
        while (true) {
            delay(5400L)
            isGlitching = true
            delay(220L)
            isGlitching = false
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "standby_pulse")
    val alpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "standby_alpha"
    )

    NovaPillFrame(
        accentColor = if (masterEnabled) NovaColors.SignalRed.copy(alpha = alpha) else NovaColors.Muted,
        activeDots = if (masterEnabled) 5 else 1,
        modifier = Modifier
            .fillMaxWidth()
            .novaGlitchPhysics(isGlitching)
            .novaLightSweep(enabled = masterEnabled)
            .clickable(enabled = masterEnabled, onClick = onActivateVoice)
    ) {
        NovaVoiceOrb(
            orbState = if (masterEnabled) NovaOrbState.STANDBY else NovaOrbState.ERROR,
            rmsLevel = 0f,
            assistantName = assistantName,
            onClick = onActivateVoice,
            size = 48.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            val upperName = assistantName.uppercase()
            Text(
                text = when {
                    !masterEnabled -> "$upperName // SYSTEM OFF"
                    isGlitching -> "$upperName // RE-SYNCING"
                    else -> "$upperName // STANDBY"
                },
                style = MaterialTheme.typography.labelLarge,
                color = NovaColors.White
            )
            Text(
                text = if (masterEnabled) "SAY \"$wakePhrase\" OR TAP ORB" else "SYSTEM ARMED: FALSE",
                style = MaterialTheme.typography.labelSmall,
                color = NovaColors.Muted
            )
        }
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = "Activate voice capture",
            tint = if (masterEnabled) NovaColors.SignalRed else NovaColors.Muted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ListeningHud(
    speechState: SpeechState,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    NovaHudFrame(
        borderColor = NovaColors.SignalRed,
        containerColor = NovaColors.Graphite,
        modifier = Modifier.fillMaxWidth()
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
                val isError = speechState is SpeechState.Error
                val onDevice = (speechState as? SpeechState.Listening)?.isOnDevice == true
                NovaStatusTag(
                    label = when {
                        isError -> "VOICE ERROR"
                        onDevice -> "MIC ACTIVE // ON-DEVICE"
                        else -> "MIC ACTIVE // LOCAL-FIRST"
                    },
                    active = !isError
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = if (isError) onDismiss else onStop,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel voice capture",
                        tint = NovaColors.White
                    )
                }
            }

            when (speechState) {
                is SpeechState.Listening -> {
                    NovaWaveform(rmsLevel = speechState.rmsLevel)
                    Text(
                        text = speechState.partialText.ifEmpty {
                            "> LISTENING: \"NOVA, REMIND ME TO ... AT 7 PM\""
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (speechState.partialText.isNotEmpty()) NovaColors.White else NovaColors.Muted
                    )
                }

                is SpeechState.Error -> {
                    Text(
                        text = "> ${speechState.message}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NovaColors.SignalRed
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .border(1.dp, NovaColors.SignalRed)
                                .background(NovaColors.TrueBlack)
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Retry",
                                    tint = NovaColors.SignalRed,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "RETRY VOICE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NovaColors.White
                                )
                            }
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

/**
 * Active Reminder Alert — strongest interface element, modeled after CHOICE.exe terminal frame.
 */
@Composable
fun AlertHud(
    reminder: Reminder,
    onComplete: () -> Unit,
    onTerminate: () -> Unit = {},
    onSnooze: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var nowMillis by remember(reminder.id) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(reminder.id) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
    val formattedDue = Instant.ofEpochMilli(reminder.scheduledAtMillis)
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("HH:mm"))

    val deltaSeconds = ((reminder.scheduledAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    val isDue = nowMillis >= reminder.scheduledAtMillis
    val nextRepeatSeconds = reminder.nextAlertAtMillis?.let { ((it - nowMillis) / 1000L).coerceAtLeast(0L) } ?: 0L

    val timerDisplay = if (reminder.repeatState == RepeatState.PRE_ALERT) {
        String.format("00:00:%02d", deltaSeconds.coerceAtMost(99L))
    } else {
        val mins = nextRepeatSeconds / 60L
        val secs = nextRepeatSeconds % 60L
        String.format("00:%02d:%02d", mins, secs)
    }

    val barProgress = if (reminder.repeatState == RepeatState.PRE_ALERT) {
        (deltaSeconds.toFloat() / 15f).coerceIn(0.05f, 1f)
    } else {
        (nextRepeatSeconds.toFloat() / 120f).coerceIn(0.08f, 1f)
    }

    NovaTerminalFrame(
        windowTitle = "NOVA_ALERT.exe",
        accentColor = NovaColors.SignalRed,
        containerColor = NovaColors.TrueBlack,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NovaWarningTriangle()

            Text(
                text = "${reminder.title.uppercase()}_",
                style = MaterialTheme.typography.headlineLarge,
                color = NovaColors.White
            )

            // Inner telemetry block 1: Schedule status
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NovaColors.DeepRed)
                    .background(NovaColors.VoidBlack)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (reminder.repeatState == RepeatState.PRE_ALERT) {
                        "> PRE-ALERT WARNING"
                    } else {
                        "> ACTIVE REMINDER // REPEAT #${reminder.repeatCount}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = NovaColors.SignalRed
                )
                Text(
                    text = "DUE: $formattedDue (${reminder.timezoneId})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NovaColors.White
                )
            }

            // Inner telemetry block 2: Countdown + Segmented bar (Reference 1 style)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NovaColors.DeepRed)
                    .background(NovaColors.VoidBlack)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (reminder.repeatState == RepeatState.PRE_ALERT) {
                        "DEADLINE IN"
                    } else {
                        "NEXT REPEAT IN"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.SignalRed
                )
                Text(
                    text = timerDisplay,
                    style = MaterialTheme.typography.displayLarge,
                    color = NovaColors.SignalRed
                )
                NovaSegmentedBar(progress = barProgress)
            }

            HoldToCompleteButton(
                onCompleted = onComplete,
                enabled = true,
                isTerminateMode = false,
                label = "HOLD TO COMPLETE",
                modifier = Modifier.fillMaxWidth()
            )

            HoldToCompleteButton(
                onCompleted = onTerminate,
                enabled = true,
                isTerminateMode = true,
                label = "HOLD TO TERMINATE",
                modifier = Modifier.fillMaxWidth()
            )

            // P1: Snooze / "REMIND ME LATER" (5, 10, 15, 20, 25, 30 min; default 10 min)
            val snoozeOptions = remember { listOf(5, 10, 15, 20, 25, 30) }
            var selectedSnoozeIdx by remember { mutableStateOf(1) } // 10 min default
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NovaColors.BorderDim)
                    .background(NovaColors.VoidBlack)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "> REMIND ME LATER (SNOOZE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.Muted
                )
                NovaStretchySegmentedBar(
                    options = snoozeOptions.map { "${it}M" },
                    selectedIndex = selectedSnoozeIdx,
                    onSelect = { selectedSnoozeIdx = it }
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaColors.SignalRed)
                        .background(NovaColors.Graphite)
                        .clickable { onSnooze(snoozeOptions[selectedSnoozeIdx]) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "REMIND ME LATER (+${snoozeOptions[selectedSnoozeIdx]} MIN)",
                        style = MaterialTheme.typography.labelLarge,
                        color = NovaColors.White
                    )
                }
            }
        }
    }
}
