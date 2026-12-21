package watch.toob.tv.redesign.phone

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.util.Rational
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.presenters.dialogs.AccountSelectionPresenter
import watch.toob.common.app.presenters.dialogs.BootDialogPresenter
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter
import watch.toob.common.app.views.BrowseView
import watch.toob.common.app.views.ChannelUploadsView
import watch.toob.common.app.views.ChannelView
import watch.toob.common.app.views.PlaybackView
import watch.toob.common.app.views.SearchView
import watch.toob.common.app.views.ViewManager
import watch.toob.common.misc.DeviceKind
import watch.toob.common.misc.StartupTasks
import watch.toob.common.prefs.AccountsData
import watch.toob.common.prefs.GeneralData
import watch.toob.common.prefs.PlayerData
import watch.toob.common.remote.Remote
import watch.toob.common.utils.SimpleEditDialog
import watch.toob.common.utils.Utils
import watch.toob.tv.R
import watch.toob.tv.redesign.channel.ChannelController
import watch.toob.tv.redesign.data.VideoCard
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.youtube.AppSettingsRepository
import watch.toob.tv.redesign.youtube.BackendInit
import watch.toob.tv.redesign.youtube.PlaybackTweaks
import watch.toob.tv.redesign.youtube.VideoPlaybackLauncher
import watch.toob.tv.redesign.youtube.YouTubeAccountRepository
import watch.toob.tv.redesign.youtube.YouTubeFeedRepository
import watch.toob.tv.ui.playback.PlaybackActivity
import watch.toob.tv.ui.playback.PlaybackFragment
import watch.toob.common.R as CR

class PhoneActivity : PlaybackActivity(), ViewManager.ViewHost {
    private val scope = CoroutineScope(SupervisorJob() + AndroidUiDispatcher.Main)
    private val ui = PhoneUi(scope)
    private val account = YouTubeAccountRepository()
    private var knownAccount: Pair<Boolean, String?>? = null
    private var unlocked by mutableStateOf(false)
    private var blocked by mutableStateOf<String?>(null)
    private val remoteListener = Runnable { blocked = Remote.blockedMessage() }
    private var inFront = false
    private lateinit var container: FrameLayout

    override fun isTouchUi(): Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        PlaybackTweaks.applyFromIntent(this, intent)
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
        Remote.countSession(this)

        val repository = YouTubeFeedRepository(this)
        val launcher = VideoPlaybackLauncher(this, repository)
        val services = AppServices(
            sections = repository,
            search = repository,
            settings = AppSettingsRepository(this),
            details = repository,
            account = account,
            onPlay = launcher::play,
            childMode = { GeneralData.instance(this).isChildModeEnabled },
        )
        fun menu(card: VideoCard) {
            val item = repository.mediaItem(card.key)
            VideoMenuPresenter.instance(this).showMenu(if (item != null) Video.from(item) else Video.from(card.videoId))
        }
        container = FrameLayout(this).apply { id = R.id.phone_player }
        val callbacks = PhoneCallbacks(
            actions = CardActions(launcher::play, ::menu),
            close = ::closePlayer,
            closeChannel = ::closeChannel,
            closeUploads = ::closeUploads,
            full = ::setFullscreen,
            share = ::share,
            voice = ::listen,
            levels = ScreenLevels(::brightness, ::changeBrightness, ::volume, ::changeVolume),
        )
        syncAccount()
        unlocked = nextLock() == null

        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceIn(.9f, 1.15f))) {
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
        if (unlocked) onUnlocked() else window.decorView.post { askNextPassword() }
        getViewManager().takePendingHostView()?.let { view -> window.decorView.post { showView(view) } }
        applyOrientation()
    }

    override fun applyFullscreenModeIfNeeded() {
        showBars(!ui.fullscreen)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        inFront = true
        Remote.refresh(this)
        ui.childMode = GeneralData.instance(this).isChildModeEnabled
        syncAccount()
    }

    override fun onPause() {
        super.onPause()
        inFront = false
    }

    override fun onDestroy() {
        getViewManager().removeViewHost(this)
        Remote.removeListener(remoteListener)
        ui.channel?.release()
        ui.uploads?.finish()
        scope.cancel()
        if (isFinishing) {
            masterAccepted = false
            AccountsData.instance(this).setPasswordAccepted(false)
        }
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (DeviceKind.isTablet(this) || ui.player == null || !ui.expanded) return
        val landscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (landscape != ui.fullscreen) {
            ui.fullscreen = landscape
            showBars(!landscape)
        }
    }

    override fun onUserLeaveHint() {
        val fragment = findPlaybackFragment()
        val small = Build.VERSION.SDK_INT >= 26 && fragment != null && ui.expanded && ui.player?.state?.playing == true
        if (!small || playerData.backgroundMode != PlayerData.BACKGROUND_MODE_DEFAULT || viewManager.isNewViewPending) {
            super.onUserLeaveHint()
            return
        }
        fragment?.blockEngine(true)
        val aspect = (ui.player?.state?.aspect ?: 1.78f).coerceIn(.45f, 2.3f)
        val entered = runCatching {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational((aspect * 1000).toInt(), 1000)).build())
        }.getOrDefault(false)
        if (!entered) fragment?.blockEngine(false)
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        ui.pip = isInPictureInPictureMode
        if (isInPictureInPictureMode) return
        val fragment = findPlaybackFragment() ?: return
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            ui.player?.pause()
            fragment.blockEngine(false)
            fragment.maybeReleasePlayer()
        }
    }

    override fun showView(viewClass: Class<*>): Boolean {
        if (isFinishing || isDestroyed) return false
        when (viewClass) {
            PlaybackView::class.java -> openPlayer()
            ChannelView::class.java -> openChannel()
            ChannelUploadsView::class.java -> openUploads()
            SearchView::class.java -> {
                collapse()
                ui.tab = SEARCH_TAB
            }
            BrowseView::class.java -> collapse()
            else -> return false
        }
        return true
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
            closePlayer()
            return
        }
        moveTaskToBack(true)
    }

    override fun finishReally() = finish()

    private fun openPlayer() {
        if (ui.player == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.phone_player, PlaybackFragment(), getString(R.string.playback_tag))
                .commitNowAllowingStateLoss()
            ui.player = findPlaybackFragment()?.toobUi
        }
        ui.expand()
        applyOrientation()
    }

    private fun closePlayer() {
        if (ui.player == null) return
        if (ui.fullscreen) setFullscreen(false)
        ui.player?.pause()
        ui.dismiss {
            val fragment = findPlaybackFragment()
            ui.player = null
            if (fragment != null && !isDestroyed) {
                fragment.onFinish()
                supportFragmentManager.beginTransaction().remove(fragment).commitNowAllowingStateLoss()
                findPlaybackFragment()
            }
            applyOrientation()
        }
    }

    private fun collapse() {
        if (ui.fullscreen) setFullscreen(false)
        if (ui.player != null) ui.minimize()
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

    private fun setFullscreen(on: Boolean) {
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
        val follow = ui.expanded && Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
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

    private fun syncAccount() {
        val now = account.isSignedIn() to account.accountKey()
        if (now == knownAccount) return
        if (knownAccount != null) ui.reload++
        knownAccount = now
        ui.signedIn = now.first
    }

    private fun nextLock(): Lock? {
        val master = GeneralData.instance(this).masterPassword
        if (master != null && !masterAccepted) return Lock(CR.string.enter_master_password, master) { masterAccepted = true }
        val accounts = AccountsData.instance(this)
        val password = accounts.accountPassword
        if (password != null && !accounts.isPasswordAccepted) return Lock(CR.string.enter_account_password, password) { accounts.setPasswordAccepted(true) }
        return null
    }

    private fun askNextPassword() {
        if (isFinishing || isDestroyed) return
        val lock = nextLock()
        if (lock == null) {
            unlocked = true
            onUnlocked()
            return
        }
        var accepted = false
        SimpleEditDialog.showPassword(
            this, getString(lock.title), null,
            { typed ->
                accepted = Utils.passwordMatch(lock.password, typed)
                if (accepted) lock.accept()
                accepted
            },
            { if (accepted) askNextPassword() else moveTaskToBack(true) },
        )
    }

    private fun onUnlocked() {
        StartupTasks.run(this)
        AccountSelectionPresenter.instance(this).show()
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed) BootDialogPresenter.instance(this).start()
        }, UPDATE_CHECK_DELAY_MS)
    }

    private class Lock(val title: Int, val password: String, val accept: () -> Unit)

    private companion object {
        const val SEARCH_TAB = 2
        const val VOICE_REQUEST = 4711
        const val UPDATE_CHECK_DELAY_MS = 8_000L
        var masterAccepted = false
    }
}
