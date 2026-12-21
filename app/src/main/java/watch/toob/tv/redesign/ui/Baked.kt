package watch.toob.tv.redesign.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

private val shared = object : LinkedHashMap<String, ImageBitmap>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 64
}

internal fun bakeBitmap(density: Density, layoutDirection: LayoutDirection, w: Int, h: Int, draw: DrawScope.() -> Unit): ImageBitmap {
    val img = ImageBitmap(w, h, ImageBitmapConfig.Argb8888)
    CanvasDrawScope().draw(density, layoutDirection, Canvas(img), Size(w.toFloat(), h.toFloat()), draw)
    return img
}

internal fun sharedBitmap(key: String, density: Density, layoutDirection: LayoutDirection, w: Int, h: Int, draw: DrawScope.() -> Unit): ImageBitmap =
    shared.getOrPut("$key@${w}x$h") { bakeBitmap(density, layoutDirection, w, h, draw) }

internal fun Modifier.baked(
    scale: Float = 0.25f,
    key: String? = null,
    alpha: () -> Float = { 1f },
    draw: DrawScope.() -> Unit,
): Modifier = drawWithCache {
    val w = (size.width * scale).roundToInt().coerceAtLeast(1)
    val h = (size.height * scale).roundToInt().coerceAtLeast(1)
    val img = if (key != null) sharedBitmap(key, this, layoutDirection, w, h, draw) else bakeBitmap(this, layoutDirection, w, h, draw)
    val src = IntSize(w, h)
    val dst = IntSize(size.width.roundToInt(), size.height.roundToInt())
    onDrawBehind {
        val a = alpha()
        if (a > 0.003f) {
            drawImage(
                image = img,
                srcOffset = IntOffset.Zero,
                srcSize = src,
                dstOffset = IntOffset.Zero,
                dstSize = dst,
                alpha = a,
                filterQuality = FilterQuality.Low,
            )
        }
    }
}
