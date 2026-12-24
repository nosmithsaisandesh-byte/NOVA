package com.nosmith.nova.ui.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSpinnerToCheck
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaWaveform
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberReducedMotion
import com.nosmith.nova.voice.SpeechState

/**
 * Compact floating cyberpunk voice HUD.
 * Designed with a translucent dark backdrop so the underlying Android screen/app remains visible.
 */
@Composable
fun FloatingVoiceHud(
    visible: Boolean,
    speechState: SpeechState,
    recognizedCommand: String?,
    clarificationPrompt: String?,
    isConfirmed: Boolean,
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
        enter = fadeIn(NovaMotion.fastTween(180)) + scaleIn(
            initialScale = 0.94f,
            animationSpec = NovaMotion.snappySpring()
        ),
        exit = fadeOut(NovaMotion.fastTween(150)) + scaleOut(
            targetScale = 0.94f,
            animationSpec = NovaMotion.fastTween(150)
        ),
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
                    // Animated circular listening indicator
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
                            isConfirmed -> "COMMAND LOCKED"
                            clarificationPrompt != null -> "CLARIFY"
                            speechState is SpeechState.Error -> "VOICE ERROR"
                            else -> "LIVE LISTENING"
                        },
                        active = speechState is SpeechState.Listening || isConfirmed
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
                    isConfirmed && recognizedCommand != null -> {
                        Text(
                            text = "> $recognizedCommand",
                            style = MaterialTheme.typography.titleMedium,
                            color = NovaColors.White
                        )
                    }

                    clarificationPrompt != null -> {
                        Text(
                            text = "> $clarificationPrompt",
                            style = MaterialTheme.typography.bodyLarge,
                            color = NovaColors.SignalRed
                        )
                        RetryPill(onRetry = onRetry)
                    }

                    speechState is SpeechState.Listening -> {
                        NovaWaveform(rmsLevel = speechState.rmsLevel, modifier = Modifier.height(34.dp))
                        Text(
                            text = speechState.partialText.ifEmpty {
                                "> SAY: \"HEY NOVA, REMIND ME TO CARRY FOOD AT 8 PM\""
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
                        RetryPill(onRetry = onRetry)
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
private fun RetryPill(onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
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
