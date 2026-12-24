package com.nosmith.nova.domain.model

import java.time.ZonedDateTime

/**
 * Result of parsing a local voice or quick-entry reminder command.
 */
data class ParsedVoiceCommand(
    val rawText: String,
    val taskTitle: String,
    val scheduledDateTime: ZonedDateTime,
    val isRelativeDuration: Boolean,
    val isTimeAmbiguous: Boolean,
    val confidenceNote: String? = null
)
