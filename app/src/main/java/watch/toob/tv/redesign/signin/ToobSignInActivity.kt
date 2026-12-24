package watch.toob.tv.redesign.signin

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import watch.toob.common.app.presenters.SignInPresenter
import watch.toob.common.app.views.SignInView
import watch.toob.common.misc.DeviceKind
import watch.toob.common.misc.MotherActivity
import watch.toob.tv.R
import watch.toob.tv.redesign.data.AccountRepository
import watch.toob.tv.redesign.data.SignInState
import watch.toob.tv.redesign.phone.Glyph
import watch.toob.tv.redesign.phone.Ink
import watch.toob.tv.redesign.phone.PageMetrics
import watch.toob.tv.redesign.phone.PhoneIcons
import watch.toob.tv.redesign.phone.SignInPage
import watch.toob.tv.redesign.phone.press
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.NoticeOverlay
import watch.toob.tv.redesign.ui.SignInScreen
import watch.toob.tv.redesign.ui.screenDensity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class ToobSignInActivity : MotherActivity(), SignInView {
    private lateinit var presenter: SignInPresenter
    private val state = MutableStateFlow<SignInState>(SignInState.Loading)
    private val ui = Handler(Looper.getMainLooper())
    private var finished = false

    private val account = object : AccountRepository {
        private var requests = 0

        override fun isSignedIn(): Boolean = false

        override fun signIn(): Flow<SignInState> {
            if (requests++ > 0) {
                state.value = SignInState.Loading
                presenter.onViewInitialized()
            }
            return state
        }
    }

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(null)
        presenter = SignInPresenter.instance(this)
        presenter.setView(this)
        if (DeviceKind.isTouch(this)) showPhone() else showTv()
        presenter.onViewInitialized()
    }

    private fun showTv() {
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = screenDensity(constraints.maxWidth)
                CompositionLocalProvider(LocalDensity provides density) {
                    AppTheme {
                        Box(Modifier.fillMaxSize()) {
                            SignInScreen(account = account, onSuccess = ::finish, onSkip = ::finish)
                            NoticeOverlay()
                        }
                    }
                }
            }
        }
    }

    private fun showPhone() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceIn(.9f, 1.5f))) {
                AppTheme {
                    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
                        val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
                        val top = bars.calculateTopPadding()
                        SignInPage(account, PageMetrics(maxWidth, maxHeight, top + 44.dp, bars.calculateBottomPadding(), maxWidth >= 840.dp), ::finish)
                        Box(Modifier.padding(start = 4.dp, top = top + 4.dp).press(.86f, onClick = ::finish).size(44.dp), contentAlignment = Alignment.Center) {
                            Glyph(PhoneIcons.left, 24.dp, label = stringResource(R.string.toob_back))
                        }
                    }
                }
            }
        }
    }

    override fun applyFullscreenModeIfNeeded() {
        if (!DeviceKind.isTouch(this)) super.applyFullscreenModeIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (finished) return
        state.value = SignInState.Loading
        presenter.onViewInitialized()
    }

    override fun onResume() {
        super.onResume()
        getViewManager().addTop(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        ui.removeCallbacksAndMessages(null)
        val shown = presenter.view
        if (shown == null || shown === this) presenter.onViewDestroyed()
    }

    override fun finish() {
        finishReally()
    }

    override fun finishReally() {
        if (finished) return
        finished = true
        if (getViewManager().topView == SignInView::class.java) getViewManager().startParentView(this)
        super.finishReally()
    }

    override fun showCode(userCode: String?, signInUrl: String?) = showCode(userCode, signInUrl, null)

    override fun showCode(userCode: String?, signInUrl: String?, fullSignInUrl: String?) {
        if (userCode.isNullOrBlank() || signInUrl.isNullOrBlank()) {
            Log.w("SignIn", "Sign-in failed: $userCode")
            state.value = SignInState.Failed("")
            return
        }
        state.value = SignInState.Code(userCode, signInUrl.removePrefix("https://").removePrefix("http://").trimEnd('/'), fullSignInUrl?.takeIf(String::isNotBlank))
    }

    override fun close() {
        if (Looper.myLooper() == Looper.getMainLooper()) finish() else ui.post { finish() }
    }
}
