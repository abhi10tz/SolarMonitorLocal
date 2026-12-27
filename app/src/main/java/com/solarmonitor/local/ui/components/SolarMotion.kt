package com.solarmonitor.local.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** Central motion specs — Material 3 expressive-ish, fast enough for a utility app. */
object SolarMotion {
    val EasingStandard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val EasingEmphasized = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EasingEaseInOut = CubicBezierEasing(0.33f, 0.0f, 0.67f, 1.0f)

    const val Fast = 150
    const val Fade = 200
    const val Medium = 300
    const val Slow = 450
    const val StaggerStep = 45

    fun <T> springy(damping: Float = 0.82f, stiffness: Float = 380f) = spring<T>(
        dampingRatio = damping,
        stiffness = stiffness,
    )

    // --- Nav transitions ---
    // Fade always matches the slide duration: if fade finishes first the
    // outgoing screen turns transparent while still sliding and the window
    // background flashes through (back-press flicker). Slide distance is
    // small (±1/8 width) so screens glide instead of sweeping.
    val ScreenEnter: EnterTransition =
        slideInHorizontally(
            initialOffsetX = { it / 8 },
            animationSpec = tween(Medium, easing = EasingEmphasized),
        ) + fadeIn(tween(Medium, easing = EasingStandard))

    val ScreenExit: ExitTransition =
        slideOutHorizontally(
            targetOffsetX = { -it / 8 },
            animationSpec = tween(Medium, easing = EasingStandard),
        ) + fadeOut(tween(Medium, easing = EasingStandard))

    val ScreenPopEnter: EnterTransition =
        slideInHorizontally(
            initialOffsetX = { -it / 8 },
            animationSpec = tween(Medium, easing = EasingStandard),
        ) + fadeIn(tween(Medium, easing = EasingStandard))

    val ScreenPopExit: ExitTransition =
        slideOutHorizontally(
            targetOffsetX = { it / 8 },
            animationSpec = tween(Medium, easing = EasingEmphasized),
        ) + fadeOut(tween(Medium, easing = EasingStandard))

    // Dialog-ish destinations (edit screens) rise from bottom, symmetric
    // in/out so dismiss doesn't feel abrupt. Fade matches slide here too.
    val SheetEnter: EnterTransition =
        androidx.compose.animation.slideInVertically(
            initialOffsetY = { it / 10 },
            animationSpec = tween(Medium, easing = EasingEmphasized),
        ) + fadeIn(tween(Medium, easing = EasingStandard))

    val SheetExit: ExitTransition =
        androidx.compose.animation.slideOutVertically(
            targetOffsetY = { it / 10 },
            animationSpec = tween(Medium, easing = EasingStandard),
        ) + fadeOut(tween(Medium, easing = EasingStandard))

    // Fade-only return for screens underneath a sheet: the sheet exits
    // vertically, so the screen below must NOT slide horizontally at the
    // same time (cross-axis = uncovered corners flashing). Just fade back.
    val SheetUnderEnter: EnterTransition =
        fadeIn(tween(Medium, easing = EasingStandard))
}

/**
 * Smoothly tweens a watt reading so live power doesn't jump.
 * Critically damped (no overshoot — power should never bounce above the
 * real value) with a visibility threshold so large readings settle fast
 * instead of micro-animating for seconds.
 */
@Composable
fun rememberAnimatedPower(targetWatts: Double): Float {
    val animated by animateFloatAsState(
        targetValue = targetWatts.toFloat(),
        animationSpec = spring(
            dampingRatio = 1f,
            stiffness = 260f,
            visibilityThreshold = 0.5f,
        ),
        label = "powerTween",
    )
    return animated
}

/**
 * Entrance modifier: fade + rise + subtle scale, with optional
 * index-based stagger delay. Always keeps the graphicsLayer attached so
 * settling doesn't snap or disturb animateItem().
 *
 * Played ONCE per back-stack entry (rememberSaveable): without this the
 * entrance replays every time you return via back-press and fights the
 * screen-pop transition — that double animation reads as flicker.
 */
@Composable
fun Modifier.listEntrance(index: Int, visible: Boolean = true): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (visible && shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = SolarMotion.Medium,
            delayMillis = (index * SolarMotion.StaggerStep).coerceAtMost(350),
            easing = SolarMotion.EasingEmphasized,
        ),
        label = "entrance",
    )
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 24f
        val s = 0.96f + 0.04f * progress
        scaleX = s
        scaleY = s
    }
}
