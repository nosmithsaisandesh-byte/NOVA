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
 * Native Compose Siri-style ambient glow aura + voice-responsive concentric circles.
 * Replaces flat horizontal lines with soft radiating rings and per-word kinetic pulses.
 */
@Composable
fun NovaVoiceBeam(
    rmsLevel: Float,
    listening: Boolean,
    processing: Boolean = false,
    speaking: Boolean = false,
    wordPulse: Float = 0f,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val motionConfig = rememberNovaMotionConfig()
    val reducedMotion = motionConfig.reducedMotion

    val smoothLevel by animateFloatAsState(
        targetValue = when {
            listening || speaking -> (rmsLevel.coerceIn(0.16f, 1f) + wordPulse * 0.35f).coerceIn(0.16f, 1.2f)
            processing -> 0.58f
            else -> 0f
        },
        animationSpec = NovaMotion.snappySpring(),
        label = "voice_beam_level"
    )

    val infinite = rememberInfiniteTransition(label = "voice_beam_sweep")
    val ringWave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voice_ring_wave"
    )

    val accent = NovaColors.SignalRed
    val deep = NovaColors.DeepRed
    val white = NovaColors.White

    Box(modifier = modifier, contentAlignment = contentAlignment) {
        if (smoothLevel > 0.02f) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
            ) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.44f
                val baseR = (size.minDimension * 0.32f).coerceAtLeast(48f)
                val primaryColor = if (speaking) white else accent

                // Soft Siri-style ambient glow aura ("glow thingie")
                val auraR = baseR * (1.55f + smoothLevel * 0.55f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = (0.30f * smoothLevel).coerceIn(0f, 0.46f)),
                            deep.copy(alpha = (0.18f * smoothLevel).coerceIn(0f, 0.28f)),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = auraR
                    ),
                    radius = auraR,
                    center = Offset(cx, cy)
                )

                // Voice-responsive distorted concentric circles
                if (!reducedMotion) {
                    val distortAmp = (0.04f + smoothLevel * 0.14f + wordPulse * 0.12f).coerceIn(0.03f, 0.28f)
                    val segments = 64
                    for (i in 0 until 3) {
                        val phase = (ringWave + i * 0.333f) % 1f
                        val ringR = baseR * (0.95f + phase * (0.75f + smoothLevel * 0.45f) + wordPulse * 0.14f)
                        val ringAlpha = (1f - phase) * (0.44f * smoothLevel + wordPulse * 0.24f).coerceIn(0f, 0.68f)
                        val path = androidx.compose.ui.graphics.Path()
                        for (s in 0..segments) {
                            val a = (s.toFloat() / segments) * (2f * kotlin.math.PI.toFloat())
                            val w = kotlin.math.sin(a * 4f + ringWave * 6.283f * (i + 1) * 0.5f) * 0.55f +
                                kotlin.math.cos(a * 7f - ringWave * 9.42f) * 0.45f
                            val r = ringR * (1f + w * distortAmp * (0.5f + phase * 0.5f))
                            val px = cx + kotlin.math.cos(a) * r
                            val py = cy + kotlin.math.sin(a) * r
                            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        drawPath(
                            path = path,
                            color = if (i == 0 && wordPulse > 0.15f) white.copy(alpha = ringAlpha) else primaryColor.copy(alpha = ringAlpha),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = (1.5f + (1f - phase) * 1.4f * smoothLevel).dp.toPx()
                            )
                        )
                    }
                }
            }
        }
        content()
    }
}
