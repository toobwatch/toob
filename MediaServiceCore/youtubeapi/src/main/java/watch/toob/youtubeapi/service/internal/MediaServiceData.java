package watch.toob.youtubeapi.service.internal;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import watch.toob.sharedutils.helpers.AppInfoHelpers;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.prefs.GlobalPreferences;
import watch.toob.sharedutils.prefs.SharedPreferencesBase;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.youtubeapi.app.PoTokenGate;
import watch.toob.youtubeapi.app.models.cached.AppInfoCached;
import watch.toob.youtubeapi.app.models.cached.ClientDataCached;
import watch.toob.youtubeapi.app.playerdata.PlayerExtractorCache;
import watch.toob.youtubeapi.app.potokencloud.PoTokenResponse;
import watch.toob.youtubeapi.lounge.models.bind.ScreenIdV2;
import watch.toob.youtubeapi.service.YouTubeSignInService;
import watch.toob.youtubeapi.videoinfo.models.TranslationLanguage;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import io.reactivex.disposables.Disposable;

public class MediaServiceData {
    private static final String TAG = MediaServiceData.class.getSimpleName();
    private static final int FORMATS_NONE = 0;
    public static final int FORMATS_ALL = Integer.MAX_VALUE;
    public static final int FORMATS_ADAPTIVE = 1;
    public static final int FORMATS_URL = 1 << 1;
    public static final int FORMATS_EXTENDED_HLS = 1 << 2;
    public static final int CONTENT_NONE = 0;
    public static final int CONTENT_MIXES = 1;
    public static final int CONTENT_WATCHED_HOME = 1 << 1;
    public static final int CONTENT_WATCHED_SUBSCRIPTIONS = 1 << 2;
    public static final int CONTENT_SHORTS_HOME = 1 << 3;
    public static final int CONTENT_SHORTS_SEARCH = 1 << 4;
    public static final int CONTENT_WATCHED_WATCH_LATER = 1 << 5;
    public static final int CONTENT_SHORTS_SUBSCRIPTIONS = 1 << 6;
    public static final int CONTENT_SHORTS_HISTORY = 1 << 7;
    public static final int CONTENT_UPCOMING_CHANNEL = 1 << 8;
    public static final int CONTENT_UPCOMING_HOME = 1 << 9;
    public static final int CONTENT_SHORTS_TRENDING = 1 << 10;
    public static final int CONTENT_UPCOMING_SUBSCRIPTIONS = 1 << 11;
    public static final int CONTENT_STREAMS_SUBSCRIPTIONS = 1 << 12;
    public static final int CONTENT_SHORTS_CHANNEL = 1 << 13;
    public static final int CONTENT_SHORTS_NEWS = 1 << 14;
    public static final int CONTENT_SHORTS_ALL = CONTENT_SHORTS_HOME | CONTENT_SHORTS_SEARCH
            | CONTENT_SHORTS_SUBSCRIPTIONS | CONTENT_SHORTS_HISTORY | CONTENT_SHORTS_TRENDING
            | CONTENT_SHORTS_CHANNEL | CONTENT_SHORTS_NEWS;
    private static final int CONTENT_SHORTS_DEFAULT = CONTENT_SHORTS_SUBSCRIPTIONS | CONTENT_SHORTS_HISTORY | CONTENT_SHORTS_NEWS;
    private static MediaServiceData sInstance;
    private ScreenIdV2 mScreenId;
    private String mDeviceId;
    private String mOldAppVersion;
    private int mClientType;
    private String mVisitorCookie;
    private int mEnabledFormats;
    private int mHiddenContent;
    private Disposable mPersistAction;
    private MediaServiceCache mCachedPrefs;
    private GlobalPreferences mGlobalPrefs;
    private PoTokenResponse mPoToken;
    private AppInfoCached mAppInfo;
    private AppInfoCached mFailedAppInfo;
    private PlayerExtractorCache mPlayerExtractorCache;
    private PlayerExtractorCache mTclPlayerExtractorCache;
    private ClientDataCached mClientData;
    private boolean mIsMoreSubtitlesUnlocked;
    private boolean mIsLegacyUIEnabled;
    private boolean mIsSabrLiveEnabled;
    private String mKeptAuthHeader;
    private String mKeptTvPoToken;
    private String mSubtitleLocale;
    private List<TranslationLanguage> mSubtitleLanguages;
    private int mShortsBeforeHideAll;
    private boolean mIsSubscriptionShortsChosen;

    private static class MediaServiceCache extends SharedPreferencesBase {
        private static final String PREF_NAME = MediaServiceCache.class.getSimpleName();
        private static final String MEDIA_SERVICE_CACHE = "media_service_cache";

        public MediaServiceCache(Context context) {
            super(context, PREF_NAME, true);
        }

        public String getMediaServiceCache() {
            return getString(MEDIA_SERVICE_CACHE, null);
        }

        public void setMediaServiceCache(String cache) {
            putString(MEDIA_SERVICE_CACHE, cache);
        }
    }

    private MediaServiceData() {
        if (Helpers.isJUnitTest()) {
            Log.d(TAG, "JUnit test is running. Skipping data restore...");
            mEnabledFormats = FORMATS_ALL;
            mClientType = -1;
            return;
        }

        mGlobalPrefs = GlobalPreferences.sInstance;
        mCachedPrefs = new MediaServiceCache(mGlobalPrefs.getContext());

        restoreData();
        restoreCachedData();
    }

    @NonNull
    public static MediaServiceData instance() {
        if (sInstance == null) {
            if (GlobalPreferences.sInstance == null && !Helpers.isJUnitTest()) {
                throw new IllegalStateException("Can't init MediaServiceData. GlobalPreferences isn't initialized yet.");
            }
            sInstance = new MediaServiceData();
        }

        return sInstance;
    }

    public ScreenIdV2 getScreenId() {
        return mScreenId;
    }

    public void setScreenId(ScreenIdV2 screenId) {
        mScreenId = screenId;
        persistData();
    }

    public String getDeviceId() {
        if (mDeviceId == null) {
            mDeviceId = UUID.randomUUID().toString();
            persistData();
        }

        return mDeviceId;
    }

    public void setDeviceId(String deviceId) {
        mDeviceId = deviceId;
        persistData();
    }
    
    public int getClientType() {
        return mClientType;
    }

    public void setClientType(int clientType) {
        mClientType = clientType;
        persistData();
    }

    @Nullable
    public PlayerExtractorCache getPlayerExtractorCache() {
        return mPlayerExtractorCache;
    }

    public void setPlayerExtractorCache(PlayerExtractorCache playerCache) {
        mPlayerExtractorCache = playerCache;
        persistData();
    }

    @Nullable
    public PlayerExtractorCache getTclPlayerExtractorCache() {
        return mTclPlayerExtractorCache;
    }

    public void setTclPlayerExtractorCache(PlayerExtractorCache playerCache) {
        mTclPlayerExtractorCache = playerCache;
        persistData();
    }

    public String getVisitorCookie() {
        return mVisitorCookie;
    }

    public void setVisitorCookie(String visitorCookie) {
        mVisitorCookie = visitorCookie;
        persistData();
    }

    public boolean isFormatEnabled(int formats) {
        if (mEnabledFormats == FORMATS_NONE) {
            setFormatEnabled(FORMATS_ADAPTIVE, true);
        }

        return (mEnabledFormats & formats) == formats;
    }

    public void setFormatEnabled(int formats, boolean enable) {
        if (enable) {
            mEnabledFormats |= formats;
        } else {
            mEnabledFormats &= ~formats;
        }

        persistData();

        FormatInfoWrapper.invalidateCache();
    }

    public boolean isContentHidden(int content) {
        if (content == CONTENT_SHORTS_SUBSCRIPTIONS && !mIsSubscriptionShortsChosen && !isContentHidden(CONTENT_SHORTS_ALL)
                && !YouTubeSignInService.instance().isSigned()) {
            return false;
        }

        return (mHiddenContent & content) == content;
    }

    public void setContentHidden(int content, boolean hide) {
        if (content == CONTENT_SHORTS_ALL) {
            if (hide == isContentHidden(CONTENT_SHORTS_ALL)) {
                return;
            }

            if (hide) {
                mShortsBeforeHideAll = mHiddenContent & CONTENT_SHORTS_ALL;
                mHiddenContent |= CONTENT_SHORTS_ALL;
            } else {
                mHiddenContent = mHiddenContent & ~CONTENT_SHORTS_ALL | mShortsBeforeHideAll & CONTENT_SHORTS_ALL;
                mShortsBeforeHideAll = CONTENT_SHORTS_DEFAULT;
            }
        } else {
            if (hide) {
                mHiddenContent |= content;
            } else {
                mHiddenContent &= ~content;
            }

            if (content == CONTENT_SHORTS_SUBSCRIPTIONS) {
                mIsSubscriptionShortsChosen = true;
            }
        }

        persistData();
    }

    public PoTokenResponse getPoToken() {
        return mPoToken;
    }

    public void setPoToken(PoTokenResponse poToken) {
        mPoToken = poToken;

        persistData();
    }

    public AppInfoCached getAppInfo() {
        return mAppInfo;
    }

    public void setAppInfo(AppInfoCached appInfo) {
        if (Helpers.equals(mAppInfo, appInfo)) {
            return;
        }

        mAppInfo = appInfo;

        persistData();
    }

    public AppInfoCached getFailedAppInfo() {
        return mFailedAppInfo;
    }

    public void setFailedAppInfo(AppInfoCached appInfo) {
        if (Helpers.equals(mFailedAppInfo, appInfo)) {
            return;
        }

        mFailedAppInfo = appInfo;

        persistData();
    }

    public ClientDataCached getClientData() {
        return mClientData;
    }

    public void setClientData(ClientDataCached clientData) {
        mClientData = clientData;

        persistData();
    }

    public boolean isMoreSubtitlesUnlocked() {
        return mIsMoreSubtitlesUnlocked;
    }

    public void setMoreSubtitlesUnlocked(boolean unlock) {
        mIsMoreSubtitlesUnlocked = unlock;
        persistData();

        FormatInfoWrapper.invalidateCache();
    }

    public boolean isPotSupported() {
        return PoTokenGate.isPotSupported();
    }

    public boolean isLegacyUIEnabled() {
        return mIsLegacyUIEnabled;
    }

    public void setLegacyUIEnabled(boolean enable) {
        mIsLegacyUIEnabled = enable;

        persistData();
    }

    public boolean isSabrLiveEnabled() {
        return mIsSabrLiveEnabled;
    }

    public void setSabrLiveEnabled(boolean enable) {
        mIsSabrLiveEnabled = enable;
        persistData();
    }

    public String getKeptAuthHeader() {
        return mKeptAuthHeader;
    }

    public void setKeptAuthHeader(String keptAuthHeader) {
        mKeptAuthHeader = keptAuthHeader;

        persistData();
    }

    public String getKeptTvPoToken() {
        return mKeptTvPoToken;
    }

    public void setKeptTvPoToken(String keptTvPoToken) {
        mKeptTvPoToken = keptTvPoToken;

        persistData();
    }

    @Nullable
    public List<TranslationLanguage> getSubtitleLanguages(String locale) {
        return Helpers.equals(mSubtitleLocale, locale) && !Helpers.isNullOrEmpty(mSubtitleLanguages) ? mSubtitleLanguages : null;
    }

    public void setSubtitleLanguages(String locale, List<TranslationLanguage> languages) {
        mSubtitleLocale = locale;
        mSubtitleLanguages = new ArrayList<>(languages);

        persistData();
    }

    private void restoreData() {
        String data = mGlobalPrefs.getMediaServiceData();

        String[] split = Helpers.splitData(data);

        String appVersion = AppInfoHelpers.getAppVersionName(mGlobalPrefs.getContext());

        mScreenId = Helpers.parseItem(split, 1, ScreenIdV2::fromString);
        mDeviceId = Helpers.parseStr(split, 2);
        mOldAppVersion = Helpers.parseStr(split, 3);
        mClientType = Helpers.parseInt(split, 4, -1);
        mEnabledFormats = Helpers.parseInt(split, 11, FORMATS_ADAPTIVE);
        mPoToken = Helpers.parseItem(split, 14, PoTokenResponse::fromString);
        mAppInfo = Helpers.parseItem(split, 15, AppInfoCached::fromString);
        mClientData = Helpers.parseItem(split, 17, ClientDataCached::fromString);
        mHiddenContent = Helpers.parseInt(split, 18,
                CONTENT_SHORTS_SUBSCRIPTIONS | CONTENT_SHORTS_HISTORY | CONTENT_SHORTS_NEWS | CONTENT_UPCOMING_HOME);
        mIsMoreSubtitlesUnlocked = Helpers.parseBoolean(split, 19);
        mVisitorCookie = Helpers.parseStr(split, 21);
        mFailedAppInfo = Helpers.parseItem(split, 24, AppInfoCached::fromString);
        mIsLegacyUIEnabled = Helpers.parseBoolean(split, 25);
        mIsSabrLiveEnabled = Helpers.parseBoolean(split, 26);
        mShortsBeforeHideAll = Helpers.parseInt(split, 29, CONTENT_SHORTS_DEFAULT);
        mIsSubscriptionShortsChosen = Helpers.parseBoolean(split, 30);

        String[] keptTokens = Helpers.splitData(mGlobalPrefs.getKeptTokensData());
        mKeptAuthHeader = Helpers.parseStr(keptTokens, 0, Helpers.parseStr(split, 27));
        mKeptTvPoToken = Helpers.parseStr(keptTokens, 1, Helpers.parseStr(split, 28));

        if (Helpers.parseStr(split, 27) != null || Helpers.parseStr(split, 28) != null) {
            persistData();
        }

        boolean isAppUpdated = mOldAppVersion != null && !Helpers.equals(mOldAppVersion, appVersion);

        if (isAppUpdated) {
            resetSensitiveData();
        }

        mOldAppVersion = appVersion;
    }

    private void restoreCachedData() {
        String cache = mCachedPrefs.getMediaServiceCache();

        String[] split = Helpers.splitData(cache);
        
        mPlayerExtractorCache = Helpers.parseItem(split, 11, PlayerExtractorCache::fromString);
        mTclPlayerExtractorCache = Helpers.parseItem(split, 12, PlayerExtractorCache::fromString);
        mSubtitleLocale = Helpers.parseStr(split, 13);
        mSubtitleLanguages = Helpers.parseList(split, 14, TranslationLanguage::fromString);
    }

    private void persistDataInt() {
        if (mGlobalPrefs == null) {
            return;
        }

        mGlobalPrefs.setMediaServiceData(
                Helpers.mergeData(null, mScreenId, mDeviceId, mOldAppVersion,
                        mClientType, null, null, null, null, null,
                        null, mEnabledFormats, null, null, mPoToken, mAppInfo,
                        null, mClientData, mHiddenContent, mIsMoreSubtitlesUnlocked,
                        null, mVisitorCookie, null, null, mFailedAppInfo, mIsLegacyUIEnabled,
                        mIsSabrLiveEnabled, null, null, mShortsBeforeHideAll, mIsSubscriptionShortsChosen));
        mGlobalPrefs.setKeptTokensData(Helpers.mergeData(mKeptAuthHeader, mKeptTvPoToken));
    }

    private void persistCachedDataInt() {
        if (mCachedPrefs == null) {
            return;
        }

        mCachedPrefs.setMediaServiceCache(
                Helpers.mergeData(null, null, null, null, null, null,
                        null, null, null, null, null, mPlayerExtractorCache, mTclPlayerExtractorCache,
                        mSubtitleLocale, mSubtitleLanguages));
    }

    public void persistNow() {
        RxHelper.disposeActions(mPersistAction);

        mPersistAction = RxHelper.runAsync(() -> { persistDataInt(); persistCachedDataInt(); });
    }

    public void persistAndWait() {
        RxHelper.disposeActions(mPersistAction);
        persistDataInt();
        persistCachedDataInt();
    }

    private void persistData() {
        RxHelper.disposeActions(mPersistAction);

        mPersistAction = RxHelper.runAsync(() -> { persistDataInt(); persistCachedDataInt(); }, 500);
    }

    private void resetSensitiveData() {
        mClientType = -1;
        mFailedAppInfo = null;
    }
}
