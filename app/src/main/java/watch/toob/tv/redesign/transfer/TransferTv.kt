@file:OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)

package watch.toob.tv.redesign.transfer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalTextStyle
import androidx.tv.material3.Text
import watch.toob.common.transfer.TransferDevice
import watch.toob.common.transfer.TransferSection
import watch.toob.common.transfer.TransferState
import watch.toob.tv.R
import watch.toob.tv.redesign.ui.AccentLight
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.BigSign
import watch.toob.tv.redesign.ui.FitHeight
import watch.toob.tv.redesign.ui.KeyPage
import watch.toob.tv.redesign.ui.OwnIcons
import watch.toob.tv.redesign.ui.PageAction
import watch.toob.tv.redesign.ui.PageButtons
import watch.toob.tv.redesign.ui.PageIcons
import watch.toob.tv.redesign.ui.PageKicker
import watch.toob.tv.redesign.ui.PageText
import watch.toob.tv.redesign.ui.PageTitle
import watch.toob.tv.redesign.ui.QrImage
import watch.toob.tv.redesign.ui.Success
import watch.toob.tv.redesign.ui.SuccessLight
import watch.toob.tv.redesign.ui.WaitDots
import watch.toob.tv.redesign.ui.buttonKey
import watch.toob.tv.redesign.ui.isEnter
import watch.toob.tv.redesign.ui.spokenText
import watch.toob.tv.redesign.ui.staggerIn

private val Cool = Color(0xFF1C4A66)
private val CardBack = Color.White.copy(alpha = 0.06f)
private val CardEdge = Color.White.copy(alpha = 0.12f)
private val CardPop = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)
private const val DELETE = 9
private const val ZERO = 10
private const val CLOSE = 11
private const val DOTS = 9

private class PageKeys(val actions: List<PageAction>, val spoken: String)

@Composable
internal fun TransferTv(flow: TransferFlow, signedIn: Boolean) {
    val step = flow.step
    val state = flow.state
    val mode = "$step/" + if (step == TransferStep.RECEIVE || step == TransferStep.SEND) state.javaClass.simpleName else ""
    var at by remember(mode) { mutableIntStateOf(0) }
    var pad by remember(step) { mutableIntStateOf(4) }
    var card by remember { mutableIntStateOf(0) }
    val page = pageKeys(flow, step, state, signedIn)
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", stringResource(R.string.toob_key_delete), "0", stringResource(R.string.toob_cancel))
    val cards = listOf(R.string.toob_transfer_get, R.string.toob_transfer_give).map { stringResource(it) }
    val glow = when {
        step == TransferStep.START || step == TransferStep.ENTER || step == TransferStep.CONFIRM -> Cool
        state is TransferState.Done -> Success
        state is TransferState.Failed -> AppColors.Accent
        else -> Cool
    }

    fun onKey(k: Key): Boolean = when (step) {
        TransferStep.START -> when {
            k == Key.DirectionLeft -> { card = 0; true }
            k == Key.DirectionRight -> { card = 1; true }
            k.isEnter() -> { if (card == 0) flow.receive() else flow.enter(); true }
            else -> k == Key.DirectionUp || k == Key.DirectionDown
        }
        TransferStep.ENTER -> codeKey(flow, k, pad) { pad = it }
        else -> buttonKey(k, at, page.actions) { at = it }
    }

    fun speak(): String = when (step) {
        TransferStep.START -> spokenText(cards[card], page.spoken)
        TransferStep.ENTER -> spokenText(keys[pad], flow.digits.toList().joinToString(" "), page.spoken)
        else -> spokenText(page.actions.getOrNull(at)?.label, page.spoken)
    }

    BackHandler(onBack = flow::back)
    KeyPage(glow, ::speak, ::onKey) {
        key(mode) {
            when (step) {
                TransferStep.START -> StartTv(card)
                TransferStep.ENTER -> EnterTv(flow, pad)
                TransferStep.CONFIRM -> MessageTv(PageIcons.send, AppColors.Accent.copy(alpha = 0.22f), AccentLight, confirmTitle(flow), stringResource(R.string.toob_transfer_ask_text), page.actions, at)
                else -> when (state) {
                    is TransferState.Waiting -> ReceiveTv(state, page.actions, at)
                    TransferState.Preparing, TransferState.Searching -> SearchTv(flow, page.actions, at)
                    is TransferState.Running -> RunningTv(flow, state, page.actions, at)
                    is TransferState.Done -> MessageTv(PageIcons.check, Success, Color.White, doneTitle(flow), page.spoken.substringAfter("\n"), page.actions, at)
                    is TransferState.Failed -> {
                        val problem = problemOf(state.error, flow.wasReceiving)
                        MessageTv(problem.icon, AppColors.Accent.copy(alpha = 0.22f), AccentLight, stringResource(problem.title), stringResource(problem.text), page.actions, at)
                    }
                }
            }
        }
    }
}

@Composable
private fun confirmTitle(flow: TransferFlow): String = flow.link?.name?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.toob_transfer_ask, it) } ?: stringResource(R.string.toob_transfer_ask_plain)

@Composable
private fun doneTitle(flow: TransferFlow): String = stringResource(if (flow.wasReceiving) R.string.toob_transfer_done else R.string.toob_done)

@Composable
private fun pageKeys(flow: TransferFlow, step: TransferStep, state: TransferState, signedIn: Boolean): PageKeys {
    val context = LocalContext.current
    val cancel = PageAction(stringResource(R.string.toob_cancel), flow::cancel)
    val home = PageAction(stringResource(R.string.toob_transfer_home), flow::home)
    return when (step) {
        TransferStep.START -> PageKeys(emptyList(), spokenText(stringResource(R.string.toob_transfer_title), stringResource(R.string.toob_transfer_wifi)))
        TransferStep.ENTER -> PageKeys(emptyList(), stringResource(if (flow.isWrong) R.string.toob_transfer_wrong else R.string.toob_transfer_enter_title))
        TransferStep.CONFIRM -> PageKeys(listOf(PageAction(stringResource(R.string.toob_transfer_now), flow::send), cancel), spokenText(confirmTitle(flow), stringResource(R.string.toob_transfer_ask_text)))
        else -> when (state) {
            is TransferState.Waiting -> PageKeys(listOf(cancel), spokenText(stringResource(R.string.toob_transfer_get_title), stringResource(R.string.toob_transfer_or_code), state.code.toList().joinToString(" ")))
            TransferState.Preparing -> PageKeys(listOf(cancel), stringResource(R.string.toob_transfer_preparing))
            TransferState.Searching -> PageKeys(listOf(cancel), stringResource(R.string.toob_transfer_searching))
            is TransferState.Running -> PageKeys(if (flow.canCancel) listOf(cancel) else emptyList(), spokenText(stringResource(R.string.toob_transfer_running), *state.finished.map { stringResource(nameOf(it)) }.toTypedArray()))
            is TransferState.Done -> {
                val sign = if (flow.wasReceiving && !signedIn) PageAction(stringResource(R.string.toob_signin_button), flow::signIn) else null
                PageKeys(listOfNotNull(home, sign), doneTitle(flow) + "\n" + doneText(context, state.counts, flow.wasReceiving, signedIn, tv = true))
            }
            is TransferState.Failed -> {
                val problem = problemOf(state.error, flow.wasReceiving)
                PageKeys(listOf(PageAction(stringResource(problem.button), flow::retry), cancel), spokenText(stringResource(problem.title), stringResource(problem.text)))
            }
        }
    }
}

private fun codeKey(flow: TransferFlow, k: Key, at: Int, select: (Int) -> Unit): Boolean {
    val typed = when (k.nativeKeyCode) {
        in 7..16 -> '0' + (k.nativeKeyCode - 7)
        in 144..153 -> '0' + (k.nativeKeyCode - 144)
        else -> null
    }
    when {
        typed != null -> flow.add(typed)
        k.nativeKeyCode == 67 -> flow.remove()
        k == Key.DirectionLeft -> if (at % 3 > 0) select(at - 1)
        k == Key.DirectionRight -> if (at % 3 < 2) select(at + 1)
        k == Key.DirectionUp -> if (at >= 3) select(at - 3)
        k == Key.DirectionDown -> if (at < 9) select(at + 3)
        k.isEnter() -> when (at) {
            DELETE -> flow.remove()
            CLOSE -> flow.cancel()
            ZERO -> flow.add('0')
            else -> flow.add('1' + at)
        }
        else -> return false
    }
    return true
}

@Composable
private fun BoxScope.Head(kicker: Int, title: Int, text: String) {
    FitHeight(Modifier.padding(start = 48.dp, top = 47.dp).width(864.dp).heightIn(max = 116.dp)) {
        PageKicker(stringResource(kicker), Modifier.staggerIn(0))
        PageTitle(stringResource(title), 32f, Modifier.padding(top = 4.dp).staggerIn(70))
        PageText(text, Modifier.padding(top = 7.dp).staggerIn(140))
    }
}

@Composable
private fun BoxScope.StartTv(card: Int) {
    Head(R.string.toob_transfer_kicker, R.string.toob_transfer_title, stringResource(R.string.toob_transfer_wifi))
    Row(Modifier.padding(start = 48.dp, top = 170.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        BigCard(PageIcons.fetch, stringResource(R.string.toob_transfer_get), stringResource(R.string.toob_transfer_get_tv), card == 0, 210)
        BigCard(PageIcons.send, stringResource(R.string.toob_transfer_give), stringResource(R.string.toob_transfer_give_tv), card == 1, 280)
    }
    Row(Modifier.padding(start = 48.dp, top = 380.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Listing(stringResource(R.string.toob_transfer_with), TransferSection.entries.map { stringResource(nameOf(it)) }, PageIcons.check, SuccessLight, Color.White, 350)
        Listing(stringResource(R.string.toob_transfer_without), listOf(R.string.toob_signin_kicker, R.string.toob_transfer_passwords).map { stringResource(it) }, PageIcons.cross, AccentLight, Color(0xFFC9C9C9), 420)
    }
}

@Composable
private fun BigCard(icon: ImageVector, title: String, text: String, focused: Boolean, delayMs: Int) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(350, easing = CardPop), label = "bigCard")
    val light = f.value.coerceIn(0f, 1f)
    Box(
        Modifier
            .staggerIn(delayMs, dy = 32f, durationMs = 650)
            .graphicsLayer { val s = 1f + 0.035f * f.value; scaleX = s; scaleY = s }
            .size(424.dp, 175.dp)
            .background(lerp(Color(0xFF131619), Color.White, light), RoundedCornerShape(18.dp))
            .border(1.dp, Color.White.copy(alpha = 0.13f * (1f - light)), RoundedCornerShape(18.dp))
            .padding(horizontal = 27.dp, vertical = 21.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        FitHeight(Modifier.fillMaxWidth()) {
            Box(Modifier.size(50.dp).background(Brush.linearGradient(listOf(Color(0xFFFF2A35), Color(0xFFB00610))), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(27.dp))
            }
            PageTitle(title, 20f, Modifier.padding(top = 13.dp), color = lerp(Color.White, Color.Black, light))
            PageText(text, Modifier.padding(top = 5.dp), size = 13.5f, color = lerp(AppColors.TextSecondary, Color(0xFF55555C), light))
        }
    }
}

@Composable
private fun Listing(title: String, items: List<String>, icon: ImageVector, tint: Color, color: Color, delayMs: Int) {
    Box(
        Modifier
            .staggerIn(delayMs)
            .size(424.dp, 95.dp)
            .background(CardBack, RoundedCornerShape(14.dp))
            .border(1.dp, CardEdge, RoundedCornerShape(14.dp))
            .padding(horizontal = 21.dp, vertical = 15.dp),
    ) {
        FitHeight(Modifier.fillMaxWidth()) {
            PageKicker(title)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(17.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items.forEach { Mark(it, icon, tint, color) }
            }
        }
    }
}

@Composable
private fun Mark(text: String, icon: ImageVector, tint: Color, color: Color, size: Float = 14f) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
        Text(text, color = color, fontSize = size.sp, lineHeight = (size * 1.3f).sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BoxScope.ReceiveTv(state: TransferState.Waiting, actions: List<PageAction>, at: Int) {
    Head(R.string.toob_transfer_get, R.string.toob_transfer_get_title, stringResource(R.string.toob_transfer_get_text_tv))
    val link = state.link
    Box(Modifier.padding(start = 48.dp, top = 178.dp).staggerIn(210, dy = 32f, durationMs = 650).size(260.dp).background(Color.White, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        if (link != null) QrImage(link, Modifier.size(236.dp)) else WaitDots()
    }
    Column(Modifier.padding(start = 344.dp, top = 178.dp).width(268.dp)) {
        PageText(stringResource(R.string.toob_transfer_or_code), Modifier.staggerIn(280), size = 13f, color = Color(0xFFE8E8E8), weight = FontWeight.SemiBold)
        Row(Modifier.padding(top = 8.dp).staggerIn(350)) {
            state.code.forEachIndexed { i, digit ->
                if (i > 0) Spacer(Modifier.width(if (i == 3) 20.dp else 6.dp))
                Field(digit, 36.dp, 56.dp, 38f, active = false)
            }
        }
        val left by rememberLeft(state.endsAt)
        Row(Modifier.padding(top = 20.dp).staggerIn(420), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            PageText(stringResource(R.string.toob_transfer_valid), Modifier.weight(1f, fill = false), size = 12.5f)
            Text(clock(left), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
        }
        Bar(left / CODE_MS.toFloat(), 258.dp, 4.dp, Modifier.padding(top = 7.dp).staggerIn(420))
        PageButtons(actions, at, Modifier.padding(top = 26.dp).staggerIn(490))
    }
    Box(
        Modifier
            .padding(start = 640.dp, top = 178.dp)
            .staggerIn(420, dy = 32f, durationMs = 650)
            .size(272.dp, 260.dp)
            .background(CardBack, RoundedCornerShape(16.dp))
            .border(1.dp, CardEdge, RoundedCornerShape(16.dp))
            .padding(horizontal = 23.dp, vertical = 21.dp),
    ) {
        FitHeight(Modifier.fillMaxWidth()) {
            PageKicker(stringResource(R.string.toob_transfer_with), Modifier.padding(bottom = 6.dp))
            TransferSection.entries.forEach { Box(Modifier.padding(top = 9.dp)) { Mark(stringResource(nameOf(it)), PageIcons.check, SuccessLight, Color.White) } }
            Box(Modifier.padding(top = 17.dp, bottom = 11.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
            PageText(stringResource(R.string.toob_transfer_stays), size = 12f, weight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Field(digit: Char?, width: Dp, height: Dp, size: Float, active: Boolean) {
    Box(
        Modifier.size(width, height).background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp)).then(if (active) Modifier.border(1.5.dp, AppColors.Accent, RoundedCornerShape(8.dp)) else Modifier),
        contentAlignment = Alignment.Center,
    ) { if (digit != null) Text(digit.toString(), color = Color.White, fontSize = size.sp, lineHeight = (size * 1.15f).sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false) }
}

@Composable
private fun Bar(value: Float, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    val shown = animateFloatAsState(value.coerceIn(0f, 1f), tween(400, easing = LinearEasing), label = "transferBar")
    Box(modifier.size(width, height).background(Color.White.copy(alpha = 0.16f), CircleShape)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown.value).background(AppColors.Accent, CircleShape))
    }
}

@Composable
private fun BoxScope.EnterTv(flow: TransferFlow, pad: Int) {
    FitHeight(Modifier.padding(start = 48.dp, top = 47.dp).width(520.dp).heightIn(max = 140.dp)) {
        PageKicker(stringResource(R.string.toob_transfer_give), Modifier.staggerIn(0))
        PageTitle(stringResource(R.string.toob_transfer_enter_title), 32f, Modifier.padding(top = 4.dp).staggerIn(70))
        PageText(stringResource(R.string.toob_transfer_enter_text), Modifier.padding(top = 7.dp).staggerIn(140))
    }
    Row(Modifier.padding(start = 48.dp, top = 210.dp).staggerIn(210)) {
        repeat(TransferFlow.CODE_SIZE) { i ->
            if (i > 0) Spacer(Modifier.width(if (i == 3) 29.dp else 9.dp))
            Field(flow.digits.getOrNull(i), 60.dp, 80.dp, 48f, active = i == flow.digits.length)
        }
    }
    Column(Modifier.padding(start = 48.dp, top = 310.dp).width(520.dp).staggerIn(280)) {
        if (flow.isWrong) PageText(stringResource(R.string.toob_transfer_wrong), Modifier.padding(bottom = 8.dp), size = 14f, color = AccentLight, weight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(OwnIcons.lock, null, tint = AppColors.TextSecondary, modifier = Modifier.size(13.dp))
            PageText(stringResource(R.string.toob_transfer_never), size = 12.5f, weight = FontWeight.SemiBold)
        }
    }
    Column(Modifier.padding(start = 620.dp, top = 125.dp).staggerIn(200, dy = 32f, durationMs = 650), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(4) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(3) { col ->
                    val index = row * 3 + col
                    PadKey(index, index == pad)
                }
            }
        }
    }
}

@Composable
private fun PadKey(index: Int, focused: Boolean) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(260, easing = CardPop), label = "padKey")
    val light = f.value.coerceIn(0f, 1f)
    val color = lerp(Color.White, Color.Black, light)
    Box(
        Modifier
            .graphicsLayer { val s = 1f + 0.08f * f.value; scaleX = s; scaleY = s }
            .size(75.dp, 55.dp)
            .background(lerp(Color(0xFF1A1D20), Color.White, light), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when (index) {
            DELETE -> Icon(PageIcons.remove, null, tint = color, modifier = Modifier.size(20.dp))
            CLOSE -> Icon(PageIcons.cross, null, tint = color, modifier = Modifier.size(20.dp))
            else -> Text(if (index == ZERO) "0" else (index + 1).toString(), color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Devices(left: TransferDevice?, right: TransferDevice?, moving: Boolean) {
    val move = rememberInfiniteTransition(label = "travel")
    val at = move.animateFloat(0f, 1f, infiniteRepeatable(tween(1_600, easing = LinearEasing)), label = "travelAt")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        Device(left)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(DOTS) { i ->
                Box(
                    Modifier
                        .size(7.5.dp)
                        .graphicsLayer {
                            val v = ((at.value - i / DOTS.toFloat()) % 1f + 1f) % 1f
                            alpha = if (moving) 0.25f + 0.75f * (1f - v) else 0.4f
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                        .background(AppColors.Accent, CircleShape)
                )
            }
        }
        Device(right)
    }
}

@Composable
private fun Device(device: TransferDevice?) {
    Box(Modifier.size(75.dp).background(Color.White.copy(alpha = 0.09f), RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
        Icon(iconOf(device), null, tint = Color.White, modifier = Modifier.size(37.dp))
    }
}

@Composable
private fun BoxScope.SearchTv(flow: TransferFlow, actions: List<PageAction>, at: Int) {
    Column(Modifier.align(Alignment.Center).width(700.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (flow.wasReceiving) {
            WaitDots(size = 11.dp)
            PageTitle(stringResource(R.string.toob_transfer_preparing), 23f, Modifier.padding(top = 24.dp), TextAlign.Center)
        } else {
            Devices(flow.self, flow.link?.let { TransferDevice(it.kind, it.name) }, true)
            PageTitle(stringResource(R.string.toob_transfer_searching), 23f, Modifier.padding(top = 21.dp).staggerIn(70), TextAlign.Center)
            PageText(stringResource(R.string.toob_transfer_keep_open), Modifier.padding(top = 8.dp).staggerIn(140), align = TextAlign.Center)
        }
        PageButtons(actions, at, Modifier.padding(top = 20.dp).staggerIn(210))
    }
}

@Composable
private fun BoxScope.RunningTv(flow: TransferFlow, state: TransferState.Running, actions: List<PageAction>, at: Int) {
    Column(Modifier.align(Alignment.Center).width(860.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val other = state.other
        if (flow.wasReceiving) Devices(other, flow.self, true) else Devices(flow.self, other, true)
        PageTitle(stringResource(R.string.toob_transfer_running), 23f, Modifier.padding(top = 21.dp), TextAlign.Center)
        Bar(state.progress, 450.dp, 6.dp, Modifier.padding(top = 18.dp))
        FlowRow(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TransferSection.entries.forEach { Tick(stringResource(nameOf(it)), it in state.finished) }
        }
        Box(Modifier.padding(top = 20.dp).height(42.dp)) { PageButtons(actions, at) }
    }
}

@Composable
private fun Tick(text: String, done: Boolean) {
    val p = animateFloatAsState(if (done) 1f else 0f, tween(420, easing = CardPop), label = "tick")
    Row(
        Modifier.height(32.dp).background(Color.White.copy(alpha = if (done) 0.12f else 0.05f), CircleShape).padding(start = 11.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(14.dp).border(1.2.dp, Color(0xFF80808A), CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(14.dp).graphicsLayer { scaleX = p.value; scaleY = p.value }.background(Success, CircleShape), contentAlignment = Alignment.Center) { Icon(PageIcons.check, null, tint = Color.White, modifier = Modifier.size(9.dp)) }
        }
        Text(text, color = if (done) Color.White else Color(0xFF80808A), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun BoxScope.MessageTv(icon: ImageVector, color: Color, tint: Color, title: String, text: String, actions: List<PageAction>, at: Int) {
    Column(Modifier.align(Alignment.Center).widthIn(max = 720.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BigSign(icon, color, 76.dp, rings = false, tint = tint)
        PageTitle(title, 23f, Modifier.padding(top = 21.dp).staggerIn(140), TextAlign.Center)
        PageText(text, Modifier.padding(top = 8.dp).staggerIn(210), align = TextAlign.Center)
        PageButtons(actions, at, Modifier.padding(top = 22.dp).staggerIn(280))
    }
}
