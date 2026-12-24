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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.ui.components.HoldToCompleteButton
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaWaveform
import com.nosmith.nova.ui.theme.NovaColors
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
 * - STATE A: STANDBY (compact HUD, subtle red indicator)
 * - STATE B: LISTENING (expanded waveform, live transcription, mic indicator)
 * - STATE C: ALERT (prominent red flyout, countdown, hold-to-complete)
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
                        onComplete = { onCompleteAlert(reminder.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StandbyHud(
    masterEnabled: Boolean,
    onActivateVoice: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "standby_pulse")
    val alpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "standby_alpha"
    )

    NovaHudFrame(
        borderColor = if (masterEnabled) NovaColors.SignalRed.copy(alpha = alpha) else NovaColors.Muted,
        containerColor = NovaColors.Graphite,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = masterEnabled, onClick = onActivateVoice)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(
                        if (masterEnabled) NovaColors.SignalRed.copy(alpha = alpha)
                        else NovaColors.Muted
                    )
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (masterEnabled) "NOVA // STANDBY" else "NOVA // SYSTEM OFF",
                    style = MaterialTheme.typography.labelLarge,
                    color = NovaColors.White
                )
                Text(
                    text = if (masterEnabled) {
                        "TAP TO SPEAK REMINDER COMMAND"
                    } else {
                        "ENABLE MASTER SWITCH TO SCHEDULE ALERTS"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.Muted
                )
            }
            Box(
                modifier = Modifier
                    .border(1.dp, if (masterEnabled) NovaColors.SignalRed else NovaColors.Muted)
                    .background(NovaColors.VoidBlack)
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Activate voice capture",
                    tint = if (masterEnabled) NovaColors.SignalRed else NovaColors.Muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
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
                            "SAY: \"NOVA, REMIND ME TO ... AT 7 PM\""
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (speechState.partialText.isNotEmpty()) NovaColors.White else NovaColors.Muted
                    )
                }

                is SpeechState.Error -> {
                    Text(
                        text = speechState.message,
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
                                .background(NovaColors.VoidBlack)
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

@Composable
private fun AlertHud(
    reminder: Reminder,
    onComplete: () -> Unit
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

    val deltaSeconds = ((reminder.scheduledAtMillis - nowMillis) / 1000L)
    val countdownText = when {
        reminder.repeatState == RepeatState.PRE_ALERT && deltaSeconds > 0 ->
            "T-${deltaSeconds}S"
        reminder.repeatCount > 0 ->
            "REPEAT #${reminder.repeatCount}"
        else ->
            "DUE NOW"
    }

    NovaHudFrame(
        borderColor = NovaColors.SignalRed,
        containerColor = NovaColors.DeepRed.copy(alpha = 0.28f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NovaStatusTag(
                    label = if (reminder.repeatState == RepeatState.PRE_ALERT) {
                        "PRE-ALERT"
                    } else {
                        "SYSTEM ALERT"
                    },
                    active = true
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "$formattedDue // $countdownText",
                    style = MaterialTheme.typography.labelLarge,
                    color = NovaColors.SignalRed
                )
            }

            Text(
                text = reminder.title.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = NovaColors.White
            )

            Spacer(modifier = Modifier.height(2.dp))

            HoldToCompleteButton(
                onCompleted = onComplete,
                label = "HOLD DONE TO SILENCE",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
