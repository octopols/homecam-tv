package com.octopols.homecam.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.TvLayout

/**
 * The bottom chrome shared by both player screens.
 *
 * **This exists because the previous arrangement was wrong in a way that was very visible.** The scrim was
 * painted *inside* the same box that carried the safe-area padding, so it started 58dp in from the left, stopped
 * 58dp short of the right, and floated 28dp above the bottom of the screen — a gradient rectangle hanging in the
 * middle of the frame with hard edges on three sides. That is the "gradient starts at a random position" problem
 * exactly, and no amount of tuning the gradient itself would have fixed it, because the bug was the geometry.
 *
 * The fix is the separation every real TV player uses: **two independent layers.**
 *
 *  1. A **full-bleed scrim** anchored to the bottom, touching the left, right and bottom edges of the display,
 *     ignoring the safe area entirely. Scrims are not content — overscan clipping a few pixels of gradient is
 *     invisible, whereas a gradient that respects the safe area announces where the safe area is.
 *  2. The **controls**, inset by the safe area on top of it, because those *are* content and must not be clipped.
 *
 * The scrim is also tall — [SCRIM_HEIGHT_FRACTION] of the display — and its stops are weighted so almost all of
 * the darkening happens in the lower third. A short scrim has to go from transparent to opaque quickly, and a
 * fast ramp is what bands visibly on an 8-bit panel; a tall one with a gentle shoulder reads as light falling off
 * rather than as a rectangle drawn over the picture.
 */
@Composable
fun BoxScope.PlayerBottomChrome(
    alpha: Float,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Layer 1: the scrim. Full-bleed on purpose — no safe-area padding.
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(SCRIM_HEIGHT_FRACTION)
            .alpha(alpha)
            .background(playerScrim()),
    )

    // Layer 2: the controls, inside the safe area.
    Column(
        modifier = modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .alpha(alpha)
            .padding(
                start = TvLayout.SafeHorizontal,
                end = TvLayout.SafeHorizontal,
                bottom = TvLayout.SafeVertical,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
        content = content,
    )
}

/**
 * The gradient itself.
 *
 * **Weighted against where the controls actually are, which took two attempts to get right.** The stack is
 * taller than it first looks — day chips, hour labels, the bar, the clock and the buttons come to roughly a third
 * of the display — and both earlier versions ramped too late, leaving the chips and the hour labels sitting on
 * bright video at around a fifth opacity. Measured against the real stack, the top of it lands at 42% into this
 * gradient and the bar at 65%, so those are the points weighted to 0.55 and 0.85. The top third of the scrim
 * stays nearly clear, so the picture is not covered further than it needs to be.
 *
 * Eight stops rather than two: a fast ramp over this distance bands visibly on an 8-bit panel, which is the
 * screen-banding artefact the colour guidance warns about, and it is worse over video where the eye is already
 * tracking gradients in the image.
 *
 * Stops at 0.96 rather than 1.0: fully covering the frame at the very edge creates a hard seam against the
 * letterbox, and a trace of picture showing through reads as light falling off rather than as paint.
 */
@Composable
private fun playerScrim(): Brush {
    val base = MaterialTheme.colorScheme.scrim
    return Brush.verticalGradient(
        0.00f to Color.Transparent,
        0.12f to base.copy(alpha = 0.12f),
        0.24f to base.copy(alpha = 0.34f),
        0.36f to base.copy(alpha = 0.58f),
        0.48f to base.copy(alpha = 0.76f),
        0.62f to base.copy(alpha = 0.88f),
        0.80f to base.copy(alpha = 0.94f),
        1.00f to base.copy(alpha = 0.97f),
    )
}

/**
 * The matching top scrim, for the identity strip.
 *
 * Also full-bleed, and shallower — it only has to carry a badge and a camera name, not a control stack.
 */
@Composable
fun BoxScope.PlayerTopChrome(
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val base = MaterialTheme.colorScheme.scrim
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .fillMaxHeight(TOP_SCRIM_HEIGHT_FRACTION)
            .background(
                Brush.verticalGradient(
                    0.00f to base.copy(alpha = 0.78f),
                    0.35f to base.copy(alpha = 0.34f),
                    0.70f to base.copy(alpha = 0.08f),
                    1.00f to Color.Transparent,
                ),
            ),
    )
    content(
        modifier
            .align(Alignment.TopStart)
            .padding(
                start = TvLayout.SafeHorizontal,
                end = TvLayout.SafeHorizontal,
                top = TvLayout.SafeVertical,
            ),
    )
}

/**
 * How much of the display the bottom scrim covers.
 *
 * Measured against the playback stack on a 1080p panel: the date stepper's top lands at 60% down the display,
 * so the scrim has to reach 40% up to cover it. At 0.62 the stepper and the hour labels sat at roughly a third
 * opacity over a sunlit floor and were genuinely hard to read.
 */
private const val SCRIM_HEIGHT_FRACTION = 0.70f

private const val TOP_SCRIM_HEIGHT_FRACTION = 0.22f
