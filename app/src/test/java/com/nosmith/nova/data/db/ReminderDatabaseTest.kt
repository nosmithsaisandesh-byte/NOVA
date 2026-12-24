package com.nosmith.nova.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nosmith.nova.domain.model.RepeatState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderDatabaseTest {

    private lateinit var db: NovaDatabase
    private lateinit var dao: ReminderDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NovaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.reminderDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `persists reminder and transitions to completed`() = runTest {
        val id = dao.insert(
            ReminderEntity(
                title = "Carry maths book",
                scheduledAtMillis = 1_900_000_000_000L,
                timezoneId = "Asia/Kolkata",
                createdAtMillis = 1_800_000_000_000L,
                repeatState = RepeatState.ALERTING.name,
                scheduleGeneration = 1L
            )
        )

        val alerting = dao.observeActiveAlert().first()
        assertNotNull(alerting)
        assertEquals("Carry maths book", alerting!!.title)

        dao.update(
            alerting.copy(
                isCompleted = true,
                completedAtMillis = 1_900_000_010_000L,
                repeatState = RepeatState.COMPLETED.name,
                nextAlertAtMillis = null,
                scheduleGeneration = alerting.scheduleGeneration + 1L
            )
        )

        val afterComplete = dao.getById(id)!!
        assertTrue(afterComplete.isCompleted)
        assertEquals(2L, afterComplete.scheduleGeneration)
        assertNull(dao.observeActiveAlert().first())
    }
}
