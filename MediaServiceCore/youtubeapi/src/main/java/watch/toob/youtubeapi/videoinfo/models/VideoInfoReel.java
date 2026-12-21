package watch.toob.youtubeapi.videoinfo.models;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;

public class VideoInfoReel {
    @JsonPath("$.playerResponse")
    private VideoInfo mVideoInfo;

    public VideoInfo getVideoInfo() {
        return mVideoInfo;
    }
}
