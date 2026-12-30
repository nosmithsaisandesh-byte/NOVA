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

    val isListening = speechState is SpeechState.Listening
    val pulseScale by scanTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hud_pulse"
    )

    AnimatedVisibility(
        visible = visible,
        enter = NovaMotion.overlayEnter(reducedMotion),
        exit = NovaMotion.overlayExit(reducedMotion),
        modifier = modifier
    ) {
        NovaHudFrame(
            borderColor = NovaColors.SignalRed,
            containerColor = Color(0xEA050505),
            showScanlines = true,
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    val w = size.width
                    val h = size.height
                    // Cyberpunk corner targeting brackets
                    val bLen = 18.dp.toPx()
                    val bStroke = 2.4.dp.toPx()
                    drawLine(NovaColors.White, Offset(0f, 0f), Offset(bLen, 0f), bStroke)
                    drawLine(NovaColors.White, Offset(0f, 0f), Offset(0f, bLen), bStroke)
                    drawLine(NovaColors.White, Offset(w, 0f), Offset(w - bLen, 0f), bStroke)
                    drawLine(NovaColors.White, Offset(w, 0f), Offset(w, bLen), bStroke)
                    drawLine(NovaColors.White, Offset(0f, h), Offset(bLen, h), bStroke)
                    drawLine(NovaColors.White, Offset(0f, h), Offset(0f, h - bLen), bStroke)
                    drawLine(NovaColors.White, Offset(w, h), Offset(w - bLen, h), bStroke)
                    drawLine(NovaColors.White, Offset(w, h), Offset(w, h - bLen), bStroke)

                    if (!reducedMotion && isListening) {
                        // Expanding outer geometric perimeter & travelling red signal lines
                        val y = h * scanProgress
                        drawLine(
                            color = NovaColors.SignalRed.copy(alpha = 0.48f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.6.dp.toPx()
                        )
                        val sigX = w * scanProgress
                        val segW = w * 0.24f
                        drawLine(
                            color = NovaColors.SignalRed,
                            start = Offset((sigX - segW).coerceAtLeast(0f), 1.dp.toPx()),
                            end = Offset(sigX.coerceAtMost(w), 1.dp.toPx()),
                            strokeWidth = 2.8.dp.toPx()
                        )
                        drawLine(
                            color = NovaColors.SignalRed,
                            start = Offset((w - sigX).coerceAtLeast(0f), h - 1.dp.toPx()),
                            end = Offset((w - sigX + segW).coerceAtMost(w), h - 1.dp.toPx()),
                            strokeWidth = 2.8.dp.toPx()
                        )
                        // Outer pulsing geometric aura border
                        val pad = 4.dp.toPx() * pulseScale
                        drawRect(
                            color = NovaColors.SignalRed.copy(alpha = 0.45f),
                            topLeft = Offset(-pad, -pad),
                            size = androidx.compose.ui.geometry.Size(w + pad * 2f, h + pad * 2f),
                            style = Stroke(width = 1.dp.toPx())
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

                    val isInfoReply = clarificationPrompt != null && (
                        clarificationPrompt.startsWith("Your ", ignoreCase = true) ||
                            clarificationPrompt.startsWith("Saved.", ignoreCase = true) ||
                            clarificationPrompt.startsWith("Updated.", ignoreCase = true) ||
                            clarificationPrompt.startsWith("Memory ", ignoreCase = true) ||
                            clarificationPrompt.startsWith("Deleted ", ignoreCase = true) ||
                            clarificationPrompt.startsWith("I remember ", ignoreCase = true) ||
                            clarificationPrompt.startsWith("You have no saved", ignoreCase = true)
                        )

                    NovaStatusTag(
                        label = when {
                            isConfirmed -> "SAVED"
                            isInfoReply -> "RESOLVED"
                            pendingCommand != null -> "REVIEW TASK"
                            clarificationPrompt != null -> "CLARIFY"
                            speechState is SpeechState.Error -> "VOICE ERROR"
                            else -> "LIVE LISTENING"
                        },
                        active = speechState is SpeechState.Listening || pendingCommand != null || isConfirmed || isInfoReply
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
                        val isInfoReply = clarificationPrompt.startsWith("Your ", ignoreCase = true) ||
                            clarificationPrompt.startsWith("Saved.", ignoreCase = true) ||
                            clarificationPrompt.startsWith("Updated.", ignoreCase = true) ||
                            clarificationPrompt.startsWith("Memory ", ignoreCase = true) ||
                            clarificationPrompt.startsWith("Deleted ", ignoreCase = true) ||
                            clarificationPrompt.startsWith("I remember ", ignoreCase = true) ||
                            clarificationPrompt.startsWith("You have no saved", ignoreCase = true)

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
                            color = if (isInfoReply) NovaColors.White else NovaColors.SignalRed
                        )
                        if (isInfoReply) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Box(
                                    modifier = Modifier
                                        .border(1.dp, NovaColors.SignalRed)
                                        .background(NovaColors.DeepRed.copy(alpha = 0.35f))
                                        .clickable(onClick = onDismiss)
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "DONE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NovaColors.White
                                    )
                                }
                            }
                        } else {
                            RetryPill(onRetry = onRetry, onDismiss = onDismiss)
                        }
                    }

                    speechState is SpeechState.Listening -> {
                        NovaWaveform(rmsLevel = speechState.rmsLevel, modifier = Modifier.height(34.dp))
                        Text(
                            text = speechState.partialText.ifEmpty {
                                "> SAY: \"HEY NOVA, REMIND ME TO REVIEW DEPLOYMENT AT 8 PM\""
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
