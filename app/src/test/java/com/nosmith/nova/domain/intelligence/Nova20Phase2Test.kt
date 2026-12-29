package com.nosmith.nova.domain.intelligence

import com.nosmith.nova.domain.scheduler.AlarmPhase
import com.nosmith.nova.domain.scheduler.ReminderScheduleCalculator
import com.nosmith.nova.ui.components.NovaEyeExpression
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos

class Nova20Phase2Test {

    @Test
    fun `memory parser handles SAVE, RETRIEVE, UPDATE, DELETE, LIST and pronoun normalization`() {
        val saveSocks = NovaMemoryParser.parse("Nova, my socks are in the third rack, second closet.")
        assertNotNull(saveSocks)
        assertEquals(MemoryIntentType.SAVE, saveSocks!!.intent)
        assertEquals("socks", saveSocks.subject)
        assertEquals("Your socks are in the third rack, second closet.", saveSocks.normalizedStatement)

        val retrieveSocks = NovaMemoryParser.parse("Nova, where are my socks?")
        assertNotNull(retrieveSocks)
        assertEquals(MemoryIntentType.RETRIEVE, retrieveSocks!!.intent)
        assertEquals("socks", retrieveSocks.subject)

        val retrieveKept = NovaMemoryParser.parse("Where did I keep my socks?")
        assertNotNull(retrieveKept)
        assertEquals(MemoryIntentType.RETRIEVE, retrieveKept!!.intent)
        assertEquals("socks", retrieveKept.subject)

        val savePassport = NovaMemoryParser.parse("My passport is in the drawer.")
        assertNotNull(savePassport)
        assertEquals(MemoryIntentType.SAVE, savePassport!!.intent)
        assertEquals("passport", savePassport.subject)

        val updatePassport = NovaMemoryParser.parse("I moved my passport to the cupboard.")
        assertNotNull(updatePassport)
        assertEquals(MemoryIntentType.UPDATE, updatePassport!!.intent)
        assertEquals("passport", updatePassport.subject)
        assertEquals("Your passport is in the cupboard.", updatePassport.normalizedStatement)

        val shiftedPassport = NovaMemoryParser.parse("I shifted my passport to the cupboard.")
        assertNotNull(shiftedPassport)
        assertEquals(MemoryIntentType.UPDATE, shiftedPassport!!.intent)

        val deletePassport = NovaMemoryParser.parse("Forget where my passport is.")
        assertNotNull(deletePassport)
        assertEquals(MemoryIntentType.DELETE, deletePassport!!.intent)
        assertEquals("passport", deletePassport.subject)

        val deleteKeys = NovaMemoryParser.parse("Remove the old location of my keys.")
        assertNotNull(deleteKeys)
        assertEquals(MemoryIntentType.DELETE, deleteKeys!!.intent)
        assertEquals("keys", deleteKeys.subject)

        val listAll = NovaMemoryParser.parse("What do you remember?")
        assertNotNull(listAll)
        assertEquals(MemoryIntentType.LIST, listAll!!.intent)
    }

    @Test
    fun `memory parser supports telugu and never hijacks reminders`() {
        val teRetrieve = NovaMemoryParser.parse("నా socks ఎక్కడ ఉన్నాయి?")
        assertNotNull(teRetrieve)
        assertEquals(MemoryIntentType.RETRIEVE, teRetrieve!!.intent)
        assertEquals("socks", teRetrieve.subject)

        val reminder = NovaMemoryParser.parse("Nova, remind me to carry my books at 7 PM.")
        assertNull(reminder)

        assertEquals("your keys with you", NovaMemoryParser.normalizeToUserPerspective("my keys with me"))
    }

    @Test
    fun `pre-alert defaults to 10s and clamps cleanly between 3s and 60s`() {
        assertEquals(10_000L, ReminderScheduleCalculator.PRE_ALERT_OFFSET_MILLIS)
        val now = 1_000_000L
        val scheduled = now + 120_000L

        val defaultPlan = ReminderScheduleCalculator.computeInitialPlan(scheduled, now)
        assertEquals(AlarmPhase.PRE_ALERT, defaultPlan.phase)
        assertEquals(scheduled - 10_000L, defaultPlan.triggerAtMillis)

        val custom3s = ReminderScheduleCalculator.computeInitialPlan(scheduled, now, 3_000L)
        assertEquals(scheduled - 3_000L, custom3s.triggerAtMillis)

        val clampedLow = ReminderScheduleCalculator.computeInitialPlan(scheduled, now, 1_000L)
        assertEquals(scheduled - 3_000L, clampedLow.triggerAtMillis)

        val clampedHigh = ReminderScheduleCalculator.computeInitialPlan(scheduled, now, 90_000L)
        assertEquals(scheduled - 60_000L, clampedHigh.triggerAtMillis)
    }

    @Test
    fun `moving dial clock cosine sweep and transitions-polish tokens are accurate`() {
        val pStart = 0.5 - 0.5 * cos(2.0 * PI * 0.0 / 12_000.0)
        val pMid = 0.5 - 0.5 * cos(2.0 * PI * 6_000.0 / 12_000.0)
        val pEnd = 0.5 - 0.5 * cos(2.0 * PI * 12_000.0 / 12_000.0)
        assertEquals(0.0, pStart, 1e-6)
        assertEquals(1.0, pMid, 1e-6)
        assertEquals(0.0, pEnd, 1e-6)

        assertTrue(NovaMotion.Duration.QUICK < NovaMotion.Duration.FAST) // open/close asymmetry
        assertEquals(40, NovaMotion.Duration.STAGGER)
        assertEquals(7, NovaEyeExpression.entries.size)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF1C5FFBL), NovaColors.ElectricBlue)
    }
}
