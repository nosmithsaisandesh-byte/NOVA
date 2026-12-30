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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nosmith.nova.domain.model.NovaBlinkCadence
import com.nosmith.nova.domain.model.NovaEyeShape
import com.nosmith.nova.domain.model.NovaOrbStyle
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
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
    orbStyle: NovaOrbStyle = NovaOrbStyle.CLASSIC,
    orbScale: Float = 1.0f,
    glowStrength: Float = 1.0f,
    eyeShape: NovaEyeShape = NovaEyeShape.CYLINDER,
    blinkCadence: NovaBlinkCadence = NovaBlinkCadence.NATURAL,
    partialText: String = "",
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
    val blinkOpenLeft = remember { Animatable(1f) }
    val blinkOpenRight = remember { Animatable(1f) }
    var saccadeX by remember { mutableFloatStateOf(0f) }
    var saccadeY by remember { mutableFloatStateOf(0f) }
    var isTouching by remember { mutableStateOf(false) }
    var touchGazeX by remember { mutableFloatStateOf(0f) }
    var touchGazeY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(orbState, reducedMotion, blinkCadence) {
        if (reducedMotion || orbState == NovaOrbState.DISMISS) {
            val target = if (orbState == NovaOrbState.DISMISS) 0.08f else 1f
            blinkOpenLeft.snapTo(target)
            blinkOpenRight.snapTo(target)
            return@LaunchedEffect
        }
        val baseOpen = when (orbState) {
            NovaOrbState.PROCESSING -> 0.72f
            NovaOrbState.LISTENING -> 1.08f
            else -> 1f
        }
        blinkOpenLeft.snapTo(baseOpen)
        blinkOpenRight.snapTo(baseOpen)

        suspend fun blinkTogether(closeTo: Float, closeMs: Int, openMs: Int) {
            coroutineScope {
                launch { blinkOpenLeft.animateTo(closeTo, tween(closeMs, easing = FastOutSlowInEasing)) }
                launch { blinkOpenRight.animateTo(closeTo, tween(closeMs, easing = FastOutSlowInEasing)) }
            }
            coroutineScope {
                launch { blinkOpenLeft.animateTo(baseOpen, tween(openMs, easing = FastOutSlowInEasing)) }
                launch { blinkOpenRight.animateTo(baseOpen, tween(openMs, easing = FastOutSlowInEasing)) }
            }
        }

        // Guaranteed synchronized both-eyes blink shortly after entering STANDBY/LISTENING
        delay(450L)
        blinkTogether(0.05f, 105, 145)

        val cadMult = blinkCadence.multiplier
        while (true) {
            val minWait = ((when (orbState) {
                NovaOrbState.LISTENING -> 1200L
                NovaOrbState.PROCESSING -> 1800L
                else -> 2100L
            }) * cadMult).toLong().coerceAtLeast(700L)
            val maxWait = ((when (orbState) {
                NovaOrbState.LISTENING -> 2300L
                NovaOrbState.PROCESSING -> 3200L
                else -> 4200L
            }) * cadMult).toLong().coerceAtLeast(minWait + 400L)
            delay((minWait..maxWait).random())
            val style = (0..9).random()
            when {
                // Asymmetric wink occasionally in STANDBY
                style == 0 && orbState == NovaOrbState.STANDBY -> {
                    blinkOpenLeft.animateTo(0.05f, tween(110, easing = FastOutSlowInEasing))
                    delay(45L)
                    blinkOpenLeft.animateTo(baseOpen, tween(175, easing = FastOutSlowInEasing))
                }
                // Half-blink / curious squint (both eyes together)
                style == 1 -> {
                    blinkTogether(0.45f, 140, 160)
                }
                // Slow relaxed blink (both eyes together)
                style == 2 -> {
                    blinkTogether(0.04f, 190, 235)
                }
                // Double blink (both eyes together)
                style in 3..4 -> {
                    blinkTogether(0.05f, 85, 115)
                    delay(85L)
                    blinkTogether(0.05f, 90, 135)
                }
                // Quick attentive blink (both eyes together)
                else -> {
                    blinkTogether(0.05f, 95, 140)
                }
            }
        }
    }

    LaunchedEffect(orbState, reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        var step = 0
        while (true) {
            when (orbState) {
                NovaOrbState.PROCESSING -> {
                    val targets = listOf(-0.62f to -0.24f, 0.62f to -0.24f, -0.35f to 0.14f, 0.42f to -0.18f)
                    val (tx, ty) = targets[step % targets.size]
                    saccadeX = tx
                    saccadeY = ty
                    step++
                    delay(480L)
                }
                NovaOrbState.STANDBY -> {
                    val targets = listOf(
                        0f to 0f,
                        -0.55f to -0.15f,
                        0.58f to -0.10f,
                        -0.30f to 0.22f,
                        0.34f to -0.28f,
                        0f to -0.16f,
                        -0.46f to 0.10f,
                        0f to 0f
                    )
                    val (tx, ty) = targets[step % targets.size]
                    saccadeX = tx
                    saccadeY = ty
                    step++
                    delay((900L..1750L).random())
                }
                NovaOrbState.LISTENING -> {
                    saccadeX = (rmsLevel * 0.14f) * kotlin.math.sin(step * 1.3f)
                    saccadeY = -0.08f + (rmsLevel * 0.06f) * kotlin.math.cos(step * 0.9f)
                    step++
                    delay(240L)
                }
                NovaOrbState.SPEAKING -> {
                    saccadeX = kotlin.math.sin(step * 1.1f) * 0.16f
                    saccadeY = kotlin.math.cos(step * 0.8f) * 0.08f
                    step++
                    delay(340L)
                }
                else -> {
                    saccadeX = 0f
                    saccadeY = 0f
                    delay(420L)
                }
            }
        }
    }

    val smoothGazeX by animateFloatAsState(
        targetValue = if (isTouching) touchGazeX else saccadeX,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 210f),
        label = "orb_gaze_x"
    )
    val smoothGazeY by animateFloatAsState(
        targetValue = if (isTouching) touchGazeY else saccadeY,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 210f),
        label = "orb_gaze_y"
    )
    val touchPressScale by animateFloatAsState(
        targetValue = if (isTouching) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "orb_touch_scale"
    )

    // Track gaze & blink velocity for genuine directional motion blur
    var prevGazeX by remember { mutableFloatStateOf(0f) }
    var prevGazeY by remember { mutableFloatStateOf(0f) }
    var prevBlinkAvg by remember { mutableFloatStateOf(1f) }
    val gazeVelX = (smoothGazeX - prevGazeX).coerceIn(-0.30f, 0.30f)
    val gazeVelY = (smoothGazeY - prevGazeY).coerceIn(-0.30f, 0.30f)
    val blinkAvg = (blinkOpenLeft.value + blinkOpenRight.value) * 0.5f
    val blinkVel = (blinkAvg - prevBlinkAvg).coerceIn(-0.45f, 0.45f)
    LaunchedEffect(smoothGazeX, smoothGazeY, blinkAvg) {
        prevGazeX = smoothGazeX
        prevGazeY = smoothGazeY
        prevBlinkAvg = blinkAvg
    }

    // Per-word kinetic reaction when speaking
    val wordPulse = remember { Animatable(0f) }
    val smileMorph = remember { Animatable(0f) }
    val successBurst = remember { Animatable(0f) }
    val glitchPulse = remember { Animatable(0f) }
    val wordCount = remember(partialText) {
        partialText.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }
    LaunchedEffect(wordCount, orbState) {
        if (!reducedMotion && (orbState == NovaOrbState.LISTENING || orbState == NovaOrbState.SPEAKING) && wordCount > 0) {
            wordPulse.snapTo(1f)
            wordPulse.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        }
    }

    LaunchedEffect(playSummonRingsOnMount, reducedMotion) {
        if (playSummonRingsOnMount && !reducedMotion && orbState != NovaOrbState.SUMMONING) {
            summonRings.snapTo(0f)
            summonRings.animateTo(
                1f,
                tween(motionConfig.scaleDuration(820), easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
            )
        } else if (!playSummonRingsOnMount && orbState != NovaOrbState.SUMMONING) {
            summonRings.snapTo(1f)
        }
    }

    LaunchedEffect(orbState, reducedMotion) {
        if (!reducedMotion && (orbState == NovaOrbState.PROCESSING || orbState == NovaOrbState.ERROR || orbState == NovaOrbState.SUCCESS)) {
            glitchPulse.snapTo(1f)
            glitchPulse.animateTo(0f, tween(160, easing = FastOutSlowInEasing))
        } else {
            glitchPulse.snapTo(0f)
        }
        when (orbState) {
            NovaOrbState.SUMMONING -> {
                smileMorph.snapTo(0f)
                if (reducedMotion) {
                    stateScale.snapTo(1f)
                    stateAlpha.snapTo(1f)
                    summonRings.snapTo(1f)
                } else {
                    stateScale.snapTo(0.62f)
                    stateAlpha.snapTo(0.15f)
                    summonRings.snapTo(0f)
                    coroutineScope {
                        launch { stateAlpha.animateTo(1f, tween(motionConfig.scaleDuration(240), easing = FastOutSlowInEasing)) }
                        launch { stateScale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 200f)) }
                        launch {
                            summonRings.animateTo(
                                1f,
                                tween(
                                    motionConfig.scaleDuration(820),
                                    easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                                )
                            )
                        }
                    }
                }
            }
            NovaOrbState.SUCCESS -> {
                smileMorph.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 240f))
                if (!reducedMotion) {
                    successBurst.snapTo(0f)
                    successBurst.animateTo(1f, tween(motionConfig.scaleDuration(620), easing = FastOutSlowInEasing))
                }
                stateScale.animateTo(if (reducedMotion) 1.02f else 1.09f, tween(motionConfig.scaleDuration(130)))
                stateScale.animateTo(1f, NovaMotion.snappySpring())
            }
            NovaOrbState.DISMISS -> {
                smileMorph.animateTo(0f, tween(120))
                stateScale.animateTo(0.50f, tween(motionConfig.scaleDuration(170)))
                stateAlpha.animateTo(0f, tween(motionConfig.scaleDuration(150)))
            }
            else -> {
                smileMorph.animateTo(0f, tween(200))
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

    val animatedOrbScale by animateFloatAsState(
        targetValue = orbScale.coerceIn(0.65f, 1.45f),
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 220f),
        label = "orb_user_scale"
    )
    val effectiveSize = size * animatedOrbScale

    Box(
        modifier = modifier
            .size(effectiveSize)
            .graphicsLayer {
                scaleX = stateScale.value * touchPressScale
                scaleY = stateScale.value * touchPressScale
                alpha = stateAlpha.value
                rotationY = if (isTouching) touchGazeX * 12f else 0f
                rotationX = if (isTouching) -touchGazeY * 12f else 0f
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val active = event.changes.firstOrNull { it.pressed }
                        if (active != null) {
                            isTouching = true
                            val cx = this@awaitEachGesture.size.width / 2f
                            val cy = this@awaitEachGesture.size.height / 2f
                            touchGazeX = ((active.position.x - cx) / cx.coerceAtLeast(1f)).coerceIn(-0.85f, 0.85f)
                            touchGazeY = ((active.position.y - cy) / cy.coerceAtLeast(1f)).coerceIn(-0.85f, 0.85f)
                        } else {
                            isTouching = false
                            break
                        }
                    }
                }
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
                NovaOrbState.LISTENING -> baseR * (1.03f + smoothRms * 0.14f + wordPulse.value * 0.06f)
                NovaOrbState.SPEAKING -> baseR * (1.02f + (if (reducedMotion) 0f else breath * 0.05f) + smoothRms * 0.10f + wordPulse.value * 0.05f)
                NovaOrbState.PROCESSING -> baseR * 0.98f
                NovaOrbState.SUCCESS -> baseR * 1.07f
                NovaOrbState.ERROR -> baseR * 1.01f
                else -> baseR * (1f + breathDelta)
            }

            // ThinkingOrb-inspired gravitational starting animation + touch gravity satellites
            val sr = summonRings.value
            if (!reducedMotion && (sr < 0.98f || isTouching)) {
                drawThinkingOrbGravitySummon(
                    center = center,
                    sphereR = radius,
                    progress = sr,
                    gravityX = if (isTouching) touchGazeX else 0f,
                    gravityY = if (isTouching) touchGazeY else 0f,
                    isTouching = isTouching,
                    drift = drift,
                    accent = accent,
                    accentGlow = NovaColors.AccentGlow,
                    white = white
                )
            }

            // Core 3D dimensional sphere matching reference
            val sphereReveal = if (sr < 0.96f) (0.20f + 0.80f * sr).coerceIn(0.20f, 1f) else 1f
            val wakeEyeScale = if (sr < 0.96f) (sr * 1.15f).coerceIn(0.08f, 1f) else 1f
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
                blinkOpenLeft = blinkOpenLeft.value * wakeEyeScale,
                blinkOpenRight = blinkOpenRight.value * wakeEyeScale,
                gazeX = smoothGazeX,
                gazeY = smoothGazeY,
                gazeVelX = if (reducedMotion) 0f else gazeVelX,
                gazeVelY = if (reducedMotion) 0f else gazeVelY,
                blinkVel = if (reducedMotion) 0f else blinkVel,
                wordPulse = wordPulse.value,
                smileMorph = smileMorph.value,
                successBurst = successBurst.value,
                glitchPulse = glitchPulse.value,
                eyeShape = eyeShape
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
    blinkOpenLeft: Float = 1f,
    blinkOpenRight: Float = 1f,
    gazeX: Float = 0f,
    gazeY: Float = 0f,
    gazeVelX: Float = 0f,
    gazeVelY: Float = 0f,
    blinkVel: Float = 0f,
    wordPulse: Float = 0f,
    smileMorph: Float = 0f,
    successBurst: Float = 0f,
    glitchPulse: Float = 0f,
    eyeShape: NovaEyeShape = NovaEyeShape.CYLINDER
) {
    if (radius <= 2f) return
    val glowFactor = glowStrength.coerceIn(0.35f, 1.50f)

    // 0. Soft floor reflection / glow pool beneath the sphere (matching reference)
    val floorAlpha = (0.26f + rms * 0.22f + wordPulse * 0.14f) * glowFactor
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = floorAlpha.coerceIn(0.06f, 0.50f)),
                deep.copy(alpha = (floorAlpha * 0.45f).coerceIn(0.03f, 0.26f)),
                Color.Transparent
            ),
            center = Offset(center.x, center.y + radius * 1.18f),
            radius = radius * 1.05f
        ),
        topLeft = Offset(center.x - radius * 0.95f, center.y + radius * 0.92f),
        size = Size(radius * 1.90f, radius * 0.52f)
    )

    // 1. Voice-distorted concentric circles + ambient aura
    if (orbState == NovaOrbState.LISTENING || orbState == NovaOrbState.SPEAKING || wordPulse > 0.04f) {
        val ringBoost = (rms * 0.95f + wordPulse * 0.65f).coerceIn(0.18f, 1.5f)
        val distortAmp = (0.035f + rms * 0.13f + wordPulse * 0.11f).coerceIn(0.03f, 0.26f)
        val segments = 64
        for (idx in 0 until 3) {
            val phase = ((drift / (2f * PI.toFloat())) + idx * 0.333f) % 1f
            val baseRingR = radius * (1.06f + phase * (0.42f + ringBoost * 0.24f))
            val ringAlpha = (1f - phase) * (0.38f * ringBoost) * glowFactor
            val ringPath = Path()
            for (s in 0..segments) {
                val a = (s.toFloat() / segments) * (2f * PI.toFloat())
                val wave = sin(a * 4f + drift * (2.6f + idx * 0.6f)) * 0.58f +
                    cos(a * 7f - drift * 3.4f) * 0.42f
                val r = baseRingR * (1f + wave * distortAmp * (0.55f + phase * 0.45f))
                val px = center.x + cos(a) * r
                val py = center.y + sin(a) * r
                if (s == 0) ringPath.moveTo(px, py) else ringPath.lineTo(px, py)
            }
            ringPath.close()
            drawPath(
                path = ringPath,
                color = if (idx == 0 && wordPulse > 0.2f) white.copy(alpha = ringAlpha) else accent.copy(alpha = ringAlpha),
                style = Stroke(width = (1.6f * (1f - phase) + 0.7f).dp.toPx())
            )
        }
    }

    val ambientAlpha = when (orbState) {
        NovaOrbState.LISTENING -> 0.28f + rms * 0.24f + wordPulse * 0.14f
        NovaOrbState.SPEAKING -> 0.24f + breath * 0.08f + wordPulse * 0.12f
        NovaOrbState.PROCESSING -> 0.22f
        NovaOrbState.SUCCESS -> 0.36f
        NovaOrbState.ERROR -> 0.30f
        else -> 0.14f + breath * 0.05f
    } * glowFactor
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = ambientAlpha.coerceIn(0.04f, 0.48f)),
                deep.copy(alpha = (ambientAlpha * 0.45f).coerceIn(0.02f, 0.22f)),
                Color.Transparent
            ),
            center = center,
            radius = radius * 1.46f
        ),
        radius = radius * 1.46f,
        center = center
    )

    // Layer 3: Glowing Low-Poly Circular Structure around the orb (skip in MINIMAL)
    if (orbStyle != NovaOrbStyle.MINIMAL) {
        drawLowPolyCircularStructure(
            center = center,
            radius = radius,
            orbState = orbState,
            rms = rms,
            drift = drift,
            wordPulse = wordPulse,
            accent = accent,
            accentGlow = NovaColors.AccentGlow,
            white = white
        )
    }

    // Layer 4: Square Pixel Particle Field + Success Pixel Burst
    if (!batteryFriendly && orbStyle != NovaOrbStyle.MINIMAL) {
        drawPixelParticleField(
            center = center,
            radius = radius,
            orbState = orbState,
            rms = rms,
            drift = drift,
            successBurst = successBurst,
            accent = accent,
            accentGlow = NovaColors.AccentGlow,
            white = white
        )
    }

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

    val accentMid = NovaColors.GradientMid
    val accentEnd = NovaColors.GradientEnd
    val accentSecondary = NovaColors.AccentSecondary
    val accentGlow = NovaColors.AccentGlow

    clipPath(spherePath) {
        if (orbStyle == NovaOrbStyle.CYBERPUNK) {
            // 16-bit pixelated grid forming a glowing circle (zero black borders)
            drawCyberpunkPixelGridCircle(
                center = center,
                radius = radius,
                drift = drift,
                rms = rms,
                wordPulse = wordPulse,
                accent = accent,
                accentMid = accentMid,
                accentSecondary = accentSecondary,
                accentGlow = accentGlow,
                deep = deep,
                white = white
            )
        } else {
        // 2. Theme-consistent luminous Siri-style sphere base (ZERO hardcoded red, ZERO black)
        val lightOrigin = Offset(center.x - radius * 0.28f, center.y - radius * 0.30f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to accent,
                    0.46f to accentMid,
                    0.82f to deep,
                    1.0f to accentEnd
                ),
                center = lightOrigin,
                radius = radius * 1.35f
            ),
            radius = radius,
            center = center
        )

        val rotSpeed = if (orbState == NovaOrbState.PROCESSING) drift * 2.1f else drift
        val layerAmp = when (orbState) {
            NovaOrbState.LISTENING -> 0.22f + rms * 0.18f + wordPulse * 0.08f
            NovaOrbState.SPEAKING -> 0.19f + breath * 0.08f + wordPulse * 0.06f
            NovaOrbState.PROCESSING -> 0.24f
            else -> 0.15f
        }
        val styleBoost = when (orbStyle) {
            NovaOrbStyle.CLASSIC -> 1.0f
            NovaOrbStyle.CYBERPUNK -> 1.05f
            NovaOrbStyle.ORGANIC -> 1.24f
            NovaOrbStyle.HOLOGRAPHIC -> 0.92f
            NovaOrbStyle.MINIMAL -> 0.56f
        }

        // Lobe 1: Left-center radiant theme cloud
        val lobeA = Offset(
            center.x - radius * 0.24f + cos(rotSpeed) * radius * layerAmp * 0.65f,
            center.y + radius * 0.04f + sin(rotSpeed * 0.8f) * radius * layerAmp * 0.65f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to accent.copy(alpha = (0.76f * styleBoost).coerceIn(0.22f, 0.92f)),
                    0.48f to deep.copy(alpha = 0.48f),
                    1.0f to Color.Transparent
                ),
                center = lobeA,
                radius = radius * 0.82f
            ),
            radius = radius * 0.82f,
            center = lobeA
        )

        // Lobe 2: Lower-left luminous theme glow
        val lobeB = Offset(
            center.x - radius * 0.06f - sin(rotSpeed * 0.85f) * radius * layerAmp * 0.7f,
            center.y + radius * 0.24f + cos(rotSpeed * 1.05f) * radius * layerAmp * 0.6f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to accentSecondary.copy(alpha = ((0.54f + rms * 0.24f + wordPulse * 0.18f) * styleBoost).coerceIn(0.18f, 0.85f)),
                    0.45f to accent.copy(alpha = 0.36f),
                    1.0f to Color.Transparent
                ),
                center = lobeB,
                radius = radius * 0.72f
            ),
            radius = radius * 0.72f,
            center = lobeB
        )

        // Lobe 3: Right-side rich theme cloud (omitted in MINIMAL)
        if (orbStyle != NovaOrbStyle.MINIMAL) {
            val lobeC = Offset(
                center.x + radius * 0.26f + sin(rotSpeed * 0.65f + 2.1f) * radius * 0.14f,
                center.y - radius * 0.14f - cos(rotSpeed * 0.75f + 1.4f) * radius * 0.14f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentMid.copy(alpha = (0.58f * styleBoost).coerceAtMost(0.84f)),
                        deep.copy(alpha = 0.30f),
                        Color.Transparent
                    ),
                    center = lobeC,
                    radius = radius * 0.68f
                ),
                radius = radius * 0.68f,
                center = lobeC
            )
        }

        // Google-inspired 4-lobed fluid morphing loading geometry during PROCESSING
        if (orbState == NovaOrbState.PROCESSING) {
            val morphPath = Path()
            val morphPts = 64
            val morphR = radius * (0.64f + breath * 0.10f)
            for (i in 0..morphPts) {
                val a = (i.toFloat() / morphPts) * (2f * PI.toFloat())
                val petal = 0.78f + 0.22f * cos(4f * a + drift * 3.2f)
                val r = morphR * petal
                val px = center.x + cos(a) * r
                val py = center.y + sin(a) * r
                if (i == 0) morphPath.moveTo(px, py) else morphPath.lineTo(px, py)
            }
            morphPath.close()
            drawPath(
                path = morphPath,
                brush = Brush.radialGradient(
                    colors = listOf(accentGlow.copy(alpha = 0.42f), accent.copy(alpha = 0.18f), Color.Transparent),
                    center = center,
                    radius = morphR * 1.15f
                )
            )
            drawPath(
                path = morphPath,
                color = white.copy(alpha = 0.36f),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        // Appearance Preset Overlays (Cyberpunk / Organic / Holographic)
        when (orbStyle) {
            NovaOrbStyle.CYBERPUNK -> {
                // Technical HUD brackets & tick reticles inside the orb
                drawArc(
                    color = white.copy(alpha = 0.34f),
                    startAngle = -35f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius * 0.80f, center.y - radius * 0.80f),
                    size = Size(radius * 1.60f, radius * 1.60f),
                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Square)
                )
                drawArc(
                    color = white.copy(alpha = 0.34f),
                    startAngle = 145f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius * 0.80f, center.y - radius * 0.80f),
                    size = Size(radius * 1.60f, radius * 1.60f),
                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Square)
                )
            }
            NovaOrbStyle.HOLOGRAPHIC -> {
                // Translucent dimensional layered rings
                drawCircle(
                    color = accentGlow.copy(alpha = 0.28f),
                    radius = radius * (0.72f + breath * 0.04f),
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = white.copy(alpha = 0.22f),
                    radius = radius * (0.54f - breath * 0.03f),
                    center = center,
                    style = Stroke(width = 1.0.dp.toPx())
                )
            }
            NovaOrbStyle.ORGANIC -> {
                // Extra soft bioluminescent organic wave
                val orgPath = Path()
                val pts = 48
                for (i in 0..pts) {
                    val a = (i.toFloat() / pts) * (2f * PI.toFloat())
                    val r = radius * (0.70f + 0.09f * sin(a * 3f + drift * 2f))
                    val px = center.x + cos(a) * r
                    val py = center.y + sin(a) * r
                    if (i == 0) orgPath.moveTo(px, py) else orgPath.lineTo(px, py)
                }
                orgPath.close()
                drawPath(path = orgPath, color = accentGlow.copy(alpha = 0.18f))
            }
            else -> Unit
        }

        // 4. Soft central energy bloom (pops per word!)
        val coreOffset = Offset(
            center.x + cos(rotSpeed * 1.2f) * radius * 0.04f,
            center.y + sin(rotSpeed * 1.1f) * radius * 0.04f
        )
        val coreRadius = radius * when (orbState) {
            NovaOrbState.LISTENING -> 0.64f + rms * 0.22f + wordPulse * 0.12f
            NovaOrbState.SPEAKING -> 0.60f + breath * 0.10f + wordPulse * 0.10f
            NovaOrbState.PROCESSING -> 0.56f
            NovaOrbState.SUCCESS -> 0.76f
            else -> 0.50f + breath * 0.05f
        }
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to accentGlow.copy(alpha = (0.32f + rms * 0.22f + wordPulse * 0.22f).coerceAtMost(0.68f)),
                    0.48f to accent.copy(alpha = 0.28f),
                    1.0f to Color.Transparent
                ),
                center = coreOffset,
                radius = coreRadius
            ),
            radius = coreRadius,
            center = coreOffset
        )

        // Layer 5: Radial Halftone Dot Texture for holographic depth (skip in MINIMAL)
        if (!batteryFriendly && orbStyle != NovaOrbStyle.MINIMAL) {
            drawHalftoneLayer(
                center = center,
                radius = radius,
                rms = rms,
                orbState = orbState,
                white = white
            )
        }

        // Layer 6: Subtle Holographic Scanlines inside the orb
        if (orbStyle == NovaOrbStyle.HOLOGRAPHIC || orbState == NovaOrbState.PROCESSING) {
            drawHolographicScanlines(
                center = center,
                radius = radius,
                drift = drift,
                white = white
            )
        }
        } // end non-CYBERPUNK vs CYBERPUNK 16-bit grid

        // Layer 2: Two crisp WHITE cylindrical robotic eyes with directional motion blur & happy smile
        val faceBounceY = -radius * 0.06f * smileMorph
        val glitchShiftX = if (glitchPulse > 0.05f) sin(drift * 40f) * radius * 0.045f * glitchPulse else 0f
        drawEmbeddedOrbEyes(
            center = Offset(center.x + glitchShiftX, center.y + faceBounceY),
            sphereRadius = radius,
            orbState = orbState,
            rms = rms,
            drift = drift,
            breath = breath,
            blinkOpenLeft = blinkOpenLeft,
            blinkOpenRight = blinkOpenRight,
            gazeX = gazeX,
            gazeY = gazeY,
            gazeVelX = gazeVelX,
            gazeVelY = gazeVelY,
            blinkVel = blinkVel,
            smileMorph = smileMorph,
            wordPulse = wordPulse,
            eyeShape = eyeShape,
            accent = accent,
            deep = deep,
            white = white
        )

        // Layer 7: Brief controlled horizontal glitch slice on state transitions
        if (glitchPulse > 0.08f) {
            val sliceY = center.y + sin(drift * 18f) * radius * 0.35f
            drawRect(
                color = white.copy(alpha = 0.22f * glitchPulse),
                topLeft = Offset(center.x - radius, sliceY),
                size = Size(radius * 2f, 2.5.dp.toPx())
            )
        }

        // CachyOS-inspired minimalist audio-input dots during LISTENING
        if (orbState == NovaOrbState.LISTENING) {
            val dotCount = 5
            val spacing = radius * 0.14f
            val dotY = center.y + radius * 0.46f
            for (d in 0 until dotCount) {
                val distFromCenter = kotlin.math.abs(d - 2)
                val barLevel = ((rms * 1.4f + wordPulse * 0.5f) - distFromCenter * 0.22f).coerceIn(0.12f, 1f)
                val dx = center.x + (d - 2) * spacing
                val dotR = radius * (0.024f + barLevel * 0.024f)
                drawCircle(
                    color = white.copy(alpha = (0.45f + barLevel * 0.55f).coerceIn(0.3f, 1f)),
                    radius = dotR,
                    center = Offset(dx, dotY)
                )
            }
        }

        // 6. Luminous theme glass rim highlight
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.72f to Color.Transparent,
                    0.90f to accent.copy(alpha = 0.22f),
                    0.98f to white.copy(alpha = 0.28f),
                    1.0f to Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )

        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(white.copy(alpha = 0.36f), Color.Transparent),
                start = Offset(center.x - radius * 0.78f, center.y - radius * 0.78f),
                end = Offset(center.x, center.y)
            ),
            startAngle = 202f,
            sweepAngle = 68f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.90f, center.y - radius * 0.90f),
            size = Size(radius * 1.80f, radius * 1.80f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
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
    blinkOpenLeft: Float,
    blinkOpenRight: Float,
    gazeX: Float,
    gazeY: Float,
    gazeVelX: Float,
    gazeVelY: Float,
    blinkVel: Float,
    smileMorph: Float,
    wordPulse: Float,
    eyeShape: NovaEyeShape,
    accent: Color,
    deep: Color,
    white: Color
) {
    // HUGE expressive character eyes shaped by active NovaEyeShape
    val baseCylW = sphereRadius * when (eyeShape) {
        NovaEyeShape.ROUND -> 0.255f
        NovaEyeShape.CYBER_SLIT -> 0.240f
        NovaEyeShape.CYLINDER -> 0.205f
    }
    val baseCylH = sphereRadius * when (eyeShape) {
        NovaEyeShape.ROUND -> 0.275f
        NovaEyeShape.CYBER_SLIT -> 0.145f
        NovaEyeShape.CYLINDER -> 0.440f
    }
    val eyeSpacing = sphereRadius * 0.265f

    val stateWidthScale = when (orbState) {
        NovaOrbState.LISTENING -> 1.08f + rms * 0.08f + wordPulse * 0.08f
        NovaOrbState.SPEAKING -> 1.05f + rms * 0.06f + wordPulse * 0.06f
        NovaOrbState.PROCESSING -> 1.06f
        NovaOrbState.ERROR -> 0.94f
        else -> 1f
    }
    val stateHeightScale = when (orbState) {
        NovaOrbState.LISTENING -> 1.08f + rms * 0.14f + wordPulse * 0.10f
        NovaOrbState.SPEAKING -> 1.02f + breath * 0.05f + 0.07f * sin(drift * 4f)
        NovaOrbState.PROCESSING -> 0.76f
        NovaOrbState.ERROR -> 0.70f
        else -> 1f
    }

    val lookShiftX = gazeX * sphereRadius * 0.165f
    val lookShiftY = gazeY * sphereRadius * 0.115f
    val speed = kotlin.math.hypot(gazeVelX, gazeVelY)
    val blinkSpeed = kotlin.math.abs(blinkVel)

    listOf(-1f, 1f).forEach { sideSign ->
        val eyeBlink = if (sideSign < 0) blinkOpenLeft else blinkOpenRight
        val effectiveOpen = if (orbState == NovaOrbState.DISMISS) 0.08f else eyeBlink.coerceIn(0.06f, 1.12f)
        val parallaxScale = (1f - sideSign * gazeX * 0.10f).coerceIn(0.86f, 1.12f)
        val eyeCenter = Offset(
            center.x + sideSign * eyeSpacing + lookShiftX,
            center.y - sphereRadius * 0.02f + lookShiftY
        )

        val cylW = baseCylW * stateWidthScale * parallaxScale
        val cylH = (baseCylH * stateHeightScale * effectiveOpen).coerceAtLeast(cylW * 0.24f)
        val corner = androidx.compose.ui.geometry.CornerRadius(cylW / 2f, cylW / 2f)
        val topLeft = Offset(eyeCenter.x - cylW / 2f, eyeCenter.y - cylH / 2f)
        val rectSize = Size(cylW, cylH)

        // Soft luminous white outer glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.36f + wordPulse * 0.20f), Color.Transparent),
                center = eyeCenter,
                radius = cylH * 1.02f
            ),
            radius = cylH * 1.02f,
            center = eyeCenter
        )

        if (smileMorph > 0.20f || orbState == NovaOrbState.SUCCESS) {
            // Smooth morph into FILLED happy 2D curved semi-circle smiling eyes
            val m = smileMorph.coerceIn(0.25f, 1f)
            val archW = cylW * (1.85f + 0.30f * m)
            val archH = cylW * (1.55f * m)
            val archPath = Path().apply {
                moveTo(eyeCenter.x - archW * 0.5f, eyeCenter.y + archH * 0.28f)
                cubicTo(
                    eyeCenter.x - archW * 0.26f, eyeCenter.y - archH * 0.68f,
                    eyeCenter.x + archW * 0.26f, eyeCenter.y - archH * 0.68f,
                    eyeCenter.x + archW * 0.5f, eyeCenter.y + archH * 0.28f
                )
                cubicTo(
                    eyeCenter.x + archW * 0.24f, eyeCenter.y + archH * 0.08f,
                    eyeCenter.x - archW * 0.24f, eyeCenter.y + archH * 0.08f,
                    eyeCenter.x - archW * 0.5f, eyeCenter.y + archH * 0.28f
                )
                close()
            }
            drawPath(
                path = archPath,
                color = Color.White
            )
        } else {
            // Genuine 5-sample directional motion blur on fast gaze saccades OR rapid blinks
            if (speed > 0.004f || blinkSpeed > 0.03f) {
                val trailSpan = sphereRadius * 0.28f
                for (k in 5 downTo 1) {
                    val trailOffset = Offset(
                        -gazeVelX * trailSpan * k * 0.85f,
                        -gazeVelY * trailSpan * k * 0.85f
                    )
                    val trailH = (cylH * (1f + blinkSpeed * k * 0.35f)).coerceAtMost(baseCylH * 1.15f)
                    val trailTopLeft = Offset(
                        topLeft.x + trailOffset.x,
                        eyeCenter.y + trailOffset.y - trailH / 2f
                    )
                    val trailAlpha = (0.28f - k * 0.048f).coerceIn(0.02f, 0.26f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = trailAlpha),
                        topLeft = trailTopLeft,
                        size = Size(cylW, trailH),
                        cornerRadius = corner
                    )
                }
            }

                // Crisp WHITE 3D cylindrical capsule eye
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFEAECEF),
                            Color(0xFFFFFFFF),
                            Color(0xFFF6F7FA),
                            Color(0xFFDEE2EA)
                        ),
                        startX = topLeft.x,
                        endX = topLeft.x + cylW
                    ),
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = corner
                )
                if (effectiveOpen > 0.35f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.60f),
                        topLeft = Offset(topLeft.x + cylW * 0.22f, topLeft.y + cylH * 0.08f),
                        size = Size(cylW * 0.26f, cylH * 0.24f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cylW * 0.13f, cylW * 0.13f)
                    )
                }
            }
        }
    }

private fun DrawScope.drawCyberpunkPixelGridCircle(
    center: Offset,
    radius: Float,
    drift: Float,
    rms: Float,
    wordPulse: Float,
    accent: Color,
    accentMid: Color,
    accentSecondary: Color,
    accentGlow: Color,
    deep: Color,
    white: Color
) {
    val gridN = 18
    val step = (radius * 2f) / gridN
    val gap = 1.4.dp.toPx()
    val cellSize = (step - gap).coerceAtLeast(2f)
    val startX = center.x - radius
    val startY = center.y - radius

    for (gy in 0 until gridN) {
        for (gx in 0 until gridN) {
            val cx = startX + (gx + 0.5f) * step
            val cy = startY + (gy + 0.5f) * step
            val dx = cx - center.x
            val dy = cy - center.y
            val dist = kotlin.math.hypot(dx, dy)
            if (dist <= radius * 0.98f) {
                val normDist = (dist / radius).coerceIn(0f, 1f)
                val wave = 0.5f + 0.5f * sin(gx * 0.55f + drift * 2.4f + cos(gy * 0.55f - drift * 1.8f))
                val energy = (1f - normDist * 0.55f + wave * 0.25f + rms * 0.25f + wordPulse * 0.20f).coerceIn(0f, 1.3f)
                val pixelCol = when {
                    dx < -radius * 0.28f && dy < -radius * 0.28f && energy > 0.92f -> white.copy(alpha = 0.72f)
                    energy > 0.96f -> accentGlow
                    energy > 0.76f -> accentSecondary
                    energy > 0.56f -> accent
                    energy > 0.36f -> accentMid
                    else -> deep
                }
                drawRect(
                    color = pixelCol.copy(alpha = (0.78f + wave * 0.22f).coerceIn(0.68f, 1f)),
                    topLeft = Offset(cx - cellSize / 2f, cy - cellSize / 2f),
                    size = Size(cellSize, cellSize)
                )
            }
        }
    }
}

private fun DrawScope.drawLowPolyCircularStructure(
    center: Offset,
    radius: Float,
    orbState: NovaOrbState,
    rms: Float,
    drift: Float,
    wordPulse: Float,
    accent: Color,
    accentGlow: Color,
    white: Color
) {
    val vertexCount = 14
    val baseR = radius * (1.13f + rms * 0.08f + wordPulse * 0.05f)
    val rotSpeed = when (orbState) {
        NovaOrbState.PROCESSING -> drift * 1.4f
        NovaOrbState.LISTENING -> drift * 0.7f
        else -> drift * 0.35f
    }
    val jitterAmp = when (orbState) {
        NovaOrbState.LISTENING -> 0.045f + rms * 0.055f
        NovaOrbState.PROCESSING -> 0.055f
        else -> 0.022f
    }

    val vertices = ArrayList<Offset>(vertexCount)
    for (i in 0 until vertexCount) {
        val a = (i.toFloat() / vertexCount) * (2f * PI.toFloat()) + rotSpeed
        val irreg = 1f + sin(i * 2.3f + drift * 2f) * jitterAmp
        val r = baseR * irreg
        vertices.add(Offset(center.x + cos(a) * r, center.y + sin(a) * r))
    }

    val edgeAlpha = when (orbState) {
        NovaOrbState.LISTENING -> 0.55f + rms * 0.30f
        NovaOrbState.PROCESSING -> 0.62f
        NovaOrbState.SUCCESS -> 0.78f
        else -> 0.28f
    }
    val polyPath = Path().apply {
        vertices.forEachIndexed { idx, pt ->
            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
        }
        close()
    }
    drawPath(
        path = polyPath,
        color = accent.copy(alpha = edgeAlpha.coerceIn(0.18f, 0.85f)),
        style = Stroke(width = 1.25.dp.toPx())
    )

    // Individual illuminated polygon vertex nodes & pixel clusters
    vertices.forEachIndexed { idx, pt ->
        val pulse = 0.5f + 0.5f * sin(drift * 3.5f + idx * 1.3f)
        val nodeAlpha = (0.25f + pulse * 0.55f) * edgeAlpha * 1.25f
        val nodeSize = (2.2f + pulse * 1.8f).dp.toPx()
        drawRect(
            color = if (idx % 3 == 0) white.copy(alpha = nodeAlpha.coerceIn(0.15f, 0.90f)) else accentGlow.copy(alpha = nodeAlpha.coerceIn(0.15f, 0.85f)),
            topLeft = Offset(pt.x - nodeSize / 2f, pt.y - nodeSize / 2f),
            size = Size(nodeSize, nodeSize)
        )
    }
}

private fun DrawScope.drawPixelParticleField(
    center: Offset,
    radius: Float,
    orbState: NovaOrbState,
    rms: Float,
    drift: Float,
    successBurst: Float,
    accent: Color,
    accentGlow: Color,
    white: Color
) {
    val count = 16
    for (i in 0 until count) {
        val baseAngle = (i.toFloat() / count) * (2f * PI.toFloat()) + drift * (0.45f + (i % 3) * 0.22f)
        val burstOffset = if (orbState == NovaOrbState.SUCCESS && successBurst < 0.99f) {
            radius * 0.55f * successBurst
        } else {
            0f
        }
        val dist = radius * (1.06f + ((i * 29) % 24) / 100f + rms * 0.14f) + burstOffset
        val px = center.x + cos(baseAngle) * dist
        val py = center.y + sin(baseAngle) * dist
        val flicker = 0.45f + 0.55f * sin(drift * 4f + i * 1.7f)
        val alpha = when (orbState) {
            NovaOrbState.SUCCESS -> (1f - successBurst * 0.7f) * flicker * 0.85f
            NovaOrbState.LISTENING -> (0.45f + rms * 0.50f) * flicker
            NovaOrbState.PROCESSING -> 0.65f * flicker
            else -> 0.28f * flicker
        }.coerceIn(0.08f, 0.90f)
        val pxSize = (2.0f + (i % 3) * 1.1f).dp.toPx()
        val col = if (i % 4 == 0) white else if (i % 2 == 0) accentGlow else accent
        // Soft pixel bloom + crisp core square
        drawRect(
            color = col.copy(alpha = alpha * 0.35f),
            topLeft = Offset(px - pxSize, py - pxSize),
            size = Size(pxSize * 2f, pxSize * 2f)
        )
        drawRect(
            color = col.copy(alpha = alpha),
            topLeft = Offset(px - pxSize / 2f, py - pxSize / 2f),
            size = Size(pxSize, pxSize)
        )
    }
}

private fun DrawScope.drawHalftoneLayer(
    center: Offset,
    radius: Float,
    rms: Float,
    orbState: NovaOrbState,
    white: Color
) {
    val step = radius * 0.15f
    val maxDist = radius * 0.94f
    val baseAlpha = if (orbState == NovaOrbState.LISTENING) 0.14f + rms * 0.10f else 0.10f
    var y = -maxDist
    while (y <= maxDist) {
        var x = -maxDist
        while (x <= maxDist) {
            val d = kotlin.math.hypot(x, y)
            // Concentrate halftone shading toward the lower-right / outer crescent for 3D depth
            val bias = ((x + y) / (maxDist * 1.6f)).coerceIn(-0.4f, 1f)
            if (d in (radius * 0.42f)..maxDist && bias > 0.05f) {
                val dotR = (0.7f + bias * 1.3f).dp.toPx()
                drawCircle(
                    color = white.copy(alpha = (baseAlpha * bias).coerceIn(0.02f, 0.20f)),
                    radius = dotR,
                    center = Offset(center.x + x, center.y + y)
                )
            }
            x += step
        }
        y += step
    }
}

private fun DrawScope.drawHolographicScanlines(
    center: Offset,
    radius: Float,
    drift: Float,
    white: Color
) {
    val gap = 4.5.dp.toPx()
    val shift = (drift * 8f) % gap
    var y = center.y - radius + shift
    while (y < center.y + radius) {
        drawLine(
            color = white.copy(alpha = 0.055f),
            start = Offset(center.x - radius, y),
            end = Offset(center.x + radius, y),
            strokeWidth = 0.8.dp.toPx()
        )
        y += gap
    }
}

private fun DrawScope.drawThinkingOrbGravitySummon(
    center: Offset,
    sphereR: Float,
    progress: Float,
    gravityX: Float,
    gravityY: Float,
    isTouching: Boolean,
    drift: Float,
    accent: Color,
    accentGlow: Color,
    white: Color
) {
    val satCount = 8
    val inv = (1f - progress).coerceIn(0f, 1f)
    val baseAlpha = if (isTouching) 0.78f else (inv * 0.95f).coerceIn(0f, 0.95f)
    val gWell = Offset(
        center.x + gravityX * sphereR * 1.35f,
        center.y + gravityY * sphereR * 1.35f
    )

    for (i in 0 until satCount) {
        val orbitMul = 1f + (i % 3) * 0.24f
        val startAngle = (i.toFloat() / satCount) * (2f * PI.toFloat())
        // Keplerian acceleration as satellites spiral inward
        val keplerAngle = startAngle + progress * progress * (5.2f + i * 0.45f) + drift * 0.8f
        val r = if (isTouching) {
            sphereR * (1.18f + (i % 3) * 0.14f)
        } else {
            sphereR * (0.92f + inv * inv * 1.55f * orbitMul)
        }
        val rawPt = Offset(center.x + cos(keplerAngle) * r, center.y + sin(keplerAngle) * r)
        // Gravitational pull toward pointer/touch
        val pull = if (isTouching) 0.28f else 0f
        val pt = Offset(
            rawPt.x + (gWell.x - rawPt.x) * pull,
            rawPt.y + (gWell.y - rawPt.y) * pull
        )

        // Velocity trail behind each orbiting gravity node
        for (t in 3 downTo 1) {
            val trailAngle = keplerAngle - t * (0.14f + progress * 0.18f)
            val trailR = r + t * sphereR * 0.04f * inv
            val trPt = Offset(center.x + cos(trailAngle) * trailR, center.y + sin(trailAngle) * trailR)
            drawCircle(
                color = (if (i % 2 == 0) accentGlow else accent).copy(alpha = baseAlpha * (0.28f - t * 0.07f)),
                radius = (2.6f - t * 0.4f).dp.toPx(),
                center = trPt
            )
        }

        // Core gravity satellite
        val satR = (3.2f + (i % 2) * 1.2f).dp.toPx()
        drawCircle(
            color = (if (i % 3 == 0) white else accentGlow).copy(alpha = baseAlpha),
            radius = satR,
            center = pt
        )
    }
}
