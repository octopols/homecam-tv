package com.octopols.homecam.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.octopols.homecam.net.DigestHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The latest still frame for one channel, plus whether fetching it worked. */
sealed interface Snapshot {

    /** No attempt has completed yet. */
    data object Loading : Snapshot

    data class Frame(val bitmap: Bitmap, val fetchedAtMillis: Long) : Snapshot

    /** The last attempt failed. Carries no reason the viewer could act on, so it just means "no image". */
    data object Unavailable : Snapshot
}

/**
 * Keeps a still frame for each camera, refreshed on a timer.
 *
 * **Why stills and not video.** Every browse surface in this app wants a preview of every camera at
 * once. Doing that with RTSP would mean one hardware decoder per card, and the TV has a handful —
 * open too many and the whole wall stutters or channels go black. A JPEG per camera every fifteen
 * seconds costs almost nothing and is entirely adequate for "which camera do I want", which is the
 * only question a browse screen has to answer. Live video is reserved for the surfaces that actually
 * show one camera large.
 *
 * **Why polling is sequential.** This NVR is a 4-channel entry-level unit that is already writing
 * four streams to disk continuously. Four concurrent snapshot requests are enough to make it drop
 * frames on the recordings that matter. Channels are fetched one at a time, round-robin.
 */
class SnapshotRepository(
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope,
) {

    private val state = MutableStateFlow<Map<Int, Snapshot>>(emptyMap())

    val snapshots: StateFlow<Map<Int, Snapshot>> get() = state.asStateFlow()

    private var pollJob: Job? = null

    fun snapshot(channel: Int): Snapshot = state.value[channel] ?: Snapshot.Loading

    /**
     * Starts (or restarts) the polling loop.
     *
     * Safe to call repeatedly — a second call replaces the first loop rather than adding one, which
     * matters because the loop is restarted whenever connection settings change.
     */
    fun start() {
        pollJob?.cancel()
        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val settings = settingsStore.current
                val cameras = settings.enabledCameras

                if (cameras.isEmpty()) {
                    delay(IDLE_DELAY_MS)
                    continue
                }

                for (camera in cameras) {
                    if (!isActive) return@launch
                    fetchInto(camera.channel, settings)
                    delay(BETWEEN_CHANNELS_MS)
                }

                val interval = settings.thumbnailRefreshSeconds.coerceAtLeast(MIN_REFRESH_SECONDS)
                delay(interval * 1_000L)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
    }

    /** Fetches one channel immediately, out of band with the polling loop. */
    fun refresh(channel: Int) {
        scope.launch(Dispatchers.IO) { fetchInto(channel, settingsStore.current) }
    }

    /** Drops every cached frame, so a stale one cannot outlive a connection change. */
    fun clear() {
        state.value = emptyMap()
    }

    private suspend fun fetchInto(channel: Int, settings: AppSettings) {
        val bitmap = withContext(Dispatchers.IO) { fetch(channel, settings) }
        state.value = state.value.toMutableMap().apply {
            put(
                channel,
                if (bitmap == null) {
                    Snapshot.Unavailable
                } else {
                    Snapshot.Frame(bitmap, System.currentTimeMillis())
                },
            )
        }
    }

    private fun fetch(channel: Int, settings: AppSettings): Bitmap? {
        val client = DigestHttpClient(user = settings.user, password = settings.password)
        val bytes = client.get(settings.streamUrls().snapshot(channel)) ?: return null
        return decode(bytes)
    }

    /**
     * Decodes the JPEG, halved once.
     *
     * A 1080p JPEG is ~8 MB decoded. Halving lands at 960x540, which still exceeds the largest card that
     * shows one — the earlier quarter-scale decode produced 480x270 thumbnails upscaled onto 824px cards,
     * and that softness was a real part of why the app looked like it rendered at the wrong resolution.
     */
    private fun decode(bytes: ByteArray): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inSampleSize = STANDARD_SAMPLE_SIZE
            // ARGB_8888 rather than RGB_565: 16-bit colour bands visibly across the smooth gradients in a
            // camera frame, which is exactly the screen-banding artefact the colour guidance warns about.
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private companion object {
        const val STANDARD_SAMPLE_SIZE = 2
        const val MIN_REFRESH_SECONDS = 5
        const val BETWEEN_CHANNELS_MS = 250L
        const val IDLE_DELAY_MS = 5_000L
    }
}
