package watch.toob.tv.redesign.phone

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.support.v4.media.session.MediaSessionCompat
import android.util.Rational
import android.view.OrientationEventListener
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.local.LocalNotices
import watch.toob.common.app.presenters.ChannelPresenter
import watch.toob.common.app.presenters.PlaybackPresenter
import watch.toob.common.app.presenters.SearchPresenter
import watch.toob.common.app.presenters.dialogs.AccountSelectionPresenter
import watch.toob.common.app.presenters.dialogs.BootDialogPresenter
import watch.toob.common.app.presenters.dialogs.VideoActionPresenter
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter
import watch.toob.common.app.views.BrowseView
import watch.toob.common.app.views.ChannelUploadsView
import watch.toob.common.app.views.ChannelView
import watch.toob.common.app.views.PlaybackView
import watch.toob.common.app.views.SearchView
import watch.toob.common.app.views.ViewManager
import watch.toob.common.misc.DeviceKind
import watch.toob.common.misc.StartupTasks
import watch.toob.common.prefs.BlockedChannelData
import watch.toob.common.prefs.GeneralData
import watch.toob.common.prefs.PlayerData
import watch.toob.common.remote.Remote
import watch.toob.googlecommon.common.locale.LocaleManager
import watch.toob.sharedutils.locale.LocaleUpdater
import watch.toob.tv.R
import watch.toob.tv.redesign.AppLock
import watch.toob.tv.redesign.channel.ChannelController
import watch.toob.tv.redesign.data.CardKind
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.phone.news.ChannelBells
import watch.toob.tv.redesign.phone.news.NewsNotifier
import watch.toob.tv.redesign.transfer.TransferFlow
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.ContentFilter
import watch.toob.tv.redesign.ui.HomeWish
import watch.toob.tv.redesign.ui.SearchEntry
import watch.toob.tv.redesign.youtube.AppSettingsRepository
import watch.toob.tv.redesign.youtube.BackendInit
import watch.toob.tv.redesign.youtube.PlaybackTweaks
import watch.toob.tv.redesign.youtube.VideoPlaybackLauncher
import watch.toob.tv.redesign.youtube.YouTubeAccountRepository
import watch.toob.tv.redesign.youtube.YouTubeFeedRepository
import watch.toob.tv.redesign.youtube.applyTitle
import watch.toob.tv.ui.playback.PlaybackActivity
import watch.toob.tv.ui.playback.PlaybackFragment
import watch.toob.youtubeapi.service.internal.MediaServiceData
import java.util.Locale

class PhoneActivity : PlaybackActivity(), ViewManager.ViewHost {
    private val scope = CoroutineScope(SupervisorJob() + AndroidUiDispatcher.Main)
    private val ui = PhoneUi(scope)
    private val account = YouTubeAccountRepository()
    private var knownAccount: Pair<Boolean, String?>? = null
    private var unlocked by mutableStateOf(false)
    private var blocked by mutableStateOf<String?>(null)
    private var blockedChanges by mutableIntStateOf(0)
    private val blockListener = BlockedChannelData.BlockedChannelListener { blockedChanges++ }
    private val remoteListener = Runnable {
        blocked = Remote.blockedMessage()
        if (blocked != null) dropPlayer()
    }
    private val turned = Runnable { ui.turning = false }
    private var uprightListener: OrientationEventListener? = null
    private var barsOutdated = false
    private var inFront = false
    private var shownLocale: Locale? = null
    private var started = false
    private var isNewsWanted = false
    private var isRationaleShown = false
    private var wantedBell: BellAsk? = null
    private var pendingView: Class<*>? = null
    private lateinit var lock: AppLock
    private lateinit var container: FrameLayout
    private val background = object : BackgroundHost {
        override val wanted: Boolean get() = ui.background && ui.player != null
        override val session: MediaSessionCompat? get() = findPlaybackFragment()?.toobSession()
        override val playing: Boolean get() = findPlaybackFragment()?.let { it.playWhenReady && it.containsMedia() } == true
        override val title: String get() = ui.player?.state?.title.orEmpty()
        override val channel: String get() = ui.player?.state?.channel.orEmpty()
        override val videoId: String? get() = ui.player?.state?.videoId
        override val artUrls: List<String> get() = ui.player?.state?.thumbnailUrls.orEmpty()

        override fun showArt(videoId: String, art: Bitmap) {
            findPlaybackFragment()?.toobSessionArt(videoId, art)
        }

        override fun expire() = releaseHidden()

        override fun dismiss() {
            ui.player?.pause()
            releaseHidden()
        }
    }

    override fun isTouchUi(): Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        shownLocale = LocaleUpdater.getSavedLocale(this)
        LocaleManager.unhold()
        PlaybackTweaks.applyFromIntent(this, intent)
        isNewsWanted = savedInstanceState == null && intent?.action == NewsNotifier.OPEN_NEWS
        BackendInit.ensure(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        showBars(true)

        Remote.init(this)
        blocked = Remote.blockedMessage()
        Remote.addListener(remoteListener)
        BlockedChannelData.instance(this).addListener(blockListener)
        Remote.countSession(this)

        val repository = YouTubeFeedRepository(this)
        val launcher = VideoPlaybackLauncher(this, repository)
        val services = AppServices(
            sections = repository,
            search = repository,
            settings = AppSettingsRepository(this),
            details = repository,
            own = repository,
            account = account,
            onPlay = launcher::play,
            childMode = { GeneralData.instance(this).isChildModeEnabled },
            contentFilter = {
                val content = MediaServiceData.instance()
                ContentFilter((0 until 31).filter { content.isContentHidden(1 shl it) }, BlockedChannelData.instance(this).channelKeys)
            },
            blockedChanges = { blockedChanges },
        )
        fun menu(card: VideoCard) {
            val item = repository.mediaItem(card.key)
            VideoMenuPresenter.instance(this).showMenu((if (item != null) Video.from(item) else Video.from(card.videoId)).also(::applyTitle))
        }
        container = FrameLayout(this).apply { id = R.id.phone_player }
        container.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.post { openPending() }
            }

            override fun onViewDetachedFromWindow(v: View) = Unit
        })
        val callbacks = PhoneCallbacks(
            actions = CardActions({ card -> repository.mediaItem(card.key)?.takeIf { card.browseId != null && card.kind == CardKind.VIDEO }?.let { VideoActionPresenter.instance(this).apply(Video.from(it)) } ?: launcher.play(card) }, ::menu),
            close = ::closePlayer,
            closeChannel = ::closeChannel,
            closeUploads = ::closeUploads,
            full = ::setFullscreen,
            share = ::share,
            voice = ::listen,
            levels = ScreenLevels(::brightness, ::changeBrightness, ::volume, ::changeVolume),
            channel = ::openSubscribed,
            background = ::changeBackground,
            bell = BellCallbacks(::toggleBell, ::askNotify, ::openNotifySettings),
            channelOf = { card -> repository.mediaItem(card.key)?.channelId },
        )
        ui.childMode = GeneralData.instance(this).isChildModeEnabled
        ui.shortsHidden = shortsHidden()
        syncAccount()
        ui.background = playerData.backgroundMode == PlayerData.BACKGROUND_MODE_SOUND
        watchPlayback()
        watchOrientation()
        lock = AppLock(this, ::onLockChanged) { moveTaskToBack(true) }
        unlocked = lock.start()

        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceIn(.9f, 1.5f))) {
                AppTheme {
                    val stop = blocked
                    when {
                        stop != null -> PhoneBlocked(stop) { BootDialogPresenter.instance(this).checkNow() }
                        unlocked -> PhoneApp(ui, services, container, callbacks)
                        else -> Box(Modifier.fillMaxSize().background(Ink))
                    }
                }
            }
        }
        getViewManager().setViewHost(this)
        if (unlocked) onUnlocked()
        getViewManager().takePendingHostView()?.let { view -> window.decorView.post { showView(view) } }
        applyOrientation()
    }

    override fun applyFullscreenModeIfNeeded() {
        showBars(!ui.fullscreen)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        barsOutdated = true
        if (intent.action == NewsNotifier.OPEN_NEWS) isNewsWanted = true
    }

    override fun onResume() {
        super.onResume()
        inFront = true
        showLocale()
        Remote.refresh(this)
        readSettings()
        lock.resume()
        syncAccount()
        val wanted = PhoneRequests.takeAsk()
        if (wanted != null && unlocked) ui.ask = wanted
        if (unlocked && HomeWish.take()) goHome()
        syncBell()
        openNews()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        readSettings()
        if (barsOutdated && !ui.fullscreen) showBars(false)
        barsOutdated = false
        applyFullscreenModeIfNeeded()
        applyOrientation()
    }

    private fun showLocale() {
        val locale = LocaleUpdater.getSavedLocale(this)
        if (locale == shownLocale) return
        shownLocale = locale
        window.decorView.dispatchConfigurationChanged(Configuration(resources.configuration))
        ui.reload++
        NewsNotifier.renameChannel(this)
    }

    private fun readSettings() {
        ui.childMode = GeneralData.instance(this).isChildModeEnabled
        if (ui.childMode) {
            ui.search = false
            ui.support = false
            if (!ui.signedIn) ui.bell = false
        }
        ui.player?.state?.childMode = ui.childMode
        ui.shortsHidden = shortsHidden()
        ui.background = playerData.backgroundMode == PlayerData.BACKGROUND_MODE_SOUND
    }

    override fun onPause() {
        lock.pause()
        if (background.wanted && background.playing) PhonePlaybackService.start(this)
        if (Build.VERSION.SDK_INT <= 23) holdEngine()
        super.onPause()
        inFront = false
    }

    override fun onStop() {
        if (Build.VERSION.SDK_INT > 23) holdEngine()
        releaseUpright()
        super.onStop()
    }

    override fun onDestroy() {
        getViewManager().removeViewHost(this)
        Remote.removeListener(remoteListener)
        BlockedChannelData.instance(this).removeListener(blockListener)
        if (PhonePlaybackService.host === background) {
            PhonePlaybackService.stop()
            PhonePlaybackService.host = null
        }
        ui.channel?.release()
        ui.uploads?.finish()
        scope.cancel()
        lock.stop()
        uprightListener?.disable()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onConfigurationChanged(newConfig: Configuration) {
        val current = resources.configuration
        if (current.fontScale != newConfig.fontScale || current.densityDpi != newConfig.densityDpi) {
            resources.updateConfiguration(
                Configuration(current).apply { fontScale = newConfig.fontScale; densityDpi = newConfig.densityDpi },
                resources.displayMetrics,
            )
        }
        super.onConfigurationChanged(newConfig)
        if (DeviceKind.isTablet(this) || ui.player == null || !ui.expanded) return
        val landscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (landscape != ui.fullscreen) {
            if (!landscape) holdFrame()
            ui.fullscreen = landscape
            showBars(!landscape)
        }
    }

    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun onUserLeaveHint() {
        if (ui.background) return
        val small = Build.VERSION.SDK_INT >= 26 && findPlaybackFragment() != null && ui.expanded && ui.player?.state?.playing == true
        if (!small || playerData.backgroundMode != PlayerData.BACKGROUND_MODE_DEFAULT || viewManager.isNewViewPending) {
            super.onUserLeaveHint()
            return
        }
        enterSmallWindow()
    }

    private fun enterSmallWindow(): Boolean {
        val fragment = findPlaybackFragment()
        if (Build.VERSION.SDK_INT < 26 || fragment == null) return false
        fragment.blockEngine(true)
        val aspect = (ui.player?.state?.aspect ?: 1.78f).coerceIn(.45f, 2.3f)
        val entered = runCatching {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational((aspect * 1000).toInt(), 1000)).build())
        }.getOrDefault(false)
        if (!entered) fragment.blockEngine(false)
        return entered
    }

    private fun enterSmallWindowWhenReady(tries: Int) {
        if (isDestroyed || ui.player == null) return
        when {
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> enterSmallWindow()
            tries > 0 -> window.decorView.postDelayed({ enterSmallWindowWhenReady(tries - 1) }, 100)
            else -> findPlaybackFragment()?.blockEngine(false)
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        if (ui.pip && !isInPictureInPictureMode) holdFrame()
        ui.pip = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            ui.ask = null
            ui.playerSettings = false
        }
        window.decorView.removeCallbacks(closeSmallWindow)
        if (isInPictureInPictureMode || lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        window.decorView.postDelayed(closeSmallWindow, 700)
    }

    private val closeSmallWindow = Runnable {
        if (ui.pip || lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@Runnable
        ui.player?.pause()
        releaseHidden()
    }

    private fun holdEngine() {
        if (ui.background) findPlaybackFragment()?.blockEngine(background.wanted && background.playing)
    }

    private fun releaseHidden() {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        val fragment = findPlaybackFragment() ?: return
        fragment.blockEngine(false)
        fragment.maybeReleasePlayer()
    }

    private fun watchPlayback() {
        PhonePlaybackService.host = background
        scope.launch {
            snapshotFlow { ui.background && ui.player?.state?.playing == true }.collect { if (it) PhonePlaybackService.start(this@PhoneActivity) else PhonePlaybackService.poke() }
        }
        scope.launch {
            snapshotFlow { ui.background && ui.player != null }.collect { if (!it) PhonePlaybackService.stop() }
        }
        scope.launch {
            snapshotFlow { ui.player?.state?.run { listOf(videoId, title, channel, thumbnailUrls) } }.collect {
                if (it != null) findPlaybackFragment()?.toobRefreshSession()
                PhonePlaybackService.poke()
            }
        }
    }

    private fun watchOrientation() {
        scope.launch {
            snapshotFlow { Triple(ui.expanded, ui.dragging, ui.tab) }.collectLatest { (open, dragging, _) ->
                if (dragging) return@collectLatest
                if (open) delay(SETTLE_MS) else releaseUpright()
                applyOrientation()
            }
        }
    }

    private fun holdUpright() {
        uprightListener?.disable()
        val listener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation in 0..UPRIGHT_DEGREES || orientation in 360 - UPRIGHT_DEGREES..359) releaseUpright()
            }
        }
        uprightListener = listener.takeIf { it.canDetectOrientation() }?.also { it.enable() }
    }

    private fun releaseUpright() {
        val listener = uprightListener ?: return
        uprightListener = null
        listener.disable()
        applyOrientation()
    }

    private fun changeBackground(on: Boolean) {
        ui.background = on
        playerData.backgroundMode = if (on) PlayerData.BACKGROUND_MODE_SOUND else PlayerData.BACKGROUND_MODE_DEFAULT
        if (on && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFY_REQUEST)
        }
    }

    override fun showView(viewClass: Class<*>): Boolean {
        if (isFinishing || isDestroyed || viewClass !in SHOWN_VIEWS) return false
        if (!unlocked || blocked != null || !container.isAttachedToWindow) {
            if (viewClass != BrowseView::class.java || pendingView == null) pendingView = viewClass
            return true
        }
        when (viewClass) {
            PlaybackView::class.java -> openPlayer()
            ChannelView::class.java -> openChannel()
            ChannelUploadsView::class.java -> openUploads()
            SearchView::class.java -> if (!GeneralData.instance(this).isChildModeEnabled) {
                collapse()
                closeUploads()
                closeChannel()
                ui.bell = false
                ui.signIn = false
                ui.history = false
                ui.searchEntry = SearchPresenter.instance(this).run { SearchEntry(takeSearchText(), takeVoice(), takeStartPlay()) }
                ui.search = true
            }
            else -> collapse()
        }
        return true
    }

    private fun openPending() {
        val view = pendingView ?: return
        pendingView = null
        showView(view)
    }

    override fun getShownView(): Class<*> = when {
        ui.expanded -> PlaybackView::class.java
        ui.uploads != null -> ChannelUploadsView::class.java
        ui.channel != null -> ChannelView::class.java
        else -> BrowseView::class.java
    }

    override fun isInFront(): Boolean = inFront

    override fun finish() {
        if (ui.expanded) {
            if (findPlaybackFragment()?.isEngineBlocked == true && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                window.decorView.postDelayed({ enterSmallWindowWhenReady(20) }, SMALL_WINDOW_DELAY_MS)
            } else closePlayer()
            return
        }
        moveTaskToBack(true)
    }

    override fun finishReally() = finish()

    private fun openPlayer() {
        val id = PlaybackPresenter.instance(this).video?.videoId
        if (ui.tab == 1 && id != null && id != ui.shortId) {
            ui.fromShorts = false
            ui.tab = 0
        }
        if (ui.player == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.phone_player, PlaybackFragment(), getString(R.string.playback_tag))
                .commitNowAllowingStateLoss()
            val fragment = findPlaybackFragment()
            fragment?.toobSessionListener { PhonePlaybackService.poke() }
            ui.player = fragment?.toobUi
        }
        ui.leaving = false
        if (id != null && !ui.signedIn) scope.launch(Dispatchers.IO) { ChannelBells.markRead(this@PhoneActivity, setOf(id)) }
        ui.expand()
        applyOrientation()
    }

    private fun closePlayer() {
        if (ui.player == null) return
        if (ui.fullscreen) setFullscreen(false)
        ui.player?.pause()
        ui.dismiss(::removePlayer)
    }

    private fun removePlayer() {
        val fragment = findPlaybackFragment()
        ui.player = null
        ui.leaving = false
        if (fragment != null && !isDestroyed) {
            fragment.onFinish()
            supportFragmentManager.beginTransaction().remove(fragment).commitNowAllowingStateLoss()
            findPlaybackFragment()
        }
        applyOrientation()
    }

    private fun dropPlayer() {
        if (ui.player == null || isDestroyed) return
        if (ui.fullscreen) setFullscreen(false)
        ui.player?.pause()
        ui.fromShorts = false
        ui.gone()
        removePlayer()
    }

    private fun collapse() {
        if (ui.fullscreen) setFullscreen(false)
        if (ui.player != null) ui.minimize()
    }

    private fun openSubscribed(chip: ChannelChip) {
        val channel = Video()
        channel.channelId = chip.id
        channel.title = chip.title
        channel.cardImageUrl = chip.avatarUrl
        channel.isSubscribed = true
        ChannelPresenter.instance(this).openChannel(channel)
    }

    private fun openChannel() {
        collapse()
        ui.uploads?.let { closeUploads() }
        val current = ui.channel
        if (current != null) current.resume() else {
            val controller = ChannelController(this)
            ui.channel = controller
            controller.start()
        }
    }

    private fun closeChannel() {
        val controller = ui.channel ?: return
        ui.channel = null
        controller.finish()
        controller.release()
    }

    private fun openUploads() {
        collapse()
        ui.uploads?.finish()
        val controller = UploadsController(this)
        ui.uploads = controller
        controller.start()
    }

    private fun closeUploads() {
        val controller = ui.uploads ?: return
        ui.uploads = null
        controller.finish()
    }

    private fun holdFrame() {
        ui.turning = true
        window.decorView.removeCallbacks(turned)
        window.decorView.postDelayed(turned, TURN_MS)
    }

    private fun setFullscreen(on: Boolean) {
        if (ui.fullscreen && !on) {
            holdFrame()
            if (!DeviceKind.isTablet(this)) holdUpright()
        }
        ui.fullscreen = on
        showBars(!on)
        if (!DeviceKind.isTablet(this)) {
            val portraitVideo = (ui.player?.state?.aspect ?: 1f) < 1f
            requestedOrientation = when {
                !on -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                portraitVideo -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
    }

    private fun applyOrientation() {
        if (DeviceKind.isTablet(this) || ui.fullscreen) return
        val follow = ui.expanded && ui.tab != 1 && uprightListener == null && Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        requestedOrientation = if (follow) ActivityInfo.SCREEN_ORIENTATION_USER else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    private fun showBars(show: Boolean) {
        val bars = WindowInsetsControllerCompat(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        if (show) bars.show(WindowInsetsCompat.Type.systemBars()) else bars.hide(WindowInsetsCompat.Type.systemBars())
        if (Build.VERSION.SDK_INT <= 30) {
            val view = window.decorView
            val immersive = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN
            @Suppress("DEPRECATION")
            view.systemUiVisibility = if (show) view.systemUiVisibility and immersive.inv() else view.systemUiVisibility or immersive
        }
    }

    private fun share() {
        val id = findPlaybackFragment()?.video?.videoId ?: return
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://youtu.be/$id")
        startActivity(Intent.createChooser(send, null))
    }

    private fun listen(onText: (String) -> Unit) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        addOnResult { code, result, data ->
            if (code == VOICE_REQUEST && result == Activity.RESULT_OK) data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onText)
        }
        runCatching { startActivityForResult(intent, VOICE_REQUEST) }
    }

    private fun brightness(): Float {
        val own = window.attributes.screenBrightness
        return if (own >= 0f) own else Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
    }

    private fun changeBrightness(value: Float) {
        window.attributes = window.attributes.apply { screenBrightness = value.coerceIn(.01f, 1f) }
    }

    private fun audio() = getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private fun volume(): Float = audio().run { getStreamVolume(AudioManager.STREAM_MUSIC) / getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat() }

    private fun changeVolume(value: Float) = audio().run {
        runCatching { setStreamVolume(AudioManager.STREAM_MUSIC, (value * getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toInt(), 0) }
        Unit
    }

    private fun shortsHidden() = MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_SHORTS_ALL)

    private fun syncAccount() {
        val now = account.isSignedIn() to account.accountKey()
        if (now == knownAccount) return
        if (knownAccount != null) ui.reload++
        knownAccount = now
        ui.signedIn = now.first
        ui.history = false
        ui.clearing = false
    }

    private fun onLockChanged(open: Boolean) {
        unlocked = open
        if (open) onUnlocked() else closeAll()
    }

    private fun closeAll() {
        dropPlayer()
        closeUploads()
        closeChannel()
        ui.search = false
        ui.bell = false
        ui.signIn = false
        ui.history = false
        ui.clearing = false
        ui.settings = false
        ui.support = false
        ui.playerSettings = false
        ui.ask = null
        ui.bellAsk = null
    }

    private fun openNews() {
        if (!isNewsWanted || !unlocked) return
        isNewsWanted = false
        if (ui.childMode || ui.signedIn) return
        goHome()
        ui.bell = true
    }

    private fun syncBell() {
        ui.bellAllowed = NewsNotifier.isAllowed(this)
        val wanted = wantedBell ?: return
        wantedBell = null
        if (ui.bellAllowed) turnBellOn(wanted)
    }

    private fun toggleBell(channelId: String, title: String) {
        ui.bellAllowed = NewsNotifier.isAllowed(this)
        val memory = getSharedPreferences(TransferFlow.MEMORY, MODE_PRIVATE)
        when {
            ui.bellAllowed && ChannelBells.isOn(channelId) -> {
                ChannelBells.turnOff(this, channelId)
                LocalNotices.show(this, getString(R.string.toob_bell_turned_off, title), LocalNotices.Kind.BELL_OFF)
            }
            ui.bellAllowed -> turnBellOn(BellAsk(channelId, title, false))
            else -> ui.bellAsk = BellAsk(channelId, title, isOff = isNotifyGranted() || memory.getBoolean(NOTIFY_REFUSED, false) && !canAskNotify())
        }
    }

    private fun turnBellOn(ask: BellAsk) {
        getSharedPreferences(TransferFlow.MEMORY, MODE_PRIVATE).edit().remove(NOTIFY_REFUSED).apply()
        if (!ChannelBells.isOn(ask.channelId)) ChannelBells.turnOn(this, ask.channelId)
        LocalNotices.show(this, R.string.toob_bell_turned_on, LocalNotices.Kind.BELL)
    }

    private fun isNotifyGranted() = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun canAskNotify() = Build.VERSION.SDK_INT >= 33 && ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)

    private fun askNotify(ask: BellAsk) {
        ui.bellAsk = null
        if (Build.VERSION.SDK_INT < 33) return
        isRationaleShown = canAskNotify()
        wantedBell = ask
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), BELL_REQUEST)
    }

    private fun openNotifySettings(ask: BellAsk) {
        ui.bellAsk = null
        wantedBell = ask
        runCatching { startActivity(NewsNotifier.settings(this)) }
            .recoverCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) }
            .onFailure { wantedBell = null }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != BELL_REQUEST || grantResults.isEmpty()) return
        val ask = wantedBell
        syncBell()
        if (ask == null || ui.bellAllowed || isRationaleShown || canAskNotify()) return
        getSharedPreferences(TransferFlow.MEMORY, MODE_PRIVATE).edit().putBoolean(NOTIFY_REFUSED, true).apply()
        ui.bellAsk = BellAsk(ask.channelId, ask.title, isOff = true)
    }

    private fun goHome() {
        collapse()
        closeUploads()
        closeChannel()
        ui.search = false
        ui.bell = false
        ui.signIn = false
        ui.history = false
        ui.settings = false
        ui.support = false
        ui.tab = if (ui.childMode) 2 else 0
    }

    private fun openSignInWish() {
        val memory = getSharedPreferences(TransferFlow.MEMORY, MODE_PRIVATE)
        if (!memory.getBoolean(TransferFlow.WISH, false)) return
        memory.edit().remove(TransferFlow.WISH).apply()
        if (!ui.signedIn) ui.signIn = true
    }

    private fun onUnlocked() {
        syncAccount()
        if (started) return openNews()
        started = true
        openSignInWish()
        window.decorView.post(::openNews)
        StartupTasks.run(this)
        AccountSelectionPresenter.instance(this).show()
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed) BootDialogPresenter.instance(this).start()
        }, UPDATE_CHECK_DELAY_MS)
    }

    private companion object {
        val SHOWN_VIEWS = setOf<Class<*>>(
            PlaybackView::class.java, ChannelView::class.java, ChannelUploadsView::class.java, SearchView::class.java, BrowseView::class.java,
        )
        const val NOTIFY_REQUEST = 4712
        const val BELL_REQUEST = 4713
        const val NOTIFY_REFUSED = "notify_refused"
        const val SMALL_WINDOW_DELAY_MS = 350L
        const val VOICE_REQUEST = 4711
        const val UPDATE_CHECK_DELAY_MS = 8_000L
        const val TURN_MS = 1_200L
        const val SETTLE_MS = 100L
        const val UPRIGHT_DEGREES = 30
    }
}
