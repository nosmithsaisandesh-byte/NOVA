package com.nosmith.nova.domain.parser

import com.nosmith.nova.domain.model.ParsedVoiceCommand
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

sealed interface VoiceParseOutcome {
    data class Parsed(val command: ParsedVoiceCommand) : VoiceParseOutcome
    data object WakeOnly : VoiceParseOutcome
    data class NeedsClarification(
        val reason: String,
        val rawText: String,
        val extractedTask: String? = null
    ) : VoiceParseOutcome
}

/**
 * Deterministic, local-first reminder-intent parser for NOVA 4.0.
 * Strips wake phrases, command prefixes ("set me a reminder to", "remind me to"),
 * separates task from time expression, and never invents missing times.
 */
object VoiceCommandParser {

    private val WAKE_ONLY_REGEX = Regex(
        pattern = """^\s*(?:(?:hey|ok|okay|hi)[\s,]+)?(?:nova|innova|in[\s-]+nova)[\s,.:;!?]*$""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val WAKE_PREFIX_REGEX = Regex(
        pattern = """^\s*(?:(?:hey|ok|okay|hi)[\s,]+)?(?:nova|innova|in[\s-]+nova)[\s,.:;-]*""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val COMMAND_INTENT_REGEX = Regex(
        pattern = """^\s*(?:can\s+you\s+|could\s+you\s+|please\s+)?(?:(?:set|create|add|make|schedule|put)\s+(?:me\s+|up\s+)?(?:a\s+)?rem[ia]nd(?:er|ert|ers)?(?:\s+(?:to|for|about|that)\b)?|remind\s+me(?:\s+(?:to|about|that)\b)?)\s*""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val RELATIVE_DURATION_REGEX = Regex(
        pattern = """\bin\s+(\d+)\s+(seconds?|secs?|minutes?|mins?|hours?|hrs?|days?)\b""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val EXPLICIT_TIME_REGEX = Regex(
        pattern = """\b(?:at\s+)?(\d{1,2})(?:[:\s](\d{2}))?\s*(a\.?m\.?|p\.?m\.?)\b|\bat\s+(\d{1,2})(?:[:\s](\d{2}))?\b""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val PART_OF_DAY_REGEX = Regex(
        pattern = """\b(?:in\s+the\s+)?(morning|afternoon|evening|night)\b""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val TOMORROW_REGEX = Regex("""\btomorrow\b""", RegexOption.IGNORE_CASE)
    private val TODAY_REGEX = Regex("""\btoday\b|\btonight\b""", RegexOption.IGNORE_CASE)
    private val DAY_OF_WEEK_REGEX = Regex(
        """\b(?:on\s+|next\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parseOutcome(
        rawText: String,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): VoiceParseOutcome {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return VoiceParseOutcome.NeedsClarification("No speech detected.", rawText)
        }

        if (WAKE_ONLY_REGEX.matches(trimmed)) {
            return VoiceParseOutcome.WakeOnly
        }

        var working = trimmed.replace(WAKE_PREFIX_REGEX, "").trim()
        if (working.isEmpty()) {
            return VoiceParseOutcome.WakeOnly
        }

        working = working.replace(COMMAND_INTENT_REGEX, "").trim()
        if (working.isEmpty()) {
            return VoiceParseOutcome.NeedsClarification(
                reason = "What task and time should I set?",
                rawText = rawText
            )
        }

        // 1. Check relative duration ("in 15 minutes", "in 2 hours")
        val relMatch = RELATIVE_DURATION_REGEX.find(working)
        if (relMatch != null) {
            val amount = relMatch.groupValues[1].toLongOrNull()
                ?: return VoiceParseOutcome.NeedsClarification("Duration unclear.", rawText)
            if (amount <= 0L) {
                return VoiceParseOutcome.NeedsClarification("Duration must be greater than zero.", rawText)
            }
            val unit = relMatch.groupValues[2].lowercase(Locale.ROOT)
            val scheduled = when {
                unit.startsWith("sec") -> now.plusSeconds(amount)
                unit.startsWith("min") -> now.plusMinutes(amount)
                unit.startsWith("hour") || unit.startsWith("hr") -> now.plusHours(amount)
                unit.startsWith("day") -> now.plusDays(amount)
                else -> now.plusMinutes(amount)
            }
            val cleanedTitle = cleanTaskTitle(working.removeRange(relMatch.range))
            if (cleanedTitle.isEmpty()) {
                return VoiceParseOutcome.NeedsClarification("What should I remind you about?", rawText)
            }
            return VoiceParseOutcome.Parsed(
                ParsedVoiceCommand(
                    rawText = rawText,
                    taskTitle = cleanedTitle,
                    scheduledDateTime = scheduled,
                    isRelativeDuration = true,
                    isTimeAmbiguous = false
                )
            )
        }

        // 2. Extract date offset (today, tomorrow, weekday)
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

        // Strip vague part-of-day phrases ("tomorrow morning") if no explicit clock time is given
        var partOfDay: String? = null
        PART_OF_DAY_REGEX.find(working)?.let { match ->
            partOfDay = match.groupValues[1].lowercase(Locale.ROOT)
            working = working.removeRange(match.range)
        }

        // 3. Extract explicit clock time ("at 8 PM", "at 19:30", "at 7")
        val timeMatch = EXPLICIT_TIME_REGEX.find(working)
        var isTimeAmbiguous = false
        var confidenceNote: String? = null

        if (timeMatch == null) {
            val extracted = cleanTaskTitle(working).ifEmpty { null }
            val prompt = when {
                extracted != null && partOfDay != null && hasExplicitDate ->
                    "What specific time for \"$extracted\"?"
                extracted != null ->
                    "When should I remind you to ${extracted.lowercase(Locale.ROOT)}?"
                else ->
                    "Specify both task and time."
            }
            return VoiceParseOutcome.NeedsClarification(
                reason = prompt,
                rawText = rawText,
                extractedTask = extracted
            )
        }

        working = working.removeRange(timeMatch.range)
        val amPmRaw = timeMatch.groupValues[3].replace(".", "").lowercase(Locale.ROOT)
        val hasAmPm = amPmRaw.isNotEmpty()
        val hourRaw = (timeMatch.groupValues[1].ifEmpty { timeMatch.groupValues[4] }).toIntOrNull()
            ?: return VoiceParseOutcome.NeedsClarification("Time could not be understood.", rawText)
        val minuteRaw = (timeMatch.groupValues[2].ifEmpty { timeMatch.groupValues[5] }).toIntOrNull()
            ?: 0

        if (minuteRaw !in 0..59) {
            return VoiceParseOutcome.NeedsClarification("Invalid minute value.", rawText)
        }

        val targetTime: LocalTime = if (hasAmPm) {
            if (hourRaw !in 1..12) {
                return VoiceParseOutcome.NeedsClarification("Invalid 12-hour time.", rawText)
            }
            val hour24 = when {
                amPmRaw == "am" && hourRaw == 12 -> 0
                amPmRaw == "am" -> hourRaw
                amPmRaw == "pm" && hourRaw == 12 -> 12
                else -> hourRaw + 12
            }
            LocalTime.of(hour24, minuteRaw)
        } else {
            if (hourRaw !in 0..23) {
                return VoiceParseOutcome.NeedsClarification("Invalid 24-hour time.", rawText)
            }
            if (hourRaw in 1..12) {
                val morning = LocalTime.of(hourRaw % 12, minuteRaw)
                val evening = LocalTime.of((hourRaw % 12) + 12, minuteRaw)
                when {
                    isTonight || partOfDay == "evening" || partOfDay == "night" -> evening
                    partOfDay == "morning" -> morning
                    !hasExplicitDate -> {
                        isTimeAmbiguous = true
                        confidenceNote = "AM/PM not specified; selected next occurrence."
                        when {
                            ZonedDateTime.of(targetDate, morning, now.zone).isAfter(now) -> morning
                            ZonedDateTime.of(targetDate, evening, now.zone).isAfter(now) -> evening
                            else -> morning
                        }
                    }
                    // Explicit "today" without AM/PM (e.g. "at 9 40 today" when it's 21:10 or 09:00)
                    targetDate == now.toLocalDate() -> {
                        isTimeAmbiguous = true
                        confidenceNote = "AM/PM not specified for today; selected upcoming occurrence."
                        when {
                            ZonedDateTime.of(targetDate, morning, now.zone).isAfter(now) -> morning
                            ZonedDateTime.of(targetDate, evening, now.zone).isAfter(now) -> evening
                            else -> evening
                        }
                    }
                    else -> LocalTime.of(hourRaw, minuteRaw)
                }
            } else {
                LocalTime.of(hourRaw, minuteRaw)
            }
        }

        var scheduled = ZonedDateTime.of(targetDate, targetTime, now.zone)
        if (!hasExplicitDate && !scheduled.isAfter(now)) {
            scheduled = scheduled.plusDays(1)
        }

        val cleanedTitle = cleanTaskTitle(working)
        if (cleanedTitle.isEmpty()) {
            return VoiceParseOutcome.NeedsClarification("What task should I remind you about?", rawText)
        }

        return VoiceParseOutcome.Parsed(
            ParsedVoiceCommand(
                rawText = rawText,
                taskTitle = cleanedTitle,
                scheduledDateTime = scheduled,
                isRelativeDuration = false,
                isTimeAmbiguous = isTimeAmbiguous,
                confidenceNote = confidenceNote
            )
        )
    }

    fun parse(
        rawText: String,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): ParsedVoiceCommand? {
        return (parseOutcome(rawText, now) as? VoiceParseOutcome.Parsed)?.command
    }

    private fun cleanTaskTitle(raw: String): String {
        val collapsed = raw
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replace(Regex("""^(?:to|for|about|that)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:please|thanks|thank\s+you)\b[\s.,;!?]*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[\s.,;!?]+$"""), "")
            .trim()
        if (collapsed.isEmpty()) return ""
        val smart = normalizeSmartTask(collapsed)
        return smart.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        }
    }

    /**
     * Converts terse spoken nouns/subjects into clear, actionable reminder titles.
     * e.g. "deployment" -> "Deployment status pending", "chores" -> "Do your chores".
     */
    private fun normalizeSmartTask(phrase: String): String {
        val lower = phrase.lowercase(Locale.ROOT).trim()
        return when {
            lower == "deployment" || lower == "the deployment" || lower == "my deployment" ->
                "Deployment status pending"
            lower == "chores" || lower == "my chores" || lower == "the chores" ->
                "Do your chores"
            lower == "business meeting" || lower == "a business meeting" || lower == "the business meeting" ->
                "Attend business meeting"
            lower == "standup" || lower == "meeting" || lower.endsWith(" meeting") ->
                if (lower.startsWith("attend ")) phrase else "Attend ${lower.removePrefix("a ").removePrefix("the ")}"
            lower == "groceries" || lower == "the groceries" ->
                "Pick up groceries"
            lower == "workout" || lower == "gym" ->
                "Start workout session"
            lower == "medication" || lower == "medicine" || lower == "pills" ->
                "Take your medication"
            lower.startsWith("my ") && lower.length > 3 ->
                lower.removePrefix("my ").trim()
            else -> phrase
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
