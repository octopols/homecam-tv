package com.octopols.homecam.ui.settings

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.graphics.Color
import com.octopols.homecam.LocalAppContainer
import com.octopols.homecam.R
import com.octopols.homecam.data.AppSettings
import com.octopols.homecam.data.CameraZone
import com.octopols.homecam.data.SettingsStore
import com.octopols.homecam.data.StreamPreference
import com.octopols.homecam.data.WallLayout
import com.octopols.homecam.ui.AppUiState
import com.octopols.homecam.ui.CameraView
import com.octopols.homecam.ui.common.BusyIndicator
import com.octopols.homecam.ui.common.ListRowInset
import com.octopols.homecam.ui.settings.Chip
import com.octopols.homecam.ui.common.SecondaryButton
import com.octopols.homecam.ui.settings.SegmentedRow
import com.octopols.homecam.ui.common.SnapshotImage
import com.octopols.homecam.ui.common.SwitchRow
import com.octopols.homecam.ui.common.ValueRow
import com.octopols.homecam.ui.common.ScreenHeader
import com.octopols.homecam.ui.theme.CardInsetThumbnailShape
import com.octopols.homecam.ui.theme.CardShape
import com.octopols.homecam.ui.theme.FocusTokens
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.TimecodeSmallStyle
import com.octopols.homecam.ui.theme.TvLayout

/**
 * Settings: four cards, each one decision or one list.
 *
 * The previous version was nineteen full-width rows — three for the wall layout, four for the buffer, four
 * names, four zones — which is a scrolling form, not a TV screen. Short mutually exclusive choices are chips
 * now, so each reads as one decision on one line, and the whole screen is roughly a third the height.
 *
 * Camera names are not editable here. They come from the recorder, which is where they are also burned into
 * the video overlay — a second set stored on the TV could only ever disagree with what is on screen.
 */
@Composable
fun SettingsScreen(
    state: AppUiState,
    store: SettingsStore,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val settings = state.settings
    val recorder by container.recorder.info.collectAsStateWithLifecycle()
    val scanning by container.recorder.isScanning.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = TvLayout.SafeHorizontal,
                end = TvLayout.SafeHorizontal,
                top = Spacing.M,
                bottom = TvLayout.SafeVertical,
            )
            .focusGroup(),
        contentPadding = PaddingValues(bottom = Spacing.ListBottom),
        verticalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        item(key = "header") {
            ScreenHeader(
                title = stringResource(R.string.destination_settings),
                supporting = stringResource(R.string.settings_supporting),
                modifier = Modifier.padding(bottom = Spacing.XS),
            )
        }

        item(key = "wall") {
            SettingsCard {
                SegmentedRow(
                    label = stringResource(R.string.settings_wall_header),
                    supporting = pluralStringResource(
                        R.plurals.settings_wall_capacity,
                        settings.wallLayout.capacity,
                        settings.wallLayout.capacity,
                    ),
                    options = WallLayout.entries,
                    selected = settings.wallLayout,
                    optionLabel = { it.label },
                    onSelect = { store.setWallLayout(it) },
                    entryPoint = true,
                )
            }
        }

        item(key = "playback") {
            SettingsCard {
                SegmentedRow(
                    label = stringResource(R.string.settings_stream_header),
                    supporting = bufferDescription(settings.networkCachingMs),
                    options = AppSettings.CACHING_CHOICES,
                    selected = settings.networkCachingMs,
                    optionLabel = { stringResource(R.string.settings_buffer_value, it) },
                    onSelect = { store.setNetworkCaching(it) },
                )
                SwitchRow(
                    headline = stringResource(R.string.settings_audio_headline),
                    supporting = stringResource(R.string.settings_audio_supporting),
                    checked = settings.audioEnabled,
                    onToggle = { store.setAudioEnabled(it) },
                    iconRes = R.drawable.ic_volume_on,
                )
            }
        }

        item(key = "cameras-header") {
            SectionHeading(
                text = stringResource(R.string.settings_cameras_header),
                supporting = stringResource(R.string.settings_cameras_supporting),
            )
        }

        items(state.cameras, key = { "camera-${it.channel}" }) { camera ->
            CameraSettingsCard(
                camera = camera,
                onSelectZone = { store.setCameraZone(camera.channel, it) },
                onSelectStream = { store.setStreamPreference(camera.channel, it) },
                onToggleEnabled = { store.setCameraEnabled(camera.channel, it) },
            )
        }

        item(key = "about-header") {
            SectionHeading(
                text = stringResource(R.string.settings_about_header),
                supporting = stringResource(R.string.settings_about_supporting),
            )
        }

        item(key = "about") { AboutCard() }

        item(key = "recorder") {
            RecorderCard(
                host = settings.host,
                user = settings.user,
                password = settings.password,
                rtspPort = settings.rtspPort,
                httpPort = settings.httpPort,
                model = recorder?.model,
                channelCount = recorder?.channelCount ?: settings.cameras.size,
                maxChannels = recorder?.maxChannels,
                scanning = scanning,
                onHostChange = {
                    store.setHost(it)
                    container.onConnectionChanged()
                },
                onCredentialsChange = { u, pw ->
                    store.setCredentials(u, pw)
                    container.onConnectionChanged()
                },
                onPortsChange = { rtsp, http ->
                    store.setPorts(rtsp, http)
                    container.onConnectionChanged()
                },
                onScan = { container.recorder.refresh() },
            )
        }
    }
}

@Composable
private fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        tonalElevation = FocusTokens.Elevation1,
    ) {
        Column(
            modifier = Modifier.padding(vertical = Spacing.XS),
            content = content,
        )
    }
}

@Composable
private fun SectionHeading(text: String, supporting: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(start = Spacing.XS, top = Spacing.XS)) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = supporting,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One camera: what the recorder calls it, where it is, and whether it is in use.
 *
 * The thumbnail is the fastest way to tell which camera a row means — far faster than reading a name that
 * was chosen by whoever set the recorder up.
 */
@Composable
private fun CameraSettingsCard(
    camera: CameraView,
    onSelectZone: (CameraZone) -> Unit,
    onSelectStream: (StreamPreference) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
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
                    .width(THUMBNAIL_WIDTH)
                    .aspectRatio(16f / 9f)
                    .clip(CardInsetThumbnailShape),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
            ) {
                Text(
                    text = camera.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = camera.gridResolutionLabel?.let {
                        stringResource(R.string.settings_camera_detail, camera.channel, it)
                    } ?: stringResource(R.string.settings_name_channel, camera.channel),
                    style = TimecodeSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ChipRow(label = stringResource(R.string.settings_zone_label)) {
                    CameraZone.entries.forEach { zone ->
                        Chip(
                            text = zone.label,
                            selected = zone == camera.camera.zone,
                            onClick = { onSelectZone(zone) },
                        )
                    }
                    Chip(
                        text = stringResource(
                            if (camera.camera.enabled) R.string.settings_camera_in_use
                            else R.string.settings_camera_off,
                        ),
                        selected = camera.camera.enabled,
                        onClick = { onToggleEnabled(!camera.camera.enabled) },
                    )
                }

                ChipRow(label = stringResource(R.string.settings_stream_label)) {
                    StreamPreference.entries.forEach { preference ->
                        Chip(
                            text = stringResource(preference.labelRes()),
                            selected = preference == camera.camera.streamPreference,
                            onClick = { onSelectStream(preference) },
                        )
                    }
                }

                if (camera.camera.streamPreference == StreamPreference.AUTO &&
                    camera.subStreamHasNoVideo
                ) {
                    Text(
                        text = stringResource(R.string.settings_stream_auto_no_video),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}

/**
 * What the app is talking to, and the one action that changes the camera list.
 *
 * Scanning is explicit rather than automatic-on-every-visit: it rewrites the channel list, and a settings
 * screen that silently reorganises itself while being read is disconcerting. It also runs at startup, so the
 * button is for the case where a camera was added to the recorder while the app was open.
 */
@Composable
private fun RecorderCard(
    host: String,
    user: String,
    model: String?,
    channelCount: Int,
    maxChannels: Int?,
    password: String,
    rtspPort: Int,
    httpPort: Int,
    scanning: Boolean,
    onHostChange: (String) -> Unit,
    onCredentialsChange: (String, String) -> Unit,
    onPortsChange: (Int, Int) -> Unit,
    onScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf<RecorderField?>(null) }

    val stored: (RecorderField) -> String = { field ->
        when (field) {
            RecorderField.Host -> host
            RecorderField.User -> user
            RecorderField.Password -> password
            RecorderField.RtspPort -> rtspPort.toString()
            RecorderField.HttpPort -> httpPort.toString()
        }
    }

    val store: (RecorderField, String) -> Unit = { field, entry ->
        when (field) {
            RecorderField.Host -> onHostChange(entry.trim())
            RecorderField.User -> onCredentialsChange(entry.trim(), password)
            RecorderField.Password -> onCredentialsChange(user, entry)
            RecorderField.RtspPort -> entry.toPort()?.let { onPortsChange(it, httpPort) }
            RecorderField.HttpPort -> entry.toPort()?.let { onPortsChange(rtspPort, it) }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        tonalElevation = FocusTokens.Elevation1,
    ) {
        Column(
            modifier = Modifier.padding(vertical = Spacing.M),
            verticalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            Text(
                text = model ?: stringResource(R.string.settings_recorder_unknown),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = ListRowInset),
            )
            val unset = stringResource(R.string.settings_value_unset)
            RecorderField.entries.forEach { field ->
                ValueRow(
                    headline = stringResource(field.labelRes),
                    value = field.display(stored(field)).ifBlank { unset },
                    onEdit = { editing = field },
                )
            }

            Text(
                text = if (maxChannels == null) {
                    stringResource(R.string.settings_channels_found, channelCount)
                } else {
                    stringResource(R.string.settings_channels_of_max, channelCount, maxChannels)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ListRowInset),
            )

            Row(
                modifier = Modifier.padding(horizontal = ListRowInset),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                SecondaryButton(
                    text = stringResource(R.string.settings_scan),
                    iconRes = R.drawable.ic_refresh,
                    onClick = onScan,
                    enabled = !scanning,
                )
                if (scanning) BusyIndicator(size = SPINNER_SIZE)
            }
        }
    }

    editing?.let { field ->
        ValueDialog(
            title = stringResource(field.labelRes),
            initial = stored(field),
            kind = field.kind,
            isValid = field::accepts,
            onConfirm = {
                store(field, it)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

/**
 * What the app needs to reach the recorder, and how each part is entered.
 *
 * A password is shown as its length alone. A TV is a communal screen, and one legible from the sofa is one
 * everyone in the room now knows — but the length is enough to tell "set" from "not set" at a glance.
 */
private enum class RecorderField(val labelRes: Int, val kind: ValueKind = ValueKind.Text) {
    Host(R.string.settings_address_label, ValueKind.Address),
    User(R.string.settings_user_label),
    Password(R.string.settings_password_label),
    RtspPort(R.string.settings_rtsp_port, ValueKind.Number),
    HttpPort(R.string.settings_http_port, ValueKind.Number),
    ;

    fun display(value: String): String =
        if (this == Password) MASK.repeat(value.length.coerceAtMost(MAX_MASK)) else value

    /** A recorder with no password is a valid, if unwise, configuration. Everything else must be present. */
    fun accepts(entry: String): Boolean = when (this) {
        Password -> true
        Host -> isAddress(entry)
        RtspPort, HttpPort -> entry.toPort() != null
        else -> entry.isNotBlank()
    }
}

private const val MASK = "•"
private const val MAX_MASK = 12

/**
 * Who made this, and how to say thank you.
 *
 * The addresses are shown rather than opened. A remote cannot follow a link and a TV may have no browser at
 * all, so they are set in the mono face — short enough to read across a room and type into a phone.
 *
 * Focusable, though selecting it does nothing: it is the last thing on the page, and a list that only scrolls
 * as focus moves through it cannot reach anything past its final control.
 */
@Composable
private fun AboutCard(modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (focused) FocusTokens.OutlineWidthThin else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = CardShape,
            )
            .focusable(interactionSource = interaction),
        shape = CardShape,
        tonalElevation = FocusTokens.Elevation1,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.L),
            verticalArrangement = Arrangement.spacedBy(Spacing.XS),
        ) {
            Text(
                text = stringResource(R.string.settings_made_by),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.settings_author),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = Spacing.S),
            )
            AddressLine(
                label = stringResource(R.string.settings_source_label),
                address = stringResource(R.string.settings_source_url),
            )
            AddressLine(
                label = stringResource(R.string.settings_support_label),
                address = stringResource(R.string.settings_support_url),
            )
        }
    }
}

@Composable
private fun AddressLine(label: String, address: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(LABEL_WIDTH),
        )
        Text(
            text = address,
            style = TimecodeSmallStyle,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private val THUMBNAIL_WIDTH = 132.dp
private val SPINNER_SIZE = 22.dp

/** Describes the selected buffer, so the explanation costs one line rather than one row per option. */
@Composable
private fun bufferDescription(millis: Int): String = stringResource(
    when {
        millis <= 150 -> R.string.settings_buffer_lowest
        millis <= 300 -> R.string.settings_buffer_low
        millis <= 600 -> R.string.settings_buffer_medium
        else -> R.string.settings_buffer_high
    },
)

/** Null outside the valid TCP range, so a half-typed value cannot break the connection. */
private fun String.toPort(): Int? = trim().toIntOrNull()?.takeIf { it in 1..MAX_PORT }

private const val MAX_PORT = 65535

/** A labelled row of chips inside a card, so zone and stream read as two separate decisions. */
@Composable
private fun ChipRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.padding(top = Spacing.XXS).focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(LABEL_WIDTH),
        )
        content()
    }
}

@Composable
private fun StreamPreference.labelRes(): Int = when (this) {
    StreamPreference.AUTO -> R.string.settings_stream_auto
    StreamPreference.MAIN -> R.string.settings_stream_main
    StreamPreference.SUB -> R.string.settings_stream_sub
}

private val LABEL_WIDTH = 64.dp
