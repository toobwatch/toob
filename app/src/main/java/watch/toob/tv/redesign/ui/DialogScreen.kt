@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.tv.R
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import watch.toob.tv.redesign.dialog.DialogLevel
import watch.toob.tv.redesign.dialog.DialogRow
import watch.toob.tv.redesign.dialog.DialogUiState
import watch.toob.tv.redesign.dialog.LevelKind
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val DlgBg = Color(0xFF121214)
private val DlgRed = Color(0xFFE50914)
internal const val DIALOG_PANEL_DP = 460f
private val PanelW = DIALOG_PANEL_DP.dp
private val TextStep = 140.dp

private class DialogFocus {
    val focus = mutableStateMapOf<Long, Int>()
    val scroll = mutableStateMapOf<Long, Float>()
    val textMax = HashMap<Long, Float>()
    val parents = HashMap<Long, String?>()
    val levels = HashMap<Long, DialogLevel>()
    var depth = 0
    var dir = 1
    var lastId = -1L
}

@Composable
fun ToobDialogScreen(state: DialogUiState, onActivate: (rowIndex: Int) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    val mem = remember { DialogFocus() }
    val focusReq = remember { FocusRequester() }
    val intro = remember { Animatable(0f) }
    val pxPerDp = LocalDensity.current.density

    val levels = state.levels
    val cur = levels.lastOrNull()
    levels.forEachIndexed { i, l ->
        mem.levels[l.id] = l
        mem.parents[l.id] = if (i > 0) levels[i - 1].title else null
    }
    if (cur != null && cur.id != mem.lastId) {
        mem.dir = if (levels.size >= mem.depth) 1 else -1
        mem.depth = levels.size
        mem.lastId = cur.id
    }

    LaunchedEffect(Unit) {
        focusReq.requestFocus()
        intro.animateTo(1f, tween(220, easing = Smooth))
    }

    fun focusOf(l: DialogLevel) = (mem.focus[l.id] ?: l.initialFocus).coerceIn(0, max(0, l.rows.lastIndex))

    fun handle(e: KeyEvent): Boolean {
        val k = e.key
        val l = state.levels.lastOrNull() ?: return false
        val isBack = k == Key.Back || k == Key.Escape
        val handled = isBack || k == Key.DirectionUp || k == Key.DirectionDown || k == Key.DirectionLeft ||
            k == Key.DirectionRight || k.isEnter() || k == Key.PageUp || k == Key.PageDown || k == Key.ChannelUp || k == Key.ChannelDown
        if (!handled) return false
        if (e.type != KeyEventType.KeyDown) return e.type == KeyEventType.KeyUp
        if (k.isEnter() && e.nativeKeyEvent.repeatCount > 0) return true
        val page = k == Key.PageUp || k == Key.ChannelUp || k == Key.PageDown || k == Key.ChannelDown
        val dirDown = k == Key.DirectionDown || k == Key.PageDown || k == Key.ChannelDown
        when (l.kind) {
            LevelKind.TEXT -> when {
                isBack || k == Key.DirectionLeft -> onBack()
                k == Key.DirectionUp || k == Key.DirectionDown || page -> {
                    val step = TextStep.value * pxPerDp * (if (page) 3f else 1f) * (if (dirDown) 1f else -1f)
                    val maxS = mem.textMax[l.id] ?: 0f
                    mem.scroll[l.id] = ((mem.scroll[l.id] ?: 0f) + step).coerceIn(0f, maxS)
                }
            }
            LevelKind.CONFIRM -> {
                val f = focusOf(l)
                when {
                    isBack -> onBack()
                    k == Key.DirectionLeft -> mem.focus[l.id] = max(0, f - 1)
                    k == Key.DirectionRight -> mem.focus[l.id] = min(l.rows.lastIndex, f + 1)
                    k.isEnter() -> if (l.rows.isNotEmpty()) onActivate(f)
                }
            }
            else -> {
                val f = focusOf(l)
                val last = l.rows.lastIndex
                when {
                    isBack || k == Key.DirectionLeft -> onBack()
                    k == Key.DirectionUp -> mem.focus[l.id] = max(0, f - 1)
                    k == Key.DirectionDown -> mem.focus[l.id] = min(max(0, last), f + 1)
                    page -> mem.focus[l.id] = (f + if (dirDown) 7 else -7).coerceIn(0, max(0, last))
                    k.isEnter() -> if (l.rows.isNotEmpty()) onActivate(f)
                    k == Key.DirectionRight -> if (l.rows.getOrNull(f) is DialogRow.Drill) onActivate(f)
                }
            }
        }
        return true
    }

    val context = LocalContext.current
    fun speak(): String? {
        val l = state.levels.lastOrNull() ?: return null
        val row = l.rows.getOrNull(focusOf(l))
        return when (l.kind) {
            LevelKind.TEXT -> spokenText(l.title, l.text)
            LevelKind.CONFIRM -> spokenText(row?.title, l.title, l.text)
            else -> spokenText(row?.title, row?.let { stateOf(it, context) }, row?.let(::subOf), l.title)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(focusReq)
            .focusable()
            .spoken(::speak)
            .onPreviewKeyEvent { handle(it) }
    ) {
        if (state.dimBackground.value) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = intro.value * 0.7f; compositingStrategy = CompositingStrategy.ModulateAlpha }.background(Color.Black))
        }
        if (cur == null) return@Box

        val panelAlpha = animateFloatAsState(if (cur.kind == LevelKind.CONFIRM) 0.22f else 1f, tween(200), label = "dlgPanelAlpha")
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = intro.value
                    translationX = (1f - intro.value) * 40.dp.toPx()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(PanelW)
                    .fillMaxHeight()
                    .baked(scale = 1f, key = "dlgPanel2", alpha = { panelAlpha.value }) {
                        val glow = 14.dp.toPx()
                        drawRect(
                            Brush.horizontalGradient(0f to Color(0x00000000), 1f to Color(0x59000000), startX = 0f, endX = glow),
                            size = Size(glow, size.height),
                        )
                        drawRect(DlgBg, topLeft = Offset(glow, 0f), size = Size(size.width - glow, size.height))
                        drawRect(Color.White.copy(alpha = 0.14f), topLeft = Offset(glow, 0f), size = Size(1.dp.toPx().coerceAtLeast(1f), size.height))
                    }
            )
            LightCrossfade(targetState = cur.id, animationSpec = tween(200), modifier = Modifier.fillMaxSize(), label = "dlgLevel") { id ->
                val level = state.levels.firstOrNull { it.id == id } ?: mem.levels[id]
                if (level != null) {
                    LevelView(level, mem, mem.parents[id], mem.dir)
                }
            }
        }
    }
}

@Composable
private fun LevelView(level: DialogLevel, mem: DialogFocus, parent: String?, dir: Int) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(220, easing = Smooth)) }
    if (level.kind == LevelKind.CONFIRM) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ConfirmCard(level, (mem.focus[level.id] ?: level.initialFocus), enter.let { { it.value } })
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .width(PanelW)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = (1f - enter.value) * 28.dp.toPx() * dir
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
        ) {
            PanelLevel(level, mem, parent)
        }
    }
}

private fun titleSize(s: String, scale: Float): Int {
    val n = (s.length * scale).roundToInt()
    return if (n <= 10) 34 else if (n <= 14) 30 else if (n <= 19) 26 else if (n <= 25) 23 else if (n <= 56) 20 else 17
}

@Composable
private fun PanelLevel(level: DialogLevel, mem: DialogFocus, parent: String?) {
    val isText = level.kind == LevelKind.TEXT
    val focus = (mem.focus[level.id] ?: level.initialFocus).coerceIn(0, max(0, level.rows.lastIndex))
    val textScroll = mem.scroll[level.id] ?: 0f
    val scroll = remember { Animatable(0f) }
    val maxScroll = remember { mutableIntStateOf(0) }
    val cueCount = remember { mutableIntStateOf(0) }
    val sz = titleSize(level.title, LocalDensity.current.fontScale)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 42.dp, end = 28.dp, top = 44.dp).fillMaxWidth()) {
            Text(
                level.breadcrumb.ifEmpty { level.kicker ?: stringResource(R.string.toob_dialog_root) }.uppercase(),
                color = DlgRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.height(13.dp * textRoom()),
            )
            Text(
                level.title, color = Color.White, fontSize = sz.sp, fontWeight = FontWeight.Black,
                letterSpacing = (if (sz <= 23) -0.03f else -0.045f).em(sz),
                lineHeight = (sz * 1.18f).sp,
                maxLines = if (sz <= 20) 2 else 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, end = 50.dp),
            )
        }
        val counter = when {
            isText && maxScroll.intValue > 0 -> "${((scroll.value / maxScroll.intValue) * 100).toInt().coerceIn(0, 100)} %"
            !isText && level.rows.size > 8 -> "${focus + 1} / ${level.rows.size}"
            else -> ""
        }
        if (counter.isNotEmpty()) {
            Text(
                counter, color = Color(0x8CFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 28.dp, top = 23.dp),
            )
        }

        Box(
            Modifier
                .padding(start = 24.dp, end = 24.dp, top = 120.dp)
                .fillMaxWidth()
                .height(370.dp)
                .clipToBounds()
        ) {
            if (isText) {
                TextBody(level, mem, textScroll, scroll, maxScroll)
            } else {
                RowsBody(level, focus, scroll, maxScroll)
            }
            Box(
                Modifier.fillMaxWidth().height(11.dp).baked(scale = 0.5f, key = "dlgFadeTop") {
                    drawRect(Brush.verticalGradient(listOf(DlgBg, Color(0x00121214))))
                }
            )
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(22.dp).baked(scale = 0.5f, key = "dlgFadeBottom") {
                    drawRect(Brush.verticalGradient(listOf(Color(0x00121214), DlgBg)))
                }
            )
        }

        if (maxScroll.intValue > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp, top = 126.dp)
                    .width(3.dp)
                    .height(345.dp)
                    .drawBehind {
                        val r = CornerRadius(1.5.dp.toPx())
                        drawRoundRect(Color.White.copy(alpha = 0.14f), cornerRadius = r)
                        val total = 370.dp.toPx() + maxScroll.intValue
                        val th = max(30.dp.toPx(), size.height * 370.dp.toPx() / total)
                        val y = (size.height - th) * (scroll.value / maxScroll.intValue).coerceIn(0f, 1f)
                        drawRoundRect(Color.White.copy(alpha = 0.8f), Offset(0f, y), Size(size.width, th), r)
                    }
            )
        }

        val backTo = stringResource(R.string.toob_dialog_back_to)
        val closeHint = stringResource(R.string.toob_dialog_close)
        Text(
            buildAnnotatedString {
                if (parent != null) {
                    append(backTo)
                    withStyle(SpanStyle(color = Color(0xB3FFFFFF), fontWeight = FontWeight.Bold)) { append(parent) }
                } else {
                    append(closeHint)
                }
            },
            color = Color(0x73FFFFFF), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 42.dp, end = 28.dp, bottom = 24.dp),
        )
    }
}

private const val LONG_BUTTON = 12
private const val LONG_QUESTION = 40

private fun Float.em(sizeSp: Int) = (this * sizeSp).sp

private val ContentTop = 8.dp

private const val NEAR_ROWS = 9
private const val WARM_ROWS = 24
private const val JUMP_ROWS = 8
private const val WARM_DELAY_MS = 320L
private const val SURE_TITLE = 30
private const val SURE_SUB = 45
private const val SUB_LINES = 6
private const val PATH_LINES = 6
private const val SIMPLE_SCRIPTS_END = '\u0530'
private val RowGap = 4.dp
private val RowMinH = 42.dp
private val RowPadX = 10.dp
private val RowPadY = 7.dp
private val RowSubTop = 2.5.dp
private val RowSpacing = 10.dp
private val DotSize = 9.dp
private val RowsW = PanelW - 48.dp - 16.dp

private val RowTitleStyle = TextStyle(fontFamily = InterFamily, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
private val RowTitleBold = RowTitleStyle.copy(fontWeight = FontWeight.Bold)
private val RowSubStyle = TextStyle(fontFamily = InterFamily, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)

private fun titleLines(row: DialogRow) = if ('\n' in row.title) PATH_LINES else 2

private fun titleStyle(row: DialogRow) = if (row is DialogRow.Choice && row.selected) RowTitleBold else RowTitleStyle

private fun subOf(row: DialogRow): String? = when (row) {
    is DialogRow.Drill -> row.value?.takeIf { it.isNotEmpty() } ?: row.description
    else -> row.description
}?.takeIf { it.isNotEmpty() }

private fun stateOf(row: DialogRow, context: Context): String? = when (row) {
    is DialogRow.Switch -> context.getString(if (row.checked) R.string.toob_on else R.string.toob_off)
    is DialogRow.Check -> context.getString(if (row.checked) R.string.toob_on else R.string.toob_off)
    is DialogRow.Choice -> if (row.selected) context.getString(R.string.toob_speak_selected) else null
    is DialogRow.Drill, is DialogRow.Action -> null
}

private fun markWidth(row: DialogRow): Dp = when (row) {
    is DialogRow.Drill -> 15.dp
    is DialogRow.Switch -> 36.dp
    is DialogRow.Choice -> if (row.selected) 19.dp else 0.dp
    is DialogRow.Check -> 19.dp
    is DialogRow.Action -> 0.dp
}

private class RowSpans(val tops: FloatArray, val heights: FloatArray) {
    val stamp = tops.contentHashCode() * 31 + heights.contentHashCode()
    val total = if (tops.isEmpty()) 0f else tops.last() + heights.last()
}

private class RowRuler(private val measurer: TextMeasurer, private val density: Density) {
    private val known = HashMap<String, Int>()

    fun spans(rows: List<DialogRow>): RowSpans = with(density) {
        val gap = RowGap.roundToPx()
        val tops = FloatArray(rows.size)
        val heights = FloatArray(rows.size)
        var y = 0f
        rows.forEachIndexed { i, row ->
            tops[i] = y
            heights[i] = heightOf(row).toFloat()
            y += heights[i] + gap
        }
        RowSpans(tops, heights)
    }

    private fun Density.heightOf(row: DialogRow): Int {
        val mark = markWidth(row)
        val dot = if (row.mark != null) DotSize.roundToPx() + RowSpacing.roundToPx() else 0
        val used = RowPadX.roundToPx() * 2 + dot + if (mark > 0.dp) mark.roundToPx() + RowSpacing.roundToPx() else 0
        val width = (RowsW.roundToPx() - used - 2).coerceAtLeast(1)
        val sub = subOf(row)
        val text = textHeight(row.title, titleStyle(row), width, titleLines(row), SURE_TITLE) +
            if (sub != null) RowSubTop.roundToPx() + textHeight(sub, RowSubStyle, width, SUB_LINES, SURE_SUB) else 0
        return max(RowMinH.roundToPx(), text + RowPadY.roundToPx() * 2)
    }

    private fun textHeight(text: String, style: TextStyle, width: Int, maxLines: Int, sure: Int): Int {
        val simple = text.length * density.fontScale <= sure && text.all { it < SIMPLE_SCRIPTS_END && it >= ' ' }
        val shown = if (simple) "Ag" else text
        return known.getOrPut("${style.hashCode()}/$width/$shown") {
            measurer.measure(shown, style, overflow = TextOverflow.Ellipsis, maxLines = maxLines, constraints = Constraints(maxWidth = width)).size.height
        }
    }
}

@Composable
private fun RowsBody(level: DialogLevel, focus: Int, scroll: Animatable<Float, *>, maxScroll: MutableIntState) {
    val rows = level.rows
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val ruler = remember(measurer, density) { RowRuler(measurer, density) }
    val spans = remember(ruler, rows) { ruler.spans(rows) }
    val spansNow = rememberUpdatedState(spans)
    var vh by remember { mutableIntStateOf(0) }
    val pillTop = remember { Animatable(0f) }
    val pillH = remember { Animatable(0f) }
    var placed by remember(level.id) { mutableIntStateOf(0) }
    var reach by remember(level.id) { mutableIntStateOf(NEAR_ROWS) }
    var settled by remember(level.id) { mutableIntStateOf(focus) }
    val d = density.density

    LaunchedEffect(focus, spans.stamp, vh, rows.size) {
        if (rows.isEmpty() || vh <= 0 || focus !in rows.indices) return@LaunchedEffect
        val top = spans.tops[focus]
        val h = spans.heights[focus]
        val topPx = ContentTop.value * d
        val maxS = max(0f, spans.total + topPx + 22f * d - vh)
        maxScroll.intValue = maxS.toInt()
        val m = 50f * d
        val yTop = top + topPx
        var s = scroll.value
        if (placed == 0 && maxS > 0f && focus > 0) {
            s = yTop + h / 2 - vh / 2f
        } else {
            if (yTop - s < m) s = yTop - m
            if (yTop + h - s > vh - m) s = yTop + h - vh + m
        }
        s = s.coerceIn(0f, maxS)
        if (placed == 0) {
            pillTop.snapTo(top); pillH.snapTo(h); scroll.snapTo(s)
            placed = 1
        } else {
            coroutineScope {
                launch { pillTop.animateTo(top, tween(260, easing = Smooth)) }
                launch { pillH.animateTo(h, tween(260, easing = Smooth)) }
                launch { scroll.animateTo(s, tween(300, easing = Smooth)) }
            }
        }
        settled = focus
    }
    LaunchedEffect(level.id) {
        delay(WARM_DELAY_MS)
        while (reach < WARM_ROWS && reach < rows.size) {
            withFrameNanos { }
            reach++
        }
    }

    val from = (settled.coerceIn(focus - JUMP_ROWS, focus) - reach).coerceAtLeast(0)
    val to = (settled.coerceIn(focus, focus + JUMP_ROWS) + reach).coerceAtMost(rows.lastIndex)

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { vh = it.height }
    ) {
        Layout(
            content = {
                for (i in from..to) key(i) {
                    DialogRowView(
                        rows[i],
                        {
                            val pt = pillTop.value
                            val ph = pillH.value
                            val now = spansNow.value
                            val h = now.heights.getOrElse(i) { 0f }
                            if (placed != 1 || h <= 0f || ph <= 0f) 0f
                            else ((min(now.tops[i] + h, pt + ph) - max(now.tops[i], pt)) / h).coerceIn(0f, 1f)
                        },
                    )
                }
            },
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .graphicsLayer { translationY = ContentTop.toPx() - scroll.value }
                .drawBehind {
                    if (pillH.value > 0f && placed == 1) {
                        val pad = 4.dp.toPx()
                        drawRoundRect(
                            Color.White,
                            topLeft = Offset(-pad, pillTop.value),
                            size = Size(size.width + 2 * pad, pillH.value),
                            cornerRadius = CornerRadius(9.dp.toPx()),
                        )
                    }
                },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val placeables = measurables.mapIndexed { n, row -> row.measure(Constraints.fixed(width, spans.heights[from + n].toInt())) }
            layout(width, spans.total.toInt()) {
                placeables.forEachIndexed { n, row -> row.place(0, spans.tops[from + n].toInt()) }
            }
        }
    }
}

@Composable
private fun TextBody(
    level: DialogLevel, mem: DialogFocus, target: Float,
    scroll: Animatable<Float, *>, maxScroll: MutableIntState,
) {
    var vh by remember { mutableIntStateOf(0) }
    var contentH by remember { mutableIntStateOf(0) }
    val d = LocalDensity.current.density
    val maxS = max(0f, contentH + ContentTop.value * d + 22f * d - vh)
    mem.textMax[level.id] = maxS
    LaunchedEffect(maxS) { maxScroll.intValue = maxS.toInt() }
    LaunchedEffect(target, maxS) {
        scroll.animateTo(target.coerceIn(0f, maxS), tween(300, easing = Smooth))
    }
    val paragraphs = remember(level.text) { level.text.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() } }
    Box(Modifier.fillMaxSize().onSizeChanged { vh = it.height }) {
        Column(
            Modifier
                .padding(start = 18.dp, end = 10.dp)
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .graphicsLayer { translationY = ContentTop.toPx() - scroll.value }
                .onSizeChanged { contentH = it.height },
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            paragraphs.forEach { p ->
                Text(p, color = Color(0xCCFFFFFF), fontSize = 13.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun DialogRowView(row: DialogRow, cover: () -> Float) {
    val destructive = row is DialogRow.Action && row.destructive
    val selected = (row is DialogRow.Choice && row.selected)
    val baseTitle = when {
        destructive -> Color(0xFFFF6B72)
        selected -> Color.White
        else -> Color(0xBDFFFFFF)
    }
    val focTitle = if (destructive) Color(0xFFC40812) else Color.Black
    val sub = subOf(row)

    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = RowPadX, vertical = RowPadY),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowSpacing),
    ) {
        row.mark?.let { Box(Modifier.size(DotSize).background(Color(it), RoundedCornerShape(50))) }
        Column(Modifier.weight(1f)) {
            BasicText(
                row.title,
                style = titleStyle(row),
                maxLines = titleLines(row), overflow = TextOverflow.Ellipsis,
                color = ColorProducer { lerp(baseTitle, focTitle, cover()) },
            )
            if (sub != null) {
                BasicText(
                    sub,
                    style = RowSubStyle,
                    maxLines = SUB_LINES, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = RowSubTop),
                    color = ColorProducer { lerp(Color(0x85FFFFFF), Color(0x99000000), cover()) },
                )
            }
        }
        when (row) {
            is DialogRow.Drill -> Box(Modifier.size(15.dp).drawBehind { drawChevron(lerp(Color.White.copy(alpha = 0.5f), Color.Black.copy(alpha = 0.8f), cover())) })
            is DialogRow.Switch -> ToggleView(row.checked, cover)
            is DialogRow.Choice -> if (row.selected) Box(Modifier.size(19.dp).drawBehind { drawCheck(lerp(Color.White, Color.Black, cover()), 1.5.dp.toPx()) })
            is DialogRow.Check -> BoxView(row.checked, cover)
            is DialogRow.Action -> {}
        }
    }
}

private fun DrawScope.drawChevron(c: Color) {
    val s = size.width / 24f
    val p = Path().apply { moveTo(9 * s, 5 * s); lineTo(16 * s, 12 * s); lineTo(9 * s, 19 * s) }
    drawPath(p, c, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawCheck(c: Color, w: Float) {
    val s = size.width / 24f
    val p = Path().apply { moveTo(4.5f * s, 12.5f * s); lineTo(9.5f * s, 17.5f * s); lineTo(19.5f * s, 6.5f * s) }
    drawPath(p, c, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun ToggleView(on: Boolean, cover: () -> Float) {
    val p = animateFloatAsState(if (on) 1f else 0f, tween(200, easing = Smooth), label = "dlgToggle")
    Box(
        Modifier.size(36.dp, 20.dp).drawBehind {
            val track = if (on) DlgRed else lerp(Color.White.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.28f), cover())
            drawRoundRect(track, cornerRadius = CornerRadius(10.dp.toPx()))
            drawCircle(Color.White, 7.5.dp.toPx(), Offset(10.dp.toPx() + 16.dp.toPx() * p.value, size.height / 2f))
        }
    )
}

@Composable
private fun BoxView(on: Boolean, cover: () -> Float) {
    Box(
        Modifier.size(19.dp).drawBehind {
            val r = CornerRadius(5.dp.toPx())
            if (on) {
                drawRoundRect(DlgRed, cornerRadius = r)
                drawCheck(Color.White, 1.7.dp.toPx())
            } else {
                val w = 1.5.dp.toPx()
                drawRoundRect(
                    lerp(Color.White.copy(alpha = 0.42f), Color.Black.copy(alpha = 0.4f), cover()),
                    topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), cornerRadius = r, style = Stroke(w),
                )
            }
        }
    )
}

@Composable
private fun ConfirmCard(level: DialogLevel, focusIdx: Int, enter: () -> Float) {
    val f = focusIdx.coerceIn(0, max(0, level.rows.lastIndex))
    val pill = remember { Animatable(f.toFloat()) }
    LaunchedEffect(f) { pill.animateTo(f.toFloat(), tween(260, easing = Smooth)) }
    Column(
        Modifier
            .graphicsLayer {
                val p = enter()
                alpha = p
                translationY = (1f - p) * 12.dp.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .width(450.dp)
            .background(Color(0xFF141416), RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(start = 30.dp, end = 30.dp, top = 28.dp, bottom = 26.dp)
    ) {
        Text(
            (level.kicker ?: level.breadcrumb.substringAfterLast("›").trim()).ifEmpty { stringResource(R.string.toob_dialog_confirm) }.uppercase(),
            color = DlgRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, maxLines = 1,
        )
        if (level.title.length > LONG_QUESTION) Text(level.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp, modifier = Modifier.padding(top = 8.dp), maxLines = 8, overflow = TextOverflow.Ellipsis)
        else Text(level.title, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, lineHeight = 36.sp, modifier = Modifier.padding(top = 5.dp), maxLines = 2)
        if (level.text.isNotEmpty()) {
            Text(level.text, color = Color(0xB8FFFFFF), fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 10.dp), maxLines = 5, overflow = TextOverflow.Ellipsis)
        }
        Row(
            Modifier
                .padding(top = 22.dp)
                .drawBehind {
                    val bw = 150.dp.toPx()
                    val gap = 10.dp.toPx()
                    drawRoundRect(
                        Color.White,
                        topLeft = Offset(pill.value * (bw + gap), 0f),
                        size = Size(bw, 42.dp.toPx()),
                        cornerRadius = CornerRadius(9.dp.toPx()),
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            level.rows.forEachIndexed { i, row ->
                val destructive = row is DialogRow.Action && row.destructive
                val baseC = if (destructive) Color(0xFFFF6B72) else Color(0xCCFFFFFF)
                val focC = if (destructive) Color(0xFFC40812) else Color.Black
                val long = LocalDensity.current.fontScale > 1f && row.title.length > LONG_BUTTON
                Box(
                    Modifier
                        .size(150.dp, 42.dp)
                        .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        row.title,
                        style = TextStyle(fontFamily = InterFamily, fontSize = if (long) 13.sp else 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        maxLines = 1,
                        color = ColorProducer { lerp(baseC, focC, (1f - abs(pill.value - i)).coerceIn(0f, 1f)) },
                    )
                }
            }
        }
        Text(stringResource(R.string.toob_dialog_confirm_hint), color = Color(0x66FFFFFF), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 13.dp))
    }
}
