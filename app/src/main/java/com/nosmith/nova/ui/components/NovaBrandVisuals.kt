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
 * Particle-to-Shape Morphing + Glitch Decoder Boot Sequence (ZERO fade-in / ZERO fade-out):
 *  - Stage 1 (0.00-0.48): 72 glowing crimson/white particles swarm in orbital trajectories and
 *    converge directly onto the exact N + orbital ring target geometry, morphing into solid blades.
 *  - Stage 2 (0.48-0.84): Horizontal clip-band slices of the cleanly extracted supplied NOVA logo
 *    snap into place with glitch displacement & chromatic RGB/white echoes while the title glitch-decodes.
 *  - Stage 3 (0.84-1.00): Hard glitch lock-in + geometric vertical shutter wipe into the dashboard.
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
            animationSpec = tween(durationMillis = 2800, easing = LinearEasing)
        )
        onFinished()
    }

    // Precomputed particle swarm targets forming the N + tilted orbital ring
    val particleTargets = remember {
        val list = ArrayList<Offset>(72)
        // Left pillar (18 points)
        for (i in 0 until 18) {
            val f = i / 17f
            list.add(Offset(0.28f, 0.16f + f * 0.40f))
        }
        // Diagonal blade (20 points)
        for (i in 0 until 20) {
            val f = i / 19f
            list.add(Offset(0.28f + f * 0.44f, 0.16f + f * 0.40f))
        }
        // Right pillar (18 points)
        for (i in 0 until 18) {
            val f = i / 17f
            list.add(Offset(0.72f, 0.16f + f * 0.40f))
        }
        // Orbital ring (16 points)
        for (i in 0 until 16) {
            val angle = (i / 16.0) * Math.PI * 2.0
            val rx = 0.42 * cos(angle)
            val ry = 0.15 * sin(angle)
            val rad = Math.toRadians(-34.0)
            val tx = 0.50 + rx * cos(rad) - ry * sin(rad)
            val ty = 0.36 + rx * sin(rad) + ry * cos(rad)
            list.add(Offset(tx.toFloat(), ty.toFloat()))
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
            val t = timeline.value // 0f..1f
            val particleMorphP = (t / 0.48f).coerceIn(0f, 1f)
            val smoothMorph = particleMorphP * particleMorphP * (3f - 2f * particleMorphP)
            val sliceMorphP = ((t - 0.44f) / 0.38f).coerceIn(0f, 1f)
            val isLockFlash = t in 0.82f..0.87f
            val sliceOrder = remember { intArrayOf(5, 2, 9, 0, 7, 11, 3, 8, 1, 6, 4, 10) }
            val decodeStage = when {
                t < 0.25f -> 0
                t < 0.50f -> 1
                t < 0.78f -> 2
                else -> 3
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(276.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Layer A: Particle-to-Shape Morphing into Geometric N (ZERO fades!)
                    if (sliceMorphP < 0.90f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val cx = w * 0.5f
                            val cy = h * 0.38f

                            // Corner HUD brackets snapping outward
                            val bDist = w * 0.47f * (particleMorphP * 1.3f).coerceIn(0f, 1f)
                            val bLen = 15.dp.toPx()
                            val bStroke = 1.6.dp.toPx()
                            listOf(
                                Offset(cx - bDist, cy - bDist * 0.85f) to Pair(Offset(bLen, 0f), Offset(0f, bLen)),
                                Offset(cx + bDist, cy - bDist * 0.85f) to Pair(Offset(-bLen, 0f), Offset(0f, bLen)),
                                Offset(cx - bDist, cy + bDist * 0.85f) to Pair(Offset(bLen, 0f), Offset(0f, -bLen)),
                                Offset(cx + bDist, cy + bDist * 0.85f) to Pair(Offset(-bLen, 0f), Offset(0f, -bLen))
                            ).forEach { (corner, dirs) ->
                                drawLine(NovaColors.SignalRed, corner, corner + dirs.first, bStroke)
                                drawLine(NovaColors.SignalRed, corner, corner + dirs.second, bStroke)
                            }

                            // Particle swarm converging onto N + orbital ring vertices
                            var prevPos: Offset? = null
                            particleTargets.forEachIndexed { idx, target ->
                                val seed = idx * 1.73f
                                val startX = 0.5f + 0.44f * cos(seed + t * 5f)
                                val startY = 0.42f + 0.40f * sin(seed * 1.3f - t * 4f)
                                val px = (startX + (target.x - startX) * smoothMorph) * w
                                val py = (startY + (target.y - startY) * smoothMorph) * h
                                val curPos = Offset(px, py)

                                if (prevPos != null && idx % 3 != 0) {
                                    drawLine(
                                        color = NovaColors.SignalRed,
                                        start = prevPos!!,
                                        end = curPos,
                                        strokeWidth = (0.8f + smoothMorph * 1.2f).dp.toPx()
                                    )
                                }
                                drawCircle(
                                    color = if (idx % 5 == 0) NovaColors.White else NovaColors.SignalRed,
                                    radius = (2.8f - smoothMorph * 0.9f).dp.toPx(),
                                    center = curPos
                                )
                                prevPos = curPos
                            }

                            // Once particles converge (> 55%), morph solid angular N blades out of the nodes
                            if (particleMorphP > 0.55f) {
                                val bladeP = ((particleMorphP - 0.55f) / 0.45f).coerceIn(0f, 1f)
                                val bw = (2.dp.toPx() + bladeP * 15.dp.toPx())
                                val xL = w * 0.28f
                                val xR = w * 0.72f
                                val yTop = h * 0.16f
                                val yBot = h * 0.56f
                                drawLine(NovaColors.SignalRed, Offset(xL, yBot), Offset(xL, yTop), bw)
                                drawLine(NovaColors.White, Offset(xL + 2f, yTop), Offset(xR + 2f, yBot), bw * 0.45f)
                                drawLine(NovaColors.SignalRed, Offset(xL, yTop), Offset(xR, yBot), bw * 0.9f)
                                drawLine(NovaColors.SignalRed, Offset(xR, yBot), Offset(xR, yTop), bw)
                            }
                        }
                    }

                    // Layer B: Hard 12-band horizontal glitch-slice morph into clean supplied logo (ZERO fades!)
                    if (sliceMorphP > 0f) {
                        val activeSlices = (sliceMorphP * 12f).toInt().coerceIn(0, 12)
                        for (s in 0 until 12) {
                            val rank = sliceOrder.indexOf(s)
                            if (rank < activeSlices) {
                                val sliceSettled = sliceMorphP > 0.86f || rank < activeSlices - 2
                                val jitterX = when {
                                    isLockFlash -> if (s % 2 == 0) 14f else -14f
                                    sliceSettled -> 0f
                                    else -> if (s % 2 == 0) (1f - sliceMorphP) * 44f else -(1f - sliceMorphP) * 44f
                                }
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

                NovaTextDecoder(
                    text = "N Ø V A // NOSMITH.EXE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NovaColors.White,
                    decodeKey = decodeStage
                )

                Text(
                    text = when {
                        t < 0.48f -> "MORPHING PARTICLE MATRIX..."
                        t < 0.84f -> "DECODING GLITCH SIGNAL..."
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
