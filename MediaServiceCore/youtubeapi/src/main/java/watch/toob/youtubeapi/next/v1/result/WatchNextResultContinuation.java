package watch.toob.youtubeapi.next.v1.result;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.youtubeapi.common.models.items.ItemWrapper;

import java.util.List;

public class WatchNextResultContinuation {
    @JsonPath("$.continuationContents.horizontalListContinuation.items[*]")
    private List<ItemWrapper> mItemWrappers;
    @JsonPath({"$.continuationContents.horizontalListContinuation.continuations[0].nextContinuationData.continuation",
               "$.continuationContents.horizontalListContinuation.continuations[1].nextContinuationData.continuation"})
    private String mNextPageKey;

    @JsonPath("$.contents.singleColumnWatchNextResults.results.results.trackingParams")
    private String mTrackingParams;

    public String getNextPageKey() {
        return mNextPageKey;
    }

    public List<ItemWrapper> getItemWrappers() {
        return mItemWrappers;
    }
}
