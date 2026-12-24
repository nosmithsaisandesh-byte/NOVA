package com.nosmith.nova.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object NovaColors {
    val VoidBlack = Color(0xFF050505)
    val SignalRed = Color(0xFFFF263D)
    val DeepRed = Color(0xFF850D20)
    val Graphite = Color(0xFF171717)
    val White = Color(0xFFF2F2F2)
    val Muted = Color(0xFF777777)
    val BorderDim = Color(0xFF2B2B2B)
}

private val NovaDarkScheme = darkColorScheme(
    primary = NovaColors.SignalRed,
    onPrimary = NovaColors.VoidBlack,
    primaryContainer = NovaColors.DeepRed,
    onPrimaryContainer = NovaColors.White,
    secondary = NovaColors.DeepRed,
    onSecondary = NovaColors.White,
    background = NovaColors.VoidBlack,
    onBackground = NovaColors.White,
    surface = NovaColors.Graphite,
    onSurface = NovaColors.White,
    surfaceVariant = NovaColors.Graphite,
    onSurfaceVariant = NovaColors.Muted,
    outline = NovaColors.SignalRed,
    error = NovaColors.SignalRed,
    onError = NovaColors.VoidBlack
)

private val NovaTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 2.sp,
        color = NovaColors.White
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 1.5.sp,
        color = NovaColors.White
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 1.sp,
        color = NovaColors.White
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = NovaColors.White
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        color = NovaColors.Muted
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 1.6.sp,
        color = NovaColors.White
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 1.4.sp,
        color = NovaColors.Muted
    )
)

private val NovaShapes = Shapes(
    extraSmall = CutCornerShape(0.dp),
    small = CutCornerShape(2.dp),
    medium = CutCornerShape(4.dp),
    large = CutCornerShape(6.dp),
    extraLarge = CutCornerShape(8.dp)
)

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NovaDarkScheme,
        typography = NovaTypography,
        shapes = NovaShapes,
        content = content
    )
}
