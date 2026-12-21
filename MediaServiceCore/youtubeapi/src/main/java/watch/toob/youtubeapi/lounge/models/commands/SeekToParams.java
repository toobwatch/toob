package watch.toob.youtubeapi.lounge.models.commands;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;

public class SeekToParams {
    @JsonPath("$.newTime")
    private String mNewTimeSec;

    public String getNewTimeSec() {
        return mNewTimeSec;
    }
}
