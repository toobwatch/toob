package watch.toob.youtubeapi.common.models.V2;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.googlecommon.common.models.V2.TextItem;
import watch.toob.googlecommon.common.models.items.Thumbnail;
import watch.toob.sharedutils.helpers.Helpers;

import java.util.List;

public class Header {
    @JsonPath("$.thumbnail.thumbnails[*]")
    private List<Thumbnail> mThumbnails;
    @JsonPath("$.thumbnailOverlays[*].thumbnailOverlayTimeStatusRenderer.text")
    private List<TextItem> mBadgeText;
    @JsonPath("$.thumbnailOverlays[*].thumbnailOverlayResumePlaybackRenderer.percentDurationWatched")
    private List<Integer> mPercentWatched;
    @JsonPath("$.thumbnailOverlays[*].thumbnailOverlayTimeStatusRenderer.style")
    private List<String> mBadgeStyle;
    @JsonPath({
            "$.onFocusThumbnail.thumbnails[0].url",
            "$.movingThumbnail.thumbnails[0].url"
    })
    private String mMovingThumbnailUrl;
    @JsonPath("$.title")
    private TextItem mTitle;

    public List<Thumbnail> getThumbnails() {
        return mThumbnails;
    }

    public String getBadgeText() {
        return mBadgeText != null ? Helpers.toString(mBadgeText.get(0).getText()) : null;
    }

    public int getPercentWatched() {
        return mPercentWatched != null ? mPercentWatched.get(0) : -1;
    }

    public String getBadgeStyle() {
        return mBadgeStyle != null ? mBadgeStyle.get(0) : null;
    }

    public String getMovingThumbnailUrl() {
        return mMovingThumbnailUrl;
    }

    public String getTitle() {
        return mTitle != null ? Helpers.toString(mTitle.getText()) : null;
    }
}
