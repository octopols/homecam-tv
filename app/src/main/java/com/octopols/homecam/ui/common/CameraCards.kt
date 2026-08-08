package com.octopols.homecam.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import com.octopols.homecam.data.CameraStatus
import com.octopols.homecam.data.Snapshot
import com.octopols.homecam.ui.theme.CardShape
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.TileShape
import com.octopols.homecam.ui.theme.tileBorder
import com.octopols.homecam.ui.theme.tileScale
import com.octopols.homecam.ui.theme.cardBorder
import com.octopols.homecam.ui.theme.cardColors
import com.octopols.homecam.ui.theme.cardGlow
import com.octopols.homecam.ui.theme.cardScale

/**
 * Two cards: the standard one for picking a camera on Recordings, and the tile the wall is built from.
 *
 * Standard keeps its text outside the container, so the label stays readable whatever the camera is pointed
 * at. Both are 16:9 — the sensor's own shape, and any other ratio crops away part of what the camera saw.
 */

/** The content-block anatomy. */
data class CardContent(
    val title: String,
    val subtitle: String? = null,
    val description: String? = null,
)

/**
 * Standard card — a thumbnail with its name and zone beneath, all inside one focusable card.
 *
 * The labels are deliberately *inside* the card rather than under it on the page background. Only the
 * focusable element is scrolled into view when it takes focus, so labels sitting outside it were routinely
 * left below the edge of the list — the last row of the recordings grid showed pictures with no names at all.
 * Anything that has to be read when a card is focused has to be part of what focus scrolls to.
 */
@Composable
fun CameraStandardCard(
    content: CardContent,
    snapshot: Snapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = CardDefaults.HorizontalImageAspectRatio,
    status: CameraStatus? = null,
    live: Boolean = false,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = CardDefaults.shape(shape = CardShape),
        colors = cardColors(),
        scale = cardScale(),
        glow = cardGlow(),
        border = cardBorder(),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(aspectRatio)) {
                SnapshotImage(
                    snapshot = snapshot,
                    contentDescription = content.title,
                    modifier = Modifier.fillMaxSize(),
                )
                if (live) {
                    LiveBadge(
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(Spacing.XS),
                    )
                }
                if (status != null) {
                    StatusMarker(
                        status = status,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(Spacing.XS),
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth().padding(Spacing.S)) {
                Text(
                    text = content.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (content.subtitle != null) {
                    Text(
                        text = content.subtitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = LocalContentColor.current.copy(alpha = SUBTITLE_ALPHA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (content.description != null) {
                    Text(
                        text = content.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalContentColor.current.copy(alpha = SUBTITLE_ALPHA),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Legible on the resting fill and on the lighter focused one, which is why it is not a fixed colour. */
private const val SUBTITLE_ALPHA = 0.78f

/**
 * A focusable card whose body is arbitrary content — used for live video tiles on the wall.
 *
 * Takes the tile focus treatment rather than the card one. Tiles are packed edge to edge, so they cannot
 * scale without shoving their neighbours, and their focus ring has to be drawn *on* the edge: the card ring
 * is stroked 4dp outside, and an outset rounded rect keeps the inner radius, so its corners stop following
 * the tile's while the edges still line up.
 */
@Composable
fun LiveTileCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = CardDefaults.shape(shape = TileShape),
        scale = tileScale(),
        glow = cardGlow(),
        border = tileBorder(),
    ) {
        Box(Modifier.fillMaxSize(), content = content)
    }
}
