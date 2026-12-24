package com.nosmith.nova.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class NovaLogoState {
    ASSEMBLING,
    FRAGMENTED,
    SYNCING,
    GLITCH,
    STABLE_IDLE
}

/**
 * Custom fractured cyberpunk N-only insignia for NOVA.
 * Supports animated assembly, pixel fragmentation, signal sync, controlled glitch, and stable idle.
 */
@Composable
fun NovaLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animateEntrance: Boolean = true,
    logoState: NovaLogoState = NovaLogoState.STABLE_IDLE,
    accentColor: Color = NovaColors.SignalRed
) {
    val reducedMotion = rememberReducedMotion()
    val reveal = remember { Animatable(if (animateEntrance && !reducedMotion) 0f else 1f) }
    var glitchTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(animateEntrance, reducedMotion) {
        if (animateEntrance && !reducedMotion) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, animationSpec = NovaMotion.revealTween(480))
        } else {
            reveal.snapTo(1f)
        }
    }

    LaunchedEffect(logoState, reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        if (logoState == NovaLogoState.GLITCH || logoState == NovaLogoState.SYNCING) {
            while (true) {
                glitchTick++
                delay(if (logoState == NovaLogoState.GLITCH) 140L else 260L)
            }
        } else {
            glitchTick = 0
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = reveal.value

        val fragSpread = when {
            reducedMotion -> 0f
            logoState == NovaLogoState.FRAGMENTED -> w * 0.08f
            logoState == NovaLogoState.GLITCH -> if (glitchTick % 3 == 0) w * 0.045f else 0f
            else -> (1f - p) * w * 0.12f
        }
        val chromaShift = when {
            reducedMotion -> 0f
            logoState == NovaLogoState.GLITCH -> if (glitchTick % 2 == 0) 2.dp.toPx() else -1.5.dp.toPx()
            logoState == NovaLogoState.SYNCING -> 1.2.dp.toPx()
            else -> 0f
        }

        val lx = w * 0.14f
        val rx = w * 0.86f
        val ty = h * 0.13f
        val my = h * 0.50f
        val by = h * 0.87f
        val bw = w * 0.15f
        val gap = h * 0.045f

        // Chromatic shadow ghost during glitch/sync
        if (chromaShift != 0f) {
            val ghost = Path().apply {
                moveTo(lx + chromaShift, ty)
                lineTo(lx + bw + chromaShift, ty)
                lineTo(rx + chromaShift, by)
                lineTo(rx - bw + chromaShift, by)
                close()
            }
            drawPath(ghost, color = NovaColors.DeepRed.copy(alpha = 0.65f))
        }

        // Left upper chamfered pillar
        val leftUpper = Path().apply {
            moveTo(lx - fragSpread, ty)
            lineTo(lx + bw - fragSpread, ty)
            lineTo(lx + bw + w * 0.03f - fragSpread, ty + h * 0.07f)
            lineTo(lx + bw - fragSpread, my - gap)
            lineTo(lx - fragSpread, my - gap)
            close()
        }
        drawPath(leftUpper, color = accentColor.copy(alpha = p))

        // Left lower pillar
        val leftLower = Path().apply {
            moveTo(lx, my + gap + fragSpread * 0.5f)
            lineTo(lx + bw, my + gap + fragSpread * 0.5f)
            lineTo(lx + bw, by)
            lineTo(lx, by)
            close()
        }
        drawPath(leftLower, color = accentColor.copy(alpha = p))

        // Upper razor diagonal segment (White)
        if (p > 0.2f) {
            val diagUpper = Path().apply {
                moveTo(lx + bw * 0.55f, ty)
                lineTo(lx + bw * 1.45f, ty)
                lineTo(w * 0.56f, my - gap * 0.3f)
                lineTo(w * 0.42f, my - gap * 0.3f)
                close()
            }
            drawPath(diagUpper, color = NovaColors.White.copy(alpha = p))
        }

        // Lower razor diagonal segment (Signal Red)
        if (p > 0.35f) {
            val diagLower = Path().apply {
                moveTo(w * 0.46f + fragSpread * 0.4f, my + gap * 0.4f)
                lineTo(w * 0.60f + fragSpread * 0.4f, my + gap * 0.4f)
                lineTo(rx - bw * 0.55f, by)
                lineTo(rx - bw * 1.45f, by)
                close()
            }
            drawPath(diagLower, color = accentColor.copy(alpha = p))
        }

        // Right upper pillar
        if (p > 0.45f) {
            val rightUpper = Path().apply {
                moveTo(rx - bw + fragSpread, ty)
                lineTo(rx + fragSpread, ty)
                lineTo(rx + fragSpread, my - gap)
                lineTo(rx - bw + fragSpread, my - gap)
                close()
            }
            drawPath(rightUpper, color = accentColor.copy(alpha = p))

            // Right lower chamfered anchor (White)
            val rightLower = Path().apply {
                moveTo(rx - bw - w * 0.03f, my + gap)
                lineTo(rx, my + gap)
                lineTo(rx, by)
                lineTo(rx - bw, by)
                lineTo(rx - bw - w * 0.03f, by - h * 0.07f)
                close()
            }
            drawPath(rightLower, color = NovaColors.White.copy(alpha = p * 0.92f))
        }

        // Scanline cut across center during glitch
        if (logoState == NovaLogoState.GLITCH && glitchTick % 2 == 0) {
            drawLine(
                color = NovaColors.TrueBlack,
                start = Offset(0f, my),
                end = Offset(w, my),
                strokeWidth = 2.dp.toPx()
            )
        }

        // Corner industrial bracket ticks
        val b = w * 0.16f
        val stroke = 1.1.dp.toPx()
        val bracketColor = accentColor.copy(alpha = 0.45f * p)
        drawPath(
            path = Path().apply {
                moveTo(0f, b); lineTo(0f, 0f); lineTo(b, 0f)
                moveTo(w - b, h); lineTo(w, h); lineTo(w, h - b)
            },
            color = bracketColor,
            style = Stroke(width = stroke)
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

    val targetX = remember {
        floatArrayOf(
            0.34f, 0.34f, 0.34f, 0.34f, 0.34f, 0.34f, 0.34f, 0.34f,
            0.38f, 0.42f, 0.46f, 0.50f, 0.54f, 0.58f, 0.62f, 0.66f,
            0.66f, 0.66f, 0.66f, 0.66f, 0.66f, 0.66f, 0.66f, 0.66f
        )
    }
    val targetY = remember {
        floatArrayOf(
            0.26f, 0.32f, 0.38f, 0.44f, 0.50f, 0.56f, 0.62f, 0.68f,
            0.31f, 0.36f, 0.41f, 0.46f, 0.51f, 0.56f, 0.61f, 0.65f,
            0.26f, 0.32f, 0.38f, 0.44f, 0.50f, 0.56f, 0.62f, 0.68f
        )
    }
    val curX = remember { FloatArray(24) }
    val curY = remember { FloatArray(24) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val tSec = if (reducedMotion) 4.0 else (frameNanos / 1_000_000_000.0)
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

        for (i in 0 until 24) {
            drawCircle(
                color = NovaColors.SignalRed.copy(alpha = 0.22f + 0.28f * smoothAsm),
                radius = (1.6f + 0.8f * smoothAsm).dp.toPx(),
                center = Offset(curX[i], curY[i])
            )
        }
    }
}
