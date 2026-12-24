package watch.toob.tv.redesign.phone

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import watch.toob.common.app.models.local.ChannelFace
import watch.toob.tv.R
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.OwnIcons
import watch.toob.tv.redesign.ui.PageIcons
import watch.toob.tv.redesign.ui.RemoteImage
import watch.toob.tv.redesign.ui.ambientColor
import watch.toob.tv.redesign.ui.drawLogoPart
import watch.toob.tv.redesign.ui.drawLogoPlay
import watch.toob.tv.redesign.ui.logoPlayCenter
import watch.toob.common.R as CR

internal val SheetBack = Color(0xFF100E13)
internal val SheetDim = Color(0xFFA9A4B0)
internal val Chip = Color(0xFF272727)
internal val Soft = Color(0xFF1B1B1B)
private val HotEdge = Color(0x99FF5A60)

internal object LookIcons {
    private fun icon(stroke: String?, fill: String? = null, width: Float = 1.9f): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
            if (fill != null) addPath(PathParser().parsePathString(fill).toNodes(), fill = SolidColor(Color.White))
            if (stroke != null) addPath(
                PathParser().parsePathString(stroke).toNodes(), stroke = SolidColor(Color.White),
                strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    private const val RING = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0"
    val phones = icon("M4 16v-4a8 8 0 0 1 16 0v4M4 15.5a2 2 0 0 1 2 -2h1.5v6.5H6a2 2 0 0 1 -2 -2zM20 15.5a2 2 0 0 0 -2 -2h-1.5v6.5H18a2 2 0 0 0 2 -2z")
    val share = icon("M13.5 4.5 21 11.5l-7.5 7v-4.2C8 14.3 5 16 3 19.5c.3 -5.8 3.5 -10 10.5 -10.8z")
    val block = icon("${RING}M5.7 5.7l12.6 12.6")
    val info = icon("${RING}M12 11v6M12 7.6v.01")
    val watch = icon("${RING}M10 8.5v7l6 -3.5z")
    val loop = icon("M17 4l3 3 -3 3M20 7H8a4 4 0 0 0 -4 4M7 20l-3 -3 3 -3M4 17h12a4 4 0 0 0 4 -4")
    val speed = icon("M4 17a8.5 8.5 0 1 1 16 0M12 14l4 -4")
    val quality = icon("M4 7h9M17 7h3M4 17h3M11 17h9M13 4.5v5M7 14.5v5")
    val shield = icon("M12 3l8 3v6c0 5 -3.4 8 -8 9 -4.6 -1 -8 -4 -8 -9V6zM8.5 12l2.5 2.5L16 9.5")
    val pin = icon("M9 3h6l-1 6 4 4H6l4 -4zM12 13v8")
    val edit = icon("M4 20h4L19 9l-4 -4L4 16zM13 7l4 4")
    val sort = icon("M7 4v16M3.5 16.5L7 20l3.5 -3.5M14 6h7M14 12h5M14 18h3")
    val moon = icon("M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.500 10.500z")
    val chart = icon("M5 20v-7M12 20V5M19 20v-10")
    val window = icon("M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V7a2 2 0 0 1 2 -2zM12.500 12.500h5v3.500h-5z")
    val frame = icon("M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5M9 9h6v6H9z")
    val plus = icon("M12 5v14M5 12h14", width = 2.2f)
    val update = icon("M12 4v11M7.5 10.500L12 15l4.500 -4.500M4 14v5h16v-5")
    val vertical = icon(null, "M12 3.200a1.800 1.800 0 1 0 0 3.600a1.800 1.800 0 1 0 0 -3.600M12 10.200a1.800 1.800 0 1 0 0 3.600a1.800 1.800 0 1 0 0 -3.600M12 17.200a1.800 1.800 0 1 0 0 3.600a1.800 1.800 0 1 0 0 -3.600")
    val previous = icon(null, "M6 5.5h2.4v13H6zM19 5.5v13L9.5 12z")
    val next = icon(null, "M15.6 5.5H18v13h-2.4zM5 5.5v13l9.5 -6.5z")
    val fill = icon("M7 17V7h10M7 7l10 10")
}

internal class Faces {
    private var byId by mutableStateOf<Map<String, String>>(emptyMap())
    private var byName by mutableStateOf<Map<String, String>>(emptyMap())

    fun fill(channels: List<ChannelChip>) {
        val known = channels.filter { !it.avatarUrl.isNullOrBlank() }
        byId = known.associate { it.id to it.avatarUrl.orEmpty() }
        byName = known.groupBy { it.title }.filterValues { it.size == 1 }.mapValues { it.value.first().avatarUrl.orEmpty() }
    }

    private var learnedById by mutableStateOf<Map<String, ChannelFace>>(emptyMap())
    private var learnedByName by mutableStateOf<Map<String, String>>(emptyMap())

    fun learn(known: Map<String, ChannelFace>) {
        learnedById = known
        learnedByName = known.values.filter { it.title.isNotEmpty() }.groupBy { it.title }.filterValues { it.size == 1 }.mapValues { it.value.first().imageUrl }
    }

    fun find(id: String?, name: String): String? =
        if (id != null && id.startsWith("UC")) byId[id] ?: learnedById[id]?.imageUrl
        else if (name.isBlank()) null
        else byName[name] ?: learnedByName[name]
}

internal val LocalFace = staticCompositionLocalOf<(VideoCard) -> String?> { { null } }

@Composable
internal fun rememberTint(url: String?): Color {
    val context = LocalContext.current
    val color by produceState(AppColors.Accent, url) { value = ambientColor(context, url) ?: AppColors.Accent }
    return color
}

internal fun DrawScope.oval(color: Color, alpha: Float, center: Offset, rx: Float, ry: Float) {
    if (rx <= 0f || ry <= 0f || alpha <= 0f) return
    scale(1f, ry / rx, center) {
        drawCircle(Brush.radialGradient(0f to color.copy(alpha = alpha), 1f to color.copy(alpha = 0f), center = center, radius = rx), rx, center)
    }
}

internal fun Modifier.sheetHalo(color: () -> Color, side: Boolean): Modifier = drawBehind {
    val c = color()
    if (side) oval(c, .4f, Offset(6.dp.toPx(), size.height * .3f), 64.dp.toPx(), size.height * .42f)
    else oval(c, .5f, Offset(size.width / 2f, 16.dp.toPx()), size.width * .56f, 66.dp.toPx())
}

internal fun Modifier.sheetLight(color: () -> Color, radius: Dp, side: Boolean): Modifier = drawBehind {
    val c = color()
    val h = 190.dp.toPx()
    oval(c, .42f, Offset(size.width * .82f, 0f), size.width * .62f, h * .8f)
    oval(c, .16f, Offset(size.width * .3f, 0f), size.width * .5f, h * .7f)
    val line = 1.5.dp.toPx()
    val r = radius.toPx()
    drawRoundRect(
        Brush.verticalGradient(0f to c.copy(alpha = .9f), 1f to c.copy(alpha = 0f), startY = 0f, endY = r),
        Offset(line / 2f, line / 2f), Size(size.width - line + if (side) r * 2f else 0f, size.height + r * 2f), CornerRadius(r), style = Stroke(line),
    )
}

@Composable
internal fun LogoTile(size: Dp, radius: Dp) {
    val shape = RoundedCornerShape(radius)
    Box(Modifier.size(size).clip(shape).background(Color.Black).border(1.dp, Color.White.copy(alpha = .16f), shape)) {
        Canvas(Modifier.fillMaxSize()) {
            val cap = this.size.width * .43f
            val left = this.size.width / 2f - logoPlayCenter(0f, 0f, cap).x + .2675f * cap
            val top = (this.size.height - cap) / 2f
            drawLogoPart(1, left, top, cap)
            drawLogoPart(2, left, top, cap)
            drawLogoPlay(left, top, cap)
        }
    }
}

@Composable
internal fun SymbolTile(color: Color, icon: ImageVector, size: Dp = 40.dp, radius: Dp = 12.dp, content: (@Composable () -> Unit)? = null) {
    val dark = remember(color) { lerp(Color.Black, color, .62f) }
    val shape = RoundedCornerShape(radius)
    Box(
        Modifier
            .size(size)
            .drawBehind { oval(color, .5f, Offset(this.size.width / 2f, this.size.height * .8f), this.size.width * .68f, this.size.height * .56f) }
            .background(Brush.linearGradient(listOf(color, dark)), shape)
            .border(1.dp, Brush.verticalGradient(0f to Color.White.copy(alpha = .3f), .4f to Color.Transparent), shape),
        contentAlignment = Alignment.Center,
    ) { if (content != null) content() else Glyph(icon, size * .55f) }
}

@Composable
internal fun Equalizer(size: Dp) {
    val move = rememberInfiniteTransition(label = "bars")
    val a = move.animateFloat(.35f, 1f, infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse), label = "bar1")
    val b = move.animateFloat(1f, .3f, infiniteRepeatable(tween(540, easing = LinearEasing), RepeatMode.Reverse), label = "bar2")
    val c = move.animateFloat(.5f, .95f, infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse), label = "bar3")
    Canvas(Modifier.size(size)) {
        val w = this.size.width * .17f
        listOf(a, b, c).forEachIndexed { i, v ->
            val h = this.size.height * .74f * v.value
            drawRoundRect(Color.White, Offset(this.size.width * (.2f + .3f * i) - w / 2f, this.size.height * .87f - h), Size(w, h), CornerRadius(w / 2f))
        }
    }
}

@Composable
internal fun BackgroundPill(on: Boolean, playing: Boolean, height: Dp, fill: Color, onClick: () -> Unit) {
    val lit = animateFloatAsState(if (on) 1f else 0f, tween(300), label = "bgPill")
    Row(
        Modifier
            .switchable(on)
            .press(onClick = onClick)
            .heightIn(min = height)
            .drawBehind {
                val v = lit.value
                if (v > .01f) oval(AppColors.Accent, .55f * v, center, size.width * .62f, size.height * .95f)
                drawRoundRect(fill, cornerRadius = CornerRadius(size.height / 2f), alpha = 1f - v)
                if (v > .01f) drawRoundRect(Brush.linearGradient(listOf(Color(0xFFFF3B47), Color(0xFFC00610))), cornerRadius = CornerRadius(size.height / 2f), alpha = v)
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        val label = stringResource(R.string.toob_background)
        if (on && playing) Equalizer(19.dp) else Glyph(LookIcons.phones, 19.dp)
        Txt(label, 13.5f, weight = 600)
    }
}

@Composable
internal fun BackgroundCard(on: Boolean, playing: Boolean, onClick: () -> Unit) {
    val lit = animateFloatAsState(if (on) 1f else 0f, tween(300), label = "bgCard")
    Row(
        Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .switchable(on)
            .press(.98f, onClick = onClick)
            .heightIn(min = 76.dp)
            .drawBehind {
                val v = lit.value
                val r = CornerRadius(20.dp.toPx())
                if (v > .01f) oval(AppColors.Accent, .3f * v, center, size.width * .56f, size.height * .85f)
                drawRoundRect(SheetBack, cornerRadius = r)
                drawRoundRect(Color.White.copy(alpha = .07f), cornerRadius = r)
                if (v > .01f) drawRoundRect(Brush.linearGradient(0f to AppColors.Accent.copy(alpha = .34f), .8f to AppColors.Accent.copy(alpha = .05f), 1f to Color.Transparent), cornerRadius = r, alpha = v)
                drawRoundRect(lerp(Color.White.copy(alpha = .1f), HotEdge, v), cornerRadius = r, style = Stroke(1.dp.toPx()))
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SymbolTile(AppColors.Accent, LookIcons.phones, 46.dp, 14.dp, if (on && playing) ({ Equalizer(25.dp) }) else null)
        Column(Modifier.weight(1f)) {
            Txt(stringResource(R.string.toob_background_title), 16f, weight = 800, lines = 2, line = 1.2f, spacing = -.01f)
            Txt(stringResource(R.string.toob_background_text), 12.5f, Modifier.padding(top = 3.dp), color = Color(0xFFC6C1CC), lines = 3, line = 1.35f)
        }
        Toggle(on)
    }
}

@Composable
internal fun SheetRow(color: Color, icon: ImageVector, title: String, note: String? = null, value: String? = null, toggle: Boolean? = null, arrow: Boolean = true, index: Int = 0, onClick: () -> Unit) {
    val below = isTight(title) || isLong(value)
    Row(
        Modifier.fillMaxWidth().rise(index).then(if (toggle != null) Modifier.switchable(toggle) else Modifier).press(.985f, onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SymbolTile(color, icon)
        Column(Modifier.weight(1f)) {
            Txt(softBreaks(title), 15.5f, weight = 700, lines = 3, line = 1.25f, spacing = -.01f)
            if (!note.isNullOrBlank()) Txt(note, 12f, Modifier.padding(top = 2.dp), color = SheetDim, lines = 2, line = 1.35f)
            if (toggle == null && below && !value.isNullOrBlank()) Txt(value, 13f, Modifier.padding(top = 2.dp), color = Color(0xFFC6C1CC), weight = 600, lines = 2, line = 1.35f)
        }
        if (toggle != null) Toggle(toggle) else {
            if (!below && !value.isNullOrBlank()) Txt(value, 13.5f, Modifier.widthIn(max = 140.dp), color = Color(0xFFC6C1CC), weight = 600)
            if (arrow) Glyph(PhoneIcons.right, 18.dp, Color(0xFF77727F))
        }
    }
}

@Composable
internal fun VideoHeader(title: String, sub: String, imageUrl: String?, tint: Color, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Box(Modifier.size(92.dp, 52.dp).drawBehind { oval(tint, .5f, Offset(size.width / 2f, size.height * .72f), size.width * .62f, size.height * .74f) }.clip(RoundedCornerShape(12.dp)).background(Color(0xFF1E1B22))) {
            RemoteImage(listOf(imageUrl), null, Modifier.fillMaxSize(), decodeWidth = 320, decodeHeight = 180)
        }
        Column(Modifier.weight(1f)) {
            Txt(title, 14.5f, weight = 700, lines = 2, line = 1.28f, spacing = -.01f)
            if (sub.isNotBlank()) Txt(sub, 12.5f, Modifier.padding(top = 3.dp), color = SheetDim)
        }
    }
}

@Composable
internal fun PhoneToast(notice: ShortNotice?, bottom: Dp, onDone: () -> Unit) {
    var last by remember { mutableStateOf<ShortNotice?>(null) }
    if (notice != null) last = notice
    LaunchedEffect(notice) { if (notice != null) { delay(2_200); onDone() } }
    Box(Modifier.fillMaxSize().padding(bottom = bottom), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(notice != null, enter = slideInVertically(spring(.7f, 380f)) { it } + fadeIn(tween(200)), exit = slideOutVertically(tween(260, easing = Ease)) { it / 2 } + fadeOut(tween(220))) {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 14.dp).drawBehind { oval(AppColors.Accent, .28f, center, size.width * .6f, size.height) }.background(Color(0xFF17141B), CircleShape).border(1.dp, HotEdge, CircleShape).padding(horizontal = 18.dp, vertical = 12.dp)) {
                Txt(last?.text.orEmpty(), 13.5f, weight = 700, lines = 2, line = 1.3f)
            }
        }
    }
}

internal class ShortNotice(val text: String)

@Composable
internal fun Modifier.rise(index: Int, first: Int = Int.MAX_VALUE): Modifier {
    if (index >= first) return this
    var done by rememberSaveable { mutableStateOf(false) }
    val p = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (done) return@LaunchedEffect
        done = true
        p.animateTo(1f, tween(500, 90 + index.coerceAtMost(9) * 32, Ease))
    }
    return graphicsLayer { alpha = p.value; translationY = (1f - p.value) * 26.dp.toPx() }
}

internal class MenuLook(val color: Color, val icon: ImageVector)

private class LookRule(val color: Long, val icon: ImageVector, vararg val names: Int)

private val LookRules by lazy {
    listOf(
        LookRule(0xFFE50914, OwnIcons.pin, CR.string.toob_fav_pin_channel, CR.string.toob_fav_pin_playlist),
        LookRule(0xFFE50914, OwnIcons.unpin, CR.string.toob_fav_unpin_channel, CR.string.toob_fav_unpin_playlist),
        LookRule(0xFF6B7280, OwnIcons.trash, CR.string.toob_continue_remove, CR.string.remove_from_history, CR.string.clear_history),
        LookRule(0xFFD97706, PhoneIcons.clock, CR.string.add_video_to_watch_later),
        LookRule(0xFF7C3AED, NavIcons.list, CR.string.dialog_add_to_playlist, CR.string.save_playlist, CR.string.open_playlist, R.string.toob_more_playlist_add),
        LookRule(0xFF7C3AED, LookIcons.plus, CR.string.add_video_to_new_playlist, CR.string.create_playlist),
        LookRule(0xFF7C3AED, LookIcons.sort, CR.string.playlist_order),
        LookRule(0xFF7C3AED, LookIcons.edit, CR.string.rename_playlist),
        LookRule(0xFF6B7280, LookIcons.block, CR.string.remove_playlist, CR.string.not_interested, CR.string.not_recommend_channel, CR.string.dialog_block_channel, CR.string.dialog_unblock_channel, CR.string.remove_from_subscriptions),
        LookRule(0xFF2563EB, NavIcons.user, CR.string.open_channel, CR.string.dialog_account_list, R.string.toob_more_channel),
        LookRule(0xFF2563EB, NavIcons.subs, CR.string.open_channel_uploads),
        LookRule(0xFF0891B2, PhoneIcons.comment, CR.string.open_comments),
        LookRule(0xFFE11D48, NavIcons.bell, CR.string.subscribe_to_channel, CR.string.unsubscribe_from_channel, CR.string.subscribe_unsubscribe_from_channel, CR.string.set_stream_reminder, CR.string.unset_stream_reminder),
        LookRule(0xFF16A34A, PhoneIcons.check, CR.string.mark_as_watched, CR.string.mark_all_channels_watched),
        LookRule(0xFF0284C7, LookIcons.info, CR.string.action_video_info, R.string.toob_more_info),
        LookRule(0xFFD97706, NavIcons.list, CR.string.action_playback_queue, CR.string.add_to_playback_queue, CR.string.remove_from_playback_queue, CR.string.play_next, R.string.toob_more_queue),
        LookRule(0xFFE11D48, LookIcons.watch, CR.string.play_video, CR.string.play_from_start, CR.string.return_to_background_video, R.string.toob_more_playback_settings),
        LookRule(0xFF475569, LookIcons.moon, CR.string.play_video_incognito, R.string.toob_more_screen_off),
        LookRule(0xFF4F46E5, LookIcons.pin, CR.string.pin_channel, CR.string.pin_playlist, CR.string.unpin_from_sidebar),
        LookRule(0xFF0891B2, NavIcons.history, CR.string.pause_history, CR.string.resume_history),
        LookRule(0xFF0284C7, LookIcons.update, CR.string.check_for_updates),
        LookRule(0xFF0D9488, LookIcons.share, CR.string.share_link, CR.string.share_embed_link, CR.string.share_qr_link, R.string.toob_more_share),
        LookRule(0xFF7C3AED, LookIcons.loop, R.string.toob_more_repeat),
        LookRule(0xFF0D9488, PhoneIcons.volume, R.string.toob_audio_track_menu),
        LookRule(0xFF16A34A, LookIcons.shield, R.string.toob_more_sponsorblock),
        LookRule(0xFFDB2777, LookIcons.frame, R.string.toob_more_zoom),
        LookRule(0xFF64748B, LookIcons.chart, R.string.toob_more_stats),
        LookRule(0xFF4F46E5, PhoneIcons.search, R.string.toob_more_search),
        LookRule(0xFF2563EB, LookIcons.window, R.string.toob_more_pip),
        LookRule(0xFFE50914, PageIcons.phone, CR.string.toob_transfer_entry),
        LookRule(0xFF2563EB, PageIcons.send, CR.string.toob_backup_to_file),
        LookRule(0xFF16A34A, PageIcons.fetch, CR.string.toob_backup_from_file),
        LookRule(0xFF7C3AED, PhoneIcons.clock, CR.string.auto_backup_category),
    )
}

internal val PlainLook = MenuLook(Color(0xFF64748B), PhoneIcons.dots)

internal fun menuLooks(context: Context): (String) -> MenuLook? {
    val exact = HashMap<String, MenuLook>()
    LookRules.forEach { rule ->
        val look = MenuLook(Color(rule.color), rule.icon)
        rule.names.map { context.getString(it).trim() }.forEach { if (it !in exact) exact[it] = look }
    }
    val add = context.getString(CR.string.dialog_add_to).substringBefore('%').trim()
    val remove = context.getString(CR.string.dialog_remove_from).substringBefore('%').trim()
    val list = MenuLook(Color(0xFF7C3AED), NavIcons.list)
    val block = MenuLook(Color(0xFF6B7280), LookIcons.block)
    return { title ->
        val t = title.trim()
        exact[t] ?: if (add.length > 2 && t.startsWith(add)) list else if (remove.length > 2 && t.startsWith(remove)) block else null
    }
}
