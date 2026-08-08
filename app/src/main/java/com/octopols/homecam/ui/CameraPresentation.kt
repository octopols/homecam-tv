package com.octopols.homecam.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.octopols.homecam.AppContainer
import com.octopols.homecam.data.AppSettings
import com.octopols.homecam.data.Camera
import com.octopols.homecam.data.CameraStatus
import com.octopols.homecam.data.ChannelProfiles
import com.octopols.homecam.data.Snapshot
import com.octopols.homecam.data.StreamQuality
import com.octopols.homecam.data.SystemHealth

/**
 * A camera as the UI needs it: the stored record joined to its live thumbnail, current health and encoder
 * profile. Joined once here so no screen has to work out which stream the encoder can actually supply.
 */
data class CameraView(
    val camera: Camera,
    val snapshot: Snapshot,
    val status: CameraStatus,
    val profiles: ChannelProfiles?,
    /**
     * The stream a multi-camera view should pull for this camera.
     *
     * Usually the sub-stream. Falls back to main where the sub-stream is too low-resolution to be worth
     * showing — see [ChannelProfiles.subIsAcceptable].
     */
    val gridQuality: StreamQuality,
    /** False once the recorder has been caught advertising a sub-stream it does not actually send. */
    val subStreamHasNoVideo: Boolean,
) {
    val channel: Int get() = camera.channel
    val name: String get() = camera.name
    val zoneLabel: String get() = camera.zone.label

    /** True when this camera is being shown at main-stream quality even in a grid. */
    val gridUsesMainStream: Boolean get() = gridQuality == StreamQuality.MAIN

    /** `704x576` for the stream currently in use in a grid, or null if unknown. */
    val gridResolutionLabel: String?
        get() = when (gridQuality) {
            StreamQuality.MAIN -> profiles?.main?.label
            StreamQuality.SUB -> profiles?.sub?.label
        }
}

/** Everything a screen needs, gathered once. */
data class AppUiState(
    val settings: AppSettings,
    val health: SystemHealth,
    val cameras: List<CameraView>,
) {
    fun camera(channel: Int): CameraView? = cameras.firstOrNull { it.channel == channel }

    /**
     * The channel [step] places along from [from], wrapping round at both ends.
     *
     * Walks the cameras in use rather than the channel numbers, so a channel switched off in settings is
     * stepped over instead of surfacing a dead screen, and the wrap happens at however many are in use.
     */
    fun channelAfter(from: Int, step: Int): Int? {
        if (cameras.isEmpty()) return null
        val index = cameras.indexOfFirst { it.channel == from }
        if (index < 0) return cameras.first().channel
        return cameras[(index + step).mod(cameras.size)].channel
    }

    val onlineCount: Int get() = cameras.count { it.status == CameraStatus.ONLINE }

    val offlineCount: Int
        get() = cameras.count {
            it.status == CameraStatus.OFFLINE || it.status == CameraStatus.UNREACHABLE
        }
}

/**
 * Collects settings, snapshots, health and encoder profiles into one state object.
 *
 * `collectAsStateWithLifecycle` rather than `collectAsState`, so collection stops when the app is
 * backgrounded. That matters more on a TV than a phone: the box stays powered, and an app left collecting
 * would keep polling the recorder indefinitely with nobody watching.
 */
@Composable
fun rememberAppUiState(container: AppContainer): AppUiState {
    val settings by container.settingsStore.settings.collectAsStateWithLifecycle()
    val snapshots by container.snapshots.snapshots.collectAsStateWithLifecycle()
    val health by container.health.health.collectAsStateWithLifecycle()
    val profiles by container.encodeProfiles.profiles.collectAsStateWithLifecycle()

    val cameras = settings.enabledCameras.map { camera ->
        val channelProfiles = profiles[camera.channel]
        CameraView(
            camera = camera,
            snapshot = snapshots[camera.channel] ?: Snapshot.Loading,
            status = health.status(camera),
            profiles = channelProfiles,
            gridQuality = container.encodeProfiles.qualityFor(camera.channel, fullscreen = false),
            subStreamHasNoVideo = settings.subUsableVerdict(camera.channel) == false,
        )
    }

    return AppUiState(settings = settings, health = health, cameras = cameras)
}
