package watch.toob.common.app.models.local

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import watch.toob.sharedutils.helpers.MessageHelpers

object LocalNotices {
    enum class Kind { PINNED, UNPINNED, DONE, REMOVED, BELL, BELL_OFF, INFO }

    class Notice(val text: String, val kind: Kind, val isLong: Boolean = false)

    private val sent = MutableSharedFlow<Notice>(extraBufferCapacity = 4)

    val notices: SharedFlow<Notice> = sent

    @JvmStatic
    fun show(context: Context?, resId: Int, kind: Kind) {
        if (context != null) show(context, context.getString(resId), kind)
    }

    @JvmStatic
    fun show(context: Context?, text: String, kind: Kind) {
        if (!send(Notice(text, kind))) MessageHelpers.showToast(context, text, false)
    }

    @JvmStatic
    fun replaceToasts() = MessageHelpers.setPresenter { text, isLong -> send(Notice(text, Kind.INFO, isLong)) }

    private fun send(notice: Notice): Boolean = sent.subscriptionCount.value > 0 && sent.tryEmit(notice)
}
