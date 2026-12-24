package watch.toob.tv.redesign.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.delay
import watch.toob.tv.redesign.data.SearchRepository
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.search.VoiceInput

class SearchEntry(val text: String = "", val voice: Boolean = false, val play: Boolean = false)

@Composable
internal fun SearchPage(
    search: SearchRepository,
    entry: SearchEntry,
    voice: VoiceInput,
    onQuery: (String) -> Unit,
    onOpen: (VideoCard) -> Unit,
    onMenu: (VideoCard) -> Unit,
    onBack: () -> Unit,
    onConnect: (() -> Unit)? = null,
) {
    val host = remember { KeyHost() }
    val focus = remember { FocusRequester() }
    val bar = remember { BarControl() }
    val pressed = remember { BooleanArray(1) }
    val okPress = remember { OkPress(host) }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focus.requestFocus() }
    }
    BackHandler { if (host.back?.invoke() != true) onBack() }
    CompositionLocalProvider(LocalKeyHost provides host, LocalOpenInfo provides onMenu, LocalDeArrow provides true) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Ink)
                .focusRequester(focus)
                .focusable()
                .spoken { host.speak?.invoke() }
                .onPreviewKeyEvent { e ->
                    val down = e.type == KeyEventType.KeyDown
                    if (down && e.nativeKeyEvent.repeatCount == 0) pressed[0] = true
                    if (down && !pressed[0]) true
                    else okPress.handle(e, { host.ok?.invoke() ?: OkMode.Once }) { k -> host.handler?.invoke(k) ?: false }
                }
        ) {
            AmbientLayer(bar.ambient, bar.ambientSoft)
            key(entry) { SearchScreen(search, true, bar, {}, onOpen, voice, entry, onQuery, onConnect) }
            BrandMark(Modifier.padding(start = BrandStart, top = BrandTop))
            NoticeOverlay()
        }
    }
}
