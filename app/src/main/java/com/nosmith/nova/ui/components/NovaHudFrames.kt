package com.nosmith.nova.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.theme.NovaColors

/**
 * Draws Nosmith.exe angular corner brackets and subtle scanlines.
 */
@Composable
fun NovaHudFrame(
    modifier: Modifier = Modifier,
    borderColor: Color = NovaColors.SignalRed,
    containerColor: Color = NovaColors.Graphite,
    bracketLength: Dp = 12.dp,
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
                    val step = 6.dp.toPx()
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = Color.Black.copy(alpha = 0.18f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f
                        )
                        y += step
                    }
                }
                val b = bracketLength.toPx()
                val stroke = 2.dp.toPx()
                // Top-left bracket
                drawPath(
                    path = Path().apply {
                        moveTo(0f, b)
                        lineTo(0f, 0f)
                        lineTo(b, 0f)
                    },
                    color = borderColor,
                    style = Stroke(width = stroke, cap = StrokeCap.Square)
                )
                // Top-right bracket
                drawPath(
                    path = Path().apply {
                        moveTo(size.width - b, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, b)
                    },
                    color = borderColor,
                    style = Stroke(width = stroke, cap = StrokeCap.Square)
                )
                // Bottom-left bracket
                drawPath(
                    path = Path().apply {
                        moveTo(0f, size.height - b)
                        lineTo(0f, size.height)
                        lineTo(b, size.height)
                    },
                    color = borderColor,
                    style = Stroke(width = stroke, cap = StrokeCap.Square)
                )
                // Bottom-right bracket
                drawPath(
                    path = Path().apply {
                        moveTo(size.width - b, size.height)
                        lineTo(size.width, size.height)
                        lineTo(size.width, size.height - b)
                    },
                    color = borderColor,
                    style = Stroke(width = stroke, cap = StrokeCap.Square)
                )
            },
        content = content
    )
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
            .background(if (active) NovaColors.DeepRed.copy(alpha = 0.25f) else NovaColors.VoidBlack)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .drawBehind {
                    drawRect(color = accent)
                }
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
            text = "// $title",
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
