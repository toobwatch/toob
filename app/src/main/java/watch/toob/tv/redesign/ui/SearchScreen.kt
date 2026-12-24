@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import watch.toob.tv.R
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import watch.toob.common.prefs.MainUIData
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.RowPager
import watch.toob.tv.redesign.data.SearchRepository
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.search.VoiceInput
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.catch

private const val KCols = 6
private const val SpecialRow = 6
internal val KeyW = 42.dp
internal val KeyH = 37.dp
internal val KeyGap = 5.dp
internal val KeyboardWidth = KeyW * KCols + KeyGap * (KCols - 1)
private val Ambients = listOf(0xFF4338CA, 0xFF0E7490, 0xFFA21CAF, 0xFFB45309, 0xFFBE123C, 0xFF15803D).map { androidx.compose.ui.graphics.Color(it) }
private const val VoiceStartDelayMs = 300L

private enum class SpecialKey { Page, Space, Delete, Voice, Find }

private class SpecialKeys(val keys: List<SpecialKey>, val fromColumn: List<Int>, val toColumn: List<Int>)

private val PlainKeys = SpecialKeys(SpecialKey.entries - SpecialKey.Voice, listOf(0, 1, 1, 2, 2, 3), listOf(0, 1, 3, 5))
private val VoiceKeys = SpecialKeys(SpecialKey.entries, listOf(0, 1, 2, 2, 3, 4), listOf(0, 1, 2, 4, 5))
private val SpaceIcon by lazy { lineIcon("M4 10v5h16v-5", 0f, 2.2f) }
private val DeleteIcon by lazy { lineIcon("M9 6h11a1 1 0 0 1 1 1v10a1 1 0 0 1 -1 1h-11l-6 -6zM12 9.5l5 5M17 9.5l-5 5", 0f, 2.2f) }
private val MicIcon by lazy { lineIcon("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1 -6 0v-5a3 3 0 0 1 3 -3zM5 11a7 7 0 0 0 14 0M12 18v3", 0f, 2.2f) }
private val FindIcon by lazy { lineIcon("M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0M15.5 15.5L21 21", 0f, 2.6f) }

@Composable
internal fun SearchScreen(
    search: SearchRepository,
    active: Boolean,
    bar: BarControl,
    onUp: () -> Unit,
    onOpen: (VideoCard) -> Unit,
    voice: VoiceInput? = null,
    entry: SearchEntry = remember { SearchEntry() },
    onQuery: (String) -> Unit = {},
    onConnect: (() -> Unit)? = null,
) {
    var query by remember { mutableStateOf(entry.text) }
    var submitted by remember { mutableStateOf(entry.text) }
    var showResults by remember { mutableStateOf(entry.text.isNotEmpty()) }
    var attempt by remember { mutableIntStateOf(0) }
    var inSuggestions by remember { mutableStateOf(false) }
    var sugSel by remember { mutableIntStateOf(0) }
    var onCard by remember { mutableStateOf(false) }
    val cardShown = onConnect != null && query.isBlank()
    LaunchedEffect(cardShown) { if (!cardShown) onCard = false }
    val board = remember { KeyboardState(voice?.available == true) }

    val suggestions by produceState(emptyList<String>(), query) {
        if (query.isBlank()) { value = emptyList(); return@produceState }
        delay(250)
        search.suggestions(query).catch { }.collect { value = it.filter { s -> s.isNotBlank() }.take(8) }
    }

    val results by produceState<Load>(Load.Loading, submitted, attempt) {
        value = Load.Loading
        if (submitted.isBlank()) return@produceState
        search.search(submitted).catch { value = Load.Failed(it.message ?: it.javaClass.simpleName) }.collect { value = Load.Content(it) }
        if (value is Load.Loading) value = Load.Content(emptyList())
    }
    val playlists by produceState(emptyList<VideoCard>(), submitted, attempt) {
        value = emptyList()
        if (submitted.isNotBlank()) search.playlists(submitted).catch { }.collect { value = it }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val more = remember(submitted, attempt) { MoreResults() }
    var renewed by remember(submitted) { mutableIntStateOf(0) }

    LaunchedEffect(query.length, showResults) {
        if (!showResults) {
            bar.ambientSoft = false
            bar.ambient = Ambients[query.length % Ambients.size]
        }
    }

    fun submit(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        query = t
        submitted = t
        showResults = true
    }

    val currentQuery by rememberUpdatedState(onQuery)
    LaunchedEffect(query) { currentQuery(query) }

    var beforeVoice by remember { mutableStateOf("") }
    val heard: (String, Boolean) -> Unit = { text, final -> if (final) submit(text) else query = text.trimStart() }
    val listening = voice?.listening == true
    if (voice != null) {
        LaunchedEffect(voice.available) { board.showVoice(voice.available) }
        LaunchedEffect(voice.listening) {
            if (voice.listening) {
                beforeVoice = query
                query = ""
            } else if (beforeVoice.isNotEmpty()) {
                if (query.isEmpty()) query = beforeVoice
                beforeVoice = ""
            }
        }
        LaunchedEffect(active) { if (!active) voice.stop() }
        if (entry.voice) LaunchedEffect(Unit) {
            delay(VoiceStartDelayMs)
            voice.start(heard)
        }
        DisposableEffect(voice) { onDispose { voice.stop() } }
    }
    val stopVoice: () -> Boolean = { if (voice?.listening == true) { voice.stop(); true } else false }

    if (entry.play) {
        var played by remember { mutableStateOf(false) }
        LaunchedEffect(results) {
            if (played) return@LaunchedEffect
            val first = (results as? Load.Content)?.rows?.flatMap { it.items }?.firstOrNull { it.browseId == null } ?: return@LaunchedEffect
            played = true
            onOpen(first)
        }
    }

    val backFromResults: () -> Boolean = { if (showResults) { showResults = false; true } else false }

    LightCrossfade(showResults, animationSpec = tween(350), label = "searchMode") { results1 ->
        val inResults = results1
        if (!inResults) {
            val okMode: () -> OkMode = { if (!inSuggestions && !onCard && board.typing) OkMode.Repeat else OkMode.Once }
            val speak = {
                if (onCard) spokenText(context.getString(R.string.toob_connect_card), context.getString(R.string.toob_connect_card_text))
                else if (inSuggestions) suggestions.getOrNull(sugSel) else spokenText(board.spokenKey(context), query)
            }
            RegisterKeys(active && !showResults, onBack = stopVoice, ok = okMode, speak = speak) { k ->
                val onMic = !inSuggestions && !onCard && board.onVoice && k.isEnter()
                if (!onMic) stopVoice()
                val typed = board.typed(k, query)
                when {
                    typed != null -> { query = typed; onCard = false }
                    onCard && cardShown -> when {
                        k == Key.DirectionLeft -> onCard = false
                        k == Key.DirectionUp -> onUp()
                        k.isEnter() -> onConnect?.invoke()
                        k == Key.DirectionRight || k == Key.DirectionDown -> Unit
                        else -> return@RegisterKeys false
                    }
                    !inSuggestions -> when {
                        k == Key.DirectionRight -> if (!board.right()) {
                            if (suggestions.isNotEmpty()) { inSuggestions = true; sugSel = 0 } else if (cardShown) onCard = true
                        }
                        k == Key.DirectionUp && board.row == 0 -> onUp()
                        board.move(k) -> {}
                        onMic -> voice?.toggle(heard)
                        k.isEnter() -> if (board.onSearch) submit(query) else query = board.press(query)
                        else -> return@RegisterKeys false
                    }
                    else -> when {
                        k == Key.DirectionLeft -> inSuggestions = false
                        k == Key.DirectionUp -> if (sugSel > 0) sugSel--
                        k == Key.DirectionDown -> if (sugSel < suggestions.lastIndex) sugSel++
                        k.isEnter() -> suggestions.getOrNull(sugSel)?.let { submit(it) }
                        else -> return@RegisterKeys false
                    }
                }
                if (suggestions.isEmpty()) inSuggestions = false
                true
            }
            SearchInput(query, suggestions, inSuggestions && active, sugSel, board, active, listening, cardShown, onCard && active)
        } else {
            val a = active && showResults
            when (val r = results) {
                Load.Loading -> LoadingView(a, onUp = { showResults = false }, onBack = backFromResults)
                is Load.Failed -> StatusScreen(
                    stringResource(R.string.toob_search_failed), loadErrorText(), stringResource(R.string.toob_retry), a,
                    onUp = { showResults = false }, onBack = backFromResults, onEnter = { attempt++ },
                )
                is Load.Content -> {
                    val focused = LocalWindowInfo.current.isWindowFocused
                    val flat = remember(r, more.items, playlists, focused) {
                        val columns = MainUIData.instance(context).videoGridColumns
                        val found = withPlaylists(r.rows.flatMap { it.items }, playlists, if (asksForPlaylists(submitted)) columns else columns * 2, 1, columns)
                        (found + more.items).distinctBy { it.contentId }.filterNot(search::isHidden)
                    }
                    val stale = renewed < SearchRenewals && allVideosHidden(r.rows, flat)
                    LaunchedEffect(stale) { if (stale) { renewed++; attempt++ } }
                    val searching = stale || more.awaited(r.rows, flat)
                    LaunchedEffect(searching, more.items.size) { if (searching && !stale) more.load(scope, search as? RowPager, r.rows, r.rows.flatMap { it.items } + more.items) }
                    if (searching) {
                        LoadingView(a, onUp = { showResults = false }, onBack = backFromResults)
                    } else if (flat.isEmpty() && more.failed) {
                        StatusScreen(
                            stringResource(R.string.toob_search_failed), loadErrorText(), stringResource(R.string.toob_retry), a,
                            onUp = { showResults = false }, onBack = backFromResults, onEnter = { attempt++ },
                        )
                    } else if (flat.isEmpty()) {
                        StatusScreen(
                            stringResource(R.string.toob_search_none_title), stringResource(R.string.toob_search_none_body, submitted),
                            stringResource(R.string.toob_tab_search), a, onUp = { showResults = false }, icon = Icons.Filled.Search, onBack = backFromResults, onEnter = { showResults = false },
                        )
                    } else {
                        val videos = flat.count { it.kind == CardKind.VIDEO }
                        GridScreen(
                            title = stringResource(R.string.toob_search_results, submitted), subtitle = if (videos > 0) pluralStringResource(R.plurals.toob_n_videos, videos, videos) else null, kicker = stringResource(R.string.toob_search_kicker),
                            items = flat, active = a, bar = bar, topInset = 175.dp, onOpen = onOpen,
                            onUp = { showResults = false }, onBack = backFromResults,
                            onNearEnd = { more.load(scope, search as? RowPager, r.rows, flat) },
                            growing = more.growing,
                        )
                    }
                }
            }
        }
    }
}

private const val PlaylistsNear = 20
private const val PlaylistsEnough = 2

internal fun asksForPlaylists(query: String): Boolean = query.contains("playlist", ignoreCase = true)

internal fun withPlaylists(cards: List<VideoCard>, playlists: List<VideoCard>, first: Int, step: Int, limit: Int): List<VideoCard> {
    if (cards.take(PlaylistsNear).count { it.kind == CardKind.PLAYLIST } >= PlaylistsEnough) return cards
    val known = cards.mapTo(HashSet()) { it.videoId }
    val fresh = playlists.filter { known.add(it.videoId) }.take(limit)
    if (fresh.isEmpty()) return cards
    val mixed = cards.toMutableList()
    fresh.forEachIndexed { index, card -> mixed.add(minOf(first + index * step, mixed.size), card) }
    return mixed
}

internal const val SearchRenewals = 5

internal fun allVideosHidden(rows: List<FeedRow>, shown: List<VideoCard>): Boolean =
    shown.none { it.kind == CardKind.VIDEO } && rows.any { row -> row.items.any { it.kind == CardKind.VIDEO } }

internal class MoreResults {
    var items by mutableStateOf(emptyList<VideoCard>())
        private set
    private var ended by mutableStateOf(false)
    private var settled by mutableStateOf(false)
    val growing get() = !settled
    var failed by mutableStateOf(false)
        private set
    private var loading = false
    private val finished = HashSet<String>()

    fun awaited(rows: List<FeedRow>, shown: List<VideoCard>): Boolean = shown.isEmpty() && rows.isNotEmpty() && !ended && !failed

    fun load(scope: CoroutineScope, pager: RowPager?, rows: List<FeedRow>, known: List<VideoCard>) {
        if (loading) return
        val open = rows.asReversed().filter { it.key !in finished }
        if (pager == null || open.isEmpty()) {
            ended = true
            settled = true
            return
        }
        loading = true
        failed = false
        scope.launch {
            for (row in open) {
                val next = withRetries(PageRetries) { pager.more(row.copy(items = known)) }
                if (next == null) {
                    failed = true
                    settled = true
                    break
                }
                if (next.isNotEmpty()) {
                    items = items + next
                    settled = false
                    break
                }
                finished += row.key
            }
            ended = rows.all { it.key in finished }
            if (ended) settled = true
            loading = false
        }
    }
}

@Composable
private fun SearchInput(
    query: String,
    suggestions: List<String>,
    sugActive: Boolean,
    sugSel: Int,
    board: KeyboardState,
    active: Boolean,
    listening: Boolean,
    cardShown: Boolean,
    onCard: Boolean,
) {
    Row(Modifier.fillMaxSize().padding(start = StartX, top = 95.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        Column(Modifier.width(KeyboardWidth)) {
            QueryField(query, Modifier.staggerIn(100), listening)
            Spacer(Modifier.height(12.dp))
            KeyboardGrid(board, active && !sugActive && !onCard, query.isNotBlank(), Modifier.staggerIn(180, dy = 30f), listening)
        }
        Column(Modifier.weight(1f).padding(end = StartX)) {
            if (suggestions.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(bottom = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.18f), modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(if (query.isBlank()) R.string.toob_search_prompt else R.string.toob_search_no_suggestions),
                        color = Color.White.copy(alpha = 0.5f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(stringResource(R.string.toob_search_type_hint), color = AppColors.TextTertiary, fontSize = 11.sp)
                    if (cardShown) ConnectCard(onCard, Modifier.padding(top = 36.dp).staggerIn(260, dy = 30f))
                }
            } else {
                Text(stringResource(R.string.toob_search_suggestions).uppercase(), color = AppColors.TextTertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                suggestions.forEachIndexed { i, s ->
                    key(s) { SuggestionRow(s, sugActive && i == sugSel, i) }
                }
            }
        }
    }
}

internal class KeyboardState(voice: Boolean = false) {
    private var specials by mutableStateOf(if (voice) VoiceKeys else PlainKeys)
    private val pages = SearchKeyboard.pages(Locale.getDefault().language)
    private var page by mutableIntStateOf(0)
    var row by mutableIntStateOf(0)
        private set
    var col by mutableIntStateOf(0)
        private set

    val keys: List<String> get() = pages[page]
    val nextLabel: String get() = pages[(page + 1) % pages.size].take(3).joinToString("")
    val specialCount: Int get() = specials.keys.size
    val onSearch: Boolean get() = special() == SpecialKey.Find
    val onVoice: Boolean get() = special() == SpecialKey.Voice
    val typing: Boolean get() = special().let { it == null || it == SpecialKey.Space || it == SpecialKey.Delete }

    private fun special(): SpecialKey? = if (row == SpecialRow) specials.keys.getOrNull(col) else null

    fun iconAt(index: Int): ImageVector? = when (specials.keys[index]) {
        SpecialKey.Page -> null
        SpecialKey.Space -> SpaceIcon
        SpecialKey.Delete -> DeleteIcon
        SpecialKey.Voice -> MicIcon
        SpecialKey.Find -> FindIcon
    }

    fun spokenKey(context: Context): String = when (special()) {
        null -> keys.getOrNull(row * KCols + col).orEmpty()
        SpecialKey.Page -> context.getString(R.string.toob_speak_more)
        SpecialKey.Space -> context.getString(R.string.toob_speak_space)
        SpecialKey.Delete -> context.getString(R.string.toob_key_delete)
        SpecialKey.Voice -> context.getString(R.string.toob_speak_voice)
        SpecialKey.Find -> context.getString(R.string.toob_tab_search)
    }

    fun isVoiceAt(index: Int): Boolean = specials.keys[index] == SpecialKey.Voice

    fun showVoice(show: Boolean) {
        val next = if (show) VoiceKeys else PlainKeys
        if (next === specials) return
        val current = special()
        specials = next
        if (current != null) col = next.keys.indexOf(current).takeIf { it >= 0 } ?: next.keys.lastIndex
    }

    fun typed(key: Key, text: String): String? {
        val code = key.nativeKeyCode
        val added = when (code) {
            in 29..54 -> ('a' + (code - 29)).toString()
            in 7..16 -> ('0' + (code - 7)).toString()
            62 -> " "
            67 -> return text.dropLast(1)
            else -> return null
        }
        return if (text.length < MAX_QUERY) text + added else text
    }

    fun right(): Boolean {
        val free = if (row == SpecialRow) col < specials.keys.lastIndex else col < KCols - 1 && row * KCols + col < keys.lastIndex
        if (free) col++
        return free
    }

    fun move(key: Key): Boolean {
        when (key) {
            Key.DirectionLeft -> if (col > 0) col--
            Key.DirectionRight -> right()
            Key.DirectionUp -> if (row == SpecialRow) {
                val column = specials.toColumn[col]
                val above = (SpecialRow - 1 downTo 0).firstOrNull { it * KCols + column < keys.size }
                row = above ?: 0
                col = if (above != null) column else keys.lastIndex
            } else if (row > 0) {
                row--
            }
            Key.DirectionDown -> if (row < SpecialRow - 1 && (row + 1) * KCols + col < keys.size) {
                row++
            } else if (row < SpecialRow) {
                row = SpecialRow
                col = specials.fromColumn[col]
            }
            else -> return false
        }
        return true
    }

    fun press(text: String): String = when {
        special() == SpecialKey.Page -> { page = (page + 1) % pages.size; text }
        special() == SpecialKey.Delete -> text.dropLast(1)
        text.length >= MAX_QUERY -> text
        row == SpecialRow -> "$text "
        else -> SearchKeyboard.append(text, keys[row * KCols + col])
    }

    private companion object {
        const val MAX_QUERY = 60
    }
}

@Composable
internal fun KeyboardGrid(board: KeyboardState, active: Boolean, canSearch: Boolean, modifier: Modifier = Modifier, listening: Boolean = false) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KeyGap)) {
        for (row in 0 until SpecialRow) {
            Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                for (col in 0 until KCols) {
                    val letter = board.keys.getOrNull(row * KCols + col)
                    if (letter == null) Spacer(Modifier.size(KeyW, KeyH))
                    else LetterKey(SearchKeyboard.label(letter), active && board.row == row && board.col == col)
                }
            }
        }
        val count = board.specialCount
        val width = (KeyboardWidth - KeyGap * (count - 1)) / count
        Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            for (i in 0 until count) {
                LetterKey(
                    board.nextLabel, active && board.row == SpecialRow && board.col == i, Modifier.width(width), small = true,
                    primary = i == count - 1 && canSearch || listening && board.isVoiceAt(i),
                    icon = board.iconAt(i), live = listening && board.isVoiceAt(i),
                )
            }
        }
    }
}

@Composable
internal fun QueryField(query: String, modifier: Modifier, listening: Boolean = false) {
    val pulse = rememberPulseState(600)
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (listening) Icon(MicIcon, null, tint = AppColors.Accent, modifier = Modifier.size(16.dp).graphicsLayer { alpha = 0.4f + 0.6f * pulse.value })
        else Icon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        if (query.isEmpty()) {
            Text(stringResource(if (listening) R.string.lb_search_bar_hint_speech else R.string.toob_search_placeholder), color = Color.White.copy(alpha = if (listening) 0.7f else 0.35f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        } else {
            Text(query, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, modifier = Modifier.weight(1f, fill = false))
        }
        Box(Modifier.padding(start = 2.dp).width(2.dp).height(20.dp).graphicsLayer { alpha = 0.2f + 0.8f * pulse.value; compositingStrategy = CompositingStrategy.ModulateAlpha }.background(AppColors.Accent))
    }
}

@Composable
internal fun LetterKey(label: String, focused: Boolean, modifier: Modifier = Modifier.width(KeyW), small: Boolean = false, primary: Boolean = false, icon: ImageVector? = null, live: Boolean = false) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "keyF")
    val bg by animateColorAsState(
        when { focused -> Color.White; primary -> AppColors.Accent.copy(alpha = 0.75f); else -> Color.White.copy(alpha = 0.08f) },
        tween(180), label = "keyBg",
    )
    Box(
        modifier
            .height(KeyH)
            .graphicsLayer { val s = 1f + 0.1f * f.value; scaleX = s; scaleY = s }
            .background(bg, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, null, tint = if (live && focused) AppColors.Accent else if (focused) Color.Black else Color.White, modifier = Modifier.size(18.dp))
        else Text(label, color = if (focused) Color.Black else Color.White, fontSize = if (small) 11.sp else 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ConnectCard(focused: Boolean, modifier: Modifier) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(350, easing = PagePop), label = "connectCard")
    val light = f.value.coerceIn(0f, 1f)
    Row(
        modifier
            .graphicsLayer { val s = 1f + 0.05f * f.value; scaleX = s; scaleY = s }
            .width(380.dp)
            .heightIn(min = 75.dp)
            .background(androidx.compose.ui.graphics.lerp(Color(0xFF17171B), Color.White, light), RoundedCornerShape(14.dp))
            .border(1.dp, Color.White.copy(alpha = 0.12f * (1f - light)), RoundedCornerShape(14.dp))
            .padding(horizontal = 17.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(43.dp).background(Brush.verticalGradient(listOf(Color(0xFFFF2A35), Color(0xFFC00610))), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(PageIcons.connect, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.toob_connect_card), color = if (focused) Color.Black else Color.White, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.toob_connect_card_text), color = if (focused) Color(0xFF55555C) else AppColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SuggestionRow(text: String, focused: Boolean, index: Int) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(220, easing = Smooth), label = "sugF")
    Row(
        Modifier
            .fillMaxWidth()
            .height(42.dp)
            .staggerIn(index * 35, dy = 16f, durationMs = 380)
            .graphicsLayer { translationX = 9.dp.toPx() * f.value; val sc = 1f + 0.02f * f.value; scaleX = sc; scaleY = sc }
            .background(Color.White.copy(alpha = f.value), RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = if (focused) Color.Black.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = if (focused) Color.Black else Color.White.copy(alpha = 0.8f), fontSize = 18.sp, fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
