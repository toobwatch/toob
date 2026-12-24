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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import watch.toob.common.remote.Remote
import watch.toob.common.app.models.local.LocalChanges
import watch.toob.common.app.models.local.LocalHistory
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
import watch.toob.tv.redesign.ui.loadErrorText
import watch.toob.tv.redesign.ui.rememberPulseState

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

enum class Ask { LIKE, DISLIKE, LATER, PLAYLIST, COMMENT }

internal class PhoneMetrics(val width: Dp, val height: Dp, val top: Dp, val bottom: Dp) {
    val side = 12.dp
    val header = 52.dp
    val chips = 48.dp
    val columns = if (width > 600.dp) (width / 320.dp).toInt().coerceIn(2, 4) else 1
}

@Composable
internal fun TopBar(m: PhoneMetrics, offset: () -> Float, unread: Int, chips: List<String>, selected: Int, onChip: (Int) -> Unit, onBell: (() -> Unit)?, onSearch: (() -> Unit)?) {
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = -offset() }
            .drawBehind { drawRect(Ink) }
            .padding(top = m.top)
    ) {
        Row(Modifier.fillMaxWidth().height(m.header).padding(start = 2.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.graphicsLayer { scaleX = .92f; scaleY = .92f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f) })
            Spacer(Modifier.weight(1f))
            if (onBell != null) Box(Modifier.press(.86f, onClick = onBell).size(44.dp), contentAlignment = Alignment.Center) {
                Glyph(NavIcons.bell, 25.dp, label = stringResource(R.string.toob_notifications))
                if (unread > 0) Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 3.dp).heightIn(min = 17.dp).background(AppColors.Accent, CircleShape).border(2.dp, Ink, CircleShape).padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(if (unread > 9) "9+" else unread.toString(), 10.5f, weight = 800) }
            }
            if (onSearch != null) Box(Modifier.press(.86f, onClick = onSearch).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.search, 24.dp, label = stringResource(R.string.toob_tab_search)) }
        }
        if (chips.isNotEmpty()) Box(Modifier.height(m.chips), contentAlignment = Alignment.Center) { FlatChips(chips, selected, onChip) }
    }
}

@Composable
internal fun FlatChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(labels) { i, label ->
            val on = i == selected
            Box(
                Modifier.press(.92f) { onSelect(i) }.semantics { this.selected = on }.heightIn(min = 32.dp).background(if (on) Color.White else Chip, RoundedCornerShape(8.dp)).padding(horizontal = 13.dp),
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
    class Videos(val cards: List<VideoCard>) : FeedEntry { override val key = cards.first().key }
    class Shorts(override val key: String, val cards: List<VideoCard>, val titled: Boolean = true) : FeedEntry
}

private fun tiles(columns: Int) = if (columns == 1) 2 else columns * 2 - 1

internal fun videoLines(cards: List<VideoCard>, columns: Int): List<FeedEntry> = cards.chunked(columns).map { FeedEntry.Videos(it) }

internal fun shortLines(cards: List<VideoCard>, columns: Int): List<FeedEntry> =
    cards.chunked(tiles(columns)).mapIndexed { i, line -> FeedEntry.Shorts("s-$i-${line.first().key}", line, i == 0) }

internal fun mixFeed(cards: List<VideoCard>, columns: Int, extraShorts: List<VideoCard> = emptyList()): List<FeedEntry> {
    val lines = videoLines(cards.filter { !it.short && it.browseId == null }.distinctBy { it.videoId }, columns)
    val size = tiles(columns)
    val shorts = (cards.filter { it.short } + extraShorts).distinctBy { it.videoId }.chunked(size).filter { it.size == size }
    val pause = if (columns == 1) 8 else 3
    val out = ArrayList<FeedEntry>()
    var block = 0
    lines.forEachIndexed { i, line ->
        out += line
        if (i % pause == 0 && block < shorts.size) {
            out += FeedEntry.Shorts("shorts-$block-${shorts[block].first().key}", shorts[block])
            block++
        }
    }
    return out
}

internal fun LazyListScope.feedEntries(entries: List<FeedEntry>, columns: Int, actions: CardActions, onShort: (VideoCard, List<VideoCard>) -> Unit, titles: Map<String, String> = emptyMap(), onEnd: () -> Unit) {
    itemsIndexed(entries, key = { _, e -> e.key }, contentType = { _, e -> if (e is FeedEntry.Shorts) 1 else 0 }) { i, entry ->
        NearEnd(i, entries.size, onEnd)
        when (entry) {
            is FeedEntry.Videos -> if (columns == 1) BigCard(entry.cards.first(), i, actions) else CardLine(entry.cards, columns, i, actions)
            is FeedEntry.Shorts -> ShortsBlock(entry.cards, tiles(columns), titles, entry.titled) { onShort(it, entry.cards) }
        }
    }
}

@Composable
internal fun CardLine(cards: List<VideoCard>, columns: Int, index: Int, actions: CardActions) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        cards.forEach { card -> Box(Modifier.weight(1f)) { BigCard(card, index, actions, inset = true) } }
        repeat(columns - cards.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
internal fun BigCard(card: VideoCard, index: Int, actions: CardActions, inset: Boolean = false, face: String? = null) {
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).rise(index, 5).press(.985f, onLong = { actions.menu(card) }) { actions.open(card) }) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).then(if (inset) Modifier.clip(RoundedCornerShape(14.dp)) else Modifier).background(Color(0xFF212121))) {
            RemoteImage(picturesOf(card), null, Modifier.fillMaxSize(), decodeWidth = 960, decodeHeight = 540, minWidth = 400)
            Duration(card, Modifier.align(Alignment.BottomEnd).padding(8.dp))
            if (card.progress > 0f) Progress(card.progress, Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp))
        }
        Row(Modifier.padding(start = if (inset) 0.dp else 12.dp, top = 12.dp)) {
            Avatar(face ?: LocalFace.current(card), card.channel.ifBlank { card.title }, 36.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp, bottom = 6.dp)) {
                Txt(titleOf(card), 15f, weight = 600, lines = 2, line = 1.33f)
                val sub = card.subtitle()
                if (sub.isNotBlank()) Txt(sub, 12.5f, Modifier.padding(top = 4.dp), color = Dim, lines = 2, line = 1.45f)
            }
            Box(Modifier.press(.85f) { actions.menu(card) }.size(44.dp), contentAlignment = Alignment.TopCenter) {
                Glyph(LookIcons.vertical, 18.dp, label = stringResource(R.string.toob_btn_more), modifier = Modifier.padding(top = 2.dp))
            }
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
internal fun ShortsBlock(cards: List<VideoCard>, across: Int, titles: Map<String, String> = emptyMap(), titled: Boolean = true, onOpen: (VideoCard) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = if (titled) 20.dp else 8.dp)) {
        if (titled) Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(NavIcons.shortsOn, 26.dp, AppColors.Accent)
            Txt(stringResource(R.string.toob_tab_shorts), 19f, weight = 800, spacing = -.03f)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cards.forEach { card -> key(card.key) { ShortTile(card, titles[card.videoId], Modifier.weight(1f)) { onOpen(card) } } }
            repeat(across - cards.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
internal fun ShortTile(card: VideoCard, known: String?, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.aspectRatio(9f / 14f).press(.96f, onClick = onClick).clip(RoundedCornerShape(12.dp)).background(Color(0xFF212121))) {
        RemoteImage(listOf(card.thumbnailUrl) + card.backdropUrls, null, Modifier.fillMaxSize(), decodeWidth = 360, decodeHeight = 560)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .5f to Color.Transparent, 1f to Color(0xD9000000))))
        val title = card.title.ifBlank { known.orEmpty() }
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            if (title.isNotBlank()) Txt(title, 14f, weight = 700, lines = 2, line = 1.28f)
            val views = card.meta?.substringBefore('\u00B7')?.trim()
            if (!views.isNullOrEmpty()) Txt(views, 12f, Modifier.padding(top = 3.dp), color = Color(0xFFDDDDDD), weight = 500)
        }
    }
}

@Composable
internal fun StartPage(store: SectionStore, sections: List<Section>, m: PhoneMetrics, unread: Int, actions: CardActions, onShort: (VideoCard, List<VideoCard>) -> Unit, onBell: (() -> Unit)?, onSearch: (() -> Unit)?, shorts: Boolean, top: Int, favorites: List<VideoCard>) {
    val ids = remember { listOf(SectionIds.HOME, SectionIds.MUSIC, SectionIds.GAMING, SectionIds.LIVE, SectionIds.NEWS, SectionIds.SPORTS) }
    val all = stringResource(R.string.toob_all)
    val chips = remember(sections, all) { ids.mapNotNull { id -> sections.firstOrNull { it.id == id } }.mapIndexed { i, s -> if (i == 0) all else s.title } }
    var selected by remember { mutableIntStateOf(0) }
    val section = sections.first { it.id == ids[selected] }
    val list = rememberLazyListState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val hider = rememberHider(list, with(density) { (m.top + m.header + m.chips).toPx() })
    LaunchedEffect(top) { if (top > 0) list.animateScrollToItem(0) }
    LaunchedEffect(section.id) { list.scrollToItem(0) }
    val pinned = selected == 0 && favorites.isNotEmpty()
    LaunchedEffect(pinned) { if (pinned && list.firstVisibleItemIndex <= 1 && list.firstVisibleItemScrollOffset == 0) list.scrollToItem(0) }
    LaunchedEffect(section.id, store, store.staleness) { store.ensure(section) }
    Box(Modifier.fillMaxSize()) {
        val load = store.states[section.id] ?: Load.Loading
        val pad = m.top + m.header + m.chips
        when {
            load is Load.Loading -> LoadingFeed(Modifier.padding(top = pad), m.columns)
            load is Load.Failed -> StartNotice(if (pinned) favorites else emptyList(), list, pad, m, actions) { Notice(stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry), it) { store.reload(section) } }
            load is Load.Content -> {
                val shortsSection = sections.firstOrNull { shorts && it.id == SectionIds.SHORTS }
                LaunchedEffect(shortsSection, store, store.staleness) { if (shortsSection != null && selected == 0) store.ensure(shortsSection) }
                val extra = if (selected == 0 && shorts) (store.states[SectionIds.SHORTS] as? Load.Content)?.rows?.flatMap { it.items }.orEmpty().take(8) else emptyList()
                val entries = remember(load, extra, m.columns, shorts) { mixFeed(load.rows.flatMap { it.items }.filter { shorts || !it.short }, m.columns, extra.map { it.copy(short = true) }) }
                if (entries.isEmpty()) StartNotice(if (pinned) favorites else emptyList(), list, pad, m, actions) { Notice(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_empty_section, section.title), stringResource(R.string.toob_retry), it) { store.reload(section) } }
                else LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(top = pad, bottom = m.bottom + 16.dp)) {
                    if (pinned) item(key = "favorites") { FavoritesRow(favorites, hint = true, actions, Modifier.padding(top = 6.dp, bottom = 14.dp)) }
                    feedEntries(entries, m.columns, actions, onShort) { load.rows.lastOrNull()?.let { store.loadMore(section.id, it.key) } }
                }
            }
        }
        TopBar(m, { hider.offset }, unread, chips, selected, { selected = it }, onBell, onSearch)
        StatusShade(m)
    }
}

@Composable
private fun StartNotice(favorites: List<VideoCard>, list: LazyListState, top: Dp, m: PhoneMetrics, actions: CardActions, notice: @Composable (Modifier) -> Unit) {
    if (favorites.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(top = top, bottom = m.bottom), contentAlignment = Alignment.Center) { notice(Modifier) }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(top = top, bottom = m.bottom + 16.dp)) {
        item(key = "favorites") { FavoritesRow(favorites, hint = true, actions, Modifier.padding(top = 6.dp, bottom = 14.dp)) }
        item(key = "notice") { notice(Modifier.padding(top = 60.dp)) }
    }
}

@Composable
internal fun StatusShade(m: PhoneMetrics) {
    Box(Modifier.fillMaxWidth().height(m.top + 10.dp).background(Brush.verticalGradient(0f to Ink, (m.top / (m.top + 10.dp)) to Ink, 1f to Color.Transparent)))
}

private enum class SubsFilter { ALL, VIDEOS, SHORTS, LIVE }

@Composable
internal fun SubsPage(
    channels: List<ChannelChip>, store: SectionStore, sections: List<Section>, signedIn: Boolean, m: PhoneMetrics, unread: Int, actions: CardActions,
    onShort: (VideoCard, List<VideoCard>) -> Unit, onChannel: (ChannelChip) -> Unit, onBell: (() -> Unit)?, onSearch: (() -> Unit)?, onSignIn: (() -> Unit)?, shorts: Boolean, top: Int,
) {
    val section = sections.first { it.id == SectionIds.SUBSCRIPTIONS }
    var filter by remember(shorts) { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val hider = rememberHider(list, with(density) { (m.top + m.header + m.chips).toPx() })
    LaunchedEffect(top) { if (top > 0) list.animateScrollToItem(0) }
    val shown = signedIn || channels.isNotEmpty()
    LaunchedEffect(shown, store, store.staleness) { if (shown) store.ensure(section) }
    val filters = remember(shorts) { SubsFilter.entries.filter { shorts || it != SubsFilter.SHORTS } }
    val chips = filters.map {
        stringResource(
            when (it) {
                SubsFilter.ALL -> R.string.toob_all
                SubsFilter.VIDEOS -> R.string.toob_videos
                SubsFilter.SHORTS -> R.string.toob_tab_shorts
                SubsFilter.LIVE -> R.string.toob_live
            }
        )
    }
    Box(Modifier.fillMaxSize()) {
        val pad = m.top + m.header + m.chips
        if (!shown) EmptySubs(Modifier.padding(top = m.top + m.header, bottom = m.bottom), onSearch, onSignIn)
        else {
            val load = store.states[section.id] ?: Load.Loading
            val picked = remember(load, filter, m.columns, filters) {
                val all = (load as? Load.Content)?.rows?.flatMap { it.items }.orEmpty().filter { shorts || !it.short }
                when (filters[filter]) {
                    SubsFilter.ALL -> mixFeed(all, m.columns)
                    SubsFilter.VIDEOS -> videoLines(all.filter { !it.short && !it.isLive && it.browseId == null }.distinctBy { it.videoId }, m.columns)
                    SubsFilter.SHORTS -> shortLines(all.filter { it.short }.distinctBy { it.videoId }, m.columns)
                    SubsFilter.LIVE -> videoLines(all.filter { it.isLive }.distinctBy { it.videoId }, m.columns)
                }
            }
            LaunchedEffect(filter) { list.scrollToItem(0) }
            LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(top = pad, bottom = m.bottom + 16.dp)) {
                if (channels.isNotEmpty()) item(key = "channels") {
                    LazyRow(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(channels, key = { _, c -> c.id }) { i, c ->
                            Column(Modifier.width(68.dp).rise(i, 6).press(.92f) { onChannel(c) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(68.dp).border(2.5.dp, if (c.fresh) AppColors.Accent else Color(0xFF3A3A3A), CircleShape), contentAlignment = Alignment.Center) {
                                    Avatar(c.avatarUrl, c.title, 58.dp)
                                }
                                Txt(c.title, 11.5f, Modifier.padding(top = 6.dp), color = Dim, weight = 500, align = TextAlign.Center)
                            }
                        }
                    }
                }
                if (!signedIn) item(key = "here") { StaysHere(R.string.toob_own_subs_stay_phone, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) }
                when (load) {
                    Load.Loading -> item(key = "load") { LoadingFeed(columns = m.columns) }
                    is Load.Failed -> item(key = "fail") { Notice(stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry), Modifier.padding(top = 80.dp)) { store.reload(section) } }
                    is Load.Content -> {
                        if (picked.isEmpty()) item(key = "none") { Notice(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_empty_section, chips[filter]), stringResource(R.string.toob_retry), Modifier.padding(top = 80.dp)) { store.reload(section) } }
                        else feedEntries(picked, m.columns, actions, onShort) { load.rows.lastOrNull()?.let { store.loadMore(section.id, it.key) } }
                    }
                }
            }
        }
        TopBar(m, { if (shown) hider.offset else 0f }, unread, if (shown) chips else emptyList(), filter, { filter = it }, onBell, onSearch)
        StatusShade(m)
    }
}

@Composable
internal fun YouPage(
    account: PhoneAccount?, store: SectionStore, sections: List<Section>, signedIn: Boolean, m: PhoneMetrics, actions: CardActions,
    onSearch: (() -> Unit)?, onSettings: () -> Unit, onSupport: () -> Unit, onSignIn: (() -> Unit)?, top: Int, supportShown: Boolean,
    favorites: List<VideoCard>, onHistory: () -> Unit,
) {
    val history = sections.first { it.id == SectionIds.HISTORY }
    val playlists = sections.first { it.id == SectionIds.PLAYLISTS }
    val list = rememberLazyListState()
    LaunchedEffect(top) { if (top > 0) list.animateScrollToItem(0) }
    LaunchedEffect(signedIn, store, store.staleness) {
        (if (signedIn) listOf(history, playlists) else listOf(history)).forEach { if (store.states[it.id] is Load.Failed) store.reload(it) else store.ensure(it) }
    }
    val seen = store.states[history.id]
    val watched = remember(seen, signedIn) { if (signedIn) emptyList() else (seen as? Load.Content)?.rows.orEmpty().flatMap { it.items } }
    val changes by LocalChanges.history.collectAsState()
    val started = remember(watched, changes) { watched.filter { LocalHistory.canResume(it.videoId) }.take(STARTED_MAX) }
    val rest = remember(watched, started) { (watched - started.toSet()).ifEmpty { watched } }
    val continueTitle = stringResource(R.string.toob_continue_watching)
    val support = supportShown && remember { Remote.isEnabled("support") }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(top = m.top + m.header, bottom = m.bottom + 20.dp)) {
            if (!signedIn) item(key = "out") { OutHead(onSignIn) }
            else item(key = "profile") {
                Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (account == null) Box(Modifier.size(68.dp).background(Soft, CircleShape)) else Avatar(account.photoUrl, account.name, 68.dp)
                    Column(Modifier.weight(1f)) {
                        Txt(account?.name.orEmpty(), 23f, weight = 800, spacing = -.03f, lines = 2, line = 1.15f)
                        account?.handle?.takeIf { it.isNotBlank() }?.let { Txt(it, 13.5f, Modifier.padding(top = 3.dp), color = Dim) }
                    }
                }
            }
            item(key = "settings") { SettingsEntry(onSettings) }
            if (signedIn) {
                shelf("history", history.title, store.states[history.id], actions)
                if (favorites.isNotEmpty()) item(key = "favorites") { FavoritesRow(favorites, hint = false, actions, Modifier.padding(top = 16.dp)) }
                val rows = (store.states[playlists.id] as? Load.Content)?.rows.orEmpty()
                if (store.states[playlists.id] !is Load.Content) shelf("playlists", playlists.title, store.states[playlists.id], actions)
                rows.forEach { row -> shelf("pl-${row.key}", row.title, Load.Content(listOf(row)), actions) }
            } else {
                if (started.isNotEmpty()) shelf("continue", continueTitle, Load.Content(listOf(FeedRow("continue", continueTitle, started))), actions)
                if (rest.isNotEmpty()) shelf("history", history.title, Load.Content(listOf(FeedRow("history", history.title, rest))), actions, onHistory)
                else if (seen is Load.Content) item(key = "none") { NoHistory(Modifier.padding(top = 26.dp, bottom = 12.dp)) }
                if (favorites.isNotEmpty()) item(key = "favorites") { FavoritesRow(favorites, hint = false, actions, Modifier.padding(top = 18.dp)) }
                if (onSignIn != null) item(key = "hint") { OwnHint(Modifier.padding(top = 22.dp)) }
            }
            if (support) item(key = "support") {
                Row(
                    Modifier.padding(start = 12.dp, end = 12.dp, top = 22.dp).fillMaxWidth().press(.97f, onClick = onSupport).background(Color.White, RoundedCornerShape(22.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SymbolTile(Color(0xFFC96A1E), PhoneIcons.cup, 48.dp, 15.dp)
                    Column(Modifier.weight(1f)) {
                        Txt(stringResource(R.string.toob_support_title), 16.5f, weight = 900, color = Ink, spacing = -.03f)
                        Txt(stringResource(R.string.toob_support_description), 12.5f, Modifier.padding(top = 3.dp), color = Color(0xFF55555C), weight = 600, lines = 3, line = 1.35f)
                    }
                    Glyph(PhoneIcons.right, 19.dp, Ink)
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Ink).padding(top = m.top).height(m.header).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
            if (onSearch != null) Box(Modifier.press(.86f, onClick = onSearch).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.search, 24.dp, label = stringResource(R.string.toob_tab_search)) }
            Box(Modifier.press(.86f, onClick = onSettings).size(44.dp), contentAlignment = Alignment.Center) { Glyph(NavIcons.gear, 24.dp, label = stringResource(R.string.toob_settings_title)) }
        }
    }
}

@Composable
private fun SettingsEntry(onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp).fillMaxWidth().press(.97f, onClick = onClick).background(Soft, shape).border(1.dp, Color.White.copy(alpha = .1f), shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        LogoTile(48.dp, 12.dp)
        Column(Modifier.weight(1f)) {
            Txt(stringResource(R.string.toob_you_settings), 16f, weight = 800, lines = 2, line = 1.2f, spacing = -.01f)
            Txt(stringResource(R.string.toob_you_settings_text), 12.5f, Modifier.padding(top = 3.dp), color = Dim, lines = 2, line = 1.35f)
        }
        Glyph(PhoneIcons.right, 20.dp, Dim)
    }
}

private const val STARTED_MAX = 20

private fun LazyListScope.shelf(id: String, title: String, load: Load?, actions: CardActions, onAll: (() -> Unit)? = null) {
    val items = (load as? Load.Content)?.rows?.flatMap { it.items }?.distinctBy { it.key }?.take(15).orEmpty()
    if (load is Load.Failed || load is Load.Content && items.isEmpty()) return
    item(key = id) {
        val tall = 174.dp + 50.dp * (androidx.compose.ui.platform.LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
        Column(Modifier.padding(top = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(title, 18f, Modifier.weight(1f), weight = 800, spacing = -.02f)
                if (onAll != null) Box(Modifier.press(.94f, onClick = onAll).heightIn(min = 44.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { Txt(stringResource(R.string.toob_own_see_all), 13f, weight = 700, color = Color(0xFFD0D0D0)) }
            }
            LazyRow(Modifier.padding(top = if (onAll != null) 0.dp else 10.dp).height(tall), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (load !is Load.Content) items(3) { Box(Modifier.size(188.dp, 106.dp).background(Soft, RoundedCornerShape(10.dp))) }
                else itemsIndexed(items, key = { _, c -> c.key }) { i, card ->
                    Column(Modifier.width(188.dp).rise(i, 4).press(.96f, onLong = { actions.menu(card) }) { actions.open(card) }) {
                        Thumb(card, Modifier.fillMaxWidth().aspectRatio(16f / 9f), radius = 10.dp)
                        Txt(titleOf(card), 13f, Modifier.padding(top = 7.dp), weight = 600, lines = 2, line = 1.3f)
                        if (card.channel.isNotBlank()) Txt(card.channel, 11.5f, Modifier.padding(top = 2.dp), color = Dim)
                        else if (!card.meta.isNullOrBlank()) Txt(card.meta, 11.5f, Modifier.padding(top = 2.dp), color = Dim)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BellPage(data: PhoneData, m: PhoneMetrics, onOpen: (String) -> Unit, onBack: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val items by produceState<List<Notification>?>(null, attempt) {
        value = null
        val result = runCatching { data.notifications() }
        failed = result.isFailure
        value = result.getOrDefault(emptyList())
    }
    Column(Modifier.fillMaxSize().background(Ink).padding(top = m.top)) {
        Row(Modifier.fillMaxWidth().height(m.header).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.press(.86f, onClick = onBack).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
            Txt(stringResource(R.string.toob_notifications), 20f, Modifier.padding(start = 6.dp), weight = 800, spacing = -.03f)
        }
        val list = items
        when {
            list == null -> LoadingLines()
            failed -> Box(Modifier.fillMaxSize().padding(bottom = m.bottom), contentAlignment = Alignment.Center) { Notice(stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry)) { attempt++ } }
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(bottom = m.bottom), contentAlignment = Alignment.Center) { Notice(stringResource(R.string.toob_notifications_none), null, stringResource(R.string.toob_retry)) { attempt++ } }
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = m.bottom + 16.dp)) {
                itemsIndexed(list, key = { _, n -> n.id }) { i, n ->
                    Row(
                        Modifier.fillMaxWidth().rise(i, 10).press(.985f) { n.videoId?.let(onOpen) }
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
private fun LoadingLines() {
    val pulse = rememberPulseState(900)
    Column(Modifier.graphicsLayer { alpha = .45f + .4f * pulse.value }) {
        repeat(7) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(48.dp).background(Color(0xFF212121), CircleShape))
                Column(Modifier.weight(1f).padding(top = 6.dp)) {
                    Box(Modifier.fillMaxWidth().height(13.dp).background(Color(0xFF212121), CircleShape))
                    Box(Modifier.padding(top = 9.dp).fillMaxWidth(.4f).height(11.dp).background(Soft, CircleShape))
                }
                Box(Modifier.size(76.dp, 43.dp).background(Color(0xFF212121), RoundedCornerShape(7.dp)))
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
