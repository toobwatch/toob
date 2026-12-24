package watch.toob.ios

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
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.ExperimentalResourceApi
import watch.toob.ios.res.Res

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

internal class AppInfo(val version: String, val openUrl: (String) -> Unit)

internal enum class SettingsPage { MAIN, SPONSOR, LANGUAGE }

@Composable
internal fun SettingsSheet(open: Boolean, tube: YouTube, store: Store, language: LanguageChoice, info: AppInfo, wide: Boolean, foot: Dp, onSignOut: () -> Unit, onSignIn: () -> Unit, onSupport: () -> Unit, onLicenses: () -> Unit, page: SettingsPage, onPage: (SettingsPage) -> Unit, onClose: () -> Unit) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(open) { if (open) onPage(SettingsPage.MAIN) }
    val features = LocalFeatures.current
    val dearrow = LocalDeArrow.current
    fun flip(key: String) {
        store.put(key, if (store.get(key) == "off") null else "off")
        tick++
    }
    Sheet(open, wide, foot, onClose = onClose) {
        key(tick, open) {}
        if (page == SettingsPage.SPONSOR) SponsorPage(store, tick, ::flip) { onPage(SettingsPage.MAIN) }
        else if (page == SettingsPage.LANGUAGE) LanguagePage(language) { onPage(SettingsPage.MAIN) }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 26.dp)) {
            item {
                Column(Modifier.padding(bottom = 14.dp)) {
                    Txt(tr("toob_settings_kicker", "TOOB").uppercase(), 11f, color = Faint, weight = 800, spacing = .18f)
                    Txt(tr("toob_settings_title"), 34f, Modifier.padding(top = 5.dp), weight = 900, spacing = -.055f)
                    Txt(tr("toob_settings_subtitle"), 14.5f, Modifier.padding(top = 3.dp), color = Dim)
                }
            }
            item { SettingRow(PhoneIcons.user, Color(0xFF4F8DFF), tr(if (tube.isSignedIn) "toob_sign_out" else "toob_signin_button"), 0) { onClose(); if (tube.isSignedIn) onSignOut() else onSignIn() } }
            item {
                val name = Words.names.getValue(language.code)
                SettingRow(PhoneIcons.globe, Color(0xFFA78BFA), tr("toob_language"), 1, sub = if (language.chosen == null) "${tr("toob_quality_auto")} · $name" else name) { onPage(SettingsPage.LANGUAGE) }
            }
            item {
                val height = remember(tick) { store.get("quality")?.toIntOrNull() ?: 0 }
                SettingRow(PhoneIcons.play, Color(0xFFFF6B6B), tr("toob_btn_quality"), 2, value = if (height == 0) tr("toob_quality_auto") else "${height}p") {
                    val steps = listOf(0, 1080, 720, 480, 360)
                    store.put("quality", steps[(steps.indexOf(height) + 1) % steps.size].toString())
                    tick++
                }
            }
            item {
                val count = remember(tick) { store.skippedKinds().size }
                SettingRow(PhoneIcons.shield, Color(0xFF34D399), "SponsorBlock", 3, sub = if (count == 0) tr("toob_off") else tr("toob_sponsor_some", count, SegmentKinds.size)) { onPage(SettingsPage.SPONSOR) }
            }
            if (dearrow != null) item { SettingRow(PhoneIcons.target, Color(0xFFF97316), "DeArrow", 4, sub = tr("toob_dearrow_sub"), checked = dearrow.enabled) { dearrow.change(!dearrow.enabled) } }
            item { val on = remember(tick) { store.get("autoplay") != "off" }; SettingRow(PhoneIcons.next, Color(0xFF2DD4BF), tr("toob_next_up"), 5, checked = on) { flip("autoplay") } }
            item { val on = remember(tick) { store.get("stats") != "off" }; SettingRow(PhoneIcons.clock, Color(0xFFF08A4B), tr("toob_send_stats"), 6, checked = on) { flip("stats") } }
            if (features.feedback) item { SettingRow(PhoneIcons.comment, Color(0xFF4AA8FF), tr("toob_feedback"), 7) { info.openUrl("https://toob.watch/feedback?v=${info.version}&d=ios") } }
            item { SettingRow(PhoneIcons.info, Color(0xFF9AA0A6), tr("toob_licenses"), 8, value = info.version, onClick = onLicenses) }
            if (features.support) item {
                Row(
                    Modifier.padding(top = 18.dp).fillMaxWidth().press(.97f, onClick = onSupport).background(Color.White, RoundedCornerShape(24.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Cup(48.dp)
                    Column(Modifier.weight(1f)) {
                        Txt(tr("toob_support_title"), 17f, weight = 900, color = Ink, spacing = -.03f)
                        Txt(tr("toob_support_description"), 13f, Modifier.padding(top = 3.dp), color = Color(0xFF55555C), lines = 3, line = 1.35f, weight = 600)
                    }
                    Glyph(PhoneIcons.right, 19.dp, Ink)
                }
            }
        }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, color: Color, title: String, index: Int, value: String? = null, checked: Boolean? = null, sub: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.staggerIn(80 + index * 35, dy = 30f).fillMaxWidth().press(.98f, checked = checked, onClick = onClick).heightIn(min = 60.dp).padding(vertical = if (sub != null) 8.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp),
    ) {
        Box(Modifier.size(40.dp).background(color.copy(alpha = .22f).compositeOver(Color(0xFF0B0B0B)), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Glyph(icon, 21.dp, color) }
        Column(Modifier.weight(1f)) {
            Txt(title, 16.5f, weight = 700, spacing = -.015f, lines = 2, line = 1.15f)
            if (sub != null) Txt(sub, 13f, Modifier.padding(top = 2.dp), color = Dim, lines = 3, line = 1.3f)
        }
        if (value != null) Txt(value, 14f, color = Dim, weight = 600)
        if (checked != null) Toggle(checked) else Glyph(PhoneIcons.right, 18.dp, Color.White.copy(alpha = .4f))
    }
}

@Composable
private fun PageHead(title: String, onBack: () -> Unit) {
    Row(Modifier.press(.96f, onClick = onBack).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Glyph(PhoneIcons.left, 20.dp, Color.White.copy(alpha = .8f), label = tr("toob_back"))
        Txt(tr("toob_settings_title"), 14.5f, color = Color.White.copy(alpha = .8f), weight = 700)
    }
    Txt(title, 30f, Modifier.padding(top = 6.dp), weight = 900, lines = 2, line = 1.08f, spacing = -.05f)
}

@Composable
private fun LanguagePage(language: LanguageChoice, onBack: () -> Unit) {
    val names = remember { Words.names.toList() }
    val list = rememberLazyListState(remember { (names.indexOfFirst { it.first == language.chosen } - 2).coerceAtLeast(0) })
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 12.dp)) { PageHead(tr("toob_language"), onBack) }
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 26.dp)) {
            item { LanguageRow(tr("toob_quality_auto"), language.chosen == null, note = Words.names[language.system]) { language.choose(null) } }
            item { Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .1f))) }
            items(names) { (code, name) -> LanguageRow(name, code == language.chosen) { language.choose(code) } }
        }
    }
}

@Composable
private fun LanguageRow(title: String, on: Boolean, note: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().semantics { selected = on }.press(.985f, onClick = onClick)
            .background(if (on) Color.White.copy(alpha = .1f) else Color.Transparent, RoundedCornerShape(16.dp)).heightIn(min = 54.dp).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Txt(title, 16f, Modifier.weight(1f), weight = if (on) 800 else 650, lines = 2, line = 1.3f)
        if (note != null) Txt(note, 14f, color = Dim, weight = 600)
        if (on) Glyph(PhoneIcons.check, 21.dp, AppColors.Accent)
    }
}

@Composable
private fun SponsorPage(store: Store, tick: Int, flip: (String) -> Unit, onBack: () -> Unit) {
    val on = remember(tick) { store.sponsorOn() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 26.dp)) {
        item {
            Column {
                PageHead("SponsorBlock", onBack)
                Txt(tr("toob_sponsor_choose"), 14.5f, Modifier.padding(top = 3.dp, bottom = 10.dp), color = Dim, lines = 3, line = 1.35f)
            }
        }
        item { SettingRow(PhoneIcons.shield, Color(0xFF34D399), "SponsorBlock", 0, checked = on) { flip("sponsor") } }
        item { Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .1f))) }
        items(SegmentKinds.entries.toList()) { (category, kind) ->
            val checked = remember(tick) { store.kindOn(category) }
            Row(
                Modifier.fillMaxWidth().graphicsLayer { alpha = if (on) 1f else .35f }
                    .then(if (on) Modifier.press(.98f, checked = checked) { flip("sponsor-$category") } else Modifier.toggleable(checked, enabled = false, role = Role.Switch) {})
                    .heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp),
            ) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(14.dp).background(kind.color, CircleShape)) }
                Txt(tr(kind.key), 16f, Modifier.weight(1f), weight = 700, spacing = -.015f, lines = 2, line = 1.15f)
                Toggle(checked)
            }
        }
        item { Txt(tr("toob_sponsor_colors"), 13f, Modifier.padding(top = 14.dp), color = Faint, lines = 4, line = 1.4f) }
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
private fun Cup(size: Dp) {
    Box(Modifier.size(size).background(Brush.linearGradient(listOf(Color(0xFFD99055), Color(0xFFA84B08))), RoundedCornerShape(size * .31f)), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.cup, size * .52f) }
}

@Composable
internal fun SupportSheet(open: Boolean, info: AppInfo, wide: Boolean, foot: Dp, onClose: () -> Unit) {
    Sheet(open, wide, foot, tall = false, onClose = onClose) {
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 28.dp)) {
            Cup(68.dp)
            Txt(tr("toob_support_title"), 32f, Modifier.padding(top = 20.dp), weight = 900, spacing = -.055f, lines = 2, line = 1.05f)
            Txt(tr("toob_support_body"), 15.5f, Modifier.padding(top = 10.dp), color = Dim, lines = 8, line = 1.5f)
            WhiteButton("ko-fi.com/toobwatch", PhoneIcons.cup, Modifier.padding(top = 24.dp)) { info.openUrl("https://ko-fi.com/toobwatch") }
        }
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun LicensesSheet(open: Boolean, wide: Boolean, foot: Dp, onClose: () -> Unit) {
    var parts by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(open) { if (open && parts.isEmpty()) parts = Res.readBytes("files/licenses.txt").decodeToString().split("\n\n").filter { it.isNotBlank() } }
    Sheet(open, wide, foot, onClose = onClose) {
        Txt(tr("toob_licenses"), 25f, Modifier.padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 12.dp), weight = 900, lines = 2, line = 1.08f, spacing = -.045f)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp)) {
            itemsIndexed(parts) { _, part -> Txt(part.trim(), 13f, Modifier.padding(bottom = 12.dp), color = Color.White.copy(alpha = .82f), lines = 400, line = 1.5f) }
        }
    }
}

@Composable
internal fun SignInSheet(reason: Ask?, wide: Boolean, foot: Dp, onSignIn: () -> Unit, onClose: () -> Unit) {
    var last by remember { mutableStateOf<Ask?>(null) }
    if (reason != null) last = reason
    val shown = last ?: return
    Sheet(reason != null, wide, foot, tall = false, onClose = onClose) {
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val icon = when (shown) { Ask.LIKE -> PhoneIcons.like; Ask.DISLIKE -> PhoneIcons.dislike; Ask.SUBSCRIBE -> PhoneIcons.user; Ask.LATER -> PhoneIcons.clock; Ask.COMMENT -> PhoneIcons.comment }
            Box(Modifier.size(56.dp).background(AppColors.Accent.copy(alpha = .16f), CircleShape), contentAlignment = Alignment.Center) { Glyph(icon, 26.dp, Color(0xFFFF5A5F)) }
            Txt(tr(when (shown) { Ask.LIKE -> "toob_ask_like"; Ask.DISLIKE -> "toob_ask_dislike"; Ask.SUBSCRIBE -> "toob_ask_subscribe"; Ask.LATER -> "toob_ask_later"; Ask.COMMENT -> "toob_ask_comment" }), 21f, Modifier.padding(top = 16.dp), weight = 800, lines = 3, line = 1.24f, spacing = -.03f, align = TextAlign.Center)
            Txt(tr("toob_ask_body"), 14f, Modifier.padding(top = 8.dp), color = Dim, lines = 4, line = 1.43f, align = TextAlign.Center)
            Box(Modifier.padding(top = 22.dp).fillMaxWidth().press(.97f, onClick = onSignIn).height(50.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { Txt(tr("toob_signin_button"), 16f, weight = 700, color = Ink) }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().press(.97f, onClick = onClose).height(50.dp), contentAlignment = Alignment.Center) { Txt(tr("toob_not_now"), 16f, weight = 700) }
        }
    }
}

@Composable
internal fun MenuSheet(menu: Menu?, wide: Boolean, foot: Dp, onClose: () -> Unit) {
    var last by remember { mutableStateOf<Menu?>(null) }
    if (menu != null) last = menu
    val shown = last ?: return
    Sheet(menu != null, wide, foot, tall = false, onClose = onClose) {
        Row(Modifier.padding(start = if (shown.back != null) 8.dp else 22.dp, end = 22.dp, top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            shown.back?.let { back -> Box(Modifier.press(.86f, onClick = back).size(44.dp), contentAlignment = Alignment.Center) { Glyph(PhoneIcons.left, 24.dp, label = tr("toob_back")) } }
            Txt(shown.title, 25f, Modifier.weight(1f).padding(start = if (shown.back != null) 6.dp else 0.dp), weight = 900, lines = 2, line = 1.08f, spacing = -.045f)
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 18.dp)) {
            itemsIndexed(shown.rows) { _, row ->
                Row(
                    Modifier.fillMaxWidth().press(.985f, onClick = row.onClick)
                        .background(if (row.selected) Color.White.copy(alpha = .1f) else Color.Transparent, RoundedCornerShape(16.dp)).heightIn(min = 54.dp).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Txt(row.title, 16f, Modifier.weight(1f), weight = if (row.selected) 800 else 650, lines = 3, line = 1.3f)
                    (row.live?.invoke() ?: row.note)?.let { Txt(it, 14f, color = Dim, weight = 600, tabular = true) }
                    if (row.selected) Glyph(PhoneIcons.check, 21.dp, AppColors.Accent) else if (row.drill) Glyph(PhoneIcons.right, 17.dp, Color.White.copy(alpha = .4f))
                }
            }
        }
    }
}

@Composable
internal fun SignInPage(title: String, tube: YouTube, info: AppInfo, m: PageMetrics, onSignedIn: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var code by remember { mutableStateOf<DeviceCode?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        failed = false
        code = null
        runCatching {
            val fresh = tube.requestCode()
            code = fresh
            tube.awaitSignIn(fresh)
        }.fold({ onSignedIn() }, { if (it is kotlinx.coroutines.CancellationException) throw it; failed = true })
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
        Txt(tr("toob_signin_title"), 40f, Modifier.padding(top = 10.dp).staggerIn(60), weight = 900, lines = 3, line = 1f, spacing = -.06f)
        Txt(tr("toob_signin_needed", title), 16f, Modifier.padding(top = 14.dp).staggerIn(120), color = Dim, lines = 4, line = 1.45f)
        Step("1", tr("toob_phone_signin_step1"), 180)
        Step("2", tr("toob_phone_signin_step2"), 240)
        val current = code
        when {
            failed -> {
                Txt(tr("toob_signin_failed"), 18f, Modifier.padding(top = 28.dp), weight = 800)
                WhiteButton(tr("toob_retry"), modifier = Modifier.padding(top = 16.dp)) { attempt++ }
            }
            current != null -> {
                Row(Modifier.padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    key(current.code) { current.code.forEachIndexed { i, c -> Txt(c.toString(), 36f, Modifier.staggerIn(i * 60, dy = 50f, durationMs = 700), weight = 900, tabular = true) } }
                }
                WhiteButton(tr("toob_phone_signin_open"), PhoneIcons.check, Modifier.padding(top = 26.dp)) { info.openUrl("https://youtube.com/qr/activate/${current.code.trim().replace(' ', '-')}") }
                Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val pulse = rememberPulseState(700)
                    Box(Modifier.size(8.dp).graphicsLayer { alpha = .3f + .7f * pulse.value }.background(AppColors.Accent, CircleShape))
                    Txt(tr("toob_signin_waiting"), 13.5f, color = Faint, weight = 600)
                }
            }
            else -> Txt(tr("toob_signin_requesting"), 15f, Modifier.padding(top = 30.dp), color = Faint, weight = 600)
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

internal class CommentsState(val videoId: String, val token: String?, val parent: Comment? = null) {
    val items = mutableStateListOf<Comment>()
    var next: String? = null
    var loading by mutableStateOf(true)
    var busy = false

    suspend fun load(tube: YouTube) {
        if (busy) return
        busy = true
        val page = runCatching { tube.comments(videoId, if (items.isEmpty()) token else next) }.getOrNull()
        val known = items.mapTo(HashSet()) { it.id }
        page?.items?.filter { known.add(it.id) }?.let { items += it }
        next = page?.next
        loading = false
        busy = false
    }
}

@Composable
internal fun CommentsSheet(stack: MutableList<CommentsState>, tube: YouTube, wide: Boolean, foot: Dp, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var last by remember { mutableStateOf<CommentsState?>(null) }
    val top = stack.lastOrNull()
    if (top != null) last = top
    val level = last ?: return
    LaunchedEffect(level) { if (level.items.isEmpty()) level.load(tube) }
    Sheet(top != null, wide, foot, onClose = onClose) {
        val replies = level.parent != null
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (replies) RoundButton(PhoneIcons.left, tr("toob_back"), 40.dp, 20.dp, fill = Color.White.copy(alpha = .1f)) { stack.removeAt(stack.lastIndex) }
            Txt(tr(if (replies) "toob_comments_replies_title" else "toob_comments_title"), 27f, Modifier.weight(1f), weight = 900, spacing = -.05f)
            RoundButton(PhoneIcons.close, tr("toob_support_close"), 40.dp, 18.dp, fill = Color.White.copy(alpha = .1f), onClick = onClose)
        }
        key(level) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                level.parent?.let { parent -> item(key = "parent") { CommentRow(parent, null) } }
                if (level.items.isEmpty()) item(key = "none") {
                    if (level.loading) Txt(tr("toob_comments_loading"), 15f, Modifier.padding(top = 30.dp), color = Faint, weight = 600)
                    else Notice(tr("toob_comments_none_title"), tr("toob_comments_none_body"), null, Modifier.padding(top = 60.dp))
                }
                itemsIndexed(level.items, key = { _, c -> c.id }) { i, comment ->
                    NearEnd(i, level.items.size) { if (level.next != null) scope.launch { level.load(tube) } }
                    Box(Modifier.padding(start = if (replies) 18.dp else 0.dp)) {
                        CommentRow(comment, if (comment.repliesToken != null && !replies) ({ stack.add(CommentsState(level.videoId, comment.repliesToken, comment)) }) else null)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRow(comment: Comment, onReplies: (() -> Unit)?) {
    var open by remember(comment.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(comment.photoUrl, comment.author.removePrefix("@"), 36.dp)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(comment.author, 13f, Modifier.weight(1f, fill = false), weight = 800)
                Txt(comment.date, 12f, color = Faint)
            }
            Box(Modifier.press(1f) { open = !open }) { Txt(comment.text, 14.5f, Modifier.padding(top = 4.dp), color = Color.White.copy(alpha = .9f), lines = if (open) 200 else 6, line = 1.45f) }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                comment.likes?.let {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Glyph(PhoneIcons.like, 16.dp, Dim)
                        Txt(it, 12.5f, color = Dim, weight = 700, tabular = true)
                    }
                }
                if (onReplies != null) Row(Modifier.press(.95f, onClick = onReplies), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Glyph(PhoneIcons.comment, 16.dp, Color(0xFF7DB0FF))
                    Txt("${tr("toob_comments_replies_title")} ${comment.replies.orEmpty()}".trim(), 12.5f, color = Color(0xFF7DB0FF), weight = 800)
                }
            }
        }
    }
}

@Composable
internal fun Messages(remote: Remote, top: Dp) {
    var message by remember { mutableStateOf<RemoteMessage?>(null) }
    LaunchedEffect(remote.version) {
        if (message?.id != remote.nextMessage()?.id) message = null
        if (message == null) delay(2_500)
        while (true) {
            val next = remote.nextMessage() ?: break
            message = next
            if (next.modal) while (message != null) delay(200) else delay(10_000)
            remote.markSeen(next)
            message = null
            delay(2_500)
        }
    }
    var last by remember { mutableStateOf<RemoteMessage?>(null) }
    if (message != null) last = message
    val shown = last ?: return
    val color = when (shown.level) { "warn" -> Color(0xFFF5A524); "crit" -> AppColors.Accent; else -> Color(0xFF4C8DFF) }
    if (shown.modal) AnimatedVisibility(message != null, enter = fadeIn(tween(300)), exit = fadeOut(tween(220))) {
        Box(Modifier.fillMaxSize().background(Color(0xCC000000)).press(1f) {}, contentAlignment = Alignment.Center) {
            Column(Modifier.padding(28.dp).widthIn(max = 420.dp).staggerIn(0, dy = 50f).background(Color(0xFF16161A), RoundedCornerShape(28.dp)).padding(26.dp)) {
                Box(Modifier.size(38.dp, 5.dp).background(color, CircleShape))
                Txt(shown.title, 26f, Modifier.padding(top = 16.dp), weight = 900, lines = 3, line = 1.1f, spacing = -.045f)
                Txt(shown.text, 15.5f, Modifier.padding(top = 10.dp), color = Dim, lines = 12, line = 1.5f)
                WhiteButton("OK", modifier = Modifier.padding(top = 22.dp), height = 46.dp) { message = null }
            }
        }
    } else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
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

@Composable
internal fun Blocked(message: String, onUpdate: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Ink).drawBehind { drawRect(Brush.radialGradient(listOf(Color(0x8CE50914), Color.Transparent), Offset(size.width * .1f, size.height), size.width * 1.2f)) },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(horizontal = 32.dp).widthIn(max = 460.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(Modifier.staggerIn(0))
            Txt(tr("toob_blocked_title"), 34f, Modifier.padding(top = 30.dp).staggerIn(80), weight = 900, lines = 3, line = 1.05f, spacing = -.055f, align = TextAlign.Center)
            Txt(message.ifBlank { tr("toob_blocked_body") }, 16f, Modifier.padding(top = 12.dp).staggerIn(160), color = Dim, lines = 8, line = 1.5f, align = TextAlign.Center)
            WhiteButton("toob.watch", modifier = Modifier.padding(top = 28.dp).staggerIn(240), onClick = onUpdate)
        }
    }
}
