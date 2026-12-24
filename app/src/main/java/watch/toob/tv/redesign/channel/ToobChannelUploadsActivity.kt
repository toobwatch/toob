package watch.toob.tv.redesign.channel

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import watch.toob.common.app.models.data.VideoGroup
import watch.toob.common.app.presenters.ChannelUploadsPresenter
import watch.toob.common.app.views.ChannelUploadsView
import watch.toob.common.misc.MotherActivity
import watch.toob.tv.R
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.ChannelUploadsScreen
import watch.toob.tv.redesign.ui.ToobScreenRoot
import watch.toob.tv.redesign.ui.screenDensity
import watch.toob.tv.redesign.youtube.BackendInit
import watch.toob.tv.redesign.youtube.applyShownTitle

class ToobChannelUploadsActivity : MotherActivity(), ChannelUploadsView {
    private lateinit var presenter: ChannelUploadsPresenter
    private val state = ChannelUiState { getString(R.string.toob_views, it) }
    private val ui = Handler(Looper.getMainLooper())
    private var created = false
    private var finished = false

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        BackendInit.ensure(this)
        window.setBackgroundDrawable(null)
        created = true
        presenter = ChannelUploadsPresenter.instance(this)
        presenter.setView(this)
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = screenDensity(constraints.maxWidth)
                CompositionLocalProvider(LocalDensity provides density) {
                    AppTheme {
                        ToobScreenRoot(onMenu = { card -> state.video(card)?.let { applyShownTitle(this@ToobChannelUploadsActivity, it); presenter.onVideoItemLongClicked(it) } }) { bar ->
                            ChannelUploadsScreen(
                                state = state,
                                bar = bar,
                                onOpen = presenter::onVideoItemClicked,
                                onScrollEnd = presenter::onScrollEnd,
                                onBack = ::finish,
                                onRetry = presenter::refresh,
                            )
                        }
                    }
                }
            }
        }
        presenter.onViewInitialized()
        refreshHeader()
    }

    override fun onResume() {
        super.onResume()
        getViewManager().addTop(this)
        if (!created) presenter.onViewResumed()
        created = false
    }

    override fun onDestroy() {
        super.onDestroy()
        ui.removeCallbacksAndMessages(null)
        val shown = presenter.view
        if (!finished && (shown == null || shown === this)) presenter.onViewDestroyed()
    }

    override fun finish() {
        finishReally()
    }

    override fun finishReally() {
        getViewManager().startParentView(this)
        super.finishReally()
        if (!finished) {
            finished = true
            presenter.onFinish()
        }
    }

    override fun update(videoGroup: VideoGroup) = onUi {
        state.update(videoGroup)
        refreshHeader()
    }

    override fun showProgressBar(show: Boolean) = onUi { state.showProgress(show, presenter.isLoadFailed) }

    override fun clear() = onUi { state.clear() }

    private fun refreshHeader() {
        val channel = presenter.channel
        val playlist = channel?.isPlaylistAsChannel == true
        state.playlist = playlist || channel?.hasPlaylist() == true
        state.name = channel?.let { (if (playlist) it.title else null) ?: runCatching { it.getAuthor() }.getOrNull() ?: it.title }.orEmpty()
    }

    private fun onUi(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else ui.post(block)
    }
}
