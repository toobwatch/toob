@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.tv.R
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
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
internal val BaseY = 313.dp
internal val Ink = Color(0xFF07070A)

private val BLANK_LINES = Regex("""\n\s*\n+""")

internal fun titleSize(len: Int) = when {
    len < 20 -> 50
    len < 32 -> 43
    else -> 36
}

@Composable
internal fun HeroBackdrop(card: VideoCard) {
    LightCrossfade(targetState = card.key, animationSpec = tween(900), label = "heroBg") { _ ->
        var wide by remember { mutableStateOf(false) }
        val zoom = remember { Animatable(1f) }
        LaunchedEffect(wide) { if (wide) zoom.animateTo(1.045f, tween(26000, easing = LinearEasing)) }
        val urls = remember(card.key) { backdropCandidates(card.backdropUrls) }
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

@Composable
internal fun HeroInfo(card: VideoCard, kicker: String, topPad: Dp = 82.dp) {
    Column(Modifier.padding(start = StartX, top = topPad).width(500.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.staggerIn(30, 24f)) {
            if (card.isLive) {
                Text(
                    stringResource(R.string.toob_live).uppercase(), color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                    modifier = Modifier.background(AppColors.Accent, RoundedCornerShape(3.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                kicker.uppercase(), color = Color(0xD9FFFFFF), fontSize = 11.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))
        val size = titleSize(card.title.length)
        Text(
            card.title,
            color = Color.White,
            fontSize = size.sp,
            lineHeight = (size * 0.98f).sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-size * 0.045f).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.staggerIn(90, 30f),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            listOfNotNull(card.channel.ifBlank { null }, if (card.isLive) stringResource(R.string.toob_live) else card.duration, card.meta).joinToString("  ·  "),
            color = Color(0xD1FFFFFF), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.staggerIn(160, 30f),
        )
        Spacer(Modifier.height(17.dp))
        Row(Modifier.staggerIn(240, 30f), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White)
                    .padding(horizontal = 19.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
                Text(stringResource(R.string.toob_watch), color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Box(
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
                    Text(stringResource(R.string.toob_more_info_btn), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun RowView(row: FeedRow, index: Int, animR: State<Float>, col: Int, active: Boolean, seen: HashSet<String>) {
    val animC by animateFloatAsState(col.toFloat(), tween(800, easing = Smooth), label = "animC")
    val start = max(0, col - 3)
    val end = min(row.items.lastIndex, col + 8)
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val d = index - animR.value
                translationY = BaseY.toPx() + d * RowH.toPx()
                alpha = if (d < 0f) (1f + d * 1.3f).coerceIn(0f, 1f) else if (d > 2f) 0f else 1f
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
    ) {
        Text(
            row.title,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = StartX, bottom = 29.dp, end = StartX)
                .graphicsLayer { alpha = 0.6f + 0.4f * (1f - min(1f, abs(index - animR.value))); compositingStrategy = CompositingStrategy.ModulateAlpha },
        )
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .height(CardH)
                .graphicsLayer {
                    val step = (CardW + Gap).toPx()
                    translationX = StartX.toPx() + start * step - animC * step
                },
            horizontalArrangement = Arrangement.spacedBy(Gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (j in start..end) {
                val card = row.items[j]
                key(card.key) {
                    CinemaCard(card, focused = active && j == col, enterDelay = 350 + index * 120 + j * 50, seen = seen, entranceEligible = j < 8 && index < 3)
                }
            }
        }
    }
}

@Composable
private fun CinemaCard(card: VideoCard, focused: Boolean, enterDelay: Int, seen: HashSet<String>, entranceEligible: Boolean) {
    val f = animateFloatAsState(if (focused) 1f else 0f, spring(0.62f, 380f), label = "cardFocus")
    val already = !entranceEligible || seen.contains(card.key)
    val enter = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!already) {
            seen.add(card.key)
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
                urls = listOf(card.thumbnailUrl),
                contentDescription = card.title,
                modifier = Modifier.fillMaxSize(),
                decodeWidth = 400,
                decodeHeight = 225,
            )
            val badge = if (card.isLive) stringResource(R.string.toob_live_badge) else card.duration
            if (badge != null) {
                Text(
                    badge, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .graphicsLayer { alpha = 1f - f.value.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.ModulateAlpha }
                        .background(if (card.isLive) AppColors.Accent else Color(0xC7000000), RoundedCornerShape(3.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
            if (card.progress > 0f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.5.dp).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(card.progress.coerceIn(0f, 1f)).background(AppColors.Accent))
                }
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
                    Text(card.title, color = Color.White, fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        listOfNotNull(card.channel.ifBlank { null }, if (card.isLive) stringResource(R.string.toob_live) else card.duration).joinToString(" · "),
                        color = Color(0xFFCCCCCC), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = f.value.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.ModulateAlpha }.border(2.5.dp, Color.White, shape))
    } }
}

@Composable
internal fun DetailScreen(
    card: VideoCard,
    info: VideoDetails?,
    progress: State<Float>,
    btn: Int,
    inRelated: Boolean,
    relCol: Int,
    related: List<VideoCard>,
    expanded: Boolean,
    canExpand: Boolean,
    onDescriptionLong: (Boolean) -> Unit,
) {
    val zoom = remember { Animatable(1.04f) }
    LaunchedEffect(Unit) { zoom.animateTo(1f, tween(2200, easing = Smooth)) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value; compositingStrategy = CompositingStrategy.ModulateAlpha }.background(Ink)) {
        LightCrossfade(card.key, animationSpec = tween(700), label = "detailBg") { _ ->
            Box(Modifier.fillMaxSize()) {
                RemoteImage(
                    urls = remember(card.key) { backdropCandidates(card.backdropUrls) },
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
            val hasMore = hasDesc && (canExpand || expanded)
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
                val size = titleSize(card.title.length) - 2
                Text(
                    card.title, color = Color.White, fontSize = size.sp, lineHeight = size.sp,
                    fontWeight = FontWeight.Black, letterSpacing = (-size * 0.03f).sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.staggerIn(110, 30f),
                )
                Spacer(Modifier.height(10.dp))
                val metaParts = listOfNotNull(
                    info?.views ?: card.meta, info?.likes, info?.published, if (card.isLive) stringResource(R.string.toob_live) else card.duration,
                ).filter { it.isNotBlank() }
                Text(
                    metaParts.joinToString("  ·  "), color = Color(0xFFD0D0D0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.staggerIn(180, 30f),
                )
                if (hasDesc) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        info!!.description!!.trim().let { if (expanded) it else it.replace(BLANK_LINES, "\n") },
                        color = Color(0xFFC8C8C8), fontSize = 11.5.sp, lineHeight = 16.sp,
                        maxLines = if (expanded) 9 else 3, overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (!expanded) onDescriptionLong(it.hasVisualOverflow) },
                        modifier = Modifier.staggerIn(240, 30f),
                    )
                } else if (info == null) {
                    Spacer(Modifier.height(8.dp))
                    val pulse = rememberPulseState(900)
                    Box(Modifier.width(300.dp).height(10.dp).graphicsLayer { alpha = 0.2f + 0.3f * pulse.value; compositingStrategy = CompositingStrategy.ModulateAlpha }.background(Color.White, RoundedCornerShape(5.dp)))
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.staggerIn(320, 30f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailButton(stringResource(R.string.toob_play), btn == 0 && !inRelated, primary = true, icon = true)
                    if (hasMore) DetailButton(stringResource(if (expanded) R.string.toob_less else R.string.toob_more_text), btn == 1 && !inRelated, primary = false, icon = false)
                    DetailButton(stringResource(R.string.toob_back), btn == (if (hasMore) 2 else 1) && !inRelated, primary = false, icon = false)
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
        if (focused || primary) Color.White else Color(0x2EFFFFFF), tween(300), label = "btnBg",
    )
    val fg = if (focused || primary) Color.Black else Color.White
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
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
                        RemoteImage(listOf(items[j].thumbnailUrl), items[j].title, Modifier.fillMaxSize(), decodeWidth = 320, decodeHeight = 180)
                        items[j].duration?.let {
                            Text(
                                it, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold,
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
