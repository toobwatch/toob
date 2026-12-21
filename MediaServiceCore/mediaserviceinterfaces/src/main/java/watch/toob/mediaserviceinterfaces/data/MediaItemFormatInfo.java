package watch.toob.mediaserviceinterfaces.data;

import androidx.annotation.Nullable;

import io.reactivex.Observable;

import java.io.InputStream;
import java.util.List;

public interface MediaItemFormatInfo extends FormatInfoProvision {
    List<MediaFormat> getAdaptiveFormats();
    List<MediaFormat> getUrlFormats();
    List<MediaSubtitle> getSubtitles();
    String getHlsManifestUrl();
    String getDashManifestUrl();
    String getLengthSeconds();

    default long getMediaDurationMs() {
        return getMediaDurationMs(getAdaptiveFormats(), getLengthSeconds());
    }

    static long getMediaDurationMs(List<MediaFormat> formats, String lengthSeconds) {
        long lengthMs;

        try {
            long seconds = Long.parseLong(lengthSeconds);
            lengthMs = seconds > 0 ? seconds * 1_000 : -1;
        } catch (NumberFormatException e) {
            lengthMs = -1;
        }

        long durationMs = -1;

        if (formats != null) {
            for (MediaFormat format : formats) {
                if (format == null) {
                    continue;
                }

                long approxMs = format.getApproxDurationMs();

                if (lengthMs > 0 && Math.abs(approxMs - lengthMs) > 1_000) {
                    continue;
                }

                durationMs = Math.max(durationMs, approxMs);
            }
        }

        return durationMs > 0 ? durationMs : lengthMs;
    }
    String getTitle();
    String getAuthor();
    String getViewCount();
    String getDescription();
    String getVideoId();
    String getChannelId();
    boolean isLive();
    boolean isLiveContent();
    boolean isLiveDvrEnabled();
    boolean containsMedia();
    boolean containsSabrFormats();
    boolean containsDashFormats();
    boolean containsHlsUrl();
    boolean containsDashUrl();
    boolean containsUrlFormats();
    boolean hasExtendedHlsFormats();
    float getVolumeLevel();
    InputStream createMpdStream();
    Observable<InputStream> createMpdStreamObservable();
    List<String> createUrlList();
    MediaItemStoryboard createStoryboard();
    boolean isUnplayable();
    boolean isUnknownError();
    String getPlayabilityReason();
    boolean isStreamSeekable();
    String getStartTimestamp();
    String getUploadDate();
    long getStartTimeMs();
    int getStartSegmentNum();
    long getStartSegmentTimeUs();
    int getSegmentDurationUs();
    String getPaidContentText();

    default List<EndScreenItem> getEndScreen() {
        return null;
    }
    String getVideoPlaybackUstreamerConfig();
    String getServerAbrStreamingUrl();
    long STREAMS_EXPIRE_MARGIN_MS = 5 * 60_000;
    long getStreamsExpireTimeMs();
    long getCreatedTimeMs();
    String getPoToken();
    String getVisitorCookie();
    ClientInfo getClientInfo();

    interface ClientInfo {
        String getClientName();
        String getClientVersion();
        String getOsName();
        String getOsVersion();
        String getUserAgent();
        @Nullable
        String getDeviceMake();
        @Nullable
        String getDeviceModel();
        int getAndroidSdkVersion();
    }
}
