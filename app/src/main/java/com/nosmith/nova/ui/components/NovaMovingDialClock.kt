package com.nosmith.nova.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nosmith.nova.ui.theme.JetBrainsMonoFamily
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.SpaceGroteskFamily
import com.nosmith.nova.ui.theme.rememberNovaMotionConfig
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Moving Dial Clock (adapted from transitions.dev studio ID c7t2R7EmCyY):
 * - Preserves exact 300x160 semicircle geometry (cx=150, cy=150, r=140, 61 dots, 7 ticks, head r=4, dot r=1.3)
 * - 12,000ms cosine sweep with direction-aware #1C5FFB Electric Blue trail (trailLength=0.18)
 * - Tabular numerals live local device time centered below
 * - Static fallback when Reduce Motion is enabled
 */
@Composable
fun NovaMovingDialClock(
    modifier: Modifier = Modifier
) {
    val motionConfig = rememberNovaMotionConfig()
    val reducedMotion = motionConfig.reducedMotion
    var sweepPos by remember { mutableDoubleStateOf(0.5) }
    var sweepDir by remember { mutableDoubleStateOf(1.0) }
    var timeTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            timeTick = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            sweepPos = 0.5
            return@LaunchedEffect
        }
        val sweepDurMs = 12_000.0
        var prevP = 0.5
        while (true) {
            withFrameMillis { frameMs ->
                val p = 0.5 - 0.5 * cos((2.0 * PI * frameMs) / sweepDurMs)
                val diff = p - prevP
                if (abs(diff) > 1e-6) {
                    sweepDir = if (diff >= 0.0) 1.0 else -1.0
                }
                prevP = p
                sweepPos = p
            }
        }
    }

    val formattedTime = remember(timeTick) {
        LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
    }
    val trailColor = NovaColors.ElectricBlue // #1C5FFB
    val mutedColor = NovaColors.Muted
    val borderColor = NovaColors.BorderDim

    Box(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor)
            .background(NovaColors.VoidBlack)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth()
                .aspectRatio(300f / 160f),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val scale = size.width / 300f
                val cx = 150f * scale
                val cy = 150f * scale
                val radius = 140f * scale
                val dotCount = 61
                val tickCount = 7
                val trailLength = 0.18

                // 7 semicircle tick marks
                for (i in 0 until tickCount) {
                    val frac = i.toDouble() / (tickCount - 1)
                    val angle = PI + frac * PI // PI (left) to 2*PI (right)
                    val innerR = radius - 8f * scale
                    val outerR = radius + 2f * scale
                    drawLine(
                        color = mutedColor.copy(alpha = 0.45f),
                        start = Offset(
                            (cx + cos(angle) * innerR).toFloat(),
                            (cy + sin(angle) * innerR).toFloat()
                        ),
                        end = Offset(
                            (cx + cos(angle) * outerR).toFloat(),
                            (cy + sin(angle) * outerR).toFloat()
                        ),
                        strokeWidth = 1.5f * scale
                    )
                }

                // 61 dots along semicircle with direction-aware blue trail
                for (i in 0 until dotCount) {
                    val frac = i.toDouble() / (dotCount - 1)
                    val angle = PI + frac * PI
                    val dx = (cx + cos(angle) * radius).toFloat()
                    val dy = (cy + sin(angle) * radius).toFloat()

                    val signedDist = (sweepPos - frac) * sweepDir
                    val inTrail = !reducedMotion && signedDist in 0.0..trailLength
                    val intensity = if (inTrail) (1.0 - signedDist / trailLength).coerceIn(0.0, 1.0) else 0.0

                    val dotR = (1.3f + (intensity * 1.4f).toFloat()) * scale
                    val dotColor = if (intensity > 0.02) {
                        trailColor.copy(alpha = (0.25f + 0.75f * intensity.toFloat()).coerceIn(0f, 1f))
                    } else {
                        mutedColor.copy(alpha = 0.30f)
                    }
                    drawCircle(color = dotColor, radius = dotR, center = Offset(dx, dy))
                }

                // Sweeping head (radius 4)
                val headAngle = PI + sweepPos * PI
                val hx = (cx + cos(headAngle) * radius).toFloat()
                val hy = (cy + sin(headAngle) * radius).toFloat()
                drawCircle(
                    color = trailColor.copy(alpha = 0.32f),
                    radius = 7.5f * scale,
                    center = Offset(hx, hy)
                )
                drawCircle(
                    color = trailColor,
                    radius = 4f * scale,
                    center = Offset(hx, hy)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Text(
                    text = formattedTime,
                    style = TextStyle(
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 40.sp,
                        lineHeight = 48.sp,
                        fontFeatureSettings = "tnum",
                        color = NovaColors.White
                    )
                )
                Text(
                    text = "Local time",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = NovaColors.Muted
                    )
                )
            }
        }
    }
}
