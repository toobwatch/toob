package watch.toob.tv.redesign.youtube

import watch.toob.tv.R
import android.content.Context
import android.util.Log
import watch.toob.mediaserviceinterfaces.ContentService
import watch.toob.mediaserviceinterfaces.MediaItemService
import watch.toob.mediaserviceinterfaces.data.MediaGroup
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.mediaserviceinterfaces.data.SearchOptions
import watch.toob.common.R as CR
import watch.toob.common.prefs.BlockedChannelData
import watch.toob.common.prefs.GeneralData
import watch.toob.common.prefs.SearchData
import watch.toob.common.utils.SimpleEditDialog
import watch.toob.common.utils.Utils
import watch.toob.common.app.models.data.SimpleMediaItem
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.data.VideoGroup
import watch.toob.common.app.models.local.LocalHistory
import watch.toob.common.app.models.local.ChannelFaces
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.common.app.presenters.ChannelPresenter
import watch.toob.common.app.presenters.ChannelUploadsPresenter
import watch.toob.common.app.presenters.PlaybackPresenter
import watch.toob.common.app.presenters.service.SidebarService
import watch.toob.common.misc.AppDataSourceManager
import watch.toob.common.misc.DeviceKind
import watch.toob.common.misc.MediaServiceManager
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.DetailsRepository
import watch.toob.tv.redesign.data.FeedRepository
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.MetaRepository
import watch.toob.tv.redesign.data.OwnRepository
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
import watch.toob.tv.redesign.data.withViewsWord
import watch.toob.tv.redesign.data.withoutDoubledWord
import watch.toob.tv.redesign.data.withoutMarks
import watch.toob.youtubeapi.rss.RssTexts
import watch.toob.youtubeapi.service.YouTubeServiceManager
import watch.toob.youtubeapi.service.data.YouTubeMediaGroup
import watch.toob.youtubeapi.service.data.YouTubeMediaItem
import watch.toob.youtubeapi.service.internal.MediaServiceData
import io.reactivex.Observable
import io.reactivex.disposables.CompositeDisposable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import watch.toob.tv.redesign.data.RowPager

private typealias GroupsSource = Pair<String, () -> Observable<List<MediaGroup>>>

class YouTubeFeedRepository(
    private val context: Context,
    private val content: ContentService = YouTubeServiceManager.instance().contentService,
    private val mediaItemService: MediaItemService = YouTubeServiceManager.instance().mediaItemService,
) : FeedRepository, DetailsRepository, SectionsRepository, SearchRepository, RowPager, MetaRepository, OwnRepository {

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
    private val unfilteredRows: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())
    private val pageFailures = ConcurrentHashMap<String, Int>()

    override suspend fun more(row: FeedRow): List<VideoCard> {
        val known = row.items.mapTo(HashSet()) { it.videoId }
        repeat(REFILL_PAGES) {
            val group = groups[row.key] ?: return emptyList()
            if (group.nextPageKey.isNullOrEmpty()) {
                groups.remove(row.key)
                return emptyList()
            }
            val next = try {
                nextPage(group, row.title)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (canTryAgain(row.key)) throw e
                null
            }
            pageFailures.remove(row.key)
            if (next == null) {
                groups.remove(row.key)
                return emptyList()
            }
            groups[row.key] = next
            val cards = next.mediaItems.orEmpty().filter { it != null && (row.key in unfilteredRows || !isBlocked(it)) }.mapNotNull { it?.let { item -> toCard(item, next) } }.filter { known.add(it.videoId) }
            Log.i(TAG, "more for '${row.title}': ${cards.size} new, next page ${!next.nextPageKey.isNullOrEmpty()}")
            if (cards.isNotEmpty()) return cards
        }
        return emptyList()
    }

    private fun canTryAgain(rowKey: String): Boolean {
        val failures = if (Connection.isOnline(context)) (pageFailures[rowKey] ?: 0) + 1 else 0
        pageFailures[rowKey] = failures
        return failures < MAX_PAGE_FAILURES
    }

    private suspend fun nextPage(group: MediaGroup, title: String): MediaGroup? = suspendCancellableCoroutine { cont ->
        val disposable = content.continueGroupObserve(group).subscribe(
            { page -> if (cont.isActive) cont.resume(page) },
            { error -> Log.w(TAG, "more for $title failed: ${error.message}"); if (cont.isActive) cont.resumeWithException(error) },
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

    private val ownItems = ConcurrentHashMap<String, MediaItem>()
    private val asked: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

    fun mediaItem(key: String): MediaItem? = ownItems[key] ?: mediaItems[key]

    override fun channels(): List<VideoCard> = LocalSubscriptions.read().mapNotNull { channel ->
        ownCard("own", channel.id, Video().apply {
            title = channel.title
            channelId = channel.id
            cardImageUrl = channel.iconUrl
            itemType = MediaItem.TYPE_CHANNEL
        })
    }

    override fun favorites(): List<VideoCard> = SidebarService.instance(context).favorites.mapNotNull { video ->
        if (isChannel(video)) ChannelFaces.learn(video.channelId, video.title, video.cardImageUrl)
        SidebarService.favoriteId(video)?.let { ownCard("favorite", it, video) }
    }

    override suspend fun complete(withChannels: Boolean) {
        if (!Connection.isOnline(context)) return
        val favorites = SidebarService.instance(context)
        val channels = if (withChannels && LocalSubscriptions.isActive) LocalSubscriptions.read().filter { it.title.isNullOrBlank() || it.iconUrl.isNullOrBlank() }.map { it.id } else emptyList()
        val pinned = favorites.favorites.filter { isChannel(it) && (it.title.isNullOrBlank() || it.cardImageUrl.isNullOrBlank()) }.mapNotNull { it.channelId }
        (channels + pinned).distinct().filter { it.startsWith("UC") && it !in asked }.take(COMPLETE_MAX).forEach { id ->
            val header = ChannelHeaderRepository.load(id)
            currentCoroutineContext().ensureActive()
            asked += id
            if (header == null) return@forEach
            LocalSubscriptions.describe(id, header.title, header.avatarUrl)
            favorites.describeFavorite(id, header.title, header.avatarUrl)
        }
    }

    private fun isChannel(video: Video): Boolean = video.playlistId == null && !video.isPlaylistAsChannel

    private fun ownCard(prefix: String, id: String, video: Video): VideoCard? {
        val isChannel = isChannel(video)
        val label = text(if (isChannel) R.string.toob_channel else R.string.toob_playlist)
        val title = video.title?.takeIf { it.isNotBlank() } ?: label
        if (isChannel && isChannelBlocked(id, title)) return null
        val key = "$prefix-$id"
        ownItems[key] = SimpleMediaItem.from(video)
        val count = if (isChannel) null else video.badge?.let { COUNT.find(it) }?.value
        val owner = if (isChannel) "" else video.secondTitle?.toString().orEmpty().split(META_PARTS).map { it.trim() }
            .firstOrNull { part -> part.isNotEmpty() && !part.startsWith("@") && !part.first().isDigit() && !part.equals(label, ignoreCase = true) && !part.equals("Playlist", ignoreCase = true) && !part.equals(title, ignoreCase = true) }.orEmpty()
        return VideoCard(
            key = key, videoId = id, title = title, channel = owner, meta = label, thumbnailUrl = video.cardImageUrl,
            backdropUrls = if (isChannel) emptyList() else backdropsOf(video.cardImageUrl), duration = count, progress = 0f, isLive = false,
            browseId = id, kind = if (isChannel) CardKind.CHANNEL else CardKind.PLAYLIST,
        )
    }

    private fun backdropsOf(imageUrl: String?): List<String> {
        val id = imageUrl?.let { VIDEO_IMAGE.find(it) }?.groupValues?.get(1)
        return listOfNotNull(id?.let { "https://i.ytimg.com/vi/$it/maxresdefault.jpg" }, imageUrl)
    }

    fun shortsGroup(row: FeedRow): VideoGroup {
        val group = VideoGroup.from(ArrayList<Video>())
        group.isShortsRow = true
        group.type = MediaGroup.TYPE_SHORTS
        group.title = row.title
        group.id = System.identityHashCode(group)
        row.items.forEach { card -> mediaItems[card.key]?.let { group.add(Video.from(it).also(::applyTitle)) } }
        groups[row.key]?.let { page ->
            VideoGroup.from(group, page)
            val shown = row.items.mapTo(HashSet()) { it.videoId }
            group.videos.filter { it.videoId !in shown }.forEach { group.remove(it) }
        }
        return group
    }

    private fun text(id: Int, vararg args: Any): String = context.getString(id, *args)

    override fun sections(): List<Section> = listOf(
        Section(SectionIds.HOME, text(R.string.toob_section_home), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.SUBSCRIPTIONS, text(R.string.toob_section_subscriptions), SectionLayout.GRID, requiresSignIn = false),
        Section(SectionIds.HISTORY, text(R.string.toob_section_history), SectionLayout.GRID, requiresSignIn = false),
        Section(SectionIds.PLAYLISTS, text(R.string.toob_section_playlists), SectionLayout.ROWS, requiresSignIn = true),
        Section(SectionIds.SHORTS, text(R.string.toob_section_shorts), SectionLayout.GRID, requiresSignIn = false),
        Section(SectionIds.MUSIC, text(R.string.toob_section_music), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.GAMING, text(R.string.toob_section_gaming), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.NEWS, text(R.string.toob_section_news), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.LIVE, text(R.string.toob_section_live), SectionLayout.ROWS, requiresSignIn = false),
        Section(SectionIds.SPORTS, text(R.string.toob_section_sports), SectionLayout.ROWS, requiresSignIn = false),
    )

    override fun feed(section: Section): Flow<List<FeedRow>> = load(section, strict = false)

    override fun fresh(section: Section): Flow<List<FeedRow>> = load(section, strict = true)

    override fun keep(rows: List<FeedRow>) {
        rows.forEach { row ->
            groups[row.key]
            row.items.forEach { mediaItems[it.key] }
        }
    }

    private fun ownHistory(): Flow<List<FeedRow>> = flow {
        emit(listOfNotNull(toRow(LocalHistory.asGroup(), 0, filtered = false)))
    }.flowOn(Dispatchers.IO)

    private fun load(section: Section, strict: Boolean): Flow<List<FeedRow>> {
        if (section.id == SectionIds.HISTORY && LocalHistory.isActive) return ownHistory()
        if (section.id == SectionIds.SUBSCRIPTIONS && LocalSubscriptions.isActive) return ownSubscriptions()
        val sources = sourcesOf(section)
        return rows(sources, stopIfFirstHasRows = section.id == SectionIds.HOME, filtered = section.id !in OwnSections, strict = strict)
    }

    private fun sourcesOf(section: Section): List<GroupsSource> = when (section.id) {
        SectionIds.HOME -> homeSources()
        SectionIds.SUBSCRIPTIONS -> listOf(single("subscriptions") { content.getSubscriptionsObserve() })
        SectionIds.HISTORY -> listOf(single("history") { content.getHistoryObserve() })
        SectionIds.PLAYLISTS -> listOf("playlists" to { content.getPlaylistRowsObserve() })
        SectionIds.SHORTS -> listOf(single("shorts") { content.getShortsObserve() })
        SectionIds.MUSIC -> listOf("music" to { content.getMusicObserve() })
        SectionIds.GAMING -> listOf("gaming" to { content.getGamingObserve() })
        SectionIds.NEWS -> listOf("news" to { content.getNewsObserve() })
        SectionIds.LIVE -> listOf("live" to { content.getLiveObserve() })
        SectionIds.SPORTS -> listOf("sports" to { content.getSportsObserve() })
        else -> emptyList()
    }

    private fun ownSubscriptions(): Flow<List<FeedRow>> {
        val channels = LocalSubscriptions.byActivity()
        if (channels.isEmpty()) return flowOf(emptyList())
        val key = "row-${rowSeq.incrementAndGet()}-own-subscriptions"
        return callbackFlow<MediaGroup> {
            val disposable = content.getSubscriptionFeedObserve(channels).subscribe(
                { group -> trySend(group) },
                { error ->
                    Log.w(TAG, "own subscriptions failed", error)
                    close(FeedLoadException(text(R.string.toob_feed_failed), error))
                },
                { close() },
            )
            awaitClose { disposable.dispose() }
        }.conflate().map { group ->
            LocalSubscriptions.noteVideos(group.mediaItems)
            listOfNotNull(toRow(withoutWatched(group), 0, filtered = true, key = key))
        }.flowOn(Dispatchers.Default)
    }

    private fun withoutWatched(group: MediaGroup): MediaGroup {
        if (!MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS)) return group
        return YouTubeMediaGroup(group.type).apply { mediaItems = group.mediaItems.orEmpty().filter { !LocalHistory.isWatched(it?.videoId) } }
    }

    override fun home(): Flow<List<FeedRow>> = rows(homeSources(), stopIfFirstHasRows = true)

    private fun homeSources(): List<GroupsSource> = listOf(
        "home" to { content.getHomeObserve() },
        "music" to { content.getMusicObserve() },
        "gaming" to { content.getGamingObserve() },
        "news" to { content.getNewsObserve() },
        "live" to { content.getLiveObserve() },
        "sports" to { content.getSportsObserve() },
    )

    override fun suggestions(query: String): Flow<List<String>> =
        if (query.isBlank() && isSearchHistoryOff()) flowOf(emptyList()) else tags(query)

    private fun tags(query: String): Flow<List<String>> = callbackFlow {
        val disposable = content.getSearchTagsObserve(query).subscribe(
            { tags -> trySend(tags.orEmpty().filterNotNull()) },
            { error -> Log.w(TAG, "suggestions failed: ${error.message}"); trySend(emptyList()); close() },
            { close() },
        )
        awaitClose { disposable.dispose() }
    }

    override fun search(query: String): Flow<List<FeedRow>> =
        flow<List<FeedRow>> {
            val blocked = AtomicBoolean()
            var found = emptyList<FeedRow>()
            val source: () -> Observable<List<MediaGroup>> = { content.getSearchObserve(query).doOnNext { groups -> if (groups.any(::hidesSome)) blocked.set(true) } }
            rows(listOf("search" to source), refillPages = REFILL_PAGES_EXTRA).map { bestChannelFirst(it, query) }.collect {
                found = it
                if (!blocked.get() || videosIn(it) > 0) emit(it)
            }
            if (blocked.get() && videosIn(found) < FEW_RESULTS) emit(found + beyondBlocked(query, found))
        }.onCompletion { if (isSearchHistoryOff()) forgetSearch(query) }

    private fun hidesSome(group: MediaGroup?): Boolean = group?.mediaItems.orEmpty().any { it != null && isBlocked(it) }

    private fun videosIn(rows: List<FeedRow>): Int = rows.sumOf { row -> row.items.count(::isVideo) }

    private fun isVideo(card: VideoCard): Boolean = card.kind == CardKind.VIDEO && !card.short

    private suspend fun beyondBlocked(query: String, found: List<FeedRow>): List<FeedRow> {
        val known = found.flatMap { it.items }.mapTo(HashSet()) { it.videoId }
        val extra = mutableListOf<FeedRow>()
        for (options in WIDER_SEARCHES) {
            var page = emptyList<FeedRow>()
            rows(listOf("wider search" to { content.getSearchObserve(query, options) }), refillPages = 1)
                .catch { Log.w(TAG, "wider search failed: ${it.message}") }
                .collect { page = it }
            page.forEach { row ->
                val fresh = row.items.filter { isVideo(it) && known.add(it.videoId) }
                if (fresh.isNotEmpty()) extra += row.copy(items = fresh)
            }
            if (videosIn(found) + videosIn(extra) >= FEW_RESULTS) break
        }
        return extra
    }

    override fun playlists(query: String): Flow<List<VideoCard>> =
        rows(listOf("playlists" to { content.getSearchObserve(query, SearchOptions.TYPE_PLAYLIST) }))
            .map { found -> found.flatMap { it.items }.filter { it.kind == CardKind.PLAYLIST } }
            .onCompletion { if (isSearchHistoryOff()) forgetSearch(query) }

    private fun bestChannelFirst(rows: List<FeedRow>, query: String): List<FeedRow> {
        val row = rows.firstOrNull() ?: return rows
        val wanted = plainName(query)
        val channels = rows.flatMap { it.items }.filter { it.kind == CardKind.CHANNEL }
        val best = channels.firstOrNull { plainName(it.title) == wanted } ?: channels.firstOrNull { isSimilar(plainName(it.title), wanted) } ?: return rows
        return listOf(row.copy(items = listOf(best) + row.items.filter { it.key != best.key })) + rows.drop(1).map { other -> other.copy(items = other.items.filter { it.key != best.key }) }
    }

    private fun plainName(text: String): String = text.lowercase().filter { it.isLetterOrDigit() }

    private fun isSimilar(name: String, wanted: String): Boolean =
        minOf(name.length, wanted.length) >= SIMILAR_NAME_LENGTH && (wanted in name || name in wanted)

    private fun isSearchHistoryOff(): Boolean = SearchData.instance(context).isSearchHistoryDisabled

    private fun forgetSearch(query: String) {
        MediaServiceManager.instance().removeSearchTag(query)
        MediaServiceManager.instance().clearSearchHistory()
    }

    private fun isBlocked(item: MediaItem): Boolean {
        val blocked = BlockedChannelData.instance(context)
        if (blocked.isEmpty) return false
        val video = Video.from(item) ?: return false
        return blocked.containsVideo(item.videoId)
                || blocked.containsChannel(video.channelId, runCatching { video.getAuthor() }.getOrNull())
                || item.videoId != null && blocked.containsChannel(video.channelId, channelOf(item))
    }

    override fun isHidden(card: VideoCard): Boolean =
        mediaItem(card.key)?.let { if (card.kind == CardKind.CHANNEL) isChannelBlocked(card.videoId, card.title) else isBlocked(it) }
            ?: BlockedChannelData.instance(context).containsChannel(null, card.channel)

    override fun details(card: VideoCard): Flow<VideoDetails> = callbackFlow {
        val item = mediaItems[card.key]
        val source = if (item != null) mediaItemService.getMetadataObserve(item)
                     else mediaItemService.getMetadataObserve(card.videoId)
        val disposable = source.subscribe(
            { meta ->
                if (meta == null) return@subscribe
                val related = meta.suggestions.orEmpty()
                    .mapIndexedNotNull { index, group -> group?.let { toRow(it, index, filtered = true) } }
                trySend(
                    VideoDetails(
                        videoId = meta.videoId ?: card.videoId,
                        title = meta.title ?: card.title,
                        channel = meta.author?.split(META_PARTS)?.first()?.trim()?.ifBlank { null } ?: card.channel,
                        channelAvatarUrl = meta.authorImageUrl,
                        subscribers = meta.subscriberCount,
                        views = meta.viewCount?.takeIf { it.any(Char::isLetterOrDigit) },
                        likes = formatLikes(meta.likeCount),
                        published = meta.publishedDate?.takeIf { it.any(Char::isLetterOrDigit) },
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

    private fun rows(sources: List<GroupsSource>, stopIfFirstHasRows: Boolean = false, filtered: Boolean = true, strict: Boolean = false, refillPages: Int = REFILL_PAGES): Flow<List<FeedRow>> = callbackFlow {
        val rows = mutableListOf<FeedRow>()
        val emptied = mutableListOf<MediaGroup>()
        val disposables = CompositeDisposable()
        var failure: Throwable? = null

        suspend fun refill() {
            for (group in emptied.take(REFILL_ROWS)) {
                val row = try {
                    refilled(group, rows.size, if (rows.isEmpty()) refillPages else minOf(refillPages, REFILL_PAGES_EXTRA))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (rows.isEmpty()) failure = e
                    null
                } ?: continue
                rows += row
                trySend(rows.toList())
            }
        }

        fun end() {
            when {
                rows.isNotEmpty() && !(strict && failure != null) -> close()
                failure != null || !Connection.isOnline(context) -> close(FeedLoadException(text(R.string.toob_feed_failed), failure))
                else -> { trySend(emptyList()); close() }
            }
        }

        fun finish() {
            if (emptied.isEmpty()) return end()
            launch {
                refill()
                end()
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
                        groups?.filterNotNull()?.forEach { group ->
                            val row = toRow(group, rows.size, filtered)
                            if (row != null) rows += row else if (filtered && isEmptied(group)) emptied += group
                        }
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

    private fun isEmptied(group: MediaGroup): Boolean =
        !group.nextPageKey.isNullOrEmpty() && group.mediaItems.orEmpty().let { items -> items.isEmpty() || items.any { it != null && isBlocked(it) } }

    private suspend fun refilled(group: MediaGroup, index: Int, pages: Int): FeedRow? {
        val title = group.title.orEmpty()
        var last = group
        repeat(pages) { page ->
            if (last.nextPageKey.isNullOrEmpty()) return null
            val next = try {
                nextPage(last, title)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (page == 0) throw e
                null
            } ?: return null
            Log.i(TAG, "refill for '$title': page ${page + 1}")
            toRow(next, index, filtered = true)?.let { return it.copy(title = title) }
            last = next
        }
        return null
    }

    private fun toRow(group: MediaGroup, index: Int, filtered: Boolean, key: String? = null): FeedRow? {
        val cards = group.mediaItems.orEmpty().filter { it != null && !(filtered && isBlocked(it)) }.mapNotNull { it?.let { item -> toCard(item, group) } }.distinctBy { it.videoId }
        if (cards.isEmpty()) return null
        val title = group.title.orEmpty()
        val rowKey = key ?: "row-${rowSeq.incrementAndGet()}-$index-${group.type}-${title.hashCode()}"
        groups[rowKey] = group
        if (!filtered) unfilteredRows += rowKey
        return FeedRow(key = rowKey, title = title, items = cards)
    }

    private fun toCard(item: MediaItem, group: MediaGroup): VideoCard? =
        toCard(item) ?: if (group.type == MediaGroup.TYPE_SEARCH) toBrowseCard(item) else null

    private fun toBrowseCard(item: MediaItem): VideoCard? {
        if (item.videoId != null) return null
        val id = item.channelId ?: item.playlistId ?: return null
        val kind = when {
            item.type == MediaItem.TYPE_PLAYLIST -> CardKind.PLAYLIST
            item.type == MediaItem.TYPE_CHANNEL && id.startsWith("UC") -> CardKind.CHANNEL
            else -> return null
        }
        val title = item.title?.takeIf { it.isNotBlank() } ?: return null
        val isChannel = kind == CardKind.CHANNEL
        if (isChannel && isChannelBlocked(id, title)) return null
        if (isChannel) ChannelFaces.learn(id, title, item.cardImageUrl)
        val key = "$id-${System.identityHashCode(item)}"
        mediaItems[key] = item
        val label = text(if (isChannel) R.string.toob_channel else R.string.toob_playlist)
        val owner = if (isChannel) "" else item.author?.takeIf { it.isNotBlank() && !it.startsWith("@") }.orEmpty().split(META_PARTS).first().trim()
        val facts = item.secondTitle?.toString().orEmpty().split(META_PARTS).map { it.trim() }
            .filter { part -> part.isNotEmpty() && !part.startsWith("@") && listOf(label, owner, title).none { it.equals(part, ignoreCase = true) } }
        return VideoCard(
            key = key,
            videoId = id,
            title = title,
            channel = owner,
            meta = (listOf(label) + facts).joinToString(SEPARATOR),
            thumbnailUrl = item.cardImageUrl,
            backdropUrls = listOfNotNull(item.cardImageUrl),
            duration = if (isChannel) null else item.badgeText?.ifBlank { null },
            progress = 0f,
            isLive = false,
            browseId = id,
            kind = kind,
        )
    }

    private fun isChannelBlocked(id: String, name: String): Boolean =
        BlockedChannelData.instance(context).containsChannel(id, name)

    private fun isPlainViews(item: MediaItem, part: String): Boolean =
        item is YouTubeMediaItem && item.viewCount > 0 && withoutMarks(part) == RssTexts.views(item.viewCount.toLong())

    private fun toCard(item: MediaItem): VideoCard? {
        val videoId = item.videoId ?: return null
        val key = "$videoId-${System.identityHashCode(item)}"
        mediaItems[key] = item
        val channel = channelOf(item)
        val meta = item.secondTitle?.toString()
            ?.split(META_PARTS)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() && !it.equals(channel, ignoreCase = true) && !it.startsWith("@") }
            ?.map { if (isPlainViews(item, it)) text(R.string.toob_views, it) else withoutDoubledWord(it) }
            ?.let { parts -> withViewsWord(parts) { text(R.string.toob_views, it) } }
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

    private fun channelOf(item: MediaItem): String {
        val author = item.author?.takeIf { it.isNotBlank() && !it.startsWith("@") }
        return (author ?: channelFromSubtitle(item.secondTitle?.toString())).orEmpty().split(META_PARTS).first().trim()
    }

    private fun channelFromSubtitle(subtitle: String?): String? {
        val parts = subtitle?.split(META_PARTS)?.map { it.trim() }?.filter { it.isNotEmpty() && !it.equals("LIVE", true) } ?: return null
        if (parts.size < 2) return null
        val pick = if (parts.size < 4 || parts[1].first().isDigit()) parts[0] else parts[1]
        if (pick.first().isDigit() || parts.size < 3 && pick.any { it.isDigit() }) return null
        return pick.takeUnless { p -> (Locale.getDefault().language !in listOf("de", "en") && COUNT_FIRST.containsMatchIn(p)) || p.any { it.isDigit() } && META_WORDS.any { p.contains(it, ignoreCase = true) } }
    }

    private fun formatLikes(raw: String?): String? {
        val s = raw?.trim()?.takeIf { it.any(Char::isDigit) } ?: return null
        val m = LIKES.matchEntire(s) ?: return if (SHORT_NUMBER.matches(s)) text(R.string.toob_likes_count, s) else s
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
        const val REFILL_PAGES = 5
        const val REFILL_PAGES_EXTRA = 2
        const val REFILL_ROWS = 3
        const val FEW_RESULTS = 8
        val WIDER_SEARCHES = intArrayOf(SearchOptions.SORT_BY_VIEW_COUNT, SearchOptions.FEATURE_4K, SearchOptions.UPLOAD_DATE_TODAY)
        const val MAX_PAGE_FAILURES = 6
        const val SIMILAR_NAME_LENGTH = 3
        const val COMPLETE_MAX = 20
        val COUNT = Regex("""\d[\d.,]*""")
        val VIDEO_IMAGE = Regex("""/vi(?:_webp)?/([\w-]{11})/""")
        val OwnSections = setOf(SectionIds.HISTORY, SectionIds.PLAYLISTS)
        val META_WORDS = listOf("Aufruf", "view", "Zuschauer", "watching", "vor ", " ago", "Abonnent", "subscriber", "조회수", "hace ", "il y a", "há ")
        val COUNT_FIRST = Regex("""^\d[\d.,\s]*\p{L}*[.]?\s+\p{L}""")
        val SHORT_NUMBER = Regex("""^\d[\d.,\s\u00A0]*\p{L}{1,4}\.?$""")
        val LIKES = Regex("""^([\d.,]+)\s*([KMBkmb]?)$""")
        val META_PARTS = Regex("""\s*[•·|]\s*|[\s ]{2,}""")
    }
}

class FeedLoadException(message: String, cause: Throwable?) : Exception(message, cause)

internal fun applyTitle(video: Video) {
    if (!DeArrowCards.apply(video)) OriginalTitles.apply(video)
}

internal fun applyShownTitle(context: Context, video: Video) {
    if (DeviceKind.isTouch(context)) applyTitle(video) else OriginalTitles.apply(video)
}

class VideoPlaybackLauncher(
    private val context: Context,
    private val repository: YouTubeFeedRepository,
) : PlaybackLauncher {
    override fun play(card: VideoCard) {
        if (card.kind != CardKind.VIDEO) return browse(card)
        val item = repository.mediaItem(card.key)
        val video = if (item != null) Video.from(item) else Video.from(card.videoId).apply { isShorts = card.short }
        applyTitle(video)
        shortsShown = null
        PlaybackPresenter.instance(context).openVideo(video)
    }

    fun playShorts(card: VideoCard, row: FeedRow) {
        val group = repository.shortsGroup(row)
        val video = group.videos.firstOrNull { it.videoId == card.videoId } ?: return play(card)
        shortsShown = group
        PlaybackPresenter.instance(context).openVideo(video)
    }

    private fun browse(card: VideoCard) {
        val item = repository.mediaItem(card.key)
        val asChannel = card.kind == CardKind.CHANNEL
        val video = if (item != null) Video.from(item) else Video().apply {
            title = card.title
            channelId = card.videoId
            itemType = if (asChannel) MediaItem.TYPE_CHANNEL else MediaItem.TYPE_PLAYLIST
        }
        if (asChannel) ChannelPresenter.instance(context).openChannel(video)
        else ChannelUploadsPresenter.instance(context).openChannel(video)
    }

    private companion object {
        var shortsShown: VideoGroup? = null
    }
}

class AppSettingsRepository(private val context: Context) : SettingsRepository {
    private val items get() = AppDataSourceManager.instance().getSettingItems(context)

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
