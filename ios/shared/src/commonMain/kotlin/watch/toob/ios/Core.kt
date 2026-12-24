package watch.toob.ios

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import org.jetbrains.compose.resources.Font
import watch.toob.ios.res.Res
import watch.toob.ios.res.inter

object AppColors {
    val SurfaceRaised = Color(0xFF242424)
    val Accent = Color(0xFFE50914)
}

internal var InterFamily: FontFamily by mutableStateOf(FontFamily.Default)

@OptIn(ExperimentalTextApi::class)
@Composable
internal fun LoadFont() {
    val fonts = listOf(400, 500, 600, 650, 700, 800, 900).map { w -> Font(Res.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) }
    InterFamily = remember(fonts) { FontFamily(fonts) }
}

@Composable
internal fun Modifier.staggerIn(delayMs: Int, dy: Float = 28f, durationMs: Int = 520): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        p.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * dy
    }
}

@Composable
internal fun rememberPulseState(periodMs: Int = 1400): State<Float> =
    rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs), RepeatMode.Reverse), label = "pulseV")

internal fun formatTime(totalSec: Long): String {
    val s = maxOf(0L, totalSec)
    fun two(n: Long) = n.toString().padStart(2, '0')
    return if (s >= 3600) "${s / 3600}:${two(s / 60 % 60)}:${two(s % 60)}" else "${s / 60}:${two(s % 60)}"
}

@Composable
internal fun RemoteImage(
    urls: List<String?>, contentDescription: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop,
    placeholder: Color = AppColors.SurfaceRaised, decodeWidth: Int = 480, decodeHeight: Int = 270, minWidth: Int = 0, onFail: () -> Unit = {},
) {
    val candidates = remember(urls) { urls.filterNotNull().filter { it.isNotBlank() } }
    var index by remember(candidates) { mutableIntStateOf(0) }
    val painter = rememberAsyncImagePainter(candidates.getOrNull(index))
    val state by painter.state.collectAsStateCompat()
    LaunchedEffect(state) {
        if (state is AsyncImagePainter.State.Error) {
            if (index < candidates.lastIndex) index++ else onFail()
        }
    }
    val loaded = state is AsyncImagePainter.State.Success
    val alpha = animateFloatAsState(if (loaded) 1f else 0f, tween(300), label = "img")
    Box(modifier.drawBehind { if (alpha.value < 1f) drawRect(placeholder) }) {
        Image(painter, contentDescription, Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }, contentScale = contentScale)
    }
}

@Composable
private fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsStateCompat(): State<T> {
    val state = remember(this) { mutableStateOf(value) }
    LaunchedEffect(this) { collect { state.value = it } }
    return state
}

@Composable
internal fun BrandMark(modifier: Modifier = Modifier) {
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
            left = 10.dp.toPx(),
            top = 13.dp.toPx(),
            cap = 24.dp.toPx(),
            glint = glint.value,
            shown = { parts[it].value },
        )
    }
}

internal sealed interface Load {
    data object Loading : Load
    data class Content(val rows: List<FeedRow>) : Load
    data class Failed(val message: String) : Load
}

internal fun failureText(error: Throwable): String = tr(if (error is IOException) "toob_no_internet" else "toob_feed_failed")

internal class SectionStore(private val tube: YouTube, private val scope: CoroutineScope) {
    val states = mutableStateMapOf<String, Load>()
    private val jobs = HashMap<String, Job>()
    private val busy = HashSet<String>()

    fun ensure(section: Section) {
        if (!states.containsKey(section.id)) reload(section)
    }

    fun reload(section: Section) {
        jobs[section.id]?.cancel()
        states[section.id] = Load.Loading
        jobs[section.id] = scope.launch {
            states[section.id] = runCatching { tube.section(section) }.fold({ Load.Content(it) }, { Load.Failed(failureText(it)) })
        }
    }

    fun loadMore(sectionId: String, rowKey: String) {
        val row = (states[sectionId] as? Load.Content)?.rows?.firstOrNull { it.key == rowKey } ?: return
        if (!busy.add(rowKey)) return
        scope.launch {
            val more = runCatching { tube.more(row) }.getOrNull()
            if (more == null) {
                busy -= rowKey
                return@launch
            }
            if (more.isEmpty()) return@launch
            busy -= rowKey
            val current = states[sectionId] as? Load.Content ?: return@launch
            states[sectionId] = Load.Content(current.rows.map { if (it.key == rowKey) it.copy(items = it.items + more) else it })
        }
    }
}

internal class MoreResults {
    var items by mutableStateOf(emptyList<VideoCard>())
        private set
    private var loading = false
    private val finished = HashSet<String>()

    fun load(scope: CoroutineScope, tube: YouTube, rows: List<FeedRow>, known: List<VideoCard>) {
        if (loading) return
        val row = rows.firstOrNull { it.key !in finished } ?: return
        loading = true
        scope.launch {
            val next = runCatching { tube.more(row.copy(items = known)) }.getOrNull()
            if (next != null) {
                if (next.isEmpty()) finished += row.key else items = items + next
            }
            loading = false
        }
    }
}
