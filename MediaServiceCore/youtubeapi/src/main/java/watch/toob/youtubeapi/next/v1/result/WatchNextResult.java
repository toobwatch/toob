package watch.toob.youtubeapi.next.v1.result;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.youtubeapi.common.models.items.ItemWrapper;
import watch.toob.youtubeapi.common.models.items.VideoItem;
import watch.toob.youtubeapi.next.v1.models.ButtonStates;
import watch.toob.youtubeapi.next.v1.models.VideoMetadata;
import watch.toob.youtubeapi.next.v1.models.NextVideo;
import watch.toob.youtubeapi.next.v1.models.Playlist;
import watch.toob.youtubeapi.next.v1.models.SuggestedSection;
import watch.toob.youtubeapi.next.v1.models.VideoOwner;

import java.util.List;

public class WatchNextResult {
    @JsonPath({"$.contents.singleColumnWatchNextResults.pivot.pivot.contents[*].shelfRenderer",
            "$.contents.singleColumnWatchNextResults.pivot.sectionListRenderer.contents[*].shelfRenderer"})
    private List<SuggestedSection> mSuggestedSections;
    @JsonPath({"$.contents.singleColumnWatchNextResults.results.results.contents[0].itemSectionRenderer.contents[0].videoMetadataRenderer",
               "$.contents.singleColumnWatchNextResults.results.results.contents[0].itemSectionRenderer.contents[0].musicWatchMetadataRenderer"})
    private VideoMetadata mVideoMetadata;
    @JsonPath("$.contents.singleColumnWatchNextResults.results.results.contents[0].itemSectionRenderer.contents[0].videoMetadataRenderer.owner.videoOwnerRenderer")
    private VideoOwner mVideoOwner;
    @JsonPath({"$.contents.singleColumnWatchNextResults.autoplay.autoplay.sets[0].nextVideoRenderer.maybeHistoryEndpointRenderer",
               "$.contents.singleColumnWatchNextResults.autoplay.autoplay.sets[0].nextVideoRenderer.autoplayEndpointRenderer"})
    private NextVideo mNextVideo;
    @JsonPath("$.contents.singleColumnWatchNextResults.autoplay.autoplay.sets.replayVideoRenderer.pivotVideoRenderer")
    private VideoItem mVideoDetails;
    @JsonPath("$.contents.singleColumnWatchNextResults.playlist.playlist")
    private Playlist mPlaylist;
    @JsonPath("$.contents.singleColumnWatchNextResults.autoplay.autoplay.replayVideoRenderer")
    private ItemWrapper mReplayItem;
    @JsonPath("$.transportControls.transportControlsRenderer")
    private ButtonStates mButtonStates;

    public List<SuggestedSection> getSuggestedSections() {
        return mSuggestedSections;
    }

    public VideoMetadata getVideoMetadata() {
        return mVideoMetadata;
    }

    public VideoOwner getVideoOwner() {
        return mVideoOwner;
    }

    public NextVideo getNextVideo() {
        return mNextVideo;
    }

    public Playlist getPlaylist() {
        return mPlaylist;
    }

    public ItemWrapper getReplayItem() {
        return mReplayItem;
    }

    public ButtonStates getButtonStates() {
        return mButtonStates;
    }

    public VideoItem getVideoDetails() {
        return mVideoDetails;
    }
}
