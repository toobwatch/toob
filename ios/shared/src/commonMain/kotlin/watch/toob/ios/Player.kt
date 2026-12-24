package watch.toob.ios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

interface VideoEngine {
    val positionMs: Long
    val durationMs: Long
    val bufferedMs: Long
    val playing: Boolean
    val ready: Boolean
    val ended: Boolean
    val failed: Boolean
    val aspect: Float
    val captions: List<String>

    var onTick: (() -> Unit)?
        get() = null
        set(value) = Unit

    fun load(url: String, title: String, artist: String, imageUrl: String?, startMs: Long)
    fun retitle(title: String, imageUrl: String?, onImageFail: () -> Unit) = Unit
    fun play()
    fun pause()
    fun seek(ms: Long)
    fun speed(value: Float)
    fun limitHeight(height: Int)
    fun caption(index: Int?)
    fun unload() = Unit
    fun release()

    @Composable
    fun Surface(modifier: Modifier)
}

class RelatedCard(val key: String, val title: String, val subtitle: String, val badge: String?, val imageUrl: String?, val calmId: String? = null)

class BarSegment(val start: Float, val end: Float, val color: Color)

class NextVideo(val title: String, val channel: String, val imageUrl: String?, val calmId: String? = null)

class SkipPill(val label: String, val color: Color, val undo: Boolean, val startMs: Long, val endMs: Long, val audio: Boolean = false, val action: String? = null)

object PlayerButtons {
    const val PREV = 0
    const val NEXT = 4
    const val CC = 5
    const val QUALITY = 6
    const val SPEED = 7
    const val MORE = 8
}

class Menu(private val plain: String, val rows: List<MenuRow>, val back: (() -> Unit)? = null, private val calm: (() -> String?)? = null) {
    val title: String get() = calm?.invoke() ?: plain
}

class MenuRow(val title: String, val selected: Boolean = false, val drill: Boolean = false, val note: String? = null, val live: (() -> String?)? = null, val onClick: () -> Unit)

@Stable
class PlayerUiState {
    var plainTitle by mutableStateOf("")
    internal var branding by mutableStateOf<Branding?>(null)
    internal var calmId by mutableStateOf<String?>(null)
    internal var source: DeArrow? = null
    internal val calm: Branding? get() = branding?.takeIf { calmId?.let { id -> source?.usable(id) } != false }
    val title: String get() = calm?.title ?: plainTitle
    var meta by mutableStateOf("")
    var channel by mutableStateOf("")
    var subscribers by mutableStateOf("")
    var channelIconUrl by mutableStateOf<String?>(null)
    var thumbnailUrls by mutableStateOf<List<String>>(emptyList())
    var description by mutableStateOf("")
    var likeCount by mutableStateOf("")
    var dislikeCount by mutableStateOf("")
    val endsAt = ""
    val badges = emptyList<String>()
    var playing by mutableStateOf(false)
    var liked by mutableStateOf(false)
    var disliked by mutableStateOf(false)
    var subscribed by mutableStateOf(false)
    var subtitlesOn by mutableStateOf(false)
    var qualityLabel by mutableStateOf("Auto")
    var speedLabel by mutableStateOf("1×")
    var visible by mutableStateOf(false)
    var startLoading by mutableStateOf(false)
    var waiting by mutableStateOf(false)
    var notice by mutableStateOf("")
    var buffering by mutableStateOf(false)
    var aspect by mutableFloatStateOf(16f / 9f)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var bufferedMs by mutableLongStateOf(0L)
    var scrubMs by mutableLongStateOf(-1L)
    val bubbleBitmap: ImageBitmap? = null
    val hasThumbnails = false
    var chapters by mutableStateOf<List<Chapter>>(emptyList())
    var segments by mutableStateOf<List<BarSegment>>(emptyList())
    var related by mutableStateOf<List<RelatedCard>>(emptyList())
    var next by mutableStateOf<NextVideo?>(null)
    var endCard by mutableStateOf(false)
    var endRemainingMs by mutableLongStateOf(0L)
    var pill by mutableStateOf<SkipPill?>(null)
    var pillLeaving by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)
    var teaser by mutableStateOf<Comment?>(null)
}

internal class Player(
    private val tube: YouTube, private val store: Store, val engine: VideoEngine, private val scope: CoroutineScope,
    private val dearrow: DeArrow, val sleep: SleepTimer,
    private val onChannel: (String) -> Unit, private val onComments: (String, String?) -> Unit, private val onMenu: (Menu?) -> Unit, private val onSignIn: (Ask) -> Unit,
    private val screenReader: () -> Boolean = { false },
) {
    val state = PlayerUiState()
    var current: VideoCard? = null
        private set
    var channelId: String? = null
        private set
    private var commentsToken: String? = null
    private var cards: List<VideoCard> = emptyList()
    private var segments: List<Segment> = emptyList()
    private val skipped = HashSet<Segment>()
    private val history = ArrayList<VideoCard>()
    private var loading: Job? = null
    private var describing: Job? = null
    private var hideAt = 0L
    private var pillUntil = 0L
    private var toastUntil = 0L
    private var stay = false
    private var loadedId: String? = null
    private var savedAt = 0L
    private var savedPosition = -1L
    private var kinds: Set<String> = emptySet()
    private var askedBranding: String? = null
    private var announced = ""
    private var announcedArt: String? = null
    private var retired = false
    private var live = false
    private var streamMs = 0L
    private var segmentsFor: String? = null
    var speed = 1f
        private set
    var looping = false
        private set

    private val ticker = scope.launch {
        while (true) {
            tick()
            delay(250)
        }
    }

    init {
        engine.onTick = { checkSleep() }
        state.source = dearrow
    }

    fun open(card: VideoCard, remember: Boolean = true) {
        savePosition()
        loadedId = null
        savedPosition = -1
        if (remember) current?.let { history += it }
        current = card
        loading?.cancel()
        describing?.cancel()
        engine.pause()
        channelId = null
        commentsToken = null
        segments = emptyList()
        skipped.clear()
        cards = emptyList()
        stay = false
        askedBranding = null
        retired = false
        live = card.isLive
        streamMs = 0
        segmentsFor = null
        sleep.resume()
        with(state) {
            plainTitle = card.title
            calmId = card.calmId
            branding = dearrow.peek(card.calmId)
            channel = card.channel
            meta = card.meta.orEmpty()
            subscribers = ""
            channelIconUrl = null
            description = ""
            likeCount = ""
            dislikeCount = ""
            liked = false
            disliked = false
            subscribed = false
            subtitlesOn = false
            thumbnailUrls = card.backdropUrls + listOfNotNull(card.thumbnailUrl)
            startLoading = true
            waiting = false
            buffering = false
            positionMs = 0
            durationMs = 0
            bufferedMs = 0
            scrubMs = -1
            chapters = emptyList()
            segments = emptyList()
            related = emptyList()
            teaser = null
            next = null
            endCard = false
            pill = null
            visible = false
            aspect = 16f / 9f
        }
        loading = scope.launch {
            val stream = runCatching { tube.stream(card.videoId) }.getOrNull()
            ensureActive()
            if (stream?.live == true && sleep.mode == SleepTimer.END) {
                sleep.choose(SleepTimer.OFF)
                toast(tr("toob_sleep_off"))
            }
            if (stream?.url == null) {
                state.notice = stream?.reason ?: tr("toob_try_again_later")
                state.waiting = true
                return@launch
            }
            applyQuality()
            announced = state.title
            announcedArt = card.thumbnailUrl ?: card.backdropUrls.firstOrNull()
            engine.load(stream.url, announced, card.channel, announcedArt, store.get("pos-${card.videoId}")?.toLongOrNull() ?: 0L)
            engine.speed(speed)
            if (!sleep.stopped && !retired) engine.play()
            loadedId = card.videoId
            live = stream.live
            streamMs = stream.durationMs
            if (store.skippedKinds().isNotEmpty()) loadSegments(card.videoId)
        }
        describing = scope.launch { describe(card) }
    }

    private suspend fun describe(card: VideoCard): Boolean {
        val details = runCatching { tube.details(card.videoId) }.getOrNull() ?: return false
        currentCoroutineContext().ensureActive()
        channelId = details.channelId
        commentsToken = details.commentsToken
        cards = details.related
        state.plainTitle = details.title.ifBlank { card.title }
        state.channel = details.channel.ifBlank { card.channel }
        state.channelIconUrl = details.avatarUrl
        state.subscribers = details.subscribers
        state.subscribed = details.subscribed
        state.meta = details.meta
        state.likeCount = details.likes
        state.description = details.description
        state.chapters = details.chapters
        state.related = cards.map { RelatedCard(it.key, it.title, it.channel, it.duration, it.thumbnailUrl, it.calmId) }
        state.next = cards.firstOrNull { it.browseId == null }?.let { NextVideo(it.title, it.channel, it.thumbnailUrl, it.calmId) }
        details.commentsToken?.let { token -> runCatching { tube.comments(card.videoId, token) }.getOrNull()?.items?.firstOrNull()?.let { currentCoroutineContext().ensureActive(); state.teaser = it } }
        tube.dislikes(card.videoId)?.let { (likes, dislikes) ->
            currentCoroutineContext().ensureActive()
            if (state.likeCount.isBlank()) state.likeCount = likes
            state.dislikeCount = dislikes
        }
        return true
    }

    fun relabel() {
        val card = current ?: return
        nameQuality(store.get("quality")?.toIntOrNull() ?: 0)
        describing?.cancel()
        describing = scope.launch {
            if (state.waiting) launch {
                val reason = runCatching { tube.stream(card.videoId) }.getOrNull()?.reason
                ensureActive()
                if (state.waiting) state.notice = reason ?: tr("toob_try_again_later")
            }
            for (pause in listOf(2_000L, 6_000L, 20_000L)) {
                if (describe(card)) break
                delay(pause)
            }
        }
    }

    fun togglePlay() {
        if (state.waiting) {
            current?.let { open(it, remember = false) }
            return
        }
        if (sleep.stopped) {
            resume()
            return
        }
        if (engine.playing) engine.pause() else {
            if (engine.ended) engine.seek(0)
            engine.play()
        }
        state.playing = !state.playing
        savePosition()
        keep()
    }

    fun pause() {
        engine.pause()
        savePosition()
    }

    private fun savePosition(time: Long = now()) {
        val video = current ?: return
        if (loadedId != video.videoId || state.startLoading) return
        val position = engine.positionMs
        val duration = engine.durationMs
        if (duration <= 0 || position <= 5_000 || position == savedPosition) return
        savedPosition = position
        savedAt = time
        val id = video.videoId
        val value = if (position < duration * .95) position.toString() else null
        store.put("pos-$id", value)
        val kept = store.get("positions").orEmpty().split(',').filter { it.isNotEmpty() && it != id }.toMutableList()
        if (value != null) kept += id
        while (kept.size > 200) store.put("pos-${kept.removeAt(0)}", null)
        store.put("positions", kept.joinToString(","))
    }

    fun retire() {
        pause()
        retired = true
    }

    fun revive() {
        retired = false
    }

    private fun loadSegments(videoId: String) {
        if (segmentsFor == videoId) return
        segmentsFor = videoId
        scope.launch {
            val found = tube.segments(videoId, streamMs)
            if (current?.videoId != videoId) return@launch
            segments = found
            kinds = store.skippedKinds()
            paintSegments()
        }
    }

    fun resume() {
        sleep.resume()
        val video = current ?: return
        if (state.waiting) {
            open(video, remember = false)
            return
        }
        if (loadedId != video.videoId) return
        if (engine.ended) {
            if (!looping && store.get("autoplay") != "off" && state.next != null) {
                playNext()
                return
            }
            seek(0)
        }
        engine.play()
        state.playing = true
        keep()
    }

    private fun checkSleep() {
        if (retired) return
        val video = current ?: return
        val ended = loadedId == video.videoId && !state.startLoading && engine.ended
        if (!sleep.watch(engine.playing, ended)) return
        engine.pause()
        state.playing = false
        state.endCard = false
        state.pill = null
        state.toast = null
        state.visible = false
        onMenu(null)
        savePosition()
    }

    private fun paintSegments() {
        state.segments = segments.filter { it.category in kinds }.map { BarSegment(it.start, it.end, SegmentKinds[it.category]?.color ?: Color.Gray) }
    }

    private fun checkBranding(video: VideoCard) {
        val id = video.calmId ?: return
        state.branding = dearrow.peek(id)
        if (!dearrow.enabled) askedBranding = null
        else if (askedBranding != id) {
            askedBranding = id
            scope.launch {
                val found = dearrow.load(id, urgent = true) ?: return@launch
                if (current?.videoId == id) state.branding = found
            }
        }
    }

    fun openSleepMenu() {
        onMenu(Menu(tr("toob_sleep_timer"), (listOf(SleepTimer.OFF) + SleepTimer.MINUTES + listOfNotNull(SleepTimer.END.takeUnless { live })).map { value ->
            val title = when (value) {
                SleepTimer.OFF -> tr("toob_off")
                SleepTimer.END -> tr("toob_sleep_end")
                else -> tr("toob_sleep_minutes", value)
            }
            MenuRow(title, selected = sleep.mode == value, live = { if (value > 0 && sleep.mode == value) tr("toob_sleep_left", formatTime(sleep.secondsLeft)) else null }) {
                sleep.choose(value)
                onMenu(null)
                toast(when (value) {
                    SleepTimer.OFF -> tr("toob_sleep_off")
                    SleepTimer.END -> tr("toob_sleep_set_end")
                    else -> tr("toob_sleep_set", value)
                })
            }
        }, back = { openMoreMenu() }))
    }

    private fun openMoreMenu() = onMenu(Menu(tr("toob_btn_more"), listOf(
        MenuRow(tr("toob_btn_quality"), drill = true, note = state.qualityLabel) { qualityMenu() },
        MenuRow(tr("toob_btn_speed"), drill = true, note = state.speedLabel) { speedMenu() },
        MenuRow(tr("toob_btn_subtitles"), drill = true) { captionMenu() },
        MenuRow(tr("toob_sleep_timer"), drill = true, live = { sleepLabel() ?: tr("toob_off") }) { openSleepMenu() },
        MenuRow(tr("toob_more_channel")) { onMenu(null); openChannel() },
    )))

    fun sleepLabel(): String? = when (sleep.mode) {
        SleepTimer.OFF -> null
        SleepTimer.END -> tr("toob_sleep_until_end")
        else -> formatTime(sleep.secondsLeft)
    }

    fun hideControls() {
        state.visible = false
    }

    fun setSpeed(value: Float) {
        speed = ((value * 20f).toInt() / 20f).coerceIn(.25f, 2f)
        engine.speed(speed)
        state.speedLabel = label(speed)
    }

    fun setLooping(on: Boolean) {
        looping = on
    }

    fun replay() {
        stay = false
        sleep.resume()
        state.endCard = false
        seek(0)
        engine.play()
        state.playing = true
        keep()
    }

    fun step(forward: Boolean) {
        val end = if (state.durationMs > 0) state.durationMs else Long.MAX_VALUE
        seek((engine.positionMs + if (forward) 10_000 else -10_000).coerceIn(0, end))
    }

    private fun seek(ms: Long) {
        engine.seek(ms)
        state.positionMs = ms
    }

    fun toggleControls() {
        state.visible = !state.visible
        keep()
    }

    private fun keep() {
        hideAt = now() + 3_200
    }

    fun press(button: Int) {
        when (button) {
            PlayerButtons.PREV -> if (engine.positionMs > 5_000 || history.isEmpty()) seek(0) else open(history.removeAt(history.lastIndex), remember = false)
            PlayerButtons.NEXT -> playNext()
            PlayerButtons.CC -> captionMenu()
            PlayerButtons.QUALITY -> qualityMenu()
            PlayerButtons.SPEED -> speedMenu()
            PlayerButtons.MORE -> openMoreMenu()
        }
        keep()
    }

    private fun applyQuality() {
        val height = store.get("quality")?.toIntOrNull() ?: 0
        engine.limitHeight(height)
        nameQuality(height)
    }

    private fun nameQuality(height: Int) {
        state.qualityLabel = if (height == 0) tr("toob_quality_auto") else "${height}p"
    }

    private fun qualityMenu() {
        val height = store.get("quality")?.toIntOrNull() ?: 0
        onMenu(Menu(tr("toob_btn_quality"), listOf(0, 1080, 720, 480, 360).map { value ->
            MenuRow(if (value == 0) tr("toob_quality_auto") else "${value}p", selected = value == height) {
                store.put("quality", value.toString())
                applyQuality()
                onMenu(null)
            }
        }))
    }

    private fun speedMenu() = onMenu(Menu(tr("toob_btn_speed"), listOf(.5f, .75f, 1f, 1.25f, 1.5f, 1.75f, 2f).map { value ->
        MenuRow(label(value), selected = value == speed) {
            speed = value
            engine.speed(value)
            state.speedLabel = label(value)
            onMenu(null)
        }
    }))

    private fun label(value: Float) = "${if (value % 1f == 0f) value.toInt().toString() else value.toString()}×"

    private fun captionMenu() {
        val names = engine.captions
        onMenu(Menu(tr("toob_btn_subtitles"), listOf(MenuRow(tr("toob_off"), selected = !state.subtitlesOn) { engine.caption(null); state.subtitlesOn = false; onMenu(null) }) +
            names.mapIndexed { i, name -> MenuRow(name) { engine.caption(i); state.subtitlesOn = true; onMenu(null) } }))
    }

    fun pressMeta(index: Int) {
        val video = current ?: return
        if (index == 3) {
            onComments(video.videoId, commentsToken)
            return
        }
        if (!tube.isSignedIn) {
            onSignIn(when (index) { 0 -> Ask.SUBSCRIBE; 1 -> Ask.LIKE; else -> Ask.DISLIKE })
            return
        }
        when (index) {
            0 -> {
                val id = channelId ?: return
                val on = !state.subscribed
                state.subscribed = on
                scope.launch { runCatching { tube.subscribe(id, on) }.onFailure { state.subscribed = !on; toast(tr("toob_try_again_later")) } }
            }
            1 -> {
                val on = !state.liked
                state.liked = on
                state.disliked = false
                scope.launch { runCatching { tube.rate(video.videoId, like = true, on) }.onFailure { state.liked = !on; toast(tr("toob_try_again_later")) } }
            }
            2 -> {
                val on = !state.disliked
                state.disliked = on
                state.liked = false
                scope.launch { runCatching { tube.rate(video.videoId, like = false, on) }.onFailure { state.disliked = !on; toast(tr("toob_try_again_later")) } }
            }
        }
    }

    val relatedCards: List<VideoCard> get() = cards

    fun openComments() = pressMeta(3)

    fun watchLater() {
        val video = current ?: return
        if (!tube.isSignedIn) {
            onSignIn(Ask.LATER)
            return
        }
        scope.launch { runCatching { tube.watchLater(video.videoId) }.fold({ toast(tr("toob_saved")) }, { toast(tr("toob_try_again_later")) }) }
    }

    fun openChannel() {
        channelId?.let(onChannel)
    }

    fun pressPill() {
        val pill = state.pill ?: return
        state.pill = null
        if (pill.undo) seek(pill.startMs)
    }

    fun playNext() {
        cards.firstOrNull { it.browseId == null }?.let { open(it) }
    }

    fun stayHere() {
        stay = true
        state.endCard = false
        toast(tr("toob_autoplay_cancelled"))
    }

    fun openRelated(index: Int) {
        cards.getOrNull(index)?.let { open(it) }
    }

    fun openChapter(index: Int) {
        state.chapters.getOrNull(index)?.let { seek(it.startMs) }
    }

    fun nearRelatedEnd() = Unit

    fun scrubTo(fraction: Float) {
        if (state.durationMs <= 0) return
        state.scrubMs = (state.durationMs * fraction.coerceIn(0f, 1f)).toLong()
        keep()
    }

    fun finishScrub() {
        if (state.scrubMs >= 0) seek(state.scrubMs)
        state.scrubMs = -1
        keep()
    }

    private fun toast(text: String) {
        state.toast = text
        toastUntil = now() + 2_200
    }

    private fun tick() {
        val time = now()
        if (state.toast != null && time > toastUntil) state.toast = null
        if (state.pill != null && time > pillUntil) state.pill = null
        if (state.visible && state.scrubMs < 0 && time > hideAt && !screenReader()) state.visible = false
        val video = current ?: return
        if (retired) return
        checkBranding(video)
        checkSleep()
        if (state.waiting || loadedId != video.videoId) return
        val calmArt = state.calm?.imageUrl
        val art = calmArt ?: video.thumbnailUrl ?: video.backdropUrls.firstOrNull()
        if (announced != state.title || announcedArt != art) {
            announced = state.title
            announcedArt = art
            engine.retitle(announced, art) { if (calmArt != null) video.calmId?.let(dearrow::imageFailed) }
        }
        if (engine.failed) {
            state.notice = tr("toob_try_again_later")
            state.waiting = true
            state.startLoading = true
            return
        }
        if (state.startLoading && engine.ready) state.startLoading = false
        val stopped = state.playing && !engine.playing
        state.playing = engine.playing
        state.buffering = !state.startLoading && engine.playing && !engine.ready
        val position = engine.positionMs
        val duration = engine.durationMs
        state.positionMs = position
        state.durationMs = duration
        state.bufferedMs = engine.bufferedMs
        if (engine.aspect > 0f) state.aspect = engine.aspect
        if (duration <= 0 || state.startLoading) return
        if (stopped || time - savedAt >= 5_000) savePosition(time)

        val wanted = store.skippedKinds()
        if (wanted != kinds) {
            kinds = wanted
            state.pill = null
            paintSegments()
            if (wanted.isNotEmpty()) loadSegments(video.videoId)
        }
        if (sleep.stopped) return

        segments.firstOrNull { it.category in kinds && position in it.startMs until it.endMs - 500 && it !in skipped }?.let { hit ->
            skipped += hit
            engine.seek(hit.endMs)
            val kind = SegmentKinds[hit.category]
            state.pill = SkipPill(kind?.let { tr(it.key) } ?: hit.category, kind?.color ?: Color.Gray, true, hit.startMs, hit.endMs)
            pillUntil = time + 5_000
        }

        val left = ((duration - position) / speed).toLong()
        val untilEnd = sleep.mode == SleepTimer.END
        if (looping && !untilEnd && engine.ended) {
            seek(0)
            engine.play()
            return
        }
        val autoplay = !looping && !untilEnd && store.get("autoplay") != "off" && state.next != null && !stay && duration > 30_000
        state.endCard = autoplay && left in 1..10_000 && !state.visible
        state.endRemainingMs = left
        if (engine.ended && autoplay) playNext()
    }

    fun close() {
        savePosition()
        loading?.cancel()
        describing?.cancel()
        ticker.cancel()
        engine.release()
    }
}
