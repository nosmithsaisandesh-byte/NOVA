package com.nosmith.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
 * Cyberpunk 2077-style slanted, fractured N-only insignia for NOVA.
 * Features razor-cut diagonal blades, chromatic under-layer, and multi-state animations.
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
            reveal.animateTo(1f, animationSpec = NovaMotion.revealTween(520))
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

        val slant = w * 0.11f
        val frag = when {
            reducedMotion -> 0f
            logoState == NovaLogoState.FRAGMENTED -> w * 0.08f
            logoState == NovaLogoState.GLITCH -> if (glitchTick % 2 == 0) w * 0.04f else 0f
            else -> (1f - p) * w * 0.14f
        }
        val chroma = when {
            reducedMotion -> 0f
            logoState == NovaLogoState.GLITCH -> if (glitchTick % 2 == 0) 2.5.dp.toPx() else -2.dp.toPx()
            logoState == NovaLogoState.SYNCING -> 1.4.dp.toPx()
            else -> 0.8.dp.toPx()
        }

        val lx = w * 0.15f
        val rx = w * 0.72f
        val ty = h * 0.12f
        val my = h * 0.50f
        val by = h * 0.88f
        val bw = w * 0.15f
        val gap = h * 0.035f

        // Chromatic shadow under-layer
        val shadowPath = Path().apply {
            moveTo(lx + slant + chroma, ty)
            lineTo(lx + slant + bw + chroma, ty)
            lineTo(lx + bw + chroma, by)
            lineTo(lx + chroma, by)
            close()
        }
        drawPath(shadowPath, color = NovaColors.DeepRed.copy(alpha = 0.68f * p))

        // Left slanted pillar (lower + upper fractured)
        val leftLower = Path().apply {
            moveTo(lx - frag, by)
            lineTo(lx + bw * 0.45f - frag, my + gap)
            lineTo(lx + bw * 1.45f - frag, my + gap)
            lineTo(lx + bw - frag, by)
            close()
        }
        drawPath(leftLower, color = accentColor.copy(alpha = p))

        val leftUpper = Path().apply {
            moveTo(lx + bw * 0.55f, my - gap)
            lineTo(lx + slant, ty - frag)
            lineTo(lx + slant + bw, ty - frag)
            lineTo(lx + bw * 1.55f, my - gap)
            close()
        }
        drawPath(leftUpper, color = accentColor.copy(alpha = p))

        // Razor diagonal blade (White upper + Signal Red lower)
        if (p > 0.22f) {
            val diagUpper = Path().apply {
                moveTo(lx + slant + bw * 0.65f, ty)
                lineTo(lx + slant + bw * 1.65f, ty)
                lineTo(w * 0.56f, my - gap * 0.2f)
                lineTo(w * 0.42f, my - gap * 0.2f)
                close()
            }
            drawPath(diagUpper, color = NovaColors.White.copy(alpha = p))
        }

        if (p > 0.36f) {
            val diagLower = Path().apply {
                moveTo(w * 0.45f + frag * 0.4f, my + gap * 0.5f)
                lineTo(w * 0.59f + frag * 0.4f, my + gap * 0.5f)
                lineTo(rx + bw * 0.45f, by)
                lineTo(rx - bw * 0.55f, by)
                close()
            }
            drawPath(diagLower, color = accentColor.copy(alpha = p))
        }

        // Right slanted pillar (White top wing + Red lower anchor)
        if (p > 0.48f) {
            val rightUpper = Path().apply {
                moveTo(rx + bw * 0.55f + frag, my - gap)
                lineTo(rx + slant + frag, ty)
                lineTo(rx + slant + bw + frag, ty)
                lineTo(rx + bw * 1.55f + frag, my - gap)
                close()
            }
            drawPath(rightUpper, color = NovaColors.White.copy(alpha = p * 0.95f))

            val rightLower = Path().apply {
                moveTo(rx, by)
                lineTo(rx + bw * 0.45f, my + gap)
                lineTo(rx + bw * 1.45f, my + gap)
                lineTo(rx + bw, by)
                close()
            }
            drawPath(rightLower, color = accentColor.copy(alpha = p))
        }

        if (logoState == NovaLogoState.GLITCH && glitchTick % 2 == 0) {
            drawLine(
                color = NovaColors.TrueBlack,
                start = Offset(0f, my),
                end = Offset(w, my),
                strokeWidth = 2.dp.toPx()
            )
        }

        // Corner HUD ticks
        val b = w * 0.14f
        drawPath(
            path = Path().apply {
                moveTo(0f, b); lineTo(0f, 0f); lineTo(b, 0f)
                moveTo(w - b, h); lineTo(w, h); lineTo(w, h - b)
            },
            color = accentColor.copy(alpha = 0.45f * p),
            style = Stroke(width = 1.1.dp.toPx())
        )
    }
}

/**
 * Cyberpunk 2077 boot sequence played right when the app opens.
 */
@Composable
fun NovaBootSequence(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    var stage by remember { mutableIntStateOf(0) }
    val constructionProgress = remember { Animatable(0f) }

    LaunchedEffect(visible, reducedMotion) {
        if (!visible) return@LaunchedEffect
        if (reducedMotion) {
            constructionProgress.snapTo(1f)
            delay(180L)
            onFinished()
            return@LaunchedEffect
        }
        stage = 1 // GEOMETRIC CONSTRUCTION
        constructionProgress.snapTo(0f)
        constructionProgress.animateTo(
            targetValue = 1f,
            animationSpec = NovaMotion.fastTween(720)
        )
        stage = 2 // GLITCH SYNC
        delay(240L)
        stage = 3 // ARMED
        delay(320L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(NovaMotion.fastTween(220)) + scaleOut(
            targetScale = 1.06f,
            animationSpec = NovaMotion.fastTween(220)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NovaColors.TrueBlack),
            contentAlignment = Alignment.Center
        ) {
            NovaPixelNetworkBackground()

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.novaGlitchPhysics(stage == 2)
            ) {
                Box(
                    modifier = Modifier.size(136.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val p = constructionProgress.value
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val gridColor = NovaColors.SignalRed.copy(alpha = 0.16f)
                        val step = w / 6f
                        for (i in 1..5) {
                            drawLine(gridColor, Offset(i * step, 0f), Offset(i * step, h), 0.7.dp.toPx())
                            drawLine(gridColor, Offset(0f, i * step), Offset(w, i * step), 0.7.dp.toPx())
                        }
                        // Corner HUD brackets
                        val bLen = 14.dp.toPx() * p.coerceIn(0f, 1f)
                        val bStroke = 1.4.dp.toPx()
                        val bColor = NovaColors.SignalRed.copy(alpha = 0.75f)
                        drawLine(bColor, Offset(0f, 0f), Offset(bLen, 0f), bStroke)
                        drawLine(bColor, Offset(0f, 0f), Offset(0f, bLen), bStroke)
                        drawLine(bColor, Offset(w, 0f), Offset(w - bLen, 0f), bStroke)
                        drawLine(bColor, Offset(w, 0f), Offset(w, bLen), bStroke)
                        drawLine(bColor, Offset(0f, h), Offset(bLen, h), bStroke)
                        drawLine(bColor, Offset(0f, h), Offset(0f, h - bLen), bStroke)
                        drawLine(bColor, Offset(w, h), Offset(w - bLen, h), bStroke)
                        drawLine(bColor, Offset(w, h), Offset(w, h - bLen), bStroke)

                        // Geometric N wireframe construction vectors before solid fill
                        val leftProgress = (p * 3f).coerceIn(0f, 1f)
                        val diagProgress = ((p - 0.30f) * 3f).coerceIn(0f, 1f)
                        val rightProgress = ((p - 0.60f) * 2.5f).coerceIn(0f, 1f)
                        val wireStroke = 2.dp.toPx()
                        val x1 = w * 0.24f
                        val x2 = w * 0.76f
                        val yTop = h * 0.16f
                        val yBot = h * 0.84f

                        if (leftProgress > 0f) {
                            val curY = yBot - (yBot - yTop) * leftProgress
                            drawLine(NovaColors.White, Offset(x1, yBot), Offset(x1, curY), wireStroke)
                            drawCircle(NovaColors.SignalRed, 3.dp.toPx(), Offset(x1, curY))
                        }
                        if (diagProgress > 0f) {
                            val curX = x1 + (x2 - x1) * diagProgress
                            val curY = yTop + (yBot - yTop) * diagProgress
                            drawLine(NovaColors.SignalRed, Offset(x1, yTop), Offset(curX, curY), wireStroke * 1.2f)
                            drawCircle(NovaColors.White, 3.dp.toPx(), Offset(curX, curY))
                        }
                        if (rightProgress > 0f) {
                            val curY = yBot - (yBot - yTop) * rightProgress
                            drawLine(NovaColors.White, Offset(x2, yBot), Offset(x2, curY), wireStroke)
                            drawCircle(NovaColors.SignalRed, 3.dp.toPx(), Offset(x2, curY))
                        }
                    }

                    if (p > 0.72f) {
                        NovaLogo(
                            size = 104.dp,
                            animateEntrance = false,
                            logoState = when (stage) {
                                1 -> NovaLogoState.ASSEMBLING
                                2 -> NovaLogoState.GLITCH
                                else -> NovaLogoState.SYNCING
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                NovaTextDecoder(
                    text = "NOVA // NOSMITH.EXE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NovaColors.White,
                    decodeKey = stage
                )
                Text(
                    text = when (stage) {
                        1 -> "CONSTRUCTING GEOMETRY..."
                        2 -> "CALIBRATING SIGNAL..."
                        else -> "SYSTEM ARMED // READY"
                    },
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
