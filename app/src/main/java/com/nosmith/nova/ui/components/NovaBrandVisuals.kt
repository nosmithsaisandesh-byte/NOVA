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
 * Startup sequence recreating the exact motion language of Glitch Logo Opener_0p.mp4:
 * 1) Vertical RGB/crimson chromatic drop-in with stacked echo trails
 * 2) Explosive horizontal streak / warp-zoom burst
 * 3) Snap-back condensation into the supplied NOVA NØVA insignia
 * 4) Brief 1-frame chromatic echo pulse, then clean settle into the dashboard.
 */
@Composable
fun NovaBootSequence(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    var stage by remember { mutableIntStateOf(0) }
    val dropProgress = remember { Animatable(0f) }
    val streakProgress = remember { Animatable(0f) }

    LaunchedEffect(visible, reducedMotion) {
        if (!visible) return@LaunchedEffect
        if (reducedMotion) {
            dropProgress.snapTo(1f)
            delay(180L)
            onFinished()
            return@LaunchedEffect
        }
        stage = 1
        dropProgress.snapTo(0f)
        dropProgress.animateTo(1f, animationSpec = NovaMotion.fastTween(360))

        stage = 2
        streakProgress.snapTo(1f)
        streakProgress.animateTo(0f, animationSpec = NovaMotion.fastTween(260))

        stage = 3
        delay(220L)
        stage = 4
        delay(90L)
        stage = 3
        delay(240L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(NovaMotion.fastTween(220)) + scaleOut(
            targetScale = 1.05f,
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

            val dp = dropProgress.value
            val sp = streakProgress.value
            val dropOffsetY = (1f - dp) * -280f
            val stretchX = 1f + sp * 1.15f
            val squeezeY = 1f - sp * 0.18f

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (dp < 0.98f || sp > 0.05f || stage == 4) {
                        val trailOffset = ((1f - dp) * 52f + sp * 34f + if (stage == 4) 16f else 0f).toInt()
                        Image(
                            painter = painterResource(id = R.drawable.nova_supplied_full),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(Color(0x99FF263D), BlendMode.SrcIn),
                            modifier = Modifier
                                .fillMaxSize()
                                .offset { IntOffset(-trailOffset, -(trailOffset / 2)) }
                                .graphicsLayer {
                                    scaleX = stretchX * 1.04f
                                    scaleY = squeezeY
                                }
                        )
                        Image(
                            painter = painterResource(id = R.drawable.nova_supplied_full),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(Color(0x66F2F2F2), BlendMode.SrcIn),
                            modifier = Modifier
                                .fillMaxSize()
                                .offset { IntOffset(trailOffset, trailOffset / 3) }
                                .graphicsLayer {
                                    scaleX = stretchX * 0.96f
                                    scaleY = squeezeY
                                }
                        )
                    }

                    Image(
                        painter = painterResource(id = R.drawable.nova_supplied_full),
                        contentDescription = "NOVA Boot Insignia",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationY = dropOffsetY
                                scaleX = stretchX
                                scaleY = squeezeY
                                alpha = (dp * 1.2f).coerceIn(0f, 1f)
                            }
                    )
                }

                Text(
                    text = when (stage) {
                        1 -> "INITIALIZING NOSMITH.EXE..."
                        2 -> "SYNCHRONIZING SIGNAL..."
                        else -> "NOVA v1.0.0.1 // ARMED"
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
