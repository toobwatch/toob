package watch.toob.tv.redesign.ui

import android.os.SystemClock
import android.util.Log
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
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import watch.toob.sharedutils.locale.LocaleUtility
import watch.toob.tv.redesign.data.AccountRepository
import watch.toob.tv.redesign.data.DetailsRepository
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.MetaRepository
import watch.toob.tv.redesign.data.OwnRepository
import watch.toob.tv.redesign.data.RowPager
import watch.toob.tv.redesign.data.SearchRepository
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.SectionsRepository
import watch.toob.tv.redesign.data.SettingsRepository
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.search.VoiceInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.drop
import watch.toob.common.app.models.local.LocalChanges
import watch.toob.common.app.models.local.LocalSubscriptions

internal val LocalOpenInfo = androidx.compose.runtime.staticCompositionLocalOf<(VideoCard) -> Unit> { {} }

internal fun Key.isMenu() = this == Key.Menu

@Composable
internal fun appLanguage(): String {
    val context = LocalContext.current
    return LocalConfiguration.current.let { LocaleUtility.getCurrentLocale(context).toString() }
}

data class ContentFilter(val hidden: List<Int>, val blocked: Set<String>) {
    fun onlyBlocksMore(before: ContentFilter?): Boolean =
        before != null && before.hidden == hidden && blocked.containsAll(before.blocked)
}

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
    val own: OwnRepository? = null,
    val voice: VoiceInput? = null,
    val hideShorts: () -> Boolean = { false },
    val contentFilter: () -> ContentFilter? = { null },
    val blockedChanges: () -> Int = { 0 },
    val onMenu: (VideoCard) -> Unit = {},
    val hasMenu: (VideoCard) -> Boolean = { false },
    val onPlay: (VideoCard) -> Unit,
    val onPlayRow: ((VideoCard, FeedRow) -> Unit)? = null,
    val onConnect: () -> Unit = {},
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

internal object HomeWish {
    private var isOpen = false

    fun make() {
        isOpen = true
    }

    fun take(): Boolean = isOpen.also { isOpen = false }
}

internal class KeyHost {
    var owner: Any? = null
    var handler: ((Key) -> Boolean)? = null
    var back: (() -> Boolean)? = null
    var ok: (() -> OkMode)? = null
    var repeating = false
    var resting: Any? = null
    var speak by mutableStateOf<(() -> String?)?>(null)
}

internal enum class OkMode { Once, Menu, Repeat }

internal class OkPress(private val host: KeyHost) {
    private var pressed = false
    private var held = false
    private var mode = OkMode.Once

    fun handle(event: KeyEvent, modeNow: () -> OkMode, send: (Key) -> Boolean): Boolean {
        val key = event.key
        val down = event.type == KeyEventType.KeyDown
        if (down) host.repeating = event.nativeKeyEvent.repeatCount > 0
        if (!key.isEnter()) return down && send(key)
        if (down && event.nativeKeyEvent.repeatCount == 0) {
            pressed = true
            held = false
            mode = modeNow()
            if (mode != OkMode.Menu) send(key)
        } else if (down && pressed) {
            if (mode == OkMode.Repeat && modeNow() == OkMode.Repeat) send(key)
            if (mode == OkMode.Menu && !held) {
                held = true
                if (modeNow() == OkMode.Menu) send(Key.Menu)
            }
        } else if (event.type == KeyEventType.KeyUp) {
            if (pressed && mode == OkMode.Menu && !held && modeNow() == OkMode.Menu) send(key)
            pressed = false
        }
        return true
    }
}

internal val LocalKeyHost = compositionLocalOf { KeyHost() }

@Composable
internal fun NothingToFocus(active: Boolean, onUp: () -> Unit) {
    val host = LocalKeyHost.current
    val token = remember { Any() }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        host.resting = token
        onUp()
    }
    DisposableEffect(token) { onDispose { if (host.resting === token) host.resting = null } }
}

@Composable
internal fun RegisterKeys(active: Boolean, onBack: (() -> Boolean)? = null, ok: () -> OkMode = { OkMode.Once }, speak: (() -> String?)? = null, onKey: (Key) -> Boolean) {
    val host = LocalKeyHost.current
    val token = remember { Any() }
    SideEffect {
        if (active) {
            host.owner = token
            host.handler = onKey
            host.back = onBack
            host.ok = ok
            host.speak = speak
        } else if (host.owner === token) {
            host.owner = null
            host.handler = null
            host.back = null
            host.ok = null
            host.speak = null
        }
    }
    DisposableEffect(token) {
        onDispose {
            if (host.owner === token) {
                host.owner = null
                host.handler = null
                host.back = null
                host.ok = null
                host.speak = null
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

@Composable
internal fun FollowOwnChanges(store: SectionStore, signedIn: Boolean) {
    if (signedIn) return
    LaunchedEffect(store) {
        var known = LocalSubscriptions.read().mapTo(HashSet()) { it.id }
        LocalChanges.subscriptions.collect {
            val now = LocalSubscriptions.read().mapTo(HashSet()) { it.id }
            if (now != known) store.markStale(SectionIds.SUBSCRIPTIONS, keepOlder = false)
            known = now
        }
    }
    LaunchedEffect(store) {
        LocalChanges.history.drop(1).collect { store.markStale(SectionIds.HISTORY, keepOlder = false) }
    }
}

internal suspend fun <T : Any> withRetries(pauses: LongArray, block: suspend () -> T): T? {
    for (pause in pauses) {
        delay(pause)
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Retries", "Attempt failed: ${e.message}")
        }
    }
    return null
}

internal val PageRetries = longArrayOf(0L, 2_000L, 6_000L)
private val RefreshRetries = longArrayOf(0L, 8_000L, 30_000L)
private const val REFRESH_GAP_MS = 10_000L
private val KeepsEverything = setOf(SectionIds.HISTORY, SectionIds.PLAYLISTS)

internal fun followCard(before: List<VideoCard>, after: List<VideoCard>, index: Int): Int {
    val card = before.getOrNull(index) ?: return index
    if (index == 0 || after.getOrNull(index)?.key == card.key) return index
    val same = after.indexOfFirst { it.key == card.key }
    if (same >= 0) return same
    val moved = after.indexOfFirst { it.videoId == card.videoId }
    if (moved >= 0) return moved
    val left = after.mapTo(HashSet()) { it.key }
    val kept = before.filter { it.key in left }
    if (kept.isEmpty() || kept.indices.any { after.getOrNull(it)?.key != kept[it].key }) return index
    return before.subList(0, index).count { it.key in left }.coerceAtMost(after.lastIndex)
}

internal class SectionStore(private val repo: SectionsRepository, private val scope: CoroutineScope) {
    private class Mark(val keepOlder: Boolean, val delayMs: Long)

    val states = mutableStateMapOf<String, Load>()
    var staleness by mutableIntStateOf(0)
        private set
    private val jobs = HashMap<String, Job>()
    private val stale = HashMap<String, Mark>()
    private val refreshing = HashMap<String, Mark>()
    private val refreshes = HashMap<String, Job>()
    private val loadedAt = HashMap<String, Long>()
    private var drops = 0

    fun ensure(section: Section) {
        val mark = stale[section.id]
        if (!states.containsKey(section.id)) start(section) else if (mark != null) renew(section, mark)
    }

    fun reload(section: Section) {
        jobs[section.id]?.cancel()
        refreshes.remove(section.id)?.cancel()
        start(section)
    }

    fun isLoading(section: Section): Boolean = jobs[section.id]?.isActive == true

    suspend fun recover(section: Section): Boolean {
        val since = drops
        val rows = try {
            repo.feed(section).last()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Recover", "Attempt failed: ${e.message}")
            return false
        }
        if (states[section.id] !is Load.Failed) return true
        states[section.id] = Load.Content(visible(section.id, rows, since))
        loadedAt[section.id] = SystemClock.elapsedRealtime()
        return true
    }

    fun refresh(section: Section) {
        val id = section.id
        when (states[id]) {
            is Load.Content -> {
                if (SystemClock.elapsedRealtime() - (loadedAt[id] ?: 0L) < REFRESH_GAP_MS || refreshes[id]?.isActive == true) return
                stale[id] = Mark(keepOlder = true, delayMs = 0L)
                ensure(section)
            }
            is Load.Failed -> reload(section)
            else -> ensure(section)
        }
    }

    fun markStale(only: String? = null, keepOlder: Boolean = true, delayMs: Long = 0L) {
        val ids = if (only == null) states.keys.toList() else listOf(only).filter { it in states }
        ids.forEach { id -> stale[id] = Mark(keepOlder && stale[id]?.keepOlder != false, delayMs) }
        staleness++
    }

    fun dropHidden() {
        drops++
        val emptied = ArrayList<String>()
        states.keys.filter { it !in KeepsEverything }.forEach { id ->
            val shown = states[id] as? Load.Content ?: return@forEach
            shown.rows.forEach { row -> extra[row.key]?.let { extra[row.key] = it.filterNot(repo::isHidden) } }
            val rows = withoutHidden(shown.rows)
            if (rows == shown.rows) return@forEach
            if (rows.isEmpty()) emptied += id
            states[id] = if (rows.isEmpty()) Load.Loading else Load.Content(rows)
        }
        if (emptied.isEmpty()) return
        emptied.forEach { id -> stale[id] = Mark(keepOlder = false, delayMs = 0L) }
        staleness++
    }

    private fun withoutHidden(rows: List<FeedRow>): List<FeedRow> = rows.mapNotNull { row ->
        val items = row.items.filterNot(repo::isHidden)
        if (items.size == row.items.size) row else if (items.isEmpty()) null else row.copy(items = items)
    }

    private fun visible(id: String, rows: List<FeedRow>, since: Int): List<FeedRow> =
        if (drops == since || id in KeepsEverything) rows else withoutHidden(rows)

    private fun start(section: Section) {
        val id = section.id
        stale.remove(id)
        states[id] = Load.Loading
        val since = drops
        jobs[id] = scope.launch {
            repo.feed(section)
                .catch { states[id] = Load.Failed(it.message ?: it.javaClass.simpleName) }
                .collect { states[id] = Load.Content(visible(id, withExtra(it), since)) }
            if (states[id] is Load.Loading) states[id] = Load.Content(emptyList())
            loadedAt[id] = SystemClock.elapsedRealtime()
        }
    }

    private fun renew(section: Section, mark: Mark) {
        val id = section.id
        val loading = jobs[id]?.isActive == true
        if (states[id] !is Load.Content || loading) {
            if (loading && mark.keepOlder) stale.remove(id) else reload(section)
            return
        }
        if (refreshing[id] === mark && refreshes[id]?.isActive == true) return
        refreshes[id]?.cancel()
        refreshing[id] = mark
        refreshes[id] = scope.launch {
            delay(mark.delayMs)
            keepShown()
            val since = drops
            val rows = visible(id, withRetries(RefreshRetries) { repo.fresh(section).last() } ?: return@launch, since)
            val shown = (states[id] as? Load.Content)?.rows.orEmpty()
            states[id] = Load.Content(blend(shown, rows, mark.keepOlder))
            loadedAt[id] = SystemClock.elapsedRealtime()
            if (stale[id] === mark) stale.remove(id)
        }
    }

    private fun keepShown() {
        val shown = states.values.toList().filterIsInstance<Load.Content>().flatMap { it.rows }
        repo.keep(shown.map { row -> pages[row.key]?.let { row.copy(key = it) } ?: row })
    }

    private fun blend(shown: List<FeedRow>, fresh: List<FeedRow>, keepOlder: Boolean): List<FeedRow> {
        val unmatched = shown.toMutableList()
        val single = shown.size == 1 && fresh.size == 1
        return fresh.map { row ->
            val at = if (single) 0 else unmatched.indexOfFirst { it.title == row.title }
            if (at < 0) return@map row
            val before = unmatched.removeAt(at)
            val spare = before.items.toMutableList()
            val items = row.items.map { card ->
                val same = spare.indexOfFirst { it.videoId == card.videoId && it.copy(key = card.key) == card }
                if (same >= 0) spare.removeAt(same) else card
            }
            val known = items.mapTo(HashSet()) { it.videoId }
            val joins = keepOlder && before.key in extra && before.items.any { it.videoId in known }
            if (!joins) {
                pages[before.key] = row.key
                extra.remove(before.key)
                finished.remove(before.key)
                settled.remove(before.key)
            }
            row.copy(key = before.key, items = if (joins) items + before.items.filter { it.videoId !in known } else items)
        }
    }

    private val pager = repo as? RowPager
    private val extra = HashMap<String, List<VideoCard>>()
    private val pages = HashMap<String, String>()
    private val loadingMore = HashSet<String>()
    private val finished = HashSet<String>()
    private val settled = mutableStateMapOf<String, Boolean>()

    private fun withExtra(rows: List<FeedRow>): List<FeedRow> =
        if (extra.isEmpty()) rows else rows.map { row -> extra[row.key]?.let { row.copy(items = row.items + it) } ?: row }

    fun shortsRow(card: VideoCard): FeedRow? {
        val shorts = (states[SectionIds.SHORTS] as? Load.Content)?.rows.orEmpty()
        if (shorts.any { row -> row.items.any { it.key == card.key } }) {
            val last = shorts.last()
            return last.copy(key = pages[last.key] ?: last.key, items = shorts.flatMap { it.items }.distinctBy { it.videoId })
        }
        if (!card.short) return null
        val shown = states.entries.filter { it.key !in KeepsEverything }.mapNotNull { it.value as? Load.Content }.flatMap { it.rows }
        val row = shown.firstOrNull { row -> row.items.any { it.key == card.key } } ?: return null
        val only = row.items.filter { it.short }
        return if (only.size == row.items.size) row.copy(key = pages[row.key] ?: row.key) else row.copy(key = "", items = only)
    }

    fun isGrowing(rowKey: String): Boolean = pager != null && rowKey !in settled

    private fun rowOf(sectionId: String, rowKey: String): FeedRow? =
        (states[sectionId] as? Load.Content)?.rows?.firstOrNull { it.key == rowKey }

    fun loadMore(sectionId: String, rowKey: String) {
        val p = pager ?: return
        if (rowKey in loadingMore || rowKey in finished || rowOf(sectionId, rowKey) == null) return
        loadingMore += rowKey
        scope.launch {
            try {
                val page = pages[rowKey] ?: rowKey
                val more = withRetries(PageRetries) { p.more((rowOf(sectionId, rowKey) ?: return@withRetries emptyList()).copy(key = page)) }
                if (more == null) {
                    settled[rowKey] = true
                    return@launch
                }
                if ((pages[rowKey] ?: rowKey) != page) {
                    settled[rowKey] = true
                    return@launch
                }
                if (more.isEmpty()) {
                    finished += rowKey
                    settled[rowKey] = true
                    return@launch
                }
                settled.remove(rowKey)
                extra[rowKey] = extra[rowKey].orEmpty() + more
                val current = states[sectionId] as? Load.Content ?: return@launch
                states[sectionId] = Load.Content(current.rows.map { if (it.key == rowKey) it.copy(items = it.items + more) else it })
            } finally {
                loadingMore -= rowKey
            }
        }
    }
}
