package watch.toob.tv.redesign.player

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import watch.toob.common.remote.Remote

enum class PlayerZone { Meta, Bar, Buttons, Chapters, Related }

@Immutable
class RelatedCard(
    val key: Int,
    val title: String,
    val subtitle: String,
    val badge: String?,
    val imageUrl: String?,
    val titleId: String? = null,
)

@Immutable
class ChapterMark(val startMs: Long, val title: String, val imageUrl: String? = null)

@Immutable
class BarSegment(val start: Float, val end: Float, val color: Color, val label: String? = null)

@Immutable
class NextVideo(val title: String, val channel: String, val duration: String?, val imageUrl: String?, val titleId: String? = null)

@Immutable
class SkipPill(
    val label: String,
    val color: Color,
    val undo: Boolean,
    val startMs: Long,
    val endMs: Long,
    val token: Long,
    val audio: Boolean = false,
    val action: String? = null,
)

object PlayerButtons {
    const val PREV = 0
    const val BACK10 = 1
    const val PLAY = 2
    const val FWD10 = 3
    const val NEXT = 4
    const val CC = 5
    const val QUALITY = 6
    const val SPEED = 7
    const val MORE = 8
    const val COUNT = 9
}

@Stable
class PlayerUiState {
    var videoId by mutableStateOf<String?>(null)
    var title by mutableStateOf("")
    var meta by mutableStateOf("")
    var channel by mutableStateOf("")
    var subscribers by mutableStateOf("")
    var channelIconUrl by mutableStateOf<String?>(null)
    var thumbnailUrls by mutableStateOf<List<String>>(emptyList())
    var description by mutableStateOf("")
    var likeCount by mutableStateOf("")
    var dislikeCount by mutableStateOf("")
    var endsAt by mutableStateOf("")
    var badges by mutableStateOf<List<String>>(emptyList())

    var playing by mutableStateOf(false)
    var liked by mutableStateOf(false)
    var disliked by mutableStateOf(false)
    var subscribed by mutableStateOf(false)
    var subtitlesOn by mutableStateOf(false)
    var qualityLabel by mutableStateOf("Auto")
    var speedLabel by mutableStateOf("1,0×")
    var seekSeconds by mutableIntStateOf(10)

    var visible by mutableStateOf(false)
    var zone by mutableStateOf(PlayerZone.Buttons)
    var metaIndex by mutableIntStateOf(0)
    var childMode by mutableStateOf(false)
    val firstMeta get() = if (childMode) 1 else 0
    val hasComments get() = !childMode && Remote.isEnabled("comments")
    var buttonIndex by mutableIntStateOf(PlayerButtons.PLAY)
    var relatedIndex by mutableIntStateOf(0)
    var chapterFocus by mutableIntStateOf(0)

    var startLoading by mutableStateOf(false)
    var waiting by mutableStateOf(false)

    var buffering by mutableStateOf(false)

    var pauseOverlay by mutableStateOf(false)
    var paused by mutableStateOf(false)

    var aspect by mutableFloatStateOf(16f / 9f)

    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var bufferedMs by mutableLongStateOf(0L)

    var scrubMs by mutableLongStateOf(-1L)
    var bubbleBitmap by mutableStateOf<ImageBitmap?>(null)
    var hasThumbnails by mutableStateOf(false)

    var chapters by mutableStateOf<List<ChapterMark>>(emptyList())
    var segments by mutableStateOf<List<BarSegment>>(emptyList())
    var related by mutableStateOf<List<RelatedCard>>(emptyList())

    var next by mutableStateOf<NextVideo?>(null)
    var endCard by mutableStateOf(false)
    var endFocus by mutableIntStateOf(0)
    var endRemainingMs by mutableLongStateOf(0L)
    var endStamp by mutableLongStateOf(0L)

    var pill by mutableStateOf<SkipPill?>(null)
    var pillFocused by mutableStateOf(false)
    var pillLeaving by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)

    var flashKind by mutableIntStateOf(0)
    var flashToken by mutableIntStateOf(0)
}
