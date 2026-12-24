@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import watch.toob.common.app.models.local.LocalChanges
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.tv.R
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.FeedRow
import watch.toob.tv.redesign.data.Section
import watch.toob.tv.redesign.data.VideoCard

private const val VideosKey = "toob_own_videos"

private class HeldOrder {
    private var order = emptyList<String>()
    private var held = false

    fun arrange(cards: List<VideoCard>, focused: Boolean, loading: Boolean): List<VideoCard> {
        held = focused && (held || loading)
        val byId = if (held) cards.associateBy { it.videoId } else emptyMap()
        val shown = order.mapNotNull { byId[it] }
        return (shown + cards).distinctBy { it.videoId }.also { all -> order = all.map { it.videoId } }
    }
}

@Composable
internal fun OwnSubsScreen(
    section: Section,
    services: AppServices,
    store: SectionStore,
    largeHome: Boolean,
    active: Boolean,
    bar: BarControl,
    onOpen: (VideoCard) -> Unit,
    onUp: () -> Unit,
    onSearch: (() -> Unit)?,
    onSignIn: (() -> Unit)?,
    startOnFind: Boolean = false,
) {
    val own = services.own
    val changes by LocalChanges.subscriptions.collectAsState()
    val channels = remember(own, changes, services.blockedChanges()) { own?.channels().orEmpty() }
    if (channels.isEmpty()) {
        EmptySubs(active, onUp, onSearch, onSignIn)
        return
    }
    val fresh = remember(changes) { channels.filter { LocalSubscriptions.hasNew(it.videoId) }.mapTo(HashSet<String>()) { it.videoId } }
    LaunchedEffect(own, channels) { own?.complete(withChannels = true) }
    LaunchedEffect(section.id, store, store.staleness) { store.ensure(section) }
    val state = store.states[section.id] ?: Load.Loading
    if (state is Load.Failed) RecoverWhenOnline(section, store)
    var focusedRow by remember { mutableStateOf("") }
    val videoOrder = remember(store) { HeldOrder() }
    val shortsOrder = remember(store) { HeldOrder() }
    val channelsTitle = stringResource(R.string.toob_own_channels)
    val videosTitle = stringResource(R.string.toob_own_newest)
    val shortsTitle = stringResource(R.string.toob_tab_shorts)
    val findTitle = stringResource(R.string.toob_own_find_channel)
    val canFind = onSearch != null
    val shortsShown = !services.hideShorts()
    val failure = if (state is Load.Failed) loadErrorText() else null
    val waiting = when {
        failure != null -> retryCard(stringResource(R.string.toob_error_title), failure, stringResource(R.string.toob_retry))
        state is Load.Loading -> retryCard(stringResource(R.string.toob_loading), null, "")
        else -> null
    }
    val onVideos = active && focusedRow == VideosKey
    val onShorts = active && focusedRow == OwnShortsKey
    val rows = remember(channels, state, channelsTitle, videosTitle, shortsTitle, findTitle, canFind, shortsShown, onVideos, onShorts, waiting) {
        val loading = store.isLoading(section)
        val items = (state as? Load.Content)?.rows.orEmpty().flatMap { it.items }.distinctBy { it.videoId }
        val latest = HashMap<String, VideoCard>()
        items.forEach { if (!it.short && it.channel.isNotBlank() && it.channel !in latest) latest[it.channel] = it }
        val faces = channels.map { card -> latest[card.title]?.let { card.copy(backdropUrls = it.backdropUrls) } ?: card }
        val find = VideoCard(FindKey, FindKey, findTitle, "", null, null, emptyList(), null, 0f, isLive = false, browseId = FindKey, kind = CardKind.CHANNEL)
        val channelsRow = FeedRow(ChannelsKey, channelsTitle, if (canFind) faces + find else faces)
        if (waiting != null) return@remember listOf(channelsRow, FeedRow(VideosKey, videosTitle, listOf(waiting)))
        listOf(
            channelsRow,
            FeedRow(VideosKey, videosTitle, videoOrder.arrange(items.filter { !it.short }, onVideos, loading)),
            FeedRow(OwnShortsKey, shortsTitle, if (shortsShown) shortsOrder.arrange(items.filter { it.short }, onShorts, loading) else emptyList()),
        ).filter { it.items.isNotEmpty() }
    }
    val open: (VideoCard) -> Unit = { card ->
        when (card.key) {
            FindKey -> onSearch?.invoke()
            RetryKey -> if (state is Load.Failed) store.reload(section)
            else -> onOpen(card)
        }
    }
    val startAt = FindKey.takeIf { startOnFind }

    if (largeHome) LargeRows(
        rows = rows, continueSize = 0, onRow = { focusedRow = it }, active = active, bar = bar, metas = services.meta,
        onOpen = open, onUp = onUp, onRowNearEnd = {}, fresh = fresh, startAt = startAt,
    )
    else RowsScreen(rows, active, bar, hasChips = false, onOpen = open, onUp = onUp, fresh = fresh, onRow = { focusedRow = it }, startAt = startAt)
}

@Composable
private fun EmptySubs(active: Boolean, onUp: () -> Unit, onSearch: (() -> Unit)?, onSignIn: (() -> Unit)?) {
    val find = stringResource(R.string.toob_own_find_channels)
    val signIn = stringResource(R.string.toob_own_sign_in_instead)
    val title = stringResource(R.string.toob_own_subs_empty)
    val text = if (onSearch != null) stringResource(R.string.toob_own_subs_empty_tv) else null
    val buttons = listOfNotNull(onSearch, onSignIn)
    if (buttons.isEmpty()) NothingToFocus(active, onUp)
    var index by remember { mutableIntStateOf(0) }
    val at = index.coerceIn(0, maxOf(0, buttons.size - 1))
    val onFind = at == 0 && onSearch != null
    val label = if (onFind) find else if (onSignIn != null) signIn else null
    RegisterKeys(active, speak = { spokenText(title, text, label) }) { k ->
        when {
            k == Key.DirectionUp -> onUp()
            k == Key.DirectionLeft -> index = 0
            k == Key.DirectionRight -> index = maxOf(0, buttons.size - 1)
            k.isEnter() -> buttons.getOrNull(at)?.invoke()
            else -> return@RegisterKeys false
        }
        true
    }
    Column(
        Modifier.fillMaxSize().padding(top = 32.dp, start = 60.dp, end = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.staggerIn(0).size(76.dp).background(Color(0xFF1A1A1A), CircleShape), contentAlignment = Alignment.Center) {
            Icon(OwnIcons.subs, null, tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(title, color = Color.White, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.staggerIn(70))
        if (text != null) {
            Spacer(Modifier.height(9.dp))
            Text(text, color = AppColors.TextSecondary, fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, modifier = Modifier.staggerIn(140))
        }
        if (buttons.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Row(Modifier.staggerIn(210), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onSearch != null) EmptyButton(find, Icons.Filled.Search, active && onFind)
                if (onSignIn != null) EmptyButton(signIn, null, active && !onFind)
            }
        }
        Spacer(Modifier.height(if (buttons.isNotEmpty()) 28.dp else 14.dp))
        Row(Modifier.staggerIn(280), verticalAlignment = Alignment.CenterVertically) {
            Icon(OwnIcons.lock, null, tint = Color(0xFF8F8F94), modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.toob_own_subs_stay_tv), color = Color(0xFF8F8F94), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private val ButtonPop = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)

@Composable
private fun EmptyButton(label: String, icon: ImageVector?, focused: Boolean) {
    val scale = animateFloatAsState(if (focused) 1.07f else 1f, tween(350, easing = ButtonPop), label = "emptyScale")
    val back by animateColorAsState(if (focused) Color.White else if (icon != null) Color(0x2EFFFFFF) else Color.Transparent, tween(200), label = "emptyBack")
    val ink = if (focused) Color.Black else if (icon != null) Color.White else AppColors.TextSecondary
    Row(
        Modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .height(37.dp)
            .background(back, CircleShape)
            .padding(horizontal = 27.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(label, color = ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
