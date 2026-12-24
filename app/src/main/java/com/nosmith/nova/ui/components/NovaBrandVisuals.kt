package com.nosmith.nova.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Original sharp, industrial, futuristic N-only vector logo for NOVA.
 * Scales cleanly at any size with optional entrance reveal animation.
 */
@Composable
fun NovaLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animateEntrance: Boolean = true,
    accentColor: Color = NovaColors.SignalRed
) {
    val reducedMotion = rememberReducedMotion()
    val reveal = remember { Animatable(if (animateEntrance && !reducedMotion) 0f else 1f) }

    LaunchedEffect(animateEntrance, reducedMotion) {
        if (animateEntrance && !reducedMotion) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, animationSpec = NovaMotion.revealTween(420))
        } else {
            reveal.snapTo(1f)
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = reveal.value

        val leftX = w * 0.16f
        val rightX = w * 0.84f
        val topY = h * 0.14f
        val botY = h * 0.86f
        val barW = w * 0.17f

        // Left pillar (rises from bottom)
        val leftTop = botY - (botY - topY) * (p * 1.3f).coerceIn(0f, 1f)
        val leftPath = Path().apply {
            moveTo(leftX, botY)
            lineTo(leftX, leftTop)
            lineTo(leftX + barW, leftTop)
            lineTo(leftX + barW, botY)
            close()
        }
        drawPath(leftPath, color = accentColor)

        // Diagonal slash (sweeps top-left to bottom-right)
        if (p > 0.25f) {
            val diagP = ((p - 0.25f) / 0.55f).coerceIn(0f, 1f)
            val endX = leftX + (rightX - leftX) * diagP
            val endY = topY + (botY - topY) * diagP
            val diagPath = Path().apply {
                moveTo(leftX, topY)
                lineTo(leftX + barW, topY)
                lineTo(endX, endY)
                lineTo((endX - barW).coerceAtLeast(leftX), endY)
                close()
            }
            drawPath(diagPath, color = NovaColors.White.copy(alpha = 0.94f))
        }

        // Right pillar
        if (p > 0.45f) {
            val rightP = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
            val rBot = topY + (botY - topY) * rightP
            val rightPath = Path().apply {
                moveTo(rightX - barW, topY)
                lineTo(rightX, topY)
                lineTo(rightX, rBot)
                lineTo(rightX - barW, rBot)
                close()
            }
            drawPath(rightPath, color = accentColor)
        }

        // Subtle angular framing notch
        drawRect(
            color = accentColor.copy(alpha = 0.30f * p),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

/**
 * Subtle connecting-pixel background that drifts and periodically organizes
 * into a dot-matrix N constellation behind the interface.
 * Frame-synchronized via withFrameNanos with zero per-frame allocations.
 */
@Composable
fun NovaPixelNetworkBackground(
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    var frameNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        while (true) {
            withFrameNanos { nanos ->
                frameNanos = nanos
            }
        }
    }

    // 24 deterministic normalized N-target coordinates (left pillar: 8, diag: 8, right pillar: 8)
    val targetX = remember {
        floatArrayOf(
            // Left pillar
            0.34f, 0.34f, 0.34f, 0.34f, 0.34f, 0.34f, 0.34f, 0.34f,
            // Diagonal
            0.38f, 0.42f, 0.46f, 0.50f, 0.54f, 0.58f, 0.62f, 0.66f,
            // Right pillar
            0.66f, 0.66f, 0.66f, 0.66f, 0.66f, 0.66f, 0.66f, 0.66f
        )
    }
    val targetY = remember {
        floatArrayOf(
            // Left pillar
            0.26f, 0.32f, 0.38f, 0.44f, 0.50f, 0.56f, 0.62f, 0.68f,
            // Diagonal
            0.31f, 0.36f, 0.41f, 0.46f, 0.51f, 0.56f, 0.61f, 0.65f,
            // Right pillar
            0.26f, 0.32f, 0.38f, 0.44f, 0.50f, 0.56f, 0.62f, 0.68f
        )
    }
    val curX = remember { FloatArray(24) }
    val curY = remember { FloatArray(24) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val tSec = if (reducedMotion) 4.0 else (frameNanos / 1_000_000_000.0)
        // 12-second cycle: 0..4s drift -> 4..7s assemble N -> 7..9s hold N -> 9..12s dissolve
        val cycle = (tSec % 12.0) / 12.0
        val assembly = when {
            cycle < 0.30 -> 0f
            cycle < 0.55 -> ((cycle - 0.30) / 0.25).toFloat()
            cycle < 0.72 -> 1f
            else -> (1.0 - (cycle - 0.72) / 0.28).toFloat().coerceIn(0f, 1f)
        }
        val smoothAsm = assembly * assembly * (3f - 2f * assembly)

        val w = size.width
        val h = size.height
        val maxLinkDist = w * 0.24f

        for (i in 0 until 24) {
            val seed = i * 1.37
            val driftX = (0.5 + 0.40 * sin(tSec * 0.28 + seed)).toFloat()
            val driftY = (0.5 + 0.38 * cos(tSec * 0.23 + seed * 1.3)).toFloat()
            curX[i] = (driftX + (targetX[i] - driftX) * smoothAsm) * w
            curY[i] = (driftY + (targetY[i] - driftY) * smoothAsm) * h
        }

        // Connect nearby pixels with subtle lines
        for (i in 0 until 24) {
            for (j in i + 1 until 24) {
                val dx = curX[i] - curX[j]
                val dy = curY[i] - curY[j]
                val dist = hypot(dx, dy)
                if (dist < maxLinkDist) {
                    val alpha = (1f - dist / maxLinkDist) * (0.14f + 0.14f * smoothAsm)
                    drawLine(
                        color = NovaColors.SignalRed.copy(alpha = alpha),
                        start = Offset(curX[i], curY[i]),
                        end = Offset(curX[j], curY[j]),
                        strokeWidth = 0.9.dp.toPx()
                    )
                }
            }
        }

        // Draw pixel nodes
        for (i in 0 until 24) {
            drawCircle(
                color = NovaColors.SignalRed.copy(alpha = 0.22f + 0.28f * smoothAsm),
                radius = (1.6f + 0.8f * smoothAsm).dp.toPx(),
                center = Offset(curX[i], curY[i])
            )
        }
    }
}
