@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import android.app.Activity
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import watch.toob.common.app.models.local.LocalNotices
import watch.toob.tv.R
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.VideoCard

internal const val ContinueKey = "toob_continue"
internal const val FavoritesKey = "toob_favorites"
internal const val ChannelsKey = "toob_channels"
internal const val OwnShortsKey = "toob_own_shorts"
internal const val FindKey = "toob_find_channels"
internal const val RetryKey = "toob_retry"

internal fun isHomeRow(key: String?) = key == ContinueKey || key == FavoritesKey

internal fun isOwnRow(key: String) = key == FavoritesKey || key == ChannelsKey

internal object OwnIcons {
    val lock by lazy { lineIcon("M7 10.5h10a1.8 1.8 0 0 1 1.8 1.8v6.400a1.800 1.800 0 0 1 -1.800 1.800H7a1.800 1.800 0 0 1 -1.800 -1.800v-6.400a1.800 1.800 0 0 1 1.800 -1.800zM8.300 10.500V7.500a3.700 3.700 0 0 1 7.400 0v3", 0f, 2f) }
    val pin by lazy { lineIcon("M9 3.500h6l-1 6 3.500 3.500H6.500l3.500 -3.500zM12 13v7.500", 0f, 2f) }
    val unpin by lazy { lineIcon("M9 3.500h6l-1 6 3.500 3.500H6.500l3.500 -3.500zM12 13v7.500M4 4l16 16", 0f, 2f) }
    val list by lazy { lineIcon("M4 6h15M4 11h11M4 16h7M15 14.200v6l5 -3z", 0f, 2f) }
    val subs by lazy { lineIcon("M6 3.600h12M4.200 7.200h15.600M5.500 10.800h13a2.300 2.300 0 0 1 2.300 2.300v5a2.300 2.300 0 0 1 -2.300 2.300h-13a2.300 2.300 0 0 1 -2.300 -2.300v-5a2.300 2.300 0 0 1 2.300 -2.300zM10.500 13.400v4.400l3.700 -2.200z", 0f, 1.8f) }
    val plus by lazy { lineIcon("M12 5v14M5 12h14", 0f, 1.8f) }
    val check by lazy { lineIcon("M5 12.500l4.500 4.500L19 7.500", 0f, 2.4f) }
    val clock by lazy { lineIcon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 7v5l3.200 2", 0f, 1.8f) }
    val block by lazy { lineIcon("M3.500 12a8.500 8.500 0 1 0 17 0a8.500 8.500 0 1 0 -17 0M6 6l12 12", 0f, 2.200f) }
    val info by lazy { lineIcon("M12 11v6.500M12 6.800v.1", 0f, 2.6f) }
    val trash by lazy { lineIcon("M4.500 7h15M9.500 7V4.500h5V7M6.500 7l.9 12.500h9.200L17.500 7M10.300 11v5M13.700 11v5", 0f, 2f) }
}

internal enum class RowTag(val icon: ImageVector, val text: Int) {
    Local(OwnIcons.lock, R.string.toob_own_stays_tv),
    Pinned(OwnIcons.pin, R.string.toob_fav_hold_tv),
}

internal fun tagOf(rowKey: String, local: Boolean): RowTag? = when (rowKey) {
    FavoritesKey -> RowTag.Pinned
    ChannelsKey, ContinueKey -> RowTag.Local.takeIf { local }
    else -> null
}

@Composable
internal fun HeadingTag(tag: RowTag, shown: Boolean) {
    val p = animateFloatAsState(if (shown) 1f else 0f, tween(300), label = "headingTag")
    Row(
        Modifier
            .padding(start = 10.dp)
            .graphicsLayer {
                alpha = p.value
                translationX = (p.value - 1f) * 5.dp.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .height(19.dp * textRoom())
            .background(Color.White.copy(alpha = 0.09f), CircleShape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tag.icon, null, tint = Color(0xFFC9C9C9), modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(tag.text), color = Color(0xFFC9C9C9), fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

private val FaceSize = Regex("""=s\d+(?=-|$)""")

internal fun faceUrls(url: String?): List<String> {
    if (url.isNullOrBlank()) return emptyList()
    val sharp = url.replace(FaceSize, "=s288")
    return if (sharp == url) listOf(url) else listOf(sharp, url)
}

internal fun secondsLeft(card: VideoCard): Float? {
    if (card.progress <= 0f) return null
    val parts = card.duration?.split(":")?.map { it.trim().toIntOrNull() ?: return null } ?: return null
    if (parts.size !in 2..3) return null
    val seconds = parts.fold(0) { sum, part -> sum * 60 + part }
    return seconds * (1f - card.progress.coerceIn(0f, 1f))
}

internal fun minutesLeft(card: VideoCard): Int? = secondsLeft(card)?.let { ceil(it / 60f).toInt().coerceAtLeast(1) }

@Composable
internal fun videoCount(card: VideoCard): String? {
    val shown = card.duration ?: return null
    val count = shown.filter(Char::isDigit).toIntOrNull() ?: return null
    return pluralStringResource(R.plurals.toob_n_videos, count, count)
}

@Composable
private fun rememberKept(load: Boolean): Boolean {
    val kept = remember { booleanArrayOf(false) }
    if (load) kept[0] = true
    return kept[0]
}

@Composable
private fun OwnFace(card: VideoCard, size: Dp, fresh: Boolean, load: Boolean) {
    if (card.key == FindKey) {
        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.08f), CircleShape).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(OwnIcons.plus, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(size * 0.34f))
        }
        return
    }
    var loaded by remember(card.thumbnailUrl, load) { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.clip(CircleShape).background(Color(0xFF2A1114)),
        contentAlignment = Alignment.Center,
    ) {
        if (!loaded) Text(card.title.trim().take(1).uppercase(), color = Color.White, fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Black)
        if (load) RemoteImage(
            remember(card.thumbnailUrl) { faceUrls(card.thumbnailUrl) }, card.title, Modifier.fillMaxSize(),
            placeholder = Color.Transparent, decodeWidth = 288, decodeHeight = 288, onLoaded = { loaded = true },
        )
    }
    if (fresh) Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = size * 0.09f, bottom = size * 0.05f)
                .size(15.dp)
                .background(Color(0xFF0B0B0D), CircleShape)
                .padding(2.5.dp)
                .background(AppColors.Accent, CircleShape)
        )
    }
}

@Composable
private fun BoxScope.CountBadge(card: VideoCard) {
    val count = card.duration ?: return
    Row(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(5.dp)
            .background(Color(0xB3000000), RoundedCornerShape(3.5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(OwnIcons.list, null, tint = Color.White, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(4.dp))
        Text(count, color = Color.White, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private val Glide = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val Pop = CubicBezierEasing(0.3f, 1.45f, 0.5f, 1f)

@Composable
internal fun LargeOwnCard(card: VideoCard, width: Dp, height: Dp, focused: Boolean, shown: Boolean, labelled: Boolean, load: Boolean, fresh: Boolean, kindShown: Boolean, enterDelay: Int, seen: HashSet<String>, seenKey: String) {
    val visible = animateFloatAsState(if (shown) 1f else 0f, tween(350), label = "ownShown")
    val label = animateFloatAsState(if (labelled) 1f else 0f, tween(350), label = "ownLabel")
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(450, easing = Pop), label = "ownFocus")
    val ring = animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "ownRing")
    val already = remember { seenKey in seen }
    val enter = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!already) {
            seen.add(seenKey)
            delay(enterDelay.toLong())
            enter.animateTo(1f, tween(700, easing = Glide))
        }
    }
    val round = card.kind == CardKind.CHANNEL
    val kept = rememberKept(load)
    val grow = if (round) 0.08f else 0.06f
    Column(
        Modifier
            .width(width)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                alpha = enter.value * visible.value
                translationY = (1f - enter.value) * 20.dp.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
        horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(
            Modifier
                .size(width, height)
                .graphicsLayer {
                    val scale = 1f + grow * f.value
                    scaleX = scale; scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
        ) {
            if (!round) Box(
                Modifier
                    .offset(y = (-4.5).dp)
                    .padding(horizontal = 9.dp)
                    .fillMaxWidth()
                    .height(9.dp)
                    .graphicsLayer { alpha = 1f - ring.value; compositingStrategy = CompositingStrategy.ModulateAlpha }
                    .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
            )
            Box(Modifier.fillMaxSize().focusShadow(round) { ring.value }.focusRing(round) { ring.value }) {
                if (round) OwnFace(card, height, fresh, kept)
                else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)).background(Color(0xFF1A1A1A))) {
                    if (kept) RemoteImage(remember(card.thumbnailUrl) { listOf(card.thumbnailUrl) }, card.title, Modifier.fillMaxSize(), decodeWidth = 480, decodeHeight = 270)
                    CountBadge(card)
                }
            }
        }
        Column(
            Modifier
                .padding(top = 7.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = height.toPx() * grow * f.value
                    alpha = label.value
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
            horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Text(
                card.title, color = if (focused) Color.White else Color(0xFFE8E8E8), fontFamily = TightInter, fontSize = 13.5.sp, lineHeight = 15.5.sp, fontWeight = FontWeight(650), letterSpacing = 0.sp,
                maxLines = labelLines(card), overflow = TextOverflow.Ellipsis, textAlign = if (round) TextAlign.Center else TextAlign.Start, modifier = Modifier.labelRoom(card, width),
            )
            if (kindShown) Text(
                if (round) stringResource(R.string.toob_channel) else listOfNotNull(stringResource(R.string.toob_playlist), videoCount(card)).joinToString(" · "),
                color = if (focused) Color(0xFFD0D0D0) else AppColors.TextSecondary, fontFamily = TightInter, fontSize = 12.sp, lineHeight = 14.sp, letterSpacing = 0.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CinemaOwnCard(card: VideoCard, width: Dp, height: Dp, focused: Boolean, load: Boolean, fresh: Boolean, enterDelay: Int, seen: HashSet<String>, entranceEligible: Boolean) {
    val f = animateFloatAsState(if (focused) 1f else 0f, spring(0.62f, 380f), label = "ownFocus")
    val already = remember { !entranceEligible || card.key in seen }
    val enter = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!already) {
            seen.add(card.key)
            delay(enterDelay.toLong())
            enter.animateTo(1f, tween(650, easing = Smooth))
        }
    }
    val round = card.kind == CardKind.CHANNEL
    val kept = rememberKept(load)
    val grow = if (round) 0.14f else 0.2f
    Column(
        Modifier
            .width(width)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                alpha = (enter.value * (0.78f + 0.22f * f.value.coerceIn(0f, 1f))).coerceIn(0f, 1f)
                translationY = (1f - enter.value) * 35.dp.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(width, height)
                .graphicsLayer {
                    val scale = 1f + grow * f.value
                    scaleX = scale; scaleY = scale
                    translationY = -8.dp.toPx() * f.value
                }
                .focusShadow(round) { f.value }
        ) {
            if (round) Box(Modifier.fillMaxSize().focusRing(true) { f.value }) { OwnFace(card, height, fresh, kept) }
            else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)).background(Color(0xFF17171C))) {
                if (kept) RemoteImage(remember(card.thumbnailUrl) { listOf(card.thumbnailUrl) }, card.title, Modifier.fillMaxSize(), decodeWidth = 400, decodeHeight = 225)
                CountBadge(card)
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = f.value.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.ModulateAlpha }.border(2.5.dp, Color.White, RoundedCornerShape(7.dp)))
            }
        }
        Text(
            card.title, color = Color.White, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = labelLines(card), overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.labelRoom(card, width).padding(top = 6.dp).graphicsLayer { translationY = 3.dp.toPx() * f.value },
        )
    }
}

private fun labelLines(card: VideoCard) = if (card.key == FindKey) 2 else 1

private fun Modifier.labelRoom(card: VideoCard, width: Dp): Modifier = if (card.key == FindKey) requiredWidth(width + 36.dp) else this

internal fun retryCard(title: String, text: String?, button: String) =
    VideoCard(RetryKey, RetryKey, title, button, text, null, emptyList(), null, 0f, isLive = false, browseId = RetryKey, kind = CardKind.CHANNEL)

@Composable
internal fun RetryTile(card: VideoCard, focused: Boolean) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(220), label = "retryFocus")
    val text = card.meta
    if (text == null) {
        val pulse = rememberPulseState(900)
        Box(
            Modifier
                .size(RetryWidth, RetryHeight)
                .focusRing { f.value }
                .drawBehind { drawRoundRect(Color.White.copy(alpha = 0.05f + 0.06f * pulse.value), cornerRadius = CornerRadius(7.dp.toPx())) }
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart,
        ) { Text(card.title, color = Color(0xFFD0D0D0), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        return
    }
    Row(
        Modifier
            .size(RetryWidth, RetryHeight)
            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(7.dp))
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(card.title, color = Color.White, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text, color = AppColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
        Spacer(Modifier.width(16.dp))
        Box(
            Modifier
                .graphicsLayer { val s = 1f + 0.06f * f.value; scaleX = s; scaleY = s }
                .drawBehind { drawRoundRect(lerp(Color.White.copy(alpha = 0.18f), Color.White, f.value), cornerRadius = CornerRadius(size.height / 2f)) }
                .padding(horizontal = 20.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) { Text(card.channel, color = if (focused) Color.Black else Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

private val RetryWidth = 540.dp
private val RetryHeight = 89.dp

private const val NoticeTimeMs = 3_200L
private const val LongNoticeTimeMs = 5_500L
private const val NoticeLeastMs = 500L
private const val NoticeSettleMs = 60L

private object NoticeBoard {
    class Entry(val notice: LocalNotices.Notice) {
        val until = SystemClock.elapsedRealtime() + if (notice.isLong) LongNoticeTimeMs else NoticeTimeMs
    }

    var entry by mutableStateOf<Entry?>(null)

    fun take(notice: LocalNotices.Notice) {
        if (entry?.notice !== notice) entry = Entry(notice)
    }
}

@Composable
internal fun BoxScope.NoticeOverlay(high: Boolean = false) {
    var notice by remember { mutableStateOf<LocalNotices.Notice?>(null) }
    val fade = remember { Animatable(0f) }
    val move = remember { Animatable(0f) }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            LocalNotices.notices.collect { NoticeBoard.take(it) }
        }
    }
    val focused = LocalWindowInfo.current.isWindowFocused
    val entry = NoticeBoard.entry
    LaunchedEffect(entry, focused) {
        notice = null
        if (entry == null || !focused) return@LaunchedEffect
        delay(NoticeSettleMs)
        val left = entry.until - SystemClock.elapsedRealtime()
        if (left < NoticeLeastMs || (context as? Activity)?.isFinishing == true) return@LaunchedEffect
        fade.snapTo(0f)
        move.snapTo(0f)
        notice = entry.notice
        launch { move.animateTo(1f, tween(450, easing = Glide)) }
        fade.animateTo(1f, tween(250))
        delay(left)
        fade.animateTo(0f, tween(250))
        notice = null
        if (NoticeBoard.entry === entry) NoticeBoard.entry = null
    }
    val shown = notice ?: return
    Row(
        Modifier
            .align(if (high) Alignment.TopCenter else Alignment.BottomCenter)
            .padding(horizontal = 60.dp, vertical = 30.dp)
            .graphicsLayer {
                alpha = fade.value
                translationY = (1f - move.value) * (if (high) -16.dp else 16.dp).toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .widthIn(max = 700.dp)
            .heightIn(min = 40.dp)
            .background(Color(0xFF242328), RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(start = 13.dp, end = 18.dp, top = 9.dp, bottom = 9.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp).background(AppColors.Accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(noticeIcon(shown.kind), null, tint = Color.White, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.width(9.dp))
        Text(shown.text, color = Color.White, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

internal fun noticeIcon(kind: LocalNotices.Kind): ImageVector = when (kind) {
    LocalNotices.Kind.PINNED -> OwnIcons.pin
    LocalNotices.Kind.UNPINNED -> OwnIcons.unpin
    LocalNotices.Kind.DONE -> OwnIcons.check
    LocalNotices.Kind.REMOVED -> OwnIcons.trash
    LocalNotices.Kind.BELL -> BellIcons.on
    LocalNotices.Kind.BELL_OFF -> BellIcons.off
    LocalNotices.Kind.INFO -> OwnIcons.info
}
