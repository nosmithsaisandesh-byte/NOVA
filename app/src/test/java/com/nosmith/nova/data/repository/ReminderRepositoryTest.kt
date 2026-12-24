package com.nosmith.nova.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nosmith.nova.audio.NovaSoundEngine
import com.nosmith.nova.data.db.NovaDatabase
import com.nosmith.nova.data.preferences.NovaPreferences
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.notification.NovaAnnouncer
import com.nosmith.nova.notification.NovaNotificationManager
import com.nosmith.nova.scheduler.ReminderScheduler
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderRepositoryTest {

    private lateinit var db: NovaDatabase
    private lateinit var repository: ReminderRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NovaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = NovaPreferences(context)
        prefs.setMasterEnabled(false) // Isolate DB + completion gate from AlarmManager side effects
        repository = ReminderRepository(
            appContext = context,
            dao = db.reminderDao(),
            scheduler = ReminderScheduler(context),
            notifications = NovaNotificationManager(context),
            announcer = NovaAnnouncer(context, prefs),
            soundEngine = NovaSoundEngine(prefs),
            haptics = NovaHapticsEngine(context, prefs),
            preferences = prefs
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `completeReminder rejects completion before scheduled time`() = runTest {
        val now = 1_900_000_000_000L
        val scheduled = now + 60_000L
        val created = repository.createReminder(
            title = "Carry food",
            scheduledAtMillis = scheduled,
            timezoneId = "Asia/Kolkata",
            nowMillis = now
        )

        val earlyResult = repository.completeReminder(created.id, nowMillis = scheduled - 1_000L)
        assertFalse(earlyResult)

        val stillPending = repository.getReminderById(created.id)!!
        assertFalse(stillPending.isCompleted)
        assertEquals(RepeatState.IDLE, stillPending.repeatState)

        val dueResult = repository.completeReminder(created.id, nowMillis = scheduled)
        assertTrue(dueResult)

        val completed = repository.getReminderById(created.id)!!
        assertTrue(completed.isCompleted)
        assertEquals(RepeatState.COMPLETED, completed.repeatState)
    }

    @Test
    fun `terminateReminder cancels before scheduled time`() = runTest {
        val now = 1_900_000_000_000L
        val scheduled = now + 300_000L
        val created = repository.createReminder(
            title = "Carry food",
            scheduledAtMillis = scheduled,
            timezoneId = "Asia/Kolkata",
            nowMillis = now
        )
        repository.terminateReminder(created.id)
        val after = repository.getReminderById(created.id)
        org.junit.Assert.assertNull(after)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `createReminder rejects past timestamp`() = runTest {
        val now = 1_900_000_000_000L
        repository.createReminder(
            title = "Past task",
            scheduledAtMillis = now - 5_000L,
            timezoneId = "Asia/Kolkata",
            nowMillis = now
        )
    }
}
