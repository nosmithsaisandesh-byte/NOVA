package com.nosmith.nova.domain.model

enum class NovaThemePreset(
    val displayName: String,
    val primaryArgb: Long,
    val deepArgb: Long
) {
    NOSMITH_RED("NOSMITH Red", 0xFFFF263DL, 0xFF850D20L),
    CRIMSON("Crimson", 0xFFDC143CL, 0xFF6B071BL),
    CYBER_VIOLET("Cyber Violet", 0xFF9D4EDDL, 0xFF4A148CL),
    ICE_BLUE("Ice Blue", 0xFF00E5FFL, 0xFF005B75L),
    TOXIC_GREEN("Toxic Green", 0xFF39FF14L, 0xFF0E5A05L),
    AMBER("Amber", 0xFFFFB000L, 0xFF6E4700L),
    MONOCHROME("Monochrome", 0xFFF2F2F2L, 0xFF3A3A3AL),
    CUSTOM("Custom", 0xFFFF263DL, 0xFF850D20L);

    companion object {
        fun fromName(raw: String?): NovaThemePreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOSMITH_RED

        val standardPresets: List<NovaThemePreset> =
            listOf(NOSMITH_RED, CRIMSON, CYBER_VIOLET, ICE_BLUE, TOXIC_GREEN, AMBER, MONOCHROME)
    }
}

enum class NovaWakeSensitivity(val displayName: String, val minConfidence: Float) {
    LOW("Strict", 0.85f),
    BALANCED("Balanced", 0.65f),
    HIGH("Sensitive", 0.45f);

    companion object {
        fun fromName(raw: String?): NovaWakeSensitivity =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

/**
 * Computes a darkened secondary/container ARGB color from a primary ARGB accent.
 */
fun computeDeepAccentArgb(primaryArgb: Long, factor: Float = 0.42f): Long {
    val r = (((primaryArgb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
    val g = (((primaryArgb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
    val b = ((primaryArgb and 0xFF) * factor).toInt().coerceIn(0, 255)
    return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
}
