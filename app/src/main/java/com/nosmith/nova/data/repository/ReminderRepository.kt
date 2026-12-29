package com.nosmith.nova.data.repository

import android.content.Context
import com.nosmith.nova.audio.NovaSoundEngine
import com.nosmith.nova.data.db.ReminderDao
import com.nosmith.nova.data.db.ReminderEntity
import com.nosmith.nova.data.preferences.NovaPreferences
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.domain.scheduler.ReminderScheduleCalculator
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.notification.NovaAnnouncer
import com.nosmith.nova.notification.NovaNotificationManager
import com.nosmith.nova.scheduler.NovaAlertService
import com.nosmith.nova.scheduler.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single source of truth coordinating Room persistence, AlarmManager scheduling,
 * and notification cancellation.
 */
class ReminderRepository(
    private val appContext: Context,
    private val dao: ReminderDao,
    private val scheduler: ReminderScheduler,
    private val notifications: NovaNotificationManager,
    private val announcer: NovaAnnouncer,
    private val soundEngine: NovaSoundEngine,
    private val haptics: NovaHapticsEngine,
    private val preferences: NovaPreferences
) {
    fun observeAllReminders(): Flow<List<Reminder>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeActiveAlert(): Flow<Reminder?> =
        dao.observeActiveAlert().map { it?.toDomain() }

    suspend fun getReminderById(id: Long): Reminder? =
        dao.getById(id)?.toDomain()

    suspend fun createReminder(
        title: String,
        scheduledAtMillis: Long,
        timezoneId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Reminder {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Reminder title cannot be blank." }
        require(scheduledAtMillis > nowMillis) { "Scheduled time must be in the future." }

        val preAlertMs = preferences.getPreAlertSeconds() * 1_000L
        val plan = ReminderScheduleCalculator.computeInitialPlan(scheduledAtMillis, nowMillis, preAlertMs)
        val initialEntity = ReminderEntity(
            title = cleanTitle,
            scheduledAtMillis = scheduledAtMillis,
            timezoneId = timezoneId,
            createdAtMillis = nowMillis,
            isCompleted = false,
            nextAlertAtMillis = plan.triggerAtMillis,
            repeatState = RepeatState.IDLE.name,
            repeatCount = 0,
            scheduleGeneration = 1L,
            isEnabled = true
        )

        val generatedId = dao.insert(initialEntity)
        val persisted = initialEntity.copy(id = generatedId).toDomain()

        if (preferences.isMasterEnabled()) {
            scheduler.schedule(persisted.id, persisted.scheduleGeneration, plan)
        }
        return persisted
    }

    suspend fun updateReminder(
        id: Long,
        title: String,
        scheduledAtMillis: Long,
        timezoneId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Reminder? {
        val existing = dao.getById(id) ?: return null
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Reminder title cannot be blank." }

        scheduler.cancelAllForReminder(id)
        notifications.cancelReminderNotification(id)

        val nextGen = existing.scheduleGeneration + 1L
        val preAlertMs = preferences.getPreAlertSeconds() * 1_000L
        val plan = ReminderScheduleCalculator.computeInitialPlan(scheduledAtMillis, nowMillis, preAlertMs)
        val updated = existing.copy(
            title = cleanTitle,
            scheduledAtMillis = scheduledAtMillis,
            timezoneId = timezoneId,
            isCompleted = false,
            completedAtMillis = null,
            nextAlertAtMillis = plan.triggerAtMillis,
            repeatState = RepeatState.IDLE.name,
            repeatCount = 0,
            scheduleGeneration = nextGen,
            isEnabled = true
        )
        dao.update(updated)

        if (preferences.isMasterEnabled()) {
            scheduler.schedule(id, nextGen, plan)
        }
        return updated.toDomain()
    }

    suspend fun setReminderEnabled(
        id: Long,
        enabled: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val existing = dao.getById(id) ?: return
        if (existing.isCompleted) return

        val nextGen = existing.scheduleGeneration + 1L
        if (!enabled) {
            scheduler.cancelAllForReminder(id)
            notifications.cancelReminderNotification(id)
            dao.update(
                existing.copy(
                    isEnabled = false,
                    repeatState = RepeatState.PAUSED.name,
                    nextAlertAtMillis = null,
                    scheduleGeneration = nextGen
                )
            )
        } else {
            val preAlertMs = preferences.getPreAlertSeconds() * 1_000L
            val plan = ReminderScheduleCalculator.computeInitialPlan(existing.scheduledAtMillis, nowMillis, preAlertMs)
            val updated = existing.copy(
                isEnabled = true,
                repeatState = RepeatState.IDLE.name,
                nextAlertAtMillis = plan.triggerAtMillis,
                scheduleGeneration = nextGen
            )
            dao.update(updated)
            if (preferences.isMasterEnabled()) {
                scheduler.schedule(id, nextGen, plan)
            }
        }
    }

    /**
     * Snoozes an active/pending reminder by 5, 10, 15, 20, 25, or 30 minutes
     * without duplicating the reminder row or losing its original title.
     */
    suspend fun snoozeReminder(
        id: Long,
        minutes: Int = 10,
        nowMillis: Long = System.currentTimeMillis()
    ): Reminder? {
        require(minutes in listOf(5, 10, 15, 20, 25, 30)) { "Snooze must be 5–30 minutes in 5m steps." }
        val existing = dao.getById(id) ?: return null
        if (existing.isCompleted) return null

        scheduler.cancelAllForReminder(id)
        notifications.cancelReminderNotification(id)
        announcer.stop()
        soundEngine.stop()
        haptics.cancel()
        NovaAlertService.stop(appContext)

        val snoozeTargetMillis = nowMillis + minutes * 60_000L
        val nextGen = existing.scheduleGeneration + 1L
        val preAlertMs = preferences.getPreAlertSeconds() * 1_000L
        val plan = ReminderScheduleCalculator.computeInitialPlan(snoozeTargetMillis, nowMillis, preAlertMs)
        val updated = existing.copy(
            isEnabled = true,
            repeatState = RepeatState.SNOOZED.name,
            nextAlertAtMillis = snoozeTargetMillis,
            scheduleGeneration = nextGen
        )
        dao.update(updated)

        if (preferences.isMasterEnabled()) {
            scheduler.schedule(id, nextGen, plan)
        }
        return updated.toDomain()
    }

    suspend fun completeReminder(
        id: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = dao.getById(id) ?: return false
        scheduler.cancelAllForReminder(id)
        notifications.cancelReminderNotification(id)
        announcer.stop()
        soundEngine.stop()
        haptics.cancel()
        NovaAlertService.stop(appContext)

        dao.update(
            existing.copy(
                isCompleted = true,
                completedAtMillis = nowMillis,
                nextAlertAtMillis = null,
                repeatState = RepeatState.COMPLETED.name,
                scheduleGeneration = existing.scheduleGeneration + 1L
            )
        )
        return true
    }

    /**
     * Cancels/terminates a reminder before its scheduled time (or while active),
     * clearing all pending pre-alert, main, and repeat alarms + notifications.
     */
    suspend fun terminateReminder(id: Long) {
        scheduler.cancelAllForReminder(id)
        notifications.cancelReminderNotification(id)
        announcer.stop()
        soundEngine.stop()
        haptics.cancel()
        NovaAlertService.stop(appContext)
        dao.deleteById(id)
    }

    suspend fun deleteReminder(id: Long) {
        terminateReminder(id)
    }

    suspend fun clearCompleted() {
        dao.clearCompleted()
    }

    suspend fun setMasterSystemEnabled(enabled: Boolean, nowMillis: Long = System.currentTimeMillis()) {
        preferences.setMasterEnabled(enabled)
        if (!enabled) {
            val active = dao.getAllActiveForScheduling()
            active.forEach { entity ->
                scheduler.cancelAllForReminder(entity.id)
                notifications.cancelReminderNotification(entity.id)
            }
        } else {
            reconcileAllPending(nowMillis)
        }
    }

    suspend fun reconcileAllPending(nowMillis: Long = System.currentTimeMillis()) {
        if (!preferences.isMasterEnabled()) return
        val active = dao.getAllActiveForScheduling()
        active.forEach { entity ->
            val domain = entity.toDomain()
            val preAlertMs = preferences.getPreAlertSeconds() * 1_000L
            val plan = ReminderScheduleCalculator.reconcilePlan(domain, nowMillis, preAlertMs)
            if (plan != null) {
                val nextGen = entity.scheduleGeneration + 1L
                dao.update(
                    entity.copy(
                        nextAlertAtMillis = plan.triggerAtMillis,
                        scheduleGeneration = nextGen
                    )
                )
                scheduler.schedule(entity.id, nextGen, plan)
            }
        }
    }
}
