package watch.toob.common.app.models.local

import io.reactivex.disposables.Disposable
import org.json.JSONArray
import org.json.JSONObject
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.playback.service.VideoStateService
import watch.toob.common.prefs.AppPrefs
import watch.toob.common.prefs.GeneralData
import watch.toob.common.prefs.PlayerTweaksData
import watch.toob.common.utils.Utils
import watch.toob.googlecommon.common.helpers.ServiceHelper
import watch.toob.mediaserviceinterfaces.data.MediaGroup
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.sharedutils.mylogger.Log
import watch.toob.sharedutils.prefs.GlobalPreferences
import watch.toob.sharedutils.rx.RxHelper
import watch.toob.youtubeapi.service.YouTubeServiceManager
import watch.toob.youtubeapi.service.data.YouTubeMediaGroup
import watch.toob.youtubeapi.service.data.YouTubeMediaItem
import watch.toob.youtubeapi.service.internal.MediaServiceData
import java.util.Locale

data class LocalVideo(
    val videoId: String,
    val title: String?,
    val author: String?,
    val channelId: String?,
    val info: String?,
    val imageUrl: String?,
    val positionMs: Long,
    val durationMs: Long,
    val viewedAt: Long,
    val isLive: Boolean = false,
    val isShorts: Boolean = false,
    val isDismissed: Boolean = false,
    val language: String? = null,
) {
    val progress: Float get() = if (durationMs > 0) (positionMs / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

object LocalHistory {
    private const val TAG = "LocalHistory"
    private const val DATA = "local_history_data"
    private const val MAX_ITEMS = 300
    private const val MAX_ITEMS_LOW_RAM = 100
    private const val PERSIST_DELAY_MS = 500L
    private const val SHORT_VIDEO_MS = 6 * 60_000L
    private const val STARTED = .02f
    private const val FINISHED = .95f
    private const val REST_MS = 30_000L
    private const val MAX_CONTINUED = 20

    private const val WATCHED = .8f

    private val lock = Any()
    private val persistLock = Any()
    private var videos: List<LocalVideo>? = null
    private var persistAction: Disposable? = null

    @JvmStatic
    val isActive: Boolean get() = !YouTubeServiceManager.instance().signInService.isSigned

    @JvmStatic
    fun read(): List<LocalVideo> = synchronized(lock) { videos ?: load().also { videos = it } }

    @JvmStatic
    fun replace(entries: List<LocalVideo>) = change { entries }

    @JvmStatic
    fun merge(entries: List<LocalVideo>) = change { own -> own + entries }

    @JvmStatic
    fun find(videoId: String?): LocalVideo? = videoId?.let { id -> read().firstOrNull { it.videoId == id } }

    @JvmStatic
    fun canResume(videoId: String?): Boolean = find(videoId)?.let(::isUnfinished) == true

    @JvmStatic
    fun isContinued(videoId: String?): Boolean =
        videoId != null && read().asSequence().filter(::isUnfinished).take(MAX_CONTINUED).any { it.videoId == videoId }

    @JvmStatic
    fun isWatched(videoId: String?): Boolean = find(videoId)?.let { !it.isLive && it.progress > WATCHED } == true

    private fun isUnfinished(video: LocalVideo): Boolean =
        !video.isDismissed && !video.isLive && !video.isShorts && video.progress > STARTED && !isFinished(video) && remembersPosition(video)

    private fun isFinished(video: LocalVideo): Boolean = video.progress >= FINISHED || video.durationMs - video.positionMs < REST_MS

    private fun remembersPosition(video: LocalVideo): Boolean =
        video.durationMs >= SHORT_VIDEO_MS || GlobalPreferences.context()?.let { PlayerTweaksData.instance(it).isRememberPositionOfShortVideosEnabled } == true

    @JvmStatic
    fun record(video: Video?, positionMs: Long, durationMs: Long) {
        val id = video?.videoId ?: return
        if (!isActive || !video.isLive && durationMs <= 0 || isPaused()) return
        val old = find(id)
        val author = first(runCatching { video.getAuthor() }.getOrNull(), old?.author)
        val (info, language) = infoOf(video, old, author)
        val entry = LocalVideo(
            videoId = id,
            title = first(video.title, old?.title, video.titleFull),
            author = author,
            channelId = first(video.channelId, old?.channelId),
            info = info,
            imageUrl = first(video.cardImageUrl, old?.imageUrl),
            positionMs = positionMs.coerceAtLeast(0),
            durationMs = durationMs.coerceAtLeast(0),
            viewedAt = System.currentTimeMillis(),
            isLive = video.isLive,
            isShorts = video.isShorts || old?.isShorts == true,
            language = language,
        )
        change { own -> own.filter { it.videoId != id } + entry }
    }

    @JvmStatic
    fun readableInfo(video: LocalVideo): String? = video.info?.takeIf { video.language == null || video.language == currentLanguage() }

    private fun infoOf(video: Video, old: LocalVideo?, author: String?): Pair<String?, String?> {
        val known = old?.info?.takeIf { old.language == currentLanguage() }
        val fresh = listOf(video.secondTitle?.toString(), video.metadataInfo, known).filter { hasNumbers(it, author) }.maxByOrNull { countNumbers(it, author) }
        if (fresh == null && hasNumbers(old?.info, author)) return old?.info to old?.language
        return first(fresh, video.secondTitle?.toString(), old?.info, video.secondTitleFull?.toString()) to currentLanguage()
    }

    private fun hasNumbers(info: String?, author: String?): Boolean = countNumbers(info, author) > 0

    private fun countNumbers(info: String?, author: String?): Int =
        if (info == null) 0 else Video.INFO_DELIM.split(info.trim()).count { part -> part.any(Char::isDigit) && !part.equals(author, ignoreCase = true) }

    private fun currentLanguage(): String = Locale.getDefault().language

    @JvmStatic
    fun remove(videoId: String) {
        change(now = true) { own -> own.filter { it.videoId != videoId } }
        VideoStateService.instance(GlobalPreferences.context())?.apply {
            removeByVideoId(videoId)
            persistNow()
        }
    }

    @JvmStatic
    fun dismiss(videoId: String) = change(now = true) { own -> own.map { if (it.videoId == videoId) it.copy(isDismissed = true) else it } }

    @JvmStatic
    fun clear() {
        change(now = true) { emptyList() }
        VideoStateService.instance(GlobalPreferences.context())?.apply {
            clear()
            persistNow()
        }
    }

    @JvmStatic
    fun asGroup(): MediaGroup {
        val hidesShorts = MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_SHORTS_HISTORY)
        return YouTubeMediaGroup(MediaGroup.TYPE_HISTORY).apply { mediaItems = read().filter { !hidesShorts || !it.isShorts }.map(::toMediaItem) }
    }

    private fun toMediaItem(video: LocalVideo): MediaItem = YouTubeMediaItem().apply {
        setType(MediaItem.TYPE_VIDEO)
        videoId = video.videoId
        title = video.title
        author = video.author
        channelId = video.channelId
        secondTitle = readableInfo(video)
        cardImageUrl = video.imageUrl ?: "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg"
        setLive(video.isLive)
        setShorts(video.isShorts)
        if (!video.isLive && video.durationMs > 0) {
            val length = ServiceHelper.millisToTimeText(video.durationMs)
            setLengthText(length)
            badgeText = length
            percentWatched = (video.progress * 100).toInt().coerceIn(if (video.positionMs > 0) 1 else 0, 100)
            if (!isFinished(video)) setStartTimeSeconds((video.positionMs / 1_000).toInt())
        }
    }

    private fun isPaused(): Boolean = GlobalPreferences.context()?.let { GeneralData.instance(it).historyState == GeneralData.HISTORY_DISABLED } != false

    private fun first(vararg texts: String?): String? = texts.firstOrNull { !it.isNullOrBlank() }

    private fun change(now: Boolean = false, block: (List<LocalVideo>) -> List<LocalVideo>) {
        synchronized(lock) {
            videos = tidy(block(read()))
            RxHelper.disposeActions(persistAction)
            persistAction = if (now) RxHelper.runAsync(::persist) else RxHelper.runAsync(::persist, PERSIST_DELAY_MS)
        }
        LocalChanges.historyChanged()
    }

    @JvmStatic
    fun persistNow() {
        synchronized(lock) { RxHelper.disposeActions(persistAction) }
        persist()
    }

    private fun tidy(entries: List<LocalVideo>): List<LocalVideo> =
        entries.sortedByDescending { it.viewedAt }.distinctBy { it.videoId }.take(if (Utils.isEnoughRam()) MAX_ITEMS else MAX_ITEMS_LOW_RAM)
            .map { if (it.language == null) it.copy(language = currentLanguage()) else it }

    private fun load(): List<LocalVideo> {
        val context = GlobalPreferences.context() ?: return emptyList()
        val data = AppPrefs.instance(context).getData(DATA)
        if (data.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(data)
            val entries = (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(::fromJson) }
            if (entries.any { it.language == null }) persistAction = RxHelper.runAsync(::persist, PERSIST_DELAY_MS)
            tidy(entries)
        } catch (e: Exception) {
            Log.e(TAG, "Unreadable history: %s", e.message)
            emptyList()
        }
    }

    private fun persist() {
        val context = GlobalPreferences.context() ?: return
        synchronized(persistLock) {
            val array = JSONArray()
            read().forEach { array.put(toJson(it)) }
            AppPrefs.instance(context).setData(DATA, array.toString())
        }
    }

    @JvmStatic
    fun toJson(video: LocalVideo): JSONObject = JSONObject()
        .put("id", video.videoId)
        .put("title", video.title)
        .put("author", video.author)
        .put("channel", video.channelId)
        .put("info", video.info)
        .put("image", video.imageUrl)
        .put("position", video.positionMs)
        .put("duration", video.durationMs)
        .put("viewed", video.viewedAt)
        .put("live", video.isLive)
        .put("short", video.isShorts)
        .put("dismissed", video.isDismissed)
        .put("language", video.language)

    @JvmStatic
    fun fromJson(json: JSONObject): LocalVideo? {
        fun text(name: String): String? = if (json.isNull(name)) null else json.optString(name).ifBlank { null }
        return LocalVideo(
            videoId = text("id") ?: return null,
            title = text("title"),
            author = text("author"),
            channelId = text("channel"),
            info = text("info"),
            imageUrl = text("image"),
            positionMs = json.optLong("position"),
            durationMs = json.optLong("duration"),
            viewedAt = json.optLong("viewed"),
            isLive = json.optBoolean("live"),
            isShorts = json.optBoolean("short"),
            isDismissed = json.optBoolean("dismissed"),
            language = text("language"),
        )
    }
}
