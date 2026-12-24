package watch.toob.tv.redesign.connect

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import watch.toob.common.app.presenters.AddDevicePresenter
import watch.toob.common.app.views.AddDeviceView
import watch.toob.common.app.models.local.LocalNotices
import watch.toob.common.misc.MotherActivity
import watch.toob.common.prefs.RemoteControlData
import watch.toob.common.prefs.common.DataChangeBase
import watch.toob.common.utils.AppDialogUtil
import watch.toob.sharedutils.helpers.PermissionHelpers
import watch.toob.tv.R
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.screenDensity
import watch.toob.common.R as CR

class ToobConnectActivity : MotherActivity(), AddDeviceView {
    private lateinit var presenter: AddDevicePresenter
    private lateinit var remote: RemoteControlData
    private var connected by mutableStateOf(false)
    private var code by mutableStateOf<ConnectCode>(ConnectCode.Loading)
    private var isAsked = false
    private var isFinished = false
    private val onChange = DataChangeBase.OnDataChange { runOnUiThread { connected = remote.isConnected } }

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(null)
        ConnectHint.markSeen(this)
        remote = RemoteControlData.instance(this)
        remote.setOnChange(onChange)
        connected = remote.isConnected
        presenter = AddDevicePresenter.instance(this)
        presenter.setView(this)
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalDensity provides screenDensity(constraints.maxWidth)) {
                    AppTheme {
                        ConnectScreen(connected, code, onNewCode = ::renew, onDisconnect = ::disconnect, onDone = ::done, onClose = ::finish)
                    }
                }
            }
        }
        presenter.onViewInitialized()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        connected = remote.isConnected
        if (!isFinished && !connected) renew()
    }

    override fun onResume() {
        super.onResume()
        if (isFinished) return
        getViewManager().addTop(this)
        connected = remote.isConnected
    }

    override fun onDestroy() {
        remote.removeOnChange(onChange)
        super.onDestroy()
        val shown = presenter.view
        if (shown == null || shown === this) presenter.onViewDestroyed()
    }

    override fun finish() = finishReally()

    override fun finishReally() {
        if (isFinished) return
        isFinished = true
        getViewManager().startParentView(this)
        super.finishReally()
    }

    override fun showCode(userCode: String?) {
        val digits = userCode?.filter(Char::isLetterOrDigit).orEmpty()
        code = if (digits.length in CODE_LENGTH) ConnectCode.Ready(digits) else ConnectCode.Failed
    }

    override fun close() = finish()

    private fun renew() {
        code = ConnectCode.Loading
        presenter.onViewInitialized()
    }

    private fun disconnect() {
        code = ConnectCode.Loading
        presenter.disconnect()
        connected = false
        LocalNotices.show(this, R.string.toob_connect_ended, LocalNotices.Kind.REMOVED)
    }

    private fun done() {
        if (isAsked || PermissionHelpers.hasOverlayPermissions(this)) return finish()
        isAsked = true
        AppDialogUtil.showConfirmationDialog(this, getString(CR.string.remote_control_permission), { PermissionHelpers.verifyOverlayPermissions(this) }, ::finish)
    }

    private companion object {
        val CODE_LENGTH = 6..16
    }
}
