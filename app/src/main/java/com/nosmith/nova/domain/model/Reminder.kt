package com.nosmith.nova.domain.model

/**
 * Core domain model for a NOVA reminder.
 */
data class Reminder(
    val id: Long = 0L,
    val title: String,
    val scheduledAtMillis: Long,
    val timezoneId: String,
    val createdAtMillis: Long,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val nextAlertAtMillis: Long? = null,
    val repeatState: RepeatState = RepeatState.IDLE,
    val repeatCount: Int = 0,
    val scheduleGeneration: Long = 1L,
    val isEnabled: Boolean = true
)
