package com.nosmith.nova.ui.theme

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

val LocalNovaReducedMotion = compositionLocalOf { false }

/**
 * Centralized NOVA 120 Hz Motion System:
 * Duration tokens, spring specs, entrance/exit/impact/gesture transitions, and reduced-motion fallback.
 */
object NovaMotion {
    object Duration {
        const val INSTANT = 80
        const val FAST = 150
        const val STANDARD = 240
        const val EMPHASIS = 340
    }

    val CyberEase = CubicBezierEasing(0.18f, 0.90f, 0.25f, 1.0f)

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.76f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> mechanicalSpring() = spring<T>(
        dampingRatio = 0.62f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> impactSpring() = spring<T>(
        dampingRatio = 0.44f,
        stiffness = Spring.StiffnessHigh
    )

    fun <T> gestureSpring() = spring<T>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> fastTween(durationMillis: Int = Duration.FAST) = tween<T>(
        durationMillis = durationMillis,
        easing = CyberEase
    )

    fun <T> revealTween(durationMillis: Int = Duration.STANDARD) = tween<T>(
        durationMillis = durationMillis,
        easing = CyberEase
    )

    fun overlayEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) fadeIn(tween(Duration.INSTANT))
        else fadeIn(fastTween(Duration.FAST)) +
            scaleIn(initialScale = 0.94f, animationSpec = snappySpring()) +
            slideInVertically(initialOffsetY = { -it / 5 }, animationSpec = snappySpring())

    fun overlayExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) fadeOut(tween(Duration.INSTANT))
        else fadeOut(fastTween(Duration.FAST)) +
            scaleOut(targetScale = 0.94f, animationSpec = fastTween(Duration.FAST)) +
            slideOutVertically(targetOffsetY = { -it / 5 }, animationSpec = fastTween(Duration.FAST))
}

@Composable
fun ProvideNovaMotion(
    userReducedMotion: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemReduced = remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        scale <= 0f
    }
    CompositionLocalProvider(LocalNovaReducedMotion provides (userReducedMotion || systemReduced)) {
        content()
    }
}

@Composable
fun rememberReducedMotion(): Boolean = LocalNovaReducedMotion.current
