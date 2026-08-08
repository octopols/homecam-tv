package com.octopols.homecam.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ButtonBorder
import androidx.tv.material3.ButtonColors
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ClickableSurfaceGlow
import androidx.tv.material3.ButtonGlow
import androidx.tv.material3.ButtonScale
import androidx.tv.material3.CardBorder
import androidx.tv.material3.CardColors
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.CardGlow
import androidx.tv.material3.CardScale
import androidx.tv.material3.Glow
import androidx.tv.material3.ListItemColors
import androidx.tv.material3.ListItemScale
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButtonDefaults

/**
 * The focus system.
 *
 * On a TV there is no cursor and no touch: **focus is the pointer**. If the viewer cannot tell at a glance
 * which element the d-pad will act on, the app is unusable — so focus indication is a hard requirement
 * here, not decoration.
 *
 * The spec offers six indicator properties. This app mixes them deliberately, because stacking all six on
 * everything produces a shimmering mess:
 *
 * | Indicator       | Where                            | Why                                              |
 * |-----------------|----------------------------------|--------------------------------------------------|
 * | Scale           | Cards, buttons                   | Movement is what peripheral vision catches first |
 * | Glow            | Cards over video                 | Lifts a card off a busy, moving backdrop         |
 * | Outline         | Cards                            | Survives a bright frame behind the card          |
 * | Colour          | Rows, tabs, drawer, buttons      | Rows cannot scale without shoving neighbours     |
 * | Tonal elevation | Surfaces, sheets                 | Separates stacked panes                          |
 * | Disabled        | Everything interactive           | Lower opacity, never colour alone                |
 *
 * **Focus inverts, and that is on purpose.** A focused button or row becomes a near-white fill with
 * near-black text. That is the native Google TV signal and it is unmissable at 3 m in a way a coloured
 * border is not. It is also, conveniently, the highest-contrast state the palette can produce.
 */
object FocusTokens {

    // -----------------------------------------------------------------------
    // Scale — the spec's three published steps
    // -----------------------------------------------------------------------

    /**
     * The study's hover transform is 1.02, and that is what focus uses here.
     *
     * It is gentler than the TV spec's 1.05, which is affordable because scale is not carrying focus alone:
     * the accent outline, the glow and the inverted fill all move together, and on a wall of packed tiles a
     * smaller step is the better behaviour anyway.
     */
    const val ScaleSubtle = 1.02f
    const val ScaleStandard = 1.02f
    const val ScaleButton = 1.02f

    const val ScaleCard = ScaleStandard

    /** Pressed dips back to rest, so Select feels like a press rather than a second grow. */
    const val ScalePressed = 1.0f

    // -----------------------------------------------------------------------
    // Glow — spec range is 2dp to 32dp
    // -----------------------------------------------------------------------

    /** Focused card. Mid-range — enough to lift off moving video without haloing. */
    val GlowFocused: Dp = 16.dp

    /** Focused hero. Near the top of the range, because the element is large. */
    val GlowHero: Dp = 28.dp

    /** Focused button. Low end: a small element with a big glow just looks blurred. */
    val GlowButton: Dp = 10.dp

    // -----------------------------------------------------------------------
    // Outline
    // -----------------------------------------------------------------------

    /** Focus outline stroke. 3dp survives the chroma subsampling most TVs apply. */
    val OutlineWidth: Dp = 3.dp

    /** Thinner, for small controls and resting card edges. */
    val OutlineWidthThin: Dp = 2.dp

    /**
     * Gap between the element edge and its outline. Without an inset the outline reads as a border *on* the
     * card, which is a weaker and more ambiguous signal than a ring *around* it.
     */
    val OutlineInset: Dp = Radius.FocusRingInset

    // -----------------------------------------------------------------------
    // Tonal elevation — the spec's +1..+5
    // -----------------------------------------------------------------------

    val Elevation1: Dp = 2.dp
    val Elevation2: Dp = 4.dp
    val Elevation5: Dp = 20.dp

    // -----------------------------------------------------------------------
    // Disabled
    // -----------------------------------------------------------------------

    /** Disabled content opacity, paired with the container losing its fill. Never colour alone. */
    const val DisabledAlpha = 0.38f
}

// ---------------------------------------------------------------------------
// Cards
// ---------------------------------------------------------------------------

/**
 * Card colours.
 *
 * Set explicitly because the library default is `containerColor = surfaceVariant` with
 * `contentColor = contentColorFor(surfaceVariant)` — which resolves to `onSurfaceVariant`, the *secondary*
 * text colour, for the card's **title**. Every classic and wide card therefore had its title, subtitle and
 * description all rendering in the same mid-grey with no hierarchy at all.
 *
 * Here the container brightens one step on focus and the title gets the primary foreground, so a focused
 * card reads as lifted and its title reads as a title.
 */
@Composable
@ReadOnlyComposable
fun cardColors(): CardColors = CardDefaults.colors(
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
    // The study's primary, #2D3748, as the lifted state — a card that takes focus rises to it.
    focusedContainerColor = Surface3,
    focusedContentColor = MaterialTheme.colorScheme.onSurface,
    pressedContainerColor = Surface3,
    pressedContentColor = MaterialTheme.colorScheme.onSurface,
)

/**
 * Compact-card colours — text sits directly on the image over a scrim.
 *
 * Forced to the primary foreground in every state. The library default is `Color.White`, which is close but
 * not the palette's white, and a card whose label is a different white from every other label in the app is
 * the sort of inconsistency that is invisible individually and cheapening in aggregate.
 */
@Composable
fun cardScale(focusedScale: Float = FocusTokens.ScaleCard): CardScale = CardDefaults.scale(
    scale = 1f,
    focusedScale = focusedScale,
    pressedScale = FocusTokens.ScalePressed,
)

@Composable
fun cardGlow(hero: Boolean = false): CardGlow = CardDefaults.glow(
    glow = Glow.None,
    focusedGlow = Glow(
        elevationColor = MaterialTheme.colorScheme.primary,
        elevation = if (hero) FocusTokens.GlowHero else FocusTokens.GlowFocused,
    ),
    pressedGlow = Glow(
        elevationColor = MaterialTheme.colorScheme.primary,
        elevation = FocusTokens.GlowButton,
    ),
)

/**
 * Card border.
 *
 * The resting state is a hairline rather than nothing. On a dark page a borderless dark card has no edge at
 * all, so a row of them reads as one undifferentiated mass until something takes focus.
 */
@Composable
@ReadOnlyComposable
fun cardBorder(): CardBorder = CardDefaults.border(
    border = Border(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.borderVariant),
        shape = CardShape,
    ),
    focusedBorder = Border(
        border = BorderStroke(FocusTokens.OutlineWidth, MaterialTheme.colorScheme.primary),
        inset = FocusTokens.OutlineInset,
        // Enlarged by the inset, not the card's own radius. A ring stroked 4dp outside a 16dp corner needs a
        // 20dp corner of its own to stay parallel to it — reusing 16dp is what made ring and card disagree at
        // the corners while matching along the edges.
        shape = CardFocusRingShape,
    ),
    pressedBorder = Border(
        border = BorderStroke(FocusTokens.OutlineWidth, MaterialTheme.colorScheme.primary),
        shape = CardShape,
    ),
)

// ---------------------------------------------------------------------------
// Buttons
// ---------------------------------------------------------------------------

fun buttonScale(): ButtonScale = ButtonDefaults.scale(
    scale = 1f,
    focusedScale = FocusTokens.ScaleButton,
    pressedScale = FocusTokens.ScalePressed,
)

@Composable
fun navItemGlow(): ClickableSurfaceGlow = ClickableSurfaceDefaults.glow(
    glow = Glow.None,
    focusedGlow = Glow(
        elevationColor = MaterialTheme.colorScheme.primary,
        elevation = FocusTokens.GlowButton,
    ),
)

@Composable
fun buttonGlow(): ButtonGlow = ButtonDefaults.glow(
    glow = Glow.None,
    focusedGlow = Glow(
        elevationColor = MaterialTheme.colorScheme.primary,
        elevation = FocusTokens.GlowButton,
    ),
)

/**
 * Filled-button colours.
 *
 * At rest this is the brand accent, so the one primary action on a screen looks primary *before* anything
 * is focused — the library default resting state is a translucent grey, which makes every button look
 * equally secondary until touched.
 *
 * On focus it inverts to the near-white fill, matching every other focusable thing in the app.
 */
/** Outline-button colours: transparent at rest, inverted on focus. */
@Composable
@ReadOnlyComposable
fun outlinedButtonColors(): ButtonColors = OutlinedButtonDefaults.colors(
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = MaterialTheme.colorScheme.inverseSurface,
    focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
    pressedContainerColor = MaterialTheme.colorScheme.inverseSurface,
    pressedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
    disabledContainerColor = MaterialTheme.colorScheme.surface,
    disabledContentColor = MaterialTheme.colorScheme.onSurface
        .copy(alpha = FocusTokens.DisabledAlpha),
)

@Composable
@ReadOnlyComposable
fun outlinedButtonBorder(): ButtonBorder = OutlinedButtonDefaults.border(
    border = Border(
        border = BorderStroke(FocusTokens.OutlineWidthThin, MaterialTheme.colorScheme.border),
        shape = PillShape,
    ),
    focusedBorder = Border(
        border = BorderStroke(FocusTokens.OutlineWidthThin, MaterialTheme.colorScheme.inverseSurface),
        shape = PillShape,
    ),
    disabledBorder = Border(
        border = BorderStroke(
            FocusTokens.OutlineWidthThin,
            MaterialTheme.colorScheme.border.copy(alpha = FocusTokens.DisabledAlpha),
        ),
        shape = PillShape,
    ),
)

// ---------------------------------------------------------------------------
// List rows
// ---------------------------------------------------------------------------

/**
 * List-row colours.
 *
 * The focused inversion is the library default and is kept. What is overridden is **selected**: the default
 * is `secondaryContainer` at 40% alpha, which on this palette is a washed teal that reads as neither
 * selected nor unselected. Selection here uses the primary container at full strength, so a selected row is
 * unambiguous even while focus sits elsewhere — which matters, because on a d-pad focus moves constantly
 * and selection does not.
 */
@Composable
@ReadOnlyComposable
fun listItemColors(): ListItemColors = ListItemDefaults.colors(
    contentColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = MaterialTheme.colorScheme.inverseSurface,
    focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
    pressedContainerColor = MaterialTheme.colorScheme.inverseSurface,
    pressedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    disabledContentColor = MaterialTheme.colorScheme.onSurface
        .copy(alpha = FocusTokens.DisabledAlpha),
)

/**
 * List rows do not scale on focus.
 *
 * A row already spans the full width of its card, so there is nowhere for it to grow into: the extra 2% lands
 * outside the card's rounded clip and crops the label at one end and the value at the other. The inverted fill
 * is what marks a focused row, and it carries across a room on its own. This is the rule the table above
 * already states — rows are marked by colour, not movement — which `ListItem` does not follow by default.
 */
fun listItemScale(): ListItemScale = ListItemDefaults.scale(
    scale = 1f,
    focusedScale = 1f,
    pressedScale = FocusTokens.ScalePressed,
)

// ---------------------------------------------------------------------------
// Wall tiles
// ---------------------------------------------------------------------------

/**
 * Wall tiles do not scale on focus.
 *
 * Tiles sit packed edge to edge, so growing one pushes into its neighbours and the whole grid appears to
 * shudder — and on live video the movement competes with the picture rather than pointing at it. The border
 * alone is a cleaner and calmer signal, which is what a wall of cameras wants.
 */
fun tileScale(): CardScale = CardDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f)

/**
 * Wall tile border.
 *
 * **Inset zero, and the same shape as the tile.** The card border used elsewhere is drawn 4dp outside the
 * element to read as a ring around it — but an outset rounded rect keeps the *inner* shape's corner radius, so
 * its curve no longer follows the tile's. On a packed grid that mismatch is plainly visible as corners that do
 * not line up, which is what "borders don't match" was describing. Drawn on the edge with the identical shape,
 * it traces the tile exactly.
 */
@Composable
@ReadOnlyComposable
fun tileBorder(): CardBorder = CardDefaults.border(
    border = Border(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.borderVariant),
        shape = TileShape,
    ),
    focusedBorder = Border(
        border = BorderStroke(FocusTokens.OutlineWidth, MaterialTheme.colorScheme.primary),
        shape = TileShape,
    ),
    pressedBorder = Border(
        border = BorderStroke(FocusTokens.OutlineWidth, MaterialTheme.colorScheme.primary),
        shape = TileShape,
    ),
)
