package watch.toob.tv.redesign.channel

import android.app.Activity
import android.os.Handler
import android.os.Looper
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.local.LocalNotices
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.common.app.models.data.VideoGroup
import watch.toob.common.app.presenters.BrowsePresenter
import watch.toob.common.app.presenters.ChannelPresenter
import watch.toob.common.app.presenters.base.ActivityOwner
import watch.toob.common.app.views.ChannelView
import watch.toob.common.prefs.BlockedChannelData
import watch.toob.mediaserviceinterfaces.data.MediaGroup
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.sharedutils.helpers.MessageHelpers
import watch.toob.sharedutils.rx.RxHelper
import watch.toob.tv.R
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.youtube.ChannelHeader
import watch.toob.tv.redesign.youtube.ChannelHeaderRepository
import watch.toob.tv.redesign.youtube.applyShownTitle
import watch.toob.youtubeapi.service.YouTubeServiceManager
import watch.toob.youtubeapi.utils.UtilsService

internal class ChannelController(private val activity: Activity) : ChannelView, ActivityOwner {
    override fun getOwnerActivity(): Activity = activity

    val presenter: ChannelPresenter = ChannelPresenter.instance(activity)
    val state = ChannelUiState { activity.getString(R.string.toob_views, it) }
    private val ui = Handler(Looper.getMainLooper())
    private var finished = false
    private var subscribeAction: Disposable? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var header: ChannelHeader? = null
    private var headerRequestedFor: String? = null
    private var headerFailed = false
    private var shownChannelId: String? = null
    private val blockedChannels = BlockedChannelData.instance(activity)
    private val blockListener = BlockedChannelData.BlockedChannelListener { onUi(::onBlockedChanged) }

    fun start() {
        blockedChannels.addListener(blockListener)
        presenter.setView(this)
        presenter.onViewInitialized()
        refreshHeader()
    }

    fun resume() {
        presenter.onViewResumed()
        askHeaderAgain()
        refreshHeader()
    }

    fun finish() {
        if (finished) return
        finished = true
        presenter.onFinish()
    }

    fun release() {
        blockedChannels.removeListener(blockListener)
        ui.removeCallbacksAndMessages(null)
        scope.cancel()
        RxHelper.disposeActions(subscribeAction)
        val shown = presenter.view
        if (!finished && (shown == null || shown === this)) presenter.onViewDestroyed()
    }

    override fun update(videoGroup: VideoGroup) = onUi {
        state.update(videoGroup)
        refreshHeader()
    }

    override fun setPosition(index: Int) {
    }

    override fun showProgressBar(show: Boolean) = onUi {
        state.showProgress(show, presenter.isLoadFailed)
        refreshHeader()
    }

    override fun clear() = onUi {
        state.clear()
        refreshHeader()
    }

    fun refreshHeader() {
        if (presenter.channelId != shownChannelId) {
            shownChannelId = presenter.channelId
            header = null
            headerRequestedFor = null
            RxHelper.disposeActions(subscribeAction)
            subscribeAction = null
            LocalSubscriptions.markVisited(shownChannelId)
        }
        val channel: Video? = presenter.channel
        var name = channel?.let { Helpers.firstNonNull(runCatching { it.getAuthor() }.getOrNull(), it.title) }
        if (name.isNullOrBlank()) {
            val id = presenter.channelId
            name = if (Helpers.startsWith(id, "@")) id else state.rows.firstOrNull()?.videos?.firstOrNull()?.let { runCatching { it.getAuthor() }.getOrNull() }
        }
        val h = header
        state.name = h?.title ?: name.orEmpty()
        state.avatarUrl = h?.avatarUrl ?: channel?.takeIf { it.isChannel }?.getCardImageUrl()
        state.bannerUrl = h?.bannerUrl
        state.handle = h?.handle ?: presenter.channelId?.takeIf { it.startsWith("@") }
        state.videoCount = h?.videos
        state.subscribers = h?.subscribers ?: channel?.subscriberCount?.takeIf { it.isNotBlank() }
            ?: channel?.secondTitle?.toString()?.split(Regex("""\s*[•·|]\s*"""))
                ?.filterNot { it.startsWith("@") }
                ?.let { parts -> parts.firstOrNull { it.contains("Abonnent", true) || it.contains("subscriber", true) } ?: parts.firstOrNull { p -> p.any { it.isDigit() } } }
        refreshBlocked()
        loadHeader()
        if (LocalSubscriptions.isActive) state.subscribed = LocalSubscriptions.contains(presenter.channelId)
        else if (subscribeAction == null) state.subscribed = channel?.isSubscribed == true
    }

    private fun refreshBlocked() {
        state.blocked = blockedChannels.containsChannel(presenter.channelId, state.name.ifBlank { null })
    }

    private fun onBlockedChanged() {
        val wasBlocked = state.blocked
        refreshBlocked()
        if (wasBlocked && !state.blocked) retry()
    }

    fun unblock() {
        blockedChannels.removeChannel(presenter.channelId, state.name.ifBlank { null })
        if (blockedChannels.isEmpty) BrowsePresenter.instance(activity).enableSection(MediaGroup.TYPE_BLOCKED_CHANNELS, false)
        onBlockedChanged()
        LocalNotices.show(activity, R.string.channel_unblocked, LocalNotices.Kind.DONE)
    }

    private fun loadHeader() {
        val id = presenter.channelId ?: return
        if (headerRequestedFor == id) return
        headerRequestedFor = id
        headerFailed = false
        if (id.startsWith("@")) return findChannelId(id)
        scope.launch {
            val loaded = ChannelHeaderRepository.load(id)
            if (presenter.channelId != id) return@launch
            if (loaded == null) {
                headerFailed = true
                return@launch
            }
            header = loaded
            LocalSubscriptions.describe(id, loaded.title, loaded.avatarUrl)
            refreshHeader()
        }
    }

    private fun findChannelId(handle: String) {
        scope.launch {
            val id = withContext(Dispatchers.IO) { runCatching { UtilsService.canonicalChannelId(handle) }.getOrNull() }
            if (presenter.channelId != handle) return@launch
            if (id.isNullOrBlank() || id.startsWith("@")) {
                headerFailed = true
                return@launch
            }
            presenter.channel?.let { if (it.channelId == handle) it.channelId = id }
            presenter.setChannelId(id)
            refreshHeader()
        }
    }

    fun openMenu(card: VideoCard) {
        val video = state.video(card) ?: return
        val pageId = presenter.channelId
        if (video.videoId != null && video.channelId == null && BlockedChannelData.isChannelId(pageId) && state.name.isNotBlank()) {
            val owner = runCatching { video.getAuthor() }.getOrNull()
            if (owner == null && video.author == null) video.author = state.name
            val handle = state.handle
            if (owner == null || owner.equals(state.name, true) || handle != null && video.author?.endsWith(handle, true) == true) video.channelId = pageId
        }
        if (video.videoId == null && video.playlistId != null && video.author.isNullOrBlank() && state.name.isNotBlank()) video.author = state.name
        applyShownTitle(activity, video)
        presenter.onVideoItemLongClicked(video)
    }

    fun submitSearch(query: String) {
        state.searchOpen = false
        state.searchQuery = query
        presenter.onSearchSubmit(query) { if (state.searchQuery == query) clearSearch() }
        state.jump++
    }

    fun retry() {
        askHeaderAgain()
        refreshHeader()
        presenter.retry()
    }

    private fun askHeaderAgain() {
        if (header == null && headerFailed) headerRequestedFor = null
    }

    fun clearSearch() {
        state.searchQuery = null
        state.removeGroup(SEARCH_GROUP_ID)
        state.jump++
    }

    fun toggleSubscribe() {
        val channelId = presenter.channelId
        if (channelId == null) return
        if (channelId.startsWith("@")) {
            askHeaderAgain()
            loadHeader()
            MessageHelpers.showMessage(activity, activity.getString(R.string.toob_try_again_later))
            return
        }
        if (LocalSubscriptions.isActive) {
            state.subscribed = LocalSubscriptions.toggle(activity, channelId, state.name, state.avatarUrl)
            return
        }
        val items = YouTubeServiceManager.instance().mediaItemService
        val subscribe = !state.subscribed
        state.subscribed = subscribe
        presenter.channel?.isSubscribed = subscribe
        RxHelper.disposeActions(subscribeAction)
        subscribeAction = RxHelper.execute(
            if (subscribe) items.subscribeObserve(channelId) else items.unsubscribeObserve(channelId),
            { _ -> },
            { _ ->
                state.subscribed = !subscribe
                presenter.channel?.isSubscribed = !subscribe
                MessageHelpers.showMessage(activity, activity.getString(R.string.toob_try_again_later))
            },
        )
    }

    private fun onUi(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else ui.post(block)
    }

    private companion object {
        const val SEARCH_GROUP_ID = 112
    }
}
