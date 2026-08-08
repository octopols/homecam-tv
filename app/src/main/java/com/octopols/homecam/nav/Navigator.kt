package com.octopols.homecam.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * The back stack.
 *
 * Hand-rolled rather than delegated to a navigation library, because the TV navigation rules are
 * mostly rules about the *stack* and they are easier to guarantee when the stack is thirty lines you
 * can read:
 *
 *  - **Fixed start destination.** [Destination.Multiview] sits at the bottom and cannot be popped.
 *  - **Back is never gated.** [back] pops or reports that it can't. It never refuses, never asks "are
 *    you sure", and never loops — those are the three failure modes the guidance names, and a viewer
 *    who cannot leave an app by holding Back concludes the TV is broken.
 *  - **No virtual back button.** Nothing in this app draws one; the remote already has one.
 *  - **Top-level switches replace.** Choosing a nav destination resets the stack to `[Multiview,
 *    chosen]`, so Back from any of them reaches the wall and Back again exits.
 *
 * The stack is deliberately not preserved across process death. A TV app relaunched after being
 * evicted should open at its start destination — restoring a viewer into a fullscreen camera they
 * opened yesterday is surprising, and on a shared screen it's a privacy leak.
 */
class Navigator(start: Destination = Destination.Multiview) {

    private val stack = mutableStateListOf(start)

    /** The screen on top. */
    val current: Destination get() = stack.last()

    /** Whether [back] has anywhere to go. False means the next Back should exit the app. */
    val canGoBack: Boolean get() = stack.size > 1

    /**
     * The last camera the viewer opened.
     *
     * Held here rather than in a screen because its whole purpose is to survive the screen being
     * destroyed: coming back from fullscreen should put focus on the camera you were just watching,
     * not at the start of the row. Focus that resets on every Back makes a d-pad app feel like it
     * keeps losing your place.
     */
    var lastOpenedChannel by mutableIntStateOf(NO_CHANNEL)
        private set

    /** Pushes a detail destination. */
    fun navigateTo(destination: Destination) {
        if (destination is Destination.TopLevel) {
            switchTopLevel(destination)
            return
        }
        if (destination == current) return
        rememberChannel(destination)
        stack.add(destination)
    }

    /**
     * Switches drawer destination, replacing rather than stacking.
     *
     * @see Destination.TopLevel
     */
    fun switchTopLevel(destination: Destination.TopLevel) {
        stack.clear()
        stack.add(Destination.Multiview)
        if (destination != Destination.Multiview) stack.add(destination)
    }

    /**
     * Swaps the screen on top for another.
     *
     * Channel surfing uses this rather than [navigateTo]: pushing would make Back walk out through every
     * camera flipped past, when what the viewer expects is one Back to the screen they came from.
     */
    fun replace(destination: Destination) {
        if (destination == current) return
        rememberChannel(destination)
        stack[stack.lastIndex] = destination
    }

    /**
     * Pops one destination.
     *
     * @return true if it moved, false if the stack is already at the start destination — the caller
     *   should then let the system finish the activity so the viewer lands back on the TV's home
     *   screen.
     */
    fun back(): Boolean {
        if (!canGoBack) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    /** The nav strip's indicator follows the deepest top-level destination on the stack. */
    fun activeTopLevel(): Destination.TopLevel =
        stack.filterIsInstance<Destination.TopLevel>().lastOrNull() ?: Destination.Multiview

    private fun rememberChannel(destination: Destination) {
        val channel = when (destination) {
            is Destination.Player -> destination.channel
            is Destination.Playback -> destination.channel
            else -> return
        }
        lastOpenedChannel = channel
    }

    companion object {
        const val NO_CHANNEL = -1
    }
}

@Composable
fun rememberNavigator(): Navigator = remember { Navigator() }
