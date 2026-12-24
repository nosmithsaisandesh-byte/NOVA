package com.nosmith.nova.domain.scheduler

import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleCalculatorTest {

    private val kolkata = ZoneId.of("Asia/Kolkata")

    @Test
    fun `7_40 PM Asia_Kolkata schedules pre-alert at 7_39_45 PM and main alert at exact 7_40 PM`() {
        val now = ZonedDateTime.of(2026, 12, 24, 19, 30, 0, 0, kolkata)
        val scheduled = ZonedDateTime.of(2026, 12, 24, 19, 40, 0, 0, kolkata)
        val scheduledMs = scheduled.toInstant().toEpochMilli()
        val nowMs = now.toInstant().toEpochMilli()

        val initial = ReminderScheduleCalculator.computeInitialPlan(scheduledMs, nowMs)
        assertEquals(AlarmPhase.PRE_ALERT, initial.phase)
        assertEquals(scheduledMs - 15_000L, initial.triggerAtMillis)

        val main = ReminderScheduleCalculator.computePlanAfterPreAlert(scheduledMs, initial.triggerAtMillis)
        assertEquals(AlarmPhase.MAIN_ALERT, main.phase)
        assertEquals(scheduledMs, main.triggerAtMillis)
        assertTrue(main.triggerAtMillis >= scheduledMs)

        val repeat1 = ReminderScheduleCalculator.computeNextRepeatPlan(scheduledMs, scheduledMs)
        assertEquals(AlarmPhase.REPEAT_ALERT, repeat1.phase)
        assertEquals(scheduledMs + 120_000L, repeat1.triggerAtMillis)
    }

    @Test
    fun `7_40 AM and midnight_date crossing preserve exact canonical epoch millis`() {
        val beforeMidnight = ZonedDateTime.of(2026, 12, 31, 23, 59, 0, 0, kolkata)
        val nextDay740Am = ZonedDateTime.of(2027, 1, 1, 7, 40, 0, 0, kolkata)
        val plan = ReminderScheduleCalculator.computeInitialPlan(
            nextDay740Am.toInstant().toEpochMilli(),
            beforeMidnight.toInstant().toEpochMilli()
        )
        assertEquals(AlarmPhase.PRE_ALERT, plan.phase)
        assertEquals(nextDay740Am.toInstant().toEpochMilli() - 15_000L, plan.triggerAtMillis)
    }

    @Test
    fun `initial plan skips pre-alert if under 15 seconds away and never fires early`() {
        val now = 1_000_000L
        val due = now + 10_000L
        val plan = ReminderScheduleCalculator.computeInitialPlan(due, now)

        assertEquals(AlarmPhase.MAIN_ALERT, plan.phase)
        assertEquals(due, plan.triggerAtMillis)
    }

    @Test
    fun `repeat plan advances in 2 minute intervals past now`() {
        val anchor = 1_000_000L
        val now = anchor + 250_000L // 4m10s later
        val plan = ReminderScheduleCalculator.computeNextRepeatPlan(anchor, now)

        assertEquals(AlarmPhase.REPEAT_ALERT, plan.phase)
        assertEquals(anchor + 360_000L, plan.triggerAtMillis) // +6m
        assertEquals(RepeatState.REPEATING, plan.nextRepeatState)
    }

    @Test
    fun `reconcilePlan returns null when completed or disabled`() {
        val completed = Reminder(
            id = 1L,
            title = "Done task",
            scheduledAtMillis = 2_000_000L,
            timezoneId = "Asia/Kolkata",
            createdAtMillis = 1_000_000L,
            isCompleted = true,
            repeatState = RepeatState.COMPLETED
        )
        assertNull(ReminderScheduleCalculator.reconcilePlan(completed, 1_500_000L))

        val disabled = completed.copy(
            isCompleted = false,
            repeatState = RepeatState.PAUSED,
            isEnabled = false
        )
        assertNull(ReminderScheduleCalculator.reconcilePlan(disabled, 1_500_000L))
    }

    @Test
    fun `reconcilePlan triggers immediate main alert if missed during power off`() {
        val now = 2_100_000L
        val missed = Reminder(
            id = 2L,
            title = "Missed task",
            scheduledAtMillis = 2_000_000L,
            timezoneId = "Asia/Kolkata",
            createdAtMillis = 1_000_000L,
            isCompleted = false,
            repeatState = RepeatState.IDLE,
            isEnabled = true
        )
        val plan = ReminderScheduleCalculator.reconcilePlan(missed, now)
        assertNotNull(plan)
        assertEquals(AlarmPhase.MAIN_ALERT, plan!!.phase)
        assertEquals(now + 1_000L, plan.triggerAtMillis)
    }
}
