package watch.toob.youtubeapi.browse.v1.models.sections;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.youtubeapi.common.models.items.ItemWrapper;

import java.util.List;

public class SectionContinuation {
    @JsonPath({
            "$.continuationContents.horizontalListContinuation.items[*]",
            "$.continuationContents.playlistVideoListContinuation.contents[*]"
    })
    private List<ItemWrapper> mItemWrappers;

    @JsonPath({
            "$.continuationContents.horizontalListContinuation.continuations[0].nextContinuationData.continuation",
            "$.continuationContents.playlistVideoListContinuation.continuations[0].nextContinuationData.continuation"
    })
    private String mNextPageKey;

    @JsonPath("$.responseContext.visitorData")
    private String mVisitorData;

    public String getNextPageKey() {
        return mNextPageKey;
    }

    public List<ItemWrapper> getItemWrappers() {
        return mItemWrappers;
    }

    public String getVisitorData() {
        return mVisitorData;
    }
}
