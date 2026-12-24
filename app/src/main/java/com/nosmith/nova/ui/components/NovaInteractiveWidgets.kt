package com.nosmith.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberReducedMotion
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 4. Snap-scrolling cyberpunk wheel picker with haptic ticks.
 */
@Composable
fun NovaWheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    haptics: NovaHapticsEngine? = null
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: listState.firstVisibleItemIndex
        }
    }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex in items.indices && selectedIndex != centerIndex && !listState.isScrollInProgress) {
            listState.scrollToItem(selectedIndex)
        }
    }

    LaunchedEffect(centerIndex) {
        if (centerIndex in items.indices && centerIndex != selectedIndex) {
            haptics?.pulseWheelTick()
            onSelected(centerIndex)
        }
    }

    Box(
        modifier = modifier
            .height(132.dp)
            .border(1.dp, NovaColors.BorderDim)
            .background(NovaColors.TrueBlack),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .border(1.dp, NovaColors.SignalRed)
                .background(NovaColors.DeepRed.copy(alpha = 0.18f))
        )
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = 44.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items.size) { index ->
                val isSelected = index == centerIndex
                val dist = (index - centerIndex).coerceIn(-2, 2)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .graphicsLayer {
                            rotationX = dist * -24f
                            val scale = if (isSelected) 1.06f else (1f - abs(dist) * 0.12f)
                            scaleX = scale
                            scaleY = scale
                            alpha = if (isSelected) 1f else (0.55f - abs(dist) * 0.15f).coerceAtLeast(0.2f)
                        }
                        .clickable { onSelected(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = items[index],
                        style = if (isSelected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        color = if (isSelected) NovaColors.White else NovaColors.Muted
                    )
                }
            }
        }
    }
}

/**
 * 5. Animated Cyberpunk Slider with Signal Red track and haptic step ticks.
 */
@Composable
fun NovaCyberSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 8,
    haptics: NovaHapticsEngine? = null
) {
    var lastBucket by remember { mutableStateOf((value * 10).roundToInt()) }
    Slider(
        value = value,
        onValueChange = { next ->
            val bucket = (next * 10).roundToInt()
            if (bucket != lastBucket) {
                lastBucket = bucket
                haptics?.pulseTick()
            }
            onValueChange(next)
        },
        valueRange = valueRange,
        steps = steps,
        colors = SliderDefaults.colors(
            thumbColor = NovaColors.SignalRed,
            activeTrackColor = NovaColors.SignalRed,
            inactiveTrackColor = NovaColors.BorderDim,
            activeTickColor = NovaColors.TrueBlack,
            inactiveTickColor = NovaColors.Muted
        ),
        modifier = modifier
    )
}

/**
 * 6. Mechanical spring-based Cyberpunk Switch.
 */
@Composable
fun NovaCyberSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    haptics: NovaHapticsEngine? = null
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 2.dp,
        animationSpec = NovaMotion.mechanicalSpring(),
        label = "cyber_switch_thumb"
    )

    Box(
        modifier = modifier
            .width(50.dp)
            .height(26.dp)
            .border(1.dp, if (checked) NovaColors.SignalRed else NovaColors.BorderDim)
            .background(if (checked) NovaColors.DeepRed.copy(alpha = 0.4f) else NovaColors.TrueBlack)
            .clickable {
                haptics?.pulseTick()
                onCheckedChange(!checked)
            }
            .padding(vertical = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .background(if (checked) NovaColors.SignalRed else NovaColors.Muted)
        )
    }
}

/**
 * 7. Expandable Cyberpunk Accordion.
 */
@Composable
fun NovaAccordion(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    haptics: NovaHapticsEngine? = null,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, if (expanded) NovaColors.SignalRed else NovaColors.BorderDim)
            .background(NovaColors.Graphite)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    haptics?.pulseTick()
                    expanded = !expanded
                }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = NovaColors.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NovaColors.Muted
                )
            }
            Text(
                text = if (expanded) "[-]" else "[+]",
                style = MaterialTheme.typography.labelLarge,
                color = NovaColors.SignalRed
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(NovaMotion.snappySpring()),
            exit = shrinkVertically(NovaMotion.fastTween())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NovaColors.BorderDim)
                    .background(NovaColors.TrueBlack)
                    .padding(14.dp)
            ) {
                content()
            }
        }
    }
}

/**
 * 9. Loading spinner that transitions smoothly into a Signal Red success check.
 */
@Composable
fun NovaSpinnerToCheck(
    isComplete: Boolean,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "nova_spinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinner_angle"
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (isComplete) 1f else 0f,
        animationSpec = NovaMotion.snappySpring(),
        label = "check_progress"
    )

    Canvas(modifier = modifier.size(28.dp)) {
        val stroke = 2.4.dp.toPx()
        if (!isComplete) {
            drawArc(
                color = NovaColors.SignalRed,
                startAngle = if (reducedMotion) 0f else angle,
                sweepAngle = 250f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Square)
            )
        } else {
            drawCircle(
                color = NovaColors.SignalRed.copy(alpha = 0.25f),
                style = Stroke(width = stroke)
            )
            val p1 = Offset(size.width * 0.25f, size.height * 0.52f)
            val p2 = Offset(size.width * 0.44f, size.height * 0.72f)
            val p3 = Offset(size.width * 0.78f, size.height * 0.30f)
            val path = Path().apply {
                moveTo(p1.x, p1.y)
                if (checkProgress > 0.05f) {
                    val mid = Offset(
                        p1.x + (p2.x - p1.x) * (checkProgress * 2f).coerceAtMost(1f),
                        p1.y + (p2.y - p1.y) * (checkProgress * 2f).coerceAtMost(1f)
                    )
                    lineTo(mid.x, mid.y)
                }
                if (checkProgress > 0.5f) {
                    val t = ((checkProgress - 0.5f) * 2f).coerceIn(0f, 1f)
                    lineTo(
                        p2.x + (p3.x - p2.x) * t,
                        p2.y + (p3.y - p2.y) * t
                    )
                }
            }
            drawPath(
                path = path,
                color = NovaColors.SignalRed,
                style = Stroke(width = stroke, cap = StrokeCap.Square)
            )
        }
    }
}

/**
 * Reference-inspired Stretchy Highlight Segmented Bar:
 * Leading and trailing edges animate with staggered spring stiffness so the highlight
 * stretches elastically as it travels to the next option.
 */
@Composable
fun NovaStretchySegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    haptics: NovaHapticsEngine? = null
) {
    val reducedMotion = rememberReducedMotion()
    var prevIndex by remember { mutableStateOf(selectedIndex) }
    val movingRight = selectedIndex >= prevIndex

    LaunchedEffect(selectedIndex) {
        prevIndex = selectedIndex
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .border(1.dp, NovaColors.BorderDim)
            .background(Color(0xCC0D0D0D))
            .padding(3.dp)
    ) {
        val segWidth = maxWidth / options.size.coerceAtLeast(1)
        val targetStart = segWidth * selectedIndex
        val targetEnd = targetStart + segWidth

        val fastSpec = if (reducedMotion) tween<androidx.compose.ui.unit.Dp>(40) else spring<androidx.compose.ui.unit.Dp>(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        )
        val trailSpec = if (reducedMotion) tween<androidx.compose.ui.unit.Dp>(40) else spring<androidx.compose.ui.unit.Dp>(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessLow
        )

        val animatedStart by animateDpAsState(
            targetValue = targetStart,
            animationSpec = if (movingRight) trailSpec else fastSpec,
            label = "stretchy_start"
        )
        val animatedEnd by animateDpAsState(
            targetValue = targetEnd,
            animationSpec = if (movingRight) fastSpec else trailSpec,
            label = "stretchy_end"
        )
        val highlightWidth = (animatedEnd - animatedStart).coerceAtLeast(segWidth * 0.6f)

        Box(
            modifier = Modifier
                .offset(x = animatedStart)
                .width(highlightWidth)
                .height(34.dp)
                .border(1.dp, NovaColors.SignalRed)
                .background(NovaColors.DeepRed.copy(alpha = 0.42f))
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clickable {
                            haptics?.pulseButtonPress()
                            onSelect(index)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) NovaColors.White else NovaColors.Muted
                    )
                }
            }
        }
    }
}

/**
 * 12. iOS / Instagram-inspired Floating Glass Bending & Drag-Stretching Navbar:
 * - Holding anywhere on the bar keeps it continuously bent around your finger.
 * - Dragging horizontally stretches the translucent highlight pill elastically and tracks your finger.
 * - Releasing snaps to the target tab and un-bends with spring physics.
 */
@Composable
fun NovaMorphingTabBar(
    labels: List<String>,
    selectedIndex: Int,
    isMicActive: Boolean,
    onSelect: (Int) -> Unit,
    onMicTap: () -> Unit,
    modifier: Modifier = Modifier,
    haptics: NovaHapticsEngine? = null
) {
    val reducedMotion = rememberReducedMotion()
    var tapXRatio by remember { mutableFloatStateOf(0.5f) }
    var isBarHeld by remember { mutableStateOf(false) }
    var isMicHeld by remember { mutableStateOf(false) }
    var isDraggingTrack by remember { mutableStateOf(false) }
    var dragRatio by remember { mutableFloatStateOf(0f) }
    var dragStretchPx by remember { mutableFloatStateOf(0f) }
    var pullX by remember { mutableFloatStateOf(0f) }
    var pullY by remember { mutableFloatStateOf(0f) }

    val bendStrength by animateFloatAsState(
        targetValue = if ((isBarHeld || isMicHeld) && !reducedMotion) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "tab_bend"
    )

    val animPullX by animateFloatAsState(
        targetValue = if (!reducedMotion) pullX else 0f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow),
        label = "navbar_pull_x"
    )
    val animPullY by animateFloatAsState(
        targetValue = if (!reducedMotion) pullY else 0f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow),
        label = "navbar_pull_y"
    )

    val stretchFactor by animateFloatAsState(
        targetValue = if (isDraggingTrack && !reducedMotion) {
            (1f + (abs(dragStretchPx) / 85f).coerceIn(0.18f, 0.55f))
        } else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow),
        label = "pill_stretch"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, bottom = 42.dp, top = 4.dp)
            .graphicsLayer {
                translationX = animPullX * 0.25f
                translationY = animPullY * 0.25f
                scaleX = 1f + (abs(animPullX) / 650f).coerceIn(0f, 0.08f)
                scaleY = 1f + (abs(animPullY) / 380f).coerceIn(0f, 0.14f)
            }
            .drawBehind {
                val w = size.width
                val h = size.height
                val r = 26.dp.toPx().coerceAtMost(h * 0.48f)
                val tapX = (w * tapXRatio).coerceIn(r, w - r)
                val topBendPx = if (animPullY < -4f) {
                    (animPullY * 0.35f).coerceIn(-18.dp.toPx(), 0f)
                } else {
                    10.dp.toPx() * bendStrength
                }
                val bottomBendPx = if (animPullY > 4f) {
                    (animPullY * 0.42f).coerceIn(0f, 22.dp.toPx())
                } else {
                    0f
                }
                val spread = w * 0.22f

                val path = Path().apply {
                    moveTo(r, 0f)
                    val leftJoin = (tapX - spread).coerceAtLeast(r)
                    val rightJoin = (tapX + spread).coerceAtMost(w - r)
                    lineTo(leftJoin, 0f)
                    cubicTo(
                        tapX - spread * 0.45f, 0f,
                        tapX - spread * 0.35f, topBendPx,
                        tapX, topBendPx
                    )
                    cubicTo(
                        tapX + spread * 0.35f, topBendPx,
                        tapX + spread * 0.45f, 0f,
                        rightJoin, 0f
                    )
                    lineTo(w - r, 0f)
                    quadraticTo(w, 0f, w, r)
                    lineTo(w, h - r)
                    quadraticTo(w, h, w - r, h)
                    // Bottom edge stretches outward when pulled down
                    lineTo(rightJoin, h)
                    cubicTo(
                        tapX + spread * 0.45f, h,
                        tapX + spread * 0.35f, h + bottomBendPx,
                        tapX, h + bottomBendPx
                    )
                    cubicTo(
                        tapX - spread * 0.35f, h + bottomBendPx,
                        tapX - spread * 0.45f, h,
                        leftJoin, h
                    )
                    lineTo(r, h)
                    quadraticTo(0f, h, 0f, h - r)
                    lineTo(0f, r)
                    quadraticTo(0f, 0f, r, 0f)
                    close()
                }
                drawPath(path, color = Color(0xE80A0A0A))
                drawPath(
                    path = path,
                    color = NovaColors.SignalRed.copy(alpha = 0.42f + 0.50f * bendStrength),
                    style = Stroke(width = 1.25.dp.toPx())
                )
                if (bendStrength > 0.04f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                NovaColors.SignalRed.copy(alpha = 0.32f * bendStrength),
                                Color.Transparent
                            ),
                            center = Offset(tapX, h * 0.5f),
                            radius = spread * 1.15f
                        ),
                        radius = spread * 1.15f,
                        center = Offset(tapX, h * 0.5f)
                    )
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .pointerInput(labels.size, selectedIndex) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        isBarHeld = true
                        isDraggingTrack = false
                        dragStretchPx = 0f
                        val startX = down.position.x
                        val startY = down.position.y
                        var lastX = startX
                        dragRatio = (startX / w).coerceIn(0f, 1f)
                        tapXRatio = (dragRatio * 0.78f).coerceIn(0.08f, 0.78f)
                        pullX = 0f
                        pullY = 0f
                        haptics?.pulseButtonPress()

                        var releasedValid = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                releasedValid = !change.isConsumed
                                break
                            }
                            val dx = change.position.x - lastX
                            lastX = change.position.x
                            pullX = (change.position.x - startX).coerceIn(-64f, 64f)
                            pullY = (change.position.y - startY).coerceIn(-52f, 52f)
                            val totalMove = abs(lastX - startX)
                            if (totalMove > 10f) {
                                isDraggingTrack = true
                                dragStretchPx = (dragStretchPx * 0.5f + dx * 2.2f).coerceIn(-90f, 90f)
                            }
                            dragRatio = (lastX / w).coerceIn(0f, 1f)
                            tapXRatio = (dragRatio * 0.78f).coerceIn(0.08f, 0.78f)
                        }

                        isBarHeld = false
                        isDraggingTrack = false
                        dragStretchPx = 0f
                        pullX = 0f
                        pullY = 0f
                        if (releasedValid) {
                            val target = (dragRatio * labels.size).toInt().coerceIn(0, labels.lastIndex)
                            if (target != selectedIndex) {
                                haptics?.pulseTick()
                            } else {
                                haptics?.pulseButtonRelease()
                            }
                            onSelect(target)
                        } else {
                            haptics?.pulseButtonRelease()
                        }
                    }
                }
        ) {
            val tabWidth = maxWidth / labels.size.coerceAtLeast(1)
            val stretchedWidth = (tabWidth * stretchFactor).coerceAtMost(maxWidth)
            val targetOffset = if (isDraggingTrack) {
                ((maxWidth - stretchedWidth) * dragRatio).coerceIn(0.dp, maxWidth - stretchedWidth)
            } else {
                tabWidth * selectedIndex
            }
            val indicatorOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = if (isDraggingTrack) {
                    spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessHigh)
                } else {
                    NovaMotion.snappySpring()
                },
                label = "morph_tab_offset"
            )

            // iOS-style translucent stretchy glass pill highlight
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(stretchedWidth)
                    .height(44.dp)
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                    .background(
                        color = NovaColors.DeepRed.copy(alpha = if (isBarHeld) 0.55f else 0.38f),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .border(
                        width = if (isBarHeld) 1.5.dp else 1.dp,
                        color = NovaColors.SignalRed,
                        shape = RoundedCornerShape(20.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                labels.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    val highlighted = if (isDraggingTrack) {
                        (dragRatio * labels.size).toInt().coerceIn(0, labels.lastIndex) == index
                    } else {
                        selected
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (highlighted) NovaColors.White else NovaColors.Muted
                        )
                    }
                }
            }
        }

        val micScale by animateFloatAsState(
            targetValue = if (isMicHeld && !reducedMotion) 0.93f else 1f,
            animationSpec = NovaMotion.snappySpring(),
            label = "mic_scale"
        )
        Box(
            modifier = Modifier
                .height(44.dp)
                .graphicsLayer {
                    scaleX = micScale
                    scaleY = micScale
                }
                .background(
                    color = when {
                        isMicActive -> NovaColors.SignalRed
                        isMicHeld -> NovaColors.DeepRed.copy(alpha = 0.7f)
                        else -> NovaColors.DeepRed.copy(alpha = 0.36f)
                    },
                    shape = RoundedCornerShape(20.dp)
                )
                .border(
                    width = if (isMicActive || isMicHeld) 1.8.dp else 1.dp,
                    color = NovaColors.SignalRed,
                    shape = RoundedCornerShape(20.dp)
                )
                .pointerInput(isMicActive) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        tapXRatio = 0.90f
                        isMicHeld = true
                        haptics?.pulseButtonPress()

                        var releasedInside = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val inside = change.position.x in 0f..size.width.toFloat() &&
                                change.position.y in 0f..size.height.toFloat()
                            if (!change.pressed) {
                                releasedInside = inside && !change.isConsumed
                                break
                            }
                            isMicHeld = inside && !change.isConsumed
                        }
                        isMicHeld = false
                        if (releasedInside) {
                            onMicTap()
                        } else {
                            haptics?.pulseButtonRelease()
                        }
                    }
                }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isMicActive) "MIC ON" else "MIC",
                style = MaterialTheme.typography.labelSmall,
                color = if (isMicActive) NovaColors.TrueBlack else NovaColors.White
            )
        }
    }
}

/**
 * 16. Swipe actions for reminders (swipe left to delete, swipe right to pause/resume).
 */
@Composable
fun NovaSwipeReminderRow(
    onSwipeLeftDelete: () -> Unit,
    onSwipeRightToggle: () -> Unit,
    modifier: Modifier = Modifier,
    haptics: NovaHapticsEngine? = null,
    content: @Composable () -> Unit
) {
    var dragX by remember { mutableFloatStateOf(0f) }
    var triggeredThreshold by remember { mutableStateOf(false) }
    val animatedX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = NovaMotion.snappySpring(),
        label = "swipe_x"
    )
    val threshold = 160f

    Box(modifier = modifier.fillMaxWidth()) {
        if (abs(animatedX) > 12f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .border(1.dp, if (animatedX < 0f) NovaColors.SignalRed else NovaColors.BorderDim)
                    .background(
                        if (animatedX < 0f) NovaColors.DeepRed.copy(alpha = 0.35f)
                        else NovaColors.Graphite
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (animatedX > 0f) {
                    Text(
                        text = "> TOGGLE ARMED",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.White
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (animatedX < 0f) {
                    Text(
                        text = "DELETE <",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(animatedX.roundToInt(), 0) }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragX <= -threshold -> {
                                    haptics?.pulseButton()
                                    onSwipeLeftDelete()
                                }
                                dragX >= threshold -> {
                                    haptics?.pulseButton()
                                    onSwipeRightToggle()
                                }
                            }
                            dragX = 0f
                            triggeredThreshold = false
                        },
                        onDragCancel = {
                            dragX = 0f
                            triggeredThreshold = false
                        },
                        onHorizontalDrag = { _, delta ->
                            dragX = (dragX + delta).coerceIn(-220f, 220f)
                            val past = abs(dragX) >= threshold
                            if (past && !triggeredThreshold) {
                                triggeredThreshold = true
                                haptics?.pulseTick()
                            } else if (!past) {
                                triggeredThreshold = false
                            }
                        }
                    )
                }
        ) {
            content()
        }
    }
}

/**
 * 17. Depth-based carousel transition for quick presets or profile cards.
 */
@Composable
fun <T> NovaDepthCarousel(
    items: List<T>,
    modifier: Modifier = Modifier,
    itemContent: @Composable (item: T, isFocused: Boolean) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = 24.dp),
        pageSpacing = 12.dp,
        modifier = modifier.fillMaxWidth()
    ) { page ->
        val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
        val scale = (1f - abs(offset) * 0.10f).coerceIn(0.86f, 1f)
        val alpha = (1f - abs(offset) * 0.35f).coerceIn(0.55f, 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
        ) {
            itemContent(items[page], pagerState.currentPage == page)
        }
    }
}
