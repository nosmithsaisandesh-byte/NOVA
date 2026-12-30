package com.nosmith.nova.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.audio.NovaSoundEffect
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.domain.scheduler.AlarmPhase
import com.nosmith.nova.domain.scheduler.ReminderScheduleCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Executes pre-alert, main alert, 2-minute repeat alerts, and notification DONE actions.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? NovaApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ReminderScheduler.ACTION_COMPLETE_REMINDER -> {
                        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
                        if (reminderId > 0L) {
                            app.repository.completeReminder(reminderId)
                        }
                    }

                    ReminderScheduler.ACTION_SNOOZE_5M -> {
                        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
                        if (reminderId > 0L) {
                            app.repository.snoozeReminder(reminderId, 5)
                        }
                    }

                    ReminderScheduler.ACTION_TERMINATE_REMINDER -> {
                        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
                        if (reminderId > 0L) {
                            app.repository.terminateReminder(reminderId)
                        }
                    }

                    ReminderScheduler.ACTION_TRIGGER_ALARM -> {
                        handleTrigger(app, intent)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleTrigger(app: NovaApplication, intent: Intent) {
        if (!app.preferences.isMasterEnabled()) return

        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
        val intentGeneration = intent.getLongExtra(ReminderScheduler.EXTRA_GENERATION, -1L)
        val phaseName = intent.getStringExtra(ReminderScheduler.EXTRA_PHASE) ?: return
        val phase = runCatching { AlarmPhase.valueOf(phaseName) }.getOrNull() ?: return

        if (reminderId <= 0L) return

        val dao = app.database.reminderDao()
        val entity = dao.getById(reminderId) ?: return

        // Duplicate / stale alarm guard
        if (entity.isCompleted || !entity.isEnabled || entity.scheduleGeneration != intentGeneration) {
            return
        }

        val now = System.currentTimeMillis()

        when (phase) {
            AlarmPhase.PRE_ALERT -> {
                val mainPlan = ReminderScheduleCalculator.computePlanAfterPreAlert(
                    scheduledAtMillis = entity.scheduledAtMillis,
                    nowMillis = now
                )
                val updated = entity.copy(
                    repeatState = RepeatState.PRE_ALERT.name,
                    nextAlertAtMillis = mainPlan.triggerAtMillis
                )
                dao.update(updated)
                app.scheduler.schedule(entity.id, entity.scheduleGeneration, mainPlan)
                app.notifications.showReminderAlert(updated.toDomain(), AlarmPhase.PRE_ALERT)
                NovaAlertService.start(app, entity.id, AlarmPhase.PRE_ALERT)
                Log.i("NovaAlarmReceiver", "PRE_ALERT fired for id=${entity.id}")
            }

            AlarmPhase.MAIN_ALERT, AlarmPhase.REPEAT_ALERT -> {
                val nextRepeatCount = if (phase == AlarmPhase.MAIN_ALERT) 0 else entity.repeatCount + 1
                val nextState = if (phase == AlarmPhase.MAIN_ALERT) RepeatState.ALERTING else RepeatState.REPEATING
                val anchor = if (phase == AlarmPhase.MAIN_ALERT) {
                    maxOf(entity.scheduledAtMillis, now)
                } else {
                    now
                }
                val repeatPlan = ReminderScheduleCalculator.computeNextRepeatPlan(
                    anchorMillis = anchor,
                    nowMillis = now
                )

                val updated = entity.copy(
                    repeatState = nextState.name,
                    repeatCount = nextRepeatCount,
                    nextAlertAtMillis = repeatPlan.triggerAtMillis
                )
                dao.update(updated)
                app.scheduler.schedule(entity.id, entity.scheduleGeneration, repeatPlan)
                NovaAlertService.start(app, entity.id, phase)
            }
        }
    }
}
