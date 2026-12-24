package com.nosmith.nova.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.theme.NovaColors
import kotlinx.coroutines.launch

/**
 * Custom Hold-to-Complete component.
 * Disabled before scheduled time; once active, touch and hold fills the Signal Red bar.
 * Releasing early cancels the action.
 */
@Composable
fun HoldToCompleteButton(
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String = "HOLD DONE",
    disabledLabel: String = "LOCKED UNTIL DUE",
    holdDurationMillis: Int = 1100
) {
    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(enabled) {
        if (!enabled) {
            isHolding = false
            progress.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .height(50.dp)
            .border(
                width = if (isHolding && enabled) 2.dp else 1.dp,
                color = if (enabled) NovaColors.SignalRed else NovaColors.BorderDim
            )
            .background(NovaColors.TrueBlack)
            .semantics {
                role = Role.Button
                if (!enabled) {
                    disabled()
                } else {
                    customActions = listOf(
                        CustomAccessibilityAction("Complete reminder") {
                            onCompleted()
                            true
                        }
                    )
                }
            }
            .pointerInput(enabled, holdDurationMillis) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val animJob = scope.launch {
                            progress.snapTo(0f)
                            val result = progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = holdDurationMillis,
                                    easing = LinearEasing
                                )
                            )
                            if (result.endReason == androidx.compose.animation.core.AnimationEndReason.Finished) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCompleted()
                            }
                        }
                        tryAwaitRelease()
                        isHolding = false
                        if (progress.value < 1f) {
                            animJob.cancel()
                            scope.launch {
                                progress.animateTo(0f, animationSpec = tween(180))
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (enabled) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                    .align(Alignment.CenterStart)
                    .background(NovaColors.SignalRed)
            )
        }

        val percent = (progress.value * 100).toInt()
        Text(
            text = when {
                !enabled -> "> $disabledLabel"
                isHolding -> "> $label // $percent%"
                else -> "> $label"
            },
            style = MaterialTheme.typography.labelLarge,
            color = when {
                !enabled -> NovaColors.Muted
                progress.value > 0.55f -> NovaColors.TrueBlack
                else -> NovaColors.White
            },
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}
