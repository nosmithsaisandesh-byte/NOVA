package com.nosmith.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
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
