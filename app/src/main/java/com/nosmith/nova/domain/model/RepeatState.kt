package com.nosmith.nova.domain.model

/**
 * Lifecycle state of a reminder's alert loop.
 */
enum class RepeatState {
    IDLE,
    PRE_ALERT,
    ALERTING,
    REPEATING,
    SNOOZED,
    COMPLETED,
    PAUSED
}
