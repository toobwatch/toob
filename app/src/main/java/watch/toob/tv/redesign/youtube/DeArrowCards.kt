package watch.toob.tv.redesign.youtube

import android.content.Context
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import watch.toob.common.app.models.data.Video
import watch.toob.common.prefs.DeArrowData
import watch.toob.common.prefs.common.DataChangeBase
import watch.toob.youtubeapi.service.YouTubeServiceManager

internal object DeArrowCards : DataChangeBase.OnDataChange {
    class Branding(val title: String?, val imageUrl: String?)

    private const val MAX_KNOWN = 2_000
    private const val PARALLEL = 2
    private const val LOCKS = 32
    private const val RETRY_UNKNOWN_MS = 30 * 60_000L
    private const val RETRY_OFFLINE_MS = 60_000L
    private const val VIDEO_ID_LENGTH = 11

    var titles by mutableStateOf(false)
        private set
    var images by mutableStateOf(false)
        private set
    val active: Boolean get() = titles || images

    private var data: DeArrowData? = null
    private val known = LruCache<String, Branding>(MAX_KNOWN)
    private val pausedUntil = LruCache<String, Long>(MAX_KNOWN)
    private val loadedImages = LruCache<String, Boolean>(MAX_KNOWN)
    private val slots = Semaphore(PARALLEL)
    private val locks = List(LOCKS) { Mutex() }

    fun attach(context: Context) {
        if (data == null) data = DeArrowData.instance(context.applicationContext).also { it.setOnChange(this) }
        onDataChange()
    }

    override fun onDataChange() {
        titles = data?.isReplaceTitlesEnabled == true
        images = data?.isReplaceThumbnailsEnabled == true
    }

    fun peek(videoId: String): Branding? = if (active) known.get(videoId) else null

    fun isImageLoaded(url: String): Boolean = loadedImages.get(url) == true

    fun markImageLoaded(url: String) {
        loadedImages.put(url, true)
    }

    fun apply(video: Video): Boolean {
        val branding = OriginalTitles.idOf(video)?.let(::peek) ?: return false
        if (images && branding.imageUrl != null) video.altCardImageUrl = branding.imageUrl
        if (!titles || branding.title == null) return false
        video.deArrowTitle = branding.title
        return true
    }

    suspend fun load(videoId: String): Branding? {
        if (!active || videoId.length != VIDEO_ID_LENGTH) return null
        known.get(videoId)?.let { return it }
        return locks[videoId.hashCode().mod(LOCKS)].withLock {
            known.get(videoId) ?: if (isPaused(videoId)) null else slots.withPermit { request(videoId) }?.also { known.put(videoId, it) }
        }
    }

    private fun isPaused(videoId: String): Boolean = SystemClock.elapsedRealtime() < (pausedUntil.get(videoId) ?: 0L)

    private fun pause(videoId: String, durationMs: Long) {
        pausedUntil.put(videoId, SystemClock.elapsedRealtime() + durationMs)
    }

    private suspend fun request(videoId: String): Branding? = suspendCancellableCoroutine { cont ->
        val disposable = YouTubeServiceManager.instance().mediaItemService.getDeArrowDataObserve(videoId).subscribe(
            { found ->
                val branding = Branding(found.title?.trim()?.ifEmpty { null }, found.thumbnailUrl?.ifBlank { null })
                if (cont.isActive) cont.resume(branding)
            },
            { error ->
                pause(videoId, if (error is IOException || error.cause is IOException) RETRY_OFFLINE_MS else RETRY_UNKNOWN_MS)
                if (cont.isActive) cont.resume(null)
            },
            { if (cont.isActive) cont.resume(null) },
        )
        cont.invokeOnCancellation { disposable.dispose() }
    }
}
