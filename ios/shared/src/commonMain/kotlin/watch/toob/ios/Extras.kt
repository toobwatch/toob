package watch.toob.ios

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

internal class SegmentKind(val key: String, val color: Color)

internal val SegmentKinds = mapOf(
    "sponsor" to SegmentKind("toob_segment_sponsor", Color(0xFF00D400)), "selfpromo" to SegmentKind("toob_segment_selfpromo", Color(0xFFFFFF00)),
    "interaction" to SegmentKind("toob_segment_interaction", Color(0xFFCC00FF)), "intro" to SegmentKind("toob_segment_intro", Color(0xFF00FFFF)),
    "outro" to SegmentKind("toob_segment_outro", Color(0xFF0202ED)), "music_offtopic" to SegmentKind("toob_segment_music", Color(0xFFFF9900)),
)

internal fun Store.sponsorOn(): Boolean = get("sponsor") != "off"

internal fun Store.kindOn(category: String): Boolean = get("sponsor-$category") != "off"

internal fun Store.skippedKinds(): Set<String> = if (!sponsorOn()) emptySet() else SegmentKinds.keys.filterTo(HashSet()) { kindOn(it) }

internal class Branding(val title: String?, val imageUrl: String?)

internal class ServiceBusy : Exception()

internal class DeArrow(private val store: Store, private val fetch: suspend (String) -> Branding) {
    var enabled by mutableStateOf(store.get(KEY) == "on")
        private set
    private val known = LinkedHashMap<String, Branding>()
    private val pausedUntil = HashMap<String, Long>()
    private val slots = Semaphore(2)
    private val locks = List(32) { Mutex() }
    private val broken = mutableStateMapOf<String, Long>()
    private var blockedUntil = 0L
    private var failures = 0

    fun change(on: Boolean) {
        store.put(KEY, if (on) "on" else null)
        enabled = on
    }

    fun usable(videoId: String): Boolean = videoId !in broken

    fun imageFailed(videoId: String) {
        broken[videoId] = now() + BROKEN_MS
    }

    fun peek(videoId: String?): Branding? = if (enabled && videoId != null && usable(videoId)) known[videoId] else null

    suspend fun load(videoId: String, urgent: Boolean = false): Branding? {
        if (!enabled) return null
        if (now() >= (broken[videoId] ?: Long.MAX_VALUE)) broken.remove(videoId)
        known[videoId]?.let { return it }
        if (paused(videoId)) return null
        if (urgent) return request(videoId)
        delay(REST_MS)
        return locks[videoId.hashCode().mod(locks.size)].withLock {
            known[videoId] ?: slots.withPermit { if (enabled && !paused(videoId)) request(videoId) else null }
        }
    }

    private fun paused(videoId: String): Boolean = now() < blockedUntil || now() < (pausedUntil[videoId] ?: 0L)

    private fun pause(videoId: String, durationMs: Long) {
        if (pausedUntil.size >= MAX_KNOWN) pausedUntil.clear()
        pausedUntil[videoId] = now() + durationMs
    }

    private fun unreachable(videoId: String) {
        pause(videoId, RETRY_OFFLINE_MS)
        if (++failures >= MAX_FAILURES) {
            failures = 0
            blockedUntil = now() + BLOCK_OFFLINE_MS
        }
    }

    private suspend fun request(videoId: String): Branding? {
        try {
            val found = withTimeoutOrNull(TIMEOUT_MS) { fetch(videoId) }
            if (found == null) {
                unreachable(videoId)
                return null
            }
            failures = 0
            known[videoId] = found
            if (known.size > MAX_KNOWN) known.remove(known.keys.first())
            return found
        } catch (e: CancellationException) {
            throw e
        } catch (e: ServiceBusy) {
            blockedUntil = now() + BLOCK_BUSY_MS
        } catch (e: IOException) {
            unreachable(videoId)
        } catch (e: Exception) {
            pause(videoId, RETRY_UNKNOWN_MS)
        }
        return null
    }

    private companion object {
        const val KEY = "dearrow"
        const val MAX_KNOWN = 2_000
        const val MAX_FAILURES = 3
        const val REST_MS = 350L
        const val TIMEOUT_MS = 8_000L
        const val BROKEN_MS = 5 * 60_000L
        const val BLOCK_BUSY_MS = 60_000L
        const val BLOCK_OFFLINE_MS = 30_000L
        const val RETRY_OFFLINE_MS = 60_000L
        const val RETRY_UNKNOWN_MS = 30 * 60_000L
    }
}

internal val LocalDeArrow = staticCompositionLocalOf<DeArrow?> { null }

internal val VideoCard.calmId: String? get() = videoId.takeIf { browseId == null && !mix && it.length == 11 }

@Composable
internal fun rememberBranding(videoId: String?): Branding? {
    val source = LocalDeArrow.current ?: return null
    if (videoId == null || !source.enabled) return null
    var found by remember(videoId) { mutableStateOf(source.peek(videoId)) }
    LaunchedEffect(videoId) { if (found == null) found = source.load(videoId) }
    return found?.takeIf { source.usable(videoId) }
}

@Composable
internal fun shownTitle(card: VideoCard): String = rememberBranding(card.calmId)?.title ?: card.title

@Composable
internal fun CalmImage(
    videoId: String?, urls: List<String?>, contentDescription: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop,
    placeholder: Color = AppColors.SurfaceRaised, decodeWidth: Int = 480, decodeHeight: Int = 270, minWidth: Int = 0,
) {
    val better = rememberBranding(videoId)?.imageUrl
    val source = LocalDeArrow.current
    Box(modifier) {
        RemoteImage(urls, contentDescription, Modifier.fillMaxSize(), contentScale, placeholder, decodeWidth, decodeHeight, minWidth)
        if (better != null) RemoteImage(listOf(better), null, Modifier.fillMaxSize(), contentScale, Color.Transparent, decodeWidth, decodeHeight) { videoId?.let { source?.imageFailed(it) } }
    }
}

internal class SleepTimer {
    var mode by mutableIntStateOf(OFF)
        private set
    var secondsLeft by mutableLongStateOf(0L)
        private set
    var stopped by mutableStateOf(false)
        private set
    private var deadline = 0L
    private var playedAt = 0L
    private var halted = false

    fun watch(playing: Boolean, ended: Boolean): Boolean {
        if (due(playing, ended)) return true
        if (stopped && halted && playing) resume()
        else halted = stopped && (halted || !playing)
        return false
    }

    fun choose(value: Int, time: Long = now()) {
        mode = value
        stopped = false
        deadline = if (value > 0) time + value * 60_000L else 0L
        secondsLeft = if (value > 0) value * 60L else 0L
        playedAt = time
    }

    fun due(playing: Boolean, ended: Boolean, time: Long = now()): Boolean {
        if (mode == OFF) return false
        if (mode == END) {
            if (!ended) return false
            expire()
            return true
        }
        if (time < deadline) {
            secondsLeft = (deadline - time + 999) / 1000
            if (playing) playedAt = time
            return false
        }
        if (time - deadline > 5_000 && playedAt < deadline - 5_000) {
            mode = OFF
            return false
        }
        expire()
        return true
    }

    private fun expire() {
        halted = false
        mode = OFF
        secondsLeft = 0
        stopped = true
    }

    fun resume() {
        stopped = false
    }

    fun playerClosed() {
        if (mode == END) mode = OFF
        stopped = false
    }

    companion object {
        const val OFF = 0
        const val END = -1
        val MINUTES = listOf(15, 30, 45, 60, 90)
    }
}
