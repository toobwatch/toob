@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.tv.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import watch.toob.common.remote.Remote
import watch.toob.common.remote.RemoteMessage
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.SectionLayout
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.data.VideoDetails
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

private const val MESSAGE_DELAY_MS = 2_500L
private const val MESSAGE_TIME_MS = 10_000L

private enum class Zone { Bar, Chips, Content }

private data class ContentKey(val tab: Int, val sub: Int)

private data class TabDef(
    val id: String,
    val label: Int,
    val icon: ImageVector?,
    val sections: List<String>,
    val action: Boolean = false,
    val gapBefore: Boolean = false,
)

private val ChildTabs = setOf("subs", "library", "support", "settings")

private val AllTabs = listOf(
    TabDef("search", R.string.toob_tab_search, Icons.Filled.Search, emptyList()),
    TabDef("home", R.string.toob_tab_home, null, listOf(SectionIds.HOME)),
    TabDef("subs", R.string.toob_tab_subscriptions, null, listOf(SectionIds.SUBSCRIPTIONS)),
    TabDef(
        "discover", R.string.toob_tab_discover, null,
        listOf(SectionIds.SHORTS, SectionIds.MUSIC, SectionIds.GAMING, SectionIds.NEWS, SectionIds.LIVE, SectionIds.SPORTS),
    ),
    TabDef("library", R.string.toob_tab_library, null, listOf(SectionIds.HISTORY, SectionIds.PLAYLISTS)),
    TabDef("support", R.string.toob_support_title, CupIcon, emptyList(), action = true, gapBefore = true),
    TabDef("settings", R.string.toob_tab_settings, Icons.Filled.Settings, emptyList()),
)

private fun visibleTabs(childMode: Boolean): List<TabDef> = AllTabs
    .filter { (!childMode || it.id in ChildTabs) && (it.id != "discover" && it.id != "support" || Remote.isEnabled(it.id)) }
    .map { tab -> if (tab.id == "discover" && !Remote.isEnabled("shorts")) tab.copy(sections = tab.sections - SectionIds.SHORTS) else tab }

@Composable
private fun barItems(tabs: List<TabDef>): List<BarItem> {
    val labels = tabs.map { stringResource(it.label) }
    return remember(labels) { tabs.mapIndexed { i, t -> BarItem(labels[i], t.icon, gapBefore = t.gapBefore, tip = t.action) } }
}

@Composable
fun CinemaApp(services: AppServices, nav: NavState, reload: Int, signedIn: Boolean, childMode: Boolean, largeHome: Boolean, onSignIn: () -> Unit) {
    key(childMode) { CinemaContent(services, nav, reload, signedIn, childMode, largeHome, onSignIn) }
}

@Composable
private fun CinemaContent(services: AppServices, nav: NavState, reload: Int, signedIn: Boolean, childMode: Boolean, largeHome: Boolean, onSignIn: () -> Unit) {
    val tabs = remember { visibleTabs(childMode) }
    val homeTab = remember {
        val home = max(0, tabs.indexOfFirst { it.id == "home" })
        if (nav.childMode != childMode) {
            nav.childMode = childMode
            nav.subs.clear()
            nav.tab = home
        }
        home
    }
    val scope = rememberCoroutineScope()
    val host = remember { KeyHost() }
    val focus = remember { FocusRequester() }
    val bar = remember { BarControl() }
    val store = remember(services.sections, reload) { SectionStore(services.sections, scope) }
    val sectionList = remember(services.sections) { services.sections.sections() }
    val tabSections = remember(sectionList) { tabs.map { t -> t.sections.mapNotNull { id -> sectionList.firstOrNull { it.id == id } } } }

    var zone by remember { mutableStateOf(Zone.Content) }
    var barIdx by remember { mutableIntStateOf(nav.tab) }
    var supportOpen by remember { mutableStateOf(false) }

    val stack = remember { mutableStateListOf<VideoCard>() }
    var dBtn by remember { mutableIntStateOf(0) }
    var dInRelated by remember { mutableStateOf(false) }
    var relCol by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    var descLong by remember { mutableStateOf(false) }
    val detailP = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }

    fun subOf(tab: Int) = (nav.subs[tab] ?: 0).coerceIn(0, max(0, tabSections[tab].size - 1))
    fun hasChips(tab: Int) = tabSections[tab].size > 1

    val intro = LocalIntro.current
    if (!intro.done) LaunchedEffect(intro, store, signedIn) {
        snapshotFlow {
            val section = tabSections[nav.tab].getOrNull(subOf(nav.tab))
            section == null || section.requiresSignIn && !signedIn || (store.states[section.id] ?: Load.Loading) !is Load.Loading
        }.collect { intro.contentReady = it }
    }

    LaunchedEffect(Unit) {
        delay(250)
        runCatching { focus.requestFocus() }
    }

    val detailCard = stack.lastOrNull()
    val info by produceState<VideoDetails?>(null, detailCard?.key, services.details) {
        value = null
        val c = detailCard
        if (c != null) services.details.details(c).catch { }.collect { value = it }
    }
    val relatedItems = remember(info) { info?.takeUnless { childMode }?.related?.flatMap { it.items }?.take(14) ?: emptyList() }

    fun openDetail(card: VideoCard) {
        val first = stack.isEmpty()
        stack.add(card)
        dBtn = 0; dInRelated = false; relCol = 0; expanded = false; descLong = false
        if (first) scope.launch { detailP.animateTo(1f, tween(700, easing = Smooth)) }
    }

    fun closeDetail() {
        if (closing) return
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            dBtn = 0; dInRelated = false; relCol = 0; expanded = false; descLong = false
        } else {
            closing = true
            scope.launch {
                detailP.animateTo(0f, tween(450, easing = Smooth))
                stack.clear()
                closing = false
            }
        }
    }

    fun goUp() {
        if (hasChips(nav.tab)) zone = Zone.Chips else { zone = Zone.Bar; barIdx = nav.tab }
    }

    val atRoot = zone == Zone.Bar && nav.tab == homeTab && stack.isEmpty()
    BackHandler(enabled = !atRoot) {
        when {
            stack.isNotEmpty() -> closeDetail()
            zone == Zone.Content -> if (host.back?.invoke() != true) { zone = Zone.Bar; barIdx = nav.tab }
            zone == Zone.Chips -> { zone = Zone.Bar; barIdx = nav.tab }
            else -> { nav.tab = homeTab; barIdx = homeTab }
        }
    }
    BackHandler(enabled = supportOpen) { supportOpen = false }

    var message by remember { mutableStateOf<RemoteMessage?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        if (childMode) return@LaunchedEffect
        snapshotFlow { intro.done }.first { it }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(MESSAGE_DELAY_MS)
            while (true) {
                val next = Remote.nextMessage()
                if (next != null) {
                    message = next
                    try {
                        if (next.modal) snapshotFlow { message }.first { it == null } else delay(MESSAGE_TIME_MS)
                        Remote.markSeen(next)
                    } finally {
                        message = null
                    }
                }
                delay(MESSAGE_DELAY_MS)
            }
        }
    }
    BackHandler(enabled = message?.modal == true) { message = null }

    fun messageKey(e: KeyEvent): Boolean {
        if (e.key == Key.Back || e.key == Key.Escape) return false
        if (e.type == KeyEventType.KeyDown && e.key.isEnter() && e.nativeKeyEvent.repeatCount == 0) message = null
        return true
    }

    fun detailKey(k: Key): Boolean {
        if (closing) return true
        val hasMore = info?.description?.isNotBlank() == true && (descLong || expanded)
        val btnCount = if (hasMore) 3 else 2
        when {
            k == Key.DirectionLeft -> if (dInRelated) relCol = max(0, relCol - 1) else dBtn = max(0, dBtn - 1)
            k == Key.DirectionRight -> if (dInRelated) relCol = min(relatedItems.lastIndex, relCol + 1) else dBtn = min(btnCount - 1, dBtn + 1)
            k == Key.DirectionDown -> if (!dInRelated && relatedItems.isNotEmpty() && !expanded) dInRelated = true
            k == Key.DirectionUp -> if (dInRelated) dInRelated = false
            k.isEnter() -> {
                if (dInRelated) relatedItems.getOrNull(relCol)?.let { openDetail(it) }
                else when {
                    dBtn == 0 -> services.onPlay(stack.last())
                    hasMore && dBtn == 1 -> expanded = !expanded
                    else -> closeDetail()
                }
            }
            else -> return false
        }
        return true
    }

    fun selectBar(i: Int) {
        nav.tab = i
        barIdx = i
        zone = Zone.Content
    }

    fun barKey(k: Key): Boolean {
        when {
            k == Key.DirectionLeft -> barIdx = max(0, barIdx - 1)
            k == Key.DirectionRight -> barIdx = min(tabs.lastIndex, barIdx + 1)
            tabs[barIdx].action && k.isEnter() -> supportOpen = true
            tabs[barIdx].action && k == Key.DirectionDown -> { zone = Zone.Content; barIdx = nav.tab }
            k == Key.DirectionDown || k.isEnter() -> selectBar(barIdx)
            k == Key.DirectionUp -> {}
            else -> return false
        }
        return true
    }

    fun chipKey(k: Key): Boolean {
        val tab = nav.tab
        val n = tabSections[tab].size
        when {
            k == Key.DirectionLeft -> nav.subs[tab] = max(0, subOf(tab) - 1)
            k == Key.DirectionRight -> nav.subs[tab] = min(n - 1, subOf(tab) + 1)
            k == Key.DirectionDown || k.isEnter() -> zone = Zone.Content
            k == Key.DirectionUp -> { zone = Zone.Bar; barIdx = tab }
            else -> return false
        }
        return true
    }

    fun supportKey(e: KeyEvent): Boolean {
        if (e.key == Key.Back || e.key == Key.Escape) return false
        if (e.type == KeyEventType.KeyDown && e.key.isEnter() && e.nativeKeyEvent.repeatCount == 0) supportOpen = false
        return true
    }

    fun onKey(k: Key): Boolean {
        if (stack.isNotEmpty()) return detailKey(k)
        return when (zone) {
            Zone.Bar -> barKey(k)
            Zone.Chips -> chipKey(k)
            Zone.Content -> host.handler?.invoke(k) ?: (k == Key.DirectionUp).also { if (it) goUp() }
        }
    }

    val tab = nav.tab
    val contentKey = ContentKey(tab, subOf(tab))
    CompositionLocalProvider(LocalKeyHost provides host, LocalOpenInfo provides { card -> openDetail(card) }) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Ink)
                .focusRequester(focus)
                .focusable()
                .onPreviewKeyEvent { e -> if (message?.modal == true) messageKey(e) else if (supportOpen) supportKey(e) else e.type == KeyEventType.KeyDown && onKey(e.key) }
        ) {
            AmbientLayer(bar.ambient, bar.ambientSoft, bar.ambientCentered, hidden = { detailP.value >= 0.999f })
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val pp = detailP.value
                    alpha = 1f - pp
                    scaleX = 1f - 0.05f * pp
                    scaleY = 1f - 0.05f * pp
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
            ) {
                LightCrossfade(contentKey, animationSpec = tween(380), label = "screen") { ck ->
                    ScreenFor(
                        ck = ck,
                        def = tabs[ck.tab],
                        section = tabSections[ck.tab].getOrNull(ck.sub),
                        active = zone == Zone.Content && stack.isEmpty() && ck == contentKey,
                        services = services,
                        store = store,
                        bar = bar,
                        signedIn = signedIn,
                        largeHome = largeHome,
                        hasChips = hasChips(ck.tab),
                        onUp = ::goUp,
                        onOpen = { card -> services.onPlay(card) },
                        onSignIn = onSignIn,
                        onSupport = { supportOpen = true },
                    )
                }
                if (hasChips(tab)) {
                    ChipsBar(tabSections[tab].map { it.title }, subOf(tab), zone == Zone.Chips, bar.dim)
                }
                TopBar(
                    barItems(tabs), selected = tab, focused = if (zone == Zone.Bar) barIdx else -1, solid = bar.heroes <= 0, dim = bar.dim,
                    tipHidden = supportOpen, away = bar.away,
                )
            }

            if (stack.isNotEmpty()) {
                DetailScreen(
                    card = stack.last(),
                    info = info,
                    progress = detailP.asState(),
                    btn = dBtn,
                    inRelated = dInRelated,
                    relCol = relCol,
                    related = relatedItems,
                    expanded = expanded,
                    canExpand = descLong,
                    onDescriptionLong = { descLong = it },
                )
            }

            SupportOverlay(supportOpen)
            MessageOverlay(message)
        }
    }
}

@Composable
private fun ScreenFor(
    ck: ContentKey,
    def: TabDef,
    section: Section?,
    active: Boolean,
    services: AppServices,
    store: SectionStore,
    bar: BarControl,
    signedIn: Boolean,
    largeHome: Boolean,
    hasChips: Boolean,
    onUp: () -> Unit,
    onOpen: (VideoCard) -> Unit,
    onSignIn: () -> Unit,
    onSupport: () -> Unit,
) {
    when (def.id) {
        "search" -> SearchScreen(services.search, active, bar, onUp, onOpen)
        "settings" -> SettingsScreen(services.settings, active, bar, onUp, onSupport)
        else -> {
            if (section == null) {
                StatusScreen(stringResource(R.string.toob_unavailable_title), stringResource(R.string.toob_unavailable_body), null, active, onUp)
                return
            }
            if (section.requiresSignIn && !signedIn) {
                SignInPrompt(section.title, active, onUp, onSignIn)
                return
            }
            LaunchedEffect(section.id, store) { store.ensure(section) }
            when (val s = store.states[section.id] ?: Load.Loading) {
                Load.Loading -> LoadingView(active, onUp)
                is Load.Failed -> StatusScreen(
                    stringResource(R.string.toob_error_title), stringResource(R.string.toob_feed_failed), stringResource(R.string.toob_retry), active, onUp,
                    onEnter = { store.reload(section) },
                )
                is Load.Content -> {
                    val items = remember(s) { s.rows.flatMap { it.items }.distinctBy { it.key } }
                    when {
                        items.isEmpty() ->
                            if (section.id == SectionIds.HOME && !signedIn) SignInPrompt(stringResource(R.string.toob_your_recommendations), active, onUp, onSignIn)
                            else StatusScreen(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_empty_section, section.title), null, active, onUp)
                        section.layout == SectionLayout.GRID ->
                            GridScreen(
                                title = if (hasChips) null else section.title,
                                subtitle = if (hasChips) null else stringResource(R.string.toob_grid_subtitle),
                                kicker = if (hasChips) null else stringResource(R.string.toob_grid_kicker),
                                items = items, active = active, bar = bar,
                                topInset = if (hasChips) 104.dp else 175.dp, onOpen = onOpen, onUp = onUp,
                                onNearEnd = { s.rows.lastOrNull()?.let { store.loadMore(section.id, it.key) } },
                            )
                        section.id == SectionIds.HOME && largeHome ->
                            LargeHome(s.rows, services, store, signedIn, active, bar, onOpen, onUp)
                        else -> RowsScreen(s.rows, active, bar, hasChips, onOpen, onUp,
                            onRowNearEnd = { row -> store.loadMore(section.id, row.key) })
                    }
                }
            }
        }
    }
}
