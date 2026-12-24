package com.nosmith.nova.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.theme.NovaColors
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Interface 3: Manual Reminder Creation Screen.
 */
@Composable
fun NovaCreateScreen(
    onCreateReminder: (String, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var taskTitle by remember { mutableStateOf("") }
    var selectedDateTime by remember {
        mutableStateOf(ZonedDateTime.now(ZoneId.systemDefault()).plusMinutes(15).withSecond(0))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NovaColors.TrueBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        NovaSectionHeader(
            title = "NEW_REMINDER.exe",
            trailing = selectedDateTime.zone.id
        )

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
                Text(
                    text = "TASK DESCRIPTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.SignalRed
                )

                OutlinedTextField(
                    value = taskTitle,
                    onValueChange = { taskTitle = it },
                    placeholder = {
                        Text(
                            text = "E.G. CARRY MATHS BOOK",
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
                    text = "QUICK OFFSET",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.Muted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val now = ZonedDateTime.now(ZoneId.systemDefault()).withSecond(0)
                    listOf(
                        "+1M" to now.plusMinutes(1),
                        "+15M" to now.plusMinutes(15),
                        "+30M" to now.plusMinutes(30),
                        "+1H" to now.plusHours(1)
                    ).forEach { (label, target) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.TrueBlack)
                                .clickable { selectedDateTime = target }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = NovaColors.White
                            )
                        }
                    }
                }

                Text(
                    text = "EXACT SCHEDULE",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.Muted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dateText = selectedDateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                    val timeText = selectedDateTime.format(DateTimeFormatter.ofPattern("HH:mm"))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, NovaColors.SignalRed)
                            .background(NovaColors.TrueBlack)
                            .clickable {
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        selectedDateTime = selectedDateTime
                                            .withYear(y)
                                            .withMonth(m + 1)
                                            .withDayOfMonth(d)
                                    },
                                    selectedDateTime.year,
                                    selectedDateTime.monthValue - 1,
                                    selectedDateTime.dayOfMonth
                                ).show()
                            }
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "DATE // $dateText",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.White
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, NovaColors.SignalRed)
                            .background(NovaColors.TrueBlack)
                            .clickable {
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        selectedDateTime = selectedDateTime
                                            .withHour(hour)
                                            .withMinute(minute)
                                            .withSecond(0)
                                    },
                                    selectedDateTime.hour,
                                    selectedDateTime.minute,
                                    true
                                ).show()
                            }
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "TIME // $timeText",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.White
                        )
                    }
                }

                // Cadence preview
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
                        text = "$preAlertTime PRE-ALERT  •  $mainTime MAIN  •  +2M REPEAT",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NovaColors.Muted
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .background(
                            if (taskTitle.isNotBlank()) NovaColors.SignalRed else NovaColors.DeepRed
                        )
                        .clickable(enabled = taskTitle.isNotBlank()) {
                            onCreateReminder(
                                taskTitle.trim(),
                                selectedDateTime.toInstant().toEpochMilli()
                            )
                            taskTitle = ""
                        },
                    contentAlignment = Alignment.Center
                ) {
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
