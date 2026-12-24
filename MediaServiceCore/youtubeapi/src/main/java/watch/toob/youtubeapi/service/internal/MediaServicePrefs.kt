package watch.toob.youtubeapi.service.internal

import android.annotation.SuppressLint
import watch.toob.mediaserviceinterfaces.SignInService.OnAccountChange
import watch.toob.mediaserviceinterfaces.oauth.Account
import watch.toob.sharedutils.misc.WeakHashSet
import watch.toob.sharedutils.prefs.SharedPreferencesBase
import watch.toob.youtubeapi.app.AppService
import watch.toob.youtubeapi.service.YouTubeSignInService

private const val PREF_NAME = "yt_service_prefs"

@SuppressLint("StaticFieldLeak")
internal object MediaServicePrefs: SharedPreferencesBase(AppService.instance().context, PREF_NAME), OnAccountChange {
    private const val ANONYMOUS_PROFILE_NAME = "anonymous"
    private val mListeners = WeakHashSet<ProfileChangeListener>()
    private lateinit var mProfileName: String

    interface ProfileChangeListener {
        fun onProfileChanging() {}
        fun onProfileChanged()
    }

    init {
        val signInService = YouTubeSignInService.instance()
        setProfileName(signInService.selectedAccount)
        signInService.addOnAccountChange(this)
    }

    override fun onAccountChanged(account: Account?) {
        mListeners.forEach { it.onProfileChanging() }
        setProfileName(account)
        notifyListeners()
    }

    private fun notifyListeners() {
        mListeners.forEach { it.onProfileChanged() }
    }

    private fun setProfileName(account: Account?) {
        mProfileName = account?.name?.replace(" ", "_") ?: ANONYMOUS_PROFILE_NAME
    }

    fun addListener(listener: ProfileChangeListener) {
        mListeners.add(listener)
    }

    fun getProfileData(key: String): String? {
        return getData(getProfileDataKey(key))
    }

    fun setProfileData(key: String, data: String?) {
        setData(getProfileDataKey(key), data)
    }

    val isSignedOutProfile: Boolean get() = mProfileName == ANONYMOUS_PROFILE_NAME

    fun getSignedOutData(key: String): String? = getData("${ANONYMOUS_PROFILE_NAME}_$key")

    fun setSignedOutData(key: String, data: String) = setData("${ANONYMOUS_PROFILE_NAME}_$key", data)

    private fun getProfileDataKey(dataKey: String) = "${mProfileName}_$dataKey"

    override fun getPrefsDir(): String = PREF_NAME
}