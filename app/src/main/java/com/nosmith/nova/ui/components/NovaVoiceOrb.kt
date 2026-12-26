package com.nosmith.nova.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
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
 * NOVA Orb V2: Genuine 3D Glass / Liquid-Metal Dimensional Sphere.
 * - Perfectly balanced spherical silhouette with zero permanent outer ring cage.
 * - Multi-layered internal curved glass/caustic depth, luminous crimson core,
 *   Fresnel rim lighting, and crisp top-left specular highlights.
 * - Driven by real microphone RMS, speech/processing states, and active theme tokens.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NovaVoiceOrb(
    orbState: NovaOrbState,
    rmsLevel: Float,
    assistantName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp,
    orbStyle: NovaOrbStyle = NovaOrbStyle.LIQUID_CORE,
    orbScale: Float = 1.0f,
    glowStrength: Float = 1.0f,
    playSummonRingsOnMount: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val motionConfig = rememberNovaMotionConfig()
    val reducedMotion = motionConfig.reducedMotion
    val infinite = rememberInfiniteTransition(label = "nova_orb_v2")

    // Slow continuous internal energy drift
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(motionConfig.scaleDuration(9000), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_drift"
    )
    // Subtle idle breathing (0..1)
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(motionConfig.scaleDuration(2800), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )
    // Real microphone RMS smoothing (attack/release)
    val smoothRms by animateFloatAsState(
        targetValue = if (orbState == NovaOrbState.LISTENING || orbState == NovaOrbState.SPEAKING) {
            rmsLevel.coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = NovaMotion.snappySpring(),
        label = "orb_rms"
    )

    val stateScale = remember { Animatable(1f) }
    val stateAlpha = remember { Animatable(1f) }
    val summonRings = remember { Animatable(if (playSummonRingsOnMount && !reducedMotion) 0f else 1f) }

    LaunchedEffect(playSummonRingsOnMount, reducedMotion) {
        if (playSummonRingsOnMount && !reducedMotion) {
            summonRings.snapTo(0f)
            summonRings.animateTo(1f, tween(motionConfig.scaleDuration(680), easing = FastOutSlowInEasing))
        } else {
            summonRings.snapTo(1f)
        }
    }

    LaunchedEffect(orbState, reducedMotion) {
        when (orbState) {
            NovaOrbState.SUMMONING -> {
                stateScale.snapTo(if (reducedMotion) 0.94f else 0.35f)
                stateAlpha.snapTo(0.2f)
                stateAlpha.animateTo(1f, tween(motionConfig.scaleDuration(180)))
                stateScale.animateTo(1f, NovaMotion.snappySpring())
                if (!reducedMotion) {
                    summonRings.snapTo(0f)
                    summonRings.animateTo(1f, tween(motionConfig.scaleDuration(680), easing = FastOutSlowInEasing))
                }
            }
            NovaOrbState.SUCCESS -> {
                stateScale.animateTo(if (reducedMotion) 1.02f else 1.09f, tween(motionConfig.scaleDuration(130)))
                stateScale.animateTo(1f, NovaMotion.snappySpring())
            }
            NovaOrbState.DISMISS -> {
                stateScale.animateTo(0.50f, tween(motionConfig.scaleDuration(170)))
                stateAlpha.animateTo(0f, tween(motionConfig.scaleDuration(150)))
            }
            else -> {
                if (stateAlpha.value < 0.99f) stateAlpha.animateTo(1f, tween(140))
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
        val accent = NovaColors.SignalRed
        val deep = NovaColors.DeepRed
        val white = NovaColors.White

        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseR = this.size.minDimension * 0.40f
            val intensity = motionConfig.effectiveIntensity
            val breathDelta = if (reducedMotion) 0f else (breath - 0.5f) * 0.025f * intensity
            val radius = when (orbState) {
                NovaOrbState.LISTENING -> baseR * (1.03f + smoothRms * 0.14f)
                NovaOrbState.SPEAKING -> baseR * (1.02f + (if (reducedMotion) 0f else breath * 0.05f) + smoothRms * 0.10f)
                NovaOrbState.PROCESSING -> baseR * 0.98f
                NovaOrbState.SUCCESS -> baseR * 1.06f
                NovaOrbState.ERROR -> baseR * 1.01f
                else -> baseR * (1f + breathDelta)
            }

            // Transient intro-only 3D collapse rings (drawn ONLY while summonRings < 0.96f)
            val sr = summonRings.value
            if (!reducedMotion && sr < 0.96f) {
                drawTransientSummonRings(
                    center = center,
                    sphereR = radius,
                    progress = sr,
                    accent = accent,
                    white = white
                )
            }

            // Core 3D dimensional sphere
            val sphereReveal = if (sr < 0.96f) (sr * 1.15f).coerceIn(0.15f, 1f) else 1f
            drawDimensionalSphere(
                center = center,
                radius = radius * sphereReveal,
                orbState = orbState,
                orbStyle = orbStyle,
                rms = smoothRms,
                drift = if (reducedMotion) 0f else drift,
                breath = if (reducedMotion) 0.5f else breath,
                glowStrength = glowStrength,
                batteryFriendly = motionConfig.batteryFriendly,
                accent = accent,
                deep = deep,
                white = white
            )
        }
    }
}

/**
 * Renders the genuine 3D glass / liquid-metal sphere with internal curved layers,
 * luminous crimson core, Fresnel rim lighting, and crisp specular highlights.
 * Shared by both the live Orb and the final reveal phase of the startup intro.
 */
internal fun DrawScope.drawDimensionalSphere(
    center: Offset,
    radius: Float,
    orbState: NovaOrbState,
    orbStyle: NovaOrbStyle,
    rms: Float,
    drift: Float,
    breath: Float,
    glowStrength: Float,
    batteryFriendly: Boolean,
    accent: Color,
    deep: Color,
    white: Color
) {
    if (radius <= 2f) return
    val glowFactor = glowStrength.coerceIn(0.35f, 1.50f)

    // 1. Restrained atmospheric ambient bloom behind the sphere
    val ambientAlpha = when (orbState) {
        NovaOrbState.LISTENING -> 0.28f + rms * 0.22f
        NovaOrbState.SPEAKING -> 0.24f + breath * 0.08f
        NovaOrbState.PROCESSING -> 0.22f
        NovaOrbState.SUCCESS -> 0.34f
        NovaOrbState.ERROR -> 0.30f
        else -> 0.14f + breath * 0.05f
    } * glowFactor
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = ambientAlpha.coerceIn(0.04f, 0.45f)),
                deep.copy(alpha = (ambientAlpha * 0.45f).coerceIn(0.02f, 0.22f)),
                Color.Transparent
            ),
            center = center,
            radius = radius * 1.48f
        ),
        radius = radius * 1.48f,
        center = center
    )

    // Clip all internal volume layers strictly inside the spherical silhouette
    val spherePath = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = center.x - radius,
                top = center.y - radius,
                right = center.x + radius,
                bottom = center.y + radius
            )
        )
    }

    clipPath(spherePath) {
        // 2. Deep 3D spherical base shading (near-black + deep crimson curvature)
        val lightOrigin = Offset(center.x - radius * 0.36f, center.y - radius * 0.38f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1A070B),
                    Color(0xFF0A0305),
                    Color(0xFF020203)
                ),
                center = lightOrigin,
                radius = radius * 1.45f
            ),
            radius = radius,
            center = center
        )

        // 3. Curved internal translucent depth layers (liquid-metal / optical glass)
        val rotSpeed = if (orbState == NovaOrbState.PROCESSING) drift * 2.2f else drift
        val layerAmp = when (orbState) {
            NovaOrbState.LISTENING -> 0.14f + rms * 0.18f
            NovaOrbState.SPEAKING -> 0.12f + breath * 0.08f
            NovaOrbState.PROCESSING -> 0.16f
            else -> 0.08f
        }

        // Layer A: Deep crimson internal crescent wave
        rotate(degrees = (rotSpeed * 180f / PI.toFloat()) * 0.35f, pivot = center) {
            val offsetA = Offset(
                center.x + cos(rotSpeed) * radius * layerAmp,
                center.y + sin(rotSpeed * 0.7f) * radius * layerAmp
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        deep.copy(alpha = if (orbStyle == NovaOrbStyle.MINIMAL_PULSE) 0.30f else 0.62f),
                        accent.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = offsetA,
                    radius = radius * 0.92f
                ),
                radius = radius * 0.92f,
                center = offsetA
            )
        }

        // Layer B: Secondary opposing liquid-glass ribbon inside the sphere
        if (orbStyle != NovaOrbStyle.MINIMAL_PULSE) {
            val offsetB = Offset(
                center.x - sin(rotSpeed * 0.9f) * radius * (layerAmp + 0.08f),
                center.y + cos(rotSpeed * 1.1f) * radius * (layerAmp + 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = (0.34f + rms * 0.24f) * if (orbStyle == NovaOrbStyle.PLASMA) 1.25f else 1f),
                        deep.copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = offsetB,
                    radius = radius * 0.72f
                ),
                radius = radius * 0.72f,
                center = offsetB
            )
        }

        // 4. Luminous Crimson Energy Core (deep inside the sphere)
        val coreOffset = Offset(
            center.x + cos(rotSpeed * 1.4f) * radius * (if (orbState == NovaOrbState.PROCESSING) 0.12f else 0.04f),
            center.y + sin(rotSpeed * 1.2f) * radius * (if (orbState == NovaOrbState.PROCESSING) 0.12f else 0.04f)
        )
        val coreRadius = radius * when (orbState) {
            NovaOrbState.LISTENING -> 0.44f + rms * 0.26f
            NovaOrbState.SPEAKING -> 0.42f + breath * 0.12f + rms * 0.16f
            NovaOrbState.PROCESSING -> 0.36f
            NovaOrbState.SUCCESS -> 0.56f
            NovaOrbState.ERROR -> 0.48f
            else -> 0.34f + breath * 0.05f
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    white.copy(alpha = if (orbState == NovaOrbState.LISTENING || orbState == NovaOrbState.SUCCESS) 0.75f else 0.38f),
                    accent.copy(alpha = 0.92f),
                    deep.copy(alpha = 0.55f),
                    Color.Transparent
                ),
                center = coreOffset,
                radius = coreRadius
            ),
            radius = coreRadius,
            center = coreOffset
        )

        // 5. Fine internal atmospheric particles (sparingly, inside the glass sphere only)
        if (!batteryFriendly && orbStyle != NovaOrbStyle.MINIMAL_PULSE) {
            val particleCount = 10
            for (i in 0 until particleCount) {
                val seed = i * 1.91f
                val angle = drift * (0.4f + (i % 3) * 0.18f) + seed
                val dist = radius * (0.24f + ((i * 37) % 52) / 100f)
                val px = center.x + cos(angle) * dist
                val py = center.y + sin(angle * 1.15f) * dist * 0.85f
                drawCircle(
                    color = if (i % 4 == 0) white.copy(alpha = 0.38f) else accent.copy(alpha = 0.45f),
                    radius = (0.9f + (i % 2) * 0.5f).dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }

        // 6. Fresnel rim shading (darkens mid-outer glass and illuminates the curved rim)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.68f to Color.Transparent,
                    0.88f to deep.copy(alpha = 0.42f),
                    0.96f to accent.copy(alpha = 0.58f),
                    1.0f to white.copy(alpha = 0.28f)
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )

        // 7. Controlled top-left glass specular highlight & bottom-right bounce rim
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(white.copy(alpha = 0.52f), Color.Transparent),
                start = Offset(center.x - radius * 0.8f, center.y - radius * 0.8f),
                end = Offset(center.x, center.y)
            ),
            startAngle = 198f,
            sweepAngle = 74f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.86f, center.y - radius * 0.86f),
            size = Size(radius * 1.72f, radius * 1.72f),
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = accent.copy(alpha = 0.40f),
            startAngle = 18f,
            sweepAngle = 68f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.90f, center.y - radius * 0.90f),
            size = Size(radius * 1.80f, radius * 1.80f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawTransientSummonRings(
    center: Offset,
    sphereR: Float,
    progress: Float,
    accent: Color,
    white: Color
) {
    val ringAlpha = (1f - progress) * 0.88f
    val focal = sphereR * 3.4f
    val accel = progress * progress * 8.5f
    val ringTilts = listOf(
        Triple(sphereR * (1.46f - 0.52f * progress), 0.95f + accel * 0.6f, 0.45f + accel * 0.4f),
        Triple(sphereR * (1.32f - 0.40f * progress), -0.75f - accel * 0.5f, 1.10f + accel * 0.7f),
        Triple(sphereR * (1.20f - 0.28f * progress), 0.35f + accel * 0.8f, -0.85f + accel * 0.5f)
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
                    color = (if (idx == 1) white else accent).copy(alpha = ringAlpha),
                    start = prev!!,
                    end = pt,
                    strokeWidth = 1.6.dp.toPx()
                )
            }
            prev = pt
        }
    }
}
