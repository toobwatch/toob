package watch.toob.tv.redesign.transfer

import android.content.Context
import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.delay
import watch.toob.common.transfer.TransferCounts
import watch.toob.common.transfer.TransferDevice
import watch.toob.common.transfer.TransferError
import watch.toob.common.transfer.TransferKind
import watch.toob.common.transfer.TransferSection
import watch.toob.tv.R
import watch.toob.tv.redesign.ui.PageIcons

internal const val CODE_MS = 5 * 60_000L

internal fun nameOf(section: TransferSection): Int = when (section) {
    TransferSection.SETTINGS -> R.string.toob_tab_settings
    TransferSection.SUBSCRIPTIONS -> R.string.toob_tab_subscriptions
    TransferSection.FAVORITES -> R.string.toob_favorites
    TransferSection.HISTORY -> R.string.toob_section_history
}

internal fun iconOf(device: TransferDevice?): ImageVector = if (device?.kind == TransferKind.PHONE) PageIcons.phone else PageIcons.tv

internal class TransferProblem(val icon: ImageVector, val title: Int, val text: Int, val button: Int)

internal fun problemOf(error: TransferError, receiving: Boolean): TransferProblem {
    val again = if (receiving) R.string.toob_transfer_new_code else R.string.toob_transfer_enter_code
    return when (error) {
        TransferError.NOT_FOUND, TransferError.NO_WIFI -> TransferProblem(PageIcons.noWifi, if (receiving || error == TransferError.NO_WIFI) R.string.toob_transfer_no_wifi else R.string.toob_transfer_not_found, R.string.toob_transfer_not_found_text, R.string.toob_transfer_again)
        TransferError.EXPIRED -> TransferProblem(PageIcons.hourglass, R.string.toob_transfer_expired, R.string.toob_transfer_expired_text, again)
        TransferError.TOO_MANY -> TransferProblem(PageIcons.hourglass, R.string.toob_transfer_too_many, R.string.toob_transfer_too_many_text, again)
        TransferError.VERSION -> TransferProblem(PageIcons.broken, R.string.toob_transfer_version, R.string.toob_transfer_version_text, R.string.toob_transfer_again)
        TransferError.CANCELLED -> TransferProblem(PageIcons.broken, R.string.toob_transfer_ended, R.string.toob_transfer_broken_text, R.string.toob_transfer_again)
        else -> TransferProblem(PageIcons.broken, R.string.toob_transfer_broken, R.string.toob_transfer_broken_text, R.string.toob_transfer_again)
    }
}

internal fun doneText(context: Context, counts: TransferCounts, receiving: Boolean, signedIn: Boolean, tv: Boolean): String {
    val all = counts.subscriptions > 1 && counts.favorites > 1 && counts.history > 0
    val result = if (all) {
        val text = if (!receiving) R.string.toob_transfer_done_there else if (tv) R.string.toob_transfer_done_tv else R.string.toob_transfer_done_phone
        context.getString(text, counts.subscriptions, counts.favorites)
    } else {
        val parts = listOfNotNull(
            context.getString(R.string.toob_tab_settings),
            counted(context, R.string.toob_tab_subscriptions, counts.subscriptions),
            counted(context, R.string.toob_favorites, counts.favorites),
            context.getString(R.string.toob_section_history).takeIf { counts.history > 0 },
        ).joinToString(", ")
        val text = if (!receiving) R.string.toob_transfer_part_there else if (tv) R.string.toob_transfer_part_tv else R.string.toob_transfer_part_phone
        context.getString(text, parts)
    }
    val more = when {
        !receiving -> R.string.toob_transfer_account_there
        !signedIn -> R.string.toob_transfer_account_here
        counts.subscriptions > 0 || counts.history > 0 -> R.string.toob_transfer_signed_out
        else -> return result
    }
    return result + "\n" + context.getString(more)
}

private fun counted(context: Context, name: Int, count: Int): String? = if (count > 0) "${context.getString(name)}: $count" else null

@Composable
internal fun rememberLeft(endsAt: Long): State<Long> = produceState((endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0), endsAt) {
    while (true) {
        val left = (endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        value = left
        if (left == 0L) break
        delay(minOf(left, 250L))
    }
}

internal fun clock(leftMs: Long): String = DateUtils.formatElapsedTime((leftMs + 999) / 1000).let { if (it.startsWith("0") && it.length > 4) it.drop(1) else it }
