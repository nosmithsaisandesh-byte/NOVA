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
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.ui.theme.NovaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 10. Hold-to-Complete button with progressive Signal Red fill, synchronized progressive haptics,
 * early-release cancellation, and impact shake when tapped while locked before scheduled time.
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
    val context = LocalContext.current
    val haptics = remember(context) {
        (context.applicationContext as? NovaApplication)?.haptics ?: NovaHapticsEngine(context)
    }

    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var lockedShakeTrigger by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(enabled) {
        if (!enabled) {
            isHolding = false
            progress.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .novaImpactShake(lockedShakeTrigger)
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
                            haptics.pulseSuccess()
                            onCompleted()
                            true
                        }
                    )
                }
            }
            .pointerInput(enabled, holdDurationMillis) {
                detectTapGestures(
                    onTap = {
                        if (!enabled) {
                            lockedShakeTrigger++
                            haptics.pulseError()
                        }
                    },
                    onPress = {
                        if (!enabled) return@detectTapGestures
                        isHolding = true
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
                            animJob.cancel()
                            haptics.cancel()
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
