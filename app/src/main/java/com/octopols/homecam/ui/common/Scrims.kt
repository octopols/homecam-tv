package com.octopols.homecam.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme

/**
 * Scrims.
 *
 * A camera frame is the worst possible backdrop for text: it changes brightness constantly, so a colour that
 * reads at noon disappears when a headlight sweeps across the driveway.
 *
 * The gradients use six stops rather than two because banding is a real defect on an 8-bit TV panel and far
 * more obvious at 55 inches than on a phone. The extra stops put most of the alpha change where the text
 * actually sits and keep the rest of the ramp below the visible step threshold. They stop at 0.95 rather than
 * 1.0 — fully covering the image at the edge creates a hard seam against the background.
 */
object Scrims {

    /** Bottom-up, for text overlaid on the lower part of an image. */
    @Composable
    @ReadOnlyComposable
    fun cinematicVertical(): Brush {
        val base = MaterialTheme.colorScheme.background
        return Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.30f to base.copy(alpha = 0.06f),
            0.50f to base.copy(alpha = 0.22f),
            0.68f to base.copy(alpha = 0.48f),
            0.84f to base.copy(alpha = 0.76f),
            1.00f to base.copy(alpha = 0.95f),
        )
    }

    /** Flat and heavy: a modal needs the layer beneath to read as unavailable, not merely dimmer. */
    @Composable
    @ReadOnlyComposable
    fun modal(): Brush {
        val scrim = MaterialTheme.colorScheme.scrim
        return Brush.verticalGradient(
            0f to scrim.copy(alpha = 0.86f),
            1f to scrim.copy(alpha = 0.86f),
        )
    }
}
