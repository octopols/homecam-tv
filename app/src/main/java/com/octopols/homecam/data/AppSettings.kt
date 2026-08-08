package com.octopols.homecam.data

/**
 * How many cameras the live wall shows at once.
 *
 * Capped at 3x3 on purpose. Beyond nine sub-streams the decoder gives up before the layout does, and
 * a 4x4 tile on a 1080p panel is 240x135 dp — below the point where a viewer 3 m away can tell what
 * they're looking at, which makes the extra tiles worse than useless.
 */
enum class WallLayout(val columns: Int, val rows: Int, val label: String) {
    SINGLE(1, 1, "1 camera"),
    TWO_BY_TWO(2, 2, "2 x 2"),
    THREE_BY_THREE(3, 3, "3 x 3");

    val capacity: Int get() = columns * rows
}

/**
 * Everything the app remembers between launches.
 *
 * One immutable snapshot rather than a bag of loose keys, so a screen can only ever read a
 * self-consistent set of values.
 */
data class AppSettings(
    val host: String = DEFAULT_HOST,
    val user: String = DEFAULT_USER,
    val password: String = DEFAULT_PASSWORD,
    val cameras: List<Camera> = DEFAULT_CAMERAS,
    val wallLayout: WallLayout = WallLayout.TWO_BY_TWO,
    /**
     * Network buffer in milliseconds, handed to the player.
     *
     * Low values keep the wall close to real time, high values absorb Wi-Fi jitter. The default suits a
     * wired or strong-Wi-Fi TV.
     */
    val networkCachingMs: Int = DEFAULT_CACHING_MS,
    /** Audio starts off. A camera wall that unexpectedly makes noise in a living room is hostile. */
    val audioEnabled: Boolean = false,
    /** Refresh interval for snapshot thumbnails, in seconds. */
    val thumbnailRefreshSeconds: Int = DEFAULT_THUMBNAIL_REFRESH_SECONDS,
    /**
     * Per channel, whether its sub-stream was usable when the recorder was last asked. Cached rather than
     * re-measured because the wall picks a stream on its first composition, before any request could return.
     */
    val rtspPort: Int = StreamUrls.DEFAULT_RTSP_PORT,
    val httpPort: Int = StreamUrls.DEFAULT_HTTP_PORT,
    val subUsableVerdicts: Map<Int, Boolean> = emptyMap(),
) {

    val enabledCameras: List<Camera> get() = cameras.filter { it.enabled }

    fun camera(channel: Int): Camera? = cameras.firstOrNull { it.channel == channel }

    fun subUsableVerdict(channel: Int): Boolean? = subUsableVerdicts[channel]

    /** True once there is somewhere to connect to. */
    val isConfigured: Boolean get() = host.isNotBlank()

    fun streamUrls(): StreamUrls = StreamUrls(
        host = host,
        user = user,
        password = password,
        rtspPort = rtspPort,
        httpPort = httpPort,
    )

    companion object {
        val CACHING_CHOICES = listOf(150, 300, 600, 1200)

        /** Blank until configured — the app cannot know where a recorder lives on someone else's network. */
        const val DEFAULT_HOST = ""

        const val DEFAULT_USER = "admin"
        const val DEFAULT_PASSWORD = ""
        const val DEFAULT_CACHING_MS = 300
        const val DEFAULT_THUMBNAIL_REFRESH_SECONDS = 15

        /** Empty until the recorder is asked. Nothing here assumes how many channels it has. */
        val DEFAULT_CAMERAS = emptyList<Camera>()
    }
}
