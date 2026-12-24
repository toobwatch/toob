@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

internal val PageGlide = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val PagePop = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)
internal val Success = Color(0xFF2FAE5C)
internal val SuccessLight = Color(0xFF4CD07A)
internal val AccentLight = Color(0xFFFF5A62)
private const val FOCUS_MS = 350
private const val RING_MS = 2_000
private const val SMALLEST = 0.6f

internal object PageIcons {
    val connect by lazy { lineIcon("M6 3h6a1.8 1.8 0 0 1 1.8 1.8v14.4a1.8 1.8 0 0 1 -1.800 1.800H6a1.800 1.800 0 0 1 -1.800 -1.800V4.800a1.800 1.800 0 0 1 1.800 -1.800zM8.300 18h1.400M17 9.200a4.600 4.600 0 0 1 0 5.600M19.600 6.800a8.200 8.200 0 0 1 0 10.400", 0f, 2f) }
    val phone by lazy { lineIcon("M8 2.800h8a1.900 1.900 0 0 1 1.900 1.900v14.600a1.900 1.900 0 0 1 -1.900 1.900H8a1.900 1.900 0 0 1 -1.900 -1.900V4.700a1.900 1.900 0 0 1 1.900 -1.900zM10.800 18.200h2.400", 0f, 1.900f) }
    val tv by lazy { lineIcon("M4.500 5h15a1.700 1.700 0 0 1 1.700 1.700v9.100a1.700 1.700 0 0 1 -1.700 1.700h-15a1.700 1.700 0 0 1 -1.700 -1.700V6.700a1.700 1.700 0 0 1 1.700 -1.700zM8.500 20.500h7", 0f, 1.900f) }
    val fetch by lazy { lineIcon("M12 4v11M7.500 10.500L12 15l4.500 -4.500M4 14.500V19h16v-4.500", 0f, 2f) }
    val send by lazy { lineIcon("M12 15V4M7.500 8.500L12 4l4.500 4.500M4 14.500V19h16v-4.500", 0f, 2f) }
    val check by lazy { lineIcon("M5 12.500l4.500 4.500L19 7.500", 0f, 2.600f) }
    val cross by lazy { lineIcon("M6.500 6.500l11 11M17.500 6.500l-11 11", 0f, 2.400f) }
    val remove by lazy { lineIcon("M9 6h11a1 1 0 0 1 1 1v10a1 1 0 0 1 -1 1h-11l-6 -6zM12 9.500l5 5M17 9.500l-5 5", 0f, 2f) }
    val noWifi by lazy { lineIcon("M4 4l16 16M2.500 9.500a14 14 0 0 1 4.300 -2.700M10.500 5.700a14 14 0 0 1 11 3.800M5.700 13a9.500 9.500 0 0 1 4.500 -2.400M14.800 11a9.500 9.500 0 0 1 3.500 2M8.800 16.300a5 5 0 0 1 5.200 -.9M12 19.600v.01", 0f, 2f) }
    val hourglass by lazy { lineIcon("M6.500 3h11M6.500 21h11M7.500 3v3.200c0 2.300 4.500 4 4.500 5.800s-4.500 3.500 -4.500 5.800V21M16.500 3v3.200c0 2.300 -4.500 4 -4.500 5.800s4.500 3.500 4.500 5.800V21", 0f, 1.900f) }
    val broken by lazy { lineIcon("M12 3.500l9 16H3zM12 10v4.500M12 17v.01", 0f, 2f) }
}

internal object BellIcons {
    private const val BODY = "M6 16.500V11a6 6 0 0 1 12 0v5.500l1.600 1.600H4.400z"
    val on by lazy { lineIcon("${BODY}M10 20.600a2.200 2.200 0 0 0 4 0M3.200 8.200a8 8 0 0 1 2.600 -4.200M20.800 8.200a8 8 0 0 0 -2.600 -4.200", 1f, 1.500f) }
    val off by lazy { lineIcon("M8.200 6.400A6 6 0 0 1 18 11v4M16.500 18.100H4.400L6 16.500V11c0 -.6 .1 -1.200 .3 -1.800M10 20.600a2.200 2.200 0 0 0 4 0M4 4l16 16", 0f, 1.900f) }
}

internal class PageAction(val label: String, val run: () -> Unit)

@Composable
internal fun KeyPage(glow: Color, speak: () -> String?, onKey: (Key) -> Boolean, content: @Composable BoxScope.() -> Unit) {
    val focus = remember { FocusRequester() }
    val okPress = remember { OkPress(KeyHost()) }
    val pressed = remember { BooleanArray(1) }
    val latest = remember { arrayOf(onKey) }
    SideEffect { latest[0] = onKey }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        while (!focused) {
            delay(80)
            runCatching { focus.requestFocus() }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .baked(key = "page-${glow.value}") {
                drawRect(Brush.radialGradient(0f to glow.copy(alpha = 0.2f), 1f to Color.Transparent, center = Offset(size.width * 0.82f, 0f), radius = size.width * 0.62f))
                drawRect(Brush.radialGradient(0f to glow.copy(alpha = 0.11f), 1f to Color.Transparent, center = Offset(0f, size.height), radius = size.width * 0.5f))
            }
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .spoken(speak)
            .onPreviewKeyEvent { e ->
                val down = e.type == KeyEventType.KeyDown
                if (down && e.nativeKeyEvent.repeatCount == 0) pressed[0] = true
                if (down && !pressed[0]) true else okPress.handle(e, { OkMode.Once }) { latest[0](it) }
            },
        content = content,
    )
}

internal fun buttonKey(key: Key, at: Int, actions: List<PageAction>, select: (Int) -> Unit): Boolean {
    when {
        key == Key.DirectionLeft -> select((at - 1).coerceAtLeast(0))
        key == Key.DirectionRight -> select((at + 1).coerceAtMost(actions.lastIndex))
        key.isEnter() -> actions.getOrNull(at)?.run?.invoke()
        key == Key.DirectionUp || key == Key.DirectionDown -> Unit
        else -> return false
    }
    return true
}

@Composable
internal fun PageButtons(actions: List<PageAction>, selected: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEachIndexed { i, action -> PageButton(action.label, i == selected) }
    }
}

@Composable
private fun PageButton(label: String, focused: Boolean) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(FOCUS_MS, easing = PagePop), label = "pageButton")
    Box(
        Modifier
            .graphicsLayer { val s = 1f + 0.07f * f.value; scaleX = s; scaleY = s }
            .height(38.dp)
            .background(Color.White.copy(alpha = f.value.coerceIn(0f, 1f)), CircleShape)
            .padding(horizontal = 27.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (focused) Color.Black else AppColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
}

@Composable
internal fun PageKicker(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), color = Color(0xFF80808A), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.3.sp, modifier = modifier)
}

@Composable
internal fun PageTitle(text: String, size: Float, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Left, color: Color = Color.White) {
    Text(
        text, color = color, fontSize = size.sp, lineHeight = (size * 1.14f).sp, fontWeight = FontWeight.Black, letterSpacing = (-0.045f * size).sp,
        textAlign = align, modifier = modifier,
    )
}

@Composable
internal fun PageText(text: String, modifier: Modifier = Modifier, size: Float = 14f, color: Color = AppColors.TextSecondary, align: TextAlign = TextAlign.Left, weight: FontWeight = FontWeight.Medium) {
    Text(text, color = color, fontSize = size.sp, lineHeight = (size * 1.5f).sp, fontWeight = weight, textAlign = align, modifier = modifier)
}

internal fun boldPart(text: String, part: String): AnnotatedString = buildAnnotatedString {
    val at = text.indexOf(part)
    if (at < 0) {
        append(text)
        return@buildAnnotatedString
    }
    append(text.substring(0, at))
    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Color.White)) { append(part) }
    append(text.substring(at + part.length))
}

@Composable
internal fun FitHeight(modifier: Modifier = Modifier, centered: Boolean = false, content: @Composable () -> Unit) {
    Layout(
        content = { Column(horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) { content() } },
        modifier = modifier,
    ) { measurables, constraints ->
        var width = constraints.maxWidth
        var placed = measurables.first().measure(Constraints(maxWidth = width))
        var scale = 1f
        if (constraints.hasBoundedHeight && placed.height > constraints.maxHeight) scale = (constraints.maxHeight.toFloat() / placed.height).coerceIn(SMALLEST, 1f)
        val shownWidth = (placed.width * scale).roundToInt()
        val shownHeight = min((placed.height * scale).roundToInt(), constraints.maxHeight)
        width = if (centered) constraints.maxWidth else shownWidth.coerceAtLeast(constraints.minWidth)
        layout(width, shownHeight.coerceAtLeast(constraints.minHeight)) {
            val x = if (centered) (width - shownWidth) / 2 else 0
            placed.placeWithLayer(x, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

@Composable
internal fun WaitDots(modifier: Modifier = Modifier, size: Dp = 7.5.dp) {
    val move = rememberInfiniteTransition(label = "dots")
    val at = move.animateFloat(0f, 1f, infiniteRepeatable(tween(1_200, easing = LinearEasing)), label = "dotsAt")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(size * 0.55f)) {
        repeat(3) { i ->
            Box(
                Modifier
                    .size(size)
                    .graphicsLayer {
                        val v = ((at.value - i * 0.16f) % 1f + 1f) % 1f
                        alpha = 0.3f + 0.7f * (1f - kotlin.math.abs(v * 2f - 1f))
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    .background(AppColors.Accent, CircleShape)
            )
        }
    }
}

@Composable
internal fun BigSign(icon: ImageVector, color: Color, size: Dp, rings: Boolean, tint: Color = Color.White, modifier: Modifier = Modifier) {
    val pop = remember { Animatable(0.3f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, tween(700, easing = CubicBezierEasing(0.3f, 1.7f, 0.5f, 1f))) }
    val move = rememberInfiniteTransition(label = "rings")
    val out = move.animateFloat(0f, 1f, infiniteRepeatable(tween(RING_MS, easing = LinearEasing), RepeatMode.Restart), label = "ringsOut")
    Box(
        modifier
            .size(size)
            .drawBehind {
                if (rings) for (i in 0..1) {
                    val v = (out.value + i * 0.5f) % 1f
                    drawCircle(color.copy(alpha = 0.5f * (1f - v)), this.size.minDimension / 2f * (1f + 0.7f * v), style = Stroke(1.5.dp.toPx()))
                }
            }
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = ((pop.value - 0.3f) * 3f).coerceIn(0f, 1f) }
            .background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.48f)) }
}
