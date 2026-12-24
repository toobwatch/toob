@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.common.R as CR
import watch.toob.common.remote.Remote
import watch.toob.tv.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import watch.toob.tv.redesign.data.SettingsRepository
import kotlin.math.max

private val SRowH = 35.dp
private val SPitch = 39.dp
private const val SupportKey = "toob_support"
private const val LONG_ROW = 23

private fun rowTitleSize(length: Int) = if (length <= 24) 16 else if (length <= 33) 14 else if (length <= 36) 13 else 12

private fun previewTitleSize(length: Int) = if (length <= 17) 39 else if (length <= 19) 34 else if (length <= 26) 30 else 27

internal class SettingStyle(val color: Color, val icon: ImageVector, val description: String)

private fun icon(path: String): ImageVector =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            fill = SolidColor(Color.White.copy(alpha = 0.18f)),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2.25f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()

private object Icons24 {
    val user = icon("M8 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M4 21c0-4.4 3.6-7 8-7s8 2.6 8 7")
    val remote = icon("M12 2.5a4 4 0 0 1 4 4v11a4 4 0 0 1 -8 0v-11a4 4 0 0 1 4 -4zM10.4 8.5a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0M12 13v.01M12 17v.01")
    val globe = icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M3 12h18M12 3c3 3.2 3 14.8 0 18M12 3c-3 3.2-3 14.8 0 18")
    val sliders = icon("M4 7h10M18 7h2M4 17h2M10 17h10M14 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0M6 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0")
    val monitor = icon("M5 4h14a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2zM8 20h8M12 16v4")
    val player = icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M10 8.5v7l6-3.5z")
    val gauge = icon("M4 16a8 8 0 0 1 16 0M12 16l4-5M10.8 16a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0")
    val subtitles = icon("M5.5 5h13a2.5 2.5 0 0 1 2.5 2.5v9a2.5 2.5 0 0 1 -2.5 2.5h-13a2.5 2.5 0 0 1 -2.5 -2.5v-9a2.5 2.5 0 0 1 2.5 -2.5zM7 12h4M13 12h4M7 15.5h6")
    val search = icon("M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0M15.5 15.5L21 21")
    val shield = icon("M12 3l8 3v6c0 5-3.4 8-8 9-4.6-1-8-4-8-9V6zM8.5 12l2.5 2.5L16 9.5")
    val dearrow = icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M7.5 12a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0M12 3v3M12 18v3")
    val backup = icon("M12 15V4M7.5 8.5L12 4l4.5 4.5M4 14v5h16v-5")
    val info = icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 11v6M12 7.6v.01")
    val cup = icon(SupportLink.CUP)
}

private val Fallback = listOf(0xFF2563EB, 0xFF7C3AED, 0xFF0891B2, 0xFFDB2777, 0xFFD97706, 0xFF16A34A).map { Color(it) }

private class SettingDef(val titleRes: Int, val color: Long, val icon: ImageVector, val description: Int)

private val SettingDefs by lazy {
    listOf(
        SettingDef(CR.string.settings_accounts, 0xFF2563EB, Icons24.user, R.string.toob_set_accounts),
        SettingDef(CR.string.settings_remote_control, 0xFF7C3AED, Icons24.remote, R.string.toob_set_link),
        SettingDef(CR.string.settings_language_country, 0xFF0891B2, Icons24.globe, R.string.toob_set_language),
        SettingDef(CR.string.settings_general, 0xFF6B7280, Icons24.sliders, R.string.toob_set_general),
        SettingDef(CR.string.settings_main_ui, 0xFFDB2777, Icons24.monitor, R.string.toob_set_ui),
        SettingDef(CR.string.settings_player, 0xFFE11D48, Icons24.player, R.string.toob_set_player),
        SettingDef(CR.string.auto_frame_rate, 0xFFD97706, Icons24.gauge, R.string.toob_set_afr),
        SettingDef(CR.string.subtitle_category_title, 0xFF0D9488, Icons24.subtitles, R.string.toob_set_subtitles),
        SettingDef(CR.string.settings_search, 0xFF4F46E5, Icons24.search, R.string.toob_set_search),
        SettingDef(CR.string.content_block_provider, 0xFF16A34A, Icons24.shield, R.string.toob_set_sponsorblock),
        SettingDef(CR.string.dearrow_provider, 0xFFEA580C, Icons24.dearrow, R.string.toob_set_dearrow),
        SettingDef(CR.string.app_backup_restore, 0xFF0284C7, Icons24.backup, R.string.toob_set_backup),
        SettingDef(CR.string.settings_about, 0xFF64748B, Icons24.info, R.string.toob_set_about),
    )
}

internal fun styleFor(context: Context, title: String, index: Int): SettingStyle {
    val def = SettingDefs.firstOrNull { context.getString(it.titleRes) == title }
    return if (def != null) SettingStyle(Color(def.color), def.icon, context.getString(def.description))
    else SettingStyle(Fallback[index % Fallback.size], Icons24.sliders, context.getString(R.string.toob_set_generic, title))
}

@Composable
internal fun SettingsScreen(settings: SettingsRepository, active: Boolean, bar: BarControl, onUp: () -> Unit, supportShown: Boolean, onSupport: () -> Unit) {
    val language = appLanguage()
    val categories = remember(settings, language) { settings.categories() }
    if (categories.isEmpty()) {
        StatusScreen(stringResource(R.string.toob_settings_none), null, null, active, onUp)
        return
    }
    val context = LocalContext.current
    val supportTitle = stringResource(R.string.toob_support_title)
    val supportText = stringResource(R.string.toob_support_description)
    val support = supportShown && remember { Remote.isEnabled("support") }
    val titles = remember(categories, supportTitle) { categories.map { it.title } + listOfNotNull(supportTitle.takeIf { support }) }
    val keys = remember(categories) { categories.map { it.id } + listOfNotNull(SupportKey.takeIf { support }) }
    val styles = remember(categories, supportText) {
        categories.mapIndexed { i, c -> styleFor(context, c.title, i) } + SettingStyle(SupportLink.COLOR, Icons24.cup, supportText)
    }
    val last = titles.lastIndex
    var sel by remember { mutableIntStateOf(0) }
    val s0 = sel.coerceIn(0, last)
    val scroll = animateFloatAsState(max(0, s0 - 6).toFloat(), tween(500, easing = Smooth), label = "setScroll")

    LaunchedEffect(s0) {
        bar.ambientSoft = false
        bar.ambient = styles[s0].color
    }

    val speak = {
        val s = sel.coerceIn(0, last)
        spokenText(titles[s], styles[s].description)
    }
    RegisterKeys(active, speak = speak) { k ->
        val s = sel.coerceIn(0, last)
        when {
            k == Key.DirectionUp -> if (s > 0) sel = s - 1 else onUp()
            k == Key.DirectionDown -> if (s < last) sel = s + 1
            k.isEnter() -> if (s < categories.size) settings.open(categories[s]) else onSupport()
            else -> return@RegisterKeys false
        }
        true
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = StartX, top = 75.dp)) {
            Text(stringResource(R.string.toob_settings_kicker, Brand.WORDMARK).uppercase(), color = Color(0x80FFFFFF), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.3.sp, modifier = Modifier.staggerIn(0))
            Text(stringResource(R.string.toob_settings_title), color = Color.White, fontSize = 39.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.7).sp, modifier = Modifier.padding(top = 4.dp).staggerIn(60))
            Text(stringResource(R.string.toob_settings_subtitle), color = Color(0x99FFFFFF), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp).staggerIn(130))
        }
        Box(
            Modifier
                .padding(start = StartX, top = 170.dp)
                .width(348.dp)
                .fillMaxSize()
                .clipToBounds()
        ) {
            titles.forEachIndexed { i, title ->
                val row = i
                key(keys[i]) {
                    Box(
                        Modifier.graphicsLayer {
                            val pitch = SPitch.toPx()
                            val y = (row - scroll.value) * pitch
                            translationY = y
                            alpha = (1f + y / pitch).coerceIn(0f, 1f)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                    ) {
                        SettingsRow(title, styles[i], active && i == s0, i)
                    }
                }
            }
        }
        Box(
            Modifier
                .padding(start = 440.dp, top = 75.dp)
                .size(460.dp, 425.dp)
                .baked(key = "settingsPanel") {
                    drawRoundRect(
                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.03f))),
                        cornerRadius = CornerRadius(18.dp.toPx() * 0.25f),
                    )
                }
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
        ) {
            LightCrossfade(targetState = s0, animationSpec = tween(350), modifier = Modifier.fillMaxSize(), label = "settingsPreview") { idx ->
                val t = titles.getOrNull(idx) ?: return@LightCrossfade
                PreviewContent(t, styles[idx.coerceIn(0, styles.lastIndex)])
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, st: SettingStyle, focused: Boolean, index: Int) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(300, easing = Smooth), label = "rowFocus")
    Row(
        Modifier
            .width(320.dp)
            .height(SRowH)
            .staggerIn(index * 40, dy = 20f)
            .graphicsLayer { translationX = 8.dp.toPx() * f.value; val sc = 1f + 0.03f * f.value; scaleX = sc; scaleY = sc }
            .drawBehind { drawRoundRect(Color.White.copy(alpha = f.value), cornerRadius = CornerRadius(9.dp.toPx())) }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) { Deferred(index * 40 - 30) {
        Box(
            Modifier
                .size(23.dp)
                .clip(RoundedCornerShape(6.5.dp))
                .drawBehind {
                    drawRect(st.color.copy(alpha = 0.26f))
                    drawRect(
                        Brush.linearGradient(listOf(lerp(st.color, Color.White, 0.4f), st.color)),
                        alpha = f.value,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(st.icon, null, Modifier.size(14.dp).graphicsLayer { alpha = 0.85f + 0.15f * f.value; compositingStrategy = CompositingStrategy.ModulateAlpha })
        }
        PlainTextScale(title.length > LONG_ROW) {
            Text(
                title,
                color = lerp(Color(0xB3FFFFFF), Color.Black, f.value),
                fontSize = rowTitleSize(title.length).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    } }
}

@Composable
private fun PreviewContent(title: String, st: SettingStyle) {
    val colorKey = st.color.value.toString()
    Column(Modifier.padding(horizontal = 35.dp, vertical = 32.dp)) {
        Box(Modifier.size(92.dp).staggerIn(0, dy = 20f), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(184.dp)
                    .offset(y = 46.dp)
                    .baked(key = "settingsGlowRound-$colorKey") {
                        drawRect(
                            Brush.radialGradient(
                                0f to st.color.copy(alpha = 0.55f), 1f to Color.Transparent,
                                center = Offset(size.width * 0.5f, size.height * 0.5f), radius = size.width * 0.45f,
                            )
                        )
                    }
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .baked(scale = 0.5f, key = "settingsTile-$colorKey") {
                        drawRect(Brush.linearGradient(listOf(lerp(st.color, Color.White, 0.42f), st.color, lerp(st.color, Color.Black, 0.4f))))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(st.icon, null, Modifier.size(52.dp))
                Box(
                    Modifier.fillMaxSize().baked(scale = 0.5f, key = "settingsTileHighlight") {
                        drawRect(
                            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.34f), 1f to Color.Transparent, endY = size.height * 0.52f),
                            size = Size(size.width, size.height * 0.52f),
                        )
                        drawRect(Color.White.copy(alpha = 0.5f), size = Size(size.width, 1.5.dp.toPx() * 0.5f))
                    }
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        val size = previewTitleSize(title.length)
        Text(
            title, color = Color.White, fontSize = size.sp, lineHeight = (size * 1.15f).sp, fontWeight = FontWeight.Black, letterSpacing = (-1.7f * size / 39f).sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.staggerIn(70),
        )
        Spacer(Modifier.height(9.dp))
        Text(st.description, color = Color(0xB3FFFFFF), fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3, modifier = Modifier.staggerIn(140))
        Spacer(Modifier.height(26.dp))
        FocusedButton(stringResource(R.string.toob_open), Modifier.staggerIn(220), pulse = false)
    }
}
