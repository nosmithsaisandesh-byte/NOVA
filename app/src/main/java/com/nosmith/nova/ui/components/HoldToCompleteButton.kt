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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.audio.NovaSoundEffect
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.ui.theme.NovaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Dual-mode Hold control supporting:
 * - HOLD TO COMPLETE (at/after scheduled time)
 * - HOLD TO TERMINATE (before scheduled time)
 * Early release cancels progress, triggers a pronounced impact shake, strong warning haptic,
 * and brief red interruption state without executing the action.
 */
@Composable
fun HoldToCompleteButton(
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isTerminateMode: Boolean = false,
    label: String = "HOLD TO COMPLETE",
    disabledLabel: String = "LOCKED UNTIL DUE",
    holdDurationMillis: Int = 1100
) {
    val context = LocalContext.current
    val app = context.applicationContext as? NovaApplication
    val haptics = remember(context) { app?.haptics ?: NovaHapticsEngine(context) }
    val soundEngine = app?.soundEngine

    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var interruptedFlash by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(enabled) {
        if (!enabled) {
            isHolding = false
            progress.snapTo(0f)
        }
    }

    LaunchedEffect(interruptedFlash) {
        if (interruptedFlash) {
            delay(380L)
            interruptedFlash = false
        }
    }

    val activeBorderColor = when {
        interruptedFlash -> NovaColors.SignalRed
        !enabled -> NovaColors.BorderDim
        isHolding -> NovaColors.SignalRed
        isTerminateMode -> NovaColors.DeepRed
        else -> NovaColors.SignalRed
    }

    val fillColor = if (isTerminateMode) NovaColors.DeepRed else NovaColors.SignalRed

    Box(
        modifier = modifier
            .novaImpactShake(shakeTrigger)
            .novaLightSweep(enabled = enabled && !isHolding && !interruptedFlash)
            .height(50.dp)
            .border(
                width = if ((isHolding && enabled) || interruptedFlash) 2.dp else 1.dp,
                color = activeBorderColor
            )
            .background(
                if (interruptedFlash) NovaColors.DeepRed.copy(alpha = 0.45f)
                else NovaColors.TrueBlack
            )
            .semantics {
                role = Role.Button
                if (!enabled) {
                    disabled()
                } else {
                    customActions = listOf(
                        CustomAccessibilityAction(label) {
                            haptics.pulseSuccess()
                            onCompleted()
                            true
                        }
                    )
                }
            }
            .pointerInput(enabled, holdDurationMillis, isTerminateMode) {
                detectTapGestures(
                    onTap = {
                        if (!enabled) {
                            shakeTrigger++
                            haptics.pulseError()
                        }
                    },
                    onPress = {
                        if (!enabled) return@detectTapGestures
                        isHolding = true
                        interruptedFlash = false
                        haptics.pulseHoldProgress(0.05f)

                        val hapticLoopJob = scope.launch {
                            while (isActive && isHolding) {
                                haptics.pulseHoldProgress(progress.value)
                                delay(75L)
                            }
                        }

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
                                hapticLoopJob.cancel()
                                haptics.pulseSuccess()
                                onCompleted()
                            }
                        }

                        tryAwaitRelease()
                        isHolding = false
                        hapticLoopJob.cancel()
                        if (progress.value < 1f) {
                            val hadProgress = progress.value > 0.04f
                            animJob.cancel()
                            if (hadProgress) {
                                shakeTrigger++
                                interruptedFlash = true
                                haptics.pulseInterruptedHold()
                                soundEngine?.play(NovaSoundEffect.INTERRUPTED)
                            } else {
                                haptics.cancel()
                            }
                            scope.launch {
                                progress.animateTo(0f, animationSpec = tween(160))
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
                    .background(fillColor)
            )
        }

        val percent = (progress.value * 100).toInt()
        Text(
            text = when {
                interruptedFlash -> "> HOLD INTERRUPTED"
                !enabled -> "> $disabledLabel"
                isHolding -> "> $label // $percent%"
                else -> "> $label"
            },
            style = MaterialTheme.typography.labelLarge,
            color = when {
                interruptedFlash -> NovaColors.SignalRed
                !enabled -> NovaColors.Muted
                progress.value > 0.55f && !isTerminateMode -> NovaColors.TrueBlack
                else -> NovaColors.White
            },
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}
