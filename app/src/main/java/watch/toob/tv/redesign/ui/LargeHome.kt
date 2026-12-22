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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import watch.toob.common.remote.Remote
import watch.toob.tv.R
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.MetaRepository
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.VideoCard

private const val ContinueKey = "toob_continue"
private const val ContinueMax = 20
private const val ContinueFrom = 0.02f
private const val ContinueTo = 0.95f
private const val ExtraRowsDelayMs = 600L
private const val HistoryRefreshDelayMs = 1_500L
private const val MetaDelayMs = 350L
private const val MetaSeparator = " · "
private val BareCount = Regex("""[\d.,'\s\u00A0\u202F]*\d[\s\u00A0\u202F]*(k|m|b|tsd|mio|mrd|mln|mld|md|mil|mi|bi|jt|rb|tn|tis|тыс|тис|млн|млрд|万|億|亿|萬|천|만|억)?\.?""", RegexOption.IGNORE_CASE)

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

private class CardShape(val width: Dp, val height: Dp, val gap: Dp, val across: Int, val space: Dp, val previousTop: Dp, val grow: Float, textHeight: Dp) {
    val step = width + gap
    val pitch = CardTop + height + TextTop + textHeight + space
}

private val WideShape = CardShape(204.dp, 115.dp, 16.dp, 4, 15.5.dp, 27.dp, 0.06f, LineTitle * 2 + LineMeta * 2 + 1.dp)
private val TallShape = CardShape(110.dp, 162.dp, 15.5.dp, 7, 29.dp, 14.5.dp, 0.05f, LineTitle * 2 + LineMeta + 1.dp)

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

private fun shapeOf(row: FeedRow) = if (row.items.all { it.short }) TallShape else WideShape

private fun unfinished(rows: List<FeedRow>): List<VideoCard> = rows
    .flatMap { it.items }
    .filter { it.progress > ContinueFrom && it.progress < ContinueTo && !it.isLive && !it.short }
    .distinctBy { it.videoId }
    .take(ContinueMax)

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
) {
    val sections = remember(services.sections) { services.sections.sections() }
    val shorts = remember(sections) { sections.firstOrNull { it.id == SectionIds.SHORTS }?.takeIf { Remote.isEnabled("shorts") && services.showShorts() } }
    val history = remember(sections, signedIn) { sections.firstOrNull { it.id == SectionIds.HISTORY }?.takeIf { signedIn } }

    if (shorts != null) LaunchedEffect(shorts.id, store) {
        delay(ExtraRowsDelayMs)
        store.ensure(shorts)
    }
    var played by remember { mutableStateOf(false) }
    val continued = rememberUnfinished(services, history, played) { played = false }

    val shortsRow = shorts?.let { section ->
        (store.states[section.id] as? Load.Content)?.rows?.firstOrNull { row -> row.items.isNotEmpty() }?.copy(title = section.title)
    }
    val continueTitle = stringResource(R.string.toob_continue_watching)
    val firstTitle = stringResource(R.string.toob_for_you)
    val rows = remember(homeRows, continued, shortsRow, continueTitle, firstTitle) {
        val filled = homeRows.filter { it.items.isNotEmpty() }
        val hasShorts = filled.any { shapeOf(it) === TallShape }
        val extra = listOfNotNull(
            continued.takeIf { it.isNotEmpty() }?.let { FeedRow(ContinueKey, continueTitle, it) },
            shortsRow?.takeUnless { hasShorts },
        )
        filled.take(1).map { if (it.title.isBlank()) it.copy(title = firstTitle) else it } + extra + filled.drop(1)
    }
    if (rows.isEmpty()) return

    LargeRows(
        rows = rows,
        active = active,
        bar = bar,
        metas = services.meta,
        onOpen = { card -> played = true; onOpen(card) },
        onUp = onUp,
        onRowNearEnd = { row ->
            when (row.key) {
                ContinueKey -> Unit
                shortsRow?.key -> store.loadMore(SectionIds.SHORTS, row.key)
                else -> store.loadMore(SectionIds.HOME, row.key)
            }
        },
    )
}

@Composable
private fun rememberUnfinished(services: AppServices, history: Section?, played: Boolean, onRefreshed: () -> Unit): List<VideoCard> {
    var cards by remember(history) { mutableStateOf(emptyList<VideoCard>()) }
    var loaded by remember(history) { mutableStateOf(false) }
    val focused = LocalWindowInfo.current.isWindowFocused
    if (history != null) LaunchedEffect(history, focused) {
        if (!focused || loaded && !played) return@LaunchedEffect
        delay(if (loaded) HistoryRefreshDelayMs else ExtraRowsDelayMs)
        services.sections.feed(history).catch { }.collect { rows ->
            cards = unfinished(rows)
            loaded = true
        }
        onRefreshed()
    }
    return cards
}

@Composable
private fun LargeRows(
    rows: List<FeedRow>,
    active: Boolean,
    bar: BarControl,
    metas: MetaRepository?,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    onRowNearEnd: (FeedRow) -> Unit,
) {
    var selected by remember { mutableStateOf<String?>(null) }
    var lastIndex by remember { mutableIntStateOf(0) }
    val cols = remember { mutableStateMapOf<String, Int>() }
    val firsts = remember { mutableStateMapOf<String, Int>() }
    val seen = remember { HashSet<String>() }
    val shapes = remember(rows) { rows.map(::shapeOf) }
    val single = rememberSingleLineRows(rows, shapes, firsts)
    val tops = remember(shapes, single) {
        shapes.indices.runningFold(FirstRowTop) { top, i -> top + shapes[i].pitch - if (single[i]) LineTitle else 0.dp }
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

    LaunchedEffect(row.key, row.items.size, ci >= row.items.size - 6) {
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
        val across = shapeOf(target).across
        cols[target.key] = col
        firsts[target.key] = (firsts[target.key] ?: 0).coerceIn(max(0, col - across + 1), col)
    }

    val openInfo = LocalOpenInfo.current
    RegisterKeys(active, onBack = { moveTo(0); false }) { k ->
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
                    metas = metas,
                    order = i,
                    seen = seen,
                    place = tops[i].value - shift,
                    scroll = scroll,
                )
            }
        }
    }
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
    metas: MetaRepository?,
    order: Int,
    seen: HashSet<String>,
    place: Float,
    scroll: State<Float>,
) {
    val top = animateFloatAsState(place, tween(550, easing = Glide), label = "largePlace")
    val slide = animateFloatAsState(first.toFloat(), tween(550, easing = Glide), label = "largeSlide")
    val rowDown = animateFloatAsState(if (below) BelowFocusDown.value else 0f, tween(550, easing = Glide), label = "largeRowDown")
    val cardsDown = animateFloatAsState(if (active) FocusedCardsDown.value else 0f, tween(550, easing = Glide), label = "largeCardsDown")
    val fade = animateFloatAsState(if (gone) 0f else 1f, tween(400), label = "largeFade")
    val heading = animateFloatAsState(if (selected) 1f else 0.54f, tween(300), label = "largeHeading")
    val from = max(0, first - 2)
    val to = min(row.items.lastIndex, first + shape.across + 2)
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = (top.value - scroll.value + rowDown.value).dp.toPx()
                alpha = fade.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
    ) {
        Text(
            row.title,
            color = Color.White, fontFamily = TightInter, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight(750), letterSpacing = (-0.16).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = StartX, top = HeadingTop, end = StartX)
                .height(HeadingHeight)
                .graphicsLayer { alpha = heading.value; compositingStrategy = CompositingStrategy.ModulateAlpha },
        )
        Spacer(Modifier.height(CardTop - HeadingHeight - HeadingTop))
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .height(shape.pitch - CardTop)
                .graphicsLayer {
                    translationX = StartX.toPx() + (from - slide.value) * shape.step.toPx()
                    translationY = cardsDown.value.dp.toPx()
                },
            horizontalArrangement = Arrangement.spacedBy(shape.gap),
        ) {
            for (j in from..to) {
                val card = row.items[j]
                key(card.key) {
                    LargeCard(card, shape, focused = active && j == col, shown = j >= first, labelled = j < first + shape.across, metas = metas.takeIf { near }, enterDelay = min(order, 2) * 80 + min(j, shape.across) * 30, seen = seen, seenKey = "${row.key}/${card.videoId}")
                }
            }
        }
    }
}

@Composable
private fun LargeCard(card: VideoCard, shape: CardShape, focused: Boolean, shown: Boolean, labelled: Boolean, metas: MetaRepository?, enterDelay: Int, seen: HashSet<String>, seenKey: String) {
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
                    urls = listOf(card.thumbnailUrl),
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
        CardText(card, shape, meta, focused, Modifier.graphicsLayer {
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
private fun CardText(card: VideoCard, shape: CardShape, meta: String?, focused: Boolean, modifier: Modifier) {
    val soft = if (focused) Color(0xFFD0D0D0) else AppColors.TextSecondary
    Column(modifier.padding(top = TextTop).fillMaxWidth()) {
        Text(card.title, color = if (focused) Color.White else Color(0xFFE8E8E8), style = TitleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(1.dp))
        if (shape === WideShape && card.channel.isNotBlank()) MetaLine(card.channel, soft)
        val line = if (shape === TallShape) meta?.split(MetaSeparator)?.firstOrNull { part -> part.any(Char::isDigit) } else meta
        if (!line.isNullOrBlank()) MetaLine(line, soft)
    }
}

@Composable
private fun MetaLine(text: String, color: Color) {
    Text(text, color = color, fontFamily = TightInter, fontSize = 12.sp, lineHeight = 14.sp, letterSpacing = 0.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun rememberMeta(card: VideoCard, metas: MetaRepository?): String? {
    val known = card.meta?.split(MetaSeparator).orEmpty().count { part -> part.any(Char::isDigit) }
    var loaded by remember(card.videoId) { mutableStateOf<String?>(null) }
    val wanted = metas != null && known < 2 && !card.short && !card.isLive && card.browseId == null
    if (wanted && loaded == null) LaunchedEffect(card.videoId) {
        delay(MetaDelayMs)
        loaded = metas?.meta(card)
    }
    val parts = (loaded ?: card.meta ?: return null).split(MetaSeparator)
    val first = parts.first()
    return if (BareCount.matches(first)) (listOf(stringResource(R.string.toob_views, first)) + parts.drop(1)).joinToString(MetaSeparator) else parts.joinToString(MetaSeparator)
}

@Composable
private fun rememberSingleLineRows(rows: List<FeedRow>, shapes: List<CardShape>, firsts: Map<String, Int>): List<Boolean> {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val long = remember(density) { HashMap<String, Boolean>() }
    return rows.mapIndexed { i, row ->
        val shape = shapes[i]
        val from = (firsts[row.key] ?: 0).coerceIn(0, row.items.lastIndex)
        (from..min(row.items.lastIndex, from + shape.across - 1)).none { j ->
            val title = row.items[j].title
            long.getOrPut("${shape.across}/$title") {
                measurer.measure(title, TitleStyle, constraints = Constraints(maxWidth = with(density) { shape.width.roundToPx() })).lineCount > 1
            }
        }
    }
}

private fun Modifier.focusRing(strength: () -> Float): Modifier = drawWithContent {
    drawContent()
    val a = strength().coerceIn(0f, 1f)
    if (a > 0.01f) {
        val out = 1.75.dp.toPx()
        drawRoundRect(
            Color.White.copy(alpha = a),
            topLeft = Offset(-out, -out),
            size = Size(size.width + out * 2, size.height + out * 2),
            cornerRadius = CornerRadius(8.25.dp.toPx()),
            style = Stroke(2.5.dp.toPx()),
        )
    }
}

private fun Modifier.focusShadow(strength: () -> Float): Modifier = drawWithCache {
    val width = size.width * 1.36f
    val height = size.height * 1.5f
    val image = sharedBitmap("largeShadow", this, layoutDirection, (width * 0.25f).toInt().coerceAtLeast(1), (height * 0.25f).toInt().coerceAtLeast(1)) {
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
