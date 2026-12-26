package com.nosmith.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nosmith.nova.R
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
 * Smooth Particle-to-Shape Morphing + Glitch Decoder Boot Sequence (ZERO bitmap background):
 *  - 72 particles converge into the pure-vector Cyberpunk N + orbital swoosh
 *  - Solid razor blades morph smoothly out of the converged particle nodes
 *  - Glitch decoder reveals "N Ø V A // NOSMITH.EXE" and transitions cleanly via vertical shutter.
 */
@Composable
fun NovaBootSequence(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val timeline = remember { Animatable(0f) }

    LaunchedEffect(visible, reducedMotion) {
        if (!visible) return@LaunchedEffect
        if (reducedMotion) {
            timeline.snapTo(1f)
            delay(180L)
            onFinished()
            return@LaunchedEffect
        }
        timeline.snapTo(0f)
        timeline.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2400, easing = LinearEasing)
        )
        onFinished()
    }

    val particleTargets = remember {
        val list = ArrayList<Offset>(72)
        for (i in 0 until 18) list.add(Offset(0.29f, 0.18f + (i / 17f) * 0.42f))
        for (i in 0 until 20) {
            val f = i / 19f
            list.add(Offset(0.29f + f * 0.42f, 0.18f + f * 0.42f))
        }
        for (i in 0 until 18) list.add(Offset(0.71f, 0.18f + (i / 17f) * 0.42f))
        for (i in 0 until 16) {
            val angle = (i / 16.0) * Math.PI * 2.0
            val rx = 0.42 * cos(angle)
            val ry = 0.15 * sin(angle)
            val rad = Math.toRadians(-34.0)
            list.add(
                Offset(
                    (0.50 + rx * cos(rad) - ry * sin(rad)).toFloat(),
                    (0.39 + rx * sin(rad) + ry * cos(rad)).toFloat()
                )
            )
        }
        list
    }

    AnimatedVisibility(
        visible = visible,
        exit = shrinkVertically(
            shrinkTowards = Alignment.CenterVertically,
            animationSpec = NovaMotion.fastTween(180)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NovaColors.TrueBlack),
            contentAlignment = Alignment.Center
        ) {
            val t = timeline.value
            val morphP = (t / 0.56f).coerceIn(0f, 1f)
            val smoothMorph = morphP * morphP * (3f - 2f * morphP)
            val solidP = ((t - 0.42f) / 0.38f).coerceIn(0f, 1f)
            val decodeStage = when {
                t < 0.30f -> 0
                t < 0.60f -> 1
                else -> 2
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Canvas(modifier = Modifier.size(256.dp)) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val cy = h * 0.39f

                    // Particles converging into N + orbital ring
                    var prevPos: Offset? = null
                    particleTargets.forEachIndexed { idx, target ->
                        val seed = idx * 1.73f
                        val startX = 0.5f + 0.44f * cos(seed + t * 5f)
                        val startY = 0.42f + 0.40f * sin(seed * 1.3f - t * 4f)
                        val curPos = Offset(
                            (startX + (target.x - startX) * smoothMorph) * w,
                            (startY + (target.y - startY) * smoothMorph) * h
                        )
                        if (prevPos != null && idx % 3 != 0 && solidP < 0.9f) {
                            drawLine(
                                color = NovaColors.SignalRed.copy(alpha = 0.45f),
                                start = prevPos!!,
                                end = curPos,
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        if (solidP < 0.95f) {
                            drawCircle(
                                color = if (idx % 5 == 0) NovaColors.White else NovaColors.SignalRed,
                                radius = (2.6f - smoothMorph * 0.8f).dp.toPx(),
                                center = curPos
                            )
                        }
                        prevPos = curPos
                    }

                    // Smooth pure-vector N + orbital swoosh morphing out of converged nodes
                    if (solidP > 0f) {
                        val glitchShift = if (t in 0.78f..0.85f) 7.dp.toPx() else 0f
                        rotate(degrees = -34f, pivot = Offset(cx, cy)) {
                            drawArc(
                                color = NovaColors.SignalRed,
                                startAngle = -140f,
                                sweepAngle = 360f * solidP,
                                useCenter = false,
                                topLeft = Offset(cx - w * 0.42f, cy - h * 0.15f),
                                size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.30f),
                                style = Stroke(width = 2.4.dp.toPx())
                            )
                        }
                        val bw = 16.dp.toPx() * solidP
                        val xL = w * 0.29f + glitchShift
                        val xR = w * 0.71f - glitchShift
                        val yTop = h * 0.18f
                        val yBot = h * 0.60f
                        drawLine(NovaColors.DeepRed, Offset(xL - 3f, yBot), Offset(xL - 3f, yTop), bw)
                        drawLine(NovaColors.SignalRed, Offset(xL, yBot), Offset(xL, yTop), bw * 0.8f)
                        drawLine(NovaColors.White, Offset(xL + 2f, yTop), Offset(xR + 2f, yBot), bw * 0.45f)
                        drawLine(NovaColors.SignalRed, Offset(xL, yTop), Offset(xR, yBot), bw * 0.85f)
                        drawLine(NovaColors.SignalRed, Offset(xR, yBot), Offset(xR, yTop), bw * 0.85f)
                    }
                }

                NovaTextDecoder(
                    text = "N Ø V A // NOSMITH.EXE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NovaColors.White,
                    decodeKey = decodeStage
                )

                Text(
                    text = when {
                        t < 0.56f -> "MORPHING PARTICLE MATRIX..."
                        t < 0.85f -> "DECODING SIGNAL..."
                        else -> "NOVA v1.0.0.1 // SYSTEM ONLINE"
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
