@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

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
import androidx.compose.foundation.layout.width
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
import watch.toob.tv.redesign.data.VideoCard
import kotlin.math.max
import kotlin.math.min

private val GGap = 14.dp
private val GWidth get() = 906.dp - StartX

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
) {
    val shape = rememberGridShape()
    val cols = shape.cols
    var sel by remember { mutableIntStateOf(0) }
    val seen = remember { HashSet<String>() }
    val selRow = sel.coerceIn(0, items.lastIndex) / cols
    val rowCount = (items.size + cols - 1) / cols
    val animRow = animateFloatAsState(selRow.toFloat(), tween(650, easing = Smooth), label = "gridRow")

    val context = LocalContext.current
    LaunchedEffect(sel) {
        bar.ambientSoft = false
        ambientColor(context, items.getOrNull(sel)?.thumbnailUrl)?.let { bar.ambient = it }
    }

    LaunchedEffect(sel, items.size) { if (onNearEnd != null && sel >= items.size - cols * 2) onNearEnd() }

    val openInfo = LocalOpenInfo.current
    RegisterKeys(active, onBack) { k ->
        val last = items.lastIndex
        val s = sel.coerceIn(0, last)
        when {
            k == Key.DirectionLeft -> if (s % cols > 0) sel = s - 1
            k == Key.DirectionRight -> if (s % cols < cols - 1 && s < last) sel = s + 1
            k == Key.DirectionUp -> if (s >= cols) sel = s - cols else onUp()
            k == Key.DirectionDown -> if (s + cols <= last) sel = s + cols else if (s / cols < last / cols) sel = last
            k.isEnter() -> onOpen(items[s])
            k.isMenu() -> openInfo(items[s])
            else -> return@RegisterKeys false
        }
        true
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(top = topInset - 12.dp).clipToBounds()) {
            for (rIdx in max(0, selRow - 1)..min(rowCount - 1, selRow + 3)) {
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
                        for (i in rIdx * cols until min(items.size, (rIdx + 1) * cols)) {
                            key(items[i].key) { GridCell(items[i], shape, active && i == sel, seen, i % cols + rIdx * 2) }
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
private fun GridCell(card: VideoCard, shape: GridShape, focused: Boolean, seen: HashSet<String>, order: Int) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(350, easing = Smooth), label = "cellFocus")
    val skip = remember { card.key in seen }
    LaunchedEffect(Unit) { seen.add(card.key) }
    Column(
        Modifier
            .width(shape.width)
            .staggerIn(order * 45, dy = 26f, durationMs = 560, skip = skip)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer { val s = 1f + shape.focusGrow * f.value; scaleX = s; scaleY = s; translationY = -3.dp.toPx() * f.value }
    ) { Deferred(order * 45 - 40, now = skip) {
        Box(
            Modifier.fillMaxWidth().height(shape.image).clip(RoundedCornerShape(5.dp)).background(Color(0xFF1B1B1D))
        ) {
            RemoteImage(listOf(card.thumbnailUrl), card.title, Modifier.fillMaxSize(), decodeWidth = if (shape.cols < 5) 640 else 400, decodeHeight = if (shape.cols < 5) 360 else 225)
            val badge = if (card.isLive) stringResource(R.string.toob_live_badge) else card.duration
            if (badge != null) {
                Text(
                    badge, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold,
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
        Text(card.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            listOfNotNull(card.channel.ifBlank { null }, card.meta).joinToString(" · "),
            color = AppColors.TextTertiary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    } }
}
