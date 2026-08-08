package com.octopols.homecam.ui.playback

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.octopols.homecam.R
import com.octopols.homecam.data.DayCoverage
import com.octopols.homecam.data.RecordedSegment
import com.octopols.homecam.ui.theme.Motion
import com.octopols.homecam.ui.theme.PillShape
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.StateColors
import com.octopols.homecam.ui.theme.TimecodeSmallStyle
import com.octopols.homecam.ui.theme.TimecodeStyle
import java.util.Calendar
import java.util.Locale

/**
 * A 24-hour scrubbing timeline over one day of one channel.
 *
 * Filled regions come from the recorder's own file index, so a gap on the bar is a genuine gap on the disk.
 * Painting a uniform band would claim footage exists everywhere, which on a single-disk recorder set to
 * overwrite is false at the edges of retention and after any outage.
 *
 * The endpoint has no seek, so the playhead moves freely while the viewer holds left or right and only
 * [onCommit] reopens the stream. Up and down are left to focus — binding them here strands the viewer on a
 * control they cannot leave.
 *
 * @param playheadMillis Owned by the caller, so it survives the player being rebuilt underneath.
 * @param onScrub Called as the playhead moves. Must not restart playback.
 */
@Composable
fun RecordingTimeline(
    coverage: DayCoverage,
    playheadMillis: Long,
    onScrub: (Long) -> Unit,
    onCommit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    val trackHeight by animateFloatAsState(
        targetValue = if (focused) 1f else 0.62f,
        animationSpec = Motion.fast(),
        label = "timeline-height",
    )

    // Shared with the readout so the two cannot disagree about where a recording starts.
    val merged = remember(coverage.segments) { mergeContiguous(coverage.segments) }

    val activeRun = remember(merged, playheadMillis) {
        merged.firstOrNull { playheadMillis >= it.startMillis && playheadMillis < it.endMillis }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        onScrub(coverage.step(merged, playheadMillis, -STEP_MINUTES))
                        true
                    }

                    Key.DirectionRight -> {
                        onScrub(coverage.step(merged, playheadMillis, STEP_MINUTES))
                        true
                    }

                    Key.DirectionCenter, Key.Enter -> {
                        onCommit(playheadMillis)
                        true
                    }

                    else -> false
                }
            }
            .focusable(interactionSource = interaction),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        TimelineScale()

        TimelineTrack(
            coverage = coverage,
            merged = merged,
            activeRun = activeRun,
            playheadMillis = playheadMillis,
            focused = focused,
            heightFraction = trackHeight,
        )

        TimelineReadout(
            coverage = coverage,
            activeRun = activeRun,
            playheadMillis = playheadMillis,
            focused = focused,
        )
    }
}

/** Every six hours, not every hour: 24 labels across the bar is 35dp each, an unreadable smear at 3 m. */
@Composable
private fun TimelineScale(modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth()) {
        for (hour in 0 until 24 step HOURS_PER_LABEL) {
            Text(
                text = String.format(Locale.US, "%02d:00", hour),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TimelineTrack(
    coverage: DayCoverage,
    merged: List<RecordedSegment>,
    activeRun: RecordedSegment?,
    playheadMillis: Long,
    focused: Boolean,
    heightFraction: Float,
    modifier: Modifier = Modifier,
) {
    val gapColor = MaterialTheme.colorScheme.surfaceVariant
    val recordedColor = MaterialTheme.colorScheme.primary.copy(alpha = if (focused) 0.85f else 0.55f)
    val eventColor = StateColors.Recording
    val foreground = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(TRACK_MAX_HEIGHT),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(TRACK_MAX_HEIGHT)) {
            val bar = BarMetrics(height = size.height * heightFraction, trackHeight = size.height)

            drawUnrecordedGround(bar, gapColor)
            merged.forEach { run ->
                drawRun(run, coverage, bar, if (run.isEvent) eventColor else recordedColor)
            }
            activeRun?.let {
                drawRunBounds(it, coverage, bar, foreground.copy(alpha = if (focused) 0.9f else 0.5f))
            }
            drawPlayhead(coverage.fractionOf(playheadMillis), focused, foreground)
        }
    }
}

/** Vertical placement of the bar within the track, which the focus animation resizes. */
private class BarMetrics(val height: Float, trackHeight: Float) {
    val top = (trackHeight - height) / 2f
    val radius = CornerRadius(height / 2f, height / 2f)
}

/** Full width, so a gap reads as a gap rather than as an absence of drawing. */
private fun DrawScope.drawUnrecordedGround(bar: BarMetrics, color: Color) = drawRoundRect(
    color = color,
    topLeft = Offset(0f, bar.top),
    size = Size(size.width, bar.height),
    cornerRadius = bar.radius,
)

private fun DrawScope.drawRun(
    run: RecordedSegment,
    coverage: DayCoverage,
    bar: BarMetrics,
    color: Color,
) {
    val startX = coverage.fractionOf(run.startMillis) * size.width
    val endX = coverage.fractionOf(run.endMillis) * size.width
    drawRoundRect(
        color = color,
        topLeft = Offset(startX, bar.top),
        // A 20-second event clip is a fraction of a pixel wide at this scale, and would otherwise vanish.
        size = Size((endX - startX).coerceAtLeast(MIN_RUN_WIDTH.toPx()), bar.height),
        cornerRadius = bar.radius,
    )
}

/** Ticks standing proud of the bar at the run's edges, so they read as boundaries rather than as footage. */
private fun DrawScope.drawRunBounds(
    run: RecordedSegment,
    coverage: DayCoverage,
    bar: BarMetrics,
    color: Color,
) {
    val width = MARKER_WIDTH.toPx()
    val overhang = MARKER_OVERHANG.toPx()
    listOf(run.startMillis, run.endMillis).forEach { edge ->
        val x = coverage.fractionOf(edge) * size.width
        drawRoundRect(
            color = color,
            topLeft = Offset((x - width / 2f).coerceIn(0f, size.width - width), bar.top - overhang),
            size = Size(width, bar.height + overhang * 2f),
            cornerRadius = CornerRadius(width / 2f, width / 2f),
        )
    }
}

/** A full-height capsule: a hairline disappears under the chroma subsampling most panels apply. */
private fun DrawScope.drawPlayhead(fraction: Float, focused: Boolean, color: Color) {
    val width = (if (focused) PLAYHEAD_WIDTH_FOCUSED else PLAYHEAD_WIDTH).toPx()
    val x = fraction * size.width
    drawRoundRect(
        color = color,
        topLeft = Offset((x - width / 2f).coerceIn(0f, size.width - width), 0f),
        size = Size(width, size.height),
        cornerRadius = CornerRadius(width / 2f, width / 2f),
    )
}

/**
 * Position, then the stretch it falls in and that stretch's length.
 *
 * A day of continuous recording has no single duration, so reporting the 24-hour axis would be true and
 * useless. The run under the playhead — the one the bar's markers bracket — is what a viewer can act on.
 */
@Composable
private fun TimelineReadout(
    coverage: DayCoverage,
    activeRun: RecordedSegment?,
    playheadMillis: Long,
    focused: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Text(
            text = clockOf(playheadMillis),
            style = TimecodeStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (activeRun != null) {
            Text(
                text = stringResource(
                    R.string.timeline_range,
                    clockOf(activeRun.startMillis),
                    clockOf(activeRun.endMillis),
                ),
                style = TimecodeSmallStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = durationOf(activeRun.durationMillis),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(PillShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = Spacing.S, vertical = 3.dp),
            )
        }

        Box(Modifier.weight(1f))

        val message = when {
            coverage.loading -> R.string.timeline_loading
            coverage.failed -> R.string.timeline_unknown
            activeRun == null -> R.string.timeline_gap
            focused -> R.string.timeline_select_to_play
            else -> null
        }
        if (message != null) {
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.labelMedium,
                color = if (activeRun != null || coverage.loading) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.tertiary
                },
                modifier = Modifier
                    .clip(PillShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = Spacing.S, vertical = 3.dp),
            )
        }
    }
}

/**
 * Moves the playhead one step, skipping any gap it lands in.
 *
 * Stepping inside a recording is fine-positioning, so it advances by [STEP_MINUTES]. Stepping into unrecorded
 * ground is not — the viewer is trying to reach the next recording, and crossing an empty hour five minutes at
 * a time is twelve presses of watching nothing happen. Landing in a gap therefore jumps to the near edge of
 * the next run in that direction, which is what "jumping through recordings" means on a bar this sparse.
 *
 * Clamped to the day rather than rolling into the next one: the day is chosen elsewhere, and a scrubber that
 * silently changed it would be disorienting.
 */
private fun DayCoverage.step(runs: List<RecordedSegment>, from: Long, minutes: Int): Long {
    val target = (from + minutes * 60_000L).coerceIn(
        dayStartMillis,
        dayStartMillis + DayCoverage.DAY_MILLIS - 1,
    )
    if (runs.any { target >= it.startMillis && target < it.endMillis }) return target

    val edge = if (minutes > 0) {
        runs.filter { it.startMillis > target }.minOfOrNull { it.startMillis }
    } else {
        runs.filter { it.endMillis <= target }.maxOfOrNull { it.endMillis - 1 }
    }
    return edge ?: target
}

private fun clockOf(millis: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return String.format(
        Locale.US,
        "%02d:%02d:%02d",
        c.get(Calendar.HOUR_OF_DAY),
        c.get(Calendar.MINUTE),
        c.get(Calendar.SECOND),
    )
}

/** `2h 04m`, or `18m` under an hour. */
private fun durationOf(millis: Long): String {
    val totalMinutes = (millis / 60_000L).coerceAtLeast(0)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) {
        String.format(Locale.US, "%dh %02dm", hours, minutes)
    } else {
        String.format(Locale.US, "%dm", minutes)
    }
}

/** Fine enough to land on a moment, coarse enough to cross an hour in 12 presses. */
private const val STEP_MINUTES = 5

private const val HOURS_PER_LABEL = 6

private val TRACK_MAX_HEIGHT = 28.dp

private val MARKER_WIDTH = 2.dp
private val MARKER_OVERHANG = 3.dp
private val MIN_RUN_WIDTH = 2.dp
private val PLAYHEAD_WIDTH = 2.dp
private val PLAYHEAD_WIDTH_FOCUSED = 3.dp

/**
 * Joins runs of footage that touch, so the bar shows real coverage rather than file boundaries.
 *
 * The recorder writes one file per hour when recording continuously, and those files abut exactly — the gap
 * between them is a bookkeeping artefact, not a gap in the footage. Anything within [JOIN_TOLERANCE_MILLIS] of
 * the previous run is treated as the same stretch.
 *
 * Event clips are kept separate from scheduled ones even when they touch, because they are drawn in a different
 * colour and merging them would erase the distinction.
 */
private fun mergeContiguous(segments: List<RecordedSegment>): List<RecordedSegment> {
    if (segments.isEmpty()) return emptyList()
    val sorted = segments.sortedBy { it.startMillis }
    val out = mutableListOf(sorted.first())
    for (next in sorted.drop(1)) {
        val last = out.last()
        val touches = next.startMillis - last.endMillis <= JOIN_TOLERANCE_MILLIS
        if (touches && next.isEvent == last.isEvent) {
            out[out.lastIndex] = last.copy(endMillis = maxOf(last.endMillis, next.endMillis))
        } else {
            out.add(next)
        }
    }
    return out
}

/** How large a break between files still counts as continuous. One minute absorbs the recorder's file seams. */
private const val JOIN_TOLERANCE_MILLIS = 60_000L
