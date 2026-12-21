package watch.toob.tv.redesign.dialog

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import watch.toob.mediaserviceinterfaces.data.CommentGroup
import watch.toob.mediaserviceinterfaces.data.CommentItem
import watch.toob.common.app.models.playback.ui.CommentsReceiver

@Immutable
class CommentCard(
    val id: String,
    val author: String,
    val photoUrl: String?,
    val date: String,
    val text: String,
    val likes: String?,
    val liked: Boolean,
    val replies: String?,
    val source: CommentItem,
) {
    companion object {
        fun from(item: CommentItem): CommentCard? {
            val text = item.message?.trim().orEmpty()
            val author = item.authorName?.trim().orEmpty()
            if (text.isEmpty() && author.isEmpty()) return null
            return CommentCard(
                id = item.id ?: "${author.hashCode()}-${text.hashCode()}",
                author = author,
                photoUrl = item.authorPhoto?.takeIf { it.isNotBlank() },
                date = item.publishedDate?.trim().orEmpty(),
                text = text,
                likes = item.likeCount?.trim()?.takeIf { it.isNotEmpty() && it != "0" },
                liked = item.isLiked,
                replies = if (item.isEmpty) null else item.replyCount?.trim()?.takeIf { it.isNotEmpty() },
                source = item,
            )
        }
    }
}

@Stable
class CommentsLevel(val id: Long, val receiver: CommentsReceiver, val parent: CommentCard?) {
    val items = mutableStateListOf<CommentCard>()
    var loading by mutableStateOf(true)
    var loadingMore by mutableStateOf(false)
    var focus by mutableIntStateOf(0)
    var finished = false
    var lastGroup: CommentGroup? = null

    fun addGroup(group: CommentGroup?) {
        loading = false
        loadingMore = false
        if (group == null) {
            finished = true
            return
        }
        lastGroup = group
        finished = group.nextCommentsKey.isNullOrEmpty()
        val known = items.mapTo(HashSet()) { it.id }
        group.comments?.forEach { c -> CommentCard.from(c)?.takeIf { known.add(it.id) }?.let { items.add(it) } }
    }

    fun sync(item: CommentItem?) {
        val card = item?.let { CommentCard.from(it) } ?: return
        val i = items.indexOfFirst { it.id == card.id }
        if (i >= 0) items[i] = card
    }

    fun canLoadMore() = !loading && !loadingMore && !finished && lastGroup != null

    fun backup() = Backup(items.toList(), lastGroup, finished, focus)

    fun restore(b: Backup) {
        items.clear()
        items.addAll(b.items)
        lastGroup = b.lastGroup
        finished = b.finished
        focus = b.focus.coerceIn(0, maxOf(0, b.items.size - 1))
        loading = false
        loadingMore = false
    }

    class Backup(val items: List<CommentCard>, val lastGroup: CommentGroup?, val finished: Boolean, val focus: Int) : CommentsReceiver.Backup
}
