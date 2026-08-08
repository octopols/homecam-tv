package com.octopols.homecam.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.RadioButton
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import com.octopols.homecam.ui.theme.TimecodeSmallStyle
import com.octopols.homecam.ui.theme.listItemColors
import com.octopols.homecam.ui.theme.listItemScale

/**
 * The three list rows in use: a radio choice for the date picker, a switch for camera audio, and a row that
 * opens an editor for anything that has to be typed.
 *
 * Each control passes a null click handler, so the row itself is the only focus target — two focus stops in
 * one row means the viewer has to discover that Right does something different here than everywhere else.
 */

/** One choice from a set. Radio rather than a dropdown — a d-pad has no good way to dismiss a menu. */
@Composable
fun RadioRow(
    headline: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
) {
    ListItem(
        selected = selected,
        onClick = onSelect,
        modifier = modifier.fillMaxWidth(),
        colors = listItemColors(),
        scale = listItemScale(),
        headlineContent = { RowHeadline(headline) },
        supportingContent = supporting?.let { { RowSupporting(it) } },
        trailingContent = { RadioButton(selected = selected, onClick = null) },
    )
}

@Composable
fun SwitchRow(
    headline: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    iconRes: Int? = null,
) {
    ListItem(
        selected = false,
        onClick = { onToggle(!checked) },
        modifier = modifier.fillMaxWidth(),
        colors = listItemColors(),
        scale = listItemScale(),
        headlineContent = { RowHeadline(headline) },
        supportingContent = supporting?.let { { RowSupporting(it) } },
        leadingContent = iconRes?.let { { RowIcon(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    )
}

/**
 * A stored value, shown in place and edited elsewhere.
 *
 * The row holds no editor of its own, which is the entire point: a text field and a stepper both need up and
 * down, and so does the list they sit in, so an editor placed inline can take focus and never give it back.
 */
@Composable
fun ValueRow(
    headline: String,
    value: String,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        selected = false,
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
        colors = listItemColors(),
        scale = listItemScale(),
        headlineContent = { RowHeadline(headline) },
        trailingContent = {
            Text(
                text = value,
                style = TimecodeSmallStyle,
                color = LocalContentColor.current.copy(alpha = SECONDARY_ALPHA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun RowHeadline(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun RowSupporting(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalContentColor.current.copy(alpha = SECONDARY_ALPHA),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun RowIcon(iconRes: Int) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(ListItemDefaults.IconSize),
    )
}

/** The inset a `ListItem` applies internally, so plain content in the same list can match it. */
val ListRowInset = 16.dp

/** Past AA against both the dark resting fill and the near-white focused one. */
private const val SECONDARY_ALPHA = 0.78f
