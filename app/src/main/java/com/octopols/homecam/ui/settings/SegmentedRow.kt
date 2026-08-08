package com.octopols.homecam.ui.settings

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.octopols.homecam.ui.theme.FocusTokens
import com.octopols.homecam.ui.theme.PillShape
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.common.ListRowInset
import com.octopols.homecam.ui.navigation.contentEntry

/**
 * A labelled row of chips, one of which is selected.
 *
 * Replaces a stack of radio rows for short, mutually exclusive choices. Four buffer values as radio rows is
 * four full-width focus stops and most of a screen; as chips it is one line the eye reads as a single
 * decision, and left/right moves within it while up/down moves between settings — the axis convention the
 * viewer already knows from every other TV app.
 *
 */
@Composable
fun <T> SegmentedRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    /** Marks this row's first option as the control the screen opens on. */
    entryPoint: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ListRowInset, vertical = Spacing.S),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (supporting != null) {
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
        ) {
            options.forEachIndexed { index, option ->
                Chip(
                    text = optionLabel(option),
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    modifier = if (entryPoint && index == 0) Modifier.contentEntry() else Modifier,
                )
            }
        }
    }
}

/** One option in a segmented group. Focus inverts; selection is the primary container. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = PillShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            focusedContainerColor = MaterialTheme.colorScheme.inverseSurface,
            focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            pressedContainerColor = MaterialTheme.colorScheme.inverseSurface,
            pressedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = FocusTokens.ScaleSubtle),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = Spacing.M, vertical = Spacing.XS + 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
