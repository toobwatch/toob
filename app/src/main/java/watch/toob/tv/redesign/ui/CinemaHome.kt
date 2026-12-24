@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import watch.toob.common.app.models.local.LocalHistory
import watch.toob.tv.R
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.MetaRepository
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.youtube.DeArrowCards
import watch.toob.tv.redesign.youtube.OriginalTitles
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val HeroDelayMs = 220L
private const val HeroTitleWaitMs = 600L

@Composable
internal fun RowsScreen(
    allRows: List<FeedRow>,
    active: Boolean,
    bar: BarControl,
    hasChips: Boolean,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    onRowNearEnd: ((FeedRow) -> Unit)? = null,
    fresh: Set<String> = emptySet(),
    onRow: ((String) -> Unit)? = null,
    startAt: String? = null,
    metas: MetaRepository? = null,
) {
    val rows = remember(allRows) { allRows.filter { it.items.isNotEmpty() } }
    if (rows.isEmpty()) return

    val start = remember { startAt?.let { spotOf(rows, it) } }
    var r by remember { mutableIntStateOf(start?.first ?: 0) }
    val cols = remember { mutableStateMapOf<String, Int>().apply { start?.let { put(rows[it.first].key, it.second) } } }
    val seen = remember { HashSet<String>() }
    val shownRows = remember { arrayOf(rows) }
    val touched = remember { booleanArrayOf(false) }
    if (shownRows[0] !== rows) {
        val before = shownRows[0]
        val key = before.getOrNull(r)?.key
        rows.indexOfFirst { it.key == key }.takeIf { it >= 0 && (r > 0 || touched[0] && active && isHomeRow(key)) }?.let { r = it }
        if (r > 0) rowAfterGone(before, rows, key)?.let { r = it }
        before.forEach { old ->
            val col = cols[old.key] ?: 0
            if (col > 0) rows.firstOrNull { it.key == old.key }?.let { cols[old.key] = followOwn(old, it, col) }
        }
        shownRows[0] = rows
    }

    val ri = r.coerceIn(0, rows.lastIndex)
    val ci = (cols[rows[ri].key] ?: 0).coerceIn(0, rows[ri].items.lastIndex)
    val cur = rows[ri].items[ci]
    if (onRowNearEnd != null) {
        val nearRow = rows[ri]
        LaunchedEffect(nearRow.key, nearRow.items.size, if (ci >= nearRow.items.size - 5) ci else -1) {
            if (ci >= nearRow.items.size - 5) onRowNearEnd(nearRow)
        }
    }
    if (onRow != null) SideEffect { onRow(rows[ri].key) }
    val tops = remember(rows) { rows.runningFold(0.dp) { top, row -> top + rowHeight(row) }.dropLast(1) }
    val local = remember(rows) { LocalHistory.isActive }
    val animR = animateFloatAsState(ri.toFloat(), tween(800, easing = Smooth), label = "animR")

    var hero by remember { mutableStateOf(cur.improvedNow()) }
    LaunchedEffect(cur.key, OriginalTitles.enabled, DeArrowCards.titles, DeArrowCards.images) {
        delay(HeroDelayMs)
        val loading = async { cur.improved() }
        val quick = withTimeoutOrNull(HeroTitleWaitMs) { loading.await() }
        hero = quick ?: cur
        if (quick == null) hero = loading.await()
    }
    val context = LocalContext.current
    LaunchedEffect(hero.key) {
        bar.ambientSoft = true
        ambientColor(context, hero.thumbnailUrl)?.let { bar.ambient = it }
    }
    DisposableEffect(Unit) {
        bar.heroes++
        onDispose {
            bar.heroes--
            if (bar.heroes <= 0) bar.dim.floatValue = 0f
        }
    }

    val openInfo = LocalOpenInfo.current
    val freshText = stringResource(R.string.toob_own_new_video)
    val speak = {
        val row = rows[r.coerceIn(0, rows.lastIndex)]
        val card = row.items[(cols[row.key] ?: 0).coerceIn(0, row.items.lastIndex)]
        card.speech(context, row.title, freshText.takeIf { row.key == ChannelsKey && card.videoId in fresh })
    }
    RegisterKeys(active, ok = { OkMode.Menu }, speak = speak) { k ->
        touched[0] = true
        val rr = r.coerceIn(0, rows.lastIndex)
        val row = rows[rr]
        val c = (cols[row.key] ?: 0).coerceIn(0, row.items.lastIndex)
        when {
            k == Key.DirectionLeft -> if (c > 0) cols[row.key] = c - 1
            k == Key.DirectionRight -> if (c < row.items.lastIndex) cols[row.key] = c + 1
            k == Key.DirectionUp -> if (rr > 0) r = rr - 1 else onUp()
            k == Key.DirectionDown -> if (rr < rows.lastIndex) r = rr + 1
            k.isEnter() -> onOpen(row.items[c])
            k.isMenu() -> openInfo(row.items[c])
            else -> return@RegisterKeys false
        }
        true
    }

    Box(Modifier.fillMaxSize()) {
        HeroBackdrop(hero)
        HeroScrims()
        LightCrossfade(
            targetState = hero,
            animationSpec = tween(350),
            modifier = Modifier.fillMaxSize(),
            label = "heroInfo",
        ) { c ->
            val shownIn = rows.firstOrNull { rw -> rw.items.any { it.key == c.key } }
            HeroInfo(c, shownIn?.title ?: "", if (hasChips) 102.dp else 82.dp, active, shownIn?.key.orEmpty(), c.videoId in fresh, metas)
        }

        for (i in rowsInView(animR, ri, rows.lastIndex, ahead = 2)) {
            key(rows[i].key) {
                RowView(
                    row = rows[i],
                    index = i,
                    animR = animR,
                    col = (cols[rows[i].key] ?: 0).coerceIn(0, rows[i].items.lastIndex),
                    active = active && i == ri,
                    seen = seen,
                    onScreen = i in ri..ri + 1,
                    tops = tops,
                    tag = tagOf(rows[i].key, local),
                    fresh = fresh,
                )
            }
        }
    }
}

@Composable
internal fun CinemaHome(
    homeRows: List<FeedRow>,
    services: AppServices,
    store: SectionStore,
    signedIn: Boolean,
    active: Boolean,
    bar: BarControl,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    otherwise: @Composable () -> Unit,
) {
    val sections = remember(services.sections, appLanguage()) { services.sections.sections() }
    val history = remember(sections, signedIn) { sections.firstOrNull { it.id == SectionIds.HISTORY }?.takeIf { !signedIn } }
    var played by remember { mutableStateOf(false) }
    val continued = rememberUnfinished(services, history, store, signedIn, played) { played = false }
    val favorites = rememberFavorites(services)
    val continueRow = remember(store) { ContinueRow() }
    val continueTitle = stringResource(R.string.toob_continue_watching)
    val favoritesTitle = stringResource(R.string.toob_favorites)
    val rows = remember(homeRows, continued, favorites, continueTitle, favoritesTitle) {
        val filled = homeRows.filter { it.items.isNotEmpty() }
        val extra = listOfNotNull(
            continueRow.merge(continued, null).takeIf { it.isNotEmpty() }?.let { FeedRow(ContinueKey, continueTitle, it) },
            favorites.takeIf { it.isNotEmpty() }?.let { FeedRow(FavoritesKey, favoritesTitle, it) },
        )
        filled.take(1) + extra + filled.drop(1)
    }
    if (rows.isEmpty()) {
        otherwise()
        return
    }
    RowsScreen(
        rows, active, bar, hasChips = false,
        onOpen = { card -> played = true; onOpen(card) },
        onUp = onUp,
        onRowNearEnd = { row -> if (row.key != ContinueKey && row.key != FavoritesKey) store.loadMore(SectionIds.HOME, row.key) },
        onRow = { key -> continueRow.focused = key == ContinueKey },
        metas = services.meta,
    )
}
