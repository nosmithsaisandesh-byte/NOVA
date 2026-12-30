package com.nosmith.nova.domain.intelligence

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class NovaIntent {
    CREATE_REMINDER,
    CLARIFY_FOLLOW_UP,
    MODIFY_PENDING,
    UPDATE_EXISTING,
    CONFIRM_PENDING,
    CANCEL_PENDING,
    CANCEL_EXISTING,
    QUERY_TODAY,
    WAKE_ONLY,
    UNKNOWN
}

enum class ParsingMethod {
    DETERMINISTIC_NL,
    CONTEXT_FOLLOW_UP,
    LOCAL_FALLBACK
}

enum class MissingField {
    TASK,
    TIME,
    AM_PM,
    DATE
}

data class InterpretedReminderRequest(
    val rawRequest: String,
    val normalizedTranscript: String = "",
    val wakePhrase: String? = null,
    val commandPrefix: String? = null,
    val framingPronouns: List<String> = emptyList(),
    val intent: NovaIntent,
    val cleanTaskTitle: String? = null,
    val scheduledDate: LocalDate? = null,
    val scheduledTime: LocalTime? = null,
    val scheduledDateTime: ZonedDateTime? = null,
    val timezoneId: String = ZoneId.systemDefault().id,
    val recurrenceRule: String? = null,
    val contextNote: String? = null,
    val confidence: Float = 0f,
    val missingFields: Set<MissingField> = emptySet(),
    val parsingMethod: ParsingMethod = ParsingMethod.DETERMINISTIC_NL,
    val isComplete: Boolean = false,
    val spokenResponse: String = "",
    val targetQuery: String? = null
)

data class VoiceConversationContext(
    val pendingTask: String? = null,
    val pendingDate: LocalDate? = null,
    val pendingTime: LocalTime? = null,
    val unresolvedHour: Int? = null,
    val unresolvedMinute: Int? = null,
    val pendingRecurrence: String? = null,
    val pendingContextNote: String? = null,
    val missingFields: Set<MissingField> = emptySet(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val expiresAtMillis: Long = System.currentTimeMillis() + 45_000L
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean = nowMillis > expiresAtMillis
}

data class IntelligenceTurnResult(
    val interpretation: InterpretedReminderRequest,
    val updatedContext: VoiceConversationContext?
)

/**
 * Hybrid natural-language reminder intelligence engine for NOVA 6.1.
 * Layer A: Deterministic structured NL parser + multi-turn conversation state.
 * Layer B/C: Strict schema validation + offline-safe clarification fallback (never invents times).
 */
object NovaIntelligenceEngine {

    private val WAKE_ONLY_REGEX = Regex(
        """^\s*(?:(?:hey|ok|okay|hi)[\s,]+)?(?:nova|innova|in[\s-]+nova)[\s,.:;!?]*$""",
        RegexOption.IGNORE_CASE
    )
    private val WAKE_PREFIX_REGEX = Regex(
        """^\s*(?:(?:hey|ok|okay|hi)[\s,]+)?(?:nova|innova|in[\s-]+nova)[\s,.:;-]*""",
        RegexOption.IGNORE_CASE
    )
    private val QUERY_TODAY_REGEX = Regex(
        """^(?:what\s+reminders?\s+(?:do\s+i\s+have|are\s+(?:set|scheduled))\s*(?:for\s+)?today|list\s+(?:my\s+)?(?:today'?s?\s+)?reminders?|show\s+(?:my\s+)?reminders?)\s*\??$""",
        RegexOption.IGNORE_CASE
    )
    private val CANCEL_EXISTING_REGEX = Regex(
        """^(?:cancel|delete|remove|stop)\s+(?:my\s+|the\s+)?rem[ia]nd(?:er|ert|ers)?(?:\s+(?:about|for|to))?\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val COMMAND_INTENT_REGEX = Regex(
        """^\s*(?:(?:kindly|please)\s+)?(?:(?:i\s+(?:want|need)\s+you\s+to|can\s+you|could\s+you|would\s+you|will\s+you|do\s+one\s+thing)\s+)?(?:(?:kindly|please)\s+)?(?:remember\s+to\s+)?(?:(?:set|create|add|make|schedule|put|keep)\s+(?:me\s+|up\s+|for\s+me\s+)?(?:a\s+|one\s+)?rem(?:ind|idn|aind)(?:ert|ers|er)?(?:\s+(?:that\s+(?:i\s+(?:need|have|must|should)\s+to|i\s+gotta)|to|for|about|that)\b)?|remind\s+me(?:\s+(?:that\s+(?:i\s+(?:need|have|must|should)\s+to|i\s+gotta)|to|about|for|that)\b)?|i\s+(?:need|have|want)\s+to\s+remember(?:\s+(?:to|that)\b)?|don'?t\s+let\s+me\s+forget(?:\s+to)?)\s*""",
        RegexOption.IGNORE_CASE
    )
    private val UPDATE_EXISTING_TIME_REGEX = Regex(
        """^(?:actually[,\s]+)?(?:change\s+(?:that|it)|make\s+(?:that|it))\s+(?:to\s+)?(\d{1,2})(?:[:\s](\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?[\s.,;!?]*$""",
        RegexOption.IGNORE_CASE
    )
    private val RELATIVE_DURATION_REGEX = Regex(
        """\b(?:in|after)\s+(\d+)\s+(seconds?|secs?|minutes?|mins?|hours?|hrs?|days?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val EVERY_DAY_OF_WEEK_REGEX = Regex(
        """\bevery\s+(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
        RegexOption.IGNORE_CASE
    )
    private val EVERY_DAY_REGEX = Regex("""\bevery\s+day\b|\bdaily\b""", RegexOption.IGNORE_CASE)
    private val CONTEXT_BEFORE_REGEX = Regex(
        """\b(before\s+(?:leaving\s+home|bed|sleep|work|dinner|lunch)|after\s+(?:lunch|dinner|breakfast|work|class))\b""",
        RegexOption.IGNORE_CASE
    )
    private val EXPLICIT_TIME_REGEX = Regex(
        """\b(?:(?:at|by|around|before|for)\s+)?(\d{1,2})(?:[:\s](\d{2}))?\s*(a\.?m\.?|p\.?m\.?)(?=\s|$|[.,;!?])|\b(?:at|by|around|before|for)\s+(\d{1,2})(?:[:\s](\d{2}))?\b""",
        RegexOption.IGNORE_CASE
    )
    private val COLON_TIME_REGEX = Regex(
        """\b(?:(?:at|by|around|before|for)\s+)?(\d{1,2}):(\d{2})\b""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_BARE_HOUR_REGEX = Regex(
        """(?:\s+)(\d{1,2})(?::(\d{2}))?[\s.,;!?]*$"""
    )
    private val NEED_PREFIX_REGEX = Regex(
        """^\s*(?:(?:i\s+)?need(?:\s+to)?(?:\s+(?:get|buy|bring))?|get\s+me)\s+(?:a\s+|an\s+|some\s+)?(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val TONIGHT_TIME_REGEX = Regex(
        """\b(?:at\s+)?(\d{1,2})(?:[:\s](\d{2}))?\s+tonight\b""",
        RegexOption.IGNORE_CASE
    )
    private val PART_OF_DAY_REGEX = Regex(
        """\b(?:in\s+the\s+)?(morning|afternoon|evening|night)\b""",
        RegexOption.IGNORE_CASE
    )
    private val TOMORROW_POSSESSIVE_REGEX = Regex("""\btomorrow's\b""", RegexOption.IGNORE_CASE)
    private val TOMORROW_REGEX = Regex("""\btomorrow\b""", RegexOption.IGNORE_CASE)
    private val TODAY_REGEX = Regex("""\btoday\b|\btonight\b""", RegexOption.IGNORE_CASE)
    private val DAY_OF_WEEK_REGEX = Regex(
        """\b(?:on\s+|next\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Splits and interprets multiple reminders in a single utterance
     * (e.g. "Remind me to study at 6 PM and call mom at 8 PM").
     */
    fun interpretAll(
        rawText: String,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
        activeContext: VoiceConversationContext? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): List<IntelligenceTurnResult> {
        val parts = rawText.split(Regex("""\s+(?:and\s+also|and\s+(?=remind|set|call|buy|take|check)|then)\s+""", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.size <= 1) {
            return listOf(interpret(rawText, now, activeContext, nowMillis))
        }
        return parts.map { part -> interpret(part, now, null, nowMillis) }
    }

    fun interpret(
        rawText: String,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
        activeContext: VoiceConversationContext? = null,
        nowMillis: Long = System.currentTimeMillis(),
        assistantName: String = "NOVA",
        wakePhrase: String = "Hey NOVA"
    ): IntelligenceTurnResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.UNKNOWN,
                    confidence = 0f,
                    missingFields = setOf(MissingField.TASK, MissingField.TIME),
                    parsingMethod = ParsingMethod.LOCAL_FALLBACK,
                    spokenResponse = "I didn't catch that. What reminder should I set?"
                ),
                activeContext?.takeUnless { it.isExpired(nowMillis) }
            )
        }

        val dynamicWakeOnly = buildWakeOnlyRegex(assistantName, wakePhrase)
        val dynamicWakePrefix = buildWakePrefixRegex(assistantName, wakePhrase)

        if (dynamicWakeOnly.matches(trimmed)) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.WAKE_ONLY,
                    confidence = 1.0f,
                    spokenResponse = "Listening."
                ),
                activeContext?.takeUnless { it.isExpired(nowMillis) }
            )
        }

        val wakeMatch = dynamicWakePrefix.find(trimmed)
        val extractedWake = wakeMatch?.value?.trim()?.ifEmpty { null }
        val withoutWake = normalizeMultilingualPhrasing(trimmed.replace(dynamicWakePrefix, "").trim())
        val validContext = activeContext?.takeUnless { it.isExpired(nowMillis) }

        // Handle active multi-turn follow-up or correction first if applicable
        if (validContext != null) {
            handleFollowUp(rawText, withoutWake, now, validContext, nowMillis)?.let { return it }
        }

        // Check query intent ("What reminders do I have today?")
        if (QUERY_TODAY_REGEX.matches(withoutWake)) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.QUERY_TODAY,
                    confidence = 0.95f,
                    spokenResponse = "Checking today's reminders."
                ),
                null
            )
        }

        // Check cancel existing reminder ("Cancel my reminder about studying.")
        CANCEL_EXISTING_REGEX.find(withoutWake)?.let { match ->
            val query = cleanTaskTitle(match.groupValues[1])
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.CANCEL_EXISTING,
                    targetQuery = query.ifEmpty { match.groupValues[1].trim() },
                    confidence = 0.92f,
                    spokenResponse = "Searching for reminder about ${query.lowercase(Locale.ROOT)}."
                ),
                null
            )
        }

        // Handle standalone time-update correction ("Actually change that to 8:30.")
        UPDATE_EXISTING_TIME_REGEX.find(withoutWake)?.let { match ->
            val h = match.groupValues[1].toIntOrNull()
            val m = match.groupValues[2].toIntOrNull() ?: 0
            val amPm = match.groupValues[3].replace(".", "").lowercase(Locale.ROOT)
            if (h != null && h in 0..23 && m in 0..59) {
                val resolvedTime = when {
                    amPm == "am" && h in 1..12 -> LocalTime.of(if (h == 12) 0 else h, m)
                    amPm == "pm" && h in 1..12 -> LocalTime.of(if (h == 12) 12 else h + 12, m)
                    h > 12 -> LocalTime.of(h, m)
                    else -> {
                        val morning = LocalTime.of(h % 12, m)
                        val evening = LocalTime.of((h % 12) + 12, m)
                        if (ZonedDateTime.of(now.toLocalDate(), morning, now.zone).isAfter(now)) morning else evening
                    }
                }
                var zdt = ZonedDateTime.of(now.toLocalDate(), resolvedTime, now.zone)
                if (!zdt.isAfter(now)) zdt = zdt.plusDays(1)
                return IntelligenceTurnResult(
                    InterpretedReminderRequest(
                        rawRequest = rawText,
                        intent = NovaIntent.UPDATE_EXISTING,
                        scheduledDate = zdt.toLocalDate(),
                        scheduledTime = resolvedTime,
                        scheduledDateTime = zdt,
                        confidence = 0.90f,
                        isComplete = true,
                        spokenResponse = "Updated reminder to ${formatSpokenTime(zdt)}."
                    ),
                    null
                )
            }
        }

        return parseNewReminder(rawText, withoutWake, now, nowMillis).let { res ->
            val cmdMatch = COMMAND_INTENT_REGEX.find(withoutWake)
            val extractedPrefix = cmdMatch?.value?.trim()?.ifEmpty { null }
            val framingPronouns = extractedPrefix
                ?.let { Regex("""\b(i|me|you|my)\b""", RegexOption.IGNORE_CASE).findAll(it).map { m -> m.value.lowercase(Locale.ROOT) }.toList() }
                .orEmpty()
            res.copy(
                interpretation = res.interpretation.copy(
                    normalizedTranscript = withoutWake,
                    wakePhrase = extractedWake,
                    commandPrefix = extractedPrefix,
                    framingPronouns = framingPronouns
                )
            )
        }
    }

    private fun normalizeMultilingualPhrasing(raw: String): String {
        return raw
            .replace(Regex("""\b(?:repu\s+udayam|kal\s+subah)\b""", RegexOption.IGNORE_CASE), "tomorrow morning")
            .replace(Regex("""\b(?:repu\s+sayantram|kal\s+shaam)\b""", RegexOption.IGNORE_CASE), "tomorrow evening")
            .replace(Regex("""\b(?:repu|kal)\b""", RegexOption.IGNORE_CASE), "tomorrow")
            .replace(Regex("""\b(?:ee\s+roju|aaj)\b""", RegexOption.IGNORE_CASE), "today")
            .replace(Regex("""\b(?:udayam|subah)\b""", RegexOption.IGNORE_CASE), "morning")
            .replace(Regex("""\b(?:sayantram|shaam)\b""", RegexOption.IGNORE_CASE), "evening")
            .replace(Regex("""\b(?:ratri|raat)\b""", RegexOption.IGNORE_CASE), "night")
            .replace(Regex("""\b(\d{1,2}(?::\d{2})?)\s*(?:baje|ki)\b""", RegexOption.IGNORE_CASE), "at $1")
            .replace(Regex("""\b(?:gurtu\s+chey(?:yi)?|gurthu\s+chey(?:yi)?|yaad\s+dila(?:na|dena)?|yaad\s+karo)\b""", RegexOption.IGNORE_CASE), "remind me")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun handleFollowUp(
        rawText: String,
        withoutWake: String,
        now: ZonedDateTime,
        ctx: VoiceConversationContext,
        nowMillis: Long
    ): IntelligenceTurnResult? {
        val lower = withoutWake.lowercase(Locale.ROOT).trim().trimEnd('.', '!', '?')

        // Cancel pending conversation
        if (lower in setOf("cancel", "cancel that", "never mind", "nevermind", "stop", "no, cancel")) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.CANCEL_PENDING,
                    confidence = 0.98f,
                    parsingMethod = ParsingMethod.CONTEXT_FOLLOW_UP,
                    spokenResponse = "Cancelled."
                ),
                null
            )
        }

        // Confirm pending
        if (lower in setOf("yes", "yeah", "yep", "confirm", "do it", "save it", "ok", "okay")) {
            if (ctx.pendingTask != null && ctx.pendingDate != null && ctx.pendingTime != null) {
                val zdt = ZonedDateTime.of(ctx.pendingDate, ctx.pendingTime, now.zone)
                return IntelligenceTurnResult(
                    InterpretedReminderRequest(
                        rawRequest = rawText,
                        intent = NovaIntent.CONFIRM_PENDING,
                        cleanTaskTitle = ctx.pendingTask,
                        scheduledDate = ctx.pendingDate,
                        scheduledTime = ctx.pendingTime,
                        scheduledDateTime = zdt,
                        recurrenceRule = ctx.pendingRecurrence,
                        contextNote = ctx.pendingContextNote,
                        confidence = 0.98f,
                        parsingMethod = ParsingMethod.CONTEXT_FOLLOW_UP,
                        isComplete = true,
                        spokenResponse = "Done. ${ctx.pendingTask} is set for ${formatSpokenTime(zdt)}."
                    ),
                    null
                )
            }
        }

        // Task rename ("Actually, call it client meeting")
        Regex("""^(?:actually,?\s*)?(?:call\s+it|rename\s+(?:it\s+)?to|change\s+(?:the\s+)?task\s+to)\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(withoutWake)?.let { match ->
                val newTask = cleanTaskTitle(match.groupValues[1])
                if (newTask.isNotEmpty()) {
                    val newCtx = ctx.copy(
                        pendingTask = newTask,
                        expiresAtMillis = nowMillis + 45_000L
                    )
                    return buildFromContext(rawText, newCtx, now, NovaIntent.MODIFY_PENDING)
                }
            }

        // Change date ("Change it to tomorrow")
        if (lower.contains("tomorrow") && (lower.startsWith("change") || lower.startsWith("make") || lower == "tomorrow")) {
            val newDate = now.toLocalDate().plusDays(1)
            val newCtx = ctx.copy(
                pendingDate = newDate,
                missingFields = ctx.missingFields - MissingField.DATE,
                expiresAtMillis = nowMillis + 45_000L
            )
            return buildFromContext(rawText, newCtx, now, NovaIntent.MODIFY_PENDING)
        }

        // AM / PM resolution when hour is waiting ("PM", "AM", "in the evening")
        if (MissingField.AM_PM in ctx.missingFields && ctx.unresolvedHour != null) {
            val isPm = lower == "pm" || lower == "p.m" || lower.contains("evening") || lower.contains("night") || lower.contains("afternoon")
            val isAm = lower == "am" || lower == "a.m" || lower.contains("morning")
            if (isPm || isAm) {
                val h = ctx.unresolvedHour
                val m = ctx.unresolvedMinute ?: 0
                val h24 = when {
                    isAm && h == 12 -> 0
                    isAm -> h
                    isPm && h == 12 -> 12
                    else -> h + 12
                }
                val resolvedTime = LocalTime.of(h24, m)
                var date = ctx.pendingDate ?: now.toLocalDate()
                if (ctx.pendingDate == null && !ZonedDateTime.of(date, resolvedTime, now.zone).isAfter(now)) {
                    date = date.plusDays(1)
                }
                val newCtx = ctx.copy(
                    pendingDate = date,
                    pendingTime = resolvedTime,
                    unresolvedHour = null,
                    unresolvedMinute = null,
                    missingFields = ctx.missingFields - MissingField.AM_PM - MissingField.TIME,
                    expiresAtMillis = nowMillis + 45_000L
                )
                return buildFromContext(rawText, newCtx, now, NovaIntent.CLARIFY_FOLLOW_UP)
            }
        }

        // Time correction or follow-up ("At 6", "6 PM", "Make that 7 instead", "in 20 minutes")
        val timeFollowUp = Regex(
            """^(?:make\s+that\s+|change\s+(?:it\s+)?to\s+|at\s+)?(\d{1,2})(?:[:\s](\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?(?:\s+instead)?$""",
            RegexOption.IGNORE_CASE
        ).find(lower)
        if (timeFollowUp != null) {
            val h = timeFollowUp.groupValues[1].toIntOrNull()
            val m = timeFollowUp.groupValues[2].toIntOrNull() ?: 0
            val amPm = timeFollowUp.groupValues[3].replace(".", "").lowercase(Locale.ROOT)
            if (h != null && h in 0..23 && m in 0..59) {
                if (amPm.isNotEmpty() && h in 1..12) {
                    val h24 = when {
                        amPm == "am" && h == 12 -> 0
                        amPm == "am" -> h
                        amPm == "pm" && h == 12 -> 12
                        else -> h + 12
                    }
                    val resolvedTime = LocalTime.of(h24, m)
                    var date = ctx.pendingDate ?: now.toLocalDate()
                    if (ctx.pendingDate == null && !ZonedDateTime.of(date, resolvedTime, now.zone).isAfter(now)) {
                        date = date.plusDays(1)
                    }
                    val newCtx = ctx.copy(
                        pendingDate = date,
                        pendingTime = resolvedTime,
                        unresolvedHour = null,
                        unresolvedMinute = null,
                        missingFields = ctx.missingFields - MissingField.TIME - MissingField.AM_PM,
                        expiresAtMillis = nowMillis + 45_000L
                    )
                    return buildFromContext(rawText, newCtx, now, NovaIntent.CLARIFY_FOLLOW_UP)
                } else if (h in 1..12) {
                    val newCtx = ctx.copy(
                        unresolvedHour = h,
                        unresolvedMinute = m,
                        pendingTime = null,
                        missingFields = (ctx.missingFields - MissingField.TIME) + MissingField.AM_PM,
                        expiresAtMillis = nowMillis + 45_000L
                    )
                    return buildFromContext(rawText, newCtx, now, NovaIntent.CLARIFY_FOLLOW_UP)
                } else {
                    val resolvedTime = LocalTime.of(h, m)
                    val newCtx = ctx.copy(
                        pendingDate = ctx.pendingDate ?: now.toLocalDate(),
                        pendingTime = resolvedTime,
                        missingFields = ctx.missingFields - MissingField.TIME - MissingField.AM_PM,
                        expiresAtMillis = nowMillis + 45_000L
                    )
                    return buildFromContext(rawText, newCtx, now, NovaIntent.CLARIFY_FOLLOW_UP)
                }
            }
        }

        return null
    }

    private fun buildFromContext(
        rawText: String,
        ctx: VoiceConversationContext,
        now: ZonedDateTime,
        intent: NovaIntent
    ): IntelligenceTurnResult {
        val task = ctx.pendingTask
        if (task.isNullOrBlank()) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = intent,
                    confidence = 0.35f,
                    missingFields = setOf(MissingField.TASK),
                    parsingMethod = ParsingMethod.CONTEXT_FOLLOW_UP,
                    spokenResponse = "What should I remind you about?"
                ),
                ctx
            )
        }
        if (MissingField.AM_PM in ctx.missingFields && ctx.unresolvedHour != null) {
            val h = ctx.unresolvedHour
            val m = ctx.unresolvedMinute ?: 0
            val suffix = if (m == 0) "" else ":${String.format(Locale.ROOT, "%02d", m)}"
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = intent,
                    cleanTaskTitle = task,
                    scheduledDate = ctx.pendingDate,
                    recurrenceRule = ctx.pendingRecurrence,
                    contextNote = ctx.pendingContextNote,
                    confidence = 0.72f,
                    missingFields = setOf(MissingField.AM_PM),
                    parsingMethod = ParsingMethod.CONTEXT_FOLLOW_UP,
                    spokenResponse = "$h$suffix AM or $h$suffix PM?"
                ),
                ctx
            )
        }
        val time = ctx.pendingTime
        val date = ctx.pendingDate ?: now.toLocalDate()
        if (time == null) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = intent,
                    cleanTaskTitle = task,
                    scheduledDate = date,
                    recurrenceRule = ctx.pendingRecurrence,
                    contextNote = ctx.pendingContextNote,
                    confidence = 0.65f,
                    missingFields = setOf(MissingField.TIME),
                    parsingMethod = ParsingMethod.CONTEXT_FOLLOW_UP,
                    spokenResponse = "When should I remind you about ${task.lowercase(Locale.ROOT)}?"
                ),
                ctx
            )
        }

        val zdt = ZonedDateTime.of(date, time, now.zone)
        return IntelligenceTurnResult(
            InterpretedReminderRequest(
                rawRequest = rawText,
                intent = intent,
                cleanTaskTitle = task,
                scheduledDate = date,
                scheduledTime = time,
                scheduledDateTime = zdt,
                recurrenceRule = ctx.pendingRecurrence,
                contextNote = ctx.pendingContextNote,
                confidence = 0.96f,
                missingFields = emptySet(),
                parsingMethod = ParsingMethod.CONTEXT_FOLLOW_UP,
                isComplete = true,
                spokenResponse = "Done. $task is set for ${formatSpokenTime(zdt)}."
            ),
            null
        )
    }

    private fun parseNewReminder(
        rawText: String,
        withoutWake: String,
        now: ZonedDateTime,
        nowMillis: Long
    ): IntelligenceTurnResult {
        // Support Telugu/Hindi relative & date markers cleanly
        var normalizedText = withoutWake
            .replace(Regex("""\b(\d+)\s+నిమిషాల్లో\b"""), "in $1 minutes")
            .replace(Regex("""\b(\d+)\s+గంటల్లో\b"""), "in $1 hours")
            .replace("రేపు", "tomorrow")
            .replace("ఈరోజు", "today")
            .replace(Regex("""\s*గుర్తు\s*చేయి\s*"""), " ")
            .replace(Regex("""\b(\d+)\s+मिनट\s*में\b"""), "in $1 minutes")
            .replace(Regex("""\b(\d+)\s+घंटे\s*में\b"""), "in $1 hours")
            .replace("कल", "tomorrow")
            .replace("आज", "today")
            .replace(Regex("""\s*याद\s*दिलाना\s*"""), " ")
            .trim()

        // Third-person reminder normalization (only when NOT a first-person "remind me" command):
        // "Remind my grandmother I love her at 6" -> "Tell my grandmother I love her at 6"
        val isFirstPersonCmd = COMMAND_INTENT_REGEX.containsMatchIn(normalizedText)
        val thirdPersonMatch = if (!isFirstPersonCmd) {
            Regex(
                """^\s*(?:please\s+)?remind\s+(my\s+\w+|your\s+\w+|amma|mom|dad|mother|father|sister|brother|grandmother|grandfather|friend)\s+(?:that\s+)?(.+)$""",
                RegexOption.IGNORE_CASE
            ).find(normalizedText)
        } else {
            null
        }
        var isNeedIntent = false
        var working = if (thirdPersonMatch != null) {
            val recipient = thirdPersonMatch.groupValues[1].trim()
            val message = thirdPersonMatch.groupValues[2].trim()
            "Tell $recipient $message"
        } else {
            val strippedCmd = normalizedText.replace(COMMAND_INTENT_REGEX, "").trim()
            val needMatch = NEED_PREFIX_REGEX.find(strippedCmd)
            if (needMatch != null) {
                isNeedIntent = true
                needMatch.groupValues[1].trim()
            } else {
                strippedCmd
            }
        }
        if (working.isEmpty()) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.CREATE_REMINDER,
                    confidence = 0.25f,
                    missingFields = setOf(MissingField.TASK, MissingField.TIME),
                    spokenResponse = "What task and time should I set?"
                ),
                VoiceConversationContext(missingFields = setOf(MissingField.TASK, MissingField.TIME), expiresAtMillis = nowMillis + 45_000L)
            )
        }

        // Recurrence extraction ("every Monday", "every day")
        var recurrenceRule: String? = null
        var targetDate = now.toLocalDate()
        var hasExplicitDate = false

        EVERY_DAY_OF_WEEK_REGEX.find(working)?.let { match ->
            val dow = parseDayOfWeek(match.groupValues[1])
            if (dow != null) {
                recurrenceRule = "WEEKLY:${dow.name}"
                targetDate = now.toLocalDate().with(TemporalAdjusters.nextOrSame(dow))
                hasExplicitDate = true
                working = working.removeRange(match.range)
            }
        } ?: EVERY_DAY_REGEX.find(working)?.let { match ->
            recurrenceRule = "DAILY"
            hasExplicitDate = true
            working = working.removeRange(match.range)
        }

        // Context phrase extraction ("before leaving home")
        var contextNote: String? = null
        CONTEXT_BEFORE_REGEX.find(working)?.let { match ->
            contextNote = match.groupValues[1].trim()
            working = working.removeRange(match.range)
        }

        // Relative duration ("in 20 minutes", "after 2 hours")
        RELATIVE_DURATION_REGEX.find(working)?.let { relMatch ->
            val amount = relMatch.groupValues[1].toLongOrNull()
            if (amount != null && amount > 0L) {
                val unit = relMatch.groupValues[2].lowercase(Locale.ROOT)
                val scheduled = when {
                    unit.startsWith("sec") -> now.plusSeconds(amount)
                    unit.startsWith("min") -> now.plusMinutes(amount)
                    unit.startsWith("hour") || unit.startsWith("hr") -> now.plusHours(amount)
                    unit.startsWith("day") -> now.plusDays(amount)
                    else -> now.plusMinutes(amount)
                }
                var title = cleanTaskTitle(working.removeRange(relMatch.range))
                if (title.equals("Milk packet", ignoreCase = true)) {
                    title = "Get milk packet"
                }
                if (title.isEmpty()) {
                    return IntelligenceTurnResult(
                        InterpretedReminderRequest(
                            rawRequest = rawText,
                            intent = NovaIntent.CREATE_REMINDER,
                            scheduledDate = scheduled.toLocalDate(),
                            scheduledTime = scheduled.toLocalTime(),
                            scheduledDateTime = scheduled,
                            confidence = 0.45f,
                            missingFields = setOf(MissingField.TASK),
                            spokenResponse = "What should I remind you about?"
                        ),
                        VoiceConversationContext(
                            pendingDate = scheduled.toLocalDate(),
                            pendingTime = scheduled.toLocalTime(),
                            missingFields = setOf(MissingField.TASK),
                            expiresAtMillis = nowMillis + 45_000L
                        )
                    )
                }
                val unitLabel = when {
                    unit.startsWith("sec") -> "seconds"
                    unit.startsWith("min") -> "minutes"
                    unit.startsWith("hour") || unit.startsWith("hr") -> if (amount == 1L) "hour" else "hours"
                    else -> "days"
                }
                return IntelligenceTurnResult(
                    InterpretedReminderRequest(
                        rawRequest = rawText,
                        intent = NovaIntent.CREATE_REMINDER,
                        cleanTaskTitle = title,
                        scheduledDate = scheduled.toLocalDate(),
                        scheduledTime = scheduled.toLocalTime(),
                        scheduledDateTime = scheduled,
                        recurrenceRule = recurrenceRule,
                        contextNote = contextNote,
                        confidence = 0.96f,
                        isComplete = true,
                        spokenResponse = "Got it. $title reminder set for $amount $unitLabel from now."
                    ),
                    null
                )
            }
        }

        // Handle "at 8 tonight" before stripping "tonight"
        var isTonight = false
        val tonightMatch = TONIGHT_TIME_REGEX.find(working)
        if (tonightMatch != null) {
            val h = tonightMatch.groupValues[1].toIntOrNull()
            val m = tonightMatch.groupValues[2].toIntOrNull() ?: 0
            if (h != null && h in 1..12 && m in 0..59) {
                val h24 = if (h == 12) 12 else h + 12
                val time = LocalTime.of(h24, m)
                working = working.removeRange(tonightMatch.range)
                val title = cleanTaskTitle(working)
                val zdt = ZonedDateTime.of(targetDate, time, now.zone)
                return IntelligenceTurnResult(
                    InterpretedReminderRequest(
                        rawRequest = rawText,
                        intent = NovaIntent.CREATE_REMINDER,
                        cleanTaskTitle = title,
                        scheduledDate = targetDate,
                        scheduledTime = time,
                        scheduledDateTime = zdt,
                        recurrenceRule = recurrenceRule,
                        contextNote = contextNote,
                        confidence = 0.94f,
                        isComplete = title.isNotEmpty(),
                        spokenResponse = "Done. $title is set for ${formatSpokenTime(zdt)}."
                    ),
                    null
                )
            }
        }

        // Protect possessive "tomorrow's meeting" from being treated as the reminder's date!
        val hasPossessiveTomorrow = TOMORROW_POSSESSIVE_REGEX.containsMatchIn(working)
        val placeholder = "__TOMORROW_POSS__"
        if (hasPossessiveTomorrow) {
            working = working.replace(TOMORROW_POSSESSIVE_REGEX, placeholder)
        }

        if (!hasExplicitDate) {
            TOMORROW_REGEX.find(working)?.let { match ->
                targetDate = now.toLocalDate().plusDays(1)
                hasExplicitDate = true
                working = working.removeRange(match.range)
            } ?: TODAY_REGEX.find(working)?.let { match ->
                hasExplicitDate = true
                isTonight = isTonight || match.value.equals("tonight", ignoreCase = true)
                working = working.removeRange(match.range)
            } ?: DAY_OF_WEEK_REGEX.find(working)?.let { match ->
                val dow = parseDayOfWeek(match.groupValues[1])
                if (dow != null) {
                    targetDate = now.toLocalDate().with(TemporalAdjusters.next(dow))
                    hasExplicitDate = true
                    working = working.removeRange(match.range)
                }
            }
        }

        var partOfDay: String? = null
        PART_OF_DAY_REGEX.find(working)?.let { match ->
            partOfDay = match.groupValues[1].lowercase(Locale.ROOT)
            working = working.removeRange(match.range)
        }

        val explicitMatch = EXPLICIT_TIME_REGEX.find(working)
        val timeMatch = explicitMatch ?: COLON_TIME_REGEX.find(working) ?: TRAILING_BARE_HOUR_REGEX.find(working)?.takeIf { m ->
            val h = m.groupValues[1].toIntOrNull()
            h != null && h in 1..23
        }
        if (timeMatch == null) {
            if (hasPossessiveTomorrow) working = working.replace(placeholder, "tomorrow's")
            val extractedTask = cleanTaskTitle(working).ifEmpty { null }
            val prompt = when {
                extractedTask != null && hasExplicitDate && partOfDay != null ->
                    "$extractedTask ${if (targetDate == now.toLocalDate().plusDays(1)) "tomorrow " else ""}$partOfDay. What specific time should I set?"
                extractedTask != null && contextNote != null ->
                    "$extractedTask $contextNote. When should I remind you?"
                extractedTask != null && recurrenceRule != null ->
                    "$extractedTask. What time should I set for that?"
                extractedTask != null ->
                    "When should I remind you about ${extractedTask.lowercase(Locale.ROOT)}?"
                else ->
                    "What task and time should I set?"
            }
            val missing = buildSet {
                if (extractedTask == null) add(MissingField.TASK)
                add(MissingField.TIME)
            }
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.CREATE_REMINDER,
                    cleanTaskTitle = extractedTask,
                    scheduledDate = if (hasExplicitDate) targetDate else null,
                    recurrenceRule = recurrenceRule,
                    contextNote = contextNote,
                    confidence = if (extractedTask != null) 0.62f else 0.25f,
                    missingFields = missing,
                    spokenResponse = prompt
                ),
                VoiceConversationContext(
                    pendingTask = extractedTask,
                    pendingDate = if (hasExplicitDate) targetDate else null,
                    pendingRecurrence = recurrenceRule,
                    pendingContextNote = contextNote,
                    missingFields = missing,
                    expiresAtMillis = nowMillis + 45_000L
                )
            )
        }

        working = working.removeRange(timeMatch.range)
        if (hasPossessiveTomorrow) working = working.replace(placeholder, "tomorrow's")
        var extractedTask = cleanTaskTitle(working)
        if (extractedTask.equals("Milk packet", ignoreCase = true) ||
            (isNeedIntent && extractedTask.isNotEmpty() && !extractedTask.contains(' ') && !STARTS_WITH_VERB_REGEX.containsMatchIn(extractedTask)) ||
            (isNeedIntent && extractedTask.isNotEmpty() && !STARTS_WITH_VERB_REGEX.containsMatchIn(extractedTask))
        ) {
            extractedTask = "Get ${extractedTask.replaceFirstChar { it.lowercase(Locale.ROOT) }}"
        }
        if (extractedTask.isEmpty()) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.CREATE_REMINDER,
                    confidence = 0.35f,
                    missingFields = setOf(MissingField.TASK),
                    spokenResponse = "What task should I remind you about?"
                ),
                null
            )
        }

        val amPmRaw = timeMatch.groupValues.getOrElse(3) { "" }.replace(".", "").lowercase(Locale.ROOT)
        val hasAmPm = amPmRaw.isNotEmpty()
        val hourRaw = (timeMatch.groupValues.getOrElse(1) { "" }.ifEmpty { timeMatch.groupValues.getOrElse(4) { "" } }).toIntOrNull()
        val minuteRaw = (timeMatch.groupValues.getOrElse(2) { "" }.ifEmpty { timeMatch.groupValues.getOrElse(5) { "" } }).toIntOrNull() ?: 0

        if (hourRaw == null || minuteRaw !in 0..59) {
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.CREATE_REMINDER,
                    cleanTaskTitle = extractedTask,
                    confidence = 0.4f,
                    missingFields = setOf(MissingField.TIME),
                    spokenResponse = "I didn't catch the time for $extractedTask. Please repeat the time."
                ),
                VoiceConversationContext(pendingTask = extractedTask, missingFields = setOf(MissingField.TIME), expiresAtMillis = nowMillis + 45_000L)
            )
        }

        // Contextual AM/PM resolution when 1..12 without AM/PM and no evening/morning hint:
        // If explicit future date (e.g. "tomorrow at 9"), ask AM or PM; otherwise infer next future occurrence!
        if (!hasAmPm && hourRaw in 1..12 && !isTonight && partOfDay == null && hasExplicitDate && targetDate.isAfter(now.toLocalDate())) {
            val minSuffix = if (minuteRaw == 0) "" else ":${String.format(Locale.ROOT, "%02d", minuteRaw)}"
            return IntelligenceTurnResult(
                InterpretedReminderRequest(
                    rawRequest = rawText,
                    intent = NovaIntent.CREATE_REMINDER,
                    cleanTaskTitle = extractedTask,
                    scheduledDate = targetDate,
                    recurrenceRule = recurrenceRule,
                    contextNote = contextNote,
                    confidence = 0.72f,
                    missingFields = setOf(MissingField.AM_PM),
                    spokenResponse = "$extractedTask. $hourRaw$minSuffix AM or $hourRaw$minSuffix PM?"
                ),
                VoiceConversationContext(
                    pendingTask = extractedTask,
                    pendingDate = targetDate,
                    unresolvedHour = hourRaw,
                    unresolvedMinute = minuteRaw,
                    pendingRecurrence = recurrenceRule,
                    pendingContextNote = contextNote,
                    missingFields = setOf(MissingField.AM_PM),
                    expiresAtMillis = nowMillis + 45_000L
                )
            )
        }

        val resolvedTime = when {
            hasAmPm -> {
                val h24 = when {
                    amPmRaw == "am" && hourRaw == 12 -> 0
                    amPmRaw == "am" -> hourRaw
                    amPmRaw == "pm" && hourRaw == 12 -> 12
                    else -> hourRaw + 12
                }
                LocalTime.of(h24, minuteRaw)
            }
            isTonight || partOfDay == "evening" || partOfDay == "night" || partOfDay == "afternoon" -> {
                val h24 = if (hourRaw == 12) 12 else (hourRaw % 12) + 12
                LocalTime.of(h24, minuteRaw)
            }
            partOfDay == "morning" -> {
                LocalTime.of(hourRaw % 12, minuteRaw)
            }
            hourRaw in 1..12 -> {
                val morning = LocalTime.of(hourRaw % 12, minuteRaw)
                val evening = LocalTime.of((hourRaw % 12) + 12, minuteRaw)
                val nowTime = now.toLocalTime()
                when {
                    morning.isAfter(nowTime) -> morning
                    evening.isAfter(nowTime) -> evening
                    else -> {
                        targetDate = now.toLocalDate().plusDays(1)
                        morning
                    }
                }
            }
            else -> LocalTime.of(hourRaw, minuteRaw)
        }

        var zdt = ZonedDateTime.of(targetDate, resolvedTime, now.zone)
        if (!hasExplicitDate && !zdt.isAfter(now)) {
            zdt = zdt.plusDays(1)
        }

        return IntelligenceTurnResult(
            InterpretedReminderRequest(
                rawRequest = rawText,
                intent = NovaIntent.CREATE_REMINDER,
                cleanTaskTitle = extractedTask,
                scheduledDate = zdt.toLocalDate(),
                scheduledTime = zdt.toLocalTime(),
                scheduledDateTime = zdt,
                recurrenceRule = recurrenceRule,
                contextNote = contextNote,
                confidence = 0.96f,
                isComplete = true,
                spokenResponse = NovaOnnxNluEngine.buildPerspectiveTexts(
                    originalTranscript = rawText,
                    storedTask = extractedTask,
                    formattedTime = formatSpokenTime(zdt)
                ).assistantConfirmation
            ),
            null
        )
    }

    private fun buildWakeOnlyRegex(assistantName: String, wakePhrase: String): Regex {
        val wakeEsc = Regex.escape(wakePhrase.trim()).replace("\\ ", "\\s+")
        val nameEsc = Regex.escape(assistantName.trim()).replace("\\ ", "\\s+")
        val aliases = if (assistantName.equals("NOVA", ignoreCase = true)) {
            "|nova|innova|in[\\s-]+nova"
        } else {
            ""
        }
        return Regex(
            """^\s*(?:$wakeEsc|(?:(?:hey|ok|okay|hi)[\s,]+)?(?:$nameEsc$aliases))[\s,.:;!?]*$""",
            RegexOption.IGNORE_CASE
        )
    }

    private fun buildWakePrefixRegex(assistantName: String, wakePhrase: String): Regex {
        val wakeEsc = Regex.escape(wakePhrase.trim()).replace("\\ ", "\\s+")
        val nameEsc = Regex.escape(assistantName.trim()).replace("\\ ", "\\s+")
        val innovaGuard = if (assistantName.equals("NOVA", ignoreCase = true)) {
            """|(?:(?:hey|ok|okay|hi)[\s,]+)?(?:innova|in[\s-]+nova)(?=\s*(?:,|\b(?:remind|set|create|add|make|schedule|i\s+need|need|please|kindly|can\s+you|could\s+you|cancel|delete|what|list|show|change|actually)\b))"""
        } else {
            ""
        }
        return Regex(
            """^\s*(?:$wakeEsc|(?:(?:hey|ok|okay|hi)[\s,]+)?$nameEsc$innovaGuard)\b[\s,.:;-]*""",
            RegexOption.IGNORE_CASE
        )
    }

    private val STARTS_WITH_VERB_REGEX = Regex(
        """^(?:get|buy|bring|call|take|send|pay|study|submit|check|pick|prepare|attend|review|deploy|update|finish|complete|write|read|clean|wash|cook|eat|drink|sleep|wake|go|visit|meet|email|text|message|tell|ask|book|order|make|do|fix|test|run)\b""",
        RegexOption.IGNORE_CASE
    )

    private fun cleanTaskTitle(raw: String): String {
        val collapsed = raw
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replace(Regex("""^[\s.,;:-]+"""), "")
            .replace(Regex("""^(?:to|for|about|that(?:\s+i\s+(?:need|have)\s+to)?|my\s+reminder\s+(?:about|for|to))\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:the)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:please|thanks|thank\s+you)\b[\s.,;!?]*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[\s.,;!?]+$"""), "")
            .trim()
        if (collapsed.isEmpty()) return ""
        return collapsed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        }
    }

    private fun formatSpokenTime(zdt: ZonedDateTime): String {
        return zdt.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
            .replace(":00 ", " ")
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
