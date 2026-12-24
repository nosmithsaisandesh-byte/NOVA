package com.nosmith.nova.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val scheduledAtMillis: Long,
    val timezoneId: String,
    val createdAtMillis: Long,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val nextAlertAtMillis: Long? = null,
    val repeatState: String = RepeatState.IDLE.name,
    val repeatCount: Int = 0,
    val scheduleGeneration: Long = 1L,
    val isEnabled: Boolean = true
) {
    fun toDomain(): Reminder = Reminder(
        id = id,
        title = title,
        scheduledAtMillis = scheduledAtMillis,
        timezoneId = timezoneId,
        createdAtMillis = createdAtMillis,
        isCompleted = isCompleted,
        completedAtMillis = completedAtMillis,
        nextAlertAtMillis = nextAlertAtMillis,
        repeatState = runCatching { RepeatState.valueOf(repeatState) }.getOrDefault(RepeatState.IDLE),
        repeatCount = repeatCount,
        scheduleGeneration = scheduleGeneration,
        isEnabled = isEnabled
    )

    companion object {
        fun fromDomain(reminder: Reminder): ReminderEntity = ReminderEntity(
            id = reminder.id,
            title = reminder.title,
            scheduledAtMillis = reminder.scheduledAtMillis,
            timezoneId = reminder.timezoneId,
            createdAtMillis = reminder.createdAtMillis,
            isCompleted = reminder.isCompleted,
            completedAtMillis = reminder.completedAtMillis,
            nextAlertAtMillis = reminder.nextAlertAtMillis,
            repeatState = reminder.repeatState.name,
            repeatCount = reminder.repeatCount,
            scheduleGeneration = reminder.scheduleGeneration,
            isEnabled = reminder.isEnabled
        )
    }
}
