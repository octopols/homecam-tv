package com.octopols.homecam.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reads and writes [AppSettings], and is the single source of truth the UI observes.
 *
 * Every mutator takes the current snapshot, produces a new one, persists it, and pushes it into
 * [settings]. Screens never write preference keys themselves, which is what keeps "what's on screen"
 * and "what's on disk" from diverging.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val state = MutableStateFlow(read())

    val settings: StateFlow<AppSettings> get() = state.asStateFlow()

    /** The snapshot right now, for the non-composable callers (players, repositories). */
    val current: AppSettings get() = state.value

    // -----------------------------------------------------------------------
    // Mutators
    // -----------------------------------------------------------------------

    fun setHost(host: String) = update { it.copy(host = host.trim()) }

    fun setCredentials(user: String, password: String) = update {
        it.copy(user = user.trim(), password = password)
    }

    fun setPorts(rtsp: Int, http: Int) = update { it.copy(rtspPort = rtsp, httpPort = http) }

    fun setWallLayout(layout: WallLayout) = update { it.copy(wallLayout = layout) }

    fun setNetworkCaching(millis: Int) = update { it.copy(networkCachingMs = millis) }

    fun setAudioEnabled(enabled: Boolean) = update { it.copy(audioEnabled = enabled) }

    fun setCameraZone(channel: Int, zone: CameraZone) = updateCamera(channel) { it.copy(zone = zone) }

    fun setCameraEnabled(channel: Int, enabled: Boolean) =
        updateCamera(channel) { it.copy(enabled = enabled) }

    /**
     * Choosing Auto also forgets what was measured, so a sub-stream that has since been fixed on the recorder
     * gets tried again. Without that, one bad reading would pin a camera to the main stream forever.
     */
    fun setStreamPreference(channel: Int, preference: StreamPreference) = update { settings ->
        settings.copy(
            cameras = settings.cameras.map {
                if (it.channel == channel) it.copy(streamPreference = preference) else it
            },
            subUsableVerdicts = if (preference == StreamPreference.AUTO) {
                settings.subUsableVerdicts - channel
            } else {
                settings.subUsableVerdicts
            },
        )
    }

    /**
     * Replaces the camera list with what the recorder reports, keeping the zone and on/off state already
     * chosen for any channel that survives. A channel the recorder no longer has is dropped rather than left
     * behind as a tile that can never load.
     */
    fun syncChannels(names: Map<Int, String>) = update { settings ->
        settings.copy(
            cameras = names.toSortedMap().map { (channel, name) ->
                settings.camera(channel)?.copy(name = name)
                    ?: Camera(channel = channel, name = name, zone = CameraZone.OUTDOOR)
            },
        )
    }

    /** Merged, so a partial read cannot erase what is known about the channels it left out. */
    fun setSubUsableVerdicts(verdicts: Map<Int, Boolean>) = update { settings ->
        settings.copy(subUsableVerdicts = settings.subUsableVerdicts + verdicts)
    }

    private fun updateCamera(channel: Int, transform: (Camera) -> Camera) = update { settings ->
        settings.copy(
            cameras = settings.cameras.map { if (it.channel == channel) transform(it) else it },
        )
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(state.value)
        write(next)
        state.value = next
    }

    // -----------------------------------------------------------------------
    // Persistence
    // -----------------------------------------------------------------------

    private fun read(): AppSettings {
        val defaults = AppSettings()
        val channels = prefs.getString(KEY_CHANNELS, null)
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: defaults.cameras.map { it.channel }

        val cameras = channels.map { channel ->
            val fallback = defaults.camera(channel)
            Camera(
                channel = channel,
                name = prefs.getString(keyName(channel), null)
                    ?: fallback?.name
                    ?: "Camera $channel",
                zone = readZone(channel, fallback?.zone ?: CameraZone.OUTDOOR),
                streamPreference = readStreamPreference(channel),
                enabled = prefs.getBoolean(keyEnabled(channel), fallback?.enabled ?: true),
            )
        }

        return AppSettings(
            host = prefs.getString(KEY_HOST, null) ?: defaults.host,
            user = prefs.getString(KEY_USER, null) ?: defaults.user,
            password = prefs.getString(KEY_PASSWORD, null) ?: defaults.password,
            cameras = cameras,
            wallLayout = readEnum(KEY_WALL_LAYOUT, WallLayout.entries, defaults.wallLayout),
            rtspPort = prefs.getInt(KEY_RTSP_PORT, defaults.rtspPort),
            httpPort = prefs.getInt(KEY_HTTP_PORT, defaults.httpPort),
            networkCachingMs = prefs.getInt(KEY_CACHING, defaults.networkCachingMs),
            audioEnabled = prefs.getBoolean(KEY_AUDIO, defaults.audioEnabled),
            thumbnailRefreshSeconds = prefs.getInt(
                KEY_THUMBNAIL_REFRESH,
                defaults.thumbnailRefreshSeconds,
            ),
            subUsableVerdicts = channels
                .filter { prefs.contains(keySubUsable(it)) }
                .associateWith { prefs.getBoolean(keySubUsable(it), true) },
        )
    }

    private fun readStreamPreference(channel: Int): StreamPreference {
        val stored = prefs.getString(keyStream(channel), null) ?: return StreamPreference.AUTO
        return StreamPreference.entries.firstOrNull { it.name == stored } ?: StreamPreference.AUTO
    }

    private fun readZone(channel: Int, fallback: CameraZone): CameraZone {
        val stored = prefs.getString(keyZone(channel), null) ?: return fallback
        return CameraZone.entries.firstOrNull { it.name == stored } ?: fallback
    }

    private fun <T : Enum<T>> readEnum(key: String, values: List<T>, fallback: T): T {
        val stored = prefs.getString(key, null) ?: return fallback
        return values.firstOrNull { it.name == stored } ?: fallback
    }

    private fun write(settings: AppSettings) {
        prefs.edit().apply {
            putString(KEY_HOST, settings.host)
            putString(KEY_USER, settings.user)
            putString(KEY_PASSWORD, settings.password)
            putString(KEY_CHANNELS, settings.cameras.joinToString(",") { it.channel.toString() })
            settings.cameras.forEach { camera ->
                putString(keyName(camera.channel), camera.name)
                putString(keyZone(camera.channel), camera.zone.name)
                putBoolean(keyEnabled(camera.channel), camera.enabled)
                putString(keyStream(camera.channel), camera.streamPreference.name)
            }
            putString(KEY_WALL_LAYOUT, settings.wallLayout.name)
            putInt(KEY_RTSP_PORT, settings.rtspPort)
            putInt(KEY_HTTP_PORT, settings.httpPort)
            putInt(KEY_CACHING, settings.networkCachingMs)
            putBoolean(KEY_AUDIO, settings.audioEnabled)
            putInt(KEY_THUMBNAIL_REFRESH, settings.thumbnailRefreshSeconds)
            settings.subUsableVerdicts.forEach { (channel, usable) ->
                putBoolean(keySubUsable(channel), usable)
            }
        }.apply()
    }

    private fun keyName(channel: Int) = "camera.$channel.name"

    private fun keyZone(channel: Int) = "camera.$channel.zone"

    private fun keyEnabled(channel: Int) = "camera.$channel.enabled"

    private fun keyStream(channel: Int) = "camera.$channel.stream"

    private fun keySubUsable(channel: Int) = "camera.$channel.subUsable"

    private companion object {
        const val PREFS_NAME = "homecam"
        const val KEY_HOST = "host"
        const val KEY_USER = "user"
        const val KEY_PASSWORD = "pass"
        const val KEY_CHANNELS = "channels"
        const val KEY_WALL_LAYOUT = "wall.layout"
        const val KEY_RTSP_PORT = "rtspPort"
        const val KEY_HTTP_PORT = "httpPort"
        const val KEY_CACHING = "player.cachingMs"
        const val KEY_AUDIO = "player.audio"
        const val KEY_THUMBNAIL_REFRESH = "thumbnail.refreshSeconds"
    }
}
