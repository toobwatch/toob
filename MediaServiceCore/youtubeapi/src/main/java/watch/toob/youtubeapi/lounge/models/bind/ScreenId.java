package watch.toob.youtubeapi.lounge.models.bind;

import watch.toob.googlecommon.common.converters.regexp.RegExp;

public class ScreenId {
    @RegExp(".*")
    private String mScreenId;

    public String getScreenId() {
        return mScreenId;
    }
}
