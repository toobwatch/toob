package watch.toob.youtubeapi.rss

import android.icu.text.CompactDecimalFormat
import android.icu.text.RelativeDateTimeFormatter
import android.icu.util.ULocale
import android.os.Build
import android.text.format.DateUtils
import androidx.annotation.RequiresApi
import java.text.NumberFormat
import java.util.Locale

object RssTexts {
    private const val MINUTE_MS = 60_000L

    @JvmStatic
    fun views(count: Long): String? {
        if (count <= 0) return null
        val short = if (Build.VERSION.SDK_INT >= 24) runCatching { IcuTexts.count(count) }.getOrNull() else null
        return short?.takeIf { it.any(Char::isLetter) } ?: NumberFormat.getIntegerInstance().format(count)
    }

    @JvmStatic
    fun age(timeMs: Long): String? {
        if (timeMs <= 0) return null
        val now = System.currentTimeMillis()
        val minutes = ((now - timeMs) / MINUTE_MS).coerceAtLeast(1)
        val exact = if (Build.VERSION.SDK_INT >= 24) runCatching { IcuTexts.age(minutes) }.getOrNull() else null
        return exact ?: DateUtils.getRelativeTimeSpanString(now - minutes * MINUTE_MS, now, DateUtils.MINUTE_IN_MILLIS)?.toString()
    }
}

@RequiresApi(24)
private object IcuTexts {
    private var locale: Locale? = null
    private var counts: CompactDecimalFormat? = null
    private var ages: RelativeDateTimeFormatter? = null

    @Synchronized
    fun count(count: Long): String {
        follow()
        val format = counts ?: CompactDecimalFormat.getInstance(ULocale.forLocale(locale), CompactDecimalFormat.CompactStyle.SHORT).also { counts = it }
        return format.format(count)
    }

    @Synchronized
    fun age(minutes: Long): String {
        follow()
        val hours = minutes / 60
        val days = hours / 24
        val (amount, unit) = when {
            days >= 365 -> days / 365 to RelativeDateTimeFormatter.RelativeUnit.YEARS
            days >= 30 -> (days / 30).coerceAtMost(11) to RelativeDateTimeFormatter.RelativeUnit.MONTHS
            days >= 14 -> days / 7 to RelativeDateTimeFormatter.RelativeUnit.WEEKS
            days >= 1 -> days to RelativeDateTimeFormatter.RelativeUnit.DAYS
            hours >= 1 -> hours to RelativeDateTimeFormatter.RelativeUnit.HOURS
            else -> minutes to RelativeDateTimeFormatter.RelativeUnit.MINUTES
        }
        val format = ages ?: RelativeDateTimeFormatter.getInstance(ULocale.forLocale(locale)).also { ages = it }
        return format.format(amount.toDouble(), RelativeDateTimeFormatter.Direction.LAST, unit)
    }

    private fun follow() {
        val now = Locale.getDefault()
        if (now == locale) return
        locale = now
        counts = null
        ages = null
    }
}
