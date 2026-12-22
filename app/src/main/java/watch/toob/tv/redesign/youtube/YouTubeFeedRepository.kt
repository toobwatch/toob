package watch.toob.tv.redesign.youtube

import watch.toob.tv.R
import android.content.Context
import android.util.Log
import watch.toob.mediaserviceinterfaces.ContentService
import watch.toob.mediaserviceinterfaces.MediaItemService
import watch.toob.mediaserviceinterfaces.data.MediaGroup
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.common.R as CR
import watch.toob.common.prefs.GeneralData
import watch.toob.common.utils.SimpleEditDialog
import watch.toob.common.utils.Utils
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.presenters.PlaybackPresenter
import watch.toob.common.misc.AppDataSourceManager
import watch.toob.common.misc.DeviceKind
import watch.toob.tv.redesign.data.DetailsRepository
import watch.toob.tv.redesign.data.FeedRepository
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.MetaRepository
import watch.toob.tv.redesign.data.PlaybackLauncher
import watch.toob.tv.redesign.data.SearchRepository
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.SectionLayout
import watch.toob.tv.redesign.data.SectionsRepository
import watch.toob.tv.redesign.data.SettingsCategory
import watch.toob.tv.redesign.data.SettingsRepository
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.data.VideoDetails
import watch.toob.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import io.reactivex.disposables.CompositeDisposable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import watch.toob.tv.redesign.data.RowPager

private typealias GroupsSource = Pair<String, () -> Observable<List<MediaGroup>>>

class YouTubeFeedRepository(
    private val context: Context,
    private val content: ContentService = YouTubeServiceManager.instance().contentService,
    private val mediaItemService: MediaItemService = YouTubeServiceManager.instance().mediaItemService,
) : FeedRepository, DetailsRepository, SectionsRepository, SearchRepository, RowPager, MetaRepository {

    private val mediaItems: MutableMap<String, MediaItem> = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, MediaItem>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MediaItem>?) = size > 3000
        }
    )

    private val groups: MutableMap<String, MediaGroup> = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, MediaGroup>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MediaGroup>?) = size > 300
        }
    )
    private val rowSeq = AtomicLong()

    override suspend fun more(row: FeedRow): List<VideoCard> {
        val known = row.items.mapTo(HashSet()) { it.videoId }
        repeat(3) {
            val group = groups[row.key] ?: return emptyList()
            if (group.nextPageKey.isNullOrEmpty()) {
                groups.remove(row.key)
                return emptyList()
            }
            val next = nextPage(group, row.title)
            if (next == null) {
                groups.remove(row.key)
                return emptyList()
            }
            groups[row.key] = next
            val cards = next.mediaItems.orEmpty().mapNotNull { it?.let(::toCard) }.filter { known.add(it.videoId) }
            Log.i(TAG, "more for '${row.title}': ${cards.size} new, next page ${!next.nextPageKey.isNullOrEmpty()}")
            if (cards.isNotEmpty()) return cards
        }
        return emptyList()
    }

    private suspend fun nextPage(group: MediaGroup, title: String): MediaGroup? = suspendCancellableCoroutine { cont ->
        val disposable = content.continueGroupObserve(group).subscribe(
            { page -> if (cont.isActive) cont.resume(page) },
            { error -> Log.w(TAG, "more for $title failed: ${error.message}"); if (cont.isActive) cont.resume(null) },
            { if (cont.isActive) cont.resume(null) },
        )
        cont.invokeOnCancellation { disposable.dispose() }
    }

    private val metas: MutableMap<String, String> = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 500
        }
    )
    private val metaSlots = Semaphore(META_PARALLEL)

    override suspend fun meta(card: VideoCard): String? {
        metas[card.videoId]?.let { return it }
        return metaSlots.withPermit { metas[card.videoId] ?: loadMeta(card.videoId)?.also { metas[card.videoId] = it } }
    }

    private suspend fun loadMeta(videoId: String): String? = suspendCancellableCoroutine { cont ->
        val disposable = mediaItemService.getPreviewObserve(videoId).subscribe(
            { meta ->
                val text = listOfNotNull(meta?.viewCount, meta?.publishedAge).filter { it.isNotBlank() }.joinToString(SEPARATOR)
                if (cont.isActive) cont.resume(text.ifBlank { null })
            },
            { error -> Log.w(TAG, "meta failed: ${error.message}"); if (cont.isActive) cont.resume(null) },
            { if (cont.isActive) cont.resume(null) },
        )
        cont.invokeOnCancellation { disposable.dispose() }
    }

    fun mediaItem(key: String): MediaItem? = mediaItems[key]

    private fun text(id: Int, vararg args: Any): String = context.getString(id, *args)

    override fun sections(): List<Section> = listOf(
        Section(SectionIds.HOME, text(R.string.toob_section_home), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.SUBSCRIPTIONS, text(R.string.toob_section_subscriptions), SectionLayout.GRID, requiresSignIn = true),
        Section(SectionIds.HISTORY, text(R.string.toob_section_history), SectionLayout.GRID, requiresSignIn = true),
        Section(SectionIds.PLAYLISTS, text(R.string.toob_section_playlists), SectionLayout.ROWS, requiresSignIn = true),
        Section(SectionIds.SHORTS, text(R.string.toob_section_shorts), SectionLayout.GRID, requiresSignIn = false),
        Section(SectionIds.MUSIC, text(R.string.toob_section_music), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.GAMING, text(R.string.toob_section_gaming), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.NEWS, text(R.string.toob_section_news), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.LIVE, text(R.string.toob_section_live), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.SPORTS, text(R.string.toob_section_sports), SectionLayout.ROWS, requiresSignIn = false),
    )

    override fun feed(section: Section): Flow<List<FeedRow>> = when (section.id) {
        SectionIds.HOME -> home()
        SectionIds.SUBSCRIPTIONS -> rows(listOf(single("subscriptions") { content.getSubscriptionsObserve() }))
        SectionIds.HISTORY -> rows(listOf(single("history") { content.getHistoryObserve() }))
        SectionIds.PLAYLISTS -> rows(listOf("playlists" to { content.getPlaylistRowsObserve() }))
        SectionIds.SHORTS -> rows(listOf(single("shorts") { content.getShortsObserve() }))
        SectionIds.MUSIC -> rows(listOf("music" to { content.getMusicObserve() }))
        SectionIds.GAMING -> rows(listOf("gaming" to { content.getGamingObserve() }))
        SectionIds.NEWS -> rows(listOf("news" to { content.getNewsObserve() }))
        SectionIds.LIVE -> rows(listOf("live" to { content.getLiveObserve() }))
        SectionIds.SPORTS -> rows(listOf("sports" to { content.getSportsObserve() }))
        else -> rows(emptyList())
    }

    override fun home(): Flow<List<FeedRow>> = rows(
        listOf(
            "home" to { content.getHomeObserve() },
            "music" to { content.getMusicObserve() },
            "gaming" to { content.getGamingObserve() },
            "news" to { content.getNewsObserve() },
            "live" to { content.getLiveObserve() },
            "sports" to { content.getSportsObserve() },
        ),
        stopIfFirstHasRows = true,
    )

    override fun suggestions(query: String): Flow<List<String>> = callbackFlow {
        val disposable = content.getSearchTagsObserve(query).subscribe(
            { tags -> trySend(tags.orEmpty().filterNotNull()) },
            { error -> Log.w(TAG, "suggestions failed: ${error.message}"); trySend(emptyList()); close() },
            { close() },
        )
        awaitClose { disposable.dispose() }
    }

    override fun search(query: String): Flow<List<FeedRow>> =
        rows(listOf("search" to { content.getSearchObserve(query) }))

    override fun details(card: VideoCard): Flow<VideoDetails> = callbackFlow {
        val item = mediaItems[card.key]
        val source = if (item != null) mediaItemService.getMetadataObserve(item)
                     else mediaItemService.getMetadataObserve(card.videoId)
        val disposable = source.subscribe(
            { meta ->
                if (meta == null) return@subscribe
                val related = meta.suggestions.orEmpty()
                    .mapIndexedNotNull { index, group -> group?.let { toRow(it, index) } }
                trySend(
                    VideoDetails(
                        videoId = meta.videoId ?: card.videoId,
                        title = meta.title ?: card.title,
                        channel = meta.author?.split(META_PARTS)?.first()?.trim()?.ifBlank { null } ?: card.channel,
                        channelAvatarUrl = meta.authorImageUrl,
                        subscribers = meta.subscriberCount,
                        views = meta.viewCount,
                        likes = formatLikes(meta.likeCount),
                        published = meta.publishedDate,
                        description = meta.description?.trim()?.ifBlank { null },
                        related = related,
                    )
                )
            },
            { error ->
                Log.w(TAG, "details failed: ${error.message}")
                close(error)
            },
            { close() },
        )
        awaitClose { disposable.dispose() }
    }

    private fun single(name: String, source: () -> Observable<MediaGroup>): GroupsSource =
        name to { source().map { group -> listOf(group) } }

    private fun rows(sources: List<GroupsSource>, stopIfFirstHasRows: Boolean = false): Flow<List<FeedRow>> = callbackFlow {
        val rows = mutableListOf<FeedRow>()
        val disposables = CompositeDisposable()
        var failure: Throwable? = null

        fun finish() {
            when {
                rows.isNotEmpty() -> close()
                failure != null -> close(FeedLoadException(text(R.string.toob_feed_failed), failure))
                else -> { trySend(emptyList()); close() }
            }
        }

        fun loadAt(index: Int) {
            if (index >= sources.size) return finish()
            val (name, source) = sources[index]
            val advance = {
                if (index == 0 && stopIfFirstHasRows && rows.isNotEmpty()) finish() else loadAt(index + 1)
            }
            val observable = try {
                source()
            } catch (e: Exception) {
                Log.w(TAG, "$name could not start: ${e.message}")
                return advance()
            }
            Log.i(TAG, "Loading $name")
            disposables.add(
                observable.subscribe(
                    { groups ->
                        groups?.forEach { group -> group?.let { toRow(it, rows.size) }?.let { rows += it } }
                        Log.i(TAG, "$name: ${groups?.size ?: 0} groups, ${rows.size} rows total")
                        if (rows.isNotEmpty()) trySend(rows.toList())
                    },
                    { error ->
                        Log.w(TAG, "$name failed", error)
                        failure = error
                        advance()
                    },
                    { advance() },
                )
            )
        }

        loadAt(0)
        awaitClose { disposables.dispose() }
    }

    private fun toRow(group: MediaGroup, index: Int): FeedRow? {
        val cards = group.mediaItems.orEmpty().mapNotNull { it?.let(::toCard) }
        if (cards.isEmpty()) return null
        val title = group.title.orEmpty()
        val key = "row-${rowSeq.incrementAndGet()}-$index-${group.type}-${title.hashCode()}"
        groups[key] = group
        return FeedRow(key = key, title = title, items = cards)
    }

    private fun toCard(item: MediaItem): VideoCard? {
        val videoId = item.videoId ?: return null
        val key = "$videoId-${System.identityHashCode(item)}"
        mediaItems[key] = item
        val author = item.author?.takeIf { it.isNotBlank() && !it.startsWith("@") }
        val channel = (author ?: channelFromSubtitle(item.secondTitle?.toString())).orEmpty().split(META_PARTS).first().trim()
        val meta = item.secondTitle?.toString()
            ?.split(META_PARTS)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() && !it.equals(channel, ignoreCase = true) && !it.startsWith("@") }
            ?.joinToString(SEPARATOR)
            ?.ifBlank { null }
        return VideoCard(
            key = key,
            videoId = videoId,
            title = item.title.orEmpty(),
            channel = channel,
            meta = meta,
            thumbnailUrl = item.cardImageUrl,
            backdropUrls = listOfNotNull(
                "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
                "https://i.ytimg.com/vi/$videoId/sddefault.jpg",
                item.backgroundImageUrl,
                item.cardImageUrl,
            ),
            duration = formatDuration(item.durationMs),
            progress = item.percentWatched.coerceIn(0, 100) / 100f,
            isLive = item.isLive,
            short = item.isShorts,
            browseId = when (item.type) { MediaItem.TYPE_CHANNEL -> item.channelId ?: "channel"; MediaItem.TYPE_PLAYLIST -> item.playlistId ?: "playlist"; else -> null },
        )
    }

    private fun channelFromSubtitle(subtitle: String?): String? {
        val parts = subtitle?.split(META_PARTS)?.map { it.trim() }?.filter { it.isNotEmpty() && !it.equals("LIVE", true) } ?: return null
        val pick = when {
            parts.isEmpty() -> return null
            parts.size < 4 -> parts[0]
            else -> parts[1]
        }
        return pick.takeUnless { p -> (Locale.getDefault().language !in listOf("de", "en") && COUNT_FIRST.containsMatchIn(p)) || p.any { it.isDigit() } && META_WORDS.any { p.contains(it, ignoreCase = true) } }
    }

    private fun formatLikes(raw: String?): String? {
        val s = raw?.trim()?.ifBlank { null } ?: return null
        val m = LIKES.matchEntire(s) ?: return s
        val (number, suffix) = m.destructured
        val unit = when (suffix.uppercase()) {
            "K" -> text(R.string.toob_unit_thousand)
            "M" -> text(R.string.toob_unit_million)
            "B" -> text(R.string.toob_unit_billion)
            else -> ""
        }
        val shown = if (unit.isEmpty()) {
            number.filter { it.isDigit() }.toLongOrNull()?.let { String.format(Locale.getDefault(), "%,d", it) } ?: number
        } else number
        return if (unit.isEmpty() && shown == "1") text(R.string.toob_likes_one) else text(R.string.toob_likes_count, "$shown$unit")
    }

    private fun formatDuration(ms: Long): String? {
        if (ms <= 0) return null
        val h = TimeUnit.MILLISECONDS.toHours(ms)
        val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
        val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private companion object {
        const val TAG = "FeedRepository"
        const val SEPARATOR = " · "
        const val META_PARALLEL = 2
        val META_WORDS = listOf("Aufruf", "view", "Zuschauer", "watching", "vor ", " ago", "Abonnent", "subscriber", "조회수", "hace ", "il y a", "há ")
        val COUNT_FIRST = Regex("""^\d[\d.,\s]*\p{L}*[.]?\s+\p{L}""")
        val LIKES = Regex("""^([\d.,]+)\s*([KMBkmb]?)$""")
        val META_PARTS = Regex("""\s*[•·|]\s*|[\s ]{2,}""")
    }
}

class FeedLoadException(message: String, cause: Throwable?) : Exception(message, cause)

class VideoPlaybackLauncher(
    private val context: Context,
    private val repository: YouTubeFeedRepository,
) : PlaybackLauncher {
    override fun play(card: VideoCard) {
        val item = repository.mediaItem(card.key)
        val video = if (item != null) Video.from(item) else Video.from(card.videoId)
        PlaybackPresenter.instance(context).openVideo(video)
    }
}

class AppSettingsRepository(private val context: Context) : SettingsRepository {
    private val items by lazy { AppDataSourceManager.instance().getSettingItems(context) }

    override fun categories(): List<SettingsCategory> {
        val hidden = if (DeviceKind.isTouch(context)) listOf(CR.string.auto_frame_rate, CR.string.settings_remote_control).map(context::getString) else emptyList()
        return items.mapIndexed { index, item -> SettingsCategory(id = "$PREFIX$index", title = item.title) }.filter { it.title !in hidden }
    }

    override fun open(category: SettingsCategory) {
        val index = category.id.removePrefix(PREFIX).toIntOrNull() ?: return
        val action = items.getOrNull(index)?.onClick ?: return
        val password = GeneralData.instance(context).settingsPassword
        if (password == null) {
            action.run()
            return
        }
        SimpleEditDialog.showPassword(context, context.getString(CR.string.enter_settings_password), null) { typed ->
            Utils.passwordMatch(password, typed).also { if (it) Utils.post(action) }
        }
    }

    private companion object {
        const val PREFIX = "settings-"
    }
}
