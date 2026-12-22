package watch.toob.tv.redesign.ui

import android.content.Context
import android.graphics.Color as AColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val DefaultAmbient = Color(0xFF3A1014)

private const val GlowScale = 8

@Composable
internal fun AmbientLayer(color: Color, soft: Boolean, centered: Boolean = false, hidden: () -> Boolean = { false }) {
    val c = animateColorAsState(color, tween(1300), label = "ambColor")
    val a = animateFloatAsState(if (soft) 0f else 1f, tween(800), label = "ambAlpha")
    val mid = animateFloatAsState(if (centered) 1f else 0f, tween(800), label = "ambCentered")
    Box(
        Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val w = (constraints.maxWidth + GlowScale - 1) / GlowScale
                val h = (constraints.maxHeight + GlowScale - 1) / GlowScale
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
            }
            .graphicsLayer {
                scaleX = GlowScale.toFloat()
                scaleY = GlowScale.toFloat()
                transformOrigin = TransformOrigin(0f, 0f)
                alpha = if (hidden()) 0f else a.value
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawBehind {
                if (a.value <= 0.003f || hidden()) return@drawBehind
                val w = size.width
                val h = size.height
                val col = c.value
                val inner = mid.value
                if (inner > 0.003f) {
                    glow(col, 0.24f * inner, Offset(w * 0.22f, h * 0.34f), w * 0.474f, h * 0.583f)
                    glow(col, 0.14f * inner, Offset(w * 0.88f, h * 0.92f), w * 0.4375f, h * 0.519f)
                }
                val outer = 1f - inner
                if (outer <= 0.003f) return@drawBehind
                drawRect(
                    Brush.radialGradient(
                        0f to col.copy(alpha = 0.62f * outer), 1f to col.copy(alpha = 0f),
                        center = Offset(w * 0.08f, h * 1.08f), radius = w * 0.56f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        0f to col.copy(alpha = 0.30f * outer), 1f to col.copy(alpha = 0f),
                        center = Offset(w * 1.04f, -h * 0.08f), radius = w * 0.40f,
                    )
                )
            }
    )
}

private fun DrawScope.glow(color: Color, alpha: Float, center: Offset, radiusX: Float, radiusY: Float) {
    scale(1f, radiusY / radiusX, pivot = center) {
        drawCircle(
            Brush.radialGradient(0f to color.copy(alpha = alpha), 1f to color.copy(alpha = 0f), center = center, radius = radiusX),
            radius = radiusX, center = center,
        )
    }
}

private val ambientCache = HashMap<String, Color>()

internal suspend fun ambientColor(context: Context, url: String?): Color? {
    if (url.isNullOrBlank()) return null
    ambientCache[url]?.let { return it }
    val result = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = Glide.with(context.applicationContext).asBitmap().load(url).override(24, 14).centerCrop().submit().get()
            val w = bmp.width
            val h = bmp.height
            val px = IntArray(w * h)
            bmp.getPixels(px, 0, w, 0, 0, w, h)
            var r = 0.0
            var g = 0.0
            var b = 0.0
            var sum = 0.0
            val hsv = FloatArray(3)
            for (p in px) {
                AColor.colorToHSV(p, hsv)
                val weight = hsv[1] * hsv[2] + 0.04
                r += AColor.red(p) * weight
                g += AColor.green(p) * weight
                b += AColor.blue(p) * weight
                sum += weight
            }
            if (sum <= 0.0) return@runCatching null
            AColor.colorToHSV(AColor.rgb((r / sum).toInt(), (g / sum).toInt(), (b / sum).toInt()), hsv)
            hsv[1] = hsv[1].coerceIn(0.5f, 0.85f)
            hsv[2] = hsv[2].coerceIn(0.55f, 0.8f)
            Color(AColor.HSVToColor(hsv))
        }.getOrNull()
    }
    if (result != null) ambientCache[url] = result
    return result
}
