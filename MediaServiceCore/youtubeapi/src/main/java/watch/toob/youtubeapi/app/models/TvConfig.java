package watch.toob.youtubeapi.app.models;

import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;
import watch.toob.googlecommon.common.converters.regexp.RegExp;
import watch.toob.googlecommon.common.helpers.ServiceHelper;

public class TvConfig {
    @RegExp("\"WEB_PLAYER_CONTEXT_CONFIG_ID_LIVING_ROOM_WATCH\":\\{.*?\"jsUrl\":\"(.*?)\"")
    private String mJsUrl;

    @RegExp("\"challengeRequestKey\":\"(.*?)\"")
    private String mChallengeRequestKey;

    @RegExp("\"challengeParams\":\\{\"R\":\"(.*?[^\\\\])\",\"T\"")
    private String mChallengeRaw;

    public String getJsUrl() {
        return ServiceHelper.tidyUrl(mJsUrl);
    }

    public String getChallengeRequestKey() {
        return mChallengeRequestKey;
    }

    public String getChallenge() {
        if (mChallengeRaw == null) {
            return null;
        }
        try {
            return JsonParser.object().from("{\"challenge\":\"" + mChallengeRaw + "\"}").getString("challenge");
        } catch (JsonParserException e) {
            return null;
        }
    }

    public static boolean isTclPlayerUrl(String playerUrl) {
        return playerUrl != null && playerUrl.contains("-tcl.js");
    }
}