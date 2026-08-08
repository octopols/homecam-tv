package com.octopols.homecam.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The Claude 2.0 palette, from Michael Higgins' design study, mapped onto a 10-foot dark interface.
 *
 * The study names four colours: primary `#2D3748`, secondary `#68D391`, light background `#F7FAFC`, dark
 * background `#1A202C`. All four appear verbatim below — but which role each plays has to change, because the
 * study describes a light-first chat interface read at arm's length and this is a dark one read across a room.
 *
 * Two consequential mappings:
 *
 *  - **`#2D3748` becomes the surface, not the accent.** As an accent on the dark navy canvas it is nearly
 *    invisible — 1.36:1 against `#1A202C`. In the study it earns its keep as ink on off-white. Here it is the
 *    top of the surface ladder, which is what a deep desaturated blue is good at.
 *  - **`#68D391` becomes the accent, and therefore focus.** The study casts it as secondary, but it is the
 *    only one of the four with real separation from the dark canvas — 8.8:1 — so on a dark interface it is
 *    the one colour that can carry focus across a room.
 *
 * The intermediate surfaces are interpolated between those two blues, so the ladder stays inside the study's
 * palette rather than drifting to a neutral grey.
 */

// ---------------------------------------------------------------------------
// Surfaces — the study's dark background rising toward its primary
// ---------------------------------------------------------------------------

/** `#1A202C`, verbatim. */
val Surface0 = Color(0xFF1A202C)

val Surface1 = Color(0xFF212936)
val Surface2 = Color(0xFF283141)

/** `#2D3748`, verbatim, as the highest neutral. */
val Surface3 = Color(0xFF2D3748)

// ---------------------------------------------------------------------------
// Foreground — the study's light background, as ink
// ---------------------------------------------------------------------------

/** `#F7FAFC`, verbatim. **15.6:1** on [Surface0]. */
val OnSurface = Color(0xFFF7FAFC)

/** The same hue stepped back for supporting text. **7.9:1** on [Surface0], **5.8:1** on [Surface3]. */
val OnSurfaceVariant = Color(0xFFA8B6CB)

// ---------------------------------------------------------------------------
// Accent — the study's secondary, carrying focus
// ---------------------------------------------------------------------------

/** `#68D391`, verbatim. **8.8:1** on [Surface0], so focus reads at three metres. */
val Primary = Color(0xFF68D391)
val OnPrimary = Color(0xFF0C2C1A)
val PrimaryContainer = Color(0xFF276749)
val OnPrimaryContainer = Color(0xFFC6F6D5)
val InversePrimary = Color(0xFF2F855A)

val Secondary = Color(0xFF68D391)
val OnSecondary = Color(0xFF0C2C1A)
val SecondaryContainer = Color(0xFF276749)
val OnSecondaryContainer = Color(0xFFC6F6D5)

/**
 * Attention that is not yet an error.
 *
 * The study gives no warning colour — it prefers "gentle animations rather than harsh red alerts". A camera
 * app cannot follow that all the way: a channel that stopped recording has to be visible at a glance, not
 * animated. This is the minimum departure, picked to sit beside the sage without clashing.
 */
val Tertiary = Color(0xFFF6E05E)
val OnTertiary = Color(0xFF3D2E00)
val TertiaryContainer = Color(0xFF7B5E00)
val OnTertiaryContainer = Color(0xFFFEFCBF)

/** Softened rather than a harsh alert red, which is the study's stated stance on error states. */
val Error = Color(0xFFFC8181)
val OnError = Color(0xFF4A0E12)
val ErrorContainer = Color(0xFF9B2C2C)
val OnErrorContainer = Color(0xFFFED7D7)

// ---------------------------------------------------------------------------
// Outlines
// ---------------------------------------------------------------------------

val Outline = Color(0xFF3E4A5F)
val OutlineVariant = Color(0xFF252E3D)

/**
 * Camera state. Each is paired with an icon and a word wherever it appears, so the state survives a
 * colour-blind viewer and a panel in Vivid mode.
 */
object StateColors {
    /** The study's secondary, doing the job it is named for. */
    val Online = Color(0xFF68D391)

    val Recording = Color(0xFFFC8181)
    val Pending = Tertiary
    val Offline = Color(0xFFA0AEC0)
}
