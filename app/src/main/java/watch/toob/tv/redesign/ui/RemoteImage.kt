package watch.toob.tv.redesign.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import kotlinx.coroutines.CompletableDeferred

internal suspend fun preloadImage(context: Context, url: String, width: Int, height: Int): Boolean {
    val glide = Glide.with(context.applicationContext)
    val loaded = CompletableDeferred<Boolean>()
    val target = object : CustomTarget<Bitmap>(width, height) {
        override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
            loaded.complete(true)
        }

        override fun onLoadFailed(errorDrawable: Drawable?) {
            loaded.complete(false)
        }

        override fun onLoadCleared(placeholder: Drawable?) = Unit
    }
    try {
        glide.asBitmap().load(url).downsample(DownsampleStrategy.AT_MOST).into(target)
        return loaded.await()
    } finally {
        glide.clear(target)
    }
}

internal fun backdropCandidates(urls: List<String>): List<String> {
    val out = ArrayList<String>(urls.size + 1)
    for (u in urls) {
        out += u
        if (u.endsWith("/maxresdefault.jpg")) out += u.removeSuffix("maxresdefault.jpg") + "hq720.jpg"
    }
    return out
}

@Composable
fun RemoteImage(
    urls: List<String?>,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    placeholder: Color = AppColors.SurfaceRaised,
    decodeWidth: Int = 480,
    decodeHeight: Int = 270,
    minWidth: Int = 0,
    onLoaded: ((Int) -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    val candidates = remember(urls) { urls.filterNotNull().filter { it.isNotBlank() } }
    var bitmap by remember(candidates) { mutableStateOf<ImageBitmap?>(null) }
    var loadedWidth by remember(candidates) { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(loadedWidth) { if (loadedWidth > 0) onLoaded?.invoke(loadedWidth) }
    var instant by remember(candidates) { mutableStateOf(false) }
    val fadeTarget = if (bitmap != null) 1f else 0f
    val alphaAnim = animateFloatAsState(fadeTarget, tween(300), label = "imgAlpha")
    val alpha: () -> Float = { if (instant) fadeTarget else alphaAnim.value }

    DisposableEffect(candidates) {
        val glide = Glide.with(context)
        val targets = ArrayList<CustomTarget<Bitmap>>()
        var best: Bitmap? = null
        var sync = false
        var open = true
        ImageLoads.pending++

        fun finished() {
            if (open) ImageLoads.pending--
            open = false
        }

        fun load(index: Int) {
            if (index >= candidates.size) {
                best?.let { bitmap = it.asImageBitmap(); loadedWidth = it.width }
                finished()
                return
            }
            val target = object : CustomTarget<Bitmap>(decodeWidth, decodeHeight) {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                    val last = index >= candidates.lastIndex
                    if (resource.width < minWidth && !last) {
                        if (best == null || resource.width > best!!.width) best = resource
                        load(index + 1)
                    } else {
                        val b = best
                        val pick = if (b != null && b.width > resource.width) b else resource
                        if (sync && index == 0) instant = true
                        bitmap = pick.asImageBitmap()
                        loadedWidth = pick.width
                        finished()
                    }
                }

                override fun onLoadCleared(placeholder: Drawable?) {
                    bitmap = null
                }

                override fun onLoadFailed(errorDrawable: Drawable?) {
                    load(index + 1)
                }
            }
            targets += target
            sync = true
            glide.asBitmap().load(candidates[index]).downsample(DownsampleStrategy.AT_MOST).into(target)
            sync = false
        }

        load(0)
        onDispose {
            finished()
            targets.forEach { glide.clear(it) }
        }
    }

    Box(modifier.drawBehind { if (bitmap == null || alpha() < 1f) drawRect(placeholder) }) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha(); compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha },
                contentScale = contentScale,
                alignment = alignment,
            )
        }
    }
}
