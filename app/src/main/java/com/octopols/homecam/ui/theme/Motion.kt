package com.octopols.homecam.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween

/**
 * Motion.
 *
 * Timings come from the Claude 2.0 study: 150 ms hover, 250 ms response fade, `cubic-bezier(0.4, 0, 0.2, 1)`.
 * They suit a d-pad as well as a pointer — a held key repeats roughly every 60 ms, and 150 ms settles before
 * the second repeat lands, so focus keeps up with a viewer scrolling rather than smearing behind them.
 *
 * Two speeds, and the distinction is about *meaning*, not taste:
 *
 *  - [Fast] — direct response to a keypress. Focus scale, pressed state. Must feel like the element moved
 *    *because* the key was pressed, so it has to be over before the viewer's attention lands.
 *  - [Medium] — a change the viewer asked for but is not "pressing". Control bars, screen changes.
 *
 * Nothing here bounces, overshoots or springs. Spring physics look playful on a phone held in the hand;
 * on a wall-mounted screen at 3 m the same motion reads as instability, and on a camera app it undermines
 * the impression that the thing is reliable.
 */
object Motion {

    /** The study's active-state timing. A response to a press, which has to feel like no delay at all. */
    const val Instant = 50

    /** The study's hover timing. Focus moving between controls. */
    const val Fast = 150

    /** The study's response fade-in. Overlays, control bars, screen changes. */
    const val Medium = 250

    /**
     * The standard curve — quick out, gentle settle.
     *
     * `cubic-bezier(0.4, 0, 0.2, 1)`, the curve the study names for its response transition.
     */
    val Standard: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    /** The study's pulse: one breath of a busy state. */
    const val Pulse = 400

    /** `ease-in-out`, which is the curve the study names for that pulse. */
    val Gentle: Easing = EaseInOut

    fun <T> instant(): FiniteAnimationSpec<T> = tween(durationMillis = Instant, easing = Standard)

    fun <T> fast(): FiniteAnimationSpec<T> = tween(durationMillis = Fast, easing = Standard)

    fun <T> medium(): FiniteAnimationSpec<T> = tween(durationMillis = Medium, easing = Standard)
}
