package com.nosmith.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
 * Renders the user-supplied custom NOVA N insignia with chromatic echo and state-aware glitch physics.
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
                delay(if (logoState == NovaLogoState.GLITCH) 100L else 220L)
            }
        } else {
            glitchTick = 0
        }
    }

    val p = reveal.value
    val glitchShift = when {
        reducedMotion -> 0f
        logoState == NovaLogoState.FRAGMENTED -> 5f
        logoState == NovaLogoState.GLITCH -> if (glitchTick % 2 == 0) 6f else -4f
        logoState == NovaLogoState.SYNCING -> 2.5f
        else -> 0f
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                alpha = p
                scaleX = 0.85f + 0.15f * p
                scaleY = 0.85f + 0.15f * p
            },
        contentAlignment = Alignment.Center
    ) {
        if (glitchShift != 0f) {
            Image(
                painter = painterResource(id = R.drawable.nova_supplied_logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(NovaColors.DeepRed.copy(alpha = 0.65f), BlendMode.SrcIn),
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(-glitchShift.toInt(), 0) }
            )
            Image(
                painter = painterResource(id = R.drawable.nova_supplied_logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(NovaColors.White.copy(alpha = 0.35f), BlendMode.SrcIn),
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(glitchShift.toInt(), 0) }
            )
        }
        Image(
            painter = painterResource(id = R.drawable.nova_supplied_logo),
            contentDescription = "NOVA Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Startup sequence faithfully recreating the beat-for-beat choreography of Glitch Logo Opener_0p.mp4
 * using the user's supplied NOVA NØVA logo (zero watermarks):
 *  - 0.00-0.25s: Black void + subtle ambient sparks
 *  - 0.25-0.60s: Vertical drop-in with tall stacked RGB/crimson echo trails
 *  - 0.60-0.95s: 3D perspective tilt + 4-layer stepped extrusion stack
 *  - 0.95-1.25s: Explosive horizontal warp-streak burst across the screen
 *  - 1.25-1.85s: Snap-back condensation with horizontal slice tearing
 *  - 1.85-2.65s: Clean locked-in supplied NOVA emblem
 *  - 2.65-2.85s: Crisp chromatic glitch echo pulse
 *  - 2.85-3.35s: Rock-solid settle before dashboard reveal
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
            animationSpec = tween(durationMillis = 3350, easing = LinearEasing)
        )
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(NovaMotion.fastTween(240)) + scaleOut(
            targetScale = 1.04f,
            animationSpec = NovaMotion.fastTween(240)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NovaColors.TrueBlack),
            contentAlignment = Alignment.Center
        ) {
            NovaPixelNetworkBackground()

            val t = timeline.value // 0f..1f over 3.35s

            // Phase computations matching video timestamps
            val dropP = ((t - 0.06f) / 0.12f).coerceIn(0f, 1f) // 0.20s -> 0.60s
            val tiltP = if (t in 0.18f..0.28f) ((t - 0.18f) / 0.10f) else 0f
            val burstP = when {
                t < 0.28f -> 0f
                t < 0.34f -> (t - 0.28f) / 0.06f
                t < 0.44f -> 1f - ((t - 0.34f) / 0.10f)
                else -> 0f
            }
            val settleGlitch = if (t in 0.44f..0.55f) (1f - (t - 0.44f) / 0.11f) else 0f
            val echoPulse = if (t in 0.78f..0.84f) 1f else 0f

            val dropOffsetY = (1f - dropP) * -420f
            val scaleXMain = 1f + burstP * 1.75f
            val scaleYMain = (1f - burstP * 0.24f).coerceAtLeast(0.5f)
            val rotY = tiltP * -26f + burstP * 14f
            val rotZ = tiltP * -6f
            val mainAlpha = ((t - 0.05f) / 0.06f).coerceIn(0f, 1f)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (mainAlpha > 0.01f) {
                        // Stacked multi-layer chromatic extrusion & warp-streak echoes
                        val showEchoes = dropP < 0.99f || tiltP > 0f || burstP > 0.02f || settleGlitch > 0.05f || echoPulse > 0f
                        if (showEchoes) {
                            val stackCount = 4
                            for (layer in stackCount downTo 1) {
                                val f = layer.toFloat()
                                val ox = (burstP * 48f * f) + (settleGlitch * 14f * (if (layer % 2 == 0) 1f else -1f)) + (echoPulse * 12f * (if (layer % 2 == 0) 1f else -1f))
                                val oy = -((1f - dropP) * 65f * f) + (tiltP * 10f * f)
                                val tint = when (layer % 3) {
                                    0 -> Color(0xAAFF263D) // Signal Red trail
                                    1 -> Color(0x88F2F2F2) // White/Cyan-contrast highlight trail
                                    else -> Color(0x99850D20) // Deep Red trail
                                }
                                Image(
                                    painter = painterResource(id = R.drawable.nova_supplied_full),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationX = ox
                                            translationY = oy + dropOffsetY * 0.65f
                                            scaleX = scaleXMain * (1f + 0.06f * f * burstP)
                                            scaleY = scaleYMain
                                            rotationY = rotY
                                            rotationZ = rotZ
                                            alpha = (0.72f / f) * mainAlpha
                                        }
                                )
                            }
                        }

                        // Primary supplied NOVA NØVA logo
                        Image(
                            painter = painterResource(id = R.drawable.nova_supplied_full),
                            contentDescription = "NOVA Boot Insignia",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = settleGlitch * if (((t * 100).toInt() % 2) == 0) 18f else -18f
                                    translationY = dropOffsetY
                                    scaleX = scaleXMain
                                    scaleY = scaleYMain
                                    rotationY = rotY
                                    rotationZ = rotZ
                                    alpha = mainAlpha
                                }
                        )
                    }
                }

                Text(
                    text = when {
                        t < 0.28f -> "INITIALIZING NOSMITH.EXE..."
                        t < 0.55f -> "SYNCHRONIZING SIGNAL..."
                        else -> "NOVA v1.0.0.1 // ARMED"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.SignalRed.copy(alpha = mainAlpha)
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
