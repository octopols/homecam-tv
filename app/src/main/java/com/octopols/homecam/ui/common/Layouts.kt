package com.octopols.homecam.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.octopols.homecam.ui.navigation.LocalNavStripFocus
import com.octopols.homecam.ui.common.Scrims
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.TvLayout

/**
 * The layout templates from the "Layouts" guide, as reusable scaffolds.
 *
 * They exist as shared composables rather than being open-coded per screen for one reason worth
 * stating: **the safe area is only respected if nothing has to remember to respect it.** Overscan
 * clipping doesn't show up in the emulator or on the developer's own TV — it shows up on someone
 * else's older set, months later, as a title with its first letter shaved off. Routing every screen
 * through a scaffold that already carries the correct padding is what makes that impossible rather
 * than merely unlikely.
 *
 * Covered here:
 *
 * | Guide term            | Composable                                    |
 * |-----------------------|-----------------------------------------------|
 * | Single-pane           | [SinglePaneLayout]                            |
 * | Two-pane              | [TwoPaneLayout]                               |
 * | Vertical stack        | [BrowseLayout]                                |
 * | Horizontal stack      | [ActionsRow]                                  |
 * | Grid                  | [GridLayout]                                  |
 * | Browse                | [BrowseLayout]                                |
 * | Content details       | [ContentDetailsLayout]                        |
 * | Compilation           | [TwoPaneLayout]                               |
 * | Left / right overlay  | [OverlayLayout] with [OverlayPosition.Left] / [OverlayPosition.Right] |
 * | Centre overlay        | [OverlayLayout] with [OverlayPosition.Center], and [TvAlert] |
 * | Bottom overlay        | [OverlayLayout] with [OverlayPosition.Bottom] |
 * | Actions               | [ActionsRow]                                  |
 * | Alert                 | [TvAlert]                                     |
 */

/** Which edge an overlay is anchored to. */
enum class OverlayPosition { Left, Right, Center, Bottom }

/**
 * A panel over the current screen.
 *
 * Covers the guide's four overlay templates in one composable, since they differ only in anchor and
 * width. Used for the player's control bar (bottom), the camera info panel (right), and confirmations
 * (centre).
 *
 * @param visible Overlays are transient. Leaving one up permanently would defeat the point of a
 *   full-bleed video layout.
 * @param dimBackground Whether the layer beneath is dimmed. True for anything modal, so it reads as
 *   unavailable — with no cursor, dimming is the only signal that focus won't go there.
 */
@Composable
fun OverlayLayout(
    visible: Boolean,
    position: OverlayPosition,
    modifier: Modifier = Modifier,
    dimBackground: Boolean = position == OverlayPosition.Center,
    panelWidth: Dp = TvLayout.span(4),
    content: @Composable BoxScope.() -> Unit,
) {
    if (!visible) return

    Box(modifier = modifier.fillMaxSize()) {
        if (dimBackground) {
            Box(Modifier.fillMaxSize().background(Scrims.modal()))
        }

        val alignment = when (position) {
            OverlayPosition.Left -> Alignment.CenterStart
            OverlayPosition.Right -> Alignment.CenterEnd
            OverlayPosition.Center -> Alignment.Center
            OverlayPosition.Bottom -> Alignment.BottomCenter
        }

        val panelModifier = when (position) {
            OverlayPosition.Bottom -> Modifier.fillMaxWidth()
            OverlayPosition.Center -> Modifier.widthIn(max = TvLayout.span(6))
            else -> Modifier.width(panelWidth).fillMaxHeight()
        }

        Box(
            modifier = Modifier
                .align(alignment)
                .then(panelModifier)
                .padding(TvLayout.SafeArea)
                .focusGroup(),
            content = content,
        )
    }
}

/**
 * A row of actions.
 *
 * The guide's "Actions" template, and the one place the buttons spec's grouping rules are enforced:
 * one variant per group, one primary action per screen, sentence-case labels, no wrapping. Callers
 * supply buttons from `TvButtons.kt`, which carry those rules individually.
 */
@Composable
fun ActionsRow(
    modifier: Modifier = Modifier,
    spacing: Dp = Spacing.S,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Screen title, with optional supporting text.
 *
 * `headlineLarge` for the title and `bodyMedium` for support, per the type role map — and support text
 * never drops below `bodyMedium`, because anything smaller is not readable from a sofa.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.headlineLarge)
            if (supporting != null) {
                Spacer(Modifier.height(Spacing.XXS))
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            // The action sits at the right edge, where nothing in the nav strip is directly above it, so
            // geometric focus search finds no candidate and Up strands the viewer. See [LocalNavStripFocus].
            val navFocus = LocalNavStripFocus.current
            ActionsRow(
                modifier = if (navFocus == null) {
                    Modifier
                } else {
                    Modifier.focusProperties { up = navFocus }
                },
                content = trailing,
            )
        }
    }
}

