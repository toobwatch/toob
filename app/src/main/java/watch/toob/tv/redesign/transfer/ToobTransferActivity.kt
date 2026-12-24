package watch.toob.tv.redesign.transfer

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowCompat
import watch.toob.common.app.views.BrowseView
import watch.toob.common.app.views.TransferView
import watch.toob.common.misc.ChildMode
import watch.toob.common.misc.DeviceKind
import watch.toob.common.misc.MotherActivity
import watch.toob.common.prefs.GeneralData
import watch.toob.common.transfer.TransferGate
import watch.toob.common.transfer.TransferLink
import watch.toob.common.utils.SimpleEditDialog
import watch.toob.common.utils.Utils
import watch.toob.sharedutils.helpers.MessageHelpers
import watch.toob.tv.redesign.AppLock
import watch.toob.tv.redesign.phone.Ink
import watch.toob.tv.redesign.ui.AppColors
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.HomeWish
import watch.toob.tv.redesign.ui.NoticeOverlay
import watch.toob.tv.redesign.ui.screenDensity
import watch.toob.tv.redesign.youtube.BackendInit
import watch.toob.tv.redesign.youtube.YouTubeAccountRepository
import watch.toob.common.R as CR

class ToobTransferActivity : MotherActivity(), TransferView {
    private lateinit var session: TransferSession
    private val flow get() = session.flow
    private lateinit var lock: AppLock
    private var isOpen by mutableStateOf(false)
    private var isUnlocked = false
    private var isAsking = false
    private var isFinished = false
    private var signedIn by mutableStateOf(false)
    private var pendingLink: TransferLink? = null
    private var isLinkBroken = false

    override fun initTheme() {
        if (DeviceKind.isTouch(this)) return
        setTheme(android.R.style.Theme_Material_NoActionBar_Fullscreen)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        BackendInit.ensure(this)
        window.setBackgroundDrawable(null)
        screensaverManager.setBlocked(true)
        session = TransferSession.open(this, isKept = TransferSession.takeReturn() || savedInstanceState != null)
        takeGate()
        lock = AppLock(this, ::onLockChanged, ::finish)
        isUnlocked = lock.start()
        if (DeviceKind.isTouch(this)) {
            holdUpright()
            showPhone()
        } else showTv()
        if (savedInstanceState == null && !flow.isBusy) takeLink(intent)
        setIntent(Intent())
    }

    private fun takeGate() {
        if (!TransferGate.take()) return
        session.isAllowed = true
        session.isLeftBusy = false
    }

    @SuppressLint("SourceLockedOrientationActivity")
    private fun holdUpright() {
        if (!DeviceKind.isTouch(this) || DeviceKind.isTablet(this)) return
        val isShared = Build.VERSION.SDK_INT >= 24 && isInMultiWindowMode
        val wanted = if (isShared) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (requestedOrientation != wanted) requestedOrientation = wanted
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        holdUpright()
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        holdUpright()
    }

    private fun showTv() = setContent {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalDensity provides screenDensity(constraints.maxWidth)) {
                AppTheme {
                    Box(Modifier.fillMaxSize().background(AppColors.Background)) {
                        if (isOpen) TransferTv(flow, signedIn)
                        NoticeOverlay()
                    }
                }
            }
        }
    }

    private fun showPhone() {
        window.setBackgroundDrawable(ColorDrawable(Ink.toArgb()))
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent {
            AppTheme { if (isOpen) TransferPhone(flow, signedIn) else Box(Modifier.fillMaxSize().background(Ink)) }
        }
    }

    override fun applyFullscreenModeIfNeeded() {
        if (!DeviceKind.isTouch(this)) super.applyFullscreenModeIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(Intent())
        val isReturn = TransferSession.takeReturn()
        takeGate()
        if (isReturn || flow.isBusy) return
        if (!takeLink(intent)) flow.reset()
        else if (isOpen) openLink()
    }

    override fun onStart() {
        super.onStart()
        if (!isOwner) return
        session.onShown()
        flow.wake()
        if (session.isLeftBusy) forgetPermission()
        if (isOpen) flow.resume()
    }

    override fun onResume() {
        super.onResume()
        if (isFinished || !isOwner) return
        getViewManager().addTop(this)
        signedIn = YouTubeAccountRepository().isSignedIn()
        lock.resume()
        open()
    }

    override fun onPause() {
        lock.pause()
        super.onPause()
    }

    override fun onStop() {
        if (isOwner) {
            flow.pause()
            session.onHidden()
            forgetPermission()
        }
        super.onStop()
    }

    private val isOwner get() = session.isOwnedBy(this)

    private fun forgetPermission() {
        session.isLeftBusy = flow.isBusy
        if (session.isLeftBusy || isChangingConfigurations) return
        session.isAllowed = false
        if (ChildMode.isEnabled(this) || GeneralData.instance(this).settingsPassword != null) isOpen = false
    }

    override fun onDestroy() {
        lock.stop(isEnd = false)
        if (isOwner) {
            if (isFinished) session.end() else session.release(isSwipedAway = isFinishing && DeviceKind.isTouch(this))
        }
        super.onDestroy()
    }

    override fun finish() = finishReally()

    override fun finishReally() {
        if (isFinished) return
        close()
        getViewManager().startParentView(this)
        super.finishReally()
    }

    private fun close() {
        isFinished = true
        if (isOwner) session.end()
    }

    internal fun leave(exit: TransferExit) {
        if (exit == TransferExit.HOME && !isFinished) {
            close()
            HomeWish.make()
            getViewManager().startView(BrowseView::class.java)
            super.finishReally()
        } else if (exit == TransferExit.QUIET && !isFinished) {
            close()
            getViewManager().removeTop(this)
            super.finishReally()
        } else finish()
    }

    private fun onLockChanged(open: Boolean) {
        isUnlocked = open
        if (!isOwner) return
        if (open) return open()
        isOpen = false
        if (!flow.isBusy) flow.reset()
    }

    private fun open() {
        if (!isUnlocked || isOpen || isFinishing || isAsking) return
        if (session.isAllowed) return show()
        if (ChildMode.isEnabled(this)) {
            MessageHelpers.showLongMessage(this, CR.string.toob_child_mode_blocked)
            return finish()
        }
        val password = GeneralData.instance(this).settingsPassword ?: return show()
        isAsking = true
        SimpleEditDialog.showPassword(this, getString(CR.string.enter_settings_password), null, { typed ->
            Utils.passwordMatch(password, typed).also { if (it) session.isAllowed = true }
        }, {
            isAsking = false
            if (session.isAllowed) show() else finish()
        })
    }

    private fun show() {
        isOpen = true
        flow.resume()
        openLink()
    }

    private fun openLink() {
        val link = pendingLink
        pendingLink = null
        if (link != null) flow.ask(link) else if (isLinkBroken) flow.enter(wrong = true)
        isLinkBroken = false
    }

    private fun takeLink(intent: Intent?): Boolean {
        val data = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return false
        if (data.host != TransferLink.HOST) return false
        pendingLink = TransferLink.parse(data.toString())
        isLinkBroken = pendingLink == null
        return true
    }
}
