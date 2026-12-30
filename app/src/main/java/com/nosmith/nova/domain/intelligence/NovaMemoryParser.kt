package com.nosmith.nova.domain.intelligence

import java.util.Locale

enum class MemoryIntentType {
    SAVE,
    RETRIEVE,
    UPDATE,
    DELETE,
    LIST
}

data class ParsedMemoryCommand(
    val intent: MemoryIntentType,
    val subject: String = "",
    val content: String = "",
    val normalizedStatement: String = ""
)

/**
 * Deterministic local NLU for explicit user memory commands (SAVE / RETRIEVE / UPDATE / DELETE / LIST).
 * Supports English, Telugu, and mixed Telugu-English phrasing with grammatical my->your normalization.
 * Never treats casual questions or reminder commands as memories.
 */
object NovaMemoryParser {

    private val LIST_REGEX = Regex(
        """^\s*(?:what\s+(?:all\s+)?do\s+you\s+remember|list\s+(?:all\s+)?(?:my\s+)?memor(?:y|ies)|show\s+(?:all\s+)?(?:my\s+)?memor(?:y|ies)|what\s+(?:have\s+you\s+)?saved)\s*\??\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val DELETE_REGEX = Regex(
        """^\s*(?:please\s+)?(?:forget|delete|remove|clear|erase)\s+(?:where\s+|the\s+old\s+location\s+of\s+|my\s+memory\s+(?:about|of|for)\s+|the\s+memory\s+(?:about|of|for)\s+)?(.+?)(?:\s+is|\s+are)?[\s.?!]*$""",
        RegexOption.IGNORE_CASE
    )

    private val UPDATE_REGEX = Regex(
        """^\s*(?:i\s+)?(?:moved|shifted|relocated|put|kept|left|placed|stored|changed|updated)\s+(?:my\s+|the\s+)?(.+?)\s+(?:to|into|inside|onto|at|in|under|behind|near|on)\s+(.+?)[\s.?!]*$""",
        RegexOption.IGNORE_CASE
    )

    private val RETRIEVE_REGEX = Regex(
        """^\s*(?:(?:tell\s+me|can\s+you\s+tell\s+me)\s+)?(?:where(?:'s|\s+(?:(?:did|do)\s+i\s+(?:keep|put|place|leave|store)\s+|(?:is|are|was|were)\s+)|\s+)|what(?:'s|\s+(?:is|are)\s+))(?:my\s+|the\s+)?(.+?)(?:\s+(?:kept|placed|located|stored|is|are))?[\s.?!]*$""",
        RegexOption.IGNORE_CASE
    )

    private val SAVE_REMEMBER_PREFIX_REGEX = Regex(
        """^\s*(?:please\s+)?(?:remember(?:\s+that)?|note(?:\s+that)?|save(?:\s+that)?|keep\s+in\s+mind(?:\s+that)?)\s+(.+?)[\s.?!]*$""",
        RegexOption.IGNORE_CASE
    )

    private val FACTUAL_LOCATION_REGEX = Regex(
        """^\s*(?:my\s+|the\s+)?([a-zA-Z0-9\u0C00-\u0C7F\s]{2,40}?)\s+(is|are)\s+((?:in|on|at|inside|under|behind|near|next\s+to|by|kept\s+in|kept\s+at)\s+.+?)[\s.?!]*$""",
        RegexOption.IGNORE_CASE
    )

    private val TELUGU_RETRIEVE_REGEX = Regex(
        """^\s*(?:నా\s+|naa?\s+)?(.+?)\s+(?:ఎక్కడ\s+(?:ఉంది|ఉన్నాయి|పెట్టాను)|ekkada\s+(?:undi|unnayi|pettanu)|kahan\s+(?:hai|hain|rakha))\s*\??\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val TELUGU_SAVE_REGEX = Regex(
        """^\s*(?:నా\s+)?(.+?)\s+(.+?)\s*(?:లో|పైన|దగ్గర)\s+(?:ఉంది|ఉన్నాయి)(?:\s+అని\s+గుర్తు\s+పెట్టుకో)?[\s.?!]*$""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        rawInput: String,
        assistantName: String = "NOVA",
        wakePhrase: String = "Hey NOVA"
    ): ParsedMemoryCommand? {
        val stripped = stripWake(rawInput.trim(), assistantName, wakePhrase)
        if (stripped.isEmpty()) return null

        // Do not hijack reminder creation commands
        if (Regex("""\b(?:remind\s+me|set\s+(?:me\s+)?a\s+reminder|i\s+need\s+milk)\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(stripped)
        ) {
            return null
        }

        if (LIST_REGEX.matches(stripped)) {
            return ParsedMemoryCommand(intent = MemoryIntentType.LIST)
        }

        TELUGU_RETRIEVE_REGEX.find(stripped)?.let { m ->
            val subj = cleanSubject(m.groupValues[1])
            if (subj.isNotEmpty()) {
                return ParsedMemoryCommand(intent = MemoryIntentType.RETRIEVE, subject = subj)
            }
        }

        RETRIEVE_REGEX.find(stripped)?.let { m ->
            val subj = cleanSubject(m.groupValues[1])
            if (subj.isNotEmpty()) {
                return ParsedMemoryCommand(intent = MemoryIntentType.RETRIEVE, subject = subj)
            }
        }

        DELETE_REGEX.find(stripped)?.let { m ->
            val subj = cleanSubject(m.groupValues[1])
            if (subj.isNotEmpty()) {
                return ParsedMemoryCommand(intent = MemoryIntentType.DELETE, subject = subj)
            }
        }

        UPDATE_REGEX.find(stripped)?.let { m ->
            val subj = cleanSubject(m.groupValues[1])
            val loc = "in ${m.groupValues[2].trim()}"
            if (subj.isNotEmpty()) {
                val verb = if (subj.endsWith("s") && !subj.endsWith("ss")) "are" else "is"
                return ParsedMemoryCommand(
                    intent = MemoryIntentType.UPDATE,
                    subject = subj,
                    content = normalizeToUserPerspective(loc),
                    normalizedStatement = "Your $subj $verb ${normalizeToUserPerspective(loc)}."
                )
            }
        }

        val savePrefixMatch = SAVE_REMEMBER_PREFIX_REGEX.find(stripped)
        val candidateFact = savePrefixMatch?.groupValues?.get(1) ?: stripped

        TELUGU_SAVE_REGEX.find(candidateFact)?.let { m ->
            val subj = cleanSubject(m.groupValues[1])
            val loc = m.groupValues[2].trim()
            if (subj.isNotEmpty() && loc.isNotEmpty()) {
                return ParsedMemoryCommand(
                    intent = MemoryIntentType.SAVE,
                    subject = subj,
                    content = loc,
                    normalizedStatement = "Your $subj is in $loc."
                )
            }
        }

        FACTUAL_LOCATION_REGEX.find(candidateFact)?.let { m ->
            val subj = cleanSubject(m.groupValues[1])
            val verb = m.groupValues[2].lowercase(Locale.ROOT)
            val loc = normalizeToUserPerspective(m.groupValues[3].trim())
            if (subj.isNotEmpty() && loc.isNotEmpty()) {
                return ParsedMemoryCommand(
                    intent = MemoryIntentType.SAVE,
                    subject = subj,
                    content = loc,
                    normalizedStatement = "Your $subj $verb $loc."
                )
            }
        }

        // When user explicitly says "remember/note/save that <subject> is/are <fact>", allow any fact
        if (savePrefixMatch != null) {
            val generalFact = Regex(
                """^\s*(?:my\s+|the\s+)?([a-zA-Z0-9\u0C00-\u0C7F\s]{2,40}?)\s+(is|are)\s+(.+?)[\s.?!]*$""",
                RegexOption.IGNORE_CASE
            ).find(candidateFact)
            if (generalFact != null) {
                val subj = cleanSubject(generalFact.groupValues[1])
                val verb = generalFact.groupValues[2].lowercase(Locale.ROOT)
                val fact = normalizeToUserPerspective(generalFact.groupValues[3].trim())
                if (subj.isNotEmpty() && fact.isNotEmpty()) {
                    return ParsedMemoryCommand(
                        intent = MemoryIntentType.SAVE,
                        subject = subj,
                        content = fact,
                        normalizedStatement = "Your $subj $verb $fact."
                    )
                }
            }
        }

        return null
    }

    /**
     * Converts first-person user phrasing to assistant-facing second-person phrasing:
     * "my" -> "your", "me" -> "you"/"your" depending on context.
     */
    fun normalizeToUserPerspective(text: String): String {
        return text
            .replace(Regex("""\bmy\b""", RegexOption.IGNORE_CASE), "your")
            .replace(Regex("""\bfor\s+me\b""", RegexOption.IGNORE_CASE), "for you")
            .replace(Regex("""\bwith\s+me\b""", RegexOption.IGNORE_CASE), "with you")
            .replace(Regex("""\bto\s+me\b""", RegexOption.IGNORE_CASE), "to you")
            .replace(Regex("""\bme\b""", RegexOption.IGNORE_CASE), "you")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun cleanSubject(raw: String): String =
        raw.trim()
            .replace(Regex("""^(?:my|the|a|an|where|naa?|mera|meri|mere)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+(?:is|are)$""", RegexOption.IGNORE_CASE), "")
            .trim()

    private fun stripWake(raw: String, assistantName: String, wakePhrase: String): String {
        val wakeEsc = Regex.escape(wakePhrase.trim()).replace("\\ ", "\\s+")
        val nameEsc = Regex.escape(assistantName.trim()).replace("\\ ", "\\s+")
        val prefix = Regex(
            """^\s*(?:$wakeEsc|(?:(?:hey|ok|okay|hi)[\s,]+)?$nameEsc)\b[\s,.:;-]*""",
            RegexOption.IGNORE_CASE
        )
        return raw.replace(prefix, "").trim()
    }
}
