package com.octopols.homecam.ui.recordings

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.octopols.homecam.R
import com.octopols.homecam.ui.navigation.contentEntry
import com.octopols.homecam.nav.Destination
import com.octopols.homecam.ui.AppUiState
import com.octopols.homecam.ui.common.CameraStandardCard
import com.octopols.homecam.ui.common.CardContent
import com.octopols.homecam.ui.common.StatusMessage
import com.octopols.homecam.ui.common.ScreenHeader
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.TvLayout

/**
 * Recordings, step one: **pick a camera.**
 *
 * That is the entire screen, and the restraint is the point. The previous version put a day tab row, a
 * 24-row hour list, a window-length radio group, a camera radio group and a Play button on screen at once —
 * five decisions before a single frame appeared, four of which the viewer has no basis for making until they
 * can see something. It read as a query builder.
 *
 * Now the flow matches the question people actually arrive with, which is always "what happened at the front
 * door": choose the camera, then scrub. Everything else — which day, which moment, how long — moves onto the
 * playback screen where there is video to judge it against. That is progressive disclosure applied to the
 * screen that needed it most.
 *
 * Opening at "a few minutes ago" rather than at midnight is deliberate: the overwhelmingly common case is
 * reviewing something that just happened, so the default lands there and the timeline is right underneath for
 * anything older.
 */
@Composable
fun RecordingsScreen(
    state: AppUiState,
    onNavigate: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.cameras.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().padding(TvLayout.SafeArea),
            contentAlignment = Alignment.Center,
        ) {
            StatusMessage(
                iconRes = R.drawable.ic_camera_off,
                title = stringResource(
                    if (state.settings.isConfigured) {
                        R.string.home_no_cameras_title
                    } else {
                        R.string.settings_not_configured
                    },
                ),
                detail = stringResource(
                    if (state.settings.isConfigured) {
                        R.string.home_no_cameras_detail
                    } else {
                        R.string.settings_not_configured_detail
                    },
                ),
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = TvLayout.SafeHorizontal,
                end = TvLayout.SafeHorizontal,
                top = Spacing.M,
                bottom = TvLayout.SafeVertical,
            ),
    ) {
        ScreenHeader(
            title = stringResource(R.string.destination_recordings),
            supporting = stringResource(R.string.recordings_pick_camera),
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(CAMERA_COLUMNS),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusGroup(),
            contentPadding = PaddingValues(
                top = Spacing.HeaderToContent,
                bottom = Spacing.ListBottom,
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.L),
            verticalArrangement = Arrangement.spacedBy(Spacing.L),
        ) {
            itemsIndexed(state.cameras, key = { _, camera -> camera.channel }) { index, camera ->
                CameraStandardCard(
                    modifier = if (index == 0) Modifier.contentEntry() else Modifier,
                    content = CardContent(
                        title = camera.name,
                        subtitle = camera.zoneLabel,
                    ),
                    snapshot = camera.snapshot,
                    status = camera.status,
                    onClick = {
                        onNavigate(
                            Destination.Playback(
                                channel = camera.channel,
                                atMillis = System.currentTimeMillis() - RECENT_OFFSET_MILLIS,
                            ),
                        )
                    },
                )
            }
        }
    }
}

/**
 * How far back playback opens.
 *
 * Ten minutes. Far enough back that the very newest footage — which may still be buffered rather than
 * committed to disk — is not what gets requested, and near enough that "what just happened" is on screen
 * without touching the timeline.
 */
private const val CAMERA_COLUMNS = 4

private const val RECENT_OFFSET_MILLIS = 10 * 60 * 1000L
