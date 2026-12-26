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
 * preAlertAt = scheduledAt - 15_000
 * mainAlertAt = scheduledAt
 * repeatAt = anchor + 120_000 (every 2 minutes until DONE or TERMINATE)
 */
object ReminderScheduleCalculator {
    const val PRE_ALERT_OFFSET_MILLIS: Long = 15_000L
    const val REPEAT_INTERVAL_MILLIS: Long = 120_000L

    fun computeInitialPlan(
        scheduledAtMillis: Long,
        nowMillis: Long
    ): ScheduledAlarmPlan {
        val preAlertAt = scheduledAtMillis - PRE_ALERT_OFFSET_MILLIS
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
        nowMillis: Long
    ): ScheduledAlarmPlan? {
        if (reminder.isCompleted || !reminder.isEnabled || reminder.repeatState == RepeatState.COMPLETED) {
            return null
        }

        val scheduledAt = reminder.scheduledAtMillis
        val preAlertAt = scheduledAt - PRE_ALERT_OFFSET_MILLIS

        return when (reminder.repeatState) {
            RepeatState.IDLE -> {
                if (nowMillis >= scheduledAt) {
                    ScheduledAlarmPlan(
                        phase = AlarmPhase.MAIN_ALERT,
                        triggerAtMillis = nowMillis + 1_000L,
                        nextRepeatState = RepeatState.IDLE
                    )
                } else {
                    computeInitialPlan(scheduledAt, nowMillis)
                }
            }
            RepeatState.PRE_ALERT -> computePlanAfterPreAlert(scheduledAt, nowMillis)
            RepeatState.ALERTING, RepeatState.REPEATING -> {
                if (nowMillis < scheduledAt) {
                    computeInitialPlan(scheduledAt, nowMillis)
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
                    computeInitialPlan(target, nowMillis).copy(nextRepeatState = RepeatState.SNOOZED)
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
