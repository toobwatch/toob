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
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.data.VideoGroup
import watch.toob.common.app.presenters.ChannelPresenter
import watch.toob.common.app.presenters.base.ActivityOwner
import watch.toob.common.app.views.ChannelView
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.sharedutils.helpers.MessageHelpers
import watch.toob.sharedutils.rx.RxHelper
import watch.toob.tv.R
import watch.toob.tv.redesign.youtube.ChannelHeader
import watch.toob.tv.redesign.youtube.ChannelHeaderRepository
import watch.toob.youtubeapi.service.YouTubeServiceManager

internal class ChannelController(private val activity: Activity) : ChannelView, ActivityOwner {
    override fun getOwnerActivity(): Activity = activity

    val presenter: ChannelPresenter = ChannelPresenter.instance(activity)
    val state = ChannelUiState()
    private val ui = Handler(Looper.getMainLooper())
    private var finished = false
    private var subscribeAction: Disposable? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var header: ChannelHeader? = null
    private var headerRequestedFor: String? = null
    private var shownChannelId: String? = null

    fun start() {
        presenter.setView(this)
        presenter.onViewInitialized()
        refreshHeader()
    }

    fun resume() {
        presenter.onViewResumed()
        refreshHeader()
    }

    fun finish() {
        if (finished) return
        finished = true
        presenter.onFinish()
    }

    fun release() {
        ui.removeCallbacksAndMessages(null)
        scope.cancel()
        RxHelper.disposeActions(subscribeAction)
        if (presenter.view === this) presenter.onViewDestroyed()
    }

    override fun update(videoGroup: VideoGroup) = onUi {
        state.update(videoGroup)
        refreshHeader()
    }

    override fun setPosition(index: Int) {
    }

    override fun showProgressBar(show: Boolean) = onUi {
        state.showProgress(show)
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
                ?.let { parts -> parts.firstOrNull { it.contains("Abonnent", true) || it.contains("subscriber", true) } ?: parts.firstOrNull { p -> p.any { it.isDigit() } } }
        loadHeader()
        if (subscribeAction == null) state.subscribed = channel?.isSubscribed == true
    }

    private fun loadHeader() {
        val id = presenter.channelId ?: return
        if (id.startsWith("@") || headerRequestedFor == id) return
        headerRequestedFor = id
        scope.launch {
            val loaded = ChannelHeaderRepository.load(id) ?: return@launch
            if (presenter.channelId != id) return@launch
            header = loaded
            refreshHeader()
        }
    }

    fun submitSearch(query: String) {
        state.searchOpen = false
        state.searchQuery = query
        presenter.onSearchSubmit(query)
        state.jump++
    }

    fun clearSearch() {
        state.searchQuery = null
        state.removeGroup(SEARCH_GROUP_ID)
        state.jump++
    }

    fun toggleSubscribe() {
        val channelId = presenter.channelId
        if (channelId == null) return
        if (!YouTubeServiceManager.instance().signInService.isSigned) {
            MessageHelpers.showMessage(activity, activity.getString(R.string.toob_channel_signin_first))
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
