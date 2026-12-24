package watch.toob.tv.redesign.phone

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import watch.toob.common.app.models.local.ChannelFaces
import watch.toob.common.app.models.local.LocalChanges
import watch.toob.common.app.models.local.LocalHistory
import watch.toob.common.app.models.local.LocalNotices
import watch.toob.common.misc.ChildMode
import watch.toob.common.misc.DeviceKind
import watch.toob.common.remote.Remote
import watch.toob.tv.R
import watch.toob.tv.redesign.channel.ChannelController
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.phone.news.ChannelBells
import watch.toob.tv.redesign.phone.news.NewsWorker
import watch.toob.tv.redesign.player.ToobPlayerUi
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.FollowOwnChanges
import watch.toob.tv.redesign.ui.LocalDeArrow
import watch.toob.tv.redesign.ui.SearchEntry
import watch.toob.tv.redesign.ui.SectionStore
import watch.toob.tv.redesign.ui.rememberFavorites
import watch.toob.tv.redesign.ui.appLanguage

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
    private var child by mutableStateOf(false)
    private var signInOpen by mutableStateOf(false)
    var childMode: Boolean
        get() = child
        set(value) {
            child = value
            if (value) signInOpen = false
        }
    var search by mutableStateOf(false)
    var searchEntry by mutableStateOf(SearchEntry())
    var bell by mutableStateOf(false)
    var signIn: Boolean
        get() = signInOpen
        set(value) {
            signInOpen = value && !child
        }
    var history by mutableStateOf(false)
    var clearing by mutableStateOf(false)
    var ask by mutableStateOf<Ask?>(null)
    var bellAsk by mutableStateOf<BellAsk?>(null)
    var bellAllowed by mutableStateOf(true)
    var seed by mutableStateOf<ShortsSeed?>(null)
    var fromShorts by mutableStateOf(false)
    var background by mutableStateOf(false)
    var notice by mutableStateOf<ShortNotice?>(null)
    var shortId: String? = null
    val seenShorts = HashSet<String>()
    var leaving by mutableStateOf(false)
    var turning by mutableStateOf(false)
    var dragging by mutableStateOf(false)
    var shortsHidden by mutableStateOf(false)
    val tops = mutableStateListOf(0, 0, 0, 0)

    val paged: Boolean get() = search || bell || signIn || history
    val dock = Animatable(GONE)

    val expanded: Boolean get() = player != null && dock.targetValue < .5f

    fun expand() {
        scope.launch { dock.animateTo(0f, SPRING) }
    }

    fun minimize() {
        fullscreen = false
        scope.launch { dock.animateTo(1f, SPRING) }
    }

    fun settle(velocity: Float, docked: Boolean, onClose: () -> Unit) {
        if (docked && (dock.value > 1.1f || dock.value > 1.01f && velocity > .9f)) onClose()
        else if (dock.value > .4f && velocity > -.9f || velocity > .9f) scope.launch { dock.animateTo(1f, SPRING, velocity) }
        else scope.launch { dock.animateTo(0f, SPRING, velocity) }
    }

    fun drag(delta: Float) {
        scope.launch { dock.snapTo((dock.value + delta).coerceIn(0f, 1.5f)) }
    }

    fun gone() {
        scope.launch { dock.snapTo(GONE) }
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
    val channel: (ChannelChip) -> Unit,
    val background: (Boolean) -> Unit,
    val channelOf: (VideoCard) -> String?,
    val bell: BellCallbacks,
)

internal class BellCallbacks(
    val toggle: (channelId: String, title: String) -> Unit,
    val ask: (BellAsk) -> Unit,
    val settings: (BellAsk) -> Unit,
)

private val DockTravel = 420.dp
private const val STALE_AFTER_MS = 20 * 60_000L
private const val HISTORY_DELAY_MS = 1_500L

private class PageFrame(val width: Dp, val height: Dp, val top: Dp, val foot: Dp, val nav: Dp, val rail: Dp, val wide: Boolean)

private class DragAreas {
    var full = Rect.Zero
    var mini = Rect.Zero
    var active = false
}

private fun Modifier.dockDrag(ui: PhoneUi, areas: DragAreas, onClose: () -> Unit) = pointerInput(ui) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val docked = ui.dock.value > .5f
        val area = if (docked) areas.mini else areas.full
        if (!areas.active || !area.contains(down.position)) return@awaitEachGesture
        val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        val tracker = VelocityTracker()
        val travel = DockTravel.toPx()
        ui.dragging = true
        try {
            verticalDrag(start.id) { change ->
                tracker.addPosition(change.uptimeMillis, change.position)
                ui.drag(change.positionChange().y / travel)
                change.consume()
            }
        } finally {
            ui.dragging = false
        }
        ui.settle(tracker.calculateVelocity().y / travel, docked, onClose)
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
    val context = LocalContext.current
    val areas = remember { DragAreas() }
    val data = remember { PhoneData() }
    val scope = rememberCoroutineScope()
    val account by produceState<PhoneAccount?>(null, ui.signedIn, ui.reload) { value = if (ui.signedIn) runCatching { data.account() }.getOrNull() else null }
    val alerts by produceState(0, ui.signedIn, ui.reload) { value = if (ui.signedIn) runCatching { data.notifications().count { it.unread } }.getOrDefault(0) else 0 }
    val news = rememberUnreadNews(!ui.signedIn)
    val unread = if (ui.signedIn) alerts else news
    val served by produceState(emptyList<ChannelChip>(), ui.signedIn, ui.reload) { value = if (ui.signedIn) runCatching { data.channels() }.getOrDefault(emptyList()) else emptyList() }
    val own = rememberOwnChannels(services, ui.signedIn)
    val channels = if (ui.signedIn) served else own
    val faces = remember { Faces() }
    val bellChanges by ChannelBells.changes.collectAsState()
    val subscriptionChanges by LocalChanges.subscriptions.collectAsState()
    LaunchedEffect(ui.signedIn, bellChanges, subscriptionChanges) { withContext(Dispatchers.IO) { NewsWorker.refresh(context) } }
    val bellOn = remember(bellChanges, subscriptionChanges, ui.signedIn, ui.bellAllowed) { { id: String -> ui.bellAllowed && ChannelBells.isOn(id) } }
    LaunchedEffect(channels) { faces.fill(channels) }
    LaunchedEffect(faces) { ChannelFaces.known.collect { faces.learn(it) } }
    val face = remember(callbacks) { { card: VideoCard -> faces.find(callbacks.channelOf(card), card.channel) } }
    fun leaveShorts() {
        if (ui.fromShorts) {
            ui.fromShorts = false
            ui.leaving = true
            callbacks.close()
        }
    }
    fun select(index: Int) {
        val covered = ui.channel != null || ui.uploads != null || ui.paged
        if (covered) {
            callbacks.closeUploads()
            callbacks.closeChannel()
            ui.search = false
            ui.bell = false
            ui.signIn = false
            ui.history = false
        } else if (index == ui.tab) ui.tops[index] = ui.tops[index] + 1
        if (index == 1 && ui.tab != 1 && ui.player != null && !ui.fromShorts) callbacks.close()
        if (index != 1) leaveShorts()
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
    val saved = stringResource(R.string.toob_saved)
    val failed = stringResource(R.string.toob_try_again_later)
    val heardOn = stringResource(R.string.toob_background_on)
    val heardOff = stringResource(R.string.toob_background_off)
    val extras = remember(callbacks, data, saved, heardOn) {
        PlayerExtras(
            callbacks.share, { ui.ask = it }, { ui.playerSettings = true }, data,
            background = { ui.background },
            onBackground = { on -> callbacks.background(on); ui.notice = ShortNotice(if (on) heardOn else heardOff) },
            saveForLater = { id ->
                if (!data.isSignedIn) ui.ask = Ask.LATER else if (id != null) scope.launch {
                    ui.notice = ShortNotice(if (runCatching { data.watchLater(id) }.isSuccess) saved else failed)
                }
            },
            face = { id -> faces.find(id, "") },
        )
    }
    CompositionLocalProvider(LocalFace provides face, LocalDeArrow provides true) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Ink).dockDrag(ui, areas, callbacks.close)) {
        val width = maxWidth
        val height = maxHeight
        val wide = width >= 840.dp
        val bars = WindowInsets.systemBars.asPaddingValues()
        val cutout = WindowInsets.displayCutout.asPaddingValues()
        val top = maxOf(bars.calculateTopPadding(), cutout.calculateTopPadding())
        val foot = bars.calculateBottomPadding()
        val navFoot = if (foot in 12.dp..30.dp) foot - 5.dp else foot
        val nav = if (wide) 0.dp else 50.dp + navFoot
        val rail = if (wide) 88.dp else 0.dp
        val player = ui.player
        val full = ui.fullscreen || ui.pip || ui.turning && (width > height && !DeviceKind.isTablet(context) || minOf(width, height) < 240.dp)
        val shorts = ui.tab == 1 && !full
        val shortsActive = shorts && !ui.paged && ui.channel == null && ui.uploads == null
        val docks = player != null && !shorts && !ui.leaving

        val covered = ui.paged && ui.channel == null && ui.uploads == null || ui.signIn
        val navGone = animateFloatAsState(if (covered) 1f else 0f, tween(320, easing = Ease), label = "navGone")
        val mini = if (docks) (if (wide) 88.dp else 64.dp) else 0.dp
        val here = PageFrame(width, height, top, foot, nav, rail, wide)
        val kept = remember { arrayOf(here) }
        if (!full) kept[0] = here
        val page = kept[0]

        Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).size(page.width, page.height).graphicsLayer { alpha = if (full) 0f else 1f }.then(if (full) Modifier.clearAndSetSemantics {} else Modifier)) {
            val bottomSpace = page.nav + mini + if (page.wide) page.foot else 0.dp
            val pageBottom = page.foot + 16.dp + mini
            val metrics = PageMetrics(page.width - page.rail, page.height, page.top, bottomSpace, page.wide)
            Box(Modifier.fillMaxSize().padding(start = page.rail)) {
                Browse(ui, services, channels, account, metrics, PhoneMetrics(page.width - page.rail, page.height, page.top, bottomSpace), open, callbacks, unread, shortsActive, shorts) { select(it) }
                SlideIn(ui.search) { SearchPage(services, PageMetrics(page.width - page.rail, page.height, page.top, pageBottom, page.wide).also { it.narrow = true }, open, ui.searchEntry, callbacks.voice) { ui.search = false } }
                SlideIn(ui.bell) {
                    val watch = { id: String -> open.open(VideoCard("n-$id", id, "", "", null, null, listOf("https://i.ytimg.com/vi/$id/hq720.jpg"), null, 0f, false)) }
                    val pages = PhoneMetrics(page.width - page.rail, page.height, page.top, pageBottom)
                    if (!ui.signedIn) NewsPage(pages, watch, { select(2) }) { ui.bell = false }
                    else BellPage(data, pages, watch) { ui.bell = false }
                }
                ui.channel?.let { key(it) { ChannelPage(it, metrics, back = !ui.expanded || shorts, { id -> bellOn(id) }, callbacks.bell.toggle, callbacks.closeChannel) } }
                ui.uploads?.let { key(it) { UploadsPage(it, metrics, back = !ui.expanded || shorts, callbacks.closeUploads) } }
            }
            if (page.wide) Rail(ui, page.top, page.foot, { select(it) }) { ui.settings = true }
            else BottomNav(ui, page.nav, page.nav - 50.dp, account, channels.any { it.fresh }, shorts && !covered, { navGone.value }) { select(it) }
            Box(Modifier.fillMaxSize().padding(start = page.rail)) {
                SlideIn(ui.signIn) {
                    SignInPage(services.account, PageMetrics(page.width - page.rail, page.height, page.top + 44.dp, pageBottom, page.wide)) { ui.signIn = false; ui.signedIn = true; ui.reload++ }
                    Box(Modifier.padding(start = 4.dp, top = page.top + 4.dp).press(.86f) { ui.signIn = false }.size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
                }
            }
        }

        val aspect = player?.state?.aspect ?: (16f / 9f)
        val openRect = with(density) {
            if (page.wide) {
                val w = (page.width - page.rail - 56.dp - 24.dp) * .64f
                val x = page.rail + 28.dp
                val y = page.top + 20.dp
                Rect(x.toPx(), y.toPx(), (x + w).toPx(), (y + w * 9f / 16f).toPx())
            } else {
                val h = if (aspect < 1f) minOf(page.width / aspect, page.height * .62f) else page.width * 9f / 16f
                Rect(0f, page.top.toPx(), page.width.toPx(), (page.top + h).toPx())
            }
        }
        val fullRect = if (full) with(density) { Rect(0f, 0f, width.toPx(), height.toPx()) } else openRect
        val miniWidth = if (wide) 440.dp else width
        val miniX = if (wide) rail + 28.dp else 0.dp
        val miniY = if (wide) height - 84.dp - foot else height - 64.dp - nav
        val sink = { navGone.value * (nav - foot).coerceAtLeast(0.dp).value }
        val miniRect = with(density) { Rect(miniX.toPx(), miniY.toPx(), (miniX + 114.dp).toPx(), (miniY + 64.dp).toPx()) }

        val pageVisible by remember(ui) { derivedStateOf { ui.player != null && ui.dock.value < .62f } }
        if (player != null && docks && pageVisible && ui.tab != 1) Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).size(page.width, page.height).graphicsLayer { alpha = if (full) 0f else 1f }.then(if (full) Modifier.clearAndSetSemantics {} else Modifier)) {
            Box(Modifier.fillMaxSize().padding(start = page.rail).drawBehind { drawRect(Ink, alpha = (1f - 1.7f * ui.dock.value).coerceIn(0f, 1f)) }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } })
            if (!page.wide) Box(Modifier.fillMaxWidth().height(page.top).drawBehind { drawRect(Color.Black, alpha = (1f - 2.4f * ui.dock.value).coerceIn(0f, 1f)) })
            val fade = Modifier.graphicsLayer {
                alpha = (1f - 2.4f * ui.dock.value).coerceIn(0f, 1f)
                translationY = ui.dock.value * 160.dp.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            val end = with(density) { openRect.bottom.toDp() }
            if (page.wide) {
                val w = with(density) { openRect.width.toDp() }
                Box(Modifier.padding(start = page.rail + 28.dp, top = end).width(w).fillMaxHeight().then(fade)) {
                    VideoDetailsList(player, PaddingValues(top = 22.dp, bottom = page.foot + 24.dp), related = false, extras)
                }
                Box(Modifier.padding(start = page.rail + 28.dp + w + 28.dp, end = 24.dp).fillMaxSize().then(fade)) {
                    RelatedList(player, PaddingValues(top = page.top + 22.dp, bottom = page.foot + 24.dp))
                }
            } else {
                Box(Modifier.padding(top = end).fillMaxSize().then(fade)) {
                    VideoDetailsList(player, PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = page.foot + 28.dp), related = true, extras)
                }
            }
        }

        if (docks && !full && !wide && foot > 0.dp) Box(
            Modifier.offset(0.dp, height - foot).size(width, foot)
                .graphicsLayer { alpha = navGone.value * ((ui.dock.value - .72f) * 4f).coerceIn(0f, 1f) * (1f - (ui.dock.value - 1f) * 5f).coerceIn(0f, 1f) }
                .background(Ink)
        )
        if (docks && !full) MiniBar(ui, player, miniX, miniY, miniWidth, wide, sink, callbacks)

        areas.full = fullRect
        areas.mini = with(density) { miniRect.copy(right = miniRect.left + miniWidth.toPx()).translate(0f, if (covered && !wide) (nav - foot).toPx() else 0f) }
        areas.active = docks && !full && !ui.settings && !ui.playerSettings && !ui.support && !ui.clearing && ui.ask == null && ui.bellAsk == null
        val shortsRect = with(density) { Rect(rail.toPx(), 0f, width.toPx(), (height - nav).toPx()) }
        VideoSurface(
            ui, video, if (shorts) shortsRect else fullRect, if (shorts) shortsRect else miniRect, full || shorts, wide, bars, callbacks, extras, sink,
            plain = shorts, modifier = Modifier.zIndex(if (shorts) -1f else 0f),
        )

        if (!full) {
            SettingsSheet(ui.settings, services.settings, wide, foot, !ui.childMode, onSupport = { ui.settings = false; ui.support = true }) { ui.settings = false }
            SupportSheet(ui.support, wide, foot) { ui.support = false }
            ClearHistorySheet(ui.clearing, wide, foot, onClear = {
                ui.clearing = false
                LocalHistory.clear()
                LocalNotices.show(context, R.string.toob_history_cleared, LocalNotices.Kind.REMOVED)
            }) { ui.clearing = false }
        }
        LaunchedEffect(ui.ask, ui.childMode) {
            if (ui.ask == null || !ui.childMode) return@LaunchedEffect
            ui.ask = null
            ChildMode.denyLink(context)
        }
        AskSheet(ui.ask.takeUnless { ui.childMode }, wide || full && width > height, foot, onSignIn = {
            ui.ask = null
            if (ui.fullscreen) callbacks.full(false)
            if (ui.player != null && !shorts) ui.minimize()
            ui.signIn = true
        }) { ui.ask = null }
        BellSheet(ui.bellAsk, wide || full && width > height, foot, callbacks.bell.ask, callbacks.bell.settings) { ui.bellAsk = null }
        PlayerSettingsSheet(ui.playerSettings, player, wide || full && width > height, foot, extras) { ui.playerSettings = false }
        if (!ui.pip) PhoneToast(ui.notice, if (full || ui.expanded && !shorts) foot + 24.dp else nav + mini) { ui.notice = null }
        if (!ui.pip) OwnToast(if (full) 8.dp else top)
        if (!full) PhoneMessages(top, active = !ui.childMode)
    }
    }

    val overlay = ui.channel != null || ui.uploads != null
    BackHandler(enabled = ui.tab != 0 && (!ui.expanded || ui.tab == 1) && !overlay && !ui.paged) { select(0) }
    BackHandler(enabled = ui.paged && !overlay) { if (ui.search) ui.search = false else { ui.bell = false; ui.signIn = false; ui.history = false } }
    BackHandler(enabled = ui.signIn) { ui.signIn = false }
    BackHandler(enabled = ui.expanded && ui.tab != 1) { if (ui.fullscreen) callbacks.full(false) else ui.minimize() }
    BackHandler(enabled = ui.ask != null) { ui.ask = null }
    BackHandler(enabled = ui.bellAsk != null) { ui.bellAsk = null }
    BackHandler(enabled = ui.settings || ui.support) { ui.settings = false; ui.support = false }
    BackHandler(enabled = ui.playerSettings) { ui.playerSettings = false }
    BackHandler(enabled = ui.clearing) { ui.clearing = false }
}

@Composable
private fun Browse(
    ui: PhoneUi, services: AppServices, channels: List<ChannelChip>, account: PhoneAccount?, m: PageMetrics, pm: PhoneMetrics, actions: CardActions, callbacks: PhoneCallbacks,
    unread: Int, shortsActive: Boolean, onShorts: Boolean, select: (Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val language = appLanguage()
    val sections = remember(services.sections, language) { services.sections.sections() }
    val store = remember(services.sections, ui.reload) { SectionStore(services.sections, scope) }
    val shortsOn = remember(ui.shortsHidden) { Remote.isEnabled("shorts") && !ui.shortsHidden }
    val onShort: (VideoCard, List<VideoCard>) -> Unit = { card, list -> if (shortsOn && !ui.childMode) { ui.seed = ShortsSeed(card, list); select(1) } else actions.open(card) }
    val bell: (() -> Unit)? = if (ui.signedIn || !ui.childMode) ({ ui.bell = true }) else null
    val search: (() -> Unit)? = if (ui.childMode) null else ({ ui.searchEntry = SearchEntry(); ui.search = true })
    val signIn: (() -> Unit)? = if (ui.childMode) null else ({ ui.signIn = true })
    val shorts = !ui.shortsHidden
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
    FollowOwnChanges(store, ui.signedIn)
    val favorites = if (ui.childMode) emptyList() else rememberFavorites(services)
    val focused = LocalWindowInfo.current.isWindowFocused
    val shownFilter = remember(store) { arrayOf(services.contentFilter()) }
    LaunchedEffect(focused, store, services.blockedChanges()) {
        val filter = services.contentFilter()
        if (!focused || filter == shownFilter[0]) return@LaunchedEffect
        val before = shownFilter[0]
        shownFilter[0] = filter
        store.dropHidden()
        if (filter?.onlyBlocksMore(before) != true) store.markStale(keepOlder = false)
    }
    AnimatedContent(
        ui.tab, Modifier.fillMaxSize(),
        transitionSpec = { (fadeIn(tween(180)) + slideInVertically(tween(420, easing = Ease)) { it / 50 }) togetherWith fadeOut(tween(120)) },
        label = "tab",
    ) { tab ->
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                0 -> StartPage(store, sections, pm, unread, actions, onShort, bell, search, shorts, ui.tops[0], favorites)
                1 -> PhoneShortsPage(
                    store, sections, ui.seed, ui.shortId, ui.seenShorts, ui.player, shortsActive && ui.ask == null && !ui.settings && !ui.support, onShorts, ui.signedIn, pm,
                    onPlay = { card -> ui.fromShorts = true; ui.shortId = card.videoId; callbacks.actions.open(card) }, onAsk = { ui.ask = it }, onShare = callbacks.share, onSearch = search,
                )
                2 -> SubsPage(channels, store, sections, ui.signedIn, pm, unread, actions, onShort, callbacks.channel, bell, search, signIn, shorts, ui.tops[2])
                else -> YouPage(account, store, sections, ui.signedIn, pm, actions, search, { ui.settings = true }, { ui.support = true }, signIn, ui.tops[3], !ui.childMode, favorites) { ui.history = true }
            }
        }
    }
    SlideIn(ui.history) {
        HistoryPage(store, sections.first { it.id == SectionIds.HISTORY }, pm, actions, onClear = if (ui.childMode) null else ({ ui.clearing = true })) { ui.history = false }
    }
}

private fun visibleTabs(childMode: Boolean, shortsHidden: Boolean): List<Int> =
    Tabs.indices.filter { (!childMode || it >= 2) && (it != 1 || !shortsHidden && Remote.isEnabled("shorts")) }

@Composable
private fun BottomNav(ui: PhoneUi, height: Dp, foot: Dp, account: PhoneAccount?, dot: Boolean, shortsMode: Boolean, away: () -> Float, select: (Int) -> Unit) {
    val shown = remember(ui.childMode, ui.shortsHidden) { visibleTabs(ui.childMode, ui.shortsHidden) }
    LaunchedEffect(shown) { if (ui.tab == 1 && 1 !in shown) select(shown.first()) else if (ui.tab !in shown) ui.tab = shown.first() }
    val steady = LocalDensity.current.run { Density(density, fontScale.coerceAtMost(1.15f)) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .graphicsLayer {
                    val expanded = if (ui.player != null && !shortsMode) (1f - ui.dock.value).coerceIn(0f, 1f) else 0f
                    translationY = (size.height + 6.dp.toPx()) * maxOf(expanded, away())
                }
                .background(Ink)
                .drawBehind { drawRect(Color.White.copy(alpha = .09f), size = Size(size.width, 1.dp.toPx())) }
                .padding(bottom = foot)
        ) {
            Row(Modifier.fillMaxSize()) {
                shown.forEach { index ->
                    val item = Tabs[index]
                    val on = index == ui.tab
                    val pop = remember { Animatable(1f) }
                    LaunchedEffect(on) { if (on) { pop.snapTo(.7f); pop.animateTo(1f, spring(.45f, 420f)) } }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().press(.82f) { select(index) }.semantics { selected = on },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Box(Modifier.size(26.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
                            if (index == 3 && account != null) Box(Modifier.size(24.dp).then(if (on) Modifier.border(2.dp, Color.White, CircleShape) else Modifier).padding(if (on) 2.dp else 0.dp)) { Avatar(account.photoUrl, account.name, if (on) 20.dp else 24.dp) }
                            else Glyph(if (on) item.active else item.icon, 26.dp)
                            if (index == 2 && dot) Box(Modifier.align(Alignment.TopEnd).offset(3.dp, (-2).dp).size(9.dp).background(AppColors.Accent, CircleShape))
                        }
                        CompositionLocalProvider(LocalDensity provides steady) { Txt(stringResource(item.label), 10.5f, Modifier.padding(top = 3.dp), weight = if (on) 700 else 500) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Rail(ui: PhoneUi, top: Dp, foot: Dp, select: (Int) -> Unit, onSettings: () -> Unit) {
    val shown = remember(ui.childMode, ui.shortsHidden) { visibleTabs(ui.childMode, ui.shortsHidden) }
    LaunchedEffect(shown) { if (ui.tab == 1 && 1 !in shown) select(shown.first()) else if (ui.tab !in shown) ui.tab = shown.first() }
    val steady = LocalDensity.current.run { Density(density, fontScale.coerceAtMost(1.15f)) }
    val y = animateFloatAsState(shown.indexOf(ui.tab).coerceAtLeast(0).toFloat(), spring(.68f, 260f), label = "railY")
    Column(
        Modifier
            .width(88.dp)
            .fillMaxHeight()
            .background(Color(0xFF0B0B0C))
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
                Column(Modifier.size(88.dp, 72.dp).press(.92f) { select(index) }.semantics { selected = on }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Glyph(if (on) item.active else item.icon, 24.dp, tint)
                    CompositionLocalProvider(LocalDensity provides steady) { Txt(stringResource(item.label), 11f, Modifier.padding(top = 5.dp), weight = if (on) 800 else 600, color = tint) }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.padding(bottom = 18.dp)) { RoundButton(PhoneIcons.sliders, stringResource(R.string.toob_tab_settings), 46.dp, 20.dp, fill = Color.White.copy(alpha = .08f), onClick = onSettings) }
    }
}

@Composable
private fun VideoSurface(ui: PhoneUi, video: View, fullRect: Rect, miniRect: Rect, full: Boolean, wide: Boolean, bars: PaddingValues, callbacks: PhoneCallbacks, extras: PlayerExtras, sink: () -> Float, plain: Boolean = false, modifier: Modifier = Modifier) {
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
                translationY = lerp(fullRect.top, miniRect.top + (miniRect.height - shrunk) / 2f, t) + sink().dp.toPx() * t + (p - 1f).coerceAtLeast(0f) * DockTravel.toPx()
                alpha = if (player == null || ui.leaving) 0f else if (plain) 1f else (1f - (p - 1f) * 5f).coerceIn(0f, 1f)
                shape = RoundedCornerShape((if (full) 0.dp else if (wide) 14.dp * t else 18.dp * (4f * t * (1f - t))) / s)
                clip = !full && t > .001f
            }
            .background(Color.Black)
    ) {
        AndroidView({ (video.parent as? ViewGroup)?.removeView(video); video }, Modifier.fillMaxSize())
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
private fun MiniBar(ui: PhoneUi, player: ToobPlayerUi, x: Dp, y: Dp, width: Dp, wide: Boolean, sink: () -> Float, callbacks: PhoneCallbacks) {
    val shown by remember(ui) { derivedStateOf { ui.dock.value > .5f } }
    if (!shown) return
    val state = player.state
    Box(
        Modifier
            .offset(x, y)
            .size(width, 64.dp)
            .graphicsLayer {
                val p = ui.dock.value
                alpha = ((p - .72f) * 4f).coerceIn(0f, 1f) * (1f - (p - 1f) * 5f).coerceIn(0f, 1f)
                translationY = sink().dp.toPx() + (p - 1f).coerceAtLeast(0f) * DockTravel.toPx()
                shape = RoundedCornerShape(if (wide) 16.dp else 0.dp)
                clip = true
            }
            .background(Color(0xFF212121))
            .press(if (wide) .98f else 1f) { ui.expand() }
    ) {
        Row(Modifier.fillMaxSize().padding(start = 124.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(state.title, 13.5f, weight = 700)
                if (state.channel.isNotBlank()) Txt(state.channel, 12f, Modifier.padding(top = 3.dp), color = Dim)
            }
            Box(Modifier.press(.85f) { player.togglePlay() }.size(44.dp), contentAlignment = Alignment.Center) {
                Glyph(if (state.playing) PhoneIcons.pause else PhoneIcons.play, 23.dp, label = stringResource(if (state.playing) R.string.toob_btn_pause else R.string.toob_btn_play))
            }
            Box(Modifier.press(.85f, onClick = callbacks.close).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.close, 21.dp, label = stringResource(R.string.toob_support_close)) }
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).drawBehind {
            drawRect(Color.White.copy(alpha = .18f))
            if (state.durationMs > 0) drawRect(AppColors.Accent, size = Size(size.width * (state.positionMs / state.durationMs.toFloat()).coerceIn(0f, 1f), size.height))
        })
    }
}
