package watch.toob.tv.redesign.phone

import android.view.View
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import watch.toob.tv.redesign.data.VideoCard
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import watch.toob.common.remote.Remote
import watch.toob.tv.R
import watch.toob.tv.redesign.channel.ChannelController
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.player.ToobPlayerUi
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.SectionStore
import watch.toob.tv.redesign.ui.staggerIn

@Stable
internal class PhoneUi(private val scope: CoroutineScope) {
    var tab by mutableIntStateOf(0)
    var player by mutableStateOf<ToobPlayerUi?>(null)
    var fullscreen by mutableStateOf(false)
    var pip by mutableStateOf(false)
    var channel by mutableStateOf<ChannelController?>(null)
    var uploads by mutableStateOf<UploadsController?>(null)
    var settings by mutableStateOf(false)
    var playerSettings by mutableStateOf(false)
    var support by mutableStateOf(false)
    var reload by mutableIntStateOf(0)
    var signedIn by mutableStateOf(false)
    var childMode by mutableStateOf(false)
    var search by mutableStateOf(false)
    var bell by mutableStateOf(false)
    var signIn by mutableStateOf(false)
    var ask by mutableStateOf<Ask?>(null)
    var seed by mutableStateOf<ShortsSeed?>(null)
    var fromShorts by mutableStateOf(false)
    val tops = mutableStateListOf(0, 0, 0, 0)

    val paged: Boolean get() = search || bell || signIn
    val dock = Animatable(GONE)

    val expanded: Boolean get() = player != null && dock.targetValue < .5f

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

    fun dismiss(onGone: () -> Unit) {
        scope.launch {
            dock.animateTo(GONE, tween(260, easing = Ease))
            onGone()
        }
    }

    companion object {
        const val GONE = 1.8f
        private val SPRING = spring<Float>(dampingRatio = .84f, stiffness = 330f)
    }
}

internal class PhoneCallbacks(
    val actions: CardActions,
    val close: () -> Unit,
    val closeChannel: () -> Unit,
    val closeUploads: () -> Unit,
    val full: (Boolean) -> Unit,
    val share: () -> Unit,
    val voice: ((String) -> Unit) -> Unit,
    val levels: ScreenLevels,
)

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

private class PhoneTab(val label: Int, val icon: ImageVector, val active: ImageVector)

private val Tabs = listOf(
    PhoneTab(R.string.toob_tab_home, NavIcons.home, NavIcons.homeOn),
    PhoneTab(R.string.toob_tab_shorts, NavIcons.shorts, NavIcons.shortsOn),
    PhoneTab(R.string.toob_tab_subscriptions, NavIcons.subs, NavIcons.subsOn),
    PhoneTab(R.string.toob_tab_you, NavIcons.user, NavIcons.user),
)

@Composable
internal fun PhoneApp(ui: PhoneUi, services: AppServices, video: View, callbacks: PhoneCallbacks) {
    val density = LocalDensity.current
    val areas = remember { DragAreas() }
    val data = remember { PhoneData() }
    val account by produceState<PhoneAccount?>(null, ui.signedIn, ui.reload) { value = if (ui.signedIn) runCatching { data.account() }.getOrNull() else null }
    val unread by produceState(0, ui.signedIn, ui.reload) { value = if (ui.signedIn) runCatching { data.notifications().count { it.unread } }.getOrDefault(0) else 0 }
    fun select(index: Int) {
        if (index == ui.tab) ui.tops[index] = ui.tops[index] + 1
        if (index == 1 && ui.player != null && !ui.fromShorts) callbacks.close()
        if (ui.tab == 1 && index != 1 && ui.fromShorts) { ui.fromShorts = false; callbacks.close() }
        ui.tab = index
    }
    val open = remember(callbacks) {
        CardActions({ card ->
            if (ui.tab == 1 || ui.fromShorts) {
                if (ui.fromShorts) callbacks.close()
                ui.fromShorts = false
                ui.tab = 0
            }
            callbacks.actions.open(card)
        }, callbacks.actions.menu)
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Ink).dockDrag(ui, areas)) {
        val width = maxWidth
        val height = maxHeight
        val wide = width >= 840.dp
        val bars = WindowInsets.systemBars.asPaddingValues()
        val cutout = WindowInsets.displayCutout.asPaddingValues()
        val top = maxOf(bars.calculateTopPadding(), cutout.calculateTopPadding())
        val foot = bars.calculateBottomPadding()
        val nav = if (wide) 0.dp else 50.dp + foot
        val shortsMode = ui.tab == 1 && !ui.paged && !ui.fullscreen && !ui.pip
        val rail = if (wide) 88.dp else 0.dp
        val player = ui.player
        val full = ui.fullscreen || ui.pip

        var navHidden by remember { mutableStateOf(false) }
        val scroll = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available.y < -6f) navHidden = true else if (available.y > 6f) navHidden = false
                    return Offset.Zero
                }
            }
        }

        val bottomSpace = nav + (if (player != null && !shortsMode) 76.dp else 0.dp) + if (wide) foot else 0.dp
        val metrics = PageMetrics(width - rail, height, top, bottomSpace, wide)

        if (!full) {
            Box(Modifier.fillMaxSize().padding(start = rail).nestedScroll(scroll)) {
                Browse(ui, services, data, metrics, PhoneMetrics(width - rail, height, top, bottomSpace), open, callbacks, unread, shortsMode) { select(it) }
                ui.channel?.let { key(it) { ChannelPage(it, metrics, back = !ui.expanded, callbacks.closeChannel) } }
                ui.uploads?.let { key(it) { UploadsPage(it, metrics, back = !ui.expanded, callbacks.closeUploads) } }
            }
        }

        val aspect = player?.state?.aspect ?: (16f / 9f)
        val fullRect = with(density) {
            when {
                full -> Rect(0f, 0f, width.toPx(), height.toPx())
                wide -> {
                    val w = (width - rail - 56.dp - 24.dp) * .64f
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
        val miniY = height - nav - 8.dp - 64.dp - if (wide) 12.dp + foot else 0.dp
        val miniRect = with(density) { Rect(miniX.toPx(), miniY.toPx(), (miniX + 114.dp).toPx(), (miniY + 64.dp).toPx()) }

        val pageVisible by remember(ui) { derivedStateOf { ui.player != null && ui.dock.value < .62f } }
        if (player != null && pageVisible && !full && !shortsMode) {
            Box(Modifier.fillMaxSize().padding(start = rail).drawBehind { drawRect(Ink, alpha = (1f - 1.7f * ui.dock.value).coerceIn(0f, 1f)) }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } })
            val fade = Modifier.graphicsLayer {
                alpha = (1f - 2.4f * ui.dock.value).coerceIn(0f, 1f)
                translationY = ui.dock.value * 160.dp.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            val end = with(density) { fullRect.bottom.toDp() }
            if (wide) {
                val w = with(density) { fullRect.width.toDp() }
                Box(Modifier.padding(start = rail + 28.dp, top = end).width(w).fillMaxHeight().then(fade)) {
                    VideoDetailsList(player, PaddingValues(top = 22.dp, bottom = foot + 24.dp), related = false, callbacks.share, { ui.ask = it }, data)
                }
                Box(Modifier.padding(start = rail + 28.dp + w + 28.dp, end = 24.dp).fillMaxSize().then(fade)) {
                    RelatedList(player, PaddingValues(top = top + 22.dp, bottom = foot + 24.dp))
                }
            } else {
                Box(Modifier.padding(top = end).fillMaxSize().then(fade)) {
                    VideoDetailsList(player, PaddingValues(start = 12.dp, end = 12.dp, top = 14.dp, bottom = foot + 28.dp), related = true, callbacks.share, { ui.ask = it }, data)
                }
            }
        }

        if (!full) {
            if (wide) Rail(ui, top, foot, { select(it) }) { ui.settings = true }
            else BottomNav(ui, nav, foot, account, unread > 0, shortsMode) { select(it) }
        }

        if (player != null && !full && !shortsMode) MiniBar(ui, player, miniX, miniY, miniWidth, callbacks)
        val pm = PhoneMetrics(width - rail, height, top, foot + 16.dp)
        SlideIn(ui.search) { Box(Modifier.padding(start = rail)) { SearchPage(services, PageMetrics(width - rail, height, top, foot + 16.dp, wide).also { it.narrow = true }, open, callbacks.voice) { ui.search = false } } }
        SlideIn(ui.bell) { Box(Modifier.padding(start = rail)) { BellPage(data, pm, { id -> ui.bell = false; open.open(VideoCard("n-$id", id, "", "", null, null, listOf("https://i.ytimg.com/vi/$id/hq720.jpg"), null, 0f, false)) }) { ui.bell = false } } }
        SlideIn(ui.signIn) {
            Box(Modifier.padding(start = rail)) {
                SignInPage(stringResource(R.string.toob_tab_you), services.account, PageMetrics(width - rail, height, top + 44.dp, foot + 16.dp, wide)) { ui.signIn = false; ui.signedIn = true; ui.reload++ }
                Box(Modifier.padding(start = 4.dp, top = top + 4.dp).press(.86f) { ui.signIn = false }.size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
            }
        }

        val extras = remember(callbacks, data) { PlayerExtras(callbacks.share, { ui.ask = it }, { ui.playerSettings = true }, data) }
        areas.full = fullRect
        areas.mini = with(density) { miniRect.copy(right = miniRect.left + miniWidth.toPx()) }
        areas.active = player != null && !full && !ui.settings && !ui.playerSettings && !ui.support && !shortsMode && ui.ask == null && !ui.paged
        val shortsRect = with(density) { Rect(rail.toPx(), 0f, width.toPx(), (height - nav).toPx()) }
        VideoSurface(
            ui, video, if (shortsMode) shortsRect else fullRect, if (shortsMode) shortsRect else miniRect, full || shortsMode, bars, callbacks, extras,
            plain = shortsMode, modifier = Modifier.zIndex(if (shortsMode) -1f else 0f),
        )

        if (!full) {
            SettingsSheet(ui.settings, services.settings, wide, foot, onSupport = { ui.settings = false; ui.support = true }) { ui.settings = false }
            SupportSheet(ui.support, wide, foot) { ui.support = false }
            AskSheet(ui.ask, wide, foot, onSignIn = { ui.ask = null; ui.signIn = true }) { ui.ask = null }
            PhoneMessages(top, active = !ui.childMode)
        }
        PlayerSettingsSheet(ui.playerSettings, player, wide || full, foot) { ui.playerSettings = false }
    }

    BackHandler(enabled = ui.tab != 0 && (!ui.expanded || ui.tab == 1) && ui.channel == null && ui.uploads == null && !ui.paged) { select(0) }
    BackHandler(enabled = ui.paged && ui.ask == null) { ui.search = false; ui.bell = false; ui.signIn = false }
    BackHandler(enabled = ui.ask != null) { ui.ask = null }
    BackHandler(enabled = ui.expanded && ui.tab != 1) { if (ui.fullscreen) callbacks.full(false) else ui.minimize() }
    BackHandler(enabled = ui.settings || ui.support) { ui.settings = false; ui.support = false }
    BackHandler(enabled = ui.playerSettings) { ui.playerSettings = false }
}

@Composable
private fun Browse(ui: PhoneUi, services: AppServices, data: PhoneData, m: PageMetrics, pm: PhoneMetrics, actions: CardActions, callbacks: PhoneCallbacks, unread: Int, shortsMode: Boolean, select: (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    val sections = remember(services.sections) { services.sections.sections() }
    val store = remember(services.sections, ui.reload) { SectionStore(services.sections, scope) }
    val shortsOn = remember { Remote.isEnabled("shorts") }
    val onShort: (VideoCard, List<VideoCard>) -> Unit = { card, list -> ui.seed = ShortsSeed(card, list); select(1) }
    val bell: (() -> Unit)? = if (ui.signedIn) ({ ui.bell = true }) else null
    val search = { ui.search = true }
    val signIn = { ui.signIn = true }
    AnimatedContent(
        ui.tab, Modifier.fillMaxSize(),
        transitionSpec = { (fadeIn(tween(350)) + slideInVertically(tween(500, easing = Ease)) { it / 80 }) togetherWith fadeOut(tween(160)) },
        label = "tab",
    ) { tab ->
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                0 -> StartPage(store, sections, pm, unread, actions, if (shortsOn) onShort else { card, _ -> actions.open(card) }, bell, search, ui.tops[0])
                1 -> PhoneShortsPage(
                    store, sections, ui.seed, ui.player, shortsMode && ui.ask == null && !ui.settings && !ui.support, ui.signedIn, pm,
                    onPlay = { card -> ui.fromShorts = true; callbacks.actions.open(card) }, onAsk = { ui.ask = it }, onShare = { callbacks.share() }, onSearch = search,
                )
                2 -> SubsPage(data, store, sections, ui.signedIn, pm, unread, actions, onShort, { }, bell, search, signIn, ui.tops[2])
                else -> YouPage(data, store, sections, ui.signedIn, pm, actions, search, { ui.settings = true }, { ui.support = true }, signIn, ui.tops[3])
            }
        }
    }
}

private fun visibleTabs(childMode: Boolean): List<Int> =
    Tabs.indices.filter { (!childMode || it >= 2) && (it != 1 || Remote.isEnabled("shorts")) }

@Composable
private fun BottomNav(ui: PhoneUi, height: Dp, foot: Dp, account: PhoneAccount?, dot: Boolean, shortsMode: Boolean, select: (Int) -> Unit) {
    val shown = remember(ui.childMode) { visibleTabs(ui.childMode) }
    LaunchedEffect(shown) { if (ui.tab !in shown) ui.tab = shown.first() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .graphicsLayer {
                    val expanded = if (ui.player != null && !shortsMode) (1f - ui.dock.value).coerceIn(0f, 1f) else 0f
                    translationY = (size.height + 6.dp.toPx()) * expanded
                }
                .background(if (shortsMode) Color(0xFF050505) else Color(0xF5050505))
                .drawBehind { drawRect(Color.White.copy(alpha = .08f), size = Size(size.width, 1.dp.toPx())) }
                .padding(bottom = foot)
        ) {
            Row(Modifier.fillMaxSize()) {
                shown.forEach { index ->
                    val item = Tabs[index]
                    val on = index == ui.tab
                    val pop = remember { Animatable(1f) }
                    LaunchedEffect(on) { if (on) { pop.snapTo(.7f); pop.animateTo(1f, spring(.45f, 420f)) } }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().press(.82f) { select(index) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Box(Modifier.size(26.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
                            if (index == 3 && account != null) Box(Modifier.size(24.dp).then(if (on) Modifier.border(2.dp, Color.White, CircleShape) else Modifier).padding(if (on) 2.dp else 0.dp)) { Avatar(account.photoUrl, account.name, if (on) 20.dp else 24.dp) }
                            else Glyph(if (on) item.active else item.icon, 26.dp)
                            if (index == 2 && dot) Box(Modifier.align(Alignment.TopEnd).offset(3.dp, (-2).dp).size(9.dp).background(AppColors.Accent, CircleShape))
                        }
                        Txt(stringResource(item.label), 10.5f, Modifier.padding(top = 3.dp), weight = if (on) 700 else 500)
                    }
                }
            }
        }
    }
}

@Composable
private fun Rail(ui: PhoneUi, top: Dp, foot: Dp, select: (Int) -> Unit, onSettings: () -> Unit) {
    val shown = remember(ui.childMode) { visibleTabs(ui.childMode) }
    LaunchedEffect(shown) { if (ui.tab !in shown) ui.tab = shown.first() }
    val y = animateFloatAsState(shown.indexOf(ui.tab).coerceAtLeast(0).toFloat(), spring(.68f, 260f), label = "railY")
    Column(
        Modifier
            .width(88.dp)
            .fillMaxHeight()
            .background(Color(0xFF08080A))
            .drawBehind { drawRect(Color.White.copy(alpha = .07f), Offset(size.width - 1.dp.toPx(), 0f), Size(1.dp.toPx(), size.height)) }
            .padding(top = top, bottom = foot),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.padding(top = 26.dp).drawBehind {
                val h = 72.dp.toPx()
                val bar = 28.dp.toPx()
                drawRoundRect(AppColors.Accent, Offset(-2.dp.toPx(), h * y.value + (h - bar) / 2), Size(6.dp.toPx(), bar), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            }
        ) {
            shown.forEach { index ->
                val item = Tabs[index]
                val on = index == ui.tab
                val tint by animateColorAsState(if (on) Color.White else Color(0xFF85858C), tween(250), label = "railC")
                Column(Modifier.size(88.dp, 72.dp).press(.92f) { select(index) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Glyph(if (on) item.active else item.icon, 24.dp, tint)
                    Txt(stringResource(item.label), 11f, Modifier.padding(top = 5.dp), weight = if (on) 800 else 600, color = tint)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.padding(bottom = 18.dp)) { RoundButton(PhoneIcons.sliders, stringResource(R.string.toob_tab_settings), 46.dp, 20.dp, fill = Color.White.copy(alpha = .08f), onClick = onSettings) }
    }
}

@Composable
private fun VideoSurface(ui: PhoneUi, video: View, fullRect: Rect, miniRect: Rect, full: Boolean, bars: PaddingValues, callbacks: PhoneCallbacks, extras: PlayerExtras, plain: Boolean = false, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val player = ui.player
    val w = with(density) { fullRect.width.toDp() }
    val h = with(density) { fullRect.height.toDp() }
    Box(
        modifier
            .size(w, h)
            .graphicsLayer {
                val p = if (full) 0f else ui.dock.value
                val t = p.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0f, 0f)
                val s = lerp(1f, miniRect.width / fullRect.width, t)
                scaleX = s
                scaleY = s
                val shrunk = fullRect.height * s
                translationX = lerp(fullRect.left, miniRect.left, t)
                translationY = lerp(fullRect.top, miniRect.top + (miniRect.height - shrunk) / 2f, t) + (p - 1f).coerceAtLeast(0f) * 220.dp.toPx()
                alpha = if (player == null) 0f else if (plain) 1f else (1f - (p - 1f) * 1.6f).coerceIn(0f, 1f)
                shape = RoundedCornerShape((if (full) 0.dp else 14.dp * t) / s)
                clip = !full && t > .001f
            }
            .background(Color.Black)
    ) {
        AndroidView({ video }, Modifier.fillMaxSize())
        if (player != null && !plain) {
            val controls by remember(ui) { derivedStateOf { ui.dock.value < .3f } }
            if ((controls || full) && !ui.pip) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (full) 1f else (1f - 4f * ui.dock.value).coerceIn(0f, 1f) }) {
                    VideoOverlay(player, full, bars, callbacks.levels, onMinimize = ui::minimize, onFull = { callbacks.full(!ui.fullscreen) }, extras = extras)
                }
            } else if (!ui.pip) {
                Box(Modifier.fillMaxSize().press(1f) { ui.expand() })
            }
        }
    }
}

@Composable
private fun MiniBar(ui: PhoneUi, player: ToobPlayerUi, x: Dp, y: Dp, width: Dp, callbacks: PhoneCallbacks) {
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
                Glyph(if (state.playing) PhoneIcons.pause else PhoneIcons.play, 22.dp, label = stringResource(if (state.playing) R.string.toob_btn_pause else R.string.toob_btn_play))
            }
            Box(Modifier.press(.85f, onClick = callbacks.close).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.close, 20.dp, label = stringResource(R.string.toob_support_close)) }
        }
        if (state.durationMs > 0) Progress(state.positionMs / state.durationMs.toFloat(), Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp))
    }
}
