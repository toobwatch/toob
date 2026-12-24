package watch.toob.tv.redesign.phone

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import watch.toob.common.app.models.local.LocalChanges
import watch.toob.common.app.models.local.LocalHistory
import watch.toob.common.app.models.local.LocalNotices
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.tv.R
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.Load
import watch.toob.tv.redesign.ui.OwnIcons
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.SectionStore
import watch.toob.tv.redesign.ui.loadErrorText
import watch.toob.tv.redesign.ui.noticeIcon
import watch.toob.tv.redesign.ui.staggerIn

private val Quiet = Color(0xFF8F8F94)
private val Jump = CubicBezierEasing(.3f, 1.5f, .5f, 1f)
private const val NEW_MS = 550
private const val TOAST_MS = 2_400L
private const val DAY_MS = 24 * 60 * 60_000L

@Composable
internal fun rememberOwnChannels(services: AppServices, signedIn: Boolean): List<ChannelChip> {
    if (signedIn) return emptyList()
    val changes by LocalChanges.subscriptions.collectAsState()
    LaunchedEffect(services, changes) { services.own?.complete(withChannels = true) }
    return remember(services, changes, services.blockedChanges()) {
        services.own?.channels().orEmpty().map { ChannelChip(it.videoId, it.title, it.thumbnailUrl, LocalSubscriptions.hasNew(it.videoId)) }
    }
}

@Composable
internal fun StaysHere(text: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Glyph(OwnIcons.lock, 14.dp, Quiet)
        Txt(stringResource(text), 12f, Modifier.weight(1f, fill = false), color = Quiet, weight = 600, lines = 2, line = 1.35f)
    }
}

@Composable
internal fun EmptySubs(modifier: Modifier, onSearch: (() -> Unit)?, onSignIn: (() -> Unit)?) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(72.dp).background(Soft, CircleShape).staggerIn(0), contentAlignment = Alignment.Center) { Glyph(NavIcons.subs, 32.dp) }
        Txt(stringResource(R.string.toob_own_subs_empty), 24f, Modifier.padding(top = 18.dp).staggerIn(60), weight = 800, spacing = -.03f, lines = 2, line = 1.15f, align = TextAlign.Center)
        if (onSearch != null) Txt(stringResource(R.string.toob_own_subs_empty_phone), 14.5f, Modifier.padding(top = 8.dp).staggerIn(120), color = Dim, lines = 5, line = 1.45f, align = TextAlign.Center)
        if (onSearch != null) Row(
            Modifier.padding(top = 22.dp).staggerIn(180).fillMaxWidth().press(.97f, onClick = onSearch).heightIn(min = 50.dp).background(Color.White, CircleShape).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        ) {
            Glyph(PhoneIcons.search, 18.dp, Ink)
            Txt(stringResource(R.string.toob_own_find_channels), 16f, weight = 700, color = Ink)
        }
        if (onSignIn != null) Box(Modifier.padding(top = 6.dp).staggerIn(220).press(.97f, onClick = onSignIn).heightIn(min = 50.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
            Txt(stringResource(R.string.toob_own_sign_in_instead), 15f, weight = 600, color = Dim)
        }
        StaysHere(R.string.toob_own_stays_phone, Modifier.padding(top = 14.dp).staggerIn(260))
    }
}

@Composable
internal fun SubscribeButton(card: VideoCard) {
    val changes by LocalChanges.subscriptions.collectAsState()
    val on = remember(card.videoId, changes) { LocalSubscriptions.contains(card.videoId) }
    val context = androidx.compose.ui.platform.LocalContext.current
    Box(
        Modifier.press(.94f) { LocalSubscriptions.toggle(context, card.videoId, card.title, card.thumbnailUrl) }.heightIn(min = 36.dp).background(if (on) Chip else Color.White, CircleShape).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(stringResource(if (on) R.string.toob_subscribed else R.string.toob_subscribe), 13.5f, weight = 700, color = if (on) Color.White else Ink) }
}

@Composable
internal fun FavoritesRow(items: List<VideoCard>, hint: Boolean, actions: CardActions, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val known = remember { items.mapTo(HashSet()) { it.key } }
    val fresh = remember(items) { items.filter { it.key !in known }.mapTo(HashSet()) { it.key } }
    LaunchedEffect(items) {
        val at = items.indexOfLast { it.key in fresh }
        known.clear()
        items.mapTo(known) { it.key }
        if (at >= 0) list.animateScrollToItem(at)
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Txt(stringResource(R.string.toob_favorites), 18f, weight = 800, spacing = -.02f)
            if (hint) Txt(stringResource(R.string.toob_fav_hold_phone), 12f, Modifier.weight(1f), color = Quiet, weight = 500, align = TextAlign.End)
        }
        LazyRow(Modifier.padding(top = 10.dp), list, contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(items, key = { _, c -> c.key }) { i, card -> FavoriteItem(card, i, card.key in fresh, actions) }
        }
    }
}

@Composable
private fun FavoriteItem(card: VideoCard, index: Int, fresh: Boolean, actions: CardActions) {
    val jump = remember { Animatable(if (fresh) .4f else 1f) }
    LaunchedEffect(Unit) { if (jump.value < 1f) jump.animateTo(1f, tween(NEW_MS, easing = Jump)) }
    val round = card.kind == CardKind.CHANNEL
    val enter = if (fresh) Modifier.graphicsLayer { scaleX = jump.value; scaleY = jump.value; alpha = ((jump.value - .4f) * 3f).coerceIn(0f, 1f) } else Modifier.rise(index, 6)
    Column(
        Modifier.width(if (round) 68.dp else 114.dp).then(enter).press(.92f, onLong = { actions.menu(card) }) { actions.open(card) },
        horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        if (round) Box(Modifier.size(68.dp).border(2.5.dp, Color(0xFF3A3A3A), CircleShape), contentAlignment = Alignment.Center) { Avatar(card.thumbnailUrl, card.title, 58.dp) }
        else {
            Box(Modifier.padding(horizontal = 7.dp).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = .2f), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
            Box(Modifier.size(114.dp, 64.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF212121))) {
                RemoteImage(remember(card.thumbnailUrl) { listOf(card.thumbnailUrl) }, null, Modifier.fillMaxSize(), decodeWidth = 360, decodeHeight = 203)
                val count = card.duration
                if (count != null) Row(
                    Modifier.align(Alignment.BottomEnd).padding(5.dp).background(Color(0xCC050505), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Glyph(OwnIcons.list, 11.dp)
                    Txt(count, 11f, weight = 700)
                }
            }
        }
        Txt(card.title, 11.5f, Modifier.padding(top = 6.dp), color = Dim, weight = 500, align = if (round) TextAlign.Center else TextAlign.Left)
    }
}

@Composable
internal fun OutHead(onSignIn: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(56.dp).background(Soft, CircleShape), contentAlignment = Alignment.Center) { Glyph(NavIcons.user, 26.dp, Dim) }
        Column(Modifier.weight(1f)) {
            Txt(stringResource(R.string.toob_own_no_account), 21f, weight = 800, spacing = -.03f, lines = 2, line = 1.15f)
            Txt(stringResource(R.string.toob_own_all_stays), 12.5f, Modifier.padding(top = 3.dp), color = Dim, lines = 2, line = 1.35f)
        }
        if (onSignIn != null) Box(Modifier.press(.94f, onClick = onSignIn).heightIn(min = 36.dp).background(Color.White, CircleShape).padding(horizontal = 15.dp), contentAlignment = Alignment.Center) {
            Txt(stringResource(R.string.toob_signin_button), 14f, weight = 700, color = Ink)
        }
    }
}

@Composable
internal fun OwnHint(modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = 12.dp).fillMaxWidth().background(Color.White.copy(alpha = .05f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Glyph(OwnIcons.lock, 18.dp, Dim)
        Txt(stringResource(R.string.toob_own_hint_phone), 12.5f, Modifier.weight(1f), color = Dim, weight = 600, lines = 5, line = 1.4f)
    }
}

@Composable
internal fun NoHistory(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).background(Soft, CircleShape), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.clock, 30.dp) }
        Txt(stringResource(R.string.toob_own_history_empty), 21f, Modifier.padding(top = 18.dp), weight = 800, spacing = -.03f, lines = 2, line = 1.15f, align = TextAlign.Center)
        Txt(stringResource(R.string.toob_own_history_empty_text), 14.5f, Modifier.padding(top = 8.dp), color = Dim, lines = 4, line = 1.45f, align = TextAlign.Center)
    }
}

private class HistoryLine(val key: String, val heading: Int?, val card: VideoCard?)

private fun historyLines(cards: List<VideoCard>): List<HistoryLine> {
    val viewed = LocalHistory.read().associate { it.videoId to it.viewedAt }
    val out = ArrayList<HistoryLine>()
    var last = 0
    cards.distinctBy { it.videoId }.forEach { card ->
        val at = viewed[card.videoId] ?: 0L
        val heading = when {
            DateUtils.isToday(at) -> R.string.toob_today
            DateUtils.isToday(at + DAY_MS) -> R.string.toob_yesterday
            else -> R.string.toob_earlier
        }
        if (heading != last) out += HistoryLine("h-$heading", heading, null)
        last = heading
        out += HistoryLine(card.videoId, null, card)
    }
    return out.distinctBy { it.key }
}

@Composable
internal fun HistoryPage(store: SectionStore, section: Section, m: PhoneMetrics, actions: CardActions, onClear: (() -> Unit)?, onBack: () -> Unit) {
    LaunchedEffect(section.id, store, store.staleness) { store.ensure(section) }
    val load = store.states[section.id] ?: Load.Loading
    val changes by LocalChanges.history.collectAsState()
    val lines = remember(load, changes) { historyLines((load as? Load.Content)?.rows.orEmpty().flatMap { it.items }) }
    Column(Modifier.fillMaxSize().background(Ink).padding(top = m.top)) {
        Row(Modifier.fillMaxWidth().height(m.header).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.press(.86f, onClick = onBack).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
            Txt(section.title, 20f, Modifier.padding(start = 6.dp).weight(1f), weight = 800, spacing = -.03f)
            if (onClear != null && lines.isNotEmpty()) Box(Modifier.press(.86f, onClick = onClear).size(44.dp), contentAlignment = Alignment.Center) { Glyph(OwnIcons.trash, 23.dp, label = stringResource(R.string.toob_own_delete_all)) }
        }
        when {
            load is Load.Loading -> LoadingFeed(columns = m.columns)
            load is Load.Failed -> Box(Modifier.fillMaxSize().padding(bottom = m.bottom), contentAlignment = Alignment.Center) { Notice(stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry)) { store.reload(section) } }
            lines.isEmpty() -> Box(Modifier.fillMaxSize().padding(bottom = m.bottom + 40.dp), contentAlignment = Alignment.Center) { NoHistory() }
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = m.bottom + 16.dp)) {
                item(key = "here") { StaysHere(R.string.toob_own_only_phone, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)) }
                itemsIndexed(lines, key = { _, line -> line.key }, contentType = { _, line -> if (line.card == null) 1 else 0 }) { i, line ->
                    if (line.card != null) HistoryItem(line.card, i, actions)
                    else if (line.heading != null) Txt(stringResource(line.heading), 14f, Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp), weight = 800)
                }
            }
        }
    }
}

@Composable
private fun HistoryItem(card: VideoCard, index: Int, actions: CardActions) {
    Row(Modifier.fillMaxWidth().rise(index, 8).press(.985f, onLong = { actions.menu(card) }) { actions.open(card) }.padding(start = 12.dp, bottom = 16.dp)) {
        Thumb(card, Modifier.size(160.dp, 90.dp), 10.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Txt(titleOf(card), 13.5f, weight = 600, lines = 3, line = 1.33f)
            if (card.channel.isNotBlank()) Txt(card.channel, 11.5f, Modifier.padding(top = 4.dp), color = Dim)
        }
        Box(Modifier.press(.85f) { actions.menu(card) }.size(44.dp), contentAlignment = Alignment.TopCenter) {
            Glyph(LookIcons.vertical, 18.dp, label = stringResource(R.string.toob_btn_more), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
internal fun ClearHistorySheet(open: Boolean, wide: Boolean, foot: Dp, onClear: () -> Unit, onClose: () -> Unit) {
    Sheet(open, wide, foot, tall = false, onClose = onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).background(AppColors.Accent.copy(alpha = .18f), CircleShape), contentAlignment = Alignment.Center) { Glyph(OwnIcons.trash, 30.dp, Color(0xFFFF5A5F)) }
            Txt(stringResource(R.string.toob_history_clear_question), 23f, Modifier.padding(top = 18.dp), weight = 800, lines = 2, line = 1.2f, spacing = -.03f, align = TextAlign.Center)
            Txt(stringResource(R.string.toob_own_clear_text), 14.5f, Modifier.padding(top = 9.dp), color = Dim, lines = 6, line = 1.45f, align = TextAlign.Center)
            Box(Modifier.padding(top = 22.dp).fillMaxWidth().press(.97f, onClick = onClear).heightIn(min = 50.dp).background(AppColors.Accent, CircleShape), contentAlignment = Alignment.Center) { Txt(stringResource(R.string.toob_own_delete_all), 16f, weight = 700) }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().press(.97f, onClick = onClose).heightIn(min = 50.dp), contentAlignment = Alignment.Center) { Txt(stringResource(R.string.toob_cancel), 16f, weight = 700) }
        }
    }
}

@Composable
internal fun OwnToast(top: Dp) {
    var notice by remember { mutableStateOf<LocalNotices.Notice?>(null) }
    var last by remember { mutableStateOf<LocalNotices.Notice?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            LocalNotices.notices.collect { last = it; notice = it }
        }
    }
    LaunchedEffect(notice) { if (notice != null) { delay(TOAST_MS); notice = null } }
    Box(Modifier.fillMaxSize().padding(top = top), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(notice != null, enter = slideInVertically(tween(450, easing = Ease)) { -it } + fadeIn(tween(250)), exit = slideOutVertically(tween(260, easing = Ease)) { -it / 2 } + fadeOut(tween(220))) {
            val shown = last
            if (shown != null) Row(
                Modifier.padding(horizontal = 20.dp, vertical = 14.dp).drawBehind { oval(AppColors.Accent, .28f, center, size.width * .6f, size.height) }
                    .background(Color(0xFF17141B), CircleShape).border(1.dp, Color(0x99FF5A60), CircleShape).padding(horizontal = 16.dp, vertical = 11.dp).semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Glyph(noticeIcon(shown.kind), 16.dp)
                Txt(shown.text, 13.5f, Modifier.weight(1f, fill = false), weight = 700, lines = 2, line = 1.3f)
            }
        }
    }
}
