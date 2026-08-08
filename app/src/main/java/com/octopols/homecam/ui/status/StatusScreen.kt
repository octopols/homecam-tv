package com.octopols.homecam.ui.status

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.octopols.homecam.R
import com.octopols.homecam.ui.navigation.contentEntry
import com.octopols.homecam.ui.AppUiState
import com.octopols.homecam.ui.CameraView
import com.octopols.homecam.ui.common.SecondaryButton
import com.octopols.homecam.ui.common.SnapshotImage
import com.octopols.homecam.ui.common.StatusChip
import com.octopols.homecam.ui.common.ScreenHeader
import com.octopols.homecam.ui.theme.CardInsetThumbnailShape
import com.octopols.homecam.ui.theme.CardShape
import com.octopols.homecam.ui.theme.FocusTokens
import com.octopols.homecam.ui.theme.SheetShape
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.StateColors
import com.octopols.homecam.ui.theme.Surface3
import com.octopols.homecam.ui.theme.TimecodeSmallStyle
import com.octopols.homecam.ui.theme.TvLayout
import java.util.Calendar
import java.util.Locale

/**
 * System health.
 *
 * **Why this screen exists.** The failure that actually costs you is the silent one: a camera unplugged three
 * weeks ago, or a channel the recorder quietly stopped writing. It looks exactly like a working camera until
 * the day you need the footage and there is none. The recorder can push alerts to a phone, but nobody checks
 * a phone for something that *is not* happening — whereas the TV is already on the wall, so surfacing it here
 * costs the viewer nothing but a glance.
 *
 * **Redesigned around one question.** The previous version was a flat list that opened on section headers and
 * stopped mid-thought at the bottom, so it read as a debug dump. It now answers "is my system fine?" in the
 * first two seconds — one verdict card at the top, in plain language — and only then offers the per-camera
 * detail behind it. Everything below the verdict is elaboration for someone who wants it.
 *
 * The list closes with real trailing space ([Spacing.ListBottom]). A list that ends flush against the safe
 * area reads as content cut off rather than content finished, which is exactly what "ends abruptly" was
 * describing.
 */
@Composable
fun StatusScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onOpenCamera: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                start = TvLayout.SafeHorizontal,
                end = TvLayout.SafeHorizontal,
                top = Spacing.M,
                bottom = TvLayout.SafeVertical,
            ),
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusGroup(),
            contentPadding = PaddingValues(bottom = Spacing.ListBottom),
            verticalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            // The header scrolls with the content rather than sitting above it.
            //
            // As a fixed sibling it created two problems the viewer felt: a focused card scrolling upward
            // disappeared behind it, and its "Check now" button sat outside the list's focus order so moving up
            // from the first card sometimes went there and sometimes did not. Inside the list, focus runs
            // straight down the page and nothing can hide behind anything.
            item(key = "header") {
                ScreenHeader(
                    title = stringResource(R.string.destination_status),
                    supporting = lastCheckedLabel(state),
                    modifier = Modifier.padding(bottom = Spacing.S),
                    trailing = {
                        SecondaryButton(
                            text = stringResource(R.string.status_refresh),
                            iconRes = R.drawable.ic_refresh,
                            onClick = onRefresh,
                            modifier = Modifier.contentEntry(),
                        )
                    },
                )
            }

            item(key = "verdict") { SystemVerdictCard(state) }

            item(key = "summary") { SummaryRow(state) }

            item(key = "cameras-header") {
                SectionLabel(
                    text = stringResource(R.string.status_cameras_header),
                    iconRes = R.drawable.ic_live,
                )
            }

            items(state.cameras, key = { it.channel }) { camera ->
                CameraStatusCard(
                    camera = camera,
                    onClick = { onOpenCamera(camera.channel) },
                )
            }

            item(key = "notes-header") {
                SectionLabel(
                    text = stringResource(R.string.status_notes_header),
                    iconRes = R.drawable.ic_info,
                )
            }

            item(key = "notes") { NotesCard() }
        }
    }
}

/**
 * The verdict.
 *
 * Colour, icon and sentence all say the same thing, so the answer survives a colour-blind viewer and a
 * badly-calibrated panel. The headline is a *judgement* ("Everything is recording") rather than a statistic
 * ("4/4 online"), because a statistic still requires the viewer to know what a good number looks like.
 *
 * The recorder being unreachable is reported as its own distinct state rather than as four dead cameras — a
 * router reboot and a dead camera need completely different responses, and a flat list of red rows cannot
 * tell you which you have.
 */
@Composable
private fun SystemVerdictCard(state: AppUiState, modifier: Modifier = Modifier) {
    val reachable = state.health.nvrReachable
    val offline = state.offlineCount
    val total = state.cameras.size

    val (iconRes, tint, titleRes) = when {
        !reachable -> Triple(R.drawable.ic_wifi_off, MaterialTheme.colorScheme.error, R.string.status_verdict_unreachable)
        offline > 0 -> Triple(R.drawable.ic_warning, MaterialTheme.colorScheme.tertiary, R.string.status_verdict_partial)
        total == 0 -> Triple(R.drawable.ic_camera_off, MaterialTheme.colorScheme.onSurfaceVariant, R.string.status_verdict_none)
        else -> Triple(R.drawable.ic_check_circle, StateColors.Online, R.string.status_verdict_ok)
    }

    val detail = when {
        !reachable -> stringResource(R.string.status_verdict_unreachable_detail, state.settings.host)
        offline > 0 -> stringResource(R.string.status_verdict_partial_detail, offline, total)
        total == 0 -> stringResource(R.string.status_verdict_none_detail)
        else -> stringResource(R.string.status_verdict_ok_detail, total)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SheetShape,
        tonalElevation = FocusTokens.Elevation2,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.L),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.L),
        ) {
            // Not a nested-corner case: this badge floats mid-card and shares no corner with it, so it keeps
            // its own radius rather than being reduced by the card's padding.
            Box(
                Modifier
                    .size(72.dp)
                    .clip(SheetShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                    tint = tint,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Three figures under the verdict, answering "fine in what respect?" once the card has answered "is it fine?".
 *
 * Not focusable — they lead nowhere the camera cards below do not, so a focus stop would only be a keypress
 * on the way past.
 */
@Composable
private fun SummaryRow(state: AppUiState, modifier: Modifier = Modifier) {
    val total = state.cameras.size
    val online = state.onlineCount
    val usingMain = state.cameras.count { it.gridUsesMainStream }
    val allOnline = total > 0 && online == total

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        SummaryTile(
            modifier = Modifier.weight(1f),
            value = "$online/$total",
            label = stringResource(R.string.status_summary_responding),
            tint = if (allOnline) StateColors.Online else MaterialTheme.colorScheme.tertiary,
        )
        SummaryTile(
            modifier = Modifier.weight(1f),
            value = if (state.health.nvrReachable) {
                stringResource(R.string.status_summary_recorder_up)
            } else {
                stringResource(R.string.status_summary_recorder_down)
            },
            label = stringResource(R.string.status_summary_recorder),
            tint = if (state.health.nvrReachable) StateColors.Online else MaterialTheme.colorScheme.error,
        )
        SummaryTile(
            modifier = Modifier.weight(1f),
            value = "$usingMain",
            label = stringResource(R.string.status_summary_main_stream),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The figure outsizes its label so it is legible before the label is read, rather than reading as a table. */
@Composable
private fun SummaryTile(
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CardShape,
        tonalElevation = FocusTokens.Elevation1,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.M, vertical = Spacing.S),
            verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

/**
 * One camera, as a card rather than a list row.
 *
 * A card because each entry carries a thumbnail, and a thumbnail inside a borderless list row has no edge to
 * sit against. The 16:9 preview is deliberately generous: on a status screen the fastest way to tell whether
 * a camera is fine is to look at what it can see, which no amount of text replaces.
 */
@Composable
private fun CameraStatusCard(
    camera: CameraView,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The clickable Surface overload takes state-aware shape and colour objects rather than plain values,
    // because it has to describe focused and pressed as well as resting. Focus brightens the container one
    // step instead of inverting it: these cards contain a photographic thumbnail, and inverting the card
    // around a photo looks like a rendering fault rather than a focus state.
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = CardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = Surface3,
            focusedContentColor = MaterialTheme.colorScheme.onSurface,
            pressedContainerColor = Surface3,
            pressedContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = FocusTokens.ScaleSubtle),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(
                    FocusTokens.OutlineWidth,
                    MaterialTheme.colorScheme.primary,
                ),
                shape = CardShape,
            ),
        ),
        // Matches the glow every other card in the app lifts with, so elevation reads as animated here too
        // rather than as a static step the rest of the app does not share.
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = MaterialTheme.colorScheme.primary,
                elevation = FocusTokens.GlowFocused,
            ),
        ),
        tonalElevation = FocusTokens.Elevation1,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.S),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            SnapshotImage(
                snapshot = camera.snapshot,
                contentDescription = camera.name,
                modifier = Modifier
                    .width(168.dp)
                    .aspectRatio(16f / 9f)
                    // Inset 12dp inside a 16dp card, so 4dp. See `nestedRadius`.
                    .clip(CardInsetThumbnailShape),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
            ) {
                Text(
                    text = camera.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.status_channel_zone,
                        camera.channel,
                        camera.zoneLabel,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // The stream actually in use. This is where the app explains why one camera looks softer than
                // the others instead of leaving the viewer to assume something is broken.
                camera.gridResolutionLabel?.let { resolution ->
                    Text(
                        text = stringResource(
                            if (camera.gridUsesMainStream) {
                                R.string.status_stream_main
                            } else {
                                R.string.status_stream_sub
                            },
                            resolution,
                        ),
                        style = TimecodeSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            StatusChip(status = camera.status)
        }
    }
}

/** A section label. Not a card and not focusable, so it never becomes a dead focus stop. */
@Composable
private fun SectionLabel(
    text: String,
    iconRes: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(top = Spacing.S),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * The two things worth knowing that are not about any single camera.
 *
 * Focusable, even though selecting it does nothing. A list on a TV only scrolls as focus moves through it, so
 * read-only content sitting past the last focusable item is content nobody can ever reach — this card sat
 * below the last camera and could not be scrolled into view at all. Taking focus is what makes it readable,
 * and the outline is there so the stop does not look like a dead end.
 */
@Composable
private fun NotesCard(modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (focused) FocusTokens.OutlineWidthThin else 0.dp,
                color = if (focused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                shape = CardShape,
            )
            .focusable(interactionSource = interaction),
        shape = CardShape,
        tonalElevation = FocusTokens.Elevation1,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.L),
            verticalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            NoteLine(
                iconRes = R.drawable.ic_check_circle,
                text = stringResource(R.string.status_note_probe),
            )
            NoteLine(
                iconRes = R.drawable.ic_storage,
                text = stringResource(R.string.status_note_single_disk),
            )
        }
    }
}

@Composable
private fun NoteLine(iconRes: Int, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * "Checked 14:32", or a placeholder.
 *
 * The timestamp is here rather than left implicit because a health screen with no idea *when* it was last
 * right is worse than none: stale green is exactly the reassurance you do not want.
 */
@Composable
private fun lastCheckedLabel(state: AppUiState): String {
    val millis = state.health.lastCheckedMillis
    if (millis == 0L) return stringResource(R.string.status_never_checked)

    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    val time = String.format(
        Locale.US,
        "%02d:%02d",
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
    )
    return stringResource(R.string.status_last_checked, time)
}
