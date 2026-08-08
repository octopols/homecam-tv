package com.octopols.homecam.data

import android.util.Log
import com.octopols.homecam.net.DigestHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** How one channel is actually encoded, as reported by the recorder. */
data class StreamProfile(
    val width: Int,
    val height: Int,
    val fps: Int,
    val kbps: Int,
    val codec: String,
    val enabled: Boolean,
) {
    /** `704x576` — shown in the UI so a soft picture is explainable rather than mysterious. */
    val label: String get() = "${width}x$height"

    val isUsable: Boolean get() = enabled && width > 0 && height > 0
}

/** Both encoder profiles for one channel. */
data class ChannelProfiles(
    val channel: Int,
    val main: StreamProfile?,
    val sub: StreamProfile?,
) {
    /** Height rather than pixel count: scanlines are what decide whether a face can be made out. */
    val subIsAcceptable: Boolean
        get() = sub != null && sub.isUsable && sub.height >= MIN_SUB_HEIGHT

    companion object {
        /** Channel 4's 320x240 sub-stream falls below this, and upscaled onto a tile it answers nothing. */
        const val MIN_SUB_HEIGHT = 360

    }
}

/**
 * Reads the recorder's encoder configuration and decides which stream to pull per channel.
 *
 * "Sub-stream in grids, main stream fullscreen" is only right when the sub-stream is watchable, and on this
 * recorder one channel's is not. Asking the device costs one request at startup and keeps the choice
 * self-correcting, where a hard-coded exception for channel 4 would break the moment a camera moved.
 */
class EncodeProfileRepository(
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope,
) {

    private val state = MutableStateFlow<Map<Int, ChannelProfiles>>(emptyMap())

    val profiles: StateFlow<Map<Int, ChannelProfiles>> get() = state.asStateFlow()

    private var job: Job? = null

    /**
     * Whether [channel]'s sub-stream is good enough to ever be shown: this session's measurement, else the
     * one persisted from the last successful read.
     *
     * Null means nobody has measured it yet, which is not the same as a bad sub-stream.
     */
    fun subUsable(channel: Int): Boolean? =
        measuredSubUsable(channel) ?: settingsStore.current.subUsableVerdict(channel)

    /** Null when this session has not read a sub profile for [channel], which is not the same as a bad one. */
    private fun measuredSubUsable(channel: Int): Boolean? =
        state.value[channel]?.takeIf { it.sub != null }?.subIsAcceptable

    /**
     * Which stream to pull. An explicit choice in Settings wins; otherwise the highest quality the decoder
     * budget allows.
     *
     * Under Auto an unmeasured channel gets the main stream rather than a guess. The encoder read lands within
     * a second of launch and downgrades it wherever the sub-stream is good enough, so the cost is a moment of
     * extra decoding — where guessing the other way puts a channel on screen at a resolution the viewer cannot
     * read, which is the failure the rule exists to prevent.
     */
    fun qualityFor(channel: Int, fullscreen: Boolean): StreamQuality {
        if (fullscreen) return StreamQuality.MAIN
        return when (settingsStore.current.camera(channel)?.streamPreference) {
            StreamPreference.MAIN -> StreamQuality.MAIN
            StreamPreference.SUB -> StreamQuality.SUB
            else -> if (subUsable(channel) == true) StreamQuality.SUB else StreamQuality.MAIN
        }
    }

    /**
     * Records that a channel's sub-stream produced no picture, so nothing asks for it again.
     *
     * The encoder config cannot predict this. A recorder can advertise a sub-stream, accept the RTSP session
     * and then send audio only — which is exactly what channel 4 on this unit does, reporting 320x240 and
     * `VideoEnable=true` while delivering no video track at all. Config says it works; trying it is the only
     * way to find out it does not. The verdict is persisted, so the discovery costs one blank tile once rather
     * than on every launch.
     */
    fun reportSubStreamHasNoVideo(channel: Int) {
        val settings = settingsStore.current
        // An explicit choice is the viewer's to keep, even when it produces nothing.
        if (settings.camera(channel)?.streamPreference != StreamPreference.AUTO) return
        if (settings.subUsableVerdict(channel) == false) return
        settingsStore.setSubUsableVerdicts(mapOf(channel to false))
    }

    fun refresh() {
        job?.cancel()
        job = scope.launch(Dispatchers.IO) { load() }
    }

    private fun load() {
        val settings = settingsStore.current
        val client = DigestHttpClient(user = settings.user, password = settings.password)
        val (host, port) = settings.streamUrls().httpEndpoint()
        val url = "http://$host:$port/cgi-bin/configManager.cgi?action=getConfig&name=Encode"

        val body = client.get(url)?.toString(Charsets.UTF_8)
        if (body == null) {
            Log.w(TAG, "Encode config unavailable; falling back to default stream selection")
            return
        }

        val values = parse(body)
        val result = mutableMapOf<Int, ChannelProfiles>()
        settings.cameras.forEach { camera ->
            // The CGI table is 0-based; channels in the UI and in RTSP URLs are 1-based.
            val index = camera.channel - 1
            result[camera.channel] = ChannelProfiles(
                channel = camera.channel,
                main = readProfile(values, index, "MainFormat"),
                sub = readProfile(values, index, "ExtraFormat"),
            )
        }
        state.value = result

        val measured = result.values.filter { it.sub != null }
        settingsStore.setSubUsableVerdicts(measured.associate { it.channel to it.subIsAcceptable })
    }

    /**
     * Flattens the response into a lookup.
     *
     * The body is a flat `key=value` list per line, e.g.
     * `table.Encode[0].ExtraFormat[0].Video.Width=704`. Parsing it as a map is simpler and far more robust
     * than pattern-matching each field, because firmware revisions add and reorder keys freely.
     */
    private fun parse(body: String): Map<String, String> =
        body.lineSequence()
            .mapNotNull { line ->
                val separator = line.indexOf('=')
                if (separator <= 0) return@mapNotNull null
                line.substring(0, separator).trim() to line.substring(separator + 1).trim()
            }
            .toMap()

    private fun readProfile(
        values: Map<String, String>,
        index: Int,
        format: String,
    ): StreamProfile? {
        val prefix = "table.Encode[$index].$format[0]"
        val width = values["$prefix.Video.Width"]?.toIntOrNull() ?: return null
        val height = values["$prefix.Video.Height"]?.toIntOrNull() ?: return null
        return StreamProfile(
            width = width,
            height = height,
            fps = values["$prefix.Video.FPS"]?.toDouble()?.toInt() ?: 0,
            kbps = values["$prefix.Video.BitRate"]?.toIntOrNull() ?: 0,
            codec = values["$prefix.Video.Compression"] ?: "?",
            // MainFormat has no VideoEnable key — the main stream is always on. Only the sub-stream can be
            // switched off, so absence of the key means enabled.
            enabled = values["$prefix.VideoEnable"]?.toBooleanStrictOrNull() ?: true,
        )
    }

    private companion object {
        const val TAG = "EncodeProfiles"
    }
}
