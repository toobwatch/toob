package watch.toob.tv.redesign.phone

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import watch.toob.tv.R
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.BrandMark
import watch.toob.tv.redesign.ui.Load
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.SectionStore
import watch.toob.tv.redesign.ui.staggerIn

internal object NavIcons {
    private fun icon(stroke: String?, fill: String? = null, hole: String? = null): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
            if (fill != null) addPath(PathParser().parsePathString(fill + (hole ?: "")).toNodes(), fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd)
            if (stroke != null) addPath(
                PathParser().parsePathString(stroke).toNodes(), stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    private const val HOUSE = "M3.5 10.6 12 3.6l8.5 7v8.9a1 1 0 0 1 -1 1H15v-6H9v6H4.5a1 1 0 0 1 -1 -1z"
    private const val FRAME = "M8.2 2.8h7.6a2.4 2.4 0 0 1 2.4 2.4v13.6a2.4 2.4 0 0 1 -2.4 2.4H8.2a2.4 2.4 0 0 1 -2.4 -2.4V5.2a2.4 2.4 0 0 1 2.4 -2.4z"
    private const val TRIANGLE = "M10.4 8.9v6.2l5 -3.1z"
    private const val BOX = "M5.5 10.5h13a2.5 2.5 0 0 1 2.5 2.5v5a2.5 2.5 0 0 1 -2.5 2.5h-13A2.5 2.5 0 0 1 3 18v-5a2.5 2.5 0 0 1 2.5 -2.5z"
    val home = icon(HOUSE)
    val homeOn = icon(null, HOUSE)
    val shorts = icon(FRAME, TRIANGLE)
    val shortsOn = icon(null, FRAME, TRIANGLE)
    val subs = icon("M5.5 3.8h13M4 7.2h16$BOX", "M10.6 13.2v4.6l3.8-2.3z")
    val subsOn = icon("M5.5 3.8h13M4 7.2h16", BOX, "M10.6 13.2v4.6l3.8-2.3z")
    val user = icon("M8.2 8.2a3.8 3.8 0 1 0 7.6 0a3.8 3.8 0 1 0 -7.6 0M4.5 20.2a7.5 7.5 0 0 1 15 0")
    val bell = icon("M6 16.5V11a6 6 0 0 1 12 0v5.5l1.6 1.6H4.4zM10 20.6a2.2 2.2 0 0 0 4 0")
    val history = icon("M4.5 12a7.5 7.5 0 1 0 2.2-5.3M4 4.2v3.8h3.8M12 8v4.4l3 1.8")
    val gear = icon("M12 15.2a3.2 3.2 0 1 0 0-6.4a3.2 3.2 0 0 0 0 6.4zM10.1 3.4h3.8l.5 2.4a6.6 6.6 0 0 1 1.7 1l2.3 -.8 1.9 3.3 -1.8 1.6a6.6 6.6 0 0 1 0 2l1.8 1.6 -1.9 3.3 -2.3 -.8a6.6 6.6 0 0 1 -1.7 1l-.5 2.4h-3.8l-.5 -2.4a6.6 6.6 0 0 1 -1.7 -1l-2.3 .8 -1.9 -3.3 1.8 -1.6a6.6 6.6 0 0 1 0 -2L3.7 9.3l1.9 -3.3 2.3 .8a6.6 6.6 0 0 1 1.7 -1z")
    val later = icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 7v5l3 2")
    val list = icon("M4 6h11M4 11h11M4 16h7M16 14v6l4.5 -3z")
}

enum class Ask { LIKE, DISLIKE, SUBSCRIBE, LATER, COMMENT }

internal class PhoneMetrics(val width: Dp, val height: Dp, val top: Dp, val bottom: Dp) {
    val side = 12.dp
    val header = 52.dp
    val chips = 46.dp
}

private val Chip2 = Color(0xFF232323)
private val Surface1 = Color(0xFF161616)

@Composable
internal fun TopBar(m: PhoneMetrics, offset: () -> Float, unread: Int, chips: List<String>, selected: Int, onChip: (Int) -> Unit, onBell: (() -> Unit)?, onSearch: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = -offset() }
            .drawBehind { drawRect(Color(0xF2050505)) }
            .padding(top = m.top)
    ) {
        Row(Modifier.fillMaxWidth().height(m.header).padding(start = 2.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.graphicsLayer { scaleX = .87f; scaleY = .87f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f) })
            Spacer(Modifier.weight(1f))
            if (onBell != null) Box(Modifier.press(.86f, onClick = onBell).size(44.dp), contentAlignment = Alignment.Center) {
                Glyph(NavIcons.bell, 25.dp, label = stringResource(R.string.toob_notifications))
                if (unread > 0) Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 3.dp).height(17.dp).background(AppColors.Accent, CircleShape).border(2.dp, Ink, CircleShape).padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(if (unread > 9) "9+" else unread.toString(), 10.5f, weight = 800) }
            }
            Box(Modifier.press(.86f, onClick = onSearch).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.search, 24.dp, label = stringResource(R.string.toob_tab_search)) }
        }
        if (chips.isNotEmpty()) Box(Modifier.height(m.chips).padding(bottom = 8.dp), contentAlignment = Alignment.Center) { FlatChips(chips, selected, onChip) }
    }
}

@Composable
internal fun FlatChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(labels) { i, label ->
            val on = i == selected
            Box(
                Modifier.press(.92f) { onSelect(i) }.height(32.dp).background(if (on) Color.White else Chip2, RoundedCornerShape(9.dp)).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(label, 13.5f, weight = 600, color = if (on) Ink else Color.White) }
        }
    }
}

internal class HideOnScroll {
    var offset by mutableStateOf(0f)
    var max = 0f

    fun consume(dy: Float, scrolled: Int) {
        offset = if (scrolled < 30) 0f else (offset - dy).coerceIn(0f, max)
    }
}

@Composable
internal fun rememberHider(list: LazyListState, max: Float): HideOnScroll {
    val hider = remember { HideOnScroll() }
    hider.max = max
    LaunchedEffect(list) {
        var last = 0
        var lastIndex = 0
        snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }.collect { (index, off) ->
            val dy = if (index == lastIndex) (last - off).toFloat() else if (index > lastIndex) -40f else 40f
            last = off
            lastIndex = index
            hider.consume(dy, if (index > 0) 999 else off)
        }
    }
    return hider
}

internal sealed interface FeedEntry {
    val key: String
    class Video(val card: VideoCard) : FeedEntry { override val key = card.key }
    class Shorts(override val key: String, val cards: List<VideoCard>) : FeedEntry
}

internal fun mixFeed(cards: List<VideoCard>, extraShorts: List<VideoCard> = emptyList()): List<FeedEntry> {
    val videos = cards.filter { !it.short && it.browseId == null }.distinctBy { it.videoId }
    val shorts = (cards.filter { it.short } + extraShorts).distinctBy { it.videoId }.chunked(4).filter { it.size == 4 }
    val out = ArrayList<FeedEntry>()
    var block = 0
    videos.forEachIndexed { i, card ->
        out += FeedEntry.Video(card)
        if ((i == 0 || (i - 1) % 8 == 7) && block < shorts.size) {
            out += FeedEntry.Shorts("shorts-$block-${shorts[block].first().key}", shorts[block])
            block++
        }
    }
    return out
}

internal fun LazyListScope.feedEntries(entries: List<FeedEntry>, actions: CardActions, onShort: (VideoCard, List<VideoCard>) -> Unit, titles: Map<String, String> = emptyMap(), onEnd: () -> Unit) {
    itemsIndexed(entries, key = { _, e -> e.key }) { i, entry ->
        NearEnd(i, entries.size, onEnd)
        when (entry) {
            is FeedEntry.Video -> BigCard(entry.card, i, actions)
            is FeedEntry.Shorts -> ShortsBlock(entry.cards, titles) { onShort(it, entry.cards) }
        }
    }
}

@Composable
internal fun BigCard(card: VideoCard, index: Int, actions: CardActions) {
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp).staggerIn(index.coerceAtMost(7) * 50, dy = 36f, durationMs = 600).press(.985f, onLong = { actions.menu(card) }) { actions.open(card) }) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(AppColors.SurfaceRaised)) {
            RemoteImage(card.backdropUrls + card.thumbnailUrl, null, Modifier.fillMaxSize(), decodeWidth = 960, decodeHeight = 540, minWidth = 400)
            Duration(card, Modifier.align(Alignment.BottomEnd).padding(8.dp))
            if (card.progress > 0f) Progress(card.progress, Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp))
        }
        Row(Modifier.padding(start = 12.dp, top = 12.dp, end = 2.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(null, card.channel.ifBlank { card.title }, 36.dp)
            Column(Modifier.weight(1f)) {
                Txt(card.title, 15f, weight = 600, lines = 2, line = 1.33f)
                Txt(card.subtitle(), 12.5f, Modifier.padding(top = 3.dp), color = Dim, lines = 2, line = 1.36f)
            }
            Box(Modifier.press(.85f) { actions.menu(card) }.size(36.dp, 40.dp), contentAlignment = Alignment.TopCenter) { Glyph(PhoneIcons.dots, 18.dp, label = stringResource(R.string.toob_btn_more), modifier = Modifier.padding(top = 2.dp).graphicsLayer { rotationZ = 90f }) }
        }
    }
}

@Composable
private fun Duration(card: VideoCard, modifier: Modifier) {
    when {
        card.isLive -> Box(modifier.background(AppColors.Accent, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) { Txt(stringResource(R.string.toob_live).uppercase(), 11f, weight = 800, spacing = .05f) }
        card.duration != null -> Box(modifier.background(Color(0xCC050505), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) { Txt(card.duration, 12f, weight = 600, tabular = true) }
    }
}

@Composable
internal fun ShortsBlock(cards: List<VideoCard>, titles: Map<String, String> = emptyMap(), onOpen: (VideoCard) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp)) {
        Row(Modifier.height(44.dp).padding(start = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(NavIcons.shortsOn, 26.dp)
            Txt(stringResource(R.string.toob_tab_shorts), 20f, weight = 800, spacing = -.03f)
        }
        cards.chunked(2).forEach { pair ->
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { card -> ShortTile(card, titles[card.videoId], Modifier.weight(1f)) { onOpen(card) } }
            }
        }
    }
}

@Composable
internal fun ShortTile(card: VideoCard, known: String?, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.aspectRatio(9f / 14f).clip(RoundedCornerShape(14.dp)).background(AppColors.SurfaceRaised).press(.96f, onClick = onClick)) {
        RemoteImage(listOf(card.thumbnailUrl) + card.backdropUrls, null, Modifier.fillMaxSize(), decodeWidth = 360, decodeHeight = 560)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .52f to Color.Transparent, 1f to Color(0xC7000000))))
        val title = card.title.ifBlank { known.orEmpty() }
        if (title.isNotBlank()) Txt(title, 14f, Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 10.dp), weight = 700, lines = 2, line = 1.28f)
    }
}

@Composable
internal fun StartPage(store: SectionStore, sections: List<Section>, m: PhoneMetrics, unread: Int, actions: CardActions, onShort: (VideoCard, List<VideoCard>) -> Unit, onBell: (() -> Unit)?, onSearch: () -> Unit, top: Int) {
    val ids = remember { listOf(SectionIds.HOME, SectionIds.MUSIC, SectionIds.GAMING, SectionIds.LIVE, SectionIds.NEWS, SectionIds.SPORTS) }
    val all = stringResource(R.string.toob_all)
    val chips = remember(sections, all) { ids.mapNotNull { id -> sections.firstOrNull { it.id == id } }.mapIndexed { i, s -> if (i == 0) all else s.title } }
    var selected by remember { mutableIntStateOf(0) }
    val section = sections.first { it.id == ids[selected] }
    val list = rememberLazyListState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val hider = rememberHider(list, with(density) { (m.top + m.header + m.chips).toPx() })
    LaunchedEffect(top) { if (top > 0) list.animateScrollToItem(0) }
    LaunchedEffect(section.id) { store.ensure(section); list.scrollToItem(0) }
    Box(Modifier.fillMaxSize()) {
        val load = store.states[section.id] ?: Load.Loading
        val pad = m.top + m.header + m.chips
        when {
            load is Load.Loading -> LoadingFeed(Modifier.padding(top = pad + 8.dp))
            load is Load.Failed -> Box(Modifier.fillMaxSize().padding(top = pad, bottom = m.bottom), contentAlignment = Alignment.Center) { Notice(stringResource(R.string.toob_error_title), stringResource(R.string.toob_feed_failed), stringResource(R.string.toob_retry)) { store.reload(section) } }
            load is Load.Content -> {
                val shortsSection = sections.firstOrNull { it.id == SectionIds.SHORTS }
                LaunchedEffect(shortsSection) { if (shortsSection != null && selected == 0) store.ensure(shortsSection) }
                val extra = if (selected == 0) (store.states[SectionIds.SHORTS] as? Load.Content)?.rows?.flatMap { it.items }.orEmpty().take(8) else emptyList()
                val entries = remember(load, extra.size) { mixFeed(load.rows.flatMap { it.items }, extra.map { it.copy(short = true) }) }
                if (entries.isEmpty()) Box(Modifier.fillMaxSize().padding(top = pad, bottom = m.bottom), contentAlignment = Alignment.Center) { Notice(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_empty_section, section.title), stringResource(R.string.toob_retry)) { store.reload(section) } }
                else LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(top = pad, bottom = m.bottom + 16.dp)) {
                    feedEntries(entries, actions, onShort) { load.rows.lastOrNull()?.let { store.loadMore(section.id, it.key) } }
                }
            }
        }
        TopBar(m, { hider.offset }, unread, chips, selected, { selected = it }, onBell, onSearch)
        StatusShade(m)
    }
}

@Composable
internal fun StatusShade(m: PhoneMetrics) {
    Box(Modifier.fillMaxWidth().height(m.top + 10.dp).background(Brush.verticalGradient(0f to Ink, (m.top / (m.top + 10.dp)) to Ink, 1f to Color.Transparent)))
}

private enum class SubsFilter { ALL, VIDEOS, SHORTS, LIVE }

@Composable
internal fun SubsPage(
    data: PhoneData, store: SectionStore, sections: List<Section>, signedIn: Boolean, m: PhoneMetrics, unread: Int, actions: CardActions,
    onShort: (VideoCard, List<VideoCard>) -> Unit, onChannel: (String) -> Unit, onBell: (() -> Unit)?, onSearch: () -> Unit, onSignIn: () -> Unit, top: Int,
) {
    val section = sections.first { it.id == SectionIds.SUBSCRIPTIONS }
    var filter by remember { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val hider = rememberHider(list, with(density) { (m.top + m.header + m.chips).toPx() })
    LaunchedEffect(top) { if (top > 0) list.animateScrollToItem(0) }
    LaunchedEffect(signedIn) { if (signedIn) store.ensure(section) }
    val channels by produceState(emptyList<ChannelChip>(), signedIn) { value = if (signedIn) runCatching { data.channels() }.getOrDefault(emptyList()) else emptyList() }
    val chips = listOf(stringResource(R.string.toob_all), stringResource(R.string.toob_videos), stringResource(R.string.toob_tab_shorts), stringResource(R.string.toob_live))
    Box(Modifier.fillMaxSize()) {
        val pad = m.top + m.header + m.chips
        if (!signedIn) SignedOutHint(NavIcons.subs, stringResource(R.string.toob_tab_subscriptions), stringResource(R.string.toob_subs_signed_out), Modifier.padding(top = pad, bottom = m.bottom), onSignIn)
        else {
            val load = store.states[section.id] ?: Load.Loading
            LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(top = pad, bottom = m.bottom + 16.dp)) {
                if (channels.isNotEmpty()) item(key = "channels") {
                    LazyRow(Modifier.padding(top = 4.dp, bottom = 16.dp), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(channels, key = { _, c -> c.id }) { i, c ->
                            Column(Modifier.width(68.dp).staggerIn(i.coerceAtMost(6) * 40, dy = 20f).press(.92f) { onChannel(c.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(66.dp).border(3.dp, if (c.fresh) Brush.sweepGradient(listOf(Color(0xFFFF5A4A), AppColors.Accent, Color(0xFFFFB347), Color(0xFFFF5A4A))) else SolidColor(Color(0xFF3A3A3A)), CircleShape).padding(6.dp)) {
                                    Avatar(c.avatarUrl, c.title, 54.dp)
                                }
                                Txt(c.title, 11.5f, Modifier.padding(top = 6.dp), color = Dim, weight = 500, align = TextAlign.Center)
                            }
                        }
                    }
                }
                when (load) {
                    Load.Loading -> item(key = "load") { LoadingFeed(Modifier.padding(top = 8.dp)) }
                    is Load.Failed -> item(key = "fail") { Notice(stringResource(R.string.toob_error_title), stringResource(R.string.toob_feed_failed), stringResource(R.string.toob_retry), Modifier.padding(top = 80.dp)) { store.reload(section) } }
                    is Load.Content -> {
                        val all = load.rows.flatMap { it.items }
                        val picked = when (SubsFilter.entries[filter]) {
                            SubsFilter.ALL -> mixFeed(all)
                            SubsFilter.VIDEOS -> all.filter { !it.short && !it.isLive && it.browseId == null }.distinctBy { it.videoId }.map { FeedEntry.Video(it) }
                            SubsFilter.SHORTS -> all.filter { it.short }.distinctBy { it.videoId }.chunked(4).mapIndexed { i, c -> FeedEntry.Shorts("s-$i-${c.first().key}", c) }
                            SubsFilter.LIVE -> all.filter { it.isLive }.distinctBy { it.videoId }.map { FeedEntry.Video(it) }
                        }
                        if (picked.isEmpty()) item(key = "none") { Notice(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_empty_section, chips[filter]), null, Modifier.padding(top = 80.dp)) }
                        else feedEntries(picked, actions, onShort) { load.rows.lastOrNull()?.let { store.loadMore(section.id, it.key) } }
                    }
                }
            }
        }
        TopBar(m, { if (signedIn) hider.offset else 0f }, unread, if (signedIn) chips else emptyList(), filter, { filter = it }, onBell, onSearch)
        StatusShade(m)
    }
}

@Composable
internal fun SignedOutHint(icon: ImageVector, title: String, body: String, modifier: Modifier, onSignIn: () -> Unit) {
    Column(modifier.fillMaxSize().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(72.dp).background(Surface1, CircleShape).staggerIn(0), contentAlignment = Alignment.Center) { Glyph(icon, 32.dp) }
        Txt(title, 24f, Modifier.padding(top = 18.dp).staggerIn(60), weight = 800, spacing = -.03f, align = TextAlign.Center)
        Txt(body, 14.5f, Modifier.padding(top = 8.dp).staggerIn(120), color = Dim, lines = 4, line = 1.45f, align = TextAlign.Center)
        WhiteButton(stringResource(R.string.toob_signin_button), modifier = Modifier.padding(top = 22.dp).staggerIn(180), height = 46.dp, onClick = onSignIn)
    }
}

@Composable
internal fun YouPage(
    data: PhoneData, store: SectionStore, sections: List<Section>, signedIn: Boolean, m: PhoneMetrics, actions: CardActions,
    onSearch: () -> Unit, onSettings: () -> Unit, onSupport: () -> Unit, onSignIn: () -> Unit, top: Int,
) {
    val history = sections.first { it.id == SectionIds.HISTORY }
    val playlists = sections.first { it.id == SectionIds.PLAYLISTS }
    val list = rememberLazyListState()
    LaunchedEffect(top) { if (top > 0) list.animateScrollToItem(0) }
    LaunchedEffect(signedIn) { if (signedIn) { store.ensure(history); store.ensure(playlists) } }
    val account by produceState<PhoneAccount?>(null, signedIn) { value = if (signedIn) runCatching { data.account() }.getOrNull() else null }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(top = m.top + m.header, bottom = m.bottom + 20.dp)) {
            if (!signedIn) item(key = "out") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(Modifier.size(76.dp).background(Surface1, CircleShape), contentAlignment = Alignment.Center) { Glyph(NavIcons.user, 34.dp, Dim) }
                        Column(Modifier.weight(1f)) {
                            Txt(stringResource(R.string.toob_signin_title), 22f, weight = 800, spacing = -.03f)
                            Txt(stringResource(R.string.toob_you_signed_out), 13.5f, Modifier.padding(top = 4.dp), color = Dim, lines = 3, line = 1.4f)
                        }
                    }
                    WhiteButton(stringResource(R.string.toob_signin_button), modifier = Modifier.padding(top = 18.dp).fillMaxWidth(), height = 46.dp, onClick = onSignIn)
                }
            } else {
                item(key = "profile") {
                    Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp).staggerIn(0), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        val a = account
                        Avatar(a?.photoUrl, a?.name ?: "?", 76.dp)
                        Column(Modifier.weight(1f)) {
                            Txt(a?.name.orEmpty(), 26f, weight = 800, spacing = -.04f, lines = 2, line = 1.1f)
                            a?.handle?.let { Txt(it, 13.5f, Modifier.padding(top = 3.dp), color = Dim) }
                        }
                    }
                }
                shelf("history", history.title, store.states[history.id], actions)
                val rows = (store.states[playlists.id] as? Load.Content)?.rows.orEmpty()
                if (store.states[playlists.id] !is Load.Content) shelf("playlists", playlists.title, store.states[playlists.id], actions)
                rows.forEach { row -> shelf("pl-${row.key}", row.title, Load.Content(listOf(row)), actions) }
            }
            item(key = "settings") { MenuLine(NavIcons.gear, stringResource(R.string.toob_settings_title), onClick = onSettings) }
            item(key = "support") {
                Row(
                    Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp).fillMaxWidth().press(.97f, onClick = onSupport)
                        .background(Brush.linearGradient(listOf(Color(0xFFD99055), Color(0xFFA84B08))), RoundedCornerShape(18.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(44.dp).background(Color.White.copy(alpha = .2f), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.cup, 24.dp) }
                    Column(Modifier.weight(1f)) {
                        Txt(stringResource(R.string.toob_support_title), 16f, weight = 800)
                        Txt(stringResource(R.string.toob_support_description), 12.5f, Modifier.padding(top = 2.dp), color = Color.White.copy(alpha = .85f), lines = 2, line = 1.35f)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Ink).padding(top = m.top).height(m.header).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
            Box(Modifier.press(.86f, onClick = onSearch).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.search, 24.dp, label = stringResource(R.string.toob_tab_search)) }
            Box(Modifier.press(.86f, onClick = onSettings).size(44.dp), contentAlignment = Alignment.Center) { Glyph(NavIcons.gear, 24.dp, label = stringResource(R.string.toob_settings_title)) }
        }
    }
}

private fun LazyListScope.shelf(id: String, title: String, load: Load?, actions: CardActions) {
    val items = (load as? Load.Content)?.rows?.flatMap { it.items }?.distinctBy { it.videoId }?.take(15).orEmpty()
    if (load is Load.Content && items.isEmpty()) return
    item(key = id) {
        Column(Modifier.padding(top = 18.dp)) {
            Txt(title, 20f, Modifier.padding(horizontal = 12.dp), weight = 800, spacing = -.03f)
            if (load !is Load.Content) Box(Modifier.padding(start = 12.dp, top = 12.dp).size(160.dp, 90.dp).background(Surface1, RoundedCornerShape(10.dp)))
            else LazyRow(Modifier.padding(top = 12.dp), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(items, key = { _, c -> c.key }) { i, card ->
                    Column(Modifier.width(160.dp).staggerIn(i.coerceAtMost(5) * 45, dy = 24f).press(.96f, onLong = { actions.menu(card) }) { actions.open(card) }) {
                        Thumb(card, Modifier.fillMaxWidth().aspectRatio(16f / 9f), radius = 10.dp)
                        Txt(card.title, 13.5f, Modifier.padding(top = 7.dp), weight = 600, lines = 2, line = 1.3f)
                        Txt(card.channel.ifBlank { card.meta.orEmpty() }, 12f, Modifier.padding(top = 2.dp), color = Dim)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuLine(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().press(.98f, onClick = onClick).padding(horizontal = 12.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(38.dp).background(Surface1, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) { Glyph(icon, 21.dp) }
        Txt(title, 15.5f, Modifier.weight(1f), weight = 600)
        Glyph(PhoneIcons.right, 18.dp, Color.White.copy(alpha = .45f))
    }
}

@Composable
internal fun BellPage(data: PhoneData, m: PhoneMetrics, onOpen: (String) -> Unit, onBack: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    val items by produceState<List<Notification>?>(null, attempt) { value = null; value = runCatching { data.notifications() }.getOrDefault(emptyList()) }
    Column(Modifier.fillMaxSize().background(Ink).padding(top = m.top)) {
        Row(Modifier.fillMaxWidth().height(m.header).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.press(.86f, onClick = onBack).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
            Txt(stringResource(R.string.toob_notifications), 20f, Modifier.padding(start = 6.dp), weight = 800, spacing = -.03f)
        }
        val list = items
        when {
            list == null -> LoadingFeed(Modifier.padding(top = 8.dp))
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(bottom = m.bottom), contentAlignment = Alignment.Center) { Notice(stringResource(R.string.toob_notifications_none), null, stringResource(R.string.toob_retry)) { attempt++ } }
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = m.bottom + 16.dp)) {
                itemsIndexed(list, key = { _, n -> n.id }) { i, n ->
                    Row(
                        Modifier.fillMaxWidth().staggerIn(i.coerceAtMost(8) * 35, dy = 18f).press(.985f) { n.videoId?.let(onOpen) }
                            .background(if (n.unread) AppColors.Accent.copy(alpha = .055f) else Color.Transparent).padding(start = 6.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.padding(top = 20.dp).size(8.dp).background(if (n.unread) AppColors.Accent else Color.Transparent, CircleShape))
                        Avatar(n.avatarUrl, n.text, 48.dp)
                        Column(Modifier.weight(1f)) {
                            Txt(n.text, 14f, weight = 500, lines = 3, line = 1.36f)
                            Txt(n.time, 12f, Modifier.padding(top = 4.dp), color = Dim)
                        }
                        if (n.imageUrl != null) RemoteImage(listOf(n.imageUrl), null, Modifier.size(76.dp, 43.dp).clip(RoundedCornerShape(7.dp)), decodeWidth = 240, decodeHeight = 135)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SlideIn(shown: Boolean, content: @Composable () -> Unit) {
    var keep by remember { mutableStateOf(false) }
    if (shown) keep = true
    val p = animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) 500 else 260, easing = Ease), label = "slide", finishedListener = { if (it == 0f) keep = false })
    if (!keep && !shown) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = p.value; translationX = (1f - p.value) * 34.dp.toPx() }.background(Ink)) {
        key(Unit) { content() }
    }
}
