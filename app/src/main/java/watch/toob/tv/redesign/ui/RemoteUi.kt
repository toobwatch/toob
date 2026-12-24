@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import watch.toob.common.remote.RemoteMessage
import watch.toob.common.R as CR

private fun levelColor(level: String) = when (level) {
    "warn" -> Color(0xFFF5A524)
    "crit" -> AppColors.Accent
    else -> Color(0xFF4C8DFF)
}

@Composable
internal fun BoxScope.MessageOverlay(message: RemoteMessage?) {
    val p = remember { Animatable(0f) }
    var shown by remember { mutableStateOf<RemoteMessage?>(null) }
    LaunchedEffect(message) {
        if (message != null) {
            shown = message
            p.animateTo(1f, tween(380, easing = Smooth))
        } else if (shown != null) {
            p.animateTo(0f, tween(260, easing = Smooth))
            shown = null
        }
    }
    val m = shown ?: return
    val color = levelColor(m.level)
    if (m.modal) {
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Color(0xC4020205), alpha = p.value) })
        Column(
            Modifier
                .align(Alignment.Center)
                .rise(16f) { p.value }
                .width(520.dp)
                .background(Color(0xFF141416), RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                .padding(34.dp),
        ) {
            Box(Modifier.size(38.dp, 5.dp).background(color, RoundedCornerShape(50)))
            Text(m.title, color = Color.White, fontSize = 28.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp, modifier = Modifier.padding(top = 16.dp))
            Text(m.text, color = Color.White.copy(alpha = 0.74f), fontSize = 15.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 10.dp))
            Box(Modifier.padding(top = 24.dp).size(130.dp, 42.dp).background(Color.White, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                Text("OK", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    } else {
        Row(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 64.dp, end = 36.dp)
                .graphicsLayer {
                    alpha = p.value
                    translationX = 60.dp.toPx() * (1f - p.value)
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .widthIn(max = 340.dp)
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xF7171719)),
        ) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(color))
            Column(Modifier.padding(horizontal = 18.dp, vertical = 15.dp)) {
                Text(m.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(m.text, color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

private fun Modifier.rise(dy: Float, progress: () -> Float) = graphicsLayer {
    val v = progress()
    alpha = v
    translationY = dy.dp.toPx() * (1f - v)
    val s = 0.97f + 0.03f * v
    scaleX = s
    scaleY = s
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

@Composable
internal fun BlockedScreen(message: String, onUpdate: () -> Unit, onExit: () -> Unit) {
    val focus = remember { FocusRequester() }
    var selected by remember { mutableIntStateOf(0) }
    val labels = listOf(stringResource(CR.string.check_for_updates), stringResource(CR.string.toob_blocked_exit))
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    BackHandler { onExit() }
    val title = stringResource(CR.string.toob_blocked_title)
    val body = message.ifBlank { stringResource(CR.string.toob_blocked_body) }
    Box(
        Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .focusRequester(focus)
            .focusable()
            .spoken { spokenText(labels[selected], title, body) }
            .onPreviewKeyEvent { e ->
                if (e.key == Key.Back || e.key == Key.Escape) return@onPreviewKeyEvent false
                if (e.type == KeyEventType.KeyDown) when {
                    e.key == Key.DirectionLeft -> selected = 0
                    e.key == Key.DirectionRight -> selected = 1
                    e.key.isEnter() && e.nativeKeyEvent.repeatCount == 0 -> if (selected == 0) onUpdate() else onExit()
                }
                true
            },
    ) {
        AmbientLayer(AppColors.Accent, false)
        Column(Modifier.align(Alignment.Center).width(620.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(Modifier.staggerIn(0))
            Text(
                title, color = Color.White, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.2).sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 30.dp).staggerIn(80),
            )
            Text(
                body, color = Color.White.copy(alpha = 0.74f), fontSize = 16.sp, lineHeight = 24.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp).staggerIn(160),
            )
            Row(Modifier.padding(top = 30.dp).staggerIn(240), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                labels.forEachIndexed { i, label ->
                    val on = i == selected
                    Box(
                        Modifier.background(if (on) Color.White else Color.White.copy(alpha = 0.12f), RoundedCornerShape(9.dp)).padding(horizontal = 26.dp, vertical = 12.dp),
                    ) { Text(label, color = if (on) Color.Black else Color.White.copy(alpha = 0.8f), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
