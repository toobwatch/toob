package watch.toob.tv.redesign.ui

import androidx.compose.ui.text.drawText
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

internal enum class PlayerIcon { Play, Pause, Prev, Next, Back10, Forward10, Captions, More, ThumbUp, ThumbDown, Check, Comments }

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private val playPath = parse("M7 4.5v15l13-7.5z")
private val prevTri = parse("M19.6 5.6v12.8a.7.7 0 0 1-1.1.6L9.2 12.6a.7.7 0 0 1 0-1.2l9.3-6.4a.7.7 0 0 1 1.1.6z")
private val nextTri = parse("M4.4 5.6v12.8a.7.7 0 0 0 1.1.6l9.3-6.4a.7.7 0 0 0 0-1.2L5.5 5a.7.7 0 0 0-1.1.6z")
private val back10Arc = parse("M4.5 12a7.5 7.5 0 1 0 2.3-5.4")
private val back10Head = parse("M3.6 3.6v4.3h4.3")
private val fwd10Arc = parse("M19.5 12a7.5 7.5 0 1 1-2.3-5.4")
private val fwd10Head = parse("M20.4 3.6v4.3h-4.3")
private val ccEyes = parse("M10.4 10.3a2.3 2.3 0 1 0 0 3.4M17 10.3a2.3 2.3 0 1 0 0 3.4")
private val thumb = parse("M2 21h4V9H2v12zM23 10c0-1.1-.9-2-2-2h-6.3l.95-4.57.03-.32c0-.41-.17-.79-.44-1.06L14.17 1 7.59 7.59C7.22 7.95 7 8.45 7 9v10c0 1.1.9 2 2 2h9c.83 0 1.54-.5 1.84-1.22l3.02-7.05c.09-.23.14-.47.14-.73v-2z")
private val checkPath = parse("M4.5 12.5l5 5L20 6.5")
private val bubblePath = parse("M5.5 4.5h13a2.5 2.5 0 0 1 2.5 2.5v8a2.5 2.5 0 0 1-2.5 2.5H10l-4.5 3.5v-3.5a2.5 2.5 0 0 1-2.5-2.5V7a2.5 2.5 0 0 1 2.5-2.5z")

private fun DrawScope.strokeStyle(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

internal fun DrawScope.drawPlayerIcon(icon: PlayerIcon, color: Color, outline: Boolean = false) {
    val k = size.minDimension / 24f
    withTransform({ scale(k, k, pivot = Offset.Zero) }) {
        when (icon) {
            PlayerIcon.Play -> drawPath(playPath, color)
            PlayerIcon.Pause -> {
                drawRoundRect(color, Offset(5.8f, 4.5f), Size(4.2f, 15f), CornerRadius(1.3f))
                drawRoundRect(color, Offset(14f, 4.5f), Size(4.2f, 15f), CornerRadius(1.3f))
            }
            PlayerIcon.Prev -> {
                drawRoundRect(color, Offset(4.6f, 5f), Size(2.6f, 14f), CornerRadius(1.1f))
                drawPath(prevTri, color)
            }
            PlayerIcon.Next -> {
                drawRoundRect(color, Offset(16.8f, 5f), Size(2.6f, 14f), CornerRadius(1.1f))
                drawPath(nextTri, color)
            }
            PlayerIcon.Back10 -> {
                drawPath(back10Arc, color, style = strokeStyle(1.9f))
                drawPath(back10Head, color, style = strokeStyle(1.9f))
            }
            PlayerIcon.Forward10 -> {
                drawPath(fwd10Arc, color, style = strokeStyle(1.9f))
                drawPath(fwd10Head, color, style = strokeStyle(1.9f))
            }
            PlayerIcon.Captions -> {
                drawRoundRect(color, Offset(3f, 5f), Size(18f, 14f), CornerRadius(3.2f), style = strokeStyle(1.9f))
                drawPath(ccEyes, color, style = strokeStyle(1.9f))
            }
            PlayerIcon.More -> {
                drawCircle(color, 2f, Offset(5.5f, 12f))
                drawCircle(color, 2f, Offset(12f, 12f))
                drawCircle(color, 2f, Offset(18.5f, 12f))
            }
            PlayerIcon.ThumbUp ->
                if (outline) drawPath(thumb, color, style = strokeStyle(1.7f)) else drawPath(thumb, color)
            PlayerIcon.ThumbDown -> rotate(180f, Offset(12f, 12f)) {
                if (outline) drawPath(thumb, color, style = strokeStyle(1.7f)) else drawPath(thumb, color)
            }
            PlayerIcon.Check -> drawPath(checkPath, color, style = strokeStyle(2.8f))
            PlayerIcon.Comments -> {
                drawPath(bubblePath, color, style = strokeStyle(1.8f))
                drawCircle(color, 1.15f, Offset(8.5f, 11f))
                drawCircle(color, 1.15f, Offset(12f, 11f))
                drawCircle(color, 1.15f, Offset(15.5f, 11f))
            }
        }
    }
}

@Composable
internal fun PlayerGlyph(icon: PlayerIcon, color: Color, size: Dp, modifier: Modifier = Modifier, outline: Boolean = false) =
    PlayerGlyph(icon, { color }, size, modifier, outline)

@Composable
internal fun PlayerGlyph(icon: PlayerIcon, colorOf: () -> Color, size: Dp, modifier: Modifier = Modifier, outline: Boolean = false) {
    val seek = icon == PlayerIcon.Back10 || icon == PlayerIcon.Forward10
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val color = colorOf()
            drawPlayerIcon(icon, color, outline)
            if (seek) {
                val fontPx = this.size.height * 0.31f
                val layout = measurer.measure(
                    "10",
                    androidx.compose.ui.text.TextStyle(
                        fontFamily = InterFamily,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                        fontSize = fontPx.toSp(),
                        letterSpacing = (-0.03f * fontPx).toSp(),
                    ),
                )
                val capHeight = fontPx * 0.727f
                val top = center.y - (layout.firstBaseline - capHeight / 2f)
                val left = center.x - layout.size.width / 2f
                drawText(layout, color = color, topLeft = androidx.compose.ui.geometry.Offset(left, top))
            }
        }
    }
}
