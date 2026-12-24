package com.nosmith.nova.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
    var use24HourFormat by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isConfirmed by remember { mutableStateOf(false) }

    val hours = remember { (0..23).map { String.format("%02d", it) } }
    val minutes = remember { (0..59).map { String.format("%02d", it) } }
    var selectedHour by remember { mutableIntStateOf(initial.hour) }
    var selectedMinute by remember { mutableIntStateOf(initial.minute) }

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

                    val preAlertTime = selectedDateTime.minusSeconds(15)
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
