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
import java.util.Calendar
import java.util.Locale

/** One stretch of footage that exists on the disk. */
data class RecordedSegment(
    val startMillis: Long,
    val endMillis: Long,
    /** `Timing` for scheduled/continuous, `Event` for motion-triggered. Drives the timeline's colour. */
    val kind: String,
) {
    val durationMillis: Long get() = endMillis - startMillis

    val isEvent: Boolean get() = kind.equals("Event", ignoreCase = true)
}

/** What the timeline knows about one channel on one day. */
data class DayCoverage(
    val channel: Int,
    val dayStartMillis: Long,
    val segments: List<RecordedSegment>,
    val loading: Boolean,
    val failed: Boolean,
) {
    /** Where in the day a millisecond falls, 0..1 — the timeline's coordinate system. */
    fun fractionOf(millis: Long): Float =
        ((millis - dayStartMillis).toFloat() / DAY_MILLIS).coerceIn(0f, 1f)

    companion object {
        const val DAY_MILLIS = 24L * 60 * 60 * 1000

        fun empty(channel: Int, dayStartMillis: Long, loading: Boolean = true) = DayCoverage(
            channel = channel,
            dayStartMillis = dayStartMillis,
            segments = emptyList(),
            loading = loading,
            failed = false,
        )
    }
}

/**
 * Asks the recorder what footage actually exists, so the timeline shows truth rather than an assumption.
 *
 * **Why this exists.** A scrub bar that shows a uniform band across 24 hours is a claim: that every moment
 * is recorded. On a single-disk recorder set to overwrite, that claim is wrong at the edges of retention and
 * wrong after any outage — and a security app that quietly implies footage exists where it does not is worse
 * than one with no timeline at all. The recorder can be asked directly, so it is.
 *
 * The protocol is Dahua's `mediaFileFind.cgi`, which is stateful and needs handling with some care:
 *
 *  1. `action=factory.create` returns an object id.
 *  2. `action=findFile` with the channel and time window primes it.
 *  3. `action=findNextFile&count=N` pages results.
 *  4. `action=destroy` releases the object — **not optional.** The recorder allows only a handful of live
 *     finder objects, and leaking them makes every later query fail until it reboots. The destroy call is in
 *     a `finally`.
 *
 * Two firmware quirks worth recording, both found by testing against the real unit:
 *  - `condition.Channel` is **1-based** in the request, while `items[].Channel` comes back **0-based**.
 *  - Adding `condition.Types[0]=dav` makes the query return nothing at all, so the type filter is omitted
 *    and the results are filtered locally instead.
 */
class RecordingIndex(
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope,
) {

    private val state = MutableStateFlow<Map<String, DayCoverage>>(emptyMap())

    val coverage: StateFlow<Map<String, DayCoverage>> get() = state.asStateFlow()

    private var job: Job? = null

    private val retention = MutableStateFlow<Int?>(null)

    /** How many days back the recorder actually holds, or null until it has been asked. */
    val retentionDays: StateFlow<Int?> get() = retention.asStateFlow()

    fun key(channel: Int, dayStartMillis: Long): String = "$channel@$dayStartMillis"

    /**
     * Loads coverage for one channel and day, unless it is already known.
     *
     * Results are cached by channel and day and never re-fetched, because a past day's footage does not
     * change. Today's does, but not fast enough to matter inside one sitting — and re-querying on every
     * timeline nudge would hammer a recorder that is simultaneously writing four streams to disk.
     */
    fun load(channel: Int, dayStartMillis: Long, force: Boolean = false) {
        val cacheKey = key(channel, dayStartMillis)
        val existing = state.value[cacheKey]
        if (!force && existing != null && !existing.loading && !existing.failed) return

        state.value = state.value + (cacheKey to DayCoverage.empty(channel, dayStartMillis))

        job = scope.launch(Dispatchers.IO) {
            val segments = query(channel, dayStartMillis)
            state.value = state.value + (
                cacheKey to DayCoverage(
                    channel = channel,
                    dayStartMillis = dayStartMillis,
                    segments = segments ?: emptyList(),
                    loading = false,
                    failed = segments == null,
                )
                )
        }
    }

    /**
     * Finds the oldest recording the disk still holds, which is what the date picker's range should be.
     *
     * Retention is the recorder's business — it is set by disk size, bitrate and overwrite policy, none of
     * which the app controls or should. Asking for the earliest file is the only honest way to know, and the
     * finder returns ascending, so one page of one result answers it.
     */
    fun loadRetention() {
        scope.launch(Dispatchers.IO) {
            val oldest = queryOldest() ?: return@launch
            val days = (System.currentTimeMillis() - oldest) / DayCoverage.DAY_MILLIS
            retention.value = (days.toInt() + 1).coerceIn(1, MAX_RETENTION_DAYS)
        }
    }

    private fun queryOldest(): Long? {
        val settings = settingsStore.current
        val channel = settings.enabledCameras.firstOrNull()?.channel ?: return null
        val client = DigestHttpClient(user = settings.user, password = settings.password)
        val (host, port) = settings.streamUrls().httpEndpoint()
        val base = "http://$host:$port/cgi-bin/mediaFileFind.cgi"

        val objectId = client.get("$base?action=factory.create")
            ?.toString(Charsets.UTF_8)
            ?.substringAfter("result=", "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null

        return try {
            val now = System.currentTimeMillis()
            val primed = client.get(
                "$base?action=findFile&object=$objectId" +
                    "&condition.Channel=$channel" +
                    "&condition.StartTime=${urlTime(now - MAX_RETENTION_DAYS * DayCoverage.DAY_MILLIS)}" +
                    "&condition.EndTime=${urlTime(now)}",
            )?.toString(Charsets.UTF_8)?.trim()
            if (primed == null || !primed.startsWith("OK")) return null

            client.get("$base?action=findNextFile&object=$objectId&count=1")
                ?.let { parsePage(it.toString(Charsets.UTF_8)) }
                ?.minByOrNull { it.startMillis }
                ?.startMillis
        } finally {
            client.get("$base?action=destroy&object=$objectId")
        }
    }

    private fun query(channel: Int, dayStartMillis: Long): List<RecordedSegment>? {
        val settings = settingsStore.current
        val client = DigestHttpClient(user = settings.user, password = settings.password)
        val (host, port) = settings.streamUrls().httpEndpoint()
        val base = "http://$host:$port/cgi-bin/mediaFileFind.cgi"

        val objectId = client.get("$base?action=factory.create")
            ?.toString(Charsets.UTF_8)
            ?.substringAfter("result=", "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null

        try {
            val start = urlTime(dayStartMillis)
            val end = urlTime(dayStartMillis + DayCoverage.DAY_MILLIS - 1000)
            val primed = client.get(
                "$base?action=findFile&object=$objectId" +
                    "&condition.Channel=$channel" +
                    "&condition.StartTime=$start" +
                    "&condition.EndTime=$end",
            )?.toString(Charsets.UTF_8)?.trim()

            if (primed == null || !primed.startsWith("OK")) {
                Log.w(TAG, "findFile refused for ch$channel: $primed")
                return null
            }

            val segments = mutableListOf<RecordedSegment>()
            // Paged rather than asking for everything at once: continuous recording produces roughly one
            // file per hour, so a day is ~24, but an event-heavy day can be far more and a single huge
            // response is where this endpoint starts timing out.
            repeat(MAX_PAGES) {
                val page = client.get("$base?action=findNextFile&object=$objectId&count=$PAGE_SIZE")
                    ?.toString(Charsets.UTF_8)
                    ?: return@repeat
                val parsed = parsePage(page)
                segments += parsed
                if (parsed.size < PAGE_SIZE) return@repeat
            }
            return segments.sortedBy { it.startMillis }
        } finally {
            // Always released, including on an early return above.
            client.get("$base?action=destroy&object=$objectId")
        }
    }

    private fun parsePage(body: String): List<RecordedSegment> {
        val fields = mutableMapOf<Int, MutableMap<String, String>>()
        body.lineSequence().forEach { line ->
            val match = ITEM_LINE.find(line) ?: return@forEach
            val index = match.groupValues[1].toIntOrNull() ?: return@forEach
            fields.getOrPut(index) { mutableMapOf() }[match.groupValues[2]] = match.groupValues[3].trim()
        }

        return fields.values.mapNotNull { item ->
            val start = parseTime(item["StartTime"]) ?: return@mapNotNull null
            val end = parseTime(item["EndTime"]) ?: return@mapNotNull null
            if (end <= start) return@mapNotNull null
            RecordedSegment(
                startMillis = start,
                endMillis = end,
                kind = item["Flags[0]"] ?: item["Type"] ?: "Timing",
            )
        }
    }

    /** `2026-08-07 00:00:00`, URL-encoded. The recorder rejects anything else, silently. */
    private fun urlTime(millis: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d%%20%02d:%02d:%02d",
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
            c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND),
        )
    }

    private fun parseTime(value: String?): Long? {
        if (value == null) return null
        val m = TIME.find(value) ?: return null
        val (y, mo, d, h, mi, s) = m.destructured
        return Calendar.getInstance().apply {
            clear()
            set(y.toInt(), mo.toInt() - 1, d.toInt(), h.toInt(), mi.toInt(), s.toInt())
        }.timeInMillis
    }

    private companion object {
        const val TAG = "RecordingIndex"
        const val PAGE_SIZE = 64
        const val MAX_PAGES = 8
        const val MAX_RETENTION_DAYS = 365
        val ITEM_LINE = Regex("""items\[(\d+)]\.([A-Za-z0-9\[\]]+)=(.*)""")
        val TIME = Regex("""(\d{4})-(\d{2})-(\d{2})[ T](\d{2}):(\d{2}):(\d{2})""")
    }
}
