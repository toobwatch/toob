package watch.toob.youtubeapi.browse.v1.models.grid;

import androidx.annotation.Nullable;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.youtubeapi.common.models.items.ItemWrapper;
import watch.toob.googlecommon.common.models.items.Thumbnail;

import java.util.List;

public class GridTab {
    private static final String PRESENTATION_NEW_CONTENT = "NEW_CONTENT";

    @JsonPath("$.title")
    private String mTitle;

    @JsonPath("$.accessibility.accessibilityData.label")
    private String mTitleAlt;

    @JsonPath("$.thumbnail.thumbnails[*]")
    private List<Thumbnail> mThumbnails;

    @JsonPath("$.endpoint.browseEndpoint.browseId")
    private String mBrowseId;

    @JsonPath("$.endpoint.browseEndpoint.params")
    private String mParams;

    @JsonPath({"$.content.tvSurfaceContentRenderer.content.gridRenderer.items[*]",
               "$.contents[0].itemSectionRenderer.contents[*]"
    })
    private List<ItemWrapper> mItemWrappers;

    @JsonPath({"$.content.tvSurfaceContentRenderer.content.gridRenderer.continuations[0].nextContinuationData.continuation",
               "$.continuations[0].nextContinuationData.continuation"
    })
    private String mNextPageKey;

    @JsonPath("$.content.tvSurfaceContentRenderer.continuation.reloadContinuationData.continuation")
    private String mReloadPageKey;

    @JsonPath("$.unselectable")
    private boolean mUnselectable;

    @JsonPath("$.presentationStyle.style")
    private String mPresentationStyle;

    public String getTitle() {
        return mTitle;
    }

    public String getTitleAlt() {
        return mTitleAlt;
    }

    public List<Thumbnail> getThumbnails() {
        return mThumbnails;
    }

    public String getBrowseId() {
        return mBrowseId;
    }

    public String getNextPageKey() {
        return mNextPageKey;
    }

    public String getReloadPageKey() {
        return mReloadPageKey;
    }

    public String getParams() {
        return mParams;
    }

    public boolean isUnselectable() {
        return mUnselectable;
    }

    public List<ItemWrapper> getItemWrappers() {
        return mItemWrappers;
    }

    public boolean hasNewContent() {
        return PRESENTATION_NEW_CONTENT.equals(mPresentationStyle);
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        if (obj instanceof GridTab) {
            GridTab tab = (GridTab) obj;
            return Helpers.equals(mTitle, tab.getTitle()) &&
                   Helpers.equals(mReloadPageKey, tab.getReloadPageKey()) &&
                   Helpers.equals(mNextPageKey, tab.getNextPageKey());
        }

        return false;
    }
}
