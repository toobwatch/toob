@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.tv.R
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
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.RowPager
import watch.toob.tv.redesign.data.SearchRepository
import watch.toob.tv.redesign.data.VideoCard
import java.util.Locale
import kotlinx.coroutines.CancellationException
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
private const val SpecialCount = 4
private val ColumnToSpecial = listOf(0, 1, 1, 2, 2, 3)
private val SpecialToColumn = listOf(0, 1, 3, 5)
private val SpaceIcon by lazy { lineIcon("M4 10v5h16v-5", 0f, 2.2f) }
private val DeleteIcon by lazy { lineIcon("M9 6h11a1 1 0 0 1 1 1v10a1 1 0 0 1 -1 1h-11l-6 -6zM12 9.5l5 5M17 9.5l-5 5", 0f, 2.2f) }
private val FindIcon by lazy { lineIcon("M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0M15.5 15.5L21 21", 0f, 2.6f) }

@Composable
internal fun SearchScreen(
    search: SearchRepository,
    active: Boolean,
    bar: BarControl,
    onUp: () -> Unit,
    onOpen: (VideoCard) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var showResults by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var inSuggestions by remember { mutableStateOf(false) }
    var sugSel by remember { mutableIntStateOf(0) }
    val board = remember { KeyboardState() }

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

    val scope = rememberCoroutineScope()
    val more = remember(submitted, attempt) { MoreResults() }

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

    val backFromResults: () -> Boolean = { if (showResults) { showResults = false; true } else false }

    LightCrossfade(showResults, animationSpec = tween(350), label = "searchMode") { results1 ->
        val inResults = results1
        if (!inResults) {
            RegisterKeys(active && !showResults) { k ->
                val typed = board.typed(k, query)
                when {
                    typed != null -> query = typed
                    !inSuggestions -> when {
                        k == Key.DirectionRight -> if (!board.right() && suggestions.isNotEmpty()) { inSuggestions = true; sugSel = 0 }
                        k == Key.DirectionUp && board.row == 0 -> onUp()
                        board.move(k) -> {}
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
            SearchInput(query, suggestions, inSuggestions && active, sugSel, board, active)
        } else {
            val a = active && showResults
            when (val r = results) {
                Load.Loading -> LoadingView(a, onUp = { showResults = false }, onBack = backFromResults)
                is Load.Failed -> StatusScreen(
                    stringResource(R.string.toob_search_failed), stringResource(R.string.toob_feed_failed), stringResource(R.string.toob_retry), a,
                    onUp = { showResults = false }, onBack = backFromResults, onEnter = { attempt++ },
                )
                is Load.Content -> {
                    val flat = remember(r, more.items) { (r.rows.flatMap { it.items } + more.items).distinctBy { it.key } }
                    if (flat.isEmpty()) {
                        StatusScreen(
                            stringResource(R.string.toob_search_none_title), stringResource(R.string.toob_search_none_body, submitted),
                            null, a, onUp = { showResults = false }, icon = Icons.Filled.Search, onBack = backFromResults,
                        )
                    } else {
                        GridScreen(
                            title = stringResource(R.string.toob_search_results, submitted), subtitle = pluralStringResource(R.plurals.toob_n_videos, flat.size, flat.size), kicker = stringResource(R.string.toob_search_kicker),
                            items = flat, active = a, bar = bar, topInset = 175.dp, onOpen = onOpen,
                            onUp = { showResults = false }, onBack = backFromResults,
                            onNearEnd = { more.load(scope, search as? RowPager, r.rows, flat) },
                        )
                    }
                }
            }
        }
    }
}

internal class MoreResults {
    var items by mutableStateOf(emptyList<VideoCard>())
        private set
    private var loading = false
    private val finished = HashSet<String>()

    fun load(scope: CoroutineScope, pager: RowPager?, rows: List<FeedRow>, known: List<VideoCard>) {
        if (pager == null || loading) return
        val open = rows.asReversed().filter { it.key !in finished }
        if (open.isEmpty()) return
        loading = true
        scope.launch {
            for (row in open) {
                val next = try {
                    pager.more(row.copy(items = known))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
                if (next.isNotEmpty()) {
                    items = items + next
                    break
                }
                finished += row.key
            }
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
) {
    Row(Modifier.fillMaxSize().padding(start = StartX, top = 95.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        Column(Modifier.width(KeyboardWidth)) {
            QueryField(query, Modifier.staggerIn(100))
            Spacer(Modifier.height(12.dp))
            KeyboardGrid(board, active && !sugActive, query.isNotBlank(), Modifier.staggerIn(180, dy = 30f))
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

internal class KeyboardState {
    private val pages = SearchKeyboard.pages(Locale.getDefault().language)
    private var page by mutableIntStateOf(0)
    var row by mutableIntStateOf(0)
        private set
    var col by mutableIntStateOf(0)
        private set

    val keys: List<String> get() = pages[page]
    val nextLabel: String get() = pages[(page + 1) % pages.size].take(3).joinToString("")
    val onSearch: Boolean get() = row == SpecialRow && col == SpecialCount - 1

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
        val free = if (row == SpecialRow) col < SpecialCount - 1 else col < KCols - 1 && row * KCols + col < keys.lastIndex
        if (free) col++
        return free
    }

    fun move(key: Key): Boolean {
        when (key) {
            Key.DirectionLeft -> if (col > 0) col--
            Key.DirectionRight -> right()
            Key.DirectionUp -> if (row == SpecialRow) {
                val column = SpecialToColumn[col]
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
                col = ColumnToSpecial[col]
            }
            else -> return false
        }
        return true
    }

    fun press(text: String): String = when {
        row == SpecialRow && col == 0 -> { page = (page + 1) % pages.size; text }
        row == SpecialRow && col == 2 -> text.dropLast(1)
        text.length >= MAX_QUERY -> text
        row == SpecialRow -> "$text "
        else -> SearchKeyboard.append(text, keys[row * KCols + col])
    }

    private companion object {
        const val MAX_QUERY = 60
    }
}

@Composable
internal fun KeyboardGrid(board: KeyboardState, active: Boolean, canSearch: Boolean, modifier: Modifier = Modifier) {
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
        val width = (KeyboardWidth - KeyGap * (SpecialCount - 1)) / SpecialCount
        Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            for (i in 0 until SpecialCount) {
                LetterKey(
                    board.nextLabel, active && board.row == SpecialRow && board.col == i, Modifier.width(width), small = true,
                    primary = i == SpecialCount - 1 && canSearch,
                    icon = when (i) { 1 -> SpaceIcon; 2 -> DeleteIcon; 3 -> FindIcon; else -> null },
                )
            }
        }
    }
}

@Composable
internal fun QueryField(query: String, modifier: Modifier) {
    val pulse = rememberPulseState(600)
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        if (query.isEmpty()) {
            Text(stringResource(R.string.toob_search_placeholder), color = Color.White.copy(alpha = 0.35f), fontSize = 14.sp, maxLines = 1)
        } else {
            Text(query, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, modifier = Modifier.weight(1f, fill = false))
        }
        Box(Modifier.padding(start = 2.dp).width(2.dp).height(20.dp).graphicsLayer { alpha = 0.2f + 0.8f * pulse.value; compositingStrategy = CompositingStrategy.ModulateAlpha }.background(AppColors.Accent))
    }
}

@Composable
internal fun LetterKey(label: String, focused: Boolean, modifier: Modifier = Modifier.width(KeyW), small: Boolean = false, primary: Boolean = false, icon: ImageVector? = null) {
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
        if (icon != null) Icon(icon, null, tint = if (focused) Color.Black else Color.White, modifier = Modifier.size(18.dp))
        else Text(label, color = if (focused) Color.Black else Color.White, fontSize = if (small) 11.sp else 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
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
        Icon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = if (focused) Color.Black else Color.White.copy(alpha = 0.8f), fontSize = 18.sp, fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
