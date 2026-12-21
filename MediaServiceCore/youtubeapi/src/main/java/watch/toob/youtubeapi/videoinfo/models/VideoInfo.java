package watch.toob.youtubeapi.videoinfo.models;

import androidx.annotation.Nullable;

import watch.toob.googlecommon.common.helpers.YouTubeHelper;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.querystringparser.UrlQueryString;
import watch.toob.sharedutils.querystringparser.UrlQueryStringFactory;
import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.googlecommon.common.helpers.ServiceHelper;
import watch.toob.googlecommon.common.models.V2.TextItem;
import watch.toob.youtubeapi.common.helpers.AppClient;
import watch.toob.youtubeapi.service.internal.MediaServiceData;
import watch.toob.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat;
import watch.toob.youtubeapi.videoinfo.models.formats.RegularVideoFormat;

import java.util.ArrayList;
import java.util.List;

public class VideoInfo {
    private static final String PARAM_EVENT_ID = "ei";
    private static final String PARAM_VM = "vm";
    private static final String PARAM_OF = "of";
    private static final String STATUS_OK = "OK";
    public static final String UNPLAYABLE_POST_LIVE_SABR_ONLY = "post_live_sabr_only";
    private static final String STATUS_UNPLAYABLE = "UNPLAYABLE";
    private static final String STATUS_ERROR = "ERROR";
    private static final String STATUS_OFFLINE = "LIVE_STREAM_OFFLINE";
    private static final String STATUS_LOGIN_REQUIRED = "LOGIN_REQUIRED";
    private static final String STATUS_AGE_CHECK_REQUIRED = "AGE_CHECK_REQUIRED";
    private static final String STATUS_AGE_VERIFICATION_REQUIRED = "AGE_VERIFICATION_REQUIRED";
    private static final String STATUS_CONTENT_CHECK_REQUIRED = "CONTENT_CHECK_REQUIRED";
    private static final String OFFER_MEMBERS = "sponsors_only_video";

    @JsonPath("$.streamingData.formats[*]")
    private List<RegularVideoFormat> mRegularFormats;

    @JsonPath("$.streamingData.adaptiveFormats[*]")
    private List<AdaptiveVideoFormat> mAdaptiveFormats;

    private List<AdaptiveVideoFormat> mRestrictedFormats;

    @JsonPath("$.captions.playerCaptionsTracklistRenderer.captionTracks[*]")
    private List<CaptionTrack> mCaptionTracks;

    @JsonPath("$.captions.playerCaptionsTracklistRenderer.translationLanguages[*]")
    private List<TranslationLanguage> mTranslationLanguages;

    @JsonPath("$.streamingData.hlsManifestUrl")
    private String mHlsManifestUrl;

    @JsonPath("$.playbackTracking.videostatsWatchtimeUrl.baseUrl")
    private String mVideoStatsWatchTimeUrl;

    @JsonPath("$.streamingData.dashManifestUrl")
    private String mDashManifestUrl;

    @JsonPath("$.videoDetails")
    private VideoDetails mVideoDetails;

    @JsonPath("$.playbackTracking.videostatsPlaybackUrl.baseUrl")
    private String mPlaybackUrl;

    @JsonPath("$.playbackTracking.videostatsWatchtimeUrl.baseUrl")
    private String mWatchTimeUrl;

    @JsonPath("$.playabilityStatus.status")
    private String mPlayabilityStatus;

    @JsonPath("$.playabilityStatus.reason")
    private String mPlayabilityReason;

    @JsonPath("$.playabilityStatus.playableInEmbed")
    private boolean mIsPlayableInEmbed;

    @JsonPath("$.playabilityStatus.errorScreen.playerErrorMessageRenderer.subreason")
    private TextItem mPlayabilityDescription;

    @JsonPath("$.playabilityStatus.desktopLegacyAgeGateReason")
    private int mAgeGateReason;

    @JsonPath({"$.storyboards.playerStoryboardSpecRenderer.spec",
               "$.storyboards.playerLiveStoryboardSpecRenderer.spec",
    })
    private String mStoryboardSpec;

    @JsonPath("$.playabilityStatus.errorScreen.playerLegacyDesktopYpcTrailerRenderer.trailerVideoId")
    private String mTrailerVideoId;

    @JsonPath("$.playabilityStatus.errorScreen.playerLegacyDesktopYpcOfferRenderer.offerId")
    private String mOfferId;

    @JsonPath("$.microformat.playerMicroformatRenderer.liveBroadcastDetails.startTimestamp")
    private String mStartTimestamp;

    @JsonPath("$.microformat.playerMicroformatRenderer.uploadDate")
    private String mUploadDate;

    @JsonPath("$.playerConfig.audioConfig.loudnessDb")
    private float mLoudnessDb;

    @JsonPath("$.paidContentOverlay.paidContentOverlayRenderer.text")
    private TextItem mPaidContentText;

    @JsonPath("$.streamingData.serverAbrStreamingUrl")
    private String mServerAbrStreamingUrl;

    @JsonPath("$.playerConfig.mediaCommonConfig.mediaUstreamerRequestConfig.videoPlaybackUstreamerConfig")
    private String mVideoPlaybackUstreamerConfig;

    @JsonPath("$.endscreen.endscreenRenderer.elements[*].endscreenElementRenderer")
    private List<EndScreenElement> mEndScreenElements;

    @JsonPath("$.endscreen.endscreenRenderer.startMs")
    private String mEndScreenStartMs;

    private String mEventId;
    private String mVisitorMonitoringData;
    private String mOfParam;

    private long mStartTimeMs;
    private int mStartSegmentNum;
    private long mStartSegmentTimeUs = -1;
    private int mSegmentDurationUs;
    private boolean mIsStreamSeekable;
    private List<CaptionTrack> mMergedCaptionTracks;
    private boolean mIsAuth;
    private String mPoToken;
    private String mVisitorCookie;
    private AppClient mClient;
    private VideoUrlHolder mUrlHolder;

    public List<AdaptiveVideoFormat> getAdaptiveFormats() {
        return mAdaptiveFormats;
    }

    public List<RegularVideoFormat> getRegularFormats() {
        return mRegularFormats;
    }

    public List<AdaptiveVideoFormat> getRestrictedFormats() {
        return mRestrictedFormats;
    }

    public String getHlsManifestUrl() {
        return mHlsManifestUrl;
    }

    public String getVideoStatsWatchTimeUrl() {
        return mVideoStatsWatchTimeUrl;
    }

    public List<CaptionTrack> getCaptionTracks() {
        return mergeCaptionTracks();
    }

    public void setCaptionTracks(List<CaptionTrack> tracks) {
        mMergedCaptionTracks = tracks;
    }

    public List<TranslationLanguage> getTranslationLanguages() {
        return mTranslationLanguages;
    }

    public void setTranslationLanguages(List<TranslationLanguage> translationLanguages) {
        mTranslationLanguages = translationLanguages;
    }

    public String getDashManifestUrl() {
        return mDashManifestUrl;
    }

    public void setDashManifestUrl(String dashManifestUrl) {
        mDashManifestUrl = dashManifestUrl;
    }

    public void setHlsManifestUrl(String hlsManifestUrl) {
        mHlsManifestUrl = hlsManifestUrl;
    }

    public void setStoryboardSpec(String storyboardSpec) {
        mStoryboardSpec = storyboardSpec;
    }

    public VideoDetails getVideoDetails() {
        return mVideoDetails;
    }

    public String getEventId() {
        parseTrackingParams();

        return mEventId;
    }

    public String getVisitorMonitoringData() {
        parseTrackingParams();

        return mVisitorMonitoringData;
    }

    public String getOfParam() {
        parseTrackingParams();

        return mOfParam;
    }

    public String getPlaybackUrl() {
        return mPlaybackUrl;
    }

    public String getWatchTimeUrl() {
        return mWatchTimeUrl;
    }

    public boolean isRent() {
        return isUnplayable() && getTrailerVideoId() != null;
    }

    public boolean isUnplayable() {
        return isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted() || isPostLiveSabrOnly();
    }

    @Nullable
    public String getUnplayableCause() {
        if (isUnknownRestricted() || isVisibilityRestricted() || isAgeRestricted()) {
            return null;
        }

        return isPostLiveSabrOnly() ? UNPLAYABLE_POST_LIVE_SABR_ONLY : null;
    }

    private boolean isPostLiveSabrOnly() {
        if (isLive() || !isLiveContent() || mAdaptiveFormats == null || mAdaptiveFormats.isEmpty()) {
            return false;
        }

        AdaptiveVideoFormat format = mAdaptiveFormats.get(0);

        return format.isBroken() && format.getIndex() == null;
    }

    public boolean isEmbedRestricted() {
        return !mIsPlayableInEmbed;
    }

    public boolean isUnknownRestricted() {
        return ServiceHelper.atLeastOneEquals(mPlayabilityStatus, STATUS_UNPLAYABLE);
    }

    public boolean isMembersOnly() {
        return OFFER_MEMBERS.equals(mOfferId);
    }

    public boolean isAgeGated() {
        return mAgeGateReason > 0;
    }

    public boolean isVisibilityRestricted() {
        return ServiceHelper.atLeastOneEquals(mPlayabilityStatus, STATUS_ERROR);
    }

    public boolean isAgeRestricted() {
        return ServiceHelper.atLeastOneEquals(mPlayabilityStatus, STATUS_LOGIN_REQUIRED, STATUS_AGE_CHECK_REQUIRED, STATUS_CONTENT_CHECK_REQUIRED);
    }

    public boolean isExtendedHlsFormatsBroken() {
        return !isLive() && getHlsManifestUrl() == null && isAdaptiveFullHD();
    }

    public boolean hasExtendedHlsFormats() {
        return !isLive() && getHlsManifestUrl() != null && isAdaptiveFullHD();
    }

    public boolean containsAdaptiveVideoInfo() {
        if (getAdaptiveFormats() == null || isPostLiveSabrOnly()) {
            return false;
        }

        boolean result = false;

        for (AdaptiveVideoFormat format : getAdaptiveFormats()) {
            String mimeType = format.getMimeType();
            if (mimeType != null && mimeType.startsWith("video/")) {
                result = true;
                break;
            }
        }

        return result;
    }

    public boolean containsRegularVideoInfo() {
        if (getRegularFormats() == null) {
            return false;
        }

        boolean result = false;

        for (RegularVideoFormat format : getRegularFormats()) {
            String mimeType = format.getMimeType();
            if (mimeType != null && mimeType.startsWith("video/")) {
                result = true;
                break;
            }
        }

        return result;
    }

    public boolean isStoryboardBroken() {
        return !isLive() && getStoryboardSpec() == null && (containsAdaptiveVideoInfo() || containsRegularVideoInfo());
    }

    public boolean isLive() {
        return getVideoDetails() != null && getVideoDetails().isLive();
    }

    public boolean isLiveContent() {
        return getVideoDetails() != null && getVideoDetails().isLiveContent();
    }

    public boolean hasSubtitles() {
        return mCaptionTracks != null;
    }

    public String getPlayabilityReason() {
        return Helpers.toString(ServiceHelper.createInfo(mPlayabilityReason, mPlayabilityDescription));
    }

    public String getStoryboardSpec() {
        return mStoryboardSpec;
    }

    public String getTrailerVideoId() {
        return mTrailerVideoId;
    }

    public String getStartTimestamp() {
        return mStartTimestamp;
    }

    public String getUploadDate() {
        return mUploadDate;
    }

    public long getStartTimeMs() {
        return mStartTimeMs;
    }

    public int getStartSegmentNum() {
        return mStartSegmentNum;
    }

    public int getSegmentDurationUs() {
        return mSegmentDurationUs;
    }

    public long getStartSegmentTimeUs() {
        return mStartSegmentTimeUs;
    }

    public float getLoudnessDb() {
        return mLoudnessDb;
    }

    public boolean isStreamSeekable() {
        return mIsStreamSeekable;
    }

    public boolean isHfr() {
        return mDashManifestUrl != null && mDashManifestUrl.contains("/hfr/all");
    }

    public String getPaidContentText() {
        return mPaidContentText != null ? Helpers.toString(mPaidContentText.getText()) : null;
    }

    public String getServerAbrStreamingUrl() {
        return getUrlHolder().getUrl();
    }

    public String getVideoPlaybackUstreamerConfig() {
        return mVideoPlaybackUstreamerConfig;
    }

    @Nullable
    public List<EndScreenElement> getEndScreen() {
        if (mEndScreenElements != null) {
            return mEndScreenElements;
        }

        if (mEndScreenStartMs != null || isEndScreenClient(mClient)) {
            return new ArrayList<>();
        }

        return null;
    }

    private static boolean isEndScreenClient(@Nullable AppClient client) {
        return client != null && (client.isWebClient() || client == AppClient.TV || client == AppClient.TV_LEGACY);
    }

    public void sync(DashInfo dashInfo) {
        if (dashInfo == null) {
            return;
        }

        mSegmentDurationUs = dashInfo.getSegmentDurationUs();
        mStartTimeMs = dashInfo.getStartTimeMs();
        mStartSegmentNum = dashInfo.getStartSegmentNum();
        mStartSegmentTimeUs = dashInfo.getStartSegmentTimeUs();
        mIsStreamSeekable = dashInfo.isSeekable();
    }

    public void setAuth(boolean auth) {
        mIsAuth = auth;
    }

    public boolean isAuth() {
        return mIsAuth;
    }

    private void parseTrackingParams() {
        boolean parseDone = mEventId != null || mVisitorMonitoringData != null;

        if (!parseDone && mWatchTimeUrl != null) {
            UrlQueryString queryString = UrlQueryStringFactory.parse(mWatchTimeUrl);

            mEventId = queryString.get(PARAM_EVENT_ID);
            mVisitorMonitoringData = queryString.get(PARAM_VM);
            mOfParam = queryString.get(PARAM_OF);
        }
    }

    private List<CaptionTrack> mergeCaptionTracks() {
        if (mMergedCaptionTracks == null) {
            mMergedCaptionTracks = mCaptionTracks;

            if (!Helpers.isNullOrEmpty(mTranslationLanguages) && !Helpers.isNullOrEmpty(mCaptionTracks)) {
                CaptionTrack originTrack = findOriginTrack(mCaptionTracks);
                for (TranslationLanguage language : mTranslationLanguages) {
                    mMergedCaptionTracks.add(new TranslatedCaptionTrack(originTrack, language));
                }
            }
        }

        return mMergedCaptionTracks;
    }

    private CaptionTrack findOriginTrack(List<CaptionTrack> captionTracks) {
        List<String> dubbedLanguages = getAutoDubbedLanguages();
        CaptionTrack result = null;

        for (CaptionTrack track : captionTracks) {
            if (track.isAutogenerated()) {
                if (result == null) {
                    result = track;
                }

                if (!track.isDubTranscript() && !Helpers.containsIgnoreCase(dubbedLanguages, track.getLanguageCode())) {
                    result = track;
                    break;
                }
            }
        }

        return result != null ? result : captionTracks.get(0);
    }

    private List<String> getAutoDubbedLanguages() {
        List<String> result = new ArrayList<>();

        if (mAdaptiveFormats == null) {
            return result;
        }

        for (AdaptiveVideoFormat format : mAdaptiveFormats) {
            String audioTrackId = format.getAudioTrackId();

            if (format.isAutoDubbed() && audioTrackId != null) {
                result.add(YouTubeHelper.extractLang(audioTrackId));
            }
        }

        return result;
    }

    private boolean isAdaptiveFullHD() {
        return getAdaptiveFormats() != null && !getAdaptiveFormats().isEmpty() && "1080p".equals(getAdaptiveFormats().get(0).getQualityLabel());
    }

    private boolean isAdaptiveFormatsBroken() {
        if (mAdaptiveFormats == null || mAdaptiveFormats.isEmpty() || MediaServiceData.instance().isSabrLiveEnabled()) {
            return false;
        }

        return mAdaptiveFormats.get(0).isBroken() && isLive();
    }

    public String getPoToken() {
        return mPoToken;
    }

    public void setPoToken(String poToken) {
        mPoToken = poToken;
    }

    public String getVisitorCookie() {
        return mVisitorCookie;
    }

    public void setVisitorCookie(String cookie) {
        mVisitorCookie = cookie;
    }

    public AppClient getClient() {
        return mClient;
    }

    public void setClient(AppClient client) {
        mClient = client;
    }

    public VideoUrlHolder getUrlHolder() {
        if (mUrlHolder == null) {
            mUrlHolder = new VideoUrlHolder(mServerAbrStreamingUrl, null, null);
        }

        return mUrlHolder;
    }
}
