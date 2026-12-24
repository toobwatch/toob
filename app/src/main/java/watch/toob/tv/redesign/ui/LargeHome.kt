@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import watch.toob.common.app.models.local.LocalChanges
import watch.toob.common.app.models.local.LocalHistory
import watch.toob.common.remote.Remote
import watch.toob.tv.R
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.MetaRepository
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.data.withViewsWord

private const val ContinueMax = 20
private const val ServerContinueMin = 3
private const val ServerContinueShare = 0.6f
private const val ContinueFrom = 0.02f
private const val ContinueTo = 0.95f
private const val ContinueRestSeconds = 30f
private const val ExtraRowsDelayMs = 600L
private val ShortsRetries = longArrayOf(4_000L, 15_000L, 60_000L)
private const val HistoryRefreshDelayMs = 1_500L
private const val MetaDelayMs = 350L
private const val MetaSeparator = " · "

private val FirstRowTop = 53.dp
private val HeadingTop = 2.dp
private val HeadingHeight = 20.dp
private val CardTop = 30.dp
private val TextTop = 6.dp
private val LineTitle = 15.5.dp
private val LineMeta = 14.dp
private val FocusedCardsDown = 5.5.dp
private val FocusedTextDown = 8.dp
private val BelowFocusDown = 13.dp

private val Glide = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val Pop = CubicBezierEasing(0.3f, 1.45f, 0.5f, 1f)

private val RowRoom = 864.dp

private class CardShape(val width: Dp, val height: Dp, val gap: Dp, val across: Int, val space: Dp, val previousTop: Dp, val grow: Float, private val textHeight: Dp, val own: Boolean = false) {
    val step = width + gap

    fun widthOf(card: VideoCard): Dp = if (own && card.kind == CardKind.CHANNEL) height else width

    fun offsetOf(items: List<VideoCard>, index: Int): Dp {
        if (!own) return step * index
        var offset = 0.dp
        for (i in 0 until min(index, items.size)) offset += widthOf(items[i]) + gap
        return offset
    }

    fun firstFor(items: List<VideoCard>, col: Int, first: Int): Int {
        if (!own) return first.coerceIn(max(0, col - across + 1), col)
        val end = offsetOf(items, col) + widthOf(items[col])
        var from = min(first, col)
        while (from < col && end - offsetOf(items, from) > RowRoom) from++
        return from
    }

    fun lastFor(items: List<VideoCard>, first: Int): Int {
        if (!own) return first + across - 1
        val start = offsetOf(items, first)
        var last = first
        while (last < items.lastIndex && offsetOf(items, last + 1) + widthOf(items[last + 1]) - start <= RowRoom) last++
        return last
    }

    fun pitch(room: Float) = CardTop + height + TextTop + textHeight * room + space
}

private val WideShape = CardShape(204.dp, 115.dp, 16.dp, 4, 15.5.dp, 27.dp, 0.06f, LineTitle * 2 + LineMeta * 2 + 1.dp)
private val TallShape = CardShape(110.dp, 162.dp, 15.5.dp, 7, 29.dp, 14.5.dp, 0.05f, LineTitle * 2 + LineMeta + 1.dp)
private val ChannelShape = CardShape(100.dp, 100.dp, 24.dp, 7, 29.5.dp, 27.dp, 0.08f, LineTitle + 1.dp, own = true)
private val FavoriteShape = CardShape(204.dp, 115.dp, 18.dp, 4, 28.5.dp, 27.dp, 0.06f, LineTitle + LineMeta + 1.dp, own = true)

@OptIn(ExperimentalTextApi::class)
internal val TightInter: FontFamily = if (Build.VERSION.SDK_INT >= 26) {
    FontFamily(
        listOf(400, 650, 750).map { w ->
            Font(
                R.font.inter_variable, FontWeight(w),
                variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.Setting("opsz", 28f)),
            )
        }
    )
} else InterFamily

private val TitleStyle = TextStyle(fontFamily = TightInter, fontSize = 13.5.sp, lineHeight = 15.5.sp, fontWeight = FontWeight(650), letterSpacing = 0.sp)

private const val ShortsTitle = "Shorts"
private const val ShortsTitleJapanese = "ショート"

private fun isShortsRow(row: FeedRow) = (row.title.trim().equals(ShortsTitle, ignoreCase = true) || row.title.trim() == ShortsTitleJapanese) && row.items.all { it.short }

private fun shapeOf(row: FeedRow) = when {
    row.key == ChannelsKey -> ChannelShape
    row.key == FavoritesKey -> FavoriteShape
    row.key == OwnShortsKey || isShortsRow(row) -> TallShape
    else -> WideShape
}

private fun isStarted(card: VideoCard) = card.progress > 0f && card.progress < ContinueTo && !card.isLive && !card.short

private fun isFinished(card: VideoCard) = card.progress >= ContinueTo || (secondsLeft(card) ?: ContinueRestSeconds) < ContinueRestSeconds

private fun isUnfinished(card: VideoCard) = card.progress > ContinueFrom && !isFinished(card) && !card.isLive && !card.short

private fun unfinished(cards: List<VideoCard>): List<VideoCard> = cards.filter(::isUnfinished).distinctBy { it.videoId }.take(ContinueMax)

internal class Watched(val unfinished: List<VideoCard> = emptyList(), val finished: Set<String> = emptySet())

internal class ContinueRow {
    var focused = false
    private val shares = HashMap<String, Float>()
    private var chosen: String? = null
    private var order = emptyList<String>()

    fun find(rows: List<FeedRow>): FeedRow? {
        val known = rows.firstOrNull { it.key == chosen }
        if (known != null) return known
        return rows
            .filterIndexed { i, row -> i > 0 || row.title.isNotBlank() }
            .filter { startedShare(it) >= ServerContinueShare }
            .maxByOrNull(::startedShare)
            .also { chosen = it?.key }
    }

    fun merge(own: Watched, server: FeedRow?): List<VideoCard> {
        val cards = LinkedHashMap<String, VideoCard>()
        own.unfinished.forEach { cards.putIfMissing(it) }
        server?.items?.forEach { if (it.videoId !in own.finished) cards.putIfMissing(it) }
        val shown = if (focused) order.mapNotNull { cards[it] } else emptyList()
        return (shown + cards.values).distinctBy { it.videoId }.also { all -> order = all.map { it.videoId } }
    }

    private fun startedShare(row: FeedRow): Float {
        if (row.items.size < ServerContinueMin) return 0f
        return shares.getOrPut(row.key) { row.items.count(::isStarted).toFloat() / row.items.size }
    }

    private fun LinkedHashMap<String, VideoCard>.putIfMissing(card: VideoCard) {
        if (card.videoId !in this) put(card.videoId, card)
    }
}

@Composable
internal fun LargeHome(
    homeRows: List<FeedRow>,
    services: AppServices,
    store: SectionStore,
    signedIn: Boolean,
    active: Boolean,
    bar: BarControl,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    otherwise: @Composable () -> Unit,
) {
    val sections = remember(services.sections, appLanguage()) { services.sections.sections() }
    val focusedWindow = LocalWindowInfo.current.isWindowFocused
    val shorts = remember(sections, focusedWindow) { sections.firstOrNull { it.id == SectionIds.SHORTS }?.takeIf { Remote.isEnabled("shorts") && services.showShorts() } }
    val history = remember(sections) { sections.firstOrNull { it.id == SectionIds.HISTORY } }

    if (shorts != null) LaunchedEffect(shorts.id, store, store.staleness) {
        delay(ExtraRowsDelayMs)
        store.ensure(shorts)
        for (pause in ShortsRetries) {
            val loaded = snapshotFlow { store.states[shorts.id] }.first { it != null && it !is Load.Loading }
            if (loaded is Load.Content && loaded.rows.any { it.items.isNotEmpty() }) return@LaunchedEffect
            delay(pause)
            store.reload(shorts)
        }
    }
    var played by remember { mutableStateOf(false) }
    val continued = rememberUnfinished(services, history, store, signedIn, played) { played = false }
    val favorites = rememberFavorites(services)

    val shortsRow = shorts?.let { section ->
        (store.states[section.id] as? Load.Content)?.rows?.firstOrNull { row -> row.items.isNotEmpty() }?.copy(title = section.title)
    }
    val continueTitle = stringResource(R.string.toob_continue_watching)
    val firstTitle = stringResource(R.string.toob_for_you)
    val continueRow = remember(store) { ContinueRow() }
    val serverRow = remember(homeRows, continueRow) { continueRow.find(homeRows.filter { it.items.isNotEmpty() }) }
    val favoritesTitle = stringResource(R.string.toob_favorites)
    val rows = remember(homeRows, shorts, serverRow, continued, shortsRow, favorites, continueTitle, favoritesTitle, firstTitle) {
        val served = homeRows.filter { it.items.isNotEmpty() && it.key != serverRow?.key }
        val servedShorts = if (shorts != null) served.filter(::isShortsRow) else emptyList()
        val filled = served - servedShorts.toSet()
        val extra = listOfNotNull(
            continueRow.merge(continued, serverRow).takeIf { it.isNotEmpty() }?.let { FeedRow(ContinueKey, continueTitle, it) },
            favorites.takeIf { it.isNotEmpty() }?.let { FeedRow(FavoritesKey, favoritesTitle, it) },
            servedShorts.firstOrNull() ?: shortsRow,
        )
        filled.take(1).map { if (it.title.isBlank()) it.copy(title = firstTitle) else it } + extra + filled.drop(1)
    }
    if (homeRows.all { it.items.isEmpty() } && rows.none { isHomeRow(it.key) }) {
        otherwise()
        return
    }

    LargeRows(
        rows = rows,
        continueSize = serverRow?.items?.size ?: 0,
        onRow = { key -> continueRow.focused = key == ContinueKey },
        active = active,
        bar = bar,
        metas = services.meta,
        onOpen = { card -> played = true; onOpen(card) },
        onUp = onUp,
        onRowNearEnd = { row ->
            when (row.key) {
                ContinueKey -> serverRow?.let { store.loadMore(SectionIds.HOME, it.key) }
                FavoritesKey -> Unit
                shortsRow?.key -> store.loadMore(SectionIds.SHORTS, row.key)
                else -> store.loadMore(SectionIds.HOME, row.key)
            }
        },
    )
}

@Composable
internal fun rememberFavorites(services: AppServices): List<VideoCard> {
    val own = services.own ?: return emptyList()
    val changes by LocalChanges.favorites.collectAsState()
    LaunchedEffect(own, changes) { own.complete() }
    return remember(own, changes, services.blockedChanges()) { own.favorites() }
}

@Composable
internal fun rememberUnfinished(services: AppServices, history: Section?, store: SectionStore, signedIn: Boolean, played: Boolean, onRefreshed: () -> Unit): Watched {
    var watched by remember(history, store, signedIn) { mutableStateOf(Watched()) }
    var loaded by remember(history, store, signedIn) { mutableStateOf(false) }
    var loadedStaleness by remember(history, store, signedIn) { mutableIntStateOf(0) }
    var loadedChanges by remember(history, store, signedIn) { mutableIntStateOf(0) }
    val focused = LocalWindowInfo.current.isWindowFocused
    val staleness = store.staleness
    val changes by LocalChanges.history.collectAsState()
    val ownChanges = if (signedIn) 0 else changes
    if (history != null) LaunchedEffect(history, store, signedIn, focused, staleness, ownChanges) {
        if (!focused || loaded && !played && loadedStaleness == staleness && loadedChanges == ownChanges) return@LaunchedEffect
        if (signedIn) delay(if (loaded) HistoryRefreshDelayMs else ExtraRowsDelayMs)
        services.sections.feed(history).catch { }.collect { rows ->
            val cards = rows.flatMap { it.items }.filter { signedIn || LocalHistory.canResume(it.videoId) }
            watched = Watched(unfinished(cards), cards.filter(::isFinished).mapTo(HashSet()) { it.videoId })
            loaded = true
            loadedStaleness = staleness
            loadedChanges = ownChanges
        }
        onRefreshed()
    }
    return watched
}

@Composable
internal fun LargeRows(
    rows: List<FeedRow>,
    continueSize: Int,
    onRow: (String) -> Unit,
    active: Boolean,
    bar: BarControl,
    metas: MetaRepository?,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    onRowNearEnd: (FeedRow) -> Unit,
    fresh: Set<String> = emptySet(),
    startAt: String? = null,
) {
    val start = remember { startAt?.let { spotOf(rows, it) } }
    var selected by remember { mutableStateOf(start?.let { rows[it.first].key }) }
    var lastIndex by remember { mutableIntStateOf(start?.first ?: 0) }
    val cols = remember { mutableStateMapOf<String, Int>().apply { start?.let { put(rows[it.first].key, it.second) } } }
    val firsts = remember { mutableStateMapOf<String, Int>().apply { start?.let { put(rows[it.first].key, shapeOf(rows[it.first]).firstFor(rows[it.first].items, it.second, 0)) } } }
    val seen = remember { HashSet<String>() }
    val shownRows = remember { arrayOf(rows) }
    val touched = remember { booleanArrayOf(false) }
    if (shownRows[0] !== rows) {
        shownRows[0].forEach { old ->
            val col = cols[old.key] ?: 0
            val now = if (col > 0) rows.firstOrNull { it.key == old.key } else null
            if (now != null) {
                val next = followOwn(old, now, col).coerceIn(0, now.items.lastIndex)
                cols[old.key] = next
                firsts[old.key] = shapeOf(now).firstFor(now.items, next, firsts[old.key] ?: 0)
            }
        }
        rowAfterGone(shownRows[0], rows, selected)?.let {
            selected = rows[it].key
            lastIndex = it
        }
        val first = shownRows[0].firstOrNull()?.key
        if (selected == null && lastIndex == 0 && touched[0] && active && isHomeRow(first) && rows.any { it.key == first }) selected = first
        shownRows[0] = rows
    }
    val shapes = remember(rows) { rows.map(::shapeOf) }
    val single = rememberSingleLineRows(rows, shapes, firsts)
    val room = textRoom()
    val tops = remember(shapes, single, room) {
        shapes.indices.runningFold(FirstRowTop) { top, i -> top + shapes[i].pitch(room) - if (single[i]) LineTitle * room else 0.dp }
    }

    fun rowIndex() = rows.indexOfFirst { it.key == selected }.takeIf { it >= 0 } ?: lastIndex.coerceIn(0, rows.lastIndex)

    val ri = rowIndex()
    val row = rows[ri]
    val ci = (cols[row.key] ?: 0).coerceIn(0, row.items.lastIndex)
    val current = row.items[ci]

    val anchor = remember { ScrollAnchor(row.key, tops[ri]) }
    val shift = remember(rows, row.key) { anchor.follow(row.key, tops[ri]) }
    val target = if (ri == 0) 0f else (tops[ri - 1] - shapes[ri - 1].previousTop).value
    val scroll = animateFloatAsState(target - shift, tween(550, easing = Glide), label = "largeScroll")

    SideEffect { onRow(row.key) }
    LaunchedEffect(row.key, row.items.size, if (row.key == ContinueKey) continueSize else 0, if (ci >= row.items.size - 6) ci else -1) {
        if (ci >= row.items.size - 6) onRowNearEnd(row)
    }

    val context = LocalContext.current
    LaunchedEffect(current.key) {
        bar.ambientSoft = false
        bar.ambientCentered = true
        delay(180)
        ambientColor(context, current.thumbnailUrl)?.let { bar.ambient = it }
    }
    LaunchedEffect(ri > 0) { bar.away = ri > 0 }
    DisposableEffect(Unit) { onDispose { bar.away = false; bar.ambientCentered = false } }

    fun moveTo(index: Int) {
        selected = rows[index].key
        lastIndex = index
    }

    fun moveCol(target: FeedRow, col: Int) {
        cols[target.key] = col
        firsts[target.key] = shapeOf(target).firstFor(target.items, col, firsts[target.key] ?: 0)
    }

    val openInfo = LocalOpenInfo.current
    val local = remember(rows) { LocalHistory.isActive }
    val freshText = stringResource(R.string.toob_own_new_video)
    val speak = {
        val line = rows[rowIndex()]
        val card = line.items[(cols[line.key] ?: 0).coerceIn(0, line.items.lastIndex)]
        card.speech(context, line.title, freshText.takeIf { line.key == ChannelsKey && card.videoId in fresh })
    }
    RegisterKeys(active, onBack = { moveTo(0); false }, ok = { OkMode.Menu }, speak = speak) { k ->
        touched[0] = true
        val r = rowIndex()
        val line = rows[r]
        val c = (cols[line.key] ?: 0).coerceIn(0, line.items.lastIndex)
        when {
            k == Key.DirectionLeft -> if (c > 0) moveCol(line, c - 1)
            k == Key.DirectionRight -> if (c < line.items.lastIndex) moveCol(line, c + 1)
            k == Key.DirectionUp -> if (r > 0) moveTo(r - 1) else onUp()
            k == Key.DirectionDown -> if (r < rows.lastIndex) moveTo(r + 1)
            k.isEnter() -> onOpen(line.items[c])
            k.isMenu() -> openInfo(line.items[c])
            else -> return@RegisterKeys false
        }
        true
    }

    Box(Modifier.fillMaxSize()) {
        for (i in max(0, ri - 2)..min(rows.lastIndex, ri + 2)) {
            key(rows[i].key) {
                LargeRow(
                    row = rows[i],
                    shape = shapes[i],
                    col = (cols[rows[i].key] ?: 0).coerceIn(0, rows[i].items.lastIndex),
                    first = (firsts[rows[i].key] ?: 0).coerceIn(0, rows[i].items.lastIndex),
                    selected = i == ri,
                    active = active && i == ri,
                    gone = i < ri - 1,
                    below = active && i > ri,
                    near = i in ri - 1..ri + 1,
                    shownRow = i in ri..ri + 2,
                    metas = metas,
                    order = i,
                    seen = seen,
                    place = tops[i].value - shift,
                    scroll = scroll,
                    tag = tagOf(rows[i].key, local),
                    fresh = fresh,
                )
            }
        }
    }
}

internal fun spotOf(rows: List<FeedRow>, card: String): Pair<Int, Int>? {
    rows.forEachIndexed { i, row ->
        val at = row.items.indexOfFirst { it.key == card }
        if (at >= 0) return i to at
    }
    return null
}

internal fun rowAfterGone(before: List<FeedRow>, after: List<FeedRow>, key: String?): Int? {
    if (!isHomeRow(key) || after.any { it.key == key }) return null
    val at = before.indexOfFirst { it.key == key }
    if (at < 0) return null
    val left = after.mapTo(HashSet()) { it.key }
    val next = before.drop(at + 1).firstOrNull { it.key in left } ?: before.take(at).lastOrNull { it.key in left } ?: return null
    return after.indexOfFirst { it.key == next.key }
}

internal fun followOwn(before: FeedRow, after: FeedRow, index: Int): Int {
    if (!isOwnRow(before.key)) return followCard(before.items, after.items, index)
    val card = before.items.getOrNull(index) ?: return index
    val same = after.items.indexOfFirst { it.key == card.key }
    if (same >= 0) return same
    val left = after.items.mapTo(HashSet()) { it.key }
    return max(0, before.items.subList(0, index).count { it.key in left } - 1)
}

private class ScrollAnchor(private var key: String, private var top: Dp) {
    private var shift = 0f

    fun follow(key: String, top: Dp): Float {
        if (key == this.key) shift += (top - this.top).value
        this.key = key
        this.top = top
        return shift
    }
}

@Composable
private fun LargeRow(
    row: FeedRow,
    shape: CardShape,
    col: Int,
    first: Int,
    selected: Boolean,
    active: Boolean,
    gone: Boolean,
    below: Boolean,
    near: Boolean,
    shownRow: Boolean,
    metas: MetaRepository?,
    order: Int,
    seen: HashSet<String>,
    place: Float,
    scroll: State<Float>,
    tag: RowTag?,
    fresh: Set<String>,
) {
    val top = animateFloatAsState(place, tween(550, easing = Glide), label = "largePlace")
    val slide = animateFloatAsState(shape.offsetOf(row.items, first).value, tween(550, easing = Glide), label = "largeSlide")
    val rowDown = animateFloatAsState(if (below) BelowFocusDown.value else 0f, tween(550, easing = Glide), label = "largeRowDown")
    val cardsDown = animateFloatAsState(if (active) FocusedCardsDown.value else 0f, tween(550, easing = Glide), label = "largeCardsDown")
    val fade = animateFloatAsState(if (gone) 0f else 1f, tween(400), label = "largeFade")
    val room = textRoom()
    val heading = animateFloatAsState(if (selected) 1f else 0.54f, tween(300), label = "largeHeading")
    val from = max(0, first - 2)
    val last = shape.lastFor(row.items, first)
    val to = min(row.items.lastIndex, last + 3)
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = (top.value - scroll.value + rowDown.value).dp.toPx()
                alpha = fade.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
    ) {
        Row(
            Modifier
                .padding(start = StartX, top = HeadingTop, end = StartX)
                .height(HeadingHeight * room),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                row.title,
                color = Color.White, fontFamily = TightInter, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight(750), letterSpacing = (-0.16).sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .graphicsLayer { alpha = heading.value; compositingStrategy = CompositingStrategy.ModulateAlpha },
            )
            if (tag != null) HeadingTag(tag, shown = active)
        }
        Spacer(Modifier.height(CardTop - HeadingHeight * room - HeadingTop))
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .height(shape.pitch(room) - CardTop)
                .graphicsLayer {
                    translationX = StartX.toPx() + (shape.offsetOf(row.items, from).value - slide.value).dp.toPx()
                    translationY = cardsDown.value.dp.toPx()
                },
            horizontalArrangement = Arrangement.spacedBy(shape.gap),
        ) {
            for (j in from..to) {
                val card = row.items[j]
                key(card.key) {
                    if (card.key == RetryKey) RetryTile(card, focused = active && j == col)
                    else if (shape.own) LargeOwnCard(
                        card, shape.widthOf(card), shape.height, focused = active && j == col, shown = j >= first, labelled = j <= last, load = shownRow || near, fresh = row.key == ChannelsKey && card.videoId in fresh,
                        kindShown = row.key == FavoritesKey, enterDelay = min(order, 2) * 80 + min(j, shape.across) * 30, seen = seen, seenKey = "${row.key}/${card.key}",
                    )
                    else LargeCard(card, shape, focused = active && j == col, shown = j >= first, labelled = j < first + shape.across, metas = metas.takeIf { near }, loadTitle = shownRow && j in first until first + shape.across, enterDelay = min(order, 2) * 80 + min(j, shape.across) * 30, seen = seen, seenKey = "${row.key}/${card.videoId}")
                }
            }
        }
    }
}

@Composable
private fun LargeCard(card: VideoCard, shape: CardShape, focused: Boolean, shown: Boolean, labelled: Boolean, metas: MetaRepository?, loadTitle: Boolean, enterDelay: Int, seen: HashSet<String>, seenKey: String) {
    val visible = animateFloatAsState(if (shown) 1f else 0f, tween(350), label = "largeShown")
    val label = animateFloatAsState(if (labelled) 1f else 0f, tween(350), label = "largeLabel")
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(450, easing = Pop), label = "largeFocus")
    val ring = animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "largeRing")
    val already = remember { seenKey in seen }
    val enter = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!already) {
            seen.add(seenKey)
            delay(enterDelay.toLong())
            enter.animateTo(1f, tween(700, easing = Glide))
        }
    }
    val corner = RoundedCornerShape(7.dp)
    val meta = rememberMeta(card, metas.takeIf { shown && labelled })
    Column(
        Modifier
            .width(shape.width)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                alpha = enter.value * visible.value
                translationY = (1f - enter.value) * 20.dp.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
    ) {
        Box(
            Modifier
                .size(shape.width, shape.height)
                .graphicsLayer {
                    val scale = 1f + shape.grow * f.value
                    scaleX = scale; scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .focusShadow { ring.value }
                .focusRing { ring.value }
        ) {
            Box(Modifier.fillMaxSize().clip(corner).background(Color(0xFF1A1A1A))) {
                RemoteImage(
                    urls = shownImages(card, loadTitle, 480, 270),
                    contentDescription = card.title,
                    modifier = Modifier.fillMaxSize(),
                    decodeWidth = 480,
                    decodeHeight = 270,
                )
                CardBadge(card, Modifier.align(Alignment.BottomEnd))
                if (card.progress > 0f) {
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 7.dp, end = 7.dp, bottom = 6.dp)
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.35f))
                    ) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(card.progress.coerceIn(0f, 1f)).background(AppColors.Accent))
                    }
                }
            }
        }
        CardText(card, shownTitle(card, loadTitle), shape, meta, focused, Modifier.graphicsLayer {
            translationY = FocusedTextDown.toPx() * f.value
            alpha = label.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        })
    }
}

@Composable
private fun CardBadge(card: VideoCard, modifier: Modifier) {
    val label = (if (card.isLive) stringResource(R.string.toob_live_badge) else card.duration) ?: return
    Text(
        label, color = Color.White, fontFamily = TightInter, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight(650), letterSpacing = 0.sp, maxLines = 1,
        modifier = modifier
            .padding(end = 5.dp, bottom = if (card.progress > 0f) 14.dp else 5.dp)
            .background(if (card.isLive) AppColors.Accent else Color(0xB3000000), RoundedCornerShape(3.5.dp))
            .padding(horizontal = 4.5.dp),
    )
}

@Composable
private fun CardText(card: VideoCard, title: String, shape: CardShape, meta: String?, focused: Boolean, modifier: Modifier) {
    val soft = if (focused) Color(0xFFD0D0D0) else AppColors.TextSecondary
    Column(modifier.padding(top = TextTop).fillMaxWidth()) {
        Text(title, color = if (focused) Color.White else Color(0xFFE8E8E8), style = TitleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(1.dp))
        if (shape === WideShape && card.channel.isNotBlank()) MetaLine(card.channel, soft)
        val line = if (shape === TallShape) meta?.split(MetaSeparator)?.firstOrNull { part -> part.any(Char::isDigit) } else meta
        if (!line.isNullOrBlank()) {
            if (shape === TallShape) MetaLine(line, soft, remember(line) { countAndWord(line) }, " ") else MetaLine(line, soft)
        }
    }
}

@Composable
private fun MetaLine(text: String, color: Color, parts: List<String> = remember(text) { text.split(MetaSeparator) }, separator: String = MetaSeparator) {
    FittedText(parts, separator) { line, fit, onCut ->
        Text(
            line, color = color, fontFamily = TightInter, fontSize = 12.sp, lineHeight = 14.sp, letterSpacing = 0.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = fit, onTextLayout = { onCut(it.hasVisualOverflow) },
        )
    }
}

private fun countAndWord(text: String): List<String> {
    val cut = text.lastIndexOf(' ')
    return if (cut > text.indexOfLast(Char::isDigit)) listOf(text.substring(0, cut), text.substring(cut + 1)) else listOf(text)
}

@Composable
internal fun rememberMeta(card: VideoCard, metas: MetaRepository?): String? {
    val known = card.meta?.split(MetaSeparator).orEmpty().count { part -> part.any(Char::isDigit) }
    var loaded by remember(card.videoId) { mutableStateOf<String?>(null) }
    val wanted = metas != null && known < (if (card.short) 1 else 2) && !card.isLive && card.browseId == null
    if (wanted && loaded == null) LaunchedEffect(card.videoId) {
        delay(MetaDelayMs)
        loaded = metas?.meta(card)
    }
    val parts = (loaded ?: card.meta ?: return null).split(MetaSeparator)
    val context = LocalContext.current
    return withViewsWord(parts) { context.getString(R.string.toob_views, it) }.joinToString(MetaSeparator)
}

@Composable
private fun rememberSingleLineRows(rows: List<FeedRow>, shapes: List<CardShape>, firsts: Map<String, Int>): List<Boolean> {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val long = remember(density) { HashMap<String, Boolean>() }
    if (titlesMayChange) return rows.map { false }
    return rows.mapIndexed { i, row ->
        val shape = shapes[i]
        if (shape.own) return@mapIndexed false
        val from = (firsts[row.key] ?: 0).coerceIn(0, row.items.lastIndex)
        (from..min(row.items.lastIndex, from + shape.across - 1)).none { j ->
            val title = row.items[j].title
            long.getOrPut("${shape.across}/$title") {
                measurer.measure(title, TitleStyle, constraints = Constraints(maxWidth = with(density) { shape.width.roundToPx() })).lineCount > 1
            }
        }
    }
}

internal fun Modifier.focusRing(round: Boolean = false, strength: () -> Float): Modifier = drawWithContent {
    drawContent()
    val a = strength().coerceIn(0f, 1f)
    if (a > 0.01f) {
        val out = 1.75.dp.toPx()
        drawRoundRect(
            Color.White.copy(alpha = a),
            topLeft = Offset(-out, -out),
            size = Size(size.width + out * 2, size.height + out * 2),
            cornerRadius = CornerRadius(if (round) size.height / 2f + out else 8.25.dp.toPx()),
            style = Stroke(2.5.dp.toPx()),
        )
    }
}

internal fun Modifier.focusShadow(round: Boolean = false, strength: () -> Float): Modifier = drawWithCache {
    val width = size.width * 1.36f
    val height = size.height * 1.5f
    val image = sharedBitmap(if (round) "roundShadow" else "largeShadow", this, layoutDirection, (width * 0.25f).toInt().coerceAtLeast(1), (height * 0.25f).toInt().coerceAtLeast(1)) {
        val radius = this.size.width / 2f
        scale(1f, this.size.height / this.size.width, pivot = Offset(radius, this.size.height / 2f)) {
            drawCircle(
                Brush.radialGradient(
                    0f to Color.Black.copy(alpha = 0.85f), 0.55f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent,
                    center = center, radius = radius,
                ),
                radius = radius,
            )
        }
    }
    onDrawBehind {
        val a = strength().coerceIn(0f, 1f)
        if (a > 0.01f) {
            drawImage(
                image,
                dstOffset = IntOffset((-size.width * 0.18f).toInt(), (-size.height * 0.14f).toInt()),
                dstSize = IntSize(width.toInt(), height.toInt()),
                alpha = a,
                filterQuality = FilterQuality.Low,
            )
        }
    }
}
