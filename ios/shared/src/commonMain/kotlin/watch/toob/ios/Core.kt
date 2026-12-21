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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    placeholder: Color = AppColors.SurfaceRaised, decodeWidth: Int = 480, decodeHeight: Int = 270, minWidth: Int = 0,
) {
    val candidates = remember(urls) { urls.filterNotNull().filter { it.isNotBlank() } }
    var index by remember(candidates) { mutableIntStateOf(0) }
    val painter = rememberAsyncImagePainter(candidates.getOrNull(index))
    val state by painter.state.collectAsStateCompat()
    LaunchedEffect(state) { if (state is AsyncImagePainter.State.Error && index < candidates.lastIndex) index++ }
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

private val LogoRed = Color(0xFFE50914)
private val LogoBrush = Brush.verticalGradient(listOf(Color(0xFFFF4A4A), Color(0xFFE50914), Color(0xFF8C050D)))

@Composable
internal fun BrandMark(modifier: Modifier = Modifier) {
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
                        Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .92f), Color.Transparent), Offset(x, 0f), Offset(x + band, band * .3f)),
                        blendMode = BlendMode.SrcAtop,
                    )
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DropIn(0) { Letter("T") }
        DropIn(1) { Ring(false) }
        DropIn(2) { Ring(true) }
        DropIn(3) { Letter("B") }
    }
}

@Composable
private fun DropIn(index: Int, content: @Composable () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(150L + index * 90L)
        p.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    Box(Modifier.graphicsLayer {
        alpha = p.value
        translationY = -23.dp.toPx() * (1f - p.value)
        val s = .8f + .2f * p.value
        scaleX = s
        scaleY = s
    }) { content() }
}

@Composable
private fun Letter(text: String) {
    BasicText(text, Modifier.padding(end = 3.dp), style = TextStyle(brush = LogoBrush, fontFamily = InterFamily, fontSize = 31.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.2).sp), softWrap = false)
}

@Composable
private fun Ring(play: Boolean) {
    Canvas(Modifier.padding(horizontal = .5.dp).size(27.dp)) {
        val k = size.width / 54f
        drawCircle(LogoRed, 21f * k, style = Stroke(10f * k))
        if (play) drawPath(Path().apply {
            moveTo(22f * k, 17.5f * k)
            lineTo(37f * k, 27f * k)
            lineTo(22f * k, 36.5f * k)
            close()
        }, Color.White)
    }
}

internal sealed interface Load {
    data object Loading : Load
    data class Content(val rows: List<FeedRow>) : Load
    data object Failed : Load
}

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
            states[section.id] = runCatching { tube.section(section) }.fold({ Load.Content(it) }, { Load.Failed })
        }
    }

    fun loadMore(sectionId: String, rowKey: String) {
        if (!busy.add(rowKey)) return
        val row = (states[sectionId] as? Load.Content)?.rows?.firstOrNull { it.key == rowKey } ?: return
        scope.launch {
            val more = runCatching { tube.more(row) }.getOrDefault(emptyList())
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
            val next = runCatching { tube.more(row.copy(items = known)) }.getOrDefault(emptyList())
            if (next.isEmpty()) finished += row.key else items = items + next
            loading = false
        }
    }
}
