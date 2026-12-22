package watch.toob.tv.redesign.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.leanback.widget.PlaybackSeekDataProvider
import com.google.android.exoplayer2.Player
import watch.toob.common.prefs.PlayerData
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.playback.controllers.SponsorBlockController
import watch.toob.common.app.models.playback.manager.PlayerConstants
import watch.toob.common.app.models.playback.manager.PlayerUI
import watch.toob.common.app.models.playback.controllers.VideoLoaderController
import watch.toob.common.app.models.playback.ui.OptionItem
import watch.toob.common.app.models.playback.ui.SeekBarSegment
import watch.toob.common.app.models.playback.ui.UiOptionItem
import watch.toob.common.app.models.playback.controllers.HQDialogController
import watch.toob.common.app.presenters.AppDialogPresenter
import watch.toob.common.misc.DeviceKind
import watch.toob.common.exoplayer.selector.AudioLanguageLearner
import watch.toob.tv.R
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.ToobPlayerScreen
import watch.toob.tv.ui.playback.PlaybackFragment
import java.util.Arrays
import java.util.Calendar

class ToobPlayerUi private constructor(private val fragment: PlaybackFragment) {
    companion object {
        const val ENABLED = true

        private const val AUTO_HIDE_MS = 4_000L
        private const val PAUSE_SCREEN_DELAY_MS = 3_000L
        private const val PILL_UNDO_MS = 5_000L
        const val PILL_OFFER_MS = 10_000L
        private const val PILL_EXIT_MS = 450L
        private const val BUFFERING_DELAY_MS = 500L
        private const val START_LOAD_TIMEOUT_MS = 25_000L
        private const val LOADING_POLL_MS = 50L
        private const val SUGGESTIONS_DEBOUNCE_MS = 200L
        private const val RETURN_TO_CONTROLS_DELAY_MS = 400L
        private const val NO_DIALOG_RETURN_DELAY_MS = 2_500L
        private const val SEEK_STEP_MS = 10_000L
        private const val AUDIO_CONFIRM_MS = 120_000L
        const val END_CARD_MS = 10_000L

        const val FLASH_PLAY = 1
        const val FLASH_PAUSE = 2
        const val FLASH_BACK = 3
        const val FLASH_FORWARD = 4

        @JvmStatic
        fun attach(fragment: PlaybackFragment, root: ViewGroup): ToobPlayerUi {
            val ui = ToobPlayerUi(fragment)
            ui.install(root)
            return ui
        }

        private val BLACK = 0xFF000000.toInt()
        private val SHORT_COUNT = Regex("""^([\d.,]+)\s*([KMBkmb])$""")
    }

    val state = PlayerUiState()

    private val handler = Handler(Looper.getMainLooper())
    private var composeView: ComposeView? = null
    private var released = false
    private var touch = false
    private var activityPaused = false

    private var lastVideoId: String? = null
    private var loadStartedAt = 0L
    private var bufferingSince = 0L
    private var pausedSince = 0L
    private var pillDeadline = 0L
    private var pillToken = 0L
    private var pillSource: SponsorBlockController? = null
    private var toastDeadline = 0L
    private var returnToControls = false
    private var returnZone = PlayerZone.Buttons
    private var lastThumbIndex = -1
    private var thumbRequest = 0
    private val claimedKeys = HashSet<Int>()
    private var cachedMode = PlayerConstants.PLAYBACK_MODE_ALL
    private var playbackMode: Int
        get() = fragment.context?.let { PlayerData.instance(it).playbackMode } ?: cachedMode
        set(value) { cachedMode = value }
    private var endCancelledFor: String? = null
    private var pendingAudio: Pair<String, String>? = null
    private var watchedMs = 0L
    private var watchConfirmed = false
    private var lastTickAt = 0L
    private lateinit var learner: AudioLanguageLearner
    private val audioListener = AudioLanguageLearner.Listener { id, dub, orig ->
        if (!released && id == lastVideoId) pendingAudio = dub to orig
    }

    private val hideRunnable = Runnable {
        if (state.visible && !inRow() && state.scrubMs < 0) hide()
    }

    private fun inRow() = state.zone == PlayerZone.Related || state.zone == PlayerZone.Chapters
    private val pollRunnable = object : Runnable {
        override fun run() {
            if (released) return
            tick()
            handler.postDelayed(this, if (state.startLoading) LOADING_POLL_MS else if (touch || state.visible || state.buffering || state.pill != null || state.endCard) 250L else 500L)
        }
    }
    private val suggestionsRunnable = Runnable { refreshSuggestions() }

    private fun install(root: ViewGroup) {
        learner = AudioLanguageLearner.instance(root.context)
        playbackMode = PlayerData.instance(root.context).playbackMode
        root.findViewById<View>(R.id.playback_controls_dock)?.visibility = View.GONE
        root.findViewById<View>(R.id.playback_fragment_background)?.visibility = View.GONE

        touch = DeviceKind.isTouch(root.context)
        if (touch) {
            root.findViewById<View>(R.id.leanback_subtitles)?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            handler.postDelayed(pollRunnable, 100L)
            return
        }

        val view = ComposeView(root.context)
        view.isFocusable = false
        view.isClickable = false
        view.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = Density(density = constraints.maxWidth / 960f, fontScale = 1f)
                CompositionLocalProvider(LocalDensity provides density) {
                    AppTheme { ToobPlayerScreen(state) }
                }
            }
        }
        root.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        composeView = view
        handler.postDelayed(pollRunnable, 250L)
    }

    fun release() {
        released = true
        if (::learner.isInitialized && learner.listener === audioListener) learner.listener = null
        handler.removeCallbacksAndMessages(null)
        composeView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        composeView = null
        SponsorBlockController.setSkipListener(null)
    }

    private val returnRunnable = Runnable {
        if (!activityPaused && returnToControls) {
            returnToControls = false
            show(returnZone)
            returnZone = PlayerZone.Buttons
        }
    }

    fun onResume() {
        activityPaused = false
        if (returnToControls) {
            handler.removeCallbacks(returnRunnable)
            handler.postDelayed(returnRunnable, RETURN_TO_CONTROLS_DELAY_MS)
        }
    }

    fun onPause() {
        activityPaused = true
        handler.removeCallbacks(returnRunnable)
        state.scrubMs = -1
        state.pauseOverlay = false
    }

    fun onNewVideo(video: Video?) {
        val id = video?.videoId
        if (video != null && id != lastVideoId) {
            lastVideoId = id
            state.videoId = id
            state.startLoading = true
            state.waiting = false
            state.aspect = 16f / 9f
            loadStartedAt = SystemClock.uptimeMillis()
            watchLoading()
            state.buffering = false
            state.pauseOverlay = false
            state.scrubMs = -1
            state.pill = null
            state.pillLeaving = false
            state.pillFocused = false
            state.positionMs = 0L
            state.bufferedMs = 0L
            state.channelIconUrl = null
            state.segments = emptyList()
            state.chapters = emptyList()
            state.liked = false
            state.disliked = false
            state.subscribed = false
            state.bubbleBitmap = null
            state.badges = emptyList()
            state.next = null
            state.endCard = false
            endCancelledFor = null
            VideoLoaderController.sStopAtEndVideoId = null
            pendingAudio = null
            watchedMs = 0L
            watchConfirmed = false
            lastThumbIndex = -1
        }
        refreshInfo()
    }

    fun onTitle(title: String?) {
        if (title == null) return
        state.title = title
        if (state.startLoading) state.waiting = true
    }

    fun onChannelIcon(url: String?) {
        state.channelIconUrl = url
    }

    fun togglePlay() = setPlaying(!fragment.playWhenReady, flash = false).also { keepAlive() }

    fun pause() = setPlaying(false, flash = false)

    val videoId: String? get() = fragment.video?.videoId

    private var heldSpeed = 0f

    val speed: Float get() = fragment.speed.takeIf { it > 0f } ?: 1f

    fun setSpeed(value: Float) {
        val ctx = fragment.context ?: return
        val v = (Math.round(value * 20f) / 20f).coerceIn(.25f, 2f)
        PlayerData.instance(ctx).speed = v
        fragment.speed = v
        state.speedLabel = speedText(v)
    }

    val looping: Boolean get() = playbackMode == PlayerConstants.PLAYBACK_MODE_ONE

    fun setLooping(on: Boolean) {
        val ctx = fragment.context ?: return
        val mode = if (on) PlayerConstants.PLAYBACK_MODE_ONE else PlayerConstants.PLAYBACK_MODE_ALL
        PlayerData.instance(ctx).playbackMode = mode
        playbackMode = mode
    }

    fun replay() {
        cancelEndCard()
        fragment.toobSeek(0L)
        state.positionMs = 0L
        setPlaying(true, flash = false)
    }

    fun fillFrame(on: Boolean) {
        val ctx = fragment.context ?: return
        fragment.setResizeMode(if (on) PlayerConstants.RESIZE_MODE_FIT_BOTH else PlayerData.instance(ctx).resizeMode)
    }

    fun holdSpeed(on: Boolean) {
        if (on && heldSpeed == 0f) {
            heldSpeed = fragment.speed.takeIf { it > 0f } ?: 1f
            fragment.speed = 2f
        } else if (!on && heldSpeed > 0f) {
            fragment.speed = heldSpeed
            heldSpeed = 0f
        }
    }

    fun step(forward: Boolean) = jump(if (forward) SEEK_STEP_MS else -SEEK_STEP_MS)

    fun toggleControls() = if (state.visible) hide() else show(PlayerZone.Buttons)

    fun hideControls() = hide()

    fun press(button: Int) = buttonAction(button)

    fun pressMeta(index: Int) = metaAction(index)

    fun openChannel() = fragment.toobButton(R.id.action_channel, PlayerUI.BUTTON_OFF, false)

    fun pressPill() = activatePill()

    fun playNext() = playNextNow()

    fun stayHere() = cancelEndCard()

    fun openRelated(index: Int) = relatedAction(index)

    fun openChapter(index: Int) = chapterAction(index)

    fun nearRelatedEnd() {
        val card = state.related.lastOrNull() ?: return
        fragment.toobSuggestions().firstOrNull { System.identityHashCode(it) == card.key }?.let(fragment::toobScrollEnd)
    }

    fun scrubTo(fraction: Float) {
        val duration = state.durationMs
        if (duration <= 0L) return
        state.scrubMs = (duration * fraction.coerceIn(0f, 1f)).toLong()
        handler.removeCallbacks(hideRunnable)
        requestThumbnail(state.scrubMs)
    }

    fun finishScrub() = commitScrub()

    fun onSeekBarSegments(segments: List<SeekBarSegment>?) {
        if (segments == null) {
            state.segments = emptyList()
            return
        }
        val colored = segments.filter { it.color != BLACK }
        if (colored.isNotEmpty()) {
            state.segments = colored.map { BarSegment(it.startProgress, it.endProgress, Color(it.color), it.label) }
        }
    }

    fun onButtonState(buttonId: Int, buttonState: Int) {
        val on = buttonState == PlayerUI.BUTTON_ON
        when (buttonId) {
            R.id.action_thumbs_up -> state.liked = on
            R.id.action_thumbs_down -> state.disliked = on
            R.id.action_subscribe -> state.subscribed = on
            R.id.lb_control_closed_captioning -> state.subtitlesOn = on
            R.id.action_repeat -> playbackMode = buttonState
        }
        refreshInfo()
    }

    fun onNextVideo(video: Video?) {
        val title = video?.title
        state.next = if (video == null || title.isNullOrBlank()) null else NextVideo(
            title,
            video.author?.takeIf { it.isNotBlank() } ?: video.secondTitle?.toString().orEmpty(),
            video.badge?.takeIf { it.isNotBlank() },
            video.cardImageUrl?.takeIf { it.isNotBlank() },
        )
        if (state.next == null) state.endCard = false
    }

    fun onSuggestionsChanged() {
        handler.removeCallbacks(suggestionsRunnable)
        handler.postDelayed(suggestionsRunnable, SUGGESTIONS_DEBOUNCE_MS)
    }

    fun onProgressBar(show: Boolean) {
        if (show && !state.startLoading && state.durationMs <= 0L && fragment.toobPlaybackState == Player.STATE_IDLE) {
            state.startLoading = true
            loadStartedAt = SystemClock.uptimeMillis()
            watchLoading()
        }
    }

    private fun watchLoading() {
        handler.removeCallbacks(pollRunnable)
        handler.postDelayed(pollRunnable, LOADING_POLL_MS)
    }

    fun onFocusRelated(video: Video?) {
        if (video == null) return
        val idx = state.related.indexOfFirst { it.key == System.identityHashCode(video) }
        if (idx >= 0) state.relatedIndex = idx
    }

    fun isOverlayShown() = state.visible
    fun isControlsShown() = state.visible && state.zone != PlayerZone.Related
    fun isSuggestionsShown() = state.visible && state.zone == PlayerZone.Related

    fun showOverlay(show: Boolean) {
        if (show) {
            if (!state.visible) show(PlayerZone.Buttons)
        } else if (state.scrubMs < 0) {
            hide()
        }
    }

    fun showSuggestions(show: Boolean) {
        if (show) {
            if (state.related.isNotEmpty()) show(PlayerZone.Related) else if (!state.visible) show(PlayerZone.Buttons)
        } else if (state.scrubMs < 0) {
            hide()
        }
    }

    fun showControls(show: Boolean) {
        if (show) {
            if (!state.visible || inRow()) show(PlayerZone.Buttons)
        } else if (state.scrubMs < 0) {
            hide()
        }
    }

    fun onTickle() {
        if (!state.visible) show(PlayerZone.Buttons) else keepAlive()
    }

    private val skipListener = SponsorBlockController.SkipListener { source, label, color, startMs, endMs, auto ->
        handler.post {
            if (released) return@post
            pillSource = source
            pillToken++
            val c = Color(color)
            state.pill = SkipPill(label, c, auto, startMs, endMs, pillToken)
            state.pillLeaving = false
            state.pillFocused = true
            pillDeadline = SystemClock.uptimeMillis() + if (auto) PILL_UNDO_MS else PILL_OFFER_MS
        }
    }

    fun listenToSponsorBlock() {
        SponsorBlockController.setSkipListener(skipListener)
        learner.listener = audioListener
    }

    private fun dismissPill() {
        val pill = state.pill ?: return
        state.pillFocused = false
        if (state.pillLeaving) return
        state.pillLeaving = true
        handler.postDelayed({
            if (state.pill === pill) {
                state.pill = null
                state.pillLeaving = false
            }
        }, PILL_EXIT_MS)
    }

    private fun activatePill() {
        val pill = state.pill ?: return
        dismissPill()
        if (pill.audio) {
            learner.originalLabel()?.let { selectAudioLabel(it) }
        } else if (pill.undo) {
            pillSource?.watchSegment(pill.startMs, pill.endMs)
            state.playing = true
            showToast(fragment.getString(R.string.toob_pill_watching, pill.label))
        } else {
            fragment.toobSeek(pill.endMs)
        }
    }

    private enum class Key { Left, Right, Up, Down, Ok, Back, PlayPause, Play, Pause, Next, Prev, Forward, Rewind, Menu }

    private fun mapKey(code: Int): Key? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> Key.Left
        KeyEvent.KEYCODE_DPAD_RIGHT -> Key.Right
        KeyEvent.KEYCODE_DPAD_UP -> Key.Up
        KeyEvent.KEYCODE_DPAD_DOWN -> Key.Down
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A -> Key.Ok
        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> Key.Back
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_HEADSETHOOK -> Key.PlayPause
        KeyEvent.KEYCODE_MEDIA_PLAY -> Key.Play
        KeyEvent.KEYCODE_MEDIA_PAUSE -> Key.Pause
        KeyEvent.KEYCODE_MEDIA_NEXT -> Key.Next
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> Key.Prev
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> Key.Forward
        KeyEvent.KEYCODE_MEDIA_REWIND -> Key.Rewind
        KeyEvent.KEYCODE_MENU -> Key.Menu
        else -> null
    }

    fun onKey(event: KeyEvent): Boolean {
        if (released || activityPaused) return false
        val code = event.keyCode
        if (event.action == KeyEvent.ACTION_UP) return claimedKeys.remove(code)
        if (event.action != KeyEvent.ACTION_DOWN) return false

        val key = mapKey(code)
        val handled = if (key != null) handleKey(key, event.repeatCount) else fragment.toobPresenterKey(code)
        if (handled) claimedKeys.add(code)
        return handled
    }

    private fun handleKey(key: Key, repeat: Int): Boolean {
        if (state.startLoading) {
            if (key == Key.Back) return false
            if (key == Key.PlayPause || key == Key.Play || key == Key.Pause) return false
            return true
        }
        if (state.pauseOverlay) {
            if (key == Key.Back) return false
            state.pauseOverlay = false
            pausedSince = 0L
            when (key) {
                Key.Ok, Key.PlayPause, Key.Play -> { setPlaying(true, flash = true) }
                else -> { state.buttonIndex = PlayerButtons.PLAY; show(PlayerZone.Buttons) }
            }
            return true
        }
        if (state.endCard) {
            when (key) {
                Key.Left -> state.endFocus = 0
                Key.Right -> state.endFocus = 1
                Key.Ok -> if (state.endFocus == 0) playNextNow() else cancelEndCard()
                Key.Back -> cancelEndCard()
                Key.PlayPause, Key.Play, Key.Pause, Key.Next, Key.Prev -> return handleGlobal(key)
                else -> Unit
            }
            return true
        }
        if (state.pill != null && state.pillFocused && !state.pillLeaving) {
            if (key == Key.Ok) { activatePill(); return true }
            if (key == Key.Back) { dismissPill(); return true }
            state.pillFocused = false
        }
        if (handleGlobal(key)) return true
        return if (!state.visible) keyHidden(key, repeat) else keyVisible(key, repeat)
    }

    private fun handleGlobal(key: Key): Boolean {
        when (key) {
            Key.PlayPause -> { setPlaying(!fragment.playWhenReady, flash = !state.visible); if (state.visible) keepAlive(); return true }
            Key.Play -> { setPlaying(true, flash = !state.visible); return true }
            Key.Pause -> { setPlaying(false, flash = !state.visible); return true }
            Key.Next -> { fragment.toobNext(); return true }
            Key.Prev -> { fragment.toobPrevious(); return true }
            Key.Forward -> { jump(SEEK_STEP_MS); return true }
            Key.Rewind -> { jump(-SEEK_STEP_MS); return true }
            Key.Menu -> { if (state.visible) hide() else show(PlayerZone.Buttons); return true }
            else -> return false
        }
    }

    private fun keyHidden(key: Key, repeat: Int): Boolean {
        when (key) {
            Key.Back -> return false
            Key.Left, Key.Right -> {
                state.buttonIndex = PlayerButtons.PLAY
                show(PlayerZone.Bar)
            }
            else -> { state.buttonIndex = PlayerButtons.PLAY; show(PlayerZone.Buttons) }
        }
        return true
    }

    private fun keyVisible(key: Key, repeat: Int): Boolean {
        keepAlive()
        when (state.zone) {
            PlayerZone.Meta -> when (key) {
                Key.Left -> state.metaIndex = maxOf(0, state.metaIndex - 1)
                Key.Right -> state.metaIndex = minOf(if (state.hasComments) 3 else 2, state.metaIndex + 1)
                Key.Down -> state.zone = PlayerZone.Bar
                Key.Up, Key.Back -> hide()
                Key.Ok -> metaAction(state.metaIndex)
                else -> Unit
            }
            PlayerZone.Bar -> when (key) {
                Key.Left -> scrub(-1, repeat)
                Key.Right -> scrub(1, repeat)
                Key.Up -> { cancelScrub(); state.zone = PlayerZone.Meta }
                Key.Down -> { cancelScrub(); state.zone = PlayerZone.Buttons }
                Key.Ok -> if (state.scrubMs >= 0) commitScrub() else setPlaying(!fragment.playWhenReady, flash = false)
                Key.Back -> if (state.scrubMs >= 0) cancelScrub() else hide()
                else -> Unit
            }
            PlayerZone.Buttons -> when (key) {
                Key.Left -> state.buttonIndex = maxOf(0, state.buttonIndex - 1)
                Key.Right -> state.buttonIndex = minOf(PlayerButtons.COUNT - 1, state.buttonIndex + 1)
                Key.Up -> state.zone = PlayerZone.Bar
                Key.Down -> if (state.chapters.isNotEmpty()) openChapters() else if (state.related.isNotEmpty()) { state.zone = PlayerZone.Related; state.relatedIndex = 0 }
                Key.Back -> hide()
                Key.Ok -> buttonAction(state.buttonIndex)
                else -> Unit
            }
            PlayerZone.Chapters -> when (key) {
                Key.Left -> state.chapterFocus = maxOf(0, state.chapterFocus - 1)
                Key.Right -> state.chapterFocus = minOf(state.chapters.size - 1, state.chapterFocus + 1)
                Key.Up, Key.Back -> state.zone = PlayerZone.Buttons
                Key.Down -> if (state.related.isNotEmpty()) { state.zone = PlayerZone.Related; state.relatedIndex = 0 }
                Key.Ok -> chapterAction(state.chapterFocus)
                else -> Unit
            }
            PlayerZone.Related -> when (key) {
                Key.Left -> state.relatedIndex = maxOf(0, state.relatedIndex - 1)
                Key.Right -> {
                    state.relatedIndex = minOf(state.related.size - 1, state.relatedIndex + 1)
                    notifyScrollEnd()
                }
                Key.Up -> if (state.chapters.isNotEmpty()) openChapters() else state.zone = PlayerZone.Buttons
                Key.Back -> state.zone = PlayerZone.Buttons
                Key.Ok -> relatedAction(state.relatedIndex)
                else -> Unit
            }
        }
        return true
    }

    private fun metaAction(index: Int) {
        when (index) {
            0 -> {
                fragment.toobButton(R.id.action_subscribe, if (state.subscribed) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF, false)
            }
            1 -> {
                val wasLiked = state.liked
                fragment.toobButton(R.id.action_thumbs_up, if (wasLiked) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF, false)
                if (!wasLiked) state.disliked = false
            }
            2 -> {
                val wasDisliked = state.disliked
                fragment.toobButton(R.id.action_thumbs_down, if (wasDisliked) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF, false)
                if (!wasDisliked) state.liked = false
            }
            else -> openDialog(PlayerZone.Meta) { fragment.toobButton(R.id.action_chat, PlayerUI.BUTTON_OFF, false) }
        }
    }

    private fun buttonAction(index: Int) {
        when (index) {
            PlayerButtons.PREV -> { fragment.toobPrevious(); hide() }
            PlayerButtons.BACK10 -> { jump(-SEEK_STEP_MS) }
            PlayerButtons.PLAY -> setPlaying(!fragment.playWhenReady, flash = false)
            PlayerButtons.FWD10 -> { jump(SEEK_STEP_MS) }
            PlayerButtons.NEXT -> { fragment.toobNext(); hide() }
            PlayerButtons.CC -> openDialog { fragment.toobButton(R.id.lb_control_closed_captioning, if (state.subtitlesOn) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF, true) }
            PlayerButtons.QUALITY -> openDialog { fragment.toobButton(R.id.lb_control_high_quality, PlayerUI.BUTTON_OFF, false) }
            PlayerButtons.SPEED -> openDialog { fragment.toobButton(R.id.action_video_speed, if (fragment.speed != 1.0f) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF, true) }
            PlayerButtons.MORE -> openDialog { showMoreDialog() }
        }
    }

    private fun openDialog(zone: PlayerZone = PlayerZone.Buttons, action: () -> Unit) {
        returnToControls = true
        returnZone = zone
        hide()
        action()
        handler.removeCallbacks(returnRunnable)
        handler.postDelayed(returnRunnable, NO_DIALOG_RETURN_DELAY_MS)
    }

    private fun showMoreDialog() {
        val ctx = fragment.context ?: return
        val dialog = AppDialogPresenter.instance(ctx)
        val items = ArrayList<OptionItem>()
        fun add(title: String, id: Int, long: Boolean = false) {
            items.add(UiOptionItem.from(title) {
                dialog.closeDialog()
                handler.postDelayed({ fragment.toobButton(id, PlayerUI.BUTTON_OFF, long) }, 150L)
            })
        }
        fun t(id: Int) = fragment.getString(id)
        add(t(R.string.toob_more_queue), R.id.action_playback_queue)
        add(t(R.string.toob_more_playlist_add), R.id.action_playlist_add)
        add(t(R.string.toob_more_repeat), R.id.action_repeat, long = true)
        items.add(UiOptionItem.from(fragment.getString(R.string.toob_audio_track_menu)) {
            dialog.closeDialog()
            handler.postDelayed({ showAudioTrackDialog() }, 150L)
        })
        add(t(R.string.toob_more_playback_settings), R.id.lb_control_high_quality, long = true)
        add(t(R.string.toob_more_sponsorblock), R.id.action_content_block, long = true)
        add(t(R.string.toob_more_info), R.id.action_info)
        add(t(R.string.toob_more_channel), R.id.action_channel)
        add(t(R.string.toob_more_screen_off), R.id.action_screen_dimming)
        add(t(R.string.toob_more_zoom), R.id.action_video_zoom)
        add(t(R.string.toob_more_stats), R.id.action_video_stats)
        add(t(R.string.toob_more_share), R.id.action_share)
        add(t(R.string.toob_more_search), R.id.action_search)
        add(t(R.string.toob_more_pip), R.id.action_pip)
        val title = t(R.string.toob_btn_more)
        dialog.appendStringsCategory(title, items)
        dialog.showDialog(title)
    }

    private fun showAudioTrackDialog() {
        val ctx = fragment.context ?: return
        val dialog = AppDialogPresenter.instance(ctx)
        val formats = runCatching { fragment.audioFormats }.getOrNull().orEmpty()
        val current = runCatching { fragment.audioFormat?.language }.getOrNull()
        val labels = formats.mapNotNull { it.language }.distinct()
        val items = ArrayList<OptionItem>()
        for (label in labels) {
            items.add(UiOptionItem.from(audioTrackTitle(label), {
                dialog.closeDialog()
                handler.postDelayed({ selectAudioLabel(label) }, 150L)
            }, label == current))
        }
        if (items.isEmpty()) {
            showToast(fragment.getString(R.string.toob_audio_track_single))
            return
        }
        val title = fragment.getString(R.string.toob_audio_track_menu)
        dialog.appendRadioCategory(title, items)
        dialog.showDialog(title)
    }

    private fun audioTrackTitle(label: String): String {
        val (code, kind) = AudioLanguageLearner.parts(label)
        val name = AudioLanguageLearner.displayName(code, appLocale())
        return when {
            kind == "original" -> fragment.getString(R.string.toob_audio_kind_original, name)
            kind.contains("auto") -> fragment.getString(R.string.toob_audio_kind_auto, name)
            kind == "dubbed" -> fragment.getString(R.string.toob_audio_kind_dub, name)
            kind == "descriptive" -> fragment.getString(R.string.toob_audio_kind_description, name)
            else -> name
        }
    }

    private fun selectAudioLabel(label: String) {
        val formats = runCatching { fragment.audioFormats }.getOrNull().orEmpty()
        val item = formats.firstOrNull { it.language == label } ?: return
        learner.onManualChoice(label)
        fragment.setFormat(item)
    }

    private fun showAudioPill(dub: String, orig: String) {
        pillSource = null
        pillToken++
        state.pill = SkipPill(
            fragment.getString(R.string.toob_audio_dub_pill, AudioLanguageLearner.displayName(dub, appLocale())), Color(0xFF60A5FA),
            undo = false, startMs = 0L, endMs = Long.MAX_VALUE, token = pillToken, audio = true,
            action = fragment.getString(R.string.toob_audio_to_original, AudioLanguageLearner.displayName(orig, appLocale())),
        )
        state.pillLeaving = false
        state.pillFocused = true
        pillDeadline = SystemClock.uptimeMillis() + PILL_OFFER_MS
    }

    private fun playNextNow() {
        state.endCard = false
        fragment.toobNext()
    }

    private fun cancelEndCard() {
        state.endCard = false
        endCancelledFor = lastVideoId
        VideoLoaderController.sStopAtEndVideoId = lastVideoId
        showToast(fragment.getString(R.string.toob_autoplay_cancelled))
    }

    private fun checkEndCard(now: Long, ps: Int) {
        val dur = fragment.durationMs
        val pos = fragment.positionMs
        val speed = fragment.speed.takeIf { it > 0f } ?: 1f
        val left = if (dur > 0 && pos >= 0) ((dur - pos) / speed).toLong() else Long.MAX_VALUE
        val autoplays = when (playbackMode) {
            PlayerConstants.PLAYBACK_MODE_ALL, PlayerConstants.PLAYBACK_MODE_SHUFFLE, PlayerConstants.PLAYBACK_MODE_LIST -> true
            else -> false
        }
        val eligible = state.next != null && autoplays && dur > 30_000L && fragment.video?.isLive != true &&
            endCancelledFor != lastVideoId && !activityPaused && !state.startLoading && ps != Player.STATE_ENDED
        if (state.endCard) {
            if (!eligible || left > END_CARD_MS + 1_500L) {
                state.endCard = false
            } else {
                state.endRemainingMs = left
                state.endStamp = now
            }
        } else if (eligible && left in 1..END_CARD_MS && state.playing && !state.visible && state.scrubMs < 0 && !state.pauseOverlay) {
            dismissPill()
            state.endFocus = 0
            state.endRemainingMs = left
            state.endStamp = now
            state.endCard = true
        }
    }

    private fun openChapters() {
        val pos = fragment.positionMs
        var idx = 0
        for (i in state.chapters.indices) if (pos >= state.chapters[i].startMs) idx = i
        state.chapterFocus = idx
        state.zone = PlayerZone.Chapters
    }

    private fun chapterAction(index: Int) {
        val chapter = state.chapters.getOrNull(index) ?: return
        fragment.toobSeek(chapter.startMs)
        state.positionMs = chapter.startMs
        if (!fragment.playWhenReady) setPlaying(true, flash = false)
        hide()
    }

    private fun relatedAction(index: Int) {
        val card = state.related.getOrNull(index) ?: return
        val video = fragment.toobSuggestions().firstOrNull { System.identityHashCode(it) == card.key } ?: return
        hide()
        fragment.toobSuggestionClicked(video)
    }

    private fun notifyScrollEnd() {
        if (state.relatedIndex >= state.related.size - 4) {
            val card = state.related.lastOrNull() ?: return
            val video = fragment.toobSuggestions().firstOrNull { System.identityHashCode(it) == card.key } ?: return
            fragment.toobScrollEnd(video)
        }
    }

    private fun setPlaying(play: Boolean, flash: Boolean) {
        fragment.playWhenReady = play
        state.playing = play
        if (play) {
            state.pauseOverlay = false
            pausedSince = 0L
        }
        if (flash) flash(if (play) FLASH_PLAY else FLASH_PAUSE)
    }

    private fun jump(deltaMs: Long) {
        val dur = state.durationMs
        val target = (fragment.positionMs + deltaMs).coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
        fragment.toobSeek(target)
        state.positionMs = target
        flash(if (deltaMs < 0) FLASH_BACK else FLASH_FORWARD)
    }

    private fun scrub(dir: Int, repeat: Int) {
        val dur = state.durationMs
        if (dur <= 0L) return
        if (state.scrubMs < 0) {
            state.scrubMs = fragment.positionMs.coerceIn(0L, dur)
            updatePosition()
        }
        val scale = (dur / 754_000.0).coerceIn(1.0, 8.0)
        val step = if (repeat == 0) SEEK_STEP_MS.toDouble() else minOf(4_000 + repeat * 300, 12_000) * scale
        state.scrubMs = (state.scrubMs + dir * step.toLong()).coerceIn(0L, dur)
        requestThumbnail(state.scrubMs)
    }

    private fun cancelScrub() {
        state.scrubMs = -1L
        lastThumbIndex = -1
        thumbRequest++
        scheduleHide()
    }

    private fun commitScrub() {
        val target = state.scrubMs
        state.scrubMs = -1L
        thumbRequest++
        lastThumbIndex = -1
        if (target >= 0) {
            fragment.toobSeek(target)
            state.positionMs = target
        }
        scheduleHide()
    }

    private fun requestThumbnail(posMs: Long) {
        val provider: PlaybackSeekDataProvider? = fragment.toobSeekProvider()
        val positions = provider?.seekPositions
        if (provider == null || positions == null || positions.isEmpty()) {
            state.hasThumbnails = false
            return
        }
        state.hasThumbnails = true
        var idx = Arrays.binarySearch(positions, posMs)
        if (idx < 0) idx = -idx - 2
        idx = idx.coerceIn(0, positions.size - 1)
        if (idx == lastThumbIndex) return
        lastThumbIndex = idx
        val request = ++thumbRequest
        provider.getThumbnail(idx, object : PlaybackSeekDataProvider.ResultCallback() {
            override fun onThumbnailLoaded(bitmap: Bitmap?, index: Int) {
                if (!released && request == thumbRequest && bitmap != null) state.bubbleBitmap = bitmap.asImageBitmap()
            }
        })
    }

    private fun appLocale(): java.util.Locale {
        val conf = fragment.context?.resources?.configuration ?: return java.util.Locale.getDefault()
        @Suppress("DEPRECATION")
        return if (android.os.Build.VERSION.SDK_INT >= 24) conf.locales[0] else conf.locale
    }

    private fun show(zone: PlayerZone?) {
        if (fragment.isEngineInitialized) updatePosition()
        refreshInfo()
        if (zone != null) state.zone = zone
        state.pauseOverlay = false
        pausedSince = 0L
        if (!state.visible) {
            state.visible = true
            updatePosition()
            fragment.toobControlsShown(true)
        }
        keepAlive()
    }

    private fun hide() {
        val wasVisible = state.visible
        state.scrubMs = -1L
        thumbRequest++
        lastThumbIndex = -1
        state.visible = false
        state.zone = PlayerZone.Buttons
        handler.removeCallbacks(hideRunnable)
        pausedSince = SystemClock.uptimeMillis()
        if (wasVisible) fragment.toobControlsShown(false)
    }

    private fun keepAlive() {
        fragment.toobResetUiTimer()
        scheduleHide()
    }

    private fun scheduleHide() {
        handler.removeCallbacks(hideRunnable)
        if (state.visible && !inRow() && state.scrubMs < 0) handler.postDelayed(hideRunnable, AUTO_HIDE_MS)
    }

    private fun tick() {
        val now = SystemClock.uptimeMillis()
        val engine = fragment.isEngineInitialized
        val ps = if (engine) fragment.toobPlaybackState else Player.STATE_IDLE
        val pwr = engine && fragment.playWhenReady

        if (state.playing != pwr) state.playing = pwr

        if (state.startLoading) {
            if (ps == Player.STATE_READY || ps == Player.STATE_ENDED || !state.waiting && now - loadStartedAt > START_LOAD_TIMEOUT_MS) {
                state.startLoading = false
            }
        }

        val stalled = ps == Player.STATE_BUFFERING && pwr && !state.startLoading
        if (stalled) {
            if (bufferingSince == 0L) bufferingSince = now
            if (now - bufferingSince > BUFFERING_DELAY_MS && !state.buffering) state.buffering = true
        } else {
            bufferingSince = 0L
            if (state.buffering) state.buffering = false
        }

        if (touch || state.visible || state.pauseOverlay || state.pill != null) updatePosition()

        val paused = engine && !pwr && ps == Player.STATE_READY && !state.startLoading
        if (paused && !touch && !state.visible && !activityPaused && !state.endCard) {
            if (pausedSince == 0L) pausedSince = now
            if (!state.pauseOverlay && now - pausedSince >= PAUSE_SCREEN_DELAY_MS) {
                refreshInfo()
                updatePosition()
                state.pauseOverlay = true
            }
        } else if (!paused) {
            pausedSince = 0L
            if (state.pauseOverlay) state.pauseOverlay = false
        }

        val pill = state.pill
        if (pill != null && !state.pillLeaving) {
            if (now > pillDeadline) {
                dismissPill()
            } else if (!pill.undo) {
                val pos = fragment.positionMs
                if (pos >= pill.endMs || pos < pill.startMs) dismissPill()
            }
        }

        if (engine) checkEndCard(now, ps)

        pendingAudio?.let { (dub, orig) ->
            if (!state.startLoading && ps == Player.STATE_READY) {
                pendingAudio = null
                if (!state.endCard) showAudioPill(dub, orig)
            }
        }
        if (pwr && ps == Player.STATE_READY && lastTickAt > 0L) watchedMs += (now - lastTickAt).coerceAtMost(1_000L)
        lastTickAt = now
        if (!watchConfirmed && watchedMs >= AUDIO_CONFIRM_MS) {
            watchConfirmed = true
            learner.onWatchedAWhile()
        }

        if (state.toast != null && now > toastDeadline) state.toast = null
    }

    private fun updatePosition() {
        if (!fragment.isEngineInitialized) return
        val pos = fragment.positionMs
        if (pos >= 0) state.positionMs = pos
        val dur = fragment.durationMs
        state.durationMs = if (dur > 0) dur else 0L
        state.bufferedMs = fragment.toobBufferedPositionMs()
    }

    private fun showToast(text: String) {
        state.toast = text
        toastDeadline = SystemClock.uptimeMillis() + 2_200L
    }

    private fun flash(kind: Int) {
        state.flashKind = kind
        state.flashToken++
    }

    private fun refreshInfo() {
        val v = fragment.video ?: return
        val title = v.titleFull
        if (title != null && title.isNotBlank()) state.title = title
        val author = v.author.orEmpty()
        state.channel = author
        state.meta = metaOf(v, author)
        state.subscribers = v.subscriberCount.orEmpty()
        state.likeCount = localCount(v.likeCount)
        state.dislikeCount = localCount(v.dislikeCount)
        state.description = v.description.orEmpty()
        val urls = ArrayList<String>(3)
        v.bgImageUrl?.takeIf { it.isNotBlank() && !it.contains("placeholder", true) }?.let { urls += it }
        v.cardImageUrl?.takeIf { it.isNotBlank() }?.let { urls += it }
        if (!v.videoId.isNullOrBlank()) urls += "https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg"
        if (urls != state.thumbnailUrls) state.thumbnailUrls = urls
        state.speedLabel = speedText(fragment.speed)
        state.qualityLabel = qualityText()
        val badges = HQDialogController.videoBadges(runCatching { fragment.videoFormats }.getOrNull())
        if (badges != state.badges) state.badges = badges
        state.endsAt = endsAtText()
    }

    private fun localCount(raw: String?): String {
        val text = raw?.trim().orEmpty()
        val match = SHORT_COUNT.matchEntire(text) ?: return text
        val unit = when (match.groupValues[2].uppercase()) {
            "K" -> R.string.toob_unit_thousand
            "M" -> R.string.toob_unit_million
            else -> R.string.toob_unit_billion
        }
        return match.groupValues[1] + fragment.getString(unit)
    }

    private fun metaOf(v: Video, author: String): String {
        val second = v.secondTitleFull?.toString().orEmpty()
        if (second.isBlank()) return ""
        val parts = second.split('•', '·').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        if (parts.size > 1 && author.isNotEmpty() && (parts[0].equals(author, true) || author.contains(parts[0], true))) parts.removeAt(0)
        return parts.joinToString("  •  ")
    }

    private fun speedText(speed: Float): String {
        val nf = java.text.NumberFormat.getNumberInstance(java.util.Locale(appLocale().language))
            .apply { minimumFractionDigits = 1; maximumFractionDigits = 2 }
        return nf.format((if (speed <= 0f) 1f else speed).toDouble()) + "×"
    }

    private fun qualityText(): String =
        HQDialogController.qualityLabel(fragment.videoFormat) ?: fragment.getString(watch.toob.common.R.string.toob_quality_auto)

    private fun endsAtText(): String {
        val dur = state.durationMs
        if (dur <= 0L) return ""
        val speed = fragment.speed.takeIf { it > 0f } ?: 1f
        val remaining = ((dur - fragment.positionMs.coerceAtLeast(0L)) / speed).toLong()
        val c = Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis() + remaining }
        val ctx = fragment.context ?: return ""
        val time = android.text.format.DateFormat.getTimeFormat(ctx).format(c.time)
        return fragment.getString(R.string.toob_ends_at, time)
    }

    private fun refreshSuggestions() {
        if (released) return
        val all = fragment.toobSuggestions()
        val chapters = ArrayList<ChapterMark>()
        val cards = ArrayList<RelatedCard>(all.size)
        for (v in all) {
            if (v.isChapter) {
                chapters += ChapterMark(v.startTimeMs, v.title.orEmpty(), v.cardImageUrl?.takeIf { it.isNotBlank() })
            } else {
                val title = v.title ?: continue
                val sub = (v.secondTitle?.toString()).orEmpty().ifBlank { v.author.orEmpty() }
                cards += RelatedCard(System.identityHashCode(v), title, sub, v.badge?.takeIf { it.isNotBlank() }, v.cardImageUrl)
            }
        }
        state.chapters = chapters.sortedBy { it.startMs }
        if (state.chapterFocus >= state.chapters.size) state.chapterFocus = maxOf(0, state.chapters.size - 1)
        if (state.chapters.isEmpty() && state.zone == PlayerZone.Chapters) state.zone = PlayerZone.Buttons
        state.related = cards
        if (touch) refreshInfo()
        if (state.relatedIndex >= cards.size) state.relatedIndex = maxOf(0, cards.size - 1)
    }
}
