package com.nosmith.nova.ui.screens

import android.app.DatePickerDialog
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nosmith.nova.ui.theme.NovaMotion
import com.nosmith.nova.ui.theme.rememberNovaMotionConfig
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.ui.components.NovaDepthCarousel
import com.nosmith.nova.ui.components.NovaDotMatrixReveal
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaSpinnerToCheck
import com.nosmith.nova.ui.components.NovaStretchySegmentedBar
import com.nosmith.nova.ui.components.NovaTextDecoder
import com.nosmith.nova.ui.components.NovaWheelPicker
import com.nosmith.nova.ui.theme.NovaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private data class QuickOffsetOption(
    val label: String,
    val minutes: Long
)

/**
 * Interface 3: Manual Reminder Creation Screen with Wheel Pickers, Depth Carousel & Spinner-to-Check.
 */
@Composable
fun NovaCreateScreen(
    onCreateReminder: (String, Long) -> Boolean,
    onCancel: () -> Unit = {},
    preAlertSeconds: Int = 10,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = remember(context) {
        (context.applicationContext as? NovaApplication)?.haptics ?: NovaHapticsEngine(context)
    }
    val scope = rememberCoroutineScope()

    var taskTitle by remember { mutableStateOf("") }
    val initial = remember {
        ZonedDateTime.now(ZoneId.systemDefault())
            .plusMinutes(15)
            .withSecond(0)
            .withNano(0)
    }
    var selectedDateTime by remember { mutableStateOf(initial) }
    var use24HourFormat by remember { mutableStateOf(DateFormat.is24HourFormat(context)) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isConfirmed by remember { mutableStateOf(false) }

    val hours = remember { (0..23).map { String.format("%02d", it) } }
    val minutes = remember { (0..59).map { String.format("%02d", it) } }
    var selectedHour by remember { mutableIntStateOf(initial.hour) }
    var selectedMinute by remember { mutableIntStateOf(initial.minute) }
    var useRadialPicker by remember { mutableStateOf(true) }
    var radialEditingMinutes by remember { mutableStateOf(false) }

    val offsets = remember {
        listOf(
            QuickOffsetOption("+1 MIN", 1L),
            QuickOffsetOption("+5 MIN", 5L),
            QuickOffsetOption("+15 MIN", 15L),
            QuickOffsetOption("+30 MIN", 30L),
            QuickOffsetOption("+1 HOUR", 60L)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NovaColors.TrueBlack)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        NovaSectionHeader(
            title = "NEW_REMINDER.exe",
            trailing = selectedDateTime.zone.id
        )

        NovaDotMatrixReveal(revealKey = "create_form") {
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NovaTextDecoder(
                        text = "TASK SPECIFICATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )

                    OutlinedTextField(
                        value = taskTitle,
                        onValueChange = { taskTitle = it },
                        placeholder = {
                            Text(
                                text = "E.G. SUBMIT ARCHITECTURE BRIEF",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NovaColors.Muted
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White,
                            cursorColor = NovaColors.SignalRed,
                            focusedContainerColor = NovaColors.TrueBlack,
                            unfocusedContainerColor = NovaColors.TrueBlack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "QUICK OFFSET CAROUSEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.Muted
                    )

                    NovaDepthCarousel(items = offsets) { option, isFocused ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isFocused) NovaColors.SignalRed else NovaColors.BorderDim
                                )
                                .background(NovaColors.TrueBlack)
                                .clickable {
                                    haptics.pulseButton()
                                    val target = ZonedDateTime.now(ZoneId.systemDefault())
                                        .plusMinutes(option.minutes)
                                        .withSecond(0)
                                    selectedDateTime = target
                                    selectedHour = target.hour
                                    selectedMinute = target.minute
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isFocused) NovaColors.White else NovaColors.Muted
                            )
                        }
                    }

                    NovaStretchySegmentedBar(
                        options = listOf("RADIAL DIAL", "WHEEL PICKER"),
                        selectedIndex = if (useRadialPicker) 0 else 1,
                        onSelect = { idx -> useRadialPicker = idx == 0 },
                        haptics = haptics
                    )

                    if (useRadialPicker) {
                        NovaStretchySegmentedBar(
                            options = listOf("SET HOUR", "SET MINUTE"),
                            selectedIndex = if (radialEditingMinutes) 1 else 0,
                            onSelect = { idx -> radialEditingMinutes = idx == 1 },
                            haptics = haptics
                        )
                        NovaRadialTimeDial(
                            hour24 = selectedHour,
                            minute = selectedMinute,
                            editingMinutes = radialEditingMinutes,
                            onHourSelected = { h12 ->
                                val isPm = selectedHour >= 12
                                val newH24 = when {
                                    isPm && h12 == 12 -> 12
                                    isPm -> h12 + 12
                                    !isPm && h12 == 12 -> 0
                                    else -> h12
                                }
                                if (newH24 != selectedHour) {
                                    haptics.pulseTick()
                                    selectedHour = newH24
                                    selectedDateTime = selectedDateTime.withHour(newH24).withSecond(0)
                                }
                            },
                            onMinuteSelected = { min ->
                                if (min != selectedMinute) {
                                    haptics.pulseTick()
                                    selectedMinute = min
                                    selectedDateTime = selectedDateTime.withMinute(min).withSecond(0)
                                }
                            },
                            onSwitchToMinutes = { radialEditingMinutes = true }
                        )
                    } else {
                        Text(
                            text = "WHEEL TIME PICKER (HH : MM)",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.Muted
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NovaWheelPicker(
                                items = hours,
                                selectedIndex = selectedHour,
                                onSelected = { idx ->
                                    selectedHour = idx
                                    selectedDateTime = selectedDateTime.withHour(idx).withSecond(0)
                                },
                                haptics = haptics,
                                modifier = Modifier.weight(1f)
                            )
                            NovaWheelPicker(
                                items = minutes,
                                selectedIndex = selectedMinute,
                                onSelected = { idx ->
                                    selectedMinute = idx
                                    selectedDateTime = selectedDateTime.withMinute(idx).withSecond(0)
                                },
                                haptics = haptics,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Structured TASK / DATE / TIME live preview
                    val todayDate = ZonedDateTime.now(ZoneId.systemDefault()).toLocalDate()
                    val dateLabel = when (selectedDateTime.toLocalDate()) {
                        todayDate -> "Today"
                        todayDate.plusDays(1) -> "Tomorrow"
                        else -> selectedDateTime.format(DateTimeFormatter.ofPattern("EEE, MMM dd"))
                    }
                    val formattedTime = selectedDateTime.format(
                        DateTimeFormatter.ofPattern(if (use24HourFormat) "HH:mm" else "hh:mm a")
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NovaColors.SignalRed)
                            .background(NovaColors.TrueBlack)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "TASK: ${taskTitle.trim().ifEmpty { "UNSPECIFIED" }.uppercase()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = NovaColors.White
                        )
                        Text(
                            text = "DATE: $dateLabel   •   TIME: $formattedTime",
                            style = MaterialTheme.typography.labelMedium,
                            color = NovaColors.SignalRed
                        )
                    }

                    val dateText = selectedDateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                    val timeText = selectedDateTime.format(
                        DateTimeFormatter.ofPattern(if (use24HourFormat) "HH:mm" else "hh:mm a")
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NovaColors.SignalRed)
                            .background(NovaColors.TrueBlack)
                            .clickable {
                                haptics.pulseButton()
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        selectedDateTime = selectedDateTime
                                            .withYear(y)
                                            .withMonth(m + 1)
                                            .withDayOfMonth(d)
                                            .withSecond(0)
                                            .withNano(0)
                                    },
                                    selectedDateTime.year,
                                    selectedDateTime.monthValue - 1,
                                    selectedDateTime.dayOfMonth
                                ).show()
                            }
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "DATE // $dateText   •   TIME // $timeText",
                            style = MaterialTheme.typography.labelLarge,
                            color = NovaColors.White
                        )
                    }

                    NovaStretchySegmentedBar(
                        options = listOf("12H FORMAT", "24H FORMAT"),
                        selectedIndex = if (use24HourFormat) 1 else 0,
                        onSelect = { idx -> use24HourFormat = idx == 1 },
                        haptics = haptics
                    )

                    if (!use24HourFormat) {
                        val isPm = selectedHour >= 12
                        NovaStretchySegmentedBar(
                            options = listOf("AM", "PM"),
                            selectedIndex = if (isPm) 1 else 0,
                            onSelect = { idx ->
                                val wantPm = idx == 1
                                if (wantPm && selectedHour < 12) {
                                    selectedHour += 12
                                    selectedDateTime = selectedDateTime.withHour(selectedHour).withSecond(0).withNano(0)
                                } else if (!wantPm && selectedHour >= 12) {
                                    selectedHour -= 12
                                    selectedDateTime = selectedDateTime.withHour(selectedHour).withSecond(0).withNano(0)
                                }
                            },
                            haptics = haptics
                        )
                    }

                    val preAlertTime = selectedDateTime.minusSeconds(preAlertSeconds.toLong())
                        .format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                    val mainTime = selectedDateTime.format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NovaColors.BorderDim)
                            .background(NovaColors.TrueBlack)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "> CADENCE PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )
                        Text(
                            text = "$preAlertTime BEEP  •  $mainTime SPEAK  •  +2M REPEAT",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NovaColors.Muted
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.8f)
                                .height(50.dp)
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.TrueBlack)
                                .clickable {
                                    haptics.pulseButton()
                                    onCancel()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "CANCEL",
                                style = MaterialTheme.typography.labelLarge,
                                color = NovaColors.Muted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.6f)
                                .height(50.dp)
                                .background(
                                    if (taskTitle.isNotBlank()) NovaColors.SignalRed else NovaColors.DeepRed
                                )
                                .clickable(enabled = taskTitle.isNotBlank() && !isSubmitting) {
                                    val scheduledMillis = selectedDateTime
                                        .withSecond(0)
                                        .withNano(0)
                                        .toInstant()
                                        .toEpochMilli()
                                    isSubmitting = true
                                    haptics.pulseButton()
                                    scope.launch {
                                        val accepted = onCreateReminder(taskTitle.trim(), scheduledMillis)
                                        if (accepted) {
                                            delay(220L)
                                            isConfirmed = true
                                            delay(320L)
                                            taskTitle = ""
                                        }
                                        isSubmitting = false
                                        isConfirmed = false
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSubmitting) {
                                NovaSpinnerToCheck(isComplete = isConfirmed)
                            } else {
                                Text(
                                    text = "> ARM REMINDER",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NovaColors.TrueBlack
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NovaRadialTimeDial(
    hour24: Int,
    minute: Int,
    editingMinutes: Boolean,
    onHourSelected: (Int) -> Unit,
    onMinuteSelected: (Int) -> Unit,
    onSwitchToMinutes: () -> Unit
) {
    val context = LocalContext.current
    val haptics = remember(context) {
        (context.applicationContext as? NovaApplication)?.haptics ?: NovaHapticsEngine(context)
    }
    val motionConfig = rememberNovaMotionConfig()
    val activeValue = if (editingMinutes) minute else ((hour24 % 12).let { if (it == 0) 12 else it })
    val totalSteps = if (editingMinutes) 60 else 12
    val targetDeg = ((if (editingMinutes) minute else activeValue % 12).toFloat() / totalSteps.toFloat()) * 360f - 90f

    // Shortest-arc continuous angle so 350 -> 10 rotates smoothly without spinning backwards
    var continuousDeg by remember { mutableStateOf(targetDeg) }
    androidx.compose.runtime.LaunchedEffect(targetDeg) {
        var delta = (targetDeg - continuousDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        continuousDeg += delta
    }

    val animatedDeg by animateFloatAsState(
        targetValue = continuousDeg,
        animationSpec = if (motionConfig.reducedMotion) NovaMotion.fastTween(60) else NovaMotion.snappySpring(),
        label = "clock_hand_deg"
    )
    val handDelta = kotlin.math.abs(continuousDeg - animatedDeg)
    val angleRad = animatedDeg * (PI.toFloat() / 180f)
    val accent = NovaColors.SignalRed
    val whiteArgb = NovaColors.White.toArgb()
    val mutedArgb = NovaColors.Muted.toArgb()
    val accentArgb = accent.toArgb()

    var lastTickVal by remember(editingMinutes) { mutableIntStateOf(activeValue) }

    fun handleTouch(offset: Offset, center: Offset) {
        val dx = offset.x - center.x
        val dy = offset.y - center.y
        var deg = (atan2(dy, dx) * 180.0 / PI) + 90.0
        if (deg < 0) deg += 360.0
        if (editingMinutes) {
            val m = ((deg / 6.0).roundToInt()) % 60
            if (m != lastTickVal) {
                lastTickVal = m
                haptics.pulseTick()
            }
            onMinuteSelected(m)
        } else {
            val h = ((deg / 30.0).roundToInt()) % 12
            val resolved = if (h == 0) 12 else h
            if (resolved != lastTickVal) {
                lastTickVal = resolved
                haptics.pulseTick()
            }
            onHourSelected(resolved)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(224.dp)
                .pointerInput(editingMinutes) {
                    detectTapGestures { pos ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        handleTouch(pos, center)
                        if (!editingMinutes) onSwitchToMinutes()
                    }
                }
                .pointerInput(editingMinutes) {
                    detectDragGestures(
                        onDragEnd = { if (!editingMinutes) onSwitchToMinutes() }
                    ) { change, _ ->
                        change.consume()
                        val center = Offset(size.width / 2f, size.height / 2f)
                        handleTouch(change.position, center)
                    }
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension / 2f) - 14.dp.toPx()

            drawCircle(
                color = NovaColors.TrueBlack,
                radius = radius + 10.dp.toPx(),
                center = center
            )
            drawCircle(
                color = NovaColors.BorderDim,
                radius = radius + 10.dp.toPx(),
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Crisp clock numerals (never blurred)
            val labelRadius = radius - 18.dp.toPx()
            val textPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = 12.sp.toPx()
                typeface = android.graphics.Typeface.MONOSPACE
            }
            for (i in 0 until 12) {
                val a = (i / 12f) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
                val label = if (editingMinutes) {
                    String.format("%02d", (i * 5) % 60)
                } else {
                    if (i == 0) "12" else i.toString()
                }
                val isSelected = if (editingMinutes) minute == i * 5 else activeValue == (if (i == 0) 12 else i)
                textPaint.color = if (isSelected) accentArgb else if (i % 3 == 0) whiteArgb else mutedArgb
                textPaint.isFakeBoldText = isSelected
                val lx = center.x + cos(a) * labelRadius
                val ly = center.y + sin(a) * labelRadius - (textPaint.descent() + textPaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(label, lx, ly, textPaint)
            }

            // Subtle motion trail ONLY while the hand is moving rapidly
            if (!motionConfig.reducedMotion && !motionConfig.batteryFriendly && handDelta > 4f) {
                val trailDir = if (continuousDeg > animatedDeg) -1f else 1f
                for (tr in 1..2) {
                    val trailRad = (animatedDeg + trailDir * tr * 6f) * (PI.toFloat() / 180f)
                    val tTip = Offset(
                        center.x + cos(trailRad) * (radius - 20.dp.toPx()),
                        center.y + sin(trailRad) * (radius - 20.dp.toPx())
                    )
                    drawLine(
                        color = accent.copy(alpha = 0.24f / tr),
                        start = center,
                        end = tTip,
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            // Active hand + selector node
            val tip = Offset(
                center.x + cos(angleRad) * (radius - 20.dp.toPx()),
                center.y + sin(angleRad) * (radius - 20.dp.toPx())
            )
            drawLine(
                color = accent,
                start = center,
                end = tip,
                strokeWidth = 2.4.dp.toPx()
            )
            drawCircle(color = accent, radius = 12.dp.toPx(), center = tip)
            drawCircle(color = NovaColors.White, radius = 3.5.dp.toPx(), center = tip)
            drawCircle(color = accent, radius = 4.dp.toPx(), center = center)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format("%02d:%02d", if (hour24 % 12 == 0) 12 else hour24 % 12, minute),
                style = MaterialTheme.typography.headlineMedium,
                color = NovaColors.White
            )
            Text(
                text = if (editingMinutes) "MIN" else if (hour24 >= 12) "PM" else "AM",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}
