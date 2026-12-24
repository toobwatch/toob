package watch.toob.tv.redesign.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

@Composable
fun Modifier.staggerIn(delayMs: Int, dy: Float = 28f, durationMs: Int = 520, skip: Boolean = false): Modifier {
    val p = remember { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!skip) {
            delay(delayMs.toLong())
            p.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
        }
    }
    return graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * dy
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

@Composable
internal fun rowsInView(scroll: State<Float>, selected: Int, last: Int, ahead: Int): IntRange {
    val top by remember(scroll) { derivedStateOf { floor(scroll.value).toInt() } }
    val first = max(selected - TrailingRows, min(selected - 1, top))
    val final = max(selected, min(selected + TrailingRows, top)) + ahead
    return max(0, first)..min(last, final)
}

private const val TrailingRows = 3

@Composable
fun Deferred(delayMs: Int, now: Boolean = false, content: @Composable () -> Unit) {
    var ready by remember { mutableStateOf(now || delayMs <= 0) }
    if (!ready) LaunchedEffect(Unit) { delay(delayMs.toLong()); ready = true }
    if (ready) content()
}

@Composable
fun rememberPulseState(periodMs: Int = 1400): State<Float> {
    val t = rememberInfiniteTransition(label = "pulse")
    return t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs), RepeatMode.Reverse), label = "pulseV")
}

@Composable
fun <T> LightCrossfade(
    targetState: T,
    modifier: Modifier = Modifier,
    animationSpec: FiniteAnimationSpec<Float> = tween(),
    label: String = "LightCrossfade",
    content: @Composable (T) -> Unit,
) {
    val transition = updateTransition(targetState, label)
    val visible = remember { mutableStateListOf<T>().apply { add(transition.currentState) } }
    val contentMap = remember { mutableMapOf<T, @Composable () -> Unit>() }
    if (transition.currentState == transition.targetState) {
        if (visible.size != 1 || visible[0] != transition.targetState) {
            visible.removeAll { it != transition.targetState }
            contentMap.clear()
        }
    }
    if (!contentMap.contains(transition.targetState)) {
        val replace = visible.indexOfFirst { it == transition.targetState }
        if (replace == -1) visible.add(transition.targetState) else visible[replace] = transition.targetState
        contentMap.clear()
        visible.forEach { state ->
            contentMap[state] = {
                val alpha = transition.animateFloat(transitionSpec = { animationSpec }, label = "alpha") { if (it == state) 1f else 0f }
                Box(Modifier.graphicsLayer { this.alpha = alpha.value; compositingStrategy = CompositingStrategy.ModulateAlpha }) {
                    content(state)
                }
            }
        }
    }
    Box(modifier) {
        visible.forEach { key(it) { contentMap[it]?.invoke() } }
    }
}
