package watch.toob.ios

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag

@Composable
internal fun VideoDetailsList(player: Player, padding: PaddingValues, related: Boolean, onShare: () -> Unit) {
    val state = player.state
    val side = padding.calculateLeftPadding(LayoutDirection.Ltr)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "info") { VideoInfo(player, side, onShare) }
        if (related && state.related.isNotEmpty()) {
            item(key = "gap") { Spacer(Modifier.height(18.dp)) }
            val cards = player.relatedCards
            val open = CardActions({ card -> cards.indexOf(card).takeIf { it >= 0 }?.let(player::openRelated) }, {})
            itemsIndexed(cards.filter { it.browseId == null }, key = { i, c -> "${c.key}-$i" }) { i, card ->
                NearEnd(i, cards.size) { player.nearRelatedEnd() }
                Box(Modifier.bleed(side)) { BigCard(card, i, open) }
            }
        }
    }
}

@Composable
internal fun RelatedList(player: Player, padding: PaddingValues) {
    val state = player.state
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "next") { Txt(tr("toob_related"), 21f, Modifier.padding(bottom = 16.dp), weight = 900, spacing = -.045f) }
        relatedItems(player, state)
    }
}

private fun LazyListScope.relatedItems(player: Player, state: PlayerUiState) {
    itemsIndexed(state.related, key = { i, c -> "${c.key}-$i" }) { i, card ->
        NearEnd(i, state.related.size) { player.nearRelatedEnd() }
        ListCard(
            rememberBranding(card.calmId)?.title ?: card.title, card.subtitle,
            { modifier ->
                Box(modifier.clip(RoundedCornerShape(13.dp)).background(AppColors.SurfaceRaised)) {
                    CalmImage(card.calmId, listOf(card.imageUrl), null, Modifier.fillMaxSize())
                    card.badge?.let {
                        Box(Modifier.align(Alignment.BottomEnd).padding(7.dp).background(Color(0xCC050505), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Txt(it, 11.5f, weight = 700, tabular = true)
                        }
                    }
                }
            },
            Modifier.padding(bottom = 14.dp).staggerIn(i.coerceAtMost(6) * 45, dy = 36f),
        ) { player.openRelated(i) }
    }
}

private fun Modifier.bleed(side: Dp): Modifier = layout { measurable, constraints ->
    val extra = side.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + extra * 2))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

@Composable
private fun VideoInfo(player: Player, side: Dp, onShare: () -> Unit) {
    val state = player.state
    if (state.channel.isBlank()) return
    Column(Modifier.staggerIn(80, dy = 40f)) {
        val described = usefulDescription(state.description)
        var showDescription by remember(state.plainTitle) { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth().press(.985f) { if (described) showDescription = !showDescription }) {
            Txt(state.title, 19f, weight = 700, lines = if (showDescription) 8 else 3, line = 1.32f, spacing = -.02f)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.meta.isNotBlank()) Txt(state.meta, 13f, Modifier.weight(1f, fill = false), color = Dim, weight = 500)
                state.badges.forEach { MiniBadge(it) }
                if (described) Txt(if (showDescription) tr("toob_less") else tr("toob_more_text"), 13f, weight = 700)
            }
        }
        AnimatedVisibility(showDescription && described, enter = fadeIn(tween(300)) + expandVertically(tween(450, easing = Ease)), exit = fadeOut(tween(200)) + shrinkVertically(tween(350, easing = Ease))) {
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().background(Color(0xFF161616), RoundedCornerShape(14.dp)).padding(14.dp)) {
                Txt(state.description, 14f, color = Color.White.copy(alpha = .88f), lines = 400, line = 1.5f)
            }
        }
        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f).press(.97f) { player.openChannel() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(state.channelIconUrl, state.channel, 40.dp)
                Column(Modifier.weight(1f)) {
                    Txt(state.channel, 15f, weight = 700)
                    if (state.subscribers.isNotBlank()) Txt(state.subscribers, 12.5f, Modifier.padding(top = 2.dp), color = Dim)
                }
            }
            Box(
                Modifier.press(.94f) { player.pressMeta(0) }.height(38.dp).widthIn(min = 118.dp)
                    .background(if (state.subscribed) Color(0xFF232323) else Color.White, CircleShape).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(tr(if (state.subscribed) "toob_subscribed" else "toob_subscribe"), 14f, weight = 700, color = if (state.subscribed) Color.White else Ink) }
        }
        LazyRow(Modifier.padding(top = 16.dp).bleed(side), contentPadding = PaddingValues(start = side, end = side + 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { RatePill(state.likeCount, state.liked, state.disliked, { player.pressMeta(1) }) { player.pressMeta(2) } }
            item { Pill(tr("toob_more_share"), PhoneIcons.share, height = 38.dp, fill = Color(0xFF232323), onClick = onShare) }
            item { Pill(tr("toob_watch_later"), PhoneIcons.clock, height = 38.dp, fill = Color(0xFF232323)) { player.watchLater() } }
            item { Pill(tr("toob_btn_more"), PhoneIcons.dots, height = 38.dp, fill = Color(0xFF232323)) { player.press(PlayerButtons.MORE) } }
        }
        if (LocalFeatures.current.comments) Column(
            Modifier.padding(top = 14.dp).fillMaxWidth().press(.98f) { player.openComments() }.background(Color(0xFF161616), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(tr("toob_comments_title"), 14.5f, Modifier.weight(1f), weight = 700)
                Glyph(PhoneIcons.down, 18.dp, Dim)
            }
            state.teaser?.let { c ->
                Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(c.photoUrl, c.author.removePrefix("@"), 26.dp)
                    Txt(c.text, 13.5f, Modifier.weight(1f), color = Color.White.copy(alpha = .9f))
                }
            }
        }
        if (state.chapters.isNotEmpty()) Chapters(player, side)
    }
}

@Composable
private fun RatePill(likes: String, liked: Boolean, disliked: Boolean, onLike: () -> Unit, onDislike: () -> Unit) {
    Row(Modifier.height(38.dp).background(Color(0xFF232323), CircleShape), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.press(.94f, onClick = onLike).fillMaxHeight().padding(start = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val s = remember { Animatable(1f) }
            LaunchedEffect(liked) { if (liked) { s.snapTo(.3f); s.animateTo(1f, spring(.45f, 420f)) } }
            Glyph(PhoneIcons.like, 19.dp, if (liked) Color.White else Color.White.copy(alpha = .92f), Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value; rotationZ = (1f - s.value) * -20f }, label = tr("toob_like"))
            if (likes.isNotBlank()) Txt(compact(likes), 14f, weight = if (liked) 800 else 600, tabular = true)
        }
        Box(Modifier.size(1.dp, 22.dp).background(Color.White.copy(alpha = .14f)))
        Box(Modifier.press(.94f, onClick = onDislike).fillMaxHeight().padding(start = 12.dp, end = 14.dp), contentAlignment = Alignment.Center) {
            Glyph(PhoneIcons.dislike, 19.dp, if (disliked) Color.White else Color.White.copy(alpha = .92f), label = tr("toob_dislike"))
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
private fun Chapters(player: Player, side: Dp) {
    val state = player.state
    Txt(tr("toob_chapters"), 21f, Modifier.padding(top = 26.dp, bottom = 12.dp), weight = 900, spacing = -.045f)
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

class ScreenLevels(val brightness: () -> Float, val setBrightness: (Float) -> Unit, val volume: () -> Float, val setVolume: (Float) -> Unit)
