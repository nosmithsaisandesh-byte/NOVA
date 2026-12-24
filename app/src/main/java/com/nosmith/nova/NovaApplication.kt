package com.nosmith.nova

import android.app.Application
import com.nosmith.nova.data.db.NovaDatabase
import com.nosmith.nova.data.preferences.NovaPreferences
import com.nosmith.nova.data.repository.ReminderRepository
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.notification.NovaAnnouncer
import com.nosmith.nova.notification.NovaNotificationManager
import com.nosmith.nova.scheduler.ReminderScheduler

class NovaApplication : Application() {

    lateinit var database: NovaDatabase
        private set
    lateinit var preferences: NovaPreferences
        private set
    lateinit var haptics: NovaHapticsEngine
        private set
    lateinit var scheduler: ReminderScheduler
        private set
    lateinit var notifications: NovaNotificationManager
        private set
    lateinit var announcer: NovaAnnouncer
        private set
    lateinit var repository: ReminderRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = NovaDatabase.getInstance(this)
        preferences = NovaPreferences(this)
        haptics = NovaHapticsEngine(this)
        scheduler = ReminderScheduler(this)
        notifications = NovaNotificationManager(this)
        notifications.ensureChannels()
        announcer = NovaAnnouncer(this, preferences)
        announcer.warmup()
        repository = ReminderRepository(
            appContext = this,
            dao = database.reminderDao(),
            scheduler = scheduler,
            notifications = notifications,
            announcer = announcer,
            preferences = preferences
        )
    }

    override fun onTerminate() {
        announcer.shutdown()
        super.onTerminate()
    }
}
