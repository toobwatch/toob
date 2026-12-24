package watch.toob.common.transfer

import android.os.SystemClock

object TransferGate {
    private const val VALID_MS = 20_000L
    private var allowedAt: Long? = null

    @JvmStatic
    fun allow() {
        allowedAt = SystemClock.elapsedRealtime()
    }

    fun take(): Boolean {
        val since = allowedAt ?: return false
        allowedAt = null
        return SystemClock.elapsedRealtime() - since < VALID_MS
    }
}
