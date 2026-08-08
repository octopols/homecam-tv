package com.octopols.homecam.nav

import com.octopols.homecam.R

/**
 * Every screen in the app.
 *
 * [TopLevel] destinations are the nav strip's, and moving between them replaces rather than stacks, so Back
 * from any of them reaches the start destination and Back again leaves. Detail destinations stack on top.
 */
sealed interface Destination {

    sealed interface TopLevel : Destination {
        val titleRes: Int
        val iconRes: Int
    }

    /**
     * The fixed start destination: every camera at once.
     *
     * The wall is what the app is for, so it is what the launcher opens onto — there is no browse screen in
     * front of it to step through first.
     */
    data object Multiview : TopLevel {
        override val titleRes = R.string.destination_multiview
        override val iconRes = R.drawable.ic_multiview
    }

    /** Pick a camera, then scrub its timeline. */
    data object Recordings : TopLevel {
        override val titleRes = R.string.destination_recordings
        override val iconRes = R.drawable.ic_recordings
    }

    /** Are the cameras actually up and recording. */
    data object Status : TopLevel {
        override val titleRes = R.string.destination_status
        override val iconRes = R.drawable.ic_status
    }

    /** Not a peer of the content destinations, so it sits apart from them in the strip. */
    data object Settings : TopLevel {
        override val titleRes = R.string.destination_settings
        override val iconRes = R.drawable.ic_settings
    }

    /** Fullscreen live, one camera, main stream. */
    data class Player(val channel: Int) : Destination

    /**
     * The wall with all chrome removed.
     *
     * A separate destination rather than a flag, because it needs the *navigation* out of the way too — a wall
     * that hides its own header while a nav strip still occupies the top of the display is not fullscreen.
     */
    data object WallFullscreen : Destination

    /**
     * Fullscreen recorded playback, starting at a moment in time.
     *
     * Carries an instant rather than a window, because the timeline moves the start point continuously and
     * computes its own window from it.
     */
    data class Playback(val channel: Int, val atMillis: Long) : Destination

    companion object {
        val RAIL: List<TopLevel> = listOf(Multiview, Recordings, Status)
    }
}
