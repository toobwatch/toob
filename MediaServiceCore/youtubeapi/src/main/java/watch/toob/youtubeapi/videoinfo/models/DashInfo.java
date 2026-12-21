package watch.toob.youtubeapi.videoinfo.models;

public interface DashInfo {
    int getSegmentDurationUs();
    long getStartTimeMs();
    int getStartSegmentNum();
    long getStartSegmentTimeUs();
    boolean isSeekable();
}
