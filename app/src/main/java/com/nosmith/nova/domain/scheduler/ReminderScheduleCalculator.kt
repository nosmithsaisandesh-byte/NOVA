package com.nosmith.nova.domain.scheduler

import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState

enum class AlarmPhase {
    PRE_ALERT,
    MAIN_ALERT,
    REPEAT_ALERT
}

data class ScheduledAlarmPlan(
    val phase: AlarmPhase,
    val triggerAtMillis: Long,
    val nextRepeatState: RepeatState
)

/**
 * Pure, deterministic scheduling math for NOVA's reminder lifecycle:
 * preAlertAt = scheduledAt - preAlertOffsetMillis (default 10s, customizable 3s..60s)
 * mainAlertAt = scheduledAt
 * repeatAt = anchor + 120_000 (every 2 minutes until DONE or TERMINATE)
 */
object ReminderScheduleCalculator {
    const val PRE_ALERT_OFFSET_MILLIS: Long = 10_000L
    const val MIN_PRE_ALERT_OFFSET_MILLIS: Long = 3_000L
    const val MAX_PRE_ALERT_OFFSET_MILLIS: Long = 60_000L
    const val REPEAT_INTERVAL_MILLIS: Long = 120_000L

    fun computeInitialPlan(
        scheduledAtMillis: Long,
        nowMillis: Long,
        preAlertOffsetMillis: Long = PRE_ALERT_OFFSET_MILLIS
    ): ScheduledAlarmPlan {
        val clampedOffset = preAlertOffsetMillis.coerceIn(MIN_PRE_ALERT_OFFSET_MILLIS, MAX_PRE_ALERT_OFFSET_MILLIS)
        val preAlertAt = scheduledAtMillis - clampedOffset
        return when {
            preAlertAt > nowMillis -> ScheduledAlarmPlan(
                phase = AlarmPhase.PRE_ALERT,
                triggerAtMillis = preAlertAt,
                nextRepeatState = RepeatState.IDLE
            )
            scheduledAtMillis > nowMillis -> ScheduledAlarmPlan(
                phase = AlarmPhase.MAIN_ALERT,
                triggerAtMillis = scheduledAtMillis,
                nextRepeatState = RepeatState.PRE_ALERT
            )
            else -> ScheduledAlarmPlan(
                phase = AlarmPhase.MAIN_ALERT,
                triggerAtMillis = scheduledAtMillis,
                nextRepeatState = RepeatState.IDLE
            )
        }
    }

    fun computePlanAfterPreAlert(
        scheduledAtMillis: Long,
        nowMillis: Long
    ): ScheduledAlarmPlan {
        // Never fire main alert early; if slightly past due, fire immediately.
        val triggerAt = maxOf(scheduledAtMillis, nowMillis + 100L)
        return ScheduledAlarmPlan(
            phase = AlarmPhase.MAIN_ALERT,
            triggerAtMillis = triggerAt,
            nextRepeatState = RepeatState.PRE_ALERT
        )
    }

    fun computeNextRepeatPlan(
        anchorMillis: Long,
        nowMillis: Long
    ): ScheduledAlarmPlan {
        var nextTrigger = anchorMillis + REPEAT_INTERVAL_MILLIS
        while (nextTrigger <= nowMillis) {
            nextTrigger += REPEAT_INTERVAL_MILLIS
        }
        return ScheduledAlarmPlan(
            phase = AlarmPhase.REPEAT_ALERT,
            triggerAtMillis = nextTrigger,
            nextRepeatState = RepeatState.REPEATING
        )
    }

    fun reconcilePlan(
        reminder: Reminder,
        nowMillis: Long,
        preAlertOffsetMillis: Long = PRE_ALERT_OFFSET_MILLIS
    ): ScheduledAlarmPlan? {
        if (reminder.isCompleted || !reminder.isEnabled || reminder.repeatState == RepeatState.COMPLETED) {
            return null
        }

        val clampedOffset = preAlertOffsetMillis.coerceIn(MIN_PRE_ALERT_OFFSET_MILLIS, MAX_PRE_ALERT_OFFSET_MILLIS)
        val scheduledAt = reminder.scheduledAtMillis
        val preAlertAt = scheduledAt - clampedOffset

        return when (reminder.repeatState) {
            RepeatState.IDLE -> {
                if (nowMillis >= scheduledAt) {
                    ScheduledAlarmPlan(
                        phase = AlarmPhase.MAIN_ALERT,
                        triggerAtMillis = nowMillis + 1_000L,
                        nextRepeatState = RepeatState.IDLE
                    )
                } else {
                    computeInitialPlan(scheduledAt, nowMillis, clampedOffset)
                }
            }
            RepeatState.PRE_ALERT -> computePlanAfterPreAlert(scheduledAt, nowMillis)
            RepeatState.ALERTING, RepeatState.REPEATING -> {
                if (nowMillis < scheduledAt) {
                    computeInitialPlan(scheduledAt, nowMillis, clampedOffset)
                } else {
                    val lastFiredOrScheduled = (reminder.nextAlertAtMillis ?: (scheduledAt + REPEAT_INTERVAL_MILLIS)) - REPEAT_INTERVAL_MILLIS
                    computeNextRepeatPlan(maxOf(scheduledAt, lastFiredOrScheduled), nowMillis)
                }
            }
            RepeatState.SNOOZED -> {
                val target = reminder.nextAlertAtMillis ?: (nowMillis + 1_000L)
                if (nowMillis >= target) {
                    ScheduledAlarmPlan(
                        phase = AlarmPhase.MAIN_ALERT,
                        triggerAtMillis = nowMillis + 1_000L,
                        nextRepeatState = RepeatState.SNOOZED
                    )
                } else {
                    computeInitialPlan(target, nowMillis, clampedOffset).copy(nextRepeatState = RepeatState.SNOOZED)
                }
            }
            RepeatState.PAUSED, RepeatState.COMPLETED -> null
        }.let { plan ->
            if (reminder.repeatState == RepeatState.PRE_ALERT && nowMillis >= scheduledAt && preAlertAt < nowMillis) {
                ScheduledAlarmPlan(
                    phase = AlarmPhase.MAIN_ALERT,
                    triggerAtMillis = nowMillis + 1_000L,
                    nextRepeatState = RepeatState.IDLE
                )
            } else {
                plan
            }
        }
    }
}
