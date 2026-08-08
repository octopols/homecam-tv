package com.octopols.homecam.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Layout metrics from the "Layouts" guide, anchored to its 960 × 540dp canvas — exactly what a 1080p panel
 * reports at density 2.0, so every value here is a 1:1 translation of the published spec.
 */
object TvLayout {

    /**
     * The 5% overscan margin (48 × 27dp) plus breathing room, so text is not hugging the clipping boundary.
     * Older sets and some projectors physically clip that much.
     */
    val SafeHorizontal: Dp = 58.dp
    val SafeVertical: Dp = 28.dp

    val SafeArea = PaddingValues(
        start = SafeHorizontal,
        end = SafeHorizontal,
        top = SafeVertical,
        bottom = SafeVertical,
    )

    private val ColumnWidth: Dp = 52.dp
    private val Gutter: Dp = 20.dp

    /** Width of [columns] grid columns including the gutters between them. `span(12)` is the content width. */
    fun span(columns: Int): Dp = ColumnWidth * columns + Gutter * (columns - 1)
}


/**
 * Spacing scale, deliberately generous at the top end. Dense layouts do not work at 3 m, so the default answer
 * to "how much gap" is one step larger than a phone would use.
 */
object Spacing {
    val XXS: Dp = 4.dp
    val XS: Dp = 8.dp
    val S: Dp = 12.dp
    val M: Dp = 16.dp
    val L: Dp = 24.dp
    val XL: Dp = 32.dp

    val HeaderToContent: Dp = 28.dp

    /**
     * Trailing space on every scrolling list. Without it a list ends flush against the safe area, which reads
     * as content cut off rather than finished. Larger than it looks like it needs to be, because the last row
     * still has to clear the panel once it grows on focus.
     */
    val ListBottom: Dp = 72.dp
}
