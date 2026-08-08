package com.octopols.homecam.ui.navigation

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.octopols.homecam.R
import com.octopols.homecam.nav.Destination
import com.octopols.homecam.ui.theme.FocusTokens
import com.octopols.homecam.ui.theme.navItemGlow
import com.octopols.homecam.ui.theme.PillShape
import com.octopols.homecam.ui.theme.Spacing
import com.octopols.homecam.ui.theme.TvLayout
import kotlinx.coroutines.delay

/**
 * Top navigation: a horizontal strip, the way Google TV itself does it.
 *
 * Built from plain focusable items rather than `TabRow`. `Tab` stops being clickable once selected, so Select
 * on the destination you were already on did nothing at all, and a `TabRow` indicator can only span the tabs
 * it owns, which left the gear unable to show focus.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TopNavScaffold(
    active: Destination.TopLevel,
    onSelect: (Destination.TopLevel) -> Unit,
    /**
     * The exact destination on screen, not just its top-level ancestor. Keying on the ancestor meant wall → a
     * camera → Back → wall never re-ran the handoff, leaving nothing focused and the d-pad dead.
     */
    focusKey: Any,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val contentFocus = remember { FocusRequester() }
    val navFocus = remember { FocusRequester() }
    var contentHasFocus by remember { mutableStateOf(false) }
    var enterContent by remember { mutableIntStateOf(0) }

    // Retried, because requesting focus on a screen that is still composing is a silent no-op. A screen with
    // nothing to focus lets the request keep failing, and focus parks in the strip rather than nowhere.
    LaunchedEffect(focusKey, enterContent) {
        repeat(FOCUS_HANDOFF_ATTEMPTS) {
            if (contentHasFocus) return@LaunchedEffect
            delay(FOCUS_HANDOFF_MILLIS)
            runCatching { contentFocus.requestFocus() }
        }
        if (!contentHasFocus) runCatching { navFocus.requestFocus() }
    }

    Column(modifier = modifier.fillMaxSize()) {
        NavStrip(
            active = active,
            navFocus = navFocus,
            onSelect = onSelect,
            onEnterContent = { enterContent++ },
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onFocusChanged { contentHasFocus = it.hasFocus }
                // Leaving the page upwards always lands on the tab you are on. Geometry would pick whichever
                // tab happens to sit above the control you left from, so Up out of Recordings reached Camera
                // wall. Movement inside the page is untouched — this only governs crossing the boundary.
                .focusProperties {
                    exit = { direction ->
                        if (direction == FocusDirection.Up) navFocus else FocusRequester.Default
                    }
                }
                .focusGroup(),
        ) {
            CompositionLocalProvider(
                LocalNavStripFocus provides navFocus,
                LocalContentFocus provides contentFocus,
            ) { content() }
        }
    }
}

/**
 * Where the nav strip is, for content that sits against the top edge.
 *
 * Focus search only considers candidates inside the source's beam, and a screen header's action button is
 * right-aligned while the strip's items start at the left — so nothing sits above that button and Up from it
 * found nothing at all.
 */
val LocalNavStripFocus = compositionLocalOf<FocusRequester?> { null }

/**
 * Where focus lands when a screen opens, and where the strip sends it.
 *
 * The scaffold cannot find a screen's first control by itself: requesting focus on a container neither throws
 * nor moves focus, so every arrival left the d-pad with no owner. A screen names its own entry point instead.
 */
val LocalContentFocus = compositionLocalOf<FocusRequester?> { null }

/** Marks the one control a screen should open on. */
@Composable
fun Modifier.contentEntry(): Modifier {
    val requester = LocalContentFocus.current ?: return this
    return focusRequester(requester)
}

@Composable
private fun NavStrip(
    active: Destination.TopLevel,
    navFocus: FocusRequester,
    onSelect: (Destination.TopLevel) -> Unit,
    onEnterContent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = TvLayout.SafeHorizontal,
                end = TvLayout.SafeHorizontal,
                top = TvLayout.SafeVertical,
                // Room for a focused item's glow, which the content below would otherwise paint over.
                bottom = Spacing.S,
            )
            // Nothing in the strip has a page control directly beneath it — the gear is right-aligned and a
            // screen's first control is not — so Down is handed to the page rather than left to geometry.
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                    onEnterContent()
                    true
                } else {
                    false
                }
            }
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        AppMark()
        Spacer(Modifier.width(Spacing.L))

        Destination.RAIL.forEach { destination ->
            NavItem(
                destination = destination,
                current = destination == active,
                onClick = { if (destination == active) onEnterContent() else onSelect(destination) },
                modifier = if (destination == active) Modifier.focusRequester(navFocus) else Modifier,
            )
        }

        Spacer(Modifier.weight(1f))

        NavItem(
            destination = Destination.Settings,
            current = active == Destination.Settings,
            onClick = {
                if (active == Destination.Settings) onEnterContent() else onSelect(Destination.Settings)
            },
            showLabel = false,
            modifier = if (active == Destination.Settings) Modifier.focusRequester(navFocus) else Modifier,
        )
    }
}

/** Identity, not a control, so it is not a focus stop. */
@Composable
private fun AppMark() {
    Icon(
        painter = painterResource(R.drawable.ic_logo),
        contentDescription = stringResource(R.string.app_name),
        modifier = Modifier.size(LOGO_SIZE),
        tint = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.width(Spacing.S))
    Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun NavItem(
    destination: Destination.TopLevel,
    current: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = PillShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = if (current) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            focusedContainerColor = MaterialTheme.colorScheme.inverseSurface,
            focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            pressedContainerColor = MaterialTheme.colorScheme.inverseSurface,
            pressedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = FocusTokens.ScaleSubtle),
        glow = navItemGlow(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.S, vertical = Spacing.XS),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(destination.iconRes),
                contentDescription = if (showLabel) null else stringResource(destination.titleRes),
                modifier = Modifier.size(ICON_SIZE),
            )
            if (showLabel) {
                Spacer(Modifier.width(Spacing.XS))
                Text(
                    text = stringResource(destination.titleRes),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private val LOGO_SIZE = 26.dp
private val ICON_SIZE = 20.dp

/** A frame's grace between attempts; requesting focus before layout is a silent no-op. */
private const val FOCUS_HANDOFF_MILLIS = 100L

/** Ten attempts covers a second — longer than any screen here takes to compose its first control. */
private const val FOCUS_HANDOFF_ATTEMPTS = 10
