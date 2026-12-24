package com.nosmith.nova.ui.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.nosmith.nova.domain.model.ParsedVoiceCommand
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSpinnerToCheck
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaWaveform
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberReducedMotion
import com.nosmith.nova.voice.SpeechState
import java.time.format.DateTimeFormatter

/**
 * Compact floating translucent cyberpunk voice HUD.
 * Shows extracted reminder preview with Confirm / Cancel actions before committing,
 * and keeps the underlying Android screen visible.
 */
@Composable
fun FloatingVoiceHud(
    visible: Boolean,
    speechState: SpeechState,
    pendingCommand: ParsedVoiceCommand?,
    clarificationPrompt: String?,
    extractedTaskHint: String?,
    isConfirmed: Boolean,
    onConfirmCommand: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val scanTransition = rememberInfiniteTransition(label = "overlay_scan")
    val scanProgress by scanTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_line"
    )
    val ringAngle by scanTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_angle"
    )

    AnimatedVisibility(
        visible = visible,
        enter = NovaMotion.overlayEnter(reducedMotion),
        exit = NovaMotion.overlayExit(reducedMotion),
        modifier = modifier
    ) {
        NovaHudFrame(
            borderColor = NovaColors.SignalRed,
            containerColor = Color(0xDC050505),
            showScanlines = true,
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    if (!reducedMotion && speechState is SpeechState.Listening) {
                        val y = size.height * scanProgress
                        drawLine(
                            color = NovaColors.SignalRed.copy(alpha = 0.35f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }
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
                    if (isConfirmed) {
                        NovaSpinnerToCheck(isComplete = true)
                    } else {
                        Canvas(modifier = Modifier.size(26.dp)) {
                            val stroke = 2.dp.toPx()
                            drawCircle(
                                color = NovaColors.DeepRed.copy(alpha = 0.45f),
                                style = Stroke(width = stroke)
                            )
                            drawArc(
                                color = NovaColors.SignalRed,
                                startAngle = if (reducedMotion) 0f else ringAngle,
                                sweepAngle = 140f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Square)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    NovaStatusTag(
                        label = when {
                            isConfirmed -> "ARMED"
                            pendingCommand != null -> "REVIEW TASK"
                            clarificationPrompt != null -> "CLARIFY"
                            speechState is SpeechState.Error -> "VOICE ERROR"
                            else -> "LIVE LISTENING"
                        },
                        active = speechState is SpeechState.Listening || pendingCommand != null || isConfirmed
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss voice overlay",
                            tint = NovaColors.White
                        )
                    }
                }

                when {
                    pendingCommand != null && !isConfirmed -> {
                        val timeText = pendingCommand.scheduledDateTime
                            .format(DateTimeFormatter.ofPattern("MMM dd • HH:mm"))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NovaColors.DeepRed)
                                .background(NovaColors.TrueBlack)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "EXTRACTED TASK",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.SignalRed
                            )
                            Text(
                                text = pendingCommand.taskTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = NovaColors.White
                            )
                            Text(
                                text = "SCHEDULE: $timeText (${pendingCommand.scheduledDateTime.zone.id})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NovaColors.Muted
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, NovaColors.BorderDim)
                                    .background(NovaColors.TrueBlack)
                                    .clickable(onClick = onDismiss)
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "CANCEL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NovaColors.Muted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(NovaColors.SignalRed)
                                    .clickable(onClick = onConfirmCommand)
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "> CONFIRM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NovaColors.TrueBlack
                                )
                            }
                        }
                    }

                    isConfirmed && pendingCommand != null -> {
                        Text(
                            text = "> ARMED: ${pendingCommand.taskTitle}",
                            style = MaterialTheme.typography.titleMedium,
                            color = NovaColors.White
                        )
                    }

                    clarificationPrompt != null -> {
                        if (extractedTaskHint != null) {
                            Text(
                                text = "TASK: $extractedTaskHint",
                                style = MaterialTheme.typography.titleMedium,
                                color = NovaColors.White
                            )
                        }
                        Text(
                            text = "> $clarificationPrompt",
                            style = MaterialTheme.typography.bodyLarge,
                            color = NovaColors.SignalRed
                        )
                        RetryPill(onRetry = onRetry, onDismiss = onDismiss)
                    }

                    speechState is SpeechState.Listening -> {
                        NovaWaveform(rmsLevel = speechState.rmsLevel, modifier = Modifier.height(34.dp))
                        Text(
                            text = speechState.partialText.ifEmpty {
                                "> SAY: \"HEY NOVA, SET ME A REMINDER TO CARRY FOOD AT 8 PM\""
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (speechState.partialText.isNotEmpty()) NovaColors.White else NovaColors.Muted
                        )
                    }

                    speechState is SpeechState.Error -> {
                        Text(
                            text = "> ${speechState.message}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = NovaColors.SignalRed
                        )
                        RetryPill(onRetry = onRetry, onDismiss = onDismiss)
                    }

                    else -> {
                        Text(
                            text = "> INITIALIZING LOCAL VOICE...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NovaColors.Muted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetryPill(onRetry: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
    ) {
        Box(
            modifier = Modifier
                .border(1.dp, NovaColors.BorderDim)
                .background(NovaColors.TrueBlack)
                .clickable(onClick = onDismiss)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "CANCEL",
                style = MaterialTheme.typography.labelSmall,
                color = NovaColors.Muted
            )
        }
        Box(
            modifier = Modifier
                .border(1.dp, NovaColors.SignalRed)
                .background(NovaColors.TrueBlack)
                .clickable(onClick = onRetry)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Retry voice",
                    tint = NovaColors.SignalRed,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "RETRY",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.White
                )
            }
        }
    }
}
