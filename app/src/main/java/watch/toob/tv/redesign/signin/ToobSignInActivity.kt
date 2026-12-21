package watch.toob.tv.redesign.signin

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import watch.toob.common.app.presenters.SignInPresenter
import watch.toob.common.app.views.SignInView
import watch.toob.common.misc.MotherActivity
import watch.toob.tv.redesign.data.AccountRepository
import watch.toob.tv.redesign.data.SignInState
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.SignInScreen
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
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = Density(density = constraints.maxWidth / 960f, fontScale = 1f)
                CompositionLocalProvider(LocalDensity provides density) {
                    AppTheme {
                        SignInScreen(account = account, onSuccess = ::finish, onSkip = ::finish)
                    }
                }
            }
        }
        presenter.onViewInitialized()
    }

    override fun onResume() {
        super.onResume()
        getViewManager().addTop(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        ui.removeCallbacksAndMessages(null)
        presenter.onViewDestroyed()
    }

    override fun finish() {
        finishReally()
    }

    override fun finishReally() {
        if (finished) return
        finished = true
        getViewManager().startParentView(this)
        super.finishReally()
    }

    override fun showCode(userCode: String?, signInUrl: String?) = showCode(userCode, signInUrl, null)

    override fun showCode(userCode: String?, signInUrl: String?, fullSignInUrl: String?) {
        if (userCode.isNullOrBlank()) return
        val next = if (signInUrl.isNullOrBlank()) SignInState.Failed(userCode)
        else SignInState.Code(userCode, signInUrl.removePrefix("https://").removePrefix("http://").trimEnd('/'))
        state.value = next
    }

    override fun close() {
        if (Looper.myLooper() == Looper.getMainLooper()) finish() else ui.post { finish() }
    }
}
