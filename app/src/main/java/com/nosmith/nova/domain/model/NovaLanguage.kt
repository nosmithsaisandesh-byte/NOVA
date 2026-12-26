package com.nosmith.nova.domain.model

enum class NovaLanguage(
    val tag: String?,
    val displayName: String,
    val nativeLabel: String
) {
    AUTO(
        tag = null,
        displayName = "System Default (Auto)",
        nativeLabel = "AUTO"
    ),
    EN_IN(
        tag = "en-IN",
        displayName = "English (India)",
        nativeLabel = "EN-IN"
    ),
    TE_IN(
        tag = "te-IN",
        displayName = "Telugu (India)",
        nativeLabel = "తెలుగు"
    ),
    HI_IN(
        tag = "hi-IN",
        displayName = "Hindi (India)",
        nativeLabel = "हिन्दी"
    );

    companion object {
        fun fromName(name: String?): NovaLanguage =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}
