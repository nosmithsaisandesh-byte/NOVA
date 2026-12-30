package com.nosmith.nova.domain.intelligence

import java.time.ZonedDateTime
import java.util.Locale

enum class NovaPersonalityMode(val displayName: String) {
    CHILL("Chill"),
    FOCUSED("Focused"),
    PLAYFUL("Playful");

    companion object {
        fun fromName(raw: String?): NovaPersonalityMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CHILL
    }
}

/**
 * Contextual personality and response selection engine for NOVA.
 * Ensures non-repetitive, natural, time-aware companion phrasing without fabricating tasks,
 * times, or memories.
 */
object NovaPersonalityEngine {

    private val lastPickedByBucket = mutableMapOf<String, Int>()

    private val morningGreetings = listOf(
        "Good morning! How's the day looking?",
        "Morning! Sleep well?",
        "Rise and shine. What's the plan today?",
        "Hey! Ready to get things moving?",
        "Good morning! Anything important on today's agenda?",
        "Morning! How are we doing today?"
    )

    private val afternoonGreetings = listOf(
        "Hey! How's your day going?",
        "Good afternoon! Everything under control?",
        "Back again? How's the day treating you?",
        "Hey, what's happening today?",
        "Hope your day's going smoothly. What are we doing?",
        "How's the afternoon treating you?"
    )

    private val eveningGreetings = listOf(
        "Evening! How did today go?",
        "Hey! Winding down or still getting things done?",
        "Good evening. Anything left on the agenda?",
        "You're back! How's everything?",
        "Long day? What can I help you remember?",
        "Evening! Got anything left to sort out?"
    )

    private val nightGreetings = listOf(
        "Still up? What's on your mind?",
        "Hey! One last thing before you call it a day?",
        "Working late today?",
        "It's getting late. Anything important to remember tomorrow?",
        "Late-night productivity session?",
        "Everything sorted for tomorrow?"
    )

    private val creationLeadIns = mapOf(
        NovaPersonalityMode.CHILL to listOf(
            "Got it!",
            "Consider it done.",
            "Locked in!",
            "Sure thing.",
            "Alright, that's on the list.",
            "All set.",
            "There we go.",
            "Got that sorted.",
            "You can leave that one to me."
        ),
        NovaPersonalityMode.FOCUSED to listOf(
            "Locked in.",
            "Scheduled.",
            "Confirmed.",
            "Set."
        ),
        NovaPersonalityMode.PLAYFUL to listOf(
            "Done! You won't have to keep it in your head.",
            "Locked in!",
            "Consider it done.",
            "All set — I've got your back."
        )
    )

    private val completionPhrases = listOf(
        "Nicely done!",
        "All sorted.",
        "One less thing to worry about.",
        "Done and dusted.",
        "Great, that's off your list.",
        "Task cleared!",
        "There we go. All done."
    )

    private val snoozePhrases = listOf(
        "No problem. I'll check back in a bit.",
        "Sure, giving you some more time.",
        "Alright, I'll remind you again shortly.",
        "No rush. I'll come back to this."
    )

    private val failurePhrases = listOf(
        "Didn't quite catch that.",
        "Could you say that again?",
        "That came through a little unclear.",
        "I missed that. Try once more?"
    )

    fun pickLaunchGreeting(
        now: ZonedDateTime = ZonedDateTime.now(),
        mode: NovaPersonalityMode = NovaPersonalityMode.CHILL,
        userName: String = ""
    ): String {
        val cleanName = userName.trim()
        val hour = now.hour
        if (cleanName.isNotEmpty()) {
            val namedPool = when (hour) {
                in 5..11 -> listOf(
                    "Good morning, $cleanName!",
                    "Morning, $cleanName! What's the plan today?",
                    "Hey $cleanName, ready to get things moving?"
                )
                in 12..16 -> listOf(
                    "Hey, $cleanName! How's your day going?",
                    "Good afternoon, $cleanName! Everything under control?",
                    "Welcome back, $cleanName. What's the plan?"
                )
                in 17..20 -> listOf(
                    "Evening, $cleanName! Everything sorted?",
                    "Hey $cleanName, how did today go?",
                    "Welcome back, $cleanName!"
                )
                else -> listOf(
                    "Still up, $cleanName? What's on your mind?",
                    "Hey $cleanName, one last thing before you call it a day?",
                    "Working late, $cleanName?"
                )
            }
            if (mode == NovaPersonalityMode.FOCUSED) {
                return when (hour) {
                    in 5..11 -> "Good morning, $cleanName."
                    in 12..16 -> "Good afternoon, $cleanName."
                    in 17..20 -> "Good evening, $cleanName."
                    else -> "Ready when you are, $cleanName."
                }
            }
            return pickNonRepeating("named_greeting_${hour / 4}", namedPool)
        }

        val pool = when (hour) {
            in 5..11 -> morningGreetings
            in 12..16 -> afternoonGreetings
            in 17..20 -> eveningGreetings
            else -> nightGreetings
        }
        return if (mode == NovaPersonalityMode.FOCUSED) {
            when (hour) {
                in 5..11 -> "Good morning. Ready when you are."
                in 12..16 -> "Good afternoon. Ready when you are."
                in 17..20 -> "Good evening. Ready when you are."
                else -> "Ready when you are."
            }
        } else {
            pickNonRepeating("greeting_${hour / 4}", pool)
        }
    }

    fun formatReminderConfirmation(
        timeLabel: String,
        mode: NovaPersonalityMode = NovaPersonalityMode.CHILL
    ): String {
        val lead = pickNonRepeating("create_${mode.name}", creationLeadIns[mode].orEmpty())
        val templates = listOf(
            "$lead I'll remind you at $timeLabel.",
            "$lead That's set for $timeLabel.",
            "$lead You're all set for $timeLabel.",
            "$lead Scheduled for $timeLabel."
        )
        return pickNonRepeating("confirm_tpl", templates)
    }

    fun pickCompletionPhrase(): String = pickNonRepeating("complete", completionPhrases)

    fun pickSnoozePhrase(): String = pickNonRepeating("snooze", snoozePhrases)

    fun pickRecognitionFailure(): String = pickNonRepeating("fail", failurePhrases)

    fun matchCasualConversation(
        rawText: String,
        assistantName: String = "NOVA",
        wakePhrase: String = "Hey NOVA"
    ): String? {
        val wakeEsc = Regex.escape(wakePhrase.trim()).replace("\\ ", "\\s+")
        val nameEsc = Regex.escape(assistantName.trim()).replace("\\ ", "\\s+")
        val clean = rawText.trim()
            .replace(Regex("""^\s*(?:$wakeEsc|(?:(?:hey|ok|okay|hi)[\s,]+)?$nameEsc)\b[\s,.:;-]*""", RegexOption.IGNORE_CASE), "")
            .trim()
            .lowercase(Locale.ROOT)
            .trimEnd('.', '!', '?', ' ')

        if (clean.isEmpty()) return null

        return when {
            Regex("""^(?:thanks|thank\s+you|thx|cheers)(?:\s+nova)?$""").matches(clean) ->
                pickNonRepeating("casual_thanks", listOf("Anytime!", "You got it.", "Always happy to help.", "No problem!"))
            Regex("""^(?:how\s+are\s+you|how\s+is\s+it\s+going|how'?s\s+it\s+going|what'?s\s+up)$""").matches(clean) ->
                pickNonRepeating("casual_how", listOf("Doing great. Ready when you are.", "All systems good. How about you?", "Pretty good! What's happening?"))
            Regex("""^(?:good\s+night|gn|night)$""").matches(clean) ->
                pickNonRepeating("casual_gn", listOf("Good night! Rest well.", "Night! I'll be here when you need me.", "Get some rest. See you tomorrow!"))
            Regex("""^(?:good\s+morning|gm)$""").matches(clean) ->
                pickNonRepeating("casual_gm", listOf("Good morning! What's the plan?", "Morning! What are we getting done today?"))
            Regex("""^(?:hello|hi|hey)$""").matches(clean) ->
                pickNonRepeating("casual_hi", listOf("Hey! What's on your mind?", "Hi there. Ready when you are."))
            else -> null
        }
    }

    @Synchronized
    private fun pickNonRepeating(bucket: String, pool: List<String>): String {
        if (pool.isEmpty()) return ""
        if (pool.size == 1) return pool[0]
        val prev = lastPickedByBucket[bucket] ?: -1
        val candidates = pool.indices.filter { it != prev }
        val chosen = candidates.random()
        lastPickedByBucket[bucket] = chosen
        return pool[chosen]
    }
}
