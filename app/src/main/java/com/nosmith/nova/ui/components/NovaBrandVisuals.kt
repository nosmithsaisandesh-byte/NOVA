package com.nosmith.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nosmith.nova.R
import com.nosmith.nova.ui.gl.Nova3dIntroGlView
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
 * Smooth, pure-vector Cyberpunk N + orbital swoosh insignia for NOVA (no bitmap background).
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
            reveal.animateTo(1f, animationSpec = NovaMotion.revealTween(420))
        } else {
            reveal.snapTo(1f)
        }
    }

    LaunchedEffect(logoState, reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        if (logoState == NovaLogoState.GLITCH || logoState == NovaLogoState.SYNCING) {
            while (true) {
                glitchTick++
                delay(if (logoState == NovaLogoState.GLITCH) 110L else 220L)
            }
        } else {
            glitchTick = 0
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = reveal.value
        val chroma = when {
            reducedMotion -> 0f
            logoState == NovaLogoState.GLITCH -> if (glitchTick % 2 == 0) 2.2.dp.toPx() else -1.8.dp.toPx()
            logoState == NovaLogoState.SYNCING -> 1.2.dp.toPx()
            else -> 0.7.dp.toPx()
        }

        // Tilted orbital swoosh ring
        rotate(degrees = -34f, pivot = Offset(w * 0.5f, h * 0.5f)) {
            drawArc(
                color = accentColor.copy(alpha = 0.85f * p),
                startAngle = -140f,
                sweepAngle = 360f * p,
                useCenter = false,
                topLeft = Offset(w * 0.04f, h * 0.31f),
                size = androidx.compose.ui.geometry.Size(w * 0.92f, h * 0.38f),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        val lx = w * 0.22f
        val rx = w * 0.65f
        val ty = h * 0.16f
        val by = h * 0.84f
        val bw = w * 0.14f
        val slant = w * 0.07f

        // Chromatic shadow
        drawPath(
            Path().apply {
                moveTo(lx + slant + chroma, ty)
                lineTo(lx + slant + bw + chroma, ty)
                lineTo(lx + bw + chroma, by)
                lineTo(lx + chroma, by)
                close()
            },
            color = NovaColors.DeepRed.copy(alpha = 0.75f * p)
        )
        // Left pillar
        drawPath(
            Path().apply {
                moveTo(lx + slant, ty)
                lineTo(lx + slant + bw, ty)
                lineTo(lx + bw, by)
                lineTo(lx, by)
                close()
            },
            color = accentColor.copy(alpha = p)
        )
        // Diagonal razor blade
        drawPath(
            Path().apply {
                moveTo(lx + slant + bw * 0.5f, ty)
                lineTo(lx + slant + bw * 1.45f, ty)
                lineTo(rx + bw * 0.45f, by)
                lineTo(rx - bw * 0.50f, by)
                close()
            },
            color = NovaColors.White.copy(alpha = 0.95f * p)
        )
        // Right pillar
        drawPath(
            Path().apply {
                moveTo(rx + slant, ty)
                lineTo(rx + slant + bw, ty)
                lineTo(rx + bw, by)
                lineTo(rx, by)
                close()
            },
            color = accentColor.copy(alpha = p)
        )
    }
}

/**
 * Face ID-inspired 3D Biometric Ring Assembly & Sphere Reveal (OpenGL ES 2.0):
 * - 0.00–0.30s: Ignition point
 * - 0.30–0.90s: 6 thin 3D elliptical rings form around shared center
 * - 0.90–2.00s: Independent 3D axes rotation with perspective, depth & directional motion blur
 * - 2.00–2.60s: Accelerating convergence & increased motion blur
 * - 2.60–3.10s: Rings dissolve into Fresnel-lit 3D glass/crimson sphere
 * - 3.10–3.50s: Settle & handoff to lower-middle dashboard sphere
 * Skippable on tap; respects Reduce Motion with a fast fade.
 */
@Composable
fun NovaBootSequence(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()

    LaunchedEffect(visible, reducedMotion) {
        if (visible && reducedMotion) {
            delay(180L)
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = NovaMotion.fastTween(180))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!reducedMotion) {
                val accentArgb = NovaColors.SignalRed.toArgb().toLong() and 0xFFFFFFFFL
                val deepArgb = NovaColors.DeepRed.toArgb().toLong() and 0xFFFFFFFFL
                Nova3dIntroGlView(
                    accentArgb = accentArgb,
                    deepArgb = deepArgb,
                    onFinished = onFinished,
                    modifier = Modifier.size(320.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset { IntOffset(0, -140) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NovaTextDecoder(
                    text = "N Ø V A // NOSMITH.EXE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NovaColors.White,
                    decodeKey = if (visible) 1 else 0
                )
                Text(
                    text = "TAP TO SKIP",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.SignalRed
                )
            }
        }
    }
}

/**
 * Subtle connecting-pixel background that drifts and periodically organizes
 * into a dot-matrix N constellation behind the interface.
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
