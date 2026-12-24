@file:OptIn(ExperimentalLayoutApi::class)

package watch.toob.tv.redesign.phone

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.tv.R
import watch.toob.tv.redesign.channel.ChannelController
import watch.toob.tv.redesign.channel.ChannelUiState
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.InterFamily
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.loadErrorText
import watch.toob.tv.redesign.ui.staggerIn
import watch.toob.tv.redesign.youtube.applyTitle

@Composable
internal fun ChannelPage(controller: ChannelController, m: PageMetrics, back: Boolean, bellOn: (String) -> Boolean, onBell: (String, String) -> Unit, onBack: () -> Unit) {
    val state = controller.state
    val presenter = controller.presenter
    val actions = remember(controller) {
        CardActions(
            open = { card -> state.video(card)?.let(presenter::onVideoItemClicked) },
            menu = controller::openMenu,
        )
    }
    BackHandler(enabled = back) {
        when {
            state.searchOpen -> state.searchOpen = false
            state.searchQuery != null -> controller.clearSearch()
            else -> onBack()
        }
    }
    val failed = state.rows.isEmpty() && state.settled && state.failed && !state.blocked
    Box(Modifier.fillMaxSize().background(Ink)) {
        if (failed) Centered(m) { Notice(stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry)) { controller.retry() } }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = m.bottom + 24.dp)) {
            item(key = "head") { ChannelHead(controller, m, bellOn, onBell) }
            if (state.blocked) return@LazyColumn
            if (state.rows.isEmpty()) item(key = "empty") {
                if (!state.settled) LoadingFeed()
                else Notice(stringResource(R.string.toob_empty_title), stringResource(R.string.toob_channel_empty), stringResource(R.string.toob_retry), Modifier.padding(top = 60.dp)) { controller.retry() }
            }
            channelRows(state, m, actions, presenter::onScrollEnd)
        }
        Box(Modifier.fillMaxWidth().height(m.top + 60.dp).background(Brush.verticalGradient(0f to Color(0xE60F0F0F), .5f to Color(0x990F0F0F), 1f to Color.Transparent)))
        Box(Modifier.padding(start = m.side - 8.dp, top = m.top + 8.dp)) {
            RoundButton(PhoneIcons.left, stringResource(R.string.toob_back), 42.dp, 21.dp, fill = Color(0xA60F0F0F), onClick = onBack)
        }
    }
}

@Composable
internal fun UploadsPage(controller: UploadsController, m: PageMetrics, back: Boolean, onBack: () -> Unit) {
    val state = controller.state
    val presenter = controller.presenter
    val actions = remember(controller) {
        CardActions(
            open = { card -> state.video(card)?.let(presenter::onVideoItemClicked) },
            menu = { card -> state.video(card)?.let { applyTitle(it); presenter.onVideoItemLongClicked(it) } },
        )
    }
    BackHandler(enabled = back, onBack = onBack)
    val items = state.rows.flatMap { it.row.items }.distinctBy { it.key }
    Box(Modifier.fillMaxSize().background(Ink)) {
        when {
            items.isEmpty() && !state.settled -> LoadingFeed(Modifier.padding(top = m.top + 72.dp))
            items.isEmpty() && state.failed -> Centered(m) { Notice(stringResource(R.string.toob_error_title), loadErrorText(), stringResource(R.string.toob_retry)) { controller.retry() } }
            items.isEmpty() -> Centered(m) {
                val playlist = presenter.channel?.takeIf { it.isPlaylistAsChannel || it.hasPlaylist() }?.title.orEmpty()
                Notice(
                    stringResource(R.string.toob_empty_title),
                    if (playlist.isBlank()) stringResource(R.string.toob_channel_empty) else stringResource(R.string.toob_empty_section, playlist),
                    stringResource(R.string.toob_retry),
                ) { controller.retry() }
            }
            else -> CardGrid(items, m, 60.dp, actions, compact = true, head = {
                Txt(state.rows.firstOrNull()?.row?.title.orEmpty(), 30f, weight = 900, lines = 2, line = 1.05f, spacing = -.05f)
            }) { state.video(items.last())?.let(presenter::onScrollEnd) }
        }
        Box(Modifier.fillMaxWidth().height(m.top + 60.dp).background(Brush.verticalGradient(0f to Color(0xE60F0F0F), .5f to Color(0x990F0F0F), 1f to Color.Transparent)))
        Box(Modifier.padding(start = m.side - 8.dp, top = m.top + 8.dp)) {
            RoundButton(PhoneIcons.left, stringResource(R.string.toob_back), 42.dp, 21.dp, fill = Color(0xA60F0F0F), onClick = onBack)
        }
    }
}

private fun LazyListScope.channelRows(state: ChannelUiState, m: PageMetrics, actions: CardActions, onEnd: (Video) -> Unit) {
    itemsIndexed(state.rows, key = { _, r -> r.row.key }) { _, group ->
        val row = group.row
        Column(Modifier.padding(bottom = 30.dp)) {
            if (row.title.isNotBlank()) RowTitle(row.title, Modifier.padding(horizontal = m.side - 20.dp))
            LazyRow(Modifier.padding(top = 14.dp), contentPadding = PaddingValues(horizontal = m.side), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(row.items, key = { _, c -> c.key }) { i, card ->
                    NearEnd(i, row.items.size) { group.videos.lastOrNull()?.let(onEnd) }
                    RowCard(card, if (m.wide) 250.dp else 222.dp, i, actions)
                }
            }
        }
    }
}

@Composable
private fun ChannelHead(controller: ChannelController, m: PageMetrics, bellOn: (String) -> Boolean, onBell: (String, String) -> Unit) {
    val state = controller.state
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(if (m.wide) 300.dp else 230.dp)) {
            RemoteImage(listOf(state.bannerUrl ?: state.avatarUrl), null, Modifier.fillMaxSize(), placeholder = Color(0xFF1A1A1D), decodeWidth = 1280, decodeHeight = 480)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x660F0F0F), .4f to Color(0x330F0F0F), 1f to Ink)))
        }
        Column(Modifier.padding(start = m.side, end = m.side, top = if (m.wide) 200.dp else 150.dp, bottom = 28.dp).staggerIn(60, dy = 40f)) {
            Avatar(state.avatarUrl, state.name, 78.dp)
            Txt(state.name, 34f, Modifier.padding(top = 14.dp), weight = 900, lines = 2, line = 1.02f, spacing = -.055f)
            val info = listOfNotNull(if (state.blocked) stringResource(R.string.channel_blocked) else null, state.handle, state.subscribers, state.videoCount).filter { it.isNotBlank() }.distinct().joinToString("  ·  ")
            if (info.isNotBlank()) Txt(info, 13.5f, Modifier.padding(top = 8.dp), color = Dim, weight = 600, lines = 2, line = 1.4f)
            FlowRow(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.blocked) WhiteButton(stringResource(R.string.dialog_unblock_channel), height = 46.dp) { controller.unblock() }
                else if (state.subscribed) GlassButton(stringResource(R.string.toob_subscribed), PhoneIcons.check, height = 46.dp) { controller.toggleSubscribe() }
                else WhiteButton(stringResource(R.string.toob_subscribe), height = 46.dp) { controller.toggleSubscribe() }
                val fill = Color.White.copy(alpha = .16f)
                val id = controller.presenter.channelId
                if (!state.blocked) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.subscribed && LocalSubscriptions.isActive && id != null && !id.startsWith("@")) BellButton(bellOn(id), 46.dp, 20.dp, fill) { onBell(id, state.name) }
                    RoundButton(PhoneIcons.search, stringResource(R.string.toob_channel_search), 46.dp, 19.dp, fill = fill) { state.searchOpen = !state.searchOpen }
                    RoundButton(PhoneIcons.sliders, stringResource(R.string.toob_channel_sort), 46.dp, 19.dp, fill = fill) { controller.presenter.onSearchSettingsClicked() }
                }
            }
            if (state.searchOpen && !state.blocked) ChannelSearchField { state.searchOpen = false; controller.submitSearch(it) }
            state.searchQuery?.takeIf { !state.blocked }?.let { q ->
                Box(Modifier.padding(top = 16.dp)) { Pill(stringResource(R.string.toob_channel_search_query, q), PhoneIcons.close, on = true) { controller.clearSearch() } }
            }
        }
    }
}

@Composable
private fun ChannelSearchField(onSubmit: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 52.dp).background(Chip, CircleShape).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Glyph(PhoneIcons.search, 19.dp, Dim)
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) Txt(stringResource(R.string.toob_channel_search_title), 16f, weight = 600, color = Color.White.copy(alpha = .38f))
            BasicTextField(
                text, { text = it.take(80) }, Modifier.fillMaxWidth().focusRequester(focus).onEnter { if (text.isNotBlank()) { keyboard?.hide(); onSubmit(text.trim()) } },
                textStyle = TextStyle(color = Color.White, fontFamily = InterFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                singleLine = true, cursorBrush = SolidColor(AppColors.Accent), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (text.isNotBlank()) { keyboard?.hide(); onSubmit(text.trim()) } }),
            )
        }
        if (text.isNotEmpty()) Box(Modifier.press { text = "" }.size(28.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.close, 16.dp, Dim) }
    }
}
