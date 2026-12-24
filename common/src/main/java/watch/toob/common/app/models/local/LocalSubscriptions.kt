package watch.toob.common.app.models.local

import android.content.Context
import android.content.SharedPreferences
import watch.toob.common.R
import watch.toob.common.misc.DeviceKind
import watch.toob.mediaserviceinterfaces.data.ItemGroup.Item
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.sharedutils.prefs.GlobalPreferences
import watch.toob.youtubeapi.service.YouTubeServiceManager

data class LocalChannel(val id: String, val title: String?, val iconUrl: String?)

object LocalSubscriptions {
    private const val VISITS = "local_channel_visits"
    private const val SEEN = "seen_"
    private const val NEWEST = "newest_"
    private const val BELL = -1

    private val service get() = YouTubeServiceManager.instance().channelGroupService
    private val visits: SharedPreferences? get() = GlobalPreferences.context()?.getSharedPreferences(VISITS, Context.MODE_PRIVATE)

    @JvmStatic
    val isActive: Boolean get() = !YouTubeServiceManager.instance().signInService.isSigned

    @JvmStatic
    fun read(): List<LocalChannel> = service.subscriptionGroup.items.mapNotNull { item ->
        item.channelId?.let { LocalChannel(it, item.title, item.iconUrl) }
    }

    @JvmStatic
    fun byActivity(): List<String> {
        val ids = read().map { it.id }
        val stored = visits ?: return ids
        val newest = ids.associateWith { stored.getLong(NEWEST + it, 0L) }
        val active = ids.associateWith { maxOf(stored.getLong(SEEN + it, 0L), newest.getValue(it)) }
        return ids.sortedWith(compareByDescending<String> { active.getValue(it) }.thenByDescending { newest.getValue(it) })
    }

    @JvmStatic
    fun replace(channels: List<LocalChannel>) {
        val known = read().associateBy { it.id }
        val wanted = channels.distinctBy { it.id }
        write(wanted.map { complete(it, known[it.id]) })
        val dropped = known.keys - wanted.mapTo(HashSet()) { it.id }
        visits?.edit()?.apply { dropped.forEach { remove(SEEN + it).remove(NEWEST + it) } }?.apply()
        LocalChanges.subscriptionsChanged()
    }

    @JvmStatic
    fun merge(channels: List<LocalChannel>) {
        val added = channels.associateBy { it.id }
        val own = read().map { complete(it, added[it.id]) }
        val known = own.mapTo(HashSet()) { it.id }
        write(own + channels.distinctBy { it.id }.filter { it.id !in known })
        LocalChanges.subscriptionsChanged()
    }

    @JvmStatic
    fun readSignedOut(): List<LocalChannel> = service.signedOutSubscriptions.mapNotNull { item ->
        item.channelId?.let { LocalChannel(it, item.title, item.iconUrl) }
    }

    @JvmStatic
    fun mergeSignedOut(channels: List<LocalChannel>) {
        val added = channels.associateBy { it.id }
        val own = readSignedOut().map { complete(it, added[it.id]) }
        val known = own.mapTo(HashSet()) { it.id }
        val all = own + channels.distinctBy { it.id }.filter { it.id !in known }
        service.setSignedOutSubscriptions(all.map<LocalChannel, Item> { service.createChannel(it.id, it.title, it.iconUrl) })
        LocalChanges.subscriptionsChanged()
    }

    @JvmStatic
    fun persistNow() = service.persistNow()

    @JvmStatic
    fun contains(channelId: String?): Boolean = channelId != null && service.subscriptionGroup.contains(channelId)

    @JvmStatic
    fun subscribe(channelId: String, title: String?, iconUrl: String?) {
        val group = service.subscriptionGroup
        val known = group.findItem(channelId)
        group.add(service.createChannel(channelId, title.orOld(known?.title), iconUrl.orOld(known?.iconUrl)))
        markVisited(channelId)
        LocalChanges.subscriptionsChanged()
    }

    @JvmStatic
    fun unsubscribe(channelId: String) {
        service.subscriptionGroup.remove(channelId)
        setBell(channelId, false)
        visits?.edit()?.remove(SEEN + channelId)?.remove(NEWEST + channelId)?.apply()
        LocalChanges.subscriptionsChanged()
    }

    @JvmStatic
    fun hasBell(channelId: String?): Boolean =
        channelId != null && isActive && contains(channelId) && service.notificationGroup.findItem(channelId)?.likeCount == BELL

    @JvmStatic
    fun withBell(): List<LocalChannel> {
        if (!isActive) return emptyList()
        val bells = service.notificationGroup.items.filter { it.likeCount == BELL }.mapNotNullTo(HashSet()) { it.channelId }
        return read().filter { it.id in bells }
    }

    @JvmStatic
    fun setBell(channelId: String, on: Boolean) {
        val group = service.notificationGroup
        if (on) group.add(service.createChannel(channelId, null, null))
        else if (group.findItem(channelId)?.likeCount == BELL) group.remove(channelId)
    }

    @JvmStatic
    fun toggle(context: Context?, channelId: String, title: String?, iconUrl: String?): Boolean {
        val subscribed = !contains(channelId)
        if (subscribed) subscribe(channelId, title, iconUrl) else unsubscribe(channelId)
        if (context != null) {
            val touch = DeviceKind.isTouch(context)
            val text = when {
                subscribed -> context.getString(if (touch) R.string.toob_local_subscribed_phone else R.string.toob_local_subscribed_tv)
                touch || title.isNullOrBlank() -> context.getString(R.string.toob_local_unsubscribed)
                else -> context.getString(R.string.toob_local_unsubscribed_from, title)
            }
            LocalNotices.show(context, text, if (subscribed) LocalNotices.Kind.DONE else LocalNotices.Kind.REMOVED)
        }
        return subscribed
    }

    @JvmStatic
    fun describe(channelId: String, title: String?, iconUrl: String?) {
        val all = read()
        val old = all.firstOrNull { it.id == channelId } ?: return
        val fresh = LocalChannel(channelId, title.orOld(old.title), iconUrl.orOld(old.iconUrl))
        if (fresh == old) return
        write(all.map { if (it.id == channelId) fresh else it })
        LocalChanges.subscriptionsChanged()
    }

    @JvmStatic
    fun hasNew(channelId: String): Boolean {
        val stored = visits ?: return false
        val seen = stored.getLong(SEEN + channelId, 0L)
        return seen > 0L && stored.getLong(NEWEST + channelId, 0L) > seen
    }

    @JvmStatic
    fun markVisited(channelId: String?) {
        if (channelId == null || !contains(channelId)) return
        val changed = hasNew(channelId)
        visits?.edit()?.putLong(SEEN + channelId, System.currentTimeMillis())?.apply()
        if (changed) LocalChanges.subscriptionsChanged()
    }

    @JvmStatic
    fun noteVideos(items: List<MediaItem?>?) {
        val stored = visits ?: return
        val now = System.currentTimeMillis()
        val newest = HashMap<String, Long>()
        items.orEmpty().forEach { item ->
            val id = item?.channelId ?: return@forEach
            if (!item.isUpcoming && item.publishedDate > (newest[id] ?: 0L)) newest[id] = item.publishedDate
        }
        val edit = stored.edit()
        var changed = false
        read().forEach { channel ->
            if (!stored.contains(SEEN + channel.id)) edit.putLong(SEEN + channel.id, now)
            val latest = newest[channel.id] ?: return@forEach
            if (latest > stored.getLong(NEWEST + channel.id, 0L)) {
                edit.putLong(NEWEST + channel.id, latest)
                changed = true
            }
        }
        edit.apply()
        if (changed) LocalChanges.subscriptionsChanged()
    }

    private fun complete(channel: LocalChannel, known: LocalChannel?): LocalChannel =
        channel.copy(title = channel.title.orOld(known?.title), iconUrl = channel.iconUrl.orOld(known?.iconUrl))

    private fun String?.orOld(old: String?): String? = if (isNullOrBlank()) old else this

    private fun write(channels: List<LocalChannel>) {
        service.replaceSubscriptions(channels.map<LocalChannel, Item> { service.createChannel(it.id, it.title, it.iconUrl) })
    }
}
