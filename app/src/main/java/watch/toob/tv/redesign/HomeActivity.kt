package watch.toob.tv.redesign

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import watch.toob.common.app.presenters.dialogs.AccountSelectionPresenter
import watch.toob.common.app.presenters.dialogs.BootDialogPresenter
import watch.toob.common.misc.DeviceKind
import watch.toob.common.misc.MotherActivity
import watch.toob.common.misc.StartupTasks
import watch.toob.common.prefs.AccountsData
import watch.toob.common.prefs.GeneralData
import watch.toob.common.prefs.MainUIData
import watch.toob.youtubeapi.service.internal.MediaServiceData
import watch.toob.common.remote.Remote
import watch.toob.common.utils.SimpleEditDialog
import watch.toob.common.utils.Utils
import watch.toob.tv.redesign.phone.PhoneActivity
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.AppServices
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.BlockedScreen
import watch.toob.tv.redesign.ui.HomeScreen
import watch.toob.tv.redesign.ui.IntroOverlay
import watch.toob.tv.redesign.ui.IntroState
import watch.toob.tv.redesign.ui.LocalIntro
import watch.toob.tv.redesign.ui.introContent
import watch.toob.tv.redesign.ui.narrowMargins
import watch.toob.tv.redesign.youtube.AppSettingsRepository
import watch.toob.tv.redesign.youtube.BackendInit
import watch.toob.tv.redesign.youtube.PlaybackTweaks
import watch.toob.tv.redesign.youtube.VideoPlaybackLauncher
import watch.toob.tv.redesign.youtube.YouTubeAccountRepository
import watch.toob.tv.redesign.youtube.YouTubeFeedRepository
import watch.toob.common.R as CR

class HomeActivity : MotherActivity() {
    private var unlocked by mutableStateOf(false)
    private var blocked by mutableStateOf<String?>(null)
    private var intro = IntroState(false)
    private val remoteListener = Runnable { blocked = Remote.blockedMessage() }

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DeviceKind.isTouch(this)) {
            startActivity(Intent(this, PhoneActivity::class.java))
            super.finishReally()
            return
        }
        PlaybackTweaks.applyFromIntent(this, intent)
        BackendInit.ensure(this)
        window.setBackgroundDrawable(null)

        val repository = YouTubeFeedRepository(this)
        val services = AppServices(
            sections = repository,
            search = repository,
            settings = AppSettingsRepository(this),
            details = repository,
            meta = repository,
            account = YouTubeAccountRepository(),
            onPlay = VideoPlaybackLauncher(this, repository)::play,
            childMode = { GeneralData.instance(this).isChildModeEnabled },
            largeHome = { MainUIData.instance(this).homeLayout == MainUIData.HOME_LAYOUT_LARGE },
            showShorts = { !MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_SHORTS_HOME) },
        )
        narrowMargins = services.largeHome()
        intro = IntroState(savedInstanceState == null && fromLauncher())
        unlocked = nextLock() == null
        Remote.init(this)
        blocked = Remote.blockedMessage()
        Remote.addListener(remoteListener)
        if (savedInstanceState == null) Remote.countSession(this)

        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = Density(density = constraints.maxWidth / 960f, fontScale = 1f)
                CompositionLocalProvider(LocalDensity provides density, LocalIntro provides intro) {
                    AppTheme {
                        val stop = blocked
                        if (stop != null) BlockedScreen(stop, onUpdate = { BootDialogPresenter.instance(this@HomeActivity).checkNow() }, onExit = ::finish)
                        else if (unlocked) {
                            Box(Modifier.fillMaxSize().background(Color.Black)) {
                                Box(Modifier.fillMaxSize().introContent(intro)) { HomeScreen(services = services) }
                                if (!intro.done) IntroOverlay(intro)
                            }
                        }
                        else Box(Modifier.fillMaxSize().background(AppColors.Background))
                    }
                }
            }
        }

        if (unlocked) onUnlocked(savedInstanceState == null)
        else window.decorView.post { askNextPassword(savedInstanceState == null) }
    }

    override fun onResume() {
        super.onResume()
        Remote.refresh(this)
    }

    override fun onDestroy() {
        Remote.removeListener(remoteListener)
        if (isFinishing) {
            masterAccepted = false
            AccountsData.instance(this).setPasswordAccepted(false)
        }
        super.onDestroy()
    }

    private fun nextLock(): Lock? {
        val master = GeneralData.instance(this).masterPassword
        if (master != null && !masterAccepted) return Lock(CR.string.enter_master_password, master) { masterAccepted = true }
        val accounts = AccountsData.instance(this)
        val account = accounts.accountPassword
        if (account != null && !accounts.isPasswordAccepted) return Lock(CR.string.enter_account_password, account) { accounts.setPasswordAccepted(true) }
        return null
    }

    private fun askNextPassword(firstStart: Boolean) {
        if (isFinishing || isDestroyed) return
        val lock = nextLock()
        if (lock == null) {
            unlocked = true
            onUnlocked(firstStart)
            return
        }
        var accepted = false
        SimpleEditDialog.showPassword(
            this,
            getString(lock.title),
            null,
            { typed ->
                accepted = Utils.passwordMatch(lock.password, typed)
                if (accepted) lock.accept()
                accepted
            },
            { if (accepted) askNextPassword(firstStart) else finish() },
        )
    }

    private fun onUnlocked(firstStart: Boolean) {
        StartupTasks.run(this)
        if (!firstStart) return
        AccountSelectionPresenter.instance(this).show()
        window.decorView.postDelayed(::checkForUpdate, UPDATE_CHECK_DELAY_MS)
    }

    private fun checkForUpdate() {
        if (isFinishing || isDestroyed) return
        if (intro.active) window.decorView.postDelayed(::checkForUpdate, UPDATE_RETRY_DELAY_MS)
        else BootDialogPresenter.instance(this).start()
    }

    private fun fromLauncher(): Boolean {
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

    private class Lock(val title: Int, val password: String, val accept: () -> Unit)

    private companion object {
        const val UPDATE_CHECK_DELAY_MS = 8_000L
        const val UPDATE_RETRY_DELAY_MS = 3_000L
        var masterAccepted = false
    }
}
