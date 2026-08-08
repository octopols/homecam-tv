package com.octopols.homecam.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Shapes

/**
 * Corner radii.
 *
 * Two rules come from the components specs: filled, outline and icon buttons are **fully rounded** (pill
 * or circle), while wide and image buttons use **12dp**, because a fully-rounded container that wide reads
 * as a lozenge rather than a row.
 *
 * Everything else was opened up from the earlier 12dp to **16dp**. At 3 m a 12dp radius on a 400dp card is
 * very nearly a square corner — the rounding is present in the file and absent on the screen. 16dp reads as
 * intentionally soft from the sofa, which is where it has to work, and it matches the rounding weight of the
 * Material Symbols set the app now uses.
 */
object Radius {
    val Card = 16.dp
    val Tile = 14.dp
    val Sheet = 28.dp
    val Pill = 999.dp
    val Chip = 10.dp
    val Small = 8.dp

    /**
     * How far the focus ring sits outside the element it marks.
     *
     * Lives here rather than only in `FocusTokens` because the nested-corner arithmetic needs it: the ring's
     * radius is derived from this gap, so the two values cannot be allowed to drift apart.
     */
    val FocusRingInset = 4.dp
}

val CardShape = RoundedCornerShape(Radius.Card)
val TileShape = RoundedCornerShape(Radius.Tile)
val SheetShape = RoundedCornerShape(Radius.Sheet)
val PillShape = RoundedCornerShape(Radius.Pill)
val ChipShape = RoundedCornerShape(Radius.Chip)

// ---------------------------------------------------------------------------
// Nested corners
// ---------------------------------------------------------------------------

/**
 * The radius a shape needs to sit **inside** another rounded shape and look concentric.
 *
 * ```
 * inner radius = outer radius − gap
 * ```
 *
 * **Why reusing the parent's radius is wrong.** Two rounded rectangles look concentric only when their corner
 * arcs share a centre. Inset a child by a uniform gap and its arc centre moves inward by that gap, so keeping
 * the parent's radius leaves the child's curve too loose for where it now sits: the gap measures correctly along
 * the straight edges and then visibly widens as it rounds the corner. That inconsistent gap is the whole tell,
 * and it is what made the thumbnails on the Status cards look slightly wrong without it being obvious why.
 *
 * Clamped at zero rather than allowed to go negative. A gap deeper than the parent's radius means the child has
 * passed the point where the parent's corner curves at all, so a square corner is the geometrically correct
 * answer — and it is also a hint that the padding is heavier than the design wants.
 *
 * **This applies only to genuinely concentric corners.** A badge floating in the middle of a card shares no
 * corner with it and should keep whatever radius suits it; the rule is about corners that nest, not about every
 * shape that happens to be inside another.
 *
 * Source: https://interactively.info/article/perfect-nested-rounded-corners
 */
fun nestedRadius(outer: Dp, gap: Dp): Dp = (outer - gap).coerceAtLeast(0.dp)

/**
 * The inverse: the radius a shape needs to **enclose** another rounded shape at a uniform gap.
 *
 * ```
 * outer radius = inner radius + gap
 * ```
 *
 * Used by the focus ring, which is stroked *outside* the card it marks. Giving that ring the card's own radius
 * is the same mistake in the other direction — the ring's corners come out tighter than the card's, so the ring
 * and the card visibly disagree at all four corners while matching along the edges.
 */
fun enclosingRadius(inner: Dp, gap: Dp): Dp = inner + gap

/**
 * A card's focus ring: [Radius.Card] enlarged by the ring's own inset so the two curves stay parallel.
 */
val CardFocusRingShape = RoundedCornerShape(enclosingRadius(Radius.Card, Radius.FocusRingInset))

/**
 * A thumbnail inset inside a card by [Spacing.S], the padding those cards use.
 *
 * 16 − 12 = 4dp. Nearly square, and correct: at that depth the parent's corner has almost finished curving.
 */
val CardInsetThumbnailShape = RoundedCornerShape(nestedRadius(Radius.Card, Spacing.S))

val HomeCamShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.Small),
    small = RoundedCornerShape(Radius.Chip),
    medium = RoundedCornerShape(Radius.Card),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(Radius.Sheet),
)
