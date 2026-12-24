package watch.toob.tv.redesign.youtube

import android.content.Context
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import watch.toob.common.app.models.data.Video
import watch.toob.common.prefs.MainUIData
import watch.toob.common.prefs.common.DataChangeBase
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.youtubeapi.service.YouTubeServiceManager

internal object OriginalTitles : DataChangeBase.OnDataChange {
    private const val MAX_TITLES = 2_000
    private const val MAX_FAILURES = 500
    private const val PARALLEL = 2
    private const val LOCKS = 32
    private const val RETRY_AFTER_MS = 5 * 60_000L
    private const val VIDEO_ID_LENGTH = 11

    var enabled by mutableStateOf(false)
        private set

    private var data: MainUIData? = null
    private val titles = LruCache<String, String>(MAX_TITLES)
    private val failures = LruCache<String, Long>(MAX_FAILURES)
    private val slots = Semaphore(PARALLEL)
    private val locks = List(LOCKS) { Mutex() }

    fun attach(context: Context) {
        if (data == null) data = MainUIData.instance(context.applicationContext).also { it.setOnChange(this) }
        onDataChange()
    }

    override fun onDataChange() {
        enabled = data?.isUnlocalizedTitlesEnabled == true
    }

    fun peek(videoId: String): String? = if (enabled) titles.get(videoId) else null

    fun idOf(video: Video): String? = video.videoId?.takeIf { it.length == VIDEO_ID_LENGTH && !video.isMix && video.itemType != MediaItem.TYPE_PLAYLIST }

    fun apply(video: Video): Boolean {
        val title = idOf(video)?.let(::peek) ?: return false
        video.deArrowTitle = title
        return true
    }

    suspend fun load(videoId: String): String? {
        if (!enabled || videoId.length != VIDEO_ID_LENGTH) return null
        titles.get(videoId)?.let { return it }
        return locks[videoId.hashCode().mod(LOCKS)].withLock {
            titles.get(videoId) ?: if (failedRecently(videoId)) null else slots.withPermit { request(videoId) }.also { title ->
                if (title != null) titles.put(videoId, title) else failures.put(videoId, SystemClock.elapsedRealtime())
            }
        }
    }

    private fun failedRecently(videoId: String): Boolean {
        val at = failures.get(videoId) ?: return false
        return SystemClock.elapsedRealtime() - at < RETRY_AFTER_MS
    }

    private suspend fun request(videoId: String): String? = suspendCancellableCoroutine { cont ->
        val disposable = YouTubeServiceManager.instance().mediaItemService.getUnlocalizedTitleObserve(videoId).subscribe(
            { title -> if (cont.isActive) cont.resume(title?.trim()?.ifEmpty { null }) },
            { if (cont.isActive) cont.resume(null) },
            { if (cont.isActive) cont.resume(null) },
        )
        cont.invokeOnCancellation { disposable.dispose() }
    }
}
