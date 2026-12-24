package watch.toob.ios

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Stable
internal class ShortsFeed(private val tube: YouTube, private val scope: CoroutineScope) {
    val items = mutableStateListOf<VideoCard>()
    val details = mutableStateMapOf<String, VideoDetails>()
    val rating = mutableStateMapOf<String, Int>()
    val follows = mutableStateMapOf<String, Boolean>()
    var failed by mutableStateOf<String?>(null)
    var jump by mutableIntStateOf(0)
    var edition by mutableIntStateOf(0)
        private set
    private var next: String? = null
    private var loading = false
    private val asked = HashSet<String>()
    private val streams = HashMap<String, kotlinx.coroutines.Deferred<Stream?>>()

    fun prefetch(videoId: String) {
        if (streams.containsKey(videoId)) return
        streams[videoId] = scope.async { runCatching { tube.stream(videoId) }.getOrNull() }
        if (streams.size > 12) streams.keys.firstOrNull { it != videoId }?.let { streams.remove(it) }
    }

    suspend fun stream(videoId: String): Stream? {
        prefetch(videoId)
        val found = streams[videoId]?.await()
        if (found?.url == null) streams.remove(videoId)
        return found
    }

    fun ensure() {
        if (items.isEmpty()) more()
    }

    fun seed(first: VideoCard, others: List<VideoCard>) {
        items.clear()
        items += listOf(first) + others.filter { it.videoId != first.videoId }
        next = null
        jump++
        more()
    }

    fun more() {
        if (loading) return
        loading = true
        scope.launch {
            runCatching { tube.shorts(next) }.onSuccess { page ->
                val known = items.mapTo(HashSet()) { it.videoId }
                items += page.items.filter { known.add(it.videoId) }
                next = page.next
                failed = null
            }.onFailure { if (items.isEmpty()) failed = failureText(it) }
            loading = false
        }
    }

    fun retry() {
        failed = null
        more()
    }

    fun describe(videoId: String) {
        if (!asked.add(videoId)) return
        val from = edition
        scope.launch {
            runCatching { tube.details(videoId) }.onSuccess { d ->
                if (from != edition) return@launch
                details[videoId] = d
                d.channelId?.let { follows[it] = d.subscribed }
            }.onFailure { if (from == edition) asked -= videoId }
        }
    }

    fun relabel() {
        edition++
        asked.clear()
        details.clear()
        if (failed != null) retry()
    }

    fun rate(videoId: String, like: Boolean) {
        val now = rating[videoId] ?: 0
        val target = if (like) 1 else -1
        val value = if (now == target) 0 else target
        rating[videoId] = value
        scope.launch { runCatching { tube.rate(videoId, like, value != 0) }.onFailure { rating[videoId] = now } }
    }

    fun follow(channelId: String) {
        val on = !(follows[channelId] ?: false)
        follows[channelId] = on
        scope.launch { runCatching { tube.subscribe(channelId, on) }.onFailure { follows[channelId] = !on } }
    }
}

@Composable
internal fun ShortsPage(
    feed: ShortsFeed, tube: YouTube, engine: VideoEngine, sleep: SleepTimer, active: Boolean, m: PhoneMetrics,
    onAsk: (Ask) -> Unit, onComments: (String, String?) -> Unit, onShare: (String) -> Unit, onChannel: (String) -> Unit, onSearch: () -> Unit,
) {
    LaunchedEffect(Unit) { feed.ensure() }
    val pager = rememberPagerState { feed.items.size }
    LaunchedEffect(feed.jump) { if (feed.items.isNotEmpty()) pager.scrollToPage(0) }
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { if (it >= feed.items.size - 3) feed.more() } }
    var paused by remember { mutableStateOf(false) }
    var fast by remember { mutableStateOf(false) }
    var position by remember { mutableFloatStateOf(0f) }
    var ready by remember { mutableStateOf(false) }
    val current = feed.items.getOrNull(pager.currentPage)

    fun checkSleep() {
        if (sleep.watch(engine.playing, false)) engine.pause()
    }
    DisposableEffect(engine, active) {
        if (active) engine.onTick = { checkSleep() }
        onDispose { engine.onTick = null }
    }
    LaunchedEffect(engine, active) {
        while (active) {
            checkSleep()
            delay(250)
        }
    }

    LaunchedEffect(current?.videoId, active, feed.edition) {
        if (active && current != null) (0..2).forEach { k -> feed.items.getOrNull(pager.currentPage + k)?.let { feed.describe(it.videoId) } }
    }
    LaunchedEffect(current?.videoId, active) {
        ready = false
        position = 0f
        paused = false
        engine.pause()
        if (!active || current == null) return@LaunchedEffect
        (1..2).forEach { k -> feed.items.getOrNull(pager.currentPage + k)?.let { feed.prefetch(it.videoId) } }
        val stream = feed.stream(current.videoId)
        val url = stream?.url ?: return@LaunchedEffect
        engine.load(url, current.title, current.channel, current.thumbnailUrl, 0L)
        engine.speed(1f)
        if (!sleep.stopped) engine.play()
        while (true) {
            delay(200)
            if (engine.ready && !ready) ready = true
            val d = engine.durationMs
            if (d > 0) position = engine.positionMs / d.toFloat()
            if (engine.ended && !sleep.stopped) {
                engine.seek(0)
                engine.play()
            }
        }
    }
    LaunchedEffect(paused) { if (paused) engine.pause() else if (active && ready && !sleep.stopped) engine.play() }
    LaunchedEffect(fast) { engine.speed(if (fast) 2f else 1f) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            feed.failed != null -> Box(Modifier.fillMaxSize().padding(bottom = m.bottom), contentAlignment = Alignment.Center) { Notice(tr("toob_error_title"), feed.failed, tr("toob_retry")) { feed.retry() } }
            feed.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { val pulse = rememberPulseState(700); Box(Modifier.size(12.dp).graphicsLayer { alpha = .3f + .7f * pulse.value }.background(AppColors.Accent, CircleShape)) }
            else -> VerticalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { feed.items.getOrNull(it)?.key ?: it }) { page ->
                val card = feed.items[page]
                val here = page == pager.currentPage
                val info = feed.details[card.videoId]
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val d = ((pager.currentPage - page) + pager.currentPageOffsetFraction).let { if (it < 0) -it else it }.coerceIn(0f, 1f)
                    val s = 1f - .07f * d
                    scaleX = s
                    scaleY = s
                    alpha = 1f - .45f * d
                }) {
                    CalmImage(card.calmId, listOf(card.thumbnailUrl) + card.backdropUrls, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, placeholder = Color(0xFF101010), decodeWidth = 720, decodeHeight = 1280)
                    if (here && active && ready) engine.Surface(Modifier.fillMaxSize())
                    ShortGestures(paused, fast, { paused = !paused }, {
                        if (!tube.isSignedIn) onAsk(Ask.LIKE) else if ((feed.rating[card.videoId] ?: 0) != 1) feed.rate(card.videoId, true)
                    }, { fast = it })
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66000000), .18f to Color.Transparent, .6f to Color.Transparent, 1f to Color(0xB3000000))))
                    ShortInfo(card, info, feed, m, tube.isSignedIn, onAsk, onComments, onShare, onChannel)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = m.top).height(48.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(NavIcons.shortsOn, 26.dp)
            Txt(tr("toob_tab_shorts"), 19f, Modifier.weight(1f), weight = 800, spacing = -.03f)
            Box(Modifier.press(.86f, onClick = onSearch).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.search, 24.dp, label = tr("toob_tab_search")) }
        }
        ScrubLine(position, Modifier.align(Alignment.BottomStart).padding(bottom = m.bottom)) { f ->
            val d = engine.durationMs
            if (d > 0) engine.seek((d * f).toLong())
            position = f
        }
        AnimatedVisibility(sleep.stopped, Modifier.fillMaxSize(), enter = fadeIn(tween(400)), exit = fadeOut(tween(250))) {
            Box(Modifier.fillMaxSize().background(Color(0xD6000000)).press(1f) {}, contentAlignment = Alignment.Center) {
                SleepNotice(Modifier) {
                    sleep.resume()
                    paused = false
                    engine.play()
                }
            }
        }
        AnimatedVisibility(fast, Modifier.align(Alignment.TopCenter).padding(top = m.top + 60.dp), enter = fadeIn() + scaleIn(spring(.6f, 400f), .7f), exit = fadeOut()) {
            Row(Modifier.background(Color(0x99000000), CircleShape).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(PhoneIcons.forward10, 16.dp)
                Txt(tr("toob_speed_2x"), 13.5f, weight = 700)
            }
        }
    }
}

@Composable
private fun ShortGestures(paused: Boolean, fast: Boolean, onToggle: () -> Unit, onLike: () -> Unit, onFast: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val burst = remember { Animatable(0f) }
    val icon = remember { Animatable(0f) }
    val wasFast = remember { booleanArrayOf(false) }
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures(
                onTap = {
                    if (!wasFast[0]) {
                        onToggle()
                        scope.launch { icon.snapTo(.6f); icon.animateTo(1f, spring(.55f, 380f)) }
                    }
                },
                onDoubleTap = { onLike(); scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(900)) } },
                onPress = {
                    wasFast[0] = false
                    val held: Job = scope.launch { delay(380); wasFast[0] = true; onFast(true) }
                    tryAwaitRelease()
                    held.cancel()
                    onFast(false)
                },
            )
        }
    ) {
        if (paused && !fast) Box(Modifier.align(Alignment.Center).size(92.dp).graphicsLayer { scaleX = icon.value; scaleY = icon.value }.background(Color(0x73000000), CircleShape), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.play, 40.dp) }
        val b = burst.value
        if (b > 0f && b < 1f) {
            val pop = if (b < .25f) b / .25f * 1.15f else if (b < .4f) 1.15f - (b - .25f) / .15f * .15f else 1f
            Glyph(PhoneIcons.like, 92.dp, Color.White, Modifier.align(Alignment.Center).graphicsLayer { scaleX = pop; scaleY = pop; alpha = if (b > .7f) (1f - b) / .3f else 1f; rotationZ = -12f * (1f - pop.coerceAtMost(1f)) })
            repeat(7) { k ->
                val dx = (k - 3) * 22f
                Glyph(PhoneIcons.like, 22.dp, AppColors.Accent, Modifier.align(Alignment.Center).graphicsLayer {
                    translationX = dx.dp.toPx() * b
                    translationY = -(70 + k * 5).dp.toPx() * b
                    alpha = (1f - b).coerceIn(0f, 1f)
                })
            }
        }
    }
}

@Composable
private fun ShortInfo(
    card: VideoCard, info: VideoDetails?, feed: ShortsFeed, m: PhoneMetrics, signedIn: Boolean,
    onAsk: (Ask) -> Unit, onComments: (String, String?) -> Unit, onShare: (String) -> Unit, onChannel: (String) -> Unit,
) {
    val rated = feed.rating[card.videoId] ?: 0
    val better = rememberBranding(card.calmId)?.title
    Box(Modifier.fillMaxSize().padding(bottom = m.bottom + 20.dp)) {
        Column(Modifier.align(Alignment.BottomEnd).width(84.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            SideButton(PhoneIcons.like, tr("toob_like"), info?.likes?.takeIf { it.isNotBlank() }?.let(::compact) ?: tr("toob_like"), rated == 1) { if (!signedIn) onAsk(Ask.LIKE) else feed.rate(card.videoId, true) }
            SideButton(PhoneIcons.dislike, tr("toob_dislike"), tr("toob_dislike"), rated == -1) { if (!signedIn) onAsk(Ask.DISLIKE) else feed.rate(card.videoId, false) }
            if (LocalFeatures.current.comments) SideButton(PhoneIcons.comment, tr("toob_comments_title"), "", false) { onComments(card.videoId, info?.commentsToken) }
            SideButton(PhoneIcons.share, tr("toob_more_share"), tr("toob_more_share"), false) { onShare("https://youtube.com/shorts/${card.videoId}") }
            val spin = rememberInfiniteTransition(label = "disc").animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "discR")
            Box(Modifier.size(42.dp).graphicsLayer { rotationZ = spin.value }.border(2.dp, Color.White, CircleShape).padding(2.dp)) { Avatar(info?.avatarUrl, info?.channel ?: "?", 38.dp) }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 88.dp)) {
            if (info != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f, fill = false).press(.95f) { info.channelId?.let(onChannel) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(info.avatarUrl, info.channel, 34.dp)
                    Txt(info.channel, 15f, weight = 700, shadow = true)
                }
                info.channelId?.let { id ->
                    val on = signedIn && feed.follows[id] == true
                    Box(
                        Modifier.press(.92f) { if (!signedIn) onAsk(Ask.SUBSCRIBE) else feed.follow(id) }.height(32.dp)
                            .background(if (on) Color.White.copy(alpha = .22f) else Color.White, CircleShape).padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt(tr(if (on) "toob_subscribed" else "toob_subscribe"), 13.5f, weight = 700, color = if (on) Color.White else Ink) }
                }
            }
            val title = better ?: info?.title ?: card.title
            if (title.isNotBlank()) Txt(title, 14.5f, Modifier.padding(top = 10.dp), weight = 500, lines = 2, line = 1.35f, shadow = true)
        }
    }
}

@Composable
private fun SideButton(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, label: String, on: Boolean, onClick: () -> Unit) {
    val s = remember { Animatable(1f) }
    LaunchedEffect(on) { if (on) { s.snapTo(.3f); s.animateTo(1f, spring(.45f, 420f)) } }
    Column(Modifier.press(.88f, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).background(if (on) Color.White else Color(0x8C282828), CircleShape), contentAlignment = Alignment.Center) {
            Glyph(icon, 26.dp, if (on) Ink else Color.White, Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value }, label = name.takeIf { it != label })
        }
        if (label.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Txt(label, 11.5f, Modifier.wrapContentWidth(unbounded = true), weight = 600, shadow = true)
        }
    }
}

internal fun compact(raw: String): String {
    val n = raw.filter { it.isDigit() }.toLongOrNull() ?: return raw
    if (raw.any { it.isLetter() }) return raw
    fun one(v: Long, unit: String) = (if (v >= 100 || v % 10 == 0L) "${v / 10}" else "${v / 10}${Words.decimal}${v % 10}") + unit
    return when {
        n >= 1_000_000_000 -> one(n / 100_000_000, tr("toob_unit_billion"))
        n >= 1_000_000 -> one(n / 100_000, tr("toob_unit_million"))
        n >= 1_000 -> one(n / 100, tr("toob_unit_thousand"))
        else -> n.toString()
    }
}

@Composable
private fun ScrubLine(value: Float, modifier: Modifier, onSeek: (Float) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val positionLabel = tr("toob_player_position")
    Box(
        modifier.fillMaxWidth().height(26.dp).semantics {
            contentDescription = positionLabel
            progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(0f, 1f), 0f..1f)
            setProgress { fraction -> seek(fraction.coerceIn(0f, 1f)); true }
        }.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { dragging = (it.x / size.width).coerceIn(0f, 1f) },
                onDragEnd = { dragging?.let(seek); dragging = null },
                onDragCancel = { dragging = null },
            ) { change, _ -> dragging = (change.position.x / size.width).coerceIn(0f, 1f) }
        },
        contentAlignment = Alignment.BottomStart,
    ) {
        val v = dragging ?: value
        Box(Modifier.fillMaxWidth().height(if (dragging != null) 6.dp else 3.dp).background(Color.White.copy(alpha = .3f))) {
            Box(Modifier.fillMaxWidth(v.coerceIn(0f, 1f)).height(if (dragging != null) 6.dp else 3.dp).background(Color.White))
        }
    }
}
