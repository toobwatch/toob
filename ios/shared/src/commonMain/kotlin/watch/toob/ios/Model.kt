package watch.toob.ios

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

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
    val browseId: String? = null,
    val short: Boolean = false,
    val mix: Boolean = false,
) {
    val listImageUrls: List<String?> get() = backdropUrls.filterNot { it.endsWith("maxresdefault.jpg") } + thumbnailUrl
}

data class ShortsPage(val items: List<VideoCard>, val next: String?)

data class Notification(val id: String, val text: String, val time: String, val avatarUrl: String?, val imageUrl: String?, val videoId: String?, val unread: Boolean)

data class ChannelChip(val id: String, val title: String, val avatarUrl: String?, val fresh: Boolean)

data class Account(val name: String, val handle: String?, val photoUrl: String?)

data class FeedRow(val key: String, val title: String, val items: List<VideoCard>)

data class Section(val id: String, val title: String, val browseId: String, val grid: Boolean, val requiresSignIn: Boolean)

object SectionIds {
    const val HOME = "home"
    const val SUBSCRIPTIONS = "subscriptions"
    const val HISTORY = "history"
    const val PLAYLISTS = "playlists"
    const val MUSIC = "music"
    const val GAMING = "gaming"
    const val NEWS = "news"
    const val LIVE = "live"
    const val SPORTS = "sports"
}

data class Chapter(val startMs: Long, val title: String, val imageUrl: String?)

data class Segment(val start: Float, val end: Float, val category: String, val startMs: Long, val endMs: Long)

data class Comment(
    val id: String, val author: String, val photoUrl: String?, val date: String, val text: String, val likes: String?, val replies: String?, val repliesToken: String?,
)

data class CommentPage(val items: List<Comment>, val next: String?)

data class VideoDetails(
    val videoId: String,
    val title: String,
    val channel: String,
    val channelId: String?,
    val avatarUrl: String?,
    val subscribers: String,
    val subscribed: Boolean,
    val meta: String,
    val likes: String,
    val description: String,
    val chapters: List<Chapter>,
    val related: List<VideoCard>,
    val commentsToken: String?,
)

data class Stream(val url: String?, val reason: String?, val live: Boolean, val durationMs: Long)

data class Channel(val id: String, val title: String, val avatarUrl: String?, val bannerUrl: String?, val info: String, val subscribed: Boolean, val rows: List<FeedRow>)

data class DeviceCode(val code: String, val url: String, val deviceCode: String, val intervalSeconds: Int, val validSeconds: Int)

internal fun JsonElement?.obj(key: String): JsonElement? = (this as? JsonObject)?.get(key)

internal fun JsonElement?.at(vararg path: Any): JsonElement? {
    var node = this
    for (step in path) node = when (step) {
        is String -> node.obj(step)
        is Int -> (node as? JsonArray)?.getOrNull(step)
        else -> null
    }
    return node
}

internal fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.contentOrNull

internal fun JsonElement?.list(): List<JsonElement> = (this as? JsonArray).orEmpty()

internal fun JsonElement?.text(): String? {
    obj("simpleText").str()?.let { return it }
    obj("content").str()?.let { return it }
    val runs = obj("runs").list()
    return if (runs.isEmpty()) str() else runs.joinToString("") { it.obj("text").str().orEmpty() }
}

internal fun JsonElement?.find(key: String): JsonElement? {
    when (this) {
        is JsonObject -> {
            get(key)?.let { return it }
            for (value in values) value.find(key)?.let { return it }
        }
        is JsonArray -> for (value in this) value.find(key)?.let { return it }
        else -> Unit
    }
    return null
}

internal fun JsonElement?.findAll(vararg keys: String): List<Pair<String, JsonElement>> {
    val out = ArrayList<Pair<String, JsonElement>>()
    fun walk(node: JsonElement?) {
        when (node) {
            is JsonObject -> for ((name, value) in node) if (name in keys) out += name to value else walk(value)
            is JsonArray -> node.forEach(::walk)
            else -> Unit
        }
    }
    walk(this)
    return out
}
