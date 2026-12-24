package watch.toob.tv.redesign.phone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import watch.toob.common.app.presenters.PlaybackPresenter
import watch.toob.tv.R
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.player.PlayerUiState
import watch.toob.tv.redesign.player.ToobPlayerUi
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.Load
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.SectionStore
import watch.toob.tv.redesign.ui.loadErrorText
import watch.toob.tv.redesign.ui.rememberPulseState

internal class ShortsSeed(val first: VideoCard, val others: List<VideoCard>) {
    var used = false
}

private class ShortsList(val items: List<VideoCard>, val unseen: Int)

private fun shortsList(all: List<VideoCard>, lead: String?, seen: Set<String>): ShortsList {
    val cards = all.distinctBy { it.videoId }
    val (first, rest) = cards.partition { it.videoId == lead }
    val (old, fresh) = rest.partition { it.videoId in seen }
    return ShortsList(first + fresh + old, first.size + fresh.size)
}

@Composable
internal fun PhoneShortsPage(
    store: SectionStore, sections: List<Section>, seed: ShortsSeed?, last: String?, seen: MutableSet<String>, player: ToobPlayerUi?, active: Boolean, shown: Boolean, signedIn: Boolean, m: PhoneMetrics,
    onPlay: (VideoCard) -> Unit, onAsk: (Ask) -> Unit, onShare: () -> Unit, onSearch: (() -> Unit)?,
) {
    val context = LocalContext.current
    val section = sections.firstOrNull { it.id == SectionIds.SHORTS }
    LaunchedEffect(section, store, store.staleness) { if (section != null && store.states[section.id] !is Load.Content) store.ensure(section) }
    val load = section?.let { store.states[it.id] }
    val feed = remember(load) { (load as? Load.Content)?.rows?.flatMap { it.items }.orEmpty() }
    val lead = remember(seed) { if (seed != null && !seed.used) seed.first.videoId else last }
    val before = remember(seed) { seen.toSet() }
    val list = remember(seed, feed) { shortsList(seed?.let { listOf(it.first) + it.others }.orEmpty() + feed, lead, before) }
    val items = list.items
    val pager = rememberPagerState { items.size }
    LaunchedEffect(seed) {
        seed?.used = true
        if (seed != null && items.isNotEmpty()) pager.scrollToPage(0)
    }
    LaunchedEffect(pager, list.unseen, feed.size) {
        snapshotFlow { pager.currentPage }.collect { page ->
            if (page >= list.unseen - 3 && section != null) (load as? Load.Content)?.rows?.lastOrNull()?.let { store.loadMore(section.id, it.key) }
        }
    }
    val current = items.getOrNull(pager.currentPage)
    val settled = items.getOrNull(pager.settledPage)
    LaunchedEffect(settled?.videoId, active) {
        if (active && settled != null) {
            delay(120)
            seen += settled.videoId
            if (player != null && player.state.videoId == settled.videoId) {
                if (!player.state.playing) player.togglePlay()
            } else onPlay(settled)
        } else if (shown && settled != null && player != null && player.state.playing && player.state.videoId == settled.videoId) player.pause()
    }
    val state = player?.state
    val started = remember { arrayOfNulls<String>(1) }
    LaunchedEffect(active, settled?.videoId, state?.videoId) {
        val playing = state?.videoId
        if (!active || settled == null || playing == null) return@LaunchedEffect
        if (playing == settled.videoId) {
            started[0] = playing
            PlaybackPresenter.instance(context).video?.let { if (it.videoId == playing) it.isShorts = true }
        } else if (started[0] == settled.videoId) {
            started[0] = null
            if (pager.settledPage + 1 < items.size) pager.animateScrollToPage(pager.settledPage + 1) else onPlay(settled)
        }
    }
    val showing = state != null && current != null && !state.startLoading && state.videoId == current.videoId
    var fast by remember { mutableStateOf(false) }
    LaunchedEffect(fast) { player?.holdSpeed(fast) }
    DisposableEffect(player, active) {
        if (active) player?.fillFrame(true)
        onDispose { if (active) player?.fillFrame(false) }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            load is Load.Failed && items.isEmpty() -> Box(Modifier.fillMaxSize().background(Color.Black).padding(bottom = m.bottom), contentAlignment = Alignment.Center) {
                Notice(stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry)) { section?.let(store::reload) }
            }
            section != null && load is Load.Content && items.isEmpty() -> Box(Modifier.fillMaxSize().background(Color.Black).padding(bottom = m.bottom), contentAlignment = Alignment.Center) {
                Notice(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_empty_section, section.title), stringResource(R.string.toob_retry)) { store.reload(section) }
            }
            items.isEmpty() -> Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                val pulse = rememberPulseState(700)
                Box(Modifier.size(12.dp).graphicsLayer { alpha = .3f + .7f * pulse.value }.background(AppColors.Accent, CircleShape))
            }
            else -> VerticalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { items.getOrNull(it)?.key ?: it }) { page ->
                val card = items[page]
                val here = page == pager.currentPage
                val cover = animateFloatAsState(if (here && showing) 0f else 1f, tween(260), label = "cover")
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val d = ((pager.currentPage - page) + pager.currentPageOffsetFraction).let { if (it < 0) -it else it }.coerceIn(0f, 1f)
                    val s = 1f - .07f * d
                    scaleX = s
                    scaleY = s
                }) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = cover.value }.background(Color.Black)) {
                        RemoteImage(listOf("https://i.ytimg.com/vi/${card.videoId}/oardefault.jpg", card.thumbnailUrl), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, placeholder = Color(0xFF101010), decodeWidth = 720, decodeHeight = 1280)
                    }
                    ShortTouch(here && player != null && showing, state?.playing == true, { player?.togglePlay() }, {
                        if (!signedIn) onAsk(Ask.LIKE) else if (state?.liked != true) player?.pressMeta(1)
                    }) { fast = it }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0xA6000000), .1f to Color(0x8C000000), .2f to Color.Transparent, .58f to Color.Transparent, .82f to Color(0x8C000000), 1f to Color(0xBF000000))))
                    ShortOverlay(card, if (here && showing) state else null, signedIn, m, player, onAsk, onShare)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = m.top).height(52.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(NavIcons.shortsOn, 26.dp)
            Txt(stringResource(R.string.toob_tab_shorts), 19f, Modifier.weight(1f), weight = 800, spacing = -.03f)
            if (onSearch != null) Box(Modifier.press(.86f, onClick = onSearch).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.search, 24.dp, label = stringResource(R.string.toob_tab_search)) }
        }
        if (state != null && showing && state.durationMs > 0) ShortScrub({ if (state.durationMs > 0) state.positionMs / state.durationMs.toFloat() else 0f }, Modifier.align(Alignment.BottomStart).padding(bottom = m.bottom)) { f ->
            player.scrubTo(f)
            player.finishScrub()
        }
        AnimatedVisibility(fast, Modifier.align(Alignment.TopCenter).padding(top = m.top + 60.dp), enter = fadeIn() + scaleIn(spring(.6f, 400f), .7f), exit = fadeOut()) {
            Row(Modifier.background(Color(0x99000000), CircleShape).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(PhoneIcons.forward10, 16.dp)
                Txt(stringResource(R.string.toob_speed_2x), 13.5f, weight = 700)
            }
        }
    }
}

@Composable
private fun ShortTouch(enabled: Boolean, playing: Boolean, onToggle: () -> Unit, onLike: () -> Unit, onFast: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val burst = remember { Animatable(0f) }
    val held = remember { booleanArrayOf(false) }
    val label = stringResource(if (playing) R.string.toob_btn_pause else R.string.toob_btn_play)
    Box(
        Modifier.fillMaxSize().then(if (enabled) Modifier.semantics { contentDescription = label; role = Role.Button; onClick { onToggle(); true } } else Modifier).pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onTap = { if (!held[0]) onToggle() },
                onDoubleTap = { onLike(); scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(900)) } },
                onPress = {
                    held[0] = false
                    val speedUp: Job = scope.launch { delay(380); held[0] = true; onFast(true) }
                    tryAwaitRelease()
                    speedUp.cancel()
                    onFast(false)
                },
            )
        }
    ) {
        val b = burst.value
        if (b > 0f && b < 1f) {
            val pop = if (b < .25f) b / .25f * 1.15f else if (b < .4f) 1.15f - (b - .25f) / .15f * .15f else 1f
            Glyph(PhoneIcons.like, 92.dp, Color.White, Modifier.align(Alignment.Center).graphicsLayer { scaleX = pop; scaleY = pop; alpha = if (b > .7f) (1f - b) / .3f else 1f })
            repeat(7) { k ->
                Glyph(PhoneIcons.like, 22.dp, AppColors.Accent, Modifier.align(Alignment.Center).graphicsLayer {
                    translationX = ((k - 3) * 22f).dp.toPx() * b
                    translationY = -(70 + k * 5).dp.toPx() * b
                    alpha = (1f - b).coerceIn(0f, 1f)
                })
            }
        }
    }
}

@Composable
private fun ShortOverlay(card: VideoCard, state: PlayerUiState?, signedIn: Boolean, m: PhoneMetrics, player: ToobPlayerUi?, onAsk: (Ask) -> Unit, onShare: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(bottom = m.bottom + 18.dp)) {
        Column(Modifier.align(Alignment.BottomEnd).padding(end = 8.dp).width(72.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SideButton(PhoneIcons.like, state?.likeCount?.takeIf { it.any(Char::isDigit) } ?: stringResource(R.string.toob_like), signedIn && state?.liked == true, stringResource(R.string.toob_like)) { if (!signedIn) onAsk(Ask.LIKE) else if (state != null) player?.pressMeta(1) }
            SideButton(PhoneIcons.dislike, stringResource(R.string.toob_dislike), signedIn && state?.disliked == true) { if (!signedIn) onAsk(Ask.DISLIKE) else if (state != null) player?.pressMeta(2) }
            if (state == null || state.hasComments) SideButton(PhoneIcons.comment, stringResource(R.string.toob_comments_pill), false) { if (state != null) player?.pressMeta(3) }
            SideButton(LookIcons.share, stringResource(R.string.toob_more_share), false) { if (state != null) onShare() }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 90.dp)) {
            val channel = state?.channel?.ifBlank { null } ?: card.channel
            if (channel.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f, fill = false).press(.95f) { if (state != null) player?.openChannel() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(state?.channelIconUrl ?: LocalFace.current(card), channel, 34.dp)
                    Txt(channel, 15f, weight = 700, shadow = true)
                }
                if (state != null && !state.childMode) {
                    val on = state.subscribed
                    Box(
                        Modifier.press(.92f) { player?.pressMeta(0) }.heightIn(min = 36.dp)
                            .background(if (on) Color.White.copy(alpha = .22f) else Color.White, CircleShape).padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt(stringResource(if (on) R.string.toob_subscribed else R.string.toob_subscribe), 14f, weight = 700, color = if (on) Color.White else Ink) }
                }
            }
            val title = state?.title?.ifBlank { null } ?: card.title
            if (title.isNotBlank()) Txt(title, 14.5f, Modifier.padding(top = 10.dp), weight = 500, lines = 2, line = 1.35f, shadow = true)
        }
    }
}

@Composable
private fun SideButton(icon: ImageVector, label: String, on: Boolean, spoken: String = label, onClick: () -> Unit) {
    val s = remember { Animatable(1f) }
    LaunchedEffect(on) { if (on) { s.snapTo(.3f); s.animateTo(1f, spring(.45f, 420f)) } }
    Column(Modifier.press(.88f, onClick = onClick).semantics { selected = on }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).background(if (on) Color.White else Color(0x99282828), CircleShape), contentAlignment = Alignment.Center) {
            Glyph(icon, 26.dp, if (on) Ink else Color.White, Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value }, label = spoken.takeIf { it != label })
        }
        Txt(label, 11.5f, Modifier.padding(top = 5.dp).fillMaxWidth(), weight = 600, lines = 2, line = 1.15f, align = TextAlign.Center, shadow = true)
    }
}

@Composable
private fun ShortScrub(value: () -> Float, modifier: Modifier, onSeek: (Float) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    Box(
        modifier.fillMaxWidth().height(26.dp).slider(stringResource(R.string.toob_player_position), value, onSeek).pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { dragging = (it.x / size.width).coerceIn(0f, 1f) },
                onDragEnd = { dragging?.let(onSeek); dragging = null },
                onDragCancel = { dragging = null },
            ) { change, _ -> dragging = (change.position.x / size.width).coerceIn(0f, 1f) }
        },
        contentAlignment = Alignment.BottomStart,
    ) {
        Box(Modifier.fillMaxWidth().height(if (dragging != null) 6.dp else 3.dp).drawBehind {
            drawRect(Color.White.copy(alpha = .3f))
            drawRect(Color.White, size = Size(size.width * (dragging ?: value()).coerceIn(0f, 1f), size.height))
        })
    }
}
