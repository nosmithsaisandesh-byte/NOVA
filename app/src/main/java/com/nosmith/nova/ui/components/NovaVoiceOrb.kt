package com.nosmith.nova.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import kotlinx.coroutines.delay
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
    val blinkOpen = remember { Animatable(1f) }
    var saccadeX by remember { mutableFloatStateOf(0f) }
    var saccadeY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(orbState, reducedMotion) {
        if (reducedMotion || orbState == NovaOrbState.DISMISS) {
            blinkOpen.snapTo(if (orbState == NovaOrbState.DISMISS) 0.08f else 1f)
            return@LaunchedEffect
        }
        blinkOpen.snapTo(1f)
        while (true) {
            delay((2400L..4400L).random())
            blinkOpen.animateTo(0.05f, tween(125, easing = FastOutSlowInEasing))
            blinkOpen.animateTo(1f, tween(165, easing = FastOutSlowInEasing))
            // Occasional natural double-blink
            if ((0..3).random() == 0) {
                delay(110L)
                blinkOpen.animateTo(0.06f, tween(110, easing = FastOutSlowInEasing))
                blinkOpen.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
            }
        }
    }

    LaunchedEffect(orbState, reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        var step = 0
        while (true) {
            when (orbState) {
                NovaOrbState.PROCESSING -> {
                    val targets = listOf(-0.55f to -0.20f, 0.55f to -0.20f, -0.35f to -0.10f, 0.35f to -0.15f)
                    val (tx, ty) = targets[step % targets.size]
                    saccadeX = tx
                    saccadeY = ty
                    step++
                    delay(520L)
                }
                NovaOrbState.STANDBY -> {
                    val targets = listOf(
                        0f to 0f,
                        -0.42f to -0.12f,
                        -0.38f to -0.14f,
                        0.46f to -0.08f,
                        0f to 0.06f,
                        0.28f to -0.22f,
                        -0.24f to 0.14f,
                        0f to 0f
                    )
                    val (tx, ty) = targets[step % targets.size]
                    saccadeX = tx
                    saccadeY = ty
                    step++
                    delay((1100L..1950L).random())
                }
                NovaOrbState.LISTENING -> {
                    saccadeX = (rmsLevel * 0.08f) * kotlin.math.sin(step * 1.4f)
                    saccadeY = -0.06f
                    step++
                    delay(260L)
                }
                else -> {
                    saccadeX = 0f
                    saccadeY = 0f
                    delay(450L)
                }
            }
        }
    }

    val smoothGazeX by animateFloatAsState(
        targetValue = saccadeX,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 190f),
        label = "orb_gaze_x"
    )
    val smoothGazeY by animateFloatAsState(
        targetValue = saccadeY,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 190f),
        label = "orb_gaze_y"
    )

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
                white = white,
                blinkOpen = blinkOpen.value,
                gazeX = smoothGazeX,
                gazeY = smoothGazeY
            )
        }
    }
}

/**
 * Renders the genuine 3D glass / liquid-metal sphere with internal curved layers,
 * luminous crimson core, two embedded cylindrical robotic eyes, Fresnel rim lighting,
 * and crisp specular highlights.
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
    white: Color,
    blinkOpen: Float = 1f,
    gazeX: Float = 0f,
    gazeY: Float = 0f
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
        // 2. Silky Siri-style fluid gradient sphere base (deep obsidian -> rich crimson)
        val lightOrigin = Offset(center.x - radius * 0.30f, center.y - radius * 0.34f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF3E0A16),
                    0.48f to Color(0xFF1D040A),
                    0.82f to Color(0xFF0A0204),
                    1.0f to Color(0xFF030102)
                ),
                center = lightOrigin,
                radius = radius * 1.38f
            ),
            radius = radius,
            center = center
        )

        // 3. Smooth flowing Siri-like internal fluid gradient lobes
        val rotSpeed = if (orbState == NovaOrbState.PROCESSING) drift * 2.0f else drift
        val layerAmp = when (orbState) {
            NovaOrbState.LISTENING -> 0.20f + rms * 0.18f
            NovaOrbState.SPEAKING -> 0.18f + breath * 0.08f
            NovaOrbState.PROCESSING -> 0.22f
            else -> 0.14f
        }

        // Fluid gradient lobe 1 (vibrant Signal Red flowing wave)
        val lobeA = Offset(
            center.x + cos(rotSpeed) * radius * layerAmp,
            center.y + sin(rotSpeed * 0.8f) * radius * layerAmp
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to accent.copy(alpha = if (orbStyle == NovaOrbStyle.MINIMAL_PULSE) 0.45f else 0.72f),
                    0.52f to deep.copy(alpha = 0.42f),
                    1.0f to Color.Transparent
                ),
                center = lobeA,
                radius = radius * 0.98f
            ),
            radius = radius * 0.98f,
            center = lobeA
        )

        // Fluid gradient lobe 2 (opposing warm rose-crimson Siri wave)
        val lobeB = Offset(
            center.x - sin(rotSpeed * 0.85f) * radius * (layerAmp + 0.06f),
            center.y + cos(rotSpeed * 1.05f) * radius * (layerAmp + 0.06f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFFF5E73).copy(alpha = 0.46f + rms * 0.22f),
                    0.45f to accent.copy(alpha = 0.34f),
                    1.0f to Color.Transparent
                ),
                center = lobeB,
                radius = radius * 0.84f
            ),
            radius = radius * 0.84f,
            center = lobeB
        )

        // Fluid gradient lobe 3 (deep velvet crimson anchor)
        val lobeC = Offset(
            center.x + sin(rotSpeed * 0.65f + 2.1f) * radius * 0.22f,
            center.y - cos(rotSpeed * 0.75f + 1.4f) * radius * 0.22f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    deep.copy(alpha = 0.68f),
                    Color(0xFF3A0410).copy(alpha = 0.35f),
                    Color.Transparent
                ),
                center = lobeC,
                radius = radius * 0.88f
            ),
            radius = radius * 0.88f,
            center = lobeC
        )

        // 4. Soft central Siri energy bloom
        val coreOffset = Offset(
            center.x + cos(rotSpeed * 1.2f) * radius * 0.05f,
            center.y + sin(rotSpeed * 1.1f) * radius * 0.05f
        )
        val coreRadius = radius * when (orbState) {
            NovaOrbState.LISTENING -> 0.68f + rms * 0.20f
            NovaOrbState.SPEAKING -> 0.64f + breath * 0.10f + rms * 0.14f
            NovaOrbState.PROCESSING -> 0.60f
            NovaOrbState.SUCCESS -> 0.74f
            else -> 0.56f + breath * 0.05f
        }
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFFF6B7D).copy(alpha = if (orbState == NovaOrbState.LISTENING) 0.48f else 0.26f),
                    0.45f to accent.copy(alpha = 0.35f),
                    1.0f to Color.Transparent
                ),
                center = coreOffset,
                radius = coreRadius
            ),
            radius = coreRadius,
            center = coreOffset
        )

        // 5. Two crisp WHITE cylindrical robotic eyes embedded INSIDE the Siri gradient sphere
        drawEmbeddedOrbEyes(
            center = center,
            sphereRadius = radius,
            orbState = orbState,
            rms = rms,
            drift = drift,
            breath = breath,
            blinkOpen = blinkOpen,
            gazeX = gazeX,
            gazeY = gazeY,
            accent = accent,
            deep = deep,
            white = white
        )

        // 6. Smooth glass Fresnel rim & soft top-left specular sheen
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.66f to Color.Transparent,
                    0.88f to deep.copy(alpha = 0.36f),
                    0.96f to accent.copy(alpha = 0.48f),
                    1.0f to white.copy(alpha = 0.24f)
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )

        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(white.copy(alpha = 0.46f), Color.Transparent),
                start = Offset(center.x - radius * 0.8f, center.y - radius * 0.8f),
                end = Offset(center.x, center.y)
            ),
            startAngle = 198f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.86f, center.y - radius * 0.86f),
            size = Size(radius * 1.72f, radius * 1.72f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawEmbeddedOrbEyes(
    center: Offset,
    sphereRadius: Float,
    orbState: NovaOrbState,
    rms: Float,
    drift: Float,
    breath: Float,
    blinkOpen: Float,
    gazeX: Float,
    gazeY: Float,
    accent: Color,
    deep: Color,
    white: Color
) {
    val baseCylW = sphereRadius * 0.165f
    val baseCylH = sphereRadius * 0.355f
    val eyeSpacing = sphereRadius * 0.245f
    val effectiveOpen = if (orbState == NovaOrbState.DISMISS) 0.08f else blinkOpen.coerceIn(0.06f, 1f)

    val stateWidthScale = when (orbState) {
        NovaOrbState.LISTENING -> 1.08f + rms * 0.08f
        NovaOrbState.SPEAKING -> 1.04f + rms * 0.06f
        NovaOrbState.ERROR -> 0.94f
        else -> 1f
    }
    val stateHeightScale = when (orbState) {
        NovaOrbState.LISTENING -> 1.08f + rms * 0.12f
        NovaOrbState.SPEAKING -> 1.02f + breath * 0.04f + 0.06f * sin(drift * 4f)
        NovaOrbState.ERROR -> 0.72f
        else -> 1f
    }

    val lookShiftX = gazeX * sphereRadius * 0.155f
    val lookShiftY = gazeY * sphereRadius * 0.105f

    listOf(-1f, 1f).forEach { sideSign ->
        // Subtle 3D spherical parallax: the eye on the far side of the gaze foreshortens slightly
        val parallaxScale = (1f - sideSign * gazeX * 0.10f).coerceIn(0.86f, 1.12f)
        val eyeCenter = Offset(
            center.x + sideSign * eyeSpacing + lookShiftX,
            center.y - sphereRadius * 0.01f + lookShiftY
        )

        val cylW = baseCylW * stateWidthScale * parallaxScale
        val cylH = (baseCylH * stateHeightScale * effectiveOpen).coerceAtLeast(cylW * 0.26f)
        val corner = androidx.compose.ui.geometry.CornerRadius(cylW / 2f, cylW / 2f)
        val topLeft = Offset(eyeCenter.x - cylW / 2f, eyeCenter.y - cylH / 2f)
        val rectSize = Size(cylW, cylH)

        // Soft luminous white outer glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                center = eyeCenter,
                radius = cylH * 0.95f
            ),
            radius = cylH * 0.95f,
            center = eyeCenter
        )

        when (orbState) {
            NovaOrbState.SUCCESS -> {
                // Cheerful curved white eyes
                drawArc(
                    color = Color.White,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(eyeCenter.x - cylW * 0.85f, eyeCenter.y - cylW * 0.55f),
                    size = Size(cylW * 1.70f, cylW * 1.35f),
                    style = Stroke(width = cylW * 0.42f, cap = StrokeCap.Round)
                )
            }
            else -> {
                // Crisp WHITE 3D cylindrical capsule eye with subtle cylindrical shading
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFE4E7EF),
                            Color(0xFFFFFFFF),
                            Color(0xFFF4F6FA),
                            Color(0xFFD8DCE6)
                        ),
                        startX = topLeft.x,
                        endX = topLeft.x + cylW
                    ),
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = corner
                )
                // Subtle top highlight inside the white cylinder for depth
                if (effectiveOpen > 0.35f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.55f),
                        topLeft = Offset(topLeft.x + cylW * 0.22f, topLeft.y + cylH * 0.08f),
                        size = Size(cylW * 0.26f, cylH * 0.24f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cylW * 0.13f, cylW * 0.13f)
                    )
                }
            }
        }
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
