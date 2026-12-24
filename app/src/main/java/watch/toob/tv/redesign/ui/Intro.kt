@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt

private const val INTRO_MS = 2_800f
private const val LETTER_START_MS = 60f
private const val LETTER_STEP_MS = 80f
private const val LETTER_MS = 620f
private const val GLINT_START_MS = 780f
private const val GLINT_MS = 1_000f
private const val FLY_START_MS = 1_800f
private const val FLY_MS = 700f
private const val REVEAL_START_MS = 2_140f
private const val REVEAL_MS = 640f
private const val SHIFT_MS = 660f

private const val BIG_SCALE = 4.3f
private const val PULSE_MS = 2_400f
private const val MAX_STEP_MS = 34f

private const val SETTLE_MS = 300f
private const val IMAGE_LIMIT_MS = 1_200f
private const val STEADY_LIMIT_MS = 1_500f
private const val WAIT_LIMIT_MS = 9_000f
private const val STEADY_FRAMES = 8
private const val START_LIMIT_MS = 700f
private const val START_FRAMES = 4

private val FlyEasing = CubicBezierEasing(0.6f, 0f, 0.2f, 1f)

internal object ImageLoads {
    var pending = 0
}

class IntroState(enabled: Boolean) {
    var done by mutableStateOf(!enabled)
        internal set
    var active = false
        internal set
    internal var contentReady by mutableStateOf(false)
    internal var landsInBar by mutableStateOf(true)
    internal var playing by mutableStateOf(false)
    internal var time by mutableFloatStateOf(0f)
    internal var waited by mutableFloatStateOf(0f)
    internal var held by mutableFloatStateOf(0f)
    internal var flying by mutableStateOf(false)
}

internal val LocalIntro = staticCompositionLocalOf { IntroState(false) }

private fun part(time: Float, start: Float, length: Float) = ((time - start) / length).coerceIn(0f, 1f)

private fun mix(from: Float, to: Float, p: Float) = from + (to - from) * p

internal fun Modifier.introContent(intro: IntroState): Modifier = graphicsLayer {
    if (intro.done) return@graphicsLayer
    if (!intro.flying) {
        alpha = if (intro.held > 0f && intro.contentReady) 1f else 0f
        return@graphicsLayer
    }
    val t = intro.time
    alpha = if (t < REVEAL_START_MS) 0f else 1f
    translationY = 24.dp.toPx() * (1f - Smooth.transform(part(t, REVEAL_START_MS, SHIFT_MS)))
}

@Composable
internal fun IntroOverlay(intro: IntroState) {
    val focused by rememberUpdatedState(LocalWindowInfo.current.isWindowFocused)
    val view = LocalView.current

    DisposableEffect(intro) {
        intro.active = true
        onDispose { intro.active = false }
    }

    LaunchedEffect(intro) {
        val slowFrame = 1_500f / (view.display?.refreshRate?.takeIf { it > 1f } ?: 60f)
        var last = withFrameNanos { it }
        suspend fun frame(): Float {
            val now = withFrameNanos { it }
            val step = (now - last) / 1_000_000f
            last = now
            return step
        }

        var settled = 0f
        var steady = 0
        var ready = false
        while (!ready) {
            val step = frame()
            if (!focused) {
                settled = 0f
                steady = 0
                continue
            }
            val counted = min(step, 1_000f)
            intro.waited += counted
            settled = if (intro.contentReady) settled + counted else 0f
            steady = if (step < slowFrame) steady + 1 else 0
            if (!intro.playing) {
                intro.playing = steady >= START_FRAMES || intro.waited >= START_LIMIT_MS
                continue
            }
            intro.time = min(FLY_START_MS, intro.time + min(step, MAX_STEP_MS))
            if (intro.time < FLY_START_MS) continue
            intro.held += min(step, MAX_STEP_MS)
            val imagesReady = ImageLoads.pending <= 0 || settled >= IMAGE_LIMIT_MS
            val calm = steady >= STEADY_FRAMES || settled >= STEADY_LIMIT_MS
            ready = settled >= SETTLE_MS && imagesReady && calm || intro.waited >= WAIT_LIMIT_MS
        }

        intro.flying = true
        while (intro.time < INTRO_MS) {
            intro.time = min(INTRO_MS, intro.time + min(frame(), MAX_STEP_MS))
        }
        intro.done = true
    }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val time = intro.time
                val cover = 1f - Smooth.transform(part(time, REVEAL_START_MS, REVEAL_MS))
                if (cover > 0f) drawRect(Color.Black, alpha = cover)
                drawGlow(intro)
                if (intro.playing) drawMark(intro)
            }
    )
}

private fun DrawScope.drawGlow(intro: IntroState) {
    val calm = part(intro.waited, 0f, 900f) * (0.42f - 0.18f * cos(intro.waited / PULSE_MS * 2f * PI.toFloat()))
    val rise = FastOutSlowInEasing.transform(part(intro.time, 0f, 700f))
    val fall = 1f - FastOutSlowInEasing.transform(part(intro.time, FLY_START_MS, 600f))
    val breath = 1f - 0.3f * (0.5f - 0.5f * cos(intro.held / PULSE_MS * 2f * PI.toFloat()))
    val strength = mix(calm, 1f, rise) * fall * breath
    if (strength <= 0.003f) return
    val radius = size.width * 0.47f * (0.85f + 0.2f * Smooth.transform(part(intro.time, 0f, 3_000f)))
    scale(1f, 0.58f) {
        drawCircle(
            Brush.radialGradient(
                0f to LogoRed.copy(alpha = 0.34f),
                0.25f to LogoRed.copy(alpha = 0.21f),
                0.5f to LogoRed.copy(alpha = 0.095f),
                0.75f to LogoRed.copy(alpha = 0.025f),
                1f to LogoRed.copy(alpha = 0f),
                center = center, radius = radius,
            ),
            radius = radius, center = center, alpha = strength,
        )
    }
}

private fun DrawScope.drawMark(intro: IntroState) {
    val time = intro.time
    val fly = FlyEasing.transform(part(time, FLY_START_MS, FLY_MS))
    val big = BIG_SCALE + 0.25f * part(time, 0f, FLY_START_MS + 100f)
    val lands = intro.landsInBar
    val rest = BrandCap.toPx()
    val cap = rest * if (lands) mix(big, 1f, fly) else big * (1f + 0.12f * fly)
    val restX = BrandStart.toPx().roundToInt() + BrandInsetX.toPx() + LOGO_WIDTH * rest / 2f
    val restY = BrandTop.toPx().roundToInt() + BrandInsetY.toPx() + rest / 2f
    val x = if (lands) mix(size.width / 2f, restX, fly) else size.width / 2f
    val y = if (lands) mix(size.height / 2f, restY, fly) else size.height / 2f
    drawLogo(
        left = x - LOGO_WIDTH * cap / 2f,
        top = y - cap / 2f,
        cap = cap,
        alpha = if (lands) 1f else 1f - fly,
        glint = part(time, GLINT_START_MS, GLINT_MS),
        shown = { FastOutSlowInEasing.transform(part(time, LETTER_START_MS + it * LETTER_STEP_MS, LETTER_MS)) },
    )
}
