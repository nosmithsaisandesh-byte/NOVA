package com.nosmith.nova.domain.intelligence

import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.domain.scheduler.AlarmPhase
import com.nosmith.nova.domain.scheduler.ReminderScheduleCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NovaOverdriveTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 26, 10, 0, 0, 0, ist)

    @Test
    fun `grandmother third-person reminder normalizes cleanly without Reminder Remind echo`() {
        val res = NovaIntelligenceEngine.interpret("Remind my grandmother I love her at 6 PM.", now).interpretation
        assertTrue(res.isComplete)
        assertEquals("Tell my grandmother I love her", res.cleanTaskTitle)
        assertEquals("I'll remind you to tell your grandmother you love her at 6 PM.", res.spokenResponse)

        val perspective = NovaOnnxNluEngine.buildPerspectiveTexts(
            originalTranscript = "Remind my grandmother I love her at 6 PM.",
            storedTask = res.cleanTaskTitle!!,
            formattedTime = "6 PM"
        )
        assertEquals("Tell my grandmother I love her", perspective.storedTask)
        assertFalse(perspective.alarmAnnouncement.contains("Remind ", ignoreCase = true))
        assertFalse(perspective.alarmAnnouncement.contains("Reminder. Reminder.", ignoreCase = true))
        assertEquals("I'll remind you to tell your grandmother you love her at 6 PM.", perspective.assistantConfirmation)
        assertEquals("Reminder. Tell your grandmother you love her.", perspective.alarmAnnouncement)
    }

    @Test
    fun `custom wake phrase strips only at opening and preserves assistant name in task`() {
        val customWakeOnly = NovaIntelligenceEngine.interpret(
            rawText = "Hey Jarvis",
            now = now,
            assistantName = "Jarvis",
            wakePhrase = "Hey Jarvis"
        ).interpretation
        assertEquals(NovaIntent.WAKE_ONLY, customWakeOnly.intent)

        val customCmd = NovaIntelligenceEngine.interpret(
            rawText = "Hey Jarvis, remind me to call Amma at 7 PM.",
            now = now,
            assistantName = "Jarvis",
            wakePhrase = "Hey Jarvis"
        ).interpretation
        assertTrue(customCmd.isComplete)
        assertEquals("Call Amma", customCmd.cleanTaskTitle)

        // Assistant name inside task must be preserved!
        val keepNova = NovaIntelligenceEngine.interpret(
            rawText = "Hey Jarvis, remind me to ask Nova about the project at 6 PM.",
            now = now,
            assistantName = "Jarvis",
            wakePhrase = "Hey Jarvis"
        ).interpretation
        assertTrue(keepNova.isComplete)
        assertEquals("Ask Nova about the project", keepNova.cleanTaskTitle)

        val aboutNova = NovaIntelligenceEngine.interpret(
            rawText = "Remind me about Nova at 5 PM.",
            now = now
        ).interpretation
        assertTrue(aboutNova.isComplete)
        assertEquals("Nova", aboutNova.cleanTaskTitle)
    }

    @Test
    fun `telugu and hindi relative phrases parse cleanly without translating task`() {
        val te = NovaIntelligenceEngine.interpret("20 నిమిషాల్లో కాల్ Amma గుర్తు చేయి", now).interpretation
        assertTrue(te.isComplete)
        assertEquals(now.plusMinutes(20), te.scheduledDateTime)

        val hi = NovaIntelligenceEngine.interpret("15 मिनट में मीटिंग याद दिलाना", now).interpretation
        assertTrue(hi.isComplete)
        assertEquals(now.plusMinutes(15), hi.scheduledDateTime)
    }

    @Test
    fun `snoozed reminder reconciles single snoozed alarm without duplication`() {
        val baseMillis = now.toInstant().toEpochMilli()
        val snoozeTarget = baseMillis + 10 * 60_000L
        val snoozed = Reminder(
            id = 42L,
            title = "Call Amma",
            scheduledAtMillis = baseMillis - 60_000L, // original deadline already passed
            timezoneId = ist.id,
            createdAtMillis = baseMillis - 120_000L,
            isCompleted = false,
            nextAlertAtMillis = snoozeTarget,
            repeatState = RepeatState.SNOOZED,
            repeatCount = 1,
            scheduleGeneration = 2L,
            isEnabled = true
        )
        val plan = ReminderScheduleCalculator.reconcilePlan(snoozed, baseMillis)
        assertNotNull(plan)
        assertEquals(RepeatState.SNOOZED, plan!!.nextRepeatState)
        assertEquals(AlarmPhase.PRE_ALERT, plan.phase)
        assertEquals(snoozeTarget - ReminderScheduleCalculator.PRE_ALERT_OFFSET_MILLIS, plan.triggerAtMillis)
    }
}
