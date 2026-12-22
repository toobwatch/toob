package watch.toob.tv.redesign.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import watch.toob.tv.redesign.data.AccountRepository
import watch.toob.tv.redesign.data.DetailsRepository
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.MetaRepository
import watch.toob.tv.redesign.data.RowPager
import watch.toob.tv.redesign.data.SearchRepository
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionsRepository
import watch.toob.tv.redesign.data.SettingsRepository
import watch.toob.tv.redesign.data.VideoCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

internal val LocalOpenInfo = androidx.compose.runtime.staticCompositionLocalOf<(VideoCard) -> Unit> { {} }

internal fun Key.isMenu() = this == Key.Menu

class AppServices(
    val sections: SectionsRepository,
    val search: SearchRepository,
    val settings: SettingsRepository,
    val details: DetailsRepository,
    val account: AccountRepository,
    val childMode: () -> Boolean = { false },
    val largeHome: () -> Boolean = { false },
    val showShorts: () -> Boolean = { true },
    val meta: MetaRepository? = null,
    val onPlay: (VideoCard) -> Unit,
)

class NavState {
    var childMode = false
    var tab by mutableIntStateOf(1)
    val subs = mutableStateMapOf<Int, Int>()
}

internal class BarControl {
    var ambient by mutableStateOf(DefaultAmbient)
    var ambientSoft by mutableStateOf(true)
    var ambientCentered by mutableStateOf(false)
    var away by mutableStateOf(false)
    val dim = mutableFloatStateOf(0f)
    var heroes by mutableIntStateOf(0)
}

internal class KeyHost {
    var owner: Any? = null
    var handler: ((Key) -> Boolean)? = null
    var back: (() -> Boolean)? = null
}

internal val LocalKeyHost = compositionLocalOf { KeyHost() }

@Composable
internal fun RegisterKeys(active: Boolean, onBack: (() -> Boolean)? = null, onKey: (Key) -> Boolean) {
    val host = LocalKeyHost.current
    val token = remember { Any() }
    SideEffect {
        if (active) {
            host.owner = token
            host.handler = onKey
            host.back = onBack
        } else if (host.owner === token) {
            host.owner = null
            host.handler = null
            host.back = null
        }
    }
    DisposableEffect(token) {
        onDispose {
            if (host.owner === token) {
                host.owner = null
                host.handler = null
                host.back = null
            }
        }
    }
}

internal fun Key.isEnter() = this == Key.DirectionCenter || this == Key.Enter || this == Key.NumPadEnter

internal sealed interface Load {
    data object Loading : Load
    data class Content(val rows: List<FeedRow>) : Load
    data class Failed(val message: String) : Load
}

internal class SectionStore(private val repo: SectionsRepository, private val scope: CoroutineScope) {
    val states = mutableStateMapOf<String, Load>()
    private val jobs = HashMap<String, Job>()

    fun ensure(section: Section) {
        if (!states.containsKey(section.id)) start(section)
    }

    fun reload(section: Section) {
        jobs[section.id]?.cancel()
        start(section)
    }

    private fun start(section: Section) {
        val id = section.id
        states[id] = Load.Loading
        jobs[id] = scope.launch {
            repo.feed(section)
                .catch { states[id] = Load.Failed(it.message ?: it.javaClass.simpleName) }
                .collect { states[id] = Load.Content(withExtra(it)) }
            if (states[id] is Load.Loading) states[id] = Load.Content(emptyList())
        }
    }

    private val pager = repo as? RowPager
    private val extra = HashMap<String, List<VideoCard>>()
    private val loadingMore = HashSet<String>()
    private val finished = HashSet<String>()

    private fun withExtra(rows: List<FeedRow>): List<FeedRow> =
        if (extra.isEmpty()) rows else rows.map { row -> extra[row.key]?.let { row.copy(items = row.items + it) } ?: row }

    fun loadMore(sectionId: String, rowKey: String) {
        val p = pager ?: return
        if (rowKey in loadingMore || rowKey in finished) return
        val row = (states[sectionId] as? Load.Content)?.rows?.firstOrNull { it.key == rowKey } ?: return
        loadingMore += rowKey
        scope.launch {
            val more = try { p.more(row) } catch (e: Exception) { emptyList() }
            loadingMore -= rowKey
            if (more.isEmpty()) {
                finished += rowKey
                return@launch
            }
            extra[rowKey] = extra[rowKey].orEmpty() + more
            val current = states[sectionId] as? Load.Content ?: return@launch
            states[sectionId] = Load.Content(current.rows.map { if (it.key == rowKey) it.copy(items = it.items + more) else it })
        }
    }
}
