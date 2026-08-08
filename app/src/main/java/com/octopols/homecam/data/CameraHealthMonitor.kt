package com.octopols.homecam.data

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
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/** What the app knows about one channel's health. */
enum class CameraStatus {
    /** Answering. */
    ONLINE,

    /** Probe in flight, or not yet attempted. */
    CHECKING,

    /** The NVR is reachable but this channel isn't answering — camera unplugged, or dead. */
    OFFLINE,

    /** The NVR itself is unreachable, so nothing can be said about the channel. */
    UNREACHABLE,

    /** Switched off in Settings, so not probed. */
    DISABLED,
}

/** A health snapshot for the whole system. */
data class SystemHealth(
    val nvrReachable: Boolean = false,
    val channels: Map<Int, CameraStatus> = emptyMap(),
    val lastCheckedMillis: Long = 0L,
) {
    fun status(camera: Camera): CameraStatus = when {
        !camera.enabled -> CameraStatus.DISABLED
        !nvrReachable -> CameraStatus.UNREACHABLE
        else -> channels[camera.channel] ?: CameraStatus.CHECKING
    }

    val onlineCount: Int get() = channels.count { it.value == CameraStatus.ONLINE }
}

/**
 * Probes the NVR and each channel on a slow timer.
 *
 * This exists because of the failure mode that actually costs you: **the silent one.** A camera that
 * has been unplugged, or a channel the NVR quietly stopped recording, looks identical to a working
 * camera until the day you go looking for footage and there is none. The NVR can push alerts to a
 * phone, but nobody checks a phone for something that isn't happening — whereas the TV is already on
 * the wall, so surfacing it here costs the viewer nothing.
 *
 * Two probes, layered so the result is actionable rather than just "something's wrong":
 *
 *  1. **TCP connect to the RTSP port.** Distinguishes "the NVR is off / the network is down" from
 *     "one camera is out". Without this, a router reboot reports four dead cameras.
 *  2. **A snapshot request per channel.** Goes all the way through the NVR to the camera, so it
 *     catches a channel whose camera has dropped off while the NVR is otherwise fine.
 *
 * The interval is deliberately slow. This is a background truth, not a live readout, and probing an
 * entry-level NVR that is busy writing four streams to disk is not free.
 */
class CameraHealthMonitor(
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope,
) {

    private val state = MutableStateFlow(SystemHealth())

    val health: StateFlow<SystemHealth> get() = state.asStateFlow()

    private var pollJob: Job? = null

    fun start() {
        pollJob?.cancel()
        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                probeOnce()
                delay(INTERVAL_MS)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
    }

    /** Runs one full probe now. Wired to the Refresh action on the Status screen. */
    fun refresh() {
        scope.launch(Dispatchers.IO) { probeOnce() }
    }

    private suspend fun probeOnce() {
        val settings = settingsStore.current
        val (host, port) = settings.streamUrls().rtspEndpoint()

        val reachable = withContext(Dispatchers.IO) { canConnect(host, port) }
        if (!reachable) {
            state.value = SystemHealth(
                nvrReachable = false,
                channels = emptyMap(),
                lastCheckedMillis = System.currentTimeMillis(),
            )
            return
        }

        val client = DigestHttpClient(user = settings.user, password = settings.password)
        val urls = settings.streamUrls()
        val results = mutableMapOf<Int, CameraStatus>()

        for (camera in settings.cameras) {
            if (!camera.enabled) {
                results[camera.channel] = CameraStatus.DISABLED
                continue
            }
            val answered = withContext(Dispatchers.IO) {
                client.canReach(urls.snapshot(camera.channel))
            }
            results[camera.channel] =
                if (answered) CameraStatus.ONLINE else CameraStatus.OFFLINE
            delay(BETWEEN_CHANNELS_MS)
        }

        state.value = SystemHealth(
            nvrReachable = true,
            channels = results,
            lastCheckedMillis = System.currentTimeMillis(),
        )
    }

    private fun canConnect(host: String, port: Int): Boolean =
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
                true
            }
        } catch (e: IOException) {
            false
        } catch (e: SecurityException) {
            false
        }

    private companion object {
        const val INTERVAL_MS = 60_000L
        const val BETWEEN_CHANNELS_MS = 200L
        const val CONNECT_TIMEOUT_MS = 3_000
    }
}
