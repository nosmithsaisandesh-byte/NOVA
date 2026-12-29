package com.nosmith.nova.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberNovaMotionConfig

/**
 * Native Compose equivalent of Libraries.dev VoiceBeam:
 * Overlays a sound-reactive crimson/cyan glow beam along the bottom edge of a voice/HUD surface.
 * - Reacts to real microphone RMS when listening
 * - Sweeps horizontally when processing = true
 * - Respects Reduce Motion
 */
@Composable
fun NovaVoiceBeam(
    rmsLevel: Float,
    listening: Boolean,
    processing: Boolean = false,
    speaking: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val motionConfig = rememberNovaMotionConfig()
    val reducedMotion = motionConfig.reducedMotion

    val smoothLevel by animateFloatAsState(
        targetValue = when {
            listening || speaking -> rmsLevel.coerceIn(0.12f, 1f)
            processing -> 0.65f
            else -> 0f
        },
        animationSpec = NovaMotion.snappySpring(),
        label = "voice_beam_level"
    )

    val infinite = rememberInfiniteTransition(label = "voice_beam_sweep")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_beam_x"
    )

    val accent = NovaColors.SignalRed
    val cyan = NovaColors.TechnicalCyan
    val blue = NovaColors.ElectricBlue

    Box(modifier = modifier) {
        content()
        if (smoothLevel > 0.02f) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val w = size.width
                val h = size.height
                val centerX = if (processing && !reducedMotion) w * (0.15f + 0.70f * sweep) else w * 0.5f
                val beamRadius = w * (0.28f + 0.24f * smoothLevel)
                val primaryColor = if (processing) blue else if (speaking) cyan else accent

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = (0.55f * smoothLevel).coerceIn(0f, 0.75f)),
                            cyan.copy(alpha = (0.22f * smoothLevel).coerceIn(0f, 0.35f)),
                            Color.Transparent
                        ),
                        center = Offset(centerX, h),
                        radius = beamRadius
                    ),
                    radius = beamRadius,
                    center = Offset(centerX, h)
                )

                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, primaryColor, cyan, primaryColor, Color.Transparent)
                    ),
                    start = Offset(0f, h - 1.dp.toPx()),
                    end = Offset(w, h - 1.dp.toPx()),
                    strokeWidth = (1.5f + smoothLevel * 2f).dp.toPx()
                )
            }
        }
    }
}
