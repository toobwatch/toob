package watch.toob.ios

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.ExperimentalResourceApi
import watch.toob.ios.res.Res

interface Host {
    val levels: ScreenLevels

    fun openUrl(url: String)
    fun share(url: String)
    fun fullscreen(on: Boolean)
    fun engine(): VideoEngine
    fun screenReader(): Boolean = false
}

@Stable
internal class PhoneUi(private val scope: CoroutineScope) {
    var tab by mutableIntStateOf(0)
    var player by mutableStateOf<Player?>(null)
    var fullscreen by mutableStateOf(false)
    var channel by mutableStateOf<String?>(null)
    var playlist by mutableStateOf<VideoCard?>(null)
    var settings by mutableStateOf(false)
    var settingsPage by mutableStateOf(SettingsPage.MAIN)
    var support by mutableStateOf(false)
    var licenses by mutableStateOf(false)
    var menu by mutableStateOf<Menu?>(null)
    var playerSettings by mutableStateOf(false)
    var signInFor by mutableStateOf<Ask?>(null)
    var search by mutableStateOf(false)
    var bell by mutableStateOf(false)
    var signIn by mutableStateOf(false)
    val tops = mutableStateListOf(0, 0, 0, 0)
    var reload by mutableIntStateOf(0)
    var signedIn by mutableStateOf(false)
    val comments = mutableStateListOf<CommentsState>()
    val sleep = SleepTimer()
    val dock = Animatable(GONE)

    val expanded: Boolean get() = player != null && dock.targetValue < .5f
    val covered: Boolean get() = settings || playerSettings || support || licenses || menu != null || signInFor != null || comments.isNotEmpty()
    val paged: Boolean get() = search || bell || signIn

    fun expand() {
        scope.launch { dock.animateTo(0f, SPRING) }
    }

    fun minimize() {
        fullscreen = false
        scope.launch { dock.animateTo(1f, SPRING) }
    }

    fun settle(velocity: Float) {
        if (dock.value > .4f && velocity > -.9f || velocity > .9f) scope.launch { dock.animateTo(1f, SPRING, velocity) }
        else scope.launch { dock.animateTo(0f, SPRING, velocity) }
    }

    fun drag(delta: Float) {
        scope.launch { dock.snapTo((dock.value + delta).coerceIn(0f, 1.15f)) }
    }

    fun close() {
        val gone = player ?: return
        gone.retire()
        sleep.playerClosed()
        scope.launch {
            try {
                dock.animateTo(GONE, tween(260, easing = Ease))
            } catch (e: CancellationException) {
                gone.revive()
                throw e
            }
            player = null
            gone.close()
        }
    }

    companion object {
        const val GONE = 1.8f
        private val SPRING = spring<Float>(dampingRatio = .84f, stiffness = 330f)
    }
}

private class PhoneTab(val label: String, val icon: ImageVector, val active: ImageVector)

private val Tabs = listOf(
    PhoneTab("toob_tab_home", NavIcons.home, NavIcons.homeOn),
    PhoneTab("toob_tab_shorts", NavIcons.shorts, NavIcons.shortsOn),
    PhoneTab("toob_tab_subscriptions", NavIcons.subs, NavIcons.subsOn),
    PhoneTab("toob_tab_you", NavIcons.user, NavIcons.user),
)

private fun PhoneUi.select(index: Int) {
    if (index == tab) tops[index] = tops[index] + 1
    if (index == 1 && player != null) close()
    else if (expanded) minimize()
    tab = index
    channel = null
    playlist = null
}

private class DragAreas {
    var full = Rect.Zero
    var mini = Rect.Zero
    var active = false
}

private fun Modifier.dockDrag(ui: PhoneUi, areas: DragAreas) = pointerInput(ui) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val area = if (ui.dock.value > .5f) areas.mini else areas.full
        if (!areas.active || !area.contains(down.position)) return@awaitEachGesture
        val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        val tracker = VelocityTracker()
        val travel = 420.dp.toPx()
        verticalDrag(start.id) { change ->
            tracker.addPosition(change.uptimeMillis, change.position)
            ui.drag(change.positionChange().y / travel)
            change.consume()
        }
        ui.settle(tracker.calculateVelocity().y / travel)
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
fun ToobApp(tube: YouTube, store: Store, remote: Remote, host: Host, version: String, tag: String, insets: PaddingValues, start: (suspend (Any) -> Unit)? = null) {
    LoadFont()
    val language = remember { LanguageChoice(store, tag) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(language.code) {
        val code = language.code
        if (ready && code == Words.code) return@LaunchedEffect
        val english = Res.readBytes("files/i18n/en.json").decodeToString()
        val local = if (code == "en") english else Res.readBytes("files/i18n/$code.json").decodeToString()
        tube.language = code
        Words.load(code, english, local)
        remote.speak(code)
        ready = true
    }
    Box(Modifier.fillMaxSize().background(Ink)) {
        if (!ready) return@Box
        LaunchedEffect(Unit) { remote.refresh() }
        val stop = remember(remote.version) { remote.blocked() }
        val features = remember(remote.version) { remote.features() }
        if (stop != null) Blocked(stop) { host.openUrl("https://toob.watch") }
        else CompositionLocalProvider(LocalFeatures provides features) { Shell(tube, store, language, remote, host, version, insets, start) }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Shell(tube: YouTube, store: Store, language: LanguageChoice, remote: Remote, host: Host, version: String, insets: PaddingValues, start: (suspend (Any) -> Unit)?) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val ui = remember { PhoneUi(scope).also { it.signedIn = tube.isSignedIn } }
    val areas = remember { DragAreas() }
    val info = remember { AppInfo(version, host::openUrl) }
    val shorts = remember { ShortsFeed(tube, scope) }
    val dearrow = remember { DeArrow(store, tube::branding) }
    val shortsEngine = remember { host.engine() }
    val features = LocalFeatures.current
    LaunchedEffect(features.shorts) { if (!features.shorts && ui.tab == 1) ui.tab = 0 }
    val account by produceState<Account?>(null, ui.signedIn, ui.reload) { value = if (ui.signedIn) runCatching { tube.account() }.getOrNull() else null }
    val unread by produceState(0, ui.signedIn, ui.reload) { value = if (ui.signedIn) runCatching { tube.notifications().count { it.unread } }.getOrDefault(0) else 0 }

    fun full(on: Boolean) {
        ui.fullscreen = on
        host.fullscreen(on)
    }

    val actions = remember {
        CardActions(
            open = { card ->
                val browse = card.browseId
                when {
                    browse == null -> {
                        val player = ui.player ?: Player(
                            tube, store, host.engine(), scope,
                            onChannel = { id -> if (ui.fullscreen) full(false); ui.minimize(); ui.channel = id },
                            onComments = { id, token -> ui.comments += CommentsState(id, token) },
                            onMenu = { ui.menu = it },
                            onSignIn = { ui.signInFor = it },
                            dearrow = dearrow,
                            sleep = ui.sleep,
                            screenReader = host::screenReader,
                        ).also { ui.player = it }
                        player.open(card)
                        ui.expand()
                    }
                    browse.startsWith("UC") -> ui.channel = browse
                    else -> ui.playlist = card
                }
            },
            menu = { card ->
                ui.menu = Menu(card.title, listOf(
                    MenuRow(tr("toob_more_share")) { ui.menu = null; host.share(link(card)) },
                ), calm = { dearrow.peek(card.calmId)?.title })
            },
        )
    }
    LaunchedEffect(Unit) { start?.invoke(ui) }
    LaunchedEffect(Unit) {
        snapshotFlow { Words.code }.drop(1).collect {
            shorts.relabel()
            ui.player?.relabel()
        }
    }

    CompositionLocalProvider(LocalDeArrow provides dearrow) { BoxWithConstraints(Modifier.fillMaxSize().background(Ink).dockDrag(ui, areas)) {
        val width = maxWidth
        val height = maxHeight
        val wide = width >= 840.dp
        val top = insets.calculateTopPadding()
        val foot = insets.calculateBottomPadding()
        val nav = if (wide) 0.dp else 50.dp + foot
        val rail = if (wide) 88.dp else 0.dp
        val player = ui.player
        val full = ui.fullscreen

        var navHidden by remember { mutableStateOf(false) }
        val scroll = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available.y < -6f) navHidden = true else if (available.y > 6f) navHidden = false
                    return Offset.Zero
                }
            }
        }

        val bottomSpace = nav + (if (player != null) 76.dp else 0.dp) + if (wide) foot else 0.dp
        val m = PageMetrics(width - rail, height, top, bottomSpace, wide)

        if (!full) Box(Modifier.fillMaxSize().padding(start = rail).nestedScroll(scroll)) {
            Browse(ui, tube, store, info, m, PhoneMetrics(width - rail, height, top, bottomSpace), actions, shorts, shortsEngine, unread, host)
            ui.playlist?.let { card -> key(card.key, Words.code) { PlaylistPage(card, tube, m, actions) { ui.playlist = null } } }
            ui.channel?.let { id -> key(id, Words.code) { ChannelPage(id, tube, m, actions, onSignIn = { ui.signInFor = Ask.SUBSCRIBE }) { ui.channel = null } } }
        }

        val aspect = player?.state?.aspect ?: (16f / 9f)
        val fullRect = with(density) {
            when {
                full -> Rect(0f, 0f, width.toPx(), height.toPx())
                wide -> {
                    val w = (width - rail - 80.dp) * .64f
                    val x = rail + 28.dp
                    val y = top + 20.dp
                    Rect(x.toPx(), y.toPx(), (x + w).toPx(), (y + w * 9f / 16f).toPx())
                }
                else -> {
                    val h = if (aspect < 1f) minOf(width / aspect, height * .62f) else width * 9f / 16f
                    Rect(0f, top.toPx(), width.toPx(), (top + h).toPx())
                }
            }
        }
        val miniWidth = if (wide) 440.dp else width - 16.dp
        val miniX = if (wide) rail + 28.dp else 8.dp
        val miniY = height - nav - 72.dp - if (wide) 12.dp + foot else 0.dp
        val miniRect = with(density) { Rect(miniX.toPx(), miniY.toPx(), (miniX + 114.dp).toPx(), (miniY + 64.dp).toPx()) }

        val pageVisible by remember(ui) { derivedStateOf { ui.player != null && ui.dock.value < .62f } }
        if (player != null && pageVisible && !full) {
            Box(Modifier.fillMaxSize().padding(start = rail).drawBehind { drawRect(Ink, alpha = (1f - 1.7f * ui.dock.value).coerceIn(0f, 1f)) }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } })
            val fade = Modifier.graphicsLayer {
                alpha = (1f - 2.4f * ui.dock.value).coerceIn(0f, 1f)
                translationY = ui.dock.value * 160.dp.toPx()
            }
            val end = with(density) { fullRect.bottom.toDp() }
            val share = { player.current?.let { host.share(link(it)) }; Unit }
            if (wide) {
                val w = with(density) { fullRect.width.toDp() }
                Box(Modifier.padding(start = rail + 28.dp, top = end).width(w).fillMaxHeight().then(fade)) { VideoDetailsList(player, PaddingValues(top = 22.dp, bottom = foot + 24.dp), related = false, share) }
                Box(Modifier.padding(start = rail + 28.dp + w + 28.dp, end = 24.dp).fillMaxSize().then(fade)) { RelatedList(player, PaddingValues(top = top + 22.dp, bottom = foot + 24.dp)) }
            } else Box(Modifier.padding(top = end).fillMaxSize().then(fade)) {
                VideoDetailsList(player, PaddingValues(start = 12.dp, end = 12.dp, top = 14.dp, bottom = nav + 20.dp), related = true, share)
            }
        }

        if (!full) {
            if (wide) Rail(ui, top, foot) else BottomNav(ui, nav, foot, account, unread > 0, hidden = false)
        }
        if (player != null && !full) MiniBar(ui, player, miniX, miniY, miniWidth)
        val pm = PhoneMetrics(width - rail, height, top, foot + 16.dp)
        SlideIn(ui.search) { Box(Modifier.padding(start = rail)) { SearchPage(tube, PageMetrics(width - rail, height, top, foot + 16.dp, wide), actions) { ui.search = false } } }
        SlideIn(ui.bell) { Box(Modifier.padding(start = rail)) { BellPage(tube, pm, { id -> ui.bell = false; actions.open(VideoCard("n-$id", id, "", "", null, null, listOf("https://i.ytimg.com/vi/$id/hq720.jpg"), null, 0f, false)) }) { ui.bell = false } } }
        SlideIn(ui.signIn) {
            Box(Modifier.padding(start = rail)) {
                SignInPage(tr("toob_tab_you"), tube, info, PageMetrics(width - rail, height, top + 44.dp, foot + 16.dp, wide)) { ui.signIn = false; ui.signedIn = true; ui.reload++ }
                Box(Modifier.padding(start = 4.dp, top = top + 4.dp).press(.86f) { ui.signIn = false }.size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = tr("toob_back")) }
            }
        }

        areas.full = fullRect
        areas.mini = with(density) { miniRect.copy(right = miniRect.left + miniWidth.toPx()) }
        areas.active = player != null && !full && !ui.covered
        if (player != null) VideoSurface(ui, player, fullRect, miniRect, full, insets, host.levels, PlayerExtras({ player.current?.let { host.share(link(it)) } }, { ui.playerSettings = true })) { full(!ui.fullscreen) }

        SettingsSheet(
            ui.settings, tube, store, language, info, wide, foot,
            onSignOut = { tube.signOut(); ui.signedIn = false; ui.reload++ }, onSignIn = { ui.signIn = true },
            onSupport = { ui.settings = false; ui.support = true }, onLicenses = { ui.settings = false; ui.licenses = true },
            page = ui.settingsPage, onPage = { ui.settingsPage = it },
        ) { ui.settings = false }
        LicensesSheet(ui.licenses, wide, foot) { ui.licenses = false }
        SupportSheet(ui.support, info, wide, foot) { ui.support = false }
        CommentsSheet(ui.comments, tube, wide, foot) { ui.comments.clear() }
        MenuSheet(ui.menu, wide || full, foot) { ui.menu = null }
        PlayerSettingsSheet(ui.playerSettings, player, wide || full, foot) { ui.playerSettings = false }
        SignInSheet(ui.signInFor, wide || full, foot, onSignIn = {
            ui.signInFor = null
            if (ui.fullscreen) full(false)
            ui.signIn = true
        }) { ui.signInFor = null }
        if (!full) Messages(remote, top)
    } }

    BackHandler(enabled = ui.tab != 0 && !ui.expanded && !ui.paged) { ui.tab = 0 }
    BackHandler(enabled = ui.paged && !ui.covered) { ui.search = false; ui.bell = false; ui.signIn = false }
    BackHandler(enabled = ui.playlist != null && !ui.expanded) { ui.playlist = null }
    BackHandler(enabled = ui.channel != null && !ui.expanded) { ui.channel = null }
    BackHandler(enabled = ui.expanded) { if (ui.fullscreen) full(false) else ui.minimize() }
    BackHandler(enabled = ui.covered) {
        when {
            ui.menu != null -> ui.menu = null
            ui.signInFor != null -> ui.signInFor = null
            ui.comments.isNotEmpty() -> ui.comments.removeAt(ui.comments.lastIndex)
            ui.settings && ui.settingsPage != SettingsPage.MAIN -> ui.settingsPage = SettingsPage.MAIN
            else -> { ui.settings = false; ui.support = false; ui.licenses = false }
        }
    }
}

private fun link(card: VideoCard) = if (card.browseId == null) "https://youtu.be/${card.videoId}" else if (card.browseId.startsWith("UC")) "https://www.youtube.com/channel/${card.browseId}" else "https://www.youtube.com/playlist?list=${card.browseId.removePrefix("VL")}"

@Composable
private fun Browse(ui: PhoneUi, tube: YouTube, store: Store, info: AppInfo, m: PageMetrics, pm: PhoneMetrics, actions: CardActions, shorts: ShortsFeed, engine: VideoEngine, unread: Int, host: Host) {
    val scope = rememberCoroutineScope()
    val sections = remember(Words.code) {
        listOf(
            Section(SectionIds.HOME, tr("toob_section_home"), "default", false, false),
            Section(SectionIds.SUBSCRIPTIONS, tr("toob_section_subscriptions"), "FEsubscriptions", true, true),
            Section(SectionIds.HISTORY, tr("toob_section_history"), "FEhistory", true, true),
            Section(SectionIds.PLAYLISTS, tr("toob_section_playlists"), "FEplaylist_aggregation", true, true),
            Section(SectionIds.MUSIC, tr("toob_section_music"), "FEtopics_music", false, false),
            Section(SectionIds.GAMING, tr("toob_section_gaming"), "FEtopics_gaming", false, false),
            Section(SectionIds.NEWS, tr("toob_section_news"), "FEtopics_news", false, false),
            Section(SectionIds.LIVE, tr("toob_section_live"), "FEtopics_live", false, false),
            Section(SectionIds.SPORTS, tr("toob_section_sports"), "FEtopics_sports", false, false),
        )
    }
    val pages = remember(ui.reload, Words.code) { SectionStore(tube, scope) }
    val shortsOn = LocalFeatures.current.shorts
    val onShort: (VideoCard, List<VideoCard>) -> Unit = { card, list -> if (shortsOn) { shorts.seed(card, list); ui.select(1) } else actions.open(card) }
    val bell: (() -> Unit)? = if (ui.signedIn) ({ ui.bell = true }) else null
    val search = { ui.search = true }
    val signIn = { ui.signIn = true }
    val shortsActive = ui.tab == 1 && !ui.paged && !ui.covered && ui.player == null
    LaunchedEffect(shortsActive) { if (!shortsActive) engine.unload() }
    AnimatedContent(
        ui.tab, Modifier.fillMaxSize(),
        transitionSpec = { (fadeIn(tween(350)) + slideInVertically(tween(500, easing = Ease)) { it / 80 }) togetherWith fadeOut(tween(160)) },
        label = "tab",
    ) { tab ->
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                0 -> StartPage(pages, sections, shorts, pm, unread, actions, onShort, bell, search, ui.tops[0])
                1 -> ShortsPage(shorts, tube, engine, ui.sleep, shortsActive, pm, { ui.signInFor = it }, { id, token -> ui.comments += CommentsState(id, token) }, host::share, { ui.channel = it }, search)
                2 -> SubsPage(tube, pages, sections, ui.signedIn, pm, unread, actions, onShort, { ui.channel = it }, bell, search, signIn, ui.tops[2])
                else -> YouPage(tube, pages, sections, ui.signedIn, pm, actions, search, { ui.settings = true }, { ui.support = true }, signIn, { ui.playlist = it }, ui.tops[3])
            }
        }
    }
}

@Composable
private fun ChannelPage(id: String, tube: YouTube, m: PageMetrics, actions: CardActions, onSignIn: () -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var channel by remember { mutableStateOf<Channel?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var subscribed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        failed = null
        runCatching { tube.channel(id) }.fold({ channel = it; subscribed = it.subscribed }, { failed = failureText(it) })
    }
    Box(Modifier.fillMaxSize().background(Ink)) {
        val c = channel
        when {
            failed != null -> Centered(m) { Notice(tr("toob_error_title"), failed, tr("toob_retry")) { attempt++ } }
            c == null -> LoadingFeed(Modifier.padding(top = m.top + 72.dp))
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = m.bottom + 24.dp)) {
                item(key = "head") {
                    Box(Modifier.fillMaxWidth()) {
                        Box(Modifier.fillMaxWidth().height(if (m.wide) 300.dp else 230.dp)) {
                            RemoteImage(listOf(c.bannerUrl, c.avatarUrl), null, Modifier.fillMaxSize(), placeholder = Color(0xFF1A1A1D), decodeWidth = 1280, decodeHeight = 480)
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66050505), .4f to Color(0x33050505), 1f to Ink)))
                        }
                        Column(Modifier.padding(start = m.side, end = m.side, top = if (m.wide) 200.dp else 150.dp, bottom = 28.dp).staggerIn(60, dy = 40f)) {
                            Avatar(c.avatarUrl, c.title, 78.dp)
                            Txt(c.title, 34f, Modifier.padding(top = 14.dp), weight = 900, lines = 2, line = 1.02f, spacing = -.055f)
                            if (c.info.isNotBlank()) Txt(c.info, 13.5f, Modifier.padding(top = 8.dp), color = Dim, weight = 600, lines = 2, line = 1.4f)
                            Box(Modifier.padding(top = 18.dp)) {
                                val flip: () -> Unit = {
                                    if (!tube.isSignedIn) onSignIn() else {
                                        val on = !subscribed
                                        subscribed = on
                                        scope.launch { runCatching { tube.subscribe(id, on) }.onFailure { subscribed = !on } }
                                    }
                                }
                                if (subscribed) GlassButton(tr("toob_subscribed"), PhoneIcons.check, height = 46.dp, onClick = flip) else WhiteButton(tr("toob_subscribe"), height = 46.dp, onClick = flip)
                            }
                        }
                    }
                }
                feedRows(c.rows, m, actions) { row ->
                    scope.launch {
                        val more = runCatching { tube.more(row) }.getOrDefault(emptyList())
                        if (more.isNotEmpty()) channel = channel?.let { now -> now.copy(rows = now.rows.map { if (it.key == row.key) it.copy(items = it.items + more) else it }) }
                    }
                }
            }
        }
        TopShade(m, onBack)
    }
}

@Composable
private fun PlaylistPage(card: VideoCard, tube: YouTube, m: PageMetrics, actions: CardActions, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<FeedRow>?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val more = remember { MoreResults() }
    val title = when (card.browseId) { "VLWL" -> tr("toob_watch_later"); "VLLL" -> tr("toob_liked"); else -> card.title }
    LaunchedEffect(attempt) {
        failed = null
        runCatching { tube.browse(card.browseId.orEmpty()) }.fold({ rows = it }, { failed = failureText(it) })
    }
    Box(Modifier.fillMaxSize().background(Ink)) {
        val list = rows
        when {
            failed != null -> Centered(m) { Notice(tr("toob_error_title"), failed, tr("toob_retry")) { attempt++ } }
            list == null -> LoadingFeed(Modifier.padding(top = m.top + 72.dp))
            else -> {
                val items = (list.flatMap { it.items } + more.items).distinctBy { it.key }
                if (items.isEmpty()) Centered(m) { Notice(tr("toob_empty_title"), null, null) }
                else CardGrid(items, m, 60.dp, actions, compact = true, head = { Txt(title, 30f, weight = 900, lines = 2, line = 1.05f, spacing = -.05f) }) { more.load(scope, tube, list, items) }
            }
        }
        TopShade(m, onBack)
    }
}

@Composable
private fun TopShade(m: PageMetrics, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(m.top + 60.dp).background(Brush.verticalGradient(0f to Color(0xE6050505), .5f to Color(0x99050505), 1f to Color.Transparent)))
    Box(Modifier.padding(start = m.side - 8.dp, top = m.top + 8.dp)) { RoundButton(PhoneIcons.left, tr("toob_back"), 42.dp, 21.dp, fill = Color(0xA6050505), onClick = onBack) }
}

@Composable
private fun BottomNav(ui: PhoneUi, height: Dp, foot: Dp, account: Account?, dot: Boolean, hidden: Boolean) {
    val away = animateFloatAsState(if (hidden) 1f else 0f, tween(380, easing = Ease), label = "nav")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .graphicsLayer {
                    translationY = (size.height + 6.dp.toPx()) * away.value
                }
                .background(if (ui.tab == 1) Color(0xFF050505) else Color(0xF5050505))
                .drawBehind { drawRect(Color.White.copy(alpha = .08f), size = Size(size.width, 1.dp.toPx())) }
                .padding(top = 4.dp, bottom = (foot - 14.dp).coerceAtLeast(0.dp))
        ) {
            Row(Modifier.fillMaxSize()) {
                val shortsOn = LocalFeatures.current.shorts
                Tabs.forEachIndexed { index, item ->
                    if (index == 1 && !shortsOn) return@forEachIndexed
                    val on = index == ui.tab
                    val pop = remember { Animatable(1f) }
                    LaunchedEffect(on) { if (on) { pop.snapTo(.7f); pop.animateTo(1f, spring(.45f, 420f)) } }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().press(.82f) { ui.select(index) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Box(Modifier.size(26.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
                            if (index == 3 && account != null) Box(Modifier.size(24.dp).then(if (on) Modifier.border(2.dp, Color.White, CircleShape) else Modifier).padding(if (on) 2.dp else 0.dp)) { Avatar(account.photoUrl, account.name, if (on) 20.dp else 24.dp) }
                            else Glyph(if (on) item.active else item.icon, 26.dp)
                            if (index == 2 && dot) Box(Modifier.align(Alignment.TopEnd).offset(3.dp, (-2).dp).size(9.dp).background(AppColors.Accent, CircleShape))
                        }
                        Txt(tr(item.label), 10.5f, Modifier.padding(top = 3.dp), weight = if (on) 700 else 500)
                    }
                }
            }
        }
    }
}

@Composable
private fun Rail(ui: PhoneUi, top: Dp, foot: Dp) {
    val shortsOn = LocalFeatures.current.shorts
    val y = animateFloatAsState((if (!shortsOn && ui.tab > 1) ui.tab - 1 else ui.tab).toFloat(), spring(.68f, 260f), label = "railY")
    Column(
        Modifier.width(88.dp).fillMaxHeight().background(Color(0xFF08080A))
            .drawBehind { drawRect(Color.White.copy(alpha = .07f), Offset(size.width - 1.dp.toPx(), 0f), Size(1.dp.toPx(), size.height)) }
            .padding(top = top, bottom = foot),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.padding(top = 26.dp).drawBehind {
            val h = 72.dp.toPx()
            val bar = 28.dp.toPx()
            drawRoundRect(AppColors.Accent, Offset(-2.dp.toPx(), h * y.value + (h - bar) / 2), Size(6.dp.toPx(), bar), CornerRadius(3.dp.toPx()))
        }) {
            Tabs.forEachIndexed { index, item ->
                if (index == 1 && !shortsOn) return@forEachIndexed
                val on = index == ui.tab
                val tint by animateColorAsState(if (on) Color.White else Color(0xFF85858C), tween(250), label = "railC")
                Column(Modifier.size(88.dp, 72.dp).press(.92f) { ui.select(index) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Glyph(if (on) item.active else item.icon, 24.dp, tint)
                    Txt(tr(item.label), 11f, Modifier.padding(top = 5.dp), weight = if (on) 800 else 600, color = tint)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.padding(bottom = 18.dp)) { RoundButton(PhoneIcons.sliders, tr("toob_tab_settings"), 46.dp, 20.dp, fill = Color.White.copy(alpha = .08f)) { ui.settings = true } }
    }
}

@Composable
private fun VideoSurface(ui: PhoneUi, player: Player, fullRect: Rect, miniRect: Rect, full: Boolean, bars: PaddingValues, levels: ScreenLevels, extras: PlayerExtras, onFull: () -> Unit) {
    val density = LocalDensity.current
    val w = with(density) { fullRect.width.toDp() }
    val h = with(density) { fullRect.height.toDp() }
    Box(
        Modifier.size(w, h).graphicsLayer {
            val p = if (full) 0f else ui.dock.value
            val t = p.coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(0f, 0f)
            val s = lerp(1f, miniRect.width / fullRect.width, t)
            scaleX = s
            scaleY = s
            translationX = lerp(fullRect.left, miniRect.left, t)
            translationY = lerp(fullRect.top, miniRect.top + (miniRect.height - fullRect.height * s) / 2f, t) + (p - 1f).coerceAtLeast(0f) * 220.dp.toPx()
            alpha = (1f - (p - 1f) * 1.6f).coerceIn(0f, 1f)
            shape = RoundedCornerShape((if (full) 0.dp else 14.dp * t) / s)
            clip = !full && t > .001f
        }.background(Color.Black)
    ) {
        player.engine.Surface(Modifier.fillMaxSize())
        val controls by remember(ui) { derivedStateOf { ui.dock.value < .3f } }
        if (controls || full) Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (full) 1f else (1f - 4f * ui.dock.value).coerceIn(0f, 1f) }) {
            VideoOverlay(player, full, bars, levels, onMinimize = ui::minimize, onFull = onFull, extras = extras)
        } else Box(Modifier.fillMaxSize().press(1f) { ui.expand() })
    }
}

@Composable
private fun MiniBar(ui: PhoneUi, player: Player, x: Dp, y: Dp, width: Dp) {
    val shown by remember(ui) { derivedStateOf { ui.dock.value > .5f } }
    if (!shown) return
    val state = player.state
    Box(
        Modifier
            .offset(x, y)
            .size(width, 64.dp)
            .graphicsLayer {
                val p = ui.dock.value
                alpha = ((p - .72f) * 4f).coerceIn(0f, 1f) * (1f - (p - 1f) * 1.6f).coerceIn(0f, 1f)
                translationY = (p - 1f).coerceAtLeast(0f) * 220.dp.toPx()
                shape = RoundedCornerShape(16.dp)
                clip = true
            }
            .background(Color(0xFF17171A))
            .press(.98f) { ui.expand() }
    ) {
        Row(Modifier.fillMaxSize().padding(start = 126.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(state.title, 14f, weight = 800, spacing = -.01f)
                Txt(state.channel, 12f, Modifier.padding(top = 3.dp), color = Dim)
            }
            Box(Modifier.press(.85f) { player.togglePlay() }.size(44.dp), contentAlignment = Alignment.Center) {
                Glyph(if (state.playing) PhoneIcons.pause else PhoneIcons.play, 22.dp, label = tr(if (state.playing) "toob_btn_pause" else "toob_btn_play"))
            }
            Box(Modifier.press(.85f) { ui.close() }.size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.close, 20.dp, label = tr("toob_support_close")) }
        }
        if (state.durationMs > 0) Progress(state.positionMs / state.durationMs.toFloat(), Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp))
    }
}
