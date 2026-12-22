package watch.toob.tv.redesign.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val BrandCap get() = if (narrowMargins) 21.dp else 24.dp
internal val BrandInsetX = 10.dp
internal val BrandInsetY = 13.dp

@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    val glint = remember { Animatable(0f) }
    val parts = remember { List(4) { Animatable(0f) } }
    LaunchedEffect(Unit) {
        parts.forEachIndexed { index, part ->
            launch {
                delay(150L + index * 90L)
                part.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            }
        }
        launch {
            delay(1100)
            glint.animateTo(1f, tween(1200, easing = LinearEasing))
        }
    }
    Canvas(modifier.size(108.dp, 50.dp)) {
        drawLogo(
            left = BrandInsetX.toPx(),
            top = BrandInsetY.toPx(),
            cap = BrandCap.toPx(),
            glint = glint.value,
            shown = { parts[it].value },
        )
    }
}
