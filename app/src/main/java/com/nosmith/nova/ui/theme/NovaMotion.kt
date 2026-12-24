package com.nosmith.nova.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Centralized NOVA motion system: consistent springs, deceleration curves,
 * and accessibility reduced-motion awareness.
 */
object NovaMotion {
    val CyberEase = CubicBezierEasing(0.18f, 0.9f, 0.25f, 1.0f)

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> mechanicalSpring() = spring<T>(
        dampingRatio = 0.58f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> impactSpring() = spring<T>(
        dampingRatio = 0.42f,
        stiffness = Spring.StiffnessHigh
    )

    fun <T> fastTween(durationMillis: Int = 180) = tween<T>(
        durationMillis = durationMillis,
        easing = CyberEase
    )

    fun <T> revealTween(durationMillis: Int = 260) = tween<T>(
        durationMillis = durationMillis,
        easing = CyberEase
    )
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        scale <= 0f
    }
}
