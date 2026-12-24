package watch.toob.tv.redesign.phone.news

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.tv.redesign.youtube.BackendInit

class BellReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TURN_OFF) return
        val channelId = intent.data?.schemeSpecificPart ?: return
        val app = context.applicationContext
        BackendInit.ensure(app)
        val pending = goAsync()
        Thread {
            runCatching {
                if (!LocalSubscriptions.isActive) return@runCatching ChannelBells.dismiss(app, channelId)
                ChannelBells.turnOff(app, channelId)
                Thread.sleep(SAVE_MS)
            }
            pending.finish()
        }.start()
    }

    companion object {
        const val TURN_OFF = "watch.toob.tv.BELL_OFF"
        private const val SAVE_MS = 1_500L
    }
}
