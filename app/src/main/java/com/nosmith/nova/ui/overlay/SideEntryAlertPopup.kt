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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberReducedMotion
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Custom side-entry notification popup with red edge illumination,
 * subtle scanline sweep, task status, and OPEN NOVA action.
 */
@Composable
fun SideEntryAlertPopup(
    reminder: Reminder?,
    visible: Boolean,
    onOpenAlert: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val scanTransition = rememberInfiniteTransition(label = "side_entry_scan")
    val scanY by scanTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "side_scan_y"
    )

    AnimatedVisibility(
        visible = visible && reminder != null,
        enter = fadeIn(NovaMotion.fastTween()) + slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = NovaMotion.snappySpring()
        ),
        exit = fadeOut(NovaMotion.fastTween()) + slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = NovaMotion.fastTween()
        ),
        modifier = modifier
    ) {
        if (reminder != null) {
            val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
            val timeText = Instant.ofEpochMilli(reminder.scheduledAtMillis)
                .atZone(zone)
                .format(DateTimeFormatter.ofPattern("HH:mm"))

            val statusLabel = when (reminder.repeatState) {
                RepeatState.PRE_ALERT -> "PRE-ALERT T-15S"
                RepeatState.REPEATING -> "REPEAT #${reminder.repeatCount}"
                else -> "ALARM ACTIVE"
            }

            Row(
                modifier = Modifier
                    .width(296.dp)
                    .height(IntrinsicSize.Min)
                    .border(1.dp, NovaColors.SignalRed)
                    .background(Color(0xEB080808))
                    .drawWithContent {
                        drawContent()
                        if (!reducedMotion) {
                            val y = size.height * scanY
                            drawLine(
                                color = NovaColors.SignalRed.copy(alpha = 0.28f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.5.dp.toPx()
                            )
                        }
                    }
            ) {
                // Illuminated Signal Red left edge
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(NovaColors.SignalRed)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.Muted
                        )
                    }

                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = NovaColors.White,
                        maxLines = 2
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(NovaColors.SignalRed)
                                .clickable(onClick = onOpenAlert)
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "OPEN NOVA",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.TrueBlack
                            )
                        }
                        Box(
                            modifier = Modifier
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.TrueBlack)
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "HIDE",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.Muted
                            )
                        }
                    }
                }
            }
        }
    }
}
