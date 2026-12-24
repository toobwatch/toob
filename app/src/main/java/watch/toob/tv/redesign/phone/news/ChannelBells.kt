package watch.toob.tv.redesign.phone.news

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import watch.toob.common.app.models.local.LocalChannel
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.common.misc.ChildMode
import watch.toob.common.prefs.BlockedChannelData
import watch.toob.youtubeapi.rss.ChannelNews
import watch.toob.youtubeapi.service.internal.MediaServiceData

internal data class NewsEntry(val videoId: String, val channelId: String, val channel: String, val title: String, val published: Long, val unread: Boolean) {
    val pictures: List<String> get() = listOf("https://i.ytimg.com/vi/$videoId/mqdefault.jpg")
}

internal sealed interface NewsCheck {
    data object Failed : NewsCheck
    data class Done(val fresh: List<NewsEntry>) : NewsCheck
}

internal object ChannelBells {
    private const val FILE = "toob_bells"
    private const val ENTRIES = "entries"
    private const val STATE = "channel_"
    private const val MAX_ENTRIES = 50
    private const val MAX_KNOWN = 60
    private const val PARALLEL = 4
    private const val UNCLEAR_MS = 24 * 60 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checking = Mutex()
    private val storing = Any()
    private val changeCount = MutableStateFlow(0)

    val changes: StateFlow<Int> = changeCount

    fun isOn(channelId: String?): Boolean = LocalSubscriptions.hasBell(channelId)

    fun turnOn(context: Context, channelId: String) {
        val app = context.applicationContext
        synchronized(storing) { store(app).edit().putString(STATE + channelId, ChannelState(System.currentTimeMillis()).toString()).apply() }
        LocalSubscriptions.setBell(channelId, true)
        changed()
        scope.launch {
            NewsWorker.refresh(app)
            check(app, channelId)
        }
    }

    fun turnOff(context: Context, channelId: String) {
        val app = context.applicationContext
        LocalSubscriptions.setBell(channelId, false)
        forget(app, setOf(channelId))
        changed()
        scope.launch { NewsWorker.refresh(app) }
    }

    fun entries(context: Context): List<NewsEntry> {
        if (!LocalSubscriptions.isActive) return emptyList()
        val bells = LocalSubscriptions.withBell().associateBy { it.id }
        val blocked = BlockedChannelData.instance(context)
        return read(context).filter { it.channelId in bells && !blocked.containsChannel(it.channelId, it.channel) }
    }

    fun known(context: Context): Set<String> = read(context).mapTo(HashSet()) { it.videoId }

    fun unread(context: Context): Int = entries(context).count { it.unread }

    fun dismiss(context: Context, channelId: String) =
        NewsNotifier.cancel(context, read(context).filter { it.channelId == channelId }.mapTo(HashSet()) { it.videoId })

    fun markRead(context: Context, videoIds: Set<String>?) {
        val app = context.applicationContext
        val isChanged = synchronized(storing) {
            val all = read(app)
            val next = all.map { if (it.unread && (videoIds == null || it.videoId in videoIds)) it.copy(unread = false) else it }
            if (next != all) store(app).edit().putString(ENTRIES, write(next)).apply()
            next != all
        }
        if (videoIds == null) NewsNotifier.cancelAll(app) else NewsNotifier.cancel(app, videoIds)
        if (isChanged) changed()
    }

    fun prune(context: Context) {
        if (!LocalSubscriptions.isActive) return
        val bells = LocalSubscriptions.withBell().mapTo(HashSet()) { it.id }
        val gone = store(context).all.keys.filter { it.startsWith(STATE) }.map { it.removePrefix(STATE) }.filterTo(HashSet()) { it !in bells }
        if (gone.isNotEmpty()) forget(context, gone)
    }

    suspend fun check(context: Context, startOnly: String? = null): NewsCheck = checking.withLock {
        withContext(Dispatchers.IO) {
            if (!LocalSubscriptions.isActive || ChildMode.isEnabled(context)) return@withContext NewsCheck.Done(emptyList())
            val bells = LocalSubscriptions.withBell().filter { startOnly == null || it.id == startOnly }
            if (bells.isEmpty()) return@withContext NewsCheck.Done(emptyList())
            val slots = Semaphore(PARALLEL)
            val loaded = coroutineScope {
                bells.map { bell ->
                    async {
                        slots.withPermit {
                            val known = stateOf(context, bell.id)?.known.orEmpty().toHashSet()
                            bell to ChannelNews.load(bell.id) { it in known }
                        }
                    }
                }.awaitAll()
            }
            if (loaded.all { it.second == null }) return@withContext NewsCheck.Failed
            NewsCheck.Done(keep(context, loaded, startOnly != null))
        }
    }

    private fun keep(context: Context, loaded: List<Pair<LocalChannel, List<ChannelNews.Entry>?>>, isStart: Boolean): List<NewsEntry> {
        val blocked = BlockedChannelData.instance(context)
        val isShortsHidden = MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_SHORTS_ALL)
        val now = System.currentTimeMillis()
        val fresh = ArrayList<NewsEntry>()
        synchronized(storing) {
            val edit = store(context).edit()
            loaded.forEach { (channel, videos) ->
                if (videos == null || !LocalSubscriptions.hasBell(channel.id)) return@forEach
                val state = stateOf(context, channel.id) ?: ChannelState(now)
                val isFirst = isStart || !state.isReady
                val known = LinkedHashSet(state.known)
                val waiting = LinkedHashSet(state.waiting)
                videos.forEach { video ->
                    val id = video.videoId
                    if (id in known) return@forEach
                    if (video.isUpcoming) {
                        waiting += id
                        return@forEach
                    }
                    val isNew = !isStart && (video.published > state.since || id in waiting)
                    if (video.isUnclear && now - video.published < UNCLEAR_MS) return@forEach
                    known += id
                    waiting -= id
                    if (!isNew || video.isShort && isShortsHidden || blocked.containsChannel(channel.id, channel.title)) return@forEach
                    fresh += NewsEntry(id, channel.id, channel.title.orEmpty(), video.title, video.published, true)
                }
                val since = if (isFirst) videos.filterNot { it.isUpcoming }.maxOfOrNull { it.published } ?: state.since else state.since
                val present = videos.mapTo(HashSet()) { it.videoId }
                val older = known.filter { it !in present }.takeLast((MAX_KNOWN - present.size).coerceAtLeast(0))
                edit.putString(STATE + channel.id, ChannelState(since, true, older + known.filter { it in present }, waiting.filter { it in present }).toString())
            }
            fresh.sortByDescending { it.published }
            if (fresh.isNotEmpty()) {
                val ids = fresh.mapTo(HashSet()) { it.videoId }
                edit.putString(ENTRIES, write((fresh + read(context).filter { it.videoId !in ids }).sortedByDescending { it.published }.take(MAX_ENTRIES)))
            }
            edit.commit()
        }
        if (fresh.isNotEmpty()) changed()
        return fresh
    }

    private fun forget(context: Context, channelIds: Set<String>) {
        val gone = synchronized(storing) {
            val edit = store(context).edit()
            channelIds.forEach { edit.remove(STATE + it) }
            val (dropped, left) = read(context).partition { it.channelId in channelIds }
            if (dropped.isNotEmpty()) edit.putString(ENTRIES, write(left))
            edit.commit()
            dropped.mapTo(HashSet()) { it.videoId }
        }
        NewsNotifier.cancel(context, gone)
    }

    private fun changed() = changeCount.update { it + 1 }

    private fun store(context: Context): SharedPreferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun stateOf(context: Context, channelId: String): ChannelState? = store(context).getString(STATE + channelId, null)?.let(ChannelState::from)

    private fun read(context: Context): List<NewsEntry> = runCatching {
        val all = JSONArray(store(context).getString(ENTRIES, null) ?: return emptyList())
        (0 until all.length()).map { i ->
            all.getJSONObject(i).run { NewsEntry(getString("video"), getString("channel"), optString("name"), optString("title"), optLong("published"), optBoolean("unread")) }
        }
    }.getOrDefault(emptyList())

    private fun write(entries: List<NewsEntry>): String = JSONArray().also { all ->
        entries.forEach { e ->
            all.put(JSONObject().put("video", e.videoId).put("channel", e.channelId).put("name", e.channel).put("title", e.title).put("published", e.published).put("unread", e.unread))
        }
    }.toString()

    private class ChannelState(val since: Long, val isReady: Boolean = false, val known: List<String> = emptyList(), val waiting: List<String> = emptyList()) {
        override fun toString(): String = JSONObject().put("since", since).put("ready", isReady).put("known", JSONArray(known)).put("waiting", JSONArray(waiting)).toString()

        companion object {
            fun from(text: String): ChannelState? = runCatching {
                JSONObject(text).run { ChannelState(getLong("since"), optBoolean("ready"), list("known"), list("waiting")) }
            }.getOrNull()

            private fun JSONObject.list(name: String): List<String> = optJSONArray(name)?.let { a -> (0 until a.length()).map(a::getString) }.orEmpty()
        }
    }
}
