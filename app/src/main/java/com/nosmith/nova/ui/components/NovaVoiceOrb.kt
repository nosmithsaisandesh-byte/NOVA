package com.nosmith.nova.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nosmith.nova.domain.model.NovaOrbStyle
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberNovaMotionConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class NovaOrbState {
    STANDBY,
    SUMMONING,
    LISTENING,
    PROCESSING,
    SPEAKING,
    SUCCESS,
    ERROR,
    DISMISS
}

/**
 * Signature centre-screen NOVA Live Orb:
 * - 8 state-driven animations (STANDBY, SUMMONING, LISTENING, PROCESSING, SPEAKING, SUCCESS, ERROR, DISMISS)
 * - 4 visual style presets (LIQUID_CORE, PLASMA, GLASS, MINIMAL_PULSE)
 * - Real microphone RMS reactivity with smooth attack/release
 * - Lightweight NOS-style summon/dismiss scale & streak transitions
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NovaVoiceOrb(
    orbState: NovaOrbState,
    rmsLevel: Float,
    assistantName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 152.dp,
    orbStyle: NovaOrbStyle = NovaOrbStyle.LIQUID_CORE,
    orbScale: Float = 1.0f,
    glowStrength: Float = 1.0f,
    playSummonRingsOnMount: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val motionConfig = rememberNovaMotionConfig()
    val reducedMotion = motionConfig.reducedMotion
    val infinite = rememberInfiniteTransition(label = "nova_voice_orb")

    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(motionConfig.scaleDuration(2400), easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(motionConfig.scaleDuration(1500), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )
    val smoothRms by animateFloatAsState(
        targetValue = if (orbState == NovaOrbState.LISTENING || orbState == NovaOrbState.SPEAKING) {
            rmsLevel.coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = NovaMotion.snappySpring(),
        label = "orb_rms"
    )

    // Summon / Dismiss / Success pulse animatable
    val stateScale = remember { Animatable(1f) }
    val stateAlpha = remember { Animatable(1f) }
    val summonRings = remember { Animatable(if (playSummonRingsOnMount && !reducedMotion) 0f else 1f) }

    LaunchedEffect(playSummonRingsOnMount, reducedMotion) {
        if (playSummonRingsOnMount && !reducedMotion) {
            summonRings.snapTo(0f)
            summonRings.animateTo(1f, tween(motionConfig.scaleDuration(560)))
        } else {
            summonRings.snapTo(1f)
        }
    }

    LaunchedEffect(orbState, reducedMotion) {
        when (orbState) {
            NovaOrbState.SUMMONING -> {
                stateScale.snapTo(if (reducedMotion) 0.94f else 0.42f)
                stateAlpha.snapTo(0.2f)
                stateAlpha.animateTo(1f, tween(motionConfig.scaleDuration(160)))
                stateScale.animateTo(1f, NovaMotion.snappySpring())
                if (!reducedMotion) {
                    summonRings.snapTo(0f)
                    summonRings.animateTo(1f, tween(motionConfig.scaleDuration(560)))
                }
            }
            NovaOrbState.SUCCESS -> {
                stateScale.animateTo(if (reducedMotion) 1.02f else 1.14f, tween(motionConfig.scaleDuration(120)))
                stateScale.animateTo(1f, NovaMotion.snappySpring())
            }
            NovaOrbState.DISMISS -> {
                stateScale.animateTo(0.55f, tween(motionConfig.scaleDuration(160)))
                stateAlpha.animateTo(0f, tween(motionConfig.scaleDuration(140)))
            }
            else -> {
                if (stateAlpha.value < 0.99f) stateAlpha.animateTo(1f, tween(120))
                if (stateScale.value != 1f) stateScale.animateTo(1f, NovaMotion.snappySpring())
            }
        }
    }

    val stateDesc = when (orbState) {
        NovaOrbState.STANDBY -> "Activate $assistantName voice input"
        NovaOrbState.SUMMONING -> "Summoning $assistantName"
        NovaOrbState.LISTENING -> "$assistantName listening"
        NovaOrbState.PROCESSING -> "$assistantName processing command"
        NovaOrbState.SPEAKING -> "$assistantName speaking"
        NovaOrbState.SUCCESS -> "$assistantName command confirmed"
        NovaOrbState.ERROR -> "$assistantName voice error, tap to retry"
        NovaOrbState.DISMISS -> "Dismissing $assistantName"
    }

    val effectiveSize = size * orbScale.coerceIn(0.80f, 1.25f)

    Box(
        modifier = modifier
            .size(effectiveSize)
            .graphicsLayer {
                scaleX = stateScale.value
                scaleY = stateScale.value
                alpha = stateAlpha.value
            }
            .semantics { contentDescription = stateDesc }
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseR = this.size.minDimension * 0.34f
            val intensity = motionConfig.effectiveIntensity
            val outerR = when (orbState) {
                NovaOrbState.STANDBY -> baseR * (1f + if (reducedMotion) 0f else breath * 0.05f * intensity)
                NovaOrbState.SUMMONING -> baseR * 1.12f
                NovaOrbState.LISTENING -> baseR * (1.08f + smoothRms * 0.26f)
                NovaOrbState.PROCESSING -> baseR * 1.04f
                NovaOrbState.SPEAKING -> baseR * (1.06f + if (reducedMotion) 0f else (breath * 0.10f + smoothRms * 0.14f))
                NovaOrbState.SUCCESS -> baseR * 1.12f
                NovaOrbState.ERROR -> baseR * 1.05f
                NovaOrbState.DISMISS -> baseR * 0.85f
            }

            val accent = NovaColors.SignalRed
            val deep = NovaColors.DeepRed
            val glowFactor = glowStrength.coerceIn(0.35f, 1.50f)

            // 1. Controlled bloom / ambient halo
            val baseGlowAlpha = when (orbState) {
                NovaOrbState.LISTENING -> 0.30f + smoothRms * 0.24f
                NovaOrbState.PROCESSING, NovaOrbState.SPEAKING -> 0.26f
                NovaOrbState.SUCCESS -> 0.36f
                NovaOrbState.ERROR -> 0.32f
                NovaOrbState.SUMMONING -> 0.28f
                else -> 0.14f + if (reducedMotion) 0f else breath * 0.07f
            }
            val glowAlpha = (baseGlowAlpha * glowFactor).coerceIn(0.05f, 0.58f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = glowAlpha), deep.copy(alpha = glowAlpha * 0.35f), Color.Transparent),
                    center = center,
                    radius = outerR * 1.62f
                ),
                radius = outerR * 1.62f,
                center = center
            )

            // 2. Outer HUD ring
            if (orbStyle != NovaOrbStyle.MINIMAL_PULSE) {
                drawCircle(
                    color = deep.copy(alpha = if (orbState == NovaOrbState.LISTENING) 0.72f else 0.38f),
                    radius = outerR * 1.24f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // 3. Deep near-black dimensional sphere core with 3D off-center lighting
            val lightCenter = Offset(center.x - outerR * 0.28f, center.y - outerR * 0.28f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (orbStyle == NovaOrbStyle.GLASS) NovaColors.White.copy(alpha = 0.20f) else accent.copy(alpha = 0.18f),
                        if (orbStyle == NovaOrbStyle.GLASS) deep.copy(alpha = 0.42f) else NovaColors.Graphite.copy(alpha = 0.62f),
                        NovaColors.TrueBlack
                    ),
                    center = lightCenter,
                    radius = outerR * 1.25f
                ),
                radius = outerR,
                center = center
            )
            // Subtle bottom-right rim light for spherical depth
            drawArc(
                color = accent.copy(alpha = 0.32f),
                startAngle = 15f,
                sweepAngle = 85f,
                useCenter = false,
                topLeft = Offset(center.x - outerR * 0.92f, center.y - outerR * 0.92f),
                size = Size(outerR * 1.84f, outerR * 1.84f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )

            // Subtle atmospheric particles orbiting the sphere
            if (!reducedMotion && !motionConfig.batteryFriendly) {
                val pCount = 8
                val phase = (spin * PI / 180.0).toFloat() * 0.55f
                for (i in 0 until pCount) {
                    val a = phase + i * (2f * PI.toFloat() / pCount)
                    val dist = outerR * (1.26f + 0.10f * sin(a * 2f + phase))
                    val px = center.x + cos(a) * dist
                    val py = center.y + sin(a) * dist * 0.88f
                    drawCircle(
                        color = if (i % 3 == 0) NovaColors.White.copy(alpha = 0.45f) else accent.copy(alpha = 0.55f),
                        radius = (1.3f + (i % 2) * 0.6f).dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }

            // 4. Style-specific surface & energy geometry
            when (orbStyle) {
                NovaOrbStyle.LIQUID_CORE -> {
                    // Organic liquid wave perimeter when active
                    val phase = (spin * PI / 180.0).toFloat()
                    val deformAmp = when {
                        reducedMotion || motionConfig.batteryFriendly -> 0f
                        orbState == NovaOrbState.LISTENING -> 2.5.dp.toPx() + smoothRms * 7.dp.toPx()
                        orbState == NovaOrbState.SPEAKING -> 2.dp.toPx() + breath * 3.dp.toPx()
                        orbState == NovaOrbState.STANDBY -> 1.dp.toPx()
                        else -> 2.dp.toPx()
                    }
                    val path = Path()
                    val steps = 48
                    for (i in 0..steps) {
                        val a = (i.toFloat() / steps) * (2f * PI.toFloat())
                        val wave = sin(a * 3f + phase) * 0.55f + cos(a * 5f - phase * 1.3f) * 0.45f
                        val r = outerR + wave * deformAmp
                        val x = center.x + cos(a) * r
                        val y = center.y + sin(a) * r
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(
                        path = path,
                        color = accent.copy(alpha = if (orbState == NovaOrbState.STANDBY) 0.72f else 0.95f),
                        style = Stroke(width = if (orbState == NovaOrbState.LISTENING) 2.6.dp.toPx() else 1.8.dp.toPx())
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.22f),
                        radius = outerR * 0.72f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                NovaOrbStyle.PLASMA -> {
                    drawCircle(
                        color = accent,
                        radius = outerR,
                        center = center,
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                    if (!reducedMotion) {
                        val filamentCount = if (motionConfig.batteryFriendly) 4 else 6
                        val phase = (spin * PI / 180.0).toFloat()
                        for (f in 0 until filamentCount) {
                            val angle = phase + f * (2f * PI.toFloat() / filamentCount)
                            val rIn = outerR * 0.48f
                            val rOut = outerR * (0.95f + smoothRms * 0.22f)
                            drawLine(
                                color = if (f % 2 == 0) accent.copy(alpha = 0.78f) else NovaColors.White.copy(alpha = 0.45f),
                                start = Offset(center.x + cos(angle) * rIn, center.y + sin(angle) * rIn),
                                end = Offset(center.x + cos(angle + 0.35f) * rOut, center.y + sin(angle + 0.35f) * rOut),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                NovaOrbStyle.GLASS -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(NovaColors.White.copy(alpha = 0.55f), accent, deep),
                            start = Offset(center.x - outerR, center.y - outerR),
                            end = Offset(center.x + outerR, center.y + outerR)
                        ),
                        radius = outerR,
                        center = center,
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                    // Specular glass highlight arc
                    drawArc(
                        color = NovaColors.White.copy(alpha = 0.42f),
                        startAngle = 210f,
                        sweepAngle = 75f,
                        useCenter = false,
                        topLeft = Offset(center.x - outerR * 0.76f, center.y - outerR * 0.76f),
                        size = Size(outerR * 1.52f, outerR * 1.52f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                NovaOrbStyle.MINIMAL_PULSE -> {
                    drawCircle(
                        color = accent.copy(alpha = if (orbState == NovaOrbState.STANDBY) 0.65f else 0.95f),
                        radius = outerR,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }

            // 5. Orbiting scan/processing arcs
            if (!reducedMotion && orbStyle != NovaOrbStyle.MINIMAL_PULSE) {
                val arcR = outerR + 6.dp.toPx()
                val arcRectTopLeft = Offset(center.x - arcR, center.y - arcR)
                val arcSize = Size(arcR * 2f, arcR * 2f)
                val segCount = when (orbState) {
                    NovaOrbState.PROCESSING -> 4
                    NovaOrbState.STANDBY -> 2
                    else -> 3
                }
                val sweep = if (orbState == NovaOrbState.STANDBY) 30f else 48f
                val angleOffset = when (orbState) {
                    NovaOrbState.STANDBY -> spin * 0.3f
                    NovaOrbState.PROCESSING -> spin * 1.6f
                    else -> spin
                }
                for (seg in 0 until segCount) {
                    drawArc(
                        color = if (seg == 0 && orbState != NovaOrbState.STANDBY) {
                            NovaColors.White.copy(alpha = 0.75f)
                        } else {
                            accent.copy(alpha = if (orbState == NovaOrbState.STANDBY) 0.42f else 0.80f)
                        },
                        startAngle = angleOffset + seg * (360f / segCount),
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcRectTopLeft,
                        size = arcSize,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Square)
                    )
                }
            }

            // 6. RMS reactive radial spikes when actively listening
            if (orbState == NovaOrbState.LISTENING && !reducedMotion && !motionConfig.batteryFriendly) {
                val spikeCount = 16
                for (i in 0 until spikeCount) {
                    val angle = (i.toFloat() / spikeCount) * (2f * PI.toFloat())
                    val spikeLen = (3.dp.toPx() + smoothRms * 12.dp.toPx()) * if (i % 2 == 0) 1f else 0.55f
                    val p1 = Offset(center.x + cos(angle) * outerR, center.y + sin(angle) * outerR)
                    val p2 = Offset(center.x + cos(angle) * (outerR + spikeLen), center.y + sin(angle) * (outerR + spikeLen))
                    drawLine(
                        color = accent.copy(alpha = 0.82f),
                        start = p1,
                        end = p2,
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
            }

            // 7. Transient 3D biometric ring summon burst (active only during summon 0f..0.98f)
            val sr = summonRings.value
            if (!reducedMotion && sr < 0.98f) {
                val converge = sr
                val ringAlpha = (1f - sr) * 0.90f
                val focal = outerR * 3.2f
                val accel = sr * sr * 8.5f
                val ringTilts = listOf(
                    Triple(outerR * (1.42f - 0.38f * converge), 0.95f + accel * 0.6f, 0.45f + accel * 0.4f),
                    Triple(outerR * (1.28f - 0.26f * converge), -0.75f - accel * 0.5f, 1.10f + accel * 0.7f),
                    Triple(outerR * (1.16f - 0.14f * converge), 0.35f + accel * 0.8f, -0.85f + accel * 0.5f)
                )
                ringTilts.forEachIndexed { idx, (r, tx, ty) ->
                    val cosX = cos(tx); val sinX = sin(tx)
                    val cosY = cos(ty); val sinY = sin(ty)
                    val cosZ = cos(accel); val sinZ = sin(accel)
                    var prev: Offset? = null
                    for (s in 0..40) {
                        val theta = (s / 40f) * (2f * PI.toFloat())
                        val x0 = r * cos(theta)
                        val y0 = r * sin(theta)
                        val x1 = x0 * cosZ - y0 * sinZ
                        val y1 = x0 * sinZ + y0 * cosZ
                        val y2 = y1 * cosX
                        val z2 = y1 * sinX
                        val x3 = x1 * cosY + z2 * sinY
                        val z3 = -x1 * sinY + z2 * cosY
                        val sc = focal / (focal - z3)
                        val pt = Offset(center.x + x3 * sc, center.y + y2 * sc)
                        if (prev != null) {
                            drawLine(
                                color = (if (idx == 1) NovaColors.White else accent).copy(alpha = ringAlpha),
                                start = prev!!,
                                end = pt,
                                strokeWidth = 1.8.dp.toPx()
                            )
                        }
                        prev = pt
                    }
                }
            }
        }

        NovaLogo(
            size = effectiveSize * 0.36f,
            animateEntrance = false,
            logoState = when (orbState) {
                NovaOrbState.ERROR -> NovaLogoState.GLITCH
                NovaOrbState.LISTENING, NovaOrbState.PROCESSING, NovaOrbState.SUMMONING -> NovaLogoState.SYNCING
                else -> NovaLogoState.STABLE_IDLE
            }
        )
    }
}
