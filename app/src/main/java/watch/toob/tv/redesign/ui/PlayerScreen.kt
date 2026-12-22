package watch.toob.tv.redesign.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import watch.toob.tv.R
import watch.toob.tv.redesign.player.PlayerButtons
import watch.toob.tv.redesign.player.PlayerUiState
import watch.toob.tv.redesign.player.PlayerZone
import watch.toob.tv.redesign.player.RelatedCard
import watch.toob.tv.redesign.player.SkipPill
import watch.toob.tv.redesign.player.ToobPlayerUi
import kotlin.math.max
import kotlin.math.min

internal val Int.px: Dp get() = (this / 2f).dp
internal val Int.ps: TextUnit get() = (this / 2f).sp
internal val Float.ps: TextUnit get() = (this / 2f).sp

private val Red = Color(0xFFE50914)
private val White82 = Color.White.copy(alpha = 0.82f)

@Composable
internal fun PText(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    weight: Int = 600,
    color: Color = Color.White,
    spacing: Float = 0f,
    maxLines: Int = 1,
    lineHeight: Float = 0f,
    align: TextAlign = TextAlign.Unspecified,
    tabular: Boolean = false,
    colorOf: ColorProducer? = null,
) {
    BasicText(
        text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontFamily = InterFamily,
            fontSize = size.ps,
            fontWeight = FontWeight(weight),
            letterSpacing = spacing.em,
            lineHeight = if (lineHeight > 0f) (size * lineHeight).ps else TextUnit.Unspecified,
            textAlign = if (align == TextAlign.Unspecified) TextAlign.Left else align,
            textDirection = TextDirection.Content,
            fontFeatureSettings = if (tabular) "tnum" else null,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        softWrap = maxLines > 1,
        color = colorOf,
    )
}

internal fun formatTime(totalSec: Long): String {
    val s = max(0L, totalSec)
    val h = s / 3600
    val m = (s % 3600) / 60
    val c = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, c) else "%d:%02d".format(m, c)
}

@Composable
private fun longTime(totalSec: Long): String {
    val s = max(0L, totalSec)
    val h = s / 3600
    val m = (s % 3600) / 60
    val c = s % 60
    return when {
        h > 0 -> stringResource(R.string.toob_time_hm, h, m)
        m > 0 -> stringResource(R.string.toob_time_ms, m, c)
        else -> stringResource(R.string.toob_time_s, c)
    }
}

private fun shownMs(state: PlayerUiState): Long = if (state.scrubMs >= 0) state.scrubMs else state.positionMs

private fun chapterIndex(state: PlayerUiState, ms: Long): Int {
    var idx = -1
    for (i in state.chapters.indices) if (ms >= state.chapters[i].startMs) idx = i
    return idx
}

@Composable
fun ToobPlayerScreen(state: PlayerUiState) {
    Box(Modifier.fillMaxSize()) {
        PauseLayer(state)
        ControlsLayer(state)
        EndCardLayer(state)
        PillLayer(state)
        FlashLayer(state)
        ToastLayer(state)
        BufferingLoader(state)
        StartLoader(state)
    }
}

@Composable
private fun ControlsLayer(state: PlayerUiState) {
    val alpha = animateFloatAsState(if (state.visible) 1f else 0f, tween(if (state.visible) 220 else 300), label = "controls")
    val show by remember { derivedStateOf { state.visible || alpha.value > 0.01f } }
    if (!show) return

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value; compositingStrategy = CompositingStrategy.ModulateAlpha }
    ) {
        Box(
            Modifier.align(Alignment.TopStart).fillMaxWidth().height(260.px)
                .baked(key = "pl.scrimT") {
                    drawRect(Brush.verticalGradient(0f to Color(0xE6050508), 0.5f to Color(0x8C050508), 1f to Color.Transparent))
                }
        )
        Box(
            Modifier.align(Alignment.TopStart).size(1400.px, 720.px)
                .baked(key = "pl.scrimTL") {
                    withTransform({ scale(1f, size.height / size.width, Offset.Zero) }) {
                        drawRect(
                            Brush.radialGradient(
                                0f to Color(0xC2050508), 0.36f to Color(0xA8050508), 0.64f to Color(0x73050508), 1f to Color(0x00050508),
                                center = Offset.Zero, radius = size.width,
                            ),
                            size = Size(size.width, size.width),
                        )
                    }
                }
        )
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(380.px)
                .baked(key = "pl.scrimB") {
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.44f to Color(0x6B050508), 0.74f to Color(0xCC050508), 1f to Color(0xF2050508)))
                }
        )

        TopBlock(state)

        val lower by remember {
            derivedStateOf { when (state.zone) { PlayerZone.Related -> 2; PlayerZone.Chapters -> 1; else -> 0 } }
        }
        LightCrossfade(targetState = lower, animationSpec = tween(250)) { which ->
            when (which) {
                2 -> RelatedBlock(state)
                1 -> ChaptersBlock(state)
                else -> BottomBlock(state)
            }
        }
    }
}

@Composable
private fun TopBlock(state: PlayerUiState) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset(112.px, 52.px)
                .graphicsLayer { scaleX = 0.72f; scaleY = 0.72f; transformOrigin = TransformOrigin(0f, 0.5f) }
                .staggerIn(0, dy = -24f)
        ) { BrandMark() }

        if (state.endsAt.isNotBlank()) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 120.px, top = 62.px)
                    .staggerIn(0, dy = -24f)
                    .height(48.px)
                    .clip(RoundedCornerShape(24.px))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 24.px),
                contentAlignment = Alignment.Center,
            ) { PText(state.endsAt, 23, weight = 600, color = Color.White.copy(alpha = 0.85f), tabular = true) }
        }

        Column(Modifier.offset(120.px, 156.px)) {
            PText(
                state.title, size = if (state.title.length > 48) 60 else 68, weight = 900, spacing = -0.035f, maxLines = 2, lineHeight = 1.02f,
                modifier = Modifier.width(1360.px).staggerIn(55),
            )
            if (state.meta.isNotBlank() || state.badges.isNotEmpty()) {
                Row(Modifier.padding(top = 20.px).width(1360.px).staggerIn(110), verticalAlignment = Alignment.CenterVertically) {
                    if (state.meta.isNotBlank()) {
                        PText(state.meta, 26, weight = 600, color = White82, modifier = Modifier.weight(1f, fill = false).padding(end = 14.px))
                    }
                    for (b in state.badges) {
                        Box(
                            Modifier.padding(end = 10.px).height(31.px)
                                .border(2.px, Color.White.copy(alpha = 0.6f), RoundedCornerShape(6.px))
                                .padding(horizontal = 9.px),
                            contentAlignment = Alignment.Center,
                        ) { PText(b, 19, weight = 800, color = Color.White.copy(alpha = 0.9f)) }
                    }
                }
            }
            Row(
                Modifier.padding(top = 26.px).staggerIn(165),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChannelAvatar(url = state.channelIconUrl, initial = state.channel.take(1), size = 68)
                Column(Modifier.padding(start = 18.px).widthIn(max = 560)) {
                    PText(state.channel, 30, weight = 800, spacing = -0.01f)
                    if (state.subscribers.isNotBlank()) PText(state.subscribers, 22, weight = 500, color = Color.White.copy(alpha = 0.78f), modifier = Modifier.padding(top = 3.px))
                }
                Box(Modifier.width(32.px))
                MetaPill(state, 0)
                Box(Modifier.width(18.px))
                MetaPill(state, 1)
                Box(Modifier.width(18.px))
                MetaPill(state, 2)
                if (state.hasComments) {
                    Box(Modifier.width(18.px))
                    MetaPill(state, 3)
                }
            }
        }
    }
}

private fun Modifier.widthIn(max: Int): Modifier = this.then(Modifier.width(max.px).wrapContentSize(Alignment.CenterStart))

@Composable
private fun MetaPill(state: PlayerUiState, index: Int) {
    val focused by remember { derivedStateOf { state.zone == PlayerZone.Meta && state.metaIndex == index } }
    val on = when (index) { 0 -> state.subscribed; 1 -> state.liked; 2 -> state.disliked; else -> false }
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "pill$index")
    val fg = if (focused) Color.Black else Color.White
    val base = Color.White.copy(alpha = if (on) 0.26f else 0.14f)
    val pop = remember { Animatable(1f) }
    var wasOn by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !wasOn) {
            pop.snapTo(1.35f)
            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 420f))
        }
        wasOn = on
    }
    val iconPop = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
    val label = when (index) {
        0 -> stringResource(if (state.subscribed) R.string.toob_subscribed else R.string.toob_subscribe)
        1 -> state.likeCount
        2 -> state.dislikeCount
        else -> stringResource(R.string.toob_comments_pill)
    }
    Row(
        Modifier
            .height(64.px)
            .clip(RoundedCornerShape(32.px))
            .drawBehind { drawRect(lerp(base, Color.White, f.value)) }
            .padding(horizontal = 30.px),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.px),
    ) {
        when (index) {
            0 -> if (state.subscribed) PlayerGlyph(PlayerIcon.Check, fg, 30.px, iconPop)
            1 -> PlayerGlyph(PlayerIcon.ThumbUp, fg, 30.px, iconPop, outline = !on)
            2 -> PlayerGlyph(PlayerIcon.ThumbDown, fg, 30.px, iconPop, outline = !on)
            else -> PlayerGlyph(PlayerIcon.Comments, fg, 30.px)
        }
        if (label.isNotBlank()) PText(label, 26, weight = 700, color = fg)
    }
}

@Composable
private fun BottomBlock(state: PlayerUiState) {
    Box(Modifier.fillMaxSize()) {
        BarHeader(state)
        BarRow(state)
        val scrubbing by remember { derivedStateOf { state.scrubMs >= 0L } }
        if (scrubbing) ScrubBubble(state)
        ButtonRow(state)
    }
}

@Composable
private fun BarHeader(state: PlayerUiState) {
    val idx by remember { derivedStateOf { chapterIndex(state, shownMs(state)) } }
    val legend by remember {
        derivedStateOf { state.segments.mapNotNull { s -> s.label?.takeIf { it.isNotBlank() }?.let { it to s.color } }.distinctBy { it.first } }
    }
    if (idx < 0 && legend.isEmpty()) return
    val legendOn = animateFloatAsState(if (state.zone == PlayerZone.Bar) 1f else 0f, tween(350), label = "legend")
    Row(
        Modifier.offset(230.px, 738.px).width(1460.px).height(40.px).staggerIn(0, dy = 20f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (idx >= 0) {
                val title = state.chapters.getOrNull(idx)?.title.orEmpty()
                PText(stringResource(R.string.toob_chapter_n, idx + 1), 25, weight = 600, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.padding(end = 10.px))
                PText(title, 25, weight = 700, color = Color.White.copy(alpha = 0.88f))
            }
        }
        if (legend.isNotEmpty()) {
            Row(
                Modifier.padding(start = 40.px).graphicsLayer { alpha = legendOn.value; compositingStrategy = CompositingStrategy.ModulateAlpha },
                horizontalArrangement = Arrangement.spacedBy(26.px),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for ((label, color) in legend) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.px).background(color, RoundedCornerShape(4.px)))
                        PText(label, 20, weight = 600, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(start = 9.px))
                    }
                }
            }
        }
    }
}

@Composable
private fun BarRow(state: PlayerUiState) {
    val barFocused by remember { derivedStateOf { state.zone == PlayerZone.Bar } }
    val focusAnim = animateFloatAsState(if (barFocused) 1f else 0f, tween(300), label = "barFocus")
    val leftSec by remember { derivedStateOf { shownMs(state) / 1000 } }
    val rightSec by remember { derivedStateOf { if (state.durationMs > 0) max(0L, state.durationMs - shownMs(state)) / 1000 else 0L } }

    Box(Modifier.offset(120.px, 788.px).width(1680.px).height(44.px).staggerIn(55, dy = 20f)) {
        Box(Modifier.width(110.px).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
            PText(formatTime(leftSec), 26, weight = 700, tabular = true)
        }
        Canvas(Modifier.offset(110.px, 0.px).width(1460.px).height(44.px)) {
            val u = size.width / 1460f
            val w = size.width
            val dur = state.durationMs
            val ms = shownMs(state)
            val frac = if (dur > 0) (ms.toFloat() / dur).coerceIn(0f, 1f) else 0f
            val buf = if (dur > 0) (state.bufferedMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
            val f = focusAnim.value
            val h = 6f * u * (1f + 1.4f * f)
            val top = (size.height - h) / 2f
            val r = CornerRadius(h / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(0f, top), Size(w, h), r)
            if (buf > frac) drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(0f, top), Size(w * buf, h), r)
            for (seg in state.segments) {
                val x0 = w * seg.start.coerceIn(0f, 1f)
                val x1 = w * seg.end.coerceIn(0f, 1f)
                if (x1 > x0) drawRoundRect(seg.color.copy(alpha = 0.95f), Offset(x0, top), Size(x1 - x0, h), CornerRadius(2f * u))
            }
            if (frac > 0f) drawRoundRect(Red, Offset(0f, top), Size(w * frac, h), r)
            if (dur > 0) for (c in state.chapters) {
                if (c.startMs <= 0L) continue
                val x = w * (c.startMs.toFloat() / dur)
                drawRect(Color(0xFF0A0A0E), Offset(x - 2.5f * u, top), Size(5f * u, h))
            }
            if (f > 0.02f) drawCircle(Color.White, 15f * u * f, Offset(w * frac, size.height / 2f))
        }
        Box(Modifier.align(Alignment.TopEnd).width(110.px).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
            PText("−" + formatTime(rightSec), 26, weight = 700, color = Color.White.copy(alpha = 0.8f), tabular = true, align = TextAlign.End)
        }
    }
}

@Composable
private fun ScrubBubble(state: PlayerUiState) {
    val sec by remember { derivedStateOf { max(0L, state.scrubMs) / 1000 } }
    val chapter by remember { derivedStateOf { chapterIndex(state, state.scrubMs).let { if (it >= 0) state.chapters[it].title else "" } } }
    Column(
        Modifier
            .offset(y = 446.px)
            .width(320.px)
            .graphicsLayer {
                val dur = state.durationMs
                val r = if (dur > 0) (state.scrubMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
                val x = 120f + (110f + r * 1460f - 160f).coerceIn(0f, 1360f)
                translationX = (x / 2f).dp.toPx()
            }
    ) {
        if (state.hasThumbnails) {
            val shape = RoundedCornerShape(14.px)
            Box(Modifier.size(320.px, 180.px).clip(shape).background(Color(0xFF14141A)).border(4.px, Color.White, shape)) {
                state.bubbleBitmap?.let {
                    Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        PText(formatTime(sec), 36, weight = 800, spacing = -0.01f, tabular = true, align = TextAlign.Center, modifier = Modifier.width(320.px).padding(top = 16.px))
        if (chapter.isNotBlank()) {
            PText(chapter, 22, weight = 600, color = Color.White.copy(alpha = 0.7f), align = TextAlign.Center, modifier = Modifier.width(320.px).padding(top = 2.px))
        }
        Row(
            Modifier.requiredWidth(560.px).padding(top = 12.px),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.clip(RoundedCornerShape(8.px)).background(Color.White).padding(horizontal = 12.px, vertical = 1.px)) {
                PText("OK", 21, weight = 800, color = Color.Black, spacing = 0.02f)
            }
            PText(stringResource(R.string.toob_scrub_hint), 21, weight = 600, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(start = 10.px))
        }
    }
}

@Composable
private fun buttonCaption(state: PlayerUiState, index: Int): String = stringResource(
    when (index) {
        PlayerButtons.PREV -> R.string.toob_btn_previous
        PlayerButtons.BACK10 -> R.string.toob_btn_back10
        PlayerButtons.PLAY -> if (state.playing) R.string.toob_btn_pause else R.string.toob_btn_play
        PlayerButtons.FWD10 -> R.string.toob_btn_forward10
        PlayerButtons.NEXT -> R.string.toob_btn_next
        PlayerButtons.CC -> R.string.toob_btn_subtitles
        PlayerButtons.QUALITY -> R.string.toob_btn_quality
        PlayerButtons.SPEED -> R.string.toob_btn_speed
        else -> R.string.toob_btn_more
    }
)

@Composable
private fun ButtonRow(state: PlayerUiState) {
    val rects = remember { arrayOfNulls<Rect>(PlayerButtons.COUNT) }
    val coords = remember { arrayOfNulls<LayoutCoordinates>(PlayerButtons.COUNT + 1) }
    var placed by remember { mutableIntStateOf(0) }
    val pill = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    val inButtons by remember { derivedStateOf { state.zone == PlayerZone.Buttons } }
    val pillAlpha = animateFloatAsState(if (inButtons) 1f else 0f, tween(if (inButtons) 220 else 300), label = "pillAlpha")
    val target by remember { derivedStateOf { if (placed > 0) rects.getOrNull(state.buttonIndex) else null } }

    LaunchedEffect(target) {
        val t = target ?: return@LaunchedEffect
        if (pill.value == Rect.Zero || pillAlpha.value < 0.05f) pill.snapTo(t) else pill.animateTo(t, tween(450, easing = Smooth))
    }

    fun report(index: Int, c: LayoutCoordinates) {
        coords[index] = c
        val row = coords[PlayerButtons.COUNT] ?: return
        if (!row.isAttached) return
        var changed = false
        for (i in 0 until PlayerButtons.COUNT) {
            val b = coords[i] ?: continue
            if (!b.isAttached) continue
            val r = row.localBoundingBoxOf(b, clipBounds = false)
            if (rects[i] != r) { rects[i] = r; changed = true }
        }
        if (changed) placed++
    }

    fun coverage(index: Int): Float {
        val r = rects[index] ?: return 0f
        val p = pill.value
        if (r.width <= 0f) return 0f
        val overlap = (minOf(r.right, p.right) - maxOf(r.left, p.left)).coerceAtLeast(0f)
        return (overlap / r.width).coerceIn(0f, 1f) * pillAlpha.value
    }

    Box(
        Modifier.offset(120.px, 872.px).width(1680.px).height(112.px).staggerIn(110, dy = 26f)
            .onGloballyPositioned { report(PlayerButtons.COUNT, it) }
            .drawBehind {
                val r = pill.value
                val a = pillAlpha.value
                if (r.width > 0f && a > 0.01f) {
                    drawRoundRect(Color.White.copy(alpha = a), r.topLeft, r.size, CornerRadius(r.height / 2f))
                }
            }
    ) {
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.px), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0..4) PlayerButton(state, i, { coverage(i) }) { report(i, it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.px), verticalAlignment = Alignment.CenterVertically) {
                for (i in 5 until PlayerButtons.COUNT) PlayerButton(state, i, { coverage(i) }) { report(i, it) }
            }
        }
        val caption = buttonCaption(state, state.buttonIndex)
        PText(
            caption, 24, weight = 700, color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .layout { measurable, _ ->
                    val p = measurable.measure(Constraints())
                    layout(0, 0) {
                        val r = pill.value
                        p.placeWithLayer(((r.left + r.right) / 2f - p.width / 2f).toInt(), (124f / 2f).dp.roundToPx()) {
                            alpha = pillAlpha.value
                        }
                    }
                },
        )
    }
}

@Composable
private fun PlayerButton(state: PlayerUiState, index: Int, cover: () -> Float, onPlaced: (LayoutCoordinates) -> Unit) {
    val big = index == PlayerButtons.PLAY
    val h = if (big) 112 else 84
    val fgOf = { lerp(Color.White, Color.Black, cover()) }
    val textual = index == PlayerButtons.QUALITY || index == PlayerButtons.SPEED

    Box(Modifier.height(112.px), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .height(h.px)
                .then(if (textual) Modifier else Modifier.width(h.px))
                .onGloballyPositioned(onPlaced)
                .clip(RoundedCornerShape((h / 2).px))
                .drawBehind { drawRect(Color.White.copy(alpha = 0.13f * (1f - cover()))) },
            contentAlignment = Alignment.Center,
        ) {
            when (index) {
                PlayerButtons.PREV -> PlayerGlyph(PlayerIcon.Prev, fgOf, 46.px)
                PlayerButtons.BACK10 -> PlayerGlyph(PlayerIcon.Back10, fgOf, 46.px)
                PlayerButtons.PLAY -> PlayerGlyph(if (state.playing) PlayerIcon.Pause else PlayerIcon.Play, fgOf, 60.px)
                PlayerButtons.FWD10 -> PlayerGlyph(PlayerIcon.Forward10, fgOf, 46.px)
                PlayerButtons.NEXT -> PlayerGlyph(PlayerIcon.Next, fgOf, 46.px)
                PlayerButtons.CC -> PlayerGlyph(PlayerIcon.Captions, fgOf, 46.px)
                PlayerButtons.QUALITY -> PText(state.qualityLabel, 31, weight = 800, spacing = -0.01f, colorOf = fgOf, modifier = Modifier.padding(horizontal = 32.px))
                PlayerButtons.SPEED -> PText(state.speedLabel, 31, weight = 800, spacing = -0.01f, colorOf = fgOf, modifier = Modifier.padding(horizontal = 32.px))
                else -> PlayerGlyph(PlayerIcon.More, fgOf, 46.px)
            }
            if (index == PlayerButtons.CC && state.subtitlesOn) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 13.px).size(24.px, 4.px).background(Red, RoundedCornerShape(2.px)))
            }
        }
    }
}

@Composable
private fun RelatedBlock(state: PlayerUiState) {
    val listState = rememberLazyListState()
    val index by remember { derivedStateOf { state.relatedIndex } }
    LaunchedEffect(index) { listState.animateScrollToItem(max(0, index - 3)) }
    val nowSec by remember { derivedStateOf { state.positionMs / 1000 } }

    Box(Modifier.fillMaxSize()) {
        PText(stringResource(R.string.toob_more_videos), 36, weight = 800, spacing = -0.01f, modifier = Modifier.offset(120.px, 674.px))
        Box(Modifier.align(Alignment.TopEnd).padding(end = 120.px).offset(y = 682.px)) {
            PText(stringResource(R.string.toob_playing_at, formatTime(nowSec), formatTime(state.durationMs / 1000)), 23, weight = 600, color = Color.White.copy(alpha = 0.65f), tabular = true)
        }
        Canvas(Modifier.offset(120.px, 734.px).width(1680.px).height(5.px)) {
            val dur = state.durationMs
            val frac = if (dur > 0) (state.positionMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
            val r = CornerRadius(size.height / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.2f), Offset.Zero, size, r)
            if (frac > 0f) drawRoundRect(Red, Offset.Zero, Size(size.width * frac, size.height), r)
        }
        if (state.related.isEmpty()) {
            PText(stringResource(R.string.toob_loading_short), 26, weight = 600, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.offset(120.px, 800.px))
        } else {
            LazyRow(
                state = listState,
                modifier = Modifier.offset(y = 782.px).fillMaxWidth().height(300.px),
                contentPadding = PaddingValues(start = 120.px, end = 120.px),
                horizontalArrangement = Arrangement.spacedBy(28.px),
                userScrollEnabled = false,
            ) {
                itemsIndexed(state.related, key = { _, card -> card.key }) { i, card -> RelatedItem(state, i, card) }
            }
        }
    }
}

@Composable
private fun ChaptersBlock(state: PlayerUiState) {
    val listState = rememberLazyListState()
    val focus by remember { derivedStateOf { state.chapterFocus } }
    LaunchedEffect(focus) { listState.animateScrollToItem(max(0, focus - 2)) }
    val playing by remember { derivedStateOf { chapterIndex(state, state.positionMs) } }
    val nowSec by remember { derivedStateOf { state.positionMs / 1000 } }

    Box(Modifier.fillMaxSize()) {
        PText(stringResource(R.string.toob_chapters), 36, weight = 800, spacing = -0.01f, modifier = Modifier.offset(120.px, 674.px))
        Box(Modifier.align(Alignment.TopEnd).padding(end = 120.px).offset(y = 682.px)) {
            PText(
                stringResource(R.string.toob_chapter_of, max(1, playing + 1), state.chapters.size, formatTime(nowSec), formatTime(state.durationMs / 1000)),
                23, weight = 600, color = Color.White.copy(alpha = 0.65f), tabular = true,
            )
        }
        Canvas(Modifier.offset(120.px, 734.px).width(1680.px).height(5.px)) {
            val dur = state.durationMs
            if (dur <= 0) return@Canvas
            val frac = (state.positionMs.toFloat() / dur).coerceIn(0f, 1f)
            val r = CornerRadius(size.height / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.2f), Offset.Zero, size, r)
            val f = state.chapters.getOrNull(state.chapterFocus)
            if (f != null) {
                val end = state.chapters.getOrNull(state.chapterFocus + 1)?.startMs ?: dur
                val x0 = size.width * (f.startMs.toFloat() / dur).coerceIn(0f, 1f)
                val x1 = size.width * (end.toFloat() / dur).coerceIn(0f, 1f)
                if (x1 > x0) drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(x0, 0f), Size(x1 - x0, size.height), r)
            }
            if (frac > 0f) drawRoundRect(Red, Offset.Zero, Size(size.width * frac, size.height), r)
            for (c in state.chapters) {
                if (c.startMs <= 0L) continue
                val x = size.width * (c.startMs.toFloat() / dur)
                drawRect(Color(0xFF0A0A0E), Offset(x - size.height / 2f, 0f), Size(size.height, size.height))
            }
        }
        LazyRow(
            state = listState,
            modifier = Modifier.offset(y = 782.px).fillMaxWidth().height(300.px),
            contentPadding = PaddingValues(start = 120.px, end = 120.px),
            horizontalArrangement = Arrangement.spacedBy(28.px),
            userScrollEnabled = false,
        ) {
            itemsIndexed(state.chapters, key = { i, c -> "${c.startMs}-$i" }) { i, chapter -> ChapterItem(state, i, chapter, i == playing) }
        }
    }
}

@Composable
private fun ChapterItem(state: PlayerUiState, index: Int, chapter: watch.toob.tv.redesign.player.ChapterMark, playing: Boolean) {
    val focused by remember { derivedStateOf { state.zone == PlayerZone.Chapters && state.chapterFocus == index } }
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(220), label = "chap$index")
    val image = chapter.imageUrl ?: state.thumbnailUrls.firstOrNull()
    Column(Modifier.width(316.px)) {
        Box(
            Modifier
                .size(316.px, 178.px)
                .graphicsLayer {
                    val sc = 1f + 0.1f * f.value
                    scaleX = sc; scaleY = sc
                    translationY = -(8f / 2f).dp.toPx() * f.value
                    alpha = 0.8f + 0.2f * f.value
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
        ) {
            RemoteImage(
                urls = listOfNotNull(image), contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.px)),
                decodeWidth = 320, decodeHeight = 180,
            )
            Box(
                Modifier.align(Alignment.BottomEnd).padding(10.px)
                    .clip(RoundedCornerShape(5.px)).background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 8.px, vertical = 2.px)
            ) { PText(formatTime(chapter.startMs / 1000), 15, weight = 700, tabular = true) }
            if (playing) {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(14.px)).drawBehind {
                        val dur = state.durationMs
                        val end = state.chapters.getOrNull(index + 1)?.startMs ?: dur
                        val len = (end - chapter.startMs).coerceAtLeast(1L)
                        val p = ((state.positionMs - chapter.startMs).toFloat() / len).coerceIn(0f, 1f)
                        val h = 5f / 2f * (size.width / 158f)
                        drawRect(Color.White.copy(alpha = 0.25f), Offset(0f, size.height - h), Size(size.width, h))
                        drawRect(Red, Offset(0f, size.height - h), Size(size.width * p, h))
                    }
                )
            }
            Box(
                Modifier.fillMaxSize().drawBehind {
                    if (f.value > 0.02f) {
                        val sw = 5f / 2f * (size.width / 158f)
                        drawRoundRect(
                            Color.White.copy(alpha = f.value), Offset(sw / 2f, sw / 2f), Size(size.width - sw, size.height - sw),
                            CornerRadius(14f / 2f * (size.width / 158f)), style = Stroke(width = sw),
                        )
                    }
                }
            )
        }
        PText(
            chapter.title.ifBlank { stringResource(R.string.toob_chapter_n, index + 1) }, 22, weight = 700, maxLines = 2,
            modifier = Modifier.padding(top = 22.px).graphicsLayer { alpha = 0.7f + 0.3f * f.value; compositingStrategy = CompositingStrategy.ModulateAlpha },
        )
        PText(
            if (playing) stringResource(R.string.toob_playing_now) else stringResource(R.string.toob_chapter_n, index + 1), 18, weight = if (playing) 700 else 500,
            color = if (playing) Red else Color.White.copy(alpha = 0.55f), modifier = Modifier.padding(top = 4.px),
        )
    }
}

@Composable
private fun RelatedItem(state: PlayerUiState, index: Int, card: RelatedCard) {
    val focused by remember { derivedStateOf { state.zone == PlayerZone.Related && state.relatedIndex == index } }
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(220), label = "rel$index")
    Column(Modifier.width(316.px)) {
        Box(
            Modifier
                .size(316.px, 178.px)
                .graphicsLayer {
                    val s = 1f + 0.1f * f.value
                    scaleX = s; scaleY = s
                    translationY = -(8f / 2f).dp.toPx() * f.value
                    alpha = 0.8f + 0.2f * f.value
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
        ) {
            RemoteImage(
                urls = listOf(card.imageUrl), contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.px)),
                decodeWidth = 320, decodeHeight = 180,
            )
            card.badge?.let {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(10.px)
                        .clip(RoundedCornerShape(5.px)).background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 8.px, vertical = 2.px)
                ) { PText(it, 15, weight = 700, tabular = true) }
            }
            Box(
                Modifier.fillMaxSize().drawBehind {
                    if (f.value > 0.02f) {
                        val sw = 5f / 2f * (size.width / 158f)
                        drawRoundRect(
                            Color.White.copy(alpha = f.value), Offset(sw / 2f, sw / 2f), Size(size.width - sw, size.height - sw),
                            CornerRadius(14f / 2f * (size.width / 158f)), style = Stroke(width = sw),
                        )
                    }
                }
            )
        }
        PText(
            card.title, 22, weight = 700, modifier = Modifier.padding(top = 22.px).graphicsLayer { alpha = 0.7f + 0.3f * f.value; compositingStrategy = CompositingStrategy.ModulateAlpha },
        )
        PText(card.subtitle, 18, weight = 500, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.padding(top = 4.px))
    }
}

@Composable
private fun EndCardLayer(state: PlayerUiState) {
    val shown = animateFloatAsState(
        if (state.endCard) 1f else 0f, tween(if (state.endCard) 700 else 420, easing = Smooth), label = "endCard",
    )
    val visible by remember { derivedStateOf { state.endCard || shown.value > 0.01f } }
    if (!visible) return
    val next = state.next ?: return

    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(state.endCard) {
        while (state.endCard) {
            withFrameMillis { }
            now = SystemClock.uptimeMillis()
        }
    }
    fun leftMs(): Long {
        val run = if (state.playing) now - state.endStamp else 0L
        return (state.endRemainingMs - run).coerceAtLeast(0L)
    }
    val seconds by remember { derivedStateOf { ((leftMs() + 999L) / 1000L).toInt() } }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 120.px, bottom = 110.px)
                .graphicsLayer {
                    alpha = shown.value
                    translationY = (1f - shown.value) * (70f / 2f).dp.toPx()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .width(800.px)
                .clip(RoundedCornerShape(28.px))
                .background(Color(0xF50E0E12))
                .border(2.px, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.px))
                .padding(start = 28.px, end = 28.px, top = 28.px, bottom = 30.px)
        ) {
            Row {
                Box(Modifier.size(320.px, 180.px).clip(RoundedCornerShape(16.px)).background(Color(0xFF1A1A20))) {
                    RemoteImage(
                        urls = listOf(next.imageUrl), contentDescription = null,
                        modifier = Modifier.fillMaxSize(), decodeWidth = 320, decodeHeight = 180,
                    )
                    next.duration?.let {
                        Box(
                            Modifier.align(Alignment.BottomEnd).padding(10.px)
                                .clip(RoundedCornerShape(5.px)).background(Color.Black.copy(alpha = 0.78f))
                                .padding(horizontal = 9.px, vertical = 2.px)
                        ) { PText(it, 16, weight = 700, tabular = true) }
                    }
                }
                Box(Modifier.padding(start = 26.px).weight(1f)) {
                    Column(Modifier.padding(end = 90.px)) {
                        PText(
                            stringResource(R.string.toob_next_up).uppercase(), 20, weight = 700, spacing = 0.2f,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                        PText(next.title, 31, weight = 800, spacing = -0.02f, maxLines = 3, lineHeight = 1.14f, modifier = Modifier.padding(top = 12.px))
                        if (next.channel.isNotBlank()) {
                            PText(next.channel, 22, weight = 500, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 10.px))
                        }
                    }
                    Box(Modifier.align(Alignment.TopEnd).offset(4.px, (-8).px).size(80.px), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val sw = 6f / 80f * size.width
                            val inset = sw / 2f + (40f - 33f - 3f) / 80f * size.width
                            val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
                            drawArc(Color.White.copy(alpha = 0.2f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw))
                            val frac = (leftMs().toFloat() / ToobPlayerUi.END_CARD_MS).coerceIn(0f, 1f)
                            if (frac > 0f) drawArc(Red, -90f, 360f * frac, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
                        }
                        PText(seconds.toString(), 34, weight = 800, tabular = true)
                    }
                }
            }
            Row(Modifier.padding(top = 26.px), horizontalArrangement = Arrangement.spacedBy(16.px)) {
                EndButton(stringResource(R.string.toob_play_now), focused = state.endFocus == 0, icon = PlayerIcon.Play)
                EndButton(stringResource(R.string.toob_cancel), focused = state.endFocus == 1, icon = null)
            }
        }
    }
}

@Composable
private fun EndButton(text: String, focused: Boolean, icon: PlayerIcon?) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(250), label = "endBtn")
    val fgOf = { lerp(Color.White, Color.Black, f.value) }
    Row(
        Modifier
            .graphicsLayer { val sc = 1f + 0.07f * f.value; scaleX = sc; scaleY = sc }
            .height(76.px)
            .clip(RoundedCornerShape(16.px))
            .drawBehind { drawRect(lerp(Color.White.copy(alpha = 0.14f), Color.White, f.value)) }
            .padding(horizontal = 38.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) PlayerGlyph(icon, fgOf, 30.px, Modifier.padding(end = 14.px))
        PText(text, 29, weight = 700, colorOf = fgOf)
    }
}

@Composable
private fun PauseLayer(state: PlayerUiState) {
    val alpha = animateFloatAsState(if (state.pauseOverlay) 1f else 0f, tween(600), label = "pause")
    val show by remember { derivedStateOf { state.pauseOverlay || alpha.value > 0.01f } }
    if (!show) return

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value; compositingStrategy = CompositingStrategy.ModulateAlpha }
            .baked(key = "pl.pause") {
                drawRect(
                    Brush.horizontalGradient(0f to Color(0xF7070A0A), 0.36f to Color(0xE6070A0A), 0.64f to Color(0x8C070A0A), 1f to Color(0x4D070A0A))
                )
                drawRect(Color(0x73070A0A))
            }
    ) {
        val chapter = state.chapters.getOrNull(chapterIndex(state, state.positionMs))?.title.orEmpty()
        Column(Modifier.offset(120.px, 210.px).width(1040.px)) {
            Row(Modifier.staggerIn(150), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.clip(RoundedCornerShape(5.px)).background(Red).padding(horizontal = 12.px, vertical = 5.px),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerGlyph(PlayerIcon.Pause, Color.White, 15.px)
                    PText(stringResource(R.string.toob_paused).uppercase(), 19, weight = 700, spacing = 0.12f, modifier = Modifier.padding(start = 8.px))
                }
                if (chapter.isNotBlank()) {
                    PText(chapter.uppercase(), 22, weight = 700, color = Color.White.copy(alpha = 0.85f), spacing = 0.2f, modifier = Modifier.padding(start = 14.px).width(800.px))
                }
            }
            PText(
                state.title, size = if (state.title.length > 40) 80 else 96, weight = 900, spacing = -0.04f, maxLines = 3, lineHeight = 0.98f,
                modifier = Modifier.padding(top = 22.px).width(1040.px).staggerIn(230),
            )
            val meta = listOf(state.channel, state.meta).filter { it.isNotBlank() }.joinToString("  •  ")
            if (meta.isNotBlank()) PText(meta, 27, weight = 600, color = White82, modifier = Modifier.padding(top = 26.px).width(1040.px).staggerIn(310))
            if (state.description.isNotBlank()) {
                PText(
                    state.description.replace('\n', ' '), 26, weight = 500, color = Color.White.copy(alpha = 0.72f), maxLines = 3, lineHeight = 1.5f,
                    modifier = Modifier.padding(top = 22.px).width(880.px).staggerIn(390),
                )
            }
            Row(Modifier.padding(top = 38.px).staggerIn(470), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.height(76.px).clip(RoundedCornerShape(16.px)).background(Color.White).padding(horizontal = 38.px),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerGlyph(PlayerIcon.Play, Color.Black, 30.px)
                    PText(stringResource(R.string.toob_resume), 29, weight = 700, color = Color.Black, modifier = Modifier.padding(start = 14.px))
                }
                val done = state.positionMs / 1000
                val left = max(0L, state.durationMs - state.positionMs) / 1000
                PText(stringResource(R.string.toob_pause_progress, formatTime(done), formatTime(state.durationMs / 1000), longTime(left)), 25, weight = 600, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(start = 26.px))
            }
        }
        val frac = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.px).background(Color.White.copy(alpha = 0.2f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(Red))
        }
    }
}

@Composable
private fun PillLayer(state: PlayerUiState) {
    val pill = state.pill ?: return
    val lift = animateFloatAsState(
        if (!state.visible) 0f else if (state.zone == PlayerZone.Related || state.zone == PlayerZone.Chapters) 440f else 236f, tween(450), label = "pillLift",
    )
    key(pill.token) {
        val shown = animateFloatAsState(
            if (state.pillLeaving) 0f else 1f, tween(420, easing = FastOutSlowInEasing), label = "pillOut",
        )
        Box(Modifier.fillMaxSize()) {
            PillBody(pill, state.pillFocused, Modifier.align(Alignment.BottomEnd).padding(end = 120.px, bottom = 120.px).graphicsLayer {
                val v = shown.value
                translationY = -(lift.value / 2f).dp.toPx() + (1f - v) * 28.dp.toPx()
                alpha = v
                scaleX = 0.94f + 0.06f * v
                scaleY = 0.94f + 0.06f * v
                transformOrigin = TransformOrigin(1f, 1f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }
    }
}

@Composable
private fun PillBody(pill: SkipPill, focused: Boolean, modifier: Modifier) {
    val progress = remember { Animatable(1f) }
    val lifeMs = if (pill.undo) 5_000 else ToobPlayerUi.PILL_OFFER_MS.toInt()
    LaunchedEffect(Unit) { progress.animateTo(0f, tween(lifeMs, easing = LinearEasing)) }
    val shape = RoundedCornerShape(48.px)
    val fg = if (focused) Color.Black else Color.White
    Box(
        modifier
            .staggerIn(0, dy = 36f, durationMs = 400)
            .height(96.px)
            .clip(shape)
            .background(if (focused) Color.White else Color(0xF2121216))
            .border(2.px, Color.White.copy(alpha = if (focused) 0f else 0.16f), shape)
    ) {
        Row(
            Modifier.padding(start = 30.px, end = 22.px).height(96.px),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.px),
        ) {
            Box(Modifier.size(22.px).clip(RoundedCornerShape(7.px)).background(pill.color))
            PText(if (pill.audio) pill.label else stringResource(if (pill.undo) R.string.toob_pill_skipped else R.string.toob_pill_skip, pill.label), 31, weight = 700, spacing = -0.01f, color = fg)
            Box(
                Modifier.height(52.px).clip(RoundedCornerShape(26.px))
                    .background(if (focused) Color.Black else Color.White.copy(alpha = 0.16f))
                    .padding(horizontal = 18.px),
                contentAlignment = Alignment.Center,
            ) {
                PText(pill.action ?: if (pill.undo) stringResource(R.string.toob_pill_watch) else "OK", 25, weight = 800, spacing = 0.06f, color = if (focused) Color.White else Color.White)
            }
        }
        val lineH = 3.px
        Box(
            Modifier.matchParentSize().drawBehind {
                val h = lineH.toPx()
                drawRect(
                    if (pill.undo) Red else if (focused) Color.Black.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.35f),
                    Offset(0f, size.height - h), Size(size.width * progress.value, h),
                )
            }
        )
    }
}

@Composable
private fun FlashLayer(state: PlayerUiState) {
    val token = state.flashToken
    if (token == 0) return
    key(token) { FlashIcon(state.flashKind) }
}

@Composable
private fun FlashIcon(kind: Int) {
    val p = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        done = true
    }
    if (done) return
    val icon = when (kind) {
        ToobPlayerUi.FLASH_PLAY -> PlayerIcon.Play
        ToobPlayerUi.FLASH_PAUSE -> PlayerIcon.Pause
        ToobPlayerUi.FLASH_BACK -> PlayerIcon.Back10
        else -> PlayerIcon.Forward10
    }
    val dx = when (kind) { ToobPlayerUi.FLASH_BACK -> -455; ToobPlayerUi.FLASH_FORWARD -> 455; else -> 0 }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.Center)
                .offset(x = dx.px)
                .size(150.px)
                .graphicsLayer {
                    val v = p.value
                    if (v < 0.25f) {
                        val t = v / 0.25f
                        alpha = t; scaleX = 0.7f + 0.3f * t; scaleY = scaleX
                    } else {
                        val t = (v - 0.25f) / 0.75f
                        alpha = 1f - t; scaleX = 1f + 0.25f * t; scaleY = scaleX
                    }
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.52f)),
            contentAlignment = Alignment.Center,
        ) { PlayerGlyph(icon, Color.White, 68.px) }
    }
}

@Composable
private fun ToastLayer(state: PlayerUiState) {
    val text = state.toast ?: return
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = 60.px)
                .staggerIn(0, dy = -30f, durationMs = 350)
                .clip(RoundedCornerShape(50))
                .background(Color(0xF0141416))
                .padding(horizontal = 34.px, vertical = 16.px)
        ) { PText(text, 27, weight = 700) }
    }
}
