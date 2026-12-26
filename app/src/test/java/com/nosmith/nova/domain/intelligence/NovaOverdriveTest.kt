package com.nosmith.nova.domain.intelligence

import com.nosmith.nova.domain.model.NovaAmbientMode
import com.nosmith.nova.domain.model.NovaAnimSpeed
import com.nosmith.nova.domain.model.NovaBlurStrength
import com.nosmith.nova.domain.model.NovaHapticPreset
import com.nosmith.nova.domain.model.NovaLanguage
import com.nosmith.nova.domain.model.NovaMotionIntensity
import com.nosmith.nova.domain.model.NovaOrbStyle
import com.nosmith.nova.domain.model.NovaSfxPreset
import com.nosmith.nova.domain.model.NovaThemePreset
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.model.RepeatState
import com.nosmith.nova.domain.scheduler.AlarmPhase
import com.nosmith.nova.domain.scheduler.ReminderScheduleCalculator
import com.nosmith.nova.ui.components.NovaOrbState
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaMotionConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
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

    @Test
    fun `milk packet variations extract time and never ask Generic When`() {
        val ambiguousCases = listOf(
            "I need milk packet at 7",
            "I need milk packet at 7.",
            "need a milk packet by 7",
            "Need milk packet 7",
            "Hey NOVA, I need milk packet at 7",
            "remind me milk packet 7",
            "milk packet at 7"
        )
        for (input in ambiguousCases) {
            val res = NovaIntelligenceEngine.interpret(input, now).interpretation
            assertEquals("Failed task for: $input", "Get milk packet", res.cleanTaskTitle)
            assertTrue("Expected AM_PM missing for: $input", MissingField.AM_PM in res.missingFields)
            assertFalse("Must not mark TIME missing for: $input", MissingField.TIME in res.missingFields)
            assertTrue("Expected 7 AM or 7 PM prompt for: $input", res.spokenResponse.contains("7 AM or 7 PM"))
            assertFalse("Must not ask When for: $input", res.spokenResponse.contains("When", ignoreCase = true))
        }

        val explicitPm = NovaIntelligenceEngine.interpret("I need a milk packet by 7 PM", now).interpretation
        assertTrue(explicitPm.isComplete)
        assertEquals("Get milk packet", explicitPm.cleanTaskTitle)
        assertEquals(LocalTime.of(19, 0), explicitPm.scheduledTime)

        val tomorrow = NovaIntelligenceEngine.interpret("milk packet tomorrow at 7", now).interpretation
        assertEquals("Get milk packet", tomorrow.cleanTaskTitle)
        assertEquals(now.toLocalDate().plusDays(1), tomorrow.scheduledDate)
        assertTrue(MissingField.AM_PM in tomorrow.missingFields)

        val relative = NovaIntelligenceEngine.interpret("milk packet in 20 minutes", now).interpretation
        assertTrue(relative.isComplete)
        assertEquals("Get milk packet", relative.cleanTaskTitle)
        assertEquals(now.plusMinutes(20), relative.scheduledDateTime)
    }

    @Test
    fun `innova is stripped only as invocation prefix and preserved inside tasks`() {
        val preserveInnova = NovaIntelligenceEngine.interpret(
            "Remind me to research Innova at 7 PM",
            now
        ).interpretation
        assertTrue(preserveInnova.isComplete)
        assertEquals("Research Innova", preserveInnova.cleanTaskTitle)
        assertEquals(LocalTime.of(19, 0), preserveInnova.scheduledTime)

        val prefixRecovery = NovaIntelligenceEngine.interpret(
            "Innova, remind me to call dad at 7 PM",
            now
        ).interpretation
        assertTrue(prefixRecovery.isComplete)
        assertEquals("Call dad", prefixRecovery.cleanTaskTitle)
        assertEquals(LocalTime.of(19, 0), prefixRecovery.scheduledTime)
    }

    @Test
    fun `auto language detector identifies telugu hindi english mixed and ambiguous utterances`() {
        val te = NovaLanguageDetector.detect("రేపు ఉదయం పాలు తీసుకురా")
        assertEquals(NovaLanguage.TE_IN, te.language)
        assertEquals("te-IN", te.languageTag)
        assertFalse(te.isMixed)

        val hi = NovaLanguageDetector.detect("कल सुबह दूध लाना")
        assertEquals(NovaLanguage.HI_IN, hi.language)
        assertEquals("hi-IN", hi.languageTag)
        assertFalse(hi.isMixed)

        val teMixed = NovaLanguageDetector.detect("రేపు 7 PM కి milk packet తీసుకురా")
        assertEquals(NovaLanguage.TE_IN, teMixed.language)
        assertTrue(teMixed.isMixed)

        val hiMixed = NovaLanguageDetector.detect("कल 7 PM को milk packet लाना")
        assertEquals(NovaLanguage.HI_IN, hiMixed.language)
        assertTrue(hiMixed.isMixed)

        val en = NovaLanguageDetector.detect("Remind me to get milk packet at 7 PM")
        assertEquals(NovaLanguage.EN_IN, en.language)
        assertEquals("en-IN", en.languageTag)

        val shortAmbiguous = NovaLanguageDetector.detect("Hey Nova")
        assertEquals(DetectionSource.AMBIGUOUS_SHORT, shortAmbiguous.source)
        assertNull(shortAmbiguous.language)
    }

    @Test
    fun `theme presets and dark graphite surface resolve distinct palettes`() {
        val red = NovaColors.resolvePalette(NovaThemePreset.NOSMITH_RED, 0L, darkGraphiteSurface = false)
        val violet = NovaColors.resolvePalette(NovaThemePreset.CYBER_VIOLET, 0L, darkGraphiteSurface = false)
        val customGraphite = NovaColors.resolvePalette(NovaThemePreset.CUSTOM, 0xFF00FF9DL, darkGraphiteSurface = true)

        assertNotEquals(red.accent, violet.accent)
        assertNotEquals(red.trueBlack, customGraphite.trueBlack)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF00FF9DL), customGraphite.accent)
    }

    @Test
    fun `motion config respects reduced motion and battery friendly overrides`() {
        val standard = NovaMotionConfig(
            reducedMotion = false,
            motionIntensity = NovaMotionIntensity.EXPRESSIVE,
            blurStrength = NovaBlurStrength.HIGH,
            animSpeed = NovaAnimSpeed.FAST,
            batteryFriendly = false
        )
        assertEquals(NovaBlurStrength.HIGH, standard.effectiveBlur)
        assertTrue(standard.scaleDuration(200) < 200)

        val battery = standard.copy(batteryFriendly = true)
        assertEquals(NovaBlurStrength.OFF, battery.effectiveBlur)
        assertTrue(battery.effectiveIntensity < standard.effectiveIntensity)

        val reduced = standard.copy(reducedMotion = true)
        assertEquals(NovaBlurStrength.OFF, reduced.effectiveBlur)
        assertEquals(0f, reduced.effectiveIntensity)
        assertEquals(75, reduced.scaleDuration(240))
    }

    @Test
    fun `personalisation enums and 8 orb states resolve cleanly`() {
        assertEquals(NovaOrbStyle.PLASMA, NovaOrbStyle.fromName("PLASMA"))
        assertEquals(NovaOrbStyle.LIQUID_CORE, NovaOrbStyle.fromName("invalid"))
        assertEquals(NovaAmbientMode.DYNAMIC, NovaAmbientMode.fromName("DYNAMIC"))
        assertEquals(NovaHapticPreset.SUBTLE, NovaHapticPreset.fromName("SUBTLE"))
        assertEquals(NovaSfxPreset.MINIMAL, NovaSfxPreset.fromName("MINIMAL"))
        assertEquals(8, NovaOrbState.entries.size)
        assertTrue(NovaThemePreset.standardPresets.contains(NovaThemePreset.OBSIDIAN))
    }

    @Test
    fun `directive voice phrases parse cleanly with exact task and time`() {
        val deploy = NovaIntelligenceEngine.interpret("Hey NOVA, remind me to revise deployment at 7:30 AM.", now).interpretation
        assertTrue(deploy.isComplete)
        assertEquals("Revise deployment", deploy.cleanTaskTitle)
        assertEquals(LocalTime.of(7, 30), deploy.scheduledTime)

        val physics = NovaIntelligenceEngine.interpret("Remind me to study physics tomorrow at 6.", now).interpretation
        assertEquals("Study physics", physics.cleanTaskTitle)
        assertEquals(now.toLocalDate().plusDays(1), physics.scheduledDate)
        assertTrue(MissingField.AM_PM in physics.missingFields)
        assertFalse(physics.spokenResponse.contains("When", ignoreCase = true))

        val dad = NovaIntelligenceEngine.interpret("NOVA, set a reminder to call dad at 8 PM.", now).interpretation
        assertTrue(dad.isComplete)
        assertEquals("Call dad", dad.cleanTaskTitle)
        assertEquals(LocalTime.of(20, 0), dad.scheduledTime)
    }
}
