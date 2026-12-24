package watch.toob.common.prefs;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.TextUtils;

import watch.toob.mediaserviceinterfaces.oauth.Account;
import watch.toob.sharedutils.misc.WeakHashSet;
import watch.toob.sharedutils.prefs.SharedPreferencesBase;
import watch.toob.common.app.presenters.service.SidebarService;
import watch.toob.common.misc.MediaServiceManager;
import watch.toob.common.misc.MediaServiceManager.AccountChangeListener;

public class AppPrefs extends SharedPreferencesBase implements AccountChangeListener {
    private static final String TAG = AppPrefs.class.getSimpleName();
    private static final String PREFS_DIR = "app_prefs";
    @SuppressLint("StaticFieldLeak")
    private static AppPrefs sInstance;
    private static final String ANONYMOUS_PROFILE_NAME = "anonymous";
    private static final String MULTI_PROFILES = "multi_profiles";
    private static final String STATE_UPDATER_DATA = "state_updater_data";
    private static final String CHANNEL_GROUP_DATA = "channel_group_data";
    private static final String SIDEBAR_DATA = "sidebar_data";
    private static final String WEB_PROXY_URI = "web_proxy_uri";
    private static final String WEB_PROXY_ENABLED = "web_proxy_enabled";
    private static final String LAST_PROFILE_NAME = "last_profile_name";
    private final SecretPrefs mSecretPrefs;
    private String mBootResolution;
    private final WeakHashSet<ProfileChangeListener> mListeners = new WeakHashSet<>();

    private static class SecretPrefs extends SharedPreferencesBase {
        private static final String PREFS_DIR = "secret_prefs";

        private SecretPrefs(Context context) {
            super(context);
        }

        @Override
        protected String getPrefsDir() {
            return PREFS_DIR;
        }
    }

    public interface ProfileChangeListener {
        void onProfileChanged();
    }

    private AppPrefs(Context context) {
        super(context);

        mSecretPrefs = new SecretPrefs(context);

        initProfiles();
    }

    private void initProfiles() {
        MediaServiceManager.instance().addAccountListener(this);
    }

    @Override
    public void onAccountChanged(Account account) {
        selectProfile(account);
        onProfileChanged();
    }

    public static AppPrefs instance(Context context) {
        if (sInstance == null) {
            sInstance = new AppPrefs(context);
        }

        return sInstance;
    }

    public boolean isMultiProfilesEnabled() {
        return getBoolean(MULTI_PROFILES, false);
    }

    public void enableMultiProfiles(boolean enabled) {
        if (isMultiProfilesEnabled() == enabled) {
            return;
        }

        putBoolean(MULTI_PROFILES, enabled);
        onProfileChanged();
    }

    public String getBootResolution() {
        return mBootResolution;
    }

    public void setBootResolution(String resolution) {
        mBootResolution = resolution;
    }

    public String getStateUpdaterData() {
        return getOwnData(STATE_UPDATER_DATA);
    }

    public void setStateUpdaterData(String data) {
        setData(getOwnKey(STATE_UPDATER_DATA), data);
    }

    public String getChannelGroupData() {
        return getData(getProfileKey(CHANNEL_GROUP_DATA,  true));
    }

    public void setChannelGroupData(String data) {
        setData(getProfileKey(CHANNEL_GROUP_DATA,  true), data);
    }

    public String getSidebarData() {
        return getOwnData(SIDEBAR_DATA);
    }

    public void setSidebarData(String data) {
        setData(getOwnKey(SIDEBAR_DATA), data);
    }

    public String getProfileData(String key) {

        return getData(getProfileKey(key, isMultiProfilesEnabled()));
    }

    public void setProfileData(String key, String data) {
        setData(getProfileKey(key, isMultiProfilesEnabled()), data);
    }

    public String getProfileSecret(String key) {
        return mSecretPrefs.getData(getProfileKey(key, isMultiProfilesEnabled()));
    }

    public void setProfileSecret(String key, String data) {
        mSecretPrefs.setData(getProfileKey(key, isMultiProfilesEnabled()), data);
    }

    public String getWebProxyUri() {
        return getString(WEB_PROXY_URI, "");
    }

    public void setWebProxyUri(String uri) {
        putString(WEB_PROXY_URI, uri);
    }

    public boolean isWebProxyEnabled() {
        return getBoolean(WEB_PROXY_ENABLED, false);
    }

    public void setWebProxyEnabled(boolean enabled) {
        putBoolean(WEB_PROXY_ENABLED, enabled);
    }

    private String getProfileName() {
        return getString(LAST_PROFILE_NAME, null);
    }

    private void setProfileName(String profileName) {
        putString(LAST_PROFILE_NAME, profileName);
    }

    private void selectProfile(Account account) {
        String profileName = account != null && account.getName() != null ? account.getName().replace(" ", "_") : ANONYMOUS_PROFILE_NAME;

        setProfileName(profileName);
    }

    private void onProfileChanged() {
        mListeners.forEach(ProfileChangeListener::onProfileChanged);
    }

    public void addListener(ProfileChangeListener listener) {
        if (!mListeners.contains(listener)) {
            if (listener instanceof GeneralData) {
                mListeners.add(0, listener);
            } else if (listener instanceof SidebarService) {
                mListeners.add(mListeners.isEmpty() ? 0 : 1, listener);
            } else {
                mListeners.add(listener);
            }
        }
    }

    public void removeListener(ProfileChangeListener listener) {
        mListeners.remove(listener);
    }

    private String getProfileKey(String key, boolean isMultiProfilesEnabled) {
        String profileName = getProfileName();
        if (!TextUtils.isEmpty(profileName) && isMultiProfilesEnabled) {
            key = profileName + "_" + key;
        }

        return key;
    }
    
    private String getOwnKey(String key) {
        String profileName = getProfileName();

        return (TextUtils.isEmpty(profileName) ? ANONYMOUS_PROFILE_NAME : profileName) + "_" + key;
    }

    private String getOwnData(String key) {
        String data = getData(getOwnKey(key));
        String profileName = getProfileName();

        if (data == null && (TextUtils.isEmpty(profileName) || ANONYMOUS_PROFILE_NAME.equals(profileName))) {
            return getData(key);
        }

        return data;
    }

    @Override
    protected String getPrefsDir() {
        return PREFS_DIR;
    }
}
