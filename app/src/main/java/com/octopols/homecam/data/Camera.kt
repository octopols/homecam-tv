package com.octopols.homecam.data

/** Where a camera physically sits. A viewer-facing label — the recorder only knows channel numbers. */
enum class CameraZone(val label: String) {
    ENTRANCE("Entrance"),
    OUTDOOR("Outdoor"),
    INDOOR("Indoor"),
}

/**
 * One camera, which on this system means one NVR channel.
 *
 * @param channel 1-based, and what goes in the RTSP URL.
 * @param enabled Cleared for a channel that is not wired up, so it stops being probed and leaves the wall.
 *   Kept rather than deleted so the name survives.
 */
data class Camera(
    val channel: Int,
    val name: String,
    val zone: CameraZone,
    val enabled: Boolean = true,
    val streamPreference: StreamPreference = StreamPreference.AUTO,
)

/**
 * Which stream a camera uses where several share the screen.
 *
 * [AUTO] is right for almost everyone and is what the automatic rule decides. The two explicit choices exist
 * because the automatic rule can be wrong in both directions: a recorder can advertise a sub-stream it never
 * sends, and a viewer with decoder headroom to spare may simply want the sharper picture.
 */
enum class StreamPreference {
    AUTO,
    MAIN,
    SUB,
}

/** Which encoder profile to pull from the recorder. */
enum class StreamQuality {
    /**
     * `subtype=1`, around 512 Kbps. What every multi-camera view uses: four simultaneous 1080p H.265 decodes
     * is more than most TV SoCs sustain, and exceeding them does not degrade gracefully.
     */
    SUB,

    /** `subtype=0`, 1080p. One camera on screen, where one decode is comfortable and detail is the point. */
    MAIN,
}
