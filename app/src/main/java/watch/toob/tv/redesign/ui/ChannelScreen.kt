@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.tv.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import watch.toob.common.app.models.data.Video
import watch.toob.tv.redesign.channel.ChannelUiState
import watch.toob.tv.redesign.data.VideoCard
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun ToobScreenRoot(onMenu: (VideoCard) -> Unit, content: @Composable (BarControl) -> Unit) {
    val host = remember { KeyHost() }
    val focus = remember { FocusRequester() }
    val bar = remember { BarControl() }
    val longPressed = remember { BooleanArray(1) }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focus.requestFocus() }
    }
    CompositionLocalProvider(LocalKeyHost provides host, LocalOpenInfo provides onMenu) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Ink)
                .focusRequester(focus)
                .focusable()
                .onPreviewKeyEvent { e ->
                    val k = e.key
                    if (k.isEnter()) {
                        when (e.type) {
                            KeyEventType.KeyDown -> {
                                if (e.nativeKeyEvent.repeatCount == 1) {
                                    longPressed[0] = true
                                    host.handler?.invoke(Key.Menu)
                                }
                            }
                            KeyEventType.KeyUp -> {
                                if (!longPressed[0]) host.handler?.invoke(k)
                                longPressed[0] = false
                            }
                            else -> Unit
                        }
                        true
                    } else if (e.type == KeyEventType.KeyDown) {
                        host.handler?.invoke(k) ?: false
                    } else false
                }
        ) {
            AmbientLayer(bar.ambient, bar.ambientSoft)
            content(bar)
        }
    }
}

@Composable
internal fun ChannelScreen(
    state: ChannelUiState,
    bar: BarControl,
    onOpen: (Video) -> Unit,
    onScrollEnd: (Video) -> Unit,
    onSubscribe: () -> Unit,
    onSearch: () -> Unit,
    onSubmitSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSort: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { if (state.searchQuery != null) onClearSearch() else onBack() }
    LaunchedEffect(Unit) { bar.ambientSoft = false }
    val rows = state.rows.map { it.row }
    val context = LocalContext.current
    LaunchedEffect(state.avatarUrl, rows.firstOrNull()?.key) {
        ambientColor(context, state.avatarUrl ?: rows.firstOrNull()?.items?.firstOrNull()?.thumbnailUrl)?.let { bar.ambient = it }
    }
    Box(Modifier.fillMaxSize()) {
        when {
            rows.isEmpty() && !state.settled -> Skeleton()
            rows.isEmpty() && state.searchQuery == null -> StatusScreen(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_channel_empty), null, !state.searchOpen, {})
            else -> {
                Box(Modifier.fillMaxWidth().height(300.dp).baked(key = "channelBanner") {
                    drawRect(Brush.verticalGradient(0f to AppColors.Accent.copy(alpha = 0.26f), 1f to Color.Transparent))
                })
                ChannelBanner(state.bannerUrl)
                ChannelRows(state, rows, onOpen, onScrollEnd, onSubscribe, onSearch, onSort)
            }
        }
        if (state.searchOpen) ChannelSearchSheet(onSubmit = onSubmitSearch, onClose = { state.searchOpen = false })
    }
}

@Composable
private fun ChannelBanner(url: String?) {
    if (url == null) return
    Box(Modifier.fillMaxWidth().height(170.dp)) {
        RemoteImage(
            listOf(url), null, Modifier.fillMaxSize(),
            placeholder = Color.Transparent, decodeWidth = 1280, decodeHeight = 212,
        )
        Box(Modifier.fillMaxSize().baked(key = "channelBannerScrim") {
            drawRect(Brush.horizontalGradient(0f to Ink, 0.3f to Ink.copy(alpha = 0.55f), 0.65f to Color.Transparent))
            drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.3f to Color.Transparent, 0.6f to Ink.copy(alpha = 0.6f), 1f to Ink))
        })
    }
}

@Composable
private fun ChannelRows(
    state: ChannelUiState,
    rows: List<watch.toob.tv.redesign.data.FeedRow>,
    onOpen: (Video) -> Unit,
    onScrollEnd: (Video) -> Unit,
    onSubscribe: () -> Unit,
    onSearch: () -> Unit,
    onSort: () -> Unit,
) {
    var r by remember { mutableIntStateOf(-1) }
    var btn by remember { mutableIntStateOf(0) }
    val cols = remember { mutableStateMapOf<String, Int>() }
    val seen = remember { HashSet<String>() }
    LaunchedEffect(state.jump) { if (state.jump > 0) r = 0 }
    val ri = r.coerceIn(-1, rows.lastIndex)
    val row = rows[max(ri, 0)]
    val ci = (cols[row.key] ?: 0).coerceIn(0, row.items.lastIndex)
    val animR = animateFloatAsState(max(ri, 0).toFloat(), tween(800, easing = Smooth), label = "channelRow")

    val nearEnd = ri >= 0 && ci >= row.items.size - 6
    LaunchedEffect(row.key, nearEnd, row.items.size) {
        if (nearEnd) state.video(row.items.last())?.let(onScrollEnd)
    }

    val openMenu = LocalOpenInfo.current
    RegisterKeys(!state.searchOpen) { k ->
        val rr = r.coerceIn(-1, rows.lastIndex)
        val cur = rows[max(rr, 0)]
        val c = (cols[cur.key] ?: 0).coerceIn(0, cur.items.lastIndex)
        when {
            k == Key.DirectionUp -> if (rr >= 0) r = rr - 1
            k == Key.DirectionDown -> if (rr < rows.lastIndex) r = rr + 1
            k == Key.DirectionLeft -> if (rr < 0) { if (btn > 0) btn-- } else if (c > 0) cols[cur.key] = c - 1
            k == Key.DirectionRight -> if (rr < 0) { if (btn < 2) btn++ } else if (c < cur.items.lastIndex) cols[cur.key] = c + 1
            k.isEnter() -> if (rr < 0) when (btn) { 0 -> onSubscribe(); 1 -> onSearch(); else -> onSort() } else state.video(cur.items[c])?.let(onOpen)
            k.isMenu() -> if (rr >= 0) openMenu(cur.items[c])
            else -> return@RegisterKeys false
        }
        true
    }

    Box(Modifier.fillMaxSize()) {
        ChannelHeader(state, focusedButton = if (ri < 0 && !state.searchOpen) btn else -1)
        for (i in max(0, ri - 1)..min(rows.lastIndex, max(ri, 0) + 2)) {
            key(rows[i].key) {
                RowView(
                    row = rows[i],
                    index = i,
                    animR = animR,
                    col = (cols[rows[i].key] ?: 0).coerceIn(0, rows[i].items.lastIndex),
                    active = ri == i && !state.searchOpen,
                    seen = seen,
                )
            }
        }
    }
}

@Composable
private fun ChannelHeader(state: ChannelUiState, focusedButton: Int) {
    val name = state.name.ifBlank { stringResource(R.string.toob_channel) }
    Row(Modifier.padding(start = StartX, top = 112.dp), verticalAlignment = Alignment.Bottom) {
        Box(
            Modifier.size(84.dp).staggerIn(0, 24f).border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape).padding(3.dp).clip(CircleShape).background(Color(0xFF2A1114)),
            contentAlignment = Alignment.Center,
        ) {
            val avatar = state.avatarUrl
            if (avatar != null) {
                RemoteImage(listOf(avatar), name, Modifier.fillMaxSize(), decodeWidth = 288, decodeHeight = 288)
            } else {
                Text(name.take(1).uppercase(), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.width(22.dp))
        Column(Modifier.width(700.dp)) {
            val size = min(titleSize(name.length), 38)
            Text(
                name, color = Color.White, fontSize = size.sp, lineHeight = (size * 1.05f).sp,
                fontWeight = FontWeight.Black, letterSpacing = (-size * 0.045f).sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.staggerIn(60, 30f),
            )
            val meta = listOfNotNull(state.handle, state.subscribers, state.videoCount).joinToString("  ·  ")
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    meta, color = Color(0xD1FFFFFF), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.staggerIn(120, 30f),
                )
            }
            Spacer(Modifier.height(11.dp))
            Row(Modifier.staggerIn(200, 30f), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                HeaderButton(if (state.subscribed) Icons.Filled.Check else Icons.Filled.Add, stringResource(if (state.subscribed) R.string.toob_subscribed else R.string.toob_subscribe), focusedButton == 0)
                HeaderButton(Icons.Filled.Search, stringResource(R.string.toob_channel_search), focusedButton == 1)
                HeaderButton(Icons.AutoMirrored.Filled.List, stringResource(R.string.toob_channel_sort), focusedButton == 2)
                state.searchQuery?.let { q ->
                    Text(
                        stringResource(R.string.toob_channel_search_query, q), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(180.dp).background(AppColors.Accent.copy(alpha = 0.75f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, focused: Boolean) {
    val f: State<Float> = animateFloatAsState(if (focused) 1f else 0f, tween(200), label = "headerButtonFocus")
    val content = if (focused) Color.Black else Color.White
    Row(
        Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .drawBehind { drawRect(lerp(Color.White.copy(alpha = 0.18f), Color.White, f.value)) }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = content, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ChannelSearchSheet(onSubmit: (String) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var query by remember { mutableStateOf("") }
    val board = remember { KeyboardState() }

    RegisterKeys(true) { k ->
        val typed = board.typed(k, query)
        when {
            typed != null -> query = typed
            k == Key.DirectionUp && board.row == 0 -> onClose()
            board.move(k) -> {}
            k.isEnter() -> if (board.onSearch) query.trim().takeIf { it.isNotEmpty() }?.let(onSubmit) else query = board.press(query)
            else -> return@RegisterKeys false
        }
        true
    }

    Box(Modifier.fillMaxSize().baked(key = "channelSearchScrim") { drawRect(Color.Black.copy(alpha = 0.82f)) }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(KeyboardWidth).staggerIn(0, 30f)) {
            Text(stringResource(R.string.toob_channel_search_title).uppercase(), color = AppColors.Accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            QueryField(query, Modifier)
            Spacer(Modifier.height(12.dp))
            KeyboardGrid(board, true, query.isNotBlank())
        }
    }
}

@Composable
internal fun ChannelUploadsScreen(
    state: ChannelUiState,
    bar: BarControl,
    onOpen: (Video) -> Unit,
    onScrollEnd: (Video) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { bar.ambientSoft = false }
    val items = state.rows.flatMap { it.row.items }.distinctBy { it.key }
    when {
        items.isEmpty() && !state.settled -> Skeleton()
        items.isEmpty() -> StatusScreen(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_channel_empty), null, true, {})
        else -> GridScreen(
            title = state.name.ifBlank { state.rows.firstOrNull()?.row?.title.orEmpty() }.ifBlank { null },
            subtitle = null,
            kicker = stringResource(R.string.toob_channel),
            items = items,
            active = true,
            bar = bar,
            topInset = 175.dp,
            onOpen = { card -> state.video(card)?.let(onOpen) },
            onUp = {},
            onNearEnd = { state.video(items.last())?.let(onScrollEnd) },
        )
    }
}
