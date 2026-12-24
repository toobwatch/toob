package watch.toob.tv.redesign.channel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.data.VideoGroup
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.data.withViewsWord
import watch.toob.tv.redesign.youtube.OriginalTitles
import java.util.concurrent.TimeUnit

internal class GroupRow(val id: Int, val videos: List<Video>, val row: FeedRow)

internal class ChannelUiState(private val viewsWord: (String) -> String) {
    val rows = mutableStateListOf<GroupRow>()
    var loading by mutableStateOf(true)

    var settled by mutableStateOf(false)

    var failed by mutableStateOf(false)

    var name by mutableStateOf("")
    var playlist by mutableStateOf(false)
    var subscribers by mutableStateOf<String?>(null)
    var avatarUrl by mutableStateOf<String?>(null)
    var subscribed by mutableStateOf(false)
    var blocked by mutableStateOf(false)
    var bannerUrl by mutableStateOf<String?>(null)
    var handle by mutableStateOf<String?>(null)
    var videoCount by mutableStateOf<String?>(null)

    var searchOpen by mutableStateOf(false)
    var searchQuery by mutableStateOf<String?>(null)

    var jump by androidx.compose.runtime.mutableIntStateOf(0)

    private val byKey = HashMap<String, Video>()

    fun video(card: VideoCard): Video? = byKey[card.key]

    fun clear() {
        rows.clear()
        byKey.clear()
        loading = true
        settled = false
        failed = false
        searchOpen = false
        searchQuery = null
    }

    fun showProgress(show: Boolean, loadFailed: Boolean = false) {
        loading = show
        failed = !show && loadFailed
        if (!show) settled = true
    }

    fun update(group: VideoGroup) {
        val action = group.action
        when (action) {
            VideoGroup.ACTION_REPLACE -> if (group.position == -1) clear() else removeRow(group.id)
            VideoGroup.ACTION_REMOVE -> {
                val index = rows.indexOfFirst { it.id == group.id }
                if (index >= 0) {
                    val gone = group.videos.toSet()
                    val left = rows[index].videos.filterNot { it in gone }
                    if (left.isEmpty()) rows.removeAt(index) else rows[index] = build(rows[index].id, group.title, left)
                }
                return
            }
            VideoGroup.ACTION_SYNC -> {
                sync(group.videos)
                return
            }
        }

        val incoming = group.videos.filter { it.getTitle() != null || it.videoId != null || it.channelId != null || it.playlistId != null }
        if (incoming.isEmpty()) return

        val index = rows.indexOfFirst { it.id == group.id }
        if (index >= 0) {
            val known = rows[index].videos.toHashSet()
            val fresh = incoming.filter { it !in known }
            if (fresh.isEmpty()) return
            val merged = if (action == VideoGroup.ACTION_PREPEND) fresh + rows[index].videos else rows[index].videos + fresh
            rows[index] = build(group.id, group.title ?: rows[index].row.title, merged)
        } else {
            val row = build(group.id, group.title, incoming)
            val at = group.position
            if (at in 0..rows.size) rows.add(at, row) else rows.add(row)
        }
    }

    private fun sync(changed: List<Video>) {
        for (index in rows.indices) {
            val row = rows[index]
            var touched = false
            val cards = row.videos.mapIndexed { i, video ->
                val update = changed.firstOrNull { it == video }
                if (update == null) row.row.items[i] else {
                    touched = true
                    if (update !== video) video.sync(update)
                    toCard(video, viewsWord)
                }
            }
            if (touched) rows[index] = GroupRow(row.id, row.videos, row.row.copy(items = cards))
        }
    }

    fun removeGroup(id: Int) = removeRow(id)

    private fun removeRow(id: Int) {
        val index = rows.indexOfFirst { it.id == id }
        if (index >= 0) rows.removeAt(index)
    }

    private fun build(id: Int, title: String?, videos: List<Video>): GroupRow {
        val cards = videos.map { v -> toCard(v, viewsWord).also { byKey[it.key] = v } }
        return GroupRow(id, videos, FeedRow(key = "group-$id", title = title.orEmpty(), items = cards))
    }
}

private val META_PARTS = Regex("""\s*[•·|]\s*|[\s ]{2,}""")

internal fun toCard(v: Video, viewsWord: (String) -> String): VideoCard {
    val id = v.videoId ?: v.playlistId ?: v.channelId.orEmpty()
    val author = runCatching { v.getAuthor() }.getOrNull()?.takeIf { it.isNotBlank() && !it.startsWith("@") }?.split(META_PARTS)?.first()?.trim().orEmpty()
    val meta = v.secondTitle?.toString()
        ?.split(META_PARTS)
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() && !it.equals(author, ignoreCase = true) && !it.startsWith("@") }
        ?.let { if (v.videoId != null) withViewsWord(it, viewsWord) else it }
        ?.joinToString(" · ")
        ?.ifBlank { null }
    val thumb = v.getCardImageUrl()
    return VideoCard(
        key = "$id-${System.identityHashCode(v)}",
        videoId = id,
        title = v.getTitle().orEmpty(),
        channel = author,
        meta = meta,
        thumbnailUrl = thumb,
        backdropUrls = listOfNotNull(thumb),
        duration = formatDuration(runCatching { v.getDurationMs() }.getOrDefault(0L)),
        progress = if (v.percentWatched > 0f) (v.percentWatched / 100f).coerceIn(0f, 1f) else 0f,
        isLive = v.isLive,
        browseId = if (OriginalTitles.idOf(v) == null) id else null,
    )
}

private fun formatDuration(ms: Long): String? {
    if (ms <= 0) return null
    val h = TimeUnit.MILLISECONDS.toHours(ms)
    val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
