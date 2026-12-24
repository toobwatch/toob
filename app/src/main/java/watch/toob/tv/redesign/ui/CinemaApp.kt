@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.tv.redesign.connect.ConnectHint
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
import androidx.compose.runtime.DisposableEffect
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
import android.os.SystemClock
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import watch.toob.common.remote.Remote
import watch.toob.common.remote.RemoteMessage
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.SectionLayout
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.data.VideoDetails
import watch.toob.tv.redesign.youtube.Connection
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

private const val MESSAGE_DELAY_MS = 2_500L
private const val MESSAGE_TIME_MS = 10_000L
private const val STALE_AFTER_MS = 20 * 60_000L
private const val HISTORY_DELAY_MS = 1_500L
private const val ONLINE_CHECK_MS = 4_000L
private val HomeRetries = longArrayOf(8_000L, 30_000L, 60_000L)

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

private val ChildTabs = setOf("subs", "library", "settings")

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
    TabDef("connect", R.string.toob_connect_title, PageIcons.connect, emptyList(), action = true),
)

private fun visibleTabs(childMode: Boolean, hideShorts: Boolean): List<TabDef> = AllTabs
    .filter { (!childMode || it.id in ChildTabs) && (it.id != "discover" && it.id != "support" || Remote.isEnabled(it.id)) }
    .map { tab -> if (tab.id == "discover" && (hideShorts || !Remote.isEnabled("shorts"))) tab.copy(sections = tab.sections - SectionIds.SHORTS) else tab }
    .let { tabs -> if (tabs.any { it.gapBefore }) tabs else tabs.map { if (it.id == "settings") it.copy(gapBefore = true) else it } }

@Composable
private fun barItems(tabs: List<TabDef>, freshConnect: Boolean): List<BarItem> {
    val labels = tabs.map { stringResource(it.label) }
    return remember(labels, freshConnect) {
        tabs.mapIndexed { i, t ->
            val connect = t.id == "connect"
            BarItem(labels[i], t.icon, gapBefore = t.gapBefore, tip = t.action, fresh = connect && freshConnect)
        }
    }
}

@Composable
fun CinemaApp(services: AppServices, nav: NavState, reload: Int, signedIn: Boolean, childMode: Boolean, largeHome: Boolean, hideShorts: Boolean, onSignIn: (() -> Unit)?) {
    key(childMode) { CinemaContent(services, nav, reload, signedIn, childMode, largeHome, hideShorts, onSignIn) }
}

@Composable
private fun CinemaContent(services: AppServices, nav: NavState, reload: Int, signedIn: Boolean, childMode: Boolean, largeHome: Boolean, hideShorts: Boolean, onSignIn: (() -> Unit)?) {
    val tabs = remember(hideShorts) { visibleTabs(childMode, hideShorts) }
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
    val sectionList = remember(services.sections, appLanguage()) { services.sections.sections() }
    val tabSections = remember(sectionList, tabs) { tabs.map { t -> t.sections.mapNotNull { id -> sectionList.firstOrNull { it.id == id } } } }

    var zone by remember { mutableStateOf(Zone.Content) }
    var barIdx by remember { mutableIntStateOf(nav.tab) }
    var supportOpen by remember { mutableStateOf(false) }
    var searchFrom by remember { mutableIntStateOf(-1) }
    var backFromSearch by remember { mutableStateOf(false) }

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
    fun selectBar(i: Int) {
        if (i != nav.tab) {
            searchFrom = -1
            backFromSearch = false
            host.resting = null
        }
        nav.tab = i
        barIdx = i
        zone = Zone.Content
    }
    fun selectSub(tab: Int, i: Int) {
        if (i != subOf(tab)) host.resting = null
        nav.subs[tab] = i
    }
    fun enterContent() {
        if (host.resting == null) zone = Zone.Content else if (hasChips(nav.tab)) zone = Zone.Chips
    }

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

    val shownShorts = remember { booleanArrayOf(hideShorts) }
    LaunchedEffect(hideShorts) {
        if (shownShorts[0] == hideShorts) return@LaunchedEffect
        shownShorts[0] = hideShorts
        nav.subs.remove(tabs.indexOfFirst { it.id == "discover" })
    }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, store) {
        var leftAt = 0L
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) leftAt = SystemClock.elapsedRealtime()
            if (event == Lifecycle.Event.ON_START && leftAt > 0L) {
                if (SystemClock.elapsedRealtime() - leftAt >= STALE_AFTER_MS) store.markStale()
                store.markStale(SectionIds.HISTORY, delayMs = HISTORY_DELAY_MS)
                leftAt = 0L
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    FollowOwnChanges(store, signedIn)

    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) {
        if (!focused || !HomeWish.take()) return@LaunchedEffect
        stack.clear()
        detailP.snapTo(0f)
        selectBar(homeTab)
    }
    val shownFilter = remember(store) { arrayOf(services.contentFilter()) }
    var filterChanges by remember { mutableIntStateOf(0) }
    LaunchedEffect(focused, store, services.blockedChanges()) {
        val filter = services.contentFilter()
        if (!focused || filter == shownFilter[0]) return@LaunchedEffect
        val before = shownFilter[0]
        shownFilter[0] = filter
        filterChanges++
        store.dropHidden()
        if (filter?.onlyBlocksMore(before) != true) store.markStale(keepOlder = false)
    }

    val detailCard = stack.lastOrNull()
    var infoFailed by remember { mutableStateOf(false) }
    val info by produceState<VideoDetails?>(null, detailCard?.key, services.details) {
        value = null
        infoFailed = false
        val c = detailCard ?: return@produceState
        services.details.details(c).catch { }.collect { value = it }
        infoFailed = value == null
    }
    val relatedItems = remember(info, filterChanges) { info?.takeUnless { childMode }?.related?.flatMap { it.items }?.filterNot(services.sections::isHidden)?.take(14) ?: emptyList() }
    val hasMenu = remember(detailCard?.key, focused) { detailCard != null && services.hasMenu(detailCard) }
    val shownButtons = detailButtons(hasText = info?.description?.isNotBlank() == true && (descLong || expanded), hasMenu = hasMenu)
    val detailButton = if (dBtn in shownButtons) dBtn else shownButtons.last()

    fun openDetail(card: VideoCard) {
        val first = stack.isEmpty()
        stack.add(card)
        dBtn = 0; dInRelated = false; relCol = 0; expanded = false; descLong = false
        if (first) scope.launch { detailP.animateTo(1f, tween(700, easing = Smooth)) }
    }

    fun play(card: VideoCard) {
        val playRow = services.onPlayRow
        val row = if (playRow != null && card.kind == CardKind.VIDEO) store.shortsRow(card) else null
        if (playRow != null && row != null) playRow(card, row) else services.onPlay(card)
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

    LaunchedEffect(filterChanges) {
        if (filterChanges == 0 || stack.isEmpty() || closing) return@LaunchedEffect
        val kept = stack.filterNot(services.sections::isHidden)
        if (kept.size == stack.size) return@LaunchedEffect
        if (kept.isEmpty()) {
            while (stack.size > 1) stack.removeAt(0)
            closeDetail()
        } else {
            val back = kept.last().key != stack.last().key
            stack.clear()
            stack.addAll(kept)
            if (back) { dBtn = 0; dInRelated = false; relCol = 0; expanded = false; descLong = false }
        }
    }

    fun goUp() {
        if (hasChips(nav.tab)) zone = Zone.Chips else { zone = Zone.Bar; barIdx = nav.tab }
    }

    val searchTab = tabs.indexOfFirst { it.id == "search" }

    fun openSearch() {
        val from = nav.tab
        selectBar(searchTab)
        searchFrom = from
    }

    fun leaveSearch(): Boolean {
        val from = searchFrom
        if (from < 0 || nav.tab != searchTab) return false
        selectBar(from)
        backFromSearch = true
        return true
    }

    val atRoot = zone == Zone.Bar && nav.tab == homeTab && stack.isEmpty()
    BackHandler(enabled = !atRoot) {
        when {
            stack.isNotEmpty() -> closeDetail()
            zone == Zone.Content -> if (host.back?.invoke() != true && !leaveSearch()) { zone = Zone.Bar; barIdx = nav.tab }
            zone == Zone.Chips -> { zone = Zone.Bar; barIdx = nav.tab }
            else -> if (!leaveSearch()) { nav.tab = homeTab; barIdx = homeTab }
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
        val at = shownButtons.indexOf(detailButton)
        when {
            k == Key.DirectionLeft -> if (dInRelated) relCol = max(0, relCol - 1) else dBtn = shownButtons[max(0, at - 1)]
            k == Key.DirectionRight -> if (dInRelated) relCol = min(relatedItems.lastIndex, relCol + 1) else dBtn = shownButtons[min(shownButtons.lastIndex, at + 1)]
            k == Key.DirectionDown -> if (!dInRelated && relatedItems.isNotEmpty() && !expanded) dInRelated = true
            k == Key.DirectionUp -> if (dInRelated) dInRelated = false
            k.isEnter() -> {
                if (dInRelated) relatedItems.getOrNull(relCol)?.let { openDetail(it) }
                else when (detailButton) {
                    DetailPlay -> play(stack.last())
                    DetailText -> { dBtn = DetailText; expanded = !expanded }
                    DetailMenu -> { dBtn = DetailMenu; services.onMenu(stack.last()) }
                    else -> closeDetail()
                }
            }
            else -> return false
        }
        return true
    }

    fun refreshShown() {
        val section = tabSections[nav.tab].getOrNull(subOf(nav.tab)) ?: return
        if (!section.requiresSignIn || signedIn) store.refresh(section)
    }

    fun barKey(k: Key): Boolean {
        when {
            k == Key.DirectionLeft -> barIdx = max(0, barIdx - 1)
            k == Key.DirectionRight -> barIdx = min(tabs.lastIndex, barIdx + 1)
            tabs[barIdx].action && k.isEnter() -> if (tabs[barIdx].id == "connect") services.onConnect() else supportOpen = true
            tabs[barIdx].action && k == Key.DirectionDown -> { barIdx = nav.tab; enterContent() }
            k == Key.DirectionDown || k.isEnter() -> {
                if (k.isEnter() && barIdx == nav.tab) refreshShown()
                if (barIdx == nav.tab) enterContent() else selectBar(barIdx)
            }
            k == Key.DirectionUp -> {}
            else -> return false
        }
        return true
    }

    fun chipKey(k: Key): Boolean {
        val tab = nav.tab
        val n = tabSections[tab].size
        when {
            k == Key.DirectionLeft -> selectSub(tab, max(0, subOf(tab) - 1))
            k == Key.DirectionRight -> selectSub(tab, min(n - 1, subOf(tab) + 1))
            k == Key.DirectionDown || k.isEnter() -> enterContent()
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

    fun okMode(): OkMode = if (stack.isEmpty() && zone == Zone.Content) host.ok?.invoke() ?: OkMode.Once else OkMode.Once

    val okPress = remember { OkPress(host) }
    val context = LocalContext.current
    val supportTitle = stringResource(R.string.toob_support_title)
    val supportText = stringResource(R.string.toob_support_body)
    val barLabels = barItems(tabs, freshConnect = remember(focused) { ConnectHint.isFresh(context) })

    fun spokenDetail(card: VideoCard): String? {
        if (dInRelated) return relatedItems.getOrNull(relCol)?.speech(context)
        val button = when (detailButton) {
            DetailPlay -> R.string.toob_play
            DetailText -> if (expanded) R.string.toob_less else R.string.toob_more_text
            DetailMenu -> R.string.toob_detail_more
            else -> R.string.toob_back
        }
        return spokenText(context.getString(button), card.speech(context), info?.description?.takeIf { expanded })
    }

    fun speak(): String? {
        val note = message
        val card = stack.lastOrNull()
        if (note?.modal == true) return spokenText(note.title, note.text)
        val current = when {
            supportOpen -> spokenText(supportTitle, supportText, SupportLink.LABEL)
            card != null -> spokenDetail(card)
            zone == Zone.Bar -> barLabels.getOrNull(barIdx)?.label
            zone == Zone.Chips -> tabSections[nav.tab].getOrNull(subOf(nav.tab))?.title
            else -> host.speak?.invoke()
        }
        return if (note != null) spokenText(current, note.title, note.text) else current
    }

    val placeTab = remember(tabs) { listOf("discover", "home", "subs").map { id -> tabs.indexOfFirst { it.id == id } }.firstOrNull { it >= 0 } }
    val tab = nav.tab
    val contentKey = ContentKey(tab, subOf(tab))
    CompositionLocalProvider(LocalKeyHost provides host, LocalOpenInfo provides { card -> if (card.kind == CardKind.VIDEO) openDetail(card) else services.onMenu(card) }, LocalDeArrow provides true) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Ink)
                .focusRequester(focus)
                .focusable()
                .spoken(::speak)
                .onPreviewKeyEvent { e -> if (message?.modal == true) messageKey(e) else if (supportOpen) supportKey(e) else okPress.handle(e, ::okMode, ::onKey) }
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
                        supportShown = !childMode,
                        onUp = ::goUp,
                        onOpen = ::play,
                        onSignIn = onSignIn,
                        onSearch = if (searchTab >= 0) ::openSearch else null,
                        backFromSearch = backFromSearch,
                        placeLabel = placeTab?.let { tabs[it].label },
                        onPlace = { placeTab?.let(::selectBar) },
                        onSupport = { supportOpen = true },
                    )
                }
                if (hasChips(tab)) {
                    ChipsBar(tabSections[tab].map { it.title }, subOf(tab), zone == Zone.Chips, bar.dim)
                }
                TopBar(
                    barLabels, selected = tab, focused = if (zone == Zone.Bar) barIdx else -1, solid = bar.heroes <= 0, dim = bar.dim,
                    tipHidden = supportOpen, away = bar.away,
                )
            }

            if (stack.isNotEmpty()) {
                DetailScreen(
                    card = stack.last(),
                    info = info,
                    failed = infoFailed,
                    progress = detailP.asState(),
                    btn = detailButton,
                    buttons = shownButtons,
                    inRelated = dInRelated,
                    relCol = relCol,
                    related = relatedItems,
                    expanded = expanded,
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
    supportShown: Boolean,
    onUp: () -> Unit,
    onOpen: (VideoCard) -> Unit,
    onSignIn: (() -> Unit)?,
    onSearch: (() -> Unit)?,
    backFromSearch: Boolean,
    placeLabel: Int?,
    onPlace: () -> Unit,
    onSupport: () -> Unit,
) {
    when (def.id) {
        "search" -> SearchScreen(services.search, active, bar, onUp, onOpen, services.voice, onConnect = services.onConnect)
        "settings" -> SettingsScreen(services.settings, active, bar, onUp, supportShown, onSupport)
        else -> {
            if (section == null) {
                StatusScreen(stringResource(R.string.toob_unavailable_title), stringResource(R.string.toob_unavailable_body), null, active, onUp)
                return
            }
            if (section.requiresSignIn && !signedIn) {
                SignInPrompt(section.title, active, onUp, onSignIn)
                return
            }
            if (section.id == SectionIds.SUBSCRIPTIONS && !signedIn) {
                OwnSubsScreen(section, services, store, largeHome, active, bar, onOpen, onUp, onSearch, onSignIn, startOnFind = backFromSearch)
                return
            }
            LaunchedEffect(section.id, store, store.staleness) { store.ensure(section) }
            val state = store.states[section.id] ?: Load.Loading
            if (section.id == SectionIds.HOME && state !is Load.Loading) {
                HomeFor(section, state, services, store, signedIn, largeHome, active, bar, onOpen, onUp, onSignIn)
                return
            }
            when (val s = state) {
                Load.Loading -> LoadingView(active, onUp)
                is Load.Failed -> StatusScreen(
                    stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry), active, onUp,
                    onEnter = { store.reload(section) },
                )
                is Load.Content -> {
                    val items = remember(s) { s.rows.flatMap { it.items }.distinctBy { it.key } }
                    when {
                        items.isEmpty() ->
                            if (section.id == SectionIds.HISTORY && !signedIn) StatusScreen(
                                stringResource(R.string.toob_own_history_empty), stringResource(R.string.toob_own_history_empty_text), placeLabel?.let { stringResource(it) }, active, onUp,
                                icon = OwnIcons.clock, onEnter = onPlace,
                            )
                            else StatusScreen(
                                stringResource(R.string.toob_empty_title), stringResource(R.string.toob_empty_section, section.title), stringResource(R.string.toob_retry), active, onUp,
                                onEnter = { store.reload(section) },
                            )
                        section.layout == SectionLayout.GRID ->
                            GridScreen(
                                title = if (hasChips) null else section.title,
                                subtitle = if (hasChips) null else stringResource(R.string.toob_grid_subtitle),
                                kicker = if (hasChips) null else stringResource(R.string.toob_grid_kicker),
                                items = items, active = active, bar = bar,
                                topInset = if (hasChips) 104.dp else 175.dp, onOpen = onOpen, onUp = onUp,
                                onNearEnd = { s.rows.lastOrNull()?.let { store.loadMore(section.id, it.key) } },
                                growing = s.rows.lastOrNull()?.let { store.isGrowing(it.key) } == true,
                            )
                        else -> RowsScreen(s.rows, active, bar, hasChips, onOpen, onUp,
                            onRowNearEnd = { row -> store.loadMore(section.id, row.key) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecoverWhenOnline(section: Section, store: SectionStore) {
    val context = LocalContext.current
    LaunchedEffect(section.id, store) {
        for (pause in HomeRetries) {
            delay(pause)
            while (!Connection.isOnline(context)) delay(ONLINE_CHECK_MS)
            if (store.recover(section)) return@LaunchedEffect
        }
    }
}

@Composable
private fun HomeFor(
    section: Section,
    state: Load,
    services: AppServices,
    store: SectionStore,
    signedIn: Boolean,
    largeHome: Boolean,
    active: Boolean,
    bar: BarControl,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    onSignIn: (() -> Unit)?,
) {
    val rows = (state as? Load.Content)?.rows.orEmpty()
    if (state is Load.Failed) RecoverWhenOnline(section, store)
    val otherwise: @Composable () -> Unit = {
        when {
            state is Load.Failed -> StatusScreen(
                stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry), active, onUp,
                onEnter = { store.reload(section) },
            )
            !signedIn -> SignInPrompt(stringResource(R.string.toob_your_recommendations), active, onUp, onSignIn)
            else -> StatusScreen(
                stringResource(R.string.toob_empty_title), stringResource(R.string.toob_empty_section, section.title), stringResource(R.string.toob_retry), active, onUp,
                onEnter = { store.reload(section) },
            )
        }
    }
    if (largeHome) LargeHome(rows, services, store, signedIn, active, bar, onOpen, onUp, otherwise)
    else CinemaHome(rows, services, store, signedIn, active, bar, onOpen, onUp, otherwise)
}
