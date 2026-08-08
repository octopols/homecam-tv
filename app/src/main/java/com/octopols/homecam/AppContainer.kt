package com.octopols.homecam

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import com.octopols.homecam.data.CameraHealthMonitor
import com.octopols.homecam.data.EncodeProfileRepository
import com.octopols.homecam.data.RecorderDiscovery
import com.octopols.homecam.data.RecordingIndex
import com.octopols.homecam.data.SettingsStore
import com.octopols.homecam.data.SnapshotRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Holds the app's long-lived objects and wires them together.
 *
 * Constructed once in [HomeCamApp] and reached from composables through [LocalAppContainer]. Plain
 * constructor injection rather than a DI framework: there are three collaborators, and the graph is
 * legible in one screen.
 *
 * The background work here is scoped to the process, not to a screen. Snapshot polling and health
 * probing need to keep running while the viewer moves between screens — restarting them on every
 * navigation would mean every screen opens with empty thumbnails and unknown health.
 */
class AppContainer(context: Context) {

    /**
     * Scope for repository background work.
     *
     * [SupervisorJob] so one repository failing can't cancel the other — a health probe that throws
     * should not silently stop thumbnails from refreshing.
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsStore = SettingsStore(context)

    val snapshots = SnapshotRepository(settingsStore, scope)

    val health = CameraHealthMonitor(settingsStore, scope)

    /**
     * Which stream to pull per channel, decided from the recorder's own encoder settings rather than a
     * hard-coded rule. See [EncodeProfileRepository].
     */
    val encodeProfiles = EncodeProfileRepository(settingsStore, scope)

    /** What footage actually exists, for the playback timeline. */
    val recordings = RecordingIndex(settingsStore, scope)

    /** Which channels the recorder actually has, and what it calls them. */
    val recorder = RecorderDiscovery(settingsStore, scope)

    fun start() {
        recorder.refresh()
        recordings.loadRetention()
        snapshots.start()
        health.start()
        encodeProfiles.refresh()
    }

    /**
     * Re-reads everything after the recorder's address or credentials change.
     *
     * The running pollers captured the old values, so without this the viewer would correct a wrong address
     * and still see every camera offline.
     */
    fun onConnectionChanged() {
        snapshots.clear()
        snapshots.start()
        health.refresh()
        encodeProfiles.refresh()
        recorder.refresh()
        recordings.loadRetention()
    }

}

/**
 * The container, for composables.
 *
 * No default: reading this outside the provider is a wiring mistake, and failing loudly at that point
 * is better than handing back a second, empty container that silently shows no cameras.
 */
val LocalAppContainer = compositionLocalOf<AppContainer> {
    error("LocalAppContainer was read outside of the app's CompositionLocalProvider")
}
