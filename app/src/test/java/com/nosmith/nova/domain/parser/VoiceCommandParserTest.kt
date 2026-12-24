package com.nosmith.nova.domain.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class VoiceCommandParserTest {

    private val istZone = ZoneId.of("Asia/Kolkata")
    private val fixedNow = ZonedDateTime.of(2026, 12, 24, 14, 0, 0, 0, istZone)

    @Test
    fun `parses explicit 7 PM command`() {
        val parsed = VoiceCommandParser.parse(
            "Nova, remind me to carry my maths book at 7 PM.",
            fixedNow
        )
        assertNotNull(parsed)
        assertEquals("Carry my maths book", parsed!!.taskTitle)
        assertEquals(19, parsed.scheduledDateTime.hour)
        assertEquals(0, parsed.scheduledDateTime.minute)
        assertEquals(24, parsed.scheduledDateTime.dayOfMonth)
        assertEquals(istZone, parsed.scheduledDateTime.zone)
        assertFalse(parsed.isRelativeDuration)
        assertFalse(parsed.isTimeAmbiguous)
    }

    @Test
    fun `parses relative duration in 30 minutes`() {
        val parsed = VoiceCommandParser.parse(
            "Nova, remind me about homework in 30 minutes.",
            fixedNow
        )
        assertNotNull(parsed)
        assertEquals("Homework", parsed!!.taskTitle)
        assertEquals(fixedNow.plusMinutes(30), parsed.scheduledDateTime)
        assertTrue(parsed.isRelativeDuration)
        assertFalse(parsed.isTimeAmbiguous)
    }

    @Test
    fun `tomorrow without explicit time asks for clarification instead of inventing time`() {
        val outcome = VoiceCommandParser.parseOutcome(
            "Nova, remind me tomorrow to submit my assignment.",
            fixedNow
        )
        assertTrue(outcome is VoiceParseOutcome.NeedsClarification)
        assertEquals(
            "Submit my assignment",
            (outcome as VoiceParseOutcome.NeedsClarification).extractedTask
        )
    }

    @Test
    fun `rolls past explicit time to next day`() {
        val parsed = VoiceCommandParser.parse(
            "Nova, remind me to take meds at 8 AM.",
            fixedNow
        )
        assertNotNull(parsed)
        assertEquals(25, parsed!!.scheduledDateTime.dayOfMonth)
        assertEquals(8, parsed.scheduledDateTime.hour)
    }

    @Test
    fun `handles ambiguous 12h time without am or pm`() {
        val parsed = VoiceCommandParser.parse(
            "Nova, remind me to check server at 7",
            fixedNow
        )
        assertNotNull(parsed)
        assertEquals("Check server", parsed!!.taskTitle)
        assertEquals(19, parsed.scheduledDateTime.hour)
        assertTrue(parsed.isTimeAmbiguous)
    }

    @Test
    fun `returns null for empty or unschedulable chatter`() {
        assertNull(VoiceCommandParser.parse("", fixedNow))
        assertNull(VoiceCommandParser.parse("Nova, hello there", fixedNow))
    }

    @Test
    fun `wake phrase alone returns WakeOnly without creating reminder`() {
        assertEquals(VoiceParseOutcome.WakeOnly, VoiceCommandParser.parseOutcome("Hey Nova", fixedNow))
        assertEquals(VoiceParseOutcome.WakeOnly, VoiceCommandParser.parseOutcome("Nova", fixedNow))
        assertEquals(VoiceParseOutcome.WakeOnly, VoiceCommandParser.parseOutcome("OK Nova!", fixedNow))
    }

    @Test
    fun `parses Hey Nova commands accurately`() {
        val food = VoiceCommandParser.parseOutcome("Hey Nova, remind me to carry food at 8 PM", fixedNow)
        assertTrue(food is VoiceParseOutcome.Parsed)
        val foodCmd = (food as VoiceParseOutcome.Parsed).command
        assertEquals("Carry food", foodCmd.taskTitle)
        assertEquals(20, foodCmd.scheduledDateTime.hour)

        val study = VoiceCommandParser.parseOutcome("Hey Nova, remind me to study in 15 minutes", fixedNow)
        assertTrue(study is VoiceParseOutcome.Parsed)
        val studyCmd = (study as VoiceParseOutcome.Parsed).command
        assertEquals("Study", studyCmd.taskTitle)
        assertEquals(fixedNow.plusMinutes(15), studyCmd.scheduledDateTime)
    }

    @Test
    fun `unclear speech returns NeedsClarification`() {
        val unclear = VoiceCommandParser.parseOutcome("Hey Nova, remind me", fixedNow)
        assertTrue(unclear is VoiceParseOutcome.NeedsClarification)

        val noTime = VoiceCommandParser.parseOutcome("Hey Nova, remind me to carry food", fixedNow)
        assertTrue(noTime is VoiceParseOutcome.NeedsClarification)
        assertEquals("Carry food", (noTime as VoiceParseOutcome.NeedsClarification).extractedTask)
    }

    @Test
    fun `strips set me a reminder to intent prefix completely`() {
        val missingTime = VoiceCommandParser.parseOutcome("Set me a reminder to carry food.", fixedNow)
        assertTrue(missingTime is VoiceParseOutcome.NeedsClarification)
        val clar = missingTime as VoiceParseOutcome.NeedsClarification
        assertEquals("Carry food", clar.extractedTask)

        val withTime = VoiceCommandParser.parseOutcome(
            "Hey Nova, set me a reminder to carry food at 8 PM.",
            fixedNow
        )
        assertTrue(withTime is VoiceParseOutcome.Parsed)
        val cmd = (withTime as VoiceParseOutcome.Parsed).command
        assertEquals("Carry food", cmd.taskTitle)
        assertEquals(20, cmd.scheduledDateTime.hour)

        val vagueMorning = VoiceCommandParser.parseOutcome(
            "Remind me to call dad tomorrow morning.",
            fixedNow
        )
        assertTrue(vagueMorning is VoiceParseOutcome.NeedsClarification)
        assertEquals("Call dad", (vagueMorning as VoiceParseOutcome.NeedsClarification).extractedTask)
    }

    @Test
    fun `smart task normalization formats deployment and chores`() {
        val deployment = VoiceCommandParser.parseOutcome(
            "Hey Nova set a reminder for deployment at 9 40 today",
            fixedNow
        )
        assertTrue(deployment is VoiceParseOutcome.Parsed)
        val depCmd = (deployment as VoiceParseOutcome.Parsed).command
        assertEquals("Deployment status pending", depCmd.taskTitle)
        assertEquals(21, depCmd.scheduledDateTime.hour)
        assertEquals(40, depCmd.scheduledDateTime.minute)

        val chores = VoiceCommandParser.parseOutcome(
            "Hey Nova remind me about chores in 10 minutes",
            fixedNow
        )
        assertTrue(chores is VoiceParseOutcome.Parsed)
        assertEquals("Do your chores", (chores as VoiceParseOutcome.Parsed).command.taskTitle)

        val meeting = VoiceCommandParser.parseOutcome(
            "Hey Nova set reminder at 9 34 for business meeting",
            fixedNow
        )
        assertTrue(meeting is VoiceParseOutcome.Parsed)
        val meetingCmd = (meeting as VoiceParseOutcome.Parsed).command
        assertEquals("Attend business meeting", meetingCmd.taskTitle)
        assertEquals(21, meetingCmd.scheduledDateTime.hour)
        assertEquals(34, meetingCmd.scheduledDateTime.minute)
    }
}
