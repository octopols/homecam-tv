package com.octopols.homecam.ui.playback

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.octopols.homecam.LocalAppContainer
import com.octopols.homecam.R
import com.octopols.homecam.data.DayCoverage
import com.octopols.homecam.data.NvrTimestamp
import com.octopols.homecam.data.dayLabel
import com.octopols.homecam.player.PlaybackState
import com.octopols.homecam.player.channelStep
import com.octopols.homecam.player.VlcVideoView
import com.octopols.homecam.player.rememberPlaybackState
import com.octopols.homecam.ui.AppUiState
import com.octopols.homecam.ui.common.BusyIndicator
import com.octopols.homecam.ui.playback.DatePickerOverlay
import com.octopols.homecam.ui.playback.DateStepper
import com.octopols.homecam.ui.common.HGap
import com.octopols.homecam.ui.common.IconButtonSize
import com.octopols.homecam.ui.common.RecordedBadge
import com.octopols.homecam.ui.player.PlayerBottomChrome
import com.octopols.homecam.ui.player.PlayerTopChrome
import com.octopols.homecam.ui.playback.RecordingTimeline
import com.octopols.homecam.ui.common.StatusMessage
import com.octopols.homecam.ui.common.TvIconButton
import com.octopols.homecam.ui.common.ActionsRow
import com.octopols.homecam.ui.theme.Motion
import com.octopols.homecam.ui.theme.Spacing
import kotlinx.coroutines.delay
import java.util.Calendar

/**
 * Recorded playback, step two: **watch and scrub.**
 *
 * Modelled on how YouTube TV and Google TV playback behave, because that is the interaction every viewer has
 * already learned: video fills the screen, a keypress brings up a bar with a timeline and a handful of
 * controls, and it fades again.
 *
 * **The controls are down to four**, from the previous seven-plus scattered across two screens:
 * play/pause, mute, the timeline, and the clock. Skip-by-window, restart, duration selection and hour
 * selection are all gone — the timeline does every one of those jobs better, and each was a control that
 * existed because the timeline did not.
 *
 * **How scrubbing works without a seekable stream.** The recorder streams a fixed start-to-end range and
 * stops; there is no seek on that endpoint. So the playhead moves freely as the viewer holds left or right
 * and nothing happens to the video, then Select reopens the stream at that point. On a remote this is
 * genuinely better than true seeking would be: no reconnect storm while scrubbing, and the viewer chooses the
 * moment to commit.
 *
 * The bar shows real recorded coverage from the recorder's file index, so a gap on the timeline is a gap on
 * the disk. See `RecordingTimeline`.
 */
@Composable
fun PlaybackScreen(
    state: AppUiState,
    channel: Int,
    startAtMillis: Long,
    onSelectChannel: (Int, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current

    // Where the viewer is pointing, and where playback actually started. Kept apart on purpose: moving the
    // playhead must not disturb the stream, and the difference between the two is what the timeline shows.
    var playingFromMillis by remember { mutableLongStateOf(startAtMillis) }
    var reopenToken by remember { mutableIntStateOf(0) }

    // Where the marker is being dragged to, or null when it is simply following playback. Keeping these apart is
    // what lets the clock show the footage's real time while still allowing the viewer to aim somewhere else.
    var scrubMillis by remember { mutableStateOf<Long?>(null) }
    var positionMillis by remember { mutableLongStateOf(startAtMillis) }
    var pickerOpen by remember { mutableStateOf(false) }

    // Set when the day changes, cleared once playback has been aimed at that day's first footage.
    var pendingAutoStart by remember { mutableStateOf(false) }

    var paused by remember { mutableStateOf(false) }
    var audioOn by remember { mutableStateOf(state.settings.audioEnabled) }
    var controlsShownAt by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsHaveFocus by remember { mutableStateOf(false) }

    val playback = rememberPlaybackState()
    val timelineFocus = remember { FocusRequester() }
    val dateBoxFocus = remember { FocusRequester() }

    // Opacity, not presence. A hidden-but-focusable bar is what keeps the d-pad working.
    val barAlpha by animateFloatAsState(
        targetValue = if (controlsVisible) 1f else 0f,
        // Appearing answers a keypress and has to feel instant; fading out is ambient and stays gentle.
        animationSpec = if (controlsVisible) Motion.instant() else Motion.medium(),
        label = "controls-alpha",
    )

    // The marker the viewer sees: their scrub target if they are aiming, otherwise the frame on screen.
    val playheadMillis = scrubMillis ?: positionMillis
    val dayStart = remember(playheadMillis) { startOfDay(playheadMillis) }
    val todayStart = remember { startOfDay(System.currentTimeMillis()) }
    val selectedDaysAgo = remember(dayStart, todayStart) {
        ((todayStart - dayStart) / DayCoverage.DAY_MILLIS).toInt().coerceAtLeast(0)
    }
    val allCoverage by container.recordings.coverage.collectAsStateWithLifecycle()
    // Null until the recorder has been asked how far back it goes. Offering one day meanwhile is better than
    // offering a fortnight that might not exist — the picker widens the moment the answer arrives.
    val retentionDays by container.recordings.retentionDays.collectAsStateWithLifecycle()
    val coverage = allCoverage[container.recordings.key(channel, dayStart)]
        ?: DayCoverage.empty(channel, dayStart)

    LaunchedEffect(channel, dayStart) {
        container.recordings.load(channel, dayStart)
    }

    // Start playing as soon as the day's index arrives, without waiting for the viewer to aim.
    //
    // Picking a date is already a complete instruction — "show me this day" — so making them then find a moment on
    // the bar and press Select again is a second decision for something they have effectively already asked for.
    // Jumping to the earliest footage that actually exists also means the answer is never an empty window: the
    // start of the *recording* rather than the start of the calendar day.
    // `pendingAutoStart` is a key, and leaving it out was the bug behind "the first click does nothing".
    //
    // The effect only restarts when one of its keys changes. Picking a date whose index was *already cached* —
    // today, or any day visited earlier in the session — changes `dayStart` but leaves `loading` false and
    // `segments.size` the same, so on some orderings the flag was set after the effect had already run for that
    // coverage state and nothing ever triggered. The second click then appeared to work because by then some other
    // key had moved. Keying on the flag itself makes the request fire whenever it is raised and the data is ready.
    LaunchedEffect(pendingAutoStart, dayStart, coverage.loading, coverage.segments.size) {
        if (!pendingAutoStart || coverage.loading) return@LaunchedEffect
        val earliest = coverage.segments.minByOrNull { it.startMillis }
        pendingAutoStart = false
        if (earliest != null) {
            playingFromMillis = earliest.startMillis
            positionMillis = earliest.startMillis
            scrubMillis = null
            reopenToken += 1
            playback.value = PlaybackState.Connecting
        }
    }

    LaunchedEffect(controlsShownAt, controlsHaveFocus) {
        controlsVisible = true
        if (controlsHaveFocus) return@LaunchedEffect
        delay(CONTROLS_TIMEOUT_MILLIS)
        controlsVisible = false
    }

    // The timeline is the primary control, so it takes focus on open — left/right scrubs immediately.
    LaunchedEffect(Unit) {
        delay(FOCUS_DELAY_MILLIS)
        runCatching { timelineFocus.requestFocus() }
    }

    val cameraName = state.camera(channel)?.name
        ?: stringResource(R.string.playback_channel, channel)

    val url = remember(state.settings, channel, playingFromMillis) {
        val end = playingFromMillis + CHUNK_MILLIS
        state.settings.streamUrls().playback(
            channel = channel,
            start = timestampOf(playingFromMillis),
            end = timestampOf(end),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    controlsShownAt = System.currentTimeMillis()
                }
                // The moment carries across. Changing camera is a change of viewpoint, not of time — the
                // reason to switch is almost always to see the same event from somewhere else.
                event.channelStep()?.let { step ->
                    state.channelAfter(channel, step)?.let { next -> onSelectChannel(next, playheadMillis) }
                    return@onPreviewKeyEvent true
                }
                false
            },
    ) {
        key(url, reopenToken) {
            VlcVideoView(
                url = url,
                modifier = Modifier.fillMaxSize(),
                audioEnabled = audioOn,
                // Deeper than live view: archive reads arrive from disk in bursts, and nothing here is
                // time-critical, so a bigger buffer buys smoothness at no cost that matters.
                cachingMs = PLAYBACK_CACHING_MS,
                paused = paused,

                onStateChanged = { playback.value = it },
                onPositionChanged = { offset ->
                    // libVLC reports milliseconds into the requested window, so the footage's real time is the
                    // window's start plus that offset.
                    if (scrubMillis == null) positionMillis = playingFromMillis + offset
                },
            )
        }


        val dayIsFuture = dayStart > todayStart
        val dayIsEmpty = !coverage.loading && !coverage.failed && coverage.segments.isEmpty()

        when {
            dayIsFuture -> DayMessage(
                iconRes = R.drawable.ic_schedule,
                title = stringResource(R.string.playback_future_title),
                detail = stringResource(R.string.playback_future_detail),
            )

            dayIsEmpty -> DayMessage(
                iconRes = R.drawable.ic_camera_off,
                title = stringResource(R.string.playback_no_recording_title),
                detail = stringResource(
                    R.string.playback_no_recording_detail,
                    dayLabel(selectedDaysAgo),
                ),
            )

            else -> PlaybackStateOverlay(state = playback.value)
        }

        PlayerTopChrome { chromeModifier ->
            Row(
                modifier = chromeModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                RecordedBadge(label = stringResource(R.string.badge_recorded))
                Text(
                    text = cameraName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        PlayerBottomChrome(alpha = barAlpha) {
            PlaybackControls(
                coverage = coverage,
                playheadMillis = playheadMillis,
                paused = paused,
                audioOn = audioOn,
                modifier = Modifier.onFocusChanged { controlsHaveFocus = it.hasFocus },
                onScrub = { scrubMillis = it },
                selectedDaysAgo = selectedDaysAgo,
                onOpenPicker = { pickerOpen = true },
                dateBoxFocus = dateBoxFocus,
                onSelectDay = { daysAgo ->
                    // Keep the time of day and change only the date, so stepping back a day lands at the same
                    // clock time rather than resetting to midnight — you are almost always comparing "this time
                    // yesterday" with now.
                    val timeOfDay = playheadMillis - dayStart
                    val target = todayStart - daysAgo * DayCoverage.DAY_MILLIS + timeOfDay
                    // Never past the present: the recorder would return an empty stream, which looks identical
                    // to a failure.
                    val clamped = target.coerceAtMost(System.currentTimeMillis() - FUTURE_GUARD_MILLIS)
                    scrubMillis = clamped
                    positionMillis = clamped
                },
                onCommit = { target ->
                    paused = false
                    playingFromMillis = target
                    positionMillis = target
                    scrubMillis = null
                    // Force the loading state immediately. Without this the previous stream's `Playing` lingers
                    // for the second or two the recorder takes to open the new window, so a deliberate jump
                    // looked like nothing had happened.
                    playback.value = PlaybackState.Connecting
                    // Bumped so committing to the same instant twice still reopens: the URL would be
                    // identical, and both `remember` and `key` compare by value.
                    reopenToken += 1
                },
                onTogglePause = { paused = !paused },
                onToggleAudio = { audioOn = !audioOn },
                retentionDays = retentionDays ?: 1,
                timelineFocus = timelineFocus,
            )
        }

        DatePickerOverlay(
            visible = pickerOpen,
            selectedDaysAgo = selectedDaysAgo,
            retentionDays = retentionDays ?: 1,
            onSelect = { daysAgo ->
                scrubMillis = null
                positionMillis = todayStart - daysAgo * DayCoverage.DAY_MILLIS
                pendingAutoStart = true
            },
            onDismiss = { pickerOpen = false },
        )
    }
}

/**
 * A centred explanation for a day with nothing to play.
 *
 * Shown instead of the player's own overlay, not on top of it: an empty day is not a playback failure, and
 * stacking a spinner or an error behind this message would be two different claims about the same thing.
 */
@Composable
private fun DayMessage(
    iconRes: Int,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        StatusMessage(iconRes = iconRes, title = title, detail = detail)
    }
}

/**
 * Date, timeline, then play/pause and mute — what a viewer already knows from YouTube TV.
 *
 * Scan speed was removed: it did not speed playback up, because the recorder paces archive reads at realtime.
 * It played eight seconds and skipped ahead, which is the timeline's job without a submenu or an explanation.
 *
 * The timeline sits above the buttons so it takes focus first.
 */
@Composable
private fun PlaybackControls(
    coverage: DayCoverage,
    playheadMillis: Long,
    paused: Boolean,
    audioOn: Boolean,
    onScrub: (Long) -> Unit,
    onCommit: (Long) -> Unit,
    selectedDaysAgo: Int,
    onSelectDay: (Int) -> Unit,
    onOpenPicker: () -> Unit,
    retentionDays: Int,
    dateBoxFocus: FocusRequester,
    onTogglePause: () -> Unit,
    onToggleAudio: () -> Unit,
    timelineFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        // Day, then time, then playback controls — the order the decision is actually made in, and therefore the
        // order downward focus should walk.
        DateStepper(
            daysAgo = selectedDaysAgo,
            onStep = onSelectDay,
            onOpenPicker = onOpenPicker,
            retentionDays = retentionDays,
            dateBoxFocus = dateBoxFocus,
        )

        RecordingTimeline(
            coverage = coverage,
            playheadMillis = playheadMillis,
            onScrub = onScrub,
            onCommit = onCommit,
            modifier = Modifier
                .focusRequester(timelineFocus)
                // Up always goes to the date box, never to whichever arrow happens to be overhead.
                .focusProperties { up = dateBoxFocus },
        )

        // Buttons on the left, matching the timeline's left edge. Centred buttons would sit under the middle of
        // the bar and read as unrelated to it.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionsRow {
                TvIconButton(
                    iconRes = if (paused) R.drawable.ic_play else R.drawable.ic_pause,
                    contentDescription = stringResource(
                        if (paused) R.string.playback_resume else R.string.playback_pause,
                    ),
                    onClick = onTogglePause,
                    size = IconButtonSize.Medium,
                )
                HGap()
                TvIconButton(
                    iconRes = if (audioOn) R.drawable.ic_volume_on else R.drawable.ic_volume_off,
                    contentDescription = stringResource(
                        if (audioOn) R.string.player_mute else R.string.player_unmute,
                    ),
                    onClick = onToggleAudio,
                    size = IconButtonSize.Medium,
                )
            }
        }
    }
}

/**
 * Playback overlays.
 *
 * Differs from the live player's in two ways that matter:
 *  - `Ended` is **normal** here — the chunk finished. It says so and points at the timeline, rather than
 *    reporting a fault.
 *  - `Failed` names the known Dahua-archive-over-RTSP limitation and points at what does work, instead of
 *    leaving the viewer to conclude the footage is gone.
 */
@Composable
private fun PlaybackStateOverlay(state: PlaybackState, modifier: Modifier = Modifier) {
    when (state) {
        PlaybackState.Playing -> Unit

        PlaybackState.Connecting -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BusyIndicator()
                Text(
                    text = stringResource(R.string.playback_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.S),
                )
            }
        }

        PlaybackState.Ended -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            StatusMessage(
                iconRes = R.drawable.ic_recordings,
                title = stringResource(R.string.playback_window_ended_title),
                detail = stringResource(R.string.playback_window_ended_detail),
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
                iconRes = R.drawable.ic_warning,
                title = stringResource(R.string.playback_failed_title),
                detail = stringResource(R.string.playback_failed_detail),
                tint = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun timestampOf(millis: Long): NvrTimestamp {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return NvrTimestamp.of(
        c.get(Calendar.YEAR),
        c.get(Calendar.MONTH) + 1,
        c.get(Calendar.DAY_OF_MONTH),
        c.get(Calendar.HOUR_OF_DAY),
        c.get(Calendar.MINUTE),
        c.get(Calendar.SECOND),
    )
}

/**
 * How much footage each request asks for.
 *
 * Thirty minutes. The window has to be bounded because the endpoint requires an end time, and this is long
 * enough that ordinary viewing never reaches the end, while short enough that the recorder is not asked to
 * open a multi-hour read it will mostly discard when the viewer scrubs away.
 */
private const val CHUNK_MILLIS = 30 * 60 * 1000L

private const val CONTROLS_TIMEOUT_MILLIS = 5_000L

private const val FOCUS_DELAY_MILLIS = 100L

/** Deeper than live view. Archive reads arrive in bursts and nothing here is time-critical. */
private const val PLAYBACK_CACHING_MS = 1_500

/**
 * How far short of the present a jump is clamped.
 *
 * The newest footage may still be buffered rather than committed to disk, and a window that runs past what is
 * written comes back empty — which reads as broken rather than as "you asked for the future".
 */
private const val FUTURE_GUARD_MILLIS = 2 * 60 * 1000L
