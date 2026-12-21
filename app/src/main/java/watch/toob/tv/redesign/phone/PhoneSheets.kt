package watch.toob.tv.redesign.phone

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import watch.toob.common.remote.Remote
import watch.toob.common.remote.RemoteMessage
import watch.toob.tv.R
import watch.toob.tv.redesign.data.AccountRepository
import watch.toob.tv.redesign.data.SettingsRepository
import watch.toob.tv.redesign.data.SignInState
import watch.toob.tv.redesign.dialog.CommentCard
import watch.toob.tv.redesign.dialog.CommentsLevel
import watch.toob.tv.redesign.dialog.DialogLevel
import watch.toob.tv.redesign.dialog.DialogRow
import watch.toob.tv.redesign.dialog.DialogUiState
import watch.toob.tv.redesign.dialog.LevelKind
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.BrandMark
import watch.toob.tv.redesign.ui.SupportLink
import watch.toob.tv.redesign.ui.staggerIn
import watch.toob.tv.redesign.ui.styleFor
import watch.toob.common.R as CR

@Composable
internal fun Sheet(open: Boolean, wide: Boolean, foot: Dp, tall: Boolean = true, onClose: () -> Unit, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val pull = remember { Animatable(0f) }
    LaunchedEffect(open) { if (open) pull.snapTo(0f) }
    AnimatedVisibility(open, enter = fadeIn(tween(400)), exit = fadeOut(tween(300))) {
        Box(Modifier.fillMaxSize().background(Color(0xB8000000)).press(1f, onClick = onClose))
    }
    Box(Modifier.fillMaxSize(), contentAlignment = if (wide) Alignment.CenterEnd else Alignment.BottomCenter) {
        AnimatedVisibility(
            open,
            enter = if (wide) slideInHorizontally(tween(550, easing = Ease)) { it } else slideInVertically(tween(550, easing = Ease)) { it },
            exit = if (wide) slideOutHorizontally(tween(320, easing = Ease)) { it } else slideOutVertically(tween(320, easing = Ease)) { it },
        ) {
            val shape = if (wide) RoundedCornerShape(topStart = 30.dp, bottomStart = 30.dp) else RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
            Column(
                Modifier
                    .then(if (wide) Modifier.width(520.dp).fillMaxHeight() else if (tall) Modifier.fillMaxWidth().fillMaxHeight(.86f) else Modifier.fillMaxWidth().heightIn(max = 760.dp))
                    .graphicsLayer { translationY = pull.value.coerceAtLeast(0f) }
                    .clip(shape)
                    .background(Color(0xFF0E0E10))
                    .press(1f) {}
                    .padding(bottom = foot)
            ) {
                if (!wide) Box(
                    Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .draggable(
                            rememberDraggableState { d -> scope.launch { pull.snapTo(pull.value + d) } }, Orientation.Vertical,
                            onDragStopped = { v -> if (pull.value > 360f || v > 1600f) onClose() else scope.launch { pull.animateTo(0f, spring(.75f, 380f)) } },
                        ),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(38.dp, 4.dp).background(Color.White.copy(alpha = .28f), CircleShape)) }
                else Spacer(Modifier.height(24.dp))
                content()
            }
        }
    }
}

@Composable
internal fun SettingsSheet(open: Boolean, settings: SettingsRepository, wide: Boolean, foot: Dp, onSupport: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    Sheet(open, wide, foot, onClose = onClose) {
        val categories = remember { settings.categories() }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 26.dp)) {
            item {
                Column(Modifier.padding(bottom = 14.dp)) {
                    Txt(stringResource(R.string.toob_settings_kicker, "TOOB").uppercase(), 11f, color = Faint, weight = 800, spacing = .18f)
                    Txt(stringResource(R.string.toob_settings_title), 34f, Modifier.padding(top = 5.dp), weight = 900, spacing = -.055f)
                    Txt(stringResource(R.string.toob_settings_subtitle), 14.5f, Modifier.padding(top = 3.dp), color = Dim)
                }
            }
            itemsIndexed(categories) { i, category ->
                val style = remember(category.title) { styleFor(context, category.title, i) }
                Row(
                    Modifier.staggerIn(80 + i.coerceAtMost(10) * 35, dy = 30f).fillMaxWidth().press(.98f) { settings.open(category) }.height(60.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp),
                ) {
                    val bright = Color.White.copy(alpha = .28f).compositeOver(style.color)
                    Box(Modifier.size(40.dp).background(style.color.copy(alpha = .22f).compositeOver(Color(0xFF0B0B0B)), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Glyph(style.icon, 21.dp, bright) }
                    Txt(category.title, 16.5f, Modifier.weight(1f), weight = 700, spacing = -.015f)
                    Glyph(PhoneIcons.right, 18.dp, Color.White.copy(alpha = .4f))
                }
            }
            if (Remote.isEnabled("support")) item {
                Row(
                    Modifier.padding(top = 18.dp).fillMaxWidth().press(.97f, onClick = onSupport).background(Color.White, RoundedCornerShape(24.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(48.dp).background(Brush.linearGradient(listOf(Color(0xFFD99055), Color(0xFFA84B08))), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.cup, 25.dp) }
                    Column(Modifier.weight(1f)) {
                        Txt(stringResource(R.string.toob_support_title), 17f, weight = 900, color = Ink, spacing = -.03f)
                        Txt(stringResource(R.string.toob_support_description), 13f, Modifier.padding(top = 3.dp), color = Color(0xFF55555C), lines = 3, line = 1.35f, weight = 600)
                    }
                    Glyph(PhoneIcons.right, 19.dp, Ink)
                }
            }
        }
    }
}

@Composable
internal fun SupportSheet(open: Boolean, wide: Boolean, foot: Dp, onClose: () -> Unit) {
    val context = LocalContext.current
    Sheet(open, wide, foot, tall = false, onClose = onClose) {
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 28.dp)) {
            Box(Modifier.size(68.dp).background(Brush.linearGradient(listOf(Color(0xFFD99055), Color(0xFFA84B08))), RoundedCornerShape(21.dp)), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.cup, 35.dp) }
            Txt(stringResource(R.string.toob_support_title), 32f, Modifier.padding(top = 20.dp), weight = 900, spacing = -.055f, lines = 2, line = 1.05f)
            Txt(stringResource(R.string.toob_support_body), 15.5f, Modifier.padding(top = 10.dp), color = Dim, lines = 8, line = 1.5f)
            WhiteButton(SupportLink.LABEL, PhoneIcons.cup, Modifier.padding(top = 24.dp)) { open(context, SupportLink.URL) }
        }
    }
}

private fun open(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
internal fun AskSheet(reason: Ask?, wide: Boolean, foot: Dp, onSignIn: () -> Unit, onClose: () -> Unit) {
    var last by remember { mutableStateOf<Ask?>(null) }
    if (reason != null) last = reason
    val shown = last ?: return
    Sheet(reason != null, wide, foot, tall = false, onClose = onClose) {
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val icon = when (shown) { Ask.LIKE -> PhoneIcons.like; Ask.DISLIKE -> PhoneIcons.dislike; Ask.SUBSCRIBE -> NavIcons.user; Ask.LATER -> PhoneIcons.clock; Ask.COMMENT -> PhoneIcons.comment }
            Box(Modifier.size(56.dp).background(AppColors.Accent.copy(alpha = .16f), CircleShape), contentAlignment = Alignment.Center) { Glyph(icon, 26.dp, Color(0xFFFF5A5F)) }
            Txt(stringResource(when (shown) { Ask.LIKE -> R.string.toob_ask_like; Ask.DISLIKE -> R.string.toob_ask_dislike; Ask.SUBSCRIBE -> R.string.toob_ask_subscribe; Ask.LATER -> R.string.toob_ask_later; Ask.COMMENT -> R.string.toob_ask_comment }), 21f, Modifier.padding(top = 16.dp), weight = 800, lines = 3, line = 1.24f, spacing = -.03f, align = TextAlign.Center)
            Txt(stringResource(R.string.toob_ask_body), 14f, Modifier.padding(top = 8.dp), color = Dim, lines = 4, line = 1.43f, align = TextAlign.Center)
            Box(Modifier.padding(top = 22.dp).fillMaxWidth().press(.97f, onClick = onSignIn).height(50.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { Txt(stringResource(R.string.toob_signin_button), 16f, weight = 700, color = Ink) }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().press(.97f, onClick = onClose).height(50.dp), contentAlignment = Alignment.Center) { Txt(stringResource(R.string.toob_not_now), 16f, weight = 700) }
        }
    }
}

@Composable
internal fun SignInPage(title: String, account: AccountRepository, m: PageMetrics, onSignedIn: () -> Unit) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<SignInState>(SignInState.Loading) }
    LaunchedEffect(attempt) {
        state = SignInState.Loading
        account.signIn().catch { state = SignInState.Failed("") }.collect {
            state = it
            if (it is SignInState.Success) onSignedIn()
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Brush.radialGradient(listOf(Color(0x4DE50914), Color.Transparent), Offset(size.width * .8f, 0f), size.width * .9f)) }
            .verticalScroll(rememberScrollState())
            .padding(start = m.side, end = m.side, top = m.top + 34.dp, bottom = m.bottom + 24.dp)
            .widthIn(max = 520.dp)
    ) {
        Txt(title.uppercase(), 11.5f, Modifier.staggerIn(0), color = AppColors.Accent, weight = 800, spacing = .18f)
        Txt(stringResource(R.string.toob_signin_title), 40f, Modifier.padding(top = 10.dp).staggerIn(60), weight = 900, lines = 3, line = 1f, spacing = -.06f)
        Txt(stringResource(R.string.toob_signin_needed, title), 16f, Modifier.padding(top = 14.dp).staggerIn(120), color = Dim, lines = 4, line = 1.45f)
        Step("1", stringResource(R.string.toob_phone_signin_step1), 180)
        Step("2", stringResource(R.string.toob_phone_signin_step2), 240)
        when (val s = state) {
            is SignInState.Code -> {
                Row(Modifier.padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    key(s.code) { s.code.forEachIndexed { i, c -> Txt(c.toString(), 36f, Modifier.staggerIn(i * 60, dy = 50f, durationMs = 700), weight = 900, tabular = true) } }
                }
                WhiteButton(stringResource(R.string.toob_phone_signin_open), PhoneIcons.check, Modifier.padding(top = 26.dp)) { open(context, s.qrUrl ?: "https://${s.url}") }
                Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val pulse = watch.toob.tv.redesign.ui.rememberPulseState(700)
                    Box(Modifier.size(8.dp).graphicsLayer { alpha = .3f + .7f * pulse.value }.background(AppColors.Accent, CircleShape))
                    Txt(stringResource(R.string.toob_signin_waiting), 13.5f, color = Faint, weight = 600)
                }
            }
            is SignInState.Failed -> {
                Txt(stringResource(R.string.toob_signin_failed), 18f, Modifier.padding(top = 28.dp), weight = 800)
                WhiteButton(stringResource(R.string.toob_retry), modifier = Modifier.padding(top = 16.dp)) { attempt++ }
            }
            else -> Txt(stringResource(R.string.toob_signin_requesting), 15f, Modifier.padding(top = 30.dp), color = Faint, weight = 600)
        }
    }
}

@Composable
private fun Step(number: String, text: String, delayMs: Int) {
    Row(Modifier.padding(top = 20.dp).staggerIn(delayMs), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).background(AppColors.Accent, CircleShape), contentAlignment = Alignment.Center) { Txt(number, 14f, weight = 900) }
        Txt(text, 15.5f, Modifier.weight(1f), weight = 600, lines = 3, line = 1.4f)
    }
}

@Composable
internal fun PhoneMessages(top: Dp, active: Boolean) {
    var message by remember { mutableStateOf<RemoteMessage?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, active) {
        if (!active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(2_500)
                val next = Remote.nextMessage() ?: continue
                message = next
                try {
                    if (next.modal) snapshotFlow { message }.first { it == null } else delay(10_000)
                    Remote.markSeen(next)
                } finally {
                    message = null
                }
            }
        }
    }
    var last by remember { mutableStateOf<RemoteMessage?>(null) }
    if (message != null) last = message
    val shown = last ?: return
    val color = when (shown.level) { "warn" -> Color(0xFFF5A524); "crit" -> AppColors.Accent; else -> Color(0xFF4C8DFF) }
    BackHandler(enabled = message?.modal == true) { message = null }
    if (shown.modal) {
        AnimatedVisibility(message != null, enter = fadeIn(tween(300)), exit = fadeOut(tween(220))) {
            Box(Modifier.fillMaxSize().background(Color(0xCC000000)).press(1f) {}, contentAlignment = Alignment.Center) {
                Column(Modifier.padding(28.dp).widthIn(max = 420.dp).staggerIn(0, dy = 50f).background(Color(0xFF16161A), RoundedCornerShape(28.dp)).padding(26.dp)) {
                    Box(Modifier.size(38.dp, 5.dp).background(color, CircleShape))
                    Txt(shown.title, 26f, Modifier.padding(top = 16.dp), weight = 900, lines = 3, line = 1.1f, spacing = -.045f)
                    Txt(shown.text, 15.5f, Modifier.padding(top = 10.dp), color = Dim, lines = 12, line = 1.5f)
                    WhiteButton("OK", modifier = Modifier.padding(top = 22.dp), height = 46.dp) { message = null }
                }
            }
        }
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            AnimatedVisibility(message != null, enter = slideInVertically(spring(.75f, 300f)) { -it * 2 }, exit = slideOutVertically(tween(300)) { -it * 2 }) {
                Row(
                    Modifier.padding(start = 12.dp, end = 12.dp, top = top + 8.dp).widthIn(max = 480.dp).fillMaxWidth().press(.98f) { message = null }
                        .background(Color(0xFA1B1B1F), RoundedCornerShape(20.dp)).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                ) {
                    Box(Modifier.padding(top = 5.dp).size(10.dp).background(color, CircleShape))
                    Column(Modifier.weight(1f)) {
                        Txt(shown.title, 15.5f, weight = 800, lines = 2, line = 1.2f)
                        Txt(shown.text, 13.5f, Modifier.padding(top = 4.dp), color = Dim, lines = 5, line = 1.4f)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PhoneBlocked(message: String, onUpdate: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Ink).drawBehind { drawRect(Brush.radialGradient(listOf(Color(0x8CE50914), Color.Transparent), Offset(size.width * .1f, size.height), size.width * 1.2f)) },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(horizontal = 32.dp).widthIn(max = 460.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(Modifier.staggerIn(0))
            Txt(stringResource(CR.string.toob_blocked_title), 34f, Modifier.padding(top = 30.dp).staggerIn(80), weight = 900, lines = 3, line = 1.05f, spacing = -.055f, align = TextAlign.Center)
            Txt(message.ifBlank { stringResource(CR.string.toob_blocked_body) }, 16f, Modifier.padding(top = 12.dp).staggerIn(160), color = Dim, lines = 8, line = 1.5f, align = TextAlign.Center)
            WhiteButton(stringResource(CR.string.check_for_updates), modifier = Modifier.padding(top = 28.dp).staggerIn(240), onClick = onUpdate)
        }
    }
}

@Composable
internal fun PhoneDialog(state: DialogUiState, wide: Boolean, foot: Dp, onActivate: (Int) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open = true }
    val closing = { open = false }
    LaunchedEffect(open) { if (!open && state.levels.isNotEmpty()) { delay(300); if (!open) onClose() } }
    val level = state.levels.lastOrNull()
    BackHandler { if (state.levels.size > 1) onBack() else closing() }
    Sheet(open && level != null, wide, foot, tall = false, onClose = closing) {
        AnimatedContent(
            state.levels.size to level?.id,
            transitionSpec = {
                val deeper = targetState.first >= initialState.first
                (fadeIn(tween(260)) + slideInHorizontally(tween(420, easing = Ease)) { if (deeper) it / 5 else -it / 5 }) togetherWith fadeOut(tween(140))
            },
            label = "level",
        ) { (_, id) ->
            val shown = state.levels.firstOrNull { it.id == id }
            if (shown != null) DialogPage(shown, deep = state.levels.size > 1, onActivate, onBack) else Spacer(Modifier.height(1.dp))
        }
    }
}

@Composable
private fun DialogPage(level: DialogLevel, deep: Boolean, onActivate: (Int) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (deep) RoundButton(PhoneIcons.left, stringResource(R.string.toob_back), 40.dp, 20.dp, fill = Color.White.copy(alpha = .1f), onClick = onBack)
            Column(Modifier.weight(1f)) {
                if (level.breadcrumb.isNotBlank()) Txt(level.breadcrumb, 12f, color = Faint, weight = 700)
                Txt(level.title, 25f, Modifier.padding(top = 2.dp), weight = 900, lines = 2, line = 1.08f, spacing = -.045f)
            }
        }
        if (level.kind == LevelKind.TEXT) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 24.dp)) {
                level.text.split("\n\n").forEach { part -> Txt(part, 14f, Modifier.padding(bottom = 12.dp), color = Color.White.copy(alpha = .84f), lines = 4000, line = 1.5f) }
            }
        } else {
            val list = rememberLazyListState((level.initialFocus - 2).coerceAtLeast(0))
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 580.dp), list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 18.dp)) {
                itemsIndexed(level.rows) { i, row -> DialogItem(row) { onActivate(i) } }
            }
        }
    }
}

@Composable
private fun DialogItem(row: DialogRow, onClick: () -> Unit) {
    val chosen = row is DialogRow.Choice && row.selected
    Row(
        Modifier
            .fillMaxWidth()
            .press(.985f, onClick = onClick)
            .background(if (chosen) Color.White.copy(alpha = .1f) else Color.Transparent, RoundedCornerShape(16.dp))
            .heightIn(min = 54.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Txt(row.title, 16f, weight = if (chosen) 800 else 650, lines = 4, line = 1.3f, color = if (row is DialogRow.Action && row.destructive) Color(0xFFFF6B6B) else Color.White)
            row.description?.takeIf { it.isNotBlank() }?.let { Txt(it, 13f, Modifier.padding(top = 3.dp), color = Faint, lines = 5, line = 1.4f) }
        }
        when (row) {
            is DialogRow.Drill -> {
                row.value?.takeIf { it.isNotBlank() }?.let { Txt(it, 14f, Modifier.widthIn(max = 150.dp), color = Dim, weight = 600) }
                Glyph(PhoneIcons.right, 17.dp, Color.White.copy(alpha = .4f))
            }
            is DialogRow.Switch -> Toggle(row.checked)
            is DialogRow.Check -> Toggle(row.checked)
            is DialogRow.Choice -> if (row.selected) Glyph(PhoneIcons.check, 21.dp, AppColors.Accent)
            is DialogRow.Action -> Unit
        }
    }
}

@Composable
internal fun Toggle(on: Boolean) {
    val x = animateFloatAsState(if (on) 1f else 0f, spring(.62f, 480f), label = "toggle")
    val bg by animateColorAsState(if (on) AppColors.Accent else Color.White.copy(alpha = .2f), tween(220), label = "toggleC")
    Box(Modifier.size(48.dp, 28.dp).background(bg, CircleShape).padding(3.dp)) {
        Box(Modifier.size(22.dp).graphicsLayer { translationX = 20.dp.toPx() * x.value }.background(Color.White, CircleShape))
    }
}

@Composable
internal fun PhoneComments(state: DialogUiState, wide: Boolean, foot: Dp, onReplies: (CommentsLevel, CommentCard) -> Unit, onLike: (CommentsLevel, CommentCard) -> Unit, onNearEnd: (CommentsLevel) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open = true }
    LaunchedEffect(open) { if (!open && state.comments.isNotEmpty()) { delay(300); if (!open) onClose() } }
    val level = state.comments.lastOrNull()
    val closing = { open = false }
    BackHandler { if (state.comments.size > 1) onBack() else closing() }
    Sheet(open && level != null, wide, foot, onClose = closing) {
        if (level == null) return@Sheet
        val replies = state.comments.size > 1
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (replies) RoundButton(PhoneIcons.left, stringResource(R.string.toob_back), 40.dp, 20.dp, fill = Color.White.copy(alpha = .1f), onClick = onBack)
            Txt(stringResource(if (replies) R.string.toob_comments_replies_title else R.string.toob_comments_title), 27f, Modifier.weight(1f), weight = 900, spacing = -.05f)
            RoundButton(PhoneIcons.close, stringResource(R.string.toob_support_close), 40.dp, 18.dp, fill = Color.White.copy(alpha = .1f), onClick = closing)
        }
        key(level.id) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                level.parent?.let { parent -> item(key = "parent") { Comment(parent, {}, null) } }
                if (level.items.isEmpty()) item(key = "none") {
                    if (level.loading) Txt(stringResource(R.string.toob_comments_loading), 15f, Modifier.padding(top = 30.dp), color = Faint, weight = 600)
                    else Notice(stringResource(R.string.toob_comments_none_title), stringResource(R.string.toob_comments_none_body), null, Modifier.padding(top = 60.dp))
                }
                itemsIndexed(level.items, key = { _, c -> c.id }) { i, card ->
                    NearEnd(i, level.items.size) { onNearEnd(level) }
                    Box(Modifier.padding(start = if (replies) 18.dp else 0.dp)) { Comment(card, { onLike(level, card) }, if (card.replies != null) ({ onReplies(level, card) }) else null) }
                }
                if (level.loadingMore) item(key = "more") { Txt(stringResource(R.string.toob_comments_loading_more), 13.5f, color = Faint, weight = 600) }
            }
        }
    }
}

@Composable
private fun Comment(card: CommentCard, onLike: () -> Unit, onReplies: (() -> Unit)?) {
    var open by remember(card.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(card.photoUrl, card.author.removePrefix("@"), 36.dp)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(card.author, 13f, Modifier.weight(1f, fill = false), weight = 800)
                Txt(card.date, 12f, color = Faint)
            }
            Box(Modifier.press(1f) { open = !open }) { Txt(card.text, 14.5f, Modifier.padding(top = 4.dp), color = Color.White.copy(alpha = .9f), lines = if (open) 200 else 6, line = 1.45f) }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.press(.9f, onClick = onLike), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Glyph(PhoneIcons.like, 16.dp, if (card.liked) AppColors.Accent else Dim)
                    card.likes?.let { Txt(it, 12.5f, color = Dim, weight = 700, tabular = true) }
                }
                if (onReplies != null) Row(Modifier.press(.95f, onClick = onReplies), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Glyph(PhoneIcons.comment, 16.dp, Color(0xFF7DB0FF))
                    Txt(card.replies?.takeIf { text -> text.any { it.isLetter() } } ?: "${stringResource(R.string.toob_comments_replies_title)} ${card.replies.orEmpty()}".trim(), 12.5f, color = Color(0xFF7DB0FF), weight = 800)
                }
            }
        }
    }
}
