package watch.toob.youtubeapi.app.models;

import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.googlecommon.common.converters.regexp.RegExp;
import watch.toob.googlecommon.common.helpers.ServiceHelper;

public class AppInfo {
    @RegExp("\"player_url\":\"(.*?)\"")
    private String mPlayerUrl;

    @RegExp({
            "id=\"base-js\" src=\"(.*?)\"",
            "\\.src = '(.*?m=base)'",
            "\\.src = '(.*?)'; .\\.id = 'base-js'"})
    private String mClientUrl;

    @RegExp("\"visitorData\":\"(.*?)\"")
    private String mVisitorData;

    @RegExp("\"LIVING_ROOM_PO_TOKEN_ID\":\"(.*?)\"")
    private String mLivingRoomPoTokenId;

    public String getLivingRoomPoTokenId() {
        return mLivingRoomPoTokenId != null ? mLivingRoomPoTokenId.replace("\\u003d", "=") : null;
    }

    public String getPlayerUrl() {
        return ServiceHelper.tidyUrl(mPlayerUrl);
    }

    public String getClientUrl() {
        return ServiceHelper.tidyUrl(mClientUrl);
    }

    public String getVisitorData() {
        return mVisitorData;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof AppInfo) {
            AppInfo target = (AppInfo) obj;
            return Helpers.equals(getPlayerUrl(), target.getPlayerUrl()) &&
                    Helpers.equals(getClientUrl(), target.getClientUrl()) &&
                    Helpers.equals(getVisitorData(), target.getVisitorData()) &&
                    Helpers.equals(getLivingRoomPoTokenId(), target.getLivingRoomPoTokenId());
        }

        return super.equals(obj);
    }
}
