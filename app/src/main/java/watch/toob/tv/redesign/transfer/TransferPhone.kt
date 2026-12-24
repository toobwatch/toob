package watch.toob.tv.redesign.transfer

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import watch.toob.common.transfer.TransferDevice
import watch.toob.common.transfer.TransferSection
import watch.toob.common.transfer.TransferState
import watch.toob.tv.R
import watch.toob.tv.redesign.phone.Chip
import watch.toob.tv.redesign.phone.Dim
import watch.toob.tv.redesign.phone.Glyph
import watch.toob.tv.redesign.phone.Ink
import watch.toob.tv.redesign.phone.LogoTile
import watch.toob.tv.redesign.phone.PhoneIcons
import watch.toob.tv.redesign.phone.Sheet
import watch.toob.tv.redesign.phone.SymbolTile
import watch.toob.tv.redesign.phone.Txt
import watch.toob.tv.redesign.phone.headSize
import watch.toob.tv.redesign.phone.press
import watch.toob.tv.redesign.phone.softBreaks
import watch.toob.tv.redesign.ui.AccentLight
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.BigSign
import watch.toob.tv.redesign.ui.PageIcons
import watch.toob.tv.redesign.ui.QrImage
import watch.toob.tv.redesign.ui.Success
import watch.toob.tv.redesign.ui.SuccessLight
import watch.toob.tv.redesign.ui.WaitDots
import watch.toob.tv.redesign.ui.staggerIn

private val Kicker = Color(0xFFB9B4C0)
private const val DOTS = 6
private val FULL_QR = 560.dp
private val SMALL_QR = 170.dp
private val FULL_RUN = 440.dp
private val LOW_PAGE = 290.dp
private val LOW_PAD = 330.dp
private val TITLE_ROOM = 150.dp

@Composable
internal fun TransferPhone(flow: TransferFlow, signedIn: Boolean) {
    val step = flow.step
    val state = flow.state
    val mode = "$step/" + if (step == TransferStep.RECEIVE || step == TransferStep.SEND) state.javaClass.simpleName else ""
    BackHandler(onBack = flow::back)
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceIn(0.9f, 1.4f))) {
        Box(Modifier.fillMaxSize().background(Ink)) {
            key(mode) {
                when (step) {
                    TransferStep.START -> StartPhone(flow)
                    TransferStep.ENTER -> EnterPhone(flow)
                    TransferStep.CONFIRM -> ConfirmPhone(flow)
                    else -> when (state) {
                        is TransferState.Waiting -> ReceivePhone(flow, state)
                        TransferState.Preparing, TransferState.Searching -> SearchPhone(flow)
                        is TransferState.Running -> RunningPhone(flow, state)
                        is TransferState.Done -> DonePhone(flow, state, signedIn)
                        is TransferState.Failed -> {
                            val problem = problemOf(state.error, flow.wasReceiving)
                            MessagePhone(problem.icon, AppColors.Accent.copy(alpha = 0.22f), AccentLight, stringResource(problem.title), stringResource(problem.text), flow::back) {
                                Wide(stringResource(problem.button), true, flow::retry)
                                Wide(stringResource(R.string.toob_cancel), null, flow::cancel)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Page(onBack: (() -> Unit)?, centered: Boolean = false, foot: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.(room: Dp) -> Unit) {
    val bars = WindowInsets.systemBars.asPaddingValues()
    val top = maxOf(bars.calculateTopPadding(), WindowInsets.displayCutout.asPaddingValues().calculateTopPadding())
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize().padding(top = top, bottom = bars.calculateBottomPadding() + 14.dp)) {
            if (onBack != null) Header(onBack)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val room = maxHeight
                Column(
                    Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().heightIn(min = room).padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                ) { content(room) }
            }
            if (foot != null) Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp), content = foot)
        }
    }
}

@Composable
private fun Header(onBack: () -> Unit, content: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 4.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.press(.86f, onClick = onBack).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back)) }
        content()
    }
}

@Composable
private fun Title(kicker: Int, title: Int, text: String?) {
    val shown = stringResource(title)
    Txt(stringResource(kicker).uppercase(), 11f, Modifier.staggerIn(0), color = Kicker, weight = 800, spacing = .18f, lines = 2)
    Txt(softBreaks(shown), headSize(shown, 30f), Modifier.padding(top = 6.dp).staggerIn(60), weight = 900, spacing = -.045f, lines = 3, line = 1.12f)
    if (text != null) Txt(text, 14.5f, Modifier.padding(top = 8.dp).staggerIn(120), color = Dim, lines = 8, line = 1.45f)
}

@Composable
private fun Wide(label: String, light: Boolean?, onClick: () -> Unit) {
    val back = when (light) { true -> Color.White; false -> Chip; null -> Color.Transparent }
    Box(
        Modifier.padding(top = 6.dp).fillMaxWidth().press(.97f, onClick = onClick).heightIn(min = 50.dp).background(back, CircleShape).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(label, 16f, Modifier.padding(vertical = 6.dp), weight = 700, color = if (light == true) Ink else Color.White, lines = 2, align = TextAlign.Center) }
}

@Composable
private fun StartPhone(flow: TransferFlow) {
    Page(flow::back) {
        Title(R.string.toob_transfer_kicker, R.string.toob_transfer_title, stringResource(R.string.toob_transfer_wifi))
        Choice(PageIcons.fetch, stringResource(R.string.toob_transfer_get), stringResource(R.string.toob_transfer_get_phone), Modifier.padding(top = 26.dp).staggerIn(180), flow::receive)
        Choice(PageIcons.send, stringResource(R.string.toob_transfer_give), stringResource(R.string.toob_transfer_give_phone), Modifier.padding(top = 14.dp).staggerIn(240)) { flow.enter() }
        Spacer(Modifier.weight(1f).heightIn(min = 26.dp))
        Column(
            Modifier.padding(top = 26.dp).staggerIn(300).fillMaxWidth().background(Color.White.copy(alpha = .05f), RoundedCornerShape(20.dp)).border(1.dp, Color.White.copy(alpha = .1f), RoundedCornerShape(20.dp)).padding(horizontal = 17.dp, vertical = 15.dp),
        ) {
            Txt(stringResource(R.string.toob_transfer_with).uppercase(), 11f, color = Kicker, weight = 800, spacing = .16f, lines = 2)
            TransferSection.entries.chunked(2).forEach { pair ->
                Row(Modifier.padding(top = 10.dp).fillMaxWidth()) {
                    pair.forEach { section ->
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Glyph(PageIcons.check, 16.dp, SuccessLight)
                            Txt(stringResource(nameOf(section)), 14.5f, weight = 700)
                        }
                    }
                }
            }
            Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .1f)))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Glyph(PageIcons.cross, 16.dp, AccentLight)
                Txt(stringResource(R.string.toob_transfer_stays), 12.5f, Modifier.weight(1f), color = Color(0xFFC6C1CC), weight = 600, lines = 3, line = 1.35f)
            }
        }
    }
}

@Composable
private fun Choice(icon: ImageVector, title: String, text: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().press(.975f, onClick = onClick).heightIn(min = 82.dp).background(Color(0xFF1D1D1F), RoundedCornerShape(22.dp)).border(1.dp, Color.White.copy(alpha = .1f), RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp),
    ) {
        SymbolTile(AppColors.Accent, icon, 48.dp, 15.dp)
        Column(Modifier.weight(1f)) {
            Txt(title, 17f, weight = 800, spacing = -.02f, lines = 2, line = 1.2f)
            Txt(text, 13f, Modifier.padding(top = 3.dp), color = Dim, lines = 3, line = 1.35f)
        }
        Glyph(PhoneIcons.right, 20.dp)
    }
}

@Composable
private fun ReceivePhone(flow: TransferFlow, state: TransferState.Waiting) {
    Page(flow::back, foot = { Wide(stringResource(R.string.toob_cancel), false, flow::cancel) }) { room ->
        val link = state.link
        if (room < FULL_QR) {
            val text = stringResource(R.string.toob_transfer_get_text_phone)
            if (room >= SMALL_QR + 100.dp) Title(R.string.toob_transfer_get, R.string.toob_transfer_get_title, text.takeIf { room >= SMALL_QR + 220.dp })
            Row(Modifier.padding(top = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
                val size = minOf(SMALL_QR, room - 32.dp, LocalConfiguration.current.screenWidthDp.dp - 194.dp).coerceAtLeast(110.dp)
                Box(Modifier.size(size).background(Color.White, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    if (link != null) QrImage(link, Modifier.size(size - 6.dp)) else WaitDots()
                }
                Column {
                    Fields(state.code.take(3), -1, size = 3)
                    Fields(state.code.drop(3), -1, Modifier.padding(top = 6.dp), size = 3)
                    Valid(state.endsAt, 132.dp)
                }
            }
            return@Page
        }
        Title(R.string.toob_transfer_get, R.string.toob_transfer_get_title, stringResource(R.string.toob_transfer_get_text_phone))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 20.dp).staggerIn(180).size(240.dp).background(Color.White, RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
                if (link != null) QrImage(link, Modifier.size(220.dp)) else WaitDots()
            }
            Txt(stringResource(R.string.toob_transfer_or_code_phone), 13.5f, Modifier.padding(top = 18.dp).staggerIn(240), color = Color(0xFFC6C1CC), weight = 600, lines = 2, align = TextAlign.Center)
            Fields(state.code, -1, Modifier.padding(top = 10.dp).staggerIn(300))
            Valid(state.endsAt, 240.dp)
        }
    }
}

@Composable
private fun Valid(endsAt: Long, width: Dp) {
    val left by rememberLeft(endsAt)
    Column(Modifier.padding(top = 14.dp).width(width), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Txt(stringResource(R.string.toob_transfer_valid), 12.5f, Modifier.weight(1f, fill = false), color = Dim, weight = 600)
            Txt(clock(left), 12.5f, weight = 800, tabular = true)
        }
        Bar(left / CODE_MS.toFloat(), Modifier.padding(top = 8.dp).fillMaxWidth().height(4.dp))
    }
}

@Composable
private fun Fields(code: String, active: Int, modifier: Modifier = Modifier, size: Int = TransferFlow.CODE_SIZE, height: Dp = 56.dp) {
    val steady = LocalDensity.current.run { Density(density, 1f) }
    CompositionLocalProvider(LocalDensity provides steady) {
        Row(modifier.clearAndSetSemantics { contentDescription = code.toList().joinToString(" ") }) {
            repeat(size) { i ->
                if (i > 0) Spacer(Modifier.width(if (i == 3) 20.dp else 6.dp))
                Box(
                    Modifier.size(40.dp, height).background(Color(0xFF272729), RoundedCornerShape(11.dp)).then(if (i == active) Modifier.border(2.dp, AppColors.Accent, RoundedCornerShape(11.dp)) else Modifier),
                    contentAlignment = Alignment.Center,
                ) { code.getOrNull(i)?.let { Txt(it.toString(), if (height < 56.dp) 24f else 30f, weight = 800, tabular = true) } }
            }
        }
    }
}

@Composable
private fun Bar(value: Float, modifier: Modifier) {
    val shown = animateFloatAsState(value.coerceIn(0f, 1f), tween(400, easing = LinearEasing), label = "transferBar")
    Box(modifier.background(Color.White.copy(alpha = .16f), CircleShape)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown.value).background(AppColors.Accent, CircleShape))
    }
}

@Composable
private fun EnterPhone(flow: TransferFlow) {
    val bars = WindowInsets.systemBars.asPaddingValues()
    val top = maxOf(bars.calculateTopPadding(), WindowInsets.displayCutout.asPaddingValues().calculateTopPadding())
    BoxWithConstraints(Modifier.fillMaxSize().padding(top = top, bottom = bars.calculateBottomPadding() + 14.dp), contentAlignment = Alignment.TopCenter) {
        val room = maxHeight - 48.dp
        val isLow = room < LOW_PAD
        val scale = LocalDensity.current.fontScale
        val isRoomy = room >= 420.dp + 220.dp * scale
        val gap = if (room < 420.dp) 6.dp else 10.dp
        val key = if (isLow) ((room - 80.dp) / 2).coerceIn(34.dp, 50.dp)
        else ((room - 56.dp - 28.dp - TITLE_ROOM * scale) / 4 - gap).coerceIn(38.dp, 58.dp)
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize()) {
            Header(flow::cancel) {
                if (isLow && flow.isWrong) Wrong(Modifier.weight(1f), 12f / scale, 3)
                else if (isLow) Txt(stringResource(R.string.toob_transfer_enter_title), 16f / scale, Modifier.weight(1f), weight = 800)
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                if (!isLow) {
                    Spacer(Modifier.height(12.dp))
                    Title(R.string.toob_transfer_give, R.string.toob_transfer_enter_title, stringResource(R.string.toob_transfer_enter_text_phone))
                }
                if (isRoomy) Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Fields(flow.digits, flow.digits.length)
                    if (flow.isWrong) Wrong(Modifier.padding(top = 16.dp), 14f, 4)
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!isRoomy) Fields(flow.digits, flow.digits.length, Modifier.padding(top = if (isLow) 0.dp else 10.dp), height = if (isLow) 40.dp else 56.dp)
                if (flow.isWrong && !isLow && !isRoomy) Wrong(Modifier.padding(top = 10.dp), 14f, 4)
                Pad(flow, if (isLow) listOf("12345<", "67890 ") else listOf("123", "456", "789", " 0<"), key, gap, Modifier.padding(top = if (isLow) 8.dp else 16.dp))
            }
        }
    }
}

@Composable
private fun Wrong(modifier: Modifier, size: Float, lines: Int) = Txt(
    stringResource(R.string.toob_transfer_wrong), size, modifier.semantics { liveRegion = LiveRegionMode.Assertive },
    color = AccentLight, weight = 700, lines = lines, line = 1.25f, align = TextAlign.Center,
)

@Composable
private fun Pad(flow: TransferFlow, rows: List<String>, height: Dp, gap: Dp, modifier: Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { sign ->
                    if (sign == ' ') Spacer(Modifier.weight(1f)) else Box(
                        Modifier.weight(1f).press(.94f) { if (sign == '<') flow.remove() else flow.add(sign) }.height(height).background(Chip, RoundedCornerShape(minOf(18.dp, height / 3))),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sign == '<') Glyph(PageIcons.remove, 23.dp, label = stringResource(R.string.toob_key_delete)) else Txt(sign.toString(), if (height < 44.dp) 19f else 23f, weight = 700)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmPhone(flow: TransferFlow) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open = true }
    val link = flow.link ?: return
    val bars = WindowInsets.systemBars.asPaddingValues()
    Box(Modifier.fillMaxSize().padding(start = 12.dp, top = bars.calculateTopPadding() + 8.dp)) { LogoTile(44.dp, 13.dp) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Sheet(open, maxWidth >= 700.dp, bars.calculateBottomPadding(), tall = false, onClose = flow::cancel) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).background(AppColors.Accent.copy(alpha = .18f), CircleShape), contentAlignment = Alignment.Center) { Glyph(iconOf(TransferDevice(link.kind, link.name)), 32.dp, AccentLight) }
                val title = if (link.name.isBlank()) stringResource(R.string.toob_transfer_ask_plain) else stringResource(R.string.toob_transfer_ask, link.name)
                Txt(softBreaks(title), 23f, Modifier.padding(top = 18.dp), weight = 800, lines = 4, line = 1.2f, spacing = -.03f, align = TextAlign.Center)
                Txt(stringResource(R.string.toob_transfer_ask_text), 14.5f, Modifier.padding(top = 9.dp, bottom = 14.dp), color = Dim, lines = 7, line = 1.45f, align = TextAlign.Center)
                Wide(stringResource(R.string.toob_transfer_now), true, flow::send)
                Wide(stringResource(R.string.toob_cancel), null, flow::cancel)
            }
        }
    }
}

@Composable
private fun Devices(left: TransferDevice?, right: TransferDevice?) {
    val move = rememberInfiniteTransition(label = "travel")
    val at = move.animateFloat(0f, 1f, infiniteRepeatable(tween(1_600, easing = LinearEasing)), label = "travelAt")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Device(left)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(DOTS) { i ->
                Box(Modifier.size(8.dp).graphicsLayer { alpha = 1f - .75f * (((at.value - i / DOTS.toFloat()) % 1f + 1f) % 1f) }.background(AppColors.Accent, CircleShape))
            }
        }
        Device(right)
    }
}

@Composable
private fun Device(device: TransferDevice?) {
    Box(Modifier.size(84.dp).background(Color(0xFF232325), RoundedCornerShape(25.dp)), contentAlignment = Alignment.Center) { Glyph(iconOf(device), 38.dp) }
}

@Composable
private fun ColumnScope.Center(size: Dp = 0.dp) = Spacer(Modifier.weight(1f).heightIn(min = size))

@Composable
private fun SearchPhone(flow: TransferFlow) {
    Page(null, centered = true, foot = { Wide(stringResource(R.string.toob_cancel), false, flow::cancel) }) { room ->
        Center()
        if (flow.wasReceiving) {
            WaitDots(size = 11.dp)
            Headline(stringResource(R.string.toob_transfer_preparing), 26.dp)
        } else {
            if (room >= LOW_PAGE) Devices(flow.self, flow.link?.let { TransferDevice(it.kind, it.name) })
            Headline(stringResource(R.string.toob_transfer_searching), if (room >= LOW_PAGE) 30.dp else 0.dp)
            Txt(stringResource(R.string.toob_transfer_keep_open), 14.5f, Modifier.padding(top = 9.dp), color = Dim, lines = 4, line = 1.45f, align = TextAlign.Center)
        }
        Center(if (room >= LOW_PAGE) 40.dp else 0.dp)
        Center()
    }
}

@Composable
private fun Headline(text: String, top: Dp) {
    Txt(softBreaks(text), headSize(text, 24f, 16), Modifier.padding(top = top).semantics { liveRegion = LiveRegionMode.Polite }, weight = 800, spacing = -.035f, lines = 3, line = 1.18f, align = TextAlign.Center)
}

@Composable
private fun RunningPhone(flow: TransferFlow, state: TransferState.Running) {
    Page(null, centered = true, foot = { if (flow.canCancel) Wide(stringResource(R.string.toob_cancel), false, flow::cancel) else Spacer(Modifier.height(56.dp)) }) { room ->
        val isFull = room >= FULL_RUN
        Center()
        if (isFull) {
            if (flow.wasReceiving) Devices(state.other, flow.self) else Devices(flow.self, state.other)
        }
        Headline(stringResource(R.string.toob_transfer_running), if (isFull) 30.dp else 0.dp)
        Bar(state.progress, Modifier.padding(top = if (isFull) 20.dp else 12.dp).fillMaxWidth().height(6.dp))
        Column(Modifier.padding(top = if (isFull) 20.dp else 12.dp).fillMaxWidth().background(Color.White.copy(alpha = .05f), RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 6.dp)) {
            TransferSection.entries.forEach { section -> Tick(stringResource(nameOf(section)), section in state.finished) }
        }
        Center(if (isFull) 20.dp else 0.dp)
        Center()
    }
}

@Composable
private fun Tick(text: String, done: Boolean) {
    val p = animateFloatAsState(if (done) 1f else 0f, tween(380), label = "tick")
    Row(Modifier.heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(24.dp).border(2.dp, Color(0xFF6B6B70), CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(24.dp).graphicsLayer { scaleX = p.value; scaleY = p.value }.background(Success, CircleShape), contentAlignment = Alignment.Center) { Glyph(PageIcons.check, 15.dp) }
        }
        Txt(text, 15.5f, weight = 700, color = if (done) Color.White else Color(0xFF80808A))
    }
}

@Composable
private fun DonePhone(flow: TransferFlow, state: TransferState.Done, signedIn: Boolean) {
    val text = doneText(LocalContext.current, state.counts, flow.wasReceiving, signedIn, tv = false)
    MessagePhone(PageIcons.check, Success, Color.White, stringResource(if (flow.wasReceiving) R.string.toob_transfer_done else R.string.toob_done), text, null) {
        Wide(stringResource(R.string.toob_transfer_home), true, flow::home)
        if (flow.wasReceiving && !signedIn) Wide(stringResource(R.string.toob_signin_button), null, flow::signIn)
    }
}

@Composable
private fun MessagePhone(icon: ImageVector, color: Color, tint: Color, title: String, text: String, onBack: (() -> Unit)?, foot: @Composable ColumnScope.() -> Unit) {
    Page(onBack, centered = true, foot = foot) { room ->
        val isFull = room >= LOW_PAGE
        Center()
        if (room >= 170.dp) BigSign(icon, color, if (isFull) 74.dp else 44.dp, rings = false, tint = tint)
        Headline(title, if (isFull) 20.dp else if (room >= 170.dp) 10.dp else 0.dp)
        Txt(text, 14.5f, Modifier.padding(top = 10.dp).staggerIn(140), color = Dim, lines = 10, line = 1.45f, align = TextAlign.Center)
        Center(if (isFull) 40.dp else 0.dp)
        Center()
    }
}
