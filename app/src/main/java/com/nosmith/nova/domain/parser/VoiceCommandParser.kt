package com.nosmith.nova.domain.parser

import com.nosmith.nova.domain.model.ParsedVoiceCommand
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Deterministic, local-first voice command parser for NOVA.
 * Extracts task description, date, time, and relative duration without network calls or LLM chat.
 */
object VoiceCommandParser {

    private val WAKE_PREFIX_REGEX = Regex(
        pattern = """^\s*(?:hey\s+|ok\s+)?nova[\s,.:;-]*""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val REMIND_LEAD_REGEX = Regex(
        pattern = """^\s*(?:please\s+)?remind\s+me\s+(?:to\s+|about\s+|that\s+)?""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val RELATIVE_DURATION_REGEX = Regex(
        pattern = """\bin\s+(\d+)\s+(seconds?|secs?|minutes?|mins?|hours?|hrs?|days?)\b""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val EXPLICIT_TIME_REGEX = Regex(
        pattern = """\b(?:at\s+)?(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)\b|\bat\s+(\d{1,2})(?::(\d{2}))?\b""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val TOMORROW_REGEX = Regex("""\btomorrow\b""", RegexOption.IGNORE_CASE)
    private val TODAY_REGEX = Regex("""\btoday\b|\btonight\b""", RegexOption.IGNORE_CASE)
    private val DAY_OF_WEEK_REGEX = Regex(
        """\b(?:on\s+|next\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        rawText: String,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): ParsedVoiceCommand? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null

        var working = trimmed.replace(WAKE_PREFIX_REGEX, "").trim()
        working = working.replace(REMIND_LEAD_REGEX, "").trim()
        if (working.isEmpty()) return null

        // 1. Check relative duration ("in 30 minutes", "in 2 hours")
        val relMatch = RELATIVE_DURATION_REGEX.find(working)
        if (relMatch != null) {
            val amount = relMatch.groupValues[1].toLongOrNull() ?: return null
            if (amount <= 0L) return null
            val unit = relMatch.groupValues[2].lowercase(Locale.ROOT)
            val scheduled = when {
                unit.startsWith("sec") -> now.plusSeconds(amount)
                unit.startsWith("min") -> now.plusMinutes(amount)
                unit.startsWith("hour") || unit.startsWith("hr") -> now.plusHours(amount)
                unit.startsWith("day") -> now.plusDays(amount)
                else -> now.plusMinutes(amount)
            }
            val cleanedTitle = cleanTaskTitle(working.removeRange(relMatch.range))
            if (cleanedTitle.isEmpty()) return null
            return ParsedVoiceCommand(
                rawText = rawText,
                taskTitle = cleanedTitle,
                scheduledDateTime = scheduled,
                isRelativeDuration = true,
                isTimeAmbiguous = false
            )
        }

        // 2. Determine date offset (today, tomorrow, or weekday)
        var targetDate = now.toLocalDate()
        var hasExplicitDate = false
        var isTonight = false

        TOMORROW_REGEX.find(working)?.let { match ->
            targetDate = now.toLocalDate().plusDays(1)
            hasExplicitDate = true
            working = working.removeRange(match.range)
        } ?: TODAY_REGEX.find(working)?.let { match ->
            hasExplicitDate = true
            isTonight = match.value.equals("tonight", ignoreCase = true)
            working = working.removeRange(match.range)
        } ?: DAY_OF_WEEK_REGEX.find(working)?.let { match ->
            val dow = parseDayOfWeek(match.groupValues[1])
            if (dow != null) {
                targetDate = now.toLocalDate().with(TemporalAdjusters.next(dow))
                hasExplicitDate = true
                working = working.removeRange(match.range)
            }
        }

        // 3. Extract explicit time ("at 7 PM", "at 19:30", "at 7")
        val timeMatch = EXPLICIT_TIME_REGEX.find(working)
        var isTimeAmbiguous = false
        var confidenceNote: String? = null

        val targetTime: LocalTime = if (timeMatch != null) {
            working = working.removeRange(timeMatch.range)
            val amPmRaw = timeMatch.groupValues[3].replace(".", "").lowercase(Locale.ROOT)
            val hasAmPm = amPmRaw.isNotEmpty()
            val hourRaw = (timeMatch.groupValues[1].ifEmpty { timeMatch.groupValues[4] }).toIntOrNull()
                ?: return null
            val minuteRaw = (timeMatch.groupValues[2].ifEmpty { timeMatch.groupValues[5] }).toIntOrNull()
                ?: 0

            if (minuteRaw !in 0..59) return null

            if (hasAmPm) {
                if (hourRaw !in 1..12) return null
                val hour24 = when {
                    amPmRaw == "am" && hourRaw == 12 -> 0
                    amPmRaw == "am" -> hourRaw
                    amPmRaw == "pm" && hourRaw == 12 -> 12
                    else -> hourRaw + 12
                }
                LocalTime.of(hour24, minuteRaw)
            } else {
                if (hourRaw !in 0..23) return null
                if (hourRaw in 1..12 && !hasExplicitDate) {
                    // Ambiguous 12-hour value without AM/PM (e.g. "at 7"):
                    // choose the next upcoming occurrence (AM vs PM).
                    isTimeAmbiguous = true
                    confidenceNote = "AM/PM not specified; selected next occurrence."
                    val morning = LocalTime.of(hourRaw % 12, minuteRaw)
                    val evening = LocalTime.of((hourRaw % 12) + 12, minuteRaw)
                    when {
                        isTonight -> evening
                        ZonedDateTime.of(targetDate, morning, now.zone).isAfter(now) -> morning
                        ZonedDateTime.of(targetDate, evening, now.zone).isAfter(now) -> evening
                        else -> morning
                    }
                } else {
                    LocalTime.of(hourRaw, minuteRaw)
                }
            }
        } else {
            // No explicit time given (e.g., "remind me tomorrow to submit my assignment")
            if (!hasExplicitDate) {
                // No date and no time -> cannot schedule reliably
                return null
            }
            isTimeAmbiguous = true
            confidenceNote = "No time specified; defaulted to ${if (isTonight) "20:00" else "09:00"}."
            if (isTonight) LocalTime.of(20, 0) else LocalTime.of(9, 0)
        }

        var scheduled = ZonedDateTime.of(targetDate, targetTime, now.zone)
        if (!hasExplicitDate && !scheduled.isAfter(now)) {
            scheduled = scheduled.plusDays(1)
        }

        val cleanedTitle = cleanTaskTitle(working)
        if (cleanedTitle.isEmpty()) return null

        return ParsedVoiceCommand(
            rawText = rawText,
            taskTitle = cleanedTitle,
            scheduledDateTime = scheduled,
            isRelativeDuration = false,
            isTimeAmbiguous = isTimeAmbiguous,
            confidenceNote = confidenceNote
        )
    }

    private fun cleanTaskTitle(raw: String): String {
        val collapsed = raw
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replace(Regex("""^(?:to|about|that)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[\s.,;!?]+$"""), "")
            .trim()
        if (collapsed.isEmpty()) return ""
        return collapsed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        }
    }

    private fun parseDayOfWeek(token: String): DayOfWeek? = when (token.lowercase(Locale.ROOT)) {
        "monday" -> DayOfWeek.MONDAY
        "tuesday" -> DayOfWeek.TUESDAY
        "wednesday" -> DayOfWeek.WEDNESDAY
        "thursday" -> DayOfWeek.THURSDAY
        "friday" -> DayOfWeek.FRIDAY
        "saturday" -> DayOfWeek.SATURDAY
        "sunday" -> DayOfWeek.SUNDAY
        else -> null
    }
}
