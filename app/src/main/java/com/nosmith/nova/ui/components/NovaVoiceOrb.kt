package com.nosmith.nova.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class NovaOrbState {
    STANDBY,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR
}

/**
 * NOSMITH.EXE tactical voice orb reflecting real SpeechRecognizer/TTS state & microphone RMS.
 */
@Composable
fun NovaVoiceOrb(
    orbState: NovaOrbState,
    rmsLevel: Float,
    assistantName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 92.dp
) {
    val reducedMotion = rememberReducedMotion()
    val infinite = rememberInfiniteTransition(label = "nova_voice_orb")

    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )
    val smoothRms by animateFloatAsState(
        targetValue = if (orbState == NovaOrbState.LISTENING) rmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = NovaMotion.snappySpring(),
        label = "orb_rms"
    )

    val stateDesc = when (orbState) {
        NovaOrbState.STANDBY -> "Activate $assistantName voice input"
        NovaOrbState.LISTENING -> "$assistantName listening"
        NovaOrbState.PROCESSING -> "$assistantName processing command"
        NovaOrbState.SPEAKING -> "$assistantName speaking"
        NovaOrbState.ERROR -> "$assistantName voice error, tap to retry"
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = stateDesc }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseR = this.size.minDimension * 0.34f
            val outerR = when (orbState) {
                NovaOrbState.STANDBY -> baseR * (1f + if (reducedMotion) 0f else breath * 0.08f)
                NovaOrbState.LISTENING -> baseR * (1.10f + smoothRms * 0.28f)
                NovaOrbState.PROCESSING -> baseR * 1.14f
                NovaOrbState.SPEAKING -> baseR * (1.08f + if (reducedMotion) 0f else breath * 0.16f)
                NovaOrbState.ERROR -> baseR * 1.06f
            }

            // Core void circle
            drawCircle(color = NovaColors.TrueBlack, radius = outerR, center = center)

            // Primary ring
            val ringColor = when (orbState) {
                NovaOrbState.ERROR -> NovaColors.SignalRed
                NovaOrbState.STANDBY -> NovaColors.DeepRed.copy(alpha = 0.85f)
                else -> NovaColors.SignalRed
            }
            drawCircle(
                color = ringColor,
                radius = outerR,
                center = center,
                style = Stroke(width = if (orbState == NovaOrbState.LISTENING) 2.6.dp.toPx() else 1.6.dp.toPx())
            )

            // Segmented rotating HUD arcs for LISTENING / PROCESSING / SPEAKING
            if (!reducedMotion && (orbState == NovaOrbState.PROCESSING || orbState == NovaOrbState.LISTENING || orbState == NovaOrbState.SPEAKING)) {
                val arcR = outerR + 6.dp.toPx()
                val arcRectTopLeft = Offset(center.x - arcR, center.y - arcR)
                val arcSize = Size(arcR * 2f, arcR * 2f)
                for (seg in 0 until 3) {
                    drawArc(
                        color = if (seg == 0) NovaColors.White.copy(alpha = 0.8f) else NovaColors.SignalRed.copy(alpha = 0.75f),
                        startAngle = spin + seg * 120f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = arcRectTopLeft,
                        size = arcSize,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Square)
                    )
                }
            }

            // RMS reactive radial spikes when actively listening
            if (orbState == NovaOrbState.LISTENING && !reducedMotion) {
                val spikeCount = 16
                for (i in 0 until spikeCount) {
                    val angle = (i.toFloat() / spikeCount) * (2f * PI.toFloat())
                    val spikeLen = (3.dp.toPx() + smoothRms * 12.dp.toPx()) * if (i % 2 == 0) 1f else 0.55f
                    val p1 = Offset(center.x + cos(angle) * outerR, center.y + sin(angle) * outerR)
                    val p2 = Offset(center.x + cos(angle) * (outerR + spikeLen), center.y + sin(angle) * (outerR + spikeLen))
                    drawLine(
                        color = Color(0xCCFF263D),
                        start = p1,
                        end = p2,
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
            }
        }

        NovaLogo(
            size = size * 0.42f,
            animateEntrance = false,
            logoState = when (orbState) {
                NovaOrbState.ERROR -> NovaLogoState.GLITCH
                NovaOrbState.LISTENING, NovaOrbState.PROCESSING -> NovaLogoState.SYNCING
                else -> NovaLogoState.STABLE_IDLE
            }
        )
    }
}
