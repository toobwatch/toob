package watch.toob.common.exoplayer.versions.selector.backport;

import androidx.annotation.Nullable;
import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.source.TrackGroup;
import com.google.android.exoplayer2.trackselection.FixedTrackSelection;
import com.google.android.exoplayer2.trackselection.TrackSelection;

public final class Definition {
    public final TrackGroup group;
    public final int[] tracks;
    public final int reason;
    @Nullable public final Object data;

    public Definition(TrackGroup group, int... tracks) {
        this(group, tracks, C.SELECTION_REASON_UNKNOWN, null);
    }

    public Definition(TrackGroup group, int[] tracks, int reason, @Nullable Object data) {
        this.group = group;
        this.tracks = tracks;
        this.reason = reason;
        this.data = data;
    }

}
