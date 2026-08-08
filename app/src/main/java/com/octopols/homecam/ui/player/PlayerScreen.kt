package com.octopols.homecam.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.octopols.homecam.R
import com.octopols.homecam.data.StreamQuality
import com.octopols.homecam.player.PlaybackState
import com.octopols.homecam.player.channelStep
import com.octopols.homecam.player.VlcVideoView
import com.octopols.homecam.player.rememberPlaybackState
import com.octopols.homecam.ui.AppUiState
import com.octopols.homecam.ui.common.BusyIndicator
import com.octopols.homecam.ui.common.IconButtonSize
import com.octopols.homecam.ui.common.LiveBadge
import com.octopols.homecam.ui.player.PlayerBottomChrome
import com.octopols.homecam.ui.player.PlayerTopChrome
import com.octopols.homecam.ui.common.QualityBadge
import com.octopols.homecam.ui.common.StatusMessage
import com.octopols.homecam.ui.common.TvIconButton
import com.octopols.homecam.ui.common.ActionsRow
import com.octopols.homecam.ui.theme.Motion
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.TvLayout
import kotlinx.coroutines.delay

/**
 * Fullscreen live view of one camera, always on the main stream — the one screen with a single decode in
 * flight, and the only one where the extra detail earns anything.
 *
 * The control bar stays composed and focusable at all times and only its opacity animates. Hiding it outright
 * strands the d-pad: Compose resolves movement geometrically, so a hidden bar leaves keypresses with nowhere
 * to go. It fades after [CONTROLS_TIMEOUT_MILLIS] of stillness and any keypress brings it back.
 *
 * No on-screen back button — the remote has one.
 */
@Composable
fun PlayerScreen(
    state: AppUiState,
    channel: Int,
    onSelectChannel: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val camera = state.camera(channel)
    val settings = state.settings

    var audioOn by remember { mutableStateOf(settings.audioEnabled) }
    var controlsShownAt by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }

    val playback = rememberPlaybackState()
    val firstControl = remember { FocusRequester() }

    val barAlpha by animateFloatAsState(
        targetValue = if (controlsVisible) 1f else 0f,
        // Appearing answers a keypress and has to feel instant; fading out is ambient and stays gentle.
        animationSpec = if (controlsVisible) Motion.instant() else Motion.medium(),
        label = "controls-alpha",
    )

    // Restarted on every keypress, so the timer measures inactivity rather than time since the screen opened.
    LaunchedEffect(controlsShownAt) {
        controlsVisible = true
        delay(CONTROLS_TIMEOUT_MILLIS)
        controlsVisible = false
    }

    // The bar is the only focusable thing here, so focus goes to it and stays — every d-pad press has
    // somewhere to go even while the bar is faded out.
    LaunchedEffect(Unit) {
        delay(FOCUS_DELAY_MILLIS)
        runCatching { firstControl.requestFocus() }
    }

    if (camera == null) {
        Box(
            modifier = modifier.fillMaxSize().padding(TvLayout.SafeArea),
            contentAlignment = Alignment.Center,
        ) {
            StatusMessage(
                iconRes = R.drawable.ic_camera_off,
                title = stringResource(R.string.player_no_camera_title),
                detail = stringResource(R.string.player_no_camera_detail, channel),
            )
        }
        return
    }

    val url = remember(settings, channel) {
        settings.streamUrls().live(channel, StreamQuality.MAIN)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // onPreviewKeyEvent, not onKeyEvent: the bar has to reveal before a child consumes the press,
            // or the first press after a hide is swallowed and the viewer has to press twice.
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    controlsShownAt = System.currentTimeMillis()
                }
                event.channelStep()?.let { step ->
                    state.channelAfter(channel, step)?.let(onSelectChannel)
                    return@onPreviewKeyEvent true
                }
                // Never consumed — revealing the bar must not also stop the press from doing its job.
                false
            },
    ) {
        key(url) {
            VlcVideoView(
                url = url,
                modifier = Modifier.fillMaxSize(),
                audioEnabled = audioOn,
                cachingMs = settings.networkCachingMs,
                onStateChanged = { playback.value = it },
            )
        }


        PlayerStateOverlay(state = playback.value)

        // Identity strip, always visible unlike the bar. A fullscreen frame with no label is genuinely
        // ambiguous once there are four cameras all pointed at concrete and a wall.
        PlayerTopChrome { chromeModifier ->
            Row(
                modifier = chromeModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                LiveBadge()
                QualityBadge(
                    mainStream = true,
                    resolution = camera.profiles?.main?.label,
                )
                Text(
                    text = camera.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        PlayerBottomChrome(alpha = barAlpha) {
            PlayerControls(
                audioOn = audioOn,
                onToggleAudio = { audioOn = !audioOn },
                firstControlFocus = firstControl,
            )
        }
    }
}

/**
 * Mute, and nothing else.
 *
 * The quality switch was removed: fullscreen is a single decode, so the only thing it could do was make the
 * picture worse — and it was the last way a channel with an unusable sub-stream could still be shown on one.
 * The resolution in use is stated in the identity strip above, as information rather than a decision.
 */
@Composable
private fun PlayerControls(
    audioOn: Boolean,
    onToggleAudio: () -> Unit,
    firstControlFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionsRow {
            TvIconButton(
                iconRes = if (audioOn) R.drawable.ic_volume_on else R.drawable.ic_volume_off,
                contentDescription = stringResource(
                    if (audioOn) R.string.player_mute else R.string.player_unmute,
                ),
                onClick = onToggleAudio,
                size = IconButtonSize.Medium,
                modifier = Modifier.focusRequester(firstControlFocus),
            )
        }
    }
}

/** What covers the frame while it isn't showing one. */
@Composable
fun PlayerStateOverlay(state: PlaybackState, modifier: Modifier = Modifier) {
    when (state) {
        PlaybackState.Playing -> Unit

        PlaybackState.Connecting -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            BusyIndicator()
        }

        PlaybackState.Ended -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            StatusMessage(
                iconRes = R.drawable.ic_camera_off,
                title = stringResource(R.string.player_ended_title),
                detail = stringResource(R.string.player_ended_detail),
            )
        }

        PlaybackState.NoVideo -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            StatusMessage(
                iconRes = R.drawable.ic_camera_off,
                title = stringResource(R.string.player_no_video_title),
                detail = stringResource(R.string.player_no_video_detail),
            )
        }

        is PlaybackState.Failed -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            StatusMessage(
                iconRes = R.drawable.ic_camera_off,
                title = stringResource(R.string.player_failed_title),
                detail = stringResource(R.string.tile_attempt, state.attempt),
            )
        }
    }
}

/**
 * How long the bar stays up.
 *
 * Long enough to read it and reach a second button without it vanishing mid-reach; short enough that an
 * idle screen returns to a clean frame. Any keypress restarts it, and focus inside the bar suspends it.
 */
private const val CONTROLS_TIMEOUT_MILLIS = 5_000L

private const val FOCUS_DELAY_MILLIS = 100L
