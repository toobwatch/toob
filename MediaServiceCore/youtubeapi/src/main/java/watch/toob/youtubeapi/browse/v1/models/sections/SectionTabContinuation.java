package watch.toob.youtubeapi.browse.v1.models.sections;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;

import java.util.List;

public class SectionTabContinuation {
    @JsonPath("$.continuationContents.sectionListContinuation.contents[*].shelfRenderer")
    private List<Section> mSections;

    @JsonPath("$.continuationContents.sectionListContinuation.continuations[0].nextContinuationData.continuation")
    private String mNextPageKey;

    public List<Section> getSections() {
        return mSections;
    }

    public String getNextPageKey() {
        return mNextPageKey;
    }
}
