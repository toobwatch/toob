package watch.toob.tv.redesign.phone.news

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.sharedutils.locale.LocaleContextWrapper
import watch.toob.sharedutils.locale.LocaleUpdater
import watch.toob.tv.R
import watch.toob.tv.redesign.phone.PhoneActivity
import watch.toob.tv.ui.main.SplashActivity
import java.util.concurrent.TimeUnit

internal object NewsNotifier {
    const val OPEN_NEWS = "toob_open_news"
    private const val CHANNEL = "toob_new_videos"
    private const val GROUP = "toob_new_videos"
    private const val VIDEO_ID = 4721
    private const val SUMMARY_ID = 4722
    private const val MAX_AT_ONCE = 5
    private const val MAX_LINES = 6
    private const val COLOR = 0xFFE50914.toInt()

    fun isAllowed(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT < 26) return true
        return manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun settings(context: Context): Intent {
        if (Build.VERSION.SDK_INT < 26) return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        val isChannelOff = NotificationManagerCompat.from(context).run { areNotificationsEnabled() && getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE }
        val intent = Intent(if (isChannelOff) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        if (isChannelOff) intent.putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
        return intent
    }

    @SuppressLint("MissingPermission")
    suspend fun show(base: Context, fresh: List<NewsEntry>) = withContext(Dispatchers.IO) {
        val context = localized(base)
        if (fresh.isEmpty() || !isAllowed(context)) return@withContext
        createChannel(context)
        val manager = NotificationManagerCompat.from(context)
        val open = shownVideos(context)
        val visible = ChannelBells.entries(context).filter { it.unread && (it.videoId in open || fresh.any { f -> f.videoId == it.videoId }) }
        if (visible.isEmpty()) return@withContext
        val isGrouped = visible.size > 1
        val icons = LocalSubscriptions.read().associate { it.id to it.iconUrl }
        fresh.filter { f -> visible.any { it.videoId == f.videoId } }.take(MAX_AT_ONCE).reversed().forEach { entry ->
            val built = video(context, entry, icons[entry.channelId], isGrouped)
            if (ChannelBells.isOn(entry.channelId)) runCatching { manager.notify(entry.videoId, VIDEO_ID, built) }
        }
        if (isGrouped) runCatching { manager.notify(SUMMARY_ID, summary(context, visible)) }
    }

    fun cancel(context: Context, videoIds: Set<String>) {
        if (videoIds.isEmpty()) return
        val manager = NotificationManagerCompat.from(context)
        val left = shownVideos(context) - videoIds
        videoIds.forEach { manager.cancel(it, VIDEO_ID) }
        if (left.isEmpty()) manager.cancel(SUMMARY_ID)
    }

    fun cancelAll(context: Context) = cancel(context, shownVideos(context) + ChannelBells.known(context))

    private fun shownVideos(context: Context): Set<String> {
        if (Build.VERSION.SDK_INT < 23) return emptySet()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return emptySet()
        return runCatching { manager.activeNotifications.filter { it.id == VIDEO_ID }.mapNotNullTo(HashSet()) { it.tag } }.getOrDefault(emptySet())
    }

    fun renameChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26 && NotificationManagerCompat.from(context).getNotificationChannel(CHANNEL) != null) createChannel(localized(context))
    }

    private fun localized(context: Context): Context = LocaleContextWrapper.wrap(context, LocaleUpdater.getSavedLocale(context))

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.toob_bell_channel), NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun video(context: Context, entry: NewsEntry, iconUrl: String?, isGrouped: Boolean) =
        NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.toob_note)
            .setColor(COLOR)
            .setContentTitle(entry.channel.ifBlank { context.getString(R.string.app_name) })
            .setContentText(entry.title)
            .setWhen(entry.published)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setGroup(GROUP)
            .setGroupAlertBehavior(if (isGrouped) NotificationCompat.GROUP_ALERT_SUMMARY else NotificationCompat.GROUP_ALERT_ALL)
            .setContentIntent(watch(context, entry))
            .addAction(0, context.getString(R.string.toob_watch), watch(context, entry))
            .addAction(0, context.getString(R.string.toob_bell_turn_off), turnOff(context, entry))
            .also { builder ->
                picture(context, iconUrl, 128, 128, isRound = true)?.let(builder::setLargeIcon)
                val art = picture(context, "https://i.ytimg.com/vi/${entry.videoId}/hq720.jpg", 640, 360) ?: picture(context, entry.pictures.first(), 640, 360)
                if (art != null) builder.setStyle(NotificationCompat.BigPictureStyle().bigPicture(art).setSummaryText(entry.title))
                else builder.setStyle(NotificationCompat.BigTextStyle().bigText(entry.title))
            }
            .build()

    private fun summary(context: Context, entries: List<NewsEntry>) =
        NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.toob_note)
            .setColor(COLOR)
            .setContentTitle(context.getString(R.string.toob_bell_count, entries.size))
            .setContentText(entries.joinToString(", ") { it.channel }.take(120))
            .setStyle(NotificationCompat.InboxStyle().also { style -> entries.take(MAX_LINES).forEach { style.addLine(lineOf(it)) } })
            .setNumber(entries.size)
            .setAutoCancel(true)
            .setGroup(GROUP)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setContentIntent(PendingIntent.getActivity(context, 0, Intent(context, PhoneActivity::class.java).setAction(OPEN_NEWS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags()))
            .build()

    private fun watch(context: Context, entry: NewsEntry): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${entry.videoId}"), context, SplashActivity::class.java)
        return PendingIntent.getActivity(context, 0, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags())
    }

    private fun turnOff(context: Context, entry: NewsEntry): PendingIntent {
        val intent = Intent(BellReceiver.TURN_OFF, Uri.fromParts("toob-bell", entry.channelId, null), context, BellReceiver::class.java)
        return PendingIntent.getBroadcast(context, 0, intent, flags())
    }

    private fun flags() = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0

    private fun picture(context: Context, url: String?, width: Int, height: Int, isRound: Boolean = false): Bitmap? {
        if (url.isNullOrBlank()) return null
        val request = Glide.with(context.applicationContext).asBitmap().load(url).let { if (isRound) it.circleCrop() else it.centerCrop() }.submit(width, height)
        return runCatching { request.get(12, TimeUnit.SECONDS) }.getOrNull()
    }
}

internal fun lineOf(entry: NewsEntry): String = if (entry.channel.isBlank()) entry.title else "${entry.channel}: ${entry.title}"
