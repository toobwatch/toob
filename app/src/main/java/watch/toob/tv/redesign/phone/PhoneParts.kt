package watch.toob.tv.redesign.phone

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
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
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.FittedText
import watch.toob.tv.redesign.ui.InterFamily
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.shownImages
import watch.toob.tv.redesign.ui.shownTitle
import watch.toob.tv.redesign.ui.staggerIn

internal val Ease = CubicBezierEasing(.2f, .8f, .2f, 1f)
internal val Ink = Color(0xFF0F0F0F)
internal val Dim = Color(0xFFAAAAAA)
internal val Faint = Color(0xFF8A8A8A)

internal object PhoneIcons {
    private fun icon(stroke: String?, fill: String? = null, width: Float = 1.9f): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
            if (fill != null) addPath(PathParser().parsePathString(fill).toNodes(), fill = SolidColor(Color.White))
            if (stroke != null) addPath(
                PathParser().parsePathString(stroke).toNodes(), stroke = SolidColor(Color.White),
                strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    private const val DOT = "a1.9 1.9 0 1 0 3.8 0a1.9 1.9 0 1 0 -3.8 0"
    val home = icon("M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z")
    val compass = icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M15.6 8.4l-2.1 5.1-5.1 2.1 2.1-5.1z")
    val search = icon("M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0M20 20l-4-4")
    val subs = icon("M5 4h14M3 8h18M5.5 11h13a2.5 2.5 0 0 1 2.5 2.5v4.5a2.5 2.5 0 0 1 -2.5 2.5h-13a2.5 2.5 0 0 1 -2.5 -2.5v-4.5a2.5 2.5 0 0 1 2.5 -2.5z", "M11 13.8v4.4l3.6-2.2z")
    val library = icon("M5 4v16M10 4v16M15.2 5.4l4.3 14.6")
    val play = icon(null, "M7 4.5v15l13-7.5z")
    val pause = icon(null, "M7.3 4.5h1.6a1.3 1.3 0 0 1 1.3 1.3v12.4a1.3 1.3 0 0 1 -1.3 1.3h-1.6a1.3 1.3 0 0 1 -1.3 -1.3v-12.4a1.3 1.3 0 0 1 1.3 -1.3zM15.1 4.5h1.6a1.3 1.3 0 0 1 1.3 1.3v12.4a1.3 1.3 0 0 1 -1.3 1.3h-1.6a1.3 1.3 0 0 1 -1.3 -1.3v-12.4a1.3 1.3 0 0 1 1.3 -1.3z")
    val check = icon("M5 12.5l4.5 4.5L19 7.5")
    val like = icon("M7 10v12M15 5.9L14 10h5.8a2 2 0 0 1 1.9 2.6l-2.3 8a2 2 0 0 1-1.9 1.4H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.8a2 2 0 0 0 1.8-1.1L12 2a3.1 3.1 0 0 1 3 3.9z")
    val dislike = icon("M17 14V2M9 18.1L10 14H4.2a2 2 0 0 1 -1.9 -2.6l2.3 -8a2 2 0 0 1 1.9 -1.4H20a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-2.8a2 2 0 0 0 -1.8 1.1L12 22a3.1 3.1 0 0 1 -3 -3.9z")
    val comment = icon("M21 12a8 8 0 0 1-11.6 7.1L4 20l1-4.6A8 8 0 1 1 21 12z")
    val bookmark = icon("M6 3h12a1 1 0 0 1 1 1v17l-7-4.5L5 21V4a1 1 0 0 1 1-1z")
    val sliders = icon("M4 7h9M19 7h1M4 17h1M11 17h9M13.4 7a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0M5.4 17a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0")
    val down = icon("M6 9l6 6 6-6")
    val right = icon("M9 6l6 6-6 6")
    val left = icon("M15 6l-6 6 6 6")
    val close = icon("M6 6l12 12M18 6L6 18")
    val captions = icon("M6.5 5h11a3.5 3.5 0 0 1 3.5 3.5v7a3.5 3.5 0 0 1 -3.5 3.5h-11a3.5 3.5 0 0 1 -3.5 -3.5v-7a3.5 3.5 0 0 1 3.5 -3.5zM10.6 10.4a2 2 0 1 0 0 3.2M16.6 10.4a2 2 0 1 0 0 3.2")
    val dots = icon(null, "M3.1 12${DOT}M10.1 12${DOT}M17.1 12$DOT")
    val back10 = icon("M4.5 12a7.5 7.5 0 1 0 2.3-5.4M4 3.8v4.4h4.4")
    val forward10 = icon("M19.5 12a7.5 7.5 0 1 1-2.3-5.4M20 3.8v4.4h-4.4")
    val previous = icon("M6.5 5v14", "M19 5.5v13L9 12z", 2.6f)
    val next = icon("M17.5 5v14", "M5 5.5v13L15 12z", 2.6f)
    val sun = icon("M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4")
    val volume = icon("M11 5L6 9H3v6h3l5 4zM15.5 8.5a5 5 0 0 1 0 7M18.5 5.5a9 9 0 0 1 0 13")
    val mic = icon("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1 -6 0v-5a3 3 0 0 1 3 -3zM5 11a7 7 0 0 0 14 0M12 18v3")
    val expand = icon("M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5")
    val collapse = icon("M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5")
    val cup = icon("M5 9h11v6a4 4 0 0 1-4 4H9a4 4 0 0 1-4-4zM16 10h1.5a2.5 2.5 0 0 1 0 5H16M8.5 3.5v2M12.5 3.5v2")
    val clock = icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 7v5l3 2")
}

private val TextShadow = androidx.compose.ui.graphics.Shadow(Color(0x8C000000), androidx.compose.ui.geometry.Offset(0f, 2f), 8f)

private val InnerBreak = Regex("(?<=\\p{L})([-/])(?=\\p{L})")

internal fun softBreaks(text: String): String = text.replace(InnerBreak, "$1\u200B")

private fun longestPart(text: String): Int = softBreaks(text).split(' ', '\n', '\u200B').maxOf { it.length }

@Composable
internal fun isTight(text: String, room: Int = 14): Boolean {
    val scale = LocalDensity.current.fontScale
    return remember(text, scale) { longestPart(text) * scale > room }
}

@Composable
internal fun isLong(text: String?, room: Int = 19): Boolean = text != null && text.length * LocalDensity.current.fontScale > room

@Composable
internal fun headSize(text: String, size: Float, room: Int = 13): Float {
    val scale = LocalDensity.current.fontScale
    return remember(text, scale) { (size * room / (longestPart(text) * scale).coerceAtLeast(room.toFloat())).coerceAtLeast(size * .55f) }
}

@Composable
internal fun Txt(
    text: String,
    size: Float,
    modifier: Modifier = Modifier,
    weight: Int = 500,
    color: Color = Color.White,
    spacing: Float = 0f,
    lines: Int = 1,
    line: Float = 0f,
    align: TextAlign = TextAlign.Left,
    tabular: Boolean = false,
    shadow: Boolean = false,
    onOverflow: ((Boolean) -> Unit)? = null,
) {
    BasicText(
        text, modifier,
        style = TextStyle(
            color = color, fontFamily = InterFamily, fontSize = size.sp, fontWeight = FontWeight(weight), letterSpacing = spacing.em,
            lineHeight = if (line > 0f) (size * line).sp else TextUnit.Unspecified, textAlign = align, textDirection = TextDirection.Content,
            fontFeatureSettings = if (tabular) "tnum" else null,
            shadow = if (shadow) TextShadow else null,
        ),
        maxLines = lines, overflow = TextOverflow.Ellipsis,
        onTextLayout = onOverflow?.let { report -> { result -> report(result.hasVisualOverflow) } },
    )
}

@Composable
internal fun Glyph(icon: ImageVector, size: Dp = 24.dp, color: Color = Color.White, modifier: Modifier = Modifier, label: String? = null) {
    Image(icon, label, modifier.size(size), colorFilter = ColorFilter.tint(color))
}

@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.press(scale: Float = .94f, onLong: (() -> Unit)? = null, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s = animateFloatAsState(if (pressed) scale else 1f, spring(dampingRatio = .6f, stiffness = 520f), label = "press")
    graphicsLayer { scaleX = s.value; scaleY = s.value }
        .combinedClickable(source, null, role = Role.Button, onLongClick = onLong, onClick = onClick)
}

internal fun Modifier.slider(label: String, value: () -> Float, onSet: (Float) -> Unit): Modifier = semantics {
    contentDescription = label
    progressBarRangeInfo = ProgressBarRangeInfo(value().coerceIn(0f, 1f), 0f..1f)
    setProgress { onSet(it.coerceIn(0f, 1f)); true }
}

internal fun Modifier.switchable(on: Boolean): Modifier = semantics {
    role = Role.Switch
    toggleableState = ToggleableState(on)
}

@Composable
internal fun titleOf(card: VideoCard): String = if (card.videoId.isBlank()) card.title else shownTitle(card)

@Composable
internal fun picturesOf(card: VideoCard): List<String?> {
    val plain = remember(card) { card.pictures() }
    if (card.videoId.isBlank()) return plain
    val shown = shownImages(card, true, 960, 540)
    return if (shown.size > 1) shown else plain
}

@Composable
internal fun WhiteButton(label: String, icon: ImageVector? = null, modifier: Modifier = Modifier, height: Dp = 50.dp, onClick: () -> Unit) {
    Row(
        modifier.press(onClick = onClick).heightIn(min = height).background(Color.White, CircleShape).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (icon != null) Glyph(icon, 18.dp, Ink)
        Txt(label, 16f, Modifier.padding(vertical = 4.dp), weight = 700, color = Ink, lines = 2, align = TextAlign.Center)
    }
}

@Composable
internal fun GlassButton(label: String, icon: ImageVector? = null, modifier: Modifier = Modifier, height: Dp = 50.dp, onClick: () -> Unit) {
    Row(
        modifier.press(onClick = onClick).heightIn(min = height).background(Color.White.copy(alpha = .16f), CircleShape).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (icon != null) Glyph(icon, 18.dp)
        Txt(label, 16f, weight = 700)
    }
}

@Composable
internal fun RoundButton(icon: ImageVector, label: String, size: Dp = 44.dp, glyph: Dp = 20.dp, on: Boolean = false, fill: Color = Color(0xBF282828), onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) Color.White else fill, tween(250), label = "round")
    Box(Modifier.press(.88f, onClick = onClick).size(size).background(bg, CircleShape), contentAlignment = Alignment.Center) {
        Glyph(icon, glyph, if (on) Ink else Color.White, label = label)
    }
}

@Composable
internal fun Pill(label: String, icon: ImageVector? = null, on: Boolean = false, height: Dp = 36.dp, fill: Color = Chip, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) Color.White else fill, tween(250), label = "pill")
    val fg = if (on) Ink else Color.White
    Row(
        Modifier.press(onClick = onClick).heightIn(min = height).background(bg, CircleShape).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (icon != null) Glyph(icon, 19.dp, fg)
        if (label.isNotBlank()) Txt(label, 13.5f, weight = 600, color = fg, tabular = true)
    }
}

@Composable
internal fun Chips(labels: List<String>, selected: Int, contentPadding: PaddingValues, onSelect: (Int) -> Unit) {
    LazyRow(contentPadding = contentPadding, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(labels) { i, label ->
            val on = i == selected
            val bg by animateColorAsState(if (on) Color.White else Color.White.copy(alpha = .12f), tween(250), label = "chip")
            val s = animateFloatAsState(if (on) 1.04f else 1f, spring(.5f, 420f), label = "chipS")
            Box(
                Modifier
                    .graphicsLayer { scaleX = s.value; scaleY = s.value }
                    .press { onSelect(i) }
                    .semantics { this.selected = on }
                    .heightIn(min = 38.dp)
                    .background(bg, CircleShape)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(label, 14f, weight = 700, color = if (on) Ink else Color.White) }
        }
    }
}

@Composable
internal fun Thumb(card: VideoCard, modifier: Modifier = Modifier, radius: Dp = 16.dp, large: Boolean = false, shade: Boolean = false) {
    Box(modifier.clip(RoundedCornerShape(radius)).background(AppColors.SurfaceRaised)) {
        RemoteImage(
            if (large) picturesOf(card) else if (card.videoId.isBlank()) listOf(card.thumbnailUrl) else shownImages(card, true, 480, 270), null, Modifier.fillMaxSize(),
            decodeWidth = if (large) 960 else 480, decodeHeight = if (large) 540 else 270, minWidth = if (large) 400 else 0,
        )
        if (shade) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .35f to Color.Transparent, 1f to Color(0xE6050505))))
        Badge(card, Modifier.align(Alignment.BottomEnd).padding(8.dp), hidden = shade)
        if (card.progress > 0f) Progress(card.progress, Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp))
    }
}

@Composable
internal fun Progress(value: Float, modifier: Modifier) {
    Box(modifier.background(Color.White.copy(alpha = .28f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(value.coerceIn(0f, 1f)).background(AppColors.Accent))
    }
}

@Composable
private fun Badge(card: VideoCard, modifier: Modifier, hidden: Boolean) {
    if (hidden) return
    when {
        card.isLive -> Box(modifier.background(AppColors.Accent, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
            Txt(stringResource(R.string.toob_live).uppercase(), 10.5f, weight = 800, spacing = .06f)
        }
        card.duration != null -> Box(modifier.background(Color(0xCC050505), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
            Txt(card.duration, 11.5f, weight = 700, tabular = true)
        }
    }
}

internal fun VideoCard.pictures(): List<String?> {
    val sharp = if (browseId == null) "https://i.ytimg.com/vi/$videoId/hq720.jpg" else null
    return (listOf(sharp, thumbnailUrl) + backdropUrls.filter { "/maxresdefault" !in it }).filterNotNull().distinct()
}

internal fun VideoCard.subtitle() = listOfNotNull(channel.takeIf { it.isNotBlank() }, meta).joinToString(" · ")

@Composable
private fun MetaTxt(text: String, size: Float, lines: Int = 1, line: Float = 0f) {
    FittedText(remember(text) { text.split(" · ") }, " · ", Modifier.padding(top = if (size > 12.5f || lines > 1) 4.dp else 3.dp)) { shown, fit, onCut ->
        Txt(shown, size, fit, color = Faint, lines = lines, line = line, onOverflow = onCut)
    }
}

@Composable
internal fun RowCard(card: VideoCard, width: Dp, index: Int, actions: CardActions) {
    Column(Modifier.width(width).rise(index, 6).press(.97f, onLong = { actions.menu(card) }) { actions.open(card) }) {
        Thumb(card, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Txt(titleOf(card), 14.5f, Modifier.padding(top = 9.dp), weight = 700, lines = 2, line = 1.25f, spacing = -.01f)
        MetaTxt(card.subtitle(), 12.5f)
    }
}

@Composable
internal fun TallCard(card: VideoCard, modifier: Modifier, actions: CardActions) {
    Box(modifier.press(.97f, onLong = { actions.menu(card) }) { actions.open(card) }) {
        Thumb(card, Modifier.fillMaxWidth().aspectRatio(9f / 15f), radius = 18.dp, shade = true)
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Txt(card.title, 14.5f, weight = 800, lines = 3, line = 1.2f, spacing = -.02f)
            if (!card.meta.isNullOrBlank()) Txt(card.meta, 11.5f, Modifier.padding(top = 4.dp), color = Color.White.copy(alpha = .75f), weight = 600)
        }
    }
}

@Composable
internal fun FeedCard(card: VideoCard, index: Int, actions: CardActions) {
    Column(Modifier.fillMaxWidth().rise(index, 6).press(.98f, onLong = { actions.menu(card) }) { actions.open(card) }) {
        Thumb(card, Modifier.fillMaxWidth().aspectRatio(16f / 9f), radius = 14.dp, large = true)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(LocalFace.current(card), card.channel.ifBlank { card.title }, 36.dp)
            Column(Modifier.weight(1f)) {
                Txt(titleOf(card), 16.5f, weight = 800, lines = 2, line = 1.22f, spacing = -.02f)
                MetaTxt(card.subtitle(), 13f)
            }
            Box(Modifier.press(.85f) { actions.menu(card) }.size(44.dp), contentAlignment = Alignment.TopCenter) { Glyph(LookIcons.vertical, 18.dp, label = stringResource(R.string.toob_btn_more), modifier = Modifier.padding(top = 2.dp)) }
        }
    }
}

@Composable
internal fun ListCard(title: String, sub: String, image: @Composable (Modifier) -> Unit, modifier: Modifier = Modifier, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().press(.98f, onLong = onLong, onClick = onClick), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        image(Modifier.width(158.dp).aspectRatio(16f / 9f))
        Column(Modifier.weight(1f)) {
            Txt(title, 14.5f, weight = 700, lines = 3, line = 1.25f, spacing = -.01f)
            MetaTxt(sub, 12.5f, lines = 2, line = 1.35f)
        }
    }
}

private val AvatarColors = listOf(0xFFB4632A, 0xFF2563EB, 0xFF7C3AED, 0xFF0E9F6E, 0xFFBE185D, 0xFF0891B2).map { Color(it) }

@Composable
internal fun Avatar(url: String?, name: String, size: Dp) {
    val color = AvatarColors[Math.floorMod(name.hashCode(), AvatarColors.size)]
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Txt(name.trim().take(1).uppercase(), size.value * .42f, weight = 800)
        if (!url.isNullOrBlank()) RemoteImage(listOf(url), null, Modifier.fillMaxSize(), placeholder = Color.Transparent, decodeWidth = 160, decodeHeight = 160)
    }
}

@Composable
internal fun RowTitle(title: String, modifier: Modifier = Modifier) {
    Txt(title, 22f, modifier.padding(horizontal = 20.dp), weight = 900, spacing = -.045f)
}

@Composable
internal fun Notice(title: String, body: String?, button: String?, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(title, 26f, Modifier.staggerIn(0), weight = 900, spacing = -.045f, lines = 3, line = 1.1f, align = TextAlign.Center)
        if (body != null) Txt(body, 15f, Modifier.padding(top = 10.dp).staggerIn(80), color = Dim, lines = 5, line = 1.45f, align = TextAlign.Center)
        if (button != null) WhiteButton(button, modifier = Modifier.padding(top = 22.dp).staggerIn(160), onClick = onClick)
    }
}

@Composable
internal fun LoadingFeed(modifier: Modifier = Modifier, columns: Int = 1) {
    val pulse = watch.toob.tv.redesign.ui.rememberPulseState(900)
    val gap = if (columns > 1) 12.dp else 0.dp
    val shape = if (columns > 1) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp)
    Column(modifier.padding(horizontal = gap).graphicsLayer { alpha = .45f + .4f * pulse.value }) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(columns) {
                    Column(Modifier.weight(1f).padding(bottom = 22.dp)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color(0xFF212121), shape))
                        Row(Modifier.padding(start = 12.dp, end = 40.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(36.dp).background(Color(0xFF212121), CircleShape))
                            Column(Modifier.weight(1f)) {
                                Box(Modifier.fillMaxWidth().height(14.dp).background(Color(0xFF212121), CircleShape))
                                Spacer(Modifier.height(8.dp))
                                Box(Modifier.fillMaxWidth(.6f).height(12.dp).background(Color(0xFF1B1B1B), CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal class CardActions(val open: (VideoCard) -> Unit, val menu: (VideoCard) -> Unit)

@Composable
internal fun NearEnd(index: Int, total: Int, onEnd: () -> Unit) {
    if (index == (total - 4).coerceAtLeast(0)) LaunchedEffect(total) { onEnd() }
}
