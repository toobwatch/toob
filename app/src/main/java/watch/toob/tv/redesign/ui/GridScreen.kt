@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import android.os.SystemClock
import watch.toob.tv.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import watch.toob.common.prefs.MainUIData
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.VideoCard
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

private val GGap = 14.dp
private val GWidth get() = 906.dp - StartX

private const val RowStepMs = 85L
private const val OpeningMs = 900L
private const val OpeningRows = 4
private const val AmbientDelayMs = 150L
private const val LoadAheadRows = 6
private const val FrameMs = 16

private class GridShape(val cols: Int) {
    val width = (GWidth - GGap * (cols - 1)) / cols
    val image = width * 9 / 16
    val pitch = image + 56.dp
    val focusGrow = 0.1f * (158.dp / width)
}

@Composable
private fun rememberGridShape(): GridShape {
    val context = LocalContext.current
    val focused = LocalWindowInfo.current.isWindowFocused
    val cols = remember(focused) { MainUIData.instance(context).videoGridColumns }
    return remember(cols, StartX) { GridShape(cols) }
}

@Composable
internal fun GridScreen(
    title: String?,
    subtitle: String?,
    items: List<VideoCard>,
    active: Boolean,
    bar: BarControl,
    topInset: Dp,
    kicker: String? = null,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    onBack: (() -> Boolean)? = null,
    onNearEnd: (() -> Unit)? = null,
    growing: Boolean = false,
) {
    val shape = rememberGridShape()
    val cols = shape.cols
    var sel by remember { mutableIntStateOf(0) }
    val fullRows = items.size / cols * cols
    val hideRest = growing && fullRows < items.size && sel < fullRows
    val cards = remember(items, hideRest, fullRows) { if (hideRest) items.take(fullRows) else items }
    val shown = remember { arrayOf(cards) }
    if (shown[0] !== cards) {
        sel = followCard(shown[0], cards, sel).let { if (it <= cards.lastIndex) it else 0 }
        shown[0] = cards
    }
    val seen = remember { HashSet<String>() }
    val opening = remember { booleanArrayOf(true) }
    val lastStep = remember { longArrayOf(0L) }
    val selRow = sel.coerceIn(0, cards.lastIndex) / cols
    val rowCount = (cards.size + cols - 1) / cols
    val animRow = animateFloatAsState(selRow.toFloat(), tween(650, easing = Smooth), label = "gridRow")

    val context = LocalContext.current
    LaunchedEffect(sel) {
        bar.ambientSoft = false
        delay(AmbientDelayMs)
        ambientColor(context, cards.getOrNull(sel)?.thumbnailUrl)?.let { bar.ambient = it }
    }
    LaunchedEffect(Unit) {
        delay(OpeningMs)
        opening[0] = false
    }

    LaunchedEffect(sel, items) { if (onNearEnd != null && sel >= items.size - cols * LoadAheadRows) onNearEnd() }

    val keys = LocalKeyHost.current
    fun step(to: Int) {
        val now = SystemClock.uptimeMillis()
        if (keys.repeating && now - lastStep[0] < RowStepMs) return
        lastStep[0] = now
        opening[0] = false
        sel = to
    }

    val openInfo = LocalOpenInfo.current
    val speak = { cards.getOrNull(sel.coerceIn(0, max(0, cards.lastIndex)))?.speech(context) }
    RegisterKeys(active, onBack, ok = { OkMode.Menu }, speak = speak) { k ->
        val last = cards.lastIndex
        val s = sel.coerceIn(0, last)
        when {
            k == Key.DirectionLeft -> if (s % cols > 0) sel = s - 1
            k == Key.DirectionRight -> if (s % cols < cols - 1 && s < last) sel = s + 1
            k == Key.DirectionUp -> if (s >= cols) step(s - cols) else onUp()
            k == Key.DirectionDown -> if (s + cols <= last) step(s + cols) else if (s / cols < last / cols) step(last)
            k.isEnter() -> onOpen(cards[s])
            k.isMenu() -> openInfo(cards[s])
            else -> return@RegisterKeys false
        }
        true
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(top = topInset - 12.dp).clipToBounds()) {
            for (rIdx in rowsInView(animRow, selRow, rowCount - 1, ahead = 3)) {
                key(rIdx) {
                    Row(
                        Modifier
                            .padding(start = StartX, top = 12.dp)
                            .graphicsLayer {
                                val d = rIdx - animRow.value
                                translationY = d * shape.pitch.toPx()
                                alpha = if (d < 0f) (1f + d * 1.3f).coerceIn(0f, 1f) else 1f
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            },
                        horizontalArrangement = Arrangement.spacedBy(GGap),
                    ) {
                        for (i in rIdx * cols until min(cards.size, (rIdx + 1) * cols)) {
                            key(cards[i].key) { GridCell(cards[i], shape, active && i == sel, rIdx in selRow..selRow + 2, seen, opening[0], i % cols, rIdx) }
                        }
                    }
                }
            }
        }
        if (title != null) {
            Column(Modifier.padding(start = StartX, top = 75.dp)) {
                if (kicker != null) Text(kicker.uppercase(), color = AppColors.Accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.3.sp, modifier = Modifier.staggerIn(0))
                Text(title, color = Color.White, fontSize = 39.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.7).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp).staggerIn(60))
                if (subtitle != null) Text(subtitle, color = Color(0x99FFFFFF), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp).staggerIn(130))
            }
        }
    }
}

@Composable
private fun GridCell(card: VideoCard, shape: GridShape, focused: Boolean, loadTitle: Boolean, seen: HashSet<String>, opening: Boolean, column: Int, row: Int) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(350, easing = Smooth), label = "cellFocus")
    val known = remember { card.videoId in seen }
    val skip = remember { known || !opening }
    val enterDelay = remember { if (opening) (column + min(row, OpeningRows) * 2) * 45 else 0 }
    LaunchedEffect(Unit) { seen.add(card.videoId) }
    Column(
        Modifier
            .width(shape.width)
            .staggerIn(enterDelay, dy = 26f, durationMs = 560, skip = skip)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer { val s = 1f + shape.focusGrow * f.value; scaleX = s; scaleY = s; translationY = -3.dp.toPx() * f.value }
    ) { Deferred(if (skip) column * FrameMs else enterDelay - 40, now = known) {
        val stacked = card.kind == CardKind.PLAYLIST
        if (stacked) StackEdges()
        Box(
            Modifier.fillMaxWidth().height(if (stacked) shape.image - StackHeight else shape.image).clip(RoundedCornerShape(5.dp)).background(Color(0xFF1B1B1D))
        ) {
            val wide = shape.cols < 5
            val decodeWidth = if (wide) 640 else 400
            val decodeHeight = if (wide) 360 else 225
            if (card.kind == CardKind.CHANNEL) ChannelFace(card, shape.image * 0.74f)
            else RemoteImage(shownImages(card, loadTitle, decodeWidth, decodeHeight), card.title, Modifier.fillMaxSize(), decodeWidth = decodeWidth, decodeHeight = decodeHeight)
            val badge = if (card.isLive) stringResource(R.string.toob_live_badge) else card.duration
            if (badge != null) {
                Text(
                    badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd).padding(4.dp)
                        .background(if (card.isLive) AppColors.Accent else Color(0xC7000000), RoundedCornerShape(3.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
            if (card.progress > 0f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(card.progress.coerceIn(0f, 1f)).background(AppColors.Accent))
                }
            }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = f.value; compositingStrategy = CompositingStrategy.ModulateAlpha }.border(2.dp, Color.White, RoundedCornerShape(5.dp)))
        }
        Spacer(Modifier.height(4.dp))
        Text(shownTitle(card, loadTitle), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        FittedText(metaParts(card.channel, card.meta), " · ") { line, fit, onCut ->
            Text(
                line, color = AppColors.TextTertiary, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = fit, onTextLayout = { onCut(it.hasVisualOverflow) },
            )
        }
    } }
}

private val StackHeight = 7.dp

@Composable
internal fun StackEdges() {
    val edge = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
    Column(Modifier.fillMaxWidth().height(StackHeight), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Box(Modifier.fillMaxWidth(0.84f).height(2.5.dp).background(Color.White.copy(alpha = 0.22f), edge))
        Box(Modifier.fillMaxWidth(0.92f).height(2.5.dp).background(Color.White.copy(alpha = 0.42f), edge))
    }
}

@Composable
private fun ChannelFace(card: VideoCard, size: Dp) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0xFF2C2C30), 1f to Color(0xFF161618))), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF2A1114)), contentAlignment = Alignment.Center) {
            Text(card.title.trim().take(1).uppercase(), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
            RemoteImage(listOf(card.thumbnailUrl), card.title, Modifier.fillMaxSize(), placeholder = Color.Transparent, decodeWidth = 288, decodeHeight = 288)
        }
    }
}
