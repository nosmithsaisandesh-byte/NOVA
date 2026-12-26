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
 * Cinematic 3D Biometric Ring Startup Reveal:
 * 1. Tiny crimson energy point ignites on true black.
 * 2. Thin luminous rings emerge and rotate on distinct 3D axes with front/behind perspective depth.
 * 3. Rotation accelerates with lightweight directional trails, then converges into a dimensional sphere.
 * 4. Sphere materialises with liquid-glass/crimson lighting, settles, and reveals NOVA.
 * Skippable on tap; respects Reduce Motion with a fast fade.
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
            animationSpec = tween(durationMillis = 1900, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = NovaMotion.fastTween(180))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NovaColors.TrueBlack)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished
                ),
            contentAlignment = Alignment.Center
        ) {
            val t = timeline.value
            val accent = NovaColors.SignalRed
            val deep = NovaColors.DeepRed
            val decodeStage = when {
                t < 0.35f -> 0
                t < 0.70f -> 1
                else -> 2
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Canvas(modifier = Modifier.size(240.dp)) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val maxR = size.minDimension * 0.34f
                    val focal = maxR * 3.4f

                    // Phase 01: Ignition -> Phase 02: Dimensional Rings -> Phase 03: Rotation
                    // -> Phase 04: Collapse -> Phase 05: Dimensional Sphere Reveal -> Phase 06: Idle
                    val pointAlpha = (t / 0.14f).coerceIn(0f, 1f)
                    val ringReveal = ((t - 0.12f) / 0.20f).coerceIn(0f, 1f)
                    val collapse = ((t - 0.56f) / 0.22f).coerceIn(0f, 1f)
                    val sphereP = ((t - 0.72f) / 0.24f).coerceIn(0f, 1f)
                    val smoothSphere = sphereP * sphereP * (3f - 2f * sphereP)
                    val sphereR = maxR * 0.96f * smoothSphere

                    if (sphereP < 0.25f) {
                        drawCircle(
                            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.45f * pointAlpha),
                                    deep.copy(alpha = 0.20f * pointAlpha),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = maxR * 0.45f
                            ),
                            radius = maxR * 0.45f,
                            center = Offset(cx, cy)
                        )
                    }

                    fun draw3dRing(
                        radius: Float,
                        tiltX: Float,
                        tiltY: Float,
                        spinZ: Float,
                        ringColor: Color,
                        strokePx: Float,
                        drawBackHalf: Boolean
                    ) {
                        val segments = 56
                        val cosX = cos(tiltX); val sinX = sin(tiltX)
                        val cosY = cos(tiltY); val sinY = sin(tiltY)
                        val cosZ = cos(spinZ); val sinZ = sin(spinZ)

                        var prev: Offset? = null
                        var prevZ = 0f
                        for (i in 0..segments) {
                            val theta = (i.toFloat() / segments) * (2f * Math.PI.toFloat())
                            val x0 = radius * cos(theta)
                            val y0 = radius * sin(theta)
                            val x1 = x0 * cosZ - y0 * sinZ
                            val y1 = x0 * sinZ + y0 * cosZ
                            val y2 = y1 * cosX
                            val z2 = y1 * sinX
                            val x3 = x1 * cosY + z2 * sinY
                            val z3 = -x1 * sinY + z2 * cosY

                            val scale = focal / (focal - z3)
                            val pt = Offset(cx + x3 * scale, cy + y2 * scale)
                            if (prev != null) {
                                val avgZ = (prevZ + z3) * 0.5f
                                val isBack = avgZ < 0f
                                if (isBack == drawBackHalf) {
                                    val depthAlpha = if (isBack) 0.28f else 0.95f
                                    drawLine(
                                        color = ringColor.copy(alpha = ringColor.alpha * depthAlpha),
                                        start = prev!!,
                                        end = pt,
                                        strokeWidth = strokePx * (if (isBack) 0.78f else 1.15f)
                                    )
                                }
                            }
                            prev = pt
                            prevZ = z3
                        }
                    }

                    val accel = t * t * 11f
                    val ringConfigs = listOf(
                        Triple(maxR * (1.12f * (1f - 0.85f * collapse)), 0.95f + accel * 0.6f, 0.45f + accel * 0.4f),
                        Triple(maxR * (0.98f * (1f - 0.85f * collapse)), -0.75f - accel * 0.5f, 1.10f + accel * 0.7f),
                        Triple(maxR * (0.84f * (1f - 0.85f * collapse)), 0.35f + accel * 0.8f, -0.85f + accel * 0.5f),
                        Triple(maxR * (0.72f * (1f - 0.85f * collapse)), -1.15f + accel * 0.4f, 0.65f - accel * 0.6f)
                    )

                    val ringsVisibleAlpha = ringReveal * (1f - ((t - 0.74f) / 0.14f).coerceIn(0f, 1f))
                    if (ringsVisibleAlpha > 0.01f) {
                        ringConfigs.forEachIndexed { idx, (r, tx, ty) ->
                            val trailCount = if (t in 0.45f..0.78f) 2 else 1
                            for (tr in 0 until trailCount) {
                                val lag = tr * 0.20f
                                val col = (if (idx == 1 && tr == 0) NovaColors.White else accent)
                                    .copy(alpha = ringsVisibleAlpha * (if (tr == 0) 0.92f else 0.26f))
                                draw3dRing(r, tx - lag, ty - lag, accel - lag, col, 1.9.dp.toPx(), drawBackHalf = true)
                            }
                        }
                    }

                    if (sphereP > 0.04f) {
                        drawDimensionalSphere(
                            center = Offset(cx, cy),
                            radius = sphereR,
                            orbState = NovaOrbState.STANDBY,
                            orbStyle = com.nosmith.nova.domain.model.NovaOrbStyle.LIQUID_CORE,
                            rms = 0f,
                            drift = t * 1.6f,
                            breath = smoothSphere * 0.5f,
                            glowStrength = 1.0f,
                            batteryFriendly = false,
                            accent = accent,
                            deep = deep,
                            white = NovaColors.White
                        )
                    } else {
                        drawCircle(
                            color = NovaColors.White.copy(alpha = pointAlpha),
                            radius = (3.2f + 1.8f * pointAlpha).dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    }

                    if (ringsVisibleAlpha > 0.01f) {
                        ringConfigs.forEachIndexed { idx, (r, tx, ty) ->
                            val trailCount = if (t in 0.45f..0.78f) 2 else 1
                            for (tr in 0 until trailCount) {
                                val lag = tr * 0.20f
                                val col = (if (idx == 1 && tr == 0) NovaColors.White else accent)
                                    .copy(alpha = ringsVisibleAlpha * (if (tr == 0) 0.96f else 0.30f))
                                draw3dRing(r, tx - lag, ty - lag, accel - lag, col, 2.1.dp.toPx(), drawBackHalf = false)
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
                        t < 0.35f -> "IGNITING CORE..."
                        t < 0.70f -> "SYNCHRONISING 3D BIOMETRIC RINGS..."
                        else -> "NOVA v1.1 // TAP TO SKIP"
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
