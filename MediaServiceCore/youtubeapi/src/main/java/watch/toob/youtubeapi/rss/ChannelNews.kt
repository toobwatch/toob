package watch.toob.youtubeapi.rss

import watch.toob.mediaserviceinterfaces.data.MediaGroup
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.youtubeapi.app.nsigsolver.common.YouTubeInfoExtractor
import watch.toob.youtubeapi.browse.v2.BrowseService2Wrapper
import kotlinx.coroutines.runBlocking

object ChannelNews {
    private const val RSS_URL = "https://www.youtube.com/feeds/videos.xml?channel_id="

    class Entry(
        val videoId: String,
        val title: String,
        val published: Long,
        val isShort: Boolean,
        val isUpcoming: Boolean,
        val isUnclear: Boolean,
    )

    @JvmStatic
    fun load(channelId: String, isKnown: (String) -> Boolean): List<Entry>? {
        val items = try {
            YouTubeRssParser(Helpers.toStream(runBlocking { YouTubeInfoExtractor.downloadWebpage(RSS_URL + channelId) })).parse()
        } catch (e: Exception) {
            return null
        }

        val open = items.filter { !it.isShorts && it.videoId != null && !isKnown(it.videoId) }.mapTo(HashSet()) { it.videoId }
        val upcoming = HashSet<String>()

        if (open.isNotEmpty()) {
            val isVideosLoaded = sort(open, upcoming) { BrowseService2Wrapper.getChannelVideosAll(channelId) }
            val isLiveLoaded = open.isNotEmpty() && sort(open, upcoming) { BrowseService2Wrapper.getChannelLive(channelId, MediaGroup.TYPE_UNDEFINED) }
            if (isVideosLoaded && isLiveLoaded) open.clear()
        }

        return items.mapNotNull { item ->
            val id = item.videoId ?: return@mapNotNull null
            Entry(id, item.title.orEmpty(), item.publishedDate, item.isShorts, id in upcoming, id in open)
        }.sortedByDescending { it.published }
    }

    private fun sort(open: MutableSet<String>, upcoming: MutableSet<String>, load: () -> MediaGroup?): Boolean {
        val items: List<MediaItem?> = try {
            load()?.mediaItems
        } catch (e: Exception) {
            null
        } ?: return false

        items.forEach { item ->
            if (item != null && open.remove(item.videoId) && item.isUpcoming) upcoming.add(item.videoId)
        }

        return true
    }
}
