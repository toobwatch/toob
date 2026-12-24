package watch.toob.tv.redesign

import watch.toob.common.app.presenters.AddDevicePresenter
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.presenters.dialogs.AccountSelectionPresenter
import watch.toob.common.app.presenters.dialogs.BootDialogPresenter
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter
import watch.toob.common.misc.DeviceKind
import watch.toob.common.misc.MotherActivity
import watch.toob.common.misc.StartupTasks
import watch.toob.common.prefs.BlockedChannelData
import watch.toob.common.prefs.GeneralData
import watch.toob.common.prefs.MainUIData
import watch.toob.youtubeapi.service.internal.MediaServiceData
import watch.toob.common.remote.Remote
import watch.toob.googlecommon.common.locale.LocaleManager
import watch.toob.sharedutils.locale.LocaleUpdater
import watch.toob.tv.redesign.phone.PhoneActivity
import watch.toob.tv.redesign.search.VoiceInput
import watch.toob.tv.redesign.transfer.TransferSession
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.BlockedScreen
import watch.toob.tv.redesign.ui.ContentFilter
import watch.toob.tv.redesign.ui.HomeScreen
import watch.toob.tv.redesign.ui.IntroOverlay
import watch.toob.tv.redesign.ui.IntroState
import watch.toob.tv.redesign.ui.LocalIntro
import watch.toob.tv.redesign.ui.NoticeOverlay
import watch.toob.tv.redesign.ui.introContent
import watch.toob.tv.redesign.ui.screenDensity
import watch.toob.tv.redesign.ui.narrowMargins
import watch.toob.tv.redesign.youtube.AppSettingsRepository
import watch.toob.tv.redesign.youtube.BackendInit
import watch.toob.tv.redesign.youtube.PlaybackTweaks
import watch.toob.tv.redesign.youtube.VideoPlaybackLauncher
import watch.toob.tv.redesign.youtube.YouTubeAccountRepository
import watch.toob.tv.redesign.youtube.YouTubeFeedRepository
import watch.toob.tv.redesign.youtube.applyTitle
import java.util.Locale

class HomeActivity : MotherActivity() {
    private var unlocked by mutableStateOf(false)
    private var lock: AppLock? = null
    private var firstStart = false
    private var started = false
    private var resumed = false
    private var isTransferWanted = false
    private val updateCheck = Runnable(::checkForUpdate)
    private var blocked by mutableStateOf<String?>(null)
    private var blockedChanges by mutableIntStateOf(0)
    private val blockListener = BlockedChannelData.BlockedChannelListener { blockedChanges++ }
    private var intro = IntroState(false)
    private var voice: VoiceInput? = null
    private var shownLocale: Locale? = null
    private val remoteListener = Runnable { blocked = Remote.blockedMessage() }

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DeviceKind.isTouch(this)) {
            if (!fromLauncher(intent) || !TransferSession.reopen(this)) startActivity(Intent(this, PhoneActivity::class.java))
            super.finishReally()
            return
        }
        shownLocale = LocaleUpdater.getSavedLocale(this)
        LocaleManager.unhold()
        PlaybackTweaks.applyFromIntent(this, intent)
        BackendInit.ensure(this)
        window.setBackgroundDrawable(null)

        val repository = YouTubeFeedRepository(this)
        val launcher = VideoPlaybackLauncher(this, repository)
        val services = AppServices(
            sections = repository,
            search = repository,
            settings = AppSettingsRepository(this),
            details = repository,
            meta = repository,
            own = repository,
            voice = VoiceInput(this).also { voice = it },
            account = YouTubeAccountRepository(),
            onPlay = launcher::play,
            onPlayRow = launcher::playShorts,
            childMode = { GeneralData.instance(this).isChildModeEnabled },
            largeHome = { MainUIData.instance(this).homeLayout == MainUIData.HOME_LAYOUT_LARGE },
            showShorts = { !MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_SHORTS_HOME) },
            hideShorts = { MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_SHORTS_ALL) },
            contentFilter = ::contentFilter,
            blockedChanges = { blockedChanges },
            onMenu = { card -> repository.mediaItem(card.key)?.let { VideoMenuPresenter.instance(this).showMenu(Video.from(it).also(::applyTitle)) } },
            hasMenu = { card -> repository.mediaItem(card.key)?.let { VideoMenuPresenter.hasMenu(this, Video.from(it)) } == true },
            onConnect = { AddDevicePresenter.instance(this).start() },
        )
        narrowMargins = services.largeHome()
        intro = IntroState(savedInstanceState == null && fromLauncher(intent))
        firstStart = savedInstanceState == null
        unlocked = AppLock(this, ::onLockChanged, ::finish).also { lock = it }.start()
        Remote.init(this)
        blocked = Remote.blockedMessage()
        Remote.addListener(remoteListener)
        BlockedChannelData.instance(this).addListener(blockListener)
        if (savedInstanceState == null) Remote.countSession(this)

        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = screenDensity(constraints.maxWidth)
                CompositionLocalProvider(LocalDensity provides density, LocalIntro provides intro) {
                    AppTheme {
                        val stop = blocked
                        if (stop != null) BlockedScreen(stop, onUpdate = { BootDialogPresenter.instance(this@HomeActivity).checkNow() }, onExit = ::finish)
                        else if (unlocked) {
                            Box(Modifier.fillMaxSize().background(Color.Black)) {
                                Box(Modifier.fillMaxSize().introContent(intro)) { HomeScreen(services = services) }
                                NoticeOverlay()
                                if (!intro.done) IntroOverlay(intro)
                            }
                        }
                        else Box(Modifier.fillMaxSize().background(AppColors.Background))
                    }
                }
            }
        }

        if (unlocked) onUnlocked()
    }

    override fun onResume() {
        super.onResume()
        getViewManager().onRootShown()
        if (LocaleUpdater.getSavedLocale(this) != shownLocale) {
            shownLocale = LocaleUpdater.getSavedLocale(this)
            window.decorView.post { if (!isFinishing && !isDestroyed) recreate() }
        }
        voice?.refresh()
        Remote.refresh(this)
        resumed = true
        lock?.resume()
        reopenTransfer()
        scheduleUpdateCheck(UPDATE_CHECK_DELAY_MS)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        isTransferWanted = fromLauncher(intent)
        if (resumed) reopenTransfer()
    }

    private fun reopenTransfer() {
        if (!isTransferWanted || !unlocked || blocked != null) return
        isTransferWanted = false
        TransferSession.reopen(this)
    }

    override fun onPause() {
        resumed = false
        lock?.pause()
        window.decorView.removeCallbacks(updateCheck)
        voice?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        voice?.stop()
        Remote.removeListener(remoteListener)
        BlockedChannelData.instance(this).removeListener(blockListener)
        lock?.stop()
        super.onDestroy()
    }

    private fun onLockChanged(open: Boolean) {
        unlocked = open
        if (open) onUnlocked()
    }

    private fun onUnlocked() {
        if (!started) {
            started = true
            StartupTasks.run(this)
            if (firstStart) AccountSelectionPresenter.instance(this).show()
        }
        if (resumed) reopenTransfer()
        scheduleUpdateCheck(UPDATE_CHECK_DELAY_MS)
    }

    private fun scheduleUpdateCheck(delayMs: Long) {
        window.decorView.removeCallbacks(updateCheck)
        if (resumed && unlocked) window.decorView.postDelayed(updateCheck, delayMs)
    }

    private fun checkForUpdate() {
        if (isFinishing || isDestroyed) return
        if (intro.active) scheduleUpdateCheck(UPDATE_RETRY_DELAY_MS)
        else BootDialogPresenter.instance(this).start()
    }

    private fun contentFilter(): ContentFilter {
        val content = MediaServiceData.instance()
        val hidden = (0 until 31).filter { content.isContentHidden(1 shl it) }
        return ContentFilter(hidden, BlockedChannelData.instance(this).channelKeys)
    }

    private fun fromLauncher(intent: Intent?): Boolean {
        val categories = intent?.categories ?: return false
        return Intent.CATEGORY_LEANBACK_LAUNCHER in categories || Intent.CATEGORY_LAUNCHER in categories
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!intro.active) return super.dispatchKeyEvent(event)
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE -> super.dispatchKeyEvent(event)
            KeyEvent.KEYCODE_BACK -> {
                if (event.action == KeyEvent.ACTION_UP) finish()
                true
            }
            else -> true
        }
    }

    private companion object {
        const val UPDATE_CHECK_DELAY_MS = 8_000L
        const val UPDATE_RETRY_DELAY_MS = 3_000L
    }
}
