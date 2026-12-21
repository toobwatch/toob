package watch.toob.youtubeapi.videoinfo.models;

import watch.toob.youtubeapi.videoinfo.SabrLiveHead;

public class DashInfoSabr extends DashInfoBase {
    private final int mLastSegmentNum;
    private final long mStreamDurationMs;
    private final long mLastSegmentTimeMs;

    public DashInfoSabr(SabrLiveHead head) {
        if (head.headSequenceNumber <= 0 || head.headTimeMs <= 0) {
            throw new IllegalStateException("No live head: " + head);
        }

        mLastSegmentNum = head.headSequenceNumber;
        mStreamDurationMs = head.headTimeMs;
        mLastSegmentTimeMs = head.wallTimeMs;
    }

    @Override
    protected int getLastSegmentNum() {
        return mLastSegmentNum;
    }

    @Override
    protected long getLastSegmentTimeMs() {
        return mLastSegmentTimeMs;
    }

    @Override
    protected long getStreamDurationMs() {
        return mStreamDurationMs;
    }
}
