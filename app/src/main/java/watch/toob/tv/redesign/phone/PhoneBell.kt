package watch.toob.tv.redesign.phone

import android.text.format.DateUtils
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import watch.toob.common.app.models.local.LocalChanges
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.tv.R
import watch.toob.tv.redesign.phone.news.ChannelBells
import watch.toob.tv.redesign.phone.news.NewsEntry
import watch.toob.tv.redesign.phone.news.lineOf
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.BellIcons
import watch.toob.tv.redesign.ui.RemoteImage
import kotlin.math.PI
import kotlin.math.sin

private const val SWING_MS = 900

internal class BellAsk(val channelId: String, val title: String, val isOff: Boolean)

@Composable
internal fun BellButton(on: Boolean, size: Dp, glyph: Dp, fill: Color, onClick: () -> Unit) {
    val label = stringResource(R.string.toob_bell_label)
    val swing = remember { Animatable(1f) }
    val shown = remember { booleanArrayOf(on) }
    LaunchedEffect(on) {
        val isTurnedOn = on && !shown[0]
        shown[0] = on
        if (!isTurnedOn) return@LaunchedEffect
        swing.snapTo(0f)
        swing.animateTo(1f, tween(SWING_MS, easing = LinearEasing))
    }
    Box(
        Modifier
            .semantics { selected = on }
            .drawBehind {
                val p = swing.value
                if (p < 1f) drawCircle(AppColors.Accent.copy(alpha = .7f * (1f - p)), this.size.minDimension / 2f + 16.dp.toPx() * p, style = Stroke(2.5.dp.toPx()))
            }
            .graphicsLayer {
                val p = swing.value
                transformOrigin = TransformOrigin(.5f, .2f)
                rotationZ = if (p < 1f) sin(p * 5f * PI.toFloat()) * 16f * (1f - p) else 0f
            }
    ) { RoundButton(if (on) BellIcons.on else NavIcons.bell, label, size, glyph, on = on, fill = fill, onClick = onClick) }
}

@Composable
internal fun BellSheet(ask: BellAsk?, wide: Boolean, foot: Dp, onNext: (BellAsk) -> Unit, onSettings: (BellAsk) -> Unit, onClose: () -> Unit) {
    var last by remember { mutableStateOf<BellAsk?>(null) }
    if (ask != null) last = ask
    val shown = last ?: return
    Sheet(ask != null, wide, foot, tall = false, onClose = onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).background(if (shown.isOff) Color.White.copy(alpha = .08f) else AppColors.Accent.copy(alpha = .18f), CircleShape), contentAlignment = Alignment.Center) {
                Glyph(if (shown.isOff) BellIcons.off else BellIcons.on, 32.dp, if (shown.isOff) Color.White else Color(0xFFFF5A62))
            }
            Txt(stringResource(if (shown.isOff) R.string.toob_bell_off_title else R.string.toob_bell_intro_title), 23f, Modifier.padding(top = 18.dp), weight = 800, lines = 3, line = 1.2f, spacing = -.03f, align = TextAlign.Center)
            Txt(stringResource(if (shown.isOff) R.string.toob_bell_off_text else R.string.toob_bell_intro_text), 14.5f, Modifier.padding(top = 9.dp), color = Dim, lines = 9, line = 1.45f, align = TextAlign.Center)
            Box(
                Modifier.padding(top = 22.dp).fillMaxWidth().press(.97f) { if (shown.isOff) onSettings(shown) else onNext(shown) }.heightIn(min = 50.dp).background(Color.White, CircleShape).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(stringResource(if (shown.isOff) R.string.toob_bell_settings else R.string.toob_bell_next), 16f, weight = 700, color = Ink, lines = 2, align = TextAlign.Center) }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().press(.97f, onClick = onClose).heightIn(min = 50.dp), contentAlignment = Alignment.Center) {
                Txt(stringResource(if (shown.isOff) R.string.toob_later else R.string.toob_not_now), 16f, weight = 700)
            }
        }
    }
}

@Composable
internal fun rememberUnreadNews(active: Boolean): Int {
    val context = LocalContext.current
    val changes by ChannelBells.changes.collectAsState()
    val subscriptions by LocalChanges.subscriptions.collectAsState()
    val count by produceState(0, active, changes, subscriptions) { value = if (active) withContext(Dispatchers.IO) { ChannelBells.unread(context) } else 0 }
    return count
}

private class NewsList(val entries: List<NewsEntry>, val icons: Map<String, String?>)

@Composable
internal fun NewsPage(m: PhoneMetrics, onOpen: (String) -> Unit, onSubscriptions: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val changes by ChannelBells.changes.collectAsState()
    val fresh = remember { HashSet<String>() }
    val list by produceState<NewsList?>(null, changes) {
        value = withContext(Dispatchers.IO) {
            val entries = ChannelBells.entries(context)
            NewsList(entries, LocalSubscriptions.read().associate { it.id to it.iconUrl })
        }.also { loaded -> loaded.entries.forEach { if (it.unread) fresh += it.videoId } }
    }
    LaunchedEffect(Unit) { ChannelBells.check(context) }
    DisposableEffect(Unit) { onDispose { ChannelBells.markRead(context, null) } }
    Column(Modifier.fillMaxSize().background(Ink).padding(top = m.top)) {
        Row(Modifier.fillMaxWidth().height(m.header).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.press(.86f, onClick = onBack).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
            Txt(stringResource(R.string.toob_bell_page), 20f, Modifier.padding(start = 6.dp), weight = 800, spacing = -.03f)
        }
        val shown = list ?: return@Column
        if (shown.entries.isEmpty()) return@Column NewsEmpty(m, onSubscriptions)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = m.bottom + 16.dp)) {
            item(key = "source") {
                Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Glyph(NavIcons.bell, 14.dp, Dim)
                    Txt(stringResource(R.string.toob_bell_source), 12.5f, color = Dim, weight = 600, lines = 2, line = 1.35f)
                }
            }
            itemsIndexed(shown.entries, key = { _, e -> e.videoId }) { i, entry ->
                val isFresh = entry.unread || entry.videoId in fresh
                Row(
                    Modifier.fillMaxWidth().rise(i, 10).press(.985f) { onOpen(entry.videoId) }
                        .background(if (isFresh) AppColors.Accent.copy(alpha = .055f) else Color.Transparent).padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.padding(top = 20.dp).size(8.dp).background(if (isFresh) AppColors.Accent else Color.Transparent, CircleShape))
                    Avatar(shown.icons[entry.channelId], entry.channel, 48.dp)
                    Column(Modifier.weight(1f)) {
                        Txt(lineOf(entry), 14f, weight = 600, lines = 3, line = 1.36f)
                        Txt(timeOf(entry.published), 12f, Modifier.padding(top = 4.dp), color = Dim)
                    }
                    RemoteImage(entry.pictures, null, Modifier.size(76.dp, 43.dp).clip(RoundedCornerShape(7.dp)), decodeWidth = 240, decodeHeight = 135)
                }
            }
        }
    }
}

private fun timeOf(published: Long): String {
    val now = System.currentTimeMillis()
    return DateUtils.getRelativeTimeSpanString(minOf(published, now), now, DateUtils.MINUTE_IN_MILLIS).toString()
}

@Composable
private fun NewsEmpty(m: PhoneMetrics, onSubscriptions: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(bottom = m.bottom), contentAlignment = Alignment.Center) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).background(Color.White.copy(alpha = .08f), CircleShape), contentAlignment = Alignment.Center) { Glyph(NavIcons.bell, 32.dp) }
            Txt(stringResource(R.string.toob_bell_empty), 23f, Modifier.padding(top = 18.dp), weight = 800, lines = 3, line = 1.2f, spacing = -.03f, align = TextAlign.Center)
            Txt(stringResource(R.string.toob_bell_empty_text), 14.5f, Modifier.padding(top = 9.dp), color = Dim, lines = 8, line = 1.45f, align = TextAlign.Center)
            WhiteButton(stringResource(R.string.toob_bell_to_subs), modifier = Modifier.padding(top = 22.dp), onClick = onSubscriptions)
        }
    }
}
