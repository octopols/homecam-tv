package com.octopols.homecam.ui.playback

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.octopols.homecam.R
import com.octopols.homecam.data.dayLabel
import com.octopols.homecam.ui.common.OverlayLayout
import com.octopols.homecam.ui.common.OverlayPosition
import com.octopols.homecam.ui.theme.FocusTokens
import com.octopols.homecam.ui.theme.SheetShape
import com.octopols.homecam.ui.theme.Spacing
import kotlinx.coroutines.delay
import com.octopols.homecam.ui.common.TvIconButton
import com.octopols.homecam.ui.common.IconButtonSize
import com.octopols.homecam.ui.common.RadioRow
import com.octopols.homecam.ui.common.SecondaryButton

/**
 * The date control above the playback timeline.
 *
 * `‹  Today  ›` — three focusables: step back a day, open the picker, step forward a day.
 *
 * **Why this replaced a strip of day chips.** The chip strip put fourteen equally-weighted targets on screen for
 * a value that is almost always "today" or "yesterday", and it competed with the timeline directly underneath for
 * the same left/right gesture — two horizontal scrollers stacked on top of each other, which is confusing to
 * operate and reads as unfinished. A stepper makes the common case one keypress, states the current date plainly,
 * and keeps the full range one level down where it costs nothing until it is wanted. It is also what every
 * recorder UI and DVR app converges on, for the same reasons.
 *
 * Stepping forward is disabled on today. There is no footage in the future, and an arrow that leads somewhere
 * guaranteed empty is worse than one that is visibly unavailable.
 */
@Composable
fun DateStepper(
    daysAgo: Int,
    onStep: (Int) -> Unit,
    onOpenPicker: () -> Unit,
    retentionDays: Int,
    modifier: Modifier = Modifier,
    /**
     * Attached to the date box so callers can aim focus at it explicitly.
     *
     * The timeline below points its Up direction here. Left to geometry, Up from a full-width seek bar lands on
     * whichever of the three controls happens to be overhead — usually an arrow, and which arrow depends on where
     * the playhead is, so the same keypress did different things at different times. Always arriving at the date
     * box and stepping out to the arrows from there is one predictable path.
     */
    dateBoxFocus: FocusRequester? = null,
) {
    Row(
        modifier = modifier.focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        TvIconButton(
            iconRes = R.drawable.ic_chevron_left,
            contentDescription = stringResource(R.string.playback_previous_day),
            onClick = { onStep(daysAgo + 1) },
            enabled = daysAgo < retentionDays - 1,
            size = IconButtonSize.Small,
        )

        // The date itself is the control that opens the picker. Making the label the button means there is no
        // separate, unexplained icon to discover.
        Surface(
            onClick = onOpenPicker,
            modifier = dateBoxFocus?.let { Modifier.focusRequester(it) } ?: Modifier,
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = SheetShape),
            colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                focusedContainerColor = MaterialTheme.colorScheme.inverseSurface,
                focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ),
            scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(
                focusedScale = FocusTokens.ScaleSubtle,
            ),
        ) {
            // Centred inside a minimum width, *not* fillMaxWidth. Filling the width made the Surface greedy in
            // its Row, so the date box stretched across the screen and pushed the forward arrow off the end.
            Box(
                modifier = Modifier
                    .widthIn(min = DATE_BOX_MIN_WIDTH)
                    .padding(horizontal = Spacing.M, vertical = Spacing.XS + 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = dayLabel(daysAgo),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }

        TvIconButton(
            iconRes = R.drawable.ic_chevron_right,
            contentDescription = stringResource(R.string.playback_next_day),
            onClick = { onStep(daysAgo - 1) },
            // No footage exists in the future, so forward stops at today.
            enabled = daysAgo > 0,
            size = IconButtonSize.Small,
        )
    }
}

/**
 * The full date list, as a centre overlay.
 *
 * A vertical list rather than a month grid. A grid needs two-axis navigation to reach a cell and would show four
 * weeks of dates that cannot contain anything — this recorder holds about two weeks and overwrites. A single
 * column of the dates that could plausibly have footage is one axis, and every row is a real answer.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DatePickerOverlay(
    visible: Boolean,
    selectedDaysAgo: Int,
    retentionDays: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    val labels = remember(retentionDays) { (0 until retentionDays).map { dayLabel(it) } }
    val listState = rememberLazyListState()
    val listFocus = remember { FocusRequester() }

    // Take focus, and hold it. Retried because the list has no focusable child until it has composed rows, and a
    // single attempt during that window would leave the popup on screen with focus still on the timeline behind
    // it — visible controls the viewer cannot reach.
    LaunchedEffect(Unit) {
        runCatching { listState.scrollToItem(selectedDaysAgo.coerceIn(0, labels.lastIndex)) }
        repeat(FOCUS_ATTEMPTS) {
            delay(FOCUS_RETRY_MILLIS)
            if (runCatching { listFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }

    // Back closes the popup rather than leaving the screen. Registered inside the overlay so it takes precedence
    // over the app's own handler while the popup is up, which is what makes Back mean "cancel this" here and
    // "go back a screen" everywhere else.
    BackHandler(enabled = true) { onDismiss() }

    OverlayLayout(visible = true, position = OverlayPosition.Center, modifier = modifier) {
        Surface(
            modifier = Modifier
                .width(PICKER_WIDTH)
                // A real focus trap. Without it the d-pad walks straight out of the popup into the player
                // controls behind it, which is the "lose control" behaviour — the popup is modal, so focus has to
                // be modal too. Cancelling every exit direction is what enforces that.
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup(),
            shape = SheetShape,
            tonalElevation = FocusTokens.Elevation5,
        ) {
            Column(modifier = Modifier.padding(Spacing.L)) {
                Text(
                    text = stringResource(R.string.playback_pick_date),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = Spacing.S),
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .heightIn(max = PICKER_MAX_HEIGHT)
                        .focusRequester(listFocus)
                        .focusGroup(),
                    contentPadding = PaddingValues(bottom = Spacing.XS),
                    verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
                ) {
                    itemsIndexed(labels, key = { index, _ -> index }) { index, label ->
                        RadioRow(
                            headline = label,
                            selected = index == selectedDaysAgo,
                            onSelect = {
                                onSelect(index)
                                onDismiss()
                            },
                        )
                    }
                }

                Box(Modifier.padding(top = Spacing.S)) {
                    // A visible way out, per the navigation guidance on confirming overlays.
                    SecondaryButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}

private val DATE_BOX_MIN_WIDTH = 168.dp
private val PICKER_WIDTH = 420.dp
/**
 * Max height for the scrolling list of dates.
 *
 * Sized so the whole popup fits the safe area: 540dp of panel, less the safe margins, the title and the Cancel
 * button. At 420dp the popup ran off the bottom of the screen and took Cancel with it — an overlay whose only
 * visible exit is off-screen.
 */
private val PICKER_MAX_HEIGHT = 288.dp

private const val FOCUS_ATTEMPTS = 10
private const val FOCUS_RETRY_MILLIS = 60L
