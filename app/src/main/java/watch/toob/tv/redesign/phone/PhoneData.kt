package watch.toob.tv.redesign.phone

import io.reactivex.Observable
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import watch.toob.tv.redesign.dialog.CommentCard
import watch.toob.youtubeapi.service.YouTubeServiceManager
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class Notification(val id: String, val text: String, val time: String, val avatarUrl: String?, val imageUrl: String?, val videoId: String?, val unread: Boolean)

internal data class ChannelChip(val id: String, val title: String, val avatarUrl: String?, val fresh: Boolean)

internal data class PhoneAccount(val name: String, val handle: String?, val photoUrl: String?)

internal class PhoneData {
    private val services get() = YouTubeServiceManager.instance()

    val isSignedIn: Boolean get() = services.signInService.isSigned

    suspend fun notifications(): List<Notification> {
        if (!isSignedIn) return emptyList()
        val group = first(services.notificationsService.notificationItemsObserve) ?: return emptyList()
        return group.mediaItems.orEmpty().filterNotNull().mapIndexed { i, item ->
            Notification(
                id = "${item.videoId}-$i", text = item.title.orEmpty(), time = item.secondTitle?.toString().orEmpty(),
                avatarUrl = null, imageUrl = item.cardImageUrl, videoId = item.videoId, unread = item.hasNewContent(),
            )
        }.filter { it.text.isNotBlank() }
    }

    suspend fun channels(): List<ChannelChip> {
        if (!isSignedIn) return emptyList()
        val group = first(services.contentService.subscribedChannelsObserve) ?: return emptyList()
        return group.mediaItems.orEmpty().filterNotNull().mapNotNull { item ->
            val id = item.channelId ?: return@mapNotNull null
            ChannelChip(id, item.title ?: item.author ?: return@mapNotNull null, item.cardImageUrl, item.hasNewContent())
        }.distinctBy { it.id }
    }

    suspend fun account(): PhoneAccount? = withContext(Dispatchers.IO) {
        val account = runCatching { services.signInService.selectedAccount }.getOrNull() ?: return@withContext null
        if (account.isEmpty) null else PhoneAccount(account.name.orEmpty(), account.email, account.avatarImageUrl)
    }

    suspend fun watchLater(videoId: String) {
        first(services.mediaItemService.addToPlaylistObserve("WL", videoId).map { MediaGroupMarker })
    }

    suspend fun firstComment(key: String): CommentCard? =
        first(services.commentsService.getCommentsObserve(key))?.comments.orEmpty().firstOrNull { it != null && !it.message.isNullOrBlank() }?.let { CommentCard.from(it) }

    private object MediaGroupMarker

    private suspend fun <T : Any> first(source: Observable<T>): T? = suspendCancellableCoroutine { cont ->
        val disposable = source.subscribeOn(Schedulers.io()).subscribe(
            { value -> if (cont.isActive) cont.resume(value) },
            { error -> if (cont.isActive) cont.resumeWithException(error) },
            { if (cont.isActive) cont.resume(null) },
        )
        cont.invokeOnCancellation { disposable.dispose() }
    }
}
