package watch.toob.ios

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal class PlayerExtras(val onShare: () -> Unit, val onSettings: () -> Unit)

private object PlayerGlyphs {
    private fun icon(stroke: String?, fill: String? = null, width: Float = 2f): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
            if (fill != null) addPath(PathParser().parsePathString(fill).toNodes(), fill = SolidColor(Color.White))
            if (stroke != null) addPath(
                PathParser().parsePathString(stroke).toNodes(), stroke = SolidColor(Color.White),
                strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    val gear = icon(
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M10.14 5.05L10.58 2.51A9.6 9.6 0 0 1 13.42 2.51L13.86 5.05A7.2 7.2 0 0 1 15.6 5.76L17.71 4.28A9.6 9.6 0 0 1 19.72 6.29L18.24 8.4A7.2 7.2 0 0 1 18.95 10.14L21.49 10.58A9.6 9.6 0 0 1 21.49 13.42L18.95 13.86A7.2 7.2 0 0 1 18.24 15.6L19.72 17.71A9.6 9.6 0 0 1 17.71 19.72L15.6 18.24A7.2 7.2 0 0 1 13.86 18.95L13.42 21.49A9.6 9.6 0 0 1 10.58 21.49L10.14 18.95A7.2 7.2 0 0 1 8.4 18.24L6.29 19.72A9.6 9.6 0 0 1 4.28 17.71L5.76 15.6A7.2 7.2 0 0 1 5.05 13.86L2.51 13.42A9.6 9.6 0 0 1 2.51 10.58L5.05 10.14A7.2 7.2 0 0 1 5.76 8.4L4.28 6.29A9.6 9.6 0 0 1 6.29 4.28L8.4 5.76A7.2 7.2 0 0 1 10.14 5.05Z",
        width = 1.8f,
    )
    val captions = icon("M6.4 5.2h11.2a3.4 3.4 0 0 1 3.4 3.4v6.8a3.4 3.4 0 0 1 -3.4 3.4H6.4A3.4 3.4 0 0 1 3 15.4V8.6a3.4 3.4 0 0 1 3.4 -3.4zM9.9 10.3A2.4 2.4 0 1 0 9.9 13.7M17.5 10.3A2.4 2.4 0 1 0 17.5 13.7", width = 1.8f)
    val down = icon("M5.5 9l6.5 6.5L18.5 9", width = 2.2f)
    val enterFull = icon("M4.4 9.4V4.4h5M19.6 9.4V4.4h-5M4.4 14.6v5h5M19.6 14.6v5h-5", width = 2.2f)
    val exitFull = icon("M9.4 4.4v5h-5M14.6 4.4v5h5M9.4 19.6v-5h-5M14.6 19.6v-5h5", width = 2.2f)
    val quality = icon("M4 7h8.6M17.4 7H20M4 17h2.6M11.4 17H20M12.6 7a2.4 2.4 0 1 0 4.8 0a2.4 2.4 0 1 0 -4.8 0M6.6 17a2.4 2.4 0 1 0 4.8 0a2.4 2.4 0 1 0 -4.8 0", width = 1.8f)
    val speed = icon("M4.4 17.6a8.6 8.6 0 1 1 15.2 0M12 14.4l3.8 -4.6", "M10.4 14.4a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0", width = 1.8f)
    val loop = icon("M4 11V9.8A3.8 3.8 0 0 1 7.8 6H19.4M16.2 2.8L19.6 6l-3.4 3.2M20 13v1.2a3.8 3.8 0 0 1 -3.8 3.8H4.6M7.8 21.2L4.4 18l3.4 -3.2", width = 1.8f)
    val replay = icon("M4.6 12.4a7.6 7.6 0 1 0 2.5 -5.7M4.2 3.8v4.8h4.8", width = 2.2f)
    val save = icon("M3.5 6.5h12M3.5 11.5h12M3.5 16.5h7M17.5 13.5v7M14 17h7", width = 1.9f)
    val minus = icon("M5 12h14", width = 2.2f)
    val plus = icon("M12 5v14M5 12h14", width = 2.2f)
    val arrow = icon(null, "M5 4.6v14.8L16 12z")
    val play = icon(null, "M7.2 4.2v15.6L20 12z")
    val pause = icon(null, "M7 4.4h1.6a1.4 1.4 0 0 1 1.4 1.4v12.4a1.4 1.4 0 0 1 -1.4 1.4H7a1.4 1.4 0 0 1 -1.4 -1.4V5.8A1.4 1.4 0 0 1 7 4.4zM15.4 4.4H17a1.4 1.4 0 0 1 1.4 1.4v12.4a1.4 1.4 0 0 1 -1.4 1.4h-1.6a1.4 1.4 0 0 1 -1.4 -1.4V5.8a1.4 1.4 0 0 1 1.4 -1.4z")
}

private const val SEEK_WINDOW_MS = 820L

@Composable
internal fun BoxScope.VideoOverlay(
    player: Player, full: Boolean, insets: PaddingValues, levels: ScreenLevels,
    onMinimize: () -> Unit, onFull: () -> Unit, extras: PlayerExtras,
) {
    val state = player.state
    val scrubbing = state.scrubMs >= 0
    val shown = (state.visible || scrubbing) && !state.waiting && !state.endCard && !player.sleep.stopped
    var seekSide by remember { mutableIntStateOf(0) }
    var seekCount by remember { mutableIntStateOf(0) }
    var seekToken by remember { mutableIntStateOf(0) }
    var seekAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(seekToken) { if (seekToken > 0) { delay(SEEK_WINDOW_MS); seekSide = 0; seekCount = 0 } }
    fun addSeek(side: Int) {
        if (side != seekSide) seekCount = 0
        seekSide = side
        seekCount++
        seekAt = now()
        seekToken++
        player.step(side > 0)
        player.hideControls()
    }
    var level by remember { mutableIntStateOf(0) }
    var levelValue by remember { mutableFloatStateOf(0f) }
    var levelToken by remember { mutableIntStateOf(0) }
    LaunchedEffect(levelToken) { if (levelToken > 0) { delay(900); level = 0 } }
    val isFull by rememberUpdatedState(full)
    val exit by rememberUpdatedState(onFull)

    val controlsLabel = tr("toob_player_controls")
    Box(
        Modifier
            .fillMaxSize()
            .semantics {
                contentDescription = controlsLabel
                onClick(controlsLabel) { player.toggleControls(); true }
            }
            .pointerInput(player) {
                fun side(x: Float) = if (x < size.width / 3f) -1 else if (x > size.width * 2f / 3f) 1 else 0
                detectTapGestures(
                    onTap = { at ->
                        val s = side(at.x)
                        if (s != 0 && s == seekSide && now() - seekAt < SEEK_WINDOW_MS) addSeek(s) else player.toggleControls()
                    },
                    onDoubleTap = { at -> val s = side(at.x); if (s != 0) addSeek(s) else player.toggleControls() },
                )
            }
            .pointerInput(player) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!isFull || down.position.y < size.height * .12f || down.position.y > size.height * .86f) return@awaitEachGesture
                    val fx = down.position.x / size.width
                    val zone = if (fx < .36f) 1 else if (fx > .64f) 2 else 3
                    val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                    if (zone == 3) {
                        var travel = drag.position.y - down.position.y
                        var lastSpeed = 0f
                        verticalDrag(drag.id) { change ->
                            val dy = change.positionChange().y
                            travel = change.position.y - down.position.y
                            lastSpeed = dy
                            change.consume()
                        }
                        if (travel > 56.dp.toPx() || lastSpeed > 18.dp.toPx()) exit()
                        return@awaitEachGesture
                    }
                    val left = zone == 1
                    var value = if (left) levels.brightness() else levels.volume()
                    level = if (left) 1 else 2
                    levelValue = value
                    verticalDrag(drag.id) { change ->
                        value = (value - change.positionChange().y / 200.dp.toPx()).coerceIn(0f, 1f)
                        if (left) levels.setBrightness(value) else levels.setVolume(value)
                        levelValue = value
                        change.consume()
                    }
                    levelToken++
                }
            }
    )

    if (state.startLoading || state.buffering) LoadingLayer(state, player.current?.videoId)

    SeekFeedback(seekSide, seekCount, seekToken)

    AnimatedVisibility(shown, Modifier.fillMaxSize(), enter = fadeIn(tween(300)), exit = fadeOut(tween(300))) {
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(0f to Color(0x9E000000), .3f to Color(0x33000000), .62f to Color(0x33000000), 1f to Color(0xCC000000)))
        })
    }
    val chrome = animateFloatAsState(if (shown && !scrubbing) 1f else 0f, tween(300), label = "chrome")
    val centre = animateFloatAsState(if (shown && !scrubbing) 1f else .9f, spring(.62f, 420f), label = "centre")
    if (chrome.value > 0f) {
        TopRow(player, full, insets, Modifier.align(Alignment.TopStart).graphicsLayer { alpha = chrome.value }, if (full) onFull else onMinimize, extras.onSettings)
        CentreRow(player, full, Modifier.align(Alignment.Center).graphicsLayer { alpha = chrome.value; scaleX = centre.value; scaleY = centre.value })
    }

    val lift = animateFloatAsState(if (full && shown) 1f else 0f, tween(400, easing = Ease), label = "lift")
    val liftBy = 76.dp
    val bottomInset = if (full) insets.calculateBottomPadding() else 0.dp
    BottomInfo(
        player, full, shown,
        Modifier.align(Alignment.BottomStart).fillMaxWidth()
            .padding(start = if (full) 40.dp else 12.dp, end = if (full) 32.dp else 4.dp, bottom = if (full) 14.dp else 10.dp)
            .graphicsLayer { translationY = -(liftBy + bottomInset).toPx() * lift.value; alpha = if (full) lift.value else 1f },
        onFull,
    )
    PlayerLine(
        player, full, shown,
        Modifier.align(Alignment.BottomStart).fillMaxWidth().graphicsLayer { translationY = -(liftBy + bottomInset).toPx() * lift.value },
    )
    if (full) FullActions(player, shown, insets, Modifier.align(Alignment.BottomStart), extras)

    LevelBar(level == 1, PhoneIcons.sun, levelValue, Modifier.align(Alignment.CenterStart).padding(start = 64.dp))
    LevelBar(level == 2, PhoneIcons.volume, levelValue, Modifier.align(Alignment.CenterEnd).padding(end = 64.dp))

    SkipOffer(player, full, Modifier.align(Alignment.BottomEnd))
    EndScreen(player, full, insets)
    SleepScreen(player, full, insets, if (full) onFull else onMinimize)

    state.toast?.let {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 14.dp).background(Color(0xE6202024), CircleShape).padding(horizontal = 16.dp, vertical = 9.dp)) { Txt(it, 13f, weight = 700) }
    }
}

@Composable
private fun TopRow(player: Player, full: Boolean, insets: PaddingValues, modifier: Modifier, onDown: () -> Unit, onSettings: () -> Unit) {
    val state = player.state
    Row(
        modifier.fillMaxWidth().then(if (full) Modifier.padding(insets).padding(start = 18.dp, end = 18.dp, top = 6.dp) else Modifier.padding(start = 4.dp, end = 6.dp, top = 4.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconSpot(PlayerGlyphs.down, if (full) tr("toob_fullscreen") else tr("toob_back"), 28.dp, onClick = onDown)
        if (full) Column(Modifier.weight(1f).padding(start = 6.dp, end = 12.dp)) {
            Txt(state.title, 16f, weight = 700, spacing = -.01f)
            if (state.channel.isNotBlank()) Txt(state.channel, 12.5f, Modifier.padding(top = 1.dp), color = Color.White.copy(alpha = .72f))
        } else Spacer(Modifier.weight(1f))
        SleepPill(player)
        CaptionsButton(state.subtitlesOn) { player.press(PlayerButtons.CC) }
        IconSpot(PlayerGlyphs.gear, tr("toob_tab_settings"), 24.dp, onClick = onSettings)
    }
}

@Composable
private fun IconSpot(icon: ImageVector, label: String, size: Dp, area: Dp = 44.dp, alpha: Float = 1f, onClick: () -> Unit) {
    Box(Modifier.press(.86f, onClick = onClick).size(area), contentAlignment = Alignment.Center) {
        Glyph(icon, size, Color.White.copy(alpha = alpha), label = label)
    }
}

@Composable
private fun CaptionsButton(on: Boolean, onClick: () -> Unit) {
    val bar = animateFloatAsState(if (on) 1f else 0f, spring(.6f, 420f), label = "cc")
    Box(Modifier.press(.86f, checked = on, onClick = onClick).size(44.dp), contentAlignment = Alignment.Center) {
        Glyph(PlayerGlyphs.captions, 26.dp, Color.White.copy(alpha = if (on) 1f else .62f), label = tr("toob_btn_subtitles"))
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(20.dp, 2.5.dp).graphicsLayer { scaleX = bar.value; alpha = bar.value }.background(AppColors.Accent, CircleShape))
    }
}

@Composable
private fun CentreRow(player: Player, full: Boolean, modifier: Modifier) {
    val state = player.state
    val small = if (full) 38.dp else 34.dp
    val big = if (full) 64.dp else 56.dp
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(if (full) 44.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.press(.86f) { player.press(PlayerButtons.PREV) }.size(60.dp, 72.dp), contentAlignment = Alignment.Center) {
            Glyph(PhoneIcons.previous, small, label = tr("toob_btn_previous"))
        }
        PlayPause(state.playing, big) { player.togglePlay() }
        Box(Modifier.press(.86f) { player.press(PlayerButtons.NEXT) }.size(60.dp, 72.dp), contentAlignment = Alignment.Center) {
            Glyph(PhoneIcons.next, small, label = tr("toob_btn_next"))
        }
    }
}

@Composable
private fun PlayPause(playing: Boolean, size: Dp, onClick: () -> Unit) {
    val p = animateFloatAsState(if (playing) 1f else 0f, tween(260, easing = Ease), label = "pp")
    val label = tr(if (playing) "toob_btn_pause" else "toob_btn_play")
    Box(Modifier.press(.88f, onClick = onClick).size(size + 20.dp), contentAlignment = Alignment.Center) {
        Glyph(PlayerGlyphs.play, size, Color.White, Modifier.graphicsLayer { alpha = 1f - p.value; val s = 1f - .35f * p.value; scaleX = s; scaleY = s; rotationZ = -90f * p.value }, label = if (!playing) label else null)
        Glyph(PlayerGlyphs.pause, size, Color.White, Modifier.graphicsLayer { alpha = p.value; val s = .65f + .35f * p.value; scaleX = s; scaleY = s; rotationZ = 90f * (1f - p.value) }, label = if (playing) label else null)
    }
}

@Composable
private fun BottomInfo(player: Player, full: Boolean, shown: Boolean, modifier: Modifier, onFull: () -> Unit) {
    val state = player.state
    val visible = animateFloatAsState(if (shown) 1f else 0f, tween(300), label = "info")
    if (visible.value <= 0f) return
    Row(modifier.graphicsLayer { alpha = visible.value }, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (state.durationMs > 0) {
                val at = if (state.scrubMs >= 0) state.scrubMs else state.positionMs
                Txt(formatTime(at / 1000), 12.5f, weight = 700, tabular = true)
                Txt(" / ${formatTime(state.durationMs / 1000)}", 12.5f, color = Color.White.copy(alpha = .74f), weight = 600, tabular = true)
                val chapter = state.chapters.lastOrNull { it.startMs <= at }?.title
                if (!chapter.isNullOrBlank()) Txt("  ·  $chapter", 12.5f, Modifier.weight(1f, fill = false), weight = 600)
            }
        }
        IconSpot(if (full) PlayerGlyphs.exitFull else PlayerGlyphs.enterFull, tr("toob_fullscreen"), 24.dp, onClick = onFull)
    }
}

@Composable
private fun PlayerLine(player: Player, full: Boolean, shown: Boolean, modifier: Modifier) {
    val state = player.state
    val scrubbing = state.scrubMs >= 0
    val thick = animateFloatAsState(if (scrubbing) 1.9f else if (shown) 1f else .72f, spring(.7f, 500f), label = "thick")
    val knob = animateFloatAsState(if (scrubbing) 1.55f else if (shown) 1f else 0f, spring(.55f, 420f), label = "knob")
    val density = LocalDensity.current
    val positionLabel = tr("toob_player_position")
    val spoken = "${formatTime(state.positionMs / 1000)} / ${formatTime(state.durationMs / 1000)}"
    val played = if (state.durationMs > 0) (state.positionMs / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    BoxWithConstraints(modifier.height(30.dp)) {
        val widthPx = with(density) { maxWidth.toPx() }
        if (scrubbing && state.durationMs > 0) ScrubPreview(state, full, widthPx)
        Box(
            Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = positionLabel
                    stateDescription = spoken
                    progressBarRangeInfo = ProgressBarRangeInfo(played, 0f..1f)
                    setProgress { fraction ->
                        player.scrubTo(fraction)
                        player.finishScrub()
                        true
                    }
                }
                .pointerInput(player) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        player.scrubTo(down.position.x / size.width)
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (drag != null) horizontalDrag(drag.id) { change ->
                            player.scrubTo(change.position.x / size.width)
                            change.consume()
                        }
                        player.finishScrub()
                    }
                }
                .drawBehind {
                    val h = 3.dp.toPx() * thick.value
                    val base = 1.5.dp.toPx()
                    val top = size.height - base - h / 2f
                    val total = state.durationMs.toFloat()
                    if (total <= 0f) {
                        drawRect(Color.White.copy(alpha = .26f), Offset(0f, top), Size(size.width, h))
                        return@drawBehind
                    }
                    val gap = 2.dp.toPx()
                    val cuts = listOf(0f) + state.chapters.map { it.startMs / total }.filter { it > .002f && it < .998f } + 1f
                    val at = ((if (state.scrubMs >= 0) state.scrubMs else state.positionMs) / total).coerceIn(0f, 1f)
                    val loaded = (state.bufferedMs / total).coerceIn(0f, 1f)
                    fun part(from: Float, to: Float, color: Color) {
                        for (i in 0 until cuts.size - 1) {
                            val a = maxOf(from, cuts[i])
                            val b = minOf(to, cuts[i + 1])
                            if (b <= a) continue
                            val x = a * size.width + if (i > 0 && a == cuts[i]) gap / 2 else 0f
                            val end = b * size.width - if (i < cuts.size - 2 && b == cuts[i + 1]) gap / 2 else 0f
                            if (end > x) drawRect(color, Offset(x, top), Size(end - x, h))
                        }
                    }
                    part(0f, 1f, Color.White.copy(alpha = .26f))
                    part(0f, loaded, Color.White.copy(alpha = .5f))
                    state.segments.forEach { s -> if (s.end > s.start) part(s.start, s.end, s.color) }
                    part(0f, at, AppColors.Accent)
                    if (knob.value > .01f) drawCircle(AppColors.Accent, 6.5.dp.toPx() * knob.value, Offset(at * size.width, top + h / 2f))
                }
        )
    }
}

@Composable
private fun BoxScope.ScrubPreview(state: PlayerUiState, full: Boolean, widthPx: Float) {
    val density = LocalDensity.current
    val w = if (full) 176.dp else 128.dp
    val h = if (full) 99.dp else 72.dp
    val at = state.scrubMs
    val fraction = (at / state.durationMs.toFloat()).coerceIn(0f, 1f)
    val chapter = state.chapters.lastOrNull { it.startMs <= at }?.title
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(.7f, 420f)) }
    val boxW = with(density) { w.toPx() }
    val edge = with(density) { 10.dp.toPx() }
    val x = (fraction * widthPx - boxW / 2f).coerceIn(edge, (widthPx - boxW - edge).coerceAtLeast(edge))
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .wrapContentHeight(Alignment.Bottom, unbounded = true)
            .offset { IntOffset(x.roundToInt(), -(40.dp).roundToPx()) }
            .width(w)
            .graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 10.dp.toPx(); val s = .92f + .08f * appear.value; scaleX = s; scaleY = s },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val bitmap = state.bubbleBitmap
        if (state.hasThumbnails && bitmap != null) {
            Image(bitmap, null, Modifier.size(w, h).clip(RoundedCornerShape(9.dp)).border(1.5.dp, Color.White, RoundedCornerShape(9.dp)), contentScale = ContentScale.Crop)
        }
        Txt(formatTime(at / 1000), 13f, Modifier.padding(top = if (state.hasThumbnails && state.bubbleBitmap != null) 5.dp else 0.dp), weight = 700, tabular = true, shadow = true)
        if (!chapter.isNullOrBlank()) Txt(chapter, 11.5f, color = Color.White.copy(alpha = .85f), align = TextAlign.Center, shadow = true)
    }
}

@Composable
private fun BoxScope.SeekFeedback(side: Int, count: Int, token: Int) {
    var shownSide by remember { mutableIntStateOf(1) }
    if (side != 0) shownSide = side
    val right = shownSide > 0
    AnimatedVisibility(side != 0, Modifier.align(if (right) Alignment.CenterEnd else Alignment.CenterStart).fillMaxHeight().fillMaxWidth(.46f), enter = fadeIn(tween(150)), exit = fadeOut(tween(350))) {
        val ripple = remember { Animatable(0f) }
        LaunchedEffect(token) { ripple.snapTo(0f); ripple.animateTo(1f, tween(650, easing = Ease)) }
        val arrows = rememberInfiniteTransition(label = "arrows").animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "arrowsV")
        Box(
            Modifier.fillMaxSize().clipToBounds().drawBehind {
                val r = size.height * .75f
                val cx = if (right) r else size.width - r
                drawCircle(Color.White.copy(alpha = .2f), r, Offset(cx, size.height / 2f))
                val t = ripple.value
                drawCircle(Color.White.copy(alpha = .22f * (1f - t)), 150.dp.toPx() * (.2f + 1.3f * t), Offset(if (right) size.width else 0f, size.height / 2f))
            },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.graphicsLayer { scaleX = if (right) 1f else -1f }, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    repeat(3) { i ->
                        val phase = ((arrows.value * 1.5f - i * .16f) % 1f + 1f) % 1f
                        Glyph(PlayerGlyphs.arrow, 15.dp, Color.White, Modifier.graphicsLayer { alpha = .3f + .7f * (1f - phase) })
                    }
                }
                Txt(tr("toob_seek_seconds", count * 10), 13f, Modifier.padding(top = 6.dp), weight = 700, shadow = true)
            }
        }
    }
}

@Composable
private fun LoadingLayer(state: PlayerUiState, videoId: String?) {
    val source = LocalDeArrow.current
    if (state.startLoading) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            RemoteImage(state.thumbnailUrls, null, Modifier.fillMaxSize().graphicsLayer { alpha = if (state.waiting) .3f else .5f }, placeholder = Color.Black, decodeWidth = 960, decodeHeight = 540)
            state.calm?.imageUrl?.let { RemoteImage(listOf(it), null, Modifier.fillMaxSize().graphicsLayer { alpha = if (state.waiting) .3f else .5f }, placeholder = Color.Transparent, decodeWidth = 960, decodeHeight = 540) { videoId?.let { id -> source?.imageFailed(id) } } }
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (state.waiting) {
            Txt(state.title, 19f, Modifier.padding(horizontal = 28.dp), weight = 800, lines = 4, line = 1.25f, spacing = -.02f, align = TextAlign.Center)
        } else {
            val turn by rememberInfiniteTransition(label = "turn").animateFloat(0f, 360f, infiniteRepeatable(tween(1050, easing = LinearEasing)), label = "turnV")
            Box(Modifier.size(54.dp).graphicsLayer { rotationZ = turn }.drawBehind {
                val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = .16f), style = stroke)
                drawArc(AppColors.Accent, -90f, 110f, false, style = stroke)
            })
        }
    }
}

@Composable
private fun LevelBar(shown: Boolean, icon: ImageVector, value: Float, modifier: Modifier) {
    AnimatedVisibility(shown, modifier, enter = fadeIn(tween(150)) + scaleIn(spring(.55f, 420f), .8f), exit = fadeOut(tween(300)) + scaleOut(tween(300), .9f)) {
        Column(
            Modifier.size(42.dp, 168.dp).background(Color(0xB83A3A3C), CircleShape).border(1.dp, Color.White.copy(alpha = .14f), CircleShape).padding(top = 12.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Glyph(icon, 18.dp)
            Box(Modifier.padding(top = 10.dp).weight(1f).width(4.dp).background(Color.White.copy(alpha = .24f), CircleShape), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(value.coerceIn(0f, 1f)).background(Color.White, CircleShape))
            }
        }
    }
}

@Composable
private fun FullActions(player: Player, shown: Boolean, insets: PaddingValues, modifier: Modifier, extras: PlayerExtras) {
    val state = player.state
    AnimatedVisibility(
        shown && state.scrubMs < 0, modifier.fillMaxWidth(),
        enter = slideInVertically(tween(450, easing = Ease)) { it } + fadeIn(tween(300)), exit = slideOutVertically(tween(300, easing = Ease)) { it } + fadeOut(tween(200)),
    ) {
        val fill = Color.White.copy(alpha = .16f)
        val comments = LocalFeatures.current.comments
        LazyRow(
            Modifier.fillMaxWidth().padding(bottom = insets.calculateBottomPadding() + 18.dp),
            contentPadding = PaddingValues(start = insets.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr) + 40.dp, end = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.height(40.dp).background(fill, CircleShape), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.press(.94f) { player.pressMeta(1) }.fillMaxHeight().padding(start = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Glyph(PhoneIcons.like, 19.dp, if (state.liked) AppColors.Accent else Color.White, label = tr("toob_like"))
                        if (state.likeCount.isNotBlank()) Txt(state.likeCount, 14f, weight = 600, tabular = true)
                    }
                    Box(Modifier.size(1.dp, 22.dp).background(Color.White.copy(alpha = .2f)))
                    Box(Modifier.press(.94f) { player.pressMeta(2) }.fillMaxHeight().padding(start = 12.dp, end = 14.dp), contentAlignment = Alignment.Center) {
                        Glyph(PhoneIcons.dislike, 19.dp, if (state.disliked) AppColors.Accent else Color.White, label = tr("toob_dislike"))
                    }
                }
            }
            if (comments) item { Pill(tr("toob_comments_pill"), PhoneIcons.comment, height = 40.dp, fill = fill) { player.pressMeta(3) } }
            item { Pill(tr("toob_watch_later"), PlayerGlyphs.save, height = 40.dp, fill = fill) { player.watchLater() } }
            item { Pill(tr("toob_more_share"), PhoneIcons.share, height = 40.dp, fill = fill, onClick = extras.onShare) }
            item { RoundButton(PhoneIcons.dots, tr("toob_btn_more"), 40.dp, 19.dp, fill = fill) { player.press(PlayerButtons.MORE) } }
        }
    }
}

@Composable
private fun SkipOffer(player: Player, full: Boolean, modifier: Modifier) {
    val pill = player.state.pill
    AnimatedVisibility(
        pill != null && !player.state.pillLeaving && !player.sleep.stopped, modifier.padding(start = 12.dp, end = if (full) 32.dp else 12.dp, bottom = if (full) 100.dp else 44.dp),
        enter = slideInVertically(spring(.7f, 400f)) { it } + fadeIn(), exit = slideOutVertically(tween(300)) { it } + fadeOut(tween(250)),
    ) {
        if (pill != null) Row(
            Modifier.press(.95f) { player.pressPill() }.widthIn(max = 300.dp).background(Color(0xF21B1B1E), RoundedCornerShape(20.dp)).padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(Modifier.size(9.dp).background(pill.color, CircleShape))
            val text = when {
                pill.audio -> pill.action?.substringAfter("· ")?.trim() ?: pill.label
                pill.undo -> tr("toob_pill_skipped", pill.label)
                else -> tr("toob_pill_skip", pill.label)
            }
            Txt(text, 13f, weight = 700, lines = 2, line = 1.25f)
        }
    }
}

@Composable
private fun BoxScope.EndScreen(player: Player, full: Boolean, insets: PaddingValues) {
    val state = player.state
    val next = state.next
    AnimatedVisibility(state.endCard && next != null, Modifier.fillMaxSize(), enter = fadeIn(tween(300)), exit = fadeOut(tween(250))) {
        Box(Modifier.fillMaxSize().background(Color(0xCC000000)).press(1f) {}.then(if (full) Modifier.padding(insets) else Modifier), contentAlignment = Alignment.Center) {
            if (next != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(tr("toob_next_up").uppercase(), 11.5f, color = Color.White.copy(alpha = .7f), weight = 700, spacing = .08f)
                Row(Modifier.padding(top = 8.dp).widthIn(max = 330.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(112.dp, 63.dp).clip(RoundedCornerShape(9.dp)).background(AppColors.SurfaceRaised), contentAlignment = Alignment.Center) {
                        CalmImage(next.calmId, listOf(next.imageUrl), null, Modifier.fillMaxSize())
                        Box(Modifier.fillMaxSize().background(Color(0x59000000)))
                        val left = (state.endRemainingMs / 10_000f).coerceIn(0f, 1f)
                        Box(Modifier.size(38.dp).drawBehind {
                            val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                            drawCircle(Color.White.copy(alpha = .3f), style = stroke)
                            drawArc(Color.White, -90f, 360f * left, false, style = stroke)
                        }, contentAlignment = Alignment.Center) {
                            Txt("${((state.endRemainingMs + 999) / 1000).coerceAtLeast(0)}", 14f, weight = 800, tabular = true)
                        }
                    }
                    Column(Modifier.weight(1f, fill = false)) {
                        Txt(rememberBranding(next.calmId)?.title ?: next.title, 14f, weight = 700, lines = 2, line = 1.25f)
                        if (next.channel.isNotBlank()) Txt(next.channel, 12f, Modifier.padding(top = 2.dp), color = Dim)
                    }
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoundButton(PlayerGlyphs.replay, tr("toob_replay"), 36.dp, 18.dp, fill = Color.White.copy(alpha = .16f)) { player.replay() }
                    Box(Modifier.press(.94f) { player.stayHere() }.height(36.dp).background(Color.White.copy(alpha = .16f), CircleShape).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Txt(tr("toob_cancel"), 14f, weight = 700)
                    }
                    Box(Modifier.press(.94f) { player.playNext() }.height(36.dp).background(Color.White, CircleShape).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Txt(tr("toob_play_now"), 14f, weight = 700, color = Ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepPill(player: Player) {
    val label = player.sleepLabel() ?: return
    val name = tr("toob_sleep_timer")
    Row(
        Modifier.press(.92f) { player.openSleepMenu() }.semantics { contentDescription = name; stateDescription = label }.padding(horizontal = 4.dp, vertical = 7.dp).height(30.dp)
            .background(AppColors.Accent.copy(alpha = .9f), CircleShape).padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Glyph(PhoneIcons.moon, 15.dp)
        Txt(label, 12.5f, weight = 800, tabular = true)
    }
}

@Composable
private fun BoxScope.SleepScreen(player: Player, full: Boolean, insets: PaddingValues, onDown: () -> Unit) {
    AnimatedVisibility(player.sleep.stopped, Modifier.fillMaxSize(), enter = fadeIn(tween(400)), exit = fadeOut(tween(250))) {
        Box(Modifier.fillMaxSize().background(Color(0xD6000000)).press(1f) {}) {
            SleepNotice(Modifier.align(Alignment.Center)) { player.resume() }
            Box(Modifier.align(Alignment.TopStart).then(if (full) Modifier.padding(insets).padding(start = 18.dp, top = 6.dp) else Modifier.padding(start = 4.dp, top = 4.dp))) {
                IconSpot(PlayerGlyphs.down, if (full) tr("toob_fullscreen") else tr("toob_back"), 28.dp, alpha = .5f, onClick = onDown)
            }
        }
    }
}

@Composable
internal fun SleepNotice(modifier: Modifier, onResume: () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.25f))) {
        Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Glyph(PhoneIcons.moon, 34.dp, Color(0xFFFF5A62))
            Txt(tr("toob_sleep_paused"), 19f, Modifier.padding(top = 8.dp), weight = 800, lines = 2, line = 1.2f, spacing = -.02f, align = TextAlign.Center)
            Txt(tr("toob_sleep_paused_body"), 13f, Modifier.padding(top = 4.dp), color = Dim, lines = 2, line = 1.3f, align = TextAlign.Center)
            WhiteButton(tr("toob_continue_watching"), modifier = Modifier.padding(top = 12.dp), height = 40.dp, onClick = onResume)
        }
    }
}

private val Speeds = listOf(.25f, .5f, .75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

private fun speedName(value: Float, normal: String): String {
    if (kotlin.math.abs(value - 1f) < .001f) return normal
    val hundred = (value * 100f).roundToInt()
    val whole = hundred / 100
    val rest = (hundred % 100).toString().padStart(2, '0').trimEnd('0')
    return (if (rest.isEmpty()) "$whole" else "$whole${Words.decimal}$rest") + "×"
}

@Composable
internal fun PlayerSettingsSheet(open: Boolean, player: Player?, wide: Boolean, foot: Dp, onClose: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    LaunchedEffect(open) { if (open) page = 0 }
    val scope = rememberCoroutineScope()
    fun later(action: () -> Unit) {
        onClose()
        scope.launch { delay(220); action() }
    }
    Sheet(open && player != null, wide, foot, tall = false, onClose = onClose) {
        val p = player ?: return@Sheet
        AnimatedContent(page, transitionSpec = { (fadeIn(tween(250)) + slideInHorizontally(spring(.8f, 380f)) { if (targetState > initialState) it / 14 else -it / 14 }) togetherWith fadeOut(tween(120)) }, label = "playerSettings") { shownPage ->
            if (shownPage == 0) Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                if (wide) Txt(tr("toob_tab_settings"), 18f, Modifier.padding(start = 20.dp, bottom = 8.dp), weight = 800)
                val normal = tr("toob_speed_normal")
                SettingRow(PlayerGlyphs.quality, tr("toob_btn_quality"), p.state.qualityLabel) { later { p.press(PlayerButtons.QUALITY) } }
                SettingRow(PlayerGlyphs.speed, tr("toob_speed_title"), speedName(p.speed, normal)) { page = 1 }
                SettingRow(PlayerGlyphs.captions, tr("toob_btn_subtitles"), tr(if (p.state.subtitlesOn) "toob_on" else "toob_off")) { later { p.press(PlayerButtons.CC) } }
                var loop by remember { mutableStateOf(p.looping) }
                SettingRow(PlayerGlyphs.loop, tr("toob_loop"), null, toggle = loop) { loop = !loop; p.setLooping(loop) }
                SettingRow(PhoneIcons.dots, tr("toob_more_options"), null) { later { p.press(PlayerButtons.MORE) } }
            } else SpeedPage(p) { page = 0 }
        }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, label: String, value: String?, toggle: Boolean? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().press(.985f, checked = toggle, onClick = onClick).height(56.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(icon, 24.dp)
        Txt(label, 15f, Modifier.weight(1f).padding(start = 16.dp), weight = 600)
        if (toggle != null) Toggle(toggle) else {
            if (!value.isNullOrBlank()) Txt(value, 14f, Modifier.padding(start = 8.dp).widthIn(max = 150.dp), color = Dim)
            Glyph(PhoneIcons.right, 20.dp, Color.White.copy(alpha = .5f), Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun SpeedPage(player: Player, onBack: () -> Unit) {
    var value by remember { mutableFloatStateOf(player.speed) }
    fun set(v: Float) {
        value = ((v * 20f).roundToInt() / 20f).coerceIn(.25f, 2f)
        player.setSpeed(value)
    }
    val normal = tr("toob_speed_normal")
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconSpot(PhoneIcons.left, tr("toob_back"), 24.dp, onClick = onBack)
            Txt(tr("toob_speed_title"), 16f, Modifier.padding(start = 6.dp), weight = 700)
        }
        Txt(speedName(value, normal).let { if (it == normal) "1×" else it }, 30f, Modifier.fillMaxWidth().padding(top = 2.dp), weight = 800, align = TextAlign.Center, tabular = true)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(PlayerGlyphs.minus, "-", 44.dp, 20.dp, fill = Color(0xFF2C2C2E)) { set(value - .05f) }
            SpeedSlider(value, Modifier.weight(1f).padding(horizontal = 14.dp)) { set(it) }
            RoundButton(PlayerGlyphs.plus, "+", 44.dp, 20.dp, fill = Color(0xFF2C2C2E)) { set(value + .05f) }
        }
        Speeds.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { s ->
                    val on = kotlin.math.abs(s - value) < .001f
                    Box(
                        Modifier.weight(1f).press(.94f) { set(s) }.height(40.dp).background(if (on) Color.White else Color(0xFF2C2C2E), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Txt(speedName(s, normal), 13.5f, weight = 700, color = if (on) Ink else Color.White, tabular = true) }
                }
            }
        }
    }
}

@Composable
private fun SpeedSlider(value: Float, modifier: Modifier, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    Box(
        modifier
            .height(44.dp)
            .pointerInput(Unit) {
                fun at(x: Float) = .25f + 1.75f * (x / size.width).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    change(at(down.position.x))
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                    if (drag != null) horizontalDrag(drag.id) { c -> change(at(c.position.x)); c.consume() }
                }
            }
            .drawBehind {
                val y = size.height / 2f
                val f = ((value - .25f) / 1.75f).coerceIn(0f, 1f)
                drawLine(Color.White.copy(alpha = .22f), Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White, Offset(0f, y), Offset(size.width * f, y), 4.dp.toPx(), StrokeCap.Round)
                drawCircle(Color.White, 11.dp.toPx(), Offset(size.width * f, y))
            }
    )
}
