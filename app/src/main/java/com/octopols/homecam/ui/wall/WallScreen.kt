package com.octopols.homecam.ui.wall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.octopols.homecam.data.StreamQuality
import com.octopols.homecam.data.WallLayout
import com.octopols.homecam.LocalAppContainer
import com.octopols.homecam.R
import com.octopols.homecam.ui.navigation.contentEntry
import com.octopols.homecam.player.PlaybackState
import com.octopols.homecam.player.VlcVideoView
import com.octopols.homecam.player.rememberPlaybackState
import com.octopols.homecam.ui.AppUiState
import com.octopols.homecam.ui.CameraView
import com.octopols.homecam.ui.common.BusyIndicator
import com.octopols.homecam.ui.common.LiveBadge
import com.octopols.homecam.ui.common.LiveTileCard
import com.octopols.homecam.ui.common.SecondaryButton
import com.octopols.homecam.ui.common.Scrims
import com.octopols.homecam.ui.common.StatusMessage
import com.octopols.homecam.ui.common.ScreenHeader
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.TvLayout

/**
 * The wall: every camera live, at once.
 *
 * **Tiles are exactly 16:9, and the grid is sized to fit rather than stretched to fill.** This is the fix
 * for the squeezed, black-bordered mess the previous version produced, and it took two changes working
 * together:
 *
 *  1. The player now forces a 16:9 display aspect, which un-squeezes the recorder's anamorphic 704x576
 *     sub-stream back to the scene's real proportions (see `VlcVideoView`).
 *  2. The tiles themselves are 16:9, computed here from the available space, instead of being whatever shape
 *     was left over after dividing the screen by rows and columns.
 *
 * Previously the tiles were `weight(1f)` in both directions, so a 2x2 grid produced roughly 2.1:1 cells and
 * a 3x3 produced 2.07:1 — neither matching the video, which is what put bars around every frame. Deriving
 * the tile size from the *narrower* of the two constraints means the video meets every edge of its tile and
 * the leftover space becomes one clean margin around the grid, where it reads as deliberate.
 *
 * **Stream choice is per channel, not global.** Grids use the sub-stream because a TV SoC has only a handful
 * of hardware decoders. But channel 4 on this recorder encodes its sub-stream at 320x240, which upscaled onto
 * a wall tile cannot answer the one question that camera exists for. So each tile asks
 * `EncodeProfileRepository` what to pull, and a channel whose sub-stream is too small gets the main stream
 * instead — one extra decode in exchange for a picture worth having.
 */
@Composable
fun WallScreen(
    state: AppUiState,
    onOpenCamera: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onEnterFullscreen: (() -> Unit)? = null,
    fullscreen: Boolean = false,
) {
    val layout = state.settings.wallLayout
    val cameras = remember(state.cameras, layout) { state.cameras.take(layout.capacity) }

    if (cameras.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize()            .padding(
                start = TvLayout.SafeHorizontal,
                end = TvLayout.SafeHorizontal,
                top = Spacing.M,
            ),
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

    // Fullscreen drops every margin. A wall exists to show as much camera as the panel can hold, and a safe-area
    // inset costs roughly 12% of the display for chrome that is not there — the overscan margin protects *text*,
    // and there is none here to protect. Only the tile gaps remain, so tiles stay distinguishable.
    if (fullscreen) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            WallGrid(
                state = state,
                cameras = cameras,
                layout = layout,
                onOpenCamera = onOpenCamera,
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                start = TvLayout.SafeHorizontal,
                end = TvLayout.SafeHorizontal,
                top = Spacing.M,
                // Real bottom clearance. Without it the grid ran to the very edge of the panel, so the lowest
                // row had no breathing room and its focus ring was clipped by the display.
                bottom = TvLayout.SafeVertical,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        val headerAction = remember { FocusRequester() }

        ScreenHeader(
            title = stringResource(R.string.destination_multiview),
            supporting = stringResource(
                R.string.multiview_header_supporting,
                layout.label,
                state.onlineCount,
                state.cameras.size,
            ),
            trailing = onEnterFullscreen?.let {
                {
                    SecondaryButton(
                        text = stringResource(R.string.multiview_fullscreen),
                        iconRes = R.drawable.ic_fullscreen,
                        onClick = it,
                        modifier = Modifier.focusRequester(headerAction),
                    )
                }
            },
        )

        WallGrid(
            state = state,
            cameras = cameras,
            layout = layout,
            onOpenCamera = onOpenCamera,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // Up out of the grid goes to Fullscreen. The tiles start at the left edge and the action sits
                // at the right, so nothing is in their upward beam and geometric search finds nothing at all —
                // which is why the action could never be reached from the wall.
                .focusProperties { up = headerAction },
        )
    }
}

/**
 * The grid, sized so every tile is 16:9.
 *
 * `BoxWithConstraints` is needed because the tile size depends on both available dimensions at once: a tile
 * can be limited by width (many columns, tall screen) or by height (few columns, short screen), and only the
 * smaller of the two produces 16:9 cells that all fit. Picking the wrong one is what puts bars back.
 */
@Composable
private fun WallGrid(
    state: AppUiState,
    cameras: List<CameraView>,
    layout: WallLayout,
    onOpenCamera: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val gaps = Spacing.XS
        val widthPerTile = (maxWidth - gaps * (layout.columns - 1)) / layout.columns
        val heightPerTile = (maxHeight - gaps * (layout.rows - 1)) / layout.rows

        // The binding constraint. A tile is 16:9, so the height a given width implies is width / (16/9);
        // whichever of the two limits produces the smaller tile is the one that governs.
        val tileWidth = min(widthPerTile, heightPerTile * TILE_ASPECT)

        Column(verticalArrangement = Arrangement.spacedBy(gaps)) {
            for (row in 0 until layout.rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(gaps)) {
                    for (column in 0 until layout.columns) {
                        val index = row * layout.columns + column
                        val camera = cameras.getOrNull(index)
                        Box(
                            Modifier
                                .width(tileWidth)
                                .aspectRatio(TILE_ASPECT),
                        ) {
                            if (camera == null) {
                                EmptyTile()
                            } else {
                                WallTile(
                                    state = state,
                                    camera = camera,
                                    onClick = { onOpenCamera(camera.channel) },
                                    modifier = if (index == 0) Modifier.contentEntry() else Modifier,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One tile.
 *
 * Overlays are the minimum that survives at wall scale: a "Live" pill and the camera name over a scrim.
 * On a 3x3 wall each tile is about 260dp wide, and anything more than that becomes clutter that also hides
 * the thing the tile exists to show. The resolution badge in particular was dropped from here — it is
 * genuinely useful on the fullscreen player and merely noisy at this size.
 */
@Composable
private fun WallTile(
    state: AppUiState,
    camera: CameraView,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val url = remember(state.settings, camera.channel, camera.gridQuality) {
        state.settings.streamUrls().live(camera.channel, camera.gridQuality)
    }
    val playback = rememberPlaybackState()

    LiveTileCard(onClick = onClick, modifier = modifier.fillMaxSize()) {
        key(url) {
            VlcVideoView(
                url = url,
                modifier = Modifier.fillMaxSize(),
                // Nine unmuted tiles would be unusable, and picking one arbitrarily to be audible is worse.
                // Audio belongs to fullscreen, where there is exactly one camera.
                audioEnabled = false,
                cachingMs = state.settings.networkCachingMs,
                onStateChanged = { next ->
                    playback.value = next
                    if (next == PlaybackState.NoVideo && camera.gridQuality == StreamQuality.SUB) {
                        container.encodeProfiles.reportSubStreamHasNoVideo(camera.channel)
                    }
                },
            )
        }

        // Bottom scrim so the name survives whatever the camera is pointed at.
        Box(Modifier.matchParentSize().background(Scrims.cinematicVertical()))

        LiveBadge(
            Modifier
                .align(Alignment.TopStart)
                .padding(Spacing.XS),
        )

        Text(
            text = camera.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Spacing.XS + 2.dp),
        )

        TileOverlay(state = playback.value)
    }
}

/**
 * What sits over a tile that is not showing frames.
 *
 * The retry count is surfaced rather than hidden behind a generic error, because a tile that says it is
 * retrying tells the viewer the app is working on it. A bare error icon has them reaching for the remote to
 * fix something that is already fixing itself.
 */
@Composable
private fun TileOverlay(state: PlaybackState, modifier: Modifier = Modifier) {
    if (state == PlaybackState.Playing) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            PlaybackState.Connecting -> BusyIndicator(size = 30.dp)

            PlaybackState.Ended -> StatusMessage(
                iconRes = R.drawable.ic_camera_off,
                title = stringResource(R.string.tile_stream_ended),
            )

            is PlaybackState.Failed -> StatusMessage(
                iconRes = R.drawable.ic_refresh,
                title = stringResource(R.string.tile_reconnecting),
                detail = stringResource(R.string.tile_attempt, state.attempt),
            )

            PlaybackState.NoVideo -> StatusMessage(
                iconRes = R.drawable.ic_camera_off,
                title = stringResource(R.string.tile_no_video),
            )

            PlaybackState.Playing -> Unit
        }
    }
}

/** An unfilled cell. Drawn rather than skipped, so the grid keeps its shape. */
@Composable
private fun EmptyTile(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.tile_empty),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 16:9 — the shape of every camera on this system, and therefore of every tile. */
private const val TILE_ASPECT = 16f / 9f
