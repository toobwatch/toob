package watch.toob.tv.redesign

import android.app.Activity
import watch.toob.common.app.presenters.dialogs.AccountSelectionPresenter
import watch.toob.common.misc.MasterLock
import watch.toob.common.misc.MediaServiceManager
import watch.toob.common.prefs.AccountsData
import watch.toob.common.prefs.GeneralData
import watch.toob.common.utils.SimpleEditDialog
import watch.toob.common.utils.Utils
import watch.toob.mediaserviceinterfaces.oauth.Account
import watch.toob.common.R as CR

internal class AppLock(
    private val activity: Activity,
    private val onChange: (open: Boolean) -> Unit,
    private val onRefused: () -> Unit,
) {
    var open = false
        private set
    private var resumed = false
    private var asking = false
    private var openedBefore = false
    private var openAccount: Account? = null
    private var openMaster: String? = null
    private val accountListener = MediaServiceManager.AccountChangeListener { check() }

    fun start(): Boolean {
        MediaServiceManager.instance().addAccountListener(accountListener)
        if (nextLock() == null) remember()
        return open
    }

    fun resume() {
        resumed = true
        check()
    }

    fun pause() {
        resumed = false
    }

    fun stop(isEnd: Boolean = activity.isFinishing) {
        MediaServiceManager.instance().removeAccountListener(accountListener)
        if (!isEnd) return
        MasterLock.close()
        AccountsData.instance(activity).setPasswordAccepted(false)
    }

    private fun check() {
        if (asking || activity.isFinishing || activity.isDestroyed) return
        if (open && GeneralData.instance(activity).masterPassword != openMaster) MasterLock.accept()
        val lock = nextLock()
        if (lock == null) {
            val changed = !open
            remember()
            if (changed) onChange(true)
            return
        }
        if (open) {
            open = false
            onChange(false)
        }
        if (resumed) activity.window.decorView.post(::ask)
    }

    private fun remember() {
        open = true
        MasterLock.keepVisit()
        openedBefore = true
        openAccount = MediaServiceManager.instance().selectedAccount
        openMaster = GeneralData.instance(activity).masterPassword
    }

    private fun ask() {
        if (asking || !resumed || activity.isFinishing || activity.isDestroyed) return
        val lock = nextLock() ?: return check()
        asking = true
        var accepted = false
        SimpleEditDialog.showPassword(
            activity,
            activity.getString(lock.title),
            null,
            { typed ->
                accepted = Utils.passwordMatch(lock.password, typed)
                if (accepted) lock.accept()
                accepted
            },
            {
                asking = false
                if (accepted) check() else refuse()
            },
        )
    }

    private fun refuse() {
        if (activity.isFinishing || activity.isDestroyed) return
        val switched = openedBefore && MediaServiceManager.instance().selectedAccount != openAccount
        if (!switched) {
            onRefused()
            return
        }
        AccountSelectionPresenter.instance(activity).selectAccount(openAccount)
        check()
    }

    private fun nextLock(): Lock? {
        val master = GeneralData.instance(activity).masterPassword
        if (master != null && !MasterLock.isAccepted()) return Lock(CR.string.enter_master_password, master) { MasterLock.accept() }
        val accounts = AccountsData.instance(activity)
        val password = accounts.accountPassword
        if (password != null && !accounts.isPasswordAccepted) return Lock(CR.string.enter_account_password, password) { accounts.setPasswordAccepted(true) }
        return null
    }

    private class Lock(val title: Int, val password: String, val accept: () -> Unit)
}
