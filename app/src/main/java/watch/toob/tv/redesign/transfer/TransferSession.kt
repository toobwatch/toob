package watch.toob.tv.redesign.transfer

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import watch.toob.common.misc.ChildMode
import watch.toob.common.misc.DeviceKind

internal class TransferSession private constructor(context: Context) {
    private val scope = MainScope()
    private var owner: ToobTransferActivity? = null
    private var leftAt: Long? = null
    val flow = TransferFlow(context.applicationContext, scope, ::leave)
    var isAllowed = false
    var isLeftBusy = false

    fun isOwnedBy(activity: ToobTransferActivity): Boolean = owner === activity

    fun onShown() {
        leftAt = null
    }

    fun onHidden() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun release(isSwipedAway: Boolean) {
        owner = null
        if (isSwipedAway && !flow.isBusy) end()
    }

    fun end() {
        if (current === this) current = null
        owner = null
        flow.close()
        scope.cancel()
    }

    private fun leave(exit: TransferExit) {
        owner?.leave(exit) ?: end()
    }

    private fun canReturn(context: Context): Boolean {
        if (flow.isBusy) return true
        if (ChildMode.isEnabled(context) || owner == null && DeviceKind.isTouch(context)) return false
        val since = leftAt ?: return true
        return SystemClock.elapsedRealtime() - since < RETURN_MS
    }

    companion object {
        private const val RETURN_MS = 10 * 60_000L
        private var current: TransferSession? = null
        private var isReturning = false

        fun open(activity: ToobTransferActivity, isKept: Boolean): TransferSession {
            val known = current?.takeIf { isKept || it.flow.isBusy }
            if (known == null) current?.end()
            val session = known ?: TransferSession(activity)
            current = session
            session.owner = activity
            return session
        }

        fun reopen(context: Context): Boolean {
            if (current?.canReturn(context) != true) return false
            isReturning = true
            context.startActivity(Intent(context, ToobTransferActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
            return true
        }

        fun takeReturn(): Boolean = isReturning.also { isReturning = false }
    }
}
