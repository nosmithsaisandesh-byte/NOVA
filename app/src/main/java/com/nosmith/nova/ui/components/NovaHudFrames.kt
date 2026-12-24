package com.nosmith.nova.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.theme.NovaColors

/**
 * Geometric chamfered HUD container inspired by Reference 2 (asymmetric stepped bevels + hash marks).
 */
@Composable
fun NovaHudFrame(
    modifier: Modifier = Modifier,
    borderColor: Color = NovaColors.SignalRed,
    containerColor: Color = NovaColors.Graphite,
    bracketLength: Dp = 14.dp,
    showScanlines: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .background(containerColor)
            .border(1.dp, NovaColors.BorderDim)
            .drawWithContent {
                drawContent()
                if (showScanlines) {
                    val step = 5.dp.toPx()
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = Color.Black.copy(alpha = 0.22f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f
                        )
                        y += step
                    }
                }
                val b = bracketLength.toPx()
                val stroke = 2.dp.toPx()
                drawPath(
                    path = Path().apply {
                        moveTo(0f, b); lineTo(0f, 0f); lineTo(b, 0f)
                        moveTo(size.width - b, 0f); lineTo(size.width, 0f); lineTo(size.width, b)
                        moveTo(0f, size.height - b); lineTo(0f, size.height); lineTo(b, size.height)
                        moveTo(size.width - b, size.height); lineTo(size.width, size.height); lineTo(size.width, size.height - b)
                    },
                    color = borderColor,
                    style = Stroke(width = stroke, cap = StrokeCap.Square)
                )
                val tickBaseY = size.height - 2.dp.toPx()
                for (i in 0 until 4) {
                    val x = b + 8.dp.toPx() + i * 7.dp.toPx()
                    if (x + 5.dp.toPx() < size.width - b) {
                        drawLine(
                            color = borderColor.copy(alpha = 0.55f),
                            start = Offset(x, tickBaseY),
                            end = Offset(x + 4.dp.toPx(), tickBaseY - 4.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }
            },
        content = content
    )
}

/**
 * Terminal warning window inspired by Reference 1 (CHOICE.exe):
 * Top-left ">> <windowTitle>", top-right "- [ ] x", chamfered outer border, side telemetry ticks.
 */
@Composable
fun NovaTerminalFrame(
    windowTitle: String,
    modifier: Modifier = Modifier,
    accentColor: Color = NovaColors.SignalRed,
    containerColor: Color = NovaColors.TrueBlack,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .background(containerColor)
            .drawWithContent {
                drawContent()
                val bevel = 10.dp.toPx()
                val w = size.width
                val h = size.height
                val outline = Path().apply {
                    moveTo(bevel, 0f)
                    lineTo(w - bevel, 0f)
                    lineTo(w, bevel)
                    lineTo(w, h - bevel)
                    lineTo(w - bevel, h)
                    lineTo(bevel, h)
                    lineTo(0f, h - bevel)
                    lineTo(0f, bevel)
                    close()
                }
                drawPath(
                    path = outline,
                    color = accentColor.copy(alpha = 0.25f),
                    style = Stroke(width = 4.dp.toPx())
                )
                drawPath(
                    path = outline,
                    color = accentColor,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                val notchY1 = h * 0.28f
                val notchY2 = h * 0.68f
                drawLine(accentColor, Offset(0f, notchY1), Offset(4.dp.toPx(), notchY1), 2.dp.toPx())
                drawLine(accentColor, Offset(w, notchY1), Offset(w - 4.dp.toPx(), notchY1), 2.dp.toPx())
                drawLine(accentColor, Offset(0f, notchY2), Offset(4.dp.toPx(), notchY2), 2.dp.toPx())
                drawLine(accentColor, Offset(w, notchY2), Offset(w - 4.dp.toPx(), notchY2), 2.dp.toPx())
            }
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ">> $windowTitle",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "—  □  ×",
                style = MaterialTheme.typography.labelSmall,
                color = NovaColors.Muted
            )
        }
        content()
    }
}

/**
 * Octagonal double-bordered notification/HUD pill inspired by Reference 3:
 * Chamfered ends, diagonal slash + 5 status dots on the right.
 */
@Composable
fun NovaPillFrame(
    modifier: Modifier = Modifier,
    accentColor: Color = NovaColors.SignalRed,
    activeDots: Int = 5,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .background(NovaColors.TrueBlack)
            .drawWithContent {
                drawContent()
                val w = size.width
                val h = size.height
                val cut = 14.dp.toPx().coerceAtMost(h * 0.42f)
                val outer = Path().apply {
                    moveTo(cut, 0f)
                    lineTo(w - cut, 0f)
                    lineTo(w, cut)
                    lineTo(w, h - cut)
                    lineTo(w - cut, h)
                    lineTo(cut, h)
                    lineTo(0f, h - cut)
                    lineTo(0f, cut)
                    close()
                }
                drawPath(
                    path = outer,
                    color = accentColor.copy(alpha = 0.22f),
                    style = Stroke(width = 4.dp.toPx())
                )
                drawPath(
                    path = outer,
                    color = accentColor,
                    style = Stroke(width = 1.3.dp.toPx())
                )
                val slashStartX = w - 64.dp.toPx()
                if (slashStartX > cut + 20f) {
                    drawLine(
                        color = accentColor.copy(alpha = 0.55f),
                        start = Offset(slashStartX, 2.dp.toPx()),
                        end = Offset(slashStartX + 18.dp.toPx(), h - 2.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
        Spacer(modifier = Modifier.width(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until 5) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .background(
                            if (i < activeDots) accentColor else NovaColors.BorderDim
                        )
                )
            }
        }
    }
}

/**
 * Glowing Signal Red warning triangle icon matching Reference 1.
 */
@Composable
fun NovaWarningTriangle(
    modifier: Modifier = Modifier,
    color: Color = NovaColors.SignalRed
) {
    Canvas(modifier = modifier.size(52.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.1f)
            lineTo(w * 0.92f, h * 0.88f)
            lineTo(w * 0.08f, h * 0.88f)
            close()
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.25f),
            style = Stroke(width = 8.dp.toPx(), join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.36f),
            end = Offset(w * 0.5f, h * 0.62f),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = color,
            radius = 2.dp.toPx(),
            center = Offset(w * 0.5f, h * 0.74f)
        )
    }
}

/**
 * Segmented digital progress/countdown bar matching Reference 1 (TIME REMAINING bar).
 */
@Composable
fun NovaSegmentedBar(
    progress: Float,
    modifier: Modifier = Modifier,
    segments: Int = 28,
    activeColor: Color = NovaColors.SignalRed
) {
    val clamped = progress.coerceIn(0f, 1f)
    val filledCount = (clamped * segments).toInt()
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .border(1.dp, activeColor.copy(alpha = 0.55f))
            .background(NovaColors.TrueBlack)
            .padding(3.dp)
    ) {
        val gap = 2.dp.toPx()
        val segWidth = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
        for (i in 0 until segments) {
            val x = i * (segWidth + gap)
            drawRect(
                color = if (i < filledCount) activeColor else NovaColors.Graphite,
                topLeft = Offset(x, 0f),
                size = Size(segWidth, size.height)
            )
        }
    }
}

@Composable
fun NovaStatusTag(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (active) NovaColors.SignalRed else NovaColors.Muted
    Row(
        modifier = modifier
            .border(1.dp, accent)
            .background(if (active) NovaColors.DeepRed.copy(alpha = 0.28f) else NovaColors.TrueBlack)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .drawBehind { drawRect(color = accent) }
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) NovaColors.White else NovaColors.Muted
        )
    }
}

@Composable
fun NovaSectionHeader(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "> $title",
            style = MaterialTheme.typography.labelLarge,
            color = NovaColors.SignalRed
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = NovaColors.Muted
            )
        }
    }
}
