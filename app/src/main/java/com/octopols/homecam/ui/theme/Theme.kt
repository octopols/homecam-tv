package com.octopols.homecam.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/**
 * The app's colour scheme, filled out across every M3 role.
 *
 * Every role is named explicitly rather than left to default, because `tv-material` derives focus fills,
 * tonal tints, disabled states, tab indicators and drawer indicators from roles the app never mentions
 * directly. Leaving those at their defaults is what produces the half-themed look where one component is
 * on-brand and the next is not.
 *
 * Two roles deserve special mention because the library leans on them harder than it looks:
 *
 *  - **`inverseSurface` / `inverseOnSurface`** are the *focus* colours. `ButtonDefaults`,
 *    `IconButtonDefaults`, `ListItemDefaults`, `NavigationDrawerItemDefaults` and `SurfaceDefaults` all
 *    swap to `inverseSurface` container with `inverseOnSurface` content when focused. That inversion —
 *    near-white fill, near-black text — is the native Google TV focus signal, so it is kept rather than
 *    overridden, and these two values are set so it lands correctly.
 *  - **`surfaceTint`** matches `primary`, which is what makes tonal elevation read as depth instead of an
 *    unexplained grey shift.
 *
 * Dark only, deliberately. A light scheme means a mostly-white 3 m panel in a dim room: uncomfortable,
 * worse for OLED power, and it would wash out the video the app exists to show.
 */
private val HomeCamColorScheme = darkColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    inversePrimary = InversePrimary,

    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,

    tertiary = Tertiary,
    onTertiary = OnTertiary,
    tertiaryContainer = TertiaryContainer,
    onTertiaryContainer = OnTertiaryContainer,

    background = Surface0,
    onBackground = OnSurface,
    surface = Surface1,
    onSurface = OnSurface,
    surfaceVariant = Surface2,
    onSurfaceVariant = OnSurfaceVariant,

    surfaceTint = Primary,

    // The focus pair. See the note above — these are not decorative.
    inverseSurface = OnSurface,
    inverseOnSurface = Surface0,

    error = Error,
    onError = OnError,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,

    border = Outline,
    borderVariant = OutlineVariant,

    scrim = Surface0,
)

/**
 * The app theme.
 *
 * **The `LocalContentColor` provider is not optional, and its absence was a real bug.**
 *
 * `androidx.tv.material3.MaterialTheme` provides `LocalColorScheme`, `LocalShapes`, `LocalTypography` and
 * text-selection colours — but *not* `LocalContentColor`, whose declared default is `Color.Black`. Only
 * `Surface`, `Card` and `ListItem` push a content colour of their own. So any `Text` placed directly on a
 * screen background without an explicit `color` inherited **pure black**, and on a near-black canvas it
 * was invisible. That single omission accounted for every screen title, row header, hero title and
 * control-bar label rendering as unreadable dark-on-dark.
 *
 * Providing it here fixes the whole class of problem at the root rather than colour by colour, and means a
 * `Text` added later cannot reintroduce it by forgetting an argument. Components that legitimately invert —
 * a focused button, a focused list row — still override it locally, which is exactly how the mechanism is
 * meant to work.
 */
@Composable
fun HomeCamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HomeCamColorScheme,
        shapes = HomeCamShapes,
        typography = HomeCamTypography,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides HomeCamColorScheme.onSurface,
            content = content,
        )
    }
}
