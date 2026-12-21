package watch.toob.tv.redesign.ui

import watch.toob.tv.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import watch.toob.tv.redesign.player.PlayerUiState
import kotlin.math.max
import kotlin.math.min

private val LoaderRed = Color(0xFFE50914)
private val LetterBrush = Brush.verticalGradient(listOf(Color(0xFFFF4A4A), Color(0xFFE50914), Color(0xFF8C050D)))
private const val LOOP_SEC = 2.0f

@Composable
private fun BoxScope.WaitingNotice(state: PlayerUiState) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(700, easing = Smooth)) }
    Column(
        Modifier
            .align(Alignment.Center)
            .graphicsLayer {
                this.alpha = appear.value
                translationY = 40f * (1f - appear.value)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.channel.isNotBlank()) ChannelAvatar(url = state.channelIconUrl, initial = state.channel.take(1), size = 128)
        PText(
            state.title, size = 64, weight = 900, spacing = -0.035f, maxLines = 3, lineHeight = 1.1f, align = TextAlign.Center,
            modifier = Modifier.padding(top = 40.px).width(1300.px),
        )
        val sub = listOf(state.channel, state.meta).filter { it.isNotBlank() }.distinct().joinToString("  ·  ")
        if (sub.isNotBlank()) {
            PText(
                sub, size = 28, weight = 600, color = Color.White.copy(alpha = 0.65f), align = TextAlign.Center,
                modifier = Modifier.padding(top = 18.px).width(1300.px),
            )
        }
    }
}

@Composable
internal fun StartLoader(state: PlayerUiState) {
    val alpha = animateFloatAsState(if (state.startLoading) 1f else 0f, tween(if (state.startLoading) 150 else 450), label = "startLoader")
    val show by remember { derivedStateOf { state.startLoading || alpha.value > 0.01f } }
    if (!show) return

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .graphicsLayer { this.alpha = alpha.value; compositingStrategy = CompositingStrategy.ModulateAlpha }
    ) {
        RemoteImage(
            urls = state.thumbnailUrls,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = 0.32f; compositingStrategy = CompositingStrategy.ModulateAlpha },
            placeholder = Color.Black,
            decodeWidth = 960,
            decodeHeight = 540,
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(210.px)
                .baked(key = "pl.loadFoot") {
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6050508))))
                }
        )

        if (state.waiting) {
            WaitingNotice(state)
            return@Box
        }

        val loop = rememberInfiniteTransition(label = "startLoop")
        val t = loop.animateFloat(0f, 1f, infiniteRepeatable(tween((LOOP_SEC * 1000).toInt(), easing = LinearEasing), RepeatMode.Restart), label = "t")

        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = 300.px)
                .graphicsLayer {
                    val s = 1f + 0.1f * (1f - alpha.value)
                    scaleX = s; scaleY = s
                }
        ) {
            LoaderMark(t = { t.value })
        }

        PText(
            stringResource(R.string.toob_loading),
            size = 24, weight = 700, color = Color.White.copy(alpha = 0.72f), spacing = 0.3f,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = 603.px),
        )

        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 120.px, bottom = 110.px),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelAvatar(url = state.channelIconUrl, initial = state.channel.take(1), size = 76)
            Column(Modifier.padding(start = 24.px)) {
                PText(state.title, size = 50, weight = 900, spacing = -0.035f, maxLines = 2, lineHeight = 1.05f, modifier = Modifier.width(1400.px))
                if (state.channel.isNotBlank() || state.meta.isNotBlank()) {
                    PText(
                        listOf(state.channel, state.meta).filter { it.isNotBlank() }.joinToString("  ·  "),
                        size = 26, weight = 600, color = Color.White.copy(alpha = 0.65f), modifier = Modifier.padding(top = 8.px).width(1400.px),
                    )
                }
            }
        }
    }
}

@Composable
private fun LoaderMark(t: () -> Float) {
    val k = 3.3f
    val ringSize = (54f * k / 2f).dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy((-2f * k / 2f).dp)) {
        LoaderLetter("T", delaySec = 0f, k = k, t = t)
        Canvas(Modifier.size(ringSize).graphicsLayer { alpha = lit(t(), 0.1f); compositingStrategy = CompositingStrategy.ModulateAlpha }) {
            drawRing(LoaderRed, 1f)
        }
        Canvas(Modifier.size(ringSize)) {
            val p = t()
            drawRing(LoaderRed, 0.26f)
            drawArcProgress(p)
            drawTriangle(p)
        }
        LoaderLetter("B", delaySec = 0.3f, k = k, t = t)
    }
}

@Composable
private fun LoaderLetter(text: String, delaySec: Float, k: Float, t: () -> Float) {
    androidx.compose.foundation.text.BasicText(
        text,
        modifier = Modifier.graphicsLayer { alpha = lit(t(), delaySec); compositingStrategy = CompositingStrategy.ModulateAlpha },
        style = TextStyle(
            brush = LetterBrush,
            fontFamily = InterFamily,
            fontSize = (62f * k / 2f).sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.05f).em,
        ),
        softWrap = false,
    )
}

private fun lit(phase: Float, delaySec: Float): Float {
    var p = phase - delaySec / LOOP_SEC
    p -= Math.floor(p.toDouble()).toFloat()
    return when {
        p < 0.12f -> 0.26f + 0.74f * (p / 0.12f)
        p < 0.88f -> 1f
        else -> 1f - 0.74f * ((p - 0.88f) / 0.12f)
    }
}

private fun DrawScope.drawRing(color: Color, alpha: Float) {
    val u = size.width / 54f
    drawCircle(color.copy(alpha = alpha), radius = 20.7f * u, center = center, style = Stroke(width = 10.2f * u))
}

private fun DrawScope.drawArcProgress(p: Float) {
    val u = size.width / 54f
    val start: Float
    val sweep: Float
    when {
        p < 0.46f -> { start = -90f; sweep = 360f * easeInOut(p / 0.46f) }
        p < 0.76f -> { start = -90f; sweep = 360f }
        else -> { val e = easeInOut((p - 0.76f) / 0.24f); start = -90f + 360f * e; sweep = 360f * (1f - e) }
    }
    if (sweep <= 0.5f) return
    drawArc(
        color = LoaderRed,
        startAngle = start,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(center.x - 21f * u, center.y - 21f * u),
        size = Size(42f * u, 42f * u),
        style = Stroke(width = 9.6f * u),
    )
}

private fun DrawScope.drawTriangle(p: Float) {
    val u = size.width / 54f
    val s: Float
    val a: Float
    when {
        p < 0.38f -> { s = 0.7f; a = 0.25f }
        p < 0.48f -> { val e = (p - 0.38f) / 0.10f; s = 0.7f + 0.5f * e; a = 0.25f + 0.75f * e }
        p < 0.56f -> { val e = (p - 0.48f) / 0.08f; s = 1.2f - 0.2f * e; a = 1f }
        p < 0.90f -> { s = 1f; a = 1f }
        else -> { val e = (p - 0.90f) / 0.10f; s = 1f - 0.3f * e; a = 1f - 0.75f * e }
    }
    val path = Path().apply {
        moveTo(center.x + (22f - 27f) * u * s, center.y + (17.5f - 27f) * u * s)
        lineTo(center.x + (37f - 27f) * u * s, center.y + (27f - 27f) * u * s)
        lineTo(center.x + (22f - 27f) * u * s, center.y + (36.5f - 27f) * u * s)
        close()
    }
    drawPath(path, Color.White.copy(alpha = a))
}

private fun easeInOut(x: Float): Float {
    val c = min(1f, max(0f, x))
    return c * c * (3f - 2f * c)
}

@Composable
internal fun ChannelAvatar(url: String?, initial: String, size: Int) {
    Box(
        Modifier
            .size(size.px)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFFE08A3C), Color(0xFF9A3412)))),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            RemoteImage(
                urls = listOf(url), contentDescription = null, modifier = Modifier.fillMaxSize(),
                decodeWidth = 160, decodeHeight = 160, placeholder = Color.Transparent,
            )
        } else {
            PText(initial.uppercase(), size = (size * 0.44f).toInt(), weight = 800)
        }
    }
}

@Composable
internal fun BufferingLoader(state: PlayerUiState) {
    val alpha = animateFloatAsState(if (state.buffering) 1f else 0f, tween(if (state.buffering) 150 else 300), label = "bufLoader")
    val show by remember { derivedStateOf { state.buffering || alpha.value > 0.01f } }
    if (!show) return

    val loop = rememberInfiniteTransition(label = "bufLoop")
    val t = loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "bt")

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value; compositingStrategy = CompositingStrategy.ModulateAlpha }
    ) {
        val compact = state.visible
        if (!compact) Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = 170.px)
                .size(400.px)
                .baked(key = "pl.plate") {
                    drawRect(
                        Brush.radialGradient(
                            0f to Color(0x47000000), 0.4f to Color(0x29000000), 0.66f to Color.Transparent,
                            center = center, radius = size.minDimension / 2f,
                        )
                    )
                }
        )
        Canvas(
            if (compact) Modifier.align(Alignment.TopEnd).offset(x = (-64).px, y = 12.px).size(150.px)
            else Modifier.align(Alignment.TopCenter).offset(y = 300.px).size(400.px)
        ) {
            drawPulseMark(t.value)
        }
        PText(
            stringResource(R.string.toob_loading_short),
            size = 26, weight = 600, color = Color.White.copy(alpha = 0.85f),
            modifier = if (compact) Modifier.align(Alignment.TopEnd).offset(x = (-210).px, y = 70.px)
            else Modifier.align(Alignment.TopCenter).offset(y = 630.px),
            align = TextAlign.Center,
        )
    }
}

internal fun DrawScope.drawPulseMark(tt: Float) {
    val u = size.width / 400f
    val c = center
    for (n in 0 until 3) {
        var p = tt - 0.6f * n / 1.8f
        p -= Math.floor(p.toDouble()).toFloat()
        val e = 1f - (1f - p) * (1f - p) * (1f - p)
        val r = 25.2f * 2f * u * (1f + 1.1f * e)
        drawCircle(LoaderRed.copy(alpha = 0.85f * (1f - p)), radius = r, center = c, style = Stroke(width = 1.6f * 2f * u))
    }
    var b = tt * 3f
    b -= Math.floor(b.toDouble()).toFloat()
    val beat = when {
        b < 0.14f -> 1f + 0.09f * (b / 0.14f)
        b < 0.40f -> 1.09f - 0.09f * ((b - 0.14f) / 0.26f)
        else -> 1f
    }
    withTransform({ scale(beat, beat, pivot = c) }) {
        drawCircle(LoaderRed, radius = 20.7f * 2f * u, center = c, style = Stroke(width = 10.2f * 2f * u))
        val ox = c.x - 27f * 2f * u
        val oy = c.y - 27f * 2f * u
        val path = Path().apply {
            moveTo(ox + 22f * 2f * u, oy + 17.5f * 2f * u)
            lineTo(ox + 37f * 2f * u, oy + 27f * 2f * u)
            lineTo(ox + 22f * 2f * u, oy + 36.5f * 2f * u)
            close()
        }
        drawPath(path, Color.White)
    }
}
