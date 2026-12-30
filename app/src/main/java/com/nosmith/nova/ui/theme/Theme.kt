package com.nosmith.nova.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nosmith.nova.R
import com.nosmith.nova.domain.model.NovaThemePreset
import com.nosmith.nova.domain.model.computeDeepAccentArgb

@Immutable
data class NovaPalette(
    val trueBlack: Color = Color(0xFF000000),
    val voidBlack: Color = Color(0xFF050505),
    val accent: Color = Color(0xFFFF263D),
    val deepAccent: Color = Color(0xFF850D20),
    val graphite: Color = Color(0xFF171717),
    val white: Color = Color(0xFFF2F2F2),
    val muted: Color = Color(0xFF777777),
    val borderDim: Color = Color(0xFF292929),
    val electricBlue: Color = Color(0xFF1C5FFB),
    val technicalCyan: Color = Color(0xFF36D9FF),
    val gunmetal: Color = Color(0xFF22262E)
)

val LocalNovaPalette = staticCompositionLocalOf { NovaPalette() }

object NovaColors {
    private var activePalette by mutableStateOf(NovaPalette())

    val TrueBlack: Color get() = activePalette.trueBlack
    val VoidBlack: Color get() = activePalette.voidBlack
    val SignalRed: Color get() = activePalette.accent
    val DeepRed: Color get() = activePalette.deepAccent
    val AccentSecondary: Color get() = androidx.compose.ui.graphics.lerp(SignalRed, White, 0.26f)
    val AccentGlow: Color get() = androidx.compose.ui.graphics.lerp(SignalRed, White, 0.42f)
    val GradientMid: Color get() = androidx.compose.ui.graphics.lerp(SignalRed, DeepRed, 0.50f)
    val GradientEnd: Color get() = androidx.compose.ui.graphics.lerp(DeepRed, Color.Black, 0.24f)
    val Graphite: Color get() = activePalette.graphite
    val White: Color get() = activePalette.white
    val Muted: Color get() = activePalette.muted
    val BorderDim: Color get() = activePalette.borderDim
    val ElectricBlue: Color get() = activePalette.electricBlue
    val TechnicalCyan: Color get() = activePalette.technicalCyan
    val Gunmetal: Color get() = activePalette.gunmetal

    fun resolvePalette(
        preset: NovaThemePreset,
        customAccentArgb: Long,
        darkGraphiteSurface: Boolean
    ): NovaPalette {
        val accentLong = if (preset == NovaThemePreset.CUSTOM) customAccentArgb else preset.primaryArgb
        val deepLong = if (preset == NovaThemePreset.CUSTOM) {
            computeDeepAccentArgb(customAccentArgb)
        } else {
            preset.deepArgb
        }
        val bgTrueBlack = if (darkGraphiteSurface) Color(0xFF0E0E11) else Color(0xFF000000)
        val bgVoidBlack = if (darkGraphiteSurface) Color(0xFF131317) else Color(0xFF050505)
        val surfaceGraphite = if (darkGraphiteSurface) Color(0xFF1F1F25) else Color(0xFF171717)
        val borderDim = if (darkGraphiteSurface) Color(0xFF34343D) else Color(0xFF292929)
        return NovaPalette(
            trueBlack = bgTrueBlack,
            voidBlack = bgVoidBlack,
            accent = Color(accentLong),
            deepAccent = Color(deepLong),
            graphite = surfaceGraphite,
            white = Color(0xFFF2F2F2),
            muted = Color(0xFF888888),
            borderDim = borderDim
        )
    }

    fun applyTheme(
        preset: NovaThemePreset,
        customAccentArgb: Long,
        darkGraphiteSurface: Boolean
    ): NovaPalette {
        val resolved = resolvePalette(preset, customAccentArgb, darkGraphiteSurface)
        if (activePalette != resolved) {
            activePalette = resolved
        }
        return resolved
    }
}

@OptIn(ExperimentalTextApi::class)
val SpaceGroteskFamily = FontFamily(
    Font(
        resId = R.font.space_grotesk,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.space_grotesk,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.space_grotesk,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

@OptIn(ExperimentalTextApi::class)
val JetBrainsMonoFamily = FontFamily(
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

private val NovaDarkScheme = darkColorScheme(
    primary = NovaColors.SignalRed,
    onPrimary = NovaColors.TrueBlack,
    primaryContainer = NovaColors.DeepRed,
    onPrimaryContainer = NovaColors.White,
    secondary = NovaColors.DeepRed,
    onSecondary = NovaColors.White,
    background = NovaColors.TrueBlack,
    onBackground = NovaColors.White,
    surface = NovaColors.Graphite,
    onSurface = NovaColors.White,
    surfaceVariant = NovaColors.Graphite,
    onSurfaceVariant = NovaColors.Muted,
    outline = NovaColors.SignalRed,
    error = NovaColors.SignalRed,
    onError = NovaColors.TrueBlack
)

private val NovaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        letterSpacing = 1.8.sp,
        color = NovaColors.White
    ),
    headlineLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 1.5.sp,
        color = NovaColors.White
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = 1.2.sp,
        color = NovaColors.White
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        letterSpacing = 0.8.sp,
        color = NovaColors.White
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.6.sp,
        color = NovaColors.White
    ),
    bodyLarge = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = NovaColors.White
    ),
    bodyMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = NovaColors.Muted
    ),
    labelLarge = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 1.4.sp,
        color = NovaColors.White
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 1.2.sp,
        color = NovaColors.Muted
    )
)

private val NovaShapes = Shapes(
    extraSmall = CutCornerShape(0.dp),
    small = CutCornerShape(3.dp),
    medium = CutCornerShape(6.dp),
    large = CutCornerShape(8.dp),
    extraLarge = CutCornerShape(10.dp)
)

@Composable
fun NovaTheme(
    preset: NovaThemePreset = NovaThemePreset.NOSMITH_RED,
    customAccentArgb: Long = NovaThemePreset.NOSMITH_RED.primaryArgb,
    darkGraphiteSurface: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = NovaColors.applyTheme(preset, customAccentArgb, darkGraphiteSurface)
    val onAccent = if (palette.accent.luminance() > 0.5f) palette.trueBlack else palette.white
    val scheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = onAccent,
        primaryContainer = palette.deepAccent,
        onPrimaryContainer = palette.white,
        secondary = palette.deepAccent,
        onSecondary = palette.white,
        background = palette.trueBlack,
        onBackground = palette.white,
        surface = palette.graphite,
        onSurface = palette.white,
        surfaceVariant = palette.graphite,
        onSurfaceVariant = palette.muted,
        outline = palette.accent,
        error = palette.accent,
        onError = onAccent
    )
    CompositionLocalProvider(LocalNovaPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = NovaTypography,
            shapes = NovaShapes,
            content = content
        )
    }
}
