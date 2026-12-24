package watch.toob.tv.redesign.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.tv.R
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.RowPager
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.InterFamily
import watch.toob.tv.redesign.ui.Load
import watch.toob.tv.redesign.ui.MoreResults
import watch.toob.tv.redesign.ui.SearchRenewals
import watch.toob.tv.redesign.ui.allVideosHidden
import watch.toob.tv.redesign.ui.SearchEntry
import watch.toob.tv.redesign.ui.StackEdges
import watch.toob.tv.redesign.ui.asksForPlaylists
import watch.toob.tv.redesign.ui.loadErrorText
import watch.toob.tv.redesign.ui.withPlaylists

internal class PageMetrics(val width: Dp, val height: Dp, val top: Dp, val bottom: Dp, val wide: Boolean) {
    var narrow = false
    val side get() = if (wide) 48.dp else if (narrow) 12.dp else 20.dp
    val columns = if (wide) ((width - side * 2) / 260.dp).toInt().coerceIn(2, 5) else if (width > 600.dp) 2 else 1
}

@Composable
internal fun Modifier.onEnter(submit: () -> Unit): Modifier {
    val pressed = remember { booleanArrayOf(false) }
    return onPreviewKeyEvent { event ->
        if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) pressed[0] = true
        else if (event.type == KeyEventType.KeyUp && pressed[0]) {
            pressed[0] = false
            submit()
        }
        true
    }
}

@Composable
internal fun Centered(m: PageMetrics, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(top = m.top, bottom = m.bottom), contentAlignment = Alignment.Center) { content() }
}

@Composable
internal fun CardGrid(
    items: List<VideoCard>, m: PageMetrics, header: Dp, actions: CardActions, tall: Boolean = false, compact: Boolean = false,
    head: (@Composable () -> Unit)? = null, onMore: () -> Unit,
) {
    val columns = if (tall) (m.width / 190.dp).toInt().coerceIn(2, 6) else m.columns
    val lines = remember(items, columns) { items.chunked(columns) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = m.side, end = m.side, top = m.top + header + 12.dp, bottom = m.bottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(if (tall) 12.dp else if (compact) 16.dp else 26.dp),
    ) {
        if (head != null) item(key = "head") { head() }
        itemsIndexed(lines, key = { _, line -> line.first().key }) { i, line ->
            NearEnd(i, lines.size, onMore)
            Row(horizontalArrangement = Arrangement.spacedBy(if (tall) 12.dp else 20.dp)) {
                line.forEach { card ->
                    Box(Modifier.weight(1f)) {
                        when {
                            tall -> TallCard(card, Modifier.fillMaxWidth(), actions)
                            compact && columns == 1 -> CompactCard(card, actions)
                            else -> FeedCard(card, i, actions)
                        }
                    }
                }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CompactCard(card: VideoCard, actions: CardActions) {
    Row {
        ListCard(titleOf(card), card.subtitle(), { if (card.kind == CardKind.PLAYLIST) StackedThumb(card, it) else Thumb(card, it, 13.dp) }, Modifier.weight(1f), onLong = { actions.menu(card) }) { actions.open(card) }
        Box(Modifier.press(.85f) { actions.menu(card) }.size(40.dp), contentAlignment = Alignment.TopCenter) { Glyph(LookIcons.vertical, 18.dp, label = stringResource(R.string.toob_btn_more)) }
    }
}

@Composable
private fun StackedThumb(card: VideoCard, modifier: Modifier) {
    Column(modifier) {
        StackEdges()
        Thumb(card, Modifier.fillMaxWidth().weight(1f), 13.dp)
    }
}

@Composable
private fun ChannelLine(card: VideoCard, actions: CardActions) {
    Row(
        Modifier.fillMaxWidth().press(.98f, onLong = { actions.menu(card) }) { actions.open(card) }.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Avatar(card.thumbnailUrl ?: LocalFace.current(card), card.title, 64.dp)
        Column(Modifier.weight(1f)) {
            Txt(card.title, 16f, weight = 700, lines = 2, line = 1.25f)
            val sub = card.subtitle()
            if (sub.isNotBlank()) Txt(sub, 12.5f, Modifier.padding(top = 4.dp), color = Dim, lines = 2, line = 1.4f)
        }
        if (card.kind == CardKind.CHANNEL && LocalSubscriptions.isActive) SubscribeButton(card) else Glyph(PhoneIcons.right, 18.dp, Dim)
    }
}

private fun VideoCard.isChannel() = browseId?.let { it == "channel" || it.startsWith("UC") && it.length == 24 } == true

private sealed interface Hit {
    val key: String
    class Channel(val card: VideoCard) : Hit { override val key = "c-${card.key}" }
    class Playlist(val card: VideoCard) : Hit { override val key = card.key }
    class Videos(val cards: List<VideoCard>) : Hit { override val key = cards.first().key }
}

private fun hits(cards: List<VideoCard>, columns: Int): List<Hit> {
    val out = ArrayList<Hit>()
    val line = ArrayList<VideoCard>()
    val waiting = ArrayList<VideoCard>()
    fun flush() {
        if (line.isNotEmpty()) out += Hit.Videos(line.toList())
        line.clear()
        waiting.forEach { out += Hit.Channel(it) }
        waiting.clear()
    }
    for (card in cards) {
        when {
            card.isChannel() -> if (line.isEmpty()) out += Hit.Channel(card) else waiting += card
            columns == 1 && card.kind == CardKind.PLAYLIST -> out += Hit.Playlist(card)
            else -> {
                line += card
                if (line.size == columns) flush()
            }
        }
    }
    flush()
    return out
}

@Composable
private fun Results(cards: List<VideoCard>, columns: Int, bottom: Dp, actions: CardActions, onMore: () -> Unit) {
    val lines = remember(cards, columns) { hits(cards, columns) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = bottom)) {
        itemsIndexed(lines, key = { _, hit -> hit.key }, contentType = { _, hit -> when (hit) { is Hit.Channel -> 1; is Hit.Playlist -> 2; is Hit.Videos -> 0 } }) { i, hit ->
            NearEnd(i, lines.size, onMore)
            when (hit) {
                is Hit.Channel -> ChannelLine(hit.card, actions)
                is Hit.Playlist -> Box(Modifier.padding(start = 12.dp, bottom = 18.dp)) { CompactCard(hit.card, actions) }
                is Hit.Videos -> if (columns == 1) BigCard(hit.cards.first(), i, actions) else CardLine(hit.cards, columns, i, actions)
            }
        }
    }
}

@Composable
internal fun SearchPage(services: AppServices, m: PageMetrics, actions: CardActions, entry: SearchEntry, onVoice: ((String) -> Unit) -> Unit, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    var again by remember { mutableIntStateOf(0) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    val rest = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val more = remember(submitted, attempt) { MoreResults() }
    var renewed by remember(submitted) { mutableIntStateOf(0) }

    LaunchedEffect(again) { delay(if (again == 0) 350 else 0); if (typing) runCatching { focus.requestFocus() } }
    LaunchedEffect(typing, submitted) { if (!typing && submitted.isNotBlank()) runCatching { rest.requestFocus() } }

    fun submit(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        query = t
        submitted = t
        typing = false
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    LaunchedEffect(entry) {
        if (entry.text.isNotBlank()) submit(entry.text)
        else if (entry.voice) onVoice(::submit)
    }

    val suggestions by produceState(emptyList<String>(), query) {
        if (query.isBlank()) { value = emptyList(); return@produceState }
        delay(200)
        services.search.suggestions(query).catch { }.collect { value = it.filter { s -> s.isNotBlank() }.distinct().take(8) }
    }
    val results by produceState<Load>(Load.Loading, submitted, attempt) {
        value = Load.Loading
        if (submitted.isBlank()) return@produceState
        services.search.search(submitted).catch { value = Load.Failed("") }.collect { value = Load.Content(it) }
        if (value is Load.Loading) value = Load.Content(emptyList())
    }
    val playlists by produceState(emptyList<VideoCard>(), submitted, attempt) {
        value = emptyList()
        if (submitted.isNotBlank()) services.search.playlists(submitted).catch { }.collect { value = it }
    }
    if (entry.play) {
        var played by remember(entry) { mutableStateOf(false) }
        LaunchedEffect(entry, results) {
            if (played || submitted != entry.text.trim()) return@LaunchedEffect
            val first = (results as? Load.Content)?.rows?.flatMap { it.items }?.firstOrNull { it.browseId == null } ?: return@LaunchedEffect
            played = true
            actions.open(first)
        }
    }

    Column(Modifier.fillMaxSize().padding(top = m.top)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.press(.86f, onClick = onBack).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
        Row(
            Modifier.weight(1f).heightIn(min = 44.dp).background(Chip, CircleShape).padding(start = 16.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.weight(1f)) {
                if (!typing && submitted.isNotBlank()) Box(Modifier.size(1.dp).focusRequester(rest).onPreviewKeyEvent { it.key == Key.Enter || it.key == Key.NumPadEnter }.focusable())
                if (query.isEmpty()) Txt(stringResource(R.string.toob_search_hint), 16f, weight = 500, color = Color.White.copy(alpha = .45f))
                if (typing || submitted.isBlank()) BasicTextField(
                    query, { query = it.take(80); typing = true },
                    Modifier.fillMaxWidth().focusRequester(focus).onEnter { submit(query) },
                    textStyle = TextStyle(color = Color.White, fontFamily = InterFamily, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                    singleLine = true, cursorBrush = SolidColor(AppColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit(query) }),
                ) else Txt(query, 16f, Modifier.fillMaxWidth().press(1f) { typing = true; again++ }, weight = 500)
            }
            if (query.isNotEmpty()) RoundButton(PhoneIcons.close, stringResource(R.string.toob_key_delete), 32.dp, 16.dp, fill = Color.White.copy(alpha = .12f)) { query = ""; typing = true; again++ }
            else RoundButton(PhoneIcons.mic, stringResource(R.string.toob_tab_search), 32.dp, 16.dp, fill = Color.Transparent) { onVoice(::submit) }
        }
        }
        val columns = if (m.width > 600.dp) (m.width / 320.dp).toInt().coerceIn(2, 4) else 1
        val inner = PageMetrics(m.width, m.height, 0.dp, m.bottom, m.wide).also { it.narrow = true }
        if (typing || submitted.isBlank()) {
            LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = m.bottom)) {
                itemsIndexed(suggestions, key = { _, s -> s }) { i, s ->
                    Row(
                        Modifier.fillMaxWidth().press(.98f) { submit(s) }.heightIn(min = 50.dp).padding(start = 16.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Glyph(PhoneIcons.search, 20.dp, Color(0xFF8B8B8B))
                        Txt(s, 16f, Modifier.weight(1f), weight = 600)
                        Box(Modifier.press { query = "$s "; typing = true; again++ }.size(44.dp), contentAlignment = Alignment.Center) { Glyph(LookIcons.fill, 19.dp, Color(0xFF8B8B8B), label = s) }
                    }
                }
            }
        } else when (val r = results) {
            Load.Loading -> LoadingFeed(Modifier.padding(top = 8.dp), columns)
            is Load.Failed -> Centered(inner) { Notice(stringResource(R.string.toob_search_failed), loadErrorText(), stringResource(R.string.toob_retry)) { attempt++ } }
            is Load.Content -> {
                val focused = LocalWindowInfo.current.isWindowFocused
                val flat = remember(r, more.items, playlists, focused) {
                    val asked = asksForPlaylists(submitted)
                    val found = withPlaylists(r.rows.flatMap { it.items }, playlists, if (asked) 1 else 3, if (asked) 3 else 6, 4)
                    (found + more.items).distinctBy { it.contentId }.filterNot(services.search::isHidden)
                }
                val stale = renewed < SearchRenewals && allVideosHidden(r.rows, flat)
                LaunchedEffect(stale) { if (stale) { renewed++; attempt++ } }
                val searching = stale || more.awaited(r.rows, flat)
                LaunchedEffect(searching, more.items.size) { if (searching && !stale) more.load(scope, services.search as? RowPager, r.rows, r.rows.flatMap { it.items } + more.items) }
                if (searching) LoadingFeed(Modifier.padding(top = 8.dp), columns)
                else if (flat.isEmpty() && more.failed) Centered(inner) { Notice(stringResource(R.string.toob_search_failed), loadErrorText(), stringResource(R.string.toob_retry)) { attempt++ } }
                else if (flat.isEmpty()) Centered(inner) { Notice(stringResource(R.string.toob_search_none_title), stringResource(R.string.toob_search_none_body, submitted), null) }
                else Results(flat, columns, m.bottom, actions) { more.load(scope, services.search as? RowPager, r.rows, flat) }
            }
        }
    }
}
