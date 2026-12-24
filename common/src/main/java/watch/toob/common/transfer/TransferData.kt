package watch.toob.common.transfer

import android.content.Context
import android.os.Handler
import android.os.Looper
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.local.LocalChannel
import watch.toob.common.app.models.local.LocalHistory
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.common.app.models.local.LocalVideo
import watch.toob.common.app.models.playback.service.VideoStateService
import watch.toob.common.app.presenters.service.SidebarService
import watch.toob.common.misc.ChildMode
import watch.toob.common.misc.DeviceKind
import watch.toob.common.prefs.AppPrefs
import watch.toob.common.prefs.BlockedChannelData
import watch.toob.common.prefs.DeArrowData
import watch.toob.common.prefs.GeneralData
import watch.toob.common.prefs.MainUIData
import watch.toob.common.prefs.PlayerData
import watch.toob.common.prefs.PlayerTweaksData
import watch.toob.common.prefs.SearchData
import watch.toob.common.prefs.SponsorBlockData
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.sharedutils.locale.LocaleUpdater
import watch.toob.sharedutils.mylogger.Log
import watch.toob.sharedutils.prefs.GlobalPreferences
import watch.toob.sharedutils.prefs.SharedPreferencesBase
import watch.toob.youtubeapi.service.internal.MediaServiceData
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal class TransferData(context: Context) {
    private val context = context.applicationContext
    private val prefs = AppPrefs.instance(this.context)
    private val ui = Handler(Looper.getMainLooper())

    fun device(): TransferDevice {
        val kind = if (DeviceKind.isTouch(context)) TransferKind.PHONE else TransferKind.TV
        val name = runCatching { Helpers.getUserDeviceName(context) }.getOrNull().orEmpty()
        return TransferDevice(kind, TransferDevice.cleanName(name))
    }

    fun collect(): TransferPacket {
        flush()
        val settings = LinkedHashMap<String, String>()
        groups().forEach { settings.putAll(TransferSettings.read(it, load(it))) }
        val places = LocaleUpdater(context)
        settings[TransferSettings.LANGUAGE] = places.preferredLanguage
        settings[TransferSettings.COUNTRY] = places.preferredCountry
        blocked().let { if (it.isNotEmpty()) settings[BLOCKED] = it }
        return onMain {
            TransferPacket(
                settings = settings,
                subscriptions = LocalSubscriptions.readSignedOut().filter { TransferPacket.isId(it.id) }.map { TransferChannelEntry(it.id, it.title, it.iconUrl) },
                favorites = SidebarService.instance(context).favorites.mapNotNull(::toFavorite),
                history = LocalHistory.read().filter { TransferPacket.isId(it.videoId) }.map(::toVideo),
            )
        }
    }

    fun apply(packet: TransferPacket, sender: TransferKind): TransferCounts = try {
        applyReal(packet, sender)
        packet.counts
    } catch (e: RuntimeException) {
        SharedPreferencesBase.setWriteLocked(false)
        Log.e(TAG, "Can't take over the data: %s", e.message)
        throw TransferException(TransferError.NOT_SAVED, e)
    }

    private fun applyReal(packet: TransferPacket, sender: TransferKind) {
        val isSameKind = sender == device().kind
        val subscriptions = packet.subscriptions.map { LocalChannel(it.id, clean(it.title), clean(it.iconUrl)) }
        val favorites = packet.favorites.map(::fromFavorite)
        val history = packet.history.map(::fromVideo)
        if (!flush()) throw TransferException(TransferError.NOT_SAVED)
        val fresh = groups().mapNotNull { group -> TransferSettings.merge(group, load(group), packet.settings, isSameKind)?.let { group to it } }
        onMain {
            if (subscriptions.isNotEmpty()) LocalSubscriptions.mergeSignedOut(subscriptions)
            if (favorites.isNotEmpty()) SidebarService.instance(context).mergeFavorites(favorites)
            if (history.isNotEmpty()) {
                val seen = LocalHistory.read().associate { it.videoId to it.viewedAt }
                LocalHistory.merge(history)
                mergePositions(history, seen)
            }
            packet.settings[BLOCKED]?.let(::mergeBlocked)
            BlockedChannelData.instance(context).persistNow()
        }
        onMain { }
        LocalSubscriptions.persistNow()
        LocalHistory.persistNow()
        if (!SharedPreferencesBase.awaitWrites(WRITE_TIMEOUT_MS)) throw TransferException(TransferError.NOT_SAVED)
        onMain {
            val places = LocaleUpdater(context)
            packet.settings[TransferSettings.LANGUAGE]?.takeIf(TransferSettings::isPlace)?.let(places::setPreferredLanguage)
            packet.settings[TransferSettings.COUNTRY]?.takeIf(TransferSettings::isPlace)?.let(places::setPreferredCountry)
            fresh.forEach { (group, data) -> save(group, data) }
            if (!SharedPreferencesBase.awaitWrites()) throw TransferException(TransferError.NOT_SAVED)
            SharedPreferencesBase.setWriteLocked(true)
        }
    }

    private fun groups(): List<TransferSettings.Group> {
        val isChild = ChildMode.isEnabled(context)
        return TransferSettings.groups.filter { !isChild || !it.isRestricted }
    }

    private fun load(group: TransferSettings.Group): String? =
        if (group.name == TransferSettings.MEDIA) GlobalPreferences.instance(context).mediaServiceData
        else if (group.name in SHARED) prefs.getData(group.key)
        else prefs.getProfileData(group.key)

    private fun save(group: TransferSettings.Group, data: String) {
        if (group.name == TransferSettings.MEDIA) GlobalPreferences.instance(context).mediaServiceData = data
        else if (group.name in SHARED) prefs.setData(group.key, data)
        else prefs.setProfileData(group.key, data)
    }

    private fun flush(): Boolean {
        onMain {
            GeneralData.instance(context).persistNow()
            MainUIData.instance(context).persistNow()
            PlayerData.instance(context).persistNow()
            PlayerTweaksData.instance(context).persistNow()
            BlockedChannelData.instance(context).persistNow()
            DeArrowData.instance(context).run { if (!hasData()) isReplaceThumbnailsEnabled = isReplaceThumbnailsEnabled }
            SearchData.instance(context).run { searchOptions = searchOptions }
            SponsorBlockData.instance(context).run { isDontSkipSegmentAgainEnabled = isDontSkipSegmentAgainEnabled }
        }
        onMain { }
        MediaServiceData.instance().persistAndWait()
        return SharedPreferencesBase.awaitWrites(WRITE_TIMEOUT_MS)
    }

    private fun hasData(): Boolean = prefs.getData(TransferSettings.groups.first { it.name == "titles" }.key) != null

    private fun blocked(): String = BlockedChannelData.instance(context).channelIdsWithNames
        .joinToString("\n") { "${clean(it.first).orEmpty()}\t${clean(it.second).orEmpty()}" }

    private fun mergeBlocked(text: String) {
        val data = BlockedChannelData.instance(context)
        text.split('\n').take(MAX_BLOCKED).forEach { line ->
            val id = line.substringBefore('\t').takeIf(TransferPacket::isId)
            val name = clean(line.substringAfter('\t', "").take(MAX_NAME))
            if ((id != null || name != null) && !data.containsChannel(id, name)) data.addChannel(id, name)
        }
    }

    private fun mergePositions(history: List<LocalVideo>, seen: Map<String, Long>) {
        val service = VideoStateService.instance(context) ?: return
        val states = service.states
        val own = states.toList()
        val known = own.mapTo(HashSet()) { it.video.videoId }
        val received = history.filter { !it.isLive && it.durationMs > 0 }
        val newer = received.filter { entry -> entry.videoId in known && seen[entry.videoId]?.let { entry.viewedAt > it } == true }.associateBy { it.videoId }
        val fresh = received.filter { it.videoId !in known }.sortedBy { it.viewedAt }
        if (fresh.isEmpty() && newer.isEmpty()) return
        val all = fresh.map { toState(it, 1f) } + own.map { state -> newer[state.video.videoId]?.let { toState(it, state.speed) } ?: state }
        states.clear()
        all.forEach { states.add(it) }
        service.persistNow()
    }

    private fun toState(entry: LocalVideo, speed: Float): VideoStateService.State {
        val video = Video.from(entry.videoId).apply {
            title = entry.title
            channelId = entry.channelId
            cardImageUrl = entry.imageUrl
            percentWatched = entry.progress * 100
        }
        return VideoStateService.State(video, entry.positionMs, entry.durationMs, speed)
    }

    private fun toFavorite(video: Video): TransferFavorite? {
        if (listOfNotNull(video.playlistId, video.channelId).run { isEmpty() || !all(TransferPacket::isId) }) return null
        return TransferFavorite(
            type = video.itemType,
            title = video.title,
            subtitle = video.secondTitle?.toString(),
            playlistId = video.playlistId,
            playlistParams = video.playlistParams,
            channelId = video.channelId,
            imageUrl = video.cardImageUrl,
            badge = video.badge?.toString(),
        )
    }

    private fun fromFavorite(favorite: TransferFavorite): Video = Video().apply {
        itemType = favorite.type
        title = clean(favorite.title)
        secondTitle = clean(favorite.subtitle)
        playlistId = favorite.playlistId
        playlistParams = clean(favorite.playlistParams)
        channelId = favorite.channelId
        cardImageUrl = clean(favorite.imageUrl)
        badge = clean(favorite.badge)
    }

    private fun toVideo(video: LocalVideo) = TransferVideo(
        videoId = video.videoId,
        title = video.title,
        author = video.author,
        channelId = video.channelId?.takeIf(TransferPacket::isId),
        info = LocalHistory.readableInfo(video),
        imageUrl = video.imageUrl,
        positionMs = video.positionMs,
        durationMs = video.durationMs,
        viewedAt = video.viewedAt,
        isLive = video.isLive,
        isShorts = video.isShorts,
        isDismissed = video.isDismissed,
    )

    private fun fromVideo(video: TransferVideo) = LocalVideo(
        videoId = video.videoId,
        title = clean(video.title),
        author = clean(video.author),
        channelId = video.channelId,
        info = clean(video.info),
        imageUrl = clean(video.imageUrl),
        positionMs = video.positionMs,
        durationMs = video.durationMs,
        viewedAt = minOf(video.viewedAt, System.currentTimeMillis()),
        isLive = video.isLive,
        isShorts = video.isShorts,
        isDismissed = video.isDismissed,
    )

    private fun clean(text: String?): String? = text
        ?.replace(DELIMITERS, " ")
        ?.filter { !it.isISOControl() }
        ?.take(MAX_TEXT)
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it != "null" }

    private fun <T> onMain(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        var result: Result<T>? = null
        val isTaken = AtomicBoolean()
        val done = CountDownLatch(1)
        ui.post {
            if (isTaken.compareAndSet(false, true)) {
                result = runCatching(block)
                done.countDown()
            }
        }
        if (!done.await(MAIN_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            if (isTaken.compareAndSet(false, true)) throw IllegalStateException("The app is busy")
            done.await()
        }
        return result!!.getOrThrow()
    }

    private companion object {
        const val TAG = "TransferData"
        const val BLOCKED = "blocked"
        const val WRITE_TIMEOUT_MS = 20_000L
        const val MAIN_TIMEOUT_MS = 20_000L
        const val MAX_BLOCKED = 2_000
        const val MAX_NAME = 200
        const val MAX_TEXT = 2_000
        val SHARED = setOf("sponsor", "search", "titles")
        val DELIMITERS = Regex("%[A-Z]{2}%|&(vi|ci|s[a-z]{1,4});")
    }
}
