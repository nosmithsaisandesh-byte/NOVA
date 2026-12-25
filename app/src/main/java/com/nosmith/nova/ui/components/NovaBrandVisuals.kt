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
 * True Geometry-Glitch Morphing Boot Sequence (ZERO fade-in / ZERO fade-out):
 *  - Stage 1 (0.00-0.44): Sharp 100%-opaque vector geometry (orbital ring, N blades, HUD brackets)
 *    constructs and morphs from thin laser lines into solid angular shards.
 *  - Stage 2 (0.44-0.80): 12 horizontal clip-band slices of the supplied NOVA NØVA logo snap
 *    into place in glitch order with horizontal displacement & chromatic RGB/crimson echoes.
 *  - Stage 3 (0.80-1.00): Hard glitch lock-in + geometric shutter wipe into the dashboard.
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
            animationSpec = tween(durationMillis = 2700, easing = LinearEasing)
        )
        onFinished()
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
            NovaPixelNetworkBackground()

            val t = timeline.value // 0f..1f
            val geoP = (t / 0.44f).coerceIn(0f, 1f)
            val morphP = ((t - 0.40f) / 0.38f).coerceIn(0f, 1f)
            val isLockFlash = t in 0.80f..0.85f
            val sliceOrder = remember { intArrayOf(5, 2, 9, 0, 7, 11, 3, 8, 1, 6, 4, 10) }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(268.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Layer A: Pure solid-opacity geometric vector construction & morphing (NO fades!)
                    if (morphP < 0.92f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val cx = w * 0.5f
                            val cy = h * 0.43f

                            // 1. Expanding corner HUD brackets
                            val bracketExpand = (geoP * 1.4f).coerceIn(0f, 1f)
                            val bDist = w * 0.46f * bracketExpand
                            val bLen = 16.dp.toPx()
                            val bStroke = 1.6.dp.toPx()
                            listOf(
                                Offset(cx - bDist, cy - bDist) to Pair(Offset(bLen, 0f), Offset(0f, bLen)),
                                Offset(cx + bDist, cy - bDist) to Pair(Offset(-bLen, 0f), Offset(0f, bLen)),
                                Offset(cx - bDist, cy + bDist) to Pair(Offset(bLen, 0f), Offset(0f, -bLen)),
                                Offset(cx + bDist, cy + bDist) to Pair(Offset(-bLen, 0f), Offset(0f, -bLen))
                            ).forEach { (corner, dirs) ->
                                drawLine(NovaColors.SignalRed, corner, corner + dirs.first, bStroke)
                                drawLine(NovaColors.SignalRed, corner, corner + dirs.second, bStroke)
                            }

                            // 2. Sweeping orbital ring (tilted ellipse matching supplied logo swoosh)
                            val orbitSweep = ((geoP - 0.10f) / 0.55f).coerceIn(0f, 1f) * 360f
                            if (orbitSweep > 0f) {
                                rotate(degrees = -34f, pivot = Offset(cx, cy)) {
                                    drawArc(
                                        color = NovaColors.SignalRed,
                                        startAngle = -140f,
                                        sweepAngle = orbitSweep,
                                        useCenter = false,
                                        topLeft = Offset(cx - w * 0.44f, cy - h * 0.16f),
                                        size = androidx.compose.ui.geometry.Size(w * 0.88f, h * 0.32f),
                                        style = Stroke(width = (1.5f + geoP * 2.5f).dp.toPx())
                                    )
                                }
                            }

                            // 3. Geometric N vector blades building vertex-by-vertex then morphing thick
                            val leftP = (geoP * 2.6f).coerceIn(0f, 1f)
                            val diagP = ((geoP - 0.25f) * 2.6f).coerceIn(0f, 1f)
                            val rightP = ((geoP - 0.50f) * 2.4f).coerceIn(0f, 1f)
                            val bladeWidth = (2.dp.toPx() + (geoP * geoP) * 16.dp.toPx())

                            val xL = w * 0.28f
                            val xR = w * 0.72f
                            val yTop = h * 0.16f
                            val yBot = h * 0.56f

                            if (leftP > 0f) {
                                val curTop = yBot - (yBot - yTop) * leftP
                                drawLine(NovaColors.DeepRed, Offset(xL - 3f, yBot), Offset(xL - 3f, curTop), bladeWidth)
                                drawLine(NovaColors.SignalRed, Offset(xL, yBot), Offset(xL, curTop), bladeWidth * 0.75f)
                            }
                            if (diagP > 0f) {
                                val curX = xL + (xR - xL) * diagP
                                val curY = yTop + (yBot - yTop) * diagP
                                drawLine(NovaColors.White, Offset(xL + 2f, yTop - 2f), Offset(curX + 2f, curY - 2f), bladeWidth * 0.55f)
                                drawLine(NovaColors.SignalRed, Offset(xL, yTop), Offset(curX, curY), bladeWidth * 0.85f)
                            }
                            if (rightP > 0f) {
                                val curTop = yBot - (yBot - yTop) * rightP
                                drawLine(NovaColors.SignalRed, Offset(xR, yBot), Offset(xR, curTop), bladeWidth * 0.85f)
                            }

                            // 4. Lower NØVA geometric lock bars snapping inward
                            if (geoP > 0.65f) {
                                val barP = ((geoP - 0.65f) / 0.35f).coerceIn(0f, 1f)
                                val barW = w * 0.56f * barP
                                drawLine(
                                    color = NovaColors.SignalRed,
                                    start = Offset(cx - barW / 2f, h * 0.70f),
                                    end = Offset(cx + barW / 2f, h * 0.70f),
                                    strokeWidth = 3.dp.toPx()
                                )
                            }
                        }
                    }

                    // Layer B: Hard 12-band horizontal glitch-slice morph into the exact supplied logo (ZERO fades!)
                    if (morphP > 0f) {
                        val activeSlices = (morphP * 12f).toInt().coerceIn(0, 12)
                        for (s in 0 until 12) {
                            val rank = sliceOrder.indexOf(s)
                            if (rank < activeSlices) {
                                val sliceSettled = morphP > 0.86f || rank < activeSlices - 2
                                val jitterX = when {
                                    isLockFlash -> if (s % 2 == 0) 14f else -14f
                                    sliceSettled -> 0f
                                    else -> if (s % 2 == 0) (1f - morphP) * 44f else -(1f - morphP) * 44f
                                }
                                // Chromatic glitch slice echo on active transitioning bands
                                if (!sliceSettled || isLockFlash) {
                                    Image(
                                        painter = painterResource(id = R.drawable.nova_supplied_full),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        colorFilter = ColorFilter.tint(NovaColors.White, BlendMode.SrcIn),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .offset { IntOffset((jitterX * 1.4f).toInt(), 0) }
                                            .drawWithContent {
                                                val sliceH = size.height / 12f
                                                clipRect(0f, s * sliceH, size.width, (s + 1) * sliceH) {
                                                    this@drawWithContent.drawContent()
                                                }
                                            }
                                    )
                                }
                                Image(
                                    painter = painterResource(id = R.drawable.nova_supplied_full),
                                    contentDescription = if (s == 0) "NOVA Supplied Logo" else null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .offset { IntOffset(jitterX.toInt(), 0) }
                                        .drawWithContent {
                                            val sliceH = size.height / 12f
                                            clipRect(0f, s * sliceH, size.width, (s + 1) * sliceH) {
                                                this@drawWithContent.drawContent()
                                            }
                                        }
                                )
                            }
                        }
                    }
                }

                Text(
                    text = when {
                        t < 0.44f -> "CONSTRUCTING GEOMETRY..."
                        t < 0.80f -> "MORPHING GLITCH MATRIX..."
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
