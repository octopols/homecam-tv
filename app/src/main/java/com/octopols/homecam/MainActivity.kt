package com.octopols.homecam

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.activity.compose.setContent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.tv.material3.MaterialTheme
import com.octopols.homecam.nav.Destination
import com.octopols.homecam.nav.Navigator
import com.octopols.homecam.nav.rememberNavigator
import com.octopols.homecam.ui.AppUiState
import com.octopols.homecam.ui.navigation.TopNavScaffold
import com.octopols.homecam.ui.rememberAppUiState
import com.octopols.homecam.ui.wall.WallScreen
import com.octopols.homecam.ui.playback.PlaybackScreen
import com.octopols.homecam.ui.player.PlayerScreen
import com.octopols.homecam.ui.recordings.RecordingsScreen
import com.octopols.homecam.ui.settings.SettingsScreen
import com.octopols.homecam.ui.status.StatusScreen
import com.octopols.homecam.ui.theme.HomeCamTheme
import com.octopols.homecam.ui.theme.Motion

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // A camera wall is meant to be left up. Without this the TV dims and sleeps mid-watch, which for a
        // security display defeats the point of having it on the wall.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val container = (application as HomeCamApp).container

        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                HomeCamTheme {
                    AppRoot(container = container, onExit = { finish() })
                }
            }
        }
    }
}

/**
 * The app shell: nav strip and back stack.
 *
 * The navigation rules live here rather than in the screens, because each is a statement about the app as a
 * whole. Home is the wall and cannot be popped; Back either pops or exits, never asks; and nothing draws its
 * own back button.
 */
@Composable
private fun AppRoot(container: AppContainer, onExit: () -> Unit) {
    val navigator = rememberNavigator()
    val state = rememberAppUiState(container)

    BackHandler(enabled = true) {
        if (!navigator.back()) onExit()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val current = navigator.current

        // Full-bleed video sits outside the nav strip: a persistent strip beside a fullscreen camera wastes
        // the top of the frame and breaks the "fill the screen" rule for immersive content.
        if (current.isFullBleed()) {
            FullBleedDestination(destination = current, state = state, navigator = navigator)
        } else {
            TopNavScaffold(
                active = navigator.activeTopLevel(),
                onSelect = { navigator.navigateTo(it) },
                // The exact destination, so returning from a detail screen re-seats focus.
                focusKey = current,
            ) {
                Crossfade(
                    targetState = current,
                    animationSpec = Motion.medium(),
                    label = "destination",
                ) { destination ->
                    // The outgoing screen is still composed while it fades. Deactivating it keeps the
                    // scaffold's focus handoff from landing on a subtree that is about to disappear,
                    // which would leave nothing focused and the d-pad dead.
                    Box(Modifier.focusProperties { canFocus = destination == current }) {
                        NavDestination(
                            destination = destination,
                            state = state,
                            container = container,
                            navigator = navigator,
                        )
                    }
                }
            }
        }
    }
}

/** Screens that own the whole panel, nav strip included. */
private fun Destination.isFullBleed(): Boolean = when (this) {
    is Destination.Player, is Destination.Playback, Destination.WallFullscreen -> true
    else -> false
}

@Composable
private fun FullBleedDestination(
    destination: Destination,
    state: AppUiState,
    navigator: Navigator,
) {
    when (destination) {
        is Destination.Player -> PlayerScreen(
            state = state,
            channel = destination.channel,
            onSelectChannel = { navigator.replace(Destination.Player(it)) },
        )

        is Destination.Playback -> PlaybackScreen(
            state = state,
            channel = destination.channel,
            startAtMillis = destination.atMillis,
            onSelectChannel = { next, atMillis ->
                navigator.replace(Destination.Playback(next, atMillis))
            },
        )

        Destination.WallFullscreen -> WallScreen(
            state = state,
            onOpenCamera = { navigator.navigateTo(Destination.Player(it)) },
            fullscreen = true,
        )

        else -> Unit
    }
}

@Composable
private fun NavDestination(
    destination: Destination,
    state: AppUiState,
    container: AppContainer,
    navigator: Navigator,
) {
    when (destination) {
        Destination.Multiview -> WallScreen(
            state = state,
            onOpenCamera = { navigator.navigateTo(Destination.Player(it)) },
            onEnterFullscreen = { navigator.navigateTo(Destination.WallFullscreen) },
        )

        Destination.Recordings -> RecordingsScreen(
            state = state,
            onNavigate = { navigator.navigateTo(it) },
        )

        Destination.Status -> StatusScreen(
            state = state,
            onRefresh = { container.health.refresh() },
            onOpenCamera = { navigator.navigateTo(Destination.Player(it)) },
        )

        Destination.Settings -> SettingsScreen(state = state, store = container.settingsStore)

        is Destination.Player, is Destination.Playback, Destination.WallFullscreen -> Unit
    }
}
