package com.nosmith.nova.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.theme.NovaColors
import kotlin.math.sin

@Composable
fun NovaWaveform(
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 24
) {
    val transition = rememberInfiniteTransition(label = "nova_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
    ) {
        val barWidth = size.width / (barCount * 1.6f)
        val gap = (size.width - barWidth * barCount) / (barCount - 1).coerceAtLeast(1)
        val activeScale = (0.22f + rmsLevel * 0.78f).coerceIn(0.15f, 1f)

        for (i in 0 until barCount) {
            val wave = ((sin(phase + i * 0.45f) + 1f) * 0.5f)
            val heightRatio = (0.18f + wave * activeScale * 0.82f).coerceIn(0.12f, 1f)
            val barHeight = size.height * heightRatio
            val x = i * (barWidth + gap)
            val y = (size.height - barHeight) / 2f
            drawRect(
                color = if (heightRatio > 0.65f) NovaColors.SignalRed else NovaColors.DeepRed,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight)
            )
        }
    }
}
