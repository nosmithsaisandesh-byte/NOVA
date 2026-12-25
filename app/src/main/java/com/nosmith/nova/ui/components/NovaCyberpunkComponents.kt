package com.nosmith.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 1. Impact shake animation for locked controls, errors, and high-priority events.
 */
fun Modifier.novaImpactShake(triggerKey: Int): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val offsetX = remember { Animatable(0f) }

    LaunchedEffect(triggerKey) {
        if (triggerKey > 0 && !reducedMotion) {
            val sequence = listOf(-22f, 20f, -16f, 12f, -7f, 4f, 0f)
            for (target in sequence) {
                offsetX.animateTo(target, animationSpec = NovaMotion.fastTween(36))
            }
        }
    }

    this.offset { IntOffset(offsetX.value.roundToInt(), 0) }
}

/**
 * 14. Drag-and-lift interaction with spring physics.
 */
fun Modifier.novaDragAndLift(
    haptics: NovaHapticsEngine? = null,
    onLiftChanged: (Boolean) -> Unit = {}
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var dragging by remember { mutableStateOf(false) }
    var dragOffsetY by remember { mutableStateOf(0f) }

    val lifted = pressed || dragging
    val scale by animateFloatAsState(
        targetValue = if (lifted && !reducedMotion) 1.02f else 1f,
        animationSpec = NovaMotion.snappySpring(),
        label = "drag_lift_scale"
    )
    val animatedY by animateFloatAsState(
        targetValue = if (dragging && !reducedMotion) dragOffsetY.coerceIn(-24f, 24f) else 0f,
        animationSpec = NovaMotion.snappySpring(),
        label = "drag_lift_y"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = animatedY
        }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragStart = {
                    dragging = true
                    haptics?.pulseTick()
                    onLiftChanged(true)
                },
                onDragEnd = {
                    dragging = false
                    dragOffsetY = 0f
                    onLiftChanged(false)
                },
                onDragCancel = {
                    dragging = false
                    dragOffsetY = 0f
                    onLiftChanged(false)
                },
                onDrag = { _, dragAmount ->
                    dragOffsetY += dragAmount.y * 0.35f
                }
            )
        }
}

/**
 * 2. Animated Action Sheet with spring slide-up and angular HUD framing.
 */
data class NovaSheetAction(
    val label: String,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun NovaActionSheet(
    visible: Boolean,
    title: String,
    actions: List<NovaSheetAction>,
    onDismiss: () -> Unit,
    haptics: NovaHapticsEngine? = null
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(NovaMotion.fastTween()) + slideInVertically(
            initialOffsetY = { it },
            animationSpec = NovaMotion.snappySpring()
        ),
        exit = fadeOut(NovaMotion.fastTween()) + slideOutVertically(
            targetOffsetY = { it },
            animationSpec = NovaMotion.fastTween()
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            NovaTerminalFrame(
                windowTitle = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .clickable(enabled = false) {}
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { action ->
                        val accent = if (action.isDestructive) NovaColors.SignalRed else NovaColors.BorderDim
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, accent)
                                .background(NovaColors.Graphite)
                                .clickable {
                                    haptics?.pulseButton()
                                    action.onClick()
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "> ${action.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (action.isDestructive) NovaColors.SignalRed else NovaColors.White
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NovaColors.BorderDim)
                            .background(NovaColors.TrueBlack)
                            .clickable {
                                haptics?.pulseTick()
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "CANCEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.Muted
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3. Angular Cyberpunk Context Menu.
 */
@Composable
fun NovaContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    items: List<NovaSheetAction>,
    haptics: NovaHapticsEngine? = null
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .background(NovaColors.TrueBlack)
            .border(1.dp, NovaColors.SignalRed)
    ) {
        items.forEach { item ->
            DropdownMenuItem(
                text = {
                    Text(
                        text = "> ${item.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.isDestructive) NovaColors.SignalRed else NovaColors.White
                    )
                },
                onClick = {
                    haptics?.pulseButton()
                    onDismiss()
                    item.onClick()
                }
            )
        }
    }
}

/**
 * 8. Angular HUD Tooltip callout.
 */
@Composable
fun NovaTooltip(
    text: String,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(NovaMotion.fastTween(140)),
        exit = fadeOut(NovaMotion.fastTween(120)),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Box(
                modifier = Modifier
                    .border(1.dp, NovaColors.SignalRed)
                    .background(NovaColors.TrueBlack)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.White
                )
            }
            Canvas(modifier = Modifier.size(12.dp, 6.dp)) {
                val path = Path().apply {
                    moveTo(4.dp.toPx(), 0f)
                    lineTo(8.dp.toPx(), size.height)
                    lineTo(12.dp.toPx(), 0f)
                    close()
                }
                drawPath(path, NovaColors.SignalRed)
            }
        }
    }
}

/**
 * 11. Dot-matrix reveal animation for HUD panels.
 */
@Composable
fun NovaDotMatrixReveal(
    modifier: Modifier = Modifier,
    revealKey: Any = Unit,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    var revealed by remember(revealKey) { mutableStateOf(reducedMotion) }
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = NovaMotion.revealTween(240),
        label = "dot_matrix_alpha"
    )

    LaunchedEffect(revealKey) {
        if (!reducedMotion) {
            revealed = false
            delay(30L)
            revealed = true
        }
    }

    Box(modifier = modifier) {
        Box(modifier = Modifier.graphicsLayer { this.alpha = alpha }) {
            content()
        }
        if (!reducedMotion && alpha < 0.96f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 10.dp.toPx()
                val dotOpacity = (1f - alpha) * 0.45f
                var y = 0f
                while (y < size.height) {
                    var x = 0f
                    while (x < size.width) {
                        drawCircle(
                            color = NovaColors.SignalRed.copy(alpha = dotOpacity),
                            radius = 1.2.dp.toPx(),
                            center = Offset(x, y)
                        )
                        x += step
                    }
                    y += step
                }
            }
        }
    }
}

/**
 * 13. Text decoder / character-reveal animation.
 */
@Composable
fun NovaTextDecoder(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    decodeKey: Any = text
) {
    val reducedMotion = rememberReducedMotion()
    var displayed by remember(decodeKey) { mutableStateOf(if (reducedMotion) text else "") }

    LaunchedEffect(text, decodeKey, reducedMotion) {
        if (reducedMotion || text.isEmpty()) {
            displayed = text
            return@LaunchedEffect
        }
        val glyphs = "01/\\#_-+*"
        val steps = text.length.coerceAtMost(24)
        for (step in 1..steps) {
            val revealedCount = ((step.toFloat() / steps) * text.length).roundToInt()
            val built = buildString {
                append(text.take(revealedCount))
                for (i in revealedCount until text.length) {
                    val ch = text[i]
                    append(if (ch == ' ') ' ' else glyphs[(i + step) % glyphs.length])
                }
            }
            displayed = built
            delay(16L)
        }
        displayed = text
    }

    Text(
        text = displayed,
        style = style,
        color = color,
        modifier = modifier
    )
}

/**
 * 15. Layered Toast Notification Stack.
 */
data class NovaToastMessage(
    val id: Long,
    val title: String,
    val isError: Boolean = false
)

@Composable
fun NovaToastStack(
    toasts: List<NovaToastMessage>,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        toasts.takeLast(3).forEachIndexed { index, toast ->
            val accent = if (toast.isError) NovaColors.SignalRed else NovaColors.White
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = (index * 4).dp)
                    .border(1.dp, NovaColors.SignalRed)
                    .background(NovaColors.TrueBlack.copy(alpha = 0.94f))
                    .clickable { onDismiss(toast.id) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(NovaColors.SignalRed)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "> ${toast.title}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "[ACK]",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.SignalRed
                )
            }
        }
    }
}

/**
 * 18. Specular diagonal light-sweep sheen across dark metallic HUD surfaces.
 */
fun Modifier.novaLightSweep(
    enabled: Boolean = true,
    periodMillis: Int = 3400
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    if (!enabled || reducedMotion) return@composed this

    val transition = rememberInfiniteTransition(label = "nova_light_sweep")
    val progress by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_progress"
    )

    this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        val bandW = w * 0.35f
        val startX = w * progress - bandW
        val brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                NovaColors.White.copy(alpha = 0.055f),
                NovaColors.SignalRed.copy(alpha = 0.075f),
                Color.Transparent
            ),
            start = Offset(startX, 0f),
            end = Offset(startX + bandW, h)
        )
        drawRect(brush = brush)
    }
}

/**
 * 19. Real Cyberpunk Glitch Physics:
 * Horizontal scan displacement, pixel tearing slices, RGB/chromatic edge split,
 * and spring recovery back to stable integrity.
 */
fun Modifier.novaGlitchPhysics(isGlitching: Boolean): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) return@composed this

    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(isGlitching) {
        if (isGlitching) {
            while (true) {
                tick++
                delay(65L)
            }
        } else {
            tick = 0
        }
    }

    val targetShift = if (isGlitching) {
        when (tick % 4) {
            0 -> -5f
            1 -> 6f
            2 -> -3f
            else -> 4f
        }
    } else 0f

    val offsetX by animateFloatAsState(
        targetValue = targetShift,
        animationSpec = NovaMotion.impactSpring(),
        label = "glitch_offset_x"
    )

    this
        .graphicsLayer { translationX = offsetX }
        .drawWithContent {
            drawContent()
            if (isGlitching) {
                val h = size.height
                val w = size.width
                val sliceY1 = h * ((tick * 0.29f) % 0.8f)
                val sliceY2 = h * ((tick * 0.53f + 0.2f) % 0.85f)
                // Horizontal pixel-tear displacement bands
                drawRect(
                    color = NovaColors.SignalRed.copy(alpha = 0.16f),
                    topLeft = Offset(0f, sliceY1),
                    size = Size(w, 4.dp.toPx())
                )
                drawRect(
                    color = NovaColors.White.copy(alpha = 0.12f),
                    topLeft = Offset(0f, sliceY2),
                    size = Size(w * 0.72f, 2.dp.toPx())
                )
                // Chromatic edge split line
                drawLine(
                    color = NovaColors.SignalRed.copy(alpha = 0.55f),
                    start = Offset(0f, sliceY1),
                    end = Offset(w, sliceY1),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
}

/**
 * 20. Instagram-style dark cyberpunk Skeleton Shimmer Card for loading / hydration states.
 */
@Composable
fun NovaSkeletonCard(
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "nova_skeleton")
    val shimmerX by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeleton_shimmer"
    )

    val baseBrush = if (reducedMotion) {
        Brush.linearGradient(listOf(NovaColors.Graphite, NovaColors.Graphite))
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF101010),
                Color(0xFF1E1E1E),
                NovaColors.DeepRed.copy(alpha = 0.22f),
                Color(0xFF1E1E1E),
                Color(0xFF101010)
            ),
            start = Offset(shimmerX * 600f - 200f, 0f),
            end = Offset(shimmerX * 600f + 200f, 120f)
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, NovaColors.BorderDim)
            .background(NovaColors.TrueBlack)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(110.dp)
                .height(14.dp)
                .background(baseBrush)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(22.dp)
                .background(baseBrush)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.50f)
                .height(12.dp)
                .background(baseBrush)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(baseBrush)
        )
    }
}

enum class NovaQuestHeader(val label: String) {
    QUEST_RECEIVED("[ SYSTEM // QUEST RECEIVED ]"),
    NEW_REMINDER("[ SYSTEM // NEW REMINDER ]"),
    OBJECTIVE_UPDATED("[ SYSTEM // OBJECTIVE UPDATED ]"),
    QUEST_COMPLETED("[ SYSTEM // QUEST COMPLETED ]"),
    SYSTEM_ALERT("[ SYSTEM // ALERT ]")
}

/**
 * Original Solo Leveling-inspired system quest/status card for NOVA.
 * Features animated red border construction, corner brackets, glowing progress bar,
 * dynamic text decoding, and subtle scanlines.
 */
@Composable
fun NovaSystemQuestCard(
    header: NovaQuestHeader,
    objectiveTitle: String,
    subtitle: String,
    progress: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {}
) {
    val reducedMotion = rememberReducedMotion()
    val borderReveal = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(objectiveTitle, reducedMotion) {
        if (!reducedMotion) {
            borderReveal.snapTo(0f)
            borderReveal.animateTo(1f, animationSpec = NovaMotion.fastTween(360))
        } else {
            borderReveal.snapTo(1f)
        }
    }

    val p = borderReveal.value
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0A0A))
            .drawWithContent {
                drawContent()
                val w = size.width
                val h = size.height
                val stroke = 1.4.dp.toPx()
                // Animated red perimeter construction
                drawLine(NovaColors.SignalRed, Offset(0f, 0f), Offset(w * p, 0f), stroke)
                drawLine(NovaColors.SignalRed, Offset(w, h), Offset(w * (1f - p), h), stroke)
                drawLine(NovaColors.DeepRed, Offset(0f, 0f), Offset(0f, h * p), stroke)
                drawLine(NovaColors.DeepRed, Offset(w, h), Offset(w, h * (1f - p)), stroke)
                // Corner brackets
                val b = 12.dp.toPx()
                val bStroke = 2.2.dp.toPx()
                drawLine(NovaColors.White, Offset(0f, 0f), Offset(b, 0f), bStroke)
                drawLine(NovaColors.White, Offset(0f, 0f), Offset(0f, b), bStroke)
                drawLine(NovaColors.White, Offset(w, h), Offset(w - b, h), bStroke)
                drawLine(NovaColors.White, Offset(w, h), Offset(w, h - b), bStroke)
            }
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NovaTextDecoder(
                text = header.label,
                style = MaterialTheme.typography.labelSmall,
                color = NovaColors.SignalRed,
                decodeKey = objectiveTitle
            )
            Text(
                text = objectiveTitle,
                style = MaterialTheme.typography.titleLarge,
                color = NovaColors.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(NovaColors.Graphite)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(4.dp)
                        .background(NovaColors.SignalRed)
                )
            }
            content()
        }
    }
}
