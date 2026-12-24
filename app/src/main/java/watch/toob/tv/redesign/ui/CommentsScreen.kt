package watch.toob.tv.redesign.ui

import android.os.SystemClock
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import watch.toob.tv.R
import watch.toob.tv.redesign.dialog.CommentCard
import watch.toob.tv.redesign.dialog.CommentsLevel
import watch.toob.tv.redesign.dialog.DialogUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val CmBg = Color(0xFF121214)
private val CmRed = Color(0xFFE50914)
private val CmPanelW = DIALOG_PANEL_DP.dp

private const val HOLD_MS = 520

@Composable
fun ToobCommentsScreen(
    state: DialogUiState,
    onReplies: (CommentsLevel, CommentCard) -> Unit,
    onLike: (CommentsLevel, CommentCard) -> Unit,
    onNearEnd: (CommentsLevel) -> Unit,
    onBack: () -> Unit,
) {
    val focusReq = remember { FocusRequester() }
    val intro = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    val bump = remember { Animatable(0f) }
    var holdJob by remember { mutableStateOf<Job?>(null) }
    var holdDone by remember { mutableStateOf(false) }
    var downSeen by remember { mutableStateOf(false) }
    val known = remember { HashMap<Long, CommentsLevel>() }
    state.comments.forEach { known[it.id] = it }
    val level = state.comments.lastOrNull()

    LaunchedEffect(Unit) {
        focusReq.requestFocus()
        intro.animateTo(1f, tween(300, easing = Smooth))
    }

    fun handle(e: KeyEvent): Boolean {
        val l = state.comments.lastOrNull() ?: return false
        val k = e.key
        val isBack = k == Key.Back || k == Key.Escape
        if (!(isBack || k == Key.DirectionUp || k == Key.DirectionDown || k == Key.DirectionLeft || k == Key.DirectionRight || k.isEnter())) return false
        val n = l.items.size
        if (k.isEnter()) {
            if (e.type == KeyEventType.KeyDown) {
                val native = e.nativeKeyEvent
                if ((native.isLongPress || native.repeatCount > 0) && downSeen && !holdDone) {
                    holdJob?.cancel()
                    holdJob = null
                    holdDone = true
                    l.items.getOrNull(l.focus)?.let { onLike(l, it) }
                    scope.launch { hold.snapTo(0f) }
                } else if (native.repeatCount == 0 && n > 0) {
                    downSeen = true
                    holdDone = false
                    holdJob?.cancel()
                    holdJob = scope.launch {
                        hold.snapTo(0f)
                        hold.animateTo(1f, tween(HOLD_MS, easing = LinearEasing))
                        holdDone = true
                        l.items.getOrNull(l.focus)?.let { onLike(l, it) }
                        hold.snapTo(0f)
                    }
                }
            } else if (e.type == KeyEventType.KeyUp) {
                holdJob?.cancel()
                holdJob = null
                if (downSeen && !holdDone && n > 0) {
                    scope.launch { hold.animateTo(0f, tween(120)) }
                    val card = l.items.getOrNull(l.focus)
                    if (card?.replies != null) {
                        onReplies(l, card)
                    } else {
                        scope.launch { bump.snapTo(0f); bump.animateTo(1f, tween(320)); bump.snapTo(0f) }
                    }
                }
                downSeen = false
                holdDone = false
            }
            return true
        }
        if (e.type != KeyEventType.KeyDown) return true
        when {
            isBack || k == Key.DirectionLeft -> onBack()
            k == Key.DirectionUp -> if (n > 0) l.focus = max(0, l.focus - 1)
            k == Key.DirectionDown -> if (n > 0) l.focus = min(n - 1, l.focus + 1)
        }
        return true
    }

    val loadingText = stringResource(R.string.toob_comments_loading)
    val emptyText = stringResource(R.string.toob_comments_none_title)
    val likedText = spokenText(stringResource(R.string.toob_like), stringResource(R.string.toob_speak_selected))
    fun speak(): String? {
        val l = state.comments.lastOrNull() ?: return null
        val card = l.items.getOrNull(l.focus)
        return when {
            l.loading -> loadingText
            card == null -> emptyText
            else -> spokenText(card.author, card.text, card.date, card.likes, likedText.takeIf { card.liked }, card.replies)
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
        if (level == null) return@Box
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = intro.value
                    translationX = (1f - intro.value) * 40.dp.toPx()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
        ) {
            val videoTitle = state.videoTitle.value
            if (videoTitle.isNotBlank()) {
                CmText(
                    videoTitle, 17f, FontWeight.Black, Color.White, maxLines = 2, lineHeight = 1.15f, spacing = (-0.02f).em,
                    modifier = Modifier.offset(x = 24.dp, y = 424.dp).width((960f - DIALOG_PANEL_DP - 48f).dp),
                )
            }
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(CmPanelW)
                    .fillMaxHeight()
                    .baked(scale = 1f, key = "dlgPanel2") {
                        val glow = 14.dp.toPx()
                        drawRect(
                            Brush.horizontalGradient(0f to Color(0x00000000), 1f to Color(0x59000000), startX = 0f, endX = glow),
                            size = Size(glow, size.height),
                        )
                        drawRect(CmBg, topLeft = Offset(glow, 0f), size = Size(size.width - glow, size.height))
                        drawRect(Color.White.copy(alpha = 0.14f), topLeft = Offset(glow, 0f), size = Size(1.dp.toPx().coerceAtLeast(1f), size.height))
                    }
            )
            LightCrossfade(targetState = level.id, animationSpec = tween(200), modifier = Modifier.fillMaxSize(), label = "cmLevel") { id ->
                known[id]?.let { CommentsLevelView(it, { hold.value }, { bump.value }, onNearEnd) }
            }
        }
    }
}

@Composable
private fun CommentsLevelView(level: CommentsLevel, hold: () -> Float, bump: () -> Float, onNearEnd: (CommentsLevel) -> Unit) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(220, easing = Smooth)) }
    val parent = level.parent
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .width(CmPanelW)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = (1f - enter.value) * 20.dp.toPx()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
        ) {
            Column(Modifier.padding(start = 42.dp, end = 28.dp, top = 44.dp).fillMaxWidth()) {
                CmText(
                    (parent?.author ?: stringResource(R.string.toob_comments_eyebrow)).uppercase(), 10f, FontWeight.Bold, CmRed,
                    spacing = 0.16f.em, modifier = Modifier.height(13.dp * textRoom()),
                )
                CmText(
                    stringResource(if (parent != null) R.string.toob_comments_replies_title else R.string.toob_comments_title),
                    30f, FontWeight.Black, Color.White, spacing = (-0.045f).em, modifier = Modifier.padding(top = 4.dp, end = 20.dp),
                )
            }

            Box(
                Modifier
                    .padding(start = 24.dp, end = 24.dp, top = 120.dp)
                    .fillMaxWidth()
                    .height(370.dp)
                    .clipToBounds()
            ) {
                when {
                    level.loading -> LoadingBlock()
                    level.items.isEmpty() && parent == null -> EmptyBlock()
                    else -> CommentsList(level, hold, bump, onNearEnd)
                }
                Box(
                    Modifier.fillMaxWidth().height(11.dp).baked(scale = 0.5f, key = "dlgFadeTop") {
                        drawRect(Brush.verticalGradient(listOf(CmBg, Color(0x00121214))))
                    }
                )
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().height(22.dp).baked(scale = 0.5f, key = "dlgFadeBottom") {
                        drawRect(Brush.verticalGradient(listOf(Color(0x00121214), CmBg)))
                    }
                )
            }

            val focused = level.items.getOrNull(level.focus)
            val hints = ArrayList<String>(3)
            if (focused?.replies != null) hints += stringResource(R.string.toob_comments_hint_open)
            if (focused != null) hints += stringResource(R.string.toob_comments_hint_like)
            hints += stringResource(if (parent != null) R.string.toob_comments_hint_back else R.string.toob_comments_hint_close)
            val large = LocalDensity.current.fontScale > 1f
            CmText(
                hints.joinToString("   ·   "), 10.5f, FontWeight.SemiBold, Color.White.copy(alpha = 0.45f), maxLines = if (large) 2 else 1, lineHeight = if (large) 1.25f else 0f,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 42.dp, end = 28.dp, bottom = 24.dp),
            )
        }
    }
}

private class CardGlide(var to: Int) {
    var dy = 0f
    var dh = 0f
    var start = 0L
    var waitAt: Pair<Float, Float>? = null

    fun moveTo(index: Int, info: LazyListLayoutInfo) {
        val now = rect(info)
        val target = info.span(index)
        to = index
        start = SystemClock.uptimeMillis()
        if (now != null && target != null) {
            dy = now.first - target.first
            dh = now.second - target.second
            waitAt = null
        } else {
            dy = 0f
            dh = 0f
            waitAt = now
        }
    }

    fun rect(info: LazyListLayoutInfo): Pair<Float, Float>? {
        val target = info.span(to) ?: return waitAt
        waitAt?.let { w ->
            waitAt = null
            dy = w.first - target.first
            dh = w.second - target.second
            start = SystemClock.uptimeMillis()
        }
        val t = ((SystemClock.uptimeMillis() - start).toFloat() / MS).coerceIn(0f, 1f)
        val left = 1f - Smooth.transform(t)
        return (target.first + dy * left) to (target.second + dh * left)
    }

    fun busy() = waitAt != null || SystemClock.uptimeMillis() - start < MS + 40

    companion object {
        const val MS = 400L
    }
}

private fun LazyListLayoutInfo.span(index: Int): Pair<Float, Float>? {
    val item = visibleItemsInfo.firstOrNull { it.index == index } ?: return null
    return (item.offset - viewportStartOffset).toFloat() to item.size.toFloat()
}

@Composable
private fun CommentsList(level: CommentsLevel, hold: () -> Float, bump: () -> Float, onNearEnd: (CommentsLevel) -> Unit) {
    val listState = rememberLazyListState()
    val parent = level.parent
    val head = if (parent != null) 2 else 0
    val focus = level.focus.coerceIn(0, max(0, level.items.size - 1))
    val focusLazy = focus + head
    val density = LocalDensity.current

    val glide = remember { CardGlide(focusLazy) }
    val frame = remember { mutableLongStateOf(0L) }
    if (glide.to != focusLazy) {
        Snapshot.withoutReadObservation { glide.moveTo(focusLazy, listState.layoutInfo) }
    }
    LaunchedEffect(focusLazy) {
        val until = SystemClock.uptimeMillis() + 1_500L
        while (glide.busy() && SystemClock.uptimeMillis() < until) withFrameMillis { frame.longValue = it }
        frame.longValue = -1L
    }

    fun pill(): Pair<Float, Float>? {
        frame.longValue
        return glide.rect(listState.layoutInfo)
    }

    fun cover(lazyIndex: Int): Float {
        val row = listState.layoutInfo.span(lazyIndex) ?: return 0f
        val p = pill() ?: return 0f
        val overlap = min(row.first + row.second, p.first + p.second) - max(row.first, p.first)
        return (overlap / row.second).coerceIn(0f, 1f)
    }

    LaunchedEffect(focusLazy, level.items.size) {
        val topGap = with(density) { 10.dp.toPx() }
        val bottomGap = with(density) { 24.dp.toPx() }
        val start = SystemClock.uptimeMillis()
        var dir = 0
        while (SystemClock.uptimeMillis() - start < 900L) {
            withFrameMillis { }
            val info = listState.layoutInfo
            val anchor = if (focus == 0) 0 else focusLazy
            val item = info.span(focusLazy)
            if (item == null) {
                listState.scrollToItem(anchor)
                continue
            }
            val top = (info.span(anchor) ?: item).first
            val bottom = item.first + item.second
            val viewTop = topGap
            val viewBottom = (info.viewportEndOffset - info.viewportStartOffset) - bottomGap
            val delta = when {
                bottom - top > viewBottom - viewTop -> top - viewTop
                top < viewTop -> top - viewTop
                bottom > viewBottom -> bottom - viewBottom
                else -> 0f
            }
            if (abs(delta) <= 0.5f) continue
            val d = if (delta > 0f) 1 else -1
            if (dir == 0) dir = d
            if (d != dir) continue
            listState.scrollBy(if (abs(delta) < 4f) delta else delta * 0.3f)
        }
    }

    LaunchedEffect(focus, level.items.size) {
        if (focus >= level.items.size - 3) onNearEnd(level)
    }

    LazyColumn(
        state = listState,
        userScrollEnabled = false,
        contentPadding = PaddingValues(top = 10.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val p = pill() ?: return@drawBehind
                drawRoundRect(Color.White, Offset(0f, p.first), Size(size.width, p.second), CornerRadius(10.dp.toPx()))
            },
    ) {
        if (parent != null) {
            item(key = "parent") { ParentCard(parent) }
            item(key = "label") {
                CmText(
                    parent.replies.orEmpty().uppercase(), 10f, FontWeight.Bold, Color.White.copy(alpha = 0.5f),
                    spacing = 0.2f.em, modifier = Modifier.padding(start = 3.dp, top = 8.dp, bottom = 2.dp),
                )
            }
        }
        itemsIndexed(level.items, key = { _, c -> c.id }) { i, card ->
            CommentRow(card, focused = i == focus, cover = { cover(i + head) }, hold = hold, bump = bump)
        }
        if (level.loadingMore) {
            item(key = "more") { LoadingMoreRow() }
        }
    }
}

@Composable
private fun CommentRow(card: CommentCard, focused: Boolean, cover: () -> Float, hold: () -> Float, bump: () -> Float) {
    val pop = remember { Animatable(1f) }
    var wasLiked by remember { mutableStateOf(card.liked) }
    LaunchedEffect(card.liked) {
        if (card.liked && !wasLiked) {
            pop.snapTo(1.6f)
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 420f))
        }
        wasLiked = card.liked
    }
    val nameC = ColorProducer { lerp(Color.White, Color.Black, cover()) }
    val dateC = ColorProducer { lerp(Color.White.copy(alpha = 0.5f), Color.Black.copy(alpha = 0.55f), cover()) }
    val textC = ColorProducer { lerp(Color.White.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.85f), cover()) }
    val footC = ColorProducer { lerp(Color.White.copy(alpha = 0.6f), Color.Black.copy(alpha = 0.65f), cover()) }
    val linkC = ColorProducer { lerp(Color.White.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.8f), cover()) }
    val thumbC = {
        if (card.liked) CmRed
        else lerp(footC(), CmRed, if (focused) hold() else 0f)
    }

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { if (focused) translationX = sin(PI * bump()).toFloat() * 5.dp.toPx() }
            .padding(vertical = 9.dp, horizontal = 11.dp)
    ) {
        CommentAvatar(card)
        Column(Modifier.padding(start = 8.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CmText(card.author, 12.5f, FontWeight.Bold, colorOf = nameC, modifier = Modifier.weight(1f, fill = false))
                if (card.date.isNotEmpty()) CmText(card.date, 10f, FontWeight.Medium, colorOf = dateC, modifier = Modifier.padding(start = 6.dp))
            }
            CmText(
                card.text, 12f, FontWeight.Medium, colorOf = textC, maxLines = if (focused) 8 else 3, lineHeight = 1.4f,
                modifier = Modifier.padding(top = 4.dp).animateContentSize(tween(400, easing = Smooth)),
            )
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerGlyph(
                    PlayerIcon.ThumbUp, thumbC, 13.5.dp, outline = !card.liked,
                    modifier = Modifier.graphicsLayer {
                        val s = pop.value * (1f + 0.3f * (if (focused) hold() else 0f))
                        scaleX = s; scaleY = s
                    },
                )
                card.likes?.let { CmText(it, 10.5f, FontWeight.SemiBold, colorOf = footC, modifier = Modifier.padding(start = 4.5.dp)) }
                card.replies?.let { CmText("$it  ›", 10.5f, FontWeight.Bold, colorOf = linkC, modifier = Modifier.padding(start = 14.dp)) }
            }
        }
    }
}

@Composable
private fun ParentCard(card: CommentCard) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 11.dp)
    ) {
        CommentAvatar(card)
        Column(Modifier.padding(start = 8.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CmText(card.author, 12.5f, FontWeight.Bold, Color.White, modifier = Modifier.weight(1f, fill = false))
                if (card.date.isNotEmpty()) CmText(card.date, 10f, FontWeight.Medium, Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(start = 6.dp))
            }
            CmText(card.text, 12f, FontWeight.Medium, Color.White.copy(alpha = 0.85f), maxLines = 6, lineHeight = 1.4f, modifier = Modifier.padding(top = 4.dp))
            card.likes?.let {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerGlyph(PlayerIcon.ThumbUp, if (card.liked) CmRed else Color.White.copy(alpha = 0.6f), 13.5.dp, outline = !card.liked)
                    CmText(it, 10.5f, FontWeight.SemiBold, Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(start = 4.5.dp))
                }
            }
        }
    }
}

private val AvatarColors = listOf(
    Color(0xFF3B5BDB) to Color(0xFF1E3A8A), Color(0xFFE08A3C) to Color(0xFF9A3412), Color(0xFFD9485F) to Color(0xFF8B1E3F),
    Color(0xFF2F9E6E) to Color(0xFF14532D), Color(0xFF8B5CF6) to Color(0xFF4C1D95), Color(0xFF0EA5B7) to Color(0xFF155E75),
)

@Composable
private fun CommentAvatar(card: CommentCard) {
    val (a, b) = AvatarColors[(card.author.hashCode() and 0x7fffffff) % AvatarColors.size]
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(Brush.linearGradient(listOf(a, b))),
        contentAlignment = Alignment.Center,
    ) {
        CmText(card.author.trimStart('@').take(1).uppercase(), 11.5f, FontWeight.ExtraBold, Color.White)
        if (card.photoUrl != null) {
            RemoteImage(
                urls = listOf(card.photoUrl), contentDescription = null, modifier = Modifier.fillMaxSize(),
                decodeWidth = 64, decodeHeight = 64, placeholder = Color.Transparent,
            )
        }
    }
}

@Composable
private fun PulseLoop(size: Float) {
    val loop = rememberInfiniteTransition(label = "cmPulse")
    val t = loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "cmPulseT")
    Canvas(Modifier.size(size.dp)) { drawPulseMark(t.value) }
}

@Composable
private fun LoadingBlock() {
    Column(Modifier.fillMaxSize().padding(bottom = 30.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        PulseLoop(110f)
        CmText(stringResource(R.string.toob_comments_loading), 13f, FontWeight.SemiBold, Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun LoadingMoreRow() {
    Row(Modifier.fillMaxWidth().height(42.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        PulseLoop(40f)
        CmText(stringResource(R.string.toob_comments_loading_more), 11f, FontWeight.SemiBold, Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun EmptyBlock() {
    Column(Modifier.fillMaxSize().padding(bottom = 40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(66.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.07f)).border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { PlayerGlyph(PlayerIcon.Comments, Color.White.copy(alpha = 0.7f), 32.dp) }
        CmText(stringResource(R.string.toob_comments_none_title), 18f, FontWeight.ExtraBold, Color.White, modifier = Modifier.padding(top = 16.dp))
        CmText(
            stringResource(R.string.toob_comments_none_body), 12f, FontWeight.Medium, Color.White.copy(alpha = 0.55f), maxLines = 3,
            lineHeight = 1.4f, align = TextAlign.Center, modifier = Modifier.padding(top = 6.dp).width(260.dp),
        )
    }
}

@Composable
private fun CmText(
    text: String,
    size: Float,
    weight: FontWeight,
    color: Color = Color.White,
    modifier: Modifier = Modifier,
    colorOf: ColorProducer? = null,
    maxLines: Int = 1,
    lineHeight: Float = 0f,
    spacing: TextUnit = TextUnit.Unspecified,
    align: TextAlign = TextAlign.Unspecified,
) {
    BasicText(
        text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontFamily = InterFamily,
            fontSize = size.sp,
            fontWeight = weight,
            letterSpacing = spacing,
            lineHeight = if (lineHeight > 0f) (size * lineHeight).sp else TextUnit.Unspecified,
            textAlign = align,
        ),
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = TextOverflow.Ellipsis,
        color = colorOf,
    )
}
