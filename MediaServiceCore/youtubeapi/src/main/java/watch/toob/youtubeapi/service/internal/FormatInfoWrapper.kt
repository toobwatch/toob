package watch.toob.youtubeapi.service.internal

import watch.toob.mediaserviceinterfaces.data.MediaItemFormatInfo
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.sharedutils.prefs.GlobalPreferences
import watch.toob.youtubeapi.app.AppService
import watch.toob.youtubeapi.app.PoTokenGate
import watch.toob.youtubeapi.app.ReloadPlaybackGate
import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.innertube.InnertubeService
import watch.toob.youtubeapi.service.YouTubeSignInService
import watch.toob.youtubeapi.service.data.YouTubeMediaItemFormatInfo
import watch.toob.youtubeapi.videoinfo.V2.VideoInfoService

internal object FormatInfoWrapper {
    private enum class ProviderType { INNERTUBE, LEGACY }
    private const val PREFETCH_LIFETIME_MS = 15_000L
    private var mCachedFormatInfo: MediaItemFormatInfo? = null
    private var mPrefetchedUnplayable: MediaItemFormatInfo? = null
    private var mPrefetchedAtMs: Long = 0
    private val mInnertubeProvider: (AppClient, String, String?) -> MediaItemFormatInfo? =
        { client, videoId, clickTrackingParams -> getFormatInfoInnertube(client, videoId, clickTrackingParams) }
    private val mLegacyProvider: (AppClient, String, String?) -> MediaItemFormatInfo? =
        { client, videoId, clickTrackingParams -> getFormatInfoLegacy(client, videoId, clickTrackingParams) }
    private val lock = Any()
    private val CLIENT_LIST = arrayOf(
        Pair(AppClient.TV, ProviderType.LEGACY),
        Pair(AppClient.TV_SAMSUNG, ProviderType.LEGACY),
        Pair(AppClient.VISIONOS, ProviderType.LEGACY),
        Pair(AppClient.TV_DOWNGRADED, ProviderType.LEGACY),
        Pair(AppClient.WEB, ProviderType.INNERTUBE),
        Pair(AppClient.WEB_EMBED, ProviderType.LEGACY),
        Pair(AppClient.WEB_SAFARI, ProviderType.LEGACY),
        Pair(AppClient.IOS, ProviderType.LEGACY),
        Pair(AppClient.GEO, ProviderType.LEGACY),
        Pair(AppClient.MWEB, ProviderType.LEGACY),
        Pair(AppClient.ANDROID_VR, ProviderType.LEGACY),
    )
    private var mActualClient: Pair<AppClient, ProviderType>? = null
    private var mNextClient: Pair<AppClient, ProviderType>? = null
    private var mIsUnplayable: Boolean = false

    @JvmStatic
    fun getFormatInfo(videoId: String?, clickTrackingParams: String?): MediaItemFormatInfo? {
        if (videoId == null)
            return null

        try {
            synchronized(lock) {

                val cachedFormatInfo = getCachedFormatInfo(videoId)

                if (cachedFormatInfo != null) {
                    return cachedFormatInfo
                }

                val prefetchedUnplayable = takePrefetchedUnplayable(videoId)

                if (prefetchedUnplayable != null) {
                    return prefetchedUnplayable
                }

                return loadFormatInfo(videoId, clickTrackingParams)
            }
        } finally {
            ReloadPlaybackGate.reset(videoId)
        }
    }

    @JvmStatic
    fun prefetch(videoId: String?): MediaItemFormatInfo? {
        if (videoId == null)
            return null

        synchronized(lock) {
            val cachedFormatInfo = getCachedFormatInfo(videoId)

            if (cachedFormatInfo != null) {
                return cachedFormatInfo
            }

            val formatInfo = loadFormatInfo(videoId, null)

            mPrefetchedUnplayable = formatInfo?.takeIf { it.isUnplayable() }
            mPrefetchedAtMs = System.currentTimeMillis()

            return formatInfo
        }
    }

    private fun loadFormatInfo(videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        checkSigned()

        val formatInfo = firstPlayable(videoId, clickTrackingParams)

        mIsUnplayable = formatInfo?.isUnplayable ?: true

        setCachedFormatInfo(formatInfo, clickTrackingParams)

        return formatInfo
    }

    private fun takePrefetchedUnplayable(videoId: String): MediaItemFormatInfo? {
        val formatInfo = mPrefetchedUnplayable
        val ageMs = System.currentTimeMillis() - mPrefetchedAtMs

        mPrefetchedUnplayable = null

        return formatInfo?.takeIf { it.getVideoId() == videoId && ageMs in 0..PREFETCH_LIFETIME_MS }
    }

    @JvmStatic
    fun switchNextClient(force: Boolean) {
        if (!force && !mIsUnplayable && (mActualClient?.let { PoTokenGate.resetCache(it.first) } ?: false)) {
            return
        }

        switchNextClientInt()
    }

    @JvmStatic
    fun resetClient() {
        resetClientInt()
        PoTokenGate.resetCache()
    }

    @JvmStatic
    fun invalidateCache() {
        mCachedFormatInfo = null
        mPrefetchedUnplayable = null
    }

    @JvmStatic
    fun switchNextSubtitle() {
        getVideoInfoService().switchNextSubtitle()
    }

    @JvmStatic
    fun allowRestrictedVideos(allow: Boolean) {
        getVideoInfoService().allowRestrictedVideos(allow)
    }

    @JvmStatic
    fun syncWithAuthInfoIfNeeded(formatInfo: MediaItemFormatInfo?) {
        if (formatInfo == null) {
            return
        }

        if (shouldBeSynced(formatInfo) && !formatInfo.isSynced()) {
            val videoInfo = getVideoInfoService().getAuthVideoInfo(formatInfo.getVideoId(), formatInfo.getClickTrackingParams())
            formatInfo.sync(YouTubeMediaItemFormatInfo.from(videoInfo))
        }

        if (shouldBeSynced(formatInfo)) {
            throw IllegalStateException("Update history error: the format should be synced first")
        }
    }

    private fun shouldBeSynced(formatInfo: MediaItemFormatInfo): Boolean {
        return !formatInfo.isAuth() && !formatInfo.isUnplayable() && getSignInService().isSigned
    }

    private fun firstPlayable(videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        return firstInfoWith(videoId, clickTrackingParams) { !it.isUnplayable() }
            ?: firstInfoWith(videoId, clickTrackingParams) { it.urlFormats != null }
            ?: firstInfoWith(videoId, clickTrackingParams) { true }
    }

    private fun firstInfoWith(videoId: String, clickTrackingParams: String?, infoTester: (MediaItemFormatInfo) -> Boolean): MediaItemFormatInfo? {
        val beginClient = getClient()
        var nextClient = beginClient

        do {
            AppService.instance().resetClientPlaybackNonce()

            val result = getProvider(nextClient)(nextClient.first, videoId, clickTrackingParams)

            if (result != null && infoTester(result)) {
                persistRecentTypeIfNeeded(nextClient, result)
                return result
            }

            nextClient = Helpers.getNextValue(CLIENT_LIST, nextClient)
        } while (nextClient != beginClient)

        return null
    }

    private fun getProvider(client: Pair<AppClient, ProviderType>): (AppClient, String, String?) -> MediaItemFormatInfo? {
        return if (client.second == ProviderType.INNERTUBE)
            mInnertubeProvider
        else
            mLegacyProvider
    }

    private fun getFormatInfoInnertube(client: AppClient, videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        return InnertubeService.createFormatInfo(client, videoId)
    }

    private fun getFormatInfoLegacy(client: AppClient, videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        val videoInfo = getVideoInfoService().getVideoInfo(client, videoId, clickTrackingParams)

        return YouTubeMediaItemFormatInfo.from(videoInfo)
    }

    private fun getCachedFormatInfo(videoId: String?): MediaItemFormatInfo? {
        return mCachedFormatInfo?.takeIf { videoId != null && it.getVideoId() == videoId && it.isCacheActual() }
    }

    private fun setCachedFormatInfo(formatInfo: MediaItemFormatInfo?, clickTrackingParams: String?) {
        if (formatInfo == null || formatInfo.isUnplayable()) {
            mCachedFormatInfo = null
            return
        }

        mCachedFormatInfo = formatInfo
        formatInfo.setClickTrackingParams(clickTrackingParams)
    }

    private fun checkSigned() {
        getSignInService().checkAuth()
    }

    private fun getSignInService(): YouTubeSignInService {
        return YouTubeSignInService.instance()
    }

    private fun getVideoInfoService(): VideoInfoService {
        return VideoInfoService.instance()
    }

    private fun getData(): MediaServiceData {
        return MediaServiceData.instance()
    }

    private fun getClient(): Pair<AppClient, ProviderType> {
        return mNextClient ?: CLIENT_LIST[0]
    }

    @JvmStatic
    fun getActualClient(): AppClient {
        return (mNextClient ?: CLIENT_LIST[0]).first
    }

    private fun switchNextClientInt() {
        mNextClient = Helpers.getNextValue(CLIENT_LIST, mActualClient)
    }

    private fun resetClientInt() {
        mNextClient = null
        mActualClient = CLIENT_LIST[0]
        persistClient()
    }

    private fun persistClient() {
        if (!GlobalPreferences.isInitialized()) {
            return;
        }

        val appClient = mActualClient?.first

        val ordinal = appClient?.ordinal ?: -1

        if (getData().clientType != ordinal)
            getData().clientType = ordinal
    }

    private fun persistRecentTypeIfNeeded(client: Pair<AppClient, ProviderType>, videoInfo: MediaItemFormatInfo?) {
        if (videoInfo == null || videoInfo.isUnplayable() || client == mActualClient) {
            return
        }

        mActualClient = client
        persistClient()
    }
}