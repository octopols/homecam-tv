package com.octopols.homecam.data

import java.net.URLEncoder
import java.util.Locale

/**
 * Builds the NVR's stream and snapshot URLs.
 *
 * Only three endpoint shapes exist on this NVR, all verified against the real device:
 *
 * ```
 * rtsp://user:pass@host:554/cam/realmonitor?channel=N&subtype=0|1
 * rtsp://user:pass@host:554/cam/playback?channel=N&starttime=...&endtime=...
 * http://user:pass@host/cgi-bin/snapshot.cgi?channel=N
 * ```
 *
 * Two things about this API bite hard and silently, so they're handled here once rather than at
 * every call site:
 *
 *  - **Credentials must be percent-encoded.** A password containing `@` — the userinfo delimiter —
 *    otherwise leaves the URL parsing with the tail of the password as the host, and the connection
 *    fails with a DNS error that looks nothing like an auth problem.
 *  - **Playback timestamps are `yyyy_MM_dd_HH_mm_ss`, in NVR local time.** Underscores, 24-hour, no
 *    zone suffix. ISO-8601, dashes, or a space before the time are all accepted by the URL parser
 *    and then silently return an empty stream, so this class is the only place that formats them.
 */
class StreamUrls(
    private val host: String,
    private val user: String,
    private val password: String,
    private val rtspPort: Int = DEFAULT_RTSP_PORT,
    private val httpPort: Int = DEFAULT_HTTP_PORT,
) {

    /** Live view. */
    fun live(channel: Int, quality: StreamQuality): String {
        val subtype = if (quality == StreamQuality.SUB) 1 else 0
        return "rtsp://${credentials()}@$host:$rtspPort" +
            "/cam/realmonitor?channel=$channel&subtype=$subtype"
    }

    /**
     * Recorded playback of a bounded window.
     *
     * The NVR streams the window and stops. There is no seek: this URL is not scrubbable in any
     * generic RTSP client, so the app moves through history by tearing down the player and opening a
     * new window rather than by seeking. See `RecordingsScreen` for how that's surfaced.
     */
    fun playback(channel: Int, start: NvrTimestamp, end: NvrTimestamp): String =
        "rtsp://${credentials()}@$host:$rtspPort" +
            "/cam/playback?channel=$channel&starttime=$start&endtime=$end"

    /**
     * Single JPEG frame.
     *
     * Used for card thumbnails and for liveness probing. Cheap enough to poll: one frame at a time
     * costs a fraction of holding an RTSP session open, which is what makes it possible to show ten
     * camera thumbnails without ten decoders.
     *
     * Credentials are *not* embedded here — the snapshot path goes through [DigestHttpClient], which
     * negotiates auth properly. Dahua firmware answers this endpoint with a Digest challenge.
     */
    fun snapshot(channel: Int): String =
        "http://$host:$httpPort/cgi-bin/snapshot.cgi?channel=$channel"

    /** Host and RTSP port, for the TCP reachability probe. */
    fun rtspEndpoint(): Pair<String, Int> = host to rtspPort

    /** Host and HTTP port. */
    fun httpEndpoint(): Pair<String, Int> = host to httpPort

    /** `user:pass`, percent-encoded for the URL userinfo component. */
    private fun credentials(): String = "${encode(user)}:${encode(password)}"

    private fun encode(value: String): String =
        // URLEncoder is form-encoding, which maps space to '+'. In a URL path or userinfo that '+'
        // is a literal plus, not a space, so it has to be corrected back to %20.
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    companion object {
        const val DEFAULT_RTSP_PORT = 554
        const val DEFAULT_HTTP_PORT = 80
    }
}

/**
 * A timestamp in the exact format the NVR's playback endpoint accepts.
 *
 * Wrapped in a type rather than passed as a `String` so a wrongly-formatted value can't reach the
 * URL builder — the failure mode it prevents is a silently empty stream, which is expensive to
 * diagnose from the TV.
 */
@JvmInline
value class NvrTimestamp(val formatted: String) {

    override fun toString(): String = formatted

    companion object {
        /**
         * @param year Four digits.
         * @param month 1-12.
         * @param day 1-31.
         */
        fun of(
            year: Int,
            month: Int,
            day: Int,
            hour: Int,
            minute: Int,
            second: Int,
        ): NvrTimestamp = NvrTimestamp(
            String.format(
                Locale.US,
                "%04d_%02d_%02d_%02d_%02d_%02d",
                year, month, day, hour, minute, second,
            ),
        )
    }
}
