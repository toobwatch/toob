package watch.toob.tv.redesign.dialog

import android.content.Context
import watch.toob.common.R as CR
import watch.toob.common.misc.DeviceKind

internal object TvOnlyRows {
    private val rows = listOf(
        CR.string.pin_channel, CR.string.pin_playlist, CR.string.unpin_from_sidebar, CR.string.unpin_group_from_sidebar,
        CR.string.player_ok_button_behavior, CR.string.key_remapping, CR.string.player_number_key_seek,
        CR.string.screensaver, CR.string.disable_screensaver, CR.string.screensaver_timout, CR.string.screensaver_dimming,
        CR.string.app_corner_clock, CR.string.player_corner_clock, CR.string.player_corner_ending_time,
        CR.string.player_quick_skip_videos, CR.string.player_quick_skip_videos_alt, CR.string.player_quick_shorts_skip_alt, CR.string.player_quick_skip_chapters,
        CR.string.disable_channels_service,
    )

    fun titles(context: Context): Set<String> =
        if (DeviceKind.isTouch(context)) rows.mapTo(HashSet()) { context.getString(it).trim() } else emptySet()
}
