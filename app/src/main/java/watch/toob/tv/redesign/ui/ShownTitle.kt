package watch.toob.tv.redesign.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.youtube.DeArrowCards
import watch.toob.tv.redesign.youtube.OriginalTitles

private const val REST_MS = 350L

internal val LocalDeArrow = staticCompositionLocalOf { false }

internal val titlesMayChange: Boolean get() = OriginalTitles.enabled || DeArrowCards.titles

internal fun VideoCard.titleId(): String? = videoId.takeIf { browseId == null }

@Composable
internal fun shownTitle(card: VideoCard, load: Boolean = true): String {
    val better = if (DeArrowCards.titles) rememberBranding(card, load)?.title else null
    return better ?: shownTitle(card.titleId(), card.title, load)
}

@Composable
internal fun shownImages(card: VideoCard, load: Boolean, width: Int, height: Int): List<String?> {
    val plain = remember(card.thumbnailUrl) { listOf(card.thumbnailUrl) }
    val better = (if (DeArrowCards.images) rememberBranding(card, load)?.imageUrl else null) ?: return plain
    val context = LocalContext.current
    var ready by remember(better) { mutableStateOf(DeArrowCards.isImageLoaded(better)) }
    if (load && !ready) LaunchedEffect(better) {
        if (!preloadImage(context, better, width, height)) return@LaunchedEffect
        DeArrowCards.markImageLoaded(better)
        ready = true
    }
    return if (ready) remember(better, plain) { listOf(better) + plain } else plain
}

@Composable
private fun rememberBranding(card: VideoCard, load: Boolean): DeArrowCards.Branding? {
    val id = card.titleId()
    if (id == null || !LocalDeArrow.current) return null
    var branding by remember(id) { mutableStateOf(DeArrowCards.peek(id)) }
    if (load && branding == null) LaunchedEffect(id) {
        delay(REST_MS)
        branding = DeArrowCards.load(id)
    }
    return branding
}

internal fun VideoCard.improvedNow(): VideoCard {
    val id = titleId() ?: return this
    return improved(DeArrowCards.peek(id), OriginalTitles.peek(id))
}

internal suspend fun VideoCard.improved(): VideoCard {
    val id = titleId() ?: return this
    val branding = DeArrowCards.load(id)
    val titled = DeArrowCards.titles && branding?.title != null
    return improved(branding, if (titled) null else OriginalTitles.load(id))
}

private fun VideoCard.improved(branding: DeArrowCards.Branding?, original: String?): VideoCard {
    val image = branding?.imageUrl?.takeIf { DeArrowCards.images }
    return copy(
        title = branding?.title?.takeIf { DeArrowCards.titles } ?: original ?: title,
        backdropUrls = if (image != null && image !in backdropUrls) listOf(image) + backdropUrls else backdropUrls,
    )
}

@Composable
internal fun shownTitle(videoId: String?, title: String, load: Boolean = true): String {
    if (videoId == null || !OriginalTitles.enabled) return title
    var original by remember(videoId) { mutableStateOf(OriginalTitles.peek(videoId)) }
    if (load && original == null) LaunchedEffect(videoId) {
        delay(REST_MS)
        original = OriginalTitles.load(videoId)
    }
    return original ?: title
}
