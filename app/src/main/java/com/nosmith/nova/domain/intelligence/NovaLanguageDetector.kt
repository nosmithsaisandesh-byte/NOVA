package com.nosmith.nova.domain.intelligence

import com.nosmith.nova.domain.model.NovaLanguage

enum class DetectionSource {
    RECOGNIZER_NATIVE,
    TRANSCRIPT_SCRIPT,
    EXPLICIT_SELECTION,
    AMBIGUOUS_SHORT
}

data class DetectedLanguageResult(
    val language: NovaLanguage?,
    val languageTag: String,
    val displayLabel: String,
    val isMixed: Boolean,
    val source: DetectionSource
)

/**
 * Transparent local language identification for AUTO mode and script analysis.
 * Supports Telugu script (\u0C00-\u0C7F), Devanagari/Hindi (\u0900-\u097F), English (Latin),
 * and mixed-script utterances without mutating or auto-translating the transcript.
 */
object NovaLanguageDetector {

    fun detect(
        transcript: String,
        recognizerDetectedTag: String? = null,
        explicitLanguage: NovaLanguage = NovaLanguage.AUTO
    ): DetectedLanguageResult {
        if (explicitLanguage != NovaLanguage.AUTO && explicitLanguage.tag != null) {
            return DetectedLanguageResult(
                language = explicitLanguage,
                languageTag = explicitLanguage.tag,
                displayLabel = explicitLanguage.displayName,
                isMixed = false,
                source = DetectionSource.EXPLICIT_SELECTION
            )
        }

        val counts = countScripts(transcript)

        if (!recognizerDetectedTag.isNullOrBlank()) {
            val mapped = mapTag(recognizerDetectedTag)
            val isMixed = (counts.telugu > 0 && counts.latin > 0) ||
                (counts.devanagari > 0 && counts.latin > 0)
            val label = when {
                mapped == NovaLanguage.TE_IN && isMixed -> "Telugu + English (Detected)"
                mapped == NovaLanguage.HI_IN && isMixed -> "Hindi + English (Detected)"
                mapped != null -> "${mapped.displayName} (Detected)"
                else -> recognizerDetectedTag
            }
            return DetectedLanguageResult(
                language = mapped,
                languageTag = recognizerDetectedTag,
                displayLabel = label,
                isMixed = isMixed,
                source = DetectionSource.RECOGNIZER_NATIVE
            )
        }

        if (counts.telugu > 0 && counts.latin > 0) {
            return DetectedLanguageResult(
                language = NovaLanguage.TE_IN,
                languageTag = "te-IN",
                displayLabel = "Telugu + English (Mixed)",
                isMixed = true,
                source = DetectionSource.TRANSCRIPT_SCRIPT
            )
        }
        if (counts.telugu > 0) {
            return DetectedLanguageResult(
                language = NovaLanguage.TE_IN,
                languageTag = "te-IN",
                displayLabel = "Telugu (te-IN)",
                isMixed = false,
                source = DetectionSource.TRANSCRIPT_SCRIPT
            )
        }
        if (counts.devanagari > 0 && counts.latin > 0) {
            return DetectedLanguageResult(
                language = NovaLanguage.HI_IN,
                languageTag = "hi-IN",
                displayLabel = "Hindi + English (Mixed)",
                isMixed = true,
                source = DetectionSource.TRANSCRIPT_SCRIPT
            )
        }
        if (counts.devanagari > 0) {
            return DetectedLanguageResult(
                language = NovaLanguage.HI_IN,
                languageTag = "hi-IN",
                displayLabel = "Hindi (hi-IN)",
                isMixed = false,
                source = DetectionSource.TRANSCRIPT_SCRIPT
            )
        }
        if (counts.latin > 0) {
            val words = transcript.trim().split(Regex("""\s+""")).count { it.isNotBlank() }
            if (words <= 2) {
                return DetectedLanguageResult(
                    language = null,
                    languageTag = "und",
                    displayLabel = "Short / Ambiguous",
                    isMixed = false,
                    source = DetectionSource.AMBIGUOUS_SHORT
                )
            }
            return DetectedLanguageResult(
                language = NovaLanguage.EN_IN,
                languageTag = "en-IN",
                displayLabel = "English (en-IN)",
                isMixed = false,
                source = DetectionSource.TRANSCRIPT_SCRIPT
            )
        }

        return DetectedLanguageResult(
            language = null,
            languageTag = "und",
            displayLabel = "Unknown",
            isMixed = false,
            source = DetectionSource.AMBIGUOUS_SHORT
        )
    }

    private fun mapTag(tag: String): NovaLanguage? {
        val lower = tag.lowercase()
        return when {
            lower.startsWith("te") -> NovaLanguage.TE_IN
            lower.startsWith("hi") -> NovaLanguage.HI_IN
            lower.startsWith("en") -> NovaLanguage.EN_IN
            else -> null
        }
    }

    private data class ScriptCounts(val telugu: Int, val devanagari: Int, val latin: Int)

    private fun countScripts(text: String): ScriptCounts {
        var te = 0
        var hi = 0
        var en = 0
        for (ch in text) {
            when (ch.code) {
                in 0x0C00..0x0C7F -> te++
                in 0x0900..0x097F -> hi++
                in 'a'.code..'z'.code, in 'A'.code..'Z'.code -> en++
            }
        }
        return ScriptCounts(te, hi, en)
    }
}
