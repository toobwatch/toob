package watch.toob.youtubeapi.innertube.impl

import watch.toob.googlecommon.common.helpers.ServiceHelper
import watch.toob.mediaserviceinterfaces.data.MediaFormat
import watch.toob.mediaserviceinterfaces.data.MediaItemFormatInfo
import watch.toob.mediaserviceinterfaces.data.MediaItemStoryboard
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.sharedutils.mylogger.Log
import watch.toob.sharedutils.querystringparser.UrlQueryString
import watch.toob.sharedutils.querystringparser.UrlQueryStringFactory
import watch.toob.sharedutils.rx.RxHelper
import watch.toob.youtubeapi.app.AppService
import watch.toob.youtubeapi.app.PoTokenGate
import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.formatbuilders.hlsbuilder.YouTubeUrlListBuilder
import watch.toob.youtubeapi.formatbuilders.mpdbuilder.YouTubeMPDBuilder
import watch.toob.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser
import watch.toob.youtubeapi.innertube.models.PlayerResult
import watch.toob.youtubeapi.innertube.utils.getAdaptiveFormats
import watch.toob.youtubeapi.innertube.utils.getLegacyFormats
import watch.toob.youtubeapi.innertube.utils.getLoudnessDb
import watch.toob.youtubeapi.innertube.utils.getMergeCaptionTracks
import watch.toob.youtubeapi.innertube.utils.getPaidContentText
import watch.toob.youtubeapi.innertube.utils.getPlayabilityDescription
import watch.toob.youtubeapi.innertube.utils.getPlayabilityReason
import watch.toob.youtubeapi.innertube.utils.getPlayabilityStatus
import watch.toob.youtubeapi.innertube.utils.getServerAbrStreamingUrl
import watch.toob.youtubeapi.innertube.utils.getStartTimestamp
import watch.toob.youtubeapi.innertube.utils.getStoryboardSpec
import watch.toob.youtubeapi.innertube.utils.getTrailerVideoId
import watch.toob.youtubeapi.innertube.utils.getUploadDate
import watch.toob.youtubeapi.innertube.utils.getVideoPlaybackUstreamerConfig
import watch.toob.youtubeapi.innertube.utils.getWatchTimeUrl
import watch.toob.youtubeapi.innertube.utils.isPlayableInEmbed
import watch.toob.youtubeapi.service.data.YouTubeMediaItemFormatInfo
import watch.toob.youtubeapi.service.data.YouTubeMediaItemStoryboard
import watch.toob.youtubeapi.service.internal.MediaServiceData
import watch.toob.youtubeapi.videoinfo.models.DashInfo
import watch.toob.youtubeapi.videoinfo.models.VideoInfo
import watch.toob.youtubeapi.videoinfo.models.VideoUrlHolder
import io.reactivex.Observable
import java.io.InputStream
import java.util.regex.Pattern
import kotlin.math.pow

private const val PARAM_EVENT_ID = "ei"
private const val PARAM_VM = "vm"
private const val PARAM_OF = "of"

private const val STATUS_OK = "OK"
private const val STATUS_UNPLAYABLE = "UNPLAYABLE"
private const val STATUS_ERROR = "ERROR"
private const val STATUS_OFFLINE = "LIVE_STREAM_OFFLINE"
private const val STATUS_LOGIN_REQUIRED = "LOGIN_REQUIRED"
private const val STATUS_AGE_CHECK_REQUIRED = "AGE_CHECK_REQUIRED"
private const val STATUS_AGE_VERIFICATION_REQUIRED = "AGE_VERIFICATION_REQUIRED"
private const val STATUS_CONTENT_CHECK_REQUIRED = "CONTENT_CHECK_REQUIRED"

internal data class MediaItemFormatInfoImpl(private val playerResult: PlayerResult): MediaItemFormatInfo {
    private val TAG = MediaItemFormatInfoImpl::class.simpleName
    private val durationPattern1 = Pattern.compile("dur=([^&]*)")
    private val durationPattern2 = Pattern.compile("/dur/([^/]*)")
    val sabrUrlHolder by lazy { VideoUrlHolder(playerResult.getServerAbrStreamingUrl()) }
    private val videoDetails by lazy { playerResult.videoDetails }
    private val _createdTimeMs by lazy { System.currentTimeMillis() }
    private val _videoPlaybackUstreamerConfig by lazy { playerResult.getVideoPlaybackUstreamerConfig() }
    private val _clientInfo by lazy { AppClient.WEB }
    private val _adaptiveFormats by lazy {
        playerResult.getAdaptiveFormats()?.map { MediaFormatImpl(it) }
    }
    private val _legacyFormats by lazy {
        playerResult.getLegacyFormats()?.map { MediaFormatImpl(it) }
    }
    private val _subtitles by lazy {
        playerResult.getMergeCaptionTracks()?.map { MediaSubtitleImpl(it, poToken, clientInfo) }
    }
    private val _hlsManifestUrl by lazy { playerResult.streamingData?.hlsManifestUrl }
    private val _dashManifestUrl by lazy { playerResult.streamingData?.dashManifestUrl }
    private val _lengthSeconds by lazy {
        videoDetails?.lengthSeconds ?: extractDurationFromTrack()
    }
    private val _title by lazy { videoDetails?.title }
    private val _author by lazy { videoDetails?.author }
    private val _viewCount by lazy { videoDetails?.viewCount }
    private val _description by lazy { videoDetails?.shortDescription }
    private val _videoId by lazy { videoDetails?.videoId }
    private val _channelId by lazy { videoDetails?.channelId }
    private val _isLive by lazy { videoDetails?.isLive ?: false }
    private val _isLiveContent by lazy { videoDetails?.isLiveContent ?: false }
    private val _isLiveDvrEnabled by lazy { videoDetails?.isLiveDvrEnabled ?: false }
    private val _containsAdaptiveVideoFormats by lazy { containsAdaptiveVideoInfo() }
    private val _containsLegacyVideoFormats by lazy { containsLegacyVideoInfo() }
    private val _isAdaptiveFullHD by lazy { _adaptiveFormats?.let { it.isNotEmpty() && "1080p" == it.first().getQualityLabel() } ?: false }
    private val _hasExtendedHlsFormats by lazy {
        !_isLive && _hlsManifestUrl != null && _isAdaptiveFullHD
    }
    private val _isExtendedHlsFormatsBroken by lazy {
        !_isLive && _hlsManifestUrl == null && _isAdaptiveFullHD
    }
    private val _loudnessDb by lazy { playerResult.getLoudnessDb() }
    private val _storyboardSpec by lazy { playerResult.getStoryboardSpec() }
    private val _trailerVideoId by lazy { playerResult.getTrailerVideoId() }
    private val _playabilityStatus by lazy { playerResult.getPlayabilityStatus() }
    private val _playabilityReason by lazy {
        Helpers.toString(ServiceHelper.createInfo(playerResult.getPlayabilityReason(), playerResult.getPlayabilityDescription()))
    }
    private val _isPlayableInEmbed by lazy { playerResult.isPlayableInEmbed() }
    private val _isUnplayable by lazy { isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted() || isPostLiveSabrOnly() }

    fun isAgeGated(): Boolean = (playerResult.playabilityStatus?.desktopLegacyAgeGateReason ?: 0) > 0

    fun getUnplayableCause(): String? = when {
        isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted() -> null
        isPostLiveSabrOnly() -> VideoInfo.UNPLAYABLE_POST_LIVE_SABR_ONLY
        else -> null
    }

    private fun isPostLiveSabrOnly(): Boolean {
        val format = _adaptiveFormats?.firstOrNull() ?: return false

        return !_isLive && _isLiveContent && format.getUrl() == null && format.getIndex() == null
    }

    private val _isUnknownError by lazy { ServiceHelper.atLeastOneEquals(_playabilityStatus, STATUS_UNPLAYABLE) }
    private val _isHfr by lazy { _dashManifestUrl?.contains("/hfr/all") ?: false }
    private val _startTimestamp by lazy { playerResult.getStartTimestamp() }
    private val _uploadDate by lazy { playerResult.getUploadDate() }
    private val _paidContentText by lazy { playerResult.getPaidContentText() }
    private val _watchTimeUrl by lazy { playerResult.getWatchTimeUrl() }

    private var _segmentDurationUs: Int = 0
    private var _startTimeMs: Long = 0
    private var _startSegmentNum: Int = 0
    private var _startSegmentTimeUs: Long = -1
    private var _isStreamSeekable: Boolean = false

    private var _isSynced: Boolean = false
    private var _eventId: String? = null
    private var _visitorMonitoringData: String? = null
    private var _ofParam: String? = null
    private var _isAuth: Boolean = false

    private var _clickTrackingParams: String? = null

    private var _poToken: String? = null
    private var _visitorCookie: String? = null

    init {
        parseTrackingParams()
    }

    override fun getAdaptiveFormats() = _adaptiveFormats

    override fun getUrlFormats() = _legacyFormats

    override fun getSubtitles() = _subtitles

    override fun getHlsManifestUrl() = _hlsManifestUrl

    override fun getDashManifestUrl() = _dashManifestUrl

    override fun getLengthSeconds() = _lengthSeconds

    override fun getTitle() = _title

    override fun getAuthor() = _author

    override fun getViewCount() = _viewCount

    override fun getDescription() = _description

    override fun getVideoId() = _videoId

    override fun getChannelId() = _channelId

    override fun isLive() = _isLive

    override fun isLiveContent() = _isLiveContent

    override fun isLiveDvrEnabled() = _isLiveDvrEnabled

    override fun containsMedia() = containsDashUrl() || containsHlsUrl() || containsAdaptiveVideoFormats() || containsUrlFormats()

    override fun containsSabrFormats() = containsAdaptiveVideoFormats()
            && (getAdaptiveFormats()?.firstOrNull()?.getFormatType() == MediaFormat.FORMAT_TYPE_SABR
            || (serverAbrStreamingUrl != null && videoPlaybackUstreamerConfig != null))

    override fun containsDashFormats() = containsAdaptiveVideoFormats() && getAdaptiveFormats()?.firstOrNull()?.getFormatType() == MediaFormat.FORMAT_TYPE_DASH
            && !isDashLiveBroken()

    private fun containsAdaptiveVideoFormats() = _containsAdaptiveVideoFormats

    override fun containsHlsUrl() = _hlsManifestUrl != null

    override fun containsDashUrl() = _dashManifestUrl != null

    override fun containsUrlFormats() = _legacyFormats != null

    override fun hasExtendedHlsFormats() = _hasExtendedHlsFormats

    override fun getVolumeLevel(): Float {
        var result = 1.0f
        
        if (_loudnessDb != 0f) {
            var normalLevel = 10.0.pow((_loudnessDb / 20.0f).toDouble()).toFloat()
            if (normalLevel > 1.95) {
                normalLevel = 1.5f
            }
            result = 2.0f - normalLevel
        }

        return result / 2
    }

    override fun createMpdStream(): InputStream? {
        return YouTubeMPDBuilder.from(this).build()
    }

    override fun createMpdStreamObservable(): Observable<InputStream?> {
        return RxHelper.fromCallable(this::createMpdStream)
    }

    override fun createUrlList(): List<String>? {
        return YouTubeUrlListBuilder.from(this).buildUriList()
    }

    override fun createStoryboard(): MediaItemStoryboard? {
        if (_storyboardSpec == null) {
            return null
        }

        val storyParser = YouTubeStoryParser.from(_storyboardSpec)
        storyParser.setSegmentDurationUs(segmentDurationUs)

        storyParser.setStartSegmentNum(startSegmentNum)
        val storyboard = storyParser.extractStory()

        return YouTubeMediaItemStoryboard.from(storyboard)
    }

    override fun isUnplayable() = _isUnplayable

    override fun isSynced() = _isSynced

    override fun isAuth() = _isAuth

    override fun isUnknownError() = _isUnknownError

    override fun getPlayabilityReason(): String? = _playabilityReason

    override fun isStreamSeekable() = _isHfr || _isStreamSeekable

    override fun getStartTimestamp() = _startTimestamp

    override fun getUploadDate() = _uploadDate

    override fun getStartTimeMs() = _startTimeMs

    override fun getStartSegmentNum() = _startSegmentNum

    override fun getStartSegmentTimeUs() = _startSegmentTimeUs

    override fun getSegmentDurationUs() = _segmentDurationUs

    override fun getPaidContentText() = _paidContentText

    override fun getVideoPlaybackUstreamerConfig() = _videoPlaybackUstreamerConfig

    override fun getServerAbrStreamingUrl() = sabrUrlHolder.getUrl()

    override fun getCreatedTimeMs() = _createdTimeMs

    override fun getStreamsExpireTimeMs(): Long {
        val url = getServerAbrStreamingUrl() ?: getAdaptiveFormats()?.firstNotNullOfOrNull { it.url }
            ?: getUrlFormats()?.firstNotNullOfOrNull { it.url } ?: getDashManifestUrl() ?: getHlsManifestUrl()
        val lifetimeMs = YouTubeMediaItemFormatInfo.getStreamsLifetimeMs(url)

        return if (lifetimeMs > 0) _createdTimeMs + lifetimeMs else 0
    }

    override fun getPoToken() = _poToken

    fun setPoToken(poToken: String?) {
        _poToken = poToken
    }

    override fun getVisitorCookie() = _visitorCookie

    fun setVisitorCookie(cookie: String?) {
        _visitorCookie = cookie
    }

    override fun getClientInfo() = _clientInfo

    override fun getEventId() = _eventId

    override fun getVisitorMonitoringData() = _visitorMonitoringData

    override fun getOfParam() = _ofParam

    override fun getClickTrackingParams() = _clickTrackingParams

    override fun setClickTrackingParams(clickTrackingParams: String?) {
        _clickTrackingParams = clickTrackingParams
    }

    override fun isCacheActual(): Boolean {

        return containsMedia() && AppService.instance().isPlayerCacheActual && !PoTokenGate.isPotExpired(clientInfo)
    }

    override fun sync(formatInfo: MediaItemFormatInfo?) {
        _isSynced = true

        if (formatInfo == null || Helpers.anyNull(formatInfo.eventId, formatInfo.visitorMonitoringData, formatInfo.ofParam)) {
            return
        }

        _eventId = formatInfo.eventId
        _visitorMonitoringData = formatInfo.visitorMonitoringData
        _ofParam = formatInfo.ofParam
        _isAuth = formatInfo.isAuth
    }

    fun sync(dashInfo: DashInfo?) {
        if (dashInfo == null) {
            return
        }

        _segmentDurationUs = dashInfo.getSegmentDurationUs()
        _startTimeMs = dashInfo.getStartTimeMs()
        _startSegmentNum = dashInfo.getStartSegmentNum()
        _startSegmentTimeUs = dashInfo.getStartSegmentTimeUs()
        _isStreamSeekable = dashInfo.isSeekable()
    }

    private fun extractDurationFromTrack(): String? {
        if (_adaptiveFormats == null && _legacyFormats == null) {
            return null
        }

        var url: String? = null
        val videos: List<MediaFormat> = _adaptiveFormats ?: _legacyFormats ?: return null
        for (item in videos) {
            url = item.getUrl()
            break
        }
        val result = Helpers.runMultiMatcher(url, durationPattern1, durationPattern2)

        if (result == null) {
            Log.e(TAG, "Videos in the list doesn't have a duration. Content: $videos")
        }

        return result
    }

    private fun containsAdaptiveVideoInfo(): Boolean {
        return _adaptiveFormats
            ?.any { it.getMimeType()?.startsWith("video/") == true }
            ?: false
    }

    private fun containsLegacyVideoInfo(): Boolean {
        return _legacyFormats
            ?.any { it.getMimeType()?.startsWith("video/") == true }
            ?: false
    }

    private fun isRent(): Boolean {
        return _isUnplayable && _trailerVideoId != null
    }

    private fun isEmbedRestricted() = !_isPlayableInEmbed

    private fun isUnknownRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(_playabilityStatus, STATUS_UNPLAYABLE)
    }

    private fun isVisibilityRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(_playabilityStatus, STATUS_ERROR)
    }

    private fun isAgeRestricted(): Boolean {
        return ServiceHelper.atLeastOneEquals(
            _playabilityStatus,
            STATUS_LOGIN_REQUIRED,
            STATUS_AGE_CHECK_REQUIRED,
            STATUS_CONTENT_CHECK_REQUIRED
        )
    }

    private fun parseTrackingParams() {
        val parseDone = _eventId != null || _visitorMonitoringData != null

        if (!parseDone && _watchTimeUrl != null) {
            val queryString: UrlQueryString = UrlQueryStringFactory.parse(_watchTimeUrl)

            _eventId = queryString.get(PARAM_EVENT_ID)
            _visitorMonitoringData = queryString.get(PARAM_VM)
            _ofParam = queryString.get(PARAM_OF)
        }
    }

    private fun isAdaptiveFormatsBroken(): Boolean {
        if (_adaptiveFormats?.isEmpty() ?: true || MediaServiceData.instance().isSabrLiveEnabled) {
            return false
        }

        return !containsDashFormats() && _isLive
    }

    private fun isLiveBroken() = isDashLiveBroken() && !MediaServiceData.instance().isSabrLiveEnabled

    private fun isDashLiveBroken() = isLive && startTimeMs == 0L
}