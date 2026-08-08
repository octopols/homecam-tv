package com.octopols.homecam.ui.common

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import com.octopols.homecam.ui.theme.buttonGlow
import com.octopols.homecam.ui.theme.outlinedButtonColors
import com.octopols.homecam.ui.theme.buttonScale
import com.octopols.homecam.ui.theme.outlinedButtonBorder

/**
 * The button set from the "Buttons" guide, with this app's focus treatment pre-applied.
 *
 * Two variants, which is all three screens need:
 *
 * | Variant            | Emphasis | Used for                                       |
 * |--------------------|----------|------------------------------------------------|
 * | [SecondaryButton]  | Medium   | Named actions — fullscreen, scan, save, cancel  |
 * | [TvIconButton]     | Compact  | Player controls, toggles                        |
 *
 * The spec's filled, wide and image variants are not here. Nothing in this app is a single dominant action
 * on its own screen, and an unused variant is a variant that drifts out of step with the ones in use.
 *
 * Rules the spec sets that are enforced here rather than left to call sites:
 *  - **A scale step on focus** for both variants, with internal padding preserved. The step is the design
 *    system's 1.02 rather than the spec's 1.1, because here scale is not carrying focus alone.
 *  - **Fully rounded** containers, which is what the spec asks for at these widths.
 *  - **Labels never wrap.** `maxLines = 1` with ellipsis, because a two-line button at 3 m is a
 *    smear. A label that doesn't fit is a label that needs shortening, and truncation makes that
 *    visible instead of hiding it behind a reflow.
 *  - **Sentence case**, which is a content rule the callers follow and the string resources encode.
 *  - **One icon per button.** No variant here accepts both a leading and a trailing icon.
 */

/**
 * Outline button — medium emphasis.
 *
 * Picks up a fill on focus as well as keeping its outline, which is what the spec asks for and also
 * what makes it legible over a bright video frame: an outline alone disappears against a white
 * doorway.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = outlinedButtonColors(),
        scale = buttonScale(),
        glow = buttonGlow(),
        border = outlinedButtonBorder(),
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        }
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The spec's three icon-button sizes. */
enum class IconButtonSize { Small, Medium, Large }

private fun containerSize(size: IconButtonSize): Dp = when (size) {
    IconButtonSize.Small -> IconButtonDefaults.SmallButtonSize
    IconButtonSize.Medium -> IconButtonDefaults.MediumButtonSize
    IconButtonSize.Large -> IconButtonDefaults.LargeButtonSize
}

private fun glyphSize(size: IconButtonSize): Dp = when (size) {
    IconButtonSize.Small -> IconButtonDefaults.SmallIconSize
    IconButtonSize.Medium -> IconButtonDefaults.MediumIconSize
    IconButtonSize.Large -> IconButtonDefaults.LargeIconSize
}

/**
 * Icon button.
 *
 * [contentDescription] is required, not optional. An icon-only control has no visible label, so
 * without it the button is unreachable for anyone using TalkBack — and Android TV ships with a screen
 * reader that people genuinely use.
 */
@Composable
fun TvIconButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: IconButtonSize = IconButtonSize.Medium,
    enabled: Boolean = true,
    /** Overrides the inherited content colour. Null keeps the button's own focus-aware colour. */
    tint: Color? = null,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(containerSize(size)),
        enabled = enabled,
        scale = buttonScale(),
        glow = buttonGlow(),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(glyphSize(size)),
            tint = tint ?: LocalContentColor.current,
        )
    }
}
