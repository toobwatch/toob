package watch.toob.tv.redesign.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import watch.toob.common.misc.DeviceKind

private const val SCREEN_WIDTH_DP = 960f
private const val MAX_FONT_SCALE = 1.15f
private const val ROOM_PER_SCALE = 1.2f

@Composable
internal fun screenDensity(widthPx: Int): Density {
    val context = LocalContext.current
    val touch = remember(context) { DeviceKind.isTouch(context) }
    val scale = if (touch) 1f else LocalDensity.current.fontScale.coerceIn(1f, MAX_FONT_SCALE)
    return remember(widthPx, scale) { Density(density = widthPx / SCREEN_WIDTH_DP, fontScale = scale) }
}

@Composable
@ReadOnlyComposable
internal fun textRoom(): Float = 1f + (LocalDensity.current.fontScale - 1f) * ROOM_PER_SCALE

@Composable
internal fun PlainTextScale(plain: Boolean = true, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val used = remember(density, plain) { if (plain) Density(density.density, 1f) else density }
    CompositionLocalProvider(LocalDensity provides used, content = content)
}
