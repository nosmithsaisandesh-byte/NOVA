package com.nosmith.nova.ui.theme

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.nosmith.nova.domain.model.NovaAnimSpeed
import com.nosmith.nova.domain.model.NovaBlurStrength
import com.nosmith.nova.domain.model.NovaMotionIntensity
import kotlin.math.roundToInt

@Immutable
data class NovaMotionConfig(
    val reducedMotion: Boolean = false,
    val motionIntensity: NovaMotionIntensity = NovaMotionIntensity.BALANCED,
    val blurStrength: NovaBlurStrength = NovaBlurStrength.MEDIUM,
    val animSpeed: NovaAnimSpeed = NovaAnimSpeed.STANDARD,
    val batteryFriendly: Boolean = false
) {
    val effectiveBlur: NovaBlurStrength
        get() = if (reducedMotion || batteryFriendly) NovaBlurStrength.OFF else blurStrength

    val effectiveIntensity: Float
        get() = when {
            reducedMotion -> 0f
            batteryFriendly -> 0.55f
            else -> motionIntensity.scale
        }

    fun scaleDuration(baseMs: Int): Int =
        if (reducedMotion) 75 else (baseMs * animSpeed.durationMultiplier).roundToInt().coerceAtLeast(60)
}

val LocalNovaReducedMotion = compositionLocalOf { false }
val LocalNovaMotionConfig = compositionLocalOf { NovaMotionConfig() }

/**
 * Centralized NOVA 120 Hz Motion System:
 * Duration tokens, spring specs, NOS-style fake motion blur & fast displacement,
 * and reduced-motion / battery-friendly fallbacks.
 */
object NovaMotion {
    object Duration {
        const val STAGGER = 40
        const val MICRO = 80
        const val INSTANT = 80
        const val QUICK = 150
        const val FAST = 250
        const val STANDARD = 250
        const val MEDIUM = 350
        const val EMPHASIS = 350
        const val SLOW = 400
        const val VERY_SLOW = 500
    }

    val EaseSmoothOut = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val CyberEase = EaseSmoothOut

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

    fun overlayEnter(reducedMotion: Boolean, config: NovaMotionConfig = NovaMotionConfig()): EnterTransition =
        if (reducedMotion || config.reducedMotion) fadeIn(tween(Duration.INSTANT))
        else fadeIn(fastTween(config.scaleDuration(Duration.FAST))) +
            scaleIn(initialScale = 0.92f, animationSpec = snappySpring()) +
            slideInVertically(initialOffsetY = { -it / 5 }, animationSpec = snappySpring())

    fun overlayExit(reducedMotion: Boolean, config: NovaMotionConfig = NovaMotionConfig()): ExitTransition =
        if (reducedMotion || config.reducedMotion) fadeOut(tween(Duration.INSTANT))
        else fadeOut(fastTween(config.scaleDuration(Duration.FAST))) +
            scaleOut(targetScale = 0.92f, animationSpec = fastTween(config.scaleDuration(Duration.FAST))) +
            slideOutVertically(targetOffsetY = { -it / 5 }, animationSpec = fastTween(config.scaleDuration(Duration.FAST)))
}

@Composable
fun ProvideNovaMotion(
    userReducedMotion: Boolean,
    motionIntensity: NovaMotionIntensity = NovaMotionIntensity.BALANCED,
    blurStrength: NovaBlurStrength = NovaBlurStrength.MEDIUM,
    animSpeed: NovaAnimSpeed = NovaAnimSpeed.STANDARD,
    batteryFriendly: Boolean = false,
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
    val reduced = userReducedMotion || systemReduced
    val config = remember(reduced, motionIntensity, blurStrength, animSpeed, batteryFriendly) {
        NovaMotionConfig(
            reducedMotion = reduced,
            motionIntensity = motionIntensity,
            blurStrength = blurStrength,
            animSpeed = animSpeed,
            batteryFriendly = batteryFriendly
        )
    }
    CompositionLocalProvider(
        LocalNovaReducedMotion provides reduced,
        LocalNovaMotionConfig provides config
    ) {
        content()
    }
}

@Composable
fun rememberReducedMotion(): Boolean = LocalNovaReducedMotion.current

@Composable
fun rememberNovaMotionConfig(): NovaMotionConfig = LocalNovaMotionConfig.current

/**
 * NOS-style fake motion blur + fast directional displacement.
 * Ghost streaks render ONLY while moving (0.01f < progress < 0.96f) and are completely
 * disabled at rest, when Reduce Motion is enabled, or in Battery-Friendly mode.
 */
fun Modifier.novaFastDisplacement(
    triggerKey: Any?,
    displacementX: Float = 0f,
    displacementY: Float = 36f
): Modifier = composed {
    val config = rememberNovaMotionConfig()
    val progress = remember(triggerKey) { Animatable(0f) }

    LaunchedEffect(triggerKey, config.reducedMotion, config.animSpeed) {
        progress.snapTo(0f)
        if (config.reducedMotion) {
            progress.animateTo(1f, tween(NovaMotion.Duration.INSTANT))
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = config.scaleDuration(NovaMotion.Duration.STANDARD),
                    easing = NovaMotion.CyberEase
                )
            )
        }
    }

    val p = progress.value
    val remaining = 1f - p
    val intensity = config.effectiveIntensity
    val blur = config.effectiveBlur
    val accent = NovaColors.SignalRed

    this
        .graphicsLayer {
            alpha = if (config.reducedMotion) p else (0.25f + 0.75f * p).coerceIn(0f, 1f)
            translationX = displacementX * intensity * remaining
            translationY = displacementY * intensity * remaining
            if (!config.reducedMotion && remaining > 0.02f) {
                // Subtle directional velocity smear without hurting text legibility at rest
                val stretch = 1f + (remaining * 0.045f * intensity)
                scaleY = if (kotlin.math.abs(displacementY) >= kotlin.math.abs(displacementX)) stretch else 1f
                scaleX = if (kotlin.math.abs(displacementX) > kotlin.math.abs(displacementY)) stretch else 1f
            }
        }
        .drawWithContent {
            drawContent()
            if (blur != NovaBlurStrength.OFF && p in 0.02f..0.95f) {
                val ghosts = blur.ghostCount
                val trailAlpha = blur.alphaScale * remaining
                for (g in 1..ghosts) {
                    val frac = g.toFloat() / ghosts.toFloat()
                    val offset = Offset(
                        x = displacementX * intensity * remaining * frac * 0.65f,
                        y = displacementY * intensity * remaining * frac * 0.65f
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accent.copy(alpha = (trailAlpha / g).coerceIn(0f, 0.26f)),
                                Color.Transparent
                            )
                        ),
                        topLeft = offset,
                        size = size
                    )
                }
            }
        }
}
