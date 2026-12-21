package watch.toob.tv.redesign.phone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import watch.toob.common.app.models.playback.manager.PlayerConstants
import watch.toob.common.prefs.PlayerData
import watch.toob.tv.R
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.SectionIds
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.player.ToobPlayerUi
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.Load
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.SectionStore
import watch.toob.tv.redesign.ui.rememberPulseState

internal class ShortsSeed(val first: VideoCard, val others: List<VideoCard>)

@Composable
internal fun PhoneShortsPage(
    store: SectionStore, sections: List<Section>, seed: ShortsSeed?, player: ToobPlayerUi?, active: Boolean, signedIn: Boolean, m: PhoneMetrics,
    onPlay: (VideoCard) -> Unit, onAsk: (Ask) -> Unit, onShare: (String) -> Unit, onSearch: () -> Unit,
) {
    val context = LocalContext.current
    val section = sections.firstOrNull { it.id == SectionIds.SHORTS }
    LaunchedEffect(section) { section?.let(store::ensure) }
    val load = section?.let { store.states[it.id] }
    val feed = (load as? Load.Content)?.rows?.flatMap { it.items }.orEmpty()
    val items = remember(seed, feed) {
        val start = seed?.let { listOf(it.first) + it.others.filter { c -> c.videoId != it.first.videoId } }.orEmpty()
        (start + feed).distinctBy { it.videoId }
    }
    val pager = rememberPagerState { items.size }
    LaunchedEffect(seed) { if (seed != null && items.isNotEmpty()) pager.scrollToPage(0) }
    LaunchedEffect(pager, items.size) {
        snapshotFlow { pager.currentPage }.collect { page ->
            if (page >= items.size - 3 && section != null) (load as? Load.Content)?.rows?.lastOrNull()?.let { store.loadMore(section.id, it.key) }
        }
    }
    DisposableEffect(active) {
        val data = PlayerData.instance(context)
        val before = data.playbackMode
        if (active) data.playbackMode = PlayerConstants.PLAYBACK_MODE_ONE
        onDispose { if (active) data.playbackMode = before }
    }
    val current = items.getOrNull(pager.currentPage)
    val settled = items.getOrNull(pager.settledPage)
    LaunchedEffect(settled?.videoId, active) {
        if (active && settled != null) {
            delay(120)
            onPlay(settled)
        }
    }
    val state = player?.state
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
                Notice(stringResource(R.string.toob_error_title), stringResource(R.string.toob_feed_failed), stringResource(R.string.toob_retry)) { section?.let(store::reload) }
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
                    ShortTouch(here && player != null && showing, { player?.togglePlay() }, {
                        if (!signedIn) onAsk(Ask.LIKE) else if (state?.liked != true) player?.pressMeta(1)
                    }) { fast = it }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66000000), .18f to Color.Transparent, .6f to Color.Transparent, 1f to Color(0xB3000000))))
                    ShortOverlay(card, if (here && showing) state else null, signedIn, m, player, onAsk, onShare)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = m.top).height(48.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(NavIcons.shortsOn, 26.dp)
            Txt(stringResource(R.string.toob_tab_shorts), 19f, Modifier.weight(1f), weight = 800, spacing = -.03f)
            Box(Modifier.press(.86f, onClick = onSearch).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.search, 24.dp, label = stringResource(R.string.toob_tab_search)) }
        }
        if (state != null && showing && state.durationMs > 0) ShortScrub(state.positionMs / state.durationMs.toFloat(), Modifier.align(Alignment.BottomStart).padding(bottom = m.bottom)) { f ->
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
private fun ShortTouch(enabled: Boolean, onToggle: () -> Unit, onLike: () -> Unit, onFast: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val burst = remember { Animatable(0f) }
    Box(
        Modifier.fillMaxSize().pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onTap = { onToggle() },
                onDoubleTap = { onLike(); scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(900)) } },
                onPress = {
                    val held: Job = scope.launch { delay(380); onFast(true) }
                    tryAwaitRelease()
                    held.cancel()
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
private fun ShortOverlay(card: VideoCard, state: watch.toob.tv.redesign.player.PlayerUiState?, signedIn: Boolean, m: PhoneMetrics, player: ToobPlayerUi?, onAsk: (Ask) -> Unit, onShare: (String) -> Unit) {
    Box(Modifier.fillMaxSize().padding(bottom = m.bottom + 20.dp)) {
        Column(Modifier.align(Alignment.BottomEnd).width(84.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            SideButton(PhoneIcons.like, state?.likeCount?.takeIf { it.any(Char::isDigit) } ?: stringResource(R.string.toob_like), state?.liked == true) { if (!signedIn) onAsk(Ask.LIKE) else player?.pressMeta(1) }
            SideButton(PhoneIcons.dislike, stringResource(R.string.toob_dislike), state?.disliked == true) { if (!signedIn) onAsk(Ask.DISLIKE) else player?.pressMeta(2) }
            SideButton(PhoneIcons.comment, "", false) { player?.pressMeta(3) }
            SideButton(PhoneIcons.share, stringResource(R.string.toob_more_share), false) { onShare("https://youtube.com/shorts/${card.videoId}") }
            val spin = rememberInfiniteTransition(label = "disc").animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "discR")
            Box(Modifier.size(42.dp).graphicsLayer { rotationZ = spin.value }.border(2.dp, Color.White, CircleShape).padding(2.dp)) { Avatar(state?.channelIconUrl, state?.channel ?: card.channel.ifBlank { "?" }, 38.dp) }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 88.dp)) {
            val channel = state?.channel?.ifBlank { null } ?: card.channel
            if (channel.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f, fill = false).press(.95f) { player?.openChannel() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(state?.channelIconUrl, channel, 34.dp)
                    Txt(channel, 15f, weight = 700, shadow = true)
                }
                if (state != null) {
                    val on = signedIn && state.subscribed
                    Box(
                        Modifier.press(.92f) { if (!signedIn) onAsk(Ask.SUBSCRIBE) else player?.pressMeta(0) }.height(32.dp)
                            .background(if (on) Color.White.copy(alpha = .22f) else Color.White, CircleShape).padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt(stringResource(if (on) R.string.toob_subscribed else R.string.toob_subscribe), 13.5f, weight = 700, color = if (on) Color.White else Ink) }
                }
            }
            val title = state?.title?.ifBlank { null } ?: card.title
            if (title.isNotBlank()) Txt(title, 14.5f, Modifier.padding(top = 10.dp), weight = 500, lines = 2, line = 1.35f, shadow = true)
        }
    }
}

@Composable
private fun SideButton(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val s = remember { Animatable(1f) }
    LaunchedEffect(on) { if (on) { s.snapTo(.3f); s.animateTo(1f, spring(.45f, 420f)) } }
    Column(Modifier.press(.88f, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).background(if (on) Color.White else Color(0x8C282828), CircleShape), contentAlignment = Alignment.Center) {
            Glyph(icon, 26.dp, if (on) Ink else Color.White, Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value })
        }
        if (label.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Txt(label, 11.5f, Modifier.wrapContentWidth(unbounded = true), weight = 600, shadow = true)
        }
    }
}

@Composable
private fun ShortScrub(value: Float, modifier: Modifier, onSeek: (Float) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    Box(
        modifier.fillMaxWidth().height(26.dp).pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { dragging = (it.x / size.width).coerceIn(0f, 1f) },
                onDragEnd = { dragging?.let(onSeek); dragging = null },
                onDragCancel = { dragging = null },
            ) { change, _ -> dragging = (change.position.x / size.width).coerceIn(0f, 1f) }
        },
        contentAlignment = Alignment.BottomStart,
    ) {
        val v = dragging ?: value
        Box(Modifier.fillMaxWidth().height(if (dragging != null) 6.dp else 3.dp).background(Color.White.copy(alpha = .3f))) {
            Box(Modifier.fillMaxWidth(v.coerceIn(0f, 1f)).height(if (dragging != null) 6.dp else 3.dp).background(Color.White))
        }
    }
}
