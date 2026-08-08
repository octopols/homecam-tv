package com.octopols.homecam.player

import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * How the picture is fitted to its container.
 *
 * Not a cosmetic choice — the two modes are right in different places, and using one everywhere produces a
 * visible defect in the other's territory.
 */
enum class VideoFillMode {
    /**
     * Force a 16:9 display aspect.
     *
     * Correct wherever the container is *itself* 16:9, which is every wall tile. It also un-squeezes this
     * recorder's anamorphic 704x576 sub-stream back to the scene's real proportions, so it is the only correct
     * mode for sub-stream sources regardless of container.
     */
    Widescreen,

    /**
     * Scale until the container is covered, cropping the overflow.
     *
     * For containers that are *not* 16:9 — the Live backdrop sits below the nav strip, so its box is roughly
     * 2.03:1, and forcing 16:9 into it pillarboxed the video with black bars either side. Filling crops a sliver
     * off the top and bottom instead, which on a wide-angle camera view costs nothing anyone misses.
     *
     * Only safe for sources whose coded aspect is already correct — i.e. the main stream, not the anamorphic
     * sub-stream, because this mode honours the source's own ratio rather than overriding it.
     */
    FillCrop,
}

/** What the player is doing, so the UI can show the right thing over the surface. */
sealed interface PlaybackState {

    /** Connecting or buffering. */
    data object Connecting : PlaybackState

    /** Frames are arriving. */
    data object Playing : PlaybackState

    /** The stream ended by itself. Expected for a bounded playback window; a fault for live. */
    data object Ended : PlaybackState

    /** Failed. [attempt] counts retries so the UI can say "retrying", not just "error". */
    data class Failed(val attempt: Int) : PlaybackState

    /**
     * The stream opened and is running, but no video track ever arrived.
     *
     * Distinct from [Failed] because nothing went wrong at the transport level — the recorder can advertise a
     * sub-stream in its encoder config, accept the RTSP session, and then send audio only. That is
     * indistinguishable from a healthy stream until the video fails to turn up, so it can only be detected by
     * waiting, and it is the one fault a caller can fix by asking for a different stream.
     */
    data object NoVideo : PlaybackState
}

/**
 * Renders one RTSP stream with libVLC.
 *
 * **Why libVLC and not Media3.** Dahua RTSP, and H.265 especially, is not handled dependably by
 * ExoPlayer/Media3 — streams open then stall, or never negotiate at all. libVLC handles both
 * reliably. It costs a much larger APK, and that is a trade this app accepts, because the smaller
 * option doesn't work.
 *
 * Callers **must** wrap this in `key(url, rate) { ... }` — the rate too, not just the URL. Decoder options are
 * fixed when the media is created, and above 1x the media is built to skip to keyframes, so a speed change has to
 * rebuild the player. Keying on the URL alone left the old decoder settings in place and the new speed inert.
 * The player is built once per composition with the
 * URL baked into its media, so without the key, switching cameras would leave the previous stream
 * running behind a new label.
 *
 * @param url RTSP URL, credentials included.
 * @param audioEnabled Toggles volume rather than the audio module, so muting doesn't require tearing
 *   the stream down and re-establishing it.
 * @param cachingMs Network buffer, read once when the player is created. Changing it in Settings
 *   applies the next time a player is opened, which is why the setting screen says so.
 * @param paused Only meaningful for recorded playback, which is why it defaults to false. Pausing a *live*
 *   stream achieves nothing useful — the camera keeps seeing things regardless, so all a pause does is put
 *   the display behind reality, which on a security wall is the opposite of what it is for. Recorded footage
 *   is a fixed window, so pausing that is exactly what a viewer expects.
 * @param onStateChanged Reports [PlaybackState] transitions.
 */
@Composable
fun VlcVideoView(
    url: String,
    modifier: Modifier = Modifier,
    audioEnabled: Boolean = false,
    cachingMs: Int = DEFAULT_CACHING_MS,
    paused: Boolean = false,
    /**
     * Playback rate. 1.0 is normal speed.
     *
     * Only meaningful for recorded playback. Speeding up a *live* stream is incoherent — the camera produces
     * frames at its own rate and there is nothing buffered ahead to consume faster.
     */
    rate: Float = 1f,
    fillMode: VideoFillMode = VideoFillMode.Widescreen,
    onStateChanged: (PlaybackState) -> Unit = {},
    /**
     * Milliseconds into the current media, as libVLC reports them.
     *
     * For recorded playback this is what lets the clock show the *footage's* time rather than where the viewer
     * last left the scrub marker — the two diverge the moment playback runs on.
     */
    onPositionChanged: (Long) -> Unit = {},
) {
    val context = LocalContext.current
    val state = remember { mutableStateOf<PlaybackState>(PlaybackState.Connecting) }
    val attempts = remember { mutableStateOf(0) }
    val latestCallback = rememberUpdatedState(onStateChanged)
    val latestPosition = rememberUpdatedState(onPositionChanged)

    val libVlc = remember { LibVLC(context, vlcOptions(cachingMs)) }
    val player = remember { MediaPlayer(libVlc) }
    val started = remember { mutableStateOf(false) }
    val hasVideo = remember { mutableStateOf(false) }

    // Reported from a composition-side effect rather than inside the VLC callback, so the caller is
    // never invoked on libVLC's own thread.
    LaunchedEffect(state.value) { latestCallback.value(state.value) }

    LaunchedEffect(audioEnabled) {
        player.volume = if (audioEnabled) FULL_VOLUME else MUTED_VOLUME
    }

    // Rate is applied on change and re-applied once frames are flowing, because libVLC discards a rate set
    // before playback starts and resets it to 1.0 on new media.
    //
    // **This does not make a Dahua archive stream play faster, and it is not how fast-forward is implemented.**
    // Measured against the real recorder: 60 seconds of footage takes 60 seconds to transfer with no decoding at
    // all. The recorder paces playback at exactly realtime, so raising the rate just drains libVLC's buffer and
    // then waits on the network. Fast-forward is done by requesting later windows — see `PlaybackScreen`. The
    // parameter stays because it is correct for any source that *is* rate-controllable, and the log makes it
    // obvious when a rate is accepted but has no effect.
    LaunchedEffect(rate, state.value) {
        if (state.value != PlaybackState.Playing) return@LaunchedEffect
        runCatching {
            player.rate = rate
            val applied = player.rate
            if (kotlin.math.abs(applied - rate) > RATE_EPSILON) {
                Log.w(TAG, "Rate $rate requested but player reports $applied")
            } else {
                Log.i(TAG, "Rate applied: $applied")
            }
        }.onFailure { Log.w(TAG, "Rate change failed: ${it.message}") }
    }

    // Guarded by isPlaying so this can't fight the initial start() in the AndroidView factory, which has
    // already begun playing by the time this effect first runs.
    LaunchedEffect(paused) {
        runCatching {
            if (paused) {
                if (player.isPlaying) player.pause()
            } else {
                if (!player.isPlaying) player.play()
            }
        }.onFailure { Log.w(TAG, "Pause toggle: ${it.message}") }
    }

    // A session that is running but has produced no picture. Waiting is the only way to tell: the video track
    // simply never arrives, and nothing reports an error.
    LaunchedEffect(started.value, hasVideo.value) {
        if (!started.value || hasVideo.value) return@LaunchedEffect
        delay(NO_VIDEO_TIMEOUT_MS)
        if (!hasVideo.value) state.value = PlaybackState.NoVideo
    }

    // Retry loop. A camera wall runs unattended for days, so a stream that drops has to come back on
    // its own — one that needs a button press after every Wi-Fi blip is one nobody trusts. Backoff is
    // capped rather than unbounded, so a camera that gets plugged back in is picked up in seconds.
    LaunchedEffect(state.value) {
        val failure = state.value as? PlaybackState.Failed ?: return@LaunchedEffect
        delay((RETRY_BASE_MS * failure.attempt).coerceAtMost(RETRY_MAX_MS))
        runCatching { start(player, libVlc, url, cachingMs, fillMode, rate) }
            .onFailure { Log.w(TAG, "Retry failed: ${it.message}") }
    }

    DisposableEffect(Unit) {
        player.setEventListener(
            MediaPlayer.EventListener { event ->
                when (event.type) {
                    // Vout, not Playing, is what proves there is a picture. Playing only says the session is
                    // running, which an audio-only stream also satisfies.
                    MediaPlayer.Event.Vout -> {
                        attempts.value = 0
                        hasVideo.value = true
                        state.value = PlaybackState.Playing
                    }

                    MediaPlayer.Event.Playing -> started.value = true

                    MediaPlayer.Event.Buffering -> {
                        // Buffering fires continuously on a healthy stream too, so only a genuine
                        // stall — an unfilled buffer while not already playing — is worth reporting.
                        if (event.buffering < FULLY_BUFFERED &&
                            state.value !is PlaybackState.Playing
                        ) {
                            state.value = PlaybackState.Connecting
                        }
                    }

                    MediaPlayer.Event.EncounteredError -> {
                        attempts.value += 1
                        state.value = PlaybackState.Failed(attempts.value)
                    }

                    MediaPlayer.Event.TimeChanged -> latestPosition.value(event.timeChanged)

                    MediaPlayer.Event.EndReached -> state.value = PlaybackState.Ended
                }
            },
        )

        onDispose {
            player.setEventListener(null)
            runCatching {
                player.stop()
                player.detachViews()
                player.release()
                libVlc.release()
            }.onFailure { Log.w(TAG, "Teardown: ${it.message}") }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            VLCVideoLayout(viewContext).also { layout ->
                player.attachViews(layout, null, false, false)
                player.volume = if (audioEnabled) FULL_VOLUME else MUTED_VOLUME
                start(player, libVlc, url, cachingMs, fillMode, rate)
                // Re-asserted after attach as well as in start(): the scale type applies to the attached
                // surface, and setting it before a surface exists is silently dropped on some builds.
                player.videoScale = fillMode.toScaleType()
            }
        },
    )
}

/**
 * Holder for playback state, for callers that want to overlay a spinner or an error message.
 *
 * Pass its setter as `onStateChanged` and read `.value` in the overlay.
 */
@Composable
fun rememberPlaybackState(): MutableState<PlaybackState> =
    remember { mutableStateOf<PlaybackState>(PlaybackState.Connecting) }

/**
 * Points [player] at [url] and starts it. Also the retry path, so it must be safe to call twice.
 *
 * **The aspect-ratio line is the fix for the "squeezed into an almost square frame" problem, and it is not
 * a cosmetic override — it is geometrically correct.**
 *
 * This NVR encodes its sub-streams at 704x576. That is 1.22:1, which is very nearly square, and it is what
 * the player was faithfully displaying: a 16:9 scene squashed into a 4:3-era D1 raster with non-square
 * pixels. Honouring the coded resolution meant showing tall, narrow, distorted video with wide black bars
 * either side of it. Forcing the display aspect to 16:9 stretches those non-square pixels back to square,
 * which restores the scene's real proportions *and* fills a 16:9 tile edge to edge with nothing left over.
 *
 * `SURFACE_16_9` is used rather than `SURFACE_FILL` because fill would stretch whatever arrives to whatever
 * shape the tile happens to be — correct today by luck, wrong the moment a layout changes. `SURFACE_16_9`
 * states the intent: these are 16:9 cameras, present them as such.
 */
private fun start(
    player: MediaPlayer,
    libVlc: LibVLC,
    url: String,
    cachingMs: Int,
    fillMode: VideoFillMode,
    rate: Float,
) {
    player.stop()
    player.videoScale = fillMode.toScaleType()
    val media = Media(libVlc, Uri.parse(url)).apply {
        // Hardware decoding, without forcing it: forcing makes libVLC fail outright instead of
        // falling back to software on a stream the SoC can't take, and this NVR mixes H.264 and
        // H.265 across channels.
        setHWDecoderEnabled(true, false)
        addOption(":network-caching=$cachingMs")
        addOption(":rtsp-tcp")
    }
    player.media = media
    // The player retains the media; releasing our reference here is what prevents a leak per
    // reconnect, and there are a lot of reconnects over a week of uptime.
    media.release()
    player.play()
}

/**
 * libVLC init options. Each one is load-bearing:
 *
 *  - `--rtsp-tcp` — over UDP, a Wi-Fi hop drops packets and produces the smeared, green-blocked
 *    frames people mistake for a failing camera. TCP costs a little latency and fixes it.
 *  - `--network-caching` — the latency-versus-jitter trade-off, surfaced as a setting.
 *  - `--drop-late-frames` / `--skip-frames` — on live surveillance a late frame is worthless; showing
 *    *now* beats showing every frame. Without these, one hiccup leaves the stream permanently behind
 *    real time instead of catching up.
 *  - `--clock-jitter=0` / `--clock-synchro=0` — stops libVLC re-deriving a clock from RTP timestamps,
 *    which these cameras generate loosely enough to cause periodic stutter.
 *  - `--no-spu` — there is no subtitle track; skipping the module saves work per stream, which adds
 *    up across nine tiles.
 */
private fun vlcOptions(cachingMs: Int): ArrayList<String> = arrayListOf(
    "--rtsp-tcp",
    "--network-caching=$cachingMs",
    "--drop-late-frames",
    "--skip-frames",
    "--clock-jitter=0",
    "--clock-synchro=0",
    "--no-spu",
)

private fun VideoFillMode.toScaleType(): MediaPlayer.ScaleType = when (this) {
    VideoFillMode.Widescreen -> MediaPlayer.ScaleType.SURFACE_16_9
    VideoFillMode.FillCrop -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
}

private const val TAG = "VlcVideoView"
private const val DEFAULT_CACHING_MS = 300
private const val FULL_VOLUME = 100
private const val MUTED_VOLUME = 0
private const val FULLY_BUFFERED = 100f
private const val RATE_EPSILON = 0.01f

/**
 * How long a running session may produce no picture before it counts as having none.
 *
 * Long enough to clear a slow first keyframe on a busy recorder, short enough that a wall tile does not sit
 * blank while the viewer wonders whether the camera is dead.
 */
private const val NO_VIDEO_TIMEOUT_MS = 6_000L

private const val RETRY_BASE_MS = 1_500L
private const val RETRY_MAX_MS = 8_000L
