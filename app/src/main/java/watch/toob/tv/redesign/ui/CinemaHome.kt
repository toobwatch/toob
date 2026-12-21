@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.VideoCard
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun RowsScreen(
    allRows: List<FeedRow>,
    active: Boolean,
    bar: BarControl,
    hasChips: Boolean,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    onRowNearEnd: ((FeedRow) -> Unit)? = null,
) {
    val rows = remember(allRows) { allRows.filter { it.items.isNotEmpty() } }
    if (rows.isEmpty()) return

    var r by remember { mutableIntStateOf(0) }
    val cols = remember { mutableStateMapOf<String, Int>() }
    val seen = remember { HashSet<String>() }

    val ri = r.coerceIn(0, rows.lastIndex)
    val ci = (cols[rows[ri].key] ?: 0).coerceIn(0, rows[ri].items.lastIndex)
    val cur = rows[ri].items[ci]
    if (onRowNearEnd != null) {
        val nearRow = rows[ri]
        LaunchedEffect(nearRow.key, nearRow.items.size, ci >= nearRow.items.size - 5) {
            if (ci >= nearRow.items.size - 5) onRowNearEnd(nearRow)
        }
    }
    val animR = animateFloatAsState(ri.toFloat(), tween(800, easing = Smooth), label = "animR")

    var hero by remember { mutableStateOf(cur) }
    LaunchedEffect(cur.key) {
        delay(220)
        hero = cur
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
    RegisterKeys(active) { k ->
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
        ) { c -> HeroInfo(c, rows.firstOrNull { rw -> rw.items.any { it.key == c.key } }?.title ?: "", if (hasChips) 102.dp else 82.dp) }

        for (i in max(0, ri - 1)..min(rows.lastIndex, ri + 2)) {
            key(rows[i].key) {
                RowView(
                    row = rows[i],
                    index = i,
                    animR = animR,
                    col = (cols[rows[i].key] ?: 0).coerceIn(0, rows[i].items.lastIndex),
                    active = active && i == ri,
                    seen = seen,
                )
            }
        }
    }
}
