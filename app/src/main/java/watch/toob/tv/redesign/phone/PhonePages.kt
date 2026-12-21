package watch.toob.tv.redesign.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import watch.toob.tv.R
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.RowPager
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.BrandMark
import watch.toob.tv.redesign.ui.InterFamily
import watch.toob.tv.redesign.ui.Load
import watch.toob.tv.redesign.ui.MoreResults
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.SectionStore
import watch.toob.tv.redesign.ui.staggerIn

private const val HERO_MS = 6500

internal class PageMetrics(val width: Dp, val height: Dp, val top: Dp, val bottom: Dp, val wide: Boolean) {
    var narrow = false
    val side get() = if (wide) 48.dp else if (narrow) 12.dp else 20.dp
    val columns = if (wide) ((width - side * 2) / 260.dp).toInt().coerceIn(2, 5) else if (width > 600.dp) 2 else 1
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
                            compact && columns == 1 -> ListCard(card.title, card.subtitle(), { Thumb(card, it, 13.dp) }, onLong = { actions.menu(card) }) { actions.open(card) }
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
internal fun SearchPage(services: AppServices, m: PageMetrics, actions: CardActions, onVoice: ((String) -> Unit) -> Unit, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    var again by remember { mutableIntStateOf(0) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val more = remember(submitted, attempt) { MoreResults() }

    LaunchedEffect(again) { delay(if (again == 0) 350 else 0); runCatching { focus.requestFocus() } }

    fun submit(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        query = t
        submitted = t
        typing = false
        focusManager.clearFocus(force = true)
        keyboard?.hide()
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

    Column(Modifier.fillMaxSize().padding(top = m.top)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 5.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.press(.86f, onClick = onBack).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
        Row(
            Modifier.weight(1f).height(42.dp).background(Color(0xFF232323), CircleShape).padding(start = 16.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Txt(stringResource(R.string.toob_search_hint), 16f, weight = 500, color = Color.White.copy(alpha = .45f))
                if (typing || submitted.isBlank()) BasicTextField(
                    query, { query = it.take(80); typing = true },
                    Modifier.fillMaxWidth().focusRequester(focus),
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
        val inner = PageMetrics(m.width, m.height, 0.dp, m.bottom, m.wide).also { it.narrow = true }
        if (typing || submitted.isBlank()) {
            LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = m.bottom)) {
                itemsIndexed(suggestions, key = { _, s -> s }) { i, s ->
                    Row(
                        Modifier.fillMaxWidth().staggerIn(i * 35, dy = 20f, durationMs = 380).press(.98f) { submit(s) }.padding(horizontal = m.side + 2.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Glyph(PhoneIcons.search, 18.dp, Faint)
                        Txt(s, 16.5f, Modifier.weight(1f), weight = 700)
                        Box(Modifier.press { query = "$s "; again++ }.size(28.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.fill, 17.dp, Faint) }
                    }
                }
            }
        } else when (val r = results) {
            Load.Loading -> LoadingFeed(Modifier.padding(top = 8.dp))
            is Load.Failed -> Centered(inner) { Notice(stringResource(R.string.toob_search_failed), stringResource(R.string.toob_feed_failed), stringResource(R.string.toob_retry)) { attempt++ } }
            is Load.Content -> {
                val flat = remember(r, more.items) { (r.rows.flatMap { it.items } + more.items).distinctBy { it.key } }
                if (flat.isEmpty()) Centered(inner) { Notice(stringResource(R.string.toob_search_none_title), stringResource(R.string.toob_search_none_body, submitted), null) }
                else CardGrid(flat, inner, 0.dp, actions, compact = true) { more.load(scope, services.search as? RowPager, r.rows, flat) }
            }
        }
    }
}
