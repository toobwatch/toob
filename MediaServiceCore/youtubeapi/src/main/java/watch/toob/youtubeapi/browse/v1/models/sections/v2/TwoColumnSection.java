package watch.toob.youtubeapi.browse.v1.models.sections.v2;

import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.youtubeapi.browse.v1.models.sections.Section;
import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.googlecommon.common.models.V2.TextItem;
import watch.toob.youtubeapi.common.models.items.ItemWrapper;

import java.util.List;

public class TwoColumnSection extends Section {
    @JsonPath("$.leftColumn.entityMetadataRenderer.title")
    private TextItem mTitle;

    @JsonPath("$.rightColumn.playlistVideoListRenderer.contents[*]")
    private List<ItemWrapper> mItemWrappers;

    @JsonPath("$.rightColumn.playlistVideoListRenderer.continuations[0].nextContinuationData.continuation")
    private String mNextPageKey2;

    @Override
    public String getTitle() {
        return Helpers.toString(mTitle.getText());
    }

    @Override
    public String getNextPageKey() {
        return mNextPageKey2;
    }

    @Override
    public List<ItemWrapper> getItemWrappers() {
        return mItemWrappers;
    }
}
