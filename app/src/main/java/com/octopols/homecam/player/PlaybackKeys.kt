package com.octopols.homecam.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * How far the channel keys move, or null when this is not one of them.
 *
 * Channel up and down are the keys a viewer already uses to change camera on the recorder's own interface,
 * so they mean the same thing here. Every remote that has them sends them as ordinary key events.
 */
fun KeyEvent.channelStep(): Int? {
    if (type != KeyEventType.KeyDown) return null
    return when (key) {
        Key.ChannelUp -> 1
        Key.ChannelDown -> -1
        else -> null
    }
}
