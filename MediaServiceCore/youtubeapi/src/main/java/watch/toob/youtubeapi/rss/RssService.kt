package watch.toob.youtubeapi.rss

import android.os.SystemClock
import watch.toob.googlecommon.common.helpers.ServiceHelper
import watch.toob.mediaserviceinterfaces.data.MediaGroup
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.youtubeapi.browse.v2.BrowseService2
import watch.toob.youtubeapi.browse.v2.BrowseService2Wrapper
import watch.toob.youtubeapi.app.nsigsolver.common.YouTubeInfoExtractor
import watch.toob.youtubeapi.common.models.impl.mediagroup.MediaGroupOptions
import watch.toob.youtubeapi.service.YouTubeSignInService
import watch.toob.youtubeapi.service.data.YouTubeMediaGroup
import watch.toob.youtubeapi.service.data.YouTubeMediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

internal object RssService {
    private const val RSS_URL: String = "https://www.youtube.com/feeds/videos.xml?channel_id="
    private const val MAX_ITEMS = 1_000
    private const val MAX_PARALLEL = 8
    private const val MAX_KEPT = 1_000
    private const val FIRST_BLOCK = 8
    private const val LARGEST_BLOCK = 64
    private const val NEAR_CHANNELS = 100
    private const val FAR_ITEMS = 5
    private const val KEEP_MS = 3 * 60_000L
    private const val KEEP_FAR_MS = 30 * 60_000L
    private const val RETRY_MS = 700L
    private const val WATCHED_PERCENT = 80
    private const val RECENT_MS = 30 * 24 * 60 * 60_000L

    private class Kept(val items: List<MediaItem>, val loadedAt: Long)

    private val mKept = ConcurrentHashMap<String, Kept>()

    @Volatile
    private var mKeptSigned = false

    @JvmStatic
    @JvmOverloads
    fun getFeed(vararg channelIds: String, type: Int = -1, strict: Boolean = false): MediaGroup? {
        val ids = channelIds.distinct()
        prepare(ids)
        val feeds = try {
            fetchFeeds(ids, 0)
        } catch (e: InterruptedException) {
            e.printStackTrace()
            return null
        }

        if (strict && ids.isNotEmpty() && feeds.all { it == null }) {
            throw IllegalStateException("No channel feed could be loaded")
        }

        return createGroup(feeds.filterNotNull().flatten(), type)
    }

    @JvmStatic
    fun loadFeed(channelIds: List<String>, type: Int, onBlock: (MediaGroup) -> Boolean) {
        val ids = channelIds.distinct()
        prepare(ids)
        val items = ArrayList<MediaItem>()
        var isLoaded = false
        var start = 0
        var size = FIRST_BLOCK

        while (start < ids.size) {
            val end = minOf(start + size, ids.size)
            val feeds = fetchFeeds(ids.subList(start, end), start)
            isLoaded = isLoaded || feeds.any { it != null }

            if (!isLoaded) {
                throw IllegalStateException("No channel feed could be loaded")
            }

            feeds.forEach { if (it != null) items += it }

            if (!onBlock(createGroup(items, type))) {
                return
            }

            start = end
            size = minOf(size * 2, LARGEST_BLOCK)
        }
    }

    private fun createGroup(items: List<MediaItem>, type: Int): MediaGroup = YouTubeMediaGroup(type).apply {
        mediaItems = withoutHidden(items, type).sortedByDescending { it.publishedDate }.distinctBy { it.videoId }.take(MAX_ITEMS).toMutableList()
    }

    private fun withoutHidden(items: List<MediaItem>, type: Int): List<MediaItem> {
        if (type == -1) {
            return items
        }

        val options = MediaGroupOptions.create(type)

        return items.filterNot {
            options.removeShorts && it.isShorts
                    || options.removeLive && it.isLive
                    || options.removeUpcoming && it.isUpcoming
                    || options.removeWatched && it.percentWatched > WATCHED_PERCENT && !it.isLive
        }
    }

    private fun prepare(channelIds: List<String>) {
        val signed = isSigned()

        if (mKeptSigned != signed) {
            mKeptSigned = signed
            mKept.clear()
        }

        if (mKept.size > MAX_KEPT) {
            val wanted = channelIds.toSet()
            mKept.entries.removeAll { it.key !in wanted }
        }
    }

    private fun fetchFeeds(channelIds: List<String>, position: Int): List<List<MediaItem>?> = runBlocking {
        val slots = Semaphore(MAX_PARALLEL)

        channelIds.mapIndexed { index, channelId ->
            async { slots.withPermit { fetchFeed(channelId, position + index < NEAR_CHANNELS) } }
        }.awaitAll()
    }

    private suspend fun fetchFeed(channelId: String, isNear: Boolean): List<MediaItem>? = withContext(Dispatchers.IO) {
        val kept = mKept[channelId]
        val now = SystemClock.elapsedRealtime()

        if (kept != null && now - kept.loadedAt < if (isNear) KEEP_MS else KEEP_FAR_MS) {
            return@withContext kept.items
        }

        val loaded = download(channelId) ?: return@withContext kept?.items
        val result = if (isNear) loaded else loaded.take(FAR_ITEMS)

        try {
            syncWithChannel(channelId, result, kept?.items.orEmpty(), isNear)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }

        mKept[channelId] = Kept(result, now)
        result
    }

    private suspend fun download(channelId: String): List<MediaItem>? = try {
        downloadOnce(channelId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e.printStackTrace()
        delay(RETRY_MS)
        try {
            downloadOnce(channelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private suspend fun downloadOnce(channelId: String): List<MediaItem> {
        val rssContent = YouTubeInfoExtractor.downloadWebpage(RSS_URL + channelId)
        val items = YouTubeRssParser(Helpers.toStream(rssContent)).parse()
        items.forEach { (it as? YouTubeMediaItem)?.description = null }
        return items.sortedByDescending { it.publishedDate }
    }

    private fun syncWithChannel(channelId: String, items: List<MediaItem>, known: List<MediaItem>, isNear: Boolean) {
        if (!isSigned()) {
            describe(items, known.filter { it.durationMs > 0 && !it.isLive && !it.isUpcoming })
        }

        val unknown = items.filter { !it.isShorts && it.durationMs <= 0 }

        if (unknown.isEmpty() || !isNear && unknown.none(::isRecent)) {
            return
        }

        val service = getBrowseService2()
        val missing = describe(unknown, service.getChannelVideosAll(channelId)?.mediaItems.orEmpty())

        if (missing.any(::isRecent)) {
            describe(missing, service.getChannelLive(channelId, MediaGroup.TYPE_UNDEFINED)?.mediaItems.orEmpty())
        }
    }

    private fun isRecent(item: MediaItem): Boolean = System.currentTimeMillis() - item.publishedDate < RECENT_MS

    private fun describe(items: List<MediaItem>, sources: List<MediaItem?>): List<MediaItem> {
        val found = HashMap<String, MediaItem>()
        sources.forEach { source -> source?.videoId?.let { id -> if (id !in found) found[id] = source } }

        return items.filter { item ->
            val first = found[item.videoId] ?: return@filter true
            item as YouTubeMediaItem
            item.badgeText = first.badgeText
            item.isLive = first.isLive
            item.isUpcoming = first.isUpcoming
            item.videoPreviewUrl = first.videoPreviewUrl
            item.percentWatched = first.percentWatched

            if (first.durationMs > 0) {
                item.setLengthText(ServiceHelper.millisToTimeText(first.durationMs))
            }

            false
        }
    }

    private fun isSigned(): Boolean = YouTubeSignInService.instance().isSigned

    private fun getBrowseService2(): BrowseService2 = BrowseService2Wrapper
}
