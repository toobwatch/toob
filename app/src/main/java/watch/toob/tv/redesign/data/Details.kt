package watch.toob.tv.redesign.data

import kotlinx.coroutines.flow.Flow

data class VideoDetails(
    val videoId: String,
    val title: String,
    val channel: String,
    val channelAvatarUrl: String?,
    val subscribers: String?,
    val views: String?,
    val likes: String?,
    val published: String?,
    val description: String?,
    val related: List<FeedRow>,
)

interface MetaRepository {
    suspend fun meta(card: VideoCard): String?
}

interface DetailsRepository {
    fun details(card: VideoCard): Flow<VideoDetails>
}
