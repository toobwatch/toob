package watch.toob.tv.redesign.phone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import watch.toob.common.app.models.playback.controllers.CommentsController
import watch.toob.common.app.presenters.PlaybackPresenter
import watch.toob.common.R as CR
import watch.toob.tv.R
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.dialog.CommentCard
import watch.toob.tv.redesign.player.PlayerButtons
import watch.toob.tv.redesign.player.PlayerUiState
import watch.toob.tv.redesign.player.ToobPlayerUi
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.formatTime
import watch.toob.tv.redesign.ui.shownTitle

@Composable
internal fun VideoDetailsList(player: ToobPlayerUi, padding: PaddingValues, related: Boolean, extras: PlayerExtras) {
    val state = player.state
    val side = padding.calculateLeftPadding(LayoutDirection.Ltr)
    val list = rememberLazyListState()
    val cards = remember(state.related) {
        state.related.map { VideoCard("r-${it.key}", it.titleId.orEmpty(), it.title, it.subtitle, null, it.imageUrl, emptyList(), it.badge, 0f, false) }
    }
    val open = remember(player, cards) {
        fun at(card: VideoCard, action: (Int) -> Unit) = cards.indexOf(card).let { if (it >= 0) action(it) }
        CardActions({ at(it, player::openRelated) }, { at(it, player::menuRelated) })
    }
    LaunchedEffect(state.videoId) { list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), list, contentPadding = padding) {
        item(key = "info") { VideoInfo(player, side, extras) }
        if (related && cards.isNotEmpty()) {
            item(key = "gap") { Spacer(Modifier.height(14.dp)) }
            itemsIndexed(cards, key = { i, c -> "${c.key}-$i" }, contentType = { _, _ -> 1 }) { i, card ->
                NearEnd(i, cards.size) { player.nearRelatedEnd() }
                val face = remember(card.key) { player.relatedChannelId(i) }?.let { extras.face(it) }
                Box(Modifier.bleed(side)) { BigCard(card, i, open, face = face) }
            }
        }
    }
}

@Composable
internal fun RelatedList(player: ToobPlayerUi, padding: PaddingValues) {
    val state = player.state
    val list = rememberLazyListState()
    LaunchedEffect(state.videoId) { list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), list, contentPadding = padding) {
        item(key = "next") { Txt(stringResource(R.string.toob_related), 21f, Modifier.padding(bottom = 16.dp), weight = 900, spacing = -.045f) }
        relatedItems(player, state)
    }
}

private fun LazyListScope.relatedItems(player: ToobPlayerUi, state: PlayerUiState) {
    itemsIndexed(state.related, key = { i, c -> "${c.key}-$i" }) { i, card ->
        NearEnd(i, state.related.size) { player.nearRelatedEnd() }
        Row(Modifier.padding(bottom = 14.dp).rise(i, 6)) {
            ListCard(
                if (card.titleId == null) card.title else shownTitle(card.titleId, card.title), card.subtitle,
                { modifier ->
                    Box(modifier.clip(RoundedCornerShape(13.dp)).background(AppColors.SurfaceRaised)) {
                        RemoteImage(listOf(card.imageUrl), null, Modifier.fillMaxSize())
                        card.badge?.let {
                            Box(Modifier.align(Alignment.BottomEnd).padding(7.dp).background(Color(0xCC050505), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                Txt(it, 11.5f, weight = 700, tabular = true)
                            }
                        }
                    }
                },
                Modifier.weight(1f), onLong = { player.menuRelated(i) },
            ) { player.openRelated(i) }
            Box(Modifier.press(.85f) { player.menuRelated(i) }.size(40.dp), contentAlignment = Alignment.TopCenter) {
                Glyph(LookIcons.vertical, 18.dp, label = stringResource(R.string.toob_btn_more))
            }
        }
    }
}

private fun Modifier.bleed(side: Dp): Modifier = layout { measurable, constraints ->
    val extra = side.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + extra * 2))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

@Composable
private fun VideoInfo(player: ToobPlayerUi, side: Dp, extras: PlayerExtras) {
    val state = player.state
    if (state.channel.isBlank()) {
        LoadingInfo(state.title)
        return
    }
    val signedIn = extras.data.isSignedIn
    fun meta(index: Int) {
        if (index in 1..2 && !signedIn) extras.onAsk(if (index == 1) Ask.LIKE else Ask.DISLIKE) else player.pressMeta(index)
    }
    Column {
        val described = usefulDescription(state.description)
        var showDescription by remember(state.videoId) { mutableStateOf(false) }
        val large = LocalDensity.current.fontScale > 1.15f
        Column(Modifier.fillMaxWidth().press(.985f) { if (described) showDescription = !showDescription }) {
            Txt(state.title, 18f, weight = 700, lines = if (showDescription) 8 else 2, line = 1.32f, spacing = -.01f)
            if (large && state.meta.isNotBlank()) Txt(state.meta, 13f, Modifier.padding(top = 6.dp), color = Dim, weight = 500, lines = 4, line = 1.35f)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!large && state.meta.isNotBlank()) Txt(state.meta, 13f, Modifier.weight(1f, fill = false), color = Dim, weight = 500, lines = 2, line = 1.35f)
                state.badges.forEach { MiniBadge(it) }
                if (described) Txt(if (showDescription) stringResource(R.string.toob_less) else stringResource(R.string.toob_more_text), 13f, weight = 700)
            }
        }
        AnimatedVisibility(showDescription && described, enter = fadeIn(tween(300)) + expandVertically(tween(450, easing = Ease)), exit = fadeOut(tween(200)) + shrinkVertically(tween(350, easing = Ease))) {
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().background(Soft, RoundedCornerShape(14.dp)).padding(14.dp)) {
                Txt(state.description, 14f, color = Color.White.copy(alpha = .88f), lines = 400, line = 1.5f)
            }
        }
        Row(Modifier.padding(top = 8.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f).press(.97f) { player.openChannel() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(state.channelIconUrl, state.channel, 36.dp)
                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    Txt(state.channel, 15f, weight = 700)
                    if (state.subscribers.isNotBlank()) Txt(state.subscribers, 12.5f, Modifier.padding(top = 2.dp), color = Dim, lines = if (large) 2 else 1, line = 1.3f)
                }
            }
            val on = state.subscribed
            if (!state.childMode) Box(
                Modifier.press(.94f) { meta(0) }.semantics { selected = on }.heightIn(min = 36.dp).background(if (on) Chip else Color.White, CircleShape).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(stringResource(if (on) R.string.toob_subscribed else R.string.toob_subscribe), 14f, weight = 700, color = if (on) Color.White else Ink) }
        }
        LazyRow(Modifier.padding(vertical = 6.dp).bleed(side), contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { RatePill(state.likeCount, state.liked && signedIn, state.disliked && signedIn, Chip, 36.dp, { meta(1) }) { meta(2) } }
            item { BackgroundPill(extras.background(), state.playing, 36.dp, Chip) { extras.onBackground(!extras.background()) } }
            item { Pill(stringResource(R.string.toob_more_share), LookIcons.share, onClick = extras.onShare) }
            item { Pill(stringResource(R.string.toob_watch_later), PhoneIcons.clock) { extras.saveForLater(player.videoId) } }
            item { Pill(stringResource(R.string.toob_btn_more), PhoneIcons.dots) { player.press(PlayerButtons.MORE) } }
        }
        if (state.hasComments) CommentsPreview(player, extras.data)
        if (state.chapters.isNotEmpty()) Chapters(player, side)
    }
}

@Composable
private fun LoadingInfo(title: String) {
    Column(Modifier.fillMaxWidth()) {
        if (title.isNotBlank()) Txt(title, 18f, weight = 700, lines = 2, line = 1.32f, spacing = -.01f)
        else Box(Modifier.padding(top = 4.dp).fillMaxWidth(.8f).height(17.dp).background(Soft, CircleShape))
        Box(Modifier.padding(top = 11.dp).fillMaxWidth(.45f).height(12.dp).background(Soft, CircleShape))
        Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).background(Soft, CircleShape))
            Box(Modifier.width(130.dp).height(14.dp).background(Soft, CircleShape))
        }
        Row(Modifier.padding(top = 17.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { Box(Modifier.size(104.dp, 36.dp).background(Soft, CircleShape)) }
        }
    }
}

@Composable
private fun CommentsPreview(player: ToobPlayerUi, data: PhoneData) {
    val context = LocalContext.current
    val id = player.state.videoId
    val preview by produceState<CommentsState>(CommentsState.Loading, id) {
        value = CommentsState.Loading
        val controller = PlaybackPresenter.instance(context).getController(CommentsController::class.java) ?: return@produceState
        var waited = 0
        while (!controller.hasMetadata() && waited < 60) { delay(250); waited++ }
        value = when {
            !controller.hasMetadata() -> CommentsState.Plain
            controller.isLiveChat -> CommentsState.Live
            controller.commentsKey == null -> CommentsState.Closed
            else -> runCatching { data.firstComment(controller.commentsKey) }.getOrNull()?.let { CommentsState.First(it) } ?: CommentsState.Plain
        }
    }
    val shown = preview
    if (shown is CommentsState.Closed) return
    Column(Modifier.padding(top = 6.dp).fillMaxWidth().press(.98f) { player.pressMeta(3) }.background(Soft, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(stringResource(if (shown is CommentsState.Live) CR.string.open_chat else R.string.toob_comments_title), 14f, Modifier.weight(1f), weight = 700)
            Glyph(PhoneIcons.down, 18.dp, Dim)
        }
        if (shown is CommentsState.Loading || shown is CommentsState.First) Row(Modifier.padding(top = 9.dp).heightIn(min = 26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (shown is CommentsState.First) {
                Avatar(shown.card.photoUrl, shown.card.author.removePrefix("@"), 26.dp)
                Txt(shown.card.text.replace('\n', ' '), 13f, Modifier.weight(1f), color = Color.White.copy(alpha = .88f))
            } else {
                Box(Modifier.size(26.dp).background(Chip, CircleShape))
                Box(Modifier.fillMaxWidth(.7f).height(11.dp).background(Chip, CircleShape))
            }
        }
    }
}

private sealed interface CommentsState {
    data object Loading : CommentsState
    data object Plain : CommentsState
    data object Live : CommentsState
    data object Closed : CommentsState
    class First(val card: CommentCard) : CommentsState
}

@Composable
internal fun RatePill(likes: String, liked: Boolean, disliked: Boolean, fill: Color, height: Dp, onLike: () -> Unit, onDislike: () -> Unit) {
    Row(Modifier.height(height).background(fill, CircleShape), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.press(.94f, onClick = onLike).semantics { selected = liked }.fillMaxHeight().padding(start = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val s = remember { Animatable(1f) }
            LaunchedEffect(liked) { if (liked) { s.snapTo(.3f); s.animateTo(1f, spring(.45f, 420f)) } }
            Glyph(PhoneIcons.like, 19.dp, if (liked) AppColors.Accent else Color.White, Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value; rotationZ = (1f - s.value) * -20f }, label = stringResource(R.string.toob_like))
            if (likes.any(Char::isDigit)) Txt(likes, 13.5f, weight = 600, tabular = true)
        }
        Box(Modifier.size(1.dp, 20.dp).background(Color.White.copy(alpha = .18f)))
        Box(Modifier.press(.94f, onClick = onDislike).semantics { selected = disliked }.fillMaxHeight().padding(start = 12.dp, end = 14.dp), contentAlignment = Alignment.Center) {
            Glyph(PhoneIcons.dislike, 19.dp, if (disliked) AppColors.Accent else Color.White, label = stringResource(R.string.toob_dislike))
        }
    }
}

@Composable
private fun MiniBadge(label: String) {
    Box(Modifier.border(1.2.dp, Color.White.copy(alpha = .5f), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.5.dp)) { Txt(label, 10f, weight = 800) }
}

internal fun usefulDescription(text: String): Boolean {
    val t = text.trim()
    if (t.length < 3) return false
    return !(t.length < 90 && Regex("(?i)(no description|description available|description has been|keine beschreibung|beschreibung verf)").containsMatchIn(t))
}

@Composable
private fun Chapters(player: ToobPlayerUi, side: Dp) {
    val state = player.state
    Txt(stringResource(R.string.toob_chapters), 18f, Modifier.padding(top = 20.dp, bottom = 10.dp), weight = 800, spacing = -.02f)
    LazyRow(Modifier.bleed(side), contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(state.chapters) { i, chapter ->
            val end = state.chapters.getOrNull(i + 1)?.startMs ?: Long.MAX_VALUE
            val current = state.positionMs in chapter.startMs until end
            Column(Modifier.width(150.dp).press(.96f) { player.openChapter(i) }) {
                Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(13.dp)).background(AppColors.SurfaceRaised).then(if (current) Modifier.border(2.dp, Color.White, RoundedCornerShape(13.dp)) else Modifier)) {
                    RemoteImage(listOf(chapter.imageUrl), null, Modifier.fillMaxSize())
                    Box(Modifier.align(Alignment.BottomStart).padding(7.dp).background(Color(0xCC050505), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Txt(formatTime(chapter.startMs / 1000), 11.5f, weight = 700, tabular = true)
                    }
                }
                Txt(chapter.title, 13.5f, Modifier.padding(top = 7.dp), weight = 700, lines = 2, line = 1.25f, color = if (current) Color.White else Color.White.copy(alpha = .8f))
            }
        }
    }
}

internal class ScreenLevels(val brightness: () -> Float, val setBrightness: (Float) -> Unit, val volume: () -> Float, val setVolume: (Float) -> Unit)
