package watch.toob.tv.redesign.phone

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.ControlDispatcher
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.ext.mediasession.MediaSessionConnector
import watch.toob.tv.R

internal object PhoneSession {
    const val BACK = "toob.back10"
    const val FORWARD = "toob.forward10"
    private const val STEP_MS = 10_000L

    @JvmStatic
    fun prepare(context: Context, session: MediaSessionCompat, connector: MediaSessionConnector) {
        session.setSessionActivity(openApp(context))
        connector.setRewindIncrementMs(STEP_MS.toInt())
        connector.setFastForwardIncrementMs(STEP_MS.toInt())
        connector.setCustomActionProviders(
            Step(BACK, context.getString(R.string.toob_btn_back10), R.drawable.toob_media_back, -STEP_MS),
            Step(FORWARD, context.getString(R.string.toob_btn_forward10), R.drawable.toob_media_forward, STEP_MS),
        )
    }

    @JvmStatic
    fun stop(): Boolean = PhonePlaybackService.dismiss()

    fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, PhoneActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        flags(),
    )

    fun flags(): Int = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0

    private class Step(val id: String, val label: String, val icon: Int, val delta: Long) : MediaSessionConnector.CustomActionProvider {
        override fun onCustomAction(player: Player, controlDispatcher: ControlDispatcher, action: String, extras: Bundle?) {
            if (!player.isCurrentWindowSeekable) return
            val duration = player.duration
            val end = if (duration == C.TIME_UNSET || duration <= 0L) Long.MAX_VALUE else duration
            controlDispatcher.dispatchSeekTo(player, player.currentWindowIndex, (player.currentPosition + delta).coerceIn(0L, end))
        }

        override fun getCustomAction(player: Player): PlaybackStateCompat.CustomAction? =
            if (player.isCurrentWindowSeekable) PlaybackStateCompat.CustomAction.Builder(id, label, icon).build() else null
    }
}
