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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberNovaMotionConfig
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class NovaEyeExpression {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    SUCCESS,
    ERROR,
    SLEEPING
}

/**
 * NOVA 2.0 Signature Companion Face:
 * Two large rounded cylindrical robotic eyes housed in a dark gunmetal visor casing
 * with deep optical lens chambers, expressive glowing pupils, natural blinking,
 * independent micro-saccades, gaze tracking, and 7 state-driven expressions.
 */
@Composable
fun NovaCharacterEyes(
    expression: NovaEyeExpression,
    rmsLevel: Float = 0f,
    gazeTarget: Offset = Offset.Zero,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    width: Dp = 188.dp,
    height: Dp = 84.dp
) {
    val motionConfig = rememberNovaMotionConfig()
    val reducedMotion = motionConfig.reducedMotion
    val infinite = rememberInfiniteTransition(label = "nova_eyes")

    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(motionConfig.scaleDuration(2800), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eye_breath"
    )

    val scanPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(motionConfig.scaleDuration(2200), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eye_scan"
    )

    val blinkOpen = remember { Animatable(1f) }
    var saccadeX by remember { mutableFloatStateOf(0f) }
    var saccadeY by remember { mutableFloatStateOf(0f) }
    var touchGaze by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(expression, reducedMotion) {
        if (reducedMotion || expression == NovaEyeExpression.SLEEPING) {
            blinkOpen.snapTo(if (expression == NovaEyeExpression.SLEEPING) 0.08f else 1f)
            return@LaunchedEffect
        }
        blinkOpen.snapTo(1f)
        while (true) {
            val waitMs = (2800L..5200L).random()
            delay(waitMs)
            blinkOpen.animateTo(0.06f, tween(70))
            blinkOpen.animateTo(1f, tween(110))
        }
    }

    LaunchedEffect(expression, reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        while (true) {
            when (expression) {
                NovaEyeExpression.THINKING -> {
                    saccadeX = listOf(-0.45f, 0.45f, -0.25f, 0.35f).random()
                    saccadeY = -0.25f
                    delay(520L)
                }
                NovaEyeExpression.IDLE -> {
                    saccadeX = listOf(-0.18f, 0f, 0.18f, 0f).random()
                    saccadeY = listOf(-0.10f, 0f, 0.08f).random()
                    delay(1900L)
                }
                else -> {
                    saccadeX = 0f
                    saccadeY = 0f
                    delay(600L)
                }
            }
        }
    }

    val smoothGazeX by animateFloatAsState(
        targetValue = (gazeTarget.x + touchGaze.x + saccadeX).coerceIn(-0.65f, 0.65f),
        animationSpec = NovaMotion.snappySpring(),
        label = "gaze_x"
    )
    val smoothGazeY by animateFloatAsState(
        targetValue = (gazeTarget.y + touchGaze.y + saccadeY).coerceIn(-0.55f, 0.55f),
        animationSpec = NovaMotion.snappySpring(),
        label = "gaze_y"
    )
    val smoothRms by animateFloatAsState(
        targetValue = if (expression == NovaEyeExpression.LISTENING || expression == NovaEyeExpression.SPEAKING) {
            rmsLevel.coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = NovaMotion.snappySpring(),
        label = "eye_rms"
    )

    val accent = NovaColors.SignalRed
    val deep = NovaColors.DeepRed
    val cyan = NovaColors.TechnicalCyan
    val blue = NovaColors.ElectricBlue
    val gunmetal = NovaColors.Gunmetal
    val white = NovaColors.White

    val stateLabel = when (expression) {
        NovaEyeExpression.IDLE -> "NOVA idle"
        NovaEyeExpression.LISTENING -> "NOVA listening"
        NovaEyeExpression.THINKING -> "NOVA thinking"
        NovaEyeExpression.SPEAKING -> "NOVA speaking"
        NovaEyeExpression.SUCCESS -> "NOVA happy"
        NovaEyeExpression.ERROR -> "NOVA concerned"
        NovaEyeExpression.SLEEPING -> "NOVA sleeping"
    }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .semantics { contentDescription = stateLabel }
            .pointerInput(onTap) {
                detectTapGestures { offset ->
                    val nx = ((offset.x / size.width) - 0.5f) * 1.1f
                    val ny = ((offset.y / size.height) - 0.5f) * 1.1f
                    touchGaze = Offset(nx, ny)
                    onTap?.invoke()
                }
            }
            .then(
                if (onTap != null) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onTap
                ) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Sleek dark gunmetal mechanical visor casing
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(gunmetal, Color(0xFF0B0D11), Color(0xFF050507))
                ),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(h * 0.28f, h * 0.28f)
            )
            // Casing rim light (crimson + subtle cyan HUD accent)
            val rimColor = when (expression) {
                NovaEyeExpression.LISTENING -> cyan.copy(alpha = 0.72f)
                NovaEyeExpression.THINKING -> blue.copy(alpha = 0.75f)
                NovaEyeExpression.SLEEPING -> NovaColors.BorderDim
                else -> accent.copy(alpha = 0.58f)
            }
            drawRoundRect(
                color = rimColor,
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(w - 2.dp.toPx(), h - 2.dp.toPx()),
                cornerRadius = CornerRadius(h * 0.27f, h * 0.27f),
                style = Stroke(width = 1.4.dp.toPx())
            )

            // 2. Two BIG rounded cylindrical robotic eyes
            val eyeRadius = (h * 0.36f).coerceAtMost(w * 0.20f)
            val leftCenter = Offset(w * 0.31f, h * 0.50f)
            val rightCenter = Offset(w * 0.69f, h * 0.50f)

            val openFactor = if (expression == NovaEyeExpression.SLEEPING) 0.10f else blinkOpen.value

            listOf(leftCenter to -1f, rightCenter to 1f).forEach { (center, sideSign) ->
                // Cylindrical outer housing bevel
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1D212A), Color(0xFF07080A)),
                        center = Offset(center.x - eyeRadius * 0.25f, center.y - eyeRadius * 0.25f),
                        radius = eyeRadius * 1.18f
                    ),
                    radius = eyeRadius * 1.12f,
                    center = center
                )
                drawCircle(
                    color = gunmetal.copy(alpha = 0.9f),
                    radius = eyeRadius * 1.12f,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx())
                )

                // Clipped optical lens chamber
                val lensPath = Path().apply {
                    addOval(
                        Rect(
                            center.x - eyeRadius,
                            center.y - eyeRadius * openFactor,
                            center.x + eyeRadius,
                            center.y + eyeRadius * openFactor
                        )
                    )
                }

                clipPath(lensPath) {
                    // Deep optical chamber background
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF16070A), Color(0xFF030304)),
                            center = center,
                            radius = eyeRadius
                        ),
                        radius = eyeRadius,
                        center = center
                    )

                    if (expression != NovaEyeExpression.SLEEPING) {
                        // Subtle independent micro-offset between left and right lens
                        val indepX = if (sideSign < 0) 0f else sin(scanPhase) * 0.04f
                        val pupilOffset = Offset(
                            center.x + (smoothGazeX + indepX) * eyeRadius * 0.36f,
                            center.y + smoothGazeY * eyeRadius * 0.30f
                        )
                        val pulseScale = when (expression) {
                            NovaEyeExpression.LISTENING -> 1.08f + smoothRms * 0.22f
                            NovaEyeExpression.SPEAKING -> 1.04f + smoothRms * 0.16f + 0.06f * sin(scanPhase * 2f)
                            NovaEyeExpression.THINKING -> 0.92f
                            NovaEyeExpression.SUCCESS -> 1.12f
                            NovaEyeExpression.ERROR -> 0.88f
                            else -> 1f + if (reducedMotion) 0f else breath * 0.05f
                        }
                        val pupilR = eyeRadius * 0.50f * pulseScale

                        val coreGlowColor = when (expression) {
                            NovaEyeExpression.LISTENING -> accent
                            NovaEyeExpression.THINKING -> blue
                            NovaEyeExpression.SUCCESS -> cyan
                            else -> accent
                        }

                        // Outer iris bloom
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    coreGlowColor.copy(alpha = 0.88f),
                                    deep.copy(alpha = 0.52f),
                                    Color.Transparent
                                ),
                                center = pupilOffset,
                                radius = pupilR * 1.45f
                            ),
                            radius = pupilR * 1.45f,
                            center = pupilOffset
                        )

                        // Expressive iris geometry per state
                        when (expression) {
                            NovaEyeExpression.SUCCESS -> {
                                // Cheerful happy curved optic arc
                                drawArc(
                                    color = cyan,
                                    startAngle = 200f,
                                    sweepAngle = 140f,
                                    useCenter = false,
                                    topLeft = Offset(pupilOffset.x - pupilR * 0.85f, pupilOffset.y - pupilR * 0.45f),
                                    size = Size(pupilR * 1.7f, pupilR * 1.3f),
                                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            NovaEyeExpression.ERROR -> {
                                // Concerned angled optic brow + constricted red pupil
                                drawCircle(color = accent, radius = pupilR * 0.65f, center = pupilOffset)
                                drawLine(
                                    color = Color.Black,
                                    start = Offset(center.x - eyeRadius, center.y - eyeRadius * (if (sideSign < 0) 0.55f else 0.15f)),
                                    end = Offset(center.x + eyeRadius, center.y - eyeRadius * (if (sideSign < 0) 0.15f else 0.55f)),
                                    strokeWidth = 5.dp.toPx()
                                )
                            }
                            else -> {
                                // Luminous cylindrical iris ring + bright core
                                drawCircle(
                                    color = coreGlowColor,
                                    radius = pupilR,
                                    center = pupilOffset,
                                    style = Stroke(width = 2.2.dp.toPx())
                                )
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(white.copy(alpha = 0.9f), coreGlowColor, deep),
                                        center = pupilOffset,
                                        radius = pupilR * 0.68f
                                    ),
                                    radius = pupilR * 0.68f,
                                    center = pupilOffset
                                )
                                // Technical cyan/blue inner HUD ring when listening or thinking
                                if (expression == NovaEyeExpression.LISTENING || expression == NovaEyeExpression.THINKING) {
                                    drawCircle(
                                        color = cyan.copy(alpha = 0.82f),
                                        radius = pupilR * 1.18f,
                                        center = pupilOffset,
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                }
                            }
                        }

                        // Glass lens specular highlight crescent
                        drawArc(
                            color = white.copy(alpha = 0.45f),
                            startAngle = 205f,
                            sweepAngle = 68f,
                            useCenter = false,
                            topLeft = Offset(center.x - eyeRadius * 0.78f, center.y - eyeRadius * 0.78f),
                            size = Size(eyeRadius * 1.56f, eyeRadius * 1.56f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}
