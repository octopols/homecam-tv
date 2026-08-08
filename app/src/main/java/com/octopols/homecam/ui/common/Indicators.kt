package com.octopols.homecam.ui.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.ui.util.lerp
import com.octopols.homecam.ui.theme.Motion
import com.octopols.homecam.R
import com.octopols.homecam.data.CameraStatus
import com.octopols.homecam.data.Snapshot
import com.octopols.homecam.ui.theme.ChipShape
import com.octopols.homecam.ui.theme.PillShape
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.StateColors

/**
 * Status affordances.
 *
 * One rule governs all of them, from the colour guidance: **never rely on colour alone.** A red dot for
 * "offline" fails a red-blind viewer, and on a TV in "Vivid" picture mode saturation is pushed far enough
 * that amber and red converge for everyone. So every state here pairs its colour with an **icon** and, wherever
 * there is room, a word.
 */

private fun statusColor(status: CameraStatus): Color = when (status) {
    CameraStatus.ONLINE -> StateColors.Online
    CameraStatus.CHECKING -> StateColors.Pending
    CameraStatus.OFFLINE, CameraStatus.UNREACHABLE -> StateColors.Recording
    CameraStatus.DISABLED -> StateColors.Offline
}

/** The icon carries the state independently of the colour. */
private fun statusIcon(status: CameraStatus): Int = when (status) {
    CameraStatus.ONLINE -> R.drawable.ic_check_circle
    CameraStatus.CHECKING -> R.drawable.ic_hourglass
    CameraStatus.OFFLINE -> R.drawable.ic_error
    CameraStatus.UNREACHABLE -> R.drawable.ic_wifi_off
    CameraStatus.DISABLED -> R.drawable.ic_visibility_off
}

@Composable
private fun statusLabel(status: CameraStatus): String = stringResource(
    when (status) {
        CameraStatus.ONLINE -> R.string.status_online
        CameraStatus.CHECKING -> R.string.status_checking
        CameraStatus.OFFLINE -> R.string.status_offline
        CameraStatus.UNREACHABLE -> R.string.status_unreachable
        CameraStatus.DISABLED -> R.string.status_disabled
    },
)

/**
 * A compact status marker for a tile corner, where there is no room for a word.
 *
 * An icon rather than a bare dot, so the state survives without colour vision. Sits on its own dark disc
 * because it lands on live video whose brightness is unpredictable.
 */
@Composable
fun StatusMarker(status: CameraStatus, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(statusIcon(status)),
            contentDescription = statusLabel(status),
            modifier = Modifier.size(16.dp),
            tint = statusColor(status),
        )
    }
}

/** Icon plus word. The default way to show camera state anywhere with room for text. */
@Composable
fun StatusChip(status: CameraStatus, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(ChipShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = Spacing.S, vertical = Spacing.XXS + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        Icon(
            painter = painterResource(statusIcon(status)),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = statusColor(status),
        )
        Text(
            text = statusLabel(status),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * "Live" pill.
 *
 * Worth the pixels because live and recorded footage are indistinguishable in a still frame, and confusing
 * them is the most consequential mistake this app could invite — deciding nobody is at the door based on a
 * clip from an hour ago.
 */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f))
            .padding(horizontal = Spacing.XS + 2.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XXS + 2.dp),
    ) {
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(StateColors.Online),
        )
        Text(
            text = stringResource(R.string.badge_live),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** "Recorded" counterpart to [LiveBadge]. */
@Composable
fun RecordedBadge(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f))
            .padding(horizontal = Spacing.XS + 2.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XXS + 2.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_recordings),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Stream-quality marker.
 *
 * Shows the actual resolution rather than a bare "HD"/"SD", because the useful question is not which label
 * the stream carries but why one tile looks softer than its neighbours. `704x576` answers that; `SD` invites
 * the viewer to assume the app is broken.
 */
@Composable
fun QualityBadge(
    mainStream: Boolean,
    modifier: Modifier = Modifier,
    resolution: String? = null,
) {
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f))
            .padding(horizontal = Spacing.XS + 2.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XXS + 2.dp),
    ) {
        Icon(
            painter = painterResource(
                if (mainStream) R.drawable.ic_quality_hd else R.drawable.ic_quality_sd,
            ),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (resolution != null) {
            Text(
                text = resolution,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Busy state — a gentle pulse, the way the study specifies its thinking state.
 *
 * Hand-drawn because `tv-material` ships no progress indicator, and pulling in mobile `material3` for one
 * would drag a second, differently-styled component library into the app.
 *
 * A pulse rather than a spinner. A rotating arc reports elapsed time; a breath reports that the app is
 * working and nothing more, which is the honest signal when the wait is a camera answering the network and
 * its length is unknown. The faint outer ring keeps it legible at the dimmest point of the breath.
 */
@Composable
fun BusyIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val transition = rememberInfiniteTransition(label = "busy")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = Motion.Pulse, easing = Motion.Gentle),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "busy-pulse",
    )

    Canvas(modifier = modifier.size(size)) {
        val stroke = (size.toPx() * 0.09f).coerceAtLeast(2f)
        val outer = (size.toPx() - stroke) / 2f

        drawCircle(
            color = color.copy(alpha = TRACK_ALPHA),
            radius = outer,
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = color.copy(alpha = lerp(PULSE_MIN_ALPHA, 1f, pulse)),
            radius = lerp(outer * PULSE_MIN_SCALE, outer, pulse),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

private const val TRACK_ALPHA = 0.18f
private const val PULSE_MIN_ALPHA = 0.4f
private const val PULSE_MIN_SCALE = 0.55f

/**
 * An empty or failed state.
 *
 * Every one says what to do next, not only what went wrong. "No cameras" leaves a viewer holding a remote
 * with no idea what to press; "No cameras — turn one on in Settings" does not.
 */
@Composable
fun StatusMessage(
    iconRes: Int,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Column(
        modifier = modifier.padding(Spacing.L),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = tint,
            )
        }
        Spacer(Modifier.height(Spacing.XXS))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Renders a still frame, or the right placeholder when there is not one.
 *
 * The placeholders matter as much as the image: an empty grey rectangle tells the viewer nothing, while
 * "No image" tells them the camera is not answering — which is exactly what a security app exists to surface.
 */
@Composable
fun SnapshotImage(
    snapshot: Snapshot,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when (snapshot) {
            is Snapshot.Frame -> Image(
                bitmap = snapshot.bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
            )

            Snapshot.Loading -> BusyIndicator(size = 30.dp)

            Snapshot.Unavailable -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_camera_off),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceDim(),
                )
                Text(
                    text = stringResource(R.string.snapshot_unavailable),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceDim(),
                )
            }
        }
    }
}

/**
 * The dim foreground colour.
 *
 * An extension rather than a scheme role because M3 has no slot for it, and the alternative — reaching for
 * the raw palette constant at each call site — is how a palette stops being a single source of truth.
 */
@Composable
private fun androidx.tv.material3.ColorScheme.onSurfaceDim(): Color =
    onSurfaceVariant.copy(alpha = 0.7f)

/** Fixed-width spacer. */
@Composable
fun HGap(width: Dp = Spacing.S) = Spacer(Modifier.width(width))
