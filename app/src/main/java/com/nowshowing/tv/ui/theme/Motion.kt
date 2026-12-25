package com.nowshowing.tv.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Every duration, curve and focus size in the app. Compose scales these with the system animator setting,
 * so "Remove animations" makes all of them instant without extra code here.
 */
object NsMotion {
    /** Focus feedback, and anything leaving the screen. */
    const val QUICK_MS = 130

    /** The rail, side panels and overlays. */
    const val PANEL_MS = 220

    /** One screen replacing another. */
    const val SCREEN_MS = 260

    const val CARD_FOCUS_SCALE = 1.06f
    const val CONTROL_FOCUS_SCALE = 1.04f
    const val WIDE_FOCUS_SCALE = 1.01f

    /** How much smaller a page starts when it opens on top of another. */
    const val FORWARD_SCALE = 0.965f

    /** Starts fast and settles, so a key press answers at once. */
    val Settle: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    val Leave: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    fun <T> quick(): TweenSpec<T> = tween(QUICK_MS, easing = Settle)
    fun <T> panel(): TweenSpec<T> = tween(PANEL_MS, easing = Settle)
    fun <T> enter(delayMs: Int = 0): TweenSpec<T> = tween(SCREEN_MS, delayMs, Settle)
    fun <T> leave(): TweenSpec<T> = tween(QUICK_MS, easing = Leave)
}

/** Grows the focused element. Read while drawing, so the animation never recomposes the element. */
fun Modifier.focusScale(focused: Boolean, scale: Float = NsMotion.CONTROL_FOCUS_SCALE): Modifier = composed {
    val current by animateFloatAsState(if (focused) scale else 1f, NsMotion.quick(), label = "focus")
    graphicsLayer { scaleX = current; scaleY = current }
}
