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

/** What the recorder says about itself. */
data class RecorderInfo(
    val model: String,
    val maxChannels: Int,
    val channelNames: Map<Int, String>,
) {
    val channelCount: Int get() = channelNames.size
}

/**
 * Asks the recorder which channels exist and what they are called, instead of assuming.
 *
 * The channel list used to be a hard-coded four, which was right for this unit by luck and wrong for any
 * other — and the names disagreed with the ones burned into the video, because the recorder had its own.
 * Those names are the authoritative ones: they are what the OSD shows and what anyone configuring the
 * recorder set deliberately, so the app adopts them rather than keeping a second set that can drift.
 */
class RecorderDiscovery(
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope,
) {

    private val state = MutableStateFlow<RecorderInfo?>(null)

    val info: StateFlow<RecorderInfo?> get() = state.asStateFlow()

    private val scanning = MutableStateFlow(false)

    val isScanning: StateFlow<Boolean> get() = scanning.asStateFlow()

    private var job: Job? = null

    fun refresh() {
        job?.cancel()
        job = scope.launch(Dispatchers.IO) {
            scanning.value = true
            try {
                load()
            } finally {
                scanning.value = false
            }
        }
    }

    private fun load() {
        val settings = settingsStore.current
        val client = DigestHttpClient(user = settings.user, password = settings.password)
        val (host, port) = settings.streamUrls().httpEndpoint()

        fun get(query: String): String? =
            client.get("http://$host:$port/cgi-bin/$query")?.toString(Charsets.UTF_8)

        val titles = get("configManager.cgi?action=getConfig&name=ChannelTitle")
        if (titles == null) {
            Log.w(TAG, "Channel titles unavailable; keeping the stored camera list")
            return
        }

        val names = parseChannelNames(titles)
        if (names.isEmpty()) return

        state.value = RecorderInfo(
            model = get("magicBox.cgi?action=getDeviceType")
                ?.substringAfter("type=", "")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: UNKNOWN_MODEL,
            maxChannels = get("magicBox.cgi?action=getProductDefinition&name=MaxRemoteInputChannels")
                ?.substringAfter("=", "")
                ?.trim()
                ?.toIntOrNull()
                ?: names.size,
            channelNames = names,
        )
        settingsStore.syncChannels(names)
    }

    /** `table.ChannelTitle[0].Name=Main Gate Up` — the index is 0-based, channels are 1-based. */
    private fun parseChannelNames(body: String): Map<Int, String> =
        body.lineSequence().mapNotNull { line ->
            val match = TITLE_LINE.find(line) ?: return@mapNotNull null
            val channel = match.groupValues[1].toIntOrNull()?.plus(1) ?: return@mapNotNull null
            val name = match.groupValues[2].trim()
            if (name.isEmpty()) null else channel to name
        }.toMap()

    private companion object {
        const val TAG = "RecorderDiscovery"
        const val UNKNOWN_MODEL = "Unknown"
        val TITLE_LINE = Regex("""table\.ChannelTitle\[(\d+)]\.Name=(.*)""")
    }
}
