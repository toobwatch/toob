package watch.toob.youtubeapi.lounge.models.commands;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;

public class VolumeParams {
    @JsonPath("$.volume")
    private String mVolume;

    @JsonPath("$.delta")
    private String mDelta;

    public String getVolume() {
        return mVolume;
    }

    public String getDelta() {
        return mDelta;
    }
}
