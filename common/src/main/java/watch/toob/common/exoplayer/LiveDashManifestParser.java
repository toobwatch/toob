package watch.toob.common.exoplayer;

import android.net.Uri;
import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.Format;
import com.google.android.exoplayer2.source.dash.DashSegmentIndex;
import com.google.android.exoplayer2.source.dash.manifest.AdaptationSet;
import com.google.android.exoplayer2.source.dash.manifest.DashManifest;
import com.google.android.exoplayer2.source.dash.manifest.DashManifestParser;
import com.google.android.exoplayer2.source.dash.manifest.Descriptor;
import com.google.android.exoplayer2.source.dash.manifest.Period;
import com.google.android.exoplayer2.source.dash.manifest.RangedUri;
import com.google.android.exoplayer2.source.dash.manifest.Representation;
import com.google.android.exoplayer2.source.dash.manifest.Representation.MultiSegmentRepresentation;
import com.google.android.exoplayer2.source.dash.manifest.SegmentBase.MultiSegmentBase;
import com.google.android.exoplayer2.source.dash.manifest.SegmentBase.SegmentList;
import com.google.android.exoplayer2.source.dash.manifest.SegmentBase.SegmentTimelineElement;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.querystringparser.UrlQueryString;
import watch.toob.sharedutils.querystringparser.UrlQueryStringFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("unchecked")
public class LiveDashManifestParser extends DashManifestParser {
    private static final String TAG = LiveDashManifestParser.class.getSimpleName();
    private static final long MAX_LIVE_STREAM_LENGTH_MS = 30 * 1_000;
    private static final long MAX_PAST_STREAM_LENGTH_MS = 12 * 60 * 60 * 1_000;
    private static final long MAX_NEW_STREAM_LENGTH_MS = 30 * 1_000;
    private DashManifest mOldManifest;
    private long mOldSegmentNum;

    @Override
    public DashManifest parse(Uri uri, InputStream inputStream) throws IOException {
        DashManifest manifest = super.parse(uri, inputStream);

        appendManifest(manifest);

        return mOldManifest;
    }

    private void appendManifest(DashManifest newManifest) {
        if (newManifest == null) {
            return;
        }

        if (getFirstSegmentNum(newManifest) == 0) {
            mOldManifest = newManifest;
            mOldSegmentNum = getLastSegmentNum(newManifest);
            return;
        }

        long newSegmentNum = getLastSegmentNum(newManifest);

        if (mOldManifest == null) {

            Period newPeriod = newManifest.getPeriod(0);
            Helpers.setField(newPeriod, "startMs", 0);
            mOldSegmentNum = newSegmentNum;

            for (int i = 0; i < newPeriod.adaptationSets.size(); i++) {
                for (int j = 0; j < newPeriod.adaptationSets.get(i).representations.size(); j++) {
                    MultiSegmentRepresentation representation = (MultiSegmentRepresentation) newPeriod.adaptationSets.get(i).representations.get(j);

                    SegmentList newSegmentList = (SegmentList) Helpers.getField(representation, "segmentBase");
                    Helpers.setField(newSegmentList, "presentationTimeOffset", 0);
                    Helpers.setField(newSegmentList, "startNumber", 0);
                }
            }

            mOldManifest = newManifest;

            return;
        }

        Period oldPeriod = mOldManifest.getPeriod(0);
        Period newPeriod = newManifest.getPeriod(0);

        for (int i = 0; i < oldPeriod.adaptationSets.size(); i++) {
            for (int j = 0; j < oldPeriod.adaptationSets.get(i).representations.size(); j++) {
                appendRepresentation(
                        oldPeriod.adaptationSets.get(i).representations.get(j),
                        newPeriod.adaptationSets.get(i).representations.get(j),
                        newSegmentNum - mOldSegmentNum
                );
            }
        }

        mOldSegmentNum = newSegmentNum;

    }

    private static void appendRepresentation(Representation oldRepresentation, Representation newRepresentation, long segmentNumShift) {
        if (segmentNumShift <= 0) {
            return;
        }

        MultiSegmentRepresentation oldMultiRepresentation = (MultiSegmentRepresentation) oldRepresentation;
        MultiSegmentRepresentation newMultiRepresentation = (MultiSegmentRepresentation) newRepresentation;

        SegmentList oldSegmentList = (SegmentList) Helpers.getField(oldMultiRepresentation, "segmentBase");
        SegmentList newSegmentList = (SegmentList) Helpers.getField(newMultiRepresentation, "segmentBase");

        List<RangedUri> oldMediaSegments = (List<RangedUri>) Helpers.getField(oldSegmentList, "mediaSegments");
        List<RangedUri> newMediaSegments = (List<RangedUri>) Helpers.getField(newSegmentList, "mediaSegments");

        oldMediaSegments.addAll(
                newMediaSegments.subList(newMediaSegments.size() - (int) segmentNumShift, newMediaSegments.size()));

        List<SegmentTimelineElement> oldSegmentTimeline = (List<SegmentTimelineElement>) Helpers.getField(oldSegmentList, "segmentTimeline");

        if (oldMediaSegments.size() != oldSegmentTimeline.size()) {
            SegmentTimelineElement lastTimeline = oldSegmentTimeline.get(oldSegmentTimeline.size() - 1);
            long lastTimelineDuration = (Long) Helpers.getField(lastTimeline, "duration");
            long lastTimelineStartTime = (Long) Helpers.getField(lastTimeline, "startTime");

            for (int i = 1; i <= segmentNumShift; i++) {
                oldSegmentTimeline.add(new SegmentTimelineElement(lastTimelineStartTime + (lastTimelineDuration * i), lastTimelineDuration));
            }

        }
    }

    private static void recreateMissingSegments(DashManifest manifest) {
        if (manifest == null) {
            return;
        }

        long minUpdatePeriodMs = (long) Helpers.getField(manifest, "minUpdatePeriodMs");
        long timeShiftBufferDepthMs = (long) Helpers.getField(manifest, "timeShiftBufferDepthMs");
        long durationMs = (long) Helpers.getField(manifest, "durationMs");
        long firstSegmentNum = getFirstSegmentNum(manifest);
        long firstSegmentDurationMs = getFirstSegmentDurationMs(manifest);
        long currentSegmentCount = getSegmentCount(manifest);
        if (minUpdatePeriodMs <= 0) {
            minUpdatePeriodMs = durationMs / (currentSegmentCount - 1) / 10 * 10;
        }

        if (minUpdatePeriodMs != firstSegmentDurationMs) {
            return;
        }

        boolean isNewStream = firstSegmentNum < 10_000 && currentSegmentCount > 3;
        boolean isPastStream = durationMs > 0 && currentSegmentCount > 3;
        long maxSegmentsCount = (isPastStream ? MAX_PAST_STREAM_LENGTH_MS :
                                    isNewStream ? MAX_NEW_STREAM_LENGTH_MS : MAX_LIVE_STREAM_LENGTH_MS) / minUpdatePeriodMs;
        long recreateSegmentCount = Math.min(firstSegmentNum, maxSegmentsCount - currentSegmentCount);

        if (recreateSegmentCount <= 0) {
            return;
        }

        if (minUpdatePeriodMs <= 2_000) {
            return;
        }

        if ((isNewStream || isPastStream) && firstSegmentNum > recreateSegmentCount) {
            return;
        }

        if (timeShiftBufferDepthMs > 0) {
            Helpers.setField(manifest, "timeShiftBufferDepthMs", timeShiftBufferDepthMs + (recreateSegmentCount * minUpdatePeriodMs));
        } else {
            Helpers.setField(manifest, "durationMs", durationMs + (recreateSegmentCount * minUpdatePeriodMs));
        }

        Period oldPeriod = manifest.getPeriod(0);

        for (int i = 0; i < oldPeriod.adaptationSets.size(); i++) {
            AdaptationSet adaptationSet = oldPeriod.adaptationSets.get(i);
            lazyRecreateRepresentations(adaptationSet, recreateSegmentCount, minUpdatePeriodMs);
        }
    }

    private static void recreateRepresentation(Representation oldRepresentation, long segmentCount, long minUpdatePeriodMs) {
        MultiSegmentRepresentation oldMultiRepresentation = (MultiSegmentRepresentation) oldRepresentation;

        SegmentList oldSegmentList = (SegmentList) Helpers.getField(oldMultiRepresentation, "segmentBase");

        List<RangedUri> oldMediaSegments = (List<RangedUri>) Helpers.getField(oldSegmentList, "mediaSegments");

        RangedUri firstSegment = oldMediaSegments.get(0);
        RangedUri secondSegment = oldMediaSegments.get(1);
        long start = firstSegment.start;
        long length = firstSegment.length;
        String firstSegmentUri = (String) Helpers.getField(firstSegment, "referenceUri");
        String secondSegmentUri = (String) Helpers.getField(secondSegment, "referenceUri");

        UrlQueryString firstSegmentQuery = UrlQueryStringFactory.parse("/" + firstSegmentUri);
        UrlQueryString secondSegmentQuery = UrlQueryStringFactory.parse("/" + secondSegmentUri);
        long firstSegmentNum = Helpers.parseLong(firstSegmentQuery.get("sq"));
        long firstSegmentLimit = Helpers.parseLong(firstSegmentQuery.get("lmt"));
        long secondSegmentLimit = Helpers.parseLong(secondSegmentQuery.get("lmt"));
        long limitDiff = secondSegmentLimit - firstSegmentLimit;

        if (firstSegmentNum <= 0 || limitDiff > 100) {
            return;
        }

        long presentationTimeOffsetUs = oldRepresentation.presentationTimeOffsetUs;
        Helpers.setField(oldRepresentation, "presentationTimeOffsetUs", presentationTimeOffsetUs - (segmentCount * minUpdatePeriodMs * 1_000));

        long currentSegmentNum = firstSegmentNum - 1;
        long currentSegmentLimit = firstSegmentLimit - limitDiff;

        for (int i = 1; i <= segmentCount; i++) {
            oldMediaSegments.add(0, new RangedUri(String.format("sq/%s/lmt/%s", currentSegmentNum, currentSegmentLimit), start, length));
            currentSegmentNum--;
            currentSegmentLimit -= limitDiff;
        }

        List<SegmentTimelineElement> oldSegmentTimeline = (List<SegmentTimelineElement>) Helpers.getField(oldSegmentList, "segmentTimeline");

        if (oldMediaSegments.size() != oldSegmentTimeline.size()) {
            SegmentTimelineElement lastTimeline = oldSegmentTimeline.get(oldSegmentTimeline.size() - 1);
            long lastTimelineDuration = (Long) Helpers.getField(lastTimeline, "duration");
            long lastTimelineStartTime = (Long) Helpers.getField(lastTimeline, "startTime");

            for (int i = 1; i <= segmentCount; i++) {
                oldSegmentTimeline.add(new SegmentTimelineElement(lastTimelineStartTime + (lastTimelineDuration * i), lastTimelineDuration));
            }
        }

        Log.d(TAG, "Recreate representation: done");
    }

    private static void lazyRecreateRepresentations(AdaptationSet adaptationSet, long segmentCount, long minUpdatePeriodMs) {
        List<Representation> representations = adaptationSet.representations;
        List<Representation> newRepresentations = new ArrayList<>();
        for (int j = 0; j < representations.size(); j++) {
            Representation oldRepresentation = representations.get(j);
            newRepresentations.add(new MultiSegmentRepresentationWrapper((MultiSegmentRepresentation) oldRepresentation, segmentCount, minUpdatePeriodMs));
        }

        Helpers.setField(adaptationSet, "representations", newRepresentations);
    }

    private static long getFirstSegmentNum(DashManifest manifest) {
        DashSegmentIndex dashSegmentIndex = manifest.getPeriod(0).adaptationSets.get(0).representations.get(0).getIndex();
        return dashSegmentIndex.getFirstSegmentNum();
    }

    private static long getLastSegmentNum(DashManifest manifest) {
        DashSegmentIndex dashSegmentIndex = manifest.getPeriod(0).adaptationSets.get(0).representations.get(0).getIndex();
        return dashSegmentIndex.getFirstSegmentNum() + dashSegmentIndex.getSegmentCount(DashSegmentIndex.INDEX_UNBOUNDED) - 1;
    }

    private static long getSegmentCount(DashManifest manifest) {
        return manifest.getPeriod(0).adaptationSets.get(0).representations.get(0).getIndex().getSegmentCount(C.TIME_UNSET);
    }

    private static long getFirstSegmentDurationMs(DashManifest manifest) {
        DashSegmentIndex dashSegmentIndex = manifest.getPeriod(0).adaptationSets.get(0).representations.get(0).getIndex();
        return dashSegmentIndex.getDurationUs(getFirstSegmentNum(manifest), C.TIME_UNSET) / 1_000;
    }

    private static class MultiSegmentRepresentationWrapper extends MultiSegmentRepresentation {
        private long mSegmentCount;
        private long mMinUpdatePeriodMs;
        private boolean mInitDone;

        public MultiSegmentRepresentationWrapper(MultiSegmentRepresentation origin, long segmentCount, long minUpdatePeriodMs) {
            this(origin.revisionId, origin.format, origin.baseUrl, (SegmentList) Helpers.getField(origin, "segmentBase"), origin.inbandEventStreams);
            mSegmentCount = segmentCount;
            mMinUpdatePeriodMs = minUpdatePeriodMs;
        }

        public MultiSegmentRepresentationWrapper(
                long revisionId,
                Format format,
                String baseUrl,
                MultiSegmentBase segmentBase,
                List<Descriptor> inbandEventStreams) {
            super(revisionId, format, baseUrl, segmentBase, inbandEventStreams);
        }

        @Override
        public RangedUri getSegmentUrl(long segmentIndex) {
            init();
            return super.getSegmentUrl(segmentIndex);
        }

        @Override
        public long getSegmentNum(long timeUs, long periodDurationUs) {
            init();
            return super.getSegmentNum(timeUs, periodDurationUs);
        }

        @Override
        public long getTimeUs(long segmentIndex) {
            init();
            return super.getTimeUs(segmentIndex);
        }

        @Override
        public long getDurationUs(long segmentIndex, long periodDurationUs) {
            init();
            return super.getDurationUs(segmentIndex, periodDurationUs);
        }

        @Override
        public long getFirstSegmentNum() {
            init();
            return super.getFirstSegmentNum();
        }

        @Override
        public int getSegmentCount(long periodDurationUs) {
            init();
            return super.getSegmentCount(periodDurationUs);
        }

        @Override
        public boolean isExplicit() {
            init();
            return super.isExplicit();
        }

        private void init() {
            if (mInitDone) {
                return;
            }

            recreateRepresentation(this, mSegmentCount, mMinUpdatePeriodMs);

            mInitDone = true;
        }
    }
}
