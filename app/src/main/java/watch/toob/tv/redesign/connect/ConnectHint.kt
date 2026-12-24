package watch.toob.tv.redesign.connect

import android.content.Context

internal object ConnectHint {
    private const val SEEN = "connect_seen"

    fun isFresh(context: Context): Boolean = !memory(context).getBoolean(SEEN, false)

    fun markSeen(context: Context) = memory(context).edit().putBoolean(SEEN, true).apply()

    private fun memory(context: Context) = context.applicationContext.getSharedPreferences("toob_ui", Context.MODE_PRIVATE)
}
