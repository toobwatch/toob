package watch.toob.tv.redesign.youtube

import android.content.Context
import android.content.Intent
import android.util.Log
import watch.toob.common.exoplayer.selector.ExoFormatItem
import watch.toob.common.exoplayer.selector.FormatItem
import watch.toob.common.prefs.PlayerData
import watch.toob.common.prefs.PlayerTweaksData
import watch.toob.common.utils.Utils

object PlaybackTweaks {
    private const val TAG = "ToobPlay"

    private fun applyDefaultsOnce(context: Context, tweaks: PlayerTweaksData, player: PlayerData) {
        val prefs = context.getSharedPreferences("toob_defaults", Context.MODE_PRIVATE)
        if (prefs.getInt("version", 0) >= 1) return
        player.setSeekConfirmPauseEnabled(false)
        player.setSeekConfirmPlayEnabled(true)
        if (tweaks.playerDataSource == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP &&
            tweaks.preferredDnsType == PlayerTweaksData.DNS_TYPE_GOOGLE) {
            tweaks.playerDataSource = Utils.getFasterDataSource()
            tweaks.preferredDnsType = PlayerTweaksData.DNS_TYPE_SYSTEM
        }
        prefs.edit().putInt("version", 1).apply()
    }

    fun applyFromIntent(context: Context, intent: Intent?) {
        val tweaks = PlayerTweaksData.instance(context)
        val player = PlayerData.instance(context)
        applyDefaultsOnce(context, tweaks, player)
        if (intent != null && context.packageName.endsWith(".dev")) {
            if (intent.hasExtra("t_engine")) tweaks.playerDataSource = intent.getIntExtra("t_engine", tweaks.playerDataSource)
            if (intent.hasExtra("t_dns")) tweaks.preferredDnsType = intent.getIntExtra("t_dns", tweaks.preferredDnsType)
            intent.getStringExtra("t_vfmt")?.let { spec ->
                player.setFormat(if (spec == "auto") FormatItem.VIDEO_AUTO else ExoFormatItem.fromVideoSpec(spec, false))
            }
        }
        Log.i(TAG, "settings engine=${tweaks.playerDataSource} dns=${tweaks.preferredDnsType} " +
                "video=${player.getFormat(FormatItem.TYPE_VIDEO)} buffer=${player.videoBufferType} seekConfirm=${player.isSeekConfirmPlayEnabled}")
    }
}
