package watch.toob.tv.redesign.phone

import android.app.Activity
import android.os.Handler
import android.os.Looper
import watch.toob.common.app.models.data.VideoGroup
import watch.toob.common.app.presenters.ChannelUploadsPresenter
import watch.toob.common.app.presenters.base.ActivityOwner
import watch.toob.common.app.views.ChannelUploadsView
import watch.toob.tv.R
import watch.toob.tv.redesign.channel.ChannelUiState

internal class UploadsController(private val activity: Activity) : ChannelUploadsView, ActivityOwner {
    val presenter: ChannelUploadsPresenter = ChannelUploadsPresenter.instance(activity)
    val state = ChannelUiState { activity.getString(R.string.toob_views, it) }
    private val ui = Handler(Looper.getMainLooper())
    private var finished = false

    override fun getOwnerActivity(): Activity = activity

    fun start() {
        presenter.setView(this)
        presenter.onViewInitialized()
    }

    fun finish() {
        if (finished) return
        finished = true
        presenter.onFinish()
        ui.removeCallbacksAndMessages(null)
        if (presenter.view === this) presenter.onViewDestroyed()
    }

    fun retry() = presenter.refresh()

    override fun update(videoGroup: VideoGroup) = onUi { state.update(videoGroup) }

    override fun showProgressBar(show: Boolean) = onUi { state.showProgress(show, presenter.isLoadFailed) }

    override fun clear() = onUi { state.clear() }

    private fun onUi(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else ui.post(block)
    }
}
