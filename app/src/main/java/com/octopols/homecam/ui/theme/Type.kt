package com.octopols.homecam.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Typography
import com.octopols.homecam.R

/**
 * The Claude 2.0 type system, from Michael Higgins' design study, at TV reading distance.
 *
 * The study specifies three families, and all three are here:
 *
 * | Study            | Here                    | Used for                          |
 * |------------------|-------------------------|-----------------------------------|
 * | Inter            | Inter, bundled          | Body, titles, labels — everything |
 * | GT Alpina        | Source Serif 4          | Headline and display roles        |
 * | JetBrains Mono   | JetBrains Mono, bundled | Clocks, resolutions, addresses    |
 *
 * **GT Alpina is substituted, and that is a licence limit rather than a preference.** It is a commercial
 * Grilli Type face that cannot be redistributed in an APK. Source Serif 4 is the closest open equivalent that
 * survives this context: a warm text serif with moderate stroke contrast. A higher-contrast display serif —
 * which is what GT Alpina is — would have been a closer visual match and a worse choice here, because thin
 * strokes shimmer under the sharpening a TV applies and disappear at three metres.
 *
 * **Sizes are scaled, and the study's 16px base is not used literally.** 16px is correct at arm's length and
 * unreadable across a room, and the one rule the TV guidance states plainly is that text must be legible at
 * three metres. The study's *ratio* is kept instead: a 1.5 line height throughout, which is what gives its
 * type its unhurried feel, and the same relative jumps between roles.
 */

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

/** Standing in for GT Alpina. Regular only — a serif needs no extra weight at headline size. */
private val Serif = FontFamily(Font(R.font.source_serif, FontWeight.Normal))

private val Mono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
)

/** Trim nothing: the study's generous leading is the point, and trimming would claw it back. */
private val TvLineHeight = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

/** The study's 1.5 line height, applied to every role. */
private fun style(
    family: FontFamily,
    size: Int,
    weight: FontWeight = FontWeight.Normal,
    tracking: Double = 0.0,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * LINE_HEIGHT_RATIO).sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = TvLineHeight,
)

val HomeCamTypography = Typography(
    displayLarge = style(Serif, 45),
    displayMedium = style(Serif, 36),
    displaySmall = style(Serif, 30),

    headlineLarge = style(Serif, 28),
    headlineMedium = style(Serif, 24),
    headlineSmall = style(Serif, 21),

    titleLarge = style(Inter, 19, FontWeight.SemiBold),
    titleMedium = style(Inter, 17, FontWeight.Medium),
    titleSmall = style(Inter, 15, FontWeight.Medium, tracking = 0.1),

    bodyLarge = style(Inter, 17),
    bodyMedium = style(Inter, 15),
    bodySmall = style(Inter, 13),

    labelLarge = style(Inter, 15, FontWeight.Medium, tracking = 0.1),
    labelMedium = style(Inter, 13, FontWeight.Medium, tracking = 0.2),
    labelSmall = style(Inter, 12, FontWeight.Medium, tracking = 0.3),
)

/**
 * Clocks, resolutions and addresses.
 *
 * The study reserves JetBrains Mono for code and technical content, which on this app means anything whose
 * digits change while being read: proportional digits jitter as glyph widths shift, and a running clock three
 * metres wide makes that very visible.
 */
val TimecodeStyle = style(Mono, 20, FontWeight.Medium)

val TimecodeSmallStyle = style(Mono, 14, FontWeight.Medium)

private const val LINE_HEIGHT_RATIO = 1.5
