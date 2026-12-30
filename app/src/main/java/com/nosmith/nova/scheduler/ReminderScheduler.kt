package com.nosmith.nova.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.nosmith.nova.domain.scheduler.AlarmPhase
import com.nosmith.nova.domain.scheduler.ScheduledAlarmPlan
import com.nosmith.nova.ui.alert.ReminderAlertActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Schedules and cancels exact AlarmManager triggers for NOVA reminders.
 */
class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(
        reminderId: Long,
        scheduleGeneration: Long,
        plan: ScheduledAlarmPlan
    ) {
        // Clear any stale phase intents for this reminder before setting the next trigger.
        cancelAllForReminder(reminderId)

        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_GENERATION, scheduleGeneration)
            putExtra(EXTRA_PHASE, plan.phase.name)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(reminderId, plan.phase),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedTrigger = Instant.ofEpochMilli(plan.triggerAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        Log.i(
            "NovaScheduler",
            "Scheduling id=$reminderId gen=$scheduleGeneration phase=${plan.phase} " +
                "triggerAtMillis=${plan.triggerAtMillis} local=$formattedTrigger tz=${ZoneId.systemDefault().id}"
        )

        if (canScheduleExactAlarms()) {
            if (plan.phase == AlarmPhase.MAIN_ALERT || plan.phase == AlarmPhase.REPEAT_ALERT) {
                val showIntent = Intent(context, ReminderAlertActivity::class.java).apply {
                    putExtra(EXTRA_REMINDER_ID, reminderId)
                }
                val showPending = PendingIntent.getActivity(
                    context,
                    requestCodeFor(reminderId, plan.phase) + 500_000,
                    showIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(plan.triggerAtMillis, showPending),
                    pendingIntent
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    plan.triggerAtMillis,
                    pendingIntent
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                plan.triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun cancelAllForReminder(reminderId: Long) {
        AlarmPhase.entries.forEach { phase ->
            val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ACTION_TRIGGER_ALARM
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCodeFor(reminderId, phase),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    private fun requestCodeFor(reminderId: Long, phase: AlarmPhase): Int {
        val base = (reminderId % 100_000_000L).toInt() * 10
        return base + when (phase) {
            AlarmPhase.PRE_ALERT -> 1
            AlarmPhase.MAIN_ALERT -> 2
            AlarmPhase.REPEAT_ALERT -> 3
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.nosmith.nova.action.TRIGGER_ALARM"
        const val ACTION_COMPLETE_REMINDER = "com.nosmith.nova.action.COMPLETE_REMINDER"
        const val ACTION_SNOOZE_5M = "com.nosmith.nova.action.SNOOZE_5M"
        const val ACTION_TERMINATE_REMINDER = "com.nosmith.nova.action.TERMINATE_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_GENERATION = "extra_generation"
        const val EXTRA_PHASE = "extra_phase"
    }
}
