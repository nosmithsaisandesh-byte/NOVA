package com.nosmith.nova.domain.scheduler

import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderScheduleCalculatorTest {

    @Test
    fun `initial plan schedules pre-alert 15 seconds before deadline`() {
        val now = 1_000_000L
        val due = now + 60_000L
        val plan = ReminderScheduleCalculator.computeInitialPlan(due, now)

        assertEquals(AlarmPhase.PRE_ALERT, plan.phase)
        assertEquals(due - 15_000L, plan.triggerAtMillis)
    }

    @Test
    fun `initial plan skips pre-alert if under 15 seconds away`() {
        val now = 1_000_000L
        val due = now + 10_000L
        val plan = ReminderScheduleCalculator.computeInitialPlan(due, now)

        assertEquals(AlarmPhase.MAIN_ALERT, plan.phase)
        assertEquals(due, plan.triggerAtMillis)
    }

    @Test
    fun `repeat plan advances in 2 minute intervals past now`() {
        val anchor = 1_000_000L
        val now = anchor + 250_000L // 4m10s later (device was asleep)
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
            timezoneId = "UTC",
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
            timezoneId = "UTC",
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
