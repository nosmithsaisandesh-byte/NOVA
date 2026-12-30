package com.nosmith.nova.domain.model

enum class NovaThemePreset(
    val displayName: String,
    val primaryArgb: Long,
    val deepArgb: Long
) {
    NOSMITH_RED("NOS Crimson", 0xFFFF263DL, 0xFF850D20L),
    OBSIDIAN("Obsidian", 0xFF9CA3AFL, 0xFF1F242DL),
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
            listOf(NOSMITH_RED, OBSIDIAN, CYBER_VIOLET, ICE_BLUE, TOXIC_GREEN, AMBER, MONOCHROME)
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

enum class NovaOrbStyle(val displayName: String) {
    CLASSIC("Classic"),
    CYBERPUNK("Cyberpunk"),
    ORGANIC("Organic"),
    HOLOGRAPHIC("Holographic"),
    MINIMAL("Minimal");

    companion object {
        fun fromName(raw: String?): NovaOrbStyle = when (raw?.uppercase()) {
            "CLASSIC", "LIQUID_CORE" -> CLASSIC
            "CYBERPUNK" -> CYBERPUNK
            "ORGANIC", "PLASMA" -> ORGANIC
            "HOLOGRAPHIC", "GLASS" -> HOLOGRAPHIC
            "MINIMAL", "MINIMAL_PULSE" -> MINIMAL
            else -> CLASSIC
        }
    }
}

enum class NovaEyeShape(val displayName: String) {
    CYLINDER("Cylinder"),
    ROUND("Round"),
    CYBER_SLIT("Cyber Slit");

    companion object {
        fun fromName(raw: String?): NovaEyeShape =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CYLINDER
    }
}

enum class NovaBlinkCadence(val displayName: String, val multiplier: Float) {
    RELAXED("Relaxed", 1.45f),
    NATURAL("Natural", 1.0f),
    LIVELY("Lively", 0.65f);

    companion object {
        fun fromName(raw: String?): NovaBlinkCadence =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NATURAL
    }
}

enum class NovaMotionIntensity(val displayName: String, val scale: Float) {
    SUBTLE("Subtle", 0.5f),
    BALANCED("Balanced", 1.0f),
    EXPRESSIVE("Expressive", 1.4f);

    companion object {
        fun fromName(raw: String?): NovaMotionIntensity =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

enum class NovaBlurStrength(val displayName: String, val alphaScale: Float, val ghostCount: Int) {
    OFF("Off", 0f, 0),
    LOW("Low", 0.16f, 2),
    MEDIUM("Medium", 0.28f, 3),
    HIGH("High", 0.40f, 3);

    companion object {
        fun fromName(raw: String?): NovaBlurStrength =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class NovaAnimSpeed(val displayName: String, val durationMultiplier: Float) {
    RELAXED("Relaxed", 1.25f),
    STANDARD("Standard", 1.0f),
    FAST("Fast", 0.72f);

    companion object {
        fun fromName(raw: String?): NovaAnimSpeed =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STANDARD
    }
}

enum class NovaAmbientMode(val displayName: String) {
    OFF("Off"),
    SUBTLE("Subtle"),
    DYNAMIC("Dynamic");

    companion object {
        fun fromName(raw: String?): NovaAmbientMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SUBTLE
    }
}

enum class NovaHapticPreset(val displayName: String, val enabled: Boolean, val intensity: Float) {
    OFF("Off", false, 0.4f),
    SUBTLE("Subtle", true, 0.6f),
    STRONG("Strong", true, 1.0f);

    companion object {
        fun fromName(raw: String?): NovaHapticPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STRONG
    }
}

enum class NovaSfxPreset(val displayName: String, val enabled: Boolean, val volume: Float) {
    OFF("Off", false, 0.25f),
    MINIMAL("Minimal", true, 0.55f),
    FULL("Full", true, 0.90f);

    companion object {
        fun fromName(raw: String?): NovaSfxPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FULL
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
