package watch.toob.ios

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.engine.java.Java
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.util.Properties
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext

private class FileStore(private val file: File) : Store {
    private val values = Properties().also { if (file.exists()) file.reader().use(it::load) }
    override fun get(key: String): String? = values.getProperty(key)
    override fun put(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
        file.writer().use { values.store(it, null) }
    }
}

private class ClockEngine : VideoEngine {
    private var base = 0L
    private var since = 0L
    private var loadedAt = 0L
    override val positionMs: Long get() = if (playing) base + now() - since else base
    override val durationMs = 213_000L
    override val bufferedMs: Long get() = positionMs + 30_000
    override var playing = false
    override val ready: Boolean get() = loadedAt > 0 && now() - loadedAt > 900
    override val ended = false
    override val failed = false
    override val aspect = 16f / 9f
    override val captions = listOf("Deutsch", "English")
    override fun load(url: String, title: String, artist: String, imageUrl: String?, startMs: Long) { base = startMs; loadedAt = now() }
    override fun play() { since = now(); playing = true }
    override fun pause() { base = positionMs; playing = false }
    override fun seek(ms: Long) { base = ms; since = now() }
    override fun speed(value: Float) = Unit
    override fun limitHeight(height: Int) = Unit
    override fun caption(index: Int?) = Unit
    override fun release() = Unit

    @Composable
    override fun Surface(modifier: Modifier) = Image(ColorPainter(Color(0xFF26303F)), null, modifier.fillMaxSize())
}

private class PreviewHost : Host {
    override val levels = ScreenLevels({ .6f }, {}, { .7f }, {})
    override fun openUrl(url: String) = println("open $url")
    override fun share(url: String) = println("share $url")
    override fun fullscreen(on: Boolean) = println("fullscreen $on")
    override fun engine(): VideoEngine = ClockEngine()
}

@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).also { it.mkdirs() }
    val tag = args.getOrElse(1) { "de-DE" }
    val (w, h) = args.getOrElse(2) { "390x844" }.split('x').map { it.toInt() }
    val scale = 2f
    val http = HttpClient(Java)
    val store = FileStore(File(out, "store.properties"))
    store.put("stats", "off")
    val code = Words.pick(tag)
    val tube = YouTube(http, store, code, tag.substringAfter('-', "DE"))
    val queue = object : CoroutineDispatcher() {
        val jobs = ConcurrentLinkedQueue<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { jobs.add(block) }
        fun drain() { repeat(jobs.size) { jobs.poll()?.run() } }
    }
    val scene = ImageComposeScene((w * scale).toInt(), (h * scale).toInt(), Density(scale), queue) {
        ToobApp(tube, store, Remote(http, store, "1.0.1", code), PreviewHost(), "1.0.1", tag, PaddingValues(top = 47.dp, bottom = 34.dp))
    }
    val begin = System.nanoTime()
    fun time() = System.nanoTime() - begin
    fun run(ms: Long) {
        val end = time() + ms * 1_000_000
        while (time() < end) {
            queue.drain()
            scene.render(time())
            Thread.sleep(8)
        }
    }

    fun tap(x: Float, y: Float) {
        val at = Offset(x * scale, y * scale)
        scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = time() / 1_000_000)
        run(40)
        scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = time() / 1_000_000)
        run(60)
    }

    fun swipe(x: Float, from: Float, to: Float) {
        scene.sendPointerEvent(PointerEventType.Press, Offset(x * scale, from * scale), timeMillis = time() / 1_000_000)
        for (i in 1..12) {
            run(16)
            scene.sendPointerEvent(PointerEventType.Move, Offset(x * scale, (from + (to - from) * i / 12) * scale), timeMillis = time() / 1_000_000)
        }
        scene.sendPointerEvent(PointerEventType.Release, Offset(x * scale, to * scale), timeMillis = time() / 1_000_000)
        run(60)
    }

    fun shot(name: String) = File(out, "$name.png").writeBytes(scene.render(time()).encodeToData(EncodedImageFormat.PNG)!!.bytes)

    for (step in args.drop(3)) {
        val parts = step.split(':')
        when (parts[0]) {
            "wait" -> run(parts[1].toLong())
            "tap" -> tap(parts[1].toFloat(), parts[2].toFloat())
            "swipe" -> swipe(parts[1].toFloat(), parts[2].toFloat(), parts[3].toFloat())
            "shot" -> shot(parts[1])
        }
    }
    scene.close()
    kotlin.system.exitProcess(0)
}
