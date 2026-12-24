package watch.toob.tv.redesign.data

import kotlinx.coroutines.flow.Flow

enum class CardKind { VIDEO, CHANNEL, PLAYLIST }

data class VideoCard(
    val key: String,
    val videoId: String,
    val title: String,
    val channel: String,
    val meta: String?,
    val thumbnailUrl: String?,
    val backdropUrls: List<String>,
    val duration: String?,
    val progress: Float,
    val isLive: Boolean,
    val short: Boolean = false,
    val browseId: String? = null,
    val kind: CardKind = CardKind.VIDEO,
) {
    val contentId: String get() = browseId?.takeUnless { it == "channel" || it == "playlist" || it.startsWith("UC") } ?: videoId
}

data class FeedRow(
    val key: String,
    val title: String,
    val items: List<VideoCard>,
)

interface FeedRepository {
    fun home(): Flow<List<FeedRow>>
}

interface RowPager {
    suspend fun more(row: FeedRow): List<VideoCard>
}

interface PlaybackLauncher {
    fun play(card: VideoCard)
}
