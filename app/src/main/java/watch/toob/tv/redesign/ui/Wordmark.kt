package watch.toob.tv.redesign.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

private val LogoRed = Color(0xFFE50914)
private val LogoBrush = Brush.verticalGradient(listOf(Color(0xFFFF4A4A), Color(0xFFE50914), Color(0xFF8C050D)))

@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    if (Brand.LOGO_TYPE_ONLY) WordmarkTypeOnly(modifier) else Wordmark(modifier)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    val glint = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(1100)
        glint.animateTo(1f, tween(1200, easing = LinearEasing))
    }
    Row(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val g = glint.value
                if (g > 0f && g < 1f) {
                    val band = size.height * 1.4f
                    val x = -band + (size.width + 2 * band) * g
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.92f), Color.Transparent),
                            start = Offset(x, 0f),
                            end = Offset(x + band, band * 0.3f),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DropIn(0) { LogoLetter("T") }
        DropIn(1) { Ring(withPlay = false) }
        DropIn(2) { Ring(withPlay = true) }
        DropIn(3) { LogoLetter("B", Modifier.padding(end = 3.dp)) }
    }
}

@Composable
private fun DropIn(index: Int, content: @Composable () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(150L + index * 90L)
        p.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = p.value
            translationY = -23.dp.toPx() * (1f - p.value)
            val s = 0.8f + 0.2f * p.value
            scaleX = s; scaleY = s
        }
    ) { content() }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun LogoLetter(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = TextStyle(brush = LogoBrush, fontSize = 31.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.2).sp),
        softWrap = false,
        overflow = TextOverflow.Visible,
    )
}

@Composable
private fun Ring(withPlay: Boolean) {
    Canvas(Modifier.padding(horizontal = 0.5.dp).size(27.dp)) {
        val k = size.width / 54f
        drawCircle(LogoRed, radius = 21f * k + 5f * k * 0f, style = Stroke(width = 10f * k))
        if (withPlay) {
            val path = Path().apply {
                moveTo(22f * k, 17.5f * k)
                lineTo(37f * k, 27f * k)
                lineTo(22f * k, 36.5f * k)
                close()
            }
            drawPath(path, Color.White)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun WordmarkTypeOnly(modifier: Modifier = Modifier) {
    val line = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(900)
        line.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    Box(modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(
            Brand.WORDMARK.uppercase(),
            style = TextStyle(brush = LogoBrush, fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-2.4).sp),
            softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = Modifier.padding(end = 6.dp),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .size(width = 60.dp, height = 3.dp)
                .graphicsLayer { scaleX = line.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }
                .drawWithContent { drawRect(Brush.horizontalGradient(listOf(LogoRed, Color(0xFFFF5A5A))), size = Size(size.width, size.height)) }
        )
    }
}
