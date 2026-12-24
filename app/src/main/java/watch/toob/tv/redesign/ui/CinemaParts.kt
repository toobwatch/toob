@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.common.misc.ChildMode
import watch.toob.tv.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.MetaRepository
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.data.VideoDetails
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal val Smooth = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
internal var narrowMargins by mutableStateOf(false)
internal val StartX get() = if (narrowMargins) 48.dp else 60.dp
private val CardW = 158.dp
private val CardH = 89.dp
private val Gap = 13.dp
internal val RowH = 155.dp
private val OwnRowH = 180.dp
private val FavoriteGap = 19.dp
private val ChannelGap = 29.dp
internal val BaseY = 313.dp
internal val Ink = Color(0xFF07070A)

internal fun rowHeight(row: FeedRow): Dp = if (isOwnRow(row.key)) OwnRowH else RowH

private fun widthIn(row: FeedRow, card: VideoCard): Dp = if (isOwnRow(row.key) && card.kind == CardKind.CHANNEL) CardH else CardW

private fun gapOf(row: FeedRow): Dp = when (row.key) {
    ChannelsKey -> ChannelGap
    FavoritesKey -> FavoriteGap
    else -> Gap
}

private fun offsetIn(row: FeedRow, index: Int): Dp {
    if (!isOwnRow(row.key)) return (CardW + Gap) * index
    var offset = 0.dp
    for (i in 0 until min(index, row.items.size)) offset += widthIn(row, row.items[i]) + gapOf(row)
    return offset
}

private fun topAt(tops: List<Dp>, position: Float): Float {
    val at = position.coerceIn(0f, tops.lastIndex.toFloat())
    val index = at.toInt()
    val top = tops[index].value
    return if (index == tops.lastIndex) top + (position - at) * RowH.value else top + (tops[index + 1].value - top) * (at - index)
}

private val BLANK_LINES = Regex("""\n\s*\n+""")

internal fun titleSize(len: Int) = when {
    len < 20 -> 50
    len < 32 -> 43
    else -> 36
}

@Composable
internal fun HeroBackdrop(card: VideoCard) {
    LightCrossfade(targetState = card.key to card.backdropUrls.firstOrNull(), animationSpec = tween(900), label = "heroBg") { _ ->
        var wide by remember { mutableStateOf(false) }
        val zoom = remember { Animatable(1f) }
        LaunchedEffect(wide) { if (wide) zoom.animateTo(1.045f, tween(26000, easing = LinearEasing)) }
        val urls = remember(card.key, card.backdropUrls.firstOrNull()) { backdropCandidates(card.backdropUrls) }
        Box(Modifier.fillMaxSize()) {
            RemoteImage(
                urls = urls,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.66f)
                    .fillMaxHeight()
                    .graphicsLayer { scaleX = zoom.value; scaleY = zoom.value },
                alignment = Alignment.Center,
                placeholder = Color.Transparent,
                decodeWidth = 1280,
                decodeHeight = 720,
                minWidth = 900,
                onLoaded = { wide = it >= 1000 },
            )
        }
    }
}

@Composable
internal fun HeroScrims() {
    Box(
        Modifier.fillMaxSize().baked(key = "heroScrims") {
            drawRect(
                Brush.horizontalGradient(
                    0f to Ink, 0.5f to Ink.copy(alpha = 0.97f), 0.6f to Ink.copy(alpha = 0.88f),
                    0.69f to Ink.copy(alpha = 0.5f), 0.82f to Ink.copy(alpha = 0.12f), 1f to Color.Transparent,
                )
            )
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.55f), 0.18f to Color.Transparent, 0.45f to Color.Transparent,
                    0.72f to Ink.copy(alpha = 0.85f), 1f to Ink,
                )
            )
        }
    )
}

internal fun metaParts(channel: String, meta: String?): List<String> =
    listOf(channel).filter { it.isNotBlank() } + meta.orEmpty().split(" · ").filter { it.isNotBlank() }

@Composable
internal fun FittedText(parts: List<String>, separator: String, modifier: Modifier = Modifier, text: @Composable (String, Modifier, (Boolean) -> Unit) -> Unit) {
    var count by remember(parts) { mutableIntStateOf(parts.size) }
    val cut = remember(parts) { booleanArrayOf(false) }
    text(parts.take(count).joinToString(separator), modifier.drawWithContent { if (!cut[0]) drawContent() }) { overflow ->
        cut[0] = overflow && count > 1
        if (cut[0]) count--
    }
}

@Composable
internal fun HeroInfo(card: VideoCard, kicker: String, topPad: Dp = 82.dp, active: Boolean = true, rowKey: String = "", fresh: Boolean = false, metas: MetaRepository? = null) {
    val waiting = card.key == RetryKey
    val context = LocalContext.current
    val childMode = remember(card.key) { ChildMode.isEnabled(context) }
    Column(Modifier.padding(start = StartX, top = topPad).width(500.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.staggerIn(30, 24f)) {
            if (card.isLive) {
                Text(
                    stringResource(R.string.toob_live).uppercase(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                    modifier = Modifier.background(AppColors.Accent, RoundedCornerShape(3.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                if (waiting) "" else kicker.uppercase(), color = Color(0xD9FFFFFF), fontSize = 11.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))
        val title = if (waiting) kicker else card.title
        val size = titleSize(title.length)
        Text(
            title,
            color = Color.White,
            fontSize = size.sp,
            lineHeight = (size * 0.98f).sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-size * 0.045f).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.staggerIn(90, 30f),
        )
        if (waiting) return@Column
        Spacer(Modifier.height(12.dp))
        val told = if (rowKey == ContinueKey) card.copy(meta = rememberMeta(card, metas)) else card
        FittedText(heroFacts(told, rowKey, fresh), "  ·  ", Modifier.staggerIn(160, 30f)) { line, fit, onCut ->
            Text(
                line, color = Color(0xD1FFFFFF), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = fit, onTextLayout = { onCut(it.hasVisualOverflow) },
            )
        }
        Spacer(Modifier.height(17.dp))
        val hint by animateColorAsState(if (active) Color.White else Color(0x47FFFFFF), tween(300), label = "heroHint")
        val hintText = if (active) Color.Black else Color.White
        Row(Modifier.staggerIn(240, 30f), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(hint)
                    .padding(horizontal = 19.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(heroIcon(card), null, tint = hintText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
                Text(stringResource(heroAction(card, rowKey)), color = hintText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            if (card.key != FindKey && (card.kind != CardKind.CHANNEL || !childMode)) Box(
                Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .padding(horizontal = 19.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Menu, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(if (card.kind == CardKind.VIDEO) R.string.toob_more_info_btn else R.string.toob_detail_more), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun heroIcon(card: VideoCard): ImageVector = if (card.key == FindKey) Icons.Filled.Search else Icons.Filled.PlayArrow

private fun heroAction(card: VideoCard, rowKey: String): Int = when {
    card.key == FindKey -> R.string.toob_own_find_channels
    card.kind == CardKind.CHANNEL -> R.string.open_channel
    card.kind == CardKind.PLAYLIST -> R.string.open_playlist
    rowKey == ContinueKey -> R.string.toob_continue_watching
    else -> R.string.toob_watch
}

@Composable
private fun heroFacts(card: VideoCard, rowKey: String, fresh: Boolean): List<String> = when {
    card.key == FindKey -> listOf(stringResource(R.string.toob_own_find_text))
    card.kind == CardKind.CHANNEL && rowKey == ChannelsKey -> listOf(stringResource(if (fresh) R.string.toob_own_new_video else R.string.toob_own_subscribed_channel))
    card.kind == CardKind.PLAYLIST -> listOfNotNull(card.channel.ifBlank { null }, stringResource(R.string.toob_playlist), videoCount(card))
    else -> {
        val left = if (rowKey == ContinueKey) minutesLeft(card) else null
        val length = if (card.isLive) stringResource(R.string.toob_live) else if (left != null) stringResource(R.string.toob_minutes_left, left) else card.duration
        listOfNotNull(card.channel.ifBlank { null }, length) + metaParts("", card.meta)
    }
}

@Composable
internal fun RowView(row: FeedRow, index: Int, animR: State<Float>, col: Int, active: Boolean, seen: HashSet<String>, onScreen: Boolean = false, tops: List<Dp>? = null, tag: RowTag? = null, fresh: Set<String> = emptySet()) {
    val own = isOwnRow(row.key)
    val slide = animateFloatAsState(offsetIn(row, col).value, tween(800, easing = Smooth), label = "animC")
    val start = max(0, col - 3)
    val end = min(row.items.lastIndex, col + 8)
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val d = index - animR.value
                translationY = BaseY.toPx() + if (tops == null) d * RowH.toPx() else (tops[index].value - topAt(tops, animR.value)).dp.toPx()
                alpha = if (d < 0f) (1f + d * 1.3f).coerceIn(0f, 1f) else if (d > 2f) 0f else 1f
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
    ) {
        Row(Modifier.padding(start = StartX, bottom = 29.dp, end = StartX), verticalAlignment = Alignment.CenterVertically) { Text(
            row.title,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .graphicsLayer { alpha = 0.6f + 0.4f * (1f - min(1f, abs(index - animR.value))); compositingStrategy = CompositingStrategy.ModulateAlpha },
        )
            if (tag != null) HeadingTag(tag, shown = active)
        }
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .height(if (own) OwnRowH - 48.dp else CardH)
                .graphicsLayer { translationX = StartX.toPx() + (offsetIn(row, start).value - slide.value).dp.toPx() },
            horizontalArrangement = Arrangement.spacedBy(gapOf(row)),
            verticalAlignment = if (own) Alignment.Top else Alignment.CenterVertically,
        ) {
            for (j in start..end) {
                val card = row.items[j]
                key(card.key) {
                    if (card.key == RetryKey) RetryTile(card, focused = active && j == col)
                    else if (own) CinemaOwnCard(
                        card, widthIn(row, card), CardH, focused = active && j == col, load = onScreen && j in col - 1..col + 8, fresh = row.key == ChannelsKey && card.videoId in fresh,
                        enterDelay = 350 + index * 120 + j * 50, seen = seen, entranceEligible = j < 8 && index < 3,
                    )
                    else CinemaCard(card, focused = active && j == col, loadTitle = active && abs(j - col) <= 2, loadImage = onScreen && j in col - 1..col + 6, enterDelay = 350 + index * 120 + j * 50, seen = seen, entranceEligible = j < 8 && index < 3)
                }
            }
        }
    }
}

@Composable
private fun CinemaCard(card: VideoCard, focused: Boolean, loadTitle: Boolean, loadImage: Boolean, enterDelay: Int, seen: HashSet<String>, entranceEligible: Boolean) {
    val f = animateFloatAsState(if (focused) 1f else 0f, spring(0.62f, 380f), label = "cardFocus")
    val already = !entranceEligible || seen.contains(card.videoId)
    val enter = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!already) {
            seen.add(card.videoId)
            delay(enterDelay.toLong())
            enter.animateTo(1f, tween(650, easing = Smooth))
        }
    }
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .size(CardW, CardH)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                val ff = f.value
                alpha = (enter.value * (0.78f + 0.22f * ff.coerceIn(0f, 1f))).coerceIn(0f, 1f)
                translationY = (1f - enter.value) * 35.dp.toPx() - 8.dp.toPx() * ff
                val sc = 1f + 0.2f * ff
                scaleX = sc; scaleY = sc
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithCache {
                val sw = size.width * 1.4f
                val sh = size.height * 1.6f
                val img = sharedBitmap("cardShadow", this, layoutDirection, (sw * 0.25f).toInt().coerceAtLeast(1), (sh * 0.25f).toInt().coerceAtLeast(1)) {
                    drawRect(
                        Brush.radialGradient(
                            0f to Color.Black.copy(alpha = 0.85f), 1f to Color.Transparent,
                            center = Offset(this.size.width / 2f, this.size.height * (0.73f / 1.6f)), radius = this.size.width * (0.78f / 1.4f),
                        )
                    )
                }
                onDrawBehind {
                    val ff = f.value.coerceIn(0f, 1f)
                    if (ff > 0.01f) {
                        drawImage(
                            img,
                            dstOffset = IntOffset((-size.width * 0.2f).toInt(), (size.height * 0.05f).toInt()),
                            dstSize = IntSize(sw.toInt(), sh.toInt()),
                            alpha = ff,
                            filterQuality = FilterQuality.Low,
                        )
                    }
                }
            }
    ) { Deferred(enterDelay - 60, now = already) {
        Box(Modifier.fillMaxSize().clip(shape).background(Color(0xFF17171C))) {
            RemoteImage(
                urls = shownImages(card, loadImage, 400, 225),
                contentDescription = card.title,
                modifier = Modifier.fillMaxSize(),
                decodeWidth = 400,
                decodeHeight = 225,
            )
            val badge = if (card.isLive) stringResource(R.string.toob_live_badge) else card.duration
            if (badge != null) {
                Text(
                    badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .graphicsLayer { alpha = 1f - f.value.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.ModulateAlpha }
                        .background(if (card.isLive) AppColors.Accent else Color(0xC7000000), RoundedCornerShape(3.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = f.value.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.ModulateAlpha }
                    .baked(key = "cardShade") { drawRect(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f))) }
                    .padding(start = 9.dp, end = 9.dp, bottom = 7.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                Column {
                    Text(shownTitle(card, loadTitle), color = Color.White, fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    val state = if (card.isLive) stringResource(R.string.toob_live) else card.duration
                    Row {
                        if (card.channel.isNotBlank()) Text(
                            card.channel, color = Color(0xFFCCCCCC), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (state != null) Text(if (card.channel.isNotBlank()) " · $state" else state, color = Color(0xFFCCCCCC), fontSize = 10.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
            if (card.progress > 0f) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .graphicsLayer { translationY = -2.5.dp.toPx() * f.value.coerceIn(0f, 1f) }
                        .background(Color(0xFF55555A))
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(card.progress.coerceIn(0f, 1f)).background(AppColors.Accent))
                }
            }
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = f.value.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.ModulateAlpha }.border(2.5.dp, Color.White, shape))
    } }
}

internal const val DetailPlay = 0
internal const val DetailText = 1
internal const val DetailBack = 2
internal const val DetailMenu = 3

internal fun detailButtons(hasText: Boolean, hasMenu: Boolean): List<Int> =
    listOfNotNull(DetailPlay, DetailText.takeIf { hasText }, DetailBack, DetailMenu.takeIf { hasMenu })

@Composable
internal fun DetailScreen(
    card: VideoCard,
    info: VideoDetails?,
    progress: State<Float>,
    btn: Int,
    buttons: List<Int>,
    inRelated: Boolean,
    relCol: Int,
    related: List<VideoCard>,
    expanded: Boolean,
    onDescriptionLong: (Boolean) -> Unit,
    failed: Boolean = false,
) {
    val improved by produceState<VideoCard?>(null, card) { value = card.improved() }
    val shown = improved?.takeIf { it.key == card.key } ?: card.improvedNow()
    val zoom = remember { Animatable(1.04f) }
    LaunchedEffect(Unit) { zoom.animateTo(1f, tween(2200, easing = Smooth)) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value; compositingStrategy = CompositingStrategy.ModulateAlpha }.background(Ink)) {
        LightCrossfade(card.key to shown.backdropUrls.firstOrNull(), animationSpec = tween(700), label = "detailBg") { _ ->
            Box(Modifier.fillMaxSize()) {
                RemoteImage(
                    urls = remember(card.key, shown.backdropUrls.firstOrNull()) { backdropCandidates(shown.backdropUrls) },
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxWidth(0.66f)
                        .fillMaxHeight()
                        .graphicsLayer { scaleX = zoom.value; scaleY = zoom.value },
                    placeholder = Color.Transparent,
                    decodeWidth = 1280,
                    decodeHeight = 720,
                    minWidth = 900,
                )
            }
        }
        HeroScrims()

        LightCrossfade(card.key, animationSpec = tween(350), label = "detailInfo") { _ ->
            val hasDesc = info?.description?.isNotBlank() == true
            Column(Modifier.padding(start = StartX, top = 75.dp).width(500.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.staggerIn(40, 26f)) {
                    val channelName = info?.channel?.ifBlank { null } ?: card.channel
                    Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF2A2A2E)), contentAlignment = Alignment.Center) {
                        val av = info?.channelAvatarUrl
                        if (av != null) RemoteImage(listOf(av), null, Modifier.fillMaxSize(), decodeWidth = 96, decodeHeight = 96)
                        else Text(channelName.take(1).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (channelName.isNotBlank()) Text(channelName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    info?.subscribers?.let {
                        Text(if (channelName.isBlank()) it else "  ·  $it", color = Color(0xFF9A9A9A), fontSize = 11.sp, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(10.dp))
                val title = shownTitle(card)
                val size = titleSize(title.length) - 2
                Text(
                    title, color = Color.White, fontSize = size.sp, lineHeight = size.sp,
                    fontWeight = FontWeight.Black, letterSpacing = (-size * 0.03f).sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.staggerIn(110, 30f),
                )
                Spacer(Modifier.height(10.dp))
                val length = if (card.isLive) stringResource(R.string.toob_live) else card.duration
                val facts = listOfNotNull(length) + metaParts("", info?.views ?: card.meta) + listOfNotNull(info?.published, info?.likes)
                FittedText(facts.filter { it.isNotBlank() }, "  ·  ", Modifier.staggerIn(180, 30f)) { line, fit, onCut ->
                    Text(
                        line, color = Color(0xFFD0D0D0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = fit, onTextLayout = { onCut(it.hasVisualOverflow) },
                    )
                }
                if (hasDesc) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        info!!.description!!.trim().let { if (expanded) it else it.replace(BLANK_LINES, "\n") },
                        color = Color(0xFFC8C8C8), fontSize = 11.5.sp, lineHeight = 16.sp,
                        maxLines = if (expanded) 9 else 3, overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (!expanded) onDescriptionLong(it.hasVisualOverflow) },
                        modifier = Modifier.staggerIn(240, 30f),
                    )
                } else if (info == null && failed) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        loadErrorText(R.string.toob_details_missing), color = AppColors.TextSecondary, fontSize = 11.5.sp, lineHeight = 16.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.staggerIn(0, 16f),
                    )
                } else if (info == null) {
                    Spacer(Modifier.height(8.dp))
                    val pulse = rememberPulseState(900)
                    Box(Modifier.width(300.dp).height(10.dp).graphicsLayer { alpha = 0.2f + 0.3f * pulse.value; compositingStrategy = CompositingStrategy.ModulateAlpha }.background(Color.White, RoundedCornerShape(5.dp)))
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true).staggerIn(320, 30f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (button in buttons) key(button) {
                        val label = when (button) {
                            DetailPlay -> R.string.toob_play
                            DetailText -> if (expanded) R.string.toob_less else R.string.toob_more_text
                            DetailMenu -> R.string.toob_detail_more
                            else -> R.string.toob_back
                        }
                        DetailButton(stringResource(label), btn == button && !inRelated, primary = button == DetailPlay, icon = button == DetailPlay)
                    }
                }
            }
        }

        if (related.isNotEmpty() && !expanded) {
            Box(Modifier.align(Alignment.BottomStart)) { Deferred(300) { RelatedStrip(related, inRelated, relCol, Modifier) } }
        }
    }
}

@Composable
private fun DetailButton(label: String, focused: Boolean, primary: Boolean, icon: Boolean) {
    val s by animateFloatAsState(if (focused) 1.07f else 1f, spring(0.6f, Spring.StiffnessMedium), label = "btnScale")
    val bg by animateColorAsState(
        if (focused) Color.White else if (primary) Color(0x47FFFFFF) else Color(0x2EFFFFFF), tween(300), label = "btnBg",
    )
    val fg = if (focused) Color.Black else Color.White
    Row(
        Modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .background(bg, RoundedCornerShape(5.dp))
            .then(if (focused) Modifier.border(3.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(5.dp)) else Modifier)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon) {
            Icon(Icons.Filled.PlayArrow, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun RelatedStrip(items: List<VideoCard>, active: Boolean, col: Int, modifier: Modifier) {
    val animC by animateFloatAsState(col.toFloat(), tween(600, easing = Smooth), label = "relC")
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(50); enter.animateTo(1f, tween(800, easing = Smooth)) }
    Column(
        modifier
            .padding(bottom = 18.dp)
            .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 40.dp.toPx(); compositingStrategy = CompositingStrategy.ModulateAlpha }
    ) {
        Text(stringResource(R.string.toob_related), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = StartX, bottom = 6.dp))
        val w = 140.dp
        val g = 8.dp
        val start = max(0, col - 2)
        val end = min(items.lastIndex, col + 8)
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .height(94.dp)
                .graphicsLayer { translationX = StartX.toPx() + start * (w + g).toPx() - animC * (w + g).toPx() },
            horizontalArrangement = Arrangement.spacedBy(g),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (j in start..end) {
                key(items[j].key) {
                    val f by animateFloatAsState(if (active && j == col) 1f else 0f, tween(400, easing = Smooth), label = "relF")
                    Box(
                        Modifier
                            .width(w + 14.dp * f)
                            .height(79.dp + 8.dp * f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF1B1B1D))
                    ) {
                        RemoteImage(shownImages(items[j], true, 320, 180), items[j].title, Modifier.fillMaxSize(), decodeWidth = 320, decodeHeight = 180)
                        items[j].duration?.let {
                            Text(
                                it, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color(0xC7000000), RoundedCornerShape(3.dp)).padding(horizontal = 3.dp),
                            )
                        }
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = f; compositingStrategy = CompositingStrategy.ModulateAlpha }.border(2.dp, Color.White, RoundedCornerShape(5.dp)))
                    }
                }
            }
        }
    }
}
