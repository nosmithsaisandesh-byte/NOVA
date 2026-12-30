package com.nosmith.nova.domain.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NovaIntelligenceEngineTest {

    private val istZone = ZoneId.of("Asia/Kolkata")
    private val fixedNow = ZonedDateTime.of(2026, 12, 25, 9, 0, 0, 0, istZone)

    @Test
    fun `contextual time resolution picks next future occurrence without AM PM`() {
        // 1:00 PM + "4:30" -> 4:30 PM TODAY (must not schedule 4:30 AM)
        val onePm = ZonedDateTime.of(2026, 12, 25, 13, 0, 0, 0, istZone)
        val r1 = NovaIntelligenceEngine.interpret("Set a reminder for 4:30 for business meeting.", onePm).interpretation
        assertTrue(r1.isComplete)
        assertEquals(java.time.LocalDate.of(2026, 12, 25), r1.scheduledDate)
        assertEquals(java.time.LocalTime.of(16, 30), r1.scheduledTime)

        // 5:00 PM + "4:30" -> 4:30 AM TOMORROW
        val fivePm = ZonedDateTime.of(2026, 12, 25, 17, 0, 0, 0, istZone)
        val r2 = NovaIntelligenceEngine.interpret("Set a reminder for 4:30 for business meeting.", fivePm).interpretation
        assertTrue(r2.isComplete)
        assertEquals(java.time.LocalDate.of(2026, 12, 26), r2.scheduledDate)
        assertEquals(java.time.LocalTime.of(4, 30), r2.scheduledTime)

        // 10:00 AM + "11:15" -> 11:15 AM TODAY
        val tenAm = ZonedDateTime.of(2026, 12, 25, 10, 0, 0, 0, istZone)
        val r3 = NovaIntelligenceEngine.interpret("Set a reminder at 11:15 for standup.", tenAm).interpretation
        assertTrue(r3.isComplete)
        assertEquals(java.time.LocalDate.of(2026, 12, 25), r3.scheduledDate)
        assertEquals(java.time.LocalTime.of(11, 15), r3.scheduledTime)

        // 11:30 PM + "12:30" -> 12:30 AM TOMORROW
        val lateNight = ZonedDateTime.of(2026, 12, 25, 23, 30, 0, 0, istZone)
        val r4 = NovaIntelligenceEngine.interpret("Set a reminder at 12:30 for check server.", lateNight).interpretation
        assertTrue(r4.isComplete)
        assertEquals(java.time.LocalDate.of(2026, 12, 26), r4.scheduledDate)
        assertEquals(java.time.LocalTime.of(0, 30), r4.scheduledTime)
    }

    @Test
    fun `explicit future date without AM PM asks clarification`() {
        val turn = NovaIntelligenceEngine.interpret("Set a reminder at 6 tomorrow for business meeting.", fixedNow)
        val res = turn.interpretation
        assertEquals(NovaIntent.CREATE_REMINDER, res.intent)
        assertEquals("Business meeting", res.cleanTaskTitle)
        assertFalse(res.isComplete)
        assertTrue(MissingField.AM_PM in res.missingFields)
        assertTrue(res.spokenResponse.contains("6 AM or 6 PM"))
        assertNotNull(turn.updatedContext)
    }

    @Test
    fun `multi turn conversation resolves missing time and AM PM cleanly`() {
        val t1 = NovaIntelligenceEngine.interpret("Remind me about the business meeting.", fixedNow, null, 1_000L)
        assertFalse(t1.interpretation.isComplete)
        assertEquals("Business meeting", t1.interpretation.cleanTaskTitle)
        assertTrue(MissingField.TIME in t1.interpretation.missingFields)

        val t2 = NovaIntelligenceEngine.interpret("At 6.", fixedNow, t1.updatedContext, 5_000L)
        assertFalse(t2.interpretation.isComplete)
        assertTrue(MissingField.AM_PM in t2.interpretation.missingFields)

        val t3 = NovaIntelligenceEngine.interpret("PM.", fixedNow, t2.updatedContext, 9_000L)
        assertTrue(t3.interpretation.isComplete)
        assertEquals("Business meeting", t3.interpretation.cleanTaskTitle)
        assertEquals(18, t3.interpretation.scheduledDateTime?.hour)
        assertNull(t3.updatedContext)
    }

    @Test
    fun `supports corrections rename tomorrow time change and cancel`() {
        val t1 = NovaIntelligenceEngine.interpret("Remind me about the business meeting.", fixedNow, null, 1_000L)
        val t2 = NovaIntelligenceEngine.interpret("Actually, call it client meeting.", fixedNow, t1.updatedContext, 3_000L)
        assertEquals("Client meeting", t2.interpretation.cleanTaskTitle)

        val t3 = NovaIntelligenceEngine.interpret("Change it to tomorrow.", fixedNow, t2.updatedContext, 5_000L)
        assertEquals(fixedNow.toLocalDate().plusDays(1), t3.interpretation.scheduledDate)

        val t4 = NovaIntelligenceEngine.interpret("Cancel that.", fixedNow, t3.updatedContext, 7_000L)
        assertEquals(NovaIntent.CANCEL_PENDING, t4.interpretation.intent)
        assertNull(t4.updatedContext)
    }

    @Test
    fun `handles relative durations tonight recurrence context and possessive tomorrow`() {
        val rel1 = NovaIntelligenceEngine.interpret("Remind me to call dad in 20 minutes.", fixedNow).interpretation
        assertTrue(rel1.isComplete)
        assertEquals("Call dad", rel1.cleanTaskTitle)
        assertEquals(fixedNow.plusMinutes(20), rel1.scheduledDateTime)

        val rel2 = NovaIntelligenceEngine.interpret("Remind me after 2 hours to check the oven.", fixedNow).interpretation
        assertTrue(rel2.isComplete)
        assertEquals("Check the oven", rel2.cleanTaskTitle)
        assertEquals(fixedNow.plusHours(2), rel2.scheduledDateTime)

        val tonight = NovaIntelligenceEngine.interpret("Remind me to submit the assignment at 8 tonight.", fixedNow).interpretation
        assertTrue(tonight.isComplete)
        assertEquals("Submit the assignment", tonight.cleanTaskTitle)
        assertEquals(20, tonight.scheduledDateTime?.hour)

        val recur = NovaIntelligenceEngine.interpret("Remind me every Monday to revise physics.", fixedNow).interpretation
        assertEquals("Revise physics", recur.cleanTaskTitle)
        assertEquals("WEEKLY:MONDAY", recur.recurrenceRule)
        assertFalse(recur.isComplete) // time not specified

        val ctx = NovaIntelligenceEngine.interpret("Remind me before leaving home to take my keys.", fixedNow).interpretation
        assertEquals("Take my keys", ctx.cleanTaskTitle)
        assertEquals("before leaving home", ctx.contextNote)
        assertFalse(ctx.isComplete)

        val poss = NovaIntelligenceEngine.interpret("Remind me at 6 PM to prepare for tomorrow's meeting.", fixedNow).interpretation
        assertTrue(poss.isComplete)
        assertEquals("Prepare for tomorrow's meeting", poss.cleanTaskTitle)
        assertEquals(fixedNow.toLocalDate(), poss.scheduledDate)
        assertEquals(18, poss.scheduledTime?.hour)

        val books = NovaIntelligenceEngine.interpret("Remind me to carry my books at 8 PM.", fixedNow).interpretation
        assertTrue(books.isComplete)
        assertEquals("Carry my books", books.cleanTaskTitle)
        assertEquals(20, books.scheduledTime?.hour)
    }

    @Test
    fun `verifies all 8 hotfix voice examples`() {
        val e1 = NovaIntelligenceEngine.interpret("Hey Nova, please set a reminder at 8:12 a.m. for deployment.", fixedNow).interpretation
        assertTrue(e1.isComplete)
        assertEquals("Deployment", e1.cleanTaskTitle)
        assertEquals(8, e1.scheduledTime?.hour)
        assertEquals(12, e1.scheduledTime?.minute)

        val e2 = NovaIntelligenceEngine.interpret("Hey Nova, remind me to study at 6 PM.", fixedNow).interpretation
        assertTrue(e2.isComplete)
        assertEquals("Study", e2.cleanTaskTitle)
        assertEquals(18, e2.scheduledTime?.hour)

        val e3 = NovaIntelligenceEngine.interpret("Set a reminder for tomorrow at 9 to submit my project.", fixedNow).interpretation
        assertFalse(e3.isComplete)
        assertEquals("Submit my project", e3.cleanTaskTitle)
        assertTrue(MissingField.AM_PM in e3.missingFields)

        val e4 = NovaIntelligenceEngine.interpret("Remind me to attend the business meeting in 30 minutes.", fixedNow).interpretation
        assertTrue(e4.isComplete)
        assertEquals("Attend the business meeting", e4.cleanTaskTitle)
        assertEquals(fixedNow.plusMinutes(30), e4.scheduledDateTime)

        val e5 = NovaIntelligenceEngine.interpret("Hey Nova, set a reminder to call Anand sir.", fixedNow).interpretation
        assertFalse(e5.isComplete)
        assertEquals("Call Anand sir", e5.cleanTaskTitle)
        assertTrue(MissingField.TIME in e5.missingFields)

        val e6 = NovaIntelligenceEngine.interpret("Actually change that to 8:30.", fixedNow).interpretation
        assertEquals(NovaIntent.UPDATE_EXISTING, e6.intent)
        assertEquals(30, e6.scheduledTime?.minute)

        val e7 = NovaIntelligenceEngine.interpret("Hey Nova.", fixedNow).interpretation
        assertEquals(NovaIntent.WAKE_ONLY, e7.intent)
        assertFalse(e7.isComplete)

        val e8 = NovaIntelligenceEngine.interpret("Remind me to deploy the website at 8:12 AM.", fixedNow).interpretation
        assertTrue(e8.isComplete)
        assertEquals("Deploy the website", e8.cleanTaskTitle)
        assertEquals(8, e8.scheduledTime?.hour)
        assertEquals(12, e8.scheduledTime?.minute)
    }

    @Test
    fun `handles cancel query wake only and expired context`() {
        val cancel = NovaIntelligenceEngine.interpret("Cancel my reminder about studying.", fixedNow).interpretation
        assertEquals(NovaIntent.CANCEL_EXISTING, cancel.intent)
        assertEquals("Studying", cancel.targetQuery)

        val query = NovaIntelligenceEngine.interpret("What reminders do I have today?", fixedNow).interpretation
        assertEquals(NovaIntent.QUERY_TODAY, query.intent)

        val wake = NovaIntelligenceEngine.interpret("Hey Nova", fixedNow).interpretation
        assertEquals(NovaIntent.WAKE_ONLY, wake.intent)
        assertFalse(wake.isComplete)

        // Expired context must NOT apply to a later unrelated utterance
        val t1 = NovaIntelligenceEngine.interpret("Remind me about the business meeting.", fixedNow, null, 1_000L)
        val afterExpiry = NovaIntelligenceEngine.interpret("PM", fixedNow, t1.updatedContext, 120_000L)
        assertFalse(afterExpiry.interpretation.isComplete)
    }

    @Test
    fun `evaluate intelligence dataset accuracy metrics`() {
        data class Case(val input: String, val expectedTask: String?, val expectComplete: Boolean)
        val dataset = listOf(
            Case("Set a reminder at 6 for business meeting.", "Business meeting", true),
            Case("Remind me to study at 6.", "Study", true),
            Case("Set a reminder for my business meeting tomorrow.", "My business meeting", false),
            Case("Remind me to call dad in 20 minutes.", "Call dad", true),
            Case("Remind me to submit the assignment at 8 tonight.", "Submit the assignment", true),
            Case("Remind me every Monday to revise physics.", "Revise physics", false),
            Case("Remind me after 2 hours to check the oven.", "Check the oven", true),
            Case("Remind me tomorrow morning to carry my documents.", "Carry my documents", false),
            Case("Remind me before leaving home to take my keys.", "Take my keys", false),
            Case("Remind me at 6 PM to prepare for tomorrow's meeting.", "Prepare for tomorrow's meeting", true),
            Case("Hey Nova", null, false)
        )

        var taskCorrect = 0
        var completionMatch = 0
        var falseCreations = 0
        for (c in dataset) {
            val res = NovaIntelligenceEngine.interpret(c.input, fixedNow).interpretation
            if (res.cleanTaskTitle == c.expectedTask) taskCorrect++
            if (res.isComplete == c.expectComplete) completionMatch++
            if (!c.expectComplete && res.isComplete) falseCreations++
        }
        println(
            "NOVA Intelligence Eval: taskAccuracy=$taskCorrect/${dataset.size}, " +
                "completenessAccuracy=$completionMatch/${dataset.size}, falseCreations=$falseCreations"
        )
        assertEquals(dataset.size, taskCorrect)
        assertEquals(dataset.size, completionMatch)
        assertEquals(0, falseCreations)
    }

    @Test
    fun `verifies hotfix 2 wake normalization and zero command echoing`() {
        val morningNow = ZonedDateTime.of(2026, 12, 25, 7, 0, 0, 0, istZone)

        val cases = listOf(
            "Hey Nova, set me a reminder about reviewing deployment at 7:30 AM.",
            "Hey Nova, remind me to study at 6 PM.",
            "Nova, remind me to submit my assignment tomorrow.",
            "Hey Nova, set a reminder to call Anand sir.",
            "Innova, set me a reminder to review deployment at 7:30 AM."
        )

        val results = cases.map { NovaIntelligenceEngine.interpret(it, morningNow).interpretation }
        results.forEachIndexed { idx, r ->
            println(
                "HOTFIX2_CASE_${idx + 1}: raw='${r.rawRequest}' | norm='${r.normalizedTranscript}' | " +
                    "task='${r.cleanTaskTitle}' | time='${r.scheduledTime}' | tts='${r.spokenResponse}' | complete=${r.isComplete}"
            )
        }

        // Case 1
        assertTrue(results[0].isComplete)
        assertEquals("Reviewing deployment", results[0].cleanTaskTitle)
        assertEquals(7, results[0].scheduledTime?.hour)
        assertEquals(30, results[0].scheduledTime?.minute)
        assertEquals("I'll remind you to reviewing deployment at 7:30 AM.", results[0].spokenResponse)

        // Case 2
        assertTrue(results[1].isComplete)
        assertEquals("Study", results[1].cleanTaskTitle)
        assertEquals(18, results[1].scheduledTime?.hour)
        assertEquals("I'll remind you to study at 6 PM.", results[1].spokenResponse)

        // Case 3
        assertFalse(results[2].isComplete)
        assertEquals("Submit my assignment", results[2].cleanTaskTitle)
        assertTrue(MissingField.TIME in results[2].missingFields)

        // Case 4
        assertFalse(results[3].isComplete)
        assertEquals("Call Anand sir", results[3].cleanTaskTitle)
        assertTrue(MissingField.TIME in results[3].missingFields)

        // Case 5 ("Innova" STT misrecognition normalized cleanly)
        assertTrue(results[4].isComplete)
        assertEquals("Review deployment", results[4].cleanTaskTitle)
        assertEquals(7, results[4].scheduledTime?.hour)
        assertEquals(30, results[4].scheduledTime?.minute)
        assertEquals("I'll remind you to review deployment at 7:30 AM.", results[4].spokenResponse)
        assertFalse(results[4].cleanTaskTitle!!.contains("Innova", ignoreCase = true))
    }
}
