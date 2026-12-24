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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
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
import watch.toob.tv.redesign.ui.appLanguage
import watch.toob.tv.redesign.ui.loadErrorText
import watch.toob.tv.redesign.ui.rememberPulseState
import watch.toob.tv.redesign.ui.staggerIn
import watch.toob.tv.redesign.ui.styleFor
import watch.toob.common.R as CR

private val Scrim = Color(0xBD040306)

@Composable
internal fun Sheet(
    open: Boolean, wide: Boolean, foot: Dp, tall: Boolean = true, glow: Color = AppColors.Accent, scrim: Color = Scrim, from: Dp? = null, radius: Dp = 28.dp,
    onClose: () -> Unit, head: (@Composable () -> Unit)? = null, content: @Composable () -> Unit,
) = CompositionLocalProvider(LocalDensity provides LocalDensity.current.run { Density(density, fontScale.coerceAtMost(1.5f)) }) {
    val scope = rememberCoroutineScope()
    val pull = remember { Animatable(0f) }
    val tint = animateColorAsState(glow, tween(500), label = "glow")
    LaunchedEffect(open) { if (open) pull.snapTo(0f) }
    AnimatedVisibility(open, enter = fadeIn(tween(400)), exit = fadeOut(tween(300))) {
        Box(Modifier.fillMaxSize().background(scrim).press(1f, onClick = onClose))
    }
    val status = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    val above = if (wide) 0.dp else from ?: maxOf(36.dp, status + 8.dp)
    BoxWithConstraints(Modifier.fillMaxSize().padding(top = above), contentAlignment = if (wide) Alignment.CenterEnd else Alignment.BottomCenter) {
        val panel = if (maxWidth < 960.dp) 420.dp else 520.dp
        AnimatedVisibility(
            open,
            enter = if (wide) slideInHorizontally(tween(550, easing = Ease)) { it + 240 } else slideInVertically(tween(550, easing = Ease)) { it + 240 },
            exit = if (wide) slideOutHorizontally(tween(320, easing = Ease)) { it + 240 } else slideOutVertically(tween(320, easing = Ease)) { it + 240 },
        ) {
            val shape = if (wide) RoundedCornerShape(topStart = radius, bottomStart = radius) else RoundedCornerShape(topStart = radius, topEnd = radius)
            val drag = Modifier.draggable(
                rememberDraggableState { d -> scope.launch { pull.snapTo((pull.value + d).coerceAtLeast(0f)) } }, Orientation.Vertical,
                onDragStopped = { v -> if (pull.value > 360f || v > 1600f) onClose() else scope.launch { pull.animateTo(0f, spring(.75f, 380f)) } },
            )
            Column(
                Modifier
                    .then(if (wide) Modifier.width(panel).fillMaxHeight() else if (tall) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                    .graphicsLayer { translationY = pull.value }
                    .sheetHalo({ tint.value }, wide)
                    .clip(shape)
                    .background(SheetBack)
                    .sheetLight({ tint.value }, radius, wide)
                    .press(1f) {}
                    .padding(bottom = foot)
            ) {
                if (wide) {
                    Spacer(Modifier.height(maxOf(24.dp, status + 12.dp)))
                    head?.invoke()
                } else Column(Modifier.fillMaxWidth().then(drag)) {
                    Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(38.dp, 4.dp).background(Color.White.copy(alpha = .35f), CircleShape)) }
                    head?.invoke()
                }
                content()
            }
        }
    }
}

@Composable
internal fun CloseSpot(onClose: () -> Unit) {
    RoundButton(PhoneIcons.close, stringResource(R.string.toob_support_close), 44.dp, 20.dp, fill = Color.White.copy(alpha = .1f), onClick = onClose)
}

@Composable
internal fun SettingsSheet(open: Boolean, settings: SettingsRepository, wide: Boolean, foot: Dp, supportShown: Boolean, onSupport: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    Sheet(open, wide, foot, onClose = onClose, head = {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LogoTile(52.dp, 15.dp)
            Column(Modifier.weight(1f)) {
                Txt(stringResource(R.string.toob_settings_kicker, "TOOB").uppercase(), 11f, color = Color(0xFFB9B4C0), weight = 800, spacing = .18f)
                Txt(stringResource(R.string.toob_settings_title), 28f, Modifier.padding(top = 2.dp), weight = 900, spacing = -.045f)
            }
            CloseSpot(onClose)
        }
    }) {
        val language = appLanguage()
        val categories = remember(language) { settings.categories() }
        val support = supportShown && remember { Remote.isEnabled("support") }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 22.dp)) {
            if (categories.isEmpty()) item(key = "none") { Notice(stringResource(R.string.toob_settings_none), null, null, Modifier.padding(top = 60.dp)) }
            itemsIndexed(categories, key = { _, c -> c.id }) { i, category ->
                val style = remember(category.title) { styleFor(context, category.title, i) }
                SheetRow(style.color, style.icon, category.title, style.description, index = i) { settings.open(category) }
            }
            if (support) item(key = "support") {
                Row(
                    Modifier.padding(start = 6.dp, end = 6.dp, top = 14.dp).fillMaxWidth().press(.97f, onClick = onSupport).background(Color.White, RoundedCornerShape(22.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SymbolTile(Color(0xFFC96A1E), PhoneIcons.cup, 48.dp, 15.dp)
                    Column(Modifier.weight(1f)) {
                        Txt(stringResource(R.string.toob_support_title), 16.5f, weight = 900, color = Ink, spacing = -.03f)
                        Txt(stringResource(R.string.toob_support_description), 12.5f, Modifier.padding(top = 3.dp), color = Color(0xFF55555C), lines = 3, line = 1.35f, weight = 600)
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
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 28.dp)) {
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
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val icon = when (shown) { Ask.LIKE -> PhoneIcons.like; Ask.DISLIKE -> PhoneIcons.dislike; Ask.LATER -> PhoneIcons.clock; Ask.PLAYLIST -> NavIcons.list; Ask.COMMENT -> PhoneIcons.comment }
            Box(Modifier.size(56.dp).background(AppColors.Accent.copy(alpha = .16f), CircleShape), contentAlignment = Alignment.Center) { Glyph(icon, 26.dp, Color(0xFFFF5A5F)) }
            Txt(stringResource(when (shown) { Ask.LIKE -> R.string.toob_ask_like; Ask.DISLIKE -> R.string.toob_ask_dislike; Ask.LATER -> R.string.toob_ask_later; Ask.PLAYLIST -> R.string.toob_ask_playlist; Ask.COMMENT -> R.string.toob_ask_comment }), 21f, Modifier.padding(top = 16.dp), weight = 800, lines = 3, line = 1.24f, spacing = -.03f, align = TextAlign.Center)
            Txt(stringResource(R.string.toob_ask_body), 14f, Modifier.padding(top = 8.dp), color = Dim, lines = 4, line = 1.43f, align = TextAlign.Center)
            Box(Modifier.padding(top = 22.dp).fillMaxWidth().press(.97f, onClick = onSignIn).height(50.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { Txt(stringResource(R.string.toob_signin_button), 16f, weight = 700, color = Ink) }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().press(.97f, onClick = onClose).height(50.dp), contentAlignment = Alignment.Center) { Txt(stringResource(R.string.toob_not_now), 16f, weight = 700) }
        }
    }
}

@Composable
internal fun SignInPage(account: AccountRepository, m: PageMetrics, onSignedIn: () -> Unit) {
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
            .drawBehind { drawRect(Brush.radialGradient(listOf(Color(0x4DE50914), Color(0x00E50914)), Offset(size.width * .8f, 0f), size.width * .9f)) }
            .verticalScroll(rememberScrollState())
            .padding(start = m.side, end = m.side, top = m.top + 34.dp, bottom = m.bottom + 24.dp)
            .widthIn(max = 520.dp)
    ) {
        Txt(stringResource(R.string.toob_signin_kicker).uppercase(), 11.5f, Modifier.staggerIn(0), color = AppColors.Accent, weight = 800, spacing = .18f)
        Txt(stringResource(R.string.toob_signin_title), 40f, Modifier.padding(top = 10.dp).staggerIn(60), weight = 900, lines = 3, line = 1f, spacing = -.06f)
        Spacer(Modifier.height(8.dp))
        Step("1", stringResource(R.string.toob_phone_signin_step1), 140)
        Step("2", stringResource(R.string.toob_phone_signin_step2), 200)
        when (val s = state) {
            is SignInState.Code -> {
                val large = 36f * (1.15f / LocalDensity.current.fontScale).coerceAtMost(1f)
                Row(Modifier.padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    key(s.code) { s.code.forEachIndexed { i, c -> Txt(c.toString(), large, Modifier.staggerIn(i * 60, dy = 50f, durationMs = 700), weight = 900, tabular = true) } }
                }
                WhiteButton(stringResource(R.string.toob_phone_signin_open), PhoneIcons.check, Modifier.padding(top = 26.dp)) { open(context, s.qrUrl ?: "https://${s.url}") }
                Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val pulse = rememberPulseState(700)
                    Box(Modifier.size(8.dp).graphicsLayer { alpha = .3f + .7f * pulse.value }.background(AppColors.Accent, CircleShape))
                    Txt(stringResource(R.string.toob_signin_waiting), 13.5f, color = Faint, weight = 600)
                }
            }
            is SignInState.Failed -> {
                Txt(stringResource(R.string.toob_signin_failed), 18f, Modifier.padding(top = 28.dp), weight = 800, lines = 2, line = 1.25f)
                Txt(loadErrorText(R.string.toob_try_again_later), 14f, Modifier.padding(top = 6.dp), color = Dim, lines = 4, line = 1.4f)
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

internal object PhoneRequests {
    private var ask: Ask? = null

    fun askLater(reason: Ask) {
        ask = reason
    }

    fun takeAsk(): Ask? = ask.also { ask = null }
}

private const val LONG_QUESTION = 40

class MenuVideo(val title: String, val sub: String, val imageUrl: String?)

@Composable
internal fun PhoneDialog(state: DialogUiState, wide: Boolean, foot: Dp, video: (String) -> MenuVideo?, onActivate: (Int) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open = true }
    val closing = { open = false }
    LaunchedEffect(open) { if (!open && state.levels.isNotEmpty()) { delay(300); if (!open) onClose() } }
    val level = state.levels.lastOrNull()
    val root = state.levels.firstOrNull()?.title
    val about = remember(root) { root?.let(video) }
    val looks = remember { menuLooks(context) }
    val needsAccount = remember {
        listOf(
            CR.string.dialog_add_to_playlist to Ask.PLAYLIST, R.string.toob_more_playlist_add to Ask.PLAYLIST,
            CR.string.add_video_to_new_playlist to Ask.PLAYLIST,
        ).associate { (title, reason) -> context.getString(title).trim() to reason }
    }
    val account = remember { PhoneData() }
    fun activate(index: Int) {
        val row = state.levels.lastOrNull()?.rows?.getOrNull(index)
        val reason = if (row is DialogRow.Action) needsAccount[row.title.trim()] else null
        if (reason != null && !account.isSignedIn) {
            PhoneRequests.askLater(reason)
            closing()
        } else onActivate(index)
    }
    val own = remember(root) { root?.let { styleFor(context, it, 0) }?.takeIf { it.description != context.getString(R.string.toob_set_generic, root) } }
    val tint = if (about != null) rememberTint(about.imageUrl) else AppColors.Accent
    BackHandler { if (state.levels.size > 1) onBack() else closing() }
    val deep = state.levels.size > 1
    Sheet(open && level != null, wide, foot, tall = false, glow = tint, onClose = closing, head = {
        if (level != null) {
            if (!deep && about != null) VideoHeader(about.title, about.sub, about.imageUrl, tint, Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp))
            else Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                if (deep) RoundButton(PhoneIcons.left, stringResource(R.string.toob_back), 44.dp, 20.dp, fill = Color.White.copy(alpha = .1f), onClick = onBack)
                else if (own != null) SymbolTile(own.color, own.icon, 46.dp, 14.dp)
                Column(Modifier.weight(1f)) {
                    if (level.breadcrumb.isNotBlank()) Txt(level.breadcrumb, 12f, color = SheetDim, weight = 700)
                    if (level.kind == LevelKind.CONFIRM && level.title.length > LONG_QUESTION) Txt(level.title, 17f, Modifier.padding(top = 2.dp), weight = 700, lines = 12, line = 1.35f, spacing = -.01f)
                    else Txt(softBreaks(level.title), headSize(level.title, 23f), Modifier.padding(top = 2.dp), weight = 900, lines = 3, line = 1.1f, spacing = -.04f)
                }
                CloseSpot(closing)
            }
        }
    }) {
        AnimatedContent(
            state.levels.size to level?.id,
            transitionSpec = {
                val deeper = targetState.first >= initialState.first
                (fadeIn(tween(260)) + slideInHorizontally(tween(420, easing = Ease)) { if (deeper) it / 5 else -it / 5 }) togetherWith fadeOut(tween(140))
            },
            label = "level",
        ) { (_, id) ->
            val shown = state.levels.firstOrNull { it.id == id }
            if (shown != null) DialogPage(shown, looks, ::activate) else Spacer(Modifier.height(1.dp))
        }
    }
}

@Composable
private fun DialogPage(level: DialogLevel, looks: (String) -> MenuLook?, onActivate: (Int) -> Unit) {
    if (level.kind == LevelKind.TEXT) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            level.text.split("\n\n").forEach { part -> Txt(part, 14f, Modifier.padding(bottom = 12.dp), color = Color.White.copy(alpha = .84f), lines = 4000, line = 1.5f) }
        }
        return
    }
    val rows = level.rows
    val list = rememberLazyListState((level.initialFocus - 2).coerceAtLeast(0))
    val known = remember(level.id) { level.kind == LevelKind.LIST && level.rows.any { it !is DialogRow.Switch && looks(it.title) != null } }
    LazyColumn(Modifier.fillMaxWidth(), list, contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 22.dp)) {
        if (rows.isEmpty()) item(key = "none") { Notice(stringResource(R.string.toob_settings_none), null, null, Modifier.padding(vertical = 40.dp)) }
        itemsIndexed(rows) { i, row ->
            if (known) {
                val look = remember(row.title) { looks(row.title) ?: PlainLook }
                SheetRow(
                    look.color, look.icon, row.title, row.description, value = (row as? DialogRow.Drill)?.value,
                    toggle = (row as? DialogRow.Switch)?.checked ?: (row as? DialogRow.Check)?.checked, arrow = row is DialogRow.Drill, index = i,
                ) { onActivate(i) }
            } else DialogItem(row) { onActivate(i) }
        }
    }
}

@Composable
private fun DialogItem(row: DialogRow, onClick: () -> Unit) {
    val chosen = row is DialogRow.Choice && row.selected
    val value = (row as? DialogRow.Drill)?.value?.takeIf { it.isNotBlank() }
    val below = isTight(row.title) || isLong(value)
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                when (row) {
                    is DialogRow.Switch -> Modifier.switchable(row.checked)
                    is DialogRow.Check -> Modifier.switchable(row.checked)
                    is DialogRow.Choice -> Modifier.semantics { selected = row.selected; role = Role.RadioButton }
                    else -> Modifier
                }
            )
            .press(.985f, onClick = onClick)
            .background(if (chosen) AppColors.Accent.copy(alpha = .16f) else Color.Transparent, RoundedCornerShape(16.dp))
            .heightIn(min = 54.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        row.mark?.let { Box(Modifier.size(11.dp).background(Color(it), CircleShape)) }
        Column(Modifier.weight(1f)) {
            Txt(softBreaks(row.title), 15.5f, weight = if (chosen) 800 else 650, lines = if ('\n' in row.title) 6 else 4, line = 1.3f, color = if (row is DialogRow.Action && row.destructive) Color(0xFFFF6B6B) else Color.White)
            row.description?.takeIf { it.isNotBlank() }?.let { Txt(it, 12.5f, Modifier.padding(top = 3.dp), color = SheetDim, lines = 14, line = 1.4f) }
            if (value != null && below) Txt(value, 13f, Modifier.padding(top = 3.dp), color = Color(0xFFC6C1CC), weight = 600, lines = 2, line = 1.35f)
        }
        when (row) {
            is DialogRow.Drill -> {
                if (value != null && !below) Txt(value, 13.5f, Modifier.widthIn(max = 150.dp), color = Color(0xFFC6C1CC), weight = 600)
                Glyph(PhoneIcons.right, 18.dp, Color(0xFF77727F))
            }
            is DialogRow.Switch -> Toggle(row.checked)
            is DialogRow.Check -> Toggle(row.checked)
            is DialogRow.Choice -> if (row.selected) Glyph(PhoneIcons.check, 21.dp, Color(0xFFFF4A55))
            is DialogRow.Action -> Unit
        }
    }
}

@Composable
internal fun Toggle(on: Boolean) {
    val x = animateFloatAsState(if (on) 1f else 0f, spring(.62f, 480f), label = "toggle")
    val bg by animateColorAsState(if (on) AppColors.Accent else Color.White.copy(alpha = .2f), tween(220), label = "toggleC")
    Box(Modifier.size(48.dp, 28.dp).drawBehind { oval(AppColors.Accent, .5f * x.value.coerceIn(0f, 1f), center, size.width * .8f, size.height * .95f) }.background(bg, CircleShape).padding(3.dp)) {
        Box(Modifier.size(22.dp).graphicsLayer { translationX = 20.dp.toPx() * x.value }.background(Color.White, CircleShape))
    }
}

@Composable
internal fun PhoneComments(
    state: DialogUiState, wide: Boolean, foot: Dp, from: Dp?, tintUrl: String?, onReplies: (CommentsLevel, CommentCard) -> Unit, onLike: (CommentsLevel, CommentCard) -> Unit,
    onNearEnd: (CommentsLevel) -> Unit, onBack: () -> Unit, onClose: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open = true }
    LaunchedEffect(open) { if (!open && state.comments.isNotEmpty()) { delay(300); if (!open) onClose() } }
    val level = state.comments.lastOrNull()
    val replies = state.comments.size > 1
    val closing = { open = false }
    val lists = remember { HashMap<Long, LazyListState>() }
    BackHandler { if (replies) onBack() else closing() }
    val scrim = if (wide) Color(0x59000000) else if (from != null) Color.Transparent else Scrim
    Sheet(open && level != null, wide, foot, glow = rememberTint(tintUrl), scrim = scrim, from = from, radius = 22.dp, onClose = closing, head = {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (replies) RoundButton(PhoneIcons.left, stringResource(R.string.toob_back), 44.dp, 20.dp, fill = Color.White.copy(alpha = .1f), onClick = onBack)
            Txt(stringResource(if (replies) R.string.toob_comments_replies_title else R.string.toob_comments_title), 23f, Modifier.weight(1f), weight = 900, spacing = -.04f)
            CloseSpot(closing)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .09f)))
    }) {
        if (level == null) return@Sheet
        key(level.id) {
            LazyColumn(Modifier.fillMaxSize(), lists.getOrPut(level.id) { LazyListState() }, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                level.parent?.let { parent -> item(key = "parent") { Comment(parent, null, null) } }
                if (level.items.isEmpty()) item(key = "none") {
                    if (level.loading) CommentsLoading()
                    else Notice(stringResource(R.string.toob_comments_none_title), stringResource(R.string.toob_comments_none_body), null, Modifier.padding(top = 40.dp))
                }
                itemsIndexed(level.items, key = { _, c -> c.id }) { i, card ->
                    NearEnd(i, level.items.size) { onNearEnd(level) }
                    Box(Modifier.padding(start = if (replies) 18.dp else 0.dp)) { Comment(card, { onLike(level, card) }, if (card.replies != null) ({ onReplies(level, card) }) else null) }
                }
                if (level.loadingMore) item(key = "more") { Txt(stringResource(R.string.toob_comments_loading_more), 13.5f, color = SheetDim, weight = 600) }
            }
        }
    }
}

@Composable
private fun CommentsLoading() {
    val pulse = rememberPulseState(900)
    val tone = Color.White.copy(alpha = .1f)
    Column(Modifier.graphicsLayer { alpha = .45f + .4f * pulse.value }, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        repeat(5) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(42.dp).background(tone, CircleShape))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(.4f).height(11.dp).background(tone, CircleShape))
                    Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(12.dp).background(tone, CircleShape))
                    Box(Modifier.padding(top = 8.dp).fillMaxWidth(.7f).height(12.dp).background(tone, CircleShape))
                }
            }
        }
    }
}

private val Rings = listOf(0xFFFF4A55, 0xFF7DB0FF, 0xFFF5A524, 0xFF34D399, 0xFFC084FC, 0xFF22D3EE).map { Color(it) }

@Composable
private fun Comment(card: CommentCard, onLike: (() -> Unit)?, onReplies: (() -> Unit)?) {
    var open by rememberSaveable(card.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(42.dp).border(1.5.dp, Rings[Math.floorMod(card.author.hashCode(), Rings.size)], CircleShape), contentAlignment = Alignment.Center) { Avatar(card.photoUrl, card.author.removePrefix("@"), 36.dp) }
        Column(Modifier.weight(1f)) {
            Txt(listOf(card.author, card.date).filter { it.isNotBlank() }.joinToString(" · "), 12f, weight = 600, color = SheetDim)
            Box(Modifier.press(1f) { open = !open }) { Txt(card.text, 14f, Modifier.padding(top = 4.dp), color = Color.White.copy(alpha = .94f), lines = if (open) 200 else 6, line = 1.45f) }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                val tone = if (card.liked) Color(0xFFFF4A55) else SheetDim
                Row(Modifier.then(if (onLike != null) Modifier.press(.9f, onClick = onLike).semantics { selected = card.liked } else Modifier).height(44.dp).widthIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Glyph(PhoneIcons.like, 17.dp, tone, label = stringResource(R.string.toob_like))
                    card.likes?.let { Txt(it, 12.5f, color = tone, weight = 700, tabular = true) }
                }
                if (onReplies != null) Row(Modifier.press(.95f, onClick = onReplies).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(card.replies?.takeIf { text -> text.any { it.isLetter() } } ?: "${stringResource(R.string.toob_comments_replies_title)} ${card.replies.orEmpty()}".trim(), 12.5f, color = Color(0xFF7DB0FF), weight = 800)
                }
            }
        }
    }
}
