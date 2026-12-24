@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.connect

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import watch.toob.tv.R
import watch.toob.tv.redesign.ui.AccentLight
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.BigSign
import watch.toob.tv.redesign.ui.FitHeight
import watch.toob.tv.redesign.ui.KeyPage
import watch.toob.tv.redesign.ui.NoticeOverlay
import watch.toob.tv.redesign.ui.PageAction
import watch.toob.tv.redesign.ui.PageButtons
import watch.toob.tv.redesign.ui.PageGlide
import watch.toob.tv.redesign.ui.PageIcons
import watch.toob.tv.redesign.ui.PageKicker
import watch.toob.tv.redesign.ui.PageText
import watch.toob.tv.redesign.ui.PageTitle
import watch.toob.tv.redesign.ui.WaitDots
import watch.toob.tv.redesign.ui.baked
import watch.toob.tv.redesign.ui.boldPart
import watch.toob.tv.redesign.ui.buttonKey
import watch.toob.tv.redesign.ui.spokenText
import watch.toob.tv.redesign.ui.staggerIn

internal sealed interface ConnectCode {
    data object Loading : ConnectCode
    data object Failed : ConnectCode
    data class Ready(val digits: String) : ConnectCode
}

@Composable
internal fun ConnectScreen(connected: Boolean, code: ConnectCode, onNewCode: () -> Unit, onDisconnect: () -> Unit, onDone: () -> Unit, onClose: () -> Unit) {
    var at by remember(connected) { mutableIntStateOf(0) }
    val actions = if (connected) listOf(
        PageAction(stringResource(R.string.toob_done), onDone),
        PageAction(stringResource(R.string.toob_connect_end), onDisconnect),
    ) else listOf(
        PageAction(stringResource(if (code == ConnectCode.Failed) R.string.toob_retry else R.string.toob_connect_new_code)) { if (code != ConnectCode.Loading) onNewCode() },
        PageAction(stringResource(R.string.toob_support_close), onClose),
    )
    val title = stringResource(if (connected) R.string.toob_connect_done else R.string.toob_connect_heading)
    val waiting = stringResource(R.string.toob_connect_waiting)
    val failed = stringResource(R.string.toob_connect_failed)
    val steps = listOf(
        stringResource(R.string.toob_connect_step1, stringResource(R.string.toob_connect_app)),
        stringResource(R.string.toob_connect_step2, stringResource(R.string.toob_connect_path)),
        stringResource(R.string.toob_connect_step2_more),
        stringResource(R.string.toob_connect_step3),
    )
    val doneText = stringResource(R.string.toob_connect_done_text)
    fun speak(): String = spokenText(
        actions.getOrNull(at)?.label, title,
        when {
            connected -> doneText
            code is ConnectCode.Ready -> spokenText(code.digits.toList().joinToString(" "), *steps.toTypedArray())
            code == ConnectCode.Failed -> failed
            else -> waiting
        },
    )
    BackHandler(onBack = onClose)
    KeyPage(AppColors.Accent, ::speak, { buttonKey(it, at, actions) { next -> at = next } }) {
        key(connected) {
            if (connected) Connected(title, doneText, actions, at) else Pairing(title, code, waiting, failed, actions, at)
        }
        NoticeOverlay()
    }
}

@Composable
private fun BoxScope.Connected(title: String, text: String, actions: List<PageAction>, at: Int) {
    Column(Modifier.align(Alignment.Center).width(620.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BigSign(PageIcons.check, AppColors.Accent, 100.dp, rings = true)
        PageTitle(title, 23f, Modifier.padding(top = 30.dp).staggerIn(140), TextAlign.Center)
        PageText(text, Modifier.padding(top = 9.dp).staggerIn(210), align = TextAlign.Center)
        PageButtons(actions, at, Modifier.padding(top = 26.dp).staggerIn(280))
    }
}

@Composable
private fun BoxScope.Pairing(title: String, code: ConnectCode, waiting: String, failed: String, actions: List<PageAction>, at: Int) {
    FitHeight(Modifier.padding(start = 48.dp, top = 88.dp, bottom = 100.dp).width(424.dp).height(352.dp)) {
        PageKicker(stringResource(R.string.toob_connect_kicker), Modifier.staggerIn(0))
        PageTitle(title, 36f, Modifier.padding(top = 5.dp).staggerIn(70))
        PageText(stringResource(R.string.toob_connect_text), Modifier.padding(top = 8.dp).staggerIn(140))
        val app = stringResource(R.string.toob_connect_app)
        val path = stringResource(R.string.toob_connect_path)
        Step(1, boldPart(stringResource(R.string.toob_connect_step1, app), app), null, 210)
        Step(2, boldPart(stringResource(R.string.toob_connect_step2, path), path), stringResource(R.string.toob_connect_step2_more), 280)
        Step(3, AnnotatedString(stringResource(R.string.toob_connect_step3)), null, 350)
    }
    Box(
        Modifier
            .padding(start = 500.dp, top = 88.dp)
            .size(412.dp, 374.dp)
            .staggerIn(200, dy = 32f, durationMs = 650)
            .background(Color(0xFF111114), RoundedCornerShape(18.dp))
            .baked(key = "connectGlow") { drawRect(Brush.radialGradient(0f to Color(0x66E50914), 1f to Color(0x00E50914), center = Offset(size.width / 2f, size.height * 0.28f), radius = size.width * 0.42f)) }
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (code == ConnectCode.Failed) PageTitle(failed, 21f, align = TextAlign.Center) else {
                PageKicker(stringResource(R.string.toob_connect_your_code))
                Spacer(Modifier.height(14.dp))
                Box(Modifier.height(166.dp), contentAlignment = Alignment.Center) { if (code is ConnectCode.Ready) key(code.digits) { Digits(code.digits) } }
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WaitDots()
                    Text(waiting, color = Color(0xFFC9C9C9), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                }
            }
        }
    }
    PageButtons(actions, at, Modifier.align(Alignment.TopStart).padding(top = 454.dp).offset(x = 40.dp).staggerIn(420))
}

@Composable
private fun Digits(digits: String) {
    val rows = digits.chunked(3).chunked(2)
    val size = if (rows.size <= 2) 68f else 48f
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { r, groups ->
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                groups.forEachIndexed { g, group ->
                    Row { group.forEachIndexed { i, digit -> Digit(digit, size, r * 6 + g * 3 + i) } }
                }
            }
        }
    }
}

@Composable
private fun Digit(digit: Char, size: Float, index: Int) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 110L)
        shown.animateTo(1f, tween(420, easing = PageGlide))
    }
    Text(
        digit.toString(), color = Color.White, fontSize = size.sp, lineHeight = (size * 1.16f).sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false,
        style = androidx.tv.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        modifier = Modifier.graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 16.dp.toPx() },
    )
}

@Composable
private fun Step(number: Int, text: AnnotatedString, more: String?, delayMs: Int) {
    Row(Modifier.padding(top = 15.dp).staggerIn(delayMs), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(28.dp).background(AppColors.Accent.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
            Text(number.toString(), color = AccentLight, fontSize = 13.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        }
        Column(Modifier.widthIn(max = 380.dp).padding(top = 5.dp)) {
            Text(text, color = Color(0xFFE8E8E8), fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
            if (more != null) Text(more, color = Color(0xFF9A9AA0), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 1.dp))
        }
    }
}
