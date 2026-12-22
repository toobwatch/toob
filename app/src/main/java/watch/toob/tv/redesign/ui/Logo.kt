package watch.toob.tv.redesign.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.min
import kotlin.math.sqrt

internal val LogoRed = Color(0xFFE50914)

internal const val LOGO_WIDTH = 3.5829f

private const val INK_LEFT = 0.0376f
private const val TIGHTEN = 0.06f
private const val DROP = 0.96f
private const val CROSSING = 0.3024f
private const val SHADOW_BLUR = 0.027f
private const val SHADOW_GROW = 0.0205f

private val LetterColors = arrayOf(0f to Color(0xFFFF4A4A), 0.5f to LogoRed, 1f to Color(0xFF8C050D))
private val LeftColors = arrayOf(0f to Color(0xFFFF4C4C), 0.5f to LogoRed, 1f to Color(0xFFAE0710))
private val RightColors = arrayOf(0f to Color(0xFFFF6460), 0.5f to Color(0xFFF4121E), 1f to Color(0xFFB80711))
private val ShadowColor = Color(0xFF1A0001)

private val LetterT by lazy {
    PathParser().parsePathString(
        "M37.58 218.79L37.58 0L906.04 0L906.04 218.79L607.38 218.79L607.38 1000L336.24 1000L336.24 218.79Z"
    ).toPath()
}

private val LetterB by lazy {
    PathParser().parsePathString(
        "M2859.04 1000L2859.04 0L3292.6 0Q3406.69 0 3484.54 30.87Q3562.4 61.74 3601.99 117.79Q3641.59 173.83 3641.59 249.66" +
            "Q3641.59 304.7 3617.43 350.34Q3593.27 395.97 3549.98 426.51Q3506.69 457.05 3448.3 468.46L3448.3 479.19" +
            "Q3512.73 481.21 3565.42 511.07Q3618.1 540.94 3649.31 593.62Q3680.52 646.31 3680.52 716.78Q3680.52 798.66 3638.23 862.75" +
            "Q3595.95 926.85 3517.43 963.42Q3438.91 1000 3330.18 1000Z" +
            "M3130.18 783.89L3257.7 783.89Q3325.48 783.89 3360.05 757.72Q3394.61 731.54 3394.61 681.88Q3394.61 646.31 3378.5 621.81" +
            "Q3362.4 597.32 3332.53 584.56Q3302.66 571.81 3261.72 571.81L3130.18 571.81Z" +
            "M3130.18 404.03L3241.59 404.03Q3277.16 404.03 3304.34 392.95Q3331.52 381.88 3346.96 360.74Q3362.4 339.6 3362.4 308.72" +
            "Q3362.4 263.09 3329.17 238.26Q3295.95 213.42 3245.62 213.42L3130.18 213.42Z"
    ).toPath()
}

private class LogoRing(val x: Float, val outer: Float, val inner: Float, val colors: Array<Pair<Float, Color>>) {
    val middle = (outer + inner) / 2f
}

private val LeftRing = LogoRing(1.484f, 0.54f, 0.27f, LeftColors)
private val RightRing = LogoRing(2.104f, 0.625f, 0.355f, RightColors)

private class Placed(val ring: LogoRing, val center: Offset, val unit: Float, val shown: Float)

internal fun DrawScope.drawLogo(
    left: Float,
    top: Float,
    cap: Float,
    alpha: Float = 1f,
    glint: Float = 0f,
    shown: (Int) -> Float = { 1f },
) {
    if (alpha <= 0.003f) return
    val originX = left - INK_LEFT * cap
    val shining = glint > 0f && glint < 1f
    val layered = shining || alpha < 1f
    drawIntoCanvas { canvas ->
        val bounds = Rect(left - 0.4f * cap, top - 1.3f * cap, left + (LOGO_WIDTH + 0.4f) * cap, top + 1.4f * cap)
        if (layered) canvas.saveLayer(bounds, Paint().apply { this.alpha = alpha })
        drawLetter(LetterT, 0.472f, originX, top, cap, shown(0))
        drawRings(canvas, place(LeftRing, originX, top, cap, shown(1)), place(RightRing, originX, top, cap, shown(2)))
        drawLetter(LetterB, 3.27f, originX - TIGHTEN * cap, top, cap, shown(3))
        if (shining) {
            val band = 3f * cap
            val x = left - 0.4f * cap - band + ((LOGO_WIDTH + 0.8f) * cap + 2f * band) * glint
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.92f), Color.Transparent),
                    start = Offset(x, top - 0.55f * cap),
                    end = Offset(x + band, top + 0.35f * cap),
                ),
                topLeft = bounds.topLeft,
                size = bounds.size,
                blendMode = BlendMode.SrcAtop,
            )
        }
        if (layered) canvas.restore()
    }
}

private fun place(ring: LogoRing, originX: Float, top: Float, cap: Float, shown: Float) =
    Placed(ring, Offset(originX + ring.x * cap, top + 0.5f * cap - DROP * cap * (1f - shown)), cap * (0.8f + 0.2f * shown), shown)

private fun DrawScope.drawLetter(shape: Path, middle: Float, originX: Float, top: Float, cap: Float, shown: Float) {
    if (shown <= 0.003f) return
    val unit = cap * (0.8f + 0.2f * shown)
    val x = originX + middle * (cap - unit)
    val y = top + 0.5f * (cap - unit) - DROP * cap * (1f - shown)
    val path = Path().apply {
        addPath(shape)
        transform(Matrix().apply { translate(x, y); scale(unit / 1000f, unit / 1000f) })
    }
    drawPath(path, Brush.verticalGradient(*LetterColors, startY = y - 0.3315f * unit, endY = y + 1.3315f * unit), alpha = shown)
}

private fun DrawScope.drawRings(canvas: Canvas, a: Placed, b: Placed, play: Boolean = true) {
    if (a.shown <= 0.003f && b.shown <= 0.003f) return
    val bounds = Rect(
        a.center.x - 0.7f * a.unit,
        min(a.center.y, b.center.y) - 0.7f * a.unit,
        b.center.x + 0.7f * b.unit,
        maxOf(a.center.y, b.center.y) + 0.7f * b.unit,
    )
    val crossing = crossing(a, b)
    val crossed = crossing != null && a.shown > 0.003f && b.shown > 0.003f
    val upper = crossing?.first ?: a.center
    val lower = crossing?.second ?: a.center
    val reach = CROSSING * min(a.unit, b.unit)
    val strength = 0.7f * min(a.shown, b.shown)

    canvas.saveLayer(bounds, Paint())
    drawRing(a)
    if (crossed) drawShadow(canvas, b, upper, reach, strength)
    drawRing(b)
    if (crossed) {
        drawShadow(canvas, a, lower, reach, strength)
        clipPath(Path().apply { addOval(Rect(lower, reach)) }) { drawRing(a) }
    }
    if (play) drawPlay(b)
    canvas.restore()
}

private fun crossing(a: Placed, b: Placed): Pair<Offset, Offset>? {
    val between = b.center - a.center
    val distance = between.getDistance()
    val ra = a.ring.middle * a.unit
    val rb = b.ring.middle * b.unit
    val along = (distance * distance + ra * ra - rb * rb) / (2f * distance)
    val square = ra * ra - along * along
    if (square <= 0f) return null
    val dir = between / distance
    val mid = a.center + dir * along
    val away = Offset(-dir.y, dir.x) * sqrt(square)
    return (mid - away) to (mid + away)
}

internal fun logoPlayCenter(left: Float, top: Float, cap: Float) = place(RightRing, left - INK_LEFT * cap, top, cap, 1f).center

internal fun DrawScope.drawLogoPlay(left: Float, top: Float, cap: Float) = drawPlay(place(RightRing, left - INK_LEFT * cap, top, cap, 1f))

internal fun DrawScope.drawLogoPart(part: Int, left: Float, top: Float, cap: Float) {
    val originX = left - INK_LEFT * cap
    if (part == 0) return drawLetter(LetterT, 0.472f, originX, top, cap, 1f)
    if (part == 3) return drawLetter(LetterB, 3.27f, originX - TIGHTEN * cap, top, cap, 1f)
    val a = place(LeftRing, originX, top, cap, 1f)
    val b = place(RightRing, originX, top, cap, 1f)
    val (upper, lower) = crossing(a, b) ?: return
    val reach = CROSSING * cap
    val whole = Rect(Offset.Zero, size)
    val right = part == 2
    val inset = if (right) 0f else 1f
    drawIntoCanvas { canvas ->
        canvas.saveLayer(whole, Paint())
        if (right) {
            drawRings(canvas, a, b, play = false)
        } else {
            drawRing(a)
            drawShadow(canvas, b, upper, reach, 0.7f)
        }
        canvas.saveLayer(whole, Paint().apply { blendMode = if (right) BlendMode.DstIn else BlendMode.DstOut })
        drawCircle(Color.Black, b.ring.middle * b.unit, b.center, style = Stroke((b.ring.outer - b.ring.inner) * b.unit - 2f * inset))
        canvas.saveLayer(whole, Paint().apply { blendMode = BlendMode.DstOut })
        clipPath(Path().apply { addOval(Rect(lower, reach)) }) {
            drawCircle(Color.Black, a.ring.middle * a.unit, a.center, style = Stroke((a.ring.outer - a.ring.inner) * a.unit + 2f * inset))
        }
        canvas.restore()
        canvas.restore()
        canvas.restore()
    }
}

private fun DrawScope.drawRing(placed: Placed) {
    if (placed.shown <= 0.003f) return
    val ring = placed.ring
    val outer = ring.outer * placed.unit
    drawCircle(
        Brush.verticalGradient(*ring.colors, startY = placed.center.y - outer, endY = placed.center.y + outer),
        radius = ring.middle * placed.unit,
        center = placed.center,
        alpha = placed.shown,
        style = Stroke(width = (ring.outer - ring.inner) * placed.unit),
    )
}

private fun DrawScope.drawShadow(canvas: Canvas, from: Placed, at: Offset, reach: Float, strength: Float) {
    val outer = from.ring.outer + SHADOW_GROW
    val inner = from.ring.inner - SHADOW_GROW
    val end = outer + 3f * SHADOW_BLUR
    fun stop(radius: Float, amount: Float) = radius / end to ShadowColor.copy(alpha = amount)
    val area = Rect(at, reach)
    canvas.save()
    canvas.clipRect(area)
    canvas.saveLayer(area, Paint().apply { blendMode = BlendMode.SrcAtop })
    drawCircle(
        Brush.radialGradient(
            stop(inner - 3f * SHADOW_BLUR, 0f),
            stop(inner - 2f * SHADOW_BLUR, 0.02f),
            stop(inner - SHADOW_BLUR, 0.16f),
            stop(inner, 0.5f),
            stop(inner + SHADOW_BLUR, 0.84f),
            stop(inner + 2f * SHADOW_BLUR, 1f),
            stop(outer - 2f * SHADOW_BLUR, 1f),
            stop(outer - SHADOW_BLUR, 0.84f),
            stop(outer, 0.5f),
            stop(outer + SHADOW_BLUR, 0.16f),
            stop(outer + 2f * SHADOW_BLUR, 0.02f),
            1f to ShadowColor.copy(alpha = 0f),
            center = from.center,
            radius = end * from.unit,
        ),
        radius = end * from.unit,
        center = from.center,
        alpha = strength,
    )
    drawRect(
        Brush.radialGradient(0f to Color.Black, 0.6f to Color.Black, 1f to Color.Transparent, center = at, radius = reach),
        topLeft = Offset(area.left - 2f, area.top - 2f),
        size = Size(area.width + 4f, area.height + 4f),
        blendMode = BlendMode.DstIn,
    )
    canvas.restore()
    canvas.restore()
}

private fun DrawScope.drawPlay(placed: Placed) {
    if (placed.shown <= 0.003f) return
    val u = placed.unit
    val c = placed.center
    val path = Path().apply {
        moveTo(c.x - 0.078f * u, c.y - 0.172f * u)
        lineTo(c.x + 0.188f * u, c.y)
        lineTo(c.x - 0.078f * u, c.y + 0.172f * u)
        close()
    }
    drawPath(path, Color.White, alpha = placed.shown, style = Fill)
    drawPath(path, Color.White, alpha = placed.shown, style = Stroke(width = 0.04f * u, join = StrokeJoin.Round))
}
